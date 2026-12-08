package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.RepeatModeState
import com.example.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.ALL,
    val sleepTimerRemainingSec: Int? = null,
    val sleepAtEndOfTrack: Boolean = false,
)

class PlaybackController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null

    private var trackLookup: Map<String, Track> = emptyMap()
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, SonicaPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncFromPlayer(controller)
                    startProgressPolling()
                    pendingActions.forEach { it(controller) }
                    pendingActions.clear()
                } catch (_: Exception) {
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    fun updateCatalogLookup(tracks: List<Track>) {
        trackLookup = tracks.associateBy { it.id }
        val current = _state.value.currentTrack
        if (current != null && !trackLookup.containsKey(current.id)) {
            trackLookup = trackLookup + (current.id to current)
        }
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        updateCatalogLookup(tracks)
        val mediaItems = tracks.map { it.toMediaItem() }
        withController { player ->
            player.setMediaItems(mediaItems, safeIndex, 0L)
            player.prepare()
            player.play()
            syncFromPlayer(player, explicitQueue = tracks)
        }
    }

    fun togglePlayPause() {
        withController { player ->
            if (player.isPlaying) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                    player.prepare()
                }
                player.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        withController { player ->
            player.seekTo(positionMs.coerceAtLeast(0L))
            _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
        }
    }

    fun skipNext() {
        withController { player ->
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
            } else if (player.mediaItemCount > 0) {
                player.seekTo(0, 0L)
            }
            if (!player.isPlaying) player.play()
        }
    }

    fun skipPrevious() {
        withController { player ->
            if (player.currentPosition > 3000L) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
            } else {
                player.seekTo(0L)
            }
            if (!player.isPlaying) player.play()
        }
    }

    fun applyShuffleAndRepeat(shuffle: Boolean, repeatMode: RepeatModeState) {
        withController { player ->
            player.shuffleModeEnabled = shuffle
            player.repeatMode = repeatMode.toPlayerRepeatMode()
            _state.update { it.copy(shuffleEnabled = shuffle, repeatMode = repeatMode) }
        }
    }

    fun addToQueue(track: Track) {
        updateCatalogLookup(listOf(track))
        withController { player ->
            if (player.mediaItemCount == 0) {
                playTracks(listOf(track), 0)
            } else {
                player.addMediaItem(track.toMediaItem())
                syncFromPlayer(player)
            }
        }
    }

    fun playQueueIndex(index: Int) {
        withController { player ->
            if (index in 0 until player.mediaItemCount) {
                player.seekTo(index, 0L)
                player.prepare()
                player.play()
                syncFromPlayer(player)
            }
        }
    }

    fun removeFromQueue(index: Int) {
        withController { player ->
            if (index in 0 until player.mediaItemCount) {
                player.removeMediaItem(index)
                syncFromPlayer(player)
            }
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        _state.update {
            it.copy(
                sleepAtEndOfTrack = false,
                sleepTimerRemainingSec = minutes * 60,
            )
        }
        sleepTimerJob = scope.launch {
            var remaining = minutes * 60
            while (remaining > 0 && isActive) {
                delay(1000L)
                remaining -= 1
                _state.update { it.copy(sleepTimerRemainingSec = remaining) }
            }
            if (isActive) {
                mediaController?.pause()
                _state.update { it.copy(sleepTimerRemainingSec = null, sleepAtEndOfTrack = false) }
            }
        }
    }

    fun setSleepAtEndOfTrack() {
        sleepTimerJob?.cancel()
        _state.update {
            it.copy(
                sleepTimerRemainingSec = null,
                sleepAtEndOfTrack = true,
            )
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _state.update {
            it.copy(
                sleepTimerRemainingSec = null,
                sleepAtEndOfTrack = false,
            )
        }
    }

    private fun withController(action: (MediaController) -> Unit) {
        val current = mediaController
        if (current != null) {
            action(current)
        } else {
            pendingActions.add(action)
            connect()
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mediaController?.let { syncFromPlayer(it) }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            if (
                _state.value.sleepAtEndOfTrack &&
                reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
            ) {
                controller.pause()
                _state.update { it.copy(sleepAtEndOfTrack = false) }
            }
            syncFromPlayer(controller)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            mediaController?.let { syncFromPlayer(it) }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            mediaController?.let { syncFromPlayer(it) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            mediaController?.let { syncFromPlayer(it) }
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaController
                if (player != null && player.isPlaying) {
                    val dur = player.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = dur,
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun syncFromPlayer(player: MediaController, explicitQueue: List<Track>? = null) {
        val queue = explicitQueue ?: (0 until player.mediaItemCount).mapNotNull { idx ->
            val item = player.getMediaItemAt(idx)
            trackLookup[item.mediaId] ?: item.toFallbackTrack()
        }
        val currentIdx = player.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val currentTrack = if (currentIdx >= 0) queue[currentIdx] else null
        val duration = player.duration.takeIf { it > 0 } ?: currentTrack?.durationMs ?: 0L

        _state.update { prev ->
            prev.copy(
                queue = queue,
                currentIndex = currentIdx,
                currentTrack = currentTrack,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration,
                shuffleEnabled = player.shuffleModeEnabled,
                repeatMode = player.repeatMode.toRepeatModeState(),
            )
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val artUri = artworkResId?.let {
            Uri.parse("android.resource://${context.packageName}/$it")
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artUri)
            .build()

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toFallbackTrack(): Track {
        return Track(
            id = mediaId,
            title = mediaMetadata.title?.toString() ?: "Pista",
            artist = mediaMetadata.artist?.toString() ?: "Artista desconocido",
            album = mediaMetadata.albumTitle?.toString() ?: "",
            genre = "Audio",
            durationMs = 0L,
            uriString = localConfiguration?.uri?.toString() ?: "",
        )
    }

    private fun RepeatModeState.toPlayerRepeatMode(): Int = when (this) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toRepeatModeState(): RepeatModeState = when (this) {
        Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
        Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
        else -> RepeatModeState.OFF
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
