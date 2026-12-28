package os.cloudpanels.play;

import android.content.Context;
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
      worker = new Thread("jogos do MEGA") {
        public void run() {
          work(g);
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
        File box = place(g.app, i.size);
        if (box == null) throw new IOException("lugar");
        Machine m = Machine.named(i.name);
        File dir = new File(box, m == null ? "zip" : m.id);
        dir.mkdirs();
        String name = i.name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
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
