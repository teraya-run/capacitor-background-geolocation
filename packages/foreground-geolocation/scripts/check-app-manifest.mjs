// Checks what an app really ships with this plugin: the merged manifest of the example app
// (plugin + Capacitor + Google Play services). Run it after `npm run build:apk` in `example/`.
// The permission and exported component lists are exact on purpose: a dependency update that
// adds one must fail here.
import { existsSync, readFileSync } from 'node:fs';

const MANIFEST =
  'example/android/app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml';
const APP_ID = 'run.example.fgtest';

const ALLOWED = [
  'android.permission.ACCESS_COARSE_LOCATION',
  'android.permission.ACCESS_FINE_LOCATION',
  // Declared by the Capacitor application template, not by this plugin.
  'android.permission.INTERNET',
  // Added by AndroidX for the app's own non-exported receivers.
  `${APP_ID}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`,
].sort();

// Components other apps can reach: the app's own entry point and an AndroidX receiver protected
// by the DUMP permission. Both come from the application template, not from this plugin.
const EXPORTED = [`${APP_ID}.MainActivity`, 'androidx.profileinstaller.ProfileInstallReceiver'];

if (!existsSync(MANIFEST)) {
  console.error(`No merged manifest: run "npm run build:apk" in example/ first (${MANIFEST}).`);
  process.exit(1);
}

const xml = readFileSync(MANIFEST, 'utf8').replace(/<!--[\s\S]*?-->/g, '');
const problems = [];

const permissions = [...xml.matchAll(/<uses-permission(?:-sdk-\d+)?\s[^>]*?android:name="([^"]+)"/g)]
  .map((m) => m[1])
  .sort();
const unexpected = permissions.filter((p) => !ALLOWED.includes(p));
const missing = ALLOWED.filter((p) => !permissions.includes(p));
if (unexpected.length > 0) problems.push(`unexpected permissions: ${unexpected.join(', ')}`);
if (missing.length > 0) problems.push(`missing permissions: ${missing.join(', ')}`);
const exported = [...xml.matchAll(/<(?:activity|activity-alias|receiver|provider|service)\s[^>]*>/g)]
  .map((m) => m[0])
  .filter((tag) => /android:exported="true"/.test(tag))
  .map((tag) => /android:name="([^"]+)"/.exec(tag)?.[1] ?? tag);
const exposed = exported.filter((name) => !EXPORTED.includes(name));
if (exposed.length > 0) problems.push(`unexpected exported components: ${exposed.join(', ')}`);
if (/<service[\s>]/.test(xml)) problems.push('the app declares a service');
if (/foregroundServiceType/.test(xml)) problems.push('the app declares a foreground service type');

if (problems.length > 0) {
  console.error(problems.join('\n'));
  process.exit(1);
}
console.log('The merged manifest of the example app has no service, and only the expected permissions and exports.');
