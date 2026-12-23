package com.bililive.mobile.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// ==================== Common & Dashboard ====================

@Serializable
data class DashboardStats(
    val startTime: Long? = null,
    val videoTotalDuaration: Double? = null,
    val recordingNum: Int = 0,
    val recorderNum: Int = 0,
)

@Serializable
data class DiskSpaceInfo(
    val total: Double = 0.0,
    val free: Double = 0.0,
    val used: Double = 0.0,
    val usedPercentage: Double = 0.0,
)

@Serializable
data class WhyUploadFailedResult(
    val hasError: Boolean = false,
    val errorInfo: String = "",
)

@Serializable
data class CheckUpdateResult(
    val message: String = "",
    val error: Boolean = false,
    val needUpdate: Boolean = false,
    val downloadUrl: String = "",
    val backupUrl: String = "",
)

@Serializable
data class StuckWebhookPart(
    val id: String = "",
    val file: String = "",
)

@Serializable
data class CommonFileItem(
    val type: String = "file",
    val name: String = "",
    val path: String = "",
    val size: Long? = null,
)

@Serializable
data class CommonFilesResponse(
    val list: List<CommonFileItem> = emptyList(),
    val parent: String = "",
)

@Serializable
data class SystemFontItem(
    val postscriptName: String = "",
    val fullName: String = "",
)

@Serializable
data class ApplyVideoIdResponse(
    val videoId: String = "",
    val expireAt: Long = 0L,
    val type: String = "",
)

// ==================== Monitor Room ====================

@Serializable
data class MonitorRoomItem(
    val id: String = "",
    val size: String = "1x1",
    val muted: Boolean = true,
    val volume: Float = 0.8f,
)

@Serializable
data class MonitorRoomLayout(
    val manageButtonVisible: Boolean = true,
    val hideTitleBar: Boolean = false,
    val rooms: List<MonitorRoomItem> = emptyList(),
)

// ==================== Recorder & Streamer Detail ====================

@Serializable
data class RecordHandleInfo(
    val id: String = "",
    val url: String = "",
    val savePath: String = "",
    val progress: String = "",
    val startTime: Long? = null,
)

@Serializable
data class LiveInfoData(
    val living: Boolean = false,
    val owner: String = "",
    val title: String = "",
    val avatar: String = "",
    val cover: String = "",
    val channelId: String = "",
    val area: String = "",
)

@Serializable
data class RecorderExtra(
    val createTimestamp: Long? = null,
    val avatar: String? = null,
)

@Serializable
data class RecorderSummary(
    val id: String = "",
    val providerId: String = "",
    val channelId: String = "",
    val remarks: String = "",
    val channelURL: String = "",
    val disableAutoCheck: Boolean = false,
    val state: String = "idle",
    val living: Boolean = false,
    val liveTitle: String = "",
    val roomTitle: String = "",
    val owner: String = "",
    val avatar: String = "",
    val cover: String = "",
    val recordTime: Long? = null,
    val liveStartTime: Long? = null,
    val usedSource: String = "",
    val usedStream: String = "",
    val recorderType: String = "auto",
    val sendToWebhook: Boolean = false,
    val quality: String = "highest",
    val recordHandle: RecordHandleInfo? = null,
    val liveInfo: LiveInfoData? = null,
    val extra: RecorderExtra? = null,
    val tempStopIntervalCheck: Boolean = false,
    val onlyAudio: Boolean = false,
    val titleKeywords: String = "",
    val monitorStatus: String = "",
) {
    val displayName: String
        get() = remarks.ifBlank {
            liveInfo?.owner?.ifBlank { null } ?: owner.ifBlank { channelId }
        }

    val displayTitle: String
        get() = liveInfo?.title?.ifBlank { null }
            ?: liveTitle.ifBlank { roomTitle.ifBlank { "暂无直播标题" } }

    val displayAvatar: String
        get() = liveInfo?.avatar?.ifBlank { null }
            ?: extra?.avatar?.ifBlank { null }
            ?: avatar

    val displayCover: String
        get() = liveInfo?.cover?.ifBlank { null } ?: cover

    val isRecording: Boolean
        get() = state == "recording" || recordHandle != null

    val isLiving: Boolean
        get() = living || (liveInfo?.living == true) || isRecording
}

