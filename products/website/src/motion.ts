const clamp = (value: number) => Math.max(0, Math.min(1, value));

function ease(start: number, end: number, progress: number) {
  const position = clamp((progress - start) / (end - start));
  return position * position * (3 - 2 * position);
}

function horizonAt(x: number) {
  // The horizon in the artwork follows this arc in normalized image coordinates.
  return 0.773 - 0.583 * x + 0.614 * x * x;
}

/** Drives the galaxy and Traffic reveal on scroll, with static layout for reduced motion. */
export function enhanceMotion(
  root: ParentNode,
  launch: HTMLElement,
  signal: AbortSignal,
) {
  const stage = launch.querySelector<HTMLElement>(".launch-stage");
  const art = stage?.querySelector<HTMLElement>(".space-art");
  const background = root.querySelector<HTMLElement>(".page-galaxy");
  if (!stage || !art) return;
  const motion = matchMedia("(prefers-reduced-motion: no-preference)");
  const stickyViewport = matchMedia("(min-height: 550px)");
  const compact = matchMedia("(max-width: 760px)");
  let frame = 0;
  let width = 0;
  let height = 0;
  let start = 0;
  let travel = 1;
  let skyZoom = 0;
  let planetZoom = 0;
  let skyTravelX = 0;
  let planetTravelX = 0;
  let planetTravelY = 0;
  let moonStartX = 0;
  let moonTravelX = 0;

  function update() {
    frame = 0;
    const progress = clamp((window.scrollY - start) / travel);
    const sweep = ease(0, 0.82, progress);
    const rise = ease(0.07, 0.63, progress);
    const departure = ease(0.02, 0.48, progress);
    const arrival = ease(0.28, 0.96, progress);
    const moon = ease(0.04, 0.9, progress);
    const moonlightX = moonStartX + moonTravelX * moon;

    for (const [property, value] of Object.entries({
      "--sky-x": `${-skyTravelX * sweep}px`,
      "--sky-y": `${-height * 0.058 * sweep}px`,
      "--sky-scale": 1 + skyZoom * sweep,
      "--planet-x": `${-planetTravelX * sweep}px`,
      "--planet-y": `${-planetTravelY * sweep}px`,
      "--planet-scale": 1 + planetZoom * sweep,
      "--sun-lift": `${-23 - rise * 56}%`,
      "--light-progress": sweep,
      "--moonlight-x": `${moonlightX * 100}%`,
      "--moonlight-horizon": `${horizonAt(moonlightX) * 100}%`,
      "--moon-x": `${width * (compact.matches ? 0.06 : 0.035) * moon}px`,
      "--moon-y": `${height * (compact.matches ? 0.11 : -0.15) * moon}px`,
      "--moon-scale": 1 + 0.12 * moon,
      "--moon-angle": `${-14 + 12 * moon}deg`,
      "--intro-y": `${-height * 0.24 * departure}px`,
      "--intro-scale": 1 + departure * 0.09,
      "--intro-opacity": 1 - ease(0.08, 0.43, progress),
      "--product-y": `${height * (compact.matches ? 0.48 : 0.57) * (1 - arrival)}px`,
      "--product-scale": 0.78 + arrival * 0.22,
      "--product-tilt": `${13 * (1 - arrival)}deg`,
      "--product-reveal": ease(0.12, 0.72, progress),
    }))
      launch.style.setProperty(property, String(value));
    const phase = progress < 0.52 ? "intro" : "product";
    if (launch.dataset.phase !== phase) launch.dataset.phase = phase;
    const distance = Math.max(
      1,
      document.documentElement.scrollHeight - window.innerHeight,
    );
    background?.style.setProperty(
      "--page-depth",
      String(clamp(window.scrollY / distance)),
    );
  }

  function requestUpdate() {
    if (!frame) frame = requestAnimationFrame(update);
  }

  function measure() {
    const bounds = art!.getBoundingClientRect();
    width = stage!.clientWidth;
    height = stage!.clientHeight;
    start = launch.getBoundingClientRect().top + window.scrollY;
    travel = Math.max(1, launch.offsetHeight - height);
    planetTravelY = Math.max(
      height * 0.31,
      compact.matches ? art!.offsetHeight * 0.36 : 0,
    );
    const styles = getComputedStyle(art!);
    const sourceWidth = Number(
      styles.getPropertyValue("--scene-texture-width"),
    );
    const availableZoom = Math.max(
      0,
      sourceWidth / (bounds.width * window.devicePixelRatio) - 1,
    );
    skyZoom = Math.min(0.08, availableZoom);
    planetZoom = Math.min(0.14, availableZoom);

    // Constrain panning to the available overscan so the image cannot expose a hard edge.
    const anchor = parseFloat(styles.getPropertyValue("--art-center")) / 100;
    const rightWidth = bounds.width * (1 - anchor);
    const overscan = Math.max(
      0,
      bounds.right - stage!.getBoundingClientRect().right,
    );
    skyTravelX = Math.min(width * 0.073, overscan + rightWidth * skyZoom);
    planetTravelX = Math.min(width * 0.055, overscan + rightWidth * planetZoom);

    const sunX =
      (width * (compact.matches ? 0.72 : 0.81) - bounds.left) / bounds.width;
    moonStartX =
      (width * (compact.matches ? 0.12 : 0.125) - bounds.left) / bounds.width;
    moonTravelX = (width * (compact.matches ? 0.06 : 0.035)) / bounds.width;
    launch.style.setProperty("--sun-x", `${sunX * 100}%`);
    launch.style.setProperty("--sun-horizon", `${horizonAt(sunX) * 100}%`);
    if (frame) cancelAnimationFrame(frame);
    update();
  }

  function stop() {
    if (frame) cancelAnimationFrame(frame);
    frame = 0;
    window.removeEventListener("scroll", requestUpdate);
    window.removeEventListener("resize", measure);
    launch.removeAttribute("data-motion");
    launch.removeAttribute("data-phase");
    for (const property of [
      "--light-progress",
      "--sun-x",
      "--sun-horizon",
      "--sun-lift",
      "--moonlight-x",
      "--moonlight-horizon",
    ]) {
      launch.style.removeProperty(property);
    }
    background?.style.removeProperty("--page-depth");
  }

  function configure() {
    stop();
    if (!motion.matches || !stickyViewport.matches) return;
    launch.setAttribute("data-motion", "");
    measure();
    window.addEventListener("scroll", requestUpdate, { passive: true });
    window.addEventListener("resize", measure);
  }

  motion.addEventListener("change", configure, { signal });
  stickyViewport.addEventListener("change", configure, { signal });
  signal.addEventListener("abort", stop, { once: true });
  configure();
}
