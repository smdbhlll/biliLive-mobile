package com.bililive.mobile.ui.components

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.bililive.mobile.data.LiveDanmakuMessage
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import top.yukonga.miuix.kmp.basic.Text
import java.util.concurrent.TimeUnit

/**
 * Media3 ExoPlayer video/live stream surface with optional real-time Danmaku & SuperChat overlay.
 * Automatically degrades to a clean placeholder during Compose @Preview inspection mode.
 */
@OptIn(UnstableApi::class)
@Composable
fun BiliMediaPlayerBox(
    streamUrl: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    volume: Float = 1f,
    useController: Boolean = true,
    danmakuOverlay: List<LiveDanmakuMessage> = emptyList(),
    showDanmaku: Boolean = true,
    subtitleText: String? = null,
    seekToMs: Long? = null,
    onPositionChanged: ((Long, Long) -> Unit)? = null,
) {
    val isPreview = LocalInspectionMode.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0E1117)),
    ) {
        if (isPreview || streamUrl.isBlank()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (streamUrl.isBlank()) "等待流地址..." else "Media3 实时播放器画面",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp,
                )
            }
        } else {
            val context = LocalContext.current
            val exoPlayer = remember(context) {
                val okClient = OkHttpClient.Builder()
                    .connectTimeout(15, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .followRedirects(true)
                    .build()
                val dsFactory = OkHttpDataSource.Factory(okClient)
                    .setUserAgent("Mozilla/5.0 (Linux; Android 15) biliLive-mobile/4.3.0")
                ExoPlayer.Builder(context)
                    .setMediaSourceFactory(DefaultMediaSourceFactory(dsFactory))
                    .build()
                    .apply {
                        playWhenReady = true
                        repeatMode = Player.REPEAT_MODE_OFF
                    }
            }

            LaunchedEffect(streamUrl) {
                exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }

            LaunchedEffect(muted, volume) {
                exoPlayer.volume = if (muted) 0f else volume.coerceIn(0f, 1f)
            }

            LaunchedEffect(seekToMs) {
                if (seekToMs != null && seekToMs >= 0L) {
                    exoPlayer.seekTo(seekToMs)
                }
            }

            if (onPositionChanged != null) {
                LaunchedEffect(exoPlayer) {
                    while (true) {
                        onPositionChanged(
                            exoPlayer.currentPosition.coerceAtLeast(0L),
                            exoPlayer.duration.coerceAtLeast(0L),
                        )
                        delay(400L)
                    }
                }
            }

            DisposableEffect(exoPlayer) {
                onDispose {
                    exoPlayer.release()
                }
            }

            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        this.useController = useController
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { view ->
                    view.useController = useController
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Real-time Danmaku & SuperChat overlay
        if (showDanmaku && danmakuOverlay.isNotEmpty()) {
            val scItems = danmakuOverlay.filter { it.type == "super_chat" }.takeLast(2)
            val comments = danmakuOverlay.filter { it.type != "super_chat" }.takeLast(4)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                comments.forEach { msg ->
                    val dmColor = if (msg.color > 0) Color(0xFF000000 or msg.color) else Color.White
                    Text(
                        text = msg.text,
                        color = dmColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.42f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                scItems.forEach { sc ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFD97706).copy(alpha = 0.9f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "SC ¥${sc.price.toInt()}",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${sc.user}: ${sc.text}",
                            color = Color.White,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // Subtitle overlay (for VideoCut / VOD)
        if (!subtitleText.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 44.dp, start = 12.dp, end = 12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = subtitleText,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
