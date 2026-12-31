package os.cloudpanels.reader;

import android.content.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.books.Kind;

/** What the shelf of books asks of MEGA: which ones there are, to look inside them, and to bring one. Like all the rest here, it only reads. */
public final class Lender {
  private Lender() {}

  /** A book that is in MEGA. */
  public static final class Loan {
    /** What it is called there, and in which folders it is, as he sees them. */
    public final String id, name, place;
    public final long size;
    private final Cloud file;

    private Loan(Cloud c) {
      file = c;
      id = c.node;
      name = c.name;
      place = c.dir;
      size = c.size();
    }

    /** Its bytes, any of them, without bringing the others. */
    public ArchiveIndex.Source source() {
      return file.twin();
    }
  }

  private static final String LIST = "livros-mega", LINKS = "livros-links";

  /** Whether what nobody asked for may come: with the phone company's data, no. */
  public static boolean free(Context c) {
    return Net.free(c);
  }

  /** Whether his account is open here. Not on the main thread. */
  public static boolean open(Context c) {
    Shelves.of(c); // It is what knows where the account is kept.
    return Account.email() != null && !Account.over;
  }

  /** Whose account it is. Null: none is open here. */
  public static String who(Context c) {
    Shelves.of(c);
    return Account.email();
  }

  /** MEGA ended the session: he has to enter again. */
  public static boolean over() {
    return Account.over;
  }

  /** How many files went by, while the list of a whole account comes. */
  public static int passed() {
    return Account.passed;
  }

  // ---- The list --------------------------------------------------------------------------------------------------------------

  /** What was there the last time, even without a connection: the books, and what could be one. Not on the main thread. */
  public static synchronized List<Loan> kept(Context c) {
    boolean mine = who(c) != null;
    List<Loan> out = new ArrayList<>();
    for (Cloud f : read(c)) if (mine || !Account.MINE.equals(f.share)) out.add(new Loan(f));
    return out;
  }

  /**
   * What is there now: in his whole account, and in the folders whose links are kept here. When one of them does not answer, what was known
   * of it stays; when none does, it is an error. Not on the main thread.
   */
  public static synchronized List<Loan> all(Context c) throws Exception {
    Shelves s = Shelves.of(c);
    List<Cloud> before = read(c), found = new ArrayList<>();
    Exception bad = null;
    boolean any = false;
    if (Account.email() != null)
      try {
        found.addAll(Account.games(Kind::kept));
        any = true;
      } catch (Exception e) {
        bad = e;
        for (Cloud f : before) if (Account.MINE.equals(f.share)) found.add(f);
      }
    List<String> uris = new ArrayList<>();
    for (String k : s.keys())
      try {
        uris.add(s.link(k));
      } catch (IOException shut) {
        continue; // The part of the comics tells about it.
      }
    uris.addAll(links(c));
    Set<String> done = new HashSet<>();
    for (String uri : uris) {
      if (Account.mine(uri) || !done.add(uri)) continue;
      try {
        found.addAll(Cloud.list(uri, Kind::kept));
        any = true;
      } catch (Exception e) {
        if (bad == null) bad = e;
        String id = uri.replaceFirst("^.*/(?:folder|file)/", "").replaceFirst("#.*$", "");
        for (Cloud f : before) if (id.equals(f.share) || f.share == null && id.equals(f.node)) found.add(f);
      }
    }
    if (!any && bad != null) throw bad;
    // The same file may be in the account and in a link of one of its folders.
    Map<String, Cloud> one = new LinkedHashMap<>();
    for (Cloud f : found) if (!one.containsKey(f.node)) one.put(f.node, f);
    write(c, one.values());
    List<Loan> out = new ArrayList<>(one.size());
    for (Cloud f : one.values()) out.add(new Loan(f));
    return out;
  }

  private static File at(Context c, String what) {
    return new File(c.getFilesDir(), what);
  }

  private static List<Cloud> read(Context c) {
    byte[] box = Stash.read(at(c, LIST));
    if (box == null) return new ArrayList<>();
    try {
      DataInputStream in = new DataInputStream(new ByteArrayInputStream(Vault.unlock(c, box)));
      ArchiveIndex.check(in.readByte() == 1);
      String[] dirs = new String[in.readInt()];
      for (int i = 0; i < dirs.length; i++) dirs[i] = in.readUTF();
      List<Cloud> l = new ArrayList<>();
      for (int n = in.readInt(); n > 0; n--) {
        String share = in.readUTF(), node = in.readUTF(), name = in.readUTF(), dir = dirs[in.readInt()];
        long size = in.readLong();
        byte[] key = new byte[in.readByte()];
        in.readFully(key);
        l.add(new Cloud(share.isEmpty() ? null : share, node, name, dir, size, key));
      }
      return l;
    } catch (Exception e) {
      return new ArrayList<>(); // It is asked for again.
    }
  }

