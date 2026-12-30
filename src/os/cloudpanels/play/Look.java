package os.cloudpanels.play;

import android.content.SharedPreferences;
import java.util.Map;
import os.cloudpanels.cloude.T;

/** How the picture is shown, and the choices of each console. */
final class Look {
  private Look() {}

  static final int CRISP = 0, SOFT = 1, TUBE = 2, POCKET = 3;

  static String[] filters() {
    return new String[] {T.s("Crisp"), T.s("Soft~2"), T.s("Old TV"), T.s("Pocket")};
  }

  static String[] shapes() {
    return new String[] {T.s("As on the console"), T.s("Exact dots"), T.s("Whole screen")};
  }

  /** The ones of the hand have a choice of their own. era: the console is as it was, and until he says something else so is its picture. */
  static int filter(SharedPreferences p, Machine m, boolean era) {
    return p.getInt(m.pocket() ? "filtro-mao" : "filtro-tv", era && !m.pocket() ? TUBE : CRISP);
  }

  static void filter(SharedPreferences p, Machine m, int f) {
    p.edit().putInt(m.pocket() ? "filtro-mao" : "filtro-tv", f).commit();
  }

  /** What the engine is told because he chose it. */
  static void tell(Stage s, Map<String, String> o) {
    if (s.m == Machine.MD) o.put("picodrive_input1", s.six ? "6 button pad" : "3 button pad");
  }
}
