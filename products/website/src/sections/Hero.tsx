import { products } from "../content/site";
import { RequestFields, TrafficActions } from "../components/Demos";
import { TrafficOrbit } from "../components/TrafficOrbit";

/** Hero artwork, download links and the scroll-revealed Traffic example. */
export function Hero() {
  return (
    <section
      className="launch"
      id="get-knet"
      aria-labelledby="hero-title"
      data-launch
    >
      <div className="launch-stage">
        <div className="space-scene" aria-hidden="true">
          <div className="space-art">
            <div className="star-field" />
            <div className="planet">
              <div className="planet-atmosphere" />
              <div className="sunrise">
                <span className="sun-disc" />
              </div>
              <div className="planet-surface" />
            </div>
          </div>
        </div>
        <div className="moon" aria-hidden="true" />
        <TrafficOrbit />
        <div className="hero container">
          <div className="hero-intro">
            <div className="hero-copy">
              <p className="eyebrow">
                Network inspector <span aria-hidden="true">/</span> API Studio
              </p>
              <h1 id="hero-title">
                See traffic <em>in flight.</em>
              </h1>
              <p className="hero-lead">
                Capture app traffic, replay requests in API Studio, or pause
                them and edit what goes over the wire.
              </p>
              <div className="hero-actions" role="group" aria-label="Get KNet">
                {products.map(({ label, href, name }, index) => (
                  <a
                    key={label}
                    className={`button ${index === 0 ? "button-primary" : "button-secondary"}`}
                    href={href}
                    aria-label={name}
                  >
                    {label} <span aria-hidden="true">↗</span>
                  </a>
                ))}
              </div>
              <p className="platforms">
                Open source for Windows, macOS, and Linux
              </p>
              <a className="hero-workflows" href="#workflows">
                Explore workflows <span aria-hidden="true">↓</span>
              </a>
            </div>
          </div>
          <div className="product-stage" data-traffic-preview>
            <div className="orbit orbit-near" aria-hidden="true" />
            <div className="orbit orbit-far" aria-hidden="true" />
            <div className="desktop-view">
              <div className="desktop-frame">
                <div className="frame-bar">
                  <span className="frame-dots" aria-hidden="true" />
                  <span>KNet Traffic</span>
                </div>
                <div className="preview-route">
                  <strong>Captured request</strong>
                  <RequestFields />
                </div>
                <div className="hero-preview">
                  <div className="hero-preview-content">
                    <p className="eyebrow">Traffic actions</p>
                    <h2>One capture. Several ways to act.</h2>
                    <p>Choose where to take a captured request.</p>
                  </div>
                  <TrafficActions showLinks />
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
