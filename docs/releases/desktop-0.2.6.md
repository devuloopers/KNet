
### Changes in 0.2.6

- On Windows, Desktop and the IDE plugin check firewall access for the executable and TCP ports used by device setup.
- When **Start Proxy** detects a missing rule, Windows can ask for administrator approval through PowerShell. The repair allows incoming connections from the local subnet on Private networks.
- If approval is declined, the proxy stays running. The setup drawer lets developers retry or copy the rule details for IT.

KNet Desktop 0.2.6 is compatible with KNet Companion 0.2.0.
