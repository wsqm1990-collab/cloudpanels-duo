package os.cloudpanels.play;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.Calm;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.Depot;

/** Brings games from MEGA to the card, one after the other. It goes on while the shelf is not on the screen, for as long as the app lives. */
final class Carrier {
  private static final ArrayDeque<Depot.Item> line = new ArrayDeque<>();
  private static Thread worker;
  static volatile int total, done, failed;
  static volatile long bytes, all;
  static volatile String why = "";
  /** The one that is coming out of its box now, and how much of it is out, in a hundred. Null: none. */
  static volatile String opening;
  static volatile int out;
  private static volatile boolean stop;
  /** What is being looked at now, far away. */
  private static final Blocks[] looking = new Blocks[1];
  /** The boards of the arcades that he has in MEGA, by their short names: one that comes brings along the ones that it needs. */
  private static final Map<String, Depot.Item> boards = new HashMap<>();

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

  /** What there is in MEGA now, for the boards that need another one. */
  static void near(Collection<Depot.Item> all) {
    synchronized (boards) {
      boards.clear();
      for (Depot.Item i : all) {
        Board b = i.parts == null && Machine.ending(i.name).equals("zip") ? Board.of(i.name) : null;
        Depot.Item had = b == null ? null : boards.get(b.name);
        // With two of the same, the larger one has more in it.
        if (b != null && (had == null || had.size < i.size)) boards.put(b.name, i);
      }
    }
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
          // They take a while, and the screen goes dark before they are here.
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
    Blocks b = looking[0];
    if (b != null) b.stop = true;
  }

  /** Whether everything that this one has is already on the shelf. */
  static boolean has(Games g, Depot.Item i) {
    if (Peek.came(g.app, i, g)) return true;
    Machine m = Machine.named(i.name);
    // The ones that came before the app took notes: by their name and size.
    if (m != null) return g.get(Game.hash(m.id + "/" + i.name.toLowerCase(Locale.US) + "/" + i.size)) != null;
    Game x = Board.is(i.name) ? g.get(Game.hash(Machine.MAME.id + "/" + i.name.toLowerCase(Locale.US))) : null;
    return x != null && !x.gone;
  }

  /** The game that is being played comes first: this one waits for it, and goes on by itself. */
  private static boolean goes(Context c) {
    return !stop && Calm.rest(c, () -> !stop);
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
        Peek l = look(g.app, i);
        List<Game> got = l.games == 0 ? Collections.<Game>emptyList() : bring(g.app, i, l, before);
        if (got.isEmpty()) {
          failed++;
          why = l.games == 0 ? l.words() : Peek.words(Peek.NOTHING);
        } else {
          g.add(got);
          l.keep(g.app, i, got);
        }
      } catch (Exception | OutOfMemoryError e) {
        android.util.Log.w("duo", "trazer", e);
        if (!stop) {
          failed++;
          why = e instanceof Box.Shut ? Peek.words(((Box.Shut) e).why) : "lugar".equals(e.getMessage()) ? T.s("There is no more room on the card.") : Depot.trouble(e);
        }
      }
      opening = null;
      bytes = before + i.size;
      done++;
    }
  }

  /** What it has, seen from here: nobody waits for an hour to know that it is something else. */
  private static Peek look(Context c, Depot.Item i) throws Exception {
    Peek l = Peek.had(c, i);
    if (l != null && l.games > 0) return l;
    try {
      l = Peek.at(i, looking);
    } finally {
      looking[0] = null;
    }
    l.keep(c, i, null);
    return l;
  }

  /** All its files and, if it is a box, what is inside. The games that came of it. */
  private static List<Game> bring(Context c, Depot.Item i, Peek l, long before) throws Exception {
    boolean board = l.machine == Machine.MAME, box = !board && Box.is(i.files().get(0).name);
    File home = place(c, i.size + (box ? l.size : 0));
    if (home == null) throw new IOException("lugar");
    // Where they wait until they are whole: what has to be opened goes away from here.
    File wait = own(new File(home, "zip"), Zips.clean(Box.bare(i.name)), i.key());
    long sum = before;
    for (Depot.Item p : i.files()) {
      File to = new File(wait, Zips.clean(p.name));
      long from = sum;
      if (to.length() != p.size)
        Depot.bring(p, to, k -> {
          bytes = from + k;
          return goes(c);
        });
      sum += p.size;
    }
    List<Game> got = new ArrayList<>();
    if (box) {
      opening = Hint.title(i.name);
      out = 0;
      Going going = (now, whole) -> {
        out = (int) Math.min(99, 100 * now / Math.max(1, whole));
        return goes(c);
      };
      try (Box b = Box.open(new File(wait, Zips.clean(i.files().get(0).name)))) {
        got.addAll(Zips.cartridges(b, Box.bare(i.name), home, going, l.size));
      }
      Games.wipe(wait);
      return got;
    }
    // The folder of its console is the place of a cartridge; and all the boards are together, because one looks for what it needs beside it.
    File dir = new File(home, l.machine.id);
    dir.mkdirs();
    for (File f : wait.listFiles()) {
      if (f.getName().startsWith(".")) continue;
      File to = board ? new File(dir, f.getName().toLowerCase(Locale.US)) : Zips.free(dir, f.getName(), f.length(), Collections.<File>emptySet());
      if (to.length() == f.length() || f.renameTo(to)) got.addAll(Finder.of(to, true));
    }
    Games.wipe(wait);
    if (board && !got.isEmpty()) others(c, Board.of(i.name), dir);
    return got;
  }

  /** The boards that this one needs, when they are in MEGA too: they come along, and are not games by themselves. */
  private static void others(Context c, Board b, File dir) throws Exception {
    for (Board o : b.needs()) {
      File to = new File(dir, o.name + ".zip");
      Depot.Item i;
      synchronized (boards) {
        i = boards.get(o.name);
      }
      if (i == null || to.length() == i.size) continue;
      long had = bytes;
      all += i.size;
      Depot.bring(i, to, k -> {
        bytes = had + k;
        return goes(c);
      });
    }
  }

  /** A folder of this one alone, with this name or, if it is of another, beside it. */
  private static File own(File in, String name, String key) throws IOException {
    for (int i = 1; ; i++) {
      File dir = new File(in, i == 1 ? name : name + " [" + i + "]"), mark = new File(dir, ".de");
      byte[] b = Games.read(mark);
      String[] had = dir.list();
      if (b == null && had != null && had.length > 0 || b != null && !new String(b, "UTF-8").equals(key)) continue;
      if (b == null) Moment.bytes(mark, key.getBytes("UTF-8"));
      return dir;
    }
  }
}
