# KNet public website

KNet's public site is an independent React, TypeScript and Vite product in `products/website`. The
galaxy homepage pairs an orbital view of India with examples of Traffic, API Studio, Intercepts,
device workspaces, Network Conditions and developer tools. Desktop and Companion link to GitHub
Releases. The IDE plugin opens JetBrains Marketplace.

The HTML title and share metadata use `KNet - Network Inspector & API Studio`. The site links to the
repository's protocol capability matrix and Android Companion notes for current platform support.

## Local commands

Use Node 24 and npm. Run these from `products/website`.

```sh
npm ci
npm run dev
npm run build
npm run preview
npm run lint
npm run typecheck
npm test
npm run test:e2e
npm run test:container
```

Vite serves development on port 5174. The static preview and browser suite use port 4174 by default.
Use `PORT` for a second static preview. Playwright starts its own server for browser tests. Install
its engines with `npx playwright install chromium firefox webkit`. The container test needs a
running Docker engine and removes its temporary test container. `KNET_CONTAINER_SKIP_BUILD=true`
reuses the local image selected by `KNET_WEBSITE_IMAGE`.

## Render and interactions

`src/content` owns the workflow descriptions and public destinations. `src/sections` and
`src/components` render the content. The build pre-renders React to static HTML, and
`src/showcase.ts` starts the single browser enhancement bundle. Documentation, feature anchors and
release links work with JavaScript disabled.

The two-option lighting switch follows the browser clock at startup. Dawn and dusk blend the day
and night scenes. A manual selection applies to the current page until it reloads. `?light=day`,
`?light=night`, `?light=dawn` and `?light=dusk` are direct lighting previews. No location lookup is
needed.

The static layout reserves the header controls and the hero position before the page script runs.
`src/opening.ts` waits for the responsive hero textures to decode before fading them in. A timeout
ends the wait on slow connections. The heading and download links are available during the reveal,
and reduced-motion visitors see the ready layout immediately.

`src/motion.ts` measures the scene on resize and batches scroll updates into one animation frame.
Earth, the sky and the moon move at different speeds using transforms. The artwork's lighting
gradients stay fixed in scene coordinates during scroll. The large sky layers get their blue tint
from background blending before compositing. Zoom accounts for the selected artwork's width and
the device pixel ratio. The Traffic illustration fades in after the initial scroll.
Reduced motion and short windows use a static document flow with the illustration below the hero.
`src/components/TrafficOrbit.tsx` renders sample endpoint satellites and HTTP response trails.
`src/styles/traffic-orbit.css` staggers their looping paths, with fewer paths on narrow screens
and a still scene for reduced motion. The loops pause when the hero leaves the viewport. The
animation uses local CSS shapes and adds no network requests.
`src/demos.ts` handles the illustrations with local sample data. The site opens no desktop or device
connection and needs no third-party font, analytics, or image request.

## Artwork and budgets

`src/assets/galaxy` holds the ImageGen scene art, including the same India framing for day and night.
The India AVIF files are exported from refined art at 2560 × 1440 and 3840 × 2160. The source was
upscaled during export. The larger pair is selected on wide, tall or high-density displays. The
local Space Grotesk font carries its OFL license in the build. Shared logos, browser icons and
social artwork come from `desktopBrand` and are copied to the generated public directory.

Vite assigns content hashes to the bundled scenery, font, JavaScript and CSS. The build limits
gzip JavaScript and CSS to 150 KiB, the standard day/night pair to 400 KiB and the larger pair to
600 KiB. `dist/asset-budget.json` records the measured sizes.

## Optional Compose screenshot tooling

The authored application screenshots in `products/website/artwork` remain available for
documentation and optional fixture verification. They are independent of the site build and
deployment. To render and verify them, use JDK 21 and the repository's Gradle toolchain.

```sh
python -m unittest discover -s tools/website -p 'test_*.py'
python tools/website/render_artwork.py
python tools/website/render_artwork.py --verify
```

The runner uses authored sample state and validates dimensions, content and source provenance
before publishing the manifest. Normal website development and delivery use the bundled galaxy
artwork and need no JDK, Gradle or Android SDK.

## Preview and production metadata

The default build is `KNET_SITE_ENV=preview`. It emits `noindex, nofollow`, disallows crawlers and
omits canonical/social-origin URLs and a sitemap. A preview domain must also be access-restricted
if confidentiality is required; robots directives do not provide authentication.

For an indexable production build, set:

```sh
KNET_SITE_ENV=production KNET_SITE_ORIGIN=https://YOUR_PUBLIC_HOST npm run build
```

`YOUR_PUBLIC_HOST` must be replaced with the actual public DNS hostname. The origin must be HTTPS,
without credentials, a port, path, query or fragment. Invalid/missing production origins fail before
building. The build produces matching canonical, Open Graph, Twitter, sitemap and robots URLs;
there is no guessed production domain. Public settings can be placed in an ignored `.env.local`
using `.env.example` as the guide. Deployment tokens must never be put in `VITE_*` variables.

## Production container

The root `.dockerignore` allowlists only website and consumed public-brand sources. The Dockerfile
uses digest-pinned Node 24 and unprivileged Nginx stages. It removes the stock Nginx pages and copies
only `dist` and the site configuration into the runtime image; Node, npm, Gradle, source files and
development dependencies are not runtime requirements.

The runtime listens on 8080 as UID/GID 101 and supports a read-only root filesystem with writable
`/tmp`. `/healthz` returns 200. Nginx owns compression, MIME types, security headers and caching:
HTML, metadata and brand paths revalidate. Content-hashed code, images and fonts are immutable.
Unknown pages/assets return 404 rather than serving the homepage. There is no `/api` or `/ws`
reverse proxy. The Content Security Policy permits only the local homepage bundle, styles and imagery; it blocks external scripts, connections, frames and form submission.
Coolify's reverse proxy owns the public hostname and HTTPS certificate.

