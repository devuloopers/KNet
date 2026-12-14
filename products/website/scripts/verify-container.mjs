import { execFileSync } from "node:child_process";
import assert from "node:assert/strict";
import { setTimeout } from "node:timers/promises";
import { mkdir } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import { chromium } from "@playwright/test";

const image = process.env.KNET_WEBSITE_IMAGE || "knet-website:verification";
const docker = (args) =>
  execFileSync("docker", args, { encoding: "utf8", timeout: 600_000 }).trim();
if (process.env.KNET_CONTAINER_SKIP_BUILD !== "true") {
  docker([
    "build",
    "-f",
    fileURLToPath(new URL("../Dockerfile", import.meta.url)),
    "-t",
    image,
    "--build-arg",
    `KNET_SITE_ENV=${process.env.KNET_SITE_ENV || "preview"}`,
    "--build-arg",
    `KNET_SITE_ORIGIN=${process.env.KNET_SITE_ORIGIN || ""}`,
    "../..",
  ]);
}
docker(["run", "--rm", image, "-t"]);
const container = docker([
  "run",
  "--detach",
  "--rm",
  "--read-only",
  "--tmpfs",
  "/tmp:rw,noexec,nosuid,size=16m",
  "--cap-drop=ALL",
  "--security-opt=no-new-privileges",
  "--publish",
  "127.0.0.1::8080",
  image,
]);
try {
  const port = docker(["port", container, "8080/tcp"]).split(":").at(-1);
  const base = `http://127.0.0.1:${port}`;
  let healthy = false;
  for (let attempt = 0; attempt < 50; attempt++) {
    try {
      healthy = (await fetch(`${base}/healthz`)).ok;
    } catch {
      /* Nginx may still be binding. */
    }
    if (healthy) break;
    await setTimeout(200);
  }
  assert.ok(healthy, "The isolated production container must become healthy.");
  assert.equal(docker(["exec", container, "id", "-u"]), "101");
  const response = await fetch(base);
  const html = await response.text();
  assert.equal(response.status, 200);
  assert.match(html, /<main id="main">/);
  assert.match(html, /Download KNet Desktop/);
  assert.match(response.headers.get("content-type"), /text\/html/);
  assert.equal(response.headers.get("x-content-type-options"), "nosniff");
  assert.equal(response.headers.get("x-frame-options"), "DENY");
  assert.match(
    response.headers.get("content-security-policy"),
    /frame-ancestors 'none'/,
  );
  assert.equal(response.headers.get("cache-control"), "no-cache");
  const css = html.match(/href="(\/assets\/[^"]+\.css)"/)[1];
  const script = html.match(/src="(\/assets\/[^" ]+\.js)"/)[1];
  assert.match(
    response.headers.get("content-security-policy"),
    /script-src 'self'/,
  );
  assert.equal(
    (html.match(/<script\b/g) || []).length,
    1,
    "Only the local homepage enhancement ships.",
  );
  for (const [path, type] of [
    [css, /text\/css/],
    [script, /(javascript|ecmascript)/],
  ]) {
    const asset = await fetch(`${base}${path}`, {
      headers: { "Accept-Encoding": "gzip" },
    });
    assert.equal(asset.status, 200);
    assert.match(asset.headers.get("content-type"), type);
    assert.match(asset.headers.get("cache-control"), /immutable/);
    assert.equal(asset.headers.get("content-encoding"), "gzip");
    assert.equal(asset.headers.get("x-content-type-options"), "nosniff");
  }
  const stylesheet = await (await fetch(`${base}${css}`)).text();
  const hero = stylesheet.match(
    /\/assets\/india-night-2560-[A-Za-z0-9_-]+\.avif/,
  )[0];
  const picture = await fetch(`${base}${hero}`);
  assert.equal(picture.status, 200);
  assert.match(picture.headers.get("content-type"), /image\/avif/);
  assert.match(picture.headers.get("cache-control"), /immutable/);
  for (const path of [
    "/missing-page",
    "/assets/missing.js",
    "/assets/missing.avif",
    "/api",
    "/ws",
    "/.env",
  ]) {
    assert.equal(
      (await fetch(`${base}${path}`)).status,
      404,
      `Unexpected public resource: ${path}`,
    );
  }
  assert.match(await (await fetch(`${base}/robots.txt`)).text(), /User-agent:/);
  // Check the actual static page against the CSP/cache/static-hosting boundary too.
  const browser = await chromium.launch();
  try {
    const page = await browser.newPage({
      viewport: { width: 1280, height: 900 },
    });
    await page.emulateMedia({ reducedMotion: "no-preference" });
    const errors = [];
    page.on("pageerror", (error) => errors.push(error.message));
    page.on("console", (message) => {
      if (message.type() === "error") errors.push(message.text());
    });
    await page.goto(`${base}/?light=night`);
    assert.equal(
      await page
        .getByRole("link", { name: "Download KNet Desktop", exact: true })
        .getAttribute("href"),
      "https://github.com/devuloopers/KNet/releases",
    );
    assert(await page.getByRole("radio", { name: "Night" }).isChecked());
    await page.getByText("Day", { exact: true }).click();
    assert(await page.getByRole("radio", { name: "Day" }).isChecked());
    await page.waitForFunction(
      () =>
        getComputedStyle(document.querySelector(".sunrise")).opacity === "1",
    );
    await page.evaluate(() => {
      const launch = document.querySelector("[data-launch]");
      window.scrollTo({
        top: launch.offsetHeight - innerHeight - 2,
        behavior: "instant",
      });
    });
    await page.waitForFunction(
      () =>
        getComputedStyle(document.querySelector("[data-traffic-preview]"))
          .opacity === "1",
    );
    const demo = page.locator("[data-traffic-preview]");
    await demo.getByRole("button", { name: "Add to Intercepts" }).click();
    assert.match(
      await demo.getByRole("status").innerText(),
      /Prefilled breakpoint rule/,
    );
    await page.emulateMedia({ reducedMotion: "reduce" });
    await page.waitForFunction(
      () =>
        !document.querySelector("[data-launch]").hasAttribute("data-motion"),
    );
    await page.evaluate(() => window.scrollTo({ top: 0, behavior: "instant" }));
    await mkdir("test-results/container", { recursive: true });
    await page.screenshot({
      path: "test-results/container/homepage-desktop.png",
      fullPage: true,
    });
    await page.setViewportSize({ width: 375, height: 812 });
    await page.screenshot({
      path: "test-results/container/homepage-mobile.png",
      fullPage: true,
    });
    assert.equal(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
      true,
    );
    assert.deepEqual(
      errors,
      [],
      "Production CSP and static rendering must not emit browser errors.",
    );
  } finally {
    await browser.close();
  }
  console.log(
    "Production container checks passed: non-root/read-only runtime, health, headers, compression, caching, six 404 boundaries and the galaxy homepage under CSP.",
  );
} finally {
  docker(["rm", "--force", container]);
}
