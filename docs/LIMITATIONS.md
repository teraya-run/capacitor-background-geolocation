# Permissions and limitations

> The native recording is not implemented yet. This page describes the intended behaviour.

## Permissions

The plugin will declare `FOREGROUND_SERVICE` and `FOREGROUND_SERVICE_LOCATION` and a
non-exported service of type `location`. Your app declares the runtime permissions:

| Permission | Why |
|---|---|
| `ACCESS_FINE_LOCATION` (and `ACCESS_COARSE_LOCATION`) | GPS positions, while the app is in use |
| `POST_NOTIFICATIONS` (Android 13+) | The foreground-service notification is hidden without it; recording still runs |

The plugin never requests `ACCESS_BACKGROUND_LOCATION`: the service is started while the app is
visible, and Android keeps the "while in use" access for a visible-started foreground service.
Positions that are only approximate (the user granted coarse location only) are stored with
their real accuracy; filter on `accuracy` in your app.

## What the plugin guarantees

- Positions are stored natively in order, with a strictly increasing `seq`.
- Delivery is at least once: de-duplicate on `seq`.
- A gap in the GPS signal starts a new `segment`. Nothing is interpolated.
- The buffer is bounded; on overflow recording stops and `overflow` is set. Nothing is
  overwritten.
- Recording stops when `stop()` is called, from the notification, or when the location
  permission is revoked. Nothing is recorded outside a session.
- No network access.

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
