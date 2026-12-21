package app.miglycal.player

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class EqualizerBandState(
    val index: Int,
    val frequencyHz: Int,
    val level: Int,
)

data class EqualizerState(
    val available: Boolean = false,
    val enabled: Boolean = false,
    val preset: String = "flat",
    val minLevel: Int = -1200,
    val maxLevel: Int = 1200,
    val bands: List<EqualizerBandState> = emptyList(),
)

/**
 * The EQ runs inside Media3's PCM pipeline instead of relying on the phone's optional
 * android.media.audiofx implementation. This makes the controls affect Miglycal playback
 * consistently across devices and audio routes.
 */
@OptIn(UnstableApi::class)
object EqualizerController {
    private val frequencies = listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)
    val presetKeys = listOf(
        "flat", "bass_boost", "treble", "rock", "pop",
        "bass_reducer", "bass_voice", "voice",
    )

    private const val MIN_LEVEL = -1200
    private const val MAX_LEVEL = 1200

    private val mutableState = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = mutableState

    private val processor = MiglycalPcmEqualizer()
    val audioProcessor: AudioProcessor
        get() = processor

    private var preferences: android.content.SharedPreferences? = null
    private var levels = IntArray(frequencies.size)
    private var preset = "flat"
    private var enabled = false
    private var initialized = false

    @Synchronized
    fun initialize(context: Context) {
        preferences = context.applicationContext
            .getSharedPreferences("miglycal_equalizer", Context.MODE_PRIVATE)

        enabled = preferences?.getBoolean("enabled", false) ?: false
        preset = preferences?.getString("preset", "flat") ?: "flat"

        val storedLevels = preferences?.getString("levels", "").orEmpty()
            .split(',')
            .mapNotNull { it.toIntOrNull() }

        levels = if (preset == "custom" && storedLevels.size == frequencies.size) {
            storedLevels.map { it.coerceIn(MIN_LEVEL, MAX_LEVEL) }.toIntArray()
        } else {
            if (preset !in presetKeys) preset = "flat"
            presetLevels(preset)
        }

        initialized = true
        processor.setSettings(enabled, levels)
        publish()
    }

    @Synchronized
    fun setEnabled(value: Boolean) {
        enabled = value
        processor.setSettings(enabled, levels)
        preferences?.edit()?.putBoolean("enabled", value)?.apply()
        publish()
    }

    /** Selecting a preset immediately activates it, rather than silently editing a disabled EQ. */
    @Synchronized
    fun setPreset(value: String) {
        if (value !in presetKeys) return
        preset = value
        levels = presetLevels(value)
        enabled = true
        processor.setSettings(enabled, levels)
        preferences?.edit()
            ?.putString("preset", value)
            ?.putString("levels", levels.joinToString(","))
            ?.putBoolean("enabled", true)
            ?.apply()
        publish()
    }

    /** Manual changes also turn the EQ on so the user hears the adjustment immediately. */
    @Synchronized
    fun setBandLevel(index: Int, value: Float) {
        if (index !in levels.indices) return
        levels = levels.copyOf()
        levels[index] = value.roundToInt().coerceIn(MIN_LEVEL, MAX_LEVEL)
        preset = "custom"
        enabled = true
        processor.setSettings(enabled, levels)
        preferences?.edit()
            ?.putString("preset", "custom")
            ?.putBoolean("enabled", true)
            ?.apply()
        publish()
    }

    @Synchronized
    fun commitBandLevels() {
        preferences?.edit()
            ?.putString("preset", "custom")
            ?.putString("levels", levels.joinToString(","))
            ?.putBoolean("enabled", enabled)
            ?.apply()
    }

    private fun presetLevels(key: String): IntArray {
        val values = when (key) {
            "bass_boost" -> listOf(200, 300, 200, 100, 0, 0, 0, 0, 0, 0)
            "treble" -> listOf(0, 0, 0, 0, 0, 100, 300, 600, 900, 1_000)
            "rock" -> listOf(150, 250, 150, -50, -100, 0, 150, 200, 150, 100)
            "pop" -> listOf(0, 50, 150, 150, 100, 50, 0, 50, 100, 50)
            "bass_reducer" -> listOf(-1_000, -900, -700, -400, -100, 0, 0, 0, 0, 0)
            "bass_voice" -> listOf(150, 200, 150, 50, 0, 50, 150, 100, 50, 0)
            "voice" -> listOf(-500, -400, -200, 0, 300, 700, 900, 700, 200, 0)
            else -> List(frequencies.size) { 0 }
        }
        return values.map { it.coerceIn(MIN_LEVEL, MAX_LEVEL) }.toIntArray()
    }

    private fun publish() {
        mutableState.value = EqualizerState(
            available = initialized,
            enabled = enabled,
            preset = preset,
            minLevel = MIN_LEVEL,
            maxLevel = MAX_LEVEL,
            bands = frequencies.mapIndexed { index, hz ->
                EqualizerBandState(index, hz, levels[index])
            },
        )
    }

    @Synchronized
    fun release() {
        processor.setSettings(false, levels)
        initialized = false
        mutableState.value = EqualizerState()
    }
}

