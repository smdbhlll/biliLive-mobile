package com.bililive.mobile.data

import com.bililive.mobile.core.ApiEnvelope
import com.bililive.mobile.core.AppJson
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.core.RustParsedDanmaku
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

class ApiException(val status: Int, override val message: String) : Exception(message)

/**
 * Complete biliLive-tools HTTP/WS/SSE API facade powered by `RustCore` JNI engine.
 * Covers every route across `/common`, `/config`, `/user`, `/douyu`, `/bili`, `/preset`,
 * `/recorder`, `/record-history`, `/files`, `/danma`, `/task`, `/video`, `/sync`, `/ai`, `/llm`.
 */
object BiliLiveApi {
    @Volatile
    var onUnauthorized: (() -> Unit)? = null

    private suspend fun call(
        method: String,
        path: String,
        query: Map<String, Any?>? = null,
        body: JsonElement? = null,
    ): ApiEnvelope {
        val env = RustCore.request(method, path, query, body?.toString())
        if (env.status == 401) {
            onUnauthorized?.invoke()
        }
        if (!env.ok) {
            throw ApiException(env.status, env.error ?: "请求失败 (${env.status})")
        }
        return env
    }

    private inline fun <reified T> decode(el: JsonElement): T =
        AppJson.decodeFromJsonElement(el)

    private inline fun <reified T> decodePayload(el: JsonElement): T {
        val target = if (el is JsonObject && el.containsKey("payload")) el["payload"]!! else el
        return AppJson.decodeFromJsonElement(target)
    }

    // ==================== Common & Dashboard ====================

    suspend fun testVersion(baseUrl: String, passKey: String): Result<String> {
        val env = RustCore.testConnection(baseUrl, passKey)
        return if (env.ok) {
            val v = env.data.jsonPrimitive.contentOrNull ?: env.rawText ?: "unknown"
            Result.success(v.trim('"'))
        } else {
            Result.failure(ApiException(env.status, env.error ?: "连接失败"))
        }
    }

    suspend fun getVersion(): String {
        val env = call("GET", "/common/version")
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText?.trim('"') ?: ""
    }

    suspend fun getStatistics(): DashboardStats = decode(call("GET", "/common/statistics").data)

    suspend fun getDiskSpace(): DiskSpaceInfo = decode(call("GET", "/common/diskSpace").data)

    suspend fun whyUploadFailed(roomId: String): WhyUploadFailedResult =
        decode(call("GET", "/common/whyUploadFailed", mapOf("roomId" to roomId)).data)

    suspend fun checkUpdate(): CheckUpdateResult = decode(call("GET", "/common/checkUpdate").data)

    suspend fun testWebhook(): List<StuckWebhookPart> =
        decode(call("POST", "/common/testWebhook").data)

    suspend fun handleWebhook(ids: List<String>) {
        val body = buildJsonObject {
            put("data", buildJsonArray { ids.forEach { add(buildJsonObject { put("id", it) }) } })
        }
        call("POST", "/common/handleWebhook", body = body)
    }

    suspend fun getLogContent(): String {
        val env = call("GET", "/common/getLogContent")
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText ?: ""
    }

    suspend fun listCommonFiles(
        path: String = "",
        exts: String? = null,
        type: String? = null,
    ): CommonFilesResponse = decode(
        call(
            "GET",
            "/common/files",
            mapOf("path" to path, "exts" to exts, "type" to type),
        ).data,
    )

    suspend fun getFonts(): List<SystemFontItem> = decode(call("GET", "/common/fonts").data)

    suspend fun applyVideoId(videoPath: String): ApplyVideoIdResponse =
        decode(call("POST", "/common/applyVideoId", body = buildJsonObject { put("videoPath", videoPath) }).data)

    suspend fun readDanma(filepath: String): String {
        val env = call("POST", "/common/readDanma", body = buildJsonObject { put("filepath", filepath) })
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText ?: ""
    }

