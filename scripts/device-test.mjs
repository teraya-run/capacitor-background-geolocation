// Runs the device tests on a running emulator or a connected phone (`npm run test:device`):
// 1. the whole instrumented suite (it drives the recording service with a mock GPS provider);
// 2. the process-death scenario: a first run records then kills its own process, a second run
//    checks the session is reported `interrupted` and that the positions were kept.
import { spawnSync } from 'node:child_process';
import { existsSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const windows = process.platform === 'win32';

function sdkDir() {
  if (process.env.ANDROID_HOME) return process.env.ANDROID_HOME;
  const props = join('android', 'local.properties');
  if (existsSync(props)) {
    const match = /^sdk\.dir=(.*)$/m.exec(readFileSync(props, 'utf8'));
    if (match) return match[1].replace(/\\:/g, ':').replace(/\\\\/g, '\\').trim();
  }
  return null;
}

const sdk = sdkDir();
const adb = sdk ? join(sdk, 'platform-tools', windows ? 'adb.exe' : 'adb') : 'adb';

function run(command, args, options = {}) {
  return spawnSync(command, args, { encoding: 'utf8', shell: windows && command.endsWith('.bat'), ...options });
}

const devices = run(adb, ['devices']).stdout ?? '';
if (!/\tdevice\b/.test(devices)) {
  console.error('No emulator or device connected (adb devices is empty).');
  process.exit(2);
}

console.log('== Installing the plugin test APKs');
const gradle = run(
  windows ? '.\\gradlew.bat' : './gradlew',
  ['installDebug', 'installDebugAndroidTest', '--no-daemon'],
  {
    cwd: 'android',
    stdio: 'inherit',
  },
);
if (gradle.status !== 0) process.exit(gradle.status ?? 1);

const runner = 'run.teraya.backgroundgeolocation.test/androidx.test.runner.AndroidJUnitRunner';
const klass = 'run.teraya.backgroundgeolocation.RecordingInstrumentedTest';

console.log('== Instrumented suite (the process-death tests skip themselves here)');
const suite = run(adb, ['shell', 'am', 'instrument', '-w', '-e', 'class', klass, runner]);
console.log(suite.stdout);
if (!/OK \(\d+ tests?\)/.test(suite.stdout ?? '')) {
  console.error('Instrumented suite FAILED');
  process.exit(1);
}

console.log('== Process death, phase 1 (the process kills itself: a crash report is expected)');
run(adb, [
  'shell',
  'am',
  'instrument',
  '-w',
  '-e',
  'phase',
  'phase1',
  '-e',
  'class',
  `${klass}#phase1StartRecordingThenKillTheProcess`,
  runner,
]);

console.log('== Process death, phase 2 (a new process must see an interrupted session with its data)');
const verify = run(adb, [
  'shell',
  'am',
  'instrument',
  '-w',
  '-e',
  'phase',
  'verify',
  '-e',
  'class',
  `${klass}#phase2AfterTheProcessDiedTheSessionIsInterruptedAndTheDataIsKept`,
  runner,
]);
console.log(verify.stdout);
if (!/OK \(1 test\)/.test(verify.stdout ?? '')) {
  console.error('Process-death verification FAILED');
  process.exit(1);
}
console.log('Device tests passed.');
