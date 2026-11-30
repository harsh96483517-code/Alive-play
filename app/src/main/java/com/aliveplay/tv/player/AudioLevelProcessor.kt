package com.aliveplay.tv.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pass-through audio processor that measures loudness of 16-bit PCM so the music wave can react
 * to the real sound. It never changes the audio. Other encodings are passed through unmeasured.
 */
class AudioLevelProcessor : BaseAudioProcessor() {
    @Volatile
    var level: Float = 0f
        private set
    private var encoding = C.ENCODING_INVALID

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        encoding = inputAudioFormat.encoding
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        if (encoding == C.ENCODING_PCM_16BIT) {
            val d = inputBuffer.duplicate().order(inputBuffer.order())
            var sum = 0.0
            var n = 0
            var i = d.position()
            while (i + 1 < d.limit()) {
                val s = d.getShort(i).toInt()
                sum += s.toDouble() * s
                n++
                i += 16 // look at every 8th 16-bit sample: cheap on weak TV boxes
            }
            if (n > 0) {
                val rms = (sqrt(sum / n) / 32768.0).toFloat()
                level = max(rms * 3f, level * 0.9f).coerceAtMost(1f)
            }
        }
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onReset() {
        level = 0f
    }
}
