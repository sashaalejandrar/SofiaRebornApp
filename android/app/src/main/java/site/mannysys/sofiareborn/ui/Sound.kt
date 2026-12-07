package site.mannysys.sofiareborn.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

/** Efectos de sonido generados en runtime (WAV PCM) — sin assets. */
object SoundFx {
    private var pool: SoundPool? = null
    private val ids = mutableMapOf<String, Int>()
    var enabled = true

    fun init(ctx: Context) {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        pool = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build()
        mapOf(
            "click" to tone(720.0, 0.07, 0.5),
            "success" to chord(doubleArrayOf(523.25, 659.25, 783.99), 0.16, 0.09),
            "error" to tone(196.0, 0.22, 0.4, 160.0),
            "coin" to chord(doubleArrayOf(987.77, 1318.5), 0.09, 0.07),
            "levelup" to chord(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), 0.2, 0.08),
            "whoosh" to noise(0.22)
        ).forEach { (k, wav) -> ids[k] = pool!!.load(writeWav(ctx, wav), 1) }
    }

    fun play(name: String) {
        if (!enabled) return
        val id = ids[name] ?: return
        pool?.play(id, 0.8f, 0.8f, 1, 0, 1f)
    }

    // ---------- sintetizador WAV ----------
    private fun writeWav(ctx: Context, pcm: ShortArray): String {
        val f = java.io.File(ctx.cacheDir, "sfx_${pcm.size}_${System.nanoTime()}.wav")
        ByteArrayOutputStream().use { bos ->
            val dataSize = pcm.size * 2
            bos.write("RIFF".toByteArray()); bos.write(intLE(36 + dataSize)); bos.write("WAVEfmt ".toByteArray())
            bos.write(intLE(16)); bos.write(shortLE(1)); bos.write(shortLE(1))
            bos.write(intLE(22050)); bos.write(intLE(44100)); bos.write(shortLE(4)); bos.write(shortLE(16))
            bos.write("data".toByteArray()); bos.write(intLE(dataSize))
            val bb = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            pcm.forEach { bb.putShort(it) }
            bos.write(bb.array())
            f.writeBytes(bos.toByteArray())
        }
        return f.absolutePath
    }
    private fun intLE(v: Int) = byteArrayOf((v and 255).toByte(), (v shr 8 and 255).toByte(), (v shr 16 and 255).toByte(), (v shr 24 and 255).toByte())
    private fun shortLE(v: Int) = byteArrayOf((v and 255).toByte(), (v shr 8 and 255).toByte())

    private fun render(freqs: DoubleArray, dur: Double, gap: Double, vol: Double): ShortArray {
        val sr = 22050
        val n = (sr * dur * freqs.size + sr * gap * (freqs.size - 1)).toInt()
        val out = ShortArray(n)
        var pos = 0
        freqs.forEachIndexed { i, f ->
            val len = (sr * dur).toInt()
            for (j in 0 until len) {
                val t = j.toDouble() / sr
                val env = minOf(1.0, j / 200.0) * minOf(1.0, (len - j) / (sr * 0.05).toInt().coerceAtLeast(1).toDouble())
                val s = sin(2 * Math.PI * f * t) * env * vol * Short.MAX_VALUE * 0.5
                if (pos < n) out[pos++] = s.toInt().coerceIn(-32768, 32767).toShort()
            }
            pos += (sr * gap).toInt()
        }
        return out
    }
    private fun tone(f0: Double, dur: Double, vol: Double, f1: Double = f0): ShortArray {
        val sr = 22050; val n = (sr * dur).toInt(); val out = ShortArray(n)
        for (j in 0 until n) {
            val t = j.toDouble() / sr
            val f = f0 + (f1 - f0) * (j.toDouble() / n)
            val env = minOf(1.0, j / 150.0) * minOf(1.0, (n - j) / 800.0)
            out[j] = (sin(2 * Math.PI * f * t) * env * vol * Short.MAX_VALUE * 0.4).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
    private fun chord(freqs: DoubleArray, dur: Double, gap: Double) = render(freqs, dur, gap, 0.5)
    private fun noise(dur: Double): ShortArray {
        val sr = 22050; val n = (sr * dur).toInt(); val out = ShortArray(n)
        var seed = 12345
        for (j in 0 until n) {
            seed = (seed * 1103515245 + 12345) and 0x7fffffff
            val env = 1.0 - j.toDouble() / n
            out[j] = (((seed % 2000) - 1000) / 1000.0 * env * 0.12 * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
        }
        return out
    }
}
