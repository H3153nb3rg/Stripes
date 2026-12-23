package stripes.core;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import wavegen.core.Colors;
import wavegen.core.FormatPreset;
import wavegen.core.Palette;
import wavegen.core.ParamDef;

/** Everything that defines one picture. The same design always gives the same picture. */
public final class Design {
  /** Layout, line, colour and colour change each have their own seed, so one can be rerolled alone. */
  public static final int SEED_LAYOUT = 0, SEED_LINE = 1, SEED_COLOR = 2, SEED_SWITCH = 3;
  public static final String[] SEED_NAMES = { "Aufteilung", "Linie", "Farbe", "Farbwechsel" };
  private static final long SEED_MASK = 0xFFFFFFFFL;

  public String formatName = "A3";
  public float widthMm = 297, heightMm = 420;       // portrait size
  public boolean landscape = false;
  public int dpi = 360;

  public boolean bleedOn = false;
  public float bleedMm = 3;
  public boolean marginOn = true;
  public float marginMm = 20;
  /** Passepartout and gaps. */
  public int paper = 0xF7F4E6;

  public boolean horizontal = false;
  public int distribution = 0;
  public int order = 0;
  public final long[] seeds = { 1, 2, 3, 4 };
  /** Where the colours come from. */
  public static final int FIXED = 0, HARMONY = 1, IMAGE = 2;
  public static final String[] SOURCES = { "Feste Palette", "Harmonie", "Bild" };
  public int source = FIXED;
  /** Colours of the picture last loaded, or null. */
  public ImageColors image = null;
  /** The fixed palette, used with {@link #FIXED}. */
  public Palette palette = Palette.fallback();
  /** Harmony rule, an index of {@link Harmony#SCHEMES}. */
  public int scheme = 0;

  /** Colours set by hand, key = {@link #key}. */
  public final TreeMap<String, Integer> manual = new TreeMap<>();

  private final Map<String, Float> values = new HashMap<>();

  public Design() {
    for (ParamDef d : Params.ALL) values.put(d.key, d.def);
  }

  public static String key(int bar, int segment) { return bar + ":" + segment; }

  public float f(String key) { return values.get(key); }
  public int i(String key) { return Math.round(values.get(key)); }

  public void set(String key, double v) {
    ParamDef d = Params.def(key);
    if (d == null || Double.isNaN(v)) return;
    float x = (float) Math.max(d.min, Math.min(d.max, v));
    values.put(key, d.isInt ? Math.round(x) : x);
  }

  /** The colours in use. The first one is the lead colour. */
  public Palette colors() {
    if (source == HARMONY) return Harmony.palette(this);
    if (source == IMAGE && image != null) return image.palette(i("imgCount"), f("imgAccent"));
    return palette;
  }

  public float pageW() { return landscape ? heightMm : widthMm; }
  public float pageH() { return landscape ? widthMm : heightMm; }
  public float bleed() { return bleedOn ? bleedMm : 0; }
  public float margin() { return marginOn ? Math.min(marginMm, Math.min(widthMm, heightMm) * 0.45f) : 0; }
  public float fullW() { return pageW() + 2 * bleed(); }
  public float fullH() { return pageH() + 2 * bleed(); }
  public int pxW() { return (int) Math.round(fullW() / 25.4 * dpi); }
  public int pxH() { return (int) Math.round(fullH() / 25.4 * dpi); }

  public void applyFormat(FormatPreset f) {
    formatName = f.name;
    widthMm = f.w;
    heightMm = f.h;
  }

  /** Same settings, another random picture. */
  public void newSeed(int which, Random r) {
    seeds[which] = r.nextLong() & SEED_MASK;
    if (which == SEED_COLOR) manual.clear();
  }

  /** Why a new seed alone changes nothing, or null if it does. */
  public String seedIdle(int which) {
    switch (which) {
    case SEED_LAYOUT: return f("uneven") > 0 ? null : "Ungleichheit ist 0";
    case SEED_LINE:
      if (f("hand") > 0 && (f("wave") > 0 || f("jitter") > 0) || f("ends") > 0 && marginOn) return null;
      return "Handanteil und unruhige Enden sind 0";
    case SEED_SWITCH: return f("swShare") > 0 ? null : "Anteil Balken ist 0";
    default: return null;
    }
  }

