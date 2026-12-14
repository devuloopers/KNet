import { expect, test } from "@playwright/test";
import AxeBuilder from "@axe-core/playwright";
import { products, site } from "../../src/content/site";

for (const width of [320, 375, 768, 1024, 1440, 1920]) {
  test(`homepage fits at ${width}px`, async ({ page }, info) => {
    await page.setViewportSize({ width, height: 900 });
    const errors: string[] = [];
    page.on("pageerror", (error) => errors.push(error.message));
    await page.goto("/?light=night");
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(
      "See traffic in flight.",
    );
    await expect(page.getByRole("radio", { name: "Night" })).toBeChecked();
    await expect(
      page.getByRole("group", { name: "Get KNet" }).getByRole("link"),
    ).toHaveCount(3);
    expect(
      await page.evaluate(
        () => document.documentElement.scrollWidth <= innerWidth,
      ),
    ).toBe(true);
    const switchBounds = await page
      .getByRole("group", { name: "Galaxy lighting" })
      .boundingBox();
    expect(switchBounds?.x).toBeGreaterThanOrEqual(0);
    expect(
      (switchBounds?.x ?? 0) + (switchBounds?.width ?? 0),
    ).toBeLessThanOrEqual(width);
    expect(errors).toEqual([]);
    if ([375, 1440].includes(width)) {
      await page.screenshot({
        path: info.outputPath(`homepage-${width}.png`),
        fullPage: true,
      });
    }
  });
}

test("product links land at the existing release destinations", async ({
  page,
}) => {
  await page.goto("/");
  for (const product of products) {
    await expect(
      page.getByRole("link", { name: product.name }),
    ).toHaveAttribute("href", product.href);
  }
  await expect(
    page.getByRole("link", { name: "Docs", exact: true }),
  ).toHaveAttribute("href", site.docs);
  await expect(
    page.getByRole("link", { name: "GitHub", exact: true }),
  ).toHaveAttribute("href", site.repository);
  await page.route("https://github.com/**", (route) =>
    route.fulfill({ status: 200, body: "GitHub Releases" }),
  );
  await page.getByRole("link", { name: products[0].name }).click();
  await expect(page).toHaveURL(site.releases);
});

test("static content and downloads are available without JavaScript", async ({
  browser,
  baseURL,
}) => {
  const context = await browser.newContext({
    javaScriptEnabled: false,
    baseURL,
  });
  try {
    const page = await context.newPage();
    await page.goto("/");
    await expect(
      page.getByRole("heading", { name: "See traffic in flight." }),
    ).toBeVisible();
    await expect(page.locator(".space-scene")).toHaveCSS("opacity", "1");
    await expect(
      page.getByRole("group", { name: "Galaxy lighting" }),
    ).toBeHidden();
    await expect(
      page.getByRole("heading", {
        name: "See what happens on a slower connection.",
      }),
    ).toBeVisible();
    await expect(
      page.getByRole("link", { name: products[0].name }),
    ).toHaveAttribute("href", site.releases);
    await expect(page.locator("#feature-protected-traffic")).toContainText(
      "Protected Traffic",
    );
  } finally {
    await context.close();
  }
});

test("static metadata, assets and server boundaries", async ({
  request,
  page,
  baseURL,
}) => {
  const response = await request.get("/");
  const html = await response.text();
  expect(html).toContain('<main id="main">');
  expect(html).not.toContain("<!--app-html-->");
  expect((html.match(/<script\b/g) || []).length).toBe(1);
  expect(html).not.toMatch(/\.wasm|react-dom|kotlin-runtime/);
  expect(await (await request.get("/robots.txt")).text()).toMatch(
    /User-agent:/,
  );
  const budget = await (await request.get("/asset-budget.json")).json();
  expect(budget.defaultSceneBytes).toBeLessThanOrEqual(400 * 1024);
  expect(budget.wideSceneBytes).toBeLessThanOrEqual(600 * 1024);
  expect(budget.compressedJavaScriptAndCssBytes).toBeLessThanOrEqual(
    150 * 1024,
  );
  for (const path of [
    "/missing-page",
    "/assets/missing.js",
    "/api",
    "/ws",
    "/.env",
  ]) {
    expect((await request.get(path)).status()).toBe(404);
  }
  const urls: string[] = [];
  const failed: string[] = [];
  page.on("request", (request) => urls.push(request.url()));
  page.on("response", (result) => {
    if (result.status() >= 400) failed.push(result.url());
  });
  await page.goto("/?light=night");
  await page.waitForLoadState("load");
  await expect(page).toHaveTitle("KNet - Network Inspector & API Studio");
  expect(urls.every((address) => new URL(address).origin === baseURL)).toBe(
    true,
  );
  const wideScene = await page.evaluate(
    () =>
      matchMedia(
        "(min-resolution: 1.5dppx), (min-width: 2000px), (min-height: 1250px)",
      ).matches,
  );
  expect(
    urls.some((address) =>
      new RegExp(`india-night-${wideScene ? 3840 : 2560}-.*\\.avif$`).test(
        address,
      ),
    ),
  ).toBe(true);
  expect(failed).toEqual([]);
});

