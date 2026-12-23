package com.bililive.mobile.ui.screens.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bililive.mobile.ui.components.CompactCollapsibleTopBar
import com.bililive.mobile.ui.navigation.AppScreen
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

@Composable
fun ToolsHubScreen(
    contentBottomPadding: PaddingValues,
    onNavigate: (AppScreen) -> Unit,
) {
    val listState = rememberLazyListState()
    Scaffold(
        topBar = {
            CompactCollapsibleTopBar(
                title = "工具箱",
                subtitle = "压制 · 切片 · 上传 · 下载 · 同步全功能",
                listState = listState,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 4.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 14.dp,
                start = 12.dp,
                end = 12.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "core_title") { SmallTitle("核心工作台") }
            item(key = "core_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "弹幕压制（首页工作台）",
                        summary = "视频 + XML/ASS 弹幕烧录、高能进度条与自动上传",
                        onClick = { onNavigate(AppScreen.ToolBurnHome) },
                    )
                    ArrowPreference(
                        title = "视频切片",
                        summary = "播放器打点、波形分析、快速歌切、AI 识曲/字幕与导出上传",
                        onClick = { onNavigate(AppScreen.ToolVideoCut) },
                    )
                    ArrowPreference(
                        title = "B站上传与续传",
                        summary = "多P稿件上传、分P排序命名、预设配置与已有稿件续传",
                        onClick = { onNavigate(AppScreen.ToolBiliUpload) },
                    )
                }
            }

            item(key = "video_title") { SmallTitle("视频处理") }
            item(key = "video_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "批量转码 / 压制",
                        summary = "批量 FFmpeg 转码或配对弹幕烧录为 MP4",
                        onClick = { onNavigate(AppScreen.ToolConvert2Mp4) },
                    )
                    ArrowPreference(
                        title = "视频合并",
                        summary = "多段录播无损拼接、兼容性检查与同步合并 XML 弹幕",
                        onClick = { onNavigate(AppScreen.ToolVideoMerge) },
                    )
                    ArrowPreference(
                        title = "FLV 修复",
                        summary = "使用录播姬或 mesio 引擎批量修复异常 FLV 录像",
                        onClick = { onNavigate(AppScreen.ToolFlvRepair) },
                    )
                    ArrowPreference(
                        title = "弹幕转换 (DanmakuFactory)",
                        summary = "批量 XML 转 ASS 字幕，支持完整弹幕预设",
                        onClick = { onNavigate(AppScreen.ToolDanmakuFactory) },
                    )
                }
            }

            item(key = "dl_title") { SmallTitle("录播下载与云同步") }
            item(key = "dl_card") {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ArrowPreference(
                        title = "录播下载",
                        summary = "支持 B站、斗鱼、虎牙、快手、抖音链接解析与分P下载",
                        onClick = { onNavigate(AppScreen.ToolBiliDownload) },
                    )
                    ArrowPreference(
                        title = "录播订阅",
                        summary = "自动定时扫描斗鱼/虎牙/B站合集并自动下载搬运",
                        onClick = { onNavigate(AppScreen.ToolVideoSubscribe) },
                    )
                    ArrowPreference(
                        title = "文件同步",
                        summary = "同步至百度网盘、阿里云盘、AList、123网盘、夸克网盘",
                        onClick = { onNavigate(AppScreen.ToolFileSync) },
                    )
                    ArrowPreference(
                        title = "弹幕预览与分析",
                        summary = "Rust 高速解析 XML 弹幕、SC、礼物与高能热力图",
                        onClick = { onNavigate(AppScreen.DanmakuPreview()) },
                    )
                }
            }
        }
    }
}
