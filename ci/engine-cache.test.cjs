const {test, before, after} = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const http = require('node:http');
const {spawn} = require('node:child_process');
const sleep = ms => new Promise(r => setTimeout(r, ms));
const counts = new Map();
let server, chrome, ws, evaluate, profile, origin;
const resources = path.resolve(__dirname, '../webApp/src/wasmJsMain/resources');
async function until(fn) {
  for (let i=0; i<120; i++) { try { const value=await fn(); if (value) return value; } catch {} await sleep(250); }
  throw Error('Browser startup timed out');
}
before(async () => {
  server=http.createServer((req,res) => {
    const url=new URL(req.url,'http://localhost');
    if (['/engine-cache.js','/engine-startup-guard.js'].includes(url.pathname)) {
      res.writeHead(200, {'Content-Type':'text/javascript'});
      fs.createReadStream(path.join(resources,url.pathname.slice(1))).pipe(res);
    } else if (url.pathname === '/worker.js') {
      res.writeHead(200, {'Content-Type':'text/javascript'});
      res.end(`importScripts('/engine-cache.js');
        onmessage=async ({data})=>{
          try {
            const cache=createChessEngineCache({storage:caches,scope:data.scope,generation:data.generation,
              expectedBytes:data.expectedBytes,version:'test',fetcher:r=>fetch(r,{cache:'no-store'})});
            const response=await cache.load(data.url);
            const text=await response.text();
            await cache.settled();
            postMessage({text,status:response.status});
          } catch(e) {postMessage({error:String(e)});}
        };`);
    } else if (url.pathname.startsWith('/part/')) {
      const n=(counts.get(url.pathname)||0)+1; counts.set(url.pathname,n);
      if (url.pathname === '/part/short') {
        res.writeHead(200, {'Cache-Control':'no-store'}); res.end('short'); return;
      }
      if (url.pathname === '/part/status' && n === 1) {
        res.writeHead(503, {'Cache-Control':'no-store'}); res.end('unavailable'); return;
      }
      res.writeHead(200, {'Content-Type':'application/wasm','Cache-Control':'no-store','Content-Length':'1024'});
      if (url.pathname === '/part/interrupted' && n === 1) {
        res.write('partial'); setTimeout(()=>res.destroy(),30);
      } else res.end('x'.repeat(1024));
    } else {
      res.writeHead(200, {'Content-Type':'text/html'});
      res.end('<script src="/engine-cache.js"></script><script src="/engine-startup-guard.js"></script>');
    }
  });
  await new Promise(r=>server.listen(0,'127.0.0.1',r));
  origin='http://127.0.0.1:'+server.address().port;
  profile=fs.mkdtempSync(path.join(os.tmpdir(),'chess-engine-test-'));
  chrome=spawn(process.env.CHROME_BIN || (process.platform==='win32' ? 'C:/Program Files/Google/Chrome/Application/chrome.exe' : 'google-chrome'),
    ['--headless=new','--no-sandbox','--disable-dev-shm-usage','--remote-debugging-port=0','--user-data-dir='+profile,origin],{stdio:'ignore'});
  const port=await until(()=>Number(fs.readFileSync(path.join(profile,'DevToolsActivePort'),'utf8').split('\n')[0]));
  const tab=await until(async()=> (await (await fetch('http://127.0.0.1:'+port+'/json/list')).json()).find(t=>t.type==='page' && t.url.startsWith(origin)));
  ws=new WebSocket(tab.webSocketDebuggerUrl);
  await new Promise((r,j)=>{ws.onopen=r;ws.onerror=j;});
  let id=0; const pending=new Map();
  ws.onmessage=e=>{const m=JSON.parse(e.data), p=pending.get(m.id);if(p){pending.delete(m.id);m.error?p.reject(m.error):p.resolve(m.result);}};
  evaluate=async expression=>{
    const result=await new Promise((resolve,reject)=>{const n=++id;pending.set(n,{resolve,reject});ws.send(JSON.stringify({id:n,method:'Runtime.evaluate',params:{expression,awaitPromise:true,returnByValue:true}}));});
    if(result.exceptionDetails) throw Error(result.exceptionDetails.text);
    return result.result.value;
  };
  await until(()=>evaluate('typeof watchChessEngineStartup === "function"'));
});
after(async () => {
  ws?.close(); chrome?.kill(); if(server) await new Promise(r=>server.close(r));
  if(profile) { try {fs.rmSync(profile,{recursive:true,force:true,maxRetries:5,retryDelay:100});} catch {} }
});
const run=fn=>evaluate('('+fn.toString()+')()');
async function workerPart(part, generation=1, scope='/test/', expectedBytes=1024) {
  return evaluate(`new Promise(resolve=>{
    const w=new Worker('/worker.js');
    w.onmessage=e=>{w.terminate();resolve(e.data)};
    w.postMessage(${JSON.stringify({url:origin+'/part/'+part,generation,scope,expectedBytes})});
  })`);
}
test('completed parts survive worker restarts without another network request', async()=>{
  assert.equal((await workerPart('complete')).text.length,1024);
  assert.equal((await workerPart('complete')).text.length,1024);
  assert.equal(counts.get('/part/complete'),1);
});
test('an interrupted response is not committed and the next worker retries it', async()=>{
  assert.ok((await workerPart('interrupted')).error);
  assert.equal((await workerPart('interrupted')).text.length,1024);
  assert.equal(counts.get('/part/interrupted'),2);
  assert.equal((await workerPart('interrupted')).text.length,1024);
  assert.equal(counts.get('/part/interrupted'),2);
});
test('short successful responses and HTTP errors do not poison the cache', async()=>{
  assert.ok((await workerPart('short')).error);
  assert.ok((await workerPart('short')).error);
  assert.equal(counts.get('/part/short'),2);
  assert.equal((await workerPart('status')).status,503);
  assert.equal((await workerPart('status')).text.length,1024);
  assert.equal((await workerPart('status')).text.length,1024);
  assert.equal(counts.get('/part/status'),2);
});
test('generation cleanup removes only older caches in the same deployment scope', async()=>{
  await workerPart('old',1,'/migration/');
  await workerPart('other',1,'/other/');
  await workerPart('new',3,'/migration/');
  await workerPart('current',2,'/migration/'); // An older open tab cannot delete generation 3.
  const names=await evaluate('caches.keys()');
  const prefix='chess-lab-stockfish:'+encodeURIComponent('/migration/')+':';
  assert.ok(!names.some(n=>n.startsWith(prefix+'1:')));
  assert.ok(names.some(n=>n.startsWith(prefix+'3:')));
  assert.ok(names.some(n=>n.startsWith('chess-lab-stockfish:'+encodeURIComponent('/other/')+':1:')));
});
test('storage failure falls back to network', async()=>{
  const result=await run(async()=>{
    const cache=createChessEngineCache({storage:{keys:async()=>{throw Error('denied')}},scope:'/x/',generation:1,version:'x',fetcher:()=>fetch('/part/fallback',{cache:'no-store'})});
    return (await (await cache.load('/part/fallback')).text()).length;
  });
  assert.equal(result,1024);
});
test('background resume detects stalls, activity postpones it, and ready stops it', async()=>{
  const result=await run(async()=>{
    const doc=new EventTarget(), page=new EventTarget();
    let visibility='visible', stalls=0;
    Object.defineProperty(doc,'visibilityState',{get:()=>visibility});
    const pause=ms=>new Promise(r=>setTimeout(r,ms));
    const guard=watchChessEngineStartup(()=>stalls++,{document:doc,page,timeoutMs:100,resumeTimeoutMs:60});
    visibility='hidden';doc.dispatchEvent(new Event('visibilitychange'));await pause(130);
    const hidden=stalls;
    visibility='visible';doc.dispatchEvent(new Event('visibilitychange'));await pause(35);guard.activity();await pause(35);
    const active=stalls;await pause(60);
    const resumed=stalls;
    const ready=watchChessEngineStartup(()=>stalls++,{document:doc,page,timeoutMs:40});
    ready.ready();await pause(70);
    guard.dispose();
    return {hidden,active,resumed,final:stalls};
  });
  assert.deepEqual(result,{hidden:0,active:0,resumed:1,final:1});
});
