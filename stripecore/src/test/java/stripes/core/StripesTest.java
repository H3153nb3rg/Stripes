package stripes.core;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;
import wavegen.core.FormatPreset;

public class StripesTest {
  private static Design busy() {
    Design d = new Design();
    d.set("count", 120);
    d.set("hand", 1);
    d.set("wave", 6);
    d.set("jitter", 1.5);
    d.set("uneven", 1);
    d.set("swShare", 1);
    d.set("swCount", 6);
    return d;
  }

  @Test public void equalStraightBarsFillTheFrame() {
    Design d = new Design();
    Bar[] b = StripeBuilder.build(d);
    assertEquals(60, b.length);
    double w = (297 - 40) / 60.0;
    for (Bar x : b) {
      assertEquals(w, x.to - x.from, 1e-4);
      assertEquals(2, x.along.length);
      assertEquals(x.from, x.edgeA[0], 0);
      assertEquals(x.edgeA[0], x.edgeA[1], 0);
      assertEquals(1, x.colors.length);
    }
    assertEquals(20, b[0].from, 1e-4);
    assertEquals(277, b[59].to, 1e-4);
  }

  @Test public void sameDesignSamePicture() {
    Bar[] a = StripeBuilder.build(busy()), b = StripeBuilder.build(Design.fromJsonString(busy().toJson().toString()));
    for (int k = 0; k < a.length; k++) {
      assertArrayEquals(a[k].edgeA, b[k].edgeA, 0);
      assertArrayEquals(a[k].edgeB, b[k].edgeB, 0);
      assertArrayEquals(a[k].stopColor, b[k].stopColor);
      assertArrayEquals(a[k].stopPos, b[k].stopPos, 0);
    }
  }

  @Test public void handDrawnEdgesNeverCross() {
    for (Bar b : StripeBuilder.build(busy()))
      for (int j = 0; j < b.along.length; j++) assertTrue(b.edgeB[j] >= b.edgeA[j]);
  }

  @Test public void segmentsAndStopsAreOrderedForAnyDice() {
    Random r = new Random(5);
    for (int t = 0; t < 300; t++) {
      Design d = new Design();
      d.randomize(r);
      d.marginOn = r.nextBoolean();
      d.bleedOn = r.nextBoolean();
      d.horizontal = r.nextBoolean();
      if (t % 3 == 0) { d.set("swShare", 1); d.set("swCount", 12); d.set("swIrregular", 1); d.set("swSoft", t % 2 * 80); }
      for (Bar b : StripeBuilder.build(d)) {
        for (int k = 1; k < b.bounds.length; k++) assertTrue(b.bounds[k] > b.bounds[k - 1]);
        for (int k = 1; k < b.stopPos.length; k++) assertTrue(b.stopPos[k] > b.stopPos[k - 1]);
        for (int k = 1; k < b.along.length; k++) assertTrue(b.along[k] >= b.along[k - 1]);
        assertTrue(b.stopPos[0] == 0 && b.stopPos[b.stopPos.length - 1] == 1);
      }
    }
  }

  @Test public void rerollingOneSeedKeepsTheRest() {
    Design d = busy(), e = busy();
    e.newSeed(Design.SEED_COLOR, new Random(9));
    Bar[] a = StripeBuilder.build(d), b = StripeBuilder.build(e);
    boolean changed = false;
    for (int k = 0; k < a.length; k++) {
      assertArrayEquals(a[k].edgeA, b[k].edgeA, 0);
      assertArrayEquals(a[k].bounds, b[k].bounds, 0);
      changed |= a[k].colors[0] != b[k].colors[0];
    }
    assertTrue(changed);
  }

  private static String look(Design d) {
    StringBuilder s = new StringBuilder();
    for (Bar b : StripeBuilder.build(d)) {
      s.append(java.util.Arrays.toString(b.edgeA)).append(java.util.Arrays.toString(b.edgeB));
      s.append(java.util.Arrays.toString(b.stopPos)).append(java.util.Arrays.toString(b.stopColor));
    }
    return s.toString();
  }

  @Test public void everyGroupThrowShowsAndKeepsTheOtherGroups() {
    Random r = new Random(11);
    for (int which = 0; which < 4; which++) {
      Design d = new Design();                       // straight, even, no colour change
      for (int t = 0; t < 40; t++) {
        Design before = d.copy();
        d.randomizeGroup(which, r);
        assertNotEquals(Design.SEED_NAMES[which], look(before), look(d));
        for (wavegen.core.ParamDef p : Params.ALL) {
          if (!p.group.equals(Design.SEED_NAMES[which])) assertEquals(p.key, before.f(p.key), d.f(p.key), 0);
        }
        for (int k = 0; k < 4; k++) if (k != which) assertEquals(before.seeds[k], d.seeds[k]);
      }
    }
  }

  @Test public void idleSeedsAreNamed() {
    Random r = new Random(12);
    for (int which : new int[] { Design.SEED_LAYOUT, Design.SEED_LINE, Design.SEED_SWITCH }) {
      Design d = new Design();
      for (int t = 0; t < 2; t++) {
        Design e = d.copy();
        e.newSeed(which, r);
        assertEquals(d.seedIdle(which) != null, look(d).equals(look(e)));
        d.randomizeGroup(which, r);
      }
    }
  }

  @Test public void bleedDoesNotMoveThePicture() {
    Design d = busy(), e = busy();
    d.marginOn = e.marginOn = false;
    e.bleedOn = true;
    Bar[] a = StripeBuilder.build(d), b = StripeBuilder.build(e);
    for (int k = 0; k < a.length; k++) {
      assertEquals(a[k].from, b[k].from, 0);
      assertArrayEquals(a[k].colors, b[k].colors);
    }
    assertTrue(b[0].edgeA[0] <= -3 && b[a.length - 1].edgeB[0] >= 300);
    assertTrue(b[0].along[0] <= -3 && b[0].along[b[0].along.length - 1] >= 423);
  }

