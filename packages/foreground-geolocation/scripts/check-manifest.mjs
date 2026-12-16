// Guard of the promises of this package: its own manifest declares the two foreground location
// permissions and nothing else (no service, no component), and its sources use no network API.
// What an app really ships is checked by `check-app-manifest.mjs`.
import { readFileSync, readdirSync, statSync } from 'node:fs';
import { join } from 'node:path';

const ALLOWED = ['android.permission.ACCESS_COARSE_LOCATION', 'android.permission.ACCESS_FINE_LOCATION'];

const NETWORK_IMPORTS = [
  /\bjava\.net\./,
  /\bjavax\.net\./,
  /\bokhttp3?\b/,
  /\bretrofit2?\b/,
  /\bHttpURLConnection\b/,
  /\bopenConnection\b/,
  /\bandroid\.net\.http\b/,
  /\bjava\.nio\.channels\.\w*Socket/,
];

function walk(dir, out = []) {
  for (const name of readdirSync(dir)) {
    const path = join(dir, name);
    if (statSync(path).isDirectory()) walk(path, out);
    else out.push(path);
  }
  return out;
}

const problems = [];

for (const file of walk('android/src/main')) {
  const text = readFileSync(file, 'utf8');
  if (file.endsWith('AndroidManifest.xml')) {
    const xml = text.replace(/<!--[\s\S]*?-->/g, '');
    const elements = [...xml.matchAll(/<([a-zA-Z][\w.-]*)/g)].map((m) => m[1]);
    for (const element of elements) {
      if (element !== 'manifest' && element !== 'uses-permission') problems.push(`${file}: unexpected <${element}>`);
    }
    const permissions = [...xml.matchAll(/<uses-permission[^>]*android:name\s*=\s*["']([^"']+)["']/g)]
      .map((m) => m[1])
      .sort();
    if (permissions.join() !== ALLOWED.join()) problems.push(`${file}: permissions are ${permissions.join(', ')}`);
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
