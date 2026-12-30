# ChaOS Dialer *(formerly HyperDial)*

**ChaOS Dialer** is an open-source, unofficial **clone of the Xiaomi HyperOS Dialer** for Android, built with Kotlin, Jetpack Compose, Material 3, and Android Telecom APIs (`InCallService`). It delivers a crisp OLED dark aesthetic (`#000000`), rounded `#1C1C1E` cards, grouped call logs, per-contact calling wallpapers, and smooth dialpad navigation. *(Not affiliated with Xiaomi Corporation.)*

> **Privacy & Call Recording:** ChaOS Dialer strictly excludes call recording, `MediaRecorder`, `AudioRecord` file capture, and accessibility services. In Phase 4 (branch `feat/phase4-webrtc-voip`), `RECORD_AUDIO` is requested strictly at runtime **only** when placing or answering an opt-in WebRTC internet call via your self-hosted Phase 3 server.

## Screenshots

| Recents & T9 Dialpad | Contact Info | Active Call | Call Settings |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/recents_dialpad.jpg" width="210" alt="Recents and T9 Dialpad" /> | <img src="docs/screenshots/contact_info.jpg" width="210" alt="Contact Info" /> | <img src="docs/screenshots/active_call.jpg" width="210" alt="Active Call" /> | <img src="docs/screenshots/call_settings.jpg" width="210" alt="Call Settings" /> |

*(UI design previews showing the OLED dark aesthetic, 2-row in-call controls without recording, and divider-free settings cards.)*

## Features (v1.6.0)

- **6 Optional Power Features (`Settings → Advanced settings → Power features`, every single one has its own ON/OFF toggle):**
  - **Fake Incoming Call Escape:** Configurable caller name, number, delay (`5s`/`10s`/`30s`/`60s`), test trigger button, and a real **`Escape Call` Quick Settings tile** — realistic full-screen ringing screen with slide-to-answer/decline, timer, mute/speaker, and auto-dismiss if a real call arrives.
  - **Pre-Call Context Card (Call Notes):** Shows the last saved note for a caller right on the ringing and active call screen (tap to edit) and inside **Contact Info**.
  - **One-Tap Callback Reminders:** Long-press Recents or open Contact Info → **`Remind to call back`** (`15m`, `1h`, `Tonight 8 PM`, `Tomorrow 9 AM`) with a notification featuring a 1-tap `Call back` action.
  - **Ghost Call Mode (24h Auto-Delete):** Mark unsaved numbers from the dialpad (`Ghost 24h` pill) or Recents long-press to automatically purge from `CallLog.Calls` after 24 hours, with a live `Ghost · Xh` badge.
  - **Private Contacts Vault:** Hide selected contacts from Recents, Contacts, and T9 search behind your device screen lock/biometric or a salted SHA-256 4-digit PIN.
  - **Smart DND Bypass:** Ring through Silent/Vibrate/Do Not Disturb when someone calls **2x in 3 minutes** or is marked as a **VIP contact** (with a clear `DND bypassed` badge on the ringing screen).

- **Official Name — ChaOS Dialer:** Updated across the launcher, onboarding, settings, dialogs, and setup guides while preserving `com.hyperdial.app` for seamless in-place updates.
- **Restructured Settings & Advanced Settings:** Organized **Call & network** label (`Mobile networks`, `Call-forwarding settings`, `Call waiting`, `Incoming call settings`, `Location`, `Auto answer`, `Advanced settings`) plus **Dialer**, **Answering and calls**, **Other** (`DTMF tones` + `Coming soon` carrier entries), and **More features**.
- **Voice & Video Call Forwarding:** `Always forward`, `When busy`, `When unanswered`, and `When unreachable` with inline contact picker icon, `Cancel` / `Turn on` / `Turn off`, and carrier MMI codes.
- **Call Waiting & Editable Quick Responses:** Dedicated Call waiting toggle with beep/vibration modes, plus customizable 4-slot Quick responses with **Restore defaults** synced directly to incoming call replies.
- **Default Blurred Phone Wallpaper Picker:** Pick your phone wallpaper once inside **Incoming call settings** (zero extra permissions; solves Android 14–16 blocking apps from reading `WallpaperManager.getDrawable()`).
- **Stronger On-Device Spam Detection:** Multi-signal risk scoring (Wangiri/satellite prefixes, India `140`/`1600`, US `900`, UK/AU premium-rate, spoofed/alternating patterns, malformed IDs, and one-ring/missed burst detection).
- **Bigger, Bolder Typography & Refined Smooth Animations:** Slightly larger, crisper text weights and tightened spring settle curves across transitions and controls.

