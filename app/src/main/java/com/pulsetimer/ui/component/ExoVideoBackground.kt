package com.pulsetimer.ui.component

import android.media.MediaCodec
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters

/**
 * Видеофон на Media3 ExoPlayer.
 *
 * Почему не `VideoView`: у `MediaPlayer.setLooping(true)` на стыке цикла
 * заметна пауза, а ExoPlayer с `REPEAT_MODE_ONE` и `SeekParameters.CLOSEST_SYNC`
 * перезапускает ролик мягче. Ресурсы: аппаратное декодирование, звук выключен,
 * буферы уменьшены до локального файла, поверхность — `SurfaceView` без
 * лишнего копирования в GPU.
 *
 * Если файл не открылся (неподдерживаемый кодек), вызывается [onError] —
 * экран переключается на запасной путь через `VideoView`.
 */
@Composable
fun ExoVideoBackground(
    uri: String,
    isPaused: Boolean,
    loop: Boolean,
    pauseOnTimerPause: Boolean,
    onError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnError by rememberUpdatedState(onError)
    val player = remember(context) {
        ExoPlayer.Builder(context)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(500, 1_000, 250, 500)
                    .build()
            )
            .build()
            .apply {
                volume = 0f
                setSeekParameters(SeekParameters.CLOSEST_SYNC)
                videoScalingMode = MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT_WITH_CROPPING
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                currentOnError()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.clearVideoSurface()
            player.release()
        }
    }

    LaunchedEffect(player, uri) {
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
    }

    LaunchedEffect(player, isPaused, loop, pauseOnTimerPause) {
        player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.playWhenReady = !(isPaused && pauseOnTimerPause)
    }

    AndroidView(
        factory = { viewContext ->
            SurfaceView(viewContext).also { surfaceView ->
                player.setVideoSurfaceView(surfaceView)
            }
        },
        modifier = modifier.fillMaxSize()
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
    )
}
