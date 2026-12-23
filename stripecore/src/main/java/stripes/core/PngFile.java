package stripes.core;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Writes an RGB PNG strip by strip, so an A2 print at 360 dpi never has to
 * be in memory as a whole. Stores the resolution, the sRGB mark and the
 * parameter JSON; {@link #readJson} gets that JSON back.
 */
public final class PngFile {
  private PngFile() { }

  private static final byte[] SIGNATURE = { (byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10 };
  private static final String KEY = "stripes";

  public interface Strips {
    /** Pixels 0xRRGGBB of rows y0 .. y0+rows-1, row by row. The array may be longer. */
    int[] render(int y0, int rows);
  }

  public static void write(OutputStream os, int w, int h, int dpi, String json, int stripRows, Strips src) throws IOException {
    DataOutputStream out = new DataOutputStream(os);
    out.write(SIGNATURE);

    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    DataOutputStream d = new DataOutputStream(buf);
    d.writeInt(w);
    d.writeInt(h);
    d.write(new byte[] { 8, 2, 0, 0, 0 });           // 8 bit RGB
    chunk(out, "IHDR", buf);
    d.write(0);                                      // perceptual
    chunk(out, "sRGB", buf);
    int perMetre = (int) Math.round(dpi / 0.0254);
    d.writeInt(perMetre);
    d.writeInt(perMetre);
    d.write(1);
    chunk(out, "pHYs", buf);
    if (json != null) {
      d.write(KEY.getBytes(StandardCharsets.ISO_8859_1));
      d.write(new byte[5]);                          // end of key, not compressed, no language, no translation
      d.write(json.getBytes(StandardCharsets.UTF_8));
      chunk(out, "iTXt", buf);
    }

    Deflater deflater = new Deflater(6);
    DeflaterOutputStream z = new DeflaterOutputStream(buf, deflater, 1 << 16);
    try {
      byte[] prev = new byte[w * 3], cur = new byte[w * 3], line = new byte[w * 3 + 1];
      line[0] = 2;                                   // filter "up": vertical bars compress very well
      for (int y0 = 0; y0 < h; y0 += stripRows) {
        int rows = Math.min(stripRows, h - y0);
        int[] px = src.render(y0, rows);
        for (int y = 0; y < rows; y++) {
          for (int x = 0, q = y * w, k = 0; x < w; x++, q++) {
            int c = px[q];
            cur[k++] = (byte) (c >> 16);
            cur[k++] = (byte) (c >> 8);
            cur[k++] = (byte) c;
          }
          for (int k = 0; k < cur.length; k++) line[k + 1] = (byte) (cur[k] - prev[k]);
          z.write(line);
          byte[] t = prev; prev = cur; cur = t;
          if (buf.size() > 1 << 20) chunk(out, "IDAT", buf);
        }
      }
      z.finish();
      chunk(out, "IDAT", buf);
    } finally {
      deflater.end();
    }
    chunk(out, "IEND", buf);
    out.flush();
  }

  private static void chunk(DataOutputStream out, String type, ByteArrayOutputStream buf) throws IOException {
    byte[] t = type.getBytes(StandardCharsets.US_ASCII), data = buf.toByteArray();
    CRC32 crc = new CRC32();
    crc.update(t);
    crc.update(data);
    out.writeInt(data.length);
    out.write(t);
    out.write(data);
    out.writeInt((int) crc.getValue());
    buf.reset();
  }

  /** The embedded parameters, or null if this is not one of our PNGs. */
  public static String readJson(byte[] b) {
    for (int k = 0; k < SIGNATURE.length; k++) if (b.length <= k || b[k] != SIGNATURE[k]) return null;
    byte[] head = ("iTXt" + KEY + "\0\0\0\0\0").getBytes(StandardCharsets.ISO_8859_1);
    int p = 8;
    while (p + 12 <= b.length) {
      int len = ((b[p] & 255) << 24) | ((b[p + 1] & 255) << 16) | ((b[p + 2] & 255) << 8) | (b[p + 3] & 255);
      if (len < 0 || len > b.length - p - 12) return null;
      boolean ours = len >= head.length - 4;
      for (int k = 0; ours && k < head.length; k++) ours = b[p + 4 + k] == head[k];
      if (ours) return new String(b, p + 4 + head.length, len + 4 - head.length, StandardCharsets.UTF_8);
      p += len + 12;
    }
    return null;
  }
}
