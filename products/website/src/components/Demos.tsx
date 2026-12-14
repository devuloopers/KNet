import {
  deviceLabels,
  deviceStatus,
  directions,
  profileLabels,
  profileStatus,
  utilities,
} from "../content/demos";
import { trafficActions } from "../content/site";

function Fields({ values }: { values: readonly string[] }) {
  return (
    <ul className="route-fields">
      {values.map((value) => (
        <li key={value}>{value}</li>
      ))}
    </ul>
  );
}

/** Common request fields displayed in the capture and replay diagrams. */
export function RequestFields() {
  return <Fields values={["Method", "URL", "Headers", "Body"]} />;
}

function Choices({
  label,
  values,
  initial,
}: {
  label: string;
  values: Readonly<Record<string, string>>;
  initial: string;
}) {
  return (
    <div className="demo-options" role="group" aria-label={label}>
      {Object.entries(values).map(([value, name]) => (
        <button
          key={value}
          type="button"
          aria-pressed={value === initial}
          data-choice={value}
        >
          {name}
        </button>
      ))}
    </div>
  );
}

/** A capture can start multiple workflows. The hero also links to the matching examples. */
export function TrafficActions({ showLinks = false }: { showLinks?: boolean }) {
  return (
    <div className="traffic-actions" data-demo="traffic">
      <div className="traffic-origin">
        <span className="tile-symbol" aria-hidden="true">
          ↓
        </span>
        <strong>Captured traffic</strong>
      </div>
      <div
        className="traffic-action-options"
        role="group"
        aria-label="Actions from a captured traffic row"
      >
        {Object.entries(trafficActions).map(([value, action]) => (
          <button
            key={value}
            type="button"
            data-choice={value}
            aria-pressed={value === "studio"}
          >
            <span aria-hidden="true">{action.symbol}</span>
            {action.label}
          </button>
        ))}
      </div>
      <div className="traffic-action-result">
        <div role="status">
          <strong data-action-title>{trafficActions.studio.title}</strong>
          <p data-action-copy>{trafficActions.studio.description}</p>
        </div>
        {showLinks &&
          Object.entries(trafficActions).map(
            ([value, action]) =>
              "link" in action && (
                <a
                  key={value}
                  href={action.link.href}
                  data-action-link={value}
                  hidden={value !== "studio"}
                >
                  {action.link.label} <span aria-hidden="true">→</span>
                </a>
              ),
          )}
      </div>
    </div>
  );
}

/** Example of transferring the captured fields into an API Studio draft. */
export function ReplayDemo() {
  return (
    <div className="replay-illustration" data-demo="replay">
      <span className="diagram-orbit" aria-hidden="true" />
      <div className="replay-source demo-tile">
        <span className="tile-symbol" aria-hidden="true">
          ↓
        </span>
        <strong>Captured request</strong>
        <RequestFields />
      </div>
      <div className="replay-link">
        <span aria-hidden="true" />
        <button className="diagram-button" type="button" data-transfer>
          Send to API Studio <span aria-hidden="true">↗</span>
        </button>
        <span aria-hidden="true" />
      </div>
      <div className="replay-target demo-tile">
        <span className="tile-symbol" aria-hidden="true">
          ↗
        </span>
        <strong>API Studio</strong>
        <RequestFields />
        <p className="diagram-status" role="status">
          Waiting for a request
        </p>
      </div>
      <button
        className="diagram-reset"
        type="button"
        data-reset-transfer
        hidden
      >
        Reset illustration
      </button>
    </div>
  );
}

/** Example of pausing, editing, and forwarding a captured request or response. */
export function InterceptDemo() {
  return (
    <div
      className="intercept-illustration"
      data-demo="intercept"
      data-stage="moving"
    >
      <Choices
        label="Traffic direction"
        values={directions}
        initial="request"
      />
      <div className="intercept-track" aria-hidden="true">
        <div className="intercept-stop source">
          <i>→</i>
          <span>In flight</span>
        </div>
        <div className="intercept-stop middle">
          <i>Ⅱ</i>
          <span>Breakpoint</span>
        </div>
        <div className="intercept-stop finish">
          <i>✓</i>
          <span>Forwarded</span>
        </div>
      </div>
      <p className="diagram-status" role="status">
        Request in flight
      </p>
      <div className="edit-options" data-edit-options hidden>
        <button
          className="field-button"
          type="button"
          data-edit="headers"
          aria-pressed="false"
        >
          Edit headers
        </button>
        <button
          className="field-button"
          type="button"
          data-edit="body"
          aria-pressed="false"
        >
          Edit body
        </button>
      </div>
      <button className="diagram-button" type="button" data-intercept-action>
        Pause at breakpoint
      </button>
    </div>
  );
}

/** Two example device workspaces demonstrate traffic isolation. */
export function DeviceDemo() {
  return (
    <div className="device-illustration" data-demo="devices" data-active="all">
      <Choices label="Device workspace" values={deviceLabels} initial="all" />
      {(["a", "b"] as const).map((device) => (
        <div key={device} className={`device-stream device-${device}`}>
          <span className="phone-icon" aria-hidden="true" />
          <strong>{deviceLabels[device]}</strong>
          <span className="stream-line" aria-hidden="true" />
          <span className="stream-label">Workspace {device.toUpperCase()}</span>
        </div>
      ))}
      <p className="diagram-status" role="status">
        {deviceStatus.all}
      </p>
    </div>
  );
}

/** An illustrative comparison of baseline latency and bandwidth profiles. */
export function NetworkDemo() {
  return (
    <div
      className="network-illustration"
      data-demo="network"
      data-profile="normal"
    >
      <Choices
        label="Illustrated network profile"
        values={profileLabels}
        initial="normal"
      />
      <div className="network-graph" aria-hidden="true">
        <span className="graph-label">Request</span>
        <div className="graph-bar">
          <i />
        </div>
        <span className="graph-label">Response</span>
        <div className="graph-bar response-bar">
          <i />
        </div>
      </div>
      <p className="diagram-status" role="status">
        {profileStatus.normal}
      </p>
    </div>
  );
}

/** Compact examples of JWT preview, Text Diff and capture export. */
export function ToolsDemo() {
  return (
    <div className="tool-illustration" data-demo="tools">
      <Choices
        label="Utility preview"
        values={Object.fromEntries(
          Object.entries(utilities).map(([value, tool]) => [value, tool.label]),
        )}
        initial="jwt"
      />
      {Object.entries(utilities).map(([value, tool]) => (
        <div
          className="tool-panel"
          key={value}
          data-utility-panel={value}
          hidden={value !== "jwt"}
        >
          <span className="tile-symbol" aria-hidden="true">
            {tool.symbol}
          </span>
          <strong>{tool.title}</strong>
          <Fields values={tool.fields} />
        </div>
      ))}
    </div>
  );
}