@Serializable
data class PaginationInfo(
    val total: Int = 0,
    val page: Int = 1,
    val pageSize: Int = 20,
)

@Serializable
data class RecorderListPayload(
    val data: List<RecorderSummary> = emptyList(),
    val pagination: PaginationInfo = PaginationInfo(),
)

@Serializable
data class ResolvedChannel(
    val providerId: String = "",
    val channelId: String = "",
    val owner: String = "",
    val uid: String? = null,
    val avatar: String? = null,
)

@Serializable
data class BatchResolveItem(
    val url: String = "",
    val success: Boolean = false,
    val data: ResolvedChannel? = null,
    val error: String? = null,
)

@Serializable
data class BatchResolvePayload(
    val results: List<BatchResolveItem> = emptyList(),
    val successCount: Int = 0,
    val failedCount: Int = 0,
)

@Serializable
data class StreamerDetailSummary(
    val sessionCount: Int = 0,
    val clipCount: Int = 0,
    val totalDuration: Double = 0.0,
    val totalDanmaNum: Long = 0L,
    val totalInteractNum: Long = 0L,
    val lastRecordTime: Long? = null,
)

@Serializable
data class StreamerSessionCard(
    val liveId: String = "",
    val title: String = "",
    val liveStartTime: Long? = null,
    val recordStartTime: Long? = null,
    val recordEndTime: Long? = null,
    val duration: Double = 0.0,
    val clipCount: Int = 0,
    val danmaNum: Long = 0L,
    val interactNum: Long = 0L,
    val status: String = "",
    val records: List<RecordHistoryItem> = emptyList(),
)

@Serializable
data class StreamerDetailPayload(
    val recorderInfo: RecorderSummary = RecorderSummary(),
    val summary: StreamerDetailSummary = StreamerDetailSummary(),
    val pagination: PaginationInfo = PaginationInfo(),
    val data: List<StreamerSessionCard> = emptyList(),
)

@Serializable
data class RecordHistoryItem(
    val id: Long = 0L,
    val streamer_id: Long = 0L,
    val live_id: String = "",
    val title: String = "",
    val live_start_time: Long? = null,
    val record_start_time: Long? = null,
    val record_end_time: Long? = null,
    val video_file: String = "",
    val video_duration: Double? = null,
    val danma_num: Long? = null,
    val interact_num: Long? = null,
    val danma_density: Double? = null,
)

@Serializable
data class RecordHistoryFileInfo(
    val videoFilePath: String = "",
    val videoFileId: String = "",
    val videoFileExt: String = "",
    val videoFileSize: Long = 0L,
    val videoFileUpdatedAt: Long = 0L,
    val danmaFilePath: String? = null,
    val danmaFileId: String? = null,
    val danmaFileExt: String? = null,
)

@Serializable
data class RecentRecordClipItem(
    val id: Long = 0L,
    val title: String = "",
    val recordStartTime: Long? = null,
    val recordEndTime: Long? = null,
    val videoFilePath: String = "",
    val videoFileId: String = "",
    val videoFileSize: Long = 0L,
    val danmaFileId: String? = null,
)

// ==================== Queue & Tasks ====================

@Serializable
data class TaskItem(
    val taskId: String = "",
    val pid: String? = null,
    val type: String = "",
    val name: String = "",
    val status: String = "pending",
    val progress: Double = 0.0,
    val output: String? = null,
    val startTime: Long? = null,
    val endTime: Long? = null,
    val duration: Double? = null,
    val error: String? = null,
    val custsomProgressMsg: String? = null,
    val customProgressMsg: String? = null,
    val extra: JsonObject? = null,
    val fileSize: Long? = null,
) {
    val progressMessage: String
        get() = customProgressMsg ?: custsomProgressMsg ?: ""
}

@Serializable
data class TaskListResponse(
    val list: List<TaskItem> = emptyList(),
    val runningTaskNum: Int = 0,
    val pagination: PaginationInfo = PaginationInfo(),
)

