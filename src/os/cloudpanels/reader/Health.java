package os.cloudpanels.reader;

import android.app.*;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.Clock;
import os.cloudpanels.cloude.Gate;
import os.cloudpanels.cloude.T;
import os.cloudpanels.cloude.Thrift;

/**
 * The numbers of the maintenance screen: speed, memory and room. Nothing about what is read: no
 * titles, no folders, no addresses.
 */
public final class Health {
  public interface Said {
    void said(String mega, String account);
  }

  private Health() {}

  /** Pairs: what, and how much. Not on the main thread: the card may be slow to answer. */
  public static List<String[]> lines(Context c) {
    List<String[]> out = new ArrayList<>();
    Runtime r = Runtime.getRuntime();
    long mb = ArchiveIndex.MB;
    out.add(new String[] {T.s("App memory"), T.s("{0} of {1} MB", (r.totalMemory() - r.freeMemory()) / mb, r.maxMemory() / mb)});
    out.add(new String[] {T.s("Free on the tablet"), Links.size(c.getFilesDir().getUsableSpace())});
    Saver.Room room = Saver.room(c, 0);
    out.add(new String[] {T.s("Free on the card"), room != null && room.card ? Links.size(room.free) : T.s("no card")});
    long saved = 0;
    int n = 0;
    for (Saver.Copy k : Saver.copies(c)) {
      saved += k.size;
      n++;
    }
    out.add(new String[] {T.s("Saved comics"), n == 0 ? T.s("none") : n + "   ·   " + Links.size(saved)});
    long[] books = os.cloudpanels.books.Latest.kept(c);
    out.add(new String[] {T.s("Saved books"), books[0] == 0 ? T.s("none") : books[0] + "   ·   " + Links.size(books[1])});
    out.add(new String[] {T.s("Kept for fast opening"), Links.size(new Stash(c).size() + Bale.size(c) + Tomes.size(c))});
    String speed = Meter.speed();
    if (!speed.isEmpty()) out.add(new String[] {T.s("MEGA speed"), speed});
    for (String[] l : Meter.lines()) out.add(new String[] {l[0], T.s("{0}   ·   up to {1}", l[1], l[2])});
    for (String[] l : os.cloudpanels.play.Pace.lines(c)) out.add(new String[] {T.s("Speed of the {0}", l[0]), l[1]});
    out.add(new String[] {T.s("Battery saving"), Thrift.told(c)});
    File fall = file(c);
    if (fall.isFile()) out.add(new String[] {T.s("Closed by itself on"), T.when(fall.lastModified(), false)});
    return out;
  }

  // ---- When the app closes by itself ---------------------------------------------------

  private static final long EARLY = 25000;
  private static boolean watching, calm;

  private static File file(Context c) {
    return new File(c.getFilesDir(), "queda.txt");
  }

  /** Wherever the app can begin. If something makes it close, where in the code is written down. */
  public static synchronized void watch(Context c) {
    if (watching) return;
    watching = true;
    final Context app = c.getApplicationContext();
    Clock.mend(app);
    if (app instanceof Application) {
      Eye eye = new Eye(app);
      ((Application) app).registerActivityLifecycleCallbacks(eye);
      if (c instanceof Activity) eye.onActivityStarted((Activity) c); // This one is already on its way.
      eye.start();
    }
    final SharedPreferences p = app.getSharedPreferences("saude", Context.MODE_PRIVATE);
    final long start = SystemClock.elapsedRealtime();
    final Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
    calm = p.getInt("cedo", 0) >= 2;
    String left = p.getString("mesa", null);
    if (left != null) {
      int times = left.equals(p.getString("mesaCaiu", "")) ? p.getInt("mesaVezes", 0) : 0;
      if (!p.getBoolean("disse", false)) {
        try {
          Stash.write(file(app), (T.s("{0}\nwithout warning, with a drawing or a notebook on the screen: drawing engine, memory or battery\n", head(app))).getBytes("UTF-8"));
        } catch (Exception full) {
          // It is only a note.
        }
      }
      p.edit().remove("mesa").putString("mesaCaiu", left).putInt("mesaVezes", times + 1).commit();
    }
    if (p.contains("disse")) p.edit().remove("disse").commit();
    Thread.setDefaultUncaughtExceptionHandler(
        (t, e) -> {
          try {
            long open = SystemClock.elapsedRealtime() - start;
            p.edit().putInt("cedo", open < EARLY ? p.getInt("cedo", 0) + 1 : 0).putBoolean("disse", true).commit();
            Stash.write(file(app), told(app, t, e, open).getBytes("UTF-8"));
          } catch (Throwable nothing) {
            // It is closing anyway.
          }
          if (system != null) system.uncaughtException(t, e);
        });
    new Handler(Looper.getMainLooper()).postDelayed(() -> p.edit().putInt("cedo", 0).apply(), EARLY);
    Gate.watch(app);
    Thrift.watch(app);
  }