/** Ten-band peaking-filter EQ operating on interleaved PCM 16-bit samples. */
@OptIn(UnstableApi::class)
private class MiglycalPcmEqualizer : BaseAudioProcessor() {
    private data class Coefficients(
        val b0: Float,
        val b1: Float,
        val b2: Float,
        val a1: Float,
        val a2: Float,
    )

    private class FilterState {
        var x1 = 0f
        var x2 = 0f
        var y1 = 0f
        var y2 = 0f
    }

    private val centerFrequencies = intArrayOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)
    private var gainsMb = IntArray(centerFrequencies.size)
    private var sampleRateHz = 0
    private var channelCount = 0
    private var filterStates = emptyArray<Array<FilterState>>()

    @Volatile private var enabled = false
    @Volatile private var coefficients = emptyArray<Coefficients>()
    @Volatile private var resetRequested = true
    @Volatile private var headroomGain = 1f
    private val headroomMarginDb = 2.0f

    @Synchronized
    fun setSettings(enabled: Boolean, levelsMb: IntArray) {
        this.gainsMb = levelsMb.copyOf()
        this.enabled = enabled
        rebuildCoefficients()
        resetRequested = true
    }

    @Synchronized
    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.sampleRate <= 0 ||
            inputAudioFormat.channelCount <= 0
        ) {
            sampleRateHz = 0
            channelCount = 0
            return AudioFormat.NOT_SET
        }

        sampleRateHz = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        rebuildCoefficients()
        return inputAudioFormat
    }

    override fun onFlush() {
        filterStates = createFilterStates(channelCount)
        resetRequested = false
    }

    override fun onReset() {
        sampleRateHz = 0
        channelCount = 0
        filterStates = emptyArray()
        coefficients = emptyArray()
        resetRequested = true
    }

    override fun queueInput(inputBuffer: java.nio.ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount == 0) return

        val source = inputBuffer.order(ByteOrder.nativeOrder())
        val output = replaceOutputBuffer(byteCount).order(ByteOrder.nativeOrder())

        val activeCoefficients = coefficients
        val applyEq = enabled && activeCoefficients.size == centerFrequencies.size

        if (!applyEq) {
            output.put(source)
        } else {
            if (resetRequested || filterStates.size != channelCount) {
                filterStates = createFilterStates(channelCount)
                resetRequested = false
            }

            val channels = max(1, channelCount)
            var sampleIndex = 0
            while (source.remaining() >= 2) {
                var sample = source.short.toFloat() / 32768f
                val channel = sampleIndex % channels
                val channelFilters = filterStates[channel]

                for (band in activeCoefficients.indices) {
                    val c = activeCoefficients[band]
                    val f = channelFilters[band]
                    val input = sample
                    val filtered = c.b0 * input +
                        c.b1 * f.x1 +
                        c.b2 * f.x2 -
                        c.a1 * f.y1 -
                        c.a2 * f.y2

                    f.x2 = f.x1
                    f.x1 = input
                    f.y2 = f.y1
                    f.y1 = filtered
                    sample = filtered
                }

                // Reserve automatic headroom for the combined response of overlapping bands.
                sample *= headroomGain
                val pcm = (sample.coerceIn(-1f, 0.9999695f) * 32768f)
                    .roundToInt()
                    .coerceIn(-32768, 32767)
                output.putShort(pcm.toShort())
                sampleIndex++
            }

            // PCM16 buffers should be sample-aligned, but preserve any unexpected trailing byte.
            if (source.hasRemaining()) output.put(source.get())
        }

        output.flip()
    }

    @Synchronized
    private fun rebuildCoefficients() {
        if (sampleRateHz <= 0) {
            coefficients = emptyArray()
            headroomGain = 1f
            return
        }

        val nextCoefficients = Array(centerFrequencies.size) { index ->
            val nyquistSafeFrequency = min(
                centerFrequencies[index].toFloat(),
                sampleRateHz * 0.45f,
            ).coerceAtLeast(10f)
            peakingFilter(
                frequencyHz = nyquistSafeFrequency,
                sampleRateHz = sampleRateHz.toFloat(),
                gainDb = if (enabled) gainsMb[index] / 100f else 0f,
                q = 1.4f,
            )
        }
        coefficients = nextCoefficients
        headroomGain = calculateHeadroomGain(nextCoefficients, sampleRateHz)
    }

    /** Calculates the maximum combined filter response and attenuates it before PCM can clip. */
    private fun calculateHeadroomGain(filters: Array<Coefficients>, sampleRate: Int): Float {
        if (!enabled || filters.isEmpty()) return 1f

        var maximumResponseDb = 0f
        val highestFrequency = (sampleRate * 0.49f).coerceAtLeast(20.1f)
        repeat(512) { point ->
            val fraction = point / 511f
            val frequency = 10f * (highestFrequency / 10f).pow(fraction)
            val omega = (2.0 * PI * frequency / sampleRate).toFloat()
            val cosOne = cos(omega)
            val sinOne = sin(omega)
            val cosTwo = cos(2f * omega)
            val sinTwo = sin(2f * omega)
            var responseDb = 0f

            for (filter in filters) {
                val numeratorReal = filter.b0 + filter.b1 * cosOne + filter.b2 * cosTwo
                val numeratorImaginary = -filter.b1 * sinOne - filter.b2 * sinTwo
                val denominatorReal = 1f + filter.a1 * cosOne + filter.a2 * cosTwo
                val denominatorImaginary = -filter.a1 * sinOne - filter.a2 * sinTwo

                val numeratorPower = numeratorReal * numeratorReal + numeratorImaginary * numeratorImaginary
                val denominatorPower = denominatorReal * denominatorReal + denominatorImaginary * denominatorImaginary
                val powerRatio = (numeratorPower / denominatorPower.coerceAtLeast(1e-12f))
                    .coerceAtLeast(1e-12f)
                responseDb += 10f * log10(powerRatio)
            }

            if (responseDb > maximumResponseDb) maximumResponseDb = responseDb
        }

        val attenuationDb = if (maximumResponseDb > 0.1f) {
            maximumResponseDb + headroomMarginDb
        } else 0f
        return 10f.pow(-attenuationDb / 20f)
    }

    private fun peakingFilter(
        frequencyHz: Float,
        sampleRateHz: Float,
        gainDb: Float,
        q: Float,
    ): Coefficients {
        if (kotlin.math.abs(gainDb) < 0.001f) {
            return Coefficients(1f, 0f, 0f, 0f, 0f)
        }

        val a = 10.0.pow((gainDb / 40.0).toDouble()).toFloat()
        val omega = (2.0 * PI * frequencyHz / sampleRateHz).toFloat()
        val sinOmega = sin(omega)
        val cosOmega = cos(omega)
        val alpha = sinOmega / (2f * q)
        val a0 = 1f + alpha / a

        return Coefficients(
            b0 = (1f + alpha * a) / a0,
            b1 = (-2f * cosOmega) / a0,
            b2 = (1f - alpha * a) / a0,
            a1 = (-2f * cosOmega) / a0,
            a2 = (1f - alpha / a) / a0,
        )
    }

    private fun createFilterStates(channels: Int): Array<Array<FilterState>> =
        Array(max(1, channels)) {
            Array(centerFrequencies.size) { FilterState() }
        }
}
