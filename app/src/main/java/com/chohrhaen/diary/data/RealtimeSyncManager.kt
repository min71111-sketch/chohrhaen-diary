package com.chohrhaen.diary.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

enum class RealtimeStatus { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * Supabase Realtime (Phoenix Channels v1.0.0) client over a plain OkHttp WebSocket.
 *
 * Connects to: wss://<project>.supabase.co/realtime/v1/websocket?apikey=<anonKey>&vsn=1.0.0
 * Joins:       realtime:public:events / memos / photos (postgres_changes: event="*")
 * On any postgres_changes event matching our couple_code, triggers a debounced SyncEngine.sync()
 * which reconciles local storage, refreshes Compose UI via StateFlow, and updates the widget.
 */
object RealtimeSyncManager {
    private const val HEARTBEAT_INTERVAL_MS = 25_000L
    private const val DEBOUNCE_SYNC_MS = 400L
    private val TABLES = listOf("events", "memos", "photos")

    private val _status = MutableStateFlow(RealtimeStatus.DISCONNECTED)
    val status: StateFlow<RealtimeStatus> = _status.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val stateLock = Any()
    private var socket: WebSocket? = null
    private var appContext: Context? = null
    private var currentUrl: String = ""
    private var currentKey: String = ""
    private var currentCoupleCode: String = ""
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var debounceJob: Job? = null
    private var reconnectAttempt = 0
    private var shouldRun = false
    private var refCounter = 0

    fun start(context: Context) {
        val app = context.applicationContext
        val settings = SettingsStore(app).load()
        if (!settings.isSupabaseConfigured) {
            stop()
            return
        }
        val wsUrl = buildWebSocketUrl(settings.supabaseUrl, settings.supabaseAnonKey)
        synchronized(stateLock) {
            if (shouldRun && socket != null && wsUrl == currentUrl &&
                settings.supabaseAnonKey == currentKey && settings.coupleCode == currentCoupleCode
            ) {
                return
            }
        }
        stopInternal()
        synchronized(stateLock) {
            shouldRun = true
            appContext = app
            currentUrl = wsUrl
            currentKey = settings.supabaseAnonKey
            currentCoupleCode = settings.coupleCode
            reconnectAttempt = 0
        }
        connect()
    }

    fun restart(context: Context) {
        stop()
        start(context)
    }

    fun stop() {
        synchronized(stateLock) {
            shouldRun = false
        }
        stopInternal()
    }

    private fun stopInternal() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        debounceJob?.cancel()
        debounceJob = null
        val oldSocket: WebSocket?
        synchronized(stateLock) {
            oldSocket = socket
            socket = null
        }
        try {
            oldSocket?.close(1000, "bye")
        } catch (_: Exception) {
        }
        _status.value = RealtimeStatus.DISCONNECTED
    }

    private fun buildWebSocketUrl(baseUrl: String, anonKey: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        val wsBase = when {
            trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
            trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
            trimmed.startsWith("wss://") || trimmed.startsWith("ws://") -> trimmed
            else -> "wss://$trimmed"
        }
        return "$wsBase/realtime/v1/websocket?apikey=${Uri.encode(anonKey)}&vsn=1.0.0"
    }

    private fun connect() {
        try {
            connectInternal()
        } catch (e: Exception) {
            handleConnectFailure()
        }
    }

