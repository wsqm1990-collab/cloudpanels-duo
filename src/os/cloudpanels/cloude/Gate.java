package os.cloudpanels.cloude;

import android.app.*;
import android.content.*;
import android.os.*;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import java.lang.reflect.*;
import java.util.*;
import os.cloudpanels.reader.Health;

/**
 * The lock of CLOUDE OS. It shuts when the screen goes dark and when the tablet is turned on, and then it covers every
 * screen of the app from inside its own window: there is nothing to go around, and nothing below is drawn. Where the app
 * is the first screen of the tablet, it also comes in front of what is not of the app.
 *
 * <p>If the lock itself ever breaks, it opens: a tablet that nobody can enter would be worse.
 */
public final class Gate implements Application.ActivityLifecycleCallbacks {
  /** A screen that anybody may use with the tablet shut: the alarm, which somebody has to turn off. */
  public interface Free {}

  private static Gate one;

  private final Application app;
  private final Keep keep;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Map<Activity, Cover> covers = new IdentityHashMap<>();
  private final Map<Activity, List<Dialog>> sheets = new IdentityHashMap<>();
  private final Set<Activity> started = Collections.newSetFromMap(new IdentityHashMap<Activity, Boolean>());
  private boolean shut;
  /** The last one that was on the screen, and whether one of this app is there now. */
  private Activity last;
  private boolean here;
  /** When the last one of this app left it. */
  private long left;
  /** Until when coming back asks for nothing: it was open when the screen went dark. */
  private long grace;
  /** Until when the menu of the power button may take the screen: anybody may turn the tablet off. */
  private long power;
  private int returns;
  private long since;
  /** What is to be done when it opens. */
  private final List<Runnable> waiting = new ArrayList<>();

