import { copyFile, mkdir } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import sharp from "sharp";

const publicAssets = new URL("../.generated/public/", import.meta.url);
const brand = new URL("../../../desktopBrand/", import.meta.url);
const icon = new URL("svg/knet-icon-dark.svg", brand);
await mkdir(new URL("brand/", publicAssets), { recursive: true });
await Promise.all([
  copyFile(icon, new URL("brand/knet-icon.svg", publicAssets)),
  copyFile(icon, new URL("favicon.svg", publicAssets)),
  copyFile(
    new URL("../src/assets/galaxy/space-grotesk-OFL.txt", import.meta.url),
    new URL("space-grotesk-OFL.txt", publicAssets),
  ),
  copyFile(
    new URL("kit/icon-180.png", brand),
    new URL("apple-touch-icon.png", publicAssets),
  ),
  sharp(fileURLToPath(new URL("kit/og-image.png", brand)))
    .resize({ width: 1200 })
    .webp({ quality: 85 })
    .toFile(fileURLToPath(new URL("social-preview.webp", publicAssets))),
]);
