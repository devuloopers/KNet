import {
  deviceStatus,
  directions,
  profileStatus,
  utilities,
} from "./content/demos";
import { trafficActions } from "./content/site";

function choose(
  buttons: readonly HTMLButtonElement[],
  selected?: HTMLButtonElement,
) {
  buttons.forEach((button) =>
    button.setAttribute("aria-pressed", String(button === selected)),
  );
}

function wireChoices<Value>(
  demo: HTMLElement,
  values: Readonly<Record<string, Value>>,
  onChoice: (value: string, data: Value) => void,
  signal: AbortSignal,
) {
  const buttons = [
    ...demo.querySelectorAll<HTMLButtonElement>("[data-choice]"),
  ];
  for (const button of buttons) {
    const value = button.dataset.choice;
    if (!value || !Object.hasOwn(values, value)) continue;
    const data = values[value];
    if (data === undefined) continue;
    button.addEventListener(
      "click",
      () => {
        choose(buttons, button);
        onChoice(value, data);
      },
      { signal },
    );
  }
}

function wireIntercept(
  demo: HTMLElement,
  status: HTMLElement,
  signal: AbortSignal,
) {
  const action = demo.querySelector<HTMLButtonElement>(
    "[data-intercept-action]",
  );
  const edit = demo.querySelector<HTMLElement>("[data-edit-options]");
  if (!action || !edit) return;
  const fields = [...edit.querySelectorAll<HTMLButtonElement>("[data-edit]")];
  let direction: (typeof directions)[keyof typeof directions] = "Request";

  const reset = () => {
    demo.dataset.stage = "moving";
    status.textContent = `${direction} in flight`;
    action.textContent = "Pause at breakpoint";
    edit.hidden = true;
    choose(fields);
  };

  wireChoices(
    demo,
    directions,
    (_, label) => {
      direction = label;
      reset();
    },
    signal,
  );
  for (const field of fields) {
    field.addEventListener(
      "click",
      () => {
        field.setAttribute(
          "aria-pressed",
          String(field.getAttribute("aria-pressed") !== "true"),
        );
        const changes = fields
          .filter((item) => item.getAttribute("aria-pressed") === "true")
          .map((item) => item.dataset.edit);
        status.textContent = changes.length
          ? `Edits staged for ${changes.join(" and ")}`
          : `${direction} paused. Choose what to edit.`;
      },
      { signal },
    );
  }
  action.addEventListener(
    "click",
    () => {
      switch (demo.dataset.stage) {
        case "moving":
          demo.dataset.stage = "paused";
          edit.hidden = false;
          status.textContent = `${direction} paused. Choose what to edit.`;
          action.textContent = `Forward ${direction.toLowerCase()}`;
          break;
        case "paused": {
          demo.dataset.stage = "forwarded";
          edit.hidden = true;
          const edited = fields.some(
            (field) => field.getAttribute("aria-pressed") === "true",
          );
          status.textContent = edited
            ? `Edited ${direction.toLowerCase()} forwarded`
            : `${direction} forwarded unchanged`;
          action.textContent = "Reset illustration";
          break;
        }
        default:
          reset();
      }
    },
    { signal },
  );
}

/** Wires the in-page illustrations to local authored data and the caller's event lifetime. */
export function enhanceDemos(root: ParentNode, signal: AbortSignal) {
  for (const demo of root.querySelectorAll<HTMLElement>("[data-demo]")) {
    const status = demo.querySelector<HTMLElement>('[role="status"]');
    switch (demo.dataset.demo) {
      case "traffic": {
        const title = demo.querySelector<HTMLElement>("[data-action-title]");
        const description =
          demo.querySelector<HTMLElement>("[data-action-copy]");
        const links = [
          ...demo.querySelectorAll<HTMLAnchorElement>("[data-action-link]"),
        ];
        if (!title || !description) break;
        wireChoices(
          demo,
          trafficActions,
          (value, data) => {
            title.textContent = data.title;
            description.textContent = data.description;
            for (const link of links)
              link.hidden = link.dataset.actionLink !== value;
          },
          signal,
        );
        break;
      }
      case "replay": {
        const send = demo.querySelector<HTMLButtonElement>("[data-transfer]");
        const reset = demo.querySelector<HTMLButtonElement>(
          "[data-reset-transfer]",
        );
        if (!send || !reset || !status) break;
        send.addEventListener(
          "click",
          () => {
            demo.setAttribute("data-sent", "");
            send.disabled = true;
            reset.hidden = false;
            status.textContent = "Editable draft ready";
            reset.focus({ preventScroll: true });
          },
          { signal },
        );
        reset.addEventListener(
          "click",
          () => {
            demo.removeAttribute("data-sent");
            send.disabled = false;
            reset.hidden = true;
            status.textContent = "Waiting for a request";
            send.focus({ preventScroll: true });
          },
          { signal },
        );
        break;
      }
      case "intercept":
        if (status) wireIntercept(demo, status, signal);
        break;
      case "devices":
        if (status)
          wireChoices(
            demo,
            deviceStatus,
            (value, message) => {
              demo.dataset.active = value;
              status.textContent = message;
            },
            signal,
          );
        break;
      case "network":
        if (status)
          wireChoices(
            demo,
            profileStatus,
            (value, message) => {
              demo.dataset.profile = value;
              status.textContent = message;
            },
            signal,
          );
        break;
      case "tools": {
        const panels = [
          ...demo.querySelectorAll<HTMLElement>("[data-utility-panel]"),
        ];
        wireChoices(
          demo,
          utilities,
          (value) => {
            for (const panel of panels)
              panel.hidden = panel.dataset.utilityPanel !== value;
          },
          signal,
        );
        break;
      }
    }
  }
}
