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
  /** A que estava na tela quando ela apagou. */
  private Activity was;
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
    // Para medir o app desde o primeiro instante.
    if (new java.io.File("/data/local/tmp/partida").exists()) {
      work = new Work();
      work.begin();
    }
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
    // Por onde a folha andou enquanto o último filme de toques corria: um ponto para cada quadro da tela.
    hear("duo.rastro", new Ear() {
          void hear(Intent i) {
            setResultData(trail.toString());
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
    hear("duo.trabalho", new Ear() {
          void hear(Intent i) {
            if (work != null) setResultData(work.end());
            work = i.getBooleanExtra("mede", false) ? new Work() : null;
            if (work != null) work.begin();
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

  private static Object get(Object o, String name) throws Exception {
    java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(o);
  }

  /** A folha de desenho, a página de escrever ou a da HQ: a que está na tela. */
  private Object paper() {
    for (String name : new String[] {"slate", "leaf", "reader"})
      try {
        Object it = get(now != null ? now : was, name);
        if (it != null) return name.equals("reader") ? get(it, "paper") : it;
      } catch (Exception e) {
        continue;
      }
    return null;
  }

  private static void put(StringBuilder s, Object it, String... names) {
    for (String n : names)
      try {
        float v = ((Number) get(it, n)).floatValue();
        s.append(n).append('=').append(v).append(';');
      } catch (Exception e) {
        continue;
      }
  }

  /** Como ela está. */
  private String sheet() {
    StringBuilder s = new StringBuilder();
    Object it = paper();
    if (it == null) return "";
    put(s, it, "zoom", "turn", "scale", "ox", "oy", "z", "base", "cx", "cy", "slide");
    try {
      // A página da HQ: o tamanho da figura, e se tudo o que se vê dela já está nítido.
      Object leaf = get(it, "leaf"), pic = get(leaf, "pic");
      int w = ((android.graphics.Bitmap) pic).getWidth(), h = ((android.graphics.Bitmap) pic).getHeight();
      s.append("w=").append(w).append(";h=").append(h).append(';');
      put(s, leaf, "first", "span");
      // Na leitura por quadro: qual deles, e que vista de perto dele.
      put(s, get(it, "this$0"), "which", "part");
      s.append("inteira=").append(get(leaf, "plates") != null ? 1 : 0).append(';');
      Object m = get(it, "mosaic");
      java.lang.reflect.Method f = m.getClass().getDeclaredMethod("whole", leaf.getClass(), float.class);
      f.setAccessible(true);
      s.append("nitida=").append((Boolean) f.invoke(m, leaf, w * ((Number) get(it, "z")).floatValue()) ? 1 : 0).append(';');
    } catch (Exception e) {
      return s.toString();
    }
    return s.toString();
  }

  private final StringBuilder trail = new StringBuilder();

  /** A cada quadro, até este momento: quantos milissegundos depois do começo, e onde está a folha. */
  private void follow(final long start, final long until) {
    trail.setLength(0);
    Choreographer.getInstance()
        .postFrameCallback(
            new Choreographer.FrameCallback() {
              public void doFrame(long nanos) {
                long t = SystemClock.uptimeMillis();
                Object it = paper();
                if (it != null) {
                  trail.append(t - start).append(':');
                  for (String n : new String[] {"z", "cx", "cy", "slide", "zoom", "turn", "ox", "oy"})
                    try {
                      trail.append(((Number) get(it, n)).floatValue()).append(',');
                    } catch (Exception e) {
                      trail.append("-,");
                    }
                  trail.append(' ');
                }
                if (t < until) Choreographer.getInstance().postFrameCallback(this);
              }
            });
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

  /** Quanto a linha principal trabalha de verdade, quadro a quadro, e em que parte do app: o que fazer primeiro para ele ficar mais rápido. */
  private final class Work extends Thread implements Choreographer.FrameCallback {
    private final Thread main = Looper.getMainLooper().getThread();
    private final java.util.Map<String, Integer> where = new java.util.HashMap<>();
    private final java.util.List<float[]> frames = new java.util.ArrayList<>();
    private volatile boolean on = true;
    private long cpu, at;
    private int seen, idle, chip;

    void begin() {
      cpu = android.os.Debug.threadCpuTimeNanos();
      at = System.nanoTime();
      Choreographer.getInstance().postFrameCallback(this);
      setPriority(MAX_PRIORITY);
      start();
    }

    public void doFrame(long nanos) {
      long c = android.os.Debug.threadCpuTimeNanos(), t = System.nanoTime();
      frames.add(new float[] {(c - cpu) / 1e6f, (t - at) / 1e6f});
      cpu = c;
      at = t;
      if (on) Choreographer.getInstance().postFrameCallback(this);
    }

    public void run() {
      while (on) {
        SystemClock.sleep(2);
        StackTraceElement[] s = main.getStackTrace();
        if (s.length == 0) continue;
        seen++;
        if (s[0].getMethodName().equals("nativePollOnce")) {
          idle++;
          continue;
        }
        StringBuilder k = new StringBuilder();
        int n = 0;
        for (StackTraceElement e : s)
          if (e.getClassName().startsWith("os.cloudpanels.") && !e.getClassName().contains("App$Work") && n++ < 3) k.append(n > 1 ? " < " : "").append(e.getClassName().replaceAll(".*\\.", "")).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
        String top = s[0].getClassName().replaceAll(".*\\.", "") + "." + s[0].getMethodName();
        // O chip gráfico deste computador é de mentira, e o tempo dele não diz nada do tablet.
        if (s[0].getClassName().startsWith("com.google.android.gles_jni") || s[0].getClassName().endsWith(".GLES20Canvas") && s[0].getMethodName().matches("nFinish|nDrawDisplayList|nPrepare.*|nFlush.*|nCallDrawGL.*|nInvokeFunctors|nBuildTextureLayers|nInit.*")) {
          chip++;
          continue;
        }
        String key = n == 0 ? "android: " + (s.length > 1 ? s[1].getClassName().replaceAll(".*\\.", "") + "." + s[1].getMethodName() + " > " : "") + top : k + (s[0].getClassName().startsWith("os.cloudpanels.") ? "" : " > " + top);
        Integer c = where.get(key);
        where.put(key, c == null ? 1 : c + 1);
      }
    }

    String end() {
      on = false;
      try {
        join(2000); // Ela ainda pode estar anotando a última.
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      float all = 0, worst = 0;
      int slow = 0, busy = 0;
      for (float[] f : frames) {
        all += f[0];
        worst = Math.max(worst, f[0]);
        if (f[0] > 1) busy++;
        if (f[1] > 25) slow++;
      }
      java.util.List<String> keys = new java.util.ArrayList<>(where.keySet());
      java.util.Collections.sort(keys, (x, y) -> where.get(y) - where.get(x));
      StringBuilder s = new StringBuilder();
      s.append(String.format(java.util.Locale.ROOT, "quadros=%d;trabalho=%.0f;com=%d;pior=%.1f;lentos=%d;vezes=%d;chip=%d", frames.size(), all, busy, worst, slow, Math.max(1, seen - idle - chip), chip));
      for (int i = 0; i < Math.min(16, keys.size()); i++) s.append("|").append(where.get(keys.get(i))).append(' ').append(keys.get(i));
      return s.toString().replace('"', '\'');
    }
  }

  private Work work;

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
    follow(start, start + Integer.parseInt(film.substring(film.lastIndexOf(';') + 1).split(",")[0]) + 700);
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
    now = was = a;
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

  public void onActivityDestroyed(Activity a) {
    if (was == a) was = null;
  }
}