  private Gate(Application app) {
    this.app = app;
    keep = new Keep(app);
    // Four times in a row the app fell as it opened: if it is because of this, it would never open again.
    shut = keep.kind() != Keep.OFF && !recent() && Health.falls(app) < 4;
    app.registerActivityLifecycleCallbacks(this);
    IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
    f.addAction(Intent.ACTION_SCREEN_ON);
    f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS);
    app.registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context c, Intent i) {
            String what = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(what)) dark();
            else if (Intent.ACTION_SCREEN_ON.equals(what)) light();
            else {
              String why = i.getStringExtra("reason");
              if ("globalactions".equals(why)) power = SystemClock.uptimeMillis() + 2500;
              else if (shut && "recentapps".equals(why)) main.postDelayed(() -> tidy(), 250);
            }
          }
        },
        f);
  }

  /** Wherever the app can begin, before anything is on the screen. */
  public static void watch(Context c) {
    if (one == null && c.getApplicationContext() instanceof Application) one = new Gate((Application) c.getApplicationContext());
  }

  public static boolean isShut() {
    return one != null && one.shut;
  }

  /** Whether the tablet shuts at all. */
  public static boolean on() {
    return one != null && one.keep.kind() != Keep.OFF;
  }

  /** The same, asked from the process of a game, where there is no lock: there the game waits, and it is the shelf that is covered. */
  public static boolean set(Context c) {
    return new Keep(c).kind() != Keep.OFF;
  }

  /** From there too: whoever was playing goes on using the tablet, even if the rest of the app has to begin again. */
  public static void left(Context c) {
    Keep k = new Keep(c);
    if (k.kind() != Keep.OFF) k.p.edit().putLong("fora", SystemClock.elapsedRealtime()).putLong("ligado", System.currentTimeMillis() - SystemClock.elapsedRealtime()).commit();
  }

  /** As soon as it is open; now, if it is. */
  public static void when(Runnable r) {
    if (one == null || !one.shut) r.run();
    else one.waiting.add(r);
  }

  /** Now, without waiting for the screen to go dark. */
  public static void now() {
    if (one != null && on() && !one.shut) one.shut();
  }

  /** A window of its own opened over this screen, or closed: with the tablet shut, it waits out of sight. */
  static void sheet(Activity a, Dialog d, boolean open) {
    if (one == null) return;
    List<Dialog> l = one.sheets.get(a);
    if (l == null) one.sheets.put(a, l = new ArrayList<>());
    l.remove(d);
    if (!open) return;
    l.add(d);
    if (one.covers.containsKey(a)) d.hide();
  }

  // ---- When it shuts -------------------------------------------------------------------------------

  private void dark() {
    if (keep.kind() == Keep.OFF) return;
    if (shut) {
      grace = 0;
      for (Cover c : covers.values()) c.porch.rest();
      return;
    }
    grace = SystemClock.elapsedRealtime() + keep.delay() * 1000L;
    shut();
  }

  private void light() {
    if (shut && SystemClock.elapsedRealtime() < grace) open(false);
    grace = 0;
    for (Cover c : covers.values()) c.porch.woke();
    if (shut) main.postDelayed(back, 1500);
  }

  private void shut() {
    shut = true;
    keep.p.edit().remove("fora").apply();
    for (Activity a : new ArrayList<>(started)) cover(a);
    if (last != null && !started.contains(last)) cover(last);
    // Over the settings of Android, or whatever it is that is there. The one that has just left did it because of the dark.
    if (!here && SystemClock.uptimeMillis() - left > 1500) front();
  }

  /** The app is about to open again by its own hand, with whoever is using it here: it comes back as it is now. */
  static void pass() {
    if (one != null && !one.shut) one.keep.p.edit().putLong("fora", SystemClock.elapsedRealtime()).putLong("ligado", System.currentTimeMillis() - SystemClock.elapsedRealtime()).commit();
  }

  /** The app closed for lack of memory while something else was on the screen, and here it is again. */
  private boolean recent() {
    long at = keep.p.getLong("fora", -1), now = SystemClock.elapsedRealtime();
    return at >= 0 && now >= at && now - at < Math.max(60000, keep.delay() * 1000L) && Math.abs(System.currentTimeMillis() - now - keep.p.getLong("ligado", 0)) < 30000;
  }

  // ---- When it opens -------------------------------------------------------------------------------

  /** show: whoever is here sees it open. */
  private void open(boolean show) {
    if (!shut) return;
    shut = false;
    grace = 0;
    List<Cover> all = new ArrayList<>(covers.values());
    covers.clear();
    for (Cover c : all) {
      if (c.a instanceof Lobby) {
        c.off();
        c.a.finish();
        c.a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
      } else if (show && here && c.a == last) c.leave();
      else c.off();
    }
    List<Runnable> now = new ArrayList<>(waiting);
    waiting.clear();
    for (Runnable r : now) main.post(r);
  }

  private void cover(Activity a) {
    if (a instanceof Free || a.isFinishing() || covers.containsKey(a)) return;
    Cover c = null;
    try {
      c = new Cover(a);
      covers.put(a, c);
      c.on();
    } catch (Throwable e) {
      Log.w("duo", "tranca", e);
      open(false);
    }
  }

  // ---- What goes around it -------------------------------------------------------------------------

  /** Away with what Android opens over the screen: its own bar, or the list of the last apps. */
  private void tidy() {
    if (!shut || SystemClock.uptimeMillis() < power || Build.VERSION.SDK_INT > 30) return;
    try {
      app.sendBroadcast(new Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS).putExtra("reason", "tranca"));
    } catch (RuntimeException refused) {
      return; // They have nothing of the app.
    }
  }

  /** Where this app is the first screen, the lock is of the whole tablet: it comes in front of any other app. */
  private void front() {
    if (!shut || here || !Care.home(app) || calling()) return;
    long now = SystemClock.elapsedRealtime();
    if (now - since > 60000) {
      since = now;
      returns = 0;
    }
    if (returns++ > 8) return; // Something else wants the screen just as much. It is not worth a fight.
    try {
      app.startActivity(new Intent(app, Lobby.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS));
    } catch (RuntimeException e) {
      Log.w("duo", "tranca", e);
    }
  }

  private boolean calling() {
    try {
      TelephonyManager t = (TelephonyManager) app.getSystemService(Context.TELEPHONY_SERVICE);
      return t != null && t.getCallState() != TelephonyManager.CALL_STATE_IDLE;
    } catch (RuntimeException e) {
      return false;
    }
  }

  @SuppressWarnings("deprecation")
  private boolean lit() {
    return ((PowerManager) app.getSystemService(Context.POWER_SERVICE)).isScreenOn();
  }

  private final Runnable back = () -> {
    if (shut && !here && lit()) front();
  };

  public void onActivityStarted(Activity a) {
    started.add(a);
    if (shut) cover(a);
  }

  public void onActivityResumed(Activity a) {
    last = a;
    here = true;
    main.removeCallbacks(back);
    if (shut) cover(a);
    Cover c = covers.get(a);
    if (c != null) c.porch.woke();
  }

  public void onActivityPaused(Activity a) {
    here = false;
    left = SystemClock.uptimeMillis();
    if (shut) main.postDelayed(back, 1500);
  }

  public void onActivityStopped(Activity a) {
    started.remove(a);
    if (started.isEmpty() && !shut && on())
      keep.p.edit().putLong("fora", SystemClock.elapsedRealtime()).putLong("ligado", System.currentTimeMillis() - SystemClock.elapsedRealtime()).apply();
  }

  public void onActivityDestroyed(Activity a) {
    started.remove(a);
    sheets.remove(a);
    if (last == a) last = null;
    Cover c = covers.remove(a);
    if (c != null) c.off();
  }

  public void onActivityCreated(Activity a, Bundle b) {}

  public void onActivitySaveInstanceState(Activity a, Bundle b) {}

  // ---- Over one screen -----------------------------------------------------------------------------

  /** The lock in the window of one screen, which meanwhile hears nothing and shows nothing. */
  private final class Cover implements InvocationHandler {
    final Activity a;
    final Window w;
    final Porch porch;
    private final View content;
    private Window.Callback was;
    private boolean bright, on;

    Cover(Activity a) {
      this.a = a;
      w = a.getWindow();
      content = a.findViewById(android.R.id.content);
      porch = new Porch(a, keep, () -> Gate.this.open(true));
    }

    void on() {
      on = true;
      View f = a.getCurrentFocus();
      if (f != null) ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(), 0);
      content.setVisibility(View.INVISIBLE);
      List<Dialog> l = sheets.get(a);
      if (l != null) for (Dialog d : l) if (d.isShowing()) d.hide();
      ((ViewGroup) w.getDecorView()).addView(porch, new FrameLayout.LayoutParams(-1, -1));
      was = w.getCallback();
      w.setCallback((Window.Callback) Proxy.newProxyInstance(Gate.class.getClassLoader(), new Class<?>[] {Window.Callback.class}, this));
      bright = (w.getAttributes().flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0;
      if (bright) w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      Kit.whole(a);
      rest(20000);
      porch.requestFocus();
    }

    /** Everything back in its place, with the lock still on the screen. */
    private void back() {
      if (!on) return;
      on = false;
      if (was != null) w.setCallback(was);
      content.setVisibility(View.VISIBLE);
      if (bright) w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
      rest(-1);
      List<Dialog> l = sheets.get(a);
      if (l != null && !a.isFinishing()) for (Dialog d : new ArrayList<>(l)) if (d.isShowing()) d.show();
    }

    void off() {
      back();
      ViewGroup p = (ViewGroup) porch.getParent();
      if (p != null) p.removeView(porch);
    }

    void leave() {
      back();
      porch.leave(this::off);
    }

    /** How long the screen stays lit with nobody touching it. The one of the lock is short, whatever was chosen for the rest. */
    private void rest(long ms) {
      try {
        WindowManager.LayoutParams p = w.getAttributes();
        WindowManager.LayoutParams.class.getField("userActivityTimeout").setLong(p, ms);
        w.setAttributes(p);
      } catch (Exception unknown) {
        return; // Then it is the one of the tablet.
      }
    }

    public Object invoke(Object me, Method m, Object[] in) throws Throwable {
      String n = m.getName();
      if (on)
        switch (n) {
          case "dispatchKeyEvent": {
            KeyEvent e = (KeyEvent) in[0];
            int k = e.getKeyCode();
            if (k == KeyEvent.KEYCODE_VOLUME_UP || k == KeyEvent.KEYCODE_VOLUME_DOWN || k == KeyEvent.KEYCODE_VOLUME_MUTE) return false;
            if (e.getAction() == KeyEvent.ACTION_UP) porch.key(k);
            return true;
          }
          case "dispatchTouchEvent":
            w.superDispatchTouchEvent((MotionEvent) in[0]);
            return true;
          case "dispatchKeyShortcutEvent":
          case "dispatchTrackballEvent":
          case "dispatchGenericMotionEvent":
            return true;
          case "onSearchRequested":
            return false;
          case "onWindowFocusChanged":
            if (Boolean.FALSE.equals(in[0])) main.postDelayed(Gate.this::tidy, 250);
            break;
        }
      try {
        return m.invoke(was, in);
      } catch (InvocationTargetException e) {
        throw e.getCause();
      }
    }
  }
}
