# Privacy Policy — ChaOS Dialer

**Last updated:** December 31, 2026  
**Package ID:** `com.hyperdial.app`  
**Developer:** ChaOS Dialer (`ashra786`)

ChaOS Dialer is built around strict privacy. We do **not** sell user data, show ads, track you across apps, record calls, or use Android Accessibility Services.

---

## 1. On-Device Data (Local Only)
When you use ChaOS Dialer as your phone app, the following data stays **strictly on your device** and is never uploaded to our servers:
- Contacts, call history, and caller lookup cache
- Call blocklists, exception lists, VIP Do-Not-Disturb bypass lists, and Quick Dial shortcuts
- Private Contacts Vault entries and Ghost Call 24-hour auto-delete timers
- Local call notes (note: tapping **Notes** opens your device's default Notes app directly when one is installed)

## 2. Optional International Calling
If you enable **International Calling** and register an account:
- Your phone connects to our signaling server (`https://chaos-dialer.onrender.com`) backed by a private database hosted in Singapore (`ap-southeast-1`).
- We store **only**:
  - Your chosen unique **User ID** and **Display Name**
  - A **SHA-256 hash** of your linked phone number (**never** your plaintext phone number)
  - A **SHA-256 hash** of your session token and optional Recovery PIN
  - Optional push-wake metadata (if enabled in a future version)
- **Zero call recording or audio storage:** International voice/video calls are peer-to-peer / real-time encrypted media streams (`WebRTC`) using `stun:stun.cloudflare.com:3478` for network discovery. Call audio and video are never recorded or stored on any server.

## 3. Permissions Used & Why
- **Phone / Call Log / Answer Phone Calls (`CALL_PHONE`, `READ_CALL_LOG`, `WRITE_CALL_LOG`, `ANSWER_PHONE_CALLS`, `READ_PHONE_STATE`):** Core dialer functionality, dual-SIM dialing, caller history, spam blocking, and Ghost Call cleanup.
- **Contacts (`READ_CONTACTS`, `WRITE_CONTACTS`):** Displaying, searching, saving contacts, and checking connected calling apps on your device.
- **Microphone (`RECORD_AUDIO`):** Requested **only** during active optional International Calling sessions (never recorded).
- **Camera (`CAMERA`):** Used **only** during active carrier or internet video calls.
- **Notifications / Full-Screen Intent (`POST_NOTIFICATIONS`, `USE_FULL_SCREEN_INTENT`):** Incoming call alerts, Call Island, and Live Updates.
- **Bluetooth (`BLUETOOTH_CONNECT`):** Routing call audio to connected headsets.
- **Internet (`INTERNET`, `ACCESS_NETWORK_STATE`):** Optional International Calling and checking GitHub Releases for app updates.
- **Install Packages (`REQUEST_INSTALL_PACKAGES`):** Optional in-app updater (downloads are SHA-256 verified against `update.json`).

**Explicitly NOT used:** Zero call recording APIs, zero accessibility services, zero ad SDKs, zero third-party analytics SDKs.

## 4. Connected Third-Party Apps
When you choose to reach a number via WhatsApp, Telegram, WeChat, QQ, Signal, Meet, KakaoTalk, Viber, LINE, SMS, or your device's Notes app, ChaOS Dialer simply hands off the intent locally on your phone. Those apps are governed by their own privacy policies.

## 5. Data Retention & Deletion
- Local data is removed immediately when you clear app data or uninstall ChaOS Dialer.
- To request deletion of an optional International Calling User ID record, open an issue at: https://github.com/ashra786/ChaOS-Dialer/issues

## 6. Changes to This Policy
Any updates to this privacy policy will be published in this file at https://github.com/ashra786/ChaOS-Dialer/blob/main/PRIVACY.md.
