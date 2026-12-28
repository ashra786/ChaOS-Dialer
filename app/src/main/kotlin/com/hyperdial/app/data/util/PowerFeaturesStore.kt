package com.hyperdial.app.data.util

import android.content.Context
import android.provider.CallLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.ceil

/**
 * Pure, unit-testable repeat-caller & VIP DND bypass evaluator.
 */
object DndBypassEvaluator {
    const val DEFAULT_REPEAT_COUNT = 2
    const val DEFAULT_WINDOW_MS = 3L * 60L * 1000L

    fun shouldBypassDnd(
        normalizedNumber: String,
        nowMs: Long,
        recentCallTimestampsMs: List<Long>,
        vipNumbers: Set<String>,
        requiredCalls: Int = DEFAULT_REPEAT_COUNT,
        windowMs: Long = DEFAULT_WINDOW_MS
    ): Pair<Boolean, String?> {
        if (normalizedNumber.isNotEmpty() && vipNumbers.contains(normalizedNumber)) {
            return true to "VIP contact"
        }
        val cutoff = nowMs - windowMs
        val hitsInWindow = recentCallTimestampsMs.count { it >= cutoff } + 1 // +1 for current call
        return if (hitsInWindow >= requiredCalls) {
            true to "Repeat caller (${hitsInWindow}x in 3m)"
        } else {
            false to null
        }
    }
}

/**
 * Unified local store for ChaOS Dialer Power Features:
 * - Pre-call & in-call notes (shares exact `hyperdial_call_notes` prefs with InCallScreen!)
 * - Ghost temporary call auto-delete (24h TTL)
 * - Private Contacts Vault (salted SHA-256 PIN + hidden contact IDs & normalized numbers)
 * - Smart DND VIP contact bypass list
 */
object PowerFeaturesStore {

    private const val NOTES_PREFS = "hyperdial_call_notes"
    private const val GHOST_PREFS = "hyperdial_ghost_calls"
    private const val VAULT_PREFS = "hyperdial_private_vault"
    private const val DND_PREFS = "hyperdial_dnd_bypass"

    private const val KEY_VAULT_IDS = "vault_contact_ids"
    private const val KEY_VAULT_NUMBERS = "vault_numbers"
    private const val KEY_VAULT_PIN_HASH = "vault_pin_hash"
    private const val KEY_VAULT_PIN_SALT = "vault_pin_salt"
    private const val KEY_DND_VIPS = "dnd_vip_numbers"

    const val GHOST_TTL_MS = 24L * 60L * 60L * 1000L

    private val _vaultContactIds = MutableStateFlow<Set<Long>>(emptySet())
    val vaultContactIds: StateFlow<Set<Long>> = _vaultContactIds.asStateFlow()

    private val _vaultNumbers = MutableStateFlow<Set<String>>(emptySet())
    val vaultNumbers: StateFlow<Set<String>> = _vaultNumbers.asStateFlow()

    private val _ghostExpiryMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val ghostExpiryMap: StateFlow<Map<String, Long>> = _ghostExpiryMap.asStateFlow()

    private val _vipNumbers = MutableStateFlow<Set<String>>(emptySet())
    val vipNumbers: StateFlow<Set<String>> = _vipNumbers.asStateFlow()

    // In-memory timestamps of recent incoming calls for repeat-caller DND bypass
    private val recentIncomingTimestamps = HashMap<String, MutableList<Long>>()

    fun initialize(context: Context) {
        val appCtx = context.applicationContext
        val vPrefs = appCtx.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
        _vaultContactIds.value = vPrefs.getStringSet(KEY_VAULT_IDS, emptySet())
            ?.mapNotNull { it.toLongOrNull() }?.toSet().orEmpty()
        _vaultNumbers.value = vPrefs.getStringSet(KEY_VAULT_NUMBERS, emptySet())
            ?.toSet().orEmpty()

        val gPrefs = appCtx.getSharedPreferences(GHOST_PREFS, Context.MODE_PRIVATE)
        _ghostExpiryMap.value = gPrefs.all.entries.mapNotNull { (k, v) ->
            val exp = (v as? Long) ?: return@mapNotNull null
            k to exp
        }.toMap()

        val dPrefs = appCtx.getSharedPreferences(DND_PREFS, Context.MODE_PRIVATE)
        _vipNumbers.value = dPrefs.getStringSet(KEY_DND_VIPS, emptySet())?.toSet().orEmpty()
    }

