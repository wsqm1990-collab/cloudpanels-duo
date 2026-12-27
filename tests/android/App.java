package os.cloudpanels.ensaio;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;

/** Só no ensaio: toques com vários dedos (e a palma da mão), que o adb não sabe fazer. */
public final class App extends Application implements Application.ActivityLifecycleCallbacks {
  private Activity now;

  public void onCreate() {
    super.onCreate();
    registerActivityLifecycleCallbacks(this);
    registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context c, Intent i) {
            touch(i.getStringExtra("p"));
          }
        },
        new IntentFilter("duo.toque"));
    registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context c, Intent i) {
            throw new IllegalStateException("queda de ensaio, com um título que não pode aparecer");
          }
        },
        new IntentFilter("duo.queda"));
    // O Android simulado dorme de verdade com a tela apagada, e o computador perde a conversa com ele.
    registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context c, Intent i) {
            ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:ensaio").acquire(180000);
          }
        },
        new IntentFilter("duo.vigia"));
    registerReceiver(
        new BroadcastReceiver() {
          public void onReceive(Context c, Intent i) {
            bare();
          }
        },
        new IntentFilter("duo.mostra"));
  }

  /** As folhas em que se escreve uma senha não deixam tirar foto; no ensaio, as fotos são o que se confere. */
  private void bare() {
    try {
      Class<?> g = Class.forName("android.view.WindowManagerGlobal");
      java.lang.reflect.Field f = g.getDeclaredField("mViews");
      f.setAccessible(true);
      for (Object o : new java.util.ArrayList<Object>((java.util.List<?>) f.get(g.getMethod("getInstance").invoke(null)))) {
        final View v = (View) o;
        final WindowManager.LayoutParams p = (WindowManager.LayoutParams) v.getLayoutParams();
        if ((p.flags & WindowManager.LayoutParams.FLAG_SECURE) == 0) continue;
        p.flags &= ~WindowManager.LayoutParams.FLAG_SECURE;
        // A proibição só cai quando a janela é feita de novo.
        v.setVisibility(View.GONE);
        ((WindowManager) getSystemService(WINDOW_SERVICE)).updateViewLayout(v, p);
        v.postDelayed(() -> v.setVisibility(View.VISIBLE), 150);
      }
    } catch (Exception e) {
      android.util.Log.w("duo", "sem foto desta folha", e);
    }
  }

  /** ms,ação,índice,id:x:y:largura/id:x:y:largura e outra vez depois de um ponto e vírgula. */
  private void touch(String film) {
    final Handler h = new Handler();
    final long start = SystemClock.uptimeMillis() + 30;
    for (final String step : film.split(";")) {
      String[] f = step.split(",");
      final int ms = Integer.parseInt(f[0]), index = Integer.parseInt(f[2]);
      final String[] fingers = f[3].split("/");
      final int action = "DUMC".indexOf(f[1].charAt(0)) >= 0 ? "DUMC".indexOf(f[1].charAt(0)) : (f[1].charAt(0) == 'P' ? 5 : 6) | index << 8;
      h.postAtTime(
          () -> {
            MotionEvent.PointerProperties[] who = new MotionEvent.PointerProperties[fingers.length];
            MotionEvent.PointerCoords[] where = new MotionEvent.PointerCoords[fingers.length];
            for (int i = 0; i < fingers.length; i++) {
              String[] q = fingers[i].split(":");
              who[i] = new MotionEvent.PointerProperties();
              who[i].id = Integer.parseInt(q[0]);
              who[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
              where[i] = new MotionEvent.PointerCoords();
              where[i].x = Float.parseFloat(q[1]);
              where[i].y = Float.parseFloat(q[2]);
              where[i].touchMajor = where[i].touchMinor = Float.parseFloat(q[3]);
              where[i].pressure = 1;
            }
            MotionEvent e =
                MotionEvent.obtain(start, start + ms, action, fingers.length, who, where, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
            if (now != null) now.dispatchTouchEvent(e);
            e.recycle();
          },
          start + ms);
    }
  }

  public void onActivityResumed(Activity a) {
    now = a;
    // A tela do QR e a do link não deixam tirar foto; no ensaio, as fotos são o que se confere.
    a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
  }

  public void onActivityPaused(Activity a) {
    if (now == a) now = null;
  }

  public void onActivityCreated(Activity a, Bundle b) {}

  public void onActivityStarted(Activity a) {}

  public void onActivityStopped(Activity a) {}

  public void onActivitySaveInstanceState(Activity a, Bundle b) {}

  public void onActivityDestroyed(Activity a) {}
}
