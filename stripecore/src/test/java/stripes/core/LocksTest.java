package stripes.core;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;
import wavegen.core.ParamDef;

public class LocksTest {
  @Test public void lockedValuesSurviveEveryDice() {
    Random r = new Random(3);
    for (ParamDef p : Params.ALL) {
      Locks l = new Locks();
      l.toggle(p.key);
      Design d = new Design();
      d.source = p.group.equals(Params.HARMONY) ? Design.HARMONY : Design.FIXED;
      for (int t = 0; t < 10; t++) {
        d.randomize(r, l);
        for (int g = 0; g < 4; g++) d.randomizeGroup(g, r, l);
        if (d.source == Design.HARMONY) d.randomizeHarmony(r, l);
        assertEquals(p.key, new Design().f(p.key), d.f(p.key), 0);
      }
    }
  }

  @Test public void lockedChoicesStay() {
    Random r = new Random(4);
    Locks l = new Locks();
    for (String k : new String[] { "distribution", "order", "scheme" }) l.toggle(k);
    Design d = new Design();
    d.source = Design.HARMONY;
    d.distribution = 2;
    d.order = 3;
    d.scheme = 5;
    for (int t = 0; t < 30; t++) {
      d.randomize(r, l);
      assertEquals(2, d.distribution);
      assertEquals(3, d.order);
      assertEquals(5, d.scheme);
    }
  }

  @Test public void lockedGroupKeepsItsRandomPictureAndPaintedBars() {
    Random r = new Random(5);
    Locks l = new Locks();
    l.toggleGroup(Params.COLOR);
    Design d = new Design();
    d.manual.put(Design.key(3, 0), 0x123456);
    long seed = d.seeds[Design.SEED_COLOR], other = d.seeds[Design.SEED_LINE];
    d.randomize(r, l);
    d.newSeeds(r, l);
    assertEquals(seed, d.seeds[Design.SEED_COLOR]);
    assertNotEquals(other, d.seeds[Design.SEED_LINE]);
    assertEquals(1, d.manual.size());
  }

  @Test public void openingOneValueOfALockedGroupKeepsTheOthers() {
    Locks l = new Locks();
    l.toggle("wave");
    l.toggleGroup(Params.LINE);
    l.toggle("hand");
    assertFalse(l.has("hand"));
    assertFalse(l.hasGroup(Params.LINE));
    assertTrue(l.has("wave") && l.has("jitter") && l.has("round"));
    l.toggleGroup(Params.LINE);
    l.toggleGroup(Params.LINE);
    assertFalse(l.has("wave"));
  }
}
