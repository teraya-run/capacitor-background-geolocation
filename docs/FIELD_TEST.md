# Field test with the example app

The `example/` folder is a minimal Capacitor app (one HTML page, no framework) that exercises the
plugin on a real phone, independently of any other app. It is a debug tool, not a product.

## Build and install

```sh
npm ci && npm run build          # the plugin, at the repository root
cd example
npm install
npm run build:apk                # needs JDK 21+ and the Android SDK
```

The APK is `example/android/app/build/outputs/apk/debug/app-debug.apk`. Install it with
`adb install -r app-debug.apk`, or copy the file to the phone (USB, cloud drive) and open it
(allow "install unknown apps" for the file manager when Android asks).

## The page

| Button | What it does |
|---|---|
| 1. Permissions | Asks for location (and notifications on Android 13+) |
| 2. Start | Starts a recording (1 position per second at most, 3 m minimum distance, fixes worse than 50 m dropped) |
| 3. Stop | Stops it; the positions stay stored |
| 4. Analyse | Reads every stored position and shows: count, segments, duration, distance, the longest silence, fixes per 5 minutes, every silence over 20 s, and a drawing of the track (one colour per segment) |
| Show JSON | Shows the positions as compact JSON (`[seq, segment, time, lat, lon, accuracy]`) to copy |
| Clear | Deletes the stored positions (required before a new recording) |

The status block refreshes every 2 seconds while the page is open.

## Phone settings (Xiaomi / MIUI / HyperOS, and similar skins)

These skins kill background services unless told otherwise (see <https://dontkillmyapp.com/>).
Before the first test:

1. Settings > Apps > Manage apps > *BG Geoloc Test* > **Battery saver: No restrictions**.
2. Same screen: **Autostart: on**.
3. Settings > Apps > Permissions > Location: **Allow only while using the app** is enough (the
   plugin never needs "all the time").
4. Open the recent-apps screen, long-press the app card and **lock** it.

Run the test once without these settings to see what the phone does by default, then once with them.

## The 30-minute outing

1. Open the app, press **1**, accept the permissions, press **2. Start**. Check the status shows
   `state: running` and `gps: ok` (it can take a minute outside to get the first fix).
2. Lock the screen, put the phone in a pocket, go for 30 minutes.
3. Back home: unlock, open the app and read the status **before touching anything**:
   `state` must still be `running`. Then press **3. Stop** and **4. Analyse**.

## How to read the result

- `state: interrupted` instead of `running` at step 3: the phone killed the app. Note the time
  of the last fix.
- A regular rhythm in "fixes per 5 minutes" and a longest silence of a few seconds: good.
- Long silences or a `new segment` in the middle of the walk: the GPS or the service was
  throttled; the list shows when.
- Compare the distance with your real route.

## Getting the raw data (optional)

`adb exec-out run-as run.example.bgtest cat no_backup/teraya_bg_geolocation.db > track.db` (debug build only;
run it from cmd or Git Bash, PowerShell corrupts binary output), then open it with any SQLite viewer.
A track is personal data: do not paste a real one in a public issue.
