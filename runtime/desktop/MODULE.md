# `:runtime:desktop`

Owns the service composition, capture profile, and process lifecycle shared by KNet Desktop and
the IDE plugin. Desktop loads its presentation bindings after starting the runtime in-process.
The IDE plugin starts the headless runtime and uses its local command interface.

The runtime assembles the proxy, capture, Room storage, inspection, API Studio execution, and
Companion connectivity services. It owns the Companion setup portal HTML, onboarding environment,
and authenticated control gateway lifecycle. The application-settings synchronizer applies persisted
timeouts to the Studio client and breakpoint coordinator.

Ordered shutdown stops transports, drains the policy and transform scope, and then closes SQLite.
The bounded drain runs on the shutdown worker or JVM hook so it can report a timeout without
blocking the Compose event thread.

The `knet-runtime.zip` distribution contains `desktopRuntime.jar` and its dependencies. The IDE
plugin uses these libraries on the child JVM's classpath. See the
[IDE plugin plan](../../docs/android_studio_plugin_plan.md) for lifecycle and qualification.
