# Keep or Sweep

Swipe through your [Immich](https://immich.app) library to clean it up. Swipe right to keep, left to sweep.
Swept photos go to the app's own trash. Nothing touches Immich until you empty that trash, and then the photos
go to Immich's trash, where you can still restore them.

**Download:** grab the APK from the latest [release](../../releases/latest) (Android 8.0+). Every push to `main` builds a new one.

## Setup
1. In Immich: Account Settings → API Keys → New API Key. Give it at least `asset.read`, `asset.view`,
   `asset.delete`, `album.read`, `timeline.read`, `user.read`, or simply "all".
2. In the app, enter your server URL (with or without `/api`) and the key.

## Features
- Sessions: random, oldest first, newest first, a specific month, or one album, and a choice of photos, videos or both
- Videos play on the card (muted by default)
- Undo, plus a trash grid where you can restore or delete items one at a time or all together
- Optional "remember kept photos" so photos you keep don't come back in later sessions (resettable)

## Build
```
./gradlew assembleRelease   # needs JDK 17 + Android SDK 35
```
Release signing reads `app/keeporsweep.jks` (not committed), or the path in `KEYSTORE_PATH`.

## CI releases
`.github/workflows/release.yml` runs on every push to `main` (or by hand from the Actions tab). It runs the tests,
builds a signed APK and publishes it as release `v1.0.<run number>`. It needs two repository secrets:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w0 keeporsweep.jks` |
| `KEYSTORE_PASSWORD` | the keystore password |

Keep using the same keystore: Android only installs an update over the existing app when it's signed with the same key.
