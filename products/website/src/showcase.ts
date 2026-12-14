import { enhanceDemos } from "./demos";
import { enhanceLighting } from "./lighting";
import { enhanceMotion } from "./motion";
import { enhanceOpening } from "./opening";

/** One enhancement lifetime owns the homepage's local browser behavior. */
export function enhanceWebsite(root: ParentNode = document): () => void {
  const launch = root.querySelector<HTMLElement>("[data-launch]");
  if (!launch || launch.hasAttribute("data-enhanced")) return () => {};
  const controller = new AbortController();
  launch.setAttribute("data-enhanced", "");
  enhanceLighting(root, launch, controller.signal);
  enhanceMotion(root, launch, controller.signal);
  enhanceOpening(launch, controller.signal);
  enhanceDemos(root, controller.signal);
  return () => {
    controller.abort();
    launch.removeAttribute("data-enhanced");
  };
}

if (typeof document !== "undefined") enhanceWebsite();
