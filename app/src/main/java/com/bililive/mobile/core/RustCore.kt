package com.bililive.mobile.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

val AppJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = true
}

@Serializable
data class ApiEnvelope(
    val ok: Boolean = false,
    val status: Int = 0,
    val data: JsonElement = JsonNull,
    @SerialName("raw_text") val rawText: String? = null,
    val error: String? = null,
)

@Serializable
data class StreamEvent(
    @SerialName("stream_id") val streamId: Long = 0,
    @SerialName("event_type") val eventType: String = "",
    val payload: JsonElement = JsonNull,
)

@Serializable
data class RustDanmakuMetadata(
    @SerialName("video_start_time") val videoStartTime: Long? = null,
    val streamer: String? = null,
    @SerialName("room_id") val roomId: String? = null,
    @SerialName("live_title") val liveTitle: String? = null,
)

@Serializable
data class RustDanmakuComment(
    val time: Double = 0.0,
    val mode: Int = 1,
    @SerialName("font_size") val fontSize: Int = 25,
    val color: Long = 0xFFFFFF,
    val timestamp: Long = 0,
    val user: String = "",
    val text: String = "",
)

@Serializable
data class RustSuperChatItem(
    val time: Double = 0.0,
    val user: String = "",
    val price: Double = 0.0,
    val text: String = "",
    val duration: Double = 30.0,
)

@Serializable
data class RustGiftItem(
    val time: Double = 0.0,
    val user: String = "",
    @SerialName("gift_name") val giftName: String = "",
    val count: Int = 1,
    val price: Double = 0.0,
)

@Serializable
data class RustGuardItem(
    val time: Double = 0.0,
    val user: String = "",
    @SerialName("guard_level") val guardLevel: Int = 3,
    @SerialName("gift_name") val giftName: String = "",
    val price: Double = 0.0,
)

@Serializable
data class RustParsedDanmaku(
    val metadata: RustDanmakuMetadata = RustDanmakuMetadata(),
    val danmu: List<RustDanmakuComment> = emptyList(),
    val sc: List<RustSuperChatItem> = emptyList(),
    val gift: List<RustGiftItem> = emptyList(),
    val guard: List<RustGuardItem> = emptyList(),
    val heatmap: List<Int> = emptyList(),
)

@Serializable
data class RustMonitorTileInput(
    val id: String,
    val size: String = "1x1",
    val muted: Boolean = true,
    val volume: Float = 0.8f,
)

@Serializable
data class RustMonitorPlacement(
    val id: String,
    val size: String,
    val col: Int,
    val row: Int,
    @SerialName("col_span") val colSpan: Int,
    @SerialName("row_span") val rowSpan: Int,
    val muted: Boolean,
    val volume: Float,
    @SerialName("available_sizes") val availableSizes: List<String> = emptyList(),
)

@Serializable
data class RustMonitorGridResult(
    val valid: Boolean = true,
    val placements: List<RustMonitorPlacement> = emptyList(),
    @SerialName("used_cells") val usedCells: Int = 0,
    @SerialName("free_cells") val freeCells: Int = 9,
)

@Serializable
data class RustSrtCue(
    val id: Int = 0,
    @SerialName("start_time") val startTime: Double = 0.0,
    @SerialName("end_time") val endTime: Double = 0.0,
    val text: String = "",
)

@Serializable
data class RustSegmentSubtitleOverride(
    val start: Double,
    val end: Double,
    val cues: List<RustSrtCue>,
)

@Serializable
data class RustMergedSrtResult(
    val cues: List<RustSrtCue> = emptyList(),
    val srt: String = "",
)

/**
 * JNI bridge to the Rust core engine (`libbililive_rust_core.so`).
 * Gracefully degrades on JVM host environments (Compose @Preview) where native .so is absent.
 */
object RustCore {
    val isNativeLoaded: Boolean = try {
        System.loadLibrary("bililive_rust_core")
        true
    } catch (_: Throwable) {
        false
    }

    @Volatile
    private var cachedBaseUrl: String = "http://127.0.0.1:18010"

    @Volatile
    private var cachedPassKey: String = ""

    private external fun nativeVersion(): String
    private external fun nativeConfigure(baseUrl: String, passKey: String)
    private external fun nativeTestConnection(baseUrl: String, passKey: String): String
    private external fun nativeHttpRequest(
        method: String,
        path: String,
        queryJson: String,
        bodyJson: String,
    ): String

    private external fun nativeUploadMultipart(
        path: String,
        fieldName: String,
        filePath: String,
        fileName: String,
    ): String

