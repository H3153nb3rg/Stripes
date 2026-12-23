// PNG with resolution and parameters inside, the same parameters as JSON next to it.

final int STRIP_ROWS = 1024;

File exportDir() {
  File d = new File(sketchPath("exports"));
  d.mkdirs();
  return d;
}

void openFolder() {
  // not Desktop.open(): Processing 4.5 rejects a method named "open"
  status = "Ordner: " + exportDir();
  launch(exportDir().getAbsolutePath());
}

String baseName() {
  return "stripes_" + new java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS").format(new Date());
}

interface ExportJob { String run() throws Exception; }   // returns the final status

// One export at a time, on its own thread. Jobs get copies, because later
// changes must not reach a running export.
void export(final ExportJob job) {
  if (exporting) { status = "Export läuft bereits"; return; }
  exporting = true;
  new Thread(() -> {
    try {
      long t = System.currentTimeMillis();
      String done = job.run();
      status = done + " (" + nf((System.currentTimeMillis() - t) / 1000f, 0, 1) + " s)";
    } catch (Throwable e) {
      status = "Export fehlgeschlagen: " + e;
      e.printStackTrace();
    } finally {
      exporting = false;
    }
  }, "export").start();
}

void exportPng() {
  final Design d = design.copy();
  export(() -> "Gespeichert: " + writeExport(d, exportDir()).getName());
}

File writeExport(Design d, File dir) throws IOException { return writeImage(d, dir, baseName(), "Export"); }

// name.png and name.json; job is shown with the progress
File writeImage(Design d, File dir, String name, String job) throws IOException {
  int w = d.pxW(), h = d.pxH();
  Painter p = new Painter(d, StripeBuilder.build(d), w, h, STRIP_ROWS);
  p.job = job;
  File png = new File(dir, name + ".png");
  writePng(png, w, h, d, p);
  writeJson(d, new File(dir, name + ".json"));
  return png;
}

void writePng(File png, int w, int h, Design d, PngFile.Strips src) throws IOException {
  File part = new File(png.getPath() + ".part");
  try (OutputStream os = new BufferedOutputStream(new FileOutputStream(part), 1 << 16)) {
    PngFile.write(os, w, h, d.dpi, d.toJson().toString(), STRIP_ROWS, src);
  } catch (IOException | RuntimeException | Error e) {
    part.delete();
    throw e;
  }
  Files.move(part.toPath(), png.toPath());
}

void writeJson(Design d, File f) throws IOException {
  Files.write(f.toPath(), d.toJson().toString(2).getBytes("UTF-8"));
}

void saveJson() {
  File f = new File(exportDir(), baseName() + ".json");
  try {
    writeJson(design, f);
    status = "Gespeichert: " + f.getName();
  } catch (IOException e) {
    status = "Speichern fehlgeschlagen: " + e.getMessage();
  }
}

Design loadDesign(File f) throws IOException {
  byte[] b = Files.readAllBytes(f.toPath());
  if (!f.getName().toLowerCase().endsWith(".png")) return Design.fromJsonString(new String(b, "UTF-8"));
  String json = PngFile.readJson(b);
  if (json == null) throw new IOException("Das PNG enthält keine Stripes-Einstellungen");
  return Design.fromJsonString(json);
}
