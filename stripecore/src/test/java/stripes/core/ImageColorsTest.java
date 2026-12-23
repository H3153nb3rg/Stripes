package stripes.core;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.Random;
import org.junit.Test;

public class ImageColorsTest {
  // 88 % blue, 11 % grey, 1 % red, each slightly noisy, plus transparent green
  private static int[] picture() {
    Random r = new Random(1);
    int[] px = new int[20000];
    for (int k = 0; k < px.length; k++) {
      int c = k < 17600 ? 0x2050B0 : k < 19800 ? 0x909090 : 0xD02020;
      int n = r.nextInt(9);
      px[k] = 0xFF000000 | c + n * 0x010101;
      if (k % 10 == 0) px[k] = 0x1000FF00;
    }
    return px;
  }

  private static boolean near(int a, int b) {
    for (int s = 0; s <= 16; s += 8) if (Math.abs((a >> s & 255) - (b >> s & 255)) > 12) return false;
    return true;
  }

  @Test public void largestAreaLeadsAndAccentsGetIn() {
    ImageColors i = ImageColors.of("test.png", picture());
    double sum = 0;
    for (double s : i.shares) sum += s;
    assertEquals(1, sum, 1e-9);
    java.util.List<Integer> p = i.palette(3, 0.5).cols;
    assertTrue(near(p.get(0), 0x2454B4));
    assertTrue(p.stream().anyMatch(c -> near(c, 0xD42424)));
    assertTrue(p.stream().anyMatch(c -> near(c, 0x949494)));
    for (int c : i.palette(16, 1).cols) assertFalse(near(c, 0x00FF00));
  }

  @Test public void oneColourPictureWorks() {
    int[] px = new int[100];
    Arrays.fill(px, 0xFF336699);
    assertEquals(Arrays.asList(0x336699), ImageColors.of("x", px).palette(8, 0.5).cols);
    Design d = new Design();
    d.image = ImageColors.of("x", px);
    d.source = Design.IMAGE;
    for (int o = 0; o < Params.ORDERS.length; o++) {
      d.order = o;
      d.set("beat", o);
      assertEquals(0x336699, StripeBuilder.build(d)[5].colors[0]);
    }
  }

  @Test(expected = IllegalArgumentException.class) public void emptyPictureIsRefused() {
    ImageColors.of("x", new int[50]);
  }

  @Test public void designKeepsTheColoursWithoutThePicture() {
    Random r = new Random(2);
    int[] px = new int[30000];
    for (int k = 0; k < px.length; k++) px[k] = 0xFF000000 | r.nextInt(1 << 24);
    Design d = new Design();
    d.image = ImageColors.of("bunt.jpg", px);
    d.source = Design.IMAGE;
    assertTrue(d.image.colors.length > 40 && d.image.colors.length <= ImageColors.MAX);
    d.set("imgCount", 12);
    Design e = Design.fromJsonString(d.toJson().toString());
    assertEquals(12, e.colors().size());
    assertEquals(d.colors().cols, e.colors().cols);
  }

  @Test public void olderFilesKeepTheirSource() {
    org.json.JSONObject o = new Design().toJson();
    o.remove("source");
    o.put("harmonyOn", true);
    assertEquals(Design.HARMONY, Design.fromJson(o).source);
    o.put("harmonyOn", false);
    assertEquals(Design.FIXED, Design.fromJson(o).source);
  }
}
