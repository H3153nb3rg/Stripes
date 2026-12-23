package stripes.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.SystemClock
import android.view.SurfaceHolder
import android.view.SurfaceView
import stripes.core.Design
import stripes.core.SoundStripes
import wavegen.core.sound.SoundSource

/**
 * Full-screen animation on its own render thread. The design is brought into
 * the shape of the screen and its bars move with the live sound.
 */
class StripesView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {

  /** Set from the UI thread; the render thread picks it up with the next frame. */
  @Volatile var design: Design? = null
  @Volatile var sound: SoundSource? = null
  @Volatile var showInfo = false
  @Volatile var reaction = 1f

  // only used by the render thread
  private var shown: Design? = null
  private var shownW = 0
  private var shownH = 0
  private var stripes: SoundStripes? = null
  private var painter: StripePainter? = null
  private var stride = 2f

  private var thread: Thread? = null
  @Volatile private var running = false
  @Volatile private var surfaceReady = false
  private val startMs = SystemClock.uptimeMillis()

  @Volatile private var message = ""
  @Volatile private var messageUntil = 0L

  // resolved once here: the render thread only formats them
  private val txtMicOff = context.getString(R.string.info_mic_off)
  private val fmtLevels = context.getString(R.string.info_levels)
  private val fmtStats = context.getString(R.string.info_stats)
  private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    color = Color.WHITE
    setShadowLayer(6f, 0f, 1f, Color.BLACK)
  }

  init {
    holder.addCallback(this)
    keepScreenOn = true
  }

  /** Shows a short text at the bottom. */
  fun flash(text: String, ms: Long = 2500) {
    message = text
    messageUntil = SystemClock.uptimeMillis() + ms
  }

  fun resume() {
    running = true
    startThreadIfReady()
  }

  fun pause() {
    running = false
    stopThread()
  }

  override fun surfaceCreated(h: SurfaceHolder) {
    surfaceReady = true
    startThreadIfReady()
  }

  override fun surfaceChanged(h: SurfaceHolder, format: Int, w: Int, hh: Int) { }

  override fun surfaceDestroyed(h: SurfaceHolder) {
    surfaceReady = false
    stopThread()
  }

  private fun startThreadIfReady() {
    if (!running || !surfaceReady || thread != null) return
    thread = Thread({ loop() }, "stripes-render").apply { start() }
  }

  // The surface must not be used once this returns, so wait for the last frame.
  private fun stopThread() {
    thread?.join()
    thread = null
  }

  private fun loop() {
    var fps = 0.0
    var last = SystemClock.uptimeMillis()
    while (running && surfaceReady) {
      val canvas = try { holder.lockHardwareCanvas() } catch (e: IllegalStateException) { null } ?: break
      val t0 = SystemClock.uptimeMillis()
      try {
        drawFrame(canvas, fps)
      } finally {
        holder.unlockCanvasAndPost(canvas)
      }
      val now = SystemClock.uptimeMillis()
      // keeps the drawing time of hand-drawn edges below about 20 ms
      if (now - t0 > 20) stride = minOf(16f, stride + 0.5f) else if (now - t0 < 10) stride = maxOf(1f, stride - 0.05f)
      fps = fps * 0.9 + 0.1 * (1000.0 / maxOf(1L, now - last))
      last = now
    }
  }

  internal fun drawFrame(canvas: Canvas, fps: Double) {
    val d = design
    if (d == null) {
      canvas.drawColor(Color.BLACK)
      return
    }
    if (d !== shown || canvas.width != shownW || canvas.height != shownH) {
      shown = d
      shownW = canvas.width
      shownH = canvas.height
      val s = SoundStripes(SoundStripes.fitToScreen(d, shownW, shownH))
      stripes = s
      painter = StripePainter(s)
    }
    val s = stripes ?: return
    s.reaction = reaction
    s.update((SystemClock.uptimeMillis() - startMs) / 1000.0, sound)
    painter?.draw(canvas, stride.toInt())

    val size = minOf(canvas.width, canvas.height) / 28f
    textPaint.textSize = size
    if (SystemClock.uptimeMillis() < messageUntil) text(canvas, message, canvas.height - size)
    if (showInfo) {
      val live = sound
      val levels = if (live == null) txtMicOff else
        fmtLevels.format(live.level(0, 0.0), live.level(1, 0.0), live.level(2, 0.0), live.level(3, 0.0))
      text(canvas, fmtStats.format(fps, stride.toInt()), size * 2.6f)
      text(canvas, levels, size * 4f)
    }
  }

  // shrinks long lines to the width of the screen
  private fun text(canvas: Canvas, s: String, y: Float) {
    val size = textPaint.textSize
    val room = canvas.width - 2 * size
    val w = textPaint.measureText(s)
    if (w > room) textPaint.textSize = size * room / w
    canvas.drawText(s, size, y, textPaint)
    textPaint.textSize = size
  }
}