  /** How many times in a row it closed by itself right after opening. */
  public static int falls(Context c) {
    return c.getSharedPreferences("saude", Context.MODE_PRIVATE).getInt("cedo", 0);
  }

  /**
   * The drawing engine is not Java: if it fails, the app closes and nobody up here hears it. So what is
   * open is written down while it is on the screen, and the next start finds the note still there.
   * Null: it went out by the door.
   */
  public static void at(Context c, String what) {
    SharedPreferences.Editor e = c.getSharedPreferences("saude", Context.MODE_PRIVATE).edit();
    if (what != null) e.putString("mesa", what);
    else e.remove("mesa").remove("mesaCaiu").remove("mesaVezes");
    e.apply();
  }

  /** The app closed by itself with this one open, the last two times. */
  public static boolean stuck(Context c, String what) {
    SharedPreferences p = c.getSharedPreferences("saude", Context.MODE_PRIVATE);
    return p.getInt("mesaVezes", 0) >= 2 && what.equals(p.getString("mesaCaiu", ""));
  }

  /** It closed by itself twice in a row, right after opening: now nothing starts without being asked. */
  public static boolean calm() {
    return calm;
  }

  /** The last time it closed by itself, to be shown to who takes care of the app. Null: never. */
  public static String fall(Context c) {
    byte[] b = file(c).isFile() ? Stash.read(file(c)) : null;
    return b == null ? null : new String(b, java.nio.charset.Charset.forName("UTF-8"));
  }

  public static void forget(Context c) {
    file(c).delete();
  }

  /** Kinds of error and places in the code. Never the messages: they could carry a title or a folder. */
  private static String told(Context c, Thread t, Throwable e, long open) {
    StringBuilder s = new StringBuilder(head(c));
    Runtime r = Runtime.getRuntime();
    s.append(T.s("\nopen for ")).append(open / 1000).append(T.s(" s   memory ")).append((r.totalMemory() - r.freeMemory()) / ArchiveIndex.MB);
    s.append(T.s(" of ")).append(r.maxMemory() / ArchiveIndex.MB).append(T.s(" MB   line ")).append(t.getName()).append('\n');
    for (int depth = 0; e != null && depth < 4; depth++, e = e.getCause()) {
      s.append(depth == 0 ? "\n" : T.s("\ncause: ")).append(e.getClass().getName()).append('\n');
      StackTraceElement[] at = e.getStackTrace();
      for (int i = 0; i < Math.min(12, at.length); i++)
        s.append(' ').append(at[i].getClassName().replace("os.cloudpanels.", "")).append('.').append(at[i].getMethodName()).append(':').append(at[i].getLineNumber()).append('\n');
    }
    return s.toString();
  }

  // ---- When the screen stops answering ----------------------------------------------------

  /** After so long without an answer it is written down. Android itself complains at five seconds. */
  private static final long SLOW = 2500;
  private static final int KEPT = 4;

  private static File stops(Context c) {
    return new File(c.getFilesDir(), "paradas.txt");
  }

