package com.lmline.app

import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Local playback for an audio attachment. This does not upload or send audio.
 * The caller must retain read access to the supplied content URI.
 */
@Composable
internal fun VoiceBar(uri: Uri) {
    val context = LocalContext.current
    var player by remember(uri) { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember(uri) { mutableStateOf(false) }
    var playing by remember(uri) { mutableStateOf(false) }
    var failed by remember(uri) { mutableStateOf(false) }
    var duration by remember(uri) { mutableIntStateOf(0) }
    var position by remember(uri) { mutableIntStateOf(0) }
    var retry by remember(uri) { mutableIntStateOf(0) }

    DisposableEffect(uri, retry) {
        val media = MediaPlayer()
        var disposed = false
        prepared = false
        playing = false
        failed = false
        duration = 0
        position = 0
        player = media

        media.setOnPreparedListener { ready ->
            if (!disposed) {
                duration = ready.duration.coerceAtLeast(0)
                prepared = true
                failed = false
            }
        }
        media.setOnCompletionListener { completed ->
            if (!disposed) {
                playing = false
                position = 0
                runCatching { completed.seekTo(0) }
            }
        }
        media.setOnErrorListener { _, _, _ ->
            if (!disposed) {
                playing = false
                prepared = false
                failed = true
            }
            true
        }

        try {
            media.setDataSource(context, uri)
            media.prepareAsync()
        } catch (_: Exception) {
            failed = true
        }

        onDispose {
            disposed = true
            media.setOnPreparedListener(null)
            media.setOnCompletionListener(null)
            media.setOnErrorListener(null)
            runCatching { media.release() }
            if (player === media) player = null
        }
    }

    LaunchedEffect(player, playing, prepared) {
        while (playing && prepared) {
            position = player?.let { runCatching { it.currentPosition }.getOrDefault(position) } ?: position
            delay(200)
        }
    }

    val durationLabel = formatAudioDuration(duration)
    val positionLabel = formatAudioDuration(position)

    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                enabled = prepared && !failed,
                onClick = {
                    val active = player ?: return@IconButton
                    runCatching {
                        if (playing) {
                            active.pause()
                            playing = false
                        } else {
                            if (duration > 0 && position >= duration) {
                                active.seekTo(0)
                                position = 0
                            }
                            active.start()
                            playing = true
                        }
                    }.onFailure {
                        playing = false
                        failed = true
                    }
                }
            ) {
                Icon(
                    imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "إيقاف مؤقت" else "تشغيل الملف الصوتي"
                )
            }
            Column(Modifier.weight(1f)) {
                Slider(
                    value = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f,
                    onValueChange = { fraction ->
                        val target = (fraction * duration).toInt().coerceIn(0, duration)
                        position = target
                        if (prepared) runCatching { player?.seekTo(target) }
                    },
                    enabled = prepared && duration > 0
                )
                Text(
                    if (failed) "تعذر تشغيل الملف الصوتي"
                    else if (!prepared) "جارٍ تجهيز الملف الصوتي…"
                    else "$positionLabel / $durationLabel",
                    fontSize = 11.sp
                )
            }
            if (failed) {
                IconButton(onClick = { retry++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = "إعادة المحاولة")
                }
            }
        }
    }
}

private fun formatAudioDuration(milliseconds: Int): String {
    val totalSeconds = milliseconds.coerceAtLeast(0) / 1000
    return String.format(Locale.US, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
}
