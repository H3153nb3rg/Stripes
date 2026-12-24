package stripes.core;

import wavegen.core.ParamDef;

/**
 * All numeric parameters of a design. This one list drives the sliders, the
 * JSON fields and the dice, so a new parameter is declared once. All lengths
 * are millimetres.
 */
public final class Params {
  private Params() { }

  public static final String LAYOUT = "Aufteilung", LINE = "Linie", COLOR = "Farbe", SWITCH = "Farbwechsel", HARMONY = "Harmonie", IMAGE = "Bild", DISC = "Scheibe";

  public static final String[] DISTRIBUTIONS = { "Zufällig", "Schmal nach breit", "Gruppen" };
  public static final String[] ORDERS = { "Zufällig", "Der Reihe nach", "Verlauf", "Davis" };

  public static final int DAVIS = 3;

  public static final ParamDef[] ALL = {
    new ParamDef(LAYOUT, "count", "Anzahl Balken", 2, 400, 60, true, 12, 180),
    new ParamDef(LAYOUT, "uneven", "Ungleichheit", 0, 1, 0, false),
    new ParamDef(LAYOUT, "groupSize", "Gruppengröße", 2, 12, 4, true),
    new ParamDef(LAYOUT, "gap", "Lücke mm", 0, 10, 0, false, 0, 1.5f),

    new ParamDef(LINE, "hand", "Handanteil", 0, 1, 0, false),
    new ParamDef(LINE, "wave", "Welligkeit mm", 0, 6, 1, false, 0.2f, 2.5f),
    new ParamDef(LINE, "waveLen", "Wellenlänge mm", 10, 300, 90, false, 30, 200),
    new ParamDef(LINE, "jitter", "Zittern mm", 0, 1.5f, 0.2f, false, 0, 0.5f),
    new ParamDef(LINE, "ends", "Unruhige Enden mm", 0, 10, 0, false, 0, 3),
    new ParamDef(LINE, "round", "Runde Enden", 0, 1, 0, false),

    new ParamDef(COLOR, "contrast", "Mindestkontrast", 0, 0.5f, 0.12f, false, 0, 0.3f),
    new ParamDef(COLOR, "scatter", "Farbstreuung", 0, 1, 0, false, 0, 0.5f),
    new ParamDef(COLOR, "free", "Anteil freie Farben", 0, 1, 0, false, 0, 0.3f),
    new ParamDef(COLOR, "memory", "Davis: Rückblick", 2, 5, 3, true),
    new ParamDef(COLOR, "beat", "Leitfarbe alle n Balken", 0, 12, 0, true),
    new ParamDef(COLOR, "beatLoose", "Takt lockern", 0, 1, 0.3f, false),

    new ParamDef(SWITCH, "swShare", "Anteil Balken", 0, 1, 0, false),
    new ParamDef(SWITCH, "swCount", "Wechsel je Balken", 1, 12, 3, true, 1, 8),
    new ParamDef(SWITCH, "swIrregular", "Unregelmäßigkeit", 0, 1, 0.8f, false),
    new ParamDef(SWITCH, "swSoft", "Übergang weich mm", 0, 80, 12, false, 0, 40),
    new ParamDef(SWITCH, "swHard", "Anteil harte Wechsel", 0, 1, 0, false),

    // the base colour in OKLCH
    new ParamDef(HARMONY, "baseH", "Farbton °", 0, 360, 25, false),
    new ParamDef(HARMONY, "baseC", "Sättigung", 0, 0.33f, 0.2f, false, 0.08f, 0.26f),
    new ParamDef(HARMONY, "baseL", "Helligkeit", 0, 1, 0.62f, false, 0.45f, 0.8f),
    new ParamDef(HARMONY, "harmCount", "Anzahl Farben", 2, 16, 7, true, 4, 12),
    new ParamDef(HARMONY, "harmSpread", "Farbton-Fächer °", 0, 60, 20, false, 5, 40),
    new ParamDef(HARMONY, "harmLight", "Helligkeits-Spanne", 0, 1, 0.6f, false, 0.3f, 1),
    new ParamDef(HARMONY, "harmChroma", "Sättigungs-Spanne", 0, 1, 0.3f, false, 0, 0.8f),
    new ParamDef(HARMONY, "harmNeutral", "Neutrale Farben", 0, 3, 0, true),

    new ParamDef(IMAGE, "imgCount", "Farben aus Bild", 2, 24, 8, true, 4, 16),
    new ParamDef(IMAGE, "imgAccent", "Akzente", 0, 1, 0.4f, false),

    new ParamDef(DISC, "size", "Durchmesser %", 20, 300, 100, false, 60, 180),
    new ParamDef(DISC, "centerX", "Mitte waagerecht %", -100, 100, 0, false, -50, 50),
    new ParamDef(DISC, "centerY", "Mitte senkrecht %", -100, 100, 0, false, -50, 50),
    new ParamDef(DISC, "core", "Größe innerer Kreis", 0.2f, 6, 1.2f, false, 0.6f, 3),
    new ParamDef(DISC, "turn", "Drehung °", 0, 360, 0, false),
    new ParamDef(DISC, "twist", "Versatz je Ring °", -90, 90, 0, false, -45, 45),
    new ParamDef(DISC, "join", "Felder verbinden", 0, 1, 0, false, 0.1f, 0.5f),
  };

