package com.example.model

import androidx.annotation.DrawableRes

enum class TrackSource {
    STUDIO,
    DEVICE,
}

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
    val uriString: String,
    @DrawableRes val artworkResId: Int? = null,
    val accentColorHex: Long = 0xFFFF6B4AL,
    val source: TrackSource = TrackSource.STUDIO,
)

data class Album(
    val id: String,
    val title: String,
    val subtitle: String,
    val artist: String,
    @DrawableRes val artworkResId: Int,
    val accentColorHex: Long,
    val trackIds: List<String>,
)

enum class LibraryFilter {
    ALL,
    FAVORITES,
    STUDIO,
    DEVICE,
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE,
}

data class EqualizerState(
    val isSupported: Boolean = false,
    val enabled: Boolean = false,
    val bandFrequenciesHz: List<Int> = emptyList(),
    val bandLevelsMb: List<Int> = emptyList(),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val presetNames: List<String> = emptyList(),
    val selectedPresetIndex: Int = 0,
    val bassBoostStrength: Int = 0,
)
