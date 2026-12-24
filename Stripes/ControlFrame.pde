// Control window. It never touches the design itself: every event is posted
// to the preview sketch. When uiDirty is set it re-reads the design.

class ControlFrame extends PApplet {
  ControlP5 cp5;
  Stripes app = Stripes.this;
  boolean ready = false, syncing = false;
  final int A = 14, B = 390, C = 766, COL_W = 348;
  final int WHEEL = 240, WHEEL_Y = 540;  // colour wheel, column A
  final int DISC_Y = 474, SMALL = 158;   // with rings the wheel shrinks to make room for their sliders
  final int MANY_RINGS = 60;             // end of the slider, files may hold more
  int wheelD = WHEEL, wheelY = WHEEL_Y;
  int swatchY;                           // palette strip, column B
  int thumbY;                            // loaded picture, column B
  volatile boolean shift;                // Shift held at the last mouse press
  final int LOCK_X = 332;                // small locks, right end of a column
  LinkedHashMap<String, int[]> lockAt = new LinkedHashMap<String, int[]>();   // value or "g_" + group -> x, y
  PImage wheel;
  float wheelL = -1;
  boolean onWheel = false;

  public void settings() { size(1130, 860); }

  public void setup() {
    surface.setTitle("Stripes – Steuerung");
    surface.setLocation(10, 10);
    cp5 = new ControlP5(this);
    cp5.setFont(createFont("SansSerif", 12), 12);
    syncing = true;                    // new sliders report their start values
    buildA();
    buildB();
    buildC();
    syncing = false;
    cp5.addListener(new ControlListener() {
      public void controlEvent(ControlEvent e) { onEvent(e); }
    });
    ready = true;
  }

  void slider(String name, String label, float min, float max, int x, int y, boolean whole) {
    Slider s = cp5.addSlider(name).setPosition(x, y).setSize(190, 16).setRange(min, max).setLabel(label);
    s.setDecimalPrecision(whole ? 0 : 2);
    s.getCaptionLabel().toUpperCase(false);
  }

  void button(String name, String label, int x, int y, int w) {
    cp5.addButton(name).setPosition(x, y).setSize(w, 22).setLabel(label).getCaptionLabel().toUpperCase(false);
  }

  void heading(String text, int x, int y) {
    cp5.addTextlabel("h_" + text).setText(text.toUpperCase()).setPosition(x - 4, y).setColorValue(0xffffd27a);
  }

  int sliders(String group, int x, int y) {
    for (ParamDef p : Params.ALL) {
      if (!p.group.equals(group)) continue;
      slider("p_" + p.key, p.label, p.min, p.max, x, y, p.isInt);
      lock(p.key, x + LOCK_X, y);
      y += 21;
    }
    return y;
  }

  void lock(String name, int x, int y) { lockAt.put(name, new int[] { x, y }); }

  int group(String name, String dice, String key, int x, int y) {
    heading(name, x, y + 3);
    lock("g_" + name, x + LOCK_X, y + 3);
    button(dice, "Würfeln (" + key + ")", x + 110, y, 80);
    return y + 28;
  }

  void buildA() {
    int y = group(Params.LAYOUT, "seed0", "1", A, 12);
    button("shape", "", A + 196, 12, 128);
    button("horizontal", "", A, y, 150);
    button("distribution", "", A + 156, y, 168);
    lock("distribution", A + LOCK_X, y + 3);
    y = sliders(Params.LAYOUT, A, y + 28) + 12;
    y = sliders(Params.LINE, A, group(Params.LINE, "seed1", "2", A, y)) + 12;
    y = sliders(Params.SWITCH, A, group(Params.SWITCH, "seed3", "4", A, y));
    cp5.addTextlabel("diceHint").setText("Umschalt + Würfeln: Regler bleiben,\nnur eine neue Variante.\nSchloss zu: bleibt beim Würfeln.")
      .setPosition(A - 4, y + 2).setColorValue(0xffaaaaaa);
    group(Params.DISC, "seedDisc", "1", A, DISC_Y);
    sliders(Params.DISC, A, DISC_Y + 28);
    heading("Farbrad", A, WHEEL_Y - 24);
    cp5.addTextlabel("wheelHint").setText("Klicken oder\nziehen wählt die\nGrundfarbe.\n\nPunkte zeigen\ndie Farben im\nBild.")
      .setPosition(A + WHEEL + 14, WHEEL_Y + 10).setColorValue(0xffaaaaaa);
  }

