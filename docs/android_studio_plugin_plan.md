# KNet for Android Studio

## Goal

Ship an Android Studio plugin with the same workflows and protocol capabilities as KNet Desktop.
Developers install the plugin once and work inside Android Studio. The plugin follows the active IDE
theme and starts the KNet runtime as a local background process. The standalone product continues
to serve QA and other teams through the same runtime and shared Compose screens.

Use the Desktop build from the same source revision as the parity reference. Record every visible
action and workflow, including its availability rules and error states. Include the experimental
capabilities exposed by that Desktop build at the same maturity level.

## Module layout

| Module | Responsibility |
| --- | --- |
| `:products:desktop` | Standalone entry point, desktop window, and native packaging. Starts the shared runtime in-process and hosts the shared workspace. |
| `:products:idePlugin` | Android Studio tool window, IDE theme mapping, IDE-specific actions and dialogs, background process launch, and runtime client. Packages the runtime for the developer during plugin installation. |
| [`:runtime:desktop`](../runtime/desktop/MODULE.md) | Shared service assembly, startup, and shutdown. Reuses KNet’s application, proxy, storage, and connectivity modules. The plugin launches its entry point in a separate JVM. |
| [`:ui:desktop:apiStudio:bindings`](../ui/desktop/apiStudio/bindings/MODULE.md) | Shared API Studio view-model and protocol contribution bindings for both products. |
| `:ui:desktop:app` and feature UI modules | Shared workspace scaffold, Traffic, API Studio, and feature screens. Accept theme and host services from the product entry point. |
| `:application:desktop` | Existing application contracts and use cases. Hosts the shared operations that the local runtime interface exposes. |

The current [Desktop bootstrap](../products/desktop/src/jvmMain/kotlin/com/devuloopers/knet/products/desktop/bootstrap/DesktopBootstrap.kt)
delegates service assembly and startup policies to `DesktopRuntime` before loading its UI bindings
and opening the window. Desktop mounts
[`KNetApplicationWorkspace`](../ui/desktop/app/src/jvmMain/kotlin/com/devuloopers/knet/ui/desktop/app/workspace/KNetApplicationWorkspace.kt)
under its own theme. The plugin can mount the same workspace once the runtime client supplies the
application services it needs.
The IDE owns docking and project lifetime. The runtime owns capture state, SQLite and the body store,
pairing, certificates, API Studio execution, and rule enforcement.

## Build the docked workspace

The `knet.androidStudioPath` Gradle property enables the Android Studio product and points it at a
local IDE SDK. Use the Android Studio installation directory containing `product-info.json`.
The build writes an installable development archive to `products/idePlugin/build/distributions`.
Its Gradle IDE sandbox lives in `products/idePlugin/build/ide-sandbox`.
Test changed builds in fresh sandboxes. The plugin launches the child process from a temporary
copy of its runtime libraries so Android Studio can replace the installed plugin files while the
previous child closes. The IDE reclaims the launch copy after the child exits.
Traffic Clear and device Close use a separate deadline for writer drain and source-scoped metadata
deletion. The interactive request watchdog retains its shorter deadline.

```powershell
$studio = 'C:/Program Files/Android/Android Studio1'
.\gradlew.bat "-Pknet.androidStudioPath=$studio" :products:idePlugin:buildPlugin
```

Open **KNet** from the Android Studio or IntelliJ IDEA tool-window bar. Opening the live workspace launches the bundled
KNet process and loads its saved traffic. **Connect Device** opens the shared Desktop workspace
with **Wi-Fi Proxy Setup** and **Connect Companion App** cards. Each card opens its setup drawer
on the right. **Pair Companion** in the Traffic toolbar goes directly to the Companion drawer.
The drawers offer **Start proxy** when the proxy is stopped. An expired or redeemed Companion
invitation can be regenerated from the drawer.
On Windows, **Start proxy** checks the active listener executable and ports against effective firewall
policy. A confirmed missing rule can bring up Windows administrator approval for a Private-network,
local-subnet rule. The setup drawers let users retry or copy the current rule details for IT.
Standalone KNet uses the same check and repair logic.
**Refresh QR** replaces a displayed code in place. The QR area shows progress and fades in the
replacement while the drawer keeps its scroll position.
The packaged UI check using Android Studio's renderer verified both cards and drawers, the Wi-Fi
setup URL, the Companion QR lifecycle, and the Traffic shortcut. A live runtime check verified the
setup portal and invitation creation and availability. The subprocess tests verified that
starting device setup while capture is paused preserves forwarding and leaves capture paused.
The IDE runtime has its own profile, capture history, settings, and listeners. It shares the
machine identity and certificate authority in the user's `.knet` directory with standalone KNet.
For a second development sandbox alongside an active capture, launch it with a distinct
`-Dknet.ide.proxyPort` value and reserve the next four ports for its Companion listeners.

