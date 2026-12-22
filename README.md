# QR Code Manager

A lightweight, **100% offline** Android app for storing and displaying a personal collection of QR codes.

Instead of keeping screenshots or images, the app stores only each QR code's **name** and **decoded text value** in a local SQLite database and renders crisp QR codes on demand.

## Features

- **Browse & search**: clean list of saved QR codes with instant, case- and accent-insensitive search by name.
- **Full-brightness display**: tapping an item renders the QR code on a pure white card (even in dark mode) with **maximum screen brightness** and keeps the screen awake. Your previous brightness level is restored as soon as you leave the screen or background the app.
- **Hidden & copyable value**: the underlying text value is hidden by default under the QR code and can be revealed/hidden or copied to the clipboard.
- **Add from image or text**: enter a name and either pick an existing image (selected by default via the Android Photo Picker) or type/paste text directly. Images are decoded locally on the device and never copied or stored.
- **Resilient photo decoding**: multi-pass offline ZXing decoder handling digital QR codes, transparent PNGs, dim or low-contrast photos, close-up QR codes, tight crops, lighting bands, and inverted (light-on-dark) codes.
- **Rename & delete**: rename or delete (with confirmation dialog) any entry from either the collection list or its detail screen.
- **Privacy-first**: zero network, camera, or storage permissions requested (`INTERNET`, `CAMERA`, and `READ_MEDIA_IMAGES` are absent from the manifest).
- **Localized**: English (`values`) and French (`values-fr`).

## Tech Stack

- **Language**: Kotlin 2.0
- **UI**: Jetpack Compose + Material 3 (light/dark themes, Android 12+ dynamic colors, edge-to-edge)
- **Navigation**: Navigation Compose
- **Persistence**: Room (SQLite, schema exported in `app/schemas/`)
- **QR Engine**: ZXing Core (`com.google.zxing:core`) — fully offline, no Google Play Services required
- **Build**: Gradle 8.8 (Kotlin DSL + Version Catalog), AGP 8.6.1, KSP

## Requirements

- **Device**: Android 8.0+ (`minSdk = 26`)
- **Build**: JDK 17+ (tested with JDK 21) and Android SDK 35 (`compileSdk = 35`, `targetSdk = 35`)

## Build & Test

```bash
# Run JVM unit tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

To install it on a connected Android device with USB debugging enabled:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Project Structure

```text
app/src/main/java/io/github/erdnaxeli/qrcodemanager/
├── data/          # Room entity, DAO, database, and repository
├── qr/            # Pure JVM ZXing codec, bitmap generator, and image decoder
├── ui/
│   ├── add/       # Add QR code screen (image picker / text input)
│   ├── collection/# Collection list and search screen
│   ├── components/# Shared dialogs and max-brightness lifecycle effect
│   ├── detail/    # Full-brightness QR display screen
│   └── theme/     # Material 3 theme
├── AppContainer.kt
├── MainActivity.kt
└── QrCodeManagerApplication.kt
```

## About

This project was built entirely with an AI coding agent, from architecture planning and implementation to unit testing and documentation.

## License

This project is licensed under the [MIT License](LICENSE).
