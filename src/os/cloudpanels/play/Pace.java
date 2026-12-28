package os.cloudpanels.play;

import android.content.*;
import java.util.*;
import os.cloudpanels.cloude.T;

/** How fast each console runs on this tablet, kept from one game to the next. No names of games. */
public final class Pace {
  private Pace() {}

  private static SharedPreferences p(Context c) {
    return c.getSharedPreferences("jogos", Context.MODE_PRIVATE);
  }

  /** seen: how many pictures it showed in a second. When the tablet is late, it plays them all, but does not show some. */
  static void heard(Context c, Machine m, int percent, int seen) {
    p(c).edit().putInt("ritmo-" + m.id, mean(c, "ritmo-" + m.id, percent)).putInt("vistas-" + m.id, mean(c, "vistas-" + m.id, seen)).apply();
  }

  private static int mean(Context c, String key, int now) {
    int before = p(c).getInt(key, 0);
    return before == 0 ? now : Math.round(before * .6f + now * .4f);
  }

  /** The name of each console that was played, how much of its speed it had here, and how many pictures it showed in a second. */
  public static List<String[]> lines(Context c) {
    List<String[]> l = new ArrayList<>();
    for (Machine m : Machine.values()) {
      int v = p(c).getInt("ritmo-" + m.id, 0);
      int n = p(c).getInt("vistas-" + m.id, 0);
      if (v > 0) l.add(new String[] {m.title(), Math.min(100, v) + "%", n > 0 ? T.s("{0} a second", n) : ""});
    }
    return l;
  }
}
