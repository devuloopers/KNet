# `:products:desktop`

## Policy and transaction shutdown

Desktop bootstrap invokes the shared runtime's ordered shutdown from the normal window-close flow.
The runtime also installs its JVM shutdown hook and owns the policy and transaction drain.

## Responsibility

Composes and launches the desktop product. This is the desktop composition root and lifecycle owner.

## Owns

- Desktop `main`, the native window, native packaging, and the startup handoff to the shared runtime.
- Standalone presentation bindings organized under `di/<feature>/`. The product loads shared API Studio
  bindings alongside them.
- Desktop shell implementations, including settings data-directory actions, behind feature-owned contracts.
- Initial native window state uses UI core's centered 80% work-area policy. The product reads AWT's usable logical
  screen bounds once, excluding native taskbar/dock reservations without applying display scaling twice. Remembered
  state retains later user resizing and maximize/restore behavior.

## Does not own

- Business rules, canonical traffic models, engine behavior, storage logic, connectivity mechanisms, reusable UI, or reusable DI modules.

## Dependency rule

May depend on all desktop implementations needed for composition. No reusable module may depend on `:products:desktop`.

## Shared runtime integration

[`:runtime:desktop`](../../runtime/desktop/MODULE.md) assembles the concrete services for Desktop and
the IDE plugin. [`:ui:desktop:apiStudio:bindings`](../../ui/desktop/apiStudio/bindings/MODULE.md) wires
the API Studio view models and protocol contributions. Protocol breakpoint extensions are contributed as
multi-bindings and collected by the application registry. GraphQL parsing is shared by its live breakpoint,
captured-rule suggestion, and asynchronous inspection bindings. Proxy composition binds runtime, capture
control, and breakpoint capture availability to process-scoped owners. Traffic composition injects application
use cases for capture state and control, pending-breakpoint projection, and smart breakpoint-draft preparation.
Breakpoint composition owns one coordinator shared by gate/control/capture-availability bindings, one
process-scoped Room synchronization repository with explicit shutdown, and explicit ViewModel dispatchers.
The auto-clear-on-startup preference is executed once from a process-owned coroutine after DI is ready; it is
not tied to Traffic ViewModel creation. The same startup coroutine first invokes the capture factory's shared
once-only recovery gate, independently of auto-clear and without waiting for Start Capture. That coroutine is
cancelled before proxy/storage shutdown.
The shared runtime starts one application-settings synchronizer. DataStore repositories remain pure while timeout
changes reach the shared API client and breakpoint coordinator once per distinct value. The runtime's `di/apistudio`
binds the canonical authored-request execution workflow, Room collection adapter, script port, and explicit
dispatchers. Its `di/proxy` owns the production canonical capture source and
the shared capture-state observer used by Traffic and API Studio. API Studio receives the local proxy route only
while canonical capture is active, so a direct or capture-paused call cannot create a Room session or Traffic row.
The same assembly injects a defensive DER copy of the process-owned KNet Root CA into the API client as
local-proxy-only trust material. It does not weaken direct or proxy-to-origin TLS verification.
Product integration tests exercise the control gateway through real TLS with generated KNet root and leaf
material; reusable connectivity modules do not gain a certificate-engine dependency for test convenience.
The Connect Device composition creates a lightweight companion bootstrap from the active LAN session and resolves
the setup portal's actual fallback port instead of assuming 8181. The complete invitation remains behind the
one-time TLS redemption route. The same process-owned control gateway completes proof-bearing pairing and atomic
credential refresh. The secured VPN/data-plane adapter remains a separate, deliberately fail-closed capability.
Cross-feature request presentation lives in `di/request`, where descriptor strategies are Koin multi-bindings
and deterministic strategy priority is enforced by the domain resolver. API Studio, Traffic, and Breakpoint
ViewModels consume only that composed use case.
No ViewModel constructor supplies a production fallback implementation.

## Protected TLS handling

The composition root binds persisted configuration, the TLS rule adapter, one bounded automatic-rejection cache and
application use cases. The cache uses the product-owned coroutine scope; authority identity/validity and canonical
session lifecycle fence temporary decisions. Both manager and Traffic actions share the same state. The existing
protectedTrafficQualification gate covers explicit policy and automatic reconnects, compatible storage, actual shaping,
Traffic/UI and composition. Physical device and entitlement gates remain separate. See `docs/automatic_tls_fallback.md`.

Desktop bootstrap uses the shared fixed-dark application theme. Startup and packaged JVM arguments also pin native
macOS appearance before the first AWT window is created. The resize-background workaround uses the same dark tokens.
See `docs/fixed_dark_application_appearance.md` for validation and native appearance scope.

## Persisted-query composition

Binds one process-local verified GraphQL catalog, bounded native manifest reader and import/observation use cases.
Container shutdown clears ephemeral source mappings. File reads retain at most the import limit plus one overflow
marker byte; the protocol extension owns validation and no database migration is needed.
See `docs/graphql_persisted_queries.md`.

## Multi-device workspace and control sessions (2026-11-13)

The composition root binds the shared Ktor endpoint, presence, telemetry and workspace use cases. The macOS/Windows
adapter uses JBR native custom title-bar capability and measured hit regions; unsupported runtimes retain complete
system decorations. macOS and Windows run/package tasks select a Java 21 JetBrains runtime by default through the
existing toolchain resolver; knet.desktop.javaHome can override it. IDE launches on unsupported runtimes retain
native decorations. Native inset changes remain product-owned; initial geometry belongs to UI-core dimensions.
See `docs/windows_title_bar.md` for behavior, runtime/firewall implications and qualification.
