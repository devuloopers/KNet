# Android Studio product

Owns KNet’s Android Studio tool window, plugin lifecycle, and mapping from the active IDE theme to
KNet’s shared Compose design tokens. The docked workspace reuses the Desktop Traffic table,
inspector, filter bar, and inline JWT preview. The application-level runtime service opens one
packaged child process per IDE instance and exchanges bounded commands over its process pipes.
The project plan defines the full feature parity milestones.

See the [Android Studio plugin plan](../../docs/android_studio_plugin_plan.md) for build instructions,
compatibility, and verification.
