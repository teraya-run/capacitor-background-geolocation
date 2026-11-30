# Local development with a host app

You can change the plugin and test it in a host Capacitor app **without publishing anything**.

## Requirements

Node 22+, JDK 21 or newer (set `JAVA_HOME`), the Android SDK (`android/local.properties` with
`sdk.dir=...`, ignored by Git), a physical Android phone for anything related to the screen
being off.

## Plugin checks

```sh
npm ci
npm run lint
npm run build
npm run check:manifest
cd android && ./gradlew build test
```

## Link the plugin into a host app

1. In the host app's Capacitor project (the one with `@capacitor/android`), temporarily set the
   dependency to a local path. **Never commit this change.**

   ```json
   "@teraya/capacitor-background-geolocation": "file:../path/to/capacitor-background-geolocation"
   ```

   Then `npm install`. npm creates a symbolic link (a junction on Windows). Run `npm run build` in the plugin first:
   the host app needs the plugin's `dist/` folder.
2. `npx cap sync android` in the host app. Capacitor reads the dependency list and includes the
   plugin's `android/` module.
3. Rebuild and install the host app (`./gradlew assembleDebug`, then `adb install -r ...`).
4. After changing the plugin: rebuild TypeScript with `npm run build` in the plugin if the API
   changed, re-run `npx cap sync android`, rebuild the host app. Native Java changes only need
   the host app rebuild.

## Pin an exact version in the host app

Before the host app merges, replace the local path with a **full 40-character commit SHA** of a
commit merged on `main`:

```json
"@teraya/capacitor-background-geolocation": "github:teraya-run/capacitor-background-geolocation#<sha>"
```

A tag or branch can move; a SHA cannot, so host builds stay reproducible. Merge the plugin
change first, then update the SHA in the host app.

## Fix loop for a bug seen on a phone

1. Reproduce with `adb logcat` (filter on the plugin's log tag).
2. Fix in a branch of this repository, run the plugin checks.
3. Rebuild and reinstall the host app through the local link, test on the phone.
4. Open a pull request here, get the independent review, merge.
5. Update the pinned SHA in the host app.
