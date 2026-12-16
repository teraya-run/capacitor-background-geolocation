// Runs the Gradle wrapper of ./android on any OS: `node scripts/gradle.mjs clean build test`.
import { spawnSync } from 'node:child_process';

const windows = process.platform === 'win32';
const result = spawnSync(windows ? '.\\gradlew.bat' : './gradlew', process.argv.slice(2), {
  cwd: 'android',
  stdio: 'inherit',
  shell: windows,
});
process.exit(result.status ?? 1);
