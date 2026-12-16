// Installs the two packages as a consumer gets them, into blank Capacitor apps, and checks what each
// app really ships. The rule that matters: an app asking for the foreground package must never
// get the background service or its permissions.
//
//   node scripts/test-packages.mjs              packs both packages from this checkout
//   node scripts/test-packages.mjs --registry   installs the published versions from npm
//
// Run it after `npm ci` in the root and in packages/foreground-geolocation. Needs JDK 21+ and the
// Android SDK (ANDROID_HOME). PACKAGE_TEST_DIR chooses the work folder (use a short path on
// Windows), PACKAGE_TEST_NPM the npm versions.
import { spawnSync } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const windows = process.platform === 'win32';
const fromRegistry = process.argv.includes('--registry');
const npmVersions = (process.env.PACKAGE_TEST_NPM ?? '10.9.11,11.21.3').split(',');
const root = resolve(import.meta.dirname, '..');
const APP_ID = 'run.example.pkgtest';

// Exact lists: a change in what a package ships or asks for must fail here.
const BASE_PERMISSIONS = [
  // Declared by the Capacitor application template.
  'android.permission.INTERNET',
  // Added by AndroidX for the app's own non-exported receivers.
  `${APP_ID}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`,
];
const EXPORTED = [`${APP_ID}.MainActivity`, 'androidx.profileinstaller.ProfileInstallReceiver'];

const PACKAGES = {
  background: {
    dir: root,
    java: 'android/src/main/java/run/teraya/backgroundgeolocation/',
    permissions: [
      'android.permission.ACCESS_COARSE_LOCATION',
      'android.permission.ACCESS_FINE_LOCATION',
      'android.permission.FOREGROUND_SERVICE',
      'android.permission.FOREGROUND_SERVICE_LOCATION',
      'android.permission.POST_NOTIFICATIONS',
    ],
    services: ['run.teraya.backgroundgeolocation.LocationService'],
  },
  foreground: {
    dir: join(root, 'packages', 'foreground-geolocation'),
    java: 'android/src/main/java/run/teraya/foregroundgeolocation/',
    permissions: ['android.permission.ACCESS_COARSE_LOCATION', 'android.permission.ACCESS_FINE_LOCATION'],
    services: [],
  },
};

// Only Windows runs through a shell, which needs paths quoted.
const quote = (value) => (windows ? `"${value}"` : value);

const failures = [];
const fail = (where, message) => failures.push(`${where}: ${message}`);

function run(command, args, options = {}) {
  const result = spawnSync(command, args, {
    encoding: 'utf8',
    shell: windows,
    maxBuffer: 64 * 1024 * 1024,
    ...options,
  });
  if (result.status !== 0) {
    console.error(result.stdout, result.stderr);
    throw new Error(`Failed: ${command} ${args.join(' ')}`);
  }
  return result.stdout;
}

const readJson = (path) => JSON.parse(readFileSync(path, 'utf8'));

// What goes into the tarball: the right name, only the listed folders, no other plugin's code.
function pack(key, out) {
  const { dir, java } = PACKAGES[key];
  const manifest = readJson(join(dir, 'package.json'));
  const [packed] = JSON.parse(run('npm', ['pack', '--json', '--pack-destination', quote(out)], { cwd: dir }));
  const files = packed.files.map((f) => f.path);
  const allowed = /^(package\.json|README\.md|LICENSE|android\/build\.gradle|android\/src\/main\/|dist\/)/;
  for (const file of files.filter((f) => !allowed.test(f))) fail(key, `unexpected file in the package: ${file}`);
  for (const required of ['LICENSE', 'README.md', 'dist/plugin.cjs.js', 'android/build.gradle']) {
    if (!files.includes(required)) fail(key, `missing file in the package: ${required}`);
  }
  if (!files.some((f) => f.startsWith(java))) fail(key, 'the package holds none of its Java sources');
  const foreign = files.filter((f) => f.startsWith('android/src/main/java/') && !f.startsWith(java));
  if (foreign.length > 0) fail(key, `Java sources of another plugin: ${foreign.join(', ')}`);
  if (manifest.private) fail(key, 'package.json is private');
  if (manifest.publishConfig?.access !== 'public') fail(key, 'publishConfig.access is not public');
  if (manifest.dependencies) fail(key, 'the package has runtime npm dependencies');
  console.log(`${manifest.name}@${manifest.version}: ${files.length} files, ${packed.size} bytes`);
  return join(out, packed.filename);
}

