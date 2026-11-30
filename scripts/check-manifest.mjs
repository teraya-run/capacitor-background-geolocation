// Guards the plugin's privacy promises: the manifest must never grant network access,
// background location, or export a component. Run by CI and by `npm run check:manifest`.
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';

const FORBIDDEN = [
  [/android\.permission\.INTERNET/, 'INTERNET permission (the plugin never uses the network)'],
  [/ACCESS_BACKGROUND_LOCATION/, 'ACCESS_BACKGROUND_LOCATION (the service is started from the visible app)'],
  [/REQUEST_IGNORE_BATTERY_OPTIMIZATIONS/, 'REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (restricted by Google Play)'],
  [/android:exported\s*=\s*"true"/, 'an exported component (the service must not be startable by other apps)'],
];

const NETWORK_IMPORTS = [/\bjava\.net\./, /\bokhttp3\b/, /\bHttpURLConnection\b/, /\bandroid\.net\.http\b/];

function walk(dir, out = []) {
  for (const name of readdirSync(dir)) {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) walk(path, out);
    else out.push(path);
  }
  return out;
}

const problems = [];
const main = 'android/src/main';

for (const file of walk(main)) {
  const text = readFileSync(file, 'utf8');
  if (file.endsWith('.xml')) {
    for (const [pattern, label] of FORBIDDEN) {
      if (pattern.test(text.replace(/<!--[\s\S]*?-->/g, ''))) problems.push(`${file}: forbidden ${label}`);
    }
  }
  if (file.endsWith('.java') || file.endsWith('.kt')) {
    for (const pattern of NETWORK_IMPORTS) {
      if (pattern.test(text)) problems.push(`${file}: network API (${pattern})`);
    }
  }
}

if (problems.length > 0) {
  console.error(problems.join('\n'));
  process.exit(1);
}
console.log('Manifest and sources respect the privacy guards.');
