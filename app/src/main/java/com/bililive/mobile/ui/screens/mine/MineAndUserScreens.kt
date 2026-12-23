package com.bililive.mobile.ui.screens.mine

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.data.AppSessionState
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.BiliUserItem
import com.bililive.mobile.data.CheckUpdateResult
import com.bililive.mobile.data.DouyuUserItem
import com.bililive.mobile.ui.components.CompactCollapsibleTopBar
import com.bililive.mobile.ui.components.EmptyPlaceholderCard
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.Formatters
import com.bililive.mobile.ui.components.QrCodeImage
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.navigation.AppScreen
import com.bililive.mobile.ui.theme.AppDarkMode
import com.bililive.mobile.ui.theme.AppPalette
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.io.File

@Composable
fun MineHubScreen(
    contentBottomPadding: PaddingValues,
    session: AppSessionState,
    onNavigate: (AppScreen) -> Unit,
    onLogout: () -> Unit,
) {
    val activeUser = session.biliUsers.find { it.uid == session.activeUid } ?: session.biliUsers.firstOrNull()
    val listState = rememberLazyListState()

    Scaffold(
        topBar = {
            CompactCollapsibleTopBar(
                title = "我的与设置",
                subtitle = session.serverUrl,
                listState = listState,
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
            item(key = "server_card") {
                Card(
                    colors = CardDefaults.defaultColors(color = MiuixTheme.colorScheme.primary),
                    insideMargin = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeUser?.name?.ifBlank { "biliLive-tools 服务端" } ?: "biliLive-tools 服务端",
                                color = MiuixTheme.colorScheme.onPrimary,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${session.serverUrl} · v${session.serverVersion.ifBlank { "4.3.0" }}",
                                color = MiuixTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                fontSize = 12.sp,
                            )
                        }
                        TextButton(
                            text = "切换/登出",
                            onClick = onLogout,
                            colors = ButtonDefaults.textButtonColors(
                                color = Color.White.copy(alpha = 0.22f),
                                textColor = MiuixTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
            }

            item { SmallTitle("外观与账户") }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "主题与双配色方案",
                        summary = "${session.palette.label} · ${session.darkMode.label}",
                        onClick = { onNavigate(AppScreen.ThemeSettings) },
                    )
                    ArrowPreference(
                        title = "账号管理 (B站 / 斗鱼)",
                        summary = "B站 ${session.biliUsers.size} 个 · 斗鱼 ${session.douyuUsers.size} 个 · 扫码/Cookie",
                        onClick = { onNavigate(AppScreen.UserManage) },
                    )
                }
            }

            item { SmallTitle("系统配置（全 13 项设置）") }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference("基本与网络设置", summary = "端口、PassKey、二进制路径、配置导入导出", onClick = { onNavigate(AppScreen.SettingsHub("common")) })
                    ArrowPreference("Webhook 自动化", summary = "全局自动压制上传规则与按房间独立覆盖", onClick = { onNavigate(AppScreen.SettingsHub("webhook")) })
                    ArrowPreference("直播录制全局设置", summary = "保存路径、命名模板、弹幕录制与六大平台参数", onClick = { onNavigate(AppScreen.SettingsHub("record")) })
                    ArrowPreference("B站上传与文件同步", summary = "上传线路/并发/限速 · 五大网盘 OAuth 与测试", onClick = { onNavigate(AppScreen.SettingsHub("bili")) })
                    ArrowPreference("AI 模型 / 虚拟录制 / 通知 / 任务", summary = "供应商模型管理、虚拟录制监听、多渠道通知与并发上限", onClick = { onNavigate(AppScreen.SettingsHub("ai")) })
                    ArrowPreference("UI 界面与主题配色", summary = "当前：${session.palette.label} · ${session.darkMode.label}", onClick = { onNavigate(AppScreen.SettingsHub("other")) })
                    ArrowPreference("打开完整设置中心", summary = "浏览与编辑全部 13 个配置模块", onClick = { onNavigate(AppScreen.SettingsHub()) })
                }
            }

            item { SmallTitle("运维与关于") }
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "实时服务端日志",
                        summary = "Rust SSE 实时日志流、级别筛选与导出",
                        onClick = { onNavigate(AppScreen.LogViewer) },
                    )
                    ArrowPreference(
                        title = "关于 biliLive 监看",
                        summary = "服务端 v${session.serverVersion.ifBlank { "4.3.0" }} · Rust ${RustCore.version()} · Miuix 0.9.5-rc06",
                        onClick = { onNavigate(AppScreen.About) },
                    )
                }
            }
        }
    }
}

