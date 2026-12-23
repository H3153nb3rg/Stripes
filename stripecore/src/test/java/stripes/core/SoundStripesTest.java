package stripes.core;

import static org.junit.Assert.*;

import java.util.Random;
import org.junit.Test;
import wavegen.core.sound.SoundAnalyzer;
import wavegen.core.sound.SoundSource;

public class SoundStripesTest {
  private static SoundSource constant(float bass, float mid, float high) {
    return (band, ago) -> band == SoundSource.BASS ? bass : band == SoundSource.MID ? mid : high;
  }

  @Test public void edgesNeverCrossAndTheFrameStays() {
    Random r = new Random(1);
    for (int t = 0; t < 60; t++) {
      Design d = new Design();
      d.randomize(r);
      d.marginOn = t % 2 == 0;
      SoundStripes s = new SoundStripes(SoundStripes.fitToScreen(d, 1080, 2400));
      s.reaction = 2;
      for (int f = 0; f < 8; f++) {
        s.update(f * 0.3, constant(r.nextFloat(), r.nextFloat(), r.nextFloat()));
        Bar first = s.bars[0], end = s.bars[s.bars.length - 1];
        assertEquals(first.from, s.across(first.from, 0), 1e-6);
        assertEquals(end.to, s.across(end.to, end.index), 1e-6);
        for (Bar b : s.bars) {
          assertTrue(s.across(b.to, b.index) > s.across(b.from, b.index));
          for (int j = 0; j < b.along.length; j += 9) {
            assertTrue(s.across(b.edgeB[j], b.index) >= s.across(b.edgeA[j], b.index));
          }
          assertTrue(Math.abs(s.tint[b.index]) <= 0.6f);
        }
      }
    }
  }

  @Test public void quietBarsOnlyBreatheAndBassMovesThem() {
    assertTrue(movement(null, 1) < 0.25);
    assertTrue(movement(constant(1, 0, 0), 1) > 2 * movement(null, 1));
    assertEquals(movement(null, 1), movement(constant(1, 1, 1), 0), 1e-9);
  }

  // largest relative change of a bar's width
  private static double movement(SoundSource src, float reaction) {
    SoundStripes s = new SoundStripes(new Design());
    s.reaction = reaction;
    s.update(5, src);
    double max = 0;
    for (Bar b : s.bars) {
      double w = s.across(b.to, b.index) - s.across(b.from, b.index);
      max = Math.max(max, Math.abs(w / (b.to - b.from) - 1));
    }
    return max;
  }

  @Test public void aDrumStartsAWaveThatPasses() {
    SoundAnalyzer an = new SoundAnalyzer(44100);
    SoundStripes s = new SoundStripes(new Design());
    float[] buf = new float[735];
    int bright = 0, frames = 0;
    double t = 0;
    for (int f = 0; f < 60 * 8; f++) {
      for (int k = 0; k < buf.length; k++, t += 1 / 44100.0) {
        double since = t % 1.0;                       // one drum hit per second
        buf[k] = (float) (0.6 * Math.exp(-since * 14) * Math.sin(2 * Math.PI * 60 * t));
      }
      an.process(buf, 0, buf.length);
      s.update(f / 60.0, an.history);
      float max = 0;
      for (float x : s.tint) max = Math.max(max, x);
      frames++;
      if (max > 0.1) bright++;
    }
    assertTrue(bright > frames * 0.3 && bright < frames);
  }

  @Test public void screenShapeKeepsTheShortSide() {
    Design d = new Design();
    d.bleedOn = true;
    Design p = SoundStripes.fitToScreen(d, 1080, 2400), l = SoundStripes.fitToScreen(d, 2400, 1080);
    assertEquals(297, p.fullW(), 0.01);
    assertEquals(660, p.fullH(), 0.01);
    assertEquals(660, l.fullW(), 0.01);
    assertEquals(297, l.fullH(), 0.01);
  }
}
