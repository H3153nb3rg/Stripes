package stripes.core;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.Test;
import wavegen.core.ParamDef;

public class RingsTest {
  private static Design disc() {
    Design d = new Design();
    d.switchShape();
    return d;
  }

  private static Design busy() {
    Design d = disc();
    d.set("hand", 1);
    d.set("wave", 6);
    d.set("jitter", 1.5);
    d.set("ends", 10);
    d.set("uneven", 1);
    d.set("swIrregular", 1);
    return d;
  }

  private static String look(Design d) {
    StringBuilder s = new StringBuilder();
    for (Bar x : StripeBuilder.build(d)) {
      Ring b = (Ring) x;
      s.append(b.cx).append(b.cy).append(Arrays.hashCode(b.edgeA)).append(Arrays.hashCode(b.edgeB)).append(Arrays.hashCode(b.colors));
      if (b.colors.length > 1) s.append(Arrays.hashCode(b.bounds)).append(Arrays.hashCode(b.soft)).append(Arrays.deepHashCode(b.wobble));
    }
    return s.toString();
  }

  @Test public void startsAsDiscInQuarters() {
    Bar[] b = StripeBuilder.build(disc());
    assertEquals(7, b.length);
    assertEquals((297 - 40) / 2.0, b[6].to, 1e-4);
    for (Bar x : b) {
      assertEquals(4, x.colors.length);
      for (int k = 0; k <= 4; k++) assertEquals(k * Math.PI / 2, x.bounds[k], 1e-9);
    }
    assertEquals(1.2, (b[0].to - b[0].from) / (b[1].to - b[1].from), 1e-4);
  }

  @Test public void quartersRunClockwiseFromTheTop() {
    Ring b = (Ring) StripeBuilder.build(disc())[3];
    assertEquals(b.colors[0], b.colorAt(5, -5, 0.1));
    assertEquals(b.colors[1], b.colorAt(5, 5, 0.1));
    assertEquals(b.colors[2], b.colorAt(-5, 5, 0.1));
    assertEquals(b.colors[3], b.colorAt(-5, -5, 0.1));
  }

  @Test public void switchingBackRestoresTheBars() {
    Design d = new Design();
    d.set("count", 33);
    d.manual.put("2:0", 0x123456);
    String before = d.toJson().toString();
    d.switchShape();
    assertEquals(7, d.i("count"));
    assertTrue(d.manual.isEmpty());
    d = d.copy();
    d.switchShape();
    assertEquals(before, d.toJson().toString());
  }

  @Test public void oldFilesAreBars() {
    org.json.JSONObject o = new Design().toJson();
    o.remove("shape");
    o.remove("otherShape");
    Design d = Design.fromJson(o);
    assertFalse(d.rings);
    d.switchShape();
    assertEquals(7, d.i("count"));
  }

  @Test public void anyDiceGivesClosedOrderedRings() {
    Random r = new Random(3);
    for (int t = 0; t < 300; t++) {
      Design d = t < 3 ? busy() : disc();
      if (t >= 3) d.randomize(r);
      assertTrue(d.rings);
      d.marginOn = r.nextBoolean();
      if (t % 4 == 0) { d.set("swIrregular", 1); d.set("swCount", 12); d.set("ends", 10); }
      if (t % 7 == 0) d.set("count", 400);
      assertEquals(look(d), look(d.copy()));
      for (Bar x : StripeBuilder.build(d)) {
        Ring b = (Ring) x;
        int n = b.colors.length, m = b.along.length - 1;
        for (int k = 1; k <= n; k++) assertTrue(b.bounds[k] > b.bounds[k - 1]);
        assertEquals(2 * Math.PI, b.bounds[n] - b.bounds[0], 1e-9);
        for (int j = 0; j <= m; j++) assertTrue(b.edgeB[j] > b.edgeA[j] && b.edgeA[j] >= 0);
        assertEquals(b.edgeB[0], b.edgeB[m], 1e-6);
        assertEquals(b.edgeA[0], b.edgeA[m], 1e-6);
      }
    }
  }

  @Test public void neighbouringRingsLeaveNoGap() {
    Bar[] b = StripeBuilder.build(busy());
    for (int k = 1; k < b.length; k++) {
      Ring in = (Ring) b[k - 1], out = (Ring) b[k];
      for (double a = 0; a < 6.28; a += 0.01) assertTrue(out.inner(a) < in.outer(a));
    }
  }

  @Test public void joinedFieldsShareTheirColour() {
    Design d = disc();
    d.set("join", 1);
    for (Bar b : StripeBuilder.build(d)) for (int c : b.colors) assertEquals(b.colors[0], c);
  }

  @Test public void hitFindsRingAndField() {
    Design d = disc();
    Bar[] b = StripeBuilder.build(d);
    double r = (b[4].from + b[4].to) / 2 / Math.sqrt(2);
    assertArrayEquals(new int[] { 4, 0 }, StripeBuilder.hit(d, b, 148.5 + r, 210 - r));
    assertArrayEquals(new int[] { 4, 2 }, StripeBuilder.hit(d, b, 148.5 - r, 210 + r));
    assertNull(StripeBuilder.hit(d, b, 30, 40));
    d.set("size", 300);
    b = StripeBuilder.build(d);
    assertNotNull(StripeBuilder.hit(d, b, 30, 40));
    assertNull(StripeBuilder.hit(d, b, 10, 10));
  }

  @Test public void everyGroupThrowShows() {
    Random r = new Random(11);
    for (int which = 0; which < 4; which++) {
      Design d = disc();
      for (int t = 0; t < 40; t++) {
        String before = look(d);
        d.randomizeGroup(which, r);
        assertNotEquals(Design.SEED_NAMES[which], before, look(d));
      }
    }
  }

  @Test public void idleSeedsAreNamed() {
    Random r = new Random(12);
    for (int which : new int[] { Design.SEED_LAYOUT, Design.SEED_LINE, Design.SEED_SWITCH }) {
      Design d = disc();
      Design e = d.copy();
      e.newSeed(which, r);
      assertNotNull(d.seedIdle(which));
      assertEquals(look(d), look(e));
    }
  }

  @Test public void slidersWorkOrSayWhyNot() {
    Random r = new Random(11);
    Set<String> worked = new HashSet<>();
    for (int t = 0; t < 40; t++) {
      Design d = disc();
      d.source = t % 2;
      if (t > 0) d.randomize(r);
      d.set("count", 40);
      d.set("contrast", 0.1);
      for (ParamDef p : Params.ALL) {
        Design lo = d.copy(), hi = d.copy();
        lo.set(p.key, p.min + (p.max - p.min) * 0.05);
        hi.set(p.key, p.key.equals("turn") ? 200 : p.max);
        if (p.key.equals("swShare")) lo.set(p.key, 0);
        String why = Params.inactive(d, p.key);
        boolean same = look(lo).equals(look(hi));
        if (why != null) assertTrue(p.key + " wirkt trotz: " + why, same);
        else if (!same) worked.add(p.key);
        else assertTrue(p.key + " wirkt nicht: " + d.toJson(), p.key.equals("contrast") || p.key.equals("memory") || p.key.startsWith("sw") || p.key.equals("join"));
      }
    }
    for (ParamDef p : Params.ALL) {
      if (!p.group.equals(Params.IMAGE) && !p.key.equals("round")) assertTrue(p.key, worked.contains(p.key));
    }
  }
}
