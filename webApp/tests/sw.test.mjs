// sw.js with stand-ins for the browser around it: the web server, the browser's own HTTP cache, the Cache Storage and
// the page that asks for the files. Run it with: node --test webApp/tests/sw.test.mjs
import { test } from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { createContext, runInContext } from "node:vm";

const SITE = "https://dhanika.example";
const NOW = readFileSync(new URL("../src/wasmJsMain/resources/sw.js", import.meta.url), "utf8");
/** The one that people already have, unchanged from version 1.0.0. */
const BEFORE = readFileSync(new URL("sw-1.0.0.js", import.meta.url), "utf8");

/** What a release puts on the server. Every file says which release it is from, and which files it needs next. */
function release(n) {
  const app = `${n}`.repeat(20) + ".wasm";
  const worker = `${n}a`.repeat(10) + ".js";
  const sqlite = `${n}b`.repeat(10) + ".wasm";
  const file = (needs = []) => ({ release: n, needs });
  return {
    "/": file(["start.js", "dhanika.js", app]),
    "/start.js": file(),
    "/dhanika.js": file([app, worker]),
    [`/${app}`]: file(),
    [`/${worker}`]: file([sqlite]),
    [`/${sqlite}`]: file(),
    "/composeResources/strings.cvr": file(),
    "/version.txt": file(),
  };
}

function browser(first) {
  let published = release(first);
  const http = new Map(); // the browser's own cache: GitHub Pages lets it keep a file for ten minutes
  const stored = new Map(); // Cache Storage, by cache name. It stays when a new sw.js takes over.
  let online = true;
  let worker;

  async function fetch(request, init = {}) {
    const url = new URL(request.url ?? request, SITE);
    const mode = init.cache ?? request.cache ?? "default";
    if (mode === "default" && http.has(url.href)) return new Response(http.get(url.href));
    if (!online) throw new TypeError("Failed to fetch");
    const file = published[url.pathname];
    if (!file) return new Response("Not found", { status: 404 });
    if (mode !== "no-store") http.set(url.href, JSON.stringify(file));
    return new Response(JSON.stringify(file));
  }

  const bare = (url) => url.split("?")[0];
  const caches = {
    async open(name) {
      if (!stored.has(name)) stored.set(name, new Map());
      const files = stored.get(name);
      return {
        async match(request, options = {}) {
          const found = [...files].find(([url]) => (options.ignoreSearch ? bare(url) === bare(request.url) : url === request.url));
          return found && new Response(found[1]);
        },
        async put(request, response) { files.set(request.url, await response.text()); },
        async keys() { return [...files.keys()].map((url) => ({ url })); },
        async delete(request) { return files.delete(request.url); },
      };
    },
  };

  /** A browser runs the new sw.js in place of the old one; what that one stored is still there. */
  function install(source) {
    const listeners = {};
    const self = { addEventListener: (type, listener) => { listeners[type] = listener; }, skipWaiting() {}, clients: { claim() {} } };
    runInContext(source, createContext({ self, caches, fetch, location: new URL(SITE), URL, Promise }));
    worker = listeners;
  }

  /** As the page asks: through the worker, when it takes the request, and from the network when it leaves it alone. */
  async function ask(path, cache = "default") {
    const request = { url: new URL(path, SITE).href, method: "GET", cache };
    let answered;
    worker?.fetch({ request, respondWith: (answer) => { answered = answer; } });
    const response = await (answered ?? fetch(request));
    await new Promise((done) => setTimeout(done, 5)); // what the worker does after it has answered
    assert.equal(response.status, 200, path);
    return JSON.parse(await response.text());
  }

  /** Opens the app: the page, then everything each file needs. Gives the release of every file it got. */
  async function open() {
    const got = {};
    const waiting = ["/", "composeResources/strings.cvr"];
    while (waiting.length) {
      const path = waiting.shift();
      const file = await ask(path);
      got[path] = file.release;
      waiting.push(...file.needs);
    }
    return got;
  }

  return {
    install,
    open,
    ask,
    publish: (n) => { published = release(n); },
    goOffline: () => { online = false; },
    goOnline: () => { online = true; },
    tenMinutesPass: () => http.clear(),
    kept: () => [...(stored.get("dhanika-files")?.keys() ?? [])].map((url) => new URL(url).pathname).sort(),
  };
}

/** Every file the app asked for, all of one release. */
function assertOpened(got, n) {
  assert.equal(Object.keys(got).length, 7);
  for (const [path, from] of Object.entries(got)) assert.equal(from, n, `${path} is from release ${from}, not ${n}`);
}

const hashed = (paths) => paths.filter((path) => /\/[0-9a-f]{20}\./.test(path));

async function updateAfterAnOfflineTry(app) {
  app.publish(2);
  app.tenMinutesPass();

  app.goOffline();
  assertOpened(await app.open(), 1);

  app.goOnline();
  assertOpened(await app.open(), 2);

  app.goOffline();
  app.tenMinutesPass();
  assertOpened(await app.open(), 2); // every file it needs was kept
}

test("a new release: offline opens the old one, the next opens the new one with every file it needs", async () => {
  const app = browser(1);
  app.install(NOW);
  assertOpened(await app.open(), 1);

  await updateAfterAnOfflineTry(app);
  app.goOnline();
  await app.open(); // the old database worker named one more file, which goes one opening later
  assert.ok(hashed(app.kept()).every((path) => /^\/2/.test(path)), `files of the old release were not dropped: ${app.kept()}`);
});

test("right after a release, the browser's own cache doesn't hold the old one back", async () => {
  const app = browser(1);
  app.install(NOW);
  await app.open();

  app.publish(2); // and Reload is pressed while the browser may still answer with its ten minute old copies
  assertOpened(await app.open(), 2);
});

test("looking for a new version leaves alone what the running one needs", async () => {
  const app = browser(1);
  app.install(NOW);
  await app.open();
  const before = app.kept();

  app.publish(2);
  assert.equal((await app.ask("version.txt", "no-store")).release, 2);
  assert.deepEqual(app.kept(), before);

  app.goOffline();
  await assert.rejects(app.ask("version.txt", "no-store"), "offline it can't tell, rather than answer with an old copy");
  assertOpened(await app.open(), 1);
});

test("the sw.js people already have hands over to this one without losing what it kept", async () => {
  const app = browser(1);
  app.install(BEFORE);
  assertOpened(await app.open(), 1);
  const before = app.kept();

  app.install(NOW);
  assert.deepEqual(app.kept(), before);
  await updateAfterAnOfflineTry(app);
});
