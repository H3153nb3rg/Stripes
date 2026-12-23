package stripes.core;

import java.util.Random;
import wavegen.core.Colors;
import wavegen.core.Noise3;
import wavegen.core.Palette;
import wavegen.core.Seeds;

/**
 * Turns a {@link Design} into finished bars. Works in millimetres only, so
 * the preview and the print are drawn from exactly the same geometry.
 */
public final class StripeBuilder {
  private static final double STEP = 0.7;          // sample distance along a hand-drawn edge
  private static final double JITTER_LEN = 5;      // wavelength of the tremble
  private static final double OVERLAP = 0.25;      // bars reach under their neighbour, so no paper shines through

  private StripeBuilder() { }

  public static Bar[] build(Design d) {
    int n = d.i("count");
    double across = d.horizontal ? d.pageH() : d.pageW();
    double along = d.horizontal ? d.pageW() : d.pageH();
    double m = d.margin();
    double[] w = widths(d, n);
    double gap = Math.min(d.f("gap"), 0.8 * (across - 2 * m) / n);
    double usable = across - 2 * m - gap * (n - 1);

    Bar[] bars = new Bar[n];
    double pos = m;
    for (int k = 0; k < n; k++) {
      Bar b = new Bar();
      b.index = k;
      b.from = pos;
      b.to = pos + w[k] * usable;
      pos = b.to + gap;
      bars[k] = b;
    }
    segments(d, bars, m, along - m);
    colors(d, bars);
    for (Bar b : bars) gradient(d, b, along);
    edges(d, bars, across, along, gap);
    return bars;
  }

  /** The bar and segment at a page position, or null. */
  public static int[] hit(Design d, Bar[] bars, double xMm, double yMm) {
    double a = d.horizontal ? yMm : xMm, l = d.horizontal ? xMm : yMm;
    for (int k = bars.length - 1; k >= 0; k--) {     // later bars lie on top
      Bar b = bars[k];
      int last = b.along.length - 1;
      if (l < b.along[0] || l > b.along[last]) continue;
      int j = 0;
      while (j < last - 1 && b.along[j + 1] < l) j++;
      double t = (l - b.along[j]) / (b.along[j + 1] - b.along[j]);
      double ea = b.edgeA[j] + (b.edgeA[j + 1] - b.edgeA[j]) * t;
      double eb = b.edgeB[j] + (b.edgeB[j + 1] - b.edgeB[j]) * t;
      if (a >= ea && a <= eb) return new int[] { k, b.segmentAt(l) };
    }
    return null;
  }

  private static Random rng(Design d, int seed, long salt) {
    return new Random(Seeds.mix(d.seeds[seed] * 1000003L + salt));
  }

  // ---------- layout ----------

  /** Relative widths, sum 1. */
  static double[] widths(Design d, int n) {
    double u = d.f("uneven");
    double[] w = new double[n];
    double sum = 0;
    for (int k = 0; k < n; k++) {
      double z;                                       // -1.5..1.5, turned into a factor below
      if (d.distribution == 1) z = n == 1 ? 0 : 3.0 * k / (n - 1) - 1.5;
      else {
        long salt = d.distribution == 2 ? k % d.i("groupSize") : k;
        z = 3 * rng(d, Design.SEED_LAYOUT, salt).nextDouble() - 1.5;
      }
      w[k] = Math.exp(z * u);
      sum += w[k];
    }
    for (int k = 0; k < n; k++) w[k] /= sum;
    return w;
  }

  // ---------- colour ----------

  private static void segments(Design d, Bar[] bars, double start, double end) {
    double share = d.f("swShare"), irr = d.f("swIrregular");
    int mean = d.i("swCount");
    for (Bar b : bars) {
      Random r = rng(d, Design.SEED_SWITCH, b.index);
      int changes = 0;
      if (r.nextDouble() < share) {
        changes = (int) Math.round(mean * (1 + irr * 0.6 * (2 * r.nextDouble() - 1)));
        changes = Math.max(1, changes);
      }
      b.bounds = new double[changes + 2];
      b.bounds[0] = start;
      b.bounds[changes + 1] = end;
      double phase = irr * (r.nextDouble() - 0.5);    // shifts the whole bar against its neighbours
      for (int k = 1; k <= changes; k++) {
        double own = irr * 0.7 * (r.nextDouble() - 0.5);
        double t = (k + 0.7 * phase + own) / (changes + 1);
        b.bounds[k] = start + (end - start) * t;
      }
      b.colors = new int[changes + 1];
    }
  }

