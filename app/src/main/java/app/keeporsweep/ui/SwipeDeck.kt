package app.keeporsweep.ui

import android.view.LayoutInflater
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import app.keeporsweep.R
import app.keeporsweep.data.Asset
import app.keeporsweep.data.ImmichApi
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Swipeable stack of cards plus the Sweep / Undo / Keep buttons. */
@Composable
fun SwipeDeck(
    assets: List<Asset>,
    api: ImmichApi,
    muted: Boolean,
    onToggleMute: () -> Unit,
    canUndo: Boolean,
    onUndo: () -> Unit,
    onDecide: (Asset, keep: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val top = assets.firstOrNull()
    val offset = remember(top?.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var committing by remember(top?.id) { mutableStateOf(false) }
    var widthPx by remember { mutableStateOf(1f) }

    fun commit(keep: Boolean) {
        val asset = top ?: return
        if (committing) return
        committing = true
        scope.launch {
            val target = Offset(if (keep) widthPx * 1.5f else -widthPx * 1.5f, offset.value.y + 60f)
            offset.animateTo(target, tween(220))
            onDecide(asset, keep)
        }
    }

    Column(modifier) {
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            widthPx = constraints.maxWidth.toFloat()
            val progress = (offset.value.x / (widthPx * 0.35f)).coerceIn(-1f, 1f)
            val visible = assets.take(3)
            for (i in visible.indices.reversed()) {
                val asset = visible[i]
                key(asset.id) {
                    val isTop = i == 0
                    val cardModifier = if (isTop) {
                        Modifier
                            .pointerInput(asset.id) {
                                val tracker = VelocityTracker()
                                detectDragGestures(
                                    onDragStart = { tracker.resetTracking() },
                                    onDragEnd = {
                                        val vx = tracker.calculateVelocity().x
                                        val x = offset.value.x
                                        when {
                                            x > widthPx * 0.3f || (vx > 1800f && x > 0) -> commit(true)
                                            x < -widthPx * 0.3f || (vx < -1800f && x < 0) -> commit(false)
                                            else -> scope.launch { offset.animateTo(Offset.Zero, spring(0.6f, 500f)) }
                                        }
                                    },
                                    onDragCancel = { scope.launch { offset.animateTo(Offset.Zero) } },
                                ) { change, drag ->
                                    if (committing) return@detectDragGestures
                                    change.consume()
                                    tracker.addPosition(change.uptimeMillis, change.position)
                                    scope.launch { offset.snapTo(offset.value + drag) }
                                }
                            }
                            .graphicsLayer {
                                translationX = offset.value.x
                                translationY = offset.value.y
                                rotationZ = offset.value.x / widthPx * 12f
                            }
                    } else {
                        val p = abs(progress)
                        val scale = if (i == 1) 0.94f + 0.06f * p else 0.88f + 0.06f * p
                        Modifier.graphicsLayer {
                            scaleX = scale; scaleY = scale
                            translationY = (if (i == 1) 28f else 56f) * (1 - p * 0.5f)
                        }
                    }
                    SwipeCard(
                        asset = asset,
                        api = api,
                        isTop = isTop,
                        progress = if (isTop) progress else 0f,
                        muted = muted,
                        onToggleMute = onToggleMute,
                        modifier = cardModifier.fillMaxSize(),
                    )
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ActionButton(Icons.Rounded.DeleteOutline, "Sweep", SweepRed, top != null) { commit(false) }
            Spacer(Modifier.width(28.dp))
            OutlinedIconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(52.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) { Icon(Icons.AutoMirrored.Rounded.Undo, "Undo") }
            Spacer(Modifier.width(28.dp))
            ActionButton(Icons.Rounded.Check, "Keep", KeepGreen, top != null) { commit(true) }
        }
    }
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconButton(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier.size(68.dp),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = color.copy(alpha = 0.14f),
                contentColor = color,
            ),
        ) { Icon(icon, label, Modifier.size(34.dp)) }
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun SwipeCard(
    asset: Asset,
    api: ImmichApi,
    isTop: Boolean,
    progress: Float,
    muted: Boolean,
    onToggleMute: () -> Unit,
    modifier: Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val tint = when {
        progress > 0 -> KeepGreen.copy(alpha = progress)
        progress < 0 -> SweepRed.copy(alpha = -progress)
        else -> Color.Transparent
    }
    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF0B0B0D))
            .border(3.dp, tint, shape),
    ) {
        // Blurred fill so portrait/landscape photos don't leave empty bars.
        AsyncImage(
            model = api.previewUrl(asset.id),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(40.dp).graphicsLayer { alpha = 0.45f },
        )
        AsyncImage(
            model = api.previewUrl(asset.id),
            contentDescription = asset.fileName,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (asset.isVideo && isTop) {
            VideoPlayer(api, asset.id, muted, Modifier.fillMaxSize())
        }

        // Bottom info gradient
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
                .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 18.dp),
        ) {
            if (asset.dateLabel.isNotEmpty()) {
                Text(asset.dateLabel, color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            asset.locationLabel?.let {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    Icon(Icons.Rounded.LocationOn, null, tint = Color.White.copy(0.85f), modifier = Modifier.size(15.dp))
                    Text(
                        it, color = Color.White.copy(0.85f), style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                asset.fileName, color = Color.White.copy(0.6f), style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
        }

        if (asset.isVideo) {
            Row(Modifier.align(Alignment.TopEnd).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(50), color = Color.Black.copy(0.5f), contentColor = Color.White) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PlayArrow, null, Modifier.size(16.dp))
                        Text(asset.durationLabel ?: "Video", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 2.dp))
                    }
                }
                if (isTop) {
                    FilledIconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.padding(start = 8.dp).size(36.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Black.copy(0.5f), contentColor = Color.White),
                    ) {
                        Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, if (muted) "Unmute" else "Mute", Modifier.size(20.dp))
                    }
                }
            }
        }

        // KEEP / SWEEP stamps
        if (progress > 0.05f) Stamp("KEEP", KeepGreen, -14f, progress, Modifier.align(Alignment.TopStart).padding(28.dp))
        if (progress < -0.05f) Stamp("SWEEP", SweepRed, 14f, -progress, Modifier.align(Alignment.TopEnd).padding(28.dp))
    }
}

@Composable
private fun Stamp(text: String, color: Color, rotation: Float, alpha: Float, modifier: Modifier) {
    Box(
        modifier
            .graphicsLayer { rotationZ = rotation; this.alpha = alpha }
            .border(4.dp, color, RoundedCornerShape(12.dp))
            .background(Color.Black.copy(0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Text(text, color = color, fontSize = 34.sp, fontWeight = FontWeight.Bold, fontFamily = Overpass, letterSpacing = 2.sp)
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun VideoPlayer(api: ImmichApi, assetId: String, muted: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val player = remember(assetId) {
        val http = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("x-api-key" to api.apiKey))
            .setAllowCrossProtocolRedirects(true)
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(http))
            .build().apply {
                setMediaItem(MediaItem.fromUri(api.videoUrl(assetId)))
                repeatMode = Player.REPEAT_MODE_ONE
                playWhenReady = true
                prepare()
            }
    }
    LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(player, lifecycle) {
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_PAUSE -> player.pause()
                Lifecycle.Event.ON_RESUME -> player.play()
                else -> {}
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); player.release() }
    }

    AndroidView(
        factory = { ctx -> (LayoutInflater.from(ctx).inflate(R.layout.player_view, null) as PlayerView) },
        update = { it.player = player },
        onRelease = { it.player = null },
        modifier = modifier,
    )
}