    // --- Call Notes (shared with InCallScreen!) ---

    fun noteKeyForNumber(rawNumber: String): String {
        val clean = rawNumber.filter { it.isDigit() || it == '+' }
        return if (clean.isNotBlank()) "note_$clean" else ""
    }

    fun getCallNote(context: Context, rawNumber: String): String {
        val key = noteKeyForNumber(rawNumber)
        if (key.isEmpty()) return ""
        return context.applicationContext
            .getSharedPreferences(NOTES_PREFS, Context.MODE_PRIVATE)
            .getString(key, "").orEmpty()
    }

    fun saveCallNote(context: Context, rawNumber: String, note: String) {
        val key = noteKeyForNumber(rawNumber)
        if (key.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(NOTES_PREFS, Context.MODE_PRIVATE)
        val clean = note.trim()
        if (clean.isEmpty()) prefs.edit().remove(key).apply()
        else prefs.edit().putString(key, clean).apply()
    }

    // --- Ghost / Temporary Calls (auto-delete after 24h) ---

    fun markGhostCall(context: Context, rawNumber: String, ttlMs: Long = GHOST_TTL_MS): Long {
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        if (norm.isEmpty()) return 0L
        val expiresAt = System.currentTimeMillis() + ttlMs
        context.applicationContext.getSharedPreferences(GHOST_PREFS, Context.MODE_PRIVATE)
            .edit().putLong(norm, expiresAt).apply()
        _ghostExpiryMap.value = _ghostExpiryMap.value.toMutableMap().apply { put(norm, expiresAt) }
        return expiresAt
    }

    fun unmarkGhostCall(context: Context, rawNumber: String) {
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        if (norm.isEmpty()) return
        context.applicationContext.getSharedPreferences(GHOST_PREFS, Context.MODE_PRIVATE)
            .edit().remove(norm).apply()
        _ghostExpiryMap.value = _ghostExpiryMap.value.toMutableMap().apply { remove(norm) }
    }

    fun getGhostHoursLeft(rawNumber: String): Int? {
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        val exp = _ghostExpiryMap.value[norm] ?: return null
        val diff = exp - System.currentTimeMillis()
        if (diff <= 0L) return 0
        return ceil(diff / (60.0 * 60.0 * 1000.0)).toInt().coerceAtLeast(1)
    }

    suspend fun cleanupExpiredGhostCalls(context: Context): Int = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val gPrefs = appCtx.getSharedPreferences(GHOST_PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val expired = _ghostExpiryMap.value.filterValues { it <= now }.keys.toList()
        if (expired.isEmpty()) return@withContext 0

        var deletedRows = 0
        if (PermissionsHelper.isPermissionGranted(appCtx, android.Manifest.permission.WRITE_CALL_LOG) &&
            PermissionsHelper.isPermissionGranted(appCtx, android.Manifest.permission.READ_CALL_LOG)
        ) {
            runCatching {
                val idsToDelete = mutableListOf<Long>()
                appCtx.contentResolver.query(
                    CallLog.Calls.CONTENT_URI,
                    arrayOf(CallLog.Calls._ID, CallLog.Calls.NUMBER),
                    null,
                    null,
                    "${CallLog.Calls.DATE} DESC"
                )?.use { c ->
                    var scanned = 0
                    while (c.moveToNext() && scanned < 2000) {
                        scanned++
                        val id = c.getLong(0)
                        val norm = PhoneNumberHelper.normalizeForGrouping(c.getString(1).orEmpty())
                        if (norm in expired) idsToDelete.add(id)
                    }
                }
                idsToDelete.forEach { callId ->
                    deletedRows += appCtx.contentResolver.delete(
                        CallLog.Calls.CONTENT_URI,
                        "${CallLog.Calls._ID} = ?",
                        arrayOf(callId.toString())
                    )
                }
            }
        }

        val editor = gPrefs.edit()
        val updated = _ghostExpiryMap.value.toMutableMap()
        expired.forEach { key ->
            editor.remove(key)
            updated.remove(key)
        }
        editor.apply()
        _ghostExpiryMap.value = updated
        deletedRows
    }

    // --- Private Contacts Vault (salted SHA-256 PIN + hidden contacts) ---

    fun hasVaultPin(context: Context): Boolean =
        context.applicationContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .getString(KEY_VAULT_PIN_HASH, null).isNullOrBlank().not()

    fun setVaultPin(context: Context, pin: String) {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
        val hash = sha256("$saltHex:$pin")
        context.applicationContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_VAULT_PIN_SALT, saltHex)
            .putString(KEY_VAULT_PIN_HASH, hash)
            .apply()
    }

