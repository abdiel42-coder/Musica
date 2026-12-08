package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.example.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AudioEffectsController {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    fun attachToSession(
        audioSessionId: Int,
        initialEnabled: Boolean = _state.value.enabled,
        initialPreset: Int = _state.value.selectedPresetIndex,
        initialBassStrength: Int = _state.value.bassBoostStrength,
    ) {
        if (audioSessionId == 0) return
        if (audioSessionId == currentSessionId && equalizer != null) return

        release()
        currentSessionId = audioSessionId

        try {
            val eq = Equalizer(0, audioSessionId)
            val bands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val freqs = (0 until bands).map { band -> eq.getCenterFreq(band.toShort()) / 1000 }
            val presets = (0 until eq.numberOfPresets.toInt()).map { preset ->
                eq.getPresetName(preset.toShort())
            }

            eq.enabled = initialEnabled
            if (presets.isNotEmpty()) {
                val safePreset = initialPreset.coerceIn(0, presets.lastIndex)
                eq.usePreset(safePreset.toShort())
            }
            val levels = (0 until bands).map { band -> eq.getBandLevel(band.toShort()).toInt() }
            equalizer = eq

            var safeBass = initialBassStrength.coerceIn(0, 1000)
            try {
                val bb = BassBoost(0, audioSessionId)
                bb.enabled = initialEnabled && safeBass > 0
                if (bb.strengthSupported) {
                    bb.setStrength(safeBass.toShort())
                } else {
                    safeBass = 0
                }
                bassBoost = bb
            } catch (_: Exception) {
                bassBoost = null
            }

            _state.value = EqualizerState(
                isSupported = true,
                enabled = initialEnabled,
                bandFrequenciesHz = freqs,
                bandLevelsMb = levels,
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                presetNames = presets,
                selectedPresetIndex = initialPreset.coerceIn(0, (presets.size - 1).coerceAtLeast(0)),
                bassBoostStrength = safeBass,
            )
        } catch (_: Exception) {
            equalizer = null
            bassBoost = null
            _state.value = EqualizerState(
                isSupported = false,
                enabled = initialEnabled,
                bandFrequenciesHz = listOf(60, 230, 910, 3600, 14000),
                bandLevelsMb = listOf(0, 0, 0, 0, 0),
                presetNames = listOf("Plano", "Graves", "Acústico", "Electrónica", "Vocal"),
                selectedPresetIndex = 0,
                bassBoostStrength = initialBassStrength,
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        try {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled && _state.value.bassBoostStrength > 0
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(enabled = enabled)
    }

    fun selectPreset(index: Int) {
        val eq = equalizer
        val current = _state.value
        val safeIdx = index.coerceIn(0, (current.presetNames.size - 1).coerceAtLeast(0))
        if (eq != null) {
            try {
                eq.usePreset(safeIdx.toShort())
                val levels = (0 until eq.numberOfBands.toInt()).map { b ->
                    eq.getBandLevel(b.toShort()).toInt()
                }
                _state.value = current.copy(
                    selectedPresetIndex = safeIdx,
                    bandLevelsMb = levels,
                )
                return
            } catch (_: Exception) {
            }
        }
        _state.value = current.copy(selectedPresetIndex = safeIdx)
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        val current = _state.value
        val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
        try {
            equalizer?.setBandLevel(bandIndex.toShort(), clamped.toShort())
        } catch (_: Exception) {
        }
        val updated = current.bandLevelsMb.toMutableList()
        if (bandIndex in updated.indices) {
            updated[bandIndex] = clamped
        }
        _state.value = current.copy(bandLevelsMb = updated)
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        try {
            bassBoost?.let { bb ->
                bb.enabled = _state.value.enabled && clamped > 0
                if (bb.strengthSupported) {
                    bb.setStrength(clamped.toShort())
                }
            }
        } catch (_: Exception) {
        }
        _state.value = _state.value.copy(bassBoostStrength = clamped)
    }

    fun release() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
        currentSessionId = 0
    }
}
