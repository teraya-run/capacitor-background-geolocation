# Claude Code instructions: capacitor-background-geolocation

This is a **public** repository. Everything written here (code, comments, commit messages,
PR text, docs) is public, permanently, in English.

## What this project is

A generic Capacitor plugin (Android first, Java + TypeScript) that records GPS positions in a
foreground service into a bounded local buffer, so a host app can read them back in order
after its WebView was suspended. Built for and used by [TERAYA](https://teraya.run), shared as
is. **No support commitment, no external roadmap.**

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
- Do not publish to npm. Do not add paid services.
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

Windows note: set `JAVA_HOME` to a JDK 21 or newer; `android/local.properties` (ignored by
Git) must contain `sdk.dir`.

## Local development with a host app

The host app depends on this plugin through a local `file:` link while developing, and through
a full commit SHA (`github:teraya-run/capacitor-background-geolocation#<sha>`) otherwise.
See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).
