// Many variants in one go: each as PNG + JSON or only as JSON, always with an
// overview picture. The locks of the control window apply.

int seriesCount = 20;
boolean seriesSeedsOnly = false;       // keep the sliders, only new random pictures
boolean seriesOverviewOnly = false;    // no print files, export favourites later from their JSON
volatile boolean seriesRunning = false, stopSeries = false;

void startSeries() {
  if (seriesRunning) { stopSeries = true; status = "Serie wird nach diesem Bild beendet"; return; }
  if (exporting) { status = "Export läuft bereits"; return; }
  // rolled here, because design and locks belong to this thread
  final ArrayList<Design> all = new ArrayList<Design>();
  Random r = new Random();
  for (int k = 0; k < seriesCount; k++) {
    Design d = design.copy();
    if (seriesSeedsOnly) d.newSeeds(r, locks); else d.randomize(r, locks);
    all.add(d);
  }
  final File dir = new File(exportDir(), baseName().replace("stripes_", "serie_"));
  final boolean print = !seriesOverviewOnly;
  seriesRunning = true;
  stopSeries = false;
  uiDirty = true;
  export(() -> {
    try {
      int n = writeSeries(all, dir, print);
      return "Serie: " + n + (n < all.size() ? " von " + all.size() : "") + " Bilder in " + dir.getName();
    } finally {
      seriesRunning = false;
      uiDirty = true;
    }
  });
}

int writeSeries(java.util.List<Design> all, File dir, boolean print) throws IOException {
  dir.mkdirs();
  Overview sheet = new Overview(all.get(0), all.size());
  int n = 0;
  try {
    for (Design d : all) {
      if (stopSeries) break;
      String name = nf(n + 1, 3), job = "Serie " + (n + 1) + " von " + all.size();
      status = job;
      if (print) writeImage(d, dir, name, job);
      else writeJson(d, new File(dir, name + ".json"));
      sheet.add(d, name);
      n++;
    }
  } finally {
    if (n > 0) sheet.write(new File(dir, "uebersicht.png"));   // also after a full disk or an error, if possible
  }
  return n;
}

class Overview {
  final int GAP = 16, TEXT = 24;
  final int cols, tw, th;
  final BufferedImage img;
  int n = 0;

  Overview(Design d, int count) {
    int side = count > 60 ? 200 : 320;
    double k = side / Math.max(d.fullW(), d.fullH());
    tw = Math.max(1, (int) Math.round(d.fullW() * k));
    th = Math.max(1, (int) Math.round(d.fullH() * k));
    cols = Math.min(count, (int) Math.ceil(Math.sqrt(count * (th + TEXT) / (double) tw)));
    int rows = (count + cols - 1) / cols;
    img = new BufferedImage(GAP + cols * (tw + GAP), GAP + rows * (th + TEXT + GAP), BufferedImage.TYPE_INT_RGB);
    Graphics2D g = img.createGraphics();
    g.setColor(new java.awt.Color(0x3A3A3A));
    g.fillRect(0, 0, img.getWidth(), img.getHeight());
    g.dispose();
  }

  void add(Design d, String name) {
    int x = GAP + n % cols * (tw + GAP), y = GAP + n / cols * (th + TEXT + GAP);
    Painter p = new Painter(d, StripeBuilder.build(d), tw, th, th);
    p.render(0, th);
    Graphics2D g = img.createGraphics();
    g.drawImage(p.img, x, y, null);
    g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    g.setColor(java.awt.Color.WHITE);
    g.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 16));
    g.drawString(name, x, y + th + 18);
    g.dispose();
    n++;
  }

  void write(File f) throws IOException { javax.imageio.ImageIO.write(img, "png", f); }
}
