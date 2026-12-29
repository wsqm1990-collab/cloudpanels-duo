package os.cloudpanels.play;

import android.content.SharedPreferences;
import os.cloudpanels.cloude.T;

/** What there is to walk with on the screen: the cross, the stick, or both of them, as in the controller of the PlayStation. */
final class Walk {
  /** One bit each; and, of the two, whether it is the stick that is large and right where the thumb rests. */
  static final int CROSS = 1, STICK = 2, BOTH = 3, STICK_FIRST = 4;

  private Walk() {}

  static boolean stick(int walk) {
    return (walk & STICK) != 0;
  }

  static boolean both(int walk) {
    return (walk & BOTH) == BOTH;
  }

  /** The one that is where the thumb rests is the stick, and not the cross. */
  static boolean leads(int walk) {
    return walk == STICK || (walk & STICK_FIRST) != 0;
  }

  // ---- What he chose ---------------------------------------------------------------------------------------------

  /** In this game: as he said for it, or for all of them; and otherwise as the console had it. plan: the one in use, or null. */
  static int of(SharedPreferences p, String id, Machine m, Plan plan) {
    int v = p.getInt("andar-" + id, 0);
    if (v == 0) v = p.getInt("andar", 0);
    if (v == 0) return !m.disc() ? CROSS : plan != null && plan.analog ? BOTH | STICK_FIRST : BOTH;
    return v == CROSS || v == STICK || both(v) ? v : CROSS;
  }

  /** Only for this game. */
  static void choose(SharedPreferences p, String id, int walk) {
    p.edit().putInt("andar-" + id, walk).commit();
  }

  static boolean everywhere(SharedPreferences p, int walk) {
    return p.getInt("andar", 0) == walk;
  }

  /** For all the games that have no choice of their own, also the ones to come. walk: 0, each one as its console had it. */
  static void everywhere(SharedPreferences p, boolean yes, int walk) {
    if (yes) p.edit().putInt("andar", walk).commit();
    else p.edit().remove("andar").commit();
  }

  /** The stick appears under the finger, wherever it comes down: only where there is nothing else to walk with, and only if he wants it. */
  static boolean comes(SharedPreferences p, boolean free, int walk) {
    return free && walk == STICK && p.getBoolean("alavanca-vem", false);
  }

  static String name(int walk) {
    return both(walk) ? T.s("Both") : walk == STICK ? T.s("Stick") : T.s("Cross");
  }
}
