# Releasing Hermod for Android

Two channels, from two branches, as Heidrun has them. `main` holds only released versions; everything else happens on `dev`.

| Channel | Branch | How it's published | Who gets it |
| --- | --- | --- | --- |
| Dev | `dev` | Every push to `dev` publishes a pre-release, `v<version>-dev.<code>` (`dev.yml`) | Obtainium users with Include prereleases on |
| Stable | `main` | A push to `main` with a new version publishes a release, `v<version>` (`release.yml`) | Everyone using Obtainium |

Both are the same app, signed with the same key, so people can move between them without uninstalling.

## Version numbers

- **Version code:** the number of commits in the history (`git rev-list --count HEAD`), so every build is higher than the one before. Don't rebase or force-push `dev` or `main`: rewriting history could make a newer build look older. Builds without git history pass `-PversionCode=N`.
- **Version name:** `baseVersionName` in `app/build.gradle.kts` for stable builds. Dev builds add `-dev.<version code>`. Once `baseVersionName` is released (its tag `v<version>` exists), dev builds are named for the next patch, so they never look older than the release.

`./gradlew -q -PskipEngine=true :app:printVersionName` prints the stable name; add `-Pdev=true` for the dev one.

## Obtainium

[Obtainium](https://github.com/ImranR98/Obtainium) installs and updates the app from this repository's GitHub releases. It reads the version from each release's tag, so:

- each dev build keeps a tag of its own; the newest three are kept, so a broken build can be stepped back from;
- every release has exactly one APK, `hermod-android-v<version>.apk`. The `.sha256` and the gzipped R8 map beside it aren't APKs, so Obtainium doesn't offer them;
- stable releases are marked latest, and dev builds pre-release, so Obtainium's Include prereleases chooses between them.

## The changelog

`CHANGELOG.md` on `dev` keeps the next version's notes under `## [<version>] Unreleased`, grouped as Added, Changed, Removed, Fixed and Security, one line for each change a user would notice, in the words the app uses. Add the line in the same commit as the change.

Put what stops working with older apps, servers or protocol users under `### Breaking changes`, and what someone has to do on moving to the version under `### Upgrading`. Both come first in the version's section, before Added, and only when the version has any. Dev builds' notes show this section, after the commits since the dev build before.

## A stable release

1. On `dev`, run `python tools/release.py <version>`. In one commit, it sets `baseVersionName` in `app/build.gradle.kts` and turns `## [<version>] Unreleased` into `## [<version>] <date>`.
2. Bring `main` up to `dev` and push it: `git push origin dev:main`, a fast-forward.
3. `release.yml` sees a version with no tag and a dated changelog section, runs the checks and the signed build, and publishes tag `v<version>` with the APK and that section as its notes.
4. Once it's published, start the next version's notes on `dev`: `python tools/release.py --next`, then push `dev`.

## Signing

Both workflows sign with the same key, from the repository secrets `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_PASSWORD` and `KEY_ALIAS`. Set the repository variable `HERMOD_CERT_SHA256` to the certificate's SHA-256, in lower case without colons, and the workflows refuse to publish an APK signed with any other key.

Keep a copy of the keystore and its password safe offline. Android refuses an update signed with a different key, so losing it means everyone has to uninstall.

### Making the key, in PowerShell

The tools are Android Studio's: `keytool` asks for the passwords itself, so they never go on a command line or into the shell's history. With a PKCS12 keystore the key's password is the keystore's. Choose your own file name and alias, and set them first.

```powershell
$keytool = "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"
$keystore = "$HOME\keys\<keystore name>.p12"
$alias = "<key alias>"
New-Item -ItemType Directory -Force "$HOME\keys" | Out-Null
& $keytool -genkeypair -v -storetype PKCS12 -keystore $keystore -alias $alias -keyalg RSA -keysize 4096 -validity 10000
```

The certificate's SHA-256, for `HERMOD_CERT_SHA256`:

```powershell
& $keytool -list -v -storetype PKCS12 -keystore $keystore -alias $alias
```

Then, with the GitHub CLI, the secrets: the keystore piped in, and each password typed when asked.

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes($keystore)) | gh secret set KEYSTORE_BASE64 --repo <owner>/hermod-android
gh secret set KEYSTORE_PASSWORD --repo <owner>/hermod-android
gh secret set KEY_PASSWORD --repo <owner>/hermod-android
gh secret set KEY_ALIAS --repo <owner>/hermod-android --body $alias
gh variable set HERMOD_CERT_SHA256 --repo <owner>/hermod-android --body <sha-256 in lower case, no colons>
```

To sign a release build on your own computer, set `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` for the Gradle run, or none of them for an unsigned build.

## Reading a crash from a release build

Release and dev builds are shrunk by R8. Each release has R8's map beside its APK, `hermod-android-v<version>-mapping.txt.gz`. Unzip it and run the SDK's `retrace` on the saved trace with it: `retrace hermod-android-v<version>-mapping.txt trace.txt`. Use the map from the same release as the crash.