    private fun connectInternal() {
        val url: String
        synchronized(stateLock) {
            if (!shouldRun || appContext == null || currentUrl.isBlank()) return
            url = currentUrl
        }
        _status.value = RealtimeStatus.CONNECTING
        val request = Request.Builder().url(url).build()
        val newSocket = httpClient.newWebSocket(request, object : WebSocketListener() {

            override fun onOpen(webSocket: WebSocket, response: Response) {
                val accepted: Boolean
                synchronized(stateLock) {
                    if (!shouldRun || (socket != null && socket !== webSocket)) {
                        accepted = false
                    } else {
                        socket = webSocket
                        reconnectAttempt = 0
                        accepted = true
                    }
                }
                if (!accepted) {
                    try {
                        webSocket.close(1000, "replaced")
                    } catch (_: Exception) {
                    }
                    return
                }
                for (table in TABLES) {
                    webSocket.send(buildJoinMessage(table))
                }
                _status.value = RealtimeStatus.CONNECTED
                startHeartbeat(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                try {
                    webSocket.close(1000, null)
                } catch (_: Exception) {
                }
                handleDisconnect(webSocket)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDisconnect(webSocket)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnect(webSocket)
            }
        })
        synchronized(stateLock) {
            if (shouldRun) {
                if (socket == null) socket = newSocket
            } else {
                try {
                    newSocket.cancel()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun handleConnectFailure() {
        val shouldReconnect: Boolean
        synchronized(stateLock) {
            socket = null
            shouldReconnect = shouldRun && appContext != null
        }
        if (!shouldReconnect) {
            _status.value = RealtimeStatus.DISCONNECTED
            return
        }
        _status.value = RealtimeStatus.CONNECTING
        scheduleReconnect()
    }

    private fun handleDisconnect(webSocket: WebSocket) {
        val shouldReconnect: Boolean
        synchronized(stateLock) {
            if (socket !== webSocket) return
            socket = null
            shouldReconnect = shouldRun && appContext != null
        }
        heartbeatJob?.cancel()
        heartbeatJob = null
        if (!shouldReconnect) {
            _status.value = RealtimeStatus.DISCONNECTED
            return
        }
        _status.value = RealtimeStatus.CONNECTING
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        synchronized(stateLock) {
            if (!shouldRun) return
            val attempt = reconnectAttempt.coerceAtMost(5)
            reconnectAttempt = (reconnectAttempt + 1).coerceAtMost(6)
            reconnectJob?.cancel()
            reconnectJob = scope.launch {
                val waitMs = (1000L shl attempt).coerceAtMost(30_000L)
                delay(waitMs)
                connect()
            }
        }
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            var hbRef = 0
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                val alive = synchronized(stateLock) { shouldRun && socket === webSocket }
                if (!alive) break
                hbRef += 1
                webSocket.send("""{"topic":"phoenix","event":"heartbeat","payload":{},"ref":"hb_$hbRef"}""")
            }
        }
    }

    private fun buildJoinMessage(table: String): String {
        val ref: String
        val key: String
        synchronized(stateLock) {
            refCounter += 1
            ref = "join_${refCounter}_$table"
            key = currentKey
        }
        return "{" +
            "\"topic\":\"realtime:public:$table\"," +
            "\"event\":\"phx_join\"," +
            "\"payload\":{" +
            "\"config\":{" +
            "\"broadcast\":{\"ack\":false,\"self\":false}," +
            "\"presence\":{\"key\":\"\"}," +
            "\"postgres_changes\":[{\"event\":\"*\",\"schema\":\"public\",\"table\":\"$table\"}]," +
            "\"private\":false" +
            "}," +
            "\"access_token\":\"$key\"" +
            "}," +
            "\"ref\":\"$ref\"" +
            "}"
    }

    private fun handleMessage(webSocket: WebSocket, text: String) {
        try {
            val root = json.parseToJsonElement(text).jsonObject
            val event = root["event"]?.jsonPrimitive?.contentOrNull ?: return
            val topic = root["topic"]?.jsonPrimitive?.contentOrNull ?: ""
            when (event) {
                "postgres_changes" -> {
                    val data = root["payload"]?.jsonObject?.get("data")?.jsonObject ?: return
                    val table = data["table"]?.jsonPrimitive?.contentOrNull ?: return
                    if (table !in TABLES) return
                    val coupleCode = synchronized(stateLock) { currentCoupleCode }
                    val newCode = extractCoupleCode(data["new"])
                    val oldCode = extractCoupleCode(data["old"])
                    val matchesNew = newCode == null || newCode == coupleCode
                    val matchesOld = oldCode == null || oldCode == coupleCode
                    if (matchesNew && matchesOld) {
                        scheduleDebouncedSync()
                    }
                }
                "phx_error", "phx_close" -> {
                    if (topic.startsWith("realtime:")) {
                        val current = synchronized(stateLock) { socket }
                        if (current === webSocket) {
                            try {
                                webSocket.close(4000, "channel error")
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
                else -> Unit
            }
        } catch (_: Exception) {
        }
    }

    private fun extractCoupleCode(element: JsonElement?): String? {
        val obj = element as? JsonObject ?: return null
        val primitive = obj["couple_code"] as? JsonPrimitive ?: return null
        return primitive.contentOrNull
    }

    private fun scheduleDebouncedSync() {
        val context = synchronized(stateLock) { appContext } ?: return
        synchronized(stateLock) {
            debounceJob?.cancel()
            debounceJob = scope.launch {
                delay(DEBOUNCE_SYNC_MS)
                SyncEngine.sync(context)
            }
        }
    }
}
