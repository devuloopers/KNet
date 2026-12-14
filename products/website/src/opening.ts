/** Reveals the responsive hero artwork after its textures are ready or the soft-loading window ends. */
export function enhanceOpening(launch: HTMLElement, signal: AbortSignal) {
  let fallback = 0;
  const reveal = () => {
    clearTimeout(fallback);
    launch.setAttribute("data-art-ready", "");
  };
  signal.addEventListener(
    "abort",
    () => {
      clearTimeout(fallback);
      launch.removeAttribute("data-art-ready");
    },
    { once: true },
  );
  if (
    !matchMedia(
      "(scripting: enabled) and (prefers-reduced-motion: no-preference)",
    ).matches
  ) {
    reveal();
    return;
  }

  // Read the same URLs the stylesheet chose for this viewport and display density.
  const styles = getComputedStyle(launch);
  const textures = ["--earth-day-image", "--earth-night-image"].map(
    (property) => {
      const url = /^url\(["']?(.*?)["']?\)$/.exec(
        styles.getPropertyValue(property).trim(),
      )?.[1];
      if (!url) return;
      const image = new Image();
      image.src = url;
      return image.decode();
    },
  );

  fallback = window.setTimeout(reveal, 2400);
  void Promise.allSettled(textures).then(() => {
    if (!signal.aborted) reveal();
  });
}
