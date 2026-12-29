package os.cloudpanels.play;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;

/**
 * A file that has others inside: a .zip, a .7z or a .rar, whole or in parts; and an .ecm, which is a disc without what can be worked
 * out again. It may be here or still far away, and then it is only looked into. Which kind it is, its first bytes say, not its name.
 */
abstract class Box implements Closeable {
  /** One of the files inside. */
  static final class One {
    /** As it is called there, with its folders. Of an .ecm, as it will be when it is a disc again. */
    final String name;
    /** How large it is once out. Of an .ecm, only about that. */
    final long size;
    private final int at;
    private final boolean thin;

    private One(String name, long size, int at, boolean thin) {
      this.name = name;
      this.size = size;
      this.at = at;
      this.thin = thin;
    }
  }

  /** Why it does not open: one of the reasons in Crate. */
  static final class Shut extends IOException {
    final int why;

    Shut(int why, String said) {
      super("caixa-" + why + ": " + said);
      this.why = why;
    }
  }

  /** The cache of the app, for the memory of the very large ones. */
  static volatile File room;

  final List<One> all = new ArrayList<>();
  /** The list may not be whole: something at the end of it was not understood. */
  boolean torn;
  /** There are more, that were not asked for: in a .rar that is far away, each name costs a question. */
  boolean more;

  /** How one of them begins. */
  abstract byte[] head(One e, int most) throws IOException;

  /** Out of it, each one to its place. The ones with no place stay. all: how much there will be, for whoever is waiting. */
  abstract void out(Map<One, File> to, Going going, long all) throws IOException;

  public void close() throws IOException {}

  // ---- By the name -------------------------------------------------------------------------------------------------

  private static final Pattern VOLUME = Pattern.compile("(.+)\\.part0*(\\d{1,4})\\.rar", Pattern.CASE_INSENSITIVE);
  private static final Pattern SPLIT = Pattern.compile("(.+\\.(?:7z|zip|rar))\\.0*([1-9]\\d{0,2})", Pattern.CASE_INSENSITIVE);
  private static final Pattern OLD = Pattern.compile("(.+)\\.r(\\d\\d)", Pattern.CASE_INSENSITIVE);

  /** Which part it is of one that was split. 0: it is whole, or it is the first of the ones that end in .rar, .r00, .r01. */
  static int part(String name) {
    for (Pattern p : new Pattern[] {VOLUME, SPLIT, OLD}) {
      Matcher m = p.matcher(name);
      if (m.matches()) return Integer.parseInt(m.group(2)) + (p == OLD ? 2 : 0);
    }
    return 0;
  }

  /** What it would be called if it were not in parts. */
  static String whole(String name) {
    Matcher m = SPLIT.matcher(name);
    if (m.matches()) return m.group(1);
    for (Pattern p : new Pattern[] {VOLUME, OLD}) if ((m = p.matcher(name)).matches()) return m.group(1) + ".rar";
    return name;
  }

  /** Whether the name is of one of these; or of the first part of one. */
  static boolean is(String name) {
    if (part(name) > 1) return false;
    String e = Machine.ending(whole(name));
    return e.equals("zip") || e.equals("7z") || e.equals("rar") || e.equals("ecm");
  }

  /** The name without its ending, or without all of them. */
  static String bare(String name) {
    String s = whole(name);
    if (Machine.ending(s).equals("ecm")) s = s.substring(0, s.length() - 4);
    int at = s.lastIndexOf('.');
    return at > 0 ? s.substring(0, at) : s;
  }

  /** All the parts of the one that begins in this file, in order. One that is whole is its only part. */
  static List<File> parts(File first) {
    String whole = whole(first.getName());
    boolean split = part(first.getName()) == 1, old = !split && Machine.ending(whole).equals("rar");
    TreeMap<Integer, File> found = new TreeMap<>();
    File[] near = split || old ? first.getAbsoluteFile().getParentFile().listFiles() : null;
    if (near != null)
      for (File f : near) {
        int n = part(f.getName());
        if (n > 1 && whole(f.getName()).equalsIgnoreCase(whole)) found.put(n, f);
      }
    List<File> l = new ArrayList<>();
    l.add(first);
    // One missing in the middle: what comes after it is of no use, and whoever reads will say it.
    for (int n = 2; found.containsKey(n); n++) l.add(found.get(n));
    return l;
  }