  void buildB() {
    int y = group(Params.COLOR, "seed2", "3", B, 12);
    button("order", "", B, y, 190);
    lock("order", B + LOCK_X, y + 3);
    y = sliders(Params.COLOR, B, y + 28) + 14;
    heading("Farben im Bild", B, y + 3);
    button("source", "", B + 110, y, 238);
    swatchY = y + 30;
    y = swatchY + 44;
    y = group(Params.HARMONY, "harmony", "G", B, y);
    lock("scheme", B + 204, y - 25);
    for (int k = 0; k < Harmony.SCHEMES.length; k++) {
      button("scheme" + k, Harmony.SCHEMES[k], B + k % 2 * 176, y + k / 2 * 26, 172);
    }
    y += 110;
    field("base", "Grundfarbe (Hex, Enter)", B, y);
    button("baseFromPaint", "Malfarbe übernehmen", B + 176, y, 172);
    y = sliders(Params.HARMONY, B, y + 48) + 12;
    heading("Bild", B, y + 3);
    lock("g_" + Params.IMAGE, B + LOCK_X, y + 3);
    button("loadImage", "Bild laden (I)", B + 90, y, 100);
    thumbY = sliders(Params.IMAGE, B, y + 28) + 4;
  }

  void buildC() {
    int x = C, y = 12;
    heading("Format", x, y + 3);
    y += 28;
    for (int k = 0; k < FormatPreset.ALL.length; k++) {
      button("format" + k, FormatPreset.ALL[k].name, x + k % 4 * 88, y + k / 4 * 26, 84);
    }
    y += 84;
    slider("width", "Breite mm", 50, FormatPreset.MAX_SIDE_MM, x, y, true);
    slider("height", "Höhe mm", 50, FormatPreset.MAX_SIDE_MM, x, y + 21, true);
    slider("dpi", "dpi (nur Export)", 72, 360, x, y + 42, true);
    y += 68;
    button("landscape", "", x, y, 150);
    y += 36;
    button("marginOn", "", x, y, 150);
    slider("margin", "Breite mm", 0, 100, x, y + 28, false);
    y += 56;
    button("bleedOn", "", x, y, 150);
    slider("bleed", "Breite mm", 0, 10, x, y + 28, false);
    y += 56;
    field("paper", "Papierfarbe (Hex, Enter)", x, y);
    y += 54;

    heading("Feste Paletten", x, y + 3);
    y += 26;
    for (int k = 0; k < app.palettes.size(); k++) {
      button("palette" + k, app.palettes.get(k).name, x + k % 2 * 176, y + k / 2 * 26, 172);
    }
    y += (app.palettes.size() + 1) / 2 * 26 + 12;

    heading("Malfarbe", x, y);
    y += 24;
    field("paint", "Hex, Enter", x, y);
    button("clearManual", "Gemalte Farben entfernen", x + 176, y, 172);
    cp5.addTextlabel("hint").setText("In „Farben im Bild“ eine Farbe anklicken, dann einen Balken.\nRechtsklick stellt die automatische Farbe wieder her.")
      .setPosition(x - 4, y + 44).setColorValue(0xffaaaaaa);

    y += 90;
    heading("Datei", x, y);
    button("export", "PNG + JSON (E)", x, y + 24, 128);
    button("saveJson", "Nur JSON (S)", x + 134, y + 24, 104);
    button("load", "Laden (L)", x + 244, y + 24, 104);
    button("folder", "Ordner öffnen", x, y + 52, 128);
    button("testPage", "Farbtestseite (T)", x + 134, y + 52, 214);
    y += 92;
    button("rollAll", "Alles würfeln (X)", x, y, 128);
    button("undo", "Rückgängig (Z)", x + 134, y, 104);
    button("redo", "Wiederholen (Y)", x + 244, y, 104);

    y += 34;
    heading("Serie", x, y + 3);
    button("series", "", x + 134, y, 214);
    button("seriesMode", "", x, y + 26, 172);
    button("seriesOut", "", x + 176, y + 26, 172);
    slider("seriesCount", "Anzahl Bilder", 2, 200, x, y + 52, true);
  }

