# Publishing to npm

Two independent packages are published from this repository, each with its own version:

| Package | Folder |
|---|---|
| `@teraya.run/capacitor-background-geolocation` | repository root |
| `@teraya.run/capacitor-foreground-geolocation` | `packages/foreground-geolocation` |

Publishing is the owner's decision and action. A published version can never be published again.
No npm token is stored in this repository or in its GitHub settings.

## Before any publication

1. The version in the package's `package.json` (and lock file) is new, merged into `main`.
2. The `ci`, `foreground-package` and `packages` checks are green on that commit.

## First publication (by hand, once per package)

npm can only be told to trust a workflow for a package that already exists, so the first version
is published from the owner's machine, from a clean clone of `main`, with two-factor
authentication. Node 22 or newer.

```sh
git clone https://github.com/teraya-run/capacitor-background-geolocation.git publish
cd publish
npm login
npm whoami                  # the account you expect
npm org ls teraya.run       # that account must be listed
npm ci
npm publish --dry-run       # read the file list
npm publish

cd packages/foreground-geolocation
npm ci
npm publish --dry-run
npm publish

cd ../..
git tag background-v<version>
git tag foreground-v<version>
git push origin --tags
npm logout
```

Then check what was published, on a machine with the Android SDK, from an up-to-date checkout:

```sh
node scripts/test-packages.mjs --registry
```

## Then, once per package on npmjs.com

Package → Settings:

1. **Trusted publishing** → GitHub Actions: organization `teraya-run`, repository
   `capacitor-background-geolocation`, workflow filename `publish.yml`, environment `npm`.
   Leave direct `npm publish` **not** allowed: the workflow only stages.
2. **Publishing access** → "Require two-factor authentication and disallow tokens".

## Following versions

1. A pull request bumps the version; merge it.
2. GitHub → Actions → **publish** → Run workflow on `main`, choose the package. It checks and
   **stages** the version: nothing is public yet.
3. Look at what is about to become public: `npm stage list`, `npm stage download <stage-id>`,
   then `tar -tzf <file>.tgz`. The file list must match `npm publish --dry-run` on the same commit.
4. On npmjs.com → Staged Packages (or `npm stage approve <stage-id>`), approve with two-factor
   authentication.
5. Tag the commit (`background-v<version>` or `foreground-v<version>`).

The workflow authenticates to npm with a short-lived GitHub identity (OIDC). It runs in the `npm`
GitHub environment, which only accepts the `main` branch: a modified workflow on another branch
cannot publish.

## Moving from the GitHub install

The background package was previously installed from GitHub, under the name
`@teraya/capacitor-background-geolocation`. Apps pinned to a commit SHA keep working unchanged.
To move: remove the old dependency, `npm install @teraya.run/capacitor-background-geolocation`,
change the import path, `npx cap sync android`. Never keep both names in one app: they hold the
same Android classes and the build fails.
