// Safari 27.2 shows a white page without any error: it can lose the numbers given to a WebAssembly function that is called
// as the last thing another function does (a tail call), and Skia is always called that way.
// Reported as https://bugs.webkit.org/show_bug.cgi?id=329421 and https://youtrack.jetbrains.com/issue/CMP-10986.
// Remove this file and webpack/skia-calls.cjs once few people are left on iOS 27.2.
;(() => { // the semicolon is needed: Kotlin puts this file right after its own code
  const loader = require("path").resolve(__dirname, "../../../../webApp/webpack/skia-calls.cjs"); // from build/wasm/packages/dhanika
  config.module.rules.push({ test: /[\\/]skiko\.mjs$/, use: [loader] });

  // The minifier may turn the calls back, so the finished files are checked too.
  const tailCall = /=>\s*\(([\w$]+)\s*=\s*[\w$]+\._(?:\.[\w$]+|\["[^"]+"\])\)\(\.\.\.[\w$]+\)/;
  config.plugins.push({
    apply: (compiler) => compiler.hooks.thisCompilation.tap("safari", (compilation) => {
      const { Compilation, WebpackError } = compiler.webpack;
      compilation.hooks.processAssets.tap({ name: "safari", stage: Compilation.PROCESS_ASSETS_STAGE_ANALYSE }, (assets) => {
        for (const [name, asset] of Object.entries(assets)) {
          if (/\.m?js$/.test(name) && tailCall.test(asset.source().toString())) {
            compilation.errors.push(new WebpackError(`${name} still calls Skia in a way that leaves Safari 27.2 white, see webApp/webpack.config.d/safari.js`));
          }
        }
      });
    }),
  });
})();
