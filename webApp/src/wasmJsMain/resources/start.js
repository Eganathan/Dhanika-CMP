// Starts Dhanika, and says in plain words what is wrong when it can't. It stays outside the app, so it works when the app doesn't.
(() => {
  const RUNNING = "dhanika-running";
  const notice = document.getElementById("notice");
  const button = document.getElementById("notice-button");
  let ready = false;
  let stopped = false;

  function show(title, text, label, action, report) {
    document.getElementById("notice-title").textContent = title;
    document.getElementById("notice-text").textContent = text;
    button.hidden = !label;
    button.textContent = label ?? "";
    button.onclick = action ?? null;
    document.getElementById("notice-details").hidden = !report;
    document.getElementById("notice-report").textContent = report ?? "";
    notice.hidden = false;
  }

  document.getElementById("notice-copy").onclick = async (event) => {
    const report = document.getElementById("notice-report");
    try {
      await navigator.clipboard.writeText(report.textContent);
      event.target.textContent = "Copied";
    } catch { // not allowed here: select it, so it can be copied by hand
      getSelection().selectAllChildren(report);
    }
  };

  // What helps to find the cause. It says nothing about money or notes, and goes nowhere unless the person copies it.
  function describe(what, run) {
    const lines = [what, `When: ${new Date().toISOString()}`, `Browser: ${navigator.userAgent}`, `Window: ${innerWidth} x ${innerHeight}, scale ${devicePixelRatio}`];
    if (run) lines.push(`Got to: ${run.step}`, `Ran for: ${run.seconds} s`, `Presses: ${run.presses}`);
    return lines.join("\n");
  }

  const reasonOf = (error, event) => error?.stack ? `${error.name}: ${error.message}\n${error.stack}`.slice(0, 4000) : String(error ?? event?.message ?? "No reason given");

  function stop(title, text, label, action, what) {
    if (stopped) return; // the first reason is the real one
    stopped = true;
    running(false);
    show(title, text, label, action, what && describe(what, run));
  }

  // A page that crashes can't say so. This mark stays behind when it does, and is found when the browser loads the page again.
  // It is written every two seconds, so it also says how far the page got.
  const run = { step: "loading", seconds: 0, presses: 0 };
  function running(on) {
    try {
      if (on) sessionStorage.setItem(RUNNING, JSON.stringify(run));
      else sessionStorage.removeItem(RUNNING);
    } catch { /* storage is off: then there is no mark */ }
  }
  function crashedRun() {
    try { return JSON.parse(sessionStorage.getItem(RUNNING)); } catch { return null; }
  }

  // A tiny module that uses garbage collected types, which Kotlin needs.
  const hasWasmGC = () => {
    try { return WebAssembly.validate(new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0])); } catch { return false; }
  };

  // Drops the copy of the app that sw.js keeps, then loads it fresh. Your data is elsewhere (the private file system) and stays.
  async function fresh() {
    try {
      for (const worker of await navigator.serviceWorker?.getRegistrations() ?? []) await worker.unregister();
      for (const name of await caches.keys()) await caches.delete(name);
    } catch { /* nothing kept, or not allowed: just reload */ }
    location.reload();
  }

  const failed = (what) => stop("Dhanika couldn't start", "Check your connection and try again. What you saved before is still in this browser.", "Try again", fresh, what);

  window.dhanikaReady = () => {
    if (stopped) return;
    ready = true;
    run.step = "app shown";
    running(true);
    notice.hidden = true;
    // Only now, so it doesn't compete with the first load: keeps the app on the device for the next time (sw.js).
    navigator.serviceWorker?.register("sw.js").catch(() => { /* not allowed here: the app works without it */ });
  };

  function start() {
    show("Opening Dhanika", "The first time takes a little longer.");
    running(true);
    addEventListener("pointerdown", () => run.presses++, { capture: true, passive: true });
    setInterval(() => {
      if (stopped || document.visibilityState !== "visible") return;
      run.seconds += 2;
      running(true);
    }, 2000);
    // Leaving or hiding the page is no crash: a phone may drop a hidden page to save memory.
    addEventListener("pagehide", () => running(false));
    document.addEventListener("visibilitychange", () => running(!stopped && document.visibilityState === "visible"));

    const broken = (error, event) => {
      const wasm = [WebAssembly.RuntimeError, WebAssembly.Exception].some((type) => type && error instanceof type);
      if (!ready) failed(reasonOf(error, event));
      else if (wasm) stop("Dhanika stopped working", "Open it again to go on. What you saved is still in this browser.", "Open again", fresh, reasonOf(error, event));
    };
    addEventListener("error", (event) => broken(event.error, event));
    addEventListener("unhandledrejection", (event) => broken(event.reason, event));
    setTimeout(() => {
      if (!ready && !stopped) show("Still opening", "This is taking longer than usual. A slow connection can cause it.", "Try again", fresh);
    }, 30000);

    const app = document.createElement("script");
    app.src = "dhanika.js";
    app.onerror = () => failed("dhanika.js could not be loaded");
    document.body.append(app);
  }

  // The database can be open in one tab only. The lock goes by itself when that tab closes.
  function startAlone() {
    if (!navigator.locks) return start();
    navigator.locks.request("dhanika", { ifAvailable: true }, (lock) => {
      if (!lock) return stop("Dhanika is already open", "It can be open in one tab at a time. Close the other one, then try again.", "Try again", () => location.reload());
      start();
      return new Promise(() => {}); // held for as long as this page lives
    }).catch((error) => failed(reasonOf(error)));
  }

  if (!isSecureContext) {
    location.protocol = "https:";
  } else if (!hasWasmGC()) {
    stop("This browser is too old for Dhanika", "Update your browser, or the system on your phone, and open this page again.", null, null, "No WebAssembly GC");
  } else if (!navigator.storage?.getDirectory) {
    stop("This browser can't keep your data", "Dhanika saves everything on your device, and this browser doesn't allow that. A private window can be the reason.", null, null, "No private file system (OPFS)");
  } else if (crashedRun()) {
    const before = crashedRun();
    running(false);
    show("Dhanika closed unexpectedly", "The browser had to stop it. We know this happens on some iPhones. What you saved before should still be here. If it happens again, try a computer.", "Open again", startAlone, describe("The browser ended the page", before));
  } else {
    startAlone();
  }
})();
