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

Only one session is stored at a time: `start()` deletes the previous one.

Delivery guarantees: positions are stored in order with a strictly increasing `seq`, delivered
at least once (de-duplicate on `seq`), and a GPS interruption starts a new `segment`: never join
two segments.