The sandbox can show synthetic HTTP exchanges when started with the `knet.ide.fixture` VM property
set to `true`. The sidebar expands over the Traffic workspace on hover. Hovering over a captured
JWT opens the inline preview.

The docked workspace gives Desktop's **Other traffic** and device tabs one 40 dp row with the
IDE's tool-window actions on the right. The plugin hosts the native action group with KNet's tool
window context and hides the IDE header when it can install the toolbar. If the decorator API is
unavailable, the IDE header supplies the actions. Selection and presence follow navigation across
the workspace, and Close uses the clicked tab's registration identity.

**API Studio** opens the shared Desktop Collections sidebar and HTTP, WebSocket, GraphQL WS, and
gRPC editors inside the docked workspace. **Send to API Studio** opens a captured request from
Traffic. The IDE profile's runtime stores collections and drafts and executes requests, native
sessions, scripts, and exports. The host IDE supplies the theme and renderer.
The packaged editor check covered all four tabs, scrolling, and navigation. Loopback checks covered
HTTP execution and Traffic handoff, response copy and HAR export, WebSocket messages, a GraphQL WS
subscription, and gRPC descriptor import and invocation. The IDE host uses the Lifecycle Compose
adapter compatible with Studio 261 and the IDE's coroutine library.

## Marketplace package