    private external fun nativeDownloadFile(pathOrUrl: String, destPath: String): String
    private external fun nativeBuildMediaUrls(kind: String, id: String): String
    private external fun nativeSignCookieRequest(uid: Long, timestamp: Long): String
    private external fun nativeSha256Hex(input: String): String
    private external fun nativeStartSse(path: String, paramsJson: String, reconnect: Boolean): Long
    private external fun nativeStartMonitorWs(roomIdsJson: String): Long
    private external fun nativeUpdateMonitorWsRooms(streamId: Long, roomIdsJson: String): Boolean
    private external fun nativePollStreamEvents(streamId: Long, maxCount: Int): String
    private external fun nativeStopStream(streamId: Long)
    private external fun nativeParseDanmakuXml(xmlContent: String): String
    private external fun nativePackMonitorGrid(roomsJson: String): String
    private external fun nativeParseSrt(srtContent: String): String
    private external fun nativeMergeSrt(globalCuesJson: String, overridesJson: String): String

    fun version(): String = if (isNativeLoaded) nativeVersion() else "preview-fallback"

    fun configure(baseUrl: String, passKey: String) {
        val norm = baseUrl.trim().trimEnd('/').ifEmpty { "http://127.0.0.1:18010" }
        cachedBaseUrl = if (norm.startsWith("http://") || norm.startsWith("https://")) norm else "http://$norm"
        cachedPassKey = passKey
        if (isNativeLoaded) {
            nativeConfigure(cachedBaseUrl, cachedPassKey)
        }
    }

    suspend fun testConnection(baseUrl: String, passKey: String): ApiEnvelope = withContext(Dispatchers.IO) {
        if (!isNativeLoaded) {
            return@withContext ApiEnvelope(ok = false, error = "Rust native library not loaded")
        }
        val raw = nativeTestConnection(baseUrl, passKey)
        runCatching { AppJson.decodeFromString<ApiEnvelope>(raw) }
            .getOrElse { ApiEnvelope(ok = false, error = it.message) }
    }

    suspend fun request(
        method: String,
        path: String,
        query: Map<String, Any?>? = null,
        body: String? = null,
    ): ApiEnvelope = withContext(Dispatchers.IO) {
        if (!isNativeLoaded) {
            return@withContext ApiEnvelope(ok = false, error = "Rust native library not loaded")
        }
        val queryJson = if (query.isNullOrEmpty()) {
            ""
        } else {
            buildJsonObject {
                query.forEach { (k, v) ->
                    if (v != null) {
                        when (v) {
                            is Boolean -> put(k, JsonPrimitive(v))
                            is Number -> put(k, JsonPrimitive(v))
                            else -> put(k, JsonPrimitive(v.toString()))
                        }
                    }
                }
            }.toString()
        }
        val raw = nativeHttpRequest(method, path, queryJson, body ?: "")
        runCatching { AppJson.decodeFromString<ApiEnvelope>(raw) }
            .getOrElse { ApiEnvelope(ok = false, error = it.message) }
    }

    suspend fun uploadMultipart(
        path: String,
        fieldName: String,
        filePath: String,
        fileName: String = "",
    ): ApiEnvelope = withContext(Dispatchers.IO) {
        if (!isNativeLoaded) {
            return@withContext ApiEnvelope(ok = false, error = "Rust native library not loaded")
        }
        val raw = nativeUploadMultipart(path, fieldName, filePath, fileName)
        runCatching { AppJson.decodeFromString<ApiEnvelope>(raw) }
            .getOrElse { ApiEnvelope(ok = false, error = it.message) }
    }

    suspend fun downloadFile(pathOrUrl: String, destPath: String): ApiEnvelope = withContext(Dispatchers.IO) {
        if (!isNativeLoaded) {
            return@withContext ApiEnvelope(ok = false, error = "Rust native library not loaded")
        }
        val raw = nativeDownloadFile(pathOrUrl, destPath)
        runCatching { AppJson.decodeFromString<ApiEnvelope>(raw) }
            .getOrElse { ApiEnvelope(ok = false, error = it.message) }
    }

    fun videoStreamUrl(videoId: String): String =
        if (isNativeLoaded) nativeBuildMediaUrls("video", videoId)
        else "$cachedBaseUrl/common/video/$videoId"

    fun biliHlsUrl(recorderId: String): String =
        if (isNativeLoaded) nativeBuildMediaUrls("bili_hls", recorderId)
        else "$cachedBaseUrl/bili/stream?id=$recorderId"

    fun coverUrl(nameOrPath: String): String {
        if (nameOrPath.startsWith("http://") || nameOrPath.startsWith("https://")) return nameOrPath
        return if (isNativeLoaded) nativeBuildMediaUrls("cover", nameOrPath)
        else if (nameOrPath.startsWith("/assets/cover/")) "$cachedBaseUrl$nameOrPath"
        else "$cachedBaseUrl/assets/cover/$nameOrPath"
    }

