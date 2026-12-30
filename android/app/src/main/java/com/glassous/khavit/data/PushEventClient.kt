package com.glassous.khavit.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * 实时推送客户端：通过 OkHttp 长连接读取 JMAP EventSource（SSE）状态变更事件，
 * 并使用指数退避（3s -> 60s）自动重连。
 */
class PushEventClient(
    private val jmapClient: JmapClient,
    private val scope: CoroutineScope,
) {
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    private val _stateEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val stateEvents: SharedFlow<String> = _stateEvents.asSharedFlow()

    private var job: Job? = null

    fun start() {
        stop()
        if (!jmapClient.authenticated) return
        job = scope.launch(Dispatchers.IO) {
            var retryDelay = 3_000L
            while (isActive && jmapClient.authenticated) {
                try {
                    val url = jmapClient.joinUrl("/jmap/eventsource/?types=Email,Mailbox&closeafter=no&ping=60")
                    val req = Request.Builder()
                        .url(url)
                        .get()
                        .header("Authorization", jmapClient.authHeader())
                        .header("Accept", "text/event-stream")
                        .header("Cache-Control", "no-cache")
                        .build()

                    jmapClient.eventStreamHttp.newCall(req).execute().use { res ->
                        if (!res.isSuccessful) {
                            _connected.value = false
                            if (res.code == 401 || res.code == 403) return@launch
                            throw IllegalStateException("SSE HTTP ${res.code}")
                        }
                        val body = res.body ?: throw IllegalStateException("Empty SSE body")
                        _connected.value = true
                        retryDelay = 3_000L

                        BufferedReader(InputStreamReader(body.byteStream(), Charsets.UTF_8)).use { reader ->
                            var eventName = ""
                            val dataBuf = StringBuilder()
                            while (isActive) {
                                val line = reader.readLine() ?: break
                                when {
                                    line.startsWith("event:") -> {
                                        eventName = line.removePrefix("event:").trim()
                                    }
                                    line.startsWith("data:") -> {
                                        if (dataBuf.isNotEmpty()) dataBuf.append('\n')
                                        dataBuf.append(line.removePrefix("data:").trim())
                                    }
                                    line.isBlank() -> {
                                        if (eventName == "state" && dataBuf.isNotEmpty()) {
                                            _stateEvents.tryEmit(dataBuf.toString())
                                        }
                                        eventName = ""
                                        dataBuf.setLength(0)
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    _connected.value = false
                }
                if (!isActive || !jmapClient.authenticated) break
                delay(retryDelay)
                retryDelay = (retryDelay * 2).coerceAtMost(60_000L)
            }
            _connected.value = false
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        _connected.value = false
    }
}
