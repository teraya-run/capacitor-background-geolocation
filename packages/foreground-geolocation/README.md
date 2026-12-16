# @teraya.run/capacitor-foreground-geolocation

A Capacitor 8 plugin for Android: positions from the Google Play services fused location
provider, **only while the app is in use**. No service, no background location, no network
access by the plugin itself.

> **Status: new.** Tried on emulators and on one Android 10 phone. It has **not been validated
> widely** (device makers, battery). Test it on your target phones before relying on it.

```ts
import { TerayaForegroundGeolocation as geo } from '@teraya.run/capacitor-foreground-geolocation';

await geo.requestPermissions();
await geo.addListener('location', (p) => console.log(p.latitude, p.speed)); // speed may be null
await geo.addListener('status', (s) => console.log(s.state, s.reason));
await geo.start();
// ...
await geo.stop();
```

The full API is documented in [`src/definitions.ts`](src/definitions.ts). A value the system does
not provide is `null`, never zero. Positions stop while the app is in the background and resume
when it is visible again.

It is independent from the background plugin at the root of this repository: neither one
depends on the other.

## Installation

```sh
npm install @teraya.run/capacitor-foreground-geolocation
npx cap sync android
```

Install it from npm, **not from a GitHub subfolder address** (`…::path:packages/foreground-geolocation`):
npm versions older than 11.10 ignore the subfolder without any error and install the background
plugin of the repository root under this package's name, with its service and its permissions.

## Requirements

- Android 7 (API 24) or later.
- Google Play services on the device.

## Licence and dependencies

The plugin is MIT licensed. It depends on `com.google.android.gms:play-services-location`,
which is **not** open source: it is distributed by Google under the Android Software
Development Kit License. It is referenced by its Maven coordinate, never copied or bundled
here. An app may override its version with the `playServicesLocationVersion` Gradle property.

## Google Play

An app using precise location has to declare it in the Play Console. That declaration is the
app publisher's responsibility.

## Test app

`example/` is a small app to try the plugin on a phone: start, mark the walking and stopping parts
of an outing, and copy a report of figures (rate, accuracy, speed and direction availability,
zero speeds). The report holds no coordinate. Build it with `npm run build:apk` in `example/` and
install the debug APK. The last report stays on the phone until a new run replaces it.

To compare with a web page using `navigator.geolocation`:

- use a long screen timeout for both, and discard a web run whose page was hidden;
- track each part of the outing (steady walk, walk with stops) as a separate web run;
- do at least two runs of each, on the same route, alternating which goes first;
- compare `with direction`: a browser gives none at speed zero;
- keep a run under an hour if the web page only keeps its latest samples.

## Development

```
npm install
npm run lint && npm run build && npm run check:manifest
cd android && ./gradlew build test          # JDK 21+
cd ../example && npm install && npm run build:apk
cd .. && npm run check:app-manifest
```
