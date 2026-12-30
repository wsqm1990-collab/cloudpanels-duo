package os.cloudpanels.cloude;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.provider.Settings;
import android.view.*;

/** How bright the screen is, and how warm. */
public final class Light {
  private Light() {}

  static SharedPreferences pref(Context c) {
    return c.getSharedPreferences("sistema", Context.MODE_PRIVATE);
  }

  static boolean may(Context c) {
    return Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(c);
  }

  /** From 0 to 100, in steps the eye sees as equal. */
  public static int get(Context c) {
    int raw = 128;
    if (!may(c)) return pref(c).getInt("luz", 60);
    try {
      raw = Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
    } catch (Settings.SettingNotFoundException e) {
      // As if in the middle.
    }
    return Math.max(0, Math.min(100, (int) Math.round(100 * Math.pow(Math.max(0, raw - 5) / 250.0, 1 / 1.8))));
  }

  private static int raw(int percent) {
    return (int) Math.round(5 + 250 * Math.pow(percent / 100.0, 1.8));
  }

  public static void set(Activity a, int percent, boolean keep) {
    WindowManager.LayoutParams w = a.getWindow().getAttributes();
    w.screenBrightness = raw(percent) / 255f;
    a.getWindow().setAttributes(w);
    if (!keep) return;
    pref(a).edit().putInt("luz", percent).apply();
    if (!may(a)) return;
    try {
      Settings.System.putInt(a.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
      Settings.System.putInt(a.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, raw(percent));
      w.screenBrightness = -1; // Android has it now, and the volume and power keys keep it.
      a.getWindow().setAttributes(w);
    } catch (RuntimeException e) {
      // It stays for this screen only.
    }
  }

  /** The light of the screen is the one that Android keeps, and not one of this screen only. */
  static void free(Activity a) {
    WindowManager.LayoutParams w = a.getWindow().getAttributes();
    if (w.screenBrightness < 0 || !may(a)) return;
    w.screenBrightness = -1;
    a.getWindow().setAttributes(w);
  }

  /** Whether the tablet chooses the light by itself. */
  static boolean auto(Context c) {
    return Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
  }

  /** The light of the whole tablet, with no screen of the app in hand. */
  static void put(Context c, int percent, boolean auto) {
    if (!may(c)) return;
    try {
      Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, raw(percent));
      Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, auto ? Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC : Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
    } catch (RuntimeException e) {
      // It stays as it is.
    }
  }

  /** How long this window stays lit with nobody touching it, in milliseconds. -1: as long as the rest of the tablet. It never makes it longer. */
  static void rest(Window w, long ms) {
    try {
      WindowManager.LayoutParams p = w.getAttributes();
      java.lang.reflect.Field f = WindowManager.LayoutParams.class.getField("userActivityTimeout");
      if (f.getLong(p) == ms) return;
      f.setLong(p, ms);
      w.setAttributes(p);
    } catch (Exception unknown) {
      return; // Then it is the one of the tablet.
    }
  }

  public static int warmth(Context c) {
    return pref(c).getInt("quente", 0);
  }

  public static void warmth(Activity a, int percent) {
    pref(a).edit().putInt("quente", percent).apply();
    warm(a);
  }

  /**
   * Less blue, as in the light of a lamp: black stays black. For screens drawn by the graphics chip;
   * where one paints it is never used, not to change the colours.
   */
  public static void warm(Activity a) {
    View all = a.findViewById(android.R.id.content);
    if (all == null) return;
    float[] t = a instanceof Own && ((Own) a).warms() ? null : tint(a);
    if (t == null || !all.isHardwareAccelerated() && all.isAttachedToWindow()) {
      if (all.getLayerType() != View.LAYER_TYPE_NONE) all.setLayerType(View.LAYER_TYPE_NONE, null);
      return;
    }
    Paint p = new Paint();
    p.setColorFilter(filter(t));
    all.setLayerType(View.LAYER_TYPE_HARDWARE, p);
  }

  /** A screen that is always moving gives the warm light to its own colours: through a filter, all of it would be painted twice. */
  public interface Own {
    /** Whether it does so now; and does it. */
    boolean warms();
  }

  /** Something small over a screen like that, which hardly ever changes: it may go through a filter of its own. */
  public static void small(View v) {
    float[] t = tint(v.getContext());
    if (t == null) {
      if (v.getLayerType() != View.LAYER_TYPE_NONE) v.setLayerType(View.LAYER_TYPE_NONE, null);
      return;
    }
    Paint p = new Paint();
    p.setColorFilter(filter(t));
    v.setLayerType(View.LAYER_TYPE_HARDWARE, p);
  }

  /** The same for all that is in there now, and for whatever comes later. */
  public static void small(ViewGroup in) {
    for (int i = 0; i < in.getChildCount(); i++) small(in.getChildAt(i));
    in.setOnHierarchyChangeListener(
        new ViewGroup.OnHierarchyChangeListener() {
          public void onChildViewAdded(View all, View v) {
            small(v);
          }

          public void onChildViewRemoved(View all, View v) {}
        });
  }

  /** How much is left of the red, of the green and of the blue, from 0 to 1. Null: the light is as it is. */
  public static float[] tint(Context c) {
    float t = warmth(c) / 100f;
    return t == 0 ? null : new float[] {1, 1 - .27f * t, 1 - .68f * t};
  }

  public static ColorFilter filter(float[] t) {
    return new ColorMatrixColorFilter(new float[] {t[0], 0, 0, 0, 0, 0, t[1], 0, 0, 0, 0, 0, t[2], 0, 0, 0, 0, 0, 1, 0});
  }

  /** How long until the screen goes dark by itself, in seconds. */
  public static int rest(Context c) {
    return Settings.System.getInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, 60000) / 1000;
  }

  public static boolean rest(Context c, int seconds) {
    try {
      return may(c) && Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, seconds * 1000);
    } catch (RuntimeException e) {
      return false;
    }
  }

  public static boolean turns(Context c) {
    return Settings.System.getInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 1) != 0;
  }

  public static boolean turns(Context c, boolean yes) {
    try {
      return may(c) && Settings.System.putInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, yes ? 1 : 0);
    } catch (RuntimeException e) {
      return false;
    }
  }
}