  public static ParamDef def(String key) {
    for (ParamDef d : ALL) if (d.key.equals(key)) return d;
    return null;
  }

  /** The label for the current shape. */
  public static String label(Design d, String key) {
    if (d.rings && key.equals("swCount")) return "Felder je Ring";
    return named(d, def(key).label);
  }

  static String named(Design d, String text) { return d.rings ? text.replace("Balken", "Ringe") : text; }

  /** Why a parameter changes nothing in this design, or null if it does. */
  public static String inactive(Design d, String key) {
    String why = d.rings ? inactiveRing(d, key) : def(key).group.equals(DISC) ? "Wirkt nur mit Form: Ringe" : null;
    if (why == null) why = inactiveAny(d, key);
    return why == null ? null : named(d, why);
  }

  private static String inactiveRing(Design d, String key) {
    switch (key) {
    case "round": return "Ringe haben keine Enden";
    case "core": return d.i("count") > 1 ? null : "Wirkt ab 2 Ringen";
    case "ends":
    case "turn":
    case "twist":
    case "join":
    case "swShare":
    case "swIrregular":
    case "swSoft":
    case "swHard":
      if (d.i("swCount") < 2) return "Wirkt ab 2 Feldern je Ring";
      return key.equals("swShare") || d.f("swShare") > 0 ? null : "Wirkt erst, wenn Anteil Ringe über 0 ist";
    default: return null;
    }
  }

  private static String inactiveAny(Design d, String key) {
    if (def(key).group.equals(HARMONY)) {
      if (d.source != Design.HARMONY) return "Wirkt nur mit Quelle: Harmonie";
      if (d.f("free") >= 1 && d.i("beat") < 2) return "Alle Farben sind frei gewählt";
    }
    if (def(key).group.equals(IMAGE)) {
      if (d.image == null) return "Erst ein Bild laden";
      if (d.source != Design.IMAGE) return "Wirkt nur mit Quelle: Bild";
      if (d.f("free") >= 1 && d.i("beat") < 2) return "Alle Farben sind frei gewählt";
      if (key.equals("imgAccent") && d.i("imgCount") >= d.image.colors.length) return "Alle Farben des Bilds sind schon dabei";
    }
    switch (key) {
    case "baseH":
    case "harmChroma":
      return d.f("baseC") > 0 ? null : "Die Grundfarbe ist grau";
    case "harmSpread":
      if (d.scheme == Harmony.MONOCHROME || d.scheme == Harmony.GOLDEN) return "Wirkt nicht bei " + Harmony.SCHEMES[d.scheme];
      if (d.f("baseC") <= 0) return "Die Grundfarbe ist grau";
      return d.i("harmCount") > Harmony.anchors(d.scheme) ? null
        : "Wirkt ab " + (Harmony.anchors(d.scheme) + 1) + " Farben";
    case "memory":
      return d.order == DAVIS ? null : "Wirkt nur mit Folge: Davis";
    case "beatLoose":
      return d.i("beat") >= 2 ? null : "Wirkt erst mit Leitfarbe ab 2";
    case "groupSize":
      if (d.distribution != 2) return "Wirkt nur mit Breiten: Gruppen";
      return d.f("uneven") > 0 ? null : "Wirkt erst, wenn Ungleichheit über 0 ist";
    case "hand":
      return d.f("wave") > 0 || d.f("jitter") > 0 ? null : "Wirkt erst mit Welligkeit oder Zittern über 0";
    case "waveLen":
      if (d.f("wave") <= 0) return "Wirkt erst, wenn Welligkeit über 0 ist";
      return d.f("hand") > 0 ? null : "Wirkt erst, wenn Handanteil über 0 ist";
    case "wave":
    case "jitter":
      return d.f("hand") > 0 ? null : "Wirkt erst, wenn Handanteil über 0 ist";
    case "ends":
    case "round":
      return d.marginOn || d.rings ? null : "Wirkt nur mit Passepartout";
    case "contrast":
      if (d.f("free") > 0) return null;
      if (d.order == 1) return "Wirkt nicht mit Folge: Der Reihe nach";
      return d.order != 2 || d.f("swShare") > 0 ? null : "Wirkt mit Folge: Verlauf nur bei Farbwechsel";
    case "swSoft":
      if (d.f("swHard") >= 1) return "Wirkt nur, wenn Anteil harte Wechsel unter 1 ist";
      return d.f("swShare") > 0 ? null : "Wirkt erst, wenn Anteil Balken über 0 ist";
    case "swHard":
      if (d.f("swSoft") <= 0) return "Übergang ist 0, alle Wechsel sind schon hart";
      return d.f("swShare") > 0 ? null : "Wirkt erst, wenn Anteil Balken über 0 ist";
    case "swCount":
    case "swIrregular":
      return d.f("swShare") > 0 ? null : "Wirkt erst, wenn Anteil Balken über 0 ist";
    default:
      return null;
    }
  }
}
