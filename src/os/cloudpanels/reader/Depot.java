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

    Item(Cloud c) {
      file = c;
      name = c.name;
      place = c.dir;
      size = c.size();
    }
  }

  private static final String LIKELY = ".*(jogo|game|juego|jeu|gioc|spiel|rom|emul|retro|nes|snes|nintend|mega ?drive|sega|genesis|master ?system|gear|boy|gba?|atari|2600).*";

  /** Whether his account is open here. Not on the main thread. */
  public static boolean open() {
    return Account.email() != null && !Account.over;
  }

  /** The games in his whole account; and the ZIPs, where the folders say that they are games. */
  public static List<Item> mine(Context c) throws Exception {
    Shelves.of(c); // It is what knows where the account is kept.
    List<Cloud> all = new ArrayList<>();
    for (Cloud f : Account.games((n, size) -> Machine.file(n, size) || zip(n, size))) if (Machine.file(f.name, f.size()) || likely(f.dir)) all.add(f);
    return items(all);
  }

  private static boolean zip(String name, long size) {
    return ArchiveIndex.ext(name).equals("zip") && size > 1024 && size < 64L << 20;
  }

  public static List<Item> link(String uri) throws Exception {
    return items(Cloud.list(Cloud.normalize(uri), (n, size) -> Machine.file(n, size) || zip(n, size)));
  }

  private static List<Item> items(List<Cloud> all) {
    List<Item> l = new ArrayList<>();
    for (Cloud f : all) l.add(new Item(f));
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