  // ---- By what is in it ----------------------------------------------------------------------------------------------

  private static final int ZIP = 1, PACKED = 2, THIN = 3;

  private static int kind(byte[] h) {
    if (h.length < 8) return 0;
    if (h[0] == 'P' && h[1] == 'K' && (h[2] == 3 && h[3] == 4 || h[2] == 5 && h[3] == 6 || h[2] == 7 && h[3] == 8)) return ZIP;
    if (h[0] == '7' && h[1] == 'z' && h[2] == (byte) 0xbc && h[3] == (byte) 0xaf && h[4] == 0x27 && h[5] == 0x1c) return PACKED;
    if (h[0] == 'R' && h[1] == 'a' && h[2] == 'r' && h[3] == '!' && h[4] == 0x1a && h[5] == 7) return PACKED;
    return h[0] == 'E' && h[1] == 'C' && h[2] == 'M' && h[3] == 0 ? THIN : 0;
  }

  /** One that is here. */
  static Box open(File f) throws IOException {
    if (!f.isFile()) throw new FileNotFoundException();
    List<File> parts = parts(f);
    int kind = kind(new Blocks(f).some(0, 8));
    if (kind == 0) throw new Shut(Crate.BROKEN, "mark");
    String[] paths = new String[parts.size()];
    for (int i = 0; i < paths.length; i++) paths[i] = parts.get(i).getPath();
    if (kind == ZIP && paths.length == 1)
      try {
        Zip z = new Zip(f);
        if (!z.thin) return z;
        z.close();
      } catch (IOException | RuntimeException strange) {
        // The other library knows more kinds, and says why when it does not.
      }
    return kind == THIN ? new Thin(paths, null, f.getName(), f.length()) : new Packed(paths, null);
  }

  /** One that is far away. Null: it is none of these. */
  static Box open(Blocks far, String name) throws IOException {
    int kind = kind(far.some(0, 8));
    return kind == 0 ? null : kind == THIN ? new Thin(null, far, name, far.size()) : new Packed(null, far);
  }

  // ---- The kinds ---------------------------------------------------------------------------------------------------------

  private static boolean thin(String name) {
    return Machine.ending(name).equals("ecm");
  }

  /** What was left out of an .ecm is up to an eighth of it. */
  private static long about(long size) {
    return size + size / 7;
  }

  private static final class Zip extends Box {
    private final ZipFile z;
    private final List<ZipEntry> entries = new ArrayList<>();
    boolean thin;

    Zip(File f) throws IOException {
      z = new ZipFile(f);
      for (Enumeration<? extends ZipEntry> i = z.entries(); i.hasMoreElements(); ) {
        ZipEntry e = i.nextElement();
        if (e.isDirectory()) continue;
        thin |= thin(e.getName());
        all.add(new One(e.getName(), e.getSize(), entries.size(), false));
        entries.add(e);
      }
    }

    byte[] head(One e, int most) throws IOException {
      byte[] b = new byte[most];
      int n = 0;
      try (InputStream in = z.getInputStream(entries.get(e.at))) {
        for (int r; n < most && (r = in.read(b, n, most - n)) > 0; ) n += r;
      }
      return n == most ? b : Arrays.copyOf(b, n);
    }

