### Changes in 0.2.3

- Reduce Windows memory use during capture and after Clear with software rendering, tighter JVM memory settings, and network buffers that are released when their owners finish with them.
- Release the selected protocol payload as soon as Clear resets the traffic inspector. Clear keeps established WebSocket and SSE connections forwarding.
- Keep large captures easier to browse with bounded traffic paging and more focused background protocol classification.

In a Windows test with three live capture cycles and 25,000 total requests, private committed memory
settled at 354 to 358 MiB within 60 seconds of Clear, compared with 666 to 724 MiB on the previous
build. In the 15,000-request cycle, p95 proxy latency dropped from 24.6 to 11.7 ms. Clearing that
cycle took 17.9 seconds, up from 14.6 seconds.

KNet Desktop 0.2.3 is compatible with KNet Companion 0.2.0.