  void field(String name, String label, int x, int y) {
    cp5.addTextfield(name).setPosition(x, y).setSize(100, 22).setAutoClear(false).setLabel(label)
      .getCaptionLabel().toUpperCase(false);
  }

  boolean typing() {
    for (String n : new String[] { "paper", "paint", "base" }) if (cp5.get(Textfield.class, n).isFocus()) return true;
    return false;
  }

  void sync() {
    Design d = app.design;
    syncing = true;
    try {
      for (ParamDef p : Params.ALL) {
        if (p.key.equals("count")) {           // fine steps for the few rings of a disc
          cp5.get(Slider.class, "p_count").setRange(p.min, d.rings ? max(MANY_RINGS, d.f("count")) : p.max);
        }
        val("p_" + p.key, d.f(p.key));
        cp5.get(Slider.class, "p_" + p.key).setLabel(Params.label(d, p.key));
      }
      layoutShape(d.rings);
      label("shape", d.rings ? "Form: Ringe (R)" : "Form: Balken (R)");
      val("width", d.widthMm);
      val("height", d.heightMm);
      val("dpi", d.dpi);
      val("margin", d.marginMm);
      val("bleed", d.bleedMm);
      val("seriesCount", app.seriesCount);
      label("series", app.seriesRunning ? "Serie abbrechen" : "Serie starten");
      label("seriesMode", app.seriesSeedsOnly ? "Neu: nur Varianten" : "Neu: alles würfeln");
      label("seriesOut", app.seriesOverviewOnly ? "Nur Übersicht + JSON" : "PNG + JSON + Übersicht");
      label("horizontal", d.rings ? "nur bei Balken" : d.horizontal ? "Waagerecht (H)" : "Senkrecht (H)");
      label("distribution", "Breiten: " + Params.DISTRIBUTIONS[d.distribution]);
      label("order", "Folge: " + Params.ORDERS[d.order]);
      label("source", "Quelle: " + Design.SOURCES[d.source]);
      cp5.get(Textfield.class, "base").setText(Colors.hexOf(Harmony.base(d)));
      for (int k = 0; k < Harmony.SCHEMES.length; k++) mark("scheme" + k, d.source == Design.HARMONY && k == d.scheme);
      label("landscape", d.landscape ? "Querformat" : "Hochformat");
      label("marginOn", "Passepartout: " + (d.marginOn ? "an" : "aus"));
      label("bleedOn", "Beschnitt: " + (d.bleedOn ? "an" : "aus"));
      cp5.get(Textfield.class, "paper").setText(Colors.hexOf(d.paper));
      cp5.get(Textfield.class, "paint").setText(Colors.hexOf(app.paintColor));
      for (int k = 0; k < FormatPreset.ALL.length; k++) mark("format" + k, FormatPreset.ALL[k].name.equals(d.formatName));
      for (int k = 0; k < app.palettes.size(); k++) mark("palette" + k, d.source == Design.FIXED && app.palettes.get(k).name.equals(d.palette.name));
    } finally {
      syncing = false;
    }
  }

  void layoutShape(boolean rings) {
    wheelD = rings ? SMALL : WHEEL;
    wheelY = rings ? height - 32 - SMALL : WHEEL_Y;
    cp5.getController("diceHint").setVisible(!rings);
    cp5.getController("h_Farbrad").setPosition(A - 4 + (rings ? SMALL + 18 : 0), rings ? wheelY : wheelY - 24);
    cp5.getController("wheelHint").setPosition(A + wheelD + 14, wheelY + (rings ? 24 : 10));
    cp5.getController("h_" + Params.DISC).setVisible(rings);
    cp5.getController("seedDisc").setVisible(rings);
    for (ParamDef p : Params.ALL) if (p.group.equals(Params.DISC)) cp5.getController("p_" + p.key).setVisible(rings);
  }

  // false for the locks of hidden sliders
  boolean lockShown(String n) {
    if (app.design.rings) return true;
    return n.startsWith("g_") ? !n.equals("g_" + Params.DISC) : Params.def(n) == null || !Params.def(n).group.equals(Params.DISC);
  }

