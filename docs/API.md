# API reference

The TypeScript definitions in [`src/definitions.ts`](../src/definitions.ts) are the single
source of truth: every type, option and default is documented there with JSDoc.

Plugin name (JavaScript and Android): `TerayaBackgroundGeolocation`.

| Method | Purpose |
|---|---|
| `checkPermissions()` | State of the location and notification permissions |
| `requestPermissions(options?)` | Ask for them (background location is never requested) |
| `start(options)` | Start a session and the foreground service; must be called while the app is visible |
| `stop()` | Stop recording; stored positions are kept |
| `getStatus()` | State, GPS state, number of stored positions, overflow flag |
| `getLocations({ sessionId, after?, limit? })` | Read stored positions in order, by batches of up to 1000; `after` is the `seq` cursor |
| `clear({ sessionId? })` | Delete the stored positions; `sessionId` is a guard (rejects while recording) |
| `addListener('location', fn)` | A position was recorded (foreground only) |
| `addListener('status', fn)` | The status changed |
| `removeAllListeners()` | Remove every listener |

Only one session is stored at a time. **`start()` never deletes stored positions**: while a
session is still stored (stopped, interrupted or full) it rejects with the code `SESSION_EXISTS`
and the host app must read the positions (`getLocations`) then delete them (`clear`) itself.
`stop()` keeps the positions. Only `clear()` deletes them.

Error codes (`error.code`): `start()`: `SESSION_EXISTS` (a stopped, interrupted or full session is
stored), `ALREADY_RUNNING` (service alive), `NOT_VISIBLE`, `PERMISSION_DENIED`, `STORAGE_ERROR` (any method that touches the stored positions: the local database failed), `INVALID_OPTION` (a non-finite number, a number below 1 ms for `minIntervalMs` and `gapThresholdMs`, a non-positive distance or accuracy, or `maxStoredLocations` that is not a whole number from 1 to 500000);
`getLocations()`: `UNKNOWN_SESSION`, and `INVALID_OPTION` for an empty `sessionId` or an `after` that is negative or not a whole number; `requestPermissions()`: `INVALID_OPTION` for an unknown permission name; `clear()`: `SESSION_MISMATCH`, `RUNNING` (clearing when nothing
is stored succeeds, even with a `sessionId`). After a process death the state is `interrupted`, never a stale `running`;
read `getStatus()` when the app starts (no event is emitted). `stopReason` can also be
`storage_error` (write failure: recording stops, data already written is kept).

Recommended end of a recording: `stop()`, read everything with `getLocations()`, then
`clear({ sessionId })`. After `SESSION_EXISTS`: `getStatus()`, read that session, `clear()`, retry.
`isMock: false` is not proof of a genuine position. Maximum storage: 500000 positions is about
55 MB (about 140 hours at one position per second).

Position data: `elapsedRealtimeMs` is a monotonic clock (immune to system clock changes, reset
at reboot) to compute intervals; `isMock` flags simulated positions, which the plugin records
as any other (the host app decides). `maxAccuracyMeters` drops imprecise positions (counted in
`discardedCount`). Notification: `smallIcon`, `channelName`, `channelDescription` are optional; a
tap on it brings the app back to the foreground.

Storage: `maxStoredLocations` defaults to 50000 and accepts 1 to 500000. Measured estimates with SQLite,
100000 positions use about 11 MB (about 28 hours at one position per second).

Delivery guarantees: positions are stored in order with a strictly increasing `seq`, delivered
at least once (de-duplicate on `seq`), and a GPS interruption starts a new `segment`: never join
two segments.
