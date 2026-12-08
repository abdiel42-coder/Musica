package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.Track
import com.example.model.TrackSource
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun TrackArtwork(
    track: Track?,
    loadEmbeddedArt: (suspend (String) -> ByteArray?)? = null,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp,
    contentDescription: String? = null,
) {
    val shape = RoundedCornerShape(cornerRadius)
    var embeddedBitmap by remember(track?.uriString) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(track?.uriString, track?.source) {
        embeddedBitmap = null
        if (track != null && track.source == TrackSource.DEVICE && loadEmbeddedArt != null) {
            val bytes = loadEmbeddedArt(track.uriString)
            if (bytes != null) {
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) {
                    embeddedBitmap = bmp.asImageBitmap()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when {
            track?.artworkResId != null -> {
                Image(
                    painter = painterResource(id = track.artworkResId),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }

            embeddedBitmap != null -> {
                Image(
                    bitmap = embeddedBitmap!!,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }

            else -> {
                val accent = Color(track?.accentColorHex ?: 0xFF8F7CFFL)
                val bgBrush = Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.85f),
                        MaterialTheme.colorScheme.tertiaryContainer,
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgBrush),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = contentDescription,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun AnimatedEqualizerBars(
    isPlaying: Boolean,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "eq_phase",
    )

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val offsets = listOf(0f, 1.4f, 2.7f, 0.8f)
        offsets.forEach { offset ->
            val ratio = if (isPlaying) {
                0.28f + 0.72f * ((sin(phase + offset) + 1f) / 2f)
            } else {
                0.28f
            }
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16f * ratio).dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
fun InteractiveWaveformScrubber(
    trackId: String,
    progress: Float,
    isPlaying: Boolean,
    activeColor: Color,
    inactiveColor: Color,
    onSeekProgress: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "wave_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    val bars = remember(trackId) {
        val seed = abs(trackId.hashCode())
        List(44) { idx ->
            val v = sin(idx * 0.45 + (seed % 17)) * 0.35 + sin(idx * 1.15 + (seed % 7)) * 0.25
            (0.35f + abs(v.toFloat())).coerceIn(0.22f, 1f)
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekProgress(ratio)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val ratio = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekProgress(ratio)
                }
            },
    ) {
        val count = bars.size
        val step = size.width / count
        val barWidth = (step * 0.54f).coerceAtLeast(2.dp.toPx())
        val maxH = size.height * 0.88f
        val centerY = size.height / 2f

        bars.forEachIndexed { index, baseAmp ->
            val barRatio = index.toFloat() / (count - 1).coerceAtLeast(1)
            val isActive = barRatio <= progress
            val liveMod = if (isPlaying && isActive) {
                1f + 0.14f * sin(pulse + index * 0.6f)
            } else {
                1f
            }
            val barHeight = (maxH * baseAmp * liveMod).coerceIn(6.dp.toPx(), maxH)
            val left = index * step + (step - barWidth) / 2f
            drawRoundRect(
                color = if (isActive) activeColor else inactiveColor,
                topLeft = Offset(left, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    return "%02d:%02d".format(minutes, seconds)
}