  // sliders that change nothing in the current design are grey
  void showInactive() {
    Design d = app.design;
    for (ParamDef p : Params.ALL) grey("p_" + p.key, Params.inactive(d, p.key) != null);
    grey("margin", !d.marginOn);
    grey("bleed", !d.bleedOn);
  }

  void grey(String name, boolean off) {
    Slider s = cp5.get(Slider.class, name);
    s.setColorForeground(off ? 0xff555555 : 0xff0074d9).setColorBackground(off ? 0xff2c2c2c : 0xff002d5a);
    s.getCaptionLabel().setColor(off ? 0xff777777 : 0xffffffff);
  }

  void val(String name, float v) { cp5.get(Slider.class, name).setValue(v); }
  void label(String name, String s) { cp5.get(Button.class, name).setLabel(s); }
  void mark(String name, boolean on) { cp5.get(Button.class, name).setColorBackground(on ? 0xff2f7fc1 : 0xff02344d); }

  void onEvent(ControlEvent e) {
    if (!ready || syncing || !e.isController()) return;
    final String n = e.getName();
    final float v = e.getValue();
    final String s = e.getController() instanceof Textfield ? e.getStringValue() : "";
    app.post(() -> handle(n, v, s));
  }

  // runs on the preview thread
  void handle(String n, float v, String s) {
    Design d = app.design;
    if (n.startsWith("p_")) {
      String key = n.substring(2), why = Params.inactive(d, key);
      d.set(key, v);
      app.status = why == null ? "" : Params.label(d, key) + ": " + why;
      if (key.startsWith("base")) app.uiDirty = true;   // hex field
      app.changed();
      return;
    }
    if (n.equals("seedDisc")) { app.reroll(Design.SEED_LAYOUT, shift); return; }
    if (n.startsWith("seed")) { app.reroll(tail(n, 4), shift); return; }
    if (n.startsWith("format")) { d.applyFormat(FormatPreset.ALL[tail(n, 6)]); done(); return; }
    if (n.startsWith("palette")) { d.palette = app.palettes.get(tail(n, 7)).copy(); d.source = Design.FIXED; done(); return; }
    if (n.startsWith("scheme")) { d.scheme = tail(n, 6); d.source = Design.HARMONY; done(); return; }
    switch (n) {
    case "shape": app.switchShape(); break;
    case "horizontal": app.handleKey('h'); break;
    case "distribution": d.distribution = (d.distribution + 1) % Params.DISTRIBUTIONS.length; done(); break;
    case "order": d.order = (d.order + 1) % Params.ORDERS.length; done(); break;
    case "source": d.source = (d.source + 1) % (d.image == null ? 2 : 3); done(); break;
    case "loadImage": app.handleKey('i'); break;
    case "harmony": app.rollHarmony(); break;
    case "base": { Integer c = hex(s); if (c != null) setBase(c); break; }
    case "baseFromPaint": setBase(app.paintColor); break;
    case "landscape": d.landscape = !d.landscape; done(); break;
    case "marginOn": d.marginOn = !d.marginOn; done(); break;
    case "bleedOn": d.bleedOn = !d.bleedOn; done(); break;
    case "width": d.formatName = "Eigenes"; d.widthMm = Math.round(v); done(); break;
    case "height": d.formatName = "Eigenes"; d.heightMm = Math.round(v); done(); break;
    case "dpi": d.dpi = Math.round(v); app.changed(); break;
    case "margin": d.marginMm = v; app.status = d.marginOn ? "" : "Passepartout ist aus"; app.changed(); break;
    case "bleed": d.bleedMm = v; app.status = d.bleedOn ? "" : "Beschnitt ist aus"; app.changed(); break;
    case "paper": { Integer c = hex(s); if (c != null) { d.paper = c; done(); } break; }
    case "paint": { Integer c = hex(s); if (c != null) { app.paintColor = c; app.uiDirty = true; } break; }
    case "clearManual": d.manual.clear(); done(); break;
    case "rollAll": app.rollAll(); break;
    case "undo": app.undo(); break;
    case "redo": app.redo(); break;
    case "export": app.exportPng(); break;
    case "saveJson": app.saveJson(); break;
    case "load": app.handleKey('l'); break;
    case "testPage": app.exportTestPage(); break;
    case "series": app.startSeries(); break;
    case "seriesMode": app.seriesSeedsOnly = !app.seriesSeedsOnly; app.uiDirty = true; break;
    case "seriesOut": app.seriesOverviewOnly = !app.seriesOverviewOnly; app.uiDirty = true; break;
    case "seriesCount": app.seriesCount = Math.round(v); break;
    case "folder": app.openFolder(); break;
    default: break;
    }
  }