function checkManifest(where, app, keys, variant) {
  const task = `process${variant}Manifest`;
  const path = join(
    app,
    `android/app/build/intermediates/merged_manifests/${variant.toLowerCase()}/${task}/AndroidManifest.xml`,
  );
  if (!existsSync(path)) return fail(where, `no merged manifest (${path})`);
  const xml = readFileSync(path, 'utf8').replace(/<!--[\s\S]*?-->/g, '');
  const same = (label, actual, expected) => {
    const a = [...new Set(actual)].sort().join(', ');
    const e = [...new Set(expected)].sort().join(', ');
    if (a !== e) fail(where, `${label}: got [${a}], expected [${e}]`);
  };
  same(
    'permissions',
    [...xml.matchAll(/<uses-permission(?:-sdk-\d+)?\s[^>]*?android:name="([^"]+)"/g)].map((m) => m[1]),
    [...BASE_PERMISSIONS, ...keys.flatMap((k) => PACKAGES[k].permissions)],
  );
  const components = [...xml.matchAll(/<(activity|activity-alias|receiver|provider|service)\s[^>]*>/g)];
  const name = (tag) => /android:name="([^"]+)"/.exec(tag)?.[1] ?? tag;
  same(
    'services',
    components.filter((m) => m[1] === 'service').map((m) => name(m[0])),
    keys.flatMap((k) => PACKAGES[k].services),
  );
  same(
    'exported components',
    components.filter((m) => /android:exported="true"/.test(m[0])).map((m) => name(m[0])),
    EXPORTED,
  );
  if (!keys.includes('background') && /foregroundServiceType/.test(xml)) fail(where, 'foreground service type');
}

function testApp(npmVersion, keys, work, specs) {
  const where = `npm ${npmVersion}, ${keys.join(' + ')}`;
  console.log(`\n== ${where}`);
  const app = join(work, `${npmVersion.split('.')[0]}-${keys.map((k) => k[0]).join('')}`);
  mkdirSync(join(app, 'www'), { recursive: true });
  writeFileSync(join(app, 'www', 'index.html'), '<!doctype html><title>package test</title>');
  writeFileSync(
    join(app, 'package.json'),
    JSON.stringify({
      name: 'package-test-app',
      version: '1.0.0',
      private: true,
      dependencies: { '@capacitor/android': '^8.0.0', '@capacitor/cli': '^8.0.0', '@capacitor/core': '^8.0.0' },
    }),
  );
  writeFileSync(
    join(app, 'capacitor.config.json'),
    JSON.stringify({ appId: APP_ID, appName: 'Package test', webDir: 'www' }),
  );
  const npm = ['-y', `npm@${npmVersion}`];
  const install = keys.map((k) => quote(specs[k]));
  run('npx', [...npm, 'install', '--no-audit', '--no-fund', ...install], { cwd: app });

  for (const key of keys) {
    const { name, version } = readJson(join(PACKAGES[key].dir, 'package.json'));
    const installed = join(app, 'node_modules', ...name.split('/'), 'package.json');
    if (!existsSync(installed)) return fail(where, `${name} is not installed`);
    const got = readJson(installed);
    if (got.name !== name || got.version !== version) {
      fail(where, `asked for ${name}@${version}, got ${got.name}@${got.version}`);
    }
  }
  for (const key of Object.keys(PACKAGES).filter((k) => !keys.includes(k))) {
    const { name } = readJson(join(PACKAGES[key].dir, 'package.json'));
    if (existsSync(join(app, 'node_modules', ...name.split('/')))) fail(where, `${name} was installed unasked`);
  }

  run('npx', ['cap', 'add', 'android'], { cwd: app });
  run('npx', ['cap', 'sync', 'android'], { cwd: app });
  // Both together also builds a release, which a store build does.
  const variants = keys.length > 1 ? ['Debug', 'Release'] : ['Debug'];
  run(
    windows ? '.\\gradlew.bat' : './gradlew',
    [...variants.map((v) => `assemble${v}`), '--no-daemon', '--console=plain', '-q'],
    { cwd: join(app, 'android') },
  );
  for (const variant of variants) checkManifest(`${where}, ${variant}`, app, keys, variant);
}

const work = process.env.PACKAGE_TEST_DIR ?? mkdtempSync(join(tmpdir(), 'pkg-'));
mkdirSync(work, { recursive: true });
const specs = {};
for (const key of Object.keys(PACKAGES)) {
  const { name, version } = readJson(join(PACKAGES[key].dir, 'package.json'));
  specs[key] = fromRegistry ? `${name}@${version}` : pack(key, work);
}
for (const npmVersion of npmVersions) {
  for (const keys of [['foreground'], ['background'], ['background', 'foreground']]) {
    testApp(npmVersion, keys, work, specs);
  }
}

if (failures.length > 0) {
  console.error(`\n${failures.join('\n')}`);
  process.exit(1);
}
rmSync(work, { recursive: true, force: true, maxRetries: 5 });
console.log('\nBoth packages install under their own name and ship exactly what they declare.');
