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

  /** The ones of the hand have a choice of their own. */
  static int filter(SharedPreferences p, Machine m) {
    return p.getInt(m.pocket() ? "filtro-mao" : "filtro-tv", CRISP);
  }

  static void filter(SharedPreferences p, Machine m, int f) {
    p.edit().putInt(m.pocket() ? "filtro-mao" : "filtro-tv", f).commit();
  }

  /** The first Game Boy had four greys, and the ones that came after gave them colours. */
  private static final String[][] TINTS = {
    {"auto", "GB - Pocket"}, {"internal", "GB - DMG"}, {"internal", "GB - Pocket"}, {"internal", "GB - Light"}, {"internal", "GBC - Brown"}, {"internal", "GBC - Dark Blue"}, {"internal", "GBC - Red"}, {"internal", "GBC - Pastel Mix"}
  };

  static String[] tints() {
    return new String[] {T.s("Automatic"), T.s("Green"), T.s("Gray"), T.s("Night light"), T.s("Brown"), T.s("Blue"), T.s("Red"), T.s("Pastel")};
  }

  /** What the engine is told because he chose it. */
  static void tell(Stage s, Map<String, String> o) {
    if (s.m == Machine.GB || s.m == Machine.GBC) {
      String[] t = TINTS[Math.max(0, Math.min(TINTS.length - 1, s.p.getInt("cores-gb", 0)))];
      o.put("gambatte_gb_colorization", t[0]);
      o.put("gambatte_gb_internal_palette", t[1]);
    }
    if (s.m == Machine.MD) o.put("picodrive_input1", s.six ? "6 button pad" : "3 button pad");
    if (s.m.disc()) {
      boolean light = s.p.getBoolean("leve-" + s.id, false);
      o.put("pcsx_rearmed_spu_reverb", light ? "disabled" : "enabled");
      o.put("pcsx_rearmed_spu_interpolation", light ? "off" : "simple");
      o.put("pcsx_rearmed_dithering", light ? "disabled" : "enabled");
      // The controller that shakes also has sticks, and a game or another does not like that. Others only listen to them.
      boolean stick = s.p.getBoolean("alavanca-" + s.id, false), dual = s.p.getBoolean("dual-" + s.id, true);
      o.put("host_stick", stick ? "enabled" : "disabled");
      o.put("host_dualshock", stick || dual ? "enabled" : "disabled");
      o.put("pcsx_rearmed_vibration", dual && s.feel.there() && Feel.games(s) ? "enabled" : "disabled");
      // Three buttons at the same time do not turn the sticks off without him knowing why.
      o.put("pcsx_rearmed_analog_combo", "disabled");
    }
  }
}
