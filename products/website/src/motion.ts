const clamp = (value: number) => Math.max(0, Math.min(1, value));

function ease(start: number, end: number, progress: number) {
  const position = clamp((progress - start) / (end - start));
  return position * position * (3 - 2 * position);
}

function horizonAt(x: number) {
  // The horizon in the artwork follows this arc in normalized image coordinates.
  return 0.773 - 0.583 * x + 0.614 * x * x;
}

/** Drives hero parallax and the Traffic reveal, pausing the traffic loops offscreen. */
export function enhanceMotion(
  root: ParentNode,
  launch: HTMLElement,
  signal: AbortSignal,
) {
  const stage = launch.querySelector<HTMLElement>(".launch-stage");
  const art = stage?.querySelector<HTMLElement>(".space-art");
  const sky = art?.querySelector<HTMLElement>(".star-field");
  const planet = art?.querySelector<HTMLElement>(".planet");
  const sun = planet?.querySelector<HTMLElement>(".sunrise");
  const moon = stage?.querySelector<HTMLElement>(".moon");
  const intro = stage?.querySelector<HTMLElement>(".hero-intro");
  const product = stage?.querySelector<HTMLElement>("[data-traffic-preview]");
  const orbit = stage?.querySelector<HTMLElement>(".traffic-orbit");
  const background = root.querySelector<HTMLElement>(".page-galaxy");
  if (!stage || !art || !sky || !planet || !sun || !moon || !intro || !product)
    return;

  if (orbit) {
    const visibility = new IntersectionObserver(([entry]) => {
      if (entry) orbit.toggleAttribute("data-offscreen", !entry.isIntersecting);
    });
    visibility.observe(orbit);
    signal.addEventListener("abort", () => visibility.disconnect(), {
      once: true,
    });
  }

  const motion = matchMedia("(prefers-reduced-motion: no-preference)");
  const stickyViewport = matchMedia("(min-height: 550px)");
  const compact = matchMedia("(max-width: 760px)");
  let frame = 0;
  let width = 0;
  let height = 0;
  let artWidth = 0;
  let start = 0;
  let travel = 1;
  let pageDistance = 1;
  let skyZoom = 0;
  let planetZoom = 0;
  let skyTravelX = 0;
  let planetTravelX = 0;
  let planetTravelY = 0;
  let lastProgress = -1;
  let lastPageDepth = -1;

  const update = () => {
    frame = 0;
    const scroll = window.scrollY;
    const end = start + travel;
    // The galaxy behind the sticky hero starts moving once it is revealed.
    const pageDepth = clamp((scroll - end) / pageDistance);
    if (pageDepth !== lastPageDepth) {
      background?.style.setProperty("--page-depth", String(pageDepth));
      lastPageDepth = pageDepth;
    }

    const progress = clamp((scroll - start) / travel);
    if (progress === lastProgress) return;
    lastProgress = progress;
    const sweep = ease(0, 0.82, progress);
    const rise = ease(0.07, 0.63, progress);
    const departure = ease(0.02, 0.48, progress);
    const arrival = ease(0.28, 0.96, progress);
    const moonProgress = ease(0.04, 0.9, progress);
    const narrow = compact.matches;

    // Move pre-painted layers and write only to the elements that consume these values.
    sky.style.transform = `translate3d(${-skyTravelX * sweep}px, ${-height * 0.058 * sweep}px, 0) scale(${1 + skyZoom * sweep})`;
    planet.style.transform = `translate3d(${-planetTravelX * sweep}px, ${-planetTravelY * sweep}px, 0) scale(${1 + planetZoom * sweep})`;
    sun.style.setProperty(
      "--sun-shift",
      `${-artWidth * (narrow ? 0.03 : 0.07) * sweep}px`,
    );
    sun.style.setProperty("--sun-lift", `${-23 - rise * 56}%`);
    sun.style.setProperty("--sun-progress", String(sweep));
    moon.style.translate = `calc(-50% + ${width * (narrow ? 0.06 : 0.035) * moonProgress}px) calc(-50% + ${height * (narrow ? 0.11 : -0.15) * moonProgress}px)`;
    moon.style.scale = String(1 + 0.12 * moonProgress);
    moon.style.rotate = `${-14 + 12 * moonProgress}deg`;
    intro.style.transform = `translate3d(0, ${-height * 0.24 * departure}px, 0) scale(${1 + departure * 0.09})`;
    intro.style.opacity = String(1 - ease(0.08, 0.43, progress));
    product.style.transform = `translateY(-50%) perspective(1200px) translate3d(0, ${height * (narrow ? 0.48 : 0.57) * (1 - arrival)}px, 0) rotateX(${13 * (1 - arrival)}deg) scale(${0.78 + arrival * 0.22})`;
    product.style.opacity = String(ease(0.12, 0.72, progress));

    const phase = progress < 0.52 ? "intro" : "product";
    if (launch.dataset.phase !== phase) launch.dataset.phase = phase;
  };

  function requestUpdate() {
    if (!frame) frame = requestAnimationFrame(update);
  }

  function measurePage() {
    pageDistance = Math.max(
      1,
      document.documentElement.scrollHeight -
        window.innerHeight -
        start -
        travel,
    );
  }

  const pageSize = new ResizeObserver(() => {
    measurePage();
    requestUpdate();
  });

  const measure = () => {
    const bounds = art.getBoundingClientRect();
    artWidth = bounds.width;
    width = stage.clientWidth;
    height = stage.clientHeight;
    start = launch.getBoundingClientRect().top + window.scrollY;
    travel = Math.max(1, launch.offsetHeight - height);
    measurePage();
    planetTravelY = Math.max(
      height * 0.31,
      compact.matches ? art.offsetHeight * 0.36 : 0,
    );
    const styles = getComputedStyle(art);
    const sourceWidth = Number(
      styles.getPropertyValue("--scene-texture-width"),
    );
    const availableZoom = Math.max(
      0,
      sourceWidth / (artWidth * window.devicePixelRatio) - 1,
    );
    skyZoom = Math.min(0.08, availableZoom);
    planetZoom = Math.min(0.14, availableZoom);

    // Constrain panning to the available overscan so the image cannot expose a hard edge.
    const anchor = parseFloat(styles.getPropertyValue("--art-center")) / 100;
    const rightWidth = artWidth * (1 - anchor);
    const overscan = Math.max(
      0,
      bounds.right - stage.getBoundingClientRect().right,
    );
    skyTravelX = Math.min(width * 0.073, overscan + rightWidth * skyZoom);
    planetTravelX = Math.min(width * 0.055, overscan + rightWidth * planetZoom);

    // The gradients stay attached to the artwork. Their anchors only change with the scene size.
    const sunX =
      (width * (compact.matches ? 0.72 : 0.81) - bounds.left) / artWidth;
    const moonX =
      (width * (compact.matches ? 0.12 : 0.125) - bounds.left) / artWidth;
    launch.style.setProperty("--sun-x", `${sunX * 100}%`);
    launch.style.setProperty("--sun-horizon", `${horizonAt(sunX) * 100}%`);
    launch.style.setProperty("--moonlight-x", `${moonX * 100}%`);
    launch.style.setProperty(
      "--moonlight-horizon",
      `${horizonAt(moonX) * 100}%`,
    );

    lastProgress = -1;
    if (frame) cancelAnimationFrame(frame);
    update();
  };

  const stop = () => {
    if (frame) cancelAnimationFrame(frame);
    frame = 0;
    lastProgress = -1;
    lastPageDepth = -1;
    pageSize.disconnect();
    window.removeEventListener("scroll", requestUpdate);
    window.removeEventListener("resize", measure);
    launch.removeAttribute("data-motion");
    launch.removeAttribute("data-phase");
    for (const property of [
      "--sun-x",
      "--sun-horizon",
      "--moonlight-x",
      "--moonlight-horizon",
    ])
      launch.style.removeProperty(property);
    sky.style.removeProperty("transform");
    planet.style.removeProperty("transform");
    for (const property of ["--sun-shift", "--sun-lift", "--sun-progress"])
      sun.style.removeProperty(property);
    moon.style.removeProperty("translate");
    moon.style.removeProperty("scale");
    moon.style.removeProperty("rotate");
    intro.style.removeProperty("transform");
    intro.style.removeProperty("opacity");
    product.style.removeProperty("transform");
    product.style.removeProperty("opacity");
    background?.style.removeProperty("--page-depth");
  };

  function configure() {
    stop();
    if (!motion.matches || !stickyViewport.matches) return;
    launch.setAttribute("data-motion", "");
    measure();
    pageSize.observe(document.body);
    window.addEventListener("scroll", requestUpdate, { passive: true });
    window.addEventListener("resize", measure);
  }

  motion.addEventListener("change", configure, { signal });
  stickyViewport.addEventListener("change", configure, { signal });
  signal.addEventListener("abort", stop, { once: true });
  configure();
}
