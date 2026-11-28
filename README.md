# Chatso

Chatso is an Android messenger for private, end-to-end encrypted conversations directly between devices. It has no central messaging server and does not require an account.

## How it works

Connect with someone on the same Wi-Fi/LAN or VPN, or pair by QR code or network address. If the devices are on separate networks, a Chatso device can act as a bridge; message contents remain end-to-end encrypted.

You can exchange text, photos, voice messages, files, and stickers. Compare Safety Numbers with your contact to verify their identity.

**Network requirement:** peers need to be reachable on the same local network or VPN, or through a configured bridge. Chatso does not provide cloud relay.

## Install

Download the latest APK from [GitHub Releases](https://github.com/guritso/chatso/releases/latest).

## Build and test

Requirements: JDK 21, Android SDK Platform 36.1, and Gradle 9.3.1.

```bash
gradle :app:assembleDebug
gradle :app:testDebugUnitTest
```

## F-Droid

Build an unsigned, universal APK with ZXing QR decoding and updates managed by
F-Droid:

```bash
gradle :app:assembleRelease -Pfdroid=true
# app/build/outputs/apk/release/app-release-unsigned.apk
```

The GitHub release workflow signs the F-Droid APK with the existing Chatso
release key and publishes it as `Chatso-v<version>-fdroid.apk`. The package ID is
unchanged. F-Droid can distribute that APK with the same signature after
independently rebuilding it and verifying the result and certificate. The
private key stays in GitHub Actions.

See F-Droid's [reproducible build documentation](https://f-droid.org/docs/Reproducible_Builds/)
for the signature verification process.

The [F-Droid build recipe](fdroid/com.aistudio.chatso.vxpqmr.yml) starts at
v1.2.13 and tracks future release tags. It is accompanied by the
[store listing](fastlane/metadata/android/). Verify the build and upstream APK
with `fdroid build` using the recipe in `fdroiddata/metadata/`, then submit it
to [fdroiddata](https://gitlab.com/fdroid/fdroiddata). See the
[F-Droid submission guide](https://f-droid.org/docs/Submitting_to_F-Droid_Quick_Start_Guide/).

## License

[MIT](LICENSE)