  /** The last times that the screen stopped answering, the newest first, to be shown to who takes care of the app. */
  public static String stopped(Context c) {
    byte[] b = stops(c).isFile() ? Stash.read(stops(c)) : null;
    return b == null || b.length == 0 ? null : new String(b, java.nio.charset.Charset.forName("UTF-8"));
  }

  public static void restart(Context c) {
    stops(c).delete();
  }

  private static final String BETWEEN = "\n\n———\n\n";

  /** old: the ones from before this one. */
  private static void write(Context c, String now, String old) {
    StringBuilder s = new StringBuilder(now);
    int n = 1;
    if (old != null) for (String x : old.split(BETWEEN)) if (n++ < KEPT) s.append(BETWEEN).append(x);
    try {
      Stash.write(stops(c), s.toString().getBytes("UTF-8"));
    } catch (UnsupportedEncodingException never) {
    }
  }

  /**
   * Asks the main thread, now and then, whether it is there. When it takes too long, where in the code it is gets written
   * down at once, before Android closes the app. Only the names of the parts of the app, as when it falls.
   */
  private static final class Eye extends Thread implements Application.ActivityLifecycleCallbacks {
    private final Context app;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Set<Activity> seen = Collections.newSetFromMap(new IdentityHashMap<Activity, Boolean>());
    private volatile long heard;
    private volatile String on = "";

    Eye(Context app) {
      super("olheiro");
      this.app = app;
      setDaemon(true);
    }

    public void run() {
      try {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        complained();
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_FOREGROUND);
        while (true) {
          synchronized (seen) {
            while (seen.isEmpty()) seen.wait();
          }
          heard = 0;
          long asked = SystemClock.uptimeMillis();
          main.post(() -> heard = SystemClock.uptimeMillis());
          while (heard == 0 && SystemClock.uptimeMillis() - asked < SLOW) SystemClock.sleep(300);
          if (heard == 0) stopped(asked);
          SystemClock.sleep(1200);
        }
      } catch (InterruptedException | RuntimeException enough) {
        // It goes on without being watched.
      }
    }

    private void stopped(long asked) {
      final Thread it = main.getLooper().getThread();
      String old = Health.stopped(app), first = head(app);
      Map<String, Integer> where = new LinkedHashMap<>();
      long[] cpu = cpu();
      String others = others(it);
      int looks = 0;
      while (heard == 0 && SystemClock.uptimeMillis() - asked < 180000) {
        String at = at(it);
        Integer n = where.get(at);
        where.put(at, n == null ? 1 : n + 1);
        if (looks == 0 || looks == 7 || looks % 40 == 39) write(app, told(first, asked, false, where, looks + 1, cpu, others), old);
        looks++;
        SystemClock.sleep(250);
      }
      write(app, told(first, asked, heard != 0, where, looks, cpu, others), old);
    }

    private String told(String first, long asked, boolean over, Map<String, Integer> where, int looks, long[] before, String others) {
      long ms = (over ? heard : SystemClock.uptimeMillis()) - asked;
      Runtime r = Runtime.getRuntime();
      long[] now = cpu();
      StringBuilder s = new StringBuilder(first);
      s.append(T.s("\nscreen ")).append(on).append(T.s("   not responding for ")).append(String.format(Locale.US, "%.1f s", ms / 1000f)).append(over ? "" : T.s(", and still stuck"));
      s.append(T.s("\nmemory ")).append((r.totalMemory() - r.freeMemory()) / ArchiveIndex.MB).append(T.s(" of ")).append(r.maxMemory() / ArchiveIndex.MB).append(T.s(" MB   tablet free ")).append(free()).append(" MB");
      if (now[1] > before[1]) s.append(T.s("   processor: app ")).append(100 * (now[0] - before[0]) / (now[1] - before[1])).append(T.s("%, everything ")).append(100 * (now[2] - before[2]) / (now[1] - before[1])).append('%');
      s.append('\n');
      List<Map.Entry<String, Integer>> all = new ArrayList<>(where.entrySet());
      Collections.sort(all, (x, y) -> y.getValue() - x.getValue());
      for (int i = 0; i < Math.min(4, all.size()); i++) s.append('\n').append(all.get(i).getValue()).append(T.s(" of ")).append(looks).append(": ").append(all.get(i).getKey());
      return s.append(others).toString();
    }

