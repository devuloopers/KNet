# KNet desktop runtime

Owns the service composition, capture profile, and process lifecycle shared by KNet Desktop and
the Android Studio plugin. The Desktop application loads its presentation bindings after starting
this runtime. The plugin uses the headless process and its local command interface.

The distribution contains the runtime's application and dependencies. It is a separate classpath
from the IDE plugin UI. See the [Android Studio plugin plan](../../docs/android_studio_plugin_plan.md)
for the lifecycle and feature qualification.
