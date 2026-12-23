package com.bililive.mobile.ui.screens.queue

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.FileBrowserItem
import com.bililive.mobile.data.FileBrowserResponse
import com.bililive.mobile.data.TaskItem
import com.bililive.mobile.ui.components.CompactCollapsibleTopBar
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.io.File
import java.util.Locale

@Composable
fun QueueAndFilesScreen(
    contentBottomPadding: PaddingValues,
    onPlayVideo: (videoId: String, title: String, videoType: String, danmaId: String?) -> Unit,
    onPreviewDanmaku: (filepath: String) -> Unit,
    onToast: (String) -> Unit,
    previewTasks: List<TaskItem>? = null,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val queueListState = rememberLazyListState()
    val filesListState = rememberLazyListState()

    Scaffold(
        topBar = {
            CompactCollapsibleTopBar(
                title = if (selectedTab == 0) "任务队列" else "文件浏览器",
                subtitle = if (selectedTab == 0) "压制 / 上传 / 下载 / 同步队列实时管控" else "浏览服务器录制目录、播片与预览弹幕",
                listState = if (selectedTab == 0) queueListState else filesListState,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding()),
        ) {
            TabRow(
                tabs = listOf("任务队列", "文件浏览器"),
                selectedTabIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            if (selectedTab == 0) {
                TaskQueueContent(
                    listState = queueListState,
                    bottomPadding = contentBottomPadding.calculateBottomPadding(),
                    onToast = onToast,
                    previewTasks = previewTasks,
                )
            } else {
                FileBrowserContent(
                    listState = filesListState,
                    bottomPadding = contentBottomPadding.calculateBottomPadding(),
                    onPlayVideo = onPlayVideo,
                    onPreviewDanmaku = onPreviewDanmaku,
                    onToast = onToast,
                )
            }
        }
    }
}

@Composable
private fun TaskQueueContent(
    listState: LazyListState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onToast: (String) -> Unit,
    previewTasks: List<TaskItem>? = null,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var tasks by remember { mutableStateOf(previewTasks ?: emptyList()) }
    var typeFilter by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("") }
    var interruptDialogTask by remember { mutableStateOf<TaskItem?>(null) }
    var extraPartTask by remember { mutableStateOf<TaskItem?>(null) }
    var editPartNameTask by remember { mutableStateOf<TaskItem?>(null) }

    suspend fun loadTasks() {
        if (previewTasks != null) return
        runCatching {
            BiliLiveApi.getTasks(
                type = typeFilter.ifBlank { null },
                status = statusFilter.ifBlank { null },
                page = 1,
                pageSize = 100,
            )
        }.onSuccess { resp ->
            tasks = resp.list
        }
    }

    LaunchedEffect(typeFilter, statusFilter) {
        if (previewTasks != null) return@LaunchedEffect
        loadTasks()
        while (true) {
            delay(2000L)
            loadTasks()
        }
    }

    val parentTasks = remember(tasks) { tasks.filter { it.pid.isNullOrBlank() } }
    val childrenMap = remember(tasks) { tasks.filter { !it.pid.isNullOrBlank() }.groupBy { it.pid!! } }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottomPadding + 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChipStrip(
                    options = listOf(
                        "" to "全部类型",
                        "ffmpeg" to "压制/转码",
                        "bili" to "B站上传",
                        "danmu" to "弹幕",
                        "biliDownload" to "录播下载",
                        "sync" to "网盘同步",
                    ),
                    selectedKey = typeFilter,
                    onSelect = { typeFilter = it },
                )
                FilterChipStrip(
                    options = listOf(
                        "" to "全部状态",
                        "running" to "运行中",
                        "pending" to "排队中",
                        "paused" to "已暂停",
                        "completed" to "已完成",
                        "error" to "失败",
                    ),
                    selectedKey = statusFilter,
                    onSelect = { statusFilter = it },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        text = "清除已结束记录",
                        onClick = {
                            scope.launch {
                                val doneIds = tasks
                                    .filter { it.status in listOf("completed", "error", "canceled") }
                                    .map { it.taskId }
                                if (doneIds.isEmpty()) {
                                    onToast("没有可清除的已完成记录")
                                } else {
                                    runCatching {
                                        BiliLiveApi.removeTasksBatch(doneIds)
                                        loadTasks()
                                        onToast("已清除 ${doneIds.size} 条记录")
                                    }.onFailure { onToast(it.message ?: "清除失败") }
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = "全部暂停",
                        onClick = {
                            scope.launch {
                                val running = tasks.filter { it.status == "running" }
                                running.forEach { runCatching { BiliLiveApi.taskAction(it.taskId, "pause") } }
                                loadTasks()
                                onToast("已请求暂停 ${running.size} 个任务")
                            }
                        },
                        modifier = Modifier.weight(0.75f),
                    )
                }
            }
        }

        if (parentTasks.isEmpty()) {
            item(key = "empty") {
                EmptyPlaceholderCard("当前任务队列为空", "从工具箱提交压制、切片、下载、上传或同步任务后将在此实时显示进度", Icons.Rounded.Queue)
            }
        }

        items(parentTasks, key = { it.taskId }) { task ->
            val children = childrenMap[task.taskId].orEmpty()
            TaskQueueCard(
                task = task,
                children = children,
                onAction = { act ->
                    if (act == "kill" && task.type == "ffmpeg" && task.status == "running") {
                        interruptDialogTask = task
                    } else if (act == "download") {
                        scope.launch {
                            runCatching {
                                val fid = BiliLiveApi.getTaskDownloadId(task.taskId)
                                val dest = File(context.getExternalFilesDir(null), "${task.name.ifBlank { task.taskId }}.mp4").absolutePath
                                val res = RustCore.downloadFile(RustCore.downloadUrl(fid), dest)
                                if (res.ok) onToast("已下载到 $dest") else onToast(res.error ?: "下载失败")
                            }.onFailure { onToast(it.message ?: "下载失败") }
                        }
                    } else {
                        scope.launch {
                            runCatching {
                                BiliLiveApi.taskAction(task.taskId, act)
                                loadTasks()
                            }.onFailure { onToast(it.message ?: "任务操作失败") }
                        }
                    }
                },
                onAddExtraPart = { extraPartTask = task },
                onEditPartName = { editPartNameTask = it },
            )
        }
    }

    interruptDialogTask?.let { task ->
        WindowDialog(
            show = true,
            title = "停止 FFmpeg 任务",
            summary = "选择“优雅中断”可保存已压制进度，或“强制终止”立即杀死进程。",
            onDismissRequest = { interruptDialogTask = null },
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    text = "强制终止",
                    onClick = {
                        interruptDialogTask = null
                        scope.launch {
                            runCatching { BiliLiveApi.taskAction(task.taskId, "kill"); loadTasks() }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(
                        color = StatusColors.ErrorRed.copy(alpha = 0.14f),
                        textColor = StatusColors.ErrorRed,
                    ),
                )
                TextButton(
                    text = "优雅中断",
                    onClick = {
                        interruptDialogTask = null
                        scope.launch {
                            runCatching { BiliLiveApi.taskAction(task.taskId, "interrupt"); loadTasks() }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }

    extraPartTask?.let { task ->
        var filePath by remember { mutableStateOf("") }
        var partName by remember { mutableStateOf("") }
        WindowDialog(
            show = true,
            title = "追加上传分P",
            summary = task.name,
            onDismissRequest = { extraPartTask = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(value = filePath, onValueChange = { filePath = it }, label = "服务器视频文件路径", singleLine = true)
                TextField(value = partName, onValueChange = { partName = it }, label = "分P标题", singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "取消", onClick = { extraPartTask = null }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "添加分P",
                        enabled = filePath.isNotBlank(),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    BiliLiveApi.addExtraVideoTask(task.taskId, filePath.trim(), partName.trim())
                                    extraPartTask = null
                                    loadTasks()
                                    onToast("已追加分P")
                                }.onFailure { onToast(it.message ?: "追加失败") }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
            }
        }
    }

    editPartNameTask?.let { child ->
        var partName by remember { mutableStateOf(child.name) }
        WindowDialog(
            show = true,
            title = "修改分P标题",
            onDismissRequest = { editPartNameTask = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(value = partName, onValueChange = { partName = it }, label = "新分P标题", singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(text = "取消", onClick = { editPartNameTask = null }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "保存",
                        onClick = {
                            scope.launch {
                                runCatching {
                                    BiliLiveApi.editVideoPartName(child.taskId, partName.trim())
                                    editPartNameTask = null
                                    loadTasks()
                                    onToast("分P标题已修改")
                                }.onFailure { onToast(it.message ?: "修改失败") }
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
fun TaskQueueCard(
    task: TaskItem,
    children: List<TaskItem>,
    onAction: (String) -> Unit,
    onAddExtraPart: () -> Unit,
    onEditPartName: (TaskItem) -> Unit,
) {
    val statusColor = when (task.status) {
        "running" -> MiuixTheme.colorScheme.primary
        "completed" -> StatusColors.RecordingGreen
        "error" -> StatusColors.ErrorRed
        "paused" -> StatusColors.WarningAmber
        else -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val statusText = when (task.status) {
        "running" -> "运行中"
        "pending" -> "排队中"
        "paused" -> "已暂停"
        "completed" -> "已完成"
        "error" -> "失败"
        "canceled" -> "已取消"
        else -> task.status
    }
    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = task.name.ifBlank { task.taskId },
                style = MiuixTheme.textStyles.headline2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            StatusPill(text = statusText, color = statusColor, showDot = task.status == "running")
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = (task.progress / 100.0).toFloat().coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = listOf(task.type, task.progressMessage, task.fileSize?.let { Formatters.fileSize(it) } ?: "")
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = MiuixTheme.textStyles.footnote2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = String.format(Locale.US, "%.1f%%", task.progress),
                style = MiuixTheme.textStyles.footnote2,
                fontWeight = FontWeight.SemiBold,
                color = statusColor,
            )
        }
        if (!task.error.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(task.error, color = StatusColors.ErrorRed, fontSize = 12.sp, maxLines = 3)
        }
        if (children.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            children.forEach { child ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onEditPartName(child) }
                        .padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "↳ ${child.name}",
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = String.format(Locale.US, "%.0f%%", child.progress),
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (task.status) {
                "pending" -> TextButton("启动", { onAction("start") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                "running" -> {
                    TextButton("暂停", { onAction("pause") }, modifier = Modifier.weight(1f))
                    TextButton("停止", { onAction("kill") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColors(color = StatusColors.ErrorRed.copy(alpha = 0.14f), textColor = StatusColors.ErrorRed))
                }
                "paused" -> {
                    TextButton("继续", { onAction("resume") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                    TextButton("取消", { onAction("kill") }, modifier = Modifier.weight(1f))
                }
                "error" -> {
                    TextButton("重试", { onAction("restart") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                    TextButton("移除", { onAction("removeRecord") }, modifier = Modifier.weight(1f))
                }
                else -> {
                    if (task.type == "ffmpeg" && task.status == "completed") {
                        TextButton("下载", { onAction("download") }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                        TextButton("删文件", { onAction("removeFile") }, modifier = Modifier.weight(0.8f))
                    }
                    TextButton("清除", { onAction("removeRecord") }, modifier = Modifier.weight(0.8f))
                }
            }
            if (task.type == "bili" && task.status in listOf("running", "pending")) {
                TextButton("加分P", onAddExtraPart, modifier = Modifier.weight(0.85f))
            }
        }
    }
}

@Composable
private fun FileBrowserContent(
    listState: LazyListState,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onPlayVideo: (videoId: String, title: String, videoType: String, danmaId: String?) -> Unit,
    onPreviewDanmaku: (filepath: String) -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var resp by remember { mutableStateOf(FileBrowserResponse()) }
    var currentPath by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    val selectedPaths = remember { mutableStateListOf<String>() }

    suspend fun loadDir(path: String = currentPath) {
        loading = true
        runCatching { BiliLiveApi.listBrowserFiles(path.ifBlank { null }) }
            .onSuccess {
                resp = it
                currentPath = it.currentPath
                selectedPaths.clear()
            }.onFailure { onToast(it.message ?: "读取服务器目录失败") }
        loading = false
    }

    LaunchedEffect(Unit) { loadDir("") }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottomPadding + 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "nav_bar") {
            Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!resp.parentPath.isNullOrBlank() && resp.currentPath != resp.rootPath) {
                        IconButton(onClick = { scope.launch { loadDir(resp.parentPath!!) } }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "上级目录")
                        }
                    }
                    Text(
                        text = resp.currentPath.ifBlank { "录制根目录" },
                        style = MiuixTheme.textStyles.footnote1,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { scope.launch { loadDir(currentPath) } }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = MiuixTheme.colorScheme.primary)
                    }
                }
                if (resp.deleteEnabled && selectedPaths.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        text = "批量删除已选 (${selectedPaths.size})",
                        onClick = {
                            scope.launch {
                                var deleted = 0
                                selectedPaths.toList().forEach { p ->
                                    runCatching { BiliLiveApi.deleteBrowserFile(p); deleted++ }
                                }
                                onToast("已删除 $deleted 个文件")
                                loadDir(currentPath)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(
                            color = StatusColors.ErrorRed,
                            textColor = Color.White,
                        ),
                    )
                }
            }
        }

        if (resp.list.isEmpty() && !loading) {
            item { EmptyPlaceholderCard("目录为空", "当前录制目录下没有视频或弹幕文件") }
        }

        items(resp.list, key = { it.path }) { item ->
            FileRowCard(
                item = item,
                deleteEnabled = resp.deleteEnabled,
                selected = selectedPaths.contains(item.path),
                onToggleSelect = {
                    if (selectedPaths.contains(item.path)) selectedPaths.remove(item.path)
                    else selectedPaths.add(item.path)
                },
                onOpen = {
                    if (item.type == "directory") {
                        scope.launch { loadDir(item.path) }
                    } else if (item.canPlay) {
                        scope.launch {
                            runCatching {
                                val applied = BiliLiveApi.applyVideoId(item.path)
                                val danma = runCatching { BiliLiveApi.getDanmaFileForVideo(item.path) }.getOrNull()
                                onPlayVideo(applied.videoId, item.name, applied.type, danma?.danmaFileId)
                            }.onFailure { onToast(it.message ?: "无法打开视频") }
                        }
                    } else if (item.canPreviewDanma) {
                        onPreviewDanmaku(item.path)
                    }
                },
                onDownload = {
                    scope.launch {
                        runCatching {
                            val fid = BiliLiveApi.requestFileDownload(item.path)
                            val dest = File(context.getExternalFilesDir(null), item.name).absolutePath
                            val r = RustCore.downloadFile(RustCore.downloadUrl(fid), dest)
                            if (r.ok) onToast("已下载：$dest") else onToast(r.error ?: "下载失败")
                        }.onFailure { onToast(it.message ?: "下载失败") }
                    }
                },
                onDelete = {
                    scope.launch {
                        runCatching {
                            BiliLiveApi.deleteBrowserFile(item.path)
                            onToast("已删除 ${item.name}")
                            loadDir(currentPath)
                        }.onFailure { onToast(it.message ?: "删除失败") }
                    }
                },
            )
        }
    }
}

@Composable
private fun FileRowCard(
    item: FileBrowserItem,
    deleteEnabled: Boolean,
    selected: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDir = item.type == "directory"
    val icon = when {
        isDir -> Icons.Rounded.Folder
        item.canPlay -> Icons.Rounded.Movie
        item.canPreviewDanma -> Icons.Rounded.Subtitles
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
    Card(insideMargin = PaddingValues(12.dp), modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (deleteEnabled && item.canDelete && !isDir) {
                Checkbox(state = ToggleableState(selected), onClick = onToggleSelect)
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDir) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(item.name, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!isDir) {
                    Text(
                        text = "${Formatters.fileSize(item.size)} · ${Formatters.dateTime(item.mtime)}",
                        style = MiuixTheme.textStyles.footnote2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (!isDir) {
                if (item.canPlay || item.canPreviewDanma) {
                    IconButton(onClick = onOpen) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "打开", tint = MiuixTheme.colorScheme.primary)
                    }
                }
                IconButton(onClick = onDownload) {
                    Icon(Icons.Rounded.Download, contentDescription = "下载", tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
                if (deleteEnabled && item.canDelete) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Rounded.Delete, contentDescription = "删除", tint = StatusColors.ErrorRed)
                    }
                }
            }
        }
    }
}
