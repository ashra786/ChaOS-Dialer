package com.hyperdial.app.data.util

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telecom.PhoneAccount
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat

data class SimAccountInfo(
    val slotNumber: Int,
    val label: String,
    val handle: PhoneAccountHandle
)

object PermissionsHelper {

    val requiredRuntimePermissions: Array<String>
        get() = buildList {
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.WRITE_CALL_LOG)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.WRITE_CONTACTS)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.ANSWER_PHONE_CALLS)
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()

    fun hasCameraPermission(context: Context): Boolean =
        isPermissionGranted(context, Manifest.permission.CAMERA)

    fun hasAllCorePermissions(context: Context): Boolean {
        val mandatory = listOf(
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.CALL_PHONE,
            Manifest.permission.READ_PHONE_STATE
        )
        return mandatory.all { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun isPermissionGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasMissingRuntimePermissions(context: Context): Boolean =
        requiredRuntimePermissions.any { !isPermissionGranted(context, it) }

    fun isDefaultDialer(context: Context): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            } else {
                val telecomManager = context.getSystemService(TelecomManager::class.java)
                telecomManager?.defaultDialerPackage == context.packageName
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun createDefaultDialerIntent(context: Context): Intent? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null &&
                    roleManager.isRoleAvailable(RoleManager.ROLE_DIALER) &&
                    !roleManager.isRoleHeld(RoleManager.ROLE_DIALER)
                ) {
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
                } else {
                    null
                }
            } else {
                Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
                    putExtra(
                        TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,
                        context.packageName
                    )
                }
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun createDefaultAppsSettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createAppDetailsSettingsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createSecuritySettingsIntent(): Intent =
        Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /**
     * Checks whether any cellular PhoneAccount on this device supports native carrier
     * video calling (ViLTE / IMS VT). Works across HyperDial, HyperOS Dialer, Vivo Dialer,
     * Oppo Dialer, etc. on ViLTE-capable carriers.
     */
    fun isNativeVideoCallingAvailable(context: Context): Boolean {
        if (!isPermissionGranted(context, Manifest.permission.READ_PHONE_STATE)) return false
        return try {
            val telecomManager = context.getSystemService(TelecomManager::class.java) ?: return false
            @Suppress("MissingPermission")
            val accounts = telecomManager.callCapablePhoneAccounts
            accounts.any { handle ->
                val account = telecomManager.getPhoneAccount(handle) ?: return@any false
                account.hasCapabilities(PhoneAccount.CAPABILITY_VIDEO_CALLING)
            }
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Returns a ViLTE-capable cellular PhoneAccountHandle if the device has one,
     * preferring the user's default outgoing tel account when it supports video calling.
     * Ensures dual-SIM Xiaomi/OPPO/Vivo/Samsung devices route native video calls properly.
     */
    fun findVideoCapablePhoneAccount(context: Context): PhoneAccountHandle? {
        if (!isPermissionGranted(context, Manifest.permission.READ_PHONE_STATE)) return null
        return try {
            val telecomManager = context.getSystemService(TelecomManager::class.java) ?: return null
            @Suppress("MissingPermission")
            val defaultHandle = telecomManager.getDefaultOutgoingPhoneAccount("tel")
            if (defaultHandle != null) {
                val defaultAccount = telecomManager.getPhoneAccount(defaultHandle)
                if (defaultAccount?.hasCapabilities(PhoneAccount.CAPABILITY_VIDEO_CALLING) == true) {
                    return defaultHandle
                }
            }
            @Suppress("MissingPermission")
            val accounts = telecomManager.callCapablePhoneAccounts
            accounts.firstOrNull { handle ->
                telecomManager.getPhoneAccount(handle)
                    ?.hasCapabilities(PhoneAccount.CAPABILITY_VIDEO_CALLING) == true
            }
        } catch (_: Throwable) {
            null
        }
    }

    /**
     * Returns active cellular SIM accounts (up to 2) ordered by slot index (SIM 1, SIM 2).
     * Requires READ_PHONE_STATE; gracefully returns empty list if unavailable.
     */
    fun getActiveSimAccounts(context: Context): List<SimAccountInfo> {
        if (!isPermissionGranted(context, Manifest.permission.READ_PHONE_STATE)) return emptyList()
        return try {
            val telecomManager = context.getSystemService(TelecomManager::class.java) ?: return emptyList()
            val subManager = context.getSystemService(SubscriptionManager::class.java)
            @Suppress("MissingPermission")
            val activeSubs = runCatching { subManager?.activeSubscriptionInfoList.orEmpty() }.getOrDefault(emptyList())
            @Suppress("MissingPermission")
            val accounts = runCatching { telecomManager.callCapablePhoneAccounts.orEmpty() }.getOrDefault(emptyList())
            if (accounts.isEmpty()) return emptyList()

            accounts.mapIndexed { idx, handle ->
                val matchingSub = activeSubs.firstOrNull { sub ->
                    val id = handle.id.orEmpty()
                    id == sub.subscriptionId.toString() ||
                        (!sub.iccId.isNullOrBlank() && id.contains(sub.iccId, ignoreCase = true))
                } ?: activeSubs.getOrNull(idx)
                val slotNum = if (matchingSub != null) matchingSub.simSlotIndex + 1 else idx + 1
                val carrier = matchingSub?.displayName?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: telecomManager.getPhoneAccount(handle)?.label?.toString()?.trim()?.takeIf { it.isNotBlank() }
                    ?: "SIM $slotNum"
                SimAccountInfo(
                    slotNumber = slotNum.coerceIn(1, 2),
                    label = carrier,
                    handle = handle
                )
            }
                .distinctBy { it.handle.id }
                .sortedBy { it.slotNumber }
                .take(2)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    /**
     * Places a voice or native carrier ViLTE video call via TelecomManager.placeCall
     * (preferred for ROLE_DIALER, including emergency calls), falling back to ACTION_CALL
     * or ACTION_DIAL if CALL_PHONE is not yet granted.
     */
    fun placeCall(
        context: Context,
        rawNumber: String,
        phoneAccountHandle: PhoneAccountHandle? = null,
        videoState: Int = VideoProfile.STATE_AUDIO_ONLY
    ): Boolean {
        val dialable = PhoneNumberHelper.sanitizeForDialing(rawNumber)
        if (dialable.isBlank()) return false

        val telUri = Uri.fromParts("tel", dialable, null)
        val hasCallPhone = isPermissionGranted(context, Manifest.permission.CALL_PHONE)

        if (hasCallPhone) {
            try {
                val telecomManager = context.getSystemService(TelecomManager::class.java)
                if (telecomManager != null) {
                    val extras = Bundle().apply {
                        if (phoneAccountHandle != null) {
                            putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, phoneAccountHandle)
                        }
                        if (videoState != VideoProfile.STATE_AUDIO_ONLY) {
                            putInt(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, videoState)
                        }
                    }
                    telecomManager.placeCall(telUri, extras)
                    return true
                }
            } catch (_: SecurityException) {
                // Fall through to ACTION_CALL / ACTION_DIAL fallback
            } catch (_: Throwable) {
                // Fall through to ACTION_CALL / ACTION_DIAL fallback
            }

            try {
                val callIntent = Intent(Intent.ACTION_CALL, telUri).apply {
                    if (videoState != VideoProfile.STATE_AUDIO_ONLY) {
                        putExtra(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, videoState)
                    }
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(callIntent)
                return true
            } catch (_: Throwable) {
                // Fall through to ACTION_DIAL
            }
        }

        return try {
            val dialIntent = Intent(Intent.ACTION_DIAL, telUri).apply {
                if (videoState != VideoProfile.STATE_AUDIO_ONLY) {
                    putExtra(TelecomManager.EXTRA_START_CALL_WITH_VIDEO_STATE, videoState)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(dialIntent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openSms(context: Context, rawNumber: String): Boolean {
        val dialable = PhoneNumberHelper.sanitizeForDialing(rawNumber).ifBlank { rawNumber.trim() }
        if (dialable.isBlank()) return false
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(dialable)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openVoicemail(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_CALL, Uri.fromParts("voicemail", "", null)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }
}
