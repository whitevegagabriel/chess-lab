const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const {spawn} = require('node:child_process');
const sleep = ms => new Promise(r => setTimeout(r, ms));
const profile = fs.mkdtempSync(path.join(os.tmpdir(), 'chess-lab-chrome-'));
const chrome = spawn(process.env.CHROME_BIN || 'google-chrome', [
  '--headless=new', '--no-sandbox', '--disable-dev-shm-usage', 
  '--use-gl=angle', '--use-angle=swiftshader', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist', '--remote-debugging-port=0',
  '--user-data-dir=' + profile, '--no-first-run', '--no-default-browser-check',
  '--window-size=1100,850', 'http://127.0.0.1:18765/'
], {stdio:'ignore'});
async function until(fn, label, timeout = 60000) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    try { const value = await fn(); if (value) return value; } catch {}
    await sleep(500);
  }
  throw Error('Timed out: ' + label);
}
(async () => {
  let ws;
  try {
    const port = await until(() => Number(fs.readFileSync(path.join(profile, 'DevToolsActivePort'), 'utf8').split('\n')[0]), 'Chrome startup');
    const tab = await until(async () => (await (await fetch('http://127.0.0.1:' + port + '/json/list')).json()).find(t => t.type === 'page'), 'browser tab');
    ws = new WebSocket(tab.webSocketDebuggerUrl);
    await new Promise((resolve, reject) => { ws.onopen = resolve; ws.onerror = reject; });
    let id = 0;
    const pending = new Map();
    ws.onmessage = e => {
      const m = JSON.parse(e.data), p = pending.get(m.id);
      if (p) { pending.delete(m.id); m.error ? p.reject(m.error) : p.resolve(m.result); }
    };
    const call = (method, params = {}) => new Promise((resolve, reject) => {
      const n = ++id; pending.set(n, {resolve, reject}); ws.send(JSON.stringify({id:n, method, params}));
    });
    const evaluate = async expression => {
      const r = await call('Runtime.evaluate', {expression, awaitPromise:true, returnByValue:true});
      if (r.exceptionDetails) throw Error(r.exceptionDetails.text);
      return r.result.value;
    };
    const click = async (x, y) => {
      await call('Input.dispatchMouseEvent', {type:'mousePressed', x, y, button:'left', clickCount:1});
      await call('Input.dispatchMouseEvent', {type:'mouseReleased', x, y, button:'left', clickCount:1});
      await sleep(900);
    };
    await call('Emulation.setDeviceMetricsOverride', {width:1100, height:850, deviceScaleFactor:1, mobile:false});
    await sleep(8000);
    // The Wasm UI is canvas-rendered. These clicks cover the fixed-size desktop smoke journey.
    await click(710, 36);
    await click(480, 440);
    await call('Browser.grantPermissions', {origin:'http://127.0.0.1:18765', permissions:['clipboardReadWrite','clipboardSanitizedWrite']});
    await evaluate("navigator.clipboard.writeText('[White \"CI White\"]\\n[Black \"CI Black\"]\\n\\n1. e4 d5 2. exd5 Qxd5')");
    await click(430, 342);
    await click(742, 620);
    const saved = () => evaluate(`new Promise(resolve => {
      const r = indexedDB.open('chesslab_db');
      r.onerror = () => resolve(false);
      r.onsuccess = () => {
        const db = r.result;
        if (!db.objectStoreNames.contains('files')) { db.close(); resolve(false); return; }
        const q = db.transaction('files').objectStore('files').getAllKeys();
        q.onsuccess = () => { resolve(q.result.some(k => String(k).startsWith('saved_games/'))); db.close(); };
        q.onerror = () => { db.close(); resolve(false); };
      };
    })`);
    await until(saved, 'imported game persisted');
    const screenshot = async () => (await call('Page.captureScreenshot', {format:'png'})).data;
    // Compare the centers of board squares in screenshots. This also works with the canvas UI.
    const squarePixels = (png, x, y) => evaluate(`(async () => {
      const blob = await (await fetch('data:image/png;base64,${png}')).blob();
      const image = await createImageBitmap(blob);
      const canvas = new OffscreenCanvas(image.width, image.height);
      const ctx = canvas.getContext('2d');
      ctx.drawImage(image, 0, 0);
      return Array.from(ctx.getImageData(${x - 10}, ${y - 10}, 20, 20).data);
    })()`);
    const difference = (a, b) => a.reduce((sum, v, i) => sum + Math.abs(v - b[i]), 0) / a.length;
    await click(278, 825); // Starting position
    await sleep(1500);
    const initial = await screenshot();
    await click(300, 67); // 1. e4
    await sleep(1500);
    const main = await screenshot();
    await click(453, 275); // c7
    await click(453, 404); // c5
    await sleep(2000);
    const branch = await screenshot();
    const c7 = await squarePixels(main, 453, 275);
    const c5 = await squarePixels(main, 453, 404);
    if (difference(c7, await squarePixels(branch, 453, 275)) < 10 ||
        difference(c5, await squarePixels(branch, 453, 404)) < 10) {
      throw Error('Variation did not move the c7 pawn to c5');
    }
    await click(752, 815); // Exit scenario
    await sleep(1500);
    const resumed = await screenshot();
    if (difference(c7, await squarePixels(resumed, 453, 275)) > 10 ||
        difference(c5, await squarePixels(resumed, 453, 404)) > 10) {
      throw Error('Resume did not restore the main position');
    }
    await click(278, 24); // Back to home
    await click(680, 150); // Recent Games
    await click(480, 248); // Saved game
    await sleep(3000);
    const reopened = await screenshot();
    if (difference(await squarePixels(initial, 580, 526), await squarePixels(reopened, 580, 526)) > 10) {
      throw Error('Reopened game did not show its starting position');
    }
    await click(300, 67); // Select the first move in the review.
    await until(() => evaluate("localStorage.getItem('chesslab_pref:review_checkpoint_v1')?.startsWith('1:')"), 'review checkpoint');
    await call('Page.reload');
    await until(saved, 'game retained after reload');
    await until(async () => {
      const restored = await screenshot();
      return difference(await squarePixels(main, 582, 437), await squarePixels(restored, 582, 437)) < 10;
    }, 'review restored at selected move');
    if (process.env.CHESSLAB_EVIDENCE_PATH) fs.writeFileSync(process.env.CHESSLAB_EVIDENCE_PATH, Buffer.from(await screenshot(), 'base64'));
    await click(278, 24);
    await until(() => evaluate("!localStorage.getItem('chesslab_pref:review_checkpoint_v1')"), 'review checkpoint cleared');
    console.log('Web import, variation, Resume, reopen and persistence smoke passed');
  } catch (error) {
    console.error(error);
    if (ws && ws.readyState === WebSocket.OPEN) {
      try {
        const result = await new Promise(resolve => {
          ws.onmessage = e => { const m = JSON.parse(e.data); if (m.id === 999999) resolve(m.result); };
          ws.send(JSON.stringify({id:999999, method:'Page.captureScreenshot'}));
          setTimeout(() => resolve(null), 5000);
        });
        if (result?.data) fs.writeFileSync('web-smoke-failure.png', Buffer.from(result.data, 'base64'));
      } catch {}
    }
    process.exitCode = 1;
  } finally { ws?.close(); chrome.kill(); }
})();
