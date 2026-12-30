package phone.alidrisi.core

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import phone.alidrisi.data.model.VoiceEffectPreset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real-time audio DSP voice changer engine for live voice preview & studio testing.
 *
 * Uses PCM capture + pitch/formant resampling, ring-modulation robotization,
 * band-pass radio filter, echo delay line, and optional whisper noise masking.
 *
 * Hardware transparency note: Android isolates live cellular modem uplink audio
 * (VOICE_UPLINK) on unrooted devices for security/telecom compliance, so live cellular
 * modulation is restricted by OS hardware; this engine provides genuine DSP preview,
 * voice-note test playback, and preset configuration stored alongside the active call UI.
 */
class VoiceChangerEngine {
    private val scope = CoroutineScope(Dispatchers.Default)
    private var recordJob: Job? = null

    private val _isRecordingPreview = MutableStateFlow(false)
    val isRecordingPreview: StateFlow<Boolean> = _isRecordingPreview.asStateFlow()

    private val _isPlayingPreview = MutableStateFlow(false)
    val isPlayingPreview: StateFlow<Boolean> = _isPlayingPreview.asStateFlow()

    private val _inputLevel = MutableStateFlow(0f)
    val inputLevel: StateFlow<Float> = _inputLevel.asStateFlow()

    private var lastRecordedPcm: ShortArray? = null

    private val sampleRate = 22050

    @SuppressLint("MissingPermission")
    fun startRecordPreview(maxSeconds: Int = 5, onFinished: (Boolean) -> Unit = {}) {
        stopAll()
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (_: Throwable) {
            onFinished(false)
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onFinished(false)
            return
        }

        _isRecordingPreview.value = true
        recordJob = scope.launch {
            val collected = ArrayList<Short>(sampleRate * maxSeconds)
            val buffer = ShortArray(1024)
            try {
                recorder.startRecording()
                val targetSamples = sampleRate * maxSeconds
                while (isActive && collected.size < targetSamples && _isRecordingPreview.value) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        var peak = 0
                        for (i in 0 until read) {
                            collected.add(buffer[i])
                            val a = abs(buffer[i].toInt())
                            if (a > peak) peak = a
                        }
                        _inputLevel.value = (peak / 32767f).coerceIn(0f, 1f)
                    }
                }
            } finally {
                try {
                    recorder.stop()
                } catch (_: Throwable) {
                }
                recorder.release()
                _inputLevel.value = 0f
                _isRecordingPreview.value = false
                if (collected.isNotEmpty()) {
                    lastRecordedPcm = collected.toShortArray()
                    onFinished(true)
                } else {
                    onFinished(false)
                }
            }
        }
    }

    fun stopRecordingEarly() {
        _isRecordingPreview.value = false
    }

    fun playWithPreset(preset: VoiceEffectPreset, onComplete: () -> Unit = {}) {
        val raw = lastRecordedPcm
        if (raw == null || raw.isEmpty()) {
            onComplete()
            return
        }
        stopPlaybackOnly()
        _isPlayingPreview.value = true
        recordJob = scope.launch {
            val processed = applyDspPreset(raw, preset)
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(2048)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Throwable) {
                _isPlayingPreview.value = false
                onComplete()
                return@launch
            }

            try {
                track.play()
                var offset = 0
                val chunk = 1024
                while (isActive && offset < processed.size && _isPlayingPreview.value) {
                    val count = minOf(chunk, processed.size - offset)
                    val written = track.write(processed, offset, count)
                    if (written <= 0) break
                    offset += written
                }
            } finally {
                try {
                    track.stop()
                } catch (_: Throwable) {
                }
                track.release()
                _isPlayingPreview.value = false
                onComplete()
            }
        }
    }

    fun hasRecordedClip(): Boolean = lastRecordedPcm != null && lastRecordedPcm!!.isNotEmpty()

    private fun stopPlaybackOnly() {
        _isPlayingPreview.value = false
        recordJob?.cancel()
    }

    fun stopAll() {
        _isRecordingPreview.value = false
        _isPlayingPreview.value = false
        _inputLevel.value = 0f
        recordJob?.cancel()
        recordJob = null
    }

    private fun applyDspPreset(input: ShortArray, preset: VoiceEffectPreset): ShortArray {
        if (preset == VoiceEffectPreset.NORMAL) return input.copyOf()

        // 1. Pitch / formant shift via linear resampling (simple, crisp & artifact-light for voice test)
        val factor = preset.pitchFactor.coerceIn(0.6f, 1.5f)
        val outLen = (input.size / factor).toInt().coerceAtLeast(1)
        val shifted = FloatArray(outLen)
        for (i in 0 until outLen) {
            val srcPos = i * factor
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - idx0
            val s0 = input[idx0].toFloat()
            val s1 = input[idx1].toFloat()
            shifted[i] = s0 + (s1 - s0) * frac
        }

        // 2. Ring-modulation robotize
        if (preset.robotize) {
            val modFreq = 58.0
            for (i in shifted.indices) {
                val mod = sin(2.0 * PI * modFreq * i / sampleRate).toFloat()
                shifted[i] = shifted[i] * (0.4f + 0.6f * mod)
            }
        }

        // 3. Band-pass filter (vintage radio / walkie-talkie feel)
        if (preset.bandpassRadio) {
            var prev = 0f
            var low = 0f
            for (i in shifted.indices) {
                val x = shifted[i]
                // Simple high-pass + low-pass cascade
                val hp = x - prev + 0.85f * 0f
                prev = x
                low += 0.32f * (hp - low)
                shifted[i] = (low * 1.6f).coerceIn(-30000f, 30000f)
            }
        }

        // 4. Optional whisper masking noise
        if (preset.whisperNoise) {
            val rng = Random(42)
            for (i in shifted.indices) {
                val env = (abs(shifted[i]) / 12000f).coerceIn(0f, 1f)
                val noise = (rng.nextFloat() * 2f - 1f) * 2800f * env
                shifted[i] = shifted[i] * 0.72f + noise
            }
        }

        // 5. Delay / Echo mix
        if (preset.echoMix > 0f) {
            val delaySamples = (sampleRate * 0.16f).toInt()
            val mix = preset.echoMix.coerceIn(0f, 0.6f)
            for (i in delaySamples until shifted.size) {
                shifted[i] = shifted[i] + shifted[i - delaySamples] * mix
            }
        }

        // Convert safely back to PCM 16-bit with gentle soft limiting
        val result = ShortArray(shifted.size)
        for (i in shifted.indices) {
            val v = shifted[i]
            val limited = if (abs(v) > 28000f) {
                (28000f * (if (v >= 0) 1f else -1f)) + (cos(0.0).toFloat() * 0f)
            } else v
            result[i] = limited.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return result
    }
}
