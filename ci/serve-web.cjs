const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const root = path.resolve(__dirname, '../webApp/build/dist/wasmJs/developmentExecutable');
const types = {'.html':'text/html', '.js':'text/javascript', '.wasm':'application/wasm', '.css':'text/css', '.ttf':'font/ttf', '.tsv':'text/plain', '.png':'image/png'};
http.createServer((req, res) => {
  try {
    const name = decodeURIComponent(new URL(req.url, 'http://localhost').pathname);
    const file = path.resolve(root, '.' + (name === '/' ? '/index.html' : name));
    if (!file.startsWith(root + path.sep) || !fs.statSync(file).isFile()) throw Error();
    res.writeHead(200, {'Content-Type':types[path.extname(file)] || 'application/octet-stream'});
    fs.createReadStream(file).pipe(res);
  } catch { res.writeHead(404); res.end(); }
}).listen(18765, '127.0.0.1');