  /** Other random pictures from the same settings. */
  public void newSeeds(Random r, Locks l) {
    for (int k = 0; k < seeds.length; k++) if (!l.hasGroup(SEED_NAMES[k])) newSeed(k, r);
  }

  /**
   * Rolls the seed and all parameters of one group. The parameter that switches
   * the group on never comes out near 0, so every throw shows.
   */
  public void randomizeGroup(int which, Random r) { randomizeGroup(which, r, new Locks()); }

  public void randomizeGroup(int which, Random r, Locks l) {
    if (l.hasGroup(SEED_NAMES[which])) return;
    newSeed(which, r);
    roll(r, l, SEED_NAMES[which]);
    switch (which) {
    case SEED_LAYOUT:
      if (!l.has("distribution")) distribution = r.nextInt(Params.DISTRIBUTIONS.length);
      put(l, "uneven", 0.2 + 0.8 * r.nextDouble());
      if (r.nextBoolean()) put(l, "gap", 0);
      break;
    case SEED_LINE:
      put(l, "hand", 0.2 + 0.8 * r.nextDouble());
      if (r.nextBoolean()) put(l, "ends", 0);
      if (r.nextBoolean()) put(l, "round", 0);
      break;
    case SEED_COLOR:
      if (!l.has("order")) order = r.nextInt(Params.ORDERS.length);
      if (r.nextBoolean()) put(l, "free", 0);
      if (r.nextBoolean()) put(l, "beat", 0);
      break;
    default:
      put(l, "swShare", 0.15 + 0.85 * r.nextDouble());
      break;
    }
  }

  /** A new base colour, rule and variation. */
  public void randomizeHarmony(Random r) { randomizeHarmony(r, new Locks()); }

  public void randomizeHarmony(Random r, Locks l) {
    source = HARMONY;
    if (!l.has("scheme")) scheme = r.nextInt(Harmony.SCHEMES.length);
    roll(r, l, Params.HARMONY);
  }

  private void put(Locks l, String key, double v) { if (!l.has(key)) set(key, v); }

  private void roll(Random r, Locks l, String... groups) {
    for (ParamDef d : Params.ALL) {
      if (Arrays.asList(groups).contains(d.group)) put(l, d.key, d.rmin + (d.rmax - d.rmin) * r.nextDouble());
    }
  }

  /** Rolls all seeds and parameters, and the harmony if it is in use. Format, paper and a fixed palette stay. */
  public void randomize(Random r) { randomize(r, new Locks()); }

  public void randomize(Random r, Locks l) {
    newSeeds(r, l);
    roll(r, l, Params.LAYOUT, Params.LINE, Params.COLOR, Params.SWITCH);
    if (source == HARMONY) randomizeHarmony(r, l);
    if (source == IMAGE) roll(r, l, Params.IMAGE);
    if (r.nextBoolean()) put(l, "free", 0);
    if (r.nextBoolean()) put(l, "beat", 0);
    if (r.nextBoolean()) put(l, "uneven", 0);       // strict pictures should come up often
    if (r.nextBoolean()) { put(l, "hand", 0); put(l, "ends", 0); }
    if (r.nextBoolean()) put(l, "round", 0);
    if (r.nextBoolean()) put(l, "swShare", 0);
    if (r.nextBoolean()) put(l, "gap", 0);
    if (!l.has("distribution")) distribution = r.nextInt(Params.DISTRIBUTIONS.length);
    if (!l.has("order")) order = r.nextInt(Params.ORDERS.length);
  }

  public Design copy() { return fromJson(toJson()); }