- **Reliable Auto-Update Popup:** Checks on `onResume()` with a lightweight 2-minute cooldown, retries automatically after offline/Doze failures, bypasses stale CDN/HTTP caches with cache-busting headers, and respects a 6-hour snooze when tapping **Later**.

- **Lightweight Build, Lower Battery & Cross-Device GPU Smoothness:** Full R8 code/resource shrinking and unused-locale trimming slashes APK size dramatically (matching stock system dialers), lean Coil image cache (`10%` RAM cap, `12 MB` disk cap, `RGB_565`), video-only `OrientationEventListener`, adaptive per-phase gesture sensors (`SENSOR_DELAY_NORMAL`), lazy camera-HAL discovery, second-aligned duration ticks, and automatic `DevicePerformanceProfile` GPU-blur tuning so animations stay silky on budget, mid-range, flagship, low-RAM, and battery-saver Android phones.

- **Smooth Opaque Blurred Calling Screen & 2-Row Controls:** Eliminated translucent-window ghosting and lag with a 100% opaque blurred wallpaper backdrop (real blurred phone wallpaper when readable, or a dreamy `WallpaperManager.getWallpaperColors()` mesh gradient — never black!). Matches stock 2-row controls (**Row 1:** Mute, Video call, More; **Row 2:** Speaker, Hang up, Keypad), with **More** expanding cleanly to reveal **Hold**, **Notes** (saved locally per call), and **Add call** / **Merge**. Strictly excludes call recording.

- **True Dialer Portrait Lock:** Both `MainActivity` and `InCallActivity` are locked to portrait (`android:screenOrientation="portrait"`) even when system Auto-Rotate is enabled.
- **Cross-Brand Native Call Islands & Live Updates:** Supports Xiaomi/Redmi/POCO (**HyperIsland**), Vivo/iQOO (**Origin Island / Live Updates**), OPPO/OnePlus/Realme (**Live Alerts / Fluid Cloud**), Samsung (**Now Bar / Live Updates**), Honor (**Magic Capsule**), Huawei (**Live View**), Pixel, Motorola, Nothing, Sony, and Asus via official `CallStyle`, live ticking chronometer, `POST_PROMOTED_NOTIFICATIONS`, and working **Mute**, **Speaker**, and **Hang up** notification/island receiver actions.

- **HyperOS Blocklist, Exceptions & Two-Way Sync:** Exact HyperOS `Blocked numbers and regions`, `Number and region exceptions`, `Add to list` sheet, `Add phone number`/`Add prefix` screen with `Block SMS` & `Block calls` checkboxes, and sliding 3-tab `Add contacts` picker (`Recents | Contacts | Groups`). Syncs two-way with Android's `BlockedNumberContract` + `SEND_TO_VOICEMAIL` so blocks apply across dialers.
- **Consolidated `Blocked call logs(N)` & `Blocked calls` Screen:** Orange `PersonOff` row in Recents opens a dedicated `Blocked calls` screen with tap-to-view number/timestamps, long-press single-caller delete, and floating `Delete all` pill (detecting `BLOCKED_TYPE` and OEM `firewalltype`/`block_reason`).
- **Call Screen Wallpaper Blur & Per-Contact Toggle:** True translucent blurred phone wallpaper fallback during all voice call states; custom calling wallpapers stay crisp by default with a per-contact **Blur during call** toggle.
- **HyperIsland Live Timer & 3 Actions:** Fixed right-side count-up timer (`timerTotal = 0`) and added **Mute**, **Speaker**, and **Hang up** controls to HyperIsland and `CallStyle` ongoing notifications.
- **Full Recents & Carrier Caller ID:** Raises Recents load limit to `5,000` and reads OEM/CNAP columns (`asserted_display_name`, `call_id_name`, `preferred_display_name`, `extra_name`), plus clean **Clear call history** bottom sheet and count-free **Show more** / **Show less**.

