package com.bililive.mobile.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.bililive.mobile.data.BiliLiveApi
import com.bililive.mobile.data.CommonFileItem
import com.bililive.mobile.ui.theme.StatusColors
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

object Formatters {
    fun durationSeconds(seconds: Double?): String {
        val total = (seconds ?: 0.0).toLong().coerceAtLeast(0L)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun durationHoursMinutes(seconds: Double?): String {
        val total = (seconds ?: 0.0).toLong().coerceAtLeast(0L)
        val h = total / 3600
        val m = (total % 3600) / 60
        return when {
            h >= 24 -> "${h / 24}天 ${h % 24}小时"
            h > 0 -> "${h}小时 ${m}分"
            else -> "${m}分 ${total % 60}秒"
        }
    }

    fun fileSize(bytes: Long?): String {
        val b = (bytes ?: 0L).coerceAtLeast(0L)
        return when {
            b >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", b / 1_073_741_824.0)
            b >= 1_048_576L -> String.format(Locale.US, "%.1f MB", b / 1_048_576.0)
            b >= 1024L -> String.format(Locale.US, "%.1f KB", b / 1024.0)
            else -> "$b B"
        }
    }

    fun dateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "--"
        val normalized = if (millis < 10_000_000_000L) millis * 1000L else millis
        return SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(normalized))
    }

    fun fullDateTime(millis: Long?): String {
        if (millis == null || millis <= 0L) return "--"
        val normalized = if (millis < 10_000_000_000L) millis * 1000L else millis
        return SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(normalized))
    }
}

/**
 * Compact HyperOS-style collapsible top bar.
 * Starts compact (62dp) and smoothly collapses to 42dp with the title tucked to the top-left
 * as the associated [listState] scrolls down.
 */
@Composable
fun CompactCollapsibleTopBar(
    title: String,
    subtitle: String = "",
    listState: LazyListState = rememberLazyListState(),
    forcedCollapseFraction: Float? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val collapseThresholdPx = with(LocalDensity.current) { 56.dp.toPx() }
    val scrollFraction by remember(listState, collapseThresholdPx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                collapseThresholdPx <= 0f -> 0f
                else -> (listState.firstVisibleItemScrollOffset / collapseThresholdPx).coerceIn(0f, 1f)
            }
        }
    }
    val fraction = forcedCollapseFraction?.coerceIn(0f, 1f) ?: scrollFraction

    val barHeight = lerp(if (subtitle.isNotBlank()) 60.dp else 52.dp, 42.dp, fraction)
    val titleFontSize = (23f - 6f * fraction).sp
    val subtitleAlpha = (1f - fraction * 1.8f).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .padding(horizontal = 14.dp),
        ) {
            // Title + fading subtitle anchored at top-left / center-start
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(end = 112.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    fontSize = titleFontSize,
                    fontWeight = if (fraction > 0.5f) FontWeight.SemiBold else FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank() && subtitleAlpha > 0.02f) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .height(lerp(15.dp, 0.dp, (fraction * 1.4f).coerceIn(0f, 1f)))
                            .alpha(subtitleAlpha),
                    )
                }
            }

            // Right-aligned compact action icons
            Row(
                modifier = Modifier.align(Alignment.CenterEnd),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                content = actions,
            )
        }
        if (fraction > 0.08f) {
            HorizontalDivider(modifier = Modifier.alpha((fraction * 1.2f).coerceIn(0f, 1f)))
        }
    }
}

@Composable
fun SubPageTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MiuixTheme.colorScheme.surface)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "返回",
                    tint = MiuixTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                actions()
            }
        }
        HorizontalDivider()
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    showDot: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun PlatformPill(platform: String, modifier: Modifier = Modifier) {
    StatusPill(
        text = StatusColors.platformLabel(platform),
        color = StatusColors.forPlatform(platform),
        modifier = modifier,
    )
}

@Composable
fun FilterChipStrip(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (key, label) ->
            val selected = key == selectedKey
            val bg = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.surfaceContainer
            val fg = if (selected) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurfaceVariantSummary
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .clickable { onSelect(key) }
                    .padding(horizontal = 13.dp, vertical = 7.dp),
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontSize = 13.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun MiuixSectionCard(
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        insideMargin = padding,
    ) {
        content()
    }
}

