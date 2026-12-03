# `:engine:sse:transport`

Owns Server-Sent Events capture and breakpoint transformation at the proxy transport boundary.
Uses the parsers and content codecs in `:engine:sse` and the streaming contracts in `:engine:proxy`.
The desktop runtime registers these adapters. Android Studio uses `:engine:sse` for presentation
without loading the transport adapters or the proxy engine in the IDE.
