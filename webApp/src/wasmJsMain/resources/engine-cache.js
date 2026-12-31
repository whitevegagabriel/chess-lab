// Cache only complete, successful engine parts. Bump generation when changing
// the pinned engine; older tabs must never delete a newer generation.
(function (root) {
  function createEngineCache({storage, scope, generation, version, fetcher, expectedBytes}) {
    const prefix = 'chess-lab-stockfish:' + encodeURIComponent(scope) + ':';
    const name = prefix + generation + ':' + version;
    const writes = new Set();
    const opened = (async () => {
      if (!storage) return null;
      try {
        const names = await storage.keys();
        await Promise.all(names.filter(n => {
          if (!n.startsWith(prefix)) return false;
          const match = /^(\d+):/.exec(n.slice(prefix.length));
          return match && Number(match[1]) < generation;
        }).map(n => storage.delete(n)));
        return await storage.open(name);
      } catch (_) { return null; }
    })();
    async function load(request) {
      const cache = await opened;
      if (cache) {
        try {
          const hit = await cache.match(request);
          if (hit) return hit;
        } catch (_) { /* storage unavailable */ }
      }
      let response = await fetcher(request);
      if (response.ok && response.status === 200 && expectedBytes && response.body) {
        const reader = response.body.getReader();
        let size = 0;
        const body = new ReadableStream({
          async pull(controller) {
            try {
              const chunk = await reader.read();
              if (chunk.done) {
                if (size !== expectedBytes) throw Error('Incomplete engine part: ' + size);
                controller.close();
              } else {
                size += chunk.value.byteLength;
                if (size > expectedBytes) throw Error('Oversized engine part');
                controller.enqueue(chunk.value);
              }
            } catch (error) { controller.error(error); }
          },
          cancel() { return reader.cancel(); }
        });
        response = new Response(body, {status:response.status, headers:response.headers});
      }
      if (cache && response.ok && response.status === 200) {
        try {
          // Cache.put commits only after the entire response body succeeds.
          const write = cache.put(request, response.clone()).catch(() => {});
          writes.add(write);
          write.finally(() => writes.delete(write));
        } catch (_) { /* storage unavailable */ }
      }
      return response;
    }
    return {load, settled: () => Promise.all([...writes])};
  }
  root.createChessEngineCache = createEngineCache;
})(globalThis);
