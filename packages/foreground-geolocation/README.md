# @teraya/capacitor-foreground-geolocation

A Capacitor 8 plugin for Android: positions from the Google Play services fused location
provider, **only while the app is in use**. No service, no background location, no network
access by the plugin itself.

**Status: skeleton.** Only the permission methods exist; positions come next.

It is independent from the background plugin at the root of this repository: neither one
depends on the other.

## Installation

**Do not install it with a git subfolder address** (`git+https://…#<sha>::path:packages/foreground-geolocation`)
unless every machine that installs your app uses npm 11. **npm 10 ignores the subfolder without
any error** and installs the background plugin of the repository root under this package's name,
with its service and its permissions.

Install a packed archive instead, which works with npm 10 and 11: run `npm pack` in this folder
and depend on the resulting `.tgz`. No archive is published yet.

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

## Development

```
npm install
npm run lint && npm run build && npm run check:manifest
cd android && ./gradlew build test          # JDK 21+
cd ../example && npm install && npm run build:apk
cd .. && npm run check:app-manifest
```