  public JSONObject toJson() {
    try {
      JSONObject o = new JSONObject();
      o.put("app", "stripes");
      o.put("version", 2);
      o.put("format", formatName);
      o.put("widthMm", (Object) widthMm);
      o.put("heightMm", (Object) heightMm);
      o.put("landscape", landscape);
      o.put("dpi", dpi);
      o.put("bleedOn", bleedOn);
      o.put("bleedMm", (Object) bleedMm);
      o.put("marginOn", marginOn);
      o.put("marginMm", (Object) marginMm);
      o.put("paper", Colors.hexOf(paper));
      o.put("horizontal", horizontal);
      o.put("distribution", distribution);
      o.put("order", order);
      JSONArray s = new JSONArray();
      for (long x : seeds) s.put(x);
      o.put("seeds", s);
      JSONObject p = new JSONObject();
      for (ParamDef d : Params.ALL) p.put(d.key, (Object) values.get(d.key));
      o.put("params", p);
      JSONObject m = new JSONObject();
      for (Map.Entry<String, Integer> e : manual.entrySet()) m.put(e.getKey(), Colors.hexOf(e.getValue()));
      o.put("manual", m);
      o.put("palette", palette.toJson());
      o.put("source", SOURCES[source]);
      if (image != null) o.put("image", image.toJson());
      o.put("scheme", Harmony.SCHEMES[scheme]);
      return o;
    } catch (JSONException e) {
      throw new IllegalStateException(e);
    }
  }

  public static Design fromJsonString(String text) {
    try {
      return fromJson(new JSONObject(text));
    } catch (JSONException e) {
      throw new IllegalArgumentException("JSON nicht lesbar: " + e.getMessage(), e);
    }
  }

  public static Design fromJson(JSONObject o) {
    if (!"stripes".equals(o.optString("app"))) throw new IllegalArgumentException("Das ist keine Stripes-Datei");
    Design d = new Design();
    d.formatName = o.optString("format", d.formatName);
    d.widthMm = clamp(o.optDouble("widthMm", d.widthMm), 50, FormatPreset.MAX_SIDE_MM);
    d.heightMm = clamp(o.optDouble("heightMm", d.heightMm), 50, FormatPreset.MAX_SIDE_MM);
    d.landscape = o.optBoolean("landscape", d.landscape);
    d.dpi = (int) clamp(o.optInt("dpi", d.dpi), 72, 360);
    d.bleedOn = o.optBoolean("bleedOn", d.bleedOn);
    d.bleedMm = clamp(o.optDouble("bleedMm", d.bleedMm), 0, 10);
    d.marginOn = o.optBoolean("marginOn", d.marginOn);
    d.marginMm = clamp(o.optDouble("marginMm", d.marginMm), 0, 100);
    Integer paper = Colors.parseHex(o.optString("paper", ""));
    if (paper != null) d.paper = paper;
    d.horizontal = o.optBoolean("horizontal", d.horizontal);
    d.distribution = (int) clamp(o.optInt("distribution", 0), 0, Params.DISTRIBUTIONS.length - 1);
    d.order = (int) clamp(o.optInt("order", 0), 0, Params.ORDERS.length - 1);
    d.image = ImageColors.fromJson(o.optJSONObject("image"));
    d.source = o.optBoolean("harmonyOn", false) ? HARMONY : FIXED;    // files before the picture palettes
    for (int k = 0; k < SOURCES.length; k++) if (SOURCES[k].equals(o.optString("source"))) d.source = k;
    if (d.source == IMAGE && d.image == null) d.source = FIXED;
    for (int k = 0; k < Harmony.SCHEMES.length; k++) if (Harmony.SCHEMES[k].equals(o.optString("scheme"))) d.scheme = k;
    JSONArray s = o.optJSONArray("seeds");
    if (s != null) for (int k = 0; k < Math.min(s.length(), d.seeds.length); k++) d.seeds[k] = s.optLong(k, d.seeds[k]);
    JSONObject p = o.optJSONObject("params");
    if (p != null) for (ParamDef q : Params.ALL) d.set(q.key, p.optDouble(q.key, q.def));
    if (o.optInt("version", 1) < 2) {                 // version 1 scaled the ends by the hand share
      d.set("ends", d.f("ends") * d.f("hand"));
      d.set("round", d.f("round") * d.f("hand"));
    }
    JSONObject m = o.optJSONObject("manual");
    if (m != null) {
      for (Iterator<String> it = m.keys(); it.hasNext();) {
        String k = it.next();
        Integer c = Colors.parseHex(m.optString(k, ""));
        if (c != null) d.manual.put(k, c);
      }
    }
    JSONObject pal = o.optJSONObject("palette");
    if (pal != null) {
      Palette q = Palette.fromJson(pal);
      if (q.size() > 0) d.palette = q;
    }
    return d;
  }

  private static float clamp(double v, double lo, double hi) {
    return Double.isNaN(v) ? (float) lo : (float) Math.max(lo, Math.min(hi, v));
  }
}
