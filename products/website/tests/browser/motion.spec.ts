import { expect, test } from "@playwright/test";

const noonInIndia = new Date("2026-12-14T06:30:00Z");

test("the opening keeps the hero and navigation steady while the artwork loads", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.emulateMedia({ reducedMotion: "no-preference" });

  let releaseScript!: () => void;
  let releaseArtwork!: () => void;
  const script = new Promise<void>((resolve) => {
    releaseScript = resolve;
  });
  const artwork = new Promise<void>((resolve) => {
    releaseArtwork = resolve;
  });
  await page.route(/\/assets\/index-.*\.js$/, async (route) => {
    await script;
    await route.continue();
  });
  await page.route(/\/assets\/india-(day|night)-.*\.avif$/, async (route) => {
    await artwork;
    await route.continue();
  });

  try {
    await page.goto("/?light=day", { waitUntil: "commit" });
    const heading = page.getByRole("heading", { level: 1 });
    const nav = page.locator(".nav-links");
    const hero = page.locator("[data-launch]");
    const scene = hero.locator(".space-scene");
    const copy = hero.locator(".hero-copy");
    await expect(heading).toBeVisible();
    await expect(
      page.getByRole("link", { name: "Download KNet Desktop" }),
    ).toBeVisible();
    await expect(scene).toHaveCSS("opacity", "0.12");
    await copy.evaluate(async (element) => {
      await document.fonts.load('700 32px "Space Grotesk"');
      await Promise.all(
        element.getAnimations().map((animation) => animation.finished),
      );
    });
    const before = {
      heading: await heading.boundingBox(),
      nav: await nav.boundingBox(),
    };

    releaseScript();
    await expect(hero).toHaveAttribute("data-motion", "");
    await expect(page.getByRole("radio", { name: "Day" })).toBeChecked();
    await expect(scene).toHaveCSS("opacity", "0.12");
    expect({
      heading: await heading.boundingBox(),
      nav: await nav.boundingBox(),
    }).toEqual(before);

    releaseArtwork();
    await expect(hero).toHaveAttribute("data-art-ready", "");
    await expect(scene).toHaveCSS("transition-duration", "0.62s");
    await expect(scene).toHaveCSS("opacity", "1");
    await page.emulateMedia({ reducedMotion: "reduce" });
    await expect(copy).toHaveCSS("animation-name", "none");
    await expect(scene).toHaveCSS("transition-duration", "0s");
  } finally {
    releaseScript();
    releaseArtwork();
  }
});

test("the browser clock selects lighting and a choice lasts for the current visit", async ({
  browser,
  baseURL,
}) => {
  for (const [timezoneId, expected] of [
    ["Asia/Kolkata", "Day"],
    ["America/Los_Angeles", "Night"],
  ]) {
    const context = await browser.newContext({
      timezoneId,
      baseURL,
      reducedMotion: "reduce",
    });
    try {
      const page = await context.newPage();
      await page.clock.setFixedTime(noonInIndia);
      await page.goto("/");
      await expect(page.getByRole("radio", { name: expected })).toBeChecked();
      await expect(page.getByRole("radio")).toHaveCount(2);
      const other = expected === "Day" ? "Night" : "Day";
      await page.getByText(other, { exact: true }).click();
      await expect(page.getByRole("radio", { name: other })).toBeChecked();
      await page.reload();
      await expect(page.getByRole("radio", { name: expected })).toBeChecked();
    } finally {
      await context.close();
    }
  }
});

