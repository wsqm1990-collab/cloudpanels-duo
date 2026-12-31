package os.cloudpanels.play;

import java.util.Arrays;

/**
 * What each finger is doing in the control by sliding. The one that comes down on the button that is held keeps it until it leaves, wherever it
 * goes; and from the place where it came down, up and to the left, are the two others. There is nothing of Android here, and no clock: it
 * is told where the fingers are, and says which way each one went.
 */
final class Swipe {
  static final int NONE = 0, UP = 1, LEFT = 2;
  /**
   * How far the thumb goes for the other button to come in, and how near it has to be again for it to go out, as parts of how wide the button
   * is: for who wants to go far, the usual one, and for who only wants to hint at it. In between, it stays as it was.
   */
  private static final float[] IN = {.6f, .45f, .32f}, OUT = {.34f, .25f, .18f};
  /** In a small button the first one would be less than a thumb trembles, and in a large one, more than it reaches. In points. */
  private static final float LEAST = 22, MOST = 62;
  /** One side has to be so many times the other one, for it to be clear to where he goes. */
  private static final float MORE = 1.2f;

  private static final class Hold {
    float x, y, in, out;
    int way;
    /** On the short cut: there is nowhere to go from there. */
    boolean pair;
  }

  private final Hold[] holds = new Hold[32];
  /** The fingers that came down after everything was last let go of, one bit each: the others only count when they come down again. */
  private int here;

  /** From where the other button comes in, in the same measure as wide. point: how much of it a point is. */
  static float in(float wide, int sense, float point) {
    return Math.max(LEAST * point, Math.min(MOST * point, wide * IN[sense]));
  }

  void came(int id) {
    holds[id & 31] = null;
    here |= 1 << id;
  }

  /** Whether this finger came down since the last time that everything was let go of. */
  boolean here(int id) {
    return (here >> id & 1) != 0;
  }

  /** It came down on the button that stays down. wide: how wide that one is. */
  void hold(int id, float x, float y, float wide, int sense, float point) {
    Hold h = holds[id & 31] = new Hold();
    h.x = x;
    h.y = y;
    h.in = in(wide, sense, point);
    h.out = h.in * OUT[sense] / IN[sense];
  }

  /** It came down on the short cut. */
  void pair(int id) {
    (holds[id & 31] = new Hold()).pair = true;
  }

  /** Whether it is of the control by sliding, and of nothing else, until it leaves. */
  boolean holds(int id) {
    return here(id) && holds[id & 31] != null;
  }

  boolean paired(int id) {
    return holds(id) && holds[id & 31].pair;
  }

  /** It is here now. up, left: whether there is anything on that side. True: it went to another one. */
  boolean moved(int id, float x, float y, boolean up, boolean left) {
    if (!holds(id) || holds[id & 31].pair) return false;
    Hold h = holds[id & 31];
    float dx = x - h.x, dy = y - h.y, across = Math.abs(dx), along = Math.abs(dy), far = (float) Math.sqrt(dx * dx + dy * dy);
    int was = h.way;
    if (far <= h.out) h.way = NONE;
    else if (far >= h.in) {
      if (along >= across * MORE) h.way = dy < 0 && up ? UP : NONE;
      else if (across >= along * MORE) h.way = dx < 0 && left ? LEFT : NONE;
      // Halfway between two sides it is not clear, and it stays as it was.
    }
    return h.way != was;
  }

  int way(int id) {
    return holds(id) ? holds[id & 31].way : NONE;
  }

  void left(int id) {
    holds[id & 31] = null;
    here &= ~(1 << id);
  }

  /** The game stopped, the tablet was turned, or Android took the fingers away. */
  void drop() {
    Arrays.fill(holds, null);
    here = 0;
  }
}
