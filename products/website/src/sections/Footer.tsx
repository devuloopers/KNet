import { Brand } from "../components/Brand";
import { site } from "../content/site";

/** Public destinations at the end of the homepage. */
export function Footer() {
  return (
    <footer className="site-footer container">
      <Brand />
      <nav aria-label="Footer navigation">
        <a href={site.repository}>GitHub</a>
        <a href={site.marketplace}>IDE plugin</a>
        <a href={site.releases}>Companion</a>
      </nav>
    </footer>
  );
}
