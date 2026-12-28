package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;
import os.cloudpanels.play.Machine;

/** What the shelf of games asks of MEGA: which ones there are, and to bring some of them. Like all the rest here, it only reads. */
public final class Depot {
  private Depot() {}

  public static final class Item {
    /** Where it is, as he sees it there. */
    public final String name, place;
    public final long size;
    private final Cloud file;
    /** The files that make it, when it is a game in discs. */
    public List<Item> parts;

    /** A game that is more than one file: its name ends as the one that opens it. */
    Item(String name, List<Cloud> all) {
      file = null;
      this.name = name + ".cue";
      place = all.get(0).dir;
      parts = new ArrayList<>();
      long sum = 0;
      for (Cloud c : all) {
        parts.add(new Item(c));
        sum += c.size();
      }
      size = sum;
      Collections.sort(parts, (a, b) -> ArchiveIndex.order(a.name, b.name));
    }

    Item(Cloud c) {
      file = c;
      name = c.name;
      place = c.dir;
      size = c.size();
    }
  }

  private static final String LIKELY = ".*(jogo|game|juego|jeu|gioc|spiel|rom|emul|retro|nes|snes|nintend|mega ?drive|sega|genesis|master ?system|gear|boy|gba?|atari|2600|playst|psx|ps1).*", DISCS = ".*(playst|play station|psx|ps1).*";

  /** Whether his account is open here. Not on the main thread. */
  public static boolean open() {
    return Account.email() != null && !Account.over;
  }

  /** The games in his whole account; and the ZIPs, where the folders say that they are games. */
  public static List<Item> mine(Context c) throws Exception {
    Shelves.of(c); // It is what knows where the account is kept.
    List<Cloud> all = new ArrayList<>();
    for (Cloud f : Account.games((n, size) -> Machine.file(n, size) || zip(n, size))) if (Machine.file(f.name, f.size()) || likely(f.dir) && fits(f)) all.add(f);
    return items(all);
  }

  private static boolean zip(String name, long size) {
    return ArchiveIndex.ext(name).equals("zip") && size > 1024 && size < 900L << 20;
  }

  /** A large ZIP may only be a disc, and then its folder says so. */
  private static boolean fits(Cloud f) {
    return f.size() < 64L << 20 || f.dir.toLowerCase(Locale.US).matches(DISCS);
  }

  public static List<Item> link(String uri) throws Exception {
    return items(Cloud.list(Cloud.normalize(uri), (n, size) -> Machine.file(n, size) || zip(n, size)));
  }

  private static List<Item> items(List<Cloud> all) {
    List<Item> l = new ArrayList<>();
    Map<String, List<Cloud>> sets = new LinkedHashMap<>();
    for (Cloud f : all) {
      String s = Machine.set(f.name, f.size());
      if (s == null) {
        l.add(new Item(f));
        continue;
      }
      String key = f.dir + "\n" + s.toLowerCase(Locale.US);
      List<Cloud> same = sets.get(key);
      if (same == null) sets.put(key, same = new ArrayList<>());
      same.add(f);
    }
    for (List<Cloud> same : sets.values()) {
      boolean sure = likely(same.get(0).dir), large = false;
      for (Cloud f : same) {
        sure |= Machine.head(f.name);
        large |= f.size() > 1 << 20;
      }
      if (sure && large) l.add(new Item(Machine.set(same.get(0).name, same.get(0).size()), same));
    }
    Collections.sort(l, (a, b) -> ArchiveIndex.order(a.name, b.name));
    return l;
  }

  public interface Heard {
    /** False: he gave up. */
    boolean came(long done);
  }

  /** Brings one, going on from where it had stopped. */
  public static void bring(Item i, File to, Heard heard) throws Exception {
    File part = new File(to.getPath() + ".part");
    long had = part.length();
    if (had > i.size) {
      part.delete();
      had = 0;
    }
    long[] done = {had};
    if (had < i.size)
      try (FileOutputStream out = new FileOutputStream(part, true)) {
        i.file.ready();
        i.file.copy(had, (b, n) -> {
          out.write(b, 0, n);
          done[0] += n;
          if (!heard.came(done[0])) throw new InterruptedIOException();
        });
        out.getFD().sync();
      }
    if (part.length() != i.size || !part.renameTo(to)) throw new IOException("size");
  }

  public static String trouble(Throwable e) {
    return Trouble.of(e);
  }

  /** MEGA asked for its sum, and the tablet is working it out. */
  public static boolean solving() {
    return Cloud.solving;
  }

  static boolean likely(String place) {
    return place.toLowerCase(Locale.US).matches(LIKELY);
  }
}
