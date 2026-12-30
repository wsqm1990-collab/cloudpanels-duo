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
    Blocks b = looking[0];
    if (b != null) b.stop = true;
  }

  /** Whether everything that this one has is already on the shelf. */
  static boolean has(Games g, Depot.Item i) {
    if (Peek.came(g.app, i, g)) return true;
    // The ones that came before the app took notes: by their name and size.
    Machine m = Machine.named(i.name);
    if (m != null && !m.disc()) return g.get(Game.hash(m.id + "/" + i.name.toLowerCase(Locale.US) + "/" + i.size)) != null;
    if (i.split || Box.is(i.files().get(0).name)) return false;
    for (File box : g.app.getExternalFilesDirs("Jogos")) {
      if (box == null) continue;
      File dir = new File(box, "ps1/" + Zips.clean(Disc.bare(i.name)));
      int n = 0;
      for (Depot.Item p : i.files()) if (new File(dir, Zips.clean(p.name)).length() == p.size) n++;
      if (n == i.files().size()) return true;
    }
    return false;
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
    boolean discs = l.machine != null && l.machine.disc();
    List<List<Depot.Item>> boxes = new ArrayList<>();
    for (Depot.Item p : i.parts == null || i.split ? Collections.singletonList(i) : i.parts) if (Box.is(p.split ? p.files().get(0).name : p.name)) boxes.add(p.files());
    File home = place(c, i.size + (boxes.isEmpty() ? 0 : l.size));
    if (home == null) throw new IOException("lugar");
    String title = Hint.title(i.name, i.place), tag = title.equals(Covers.pretty(i.name)) ? Disc.bare(i.name) : title;
    // Where they wait until they are whole: what has to be opened goes away from here.
    File wait = own(new File(home, discs && boxes.isEmpty() ? "ps1" : "zip"), Zips.clean(tag), i.key());
    long sum = before;
    for (Depot.Item p : i.files()) {
      String n = Zips.clean(p.name);
      if (discs && boxes.isEmpty() && Machine.ending(n).length() != 3 && l.discs > 0 && i.parts == null) n += ".bin"; // It came without saying what it is.
      File to = new File(wait, n);
      long from = sum;
      if (to.length() != p.size)
        Depot.bring(p, to, k -> {
          bytes = from + k;
          return goes(c);
        });
      sum += p.size;
    }
    opening = boxes.isEmpty() ? null : title;
    out = 0;
    Going going = (now, whole) -> {
      out = (int) Math.min(99, 100 * now / Math.max(1, whole));
      return goes(c);
    };
    if (!discs) {
      List<Game> got = new ArrayList<>();
      if (boxes.isEmpty()) {
        // The folder of its console is the place of a cartridge.
        for (File f : wait.listFiles()) {
          if (f.getName().startsWith(".")) continue;
          File dir = new File(home, l.machine.id);
          dir.mkdirs();
          File to = Zips.free(dir, f.getName(), f.length(), Collections.<File>emptySet());
          if (to.length() == f.length() || f.renameTo(to)) got.addAll(Finder.of(to, true));
        }
      } else
        for (List<Depot.Item> one : boxes)
          try (Box b = Box.open(new File(wait, Zips.clean(one.get(0).name)))) {
            got.addAll(Zips.cartridges(b, home, going, l.size));
          }
      Games.wipe(wait);
      return got;
    }
    File dir = wait;
    if (!boxes.isEmpty()) {
      dir = own(new File(home, "ps1"), Zips.clean(tag), i.key());
      // What another time left in the middle.
      for (File f : dir.listFiles()) if (!f.getName().equals(".de")) Games.wipe(f);
      long[] done = {0};
      for (List<Depot.Item> one : boxes) {
        File f = new File(wait, Zips.clean(one.get(0).name));
        String name = i.parts == null || i.split ? tag : Disc.bare(one.get(0).name);
        if (Machine.ending(f.getName()).equals("ecm")) {
          // Only the track was so: its list is beside it.
          try (Box b = Box.open(f)) {
            b.out(Collections.singletonMap(b.all.get(0), new File(wait, Disc.plain(f.getName()))), going, l.size);
          }
          f.delete();
          continue;
        }
        try (Box b = Box.open(f)) {
          Zips.discs(b, dir, name, going, done, Math.max(l.size, done[0]));
        }
        for (Depot.Item p : one) new File(wait, Zips.clean(p.name)).delete();
      }
      // What did not have to be opened.
      Zips.settle(wait, dir, tag, "", 0);
      Games.wipe(wait);
    } else {
      // "EBOOT.PBP" is how all of them were called in the PSP.
      for (File f : wait.listFiles())
        if (!f.getName().startsWith(".") && Covers.poor(Disc.bare(f.getName())) && !Covers.poor(tag)) {
          File apart = new File(wait, "saindo");
          apart.mkdirs();
          for (File x : wait.listFiles()) if (x.isFile() && !x.getName().startsWith(".")) x.renameTo(new File(apart, x.getName()));
          Zips.settle(apart, wait, tag, "", 0);
          Games.wipe(apart);
          break;
        }
    }
    List<Game> got = Finder.discs(dir.listFiles(), new HashSet<String>());
    if (got.isEmpty()) Games.wipe(dir);
    return got;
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
