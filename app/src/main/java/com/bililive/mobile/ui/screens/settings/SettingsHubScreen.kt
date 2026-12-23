package com.bililive.mobile.ui.screens.settings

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Save
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.LoadingCenter
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.AppDarkMode
import com.bililive.mobile.ui.theme.AppPalette
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

private val SETTING_SECTIONS = listOf(
    "common" to "基本",
    "webhook" to "Webhook",
    "record" to "直播录制",
    "bili" to "B站上传",
    "sync" to "文件同步",
    "virtualRecord" to "虚拟录制",
    "cut" to "切片",
    "ai" to "AI配置",
    "task" to "任务并发",
    "video" to "视频订阅",
    "notification" to "通知",
    "other" to "UI界面",
    "translate" to "翻译",
)

private fun JsonObject.str(vararg path: String, default: String = ""): String {
    var cur: JsonElement = this
    for (k in path) {
        cur = (cur as? JsonObject)?.get(k) ?: return default
    }
    return (cur as? JsonPrimitive)?.contentOrNull ?: default
}

private fun JsonObject.bool(vararg path: String, default: Boolean = false): Boolean {
    var cur: JsonElement = this
    for (k in path) {
        cur = (cur as? JsonObject)?.get(k) ?: return default
    }
    return (cur as? JsonPrimitive)?.booleanOrNull ?: default
}

private fun JsonObject.withNested(path: List<String>, value: JsonElement): JsonObject {
    if (path.isEmpty()) return this
    val map = this.toMutableMap()
    if (path.size == 1) {
        map[path[0]] = value
    } else {
        val child = (map[path[0]] as? JsonObject) ?: JsonObject(emptyMap())
        map[path[0]] = child.withNested(path.drop(1), value)
    }
    return JsonObject(map)
}

