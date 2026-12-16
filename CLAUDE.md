# Claude Code instructions: capacitor-background-geolocation

This is a **public** repository. Everything written here (code, comments, commit messages,
PR text, docs) is public, permanently, in English.

## What this project is

A generic Capacitor plugin (Android first, Java + TypeScript) that records GPS positions in a
foreground service into a bounded local buffer, so a host app can read them back in order
after its WebView was suspended. Built for and used by [TERAYA](https://teraya.run), shared as
is. **No support commitment, no external roadmap.**

The repository holds two independent packages: the background recorder at the root, and
`packages/foreground-geolocation` (positions only while the app is in use, from the Google Play
services fused provider). Neither depends on the other, and nothing added for one may change
what an app gets by installing the other. The rules below apply to both; the foreground package
also never declares a service, a foreground service permission or a notification permission.

## Hard rules

- **No network, no telemetry.** Never add the `INTERNET` permission, an HTTP client or any
  analytics. `npm run check:manifest` enforces part of this.
- **No business logic.** The plugin knows nothing about the app using it: no player, map,
  territory, game or server concept, no app-specific constants.
- **Permissions:** never `ACCESS_BACKGROUND_LOCATION`, never
  `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, no exported component. The service is started from
  the visible app.
- **No private information, ever:** no secrets, keystores, `google-services.json`, personal
  e-mail addresses, internal project identifiers or ticket keys, internal URLs, or real GPS
  coordinates (tests use synthetic values only).
- **No code copied from other plugins.** Clean-room only. Do not read the source of
  commercially licensed plugins.
- **No dependency** without a clear benefit and a permissive licence (MIT, Apache-2.0, BSD,
  ISC). The plugin has no runtime npm dependency; keep it that way.
  One exception, approved by the owner: the foreground package requires
  `com.google.android.gms:play-services-location` (Android SDK licence, not open source),
  referenced by its Maven coordinate and never bundled.
- Both packages are published on npm (`docs/PUBLISHING.md`). Never publish, stage or approve a
  version without the owner's explicit approval, and never store an npm token. Do not add paid
  services.
- The public API (`src/definitions.ts`) changes only with the owner's explicit approval.

## Git

- Commits use the local identity (GitHub noreply address). Never change the Git identity or
  use `--global`. Never use `--no-verify`.
- `main` is protected: work on a branch, open a pull request, squash-merge. Never force-push.
- **An independent review (the `reviewer` agent) is mandatory before every merge into `main`.**
  Fix blocking findings first; re-review after significant changes.
- Add a `Signed-off-by` line to every commit (DCO): `git commit -s`.

## Checks before a pull request

```
npm run lint
npm run build
npm run check:manifest
cd android && ./gradlew build test      # JDK 21+ required
```

The foreground package has its own checks: the same commands run from
`packages/foreground-geolocation`, then `npm run build:apk` in its `example/` and
`npm run check:app-manifest`, which checks the merged manifest of a real app.

A change to what a package ships (files, manifest, dependencies) also needs `npm run
test:packages` at the root: it installs both packed packages into blank apps.

Windows note: set `JAVA_HOME` to a JDK 21 or newer; `android/local.properties` (ignored by
Git) must contain `sdk.dir`.

## Local development with a host app

The host app depends on a plugin through a local `file:` link while developing, and through an
exact version published on npm otherwise.
See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