  private static void write(Context c, Collection<Cloud> all) {
    try {
      ByteArrayOutputStream bytes = new ByteArrayOutputStream(all.size() * 100 + 64);
      try (DataOutputStream out = new DataOutputStream(bytes)) {
        out.writeByte(1);
        Map<String, Integer> dirs = new LinkedHashMap<>();
        for (Cloud f : all) if (!dirs.containsKey(f.dir)) dirs.put(f.dir, dirs.size());
        out.writeInt(dirs.size());
        for (String d : dirs.keySet()) out.writeUTF(d);
        out.writeInt(all.size());
        for (Cloud f : all) {
          out.writeUTF(f.share == null ? "" : f.share);
          out.writeUTF(f.node);
          out.writeUTF(f.name);
          out.writeInt(dirs.get(f.dir));
          out.writeLong(f.size());
          out.writeByte(f.secret.length);
          out.write(f.secret);
        }
      }
      Stash.write(at(c, LIST), Vault.lock(c, bytes.toByteArray()));
    } catch (Exception e) {
      at(c, LIST).delete();
    }
  }

  // ---- The links that he gave here ---------------------------------------------------------------------------------------------

  private static List<String> links(Context c) {
    byte[] box = Stash.read(at(c, LINKS));
    List<String> l = new ArrayList<>();
    if (box == null) return l;
    try {
      for (String s : new String(Vault.unlock(c, box), "UTF-8").split("\n")) if (!s.isEmpty()) l.add(Cloud.normalize(s));
    } catch (Exception shut) {
      l.clear(); // Android threw its key away: they have to be given again.
    }
    return l;
  }

  private static void links(Context c, List<String> l) throws Exception {
    StringBuilder s = new StringBuilder();
    for (String u : l) s.append(u).append('\n');
    if (l.isEmpty()) at(c, LINKS).delete();
    else if (!Stash.write(at(c, LINKS), Vault.lock(c, s.toString().getBytes("UTF-8")))) throw new IOException("vault");
  }

  /** The books of a link; and from here on, it is one of the places where they come from. Not on the main thread. */
  public static synchronized List<Loan> add(Context c, String raw) throws Exception {
    Shelves.of(c);
    String uri = Cloud.normalize(raw);
    List<Loan> out = new ArrayList<>();
    List<Cloud> books = Cloud.list(uri, Kind::kept);
    for (Cloud f : books) out.add(new Loan(f));
    if (books.isEmpty()) return out;
    List<String> l = links(c);
    if (!l.contains(uri)) {
      l.add(uri);
      links(c, l);
    }
    Map<String, Cloud> all = new LinkedHashMap<>();
    for (Cloud f : read(c)) all.put(f.node, f);
    for (Cloud f : books) if (!all.containsKey(f.node)) all.put(f.node, f);
    write(c, all.values());
    return out;
  }

  /** How many links he gave here. */
  public static int given(Context c) {
    return links(c).size();
  }

  /** The links that he gave here are forgotten, with the list of what they had. In MEGA nothing changes. */
  public static synchronized void forget(Context c) throws Exception {
    Set<String> ids = new HashSet<>();
    for (String u : links(c)) ids.add(u.replaceFirst("^.*/(?:folder|file)/", "").replaceFirst("#.*$", ""));
    links(c, new ArrayList<String>());
    List<Cloud> l = read(c);
    for (Iterator<Cloud> i = l.iterator(); i.hasNext(); ) {
      Cloud f = i.next();
      if (f.share == null ? ids.contains(f.node) : ids.contains(f.share)) i.remove();
    }
    write(c, l);
  }

  // ---- Bringing one -------------------------------------------------------------------------------------------------------------

  public interface Heard {
    /** False: he gave up. */
    boolean came(long done);
  }

  /** Brings one book, going on from where it had stopped. */
  public static void bring(Loan l, File to, Heard heard) throws Exception {
    File part = new File(to.getPath() + ".part");
    long had = part.length();
    if (had > l.size) {
      part.delete();
      had = 0;
    }
    long[] done = {had};
    if (had < l.size)
      try (FileOutputStream out = new FileOutputStream(part, true)) {
        l.file.ready();
        l.file.copy(had, (b, n) -> {
          out.write(b, 0, n);
          done[0] += n;
          if (!heard.came(done[0])) throw new InterruptedIOException();
        });
        out.getFD().sync();
      }
    if (part.length() != l.size || !part.renameTo(to)) throw new IOException("size");
  }

  public static String trouble(Throwable e) {
    return Trouble.of(e);
  }

  /** MEGA asked for its sum, and the tablet is working it out. */
  public static boolean solving() {
    return Cloud.solving;
  }
}