test("night and day artwork, slide indicator and arrow-key control", async ({
  page,
}) => {
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/?light=night");
  const control = page.getByRole("group", { name: "Galaxy lighting" });
  await expect(control).toHaveAttribute("data-animated", "");
  await expect(page.getByRole("radio", { name: "Night" })).toBeChecked();
  await page.getByRole("radio", { name: "Night" }).press("ArrowLeft");
  await expect(page.getByRole("radio", { name: "Day" })).toBeChecked();
  await expect
    .poll(() =>
      control.evaluate(
        (element) => getComputedStyle(element, "::before").transform,
      ),
    )
    .toBe("matrix(1, 0, 0, 1, 0, 0)");
  await expect
    .poll(() =>
      page
        .locator(".moon")
        .evaluate((element) => getComputedStyle(element).opacity),
    )
    .toBe("0");
  await expect
    .poll(() =>
      page
        .locator(".sunrise")
        .evaluate((element) => getComputedStyle(element).opacity),
    )
    .toBe("1");
  expect(
    await control.evaluate(
      (element) => getComputedStyle(element, "::before").transitionDuration,
    ),
  ).toBe("0.26s");
});

test("sample traffic loops on desktop and simplifies on mobile and reduced motion", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/?light=night");

  const orbit = page.locator(".traffic-orbit");
  const paths = orbit.locator(".traffic-flight:visible");
  await expect(orbit).toHaveAttribute("aria-hidden", "true");
  await expect(orbit).toHaveCSS("pointer-events", "none");
  await expect(paths).toHaveCount(12);

  const catalog = orbit.locator('[data-route="catalog"]');
  const flight = await catalog.evaluate(async (element) => {
    const animation = element.getAnimations()[0];
    if (!animation?.effect)
      throw new Error("Missing catalog satellite animation");
    animation.pause();
    await animation.ready;
    const { duration, iterations } = animation.effect.getComputedTiming();
    animation.currentTime = 0;
    const start = getComputedStyle(element).transform;
    animation.currentTime = 4500;
    const next = getComputedStyle(element).transform;
    animation.currentTime = Number(duration);
    return {
      loops: iterations === Infinity,
      moves: next !== start,
      repeats: getComputedStyle(element).transform === start,
    };
  });
  expect(flight).toEqual({ loops: true, moves: true, repeats: true });

  await page.setViewportSize({ width: 390, height: 844 });
  await expect(paths).toHaveCount(6);
  await page.emulateMedia({ reducedMotion: "reduce" });
  await expect(paths).toHaveCount(3);
  await expect(catalog).toHaveCSS("animation-name", "none");
  await expect(
    page.getByRole("link", { name: "Download KNet Desktop" }),
  ).toBeVisible();
});

test("traffic labels leave the hero copy and download buttons clear in a short window", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1024, height: 600 });
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/");
  await expect(page.locator("[data-launch]")).toHaveAttribute(
    "data-motion",
    "",
  );

  const overlaps = await page
    .locator(".traffic-orbit")
    .evaluate(async (orbit) => {
      await document.fonts.ready;
      const labels = Array.from(orbit.querySelectorAll(".traffic-label"));
      const animations = orbit.getAnimations({ subtree: true });
      animations.forEach((animation) => animation.pause());
      await Promise.all(animations.map((animation) => animation.ready));

      const heroContent = document.querySelectorAll(
        ".hero h1, .hero-lead, .hero-actions, .platforms, .hero-workflows",
      );
      const bounds = Array.from(heroContent, (element) => {
        const text = document.createRange();
        text.selectNodeContents(element);
        return Array.from(text.getClientRects());
      }).flat();

      for (let time = 0; time <= 45000; time += 500) {
        animations.forEach((animation) => {
          animation.currentTime = time;
        });
        for (const label of labels) {
          if (Number(getComputedStyle(label.parentElement!).opacity) < 0.3)
            continue;
          const { left, right, top, bottom } = label.getBoundingClientRect();
          if (
            bounds.some(
              (rect) =>
                left < rect.right &&
                right > rect.left &&
                top < rect.bottom &&
                bottom > rect.top,
            )
          ) {
            return label.textContent;
          }
        }
      }
      return null;
    });
  expect(overlaps).toBeNull();
});

