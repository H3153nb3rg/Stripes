package stripes.core;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.Random;
import org.junit.Test;
import wavegen.core.Colors;
import wavegen.core.Palette;

public class HarmonyTest {
  private static Design harmony(int scheme, int rgb) {
    Design d = new Design();
    d.source = Design.HARMONY;
    d.scheme = scheme;
    Harmony.setBase(d, rgb);
    return d;
  }

  private static double hue(int rgb) {
    double[] lab = Colors.toOklab(rgb);
    return Math.toDegrees(Math.atan2(lab[2], lab[1]));
  }

  private static double turn(int from, int to) { return ((hue(to) - hue(from)) % 360 + 360) % 360; }

  @Test public void baseColourSurvivesExactly() {
    Random r = new Random(3);
    for (int k = 0; k < 20000; k++) {
      int rgb = k == 0 ? 0 : k == 1 ? 0xFFFFFF : r.nextInt(1 << 24);
      Design d = harmony(k % 8, rgb);
      int got = Harmony.base(d);
      for (int sh = 0; sh <= 16; sh += 8) assertEquals(Colors.hexOf(rgb), (rgb >> sh) & 255, (got >> sh) & 255, 1);
      if (k < 200) assertEquals(got, (int) d.colors().get(0));
    }
  }

  @Test public void mainHuesFollowTheRule() {
    int base = 0xC05A4A;
    double[][] want = { null, { 180 }, { 150, 210 }, { 120, 240 }, { 60, 180, 240 }, { 90, 180, 270 } };
    for (int s = 1; s < want.length; s++) {
      Design d = harmony(s, base);
      d.set("harmChroma", 0);
      Palette p = d.colors();
      for (int k = 0; k < want[s].length; k++) assertEquals(Harmony.SCHEMES[s], want[s][k], turn(base, p.get(k + 1)), 4);
    }
  }

  @Test public void monochromeKeepsTheHueAndAnalogStaysClose() {
    int base = 0xC05A4A;
    for (int c : harmony(Harmony.MONOCHROME, base).colors().cols) {
      double t = turn(base, c);
      assertTrue(Math.min(t, 360 - t) < 8);
    }
    for (int c : harmony(Harmony.ANALOG, base).colors().cols.subList(0, 7)) {
      double t = turn(base, c);
      assertTrue(Math.min(t, 360 - t) < 36);
    }
  }

  @Test public void coloursDiffer() {
    for (int s = 0; s < 8; s++) {
      for (int base : new int[] { 0xC05A4A, 0x102060, 0xF6F0B0, 0x2F9E6E }) {
        Design d = harmony(s, base);
        d.set("harmCount", 16);
        assertEquals(16, d.colors().size());
        assertTrue(Harmony.SCHEMES[s] + Colors.hexOf(base), new HashSet<>(d.colors().cols).size() >= 15);
      }
    }
  }

  @Test public void jsonKeepsTheHarmony() {
    Design d = harmony(4, 0x2F9E6E);
    assertEquals(d.colors().cols, Design.fromJsonString(d.toJson().toString()).colors().cols);
  }

  @Test public void leadColourKeepsTheBeat() {
    Design d = harmony(3, 0xC05A4A);
    d.order = Params.DAVIS;
    d.set("beat", 5);
    d.set("beatLoose", 0);
    Bar[] b = StripeBuilder.build(d);
    for (Bar x : b) assertEquals(x.index % 5 == 2, x.colors[0] == d.colors().get(0));
  }

  @Test public void davisAvoidsQuickRepeats() {
    Design d = harmony(3, 0xC05A4A);
    d.set("count", 200);
    int[] repeats = new int[4];
    for (int order : new int[] { 0, Params.DAVIS }) {
      d.order = order;
      Bar[] b = StripeBuilder.build(d);
      for (int k = 2; k < b.length; k++) if (b[k].colors[0] == b[k - 2].colors[0]) repeats[order]++;
    }
    assertTrue(repeats[0] + " " + repeats[Params.DAVIS], repeats[Params.DAVIS] * 3 < repeats[0]);
  }

  @Test public void freeColoursReplaceTheirShare() {
    Design d = harmony(1, 0xC05A4A);
    d.set("count", 400);
    d.set("free", 0.25);
    HashSet<Integer> own = new HashSet<>(d.colors().cols);
    int free = 0;
    for (Bar b : StripeBuilder.build(d)) if (!own.contains(b.colors[0])) free++;
    assertEquals(100, free, 30);
  }
}
