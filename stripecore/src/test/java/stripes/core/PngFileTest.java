package stripes.core;

import static org.junit.Assert.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import org.junit.Test;

public class PngFileTest {
  @Test public void pixelsAndParametersSurvive() throws Exception {
    final int w = 37, h = 50;
    String json = "{\"name\":\"Grün\"}";
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    PngFile.write(out, w, h, 360, json, 16, (y0, rows) -> {
      int[] px = new int[w * rows];
      for (int k = 0; k < px.length; k++) px[k] = color(k % w, y0 + k / w);
      return px;
    });
    BufferedImage img = ImageIO.read(new ByteArrayInputStream(out.toByteArray()));
    assertEquals(w, img.getWidth());
    assertEquals(h, img.getHeight());
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) assertEquals(color(x, y), img.getRGB(x, y) & 0xFFFFFF);
    assertEquals(json, PngFile.readJson(out.toByteArray()));
    assertNull(PngFile.readJson(new byte[] { 1, 2, 3 }));
  }

  private static int color(int x, int y) { return (x * 7919 + y * 104729) & 0xFFFFFF; }
}
