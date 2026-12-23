package com.bililive.mobile.ui.screens.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bililive.mobile.data.AppSessionState
import com.bililive.mobile.data.BiliArchiveItem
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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@Composable
fun ToolBurnHomeScreen(
    session: AppSessionState,
    onBack: () -> Unit,
    onPreviewVideo: (videoId: String, title: String, videoType: String, danmaId: String?) -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var videoPath by remember { mutableStateOf("") }
    var danmaPath by remember { mutableStateOf("") }
    var outputName by remember { mutableStateOf("") }
    var savePath by remember { mutableStateOf("") }
    var activeTab by remember { mutableIntStateOf(0) }

    // Basic options
    var hasHotProgress by remember { mutableStateOf(false) }
    var hotSample by remember { mutableStateOf("30") }
    var hotHeight by remember { mutableStateOf("60") }
    var hotColor by remember { mutableStateOf("#f9f5f3") }
    var hotFillColor by remember { mutableStateOf("#333333") }
    var autoUpload by remember { mutableStateOf(false) }
    var appendAid by remember { mutableStateOf<Long?>(null) }
    var appendTitle by remember { mutableStateOf("") }
    var removeOrigin by remember { mutableStateOf(false) }
    var overrideFile by remember { mutableStateOf(true) }
    var removeAfterUploadCheck by remember { mutableStateOf(false) }

    // Selected presets
    var selectedVideoPresetId by remember { mutableStateOf(session.videoPresets.firstOrNull()?.id ?: "default") }
    var selectedDanmuPresetId by remember { mutableStateOf(session.danmuPresets.firstOrNull()?.id ?: "default") }
    val flatFfmpeg = remember(session.ffmpegOptions) { session.ffmpegOptions.flatMap { it.children } }
    var selectedFfmpegId by remember { mutableStateOf(flatFfmpeg.firstOrNull()?.value ?: "b_libx264") }
    var selectedUid by remember { mutableStateOf(session.activeUid ?: session.biliUsers.firstOrNull()?.uid) }

    // Upload quick fields
    var uploadTitle by remember { mutableStateOf("{{title}}") }
    var uploadTags by remember { mutableStateOf("直播回放,录播") }
    var uploadDesc by remember { mutableStateOf("") }
    var formattedTitlePreview by remember { mutableStateOf("") }

    var pickerTarget by remember { mutableStateOf<String?>(null) }
    var showAppendDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "弹幕压制工作台",
                subtitle = "压制 · 高能进度条 · 自动上传",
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
            item(key = "files") {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("源文件选择", style = MiuixTheme.textStyles.headline2)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = videoPath,
                            onValueChange = {
                                videoPath = it
                                if (outputName.isBlank()) outputName = it.substringAfterLast('/').substringBeforeLast('.') + "_压制.mp4"
                            },
                            label = "视频文件路径 (.mp4/.flv/.mkv)",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(text = "选择", onClick = { pickerTarget = "video" })
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextField(
                            value = danmaPath,
                            onValueChange = { danmaPath = it },
                            label = "弹幕文件 (.xml / .ass，可选)",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(text = "选择", onClick = { pickerTarget = "danma" })
                    }
                    Spacer(Modifier.height(8.dp))
                    TextField(
                        value = outputName,
                        onValueChange = { outputName = it },
                        label = "输出文件名",
                        singleLine = true,
                    )
                }
            }

            item(key = "tabs") {
                TabRow(
                    tabs = listOf("基础", "上传", "弹幕预设", "FFmpeg"),
                    selectedTabIndex = activeTab,
                    onTabSelected = { activeTab = it },
                )
            }

            when (activeTab) {
                0 -> {
                    item(key = "basic_card") {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("生成高能弹幕进度条", style = MiuixTheme.textStyles.body2)
                                    Switch(checked = hasHotProgress, onCheckedChange = { hasHotProgress = it })
                                }
                                if (hasHotProgress) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextField(value = hotSample, onValueChange = { hotSample = it }, label = "采样(秒)", singleLine = true, modifier = Modifier.weight(1f))
                                        TextField(value = hotHeight, onValueChange = { hotHeight = it }, label = "高度(px)", singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextField(value = hotColor, onValueChange = { hotColor = it }, label = "默认色", singleLine = true, modifier = Modifier.weight(1f))
                                        TextField(value = hotFillColor, onValueChange = { hotFillColor = it }, label = "填充色", singleLine = true, modifier = Modifier.weight(1f))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("压制完成后自动上传至 B站", style = MiuixTheme.textStyles.body2)
                                    Switch(checked = autoUpload, onCheckedChange = { autoUpload = it })
                                }
                                if (autoUpload) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (appendAid != null) "续传稿件：AV$appendAid $appendTitle" else "新建投稿（点击可选续传）",
                                            style = MiuixTheme.textStyles.footnote1,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(text = "选续传稿件", onClick = { showAppendDialog = true })
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("审核通过后删除源文件", style = MiuixTheme.textStyles.body2)
                                        Switch(checked = removeAfterUploadCheck, onCheckedChange = { removeAfterUploadCheck = it })
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("覆盖已有输出文件", style = MiuixTheme.textStyles.body2)
                                    Switch(checked = overrideFile, onCheckedChange = { overrideFile = it })
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("压制完成后删除源文件", style = MiuixTheme.textStyles.body2)
                                    Switch(checked = removeOrigin, onCheckedChange = { removeOrigin = it })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextField(
                                        value = savePath,
                                        onValueChange = { savePath = it },
                                        label = "自定义保存目录（留空则同源目录）",
                                        useLabelAsPlaceholder = true,
                                        singleLine = true,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(text = "目录", onClick = { pickerTarget = "saveDir" })
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item(key = "upload_card") {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (session.biliUsers.isNotEmpty()) {
                                    Text("上传账号", style = MiuixTheme.textStyles.footnote1)
                                    FilterChipStrip(
                                        options = session.biliUsers.map { "${it.uid}" to it.name.ifBlank { "${it.uid}" } },
                                        selectedKey = "${selectedUid ?: ""}",
                                        onSelect = { selectedUid = it.toLongOrNull() },
                                    )
                                }
                                if (session.videoPresets.isNotEmpty()) {
                                    Text("上传预设", style = MiuixTheme.textStyles.footnote1)
                                    FilterChipStrip(
                                        options = session.videoPresets.map { it.id to it.name },
                                        selectedKey = selectedVideoPresetId,
                                        onSelect = { selectedVideoPresetId = it },
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextField(value = uploadTitle, onValueChange = { uploadTitle = it }, label = "稿件标题模板", singleLine = true, modifier = Modifier.weight(1f))
                                    TextButton(text = "预览", onClick = {
                                        scope.launch {
                                            runCatching { BiliLiveApi.formatBiliTitle(uploadTitle) }
                                                .onSuccess { formattedTitlePreview = it }
                                                .onFailure { onToast(it.message ?: "预览失败") }
                                        }
                                    })
                                }
                                if (formattedTitlePreview.isNotBlank()) {
                                    Text("预览：$formattedTitlePreview", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
                                }
                                TextField(value = uploadTags, onValueChange = { uploadTags = it }, label = "标签（逗号分隔，最多10个）", singleLine = true)
                                TextField(value = uploadDesc, onValueChange = { uploadDesc = it }, label = "简介", maxLines = 4)
                            }
                        }
                    }
                }

                2 -> {
                    item(key = "danmu_card") {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("弹幕样式预设", style = MiuixTheme.textStyles.headline2)
                                if (session.danmuPresets.isNotEmpty()) {
                                    FilterChipStrip(
                                        options = session.danmuPresets.map { it.id to it.name },
                                        selectedKey = selectedDanmuPresetId,
                                        onSelect = { selectedDanmuPresetId = it },
                                    )
                                }
                                val activePreset = session.danmuPresets.find { it.id == selectedDanmuPresetId }
                                Text(
                                    text = activePreset?.config?.toString()?.take(360) ?: "使用服务端默认 DanmakuFactory 预设",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }

                else -> {
                    item(key = "ffmpeg_card") {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("FFmpeg 编码预设", style = MiuixTheme.textStyles.headline2)
                                if (flatFfmpeg.isNotEmpty()) {
                                    FilterChipStrip(
                                        options = flatFfmpeg.map { it.value to it.label },
                                        selectedKey = selectedFfmpegId,
                                        onSelect = { selectedFfmpegId = it },
                                    )
                                }
                                val activeFf = flatFfmpeg.find { it.value == selectedFfmpegId }
                                Text(
                                    text = activeFf?.config?.toString()?.take(360) ?: "使用所选 FFmpeg 编码参数",
                                    style = MiuixTheme.textStyles.footnote2,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "submit_bar") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        text = "预览视频",
                        enabled = videoPath.isNotBlank(),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    val vid = BiliLiveApi.applyVideoId(videoPath.trim())
                                    onPreviewVideo(vid.videoId, videoPath.substringAfterLast('/'), vid.type, null)
                                }.onFailure { onToast(it.message ?: "无法预览视频") }
                            }
                        },
                        modifier = Modifier.weight(0.8f),
                    )
                    TextButton(
                        text = if (busy) "提交中..." else "启动压制任务",
                        enabled = !busy && videoPath.isNotBlank(),
                        onClick = {
                            scope.launch {
                                busy = true
                                val danmaCfg = session.danmuPresets.find { it.id == selectedDanmuPresetId }?.config ?: JsonObject(emptyMap())
                                val ffCfg = flatFfmpeg.find { it.value == selectedFfmpegId }?.config ?: JsonObject(emptyMap())
                                val upCfg = session.videoPresets.find { it.id == selectedVideoPresetId }?.config ?: JsonObject(emptyMap())
                                val body = buildJsonObject {
                                    put("files", buildJsonObject {
                                        put("videoFilePath", videoPath.trim())
                                        put("subtitleFilePath", danmaPath.trim())
                                    })
                                    put("output", outputName.trim().ifBlank { "output.mp4" })
                                    put("options", buildJsonObject {
                                        put("danmaOptions", danmaCfg)
                                        put("ffmpegOptions", ffCfg)
                                        put("hasHotProgress", hasHotProgress)
                                        put("hotProgressOptions", buildJsonObject {
                                            put("interval", hotSample.toIntOrNull() ?: 30)
                                            put("height", hotHeight.toIntOrNull() ?: 60)
                                            put("color", hotColor)
                                            put("fillColor", hotFillColor)
                                        })
                                        put("override", overrideFile)
                                        put("removeOrigin", removeOrigin)
                                        put("saveType", if (savePath.isBlank()) 1 else 2)
                                        if (savePath.isNotBlank()) put("savePath", savePath.trim())
                                        if (autoUpload && selectedUid != null) {
                                            put("uploadOptions", buildJsonObject {
                                                put("upload", true)
                                                put("uid", selectedUid!!)
                                                if (appendAid != null) put("aid", appendAid!!)
                                                put("config", upCfg)
                                                put("removeOriginAfterUploadCheck", removeAfterUploadCheck)
                                            })
                                        }
                                    })
                                }
                                runCatching {
                                    BiliLiveApi.submitBurn(body)
                                    onToast("压制任务已加入队列")
                                }.onFailure { onToast(it.message ?: "提交压制失败") }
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
        show = pickerTarget != null,
        title = when (pickerTarget) {
            "danma" -> "选择弹幕文件 (.xml / .ass)"
            "saveDir" -> "选择保存目录"
            else -> "选择视频文件"
        },
        exts = when (pickerTarget) {
            "danma" -> "xml|ass"
            "video" -> "mp4|flv|mkv|ts|webm|mov"
            else -> null
        },
        directoryOnly = pickerTarget == "saveDir",
        onDismiss = { pickerTarget = null },
        onPicked = { picked ->
            when (pickerTarget) {
                "video" -> {
                    videoPath = picked
                    outputName = picked.substringAfterLast('/').substringBeforeLast('.') + "_压制.mp4"
                }
                "danma" -> danmaPath = picked
                "saveDir" -> savePath = picked
            }
        },
    )

    if (showAppendDialog && selectedUid != null) {
        AppendArchivePickerDialog(
            uid = selectedUid!!,
            onDismiss = { showAppendDialog = false },
            onSelect = { arc ->
                appendAid = arc.aid
                appendTitle = arc.title
                showAppendDialog = false
            },
            onToast = onToast,
        )
    }
}

@Composable
fun ToolBiliUploadScreen(
    session: AppSessionState,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val parts = remember { mutableStateListOf<Pair<String, String>>() } // path to title
    var selectedUid by remember { mutableStateOf(session.activeUid ?: session.biliUsers.firstOrNull()?.uid) }
    var selectedPresetId by remember { mutableStateOf(session.videoPresets.firstOrNull()?.id ?: "default") }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("直播回放") }
    var copyright by remember { mutableIntStateOf(1) }
    var source by remember { mutableStateOf("") }
    var tid by remember { mutableStateOf("171") }
    var noReprint by remember { mutableStateOf(false) }
    var removeOriginAfterCheck by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var showAppendDialog by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPresetId, session.videoPresets) {
        val cfg = session.videoPresets.find { it.id == selectedPresetId }?.config ?: return@LaunchedEffect
        cfg["title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }?.let { if (title.isBlank()) title = it }
        cfg["desc"]?.jsonPrimitive?.contentOrNull?.let { if (desc.isBlank()) desc = it }
        cfg["tid"]?.jsonPrimitive?.contentOrNull?.let { tid = it }
    }

    fun doUpload(appendVid: Long? = null) {
        if (selectedUid == null) {
            onToast("请先在「我的 → 账号管理」登录 B站账号")
            return
        }
        if (parts.isEmpty()) {
            onToast("请至少添加一个上传视频")
            return
        }
        scope.launch {
            busy = true
            val presetBase = session.videoPresets.find { it.id == selectedPresetId }?.config?.toMutableMap() ?: mutableMapOf()
            presetBase["title"] = JsonPrimitive(title.ifBlank { parts.first().second })
            presetBase["desc"] = JsonPrimitive(desc)
            presetBase["copyright"] = JsonPrimitive(copyright)
            if (copyright == 2) presetBase["source"] = JsonPrimitive(source)
            presetBase["tid"] = JsonPrimitive(tid.toIntOrNull() ?: 171)
            presetBase["tag"] = buildJsonArray {
                tagsText.split(",", "，").map { it.trim() }.filter { it.isNotBlank() }.take(10).forEach { add(JsonPrimitive(it)) }
            }
            presetBase["noReprint"] = JsonPrimitive(if (noReprint) 1 else 0)
            val cfgObj = JsonObject(presetBase)

            runCatching {
                if (appendVid == null) BiliLiveApi.validBiliUploadParams(cfgObj)
                BiliLiveApi.uploadToBili(
                    buildJsonObject {
                        put("uid", selectedUid!!)
                        if (appendVid != null) put("vid", appendVid)
                        put("videos", buildJsonArray {
                            parts.forEach { (p, t) ->
                                add(buildJsonObject {
                                    put("path", p)
                                    put("title", t)
                                })
                            }
                        })
                        put("config", cfgObj)
                        put("options", buildJsonObject {
                            put("removeOriginAfterUploadCheck", removeOriginAfterCheck)
                        })
                    },
                )
                onToast(if (appendVid == null) "B站上传任务已加入队列" else "续传任务 (AV$appendVid) 已加入队列")
            }.onFailure { onToast(it.message ?: "上传提交失败") }
            busy = false
        }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "B站上传与续传",
                subtitle = "已添加 ${parts.size} 个分P",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { showPicker = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "添加视频", tint = MiuixTheme.colorScheme.primary)
                    }
                },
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
            item(key = "video_list_header") {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("待上传分P列表 (${parts.size})", style = MiuixTheme.textStyles.headline2)
                        TextButton(text = "添加视频", onClick = { showPicker = true }, colors = ButtonDefaults.textButtonColorsPrimary())
                    }
                    if (parts.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("点击「添加视频」从服务器目录选取待上传录播文件", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }

            itemsIndexed(parts) { idx, (path, partTitle) ->
                Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("P${idx + 1} · ${path.substringAfterLast('/')}", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    TextField(
                        value = partTitle,
                        onValueChange = { parts[idx] = path to it },
                        label = "分P标题",
                        singleLine = true,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = {
                            if (idx > 0) {
                                val t = parts[idx - 1]; parts[idx - 1] = parts[idx]; parts[idx] = t
                            }
                        }) { Icon(Icons.Rounded.ArrowUpward, null) }
                        IconButton(onClick = {
                            if (idx < parts.lastIndex) {
                                val t = parts[idx + 1]; parts[idx + 1] = parts[idx]; parts[idx] = t
                            }
                        }) { Icon(Icons.Rounded.ArrowDownward, null) }
                        IconButton(onClick = { parts.removeAt(idx) }) { Icon(Icons.Rounded.Delete, null, tint = StatusColors.ErrorRed) }
                    }
                }
            }

            item(key = "meta_form") {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("稿件与预设配置", style = MiuixTheme.textStyles.headline2)
                        if (session.biliUsers.isNotEmpty()) {
                            FilterChipStrip(
                                options = session.biliUsers.map { "${it.uid}" to it.name.ifBlank { "${it.uid}" } },
                                selectedKey = "${selectedUid ?: ""}",
                                onSelect = { selectedUid = it.toLongOrNull() },
                            )
                        }
                        if (session.videoPresets.isNotEmpty()) {
                            FilterChipStrip(
                                options = session.videoPresets.map { it.id to it.name },
                                selectedKey = selectedPresetId,
                                onSelect = { selectedPresetId = it },
                            )
                        }
                        TextField(value = title, onValueChange = { title = it }, label = "稿件标题", singleLine = true)
                        FilterChipStrip(
                            options = listOf("1" to "自制", "2" to "转载"),
                            selectedKey = "$copyright",
                            onSelect = { copyright = it.toIntOrNull() ?: 1 },
                        )
                        if (copyright == 2) {
                            TextField(value = source, onValueChange = { source = it }, label = "转载来源 URL", singleLine = true)
                        }
                        TextField(value = tid, onValueChange = { tid = it }, label = "分区 ID (tid，如 171 电子竞技 / 138 搞笑)", singleLine = true)
                        TextField(value = tagsText, onValueChange = { tagsText = it }, label = "标签（逗号分隔）", singleLine = true)
                        TextField(value = desc, onValueChange = { desc = it }, label = "简介", maxLines = 4)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("禁止未经授权转载", style = MiuixTheme.textStyles.body2)
                            Switch(checked = noReprint, onCheckedChange = { noReprint = it })
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("审核通过后删除源文件", style = MiuixTheme.textStyles.body2)
                            Switch(checked = removeOriginAfterCheck, onCheckedChange = { removeOriginAfterCheck = it })
                        }
                    }
                }
            }

            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(
                        text = "续传已有稿件",
                        enabled = !busy && parts.isNotEmpty() && selectedUid != null,
                        onClick = { showAppendDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = if (busy) "提交中..." else "立即上传",
                        enabled = !busy && parts.isNotEmpty(),
                        onClick = { doUpload(null) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = showPicker,
        title = "选择待上传视频",
        exts = "mp4|flv|mkv|webm|mov",
        onDismiss = { showPicker = false },
        onPicked = { picked ->
            val defaultName = picked.substringAfterLast('/').substringBeforeLast('.')
            parts.add(picked to defaultName)
            if (title.isBlank()) title = defaultName
        },
    )

    if (showAppendDialog && selectedUid != null) {
        AppendArchivePickerDialog(
            uid = selectedUid!!,
            onDismiss = { showAppendDialog = false },
            onSelect = { arc ->
                showAppendDialog = false
                doUpload(arc.aid)
            },
            onToast = onToast,
        )
    }
}

@Composable
private fun AppendArchivePickerDialog(
    uid: Long,
    onDismiss: () -> Unit,
    onSelect: (BiliArchiveItem) -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var keyword by remember { mutableStateOf("") }
    var archives by remember { mutableStateOf<List<BiliArchiveItem>>(emptyList()) }

    suspend fun search() {
        runCatching { BiliLiveApi.getBiliArchives(uid, pn = 1, ps = 15, keyword = keyword) }
            .onSuccess { archives = it }
            .onFailure { onToast(it.message ?: "获取稿件列表失败") }
    }

    LaunchedEffect(uid) { search() }

    WindowDialog(
        show = true,
        title = "选择续传稿件",
        summary = "从当前 B站账号已有稿件中追加分P",
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextField(value = keyword, onValueChange = { keyword = it }, label = "搜索稿件标题", singleLine = true, modifier = Modifier.weight(1f))
                TextButton(text = "搜索", onClick = { scope.launch { search() } }, colors = ButtonDefaults.textButtonColorsPrimary())
            }
            LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(archives, key = { it.aid }) { arc ->
                    Card(insideMargin = PaddingValues(10.dp), modifier = Modifier.fillMaxWidth(), onClick = { onSelect(arc) }) {
                        Text(arc.title, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text("AV${arc.aid} · ${arc.bvid} · ${arc.stateDesc}", style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            TextButton(text = "取消", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
        }
    }
}
