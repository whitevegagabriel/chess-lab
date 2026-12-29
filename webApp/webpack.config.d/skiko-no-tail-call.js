/**
 * TEMPORARY WORKAROUND — Safari / WebKit 27.2 blank screen / `RuntimeException: Can't wrap nullptr`.
 *
 * Root cause:
 *   WebKit bug 329421 (fixed on WebKit main 2026-11-03, not yet shipped in Safari 27.2.x)
 *   and JetBrains CMP-10986: once JIT-optimized, a strict-mode JS tail call into a Wasm
 *   export with f32/f64 arguments passes NaN instead of 0/1. Skiko emits ~971 lazy export
 *   wrappers of the exact shape:
 *     name = (...a) => (name = loadedWasm._["name"])(...a)
 *   (minified to `name=(...e)=>(name=loadedWasm._.name)(...e)`).
 *
 * Fix:
 *   Rewrite every such wrapper after Terser minification so the call sits inside
 *   `try { return ... } catch (err) { throw err; }`. A `return` inside `try` is never
 *   eligible for strict-mode tail-call optimization.
 *
 * WHEN TO REMOVE (for future agents / contributors):
 *   Delete this file and the matching entry in `AGENTS.md` once BOTH or EITHER is true:
 *   1. Supported Safari / iOS WebKit releases ship the fix for WebKit bug 329421
 *      (check Safari 27.x release notes for https://bugs.webkit.org/show_bug.cgi?id=329421), OR
 *   2. Skiko stops emitting lazy `loadedWasm._` tail-call export wrappers (CMP-10986).
 *   Then verify `/edge/` renders cleanly on iOS/macOS Safari (and Chrome on iOS).
 *
 * Build guardrails:
 *   - Fails the build if a JS asset references `loadedWasm._` but 0 wrappers match
 *     (meaning a Skiko update changed the wrapper shape and this workaround needs review
 *     or removal).
 *   - Fails the build if any tail-call wrapper survives the rewrite.
 */

const TAIL_CALL_WRAPPER_RE =
  /([A-Za-z0-9_$]+)\s*=\s*\(\.\.\.([A-Za-z0-9_$]+)\)\s*=>\s*\(\1\s*=\s*loadedWasm\._(?:\.([A-Za-z0-9_$]+)|\["([^"]+)"\]|\['([^']+)'\])\)\(\.\.\.\2\)/g;

const LOADED_WASM_REF_RE = /loadedWasm\._(?:\.[A-Za-z0-9_$]+|\[[^\]]+\])/;

class SkikoNoTailCallPlugin {
  apply(compiler) {
    const webpack = compiler.webpack;
    const stage =
      webpack &&
      webpack.Compilation &&
      typeof webpack.Compilation.PROCESS_ASSETS_STAGE_SUMMARIZE === 'number'
        ? webpack.Compilation.PROCESS_ASSETS_STAGE_SUMMARIZE
        : 1000;

    compiler.hooks.thisCompilation.tap('SkikoNoTailCallPlugin', (compilation) => {
      compilation.hooks.processAssets.tap(
        {
          name: 'SkikoNoTailCallPlugin',
          stage,
        },
        (assets) => {
          let totalRewritten = 0;
          let sawLoadedWasm = false;

          for (const assetName of Object.keys(assets)) {
            if (!assetName.endsWith('.js') && !assetName.endsWith('.mjs')) continue;

            const asset = assets[assetName];
            const original = asset.source();
            const code = typeof original === 'string' ? original : original.toString('utf8');

            if (!LOADED_WASM_REF_RE.test(code)) continue;
            sawLoadedWasm = true;

            const ReplaceSource = webpack && webpack.sources && webpack.sources.ReplaceSource;
            const RawSource = webpack && webpack.sources && webpack.sources.RawSource;
            const replaceSource = ReplaceSource ? new ReplaceSource(asset) : null;
            let assetRewritten = 0;

            TAIL_CALL_WRAPPER_RE.lastIndex = 0;
            const updatedCode = code.replace(
              TAIL_CALL_WRAPPER_RE,
              (full, fnName, argName, dotProp, dqProp, sqProp, offset) => {
                assetRewritten += 1;
                const prop =
                  dotProp !== undefined
                    ? `.${dotProp}`
                    : dqProp !== undefined
                      ? `["${dqProp}"]`
                      : `['${sqProp}']`;
                const replacement = `${fnName}=(...${argName})=>{try{return(${fnName}=loadedWasm._${prop})(...${argName})}catch(err){throw err}}`;
                if (replaceSource) {
                  replaceSource.replace(offset, offset + full.length - 1, replacement);
                }
                return replacement;
              },
            );

            if (assetRewritten === 0) {
              compilation.errors.push(
                new Error(
                  `[SkikoNoTailCallPlugin] ${assetName} references loadedWasm._ but matched 0 tail-call wrappers. ` +
                    `Skiko may have changed its wrapper shape (check WebKit bug 329421 / CMP-10986 and consider removing webApp/webpack.config.d/skiko-no-tail-call.js).`,
                ),
              );
              continue;
            }

            TAIL_CALL_WRAPPER_RE.lastIndex = 0;
            if (TAIL_CALL_WRAPPER_RE.test(updatedCode)) {
              compilation.errors.push(
                new Error(
                  `[SkikoNoTailCallPlugin] Tail-call wrapper survived rewrite in ${assetName}.`,
                ),
              );
              continue;
            }

            totalRewritten += assetRewritten;
            if (replaceSource) {
              compilation.updateAsset(assetName, replaceSource);
            } else if (RawSource) {
              compilation.updateAsset(assetName, new RawSource(updatedCode));
            }
          }

          if (sawLoadedWasm && totalRewritten > 0) {
            const logger = compilation.getLogger('SkikoNoTailCallPlugin');
            logger.info(
              `Rewrote ${totalRewritten} Skiko lazy Wasm export wrappers to non-tail calls (WebKit 329421 / CMP-10986).`,
            );
          }
        },
      );
    });
  }
}

config.plugins = config.plugins || [];
config.plugins.push(new SkikoNoTailCallPlugin());
