package os.cloudpanels.ensaio;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import os.cloudpanels.cloude.Awake;
import os.cloudpanels.cloude.Radio;
import os.cloudpanels.cloude.Thrift;

/** Só no ensaio: toques com vários dedos (e a palma da mão), que o adb não sabe fazer. */
public final class App extends os.cloudpanels.cloude.App implements Application.ActivityLifecycleCallbacks {
  private Activity now;
  /** O processo do jogo, que só responde quando é ele que está na tela, e aí responde antes do outro. */
  private boolean apart;

  private abstract class Ear extends BroadcastReceiver {
    abstract void hear(Intent i);

    public void onReceive(Context c, Intent i) {
      if (apart && now == null) return;
      hear(i);
      if (apart && isOrderedBroadcast()) abortBroadcast();
    }
  }

  private void hear(String what, Ear e) {
    IntentFilter f = new IntentFilter(what);
    if (apart) f.setPriority(10);
    registerReceiver(e, f);
  }

  /** Os ensaios são em português, a não ser que /data/local/tmp/idioma peça outro, ou "como veio": sem nenhum escolhido. */
  protected void attachBaseContext(Context c) {
    String ask = line("/data/local/tmp/idioma");
    SharedPreferences p = c.getSharedPreferences("lingua", 0);
    if (!"como veio".equals(ask) && !p.contains("qual")) p.edit().putString("qual", ask == null ? "pt" : ask).commit();
    super.attachBaseContext(c);
  }

