import { readdir, readFile, stat, writeFile } from "node:fs/promises";
import { gzipSync } from "node:zlib";

const assetPath = "dist/assets";
const assets = await readdir(assetPath);
let compressedCode = 0;
for (const file of assets) {
  if (/\.(js|css)$/.test(file)) {
    compressedCode += gzipSync(
      await readFile(`${assetPath}/${file}`),
    ).byteLength;
  }
}

async function sceneBytes(width) {
  let total = 0;
  for (const mode of ["day", "night"]) {
    const file = assets.find(
      (file) =>
        file.startsWith(`india-${mode}-${width}-`) && file.endsWith(".avif"),
    );
    if (!file)
      throw new Error(`India ${mode} artwork is missing at ${width}px.`);
    total += (await stat(`${assetPath}/${file}`)).size;
  }
  return total;
}

const report = {
  compressedJavaScriptAndCssBytes: compressedCode,
  defaultSceneBytes: await sceneBytes(2560),
  wideSceneBytes: await sceneBytes(3840),
  codeBudgetBytes: 150 * 1024,
  defaultSceneBudgetBytes: 400 * 1024,
  wideSceneBudgetBytes: 600 * 1024,
};
if (
  report.compressedJavaScriptAndCssBytes > report.codeBudgetBytes ||
  report.defaultSceneBytes > report.defaultSceneBudgetBytes ||
  report.wideSceneBytes > report.wideSceneBudgetBytes
)
  throw new Error("The website exceeds its documented asset budget.");
await writeFile(
  "dist/asset-budget.json",
  `${JSON.stringify(report, null, 2)}\n`,
);
console.log(JSON.stringify(report));
