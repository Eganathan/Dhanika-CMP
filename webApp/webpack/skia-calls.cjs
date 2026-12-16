// A webpack loader for skiko.mjs, see webpack.config.d/safari.js. It puts every call to Skia inside try, where it is never a tail call.
const WRAPPER = /\(\.\.\.a\) => \(([\w$]+) = loadedWasm\._\["\1"\]\)\(\.\.\.a\)/g;

module.exports = function (source) {
  let found = 0;
  const result = source.replace(WRAPPER, (_, name) => {
    found++;
    return `(...a) => { try { return (${name} = loadedWasm._["${name}"])(...a) } catch (e) { throw e } }`;
  });
  if (!found) throw new Error("skiko.mjs has changed and its calls were not found, see webApp/webpack.config.d/safari.js");
  return result;
};
