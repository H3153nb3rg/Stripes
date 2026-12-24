package stripes.core;

import java.util.Random;
import wavegen.core.Noise3;
import wavegen.core.Seeds;

/**
 * Discs of concentric rings, after Robert Delaunay. Rings use the sliders of
 * the bars: a bar becomes a ring, a colour change along the bar becomes a
 * border between two fields of the ring.
 */
final class RingBuilder {
  private static final double STEP = 0.7;        // mm along the edge
  private static final double JITTER_LEN = 5;
  private static final double OVERLAP = 0.25;    // each ring reaches under the next inner one

  private RingBuilder() { }

  static Bar[] build(Design d) {
    int n = d.i("count");
    double w = d.pageW() - 2 * d.margin(), h = d.pageH() - 2 * d.margin();
    double radius = d.f("size") / 100 * Math.min(w, h) / 2;
    double[] part = StripeBuilder.widths(d, n);
    double all = 1;
    if (n > 1) {
      all += part[0] * (d.f("core") - 1);
      part[0] *= d.f("core");
    }
    double gap = Math.min(d.f("gap"), 0.8 * radius / n), usable = radius - gap * (n - 1);
    Ring[] rings = new Ring[n];
    double pos = 0;
    for (int k = 0; k < n; k++) {
      Ring b = new Ring();
      b.index = k;
      b.cx = d.pageW() / 2 + d.f("centerX") / 100 * w / 2;
      b.cy = d.pageH() / 2 + d.f("centerY") / 100 * h / 2;
      b.from = pos;
      b.to = pos + part[k] / all * usable;
      pos = b.to + gap;
      rings[k] = b;
    }
    for (Ring b : rings) fields(d, b);
    StripeBuilder.colors(d, rings);
    Noise3 noise = new Noise3(Seeds.mix(d.seeds[Design.SEED_LINE]));
    for (Ring b : rings) {
      borders(d, b, noise);
      b.prepareColors();
    }
    edges(d, rings, gap, noise);
    return rings;
  }

  static int[] hit(Design d, Bar[] rings, double x, double y) {
    double[] c = Ring.clip(d, rings);
    if (x < c[0] || y < c[1] || x > c[0] + c[2] || y > c[1] + c[3]) return null;
    for (Bar b : rings) {                        // inner rings lie on top
      Ring q = (Ring) b;
      double a = Math.atan2(x - q.cx, q.cy - y), r = Math.hypot(x - q.cx, y - q.cy);
      if (r >= q.inner(a) && r <= q.outer(a)) return new int[] { q.index, q.segmentAt(a) };
    }
    return null;
  }

  private static void fields(Design d, Ring b) {
    double irr = d.f("swIrregular");
    int mean = d.i("swCount"), n = 1;
    Random r = StripeBuilder.rng(d, Design.SEED_SWITCH, b.index);
    if (r.nextDouble() < d.f("swShare")) {
      n = (int) Math.round(mean * (1 + irr * 0.6 * (2 * r.nextDouble() - 1)));
      n = Math.max(Math.min(2, mean), n);
    }
    double field = Ring.TURN / n, phase = irr * (r.nextDouble() - 0.5);
    double start = Math.toRadians(d.f("turn") + (double) d.f("twist") * b.index);
    // like the ends of bars; borders of one ring never meet
    double ends = d.f("ends") / Math.max(1, (b.from + b.to) / 2), most = (0.45 - 0.35 * irr) * field;
    Random line = StripeBuilder.rng(d, Design.SEED_LINE, b.index);
    b.bounds = new double[n + 1];
    for (int k = 0; k < n; k++) {
      double own = irr * 0.7 * (r.nextDouble() - 0.5);
      double end = Math.max(-most, Math.min(most, ends * (2 * line.nextDouble() - 1)));
      b.bounds[k] = start + field * (k + 0.7 * phase + own) + end;
    }
    b.bounds[n] = b.bounds[0] + Ring.TURN;
    b.colors = new int[n];
    b.joined = new boolean[n];
    Random j = StripeBuilder.rng(d, Design.SEED_SWITCH, b.index + 400000L);
    for (int k = 0; k < n; k++) b.joined[k] = j.nextDouble() < d.f("join") && k > 0;
  }

