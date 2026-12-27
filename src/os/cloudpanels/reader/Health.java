package os.cloudpanels.reader;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.*;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * The numbers of the maintenance screen: speed, memory and room. Nothing about what is read: no
 * titles, no folders, no addresses.
 */
public final class Health {
  public interface Said {
    void said(String mega, String account);
  }

  private Health() {}

  /** Pairs: what, and how much. */
  public static List<String[]> lines(Context c) {
    List<String[]> out = new ArrayList<>();
    Runtime r = Runtime.getRuntime();
    long mb = ArchiveIndex.MB;
    out.add(new String[] {"Memória do app", (r.totalMemory() - r.freeMemory()) / mb + " de " + r.maxMemory() / mb + " MB"});
    out.add(new String[] {"Livre no tablet", Links.size(c.getFilesDir().getUsableSpace())});
    Saver.Room room = Saver.room(c, 0);
    out.add(new String[] {"Livre no cartão", room != null && room.card ? Links.size(room.free) : "sem cartão"});
    long saved = 0;
    int n = 0;
    for (Saver.Copy k : Saver.copies(c)) {
      saved += k.size;
      n++;
    }
    out.add(new String[] {"HQs salvas", n == 0 ? "nenhuma" : n + "   ·   " + Links.size(saved)});
    out.add(new String[] {"Guardado para abrir rápido", Links.size(new Stash(c).size())});
    String speed = Meter.speed();
    if (!speed.isEmpty()) out.add(new String[] {"Velocidade do MEGA", speed});
    for (String[] l : Meter.lines()) out.add(new String[] {l[0], l[1] + "   ·   até " + l[2]});
    File fall = file(c);
    if (fall.isFile()) out.add(new String[] {"Fechou sozinho em", new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(fall.lastModified()))});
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
    final SharedPreferences p = app.getSharedPreferences("saude", Context.MODE_PRIVATE);
    final long start = SystemClock.elapsedRealtime();
    final Thread.UncaughtExceptionHandler system = Thread.getDefaultUncaughtExceptionHandler();
    calm = p.getInt("cedo", 0) >= 2;
    String left = p.getString("mesa", null);
    if (left != null) {
      int times = left.equals(p.getString("mesaCaiu", "")) ? p.getInt("mesaVezes", 0) : 0;
      if (!p.getBoolean("disse", false)) {
        try {
          Stash.write(file(app), (head(app) + "\nsem aviso, com um desenho ou um caderno na tela: motor de desenho, memória ou bateria\n").getBytes("UTF-8"));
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
    s.append("\naberto havia ").append(open / 1000).append(" s   memória ").append((r.totalMemory() - r.freeMemory()) / ArchiveIndex.MB);
    s.append(" de ").append(r.maxMemory() / ArchiveIndex.MB).append(" MB   linha ").append(t.getName()).append('\n');
    for (int depth = 0; e != null && depth < 4; depth++, e = e.getCause()) {
      s.append(depth == 0 ? "\n" : "\ncausa: ").append(e.getClass().getName()).append('\n');
      StackTraceElement[] at = e.getStackTrace();
      for (int i = 0; i < Math.min(12, at.length); i++)
        s.append(' ').append(at[i].getClassName().replace("os.cloudpanels.", "")).append('.').append(at[i].getMethodName()).append(':').append(at[i].getLineNumber()).append('\n');
    }
    return s.toString();
  }

  private static String head(Context c) {
    String version = "?";
    try {
      version = "" + c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
    } catch (Exception unknown) {
      // It goes without.
    }
    return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(new Date()) + "   versão " + version + "   Android " + Build.VERSION.RELEASE + "   " + Build.MODEL;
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
      return "respondeu em " + (SystemClock.elapsedRealtime() - at) + " ms";
    } catch (Throwable e) {
      android.util.Log.w("duo", "conexão", e);
      return Trouble.passes(e) ? "sem resposta" : "falhou (" + e.getClass().getSimpleName() + ")";
    }
  }

  /** What came from MEGA and can come again. */
  public static void clean(Context c) {
    new Stash(c).clear();
    File[] all = c.getCacheDir().listFiles((d, n) -> n.startsWith("duo-pdf-"));
    if (all != null) for (File f : all) f.delete();
  }

  /** Downloads left halfway go on. */
  public static void wake(Context c) {
    if (!calm) Saver.awaken(c);
  }
}