## GitHub Actions, registry and Coolify

`.github/workflows/website-deployment.yml` is independent of desktop/Companion delivery. Relevant
pull requests verify the site in unindexable preview mode. Website pushes to `master`, and manual
**KNet website** runs on `master`, verify and automatically deliver the production site. Triggers
cover the website, shared brand assets, deployment tools, the workflow and root Docker context rules.

The production sequence is:

1. Run deployment-tool tests, locked npm install, build, lint and type checks, unit tests, dependency audit, Chromium, Firefox and WebKit checks, and the production container test. A production build requires the public `KNET_SITE_ORIGIN` variable before an image can be promoted.
2. Save the verified image as a run-scoped artifact. The publication job loads that image without
   rebuilding it and uses its exact checked-out commit's release helper.
3. Confirm the source is still the current `master` head, then publish the unique candidate
   `ghcr.io/devuloopers/knet-website:sha-COMMIT-RUN-ATTEMPT` with the job-scoped `GITHUB_TOKEN`.
4. Check the head again. Resolve the candidate's immutable registry digest and promote that verified
   image to `ghcr.io/devuloopers/knet-website:production`. The workflow summary records source,
   candidate, digest and tracking tag.
5. In the `website-production` environment, check the head once more and send one authenticated
   Coolify POST. Require exactly one queued deployment identifying the intended resource and a valid
   deployment UUID. A successful response is a queued request, not public-readiness confirmation.

PRs, other branches/events, failed verification, unverifiable GitHub refs and superseded commits
cannot advance through those release gates. Production runs are serialized without cancelling an
in-progress publication/request; PR verification uses separate concurrency groups. A new commit can
arrive after the last head check, so a request already sent cannot be revoked by that check. The next
successful current release supersedes it. Coolify resolves `production` when pulling, so a queued
request can receive a newer promoted verified image. Pin an immutable tag/digest when a deployment
must stay version-locked.

### Exact GitHub configuration

Create repository variable under **Settings > Secrets and variables > Actions > Variables**:

| Variable | Value |
| --- | --- |
| `KNET_SITE_ORIGIN` | The public website HTTPS origin, for example `https://knet.your-domain.com`, without a path/query/port. This is the website hostname, not the Coolify dashboard URL. |

Create GitHub environment **website-production** under **Settings > Environments**, then add:

| Environment secret | Value |
| --- | --- |
| `COOLIFY_WEBHOOK` | The website resource's authenticated HTTPS deployment webhook, for example `https://coolify.your-domain.com/api/v1/deploy?uuid=WEBSITE_RESOURCE_UUID&force=false`. Target exactly one UUID. |
| `COOLIFY_TOKEN` | The complete Coolify API token for the correct team/resource, with `deploy` permission. |

The workflow uses these two names, matching Giot's helper. The earlier manual-only
`COOLIFY_WEBSITE_DEPLOY_WEBHOOK` name is superseded. `GITHUB_TOKEN` is supplied automatically by
GitHub Actions; do not create a separate publishing PAT secret. Environment approval/branch rules
remain operator settings; the workflow introduces no mandatory reviewer.

The helper adapts Giot's deployment client with a KNet integration user agent. It validates HTTPS,
path, one resource UUID, optional force/cancellation values and secret syntax before requesting.
It rejects redirects, bounds reads/timeouts, never logs webhook/token/provider bodies and never
retries an ambiguous request automatically. The fixed rejection diagnostics distinguish recognized
authentication, API access, permission and proxy failures. A `--check` mode validates configuration
without sending a deployment request. The current API accepts authenticated
[POST deployment requests](https://coolify.io/docs/api/endpoints/deployments/deploy-by-tag-or-uuid);
[deploy-only token permissions](https://coolify.io/docs/api/permissions) are sufficient for this helper.

### Coolify resource

Configure a **Docker Image** website resource with:

| Setting | Value |
| --- | --- |
| Image | `ghcr.io/devuloopers/knet-website` |
| Tag | `production` |
| Internal port | `8080` |
| Health path | `/healthz` |
| Domain | The same public origin configured as `KNET_SITE_ORIGIN` |

GitHub builds the image; Coolify pulls it after the webhook. Configure registry pull access on the
Coolify server if the GHCR package is private. That pull credential is separate from the short-lived
publishing `GITHUB_TOKEN`. Self-hosted Coolify API access must be enabled and allow this integration.

Set the repository variable, resource and environment secrets before pushing the workflow. Once
pushed, qualifying `master` changes deploy automatically. To retry/start delivery manually, run
**KNet website** from Actions on `master`; there are no deployment-checkbox or environment inputs.
Check the queued UUID in the workflow summary, Coolify Deployment Logs and actual public domain.

### Tests and rollback

`tools/deployment/release_guard.py` implements the production-event/ref/current-head boundary. It
fails closed when GitHub cannot confirm the ref. `tools/deployment/coolify.py` owns the bounded,
redacted single-resource request. Both use the Python standard library. Their 30 tests use synthetic
credentials, fake GitHub responses and one real loopback POST-only endpoint:

```sh
python3 -m unittest discover -s tools/deployment -p 'test_*.py'
actionlint .github/workflows/website-deployment.yml
```

For rollback, pin the Coolify resource to the previously verified `sha-COMMIT-RUN-ATTEMPT` tag or
registry digest and deploy it. Pause automatic delivery while a rollback must remain pinned, then
restore the `production` tracking configuration when resuming. No live webhook is called by the
local tests. Actual registry publication, server pulls and public HTTPS readiness remain hosted
acceptance checks. See [website qualification](website_qualification.md) for executed evidence.
