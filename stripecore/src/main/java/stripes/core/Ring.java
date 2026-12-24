package stripes.core;

import wavegen.core.Colors;

/**
 * One ring of a disc. "Across" is the distance from the centre in mm, "along"
 * the angle in radians, clockwise from the top. The last field ends where the
 * first one starts.
 */
public final class Ring extends Bar {
  static final double TURN = 2 * Math.PI;
  private static final int BLEND = 256, HARD = 16, WOBBLE = 24;

  /** Centre on the page in mm. */
  public double cx, cy;
  /** Field s has the colour of the field before it. */
  boolean[] joined;
  /** Width of the colour change at the start of each field, radians. */
  double[] soft;
  /** Hand-drawn deviation of the same border at WOBBLE + 1 distances from the centre, or null. */
  double[][] wobble;
  private int[][] blend;

  @Override public int segmentAt(double pos) { return super.segmentAt(wrap(pos)); }

  private double wrap(double pos) {
    double a = (pos - bounds[0]) % TURN;
    return bounds[0] + (a < 0 ? a + TURN : a);
  }

  /** Distance from the centre to the edges at an angle. */
  double inner(double angle) { return at(edgeA, angle); }
  double outer(double angle) { return at(edgeB, angle); }

  private double at(double[] edge, double angle) {
    double t = angle / TURN;
    t = (t - Math.floor(t)) * (edge.length - 1);
    int j = Math.min(edge.length - 2, (int) t);
    return edge[j] + (edge[j + 1] - edge[j]) * (t - j);
  }

  void prepareColors() {
    int n = colors.length;
    blend = new int[n][];
    for (int k = 0; k < n; k++) {
      int steps = soft[k] > 0 ? BLEND : HARD;
      blend[k] = new int[steps + 1];
      for (int j = 0; j <= steps; j++) {
        double t = j / (double) steps;
        blend[k][j] = Colors.mixOklab(colors[(k + n - 1) % n], colors[k], t * t * (3 - 2 * t));
      }
    }
  }

  /** Colour at a point, relative to the centre. A hard border is one pixel wide, so it is not jagged. */
  public int colorAt(double dx, double dy, double pixelMm) {
    int n = colors.length;
    if (n == 1) return colors[0];
    double a = wrap(Math.atan2(dx, -dy)), r = Math.sqrt(dx * dx + dy * dy);
    int s = n - 1;
    while (s > 0 && a < bounds[s]) s--;
    int k = a - bounds[s] < bounds[s + 1] - a ? s : s + 1;      // the nearer border
    double off = a - bounds[k];
    k %= n;
    if (wobble != null) {
      double t = (r - from) / (to - from) * WOBBLE;
      int j = (int) Math.max(0, Math.min(WOBBLE - 1, t));
      t = Math.max(0, Math.min(1, t - j));
      off -= wobble[k][j] + (wobble[k][j + 1] - wobble[k][j]) * t;
    }
    double t = off / Math.max(soft[k], pixelMm / Math.max(r, 1e-6)) + 0.5;
    return t <= 0 ? colors[(k + n - 1) % n] : t >= 1 ? colors[k] : blend[k][(int) (t * (blend[k].length - 1) + 0.5)];
  }

  /**
   * Where rings may be drawn: x, y, w, h in mm. The passepartout cuts a disc
   * that is larger than its opening; one that fits keeps its uneven edge.
   */
  public static double[] clip(Design d, Bar[] rings) {
    Ring b = (Ring) rings[rings.length - 1];
    double m = d.margin(), r = b.to - 1e-3;
    boolean fits = b.cx - r >= m && b.cy - r >= m && b.cx + r <= d.pageW() - m && b.cy + r <= d.pageH() - m;
    if (!d.marginOn || fits) m = -d.bleed();
    return new double[] { m, m, d.pageW() - 2 * m, d.pageH() - 2 * m };
  }

  static int wobbleSteps() { return WOBBLE; }
}
