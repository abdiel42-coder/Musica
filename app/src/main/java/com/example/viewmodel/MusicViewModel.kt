package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MusicRepository
import com.example.model.Album
import com.example.model.EqualizerState
import com.example.model.LibraryFilter
import com.example.model.RepeatModeState
import com.example.model.Track
import com.example.model.TrackSource
import com.example.playback.AudioEffectsController
import com.example.playback.PlaybackController
import com.example.playback.PlaybackState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MusicUiState(
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val playback: PlaybackState = PlaybackState(),
    val equalizer: EqualizerState = EqualizerState(),
    val searchQuery: String = "",
    val libraryFilter: LibraryFilter = LibraryFilter.ALL,
    val darkTheme: Boolean = true,
) {
    val filteredLibraryTracks: List<Track>
        get() {
            val base = when (libraryFilter) {
                LibraryFilter.ALL -> tracks
                LibraryFilter.FAVORITES -> tracks.filter { it.id in favoriteIds }
                LibraryFilter.STUDIO -> tracks.filter { it.source == TrackSource.STUDIO }
                LibraryFilter.DEVICE -> tracks.filter { it.source == TrackSource.DEVICE }
            }
            val q = searchQuery.trim()
            if (q.isEmpty()) return base
            return base.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true) ||
                    it.genre.contains(q, ignoreCase = true)
            }
        }
}

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MusicRepository(application)
    private val playbackController = PlaybackController(application)

    private val searchQueryFlow = MutableStateFlow("")
    private val libraryFilterFlow = MutableStateFlow(LibraryFilter.ALL)

    private val _events = MutableSharedFlow<String>()
    val events = _events.asSharedFlow()

    val uiState: StateFlow<MusicUiState> = combine(
        repository.allTracksFlow,
        repository.favoriteIdsFlow,
        playbackController.state,
        AudioEffectsController.state,
        repository.preferencesFlow,
        searchQueryFlow,
        libraryFilterFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tracks = values[0] as List<Track>
        @Suppress("UNCHECKED_CAST")
        val favIds = values[1] as Set<String>
        val playback = values[2] as PlaybackState
        val eq = values[3] as EqualizerState
        val prefs = values[4] as com.example.data.local.UserPlaybackPrefs
        val query = values[5] as String
        val filter = values[6] as LibraryFilter

        playbackController.updateCatalogLookup(tracks)

        MusicUiState(
            tracks = tracks,
            albums = repository.albums,
            favoriteIds = favIds,
            playback = playback,
            equalizer = eq,
            searchQuery = query,
            libraryFilter = filter,
            darkTheme = prefs.darkTheme,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MusicUiState(albums = repository.albums),
    )

    init {
        playbackController.connect()
        viewModelScope.launch {
            val prefs = repository.preferencesFlow.first()
            playbackController.applyShuffleAndRepeat(prefs.shuffleEnabled, prefs.repeatMode)
            AudioEffectsController.setEnabled(prefs.eqEnabled)
            AudioEffectsController.selectPreset(prefs.eqPreset)
            AudioEffectsController.setBassBoost(prefs.bassBoost)
        }
    }

    fun playTrackFromList(track: Track, list: List<Track>) {
        val index = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playTracks(list, index)
    }

    fun playAlbum(album: Album, shuffle: Boolean = false) {
        val allTracks = uiState.value.tracks
        val albumTracks = album.trackIds.mapNotNull { id -> allTracks.find { it.id == id } }
        if (albumTracks.isEmpty()) return
        val ordered = if (shuffle) albumTracks.shuffled() else albumTracks
        if (shuffle != uiState.value.playback.shuffleEnabled) {
            toggleShuffle()
        }
        playbackController.playTracks(ordered, 0)
    }

    fun playAllTracks(shuffle: Boolean = false) {
        val list = uiState.value.tracks
        if (list.isEmpty()) return
        val ordered = if (shuffle) list.shuffled() else list
        playbackController.playTracks(ordered, 0)
    }

    fun togglePlayPause() {
        val playback = uiState.value.playback
        if (playback.currentTrack == null) {
            playAllTracks(shuffle = false)
        } else {
            playbackController.togglePlayPause()
        }
    }

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun skipNext() = playbackController.skipNext()

    fun skipPrevious() = playbackController.skipPrevious()

    fun toggleShuffle() {
        val next = !uiState.value.playback.shuffleEnabled
        playbackController.applyShuffleAndRepeat(next, uiState.value.playback.repeatMode)
        viewModelScope.launch { repository.setShuffle(next) }
    }

    fun cycleRepeatMode() {
        val next = when (uiState.value.playback.repeatMode) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        playbackController.applyShuffleAndRepeat(uiState.value.playback.shuffleEnabled, next)
        viewModelScope.launch { repository.setRepeatMode(next) }
    }

    fun addToQueue(track: Track) {
        playbackController.addToQueue(track)
        viewModelScope.launch { _events.emit("Agregada a la cola: ${track.title}") }
    }

    fun playQueueIndex(index: Int) = playbackController.playQueueIndex(index)

    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)

    fun toggleFavorite(trackId: String) {
        val isFav = trackId in uiState.value.favoriteIds
        viewModelScope.launch { repository.toggleFavorite(trackId, isFav) }
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun updateLibraryFilter(filter: LibraryFilter) {
        libraryFilterFlow.value = filter
    }

    fun importLocalAudio(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = repository.importLocalAudioUris(uris)
            if (count > 0) {
                libraryFilterFlow.value = LibraryFilter.DEVICE
                _events.emit(
                    if (count == 1) "1 pista importada a tu biblioteca"
                    else "$count pistas importadas a tu biblioteca",
                )
            }
        }
    }

    fun removeImportedTrack(trackId: String) {
        viewModelScope.launch {
            repository.removeImportedTrack(trackId)
            _events.emit("Pista eliminada de tu biblioteca")
        }
    }

    fun toggleTheme() {
        val next = !uiState.value.darkTheme
        viewModelScope.launch { repository.setDarkTheme(next) }
    }

    fun setEqEnabled(enabled: Boolean) {
        AudioEffectsController.setEnabled(enabled)
        saveEqPrefs()
    }

    fun selectEqPreset(index: Int) {
        AudioEffectsController.selectPreset(index)
        saveEqPrefs()
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        AudioEffectsController.setBandLevel(bandIndex, levelMb)
    }

    fun setBassBoost(strength: Int) {
        AudioEffectsController.setBassBoost(strength)
        saveEqPrefs()
    }

    private fun saveEqPrefs() {
        val eq = AudioEffectsController.state.value
        viewModelScope.launch {
            repository.setEqSettings(
                enabled = eq.enabled,
                preset = eq.selectedPresetIndex,
                bassBoost = eq.bassBoostStrength,
            )
        }
    }

    fun startSleepTimer(minutes: Int) = playbackController.startSleepTimer(minutes)

    fun setSleepAtEndOfTrack() = playbackController.setSleepAtEndOfTrack()

    fun cancelSleepTimer() = playbackController.cancelSleepTimer()

    suspend fun loadEmbeddedArt(uriString: String): ByteArray? =
        repository.loadEmbeddedArt(uriString)

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
