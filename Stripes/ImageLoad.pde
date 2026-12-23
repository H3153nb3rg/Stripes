// Takes the colours of a photo or painting. Only a small copy is read, so
// large camera files are quick and need little memory.

import java.awt.RenderingHints;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

PImage thumb;                          // small copy for the control window
String thumbName = "";

public void imageSelected(final File f) {
  if (f == null) return;
  status = "Lese " + f.getName() + " …";
  try {
    BufferedImage img = readSmall(f, 400);
    int w = img.getWidth(), h = img.getHeight();
    final ImageColors c = ImageColors.of(f.getName(), img.getRGB(0, 0, w, h, null, 0, w));
    final PImage t = makeThumb(img, 150, 100);
    post(() -> {
      history.settle();
      thumb = t;
      thumbName = f.getName();
      design.image = c;
      design.source = Design.IMAGE;
      status = "Farben aus " + f.getName();
      uiDirty = true;
      changed();
    });
  } catch (Exception e) {
    status = "Bild nicht lesbar: " + e.getMessage();
  }
}

// About maxSide pixels on the longer side, colours converted to sRGB by getRGB().
BufferedImage readSmall(File f, int maxSide) throws IOException {
  try (ImageInputStream in = ImageIO.createImageInputStream(f)) {
    Iterator<ImageReader> it = in == null ? null : ImageIO.getImageReaders(in);
    if (it == null || !it.hasNext()) throw new IOException("Format nicht unterstützt, bitte als JPG oder PNG speichern");
    ImageReader r = it.next();
    try {
      r.setInput(in, true, true);
      int step = Math.max(1, Math.max(r.getWidth(0), r.getHeight(0)) / maxSide);
      ImageReadParam p = r.getDefaultReadParam();
      p.setSourceSubsampling(step, step, 0, 0);
      return r.read(0, p);
    } finally {
      r.dispose();
    }
  }
}

PImage makeThumb(BufferedImage img, int maxW, int maxH) {
  double s = Math.min(maxW / (double) img.getWidth(), maxH / (double) img.getHeight());
  int w = Math.max(1, (int) (img.getWidth() * s)), h = Math.max(1, (int) (img.getHeight() * s));
  BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
  Graphics2D g = small.createGraphics();
  g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
  g.drawImage(img, 0, 0, w, h, null);
  g.dispose();
  PImage t = createImage(w, h, RGB);
  small.getRGB(0, 0, w, h, t.pixels, 0, w);
  t.updatePixels();
  return t;
}
