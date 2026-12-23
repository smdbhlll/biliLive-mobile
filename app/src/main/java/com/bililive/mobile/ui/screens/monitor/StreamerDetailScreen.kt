package com.bililive.mobile.ui.screens.monitor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.RecentRecordClipItem
import com.bililive.mobile.data.RecordHistoryItem
import com.bililive.mobile.data.RecorderSummary
import com.bililive.mobile.data.StreamerDetailPayload
import com.bililive.mobile.data.StreamerSessionCard
import com.bililive.mobile.ui.components.DanmakuHeatmapBar
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.LoadingCenter
import com.bililive.mobile.ui.components.PlatformPill
import com.bililive.mobile.ui.components.StatMetricCard
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.util.Calendar

@Composable
fun StreamerDetailScreen(
    recorderId: String,
    owner: String,
    platform: String,
    roomId: String,
    onBack: () -> Unit,
    onWatchLive: (RecorderSummary) -> Unit,
    onOpenHistory: (roomId: String, platform: String, owner: String, liveId: String?) -> Unit,
    onPlayVideo: (videoId: String, title: String, danmaId: String?) -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<StreamerDetailPayload?>(null) }
    var recentClips by remember { mutableStateOf<List<RecentRecordClipItem>>(emptyList()) }
    var calendarDates by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var mergeSession by remember { mutableStateOf<StreamerSessionCard?>(null) }

    val nowCal = remember { Calendar.getInstance() }
    var calYear by remember { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var calMonth by remember { mutableIntStateOf(nowCal.get(Calendar.MONTH)) }

    suspend fun loadDetail() {
        runCatching { BiliLiveApi.getStreamerDetail(recorderId, page = 1, pageSize = 20) }
            .onSuccess { payload ->
                detail = payload
                val info = payload.recorderInfo
                val rid = info.channelId.ifBlank { roomId }
                val plat = info.providerId.ifBlank { platform }
                if (rid.isNotBlank() && plat.isNotBlank()) {
                    runCatching { BiliLiveApi.getRecentClips(rid, plat) }.onSuccess { recentClips = it }
                }
            }
            .onFailure { onToast(it.message ?: "加载主播详情失败") }
        loading = false
    }

    suspend fun loadCalendar(y: Int, m: Int) {
        val start = Calendar.getInstance().apply {
            set(y, m, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = Calendar.getInstance().apply {
            set(y, m, start.getActualMaximum(Calendar.DAY_OF_MONTH), 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        runCatching {
            BiliLiveApi.getRecorderCalendar(recorderId, start.timeInMillis, end.timeInMillis)
        }.onSuccess { timestamps ->
            val days = timestamps.map { ts ->
                Calendar.getInstance().apply { timeInMillis = ts }.get(Calendar.DAY_OF_MONTH)
            }.toSet()
            calendarDates = days
        }
    }

    LaunchedEffect(recorderId) {
        loadDetail()
        loadCalendar(calYear, calMonth)
        while (true) {
            delay(4000L)
            runCatching { BiliLiveApi.getRecorderInfo(recorderId) }.onSuccess { updatedInfo ->
                detail = detail?.copy(recorderInfo = updatedInfo)
            }
        }
    }

    LaunchedEffect(calYear, calMonth) {
        loadCalendar(calYear, calMonth)
    }

    val rec = detail?.recorderInfo
    val summary = detail?.summary

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = rec?.displayName?.ifBlank { owner } ?: owner.ifBlank { "主播详情" },
                subtitle = "${StatusColors.platformLabel(rec?.providerId ?: platform)} · ${rec?.channelId ?: roomId}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { scope.launch { loadDetail() } }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MiuixTheme.colorScheme.primary)
                    }
                },
            )
        },
    ) { innerPadding ->
        if (loading && detail == null) {
            Box(Modifier.padding(innerPadding).fillMaxSize()) {
                LoadingCenter("加载主播详情...")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = 24.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Hero & Active recording card
                item(key = "hero") {
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec?.displayTitle ?: "主播状态概览",
                                    style = MiuixTheme.textStyles.headline2,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PlatformPill(rec?.providerId ?: platform)
                                    StatusPill(
                                        text = when {
                                            rec?.isRecording == true -> "录制中 ${rec.recordHandle?.progress ?: ""}"
                                            rec?.isLiving == true -> "直播中"
                                            else -> "未开播"
                                        },
                                        color = if (rec?.isRecording == true) StatusColors.LiveRed else StatusColors.RecordingGreen,
                                        showDot = rec?.isLiving == true,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (rec != null) {
                                TextButton(
                                    text = if (rec.isRecording) "停录" else "开录",
                                    onClick = {
                                        scope.launch {
                                            runCatching {
                                                if (rec.isRecording) BiliLiveApi.stopRecord(rec.id)
                                                else BiliLiveApi.startRecord(rec.id)
                                                loadDetail()
                                                onToast("操作成功")
                                            }.onFailure { onToast(it.message ?: "操作失败") }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.textButtonColorsPrimary(),
                                )
                                if (rec.isLiving) {
                                    TextButton(
                                        text = "实时看播",
                                        onClick = { onWatchLive(rec) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            TextButton(
                                text = "全部历史",
                                onClick = {
                                    onOpenHistory(
                                        rec?.channelId?.ifBlank { roomId } ?: roomId,
                                        rec?.providerId?.ifBlank { platform } ?: platform,
                                        rec?.displayName ?: owner,
                                        null,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 4 Overview KPI cards
                if (summary != null) {
                    item(key = "stats") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatMetricCard(
                                    label = "总场次",
                                    value = "${summary.sessionCount}",
                                    subtitle = "共 ${summary.clipCount} 个片段",
                                    modifier = Modifier.weight(1f),
                                )
                                StatMetricCard(
                                    label = "总录制时长",
                                    value = Formatters.durationHoursMinutes(summary.totalDuration),
                                    subtitle = "最近 ${Formatters.dateTime(summary.lastRecordTime)}",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                StatMetricCard(
                                    label = "总弹幕数",
                                    value = "${summary.totalDanmaNum}",
                                    accentColor = StatusColors.InfoBlue,
                                    modifier = Modifier.weight(1f),
                                )
                                StatMetricCard(
                                    label = "互动人数",
                                    value = "${summary.totalInteractNum}",
                                    accentColor = StatusColors.RecordingGreen,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // 4 Sub-tabs
                item(key = "tabs") {
                    TabRow(
                        tabs = listOf("最近场次", "录制日历", "最近片段", "录制时间线"),
                        selectedTabIndex = selectedTab,
                        onTabSelected = { selectedTab = it },
                    )
                }

                when (selectedTab) {
                    0 -> {
                        val sessions = detail?.data.orEmpty()
                        if (sessions.isEmpty()) {
                            item { EmptyPlaceholderCard("暂无场次记录", "开播录制后将自动归档场次与弹幕统计") }
                        } else {
                            items(sessions, key = { it.liveId.ifBlank { "${it.recordStartTime}" } }) { session ->
                                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = session.title.ifBlank { "无标题场次" },
                                        style = MiuixTheme.textStyles.headline2,
                                        maxLines = 2,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${Formatters.dateTime(session.recordStartTime)} · 时长 ${Formatters.durationHoursMinutes(session.duration)} · ${session.clipCount} 片段 · ${session.danmaNum} 弹幕",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    if (session.records.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        DanmakuHeatmapBar(
                                            buckets = session.records.map { it.danma_num ?: 0L },
                                            modifier = Modifier.fillMaxWidth().height(28.dp),
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            text = "查看片段",
                                            onClick = {
                                                onOpenHistory(
                                                    rec?.channelId ?: roomId,
                                                    rec?.providerId ?: platform,
                                                    rec?.displayName ?: owner,
                                                    session.liveId.ifBlank { null },
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (session.clipCount >= 2 || session.records.size >= 2) {
                                            TextButton(
                                                text = "同场快捷合并",
                                                onClick = { mergeSession = session },
                                                modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.textButtonColorsPrimary(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        item(key = "calendar") {
                            Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(text = "上月", onClick = {
                                        if (calMonth == 0) { calYear--; calMonth = 11 } else calMonth--
                                    })
                                    Text("${calYear}年 ${calMonth + 1}月", style = MiuixTheme.textStyles.headline2)
                                    TextButton(text = "下月", onClick = {
                                        if (calMonth == 11) { calYear++; calMonth = 0 } else calMonth++
                                    })
                                }
                                Spacer(Modifier.height(10.dp))
                                val daysInMonth = Calendar.getInstance().apply { set(calYear, calMonth, 1) }
                                    .getActualMaximum(Calendar.DAY_OF_MONTH)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (1..daysInMonth).chunked(7).forEach { week ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            week.forEach { day ->
                                                val hasRec = calendarDates.contains(day)
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(1f)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (hasRec) MiuixTheme.colorScheme.primary
                                                            else MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                                        )
                                                        .clickable(enabled = hasRec) {
                                                            onOpenHistory(
                                                                rec?.channelId ?: roomId,
                                                                rec?.providerId ?: platform,
                                                                rec?.displayName ?: owner,
                                                                null,
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = "$day",
                                                        color = if (hasRec) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                                                        fontSize = 13.sp,
                                                        fontWeight = if (hasRec) FontWeight.Bold else FontWeight.Normal,
                                                    )
                                                }
                                            }
                                            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (recentClips.isEmpty()) {
                            item { EmptyPlaceholderCard("暂无最近录制片段", "仅展示服务器硬盘中仍存在的可播放录制文件") }
                        } else {
                            items(recentClips, key = { it.id }) { clip ->
                                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(clip.title.ifBlank { clip.videoFilePath.substringAfterLast('/') }, style = MiuixTheme.textStyles.headline2)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${Formatters.dateTime(clip.recordStartTime)} · ${Formatters.fileSize(clip.videoFileSize)}",
                                        style = MiuixTheme.textStyles.footnote1,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(
                                        text = "播放片段",
                                        onClick = { onPlayVideo(clip.videoFileId, clip.title, clip.danmaFileId) },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.textButtonColorsPrimary(),
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        item {
                            Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Text("实时监控与录制状态", style = MiuixTheme.textStyles.headline2)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "房间号：${rec?.channelId ?: roomId}\n录制引擎：${rec?.recorderType ?: "auto"}\n流线路：${rec?.usedSource?.ifBlank { "默认" } ?: "默认"} · ${rec?.usedStream?.ifBlank { "默认" } ?: "默认"}\n清晰度：${rec?.quality ?: "highest"}\n自动监听：${if (rec?.disableAutoCheck == true) "已暂停" else "运行中"}",
                                    style = MiuixTheme.textStyles.body2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Session Merge Dialog (同场直播快捷合并)
    mergeSession?.let { session ->
        var mergeXml by remember { mutableStateOf(true) }
        var busy by remember { mutableStateOf(false) }
        WindowDialog(
            show = true,
            title = "同场直播快捷合并",
            summary = "合并本场次 ${session.records.size} 个分段视频文件",
            onDismissRequest = { mergeSession = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable { mergeXml = !mergeXml },
                ) {
                    Checkbox(state = ToggleableState(mergeXml), onClick = { mergeXml = !mergeXml })
                    Text("同步合并对应 XML 弹幕文件", style = MiuixTheme.textStyles.body2)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "取消", onClick = { mergeSession = null }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = if (busy) "提交中..." else "提交合并任务",
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                val paths = session.records.map { it.video_file }.filter { it.isNotBlank() }
                                runCatching {
                                    val check = BiliLiveApi.checkMergeVideos(paths)
                                    if (check.errors.isNotEmpty()) {
                                        onToast("合并校验失败：${check.errors.first()}")
                                    } else {
                                        BiliLiveApi.submitMergeVideo(
                                            buildJsonObject {
                                                put("inputVideos", buildJsonArray { paths.forEach { add(JsonPrimitive(it)) } })
                                                put("options", buildJsonObject {
                                                    put("saveOriginPath", true)
                                                    put("keepFirstVideoMeta", true)
                                                })
                                            },
                                        )
                                        onToast("合并任务已加入任务队列")
                                        mergeSession = null
                                    }
                                }.onFailure { onToast(it.message ?: "提交合并失败") }
                                busy = false
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }
}

@Composable
fun LiveHistoryScreen(
    roomId: String,
    platform: String,
    owner: String,
    liveId: String? = null,
    onBack: () -> Unit,
    onPlayVideo: (videoId: String, title: String, danmaId: String?) -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var records by remember { mutableStateOf<List<RecordHistoryItem>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var page by remember { mutableIntStateOf(1) }
    var loading by remember { mutableStateOf(true) }

    suspend fun load(p: Int) {
        loading = true
        runCatching {
            BiliLiveApi.getRecordHistoryList(roomId = roomId, platform = platform, liveId = liveId, page = p, pageSize = 20)
        }.onSuccess { (list, pag) ->
            records = list
            total = pag.total
            page = p
        }.onFailure { onToast(it.message ?: "加载录制历史失败") }
        loading = false
    }

    LaunchedEffect(roomId, platform, liveId) {
        load(1)
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "${owner.ifBlank { roomId }} · 录制历史",
                subtitle = "共 $total 条记录 · 第 $page 页",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { scope.launch { load(page) } }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MiuixTheme.colorScheme.primary)
                    }
                },
            )
        },
    ) { innerPadding ->
        if (loading && records.isEmpty()) {
            Box(Modifier.padding(innerPadding).fillMaxSize()) { LoadingCenter("加载录制记录...") }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = 24.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (records.isEmpty()) {
                    item { EmptyPlaceholderCard("暂无录制记录", "当前条件下没有找到直播录像记录", Icons.Rounded.History) }
                }
                items(records, key = { it.id }) { item ->
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = item.title.ifBlank { item.video_file.substringAfterLast('/') },
                            style = MiuixTheme.textStyles.headline2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "开始 ${Formatters.fullDateTime(item.record_start_time)} · 时长 ${Formatters.durationSeconds(item.video_duration)}",
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("弹幕 ${item.danma_num ?: 0}", StatusColors.InfoBlue)
                            StatusPill("互动 ${item.interact_num ?: 0}", StatusColors.RecordingGreen)
                            if (item.danma_density != null) {
                                StatusPill(String.format("%.2f 条/秒", item.danma_density), MiuixTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(
                                text = "播放预览",
                                onClick = {
                                    scope.launch {
                                        runCatching { BiliLiveApi.getRecordHistoryFile(item.id) }
                                            .onSuccess { info ->
                                                onPlayVideo(info.videoFileId, item.title, info.danmaFileId)
                                            }.onFailure { onToast(it.message ?: "视频文件不存在或无法预览") }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                            TextButton(
                                text = "删除记录",
                                onClick = {
                                    scope.launch {
                                        runCatching {
                                            BiliLiveApi.deleteRecordHistory(item.id)
                                            load(page)
                                            onToast("已删除记录")
                                        }.onFailure { onToast(it.message ?: "删除失败") }
                                    }
                                },
                                modifier = Modifier.weight(0.7f),
                                colors = ButtonDefaults.textButtonColors(
                                    color = StatusColors.ErrorRed.copy(alpha = 0.14f),
                                    textColor = StatusColors.ErrorRed,
                                ),
                            )
                        }
                    }
                }
                if (total > 20) {
                    item(key = "pagination") {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton(
                                text = "上一页",
                                enabled = page > 1,
                                onClick = { scope.launch { load(page - 1) } },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                text = "下一页",
                                enabled = page * 20 < total,
                                onClick = { scope.launch { load(page + 1) } },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.textButtonColorsPrimary(),
                            )
                        }
                    }
                }
            }
        }
    }
}
