// A4 page with the colours of the design and close variations, each with its
// hex value: print it, compare it with the screen, type in the better value.
// Written in strips like every other print.

import java.awt.Font;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;

class TestPage implements PngFile.Strips {
  final float W = 210, H = 297, LEFT = 15, GRID = 44;   // mm
  final Design d;
  final java.util.List<Integer> cols;
  final BufferedImage img;
  final int w, h;

  TestPage(Design d, int stripRows) {
    this.d = d;
    cols = ColorTest.colors(d);
    w = Math.round(W / 25.4 * d.dpi);
    h = Math.round(H / 25.4 * d.dpi);
    img = new BufferedImage(w, Math.min(stripRows, h), BufferedImage.TYPE_INT_RGB);
  }

  public int[] render(int y0, int rows) {
    Graphics2D g = img.createGraphics();
    g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    g.setColor(java.awt.Color.WHITE);
    g.fillRect(0, 0, img.getWidth(), img.getHeight());
    g.translate(0, -y0);
    g.scale(w / W, h / H);
    page(g);
    g.dispose();
    status = "Farbtestseite: " + Math.round(100f * Math.min(h, y0 + rows) / h) + " %";
    return ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
  }

  void page(Graphics2D g) {
    label(g, "Stripes – Farbtestseite", LEFT, 19, 5.5, true);
    label(g, d.colors().name + ", " + cols.size() + " Farben, sRGB, " + d.dpi + " dpi, "
      + new java.text.SimpleDateFormat("dd.MM.yyyy HH:mm").format(new Date()), LEFT, 25.5, 3.2, false);
    label(g, "Ohne Anpassung drucken (100 %, A4), auf demselben Papier und mit denselben Einstellungen wie das Bild.", LEFT, 31, 3.2, false);

    int n = ColorTest.COLUMNS.length;
    float colW = (W - 2 * LEFT) / n, rowH = Math.min(20, 205f / cols.size()), text = Math.min(2.6, rowH * 0.3);
    for (int c = 0; c < n; c++) label(g, ColorTest.COLUMNS[c], LEFT + c * colW + 0.5, GRID - 2, 3, c == ColorTest.ORIGINAL);
    for (int r = 0; r < cols.size(); r++) {
      int[] v = ColorTest.variants(cols.get(r));
      for (int c = 0; c < n; c++) {
        float x = LEFT + c * colW, y = GRID + r * rowH;
        box(g, v[c], x, y, colW - 1, rowH - text - 1.4);
        label(g, Colors.hexOf(v[c]), x + 0.5, y + rowH - 1.2, text, c == ColorTest.ORIGINAL);
      }
    }

    // paper colour, greys and a ruler
    float y = 257;
    label(g, "Papierfarbe " + Colors.hexOf(d.paper), LEFT, y - 1.5, 2.6, false);
    box(g, d.paper, LEFT, y, 2 * colW - 1, 10);
    label(g, "Schwarz bis Weiß in Stufen von 10 %", LEFT + 2 * colW, y - 1.5, 2.6, false);
    float greyW = (5 * colW - 1) / 11;
    for (int k = 0; k <= 10; k++) box(g, Math.round(k * 25.5) * 0x010101, LEFT + 2 * colW + k * greyW, y, greyW, 10);
    y = 277;
    g.setColor(java.awt.Color.BLACK);
    g.setStroke(new java.awt.BasicStroke(0.2));
    g.draw(new Line2D.Float(LEFT, y, LEFT + 100, y));
    for (int k = 0; k <= 10; k++) g.draw(new Line2D.Float(LEFT + k * 10, y, LEFT + k * 10, y - (k % 5 == 0 ? 3 : 2)));
    label(g, "Die Linie muss genau 100 mm lang sein, sonst hat der Drucker skaliert.", LEFT, y + 4.5, 3, false);
  }

  void box(Graphics2D g, int rgb, float x, float y, float bw, float bh) {
    Rectangle2D r = new Rectangle2D.Float(x, y, bw, bh);
    g.setColor(new java.awt.Color(rgb));
    g.fill(r);
    if (Colors.toOklab(rgb)[0] > 0.93) {                 // otherwise lost on white paper
      g.setColor(new java.awt.Color(0xBBBBBB));
      g.setStroke(new java.awt.BasicStroke(0.1));
      g.draw(r);
    }
  }

  // size in mm; the font is scaled instead of asking for a tiny one
  void label(Graphics2D g, String s, double x, double y, double size, boolean bold) {
    java.awt.geom.AffineTransform t = g.getTransform();
    g.translate(x, y);
    g.scale(size / 100, size / 100);
    g.setColor(java.awt.Color.BLACK);
    g.setFont(new Font("SansSerif", bold ? Font.BOLD : Font.PLAIN, 100));
    g.drawString(s, 0, 0);
    g.setTransform(t);
  }
}

File writeTestPage(Design d, File dir) throws IOException {
  TestPage p = new TestPage(d, STRIP_ROWS);
  File png = new File(dir, baseName().replace("stripes_", "farbtest_") + ".png");
  writePng(png, p.w, p.h, d, p);
  return png;
}

void exportTestPage() {
  final Design d = design.copy();
  export(() -> "Farbtestseite: " + writeTestPage(d, exportDir()).getName());
}
