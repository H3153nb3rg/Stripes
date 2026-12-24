// Stripes – pictures made only of coloured bars, after Gene Davis, or of
// concentric rings, after Robert Delaunay.
//
// Preview window: this sketch. Second window: controls (ControlP5).
// Layout, colours and PNG writing are in ../stripecore (pure Java);
// code/stripecore.jar is its build.
//
// Keys:   1 2 3 4  roll layout / line / colour / colour change;
//                  with Shift the sliders stay and only the random picture is new
//         G  new harmony (base colour, rule and variation)
//         I  load a picture and take its colours
//         X  roll everything      H  vertical / horizontal
//         R  bars / rings
//         E  export PNG + JSON    S  save JSON    L  load JSON or PNG
//         T  colour test page for the printer
//         Z / Y  undo / redo
// Mouse:  left = paint a bar or ring field with the chosen colour, right = automatic colour
//
// Without windows, e.g. to print a saved file again:
//   Processing cli --sketch=Stripes --run --batch in.json [outDir]

import controlP5.*;
import java.util.*;
import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.ConcurrentLinkedQueue;
import stripes.core.*;
import wavegen.core.Palette;
import wavegen.core.PaletteGenerator;
import wavegen.core.ParamDef;
import wavegen.core.FormatPreset;
import wavegen.core.Colors;

Design design = new Design();
Bar[] bars;
ArrayList<Palette> palettes = new ArrayList<Palette>();
History history = new History();
final Locks locks = new Locks();       // only used on this thread; the control window just reads it
ControlFrame ui;
ConcurrentLinkedQueue<Runnable> tasks = new ConcurrentLinkedQueue<Runnable>();

int paintColor = 0xD7263D;
boolean dirty = true;
volatile boolean uiDirty = true;       // control window must re-read the design
volatile String status = "";
volatile boolean exporting = false;
long changeMs = 0;
boolean batchMode = false;

PImage preview;
float prevX, prevY;
double prevScale = 1;                  // pixels per mm
int lastW, lastH;

void settings() {
  batchMode = args != null && args.length > 1 && args[0].equals("--batch");
  if (batchMode) size(100, 100);
  else size(760, 900);
}

void setup() {
  if (batchMode) {
    int code = 0;
    try {
      File out = args.length > 2 ? new File(args[2]) : exportDir();
      out.mkdirs();
      println("Fertig: " + writeExport(loadDesign(new File(args[1])), out).getAbsolutePath());
    } catch (Throwable t) {
      println("Fehlgeschlagen: " + t);
      code = 1;
    }
    System.exit(code);
  }
  surface.setTitle("Stripes – Vorschau");
  surface.setResizable(true);
  surface.setLocation(max(10, min(1150, displayWidth - width - 10)), 10);
  loadPalettes();
  if (!palettes.isEmpty()) design.palette = palettes.get(0).copy();
  design.source = Design.HARMONY;
  history.push(design);
  ui = new ControlFrame();
  PApplet.runSketch(new String[] { "Stripes Steuerung" }, ui);
}

void draw() {
  Runnable r;
  while ((r = tasks.poll()) != null) {
    try { r.run(); } catch (Exception e) { status = "Fehler: " + e.getMessage(); e.printStackTrace(); }
  }
  if (width != lastW || height != lastH) { dirty = true; lastW = width; lastH = height; }
  if (dirty) { dirty = false; renderPreview(); }
  background(58);
  image(preview, prevX, prevY);
  drawTrim();
  fill(220);
  textSize(13);
  textAlign(LEFT, BASELINE);
  text(design.formatName + "  " + round(design.pageW()) + " × " + round(design.pageH()) + " mm"
    + (design.bleedOn ? " + " + nf(design.bleedMm, 0, 1) + " mm Beschnitt" : "")
    + "   " + design.pxW() + " × " + design.pxH() + " px bei " + design.dpi + " dpi", 20, height - 30);
  text(status, 20, height - 11);
  history.tick();
}

void renderPreview() {
  int availW = max(50, width - 40), availH = max(50, height - 80);
  prevScale = Math.min(availW / (double) design.fullW(), availH / (double) design.fullH());
  int w = Math.max(1, (int) Math.round(design.fullW() * prevScale));
  int h = Math.max(1, (int) Math.round(design.fullH() * prevScale));
  prevScale = w / (double) design.fullW();
  bars = StripeBuilder.build(design);
  if (preview == null || preview.width != w || preview.height != h) preview = createImage(w, h, RGB);
  int[] px = new Painter(design, bars, w, h, h).render(0, h);
  preview.loadPixels();
  for (int k = 0; k < px.length; k++) preview.pixels[k] = 0xFF000000 | px[k];
  preview.updatePixels();
  prevX = (width - w) / 2;
  prevY = 20 + (availH - h) / 2;
}

// thin line where the paper will be cut
void drawTrim() {
  if (!design.bleedOn) return;
  float b = (float) (design.bleed() * prevScale);
  noFill();
  stroke(255, 40, 80);
  rect(prevX + b, prevY + b, preview.width - 2 * b, preview.height - 2 * b);
  noStroke();
}

// ---------- changes, always on this thread ----------

void post(Runnable r) { tasks.add(r); }

void changed() {
  dirty = true;
  changeMs = millis();
}

void replaceDesign(Design d) {
  design = d;
  dirty = true;
  uiDirty = true;
}

