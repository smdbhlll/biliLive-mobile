package com.bililive.mobile.ui.screens.tools

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.core.RustParsedDanmaku
import com.bililive.mobile.core.RustSrtCue
import com.bililive.mobile.data.AppSessionState
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.CutSegment
import com.bililive.mobile.ui.components.BiliMediaPlayerBox
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.ServerFilePickerDialog
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.util.UUID

@Composable
fun ToolVideoCutScreen(
    session: AppSessionState,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var videoPath by remember { mutableStateOf("") }
    var danmaPath by remember { mutableStateOf("") }
    var streamUrl by remember { mutableStateOf("") }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var seekTargetMs by remember { mutableStateOf<Long?>(null) }

    var peaks by remember { mutableStateOf<List<Float>>(emptyList()) }
    var parsedDanmaku by remember { mutableStateOf<RustParsedDanmaku?>(null) }
    val segments = remember { mutableStateListOf<CutSegment>() }
    val undoStack = remember { mutableStateListOf<List<CutSegment>>() }
    val srtCues = remember { mutableStateListOf<RustSrtCue>() }

    var activeTab by remember { mutableIntStateOf(0) }
    var dmSearch by remember { mutableStateOf("") }
    var pickerTarget by remember { mutableStateOf<String?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showSongCutDialog by remember { mutableStateOf(false) }
    var songCutProgress by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var selectedSegmentId by remember { mutableStateOf<String?>(null) }

    fun pushUndo() {
        undoStack.add(segments.toList())
        if (undoStack.size > 30) undoStack.removeAt(0)
    }

    fun loadVideo(path: String) {
        scope.launch {
            runCatching {
                val vid = BiliLiveApi.applyVideoId(path)
                videoPath = path
                streamUrl = RustCore.videoStreamUrl(vid.videoId)
                onToast("视频已加载，正在提取波形...")
                runCatching { BiliLiveApi.extractWaveformPeaks(path) }.onSuccess { peaks = it }
            }.onFailure { onToast(it.message ?: "加载视频失败") }
        }
    }

    fun loadDanmaku(path: String) {
        scope.launch {
            runCatching {
                val raw = runCatching { BiliLiveApi.readDanma(path) }.getOrNull()
                parsedDanmaku = if (!raw.isNullOrBlank() && RustCore.isNativeLoaded) {
                    RustCore.parseDanmakuXml(raw)
                } else {
                    BiliLiveApi.parseDanmu(path)
                }
                danmaPath = path
                onToast("弹幕已加载：${parsedDanmaku?.danmu?.size ?: 0} 条")
            }.onFailure { onToast(it.message ?: "加载弹幕失败") }
        }
    }

    val curSec = currentPosMs / 1000.0
    val activeSubText = remember(curSec, srtCues.toList()) {
        srtCues.firstOrNull { curSec in it.startTime..it.endTime }?.text
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "视频切片工作室",
                subtitle = videoPath.substringAfterLast('/').ifBlank { "支持波形/歌切/AI识曲/字幕导出" },
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = 28.dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // File loader row
            item(key = "loader") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("选视频", { pickerTarget = "video" }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                    TextButton("选弹幕", { pickerTarget = "danma" }, modifier = Modifier.weight(1f))
                    TextButton("快速歌切", { showSongCutDialog = true }, enabled = videoPath.isNotBlank(), modifier = Modifier.weight(1f))
                    TextButton("导出", { showExportDialog = true }, enabled = videoPath.isNotBlank() && segments.any { it.checked }, modifier = Modifier.weight(0.8f))
                }
            }

            // Player
            item(key = "player") {
                BiliMediaPlayerBox(
                    streamUrl = streamUrl,
                    subtitleText = activeSubText,
                    seekToMs = seekTargetMs,
                    onPositionChanged = { pos, dur ->
                        currentPosMs = pos
                        durationMs = dur
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f),
                )
            }

            // Waveform & Segment Timeline bar
            item(key = "timeline") {
                Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("当前 ${Formatters.durationSeconds(curSec)}", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
                        Text("总长 ${Formatters.durationSeconds(durationMs / 1000.0)} · ${segments.size} 切片", style = MiuixTheme.textStyles.footnote1)
                    }
                    Spacer(Modifier.height(6.dp))
                    val primaryColor = MiuixTheme.colorScheme.primary
                    Canvas(modifier = Modifier.fillMaxWidth().height(44.dp)) {
                        val totalS = (durationMs / 1000.0).coerceAtLeast(1.0)
                        // Waveform bars
                        if (peaks.isNotEmpty()) {
                            val step = (peaks.size / 120).coerceAtLeast(1)
                            val sampled = peaks.filterIndexed { i, _ -> i % step == 0 }
                            val peakMax = (sampled.maxOrNull() ?: 1f).coerceAtLeast(1f)
                            val bw = size.width / sampled.size.coerceAtLeast(1)
                            sampled.forEachIndexed { i, v ->
                                val h = (v / peakMax).coerceIn(0.08f, 1f) * size.height
                                drawRect(
                                    color = primaryColor.copy(alpha = 0.3f),
                                    topLeft = Offset(i * bw, (size.height - h) / 2f),
                                    size = Size((bw - 1f).coerceAtLeast(1f), h),
                                )
                            }
                        }
                        // Highlighted segments
                        segments.forEach { seg ->
                            val sx = ((seg.start / totalS) * size.width).toFloat().coerceIn(0f, size.width)
                            val ex = (((seg.end ?: totalS) / totalS) * size.width).toFloat().coerceIn(sx + 3f, size.width)
                            drawRect(
                                color = if (seg.checked) primaryColor.copy(alpha = 0.45f) else Color.Gray.copy(alpha = 0.3f),
                                topLeft = Offset(sx, 0f),
                                size = Size(ex - sx, size.height),
                            )
                        }
                        // Playhead
                        val px = ((curSec / totalS) * size.width).toFloat().coerceIn(0f, size.width)
                        drawLine(StatusColors.LiveRed, Offset(px, 0f), Offset(px, size.height), strokeWidth = 3f)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton("起点 (I)", {
                            pushUndo()
                            val sel = segments.indexOfFirst { it.id == selectedSegmentId }
                            if (sel >= 0) {
                                segments[sel] = segments[sel].copy(start = curSec)
                            } else {
                                val newSeg = CutSegment(UUID.randomUUID().toString(), start = curSec, end = curSec + 60.0, name = "切片 ${segments.size + 1}")
                                segments.add(newSeg)
                                selectedSegmentId = newSeg.id
                            }
                        }, modifier = Modifier.weight(1f))
                        TextButton("终点 (O)", {
                            pushUndo()
                            val sel = segments.indexOfFirst { it.id == selectedSegmentId }.takeIf { it >= 0 } ?: segments.lastIndex
                            if (sel >= 0) {
                                segments[sel] = segments[sel].copy(end = curSec.coerceAtLeast(segments[sel].start + 1.0))
                            }
                        }, modifier = Modifier.weight(1f))
                        TextButton("新增切片", {
                            pushUndo()
                            val seg = CutSegment(UUID.randomUUID().toString(), start = curSec, end = curSec + 30.0, name = "切片 ${segments.size + 1}")
                            segments.add(seg)
                            selectedSegmentId = seg.id
                        }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                        TextButton("撤销", {
                            if (undoStack.isNotEmpty()) {
                                val prev = undoStack.removeAt(undoStack.lastIndex)
                                segments.clear()
                                segments.addAll(prev)
                            }
                        }, enabled = undoStack.isNotEmpty(), modifier = Modifier.weight(0.75f))
                    }
                }
            }

            item(key = "subtabs") {
                TabRow(
                    tabs = listOf("切片列表 (${segments.size})", "弹幕搜索", "字幕 (${srtCues.size})"),
                    selectedTabIndex = activeTab,
                    onTabSelected = { activeTab = it },
                )
            }

            when (activeTab) {
                0 -> {
                    itemsIndexed(segments, key = { _, s -> s.id }) { idx, seg ->
                        Card(
                            insideMargin = PaddingValues(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                selectedSegmentId = seg.id
                                seekTargetMs = (seg.start * 1000).toLong()
                            },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Checkbox(state = ToggleableState(seg.checked), onClick = { segments[idx] = seg.copy(checked = !seg.checked) })
                                TextField(
                                    value = seg.name,
                                    onValueChange = { segments[idx] = seg.copy(name = it) },
                                    label = "切片名称",
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${Formatters.durationSeconds(seg.start)} → ${Formatters.durationSeconds(seg.end ?: seg.start)} (时长 ${Formatters.durationSeconds((seg.end ?: seg.start) - seg.start)})",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton("AI 识歌名", {
                                    scope.launch {
                                        runCatching {
                                            val res = BiliLiveApi.aiSongRecognize(videoPath, seg.start, seg.end ?: (seg.start + 30), "name")
                                            val songName = res["name"]?.jsonPrimitive?.contentOrNull
                                            if (!songName.isNullOrBlank()) {
                                                segments[idx] = seg.copy(name = songName)
                                                onToast("识别歌名：$songName")
                                            } else onToast("未识别到歌名")
                                        }.onFailure { onToast(it.message ?: "AI 识别失败") }
                                    }
                                }, modifier = Modifier.weight(1f))
                                TextButton("AI 字幕", {
                                    scope.launch {
                                        runCatching {
                                            val srt = BiliLiveApi.aiSubtitle(videoPath, seg.start, seg.end, song = true)
                                            val parsedCues = RustCore.parseSrt(srt)
                                            srtCues.addAll(parsedCues)
                                            onToast("已识别 ${parsedCues.size} 条字幕")
                                        }.onFailure { onToast(it.message ?: "AI 字幕失败") }
                                    }
                                }, modifier = Modifier.weight(1f))
                                TextButton("删除", {
                                    pushUndo()
                                    segments.removeAt(idx)
                                }, modifier = Modifier.weight(0.7f), colors = ButtonDefaults.textButtonColors(color = StatusColors.ErrorRed.copy(alpha = 0.14f), textColor = StatusColors.ErrorRed))
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "dm_search") {
                        TextField(
                            value = dmSearch,
                            onValueChange = { dmSearch = it },
                            label = "搜索弹幕关键词快速定位切片时间点...",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                        )
                    }
                    val dmMatches = parsedDanmaku?.danmu.orEmpty().filter {
                        dmSearch.isBlank() || it.text.contains(dmSearch, true) || it.user.contains(dmSearch, true)
                    }.take(80)
                    items(dmMatches.indices.toList()) { i ->
                        val dm = dmMatches[i]
                        Card(
                            insideMargin = PaddingValues(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { seekTargetMs = (dm.time * 1000).toLong() },
                        ) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("${Formatters.durationSeconds(dm.time)} · ${dm.user}", style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.primary)
                                Text("点击跳转", style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                            Text(dm.text, style = MiuixTheme.textStyles.body2)
                        }
                    }
                }

                else -> {
                    item(key = "sub_actions") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton("新增字幕句", {
                                srtCues.add(RustSrtCue(srtCues.size + 1, curSec, curSec + 3.0, "新字幕文本"))
                            }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                            TextButton("导出 SRT", {
                                scope.launch {
                                    val merged = RustCore.mergeSrt(srtCues.toList(), emptyList())
                                    runCatching {
                                        BiliLiveApi.submitCutSubtitle(
                                            buildJsonObject {
                                                put("srtContent", merged.srt)
                                                put("saveType", 1)
                                                put("savePath", "")
                                                put("videoPath", videoPath)
                                            },
                                        )
                                        onToast("字幕已导出")
                                    }.onFailure { onToast(it.message ?: "导出字幕失败") }
                                }
                            }, enabled = srtCues.isNotEmpty() && videoPath.isNotBlank(), modifier = Modifier.weight(1f))
                        }
                    }
                    itemsIndexed(srtCues) { idx, cue ->
                        Card(insideMargin = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                            Text("${Formatters.durationSeconds(cue.startTime)} → ${Formatters.durationSeconds(cue.endTime)}", style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.primary)
                            Spacer(Modifier.height(4.dp))
                            TextField(
                                value = cue.text,
                                onValueChange = { srtCues[idx] = cue.copy(text = it) },
                                label = "字幕内容",
                                singleLine = true,
                            )
                        }
                    }
                }
            }
        }
    }

    // Fast Singing Cut Dialog (Rust SSE `/sse/analyzerWaveform`)
    if (showSongCutDialog) {
        WindowDialog(
            show = true,
            title = "快速歌切 (YAMNet 波形分析)",
            summary = "通过 Rust SSE 实时接收歌声片段检测进度并自动生成切片列表",
            onDismissRequest = { showSongCutDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                songCutProgress?.let { (pct, msg) ->
                    LinearProgressIndicator(progress = (pct / 100f).coerceIn(0f, 1f), modifier = Modifier.fillMaxWidth())
                    Text("$pct% · $msg", style = MiuixTheme.textStyles.footnote1)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("关闭", { showSongCutDialog = false }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "开始分析",
                        onClick = {
                            scope.launch {
                                songCutProgress = 0 to "正在连接波形分析引擎..."
                                RustCore.sseFlow(
                                    "/sse/analyzerWaveform",
                                    mapOf("input" to videoPath, "config" to "{}"),
                                    reconnect = false,
                                ).collect { ev ->
                                    if (ev.eventType == "message") {
                                        val obj = runCatching { ev.payload.jsonObject }.getOrNull() ?: return@collect
                                        when (obj["type"]?.jsonPrimitive?.contentOrNull) {
                                            "progress" -> {
                                                val p = obj["percentage"]?.jsonPrimitive?.intOrNull ?: 0
                                                val m = obj["message"]?.jsonPrimitive?.contentOrNull ?: ""
                                                songCutProgress = p to m
                                            }
                                            "complete" -> {
                                                val arr = obj["data"]?.jsonArray.orEmpty()
                                                pushUndo()
                                                arr.forEachIndexed { i, item ->
                                                    val o = item.jsonObject
                                                    val s = o["startTime"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                                                    val e = o["endTime"]?.jsonPrimitive?.doubleOrNull ?: (s + 30.0)
                                                    segments.add(CutSegment(UUID.randomUUID().toString(), s, e, "歌切 ${i + 1}"))
                                                }
                                                songCutProgress = 100 to "完成，检测到 ${arr.size} 首歌曲片段"
                                                onToast("快速歌切完成：共 ${arr.size} 段")
                                            }
                                            "error" -> {
                                                val err = obj["message"]?.jsonPrimitive?.contentOrNull ?: "分析失败"
                                                songCutProgress = 0 to "失败：$err"
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    // Export Dialog
    if (showExportDialog) {
        val flatFfmpeg = remember(session.ffmpegOptions) { session.ffmpegOptions.flatMap { it.children } }
        var selectedFf by remember { mutableStateOf(flatFfmpeg.firstOrNull()?.value ?: "b_copy") }
        var autoUploadCut by remember { mutableStateOf(false) }
        var ignoreDanmu by remember { mutableStateOf(false) }
        var busy by remember { mutableStateOf(false) }

        WindowDialog(
            show = true,
            title = "导出切片 (${segments.count { it.checked }} 段)",
            onDismissRequest = { showExportDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (flatFfmpeg.isNotEmpty()) {
                    FilterChipStrip(
                        options = flatFfmpeg.map { it.value to it.label },
                        selectedKey = selectedFf,
                        onSelect = { selectedFf = it },
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("忽略弹幕压制", style = MiuixTheme.textStyles.body2)
                    Switch(checked = ignoreDanmu, onCheckedChange = { ignoreDanmu = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("导出后自动上传 B站", style = MiuixTheme.textStyles.body2)
                    Switch(checked = autoUploadCut, onCheckedChange = { autoUploadCut = it })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("取消", { showExportDialog = false }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = if (busy) "提交中..." else "提交导出",
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                val ffCfg = flatFfmpeg.find { it.value == selectedFf }?.config ?: JsonObject(emptyMap())
                                val checked = segments.filter { it.checked }
                                var okCount = 0
                                for (seg in checked) {
                                    runCatching {
                                        BiliLiveApi.submitCut(
                                            buildJsonObject {
                                                put("files", buildJsonObject {
                                                    put("videoFilePath", videoPath)
                                                    if (!ignoreDanmu && danmaPath.isNotBlank()) put("assFilePath", danmaPath)
                                                })
                                                put("output", "${seg.name.ifBlank { "cut" }}.mp4")
                                                put("ffmpegOptions", buildJsonObject {
                                                    ffCfg.forEach { (k, v) -> put(k, v) }
                                                    put("ss", seg.start)
                                                    put("to", seg.end ?: (seg.start + 30.0))
                                                })
                                                put("options", buildJsonObject {
                                                    put("override", true)
                                                    put("saveType", 1)
                                                })
                                            },
                                        )
                                        okCount++
                                    }
                                }
                                onToast("已提交 $okCount / ${checked.size} 个切片导出任务")
                                showExportDialog = false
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

    ServerFilePickerDialog(
        show = pickerTarget != null,
        title = if (pickerTarget == "danma") "选择 XML/ASS 弹幕" else "选择切片源视频",
        exts = if (pickerTarget == "danma") "xml|ass" else "mp4|flv|mkv|ts|webm",
        onDismiss = { pickerTarget = null },
        onPicked = { picked ->
            if (pickerTarget == "danma") loadDanmaku(picked) else loadVideo(picked)
        },
    )
}