@Composable
fun ThemeSettingsScreen(
    currentPalette: AppPalette,
    currentDarkMode: AppDarkMode,
    onSelectPalette: (AppPalette) -> Unit,
    onSelectDarkMode: (AppDarkMode) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "主题与双配色方案",
                subtitle = "支持 HyperOS 小米蓝与 biliLive 品牌绿实时对比切换",
                onBack = onBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { SmallTitle("配色方案选择") }
            items(AppPalette.entries) { palette ->
                val selected = palette == currentPalette
                Card(
                    insideMargin = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSelectPalette(palette) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.seedColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(palette.label, style = MiuixTheme.textStyles.headline2)
                            Text(palette.subtitle, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        if (selected) {
                            StatusPill("当前生效", palette.seedColor)
                        }
                    }
                }
            }

            item { SmallTitle("明暗模式") }
            item {
                Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                    FilterChipStrip(
                        options = AppDarkMode.entries.map { it.id to it.label },
                        selectedKey = currentDarkMode.id,
                        onSelect = { onSelectDarkMode(AppDarkMode.fromId(it)) },
                    )
                }
            }

            item { SmallTitle("当前主色控件实时预览") }
            item {
                Card(insideMargin = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill("录制中 01:24:18", StatusColors.LiveRed, showDot = true)
                            StatusPill("主色调徽章", MiuixTheme.colorScheme.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton("次要按钮", {}, modifier = Modifier.weight(1f))
                            TextButton("主要操作按钮", {}, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UserManageScreen(
    session: AppSessionState,
    onRefreshSession: () -> Unit,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(0) }
    var biliUsers by remember { mutableStateOf(session.biliUsers) }
    var douyuUsers by remember { mutableStateOf(session.douyuUsers) }
    var qrMode by remember { mutableStateOf<String?>(null) } // "bili" or "douyu"
    var qrId by remember { mutableStateOf("") }
    var qrUrl by remember { mutableStateOf("") }
    var qrStatusText by remember { mutableStateOf("等待扫码...") }
    var showImportCookieDialog by remember { mutableStateOf(false) }

    suspend fun reloadUsers() {
        runCatching { BiliLiveApi.listBiliUsers() }.onSuccess { biliUsers = it }
        runCatching { BiliLiveApi.listDouyuUsers() }.onSuccess { douyuUsers = it }
        onRefreshSession()
    }

    LaunchedEffect(Unit) { reloadUsers() }

    // QR Code polling loop
    LaunchedEffect(qrMode, qrId) {
        if (qrMode == null || qrId.isBlank()) return@LaunchedEffect
        while (true) {
            delay(2000L)
            val res = runCatching {
                if (qrMode == "bili") BiliLiveApi.pollBiliQrLogin(qrId)
                else BiliLiveApi.pollDouyuQrLogin(qrId)
            }.getOrNull() ?: continue
            when (res.status) {
                "completed" -> {
                    onToast("扫码登录成功 (UID ${res.uid ?: ""})")
                    qrMode = null
                    qrId = ""
                    reloadUsers()
                    return@LaunchedEffect
                }
                "error" -> {
                    qrStatusText = "登录失败：${res.failReason}"
                    return@LaunchedEffect
                }
                else -> qrStatusText = "请使用手机 App 扫描上方二维码..."
            }
        }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "账号管理",
                subtitle = "B站扫码 / Cookie · 斗鱼扫码授权",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { scope.launch { reloadUsers() } }) {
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
                TabRow(
                    tabs = listOf("B站账号 (${biliUsers.size})", "斗鱼账号 (${douyuUsers.size})"),
                    selectedTabIndex = activeTab,
                    onTabSelected = { activeTab = it },
                )
            }

            if (activeTab == 0) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            text = "B站扫码登录",
                            onClick = {
                                scope.launch {
                                    runCatching { BiliLiveApi.startBiliQrLogin() }.onSuccess { start ->
                                        qrId = start.id
                                        qrUrl = start.url
                                        qrStatusText = "请用哔哩哔哩 App 扫码..."
                                        qrMode = "bili"
                                    }.onFailure { onToast(it.message ?: "获取二维码失败") }
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                        TextButton("导入 Cookie", { showImportCookieDialog = true }, modifier = Modifier.weight(1f))
                    }
                }
                if (biliUsers.isEmpty()) {
                    item { EmptyPlaceholderCard("尚未登录 B站账号", "支持扫码登录或手动导入 Cookie", Icons.Rounded.QrCode2) }
                }
                items(biliUsers, key = { it.uid }) { user ->
                    val isActive = user.uid == session.activeUid
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(user.name.ifBlank { "UID ${user.uid}" }, style = MiuixTheme.textStyles.headline2)
                                Text(
                                    text = "UID ${user.uid} · ${user.platform} · 到期 ${Formatters.dateTime(user.expires)}",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                            }
                            if (isActive) StatusPill("当前账号", MiuixTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!isActive) {
                                TextButton("设为当前", {
                                    scope.launch {
                                        runCatching {
                                            BiliLiveApi.setConfigKey("uid", JsonPrimitive(user.uid))
                                            reloadUsers()
                                            onToast("已切换当前账号为 ${user.name}")
                                        }.onFailure { onToast(it.message ?: "切换失败") }
                                    }
                                }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                            }
                            TextButton("更新授权", {
                                scope.launch {
                                    runCatching { BiliLiveApi.updateBiliAuth(user.uid); reloadUsers(); onToast("授权已刷新") }
                                        .onFailure { onToast(it.message ?: "刷新失败") }
                                }
                            }, modifier = Modifier.weight(1f))
                            TextButton("复制CK", {
                                scope.launch {
                                    runCatching { BiliLiveApi.getBiliCookie(user.uid) }.onSuccess { ck ->
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("bili_cookie", ck))
                                        onToast("Cookie 已复制（Rust HMAC 签名认证）")
                                    }.onFailure { onToast(it.message ?: "获取 Cookie 失败") }
                                }
                            }, modifier = Modifier.weight(0.9f))
                            TextButton("退出", {
                                scope.launch {
                                    runCatching { BiliLiveApi.deleteBiliUser(user.uid); reloadUsers(); onToast("已删除账号") }
                                        .onFailure { onToast(it.message ?: "删除失败") }
                                }
                            }, modifier = Modifier.weight(0.75f), colors = ButtonDefaults.textButtonColors(color = StatusColors.ErrorRed.copy(alpha = 0.14f), textColor = StatusColors.ErrorRed))
                        }
                    }
                }
            } else {
                item {
                    TextButton(
                        text = "斗鱼扫码登录",
                        onClick = {
                            scope.launch {
                                runCatching { BiliLiveApi.startDouyuQrLogin() }.onSuccess { start ->
                                    qrId = start.id
                                    qrUrl = start.url
                                    qrStatusText = "请用斗鱼 App 扫码..."
                                    qrMode = "douyu"
                                }.onFailure { onToast(it.message ?: "获取斗鱼二维码失败") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                }
                if (douyuUsers.isEmpty()) {
                    item { EmptyPlaceholderCard("尚未登录斗鱼账号", "扫码登录后可用于斗鱼录制与录播订阅", Icons.Rounded.QrCode2) }
                }
                items(douyuUsers, key = { it.uid }) { user ->
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(user.name.ifBlank { "斗鱼 UID ${user.uid}" }, style = MiuixTheme.textStyles.headline2)
                        Text("UID ${user.uid} · 更新于 ${Formatters.dateTime(user.updatedAt)}", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton("校验状态", {
                                scope.launch {
                                    runCatching { BiliLiveApi.validateDouyuUser(user.uid) }
                                        .onSuccess { ok -> onToast(if (ok) "斗鱼登录态有效" else "斗鱼登录态已过期") }
                                        .onFailure { onToast(it.message ?: "校验失败") }
                                }
                            }, modifier = Modifier.weight(1f))
                            TextButton("续期", {
                                scope.launch {
                                    runCatching { BiliLiveApi.updateDouyuAuth(user.uid); reloadUsers(); onToast("已续期") }
                                        .onFailure { onToast(it.message ?: "续期失败") }
                                }
                            }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                            TextButton("删除", {
                                scope.launch {
                                    runCatching { BiliLiveApi.deleteDouyuUser(user.uid); reloadUsers(); onToast("已移除") }
                                }
                            }, modifier = Modifier.weight(0.75f), colors = ButtonDefaults.textButtonColors(color = StatusColors.ErrorRed.copy(alpha = 0.14f), textColor = StatusColors.ErrorRed))
                        }
                    }
                }
            }
        }
    }

    if (qrMode != null) {
        WindowDialog(
            show = true,
            title = if (qrMode == "bili") "B站扫码登录" else "斗鱼扫码登录",
            summary = qrStatusText,
            onDismissRequest = {
                val idToCancel = qrId
                val modeToCancel = qrMode
                qrMode = null
                qrId = ""
                scope.launch {
                    runCatching {
                        if (modeToCancel == "bili") BiliLiveApi.cancelBiliQrLogin(idToCancel)
                        else BiliLiveApi.cancelDouyuQrLogin(idToCancel)
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                QrCodeImage(content = qrUrl)
                TextButton(
                    text = "取消扫码",
                    onClick = {
                        val idToCancel = qrId
                        val modeToCancel = qrMode
                        qrMode = null
                        qrId = ""
                        scope.launch {
                            runCatching {
                                if (modeToCancel == "bili") BiliLiveApi.cancelBiliQrLogin(idToCancel)
                                else BiliLiveApi.cancelDouyuQrLogin(idToCancel)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showImportCookieDialog) {
        var uidText by remember { mutableStateOf("") }
        var cookieText by remember { mutableStateOf("") }
        WindowDialog(
            show = true,
            title = "导入 B站 Cookie",
            onDismissRequest = { showImportCookieDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(value = uidText, onValueChange = { uidText = it }, label = "用户 UID", singleLine = true)
                TextField(value = cookieText, onValueChange = { cookieText = it }, label = "完整 Cookie 字符串", maxLines = 4)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton("取消", { showImportCookieDialog = false }, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "导入",
                        enabled = uidText.toLongOrNull() != null && cookieText.isNotBlank(),
                        onClick = {
                            scope.launch {
                                runCatching {
                                    BiliLiveApi.importBiliCookie(uidText.toLong(), cookieText.trim())
                                    showImportCookieDialog = false
                                    reloadUsers()
                                    onToast("Cookie 导入成功")
                                }.onFailure { onToast(it.message ?: "导入失败") }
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
fun LogViewerScreen(
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lines = remember { mutableStateListOf<String>() }
    var filter by remember { mutableStateOf("") }
    var sseLive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { BiliLiveApi.getLogContent() }.onSuccess { text ->
            lines.clear()
            lines.addAll(text.lines().takeLast(400))
        }
        RustCore.sseFlow("/sse/streamLogs", reconnect = true).collect { ev ->
            when (ev.eventType) {
                "open" -> sseLive = true
                "error", "closed" -> sseLive = false
                "message" -> {
                    val chunk = runCatching { ev.payload.jsonPrimitive.contentOrNull }.getOrNull() ?: ev.payload.toString()
                    lines.addAll(chunk.lines().filter { it.isNotBlank() })
                    if (lines.size > 1000) lines.removeRange(0, lines.size - 1000)
                }
            }
        }
    }

    val filtered = remember(lines.toList(), filter) {
        if (filter.isBlank()) lines.toList() else lines.filter { it.contains(filter, true) }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "实时服务端日志",
                subtitle = if (sseLive) "Rust SSE 实时推送中 · ${lines.size} 行" else "已加载 ${lines.size} 行",
                onBack = onBack,
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val dest = File(context.getExternalFilesDir(null), "bililive-server.log").absolutePath
                            val res = RustCore.downloadFile("/common/exportLogs", dest)
                            if (res.ok) onToast("日志已导出：$dest") else onToast(res.error ?: "导出失败")
                        }
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = "导出日志", tint = MiuixTheme.colorScheme.primary)
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(value = filter, onValueChange = { filter = it }, label = "筛选日志关键词 (INFO / ERROR / roomId)...", useLabelAsPlaceholder = true, singleLine = true)
            Card(
                insideMargin = PaddingValues(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 12.dp),
            ) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    items(filtered.reversed()) { line ->
                        val color = when {
                            line.contains("error", true) -> StatusColors.ErrorRed
                            line.contains("warn", true) -> StatusColors.WarningAmber
                            else -> MiuixTheme.colorScheme.onSurface
                        }
                        Text(
                            text = line,
                            color = color,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(
    serverVersion: String,
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<CheckUpdateResult?>(null) }

    Scaffold(
        topBar = { SubPageTopBar(title = "关于 biliLive 监看", onBack = onBack) },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 28.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Card(insideMargin = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("biliLive-tools 手机端监看", style = MiuixTheme.textStyles.title3)
                        Text("客户端版本：4.3.0 (Android Compose + Miuix 0.9.5-rc06)", style = MiuixTheme.textStyles.body2)
                        Text("服务端 API 版本：v${serverVersion.ifBlank { "未知" }}", style = MiuixTheme.textStyles.body2)
                        Text("Rust 核心引擎：bililive_rust_core v${RustCore.version()} (${if (RustCore.isNativeLoaded) "JNI 已加载" else "预览模式"})", style = MiuixTheme.textStyles.body2)
                        Text("协议：MIT + NO CLAUDE License (MITNC-1.0)", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            item {
                TextButton(
                    text = "检查服务端更新",
                    onClick = {
                        scope.launch {
                            runCatching { BiliLiveApi.checkUpdate() }
                                .onSuccess { updateInfo = it }
                                .onFailure { onToast(it.message ?: "检查更新失败") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
            updateInfo?.let { u ->
                item {
                    Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(if (u.needUpdate) "发现新版本" else "当前已是最新版本", style = MiuixTheme.textStyles.headline2)
                        Spacer(Modifier.height(4.dp))
                        Text(u.message, style = MiuixTheme.textStyles.body2)
                    }
                }
            }
        }
    }
}
