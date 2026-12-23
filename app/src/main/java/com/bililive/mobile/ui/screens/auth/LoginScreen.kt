package com.bililive.mobile.ui.screens.auth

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.ui.components.FilterChipStrip
import com.bililive.mobile.ui.components.StatusPill
import com.bililive.mobile.ui.theme.AppPalette
import com.bililive.mobile.ui.theme.StatusColors
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LoginScreen(
    initialUrl: String,
    initialPassKey: String,
    currentPalette: AppPalette,
    onSelectPalette: (AppPalette) -> Unit,
    onLoginSuccess: (url: String, passKey: String, version: String) -> Unit,
    onToast: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var serverUrl by remember { mutableStateOf(initialUrl.ifBlank { "http://192.168.1.100:18010" }) }
    var passKey by remember { mutableStateOf(initialPassKey) }
    var testStatus by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var busy by remember { mutableStateOf(false) }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(MiuixTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(38.dp),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "biliLive 移动监看",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Miuix HyperOS 风格 · Rust ${RustCore.version()} 引擎",
                    style = MiuixTheme.textStyles.footnote1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }

            Card(insideMargin = PaddingValues(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("连接到 biliLive-tools 服务", style = MiuixTheme.textStyles.headline2)
                    TextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = "服务器地址 (如 http://192.168.1.10:18010)",
                        singleLine = true,
                    )
                    TextField(
                        value = passKey,
                        onValueChange = { passKey = it },
                        label = "鉴权密钥 (PassKey，未开启鉴权可留空)",
                        singleLine = true,
                    )

                    testStatus?.let { (ok, msg) ->
                        StatusPill(
                            text = msg,
                            color = if (ok) StatusColors.RecordingGreen else StatusColors.ErrorRed,
                            showDot = true,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(
                            text = if (busy) "测试中..." else "测试连接",
                            enabled = !busy && serverUrl.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    BiliLiveApi.testVersion(serverUrl.trim(), passKey.trim())
                                        .onSuccess { ver ->
                                            testStatus = true to "连接成功 · 服务端版本 v$ver"
                                        }
                                        .onFailure { err ->
                                            testStatus = false to "连接失败：${err.message}"
                                        }
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            text = if (busy) "连接中..." else "登录进入",
                            enabled = !busy && serverUrl.isNotBlank(),
                            onClick = {
                                scope.launch {
                                    busy = true
                                    BiliLiveApi.testVersion(serverUrl.trim(), passKey.trim())
                                        .onSuccess { ver ->
                                            onLoginSuccess(serverUrl.trim(), passKey.trim(), ver)
                                        }
                                        .onFailure { err ->
                                            testStatus = false to "登录失败：${err.message}"
                                            onToast(err.message ?: "无法连接服务器")
                                        }
                                    busy = false
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }

            Card(insideMargin = PaddingValues(14.dp), modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("实时预览配色方案", style = MiuixTheme.textStyles.footnote1, fontWeight = FontWeight.SemiBold)
                    FilterChipStrip(
                        options = AppPalette.entries.map { it.id to it.label },
                        selectedKey = currentPalette.id,
                        onSelect = { onSelectPalette(AppPalette.fromId(it)) },
                    )
                }
            }
        }
    }
}
