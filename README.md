# AnimeColor

An English **Paint-by-Number** Android app for coloring anime characters.

## Build APK on GitHub

This repository includes `.github/workflows/build-apk.yml`.
1. Push to `main` (or trigger **Build Android APK** manually from the **Actions** tab).
2. Download the **AnimeColor-APK** artifact (`app-debug.apk`) and install it on your Android device.

## Build APK Locally

Make sure `debug.keystore` is restored from `debug.keystore.base64` before building:

```bash
base64 -d debug.keystore.base64 > debug.keystore
./gradlew :app:assembleDebug
```

The output APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.