  private static String line(String file) {
    try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(file))) {
      return in.readLine();
    } catch (java.io.IOException e) {
      return null;
    }
  }

  public void onCreate() {
    super.onCreate();
    // O processo que só abre o app de novo não ouve os ensaios, nem o que procura as capas dos jogos.
    String me = String.valueOf(line("/proc/self/cmdline"));
    if (me.contains(":outra") || me.contains(":capas")) return;
    apart = me.contains(":jogo");
    os.cloudpanels.play.Motor.put(this);
    thrift();
    registerActivityLifecycleCallbacks(this);
    Thread eye = new Thread(this::stalls, "olheiro");
    eye.setPriority(Thread.MAX_PRIORITY);
    eye.start();
    hear("duo.toque", new Ear() {
          void hear(Intent i) {
            String p = i.getStringExtra("p");
            if (p == null)
              try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader(i.getStringExtra("f")))) {
                p = in.readLine();
              } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
              }
            touch(p, i.getBooleanExtra("topo", false) ? top() : null);
          }
        });
    hear("duo.tecla", new Ear() {
          void hear(Intent i) {
            keys(i.getStringExtra("p"));
          }
        });
    hear("duo.eixos", new Ear() {
          void hear(Intent i) {
            sticks(i.getStringExtra("p"));
          }
        });
    hear("duo.queda", new Ear() {
          void hear(Intent i) {
            throw new IllegalStateException("queda de ensaio, com um título que não pode aparecer");
          }
        });
    hear("duo.folha", new Ear() {
          void hear(Intent i) {
            setResultData(sheet());
          }
        });
    hear("duo.textos", new Ear() {
          void hear(Intent i) {
            StringBuilder s = new StringBuilder();
            for (View v : windows()) words(v, s);
            setResultData(s.toString().replace('\n', ' '));
          }
        });
    hear("duo.cabe", new Ear() {
          void hear(Intent i) {
            StringBuilder s = new StringBuilder();
            View v = top();
            if (v != null) fits(v, s);
            setResultData(s.toString().replace('\n', ' '));
          }
        });
    // O Android simulado dorme de verdade com a tela apagada, e o computador perde a conversa com ele. O processo do jogo
    // acaba quando ela apaga: quem segura é o outro.
    if (!apart) hear("duo.vigia", new Ear() {
          void hear(Intent i) {
            ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:ensaio").acquire(180000);
          }
        });
    hear("duo.trava", new Ear() {
          void hear(Intent i) {
            travada(i.getIntExtra("ms", 4000));
          }
        });
    hear("duo.mostra", new Ear() {
          void hear(Intent i) {
            bare();
          }
        });
  }

  /** As duas alavancas de um controle: "x y z rz", de -1 a 1. Este Android não deixa ligar um: elas chegam com o nome de outro aparelho. */
  private void sticks(String s) {
    String[] v = s.split(" ");
    int[] axes = {MotionEvent.AXIS_X, MotionEvent.AXIS_Y, MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ};
    MotionEvent.PointerProperties p = new MotionEvent.PointerProperties();
    MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
    for (int i = 0; i < 4; i++) c.setAxisValue(axes[i], Float.parseFloat(v[i]));
    long t = SystemClock.uptimeMillis();
    MotionEvent e = MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE, 1, new MotionEvent.PointerProperties[] {p}, new MotionEvent.PointerCoords[] {c}, 0, 0, 1, 1, InputDevice.getDeviceIds()[0], 0, InputDevice.SOURCE_JOYSTICK, 0);
    now.dispatchGenericMotionEvent(e);
    e.recycle();
  }

  /** O Bluetooth de mentira. */
  private boolean blue;

  /** A economia de bateria: ninguém espera dez minutos num ensaio, e este Android não tem Bluetooth. */
  private void thrift() {
    String s = line("/data/local/tmp/economia");
    if (s != null) {
      String[] n = s.trim().split(" ");
      Thrift.NAP = Long.parseLong(n[0]);
      Thrift.ALONE = Long.parseLong(n[1]);
      Thrift.TOUCH = Long.parseLong(n[2]);
      Awake.SHORT = Long.parseLong(n[3]);
      Awake.LONG = Long.parseLong(n[4]);
    }
    if (apart) return;
    Thrift.blue = new Thrift.Switch() {
          public boolean on() {
            return blue;
          }

          public boolean turn(boolean yes) {
            blue = yes;
            return true;
          }
        };
    hear("duo.radios", new Ear() {
          void hear(Intent i) {
            if (i.hasExtra("wifi")) Radio.turn(App.this, i.getStringExtra("wifi").equals("1"));
            if (i.hasExtra("azul")) {
              blue = i.getStringExtra("azul").equals("1");
              android(new Intent("android.bluetooth.adapter.action.STATE_CHANGED").putExtra("android.bluetooth.adapter.extra.STATE", blue ? 12 : 10));
            }
            if (i.hasExtra("controle")) android(new Intent("android.bluetooth.device.action.ACL_" + (i.getStringExtra("controle").equals("1") ? "CONNECTED" : "DISCONNECTED")));
            setResultData("wifi=" + (Radio.on(App.this) ? 1 : 0) + " azul=" + (blue ? 1 : 0));
          }
        });
  }

  /** O que o Android diria à economia num tablet com Bluetooth. Dito a todos, derruba a barra deste, que não tem. */
  private static void android(Intent i) {
    try {
      java.lang.reflect.Field one = Thrift.class.getDeclaredField("one");
      one.setAccessible(true);
      java.lang.reflect.Method hear = Thrift.class.getDeclaredMethod("hear", Intent.class);
      hear.setAccessible(true);
      if (one.get(null) != null) hear.invoke(one.get(null), i);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** Como está a folha de desenho, ou a página de escrever, que está na tela. */
  private String sheet() {
    StringBuilder s = new StringBuilder();
    for (String name : new String[] {"slate", "leaf"})
      try {
        java.lang.reflect.Field f = now.getClass().getDeclaredField(name);
        f.setAccessible(true);
        Object it = f.get(now);
        for (String n : new String[] {"zoom", "turn", "scale", "ox", "oy"})
          try {
            java.lang.reflect.Field g = it.getClass().getDeclaredField(n);
            g.setAccessible(true);
            s.append(n).append('=').append(g.getFloat(it)).append(';');
          } catch (NoSuchFieldException e) {
            continue;
          }
      } catch (Exception e) {
        continue;
      }
    return s.toString();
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

  /** A tela sem responder de propósito, para ver se o app anota. */
  private static void travada(long ms) {
    SystemClock.sleep(ms);
  }

  private volatile long heard;

  /** Quanto tempo a linha principal ficou sem responder, e em que parte do app ela estava: vai para o logcat. */
  private void stalls() {
    final Handler main = new Handler(Looper.getMainLooper());
    Thread it = Looper.getMainLooper().getThread();
    while (true) {
      final long asked = SystemClock.uptimeMillis();
      heard = 0;
      main.post(() -> heard = SystemClock.uptimeMillis());
      java.util.Map<String, Integer> where = new java.util.HashMap<>();
      int seen = 0;
      while (heard == 0) {
        SystemClock.sleep(seen == 0 ? 60 : 120);
        if (heard != 0 || SystemClock.uptimeMillis() - asked < 250) continue;
        seen++;
        StringBuilder s = new StringBuilder();
        int n = 0;
        StackTraceElement[] all = it.getStackTrace();
        if (all.length > 0 && !all[0].getClassName().startsWith("os.")) s.append(all[0].getClassName().replaceAll(".*\\.", "")).append('.').append(all[0].getMethodName()).append(" < ");
        for (StackTraceElement e : all)
          if (e.getClassName().startsWith("os.cloudpanels.") && n++ < 5) s.append(e.getClassName().replaceAll(".*\\.", "")).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber()).append(" < ");
        String k = n == 0 ? all.length == 0 ? "?" : s + all[Math.min(all.length - 1, 1)].getClassName() + "." + all[Math.min(all.length - 1, 1)].getMethodName() : s.toString();
        Integer c = where.get(k);
        where.put(k, c == null ? 1 : c + 1);
      }
      long took = heard - asked;
      if (took >= 400) {
        java.util.List<String> keys = new java.util.ArrayList<>(where.keySet());
        java.util.Collections.sort(keys, (x, y) -> where.get(y) - where.get(x));
        StringBuilder s = new StringBuilder("PAROU " + took + " ms");
        for (int i = 0; i < Math.min(4, keys.size()); i++) s.append("\n  ").append(where.get(keys.get(i))).append(" de ").append(seen).append(": ").append(keys.get(i));
        android.util.Log.w("duo-parou", s.toString());
      }
      SystemClock.sleep(80);
    }
  }

  /** A janela que está por cima, seja da tela ou de um aviso aberto sobre ela. */
  private static java.util.List<View> windows() {
    java.util.List<View> out = new java.util.ArrayList<>();
    try {
      Class<?> g = Class.forName("android.view.WindowManagerGlobal");
      java.lang.reflect.Field f = g.getDeclaredField("mViews");
      f.setAccessible(true);
      Object all = f.get(g.getMethod("getInstance").invoke(null));
      for (Object o : new java.util.ArrayList<Object>((java.util.List<?>) all)) out.add((View) o);
    } catch (Exception e) {
      android.util.Log.w("duo", "sem janela", e);
    }
    return out;
  }

  private static View top() {
    View best = null;
    for (View v : windows()) if (v.hasWindowFocus()) best = v;
    return best;
  }

  /** O que não coube no lugar que tem: com reticências, com uma linha a mais ou com uma palavra partida. */
  private static void fits(View v, StringBuilder s) {
    if (v.getVisibility() != View.VISIBLE) return;
    if (v instanceof android.widget.TextView && !(v instanceof android.widget.EditText) && v.getGlobalVisibleRect(new android.graphics.Rect())) {
      android.widget.TextView t = (android.widget.TextView) v;
      android.text.Layout l = t.getLayout();
      CharSequence x = l == null ? "" : l.getText();
      String why = "";
      float wide = 0;
      for (int i = 0; l != null && i < l.getLineCount(); i++) {
        wide = Math.max(wide, l.getLineMax(i));
        int e = l.getLineEnd(i);
        if (l.getEllipsisCount(i) > 0) why = "reticências";
        else if (e > 0 && e < x.length() && Character.isLetter(x.charAt(e - 1)) && Character.isLetter(x.charAt(e))) why = "palavra partida";
      }
      int w = t.getWidth() - t.getCompoundPaddingLeft() - t.getCompoundPaddingRight(), h = t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom();
      if (l != null && l.getHeight() > h + 3) why += " altura " + l.getHeight() + " em " + h;
      if (l != null && wide > w + 3) why += " largura " + Math.round(wide) + " em " + w;
      if (!why.isEmpty()) s.append(why.trim()).append(": ").append(t.getText()).append('|');
    }
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) fits(((ViewGroup) v).getChildAt(i), s);
  }

  /** O que está escrito numa janela, mesmo que ela não pare de mudar. */
  private static void words(View v, StringBuilder s) {
    if (v.getVisibility() != View.VISIBLE) return;
    CharSequence t = v instanceof android.widget.TextView ? ((android.widget.TextView) v).getText() : null;
    if (t == null || t.length() == 0) t = v instanceof android.widget.TextView ? ((android.widget.TextView) v).getHint() : null;
    if (t != null && t.length() > 0) s.append(t).append('|');
    if (v.getContentDescription() != null) s.append(v.getContentDescription()).append('|');
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) words(((ViewGroup) v).getChildAt(i), s);
  }

  /** ms,tecla,1 ou 0 e outra vez depois de um ponto e vírgula: como se viessem de um controle, para a janela que está por cima. */
  private static void keys(String film) {
    int id = 0;
    for (int d : InputDevice.getDeviceIds()) if (d > 0 && (id == 0 || (InputDevice.getDevice(d).getSources() & InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD)) id = d;
    final int device = id;
    final Handler h = new Handler();
    final long start = SystemClock.uptimeMillis() + 20;
    for (String step : film.split(";")) {
      String[] f = step.split(",");
      final int ms = Integer.parseInt(f[0]), code = Integer.parseInt(f[1]);
      final boolean down = f[2].equals("1");
      h.postAtTime(
          () -> {
            View v = top();
            if (v != null) v.dispatchKeyEvent(new KeyEvent(start + ms, start + ms, down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, code, 0, 0, device, 0, 0, InputDevice.SOURCE_GAMEPAD));
          },
          start + ms);
    }
  }

  /** ms,ação,índice,id:x:y:largura/id:x:y:largura e outra vez depois de um ponto e vírgula. */
  private void touch(String film, final View top) {
    final int[] at = new int[2];
    if (top != null) top.getLocationOnScreen(at);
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
              where[i].x = Float.parseFloat(q[1]) - at[0];
              where[i].y = Float.parseFloat(q[2]) - at[1];
              where[i].touchMajor = where[i].touchMinor = Float.parseFloat(q[3]);
              where[i].pressure = 1;
            }
            MotionEvent e =
                MotionEvent.obtain(start, start + ms, action, fingers.length, who, where, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
            if (top != null) top.dispatchTouchEvent(e);
            else if (now != null) now.dispatchTouchEvent(e);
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
