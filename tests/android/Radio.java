package os.cloudpanels.cloude;

import android.content.*;
import java.util.*;

/** Só no ensaio: redes de mentira, porque o emulador do Android 4.4 não tem Wi-Fi. */
public final class Radio {
  public static final class Spot {
    public final String name;
    public int level;
    public boolean locked, known, on, hard;
    int id = -1;
    String kind = "WPA2";

    Spot(String name, int level, boolean locked, boolean known) {
      this.name = name;
      this.level = level;
      this.locked = locked;
      this.known = known;
    }
  }

  private static boolean on = true;
  private static final List<Spot> all = new ArrayList<>(Arrays.asList(new Spot("Casa", 3, true, true), new Spot("Vizinho do 302", 2, true, false), new Spot("Padaria", 1, false, false)));

  static {
    all.get(0).on = true;
  }

  public static boolean mine() {
    return true;
  }

  public static boolean on(Context c) {
    return on;
  }

  public static boolean turn(Context c, boolean yes) {
    on = yes;
    return true;
  }

  public static String name(Context c) {
    if (on) for (Spot s : all) if (s.on) return s.name;
    return "";
  }

  public static int level(Context c) {
    return name(c).isEmpty() ? -1 : 3;
  }

  public static void look(Context c) {}

  public static List<Spot> around(Context c) {
    return new ArrayList<>(all);
  }

  public static boolean join(Context c, Spot s, String password) {
    for (Spot x : all) x.on = false;
    if (password != null && !password.equals("senha certa")) {
      new android.os.Handler().postDelayed(() -> c.sendBroadcast(new Intent("duo.wifi").putExtra("erro", true)), 900);
      return true;
    }
    new android.os.Handler().postDelayed(() -> {
      s.on = s.known = true;
      c.sendBroadcast(new Intent("duo.wifi"));
    }, 900);
    return true;
  }

  public static void forget(Context c, Spot s) {
    s.known = s.on = false;
  }

  public static IntentFilter news() {
    return new IntentFilter("duo.wifi");
  }

  public static boolean refused(Intent i) {
    return i.getBooleanExtra("erro", false);
  }
}