@Composable
fun SettingsHubScreen(
    initialSection: String? = null,
    initialRoomId: String? = null,
    currentPalette: AppPalette = AppPalette.HyperOSBlue,
    currentDarkMode: AppDarkMode = AppDarkMode.System,
    onSelectPalette: (AppPalette) -> Unit = {},
    onSelectDarkMode: (AppDarkMode) -> Unit = {},
    onBack: () -> Unit,
    onConfigSaved: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var section by remember { mutableStateOf(initialSection ?: "common") }
    var config by remember { mutableStateOf<JsonObject?>(null) }
    var saving by remember { mutableStateOf(false) }

    // Sub-states for platform record / webhook room / sync provider / ollama
    var recordPlatformTab by remember { mutableStateOf("base") }
    var webhookRoomId by remember { mutableStateOf(initialRoomId ?: "") }
    var syncProviderTab by remember { mutableStateOf("baiduPCS") }
    var ollamaModels by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        runCatching { BiliLiveApi.getAppConfig() }
            .onSuccess { config = it }
            .onFailure {
                config = JsonObject(emptyMap())
                onToast(it.message ?: "读取服务端配置失败，本地 UI 设置仍可修改")
            }
    }

    fun updateField(vararg path: String, value: JsonElement) {
        val cur = config ?: return
        config = cur.withNested(path.toList(), value)
    }

    fun saveAll() {
        val cur = config ?: return
        scope.launch {
            saving = true
            runCatching {
                BiliLiveApi.saveAppConfig(cur)
                onConfigSaved()
                onToast("系统配置已保存")
            }.onFailure { onToast(it.message ?: "保存配置失败") }
            saving = false
        }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = "系统设置中心",
                subtitle = "共 13 个配置模块 · 实时同步服务端",
                onBack = onBack,
                actions = {
                    IconButton(onClick = { saveAll() }) {
                        Icon(Icons.Rounded.Save, contentDescription = "保存设置", tint = MiuixTheme.colorScheme.primary)
                    }
                },
            )
        },
    ) { innerPadding ->
        val cfg = config
        if (cfg == null) {
            LoadingCenter("加载服务端配置...")
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 8.dp, bottom = 32.dp, start = 12.dp, end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "section_chips") {
                FilterChipStrip(SETTING_SECTIONS, section, { section = it })
            }

            when (section) {
                "common" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("基本与网络设置", style = MiuixTheme.textStyles.headline2)
                                SwitchRow("删除文件移入回收站", cfg.bool("trash")) { updateField("trash", value = JsonPrimitive(it)) }
                                SwitchRow("启动自动检查更新", cfg.bool("autoUpdate", default = true)) { updateField("autoUpdate", value = JsonPrimitive(it)) }
                                SwitchRow("启用外部 Webhook 监听", cfg.bool("externalWebhook")) { updateField("externalWebhook", value = JsonPrimitive(it)) }
                                TextField(cfg.str("logLevel", default = "info"), { updateField("logLevel", value = JsonPrimitive(it)) }, label = "日志等级 (debug / info / warn / error)", singleLine = true)
                                TextField(cfg.str("host", default = "127.0.0.1"), { updateField("host", value = JsonPrimitive(it)) }, label = "HTTP 监听地址 (host)", singleLine = true)
                                TextField(cfg.str("port", default = "18010"), { updateField("port", value = JsonPrimitive(it.toIntOrNull() ?: 18010)) }, label = "HTTP 端口 (port)", singleLine = true)
                                TextField(cfg.str("passKey"), { updateField("passKey", value = JsonPrimitive(it)) }, label = "鉴权密钥 (passKey)", singleLine = true)
                                TextField(cfg.str("cacheFolder"), { updateField("cacheFolder", value = JsonPrimitive(it)) }, label = "缓存目录 (cacheFolder)", singleLine = true)
                                SmallTitle("可执行文件路径")
                                TextField(cfg.str("ffmpegPath"), { updateField("ffmpegPath", value = JsonPrimitive(it)) }, label = "FFmpeg 路径", singleLine = true)
                                TextField(cfg.str("ffprobePath"), { updateField("ffprobePath", value = JsonPrimitive(it)) }, label = "FFprobe 路径", singleLine = true)
                                TextField(cfg.str("danmuFactoryPath"), { updateField("danmuFactoryPath", value = JsonPrimitive(it)) }, label = "DanmakuFactory 路径", singleLine = true)
                                TextField(cfg.str("mesioPath"), { updateField("mesioPath", value = JsonPrimitive(it)) }, label = "mesio 路径", singleLine = true)
                                TextField(cfg.str("bililiveRecorderPath"), { updateField("bililiveRecorderPath", value = JsonPrimitive(it)) }, label = "录播姬 CLI 路径", singleLine = true)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton("重置 FFmpeg 路径", {
                                        scope.launch {
                                            runCatching { BiliLiveApi.resetBinPath("ffmpeg") }.onSuccess { p ->
                                                updateField("ffmpegPath", value = JsonPrimitive(p))
                                                onToast("已重置 FFmpeg 路径")
                                            }
                                        }
                                    }, modifier = Modifier.weight(1f))
                                    TextButton("导出配置 ZIP", {
                                        scope.launch {
                                            val dest = File(context.getExternalFilesDir(null), "bililive-config.zip").absolutePath
                                            val res = RustCore.downloadFile("/config/export", dest)
                                            if (res.ok) onToast("配置已导出：$dest") else onToast(res.error ?: "导出失败")
                                        }
                                    }, modifier = Modifier.weight(1f), colors = ButtonDefaults.textButtonColorsPrimary())
                                }
                            }
                        }
                    }
                }

                "webhook" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Webhook 自动化全局规则", style = MiuixTheme.textStyles.headline2)
                                SwitchRow("开启 Webhook 自动化处理", cfg.bool("webhook", "open")) { updateField("webhook", "open", value = JsonPrimitive(it)) }
                                TextField(cfg.str("webhook", "recoderFolder"), { updateField("webhook", "recoderFolder", value = JsonPrimitive(it)) }, label = "录制文件根目录 (recoderFolder)", singleLine = true)
                                TextField(cfg.str("webhook", "blacklist"), { updateField("webhook", "blacklist", value = JsonPrimitive(it)) }, label = "黑名单房间号（逗号分隔）", singleLine = true)
                                TextField(cfg.str("webhook", "minSize", default = "10"), { updateField("webhook", "minSize", value = JsonPrimitive(it.toIntOrNull() ?: 10)) }, label = "最小处理文件大小 (MB)", singleLine = true)
                                SwitchRow("自动转为 MP4", cfg.bool("webhook", "convert2Mp4")) { updateField("webhook", "convert2Mp4", value = JsonPrimitive(it)) }
                                SwitchRow("自动弹幕压制", cfg.bool("webhook", "danmu")) { updateField("webhook", "danmu", value = JsonPrimitive(it)) }
                                SwitchRow("生成高能弹幕进度条", cfg.bool("webhook", "hotProgress")) { updateField("webhook", "hotProgress", value = JsonPrimitive(it)) }
                                SwitchRow("自动分P合并上传", cfg.bool("webhook", "autoPartMerge")) { updateField("webhook", "autoPartMerge", value = JsonPrimitive(it)) }
                                SwitchRow("使用直播封面作为稿件封面", cfg.bool("webhook", "useLiveCover")) { updateField("webhook", "useLiveCover", value = JsonPrimitive(it)) }
                                TextField(cfg.str("webhook", "title"), { updateField("webhook", "title", value = JsonPrimitive(it)) }, label = "稿件标题模板", singleLine = true)
                                TextField(cfg.str("webhook", "partTitleTemplate"), { updateField("webhook", "partTitleTemplate", value = JsonPrimitive(it)) }, label = "分P标题模板", singleLine = true)
                                SmallTitle("按房间独立覆盖规则")
                                TextField(webhookRoomId, { webhookRoomId = it }, label = "输入房间号查看/编辑独立配置", singleLine = true)
                                if (webhookRoomId.isNotBlank()) {
                                    SwitchRow("该房间启用独立 Webhook 开关", cfg.bool("webhook", "rooms", webhookRoomId, "open", default = true)) {
                                        updateField("webhook", "rooms", webhookRoomId, "open", value = JsonPrimitive(it))
                                    }
                                    TextField(
                                        cfg.str("webhook", "rooms", webhookRoomId, "remark"),
                                        { updateField("webhook", "rooms", webhookRoomId, "remark", value = JsonPrimitive(it)) },
                                        label = "房间备注",
                                        singleLine = true,
                                    )
                                }
                            }
                        }
                    }
                }

                "record" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("直播录制全局与分平台配置", style = MiuixTheme.textStyles.headline2)
                                FilterChipStrip(
                                    listOf(
                                        "base" to "基础",
                                        "bilibili" to "B站",
                                        "douyu" to "斗鱼",
                                        "huya" to "虎牙",
                                        "douyin" to "抖音",
                                        "xhs" to "小红书",
                                        "tiktok" to "TikTok",
                                    ),
                                    recordPlatformTab,
                                    { recordPlatformTab = it },
                                )
                                if (recordPlatformTab == "base") {
                                    TextField(cfg.str("recorder", "savePath"), { updateField("recorder", "savePath", value = JsonPrimitive(it)) }, label = "录制保存根目录", singleLine = true)
                                    TextField(cfg.str("recorder", "nameRule"), { updateField("recorder", "nameRule", value = JsonPrimitive(it)) }, label = "文件命名规则模板", singleLine = true)
                                    TextField(cfg.str("recorder", "checkInterval", default = "60"), { updateField("recorder", "checkInterval", value = JsonPrimitive(it.toIntOrNull() ?: 60)) }, label = "开播检查间隔（秒）", singleLine = true)
                                    TextField(cfg.str("recorder", "maxThreadCount", default = "3"), { updateField("recorder", "maxThreadCount", value = JsonPrimitive(it.toIntOrNull() ?: 3)) }, label = "最大并发检查线程", singleLine = true)
                                    TextField(cfg.str("recorder", "segment", default = "90"), { updateField("recorder", "segment", value = JsonPrimitive(it.toIntOrNull() ?: 90)) }, label = "自动分段时长（分钟）", singleLine = true)
                                    TextField(cfg.str("recorder", "recorderType", default = "auto"), { updateField("recorder", "recorderType", value = JsonPrimitive(it)) }, label = "默认录制引擎 (auto/ffmpeg/mesio/bililive)", singleLine = true)
                                    SwitchRow("保存直播封面", cfg.bool("recorder", "saveCover", default = true)) { updateField("recorder", "saveCover", value = JsonPrimitive(it)) }
                                    SwitchRow("录制完成后自动转 MP4", cfg.bool("recorder", "convert2Mp4")) { updateField("recorder", "convert2Mp4", value = JsonPrimitive(it)) }
                                    SwitchRow("保存礼物弹幕", cfg.bool("recorder", "saveGiftDanma", default = true)) { updateField("recorder", "saveGiftDanma", value = JsonPrimitive(it)) }
                                    SwitchRow("保存 SC 弹幕", cfg.bool("recorder", "saveSCDanma", default = true)) { updateField("recorder", "saveSCDanma", value = JsonPrimitive(it)) }
                                    SwitchRow("弹幕统计写入数据库", cfg.bool("recorder", "saveDanmaStats2DB", default = true)) { updateField("recorder", "saveDanmaStats2DB", value = JsonPrimitive(it)) }
                                } else {
                                    TextField(cfg.str("recorder", recordPlatformTab, "quality", default = "highest"), { updateField("recorder", recordPlatformTab, "quality", value = JsonPrimitive(it)) }, label = "默认清晰度", singleLine = true)
                                    TextField(cfg.str("recorder", recordPlatformTab, "formatName", default = "auto"), { updateField("recorder", recordPlatformTab, "formatName", value = JsonPrimitive(it)) }, label = "流格式 (auto / flv / ts / fmp4)", singleLine = true)
                                    TextField(cfg.str("recorder", recordPlatformTab, "codecName", default = "auto"), { updateField("recorder", recordPlatformTab, "codecName", value = JsonPrimitive(it)) }, label = "编码 (auto / avc / hevc)", singleLine = true)
                                    TextField(cfg.str("recorder", recordPlatformTab, "cookie"), { updateField("recorder", recordPlatformTab, "cookie", value = JsonPrimitive(it)) }, label = "平台 Cookie（可选）", maxLines = 3)
                                    if (recordPlatformTab == "bilibili") {
                                        SwitchRow("启用 M3U8 代理", cfg.bool("recorder", "bilibili", "useM3U8Proxy")) { updateField("recorder", "bilibili", "useM3U8Proxy", value = JsonPrimitive(it)) }
                                        SwitchRow("标题变更时自动分段", cfg.bool("recorder", "bilibili", "segmentOnTitleChange")) { updateField("recorder", "bilibili", "segmentOnTitleChange", value = JsonPrimitive(it)) }
                                    }
                                    if (recordPlatformTab == "tiktok") {
                                        TextField(cfg.str("recorder", "tiktok", "proxy"), { updateField("recorder", "tiktok", "proxy", value = JsonPrimitive(it)) }, label = "HTTP/SOCKS 代理地址", singleLine = true)
                                    }
                                }
                            }
                        }
                    }
                }

                "bili" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("B站上传全局配置", style = MiuixTheme.textStyles.headline2)
                                TextField(cfg.str("biliUpload", "line", default = "auto"), { updateField("biliUpload", "line", value = JsonPrimitive(it)) }, label = "上传线路 (auto / bda2 / qn / tx / bldsa)", singleLine = true)
                                TextField(cfg.str("biliUpload", "concurrency", default = "3"), { updateField("biliUpload", "concurrency", value = JsonPrimitive(it.toIntOrNull() ?: 3)) }, label = "分片并发数", singleLine = true)
                                TextField(cfg.str("biliUpload", "retryTimes", default = "10"), { updateField("biliUpload", "retryTimes", value = JsonPrimitive(it.toIntOrNull() ?: 10)) }, label = "失败重试次数", singleLine = true)
                                TextField(cfg.str("biliUpload", "limitRate", default = "0"), { updateField("biliUpload", "limitRate", value = JsonPrimitive(it.toIntOrNull() ?: 0)) }, label = "上传限速 (KB/s，0不限)", singleLine = true)
                                TextField(cfg.str("biliUpload", "checkInterval", default = "600"), { updateField("biliUpload", "checkInterval", value = JsonPrimitive(it.toIntOrNull() ?: 600)) }, label = "稿件审核检查间隔（秒）", singleLine = true)
                                SwitchRow("启用分片断点续传持久化", cfg.bool("biliUpload", "useUploadPartPersistence", default = true)) { updateField("biliUpload", "useUploadPartPersistence", value = JsonPrimitive(it)) }
                                SwitchRow("自动检查并更新 B站账号授权", cfg.bool("biliUpload", "accountAutoCheck", default = true)) { updateField("biliUpload", "accountAutoCheck", value = JsonPrimitive(it)) }
                            }
                        }
                    }
                }

                "sync" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("云盘同步服务商配置", style = MiuixTheme.textStyles.headline2)
                                FilterChipStrip(
                                    listOf("baiduPCS" to "百度网盘", "aliyunpan" to "阿里云盘", "alist" to "AList", "pan123" to "123网盘", "quark" to "夸克"),
                                    syncProviderTab,
                                    { syncProviderTab = it },
                                )
                                when (syncProviderTab) {
                                    "baiduPCS" -> {
                                        TextField(cfg.str("sync", "baiduPCS", "execPath"), { updateField("sync", "baiduPCS", "execPath", value = JsonPrimitive(it)) }, label = "BaiduPCS-Go 路径", singleLine = true)
                                    }
                                    "aliyunpan" -> {
                                        TextField(cfg.str("sync", "aliyunpan", "execPath"), { updateField("sync", "aliyunpan", "execPath", value = JsonPrimitive(it)) }, label = "aliyunpan CLI 路径", singleLine = true)
                                    }
                                    "alist" -> {
                                        TextField(cfg.str("sync", "alist", "apiUrl"), { updateField("sync", "alist", "apiUrl", value = JsonPrimitive(it)) }, label = "AList API URL", singleLine = true)
                                        TextField(cfg.str("sync", "alist", "username"), { updateField("sync", "alist", "username", value = JsonPrimitive(it)) }, label = "用户名", singleLine = true)
                                        TextField(cfg.str("sync", "alist", "password"), { updateField("sync", "alist", "password", value = JsonPrimitive(it)) }, label = "密码", singleLine = true)
                                    }
                                    "pan123" -> {
                                        TextField(cfg.str("sync", "pan123", "clientId"), { updateField("sync", "pan123", "clientId", value = JsonPrimitive(it)) }, label = "Client ID", singleLine = true)
                                        TextField(cfg.str("sync", "pan123", "clientSecret"), { updateField("sync", "pan123", "clientSecret", value = JsonPrimitive(it)) }, label = "Client Secret", singleLine = true)
                                    }
                                    "quark" -> {
                                        TextField(cfg.str("sync", "quark", "concurrency", default = "2"), { updateField("sync", "quark", "concurrency", value = JsonPrimitive(it.toIntOrNull() ?: 2)) }, label = "并发数", singleLine = true)
                                        TextField(cfg.str("sync", "quark", "limitRate", default = "0"), { updateField("sync", "quark", "limitRate", value = JsonPrimitive(it.toIntOrNull() ?: 0)) }, label = "限速 (KB/s)", singleLine = true)
                                    }
                                }
                                TextButton("检测登录态", {
                                    scope.launch {
                                        runCatching { BiliLiveApi.checkSyncLogin(mapOf("type" to syncProviderTab)) }
                                            .onSuccess { ok -> onToast(if (ok) "$syncProviderTab 登录有效" else "$syncProviderTab 未登录或已失效") }
                                            .onFailure { onToast(it.message ?: "检测失败") }
                                    }
                                }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

                "virtualRecord" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("虚拟录制监听（基于文件变动）", style = MiuixTheme.textStyles.headline2)
                                Text(
                                    text = "通过监听任意录制软件输出文件夹，自动解析 roomId / 主播名 / 开播时间并送入 Webhook 自动化流水线。",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                var testFolder by remember { mutableStateOf("") }
                                TextField(testFolder, { testFolder = it }, label = "测试监听目录路径", singleLine = true)
                                TextButton("测试虚拟录制匹配", {
                                    scope.launch {
                                        runCatching {
                                            val res = BiliLiveApi.testVirtualRecord(buildJsonObject {
                                                put("config", cfg["virtualRecord"] ?: JsonObject(emptyMap()))
                                                put("folderPath", testFolder.trim())
                                            })
                                            onToast("测试结果：${res.toString().take(120)}")
                                        }.onFailure { onToast(it.message ?: "测试失败") }
                                    }
                                }, enabled = testFolder.isNotBlank(), modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.textButtonColorsPrimary())
                            }
                        }
                    }
                }

                "cut" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("视频切片设置", style = MiuixTheme.textStyles.headline2)
                                SwitchRow("切片工程自动保存 (.llc)", cfg.bool("videoCut", "autoSave", default = true)) { updateField("videoCut", "autoSave", value = JsonPrimitive(it)) }
                                SwitchRow("缓存音频波形文件", cfg.bool("videoCut", "cacheWaveform", default = true)) { updateField("videoCut", "cacheWaveform", value = JsonPrimitive(it)) }
                            }
                        }
                    }
                }

                "ai" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("AI 供应商与模型功能绑定", style = MiuixTheme.textStyles.headline2)
                                TextField(cfg.str("ai", "songRecognizeAsr", "modelId"), { updateField("ai", "songRecognizeAsr", "modelId", value = JsonPrimitive(it)) }, label = "歌切语音识别模型 ID (ASR)", singleLine = true)
                                TextField(cfg.str("ai", "songRecognizeLlm", "modelId"), { updateField("ai", "songRecognizeLlm", "modelId", value = JsonPrimitive(it)) }, label = "歌名识别 LLM 模型 ID", singleLine = true)
                                TextField(cfg.str("ai", "songLyricOptimize", "modelId"), { updateField("ai", "songLyricOptimize", "modelId", value = JsonPrimitive(it)) }, label = "歌词优化 LLM 模型 ID", singleLine = true)
                                TextField(cfg.str("ai", "subtitleRecognize", "modelId", default = "bcut"), { updateField("ai", "subtitleRecognize", "modelId", value = JsonPrimitive(it)) }, label = "字幕识别模型 ID (支持 bcut)", singleLine = true)
                            }
                        }
                    }
                }

                "task" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("任务队列最大并发数（-1 为不限制）", style = MiuixTheme.textStyles.headline2)
                                TextField(cfg.str("task", "ffmpegMaxNum", default = "2"), { updateField("task", "ffmpegMaxNum", value = JsonPrimitive(it.toIntOrNull() ?: 2)) }, label = "FFmpeg 压制/转码并发数", singleLine = true)
                                TextField(cfg.str("task", "biliUploadMaxNum", default = "2"), { updateField("task", "biliUploadMaxNum", value = JsonPrimitive(it.toIntOrNull() ?: 2)) }, label = "B站上传并发数", singleLine = true)
                                TextField(cfg.str("task", "biliDownloadMaxNum", default = "2"), { updateField("task", "biliDownloadMaxNum", value = JsonPrimitive(it.toIntOrNull() ?: 2)) }, label = "B站录播下载并发数", singleLine = true)
                                TextField(cfg.str("task", "douyuDownloadMaxNum", default = "2"), { updateField("task", "douyuDownloadMaxNum", value = JsonPrimitive(it.toIntOrNull() ?: 2)) }, label = "斗鱼录播下载并发数", singleLine = true)
                                TextField(cfg.str("task", "syncMaxNum", default = "2"), { updateField("task", "syncMaxNum", value = JsonPrimitive(it.toIntOrNull() ?: 2)) }, label = "网盘文件同步并发数", singleLine = true)
                            }
                        }
                    }
                }

                "video" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("录播订阅全局设置", style = MiuixTheme.textStyles.headline2)
                                TextField(cfg.str("video", "subSavePath"), { updateField("video", "subSavePath", value = JsonPrimitive(it)) }, label = "订阅下载默认保存路径", singleLine = true)
                                TextField(cfg.str("video", "subCheckInterval", default = "60"), { updateField("video", "subCheckInterval", value = JsonPrimitive(it.toIntOrNull() ?: 60)) }, label = "定时扫描间隔（分钟）", singleLine = true)
                            }
                        }
                    }
                }

                "notification" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("消息通知与磁盘告警", style = MiuixTheme.textStyles.headline2)
                                val notifyType = cfg.str("notification", "setting", "type", default = "system")
                                FilterChipStrip(
                                    listOf("system" to "系统", "mail" to "邮件", "tg" to "Telegram", "server" to "Server酱", "ntfy" to "ntfy", "customHttp" to "自定义HTTP"),
                                    notifyType,
                                    { updateField("notification", "setting", "type", value = JsonPrimitive(it)) },
                                )
                                TextField(cfg.str("notification", "setting", "tg", "key"), { updateField("notification", "setting", "tg", "key", value = JsonPrimitive(it)) }, label = "Telegram Bot Token", singleLine = true)
                                TextField(cfg.str("notification", "setting", "tg", "chat_id"), { updateField("notification", "setting", "tg", "chat_id", value = JsonPrimitive(it)) }, label = "Telegram Chat ID", singleLine = true)
                                TextField(cfg.str("notification", "setting", "ntfy", "url"), { updateField("notification", "setting", "ntfy", "url", value = JsonPrimitive(it)) }, label = "ntfy Server URL", singleLine = true)
                                TextField(cfg.str("notification", "setting", "ntfy", "topic"), { updateField("notification", "setting", "ntfy", "topic", value = JsonPrimitive(it)) }, label = "ntfy Topic", singleLine = true)
                                TextField(cfg.str("notification", "taskNotificationType", "diskSpaceCheck", "threshold", default = "10"), { updateField("notification", "taskNotificationType", "diskSpaceCheck", "threshold", value = JsonPrimitive(it.toIntOrNull() ?: 10)) }, label = "磁盘剩余空间告警阈值 (GB)", singleLine = true)
                                TextButton("发送测试通知", {
                                    scope.launch {
                                        runCatching {
                                            BiliLiveApi.notifyTest("biliLive 移动监看测试", "如果您收到此消息，说明通知渠道配置正常！", cfg, notifyType)
                                            onToast("测试通知已发送")
                                        }.onFailure { onToast(it.message ?: "发送测试通知失败") }
                                    }
                                }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }

                "other" -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("移动端 UI 主题配色", style = MiuixTheme.textStyles.headline2)
                                Text(
                                    text = "支持在 HyperOS 小米蓝与 biliLive 品牌绿之间即时切换，自动持久化保存",
                                    style = MiuixTheme.textStyles.footnote1,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                )
                                AppPalette.entries.forEach { palette ->
                                    val selected = palette == currentPalette
                                    Card(
                                        insideMargin = PaddingValues(12.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = {
                                            onSelectPalette(palette)
                                            onToast("已切换主题配色：${palette.label}")
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .background(palette.seedColor),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (selected) {
                                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(palette.label, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.SemiBold)
                                                Text(palette.subtitle, style = MiuixTheme.textStyles.footnote2, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                                            }
                                            if (selected) {
                                                StatusPill("当前", palette.seedColor)
                                            }
                                        }
                                    }
                                }
                                Text("明暗外观模式", style = MiuixTheme.textStyles.footnote1, fontWeight = FontWeight.SemiBold)
                                FilterChipStrip(
                                    options = AppDarkMode.entries.map { it.id to it.label },
                                    selectedKey = currentDarkMode.id,
                                    onSelect = { id ->
                                        val mode = AppDarkMode.fromId(id)
                                        onSelectDarkMode(mode)
                                        updateField("theme", value = JsonPrimitive(mode.id))
                                    },
                                )
                            }
                        }
                    }
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("服务端 UI 与交互习惯", style = MiuixTheme.textStyles.headline2)
                                SwitchRow("直播录制页自动请求主播头像与封面信息", cfg.bool("requestInfoForRecord", default = true)) {
                                    updateField("requestInfoForRecord", value = JsonPrimitive(it))
                                }
                                Text("B站上传自动填充文件名策略", style = MiuixTheme.textStyles.footnote1)
                                FilterChipStrip(
                                    listOf("ask" to "每次询问", "always" to "总是使用文件名", "never" to "从不自动填充"),
                                    cfg.str("biliUploadFileNameType", default = "ask"),
                                    { updateField("biliUploadFileNameType", value = JsonPrimitive(it)) },
                                )
                            }
                        }
                    }
                }

                else -> {
                    item {
                        Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("本地 LLM / 翻译配置 (Ollama)", style = MiuixTheme.textStyles.headline2)
                                val baseUrl = cfg.str("llm", "ollama", "server", default = "http://127.0.0.1:11434")
                                TextField(baseUrl, { updateField("llm", "ollama", "server", value = JsonPrimitive(it)) }, label = "Ollama 服务地址", singleLine = true)
                                TextButton("拉取 Ollama 模型列表", {
                                    scope.launch {
                                        runCatching { BiliLiveApi.getOllamaModels(baseUrl) }
                                            .onSuccess {
                                                ollamaModels = it
                                                onToast("获取到 ${it.size} 个模型")
                                            }.onFailure { onToast(it.message ?: "连接 Ollama 失败") }
                                    }
                                }, modifier = Modifier.fillMaxWidth())
                                if (ollamaModels.isNotEmpty()) {
                                    Text("可用模型：${ollamaModels.joinToString(", ")}", style = MiuixTheme.textStyles.footnote1)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "save_btn") {
                TextButton(
                    text = if (saving) "正在保存全部配置..." else "保存所有设置到服务器",
                    enabled = !saving,
                    onClick = { saveAll() },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MiuixTheme.textStyles.body2, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
