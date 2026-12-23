package com.bililive.mobile.ui.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.DashboardStats
import com.bililive.mobile.data.DiskSpaceInfo
import com.bililive.mobile.data.StuckWebhookPart
import com.bililive.mobile.ui.components.CompactCollapsibleTopBar
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.StatMetricCard
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.util.Locale

@Composable
fun DashboardScreen(
    contentBottomPadding: PaddingValues,
    runningTaskNum: Int,
    serverVersion: String,
    onJumpMonitor: () -> Unit,
    onJumpQueue: () -> Unit,
    onOpenMonitorRoom: () -> Unit,
    onOpenLogs: () -> Unit,
    onToast: (String) -> Unit,
    previewStats: DashboardStats? = null,
    previewDisk: DiskSpaceInfo? = null,
) {
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf(previewStats ?: DashboardStats()) }
    var disk by remember { mutableStateOf(previewDisk ?: DiskSpaceInfo()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    var showDiagnoseDialog by remember { mutableStateOf(false) }
    var diagnoseRoomId by remember { mutableStateOf("") }
    var diagnoseResult by remember { mutableStateOf<String?>(null) }

    var showWebhookFixDialog by remember { mutableStateOf(false) }
    var stuckParts by remember { mutableStateOf<List<StuckWebhookPart>>(emptyList()) }

    suspend fun loadData() {
        if (previewStats != null) return
        runCatching { BiliLiveApi.getStatistics() }.onSuccess { stats = it }
        runCatching { BiliLiveApi.getDiskSpace() }.onSuccess { disk = it }
    }

    LaunchedEffect(Unit) {
        loadData()
        if (previewStats == null) {
            while (true) {
                delay(1000L)
                nowMs = System.currentTimeMillis()
            }
        }
    }

    val uptimeSec = stats.startTime?.let { ((nowMs - it) / 1000.0).coerceAtLeast(0.0) } ?: 0.0
    val diskColor = when {
        disk.usedPercentage >= 98.0 || (disk.total > 0 && disk.free < 5.0) -> StatusColors.ErrorRed
        disk.usedPercentage >= 90.0 -> StatusColors.WarningAmber
        else -> MiuixTheme.colorScheme.primary
    }

    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            CompactCollapsibleTopBar(
                title = "数据看板",
                subtitle = if (serverVersion.isNotBlank()) "服务端 v$serverVersion" else "实时运行监控",
                listState = listState,
                actions = {
                    IconButton(onClick = { scope.launch { loadData(); onToast("已刷新看板数据") } }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 14.dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "kpi_row_1") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricCard(
                        label = "持续运行时长",
                        value = Formatters.durationHoursMinutes(uptimeSec),
                        subtitle = "服务在线运行中",
                        icon = Icons.Rounded.Schedule,
                        accentColor = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    StatMetricCard(
                        label = "近 30 天录制",
                        value = Formatters.durationHoursMinutes(stats.videoTotalDuaration),
                        subtitle = "累计录制总时长",
                        icon = Icons.Rounded.VideoLibrary,
                        accentColor = StatusColors.InfoBlue,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "kpi_row_2") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricCard(
                        label = "监控主播",
                        value = "${stats.recorderNum}",
                        subtitle = "录制中 ${stats.recordingNum} 间",
                        icon = Icons.Rounded.LiveTv,
                        accentColor = if (stats.recordingNum > 0) StatusColors.LiveRed else StatusColors.RecordingGreen,
                        modifier = Modifier.weight(1f),
                        onClick = onJumpMonitor,
                    )
                    StatMetricCard(
                        label = "运行中任务",
                        value = "$runningTaskNum",
                        subtitle = "Rust SSE 实时推送",
                        icon = Icons.Rounded.Queue,
                        accentColor = if (runningTaskNum > 0) StatusColors.WarningAmber else MiuixTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = onJumpQueue,
                    )
                }
            }

            // Disk space card
            item(key = "disk_card") {
                Card(insideMargin = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = diskColor)
                            Text("录制磁盘空间", style = MiuixTheme.textStyles.headline2)
                        }
                        StatusPill(
                            text = String.format(Locale.US, "已用 %.1f%%", disk.usedPercentage),
                            color = diskColor,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = (disk.usedPercentage / 100.0).toFloat().coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = String.format(Locale.US, "可用 %.1f GB", disk.free),
                            style = MiuixTheme.textStyles.footnote1,
                            color = diskColor,
                        )
                        Text(
                            text = String.format(Locale.US, "已用 %.1f GB / 总计 %.1f GB", disk.used, disk.total),
                            style = MiuixTheme.textStyles.footnote1,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
            }

            item(key = "diag_title") {
                SmallTitle(text = "快捷运维与诊断")
            }

            item(key = "diag_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "进入多画面监控室",
                        summary = "九宫格实况画面 + 共享 WebSocket 弹幕",
                        onClick = onOpenMonitorRoom,
                    )
                    ArrowPreference(
                        title = "诊断上传失败原因",
                        summary = "按房间号排查 Webhook / B站上传异常 (whyUploadFailed)",
                        onClick = {
                            diagnoseResult = null
                            showDiagnoseDialog = true
                        },
                    )
                    ArrowPreference(
                        title = "检查卡死的 Webhook 任务",
                        summary = "扫描并手动恢复未触发的录制分片",
                        onClick = {
                            scope.launch {
                                runCatching { BiliLiveApi.testWebhook() }
                                    .onSuccess { list ->
                                        stuckParts = list
                                        showWebhookFixDialog = true
                                    }.onFailure { onToast(it.message ?: "检查失败") }
                            }
                        },
                    )
                    ArrowPreference(
                        title = "实时服务端日志",
                        summary = "Rust SSE 实时日志流与导出",
                        onClick = onOpenLogs,
                    )
                }
            }
        }
    }

    if (showDiagnoseDialog) {
        WindowDialog(
            show = true,
            title = "诊断上传失败原因",
            summary = "输入房间号查询最近一次自动上传排查信息",
            onDismissRequest = { showDiagnoseDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(
                    value = diagnoseRoomId,
                    onValueChange = { diagnoseRoomId = it },
                    label = "直播间房间号 (roomId)",
                    singleLine = true,
                )
                if (diagnoseResult != null) {
                    Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(diagnoseResult!!, style = MiuixTheme.textStyles.body2)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "关闭", onClick = { showDiagnoseDialog = false }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "开始诊断",
                        enabled = diagnoseRoomId.isNotBlank(),
                        onClick = {
                            scope.launch {
                                runCatching { BiliLiveApi.whyUploadFailed(diagnoseRoomId.trim()) }
                                    .onSuccess { res ->
                                        diagnoseResult = if (res.hasError) "发现异常：\n${res.errorInfo}" else "未检测到上传配置异常：${res.errorInfo}"
                                    }.onFailure { diagnoseResult = "诊断请求失败：${it.message}" }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    if (showWebhookFixDialog) {
        WindowDialog(
            show = true,
            title = "Webhook 异常分片检查",
            summary = if (stuckParts.isEmpty()) "所有 Webhook 队列正常，无卡死分片" else "发现 ${stuckParts.size} 个待处理分片",
            onDismissRequest = { showWebhookFixDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stuckParts.take(8).forEach { part ->
                    Text("• ${part.file.ifBlank { part.id }}", style = MiuixTheme.textStyles.footnote1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "关闭", onClick = { showWebhookFixDialog = false }, modifier = Modifier.weight(1f))
                    if (stuckParts.isNotEmpty()) {
                        TextButton(
                            text = "立即触发修复",
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        BiliLiveApi.handleWebhook(stuckParts.map { it.id })
                                        onToast("已重新触发 ${stuckParts.size} 个 Webhook 任务")
                                        showWebhookFixDialog = false
                                    }.onFailure { onToast(it.message ?: "触发失败") }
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
}