// ==================== File Browser ====================

@Serializable
data class FileBrowserItem(
    val name: String = "",
    val path: String = "",
    val type: String = "file",
    val size: Long = 0L,
    val mtime: Long = 0L,
    val ext: String = "",
    val fileKind: String = "",
    val canPlay: Boolean = false,
    val canPreviewDanma: Boolean = false,
    val canDelete: Boolean = false,
)

@Serializable
data class FileBrowserResponse(
    val rootPath: String = "",
    val currentPath: String = "",
    val parentPath: String? = null,
    val deleteEnabled: Boolean = false,
    val list: List<FileBrowserItem> = emptyList(),
)

// ==================== Users ====================

@Serializable
data class BiliUserItem(
    val uid: Long = 0L,
    val name: String = "",
    val face: String = "",
    val expires: Long = 0L,
    val platform: String = "TV",
)

@Serializable
data class DouyuUserItem(
    val uid: Long = 0L,
    val name: String = "",
    val avatar: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
)

@Serializable
data class QrLoginStartResponse(
    val id: String = "",
    val url: String = "",
    val expiresAt: Long? = null,
)

@Serializable
data class QrLoginPollResponse(
    val status: String = "scan",
    val res: String = "",
    val failReason: String = "",
    val uid: Long? = null,
)

// ==================== Presets ====================

@Serializable
data class NamedPreset(
    val id: String = "",
    val name: String = "",
    val config: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class FfmpegOptionChild(
    val value: String = "",
    val label: String = "",
    val config: JsonObject? = null,
)

@Serializable
data class FfmpegOptionGroup(
    val value: String = "",
    val label: String = "",
    val children: List<FfmpegOptionChild> = emptyList(),
)

// ==================== Video Download & Subscribe ====================

@Serializable
data class VideoResolutionOption(
    val label: String = "",
    val value: String = "",
)

@Serializable
data class VideoPartItem(
    val name: String = "",
    val partId: String = "",
    val isEditing: Boolean = false,
    val extra: JsonElement? = null,
)

@Serializable
data class VideoParseResponse(
    val platform: String = "",
    val videoId: String = "",
    val title: String = "",
    val resolutions: List<VideoResolutionOption> = emptyList(),
    val parts: List<VideoPartItem> = emptyList(),
)

@Serializable
data class VideoSubItem(
    val id: Long = 0L,
    val name: String = "",
    val platform: String = "",
    val subId: String = "",
    val roomId: String = "",
    val enable: Boolean = true,
    val options: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class VideoSubStatusItem(
    val id: Long = 0L,
    val running: Boolean = false,
    val lastScanTime: Long? = null,
    val lastResult: String? = null,
    val lastError: String? = null,
    val recordedCount: Int = 0,
    val latestVideoId: String? = null,
)

@Serializable
data class VideoSubStatusResponse(
    val running: Boolean = false,
    val lastScanTime: Long? = null,
    val nextScanTime: Long? = null,
    val intervalMinutes: Int = 30,
    val totalCount: Int = 0,
    val activeCount: Int = 0,
    val items: List<VideoSubStatusItem> = emptyList(),
)

// ==================== VideoCut & Danmaku ====================

@Serializable
data class CutSegment(
    val id: String,
    val start: Double,
    val end: Double? = null,
    val name: String = "",
    val checked: Boolean = true,
    val tags: List<String> = emptyList(),
    val loading: Boolean = false,
)

@Serializable
data class LiveDanmakuMessage(
    val id: String = "",
    val roomId: String = "",
    val type: String = "comment",
    val text: String = "",
    val user: String = "",
    val color: Long = 0xFFFFFF,
    val price: Double = 0.0,
    val timestamp: Long = System.currentTimeMillis(),
)

@Serializable
data class BiliArchiveItem(
    val aid: Long = 0L,
    val bvid: String = "",
    val title: String = "",
    val cover: String = "",
    val stateDesc: String = "",
)

@Serializable
data class MergeCheckResponse(
    val warnings: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
)