  // softness and hand-drawn deviation of the borders between fields
  private static void borders(Design d, Ring b, Noise3 noise) {
    int n = b.colors.length;
    double mid = Math.max(1, (b.from + b.to) / 2), hand = d.f("hand");
    Random r = StripeBuilder.rng(d, Design.SEED_SWITCH, b.index + 100000L);
    b.soft = new double[n];
    if (n > 1 && hand > 0) b.wobble = new double[n][Ring.wobbleSteps() + 1];
    for (int k = 0; k < n; k++) {
      double before = k > 0 ? b.bounds[k] - b.bounds[k - 1] : b.bounds[n] - b.bounds[n - 1];
      double room = Math.min(before, b.bounds[k + 1] - b.bounds[k]);
      double soft = d.f("swSoft") * (1 + d.f("swIrregular") * (r.nextDouble() - 0.5));
      if (r.nextDouble() < d.f("swHard")) soft = 0;
      b.soft[k] = Math.min(soft / mid, 0.6 * room);
      if (b.wobble == null) continue;
      for (int j = 0; j < b.wobble[k].length; j++) {
        double q = b.from + (b.to - b.from) * j / (b.wobble[k].length - 1.0);
        double x = 1000.5 + 7.31 * (b.index * 40 + k);
        double v = d.f("wave") * noise.fbm(q / d.f("waveLen"), x, 0.37) * 1.6 + d.f("jitter") * noise.fbm(q / JITTER_LEN, x, 9.71) * 1.6;
        double lim = 0.2 * room;
        b.wobble[k][j] = lim * Math.tanh(v * hand / Math.max(q, 2) / lim);
      }
    }
  }

  private static void edges(Design d, Ring[] rings, double gap, Noise3 noise) {
    int n = rings.length;
    for (int k = 0; k < n; k++) {
      Ring b = rings[k];
      double w = b.to - b.from;
      int m = Math.max(180, (int) Math.ceil(Ring.TURN * b.to / STEP));
      b.along = new double[m + 1];
      b.edgeA = new double[m + 1];
      b.edgeB = new double[m + 1];
      int idA = gap > 0 ? 2 * k : k, idB = gap > 0 ? 2 * k + 1 : k + 1;
      double inside = k == 0 ? w : rings[k - 1].to - rings[k - 1].from;
      double limA = gap > 0 ? w : Math.min(w, inside);
      double limB = gap > 0 || k == n - 1 ? w : Math.min(w, rings[k + 1].to - rings[k + 1].from);
      double under = gap > 0 || k == 0 ? 0 : Math.min(OVERLAP, inside * 0.3);
      for (int j = 0; j <= m; j++) {
        double a = Ring.TURN * j / m;
        b.along[j] = a;
        b.edgeA[j] = k == 0 ? 0 : b.from + deviation(d, noise, idA, a, b.from, limA) - under;
        b.edgeB[j] = b.to + deviation(d, noise, idB, a, b.to, limB);
      }
    }
  }

  // The noise is read along a circle, so the line closes without a jump.
  private static double deviation(Design d, Noise3 noise, int id, double angle, double radius, double width) {
    double hand = d.f("hand");
    if (hand <= 0) return 0;
    double x = radius * Math.sin(angle), y = radius * Math.cos(angle), z = id * 7.31 + 0.5, len = d.f("waveLen");
    double v = d.f("wave") * noise.fbm(x / len, y / len, z) * 1.6 + d.f("jitter") * noise.fbm(x / JITTER_LEN, y / JITTER_LEN, z + 0.37) * 1.6;
    double lim = 0.42 * width;
    return lim * Math.tanh(v * hand / lim);
  }
}
