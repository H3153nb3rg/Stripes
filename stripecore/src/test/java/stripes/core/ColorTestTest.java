package stripes.core;

import static org.junit.Assert.*;

import org.junit.Test;
import wavegen.core.Colors;

public class ColorTestTest {
  @Test public void variantsGoTheRightWay() {
    for (int c : new int[] { 0xC8452F, 0x3060A0, 0x808080, 0x50A060 }) {
      int[] v = ColorTest.variants(c);
      assertEquals(ColorTest.COLUMNS.length, v.length);
      assertEquals(c, v[ColorTest.ORIGINAL]);
      for (int k = 1; k < 5; k++) assertTrue(Colors.toOklab(v[k])[0] > Colors.toOklab(v[k - 1])[0]);
      assertTrue(chroma(v[5]) <= chroma(c) + 0.004 && chroma(v[6]) >= chroma(c) - 0.004);
    }
    ColorTest.variants(0x000000);
    ColorTest.variants(0xFFFFFF);
  }

  private static double chroma(int rgb) {
    double[] l = Colors.toOklab(rgb);
    return Math.hypot(l[1], l[2]);
  }

  @Test public void paintedColoursComeAfterThePaletteOnce() {
    Design d = new Design();
    d.source = Design.HARMONY;
    int first = d.colors().cols.get(0), n = ColorTest.colors(d).size();
    d.manual.put(Design.key(0, 0), first);
    d.manual.put(Design.key(1, 0), 0x010203);
    assertEquals(n + 1, ColorTest.colors(d).size());
    assertEquals(first, (int) ColorTest.colors(d).get(0));
    for (int k = 0; k < 60; k++) d.manual.put(Design.key(k, 0), k * 4000);
    assertEquals(ColorTest.MAX_COLORS, ColorTest.colors(d).size());
  }
}
