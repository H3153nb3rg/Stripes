// Draws finished bars with Java2D. Preview and print use the same code, the
// print simply asks for it in strips.

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.LinearGradientPaint;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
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
    for (Bar b : bars) paint(g, b);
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

  void add(Path2D.Double p, double across, double along, boolean first) {
    double x = d.horizontal ? along : across, y = d.horizontal ? across : along;
    if (first) p.moveTo(x, y); else p.lineTo(x, y);
  }
}
