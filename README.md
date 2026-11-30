# Capacitor Background Geolocation

A Capacitor plugin for Android that keeps recording GPS positions while the screen
is off or the WebView is suspended, using a foreground service and a local buffer.
The host app reads the recorded positions back, in order and in batches.

> **Status: work in progress. Nothing is usable yet.** This repository has just been
> created; the plugin itself has not been written.

Planned design:

- Android first, Java, Capacitor 8.
- A foreground service of type `location`, started from the visible app. No
  `ACCESS_BACKGROUND_LOCATION` permission.
- Positions recorded by the native side into a bounded local database, independent of
  the WebView.
- **No network access and no telemetry.** The plugin never sends a position anywhere.
- No business logic: the plugin knows nothing about the app that uses it.

Built for and used by [TERAYA](https://teraya.run).

## No support

This code is shared as is, because we write it for our own needs. Contributions are
welcome, but there is **no support commitment**, no roadmap for external users and no
guaranteed response time. See [CONTRIBUTING.md](CONTRIBUTING.md).

## License and trademark

The code is released under the [MIT License](LICENSE). The license covers the code only:
it grants **no right to use the TERAYA name or logo**.
