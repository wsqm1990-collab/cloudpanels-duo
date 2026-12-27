package os.cloudpanels.reader;

import android.content.Context;
import android.os.*;
import java.io.File;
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
    out.add(new String[] {"Livre no tablet", MegaDesk.size(c.getFilesDir().getUsableSpace())});
    Saver.Room room = Saver.room(c, 0);
    out.add(new String[] {"Livre no cartão", room != null && room.card ? MegaDesk.size(room.free) : "sem cartão"});
    long saved = 0;
    int n = 0;
    for (Saver.Copy k : Saver.copies(c)) {
      saved += k.size;
      n++;
    }
    out.add(new String[] {"HQs salvas", n == 0 ? "nenhuma" : n + "   ·   " + MegaDesk.size(saved)});
    out.add(new String[] {"Guardado para abrir rápido", MegaDesk.size(new Stash(c).size())});
    String speed = Meter.speed();
    if (!speed.isEmpty()) out.add(new String[] {"Velocidade do MEGA", speed});
    for (String[] l : Meter.lines()) out.add(new String[] {l[0], l[1] + "   ·   até " + l[2]});
    return out;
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
    Saver.awaken(c);
  }
}
