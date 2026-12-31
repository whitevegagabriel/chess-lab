importScripts('./engine-cache.js');
const nativeFetch = self.fetch.bind(self);
const engineVersion = '17.1-a496a04';
const cache = createChessEngineCache({
  storage: self.caches,
  scope: new URL('./', self.location.href).pathname,
  generation: 1, version: engineVersion, expectedBytes: 13175551,
  fetcher: request => {
    const url = new URL(typeof request === 'string' ? request : request.url, self.location.href);
    url.searchParams.set('engine', engineVersion);
    return nativeFetch(url.href, {cache:'reload'});
  },
});
const received = new Map();
const totalBytes = 6 * 13175551;
const failed = () => self.postMessage({type:'engine-download-error'});
self.fetch = async (request, ...options) => {
  const url = new URL(typeof request === 'string' ? request : request.url, self.location.href);
  const match = url.pathname.match(/stockfish-17\.1-single-part-([0-5])\.wasm$/);
  if (!match) return nativeFetch(request, ...options);
  try {
    const response = await cache.load(request);
    if (!response.ok) { failed(); return response; }
    if (!response.body) return response;
    const part = match[1], reader = response.body.getReader();
    const body = new ReadableStream({
      async pull(controller) {
        try {
          const chunk = await reader.read();
          if (chunk.done) { controller.close(); return; }
          received.set(part, (received.get(part) || 0) + chunk.value.byteLength);
          const bytes = [...received.values()].reduce((a,b) => a+b, 0);
          self.postMessage({type:'engine-download-progress', percent:Math.min(100, Math.floor(bytes*100/totalBytes))});
          controller.enqueue(chunk.value);
        } catch (error) { failed(); controller.error(error); }
      },
      cancel() { return reader.cancel(); },
    });
    return new Response(body, {status:response.status, statusText:response.statusText, headers:response.headers});
  } catch (error) { failed(); throw error; }
};
importScripts('./stockfish/stockfish-17.1-single.js');
