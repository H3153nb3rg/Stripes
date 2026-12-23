package stripes.android

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import wavegen.core.sound.SoundAnalyzer
import wavegen.core.sound.SoundSource

/**
 * Microphone into the core's SoundAnalyzer. The analyzer keeps the last
 * seconds of four band levels, which SoundStripes reads for every frame.
 */
class MicInput {
  @Volatile var analyzer: SoundAnalyzer? = null
    private set
  @Volatile var running = false
    private set
  /** String resource of the last start() failure, 0 if none. */
  var errorRes = 0
    private set
  /** System message for the failure, if there was one (shown instead of errorRes). */
  var errorDetail: String? = null
    private set

  var sensitivity = 1.5f
    set(v) { field = v; analyzer?.sensitivity = v }
  var smoothing = 0.6f
    set(v) { field = v; analyzer?.smoothing = v }

  private var record: AudioRecord? = null
  private var thread: Thread? = null

  private fun fail(res: Int, detail: String? = null) {
    errorRes = res
    errorDetail = detail
  }

  /** Needs the RECORD_AUDIO permission. */
  fun start(): Boolean {
    if (running) return true
    val rate = 44100
    val min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    if (min <= 0) { fail(R.string.mic_no_input); return false }
    val rec = try {
      // VOICE_RECOGNITION: usually without automatic gain and noise suppression, better for music
      AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, rate, AudioFormat.CHANNEL_IN_MONO,
        AudioFormat.ENCODING_PCM_16BIT, maxOf(min, 4096) * 2)
    } catch (e: SecurityException) {
      fail(R.string.mic_no_permission); return false
    } catch (e: IllegalArgumentException) {
      fail(R.string.mic_unavailable, e.message); return false
    }
    if (rec.state != AudioRecord.STATE_INITIALIZED) {
      rec.release(); fail(R.string.mic_unavailable); return false
    }
    val an = SoundAnalyzer(rate.toFloat()).also {
      it.sensitivity = sensitivity
      it.smoothing = smoothing
    }
    analyzer = an
    record = rec
    rec.startRecording()
    running = true
    errorRes = 0
    errorDetail = null
    thread = Thread({
      val buf = ShortArray(512)
      while (running) {
        val n = rec.read(buf, 0, buf.size)
        if (n > 0) an.process(buf, 0, n)
      }
    }, "mic-input").apply { isDaemon = true; start() }
    return true
  }

  fun stop() {
    running = false
    thread?.join(300)
    thread = null
    record?.let {
      try { it.stop() } catch (_: IllegalStateException) { }
      it.release()
    }
    record = null
  }

  /** Live source for rendering, or null when off. */
  fun source(): SoundSource? = if (running) analyzer?.history else null
}