    /** What the main thread is doing: what of Android it is in, and which parts of the app asked for it. */
    private static String at(Thread t) {
      StackTraceElement[] all = t.getStackTrace();
      StringBuilder s = new StringBuilder(t.getState() == State.RUNNABLE ? "" : t.getState() + " ");
      int mine = 0;
      for (int i = 0; i < all.length && mine < 7; i++) {
        boolean ours = all[i].getClassName().startsWith("os.cloudpanels.");
        if (all[i].getClassName().contains("$$") || !ours && i > 1) continue;
        if (ours) mine++;
        s.append(s.length() == 0 || s.charAt(s.length() - 1) == ' ' ? "" : " < ").append(all[i].getClassName().replaceAll("^(os\\.cloudpanels\\.|java\\.|android\\.)", "")).append('.').append(all[i].getMethodName());
        if (ours) s.append(':').append(all[i].getLineNumber());
      }
      return s.length() == 0 ? "?" : s.toString();
    }

    /** What else is working in the app at that moment. */
    private static String others(Thread main) {
      StringBuilder s = new StringBuilder();
      int n = 0;
      for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
        Thread t = e.getKey();
        if (t == main || t == Thread.currentThread() || n > 9) continue;
        String where = "";
        for (StackTraceElement x : e.getValue()) if (where.isEmpty() && x.getClassName().startsWith("os.cloudpanels.") && !x.getClassName().contains("$$")) where = x.getClassName().replace("os.cloudpanels.", "") + "." + x.getMethodName() + ":" + x.getLineNumber();
        if (where.isEmpty()) continue;
        s.append(n++ == 0 ? T.s("\n\nat the same time:") : "").append("\n").append(t.getName()).append(' ').append(t.getState()).append(' ').append(where);
      }
      return s.toString();
    }

    private long free() {
      ActivityManager.MemoryInfo m = new ActivityManager.MemoryInfo();
      ((ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
      return m.availMem / ArchiveIndex.MB;
    }

    /** What this app used of the processor, all that there was of it, and what everybody used. */
    private static long[] cpu() {
      long[] out = new long[3];
      try {
        String[] mine = first("/proc/self/stat").replaceAll("^.*\\) ", "").split(" "), all = first("/proc/stat").trim().split(" +");
        out[0] = Long.parseLong(mine[11]) + Long.parseLong(mine[12]);
        for (int i = 1; i < Math.min(9, all.length); i++) {
          out[1] += Long.parseLong(all[i]);
          if (i != 4 && i != 5) out[2] += Long.parseLong(all[i]);
        }
      } catch (IOException | RuntimeException hidden) {
        return new long[3]; // Newer Androids do not say.
      }
      return out;
    }

    private static String first(String file) throws IOException {
      try (BufferedReader in = new BufferedReader(new FileReader(file), 1024)) {
        String s = in.readLine();
        if (s == null) throw new IOException(file);
        return s;
      }
    }

    // The last complaint of Android itself about this app, from before there was somebody watching.

    private void complained() {
      File f = new File("/data/anr/traces.txt");
      SharedPreferences p = app.getSharedPreferences("saude", Context.MODE_PRIVATE);
      if (f.lastModified() == p.getLong("reclamou", 0) || !f.canRead() || f.length() > 8L * ArchiveIndex.MB) return;
      p.edit().putLong("reclamou", f.lastModified()).apply();
      try (BufferedReader in = new BufferedReader(new FileReader(f), 32768)) {
        String told = complaint(in, app.getPackageName());
        if (told != null) write(app, T.s("Android notice {0}", told), Health.stopped(app));
      } catch (IOException | RuntimeException unreadable) {
        // It was only to know more.
      }
    }

    public void onActivityStarted(Activity a) {
      Clock.mend(a);
      on = a.getClass().getSimpleName();
      synchronized (seen) {
        seen.add(a);
        seen.notifyAll();
      }
    }

    public void onActivityStopped(Activity a) {
      synchronized (seen) {
        seen.remove(a);
      }
    }

    public void onActivityResumed(Activity a) {
      on = a.getClass().getSimpleName();
    }

    public void onActivityCreated(Activity a, Bundle b) {}

    public void onActivityPaused(Activity a) {}

    public void onActivitySaveInstanceState(Activity a, Bundle b) {}

    public void onActivityDestroyed(Activity a) {
      onActivityStopped(a);
    }
  }

  /** Of the notes that Android keeps when an app does not answer: what this one was doing. Null: it says nothing of it. */
  static String complaint(BufferedReader in, String name) throws IOException {
    StringBuilder out = null, one = null;
    String when = "", line;
    boolean mine = false;
    int lines = 0, threads = 0;
    while ((line = in.readLine()) != null) {
      if (line.startsWith("----- pid")) {
        when = line.replaceAll("^.* at (\\S+ \\S+).*$", "$1");
        if (out != null) break;
      } else if (line.startsWith("Cmd line:")) {
        mine = line.substring(9).trim().equals(name);
        if (mine) out = new StringBuilder(when).append('\n');
      } else if (mine && line.startsWith("\"")) {
        boolean main = line.startsWith("\"main\"");
        String[] words = line.split(" ");
        one = new StringBuilder("\n").append(line.replaceAll("^\"([^\"]*)\".*$", "$1")).append(' ').append(words[words.length - 1]);
        lines = main ? 22 : 5;
      } else if (mine && one != null && line.trim().isEmpty()) {
        if ((one.indexOf("os.cloudpanels.") >= 0 || one.indexOf("\nmain ") == 0) && threads++ < 10) out.append(one.toString().replace("os.cloudpanels.", ""));
        one = null;
      } else if (one != null && lines > 0 && (line.startsWith("  at ") || line.startsWith("  - waiting"))) {
        one.append('\n').append(line.replaceAll("^  at ", " ").replaceAll("\\([A-Za-z0-9_$]+\\.java:(\\d+)\\)", ":$1").replaceAll("\\((Native Method|Unknown Source|SourceFile)\\)", ""));
        lines--;
      }
    }
    return out == null ? null : out.toString().trim();
  }

  private static String head(Context c) {
    String version = "?";
    try {
      version = "" + c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
    } catch (Exception unknown) {
      // It goes without.
    }
    return T.s("{0}   version {1}   Android {2}   {3}", T.when(System.currentTimeMillis(), true), version, Build.VERSION.RELEASE, Build.MODEL);
  }

  /** Whether MEGA and the sync account answer from here. Nothing is sent. */
  public static void connections(final Context c, final Said then) {
    SecureNet.init(c);
    final Handler main = new Handler(Looper.getMainLooper());
    new Thread("connections") {
      public void run() {
        final String mega = answer(Cloud::probe), account = answer(() -> Together.of(c).probe());
        main.post(() -> then.said(mega, account));
      }
    }.start();
  }

  private interface Test {
    void run() throws Exception;
  }

  private static String answer(Test t) {
    long at = SystemClock.elapsedRealtime();
    try {
      t.run();
      return T.s("answered in {0} ms", SystemClock.elapsedRealtime() - at);
    } catch (Throwable e) {
      android.util.Log.w("duo", "conexão", e);
      return Trouble.passes(e) ? T.s("no answer") : T.s("failed ({0})", e.getClass().getSimpleName());
    }
  }

  /** What came from MEGA and can come again. */
  public static void clean(Context c) {
    new Stash(c).clear();
    Bale.clear(c);
    if (!Tomes.going()) {
      Tomes.clear(new File(c.getCacheDir(), "volumes"));
      Book.over(c);
    }
    File[] all = c.getCacheDir().listFiles((d, n) -> n.startsWith("duo-pdf-"));
    if (all != null) for (File f : all) f.delete();
  }

  /** Downloads left halfway go on. */
  public static void wake(Context c) {
    if (!calm) Saver.awaken(c);
  }
}
