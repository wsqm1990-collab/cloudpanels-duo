package os.cloudpanels.play;

import android.content.*;
import java.util.*;

/** How fast each console runs on this tablet, kept from one game to the next. No names of games. */
public final class Pace {
  private Pace() {}

  private static SharedPreferences p(Context c) {
    return c.getSharedPreferences("jogos", Context.MODE_PRIVATE);
  }

  static void heard(Context c, Machine m, int percent) {
    int before = p(c).getInt("ritmo-" + m.id, 0);
    p(c).edit().putInt("ritmo-" + m.id, before == 0 ? percent : Math.round(before * .6f + percent * .4f)).apply();
  }

  /** The name of each console that was played, and how much of its speed it had here. */
  public static List<String[]> lines(Context c) {
    List<String[]> l = new ArrayList<>();
    for (Machine m : Machine.values()) {
      int v = p(c).getInt("ritmo-" + m.id, 0);
      if (v > 0) l.add(new String[] {m.title(), Math.min(100, v) + "%"});
    }
    return l;
  }
}
