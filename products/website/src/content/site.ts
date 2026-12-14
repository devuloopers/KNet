const repository = "https://github.com/devuloopers/KNet";
const docs = `${repository}/blob/master/docs`;

/** Public destinations for the three KNet products. */
export const site = {
  name: "KNet",
  repository,
  docs: `${docs}/README.md`,
  releases: `${repository}/releases`,
  marketplace: "https://plugins.jetbrains.com/plugin/37039-knet",
  capabilityMatrix: `${repository}#protocol-capability-matrix`,
  protectedTraffic: `${docs}/automatic_tls_fallback.md`,
} as const;

/** Ordered hero links preserve a distinct destination and accessible product name. */
export const products = [
  { label: "Desktop", name: "Download KNet Desktop", href: site.releases },
  {
    label: "IDE plugin",
    name: "Get the KNet IDE plugin",
    href: site.marketplace,
  },
  { label: "Companion", name: "Download KNet Companion", href: site.releases },
] as const;

/** Shared content for the interactive Traffic action example and its accessible result. */
export const trafficActions = {
  studio: {
    label: "Send to API Studio",
    symbol: "↗",
    title: "Editable API Studio draft",
    description:
      "The captured method, URL, headers, and body are ready to review and send.",
    link: { label: "Explore API Studio", href: "#replay" },
  },
  intercept: {
    label: "Add to Intercepts",
    symbol: "Ⅱ",
    title: "Prefilled breakpoint rule",
    description:
      "Review the match criteria from the captured request, then save the rule and enable Intercepts.",
    link: { label: "Explore breakpoints", href: "#intercepts" },
  },
  conditions: {
    label: "Add to Network Conditions",
    symbol: "≋",
    title: "Prefilled Network Conditions rule",
    description:
      "Review the destination and choose the latency or bandwidth profile before saving.",
  },
  export: {
    label: "Export this item",
    symbol: "⇩",
    title: "Export traffic dialog",
    description:
      "Choose the format and export options for the clicked item or its selected group.",
  },
} as const;

/** Static descriptions and links for the main product workflows. */
export const chapters = {
  traffic: {
    id: "traffic-actions",
    previousId: "feature-traffic",
    label: "Traffic actions",
    title: "Start with the traffic you already captured.",
    description:
      "Right-click a traffic row to open a replay draft, prefill a breakpoint or Network Conditions rule, or export the item. The same menu offers copy formats and Protected Traffic options for future TLS connections.",
    linkLabel: "View the Traffic menu guide",
    href: `${docs}/traffic_context_menu.md`,
  },
  replay: {
    id: "replay",
    previousId: "feature-api-studio",
    label: "Traffic · API Studio",
    title: "From capture to an editable request.",
    description:
      "Choose Send to API Studio on a captured request. The draft already includes its method, URL, headers, and body. Review, edit, and send it in API Studio.",
    linkLabel: "Explore capture and replay",
    href: `${repository}#api-studio`,
  },
  intercepts: {
    id: "intercepts",
    previousId: "feature-intercepts",
    label: "Intercepts",
    title: "Pause traffic while it’s still in flight.",
    description:
      "Choose Add to Intercepts on a captured request to start a matching rule. Pause a request or response, review or edit it, and forward it when you’re ready.",
    linkLabel: "Explore breakpoints",
    href: `${repository}#breakpoints-and-live-interception`,
  },
  devices: {
    id: "devices",
    previousId: "companion",
    label: "KNet Companion",
    title: "Give each device its own workspace.",
    description:
      "Pair your Android device and switch between traffic lists. Find which device generated a request without sorting through a combined feed. Android Companion is experimental.",
    linkLabel: "Explore device testing",
    href: `${repository}#knet-companion`,
  },
  conditions: {
    id: "conditions",
    previousId: "feature-network-conditions",
    label: "Network Conditions",
    title: "See what happens on a slower connection.",
    description:
      "Choose Add to Network Conditions on a traffic row to prefill a rule for that destination. Apply latency or bandwidth limits to test loading states and retries.",
    linkLabel: "Explore Network Conditions",
    href: `${docs}/network_conditions_implementation_plan.md`,
  },
  toolkit: {
    id: "toolkit",
    label: "Developer toolkit",
    title: "Keep the small debugging jobs in KNet.",
    description:
      "Preview JWT claims, compare text, save a filter preset, or export the captured requests behind a bug report.",
    linkLabel: "Explore developer tools",
    href: site.docs,
  },
} as const;
