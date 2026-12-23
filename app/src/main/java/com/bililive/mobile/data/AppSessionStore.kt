package com.bililive.mobile.data

import android.content.Context
import android.content.SharedPreferences
import com.bililive.mobile.core.RustCore
import com.bililive.mobile.ui.theme.AppDarkMode
import com.bililive.mobile.ui.theme.AppPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AppSessionState(
    val serverUrl: String = "http://127.0.0.1:18010",
    val passKey: String = "",
    val isLoggedIn: Boolean = false,
    val serverVersion: String = "",
    val palette: AppPalette = AppPalette.HyperOSBlue,
    val darkMode: AppDarkMode = AppDarkMode.System,
    val runningTaskNum: Int = 0,
    val appConfig: JsonObject = JsonObject(emptyMap()),
    val biliUsers: List<BiliUserItem> = emptyList(),
    val douyuUsers: List<DouyuUserItem> = emptyList(),
    val danmuPresets: List<NamedPreset> = emptyList(),
    val videoPresets: List<NamedPreset> = emptyList(),
    val ffmpegOptions: List<FfmpegOptionGroup> = emptyList(),
    val subtitlePresets: List<NamedPreset> = emptyList(),
    val activeUid: Long? = null,
)

class AppSessionStore(context: Context? = null) {
    private val prefs: SharedPreferences? =
        context?.getSharedPreferences("bililive_mobile_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(
        AppSessionState(
            serverUrl = prefs?.getString("server_url", "http://127.0.0.1:18010") ?: "http://127.0.0.1:18010",
            passKey = prefs?.getString("pass_key", "") ?: "",
            isLoggedIn = prefs?.getBoolean("is_logged_in", false) ?: false,
            palette = AppPalette.fromId(prefs?.getString("theme_palette", AppPalette.HyperOSBlue.id)),
            darkMode = AppDarkMode.fromId(prefs?.getString("theme_dark_mode", AppDarkMode.System.id)),
        ),
    )
    val state: StateFlow<AppSessionState> = _state.asStateFlow()

    private val _toast = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val toast: SharedFlow<String> = _toast.asSharedFlow()

    private var sseTaskJob: Job? = null

    init {
        val current = _state.value
        RustCore.configure(current.serverUrl, current.passKey)
        BiliLiveApi.onUnauthorized = {
            logout("登录鉴权已失效 (401)，请重新输入密钥")
        }
        if (current.isLoggedIn) {
            bootstrapSession()
        }
    }

    fun showToast(message: String) {
        _toast.tryEmit(message)
    }

    fun setPalette(palette: AppPalette) {
        prefs?.edit()?.putString("theme_palette", palette.id)?.apply()
        _state.update { it.copy(palette = palette) }
    }

    fun setDarkMode(darkMode: AppDarkMode) {
        prefs?.edit()?.putString("theme_dark_mode", darkMode.id)?.apply()
        _state.update { it.copy(darkMode = darkMode) }
    }

    fun loginSuccess(serverUrl: String, passKey: String, version: String) {
        RustCore.configure(serverUrl, passKey)
        prefs?.edit()
            ?.putString("server_url", serverUrl)
            ?.putString("pass_key", passKey)
            ?.putBoolean("is_logged_in", true)
            ?.apply()
        _state.update {
            it.copy(
                serverUrl = serverUrl,
                passKey = passKey,
                isLoggedIn = true,
                serverVersion = version,
            )
        }
        bootstrapSession()
    }

    fun logout(reason: String? = null) {
        sseTaskJob?.cancel()
        sseTaskJob = null
        prefs?.edit()?.putBoolean("is_logged_in", false)?.putString("pass_key", "")?.apply()
        _state.update {
            it.copy(
                isLoggedIn = false,
                passKey = "",
                runningTaskNum = 0,
            )
        }
        if (!reason.isNullOrBlank()) {
            showToast(reason)
        }
    }

    fun bootstrapSession() {
        refreshGlobalData()
        startRunningTaskSse()
    }

    fun refreshGlobalData() {
        scope.launch {
            runCatching { BiliLiveApi.getVersion() }.onSuccess { v ->
                _state.update { it.copy(serverVersion = v) }
            }
            runCatching { BiliLiveApi.getAppConfig() }.onSuccess { cfg ->
                val uid = cfg["uid"]?.jsonPrimitive?.content?.toLongOrNull()
                _state.update { it.copy(appConfig = cfg, activeUid = uid) }
            }
            runCatching { BiliLiveApi.listBiliUsers() }.onSuccess { list ->
                _state.update { it.copy(biliUsers = list) }
            }
            runCatching { BiliLiveApi.listDouyuUsers() }.onSuccess { list ->
                _state.update { it.copy(douyuUsers = list) }
            }
            runCatching { BiliLiveApi.listDanmuPresets() }.onSuccess { list ->
                _state.update { it.copy(danmuPresets = list) }
            }
            runCatching { BiliLiveApi.listVideoPresets() }.onSuccess { list ->
                _state.update { it.copy(videoPresets = list) }
            }
            runCatching { BiliLiveApi.listFfmpegOptions() }.onSuccess { list ->
                _state.update { it.copy(ffmpegOptions = list) }
            }
            runCatching { BiliLiveApi.listSubtitleStylePresets() }.onSuccess { list ->
                _state.update { it.copy(subtitlePresets = list) }
            }
        }
    }

    private fun startRunningTaskSse() {
        sseTaskJob?.cancel()
        sseTaskJob = scope.launch {
            RustCore.sseFlow("/sse/task/runningNum", reconnect = true).collect { ev ->
                if (ev.eventType == "message") {
                    val num = runCatching {
                        ev.payload.jsonObject["num"]?.jsonPrimitive?.intOrNull
                    }.getOrNull()
                    if (num != null) {
                        _state.update { it.copy(runningTaskNum = num) }
                    }
                } else if (ev.eventType == "unauthorized") {
                    logout("SSE 鉴权失效，请重新登录")
                }
            }
        }
    }
}
