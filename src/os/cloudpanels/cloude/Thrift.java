package os.cloudpanels.cloude;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.util.Log;
import java.util.*;
import os.cloudpanels.play.Games;
import os.cloudpanels.reader.Listen;
import os.cloudpanels.reader.Saver;
import os.cloudpanels.reader.Updater;

/**
 * Saves the battery without making anything slower. The processor stays whole: what goes down is the light, the two radios when nobody
 * is using them, and the work that nobody asked for. All of it comes back as it was when the saving ends.
 */
public final class Thrift implements Application.ActivityLifecycleCallbacks {
  /** When it saves: the last one, only with the battery low. */
  public static final int NEVER = 0, ALWAYS = 1, LOW = 2;
  /** What it does. Each one can be turned off. */
  public static final int LIGHT = 0, REST = 1, WIFI = 2, BLUE = 3, HIDDEN = 4;
  private static final String[] PARTS = {"luz", "descanso", "wifi", "azul", "escondido"};

  public interface Switch {
    boolean on();

    boolean turn(boolean yes);
  }

  /** The two radios. The rehearsals run on an Android that has none, and bring theirs. */
  public static Switch wifi, blue;
  /** How long after the dark the radios go, how long the Bluetooth stays with nothing connected, and how long the screen waits for a touch. */
  public static long NAP = 2 * 60000, ALONE = 10 * 60000, TOUCH = 60000;

  /** How long the Wi-Fi may take to arrive after it was called. */
  private static final long COMES = 15000;

  private static Thrift one;
  /** When the Wi-Fi was called back. Zero: nobody is waiting for it. */
  private static volatile long called;

  private final Application app;
  private final SharedPreferences p;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final List<Runnable> ears = new ArrayList<>();
  private final Set<String> links = new HashSet<>();
  private final Gauge gauge;
  private volatile boolean on, plugged;
  private boolean dark;
  private int level = -1;
  /** Since when nothing is connected by Bluetooth. */
  private long alone;
  /** The screen of the app that is in front. */
  private Activity last;

  private static SharedPreferences pref(Context c) {
    return c.getSharedPreferences("economia", Context.MODE_PRIVATE);
  }

