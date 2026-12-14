/** Labels and messages shared by the diagrams and their browser controls. */
export const directions = { request: "Request", response: "Response" } as const;
export const deviceLabels = {
  all: "Both devices",
  a: "Device A",
  b: "Device B",
} as const;
export const deviceStatus = {
  all: "Two devices, two separate traffic lists",
  a: "Viewing Device A’s traffic",
  b: "Viewing Device B’s traffic",
} as const;
export const profileLabels = {
  normal: "Normal",
  latency: "Add latency",
  bandwidth: "Limit bandwidth",
} as const;
export const profileStatus = {
  normal: "Baseline connection",
  latency: "Added latency shifts the request and response later",
  bandwidth: "Limited bandwidth extends transfer time",
} as const;
export const utilities = {
  jwt: {
    label: "JWT preview",
    symbol: "{ }",
    title: "Decoded claims",
    fields: ["Header", "Payload", "Expiry"],
  },
  diff: {
    label: "Text Diff",
    symbol: "±",
    title: "Side-by-side changes",
    fields: ["Added", "Removed", "Modified"],
  },
  capture: {
    label: "Capture export",
    symbol: "↗",
    title: "Capture archive",
    fields: ["Choose traffic", "Export capture", "Open later"],
  },
} as const;
