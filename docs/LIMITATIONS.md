# Permissions and limitations

## Permissions

The plugin declares `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, the location and
notification permissions, and a non-exported service of type `location` (merged into your
app's manifest). It declares no `INTERNET` permission. Your app asks the user for the runtime
permissions (`requestPermissions()`):

| Permission | Why |
|---|---|
| `ACCESS_FINE_LOCATION` (and `ACCESS_COARSE_LOCATION`) | GPS positions, while the app is in use |
| `POST_NOTIFICATIONS` (Android 13+) | The foreground-service notification is hidden without it; recording still runs |

The plugin never requests `ACCESS_BACKGROUND_LOCATION`: the service is started while the app is
visible, and Android keeps the "while in use" access for a visible-started foreground service.
`checkPermissions()` reports `location: granted` only for the **precise** permission: if the
user grants only approximate location, `start()` is refused (`PERMISSION_DENIED`).

## What the plugin guarantees

- Positions are stored natively in order, with a strictly increasing `seq`.
- Delivery is at least once: de-duplicate on `seq`.
- A gap in the GPS signal starts a new `segment`. Nothing is interpolated.
- The buffer is bounded; on overflow recording stops and `overflow` is set. Nothing is
  overwritten.
- Recording stops when `stop()` is called, from the notification, or when the location
  permission is revoked. Nothing is recorded outside a session.
- No network access.

## Behaviour worth knowing

- **Process death**: after a crash, a system kill or a reboot, the stored session is reported as
  `interrupted` (never as `running`) and its positions are kept. Read `getStatus()` when the
  app starts: no event is emitted for it. The service is never restarted by the system.
- **GPS state**: `gps` is `ok` while fixes arrive, `searching` after `gapThresholdMs` (at least 5 s) without
  any acceptable fix, `disabled` when the GPS is switched off in the settings, and
  `inactive` whenever no recording is running.
- **Events** (`location`, `status`) are delivered only while the app is in the foreground. The
  stored positions never depend on them.
- **Mock locations** are recorded and flagged (`isMock`); `isMock: false` is not proof of a
  genuine position (rooted or hooked devices are not detected).
- **Storage**: the database is in the app's "no backup" directory (excluded from cloud backup
  and device transfer). About 11 MB per 100000 positions. A write failure stops the recording
  (`stopReason: storage_error`); what was already written is kept.
- **Notification tap** brings the app's launcher activity to the front. On Android 14+ the user can swipe the notification away: recording continues, and the user can still stop it from the system's active-apps list (the session is then reported as `interrupted`).
- **Permission revoked** while recording: Android normally kills the app process, so the session is reported as `interrupted`; `stopReason: permission_revoked` is only seen when the permission disappears without the process being killed.
- **Corrupt database**: the plugin never deletes positions; a corrupt database file is renamed (`.corrupt-<time>`) next to the original and a new empty one is created. The old positions are then no longer readable through the API and `seq` restarts at 1.
- **Start refused by the system** (the app left the foreground before the service started, or Android 14 no longer allows location access): the session is reported as `interrupted` with no position.

## What the plugin cannot guarantee

These are limits of Android and of device makers, not of the plugin:

- **Forced stop** (Settings > Force stop) ends the process and the service. The positions
  already stored remain; the session is reported as `interrupted`. The service is not restarted
  automatically (Android restricts starting location services from the background).
- **Swiping the app from the recent apps list** may or may not stop the service depending on
  the device maker. Some skins (for example MIUI/HyperOS, EMUI, ColorOS, OneUI power saving)
  kill foreground services aggressively. See <https://dontkillmyapp.com/> for per-brand steps
  such as "no restrictions" battery mode or auto-start permission.
- **Doze and battery saver** can delay or batch locations. Behaviour varies by device.
- **Cold GPS start** can take tens of seconds with a poor sky view.
- **Android 12+** forbids starting a location foreground service from the background:
  `start()` must be called while the app is visible.
- **Android 13+**: without the notification permission the service still runs but its
  notification is not shown in the shade.
- Accuracy and battery use depend on the device, the sky view and the settings you choose.
