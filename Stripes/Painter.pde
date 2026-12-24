// Draws finished bars or rings with Java2D. Preview and print use the same code, the
// print simply asks for it in strips.

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.LinearGradientPaint;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.DirectColorModel;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.awt.geom.AffineTransform;
import java.awt.image.DataBufferInt;

class Painter implements PngFile.Strips {
  final Design d;
  final Bar[] bars;
  final BufferedImage img;
  final double sx, sy;
  final int hPx;
  String job;                          // for the progress of an export, null for the preview

  Painter(Design d, Bar[] bars, int wPx, int hPx, int stripRows) {
    this.d = d;
    this.bars = bars;
    this.hPx = hPx;
    img = new BufferedImage(wPx, Math.min(stripRows, hPx), BufferedImage.TYPE_INT_RGB);
    sx = wPx / (double) d.fullW();
    sy = hPx / (double) d.fullH();
  }

  public int[] render(int y0, int rows) {
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g.setColor(new java.awt.Color(d.paper));
    g.fillRect(0, 0, img.getWidth(), img.getHeight());
    g.translate(0, -y0);
    g.scale(sx, sy);
    g.translate(d.bleed(), d.bleed());
    if (d.rings) {
      double[] c = Ring.clip(d, bars);
      g.clip(new java.awt.geom.Rectangle2D.Double(c[0], c[1], c[2], c[3]));
      for (int k = bars.length - 1; k >= 0; k--) paintRing(g, (Ring) bars[k]);     // from outside in
    } else {
      for (Bar b : bars) paint(g, b);
    }
    g.dispose();
    if (job != null) status = job + ": " + Math.round(100f * Math.min(hPx, y0 + rows) / hPx) + " %";
    return ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
  }

  void paint(Graphics2D g, Bar b) {
    if (b.colors.length == 1) g.setColor(new java.awt.Color(b.colors[0]));
    else {
      java.awt.Color[] cs = new java.awt.Color[b.stopColor.length];
      for (int k = 0; k < cs.length; k++) cs[k] = new java.awt.Color(b.stopColor[k]);
      Point2D p = d.horizontal ? new Point2D.Double(b.start, 0) : new Point2D.Double(0, b.start);
      Point2D q = d.horizontal ? new Point2D.Double(b.end, 0) : new Point2D.Double(0, b.end);
      g.setPaint(new LinearGradientPaint(p, q, b.stopPos, cs));
    }
    Path2D.Double path = new Path2D.Double(Path2D.WIND_NON_ZERO, 2 * b.along.length + 2);
    int n = b.along.length;
    for (int k = 0; k < n; k++) add(path, b.edgeA[k], b.along[k], k == 0);
    for (int k = n - 1; k >= 0; k--) add(path, b.edgeB[k], b.along[k], false);
    path.closePath();
    g.fill(path);
  }

  void paintRing(Graphics2D g, Ring b) {
    if (b.colors.length == 1) g.setColor(new java.awt.Color(b.colors[0]));
    else g.setPaint(new RingPaint(b, 1 / sx));
    Path2D.Double path = new Path2D.Double(Path2D.WIND_EVEN_ODD, 2 * b.along.length + 2);
    circle(path, b, b.edgeB);
    if (b.index > 0) circle(path, b, b.edgeA);
    g.fill(path);
  }

  void circle(Path2D.Double p, Ring b, double[] radius) {
    for (int k = 0; k < radius.length - 1; k++) {
      double x = b.cx + radius[k] * Math.sin(b.along[k]), y = b.cy - radius[k] * Math.cos(b.along[k]);
      if (k == 0) p.moveTo(x, y); else p.lineTo(x, y);
    }
    p.closePath();
  }

  void add(Path2D.Double p, double across, double along, boolean first) {
    double x = d.horizontal ? along : across, y = d.horizontal ? across : along;
    if (first) p.moveTo(x, y); else p.lineTo(x, y);
  }
}

// Fills a ring with the colours of its fields. Java2D has no gradient around a centre.
class RingPaint implements java.awt.Paint {
  final Ring b;
  final double pixelMm;

  RingPaint(Ring b, double pixelMm) {
    this.b = b;
    this.pixelMm = pixelMm;
  }

  public int getTransparency() { return java.awt.Transparency.OPAQUE; }

  public java.awt.PaintContext createContext(ColorModel cm, java.awt.Rectangle dev, java.awt.geom.Rectangle2D user,
    AffineTransform t, RenderingHints hints) {
    try {
      return new RingContext(b, pixelMm, t.createInverse());
    } catch (java.awt.geom.NoninvertibleTransformException e) {
      throw new IllegalStateException(e);
    }
  }
}

class RingContext implements java.awt.PaintContext {
  final Ring b;
  final double pixelMm, ox, oy, kx, ky;          // the page is only scaled and moved, never turned
  final ColorModel model = new DirectColorModel(24, 0xFF0000, 0xFF00, 0xFF);
  WritableRaster tile;

  RingContext(Ring b, double pixelMm, AffineTransform toMm) {
    this.b = b;
    this.pixelMm = pixelMm;
    kx = toMm.getScaleX();
    ky = toMm.getScaleY();
    ox = toMm.getTranslateX() - b.cx;
    oy = toMm.getTranslateY() - b.cy;
  }

  public void dispose() { }
  public ColorModel getColorModel() { return model; }

  public Raster getRaster(int x, int y, int w, int h) {
    if (tile == null || tile.getWidth() < w || tile.getHeight() < h) tile = model.createCompatibleWritableRaster(w, h);
    int[] px = ((DataBufferInt) tile.getDataBuffer()).getData();
    int row = tile.getWidth();
    for (int j = 0; j < h; j++) {
      double dy = oy + (y + j + 0.5) * ky;
      for (int k = 0; k < w; k++) px[j * row + k] = b.colorAt(ox + (x + k + 0.5) * kx, dy, pixelMm);
    }
    return tile;
  }
}
