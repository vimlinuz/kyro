package io.github.vimlinuz.kyro

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

internal fun Context.canVisualize() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

// Android FFT data starts with DC and Nyquist, then signed real/imaginary pairs.
// Group narrow bass bands and increasingly wide treble bands. Waveform bytes are unsigned.
internal fun sampleLevels(
    input: ByteArray,
    output: FloatArray,
    waveform: Boolean,
) {
    val bins = input.size / 2 - 1
    var start = 1
    for (i in output.indices) {
        if (waveform) {
            output[i] = (input[i * input.size / output.size].toInt() and 255) / 255f
        } else {
            val n = i + 1
            val end = 1 + n + (bins - output.size) * n * n / (output.size * output.size)
            var peak = 0
            for (bin in start until end) {
                val re = input[2 * bin].toInt()
                val im = input[2 * bin + 1].toInt()
                peak = maxOf(peak, re * re + im * im)
            }
            val amplitude = (sqrt(sqrt(peak.toFloat())) / 8f).coerceAtMost(1f)
            output[i] = maxOf(amplitude, output[i] * 0.78f)
            start = end
        }
    }
}

// Session zero is Android's output mix. Keep the native effect and its buffers on the worker.
internal suspend fun captureLevels(
    context: Context,
    count: Int,
    waveform: Boolean,
    publish: (FloatArray) -> Unit,
) {
    withContext(Dispatchers.IO) {
        if (!context.canVisualize()) return@withContext
        try {
            val effect = Visualizer(0)
            try {
                val size = Visualizer.getCaptureSizeRange().let { 512.coerceIn(it.first(), it.last()) }
                if (size < 2 * (count + 1) || effect.setCaptureSize(size) != Visualizer.SUCCESS) return@withContext
                if (effect.setEnabled(true) != Visualizer.SUCCESS) return@withContext
                val input = ByteArray(size)
                val levels = FloatArray(count)
                while (true) {
                    val result = if (waveform) effect.getWaveForm(input) else effect.getFft(input)
                    if (result != Visualizer.SUCCESS) break
                    sampleLevels(input, levels, waveform)
                    withContext(Dispatchers.Main.immediate) { publish(levels) }
                    delay(34)
                }
            } finally {
                effect.release()
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: RuntimeException) {
            // Unsupported effect, dead audio service or revoked permission. Resume simulated motion.
        } catch (_: LinkageError) {
            // Some vendor builds omit the native Visualizer library.
        }
    }
}