- **Blocked Call Log & Detail Popup:** Calls rejected by HyperDial's blocklist rules or Android's blocked-number list are reliably logged as `BLOCKED_TYPE` (zero duplicates), always labeled **Blocked call** in red with a blocked icon on Recents (and Contact Details), and tapping a blocked row opens a GPU-animated popup displaying the caller's exact phone number and date/time(s) called instead of accidentally dialing back.

- **100% GPU Hardware-Layer Animations:** Explicit `android:hardwareAccelerated="true"`, zero-recomposition `graphicsLayer` / `drawBehind` transforms across every screen (Recents, Contacts, Contact Details, Add/Edit Contact, Settings switches & dropdowns, Dock, Dialpad with offscreen alpha flattening, and isolated `InCallScreen` pulse rings), cached `RenderEffect` blur instances, and zero per-frame blur shader reallocations.
- **Worldwide Country & Mobile Support (200+ Countries):** Pure-Kotlin `CountryDialingHelper` covering ITU E.164 calling codes, live `network -> SIM -> locale` detection, IDD exit prefixes (`00`/`011`/`0011`/`010`/`810`), country trunk rules (`0`/`1`/`8`/none), variable subscriber lengths (`8`–`11` digits) with zero cross-country collisions, `12h`/`24h` system clock formatting, `50+` global emergency codes + `TelephonyManager.isEmergencyNumber()`, worldwide toll-free exemptions, and country-scoped spam/blocklist rules.

- **Signature 120fps 3D Dialpad Animation:** Pure-GPU `graphicsLayer` choreography with symmetrical 3D perspective flip-unfold, curved arc trajectory from the exact FAB center, squash-and-stretch spring physics, diagonal ripple key cascade (`#` → `1` with reverse collapse on close), twisting Call button reveal, dual concentric emerald shockwave rings, and a swirling 90° elastic FAB with green-to-frosted crossfade and close catch-ring pulse.

- **Live-Calibrated Stock Dialpad & Bottom Dock Bar:** Calibrated directly on `1236×2750 @ 480dpi` against the live original dialer — balanced `360×370dp` dialpad card (`29sp` digits matching `21dp` stock cap-height, `62dp` rows, `56dp` circular keys, `60dp` green Call button), exact `184×57dp` floating dock pill (`14dp` gap, `57dp` FAB, phone handset Recents icon), and custom circular `19×19dp` 9-dot dialpad icon.
- **Ultra-Smooth 120fps Settings & Popups:** Zero-jank anchored dropdowns and settings controls (eliminated per-frame blur shader reallocations for locked 60/120fps smoothness across all Android phones from budget to flagship).
- **Native Android Carrier Video Calling (ViLTE):** Tapping **Video call** places a native carrier ViLTE call directly with automatic video-capable SIM routing on dual-SIM devices — works across HyperDial, Xiaomi HyperOS Dialer, OPPO ODialer, Vivo Dialer, Samsung, and other ViLTE-capable Android dialers.
- **Original HyperOS Animations:** Inline right-anchored bouncy dropdown popups with Gaussian blur sharpening (`12dp → 0dp`), parallax page push/pop transitions, and white 9-dot icon popup dialpad morph.
- **Native Call Blocklist Settings:** **Block all calls**, **Block calls from strangers** (with HyperOS bottom confirmation sheet), **Forwarded calls**, **Blank numbers**, **Blocked numbers and regions**, and **Number and region exceptions** — enforced on incoming calls while sparing emergency numbers and exceptions.
- **Immediate Ear-Proximity Screen-Off:** Acquires `PROXIMITY_SCREEN_OFF_WAKE_LOCK` (`setReferenceCounted(false)`) right on answer/dialing in earpiece mode so the screen turns off immediately against your ear.
- **HyperOS 3×3 Quick Dial Grid:** Clean hairline-divided `1–9` grid (`1` reserved for Voicemail, `2–9` customizable) moved inside **Call settings → Advanced features**.
- **Advanced Features & Smart Call Gestures:** Toggle **Spam call detection**, **Auto-answer on ear lift** (handset mode), **Bluetooth auto-answer timer** (`Off`/`2s`/`3s`/`5s`/`10s`), **Flip or cover to silence** (Bluetooth & normal), **Cover screen to mute call** (Bluetooth & normal, safe upright guard on earpiece), and **Auto-hold after 15s away from ear** (earpiece voice calls only).
- **Bouncy HyperOS Settings & Clean DTMF Tones:** Spring-bouncy rows, switches, and blur-sharpened modal dialogs matching the 3-dot overflow popup across all settings screens. Standard DTMF keypad tones only (Piano/Flute removed; silent when toggling ON).
- **Flat, Larger In-Call Icons:** Removed button drop shadows and slightly increased In-Call action icons for a cleaner look.

