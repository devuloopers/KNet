import { Brand } from "../components/Brand";
import { site } from "../content/site";

/** Top navigation and keyboard-accessible lighting control. */
export function Header() {
  return (
    <header className="site-header container">
      <nav aria-label="Main navigation">
        <Brand />
        <div className="nav-links">
          <a href="#workflows">Workflows</a>
          <a href="#features">Features</a>
          <a href={site.docs}>Docs</a>
        </div>
        <fieldset className="lighting-control" data-lighting-control hidden>
          <legend className="visually-hidden">Galaxy lighting</legend>
          <label>
            <input
              className="visually-hidden"
              type="radio"
              name="galaxy-lighting"
              value="day"
            />
            <span className="lighting-label">
              <span className="lighting-icon sun-icon" aria-hidden="true" />
              Day
            </span>
          </label>
          <label>
            <input
              className="visually-hidden"
              type="radio"
              name="galaxy-lighting"
              value="night"
              defaultChecked
            />
            <span className="lighting-label">
              <span className="lighting-icon moon-icon" aria-hidden="true" />
              Night
            </span>
          </label>
        </fieldset>
      </nav>
    </header>
  );
}
