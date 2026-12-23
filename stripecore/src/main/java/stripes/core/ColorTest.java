package stripes.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import wavegen.core.Colors;
import wavegen.core.PaletteGenerator;

/** Colours for the printed test page: every colour of a design with close variations. */
public final class ColorTest {
  private ColorTest() { }

  public static final int MAX_COLORS = 24;
  /** Column 2 is the colour itself. */
  public static final String[] COLUMNS = { "dunkler 2", "dunkler 1", "Original", "heller 1", "heller 2", "matter", "kräftiger" };
  public static final int ORIGINAL = 2;

  /** Palette first, then painted colours, each only once. */
  public static List<Integer> colors(Design d) {
    LinkedHashSet<Integer> set = new LinkedHashSet<>(d.colors().cols);
    set.addAll(d.manual.values());
    List<Integer> all = new ArrayList<>(set);
    return all.subList(0, Math.min(MAX_COLORS, all.size()));
  }

  public static int[] variants(int rgb) {
    double[] lab = Colors.toOklab(rgb);
    double l = lab[0], c = Math.hypot(lab[1], lab[2]), h = Math.toDegrees(Math.atan2(lab[2], lab[1]));
    return new int[] {
      at(l - 0.10, c, h), at(l - 0.05, c, h), rgb, at(l + 0.05, c, h), at(l + 0.10, c, h),
      at(l, c * 0.7, h), at(l, c * 1.3, h)
    };
  }

  private static int at(double l, double c, double h) {
    return PaletteGenerator.oklchToRgbInGamut(Math.max(0, Math.min(1, l)), c, h);
  }
}
