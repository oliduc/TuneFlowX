# TuneFlow Developer Guide

This file is for local development, signing, and release workflow details.

## Local Setup

Requirements:

- Java 17
- Android SDK
- Android platform tools / build tools

Typical local checks:

```bash
./gradlew :app:assembleDebug
./gradlew :app:lintDebug
./gradlew :app:detekt
./gradlew :app:ktlintCheck
```

## Local Beta Release APK

Build a release-mode beta APK with Android debug signing:

```bash
./scripts/build-local-release.sh
```

Output:

- `dist/tuneflow-tv-beta.apk`

This package installs as `TuneFlow Beta` with package ID `com.tuneflow.tv.beta`, beside stable TuneFlow. It includes SmartTube-native YouTube search and playback; stable-release update checks are disabled.

For an intentional local production-package build, pass `--stable` and production signing credentials:

```bash
./scripts/build-local-release.sh --stable \
  --keystore /full/path/to/release.keystore \
  --store-password 'your-store-password' \
  --key-alias tuneflow \
  --key-password 'your-key-password'
```

If you prefer env vars:

```bash
export SIGNING_STORE_FILE=/full/path/to/release.keystore
export SIGNING_STORE_PASSWORD='your-store-password'
export SIGNING_KEY_ALIAS='tuneflow'
export SIGNING_KEY_PASSWORD='your-key-password'
./scripts/build-local-release.sh --stable
```

Stable output:

- `dist/tuneflow-tv.apk`

## GitHub Secrets For Publication

Repository secrets required by `.github/workflows/publish.yml`:

- `SIGNING_STORE_BASE64`
- `SIGNING_STORE_PASSWORD`
- `SIGNING_KEY_ALIAS`
- `SIGNING_KEY_PASSWORD`

`SIGNING_STORE_BASE64` is the base64-encoded keystore file. The step-by-step guide (in French) is [docs/PUBLIER.md](../docs/PUBLIER.md).

## CI

Workflow:

- `.github/workflows/beta-apk.yml` (tests, ktlint, detekt, then the beta APK)`

Checks:

- debug APK build
- unit tests
- Android lint
- ktlint
- detekt

## Release

Workflow:

- `.github/workflows/publish.yml`, started by hand from the `beta` branch

Behavior:

- runs unit tests, ktlint and detekt
- numbers the version with `scripts/next-version.sh` (1.9.0, then one patch above the last tag)
- builds the signed release APK and verifies it with `apksigner`
- publishes the fixed asset name `tuneflow-tv.apk`

Stable download URL:

- [https://github.com/oliduc/TuneFlowX/releases/latest/download/tuneflow-tv.apk](https://github.com/oliduc/TuneFlowX/releases/latest/download/tuneflow-tv.apk)

## Troubleshooting

- `SIGNING_STORE_BASE64 is required`
  Missing repo secret in GitHub Actions.
- `parse error` on Fire TV
  Check min SDK, signing, and that the installed APK is the signed release APK.
- plain IP login fails
  Verify device-to-server network access and server URL.
- build fails locally because SDK is missing
  Add `local.properties` with `sdk.dir=...` or export `ANDROID_HOME` / `ANDROID_SDK_ROOT`.