  @Test public void manualColourChangesOnlyThatSegment() {
    Design d = busy(), e = busy();
    e.manual.put(Design.key(10, 1), 0x123456);
    Bar[] a = StripeBuilder.build(d), b = StripeBuilder.build(e);
    assertEquals(0x123456, b[10].colors[1]);
    for (int k = 0; k < a.length; k++)
      for (int s = 0; s < a[k].colors.length; s++)
        if (k != 10 || s != 1) assertEquals(a[k].colors[s], b[k].colors[s]);
  }

  @Test public void switchesCanBeHardSoftOrMixed() {
    Design d = busy();
    d.set("swSoft", 20);
    assertEquals(0, hardShare(d), 0);
    d.set("swHard", 1);
    assertEquals(1, hardShare(d), 0);
    d.set("swHard", 0.5);
    assertEquals(0.5, hardShare(d), 0.1);
  }

  private static double hardShare(Design d) {
    int hard = 0, all = 0;
    for (Bar b : StripeBuilder.build(d)) {
      for (int k = 0; k < b.colors.length - 1; k++) {
        double mm = (b.stopPos[k * 9 + 9] - b.stopPos[k * 9 + 1]) * (b.end - b.start);
        all++;
        if (mm < 0.1) hard++;
      }
    }
    return hard / (double) all;
  }

  /** Every slider either changes the picture or says why not. */
  @Test public void slidersWorkOrSayWhyNot() {
    Random r = new Random(11);
    java.util.Set<String> worked = new java.util.HashSet<>();
    for (int t = 0; t < 40; t++) {
      Design d = new Design();
      if (t % 3 > 0) {
        int[] px = new int[3000];
        for (int k = 0; k < px.length; k++) px[k] = 0xFF000000 | r.nextInt(1 << 24);
        d.image = ImageColors.of("zufall", px);
        d.source = t % 3;
      }
      if (t > 0) d.randomize(r);
      d.set("count", 40);
      d.set("contrast", 0.1);
      if (t % 5 == 1) d.marginOn = false;
      for (wavegen.core.ParamDef p : Params.ALL) {
        Design lo = d.copy(), hi = d.copy();
        lo.set(p.key, p.min + (p.max - p.min) * 0.05);
        hi.set(p.key, p.max);
        if (p.key.equals("swShare")) lo.set(p.key, 0);
        boolean off = Params.inactive(d, p.key) != null;
        boolean same = print(lo).equals(print(hi));
        if (off) assertTrue(p.key + " wirkt trotz Hinweis", same);
        else if (!same) worked.add(p.key);
        else assertTrue(p.key + " wirkt nicht: " + d.toJson(), p.key.equals("contrast") || p.key.equals("memory") || p.key.startsWith("sw"));
      }
    }
    for (wavegen.core.ParamDef p : Params.ALL) assertEquals(p.key, !p.group.equals(Params.DISC), worked.contains(p.key));
  }

  private static String print(Design d) {
    StringBuilder s = new StringBuilder();
    for (Bar b : StripeBuilder.build(d)) {
      s.append(java.util.Arrays.hashCode(b.along)).append(java.util.Arrays.hashCode(b.edgeA)).append(java.util.Arrays.hashCode(b.edgeB));
      s.append(java.util.Arrays.hashCode(b.stopColor));
      if (b.colors.length > 1) s.append(java.util.Arrays.hashCode(b.stopPos));
    }
    return s.toString();
  }

  @Test public void roundEndsWorkOnStraightBars() {
    Design d = new Design();
    d.set("round", 1);
    Bar b = StripeBuilder.build(d)[3];
    assertEquals(0, b.edgeB[0] - b.edgeA[0], 1e-6);
    int mid = b.along.length / 2;
    assertEquals(b.to - b.from, b.edgeB[mid] - b.edgeA[mid], 0.3);
  }

  @Test public void oldFilesKeepTheirLook() {
    org.json.JSONObject o = new Design().toJson();
    o.put("version", 1);
    o.getJSONObject("params").put("hand", 0.5).put("round", 0.6).put("ends", 2);
    Design d = Design.fromJson(o);
    assertEquals(0.3, d.f("round"), 1e-6);
    assertEquals(1, d.f("ends"), 1e-6);
  }

  @Test public void hitFindsBarAndSegment() {
    Design d = new Design();
    d.set("swShare", 1);
    Bar[] b = StripeBuilder.build(d);
    Bar x = b[7];
    double mid = (x.bounds[1] + x.bounds[2]) / 2;
    assertArrayEquals(new int[] { 7, 1 }, StripeBuilder.hit(d, b, (x.from + x.to) / 2, mid));
    assertNull(StripeBuilder.hit(d, b, 5, 5));
    d.horizontal = true;
    b = StripeBuilder.build(d);
    x = b[7];
    assertEquals(7, StripeBuilder.hit(d, b, 100, (x.from + x.to) / 2)[0]);
  }

  @Test public void a2At360Dpi() {
    Design d = new Design();
    d.applyFormat(FormatPreset.byName("A2"));
    assertEquals(5953, d.pxW());
    assertEquals(8419, d.pxH());
    d.bleedOn = true;
    assertEquals(6038, d.pxW());
    assertEquals(8504, d.pxH());
  }

  @Test(expected = IllegalArgumentException.class) public void foreignJsonIsRefused() {
    Design.fromJsonString("{\"layers\":[]}");
  }
}
