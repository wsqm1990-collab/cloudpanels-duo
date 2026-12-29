package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;
import os.cloudpanels.play.Hint;
import os.cloudpanels.play.Machine;

/** What the shelf of games asks of MEGA: which ones there are, to look inside them, and to bring some. Like all the rest here, it only reads. */
public final class Depot {
  private Depot() {}

  public static final class Item {
    /** Where it is, as he sees it there. */
    public final String name, place;
    public final long size;
    private final Cloud file;
    /** The files that make it: the ones of a game in discs or, if it is split, the parts of one file, in order. */
    public final List<Item> parts;
    public final boolean split;
    /** What it seems to be, by its name: see Hint. */
    public int hint;
    /** Why it does not open here, when the name alone says it: see Peek. 0: nothing is known against it. */
    public int why;

    private Item(Cloud c) {
      file = c;
      name = c.name;
      place = c.dir;
      size = c.size();
      parts = null;
      split = false;
      hint = Hint.of(name, size, place);
      if (hint == Hint.SHUT) why = Hint.why(name, size);
    }

    private Item(String name, List<Item> parts, boolean split) {
      file = null;
      this.name = name;
      this.parts = parts;
      this.split = split;
      place = parts.get(0).place;
      long sum = 0;
      for (Item i : parts) sum += i.size;
      size = sum;
    }

    /** The same for the same thing, in any other day. */
    public String key() {
      return parts == null ? file.share + "/" + file.node : parts.get(0).key() + "+" + parts.size();
    }

    /** Its bytes, any of them, without bringing the others. */
    public ArchiveIndex.Source source() {
      if (parts == null) return file.twin();
      List<ArchiveIndex.Source> l = new ArrayList<>();
      for (Item i : parts) l.add(i.source());
      return new Joined(l);
    }

    /** Each file that has to come. */
    public List<Item> files() {
      if (parts == null) return Collections.singletonList(this);
      List<Item> l = new ArrayList<>();
      for (Item i : parts) l.addAll(i.files());
      return l;
    }
  }

  /** Several files, one after the other, as only one. */
  private static final class Joined implements ArchiveIndex.Source {
    private final List<ArchiveIndex.Source> all;

    Joined(List<ArchiveIndex.Source> all) {
      this.all = all;
    }

    public long size() {
      long n = 0;
      for (ArchiveIndex.Source s : all) n += s.size();
      return n;
    }

    public byte[] part(long start, int length) throws Exception {
      byte[] out = new byte[length];
      int got = 0;
      for (ArchiveIndex.Source s : all) {
        if (got < length && start < s.size()) {
          byte[] b = s.part(start, (int) Math.min(length - got, s.size() - start));
          System.arraycopy(b, 0, out, got, b.length);
          got += b.length;
          start = 0;
        } else start -= Math.min(start, s.size());
      }
      ArchiveIndex.check(got == length);
      return out;
    }
  }

  /** What was found. */
  public static final class Found {
    /** What is a game, or seems one, by the name. */
    public final List<Item> games = new ArrayList<>();
    /** What only a look inside will tell, beginning by the likeliest; and what does not open here. */
    public final List<Item> doubts = new ArrayList<>(), shut = new ArrayList<>();
    /** Whose account it is. Null: it came from a link. */
    public String who;
  }

  /** Whether his account is open here. Not on the main thread. */
  public static boolean open() {
    return Account.email() != null && !Account.over;
  }

  /** What there is in his whole account. */
  public static Found mine(Context c) throws Exception {
    Shelves.of(c); // It is what knows where the account is kept.
    Found f = sorted(Account.games(Hint::kept));
    f.who = Account.email();
    return f;
  }

  public static Found link(String uri) throws Exception {
    Found f = sorted(Cloud.list(Cloud.normalize(uri), Hint::kept));
    // He says that this is where his games are: what is in doubt is shown at once.
    f.games.addAll(f.doubts);
    f.doubts.clear();
    order(f.games);
    return f;
  }

