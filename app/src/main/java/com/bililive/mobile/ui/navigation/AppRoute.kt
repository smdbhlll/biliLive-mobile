package com.bililive.mobile.ui.navigation

enum class MainTab(val index: Int, val label: String) {
    Monitor(0, "监看"),
    Dashboard(1, "看板"),
    Tools(2, "工具"),
    Queue(3, "队列"),
    Mine(4, "我的"),
}

sealed interface AppScreen {
    data object Login : AppScreen
    data class MainShell(val initialTab: MainTab = MainTab.Monitor) : AppScreen

    // Monitor & Live
    data object MonitorRoom : AppScreen
    data class LivePlayer(
        val recorderId: String,
        val owner: String,
        val title: String,
        val streamUrl: String = "",
    ) : AppScreen

    data class StreamerDetail(
        val recorderId: String,
        val owner: String = "",
        val platform: String = "",
        val roomId: String = "",
    ) : AppScreen

    data class LiveHistory(
        val roomId: String,
        val platform: String,
        val owner: String = "",
        val liveId: String? = null,
        val initialDate: String? = null,
    ) : AppScreen

    // Media & Preview
    data class VideoPlayer(
        val videoId: String,
        val title: String = "视频播放",
        val videoType: String = "",
        val danmaId: String? = null,
    ) : AppScreen

    data class DanmakuPreview(
        val filepath: String = "",
    ) : AppScreen

    // All Tools
    data object ToolBurnHome : AppScreen
    data object ToolVideoCut : AppScreen
    data object ToolBiliUpload : AppScreen
    data object ToolConvert2Mp4 : AppScreen
    data object ToolVideoMerge : AppScreen
    data object ToolFlvRepair : AppScreen
    data object ToolBiliDownload : AppScreen
    data object ToolVideoSubscribe : AppScreen
    data object ToolDanmakuFactory : AppScreen
    data object ToolFileSync : AppScreen

    // Account, Logs, Theme, Settings & About
    data object UserManage : AppScreen
    data object LogViewer : AppScreen
    data object ThemeSettings : AppScreen
    data class SettingsHub(val initialSection: String? = null, val roomId: String? = null) : AppScreen
    data object About : AppScreen
}