In the KNet tool window, **Settings → Updates** shows the installed plugin version. **Open Plugin
Settings** opens the IDE's Plugins page, where the IDE offers compatible updates from the configured
source. **View on Marketplace** opens [KNet's listing](https://plugins.jetbrains.com/plugin/37039-knet)
for release notes and version history.

When the IDE confirms a compatible KNet update, the sidebar's **Settings** gear shows a notification
dot even when Settings is open. **Updates** shows a dot too, along with the available version and
**Open Plugin Settings** action. The plugin follows the IDE's plugin update-check preference.

The KNet plugin uses the shared IntelliJ Platform and Compose modules on branches 261 through 263.
The Marketplace plugin ID remains `com.devuloopers.knet.androidstudio` for updates to existing installations.
The ZIP contains the IDE workspace in `lib/` and the separate runtime in `runtime/lib/`. The package
check verifies that the proxy engine and Netty are absent from the IDE classpath.

Set both SDK paths to verify the same ZIP on Android Studio and IntelliJ IDEA. When both paths are
set, Gradle compiles against Android Studio and includes both SDKs in Plugin Verifier.

```powershell
$studio = 'C:/Program Files/Android/Android Studio1'
$idea = 'C:/Program Files/JetBrains/IntelliJ IDEA 2026.3.1'
.\gradlew.bat "-Pknet.androidStudioPath=$studio" "-Pknet.intellijIdeaPath=$idea" verifyArchitectureFoundation `
  :products:idePlugin:verifyKNetRuntimeIsolation :products:idePlugin:verifyPluginStructure `
  :products:idePlugin:verifyPlugin
```

The default build writes the upload artifact to `products/idePlugin/build/distributions/idePlugin-<version>.zip`. The package
uses plugin ID `com.devuloopers.knet.androidstudio`. Review the declared Studio build range with
the tested IDE build before uploading a release.

Use the Devuloopers vendor profile, the Apache 2.0 license, and the project's GitHub source link
for the first submission. Include screenshots from an isolated profile. JetBrains requires the first
upload to be made through Marketplace and reviews new and updated versions before publication.
[First upload](https://plugins.jetbrains.com/docs/marketplace/uploading-a-new-plugin.html)
[Approval guidelines](https://plugins.jetbrains.com/docs/marketplace/jetbrains-marketplace-approval-guidelines.html)

## 1. Verify the docked workspace [IN PROGRESS]

The feasibility probe registered a tool window in Android Studio build `261.26222.65.2613.16025427`.
Mixing the Desktop Skiko libraries with the IDE renderer failed during native initialization. With
the IDE’s Compose and Skiko and the required KNet dependencies, the real Traffic table and inspector
rendered off-screen. Seven device-capture cases and six API Studio execution cases passed without
opening the Desktop window.

The development plugin rendered the shared Traffic table and request inspector in a docked window
in the isolated Android Studio project using the Islands Dark theme. The archive carries the KNet
UI and contracts. Android Studio supplies Compose and Skiko. A headless package check with the IDE
renderer verified selecting a Traffic row, decoding a synthetic JWT in the floating dialog,
dismissing it with Escape or Close, and clearing its input on reopening while retaining the selected
row. The architecture and plugin structure checks and 79 focused regression tests passed. Live IDE
input and theme-switch checks are deferred.

- Build the plugin against the installed Android Studio build and use its bundled Compose and Skiko
  modules. Test KNet’s remaining dependencies under the actual plugin classloader.
- Mount the real Traffic table and inspector in a docked tool window with fixture data. Verify
  selection, scrolling, right-click menus, focus, keyboard navigation, and opening and closing the
  tool window in an isolated IDE project.
- Exit when the docked window renders and interacts without renderer or dependency errors.

## 2. Share the workspace and follow the IDE theme [IN PROGRESS]

The docked Traffic workspace reads IDE colors and UI and editor fonts, and listens for theme and
color-scheme changes. The shared application workspace accepts its theme from its host. It includes
device tabs, navigation, dialogs, and feature routing. The Traffic token preview uses
the shared Desktop components in the plugin. Live theme-switch testing has been deferred. The
remaining IDE adapters and runtime-backed features are pending.

The docked sidebar shares Desktop’s labels, icons, destination groups, and hover transition. It
collapses on pointer exit, destination selection, or Escape. The collapsed icon rail reserves a
fixed width, and the expanded rail overlays the workspace so table and inspector positions stay
stable. Unavailable destinations keep their disabled state. An off-screen check using Android
Studio's renderer verified the animation, the full expanded hover area, pointer exit, and Escape.
The plugin build, architecture checks, and 51 Desktop app and workspace tests
passed.

Right-clicking a sample Traffic row selects it and opens the shared Desktop context menu. The
sample menu shows its commands as disabled until the capture runtime can execute them. The shared
popup options use a JVM entry point provided by both Desktop and Android Studio. An off-screen
package check verified row selection, disabled commands, Escape dismissal, and nested menu
activation with an enabled test action.

- Move workspace navigation, device tabs, and confirmation flows into a hostable Compose root.
  Provide adapters for window-dependent services such as file pickers, clipboard, and shortcuts.
- Map the IDE’s active palette and fonts to [`KNetTheme`](../ui/core/src/commonMain/kotlin/com/devuloopers/knet/ui/core/foundation/theme/KNetTheme.kt).
  Apply theme changes live to tables, editors, dialogs, menus, and selection colors. Preserve KNet’s
  status distinctions and use readable colors for custom and high-contrast themes.
- Exit when the workspace can switch between IDE light, dark, and a custom theme without losing
  selection, filters, or unsaved API Studio edits. Run Desktop UI regressions against the shared root.

## 3. Run the shared runtime out of process for the plugin [IN PROGRESS]

Desktop and the plugin use the same runtime module. Desktop loads its presentation bindings after
runtime startup. The plugin opens a child JVM with its own classpath, one client per IDE instance,
and a locked profile under the IDE configuration directory. Versioned, bounded messages travel
over the inherited process pipes. The plugin starts the process on demand and can reconnect after
the process exits.

The live tool window provides source-scoped Start, Pause, Clear, and offline device Close.
It uses the shared Traffic table, filter bar, inspector, device tabs, and right-click copy presets.
The process sends HTTP and opaque-flow metadata, exact filter and arrival counts, and bounded
body previews. The IDE uses adjacent keyset pages to navigate retained history with a bounded
row cache. It uses the shared protocol-message inspector, capture file dialogs, policy editors,
certificate screen, and settings screen. The child process owns execution and persistence.

On Windows, the packaged process captured real HTTP traffic on loopback, preserved forwarding while
paused, copied captured details, filtered retained results, cleared one source without touching
another, rejected a competing profile owner, and loaded retained history after restart. The bundled
Android Studio JBR also started and stopped the packaged runtime. The focused Desktop and runtime
suites passed 25 tests, and the shared Traffic suite passed 219 tests. The physical Companion and
live Android Studio checks remain open.

- Separate runtime startup from UI launch. Package the background runtime with the plugin and test
  launch on demand, reconnect, shutdown, and recovery after a crash.
- Expose a versioned, authenticated local interface for existing application operations and live
  updates. Start with source-scoped Traffic queries, request details, and Start, Pause, and Clear.
  Use bounded previews and paged messages for large captures and streaming protocols.
- Give the runtime exclusive ownership of its profile and storage. Define and test what happens
  when a second IDE project or KNet Desktop requests the same profile. Test port conflicts, including
  recovery without interrupting an engine already in use.
- Exit when the plugin can connect to a physical Companion, capture a request, inspect it in the IDE,
  pause recording while forwarding continues, and clear one workspace without clearing another.
  Include engine restart and UI reconnect in the same qualification.

## 4. Qualify Desktop feature parity [IN PROGRESS]

Use [the shared navigation catalogue](../ui/desktop/workspace/src/jvmMain/kotlin/com/devuloopers/knet/ui/desktop/app/navigation/NavigationCatalog.kt),
the [protocol capability matrix](../README.md#protocol-capability-matrix), and the Desktop regression
suites to complete this checklist against the reference build.

| Area | Workflows to exercise in Desktop and the plugin |
| --- | --- |
| Traffic and device workspaces | Discovery and pairing, per-device and Other traffic selection, start/pause/resume, Clear and Close, filters, columns, scrolling, selection, badges, timing, payloads, protocol messages, and capture retention. |
| Inspector and developer actions | Request and response tabs, protocol-specific views, right-click menus for one or multiple selected rows, copy presets, sending a capture to API Studio, and local decoding tools available in the reference Desktop build. |
| Import and export | File picker and drag-and-drop, supported capture formats, selection and source scope, privacy options, and import/export progress, cancellation, and failure recovery. |
| API Studio | Direct and proxy-routed execution, request editors, authentication, collections, scripts, saved state, streaming workspaces, persisted GraphQL, manifest import, and read-only source viewing. |
| Traffic controls | Breakpoint authoring, request and response decisions, exact persisted-query matching, network shaping, Protected Traffic rules, and TLS tunnel fallback. |
| Setup and settings | Certificate setup and trust, Companion pairing and revocation, proxy setup, applicable OS integrations, preferences, diagnostics, and recovery messages. |

For each capability, record the source reference, workflow, test evidence for both products, and any
open gap. Share runtime and protocol tests across products. Add IDE tests for the desktop-to-plugin
boundary, including dialogs, clipboard, focus, live theme updates, and process lifecycle.

Android Studio display checks have covered live Islands Dark and Light editor changes with a draft
open, Settings and Certificates, the Protected Traffic rule form, and the Network Conditions overview.
A local HTTP/SSE fixture confirmed that capture feeds the shared Events tab and its decoded data.
Studio imported a HAR with the IDE picker, opened an unsent request, and sent it on demand to a
loopback server. The Wi-Fi setup drawer started the sandbox proxy and the Companion invitation
refreshed in place. Registration on physical hardware and OS certificate trust remain open.
Studio paged 668 retained records past its bounded cache and back to the live edge. An exact
persisted GraphQL rule paused the matching request and response. A different hash on the same
endpoint completed normally. Pause preserved forwarding, and Clear reset the list and kept its tab.
The final sandbox verified inspector focus follows the clicked Traffic row, and the hover JWT preview
showed expanded payload and header sections, local and UTC timestamps, and dismissal on pointer exit.
The focused Windows qualification passed 486 tests and plugin structure verification. The broader
API Studio and protocol suites completed. The Windows release qualification fixed the POSIX shell
quoting fixture and reran the application suite successfully.
The Android debug APK built successfully. The Windows display helper could not capture the isolated
emulator window, so the pairing, device workspace lifecycle, and VPN capture still need a device run.

## 5. Release qualification [IN PROGRESS]

Windows package and architecture checks passed. JetBrains Plugin Verifier reported compatibility
with Android Studio `AI-261.26222.65.2613.16025427`. The installed plugin stored exactly 30,000
and 40,000 live loopback requests in each of two cycles. Each Clear returned zero retained rows
and the same child captured three new HTTPS requests. Shutdown removed the runtime launch copy.
Physical Companion pairing and additional IDE and OS combinations remain open.

- Build the standalone distribution and the installable plugin against the same source revision.
  Run architecture checks and the existing Desktop capture, protocol, API Studio, and policy gates.
- Verify plugin compatibility and exercise installation, update, startup, and shutdown on each
  declared Android Studio and OS combination. Start with the installed Windows build and declare
  additional supported combinations after testing.
- Release the plugin when every Desktop workflow in the parity checklist has passing evidence in
  Android Studio, including setup, cancellation, restart, and failure recovery.