  private Thrift(Application app) {
    this.app = app;
    p = pref(app);
    on = p.getBoolean("agora", false);
    gauge = Gauge.from(p.getString("gasto", ""));
    dark = !lit();
    if (wifi == null)
      wifi = new Switch() {
        public boolean on() {
          return Radio.mine() && Radio.on(app);
        }

        public boolean turn(boolean yes) {
          return Radio.mine() && Radio.turn(app, yes);
        }
      };
    if (blue == null)
      blue = new Switch() {
        public boolean on() {
          BluetoothAdapter b = Quick.blue();
          return b != null && Build.VERSION.SDK_INT < 31 && b.isEnabled();
        }

        public boolean turn(boolean yes) {
          return Quick.blue(yes);
        }
      };
    app.registerActivityLifecycleCallbacks(this);
    IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
    f.addAction(Intent.ACTION_SCREEN_OFF);
    f.addAction(Intent.ACTION_SCREEN_ON);
    f.addAction(BluetoothDevice.ACTION_ACL_CONNECTED);
    f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
    f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
    app.registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context c, Intent i) {
            try {
              hear(i);
            } catch (RuntimeException e) {
              Log.w("duo", "economia", e);
            }
          }
        },
        f);
    // The tablet was turned off, or the app closed, with the Wi-Fi asleep.
    if (!dark) wake();
    left();
  }

  /** Wherever the app can begin, in its main part. */
  public static void watch(Context c) {
    if (one == null && c.getApplicationContext() instanceof Application) one = new Thrift((Application) c.getApplicationContext());
  }

  // ---- What is asked of it -----------------------------------------------------------------------

  /** Whether it is saving now. */
  public static boolean on() {
    return one != null && one.on;
  }

  /** Whether it is saving now, in this. A game asks too, from a process of its own. */
  public static boolean saving(Context c, int part) {
    SharedPreferences p = pref(c);
    return (one != null ? one.on : p.getBoolean("agora", false)) && p.getBoolean(PARTS[part], true);
  }

  /** What nobody asked for waits for the charger. */
  public static boolean quiet(Context c) {
    return one != null && !one.plugged && saving(c, HIDDEN);
  }

  static boolean plugged() {
    return one != null && one.plugged;
  }

  static int how(Context c) {
    return pref(c).getInt("modo", NEVER);
  }

  static void how(Context c, int mode) {
    pref(c).edit().putInt("modo", mode).apply();
    if (one != null) one.decide(true);
  }

  /** From how much battery down it saves by itself. */
  static int from(Context c) {
    return pref(c).getInt("limite", 30);
  }

  static void from(Context c, int percent) {
    pref(c).edit().putInt("limite", percent).apply();
    if (one != null) one.decide(true);
  }

  /** On newer Android an app may not touch the radios, and only touches the light when it is let. */
  static boolean can(Context c, int part) {
    return part == LIGHT ? Light.may(c) : part == WIFI ? Radio.mine() : part != BLUE || Build.VERSION.SDK_INT < 31;
  }

  static boolean part(Context c, int part) {
    return pref(c).getBoolean(PARTS[part], true);
  }

  static void part(Context c, int part, boolean yes) {
    pref(c).edit().putBoolean(PARTS[part], yes).apply();
    if (one != null && one.on) one.changed(part, yes);
  }

  /** How bright the screen gets while it saves, from 0 to 100. */
  static int light(Context c) {
    return pref(c).getInt("brilho", 50);
  }

  static void light(Activity a, int percent, boolean done) {
    Light.set(a, percent, false);
    if (!done) return;
    pref(a).edit().putInt("brilho", percent).apply();
    if (one != null && one.on && part(a, LIGHT)) {
      if (one.p.getInt("luzAntes", -1) < 0) one.p.edit().putInt("luzAntes", Light.get(a)).putBoolean("luzSozinha", Light.auto(a)).apply();
      one.p.edit().putInt("luzMinha", percent).apply();
      Light.put(a, percent, false);
    }
    Light.free(a);
  }

  /** What was measured. Null where nothing measures. */
  static Gauge gauge() {
    return one == null ? null : one.gauge;
  }

  /** For the maintenance screen: how it was set, and what goes in an hour without it and with it. */
  public static String told(Context c) {
    Gauge g = gauge();
    float without = g == null ? -1 : g.rate(Gauge.LIT, false), with = g == null ? -1 : g.rate(Gauge.LIT, true);
    return Power.state(c) + (without > 0 ? "   ·   " + Power.each(without) : "") + (with > 0 ? "   →   " + Power.each(with) : "");
  }

  /** For whoever shows it: each time that it begins or ends, and that the battery changes. */
  static void hear(Runnable r) {
    if (one != null) one.ears.add(r);
  }

  static void deaf(Runnable r) {
    if (one != null) one.ears.remove(r);
  }

  /** How long a window stays lit with nobody touching it. */
  public static void seat(Activity a) {
    Light.rest(a.getWindow(), saving(a, REST) ? TOUCH : -1);
  }

  /** Somebody goes to play, maybe with a controller. */
  public static void playing() {
    if (one == null) return;
    one.back("azulMeu", blue);
    one.left();
  }

  /** Whoever goes to the internet right after the screen is lit gives the Wi-Fi some seconds to arrive. */
  public static void reach() {
    Thrift t = one;
    if (called == 0 || t == null || Looper.myLooper() == Looper.getMainLooper()) return;
    ConnectivityManager m = (ConnectivityManager) t.app.getSystemService(Context.CONNECTIVITY_SERVICE);
    while (called > 0 && now() - called < COMES && !Thread.currentThread().isInterrupted()) {
      NetworkInfo n = m.getActiveNetworkInfo();
      if (n != null && n.isConnected()) break;
      SystemClock.sleep(200);
    }
    called = 0;
  }

  /** The alarm set when the screen went dark. */
  static void napped() {
    if (one != null) one.nap();
  }

  // ---- What happens around it ----------------------------------------------------------------------

  private static long now() {
    return SystemClock.elapsedRealtime();
  }

  @SuppressWarnings("deprecation")
  private boolean lit() {
    return ((PowerManager) app.getSystemService(Context.POWER_SERVICE)).isScreenOn();
  }

  private void hear(Intent i) {
    String what = String.valueOf(i.getAction());
    BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
    String who = d == null ? "" : d.getAddress();
    switch (what) {
      case Intent.ACTION_BATTERY_CHANGED:
        battery(i);
        break;
      case Intent.ACTION_SCREEN_OFF:
        darkened();
        break;
      case Intent.ACTION_SCREEN_ON:
        lighted();
        break;
      case BluetoothDevice.ACTION_ACL_CONNECTED:
        links.add(who);
        break;
      case BluetoothDevice.ACTION_ACL_DISCONNECTED:
        links.remove(who);
        left();
        break;
      case BluetoothAdapter.ACTION_STATE_CHANGED:
        links.clear();
        // Whoever turned it on, from now on it is not for this to bring it back.
        if (i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0) == BluetoothAdapter.STATE_ON) {
          p.edit().remove("azulMeu").apply();
          left();
        }
        break;
    }
  }

  private void battery(Intent i) {
    int n = Bits.percent(i);
    boolean in = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
    if (n < 0) return;
    boolean news = n != level || in != plugged, out = plugged && !in;
    level = n;
    plugged = in;
    if (in && p.contains("noite")) p.edit().remove("noite").apply();
    decide(false);
    measure();
    if (out) {
      if (dark) rest();
      lonely();
    }
    if (news) tell();
  }

  private void measure() {
    if (level >= 0 && gauge.lit(level, plugged || dark ? -1 : on ? 1 : 0, now())) p.edit().putString("gasto", gauge.toString()).apply();
  }

  private void tell() {
    for (Runnable r : new ArrayList<>(ears)) r.run();
  }

  /** asked: he changed something. Otherwise it was the battery. */
  private void decide(boolean asked) {
    int how = how(app), from = from(app);
    // It does not come and go when the battery stays at the edge.
    boolean yes = how == ALWAYS || how == LOW && !plugged && level >= 0 && level <= (on ? from + 3 : from);
    if (yes == on) return;
    on = yes;
    p.edit().putBoolean("agora", yes).apply();
    measure();
    for (int part = LIGHT; part <= HIDDEN; part++) if (part(app, part)) changed(part, yes);
    tell();
    if (asked || last == null) return;
    try {
      new Kit(last).toast(yes ? T.s("Battery at {0}%: saving from now on", level) : T.s("Battery saving is off again"));
    } catch (RuntimeException e) {
      Log.w("duo", "economia", e);
    }
  }

  /** One of its parts begins, or ends. */
  private void changed(int part, boolean yes) {
    switch (part) {
      case LIGHT:
        if (yes) dim();
        else bright();
        break;
      case REST:
        if (last != null && !Gate.isShut()) seat(last);
        break;
      case WIFI:
        if (!yes) back("wifiMeu", wifi);
        else if (dark) rest();
        break;
      case BLUE:
        if (!yes) back("azulMeu", blue);
        else left();
        break;
    }
  }

  // ---- The light ------------------------------------------------------------------------------------

  private void dim() {
    int is = Light.get(app), to = light(app);
    boolean alone = Light.auto(app);
    if (!Light.may(app) || !alone && is <= to) return;
    p.edit().putInt("luzAntes", is).putBoolean("luzSozinha", alone).putInt("luzMinha", to).apply();
    Light.put(app, to, false);
  }

  private void bright() {
    int was = p.getInt("luzAntes", -1), mine = p.getInt("luzMinha", -1);
    if (was < 0) return;
    boolean alone = p.getBoolean("luzSozinha", false);
    p.edit().remove("luzAntes").remove("luzMinha").remove("luzSozinha").apply();
    // He moved it meanwhile: then it stays where he left it.
    if (Math.abs(Light.get(app) - mine) <= 2) Light.put(app, was, alone);
  }

  // ---- The radios -----------------------------------------------------------------------------------

  private PendingIntent alarm() {
    return PendingIntent.getBroadcast(app, 0, new Intent(app, Nap.class), Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0);
  }

  private void later(long ms) {
    ((AlarmManager) app.getSystemService(Context.ALARM_SERVICE)).setWindow(AlarmManager.ELAPSED_REALTIME_WAKEUP, now() + ms, ms / 2, alarm());
  }

  private void darkened() {
    dark = true;
    measure();
    if (level >= 0 && !plugged) p.edit().putString("noite", level + " " + now() + " " + (on ? 1 : 0)).apply();
    rest();
  }

  /** In the dark the radios go too. On the charger there is nothing to save. */
  private void rest() {
    if (on && !plugged && (part(app, WIFI) || part(app, BLUE))) later(NAP);
  }

  private void lighted() {
    dark = false;
    ((AlarmManager) app.getSystemService(Context.ALARM_SERVICE)).cancel(alarm());
    wake();
    lonely();
    measure();
    String[] n = p.getString("noite", "").split(" ");
    if (n.length != 3) return;
    p.edit().remove("noite").apply();
    long rested = now() - Long.parseLong(n[1]);
    boolean saving = n[2].equals("1");
    // Android takes a moment to look at the battery again.
    main.postDelayed(() -> {
      if (saving == on && !plugged && gauge.dark(Integer.parseInt(n[0]), Bits.battery(app), saving, rested)) p.edit().putString("gasto", gauge.toString()).apply();
    }, 6000);
  }

  private boolean busy() {
    return Saver.going() || Games.bringing() || Updater.coming || Listen.playing() || Listen.reading();
  }

  private void nap() {
    if (!dark || !on || plugged) return;
    if (busy()) {
      later(2 * NAP);
      return;
    }
    if (part(app, WIFI) && wifi.on() && wifi.turn(false)) mark("wifiMeu");
    lonely();
  }

  private void mark(String flag) {
    // The tablet may sleep in the next moment, and what is only in the memory may not be there when it wakes.
    p.edit().putBoolean(flag, true).commit();
    Log.i("duo", "economia: " + flag);
  }

  private void wake() {
    back("wifiMeu", wifi);
  }

  /** On again, if it was this that turned it off. */
  private void back(String flag, Switch s) {
    if (!p.getBoolean(flag, false)) return;
    p.edit().remove(flag).apply();
    s.turn(true);
    if (s == wifi) called = now();
    Log.i("duo", "economia: volta " + flag);
  }

  private final Runnable lonely = this::lonely;

  /** From now on nothing is connected by Bluetooth, or somebody is about to connect something. */
  private void left() {
    alone = now();
    lonely();
  }

  /** The Bluetooth goes when nothing was connected to it for some time. In the dark it is the alarm that comes back to see. */
  private void lonely() {
    main.removeCallbacks(lonely);
    if (!on || plugged || !part(app, BLUE) || !blue.on() || linked()) return;
    long wait = Math.max(alone + ALONE - now(), looking() ? 60000 : 0);
    if (wait <= 0) {
      if (blue.turn(false)) mark("azulMeu");
    } else if (dark) later(part(app, WIFI) && wifi.on() ? Math.min(NAP, wait) : wait);
    else main.postDelayed(lonely, wait);
  }

  private boolean linked() {
    if (!links.isEmpty()) return true;
    BluetoothAdapter b = Quick.blue();
    if (b == null) return false;
    try {
      // One that calls, one that plays music, and one with buttons: a controller, a keyboard.
      for (int kind : new int[] {1, 2, 4}) if (b.getProfileConnectionState(kind) > 0) return true;
      return false;
    } catch (RuntimeException e) {
      return true;
    }
  }

  /** Somebody is searching for something to connect. */
  private static boolean looking() {
    BluetoothAdapter b = Quick.blue();
    try {
      return b != null && b.isDiscovering();
    } catch (RuntimeException e) {
      return false;
    }
  }

  // ---- The screens of the app ----------------------------------------------------------------------

  public void onActivityResumed(Activity a) {
    last = a;
    if (!Gate.isShut()) seat(a);
  }

  public void onActivityDestroyed(Activity a) {
    if (last == a) last = null;
  }

  public void onActivityCreated(Activity a, Bundle b) {}

  public void onActivityStarted(Activity a) {}

  public void onActivityPaused(Activity a) {}

  public void onActivityStopped(Activity a) {}

  public void onActivitySaveInstanceState(Activity a, Bundle b) {}
}
