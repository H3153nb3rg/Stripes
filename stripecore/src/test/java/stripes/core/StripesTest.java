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
