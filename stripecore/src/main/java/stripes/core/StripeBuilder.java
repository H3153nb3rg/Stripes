package stripes.core;

import java.util.HashMap;
import java.util.Random;
import java.util.function.IntSupplier;
import wavegen.core.Colors;
import wavegen.core.Noise3;
import wavegen.core.Palette;
import wavegen.core.PaletteGenerator;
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
    if (d.rings) return RingBuilder.build(d);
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
    if (d.rings) return RingBuilder.hit(d, bars, xMm, yMm);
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

  static Random rng(Design d, int seed, long salt) {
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

  static void colors(Design d, Bar[] bars) {
    Palette p = d.colors();
    double scatter = d.f("scatter"), free = d.f("free");
    int n = bars.length;
    Labs labs = new Labs();
    boolean[] lead = leadBars(d, n);
    // the lead colour is kept for its own bars, otherwise the beat would drown
    int first = d.i("beat") >= 2 && p.size() > 2 ? 1 : 0;
    for (int k = 0; k < n; k++) {
      Bar b = bars[k];
      Random r = rng(d, Design.SEED_COLOR, k), rf = rng(d, Design.SEED_COLOR, k + 200000L);
      for (int s = 0; s < b.colors.length; s++) {
        int c;
        if (lead[k]) c = p.get(0);
        else if (free > 0 && rf.nextDouble() < free) c = standOut(d, bars, k, s, labs, () -> freeColor(rf));
        else if (d.order == 1) c = vary(p.get(k + s), scatter, r);
        else if (d.order == 2 && s == 0) c = vary(p.sample(n == 1 ? 0 : k / (double) (n - 1)), scatter, r);
        else if (d.order == Params.DAVIS) c = vary(davis(d, bars, k, s, p, first, labs, r), scatter, r);
        else c = standOut(d, bars, k, s, labs, () -> vary(p.get(first + r.nextInt(p.size() - first)), scatter, r));
        if (b instanceof Ring && ((Ring) b).joined[s]) c = b.colors[s - 1];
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

  // The lead colour returns every "beat" bars; loosening makes the intervals unexpected.
  private static boolean[] leadBars(Design d, int n) {
    boolean[] lead = new boolean[n];
    int beat = d.i("beat");
    if (beat < 2) return lead;
    Random r = rng(d, Design.SEED_COLOR, 300000L);
    double loose = d.f("beatLoose");
    for (int k = beat / 2; k < n;) {
      lead[k] = true;
      k += Math.max(2, (int) Math.round(beat * (1 + loose * 0.8 * (2 * r.nextDouble() - 1))));
    }
    return lead;
  }

  // Draws until the colour stands out from its neighbours; keeps the best try.
  private static int standOut(Design d, Bar[] bars, int k, int s, Labs labs, IntSupplier draw) {
    double min = d.f("contrast"), best = -1;
    int c = 0;
    for (int t = 0; t < 14 && best < min; t++) {
      int cand = draw.getAsInt();
      double dist = neighbourDistance(bars, k, s, cand, labs);
      if (dist > best) { best = dist; c = cand; }
    }
    return c;
  }

  private static double neighbourDistance(Bar[] bars, int k, int s, int cand, Labs labs) {
    double dist = 9;
    if (s > 0) dist = Math.min(dist, labs.distance(cand, bars[k].colors[s - 1]));
    if (s > 0 && s == bars[k].colors.length - 1 && bars[k] instanceof Ring) dist = Math.min(dist, labs.distance(cand, bars[k].colors[0]));
    if (k > 0) dist = Math.min(dist, labs.distance(cand, beside(bars, k, s, 1)));
    return dist;
  }

  // Colour of the bar "back" positions earlier, at the height of segment s.
  private static int beside(Bar[] bars, int k, int s, int back) {
    double mid = (bars[k].bounds[s] + bars[k].bounds[s + 1]) / 2;
    Bar o = bars[k - back];
    return o.colors[o.segmentAt(mid)];
  }

  /**
   * Chooses the way Davis described it: only a few bars at a time. A colour
   * must stand out from the last bar and should not repeat within the
   * look-back; one that was last seen just before that is welcome again.
   */
  private static int davis(Design d, Bar[] bars, int k, int s, Palette p, int first, Labs labs, Random r) {
    int memory = d.i("memory");
    double min = d.f("contrast"), best = -99;
    int c = p.get(first);
    for (int q = first; q < p.size(); q++) {
      int cand = p.get(q);
      double near = neighbourDistance(bars, k, s, cand, labs);
      double score = Math.min(0.2, near) + 0.35 * r.nextDouble() - (near < min ? 1 : 0);
      for (int back = 2; back <= Math.min(k, 2 * memory); back++) {
        boolean same = labs.distance(cand, beside(bars, k, s, back)) < 0.06;
        if (same) { score += back <= memory ? -0.5 / back : 0.12; break; }
      }
      if (score > best) { best = score; c = cand; }
    }
    return c;
  }

  private static int freeColor(Random r) {
    return PaletteGenerator.oklchToRgbInGamut(0.3 + 0.65 * r.nextDouble(), 0.05 + 0.25 * r.nextDouble(), 360 * r.nextDouble());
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

  /** Colour distances in Oklab. Remembers each conversion, it is the slow part. */
  private static final class Labs {
    private final HashMap<Integer, double[]> known = new HashMap<>();

    /** About 0.1 is a clear, 0.3 a strong difference. */
    double distance(int c1, int c2) {
      double[] a = known.computeIfAbsent(c1, Colors::toOklab), b = known.computeIfAbsent(c2, Colors::toOklab);
      return Math.sqrt((a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1]) + (a[2] - b[2]) * (a[2] - b[2]));
    }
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
        double ends = d.f("ends");
        s += ends * (2 * r.nextDouble() - 1);
        e += ends * (2 * r.nextDouble() - 1);
        cap = d.f("round") * w / 2;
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
    int c = cap > 0.02 ? 8 : 0;
    int m = !curved ? 2 : Math.max(2, (int) Math.ceil((e - s - 2 * cap) / STEP) + 1);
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