// keepSliders: same settings, another random picture
void reroll(int group, boolean keepSliders) {
  String name = Design.SEED_NAMES[group];
  if (locks.hasGroup(name)) { status = name + " ist gesperrt"; return; }
  history.settle();
  if (keepSliders) design.newSeed(group, new Random());
  else design.randomizeGroup(group, new Random(), locks);
  String idle = design.seedIdle(group);
  if (keepSliders) status = name + (idle == null ? ": neue Variante, Regler bleiben" : ": keine Variante möglich, " + idle);
  else status = name + " neu gewürfelt" + (idle == null || group == Design.SEED_LAYOUT ? "" : ", aber nicht sichtbar: " + idle);
  uiDirty = true;
  changed();
}

void rollHarmony() {
  if (locks.hasGroup(Params.HARMONY)) { status = "Harmonie ist gesperrt"; return; }
  history.settle();
  design.randomizeHarmony(new Random(), locks);
  status = "Neue Harmonie: " + Harmony.SCHEMES[design.scheme] + " zu " + Colors.hexOf(Harmony.base(design));
  uiDirty = true;
  changed();
}

void rollAll() {
  history.settle();
  design.randomize(new Random(), locks);
  status = "Alles neu gewürfelt" + (locks.isEmpty() ? "" : ", Gesperrtes bleibt");
  uiDirty = true;
  changed();
}

void switchShape() {
  history.settle();
  design.switchShape();
  status = design.rings ? "Form: Ringe" : "Form: Balken";
  uiDirty = true;
  changed();
}

void undo() { Design d = history.undo(); if (d != null) { replaceDesign(d); status = "Rückgängig"; } }
void redo() { Design d = history.redo(); if (d != null) { replaceDesign(d); status = "Wiederholt"; } }

void mousePressed() {
  if (bars == null || preview == null) return;
  double x = (mouseX - prevX) / prevScale - design.bleed(), y = (mouseY - prevY) / prevScale - design.bleed();
  int[] hit = StripeBuilder.hit(design, bars, x, y);
  if (hit == null) return;
  String key = Design.key(hit[0], hit[1]), part = (design.rings ? "Ring " : "Balken ") + (hit[0] + 1);
  history.settle();
  if (mouseButton == RIGHT) {
    if (design.manual.remove(key) == null) return;
    status = part + ": automatische Farbe";
  } else {
    design.manual.put(key, paintColor);
    status = part + ": " + Colors.hexOf(paintColor);
  }
  changed();
}

void keyPressed(KeyEvent e) {
  char k = Character.toLowerCase(key);
  if (key == ESC) key = 0;             // ESC must not close the program
  handleKey(k, e.isShiftDown() ? e.getKeyCode() : 0);
}

// shifted: key code if Shift is down. Shift + 1 is a different character on every keyboard.
void handleKey(char k, int shifted) {
  if (shifted >= '1' && shifted <= '4') reroll(shifted - '1', true);
  else handleKey(k);
}

void handleKey(char k) {
  if (k >= '1' && k <= '4') reroll(k - '1', false);
  else if (k == 'g') rollHarmony();
  else if (k == 'i') selectInput("Bild für die Palette wählen (JPG, PNG, GIF, BMP)", "imageSelected");
  else if (k == 'x') rollAll();
  else if (k == 'r') switchShape();
  else if (k == 'h' && design.rings) status = "Senkrecht und waagerecht gibt es nur bei Balken";
  else if (k == 'h') { design.horizontal = !design.horizontal; uiDirty = true; changed(); }
  else if (k == 'e') exportPng();
  else if (k == 't') exportTestPage();
  else if (k == 's') saveJson();
  else if (k == 'l') selectInput("JSON oder PNG laden", "fileSelected", exportDir());
  else if (k == 'z') undo();
  else if (k == 'y') redo();
}

public void fileSelected(final File f) {
  if (f == null) return;
  post(() -> {
    try {
      replaceDesign(loadDesign(f));
      history.push(design);
      status = "Geladen: " + f.getName();
    } catch (Exception e) {
      status = "Laden fehlgeschlagen: " + e.getMessage();
    }
  });
}

void loadPalettes() {
  File[] fs = new File(dataPath("palettes")).listFiles();
  if (fs == null) return;
  Arrays.sort(fs);
  for (File f : fs) {
    if (!f.getName().endsWith(".json")) continue;
    try {
      Palette p = Palette.fromJsonString(new String(Files.readAllBytes(f.toPath()), "UTF-8"));
      if (p.size() > 0) palettes.add(p);
    } catch (Exception e) {
      println("Palette " + f.getName() + ": " + e.getMessage());
    }
  }
}

// ---------- undo ----------

class History {
  ArrayList<String> states = new ArrayList<String>();
  int index = -1;

  void push(Design d) {
    String s = d.toJson().toString();
    changeMs = 0;
    if (index >= 0 && states.get(index).equals(s)) return;
    while (states.size() > index + 1) states.remove(states.size() - 1);
    states.add(s);
    if (states.size() > 200) states.remove(0);
    index = states.size() - 1;
  }

  // one step per slider drag: recorded 0.4 s after the last change
  void tick() { if (changeMs > 0 && millis() - changeMs > 400) push(design); }

  // closes the current step, so quick clicks in a row can be undone one by one
  void settle() { if (changeMs > 0) push(design); }

  Design undo() {
    settle();
    return index <= 0 ? null : Design.fromJsonString(states.get(--index));
  }

  Design redo() {
    settle();
    return index >= states.size() - 1 ? null : Design.fromJsonString(states.get(++index));
  }
}