  void setBase(int rgb) {
    Harmony.setBase(app.design, rgb);
    app.design.source = Design.HARMONY;
    app.status = app.design.f("baseC") > 0 ? "Grundfarbe " + Colors.hexOf(rgb) : "Graue Grundfarbe: alle Harmonien werden grau";
    done();
  }

  int tail(String n, int from) { return Integer.parseInt(n.substring(from)); }

  void done() { app.uiDirty = true; app.changed(); }

  Integer hex(String s) {
    Integer c = Colors.parseHex(s);
    if (c == null) { app.status = "Farbe bitte als Hex eingeben, z. B. #D7263D"; app.uiDirty = true; }
    return c;
  }

  public void draw() {
    background(32);
    if (app.uiDirty) { app.uiDirty = false; sync(); }
    showInactive();
    ArrayList<Integer> cols = app.design.colors().cols;
    float w = COL_W / (float) cols.size();
    noStroke();
    for (int k = 0; k < cols.size(); k++) {
      fill(0xFF000000 | cols.get(k));
      rect(B + k * w, swatchY, w, 32);
    }
    fill(0xFF000000 | app.paintColor);
    rect(C + 110, cp5.get(Textfield.class, "paint").getPosition()[1], 50, 22);
    drawWheel(app.design, cols);
    drawThumb(app.design);
    for (String n : lockAt.keySet()) if (lockShown(n)) drawLock(lockAt.get(n), locked(n), n.startsWith("g_"));
    fill(170);
    textSize(12);
    text("Regel", lockAt.get("scheme")[0] + 18, lockAt.get("scheme")[1] + 12);
    fill(200);
    textSize(12);
    text(app.status, A, height - 14);
  }

  boolean locked(String n) { return n.startsWith("g_") ? app.locks.hasGroup(n.substring(2)) : app.locks.has(n); }

  // 14 x 16 pixels at p; groups in the heading colour
  void drawLock(int[] p, boolean shut, boolean group) {
    boolean over = overLock(p);
    int c = shut ? 0xffffb000 : over ? 0xffffffff : group ? 0xff9a8458 : 0xff666666;
    noFill();
    stroke(c);
    strokeWeight(1.6);
    float x = p[0] + 7, y = p[1] + 7;
    arc(x, y - 1 - (shut ? 0 : 1), 7, 9, PI, shut ? TWO_PI : PI + 2.3);
    if (shut) fill(c);
    rect(x - 5, y, 10, 7, 1);
    strokeWeight(1);
    noStroke();
  }

  boolean overLock(int[] p) { return mouseX >= p[0] - 3 && mouseX < p[0] + 17 && mouseY >= p[1] - 2 && mouseY < p[1] + 18; }

  void drawThumb(Design d) {
    if (d.image == null) return;
    PImage t = app.thumb;
    boolean shown = t != null && d.image.name.equals(app.thumbName);
    if (shown) image(t, B, thumbY);
    fill(170);
    textSize(12);
    String name = d.image.name.length() > 28 ? d.image.name.substring(0, 26) + "…" : d.image.name;
    text(name + (shown ? "\nKlick ins Bild nimmt die\nFarbe als Malfarbe." : ""), shown ? B + t.width + 10 : B, thumbY + 14);
  }

