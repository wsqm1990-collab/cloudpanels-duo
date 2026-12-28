package os.cloudpanels.cloude;

import java.util.Locale;

/**
 * How much of the battery goes in an hour, with the saving and without it. It only counts what was seen on this tablet, away from
 * the charger: from one percent to the next with the screen lit, and from one end of the rest to the other with it dark.
 */
final class Gauge {
  /** With the screen lit, and with it dark. Of each, the first is without the saving and the second is with it. */
  static final int LIT = 0, DARK = 2;
  private final float[] went = new float[4], hours = new float[4];
  private int level = -1, how = -1;
  /** When the last percent went. Zero: none was seen going yet. */
  private long at;

  static Gauge from(String s) {
    Gauge g = new Gauge();
    String[] n = s == null ? new String[0] : s.split(" ");
    if (n.length != 8) return g;
    try {
      for (int i = 0; i < 4; i++) {
        g.went[i] = Float.parseFloat(n[i]);
        g.hours[i] = Float.parseFloat(n[4 + i]);
      }
      return g;
    } catch (NumberFormatException broken) {
      return new Gauge();
    }
  }

  public String toString() {
    StringBuilder s = new StringBuilder();
    for (float[] l : new float[][] {went, hours}) for (float x : l) s.append(s.length() > 0 ? " " : "").append(String.format(Locale.US, "%.4f", x));
    return s.toString();
  }

  /**
   * What Android says of the battery, each time. how: 0 without the saving, 1 with it, and -1 when it does not count, on the charger or in
   * the dark. True: there is something new to be kept.
   */
  boolean lit(int percent, int how, long now) {
    if (how != this.how || percent > level) {
      // Another story. It begins when the next one goes: nobody knows how much of this one is left.
      this.how = how;
      level = percent;
      at = 0;
      return false;
    }
    if (how < 0 || percent == level) return false;
    int n = level - percent;
    // More than that at once, or that fast, is the tablet finding out that it was wrong.
    boolean counts = at > 0 && n <= 4 && now - at >= 20000L * n;
    if (counts) add(LIT + how, n, now - at);
    level = percent;
    at = now;
    return counts;
  }

  /** From when the screen went dark until it was lit again. */
  boolean dark(int before, int after, boolean saving, long ms) {
    if (ms < 20 * 60000 || after > before) return false;
    add(DARK + (saving ? 1 : 0), before - after, ms);
    return true;
  }

  private void add(int i, float percent, long ms) {
    went[i] += percent;
    hours[i] += ms / 3600000f;
    // The battery gets old, and habits change: what was long ago weighs less and less.
    float most = i < DARK ? 12 : 72;
    if (hours[i] <= most) return;
    went[i] *= most / hours[i];
    hours[i] = most;
  }

  /** How many percent in an hour. -1: too little was seen to say. */
  float rate(int kind, boolean saving) {
    int i = kind + (saving ? 1 : 0);
    return (kind == LIT ? went[i] < 3 : hours[i] < 3) ? -1 : went[i] / hours[i];
  }
}
