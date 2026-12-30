# HyperDial R8 / ProGuard rules (minimal & safe for full optimization)

# Keep BuildConfig version fields used by the in-app updater
-keep class com.hyperdial.app.BuildConfig { *; }
-keep class com.hyperdial.app.data.util.AppUpdateInfo { *; }

# Keep Android entry points referenced by Manifest / Telecom / Binder
-keep class com.hyperdial.app.HyperDialApp { *; }
-keep class com.hyperdial.app.MainActivity { *; }
-keep class com.hyperdial.app.InCallActivity { *; }
-keep class com.hyperdial.app.telecom.HyperInCallService { *; }
-keep class com.hyperdial.app.telecom.CallActionReceiver { *; }

# Keep Compose / Navigation route metadata & enums intact
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Suppress harmless optional desktop/JVM warnings from ZXing & Coroutines
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn com.google.zxing.client.j2se.**
-dontwarn org.slf4j.**
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Coil reflection-free safety for BitmapFactory / ImageDecoder
-keep class coil.size.** { *; }
-keep class coil.decode.** { *; }

# Strip verbose debug/trace logging in release builds for smaller DEX & faster execution
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}

# Phase 4: WebRTC & self-managed Telecom ConnectionService
-keep class org.webrtc.** { *; }
-keep class com.hyperdial.app.telecom.voip.VoipConnectionService { *; }
-dontwarn org.webrtc.**
