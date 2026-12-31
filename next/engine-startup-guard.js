(function (root) {
  function watchEngineStartup(onStall, options = {}) {
    const doc = options.document || root.document;
    const page = options.page || root;
    const timeoutMs = options.timeoutMs || 60000;
    const resumeTimeoutMs = options.resumeTimeoutMs || 30000;
    let timer, ready = false, disposed = false, lastActivity = Date.now(), limit = timeoutMs;
    const clear = () => { clearTimeout(timer); timer = undefined; };
    function check() {
      clear();
      if (ready || disposed || doc.visibilityState === 'hidden') return;
      const remaining = limit - (Date.now() - lastActivity);
      if (remaining <= 0) { disposed = true; detach(); onStall(); }
      else timer = setTimeout(check, remaining);
    }
    function resumed() {
      clear();
      if (doc.visibilityState === 'hidden' || ready || disposed) return;
      lastActivity = Date.now();
      limit = resumeTimeoutMs;
      check();
    }
    function visibility() {
      if (doc.visibilityState === 'hidden') clear();
      else resumed();
    }
    function detach() {
      clear();
      doc.removeEventListener('visibilitychange', visibility);
      doc.removeEventListener('resume', resumed);
      page.removeEventListener('pageshow', resumed);
    }
    doc.addEventListener('visibilitychange', visibility);
    doc.addEventListener('resume', resumed);
    page.addEventListener('pageshow', resumed);
    check();
    return {
      activity() { lastActivity = Date.now(); },
      ready() { ready = true; detach(); },
      dispose() { disposed = true; detach(); }
    };
  }
  root.watchChessEngineStartup = watchEngineStartup;
})(globalThis);