  static Found sorted(List<Cloud> all) {
    List<Item> l = new ArrayList<>();
    Map<String, TreeMap<Integer, Item>> split = new LinkedHashMap<>();
    for (Cloud c : all) {
      int n = Hint.part(c.name);
      if (n == 0) l.add(new Item(c));
      else {
        String k = c.dir + "\n" + Hint.whole(c.name).toLowerCase(Locale.US);
        TreeMap<Integer, Item> m = split.get(k);
        if (m == null) split.put(k, m = new TreeMap<>());
        m.put(n, new Item(c));
      }
    }
    Found f = new Found();
    // The oldest way has the first part without a number: x.rar, x.r00, x.r01.
    if (!split.isEmpty())
      for (Iterator<Item> i = l.iterator(); i.hasNext(); ) {
        Item x = i.next();
        TreeMap<Integer, Item> m = split.get(x.place + "\n" + x.name.toLowerCase(Locale.US));
        if (m == null || m.containsKey(1)) continue;
        m.put(1, x);
        i.remove();
      }
    for (TreeMap<Integer, Item> m : split.values()) {
      Item i = new Item(Hint.whole(m.firstEntry().getValue().name), new ArrayList<>(m.values()), true);
      i.hint = Hint.of(i.name, i.size, i.place);
      if (i.hint == Hint.SHUT) i.why = Hint.why(i.name, i.size);
      else if (i.hint > Hint.NO && (m.firstKey() != 1 || m.lastKey() != m.size() || m.size() < 2)) {
        i.hint = Hint.SHUT;
        i.why = Hint.PARTS;
      }
      l.add(i);
    }
    Map<String, List<Item>> sets = new LinkedHashMap<>();
    for (Item i : l) {
      String s = i.hint == Hint.SHUT ? null : Machine.set(i.name, i.size);
      if (s == null) put(f, i);
      else {
        String k = i.place + "\n" + s.toLowerCase(Locale.US);
        List<Item> same = sets.get(k);
        if (same == null) sets.put(k, same = new ArrayList<>());
        same.add(i);
      }
    }
    join(sets);
    for (List<Item> same : sets.values()) {
      int hint = Hint.NO;
      boolean disc = false;
      for (Item i : same) {
        hint = Math.max(hint, i.hint);
        disc |= Hint.holds(i.name, i.size);
      }
      if (!disc) continue; // Only what goes beside a disc, and not the disc.
      Collections.sort(same, (a, b) -> ArchiveIndex.order(a.name, b.name));
      Item one = same.get(0), i = same.size() == 1 ? one : new Item(Machine.set(one.name, one.size) + ".cue", same, false);
      i.hint = hint;
      put(f, i);
    }
    order(f.games);
    order(f.shut);
    Collections.sort(f.doubts, (a, b) -> {
      int x = (Hint.other(a.name, a.place) ? 2 : 0) + (Hint.rare(a.name) ? 0 : 1), y = (Hint.other(b.name, b.place) ? 2 : 0) + (Hint.rare(b.name) ? 0 : 1);
      return x != y ? x - y : Long.compare(b.size, a.size);
    });
    return f;
  }

  /** A list whose tracks have another name: when it is the only one in its folder, the tracks that nobody calls are the ones that it calls. */
  private static void join(Map<String, List<Item>> sets) {
    Map<String, List<Item>> alone = new HashMap<>(), loose = new HashMap<>();
    Set<String> many = new HashSet<>();
    for (List<Item> same : sets.values()) {
      boolean list = false, disc = false;
      for (Item i : same) {
        list |= Hint.lists(i.name);
        disc |= Hint.holds(i.name, i.size);
      }
      String at = same.get(0).place;
      if (list && (disc || alone.put(at, same) != null)) many.add(at);
      if (!list && disc && !loose.containsKey(at)) loose.put(at, new ArrayList<>());
      if (!list && disc) loose.get(at).addAll(same);
    }
    for (Map.Entry<String, List<Item>> x : alone.entrySet()) {
      List<Item> tracks = loose.get(x.getKey());
      if (many.contains(x.getKey()) || tracks == null) continue;
      for (Iterator<List<Item>> i = sets.values().iterator(); i.hasNext(); ) {
        List<Item> same = i.next();
        if (same != x.getValue() && tracks.containsAll(same)) i.remove();
      }
      x.getValue().addAll(tracks);
    }
  }

  private static void put(Found f, Item i) {
    if (i.hint >= Hint.LIKELY) f.games.add(i);
    else if (i.hint == Hint.MAYBE) f.doubts.add(i);
    else if (i.hint == Hint.SHUT) f.shut.add(i);
  }

  private static void order(List<Item> l) {
    Collections.sort(l, (a, b) -> ArchiveIndex.order(Hint.title(a.name, a.place), Hint.title(b.name, b.place)));
  }

  public interface Heard {
    /** False: he gave up. */
    boolean came(long done);
  }

  /** Brings one file, going on from where it had stopped. */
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
}
