# KNet Implementation Plan

## Galaxy homepage opening [COMPLETED]

Added a short entrance for the hero copy and a fade for decoded artwork. The header and hero keep their positions while lighting initializes, and reduced motion skips the entrance.
All 60 browser checks, 34 website unit tests and the production Nginx checks passed locally.

## Galaxy hero scroll performance [COMPLETED]

Move the painted hero layers with transforms, keep lighting gradients static during scroll and pause traffic loops when the hero is offscreen.
A Chromium scroll replay with 4× CPU throttling reduced the 95th-percentile frame interval from 83–117 ms to 33 ms on desktop and from 50 ms to 17 ms at a mobile viewport.
All 57 browser checks, 34 website unit tests and the production Nginx checks passed locally.

## Galaxy traffic animation [COMPLETED]

Added staggered endpoint satellites and response trails to the homepage hero, with fewer paths on mobile and a still scene for reduced motion.
All 54 browser checks, 34 website unit tests and the production Nginx container checks passed locally.

## Galaxy website homepage [COMPLETED]

Integrated the approved galaxy homepage into the statically rendered website and removed the Compose artwork dependency from website deployment.
Verified local lighting, scroll motion, workflow examples, accessibility and release links across 48 Chromium, Firefox and WebKit checks.
Website unit tests, the standalone artwork fixture tests, deployment guard tests and the production Nginx container checks passed locally.

## Traffic website artwork [COMPLETED]

The Traffic and multi-device artwork checks require the demo request and its JSON response
to be visible in the Response tab. Verified all eight Compose artwork renders locally.

## Desktop and IDE plugin 0.2.7 release [COMPLETED]

[Desktop 0.2.7](https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.7) was published as Latest
from `66da1be9`. [CI](https://github.com/devuloopers/KNet/actions/runs/49138046250) and
[Desktop packaging](https://github.com/devuloopers/KNet/actions/runs/49138046083) passed.
All 13 packages matched the attested checksum manifest. The Windows MSI retained the
machine-wide installation scope and UpgradeCode, and the Windows ZIP contained the
0.2.7 app image and profile schema 40. All 14 public download URLs responded successfully.
KNet's updater downloaded the published Windows MSI and verified its SHA-256 digest and
Sigstore attestation.

Plugin tests, archive structure and runtime isolation checks passed. Plugin Verifier reported
compatibility with Android Studio Quail 4 Patch 1 and IntelliJ IDEA 2026.3.1.
`KNet-Android-Studio-0.2.7.zip` on the Windows Desktop matches the verified plugin build.

## IDE sidebar highlight spacing [COMPLETED]

Match the gap below Settings to the current inset above Traffic. Render tests verified
matching insets in collapsed and expanded layouts and access to setup shortcuts in a short pane.

## Desktop sidebar highlight spacing [COMPLETED]

Use the same inset above Traffic and below Settings. Render tests verified both insets
and the aligned footer dividers at 100% and 125% scaling with the sidebar collapsed and expanded.

## Clear availability for empty traffic [COMPLETED]

Disable Clear when the current workspace has no retained traffic. Keep Clear available
when filters hide stored records. Shared toolbar, source isolation, runtime, IDE plugin, and
architecture checks passed.

## Standalone Desktop minimum width [COMPLETED]

Set the native minimum width to 90% of the owning display's usable area. Share the sizing policy
with startup bounds and refresh the minimum when the window changes graphics configuration.
The window sizing, native title bar, and architecture tests passed.

## Traffic Clear feedback [COMPLETED]

Clear starts immediately for the clicked workspace. The fixed-size icon shows progress after
250 ms and one second of feedback after confirmed deletion. Export keeps its presentation until
the updated traffic list is ready. Toolbar render tests, scoped Desktop clear and close
end-to-end tests, IDE runtime reply tests, and architecture checks passed.

## Shared editor Find toolbar [COMPLETED]

Replace the fixed-width Find panel with a compact toolbar above the editor header. Keep search
navigation visible in narrow panes and group search options in the shared action menu. Animate
opening and closing with the design system’s motion settings. Preserve Replace for editable
documents. Compose regression tests cover intermediate opening and closing heights, keyboard
focus, match navigation, options in a narrow pane, and revealing matches inside collapsed JSON.
UI Core, Code Editor, HTTP Panel, and architecture checks passed. Desktop and the IDE plugin
compiled with the shared toolbar.

## Versioned Windows Desktop updates [IN PROGRESS]

Keep the whole routine update in **Settings → Updates**. The running KNet version stays usable
while the next version downloads, verifies, and installs into a separate directory. Once KNet
can close safely, it restarts into the new version and returns to Updates with the installed version.

### Local Windows qualification [COMPLETED]

- Installed a disposable per-user MSI containing the existing 0.2.6 binaries, then upgraded it with
  the locally built 0.2.7 migration MSI. Windows Installer kept one product registration at the
  same install path. The fixture used a separate MSI UpgradeCode, installation directory, and profile.
- Applied a locally built 0.2.8 app image from **Settings → Updates**. Download progress reached 92%
  during observation, and installation progress advanced from 19% to 89%. KNet automatically
  reopened into Updates on 0.2.8 and showed **KNet 0.2.8 installed**.
- The proxy port, API Studio request timeout, and two saved collections with their requests and
  metadata matched exactly across the seeded profile, MSI migration, and routine update.
- A deliberately unlaunchable candidate reopened 0.2.8 with a recovery message. MSI repair
  preserved the active version and the Start Menu shortcut still launched 0.2.8. MSI uninstall
  removed the fixture registration and version directories and preserved the profile.

Production qualification remains pending for the machine-wide MSI, administrator approval and
cancellation, and post-update Companion pairing.

### 1. Package the launcher and migrate existing MSI installations

- Extend the Windows packaging in `:products:desktop` so the MSI owns a stable launcher,
  shortcuts, uninstall registration, and a baseline app version. Store each later app image and its
  bundled runtime in its own version directory. The launcher selects the active version through
  a durable version record. Keep MSI repair and uninstall ownership explicit before publishing
  the migration installer.
- Deliver a one-time major upgrade with KNet’s existing MSI UpgradeCode. Verify that it replaces
  the published 0.2.6 machine-wide MSI, preserves the installation scope, and leaves a single
  Windows uninstall entry with working shortcuts. A user starting from an older MSI can run the
  migration MSI manually or use its existing in-app MSI path where supported.
- Keep the per-user `~/.knet` profile at its current location throughout migration and future
  updates. Settings stay in DataStore and saved API Studio collections stay in the existing Room
  database. Keep user data outside app staging, cleanup, and MSI repair or uninstall.
- Preserve Windows installation permissions. For machine-wide installations, use a narrowly
  scoped, on-demand elevated writer when Program Files must change. It independently verifies
  the package and writes only to the registered KNet installation. KNet restarts in the original
  user session. Test Companion reachability because Windows firewall access can depend on the
  executable path. Use the existing firewall policy and repair flow for any required changes.

### 2. Stage verified versions and activate them on restart

- Qualify the existing Windows x64 ZIP app image as the update payload. Reuse the stable GitHub
  release filtering and size, SHA-256, and Sigstore verification against the expected release tag
  and workflow. Validate the package version, architecture, archive paths, and required app
  files before making a staged version eligible to launch.
- Extract into a temporary directory beside the version directories and publish the staged
  version only after extraction and validation finish. Persist the active and staged versions
  and serialize changes with a per-installation lock. Keep the active version launchable until
  the replacement passes startup. A cancelled, interrupted, or failed update leaves it available.
- After the user starts **Update and restart**, continue staging in the background. Restart
  automatically when capture is idle. If capture is active when staging finishes, show
  **Ready to restart** with an explicit restart action that uses KNet’s normal capture shutdown.
  Drain pending profile writes and release the runtime lock before launching the next version.
- Commit activation after the new process acknowledges that the workspace and existing profile
  loaded. If startup fails, restore the previous active version and report the result in Updates.
  Require a compatible profile schema or a tested restore path for migrations that cannot be
  reopened by the previous version. Keep the previous binaries until the new version passes
  startup validation.

### 3. Integrate with the existing Desktop Settings architecture

- Reuse `DesktopUpdates` for release discovery and the existing `WorkspaceUpdates` slot,
  `DesktopUpdatesTab`, and Settings components for presentation. Keep the update session alive
  across navigation. Model discovery, transfer, verification, staging, activation, and results as
  typed states. Report bytes downloaded and extracted where totals are known, and show named
  indeterminate steps where an accurate percentage is unavailable.
- Keep native Windows packaging, permission handling, process launch, and filesystem activation
  in `:products:desktop` behind small interfaces wired by Koin. Use the existing runtime lifecycle
  and storage APIs from their current modules. The Compose UI observes state and sends actions.
  The IDE plugin continues to use its existing Marketplace update integration.
- Carry a one-time update result into Desktop startup so it opens **Settings → Updates**.
  Show **Updated to …** only after the intended version is running with the profile loaded.
  Report an already active version as up to date, and keep the pending badges tied to update
  availability.

### 4. Qualify migration and routine updates on Windows

| Coverage | Verification |
| --- | --- |
| Unit and integration | Exercise release selection, digest and attestation rejection, archive validation, staged publication, concurrent requests, resume after interruption, startup acknowledgment, and rollback. Test with temporary install roots and injected test dependencies. |
| Compose Settings | Drive the real Settings screen through Downloading, Verifying, Installing, Ready to restart, Updated, and Failed. Use a deliberately paced transfer and extraction to verify visible progress while KNet keeps running. Navigate away and back during the update and verify the state and badges. |
| Existing MSI user | Install the published 0.2.6 MSI on an isolated Windows runner, create profile data in KNet, and run the locally built migration MSI. Verify the MSI registration, shortcuts, same profile, and unchanged saved data. Repeat with a cancelled migration and verify 0.2.6 still opens. Also qualify a fresh installation of the new MSI. |
| Routine update and restart | From the migrated install, apply a later local versioned package through Settings. Record the old PID, progress phases, new PID, running version, and installed result in Settings. Verify KNet reopens automatically without a manual launch. Check the active-capture deferral separately. |
| Settings and collections | Set a non-default proxy port and request timeout and create at least two named API Studio collections with saved requests and metadata. Reopen and compare the values, collection names, ordering, request contents, and IDs after both migration and routine restart using the normal app and storage entry points. |
| Recovery and Windows integration | Inject an invalid download, insufficient space, interrupted staging, elevation denial, and a new-version startup failure. Verify that the previous version and profile reopen. Test shortcut launch, MSI repair and uninstall, and Companion pairing after migration and a routine update. Exercise the machine-wide package from an account without administrator privileges. |

Run the Desktop and Settings tests plus `verifyArchitectureFoundation` and
`verifyUiRuntimeIsolation`. Use local qualification artifacts on a disposable Windows runner or test
machine and capture the Settings progress states, MSI registration, exit codes, and relaunch evidence
before release. The separate updater window prototype is paused while this design is qualified.

## Standalone Desktop download and install [COMPLETED]

Packaged Windows x64 builds download and verify the published MSI. After confirmation, a separate
KNet updater window waits for the main app to close, displays progress from Windows Installer,
and opens the installed version on success. The Settings gear and Updates tab show a pending
release, and the panel shows release notes and download progress.

The live smoke test transferred the published 0.2.6 MSI and verified its SHA-256 and GitHub
attestation. A disposable per-user Windows MSI upgrade verified progress callbacks, staging
cleanup, and automatic launch of the newly registered executable. The Desktop and Settings
tests passed. An end-to-end upgrade of the published KNet package remains to be qualified.

## IDE plugin update badge placement [COMPLETED]

The Settings gear indicates a pending update throughout the workspace. The Updates tab also shows
the indicator while Settings is open.
An Android Studio sandbox confirmed both indicators are visible together for the update from 0.2.5
to 0.2.6. The up-to-date state and the Open Plugin Settings action were also verified. All 22 Settings
and IDE plugin tests passed, covering both Settings layouts and the selected sidebar item.

## IDE plugin update badge [COMPLETED]

The host IDE confirms compatible plugin updates, and KNet Settings shows the installed and
available versions. An Android Studio Quail 4 Patch 1 sandbox confirmed the Marketplace update
from 0.2.5 to 0.2.6. All 10 plugin tests passed, along with the architecture foundation, plugin
structure, and runtime isolation checks.
Plugin Verifier reported compatibility with Android Studio Quail 4 Patch 1 and IntelliJ IDEA 2026.3.1.

## Standalone Desktop updates [COMPLETED]

Desktop checks the public GitHub Desktop release at startup and on demand. The local profile
stores the automatic-check preference and check history. Settings shows the available release,
and both update indicators stay visible while the installed version is older.
The Windows app image completed both live checks for 0.2.6, including a manual check with
automatic checks disabled and another during active capture. A sample 0.2.7 validated the update
card and footer shortcut. The 96 Desktop tests passed, including release filtering, throttling,
restart persistence, overlapping checks, and failure reporting.

## IDE plugin update shortcuts [COMPLETED]

KNet's IDE Updates section shows the installed plugin version and uses the IDE theme. Both
shortcuts were verified in Android Studio Quail 4 Patch 1. Open Plugin Settings showed the IDE's
Plugins page and View on Marketplace opened the KNet listing. The 23 Settings, workspace, and
IDE plugin tests passed with architecture, plugin structure, and runtime isolation checks.

## Shared desktop module layout [COMPLETED]

Desktop and the IDE plugin use `:runtime:desktop` for service assembly and
`:ui:desktop:apiStudio:bindings` for the shared API Studio bindings. The IDE runtime distribution
uses the launcher’s existing `desktopRuntime.jar` name. The architecture checks recognize both
composition modules and prevent reusable UI from depending on the runtime.

All 190 Desktop, API Studio, runtime, and IDE plugin tests passed. The Windows app image and IDE
plugin ZIP contain the rebuilt modules. The runtime process tests passed against the packaged
runtime. Plugin Verifier reported compatibility with Android Studio Quail 4 Patch 1 and IntelliJ
IDEA 2026.3.1. The architecture foundation and network protection ledger checks passed.

## Desktop and IDE plugin 0.2.6 release [COMPLETED]

Devuloopers published [Desktop 0.2.6](https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.6)
as Latest from `8db3614b`, retaining the PowerShell administrator prompt for Windows firewall repair.
[CI](https://github.com/devuloopers/KNet/actions/runs/48603682599) passed, and
[Desktop packaging](https://github.com/devuloopers/KNet/actions/runs/48603683229) passed after
retrying qualification following a Maven Central rate limit. All 13 package digests matched the
attested manifest. The Windows portable ZIP contained the KNet launcher and version 0.2.6.
All public asset URLs returned HTTP 200. [Release notes](releases/desktop-0.2.6.md)

All 26 targeted local tests passed, along with architecture, runtime isolation, and plugin structure
checks. Plugin Verifier reported compatibility with Android Studio Quail 4 Patch 1 and IntelliJ IDEA
2026.3.1. The archived plugin metadata reports 0.2.6, and `KNet-Android-Studio-0.2.6.zip` on the
Windows Desktop matches the verified build.

## Windows Companion firewall setup [COMPLETED]

Desktop and the IDE plugin check Windows Firewall for the live listener executable and ports
when starting device setup. A confirmed rule gap can request a Private-network, local-subnet
repair through Windows administrator approval. The drawers provide rule details for IT when
the network or policy needs administrator configuration.

A physical Android phone paired with both Windows builds under existing rules, including a
second IDE pairing after restart. On separate ports, Windows approval installed the scoped rule
and declining approval reported cancellation while the proxy stayed running. The temporary
rules were removed. All 49 targeted tests, architecture checks, Desktop app image assembly,
and IDE plugin structure and runtime isolation checks passed.

## Desktop and IDE plugin 0.2.5 release [COMPLETED]

Devuloopers published [Desktop 0.2.5](https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.5)
as Latest from `c308aa17`. [CI](https://github.com/devuloopers/KNet/actions/runs/48491420669)
and [Desktop packaging](https://github.com/devuloopers/KNet/actions/runs/48491421094) passed
after retrying a Companion test timeout and a Gradle dependency resolution failure. The SHA-256
digests of all 13 packages matched the attested manifest. [Release notes](releases/desktop-0.2.5.md)

All 65 targeted local tests passed. Plugin Verifier reported compatibility with Android Studio
Quail 4 Patch 1 and IntelliJ IDEA 2026.3.1. The archived metadata identifies the plugin as 0.2.5,
and `KNet-Android-Studio-0.2.5.zip` on the Windows Desktop matches the verified archive.

## Sidebar setup shortcuts [COMPLETED]

Desktop and the IDE plugin place Certificates and Connect Device directly above Settings.
In a short IDE dock, the setup shortcuts remain reachable through scrolling while Settings
stays pinned. All 57 Desktop and IDE plugin tests passed, including shortcut placement
and activation. Desktop compilation, architecture checks, and plugin packaging passed.

## Applied preset name in the Traffic toolbar [COMPLETED]

The shared dropdown highlights the applied preset name while it matches the tab's current
criteria. Resetting or changing the criteria restores the Saved filters label. The name
updates after a rename, and long names use the standard overflow preview. All 348 tests
passed, including tab switching, renaming, compact toolbar sizing, and hover. Desktop
compilation, architecture checks, and plugin packaging passed.

## Save preset availability [COMPLETED]

The shared Save current filters action requires an active search or a nondefault Traffic
filter. The disabled action explains how to enable it. All 346 tests passed, including
blank and whitespace-only searches, each individual filter, and the disabled tooltip.
Desktop compilation, architecture checks, and plugin packaging passed.

## Save current Traffic filters dialog [COMPLETED]

The shared dialog focuses the name field, previews the active criteria, and anchors Cancel
and Save preset below the content. Enter submits a
nonblank name, and a rejected save returns focus to the field. All 345 tests passed,
including keyboard, duplicate-name, and short-window cases. Desktop compilation,
architecture checks, and plugin packaging passed.

## Saved Traffic filter dropdown layout [COMPLETED]

The shared dropdown fits around six presets at standard density. Save stays at the top,
with Manage and Reset pinned below the scrollable list. The list shrinks in short windows
and shows a draggable scrollbar when it overflows. All 344 tests passed, including
short-window layout, thumb dragging, wheel scrolling, and keyboard navigation. Desktop
compilation, architecture checks, and plugin packaging passed.

## Saved Traffic filter manager layout [COMPLETED]

The shared manager shows a preset list and the selected criteria side by side, with a compact
selector in narrow tool windows. Rename edits the selected name in place. Enter saves and
Escape cancels the draft. Update and delete apply to the selected preset.
All 342 tests passed, including rendered selection, inline rename, duplicate-name feedback,
and compact layout checks. Desktop compilation, architecture checks, and plugin packaging passed.

## Saved Traffic filters [COMPLETED]

Desktop and the IDE plugin share **Saved filters** beside **Version**. **Save current filters**
names a snapshot of the search text, scheme, type, method, status, and HTTP version. **Manage
saved filters** can rename a preset, replace its criteria with the current tab's settings, or
delete it. **Reset filters** restores the current tab's defaults.

The saved catalog uses the `traffic_saved_filters` DataStore key in each product profile. The IDE reads and edits it
through the shared runtime's private setup protocol. Current filter values live in each open
Traffic tab for the session and survive switching tabs independently of cached row windows.
All 450 tests passed, including tab isolation, regular and compact menu layouts, traffic clearing,
and preset recovery after restarting the preferences store and the IDE child process. The
architecture and plugin runtime isolation checks passed. Plugin Verifier reported compatibility
with Android Studio 261.26222.65.2614.16379836 and IntelliJ IDEA 263.8311.190.

## IDE Network Conditions graph [COMPLETED]

The docked graph reads the selected workspace's runtime samples, so device and Other traffic
readings stay isolated. The IDE adapter, packaged runtime, and Network Conditions suites passed
all 70 tests. Architecture and plugin runtime isolation checks also passed.

## Tools catalog and draft restoration [COMPLETED]

Desktop and the IDE plugin remember the last Tools screen and restore one encrypted Text Diff
draft. A wrench opens the Tools catalog, which uses the same card layout and top inset as
Connect Device. All 447 targeted tests
passed, including Windows-protected restore, shutdown drain, clear, and navigation. Architecture
and plugin packaging checks passed. The packaged plugin was compatible with Android Studio
261.26222.65.2614.16379836 and IntelliJ IDEA 263.8311.190 in the offline verifier.

## Desktop title-bar divider [COMPLETED]

The separator spans the complete title bar, including the native window controls.
Desktop UI tests, compilation, and architecture checks passed.

## Text Diff workspace [COMPLETED]

Desktop and the IDE plugin host a shared local comparison tool. The Text view opens by
default, with a decoded JWT view for two supported tokens. Inputs live in the open
workspace independently of the selected device tab. All 519 targeted tests passed,
including short-pane rendering, device-tab switching, and clipboard actions. Desktop
compilation and architecture checks passed, and the built plugin ZIP contains Tools.

## Traffic inspector content scrolling [COMPLETED]

Desktop and the IDE plugin keep inspector navigation pinned while metadata, preview warnings,
table headings, and payloads scroll below it. Short-pane render tests cover persisted GraphQL,
response headers, and cookies. All 507 targeted tests passed, including JWT interactions.
Desktop compilation and the architecture checks also passed.

## Pinned Traffic inspector tabs on Desktop [COMPLETED]

Desktop and the IDE plugin use one Traffic inspector layout with pinned tabs and the
request summary inside scrollable Overview. Rendered tests checked the tab position
while scrolling a short pane, switching tabs, and selecting another request. All 350
targeted tests, Desktop compilation, and the architecture checks passed.

## Intercepts starts Off [COMPLETED]

Workspaces without saved settings start with interception Off. The Traffic switch and
Intercepts screen use the same workspace setting, and stored choices survive restart.
Socket tests verified that traffic passes before the switch is turned On and matching
traffic pauses afterward. All 262 targeted tests and the architecture checks passed.

## Website dependency audit [COMPLETED]

The website lint dependency tree now uses TypeScript ESLint 8.75.0, cross-spawn 7.1.2, and
minimatch 11.0.12. A clean Linux install, production build, lint, typecheck, 80 tests, and
the moderate-level npm audit passed. The [deployment workflow](https://github.com/devuloopers/KNet/actions/runs/48230447222)
reported zero vulnerabilities and passed all 147 browser tests and its container checks.
The public homepage and health endpoint returned HTTP 200, and the site's artwork manifest
identified the deployed source as `c4dce1ff`.

## Desktop and IDE plugin 0.2.4 release [COMPLETED]

Devuloopers published [Desktop 0.2.4](https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.4)
as Latest from `f58e3077`. [CI](https://github.com/devuloopers/KNet/actions/runs/48224742237)
and [Desktop packaging](https://github.com/devuloopers/KNet/actions/runs/48224742246) passed.
All 13 packages matched the attested manifest, and all public download URLs returned HTTP 200.
[Release notes](releases/desktop-0.2.4.md)

The version 0.2.4 IDE ZIP passed package structure and runtime isolation checks. Plugin Verifier
reported compatibility with Android Studio Quail 4 Patch 1 and IntelliJ IDEA 2026.3.1. The
Windows Desktop copy is named `KNet-Android-Studio-0.2.4.zip` and matches the verified archive.

## Inline Traffic intercepts switch [COMPLETED]

The Traffic toolbar shows the Intercepts icon, title, and switch in a compact box before
Conditions. The switch reads and updates the selected workspace's existing interception setting.
Rendered tests verify alignment with Conditions and workspace-scoped switching. Both states
were checked in the desktop preview. The IDE plugin tests and architecture checks passed.

## Traffic context menu [COMPLETED]

The Traffic context menu uses the sidebar icons and labels the rule action Add to Intercepts.
Menu tests cover icons, labels, and action routing. Desktop compilation, plugin tests, and
architecture checks passed.

## IDE inspector summary alignment [COMPLETED]

The endpoint and metrics use the Overview pane's content inset and align with Connection.
Rendered tests verified the alignment in narrow and wide panes and checked that tabs stay pinned
while Overview scrolls. Desktop and IDE compilation and architecture checks passed.

## IDE tool window icon [COMPLETED]

The IDE stripe uses KNet's K, rounded outline, and dot. The plugin ships light and dark
SVGs at 16 and 20 pixels. Android Studio Quail 4 Patch 1 displayed the icon on its selected
tool window button in Islands Dark. The plugin build and runtime isolation check passed.

## Custom export filenames [COMPLETED]

The shared Traffic and API Studio save picker adds the selected extension (`.knetcapture` or
`.har`) to custom names and preserves matching suffixes. If adding the extension produces an
existing destination, the picker reopens on that filename for native overwrite confirmation.
Tests cover both formats, matching suffixes with different casing, and existing destinations.

## IDE device tab confirmation layout [COMPLETED]

The IDE plugin uses the shared confirmation layout. Its destructive action sits below the
wrapped device message. A rendered UI test checks spacing for both action labels. The plugin
test verifies that confirming closes an offline tab and clears traffic for a tab that reconnected.

## Pinned inspector tabs in the IDE plugin [COMPLETED]

Overview, Request, Response, Timeline, and available protocol tabs stay at the top of the docked
Traffic inspector. The endpoint, copy action, and metrics scroll inside Overview. A rendered
short-pane test checks tab position during scrolling and on switching to Response.

## Stable API Studio request order [COMPLETED]

Saved Collections and Unsaved Sessions list the newest additions first across HTTP and protocol
editors. Opening, editing, renaming, and autosaving preserve position. Promoting a draft puts
it at the top of its destination. Room migration 39 to 40 preserves the existing sidebar
order. Room, sidebar, and packaged runtime tests cover ordering, promotion, and restart.

The rebuilt plugin passed JetBrains Plugin Verifier on Android Studio Quail 4 Patch 1 and
IntelliJ IDEA 2026.3.1. Across the affected suites, 973 tests passed. Desktop compilation,
architecture checks, and the plugin runtime isolation check passed. UI layout checks used
rendered Compose tests.

## Android Studio and IntelliJ IDEA plugin compatibility [COMPLETED]

Removed the Android Studio-only dependency and set the plugin build range to 261–263.
The factory inherits the platform's JVM defaults. The plugin reads its own descriptor and
places the native toolbar in a Swing layer over its reserved Compose slot.

The same package passed Plugin Verifier on Android Studio Quail 4 Patch 1
(`AI-261.26222.65.2614.16379836`), IntelliJ IDEA 2026.2.2 (`IU-262.10315.125`),
and IntelliJ IDEA 2026.3.1 (`IU-263.8311.190`). The Android Studio Quail and IntelliJ IDEA
2026.3.1 sandbox workspaces opened, displayed the native toolbar menu, captured a
local HTTP 200 exchange, and received a local HTTP 200 response in API Studio.
Compilation against both SDKs, 74 tests, the runtime isolation check, and architecture
checks passed.

## Desktop JWT sidebar shortcut removal [COMPLETED]

Removed the standalone JWT decoder route above Settings. Traffic and API Studio
offer hover previews and the editor's selected-text decoder. The decoder dialog uses
the originating window's clipboard. Desktop app and HTTP panel tests, Desktop and IDE
compilation, and architecture checks passed.

## JWT preview selection menu [COMPLETED]

Selected JWT claims use the shared KNet context menu in Desktop and the IDE plugin.
The preview stays open across the menu boundary and resumes hover dismissal when the
menu closes. The Copy action uses the selection captured when the menu opened.

The rendered regression covers moving past the card edge into the menu, copying the
exact selection, dismissing the menu with Escape, and closing the preview on exit.
All 228 tests passed across UI Core, HTTP Panel, Code Editor, and the IDE plugin.
Desktop compilation and the architecture checks passed.

## Desktop 0.2.3 release [COMPLETED]

The `devuloopers` account pushed and published Desktop 0.2.3 as Latest from `87ca94ea`.
[Desktop 0.2.3](https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.3) ·
[Release notes](releases/desktop-0.2.3.md)

The network protection gate now runs the moved Desktop Runtime tests and verifies their reports.
The Windows capacity fixture sizes its origin listen queue for the 100-client burst and retains
the exact-byte and resource-limit assertions. The tagged revision passed all 10 CI jobs and all
8 release jobs. The network protection report recorded 1,706 passing tests.
[CI](https://github.com/devuloopers/KNet/actions/runs/47250732217) ·
[Desktop packaging](https://github.com/devuloopers/KNet/actions/runs/47250737810)

All 13 package digests matched the attested checksum manifest. The Windows ZIP contains version
0.2.3, JetBrains Runtime 21.0.11, and the new memory settings. All 14 public download URLs
returned HTTP 200 without credentials. The manifest SHA-256 is
`6383cf76d82373ca3bb5d4e0cba0a295350e9a85803cbf2f96c2ee6f3921c69e`.

## Sustained Windows memory recovery [TESTED]

Clear now releases the selected protocol payload in the same update that clears the inspector
selection. A socket regression exercises scoped deletion while WebSocket and SSE forwarding remain
active, including a second Clear while capture is paused. Windows standalone uses software
rendering, a 64 MiB initial and minimum JVM heap, a ten-second G1 idle interval, a smaller
compiled-code footprint, and unpooled network buffers. OpenGL remains available through
`-Dskiko.renderApi=OPENGL`.

Both builds captured 25,000 live loopback HTTP and HTTPS requests across three cycles on the same
Windows machine. Each Clear yielded zero workload rows, kept an SSE stream forwarding, and was
followed by three fresh HTTPS captures in the same process. The workload included 1 MiB bodies.
Measurements used the standalone UI and packaged JVM settings without a forced collection.

| Rows per cycle | Original private commit 60 s after Clear | Optimized private commit 60 s after Clear |
| ---: | ---: | ---: |
| 3,000 | 666.0 MiB | 353.7 MiB |
| 7,000 | 672.0 MiB | 355.7 MiB |
| 15,000 | 724.0 MiB | 358.3 MiB |

The optimized Java heap returned to its 64 MiB startup capacity each time. Private commit recovered
94.7 and 90.2 percent of the growth from the previous post-Clear reading in the last two cycles.
The 90 percent startup-baseline target remains unmet. The optimized process started at 287.8 MiB
of private commit and 222.5 MiB of private resident memory. It ended at 358.3 MiB committed and
295.0 MiB resident. Loaded class metadata and compiled code account for part of the difference.
Private resident memory varied with Windows paging during the original run.

At 15,000 rows, ordinary request p95 fell from 24.63 to 11.72 ms. The largest Clear took 17.90 s
on the optimized build and 14.61 s on the original build. Both also captured all 1,800 requests
in a burst at approximately 68 requests per second.

Architecture, Windows packaging, IDE plugin structure and runtime isolation, and 470 distinct
regression tests passed. JaCoCo covered all five changed Kotlin lines and all four changed
branches. The installed Android Studio test plugin cleared 600 live captures and recorded
three fresh HTTPS requests. Windows UI verification covered scrolling, the response inspector,
maximize, restore, and live resize.

## Windows memory recovery after Clear [COMPLETED]

Measure retained private memory in the same standalone process before capture and after Clear.
Separate the warmed JVM footprint from allocations that remain after traffic history is gone.
Verify the fix with forwarding active and the workspace open. Use the completed 4,500-request
smoke test for the shortened qualification.

The initial 6,000-request Windows probe found unused committed native heap capacity after Clear.
The Win32 heap optimization reduced private memory by 30 MiB in the same process without a
diagnostic collection. Windows standalone now schedules that operation off the UI thread ten
seconds after a successful Clear. Repeated clears share one pending operation. The architecture
checks and 241 regression tests passed, and the Windows standalone package built successfully.
The packaged smoke test cleared all 4,500 requests, and private memory fell from 717.2 MiB just
after deletion to 678.5 MiB after automatic maintenance. The same runtime forwarded 121 events
through a live SSE stream during Clear and maintenance and captured three fresh HTTPS requests.

## Android Studio Windows release readiness [COMPLETED]

Verify the product dependency boundaries and Windows regressions, then run real proxy traffic
through standalone KNet and the Android Studio plugin. Profile both products at 30,000 and 40,000
captured requests, after Clear, and during repeated capture cycles. Use the same workload before
and after optimization. Record changed-code line and branch coverage, package verification, and
the compatibility and installation evidence needed for Marketplace submission.

- **Architecture and package checks [COMPLETED]**. The IDE classpath contains the SSE parser and
  presentation contracts. The child classpath contains proxy transport and Netty. The architecture
  gate covers the new product modules, and the packaged plugin is compatible with Android Studio
  `AI-261.26222.65.2613.16025427` according to JetBrains Plugin Verifier.
- **Windows regressions [COMPLETED]**. Windows tests cover malformed capture cleanup, file drops,
  POSIX command quoting through Git for Windows, child shutdown, and the separate launch classpath.
- **Memory and paging qualification [COMPLETED]**. The allocation profile identified semantic inspection's
  repeated full traffic-page reads. The replacement reads only recent exchange identities and
  states and bounds inspection work. The page queries leave numbering to the merged history query
  and passed the 100,000-row storage qualification. JaCoCo covered all 50 changed executable lines
  and all 18 changed branches in the inspection and paging changes. At 40,000 saved requests, Windows
  standalone used 821–841 MiB of private memory with the packaged heap settings, compared with
  904 MiB in the baseline. The IDE child used 463–470 MiB independently of the Android Studio process.
- **Live proxy testing [COMPLETED]**. Standalone and the installed plugin each saved exactly 30,000
  and 40,000 live HTTP and HTTPS requests in two cycles. Every Clear returned zero and the same
  runtime captured three new HTTPS requests. At 40,000 rows, the plugin returned the first Traffic
  page in 463–608 ms. The bulk operation deadline allowed Clear to finish without restarting the child.
- **Submission package [COMPLETED]**. The local artifact is `idePlugin-0.2.2.zip`. Physical Companion
  workflows and other IDE and OS combinations remain open in the broader parity qualification.

## Android Studio plugin with full Desktop feature parity [IN PROGRESS]

Add an Android Studio product that hosts the shared KNet workspace, follows the IDE theme, and
connects to a separately running local KNet runtime. The docked Traffic table and inspector rendered
in Android Studio. The docked sidebar uses Desktop’s hover animation. JWT decoding is available
through inline token previews. The plugin packages a shared background runtime and connects source-scoped live
Traffic, capture controls, HTTP inspection, filtering, clipboard presets, and the shared Connect
Device workspace with Desktop's Wi-Fi and Companion cards and setup drawers.
Companion QR refresh is complete in the shared drawer. The code fades in within its existing frame.
The drawer regression verifies that its content and scroll offset stay stable through a delayed
refresh and a retryable failure.
The docked API Studio workspace uses the shared Desktop editors and Collections sidebar. The
runtime connection carries execution, drafts, protocol sessions, Traffic handoff, copy, and export.
The docked workspace shares Desktop's device tabs across Traffic, API Studio, and Connect Device.
Desktop's 40 dp tab row now hosts the IDE's tool-window actions at the right edge, and the native
header is hidden. The packaged UI checks covered device selection and navigation. The Studio
sandbox exercised the native Options menu, Hide and reopen, floating, and changing dock sides.
Physical Companion verification and the remaining feature integrations are in progress.
The shared code editor now reads Android Studio's editor background, syntax colors, and font.
Display verification covered a live switch from Islands Dark to Islands Light in the open JSON editor.
Settings and Certificates mount the Desktop screens against the isolated profile. The setup sandbox
displayed its configured listener port and the runtime's root authority summary.
Protected Traffic, Network Conditions, and Intercepts now use the Desktop editors and the
child runtime's policy library. Studio displayed the Protected Traffic rule editor and the live
Network Conditions dashboard. A local SSE capture rendered decoded event metadata and payloads in Traffic.
The plugin uses the shared Traffic toolbar, persisted scroll and column preferences, per-source
throughput, and bounded adjacent history paging. Studio imported a HAR and sent the resulting draft
to a loopback server. The device setup screens showed an active Wi-Fi proxy and refreshed the
Companion invitation in place. End-to-end qualification is in progress.
Release requires every Desktop workflow to pass in Android Studio against the same source revision.
[Android Studio plugin plan](android_studio_plugin_plan.md)

### Docked workspace header divider [COMPLETED]

Draw one IDE-themed divider across the device tabs and tool-window actions. The docked Traffic
toolbar shares this divider and keeps the rest of its frame.
The Android Studio sandbox showed an even divider below the device tabs, Options, and Hide.
Plugin structure verification and 226 Traffic and Desktop toolbar tests passed. The UI Core
suite recorded 53 passing tests and one file-drop test that expects a Unix path on Windows.

### Traffic table and inspector header alignment [COMPLETED]

Use a shared height for the table's column headings and the inspector tabs so their lower borders
meet at the same level when both headers start at the split pane's top edge.
The render test verified a continuous divider at 100% and 125% scaling. The Traffic test suite
and Android Studio plugin structure verification passed.
The rebuilt Android Studio sandbox showed the Duration and Overview bottom borders aligned at
the split, with the table scrolled to expose Duration.

### Docked sidebar Settings and version footer [COMPLETED]

Pin Settings and the shared KNet branding footer below the scrollable navigation groups. Show
the installed plugin version in the expanded rail and in the logo tooltip.
The shared footer draws the existing logo through the host's Compose renderer. The Android Studio
sandbox showed the installed `v0.2.2`, opened Settings from its pinned gear, and kept the footer
visible while destinations scrolled in a short dock. Plugin structure verification and 11 focused
workspace and navigation tests passed.

### Sidebar version naming parity [COMPLETED]

Use one suite name and version format for both products. The Android Studio footer and logo
tooltip format the installed plugin version as `API & Network Studio v0.2.2`.
The full footer label fits at the normal Android Studio display scale. Plugin structure
verification and 11 focused navigation and workspace tests passed.

### Navigation and Traffic footer alignment [COMPLETED]

Use the Traffic statistics height and border styling for the shared navigation footer so the
divider above the KNet logo meets the Traffic footer in Desktop and Android Studio.
The Desktop render test verified both rail states at 100% and 125% scaling. The Android Studio
sandbox showed the aligned dividers at its normal display scale. Plugin structure verification
and seven focused footer and navigation tests passed.

### Docked navigation top inset [COMPLETED]

Align the first sidebar button with the measured top edge of Start Capture. Preserve the inset
while switching workspaces and keep the Settings and version footer pinned.
The Android Studio sandbox showed the matching top edges at its normal display scale. Plugin
structure verification and eight focused Traffic toolbar tests passed.

## Desktop 0.2.2 release [COMPLETED]

The `devuloopers` account pushed and published Desktop 0.2.2 as Latest from `380e7f1e`.
The release includes the Traffic, Protected Traffic and persisted GraphQL changes. [Desktop 0.2.2](https://github.com/devuloopers/KNet/releases/tag/desktop-v0.2.2)

The Room regression now waits for the breakpoint coordinator to receive the saved rule, and the
toolbar regression waits for the requested scroll position. Both passed on Ubuntu and Windows.
The final tagged revision passed all 10 CI jobs and all 8 release jobs. The feature report recorded
1,693 passing tests. [CI](https://github.com/devuloopers/KNet/actions/runs/45752391854) · [Desktop release](https://github.com/devuloopers/KNet/actions/runs/45752391296)

All 13 native package digests match the attested `SHA256SUMS`. The Windows ZIP contains version
0.2.2 and JetBrains Runtime 21.0.11. All 14 public download URLs returned HTTP 200 without credentials.
The manifest SHA-256 is `78e35f5580dc947e1bdf1cf260ff537aed9a46fbd10503d730f796c100dd8717`.

## Protected Traffic on IPv4-only Windows [COMPLETED]

With IPv6 disabled on Windows, automatic tunneling fails with `upstream_connect_failed` when the
Companion supplies an IPv6 address. The local reproduction confirmed that the same TLS hostname and
port work over IPv4.

- Reuse KNet's dual-stack routing for tunnels with a valid TLS server name. Try the original IPv6
  address first and make IPv4 addresses for that hostname available as fallback.
- Add a socket regression with an IPv6 CONNECT target and an IPv4-only TLS origin. Verify that
  automatic tunneling reaches the origin and the client receives the origin's certificate.

The selector and Protected Traffic socket suites passed on Windows with IPv6 disabled on Wi-Fi.
The new socket test verified the original IPv6 target, an IPv4-only origin, the original TLS
certificate and the forwarded payload.

## Capture pause status for in-flight traffic [COMPLETED]

Pause Capture ends recording for the selected source immediately while its live requests and streams
continue forwarding. Keep the partial record and show **Capture paused** in the Traffic table and
inspector. Present any received HTTP status independently of the capture status.

- Use the existing `capture_paused` reason to distinguish a recording cut from a cancelled request.
- Verify pauses before response headers and during an HTTP response or long-lived stream. Cover
  partial body retention, a received HTTP status, and actual network cancellations.

All seven device-capture socket cases and the targeted Traffic inspector suite passed. The client
received complete HTTP and SSE responses after the pause, and the retained rows report the capture
pause, any HTTP status received before it, and the partial body.

## Compact Persisted Query strip in API Studio [COMPLETED]

Replace the Persisted Query block with a compact two-line strip in its existing slot between the
request bar and request tabs. Place the source status beside the title and **Import manifest** on
the right. Show a shortened SHA-256 with a disclosure for viewing and copying the full hash.

- Show **View query** when the source is available and open it in the existing read-only viewer.
- Keep the request editor and replay behavior intact. Verify unresolved and resolved source states,
  manifest import feedback, and the layout at narrow composer widths.

The API Studio Compose tests passed, including hash expansion and copying, manifest error and
success feedback, and opening the read-only source at a 330 px composer width.

## Exact persisted GraphQL breakpoints from Traffic [COMPLETED]

Add a GraphQL **Match** section to the existing breakpoint drawer. For a persisted request opened
from Traffic, preselect **Exact persisted query** and fill in its SHA-256. Show a shortened hash
with a disclosure for the full value and a line explaining the rule's scope before Save.

- Match the hash on the captured endpoint and HTTP method without requiring a manifest or resolved
  query source. When the request supplies an operation name, use it as an additional filter.
- Offer verified **Operation name** matching and an explicit **All operations on this endpoint**
  choice. Require a scope choice when the captured request lacks a usable hash or verified name.
- Keep the rest of the drawer and existing saved rules compatible. Verify GET and POST, requests
  sharing an endpoint with different hashes, and operations sharing a document hash.

Protocol, application, Room, and Compose tests passed. A captured request with an unresolved hash
produces an exact-match draft. Coordinator tests verify distinct hashes, operation selectors,
methods and endpoint paths, and Room tests cover the old and new saved criteria.

### Windows validation for these four changes

The Windows development distribution, shared Android UI compilation and architecture checks passed.
All 217 Traffic tests passed with test classes isolated after a Compose snapshot threading error in
the shared test process. The broader application run had one unrelated failure in an unchanged copy
test that invokes `/bin/sh` on Windows. The 32 targeted application tests passed. The TLS regression
used local sockets with IPv6 disabled on Wi-Fi. Physical Companion verification remains open.

Logs are in `build/four-pending-validation.log`, `build/four-pending-ui-retest.log`,
`build/four-pending-final.log` and `build/four-pending-traffic-isolated.log`.

## Traffic forwarding status width [COMPLETED]

The running status uses its full label and endpoint width in the shared toolbar scroll area.
Rendered tests verify the complete label at standard, 125%, and 200% display scaling and confirm
it remains reachable after resizing. The Traffic suite, shared toolbar tests, and desktop build passed.

## JWT hover placement in split workspaces [COMPLETED]

The hover preview uses the workspace bounds and opens beside wrapped text when space permits. A
rendered right-hand JSON inspector at 125% scaling verifies placement on the left, stability while
moving into the card, and dismissal on exit. All eleven JWT UI cases pass.

## Responsive JWT preview and local timestamps [COMPLETED]

The preview grows up to 70% of the window height, fits above or below its anchor, and exposes a draggable
right scrollbar on overflow. Date claims show UTC and local time with the offset at each instant. The ten
JWT UI tests and five shared date tests pass, including dragging, anchor placement, date rollover and
daylight-saving offsets. The desktop product and shared Android UI compile, and architecture checks pass.

## JWT preview design refinement [COMPLETED]

The shared preview shows expiry, then the expanded payload and full header. Both sections collapse
independently and can be copied while collapsed. The desktop product compiles, architecture checks
pass, and seven JWT UI cases pass, including reopening a collapsed preview and switching tokens.

## Desktop JWT inspection [COMPLETED]

Traffic and API Studio share a local signed JWT hover card, an editor selection action and a paste surface.
All ten JWT regression cases pass, including captured-header and login-response previews, popup copying,
editor focus, Escape from read-only headers, long claims and oversized inputs. See the
[Traffic inspector guide](traffic_inspector_redesign.md#inspecting-a-jwt).

On Windows the desktop product compiles and the architecture checks pass. Across the formatter, UI core,
editor, HTTP panels, app, Traffic and API Studio suites, 611 of 612 tests pass. The file-drop URI test
expects a Unix path and also fails on the unchanged source at `cc4739ff`. The full validation log is
`build/jwt-windows-validation.log`, with the baseline comparison in `build/jwt-baseline.log`.

## Desktop 0.2.1 release (2026-11-18) [COMPLETED]

Published the user-authorized Desktop patch as `desktop-v0.2.1`, now GitHub's Latest release. All 13 native
packages and the checksum manifest are public; anonymous download checks passed. Companion remains compatible
at 0.2.0. Existing published 0.2.0 tags/releases were preserved and all CI/release gates remained enabled.

Preparation found two scheduling-sensitive qualification fixtures: WebSocket echo/send-completion callback order
and a 64-second load offering that left less than a minute after a valid late flow start. The former now verifies
both exact directional messages; the latter offers 72 seconds while retaining all rate/startup/integrity/memory
bounds. Follow-up qualification separates tunnel setup from payload fairness timing, makes the Clear/Close fixture
use production-like serialized Main dispatch, and preserves intentional narrow-toolbar overflow for long profile
names with enlarged Linux fonts. All original gates remain enabled. Obsolete unpublished release runs are
cancelled before updating the new tag using an explicit remote-object lease.

The published source `708d9773cb968bd1d4916861c83be3baaa3787ce` passed all eight Desktop release jobs and
all ten CI jobs, including four desktop platforms, Android and iOS. The hosted feature reports contain 1,683
passing cases; all three sustained
I/O/memory cases passed. All 13 draft packages match the checksum manifest, signed provenance verifies against
the tag/source/workflow, and the Windows archive contains version 0.2.1 with JetBrains Runtime 21.0.11.
iOS Kotlin qualification and the unsigned Simulator app build passed. Publication and Latest verification
passed after publication at `2026-11-18T15:26:57Z`; see the [qualification report](releases/qualification-0.2.1.md).

## Clear after restart and development presence diagnosis (2026-11-18) [COMPLETED — FIREWALL APPLY PENDING]

The user's stopped desktop retained 24 records in an orphan ACTIVE session. Source Clear correctly avoided live
writers but startup recovery was deferred until the next capture, so Clear/Close silently retained that history.
Reproduce the stopped/restarted case through real desktop DI, recover abandoned sessions before Clear and during
startup, and keep Clear independent of presence/Close state. Preserve active writer rotation and sibling traffic.
Investigate Offline separately: the running JBR listener has no phone connections; its allow rules are Public-only,
while the active LAN is Private and the development Private rule still names the old Azul runtime.

The new interrupted-session integration case failed before the fix. All four real Room/DataStore Clear/Close
cases now pass, including Online presence with a stopped runtime and direct Close before Clear. Shared startup
recovery runs once at bootstrap/first Clear/first capture; Clear no longer depends on pending Close or roster
timing. All 137 targeted cases passed: product 27, application nine, shell 46, Traffic 39 and data 16. Real socket
tests verify Clear keeps the client connected and captures the next exchange; authenticated multi-device and
control-heartbeat suites passed. Desktop compilation, all six architecture checks and whitespace validation
passed. Logs: `build/workspace-interrupted-clear-reproduction.log`, `build/workspace-interrupted-clear-fix.log`,
`build/workspace-clear-presence-qualification.log`, `build/workspace-clear-live-socket-verification.log`.

The narrow Private/LocalSubnet firewall helper was syntax-checked and previewed with the actual JBR executable.
This session is not elevated, so applying it remains an Administrator PowerShell step; no firewall rule or user
traffic was changed for verification. The development app needs a restart to load the code fix. Physical phone
reconnection after applying the runtime rule remains the final environment check.

## Screen-relative initial desktop window (2026-11-18) [COMPLETED]

Start the native desktop window at 80% of the usable screen width and height, centered within the work area that
excludes taskbar/dock/menu reservations. Keep the sizing fraction and readable initial minimums in UI core and
native screen lookup in the desktop product. Seed remembered window state once, retaining normal user resizing
and maximize/restore behavior. Verify desktop compilation, shared geometry and native title-bar regressions.

Implemented a product-owned native work-area snapshot and UI-core initial bounds policy, replacing Compose's
800 by 600 default at the actual window creation site. Desktop/shared Android compilation, the five foundation
and six native title-bar regression tests, all six architecture checks and whitespace validation passed. A JBR
probe on the current 125% display read a 1536 by 912 logical work area and returned a centered 1228.8 by 729.6 dp
window, confirming 80% sizing without applying DPI scaling twice. Logs: `build/initial-window-size-verification.log`
and `build/initial-window-size-native.log`. No running window or user data was changed; restart loads the new size.

## Fractional-scale dropdown label sizing (2026-11-18) [COMPLETED]

Reproduce the Traffic toolbar's clipped Conditions and Smart labels at fractional display scales. Centralize
pixel-accurate text/control width budgeting in UI core, accounting for independently rounded padding, gaps and
icons. Apply it to the shared dropdown and Network Conditions shortcut, retaining width limits, caller sizing,
motion and genuine long-label ellipsis. Verify rendered text at 100/125/150/175/200% display scaling and enlarged
fonts, inspect the actual renders, and run affected UI/architecture checks.

Reproduced both one-pixel shortages at 125% with rendered label/intrinsic-width checks, then fixed the common
rounding budget for dropdown anchors/menus and the Conditions shortcut. The actual 125% Smart/Manual toolbar
renders show complete labels. All relevant regressions passed: 158 tests passed across UI core (50), app shell
(45), Network Conditions (48) and targeted Traffic cases (15). The broader UI-core suite has one unrelated,
unchanged Windows failure: LocalDroppedFilesTest expects `/tmp/a b%20.har` while the native path is
`C:\tmp\a b%20.har`. Desktop and shared Android compilation, all six architecture checks and whitespace validation
passed. Logs: `build/dropdown-fractional-reproduction-width.log`, `build/dropdown-fractional-fix.log`,
`build/dropdown-fractional-toolbar.log` and `build/dropdown-fractional-qualification.log`. See
`docs/traffic_auto_scroll.md` for the matrix and rendered artifacts. Restart the development app to load the fix.

## Device workspace Clear and Close recheck (2026-11-18) [COMPLETED]

Recheck the original reported behavior through desktop composition, actual Room traffic deletion and DataStore
workspace visibility. Verify Clear retains an offline tab, Close removes it after deletion, pairing/sibling history
survive, failures remain retryable, and retained empty tabs survive preference-store reopening. Use temporary test
data; do not clear the user's captured traffic for verification.

The desktop composition test confirms actual source-scoped Room deletion: Clear leaves the empty device tab
selected and durably open; confirmed offline Close deletes subsequent traffic, removes that tab and selects
Other. Sibling traffic and pairing survive both operations. Preference reopen tests verify both retained empty
tabs and persisted Close. A new regression reproduced a transient reconnect followed by disconnect during Close;
the shell now remembers every observed reconnect throughout confirmation and deletion, keeping that tab open.
Failure tests verify Close releases its operation for retry. The integration test, full 42-case app-shell suite,
targeted application/Traffic/data suites, all architecture checks and whitespace validation passed. Verification
used temporary stores; the user's captured traffic was not cleared. A development app restart loads the new fix.

## Windows integrated workspace title bar (2026-11-18) [COMPLETED — MULTI-MONITOR FOLLOW-UP]

Extend the native-backed macOS workspace title bar to Windows with system minimize, maximize/restore and close
controls on the right. Select JetBrains Runtime 21 for Windows run/package tasks, reserve native control insets,
and retain complete system decorations on unsupported runtimes. Verify hit testing, resize/maximize behavior,
tab interactions, runtime fallback, packaging and architecture boundaries. Qualification evidence belongs in
`docs/windows_title_bar.md`; native gestures must be distinguished from automated policy checks.

Implemented the native Windows adapter and layout-owned title-bar host following Jewel. A JBR runtime probe
identified non-reflexive API-proxy equality as the continuous caption fluctuation: direct proxy keys repeatedly
disposed/reinstalled the native bar. Stable binding identity fixes that lifecycle. All six title-bar tests and
39 app-shell tests passed, with architecture checks and a JBR-backed Windows distributable. Verified native
minimize/maximize/restore/close buttons, tab clicks, blank-space double-click and dragging in the packaged app on
Windows 11 at 125%. Physical multi-monitor DPI transitions remain follow-up; 100/125/200% layout checks are automated.

## Website feature tab scrollbar (2026-11-16) [COMPLETED]

Hide the native scrollbar in the feature tab row while retaining horizontal touch, trackpad and
keyboard navigation on narrow screens. Verify overflow containment and tab reachability across engines.

Replaced the explicit thin-scrollbar policy with a hidden native track and WebKit fallback, preserving
horizontal scrolling and clipping vertical overflow. All nine targeted Chromium/Firefox/WebKit cases
passed for scrollbar geometry, keyboard reachability/activation and touch navigation. Build/TypeScript,
formatting and whitespace checks passed.

## Website feature label cleanup (2026-11-16) [COMPLETED]

Remove the repeated feature label above each tab panel's main title; the tab row already identifies
the selected feature. Rebuild the local preview and verify the feature panels still lay out correctly.

Removed the repeated label from all five panels. Build/TypeScript, direct DOM verification and four
targeted Chromium activation/stable-layout cases passed; whitespace validation passed.

## Website motion and default Traffic tab (2026-11-16) [COMPLETED]

Make Traffic the shared default while retaining explicit feature links. Add native browser tab
crossfades, one-time scroll reveals, smooth anchor navigation and restrained hover feedback, with
stable geometry, accessible outgoing panels, reduced-motion support and no animation library.

Implemented shared default selection, native crossfades/scroll reveals and theme-owned hover/underline
timing. Rapid transitions cancel cleanly; focus, unavailable APIs and dynamic reduced-motion changes
retain visible content. All 144 browser cases and 34 unit cases passed. Build/TypeScript, lint,
formatting, source-artwork verification and the strict-source production container passed, including
native animation under its CSP. See [qualification evidence](website_qualification.md#website-motion-and-default-traffic-2026-11-16).

## Website Protected Traffic field spacing (2026-11-16) [COMPLETED]

Match the Protected Traffic artwork's label-to-dropdown gap to the production screen's shared theme
spacing, regenerate verified Compose artwork and review the corrected field in the website preview.

The fixture now uses `KNetTheme.spacing.xs` between its label and selector, matching the existing
desktop field. All eight Compose captures regenerated successfully; source/dimension/hash verification,
the static build/TypeScript and three cross-browser feature activation checks passed. Reviewed the
actual field from the rebuilt local preview. See the
[qualification record](website_qualification.md#protected-traffic-field-spacing-2026-11-16).

## Website feature tabs with hero layout (2026-11-16) [COMPLETED]

Use the initial section's open two-column presentation for the five feature tabs: tabs above larger
feature titles and full screenshots, without the outer card or extra introductory heading. Share layout
and title styling with the hero, preserve responsive stacking and accessible tabs, and retain complete
image proportions and stable panel geometry.

Implemented shared showcase layout/type/spacing, an accessible hidden section heading, larger
proportional screenshots and shared stacked rows that keep image positions steady between tabs.
All 120 Chromium/Firefox/WebKit cases passed, including the added hero-scale checks and stronger
image-position assertions. Build/TypeScript, lint, formatting and whitespace checks passed. Reviewed
actual desktop/mobile previews; [qualification evidence](website_qualification.md#feature-tabs-with-hero-layout-2026-11-16)
records dimensions and retained logs.

## Website feature preview side spacing (2026-11-16) [COMPLETED]

Fit each feature screenshot's visible frame to its own proportions so short desktop viewports do not
leave wide empty side bands. Retain complete top/bottom visibility, stable tab geometry, deferred
loading and no-script/responsive behavior. Verify both frame-to-bitmap fit and viewport containment.

Asset preparation now generates each verified source ratio as external CSS; responsive frames scale
their width and height together, including before deferred images load. This removes wide internal side
bands without cropping or layout shifts. All 117 browser cases passed with stronger bitmap/frame-fit
assertions; the 34 unit cases, build/TypeScript, lint, formatting and whitespace checks passed. Reviewed
the [updated Protected Traffic preview](assets/knet-website-feature-frame-fit.png). See the
[qualification evidence](website_qualification.md#feature-preview-side-spacing-2026-11-16).

## Website feature screenshot containment (2026-11-16) [COMPLETED]

Correct the shared feature-tour frame so every screenshot retains its complete top and bottom, and
cap desktop preview dimensions by the available viewport height. Preserve stable tab geometry,
uncropped source images, deferred loading and the no-script/mobile layouts. Reproduce the reported
short-window case, then verify every tab across browser engines, viewport changes and direct links.

The shared image now fills a constrained box with proportional containment, preserving both 5:3 and
8:5 captures. Desktop frames cap their height from the available viewport without changing tab
geometry. At 1600x670, the Network Conditions preview now ends at 610.8px rather than extending to
800.3px. All 117 Chromium/Firefox/WebKit cases passed, including 27 added regression cases covering
all five tabs at seven viewport sizes, resizing/permalinks and no-script fallbacks. Build, TypeScript,
lint, formatting, artwork freshness and whitespace checks passed. See the
[qualification evidence](website_qualification.md#feature-screenshot-containment-2026-11-16).

## Website feature showcase and automatic Compose artwork (2026-11-16) [COMPLETED]

Implemented the approved responsive page, accessible five-feature tour, conditions/protection panels,
multi-device/Android Companion section and utility highlights. All downloads still use GitHub Releases;
the title is exactly `KNet - Network Inspector & API Studio`. A small local tab module is the only
visitor JavaScript; the actual Compose UI is rendered to static images during the build workflow.

Eight real-component scenarios run in six isolated JVM test owners. Empty per-run staging directories,
visible-label/stable-frame checks, atomic manifest publication and source/dimension/content provenance
prevent stale/missing screenshots from passing release packaging. Two full isolated runs produced
byte-identical PNGs for every scenario. UI/theme/build input changes trigger regeneration in the
existing guarded Actions/GHCR/Coolify pipeline; no new secrets or production Kotlin dependencies were added.

Qualification passed 34 web unit cases, 16 artwork/source cases, 30 existing deployment-guard cases,
six fixture cases/eight scenes, 90 Chromium/Firefox/WebKit cases and six architecture checks. Strict
production npm/container builds passed; a real stale-artwork Docker build was rejected. Reviewed
1440px desktop and 375px mobile renders. Compressed JS/CSS is 4,262 bytes; default hero WebP is 58,102
bytes. The production-container mobile audit scored 99 performance, 100 accessibility and 100 best
practices with zero layout shift; its SEO robot probe is blocked by the retained connection CSP,
documented in the [qualification report](website_qualification.md#feature-showcase-and-automatic-compose-artwork-2026-11-16).

The [completed plan](website_feature_showcase_plan.md) and
[machine-readable evidence](qualification/website-showcase-2026-11-16.json) record scope and checks.
Hosted Actions rendering and Coolify delivery run through the website workflow after source publication;
the qualification report distinguishes completed local checks from hosted delivery.

## Website browser-title separator (2026-11-16) [COMPLETED]

Use the exact homepage title `KNet - Network Inspector & API Studio`, with a regular ASCII hyphen,
and match Open Graph/Twitter titles. The generated 404 title uses the same separator convention.
Production build and all 20 existing metadata cases passed. Direct checks of the built HTML verified
the exact homepage/social titles and 404 separator. Redesign implementation remains pending.

## Coordinated Desktop and Companion 0.2.0 release (2026-11-15) [COMPLETED]

Published Desktop and Companion 0.2.0 from the same verified source commit
`0131e742ea197a55bc9a0137937c360455f23134`. Both release workflows and full CI passed. Desktop is the
repository's Latest release, with 13 native installers/portable archives; Companion provides its signed
Android APK (versionCode 2000). Kotlin iOS qualification and unsigned Debug/Release Simulator builds
passed. The existing Android signing certificate and four native ABIs are preserved.

Preparation restored CI on `master`, aligned product versions, made downstream release checkouts
immutable, protected published releases, and staged drafts until verification completed. Qualification
findings repaired Companion Home movement, Intel macOS SQLite packaging, shared native editor-font
ownership, unregistered upstream-candidate cleanup, host-dependent timer tests, macOS fixture socket-buffer
exhaustion and checksum-manifest self-inclusion. Previously published tags/releases were preserved.

Local checks passed all 185 proxy, 100 editor, 214 Traffic, 48 Companion UI and eight native-driver/migration
cases. Linux x64 additionally passed the combined 224 native Traffic/editor cases. Ten consecutive
100-client runs delivered all 1,000 exact 10 MiB responses within existing resource/time gates. All final
hosted platform, protocol, feature, sustained-I/O, mobile and packaging gates passed on the tagged commit.

Every package checksum matches GitHub's upload digest. Both downloaded manifests have verified signed
provenance for their exact source/tag/workflow, and the Android APK passed package/version/signature/ZIP
checks. Both public release pages and all 16 public asset download links were verified; public checksum
manifests match the verified copies. See the [release qualification report](releases/qualification-0.2.0.md)
for workflow links, findings, signing identity, publication times and physical-testing scope.

## Desktop website preview viewport fit (2026-11-15) [COMPLETED]

Account for desktop browser height as well as width so the full product image is visible on initial
load in shorter browser windows. Scale the image proportionally within the available viewport,
reduce desktop-only vertical spacing with viewport height, and let page content continue scrolling.
Preserve the existing phone/tablet presentation and verify short-window and resize behavior.

Reproduced a 64.6px cutoff at 1600x650 before the fix. The build, lint, formatting, all 39 existing
browser cases and 24 additional short-window/resize checks passed across Chromium, Firefox and
WebKit. Four phone/tablet PNG comparisons remain byte-identical. The image retains its full 5:3
content; the production bundle has no JavaScript and 1,992 gzip bytes of CSS. Evidence is recorded
in [`website_qualification.md`](website_qualification.md#desktop-viewport-height-correction).

## Desktop website hero layout (2026-11-15) [COMPLETED]

Apply the approved split hero at viewport widths of 1100px and above: left-aligned headline and
download action beside the actual product screenshot, followed by compact feature highlights.
Preserve the existing stacked layout below that breakpoint. Keep responsive image sizing accurate,
verify the screenshot fits in common desktop viewports, and compare mobile/tablet renders before
and after alongside the existing browser, accessibility and static-build checks.

The build, lint, all 20 unit cases and all 39 Chromium/Firefox/WebKit cases passed. Additional
rendered checks cover ten widths from 375px through 1920px, including both sides of the breakpoint.
Four phone/tablet renders are pixel-identical to the prior build; the complete preview is visible in
the initial viewport at all six checked desktop sizes. Production remains JavaScript-free with
1,892 gzip bytes of CSS. See [`website_qualification.md`](website_qualification.md#desktop-hero-revision).

## Automatic website delivery through Coolify (2026-11-15) [COMPLETED]

Adapt Giot's verified-release delivery pattern: website pushes/manual runs on `master` build and
verify a production candidate, publish its immutable image, recheck the current branch head before
promotion and the authenticated Coolify request, and validate the queued resource response. Keep
PR verification isolated, credentials in `website-production`, and add redacted webhook/guard tests.

The workflow and standard-library helpers are implemented. All 30 deployment-tool tests passed,
including a real synthetic loopback POST, redacted failure/redirect/bounded-response cases and
current/superseded release guards. actionlint passed. Use repository variable `KNET_SITE_ORIGIN`
and `website-production` environment secrets `COOLIFY_WEBHOOK`/`COOLIFY_TOKEN`; see
[`website.md`](website.md#exact-github-configuration). Registry publication and a real Coolify request
remain unexecuted until the changes are pushed and the destination is configured.

## Website Releases destination (2026-11-15) [COMPLETED]

Use the user-supplied `https://github.com/devuloopers/KNet/releases` URL for both download actions
and the footer Releases link. Remove the desktop filter from public configuration, container
verification and website documentation. The production build and all three existing navigation
cases passed in Chromium, Firefox and WebKit using this exact destination.

## Public React/Vite website (2026-11-15) [COMPLETED]

Implement the selected minimal dark homepage in an independent `products/website` npm product using
React, strict TypeScript and Vite. Reuse KNet branding, show one real product screenshot and three
short feature labels, and route downloads exclusively to GitHub Releases. Follow Aajubaju's static
Node-build/non-root-Nginx container and GitHub Actions/GHCR/Coolify delivery pattern without its
Kotlin/JS or authenticated backend runtime. Cover responsive/accessible behavior, static metadata,
asset budgets, browser checks and packaged hosting; keep domain configuration and live deployment
explicit. The detailed [website implementation plan](website_implementation_plan.md) records seven
phases, acceptance criteria and the agreed scope. Implementation and local qualification are complete;
public-domain configuration and actual registry/Coolify delivery remain pending.

The page is rendered with React at build time and ships no production JavaScript. Local verification
covers 20 metadata/unit cases, 39 Chromium/Firefox/WebKit cases, real headless Compose artwork and a
read-only/non-root Nginx container including browser/CSP checks. Lighthouse's local mobile audit scored
100 in performance, accessibility, best practices and SEO, with zero layout shift. The measured payload
is 1,650 gzip bytes of CSS and a 55,798-byte default WebP image. See
[`website_qualification.md`](website_qualification.md) for evidence and live-delivery boundaries.

## Companion capture-readiness bottom sheet (2026-11-15) [COMPLETED]

Replace the centered capture notice with the Companion's themed modal bottom-sheet presentation.
Reuse the existing capture status and actions for stopped and paused recording, show the selected
desktop's instructions, provide Check again/Not now or Got it, and retain automatic closure and
prompt deduplication. Keep actions touch-sized, expose standard sheet dismissal and scroll guidance
on short/larger-text screens. Verify common UI interactions, presentation state, Android packaging
and shared iOS compilation.

All **116 shared UI/presentation cases** passed with zero failures/errors/skips. Rendered checks cover
bottom anchoring, stopped/paused actions, selected-desktop copy, standard dismissal/scrim taps,
loading/duplicate-tap prevention, automatic closure, modal priority and short/larger-text layouts for
both platform projections. Architecture validation, Android debug assembly and shared iOS device/
simulator compilation passed. The APK contains the new sheet and no legacy capture-dialog class.
Evidence: `/Users/devuloopers/.codex/verification/knet-companion-capture-sheet-2026-11-15/`.

## Content-sized Copy button spacing (2026-11-15) [COMPLETED]

Remove the hidden longest-label reservation from the shared split Copy control. Size the primary
segment to its visible label with normal theme padding, reuse the existing button width animation
for tab changes, and preserve fixed icon/feedback dimensions. Verify label-to-divider spacing,
grow/shrink behavior and existing response/menu interactions at standard/Retina density.

The hidden width reservation is removed. All **52 focused UI cases** passed with zero failures/errors/
skips, including measured label padding, growth/shrink, unchanged feedback bounds and actual response
menu interactions. Architecture checks, desktop/Android packaging and shared iOS compilation passed.
All 3,721 checked classes across 23 modules match the desktop package. Evidence:
`/Users/devuloopers/.codex/verification/knet-copy-spacing-2026-11-15/`.

## API Studio execution Copy menu (2026-11-15) [COMPLETED]

Replace the response icon dropdown with a themed split Copy control and the shared grouped menu.
Quick copy follows Body/Headers/Cookies; menus expose full exchange/summary, request/response,
combinations, protocol and developer formats. Freeze the last execution owner rather than mutable
drafts, read bounded original evidence independently of Traffic capture, preserve incomplete-data
labels and lifecycle cancellation, and show stable copied/error feedback. Reuse Traffic renderers and
core popup navigation; verify real recorder snapshots, tab/menu interactions and stale-owner edges.

- [x] Shared themed split control, grouped catalogue and HTTP/native/live toolbar integration.
- [x] Immutable bounded execution source, shared renderer, real SSE interpretation and decoded gRPC provenance.
- [x] Focused recorder, ViewModel, rendered-menu/tab and product clipboard integration checks.
- [x] Final complete workflow gate, desktop/Android packaging and shared iOS compilation.

Qualification passed **2,017 automated tests across 36 outputs**, with zero failures/errors/skips.
The five new copy suites contain 20 cases, including rendered standard/Retina and narrow/wide tab,
SSE/native menu, lifecycle and clipboard checks. Architecture validation, desktop/Android packaging
and shared iOS compilation passed. All **3,721 checked classes across 23 modules** match the desktop
package, without missing, mismatched or duplicate classes. Native system clipboard interaction remains
manual; automated product checks use an in-memory Compose clipboard. See
[`api_studio_copy.md`](api_studio_copy.md). Evidence:
`/Users/devuloopers/.codex/verification/knet-studio-copy-2026-11-15/`.

## Grouped Traffic Copy presets (2026-11-15) [COMPLETED]

Replace flat Copy actions with a grouped submenu: full/summary, address, request, response, combined,
contextual GraphQL/WebSocket/gRPC/SSE/opaque details, connection/timings/failure, cURL and structured
JSON. Every preset resolves the same frozen exact single/group selection and source; unavailable
items remain explicit. Preserve bounded asynchronous clipboard preparation, body-file leases and stale
source/owner fencing. Derive menu availability from body-free row metadata, resolve actual evidence
through application use cases, and add preset, rendered-menu, lifecycle and product integration tests.

All 43 presets are implemented. Application, actual nested-menu/standard/Retina/narrow-window,
ViewModel, real SSE decoder and product clipboard integration checks passed. The complete workflow
gate passed 1,997 automated tests across 36 outputs with zero failures/errors/skips. Architecture and
desktop packaging checks passed. All 3,683 checked classes across 23 modules match the package, without
missing/mismatched/duplicate classes. Automated product checks use real Room/body files/formatters and
an in-memory Compose clipboard; native clipboard interaction remains manual. Evidence:
`/Users/devuloopers/.codex/verification/knet-traffic-copy-presets-2026-11-15/`.

## Structured Traffic Copy details (2026-11-15) [COMPLETED]

Add Copy details / Copy details (N) to row menus. Freeze exact typed selection and source at menu
creation, resolve canonical records off the UI thread, order them as Traffic, and copy labelled Overview,
Request/Params/Headers/Body and Response sections with formatted JSON. Include relevant GraphQL, framed
protocol and opaque connection evidence. Omit empty sections; disclose missing/truncated/binary data.
Bound metadata, body decoding and total clipboard text, pin body reads against Clear, and cancel stale
source/owner jobs. Use application use cases, product DI and the modern asynchronous Compose clipboard.

Application/formatter/menu/ViewModel/product integration checks passed, including compression,
streaming and message ownership edges. The complete workflow gate passed 1,979 automated tests across
36 outputs with zero failures/errors/skips. Architecture checks and desktop packaging passed. All 3,590
checked classes across 22 modules match the desktop package, with no missing, mismatched or duplicate
classes. Product integration uses real Room/body files/formatters and an in-memory Compose clipboard;
native clipboard interaction remains a manual check. See [`traffic_copy_details.md`](traffic_copy_details.md)
for layout and bounds. Evidence: `/Users/devuloopers/.codex/verification/knet-traffic-copy-details-2026-11-15/`.

## Group-aware Copy destination visibility (2026-11-15) [COMPLETED]

Hide Copy destination in the context menu for a selected group, keeping it for a single row. Opening
on an unselected row replaces the group, so its individual Copy destination command remains available.
Verify request/opaque menus, group export, single-row restoration and rendered standard/Retina popups.

All 206 Traffic cases passed with zero failures/errors/skips. Existing popup checks now cover both
single and group menus for HTTP/opaque rows at standard/Retina density, alongside exact destination
copying after returning to a single row or opening on an outsider. Architecture and desktop packaging
checks passed; packaged classes match the build. Evidence:
`/Users/devuloopers/.codex/verification/knet-group-copy-destination-2026-11-15/`.

## Import close control and Traffic selection outline (2026-11-15) [COMPLETED]

Remove the duplicate bottom Esc Dismiss/Cancel button while retaining the top-right Close control
and Escape keyboard handling. Hide the Traffic viewport outline during multi-selection, retaining
selected-row backgrounds and the existing single-row frame. Verify close/cancel behavior and rendered
single/multiple/single transitions for HTTP and opaque rows across narrow and wide scroll viewports.

All **206 Traffic cases** passed with zero failures/errors/skips, including rendered mixed HTTP/opaque
group selection, preserved backgrounds, complete single-row frames before/after horizontal scrolling,
top-right Close and retained Escape handling. Architecture checks and desktop packaging passed.
Evidence: `/Users/devuloopers/.codex/verification/knet-import-close-selection-outline-2026-11-15/`.

## Continuous file-import overlay and Traffic cleanup (2026-11-15) [COMPLETED]

Keep one theme-owned in-window surface mounted from drag entry through native handoff, validation,
record selection and action preparation. Preserve surface identity and bounds, reserve the handoff
before native drag-end, fence late native callbacks after dismissal, and use this same surface for
Import. Offer only API Studio, Intercept, Network Conditions and Protected Traffic drafts. Remove
Open in Traffic, its history viewer/ViewModel/DI/routing/tests and unused body-preview use case; keep
the bounded parsers and draft preparation. Verify per-frame continuity, exit/Escape/error/cancellation,
background input blocking, bounded selection and real policy/editor integration.

Qualification passed **1,957 automated cases across 36 complete outputs**, with zero failures/errors/skips.
The six focused import/overlay suites contain 29 cases, including frame-by-frame surface and heading
identity/position checks across reservation, native end, parsing, ready and error states. Desktop/Android
packaging and shared iOS simulator compilation passed. All **3,569 checked classes across 22 desktop
modules** match the package; explicit archive inspection found zero obsolete viewer/action/table classes.
Native Finder/picker acceptance remains interactive. No running user app or physical-device UI was driven.
Evidence: `/Users/devuloopers/.codex/verification/knet-continuous-import-2026-11-15/`.

## Shared import dialog and live file-drop overlay (2026-11-15) [COMPLETED]

The initial shared file/action chooser replaced immediate import-screen navigation and added pre-release
feedback, bounded validation and typed editor drafts. Its Open in Traffic action and second native dialog
have been superseded and removed by the continuous-overlay cleanup phase above.

Initial qualification passed 1,958 automated cases across 36 outputs, desktop/Android packaging and shared
iOS compilation. Initial evidence: `/Users/devuloopers/.codex/verification/knet-capture-drop-dialog-2026-11-15/`.
See [the current four-action workflow](capture_drop_actions.md) for supported behavior.

## Traffic right-click selects its context row (2026-11-15) [COMPLETED]

Select/focus an unselected Traffic row before showing its menu. Right-clicking a member of an existing
multi-selection preserves that group and its range anchor while moving inspector focus to the clicked
row. Add a reusable pre-open menu callback and a typed context-selection gesture; execute it once per
secondary-button press. Verify actual pointer input, HTTP/opaque rows, export scope and existing menus.

Full shared UI and Traffic suites plus existing app toolbar checks passed, including four new
model/ViewModel/rendered regressions. Shared iOS simulator compilation passed. Actual pointer tests
verify selection before menu display, exactly one opening per click, mixed HTTP/opaque groups and
unchanged group export/range anchors. Evidence:
`/Users/devuloopers/.codex/verification/knet-context-row-selection-2026-11-15/`.

## Initial Traffic selection participates in export (2026-11-15) [COMPLETED]

Register the initially focused row in the same typed selection used by Export, so startup shows
Export (1) and exports that exact HTTP or opaque record. Initialize once per source/filter lifecycle;
preserve selection across arrivals/paging and respect explicit clearing or toggling the last item off.
Verify startup, empty-to-live transitions, filter/source changes, range anchors and export snapshots.

The full Traffic module and existing app toolbar checks passed, including four new model/ViewModel
regressions and extended paging/source-restoration assertions. Initial HTTP and opaque selection exports
the exact typed record immediately, while explicit deselection survives live refresh and device switches.
Evidence: `/Users/devuloopers/.codex/verification/knet-initial-export-selection-2026-11-15/`.

## Import/export action labels (2026-11-15) [COMPLETED]

Remove literal trailing ellipses from Traffic Import/Export, selected-count and row export actions,
and the shared API Studio response Export/Save export controls. Retain counts and existing behavior;
update the current documentation and existing rendered interaction assertions.

All six existing Traffic toolbar/menu and API Studio response-export cases passed. Counts remain
visible; narrow/resized toolbar access, command routing and stable response button bounds passed.
Evidence: `/Users/devuloopers/.codex/verification/knet-export-labels-2026-11-15/`.

## Traffic menu action order and feature icons (2026-11-15) [COMPLETED]

Place Export and Copy destination first, followed by a divider and the icon-labelled sidebar feature
actions: API Studio, Intercepts, Network Conditions and Protected Traffic. Preserve replay eligibility,
selected export and the existing three protected destination commands. Add optional submenu icons to
the shared menu component and reuse KNet's shield icon. Verify existing menu interaction/render cases.

All **11 existing menu navigation/render/routing cases** passed, including request and opaque popups at
standard/Retina density. Desktop packaging and shared iOS simulator compilation passed. All 3,543 checked
classes across 22 desktop modules match the rebuilt package. Evidence:
`/Users/devuloopers/.codex/verification/knet-traffic-menu-order-2026-11-15/`.

## Grouped Traffic connection-handling menu (2026-11-15) [COMPLETED]

Replace flat Tunnel/Inspect/Block shortcuts with a shared-theme Protected Traffic submenu, available
from opaque records and ordinary captured request rows. Remove selection-management menu helpers;
retain keyboard/modifier selection, context-aware selected export and supported API Studio actions.
Add typed canonical-record resolution for new destination rules, preserving host/port, authenticated
workspace, rule replacement and publication fencing. These shortcuts configure future connection
handling; existing proxy TLS/CONNECT capabilities remain unchanged. Qualify hover/click/keyboard,
dismissal, popup edge placement, action routing, source isolation and ordinary-request rule persistence.
The full gate caught a pre-existing follow-up regression from the previous toolbar fix: long operational
status could displace Clear at minimum width/larger text. Keep capture actions before optional status
and file actions, bound status width in the design system, and rerun that existing rendered regression.

Qualification passed **1,924 automated cases across 36 complete outputs**, with zero failures/errors/skips.
Rendered request/opaque menus passed at standard/Retina density; the product integration verifies the same
commands through real Room persistence and the runtime TLS policy while keeping the other device isolated.
The minimum-width/larger-text toolbar regression passed. Desktop/Android packaging and shared iOS UI
compilation passed; all **3,543 checked classes across 22 desktop modules** match the rebuilt package.
Native interactive acceptance was not repeated. See [menu behavior and qualification](traffic_context_menu.md).
Evidence: `/Users/devuloopers/.codex/verification/knet-traffic-menu-2026-11-15/`.


## Traffic toolbar initial-width clipping (2026-11-15) [COMPLETED]

The shared leading-overflow toolbar subtracted the horizontal scrollbar gutter from the 32-dp control
row. At initial narrow window sizes this clipped Start/Pause Capture, Clear and file action buttons.
The theme-owned scrollbar now occupies its own row below full-height controls; trailing controls stay
aligned to the 32-dp control row. Removed incompatible weights from the capture status inside the
intrinsically measured scroll lane. Render checks cover initially narrow/wide layout, repeated resizing,
horizontal access, real Capture/Clear labels and standard/Retina density. All **34 shared UI cases** and **179 Traffic cases** passed with zero failures/errors/skips, including the
new initial-size/resize render regressions. Desktop packaging passed and the affected module classes match
the rebuilt package. Existing toolbars without leading overflow retain their original height. Evidence:
`/Users/devuloopers/.codex/verification/knet-toolbar-height-2026-11-15/`.


## Two-device performance and capture workflow follow-up (2026-11-15) [IMPLEMENTED — ACCEPTANCE FOLLOW-UP]

User-authorized sustained two-device testing and measured desktop optimisation, retaining clean architecture,
Koin/application boundaries, per-device policy isolation and existing capture history. Distinguish controlled
before/after workloads from samples collected during compilation. Keep devices/Mac awake for active cohorts,
check presence every two minutes, qualify background/screen-off behavior separately and restore changed settings.

1. **[COMPLETED] Baseline and research:** verify two unique physical devices, existing Companion/control
   health, idle/load CPU/RAM/GC/socket/latency/throughput measurements and documented external capture formats.
2. **[COMPLETED] Multi-select export:** stable typed selection with platform additive/range/select-all/clear
   behavior, explicit selected-count export, frozen IDs/order/source, pagination/arrival/filter/clear edges,
   native/HAR serializers reused, no silent expansion to unrelated devices or filtered results.
3. **[COMPLETED — HARDWARE UI ACCEPTANCE PENDING] Companion capture readiness:** report authoritative per-device desktop capture state over the
   authenticated control boundary; show a clear start-capture dialog when connecting while capture is stopped
   or paused, update/dismiss on activation/reconnect and never misreport forwarding as recorded traffic.
4. **[COMPLETED] External capture import:** content-detected HAR interoperability with HTTP Toolkit, Charles
   and other HAR exporters, plus documented Charles interchange support where faithful decoding is available.
   Retain originals/availability/timings for draft validation, isolate file metadata from live identities, provide
   cancellable bounded parsing and explicit unsupported-format/schema/partial-data reporting. The shared
   action chooser and pre-release drag feedback are covered by the import-dialog phase above.
5. **[COMPLETED — FULL VPN SOAK RETEST PENDING] Optimisation and qualification:** identify actual bottlenecks, add focused regressions,
   rerun equivalent workloads and protocol/policy/storage/UI gates, sustained resource/fairness and physical
   cohorts, package verified outputs and publish measured before/after results plus remaining boundaries.

Final workflow gate passed: 1,903 cases across 36 outputs, zero failures/errors/skips; 14 Apple native
cases, Android APK, macOS distributable and shared iOS UI compilation passed. All 3,540 checked production
classes across 22 desktop modules match the package. The original VPN soak exposed unilateral raw-tunnel
EOF retention exhausting admission after about forty minutes. Bounded idle half-close drain is repaired;
32 local and 24 physical abandoned lifetimes repeatedly recovered a four-slot budget. Independent physical
speed/breakpoint checks passed. Short screen-off control presence passed; power settings and task-owned
fixtures were cleaned/restored. Native UI acceptance and a fresh full-duration VPN soak after restarting
into the fixed desktop remain. See [executed evidence and boundaries](two_device_capture_workflow_qualification.md).

## Capture file drag-and-drop actions (2026-11-15) [COMPLETED]

Implemented through the continuous import-overlay phase above. Drag entry, accepted native handoff,
validation, record selection and four editor choices share one surface. Files never become a Traffic source.
Earlier generated concepts remain visual references; Open in Traffic from those concepts was removed.
See [the current workflow](capture_drop_actions.md) for ownership, limits and qualification.

## Traffic and API Studio export (2026-11-14) [COMPLETED]

Deliver export only through one shared KNet Capture/HAR workflow. Traffic uses its existing row
context menu (right-click) plus source/filter export. API Studio places a persistent Export action in
the response summary toolbar beside Copy/Clear, enabled only for server-response evidence from its
current execution. Preserve the original sent request through draft edits, independent of Traffic
capture, and explicitly identify streaming/partial results and format limitations.

Use versioned portable archives, frozen source/execution snapshots, bounded payload reads and
background atomic file writing with progress/cancellation. Retain per-device grouping and protocol
evidence without exporting live policy activation, registrations or private credentials. Qualify
response gating, all supported protocols, privacy transforms, concurrency with Clear/capture, large
payloads and stable responsive UI. The final gate passed **1,747 tests across 34 complete outputs**,
zero failures/errors/skips, including 35 new export-specific cases. Architecture/ledger validation and
desktop packaging passed. A 32 MiB byte-verified archive completed in 950 ms without positive retained
heap growth after cleanup. Native UI, physical devices and named foreign-tool acceptance remain separate;
see [the qualification matrix](traffic_export_qualification.md).
See [the export plan](traffic_api_studio_export_plan.md) for phases, UI placement and acceptance cases.

## Inspector selection stability audit (2026-11-14) [COMPLETED]

Fix Future connections resetting to Loading/unselected buttons on equivalent TLS row changes. Render
current saved/default policy immediately from canonical bounded row metadata and the explicit source,
then reconcile against canonical flow/ingress asynchronously. Never reuse another target's action or
historical evidence, never infer automatic fallback from a different connection, and fence callbacks
against an obsolete selected row. Keep policy previews live while metadata is loading and resolve missing
history/errors authoritatively. Audit the remaining inspector sections and verify stable mounting/layout
for HTTP, GraphQL, gRPC, WebSocket/GraphQL WS, SSE and opaque traffic with headless rendered tests.

The complete gate passed **1,708 tests across 33 outputs**, zero failures/errors/skips, and desktop
packaging passed. All 385 affected application/inspector/design-system/app-host cases passed. Tests
compare identical TLS action pixels/bounds/nodes across 24 transient frames and check protocol navigation
across 168 row-change frames. See [the inspector audit](inspector_stability_audit.md) for findings and limits.

## Per-device Start/Pause Capture (2026-11-14) [COMPLETED]

Scope toolbar commands and status to the captured authenticated device or Other traffic. Keep one proxy,
control service and canonical writer. A device starts recording only when explicitly started; switching
or reconnecting does not change its process-session recording choice. Restarting the desktop begins
with capture stopped, matching the existing lifecycle. Start/Pause commands retain their original source
through tab switches; port changes retain every source's choice. Low-level administrative global APIs
remain available for existing headless integrations.

Pause terminalizes only that source's active capture handles without closing transport sockets or
rotating siblings' capture ownership. Existing recorded requests/streams end at the pause boundary;
resume records new complete requests/streams, never fabricating missed HTTP body bytes or frames.
Forwarding, device presence, Network Conditions and Protected Traffic continue. Prevent new breakpoint
pauses for the stopped source while preserving already pending decisions for explicit resolution.
Other traffic, including API Studio capture routing, uses its own admission state.

Verify source identity, independent commands/status, rapid switching/retries, existing keep-alive/H2
connections, in-flight bodies/messages/opaque tunnels, pending interception ownership, live shaping,
clear/rotation/reconnect and lifecycle cleanup with unit, Room, rendered UI and real-socket scenarios.
Run the complete policy/protocol regression gate and package desktop/Android without launching desktop.

Qualification passed **1,698 tests across 33 complete outputs**, with zero failures/errors/skips,
including six new authenticated socket cases and partial HTTP/framed/opaque capture cuts. Desktop and
Android packaging, shared UI Apple compilation, architecture and ledger validation passed. The paused
record label is Capture Paused. See [capture evidence and physical boundaries](device_capture_qualification.md).

## Automatic exact-rule replacement (2026-11-14) [COMPLETED]

Remove the replacement opt-in from all rule editors. Save atomically disables an exact matching
activation only for its captured device, retains previous definitions and sibling activations, and
reports committed replacement IDs for a short named-device confirmation. Overlapping matches retain
normal precedence; inactive edits, stale revisions, authorization and rollback safeguards remain.
Qualify same-library replacements, selector differences, concurrent saves and all three manager flows.
Traffic quick-add must reopen the active Network Conditions alternative after replacement, retaining
the inactive-only edit path without activating it.

The complete gate passed **1,674 tests across 33 outputs**, with zero failures/errors/skips.
Real Room rollback/concurrency, all three manager flows, confirmation expiry and an authenticated
queued-stream replacement scenario passed. Desktop/Android packaging, shared UI Apple simulator
compilation and architecture/ledger checks passed. Physical UI acceptance was not rerun for this follow-up.

## Rule availability wording (2026-11-14) [COMPLETED]

Use Available to with All devices or Only this device and its captured name across all three rule
editors. Reuse the same labels in rule lists, explain that creation enables only its captured device,
and remove library/workspace terminology from availability help and deletion messages. Keep storage
ownership and per-device activation semantics unchanged. All 231 affected application/design-system/manager
tests passed without failures or skips; Apple simulator compilation and desktop packaging passed.

## Shared rule libraries and per-device activation (2026-11-14) [COMPLETED]

Implemented Shared/private rule definitions and independent device activation across Intercepts,
Network Conditions and Protected Traffic. Creation chooses All devices or Only this device;
both workflows atomically enable only the captured workspace. New devices discover Shared definitions
without inheriting activation. Matching uses full authenticated identity, independently of selected tabs.

Room v39 preserves legacy rules/settings for existing registered devices and Other traffic. Workspace
settings, bandwidth budgets, queues, telemetry, TLS fallback and pending ownership are separated. WSS/HTTPS
packet-policy delivery resolves the authenticated principal. Editors and delete confirmations freeze their
original target, revision and disclosed usage; Shared impact, private duplication and automatic exact replacement
are supported. Clear/Close retain policy; explicit Forget removes registration/credentials and private policy.

Initial qualification passed 1,664 automated cases across 33 complete task outputs with zero failures/skips,
architecture and ledger gates, three sustained/resource cases, 13 Apple native control cases, desktop/Android
packages and Apple compile/link checks. Both attached Android phones passed eight payload-verified requests
for independent upload/download budgets and interception ownership. Additional desktop UI, actual Companion
TUN/UDP and signed Apple hardware acceptance remains explicitly separate. See
[the plan](device_policy_libraries_implementation_plan.md) and
[the evidence report](device_policy_libraries_qualification.md).

## Traffic Clear performance and deferred cleanup (2026-11-14) [COMPLETED]

Remove full-table body-reference scans with a preserved-data migration, batch deletion acknowledgements,
and run durable file cleanup in one bounded process-owned worker with retries and startup recovery.
Keep capture rotation and metadata deletion crash-safe, preserve sibling devices and new traffic, avoid
redundant page refreshes during clear, and verify distinct-body/large-stream scale plus concurrency edges.
Record measured before/after results without clearing or migrating the user's running database.

Schema v38 now adds indexed body references and durable retry deadlines. Clear commits metadata/outbox work
without filesystem waits or whole-session body-ID lists. One startup-owned reactive worker drains all batches,
uses batched acknowledgements and bounded retry backoff, and shares serialization with startup recovery.
Targeted migration, cleanup, large-stream, blocked-file and UI tests pass; the actual Room 5,000-exchange clear
measured 291 ms (258 ms in the full suite). All 1,560 feature-gate cases across 30 tasks,
architecture/ledger checks and desktop packaging passed. The additional 100,000-row query/storage baseline
passed, bringing the total to 1,561 cases across 31 tasks with zero failures/errors/skips. Packaged storage,
data, Traffic UI and product classes match tested output. Fourteen new regression methods cover migration,
retry/cancellation/acknowledgement failure, real files, large streams, blocked cleanup and UI invalidations.
The running app/database were left unchanged; rebuild/restart activates v38 and the process worker. See
[Traffic Clear performance](traffic_clear_performance.md) for measured scope and the updated distributable.

## Connection EOF cleanup and upgraded-flow completion (2026-11-14) [COMPLETED]

Fix retained peer-closed HTTP/TLS/gateway connections and incorrect normal WebSocket/GraphQL WS terminal
failures. Preserve legitimate half-close responses, drain pending writes and asynchronous transforms before
completion, and release sockets/admission exactly once. Add failing EOF, delayed-response and write-failure
regressions, run real authenticated-carrier end-to-end churn, then repeat the connected-phone checks.

Implemented HTTP/TLS EOF retirement, selected HTTP/2 parent/child response drain, and upgraded/raw relay
socket release. Added 19 regressions covering delayed writes/transforms, failure races, duplicate EOF,
HTTP/HTTPS keep-alive, secure WebSocket close and multiplexed responses. All 1,546 automated cases
across 30 tasks passed with zero failures/errors/skips, as did architecture checks and desktop packaging.
The repaired desktop's 167 packaged engine classes matched the tested output; it remains open at the user's
request. The connected phone passed 199 client assertions: 150 persistent closes, 20 repeated WebSocket/GraphQL
WS closes, the 25-case protocol matrix, and HTTP/2 concurrency/cancellation/recovery. All 223 generated LAN
connections closed; persistent HTTP post-response close was at most 35 ms; the upgraded rows stayed COMPLETED
past the previous timeout window. Removed the disposable client and origins, retaining capture, pairing and
certificates; Companion remains connected with conditions off and zero rules. See
[connection lifecycle qualification](connection_lifecycle_qualification.md). Longer soak, multiple physical
devices and the excluded platform/UI matrix remain separate qualification.


## Companion cleartext HTTP/2 and gRPC repair (2026-11-14) [COMPLETED]

Repair the authenticated Companion CONNECT path so a cleartext HTTP/2 preface selects the existing H2
pipeline instead of TLS inspection. Preserve destination/device attribution, canonical stream capture,
gRPC framing/trailers and ordinary HTTPS behavior. Add fragmented/coalesced/truncated-preface regressions,
exercise the authenticated gateway end to end and repeat all-cardinality checks on the attached phone.

Implemented bounded CONNECT preface selection and a security-keyed cleartext H2 upstream pool. Targeted
preface and authenticated gateway/gRPC cases passed, including live bidi response, trailers and cancellation.
The fixed distributable is open at the user's request. All six formerly failing phone cases passed, as did
24 concurrent H2C requests, live bidi cancellation/recovery and the 25-case protocol transport matrix.
Room retained 39 cleartext H2 exchanges with HTTP/2 on both legs, zero TLS time and correct device identity;
36 native gRPC message records and status/trailer metadata were retained. All five protocol gates plus GraphQL/
formatter suites passed 1,054 cases (nine new regressions), zero failures/errors/skips, along with architecture
checks and desktop distribution creation. Removed the test client/origins and left the repaired build open,
Companion connected and conditions off. See [repair evidence](companion_h2c_forwarding.md).
No Companion reinstallation or pairing change is needed.


## Supported-protocol qualification (2026-11-14) [COMPLETED WITH FINDINGS]

Run the current HTTP/1.x, HTTPS/CONNECT, HTTP/2, GraphQL HTTP/persisted query, SSE, WebSocket,
GraphQL WebSocket and native gRPC qualification matrix. Extend the attached-device transport checks
with independent controls where available. Keep experimental maturity, known EOF/admission failures,
desktop-UI limitations and unavailable HTTP/3/QUIC/WebTransport support explicit in the final report.

Automated protocol gates completed: 1,045 tests across 21 tasks, zero failures/errors/skips. The new
25-case Companion matrix passed 19; six H2C/gRPC cases failed and passed independent VPN-off phone
controls. All 16 isolated TLS/H2/WSS/gRPC controls and all 16 direct-origin controls passed after correcting
reset/oversize-close harness expectations. A separate 120-second SSE codec churn check passed 2,949,837
byte-exact streams. Restored VPN, verified recovery traffic/control WSS, removed disposable fixtures/client,
and retained user settings/data. The three data-path release blockers remain open. See
[protocol qualification](protocol_qualification_2026-11-14.md) for protocol boundaries, evidence and exclusions.

## Connected Android qualification (2026-11-14) [COMPLETED WITH FINDINGS]

Exercise the attached physical Companion against the available desktop: authenticated WSS lifecycle,
background/lock and reconnect behavior, repeated VPN stop/start, real traffic/source attribution, and
controlled upload/download shaping where accessible. Preserve pairing, certificates and existing captures;
record observed results, defects and unavailable multi-device/iOS/native-window scenarios separately.

Reran 892 multi-device automated cases and all eight retained real-LAN Wi-Fi fixtures. Physical checks passed
the eight core transfer/protocol cases, GraphQL WebSocket subscription delivery, five VPN cycles, Wi-Fi and
desktop restart recovery, Companion process recreation, five-minute control observation, screen-off connection
continuity, real global bandwidth/Offline behavior and an exact host/port override. Found retained data sockets,
incorrect WebSocket terminal outcomes, and a clear-text HTTP/2/gRPC VPN failure confirmed against direct phone
controls. An isolated new duplex EOF regression fails against the unchanged implementation. See
[physical qualification](physical_android_qualification_2026-11-14.md) for evidence and remaining scope.

## Connected-device data-path defects (2026-11-14) [COMPLETED]

Repair and regress EOF/TLS-close cleanup across the actual authenticated gateway and internal proxy; prevent
retained closed-peer sockets from exhausting shared loopback admission. Correct normal WebSocket/GraphQL
WebSocket closure outcomes and handle both-input EOF without waiting for an IO error. Companion clear-text
HTTP/2/gRPC forwarding was repaired and physically verified in the completed phase above. Repeat lifecycle
qualification and longer soak before promoting overall stability. The EOF and upgraded-flow lifecycle
defects were repaired and requalified in the completed connection cleanup phase above; longer release
soak and the excluded physical platform/device matrix remain separate qualification.

## Companion VPN stop crash (2026-11-13) [COMPLETED]

Investigate the connected Android device's crash during VPN stop, repair the transport lifecycle at its
owning boundary, and cover active TCP/UDP shutdown and peer-disconnect races with real-socket regressions.
Verify the affected Companion tests and Android build while preserving pairing and certificate state.

The device crash was an uncaught SocketException from an open SOCKS UDP control reader during teardown.
Contained expected I/O errors at the accepted-client boundary while retaining completion cleanup and normal
cancellation/error propagation. Five new real-socket cases cover open UDP/queued work, incomplete negotiation,
peer resets beyond the connection limit, active direct TCP, and repeated gateway lifetimes. Four cases failed
against the original handler. Passed 111 Android host/product tests, all six architecture checks and APK assembly.
Updated the connected Samsung in place and verified three VPN start/stop cycles with the same process, retained
pairing/certificate, and clean inspection start/stop logs. Left the app ready with VPN stopped.

## Device tab labels and overflow (2026-11-13) [COMPLETED]

Show one identity suffix by removing only the matching generated Companion suffix from the displayed name.
Keep stored names and identities intact. Allow content-sized tabs up to 360 dp, retain one-line horizontal
overflow, and show the complete label on name hover using the shared tooltip. Preserve tab styling and actions.

Verified 70 UI tests (32 UI-core and 38 app-shell), zero failures/errors/skips, all six architecture checks
and desktop distribution creation. Inspected the rendered Samsung label, natural widths and long-name
ellipsis. Hover entry/exit and independent Close help are covered by rendered interaction tests.

## Companion certificate challenge response (2026-11-13) [COMPLETED]

Investigate the connected Android Companion's verification failure. Its log reports a platform-trusted
transport IllegalArgumentException after the installed-root lookup. Reproduce the shared HTTP client's
handling of the desktop's successful bodyless 204 response, preserve TLS/root/transport pinning and nonce
validation, add common/native HTTP interoperability regressions, and verify Android/iOS builds.

Fixed bodyless 204 handling in the shared client. Nine new regression cases cover common framing, native
OkHttp TLS and the production Ktor gateway. Passed 173 automated executions (93 Android, 51 desktop, 29 iOS
Simulator), all architecture checks, Android APK assembly and both Apple-target compilation checks. Updated
the connected Samsung without clearing app data and observed Certificate verified; VPN start remains user-owned.

## Compact device tab styling (2026-11-13) [COMPLETED]

Match the supplied compact-tab reference: separate rounded controls, a blue selected outline/tint,
quiet inactive surfaces, spacing between tabs and secondary identity text. Reuse KNet theme tokens
and preserve the 40 dp strip height, overflow, native hit regions, presence, selection and Close/Clear
behavior. Verify existing rendered interaction checks and the desktop build without launching KNet.

Verified 67 UI tests (32 UI-core and 35 app-shell), zero failures/errors/skips, all six architecture checks
and desktop distribution creation. Inspected the actual rendered compact tabs at 2x display density.

## Device tab visibility and scoped close (2026-11-13) [COMPLETED — PHYSICAL CHECKS PENDING]

Show connected/reconnecting devices and offline devices with locally retained HTTP or opaque traffic.
Hide offline empty devices without removing pairing. Add confirmed offline tab Close and route offline
Traffic Clear through the same confirmation; online Clear keeps the tab. Keep Other traffic as a stable
fallback, preserve other devices' history, and test source targeting, cancellation, reconnect races,
zero-byte TLS history, storage invalidation, and title-bar close accessibility without launching KNet.

Implemented with 10 new regression cases. Both qualification gates passed: 875 tests, zero failures/errors/skips,
all six architecture checks, desktop distribution, Android APK and Apple build/test gates. Physical Close/Clear
and native-window verification remains with the user. See [qualification](multi_device_qualification.md).

## Multi-device Traffic workspace and macOS title bar (2026-11-13) [COMPLETED — PHYSICAL CHECKS PENDING]

Add Chrome-style device tabs using existing authenticated Companion identities and display names. Keep each
device's Traffic rows, counts, filters, inspector state, actual throughput and Clear operation separate while
background capture continues. Retain selectable offline tabs/history and put traffic without a verified paired
identity in an explicit Other traffic view. Use VPN-owned authenticated WebSocket presence with bounded leases,
reconnect fencing and existing pinned desktop trust. Keep capture start/pause, Network Conditions and existing
policy matching global. Preserve native macOS window controls and behavior; Windows/Linux custom decorations
and recognition/merging after Companion identity loss are deferred.

The detailed phases, module ownership, automated test matrix, migration/resource checks and physical/native
qualification checklist are in [Multi-device implementation plan](multi_device_implementation_plan.md).
Implementation includes typed source/presence contracts, indexed canonical-history isolation, scoped Clear,
source telemetry, device workspace state and the native macOS adapter. Qualification is tracked in
[Multi-device qualification](multi_device_qualification.md). The approved control transport is Ktor WebSockets/Netty on desktop and pinned native Ktor clients on Companion.
It carries presence, revisioned packet policies, apply acknowledgements and session notifications. HTTPS
pairing, refresh, certificate verification and recovery remain available. Both qualification gates passed:
875 automated tests with no failures or skips, including resource/scale checks. Desktop and Android builds
plus Apple Simulator/framework/device-target checks passed. Physical-device, real-LAN and native-window
gesture verification remains assigned to the user.

## Companion certificate check before download (2026-11-12) [COMPLETED — PHYSICAL CHECKS PENDING]

Check the active desktop's exact certificate after QR pairing before presenting download/install actions.
Already-trusted certificates may continue without a new export; missing trust opens setup, while unavailable
verification shows a retry path. Preserve system installation, authenticated trust challenges, durable enrollment
and separate inspection consent. Cover trusted/missing/rejected/offline states, repeated scans, desktop/root changes,
late results and removal in shared presentation/UI tests, then compile Android and iOS product paths.

Delivered verification-first Checking/Verified/Download/Installation/Retry phases in the common Companion UI.
An exact already-trusted root can explicitly continue and persist enrollment without exporting a new file.
Download is offered for missing trust; a failed/deferred check exposes its reason and Retry. Progress follows trust
independently of exported files. Attempt/desktop/root fences reject stale callbacks, incomplete verifier results
become retryable, and enrollment save failures can retry without downloading. Authoritative removal/rejection
reopens setup; temporary outages preserve an already enrolled Home. Inspection and VPN consent stay separate.

Added 21 regression cases, including two rendered-screen checks. Four new regressions failed against the original
implementation before the repair. Final shared, Android-host/product and iOS Simulator qualification passed all
440 tests with zero failures/errors/skips. Android debug APK assembly, iOS Simulator framework linking, iOS device
and shared-platform compilation, all six architecture checks and git diff --check passed. Product apps were not
installed or launched and physical certificate installation/trust checks remain pending. Builds used isolated
outputs. Logs: /tmp/knet-companion-certificate-check-baseline.log and
/tmp/knet-companion-certificate-check-qualification.log.

## Traffic throughput initial zero readings (2026-11-12) [COMPLETED]

Show 0 kbps for both Traffic footer directions before the first sample and after monitoring resets. Preserve
the reserved number widths, footer height, measured rates and explicit post-start measurement gaps. Verify
the existing rendered footer checks and isolated desktop compilation.

Both directions now start and reset at 0 kbps. Extended the existing footer checks to verify identical indicator
bounds from startup through the first sample, unit changes, reset and later unavailable intervals. Both rendered
footer tests passed with zero failures/errors/skips; desktop compilation, all six architecture checks and
git diff --check passed. Verification used isolated outputs without launching the app or opening user data.

## Shared traffic-control screen headers (2026-11-12) [COMPLETED]

Unify Intercepts, Network Conditions and Protected Traffic with a shared UI-core screen layout and header.
Use one title/subtitle typography, page inset, header height and action placement policy. Match the Intercepts
title to its sidebar label and retain every existing action, table and drawer. Verify alignment, narrow/larger-text
action overflow, feature tests, shared-platform compilation and isolated desktop compilation.

Delivered reusable KNetScreenLayout/KNetScreenHeader in UI core and adopted them in all three traffic-control
screens. Titles use the same 20sp display token, subtitles the same 12sp body token, with matching 24dp side/16dp
top insets and a shared minimum header height. Intercepts now matches its sidebar title. Measured actions stack
and flow when necessary without moving the title baseline; short windows use shared reduced content gaps so
Rules/Profiles retain their scrolling area. Existing policy/interception actions, tables and drawers remain intact.

All 130 tests passed: UI core 28 (including four header/layout cases), Network Conditions 45, Protected Traffic 24,
Intercepts 7 and app shell 26, with zero failures/errors/skips. Desktop compilation, shared Android/iOS simulator
compilation, all six architecture checks and git diff --check passed. Normal/compact feature renders and
larger-text header previews were reviewed using isolated outputs without launching the desktop app or opening
the user database. Verification log: /tmp/knet-screen-header-verification.log.

## Sidebar workspace, control and setup groups (2026-11-12) [COMPLETED]

Reorder the shared expanded/collapsed sidebar as Traffic, API Studio; Intercepts, Network Conditions,
Protected Traffic; Connect Device, Certificates. Separate the three groups with subtle inset dividers and
retain bottom-pinned Settings and the existing branding footer. Verify existing navigation checks, headless
expanded/collapsed previews and isolated desktop compilation.

Delivered the agreed sequence with two inset group dividers and one shared render path for both sidebar states.
Updated the existing destination-order check; all 26 app-shell tests, desktop compilation, all six architecture
checks and git diff --check passed. Reviewed expanded/collapsed previews at 720dp and 520dp height, including
bottom-pinned Settings and the branding footer. Verification used isolated outputs without opening the desktop
application or user database.

## GraphQL parameter editor alignment (2026-11-12) [COMPLETED]

Align the GraphQL / Raw parameters selector with the shared request tabs and key-value editor. Use the
design-system tab container and spacing tokens for both API Studio and interception, preserving editor state
and request data.

GraphQL / Raw parameters now use the shared KNet tab row with the same horizontal inset as Params and the
structured editor; the raw table retains its existing inset without doubling it. Reviewed standalone headless
renders of both selections at 1280px and 680px. All 48 existing HTTP-panel tests, desktop compilation, all six
architecture checks and git diff --check passed using isolated outputs. No desktop app or user database was opened.

> [!NOTE]
> This chronological ledger preserves the state and verification claims recorded by each delivery phase. Earlier
> statements are historical, not current capability declarations. Use the [documentation map](README.md), current
> module contracts, and runtime capability catalog before publishing a support claim.

## Phase 1: Packaged Desktop App Runtime Module Fix [COMPLETED]
* Configured `products/desktop/build.gradle.kts` with essential JPMS runtime modules (`jdk.unsupported`, `jdk.crypto.ec`, `jdk.crypto.cryptoki`, `java.sql`, `java.naming`, `java.management`, `java.scripting`, `java.compiler`, `java.instrument`, `java.security.jgss`) to resolve Netty bootstrap (`sun.misc.Unsafe`), SQLite JDBC, and SSL provider dependencies in native `jlink` packaged distributions.

## Phase 2: Engine Startup Diagnostics & Error Presentation [COMPLETED]
* Implemented `TrafficErrorBanner` in `:ui:desktop:traffic` and wired `TrafficIntent.DismissEngineError` and `TrafficState.engineErrorMessage` to present clear, dismissible visual error feedback whenever port binding fails or proxy engine errors occur.

## Phase 3: Distribution Packaging & Verification [COMPLETED]
* Executed full multi-module `./gradlew test check` test suite (232 tasks passed).
* Executed `./gradlew :products:desktop:createDistributable` to verify native `jlink` runtime image generation and distribution assembly.

## Phase 4: Full Multi-Platform Brand & Icon Suite (macOS, Windows, Linux, Web) [COMPLETED]
* Designed mathematically centered master SVG logos, symbols, and wordmarks with balanced 70.92px horizontal and 81.60px vertical margins in `../desktopBrand/svg/`.
* Generated brand kit via LogoLoom MCP (`export_brand_kit`, `optimize_svg`) with 25 web and social assets in `../desktopBrand/kit/`.
* Compiled native platform desktop icons: macOS `.icns` (315 KB), Windows 7-layer `.ico` (27 KB), and Linux FreeDesktop `.png` suite in `../desktopBrand/`.
* Documented brand standards in `docs/brand_guidelines.md`.

## Phase 5: Official Brand & Application Icon Adoption [COMPLETED]
* Replaced legacy application resources in `products/desktop/src/jvmMain/resources/icons/` with the official centered icons (`KNet.icns`, `KNet.ico`, `KNet.png`, `KNet.svg`).
* Verified Compose Desktop window icon (`DesktopBootstrap.kt`) and sidebar branding badge (`NavigationOverlay.kt`).
* Verified native packaging builds with `./gradlew :products:desktop:createDistributable` and `./gradlew :products:desktop:packageDmg` (`products/desktop/build/compose/binaries/main/dmg/KNet-1.0.0.dmg`).

## Phase 6: Multi-Platform Installer Branding & ARM64 Linux Support [COMPLETED]
* Configured `TargetFormat.Exe` alongside `TargetFormat.Msi` in `products/desktop/build.gradle.kts` with consistent `upgradeUuid`, `perUserInstall`, and `shortcut` options so Windows setup executables embed `KNet.ico` directly into the PE header.
* Designed high-DPI Retina installer window background (`../desktopBrand/dmg/knet-dmg-background.png`, `../desktopBrand/dmg/knet-dmg-background@2x.png`) with KNet dark theme, logo, and drag-to-Applications layout.
* Configured `.github/workflows/release-desktop.yml` with `create-dmg` post-processing and `fileicon` stamping for macOS branded DMG packaging (`KNet-${VERSION}-mac.dmg`).
* Added `Package macOS Portable Zip` step (`KNet-${VERSION}-mac.zip`) using Apple's `ditto` utility to preserve native `.app` bundle icon attributes and permissions directly in Finder upon extraction.
* Added `Package Windows Portable Zip` step (`KNet-${VERSION}-windows-x64.zip`) using PowerShell `Compress-Archive` to provide a zero-installation, non-admin direct-run package for Windows users.
* Embedded `knet.desktop` FreeDesktop launcher entry and `knet.png` application icon into the root of Linux universal portable tarballs (`knet-${VERSION}-linux-x64.tar.gz`, `knet-${VERSION}-linux-arm64.tar.gz`) for single-click GUI execution.
* Added `ubuntu-24.04-arm` native GitHub runner matrix target in `.github/workflows/release-desktop.yml` to build Linux ARM64 packages (`.deb`, `.rpm`, and `knet-${VERSION}-linux-arm64.tar.gz`).
* Restructured `.github/workflows/release-desktop.yml` into a two-stage pipeline (`build-packages` matrix + single `publish-release` aggregator job) generating a structured Markdown distribution table and publishing all multi-platform assets atomically with a single clean changelog.
* Verified with `./gradlew check :products:desktop:createDistributable` (236 tasks passed).

## Phase 7: Architecture Foundation and Module Ownership [COMPLETED]

Started on 2026-08-18 from the approved target architecture in `docs/target_architecture_and_implementation_plan.md`.

Completed on 2026-08-18:

* Added the stable `:core:traffic`, `:core:connectivity`, `:application:desktop`, and `:connectivity:desktop` module boundaries without moving current runtime behavior.
* Established canonical shared `HttpRequestSnapshot`, `HttpResponseSnapshot`, and `HttpExchangeSnapshot` contracts for API Studio, Traffic, Breakpoints, collections/replay, inspectors, and export.
* Kept body bytes out of shared snapshots through `BodyRef`, bounded `BodyRange`/`BodyChunk` access, and explicit capture outcomes.
* Added UI-neutral proxy runtime, paged traffic query, connectivity context, setup descriptor, and managed mechanism contracts.
* Added a `MODULE.md` responsibility contract at all 41 Gradle project roots and the central `docs/module_responsibility_index.md` index.
* Added configuration-cache-compatible `verifyArchitectureFoundation` Gradle checks for module documentation coverage and new inner-layer dependency rules. Every module `check` depends on these guardrails.
* Preserved existing production paths for later compatibility-adapter migrations; no proxy, storage, or UI runtime was switched in this phase.

Verification passed with `./gradlew check :products:desktop:createDistributable`: 258 actionable tasks, 55 executed and 203 up-to-date.

## Phase 8: Canonical Traffic Compatibility Adapters [COMPLETED]

Completed on 2026-08-18:

* Added explicit desktop compatibility mapping from current `HttpTransactionEntity`/domain values to `HttpRequestSnapshot`, `HttpResponseSnapshot`, and `HttpExchangeSnapshot` without introducing a reverse dependency into `:core:traffic`.
* Added opaque versioned legacy `BodyId` and cursor codecs; neither filesystem paths nor cursor internals cross the data adapter boundary.
* Added `BodyAccess`, bounded `BodyRange`/`BodyChunk` reads, and `LoadTrafficExchangeDetailsUseCase` with a one-mebibyte preview limit per request or response.
* Implemented `LegacyTrafficQueryAdapter` over the existing Room table with newest/oldest keyset paging, database-side method/status filtering, parsed-host filtering, and compact monotonic invalidation signals.
* Added schema v10 with composite time, method, and response-status traffic indexes plus a non-destructive v9-to-v10 migration.
* Migrated the Traffic inspector detail-loading path to the canonical application use case while leaving the existing live-list and proxy write paths operational.
* Added compatibility parity, paging, filtering, invalidation, bounded-range, and payload-root containment tests.
* Updated affected module ownership contracts and the central responsibility index.

Verification passed with `./gradlew check :products:desktop:createDistributable`: 258 actionable tasks, 67 executed and 191 up-to-date.

## Full Target Architecture Delivery Board

The architecture program did not stop at Phase 8: those phases established only the additive foundation and one canonical Traffic detail vertical slice. The board below records the later completed mandatory phases and explicitly gated optional product/protocol increments.

The source of truth for boundaries, invariants, future-feature isolation, and detailed exit criteria is `docs/target_architecture_and_implementation_plan.md`. This board tracks implementation status against that target.

| Target architecture phase | Repository delivery phase | Current state |
|---|---|---|
| Target 0: contracts, baselines, guardrails | Phase 7 and Phase 9 | Complete: module/dependency guardrails, ADRs, deterministic fixtures, and measured proxy/storage resource baselines are present |
| Target 1: P0 security/correctness containment | Phase 9 | Complete: listener/trust/authority/lifecycle/ordering/reference/migration/connection-policy containment and measured resource recovery gates pass |
| Target 2: stable core/application seams | Phases 7, 8, 9, and 10 | Traffic query/detail, proxy control, capture ingress, body maintenance, direct HTTP recording, and clear/session-rotation seams are present; remaining UI and breakpoint seams remain |
| Target 3: canonical session writer/store/query | Phase 10 | Complete: canonical contracts, schema v12, body store, bounded writer, indexed query, gaps, retention/recovery, finalized-orphan reconciliation, migrating reads, bounded live compatibility, active clear rotation, direct recording, restart-boundary recovery, legacy-writer removal, and the 100,000-row gate are present |
| Target 4: streaming proxy/bounded capture | Phase 11 | Complete: request/response streaming, bidirectional backpressure, bounded canonical capture, typed cancellation, compatibility gates, runtime metrics, and capacity/churn gates pass |
| Target 5: breakpoints/UI/dependency migration | Phase 12 | Complete |
| Target 6: semantic inspector architecture | Phases 13 and 106 | Complete; GraphQL and bounded SSE preview are supported, while live SSE is an additive experimental contribution |
| Target 7: connectivity and portal isolation | Phase 14 | Complete for manual/PAC/Apple/ADB and the isolated setup listener |
| Target 8: pairing/mobile-ready ingress | Phase 15 | Complete |
| Target 9: companion/relay product | Phase 16 | Optional product scope not activated; foundations complete and capability unavailable |
| Target 10: protocol increments | Phases 17 and 106 | HTTP/2, native gRPC, HTTP/1.1 WebSocket, modern GraphQL WebSocket, and live SSE are additive experimental increments; HTTP/3 remains pending |
| Target 11: performance/production gates | Phase 18 | Standard gate complete; extended-duration soak is a release operation |

## Phase 9: Baselines, Security, Correctness, and Application Control [COMPLETED]

This is the next mandatory phase. It completes the unimplemented parts of target architecture Phases 0–2 before deeper capture and proxy replacement.

Started on 2026-08-18.

Completed in the first containment slice:

* Added focused accepted ADRs for dependency direction, traffic/body ownership, listener access, connectivity/companion isolation, and protocol capability truth.
* Made loopback and strict upstream TLS the default production path; application startup rejects unauthenticated LAN/wildcard exposure before binding.
* Added strict authority parsing for CONNECT/Host and prevented upstream hosts or unknown local routes from invoking the setup portal.
* Made proxy start atomic and retryable, made stop await listener/event-loop termination, and registered process-owned proxy/writer shutdown before database close.
* Enforced configured TCP-connect, TLS-handshake, read-idle, write-idle, graceful-shutdown, total/per-client downstream, and total upstream limits inside Netty.
* Fixed breakpoint request/response reference and promise ownership across forward, drop, timeout, disconnect, error, and handler-removal paths.
* Preserved HTTP/1 response ordering with a bounded compatibility queue until the streaming transport replaces aggregation.
* Replaced racing callback persistence with one bounded ordered compatibility writer; late pending callbacks cannot regress complete rows and orphan responses cannot fabricate requests or bodies.
* Removed destructive Room fallback, supplied missing historical migrations, and proved v1-to-current-schema data preservation.
* Secured certificate and payload directories/files, made writes atomic and filenames opaque/contained, and made clear-traffic await both file and database removal.
* Routed the production Traffic start/stop/state path through `:application:desktop` use cases and `ProxyRuntime`.
* Added executable resource gates for 24 concurrent loopback clients, an 8 MiB aggregated response, slow upstream peers, abrupt downstream disconnects, ten listener lifecycle repetitions, heap/direct-memory peaks, file-descriptor recovery, and canonical metadata storage growth.
* Added a 100,000-row schema-v11 fixture proving database-side host/method/status filtering returns a bounded 100-item keyset page without full-session materialization.

Measured on 2026-08-18 using a Macmini9,1 (Apple M1, 8 GiB), macOS Darwin 24.6.0, and OpenJDK 21.0.8:

* 24 clients × 256 KiB: 31 ms measured transfer window, 202,950,193 bytes/second, 10,336,088-byte peak heap delta, zero-byte measured pooled-direct delta, 118 peak descriptor delta, and descriptors recovered within the declared allowance.
* 8 MiB response: 29 ms, 8,725,912-byte peak heap delta, and 16,777,216-byte pooled-direct delta.
* Six slow upstream peers plus 24 abrupt disconnects: 1,583 ms with descriptor recovery; ten start/stop repetitions: 2,145 ms with descriptor recovery.
* 100,000 canonical exchanges: fixture creation 1,201 ms, filtered 100-row page 2 ms, and 46,242,224 bytes across SQLite database/WAL/sidecars.

Verification checkpoint on 2026-08-18: `./gradlew check :products:desktop:createDistributable` passed after the in-progress Phase 10 additions with 258 actionable tasks (59 executed, 199 up-to-date). The desktop distribution was produced successfully.

At the Phase 9 checkpoint the existing capture path remained authoritative. Phase 10 subsequently switched proxy callbacks to one exclusively selected canonical writer while preserving legacy rows through read compatibility.

Exit criteria: the target Phase 0–2 security, lifecycle, ordering, leak, and dependency tests pass; fresh runtime exposure is safe by default; one application-owned proxy-control path is in production use.

## Phase 10: Canonical Session Writer, Body Store, and Recovery [COMPLETED]

Started on 2026-08-18. Implemented additively with production registration delayed until its safety gates passed:

* Added portable monotonic connection/exchange/body/gap capture events and application `CaptureIngress`/`BodyStore` contracts.
* Added pre-allocation body-byte reservations, a bounded metadata channel, explicit degraded health, compact durable saturation gaps, and one ordered writer per test session.
* Added `FileBodyStore` with opaque hashed paths, owner-only permissions, bounded writes, SHA-256 digesting, explicit truncation, fsync/atomic finalize, range reads, delete, abandoned-temp reconciliation, and bounded opaque finalized-object inventory.
* Added non-destructive schema v11 for sessions, connections, exchanges, body objects, duplex messages, inspection annotations, capture gaps, and deletion outbox with target query indexes. Schema v12 adds nullable/backfillable opaque object keys for safe finalized-orphan reconciliation.
* Added monotonic conditional DAO transitions so late response/body events cannot change a terminal exchange.
* Added a canonical indexed query adapter with database-side host/method/status filtering, keyset cursors, page-batched body metadata, and bounded body access.
* Added deletion-outbox reconciliation and isolated tests for writer ordering, body ownership/truncation, saturation gaps, query mapping, and file/database convergence.
* Added crash-safe closed-session clear: one Room transaction queues body deletions before removing metadata, followed by bounded retryable file reconciliation.
* Added a temporary `LegacyCallbackCaptureAdapter` that maps full request/response callbacks into canonical heads, bounded reservation-before-copy body chunks, explicit orphan/saturation gaps, and monotonic terminal events.
* Cut production composition directly to the canonical writer; integration tests prove current-schema metadata and opaque bodies are written while the legacy table and payload directory remain untouched.
* Added the 100,000-row indexed query/storage regression gate described in Phase 9.
* Added oldest-first global retention with independently enforced terminal-session count and stored-byte limits, bounded eviction passes, and deletion-outbox convergence. Active sessions are never evicted.
* Added bounded startup recovery for interrupted sessions, connections, and exchanges; abandoned temporary objects; pending deletions; and finalized-body metadata whose object is missing.
* Added storage-key backfill plus bounded finalized-object inventory so a body file that survives a crash before metadata attachment is deleted without exposing paths or loading the entire object store.
* Added a migration-period query adapter that keeps legacy schema-v10 rows readable while routing arbitrary schema-v11 sessions, canonical-first exchange lookup, body identifiers, and change generations through the canonical store.
* Migrated the compatibility live repository to a bounded 1,000-row metadata merge of legacy traffic and the newest canonical session. Direct lookup and lazy body loading prefer canonical records, export inherits those repository paths, and clear converges legacy data plus closed canonical sessions.
* Added application-owned traffic clear orchestration. A running proxy swaps a stable capture sink to a fresh canonical session, terminalizes unfinished old capture state without closing client transport channels, and only then deletes closed traffic metadata and body files; focused tests prove an existing connection captures its next exchange in the replacement session.
* Added `TrafficRecordPort`/`RecordHttpExchangeUseCase` with shared `RequestHead`/`ResponseHead` metadata and defensive-copy body ownership. Direct API Studio executions now use this boundary and reuse the active proxy session or one lifecycle-owned direct session without duplicate proxied records.
* Added direct-to-proxy session handoff tests proving exactly one canonical session remains active, and a reopened-database restart-boundary integration proving interrupted session/connection/exchange ownership is recovered before a new writer admits capture.
* Removed `CaptureWriterSelection`, the proxy repository's pending/replace legacy persistence queue, its payload writer, and the dormant `recordTransaction(HttpTransaction)` feature path. Legacy schema rows remain read-only migration input for query/export/clear compatibility.

Final Phase 10 verification on 2026-08-18 passed `git diff --check && ./gradlew check :products:desktop:createDistributable` with 258 actionable tasks (119 executed, 139 up-to-date). The desktop distributable was produced successfully after direct recording, restart recovery, and legacy-writer removal.

Exit criteria: one monotonic writer owns every new session; saturation and gaps are explicit; clear/retention/recovery converge; 100,000-row paging stays bounded.

## Phase 11: Streaming Proxy and Bounded Capture [COMPLETED]

Completed in the first Phase 11 slice on 2026-08-18:

* Removed default upstream `HttpObjectAggregator`; response heads/content/trailers now flow incrementally through the HTTP/1 transport.
* Coupled upstream reads to completion of downstream writes with manual Netty read advancement, bounding queued data for slow clients.
* Preserved response-breakpoint behavior behind an explicit composition predicate: only an enabled response rule installs the bounded compatibility aggregator, while the proxy engine remains independent from rule types.
* Added an engine-owned, persistence-neutral streaming capture sink with real connection/exchange identities and reservation-before-copy body allocations.
* Cut desktop production capture directly to the canonical ingress/writer and removed `LegacyCallbackCaptureAdapter`; direct API Studio records share the same streaming session owner.
* Added explicit streaming-body completion so canonical `BodyRef` metadata preserves full observed bytes and a typed complete/truncated outcome after copying stops.
* Removed process-global pipeline initializers; each proxy runtime now owns an immutable extension list.
* Replaced clear-all certificate caching with single-flight asynchronous generation, LRU/idle/weight bounds, and a runtime-owned bounded crypto executor.
* Removed the unused competing upstream connection-pool implementation while retaining one-shot ownership as the single current path.
* Added a 500 MiB generated-response qualification that retains no test payload, uses the new capture sink, and asserts bounded heap/direct memory plus a 10 MiB capture limit.
* Replaced default downstream aggregation with incremental request-head/content forwarding and explicit downstream-read-to-upstream-write/writability coupling.
* Kept existing breakpoint behavior behind bounded request/response aggregation predicates supplied by desktop composition; portal routing now consumes request heads without forcing aggregation.
* Added provisional `100 Continue`, request/response trailer, downstream half-close, early-response, and typed source-cancellation handling.
* Added constant-time event-loop lag metrics and removed the proxy engine's final `ProxyTrafficListener` callback surface, leaving `ProxyCaptureSink` as its only capture boundary.
* Added a 128 MiB generated-upload qualification, the declared 100 concurrent × 10 MiB generated-response workload, and a configurable connection-churn soak gate.

Measured qualification: 524,288,000 bytes forwarded in 746 ms, 10,485,760 bytes admitted to capture, 27,557,120-byte peak heap delta, and zero-byte measured pooled-direct delta.

Additional measured gates on 2026-08-18:

* 128 MiB upload: 593 ms, 10 MiB captured, zero-byte measured heap delta, and 4 MiB pooled-direct delta.
* 100 concurrent × 10 MiB responses: 1,704 ms, 59,391,344-byte peak heap delta, and 67,108,864-byte pooled-direct delta.
* 1,000 connection-churn requests across 20 workers: 760 ms with descriptors converging to 142 (inside the declared allowance); `knet.proxy.soak.cycles` scales the same gate for release soak runs.

Current Phase 11 checkpoint on 2026-08-18 passed `git diff --check && ./gradlew check :products:desktop:createDistributable` with 258 actionable tasks (57 executed, 201 up-to-date). The desktop distributable was produced successfully after the response-breakpoint compatibility gate was added.

Exit criteria: a 500 MiB response forwards with bounded memory; capture truncation never breaks forwarding; ordering, slow-peer, disconnect, keep-alive, direct-memory, and soak tests pass.

## Phase 12: Breakpoints, Paged Traffic UI, Export, and Dependency Inversion [COMPLETED]

* Add application-owned breakpoint coordination with compiled rule snapshots and bounded pause time, bytes, and connection count.
* Migrate the Traffic list from `Flow<List<HttpTransaction>>` to canonical keyset pages and generation-based refresh.
* Split list/detail/runtime status ownership and keep only bounded detail previews in UI state.
* Migrate Traffic-to-API-Studio, replay, collections, breakpoints, and export to the shared `HttpRequestSnapshot`/`HttpResponseSnapshot`/`HttpExchangeSnapshot` contracts and bounded `BodyAccess`.
* Move presentation models out of core and migrate every desktop ViewModel away from concrete engines, storage, and desktop adapters.
* Consolidate `:engine:traffic` rewrite behavior and retire superseded session/simulator paths only after their callers are gone.

Completed on 2026-08-18: Traffic uses canonical keyset pages with a 1,000-row retained window and bounded detail previews; 100,000-row storage and UI tests pass. `PrepareTrafficRequestUseCase` supplies the common `HttpRequestSnapshot` to replay/export/API Studio and rejects silent body truncation. `BreakpointCoordinator` owns bounded rules, pauses, byte/connection budgets, decisions, patches, cancellation, and deadlines. Presentation-only traffic models moved to UI; legacy live presentation/repositories and the dormant `:engine:traffic` module were removed. Certificate, settings, traffic, and API Studio runtime calls now cross application contracts. An executable UI isolation rule prevents concrete runtime/storage imports; the pure formatter library is the narrow documented exception.

Exit criteria: shared canonical HTTP models serve all applicable features; no desktop UI module depends on concrete runtime/storage; Traffic memory follows page and preview limits at 100,000 rows.

## Phase 13: Asynchronous Semantic Inspector Host [COMPLETED]

* Add the budgeted asynchronous inspector scheduler, bounded body access, versioned annotations, persistence/query adapters, and generic UI renderer.
* Adapt GraphQL to the inspector contract without putting parsing on forwarding or capture paths.
* Classify unsupported/dormant WebSocket and gRPC code honestly until their transport prerequisites are delivered.
* Publish a runtime capability catalog backed by production end-to-end tests.

Completed on 2026-08-18: a bounded concurrency/body/deadline scheduler runs after capture, persists generic versioned annotations, isolates cancellation/timeout/failure, and renders generic results in Traffic detail. GraphQL and a bounded post-capture SSE preview are registered inspectors with production-path end-to-end tests. Live SSE capture, API Studio execution, event persistence, and breakpoints are not delivered by this phase. Dormant WebSocket/protobuf transport/parser stubs were removed, and unsupported capabilities remain `UNAVAILABLE`.

Exit criteria: inspector failure or timeout cannot affect forwarding/capture; annotations are rerunnable; every Supported claim has an end-to-end test.

## Phase 14: Connectivity Mechanisms and Portal Isolation [COMPLETED]

* Implement the desktop network snapshot monitor and independent manual, PAC, Apple profile, and ADB packages behind `:core:connectivity`/`:application:desktop` contracts.
* Add descriptor-driven setup UI, versioned artifact caching, deterministic PAC generation, and golden tests.
* Move portal delivery to a strict-authority separate adapter/listener and remove portal routing from the proxy pipeline.
* Reconcile IPv4, IPv6, Wi-Fi, Ethernet, hotspot, and VPN network changes without unnecessary proxy restarts.

Completed on 2026-08-18: manual proxy, deterministic PAC, deterministic Apple profile, ADB reverse, versioned artifacts, and the IPv4/IPv6/default-route/VPN network monitor register independently. Setup delivery runs on a separate strict-authority loopback listener. The obsolete `:engine:portal` proxy-handler module was removed. Network transitions republish connectivity state without restarting the proxy or rotating capture.

Exit criteria: mechanisms register additively; arbitrary upstream setup-like paths are forwarded normally; network transitions update descriptors/health independently.

## Phase 15: Pairing and Mobile-Ready Authenticated Ingress [COMPLETED]

* Expand portable pairing invitation, handshake, device, credential, revocation, expiry, replay, and scope state.
* Add application pairing coordination and secure trusted-device storage.
* Add loopback-only internal gateway binding, typed ingress identity, device-scoped access policy, and QR/deep-link onboarding descriptors.
* Prove an authenticated standard proxy byte bridge under backpressure and network reconnection without restarting the proxy or capture session.

Completed on 2026-08-18: one-shot expiring invitations, Ed25519 device proof, scoped credentials, replay defense, revocation, and durable trusted-device storage are implemented. The initial standalone encrypted-file adapter was consolidated into the schema-v15 Room registered-device source of truth during Phase 22; only public keys and one-way credential/invitation digests are persisted. A bounded loopback standard-proxy gateway authenticates and strips local credentials, bridges under stream backpressure, attributes canonical traffic through neutral ingress identity, rejects admission overflow, and terminates active sockets on revocation. QR/deep-link onboarding contains the one-time invitation material without changing proxy, traffic, PAC, or manual-proxy contracts.

Exit criteria: a test device can pair, bridge a scoped proxy stream, appear with the correct ingress identity, and be revoked without changing ordinary PAC/manual/proxy/traffic behavior.

## Phase 16: Mobile Companion and Relay Product [ACTIVATED — SHARED/ANDROID FOUNDATION IMPLEMENTED]

The application layer is split into explicit siblings: JVM-only desktop orchestration lives in
`:application:desktop`, while Android/iOS companion workflows live in `:application:companion`. The parent
`application/` directory is documentation and Gradle namespace only; neither sibling depends on the other.

* Add Android/iOS companion applications and platform VPN adapters only after product scope is approved.
* Add desktop companion connectivity plus direct tunnel transport; add an end-to-end encrypted relay carrier only if required.
* Reuse the authenticated internal proxy binding, canonical traffic/session architecture, pairing identity, and application queries.
* Do not modify the proxy forwarding contract, canonical traffic/store contracts, or existing PAC/manual/Apple implementations.

Exit criteria: direct and relay paths pass the same proxy conformance suite; revocation and network transition behavior remain bounded and deterministic.

The Android-first shared foundation was activated on 2026-08-26. Portable companion domain models, application
contracts/use cases, versioned persistence/control protocol, shared presentation state/ViewModel, Android Keystore
identity/credential adapters, Android network/VPN-consent lifecycle boundaries, and Android/iOS compile gates now
exist as additive modules. See
[`android_companion_foundation_plan.md`](android_companion_foundation_plan.md). No Android product UI, concrete
VPN/TUN packet backend, authenticated direct tunnel, desktop companion control/tunnel server, or relay carrier has
been added yet. Runtime capability status therefore remains `UNAVAILABLE` for Mobile Companion, VPN, and Relay
until those real implementations and physical-device gates pass.

## Phase 17: Protocol Transports and Inspectors [IN PROGRESS — HTTP/3 PENDING]

Deliver independently after Phases 11 and 13 establish the transport and inspector seams:

1. WebSocket upgrade/frame transport and duplex storage/UI.
2. SSE streaming inspector. [COMPLETED — EXPERIMENTAL]
3. HTTP/2 ALPN and multiplexed stream transport.
4. gRPC inspector over supported HTTP/2.
5. HTTP/3/QUIC transport after an explicit library/platform decision.

Each increment must satisfy conformance, failure, backpressure, body-limit, lifecycle, and long-run tests before being marked Supported.

The bounded post-capture SSE semantic preview remains independently supported. Live Traffic event capture,
API Studio streaming, generic message persistence, bounded parsing, and event breakpoints are implemented as the
experimental Phase 106 increment specified in
[`sse_target_and_implementation_plan.md`](sse_target_and_implementation_plan.md). GraphQL HTTP semantics were
completed in Phase 13.
HTTP/2 is implemented end to end as an `EXPERIMENTAL` capability with local real-socket tests; its remaining
cross-platform/device and release-soak gates are tracked in `docs/http2_target_and_implementation_plan.md`.
Native gRPC capture, message breakpoints, descriptor-driven inspection, and API Studio are now implemented as an
independent `:engine:grpc` increment. The WebSocket increment completed its local JVM gate on 2026-08-25 with a
generic post-upgrade duplex proxy seam, RFC 6455 framing/capture, message breakpoints, Traffic presentation, and an
additive API Studio workspace. HTTP/3 remains an independent future increment. Experimental transports are not
marked `SUPPORTED` until their external qualification matrices pass.

### Phase 17 Server-Sent Events increment [COMPLETED — EXPERIMENTAL]

Implementation started on 2026-08-25 from the approved architecture and gates in
[`sse_target_and_implementation_plan.md`](sse_target_and_implementation_plan.md). The increment keeps SSE inside
the canonical HTTP exchange and HTTP API Studio workspace while adding bounded live event records, Traffic
presentation, streaming execution, and event breakpoints through existing extension seams. Local implementation
and deterministic JVM evidence are complete. Identity/gzip/deflate streaming is implemented through one bounded
codec registry; cross-platform execution, real-device evidence, the default release soak, and remaining lifecycle
rows remain before `SUPPORTED` promotion.

### Phase 17 WebSocket increment [COMPLETED — EXPERIMENTAL]

* [COMPLETED] Add protocol-neutral post-`101 Switching Protocols` duplex observation/transformation hooks to
  `:engine:proxy` without adding WebSocket parsing to the proxy.
* [COMPLETED] Add `:engine:websocket` with bounded incremental RFC 6455 framing, canonical child-message capture,
  payload presentation, request descriptors, message breakpoints, API Studio execution, and module documentation.
* [COMPLETED] Add `:ui:desktop:apiStudio:websocket` with transient blank authoring, shared saved/unsaved collections,
  full-duplex message controls, and bounded event presentation.
* [COMPLETED] Register product DI, truthful runtime capabilities, protocol-lab coverage, and the root
  `webSocketQualification` verification gate.
* [COMPLETED] Locally qualify masking, fragmentation, control frames, close/cancel/error lifecycle, backpressure,
  capture limits, replacement framing, `ws`, versioned persistence, and API Studio lifecycle without launching the
  desktop app. `wss` uses the already-qualified CONNECT/TLS path but remains in the external device matrix.

Detailed evidence, limits, and explicit exclusions are recorded in
[`websocket_qualification.md`](websocket_qualification.md).

### Phase 17 GraphQL over WebSocket semantic increment [COMPLETED — EXPERIMENTAL]

This additive semantic increment targets the modern `graphql-transport-ws` protocol over KNet's existing HTTP/1.1
WebSocket transport. It keeps one canonical WebSocket parent exchange and child-message stream while adding
operation-aware Traffic presentation, layered message breakpoints, and a contributed GraphQL subscription API
Studio editor. The proxy remains unaware of GraphQL semantics, and the existing raw WebSocket tooling remains the
fallback.

The modern `graphql-transport-ws` semantic increment is implemented and has a dedicated local qualification gate.
It reuses one canonical WebSocket parent/message stream, adds bounded operation-aware presentation and message
breakpoints, and contributes a saved/unsaved GraphQL subscription editor to the shared API Studio workspace.
External `wss`, browser/mobile, network-transition, and soak evidence still gates promotion beyond
`EXPERIMENTAL`. Architecture, limits, and exact evidence are recorded in
[`graphql_websocket_target_and_implementation_plan.md`](graphql_websocket_target_and_implementation_plan.md) and
[`graphql_websocket_qualification.md`](graphql_websocket_qualification.md).

## Phase 18: Performance, Soak, Security, and Release Gates [STANDARD GATE COMPLETED]

Performance and security tests are added during every preceding phase; this phase closes the overall capacity program.

* Enforce repeatable 10/100/1,000-connection, churn, 500 MiB, concurrent-body, slow-peer/disk, and capture-saturation workloads.
* Enforce 1,000/10,000/100,000-row storage and UI workloads.
* Run multi-hour heap, direct-memory, thread, file-descriptor, database, and body-directory soak tests.
* Cover disk-full, corrupt body, schema initialization/reset policy, network transitions, pairing/tunnel failure, and shutdown deadlines.
* Publish the supported capacity envelope and align security/protocol capability claims with test evidence.

Exit criteria: no unbounded production path remains and resource use stabilizes under configured retention.

Completed engineering gate on 2026-08-18: `phase18ReleaseGate` aggregates architecture checks, every included module's check task, and desktop packaging. Its final run passed all 254 actionable tasks and produced the desktop distributable. Tests cover 500 MiB response streaming, 128 MiB upload, 100 concurrent 10 MiB responses, 1,000-connection default churn, slow peers, admission saturation, lifecycle/descriptor recovery, 100,000-row indexed paging, the 1,000-row UI window, retention, crash recovery, schema-v13 persistence, disk-exhaustion degradation, corrupt-body integrity marking, network transitions, pairing expiry/replay/scope/revocation, active gateway revocation, and shutdown ordering. Earlier development schemas now reset by policy. The extended release soak remains a deliberately parameterized release operation (`-Dknet.proxy.soak.cycles=...`); no claim is made that a multi-hour run occurred in this implementation session.

Post-phase architecture cleanup on 2026-08-18 moved every Koin binding declaration into `:products:desktop`, organized by product feature. `:data:desktop` and UI feature modules no longer define composition modules; they expose adapters, use cases, ViewModels, and screens for the product root to assemble. `verifyCompositionOwnership` now prevents binding declarations from drifting back into reusable modules.

Post-phase development cleanup on 2026-08-18 removed backward-compatibility code that was no longer justified for an unreleased product. The old transaction table and schema migrations, old payload-path reader, certificate pipe-format importer, duplicate domain `HttpRequest`/`HttpResponse`/`HttpTransaction`/`HttpTimings`, callback traffic listener/internal correlation header, old proxy repository API, interception-session API, unused HTTP executor facade, and dormant session/export implementations are gone. Schema v13 is canonical-only and older local databases intentionally reset. Proxy, breakpoint, Traffic, API Studio, and persistence now share `:core:traffic` snapshots and application contracts directly. The cleanup was verified by `phase18ReleaseGate`: all 254 actionable tasks passed and the desktop distributable was produced.

## Phase 19: Kotlin-First Source and Platform Boundaries [COMPLETED]

Started on 2026-08-18 after the Kotlin/JVM usage audit. This phase keeps JVM APIs where Netty,
JCA/JCE, Room, sockets, filesystem permissions, desktop integration, or blocking transport adapters
genuinely require them while removing avoidable Java usage and false portability from shared source
sets.

Completed on 2026-08-18:

* Replaced the authenticated gateway's `runBlocking`, latches, and private executors with one owned coroutine scope, suspend authentication, a bounded elastic IO view, active-socket cancellation, and structured duplex copying.
* Moved clipboard operations to an asynchronous Compose `Clipboard` foundation API. The current Compose Desktop transfer-object adaptation is confined to one `:ui:core` `jvmMain` file; feature modules contain no AWT clipboard code.
* Isolated common/JVM boundaries for HTTP exception classification, proxy-client cache synchronization, pointer cursors, and editor pointer input. Desktop host-platform detection moved out of the domain source set.
* Replaced Java UUID, Base64, standard charset, URL/form decoding, deque, linked-map imports, wall-clock duration measurement, and timestamp-derived identity generation with Kotlin APIs where a portable equivalent exists.
* Replaced direct settings AWT/filesystem access with an injected feature-owned platform-action contract implemented only by the desktop product root.
* Replaced synchronized certificate collection wrappers with an explicit manager state lock covering compound mutations, snapshots, rule resolution, and persistence ordering.
* Added `verifyKotlinFirstSources` to the architecture and release gates. It rejects JVM references in `commonMain`, production `runBlocking`, Java UUID, avoidable Java utility imports, and AWT clipboard use outside the approved platform adapter.
* Updated affected module ownership documents and added regression tests for Unicode form decoding, settings platform delegation, and concurrent certificate-rule snapshots.

Required JVM APIs remain intentionally isolated where Netty, blocking sockets, JCA/JCE, Room and
filesystem operations, desktop shell/trust-store integration, JSR-223, compression streams, or the
Compose Desktop clipboard entry implementation require them. These are implementation details, not
portable contracts.

Final verification on 2026-08-18 passed `git diff --check`, targeted tests (139 actionable tasks),
and `phase18ReleaseGate` (255 actionable tasks). All included module checks passed and the desktop
distributable was produced successfully.

Exit criteria: all designated portable source sets are JVM-import-free, required JVM integrations stay
isolated in implementation modules, no production `runBlocking` or feature-level AWT clipboard path
remains, and `phase18ReleaseGate` passes with the Kotlin-first verification enabled.

## Phase 20: Kotlin Idioms and Visibility Consistency [COMPLETED]

Started on 2026-08-18 to close IDE/compiler hygiene after the Kotlin-first boundary work.

Completed on 2026-08-18:

* Retained explicit `public` visibility in `:application:desktop`, `:core:traffic`, `:core:connectivity`,
  and `:connectivity:desktop`, where `explicitApi()` makes the modifier part of the enforced API contract.
* Removed 1,021 redundant `public` modifiers from implementation, persistence, product,
  presentation, and test sources without changing declaration visibility or behavior. The generated
  application-metadata template now follows the same convention.
* Replaced deprecated Compose preview, classpath painter-resource, and non-auto-mirrored directional
  icon APIs. The shared application logo is now owned by `:ui:core` and loaded through Compose
  Multiplatform Resources by both desktop bootstrap and navigation UI.
* Removed every `java.time` import and qualified reference from repository Kotlin source.
  `kotlin.time.Clock` and `kotlin.time.Instant` now own wall-clock acquisition, instant conversion,
  and duration arithmetic. `kotlinx-datetime` 0.8.0 supplies the multiplatform local calendar and
  system-time-zone conversion that deliberately does not belong to the Kotlin standard library.
* Added the shared `KNetDateTime` presentation formatter in `:ui:core` and deterministic UTC tests
  for ISO date keys, local time rendering, compact date rendering, and millisecond padding.
* Extended `verifyKotlinFirstSources` to reject redundant visibility outside explicit-API modules,
  deprecated Compose resource/preview APIs, non-auto-mirrored directional icons, legacy date
  formatting, and any `java.time` use in production or test Kotlin sources.
* Opted the two intentional `expect`/`actual` class boundaries into Kotlin's documented compiler
  flag so clean compilation does not rely on per-source warning suppression.

Required Java/JVM APIs remain in JVM implementation source sets for Netty, sockets, JCA/JCE and
Bouncy Castle certificates, filesystem permissions and atomic replacement, Room/SQLite, desktop
shell/AWT adapters, JavaScript engines, and compression streams. They have no equivalent Kotlin
standard-library implementation that would improve portability or correctness.

Final verification passed `git diff --check`, the extended `verifyKotlinFirstSources` policy,
targeted warning-free affected-module compilations, every included module check and test, desktop
runtime-image creation, and `phase18ReleaseGate` (258 actionable tasks). The desktop distributable
was produced successfully.

Exit criteria: redundant visibility warnings are removed outside explicit-API modules, explicit-API
contracts still compile, Kotlin-first guards pass, deprecated production usages found by the audit are
resolved or documented as platform requirements, and `phase18ReleaseGate` succeeds.

## Phase 21: Cross-Feature Model Ownership and SSOT Convergence [COMPLETED]

Started on 2026-08-18 after the repository-wide duplicate-model audit. This phase removes semantic
translation chains while retaining boundary types that add real transport, persistence, editor, or
rendering behavior.

Implemented:

* Replaced the HTTP client's body-kind/body/form-parameter tuple with one `OutboundRequestBody`
  hierarchy; `ApiRequestAuth`, `ExecutionResult`, and canonical `ExchangeTimings` now cross the
  outbound execution boundary without client-owned duplicates.
* Removed duplicate response/timing specifications. Traffic, API Studio response rendering, and the
  reusable HTTP panel consume canonical `ResponseHead` and `ExchangeTimings`; UI projections add only
  presentation lifecycle, logs, assertions, selection, or formatting.
* Added the evidence-driven leaf `:core:scripting` module and moved shared language, phase, snippet,
  and immutable assertion values there. Collections, application contracts, UI editors, and the script
  engine consume those contracts directly.
* Replaced application/UI/interceptor breakpoint copies with the single `BreakpointRule` and
  `BreakpointPhase` in `:core:domain`. Method matching remains typed as canonical `HttpMethod`, and
  protocol criteria now survive repository-to-coordinator flow.
* Consolidated content encoding in `:core:traffic`; capture, storage, proxy, and body decoders use the
  same extensible value.
* Made `StructuredPayloadState.GraphQL` the GraphQL data owner. `GraphQlState` now composes that
  payload and adds only active-tab UI state.
* Removed duplicate Traffic inspector sub-tabs, code-editor context menu items, application menu
  items, unused explorer state, and duplicate API Studio network-error details.
* Removed certificate UI copies. `CertificateAuthoritySummary`, `ClientCertificateSummary`, typed
  `ClientCertificateFormat`, and `MtlsRuleSpec` cross `CertificateManagement` directly.
* Extended dependency-boundary verification for `:core:scripting`, `:core:domain`, and the
  application module, and updated affected module responsibility contracts.

Intentionally retained:

* Room entities, Netty/Ktor transport objects, immutable engine observations, mutable editor drafts,
  script sandbox host objects, and UI projections where they add behavior rather than duplicate a
  semantic contract.
* `ResponseInspectorState` for execution/loading/error/assertion presentation, and `GraphQlState` for
  active editor-tab state; neither is accepted by core traffic, persistence, or proxy APIs.

Exit criteria: duplicate-declaration audit finds one owner for every audited semantic cluster;
architecture/Kotlin-first checks pass; all module tests and the packaged desktop release gate pass.

Final verification on 2026-08-18 passed `git diff --check`, the residual duplicate-declaration scan,
targeted migrated-module tests, `verifyArchitectureFoundation`, and `phase18ReleaseGate` (261
actionable tasks). Every included module check passed and the desktop distributable was produced.

## Phase 22: Primary Wi-Fi Device Connectivity [IN PROGRESS — OPEN WI-FI SETUP IMPLEMENTED, DEVICE GATES PENDING]

Wi-Fi sharing will become the primary stock-phone connection path while the production proxy remains
loopback-only. The approved direction is an automatically managed, exact-interface LAN gateway in
`:connectivity:desktop` that accepts any reachable local-network client and forwards attributed byte streams
to the unchanged internal proxy. It will not introduce LAN behavior into `:engine:proxy`, traffic storage,
body handling, PAC generation, ADB, breakpoints, or inspectors.

The revised delivery includes truthful endpoint availability, a stable QR setup URL, an open LAN setup page,
Android CA and Apple profile downloads, CA/manual/PAC setup behavior, automatic proxy-lifecycle activation,
network-change recovery, a single-card `Connect Device` UI, real Android/iPhone conformance, and bounded
resource gates. No invitation, confirmation, or source approval is required for manual Wi-Fi proxy clients.
Future companion/VPN connectivity remains the authenticated option for remote networks and apps that ignore
system proxy settings.

Detailed architecture, phases, security limitations, module changes, and exit criteria are defined in
`docs/wifi_connectivity_implementation_plan.md`.

Superseded approval prototype checkpoint completed on 2026-08-18 and removed on 2026-08-19:

* Added canonical Wi-Fi sharing models, the application contract/use cases, and feature-grouped desktop DI.
* The prototype proved exact-interface LAN bridging, source attribution, quotas, and listener rollback. Its
  approved-source registry, invitations, token routes, and revocation controls were later removed when the
  product requirement changed to open local-client admission.
* Added network/proxy invalidation and atomic listener-start rollback without restarting the loopback proxy
  or clearing captured traffic.
* Corrected setup-provider availability so a loopback address is never advertised as phone-reachable.
* The isolated `:ui:desktop:connectivity` module and `Connect Device` navigation were retained; the prototype
  device-management presentation was replaced by the focused single-card setup flow.
* Added feature-grouped desktop composition bindings and focused UI state/QR tests.
* Passed the Kotlin-first/architecture foundation gate and focused application, connectivity, traffic, and
  persistence tests.

Companion identity persistence checkpoint completed on 2026-08-19. Room schema 15 stores registered companion
identities, trusted-device public keys and credential digests, and one-time pairing invitation digests; its
explicit 14-to-15 auto-migration preserves existing traffic and API Studio records. The temporary association
between those identities and manual Wi-Fi sources was removed. Room identity now remains exclusively behind
the authenticated pairing/companion boundary and is not consulted by the open Wi-Fi gateway.

Open Wi-Fi setup UX checkpoint completed on 2026-08-19. The Connect Device screen was reduced to one
`Wi-Fi Proxy Setup` card whose setup drawer owns the QR code and manual Android/iPhone instructions.
The exact-interface setup listener now uses one stable setup URL and a
resource-backed responsive HTML page with Android DER certificate and Apple configuration-profile downloads.
The obsolete manual Wi-Fi invitation, approval, registration, and known-device presentation were removed;
Room pairing identity remains reserved for the future authenticated companion path. Starting/stopping the
proxy now automatically starts/stops the LAN gateway, and any reachable local source is admitted under global
and per-source connection quotas.

Automated verification on 2026-08-19 passed the focused core-connectivity, application, desktop-connectivity,
desktop-connectivity UI, desktop product, desktop-app, and architecture-foundation test/build gates. The
resource-backed setup page, Android certificate route, Apple profile route, open-client forwarding, automatic
proxy stop/restart recovery, and stale approval-symbol scan were verified without launching the desktop app.

Real Apple profile installation, Android/iPhone testing, IPv6 validation, and the final packaged
capacity/security gate remain pending. These checks intentionally do not change the stable proxy, traffic,
or connectivity application boundaries.

## Phase 23: Traffic Capture Sequence Presentation [COMPLETED]

Completed on 2026-08-19: Traffic remains sorted newest-first, while its visible sequence column now numbers
the oldest retained interception as `1` and the newest interception with the highest number. Each newly
observed interception appears at the top with the next number. The presentation property was renamed from
the ambiguous `id` to `sequenceNumber`, and Traffic-to-API-Studio forwarding now uses the canonical exchange
identifier rather than the visible sequence number.

Verification passed `:ui:desktop:traffic:jvmTest`, `verifyArchitectureFoundation`, and `git diff --check`
without launching the desktop app.

## Phase 24: Shared Desktop Side Drawer [COMPLETED]

Started on 2026-08-19: extract the right-edge animated drawer shell from the breakpoint feature into
`:ui:core`, migrate Live Intercept and Wi-Fi Proxy Setup to that shared primitive, and place connectivity
method cards in a top-left wrapping grid. Feature state and content remain owned by their feature modules;
no global drawer ViewModel or business-state coordinator is introduced.

Completed on 2026-08-19: `KNetSideDrawer` now owns non-modal right-edge placement, responsive standard and
expanded widths, slide animation, surface, and border. Live Intercept retains its breakpoint-specific queue
and editor behavior in `:ui:desktop:breakpointManager`; Wi-Fi retains its QR, endpoint, instructions, and
proxy actions in `:ui:desktop:connectivity`. The former Wi-Fi `Dialog` was removed, and the Wi-Fi card is the
first top-left item in a wrapping connectivity-method grid ready for additive cards.

Verification passed the `:ui:core`, breakpoint-manager, connectivity, desktop-app, and desktop-product test
suites plus `verifyArchitectureFoundation` (158 actionable tasks) and `git diff --check`, without launching
the desktop app.

## Phase 25: Dynamic Breakpoint Pipeline Activation [COMPLETED]

Started on 2026-08-19 after identifying that request aggregation and the streaming/full proxy-handler choice
were frozen when a downstream TCP connection was accepted. Rules added, enabled, disabled, or restored after
that point could update the application coordinator while existing streaming connections continued bypassing
the full-message breakpoint adapter. This phase will add a bounded runtime refresh boundary for breakpoint
requirement changes, preserve streaming when no breakpoint requires aggregation, and add regression coverage
for rule activation after a client connection already exists. The desktop application will not be launched
during implementation verification.

Completed on 2026-08-19: `ProxyRuntimeRepository` now reduces application breakpoint state to distinct
request/response aggregation requirements and observes that state for its process lifetime. A requirement
change closes only active downstream child connections through the neutral engine boundary; it does not stop
the listener, rotate or clear traffic, replace the canonical capture session, or introduce rule knowledge
into `:engine:proxy`. Reconnected clients select the current streaming or bounded full-message pipeline.
Repository shutdown cancels the observer before stopping Netty, and repeated start/stop remains supported
until terminal close.

Two real loopback regression tests start with an already-connected streaming client, enable either a request
or response breakpoint, verify the stale connection is refreshed, reconnect, and prove the corresponding
phase is published as a pending application breakpoint before forwarding resumes. Focused and wider
verification passed `:application:desktop:test`, `:engine:proxy:test`, `:engine:interceptor:test`,
`:data:desktop:jvmTest`, `:products:desktop:test`, `verifyArchitectureFoundation`, and `git diff --check`
(149 actionable tasks in the wider gate). The desktop application was not launched.

Superseded on 2026-08-20 by Phase 75: rule changes are now evaluated per message through bounded selective
aggregation. They no longer close established client connections, and the connection-refresh behavior above is
retained only as historical migration context.

## Phase 26: Extensible Protocol Breakpoint Matching [COMPLETED]

Started on 2026-08-19 after the live breakpoint path was found to evaluate only phase, method, and URL while
the domain, Room mapper, and desktop editor each contained separate hardcoded GraphQL/gRPC/WebSocket branches.
This phase replaces those closed branches with an application-owned protocol breakpoint extension registry.
Each extension will own its typed criteria, bounded inspection, compiled matching, and persistence codec;
the coordinator, proxy engine, canonical HTTP request/response models, and Room schema will remain
protocol-neutral. GraphQL will become the first real extension, with its compact request observation retained
by exchange identity for response-phase matching. Missing, invalid, or unavailable extensions will fail
closed instead of matching unrelated traffic. Verification will cover operation-specific request and response
breakpoints, generic HTTP behavior, persistence round trips, unavailable extensions, bounded ownership, and
architecture dependency direction without launching the desktop application.

Completed on 2026-08-19: Breakpoint matching is now split into a stable transport matcher and an
application-owned `BreakpointProtocolExtension` registry. The coordinator, canonical HTTP exchange models,
proxy engine, persistence mapper, and desktop editor no longer branch on GraphQL, gRPC, WebSocket, or other
protocol names. An extension owns its protocol identifier, UI-neutral criteria schema, versioned persistence
payload, bounded inspection, compiled criteria, and semantic matcher. Unknown, unavailable, malformed, and
duplicate extensions fail closed.

GraphQL is the first installed extension. A shared Kotlin-serialization parser serves both traffic semantic
inspection and live breakpoint matching, including bounded single and batch requests. Request observations
contain only compact operation metadata and are retained by canonical exchange identity only when a response
rule needs them; raw bodies are not cached and observations are removed after response evaluation. Both the
Breakpoint Manager and Traffic quick-add flow use the same schema-driven application use case, so adding a
new protocol does not require protocol-specific UI branches or proxy-engine changes. Existing generic HTTP
rules continue through the built-in HTTP extension, while the unchanged Room columns store the open protocol
identifier and opaque versioned payload.

Verification passed focused domain, application, protocol, interceptor, breakpoint-manager, traffic,
persistence, and desktop-composition tests, including a synthetic third-party protocol, GraphQL operation and
batch matching, response correlation and cleanup, missing-extension behavior, Room round trips, and a live
Netty interception test. The final `check verifyArchitectureFoundation` gate passed with 272 actionable tasks,
and `git diff --check` passed. The desktop application was not launched.

## Phase 27: Row-First Live Breakpoint Presentation [COMPLETED]

Started on 2026-08-19 after request-phase breakpoint suspension was confirmed to occur before the canonical
proxy handler admitted the exchange to capture. The live drawer therefore received a pending breakpoint while
Traffic had no row, and the migrated `isIntercepted` presentation fields had no canonical producer. This phase
moved protocol-neutral exchange admission ahead of the forwarding gate, reuses one exchange identity and
capture owner through resume, projects active breakpoint state onto Traffic, and reveals the drawer only after
the corresponding highlighted `In Progress` row is present. Active paused rows remain visible despite ordinary
Traffic filters, and resolution restores the durable response state while retaining a bounded, process-session
matched marker. The provisional request row carries metadata only; breakpoint body ownership remains bounded
and no body copy was added to the Traffic projection.

Request/response models, protocol extensions, Room ownership, and the UI-independent breakpoint coordinator
remain unchanged. Focused proxy, interceptor, data, Traffic, application-shell, and product-composition tests
passed with 157 actionable tasks, including live request/response pauses, exactly-once capture admission, and
pre-forward cancellation on breakpoint drop or disconnect.
The final `check verifyArchitectureFoundation` gate passed with 272 actionable tasks, and `git diff --check`
passed. The desktop application was not launched.

## Phase 28: Highlight-Only Breakpoint Rows [COMPLETED]

Completed on 2026-08-19. Removed the breakpoint warning icon from the Traffic method cell while retaining the
paused and matched row background highlights as the single interception indicator. No capture, breakpoint,
drawer, or traffic-state behavior changed. The desktop application was not launched.

## Phase 29: Timeline HTTP Panel Alignment Restoration [COMPLETED]

Started on 2026-08-19 after comparing the reusable Timeline panel with repository history. The original
waterfall used one 130dp label column, but per-label intrinsic `widthIn` sizing later allowed every timing
track to begin at a different horizontal position. This phase restores one shared responsive column:
130dp at normal inspector widths and one bounded width shared by every row when the inspector is narrow.
Canonical `ExchangeTimings`, Traffic ownership, and the reusable HTTP-panel boundary remain unchanged.

Focused HTTP-panel and Traffic tests passed with 74 actionable tasks, including normal and narrow inspector
width coverage. The final `check verifyArchitectureFoundation` gate passed with 272 actionable tasks, and
`git diff --check` passed. The desktop application was not launched.

## Phase 30: Reusable Kotlin Code Editor Foundation [COMPLETED]

Started on 2026-08-19 after auditing `:ui:desktop:codeEditor` as the shared payload and script editing
surface for Traffic, API Studio, GraphQL, and scripting. This phase will retain the independent editor module
and its KNet-facing facade while replacing closed language selection, full-document edit snapshots, parallel
syntax/folding paths, filtered-line search, and fragmented editor state with a reusable versioned document
and session foundation.

The target provides additive language registration with independent optional tokenization, folding,
indentation, bracket, and comment capabilities; stateful cross-line tokenization; language-aware folding;
operation-based undo/redo; a command dispatcher; real find/replace state; shared viewport behavior; and a
cohesive Compose API. Autocomplete and completion providers are explicitly outside the requested scope.
Language services remain independent from Compose rendering and KNet HTTP semantics so the editor can later
be extracted into a standalone Kotlin code-editor repository without migrating its consumers or core model.

Completed on 2026-08-19. The editor now has one versioned, chunk-sharing document model; one UI-neutral
session for document, directional selection, caret, history, and exact synchronous change events; bounded
delta undo/redo; real find/replace; strongly typed commands; and a cohesive Compose
State/Actions/Configuration API. The viewport composes visible lines only, gives one active line ownership of
text input, shares horizontal scrolling, and avoids document-sized mapping arrays on the normal unfolded path.
Full-string serialization is explicit and optional.

The closed language/highlighter implementation was replaced by an immutable contribution registry with
independent stateful tokenization, folding, indentation, bracket, and comment capabilities. Built-in JSON,
GraphQL, XML, HTML, JavaScript, CSS, and plain-text support use the same public extension boundary as future
languages. Incremental syntax processing retains immutable token chunks, observes multiline lexical state,
and falls back to a correct full pass whenever delta versions are not contiguous. Syntax, folding, and search
run against immutable snapshots with cooperative coroutine cancellation and stale-version rejection.

The built-in Compose surface now provides highlighted literal/regex/case/whole-word search, editable
replace/replace-all, language-driven indentation, bracket closing, comment toggling, folds, modern clipboard
actions, and configurable labels and semantic colors. Autocomplete/completion remains intentionally absent.
All six HTTP-panel consumers were migrated to the new API, unknown valid language identifiers are preserved
as custom contributions, obsolete duplicate buffers/history/highlighters/facades were removed, and the editor
module no longer depends on KNet domain models or Java/AWT APIs. Module responsibility and standalone
extraction guidance are documented in `:ui:desktop:codeEditor/MODULE.md` and
`docs/code_editor_architecture.md`.

Focused code-editor and HTTP-panel suites passed with 47 and 32 tests respectively. The final
`check verifyArchitectureFoundation` gate passed with 269 actionable tasks; Kotlin-first, module boundary,
module documentation, UI runtime-isolation, and composition-ownership checks all passed. `git diff --check`
passed. The desktop application was not launched.

## Phase 31: Symmetric Drag-Selection Auto-Scroll [COMPLETED]

Started on 2026-08-19 after downward drag selection stopped when the pointer entered the horizontal
scrollbar hit zone, while upward drag selection continued normally. This phase will make pointer drag
ownership stable for the complete gesture: a drag that begins in the editor remains a text-selection drag
when it crosses a scrollbar boundary, while a drag that begins on a scrollbar remains scrollbar-owned.
Regression coverage will verify downward and upward ownership behavior. The desktop application will not be
launched.

Completed on 2026-08-19. Pointer ownership is now selected once at primary-button press and retained until
release. Text drags continue selection and auto-scroll after crossing the bottom or side scrollbar hit zone,
while gestures beginning on a scrollbar remain scrollbar-owned. Three ownership regression tests cover
downward boundary crossing, scrollbar departure, and release/reacquisition; the complete code-editor suite
passed with 50 tests. The affected HTTP-panel consumer compiled, `verifyArchitectureFoundation` passed, and
`git diff --check` passed. The desktop application was not launched.

## Phase 32: Stable Drag-Selection Rendering [COMPLETED]

Started on 2026-08-19 after full-width blue selection rows flashed while virtualized lines were composed
during downward drag auto-scroll. This phase will make selection painting identical before and after text
layout becomes available, represent a selected newline with one character cell instead of the viewport
width, suppress zero-width end-line paint, and prevent active-line focus synchronization from clearing an
ongoing viewport drag selection. The desktop application will not be launched.

Completed on 2026-08-19. Empty intermediate lines now represent their selected newline with one character
cell rather than painting the viewport width; zero-column exclusive end lines produce no selection paint;
and fallback geometry matches the native-layout geometry used after a virtualized row is composed. Active
line inputs no longer request focus or publish selection/caret changes while viewport drag selection is
active, preventing the canonical selection from being cleared between pointer frames. Five focused
regression tests were added, the complete code-editor suite passed with 55 tests, the affected HTTP-panel
consumer compiled, `verifyArchitectureFoundation` passed, and `git diff --check` passed. The desktop
application was not launched.

## Phase 33: NDJSON Inspection Presentation [COMPLETED]

Started on 2026-08-19 after Traffic correctly classified a Datadog newline-delimited JSON payload as
`BodyFormat.JsonStream` but discarded its formatted frames before rendering. This phase will retain one JSON
language/editor implementation while distinguishing the multi-record transport shape in the formatter.
Detection will prefer a valid complete JSON value, recognize explicit NDJSON/JSONL media types, and otherwise
require every non-empty line to be an independently valid JSON value. The HTTP-panel presentation bridge will
render formatted frames with visible record separation through the existing read-only JSON editor. The desktop
application will not be launched.

Completed on 2026-08-19. JSON format resolution now validates a complete JSON value before considering
multi-record framing, so pretty-printed objects and arrays remain single documents. Explicit NDJSON/JSONL
media types and implicit payloads whose every non-empty line is independently valid JSON resolve to the
existing `BodyFormat.JsonStream`; each record is formatted by the same JSON formatter. Invalid mixed text
does not become an implicit stream.

The HTTP-panel presentation bridge now joins formatted stream records with a visible blank-line boundary and
passes the result to the existing read-only `CodeLanguage.JSON` editor. No NDJSON language, tokenizer, folding,
search, editor, request model, or response model was added. Module documentation records this syntax-versus-
framing rule so future JSON stream conventions extend formatter detection instead of duplicating JSON support.

The formatter, HTTP-panel, and Traffic suites passed with 46, 33, and 11 tests respectively. The final
`check verifyArchitectureFoundation` gate passed with 269 actionable tasks, and `git diff --check` passed. The
desktop application was not launched.

## Phase 34: Continuous Multi-Line Selection Paint [COMPLETED]

Started on 2026-08-19 after multi-line selection exposed the unpainted leading between the text-sized
selection surface and the taller virtualized row. This phase will retain the existing row height, text line
height, and baseline spacing while making selection paint own the complete visual-line slot. Adjacent selected
lines will therefore meet without dark seams. Horizontal selection bounds, trailing-newline width, wrapping,
fallback geometry, document content, and selection semantics remain unchanged. Regression coverage will
exercise the geometry independently, and the desktop application will not be launched.

Completed on 2026-08-19. Both read-only and editable line content now place selection paint on a full-height
visual-line surface while keeping the text content centred with its existing line height and baseline. Native
text layout still supplies horizontal character bounds. The vertical paint projection assigns outer leading
to the first and final visual slots and splits internal leading at one shared boundary, so ordinary and wrapped
selected lines meet without dark seams. The fallback path, trailing-newline cell width, row height, typography,
document text, and selection coordinates were not changed.

Three focused geometry regressions cover complete single-row paint, shared wrapped-line boundaries, and outer
leading ownership. The code-editor and HTTP-panel suites passed with 58 and 33 tests respectively. The final
`check verifyArchitectureFoundation` gate passed with 269 actionable tasks, and `git diff --check` passed. The
desktop application was not launched.

## Phase 35: Persistent Forwarding with Instant Capture Pause/Resume [COMPLETED]

Started on 2026-08-19 after comparing the migrated proxy lifecycle with commit `6b9fe3c`. The legacy Traffic
buttons appeared fast because one wildcard listener served LAN clients directly and stop returned before
active channels and Netty event loops finished closing. The migrated implementation correctly awaits complete
resource ownership but currently couples frequent capture controls to full loopback proxy, Wi-Fi gateway,
setup portal, connection, and canonical-writer teardown.

This phase will separate the stable forwarding plane from the capture plane. Traffic Start/Stop will attach or
detach versioned canonical capture targets through the existing switchable sink while Netty and Wi-Fi remain
available. A detached session will drain through one bounded retirement owner, allowing a new session to begin
without waiting for old persistence cleanup. Exchanges remain bound to exactly one capture generation; traffic
is never split between sessions. Rapid commands are serialized, Stop Capture never deletes stored traffic,
and breakpoints will not suspend traffic while capture is paused because their required Traffic row would not
exist. Full proxy shutdown remains synchronous and is reserved for application shutdown, explicit connectivity
shutdown, or configuration rebinding. The desktop application will not be launched.

Completed on 2026-08-19. `ProxyRuntimeState` and the new typed `CaptureSessionState` now represent
independent lifecycles. Traffic Stop disables breakpoint admission, atomically replaces the switchable
capture target with a paused generation, and queues the detached canonical writer on one bounded IO
retirement owner. The Netty listener, Wi-Fi gateway, setup portal, downstream connections, and forwarding
path remain active. Traffic Start on the same configured port opens a strictly ordered fresh canonical
session and swaps only the capture target; a port change still performs the required full configuration
shutdown/rebind.

The switchable connection wrapper now survives a paused target, begins capturing its next exchange after
resume, and keeps an already-created exchange attached to its original generation. Breakpoint capture
availability is separate from the user's breakpoint enablement and aggregation requirements: pause continues
pending decisions unchanged and future uncaptured exchanges bypass interception without triggering pipeline
refresh or client disconnects. Repeated UI commands are serialized as revisioned desired state, stored rows
survive pause/resume, and the toolbar reports `Forwarding · Capture paused` while Start/Stop enablement follows
capture state rather than listener state. Full proxy cleanup remains process/configuration owned and drains
both active and asynchronously retired writers before Room closes.

Focused application, data, Traffic, and product composition suites passed, including listener-identity,
generation ownership, paused-connection resume, breakpoint release, and toolbar lifecycle regressions. The
final `check verifyArchitectureFoundation` gate passed with 269 actionable tasks, `git diff --check` passed,
and the desktop application was not launched.

## Phase 36: Traffic Correctness, History, and Scale Remediation [COMPLETED]

Started on 2026-08-19 from the repository-backed Traffic module audit. This phase keeps the canonical
`:core:traffic` snapshots, application contracts, Room storage, proxy/capture ownership, typed breakpoint
projection, and product DI boundaries. It incrementally corrects selected-detail identity, repeated
header/query preservation, captured-request URL ownership, decoded-body memory limits, persisted-session
visibility, bounded viewport paging, non-starving live refresh, transport/protocol classification, clear
lifecycle serialization, capture failure presentation, and remaining dead or inconsistent presentation
state. The 1,000-row bound remains a UI memory bound rather than becoming a stored-history limit.

Verification will add focused regressions for rapid selection, empty-body caching, repeated HTTP fields,
captured-query replay, compressed-body expansion limits, cross-session history, continuous generations,
filtered paging, typed HTTPS/HTTP-version classification, clear races, and filtered footer statistics. The
desktop application will not be launched.

Completed on 2026-08-19. Inspector preparation and its bounded cache are now keyed by canonical exchange ID,
so rapid selection cannot publish stale details and empty bodies are cached without sentinel ambiguity. One
application-owned captured-request converter now preserves ordered repeated headers and query parameters for
API Studio replay. Traffic rows retain only table data while the inspector reads the canonical exchange,
removing duplicate header, query, and response projections.

Decoded payloads now have an enforced output-byte ceiling across gzip, deflate, Brotli, and Zstandard paths,
and the inspector cache is bounded by both entry count and estimated retained bytes. Room history queries can
span all retained sessions, use typed scheme and application-protocol criteria, and search host, path, method,
and status. Schema 16 adds the global newest-first timestamp/ID index. The Traffic viewport remains capped at
1,000 rows while older pages continue to be reachable through a rolling window, and conflated generation
refresh prevents a continuous capture stream from starving the UI.

Traffic-specific filters now live in the Traffic presentation module and expose only classifications backed
by canonical data: HTTP/HTTPS scheme and HTTP/1.x, HTTP/2, or HTTP/3 protocol. Unsupported WebSocket, gRPC,
GraphQL, and path-name guesses were removed. Clear History is serialized, clears only persisted traffic,
resets the active viewport/cache, and reloads any surviving history. Automatic startup retention cleanup is
owned once by the desktop process rather than by a screen ViewModel, while capture failures are surfaced
independently from proxy-listener state.

Focused domain, application, data, Traffic, HTTP-panel, and product composition regressions passed. The final
`check verifyArchitectureFoundation` gate passed with 269 actionable tasks, `git diff --check` passed, and the
desktop application was not launched. Module responsibility documents were updated alongside the code and
Room schema migration.

## Phase 37: Traffic Status Column Alignment [COMPLETED]

Started on 2026-08-19 after the Traffic table showed its Status header offset from every status value. The
header reserves 64 dp while data rows reserve 84 dp; because the preceding Path column is weighted, this
causes its allocation to differ between the header and rows and moves row status cells 20 dp to the left.
This phase will give both surfaces one shared status-column width without changing table density, status
content, highlighting, colors, or column visibility behavior. The desktop application will not be launched.

Completed on 2026-08-19. The Status header and row cells now consume the same shared 84 dp width, giving the
weighted Path column identical remaining space in both table surfaces. The header, numeric statuses, and
in-progress/error labels therefore share one left edge, and later width adjustments have a single owner. The
Traffic JVM suite and `verifyArchitectureFoundation` passed with 66 actionable tasks, `git diff --check`
passed, and the desktop application was not launched.

## Phase 38: UI Core Design-System Remediation [COMPLETED]

Started on 2026-08-19 from a repository-wide audit of `:ui:core` and its active desktop consumers. This
phase keeps the existing KMP design-system boundary and reusable primitives, while correcting theme-system
resolution, token adoption, interaction semantics, dialog and split-pane correctness, input behavior,
dropdown presentation, and accessibility. The KNet dropdown family will receive one consistent anchored
field/menu design with selected, hover, disabled, searchable, and keyboard-accessible states rather than
maintaining two visually divergent implementations.

The phase will also remove only repository-proven dead aliases, no-op helpers, sample/catalog production
sources, and abandoned component-framework scaffolding; active consumers will be migrated before an API is
removed. Feature-specific table sizing will gain one Traffic-owned column specification, while protocol-
specific presentation will be kept out of generic UI foundations. Focused common/JVM tests, module
responsibility documentation, architecture verification, and whitespace validation will be run. The desktop
application will not be launched.

Completed on 2026-08-19. `:ui:core` now provides a system-aware Material-backed theme, reduced-motion-aware
animation tokens, native selection/toggle/button semantics, controlled split panes, selection-preserving text
inputs, responsive dialogs, and one visually consistent dropdown family. Both regular and searchable dropdowns
now share compact sizing, matched anchor/menu widths, clear hover/focus/disabled/selected states, truncation,
selected checkmarks, scrolling bounds, and keyboard navigation. Traffic owns its complete table metrics, while
HTTP method colors and status badges moved to `:ui:desktop:httpPanel` instead of leaking protocol concepts into
the generic design system.

Repository-proven dead aliases, duplicate wrappers, no-op helpers, production catalogs/samples, and abandoned
component-framework scaffolding were removed after migrating active consumers. `:ui:core` and HTTP-panel module
responsibility documents now describe the resulting ownership rules. `:ui:core:jvmTest`, the desktop product
compile, the full `check verifyArchitectureFoundation` gate (269 actionable tasks), and `git diff --check`
passed. The desktop application was not launched.

## Phase 39: Intrinsic-Safe Anchored Dropdown Popup [COMPLETED]

Started on 2026-08-19 after opening the searchable scripting-language dropdown raised Compose's
`SubcomposeLayout` intrinsic-measurement exception. The redesigned searchable dropdown placed a lazy list
inside Material `DropdownMenu`; Material measures menu content intrinsically, while lazy layouts deliberately
do not support intrinsic measurement. This phase replaces that incompatible nesting with a KNet-owned anchored
popup that gives both regular and searchable dropdown content explicit bounded constraints, preserves lazy
search results, handles below/above viewport placement, and keeps anchor focus for keyboard input. The desktop
application will not be launched.

Completed on 2026-08-19. Regular and searchable dropdowns now share a KNet-owned popup with an explicit anchor
width, bounded height, viewport-clamped left/right placement, and automatic below/above placement. The regular
menu retains bounded scrolling, while searchable results remain lazy without being measured intrinsically.
The input retains focus so filtering and arrow/Enter/Escape handling continue through the anchor. UI-core tests,
Settings compilation, desktop product compilation, and the full `check verifyArchitectureFoundation` gate
passed with 269 actionable tasks. `git diff --check` passed, and the desktop application was not launched.

## Phase 40: Constraint-Stable Dropdown Anchors [COMPLETED]

Started on 2026-08-19 after the shared dropdown anchor was observed in both constraint extremes. Inside the
horizontally scrollable Traffic filter bar, infinite horizontal constraints collapsed the weighted label and
left only the chevron visible. Inside API Studio's bounded request row, `fillMaxWidth` allowed the unweighted
dropdown to consume the URL field's available width. This phase gives regular and searchable dropdowns a finite
design-system default width while preserving normal caller overrides through `Modifier.width`, `widthIn`,
`weight`, and `fillMaxWidth`. Every active consumer will be checked so full-width dialog fields remain explicit
and compact toolbar/filter fields remain self-contained. The desktop application will not be launched.

Completed on 2026-08-19. Both dropdown variants now start from a finite 120 dp anchor width, making their inner
weighted label measurement deterministic in bounded and unbounded parent layouts. Because the caller modifier
precedes the default sizing modifier, explicit widths, minimum widths, weights, and full-width fields continue
to override the compact default normally. Settings' 160 dp searchable fields now express that width directly,
and all active regular/searchable dropdown consumers were reviewed. UI-core tests, all dropdown-consuming UI
module compilations, desktop product compilation, and the full `check verifyArchitectureFoundation` gate
passed with 269 actionable tasks. `git diff --check` passed, and the desktop application was not launched.

## Phase 41: API Studio UI Regression Remediation [COMPLETED]

Started on 2026-08-19 after fixing the request method dropdown exposed additional empty blocks across API
Studio's request, body-format, and GraphQL tab strips. This phase audits every API Studio surface that consumes
the changed design-system primitives, compares it with the pre-remediation implementation, and corrects shared
component behavior at its owner rather than adding screen-specific visual patches. The scope includes the URL
bar, request tabs, parameter/header/body/auth/script editors, GraphQL controls, collection sidebar, dialogs,
response pane, split layout, empty/loading states, and keyboard/resize behavior. The desktop application will
not be launched.

Completed on 2026-08-19. The empty rectangles across API Studio were one design-system regression rather than
separate screen failures: `KNetTab` gave its label `weight` inside `KNetTabRow`, whose horizontal scrolling
measures content with unbounded width, so Compose reduced every weighted label to zero. Tab labels now retain
their natural width up to a finite design-system maximum and remain single-line/ellipsized. This restores the
request inspector, request/response body-mode, GraphQL authoring/viewing, Traffic inspector, certificate, and
response-inspector tab labels from the shared owner. GraphQL authoring also gives its tab strip the toolbar
space remaining beside the operation-name field, so narrow split positions scroll instead of overlapping.

The API Studio URL bar, open-request tabs, collection sidebar, key/value editors, auth and script editors,
dialogs, response facade, loading/empty/error states, and controlled split pane were reviewed against their
pre-remediation implementations and current design-system constraints. Stale imports from the response facade
were removed, and the UI-core/HTTP-panel module responsibility documents now record the constraint contract.
Focused UI-core, HTTP-panel, and API Studio suites plus desktop product compilation passed with 138 actionable
tasks. The full `check verifyArchitectureFoundation` gate passed with 269 actionable tasks, `git diff --check`
passed, and the desktop application was not launched.

## Phase 42: Constraint-Stable Button Modifier Ordering [COMPLETED]

Started on 2026-08-19 after API Studio's empty parameter editor showed the shared `Add Param` button reduced
to a thin clipped strip. `KNetButton` applied its fixed height before the caller modifier, which placed caller
padding inside the fixed-height measurement and left insufficient height for button content. This phase restores
standard Compose modifier ownership: caller layout modifiers remain outermost while the design-system height
acts as the overridable inner default. The desktop application was not launched.

Completed on 2026-08-19. `KNetButton` now applies the caller modifier before its design-system height. Outer
padding therefore contributes to the component's total layout size instead of consuming the button's content
height, restoring the complete `Add Param`, `Add Header`, and `Add Cookie` buttons. Explicit caller heights,
including API Studio's 40 dp request-bar actions, continue to override the compact default normally. All active
API Studio, HTTP-panel, and UI-core button consumers were reviewed, and no second fixed-height-before-caller
pattern was found.

Focused UI-core, HTTP-panel, and API Studio suites plus desktop product compilation passed with 138 actionable
tasks. The full `check verifyArchitectureFoundation` gate passed with 269 actionable tasks, `git diff --check`
passed, and the desktop application was not launched.

## Phase 43: Flash-Free Incremental Syntax Presentation [COMPLETED]

Started on 2026-08-19 after editable code-editor content visibly flashed on every character mutation. The
document snapshot advances synchronously, while syntax tokenization correctly runs on a background dispatcher;
the viewport currently rejects the complete previous token model during that interval and briefly renders all
visible lines without semantic colors. This phase adds a current-version presentation projection that
synchronously retokenizes only the directly changed lines and structurally reuses the previous prefix and
suffix until authoritative background tokenization converges. Background cancellation and stale-result guards
remain intact, and the desktop application will not be launched.

Completed on 2026-08-19. The editor now keeps separate completed and presentation token models. A normal
session edit synchronously projects the changed line onto the new document version and structurally reuses
unchanged token chunks, so visible content never falls back wholesale to plain text while the worker tokenizer
is running. Consecutive keystrokes chain from the latest presentation model even when earlier background jobs
are cancelled. The completed worker result remains authoritative and replaces the presentation only when its
snapshot version is still current.

Immediate work is bounded to 32 directly changed lines and 32 KiB of changed text. Oversized edited lines are
temporarily unstyled instead of blocking the UI thread, while unaffected lines remain stable. Regression tests
cover ordinary character replacement, structural line splitting, oversized single-line payloads, and rapid
edits before background convergence. The focused editor/HTTP-panel/API-Studio/product verification passed with
139 actionable tasks; the full `check verifyArchitectureFoundation` gate passed with 269 actionable tasks.
`git diff --check` passed, and the desktop application was not launched.

## Phase 44: Wrapped Code-Editor Viewport [COMPLETED]

Started on 2026-08-19 after confirming that every active KNet editor inherits the reusable editor's disabled
word-wrap default. This phase makes visual wrapping the default so long request bodies, responses, GraphQL
documents, and scripts remain inside the viewport without a visible horizontal scrollbar. Wrapping remains a
presentation concern and never inserts document newlines. Wrapped-row keyboard navigation, pointer hit testing,
selection painting, variable-height virtualization, gutter behavior, and vertical scrolling will be verified.
The optional non-wrapped capability remains available for a future standalone editor consumer, and the desktop
application will not be launched.

Completed on 2026-08-19. `CodeEditorConfiguration` now enables word wrapping by default, so all current KNet
request, response, GraphQL, script, and Traffic-inspection editors stay inside their viewport and omit the
horizontal scrollbar without per-feature overrides. Wrapping changes only Compose layout: stored text, logical
line coordinates, gutter numbering, copy operations, and request serialization remain unchanged. Consumers of
a future standalone editor may still explicitly disable wrapping when horizontal navigation is desired.

Up/Down navigation now remains inside an active logical line while another wrapped visual row exists and crosses
logical lines only at the first or final visual row. Pointer ownership now reserves the bottom hit zone only
when a horizontal scrollbar is actually rendered, preserving bottom-edge selection and downward auto-scroll in
wrapped viewports. Regression coverage verifies the wrap default, wrapped-row navigation boundaries, and
conditional scrollbar hit zones. The focused editor/HTTP-panel/API-Studio/product verification passed with
139 actionable tasks; the full `check verifyArchitectureFoundation` gate passed with 269 actionable tasks.
`git diff --check` passed, and the desktop application was not launched.

## Phase 45: Stable Drag-Selection Rendering [COMPLETED]

Started on 2026-08-19 after pointer selection across trailing or empty line space briefly painted the complete
active row before converging to the exact selected characters. Two viewport ownership transitions cause the
flash: pointer-down moves the caret before a non-empty selection exists, so the active-line background is
temporarily eligible; and activating a row swaps its lightweight text renderer for the editable renderer,
discarding measured text geometry until the replacement layout completes. This phase makes pointer gesture
ownership observable from the initial press, retains compatible measured geometry at the keyed logical-row
boundary, and verifies that real whitespace remains selectable while unused viewport space never paints as
selection. The desktop application will not be launched.

Completed on 2026-08-19. `SelectionGestureHandler` now exposes Compose-observable gesture ownership as soon as
the initial text press establishes its anchor. The viewport uses that state together with the canonical
selection to suppress active-line background and native caret/focus behavior throughout the gesture, including
the zero-length interval before the pointer first moves. A normal click restores active-line paint on release.

Each keyed logical row now owns its latest compatible `TextLayoutResult`; the read-only `Text` and active
`BasicTextField` are stateless layout producers. Moving the caret to a row therefore retains exact measured
selection geometry across the renderer swap instead of briefly falling back to estimated character cells.
Compatibility is guarded by the current logical text, so an actual edit never applies geometry from stale
content. Regression coverage verifies press/release ownership, active-row paint policy, and exact document
columns through trailing whitespace. The focused editor/HTTP-panel/API-Studio/product verification passed with
139 actionable tasks; the full `check verifyArchitectureFoundation` gate passed with 269 actionable tasks.
`git diff --check` passed, and the desktop application was not launched.

## Phase 46: Continuous Selection Across Wrapped Logical Rows [COMPLETED]

Started on 2026-08-19 after the wrapped editor exposed vertical gaps between selection rectangles on adjacent
logical lines. Phase 44 correctly removed the fixed row height to permit wrapping, but the wrapped text-content
surface then became shorter than the gutter-owned minimum row height on single-visual-line content. Phase 45's
exact selection painter fills its content surface, not the taller sibling-owned row, so the remaining pixels
appeared as gaps. This phase gives both read-only and editable content the shared logical-line minimum while
preserving natural multi-line expansion, typography, baselines, and document semantics. The desktop application
will not be launched.

Completed on 2026-08-19. Editable and read-only line content now use one shared viewport sizing contract. The
content surface has the same minimum logical-line height as the gutter in both wrapped and unwrapped modes;
unwrapped content still fills its fixed parent, while wrapped content remains unconstrained above the minimum.
The selection painter therefore covers the sibling-owned remainder that previously appeared as a seam, without
changing `TextStyle`, line height, baseline placement, wrapping, or serialized content.

The focused editor/HTTP-panel/API-Studio/product verification passed with 139 actionable tasks; the full
`check verifyArchitectureFoundation` gate passed with 269 actionable tasks. `git diff --check` passed, and the
desktop application was not launched.

## Phase 47: Selection-Independent Active-Line Paint [COMPLETED]

Started on 2026-08-19 after clearing a selection by clicking its existing caret line caused the active-line
background to disappear on press and reappear on release. The caret never left the line; the visual transition
was created solely because active-line paint incorrectly depended on selection and gesture state. This phase
separates the layers: caret ownership alone controls active-line paint, while selection gesture state continues
to control only selection geometry, native caret visibility, and focus publication. The desktop application
will not be launched.

Completed on 2026-08-19. `LazyCodeLineRow` now applies the ambient background directly from `isActiveLine` and
does not consult selection length or pointer-gesture ownership. Selecting text, clicking to collapse it, or
releasing the pointer on the same caret line therefore leaves the background continuously mounted. Moving the
caret to a different logical line remains the only operation that transfers active-line paint.

Selection gesture ownership remains intact for the concerns it actually owns: deterministic range painting,
transparent native selection/caret presentation, and protection from focus-driven caret publication. The
obsolete combined active-line/selection paint policy and its regression assertions were removed, and the module
contract now documents the independent layers. The focused editor/HTTP-panel/API-Studio/product verification
passed with 139 actionable tasks; the full `check verifyArchitectureFoundation` gate passed with 269 actionable
tasks. `git diff --check` passed, and the desktop application was not launched.

## Phase 48: Stable Compact Dropdown Interaction [COMPLETED]

Started on 2026-08-19 after reviewing the Traffic filter toolbar's oversized dropdown anchors, click-through
close behavior, and selection-dependent width concern. The shared popup is non-focusable, so clicking its open
anchor first dismisses the popup as an outside click and then lets the same pointer event toggle the anchor open
again. The shared anchor already has a finite width, but the contract needs to make density and width stability
explicit across selected values. This phase adds a compact density used consistently by Traffic chips and
filters, consumes outside dismissal at the popup boundary, and retains the popup through a short reduced-motion-
aware exit transition. The desktop application will not be launched.

Completed on 2026-08-19. Traffic's count chips and Method, Status, and Protocol anchors now use the same 26 dp
compact-control height. The shared dropdown keeps its finite anchor width outside content measurement, so a
placeholder or newly selected value can truncate but cannot resize the field or popup. Traffic also passes its
typed filter values directly rather than maintaining duplicate label lists and reverse string lookup.

The shared popup now remains composed through a short fade/98%-scale exit and uses the design system's fast
duration and reduced-motion policy. Ordinary selection popups are focusable, so an open-anchor click is consumed
as one outside dismissal instead of reaching the anchor and reopening it. Searchable dropdowns explicitly retain
their non-focusable popup policy so the results window does not steal keyboard focus from the search field.
Regression coverage verifies both density presets, the fixed-width default, popup exit composition, and the two
focus policies. Focused UI-core, Traffic, Settings, Certificate, API Studio, and desktop composition verification
passed with 148 actionable tasks. The full `check verifyArchitectureFoundation` gate passed with 269 actionable
tasks, and the desktop application was not launched.

## Phase 49: Connect Device Navigation Placement [COMPLETED]

Started on 2026-08-20 to move the existing Connect Device destination from the primary navigation group into
the setup/security group. The route, destination identity, icon, and workspace behavior remain unchanged; only
its sidebar placement changes so it appears immediately after the primary-group divider and immediately before
Certificates. Navigation configuration coverage will assert the real section order, and the desktop application
will not be launched.

Completed on 2026-08-20. The navigation overlay now renders Traffic, API Studio, and Intercepts in the primary
group, followed by the divider, Connect Device, and Certificates. Settings and branding retain their existing
bottom placement. The destination route, icon, selection handling, and workspace host were not changed.

Navigation section metadata now has one shared owner used by both composition and regression coverage, so the
test asserts the actual Connect Device-to-Certificates ordering instead of recreating a separate expected list.
The focused app test, desktop product compilation, and `verifyArchitectureFoundation` passed with 133 actionable
tasks. `git diff --check` passed, and the desktop application was not launched.

## Phase 50: Unified Traffic Column Dropdown [COMPLETED]

Started on 2026-08-20 after confirming that Traffic's Columns control still bypasses the KNet dropdown family
and directly composes a Material menu. This produces different anchor height, surface styling, motion, width,
and dismissal behavior beside the Method, Status, and Protocol controls. This phase adds one reusable generic
multi-select dropdown to `:ui:core`, backed by the existing KNet anchor and popup mechanics, and migrates the
active Traffic column selector to it. Multi-selection remains explicit: toggling an item does not close the
menu, and each row owns exactly one toggle action. The desktop application will not be launched.

Completed on 2026-08-20. `KNetDropdown` and the new generic `KNetMultiSelectDropdown` now share one internal
anchor owner for compact/standard height, hover/focus borders, keyboard toggling, stable label measurement, and
chevron motion. Multi-select uses the same bounded animated popup and outside-click ownership as single-select,
but intentionally remains open after a value is toggled. Its 148 dp design-system default accommodates a compact
checkbox indicator and Traffic's longer column labels without allowing content to resize the control.

Traffic's feature-local Material menu, duplicate anchor styling, nested checkbox click handler, and supporting
imports were removed. Traffic now supplies only typed optional `TrafficColumn` values, visibility lookup, toggle
callback, and display labels. The option row owns checkbox semantics and exactly one toggleable interaction while
reusing the shared KNet checkbox indicator, selected surface, hover transition, typography, and ellipsis policy.

UI-core and Traffic module contracts document the new ownership, and component coverage locks both dropdown
width presets. Focused UI-core, Traffic, and desktop product verification passed with 133 actionable tasks. The
full `check verifyArchitectureFoundation` gate passed with 269 actionable tasks, and the desktop application was
not launched.

## Phase 51: API Studio State, Persistence, and Execution Remediation [COMPLETED]

Started on 2026-08-20 after a repository-backed audit found that API Studio document hydration, autosave,
promotion, startup restoration, and request cancellation were coordinated by two ViewModels plus the screen.
That ownership permitted partial or duplicate writes, stale execution results, successful no-op dependency
fallbacks, and lossy request persistence. This phase establishes one active-document owner, one ordered latest-
state autosave path, atomic draft-to-saved transitions, cancellation-safe execution identity, lossless request
round trips, transactional promotions, explicit loading/failure presentation state, and production Koin
verification. Application orchestration will move out of presentation where the existing boundaries support it;
shared mutable editor state will remain a UI projection of canonical authored and observed HTTP values. The
desktop application will not be launched.

Completed on 2026-08-20. `ApiStudioViewModel` is now the sole owner of the active request document while
`CollectionsViewModel` owns only persisted sidebar CRUD. `SavedApiRequest` is the canonical authored-request
model across API Studio and persistence, with typed HTTP methods and body formats plus lossless query-parameter,
header, cookie, body-field, authentication, and script state. Room schema 17 persists that complete model, and
draft promotion is transactional instead of a delete-then-save sequence.

Autosave and workspace selection now pass through ordered, cancellation-aware coordinators, startup restores the
exact saved request, stale executions cannot replace newer editor results, and persistence failures are visible
without falsely updating the UI. Request execution and direct traffic recording moved to the application layer;
the desktop product supplies explicit production bindings for dispatchers and scripting. Dead request tabs,
environment UI, duplicate API Studio theme/sidebar models, and obsolete presentation execution use cases were
removed. Module responsibility documents were updated for each affected boundary.

Focused domain, application, data, storage, API Studio, and desktop-product verification passed. The complete
`check verifyArchitectureFoundation` gate passed with 269 actionable tasks (136 executed, 133 up-to-date), and
the desktop application was not launched.

## Phase 52: API Studio Request Bar Visual Refinement [COMPLETED]

Started on 2026-08-20 to give the request method and URL distinct visual ownership. The method selector will be
a fixed-width standalone dropdown on the left with a centered method label, while the URL remains the flexible
middle field with vertically centered content and a concise empty-state hint. Existing send, cancel, save,
keyboard, overflow, and responsive behavior will remain unchanged. The desktop application will not be launched.

Completed on 2026-08-20. The method dropdown is now a standalone, fixed-width control before the independently
bordered URL field. Its selected method is centered without moving the trailing chevron, and method colors are
applied consistently for every method rather than treating GET as a placeholder selection. The URL field retains
the flexible width, Enter-to-send behavior, overflow preview, and vertically centered single-line text while
showing the compact `Enter request URL` hint only when empty.

The shared dropdown gained opt-in selected-label alignment with start alignment preserved as the default, so no
other KNet dropdown changed visually. UI-core and API Studio module contracts document the ownership. Focused
UI-core tests, API Studio tests, desktop product compilation, and `verifyArchitectureFoundation` passed with 139
actionable tasks. `git diff --check` passed, and the desktop application was not launched.

## Phase 53: API Studio Request Bar Height and Alignment Correction [COMPLETED]

Started on 2026-08-20 after visual verification showed the standalone method dropdown using the shared 36 dp
standard height beside 40 dp URL and action controls. This correction adds an explicit 40 dp dropdown density,
uses it for the request method, and restores normal start alignment so the method retains compact left padding
while remaining vertically centered. The desktop application will not be launched.

Completed on 2026-08-20. API Studio now selects the shared 40 dp large dropdown density, matching the URL, Save,
and Send control heights exactly. The method label again uses the standard 10 dp leading inset and remains
vertically centered; the earlier horizontal-centering option was removed because it no longer had a real caller.
Compact and standard dropdowns remain unchanged. UI-core coverage now locks all three density heights.

Focused UI-core tests, API Studio tests, desktop product compilation, and `verifyArchitectureFoundation` passed
with 139 actionable tasks. `git diff --check` passed, and the desktop application was not launched.

## Phase 54: Content-Responsive Single-Select Dropdown Width [COMPLETED]

Started on 2026-08-20 to replace the single-select dropdown's hardcoded 120 dp default width with a measured,
content-responsive width. The default anchor and popup will size to the widest option plus their required visual
chrome, bounded by design-system minimum and maximum widths. Width will remain stable across selection changes,
and explicit caller sizing will continue to override the calculated default. Verification will be deferred while
the user-owned KNet process is running so its live classpath is not overwritten.

Completed on 2026-08-20. `KNetDropdown` now measures every option label using the active design-system text style
and derives one stable anchor width from the widest result. Anchor and selected-menu chrome are included in the
calculation, with a 72 dp minimum and 280 dp maximum. This removes the former 120 dp hardcoded single-select
width without allowing the control to jump when selection changes or grow without a responsive bound. Explicit
feature widths still win through the caller modifier; searchable and multi-select controls retain their distinct
120 dp and 148 dp defaults because their content and interaction contracts differ.

Pure sizing coverage locks the lower bound, calculated content width, upper bound, density chrome, and specialized
dropdown defaults. `git diff --check` passed. Gradle verification was intentionally not run because the user-owned
KNet process remained active, preventing another live-classpath JAR replacement failure.

## Phase 55: Extensible API Studio Session/Request Naming [COMPLETED]

Started on 2026-08-20 to replace URL-only and ViewModel-owned API Studio document naming with an extensible
request-naming pipeline. This phase applies only to session/request titles; collection names remain entirely
user-controlled. The canonical saved-request model will persist whether a title is generated or user-defined,
HTTP naming will use a meaningful path/host fallback, and GraphQL naming will reuse the existing formatter to
resolve explicit or document operation names. Product DI will compose ordered protocol strategies so future
formats can add naming support without modifying the API Studio ViewModel or stable naming use case.

Completed on 2026-08-20. API Studio session/request titles now resolve from the canonical `SavedApiRequest`
through an ordered contribution pipeline. The terminal HTTP strategy returns a query/fragment-free path or root
host; the GraphQL contribution reuses `GraphQLBodyFormatter` to resolve explicit envelope and named AST
operations, falling back cleanly for anonymous operations. Product DI owns strategy precedence, so another
protocol adds one contribution and one binding without adding protocol branches to the ViewModel. Collection
names remain entirely user-controlled. Phase 56 subsequently widened this same contribution boundary to resolve
the sidebar protocol badge alongside the generated title.

Generated-versus-user-defined ownership is now part of the canonical request and Room schema v18. Generated
titles use a 250 ms latest-wins debounce and perform canonical conversion plus protocol parsing off the UI
dispatcher. Save-dialog changes and sidebar renames become user-defined and cannot be overwritten later; legacy
rows migrate as `USER_DEFINED`. Ordered auto-save snapshots retain this ownership across draft/saved promotion,
proxy/app restarts, and direct request restoration. Domain, formatter, mapper, auto-save, ViewModel, and sidebar
coverage was added. `git diff --check` passed. Gradle execution and the generated schema-v18 export were
intentionally deferred because the user-owned KNet process remained active on the build JAR classpath; the
desktop application was not launched or restarted.

## Phase 56: Unified API Studio Request Descriptor and Protocol Badge [COMPLETED]

Started on 2026-08-20 to evolve the new request-name-only contribution into one extensible descriptor pipeline.
The same protocol recognition will now provide both the generated session/request title and the compact sidebar
badge, preventing duplicate GraphQL/future-protocol parsing. Normal HTTP requests retain their method badge;
GraphQL requests use `GQL` while preserving their actual HTTP method as transport metadata. API Studio's request
bar continues to edit the real HTTP method, and collection names remain outside this feature.

Completed on 2026-08-20. `DescribeRequestUseCase` now resolves a generated title, open semantic kind, compact
badge, and actual HTTP transport method from one canonical `SavedApiRequest`. Ordered product composition installs
the GraphQL contribution before the terminal HTTP contribution. Named GraphQL documents therefore use their
operation name and `GQL`; anonymous GraphQL documents retain `GQL` while borrowing only `/graphql` as the HTTP
name fallback. Ordinary requests continue to show `GET`, `POST`, or their real method.

Both unsaved sessions and saved collection rows receive the descriptor in the Room-backed sidebar projection,
which already runs on the injected I/O dispatcher. The request bar remains unchanged and continues to author the
transport method. Future protocols can contribute a new kind, badge, and optional name through one strategy plus
one product binding; the sidebar renders unknown kinds with its neutral accent fallback without requiring a core
change. Domain, formatter, and sidebar ViewModel coverage locks priority, anonymous-name fallback, parser reuse,
badge identity, and method retention. `git diff --check` passed. Gradle verification was intentionally deferred
because the user-owned KNet process remains active on the build-JAR classpath; the application was not launched,
stopped, or restarted.

## Phase 57: Stable Centered API Studio Method Selector [COMPLETED]

Started on 2026-08-20 after visual review found that the stable method-selector width correctly prevents request-
bar movement but its edge-separated label and chevron create excessive empty space for short methods. The shared
dropdown will gain an opt-in centered anchor-content arrangement. API Studio alone will use it to keep the method
and chevron as one compact group with fixed spacing while preserving the existing widest-option width, popup
animation, keyboard behavior, and unchanged URL/action positions. The desktop application will not be launched.

Completed on 2026-08-20. `KNetDropdown` now offers an opt-in centered anchor-content arrangement while retaining
its existing edge-separated default for Traffic filters, forms, and multi-select controls. API Studio enables the
option only for the HTTP method selector. Its label and rotating chevron now render as one centered group with a
design-system-owned 8 dp gap, while the anchor and popup remain sized from the widest method option. Selecting
`POST`, `OPTIONS`, or another method therefore cannot resize the selector or move the URL, Save, and Send controls.
The existing reduced-motion-aware popup and chevron animations are unchanged. UI-core sizing coverage locks the
new spacing token, and module responsibility documents record the opt-in ownership. `git diff --check` passed.
Gradle verification was intentionally deferred because the user-owned KNet process remains active on the build-
JAR classpath; the application was not launched, stopped, or restarted.

## Phase 58: Interactive API Studio Execution Cancellation [COMPLETED]

Started on 2026-08-20 after runtime verification showed that API Studio correctly changes Send into a loading
Cancel control, but the shared button's default loading policy disables pointer input and the hand cursor. The
button primitive will retain that safe default for ordinary submissions and gain an explicit opt-in for controls
whose loading state represents a valid cancellation action. API Studio will enable the opt-in only while a cancel
callback is available. Existing execution cancellation and keyboard routing remain unchanged, and the desktop
application will not be launched.

Completed on 2026-08-20. `KNetButton` retains its default `enabled && !loading` interaction policy and now exposes
an explicit `clickableWhileLoading` override for genuine cancellation controls. The override feeds the same
resolved interaction state into Compose click handling and the desktop hand cursor, so visual and pointer states
cannot disagree. API Studio opts in only for its Send/Cancel action when a cancellation callback exists; its
spinner and Cancel label remain visible while clicks now invoke the existing revision-safe `cancelExecution()`.
All other loading buttons remain protected from duplicate submission. UI-core policy coverage locks enabled,
disabled, loading, and cancellable-loading combinations, and module documents record the ownership.
`git diff --check` passed. Gradle verification was intentionally deferred because the user-owned KNet process remains
active on the build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 59: Expanded Dropdown Anchor Pointer Ownership [COMPLETED]

Started on 2026-08-20 after desktop verification showed that opening a focusable dropdown transfers pointer
ownership to the popup layer, causing the still-visible anchor to fall back from the hand cursor to the system
default. The shared popup will include a transparent, anchor-sized interaction proxy only for focusable selection
dropdowns. That proxy will retain the hand cursor and close the dropdown directly, while the same focusable popup
continues to consume the click so the former close-then-reopen defect cannot return. Searchable comboboxes will
retain their non-focusable popup and text cursor contract. The desktop application will not be launched.

Completed on 2026-08-20. Focusable single-select and multi-select dropdowns now measure the complete anchor size
and host a transparent anchor interaction proxy in the same popup layer as the animated menu. The proxy exposes
the hand cursor and directly dismisses the popup, so clicking an expanded header closes exactly once and cannot
reach the underlying anchor. Popup placement accounts for the proxy whether the menu opens above or below and
prefers the side with enough space, while outside-click dismissal and the existing focusable input policy remain
unchanged. Searchable comboboxes continue to use their non-focusable menu-only popup and text cursor. Pure
placement coverage locks below, above, and constrained-side behavior. `git diff --check` passed. Gradle
verification was intentionally deferred because the user-owned KNet process remains active on the build-JAR
classpath; the application was not launched, stopped, or restarted.

## Phase 60: Request Tab Alignment and Select-All Viewport Stability [COMPLETED]

Started on 2026-08-20 after API Studio visual verification found that the primary Params/Auth/Headers/Body tab
strip remained edge-to-edge while the surrounding request-authoring controls use the shared medium horizontal
inset. The request editor will apply that existing spacing token at its call site without imposing fixed tab
widths or changing shared Traffic/response inspector layouts. Code-editor verification also found that Ctrl/Cmd+A
moves the logical caret to the full selection's active document-end boundary, after which the viewport's generic
caret-reveal effect scrolls to the final line. The session will retain that correct directional selection and
caret model, while the viewport will recognize a whole-document selection as a keep-viewport operation. Search,
ordinary navigation, editing, and drag-selection auto-scroll behavior will remain unchanged. The desktop
application will not be launched.

Completed on 2026-08-20. The reusable request-authoring panel now applies the existing medium horizontal spacing
token to its primary Params/Auth/Headers/Body/Cookies/Scripts tab strip. Individual tabs remain content-sized and
the shared row retains horizontal overflow, so counts, future labels, and narrow split panes do not require fixed
widths. Read-only Traffic and response inspector call sites were not changed.

The virtualized code-editor viewport now distinguishes complete-document selection from navigation before its
caret-reveal effect runs. Ctrl/Cmd+A and the shared Select All action therefore preserve the current scroll
position while `EditorSession` continues to own the correct full directional selection and document-end active
caret. Partial selections still reveal their endpoint, preserving search and ordinary selection behavior; pointer
drag auto-scroll remains independently owned by its existing controller. Pure policy coverage locks caret-only,
partial, forward whole-document, and reverse whole-document cases. `git diff --check` passed. Gradle verification
was intentionally deferred because the user-owned KNet process remains active on the build-JAR classpath; the
application was not launched, stopped, or restarted.

## Phase 61: Request Tab Divider Removal [COMPLETED]

Started on 2026-08-20 after visual verification of Phase 60 showed that the request tab surface is correctly
inset but the separate, full-width divider below it remains visible across the authoring pane. That divider will
be removed only from `RequestEditorPanel`; the tab surface and spacing already provide the required grouping.
Traffic and response inspector separators will remain unchanged. The desktop application will not be launched.

Completed on 2026-08-20. The standalone `HorizontalDivider` immediately below the request-authoring primary tab
strip was removed along with its now-unused import. The inset tab surface remains the sole visual grouping, while
the URL-bar divider above and all Traffic/response inspector separators remain unchanged. `git diff --check`
passed. Gradle verification was intentionally deferred because the user-owned KNet process remains active on the
build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 62: Stable GraphQL Editor Sessions and Toolbar Actions [COMPLETED]

Started on 2026-08-20 after runtime verification showed the editor toolbar flashing when switching among GraphQL
Query, Variables, and Extensions. The active tab currently changes both text and language on one controlled editor
session: external replacement occurs after composition, language changes reset fold regions, and the debounced fold
analysis temporarily removes Expand All/Collapse All, shifting Prettify. GraphQL will retain one `CodeEditorState`
per logical sub-document so undo, caret, selection, and document identity do not leak across tabs. The shared editor
toolbar will reserve its fold-action slot from configured language capability and disable actions while no fold
regions exist, rather than conditionally removing the slot based on transient asynchronous results. The desktop
application will not be launched.

Completed on 2026-08-20. `GraphQlEditor` now unconditionally retains independent `CodeEditorState` instances for
Query, Variables, and Extensions and presents the active state through the existing single editor call site.
User-originated text is marked before updating the controlling GraphQL model, while genuine external changes such
as request restoration, operation-name synchronization, and Prettify results synchronize only the matching
session. Switching tabs no longer performs an asynchronous full-document replacement, clears another tab's undo
history, or shares its caret and selection.

The editor header now reserves Expand All/Collapse All from header configuration plus the registered language's
folding capability. Fold analysis results only control whether those actions are enabled and use a hand cursor;
they never remove the action container or shift Prettify. GraphQL and JSON both contribute folding providers, so
the toolbar structure remains identical throughout GraphQL sub-tab switches. Pure policy coverage locks supported,
disabled-by-configuration, and unsupported-language cases. Module contracts and the code-editor architecture
guide now record per-document state ownership and stable toolbar rules. `git diff --check` passed. Gradle
verification was intentionally deferred because the user-owned KNet process remains active on the build-JAR
classpath; the application was not launched, stopped, or restarted.

## Phase 63: Extensible Code-Editor Header Actions [COMPLETED]

Started on 2026-08-20 after confirming that the editor session and folding architecture is extensible but the
header still exposes a format-specific `onPrettify` callback. The code-editor API will replace that callback with
an ordered list of strongly identified, declarative header actions plus one generic action dispatcher. Existing
HTTP-panel formatting integrations will contribute Prettify through this contract. Folding will remain an
editor-owned capability. The renderer will use stable action identities and preserve disabled action slots, so
future JSON, GraphQL, XML, gRPC, WebSocket, or other format actions can be added without modifying editor core.
The desktop application will not be launched.

Completed on 2026-08-20. `CodeEditorHeaderConfiguration` now accepts an ordered list of callback-free
`CodeEditorHeaderAction` declarations. Each action reuses the existing validated `EditorCommandId.Custom`
identity, and `CodeEditorActions.onCommand` is the single generic interaction boundary. The toolbar renders
contributions with stable Compose keys, preserves declared disabled actions, rejects duplicate identities, and
remains unaware of format semantics. The dedicated `onPrettify` callback and editor-owned Prettify label were
removed rather than retained as compatibility APIs.

The HTTP panel now owns one namespaced Prettify contribution and routes it to the active request, response, or
GraphQL formatter. Future format actions can add declarations and command handling without modifying code-editor
configuration, action callbacks, or rendering. Folding remains editor-owned and continues to reserve its stable
capability-based slot. Pure tests cover duplicate command identities and namespaced Prettify dispatch. Module
contracts and the architecture guide document the extension boundary. `git diff --check` passed. Gradle
verification was intentionally deferred because the user-owned KNet process remains active on the build-JAR
classpath; the application was not launched, stopped, or restarted.

## Phase 64: Wrapped Read-Only Key-Value Content [COMPLETED]

Started on 2026-08-20 after response-cookie inspection showed long values being ellipsized despite available
vertical space. The shared `KNetReadOnlyKeyValueViewer` already contains an opt-in multiline path, but its default
is single-line and no network-inspection caller enables it. Read-only values will wrap by default and grow their
row naturally, while key labels and table headers remain stable single-line columns and the copy action stays at
the row's top edge. Editable key-value tables will remain single-line. Compact read-only consumers may still opt
out explicitly. The desktop application will not be launched.

Completed on 2026-08-20. `KNetReadOnlyKeyValueViewer` now wraps value content by default and uses the resulting
multi-line measurement to grow each row naturally. Key labels and both column headers remain single-line and
ellipsized, while multiline rows top-align the key, value, and existing copy action. The explicit `wrapValues`
parameter retains a compact single-line opt-out and replaces the less precise `allowMultiLine` name. Because all
request-header, response-header, cookie, parameter, and form-data inspection paths already consume this shared
viewer, they inherit the behavior without feature-specific changes. The editable `KNetKeyValueEditor` remains
single-line. The UI-core module contract records the shared policy. `git diff --check` passed. Gradle verification
was intentionally deferred because the user-owned KNet process remains active on the build-JAR classpath; the
application was not launched, stopped, or restarted.

## Phase 65: Shared Editable-Value Overflow Preview [COMPLETED]

Started on 2026-08-20 after choosing the API Studio URL field's measured-overflow preview for compact editable
key/value rows. The existing hover measurement, stationary-pointer delay, popup placement, and styling are
currently private implementation inside `KNetTextField`; copying that behavior into the key/value editor would
create two divergent interaction paths. UI core will extract one internal overflow-popup host and compose it from
both `KNetTextField` and the editable key/value key/value cells. Rows and stored values remain single-line, and a
popup is composed only when the actual rendered text width exceeds its cell. Read-only wrapped values remain
unchanged. The desktop application will not be launched.

Completed on 2026-08-20. UI core now owns one internal `OverflowTextPopupHost` that measures complete text with
the caller's exact inline style, subtracts caller-declared unavailable horizontal space, waits for stationary
hover, and displays the complete value through the existing bounded non-focusable popup placement. The original
`KNetTextField` now composes this host instead of owning a private duplicate implementation, preserving API Studio
URL and other text-field behavior.

Both editable key and value cells now compose the same host around their existing single-line
`BasicTextField`. The table's appearance, row height, editing callbacks, checkbox/delete controls, and stored
values remain unchanged; only genuinely clipped text receives the full-value preview. Password fields continue
to suppress previews, and Phase 64's read-only wrapping remains independent. Pure coverage locks unmeasured,
exact-fit, and overflowing width decisions. The UI-core module contract records the shared ownership.
`git diff --check` passed. Gradle verification was intentionally deferred because the user-owned KNet process
remains active on the build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 66: Inset API Studio Request Separator [COMPLETED]

Started on 2026-08-20 after the remaining separator above API Studio's primary request tabs was shown extending
past the inset tab surface. The separator is owned by `ApiStudioScreen`, not the reusable HTTP request panel. It
will retain the URL-bar/request-editor boundary while adopting the same shared horizontal spacing token as the
primary tabs. Traffic inspection, response inspection, and the already-removed divider below the tabs will remain
unchanged. The desktop application will not be launched.

Completed on 2026-08-20. The URL-bar separator now uses the shared medium horizontal spacing token already used
by API Studio's primary request-tab surface. The line therefore retains the intended structural separation but
terminates at the same left and right bounds as the tabs instead of reaching the pane edges. The change is local
to `ApiStudioScreen`; Traffic inspection, response inspection, and the reusable HTTP request panel are unchanged.
The API Studio module contract records ownership of this boundary. `git diff --check` passed. Gradle verification
was intentionally deferred because the user-owned KNet process remains active on the build-JAR classpath; the
application was not launched, stopped, or restarted.

## Phase 67: Rounded Shared Tab Container [COMPLETED]

Started on 2026-08-20 after API Studio's inset primary request-tab surface remained square beside rounded inputs,
buttons, and dropdowns. The existing shared `KNetTabRow` will clip its background and scrollable content with the
same small theme shape already used by individual tabs. This keeps feature call sites free of duplicated shaping
and gives all shared tab rows one consistent design-system treatment without changing their sizing, overflow, or
selection behavior. The desktop application will not be launched.

Completed on 2026-08-20. `KNetTabRow` now clips its surface and scrollable children with the design-system small
shape before painting its background. API Studio's primary request tabs therefore receive matching rounded
container corners through the existing shared component, with no feature-specific shape or duplicate wrapper.
Tab height, insets, content-responsive widths, horizontal overflow, and selection behavior are unchanged. The
UI-core module contract records the shared styling policy. `git diff --check` passed. Gradle verification was
intentionally deferred because the user-owned KNet process remains active on the build-JAR classpath; the
application was not launched, stopped, or restarted.

## Phase 68: Visible Shared Tab Corners [COMPLETED]

Started on 2026-08-20 after visual verification showed that the shared 2 dp small shape is effectively
imperceptible on API Studio's wide dark tab surface. `KNetTabRow` will use the design-system medium shape already
used by dropdown surfaces and apply that shape to both clipping and background painting. Tab dimensions, insets,
scrolling, and selection behavior will remain unchanged. The desktop application will not be launched.

Completed on 2026-08-20. The shared tab-row surface now clips with the 4 dp medium theme shape and paints its
background with that same shape, matching KNet dropdown containers and making the outer corners visibly rounded
on wide dark surfaces. The previous 2 dp radius was valid but visually negligible at this scale. No dimensions,
spacing, scrolling, or interaction behavior changed. The UI-core module contract now records the medium-corner
policy. `git diff --check` passed. Gradle verification was intentionally deferred because the user-owned KNet
process remains active on the build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 69: Remove API Studio Top Tab Divider [COMPLETED]

Started on 2026-08-20 after confirming that API Studio still renders an explicit separator between the URL bar
and its rounded primary request-tab surface. That screen-owned divider and its unused import will be removed so
the inset rounded tab container provides the grouping without a competing line. Traffic and response inspector
dividers will remain unchanged. The desktop application will not be launched.

Completed on 2026-08-20. `ApiStudioScreen` no longer renders the horizontal separator after `RequestUrlBar`, and
the now-unused divider import was removed. The rounded, inset primary request-tab surface is now the only visual
grouping between request actions and request content. Traffic, response inspection, and split-pane dividers were
not changed. The obsolete separator ownership entry was removed from the API Studio module contract.
`git diff --check` passed. Gradle verification was intentionally deferred because the user-owned KNet process
remains active on the build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 70: Inset Request Key-Value Editors [COMPLETED]

Started on 2026-08-20 after Params, Headers, and Cookies showed their editable table header and divider extending
to the request-pane edges beneath the inset rounded primary tabs. `RequestEditorPanel` will reuse one local
modifier that applies the existing medium horizontal/vertical spacing and medium clipping shape to those three
key-value editors. The domain-agnostic UI-core editor will remain unchanged so scripting, breakpoint, response,
and body-format layouts keep control of their own placement. The desktop application will not be launched.

Completed on 2026-08-20. `RequestEditorPanel` now builds one request-specific key-value editor modifier from the
shared medium spacing and shape tokens and reuses it for Headers, Params, and Cookies. Their table headers, row
dividers, empty states, and controls now sit within the same inset bounds as the primary request tabs, and the
clipped table surface exposes matching rounded corners. Body, Auth, Scripts, and unrelated UI-core editor callers
retain their previous layout. Static call-site inspection confirmed exactly the three intended branches use the
modifier. The HTTP-panel module contract records this placement policy. `git diff --check` passed. Gradle
verification was intentionally deferred because the user-owned KNet process remains active on the build-JAR
classpath; the application was not launched, stopped, or restarted.

## Phase 71: Content-Responsive Dropdown Width Policy [COMPLETED]

Started on 2026-08-20 after the Auth selector truncated “Inherit auth from parent” even though its measured
content-responsive width should accommodate the label. The shared single-select dropdown will separate stable
anchor width from preferred menu width, derive both from the complete option set, animate width only when that
set changes, and allow the menu to grow beyond the anchor while its popup layout clamps to window constraints.
Anchor and menu labels will reuse the existing overflow-preview host only when their rendered allocation still
clips the complete text. The selected-row chrome will remove its duplicate spacing so measurement and rendering
use the same contract. Searchable and multi-select dropdown behavior will remain unchanged unless using the
existing default popup width. The desktop application will not be launched.

Completed on 2026-08-20. Standard single-select dropdowns now measure their complete option label set with the
exact anchor and menu typography, derive independent anchor and menu width targets, and animate those targets
through the shared reduced-motion-aware duration. Selection changes do not participate in the width target. The
anchor remains bounded by its design maximum and incoming layout constraints; the menu may request the complete
widest-row width and the focusable popup layout clamps it to window constraints while keeping its transparent
dismissal proxy aligned over the real anchor, including when the wider menu shifts away from a window edge.

Both anchor labels and ordinary menu labels now use the existing measured overflow-preview host, which remains
dormant unless the rendered text actually exceeds its allocation. The redundant selected-row spacer was removed,
so the menu chrome rendered beside the checkmark now exactly matches the width calculation and “Inherit auth from
parent” no longer truncates unnecessarily. Searchable, multi-select, and custom-rendered menu content retain their
existing contracts. Pure coverage records independent anchor/menu chrome and menu growth, anchor-flooring, and
window clamping. The UI-core module contract records the policy. `git diff --check` passed. Gradle verification
was intentionally deferred because the user-owned KNet process remains active on the build-JAR classpath; the
application was not launched, stopped, or restarted.

## Phase 72: Dropdown Label-to-Chevron Spacing [COMPLETED]

Started on 2026-08-20 after visual verification showed non-centered dropdown labels sitting directly against the
chevron's independently highlighted region. The standard anchor will apply the existing 8 dp shared content gap
as trailing label padding and include it in its content-responsive width calculation. Centered anchors already
use that token and will remain unchanged. Menu sizing, viewport clamping, and selection behavior will remain
unchanged. The desktop application will not be launched.

Completed on 2026-08-20. Non-centered `KNetDropdownAnchor` labels now retain the shared 8 dp trailing gap before
the chevron region, matching the spacing already used by centered label-and-chevron groups. The anchor width
calculator includes that gap, so adding the visual separation does not steal space from the measured label or
introduce new truncation. Menu width, checkmark spacing, viewport clamping, and selection-stable animation remain
unchanged. The sizing assertion and UI-core module contract were updated. `git diff --check` passed. Gradle
verification was intentionally deferred because the user-owned KNet process remains active on the build-JAR
classpath; the application was not launched, stopped, or restarted.

## Phase 73: Session-Owned Selection Deletion [COMPLETED]

Started on 2026-08-20 after multiline and full-document selections failed to clear with Backspace even though
ordinary active-line deletion worked. The viewport currently gates selection deletion on a presentation-derived
selected-text string before asking the session to mutate, allowing a selection transition and the next key event
to fall through to the focused per-line text field. The editor foundation will add one UI-neutral
`EditorSession.deleteSelection` mutation and a typed `EditorCommand.DeleteSelection`. The editable viewport will
dispatch that operation first for Backspace/Delete and consume the key only when the authoritative live session
actually deleted a selection. Select All will use the same built-in dispatcher rather than a duplicated Compose
range calculation. Tests will cover full multiline, reverse partial, no-selection, command dispatch, caret,
selection clearing, and undo restoration. The desktop application will not be launched.

Completed on 2026-08-20. `EditorSession.deleteSelection()` now owns the complete selection-deletion transaction:
it reads the live directional selection, applies one typed deletion edit, clears selection, places the caret at
the normalized range start, preserves the editor's one-empty-line document invariant, and records the operation
for undo. `EditorCommand.DeleteSelection` exposes that behavior through the existing UI-neutral dispatcher, and
Select All now uses the same dispatcher rather than a Compose-local range calculation.

The editable viewport dispatches selection deletion for both Backspace and Delete and consumes the key only when
the session reports that a non-empty selection was removed. With no selection, the event continues to the focused
line input, preserving normal character and line-boundary deletion. Session and dispatcher coverage locks full-
document clearing, reverse multiline ranges, caret and selection state, undo restoration, and no-selection
fall-through semantics. Module and architecture documentation record the reusable ownership boundary.
`git diff --check` passed. Gradle verification was intentionally deferred because the user-owned KNet process
remains active on the build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 74: Document Selection Input and Multi-Click Ownership [COMPLETED]

Started on 2026-08-20 after repository history and current event-flow inspection confirmed two editing regressions
introduced when the former full-document `BasicTextField` was replaced by virtualized per-line inputs. A custom
viewport double-click can currently establish a word range and then lose it to a native line-field caret callback
later in the same pointer event. Once a viewport range does survive, focus is intentionally withheld from the line
field, but the focusable viewport has no text-input/IME connection; printable input therefore cannot replace a
single-line, multiline, reverse, or whole-document selection.

This phase adds a Compose-only document-selection text-input bridge while retaining `EditorSession` and typed
editor commands as the mutation boundary. Committed keyboard or IME text will dispatch the existing insertion
command, which replaces the session's authoritative range as one undoable edit. Pointer gesture ownership will be
read live during native line callbacks so a same-event double-click cannot publish a competing caret transition.
The virtualized renderer, language SPI, HTTP consumers, and feature modules will remain unchanged. Focused tests
will cover live gesture suppression, committed/composing input policy, word selection persistence, and multiline
replacement semantics. The desktop application will not be launched.

Completed on 2026-08-20. Editable line callbacks now consult live viewport-gesture ownership before publishing a
caret transition, closing the same-pointer-event race that removed double-click word selection. A minimal hidden
Compose text input retains keyboard, dead-key, and IME composition while a document-level selection owns focus;
committed text is forwarded through `EditorCommand.InsertText`, so `EditorSession` replaces the authoritative
range as one undoable operation. The bridge remains focused through the first commit until the visible active line
safely retakes focus, avoiding dropped follow-up characters when the selection endpoint was outside the composed
viewport.

Regression coverage records live gesture suppression, Unicode and multiline committed input, retained IME
composition, empty-input no-op behavior, and reverse multiline replacement with caret, selection, and undo
restoration. Existing gesture tests continue to cover double-click word and triple-click line range calculation.
`git diff --check` passed. Gradle verification was intentionally deferred because the user-owned KNet process
remains active on the build-JAR classpath; the application was not launched, stopped, or restarted.

## Phase 75: Interception Correctness and Scalability Hardening [COMPLETED]

Started on 2026-08-20 after the interception audit found correctness risks in the edit contract, HTTP message
rebuilding, informational-response correlation, disconnect cleanup, response capture ordering, and eager UI body
preparation. This phase will make unchanged forwarding explicitly lossless, replace the nullable cross-phase
resume payload with phase-specific decisions, normalize edited HTTP framing, validate decision phase and edit
bounds at the application boundary, retain request correlation through provisional responses, and release all
request observations when a channel terminates.

The breakpoint drawer will publish a pending interception before potentially expensive body decoding and prepare
only the active payload with bounded retention. Rule evaluation and ordering will remain additive for future
protocol matchers while avoiding transport/UI coupling. Focused tests will cover the new invariants. The desktop
application will not be launched.

Completed on 2026-08-20. The application contract now distinguishes unchanged body ownership from explicit
replacement and exposes phase-specific request/response decisions. It validates phase, body, header count, and
header bytes before resolving a pending event. Rules use persisted deterministic priority, protocol observations
have bounded eviction plus terminal cleanup, and provisional responses retain the request correlation needed by
the final response.

Production forwarding now has one streaming proxy handler. A protocol-neutral selective HTTP aggregator buffers
only transport candidates; messages crossing the edit limit are replayed and continue streaming instead of
failing or imposing an all-traffic memory cost. Live rules are read per request, so existing Wi-Fi clients are not
closed when rule state changes. Edited messages receive deterministic framing, body-forbidden response handling,
custom reason phrases, and safe trailer preservation. Capture completes after downstream acceptance and releases
ownership on premature channel failure. Response correlation tracks every forwarded request head, so mixed
selected/unselected pipelining and provisional responses cannot consume a later exchange's identity. Absolute
proxy targets and tunneled non-default ports retain the same scheme/authority used by forwarding.

The drawer publishes pending metadata immediately, resolves only the active payload off the Compose thread, and
retains at most one resolved payload. An untouched Forward action preserves original wire bytes. Module
responsibility documents were updated. Disabling global interception immediately continues existing pauses
unchanged and closes the admission race for candidates arriving with the toggle. Focused application, proxy,
interceptor, desktop-data, and breakpoint UI tests plus desktop-product compilation pass in an isolated build
directory. The complete `check verifyArchitectureFoundation` gate then passed with 269 actionable tasks. KNet
was not launched, stopped, or restarted.

## Phase 76: Protocol-Aware Breakpoint Rule Drafts [COMPLETED]

Started on 2026-08-20 after captured GraphQL traffic still opened the breakpoint editor as a generic
HTTP/REST rule with no operation criterion. This phase adds a bounded, protocol-neutral suggestion input to
the existing breakpoint extension SPI, lets semantic extensions contribute validated editor criteria in a
deterministic priority order, and introduces an application use case that prepares one immutable rule draft
from canonical captured traffic. GraphQL will reuse its existing parser to select GraphQL and prefill a single
operation name while batched or anonymous requests remain endpoint-scoped. Traffic presentation will pass only
the resulting generic rule and field values to the existing editor. The desktop application will not be launched.

Completed on 2026-08-20. The breakpoint protocol SPI now accepts one bounded captured-rule suggestion input
and validates extension output through the same compiled criteria contract used by live matching. Suggestions
are evaluated by deterministic semantic priority; HTTP remains the safe application fallback. The new
application use case loads no more than the existing one-mebibyte traffic preview, supports not-yet-durable
pending candidates under the same bound, removes volatile query/fragment data from the endpoint pattern, and
returns one canonical rule plus generic editor values.

GraphQL reuses its existing document parser for both live observations and captured-rule suggestions. A single
named operation preselects GraphQL and fills `Operation Name`; anonymous, batched, body-incomplete, or endpoint-
hint-only GraphQL remains GraphQL with an empty operation criterion. Traffic performs preparation off the UI
thread, opens the dialog only when the immutable draft is ready, and passes the values through the desktop
workspace without importing the GraphQL engine. Focused tests cover different operation names on the identical
`/graphql` endpoint, batch fallback, semantic suggestion transport defaults, HTTP fallback, and Traffic state
wiring. Application/protocol checks, Traffic JVM tests, desktop-product compilation, module documentation,
module boundaries, UI runtime isolation, Kotlin-first source verification, composition ownership, and the
complete architecture-foundation gate all pass. KNet was not launched, stopped, or restarted.

## Phase 77: Unified Semantic Request Method Presentation [COMPLETED]

Started on 2026-08-20 after the live-interception queue and Traffic method column continued to render the HTTP
transport verb (`POST`) for GraphQL requests even though API Studio already exposed a semantic `GQL` identity.
This phase will generalize the existing request-descriptor strategy input so authored, pending, and captured
requests use one ordered descriptor pipeline. Traffic rows will retain the real HTTP method for filtering and
transport behavior while rendering a separate semantic method label. Persisted semantic annotation kinds will
be observed in one bounded batch rather than rereading request bodies for every visible row, and pending
breakpoints will use bounded body previews plus the matched rule's protocol identity. New protocol formats will
therefore add a descriptor strategy and semantic inspector/extension without changing either UI renderer. The
desktop application will not be launched.

Completed on 2026-08-20. The request descriptor contract now lives in the neutral `domain.request` boundary and
accepts protocol-neutral request metadata, an owned bounded body preview, and an optional open semantic-kind hint.
API Studio, pending breakpoint cards, and Traffic rows all resolve through the same ordered descriptor strategies.
The canonical HTTP method remains unchanged for transport behavior and method filters, while `displayMethod` renders
the semantic badge (`GQL` for GraphQL today). Captured semantic annotations are observed in one bounded Room query,
and pending breakpoint descriptors are resolved asynchronously so neither list waits for protocol recognition. The
desktop composition root owns the descriptor multibindings, so another format adds a prioritized strategy and its
semantic inspector/extension without changing the Traffic table or intercept queue. Domain, formatter, Traffic,
breakpoint-manager, data-desktop, API Studio, application, product compilation, and all architecture-foundation gates
pass. KNet was not launched, stopped, or restarted.

## Phase 78: Overflow-Aware Traffic and Dropdown Scrollbars [COMPLETED]

Started on 2026-08-20 to make scroll position and overflow discoverable in the Traffic table and every shared KNet
dropdown variant. This phase adds one theme-aware vertical scrollbar primitive in `:ui:core`, renders it only when
the attached scroll state can actually move, and reuses it for single-select, multi-select, searchable dropdowns,
and the virtualized Traffic table. Scrollbars overlay the trailing edge without changing table columns, popup width,
or list ownership. The desktop application will not be launched.

Completed on 2026-08-20. `:ui:core` now owns one theme-aware `KNetVerticalScrollbar` with adapters for finite
`ScrollState` and virtualized `LazyListState` content. Both adapters derive visibility from measured scrollability,
so no scrollbar is composed when content fits. Single-select, multi-select, and searchable KNet dropdowns reuse the
primitive at their popup trailing edge, and the Traffic table overlays the same primitive on its existing lazy list.
Shared UI tests cover the overflow visibility rules; `:ui:core:jvmTest`, `:ui:desktop:traffic:jvmTest`, Traffic
compilation, module boundaries, module documentation, UI runtime isolation, composition ownership, Kotlin-first
sources, and the complete architecture-foundation gate pass. KNet was not launched, stopped, or restarted.

## Phase 79: Single-Click Dropdown Handoff [COMPLETED]

Started on 2026-08-20 after focus-owning dropdown popups required one click to dismiss the active menu and a second
click to open a neighboring dropdown. This phase replaces per-popup pointer ownership with one composition-scoped
dropdown expansion coordinator. Dropdown popups will retain keyboard and outside-click dismissal without stealing
focus from another anchor; an anchor click will atomically close the previous owner and open the new owner. The same
coordinator will cover single-select, multi-select, and searchable KNet dropdowns, enforce one expanded dropdown at a
time, and preserve one-click closing on the currently active anchor. The desktop application will not be launched.

Completed on 2026-08-20. `KNetTheme` now provides one composition-scoped `DropdownExpansionCoordinator`, and each
single-select, multi-select, or searchable dropdown owns a disposable expansion token through the shared
`DropdownExpansionState`. Opening a token atomically closes the previous owner; toggling the active token closes it.
Dropdown popups are non-focus-stealing, allowing the same native pointer event to reach a neighboring anchor. Popup
outside dismissal defers only its identity-checked coordinator release until the next frame, preventing stale
dismissal from closing a newly opened owner while preserving the existing one-click active-anchor close behavior.
The obsolete focusable popup anchor proxy and its custom layout were removed. Shared UI tests cover ownership
handoff, active-owner toggle, and stale-release isolation; all dropdown-consuming desktop modules compile,
`:ui:core:jvmTest`, product compilation, and the complete architecture-foundation gate pass. KNet was not launched,
stopped, or restarted.

## Phase 80: Active Dropdown Header Click-Through Guard [COMPLETED]

Started on 2026-08-20 after the non-focus-stealing popup correctly enabled one-click handoff but exposed a desktop
pointer timing edge case on the active header: outside dismissal occurs on press, while the underlying anchor click
arrives on release, after the one-frame ownership grace period, and reopens the same dropdown. This phase moves the
guard into `DropdownExpansionCoordinator` as an identity- and monotonic-time-based click-through dismissal marker.
The next toggle from the dismissed owner will be consumed as the close action, while a different owner can still open
immediately. All dropdown variants will use coordinator toggling for pointer activation. The desktop application will
not be launched.

Completed on 2026-08-20. Popup dismissal now records an identity-scoped monotonic marker for 500 ms in the shared
`DropdownExpansionCoordinator`. The matching owner's next pointer toggle consumes that marker and remains closed;
a different owner clears the marker and opens immediately. `DropdownExpansionState` no longer relies on a one-frame
coroutine delay, and searchable arrow activation now uses the same coordinator toggle as the standard and
multi-select anchors. Regression tests cover same-owner press/release suppression, different-owner immediate handoff,
active-owner closing, and stale-owner isolation. `:ui:core:jvmTest`, all product UI compilation, product compilation,
and the complete architecture-foundation gate pass. KNet was not launched, stopped, or restarted.

## Phase 81: Settings Persistence, Runtime, and Responsive UI Hardening [COMPLETED]

Started on 2026-08-20 after the Settings audit found that application preferences and workspace layout share one
whole-snapshot persistence contract. Independent writers can therefore overwrite unrelated fields, proxy-port edits
can restart the active listener for intermediate keystrokes, and persistence/runtime failures can be displayed as a
successful save. This phase separates application settings from workspace layout ownership, introduces atomic
preference updates, and moves API-client and breakpoint runtime synchronization out of the persistence mapper.

The Settings presentation will gain validated committed inputs, typed feedback, cancellation-safe certificate
operations, narrow-window category navigation, responsive rows, shared semantic components, and accurate capability
copy. Persisted settings without a runtime consumer will be disabled until the corresponding body-retention policy
exists. Dead settings search state and the unused legacy workspace-preferences data source will be removed. Focused
tests will cover atomic updates, invalid input, failed persistence, concurrent actions, runtime propagation, and
responsive state behavior. The desktop application will not be launched.

Completed on 2026-08-21. Process-level preferences now use validated `ApplicationSettings`, `ProxyPort`, and Kotlin
`Duration` values behind a dedicated atomic repository; `WorkspaceLayoutSettings` again contains only presentation
state and also updates atomically. The DataStore adapters own disjoint key sets and have no runtime collaborators.
One desktop lifecycle synchronizer applies distinct API Studio and breakpoint timeout changes, while startup policy,
Traffic, Connectivity, Workspace, and API Studio consume the focused settings/layout use cases they require.

Settings numeric fields now remain drafts until an explicit valid commit, persistence errors no longer appear as
success, toggles revert after failure, reset requires confirmation, and certificate trust work is guarded and
cancellation-safe with typed manual-action details. Dead search state and the obsolete map-based workspace datasource
were removed. The body-retention limit and theme control are visibly disabled future capabilities instead of active
settings without consumers. Shared semantic components, narrow-window category tabs, responsive setting rows,
per-category scrolling, and typed footer notices preserve all existing information without engine coordination in
Compose.

Focused domain, Settings, API Studio, Connectivity, Traffic, persistence-isolation, and runtime-propagation tests
pass. Product compilation and the architecture-foundation gate pass. KNet was not launched, stopped, or restarted.

## Phase 82: Settings Scripting Dropdown Simplification [COMPLETED]

Started on 2026-08-21. The scripting-language setting has a closed two-item value set, so search provides no value
and makes the control behave like editable input. This phase replaces only that control with the shared non-searchable
typed KNet dropdown while preserving its state, disabled-saving behavior, and styling. KNet will not be launched.

Completed on 2026-08-21. Appearance Settings now uses the shared typed `KNetDropdown` for JavaScript and Kotlin;
no search field or editable-query behavior remains. Settings and desktop-product compilation plus `git diff --check`
pass. KNet was not launched.

## Phase 83: Proxy-Only Traffic Authority [COMPLETED]

Started on 2026-08-21 after clarifying that Traffic must contain only exchanges that actually traverse the active
KNet proxy capture pipeline. Direct API Studio execution while the proxy is stopped must continue to return its
response in API Studio but must not synthesize a capture session, canonical exchange, Room row, or body object.
This phase removes the direct-recording workflow, its unused application contracts, desktop direct-session lifecycle,
and associated tests/bindings. Proxy capture, paused-forwarding semantics, breakpoints, canonical persistence, and
Traffic paging remain unchanged. KNet will not be launched.

Completed on 2026-08-21. API Studio execution now owns only request execution, optional scripting, and response
formatting. The synthetic `TrafficRecordPort`, direct-record command/payload models, recording use case, command
factory, Koin bindings, and desktop direct-session lifecycle were removed. `DesktopProxyRuntimeAdapter` now exposes
only proxy runtime and capture-session control, while `StreamingProxyCaptureSession` accepts exchanges solely from
admitted proxy connections. Consequently, a direct API Studio request still returns normally but creates no capture
session, canonical exchange, Room row, or body object. When API Studio is routed through the running proxy, the
existing proxy callbacks remain the single capture source; paused capture continues forwarding without recording.

Direct-recording tests were removed or converted to production streaming-capture fixtures so tests cannot normalize
an API that production no longer supports. Focused application, data-desktop, API Studio, and desktop composition
verification, `verifyArchitectureFoundation`, and `git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 84: Scoped API Studio Local-Proxy TLS Trust [COMPLETED]

Started on 2026-08-21 after real API Studio proxy routing exposed that the strict JVM HTTP client trusts only
platform roots and therefore rejects KNet's dynamically generated downstream certificates. This phase will add an
explicit DER certificate input to the reusable HTTP client, compose platform roots with that one certificate only
for proxy-configured clients, and inject the active process-owned KNet Root CA from the desktop composition root.
Direct HTTP clients and the proxy's independent upstream TLS verification remain strict and unchanged. The HTTP
module will not read certificate files or depend on `:engine:certificate`, and trust-all mode will not be used as a
workaround. Focused certificate/trust tests, HTTP tests, desktop compilation, and architecture checks will run
without launching KNet.

Completed on 2026-08-21. `:core:http` now accepts a typed, defensively copied DER trust input and applies it
only when the client is configured to use the local proxy. On JVM, strict proxy clients compose the platform
trust manager with an isolated trust manager containing the supplied KNet Root CA; direct clients continue to
use platform trust only. The DER input is validated as a current, self-signed CA certificate and invalid input
fails closed. Desktop composition injects the active process-owned Root CA through
`CertificateRuntimeRepository.rootCertificateDer()` without adding certificate-file knowledge or an
`:engine:certificate` dependency to `:core:http`. Proxy-to-origin TLS verification remains independent and
strict. Deterministic trust-chain regression tests cover proxy-scoped acceptance, direct-client rejection,
invalid DER rejection, and defensive memory ownership. `:core:http:jvmTest`, desktop compilation and tests,
`verifyArchitectureFoundation`, and `git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 85: Traffic Filter Search Hierarchy [COMPLETED]

Started on 2026-08-21 to move the existing traffic search field from the runtime-control toolbar into the traffic
filter bar, immediately before the protocol count pills. Search state and filtering remain owned by the existing
traffic state/view-model pipeline; this phase changes only composable responsibility and layout hierarchy. The
search field will participate in the filter bar's constrained-width horizontal scrolling, while capture controls,
runtime status, clear, and auto-scroll remain in the top toolbar. Focused traffic compilation/tests, architecture
checks, and `git diff --check` will run without launching KNet.

Completed on 2026-08-21. `TrafficFilterBar` now owns the existing search presentation and renders it before a
visual divider and the `All`, `HTTP`, `HTTPS`, and `HTTP/2` count pills. Search continues to dispatch the same
typed `TrafficIntent.Search` through `TrafficViewModel`; no filtering or persistence behavior was duplicated.
The field uses the shared `KNetSearchField`, has a stable 240 dp width, and participates in the existing
horizontally scrollable filter group when the window is constrained. `TrafficToolbar` is again limited to
capture/runtime controls, clear, and auto-scroll. The traffic module documentation records this ownership.
`:ui:desktop:traffic:jvmTest`, desktop compilation and tests, `verifyArchitectureFoundation`, and
`git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 86: Wi-Fi Setup Instruction Wrapping [COMPLETED]

Started on 2026-08-21 after the Wi-Fi setup drawer's QR explanation was observed truncating most of its content
with an ellipsis. The explanatory prose will wrap inside its existing weighted column while the QR code,
endpoint, URL, and copy action retain their current layout. Focused connectivity compilation/tests and
`git diff --check` will run without launching KNet.

Completed on 2026-08-21. The QR explanation now uses Compose's natural wrapping inside the existing weighted
content column instead of forcing one line with `TextOverflow.Ellipsis`. The surrounding QR code, endpoint,
selectable setup URL, and copy action are unchanged. The connectivity module documentation records wrapping
setup guidance. `:ui:desktop:connectivity:jvmTest`, desktop compilation, `verifyArchitectureFoundation`, and
`git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 87: Wi-Fi Drawer Close Interaction [COMPLETED]

Started on 2026-08-21 to align the Wi-Fi setup drawer's close action with the shared desktop interaction model.
The plain Material icon button will be replaced by the reusable KNet icon button so the existing close intent
gains theme-aware hover feedback, keyboard focus treatment, button semantics, and a hand cursor. Focused
connectivity compilation/tests and `git diff --check` will run without launching KNet.

Completed on 2026-08-21. The drawer header now uses `KNetIconButton` for its close action, preserving the same
intent while adding the shared theme-aware hover surface, hand cursor, keyboard focus ring, accessibility target,
and button semantics. Connectivity tests, desktop compilation, and `git diff --check` pass. KNet was not
launched, stopped, or restarted.

## Phase 88: Connect Device Screen Message Banner Removal [COMPLETED]

Started on 2026-08-21 after the intended target was clarified as the bottom `MessageBanner` rendered by
`ConnectDeviceScreen`. The screen-level banner and its transient success-message model will be removed. Existing
card/runtime state will continue to communicate success, while operation failures will be retained as typed error
state and shown inline by the Wi-Fi card/setup drawer rather than silently discarded. The drawer's local-network
guidance remains unchanged. Focused connectivity compilation/tests, architecture checks, and `git diff --check`
will run without launching KNet.

Completed on 2026-08-21. `ConnectDeviceScreen` no longer renders the bottom `MessageBanner`, and the obsolete
message tone/value models plus dismiss intent were removed. Successful startup is communicated by the existing
proxy/Wi-Fi runtime projection on the setup card. Operation failures remain typed as `failureCode` and are shown
inline by both the card and setup drawer, with regression coverage for failed proxy startup. The drawer's
local-network guidance remains intact. Connectivity tests, desktop compilation, `verifyArchitectureFoundation`,
and `git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 89: Wi-Fi Setup Copy Action Spacing [COMPLETED]

Started on 2026-08-21 to add explicit visual separation between the copy icon and `Copy setup URL` label without
changing the shared button layout or other button call sites. The current platform instructions will be assessed
separately for first-time-user clarity. Focused connectivity compilation/tests and `git diff --check` will run
without launching KNet.

Completed on 2026-08-21. The copy action now places an explicit 6 dp spacer between its icon and label at the
feature call site, avoiding behavioral or visual changes to other shared `KNetButton` consumers. Connectivity
tests, desktop compilation, and `git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 90: Self-Contained Wi-Fi Setup Guidance [COMPLETED]

Started on 2026-08-21 to make the Wi-Fi setup drawer understandable without external documentation. The change
will remain isolated to private composables in the desktop connectivity feature: a prerequisite checklist,
platform-specific certificate and manual-proxy instructions, a verification step, and a concise certificate
compatibility note. Shared drawers, banners, and other connectivity mechanisms will remain unchanged. Focused
connectivity tests, desktop compilation, and `git diff --check` will run without launching KNet.

Completed on 2026-08-21. The active Wi-Fi drawer now explains the complete setup path in place: same-network and
proxy-running prerequisites, explicit Android and Apple certificate installation, manual proxy fields using the
live endpoint, and a browser-based verification step. It also explains that user-CA rejection or certificate
pinning can prevent individual apps from being inspected even when browser capture works. Long platform steps
wrap instead of truncating. The new panels and their copy are private to `WifiProxySetupDrawer`; no shared drawer,
banner, connectivity core, or other setup mechanism changed. Connectivity tests and desktop compilation pass.
KNet was not launched, stopped, or restarted.

## Phase 91: Wi-Fi Instruction Baseline Alignment [COMPLETED]

Started on 2026-08-21 after the differently styled instruction number and body text were observed sitting at
slightly different vertical positions. The two texts will align by their first typographic baseline inside the
feature-private platform step row, preserving multiline wrapping and leaving shared list components unchanged.
Focused connectivity tests, desktop compilation, and `git diff --check` will run without launching KNet.

Completed on 2026-08-21. Each step number and the first line of its wrapping instruction now use Compose first-
baseline alignment, eliminating the vertical offset caused by their different typography styles while preserving
natural multiline layout. The change is private to the Wi-Fi platform-step rows. Connectivity tests and desktop
compilation pass. KNet was not launched, stopped, or restarted.

## Phase 92: Wi-Fi Listener Restart Recovery [COMPLETED]

Started on 2026-08-21 after an IntelliJ rerun exposed a transient handover conflict between the terminated KNet
process and the new process's LAN proxy/setup listeners. This phase keeps the loopback proxy engine unchanged
and strengthens only the connectivity boundary: typed activation failures, an observable recovery state, safe
LAN listener rebinding, bounded fast retry with lifecycle cancellation, setup-portal fallback, transactional
resource publication, and precise UI messaging. Regression tests will cover transient release, persistent
conflict, alternate setup port selection, rapid lifecycle restart, and stop/close during recovery. Focused module
tests, desktop compilation, architecture verification, and `git diff --check` will run without launching KNet.

Completed on 2026-08-21. Wi-Fi listener startup now publishes a typed `Recovering` state for transient bind
ownership, attempts bounded fast recovery at 100/250/500/1000/2000 ms, then keeps a precise typed failure visible
while slower background recovery remains active. Recovery generations are cancelled by proxy stop, network
replacement, and runtime close, preventing stale listeners from publishing after lifecycle changes. The LAN
gateway enables safe address reuse for TCP teardown handover without enabling shared-port ownership. Setup-page
startup tries an ordered, validated port list and publishes the actual fallback URL while the phone proxy endpoint
stays stable. Gateway and portal publication is transactional and rolls back partial ownership on failure.

The reusable connectivity adapter remains independent from the logging backend: typed failure plus the original
platform exception are delivered to product-owned diagnostic callbacks, and the desktop composition root routes
them to `KNetLogger`. The Connect Device card/drawer distinguish active recovery from terminal attention and
identify the exact failing listener and endpoint without parsing error strings. Regression coverage now verifies
transient release, persistent ownership, setup-port fallback, ordinary proxy stop/restart, proxy stop during
recovery, runtime close during recovery, and typed-model validation. `:core:connectivity:jvmTest`,
`:connectivity:desktop:jvmTest` (nine Wi-Fi backend tests), `:ui:desktop:connectivity:jvmTest`,
`:products:desktop:test`, desktop product compilation, `verifyArchitectureFoundation`, and `git diff --check`
pass. KNet was not launched, stopped, or restarted by this phase.

## Phase 93: Resource-Backed HTML Templates [COMPLETED]

Started on 2026-08-21 after the desktop composition root was found embedding its setup-portal HTML document in
a Kotlin lambda. This phase audits all production source sets for inline HTML documents, moves runtime templates
into the owning module's `src/jvmMain/resources/templates` directory, and loads them through focused,
resource-backed Kotlin components with missing/empty-resource validation. The existing resource-backed Wi-Fi
setup portal remains unchanged. Test-only HTML parser fixtures are classified separately because they are input
data rather than shipped page templates. Focused product and HTTP-panel tests, product compilation,
`verifyArchitectureFoundation`, a production inline-HTML scan, and `git diff --check` will run without launching
KNet.

Completed on 2026-08-21. The repository audit found two inline HTML documents in production Kotlin: the desktop
composition root's dedicated setup-portal index and the HTTP panel's default HTML response-editor document. Both
now live under the owning module's `src/jvmMain/resources/templates` directory and are loaded through focused,
lazy resource components that fail clearly when a required resource is missing or empty. Product composition now
injects the setup page through the existing `SetupPortalContent.renderIndex` contract, and the response body model
references its module-owned packaged template. The already resource-backed Wi-Fi setup portal remains unchanged.

The follow-up production scan finds zero inline HTML documents. Seven short HTML values remain only in JVM test
sources as formatter/detection inputs; MIME constants, `text/html` response headers, and formatter signature
tokens are not document templates and remain in Kotlin where they belong. Module responsibility documents now
record ownership of the new resources. Focused resource tests, `:products:desktop:test`,
`:ui:desktop:httpPanel:jvmTest`, desktop product compilation, `verifyArchitectureFoundation`, and
`git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 94: Protocol-Aware Traffic Host Display [COMPLETED]

Started on 2026-08-21 to remove redundant protocol-default ports from the Traffic table's `Host` presentation.
HTTP `:80` and HTTPS `:443` will be hidden, while non-default ports remain visible. Canonical authority, routing,
persistence, full-URL construction, inspection, and export remain unchanged. Focused Traffic presentation tests,
module tests, desktop compilation, architecture verification, and `git diff --check` will run without launching
KNet.

Completed on 2026-08-21. The Traffic table now derives a dedicated host label from the typed `HttpScheme`: HTTP
`:80` and HTTPS `:443` are omitted, while non-default and scheme-mismatched ports remain visible. The underlying
row authority remains unchanged, so search, full URLs, inspection, export, persistence, and proxy routing retain
the resolved port. Canonical IPv6 authorities are bracketed before presentation/full-URL construction, and the
compact label safely removes only a matching default port. Tests cover both defaults, non-default ports,
scheme mismatches, and bracketed IPv6. `:ui:desktop:traffic:jvmTest`, desktop product compilation,
`verifyArchitectureFoundation`, and `git diff --check` pass. KNet was not launched, stopped, or restarted.

## Phase 95: Stable Traffic Pagination Identity [COMPLETED]

Started on 2026-08-21 after a 200-row first page was observed renumbering its newest row to 625 and jumping to
the top when older pages loaded. This phase adds exact filtered totals and durable capture-order metadata at the
storage/application paging boundary, separates loaded and available counts in Traffic state, keeps row numbers
stable across pagination and filtering, and makes auto-scroll react only to a genuinely new newest transaction.
Regression coverage will reproduce the multi-page numbering and load-older viewport trigger. Storage, data,
application, Traffic, desktop compilation, architecture verification, and `git diff --check` will run without
launching KNet.

Completed on 2026-08-21. Canonical exchange rows now receive an immutable SQLite-generated capture sequence,
and `ExchangeId` remains uniquely indexed for lifecycle updates and cross-feature identity. Room schema v19
uses that sequence for newest/oldest keyset queries and adds an exact filtered-count query. The application
page contract wraps the existing shared `HttpExchangeSnapshot` with typed capture-order metadata and carries
the exact first-page total through its opaque continuation cursor, so API Studio, breakpoints, inspectors, and
Traffic continue sharing the same request/response model rather than copying it.

Traffic now stores loaded and available counts separately, maps the durable sequence directly into each row,
and never derives numbering from the current list size. A provisional breakpoint row receives only a temporary
next number until its canonical row arrives. Page/filter merges sort by durable sequence, and the footer reports
`loaded of total` while more matching rows remain. Auto-scroll is no longer keyed to list size: older-page loads
and bounded-window eviction do not jump to the top, while a genuinely newer capture or explicit auto-scroll
enablement still does.

Regression coverage verifies a 625-record history remains numbered 625 through 1 after all four pages load,
exact totals survive continuation cursors, SQLite sequences remain stable, and older-page viewport changes do
not request auto-scroll. The affected application, storage, data, and Traffic suites pass; the 100,000-row
filtered-query baseline remains within its declared limit. Desktop product compilation and the full
`check verifyArchitectureFoundation` gate pass with 270 actionable tasks. `git diff --check` passes, and KNet
was not launched, stopped, or restarted.

## Phase 96: Local Protocol Testing Lab [COMPLETED]

Started on 2026-08-21 to replace the shallow and partially duplicated `:testingServer` routes with one
deterministic local protocol lab. The existing WebFlux application remains the launcher, but responsibilities
will be grouped by protocol rather than one handler per HTTP verb. The lab will expose a versioned discovery
manifest, HTTP diagnostics and representative payloads, SSE, raw WebSocket echo, GraphQL HTTP/subscription
operations, HTTP/2 clear-text negotiation, and a native grpc-java listener for unary and streaming RPCs.
Unsupported transports such as HTTP/3 and WebTransport will not be represented by fake WebFlux endpoints.

The duplicate authentication implementation and obsolete `/api` route surface will be removed because KNet is
still in development and no compatibility contract is required. Module and usage documentation plus real
WebFlux, GraphQL, WebSocket, and gRPC integration tests will define the supported fixture contract. Verification
will compile and test `:testingServer` without launching the KNet desktop product.

Completed on 2026-08-21. The duplicated handler/router tree and obsolete `/api` surface were removed and replaced
with a versioned `/lab/v1` protocol contract organized by capability. Spring WebFlux now provides cohesive HTTP,
payload, streaming, and raw WebSocket fixtures; Spring GraphQL provides named queries, mutations, and real
WebSocket subscriptions; a lifecycle-managed grpc-java listener provides unary, server-streaming,
client-streaming, bidirectional, health, reflection, typed-status, and trailer scenarios. XML, SOAP, GraphQL,
Protobuf, and the browser dashboard are resource- or schema-backed rather than embedded Kotlin strings.

The discovery manifest distinguishes executable capabilities from `PLANNED` gRPC-Web, HTTP/3, and WebTransport
work, so unsupported transports are not simulated or misrepresented. `testingServer/MODULE.md` documents module
ownership and dependency direction, while `docs/testing_server_protocol_lab.md` is the endpoint and extension
guide for desktop, API Studio, proxy, and phone testing.

The real-listener integration suite passes nine scenarios covering HTTP metadata, H2C negotiation, NDJSON, SSE,
named GraphQL HTTP operations, GraphQL subscriptions, raw WebSocket, all native gRPC cardinalities, typed gRPC
failure status, and trailers. `:testingServer:test`, `:testingServer:bootJar`, `verifyArchitectureFoundation`, and
`git diff --check` pass. The KNet desktop application was not launched.

## Phase 97: Resizable Traffic Table Columns [COMPLETED]

Started on 2026-08-21 to replace Traffic's duplicated hardcoded header/row widths with one typed column-layout
state. Header separators will provide constrained drag resizing, resize cursors, per-column reset, synchronized
header/row horizontal overflow, and persistence only after a gesture completes. `:ui:core` will own only the
reusable resize handle while `:ui:desktop:traffic` retains its column identities, defaults, constraints, and
layout policy. Width persistence will use the existing workspace preference use cases rather than writing to
DataStore from Compose or the ViewModel.

Completed on 2026-08-21. Traffic headers and virtualized rows now resolve one typed
`TrafficTableColumnWidths` snapshot, so column edges cannot drift between the two render paths. Path remains in
automatic fill mode until explicitly resized. Practical per-column bounds prevent unusable widths; once the
resolved table exceeds its viewport, header and rows share one horizontal position and the existing UI-core
horizontal scrollbar appears. The reusable UI-core separator provides a wide drag target, horizontal-resize
cursor, hover/drag feedback, and double-click reset without knowing Traffic column identities.

Drag updates are immediate in ViewModel presentation state, while the existing workspace update use case writes
DataStore only after the gesture finishes. A separator double-click persists one-column reset, and the Columns
menu exposes a full-width reset command. An absent Path key is preserved as automatic-fill state across restart;
invalid persisted widths fall back at the adapter boundary. No Compose or DataStore type crosses the domain
contract.

Regression coverage verifies default Path fill, explicit-width overflow, column-specific min/max constraints,
individual reset, full reset, commit-only persistence, DataStore round-trip, and invalid domain values.
`:core:domain:jvmTest`, `:data:desktop:jvmTest`, `:ui:desktop:traffic:jvmTest`, desktop product compilation, and
`verifyArchitectureFoundation` pass. KNet was not launched, stopped, or restarted.

## Phase 98: Traffic Column Separator Contrast [COMPLETED]

Started on 2026-08-21 to improve the reusable table resize separator's visibility without changing table layout.
The idle indicator will use a stronger theme-derived neutral color, while hover and drag use the accent color and
slightly greater visual thickness. The existing eight-density-independent-pixel interaction target and caller-owned
resize behavior remain unchanged. UI-core and Traffic compilation plus architecture verification will run without
launching KNet.

Completed on 2026-08-21. The resize separator now uses the theme's muted-text color at stronger opacity while
idle, making it distinguishable from passive panel borders in both palettes. Hover and active drag states use the
accent color and a two-density-independent-pixel indicator; the indicator remains centered inside the unchanged
eight-density-independent-pixel interaction target, so table measurements and column widths do not move.
`:ui:core:compileKotlinJvm`, `:ui:desktop:traffic:compileKotlinJvm`, and `verifyArchitectureFoundation` pass.
KNet was not launched.

## Phase 100: Traffic Column Content Insets [COMPLETED]

Started on 2026-08-21 to add breathing room between the centered resize tick and adjacent Traffic header text.
One design-token-derived asymmetric cell inset will be shared by header labels and row values so alignment remains
exact. Column widths, separator geometry, hit targets, scrolling, and persistence will remain unchanged. Traffic
compilation and architecture verification will run without launching KNet.

Completed on 2026-08-21. Every Traffic header label and corresponding row value now uses the same asymmetric
design-system spacing: 4 dp before content and 12 dp after it. The larger trailing inset keeps text away from the
resize tick, while the smaller leading inset prevents the next column from feeling detached. Insets are applied
inside the existing fixed column widths, so separator positions, drag calculations, persisted widths, synchronized
scrolling, and header-to-row alignment remain unchanged. Traffic and desktop product compilation plus
`verifyArchitectureFoundation` pass. KNet was not launched.

## Phase 101: Last Traffic Column Boundary Treatment [COMPLETED]

Started on 2026-08-21 to remove the redundant idle divider after the final visible Traffic column without
removing that column's resize capability. The reusable resize handle will gain an explicit idle-visibility option;
Traffic will disable only the final visible handle's idle indicator while preserving its full hit target, resize
cursor, hover/drag accent treatment, double-click reset, and persisted sizing. Interior boundaries and other
consumers remain unchanged. UI-core and Traffic compilation plus architecture verification will run without
launching KNet.

Completed on 2026-08-21. Traffic derives the terminal boundary from its current visible-column list and disables
only that handle's neutral idle indicator. The reusable handle keeps its existing eight-density-independent-pixel
hit target and now reveals the same animated accent tick on hover or drag, retaining last-column resizing and
double-click reset. All interior boundaries remain visible at rest, and optional-column visibility changes
automatically move the terminal treatment to the new last column. UI-core, Traffic, and desktop product
compilation plus `verifyArchitectureFoundation` pass. KNet was not launched.

## Phase 102: Qualified HTTP/1.0 Proxy Support [COMPLETED]

Started on 2026-08-21 to qualify HTTP/1.0 as a real proxy capability rather than relying on incidental Netty codec
compatibility. The work remains localized to `:engine:proxy`: version-aware generated responses, downstream
persistence rules, safe HTTP/1.1-to-HTTP/1.0 response framing, version-specific hop-by-hop header normalization,
and deterministic failure behavior. Real socket-level integration coverage will exercise absolute-form requests
without `Host`, content-length uploads, default close, explicit keep-alive, chunked upstream translation, HTTPS
`CONNECT`, canonical capture identity, and generated errors. Shared traffic models, Room schema, application use
cases, inspectors, breakpoints, connectivity mechanisms, and UI contracts remain unchanged. The runtime capability
catalog and module documentation will be updated only after the qualification suite passes. KNet will not be
launched.

Completed on 2026-08-21. `:engine:proxy` now derives one downstream HTTP/1 policy at request admission and uses
it consistently for origin forwarding, generated errors, CONNECT establishment, response framing, connection
reuse, capture, and queued-request ownership. HTTP/1.0 defaults to close, supports explicit `Connection` and
legacy `Proxy-Connection` keep-alive, removes proxy-only headers before forwarding, and rejects unsupported
transfer-encoded HTTP/1.0 request bodies deterministically. Absolute-form requests remain routable without a
`Host` field while KNet supplies the resolved authority to the origin.

Origin responses are translated without buffering ordinary streams: HTTP/1.1 chunk markers and trailers are
removed for HTTP/1.0, self-delimiting responses may retain explicit keep-alive, and otherwise EOF provides the
message boundary. Complete aggregated responses receive a content length when safe. KNet-generated 400, 429,
502, and CONNECT responses use the downstream request version, and terminal close decisions release rather than
drain already-decoded requests.

Focused semantics and real-listener tests qualify absolute-form GET, content-length POST, default close,
explicit and legacy keep-alive, chunked translation, trailer removal, canonical HTTP/1.0 capture metadata,
generated failures, and a real CONNECT plus TLS handshake and inner HTTPS request through KNet. The desktop
runtime capability catalog now truthfully advertises qualified HTTP/1.0 and HTTP/1.1 support, and
`:engine:proxy/MODULE.md` records the ownership boundary. The proxy module's unused testing-server and WebFlux
test dependencies were removed so its qualification classpath remains focused and independently resolvable.
KNet was not launched, stopped, or restarted.

## Phase 99: Refined Traffic Resize Affordance [COMPLETED]

Started on 2026-08-21 after the stronger full-height header separators proved visually too similar to a rigid
spreadsheet grid. The full-height interaction target will remain, but its visible indicator will become a short,
centered, rounded tick with restrained idle contrast and accent expansion during hover or drag. UI-core and
Traffic compilation plus architecture verification will run without launching KNet.

Completed on 2026-08-21. The visible separator is now a centered, rounded 1-by-14 dp neutral tick rather than a
full-height rule. Hover or drag animates it to a 2-by-22 dp accent tick using the design system's fast motion and
reduced-motion policy. Its surrounding 8 dp full-height hit target, resize cursor, drag calculation, double-click
reset, and table measurements are unchanged. UI-core and Traffic JVM compilation plus
`verifyArchitectureFoundation` pass. KNet was not launched.

## Phase 103: API Studio Exact HTTP-Version Execution [COMPLETED]

Completed on 2026-08-21. API Studio now stores one strongly typed per-request version preference: `Auto`, exact
`HTTP/1.0`, or exact `HTTP/1.1`. The value belongs to the canonical `SavedApiRequest`, crosses the shared
`NetworkRequestSpec`, survives Room schema v20 and editor auto-save/restore, and reaches the existing execution use
case without a UI-specific transport model. Captured HTTP/1.0 and HTTP/1.1 requests preserve their version when
opened in API Studio; unsupported future captured protocols use `Auto` rather than pretending they can be forced.

`Auto` and HTTP/1.1 retain the Ktor client. Exact HTTP/1.0 is isolated behind the `:core:http` platform transport
boundary because CIO emits HTTP/1.1 request lines. Its JVM adapter supports origin-form direct requests,
absolute-form HTTP proxy requests, HTTPS CONNECT plus TLS, content-length and close-delimited responses, chunked
response decoding, informational responses, bounded bodies/headers, existing auth/body/cookie policies, redirects,
timeouts, retries, cancellation, and direct fallback when the local proxy is unavailable. API Studio response
inspection reports the actual response protocol independently of the requested preference.

Wire-level tests assert the literal HTTP/1.0 request line, direct POST framing, proxy absolute-form routing,
close-delimited response handling, and observed response version. Domain, application, mapper, ViewModel, restore,
proxy semantics, real-listener HTTP/1.0, and real CONNECT/TLS tests cover the complete path. KNet was not launched.

## Phase 104: Automated HTTP/2 Qualification Gate [COMPLETED]

Completed on 2026-08-24. The proxy integration suite now covers three previously deferred connection-resilience
cases through real sockets: malformed HTTP/2 traffic receives GOAWAY while the shared listener remains usable,
PING receives an acknowledgement and the same parent accepts a subsequent application stream, and 40 repeated
HTTP/2 parent create/request/close cycles are followed by healthy forwarding. These tests extend the existing
negotiation, multiplexing, translation, HPACK, reset, GOAWAY, breakpoint, persistence, API Studio, and Traffic
coverage without introducing a second proxy path.

The root `http2Qualification` verification task is now the single cross-module gate for architecture rules,
canonical HTTP and traffic contracts, proxy transport, desktop capture/Room persistence, the protocol lab, API
Studio, Traffic, and desktop composition. CI invokes exactly this task on macOS, Windows, and Linux; the stale
desktop assemble path in the general CI job was corrected to `:products:desktop:assemble`. The local macOS gate
passed all 167 Gradle tasks in 2 minutes 45 seconds. Remote CI results, Android/iOS real-device Wi-Fi smoke tests,
and release soak remain future evidence, so HTTP/2 correctly stays `EXPERIMENTAL`. KNet was not launched.

Header-boundary hardening completed on 2026-08-25. Netty's `x-http2-*` object-bridge fields now remain private to
HTTP/2 codec conversion: canonical request/response headers exclude the complete Netty extension-header set,
HTTP/2-to-HTTP/1 forwarding strips them before the origin wire, and upstream HTTP/2 responses strip them before
downstream delivery. Scheme and stream identity continue through the typed request target and `StreamId` fields.
Focused canonical mapping, response relay, and real-socket downgrade regressions passed, followed by the complete
`:engine:proxy:test` and `verifyArchitectureFoundation` gates (27 actionable tasks). KNet was not launched.

## Phase 105: Native gRPC Target Architecture Planning [COMPLETED]

Completed on 2026-08-24 without production-code changes. `docs/grpc_target_and_implementation_plan.md` now defines
the repository-specific path from KNet's qualified HTTP/2 transport and existing local grpc-java protocol lab to
native gRPC capture, durable message timelines, message-aware breakpoints, and API Studio execution. Canonical
`HttpRequestSnapshot`, `HttpResponseSnapshot`, and `HttpExchangeSnapshot` remain the single request/response
models; ordered gRPC payloads become additive children through a protocol-neutral message contract and the
existing dormant `duplex_messages` persistence direction.

The plan adds one justified JVM `:engine:grpc` boundary so protobuf descriptors, reflection, compression,
framing, and grpc-java client execution do not leak into `:engine:proxy`, `:core:http`, application contracts,
storage, or Compose. It preserves the current HTTP/GraphQL interceptor path, evolves the global breakpoint queue
and drawer around stable HTTP-exchange and protocol-message units, and makes Traffic/API Studio presentation
extension-driven. Delivery phases G0 through G9 remain pending and must progress through real through-proxy
cardinality, backpressure, persistence, UI, security, cross-platform, and device gates before any gRPC capability
is marked supported. KNet was not launched, stopped, or restarted.

## Phase 106: Live Server-Sent Events [COMPLETED — EXPERIMENTAL]

Started on 2026-08-25. The implementation adds one isolated `:engine:sse` semantic module and preserves the
canonical HTTP exchange as the parent request/response model. Identity-encoded event records are incrementally
parsed and captured as generic child protocol messages; Room, body storage, Traffic paging, and the proxy remain
protocol-neutral. Historical formatting and inspection use the same parser, removing the old duplicate SSE logic.

API Studio now has an optional protocol-neutral HTTP response stream contract. HTTP/1.1 and AUTO/exact HTTP/2
publish owned response heads and chunks before completion using the same request preparation as terminal execution;
collector cancellation releases the active transport response. A product-registered SSE interpreter switches the
existing HTTP response pane to a bounded live timeline, while ordinary HTTP and encoded event streams retain the
bounded terminal path. Response-record breakpoints use the generic message gate and can match event type, event ID,
or data before continuing, replacing, or terminating the stream.

The local protocol lab supplies finite, endless, multiline, comment, fragmented, malformed, disconnect, resume,
gzip, burst, and real TLS/ALPN HTTP/2 fixtures. The completion gate covers parser limits, passive capture,
persistence, Traffic decoding, formatting, breakpoint decisions, first-event delivery, cancellation, request
pipeline preservation, and desktop composition. Capability maturity remains `EXPERIMENTAL`; incremental encoded
stream decoding, cross-platform/device evidence, complete concurrent HTTP/2 isolation, and multi-hour soak remain
the explicit SSE-5 promotion gates. KNet is not launched by this phase.

Completed on 2026-08-25. The complete affected-module gate passed 189 Gradle tasks across the SSE engine,
formatter, proxy, protocol module, canonical traffic/domain/HTTP contracts, application orchestration, desktop
persistence, protocol lab, API Studio UI, desktop composition, Kotlin-first source checks, and architecture
verification. The desktop application was not launched, stopped, or restarted by this work.

## Phase 107: SSE Production Completion Planning [COMPLETED]

Completed on 2026-08-25 without production-code changes. The repository-specific SSE-5 section in
`docs/sse_target_and_implementation_plan.md` now defines one continuous delivery from the current experimental
live core to evidence-backed supported capture, API Studio, and breakpoint capabilities. The plan keeps the
canonical HTTP exchange, generic protocol-message children, proxy inspector/transformer seams, Room/body store,
Traffic, HTTP API Studio workspace, and global breakpoint drawer. No new Gradle module or alternate SSE request,
response, traffic, or collection model is introduced.

The completion sequence covers a shared stream-confined identity/gzip/deflate decoder pipeline, bounded encoded
breakpoint transcoding, real HTTP/1.1 and concurrent HTTP/2 isolation, lifecycle cleanup, saturation and security
limits, short CI stress plus release soak, presentation evidence, a root `sseQualification` gate, desktop
cross-platform execution, and Android/iOS Wi-Fi proxy evidence. Brotli/Zstandard, HTTP/3, browser policy emulation,
and automatic reconnect remain explicit additive future capabilities and do not dilute the frozen Supported SSE
profile. Capability promotion remains independent and evidence-gated. KNet was not launched by this planning
phase.

## Phase 108: SSE Production Completion [COMPLETED — LOCAL IMPLEMENTATION; EXTERNAL EVIDENCE PENDING]

Started on 2026-08-25. This phase executes SSE-5 as one continuous implementation increment: shared bounded
identity/gzip/deflate streaming codecs, passive capture and API Studio integration, encoded record breakpoint
transcoding, HTTP/1.1 and HTTP/2 lifecycle isolation, saturation/security/resource gates, presentation evidence,
and the aggregate `sseQualification` task. Existing canonical HTTP, protocol-message, persistence, Traffic,
connectivity, and API Studio collection boundaries remain authoritative. Capability maturity will change only for
gates backed by recorded evidence; unavailable operating-system or physical-device evidence will remain explicit.

Completed locally on 2026-08-26. One shared stream-confined codec registry now implements bounded incremental
identity, gzip, zlib-wrapped deflate, raw deflate, and supported stacked encodings for passive capture, HTTP API
Studio interpretation, and response-record breakpoints. Encoded breakpoint replacements are re-encoded using the
supported original representation, while generic proxy head sanitation removes invalid length, digest, validator,
and range metadata after any payload transformation. The canonical parent remains encoded evidence and decoded
SSE records remain bounded generic child messages.

Deterministic fixtures and tests cover arbitrary chunk boundaries, gzip trailer validation, malformed and
expansion-abuse input, decoder cleanup, API Studio gap presentation, HTTP/1.1 streaming, TLS/ALPN HTTP/2 encoded
DATA frames, and a real multiplexed proxy case where a paused SSE stream does not delay an ordinary sibling. The
root `sseQualification` gate passed 207 Gradle tasks on macOS, and the configurable `sseReleaseSoak` task passed a
one-second infrastructure smoke run. The checked-in CI matrix targets macOS, Windows, and Linux.

The live capability entries intentionally remain `EXPERIMENTAL`: the default three-hour soak with resource
measurements, actual cross-platform CI results, physical Android/iOS Wi-Fi proxy evidence, and remaining
real-socket lifecycle rows are not locally complete. The desktop application was not launched, stopped, or
restarted by this phase.

## Phase 109: Explicit SSE API Studio Integration Package [COMPLETED]

Started on 2026-08-26. Move the SSE response-stream interpreter and its mirrored tests from the ambiguous
`engine.sse.apistudio` package to `engine.sse.integration.apistudio`. This is a naming-only boundary clarification:
the SSE engine continues to implement the protocol-neutral application contract, while API Studio UI, workspace,
collection, and presentation ownership remain outside `:engine:sse`. Update composition imports and documentation,
then verify the focused SSE tests, desktop composition, and architecture gates without launching KNet.

Completed on 2026-08-26. Production and mirrored test packages now use
`engine.sse.integration.apistudio`; desktop composition imports and SSE documentation point to the explicit
integration path. The class still implements the same protocol-neutral application contract, and no UI, workspace,
collection, proxy, persistence, or runtime behavior moved into the SSE engine. `:engine:sse:test`, the focused
`DesktopModulesTest`, and `verifyArchitectureFoundation` passed together across 163 Gradle tasks. KNet was not
launched.

## Phase 110: Application Contract Naming and Decomposition [COMPLETED]

Started on 2026-08-26. Replace the ambiguous hexagonal `port` package/type terminology in both
`:application:desktop` and `:application:companion` with explicit `contract` packages and capability-oriented
interface names. Split the former companion contract monolith by capability, separate breakpoint contracts from
the stateful coordinator, separate semantic-inspection contracts from scheduling/use-case behavior, and keep
outer adapters dependent inward on the renamed contracts. No runtime behavior or application UI is intended to
change. Completion requires downstream compilation, architecture verification, companion platform gates, and the
full release qualification without launching KNet.

Completed on 2026-08-26. Both application modules now expose capability-oriented `contract` packages rather than
the ambiguous `port` package/type vocabulary. Desktop stateful orchestration lives under `coordinator`, focused
commands and queries remain under `usecase`, and the former companion contract monolith is split into pairing,
registration, credential, connection, inspection, and certificate contracts. Breakpoint contracts, protocol
registry behavior, coordination, semantic inspection scheduling, annotation queries, body access, and pairing
coordination are separated by responsibility without changing their runtime behavior.

The companion Android connectivity adapter now also declares the normal `ACCESS_NETWORK_STATE` permission required
by its existing `ConnectivityManager` contract. Focused application tests, desktop product tests, architecture
verification, `companionFoundationQualification`, Android lint, and the complete `phase18ReleaseGate` passed. The
final release gate covered 524 tasks, including JVM, Android, iOS simulator, engine, Compose UI, packaging, and
architecture checks. KNet was not launched.

## Phase 111: Android Companion Product Registration [COMPLETED — PRODUCT SHELL; CAPTURE RUNTIME PENDING]

Completed on 2026-08-26. Added the real `:products:companion:androidApp` Android application target with its manifest,
resource-owned minimal launcher, Android product composition root, lifecycle cleanup, and composition tests. The
product composes the implemented versioned registration/invitation adapters, protected Android Keystore credential
storage, non-exportable device identity/proof signing, and Android network observation. It deliberately does not
substitute successful stubs for the unavailable pinned transport, certificate flow, or VPN/TUN packet backend.

The root `companionAndroidProductQualification` gate covers the portable companion foundation, Android product
unit tests, lint, and debug APK assembly without installing or launching the application. The installable shell is
therefore an actual product target, while companion traffic capture, full product UI, certificate trust, physical
device evidence, and VPN remain explicit follow-up increments. The dedicated product gate passed 287 tasks and the
complete `phase18ReleaseGate` subsequently passed 589 tasks, including every module check and desktop packaging.
Neither product was launched.

## Phase 112: Android Companion Compose Multiplatform UI Host [COMPLETED]

Completed on 2026-08-26 following the current JetBrains Compose Multiplatform structure: the Android application
remains a thin executable host while reusable screens, theme, state rendering, and UI strings live in the new
`:ui:companion:sharedUi` Kotlin Multiplatform module. The module targets Android and iOS directly and retains a JVM
target for fast common UI mapping tests. Android's `MainActivity` now uses `ComponentActivity.setContent`, edge-to-edge
window handling, and lifecycle-aware collection; the former XML layout and duplicated Android screen strings were
removed. Android manifest, launcher/theme, icon, and backup XML remain product packaging resources rather than UI.
The architecture gate now rejects companion `res/layout` files plus `setContentView`/`R.layout` usage so later
features cannot accidentally create a parallel Android View implementation.

The shared UI JVM tests, Android compilation, iOS-simulator production compilation, Android product tests, lint,
and debug APK assembly passed together across 291 tasks. Pure state/resource mapping tests intentionally run on the
JVM; executable iOS UI tests require the supported Xcode 26.4 toolchain, while this workstation still has Xcode 16.4.
The complete `phase18ReleaseGate` then passed all 645 tasks, including every module check and desktop packaging. No
application was installed or launched.

## Phase 113: Shared Companion iOS UI Entry Point [COMPLETED]

Completed on 2026-08-26 without creating or registering an iOS product. The existing
`:ui:companion:sharedUi` iOS targets now include an `iosMain` UIKit bridge built with `ComposeUIViewController`.
It renders the same common Compose UI from an injected `StateFlow<CompanionUiState>` while leaving state ownership,
lifecycle composition, dependency injection, signing, and Xcode integration to a future iOS product target.

## Phase 114: Cross-Platform UI Core [COMPLETED]

Started on 2026-08-26. Convert `:ui:core` from a JVM-only Compose module into KNet's complete Compose
Multiplatform UI foundation for JVM, Android, iOS ARM64, and iOS Simulator ARM64. Preserve one common API for
themes, colors, semantic tokens, typography, spacing, shapes, motion, resources, and reusable components while
confining unavoidable clipboard and pointer implementations to platform source sets. Migrate companion shared UI
to consume `KNetTheme` instead of owning a duplicate palette. No iOS product will be registered and Android
verification will compile and test without assembling an APK.

Completed on 2026-08-26. `:ui:core` now uses Kotlin Multiplatform and the Android Multiplatform Library plugin with
JVM, Android, iOS ARM64, and iOS Simulator ARM64 production targets. Theme, semantic colors, typography, spacing,
shapes, motion, resources, and reusable component APIs remain in `commonMain`. JVM-only AWT clipboard adaptation,
pointer hover/secondary-click handling, resize cursors, and interactive scrollbar chrome are isolated in `jvmMain`;
Android and iOS provide native Compose clipboard adapters, long-press context menus, touch-native scrolling, and
safe no-op pointer-only affordances behind the same common contracts.

`:ui:companion:sharedUi` now depends on `:ui:core`, renders under `KNetTheme`, and derives status colors, spacing,
shapes, and Material values from the shared design system instead of maintaining a companion palette. The root
architecture gate now rejects future feature-owned companion palette definitions and qualifies the shared core on
JVM, Android, and iOS Simulator. UI-core JVM tests, the complete UI-core check, companion shared-UI JVM tests,
architecture verification, and `companionFoundationQualification` passed across 194 tasks. The Android product
source and complete desktop product then compiled successfully across 210 tasks. Earlier focused production
compilation also passed for iOS ARM64 and iOS Simulator ARM64. No APK was assembled, no product was installed, and
no application was launched.

## Phase 115: KMP Companion Certificate Readiness [COMPLETED — ANDROID DEVICE EVIDENCE PENDING]

Started on 2026-08-26. Implement Android-first, iOS-ready KMP certificate readiness without enumerating private or
unsupported platform trust stores. Shared domain state and application use cases will distinguish certificate
trust from transport/route readiness. Android Settings and trust-store events will only trigger a bounded,
end-to-end TLS challenge against the paired KNet desktop; only Android trust validation plus the expected
challenge identity and nonce may produce a trusted result. Platform APIs remain in Android adapters, desktop
challenge serving remains in desktop connectivity, and common UI continues through ViewModel and use cases. The
phase requires security, replay, failure, concurrency, architecture, and JVM/Android/iOS compile verification
without assembling an APK or launching a product.

Completed locally on 2026-08-26. `:core:companion` now owns portable readiness states, a validated Base64URL
challenge nonce, and versioned certificate-proof wire constants. `:application:companion` separates authenticated
root retrieval, platform trust proof, and trust-store recheck notifications; use cases alone read protected
credentials and may bind verification to the expected active desktop. The shared ViewModel treats platform events
as triggers, cancels superseded work, rejects stale results after selection changes, and never promotes an event or
download into trusted state.

Phase 115 initially used a narrowly scoped, fail-closed bootstrap trust manager to pin the pairing identity before
transmitting a credential. Phase 116 supersedes that bootstrap implementation with platform-managed PKIX trust
created from the invitation's validated root material. HTTPS hostname verification, transport identity, exact
root, and fresh nonce checks remain mandatory. The process-owned trust-store receiver only emits recheck events.
The Android application enables user anchors solely for `companion.knet.local`; unrelated destinations keep
platform defaults. The Android product graph owns the adapters and their use cases, while certificate installation
UI remains intentionally outside this no-UI phase.

Desktop composition now owns a process-stable KNet-CA-signed TLS identity and a separate authenticated certificate
gateway. The gateway has strict bounded HTTP parsing, TLS 1.2-or-newer policy, scoped device authentication,
bounded admission, bounded five-minute nonce retention, replay/capacity rejection, defensive public-root copies,
and deterministic shutdown. The future general pairing/control surface must advertise this secure endpoint; this
phase does not invent a second pairing protocol or claim the still-missing general mobile transport/VPN backend.

Focused model, application, presentation, Android-adapter, and real desktop TLS tests passed. The combined
`companionFoundationQualification`, Android application compilation/unit tests/lint, desktop compilation/product
tests, and architecture guards passed across 452 actionable tasks. Android, JVM, and iOS Simulator boundaries were
compiled. No APK was assembled, no product was installed or launched, and physical-device/OEM trust behavior
remains explicit release evidence rather than an inferred local-test result. The design and extension boundary are
documented in `docs/companion_certificate_readiness.md`.

## Phase 116: Platform-Managed Companion Bootstrap Trust [COMPLETED — ANDROID DEVICE EVIDENCE PENDING]

Started on 2026-08-26. Replace the Android certificate-bootstrap custom `X509TrustManager` with a standard PKIX
trust manager created by `TrustManagerFactory`. The versioned companion invitation will carry bounded public KNet
root material alongside its fingerprint so every platform can validate the trust anchor before constructing its
native TLS policy. Android will use an in-memory `KeyStore`, retain HTTPS hostname verification, and transmit no
credential until the platform TLS handshake succeeds. The existing user-anchor network security configuration
continues to prove post-installation readiness. This phase includes protocol/persistence migration, Android and
desktop composition updates, negative certificate-chain tests, lint, multiplatform compilation, and architecture
verification without assembling an APK or launching a product.

Completed locally on 2026-08-26. Pairing invitation protocol v2 now carries a bounded defensive copy of the public
KNet root DER together with its SHA-256 fingerprint. Registrations persist both values under schema v2; legacy
protocol/schema v1 inputs fail closed and require re-pairing rather than silently acquiring a new trust anchor.
The application layer preserves that material from invitation to registration, and control requests expose it to
platform adapters without coupling common code to Android TLS APIs.

The Android adapter validates that the paired DER is a currently valid, self-signed CA whose fingerprint matches
the invitation. It then places that certificate in an in-memory `KeyStore` and delegates chain validation to the
default `TrustManagerFactory`; there is no production custom `X509TrustManager` and no lint suppression. HTTPS
endpoint identification, SNI, the pinned transport identity, and the expected root relationship are checked before
the device credential is written. The post-installation challenge still uses Android's default socket factory and
the host-scoped user-anchor network security policy, so successful bootstrap trust cannot be mistaken for proof
that the user installed the KNet CA.

Protocol, persistence, use-case, presentation, Android adapter, and real certificate-chain tests passed, including
malformed roots, mismatched fingerprints, non-CA anchors, platform PKIX acceptance, protocol-v1 rejection, and
defensive-copy coverage. The complete `companionFoundationQualification`, Android adapter/app unit tests and lint,
desktop compilation/product tests, and architecture verification passed across 455 actionable tasks. Android,
JVM, and iOS Simulator boundaries were compiled. No APK was assembled, no product was installed or launched, and
physical-device/OEM trust behavior remains explicit release evidence.

## Phase 117: KMP Companion Connectivity Adapters [COMPLETED — IOS NATIVE IMPLEMENTATION PENDING]

Started on 2026-08-26. Promote the Android-only `:connectivity:companion:android` leaf into the multiplatform
`:connectivity:companion` module. Preserve the qualified Android connectivity and certificate behavior in
`androidMain`, retain host-side Android tests under the Android-KMP test compilation, and add explicit iOS
placeholder adapters that compile for device and simulator without claiming network, certificate, or inspection
support. Product composition remains platform-owned. The migration must update architecture guards and companion
qualification while compiling Android and iOS Simulator targets without assembling or launching an application.

Completed locally on 2026-08-26. The Android-only child project was removed and its production adapters, manifest,
host tests, and real certificate fixtures now live in `:connectivity:companion` Android source sets. The module uses
the repository's Android-KMP library convention and publishes Android, iOS ARM64, and iOS Simulator ARM64 targets.
Android product composition now depends on the promoted module without changing its native adapter APIs or runtime
behavior.

The serialized inspection lifecycle reducer moved to `commonMain`, so locking, idempotent start/stop behavior,
permission-state mapping, cancellation recovery, and failure containment are shared. Android `androidMain` now
adapts `VpnService` consent and the replaceable packet backend into that reducer. `iosMain` contains explicitly
named placeholders for network observation, certificate retrieval/trust/rechecks, and inspection. They fail closed
with `PLATFORM_ADAPTER_UNAVAILABLE`, publish no synthetic trust events, and are not registered in a product.
Common lifecycle tests run through both platform test trees; iOS tests prove placeholder behavior.

The complete companion foundation, Android host tests, iOS device compilation, iOS Simulator tests, Android product
unit tests/lint/compilation, and architecture verification passed across 343 actionable tasks. Qualification now
permanently includes the connectivity module's Android host tests, iOS ARM64 compilation, and iOS Simulator tests.
No APK or iOS application was assembled, installed, or launched. Native iOS Network, Security, and Network
Extension adapters remain future implementation work rather than an inferred capability.

## Phase 118: Companion Platform Adapter Contract and Decomposition [COMPLETE]

Started on 2026-08-26. Introduce one portable companion-platform adapter bundle and a narrowly scoped
`expect`/`actual` factory boundary while keeping every Android `Context` and future Apple native dependency solely
inside its platform source set. The common API must not accept `Any`, an opaque context wrapper, or a global
service locator. Decompose the Android connectivity and certificate adapters into cohesive files, share
fail-closed unavailable behavior instead of duplicating iOS placeholders, centralize multiplatform test fixtures,
and preserve the already-qualified Android certificate and lifecycle behavior. Completion requires Android host
tests, Android product tests/lint/compilation, iOS Simulator tests, iOS device/simulator compilation, and
architecture qualification without assembling or launching an application.

Completed on 2026-08-26. `commonMain` now exposes one portable adapter bundle, one factory interface, and a
constructor-free expected platform factory. Android constructs its actual factory with `Context` only in
`androidMain`; iOS provides a no-argument actual factory that assembles shared fail-closed capabilities until its
native implementations exist. No native context, opaque wrapper, `Any` bridge, or service locator crosses the
common boundary. The Android product composition root consumes only the portable adapter bundle and owns its
callback lifecycle.

The former Android connectivity and certificate monoliths were decomposed into lifecycle, consent, network,
certificate retrieval, trust verification, store observation, X.509 validation, paired PKIX trust, and bounded TLS
client files. Common lifecycle tests now cover concurrent start serialization, cancellation recovery, unexpected
backend failures, preparation while running, stop failure recovery, and idempotency. Android host tests retain the
real certificate-chain and platform adapter checks; iOS Simulator tests verify that every unavailable capability
fails closed. Shared fixtures remove duplicated registration/configuration construction.

Architecture verification now rejects native imports in all `commonMain` code and specifically rejects native
context types, `Any`-typed bridge declarations, or a common constructor on the companion expected factory. The
full companion foundation and Android lint qualification passed across 337 actionable tasks, including Android
host tests, Android product compilation, both iOS production target compilations, iOS Simulator tests, shared
application/data/presentation tests, and architecture checks. No APK or iOS application was assembled, installed,
or launched.

## Phase 119: Companion Feature-Based Package Structure [COMPLETE]

Started on 2026-08-26. Replace the redundant Android-named package beneath `androidMain` with feature-owned
packages. Common production code will be grouped under `platform`, `inspection`, and `fallback`; Android code under
`platform`, `network`, `inspection`, and `certificate`; and tests will mirror those feature boundaries. The
expected and actual platform factories remain in the same Kotlin package, while `.android.kt` and `.ios.kt`
filenames continue to identify platform implementations. Redundant Android adapter APIs will become `internal`,
except for the public packet-backend extension contract required by the Android actual factory. Completion requires
Android host tests, Android product compilation/lint, iOS device and simulator compilation, iOS Simulator tests,
and architecture verification without assembling or launching an application.

Completed on 2026-08-26. The redundant `connectivity.android` and `connectivity.ios` packages were removed.
Production sources now use capability-owned `platform`, `inspection`, `fallback`, `network`, and `certificate`
packages, while tests mirror `platform`, `inspection`, and `certificate` and isolate shared builders under
`testing`. The expected and actual factories share `connectivity.platform`; platform-specific filename suffixes
remain for source navigation.

Concrete Android network, consent, and inspection-controller adapters are now internal implementation details.
Only `AndroidInspectionBackend` and `AndroidInspectionBackendResult` remain public because the Android actual
factory deliberately exposes that qualified future packet-backend extension point. Documentation and the expected
factory architecture guard follow the new paths. Companion foundation qualification, Android product compilation,
unit tests and lint, Android host tests, iOS device/simulator compilation, iOS Simulator tests, and architecture
verification passed across 343 actionable tasks. No APK or iOS application was assembled, installed, or launched.

## Phase 120: Companion Navigation 3 Onboarding [COMPLETED]

Started on 2026-08-26. Replace the companion foundation placeholder with a state-gated Compose Multiplatform
onboarding and readiness experience built on Navigation 3. The shared flow will cover desktop invitation entry,
desktop confirmation, certificate installation and authoritative trust verification, inspection permission, and
the paired home state. Serializable navigation keys and explicit multiplatform saved-state configuration will live
in `:ui:companion:sharedUi`; navigation types will not leak into the framework-neutral presentation module.

The presentation monolith will be decomposed into state, actions, effects, flow-stage resolution, and ViewModel
files. Product-owned native effects will remain strongly typed and free of `Context` or `Any` in common code.
Every screen will reuse `:ui:core` theme tokens and components, provide responsive scrolling, and prevent restored
or back-stack state from bypassing pairing and certificate gates. Completion requires presentation tests,
Navigation 3 state tests, shared UI compilation/tests, Android product compilation/tests, iOS production
compilation, and architecture verification without assembling or launching an application.

Completed on 2026-08-26. `:ui:companion:presentation` is decomposed into immutable state, typed actions/effects,
flow-stage resolution, and a framework-neutral lifecycle-owned ViewModel. `:ui:companion:sharedUi` now provides
serializable Navigation 3 routes with explicit multiplatform saved-state configuration, guarded restored-stack
reconciliation, a responsive setup scaffold, and shared invitation, confirmation, certificate, VPN-explanation,
and ready screens using only `:ui:core` tokens and components.

The Android product now owns the ViewModel lifecycle and native QR-image import, certificate installer, security
settings, and VPN-consent effects. Unimplemented secure pairing/data-plane backends remain typed and fail-closed.
Presentation JVM/iOS tests, shared UI navigation tests and JVM/iOS compilation, Android product compilation/tests,
and the full architecture-foundation verification passed across 208 actionable tasks. No APK was assembled,
installed, or launched.

## Phase 121: Companion Lifecycle ViewModel Integration [COMPLETED]

Started on 2026-08-26. Replace the presentation-owned coroutine lifecycle with the multiplatform AndroidX
`ViewModel` contract. `CompanionViewModel` will use `viewModelScope`; the Android product will obtain it from the
Activity `ViewModelStore` through an explicit factory and collect native effects only while the Activity is
started. The manual parent scope, public close contract, and Activity-owned coroutine lifecycle will be removed.
Completion requires lifecycle cancellation coverage, focused presentation tests, and Android companion
compilation/tests without assembling an APK.

Completed on 2026-08-26. `CompanionViewModel` now extends the multiplatform AndroidX `ViewModel` and owns all
presentation coroutines through `viewModelScope`. The manual parent scope, child `SupervisorJob`, closed-state
guard, and public `close()` contract were removed. Presentation-only invitation material and effect delivery are
cleared through `onCleared()` after lifecycle-owned coroutine cancellation.

The Android product retrieves the ViewModel from the Activity `ViewModelStore` with an explicit dependency factory,
retains it across configuration changes, and collects native effects only while the Activity is started. Tests now
construct the ViewModel through `ViewModelProvider` and prove that clearing the store stops repository collectors.
Focused presentation tests, Android compilation/unit tests, iOS device and simulator compilation, and the complete
`companionFoundationQualification` passed; the final qualification completed 196 actionable tasks. No APK was
assembled, installed, or launched.

## Phase 122: Companion Android Execution Boundaries [COMPLETED]

Started on 2026-08-26. Keep `CompanionViewModel` lifecycle-owned on `viewModelScope` while moving blocking Android
storage, keystore, cryptographic, and selected-image decoding operations behind adapter-owned coroutine dispatchers.
Decompose the Android companion data adapters into cohesive files, retain deterministic committed persistence,
make execution policies injectable for tests, and ensure product callbacks never decode QR images on the main
thread. Completion requires focused dispatcher-boundary tests, Android companion compilation and unit tests,
multiplatform companion qualification, and architecture verification without assembling or launching an APK.

Completed on 2026-08-26. The Android registration store now has a suspending factory that restores its first
SharedPreferences snapshot on a worker dispatcher, and committed writes publish durable and in-memory state in one
non-suspending operation. The encrypted credential vault, Android Keystore P-256 identity provider, and proof
signer route preference, cipher, key-generation, key-loading, and signature work through the same injectable
blocking-call boundary. The former four-class Android storage monolith is decomposed into cohesive files.

The Android process graph is restored asynchronously before lifecycle ViewModel creation, while ActivityResult
launchers remain registered during Activity creation. Selected QR image reads and bitmap decoding run on IO, QR
recognition runs on a computation dispatcher, and results return through the Activity lifecycle scope. Failed or
cancelled graph construction closes already-created platform adapters. The ViewModel remains on `viewModelScope`;
use cases and presentation code do not choose Android execution threads.

New Android host tests prove configured worker dispatch and failure preservation, and the host-test gate is now a
permanent part of `companionFoundationQualification`. Focused Android host/product tests and lint passed across
214 actionable tasks. Architecture verification, Android compilation/tests/lint, JVM tests, iOS device/simulator
compilation, iOS Simulator tests, and the complete companion qualification passed across 348 actionable tasks. No
APK was assembled, installed, or launched.

## Phase 123: Companion Product Koin Composition [COMPLETED]

Started on 2026-08-26. Replace the Android companion's manual product graph and `ViewModelProvider` factory with
the repository-standard Koin container already used by the desktop product. Keep Koin confined to the Android
product composition layer, finish suspending Android storage restoration before module creation, bind contracts to
their platform/data implementations, construct application use cases through Koin, resolve the lifecycle-owned
`CompanionViewModel` through Koin Compose, and close process resources deterministically. Completion requires
container resolution/lifecycle tests, Android compilation/tests/lint, companion qualification, and architecture
verification without assembling or launching an APK.

Completed on 2026-08-26. The manual `AndroidCompanionProductGraph` and Activity `ViewModelProvider` factory were
removed. The Android product now owns five focused Koin modules for restored platform dependencies, data adapters,
runtime ports, application use cases, and presentation. Every application contract is bound to its concrete
product choice, the complete `CompanionViewModelDependencies` graph is resolved during process bootstrap, and
`CompanionViewModel` is registered with Koin's lifecycle ViewModel DSL and obtained through `koinViewModel()`.

Disk-backed stores are still restored asynchronously before Koin startup, so synchronous Koin definitions never
hide blocking Android initialization. The callback-owning platform adapter is an eager Koin singleton with an
`onClose` lifecycle callback. Bootstrap failure closes resources whether failure occurs before or after global Koin
startup, while `KNetCompanionApplication` stops Koin during process test/emulator termination. Koin imports and
dependencies remain confined to `:products:companion:androidApp`; common, application, data, connectivity,
presentation, and shared UI companion modules remain DI-framework-free.

The new module-resolution test resolves stores, platform contracts, repositories, credential protection, codecs,
device identity/signing ports, the complete use-case dependency bundle, and the lifecycle ViewModel. It also proves
that Koin closure releases the platform adapter exactly once. Focused compilation and product tests passed across
128 actionable tasks. Architecture verification, Android compilation/tests/lint, JVM tests, iOS device/simulator
compilation, iOS Simulator tests, and `companionFoundationQualification` passed across 348 actionable tasks. No APK
was assembled, installed, or launched.

## Phase 124: Desktop Companion Connection Onboarding [COMPLETED]

Started on 2026-08-26. Add a distinct **Connect Companion App** entry to the desktop Connect Device workspace,
separate from the browser-oriented Wi-Fi proxy setup. Opening the entry creates an in-memory, short-lived, one-time
companion invitation through the application pairing use case and presents its QR code, reachable desktop details,
expiry state, refresh action, and concise certificate/connection guidance in the shared responsive drawer.

Completed on 2026-08-26. Desktop encoding and companion decoding now share one bounded canonical
`knet://pair/v2` codec in `:core:companion`; the former version-1 desktop payload was removed. The application
onboarding use case combines a one-time invitation with a product-owned environment containing current LAN,
endpoint, stable desktop, transport-pin, root-pin, and public-root data. Koin resolves that environment from the
active Wi-Fi session and process-stable KNet certificate identity without exposing private key material.

The Connect Device grid now contains separate Wi-Fi Proxy Setup and Connect Companion App cards. The companion
drawer has immutable idle/creating/ready/expired/failure states, a QR expiry countdown, refresh and recovery actions,
and bounded desktop guidance. Secret-bearing payloads remain only in ViewModel state and are removed on
drawer close, expiry, or replacement. Drawer hosting, active content, and recovery panels are decomposed into
cohesive files. The invitation presentation is not recorded as completion of the general authenticated pairing
handler or secured companion data plane; the Android product continues to fail closed until those adapters are
implemented.

Focused core/data/application/UI/product tests passed across 176 actionable tasks, and desktop connectivity plus
product compilation passed across 152 actionable tasks. Architecture verification and diff validation complete
the phase without packaging, launching, or assembling an APK.

## Phase 125: Companion Drawer Width and Text Flow [COMPLETED]

Started on 2026-08-26 from desktop visual feedback. Align the Connect Companion App drawer with the existing
Wi-Fi setup drawer's shared standard width, while preserving the larger companion QR scan area required by its
denser canonical invitation payload. Narrative descriptions, instructions, warnings, and failure guidance will
wrap vertically instead of truncating with ellipses; compact identifiers, endpoints, labels, and controls may
remain single-line. Completion requires focused connectivity tests, desktop compilation, architecture verification,
and diff validation without launching or packaging the application.

Completed on 2026-08-26. The companion drawer now uses the same shared standard width as Wi-Fi setup. Header copy,
instructions, warnings, inactive guidance, and operation failures wrap naturally within that width, while compact
identity and endpoint fields retain their deliberate single-line presentation. The QR renderer is unchanged and
shared with Wi-Fi setup; its larger scan surface is retained because the canonical companion invitation contains a
denser authenticated pairing payload. Focused desktop connectivity tests, desktop product compilation, and
architecture verification passed across 163 actionable tasks. Diff validation passed without launching or
packaging the application.

## Phase 126: Lightweight Companion Bootstrap Invitation [COMPLETED — ANDROID DEVICE EVIDENCE PENDING]

Started on 2026-08-26. Replace the certificate-heavy companion QR payload with a bounded bootstrap reference that
contains only protocol version, one-time retrieval identity and secret, expiry, reachable TLS endpoint, and the
desktop transport pin. Publish the complete pairing invitation behind a bounded TLS redemption endpoint, consume
the retrieval secret atomically without consuming the later pairing invitation, and make companion acceptance an
asynchronous resolve-and-validate workflow. The mobile boundary must authenticate the advertised desktop identity
before accepting the returned root, endpoints, scopes, or pairing secret. Completion requires codec size and
malformation tests, expiry and replay coverage, TLS gateway integration tests, companion application/presentation
tests, platform compilation, architecture verification, and diff validation without packaging or launching apps.

Completed locally on 2026-08-26. The canonical protocol is now `knet://pair/v3`: its QR contains only a bounded
bootstrap id, separately generated one-time retrieval secret, expiry, the active public-root and TLS redemption
authorities, and independent root/transport fingerprints. The public Wi-Fi setup portal supplies only the DER root
at `/knet-ca.crt`; Android rejects that response unless its exact fingerprint, validity, self-signature, and CA
constraints match the QR. The validated root is promoted through an in-memory `KeyStore` and the platform
`TrustManagerFactory`. No production custom `X509TrustManager` or lint suppression is present. The retrieval secret
is sent only after PKIX, HTTPS hostname, transport-pin, and root-chain validation succeeds.

Desktop application code now stores the complete invitation behind a distinct digest-protected bootstrap record.
The TLS gateway consumes that record atomically, returns the bounded complete invitation once, and gives invalid,
expired, wrong-secret, and replayed requests one non-descriptive rejection without consuming the later pairing
invitation. Composition derives the public-root authority from the active Wi-Fi session's actual setup URL, so its
ordered port fallback remains correct. Companion acceptance is asynchronous, rejects expired input before network
I/O, validates returned expiry/endpoints/root/transport identities, and ignores stale ViewModel jobs. The desktop
presentation descriptor exposes only display metadata, expiry, and the lightweight QR text; the complete pairing
secret remains confined to the one-time store and TLS response.

Codec size/malformed-field tests, complete-response round trips, expiry-before-I/O, metadata mismatch, root-pin,
wrong-secret, one-shot replay, bounded-store, real TLS gateway, resolver, persistence, and presentation tests pass.
The focused cross-module suite passed across 212 tasks. `companionFoundationQualification`, Android product
compilation/unit tests/lint, iOS device/simulator compilation, iOS Simulator tests, and architecture verification
then passed across 348 tasks. No APK was assembled, no application was installed or launched, and physical-device
LAN/OEM behavior remains explicit future release evidence.

## Phase 127: In-App Companion QR Scanner [COMPLETED — ANDROID DEVICE EVIDENCE PENDING]

Started on 2026-08-26. Add a shared Navigation 3 scanner stage and portable scanner capability contract while
keeping camera permission, frame acquisition, and QR recognition in the Android product. Android will use a
lifecycle-bound CameraX preview and bundled ML Kit QR-only analyzer, deliver at most one payload per scanner
session, and reuse the existing asynchronous invitation acceptance use case. Gallery import remains an explicit
fallback rather than being presented as camera scanning. Completion requires common presentation/navigation tests,
Android scanner state and duplicate-delivery tests, Android compilation/unit tests/lint, companion KMP
qualification, architecture verification, and diff validation without assembling or launching an APK.

Completed on 2026-08-26. The companion now owns a shared Navigation 3 scanner stage and portable scanner contract,
while the Android product supplies the Activity-scoped CameraX preview, permission flow, QR-only bundled ML Kit
analyzer, and app-settings recovery. Camera and gallery acquisition converge on the existing invitation acceptance
use case, invalid payloads remain on the scanner with an explicit retry, scanner dismissal cancels in-flight work,
and one scanner composition can deliver at most one payload. Common presentation/navigation coverage and Android
permission/single-delivery coverage were added. `companionFoundationQualification`, Android Kotlin compilation,
Android unit tests, Android lint, and `verifyArchitectureFoundation` passed together across 348 Gradle tasks;
`git diff --check` also passed. No APK was assembled or launched, so physical Android camera, permission, OEM, and
deep-link behavior remains release evidence rather than an automated qualification claim.

## Phase 128: Secure Companion Pairing Control Plane [COMPLETED — ANDROID DEVICE RE-TEST PENDING]

Started on 2026-08-26 after physical Android QR redemption reached the deliberate fail-closed pairing adapter.
Complete the authenticated control plane without enabling the separate VPN/data-plane carrier: define one shared,
bounded pairing and credential-refresh wire protocol; expose a platform-neutral control transport contract; provide
Android pinned-root PKIX, hostname, and transport-identity verification; handle pairing and atomic credential
rotation on the desktop TLS gateway; and replace only the Android pairing placeholder through Koin. Completion
requires proof, malformed-body, wrong-secret, invitation replay, authorization, credential-rotation replay, TLS
identity, Android transport, real TLS end-to-end, persistence, compilation, lint, KMP qualification, architecture,
and diff checks. No APK will be assembled or launched.

Completed locally on 2026-08-26. `:core:companion` now owns bounded canonical pairing-completion, initial-grant,
and credential-refresh codecs. `:application:companion` owns a typed platform-neutral control request boundary,
strict authorization tokens, and fail-closed local commit rules that never restore a credential after the desktop
has replaced it. `:data:companion` supplies the shared proof-bearing pairing/refresh client. Android provides the
native transport: it validates the QR-pinned root, builds platform PKIX trust without a custom trust manager,
performs SNI/HTTPS hostname verification, verifies the served root chain and exact transport fingerprint, and only
then transmits a pairing secret or paired credential. Koin now binds this production pairing path while the
separate VPN/data plane remains deliberately unavailable.

The desktop's renamed `CompanionControlGateway` now owns one bounded TLS control surface for bootstrap redemption,
proof-bearing one-shot pairing, authenticated credential refresh, and certificate readiness. Credential rotation
uses a Room compare-and-set update, so concurrent or replayed old credentials cannot both succeed. Pairing and
refresh responses expose a credential once; malformed requests and authorization failures remain bounded and
presentation-safe. Gateway shutdown now closes admitted blocking sockets, and a test-discovered concurrent-set
shutdown race in the authenticated proxy gateway was removed.

Coverage now includes codec round trips and malformed fields, proof rejection without invitation consumption,
wrong-secret and invitation replay, real-TLS pairing, old-credential refresh replay, Room rotation/revocation,
Android root-pin validation before network access, fail-closed iOS control fallback, Koin binding, local
persistence failure behavior, and gateway lifecycle regressions. Focused cross-module tests passed, then
`companionFoundationQualification`, Android product unit tests/lint, desktop product tests, data persistence tests,
and architecture checks passed across 466 actionable tasks. `git diff --check` passed. No APK was assembled,
installed, or launched. The user's earlier physical Android scan already proves QR/bootstrap acquisition; pressing
**Pair securely** against this completed control path remains the explicit physical-device re-test.

## Phase 129: Multiplatform Ktor Companion Control Transport [COMPLETED — DEVICE RE-TEST PENDING]

Started on 2026-08-26. Replace Android-only manual HTTP/TLS socket clients with one bounded `commonMain` Ktor
exchange used for bootstrap redemption, pairing, credential refresh, and certificate endpoint calls. Keep TLS
enforcement native: Android configures the Ktor Android engine with platform PKIX and fixed-hostname/root/transport
identity checks; iOS configures the Darwin engine with Security-framework hostname policy, request-scoped pinned
anchors, system trust where required, and the same exact identities. No native context or `Any` bridge may enter
common code, and the separate VPN/data plane remains out of scope.

Completion requires common MockEngine coverage for request mapping, response limits, public-root-before-secret
sequencing, and authenticated control calls; Android host tests; iOS Simulator tests; Android/iOS target
compilation; companion foundation, Android product, desktop gateway, persistence, lint, architecture, and diff
qualification. No APK or iOS application will be assembled or launched.

Completed locally on 2026-08-26. `:connectivity:companion` now owns one request-scoped Ktor exchange in
`commonMain` for public-root retrieval, one-time bootstrap redemption, pairing, credential refresh, and Android
certificate endpoint calls. The former Android manual HTTP/TLS socket clients and unused unavailable control
fallback were removed. Shared policy rejects redirects, requires bounded declared response lengths, copies bodies
defensively, keeps invitation secrets out of the public-root request, and releases native client/certificate
resources deterministically.

The Android engine validates CA material, builds platform PKIX trust without a custom `X509TrustManager`, and
enforces the fixed hostname, exact root chain, and transport identity. The Darwin engine performs the equivalent
Security-framework trust challenge with request-scoped pinned anchors or native system trust; invitation and
control transport are therefore ready for a future iOS product while network observation, certificate readiness,
and the Network Extension data plane remain explicitly fail-closed.

Common SHA-256 vectors and MockEngine tests cover request mapping, body/response bounds, root-before-secret
sequencing, pin mismatch short-circuiting, and authenticated control calls. Android host and iOS Simulator tests,
Android/iOS device target compilation, architecture checks, companion foundation qualification, Android product
unit tests/lint, desktop gateway tests, and desktop persistence tests passed across 466 actionable tasks. No APK or
iOS application was assembled, installed, or launched; the Android physical pairing flow and future iOS product
remain device qualification evidence.

Physical-device diagnosis on 2026-08-26 then showed that Android's product network policy rejected the first
dynamic-LAN HTTP request before Ktor could retrieve `/knet-ca.crt`. The Android product now permits runtime-LAN
cleartext at the platform boundary because Android network-security XML cannot express a QR-discovered IP plus an
exact path. The shared transport still exposes only a typed bootstrap-root capability: credential-free `GET`, the
exact root path and media type, no custom headers or body, a certificate-sized response bound, redirects disabled,
and QR SHA-256 verification before any secret-bearing TLS request. Android host tests, iOS Simulator tests, Android
compilation/lint, packaged-manifest/resource inspection, architecture verification, and `git diff --check` pass.
No APK was assembled or installed; the corrected physical pairing flow remains the explicit device re-test.

The subsequent physical certificate-install attempt exposed one desktop HTTP/1.1 framing incompatibility: Ktor's
Android engine correctly omitted `Content-Length` from its bodyless authenticated root-certificate `GET`, while
the control gateway required that header for every method and rejected the request before authentication. The
gateway now interprets an absent request length as a zero-length body, while continuing to reject malformed or
oversized lengths, duplicate headers, and unsupported transfer encoding. A real-TLS regression sends the root
request without `Content-Length`; malformed-length, oversized-length, and chunked-framing cases remain rejected.
Focused desktop gateway tests, Android companion host tests, Android compilation, and lint pass. Existing pairing
and credential records are unchanged; the running desktop must be restarted before the physical re-test.

## Phase 130: In-App Companion Local QR Code Image Selection [COMPLETED]

Completed on 2026-08-29. Added the capability to select and decode a pairing QR code image from the local photo gallery or file storage on both Android and iOS in the KNet Companion application. The feature preserves Clean Architecture and platform decoupling by routing user intent through the shared MVI Action/Effect pipeline (`CompanionAction.PickInvitationImageRequested`, `CompanionAction.InvitationImageDecodeFailed`, and `CompanionEffect.PickInvitationImage`), and uses platform-native barcode decoders (`AndroidQrImageDecoder` using Google ML Kit on Android, `IosQrImagePicker` using PhotosUI and CoreImage on iOS) without introducing external third-party libraries. Added `KNetIcons.Image` in `:ui:core` and integrated a secondary button on `ConnectDesktopScreen`. Companion presentation unit tests, shared UI tests, Android unit tests, Android lint analysis, iOS Simulator compilation, and architecture verification pass.

## Phase 131: iOS Certificate Installation Guidance Enhancement [COMPLETED]

Completed on 2026-08-29. Updated the platform-owned iOS certificate installation guidance to provide 5 clear, numbered steps that guide users through both required iOS security phases: (1) installing the downloaded profile in Settings > Profile Downloaded (or VPN & Device Management), and (2) navigating to Settings > General > About > Certificate Trust Settings and toggling "Enable full trust for root certificates" ON. Updated `products:companion:iosApp` localized string resources and `CompanionIosApplication.kt` guidance constructor. Passed iOS Simulator compilation (`compileKotlinIosSimulatorArm64`), Kotlin-first and architecture verification, and the 235-task `companionFoundationQualification` suite.

## Phase 132: Editor Search and WebSocket Workflow Reliability [COMPLETED]

Completed on 2026-10-01. The shared editor now lays out find/replace above the scrollable code viewport, so an
active match cannot sit underneath the search controls, and the invisible selection input bridge yields ownership
while a search field is focused. WebSocket capture and breakpoint presentation now decode negotiated bounded
`permessage-deflate` messages with fragmentation, direction-specific context takeover, and fail-safe forwarding.
Traffic-to-API-Studio transfer now selects HTTP, WebSocket, or GraphQL WebSocket workspaces, restores the native
`ws`/`wss` endpoint and authored handshake headers, and carries a bounded captured client-message prefix so a
recoverable GraphQL `connection_init` and `subscribe` operation populate their native fields.

Focused editor, WebSocket compression/fragmentation, WebSocket and GraphQL WebSocket import, affected desktop
module tests, `webSocketQualification`, `graphQLWebSocketQualification`, `verifyArchitectureFoundation`, and
`git diff --check` pass.

Track and resolve the following confirmed desktop defects without introducing feature-specific forks in the shared
editor or Traffic-to-API-Studio boundaries:

- Keep every active code-editor search match fully visible instead of allowing the top-right find/replace panel to
  cover it. The shared fix must apply to API Studio editors, Traffic request/response viewers, HTTP and protocol
  interception drawers, and every other `KNetCodeEditor` consumer.
- Preserve find/replace input focus while search-result selection changes. The editor's invisible selection input
  bridge must not steal focus after the first search character or after subsequent result recomputation in editable
  surfaces such as the interception drawer and API Studio request editors.
- Present negotiated `permessage-deflate` WebSocket text messages as bounded decompressed logical payloads instead
  of decoding compressed wire bytes as UTF-8. The implementation must handle fragmentation and negotiated
  direction/context-takeover behavior safely, preserve binary payload handling, and keep forwarding independent
  from presentation failures.
- Make Traffic-to-API-Studio transfer protocol-aware. Captured WebSocket upgrades must open and populate the
  WebSocket workspace using `ws`/`wss` targets and applicable handshake details; negotiated
  `graphql-transport-ws` traffic must open and populate the GraphQL WebSocket workspace, including recoverable
  operation data, rather than being imported as a generic HTTP request.

Completion requires focused shared-editor layout/focus regressions, compressed and fragmented WebSocket message
tests, raw and GraphQL WebSocket transfer tests, affected module tests, `webSocketQualification`,
`graphQLWebSocketQualification`, `verifyArchitectureFoundation`, and `git diff --check`.

## Phase 133: Network Conditions [IMPLEMENTED — EXPERIMENTAL QUALIFICATION]

### Phase 133.10: Traffic global Network Conditions shortcut [IMPLEMENTED]

Implemented on 2026-11-10. Traffic now hosts a compact KNet-styled global control immediately before Auto Scroll.
Its popover exposes master enable/bypass, all built-in and saved custom profiles, Domain rules only, and navigation
to the full screen. Selecting a profile atomically enables conditions and persists the selected global default;
Off retains profiles/rules, whereas No throttling leaves matching domain/protocol rules active. The existing
repository validates profile references before any settings write, so stale choices fail without changing policy.

The desktop shell composes the existing Network Conditions ViewModel into a Traffic toolbar slot. There is no
Traffic-owned simulator, repository, or duplicate configuration. Changes propagate in both directions, independent
of capture pause and Traffic filtering, and errors remain visible from the shortcut. The engine-status label
yields width to keep capture buttons, the global control, and Auto Scroll accessible at compact desktop sizes.

Regression coverage includes persisted activation/restart, rejected missing profiles, independent concurrent
settings writes, No throttling versus Off/domain-only matching, shared ViewModel updates and error recovery,
popover edge placement, and actual pointer-driven Compose interaction through the nested profile dropdown. Shell
render tests cover 976-pixel width at 125% text scale, long custom-profile/status labels, capture-paused operation,
profile activation, master bypass preserving rules, and navigation to full settings. No dependency or schema change
is introduced.

Verification on 2026-11-10 passed `./gradlew networkConditionsQualification :products:desktop:compileKotlin`:
274 actionable tasks (100 executed, 174 up-to-date). All 35 Network Conditions UI/module tests and both pointer-driven
Traffic toolbar integration tests pass, along with the real Room activation/restart regression. Render artifacts
were inspected, and `git diff --check` passes.

The toolbar control now measures only its current displayed label with its resolved text style, including inherited
letter spacing and theme-scaled icon, gap, and button padding widths. Both expansion and contraction use KNet's motion duration/easing, with immediate resizing when
animations are disabled. A bounded host slot reserves space for capture actions and Auto Scroll; the right edge
stays anchored while long labels truncate at the available bound. Unselected long profile names do not reserve
width. Additional Compose frame assertions cover intermediate widths in both directions, fixed height/right edge,
Auto Scroll anchoring, long-selection bounds, reduced-motion resizing, and non-ellipsized normal labels.

Selected-width verification passed `./gradlew networkConditionsQualification :products:desktop:compileKotlin`
on 2026-11-10: 274 tasks (61 executed, 213 up-to-date), including all four Traffic control
render/pointer/motion tests. `git diff --check` passes.

### Phase 133.9: Compact Network Conditions workspace [IMPLEMENTED]

HTTP dropdown crash follow-up (2026-11-10) [COMPLETED]: the supplied log reports a missing generated
`NetworkConditionProtocolField` class. The current UI JAR contains the class, but was replaced after the reported
desktop process started, indicating stale runtime classes. A fresh-process render/pointer regression passes
All traffic to HTTP, text/choice field composition and Path Match selection. The 36 Network Conditions and 11
Protected Traffic UI tests passed with zero failures/errors/skips, using isolated UI build outputs to preserve
development runtime JARs. Inspected the HTTP editor and Smart bar renders; `git diff --check` passes. The running
development app needs a complete rebuild/relaunch to refresh its loaded classes; no protocol-matching change was needed.

Port hint clarification (2026-11-10) [COMPLETED]: replaced the rule editor's `Any` placeholder with `e.g. 443`
and a KNet-themed caption explaining that a blank port matches all ports. The existing compact overflow render
uses a blank port; its 480×420 image at 125% font scale was inspected with the hint/caption and fixed actions visible.
All 35 Network Conditions UI tests passed with zero failures/skips. Matching and persistence behavior are unchanged.

Implemented on 2026-11-10 from the approved second design proposal. Replaced the overview cards and long stacked
sections with a compact global-profile toolbar, full-width actual-throughput graph, Rules/Profiles tabs, and
aligned virtualized tables. The existing KNet theme, dropdowns, switches, tabs, buttons, and scrollbar primitives
remain the visual and interaction owners. No new runtime dependency, storage schema, or networking behavior was
introduced.

Rule rows expose extension-decoded protocol criteria and priority without parsing opaque payloads in composables;
the ViewModel refreshes these summaries only when configuration changes. Traffic quick-add and manual/edit flows
select the Rules tab. The rule dialog uses bounded dropdowns and keeps its actions outside the scrollable body.
New rules still default to No throttling; built-in profiles remain read-only, and all custom profile fields and
existing deletion guards remain available. The monitor retains its bounded 60-sample history, observed-payload
measurement contract, honest mixed-profile references, and lifecycle-driven sampling.

Regression coverage includes tab/policy isolation, monitoring across tab changes, Traffic quick-add, semantic
summary updates, exact/prefix distinction, missing extensions, long criteria, and real Compose rendering at
976×560 with 125% font scale and 1,000 rules. Render tests also exercise profile scrolling/custom edit availability,
the Domain rules only dropdown option, bypassed empty states, measured/reference labels, and fixed rule-dialog
actions under overflow. PNGs are generated under the UI module's ignored build reports for visual review.

Verification on 2026-11-10 passed `./gradlew networkConditionsQualification :products:desktop:compileKotlin`:
274 actionable tasks (68 executed, 206 up-to-date), including all 31 Network Conditions presentation, ViewModel,
sampler, and actual Compose render/interaction tests. `git diff --check` also passes. These checks do not promote
the independent packet/physical-streaming capability gates.

### Phase 133.8: HTTP, gRPC, and WebSocket semantic conditions [IMPLEMENTED]

Implemented on 2026-10-04. The fail-closed protocol registry now exposes the ordered scopes **All traffic**,
**HTTP**, **GraphQL**, **gRPC**, **WebSocket**, and **GraphQL WebSocket**. HTTP rules select an optional normalized
method plus an exact or segment-aware prefix path without query data. Native gRPC rules select the canonical
protobuf service and method once per HTTP/2 exchange/stream. Generic WebSocket rules select the queryless handshake
path, optional negotiated subprotocol, logical-message direction, and text/binary/control kind.

Traffic quick-add chooses GraphQL WebSocket, gRPC, generic WebSocket, GraphQL HTTP, or generic HTTP in descending
semantic specificity and never requires the user to copy a URL. SSE endpoints reuse HTTP method/path matching.
Header-only HTTP and gRPC rules do not aggregate request bodies; GraphQL alone can request bounded body inspection,
and its header preflight excludes unrelated streaming media types on the same host. One WebSocket-owned frame
shaper handles generic and GraphQL rules after bounded fragmentation/compression decoding, preventing double
application. UDP, QUIC/HTTP/3, and WebRTC remain global packet-condition scopes rather than semantic match scopes.

Coverage includes editor/registry ordering, body-inspection eligibility, exact/prefix HTTP behavior and query
exclusion, native-gRPC recognition and service/method isolation, generic WebSocket path/subprotocol/direction/kind,
ambiguous quick-add inputs, malformed/versioned criteria, streaming non-aggregation, ordinary fragmented WebSocket
runtime shaping, GraphQL WebSocket compression/correlation, product DI, API Studio proxy routing, and the extended
Network Conditions qualification gate with dedicated gRPC and WebSocket engine suites.

### Phase 133.7: Protocol-aware GraphQL conditions [IMPLEMENTED]

Implemented on 2026-10-04. Destination rules now carry separately persisted semantic criteria so one GraphQL HTTP
operation or multiplexed `graphql-transport-ws` operation can select a profile without affecting every request to
the same endpoint. The editor exposes Domain/transport, GraphQL, and GraphQL WebSocket scopes plus explicit rule
priority; Traffic quick-add suggests a bounded semantic rule when captured request evidence is sufficient. Room
schema 32 preserves priority, protocol identity, and the extension-owned criteria payload.

The runtime aggregates only eligible bounded GraphQL HTTP requests, resolves a condition once per exchange, and
retains the selection for its response. Modern `graphql-transport-ws` messages are shaped only after complete frame
reassembly and optional `permessage-deflate` decoding, with bounded subscribe-to-next/error/complete correlation.
Breakpoint transforms remain independent and execute before message shaping. Invalid, oversized, unavailable, or
opaque semantic data cannot broaden a protocol rule and instead follows the ordinary destination/global fallback.

Automated coverage now includes deterministic priority and semantic precedence, extension failure isolation,
Traffic quick-add and duplicate detection, HTTP/1.1 plus HTTP/2 bridge selection, aggregation bounds, schema
31-to-32 migration/defaults, semantic persistence restart, editor persistence, WebSocket multiplexing, compression,
live enable, timeout/delay cancellation, and ordered breakpoint/condition transformer composition. Full protocol
timing matrices and physical streaming qualification remain tracked in the Network Conditions test-gap report.

The add/edit popup now exposes KNet-styled vertical overflow chrome and a visible horizontal scrollbar for the
Condition profile strip. Every newly created manual or Traffic-prefilled rule starts on **No throttling**, while an
equivalent existing rule continues to open with its persisted profile. View-model and application-use-case tests
lock both defaulting and existing-rule preservation. Horizontal scrollbar separation is owned by the reusable
`:ui:core` component using the shared small spacing token; all current certificate, Traffic, breakpoint, and
Network Conditions consumers place that component after their scrollable content for identical spacing.

Implemented on 2026-10-01 for KNet's desktop proxy path. The product now has the dedicated sidebar destination,
persisted global and exact/wildcard host/port rules, built-in and custom profiles, Traffic one-click quick-add,
API Studio routing through the local proxy while conditions are active, bounded aggregate asymmetric shaping,
latency/jitter/fault behavior, virtual-MTU chunking, live safe changes, bounded queues, runtime counters, and the
streaming-first **Download 100 kbps / Upload unlimited** preset. Room schema 27 persists the new state and fails
closed on invalid references.

Automated domain-policy, persistence/restart, UI/ViewModel, aggregate 100 kbps, live-rate, disable/recovery,
queue-bound, incremental MTU, protocol, product-DI, and architecture tests pass. Capability promotion and a full
Charles-parity claim remain deliberately pending the plan's manual macOS streaming measurements, named timed
scenarios, import/export and authenticated automation, and the remaining large-load/protocol
qualification matrix. Room schema 30 now also stamps the applied profile/rule/source on decrypted exchanges and
opaque flows and exposes that evidence in Traffic.

Hardening audit completed on 2026-10-01: HTTP and opaque rows now share one live invalidation stream, one retained
history ordinal, and store-side semantic pagination/search; page counts are evaluated only for the first keyset
page. Live enable/profile/rule edits replan already queued proxy bytes, MTU-only profiles are active, and the
Network Conditions screen owns full add/edit domain-rule controls. Android UDP destination sockets are idle-evicted
and capacity-bounded, duplicated datagrams consume bandwidth for every emitted copy, and focused regressions cover
these paths.

Add Network Conditions as a separate primary-sidebar destination immediately before Intercepts/Breakpoints. The
feature will provide independently enabled global and exact/wildcard domain conditions with deterministic
host/port precedence, asymmetric upload/download limits, latency, jitter, utilization, virtual MTU, explicit
offline/timeout/reset behaviour, persisted presets/custom profiles, and observable applied-profile metadata.

Traffic gains an **Add to Network Conditions...** context action that resolves the selected canonical destination,
navigates to the new screen, and opens a duplicate-aware rule editor prefilled with its normalized host and port;
the user never needs to copy or retype a URL. Direct API Studio and captured proxy traffic ultimately share the
same runtime policy, while KNet's control plane is always excluded.

Delivery replaces the dormant single-profile simulator prototype with bounded bidirectional shaping, integrates
at protocol-safe flow/stream boundaries, and qualifies HTTP/1.1, HTTP/2, WebSocket, GraphQL WebSocket, gRPC, SSE,
CONNECT/TLS, paired-device, and API Studio behaviour. See
[`network_conditions_implementation_plan.md`](network_conditions_implementation_plan.md) for product decisions,
module ownership, delivery slices, non-goals, and promotion gates.

The completed Phase 133 targets Charles throttling parity for KNet-supported proxy traffic: global and
selected-host rules, exact/wildcard/port matching, asymmetric rates, arbitrary bandwidth/latency, utilization,
virtual MTU, profiles/presets, unstable-network behaviour, startup activation, and authenticated automation.
Parity must not be claimed at the Phase 133.3 UI milestone; protocol qualification in 133.4 and fidelity/automation
in 133.5 are required. KNet-specific extensions include Traffic quick-add, API Studio application, applied-profile
evidence, protocol-aware stream qualification, and paired-device integration. Kernel-level packet loss, TCP
reordering/congestion emulation, UDP, QUIC, and HTTP/3 remain outside the Phase 133 proxy implementation.

The primary streaming gate is a smooth aggregate download limit such as 100 kbps shared across parallel requests
and streams, with upload independently unlimited, no whole-segment buffering, live observed-throughput/queue
visibility, and immediate changes to active flows. Timed scenarios must exercise high bandwidth, 100 kbps,
Offline, and recovery transitions against HLS, DASH, progressive HTTP, and long-lived streams.

## Phase 134: Packet-Level Streaming Network Conditions [EXPERIMENTAL — ANDROID GLOBAL UDP IMPLEMENTED]

Implemented on 2026-10-01 as an experimental Android Companion path. At VPN start the companion fetches the active
global profile over the existing pinned, paired-device-authenticated control channel. Its UDP relay keeps a stable
protected socket per association/destination and applies aggregate upload/download rate, latency, deterministic
jitter, loss, duplication, bounded reordering, queue limits, offline behavior, and recovery to opaque UDP flows.
This covers the data-plane mechanism needed by WebRTC, QUIC/HTTP/3 HLS/DASH, and custom UDP without claiming
payload decryption or semantic HTTP/3 inspection; proxy-owned TCP remains outside that UDP shaper.

Deterministic runtime, queue, stable-source-port, non-DNS UDP, codec, control-transport, and desktop gateway tests
pass. Per-domain/IP/CIDR packet rules, live policy refresh after VPN start, IPv6/fragment/migration field evidence,
real WebRTC and HTTP/3 workloads, signed Android device qualification, entitlement-signed iOS packet tunnelling,
and a desktop OS packet adapter remain explicit promotion TODOs. iOS and desktop packet shaping therefore remain
unavailable rather than being advertised as complete.

Extend Phase 133 conditions through a separately qualified VPN/TUN packet data plane for WebRTC media over UDP,
HLS/DASH delivered over HTTP/3 and QUIC, and custom UDP streaming protocols. Reuse the shared profile, persistence,
rule, scenario, and observability model while adding protocol/IP/CIDR/port flow scopes, aggregate UDP bandwidth,
latency, jitter, packet loss, duplication, bounded reordering, offline, and recovery.

WebRTC DTLS/SRTP and custom UDP payloads may remain opaque: the supported claim is faithful network-condition
application, not media decryption. QUIC shaping must test application adaptation without falsely claiming decoded
HTTP/3 Traffic details; semantic HTTP/3 capture remains dependent on the separate protocol transport roadmap.
Existing Android `VpnService`/TUN and iOS packet-tunnel boundaries are integration inputs, not completion evidence.

Completion requires no double-shaping of proxy traffic, bounded packet queues, IPv4/IPv6 and DNS continuity,
control-plane/tunnel recursion exclusion, ICE and QUIC migration handling, custom UDP and concurrent-flow tests,
real WebRTC and HTTP/3 streaming workloads, Android physical-device qualification, entitlement-signed iOS device
qualification, platform-specific desktop evidence, architecture verification, and `git diff --check`. Each
platform/transport remains experimental or unavailable until its own evidence passes.

## Phase 135: Protected Traffic Passthrough and Opaque Flow Capture [IN PROGRESS]

Implementation checkpoint (2026-10-01): policy persistence and management UI, bounded ClientHello classification,
raw TLS tunnel/block behavior, canonical opaque capture, mixed HTTP/opaque paging, Traffic details/actions, built-in
Google/Apple compatibility groups, and the authenticated versioned companion source-metadata trust boundary are in
place with targeted automated tests. Android can resolve a unique package from an original API 29+ flow tuple, but
the active HEV TUN-to-SOCKS adapter currently reports `TRANSLATED_SOCKET_ONLY` and cannot safely supply that tuple.
iOS carries verified metadata when available but remains destination-only with the current packet translator.
Physical Play Billing/StoreKit, signed Apple Network Extension paths, UDP/QUIC lifecycle reporting, protected-tunnel
physical 100 kbps qualification, broader resilience matrices, and opaque export remain open. Semantic Traffic
filters, protected-tunnel 100 kbps automated coverage, applied-condition evidence, and typed failed-interception
guidance are now implemented; the phase must not be promoted before the remaining independent gates pass.

The 2026-10-01 hardening audit also made protected selector precedence fully additive, persisted the exact
`INSPECT`/`TUNNEL`/`BLOCK`/`BYPASS` action and compatibility-group evidence on opaque rows, and updated the Traffic
inspector so blocked, tunneled, bypass-mapped, and failed-inspection records no longer share a misleading message.
Room schema 31 adds that evidence non-destructively. Explicit migrations now cover every retained schema from v13,
the blanket destructive fallback is removed, and migration tests prove canonical sessions survive representative
v13, v18, v22, v24, and v30 upgrades.

Add an explicit transport policy for `INSPECT`, `TUNNEL`, `BLOCK`, and last-resort `BYPASS` behavior so
certificate-pinned, system-owned, mutually authenticated, and otherwise non-decryptable traffic remains functional
and visible. A protected `TUNNEL` preserves end-to-end TLS, records application/destination/TLS/timing/byte/error
metadata as a first-class opaque Traffic row, and participates in eligible Network Conditions without claiming
headers, bodies, status codes, or protocol semantics KNet cannot observe.

Google Play Billing is the first physical qualification workload, not a one-off domain exception. Android must
retain the Play Store inside the VPN, attribute the source UID/package where the platform permits it, pass the
authenticated identity to the desktop, and select a built-in Google Play `TUNNEL` rule before KNet generates a
certificate. The tested application's own backend calls remain eligible for normal inspection. A failed intercepted
TLS connection is recorded with a typed likely-pinning diagnostic and an explicit rule action; KNet does not silently
downgrade or replay it.

Delivery includes bounded ClientHello classification, a backpressure-aware raw TCP/TLS relay, canonical opaque-flow
persistence, Traffic filters/details/actions, application and destination policy management, Android application
attribution, UDP/QUIC metadata reporting, network-condition integration, and conservative platform capability
reporting. Completion requires pinned TLS/mTLS/ALPN and malformed-input tests, long-flow and shutdown resilience,
Android UID attribution evidence, authenticated companion metadata validation, a physical Play-enabled Billing test,
and independent promotion for each platform/transport.

Darwin delivery is explicit rather than inferred from shared code. iOS/iPadOS extend the existing entitled
`NEPacketTunnelProvider` product with destination-based protected-flow visibility, capability-gated source attribution,
StoreKit/App Store qualification, and packet Network Conditions. macOS separately qualifies the JVM explicit proxy
and a signed native Network Extension plus authenticated local bridge for transparent system capture. Simulator
linking, a shared Darwin kernel, or a JVM desktop build is not evidence for an entitled physical packet path.

See [`protected_traffic_passthrough_implementation_plan.md`](protected_traffic_passthrough_implementation_plan.md)
for product decisions, ownership, delivery slices, security/privacy invariants, and acceptance gates.

## Phase 136: KNet Smart Compatibility [RETIRED]

Smart Compatibility removal (2026-11-10) [COMPLETED]: removed automatic learning, temporary decision APIs/cache,
proxy callbacks and admission attributes, the toggle/help, automatic-state warnings and Forget controls. Protected
Traffic now manages default TLS handling and saved rules; Traffic retains diagnostics, in-place Tunnel/Inspect actions
and persistent saved-choice selection. Room schema 34 and historical enum/identity fields remain readable without
activating old automatic settings or creating new automatic evidence.

Replaced automatic socket tests with actual TLS 1.2/1.3 and mTLS repeated-rejection/manual-rule reconnect tests,
including origin certificate/client authentication, exactly one application request, explicit Inspect restoration
and real 100 kbps shaping. Both protectedTrafficQualification and networkConditionsQualification passed in isolated
outputs (5m 48s): 967 tests across 25 distinct task outputs, zero failures/errors/skips. Desktop compilation, all six
architecture checks, requirements-ledger validation and `git diff --check` passed. Normal/compact inspector and
settings renders were inspected; compiled affected JARs contain no SmartCompatibility classes. No app was launched
or live development JAR replaced. See [the retirement record](smart_compatibility_retirement.md). Earlier Smart
implementation records below are historical; broader pending Network Conditions/platform requirements remain open.

### Historical implementation record (superseded where automatic learning is mentioned)

Traffic inspector follow-up (2026-11-10) [COMPLETED]: implemented the approved diagnostic-first TLS/opaque
pane with typed rejection evidence and qualified possible causes, current future-connection handling, in-place
Tunnel/Inspect actions, exact-ingress Forget in overflow, compact metrics and collapsed technical details. Both
pane and context-menu policy actions stay in Traffic. Captured outcomes remain immutable when live policy changes.
Fixed the desktop query facade's missing opaque-flow lookup so these application actions resolve retained rows;
added conservative retained-ingress reads to prevent another device/application's entry from being presented or
forgotten. Shared UI-core primitives own readable paragraphs, action reflow and overflow scrollbars.

Verification passed in isolated build directories: 53 application tests, 53 Traffic tests, 12 workspace tests,
21 shared UI tests and 4 focused data-query tests (143 total; zero failures/errors/skips). Desktop compilation,
all six architecture checks and `git diff --check` pass. Inspected normal and compact 125% text renders; the
narrow action labels stay visible and metadata remains scrollable. No desktop app was launched or live runtime
JAR replaced. See [Traffic protection inspector](traffic_protection_inspector.md) for behavior and scope.

Traffic action selection follow-up (2026-11-10) [COMPLETED]: saved exact Tunnel/Inspect choices now remain
visibly selected when revisiting a row or recreating presentation state. Checked Tunnelling enabled/Inspection
enabled controls disable redundant submissions while preserving the alternative. Current rule identity and
precedence distinguish exact saved choices from inherited/global/temporary Smart handling and overridden rules.
Captured Cancelled/Rejected outcomes remain historical. Rule actions await bounded authoritative publication;
loading, failed/cancelled saves, missing ports and late selection updates cannot invent a saved selection.

All 17 planned scenarios have automated assertions: 182 tests passed with zero failures/errors/skips across
application, Traffic, workspace, UI core, Protected Traffic UI and focused data tests. Room close/reopen,
compact 125% text, dark/light selected states, keyboard/reduced-motion and overridden-rule renders were checked.
Desktop compilation, all six architecture checks and `git diff --check` pass. Verification used isolated Gradle
outputs and did not launch the app. See [the completed selection plan](traffic_protection_selection_plan.md)
for the exact test mapping and scope; physical smoke testing remains separate.

Protected Traffic settings cleanup (2026-11-10) [COMPLETED]: removed the duplicate observed-connections list,
its decision inspector and the now-redundant Overview/Advanced tabs. The screen opens directly to Smart
Compatibility/help, default handling and saved rules. The settings ViewModel now observes configuration only;
connection evidence/actions remain in Traffic and the runtime learner remains independent.

Verification passed in isolated Gradle outputs: 9 Protected Traffic, 72 Traffic, 12 workspace and 16 focused
Smart runtime/socket tests (109 total; zero failures/errors/skips). Actual TLS 1.2/1.3 and mutual-TLS rejection,
client reconnect and real bandwidth delivery regressions passed. Desktop compilation, all six architecture checks
and `git diff --check` pass. Normal and compact 125% text renders were inspected; Smart help, keyboard/readiness,
default handling, imported rules and add/cancel editing remain covered. No app was launched or live JAR replaced.

Protected Traffic scope copy (2026-11-10) [COMPLETED]: renamed the default control to Default TLS connection
handling. The UI explains covered TLS protocols, excluded plain/UDP traffic, each selected action, saved-rule
precedence, new-connection timing and unavailable direct Bypass. Shared UI-core explanatory text preserves readable
copy without feature-specific wrapping. All 9 Protected Traffic tests and desktop compilation passed in isolated
outputs (26 seconds); the updated render was inspected and `git diff --check` passes. Policy behaviour is unchanged.

Automatic-fallback policy follow-up (2026-11-10) [SUPERSEDED]: the user chose explicit Traffic-based handling and
removed automatic learning. Do not refine or reintroduce the setup guard or automatic trials. Manual rules,
diagnostics and saved-choice selection remain required.

Initial software paths were implemented on 2026-11-10; the subsequent readiness audit identified remaining
software and automated-test work as well as independent physical qualification. Smart Compatibility is **on by default** on
fresh installs and upgrade, as requested, while a subsequently saved disable persists. Keep existing global actions,
manual rules, migrated legacy exceptions, and retained Traffic. An independent persisted Smart setting
adds bounded automatic learning at the global default-Inspect boundary; explicit rules and non-Inspect defaults
remain authoritative.

The latest 2026-11-10 decision removes the duplicate observed-connections list, decision drawer and Overview/Advanced
tabs from Protected Traffic. Keep Smart Compatibility and hover help in its header, then default handling and saved
rules in one settings screen. Connection diagnosis, current future handling and per-destination actions live in
Traffic's right inspector. The settings ViewModel observes configuration only; the runtime learner remains independent.
Shared responsive and inspector primitives remain in `:ui:core`.

Per the later 2026-11-10 decision, remove preset controls
and the runtime service catalogue. Schema 34 imports previously enabled legacy choices as visible saved exceptions
with original IDs and lower priority; explicit user rules retain precedence. Disabled presets create no rules, and
fresh installations rely on Smart learning after an eligible first failure.

Delivery requires typed downstream certificate-rejection evidence, conservative eligibility and setup/fault
exclusions, exact host/port/transport/ingress scope with verified app identity when available, session-scoped cache
limits and expiry, atomic single-trial admission, and explicit reason/origin evidence in Traffic. Unknown evidence
remains a suggestion. Automatic handling affects subsequent client-created TCP/TLS connections only, preserves
end-to-end TLS and eligible Network Conditions, never replays requests, and cannot claim pinning or purchase success
from encrypted byte progress.

- [x] 136.1: Default-on settings/migration semantics, typed domain contracts, precedence, scope, clocks, and limits.
- [ ] 136.2: Structured TLS failure classification is implemented; actual certificate-flight evidence and its
  false-positive regressions remain open after the readiness audit.
- [x] 136.3: Bounded learner, candidate/trial lifecycle, invalidation, cooldown, expiry, and non-blocking integration.
- [x] 136.4: Additive persistence migration, historical decision evidence, restart, retention, and capture lifecycle.
- [x] 136.5: Overview/Advanced tabs, persistent Smart controls, selection-driven animated inspector, actions, Advanced
  default/saved-rule controls, tab/scroll state, and responsive/accessibility/reduced-motion UI tests.
  Copy follow-up (2026-11-10) [COMPLETED]: remove the enabled-state "On by default" text from the Smart
  Compatibility bar. The existing Enabled/Disabled switch and default setting retain their behaviour.
  All 11 Protected Traffic UI tests passed in an isolated build, and the updated bar render was inspected.
  Toolbar follow-up (2026-11-10) [COMPLETED]: moved Smart Compatibility to the right of Overview/Advanced
  on the same row, removed the separate bar, and added a KNet question-mark icon with a hover explanation.
  All 13 Protected Traffic UI tests passed, including compact 125% text alignment for both tabs/states,
  switch callbacks, accessible help text, and pointer-driven tooltip display/dismissal without changing Smart.
  Inspected compact and hover renders; isolated UI build outputs preserved running desktop dependencies.
- [ ] 136.6: Dedicated gate passes current policy, migration, socket, conditions, UI, DI and architecture suites;
  the complete false-positive, capture-lifecycle, protocol and resource qualification matrix remains open.
- [ ] 136.7: Packaged desktop and independently qualified Android/Darwin protected workloads and capability reporting.

Android/iOS original-source attribution, signed Darwin system capture, UDP/QUIC reporting, and real protected-flow
100 kbps qualification retain their Phase 134/135 gates. Smart cannot discover connections not routed through KNet
or guarantee that an unfamiliar service's first attempt succeeds. See
[`smart_compatibility_implementation_plan.md`](smart_compatibility_implementation_plan.md) for the complete plan,
initial bounds, migration decisions, module ownership, test matrix, and completion criteria.

Phase 136 automated and physical evidence is tracked in
[`smart_compatibility_qualification.md`](smart_compatibility_qualification.md). No attached Android device was found;
a paired iPad is available, but the entitled app/extension device build currently fails because Xcode has no account
or provisioning profiles configured. These platform checks are not marked passed by the software gate.

Preset retirement follow-up (2026-11-10) [COMPLETED]: remove the service catalogue and its controls/API.
Smart learns eligible first-attempt inspection failures; retain only default handling and saved rules in Advanced.
Schema 34 imports previously enabled preset exceptions as visible saved rules with their old lower priority,
so existing explicit rules and disabled overrides retain their behaviour. Migration/UI tests, both qualification gates, and the rebuilt desktop bundle passed: 954 tests, zero failures/skips.

Readiness audit follow-up (2026-11-10) [IN PROGRESS]: the forced combined feature-gate rerun passed all 286
actionable tasks and reports 868 tests with zero failures/errors/skips across 24 distinct test-task outputs. This
supersedes the earlier reported 954 total as current evidence. A temporary Android-host reproduction confirmed
delayed upstream UDP socket creation after association close; no production fix was made during the audit.
Certificate context installation is also insufficient proof of actual certificate presentation for Smart learning.
Android live packet-policy refresh/rules, original-source attribution, UDP reporting, additional Darwin adapters,
dedicated CI enforcement and the remaining protocol/performance/native test matrices are still open. Limited proxy
exploratory testing can begin; full planned-feature acceptance is not ready with only physical work outstanding.
See [the readiness audit](network_conditions_protected_traffic_readiness_audit.md) for evidence and completion order.

### Phases 133–136 completion program (2026-11-10) [IN PROGRESS]

The user requested full implementation and non-physical qualification, leaving physical acceptance as the final
remaining stage. The [completion plan](network_conditions_protected_traffic_completion_plan.md) owns sequencing,
dependencies, platform delivery prerequisites, acceptance evidence and the mapping of all 114 NC ledger IDs plus
Protected Traffic and Smart requirements. Implementation has started with the requirement ledger, comparative
public inspector test review, UDP teardown regressions, supported JSSE certificate-flight evidence, pairing/Forget
invalidation, live global Android packet-policy updates, TCP half-close/timeout regressions, real streaming load
measurements, transactional policy snapshots/cancellation rollback and CI/report enforcement. These are partial work packages; packet rules, attribution/reporting,
native adapters, scenarios/automation and the complete protocol/UI/performance matrices remain open.

- [ ] C00: Complete requirement/evidence ledger, native platform/backend decisions and signing/toolchain prerequisites.
- [ ] C01: Fix association-owned UDP cancellation, terminal registry state and resource cleanup with permanent tests.
- [ ] C02: Prove actual Smart certificate-flight evidence and complete exclusions, invalidation and lifecycle tests.
- [ ] C03: Finish atomic policy/storage, versioned packet rule contracts, migration and compatibility handling.
- [ ] C04: Implement live Android packet-policy updates, rule matching and complete scheduling/control-path safety.
- [ ] C05: Connect original-flow attribution, authenticated opaque reporting, Traffic/export and actual UDP telemetry.
- [ ] C06: Complete native iOS/iPadOS TCP/UDP policy, attribution fallbacks, tests and signed build/packaging.
- [ ] C07: Complete native desktop packet/system-capture adapters, authenticated bridges, platform tests and packages.
- [ ] C08: Close every condition-specific protocol, protected TLS/raw relay, API Studio and paired-device matrix.
- [ ] C09: Deliver timed scenarios, profile import/export and authenticated local automation with tests.
- [ ] C10: Close persistence/capture/Traffic/editor/graph/accessibility/motion interaction assertions.
- [ ] C11: Pass sustained rate/fairness, 500 MiB offered-load, heap/baseline and long-running resource qualifications.
- [ ] C12: Enforce CI/platform/native gates, validate final packages and independently audit complete software evidence.
- [ ] P01: Physical acceptance per desktop/mobile OS, provider, device and transport, following verified C00–C12.

Only C00–C12 verified with no missing implementation, mandatory test or external delivery blocker permits the label
**SOFTWARE COMPLETE; PHYSICAL QUALIFICATION PENDING**. Required account/entitlement/signing configuration and absent
native artifacts are software delivery blockers, not physical tests. Keep platform promotion independently pending.

## Traffic Type filter selected width (2026-11-10) [COMPLETED]

The Type filter now fits its displayed selection/placeholder and animates growth and contraction with KNet motion.
The initial implementation used an opt-in UI-core sizing mode. The shared-dropdown follow-up below promotes
selected-label sizing to the common default. UI core owns measurement, bounds and easing. The popup independently fits every option, and the existing toolbar scrolling handles constrained
windows. Reduced motion applies the target immediately. No new library or feature-specific sizing rule was added.

Actual pointer selection tests cover readable menu labels, intermediate expansion/contraction widths, callback
counts, returning to Type, larger text and reduced motion. All 105 affected tests passed (shared UI 21, Traffic 72,
workspace 12; zero failures/errors/skips), along with desktop compilation, all six architecture checks and
`git diff --check`. The selected-width render was inspected. Verification used isolated Gradle outputs without
launching the desktop app or replacing live JARs. Renders are in the Traffic module's
`build/reports/traffic-filter-ui/` directory.

## Shared dropdown selected width (2026-11-10) [COMPLETED]

Selected-label sizing is now built into KNetDropdown for every caller. Removed the per-feature width mode and Type
opt-in. Shared text measurement, limits, easing and reduced-motion behavior govern growth/contraction; popup width
still accounts for every option. Removed legacy fixed widths from the global profile, auth type/API-key location
and console level selectors. Intentional full-width/fixed form constraints remain authoritative.

Shared desktop composition tests verify that unselected long options do not reserve anchor width, selection changes
resize the component, maximum bounds apply, fixed/full-width forms stay aligned and live font scaling remeasures the
label. Existing pointer tests verify intermediate growth/contraction, readable popup options and reduced motion.
All 261 tests passed across 10 UI outputs, zero failures/errors/skips. Desktop compilation, all six architecture
checks and `git diff --check` passed. The updated filter render was inspected. Verification used isolated Gradle
outputs and did not launch the desktop app or replace live JARs.

## TLS connection lifecycle reporting (2026-11-10) [COMPLETED]

Real local TLS 1.2/1.3 keep-alive tests reproduce completed HTTP responses on a still-open reusable connection. Fixed
opaque labels to Active/Closed in a shared table/inspector presentation contract, retaining typed failures and
cancellations and never inventing encrypted HTTP/business success. A single session-owned 500 ms sampler coalesces
changed counter snapshots into Room, with final counters/version ordering protected against close races. Progress
cannot regress counters or reopen terminal rows. Fixed feed invalidation so a different flow's higher version cannot
mask the selected flow's update. No schema migration or payload capture was added.

Cases cover automatic live counters without flush, socket reuse and closure, concurrent bidirectional observations,
idle coalescing, capture shutdown/final counters, stale events, metadata validation, ordinary HTTP presentation and
actual table/inspector rendering. Both feature qualification gates and desktop compilation passed: 978 tests across
25 distinct outputs, zero failures/errors/skips. All six architecture checks, ledger validation and `git diff --check`
passed. Fresh Active/Closed renders were inspected. Verification used isolated Gradle outputs without launching the
app or replacing live JARs. See [the test report](opaque_tls_lifecycle_reporting.md); physical Billing acceptance
remains separate from these local-server transport tests.

## Quiet TLS tunnel timeout handling (2026-11-11) [COMPLETED]

Investigated the 62.526-second Play tunnel termination. Its retained generic duplex_io_failed reason cannot prove
which exception occurred, but the raw route inherited the 60-second HTTP inactivity cutoff and discarded timeout
classification. Reproduced the lost timeout reason before fixing it. Established direct/SNI-selected raw tunnels now
have a separate optional inactivity limit, disabled by default; HTTP/setup, pending-write and admission protections
remain. Typed read/write deadlines survive close races and display Timed Out with a specific inspector explanation.
Generic I/O failures and historical captures remain unchanged.

Real TLS 1.2/1.3 tests finish a response, idle beyond the shortened HTTP cutoff and reuse the same socket/flow;
another test persists an explicitly configured raw timeout and final counters after a completed response. Cases
also cover negative/zero policy values, retained stalled-write protection, actual write-timeout/close/promise races,
ordinary I/O errors, accurate status labels and headless rendering. Both feature gates and desktop compilation
passed: 989 tests across 25 distinct outputs, zero failures/errors/skips, all six architecture checks and ledger
validation. The inspector render and `git diff --check` passed. No desktop app launch/live-JAR replacement or
historical database rewrite was performed. Rebuild/relaunch and a new device capture are needed for physical
acceptance. See [the test report](opaque_tls_lifecycle_reporting.md#quiet-tunnel-follow-up-2026-11-11).
## Opaque connection closure attribution (2026-11-11) [COMPLETED]

Persisted first observed device/server EOF or explicit KNet close evidence before peer propagation and close-future
capture cancellation. KNet inactivity/write deadlines, explicit close, proxy stop and connection-set reset retain
their specific reasons. Generic I/O errors, indistinguishable opposite EOF observations and legacy captures remain
Unknown. Provenance is independent of final delivery outcome; later callbacks cannot replace it.

Typed owner/reason/time now flow through canonical terminal events, Room schema 35 and queries to the existing
Traffic Technical details disclosure. Migration 34 to 35 preserves retained captures with absent evidence rather
than fabricating it. Capture detachment does not claim a transport close. Added validation, peer/propagation and
concurrent EOF tests; real socket FIN/reset/stop/reconnect-listener cases; Room reopen, stale/duplicate terminal
guards, corrupt/partial/legacy mapping, migration and standard/compact/larger-text rendering checks.

Both feature gates and desktop compilation passed: 1,005 tests across 25 distinct outputs, zero failures/errors/skips;
all six architecture checks, ledger validation and `git diff --check` passed. Required report suites include the new
model, relay and data closure cases. Inspector renders were inspected. Verification used isolated build outputs
without launching or modifying the running app/database. Rebuild/relaunch and new physical-device capture remain
the acceptance step. See [the qualification report](opaque_flow_closure_attribution.md).
## Fixed dark application appearance (2026-11-11) [COMPLETED]

Removed Settings and legacy global-toolbar theme controls. The Scripting category retains the existing default
language setting. Desktop and Companion production roots now use one fixed-dark UI-core boundary; light/system
preview infrastructure remains available. Native macOS startup/package appearance, Android system bars and iOS
app-window appearance follow the fixed-dark policy.

All 96 targeted tests passed across five outputs, zero failures/errors/skips. Headless wide/compact Settings checks
simulate light/dark/light system changes and verify fixed palettes, removed controls and working scripting selection.
Desktop, Android and iOS simulator Kotlin compilation, all six architecture checks, plist validation, Swift syntax
parsing and git diff --check passed. Both Settings renders were inspected. Builds were isolated; no apps were
launched or user theme/database modified. Rebuild/relaunch loads the policy. See
[the implementation report](fixed_dark_application_appearance.md).
## Protected Traffic rule manager (2026-11-11) [COMPLETED]

Replace rule cards with a searchable table and shared side-drawer editor. Keep default TLS handling compact in the
header, preserve authoritative saved policy/Traffic integration, imported rule provenance and existing selectors.
Use UI-core table overflow, responsive classes and drawer sizing. Verify search, CRUD, async/error states, legacy
selectors, external updates, narrow/larger-text layouts and shared component regressions.

Delivered the searchable, virtualized rule table with enable/edit/delete controls, compact default TLS dropdown and
shared animated drawer. Traffic-saved rules remain live through the authoritative configuration flow. Edits retain
stable identity, disabled state and wildcard/all-port/all-transport/IP-family scope. Imported exceptions keep their
origin for unchanged saves/toggles and become user rules on deliberate match/action edits, verified against Room.
Inline validation, pending guards, failure recovery and stale/deleted-row handling are covered.

Both feature qualification gates, breakpoint-manager regressions, desktop compilation and UI-core Android/iOS
simulator compilation passed in 2m 55s. XML evidence: 1,029 tests across 26 distinct task outputs, including 22 Protected
Traffic tests; zero failures/errors/skips. All six architecture checks, ledger validation and git diff --check passed.
Wide/compact/larger-text/editor/empty renders were inspected. Verification used isolated build outputs, with no app
launch or user database mutation. Physical acceptance remains separate. See
[the manager report](protected_traffic_rule_manager.md).

## Automatic TLS rejection fallback (2026-11-11 to 2026-11-12) [COMPLETED]

Add default-enabled, temporary TLS passthrough after confirmed downstream certificate rejection, scoped to the
client session and exact destination/port with verified application identity where available. Explicit manual
Inspect/Tunnel/Block rules remain authoritative. Add Inspect with automatic fallback / Inspect only / Tunnel / Block
to the existing default control, plus durable future-connection choices and Use default in Traffic. Keep metadata,
network shaping and historical evidence honest. Bound decisions to 30 minutes/session lifetime, clear them on
certificate changes and explicit inspection, and never learn from generic failures. Verify classification, expiry,
scoping, precedence, Room compatibility, real reconnects, UI and regression gates without launching the desktop app.

Initial targeted verification passed, including real TLS 1.2, TLS 1.3 and mTLS rejection/reconnect cases proving origin
certificate preservation, no HTTP replay, opaque Room metadata and retained 100 kbps shaping. Added targeted
invalidation to preserve unrelated temporary traffic, explicit Block/Use default UI actions, session/authority epochs,
expiry, client isolation and schema-36 compatibility checks. Final regression and visual qualification passed below.

The first complete feature-gate run passed in 6m 37s. A final audit identified origin TLS resumption offers as a
coverage gap: actual full handshakes now use independent bounded outgoing server-flight evidence rather than
rejecting every offer as inconclusive. Genuine resumed TLS 1.2/1.3, declined offers, HRR/CCS and mixed write outcomes
have dedicated regressions. The final combined feature gates, breakpoint-manager regressions and desktop
compilation passed in 6m 25s: 1,064 tests across 26 distinct outputs, zero failures/errors/skips. All six architecture
checks, ledger validation and git diff --check passed. Automatic/manual inspector and wide/compact manager renders
were inspected. No desktop app or user database was opened; physical service acceptance remains pending.
See [the implementation and qualification report](automatic_tls_fallback.md).

## Stable Network Conditions graph cadence (2026-11-12) [COMPLETED]

Investigate and correct accelerated throughput-history scrolling when shaping is enabled. Separate frequent
scheduler counter changes from the one-second telemetry clock, and coalesce graph readings by monotonic elapsed
time so profile changes or bursty updates cannot consume the 60-point window early. Verify counter/rate accuracy,
profile transitions, duplicate/backward timestamps and monitoring lifecycle without launching the desktop app.

Reproduced per-scheduler-event publication and per-observation chart advancement with two failing regressions before
fixing them. Scheduler callbacks now update counters only; the subscriber-owned timer publishes once per second.
The graph coalesces subsecond readings, retains cumulative byte accounting, ignores duplicate/stale timestamps,
invalidates reset intervals and leaves bounded gaps for delayed ticks. All 100 tests passed across simulator and
Network Conditions UI, including 6,000 updates over 60 seconds and Off/4G/100 kbps/Off transitions. Desktop
compilation, all six architecture checks, ledger validation and git diff --check passed. Builds used isolated
outputs; no desktop app was launched. See the [graph-clock repair evidence](network_conditions_implementation_plan.md#graph-clock-repair).

## Network Conditions visual refresh (2026-11-12) [COMPLETED]

Apply the approved dark-theme proposal to the Network Conditions destination only: grouped profile settings,
integrated throughput/counter panel, clear Rules/Profiles workspace and compact empty state. Remove the packet
capability footer text. Reuse KNet components, theme tokens and shared responsive/table policies; retain current
actions, real measurements, graph timing and editors. Verify full/compact/larger-text layouts and existing actions
through headless rendering, module tests and desktop compilation without launching the app.

Delivered the grouped settings panel, integrated measured graph/counters, selected-tab underline and bounded empty
state. Removed the packet footer and reused the shared table viewport and window size classes. The chart retains
raw measured segments, gaps and timing; its axis gutter scales with KNet typography. All 42 Network Conditions
tests passed, with zero failures/errors/skips; desktop compilation, all six architecture checks, ledger validation
and git diff --check passed. Wide, compact/larger-text, profiles and editor renders were reviewed. Verification used
isolated outputs and did not launch the desktop application. The Traffic shortcut and other destinations were not
changed by this visual refresh.

## Three-tab Network Conditions workspace (2026-11-12) [COMPLETED]

Move the graph/live counters into a default Overview tab, with full-height Rules and Profiles tabs. Retain the
shared global controls and current styling, preserve monitoring/history while switching tabs, and route Traffic
quick-add to Rules. Verify table height, tab actions, monitoring continuity and compact/larger-text layouts through
headless rendering and the existing module tests without launching the desktop application.

Overview now owns the flexible-height graph and counters; Rules and Profiles each have the complete remaining
table viewport and their contextual add action. Global controls remain shared. Tab-local list state restores
scroll positions, monitoring/history continue across tabs, and quick-add opens Rules. All 43 module tests passed
with zero failures/errors/skips; desktop compilation, all six architecture checks and git diff --check passed.
Wide, minimum-size and larger-text renders were reviewed. At 976x560 with 1.25x text, rules/profile tables retain
more than half the window height. Verification used isolated outputs without launching the app.

## Live throughput in Traffic (2026-11-12) [COMPLETED]

Add the approved compact download/upload indicator to Traffic's existing footer and navigate its click to Network
Conditions Overview. Reuse the same actual counters, rate sampler and formatting while moving monitoring ownership
to the shared host for Traffic/Network Conditions. Preserve one-second cadence, Off-mode readings, idle/waiting
states, unchanged footer height and accessible narrow-pane overflow. Verify lifecycle handoff, navigation, rates,
filter independence and headless wide/compact rendering without launching the desktop app.

Delivered the clickable blue/green Download/Upload footer readings and explicit Overview navigation. A shared
host lifecycle preserves one sampler/history across Traffic and Network Conditions, stopping on departure/disposal.
Valid idle values show zero, invalid/starting values show a dash, and the common decimal formatter preserves
fractional/sub-kbps rates. The shared footer retains its 48dp height and exposes narrow-pane overflow.
All 164 tests across UI core, Network Conditions, Traffic and app shell passed with zero failures/errors/skips.
Desktop and UI-core Android/iOS simulator compilation, all six architecture checks, ledger validation and
git diff --check passed. Live and narrow/larger-text footer renders were inspected. Builds were isolated and
the desktop application/user database were not opened.

## Tight Traffic throughput label spacing (2026-11-12) [COMPLETED]

Align rate text at the start of its stable value slot so labels and values have only the shared small gap.
Keep reserved space after short values to retain stable layout while rates change. Inspect idle/live label placement
and verify the existing footer behavior without launching the desktop app.

Rate text now starts immediately after the label's shared small gap; unused reserved width follows the number.
All 16 app-shell tests and desktop compilation passed in 21s, with zero failures/errors/skips. Existing value-width,
navigation and narrow-pane checks remain green, the idle footer render was inspected, and git diff --check passed.
Verification used isolated build outputs without launching the desktop app.

## API Studio GraphQL import formatting (2026-11-12) [COMPLETED]

Fixed initial GET GraphQL authoring hydration shared by API Studio and interception. Query, Variables and Extensions
now open prettified when imported from Traffic, loaded from a URL or reopened from a saved request. Canonical
URL/body and explicit operationName selection remain unchanged until a real edit. Validation uses raw preparation
and preserves active buffers, including incomplete typing and custom spacing during unrelated header/auth changes.
Added failing-then-passing import/reopen/shared-hydration regressions and validation/source-preservation coverage.
All 298 selected tests passed, plus desktop compilation, architecture gates and whitespace checks.
Log: `/tmp/knet-graphql-studio-prettify-verification.log`; reproduction: `/tmp/knet-graphql-studio-prettify-baseline.log`.

## GraphQL Variables and Extensions display formatting (2026-11-12) [COMPLETED]

Fixed compact one-line Variables/Extensions in the shared GET/POST viewer adapter. Read-only preparation now
uses the shared two-space JSON printer through a strict bounded path. Malformed or over-budget fields retain their
original text; capture bytes, URL encoding and editable draft buffers remain unchanged. Formatting runs off-thread.
Added source-preservation/formatting-limit regressions and a headless viewer check showing five Variables lines and
nine nested Extensions lines. All 287 selected tests passed, plus the desktop build and architecture checks.
Verification: `/tmp/knet-graphql-json-inspection-formatting.log`. The baseline report records this follow-up separately.

## GraphQL HTTP GET and POST baseline (2026-11-12) [COMPLETED — AUTOMATED; PHYSICAL CHECKS PENDING]

Implemented the five-phase [GET/POST plan](graphql_http_get_post_implementation_plan.md). One bounded source-aware
HTTP decoder and AST parser now feed descriptors, semantic schema version 2, breakpoints, Network Conditions,
Traffic preparation and API Studio. POST opens Request > Body > Query; GET opens Request > Params > Query with
Query/Variables/Extensions and original raw parameters. GET has no synthetic body. Structured edits preserve source,
unknown POST envelope fields, untouched URL encoding/pairs and in-progress editor buffers. Drafts/collections use the
existing schema; historical captures remain intact.

Qualification found and fixed JSON-body trimming, HTTP/1.1 repeated-parameter reordering, caller-dispatcher blocking
on idle streams, stale/ambiguous operation selection, partial editor-buffer loss and GraphQL response-media routing.
The [implementation report](graphql_http_get_post_implementation_report.md) records 435 passing tests (43 added),
real loopback capture/import/replay/cancellation, Room restart/promotion and headless source/geometry regressions.
Desktop, shared Android/iOS UI compilation, all architecture gates, ledger validation and whitespace checks passed.
Physical client and real-input checks remain separately listed in the report; this does not complete the broader
Network Protection program or its independent open requirements.

## Compact GraphQL overview and query shortcut (2026-11-12) [COMPLETED]

GraphQL Overview retains operation metadata and shows View query instead of a duplicated query preview. The
repeated request target is omitted from the display projection; the full URL remains in the header and original
annotations remain intact. Producer/consumer field identity is shared through a small application metadata contract,
including compatibility with already stored annotations. Other protocol summaries and fields are unchanged.

View query explicitly selects Request > Body > Query even after Variables, Extensions, Raw JSON, Headers, Cookies
or Params was selected. The existing shared viewer supports optional controlled sub-tab selection while standalone
consumers keep their local behavior. Availability comes from the matching prepared request format, without payload
parsing in composables. Loading/unavailable viewers have a disabled, guarded action and accessible hover explanation;
retained truncated queries can open with the existing warning. Raw batches are not misrepresented as a single-query
viewer. The themed button can share its tooltip interaction source.

Added nine regression cases. All 225 relevant tests passed (Traffic 115, HTTP panel 41, UI core 24, app shell 26,
protocol engine 19), with zero failures/errors/skips. Desktop and shared Android/iOS UI compilation, all six
architecture checks, existing selection/frame-geometry regressions and git diff --check passed. The compact overview
render was inspected. Verification used isolated build outputs without launching the app or opening the user DB.
Log: `/tmp/knet-graphql-query-shortcut-verification.log`; preview:
`/tmp/knet-graphql-query-shortcut-overview.png`. See `docs/traffic_inspector_redesign.md`.

## Stable inspector geometry during selection (2026-11-12) [COMPLETED]

Frame-by-frame rendering reproduced the remaining 16px jump: a wide header briefly changed from 136px to 152px
because a new, unmeasured ScrollState was treated as proven overflow. Navigation moved from y=138 to y=154 on
the first selection frame. Retaining composition alone did not prevent this measurement reset.

Shared inspector scroll states now retain their measured viewport while resetting only offsets, without animation,
when capture/message identity changes. The horizontal scrollbar requires a measured viewport and positive overflow
before adding chrome or spacing. Genuine narrow-pane overflow remains visible; default saveable scrolling and
per-capture scroll/disclosure resets are preserved. No stale payload is held under a new selection.

All three new geometry cases failed against the previous implementation and pass after the fix: unmeasured
scrollbar height, header measurement through URL changes, and navigation position on every rendered selection
frame. Wide and narrow panes are covered. All 197 relevant tests passed (Traffic 109, HTTP panel 38, UI core 24,
app shell 26) with no failures/errors/skips. Desktop and shared Android/iOS UI compilation, all six architecture
checks and git diff --check passed using isolated outputs without launching the app or opening the user database.
Logs: `/tmp/knet-inspector-geometry-baseline.log` and `/tmp/knet-inspector-geometry-verification.log`.

## Stable Traffic inspector selection (2026-11-12) [COMPLETED]

Removed whole-inspector composition keys from Overview, opaque/TLS and protocol-message views. Shared inspector
components reset only identity-owned scroll state; disclosure still resets per capture without remounting the pane.
Cached terminal payloads and annotations are applied atomically with selection inside the existing bounded LRU.
Same-item refreshes retain their own prepared details, active exchanges refresh on revisit, and annotation observers
start with retained same-item data while still applying genuine annotation removal.

Response tabs remain mounted during preparation instead of briefly displaying No Response. Live message-page
updates preserve an unchanged selected preview, repeated selection is a no-op, and async payload commits are fenced
by exchange/message/parent identity. New uncached selections never reuse another capture's payload.

The regression baseline reproduced the intermediate cached loading state and viewport remount. Added nine cases
covering viewport/node retention, scroll reset, response navigation, cached annotations, active exchange freshness,
live message-page updates and late payloads; strengthened the existing immediate-cache-selection test.
All 194 relevant tests passed: Traffic 106, HTTP panel 38, shared UI core 24 and app shell 26, with zero failures,
errors or skips. Desktop compilation, shared UI-core Android/iOS simulator compilation, all six architecture checks
and git diff --check passed. Verification used isolated outputs without opening the desktop app or user database.
Logs: `/tmp/knet-inspector-selection-baseline.log`, `/tmp/knet-inspector-stability.log` and
`/tmp/knet-inspector-stability-final.log`. See `docs/traffic_inspector_redesign.md` for the follow-up behavior.

## Protocol-aware Traffic inspector redesign (2026-11-12) [COMPLETED]

Implemented the approved inspector across HTTP/HTTPS/HTTP2, GraphQL, WebSocket/GraphQL WebSocket, gRPC,
SSE and opaque TLS/TCP/UDP/QUIC records using the existing KNet theme. Shared persistent endpoint/metric headers,
aligned fields, message list/detail viewports, one scrolling overview and collapsed technical details are in place.
Only meaningful completed protocol documents are shown; skipped candidates are hidden and failed analysis stays
secondary to the network result. Transport, RPC and stream outcomes remain distinct, including refused upgrades.

Streaming workspaces are available before their first message. Protocol engines own selected-message fields;
optional GraphQL WebSocket operation names use bounded, identity-fenced durable history with explicit gaps.
Binary, unavailable and truncated previews remain truthful. Request export, response body/header/cookie copy,
Request/Response/Timeline navigation and protected future-connection actions are retained. UDP/QUIC remains
metadata-only. Selection changes reset view-local scrolling/disclosure without altering saved handling rules.

Added 30 regression cases across presentation, preview/context budgets, cancellation, protocol decoders, Room
ordering, response failures, protected actions and headless UI rendering. All 454 tests across UI core (24),
Traffic (98), HTTP panel (37), app shell (26), application (62), gRPC (22), GraphQL WebSocket (21), WebSocket (27),
SSE (28) and desktop data (109) passed with zero failures/errors/skips. Desktop compilation, shared UI-core Android
and iOS simulator compilation, all six architecture checks, ledger validation and git diff --check passed.
The ledger still reports 93 open software requirements outside this scoped redesign; this does not claim universal
network qualification. Physical-device testing remains separate. Populated protocol views, TLS rejection,
UDP/QUIC and narrow/larger-font renders were inspected without launching the app or opening the user database.
See `docs/traffic_inspector_redesign.md` for behavior, bounds and verification details.

## Consistent Network Conditions profile names (2026-11-12) [COMPLETED]

Use the canonical profile-list name No throttling for the merged unlimited choice in the workspace and Traffic
shortcut. Read this display name from the built-in catalog, preserving one choice, existing stored IDs and
matching behavior. Update existing selector regressions and verify both feature UI suites and desktop compilation.

Both selectors and the Traffic summary now read No throttling directly from the built-in profile catalog, matching
the Profiles list. The merged unlimited option remains unique for existing null and no-throttling saved IDs.
All 71 relevant tests passed (Network Conditions 45, app shell 26), with zero failures/errors/skips; desktop
compilation, all six architecture checks and git diff --check passed. Verification used isolated outputs without
launching the desktop application or changing the user database.

## Table header scrollbar gutter repair (2026-11-12) [COMPLETED]

Keep shared manager-table header backgrounds edge-to-edge and place vertical scrollbar tracks below the measured
header, within the row viewport. Preserve header/body horizontal alignment, pinned horizontal scrolling, lazy
rows and visible empty states. Reserve scrollbar space only for actual overflow and verify normal/larger-text,
wide/narrow layouts in both Network Conditions and Protected Traffic without launching the desktop app.

Reproduced the right-edge header gap with a failing rendered-pixel regression. The shared viewport now owns a
separate measured-header slot, extends its background across the scrollbar lane and confines the vertical track
to the row viewport. Header/rows retain one horizontal scroll owner; absent scrollbars reserve no gutter.
Network Conditions Rules/Profiles and Protected Traffic use the same contract. All 119 relevant tests passed
(UI core 24, Network Conditions 45, Protected Traffic 24, app shell 26), with zero failures/errors/skips.
The new checks cover measured header height, narrow/large-text scrolling, column alignment and short tables.
Desktop and shared Android/iOS simulator compilation, all six architecture checks, ledger validation and
git diff --check passed. Actual wide Profiles and narrow overflow renders were reviewed; builds used isolated
outputs without opening the desktop application or user database.

## Network Conditions preset cleanup (2026-11-12) [COMPLETED]

Merge the global selector's Domain rules only and No throttling representations into one No global throttling
choice in the workspace and Traffic shortcut. Preserve saved IDs, rule exceptions, disabled state and custom
profiles. Rename Lossy / unstable to Unstable connection without changing its parameters or stable ID. Remove
the unreferenced legacy simulator catalog and its isolated implementation/tests; retain production-engine coverage.
Verify saved-state compatibility, global and rule selectors, live shaping, persistence and desktop compilation
with isolated outputs and no desktop application launch.

Delivered one shared No global throttling option in both selectors, preserving saved null/no-throttling IDs
during rendering and retaining No throttling rule exceptions/custom unlimited profiles. Unstable connection
retains the lossy-unstable ID and all configured effects. Removed the unreferenced legacy simulator path,
its implementation-only tests/fixture and its direct logger dependency; canonical runtime coverage remains.
All 222 relevant tests passed: domain 95, production simulator 48, Room network-condition persistence 10,
Network Conditions UI 45 and app shell 24, with zero failures/errors/skips. Desktop compilation, all six
architecture checks, qualification-ledger validation and git diff --check passed. Saved-ID restoration, rule
precedence, both selectors and actual UI renders were checked. No desktop application or user database was opened.

## Hover-only tooltip dismissal repair (2026-11-12) [COMPLETED]

Reproduce the focused-control hover-exit sequence reported after TLS help was added. Make shared descriptive
tooltips visible only while the pointer remains inside their control or menu row, dismiss immediately on exit,
and prevent retained focus from reopening them. Keep accessible descriptions and keyboard selection. Verify
focused field/menu exit, moving onto the tooltip itself, cancellation before the delay and clean re-entry.

Reproduced both focused-field and focused-menu failures before fixing the shared tooltip host. Popup visibility
now requires pointer hover; focus neither keeps help alive nor restarts its delay after exit. Descriptions remain
available through accessibility semantics, and keyboard navigation/selection still work. All 71 relevant tests
passed across UI core (24), Protected Traffic (24) and app shell (23), with zero failures/errors/skips. Desktop
and shared Android/iOS simulator compilation, all six architecture checks and git diff --check passed. Verification
used isolated outputs without launching the desktop application. This supersedes the earlier focus-triggered
popup behavior described in the initial TLS help phase.

## TLS handling hover descriptions (2026-11-12) [COMPLETED]

Add optional descriptions to the shared dropdown, shown after a short hover or keyboard-focus delay without
changing field/menu dimensions. Use KNet-themed, window-bounded, non-focusable tooltips for the selected TLS mode
and every menu option. Explain certificate-rejection fallback, client reconnect, encrypted metadata, saved-rule
precedence and new-connection scope. Verify interaction, selection, accessibility and compact layouts through
headless tests and isolated compilation without launching the desktop app.

Delivered optional shared dropdown descriptions and KNet-themed 500ms hover/focus help for the selected TLS mode
and every option. Descriptions expose matching accessibility text and clarify eligible later-connection fallback,
client reconnect, encrypted metadata, explicit-rule precedence and new-connection scope. Help avoids the whole
menu in narrow windows, suppresses duplicate overflow previews and cancels stale/pending presentation. Shared
anchor/row routing also preserves arrow navigation and Enter/Space selection across desktop popup layers.
All 69 relevant tests passed across UI core (24), Protected Traffic (24) and app shell (21), with zero failures,
errors or skips. Desktop and UI-core Android/iOS simulator compilation, all six architecture checks and
git diff --check passed. Actual manager and narrow/larger-text renders were reviewed. Builds used isolated outputs
without opening the desktop application or user database.

## Companion complete redesign and saved desktops (2026-11-12) [COMPLETED — PHYSICAL CHECKS PENDING]

Implement the approved six design boards across the shared Android/iOS interface: connection and camera
access, verification-first certificate setup, platform installation guidance, operational Home, saved-desktop
management, safe switching, permission explanations and recovery. Keep KNet theme tokens, compact reusable
chrome and status rows, scrollable content with reachable bottom actions, and authoritative runtime states.
Preserve existing registrations and independently scoped certificate enrollments; serialize handoffs, stop
inspection before switching, authenticate the target, and resume only when its certificate setup permits it.
Add application/presentation and rendered UI regression cases, review actual renders including compact/larger
text layouts, and run shared qualification plus Android/iOS builds. Physical-device checks remain separate.

Delivered all 18 proposed screens/states across the shared Android/iOS root, reusable mobile chrome/status/actions,
verification-first setup, platform guidance, native scanner integration, VPN explanation and recovery. Saved desktop
management supports add, switch and confirmed forget without clearing other pairings. Handoffs stop capture before
identity verification and selection; explicit retry retains prior running intent while fresh trust/onboarding and
native consent remain mandatory. Inactive endpoint recovery cannot select a desktop early. Home rejects stale
availability and mismatched-root trust. Removed obsolete bitmap artwork and repaired the verified Android preview.

All 469 relevant automated test executions passed with zero failures/errors/skips, including domain, presentation,
persistence, actual shared UI interactions/renders, Android adapters and iOS simulator coverage. Shared qualification,
iOS foundation qualification, all six architecture checks, Android app unit tests/debug APK assembly and iOS simulator
framework linking passed. Final builds used isolated outputs and did not install or launch either product. Render
review covered every proposed state plus compact/larger-text layouts. See `docs/companion_ui.md` for screen mapping,
handoff semantics and remaining physical-device checks. Verification logs: `/tmp/knet-companion-redesign-final.log`
and `/tmp/knet-companion-redesign-preview-check.log`.

## Companion circular-control design (2026-11-13) [COMPLETED — PHYSICAL CHECKS PENDING]

Replace the previous Companion visual treatment with the approved 21 individual mobile mockups: branded header,
inline desktop selection, compact setup progress, circular primary controls and one quiet status panel. Apply the
same visual language to camera access, pairing, certificate setup, Home lifecycle, desktop handoffs and permission
explanations. Preserve the existing verification-first and safe multi-desktop behavior. Review rendered screens,
cover interactions and compact/larger-text layouts, and run shared qualification plus Android/iOS builds. Physical
device checks remain pending; no app installation or user database access is part of this phase.

Delivered the approved 21 individual Companion screen/state designs through reusable circular controls, branded
chrome, inline desktop selection, setup milestones, quiet status panels and mobile typography. Primary circles
and captions form one accessible action; busy states expose progress without accepting taps. Green marks verified
trust and running inspection, while transport connectivity alone never claims capture is active. Progress is static
with reduced motion. Native preview leaves composition during pairing. Guidance keeps native Settings actions
reachable, and compact/larger-text layouts preserve scroll access without clipping content.

All 474 automated tests passed with zero failures/errors/skips, including 36 shared UI tests, actual rendered
interactions, reduced-motion image checks and the existing safe pairing/handoff/persistence coverage. Reviewed
all 21 screen/state renders plus compact and larger-text variants. Shared qualification, iOS foundation qualification,
all six architecture checks, Android app unit tests/debug APK assembly, iOS simulator framework linking and
`git diff --check` passed. Builds used isolated outputs without installing/launching a product or accessing the user
database. Physical camera, certificate installation, VPN and multi-desktop checks remain pending as documented in
`docs/companion_ui.md`. Final log: `/tmp/knet-companion-circular-final.log`; debug APK:
`/tmp/knet-companion-circular-build/products/companion/androidApp/outputs/apk/debug/androidApp-debug.apk`.

## Companion direct camera permission flow (2026-11-13) [COMPLETED — PHYSICAL CHECKS PENDING]

Make Scan request native camera permission immediately, retain Connect after denial, and retry only after another
explicit Scan tap while the OS permits prompting. When Settings is required, that tap opens the approved KNet
bottom sheet with Open Settings, Choose QR image and Not now. Automatically open the scanner after a grant,
including return from Settings. Keep gallery pairing independent of camera permission and render its main-screen
action as a visible secondary button. Cover denial/retry, blocked access, duplicate taps, Settings return, gallery
fallback and compact layouts, then run shared/Android/iOS qualification without launching either product.

Delivered direct Scan-to-native permission entry, OS-state-based retry/Settings routing, the approved dismissible
camera recovery sheet, automatic scanner opening after a grant and a bordered QR-image button with a shared KNet
image icon. Removed the extra full-screen permission step. Native adapters guard in-flight requests; Android
retains unresolved denial history across recreation and clears it on grant for later permission expiry. Gallery
selection remains independent of camera permission and cancels pending camera intent.

All 481 automated tests passed with zero failures/errors/skips, including 41 shared UI tests and 13 Android app
unit tests. Added regressions for asynchronous grant, duplicate taps, repeated denial, blocked access, Settings
return with/without grant, Not now/close dismissal, gallery fallback, existing grants and compact/larger-text
sheet actions. Reviewed actual normal/large sheet renders and the main QR-image button. Shared and iOS foundation
qualification, all six architecture checks, Android debug APK assembly, iOS simulator framework linking and
`git diff --check` passed. No product was installed/launched and no user database was opened. Physical permission
prompts, Settings return and real camera scanning remain pending. Final log: `/tmp/knet-companion-permission-final.log`.

## Desktop QR invalidation after Companion scan (2026-11-13) [COMPLETED — PHYSICAL SCAN CHECK PENDING]

Observe availability of the exact one-time bootstrap displayed by Connect Device. Once Desktop accepts its
redemption, remove the QR from presentation immediately and show This QR code has expired with a Regenerate QR
action. Preserve timed expiry, one-use enforcement, refresh/network/close lifecycle and the current Companion
pairing exchange. Cover valid/invalid/replayed redemption, late events from older QR codes, immediate consumption,
manual regeneration and rendered recovery without opening the desktop application or user database.

Delivered replayable, non-secret availability for the exact displayed bootstrap through an application use case.
The bounded onboarding store publishes its pending identity snapshot under the same lock as one-shot consumption
and expiry pruning. The drawer combines availability and its existing countdown in one collector, removes the
QR on valid redemption and offers This QR code has expired. Click to regenerate. / Regenerate QR. Regeneration
is explicit; late redemption/replay of an older QR cannot expire its replacement. Closing/network replacement
cancels the old observer. No Companion wire format, secret lifetime or pairing acceptance policy changed.

All 119 relevant tests passed with zero failures/errors/skips: application desktop 62, connectivity desktop 35,
Connect Device 14 and product gateway 8. New coverage checks immediate invalidation without a countdown tick,
invalid and replayed input, late old scans, regeneration, pre-observation consumption, concurrent one-shot claims,
exact-identity isolation, rendered QR removal and compact/larger-text recovery. Desktop product compilation,
all six architecture checks and git diff --check passed. Actual normal/compact drawer renders were reviewed.
Qualification used isolated outputs without launching the desktop application or user database. A real Companion
camera scan remains a manual check. Final log: `/tmp/knet-qr-consumed-final.log`.

## GraphQL persisted-query support (2026-11-13) [COMPLETED]

Recognize Apollo persisted-query envelopes in GET/POST, distinguish hash-only requests from malformed/missing
documents, and display the hash and query provenance. Learn bounded endpoint-scoped mappings only from complete
captured documents whose original bytes match the supplied SHA-256; support explicit manifest import and keep
unknown source unavailable. Derived query resolution must never rewrite the captured request or silently insert
documents into replay/edit buffers. Repair hash-only API Studio hydration and preserve extensions/variables.
Cover malformed metadata, exact hashing, scope isolation, cache bounds/expiry, APQ fallback capture, import,
operation matching, source-preserving edits and actual shared viewer behavior before desktop qualification.

Core implementation is in place: typed persisted metadata/provenance, verified endpoint-scoped bounded catalog,
GET/POST/batch resolution, atomic manifest validation/import, source-preserving edits, shared viewers and live
rule matching. First qualification passed protocol/formatter/shared HTTP-panel tests and desktop compilation.
Remaining qualification covers reactive Traffic/interception preparation, API Studio replay/import and rendered
unknown/resolved states before final status.

Capture-to-Room APQ sequencing, product catalog/use-case composition/cleanup and compressed-source learning now
have passing integration/unit coverage. A final review identified two current-view details to qualify: Overview/query
shortcut invalidation and quick-add fallback when an older annotation recorded source as unavailable. Both now use
current verified facts while retaining original annotations/bytes. Final focused regression run is in progress.

Completed qualification: **449 tests passed, zero failures/errors/skips** across protocol (60), formatter (63),
application (66), shared HTTP panel (54), Traffic (119), interception (8), API Studio (62), selected product/DI
suites (8), and capture/persistence/semantic integration suites (9). Desktop compilation, all six architecture
checks and `git diff --check` passed. New coverage includes exact hashes, provenance/source isolation, bounded
cache/import/encoding behavior, concurrent access, raw-preserving editing and replay, reactive Overview/query
shortcut/quick-add facts, actual shared viewer rendering, Room capture and DI cleanup. Reviewed unknown/resolved
viewer and compact import toolbar renders. Final log: `/tmp/knet-persisted-final.log`.

Implementation and automated qualification are complete; physical-client APQ/device checks remain manual as
listed in `docs/graphql_persisted_queries.md`. No product was installed/launched or user database accessed. No
new library or Room migration was added. Catalog mappings remain bounded and process-local rather than being
persisted in saved requests.

## Traffic single-divider boundary (2026-11-13) [COMPLETED]

Replace the layered table/inspector seam with one theme-owned 1 dp separator. Add an opt-in reusable split-pane
style with an overlaid 8 dp hit target and stable hover/drag/focus emphasis. Remove adjoining vertical frames
from the Traffic inspector, tabs, table header and statistics footer while retaining horizontal separators and
the table's internal scrollbars. Verify rendered boundary pixels, hover exit, pointer drag, keyboard resizing,
compact layout and existing Traffic inspector behavior; other split layouts retain their current default style.

Implemented `SplitPaneDividerStyle.SINGLE_LINE` in UI core with one theme divider and an overlaid theme-owned
8 dp input target. Hover/focus/drag change color only. Traffic opts in; existing callers retain the gutter style.
A shared horizontal-border policy removes competing side frames from the header, tabs and statistics bar; the
inspector outer frame is removed. Row selection and the existing internal scrollbars remain intact.

Qualification passed **152 tests (UI core 32, Traffic 120), zero failures/errors/skips**, desktop compilation,
all six architecture checks, shared UI Android compilation and iOS simulator compilation. Pixel tests verify
one logical-pixel boundary at both pixel densities, default-style compatibility, no layout shift on hover, hover
exit, dragging from the invisible target through pointer capture, keyboard limits, and the actual wide/compact
Traffic table/header/footer/inspector composition. Wide/compact and interaction renders were reviewed.
Final log: `/tmp/knet-traffic-divider-check.log`. No product installation or user database access was required.

## Smart and manual Traffic auto scroll (2026-11-14) [COMPLETED]

Replace the Auto Scroll toggle with an Auto scroll mode selector (Smart by default, Manual with
an explicit switch). Smart follows at the exact top and preserves the viewport while browsing
history. Show a source/filter-scoped new-traffic count in the existing footer with a jump-to-latest
action. Keep source workspaces, inspector selection, clearing, paging and saved preferences stable.
Verified exact-top and partial-row policy, real wheel and scrollbar dragging, Manual on/off and one-time
jumps, stable history/selection/footer, saved settings, rapid controls and in-flight refresh races. Room
fixtures cover independent HTTP/opaque sequences, filters/source scoping, equal/backdated timestamps,
deletions, lifecycle-only updates, and 1,500 new arrivals beyond the UI row bound. Lightweight reading
checkpoints survive row-cache eviction; no body bytes or additional collectors are retained.

Qualification: Traffic 144 tests, app shell 38, application 76, domain 95, storage 7, data 138 (with focused
history/settings reruns), and UI core 32 passed with zero failures/errors/skips. Desktop compilation and all
six architecture checks passed, along with shared UI-core Android/iOS Simulator compilation.
Details are in `docs/traffic_auto_scroll.md`; final log:
`/tmp/knet-smart-scroll-final.log`. Rendered Smart/Manual interactions ran in isolated offscreen scenes;
the running desktop and user database were not modified.

## Traffic scrollbar content clearance (2026-11-13) [COMPLETED]

Reserve a shared UI-core scrollbar gutter before measuring/scrolling Traffic columns. Clip header and rows to
the same reduced viewport, keep scrollbar chrome pinned outside it, and shorten the horizontal track by the
same gutter. Preserve the single split divider. Verify wide/narrow and larger-text renders, horizontal/vertical
scrolling and empty/short-list transitions so content and selected-row paint never occupy the scrollbar lane.

Implemented the measured-overflow gutter policy as a shared UI-core helper, reused by manager tables and Traffic.
Traffic now resolves column widths against the content viewport, clips header/rows before the scrollbar lane,
keeps the header background and separator full-width, and excludes the gutter from the horizontal track. Empty
lists suppress stale scrollbar chrome. The vertical thumb is inset within the gutter to avoid the adjacent split
resize target.

Qualification passed **155 tests (UI core 32, Traffic 123), zero failures/errors/skips**, desktop compilation,
all six architecture checks and shared UI Android/iOS simulator compilation. New rendered regressions check
all pixels in the clearance lane, selected-row paint, wide/narrow and larger-text layouts, horizontal/vertical
scrolling, short/empty/overflow transitions, and actual thumb dragging beside the divider without pane resizing.
Wide and narrow/scrolled renders were reviewed. Log: `/tmp/knet-traffic-scrollbar-check.log`.

## Stable wrapped body scrolling (2026-11-13) [COMPLETED]

Fix shared code-editor thumb jumps around very tall wrapped logical lines. Replace visible-item average metrics
with width/document-specific height tracking while retaining lazy rendering and compact sparse numeric data.
Prevent fold/syntax refreshes and caret reveal from overriding manual scrollbar gestures; reserve scrollbar
clearance for code content. Cover long fields, forward/reverse dragging, stationary thumb stability, viewport
resizing/folding, request/response reuse, search/caret navigation, selection and unwrapped behavior.

Completed with a shared sparse prefix-height index, background cacheless Compose text measurement, and a
pixel-based scrollbar adapter. Long wrapped fields no longer change document geometry as they enter the
viewport. Pointer/wheel/selection gestures cancel caret reveal; syntax and uncollapsed fold refreshes cannot
replay it. Explicit navigation reveals the correct visual part of a tall row. Right/bottom scrollbar lanes
keep source text and selection inside the content viewport.

Validation: 14 new regression cases (5 geometry unit cases and 9 rendered Compose interaction/layout cases),
including a 566-line document with a 64 KiB wrapped Unicode field, forward/reverse and endpoint thumb dragging,
stationary held-pointer stability, active editable rows, caret/search navigation, whole-document selection,
late folding, resizing/collapsing, larger text, gutter pixel clearance, and unwrapped mode. The 100,000-row
uniform geometry case retains no per-row arrays; exceptional rows retain 12 bytes of numeric data each.
All 346 tests passed across codeEditor (99), httpPanel (54), Traffic (123), API Studio (62), and Intercepts (8).
Desktop compilation and all six architecture checks passed. Rendered evidence is in
`/tmp/knet-editor-scroll-long-field.png`, `/tmp/knet-editor-scroll-larger-text-clearance.png`, and
`/tmp/knet-editor-scroll-unwrapped.png`; build log: `/tmp/knet-editor-scroll-final.log`.
Automated qualification did not open the running desktop app or original capture. The user subsequently
confirmed that the scrolling and complete selected-row frame fixes work in the running app.

## Complete Traffic row selection outline (2026-11-13) [COMPLETED]

Pin the selected-row frame to the visible table viewport rather than the horizontally scrolling column width.
Keep all four edges visible before the scrollbar lane, preserve text clearance and shared header/row alignment,
and verify wide/narrow layouts, horizontal offsets, vertical scrolling, and selection changes with rendered pixels.

Moved the Traffic selected-row outline from the horizontally scrolling cells to viewport-owned drawing after
scrollbar clearance. All four edges remain visible before the scrollbar lane; vertical lazy-row positions move
the frame without an input overlay. Two rendered regressions reproduced the missing right edge before the fix
and now verify complete frame pixels at wide/narrow sizes, both horizontal endpoints, selection/vertical-scroll
updates, stale-edge removal, and an untouched scrollbar gutter. All 125 Traffic tests passed with zero
failures/errors/skips, along with desktop compilation and all six architecture checks. Reviewed
`/tmp/knet-traffic-scrollbar-complete-selection-680.png` and the 1200 px render.
Build log: `/tmp/knet-traffic-selection-check.log`.

## Auto scroll mode transition polish (2026-11-14) [COMPLETED]

Animated the selected label inside the existing dropdown anchor and added a shared inline width/fade
reveal for the Manual switch, including its spacing and On/Off width changes. The outgoing switch is
disabled during exit, saved behavior is retained, and reduced motion uses immediate transitions.

All 217 UI regressions passed (Traffic 147, app shell 38, UI core 32), including three new frame-level
cases for intermediate enter/exit widths, fixed height/right edge and anchor identity, rapid reversal,
and reduced motion. Desktop, Android shared UI and iOS Simulator compilation and all six architecture
checks passed. Log: `/tmp/knet-auto-scroll-motion-final.log`. The running app was not relaunched.

## Progressive Traffic last-seen tracking (2026-11-14) [COMPLETED]

Implemented progressive last-seen checkpoints from fully visible canonical rows. Counts decrease while
browsing (19 to 18 to 17); explicit Jump to latest and reaching the actual newest row acknowledge the
remaining batch. The top of an old loaded window pages newer records adjacently without jumping.
Typed chronological anchors preserve both paging directions across the 1,000-row window bound and tab
switches. Insertion snapshots keep late/backdated admissions unread until viewed or acknowledged.
Viewport epochs and read revisions fence stale UI/count results; background device clearing does not
block the active reader. Smart/Manual mode and motion behavior remain intact.

All 421 automated cases passed: Traffic 158, app shell 38, application 77, data 141, storage 7, with zero
failures/errors/skips. Coverage includes the exact 19-request scenario, partial rows, one-time jump in
Manual off, mixed HTTP/opaque equal-time ordering, backdated/deleted records, 1,500-arrival traversal,
older-tail eviction, source/filter/clear replacement, tab restoration, in-flight count races, failure
retry suppression and rendered anchor/visibility interactions. Desktop compilation and all six
architecture checks passed. Logs: `/tmp/knet-progressive-read-qualification.log` and
`/tmp/knet-progressive-read-final.log`. No running app or user database was modified.

## Companion recovery after desktop restart (2026-11-14) [COMPLETED]

Reproduce and repair VPN-owned authenticated control-session recovery after graceful/abrupt desktop
shutdown, keep retry ownership alive until explicit stop or revocation, and project reconnecting versus
confirmed connected status accurately. Reuse existing credentials, device identity, heartbeat protocol
and capture-independent desktop control service. Qualify real socket restart recovery, cancellation,
missing replies, repeated/long outages, revocation, identity switches and platform owners.

Reproduced both failure paths with failing regression tests: connection-local cancellation terminated
the VPN's retry worker, and UNSUPPORTED packet shaping disabled the only silence watchdog. Implemented
typed socket-loss normalization, independent receive deadlines, credential-rotation handling,
run-fenced Android connection projection and iOS native reasserting projection.

Final qualification passed 306 tests with zero failures, errors or skips: application 69, Android
connectivity 99, presentation 65, Android DI one, Android product 13, iOS connectivity 31, iOS packet
extension 13 and desktop control gateway 15. Added 17 test cases plus EOF assertions in the existing
native socket test. The real Android TLS client recovers to a newly bound listener with the same pin,
credential and VPN run; three fresh desktop presence instances regain the existing device on START
without capture or enrollment. Virtual-time tests cover socket cancellation at connect/send/receive,
silence with unsupported shaping, repeated restarts, a ten-minute outage, true owner cancellation,
identity switches, credential rotation and terminal revocation. Native status tests cover iOS recovery,
reconnection completion and late notifications after stop.

Android debug assembly, iOS device compilation, Simulator framework linking, desktop compilation and
all six architecture checks passed. Logs: `/tmp/knet-companion-recovery-reproduction.log`,
`/tmp/knet-companion-recovery-tests.log` and `/tmp/knet-companion-recovery-qualification.log`.
The user subsequently confirmed that Companion recovery after desktop restart is working on their
device. The broader physical restart/long-outage matrix and signed iOS verification remain [PENDING].
Automated qualification did not change the running desktop, installed Companion or real user database.
See `docs/companion_desktop_restart_recovery.md` for the procedure.
