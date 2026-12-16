// Builds the debug APK of the test app: `npm install && npm run build:apk` in this folder.
// Needs the plugin built first (`npm run build` in the package folder), JDK 21+ and the Android SDK
// (ANDROID_HOME, or sdk.dir in ../android/local.properties).
import { spawnSync } from 'node:child_process';
import { copyFileSync, existsSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const windows = process.platform === 'win32';

function run(command, args, options = {}) {
  const result = spawnSync(command, args, { stdio: 'inherit', shell: windows, ...options });
  if (result.status !== 0) {
    console.error(`Failed: ${command} ${args.join(' ')}`);
    process.exit(result.status ?? 1);
  }
}

if (!existsSync(join('..', 'dist', 'plugin.cjs.js'))) {
  console.error('Build the plugin first: `npm run build` in packages/foreground-geolocation.');
  process.exit(1);
}
if (!existsSync('android')) run('npx', ['cap', 'add', 'android']);
run('npx', ['cap', 'sync', 'android']);

const sdkProps = join('..', 'android', 'local.properties');
if (!existsSync(join('android', 'local.properties')) && existsSync(sdkProps)) {
  copyFileSync(sdkProps, join('android', 'local.properties'));
} else if (!existsSync(join('android', 'local.properties')) && process.env.ANDROID_HOME) {
  writeFileSync(join('android', 'local.properties'), `sdk.dir=${process.env.ANDROID_HOME.replace(/\\/g, '\\\\')}\n`);
}

run(windows ? '.\\gradlew.bat' : './gradlew', ['assembleDebug'], { cwd: 'android' });
const apk = join('android', 'app', 'build', 'outputs', 'apk', 'debug', 'app-debug.apk');
console.log(`
APK: ${apk}`);
