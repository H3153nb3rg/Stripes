package stripes.core;

/**
 * One finished stripe in page coordinates (mm, 0/0 = top left of the trimmed
 * page). "Across" runs from bar to bar, "along" runs down the bar; for
 * vertical bars that is x and y, for horizontal ones y and x.
 */
public final class Bar {
  public int index;
  /** Sample points along the bar and the two edges at each of them. */
  public double[] along, edgeA, edgeB;
  /** Nominal position across, without any hand-drawn deviation. */
  public double from, to;
  /** Segment borders along the bar; segment k covers bounds[k]..bounds[k+1]. */
  public double[] bounds;
  public int[] colors;
  /** Gradient stops for the whole length start..end, strictly increasing 0..1. */
  public float[] stopPos;
  public int[] stopColor;
  public double start, end;

  public int segmentAt(double pos) {
    for (int k = colors.length - 1; k > 0; k--) if (pos >= bounds[k]) return k;
    return 0;
  }
}
