# Capacitor Background Geolocation

A Capacitor plugin for Android that keeps recording GPS positions while the screen is off or
the WebView is suspended. A foreground service writes the positions into a bounded local
buffer; the host app reads them back, in order, in batches.

> **Status: work in progress.** The public API is defined (see [docs/API.md](docs/API.md)) and
> the Android recording is implemented and tested on emulators, but it has **not been validated
> on real phones yet** (battery, device makers). Do not rely on it in production yet.

## Design

- Android first, Java, Capacitor 8 or newer. No iOS implementation.
- A foreground service of type `location`, started from the visible app. The plugin never
  requests `ACCESS_BACKGROUND_LOCATION`.
- Positions are recorded natively and stored on the device, independently of the WebView, with
  a strictly increasing sequence number as cursor. A GPS interruption starts a new *segment*;
  positions are never interpolated.
- **No network access and no telemetry.** The plugin never sends a position anywhere. See
  [docs/PRIVACY.md](docs/PRIVACY.md).
- No runtime dependency other than Capacitor itself.
- No business logic: the plugin knows nothing about the app that uses it.

## Install

```sh
npm install @teraya.run/capacitor-background-geolocation
npx cap sync android
```

This package records in the background and therefore declares a foreground service. If your app
only needs positions while it is in use, install
[`@teraya.run/capacitor-foreground-geolocation`](packages/foreground-geolocation) instead.

Apps that installed it from GitHub under its former name, `@teraya.run/capacitor-background-geolocation`,
keep working; see [how to move](docs/PUBLISHING.md#moving-from-the-github-install).

Capacitor discovers the plugin from your `package.json` dependencies and adds its Android
module to your project.

## Usage

```ts
import { TerayaBackgroundGeolocation } from '@teraya.run/capacitor-background-geolocation';

await TerayaBackgroundGeolocation.requestPermissions();

const { sessionId } = await TerayaBackgroundGeolocation.start({
  notification: { title: 'Recording', text: 'Your track is being recorded', stopActionLabel: 'Stop' },
});

// When finished: stop first, then read everything, then clear.
await TerayaBackgroundGeolocation.stop();
let after = 0;
for (;;) {
  const batch = await TerayaBackgroundGeolocation.getLocations({ sessionId, after, limit: 500 });
  batch.locations.forEach((location) => {
    /* location.segment changes after a GPS interruption: do not join two segments */
  });
  after = batch.nextCursor;
  if (!batch.hasMore) break;
}

await TerayaBackgroundGeolocation.clear({ sessionId });
// start() rejects with SESSION_EXISTS while a session is stored: it never deletes data itself.
```

On the web the plugin has no implementation: every plugin method rejects as *unavailable* (no event is ever emitted), so you
can fall back to `navigator.geolocation`.

## Documentation

- [API reference](docs/API.md)
- [Android permissions and limitations](docs/LIMITATIONS.md) (device makers, Doze, forced stop)
- [Google Play requirements](docs/PLAY_POLICY.md) (your responsibility as the app publisher)
- [Privacy](docs/PRIVACY.md)
- [Local development with a host app](docs/DEVELOPMENT.md)
- [Publishing to npm](docs/PUBLISHING.md)
- [Field test with the example app](docs/FIELD_TEST.md)
- [Contributing](CONTRIBUTING.md) and [security policy](SECURITY.md)

## Built for TERAYA, shared as is

Built for and used by [TERAYA](https://teraya.run). The code is shared as is, because we write
it for our own needs. Contributions are welcome, but there is **no support commitment**, no
roadmap for external users and no guaranteed response time.

## License and trademark

The code is released under the [MIT License](LICENSE). The license covers the code only: it
grants **no right to use the TERAYA name or logo**.

## Foreground-only geolocation

[`packages/foreground-geolocation`](packages/foreground-geolocation) is a separate package for
apps that only need positions while they are in use. It has its own manifest and dependencies,
declares no service and no background permission, and does not depend on the plugin above.
