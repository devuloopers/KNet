import type { ReactNode } from "react";
import {
  DeviceDemo,
  InterceptDemo,
  NetworkDemo,
  ReplayDemo,
  ToolsDemo,
  TrafficActions,
} from "../components/Demos";
import { chapters, site } from "../content/site";

function Chapter({
  content,
  reverse = false,
  children,
}: {
  content: (typeof chapters)[keyof typeof chapters];
  reverse?: boolean;
  children: ReactNode;
}) {
  return (
    <section
      className={`chapter container${reverse ? " reverse" : ""}`}
      id={content.id}
      aria-labelledby={`${content.id}-title`}
    >
      {"previousId" in content && (
        <span className="chapter-anchor" id={content.previousId} />
      )}
      <div className="chapter-copy">
        <p className="eyebrow">{content.label}</p>
        <h2 id={`${content.id}-title`}>{content.title}</h2>
        <p>{content.description}</p>
        <a className="button button-secondary" href={content.href}>
          {content.linkLabel} <span aria-hidden="true">↗</span>
        </a>
      </div>
      <div className="chapter-visual">{children}</div>
    </section>
  );
}

/** Static feature descriptions and interactive examples in reading order. */
export function Features() {
  return (
    <>
      <div id="workflows">
        <Chapter content={chapters.traffic}>
          <TrafficActions />
        </Chapter>
        <Chapter content={chapters.replay}>
          <ReplayDemo />
        </Chapter>
        <Chapter content={chapters.intercepts} reverse>
          <InterceptDemo />
        </Chapter>
      </div>
      <div id="features">
        <Chapter content={chapters.devices}>
          <DeviceDemo />
        </Chapter>
        <Chapter content={chapters.conditions} reverse>
          <NetworkDemo />
        </Chapter>
        <Chapter content={chapters.toolkit}>
          <ToolsDemo />
        </Chapter>
        <aside
          className="capabilities container"
          id="feature-protected-traffic"
          aria-label="Protocol and TLS support"
        >
          <a href={site.protectedTraffic}>Protected Traffic</a>
          <p>
            Choose how TLS connections are handled. See the{" "}
            <a href={site.capabilityMatrix}>protocol capability matrix</a> for
            current support and experimental features.
          </p>
        </aside>
      </div>
      <section className="audience container" aria-labelledby="audience-title">
        <h2 id="audience-title">A shared toolkit for developers and QA.</h2>
        <div className="audience-grid">
          <article>
            <h3>Developers</h3>
            <p>
              Keep Traffic and API Studio available while you work in the IDE.
            </p>
          </article>
          <article>
            <h3>QA</h3>
            <p>
              Use the standalone inspector to isolate devices and repeat network
              conditions.
            </p>
          </article>
          <article>
            <h3>Engineering teams</h3>
            <p>
              Inspect traffic locally and share a capture when a bug report
              needs more detail.
            </p>
          </article>
        </div>
      </section>
    </>
  );
}
