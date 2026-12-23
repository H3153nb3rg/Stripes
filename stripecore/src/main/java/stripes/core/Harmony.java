package stripes.core;

import wavegen.core.Colors;
import wavegen.core.Palette;
import wavegen.core.PaletteGenerator;

/**
 * Palettes computed from one base colour by the classic harmony rules.
 * Works in OKLCH (lightness, chroma, hue), where equal steps look about
 * equally large. No randomness: the same settings give the same palette, and
 * the base colour itself is always the first entry.
 */
public final class Harmony {
  private Harmony() { }

  public static final String[] SCHEMES = {
    "Analog", "Komplementär", "Split-Komplementär", "Triade", "Tetrade", "Quadrat", "Monochrom", "Goldener Winkel"
  };
  public static final int ANALOG = 0, MONOCHROME = 6, GOLDEN = 7;
  private static final double[][] ANCHORS = {
    { 0 }, { 0, 180 }, { 0, 150, 210 }, { 0, 120, 240 }, { 0, 60, 180, 240 }, { 0, 90, 180, 270 }, { 0 }, { 0 }
  };
  private static final double GOLDEN_ANGLE = 137.508, GOLDEN_RATIO = 0.6180339887;

  /** Number of main hues; more colours than that become variations of them. */
  public static int anchors(int scheme) { return ANCHORS[scheme].length; }

  public static int base(Design d) {
    return PaletteGenerator.oklchToRgbInGamut(d.f("baseL"), d.f("baseC"), d.f("baseH"));
  }

  public static void setBase(Design d, int rgb) {
    double[] lab = Colors.toOklab(rgb);
    double c = Math.hypot(lab[1], lab[2]);
    d.set("baseL", lab[0]);
    d.set("baseC", c < 0.002 ? 0 : c);
    if (c >= 0.002) d.set("baseH", (Math.toDegrees(Math.atan2(lab[2], lab[1])) + 360) % 360);   // grey keeps the old hue
  }

  /** The strongest saturation sRGB can show at this lightness and hue. */
  public static double maxChroma(double l, double hueDeg) {
    double c = Math.cos(Math.toRadians(hueDeg)), s = Math.sin(Math.toRadians(hueDeg)), lo = 0, hi = 0.4;
    for (int k = 0; k < 14; k++) {
      double m = (lo + hi) / 2;
      if (PaletteGenerator.inSrgbGamut(l, m * c, m * s)) lo = m; else hi = m;
    }
    return lo;
  }

  public static Palette palette(Design d) {
    int count = d.i("harmCount"), scheme = d.scheme;
    double l0 = d.f("baseL"), c0 = d.f("baseC"), h0 = d.f("baseH");
    double spread = d.f("harmSpread"), lightRange = d.f("harmLight"), chromaRange = d.f("harmChroma");
    double[] anchors = ANCHORS[scheme];

    // lightness window around the base, moved inwards if it would leave the usable range
    double span = 0.75 * lightRange;
    double lo = Math.max(0.2, Math.min(0.96 - span, l0 - span / 2));

    Palette p = new Palette(SCHEMES[scheme]);
    p.cols.add(base(d));
    for (int k = 1; k < count; k++) {
      int ring = k / anchors.length;                  // 0 = the main hues themselves
      double h;
      if (scheme == GOLDEN) h = h0 + k * GOLDEN_ANGLE;
      else if (scheme == MONOCHROME) h = h0;
      else {
        int rings = (count - 1) / anchors.length;
        double fan = ring == 0 ? 0 : (ring % 2 == 1 ? 1 : -1) * ((ring + 1) / 2) / (double) ((rings + 1) / 2);
        h = h0 + anchors[k % anchors.length] + fan * spread * (scheme == ANALOG ? 1.5 : 1);
      }
      double t = (k * GOLDEN_RATIO) % 1;              // spreads any number of colours evenly
      double l = l0 + (lo + span * t - l0) * (lightRange > 0 ? 1 : 0);
      if (ring == 0 && scheme != MONOCHROME && scheme != GOLDEN) l = (l + l0) / 2;
      double c = c0 * (1 - 0.85 * chromaRange * ((k * 0.7548776662) % 1));
      p.cols.add(PaletteGenerator.oklchToRgbInGamut(l, c, h));
    }
    double[][] neutral = { { 0.96, 0.012 }, { 0.24, 0.03 }, { 0.66, 0.02 } };
    for (int k = 0; k < d.i("harmNeutral"); k++) {
      p.cols.add(PaletteGenerator.oklchToRgbInGamut(neutral[k][0], Math.min(c0, neutral[k][1]), h0));
    }
    return p;
  }
}