@Composable
fun StatMetricCard(
    label: String,
    value: String,
    subtitle: String? = null,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Card(
        modifier = modifier,
        insideMargin = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = value,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote2,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun EmptyPlaceholderCard(
    title: String,
    subtitle: String,
    icon: ImageVector = Icons.Rounded.FolderOpen,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 16.dp),
        insideMargin = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.6f),
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = title,
                style = MiuixTheme.textStyles.headline2,
                color = MiuixTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.footnote1,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                TextButton(
                    text = actionLabel,
                    onClick = onAction,
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
fun LoadingCenter(label: String = "加载中...") {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        InfiniteProgressIndicator()
        Text(
            text = label,
            style = MiuixTheme.textStyles.footnote1,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
fun DanmakuHeatmapBar(
    buckets: List<Number>,
    accentColor: Color = MiuixTheme.colorScheme.primary,
    modifier: Modifier = Modifier
        .fillMaxWidth()
        .height(40.dp),
) {
    val values = buckets.map { it.toFloat().coerceAtLeast(0f) }
    val peak = max(values.maxOrNull() ?: 1f, 1f)
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val barWidth = (size.width / values.size).coerceAtLeast(2f)
        values.forEachIndexed { i, v ->
            val ratio = (v / peak).coerceIn(0.06f, 1f)
            val h = size.height * ratio
            drawRect(
                color = accentColor.copy(alpha = 0.35f + 0.65f * ratio),
                topLeft = Offset(i * barWidth, size.height - h),
                size = Size((barWidth - 1.5f).coerceAtLeast(1f), h),
            )
        }
    }
}

@Composable
fun QrCodeImage(
    content: String,
    sizePx: Int = 512,
    modifier: Modifier = Modifier.size(220.dp),
) {
    val bitmap = remember(content, sizePx) {
        if (content.isBlank()) null
        else runCatching {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }
    if (bitmap != null) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "登录二维码",
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Reusable Miuix modal dialog to pick remote server files or directories via `GET /common/files`.
 */
@Composable
fun ServerFilePickerDialog(
    show: Boolean,
    title: String = "选择服务器文件",
    exts: String? = null,
    directoryOnly: Boolean = false,
    initialPath: String = "",
    onDismiss: () -> Unit,
    onPicked: (String) -> Unit,
) {
    var currentPath by remember(show) { mutableStateOf(initialPath) }
    var parentPath by remember(show) { mutableStateOf("") }
    var items by remember(show) { mutableStateOf<List<CommonFileItem>>(emptyList()) }
    var loading by remember(show) { mutableStateOf(false) }
    var errorMsg by remember(show) { mutableStateOf<String?>(null) }
    var manualPath by remember(show) { mutableStateOf(initialPath) }
    val scope = rememberCoroutineScope()

    fun loadDir(path: String) {
        scope.launch {
            loading = true
            errorMsg = null
            runCatching {
                BiliLiveApi.listCommonFiles(
                    path = path,
                    exts = exts,
                    type = if (directoryOnly) "directory" else null,
                )
            }.onSuccess { resp ->
                items = resp.list
                parentPath = resp.parent
                currentPath = path
                manualPath = path
            }.onFailure {
                errorMsg = it.message ?: "无法列出文件"
            }
            loading = false
        }
    }

    LaunchedEffect(show) {
        if (show) loadDir(initialPath)
    }

    WindowDialog(
        show = show,
        title = title,
        summary = currentPath.ifBlank { "服务器根目录" },
        onDismissRequest = onDismiss,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextField(
                    value = manualPath,
                    onValueChange = { manualPath = it },
                    label = "路径",
                    useLabelAsPlaceholder = true,
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { loadDir(manualPath) }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新",
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
            }

            if (parentPath.isNotBlank() || currentPath.isNotBlank()) {
                TextButton(
                    text = "返回上一级 (${parentPath.ifBlank { "根目录" }})",
                    onClick = { loadDir(parentPath) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (loading) {
                LoadingCenter("读取目录...")
            } else if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = StatusColors.ErrorRed,
                    style = MiuixTheme.textStyles.footnote1,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                ) {
                    items(items, key = { it.path }) { file ->
                        val isDir = file.type == "directory"
                        val icon = when {
                            isDir -> Icons.Rounded.Folder
                            file.name.endsWith(".xml", true) || file.name.endsWith(".ass", true) || file.name.endsWith(".srt", true) ->
                                Icons.Rounded.Subtitles
                            file.name.endsWith(".mp4", true) || file.name.endsWith(".flv", true) || file.name.endsWith(".mkv", true) || file.name.endsWith(".ts", true) ->
                                Icons.Rounded.Movie
                            else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    if (isDir) loadDir(file.path)
                                    else {
                                        onPicked(file.path)
                                        onDismiss()
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isDir) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MiuixTheme.textStyles.body2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!isDir && file.size != null) {
                                    Text(
                                        text = Formatters.fileSize(file.size),
                                        style = MiuixTheme.textStyles.footnote2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    )
                                }
                            }
                            if (!isDir) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "选择",
                                    tint = MiuixTheme.colorScheme.primary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TextButton(
                    text = "取消",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = if (directoryOnly) "选择当前目录" else "确认路径",
                    onClick = {
                        val target = manualPath.ifBlank { currentPath }
                        if (target.isNotBlank()) {
                            onPicked(target)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}