    suspend fun parseDanmu(filepath: String): RustParsedDanmaku {
        val env = call("POST", "/common/parseDanmu", body = buildJsonObject { put("filepath", filepath) })
        val obj = env.data.jsonObject
        val danmu = (obj["danmu"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map { d ->
            com.bililive.mobile.core.RustDanmakuComment(
                time = d["ts"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                    ?: d["time"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
                mode = d["mode"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1,
                color = d["color"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0xFFFFFF,
                user = d["user"]?.jsonPrimitive?.contentOrNull ?: "",
                text = d["text"]?.jsonPrimitive?.contentOrNull ?: "",
                timestamp = d["timestamp"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        } ?: emptyList()
        val sc = (obj["sc"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map { s ->
            com.bililive.mobile.core.RustSuperChatItem(
                time = s["ts"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
                    ?: s["time"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
                user = s["user"]?.jsonPrimitive?.contentOrNull ?: "",
                price = s["price"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
                text = s["text"]?.jsonPrimitive?.contentOrNull ?: "",
            )
        } ?: emptyList()
        val gift = (obj["gift"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map { g ->
            com.bililive.mobile.core.RustGiftItem(
                time = g["ts"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
                user = g["user"]?.jsonPrimitive?.contentOrNull ?: "",
                giftName = g["gift_name"]?.jsonPrimitive?.contentOrNull
                    ?: g["giftName"]?.jsonPrimitive?.contentOrNull ?: "",
                count = g["gift_count"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 1,
                price = g["gift_price"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
            )
        } ?: emptyList()
        val guard = (obj["guard"] as? JsonArray)?.mapNotNull { it as? JsonObject }?.map { g ->
            com.bililive.mobile.core.RustGuardItem(
                time = g["ts"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
                user = g["user"]?.jsonPrimitive?.contentOrNull ?: "",
                giftName = g["gift_name"]?.jsonPrimitive?.contentOrNull ?: "舰长",
                price = g["gift_price"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull() ?: 0.0,
            )
        } ?: emptyList()
        val metaObj = obj["metadata"] as? JsonObject
        val meta = com.bililive.mobile.core.RustDanmakuMetadata(
            videoStartTime = metaObj?.get("video_start_time")?.jsonPrimitive?.longOrNull,
            streamer = metaObj?.get("streamer")?.jsonPrimitive?.contentOrNull,
            roomId = metaObj?.get("room_id")?.jsonPrimitive?.contentOrNull,
            liveTitle = metaObj?.get("live_title")?.jsonPrimitive?.contentOrNull,
        )
        return RustParsedDanmaku(metadata = meta, danmu = danmu, sc = sc, gift = gift, guard = guard)
    }

    suspend fun genTimeData(filepath: String): List<Double> =
        decode(call("POST", "/common/genTimeData", body = buildJsonObject { put("filepath", filepath) }).data)

    suspend fun readLLC(filepath: String): String {
        val env = call("POST", "/common/readLLC", body = buildJsonObject { put("filepath", filepath) })
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText ?: ""
    }

    suspend fun writeLLC(filepath: String, content: String) {
        call("POST", "/common/writeLLC", body = buildJsonObject {
            put("filepath", filepath)
            put("content", content)
        })
    }

    suspend fun getMonitorRoomLayout(): MonitorRoomLayout? {
        val env = call("GET", "/common/monitor-room")
        val payload = (env.data as? JsonObject)?.get("payload") ?: return null
        if (payload !is JsonObject) return null
        return decode(payload)
    }

    suspend fun saveMonitorRoomLayout(layout: MonitorRoomLayout): MonitorRoomLayout {
        val body = AppJson.parseToJsonElement(AppJson.encodeToString(layout))
        return decodePayload(call("PUT", "/common/monitor-room", body = body).data)
    }

    // ==================== Config ====================

    suspend fun getAppConfig(): JsonObject = call("GET", "/config").data.jsonObject

    suspend fun saveAppConfig(config: JsonObject) {
        call("POST", "/config", body = config)
    }

    suspend fun setConfigKey(key: String, value: JsonElement) {
        call("POST", "/config/set", body = buildJsonObject {
            put("key", key)
            put("value", value)
        })
    }

    suspend fun verifyBiliKey(key: String): JsonObject =
        call("POST", "/config/verifyBiliKey", body = buildJsonObject { put("key", key) }).data.jsonObject

    suspend fun resetBinPath(type: String): String {
        val env = call("POST", "/config/reset-bin", body = buildJsonObject { put("type", type) })
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText?.trim('"') ?: ""
    }

    suspend fun notifyTest(title: String, desp: String, options: JsonObject, notifyType: String) {
        call("POST", "/config/notifyTest", body = buildJsonObject {
            put("title", title)
            put("desp", desp)
            put("options", options)
            put("notifyType", notifyType)
        })
    }

    // ==================== Recorders & History ====================

    suspend fun getRecorderList(
        platform: String? = null,
        status: String? = null,
        name: String? = null,
        autoCheck: String? = null,
        page: Int = 1,
        pageSize: Int = 50,
        sortField: String? = null,
        sortDirection: String? = null,
    ): RecorderListPayload = decodePayload(
        call(
            "GET",
            "/recorder/list",
            mapOf(
                "platform" to platform?.ifBlank { null },
                "status" to status?.ifBlank { null },
                "name" to name?.ifBlank { null },
                "autoCheck" to autoCheck?.ifBlank { null },
                "page" to page,
                "pageSize" to pageSize,
                "sortField" to sortField?.ifBlank { null },
                "sortDirection" to sortDirection?.ifBlank { null },
            ),
        ).data,
    )

    suspend fun getRecorderInfo(id: String): RecorderSummary =
        decodePayload(call("GET", "/recorder/$id/info").data)

    suspend fun getRecorderRaw(id: String): JsonObject {
        val data = call("GET", "/recorder/$id").data.jsonObject
        return data["payload"]?.jsonObject ?: data
    }

    suspend fun getRecorderStream(id: String): String? {
        val data = call("POST", "/recorder/$id/stream").data.jsonObject
        val payload = data["payload"]?.jsonObject ?: data
        return payload["url"]?.jsonPrimitive?.contentOrNull
    }

    suspend fun addRecorder(recorder: JsonObject): RecorderSummary =
        decodePayload(call("POST", "/recorder/add", body = recorder).data)

    suspend fun updateRecorder(id: String, patch: JsonObject): RecorderSummary =
        decodePayload(call("PUT", "/recorder/$id", body = patch).data)

    suspend fun removeRecorder(id: String, removeHistory: Boolean = false) {
        call("DELETE", "/recorder/$id", mapOf("removeHistory" to removeHistory.toString()))
    }

    suspend fun startRecord(id: String) {
        call("POST", "/recorder/$id/start")
    }

    suspend fun stopRecord(id: String) {
        call("POST", "/recorder/$id/stop")
    }

    suspend fun cutRecord(id: String) {
        call("POST", "/recorder/$id/cut")
    }

    suspend fun batchStartRecord(ids: List<String>) {
        call("POST", "/recorder/manager/batch_start_record", body = buildJsonObject {
            put("ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
        })
    }

    suspend fun batchStopRecord(ids: List<String>) {
        call("POST", "/recorder/manager/batch_stop_record", body = buildJsonObject {
            put("ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
        })
    }

    suspend fun resolveRecorder(url: String): JsonObject {
        val data = call("GET", "/recorder/manager/resolve", mapOf("url" to url)).data.jsonObject
        return data["payload"]?.jsonObject ?: data
    }

    suspend fun batchResolveChannels(urls: List<String>): BatchResolvePayload =
        decodePayload(
            call("POST", "/recorder/manager/batchResolveChannel", body = buildJsonObject {
                put("channelURLs", buildJsonArray { urls.forEach { add(JsonPrimitive(it)) } })
            }).data,
        )

    suspend fun refreshLiveInfo(ids: List<String>, forceRequest: Boolean = true) {
        call("POST", "/recorder/manager/live-info", body = buildJsonObject {
            put("ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
            put("forceRequest", forceRequest)
        })
    }

    suspend fun getRecentRecordFolder(id: String): String {
        val data = call("GET", "/recorder/$id/recent-record-folder").data.jsonObject
        val payload = data["payload"]?.jsonObject ?: data
        return payload["folderPath"]?.jsonPrimitive?.contentOrNull ?: ""
    }

    suspend fun getStreamerDetail(
        recorderId: String,
        page: Int = 1,
        pageSize: Int = 10,
        startTime: Long? = null,
        endTime: Long? = null,
    ): StreamerDetailPayload = decodePayload(
        call(
            "GET",
            "/recorder/detail",
            mapOf(
                "recorderId" to recorderId,
                "page" to page,
                "pageSize" to pageSize,
                "startTime" to startTime,
                "endTime" to endTime,
            ),
        ).data,
    )

    suspend fun getRecorderCalendar(recorderId: String, startTime: Long, endTime: Long): List<Long> =
        decodePayload(
            call(
                "GET",
                "/recorder/calendar",
                mapOf("recorderId" to recorderId, "startTime" to startTime, "endTime" to endTime),
            ).data,
        )

    suspend fun getRecordHistoryList(
        roomId: String,
        platform: String,
        liveId: String? = null,
        page: Int = 1,
        pageSize: Int = 20,
        startTime: Long? = null,
        endTime: Long? = null,
    ): Pair<List<RecordHistoryItem>, PaginationInfo> {
        val obj = call(
            "GET",
            "/record-history/list",
            mapOf(
                "room_id" to roomId,
                "platform" to platform,
                "liveId" to liveId,
                "page" to page,
                "pageSize" to pageSize,
                "startTime" to startTime,
                "endTime" to endTime,
            ),
        ).data.jsonObject
        val list: List<RecordHistoryItem> = obj["data"]?.let { decode(it) } ?: emptyList()
        val pag: PaginationInfo = obj["pagination"]?.let { decode(it) } ?: PaginationInfo()
        return list to pag
    }

    suspend fun deleteRecordHistory(id: Long) {
        call("DELETE", "/record-history/$id")
    }

    suspend fun getRecordHistoryFile(id: Long): RecordHistoryFileInfo =
        decode(call("GET", "/record-history/file/$id").data)

    suspend fun getRecentClips(roomId: String, platform: String): List<RecentRecordClipItem> {
        val obj = call(
            "GET",
            "/record-history/recent-clips",
            mapOf("room_id" to roomId, "platform" to platform),
        ).data.jsonObject
        return obj["data"]?.let { decode(it) } ?: emptyList()
    }

    suspend fun getDanmaFileForVideo(videoFilePath: String): RecordHistoryFileInfo =
        decode(
            call(
                "POST",
                "/record-history/danma-file",
                body = buildJsonObject { put("videoFilePath", videoFilePath) },
            ).data,
        )

    // ==================== Tasks & Processing ====================

    suspend fun getTasks(
        type: String? = null,
        status: String? = null,
        page: Int = 1,
        pageSize: Int = 50,
    ): TaskListResponse = decode(
        call(
            "GET",
            "/task",
            mapOf("type" to type?.ifBlank { null }, "status" to status?.ifBlank { null }, "page" to page, "pageSize" to pageSize),
        ).data,
    )

    suspend fun taskAction(taskId: String, action: String) {
        call("POST", "/task/$taskId/$action")
    }

    suspend fun removeTasksBatch(ids: List<String>) {
        call("POST", "/task/removeBatch", body = buildJsonObject {
            put("ids", buildJsonArray { ids.forEach { add(JsonPrimitive(it)) } })
        })
    }

    suspend fun getTaskDownloadId(taskId: String): String {
        val env = call("GET", "/task/$taskId/download")
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText?.trim('"') ?: ""
    }

    suspend fun addExtraVideoTask(taskId: String, filePath: String, partName: String) {
        call("POST", "/task/addExtraVideoTask", body = buildJsonObject {
            put("taskId", taskId)
            put("filePath", filePath)
            put("partName", partName)
        })
    }

    suspend fun editVideoPartName(taskId: String, partName: String) {
        call("POST", "/task/editVideoPartName", body = buildJsonObject {
            put("taskId", taskId)
            put("partName", partName)
        })
    }

    suspend fun submitBurn(body: JsonObject): JsonObject =
        call("POST", "/task/burn", body = body).data.jsonObject

    suspend fun submitTranscode(body: JsonObject): JsonObject =
        call("POST", "/task/transcode", body = body).data.jsonObject

    suspend fun submitConvertXml2Ass(body: JsonObject): JsonObject =
        call("POST", "/task/convertXml2Ass", body = body).data.jsonObject

    suspend fun checkMergeVideos(inputVideos: List<String>): MergeCheckResponse =
        decode(
            call("POST", "/task/checkMergeVideos", body = buildJsonObject {
                put("inputVideos", buildJsonArray { inputVideos.forEach { add(JsonPrimitive(it)) } })
            }).data,
        )

    suspend fun submitMergeVideo(body: JsonObject): JsonObject =
        call("POST", "/task/mergeVideo", body = body).data.jsonObject

    suspend fun submitMergeXml(body: JsonObject) {
        call("POST", "/danma/mergeXml", body = body)
    }

    suspend fun submitFlvRepair(body: JsonObject): JsonObject =
        call("POST", "/task/flvRepair", body = body).data.jsonObject

    suspend fun submitCut(body: JsonObject): JsonObject =
        call("POST", "/task/cut", body = body).data.jsonObject

    suspend fun submitCutSubtitle(body: JsonObject) {
        call("POST", "/task/cutSubtitle", body = body)
    }

    suspend fun extractWaveformPeaks(input: String): List<Float> {
        val obj = call("POST", "/task/extractPeaks", body = buildJsonObject { put("input", input) }).data.jsonObject
        val arr = obj["output"]?.jsonObject?.get("data")?.jsonArray ?: return emptyList()
        return arr.mapNotNull { it.jsonPrimitive.contentOrNull?.toFloatOrNull() }
    }

    suspend fun testVirtualRecord(body: JsonObject): JsonObject =
        call("POST", "/task/testVirtualRecord", body = body).data.jsonObject

    suspend fun executeVirtualRecord(body: JsonObject): JsonObject =
        call("POST", "/task/executeVirtualRecord", body = body).data.jsonObject

    // ==================== File Browser ====================

    suspend fun listBrowserFiles(path: String? = null): FileBrowserResponse =
        decode(call("GET", "/files/list", mapOf("path" to path?.ifBlank { null })).data)

    suspend fun requestFileDownload(path: String): String {
        val obj = call("POST", "/files/download", body = buildJsonObject { put("path", path) }).data.jsonObject
        return obj["fileId"]?.jsonPrimitive?.contentOrNull ?: ""
    }

    suspend fun deleteBrowserFile(path: String) {
        call("POST", "/files/delete", body = buildJsonObject { put("path", path) })
    }

    // ==================== Danma ====================

    suspend fun getDanmaContent(danmaId: String): JsonObject =
        call("GET", "/danma/content/$danmaId").data.jsonObject

    // ==================== Video Download & Subscribe ====================

    suspend fun parseVideoUrl(url: String): VideoParseResponse =
        decode(call("POST", "/video/parse", body = buildJsonObject { put("url", url) }).data)

    suspend fun downloadVideo(body: JsonObject) {
        call("POST", "/video/download", body = body)
    }

    suspend fun parseSubUrl(url: String): JsonObject =
        call("POST", "/video/sub/parse", body = buildJsonObject { put("url", url) }).data.jsonObject

    suspend fun listVideoSubs(): List<VideoSubItem> = decode(call("GET", "/video/sub/list").data)

    suspend fun getVideoSubStatus(): VideoSubStatusResponse = decode(call("GET", "/video/sub/status").data)

    suspend fun addVideoSub(body: JsonObject) {
        call("POST", "/video/sub/add", body = body)
    }

    suspend fun updateVideoSub(body: JsonObject) {
        call("POST", "/video/sub/update", body = body)
    }

    suspend fun removeVideoSub(id: Long) {
        call("POST", "/video/sub/remove", body = buildJsonObject { put("id", id) })
    }

    suspend fun checkVideoSub(id: Long) {
        call("POST", "/video/sub/check", body = buildJsonObject { put("id", id) })
    }

    suspend fun checkAllVideoSubs() {
        call("POST", "/video/sub/checkAll")
    }

    // ==================== Cloud Sync ====================

    suspend fun submitFileSync(body: JsonObject): String {
        val env = call("POST", "/sync/sync", body = body)
        return (env.data as? JsonPrimitive)?.contentOrNull ?: ""
    }

    suspend fun checkSyncLogin(params: Map<String, Any?>): Boolean {
        val env = call("GET", "/sync/isLogin", params)
        return (env.data as? JsonPrimitive)?.booleanOrNull ?: false
    }

    suspend fun testSyncUpload(body: JsonObject) {
        call("POST", "/sync/uploadTest", body = body)
    }

    suspend fun baiduPcsLogin(cookie: String, execPath: String) {
        call("POST", "/sync/baiduPCSLogin", body = buildJsonObject {
            put("cookie", cookie)
            put("execPath", execPath)
        })
    }

    suspend fun pan123Login(clientId: String, clientSecret: String) {
        call("POST", "/sync/pan123Login", body = buildJsonObject {
            put("clientId", clientId)
            put("clientSecret", clientSecret)
        })
    }

    suspend fun aliyunpanLogin(execPath: String, type: String): String {
        val env = call("GET", "/sync/aliyunpanLogin", mapOf("execPath" to execPath, "type" to type))
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText ?: ""
    }

    suspend fun quarkAuthStart(): JsonObject =
        call("POST", "/sync/quarkAuthStart").data.jsonObject

    suspend fun quarkAuthPoll(pageCode: String, clientDeviceId: String): JsonObject =
        call("POST", "/sync/quarkAuthPoll", body = buildJsonObject {
            put("pageCode", pageCode)
            put("clientDeviceId", clientDeviceId)
        }).data.jsonObject

    // ==================== Users & Bili Upload ====================

    suspend fun listBiliUsers(): List<BiliUserItem> = decode(call("GET", "/user/list").data)

    suspend fun deleteBiliUser(uid: Long) {
        call("POST", "/user/delete", body = buildJsonObject { put("uid", uid) })
    }

    suspend fun updateBiliUser(uid: Long) {
        call("POST", "/user/update", body = buildJsonObject { put("uid", uid) })
    }

    suspend fun updateBiliAuth(uid: Long) {
        call("POST", "/user/update_auth", body = buildJsonObject { put("uid", uid) })
    }

    suspend fun getBiliCookie(uid: Long): String {
        val ts = System.currentTimeMillis() / 1000L
        val sig = RustCore.signCookieRequest(uid, ts)
        val env = call("POST", "/user/get_cookie", body = buildJsonObject {
            put("uid", uid)
            put("timestamp", ts)
            put("signature", sig)
        })
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText ?: ""
    }

    suspend fun importBiliCookie(uid: Long, cookie: String) {
        call("POST", "/user/import_cookie", body = buildJsonObject {
            put("uid", uid)
            put("cookie", cookie)
        })
    }

    suspend fun startBiliQrLogin(): QrLoginStartResponse = decode(call("POST", "/bili/login").data)

    suspend fun pollBiliQrLogin(id: String): QrLoginPollResponse =
        decode(call("GET", "/bili/login/poll", mapOf("id" to id)).data)

    suspend fun cancelBiliQrLogin(id: String) {
        call("POST", "/bili/login/cancel", body = buildJsonObject { put("id", id) })
    }

    suspend fun listDouyuUsers(): List<DouyuUserItem> = decode(call("GET", "/douyu/user/list").data)

    suspend fun startDouyuQrLogin(): QrLoginStartResponse = decode(call("POST", "/douyu/login").data)

    suspend fun pollDouyuQrLogin(id: String): QrLoginPollResponse =
        decode(call("GET", "/douyu/login/poll", mapOf("id" to id)).data)

    suspend fun cancelDouyuQrLogin(id: String) {
        call("POST", "/douyu/login/cancel", body = buildJsonObject { put("id", id) })
    }

    suspend fun validateDouyuUser(uid: Long): Boolean {
        val obj = call("POST", "/douyu/user/validate", body = buildJsonObject { put("uid", uid) }).data.jsonObject
        return obj["valid"]?.jsonPrimitive?.booleanOrNull ?: false
    }

    suspend fun updateDouyuAuth(uid: Long) {
        call("POST", "/douyu/user/update_auth", body = buildJsonObject { put("uid", uid) })
    }

    suspend fun deleteDouyuUser(uid: Long) {
        call("POST", "/douyu/user/delete", body = buildJsonObject { put("uid", uid) })
    }

    suspend fun getBiliArchives(uid: Long, pn: Int = 1, ps: Int = 10, keyword: String = ""): List<BiliArchiveItem> {
        val obj = call(
            "GET",
            "/bili/archives",
            mapOf("uid" to uid, "pn" to pn, "ps" to ps, "keyword" to keyword.ifBlank { null }),
        ).data.jsonObject
        val audits = obj["arc_audits"]?.jsonArray ?: return emptyList()
        return audits.mapNotNull { entry ->
            val arc = entry.jsonObject["Archive"]?.jsonObject ?: return@mapNotNull null
            BiliArchiveItem(
                aid = arc["aid"]?.jsonPrimitive?.longOrNull ?: 0L,
                bvid = arc["bvid"]?.jsonPrimitive?.contentOrNull ?: "",
                title = arc["title"]?.jsonPrimitive?.contentOrNull ?: "",
                cover = arc["cover"]?.jsonPrimitive?.contentOrNull ?: "",
                stateDesc = arc["state_desc"]?.jsonPrimitive?.contentOrNull ?: "",
            )
        }
    }

    suspend fun uploadToBili(body: JsonObject): JsonObject =
        call("POST", "/bili/upload", body = body).data.jsonObject

    suspend fun validBiliUploadParams(config: JsonObject) {
        call("POST", "/bili/validUploadParams", body = config)
    }

    suspend fun formatBiliTitle(template: String): String {
        val env = call("POST", "/bili/formatTitle", body = buildJsonObject { put("template", template) })
        return (env.data as? JsonPrimitive)?.contentOrNull ?: env.rawText?.trim('"') ?: template
    }

    // ==================== Presets ====================

    suspend fun listDanmuPresets(): List<NamedPreset> = decode(call("GET", "/preset/danmu").data)
    suspend fun saveDanmuPreset(id: String, body: JsonObject) {
        call("PUT", "/preset/danmu/$id", body = body)
    }
    suspend fun createDanmuPreset(body: JsonObject) {
        call("POST", "/preset/danmu", body = body)
    }
    suspend fun deleteDanmuPreset(id: String) {
        call("DELETE", "/preset/danmu/$id")
    }

    suspend fun listVideoPresets(): List<NamedPreset> = decode(call("GET", "/preset/video").data)
    suspend fun saveVideoPreset(id: String, body: JsonObject) {
        call("PUT", "/preset/video/$id", body = body)
    }
    suspend fun createVideoPreset(body: JsonObject) {
        call("POST", "/preset/video", body = body)
    }
    suspend fun deleteVideoPreset(id: String) {
        call("DELETE", "/preset/video/$id")
    }

    suspend fun listFfmpegOptions(): List<FfmpegOptionGroup> = decode(call("GET", "/preset/ffmpeg/options").data)
    suspend fun listFfmpegPresets(): List<NamedPreset> = decode(call("GET", "/preset/ffmpeg").data)
    suspend fun saveFfmpegPreset(id: String, body: JsonObject) {
        call("PUT", "/preset/ffmpeg/$id", body = body)
    }

    suspend fun listSubtitleStylePresets(): List<NamedPreset> = decode(call("GET", "/preset/subtitle-style").data)
    suspend fun saveSubtitleStylePreset(id: String, body: JsonObject) {
        call("PUT", "/preset/subtitle-style/$id", body = body)
    }

    // ==================== AI & LLM ====================

    suspend fun aiSongRecognize(file: String, startTime: Double, endTime: Double, mode: String = "name"): JsonObject =
        call("POST", "/ai/song-recognize", body = buildJsonObject {
            put("file", file)
            put("startTime", startTime)
            put("endTime", endTime)
            put("mode", mode)
        }).data.jsonObject

    suspend fun aiSubtitle(file: String, startTime: Double? = null, endTime: Double? = null, song: Boolean = false): String {
        val obj = call("POST", "/ai/subtitle", body = buildJsonObject {
            put("file", file)
            if (startTime != null) put("startTime", startTime)
            if (endTime != null) put("endTime", endTime)
            put("song", song)
        }).data.jsonObject
        return obj["srt"]?.jsonPrimitive?.contentOrNull ?: ""
    }

    suspend fun getOllamaModels(baseUrl: String): List<String> =
        decode(call("GET", "/llm/ollama/modelList", mapOf("baseUrl" to baseUrl)).data)
}
