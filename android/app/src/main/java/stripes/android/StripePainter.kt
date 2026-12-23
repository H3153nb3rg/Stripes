package stripes.android

import android.graphics.Canvas
import android.graphics.LightingColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import stripes.core.Bar
import stripes.core.SoundStripes

/** Draws one frame of moving bars. Straight bars are rectangles, all others paths. */
class StripePainter(private val s: SoundStripes) {
  private val d = s.design
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val path = Path()
  private val matrix = Matrix()

  // built once; a frame only moves and tints them
  private val gradients = arrayOfNulls<LinearGradient>(s.bars.size)

  init {
    for (b in s.bars) {
      if (b.colors.size == 1) continue
      val colors = IntArray(b.stopColor.size) { OPAQUE or b.stopColor[it] }
      val from = b.start.toFloat()
      val to = b.end.toFloat()
      gradients[b.index] = if (d.horizontal) LinearGradient(from, 0f, to, 0f, colors, b.stopPos, Shader.TileMode.CLAMP)
        else LinearGradient(0f, from, 0f, to, colors, b.stopPos, Shader.TileMode.CLAMP)
    }
  }

  /** @param stride uses every n-th point of a hand-drawn edge */
  fun draw(canvas: Canvas, stride: Int) {
    canvas.drawColor(OPAQUE or d.paper)
    canvas.save()
    canvas.scale(canvas.width / d.fullW(), canvas.height / d.fullH())
    for (b in s.bars) {
      colour(b)
      shape(canvas, b, stride)
    }
    canvas.restore()
  }

  private fun colour(b: Bar) {
    val g = gradients[b.index]
    paint.shader = g
    paint.colorFilter = null
    if (g == null) {
      paint.color = OPAQUE or s.tinted(b.colors[0], b.index)
      return
    }
    paint.color = OPAQUE
    val shift = s.shift[b.index]
    if (d.horizontal) matrix.setTranslate(shift, 0f) else matrix.setTranslate(0f, shift)
    g.setLocalMatrix(matrix)
    // black and white after the tint give the factor and the offset
    val add = s.tinted(0x000000, b.index)
    val mul = s.tinted(0xFFFFFF, b.index) - add
    if (add != 0 || mul != 0xFFFFFF) paint.colorFilter = LightingColorFilter(mul, add)
  }

  private fun shape(canvas: Canvas, b: Bar, stride: Int) {
    val last = b.along.size - 1
    if (last == 1) {
      val a = s.across(b.edgeA[0], b.index).toFloat()
      val z = s.across(b.edgeB[0], b.index).toFloat()
      val from = b.along[0].toFloat()
      val to = b.along[1].toFloat()
      if (d.horizontal) canvas.drawRect(from, a, to, z, paint) else canvas.drawRect(a, from, z, to, paint)
      return
    }
    path.rewind()
    var j = 0
    while (true) {
      point(b.edgeA[j], b.along[j], b.index, j == 0)
      if (j == last) break
      j = next(j, last, stride)
    }
    j = last
    while (true) {
      point(b.edgeB[j], b.along[j], b.index, false)
      if (j == 0) break
      j = last - next(last - j, last, stride)
    }
    path.close()
    canvas.drawPath(path, paint)
  }

  // every point near the ends, where a round cap may be
  private fun next(j: Int, last: Int, stride: Int): Int =
    if (j < CAP || j >= last - CAP) j + 1 else minOf(j + stride, last - CAP)

  private fun point(across: Double, along: Double, bar: Int, first: Boolean) {
    val x = s.across(across, bar).toFloat()
    val y = along.toFloat()
    when {
      first && d.horizontal -> path.moveTo(y, x)
      first -> path.moveTo(x, y)
      d.horizontal -> path.lineTo(y, x)
      else -> path.lineTo(x, y)
    }
  }

  private companion object {
    const val OPAQUE = 0xFF shl 24
    const val CAP = 9
  }
}
