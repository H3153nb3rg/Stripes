package stripes.core;

import wavegen.core.ParamDef;

/**
 * All numeric parameters of a design. This one list drives the sliders, the
 * JSON fields and the dice, so a new parameter is declared once. All lengths
 * are millimetres.
 */
public final class Params {
  private Params() { }

  public static final String LAYOUT = "Aufteilung", LINE = "Linie", COLOR = "Farbe", SWITCH = "Farbwechsel";

  public static final String[] DISTRIBUTIONS = { "Zufällig", "Schmal nach breit", "Gruppen" };
  public static final String[] ORDERS = { "Zufällig", "Der Reihe nach", "Verlauf" };

  public static final ParamDef[] ALL = {
    new ParamDef(LAYOUT, "count", "Anzahl Balken", 2, 400, 60, true, 12, 180),
    new ParamDef(LAYOUT, "uneven", "Ungleichheit", 0, 1, 0, false),
    new ParamDef(LAYOUT, "groupSize", "Gruppengröße", 2, 12, 4, true),
    new ParamDef(LAYOUT, "gap", "Lücke mm", 0, 10, 0, false, 0, 1.5f),

    new ParamDef(LINE, "hand", "Handanteil", 0, 1, 0, false),
    new ParamDef(LINE, "wave", "Welligkeit mm", 0, 6, 1, false, 0.2f, 2.5f),
    new ParamDef(LINE, "waveLen", "Wellenlänge mm", 10, 300, 90, false, 30, 200),
    new ParamDef(LINE, "jitter", "Zittern mm", 0, 1.5f, 0.2f, false, 0, 0.5f),
    new ParamDef(LINE, "ends", "Unruhige Enden mm", 0, 10, 1, false, 0, 3),
    new ParamDef(LINE, "round", "Runde Enden", 0, 1, 0.6f, false),

    new ParamDef(COLOR, "contrast", "Mindestkontrast", 0, 0.5f, 0.12f, false, 0, 0.3f),
    new ParamDef(COLOR, "scatter", "Farbstreuung", 0, 1, 0, false, 0, 0.5f),

    new ParamDef(SWITCH, "swShare", "Anteil Balken", 0, 1, 0, false),
    new ParamDef(SWITCH, "swCount", "Wechsel je Balken", 1, 12, 3, true, 1, 8),
    new ParamDef(SWITCH, "swIrregular", "Unregelmäßigkeit", 0, 1, 0.8f, false),
    new ParamDef(SWITCH, "swSoft", "Übergang weich mm", 0, 80, 12, false, 0, 40),
    new ParamDef(SWITCH, "swHard", "Anteil harte Wechsel", 0, 1, 0, false),
  };

  public static ParamDef def(String key) {
    for (ParamDef d : ALL) if (d.key.equals(key)) return d;
    return null;
  }
}
