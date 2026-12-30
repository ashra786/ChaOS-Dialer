package com.hyperdial.app.telecom.voip

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * GMS-free OkHttp WebSocket + REST signaling client matching Phase 3 `server/signaling/main.go`.
 * Supports multi-region endpoint failover (e.g., Asia/SG/HK + EU/US) with zero Google dependency.
 */
class VoipSignalingClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _incomingSignals = MutableSharedFlow<VoipSignalEnvelope>(extraBufferCapacity = 32)
    val incomingSignals: SharedFlow<VoipSignalEnvelope> = _incomingSignals.asSharedFlow()

    @Volatile
    private var activeSocket: WebSocket? = null

    @Volatile
    private var activeServerBase: String = ""

    suspend fun registerAccount(
        serverUrls: List<String>,
        userId: String,
        displayName: String,
        phoneHash: String,
        pushTransport: String = "NONE",
        pushToken: String = ""
    ): Result<VoipRegisterResult> = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject()
            .put("userId", userId.trim())
            .put("displayName", displayName.trim())
            .put("phoneHash", phoneHash.trim().lowercase())
            .put(
                "push",
                JSONObject()
                    .put("transport", pushTransport)
                    .put("token", pushToken)
            )
            .toString()

        var lastError: Throwable? = null
        for (base in serverUrls) {
            val clean = VoipPhoneHashHelper.normalizeServerBaseUrl(base)
            if (clean.isEmpty()) continue
            try {
                val req = Request.Builder()
                    .url("$clean/v1/register")
                    .post(bodyJson.toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val serverError = runCatching { JSONObject(text).optString("error").trim() }.getOrDefault("")
                        lastError = when {
                            serverError.contains("userId already", ignoreCase = true) ->
                                IllegalStateException("Username is already taken. Please choose another.")
                            serverError.contains("phoneHash already", ignoreCase = true) ->
                                IllegalStateException("This mobile number is already connected to another account.")
                            serverError.isNotEmpty() -> IllegalStateException(serverError)
                            else -> IllegalStateException("Unable to connect (HTTP ${resp.code})")
                        }
                        if (resp.code == 409 || resp.code == 400) {
                            return@withContext Result.failure(lastError!!)
                        }
                        return@use
                    }
                    val obj = JSONObject(text)
                    return@withContext Result.success(
                        VoipRegisterResult(
                            userId = obj.getString("userId"),
                            displayName = obj.optString("displayName", userId),
                            sessionToken = obj.getString("sessionToken")
                        )
                    )
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("No valid signaling server configured"))
    }

    suspend fun lookupPeer(
        config: VoipConfig,
        userId: String = "",
        phoneHash: String = ""
    ): Result<VoipLookupResult> = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject()
            .put("userId", userId.trim())
            .put("phoneHash", phoneHash.trim().lowercase())
            .toString()

        var lastError: Throwable? = null
        for (base in config.candidateServerUrls()) {
            try {
                val req = Request.Builder()
                    .url("$base/v1/lookup")
                    .header("X-Chaos-User", config.userId)
                    .header("Authorization", "Bearer ${config.sessionToken}")
                    .post(bodyJson.toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = IllegalStateException("Lookup failed (HTTP ${resp.code})")
                        return@use
                    }
                    val obj = JSONObject(resp.body?.string().orEmpty())
                    return@withContext Result.success(
                        VoipLookupResult(
                            found = obj.optBoolean("found", false),
                            userId = obj.optString("userId", ""),
                            online = obj.optBoolean("online", false)
                        )
                    )
                }
            } catch (t: Throwable) {
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("Lookup unavailable"))
    }

    suspend fun fetchTurnCredentials(config: VoipConfig): Result<TurnServerConfig> =
        withContext(Dispatchers.IO) {
            var lastError: Throwable? = null
            for (base in config.candidateServerUrls()) {
                try {
                    val req = Request.Builder()
                        .url("$base/v1/turn-credentials")
                        .header("X-Chaos-User", config.userId)
                        .header("Authorization", "Bearer ${config.sessionToken}")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) {
                            lastError = IllegalStateException("TURN fetch failed (HTTP ${resp.code})")
                            return@use
                        }
                        val obj = JSONObject(resp.body?.string().orEmpty())
                        val urisArr = obj.optJSONArray("uris") ?: JSONArray()
                        val uris = buildList {
                            for (i in 0 until urisArr.length()) {
                                val u = urisArr.optString(i).trim()
                                if (u.isNotEmpty()) add(u)
                            }
                        }
                        return@withContext Result.success(
                            TurnServerConfig(
                                username = obj.optString("username"),
                                password = obj.optString("password"),
                                ttlSeconds = obj.optInt("ttl", 3600),
                                uris = uris
                            )
                        )
                    }
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            Result.failure(lastError ?: IllegalStateException("TURN credentials unavailable"))
        }

    fun connectWebSocket(config: VoipConfig) {
        val candidates = config.candidateServerUrls()
        if (!config.isConfigured || candidates.isEmpty()) return
        val base = candidates.first()
        if (_connected.value && activeServerBase == base && activeSocket != null) return

        disconnect()
        activeServerBase = base
        val wsUrl = VoipPhoneHashHelper.toWebSocketUrl(base)
        if (wsUrl.isEmpty()) return

        val req = Request.Builder()
            .url(wsUrl)
            .header("X-Chaos-User", config.userId)
            .header("Authorization", "Bearer ${config.sessionToken}")
            .build()

        activeSocket = httpClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _connected.value = true
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseEnvelope(text)?.let { env ->
                    _incomingSignals.tryEmit(env)
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                _connected.value = false
                if (activeSocket == webSocket) activeSocket = null
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                _connected.value = false
                if (activeSocket == webSocket) activeSocket = null
            }
        })
    }

    fun send(envelope: VoipSignalEnvelope): Boolean {
        val socket = activeSocket ?: return false
        val json = JSONObject()
            .put("type", envelope.type)
            .put("callId", envelope.callId)
            .put("to", envelope.to)
            .put("mediaType", envelope.mediaType.wireValue)
            .put("timestamp", envelope.timestampMs)
        if (envelope.payloadJson.isNotBlank()) {
            val parsedPayload = runCatching { JSONObject(envelope.payloadJson) }.getOrNull()
            if (parsedPayload != null) {
                json.put("payload", parsedPayload)
            }
        }
        return socket.send(json.toString())
    }

    fun disconnect() {
        runCatching { activeSocket?.close(1000, "client disconnect") }
        activeSocket = null
        _connected.value = false
    }

    private fun parseEnvelope(raw: String): VoipSignalEnvelope? {
        return runCatching {
            val obj = JSONObject(raw)
            VoipSignalEnvelope(
                type = obj.optString("type"),
                callId = obj.optString("callId"),
                from = obj.optString("from"),
                to = obj.optString("to"),
                mediaType = VoipMediaType.fromWire(obj.optString("mediaType")),
                payloadJson = obj.optJSONObject("payload")?.toString().orEmpty(),
                timestampMs = obj.optLong("timestamp", System.currentTimeMillis())
            )
        }.getOrNull()
    }
}