- **Hide Numbers for Saved Contacts:** Optional toggle in Call settings that shows the contact's name only (masking phone number digits across Recents, T9 dialpad matches, Contact Details, call history, QR card, and In-Call screen) while keeping call/SMS/video buttons working normally and leaving unsaved numbers visible.
- **Exact HyperOS Menu & Filter Animations:** 68 fps-matched 3-dot overflow blur morph (`14dp → 0dp` on open, `0dp → 14dp` on close, no dark scrim) and Filter width/height morph (`>` rotates `-90°` to `^`, secondary menu items cross-fade out cleanly).
- **Native System Tap Sounds:** Respects Android's system **Tap sounds** (`SOUND_EFFECTS_ENABLED`) across dialpad keys, dock tabs, rows, buttons, and menus.

- **Native Call Island & Live Updates:**
  - **Android 16+ Live Updates (`POST_PROMOTED_NOTIFICATIONS`):** Silent `IMPORTANCE_DEFAULT` ongoing `CallStyle` notification with `contentTitle`, `setUsesChronometer(true)`, and `setRequestPromotedOngoing(true)` for native status-bar chips with caller name and live ticking duration on HyperOS 3+, OriginOS 6+, ColorOS 16+, OxygenOS 16+, Realme UI 7+, One UI 8+, and Pixel.
  - **Xiaomi / Redmi / POCO HyperIsland (`miui.focus.param`):** Attaches the `param_v2` / `param_island` payload placing the caller's name on the left (`imageTextInfoLeft`) and live count-up call duration on the right end (`sameWidthDigitInfo.timerInfo`), plus `miui.focus.pics` and `miui.focus.actions`.
  - **Vivo / iQOO Origin Island & OPPO / OnePlus / Realme Live Alerts:** Uses clean `CallStyle` promoted ongoing notifications for Android 16+ and maximum compatibility on Android 15 (note: proprietary Android 15 third-party capsule SDKs remain OEM-whitelisted; no fake overlay hacks are used).

- **Xiaomi HyperOS Dialer Clone UI:** True OLED `#000000` background, `#1C1C1E` elevated rounded cards, floating glass bottom dock with smooth tab switching, collapsible T9 dialpad with predictive filtering and haptic feedback, and HyperOS-style Call settings.
- **Dynamic Setup Guide for Every Android Brand & OS Version:** Automatically detects both the phone's **manufacturer/OS skin** and **Android OS version** and adapts the step-by-step default-dialer setup instructions accordingly:
  - **Supported brands & skins:** Xiaomi / Redmi / POCO (HyperOS / MIUI), Vivo / iQOO (Funtouch OS / OriginOS), Samsung (One UI), Motorola (Hello UI / My UX), OPPO (ColorOS), OnePlus (OxygenOS), Realme (Realme UI), Google Pixel (Pixel UI), Nothing / CMF (Nothing OS), Honor (MagicOS), Huawei (EMUI / HarmonyOS), Asus / ROG (ZenUI), Infinix / Tecno / itel (XOS / HiOS), Sony Xperia, Nokia / HMD, and generic Android.
  - **OS-version tailored steps:** Distinct guides for **Android 15+** (Restricted settings / sideload unlock flow), **Android 13–14** (`RoleManager` + permission fallback), **Android 10–12** (`RoleManager` + OEM autostart/battery reliability), and **Android 8–9** (pre-`RoleManager` default app settings). Includes brand and OS preview chips so anyone can check steps for any device.
