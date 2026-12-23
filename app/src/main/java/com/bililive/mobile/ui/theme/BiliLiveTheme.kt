package com.bililive.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

enum class AppPalette(val id: String, val label: String, val subtitle: String, val seedColor: Color) {
    HyperOSBlue(
        id = "hyperos_blue",
        label = "HyperOS 小米蓝",
        subtitle = "Miuix 原生极简质感 · #3482FF",
        seedColor = Color(0xFF3482FF),
    ),
    BiliLiveGreen(
        id = "bililive_green",
        label = "biliLive 品牌绿",
        subtitle = "延续桌面端经典主色 · #18A058",
        seedColor = Color(0xFF18A058),
    ),
    ;

    companion object {
        fun fromId(id: String?): AppPalette = entries.find { it.id == id } ?: HyperOSBlue
    }
}

enum class AppDarkMode(val id: String, val label: String) {
    System("system", "跟随系统"),
    Light("light", "浅色模式"),
    Dark("dark", "深色模式"),
    ;

    companion object {
        fun fromId(id: String?): AppDarkMode = entries.find { it.id == id } ?: System
    }
}

val LocalAppPalette = compositionLocalOf { AppPalette.HyperOSBlue }
val LocalAppDarkMode = compositionLocalOf { AppDarkMode.System }
val LocalIsDarkActive = compositionLocalOf { false }

object StatusColors {
    val LiveRed = Color(0xFFFF3B30)
    val RecordingGreen = Color(0xFF18A058)
    val WarningAmber = Color(0xFFFF9500)
    val ErrorRed = Color(0xFFFF4D4F)
    val InfoBlue = Color(0xFF3482FF)

    fun forPlatform(platform: String): Color = when (platform.lowercase()) {
        "bilibili", "bili" -> Color(0xFFFB7299)
        "douyu" -> Color(0xFFFF6D00)
        "huya" -> Color(0xFFFFA000)
        "douyin" -> Color(0xFF25F4EE)
        "xhs", "xiaohongshu" -> Color(0xFFFF2442)
        "tiktok" -> Color(0xFFFE2C55)
        "kuaishou" -> Color(0xFFFF5000)
        else -> Color(0xFF6B7280)
    }

    fun platformLabel(platform: String): String = when (platform.lowercase()) {
        "bilibili", "bili" -> "B站"
        "douyu" -> "斗鱼"
        "huya" -> "虎牙"
        "douyin" -> "抖音"
        "xhs", "xiaohongshu" -> "小红书"
        "tiktok" -> "TikTok"
        "kuaishou" -> "快手"
        else -> platform.ifBlank { "未知" }
    }
}

@Composable
fun BiliLiveMiuixTheme(
    palette: AppPalette = AppPalette.HyperOSBlue,
    darkMode: AppDarkMode = AppDarkMode.System,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (darkMode) {
        AppDarkMode.System -> systemDark
        AppDarkMode.Light -> false
        AppDarkMode.Dark -> true
    }

    val controller = remember(palette, darkMode, isDark) {
        when (palette) {
            AppPalette.HyperOSBlue -> {
                val mode = when (darkMode) {
                    AppDarkMode.System -> ColorSchemeMode.System
                    AppDarkMode.Light -> ColorSchemeMode.Light
                    AppDarkMode.Dark -> ColorSchemeMode.Dark
                }
                ThemeController(colorSchemeMode = mode, isDark = isDark)
            }
            AppPalette.BiliLiveGreen -> {
                val mode = when (darkMode) {
                    AppDarkMode.System -> ColorSchemeMode.MonetSystem
                    AppDarkMode.Light -> ColorSchemeMode.MonetLight
                    AppDarkMode.Dark -> ColorSchemeMode.MonetDark
                }
                ThemeController(
                    colorSchemeMode = mode,
                    keyColor = palette.seedColor,
                    colorSpec = ThemeColorSpec.Spec2021,
                    paletteStyle = ThemePaletteStyle.Vibrant,
                    isDark = isDark,
                )
            }
        }
    }

    CompositionLocalProvider(
        LocalAppPalette provides palette,
        LocalAppDarkMode provides darkMode,
        LocalIsDarkActive provides isDark,
    ) {
        MiuixTheme(
            controller = controller,
            content = content,
        )
    }
}
