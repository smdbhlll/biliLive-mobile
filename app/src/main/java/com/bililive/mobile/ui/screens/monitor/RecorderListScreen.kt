package com.bililive.mobile.ui.screens.monitor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.RecorderSummary
import com.bililive.mobile.ui.components.CompactCollapsibleTopBar
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.PlatformPill
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun RecorderListScreen(
    contentBottomPadding: PaddingValues,
    onOpenMonitorRoom: () -> Unit,
    onWatchLive: (RecorderSummary) -> Unit,
    onOpenStreamerDetail: (RecorderSummary) -> Unit,
    onOpenHistory: (RecorderSummary) -> Unit,
    onOpenWebhookRoom: (String) -> Unit,
    onToast: (String) -> Unit,
    previewRooms: List<RecorderSummary>? = null,
    previewForcedCollapse: Float? = null,
) {
    val scope = rememberCoroutineScope()
    var rooms by remember { mutableStateOf(previewRooms ?: emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPlatform by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf("") }
    var sortField by remember { mutableStateOf("living") }
    var loading by remember { mutableStateOf(previewRooms == null) }

    var showAddDialog by remember { mutableStateOf(false) }
    var editingRoomId by remember { mutableStateOf<String?>(null) }
    var showBatchAddDialog by remember { mutableStateOf(false) }
    var showBatchOperateDialog by remember { mutableStateOf(false) }
    var actionSheetRoom by remember { mutableStateOf<RecorderSummary?>(null) }
    var deleteConfirmRoom by remember { mutableStateOf<RecorderSummary?>(null) }

    suspend fun loadRooms(silent: Boolean = false) {
        if (previewRooms != null) return
        if (!silent) loading = true
        runCatching {
            BiliLiveApi.getRecorderList(
                platform = selectedPlatform,
                status = selectedStatus,
                name = searchQuery,
                page = 1,
                pageSize = 100,
                sortField = sortField,
                sortDirection = "desc",
            )
        }.onSuccess { payload ->
            rooms = payload.data
        }.onFailure { err ->
            if (!silent) onToast(err.message ?: "获取直播间列表失败")
        }
        loading = false
    }

    LaunchedEffect(selectedPlatform, selectedStatus, searchQuery, sortField) {
        if (previewRooms != null) return@LaunchedEffect
        loadRooms(silent = false)
        while (true) {
            delay(2500L)
            loadRooms(silent = true)
        }
    }

    val recordingCount = rooms.count { it.isRecording }
    val livingCount = rooms.count { it.isLiving }
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            CompactCollapsibleTopBar(
                title = "直播监看",
                subtitle = "录制中 $recordingCount · 直播中 $livingCount · 共 ${rooms.size} 间",
                listState = listState,
                forcedCollapseFraction = previewForcedCollapse,
                actions = {
                    IconButton(onClick = onOpenMonitorRoom, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = "多画面监控室",
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = { showBatchOperateDialog = true }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = "批量操作",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(
                        onClick = {
                            editingRoomId = null
                            showAddDialog = true
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "添加直播间",
                            tint = MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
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
            // Quick hero banner for Monitor Room & Batch tools
            item(key = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.primary),
                        insideMargin = PaddingValues(14.dp),
                        onClick = onOpenMonitorRoom,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GridView,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = "进入监控室",
                                    color = MiuixTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    text = "多画面 + 实时弹幕墙",
                                    color = MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        insideMargin = PaddingValues(14.dp),
                        onClick = { showBatchAddDialog = true },
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = "批量添加",
                                    color = MiuixTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                )
                                Text(
                                    text = "最多20条链接解析",
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }

            // Search + Refresh row
            item(key = "search_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "搜索主播备注或房间号",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(start = 12.dp).size(18.dp),
                            )
                        },
                        modifier = Modifier.weight(1f),
                    )
                    Card(
                        insideMargin = PaddingValues(12.dp),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    BiliLiveApi.refreshLiveInfo(rooms.map { it.id }, forceRequest = true)
                                    loadRooms(silent = false)
                                    onToast("已强制刷新直播间状态")
                                }.onFailure { onToast(it.message ?: "刷新失败") }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "刷新",
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            // Platform & Status filter strips
            item(key = "filters") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChipStrip(
                        options = listOf(
                            "" to "全部平台",
                            "Bilibili" to "B站",
                            "DouYu" to "斗鱼",
                            "HuYa" to "虎牙",
                            "DouYin" to "抖音",
                            "XHS" to "小红书",
                            "TikTok" to "TikTok",
                        ),
                        selectedKey = selectedPlatform,
                        onSelect = { selectedPlatform = it },
                    )
                    FilterChipStrip(
                        options = listOf(
                            "" to "全部状态",
                            "recording" to "录制中",
                            "idle" to "空闲",
                            "check-error" to "异常",
                            "title-blocked" to "标题屏蔽",
                        ),
                        selectedKey = selectedStatus,
                        onSelect = { selectedStatus = it },
                    )
                }
            }

            if (rooms.isEmpty() && !loading) {
                item(key = "empty") {
                    EmptyPlaceholderCard(
                        title = "暂无监控直播间",
                        subtitle = "点击右上角 + 添加直播间链接，或批量导入主播列表",
                        icon = Icons.Rounded.LiveTv,
                        actionLabel = "添加直播间",
                        onAction = {
                            editingRoomId = null
                            showAddDialog = true
                        },
                    )
                }
            }

            items(rooms, key = { it.id }) { room ->
                RecorderRoomCard(
                    room = room,
                    onCardClick = { onOpenStreamerDetail(room) },
                    onWatchLive = { onWatchLive(room) },
                    onToggleRecord = {
                        scope.launch {
                            runCatching {
                                if (room.isRecording) {
                                    BiliLiveApi.stopRecord(room.id)
                                    onToast("已停止录制：${room.displayName}")
                                } else {
                                    BiliLiveApi.startRecord(room.id)
                                    onToast("已开始录制：${room.displayName}")
                                }
                                loadRooms(silent = true)
                            }.onFailure { onToast(it.message ?: "操作失败") }
                        }
                    },
                    onCutRecord = {
                        scope.launch {
                            runCatching {
                                BiliLiveApi.cutRecord(room.id)
                                onToast("已触发手动分段")
                            }.onFailure { onToast(it.message ?: "分段失败（仅支持录播姬/mesio引擎）") }
                        }
                    },
                    onOpenHistory = { onOpenHistory(room) },
                    onMore = { actionSheetRoom = room },
                )
            }
        }
    }

    // Per-room Action Sheet Dialog
    actionSheetRoom?.let { room ->
        WindowDialog(
            show = true,
            title = room.displayName,
            summary = "${StatusColors.platformLabel(room.providerId)} · 房间 ${room.channelId}",
            onDismissRequest = { actionSheetRoom = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    text = if (room.disableAutoCheck) "开启自动监听" else "暂停自动监听",
                    onClick = {
                        actionSheetRoom = null
                        scope.launch {
                            runCatching {
                                BiliLiveApi.updateRecorder(
                                    room.id,
                                    buildJsonObject { put("disableAutoCheck", !room.disableAutoCheck) },
                                )
                                loadRooms(silent = true)
                                onToast(if (room.disableAutoCheck) "已开启自动监听" else "已暂停自动监听")
                            }.onFailure { onToast(it.message ?: "更新失败") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = "直播间完整配置",
                    onClick = {
                        actionSheetRoom = null
                        editingRoomId = room.id
                        showAddDialog = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = "跳转 Webhook 独立房间规则",
                    onClick = {
                        actionSheetRoom = null
                        onOpenWebhookRoom(room.channelId)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    text = "删除直播间",
                    onClick = {
                        actionSheetRoom = null
                        deleteConfirmRoom = room
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(
                        color = StatusColors.ErrorRed.copy(alpha = 0.12f),
                        textColor = StatusColors.ErrorRed,
                    ),
                )
            }
        }
    }

    // Delete confirm dialog
    deleteConfirmRoom?.let { room ->
        var removeHistory by remember { mutableStateOf(false) }
        WindowDialog(
            show = true,
            title = "删除直播间",
            summary = "确定移除 ${room.displayName} (${room.channelId}) 吗？",
            onDismissRequest = { deleteConfirmRoom = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable { removeHistory = !removeHistory },
                ) {
                    Checkbox(state = ToggleableState(removeHistory), onClick = { removeHistory = !removeHistory })
                    Text(text = "同时删除该主播的录制历史记录", style = MiuixTheme.textStyles.body2)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        text = "取消",
                        onClick = { deleteConfirmRoom = null },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "确认删除",
                        onClick = {
                            deleteConfirmRoom = null
                            scope.launch {
                                runCatching {
                                    BiliLiveApi.removeRecorder(room.id, removeHistory)
                                    loadRooms(silent = true)
                                    onToast("已删除 ${room.displayName}")
                                }.onFailure { onToast(it.message ?: "删除失败") }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColors(
                            color = StatusColors.ErrorRed,
                            textColor = Color.White,
                        ),
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditRecorderDialog(
            editingId = editingRoomId,
            onDismiss = { showAddDialog = false },
            onSaved = {
                showAddDialog = false
                scope.launch { loadRooms(silent = false) }
                onToast(if (editingRoomId == null) "直播间已添加" else "配置已保存")
            },
            onToast = onToast,
        )
    }

    if (showBatchAddDialog) {
        BatchAddRecorderDialog(
            onDismiss = { showBatchAddDialog = false },
            onFinished = {
                showBatchAddDialog = false
                scope.launch { loadRooms(silent = false) }
            },
            onToast = onToast,
        )
    }

    if (showBatchOperateDialog) {
        BatchOperateRecordersDialog(
            rooms = rooms,
            onDismiss = { showBatchOperateDialog = false },
            onDone = {
                showBatchOperateDialog = false
                scope.launch { loadRooms(silent = false) }
            },
            onToast = onToast,
        )
    }
}

@Composable
fun RecorderRoomCard(
    room: RecorderSummary,
    onCardClick: () -> Unit,
    onWatchLive: () -> Unit,
    onToggleRecord: () -> Unit,
    onCutRecord: () -> Unit,
    onOpenHistory: () -> Unit,
    onMore: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(14.dp),
        onClick = onCardClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Avatar / Cover thumbnail
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiuixTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                val imgUrl = room.displayAvatar.ifBlank { room.displayCover }
                if (imgUrl.isNotBlank()) {
                    AsyncImage(
                        model = RustCore.coverUrl(imgUrl),
                        contentDescription = room.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = room.displayName.take(1),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
                if (room.isRecording) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(3.dp)
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(StatusColors.LiveRed),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = room.displayName,
                        style = MiuixTheme.textStyles.headline2,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    PlatformPill(room.providerId)
                }
                Text(
                    text = room.displayTitle,
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    when {
                        room.isRecording -> StatusPill(
                            text = "录制中 ${room.recordHandle?.progress ?: ""}".trim(),
                            color = StatusColors.LiveRed,
                            showDot = true,
                        )
                        room.isLiving -> StatusPill(
                            text = "直播中",
                            color = StatusColors.RecordingGreen,
                            showDot = true,
                        )
                        room.state == "check-error" -> StatusPill(
                            text = "检测异常",
                            color = StatusColors.WarningAmber,
                        )
                        room.state == "title-blocked" -> StatusPill(
                            text = "标题屏蔽",
                            color = StatusColors.WarningAmber,
                        )
                        else -> StatusPill(
                            text = "未开播",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    if (room.disableAutoCheck) {
                        StatusPill(text = "手动", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    } else if (room.sendToWebhook) {
                        StatusPill(text = "Webhook", color = MiuixTheme.colorScheme.primary)
                    }
                }
            }

            IconButton(onClick = onMore) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "更多",
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }

        if (room.usedSource.isNotBlank() || room.usedStream.isNotBlank() || room.recordTime != null) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = listOf(room.usedSource, room.usedStream, "房间 ${room.channelId}")
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (room.recordTime != null) {
                    Text(
                        text = Formatters.dateTime(room.recordTime),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                text = if (room.isRecording) "停录" else "开录",
                onClick = onToggleRecord,
                modifier = Modifier.weight(1f),
                colors = if (room.isRecording) {
                    ButtonDefaults.textButtonColors(
                        color = StatusColors.ErrorRed.copy(alpha = 0.14f),
                        textColor = StatusColors.ErrorRed,
                    )
                } else {
                    ButtonDefaults.textButtonColorsPrimary()
                },
            )
            if (room.isRecording) {
                TextButton(
                    text = "分段",
                    onClick = onCutRecord,
                    modifier = Modifier.weight(0.85f),
                )
            }
            if (room.isLiving) {
                TextButton(
                    text = "看播",
                    onClick = onWatchLive,
                    modifier = Modifier.weight(0.85f),
                )
            }
            TextButton(
                text = "历史",
                onClick = onOpenHistory,
                modifier = Modifier.weight(0.85f),
            )
        }
    }
}

@Composable
private fun AddEditRecorderDialog(
    editingId: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("") }
    var providerId by remember { mutableStateOf("Bilibili") }
    var channelId by remember { mutableStateOf("") }
    var remarks by remember { mutableStateOf("") }
    var quality by remember { mutableStateOf("highest") }
    var recorderType by remember { mutableStateOf("auto") }
    var segment by remember { mutableStateOf("0") }
    var titleKeywords by remember { mutableStateOf("") }
    var disableAutoCheck by remember { mutableStateOf(false) }
    var sendToWebhook by remember { mutableStateOf(true) }
    var saveGiftDanma by remember { mutableStateOf(true) }
    var saveSCDanma by remember { mutableStateOf(true) }
    var onlyAudio by remember { mutableStateOf(false) }
    var rawLoaded by remember { mutableStateOf<JsonObject?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(editingId) {
        if (editingId != null) {
            runCatching { BiliLiveApi.getRecorderRaw(editingId) }.onSuccess { obj ->
                rawLoaded = obj
                providerId = obj["providerId"]?.jsonPrimitive?.contentOrNull ?: "Bilibili"
                channelId = obj["channelId"]?.jsonPrimitive?.contentOrNull ?: ""
                remarks = obj["remarks"]?.jsonPrimitive?.contentOrNull ?: ""
                quality = obj["quality"]?.jsonPrimitive?.contentOrNull ?: "highest"
                recorderType = obj["recorderType"]?.jsonPrimitive?.contentOrNull ?: "auto"
                segment = obj["segment"]?.jsonPrimitive?.contentOrNull ?: "0"
                titleKeywords = obj["titleKeywords"]?.jsonPrimitive?.contentOrNull ?: ""
                disableAutoCheck = obj["disableAutoCheck"]?.jsonPrimitive?.booleanOrNull ?: false
                sendToWebhook = obj["sendToWebhook"]?.jsonPrimitive?.booleanOrNull ?: true
                saveGiftDanma = obj["saveGiftDanma"]?.jsonPrimitive?.booleanOrNull ?: true
                saveSCDanma = obj["saveSCDanma"]?.jsonPrimitive?.booleanOrNull ?: true
                onlyAudio = obj["onlyAudio"]?.jsonPrimitive?.booleanOrNull ?: false
            }
        }
    }

    WindowDialog(
        show = true,
        title = if (editingId == null) "添加直播间" else "编辑直播间配置",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (editingId == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = "直播间 URL（自动解析）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "解析",
                        onClick = {
                            scope.launch {
                                busy = true
                                runCatching { BiliLiveApi.resolveRecorder(urlInput.trim()) }
                                    .onSuccess { obj ->
                                        rawLoaded = obj
                                        providerId = obj["providerId"]?.jsonPrimitive?.contentOrNull ?: providerId
                                        channelId = obj["channelId"]?.jsonPrimitive?.contentOrNull ?: channelId
                                        remarks = obj["remarks"]?.jsonPrimitive?.contentOrNull ?: remarks
                                        onToast("解析成功：${remarks.ifBlank { channelId }}")
                                    }.onFailure { onToast(it.message ?: "解析链接失败") }
                                busy = false
                            }
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }

            FilterChipStrip(
                options = listOf(
                    "Bilibili" to "B站",
                    "DouYu" to "斗鱼",
                    "HuYa" to "虎牙",
                    "DouYin" to "抖音",
                    "XHS" to "小红书",
                    "TikTok" to "TikTok",
                ),
                selectedKey = providerId,
                onSelect = { providerId = it },
            )

            TextField(value = channelId, onValueChange = { channelId = it }, label = "房间号 (channelId)", singleLine = true)
            TextField(value = remarks, onValueChange = { remarks = it }, label = "主播备注名", singleLine = true)
            TextField(value = quality, onValueChange = { quality = it }, label = "清晰度 (如 highest / 10000)", singleLine = true)
            TextField(value = recorderType, onValueChange = { recorderType = it }, label = "录制引擎 (auto / ffmpeg / mesio / bililive)", singleLine = true)
            TextField(value = segment, onValueChange = { segment = it }, label = "分段时长（分钟，0=不分段）", singleLine = true)
            TextField(value = titleKeywords, onValueChange = { titleKeywords = it }, label = "标题屏蔽关键词（逗号分隔）", singleLine = true)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("自动监听开播", style = MiuixTheme.textStyles.body2)
                Switch(checked = !disableAutoCheck, onCheckedChange = { disableAutoCheck = !it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("录制完成后发送到 Webhook", style = MiuixTheme.textStyles.body2)
                Switch(checked = sendToWebhook, onCheckedChange = { sendToWebhook = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("录制礼物与 SC 弹幕", style = MiuixTheme.textStyles.body2)
                Switch(checked = saveGiftDanma && saveSCDanma, onCheckedChange = {
                    saveGiftDanma = it
                    saveSCDanma = it
                })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("仅录制音频", style = MiuixTheme.textStyles.body2)
                Switch(checked = onlyAudio, onCheckedChange = { onlyAudio = it })
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                TextButton(
                    text = if (busy) "保存中..." else "保存",
                    enabled = !busy && channelId.isNotBlank(),
                    onClick = {
                        scope.launch {
                            busy = true
                            val base = rawLoaded?.toMutableMap() ?: mutableMapOf()
                            base["providerId"] = JsonPrimitive(providerId)
                            base["channelId"] = JsonPrimitive(channelId.trim())
                            base["remarks"] = JsonPrimitive(remarks.trim())
                            base["quality"] = JsonPrimitive(quality.trim().ifBlank { "highest" })
                            base["recorderType"] = JsonPrimitive(recorderType.trim().ifBlank { "auto" })
                            base["segment"] = JsonPrimitive(segment.toIntOrNull() ?: 0)
                            base["titleKeywords"] = JsonPrimitive(titleKeywords)
                            base["disableAutoCheck"] = JsonPrimitive(disableAutoCheck)
                            base["sendToWebhook"] = JsonPrimitive(sendToWebhook)
                            base["saveGiftDanma"] = JsonPrimitive(saveGiftDanma)
                            base["saveSCDanma"] = JsonPrimitive(saveSCDanma)
                            base["onlyAudio"] = JsonPrimitive(onlyAudio)
                            base.remove("id")
                            val payload = JsonObject(base)
                            runCatching {
                                if (editingId == null) BiliLiveApi.addRecorder(payload)
                                else BiliLiveApi.updateRecorder(editingId, payload)
                                onSaved()
                            }.onFailure { onToast(it.message ?: "保存失败") }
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

@Composable
private fun BatchAddRecorderDialog(
    onDismiss: () -> Unit,
    onFinished: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var urlsText by remember { mutableStateOf("") }
    var autoRecord by remember { mutableStateOf(true) }
    var sendWebhook by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }

    WindowDialog(
        show = true,
        title = "批量添加直播间",
        summary = "每行一个直播间链接，最多 20 条",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TextField(
                value = urlsText,
                onValueChange = { urlsText = it },
                label = "粘贴多行直播间链接...",
                useLabelAsPlaceholder = true,
                maxLines = 6,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("默认开启自动监听", style = MiuixTheme.textStyles.body2)
                Switch(checked = autoRecord, onCheckedChange = { autoRecord = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("默认发送到 Webhook", style = MiuixTheme.textStyles.body2)
                Switch(checked = sendWebhook, onCheckedChange = { sendWebhook = it })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.weight(1f))
                TextButton(
                    text = if (busy) "解析导入中..." else "解析并导入",
                    enabled = !busy && urlsText.isNotBlank(),
                    onClick = {
                        scope.launch {
                            busy = true
                            val urls = urlsText.lines().map { it.trim() }.filter { it.isNotBlank() }.take(20)
                            runCatching {
                                val res = BiliLiveApi.batchResolveChannels(urls)
                                var added = 0
                                for (item in res.results) {
                                    val ch = item.data ?: continue
                                    runCatching {
                                        BiliLiveApi.addRecorder(
                                            buildJsonObject {
                                                put("providerId", ch.providerId)
                                                put("channelId", ch.channelId)
                                                put("remarks", ch.owner)
                                                put("disableAutoCheck", !autoRecord)
                                                put("sendToWebhook", sendWebhook)
                                                put("quality", "highest")
                                            },
                                        )
                                        added++
                                    }
                                }
                                onToast("成功导入 $added / ${urls.size} 个直播间")
                                onFinished()
                            }.onFailure { onToast(it.message ?: "批量解析失败") }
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

@Composable
private fun BatchOperateRecordersDialog(
    rooms: List<RecorderSummary>,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val selectedIds = remember { mutableStateListOf<String>() }

    WindowDialog(
        show = true,
        title = "批量录制控制",
        summary = "已选 ${selectedIds.size} / ${rooms.size} 个直播间",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    text = "全选",
                    onClick = {
                        selectedIds.clear()
                        selectedIds.addAll(rooms.map { it.id })
                    },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "清空",
                    onClick = { selectedIds.clear() },
                    modifier = Modifier.weight(1f),
                )
            }
            LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                items(rooms, key = { it.id }) { room ->
                    val checked = selectedIds.contains(room.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (checked) selectedIds.remove(room.id) else selectedIds.add(room.id)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Checkbox(
                            state = ToggleableState(checked),
                            onClick = {
                                if (checked) selectedIds.remove(room.id) else selectedIds.add(room.id)
                            },
                        )
                        Text(
                            text = room.displayName,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PlatformPill(room.providerId)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    text = "批量停录",
                    enabled = selectedIds.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            runCatching {
                                BiliLiveApi.batchStopRecord(selectedIds.toList())
                                onToast("已批量停止 ${selectedIds.size} 个录制")
                                onDone()
                            }.onFailure { onToast(it.message ?: "操作失败") }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        color = StatusColors.ErrorRed.copy(alpha = 0.14f),
                        textColor = StatusColors.ErrorRed,
                    ),
                )
                TextButton(
                    text = "批量开录",
                    enabled = selectedIds.isNotEmpty(),
                    onClick = {
                        scope.launch {
                            runCatching {
                                BiliLiveApi.batchStartRecord(selectedIds.toList())
                                onToast("已批量开启 ${selectedIds.size} 个录制")
                                onDone()
                            }.onFailure { onToast(it.message ?: "操作失败") }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
