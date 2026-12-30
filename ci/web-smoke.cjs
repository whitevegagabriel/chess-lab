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
    await call('Page.reload');
    await until(saved, 'game retained after reload');
    console.log('Web import and persistence smoke passed');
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
