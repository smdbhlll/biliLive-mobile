package com.bililive.mobile.ui.previews

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.bililive.mobile.data.AppSessionState
import com.bililive.mobile.data.DashboardStats
import com.bililive.mobile.data.DiskSpaceInfo
import com.bililive.mobile.data.RecordHandleInfo
import com.bililive.mobile.data.RecorderSummary
import com.bililive.mobile.data.TaskItem
import com.bililive.mobile.ui.MainShellContent
import com.bililive.mobile.ui.navigation.MainTab
import com.bililive.mobile.ui.theme.AppDarkMode
import com.bililive.mobile.ui.theme.AppPalette
import com.bililive.mobile.ui.theme.BiliLiveMiuixTheme

private val sampleRooms = listOf(
    RecorderSummary(
        id = "rec-1",
        providerId = "Bilibili",
        channelId = "21452505",
        remarks = "七海Nana7mi",
        state = "recording",
        living = true,
        liveTitle = "【歌回】深夜点歌台！今晚唱到嗓子冒烟",
        usedSource = "原画 PRO",
        usedStream = "fmp4",
        sendToWebhook = true,
        recordHandle = RecordHandleInfo(id = "h1", progress = "01:42:15"),
    ),
    RecorderSummary(
        id = "rec-2",
        providerId = "DouYu",
        channelId = "9999",
        remarks = "旭旭宝宝",
        state = "recording",
        living = true,
        liveTitle = "DNF 增幅冲刺 + 弹幕互动",
        usedSource = "蓝光 8M",
        usedStream = "flv",
        sendToWebhook = true,
        recordHandle = RecordHandleInfo(id = "h2", progress = "00:38:04"),
    ),
    RecorderSummary(
        id = "rec-3",
        providerId = "DouYin",
        channelId = "80017709309",
        remarks = "音乐现场直播间",
        state = "idle",
        living = true,
        liveTitle = "不插电原声弹唱 Live",
        usedSource = "原画",
        disableAutoCheck = false,
    ),
    RecorderSummary(
        id = "rec-4",
        providerId = "HuYa",
        channelId = "660000",
        remarks = "LPL 赛事官方台",
        state = "idle",
        living = false,
        liveTitle = "2026 德玛西亚杯重播中",
        disableAutoCheck = true,
    ),
)

private val sampleStats = DashboardStats(
    startTime = System.currentTimeMillis() - 1000L * 3600L * 78L,
    videoTotalDuaration = 3600.0 * 146.5,
    recordingNum = 2,
    recorderNum = 14,
)

private val sampleDisk = DiskSpaceInfo(
    total = 4000.0,
    used = 2640.0,
    free = 1360.0,
    usedPercentage = 66.0,
)

private val sampleTasks = listOf(
    TaskItem(
        taskId = "t1",
        type = "ffmpeg",
        name = "2026-12-23_七海Nana7mi_歌回_弹幕压制.mp4",
        status = "running",
        progress = 68.4,
        customProgressMsg = "2.4x · 剩余 04:12",
        fileSize = 3_420_000_000L,
    ),
    TaskItem(
        taskId = "t2",
        type = "bili",
        name = "【录播】12月23日深夜歌回全场带弹幕",
        status = "running",
        progress = 42.0,
        customProgressMsg = "正在上传 P2 (bda2 线路 · 18.5 MB/s)",
    ),
    TaskItem(
        taskId = "t3",
        type = "sync",
        name = "同步至夸克网盘 /录播备份/2026-12",
        status = "completed",
        progress = 100.0,
        fileSize = 2_180_000_000L,
    ),
)

private fun previewSession(palette: AppPalette, darkMode: AppDarkMode) = AppSessionState(
    serverUrl = "http://192.168.1.100:18010",
    isLoggedIn = true,
    serverVersion = "4.3.0",
    palette = palette,
    darkMode = darkMode,
    runningTaskNum = 2,
)

@Preview(name = "Monitor_HyperOS_Blue_Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMonitorBlueLight() {
    BiliLiveMiuixTheme(palette = AppPalette.HyperOSBlue, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.HyperOSBlue, AppDarkMode.Light),
            currentTab = MainTab.Monitor,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewRooms = sampleRooms,
        )
    }
}

@Preview(name = "Monitor_BiliLive_Green_Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMonitorGreenLight() {
    BiliLiveMiuixTheme(palette = AppPalette.BiliLiveGreen, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.BiliLiveGreen, AppDarkMode.Light),
            currentTab = MainTab.Monitor,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewRooms = sampleRooms,
        )
    }
}

@Preview(name = "Monitor_HyperOS_Blue_Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMonitorBlueDark() {
    BiliLiveMiuixTheme(palette = AppPalette.HyperOSBlue, darkMode = AppDarkMode.Dark) {
        MainShellContent(
            session = previewSession(AppPalette.HyperOSBlue, AppDarkMode.Dark),
            currentTab = MainTab.Monitor,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewRooms = sampleRooms,
        )
    }
}

@Preview(name = "Monitor_BiliLive_Green_Dark", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMonitorGreenDark() {
    BiliLiveMiuixTheme(palette = AppPalette.BiliLiveGreen, darkMode = AppDarkMode.Dark) {
        MainShellContent(
            session = previewSession(AppPalette.BiliLiveGreen, AppDarkMode.Dark),
            currentTab = MainTab.Monitor,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewRooms = sampleRooms,
        )
    }
}

@Preview(name = "Dashboard_HyperOS_Blue_Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewDashboardBlueLight() {
    BiliLiveMiuixTheme(palette = AppPalette.HyperOSBlue, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.HyperOSBlue, AppDarkMode.Light),
            currentTab = MainTab.Dashboard,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewStats = sampleStats,
            previewDisk = sampleDisk,
        )
    }
}

@Preview(name = "Dashboard_BiliLive_Green_Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewDashboardGreenLight() {
    BiliLiveMiuixTheme(palette = AppPalette.BiliLiveGreen, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.BiliLiveGreen, AppDarkMode.Light),
            currentTab = MainTab.Dashboard,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewStats = sampleStats,
            previewDisk = sampleDisk,
        )
    }
}

@Preview(name = "Queue_HyperOS_Blue_Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewQueueBlueLight() {
    BiliLiveMiuixTheme(palette = AppPalette.HyperOSBlue, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.HyperOSBlue, AppDarkMode.Light),
            currentTab = MainTab.Queue,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewTasks = sampleTasks,
        )
    }
}

@Preview(name = "Queue_BiliLive_Green_Light", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewQueueGreenLight() {
    BiliLiveMiuixTheme(palette = AppPalette.BiliLiveGreen, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.BiliLiveGreen, AppDarkMode.Light),
            currentTab = MainTab.Queue,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewTasks = sampleTasks,
        )
    }
}

@Preview(name = "Monitor_Collapsed_TopLeft_Blue", widthDp = 412, heightDp = 915, showBackground = true)
@Composable
fun PreviewMonitorCollapsedBlue() {
    BiliLiveMiuixTheme(palette = AppPalette.HyperOSBlue, darkMode = AppDarkMode.Light) {
        MainShellContent(
            session = previewSession(AppPalette.HyperOSBlue, AppDarkMode.Light),
            currentTab = MainTab.Monitor,
            onSelectTab = {},
            onNavigate = {},
            onLogout = {},
            onToast = {},
            previewRooms = sampleRooms,
            previewForcedCollapse = 1f,
        )
    }
}