  private static void colors(Design d, Bar[] bars) {
    Palette p = d.palette;
    double min = d.f("contrast"), scatter = d.f("scatter");
    int n = bars.length;
    for (int k = 0; k < n; k++) {
      Bar b = bars[k];
      Random r = rng(d, Design.SEED_COLOR, k);
      for (int s = 0; s < b.colors.length; s++) {
        int c;
        if (d.order == 1) c = vary(p.get(k + s), scatter, r);
        else if (d.order == 2 && s == 0) c = vary(p.sample(n == 1 ? 0 : k / (double) (n - 1)), scatter, r);
        else {
          // draw until the colour stands out from its neighbours; keep the best try
          c = 0;
          double best = -1;
          for (int t = 0; t < 14 && best < min; t++) {
            int cand = vary(p.get(r.nextInt(p.size())), scatter, r);
            double dist = 9;
            if (s > 0) dist = Math.min(dist, distance(cand, b.colors[s - 1]));
            if (k > 0) {
              double mid = (b.bounds[s] + b.bounds[s + 1]) / 2;
              Bar left = bars[k - 1];
              dist = Math.min(dist, distance(cand, left.colors[left.segmentAt(mid)]));
            }
            if (dist > best) { best = dist; c = cand; }
          }
        }
        b.colors[s] = c;
      }
    }
    // after the automatic choice, so painting one bar never changes another
    for (Bar b : bars) {
      for (int s = 0; s < b.colors.length; s++) {
        Integer own = d.manual.get(Design.key(b.index, s));
        if (own != null) b.colors[s] = own;
      }
    }
  }

  private static int vary(int rgb, double amount, Random r) {
    double dl = r.nextGaussian(), da = r.nextGaussian(), db = r.nextGaussian();
    if (amount <= 0) return rgb;
    double[] lab = Colors.toOklab(rgb);
    lab[0] = Math.max(0.1, Math.min(0.98, lab[0] + dl * amount * 0.08));
    lab[1] += da * amount * 0.04;
    lab[2] += db * amount * 0.04;
    return Colors.fromOklab(lab);
  }

  /** Oklab distance; about 0.1 is a clear, 0.3 a strong difference. */
  static double distance(int c1, int c2) {
    double[] a = Colors.toOklab(c1), b = Colors.toOklab(c2);
    return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
  }

  // Colour stops over the whole length including bleed; blends run in Oklab.
  private static void gradient(Design d, Bar b, double alongMm) {
    double ext = d.marginOn ? d.f("ends") : d.bleed() + 1;
    b.start = b.bounds[0] - ext;
    b.end = b.bounds[b.bounds.length - 1] + ext;
    int changes = b.colors.length - 1;
    if (changes == 0) {
      b.stopPos = new float[] { 0, 1 };
      b.stopColor = new int[] { b.colors[0], b.colors[0] };
      return;
    }
    final int mid = 7;
    Random r = rng(d, Design.SEED_SWITCH, b.index + 100000L);
    int m = changes * (mid + 2) + 2;
    double[] at = new double[m];
    int[] col = new int[m];
    int q = 0;
    at[q] = b.start; col[q++] = b.colors[0];
    for (int k = 1; k <= changes; k++) {
      double room = Math.min(b.bounds[k] - b.bounds[k - 1], b.bounds[k + 1] - b.bounds[k]);
      double soft = d.f("swSoft") * (1 + d.f("swIrregular") * (r.nextDouble() - 0.5));
      if (r.nextDouble() < d.f("swHard")) soft = 0;
      soft = Math.max(0.01, Math.min(soft, room * 0.9));   // 0.01 mm is a hard edge in print
      for (int j = 0; j <= mid + 1; j++) {
        double t = j / (double) (mid + 1);
        at[q] = b.bounds[k] + (t - 0.5) * soft;
        col[q++] = Colors.mixOklab(b.colors[k - 1], b.colors[k], t * t * (3 - 2 * t));
      }
    }
    at[q] = b.end; col[q++] = b.colors[changes];
    b.stopPos = new float[q];
    b.stopColor = col;
    for (int k = 0; k < q; k++) {
      float t = (float) ((at[k] - b.start) / (b.end - b.start));
      if (k > 0 && t <= b.stopPos[k - 1]) t = Math.nextUp(b.stopPos[k - 1]);
      b.stopPos[k] = t;
    }
    b.stopPos[q - 1] = 1;
  }

