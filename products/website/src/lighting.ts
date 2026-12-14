const previewHours = { dawn: 6.5, day: 12, dusk: 18.5, night: 23 } as const;

// Hour, sunlight, solar elevation, warm glow, moonlight and horizontal offset.
const lighting = [
  [0, 0, 0, 0, 1, 0],
  [5, 0, 0, 0, 1, -4],
  [6.5, 0.72, 0.17, 1, 0.3, -4],
  [9.5, 1, 1, 0.07, 0, 0],
  [15.5, 1, 1, 0.07, 0, 1],
  [18.5, 0.76, 0.12, 1, 0.25, 4],
  [20.25, 0, 0, 0, 1, 4],
  [24, 0, 0, 0, 1, 0],
] as const;

/** Matches the scene to the browser clock until a visitor selects a mode for this page. */
export function enhanceLighting(
  root: ParentNode,
  launch: HTMLElement,
  signal: AbortSignal,
) {
  const control = root.querySelector<HTMLFieldSetElement>(
    "[data-lighting-control]",
  );
  if (!control) return;
  const modes = [
    ...control.querySelectorAll<HTMLInputElement>(
      'input[name="galaxy-lighting"]',
    ),
  ];
  const requested = new URLSearchParams(location.search).get("light");
  let previewTime =
    requested && Object.hasOwn(previewHours, requested)
      ? previewHours[requested as keyof typeof previewHours]
      : undefined;

  function update() {
    const now = new Date();
    const hour = previewTime ?? now.getHours() + now.getMinutes() / 60;
    const next = lighting.findIndex(([time]) => time > hour);
    const [start, ...from] = lighting[next - 1]!;
    const [end, ...to] = lighting[next]!;
    const progress = (hour - start) / (end - start);
    const blend = progress * progress * (3 - 2 * progress);
    const [sun, elevation, warmth, moon, position] = from.map(
      (value, index) => value + (to[index]! - value) * blend,
    ) as [number, number, number, number, number];
    launch.style.setProperty("--sunlight", String(sun));
    launch.style.setProperty("--solar-elevation", String(elevation));
    launch.style.setProperty("--solar-warmth", String(warmth));
    launch.style.setProperty("--moonlight", String(moon));
    launch.style.setProperty("--solar-offset", `${position}%`);
    const selectedMode = sun >= moon ? "day" : "night";
    for (const mode of modes) mode.checked = mode.value === selectedMode;
  }

  for (const mode of modes) {
    mode.addEventListener(
      "change",
      () => {
        previewTime =
          mode.value === "day" ? previewHours.day : previewHours.night;
        update();
      },
      { signal },
    );
  }

  update();
  control.hidden = false;
  let animationFrame = requestAnimationFrame(() => {
    animationFrame = requestAnimationFrame(() => {
      control.setAttribute("data-animated", "");
      launch.setAttribute("data-lighting-ready", "");
    });
  });
  const timer = window.setInterval(() => {
    if (previewTime === undefined) update();
  }, 60_000);
  document.addEventListener(
    "visibilitychange",
    () => {
      if (!document.hidden && previewTime === undefined) update();
    },
    { signal },
  );
  signal.addEventListener(
    "abort",
    () => {
      cancelAnimationFrame(animationFrame);
      window.clearInterval(timer);
      control.hidden = true;
      control.removeAttribute("data-animated");
      launch.removeAttribute("data-lighting-ready");
    },
    { once: true },
  );
}