    fun verifyVaultPin(context: Context, pin: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_VAULT_PIN_SALT, null) ?: return false
        val expected = prefs.getString(KEY_VAULT_PIN_HASH, null) ?: return false
        return sha256("$salt:$pin") == expected
    }

    fun hideInVault(context: Context, contactId: Long?, numbers: List<String>) {
        val appCtx = context.applicationContext
        val nextIds = _vaultContactIds.value.toMutableSet()
        if (contactId != null && contactId > 0L) nextIds.add(contactId)
        val nextNums = _vaultNumbers.value.toMutableSet()
        numbers.forEach { raw ->
            val norm = PhoneNumberHelper.normalizeForGrouping(raw)
            if (norm.isNotEmpty()) nextNums.add(norm)
        }
        persistVault(appCtx, nextIds, nextNums)
    }

    fun unhideFromVault(context: Context, contactId: Long?, numbers: List<String>) {
        val appCtx = context.applicationContext
        val nextIds = _vaultContactIds.value.toMutableSet()
        if (contactId != null && contactId > 0L) nextIds.remove(contactId)
        val nextNums = _vaultNumbers.value.toMutableSet()
        numbers.forEach { raw ->
            val norm = PhoneNumberHelper.normalizeForGrouping(raw)
            if (norm.isNotEmpty()) nextNums.remove(norm)
        }
        persistVault(appCtx, nextIds, nextNums)
    }

    fun isHiddenInVault(contactId: Long?, rawNumber: String): Boolean {
        if (!DialerPreferences.privateVaultEnabled.value) return false
        if (contactId != null && contactId > 0L && contactId in _vaultContactIds.value) return true
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        return norm.isNotEmpty() && norm in _vaultNumbers.value
    }

    private fun persistVault(appCtx: Context, ids: Set<Long>, numbers: Set<String>) {
        appCtx.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_VAULT_IDS, ids.map { it.toString() }.toSet())
            .putStringSet(KEY_VAULT_NUMBERS, numbers)
            .apply()
        _vaultContactIds.value = ids
        _vaultNumbers.value = numbers
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    // --- Smart DND Bypass ---

    fun isVipForDnd(rawNumber: String): Boolean {
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        return norm.isNotEmpty() && norm in _vipNumbers.value
    }

    fun setVipForDnd(context: Context, rawNumber: String, isVip: Boolean) {
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        if (norm.isEmpty()) return
        val next = _vipNumbers.value.toMutableSet().apply {
            if (isVip) add(norm) else remove(norm)
        }
        context.applicationContext.getSharedPreferences(DND_PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_DND_VIPS, next).apply()
        _vipNumbers.value = next
    }

    fun recordIncomingAndCheckDndBypass(rawNumber: String): Pair<Boolean, String?> {
        if (!DialerPreferences.dndBypassEnabled.value) return false to null
        val norm = PhoneNumberHelper.normalizeForGrouping(rawNumber)
        if (norm.isEmpty()) return false to null
        val now = System.currentTimeMillis()
        val list = recentIncomingTimestamps.getOrPut(norm) { mutableListOf() }
        // Prune timestamps older than 3 minutes
        list.removeAll { it < now - DndBypassEvaluator.DEFAULT_WINDOW_MS }
        val result = DndBypassEvaluator.shouldBypassDnd(
            normalizedNumber = norm,
            nowMs = now,
            recentCallTimestampsMs = list,
            vipNumbers = _vipNumbers.value
        )
        list.add(now)
        return result
    }
}