    fun downloadUrl(fileId: String): String =
        if (isNativeLoaded) nativeBuildMediaUrls("download", fileId)
        else "$cachedBaseUrl/assets/download/$fileId"

    fun signCookieRequest(uid: Long, timestamp: Long): String {
        if (isNativeLoaded) return nativeSignCookieRequest(uid, timestamp)
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec("r96gkr8ahc34fsrewr34".toByteArray(), "HmacSHA256"))
        return mac.doFinal("$uid$timestamp".toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun sha256Hex(input: String): String {
        if (isNativeLoaded) return nativeSha256Hex(input)
        return MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray())
            .joinToString("") { "%02x".format(it) }
    }

    fun sseFlow(
        path: String,
        params: Map<String, String> = emptyMap(),
        reconnect: Boolean = true,
    ): Flow<StreamEvent> = flow {
        if (!isNativeLoaded) return@flow
        val paramsJson = JsonObject(params.mapValues { JsonPrimitive(it.value) }).toString()
        val streamId = nativeStartSse(path, paramsJson, reconnect)
        try {
            while (currentCoroutineContext().isActive) {
                val raw = nativePollStreamEvents(streamId, 64)
                val events = runCatching { AppJson.decodeFromString<List<StreamEvent>>(raw) }
                    .getOrDefault(emptyList())
                for (ev in events) {
                    emit(ev)
                    if (ev.eventType == "closed" || ev.eventType == "unauthorized") {
                        return@flow
                    }
                }
                delay(if (events.isEmpty()) 120L else 20L)
            }
        } finally {
            nativeStopStream(streamId)
        }
    }.flowOn(Dispatchers.IO)

    fun startMonitorWs(roomIds: List<String>): Long {
        if (!isNativeLoaded) return -1L
        return nativeStartMonitorWs(AppJson.encodeToString(roomIds))
    }

    fun updateMonitorWsRooms(streamId: Long, roomIds: List<String>): Boolean {
        if (!isNativeLoaded || streamId <= 0L) return false
        return nativeUpdateMonitorWsRooms(streamId, AppJson.encodeToString(roomIds))
    }

    fun stopStream(streamId: Long) {
        if (isNativeLoaded && streamId > 0L) {
            nativeStopStream(streamId)
        }
    }

    fun pollStreamEvents(streamId: Long, maxCount: Int = 64): List<StreamEvent> {
        if (!isNativeLoaded || streamId <= 0L) return emptyList()
        val raw = nativePollStreamEvents(streamId, maxCount)
        return runCatching { AppJson.decodeFromString<List<StreamEvent>>(raw) }
            .getOrDefault(emptyList())
    }

    fun parseDanmakuXml(xmlContent: String): RustParsedDanmaku {
        if (!isNativeLoaded) return RustParsedDanmaku()
        val raw = nativeParseDanmakuXml(xmlContent)
        return runCatching { AppJson.decodeFromString<RustParsedDanmaku>(raw) }
            .getOrDefault(RustParsedDanmaku())
    }

    fun packMonitorGrid(rooms: List<RustMonitorTileInput>): RustMonitorGridResult {
        if (!isNativeLoaded) {
            val placements = rooms.take(9).mapIndexed { idx, r ->
                RustMonitorPlacement(
                    id = r.id,
                    size = r.size,
                    col = idx % 3,
                    row = idx / 3,
                    colSpan = 1,
                    rowSpan = 1,
                    muted = r.muted,
                    volume = r.volume,
                    availableSizes = listOf("1x1", "2x1", "1x2", "2x2"),
                )
            }
            return RustMonitorGridResult(true, placements, placements.size, 9 - placements.size)
        }
        val raw = nativePackMonitorGrid(AppJson.encodeToString(rooms))
        return runCatching { AppJson.decodeFromString<RustMonitorGridResult>(raw) }
            .getOrDefault(RustMonitorGridResult())
    }

    fun parseSrt(srtContent: String): List<RustSrtCue> {
        if (!isNativeLoaded) return emptyList()
        val raw = nativeParseSrt(srtContent)
        return runCatching { AppJson.decodeFromString<List<RustSrtCue>>(raw) }
            .getOrDefault(emptyList())
    }

    fun mergeSrt(
        globalCues: List<RustSrtCue>,
        overrides: List<RustSegmentSubtitleOverride>,
    ): RustMergedSrtResult {
        if (!isNativeLoaded) return RustMergedSrtResult(globalCues, "")
        val raw = nativeMergeSrt(
            AppJson.encodeToString(globalCues),
            AppJson.encodeToString(overrides),
        )
        return runCatching { AppJson.decodeFromString<RustMergedSrtResult>(raw) }
            .getOrDefault(RustMergedSrtResult())
    }
}
