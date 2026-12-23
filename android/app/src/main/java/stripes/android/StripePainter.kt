package stripes.android

import android.graphics.Canvas
import android.graphics.LightingColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Build
import stripes.core.Bar
import stripes.core.SoundStripes
import java.util.Arrays

/**
 * Draws one frame of moving bars. Straight bars of one colour are rectangles. All others are
 * meshes with a soft border of one pixel: the graphics chip draws those itself,
 * while it leaves long, wobbly paths to the processor.
 */
class StripePainter(private val s: SoundStripes) {
  private val d = s.design
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val path = Path()
  private val matrix = Matrix()

  // built once; a frame only moves and tints them
  private val gradients = arrayOfNulls<LinearGradient>(s.bars.size)

  // mesh of one bar: rows of four points, soft border - bar - soft border
  private var points = FloatArray(0)
  private var colors = IntArray(0)
  private var indices = ShortArray(0)
  private var rows = 0
  private var pixel = 0f                 // mm
  private val meshPaint = Paint()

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
    pixel = d.fullW() / canvas.width
    canvas.save()
    canvas.scale(canvas.width / d.fullW(), canvas.height / d.fullH())
    for (b in s.bars) {
      if ((b.along.size > 2 || b.colors.size > 1) && Build.VERSION.SDK_INT >= 29) {
        mesh(canvas, b, stride)
        continue
      }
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

  private fun mesh(canvas: Canvas, b: Bar, stride: Int) {
    reserve(b.along.size + b.stopPos.size)
    rows = 0
    val last = b.along.size - 1
    val length = b.end - b.start
    val shift = s.shift[b.index]
    var stop = 0                         // the next colour stop
    var j = 0
    row(b, b.edgeA[0], b.edgeB[0], b.along[0], shift)
    while (j < last) {
      val n = next(j, last, stride)
      val from = b.along[j]
      val to = b.along[n]
      // colours are blended between rows, so every stop needs its own
      while (stop < b.stopPos.size && b.colors.size > 1) {
        val at = b.start + b.stopPos[stop] * length + shift
        if (at >= to) break
        stop++
        if (at <= from) continue
        val t = (at - from) / (to - from)
        row(b, b.edgeA[j] + (b.edgeA[n] - b.edgeA[j]) * t, b.edgeB[j] + (b.edgeB[n] - b.edgeB[j]) * t, at, shift)
      }
      j = n
      row(b, b.edgeA[j], b.edgeB[j], to, shift)
    }
    canvas.drawVertices(Canvas.VertexMode.TRIANGLES, rows * 8, points, 0, null, 0, colors, 0, indices, 0, (rows - 1) * 18, meshPaint)
  }

  private fun row(b: Bar, edgeA: Double, edgeB: Double, along: Double, shift: Float) {
    val a = s.across(edgeA, b.index).toFloat()
    val z = s.across(edgeB, b.index).toFloat()
    val half = minOf(pixel, z - a) / 2
    val rgb = s.tinted(colourAt(b, along - shift), b.index)
    val y = along.toFloat()
    put(rows * 4, a - pixel / 2, y, rgb)
    put(rows * 4 + 1, a + half, y, OPAQUE or rgb)
    put(rows * 4 + 2, z - half, y, OPAQUE or rgb)
    put(rows * 4 + 3, z + pixel / 2, y, rgb)
    rows++
  }

  private fun put(k: Int, across: Float, along: Float, argb: Int) {
    points[2 * k] = if (d.horizontal) along else across
    points[2 * k + 1] = if (d.horizontal) across else along
    colors[k] = argb
  }

  private fun colourAt(b: Bar, along: Double): Int {
    if (b.colors.size == 1) return b.colors[0]
    val t = ((along - b.start) / (b.end - b.start)).toFloat()
    var k = Arrays.binarySearch(b.stopPos, t)
    if (k >= 0) return b.stopColor[k]
    k = -k - 1
    if (k == 0) return b.stopColor[0]
    if (k == b.stopPos.size) return b.stopColor[k - 1]
    val f = (t - b.stopPos[k - 1]) / (b.stopPos[k] - b.stopPos[k - 1])
    val from = b.stopColor[k - 1]
    val to = b.stopColor[k]
    var rgb = 0
    for (bits in 0..16 step 8) {
      val x = from shr bits and 255
      rgb = rgb or (Math.round(x + ((to shr bits and 255) - x) * f) shl bits)
    }
    return rgb
  }

  private fun reserve(maxRows: Int) {
    if (points.size >= maxRows * 8) return
    points = FloatArray(maxRows * 8)
    colors = IntArray(maxRows * 4)
    indices = ShortArray(maxRows * 18)
    var q = 0
    for (r in 0 until maxRows - 1) {
      for (c in 0..2) {
        val k = r * 4 + c
        for (i in intArrayOf(k, k + 1, k + 4, k + 1, k + 5, k + 4)) indices[q++] = i.toShort()
      }
    }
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
