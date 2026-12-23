package com.bililive.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.data.AppSessionState
import com.bililive.mobile.data.AppSessionStore
import com.bililive.mobile.data.DashboardStats
import com.bililive.mobile.data.DiskSpaceInfo
import com.bililive.mobile.data.RecorderSummary
import com.bililive.mobile.data.TaskItem
import com.bililive.mobile.ui.navigation.AppScreen
import com.bililive.mobile.ui.navigation.MainTab
import com.bililive.mobile.ui.screens.auth.LoginScreen
import com.bililive.mobile.ui.screens.dashboard.DashboardScreen
import com.bililive.mobile.ui.screens.media.DanmakuPreviewScreen
import com.bililive.mobile.ui.screens.media.VideoPlayerScreen
import com.bililive.mobile.ui.screens.mine.AboutScreen
import com.bililive.mobile.ui.screens.mine.LogViewerScreen
import com.bililive.mobile.ui.screens.mine.MineHubScreen
import com.bililive.mobile.ui.screens.mine.ThemeSettingsScreen
import com.bililive.mobile.ui.screens.mine.UserManageScreen
import com.bililive.mobile.ui.screens.monitor.LiveHistoryScreen
import com.bililive.mobile.ui.screens.monitor.LivePlayerScreen
import com.bililive.mobile.ui.screens.monitor.MonitorRoomScreen
import com.bililive.mobile.ui.screens.monitor.RecorderListScreen
import com.bililive.mobile.ui.screens.monitor.StreamerDetailScreen
import com.bililive.mobile.ui.screens.queue.QueueAndFilesScreen
import com.bililive.mobile.ui.screens.settings.SettingsHubScreen
import com.bililive.mobile.ui.screens.tools.ToolBiliDownloadScreen
import com.bililive.mobile.ui.screens.tools.ToolBiliUploadScreen
import com.bililive.mobile.ui.screens.tools.ToolBurnHomeScreen
import com.bililive.mobile.ui.screens.tools.ToolConvert2Mp4Screen
import com.bililive.mobile.ui.screens.tools.ToolDanmakuFactoryScreen
import com.bililive.mobile.ui.screens.tools.ToolFileSyncScreen
import com.bililive.mobile.ui.screens.tools.ToolFlvRepairScreen
import com.bililive.mobile.ui.screens.tools.ToolVideoCutScreen
import com.bililive.mobile.ui.screens.tools.ToolVideoMergeScreen
import com.bililive.mobile.ui.screens.tools.ToolVideoSubscribeScreen
import com.bililive.mobile.ui.screens.tools.ToolsHubScreen
import com.bililive.mobile.ui.theme.BiliLiveMiuixTheme
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun BiliLiveApp(store: AppSessionStore) {
    val session by store.state.collectAsState()
    var toastText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        store.toast.collect { msg ->
            toastText = msg
            delay(2600L)
            if (toastText == msg) toastText = null
        }
    }

    BiliLiveMiuixTheme(
        palette = session.palette,
        darkMode = session.darkMode,
    ) {
        val backStack = remember(session.isLoggedIn) {
            mutableStateListOf<AppScreen>(
                if (session.isLoggedIn) AppScreen.MainShell() else AppScreen.Login,
            )
        }
        var currentTab by remember { mutableStateOf(MainTab.Monitor) }

        fun push(screen: AppScreen) {
            backStack.add(screen)
        }

        fun pop() {
            if (backStack.size > 1) {
                backStack.removeAt(backStack.lastIndex)
            }
        }

        BackHandler(enabled = backStack.size > 1) {
            pop()
        }

        val currentScreen = backStack.last()

        Box(modifier = Modifier.fillMaxSize()) {
            when (currentScreen) {
                is AppScreen.Login -> {
                    LoginScreen(
                        initialUrl = session.serverUrl,
                        initialPassKey = session.passKey,
                        currentPalette = session.palette,
                        onSelectPalette = { store.setPalette(it) },
                        onLoginSuccess = { url, key, ver ->
                            store.loginSuccess(url, key, ver)
                            backStack.clear()
                            backStack.add(AppScreen.MainShell())
                        },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.MainShell -> {
                    MainShellContent(
                        session = session,
                        currentTab = currentTab,
                        onSelectTab = { currentTab = it },
                        onNavigate = { push(it) },
                        onLogout = { store.logout("已退出当前服务器") },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.MonitorRoom -> {
                    MonitorRoomScreen(
                        onBack = { pop() },
                        onOpenFullPlayer = { rec, streamUrl ->
                            push(AppScreen.LivePlayer(rec.id, rec.displayName, rec.displayTitle, streamUrl))
                        },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.LivePlayer -> {
                    LivePlayerScreen(
                        recorderId = currentScreen.recorderId,
                        owner = currentScreen.owner,
                        title = currentScreen.title,
                        initialStreamUrl = currentScreen.streamUrl,
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.StreamerDetail -> {
                    StreamerDetailScreen(
                        recorderId = currentScreen.recorderId,
                        owner = currentScreen.owner,
                        platform = currentScreen.platform,
                        roomId = currentScreen.roomId,
                        onBack = { pop() },
                        onWatchLive = { rec ->
                            push(AppScreen.LivePlayer(rec.id, rec.displayName, rec.displayTitle))
                        },
                        onOpenHistory = { rid, plat, own, lid ->
                            push(AppScreen.LiveHistory(rid, plat, own, lid))
                        },
                        onPlayVideo = { vid, title, dmId ->
                            push(AppScreen.VideoPlayer(vid, title, "", dmId))
                        },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.LiveHistory -> {
                    LiveHistoryScreen(
                        roomId = currentScreen.roomId,
                        platform = currentScreen.platform,
                        owner = currentScreen.owner,
                        liveId = currentScreen.liveId,
                        onBack = { pop() },
                        onPlayVideo = { vid, title, dmId ->
                            push(AppScreen.VideoPlayer(vid, title, "", dmId))
                        },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.VideoPlayer -> {
                    VideoPlayerScreen(
                        videoId = currentScreen.videoId,
                        title = currentScreen.title,
                        videoType = currentScreen.videoType,
                        danmaId = currentScreen.danmaId,
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.DanmakuPreview -> {
                    DanmakuPreviewScreen(
                        initialFilepath = currentScreen.filepath,
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.ToolBurnHome -> {
                    ToolBurnHomeScreen(
                        session = session,
                        onBack = { pop() },
                        onPreviewVideo = { vid, title, type, dm ->
                            push(AppScreen.VideoPlayer(vid, title, type, dm))
                        },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.ToolVideoCut -> {
                    ToolVideoCutScreen(
                        session = session,
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.ToolBiliUpload -> {
                    ToolBiliUploadScreen(
                        session = session,
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.ToolConvert2Mp4 -> {
                    ToolConvert2Mp4Screen(session = session, onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ToolVideoMerge -> {
                    ToolVideoMergeScreen(onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ToolFlvRepair -> {
                    ToolFlvRepairScreen(onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ToolBiliDownload -> {
                    ToolBiliDownloadScreen(onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ToolVideoSubscribe -> {
                    ToolVideoSubscribeScreen(onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ToolDanmakuFactory -> {
                    ToolDanmakuFactoryScreen(session = session, onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ToolFileSync -> {
                    ToolFileSyncScreen(onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.UserManage -> {
                    UserManageScreen(
                        session = session,
                        onRefreshSession = { store.refreshGlobalData() },
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.LogViewer -> {
                    LogViewerScreen(onBack = { pop() }, onToast = { store.showToast(it) })
                }

                is AppScreen.ThemeSettings -> {
                    ThemeSettingsScreen(
                        currentPalette = session.palette,
                        currentDarkMode = session.darkMode,
                        onSelectPalette = { store.setPalette(it) },
                        onSelectDarkMode = { store.setDarkMode(it) },
                        onBack = { pop() },
                    )
                }

                is AppScreen.SettingsHub -> {
                    SettingsHubScreen(
                        initialSection = currentScreen.initialSection,
                        initialRoomId = currentScreen.roomId,
                        currentPalette = session.palette,
                        currentDarkMode = session.darkMode,
                        onSelectPalette = { store.setPalette(it) },
                        onSelectDarkMode = { store.setDarkMode(it) },
                        onBack = { pop() },
                        onConfigSaved = { store.refreshGlobalData() },
                        onToast = { store.showToast(it) },
                    )
                }

                is AppScreen.About -> {
                    AboutScreen(
                        serverVersion = session.serverVersion,
                        onBack = { pop() },
                        onToast = { store.showToast(it) },
                    )
                }
            }

            // Floating HyperOS toast pill
            AnimatedVisibility(
                visible = toastText != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 86.dp, start = 24.dp, end = 24.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.92f))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = toastText.orEmpty(),
                        color = MiuixTheme.colorScheme.surface,
                        fontSize = 13.sp,
                    )
                }
            }
        }
    }
}

@Composable
fun MainShellContent(
    session: AppSessionState,
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onLogout: () -> Unit,
    onToast: (String) -> Unit,
    previewRooms: List<RecorderSummary>? = null,
    previewStats: DashboardStats? = null,
    previewDisk: DiskSpaceInfo? = null,
    previewTasks: List<TaskItem>? = null,
    previewForcedCollapse: Float? = null,
) {
    Scaffold(
        bottomBar = {
            CompactBottomBar(
                currentTab = currentTab,
                runningTaskNum = session.runningTaskNum,
                onSelectTab = onSelectTab,
            )
        },
    ) { innerPadding ->
        val bottomPad = PaddingValues(bottom = innerPadding.calculateBottomPadding())
        when (currentTab) {
            MainTab.Monitor -> RecorderListScreen(
                contentBottomPadding = bottomPad,
                onOpenMonitorRoom = { onNavigate(AppScreen.MonitorRoom) },
                onWatchLive = { rec -> onNavigate(AppScreen.LivePlayer(rec.id, rec.displayName, rec.displayTitle)) },
                onOpenStreamerDetail = { rec ->
                    onNavigate(AppScreen.StreamerDetail(rec.id, rec.displayName, rec.providerId, rec.channelId))
                },
                onOpenHistory = { rec ->
                    onNavigate(AppScreen.LiveHistory(rec.channelId, rec.providerId, rec.displayName))
                },
                onOpenWebhookRoom = { roomId -> onNavigate(AppScreen.SettingsHub("webhook", roomId)) },
                onToast = onToast,
                previewRooms = previewRooms,
                previewForcedCollapse = previewForcedCollapse,
            )

            MainTab.Dashboard -> DashboardScreen(
                contentBottomPadding = bottomPad,
                runningTaskNum = session.runningTaskNum,
                serverVersion = session.serverVersion,
                onJumpMonitor = { onSelectTab(MainTab.Monitor) },
                onJumpQueue = { onSelectTab(MainTab.Queue) },
                onOpenMonitorRoom = { onNavigate(AppScreen.MonitorRoom) },
                onOpenLogs = { onNavigate(AppScreen.LogViewer) },
                onToast = onToast,
                previewStats = previewStats,
                previewDisk = previewDisk,
            )

            MainTab.Tools -> ToolsHubScreen(
                contentBottomPadding = bottomPad,
                onNavigate = onNavigate,
            )

            MainTab.Queue -> QueueAndFilesScreen(
                contentBottomPadding = bottomPad,
                onPlayVideo = { vid, title, type, dm -> onNavigate(AppScreen.VideoPlayer(vid, title, type, dm)) },
                onPreviewDanmaku = { path -> onNavigate(AppScreen.DanmakuPreview(path)) },
                onToast = onToast,
                previewTasks = previewTasks,
            )

            MainTab.Mine -> MineHubScreen(
                contentBottomPadding = bottomPad,
                session = session,
                onNavigate = onNavigate,
                onLogout = onLogout,
            )
        }
    }
}

@Composable
private fun CompactBottomBar(
    currentTab: MainTab,
    runningTaskNum: Int,
    onSelectTab: (MainTab) -> Unit,
) {
    val items = listOf(
        Triple(MainTab.Monitor, Icons.Rounded.LiveTv, MainTab.Monitor.label),
        Triple(MainTab.Dashboard, Icons.Rounded.Dashboard, MainTab.Dashboard.label),
        Triple(MainTab.Tools, Icons.Rounded.Build, MainTab.Tools.label),
        Triple(
            MainTab.Queue,
            Icons.Rounded.Queue,
            if (runningTaskNum > 0) "${MainTab.Queue.label}($runningTaskNum)" else MainTab.Queue.label,
        ),
        Triple(MainTab.Mine, Icons.Rounded.Person, MainTab.Mine.label),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { (tab, icon, label) ->
                val selected = tab == currentTab
                val tint = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tint,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
