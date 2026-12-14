package cz.linka.lightdeck.dmx

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.math.sqrt

/**
 * Listens to the tablet microphone and counts audio peaks (beats).
 * Used by the "Hudba" sync mode: effects jump one step on every peak.
 */
object AudioPulse {
    @Volatile
    private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "AudioPulse").also {
            it.isDaemon = true
            it.start()
        }
    }

    fun stop() {
        running = false
        thread = null
        Controller.audioLevel = 0f
    }

    @SuppressLint("MissingPermission")
    private fun loop() {
        val rate = 22050
        val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(min, 4096),
            )
        } catch (e: Exception) {
            running = false
            return
        }
        if (rec.state != AudioRecord.STATE_INITIALIZED) {
            rec.release()
            running = false
            return
        }
        val buf = ShortArray(512)
        var avg = 0.0
        var lastPeak = 0L
        var lastUi = 0L
        try {
            rec.startRecording()
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                var sum = 0.0
                for (i in 0 until n) {
                    val v = buf[i] / 32768.0
                    sum += v * v
                }
                val rms = sqrt(sum / n)
                avg = avg * 0.97 + rms * 0.03
                val now = System.currentTimeMillis()
                if (rms > avg * 1.5 && rms > 0.02 && now - lastPeak > 180) {
                    lastPeak = now
                    Controller.pulseCount++
                }
                if (now - lastUi > 80) {
                    lastUi = now
                    Controller.audioLevel = (rms * 5).toFloat().coerceIn(0f, 1f)
                }
            }
        } catch (e: Exception) {
            // Microphone not available.
        } finally {
            runCatching { rec.stop() }
            rec.release()
            running = false
        }
    }
}
