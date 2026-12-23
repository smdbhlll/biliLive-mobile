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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.VideoParseResponse
import com.bililive.mobile.data.VideoSubItem
import com.bililive.mobile.data.VideoSubStatusResponse
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.PlatformPill
import com.bililive.mobile.ui.components.ServerFilePickerDialog
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ToolBiliDownloadScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("") }
    var parsed by remember { mutableStateOf<VideoParseResponse?>(null) }
    val selectedParts = remember { mutableStateListOf<String>() }
    var selectedRes by remember { mutableStateOf("") }
    var savePath by remember { mutableStateOf("") }
    var downloadDanmu by remember { mutableStateOf(true) }
    var onlyAudio by remember { mutableStateOf(false) }
    var overrideFile by remember { mutableStateOf(true) }
    var showDirPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { SubPageTopBar(title = "录播下载", subtitle = "支持 B站 / 斗鱼 / 虎牙 / 快手 / 抖音", onBack = onBack) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextField(value = urlInput, onValueChange = { urlInput = it }, label = "粘贴视频或录播链接 (BV号 / 斗鱼 / 虎牙 / 快手 / 抖音)", singleLine = true)
                        TextButton(
                            text = if (busy) "解析中..." else "解析链接",
                            enabled = !busy && urlInput.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching { BiliLiveApi.parseVideoUrl(urlInput.trim()) }
                                        .onSuccess { res ->
                                            parsed = res
                                            selectedRes = res.resolutions.firstOrNull()?.value ?: ""
                                            selectedParts.clear()
                                            selectedParts.addAll(res.parts.map { it.partId })
                                            onToast("解析成功：${res.title} (${res.parts.size} 分P)")
                                        }.onFailure { onToast(it.message ?: "链接解析失败") }
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }

            parsed?.let { info ->
                item {
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                PlatformPill(info.platform)
                                Text(info.title, style = MiuixTheme.textStyles.headline2, modifier = Modifier.weight(1f))
                            }
                            if (info.resolutions.isNotEmpty()) {
                                Text("清晰度", style = MiuixTheme.textStyles.footnote1)
                                FilterChipStrip(info.resolutions.map { it.value to it.label }, selectedRes, { selectedRes = it })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("同时下载 XML 弹幕", style = MiuixTheme.textStyles.body2)
                                Switch(checked = downloadDanmu, onCheckedChange = { downloadDanmu = it })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("仅下载音频 (B站)", style = MiuixTheme.textStyles.body2)
                                Switch(checked = onlyAudio, onCheckedChange = { onlyAudio = it })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("覆盖已有文件", style = MiuixTheme.textStyles.body2)
                                Switch(checked = overrideFile, onCheckedChange = { overrideFile = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                TextField(value = savePath, onValueChange = { savePath = it }, label = "保存目录", singleLine = true, modifier = Modifier.weight(1f))
                                TextButton("目录", { showDirPicker = true })
                            }
                        }
                    }
                }

                items(info.parts, key = { it.partId }) { part ->
                    val checked = selectedParts.contains(part.partId)
                    Card(
                        insideMargin = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { if (checked) selectedParts.remove(part.partId) else selectedParts.add(part.partId) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Checkbox(state = ToggleableState(checked), onClick = { if (checked) selectedParts.remove(part.partId) else selectedParts.add(part.partId) })
                            Text(part.name, style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
                        }
                    }
                }

                item {
                    TextButton(
                        text = "下载已选 (${selectedParts.size}) 分P",
                        enabled = !busy && selectedParts.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                busy = true
                                var ok = 0
                                for (part in info.parts.filter { selectedParts.contains(it.partId) }) {
                                    runCatching {
                                        BiliLiveApi.downloadVideo(buildJsonObject {
                                            put("id", part.partId)
                                            put("platform", info.platform)
                                            put("savePath", savePath)
                                            put("filename", part.name)
                                            if (selectedRes.isNotBlank()) put("resolution", selectedRes)
                                            if (part.extra != null) put("extra", part.extra)
                                            put("danmu", if (downloadDanmu) "xml" else "none")
                                            put("override", overrideFile)
                                            put("onlyAudio", onlyAudio)
                                        })
                                        ok++
                                    }
                                }
                                onToast("已添加 $ok 个下载任务至队列")
                                busy = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    ServerFilePickerDialog(
        show = showDirPicker,
        title = "选择下载保存目录",
        directoryOnly = true,
        onDismiss = { showDirPicker = false },
        onPicked = { savePath = it },
    )
}

@Composable
fun ToolVideoSubscribeScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var subs by remember { mutableStateOf<List<VideoSubItem>>(emptyList()) }
    var status by remember { mutableStateOf<VideoSubStatusResponse?>(null) }
    var urlInput by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    suspend fun loadAll() {
        runCatching { BiliLiveApi.listVideoSubs() }.onSuccess { subs = it }
        runCatching { BiliLiveApi.getVideoSubStatus() }.onSuccess { status = it }
    }

    LaunchedEffect(Unit) { loadAll() }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "录播订阅",
                subtitle = "活跃 ${status?.activeCount ?: 0} / 总计 ${status?.totalCount ?: subs.size}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { scope.launch { loadAll() } }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MiuixTheme.colorScheme.primary)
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
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("自动扫描状态", style = MiuixTheme.textStyles.headline2)
                            Text(
                                text = "上次扫描：${Formatters.dateTime(status?.lastScanTime)} · 间隔 ${status?.intervalMinutes ?: 30} 分钟",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        TextButton(
                            text = "立即全扫",
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        BiliLiveApi.checkAllVideoSubs()
                                        onToast("已触发全部订阅扫描")
                                        loadAll()
                                    }.onFailure { onToast(it.message ?: "触发失败") }
                                }
                            },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextField(value = urlInput, onValueChange = { urlInput = it }, label = "斗鱼/虎牙直播间或 B站合集链接", singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(
                            text = if (busy) "解析中" else "订阅",
                            enabled = !busy && urlInput.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    runCatching {
                                        val parsed = BiliLiveApi.parseSubUrl(urlInput.trim())
                                        BiliLiveApi.addVideoSub(parsed)
                                        urlInput = ""
                                        loadAll()
                                        onToast("订阅已添加")
                                    }.onFailure { onToast(it.message ?: "订阅添加失败") }
                                    busy = false
                                }
                            },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }

            if (subs.isEmpty()) {
                item { EmptyPlaceholderCard("暂无录播订阅", "输入斗鱼/虎牙直播间或 B站合集链接即可自动跟踪更新并下载") }
            }

            items(subs, key = { it.id }) { sub ->
                val subStat = status?.items?.find { it.id == sub.id }
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            PlatformPill(sub.platform)
                            Text(sub.name.ifBlank { sub.roomId }, style = MiuixTheme.textStyles.headline2)
                        }
                        Switch(
                            checked = sub.enable,
                            onCheckedChange = { nextEnable ->
                                scope.launch {
                                    runCatching {
                                        BiliLiveApi.updateVideoSub(buildJsonObject {
                                            put("id", sub.id)
                                            put("name", sub.name)
                                            put("platform", sub.platform)
                                            put("subId", sub.subId)
                                            put("roomId", sub.roomId)
                                            put("enable", nextEnable)
                                            put("options", sub.options)
                                        })
                                        loadAll()
                                    }.onFailure { onToast(it.message ?: "切换失败") }
                                }
                            },
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "已记录 ${subStat?.recordedCount ?: 0} 条 · 上次检查 ${Formatters.dateTime(subStat?.lastScanTime)}",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    if (!subStat?.lastError.isNullOrBlank()) {
                        Text("异常：${subStat?.lastError}", style = MiuixTheme.textStyles.footnote2, color = StatusColors.ErrorRed)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            text = "立即检查",
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        BiliLiveApi.checkVideoSub(sub.id)
                                        onToast("已触发检查 ${sub.name}")
                                        loadAll()
                                    }.onFailure { onToast(it.message ?: "检查失败") }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton(
                            text = "删除订阅",
                            onClick = {
                                scope.launch {
                                    runCatching {
                                        BiliLiveApi.removeVideoSub(sub.id)
                                        loadAll()
                                        onToast("已删除订阅")
                                    }.onFailure { onToast(it.message ?: "删除失败") }
                                }
                            },
                            modifier = Modifier.weight(0.8f),
                            colors = ButtonDefaults.textButtonColors(color = StatusColors.ErrorRed.copy(alpha = 0.14f), textColor = StatusColors.ErrorRed),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ToolFileSyncScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val files = remember { mutableStateListOf<String>() }
    var provider by remember { mutableStateOf("baiduPCS") }
    var driveType by remember { mutableStateOf("backup") }
    var targetPath by remember { mutableStateOf("/biliLive") }
    var removeOrigin by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = { SubPageTopBar(title = "网盘文件同步", subtitle = "百度 / 阿里 / AList / 123 / 夸克", onBack = onBack) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("目标云盘", style = MiuixTheme.textStyles.headline2)
                        FilterChipStrip(
                            options = listOf(
                                "baiduPCS" to "百度网盘",
                                "aliyunpan" to "阿里云盘",
                                "alist" to "AList",
                                "pan123" to "123网盘",
                                "quark" to "夸克网盘",
                            ),
                            selectedKey = provider,
                            onSelect = { provider = it },
                        )
                        if (provider == "aliyunpan") {
                            FilterChipStrip(listOf("backup" to "备份盘", "resource" to "资源库"), driveType, { driveType = it })
                        }
                        TextField(value = targetPath, onValueChange = { targetPath = it }, label = "网盘目标路径", singleLine = true)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("同步成功后删除服务器源文件", style = MiuixTheme.textStyles.body2)
                            Switch(checked = removeOrigin, onCheckedChange = { removeOrigin = it })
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
                    TextButton("添加文件", { showPicker = true }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = if (busy) "提交中..." else "开始同步 (${files.size})",
                        enabled = !busy && files.isNotEmpty(),
                        onClick = {
                            scope.launch {
                                busy = true
                                var ok = 0
                                for (f in files) {
                                    runCatching {
                                        BiliLiveApi.submitFileSync(buildJsonObject {
                                            put("file", f)
                                            put("type", provider)
                                            put("targetPath", targetPath.trim())
                                            if (provider == "aliyunpan") put("aliyunpanDriveType", driveType)
                                            put("options", buildJsonObject { put("removeOrigin", removeOrigin) })
                                        })
                                        ok++
                                    }
                                }
                                onToast("已提交 $ok 个文件同步任务")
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
        show = showPicker,
        title = "选择待同步文件",
        onDismiss = { showPicker = false },
        onPicked = { files.add(it) },
    )
}
