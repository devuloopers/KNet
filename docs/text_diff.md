# Text Diff

Open **Tools** in Desktop or the IDE plugin and select the **Text Diff** card. Paste or type into
**Original** and **Modified**.
The **Text** view aligns lines and highlights changed characters. **Changes only** hides matching
rows. **Swap** reverses the sides. **Clear** erases the saved draft, empties both buffers, and resets
the editor histories. The top workspace tabs stay visible. Selecting a different device keeps the
same comparison.

**Back to Tools** opens the cards and remembers the catalog as the last view. Opening another
sidebar destination leaves the current Tools view selected internally. The next click on Tools
returns to that view, including after a restart. Desktop stores one draft per profile. The plugin
stores one per IDE project. The comparison mode and **Changes only** setting restore with both inputs.

**Decoded JWT** becomes available when both inputs are readable signed JWTs. It compares header
and payload members by name and ignores JSON object key order. Timestamp claims show their UTC
reading with the original value. The signature status compares the signature segments and labels
them as unverified. Opaque, encrypted, and malformed values can still be compared in **Text**.

`:ui:desktop:tools` renders both modes with the shared theme and editor. The profile-owned
application session restores state before accepting edits and sends updates to one worker.
The worker coalesces pending edits and drains accepted updates on orderly shutdown.
`:data:tools` replaces a versioned `workspace.v1` file containing navigation settings and a
protected draft. Comparison results are recomputed locally. Pasted values do not enter logs,
capture history, device settings, or network requests.

Windows uses user-scoped DPAPI. On macOS and Linux, the adapter encrypts drafts with AES-GCM
and keeps the key in the login Keychain or desktop Secret Service, respectively. Linux uses
the system `secret-tool` command. If the key store is unavailable, KNet shows the draft status,
saves navigation preferences, and keeps any previous encrypted draft until it can be replaced
or cleared. The editor compares up to 262,144 UTF-16 code units per side and can save up to
1,048,576 units per side. Text comparison normalizes line separators and preserves blank lines.
On large changes, the diff bounds its search, preserves matching ends, and aligns the remaining
text by position.

The IDE plugin reuses the host's native-access library. The 261 platform supplies JNA directly.
Newer hosts that package JNA in a bundled plugin use the optional JNA dependency.
