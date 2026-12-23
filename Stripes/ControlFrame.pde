// Control window. It never touches the design itself: every event is posted
// to the preview sketch. When uiDirty is set it re-reads the design.

class ControlFrame extends PApplet {
  ControlP5 cp5;
  Stripes app = Stripes.this;
  boolean ready = false, syncing = false;
  final int LEFT_X = 14, RIGHT_X = 400, SWATCH_Y = 616;

  public void settings() { size(770, 860); }

  public void setup() {
    surface.setTitle("Stripes – Steuerung");
    surface.setLocation(10, 10);
    cp5 = new ControlP5(this);
    cp5.setFont(createFont("SansSerif", 12), 12);
    syncing = true;                    // new sliders report their start values
    buildLeft();
    buildRight();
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

  void buildLeft() {
    int y = 12;
    String group = "";
    int g = -1;
    String[] seedOrder = { Params.LAYOUT, Params.LINE, Params.COLOR, Params.SWITCH };
    for (ParamDef p : Params.ALL) {
      if (!p.group.equals(group)) {
        group = p.group;
        y += g < 0 ? 0 : 14;
        g = Arrays.asList(seedOrder).indexOf(group);
        heading(group, LEFT_X, y + 3);
        button("seed" + g, "Würfeln (" + (g + 1) + ")", LEFT_X + 110, y, 80);
        y += 28;
        if (g == 0) {
          button("horizontal", "", LEFT_X, y, 150);
          button("distribution", "", LEFT_X + 156, y, 190);
          y += 28;
        }
        if (g == 2) { button("order", "", LEFT_X, y, 190); y += 28; }
      }
      slider("p_" + p.key, p.label, p.min, p.max, LEFT_X, y, p.isInt);
      y += 21;
    }
    y += 14;
    button("rollAll", "Alles würfeln (X)", LEFT_X, y, 130);
    button("undo", "Rückgängig (Z)", LEFT_X + 136, y, 110);
    button("redo", "Wiederholen (Y)", LEFT_X + 252, y, 110);
  }

  void buildRight() {
    int x = RIGHT_X, y = 12;
    heading("Format", x, y + 3);
    y += 28;
    for (int k = 0; k < FormatPreset.ALL.length; k++) {
      button("format" + k, FormatPreset.ALL[k].name, x + k % 4 * 88, y + k / 4 * 26, 84);
    }
    y += 84;
    slider("width", "Breite mm", 50, FormatPreset.MAX_SIDE_MM, x, y, true);
    slider("height", "Höhe mm", 50, FormatPreset.MAX_SIDE_MM, x, y + 21, true);
    slider("dpi", "dpi", 72, 360, x, y + 42, true);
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
    y += 50;

    heading("Palette", x, y + 3);
    y += 26;
    for (int k = 0; k < app.palettes.size(); k++) {
      button("palette" + k, app.palettes.get(k).name, x + k % 2 * 176, y + k / 2 * 26, 172);
    }

    y = SWATCH_Y;
    heading("Malfarbe", x, y - 24);
    field("paint", "Hex, Enter", x, y + 40);
    button("clearManual", "Gemalte Farben entfernen", x + 176, y + 40, 172);
    cp5.addTextlabel("hint").setText("Farbfeld anklicken, dann Balken in der Vorschau.\nRechtsklick stellt die automatische Farbe wieder her.")
      .setPosition(x - 4, y + 84).setColorValue(0xffaaaaaa);

    y += 136;
    heading("Datei", x, y);
    button("export", "PNG + JSON (E)", x, y + 24, 128);
    button("saveJson", "Nur JSON (S)", x + 134, y + 24, 104);
    button("load", "Laden (L)", x + 244, y + 24, 104);
    button("folder", "Ordner öffnen", x, y + 52, 128);
  }

  void field(String name, String label, int x, int y) {
    cp5.addTextfield(name).setPosition(x, y).setSize(100, 22).setAutoClear(false).setLabel(label)
      .getCaptionLabel().toUpperCase(false);
  }

  boolean typing() {
    return cp5.get(Textfield.class, "paper").isFocus() || cp5.get(Textfield.class, "paint").isFocus();
  }

  void sync() {
    Design d = app.design;
    syncing = true;
    try {
      for (ParamDef p : Params.ALL) val("p_" + p.key, d.f(p.key));
      val("width", d.widthMm);
      val("height", d.heightMm);
      val("dpi", d.dpi);
      val("margin", d.marginMm);
      val("bleed", d.bleedMm);
      label("horizontal", d.horizontal ? "Waagerecht (H)" : "Senkrecht (H)");
      label("distribution", "Breiten: " + Params.DISTRIBUTIONS[d.distribution]);
      label("order", "Folge: " + Params.ORDERS[d.order]);
      label("landscape", d.landscape ? "Querformat" : "Hochformat");
      label("marginOn", "Passepartout: " + (d.marginOn ? "an" : "aus"));
      label("bleedOn", "Beschnitt: " + (d.bleedOn ? "an" : "aus"));
      cp5.get(Textfield.class, "paper").setText(Colors.hexOf(d.paper));
      cp5.get(Textfield.class, "paint").setText(Colors.hexOf(app.paintColor));
      for (int k = 0; k < FormatPreset.ALL.length; k++) mark("format" + k, FormatPreset.ALL[k].name.equals(d.formatName));
      for (int k = 0; k < app.palettes.size(); k++) mark("palette" + k, app.palettes.get(k).name.equals(d.palette.name));
    } finally {
      syncing = false;
    }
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
      app.status = why == null ? "" : Params.def(key).label + ": " + why;
      app.changed();
      return;
    }
    if (n.startsWith("seed")) { app.reroll(tail(n, 4)); return; }
    if (n.startsWith("format")) { d.applyFormat(FormatPreset.ALL[tail(n, 6)]); done(); return; }
    if (n.startsWith("palette")) { d.palette = app.palettes.get(tail(n, 7)).copy(); done(); return; }
    switch (n) {
    case "horizontal": d.horizontal = !d.horizontal; done(); break;
    case "distribution": d.distribution = (d.distribution + 1) % Params.DISTRIBUTIONS.length; done(); break;
    case "order": d.order = (d.order + 1) % Params.ORDERS.length; done(); break;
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
    case "folder": app.openFolder(); break;
    default: break;
    }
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
    ArrayList<Integer> cols = app.design.palette.cols;
    float w = 348f / cols.size();
    noStroke();
    for (int k = 0; k < cols.size(); k++) {
      fill(0xFF000000 | cols.get(k));
      rect(RIGHT_X + k * w, SWATCH_Y, w, 28);
    }
    fill(0xFF000000 | app.paintColor);
    rect(RIGHT_X + 110, SWATCH_Y + 40, 50, 22);
    fill(200);
    textSize(12);
    text(app.status, LEFT_X, height - 14);
  }

  public void mousePressed() {
    if (mouseY < SWATCH_Y || mouseY >= SWATCH_Y + 28 || mouseX < RIGHT_X || mouseX >= RIGHT_X + 348) return;
    ArrayList<Integer> cols = app.design.palette.cols;
    final int c = cols.get(min(cols.size() - 1, (int) ((mouseX - RIGHT_X) * cols.size() / 348f)));
    app.post(() -> { app.paintColor = c; app.uiDirty = true; });
  }

  public void keyPressed() {
    final char k = Character.toLowerCase(key);
    if (key == ESC) key = 0;
    if (!typing()) app.post(() -> app.handleKey(k));
  }

}
