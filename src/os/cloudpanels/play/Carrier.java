package os.cloudpanels.play;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.Depot;

/** Brings games from MEGA to the card, one after the other. It goes on while the shelf is not on the screen, for as long as the app lives. */
final class Carrier {
  private static final ArrayDeque<Depot.Item> line = new ArrayDeque<>();
  private static Thread worker;
  static volatile int total, done, failed;
  static volatile long bytes, all;
  static volatile String why = "";
  private static volatile boolean stop;

  private Carrier() {}

  static boolean on() {
    synchronized (line) {
      return worker != null;
    }
  }

  /** The card, when there is one with room. Null: there is no room anywhere. */
  static File place(Context c, long need) {
    File[] l = c.getExternalFilesDirs("Jogos");
    for (int i = l.length - 1; i >= 0; i--)
      if (l[i] != null && (l[i].isDirectory() || l[i].mkdirs()) && l[i].getUsableSpace() - (i > 0 ? 40L : 250L << 20) > need) return l[i];
    return null;
  }

  static void add(Context c, List<Depot.Item> some) {
    Games g = Games.of(c);
    synchronized (line) {
      if (worker == null) {
        total = done = failed = 0;
        bytes = all = 0;
        why = "";
        stop = false;
      }
      for (Depot.Item i : some) {
        line.add(i);
        total++;
        all += i.size;
      }
      if (worker != null) return;
      PowerManager.WakeLock awake = ((PowerManager) g.app.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:jogos");
      WifiManager.WifiLock wifi = ((WifiManager) g.app.getSystemService(Context.WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL, "duo:jogos");
      worker = new Thread("jogos do MEGA") {
        public void run() {
          // A disc takes a while, and the screen goes dark before it is here.
          awake.acquire();
          wifi.acquire();
          try {
            work(g);
          } finally {
            wifi.release();
            awake.release();
          }
        }
      };
      worker.start();
    }
  }

  static void cancel() {
    stop = true;
    synchronized (line) {
      line.clear();
    }
  }

  private static String clean(String name) {
    return name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
  }

  private static File folder(File box, Depot.Item i) {
    return new File(box, "ps1/" + clean(Disc.bare(i.name)));
  }

  /** Whether this game, of more than one file, was already brought. */
  static boolean has(Context c, Depot.Item i) {
    for (File box : c.getExternalFilesDirs("Jogos")) {
      if (box == null) continue;
      File dir = folder(box, i);
      int n = 0;
      for (Depot.Item p : i.parts) if (new File(dir, clean(p.name)).length() == p.size) n++;
      if (n == i.parts.size()) return true;
    }
    return false;
  }

  /** A game in discs: all its files, one after the other, to a folder of its own. False: it is not of this console. */
  private static boolean discs(Games g, Depot.Item i, long before) throws Exception {
    File box = place(g.app, i.size);
    if (box == null) throw new IOException("lugar");
    File dir = folder(box, i);
    dir.mkdirs();
    long sum = before;
    for (Depot.Item p : i.parts) {
      File to = new File(dir, clean(p.name)), part = new File(to.getPath() + ".part");
      long from = sum;
      // The beginning of the disc says of what it is: nobody waits for an hour to know that it is something else.
      boolean[] other = {false}, seen = {!Disc.first(p.name)};
      try {
        if (to.length() != p.size)
          Depot.bring(p, to, n -> {
            bytes = from + n;
            if (!seen[0] && n > 130000) {
              seen[0] = true;
              other[0] = !Disc.ours(part);
            }
            return !stop && !other[0];
          });
      } catch (InterruptedIOException e) {
        if (!other[0]) throw e;
        Games.wipe(dir);
        return false;
      }
      sum += p.size;
    }
    List<Game> got = Finder.discs(dir.listFiles(), new HashSet<String>());
    g.add(got);
    if (got.isEmpty()) Games.wipe(dir);
    return !got.isEmpty();
  }

  private static void work(Games g) {
    while (true) {
      Depot.Item i;
      synchronized (line) {
        i = line.poll();
        if (i == null || stop) {
          worker = null;
          g.save();
          return;
        }
      }
      long before = bytes;
      try {
        if (i.parts != null) {
          if (!discs(g, i, before)) {
            failed++;
            why = T.s("There was no game in this file.");
          }
          bytes = before + i.size;
          done++;
          continue;
        }
        File box = place(g.app, i.size);
        if (box == null) throw new IOException("lugar");
        Machine m = Machine.named(i.name);
        File dir = new File(box, m == null ? "zip" : m.id);
        dir.mkdirs();
        String name = clean(i.name);
        File to = new File(dir, name);
        if (to.length() != i.size)
          Depot.bring(i, to, n -> {
            bytes = before + n;
            return !stop;
          });
        Game got = Finder.of(to, true);
        if (got == null) {
          to.delete();
          failed++;
          why = T.s("There was no game in this file.");
        } else g.add(Collections.singleton(got));
      } catch (Exception | OutOfMemoryError e) {
        if (!stop) {
          failed++;
          why = "lugar".equals(e.getMessage()) ? T.s("There is no more room on the card.") : Depot.trouble(e);
        }
      }
      bytes = before + i.size;
      done++;
    }
  }
}
