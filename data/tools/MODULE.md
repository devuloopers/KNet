# `:data:tools`

Local persistence for the Tools workspace. Implements the application storage contract
with atomic file replacement and operating-system-backed draft protection. Both host
products bind the adapter to their own profile paths. It has no networking, capture,
database, or IDE dependencies.

See the [Text Diff guide](../../docs/text_diff.md) for the file format and key storage.
