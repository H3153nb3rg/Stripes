package stripes.core;

import java.util.Random;
import wavegen.core.Seeds;
import wavegen.core.sound.SoundSource;

/**
 * Moves the bars of one design to sound. The bars are built once; each frame
 * only yields new positions across the page, a brighter or darker tint and a
 * shift along the bar:
 *
 * <ul>
 * <li>bass: some bars grow, others make room; which ones changes slowly
 * <li>beats: a bright bulge runs from bar to bar
 * <li>mids: colour changes slide along the bars
 * <li>highs: bars shimmer, about as many brighter as darker, so the whole
 *     screen never flashes
 * </ul>
 *
 * Without sound the bars breathe slightly. Not thread-safe: update and draw
 * on the same thread.
 */
public final class SoundStripes {
  private static final int WAVES = 8;
  private static final double WAVE_LIFE = 1.4, WAVE_SPEED = 0.9, WAVE_WIDTH = 0.07;   // s, pages per s, pages
  private static final double BEAT_PAUSE = 0.25;    // s, at most four waves per second

  public final Design design;
  public final Bar[] bars;

  /** 0 = no reaction, 1 = normal, 2 = strong. */
  public volatile float reaction = 1;

  /** Per bar, for the last {@link #update}: -1 black .. 1 white, and mm along the bar. */
  public final float[] tint, shift;

  private final double[] knots, moved;              // from and to of every bar, before and after
  private final double[] phase, growth;
  private final double[] waveStart = new double[WAVES], waveFrom = new double[WAVES], wavePower = new double[WAVES];
  private int nextWave = 0;
  private double last = Double.NaN, lastBeat = -9, average = 0;
  private final Random rnd = new Random(1);

  public SoundStripes(Design d) {
    design = d;
    bars = StripeBuilder.build(d);
    int n = bars.length;
    tint = new float[n];
    shift = new float[n];
    growth = new double[n];
    phase = new double[n];
    knots = new double[2 * n];
    for (int k = 0; k < n; k++) {
      knots[2 * k] = bars[k].from;
      knots[2 * k + 1] = bars[k].to;
      phase[k] = 2 * Math.PI * new Random(Seeds.mix(k * 7919L + 17)).nextDouble();
    }
    moved = knots.clone();
    java.util.Arrays.fill(waveStart, -99);
  }

  /**
   * The same picture in the shape of a screen: no bleed, the short side keeps
   * its length in mm, so bars and hand-drawn edges keep their proportions.
   */
  public static Design fitToScreen(Design src, int w, int h) {
    Design d = src.copy();
    if (d.rings) d.switchShape();        // only bars move to sound
    float side = Math.min(src.widthMm, src.heightMm);
    d.formatName = "Bildschirm";
    d.bleedOn = false;
    d.landscape = w > h;
    d.widthMm = side;
    d.heightMm = side * Math.max(w, h) / Math.min(w, h);
    return d;
  }

  /** @param seconds running time, @param s live sound or null */
  public void update(double seconds, SoundSource s) {
    double dt = Double.isNaN(last) ? 0 : Math.max(0, Math.min(0.2, seconds - last));
    last = seconds;
    double bass = s == null ? 0 : s.level(SoundSource.BASS, 0), mid = s == null ? 0 : s.level(SoundSource.MID, 0);
    double high = s == null ? 0 : s.level(SoundSource.HIGH, 0);
    beat(seconds, dt, bass);

    int n = bars.length;
    double r = reaction, before = 0, after = 0;
    for (int k = 0; k < n; k++) {
      double a = Math.sin(phase[k] + 0.35 * seconds), b = Math.sin(2.3 * phase[k] - 0.8 * seconds);
      double wave = waveAt(seconds, n == 1 ? 0.5 : k / (double) (n - 1));
      growth[k] = Math.exp(0.08 * a + r * (1.0 * bass * a + 0.9 * wave));
      tint[k] = (float) Math.max(-0.6, Math.min(0.6, r * (0.28 * high * b + 0.35 * wave)));
      Bar bar = bars[k];
      shift[k] = (float) (r * 0.12 * mid * b * (bar.end - bar.start));
      double w = knots[2 * k + 1] - knots[2 * k];
      before += w;
      after += w * growth[k];
    }
    double pos = knots[0], scale = before / after;    // gaps and the outer borders stay
    for (int k = 0; k < n; k++) {
      moved[2 * k] = pos;
      pos += (knots[2 * k + 1] - knots[2 * k]) * growth[k] * scale;
      moved[2 * k + 1] = pos;
      if (k < n - 1) pos += knots[2 * k + 2] - knots[2 * k + 1];
    }
  }

  // A sudden rise of the bass over its recent average starts a wave.
  private void beat(double t, double dt, double bass) {
    if (bass > average * 1.25 + 0.12 && t - lastBeat >= BEAT_PAUSE) {
      lastBeat = t;
      waveStart[nextWave] = t;
      waveFrom[nextWave] = rnd.nextDouble();
      wavePower[nextWave] = Math.min(1, 0.5 + bass - average);
      nextWave = (nextWave + 1) % WAVES;
    }
    average += (bass - average) * Math.min(1, 3 * dt);
  }

  private double waveAt(double t, double u) {
    double sum = 0;
    for (int k = 0; k < WAVES; k++) {
      double age = t - waveStart[k];
      if (age < 0 || age > WAVE_LIFE) continue;
      double x = (Math.abs(u - waveFrom[k]) - age * WAVE_SPEED) / WAVE_WIDTH;
      sum += wavePower[k] * (1 - age / WAVE_LIFE) * Math.exp(-x * x);
    }
    return Math.min(1, sum);
  }

  /**
   * Where a point near bar k has moved. Rising everywhere, so edges that did
   * not cross before do not cross now.
   */
  public double across(double x, int k) {
    int j = 2 * k;                                    // the piece between knot j and j + 1
    while (j > 0 && x < knots[j]) j--;
    while (j < knots.length - 2 && x > knots[j + 1]) j++;
    double w = knots[j + 1] - knots[j];
    if (x <= knots[0]) return x - knots[0] + moved[0];
    if (x >= knots[knots.length - 1]) return x - knots[knots.length - 1] + moved[moved.length - 1];
    if (w <= 1e-9) return moved[j];
    return moved[j] + (x - knots[j]) / w * (moved[j + 1] - moved[j]);
  }

  /** A colour with the tint of bar k: towards white or black. */
  public int tinted(int rgb, int k) {
    float t = tint[k];
    int target = t > 0 ? 255 : 0;
    float a = Math.abs(t);
    int r = Math.round((rgb >> 16 & 255) * (1 - a) + target * a);
    int g = Math.round((rgb >> 8 & 255) * (1 - a) + target * a);
    int b = Math.round((rgb & 255) * (1 - a) + target * a);
    return r << 16 | g << 8 | b;
  }
}