test("keyboard skip navigation, legacy feature links and magnification", async ({
  page,
  browserName,
}) => {
  await page.goto("/");
  await page.keyboard.press(browserName === "webkit" ? "Alt+Tab" : "Tab");
  await expect(
    page.getByRole("link", { name: "Skip to content" }),
  ).toBeFocused();
  await page.keyboard.press("Enter");
  await expect(page).toHaveURL(/#main$/);
  await page.goto("/#feature-api-studio");
  await expect(
    page.getByRole("heading", { name: "From capture to an editable request." }),
  ).toBeInViewport();
  await page.locator("html").evaluate((element) => {
    element.style.zoom = "2";
  });
  expect(
    await page.evaluate(
      () => document.documentElement.scrollWidth <= innerWidth,
    ),
  ).toBe(true);
});

test("capture, replay, intercept and device examples respond to normal controls", async ({
  page,
}) => {
  await page.goto("/");
  const hero = page.locator("[data-traffic-preview]");
  const interceptChoice = hero.getByRole("button", {
    name: "Add to Intercepts",
  });
  await interceptChoice.click();
  await expect(interceptChoice).toHaveAttribute("aria-pressed", "true");
  await expect(hero.getByRole("status")).toContainText(
    "Prefilled breakpoint rule",
  );
  await expect(
    hero.getByRole("link", { name: "Explore breakpoints" }),
  ).toHaveAttribute("href", "#intercepts");
  await hero.getByRole("button", { name: "Add to Network Conditions" }).click();
  await expect(hero.getByRole("status")).toContainText(
    "Prefilled Network Conditions rule",
  );
  await hero.getByRole("button", { name: "Export this item" }).click();
  await expect(hero.getByRole("status")).toContainText("Export traffic dialog");

  const replay = page.locator("#replay");
  await replay.getByRole("button", { name: "Send to API Studio" }).click();
  await expect(replay.getByRole("status")).toHaveText("Editable draft ready");
  await expect(
    replay.getByRole("button", { name: "Reset illustration" }),
  ).toBeFocused();
  await replay.getByRole("button", { name: "Reset illustration" }).click();
  await expect(replay.getByRole("status")).toHaveText("Waiting for a request");

  const intercept = page.locator("#intercepts");
  await intercept
    .getByRole("button", { name: "Response", exact: true })
    .click();
  await intercept.getByRole("button", { name: "Pause at breakpoint" }).click();
  await intercept.getByRole("button", { name: "Edit body" }).click();
  await expect(intercept.getByRole("status")).toHaveText(
    "Edits staged for body",
  );
  await intercept.getByRole("button", { name: "Forward response" }).click();
  await expect(intercept.getByRole("status")).toHaveText(
    "Edited response forwarded",
  );

  const devices = page.locator("#devices");
  await devices.getByRole("button", { name: "Device B" }).click();
  await expect(devices.getByRole("status")).toHaveText(
    "Viewing Device B’s traffic",
  );
  const network = page.locator("#conditions");
  await network.getByRole("button", { name: "Limit bandwidth" }).click();
  await expect(network.getByRole("status")).toHaveText(
    "Limited bandwidth extends transfer time",
  );
  await page
    .locator("#toolkit")
    .getByRole("button", { name: "Text Diff" })
    .click();
  await expect(page.locator("#toolkit")).toContainText("Side-by-side changes");
});

test("accessibility landmarks and contrast", async ({ page }) => {
  await page.goto("/?light=night");
  const results = await new AxeBuilder({ page })
    .withTags(["wcag2a", "wcag2aa", "wcag21aa"])
    .analyze();
  expect(results.violations).toEqual([]);
});
