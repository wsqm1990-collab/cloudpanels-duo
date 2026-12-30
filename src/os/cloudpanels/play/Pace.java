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

  /** seen: how many pictures it showed in a second. When the tablet is late, it plays them all, but does not show some. stuck: the times that it stood still, as the game counted them. */
  static void heard(Context c, Machine m, int percent, int seen, int[] stuck) {
    StringBuilder s = new StringBuilder();
    if (stuck != null) for (int n : stuck) s.append(n).append(' ');
    p(c).edit().putInt("ritmo-" + m.id, mean(c, "ritmo-" + m.id, percent)).putInt("vistas-" + m.id, mean(c, "vistas-" + m.id, seen)).putString("engasgos-" + m.id, s.toString().trim()).apply();
  }

  /** The times that a game stood still for a tenth of a second or more, and where the longest one went. s: how many of each kind, the longest, and its kind. */
  static String words(int[] s) {
    int n = s[0] + s[1] + s[2] + s[3];
    if (n == 0) return T.s("It never stood still.");
    String why = s[5] == 0 ? T.s("the game had too much to do") : s[5] == 1 ? T.s("it was waiting for the disc, or for another program") : s[5] == 2 ? T.s("it was waiting for the screen") : T.s("it was being saved");
    String t = String.format(T.locale, "%.1f", s[4] / 1000f);
    return n == 1 ? T.s("It stood still once, for {0} s: {1}.", t, why) : T.s("It stood still {0} times. The longest, for {1} s: {2}.", n, t, why);
  }

  /** The same, of the last game of a console. Empty: nobody counted. */
  private static String words(Context c, Machine m) {
    String[] l = p(c).getString("engasgos-" + m.id, "").split(" ");
    int[] s = new int[6];
    if (l.length != s.length) return "";
    try {
      for (int i = 0; i < s.length; i++) s[i] = Integer.parseInt(l[i]);
    } catch (NumberFormatException broken) {
      return "";
    }
    return words(s);
  }

  private static int mean(Context c, String key, int now) {
    int before = p(c).getInt(key, 0);
    return before == 0 ? now : Math.round(before * .6f + now * .4f);
  }

  /** The name of each console that was played, how much of its speed it had here, how many pictures it showed in a second, and how many times it stood still. */
  public static List<String[]> lines(Context c) {
    List<String[]> l = new ArrayList<>();
    for (Machine m : Machine.values()) {
      int v = p(c).getInt("ritmo-" + m.id, 0);
      int n = p(c).getInt("vistas-" + m.id, 0);
      if (v > 0) l.add(new String[] {m.title(), Math.min(100, v) + "%", n > 0 ? T.s("{0} a second", n) : "", words(c, m)});
    }
    return l;
  }
}
