# HyperDial

HyperDial is a native Android default dialer built with Kotlin, Jetpack Compose, Material 3, and Android Telecom APIs (`InCallService`), designed with an OLED dark aesthetic (`#000000`), rounded `#1C1C1E` cards, grouped call logs, per-contact calling wallpapers, and smooth dialpad navigation.

> **Privacy & Call Recording:** HyperDial strictly excludes call recording, audio capture (`RECORD_AUDIO`, `MediaRecorder`, `AudioRecord`), and accessibility services.

## Features (v1.2.0)

- **Grouped Recents & Floating T9 Dialpad:** Deduplicates call history by normalized number/contact so each contact appears once at the top. Tapping a row calls immediately; tapping the right-side detail button opens Contact Details. Includes a collapsible T9 dialpad with predictive filtering and haptic feedback.
- **Delete Full Contact History:** Deleting an entry from Recents removes all call log entries for that contact/number, not just the latest call.
- **Per-Contact Calling Wallpaper:** Assign a full-screen portrait wallpaper per contact from your gallery (shown on incoming and active voice calls). Falls back to your phone's blurred wallpaper when no contact photo/wallpaper is set.
- **Contacts & Duplicate Guard:** Fast-scroll alphabetical contacts list with Favorites, in-app contact creation/editing, Google account sync support, and a duplicate detection prompt (`Update existing`, `Open`, or `Cancel`) when saving contacts.
- **Rich Contact Details:** Favorite toggle, photo picker avatar updates, SMS & connected app shortcuts (WhatsApp, Telegram, Google Meet, etc.), per-contact call history, custom ringtones, home screen pinning, blocking, `.vcf` export, and vCard 3.0 QR code sharing (ZXing).
- **Custom In-Call Screen (`InCallService`):** Caller wallpaper/avatar, live duration timer, slide-to-answer/decline controls, mute, keypad, speaker, add call, hold, native carrier video call switching where supported, and camera/zoom/torch controls.
- **First-Time OEM Setup Guide:** Guided default dialer and Android 15+ restricted-settings walkthrough tailored by manufacturer (auto-expanded on Motorola devices when not yet set as default).
- **In-App Updater:** Silently checks `update.json` on GitHub over HTTPS and prompts users to download and install newer signed releases, or install a downloaded APK directly from Call settings.

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Architecture:** MVVM with `StateFlow` and Kotlin Coroutines
- **Media & Utilities:** Coil, ZXing Core (`com.google.zxing:core`), AndroidX ExifInterface
- **Platform Integration:** `RoleManager.ROLE_DIALER`, `android.telecom.InCallService`, `CallLog`, `ContactsContract`, `BlockedNumberContract`, `FileProvider`
- **Targets:** `minSdk 26` (Android 8.0) · `targetSdk 35` (Android 15) · `compileSdk 36`

## Installation

1. Download the latest APK from [Releases](https://github.com/ashra786/HyperDial/releases/latest).
2. Install it on your Android device (allow installing from your browser/Files app if prompted).
3. Open HyperDial, grant the requested dialer permissions, and set it as your default Phone app (on Motorola / Android 15+ devices, follow the built-in setup guide if restricted settings appear).

## Building from Source

```bash
git clone https://github.com/ashra786/HyperDial.git
cd HyperDial
./gradlew testDebugUnitTest assembleRelease
```

If `keystore.properties` is not present locally, `assembleRelease` falls back to the debug signing config so contributors can build and test freely. To sign releases with your own keystore, create `keystore.properties` (gitignored) with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.

## Publishing Future Updates

HyperDial checks `https://raw.githubusercontent.com/ashra786/HyperDial/main/update.json` on launch. To ship a new version to all users:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build and sign the release APK (`./gradlew assembleRelease`).
3. Create a new GitHub Release (e.g. `v1.2.1`) and attach the signed APK asset.
4. Update `update.json` on `main` with the matching `versionCode`, `versionName`, `apkUrl`, and `releaseNotes`.