- **Grouped Recents & Full Contact History Delete:** Deduplicates call history by normalized number/contact so each caller appears once at the top. Deleting from Recents removes all call log entries for that contact/number, not just the latest call.
- **Per-Contact Calling Wallpaper:** Assign a full-screen portrait wallpaper per contact from your gallery (shown on incoming and active voice calls). Falls back to your phone's blurred wallpaper when no contact photo/wallpaper is set.
- **Contacts & Duplicate Guard:** Fast-scroll alphabetical contacts list with Favorites, in-app contact creation/editing, Google account sync support, and duplicate detection (`Update existing`, `Open`, or `Cancel`) when saving contacts.
- **Rich Contact Details:** Favorite toggle, photo picker avatar updates, SMS & connected app shortcuts (WhatsApp, Telegram, Google Meet, etc.), per-contact call history, custom ringtones, home screen pinning, blocking, `.vcf` export, and vCard 3.0 QR code sharing (ZXing).
- **Custom In-Call Screen (`InCallService`):** Caller wallpaper/avatar, live duration timer, slide-to-answer/decline controls, mute, keypad, speaker, add call, hold, native carrier video call switching where supported, and camera/zoom/torch controls.
- **In-App Updater:** Silently checks `update.json` on GitHub over HTTPS and prompts users to download and install newer signed releases, or install a downloaded APK directly from Call settings.

## Tech Stack

- **Language & UI:** Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Architecture:** MVVM with `StateFlow` and Kotlin Coroutines
- **Media & Utilities:** Coil, ZXing Core (`com.google.zxing:core`), AndroidX ExifInterface
- **Platform Integration:** `RoleManager.ROLE_DIALER`, `android.telecom.InCallService`, `CallLog`, `ContactsContract`, `BlockedNumberContract`, `FileProvider`
- **Targets:** `minSdk 26` (Android 8.0) · `targetSdk 35` (Android 15) · `compileSdk 36`

## Installation

1. Download the latest APK from [Releases](https://github.com/ashra786/ChaOS-Dialer/releases/latest).
2. Install it on your Android device (allow installing from your browser/Files app if prompted).
3. Open **ChaOS Dialer**, grant the requested dialer permissions, and follow the automatically detected setup guide for your phone brand and Android version to set ChaOS Dialer as your default Phone app.

## Building from Source

```bash
git clone https://github.com/ashra786/ChaOS-Dialer.git
cd ChaOS-Dialer
./gradlew testDebugUnitTest assembleRelease
```

If `keystore.properties` is not present locally, `assembleRelease` falls back to the debug signing config so contributors can build and test freely. To sign releases with your own keystore, create `keystore.properties` (gitignored) with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.

## Publishing Future Updates

ChaOS Dialer checks `https://raw.githubusercontent.com/ashra786/ChaOS-Dialer/main/update.json` on launch. To ship a new version to all users:

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Build and sign the release APK (`./gradlew assembleRelease`).
3. Create a new GitHub Release (e.g. `v1.2.2`) and attach the signed APK asset.
4. Update `update.json` on `main` with the matching `versionCode`, `versionName`, `apkUrl`, `releaseNotes`, and optionally `apkMirrors` (HTTPS mirror URLs for regions where GitHub is slow/unreachable) and `sha256` (hex SHA-256 checksum of the signed APK).
