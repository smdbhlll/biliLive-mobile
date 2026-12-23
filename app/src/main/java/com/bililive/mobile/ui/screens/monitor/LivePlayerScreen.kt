package com.bililive.mobile.ui.screens.monitor

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.LiveDanmakuMessage
import com.bililive.mobile.ui.components.BiliMediaPlayerBox
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.components.SubPageTopBar
import com.bililive.mobile.ui.theme.StatusColors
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LivePlayerScreen(
    recorderId: String,
    owner: String,
    title: String,
    initialStreamUrl: String = "",
    onBack: () -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var streamUrl by remember { mutableStateOf(initialStreamUrl) }
    var muted by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(true) }
    var sseConnected by remember { mutableStateOf(false) }
    val messages = remember { mutableStateListOf<LiveDanmakuMessage>() }
    val listState = rememberLazyListState()

    fun loadStream(useBiliProxy: Boolean = false) {
        scope.launch {
            if (useBiliProxy) {
                streamUrl = RustCore.biliHlsUrl(recorderId)
                onToast("已切换 B站 HLS 代理流")
                return@launch
            }
            runCatching { BiliLiveApi.getRecorderStream(recorderId) }
                .onSuccess { url ->
                    if (!url.isNullOrBlank()) {
                        streamUrl = url
                    } else {
                        streamUrl = RustCore.biliHlsUrl(recorderId)
                    }
                }
                .onFailure { onToast(it.message ?: "获取直播流失败") }
        }
    }

    LaunchedEffect(recorderId) {
        if (streamUrl.isBlank()) loadStream()
    }

    // Real-time Rust SSE `/sse/recorder/danma?id=<recorderId>`
    LaunchedEffect(recorderId) {
        RustCore.sseFlow("/sse/recorder/danma", mapOf("id" to recorderId), reconnect = true).collect { ev ->
            when (ev.eventType) {
                "open" -> sseConnected = true
                "error", "closed" -> sseConnected = false
                "message" -> {
                    val obj = runCatching { ev.payload.jsonObject }.getOrNull() ?: return@collect
                    val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: "comment"
                    if (type == "error") {
                        onToast(obj["message"]?.jsonPrimitive?.contentOrNull ?: "弹幕流异常")
                        return@collect
                    }
                    val text = obj["text"]?.jsonPrimitive?.contentOrNull ?: return@collect
                    val user = obj["sender"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull ?: "观众"
                    messages.add(
                        LiveDanmakuMessage(
                            id = "${System.nanoTime()}",
                            roomId = recorderId,
                            type = type,
                            text = text,
                            user = user,
                            color = obj["color"]?.jsonPrimitive?.longOrNull ?: 0xFFFFFF,
                            price = obj["price"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                        ),
                    )
                    if (messages.size > 300) {
                        messages.removeRange(0, messages.size - 300)
                    }
                }
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            SubPageTopBar(
                title = owner.ifBlank { "直播播放" },
                subtitle = title,
                onBack = onBack,
                actions = {
                    IconButton(onClick = { muted = !muted }) {
                        Icon(
                            imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "静音",
                            tint = MiuixTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(onClick = { loadStream() }) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "刷新流",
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
                .padding(top = innerPadding.calculateTopPadding())
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BiliMediaPlayerBox(
                streamUrl = streamUrl,
                muted = muted,
                danmakuOverlay = messages.takeLast(8),
                showDanmaku = showOverlay,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    text = if (showOverlay) "隐藏弹幕" else "显示弹幕",
                    onClick = { showOverlay = !showOverlay },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "HLS 代理流",
                    onClick = { loadStream(useBiliProxy = true) },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "手动分段",
                    onClick = {
                        scope.launch {
                            runCatching {
                                BiliLiveApi.cutRecord(recorderId)
                                onToast("已触发分段")
                            }.onFailure { onToast(it.message ?: "分段失败") }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 12.dp),
                insideMargin = PaddingValues(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "实时弹幕流 (Rust SSE)",
                        style = MiuixTheme.textStyles.headline2,
                    )
                    StatusPill(
                        text = if (sseConnected) "已连接 · ${messages.size} 条" else "连接中...",
                        color = if (sseConnected) StatusColors.RecordingGreen else StatusColors.WarningAmber,
                        showDot = true,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(messages, key = { it.id }) { msg ->
                        if (msg.type == "super_chat") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color(0xFFD97706).copy(alpha = 0.16f))
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = "SC ¥${msg.price.toInt()} · ${msg.user}",
                                    color = Color(0xFFD97706),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(text = msg.text, style = MiuixTheme.textStyles.body2)
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${msg.user}:",
                                    color = MiuixTheme.colorScheme.primary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = msg.text,
                                    color = MiuixTheme.colorScheme.onSurface,
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
