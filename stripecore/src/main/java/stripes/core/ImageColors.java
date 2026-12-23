package stripes.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import wavegen.core.Colors;
import wavegen.core.Palette;

/**
 * The colours of a picture, reduced to at most {@link #MAX} real colours with
 * the share of the picture each stands for. A design keeps this summary, not
 * the picture, so palettes can still be changed after loading a file.
 */
public final class ImageColors {
  public static final int MAX = 64;
  private static final double CELL = 0.03;         // Oklab grid for the first grouping

  public final String name;
  public final int[] colors;
  public final double[] shares;
  private final double[][] labs;

  private ImageColors(String name, int[] colors, double[] shares) {
    this.name = name;
    this.colors = colors;
    this.shares = shares;
    labs = new double[colors.length][];
    for (int k = 0; k < colors.length; k++) labs[k] = Colors.toOklab(colors[k]);
  }

  private static final class Cell {
    double n, r, g, b;
    double[] lab;
    int rgb;
  }

  /** Pixels as 0xAARRGGBB; mostly transparent ones are left out. A few ten thousand pixels are plenty. */
  public static ImageColors of(String name, int[] argb) {
    HashMap<Long, Cell> grid = new HashMap<>();
    HashMap<Integer, Cell> seen = new HashMap<>();  // same colour, same cell: saves the conversion
    List<Cell> cells = new ArrayList<>();
    double total = 0;
    for (int p : argb) {
      if (p >>> 24 < 128) continue;
      Cell c = seen.get(p & 0xFFFFFF);
      if (c == null) {
        double[] lab = Colors.toOklab(p & 0xFFFFFF);
        long key = Math.round(lab[0] / CELL) * 1000000 + (Math.round(lab[1] / CELL) + 500) * 1000 + Math.round(lab[2] / CELL) + 500;
        c = grid.get(key);
        if (c == null) { c = new Cell(); grid.put(key, c); cells.add(c); }
        seen.put(p & 0xFFFFFF, c);
      }
      c.n++;
      c.r += p >> 16 & 255;
      c.g += p >> 8 & 255;
      c.b += p & 255;
      total++;
    }
    if (total == 0) throw new IllegalArgumentException("Das Bild enthält keine sichtbaren Farben");
    for (Cell c : cells) {
      c.rgb = (int) Math.round(c.r / c.n) << 16 | (int) Math.round(c.g / c.n) << 8 | (int) Math.round(c.b / c.n);
      c.lab = Colors.toOklab(c.rgb);
    }

    double[][] lab = new double[cells.size()][];
    double[] weight = new double[lab.length];
    for (int k = 0; k < lab.length; k++) { lab[k] = cells.get(k).lab; weight[k] = cells.get(k).n / total; }
    int[] pick = pick(lab, weight, MAX, 0.5);

    // k-means from there; each group is shown by the real colour nearest its mean
    double[][] mean = new double[pick.length][];
    for (int k = 0; k < pick.length; k++) mean[k] = lab[pick[k]];
    double[] share = new double[pick.length];
    for (int round = 0; round < 6; round++) {
      double[][] sum = new double[pick.length][3];
      share = new double[pick.length];
      for (int q = 0; q < lab.length; q++) {
        int m = nearest(mean, lab[q]);
        share[m] += weight[q];
        for (int x = 0; x < 3; x++) sum[m][x] += weight[q] * lab[q][x];
      }
      for (int m = 0; m < mean.length; m++) {
        if (share[m] > 0) mean[m] = new double[] { sum[m][0] / share[m], sum[m][1] / share[m], sum[m][2] / share[m] };
      }
    }
    ArrayList<Integer> order = new ArrayList<>();
    for (int m = 0; m < mean.length; m++) if (share[m] > 0) order.add(m);
    final double[] s = share;
    order.sort((a, b) -> Double.compare(s[b], s[a]));
    int[] colors = new int[order.size()];
    double[] shares = new double[colors.length];
    for (int k = 0; k < colors.length; k++) {
      colors[k] = cells.get(nearest(lab, mean[order.get(k)])).rgb;
      shares[k] = share[order.get(k)];
    }
    return new ImageColors(name, colors, shares);
  }

  /**
   * Largest area first, then always the colour that adds most. Accent 0 goes
   * by area, 1 only by how different a colour is, so small spots get in.
   */
  public Palette palette(int count, double accent) {
    Palette p = new Palette("Bild: " + name);
    for (int k : pick(labs, shares, count, accent)) p.cols.add(colors[k]);
    p.source = "image";
    return p;
  }

  private static int[] pick(double[][] lab, double[] weight, int count, double accent) {
    int n = Math.min(count, lab.length), first = 0;
    for (int k = 1; k < lab.length; k++) if (weight[k] > weight[first]) first = k;
    double[] near = new double[lab.length], w = new double[lab.length];
    for (int k = 0; k < lab.length; k++) { near[k] = 9; w[k] = Math.pow(weight[k], 1 - accent); }
    int[] pick = new int[n];
    int next = first;
    for (int i = 0; i < n; i++) {
      pick[i] = next;
      double best = -1;
      int q = 0;
      for (int k = 0; k < lab.length; k++) {
        near[k] = Math.min(near[k], dist2(lab[k], lab[pick[i]]));
        double score = near[k] * w[k];
        if (score > best) { best = score; q = k; }
      }
      if (best <= 0) return java.util.Arrays.copyOf(pick, i + 1);   // nothing new left
      next = q;
    }
    return pick;
  }

  private static int nearest(double[][] set, double[] x) {
    int best = 0;
    double d = 99;
    for (int k = 0; k < set.length; k++) {
      double e = dist2(set[k], x);
      if (e < d) { d = e; best = k; }
    }
    return best;
  }

  private static double dist2(double[] a, double[] b) {
    double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
    return x * x + y * y + z * z;
  }

  JSONObject toJson() throws JSONException {
    JSONObject o = new JSONObject();
    JSONArray c = new JSONArray(), s = new JSONArray();
    for (int k = 0; k < colors.length; k++) {
      c.put(Colors.hexOf(colors[k]));
      s.put(shares[k]);
    }
    o.put("name", name);
    o.put("colors", c);
    o.put("shares", s);
    return o;
  }

  /** Null if there is nothing usable. */
  static ImageColors fromJson(JSONObject o) {
    if (o == null) return null;
    JSONArray c = o.optJSONArray("colors"), s = o.optJSONArray("shares");
    if (c == null || s == null || c.length() != s.length()) return null;
    int n = Math.min(MAX, c.length());
    int[] colors = new int[n];
    double[] shares = new double[n];
    for (int k = 0; k < n; k++) {
      Integer x = Colors.parseHex(c.optString(k, ""));
      shares[k] = s.optDouble(k, 0);
      if (x == null || !(shares[k] > 0)) return null;
      colors[k] = x;
    }
    return n == 0 ? null : new ImageColors(o.optString("name", "Bild"), colors, shares);
  }
}
