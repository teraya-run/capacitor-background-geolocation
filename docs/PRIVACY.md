# Privacy

This document describes what the **plugin** is designed to do. The native recording is not
implemented yet, so everything below about storage is **planned**; the no-network rule is
already checked in CI on a best-effort basis (see `scripts/check-manifest.mjs`). The app that uses it has its own privacy
obligations towards its users.

- The plugin has **no network access**: it declares no `INTERNET` permission and contains no
  network code. This is checked in CI.
- It has **no telemetry, analytics or crash reporting**, and contacts no service.
- Recorded positions are stored **only on the device**, in the app's private storage, and are
  handed to the host app only when the host app asks for them.
- Positions are recorded **only during a session** started by the host app, and are never
  collected outside one. Nothing starts automatically, including at device boot.
- Stored positions are deleted only by `clear()` (never automatically, so a long activity is
  never lost by accident) and when the app is uninstalled. The app is expected to disable Android
  cloud backup for this data (the data lives in the app's private storage).
- What the host app does with the positions afterwards (for example sending them to a server)
  is its own responsibility and must be described in its privacy policy.

The positions live in a SQLite database in the app's private storage. They are deleted by
`clear()`, by uninstalling the app, or by "Clear storage" in the Android settings. The host app
should exclude that database from Android cloud backup (`data_extraction_rules.xml` on Android 12+,
`full_backup_content.xml` before); the exact file name will be documented with the native
implementation.
