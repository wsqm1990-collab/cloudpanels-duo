package os.cloudpanels.cloude;

import android.app.Activity;
import android.content.Context;
import android.os.*;
import android.view.WindowManager;
import java.util.*;

/**
 * Keeps the screen lit while somebody is at work on it, and lets it go when nobody has touched it for long: a drawing left open
 * on the table would take the whole battery.
 */
public final class Awake implements Runnable {
  /** For how long, without a touch; and for how long while the battery is being saved, with the last minute of the window counted in. */
  public static long LONG = 15 * 60000, SHORT = 3 * 60000;

  public interface Busy {
    boolean now();
  }

  private static final Map<Activity, Awake> all = new WeakHashMap<>();
  private final Activity a;
  private final Handler h = new Handler(Looper.getMainLooper());
  private final int times;
  private boolean front, on;
  private long seen;
  /** Whether it is in the middle of something, even with nobody touching it. */
  public Busy busy;
  /** What to do when nobody came for that long. */
  public Runnable over;

  public Awake(Activity a) {
    this(a, 1);
  }

  /** times: how many times longer than usual it waits. */
  public Awake(Activity a, int times) {
    this.a = a;
    this.times = times;
    all.put(a, this);
  }

  /** How long a screen that somebody is reading waits for the next touch. */
  public static long most(Context c) {
    return most(c, 1);
  }

  private static long most(Context c, int times) {
    return Thrift.saving(c, Thrift.REST) ? times * SHORT - Thrift.TOUCH : times * LONG;
  }

  /** It is on the screen. With the tablet locked, it waits for the lock to open. */
  public void come() {
    front = true;
    Gate.when(this::touched);
  }

  /** Somebody is here. */
  public void touched() {
    seen = SystemClock.uptimeMillis();
    if (on || !front || Gate.isShut()) return;
    on = true;
    a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    h.removeCallbacks(this);
    h.postDelayed(this, most(a, times));
  }

  public void run() {
    long left = busy != null && busy.now() ? 30000 : seen + most(a, times) - SystemClock.uptimeMillis();
    if (left > 0) {
      h.postDelayed(this, left);
      return;
    }
    rest();
    if (over != null) over.run();
  }

  private void rest() {
    h.removeCallbacks(this);
    if (!on) return;
    on = false;
    a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  }

  /** It is not on the screen any more. */
  public void leave() {
    front = false;
    rest();
  }

  /** The lock came over this screen, and later it opened. */
  static void covered(Activity a, boolean yes) {
    Awake w = all.get(a);
    if (w == null) return;
    if (yes) w.rest();
    else w.touched();
  }
}