    void out(Map<One, File> to, Going going, long all) throws IOException {
      byte[] b = new byte[1 << 17];
      long done = 0;
      for (Map.Entry<One, File> x : to.entrySet()) {
        long had = done;
        try (InputStream in = z.getInputStream(entries.get(x.getKey().at)); OutputStream out = new FileOutputStream(x.getValue())) {
          for (int n; (n = in.read(b)) > 0; ) {
            out.write(b, 0, n);
            done += n;
            if (going != null && !going.out(done, all)) throw new InterruptedIOException();
          }
        }
        if (x.getKey().size >= 0 && done - had != x.getKey().size) throw new Shut(Crate.BROKEN, "short");
      }
    }

    public void close() throws IOException {
      z.close();
    }
  }

  /** How many times to ask, only to know the names. */
  private static final int PATIENCE = 24;

  private static final class Packed extends Box {
    private final String[] paths;
    private final Blocks far;

    Packed(String[] paths, Blocks far) throws IOException {
      this.paths = paths;
      this.far = far;
      int why = Crate.list(paths, far, (b, size) -> {
        String n = text(b);
        boolean thin = thin(n);
        all.add(new One(thin ? n.substring(0, n.length() - 4) : n, thin ? about(size) : size, all.size(), thin));
        more = far != null && far.asked >= PATIENCE;
        return all.size() < 20000 && !more;
      });
      if (why == 0) return;
      // What came before something strange at the end is still good.
      if (all.isEmpty() || why == Crate.LOCKED || why == Crate.FAR || why == Crate.MEMORY) throw new Shut(why, Crate.said());
      torn = true;
    }

    byte[] head(One e, int most) throws IOException {
      byte[] b = new byte[most];
      int n = Crate.head(paths, far, e.at, b);
      if (n < 0) throw new Shut(-n, Crate.said());
      return e.thin ? fat(b, n) : n == most ? b : Arrays.copyOf(b, n);
    }

    void out(Map<One, File> to, Going going, long all) throws IOException {
      String[] places = new String[this.all.size()];
      for (Map.Entry<One, File> x : to.entrySet()) places[x.getKey().at] = x.getValue().getPath();
      File r = room;
      if (r != null) Crate.room(r.getPath());
      int why = Crate.out(paths, places, going, all);
      String said = why == 0 ? "" : Crate.said();
      // The ones from before 2013 may have something that only the old library knows. It is slow, but it gets there.
      if ((why == Crate.BROKEN || why == Crate.STRANGE) && Older.knows(new File(paths[0]))) why = Older.out(new File(paths[0]), places, this.all, going, all);
      if (why == Crate.STOPPED) throw new InterruptedIOException();
      if (why != 0) throw new Shut(why, said);
    }
  }

  private static final class Thin extends Box {
    private final String[] paths;
    private final Blocks far;

    Thin(String[] paths, Blocks far, String name, long size) {
      this.paths = paths;
      this.far = far != null ? far : new Blocks(new File(paths[0]));
      name = name.substring(name.lastIndexOf('/') + 1);
      all.add(new One(thin(name) ? name.substring(0, name.length() - 4) : name + ".bin", about(size), 0, true));
    }

    byte[] head(One e, int most) throws IOException {
      byte[] b = far.some(0, most);
      return fat(b, b.length);
    }

    void out(Map<One, File> to, Going going, long all) throws IOException {
      for (File f : to.values()) {
        int why = Crate.ecm(paths, f.getPath(), going, all);
        if (why == Crate.STOPPED) throw new InterruptedIOException();
        if (why != 0) throw new Shut(why, Crate.said());
      }
    }
  }

  private static byte[] fat(byte[] b, int n) throws IOException {
    byte[] to = new byte[n];
    int got = Crate.unecm(b, n, to);
    if (got < 0) throw new Shut(-got, Crate.said());
    return Arrays.copyOf(to, got);
  }

  /** The old ones do not say in which alphabet the names are: the one of the systems of that time, then. */
  private static String text(byte[] b) {
    try {
      String s = new String(b, "UTF-8");
      return s.indexOf('\ufffd') < 0 ? s : new String(b, "ISO-8859-1");
    } catch (UnsupportedEncodingException never) {
      throw new IllegalStateException(never);
    }
  }
}
