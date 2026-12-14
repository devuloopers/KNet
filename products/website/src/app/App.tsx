import { Header } from "../sections/Header";
import { Hero } from "../sections/Hero";
import { Features } from "../sections/Features";
import { Footer } from "../sections/Footer";

/** Static public product shell for the galaxy homepage. */
export function App() {
  return (
    <>
      <a className="skip-link" href="#main" tabIndex={0}>
        Skip to content
      </a>
      <div className="page-galaxy" aria-hidden="true">
        <div className="nebula-layer" />
        <div className="starlight-layer" />
      </div>
      <div className="masthead">
        <Header />
        <main id="main">
          <Hero />
          <Features />
        </main>
      </div>
      <Footer />
    </>
  );
}