test("scroll moves the artwork and suspends the traffic loops below the hero", async ({
  page,
}) => {
  await page.setViewportSize({ width: 1440, height: 900 });
  await page.emulateMedia({ reducedMotion: "no-preference" });
  await page.goto("/?light=day");

  const hero = page.locator("[data-launch]");
  const earth = hero.locator(".planet");
  const satellite = hero.locator('[data-route="catalog"]');
  await expect(hero).toHaveAttribute("data-motion", "");
  const initialTransform = await earth.evaluate(
    (element) => getComputedStyle(element).transform,
  );
  const lighting = () =>
    earth.evaluate((element) => {
      const style = getComputedStyle(element);
      return [
        style.getPropertyValue("--sun-spot"),
        style.getPropertyValue("--moon-spot"),
      ];
    });
  const lightAnchors = await lighting();
  await page.evaluate(() => window.scrollTo({ top: 300, behavior: "instant" }));
  await expect(earth).not.toHaveCSS("transform", initialTransform);
  expect(await lighting()).toEqual(lightAnchors);
  await expect(satellite).toHaveCSS("animation-play-state", "running");

  await hero.evaluate((element) => {
    window.scrollTo({
      top: window.scrollY + element.getBoundingClientRect().bottom + 40,
      behavior: "instant",
    });
  });
  await expect(satellite).toHaveCSS("animation-play-state", "paused");
  await page.evaluate(() => window.scrollTo({ top: 0, behavior: "instant" }));
  await expect(satellite).toHaveCSS("animation-play-state", "running");
});

for (const viewport of [
  { width: 1440, height: 900 },
  { width: 390, height: 844 },
]) {
  test(`the Traffic frame fades in with scrolling at ${viewport.width}px`, async ({
    page,
  }) => {
    await page.setViewportSize(viewport);
    await page.emulateMedia({ reducedMotion: "no-preference" });
    await page.goto("/?light=night");
    const launch = page.locator("[data-launch]");
    const preview = page.locator("[data-traffic-preview]");
    await expect(launch).toHaveAttribute("data-motion", "");
    await expect(preview).toHaveCSS("opacity", "0");
    async function scrollToPhase(fraction: number) {
      await launch.evaluate((element, fraction) => {
        const stage = element.querySelector(".launch-stage")!;
        window.scrollTo({
          top:
            window.scrollY +
            element.getBoundingClientRect().top +
            (element.clientHeight - stage.clientHeight) * fraction,
          behavior: "instant",
        });
      }, fraction);
    }
    await scrollToPhase(0.4);
    await expect
      .poll(() =>
        preview.evaluate((element) =>
          Number(getComputedStyle(element).opacity),
        ),
      )
      .toBeGreaterThan(0.05);
    expect(
      await preview.evaluate((element) =>
        Number(getComputedStyle(element).opacity),
      ),
    ).toBeLessThan(1);
    await scrollToPhase(0.98);
    await expect(preview).toHaveCSS("opacity", "1");
    await expect(page.locator(".moon")).toHaveCSS("rotate", "-2deg");
    const stageCenter = viewport.width <= 760 ? 0.55 : 0.5;
    const previewCenterError = await preview.evaluate((element, center) => {
      const previewBounds = element.getBoundingClientRect();
      const stageBounds = element
        .closest(".launch-stage")!
        .getBoundingClientRect();
      return Math.abs(
        previewBounds.top +
          previewBounds.height / 2 -
          (stageBounds.top + stageBounds.height * center),
      );
    }, stageCenter);
    expect(previewCenterError).toBeLessThan(2);
    await preview.getByRole("button", { name: "Add to Intercepts" }).click();
    await expect(preview.getByRole("status")).toContainText(
      "Prefilled breakpoint rule",
    );
    await scrollToPhase(0);
    await expect(preview).toHaveCSS("opacity", "0");
    await page.emulateMedia({ reducedMotion: "reduce", colorScheme: "light" });
    await expect(launch).not.toHaveAttribute("data-motion");
    await expect(preview).toHaveCSS("opacity", "1");
    await expect(page.locator("html")).toHaveCSS(
      "background-color",
      "rgb(11, 16, 22)",
    );
  });
}
