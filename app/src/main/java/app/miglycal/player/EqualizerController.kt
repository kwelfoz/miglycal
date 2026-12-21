package app.miglycal.player

import android.content.Context
import android.media.audiofx.Equalizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

data class EqualizerBandState(
    val index: Int,
    val frequencyHz: Int,
    val level: Int,
)

data class EqualizerState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val preset: String = "flat",
    val minLevel: Int = -1500,
    val maxLevel: Int = 1500,
    val bands: List<EqualizerBandState> = emptyList(),
)

/** Wraps Android's built-in equalizer; no native library or extra APK dependency is added. */
object EqualizerController {
    val presetKeys = listOf(
        "flat", "bass_boost", "treble", "rock", "pop",
        "bass_reducer", "bass_voice", "voice",
    )

    private val mutableState = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = mutableState

    private var effect: Equalizer? = null
    private var preferences: android.content.SharedPreferences? = null
    private var minLevel = -1500
    private var maxLevel = 1500
    private var preset = "flat"
    private var enabled = false

    @Synchronized
    fun attach(context: Context, audioSessionId: Int) {
        releaseLocked()
        if (audioSessionId <= 0) return

        preferences = context.applicationContext
            .getSharedPreferences("miglycal_equalizer", Context.MODE_PRIVATE)
        try {
            val equalizer = Equalizer(0, audioSessionId)
            val range = equalizer.bandLevelRange
            minLevel = range[0].toInt()
            maxLevel = range[1].toInt()
            effect = equalizer
            enabled = preferences?.getBoolean("enabled", false) ?: false
            preset = preferences?.getString("preset", "flat") ?: "flat"

            val savedLevels = preferences?.getString("levels", "").orEmpty()
                .split(',').mapNotNull { it.toIntOrNull() }
            if (preset == "custom" && savedLevels.size == equalizer.numberOfBands.toInt()) {
                savedLevels.forEachIndexed { index, value ->
                    equalizer.setBandLevel(index.toShort(), value.coerceIn(minLevel, maxLevel).toShort())
                }
            } else {
                applyPresetLocked(preset)
            }
            equalizer.enabled = enabled
            publish()
        } catch (_: Throwable) {
            runCatching { effect?.release() }
            effect = null
            mutableState.value = EqualizerState()
        }
    }

    @Synchronized
    fun setEnabled(value: Boolean) {
        enabled = value
        preferences?.edit()?.putBoolean("enabled", value)?.apply()
        runCatching { effect?.enabled = value }
        publish()
    }

    @Synchronized
    fun setPreset(value: String) {
        if (value !in presetKeys) return
        preset = value
        applyPresetLocked(value)
        preferences?.edit()?.putString("preset", value)?.apply()
        saveLevels()
        publish()
    }

    @Synchronized
    fun setBandLevel(index: Int, value: Float) {
        val equalizer = effect ?: return
        if (index !in 0 until equalizer.numberOfBands.toInt()) return
        val level = value.roundToInt().coerceIn(minLevel, maxLevel)
        runCatching { equalizer.setBandLevel(index.toShort(), level.toShort()) }
            .onFailure { return }
        preset = "custom"
        publish()
    }

    @Synchronized
    fun commitBandLevels() {
        val equalizer = effect ?: return
        val levels = (0 until equalizer.numberOfBands.toInt())
            .map { equalizer.getBandLevel(it.toShort()).toInt() }
            .joinToString(",")
        preferences?.edit()
            ?.putString("preset", "custom")
            ?.putString("levels", levels)
            ?.apply()
    }

    private fun applyPresetLocked(key: String) {
        val equalizer = effect ?: return
        for (index in 0 until equalizer.numberOfBands.toInt()) {
            val hz = equalizer.getCenterFreq(index.toShort()) / 1000
            val gain = when (key) {
                "bass_boost" -> when {
                    hz < 150 -> 850
                    hz < 300 -> 600
                    hz < 1000 -> 250
                    else -> 0
                }
                "treble" -> when {
                    hz >= 8000 -> 750
                    hz >= 4000 -> 500
                    hz >= 2000 -> 250
                    else -> 0
                }
                "rock" -> when {
                    hz < 150 -> 550
                    hz < 500 -> 250
                    hz < 2000 -> -100
                    hz < 8000 -> 350
                    else -> 500
                }
                "pop" -> when {
                    hz < 150 -> -100
                    hz < 500 -> 250
                    hz < 1500 -> 350
                    hz < 5000 -> 300
                    else -> 150
                }
                "bass_reducer" -> when {
                    hz < 120 -> -800
                    hz < 300 -> -550
                    hz < 600 -> -250
                    else -> 0
                }
                "bass_voice" -> when {
                    hz < 150 -> 500
                    hz < 500 -> 250
                    hz in 500..3500 -> 450
                    hz >= 7000 -> 100
                    else -> 0
                }
                "voice" -> when {
                    hz < 200 -> -200
                    hz in 500..3500 -> 600
                    hz in 3501..7000 -> 250
                    else -> 0
                }
                else -> 0
            }.coerceIn(minLevel, maxLevel)
            runCatching { equalizer.setBandLevel(index.toShort(), gain.toShort()) }
        }
    }

    private fun saveLevels() {
        val equalizer = effect ?: return
        val levels = (0 until equalizer.numberOfBands.toInt())
            .map { equalizer.getBandLevel(it.toShort()).toInt() }
            .joinToString(",")
        preferences?.edit()?.putString("levels", levels)?.apply()
    }

    private fun publish() {
        val equalizer = effect
        if (equalizer == null) {
            mutableState.value = EqualizerState()
            return
        }
        val bands = runCatching {
            (0 until equalizer.numberOfBands.toInt()).map { index ->
                EqualizerBandState(
                    index = index,
                    frequencyHz = equalizer.getCenterFreq(index.toShort()) / 1000,
                    level = equalizer.getBandLevel(index.toShort()).toInt(),
                )
            }
        }.getOrDefault(emptyList())
        mutableState.value = EqualizerState(
            available = bands.isNotEmpty(),
            enabled = enabled,
            preset = preset,
            minLevel = minLevel,
            maxLevel = maxLevel,
            bands = bands,
        )
    }

    @Synchronized
    fun release() = releaseLocked()

    private fun releaseLocked() {
        runCatching { effect?.release() }
        effect = null
        mutableState.value = EqualizerState()
    }
}
