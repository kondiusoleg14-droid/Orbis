package app.orbis

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import kotlin.math.*

object Sound {
    private const val SR = 22050
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var purrOn = false
    @Volatile private var purrTrack: AudioTrack? = null
    @Volatile private var purrPcm: ShortArray? = null

    private fun track(pcm: ShortArray, loop: Boolean): AudioTrack? = runCatching {
        val t = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(SR).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(pcm.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        t.write(pcm, 0, pcm.size)
        if (loop) t.setLoopPoints(0, pcm.size, -1)
        t
    }.getOrNull()

    private fun contour(t: Double, p: Array<DoubleArray>): Double {
        for (i in 0 until p.size - 1) {
            if (t <= p[i + 1][0]) { val k = (t - p[i][0]) / (p[i + 1][0] - p[i][0]); return p[i][1] + (p[i + 1][1] - p[i][1]) * k }
        }
        return p[p.size - 1][1]
    }

    fun meow(short: Boolean) {
        Thread {
            runCatching {
                val pitch = 0.9 + Math.random() * 0.35
                val dur = if (short) 0.2 else 0.55 + Math.random() * 0.25
                val n = (SR * dur).toInt()
                val out = ShortArray(n)
                val pitchPts = if (short) arrayOf(doubleArrayOf(0.0, 330.0), doubleArrayOf(0.6, 520.0), doubleArrayOf(1.0, 420.0))
                else arrayOf(doubleArrayOf(0.0, 420.0), doubleArrayOf(0.3, 820.0), doubleArrayOf(0.75, 560.0), doubleArrayOf(1.0, 380.0))
                val formPts = if (short) arrayOf(doubleArrayOf(0.0, 1300.0), doubleArrayOf(1.0, 1300.0))
                else arrayOf(doubleArrayOf(0.0, 900.0), doubleArrayOf(0.35, 2100.0), doubleArrayOf(1.0, 1000.0))
                var ph = 0.0
                for (i in 0 until n) {
                    val t = i.toDouble() / n
                    val f0 = contour(t, pitchPts) * pitch * (1.0 + 0.02 * sin(2.0 * PI * 6.0 * i / SR))
                    ph += 2.0 * PI * f0 / SR
                    val fc = contour(t, formPts)
                    var s = 0.0
                    var k = 1
                    while (k <= 20 && k * f0 < 7000.0) {
                        val d = (k * f0 - fc) / 700.0
                        s += (exp(-d * d) + 0.15) / k * sin(k * ph)
                        k++
                    }
                    val env = min(1.0, i / (SR * 0.05)) * (1.0 - t).pow(1.5)
                    out[i] = (s * env * 7000.0).toInt().coerceIn(-32000, 32000).toShort()
                }
                val tr = track(out, false)
                if (tr != null) {
                    tr.play()
                    main.postDelayed({ runCatching { tr.release() } }, (dur * 1000).toLong() + 400)
                }
            }
        }.start()
    }

    fun purrStart() {
        if (purrOn) return
        purrOn = true
        Thread {
            runCatching {
                val pcm = purrPcm ?: run {
                    val n = SR * 2
                    val out = ShortArray(n)
                    var lp = 0.0
                    for (i in 0 until n) {
                        lp += 0.06 * ((Math.random() * 2 - 1) - lp)
                        val am = 0.5 + 0.5 * sin(2.0 * PI * 25.0 * i / SR)
                        out[i] = (lp * am * 26000.0).toInt().coerceIn(-32000, 32000).toShort()
                    }
                    purrPcm = out
                    out
                }
                val t = track(pcm, true)
                synchronized(this) {
                    if (!purrOn || t == null) runCatching { t?.release() } else { purrTrack = t; t.play() }
                }
            }
        }.start()
    }

    fun purrStop() {
        purrOn = false
        synchronized(this) {
            purrTrack?.let { t -> runCatching { t.stop(); t.release() } }
            purrTrack = null
        }
    }
}