  // All hues at the lightness of the base colour: grey in the middle, the
  // strongest colour a screen can show at the rim.
  void drawWheel(Design d, ArrayList<Integer> cols) {
    float r = wheelD / 2f, cx = A + r, cy = wheelY + r;
    float l = wheelLight(d);
    if (wheel == null || l != wheelL || wheel.width != wheelD) {
      wheelL = l;
      float[] rim = new float[361];
      for (int k = 0; k <= 360; k++) rim[k] = (float) Harmony.maxChroma(l, k);
      wheel = createImage(wheelD, wheelD, ARGB);
      for (int k = 0; k < wheel.pixels.length; k++) {
        float a = (k % wheelD + 0.5f - r) / r, b = (r - k / wheelD - 0.5f) / r, dist = sqrt(a * a + b * b);
        float hue = (degrees(atan2(b, a)) + 360) % 360, chroma = dist * lerp(rim[(int) hue], rim[(int) hue + 1], hue % 1);
        int alpha = (int) (255 * constrain((1 - dist) * r, 0, 1));
        wheel.pixels[k] = alpha << 24 | Colors.fromOklab(new double[] { l, chroma * cos(radians(hue)), chroma * sin(radians(hue)) });
      }
      wheel.updatePixels();
    }
    image(wheel, A, wheelY);
    if (d.source != Design.HARMONY) {
      fill(32, 170);
      circle(cx, cy, wheelD + 2);
    }
    for (int k = cols.size() - 1; k >= 0; k--) {
      double[] lab = Colors.toOklab(cols.get(k));
      float hue = atan2((float) lab[2], (float) lab[1]), chroma = dist(0, 0, (float) lab[1], (float) lab[2]);
      float out = r * min(1, chroma / max(0.001, (float) Harmony.maxChroma(lab[0], degrees(hue))));
      if (chroma < 0.002) out = 0;
      boolean base = d.source == Design.HARMONY && k == 0;
      stroke(base ? 255 : 0);
      strokeWeight(base ? 3 : 1);
      fill(0xFF000000 | cols.get(k));
      circle(cx + out * cos(hue), cy - out * sin(hue), base ? 18 : 11);
    }
    strokeWeight(1);
    noStroke();
  }

  // very dark and very light wheels would be unreadable
  float wheelLight(Design d) { return constrain(round(d.f("baseL") * 50) / 50f, 0.3, 0.9); }

  void pickOnWheel() {
    float r = wheelD / 2f, a = (mouseX - A - r) / r, b = -(mouseY - wheelY - r) / r;
    final float hue = (degrees(atan2(b, a)) + 360) % 360, part = min(1, sqrt(a * a + b * b));
    app.post(() -> {
      Design d = app.design;
      d.set("baseH", hue);
      d.set("baseC", part * Harmony.maxChroma(d.f("baseL"), hue));
      d.source = Design.HARMONY;
      app.status = "Grundfarbe " + Colors.hexOf(Harmony.base(d));
      done();
    });
  }

  public void mousePressed() {
    for (final String n : lockAt.keySet()) {
      if (!lockShown(n) || !overLock(lockAt.get(n))) continue;
      app.post(() -> {
        if (n.startsWith("g_")) app.locks.toggleGroup(n.substring(2)); else app.locks.toggle(n);
        app.status = locked(n) ? "Gesperrt: bleibt beim Würfeln" : "Entsperrt";
      });
      return;
    }
    onWheel = dist(mouseX, mouseY, A + wheelD / 2f, wheelY + wheelD / 2f) <= wheelD / 2f;
    if (onWheel) { pickOnWheel(); return; }
    PImage t = app.thumb;
    if (t != null && app.design.image != null && app.design.image.name.equals(app.thumbName)
      && mouseX >= B && mouseX < B + t.width && mouseY >= thumbY && mouseY < thumbY + t.height) {
      final int p = t.pixels[(mouseY - thumbY) * t.width + mouseX - B] & 0xFFFFFF;
      app.post(() -> { app.paintColor = p; app.status = "Malfarbe " + Colors.hexOf(p); app.uiDirty = true; });
      return;
    }
    if (mouseY < swatchY || mouseY >= swatchY + 32 || mouseX < B || mouseX >= B + COL_W) return;
    ArrayList<Integer> cols = app.design.colors().cols;
    final int c = cols.get(min(cols.size() - 1, (int) ((mouseX - B) * cols.size() / (float) COL_W)));
    app.post(() -> { app.paintColor = c; app.uiDirty = true; });
  }

  public void mouseDragged() { if (onWheel) pickOnWheel(); }

  public void mousePressed(MouseEvent e) {
    shift = e.isShiftDown();
    super.mousePressed(e);               // calls mousePressed()
  }

  public void keyPressed(KeyEvent e) {
    final char k = Character.toLowerCase(key);
    final int shifted = e.isShiftDown() ? e.getKeyCode() : 0;
    if (key == ESC) key = 0;
    if (!typing()) app.post(() -> app.handleKey(k, shifted));
  }

}
