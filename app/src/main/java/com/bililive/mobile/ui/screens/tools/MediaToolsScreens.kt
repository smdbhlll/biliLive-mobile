package com.bililive.mobile.ui.screens.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bililive.mobile.data.AppSessionState
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.ServerFilePickerDialog
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ToolConvert2Mp4Screen(
    session: AppSessionState,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val files = remember { mutableStateListOf<Pair<String, String>>() } // videoPath to optional danmuPath
    val flatFfmpeg = remember(session.ffmpegOptions) { session.ffmpegOptions.flatMap { it.children } }
    var selectedFf by remember { mutableStateOf(flatFfmpeg.firstOrNull()?.value ?: "b_copy") }
    var selectedDanmu by remember { mutableStateOf(session.danmuPresets.firstOrNull()?.id ?: "default") }
    var hotProgress by remember { mutableStateOf(false) }
    var overrideFile by remember { mutableStateOf(true) }
    var removeOrigin by remember { mutableStateOf(false) }
    var savePath by remember { mutableStateOf("") }
    var pickerMode by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "批量转码 / 烧录",
                subtitle = "已选 ${files.size} 个视频",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { pickerMode = "video" }) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加", tint = MiuixTheme.colorScheme.primary)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("FFmpeg 预设", style = MiuixTheme.textStyles.headline2)
                        if (flatFfmpeg.isNotEmpty()) {
                            FilterChipStrip(flatFfmpeg.map { it.value to it.label }, selectedFf, { selectedFf = it })
                        }
                        if (session.danmuPresets.isNotEmpty()) {
                            Text("弹幕预设（配对弹幕时生效）", style = MiuixTheme.textStyles.footnote1)
                            FilterChipStrip(session.danmuPresets.map { it.id to it.name }, selectedDanmu, { selectedDanmu = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("高能进度条", style = MiuixTheme.textStyles.body2)
                            Switch(checked = hotProgress, onCheckedChange = { hotProgress = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("覆盖同名文件", style = MiuixTheme.textStyles.body2)
                            Switch(checked = overrideFile, onCheckedChange = { overrideFile = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("完成后删除源文件", style = MiuixTheme.textStyles.body2)
                            Switch(checked = removeOrigin, onCheckedChange = { removeOrigin = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextField(value = savePath, onValueChange = { savePath = it }, label = "输出目录（留空同源目录）", singleLine = true, modifier = Modifier.weight(1f))
                            TextButton("目录", { pickerMode = "dir" })
                        }
                    }
                }
            }

            itemsIndexed(files) { idx, (v, d) ->
                Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(v.substringAfterLast('/'), style = MiuixTheme.textStyles.body2)
                            if (d.isNotBlank()) Text("弹幕：${d.substringAfterLast('/')}", style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { files.removeAt(idx) }) { Icon(Icons.Rounded.Delete, null, tint = StatusColors.ErrorRed) }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("添加视频", { pickerMode = "video" }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = if (busy) "提交中..." else "批量开始转码",
                        enabled = !busy && files.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                busy = true
                                val ffCfg = flatFfmpeg.find { it.value == selectedFf }?.config ?: JsonObject(emptyMap())
                                val dmCfg = session.danmuPresets.find { it.id == selectedDanmu }?.config ?: JsonObject(emptyMap())
                                var ok = 0
                                for ((video, danmu) in files) {
                                    val outName = video.substringAfterLast('/').substringBeforeLast('.') + ".mp4"
                                    runCatching {
                                        if (danmu.isNotBlank()) {
                                            BiliLiveApi.submitBurn(buildJsonObject {
                                                put("files", buildJsonObject { put("videoFilePath", video); put("subtitleFilePath", danmu) })
                                                put("output", outName)
                                                put("options", buildJsonObject {
                                                    put("danmaOptions", dmCfg); put("ffmpegOptions", ffCfg); put("hasHotProgress", hotProgress)
                                                    put("override", overrideFile); put("removeOrigin", removeOrigin)
                                                    put("saveType", if (savePath.isBlank()) 1 else 2)
                                                    if (savePath.isNotBlank()) put("savePath", savePath)
                                                })
                                            })
                                        } else {
                                            BiliLiveApi.submitTranscode(buildJsonObject {
                                                put("input", video)
                                                put("outputName", outName)
                                                put("ffmpegOptions", ffCfg)
                                                put("options", buildJsonObject {
                                                    put("override", overrideFile); put("removeOrigin", removeOrigin)
                                                    put("saveType", if (savePath.isBlank()) 1 else 2)
                                                    if (savePath.isNotBlank()) put("savePath", savePath)
                                                })
                                            })
                                        }
                                        ok++
                                    }
                                }
                                onToast("已提交 $ok / ${files.size} 个转码任务")
                                busy = false
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = pickerMode != null,
        title = if (pickerMode == "dir") "选择保存目录" else "选择视频文件",
        exts = if (pickerMode == "video") "mp4|flv|mkv|ts|webm|mov" else null,
        directoryOnly = pickerMode == "dir",
        onDismiss = { pickerMode = null },
        onPicked = { p -> if (pickerMode == "dir") savePath = p else files.add(p to "") },
    )
}

@Composable
fun ToolVideoMergeScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val videos = remember { mutableStateListOf<String>() }
    var mergeXml by remember { mutableStateOf(true) }
    var saveOriginPath by remember { mutableStateOf(true) }
    var keepFirstMeta by remember { mutableStateOf(true) }
    var outputPath by remember { mutableStateOf("") }
    var showPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "视频合并",
                subtitle = "已选 ${videos.size} 个视频（至少 2 个）",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showPicker = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加", tint = MiuixTheme.colorScheme.primary)
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("同步合并同名 XML 弹幕", style = MiuixTheme.textStyles.body2)
                            Switch(checked = mergeXml, onCheckedChange = { mergeXml = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("保存在首个视频目录", style = MiuixTheme.textStyles.body2)
                            Switch(checked = saveOriginPath, onCheckedChange = { saveOriginPath = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("保留首个视频元数据", style = MiuixTheme.textStyles.body2)
                            Switch(checked = keepFirstMeta, onCheckedChange = { keepFirstMeta = it })
                        }
                        if (!saveOriginPath) {
                            TextField(value = outputPath, onValueChange = { outputPath = it }, label = "合并输出完整路径", singleLine = true)
                        }
                    }
                }
            }

            itemsIndexed(videos) { idx, path ->
                Card(insideMargin = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${idx + 1}. ${path.substringAfterLast('/')}", style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                        IconButton(onClick = { if (idx > 0) { val t = videos[idx - 1]; videos[idx - 1] = videos[idx]; videos[idx] = t } }) { Icon(Icons.Rounded.ArrowUpward, null) }
                        IconButton(onClick = { if (idx < videos.lastIndex) { val t = videos[idx + 1]; videos[idx + 1] = videos[idx]; videos[idx] = t } }) { Icon(Icons.Rounded.ArrowDownward, null) }
                        IconButton(onClick = { videos.removeAt(idx) }) { Icon(Icons.Rounded.Delete, null, tint = StatusColors.ErrorRed) }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("添加视频", { showPicker = true }, modifier = Modifier.weight(1f))
                    TextButton("按名称排序", { videos.sort() }, enabled = videos.size >= 2, modifier = Modifier.weight(0.9f))
                    TextButton(
                        text = if (busy) "合并中..." else "开始合并",
                        enabled = !busy && videos.size >= 2,
                        onClick = {
                            scope.launch {
                                busy = true
                                runCatching {
                                    val check = BiliLiveApi.checkMergeVideos(videos.toList())
                                    if (check.errors.isNotEmpty()) {
                                        onToast("无法合并：${check.errors.first()}")
                                    } else {
                                        BiliLiveApi.submitMergeVideo(buildJsonObject {
                                            put("inputVideos", buildJsonArray { videos.forEach { add(JsonPrimitive(it)) } })
                                            put("options", buildJsonObject {
                                                put("saveOriginPath", saveOriginPath)
                                                put("keepFirstVideoMeta", keepFirstMeta)
                                                if (!saveOriginPath && outputPath.isNotBlank()) put("output", outputPath)
                                            })
                                        })
                                        onToast("视频合并任务已加入队列")
                                    }
                                }.onFailure { onToast(it.message ?: "合并失败") }
                                busy = false
                            }
                        },
                        modifier = Modifier.weight(1.1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = showPicker,
        title = "添加待合并视频",
        exts = "mp4|flv|mkv|ts",
        onDismiss = { showPicker = false },
        onPicked = { videos.add(it) },
    )
}

@Composable
fun ToolFlvRepairScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val files = remember { mutableStateListOf<String>() }
    var engine by remember { mutableStateOf("bililive") }
    var savePath by remember { mutableStateOf("") }
    var pickerMode by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { SubPageTopBar(title = "FLV 修复", subtitle = "支持录播姬 / mesio 双引擎", onBack = onBack) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("修复引擎", style = MiuixTheme.textStyles.headline2)
                        FilterChipStrip(listOf("bililive" to "录播姬引擎", "mesio" to "mesio 引擎"), engine, { engine = it })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextField(value = savePath, onValueChange = { savePath = it }, label = "保存目录（留空同源目录）", singleLine = true, modifier = Modifier.weight(1f))
                            TextButton("目录", { pickerMode = "dir" })
                        }
                    }
                }
            }
            itemsIndexed(files) { idx, p ->
                Card(insideMargin = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.substringAfterLast('/'), style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                        IconButton(onClick = { files.removeAt(idx) }) { Icon(Icons.Rounded.Delete, null, tint = StatusColors.ErrorRed) }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("添加 FLV", { pickerMode = "flv" }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = if (busy) "提交中..." else "开始修复 (${files.size})",
                        enabled = !busy && files.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                busy = true
                                var ok = 0
                                for (f in files) {
                                    val out = f.substringAfterLast('/').substringBeforeLast('.') + "_fixed.flv"
                                    runCatching {
                                        BiliLiveApi.submitFlvRepair(buildJsonObject {
                                            put("input", f)
                                            put("output", out)
                                            put("options", buildJsonObject {
                                                put("type", engine)
                                                put("saveType", if (savePath.isBlank()) 1 else 2)
                                                if (savePath.isNotBlank()) put("savePath", savePath)
                                            })
                                        })
                                        ok++
                                    }
                                }
                                onToast("已提交 $ok 个 FLV 修复任务")
                                busy = false
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = pickerMode != null,
        title = if (pickerMode == "dir") "选择保存目录" else "选择 FLV 文件",
        exts = if (pickerMode == "flv") "flv" else null,
        directoryOnly = pickerMode == "dir",
        onDismiss = { pickerMode = null },
        onPicked = { p -> if (pickerMode == "dir") savePath = p else files.add(p) },
    )
}

@Composable
fun ToolDanmakuFactoryScreen(
    session: AppSessionState,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val xmlFiles = remember { mutableStateListOf<String>() }
    var selectedPresetId by remember { mutableStateOf(session.danmuPresets.firstOrNull()?.id ?: "default") }
    var savePath by remember { mutableStateOf("") }
    var overrideFile by remember { mutableStateOf(true) }
    var removeOrigin by remember { mutableStateOf(false) }
    var pickerMode by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { SubPageTopBar(title = "弹幕转换 (XML → ASS)", subtitle = "DanmakuFactory 批量转换", onBack = onBack) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("弹幕样式预设", style = MiuixTheme.textStyles.headline2)
                        if (session.danmuPresets.isNotEmpty()) {
                            FilterChipStrip(session.danmuPresets.map { it.id to it.name }, selectedPresetId, { selectedPresetId = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("覆盖同名 ASS 文件", style = MiuixTheme.textStyles.body2)
                            Switch(checked = overrideFile, onCheckedChange = { overrideFile = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("转换完成后删除原 XML", style = MiuixTheme.textStyles.body2)
                            Switch(checked = removeOrigin, onCheckedChange = { removeOrigin = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextField(value = savePath, onValueChange = { savePath = it }, label = "保存目录（留空同源目录）", singleLine = true, modifier = Modifier.weight(1f))
                            TextButton("目录", { pickerMode = "dir" })
                        }
                    }
                }
            }
            itemsIndexed(xmlFiles) { idx, p ->
                Card(insideMargin = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.substringAfterLast('/'), style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                        IconButton(onClick = { xmlFiles.removeAt(idx) }) { Icon(Icons.Rounded.Delete, null, tint = StatusColors.ErrorRed) }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("添加 XML", { pickerMode = "xml" }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = if (busy) "转换中..." else "批量转换 (${xmlFiles.size})",
                        enabled = !busy && xmlFiles.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                busy = true
                                val presetCfg = session.danmuPresets.find { it.id == selectedPresetId }?.config ?: JsonObject(emptyMap())
                                var ok = 0
                                for (xml in xmlFiles) {
                                    val outName = xml.substringAfterLast('/').substringBeforeLast('.') + ".ass"
                                    runCatching {
                                        BiliLiveApi.submitConvertXml2Ass(buildJsonObject {
                                            put("input", xml)
                                            put("output", outName)
                                            put("preset", presetCfg)
                                            put("options", buildJsonObject {
                                                put("override", overrideFile)
                                                put("removeOrigin", removeOrigin)
                                                put("saveType", if (savePath.isBlank()) 1 else 2)
                                                if (savePath.isNotBlank()) put("savePath", savePath)
                                            })
                                        })
                                        ok++
                                    }
                                }
                                onToast("已提交 $ok / ${xmlFiles.size} 个弹幕转换任务")
                                busy = false
                            }
                        },
                        modifier = Modifier.weight(1.2f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = pickerMode != null,
        title = if (pickerMode == "dir") "选择输出目录" else "选择 XML 弹幕文件",
        exts = if (pickerMode == "xml") "xml" else null,
        directoryOnly = pickerMode == "dir",
        onDismiss = { pickerMode = null },
        onPicked = { p -> if (pickerMode == "dir") savePath = p else xmlFiles.add(p) },
    )
}
