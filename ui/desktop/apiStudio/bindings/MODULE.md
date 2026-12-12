# `:ui:desktop:apiStudio:bindings`

Provides the API Studio presentation bindings shared by standalone KNet and the IDE
plugin. The product that mounts the workspace supplies the matching runtime or pipe adapters.
This module links the shared HTTP, WebSocket, GraphQL WebSocket, and gRPC editors with their
view models and contribution registry.

The bindings depend on the API Studio feature and its protocol contributions. Product hosts load
the bindings after providing application services. Feature modules do not depend on the bindings.
