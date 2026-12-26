// Keeps Dhanika on the device, so it opens without downloading 5 MB again, and also with no connection.
// Files whose name has a hash never change: from the cache first. Everything else (the page, start.js, dhanika.js,
// the database worker) from the network first, so an update arrives at once, and from the cache when offline.
// A request with cache "no-store" is the app looking for a new version (version.txt): left alone, so nothing is kept or dropped.
// Your money is not here: it lives in the browser's private file system, which this file never touches.
const CACHE = "dhanika-files";
const HASHED = /\/[0-9a-f]{20}\.(wasm|js)$/;

self.addEventListener("install", () => self.skipWaiting());
self.addEventListener("activate", (event) => event.waitUntil(self.clients.claim()));

self.addEventListener("fetch", (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== "GET" || url.origin !== location.origin) return; // the Google Sheet and other sites: untouched
  if (request.cache === "no-store") return;
  event.respondWith(HASHED.test(url.pathname) ? cacheFirst(request) : networkFirst(request));
});

async function cacheFirst(request) {
  const cache = await caches.open(CACHE);
  const kept = await cache.match(request, { ignoreVary: true });
  if (kept) return kept;
  const fresh = await fetch(request);
  if (fresh.ok) await cache.put(request, fresh.clone());
  return fresh;
}

async function networkFirst(request) {
  const cache = await caches.open(CACHE);
  try {
    // "no-cache" asks the server whether the browser's own copy still holds. GitHub Pages lets it keep one for minutes,
    // and right after a release an old script would name files of the old version.
    const fresh = await fetch(request, { cache: "no-cache" });
    if (fresh.ok) {
      await cache.put(request, fresh.clone());
      if (new URL(request.url).pathname.endsWith("/dhanika.js")) forgetOld(cache); // a new version: drop what it no longer uses
    }
    return fresh;
  } catch (offline) {
    const kept = await cache.match(request, { ignoreSearch: true, ignoreVary: true });
    if (kept) return kept;
    throw offline;
  }
}

// Hashed files that no script of the current version names are from an older one.
async function forgetOld(cache) {
  const keys = await cache.keys();
  const scripts = keys.filter((key) => key.url.endsWith(".js"));
  const named = (await Promise.all(scripts.map(async (key) => (await cache.match(key)).text()))).join("\n");
  await Promise.all(keys.filter((key) => HASHED.test(new URL(key.url).pathname) && !named.includes(new URL(key.url).pathname.split("/").pop())).map((key) => cache.delete(key)));
}