  // ---------- line ----------

  private static void edges(Design d, Bar[] bars, double across, double along, double gap) {
    double hand = d.f("hand");
    boolean framed = d.marginOn;
    double beyond = d.bleed() + 1;
    int n = bars.length;
    Noise3 noise = new Noise3(Seeds.mix(d.seeds[Design.SEED_LINE]));
    for (int k = 0; k < n; k++) {
      Bar b = bars[k];
      double w = b.to - b.from;
      double s = b.bounds[0], e = b.bounds[b.bounds.length - 1];
      double cap = 0;
      if (framed) {
        Random r = rng(d, Design.SEED_LINE, k);
        double ends = d.f("ends") * hand;
        s += ends * (2 * r.nextDouble() - 1);
        e += ends * (2 * r.nextDouble() - 1);
        cap = d.f("round") * hand * w / 2;
      } else {
        s = -beyond;
        e = along + beyond;
      }
      b.along = samples(s, e, hand > 0, cap);
      int m = b.along.length;
      b.edgeA = new double[m];
      b.edgeB = new double[m];
      // without gaps, neighbours share one line; with gaps every edge has its own
      int idA = gap > 0 ? 2 * k : k, idB = gap > 0 ? 2 * k + 1 : k + 1;
      double limA = gap > 0 || k == 0 ? w : Math.min(w, bars[k - 1].to - bars[k - 1].from);
      double limB = gap > 0 || k == n - 1 ? w : Math.min(w, bars[k + 1].to - bars[k + 1].from);
      boolean bleedA = !framed && k == 0, bleedB = !framed && k == n - 1;
      double under = gap > 0 || k == n - 1 ? 0 : Math.min(OVERLAP, limB * 0.3);
      for (int j = 0; j < m; j++) {
        double y = b.along[j];
        double a = bleedA ? -beyond : b.from + deviation(d, noise, idA, y, hand, limA);
        double z = bleedB ? across + beyond : b.to + deviation(d, noise, idB, y, hand, limB);
        double in = capInset(Math.min(y - s, e - y), cap) * (z - a) / w;
        b.edgeA[j] = a + in;
        b.edgeB[j] = z - in + (in > 0 ? 0 : under);
      }
    }
  }

  private static double[] samples(double s, double e, boolean curved, double cap) {
    if (!curved) return new double[] { s, e };
    int c = cap > 0.02 ? 8 : 0;
    int m = Math.max(2, (int) Math.ceil((e - s - 2 * cap) / STEP) + 1);
    double[] y = new double[m + 2 * c];
    for (int k = 0; k < c; k++) {
      double t = cap * (1 - Math.cos(Math.PI / 2 * k / c));
      y[k] = s + t;
      y[y.length - 1 - k] = e - t;
    }
    for (int k = 0; k < m; k++) y[c + k] = s + cap + (e - s - 2 * cap) * k / (m - 1);
    return y;
  }

  private static double capInset(double fromEnd, double cap) {
    if (cap <= 0.02 || fromEnd >= cap) return 0;
    double t = 1 - Math.max(0, fromEnd) / cap;
    return cap * (1 - Math.sqrt(Math.max(0, 1 - t * t)));
  }

  // Bounded by the narrower neighbour, so lines never cross.
  private static double deviation(Design d, Noise3 noise, int id, double y, double hand, double width) {
    if (hand <= 0) return 0;
    double x = id * 7.31 + 0.5;
    double v = d.f("wave") * noise.fbm(y / d.f("waveLen"), x, 0.37) * 1.6
      + d.f("jitter") * noise.fbm(y / JITTER_LEN, x, 9.71) * 1.6;
    double lim = 0.42 * width;
    return lim * Math.tanh(v * hand / lim);
  }
}
