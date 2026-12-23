package com.bililive.mobile.ui.screens.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.core.RustParsedDanmaku
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.LiveDanmakuMessage
import com.bililive.mobile.ui.components.BiliMediaPlayerBox
import com.bililive.mobile.ui.components.DanmakuHeatmapBar
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.LoadingCenter
import com.bililive.mobile.ui.components.ServerFilePickerDialog
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VideoPlayerScreen(
    videoId: String,
    title: String,
    videoType: String = "",
    danmaId: String? = null,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val streamUrl = remember(videoId) { RustCore.videoStreamUrl(videoId) }
    var showDanmaku by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var totalDurMs by remember { mutableLongStateOf(0L) }
    var allDanmaku by remember { mutableStateOf<List<Pair<Double, LiveDanmakuMessage>>>(emptyList()) }
    var heatmap by remember { mutableStateOf<List<Int>>(emptyList()) }

    LaunchedEffect(danmaId) {
        if (!danmaId.isNullOrBlank()) {
            runCatching { BiliLiveApi.getDanmaContent(danmaId) }.onSuccess { obj ->
                val list = mutableListOf<Pair<Double, LiveDanmakuMessage>>()
                val content = obj["content"]
                if (content is JsonArray) {
                    content.forEachIndexed { idx, el ->
                        val item = el as? JsonObject ?: return@forEachIndexed
                        val t = item["time"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                        list.add(
                            t to LiveDanmakuMessage(
                                id = "dm-$idx",
                                type = "comment",
                                text = item["text"]?.jsonPrimitive?.contentOrNull ?: "",
                                color = item["color"]?.jsonPrimitive?.contentOrNull?.removePrefix("#")?.toLongOrNull(16) ?: 0xFFFFFF,
                            ),
                        )
                    }
                }
                val scArr = obj["sc"]
                if (scArr is JsonArray) {
                    scArr.forEachIndexed { idx, el ->
                        val item = el as? JsonObject ?: return@forEachIndexed
                        val t = item["time"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                        list.add(
                            t to LiveDanmakuMessage(
                                id = "sc-$idx",
                                type = "super_chat",
                                text = item["text"]?.jsonPrimitive?.contentOrNull ?: "",
                                user = item["user"]?.jsonPrimitive?.contentOrNull ?: "",
                                price = item["price"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                            ),
                        )
                    }
                }
                allDanmaku = list.sortedBy { it.first }
                if (list.isNotEmpty()) {
                    val maxT = list.maxOf { it.first }.coerceAtLeast(1.0)
                    val buckets = IntArray(40)
                    list.forEach { (t, _) ->
                        val b = ((t / maxT) * 39).toInt().coerceIn(0, 39)
                        buckets[b]++
                    }
                    heatmap = buckets.toList()
                }
            }.onFailure { onToast(it.message ?: "加载弹幕失败") }
        }
    }

    val curSec = currentPosMs / 1000.0
    val visibleDanmaku = remember(curSec, allDanmaku) {
        allDanmaku.filter { (t, _) -> t in (curSec - 4.0)..curSec }.map { it.second }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = title.ifBlank { "视频播放" },
                subtitle = if (danmaId != null) "含 ${allDanmaku.size} 条时间轴弹幕" else videoType.uppercase().ifBlank { "VOD" },
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BiliMediaPlayerBox(
                streamUrl = streamUrl,
                danmakuOverlay = visibleDanmaku,
                showDanmaku = showDanmaku,
                onPositionChanged = { pos, dur ->
                    currentPosMs = pos
                    totalDurMs = dur
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    text = if (showDanmaku) "关闭弹幕叠加" else "开启弹幕叠加",
                    onClick = { showDanmaku = !showDanmaku },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
                TextButton(
                    text = "${Formatters.durationSeconds(curSec)} / ${Formatters.durationSeconds(totalDurMs / 1000.0)}",
                    onClick = {},
                    modifier = Modifier.weight(1f),
                )
            }

            if (heatmap.isNotEmpty()) {
                Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("高能弹幕密度分布", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Spacer(Modifier.height(6.dp))
                    DanmakuHeatmapBar(buckets = heatmap)
                }
            }

            Card(
                insideMargin = PaddingValues(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 12.dp),
            ) {
                Text("当前时刻附近弹幕", style = MiuixTheme.textStyles.headline2)
                Spacer(Modifier.height(6.dp))
                val nearList = remember(curSec, allDanmaku) {
                    allDanmaku.filter { (t, _) -> t in (curSec - 15.0)..(curSec + 15.0) }.take(50)
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(nearList, key = { it.second.id }) { (t, msg) ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = Formatters.durationSeconds(t),
                                color = MiuixTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (msg.type == "super_chat") "[SC ¥${msg.price.toInt()}] ${msg.user}: ${msg.text}" else msg.text,
                                style = MiuixTheme.textStyles.body2,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class UnifiedDanmakuRow(
    val id: String,
    val type: String,
    val time: Double,
    val user: String,
    val text: String,
    val badge: String? = null,
    val badgeColor: Color = StatusColors.InfoBlue,
)

@Composable
fun DanmakuPreviewScreen(
    initialFilepath: String = "",
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var filepath by remember { mutableStateOf(initialFilepath) }
    var parsed by remember { mutableStateOf<RustParsedDanmaku?>(null) }
    var loading by remember { mutableStateOf(false) }
    var typeFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var absoluteTime by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    fun loadFile(path: String) {
        if (path.isBlank()) return
        scope.launch {
            loading = true
            runCatching {
                val rawXml = runCatching { BiliLiveApi.readDanma(path) }.getOrNull()
                if (!rawXml.isNullOrBlank() && RustCore.isNativeLoaded) {
                    RustCore.parseDanmakuXml(rawXml)
                } else {
                    BiliLiveApi.parseDanmu(path)
                }
            }.onSuccess {
                parsed = it
                filepath = path
            }.onFailure { onToast(it.message ?: "解析弹幕文件失败") }
            loading = false
        }
    }

    LaunchedEffect(initialFilepath) {
        if (initialFilepath.isNotBlank()) loadFile(initialFilepath)
    }

    val allRows = remember(parsed) {
        val p = parsed ?: return@remember emptyList()
        buildList {
            p.danmu.forEachIndexed { i, d ->
                add(UnifiedDanmakuRow("d-$i", "danmu", d.time, d.user, d.text))
            }
            p.sc.forEachIndexed { i, s ->
                add(UnifiedDanmakuRow("s-$i", "sc", s.time, s.user, s.text, "SC ¥${s.price.toInt()}", StatusColors.WarningAmber))
            }
            p.gift.forEachIndexed { i, g ->
                add(UnifiedDanmakuRow("g-$i", "gift", g.time, g.user, "${g.giftName} x${g.count}", "礼物", StatusColors.LiveRed))
            }
            p.guard.forEachIndexed { i, g ->
                add(UnifiedDanmakuRow("u-$i", "guard", g.time, g.user, g.giftName, "上舰", StatusColors.RecordingGreen))
            }
        }.sortedBy { it.time }
    }

    val filteredRows = remember(allRows, typeFilter, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allRows.filter { row ->
            (typeFilter == "all" || row.type == typeFilter) &&
                (q.isEmpty() || row.text.lowercase().contains(q) || row.user.lowercase().contains(q))
        }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "弹幕预览与分析",
                subtitle = parsed?.metadata?.streamer?.ifBlank { null } ?: filepath.substringAfterLast('/').ifBlank { "支持 XML 高速 Rust 解析" },
                onBack = onBack,
            )
        },
    ) { innerPadding ->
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
            item(key = "file_input") {
                Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = filepath,
                            onValueChange = { filepath = it },
                            label = "服务器 XML 弹幕文件路径",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(text = "浏览", onClick = { showPicker = true })
                        TextButton(
                            text = "解析",
                            onClick = { loadFile(filepath.trim()) },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }

            if (loading) {
                item { LoadingCenter("Rust 引擎解析弹幕中...") }
            }

            parsed?.let { p ->
                item(key = "summary") {
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        if (!p.metadata.liveTitle.isNullOrBlank()) {
                            Text(p.metadata.liveTitle, style = MiuixTheme.textStyles.headline2)
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill("弹幕 ${p.danmu.size}", MiuixTheme.colorScheme.primary)
                            StatusPill("SC ${p.sc.size}", StatusColors.WarningAmber)
                            StatusPill("礼物 ${p.gift.size}", StatusColors.LiveRed)
                            StatusPill("上舰 ${p.guard.size}", StatusColors.RecordingGreen)
                        }
                        if (p.heatmap.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            DanmakuHeatmapBar(buckets = p.heatmap)
                        }
                    }
                }

                item(key = "search_filter") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = "搜索弹幕内容或发送者...",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.padding(start = 12.dp)) },
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                text = if (absoluteTime) "绝对时间" else "相对时间",
                                onClick = { absoluteTime = !absoluteTime },
                            )
                        }
                        FilterChipStrip(
                            options = listOf(
                                "all" to "全部 (${allRows.size})",
                                "danmu" to "弹幕 (${p.danmu.size})",
                                "sc" to "SC (${p.sc.size})",
                                "gift" to "礼物 (${p.gift.size})",
                                "guard" to "上舰 (${p.guard.size})",
                            ),
                            selectedKey = typeFilter,
                            onSelect = { typeFilter = it },
                        )
                    }
                }

                items(filteredRows.take(500), key = { it.id }) { row ->
                    Card(insideMargin = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val timeLabel = if (absoluteTime && p.metadata.videoStartTime != null) {
                                Formatters.dateTime(p.metadata.videoStartTime + (row.time * 1000).toLong())
                            } else {
                                Formatters.durationSeconds(row.time)
                            }
                            Text(timeLabel, color = MiuixTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            if (row.badge != null) {
                                StatusPill(row.badge, row.badgeColor)
                            }
                            Text(row.user.ifBlank { "观众" }, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(row.text, style = MiuixTheme.textStyles.body2)
                    }
                }
            } ?: run {
                if (!loading) {
                    item {
                        EmptyPlaceholderCard(
                            title = "选择一个 XML 弹幕文件",
                            subtitle = "支持从服务器文件浏览器选取，使用 Rust 引擎毫秒级解析弹幕、SC、礼物与高能热力图",
                            icon = Icons.Rounded.Subtitles,
                            actionLabel = "浏览服务器文件",
                            onAction = { showPicker = true },
                        )
                    }
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = showPicker,
        title = "选择 XML 弹幕文件",
        exts = "xml",
        onDismiss = { showPicker = false },
        onPicked = { loadFile(it) },
    )
}
