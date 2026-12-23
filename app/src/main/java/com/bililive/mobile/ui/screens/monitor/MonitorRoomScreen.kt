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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.core.RustMonitorTileInput
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.LiveDanmakuMessage
import com.bililive.mobile.data.MonitorRoomItem
import com.bililive.mobile.data.MonitorRoomLayout
import com.bililive.mobile.data.RecorderSummary
import com.bililive.mobile.ui.components.BiliMediaPlayerBox
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.PlatformPill
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun MonitorRoomScreen(
    onBack: () -> Unit,
    onOpenFullPlayer: (RecorderSummary, String) -> Unit,
    onToast: (String) -> Unit,
    previewRooms: List<RecorderSummary>? = null,
) {
    val scope = rememberCoroutineScope()
    var layout by remember {
        mutableStateOf(
            if (previewRooms != null) {
                MonitorRoomLayout(rooms = previewRooms.map { MonitorRoomItem(id = it.id, size = "1x1", muted = true) })
            } else {
                MonitorRoomLayout()
            },
        )
    }
    var allRecorders by remember { mutableStateOf(previewRooms ?: emptyList()) }
    val streamUrls = remember { mutableStateMapOf<String, String>() }
    val danmakuByRoom = remember { mutableStateMapOf<String, List<LiveDanmakuMessage>>() }
    var columnsMode by remember { mutableIntStateOf(1) } // 0=1col, 1=2col, 2=3col
    var showManageDialog by remember { mutableStateOf(false) }
    var showDanmaku by remember { mutableStateOf(true) }
    var wsConnected by remember { mutableStateOf(false) }
    var wsStreamId by remember { mutableLongStateOf(-1L) }

    val recorderMap = remember(allRecorders) { allRecorders.associateBy { it.id } }

    // Rust 3x3 grid validation & available resize calculation
    val gridPack = remember(layout.rooms) {
        RustCore.packMonitorGrid(
            layout.rooms.map {
                RustMonitorTileInput(it.id, it.size, it.muted, it.volume)
            },
        )
    }

    fun persistLayout(next: MonitorRoomLayout) {
        layout = next
        if (previewRooms != null) return
        scope.launch {
            runCatching { BiliLiveApi.saveMonitorRoomLayout(next) }
                .onFailure { onToast(it.message ?: "保存监控室布局失败") }
        }
    }

    fun resolveRoomStream(roomId: String) {
        if (previewRooms != null) return
        scope.launch {
            runCatching {
                val url = BiliLiveApi.getRecorderStream(roomId)
                if (!url.isNullOrBlank()) {
                    streamUrls[roomId] = url
                } else {
                    val rec = recorderMap[roomId]
                    if (rec?.providerId.equals("Bilibili", true)) {
                        streamUrls[roomId] = RustCore.biliHlsUrl(roomId)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (previewRooms != null) return@LaunchedEffect
        runCatching { BiliLiveApi.getRecorderList(page = 1, pageSize = 100) }.onSuccess {
            allRecorders = it.data
        }
        runCatching { BiliLiveApi.getMonitorRoomLayout() }.onSuccess { loaded ->
            if (loaded != null) {
                layout = loaded
                loaded.rooms.forEach { resolveRoomStream(it.id) }
            }
        }
    }

    // Shared Rust WebSocket `/recorder/ws/monitor-danma`
    DisposableEffect(Unit) {
        if (previewRooms == null) {
            wsStreamId = RustCore.startMonitorWs(layout.rooms.map { it.id })
        }
        onDispose {
            if (wsStreamId > 0L) {
                RustCore.stopStream(wsStreamId)
            }
        }
    }

    LaunchedEffect(layout.rooms, wsStreamId) {
        if (wsStreamId > 0L) {
            RustCore.updateMonitorWsRooms(wsStreamId, layout.rooms.map { it.id })
        }
    }

    LaunchedEffect(wsStreamId) {
        if (wsStreamId <= 0L) return@LaunchedEffect
        while (true) {
            val events = RustCore.pollStreamEvents(wsStreamId, 64)
            for (ev in events) {
                when (ev.eventType) {
                    "open" -> wsConnected = true
                    "error", "closed" -> wsConnected = false
                    "message" -> {
                        val obj = runCatching { ev.payload.jsonObject }.getOrNull() ?: continue
                        if (obj["type"]?.jsonPrimitive?.contentOrNull == "danma") {
                            val rid = obj["id"]?.jsonPrimitive?.contentOrNull ?: continue
                            val msg = obj["message"]?.jsonObject ?: continue
                            val parsed = LiveDanmakuMessage(
                                id = "${System.nanoTime()}",
                                roomId = rid,
                                type = msg["type"]?.jsonPrimitive?.contentOrNull ?: "comment",
                                text = msg["text"]?.jsonPrimitive?.contentOrNull ?: "",
                                user = msg["sender"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "",
                                color = msg["color"]?.jsonPrimitive?.longOrNull ?: 0xFFFFFF,
                                price = msg["price"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                            )
                            val cur = danmakuByRoom[rid].orEmpty()
                            danmakuByRoom[rid] = (cur + parsed).takeLast(20)
                        }
                    }
                }
            }
            delay(100L)
        }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "多画面监控室",
                subtitle = "${layout.rooms.size}/9 画面 · 占用 ${gridPack.usedCells}/9 格 · ${if (wsConnected) "WS 弹幕在线" else "弹幕连接中"}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showManageDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "管理监控画面",
                            tint = MiuixTheme.colorScheme.primary,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TabRow(
                    tabs = listOf("单列大图", "双列监看", "三列九宫格"),
                    selectedTabIndex = columnsMode,
                    onTabSelected = { columnsMode = it },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = if (showDanmaku) "弹幕开" else "弹幕关",
                    onClick = { showDanmaku = !showDanmaku },
                )
            }

            if (layout.rooms.isEmpty()) {
                EmptyPlaceholderCard(
                    title = "监控室还没有添加房间",
                    subtitle = "最多可同时监看 9 路直播流与共享 Rust WebSocket 弹幕墙",
                    icon = Icons.Rounded.GridView,
                    actionLabel = "添加监控房间",
                    onAction = { showManageDialog = true },
                )
            } else {
                val cols = when (columnsMode) {
                    0 -> 1
                    1 -> 2
                    else -> 3
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cols),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(layout.rooms, key = { it.id }) { item ->
                        val rec = recorderMap[item.id]
                        val streamUrl = streamUrls[item.id].orEmpty()
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f),
                            ) {
                                BiliMediaPlayerBox(
                                    streamUrl = streamUrl,
                                    muted = item.muted,
                                    volume = item.volume,
                                    useController = false,
                                    danmakuOverlay = danmakuByRoom[item.id].orEmpty(),
                                    showDanmaku = showDanmaku,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                // Overlay quick controls
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.Black.copy(alpha = 0.55f))
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    IconButton(
                                        onClick = {
                                            val updated = layout.rooms.map {
                                                if (it.id == item.id) it.copy(muted = !it.muted) else it
                                            }
                                            persistLayout(layout.copy(rooms = updated))
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (item.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = "静音切换",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { resolveRoomStream(item.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "重连流",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    if (rec != null) {
                                        IconButton(
                                            onClick = { onOpenFullPlayer(rec, streamUrl) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Fullscreen,
                                                contentDescription = "全屏播放",
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (!layout.hideTitleBar) {
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = rec?.displayName ?: item.id,
                                        style = MiuixTheme.textStyles.body2,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    StatusPill(
                                        text = item.size,
                                        color = if (rec?.isLiving == true) StatusColors.RecordingGreen else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        showDot = rec?.isLiving == true,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Room & Grid Management Dialog
    if (showManageDialog) {
        WindowDialog(
            show = true,
            title = "管理监控室画面",
            summary = "最多 9 路 · Rust 3×3 网格排版校验已启用",
            onDismissRequest = { showManageDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("隐藏画面标题栏", style = MiuixTheme.textStyles.body2)
                    Switch(
                        checked = layout.hideTitleBar,
                        onCheckedChange = { persistLayout(layout.copy(hideTitleBar = it)) },
                    )
                }

                Text("当前监控列表 (${layout.rooms.size}/9)", style = MiuixTheme.textStyles.footnote1, fontWeight = FontWeight.SemiBold)
                LazyColumn(modifier = Modifier.heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(layout.rooms.indices.toList()) { idx ->
                        val item = layout.rooms[idx]
                        val rec = recorderMap[item.id]
                        val placement = gridPack.placements.getOrNull(idx)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rec?.displayName ?: item.id,
                                style = MiuixTheme.textStyles.body2,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.size,
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable {
                                        val sizes = placement?.availableSizes?.ifEmpty { listOf("1x1") } ?: listOf("1x1", "2x1", "2x2")
                                        val nextSize = sizes[(sizes.indexOf(item.size) + 1) % sizes.size]
                                        val nextRooms = layout.rooms.toMutableList()
                                        nextRooms[idx] = item.copy(size = nextSize)
                                        persistLayout(layout.copy(rooms = nextRooms))
                                    }
                                    .padding(horizontal = 6.dp),
                            )
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val next = layout.rooms.toMutableList()
                                        val tmp = next[idx - 1]
                                        next[idx - 1] = next[idx]
                                        next[idx] = tmp
                                        persistLayout(layout.copy(rooms = next))
                                    }
                                },
                                modifier = Modifier.size(28.dp),
                            ) { Icon(Icons.Rounded.ArrowUpward, null, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = {
                                    if (idx < layout.rooms.lastIndex) {
                                        val next = layout.rooms.toMutableList()
                                        val tmp = next[idx + 1]
                                        next[idx + 1] = next[idx]
                                        next[idx] = tmp
                                        persistLayout(layout.copy(rooms = next))
                                    }
                                },
                                modifier = Modifier.size(28.dp),
                            ) { Icon(Icons.Rounded.ArrowDownward, null, modifier = Modifier.size(16.dp)) }
                            IconButton(
                                onClick = {
                                    persistLayout(layout.copy(rooms = layout.rooms.filterNot { it.id == item.id }))
                                },
                                modifier = Modifier.size(28.dp),
                            ) { Icon(Icons.Rounded.Close, null, tint = StatusColors.ErrorRed, modifier = Modifier.size(16.dp)) }
                        }
                    }
                }

                Text("添加直播间", style = MiuixTheme.textStyles.footnote1, fontWeight = FontWeight.SemiBold)
                val available = allRecorders.filter { r -> layout.rooms.none { it.id == r.id } }
                LazyColumn(modifier = Modifier.heightIn(max = 180.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(available, key = { it.id }) { rec ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    if (layout.rooms.size >= 9) {
                                        onToast("最多支持 9 个监控画面")
                                    } else {
                                        val next = layout.copy(rooms = layout.rooms + MonitorRoomItem(id = rec.id))
                                        persistLayout(next)
                                        resolveRoomStream(rec.id)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(rec.displayName, style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f), maxLines = 1)
                            PlatformPill(rec.providerId)
                        }
                    }
                }

                TextButton(
                    text = "完成",
                    onClick = { showManageDialog = false },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
