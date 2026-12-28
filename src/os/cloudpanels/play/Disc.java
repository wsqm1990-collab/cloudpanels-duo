package os.cloudpanels.play;

import java.io.*;
import java.nio.charset.Charset;
import java.util.*;
import java.util.regex.*;

/**
 * The games that come in discs. One may be a file by itself (.chd, .pbp), a list with the tracks beside it (.cue and .bin), only
 * the tracks, or more than one disc, which the names of the files tell.
 */
final class Disc {
  private static final Charset RAW = Charset.forName("ISO-8859-1");
  private static final Pattern NUMBER = Pattern.compile("[\\s_.-]*[(\\[]?\\b(?:disc|disk|disco|disque|cd)[\\s_.-]*([1-9])(?:\\s*(?:of|de|di|von|/)\\s*[1-9])?\\b[)\\]]?", Pattern.CASE_INSENSITIVE);
  private static final Pattern TRACK = Pattern.compile("[\\s_.-]*[(\\[]?\\b(?:track|faixa|pista|piste|spur|traccia)[\\s_.-]*(\\d{1,2})\\b[)\\]]?", Pattern.CASE_INSENSITIVE);
  private static final int SECTOR = 2352;
  /** How large one disc may be; and a .pbp or a ZIP, which may have more than one of them inside. The engine sees up to two gigabytes. */
  private static final long ONE = 900L << 20, SOME = (2L << 30) - 1;

  private Disc() {}

  static boolean list(String e) {
    return e.equals("cue") || e.equals("ccd") || e.equals("m3u");
  }

  static boolean whole(String e) {
    return e.equals("chd") || e.equals("pbp");
  }

  static boolean track(String e) {
    return e.equals("bin") || e.equals("img") || e.equals("iso") || e.equals("mdf");
  }

  static long most(String e) {
    return e.equals("pbp") || e.equals("zip") ? SOME : ONE;
  }

  /** A ZIP that says by its name that it is one of the discs of a game. */
  static boolean boxed(String name) {
    return Machine.ending(name).equals("zip") && !name.startsWith(".") && number(name) > 0;
  }

  /** Whether a file that is far away may be one, or a part of one, by its name and its size. */
  static boolean far(String name, long size) {
    if (name.startsWith(".")) return false;
    String e = Machine.ending(name);
    return e.equals("cue") && size >= 24 && size < 1 << 16 || (whole(e) || track(e)) && size > 2 << 20 && size <= most(e) && (whole(e) || size % SECTOR == 0 || size % 2048 == 0);
  }

  /** Which disc of the game it is. 0: there is only one. */
  static int number(String name) {
    Matcher m = NUMBER.matcher(bare(name));
    return m.find() ? Integer.parseInt(m.group(1)) : 0;
  }

  /** The name that all the discs of one game have. */
  static String same(String name) {
    return NUMBER.matcher(bare(name)).replaceFirst("").trim();
  }

  /** The same, for the tracks too. */
  static String set(String name) {
    String s = TRACK.matcher(same(name)).replaceFirst("").trim();
    return s.isEmpty() ? bare(name) : s;
  }

  /** Whether it is the track where the game is, and not one of music. */
  static boolean first(String name) {
    Matcher m = TRACK.matcher(name);
    return track(Machine.ending(name)) && (!m.find() || Integer.parseInt(m.group(1)) == 1);
  }

  static String bare(String name) {
    int at = name.lastIndexOf('.');
    return at > 0 ? name.substring(0, at) : name;
  }

  // ---- In a folder ----------------------------------------------------------------------------------------------

  /** One game: the file that opens each of its discs, in order, and how large is what is inside the first. */
  static final class Pack {
    final List<File> discs;
    final long size;

    Pack(Collection<File> discs, long size) {
      this.discs = new ArrayList<>(discs);
      this.size = size;
    }
  }

  /** The games that these files make, and in taken the names, in small letters, of all the files that are parts of them. */
  static List<Pack> in(File[] all, Set<String> taken) {
    Map<String, File> by = new HashMap<>();
    List<File> lists = new ArrayList<>(), rest = new ArrayList<>();
    for (File f : all) {
      String n = f.getName(), e = Machine.ending(n);
      if (n.startsWith(".") || !list(e) && !whole(e) && !track(e) || !f.isFile()) continue;
      by.put(n.toLowerCase(Locale.US), f);
      if (e.equals("cue") || e.equals("ccd")) lists.add(f);
      else if (!e.equals("m3u")) rest.add(f);
    }
    if (by.isEmpty()) return Collections.emptyList();
    // Each disc by the file that opens it, with the one that has what is inside.
    Map<File, File> discs = new LinkedHashMap<>();
    for (File f : lists) {
      List<File> t = tracks(f, by);
      for (File x : t) taken.add(x.getName().toLowerCase(Locale.US));
      taken.add(f.getName().toLowerCase(Locale.US));
      if (!t.isEmpty() && ours(t.get(0))) discs.put(f, t.get(0));
    }
    for (File f : rest) {
      String n = f.getName().toLowerCase(Locale.US);
      if (taken.contains(n) || f.length() < 1 << 20 || f.length() > most(Machine.ending(n)) || !ours(f)) continue;
      taken.add(n);
      discs.put(f, f);
    }
    Map<String, TreeMap<Integer, File>> sets = new LinkedHashMap<>();
    List<Pack> out = new ArrayList<>();
    for (Map.Entry<File, File> d : discs.entrySet()) {
      String n = d.getKey().getName();
      int i = number(n);
      if (i == 0) out.add(new Pack(Collections.singleton(d.getKey()), d.getValue().length()));
      else {
        String k = same(n).toLowerCase(Locale.US);
        TreeMap<Integer, File> m = sets.get(k);
        if (m == null) sets.put(k, m = new TreeMap<>());
        if (!m.containsKey(i) || Machine.ending(n).equals("cue")) m.put(i, d.getKey());
      }
    }
    for (TreeMap<Integer, File> m : sets.values()) out.add(new Pack(m.values(), discs.get(m.firstEntry().getValue()).length()));
    return out;
  }

  /** The files that a list calls, the first one first, as far as they are here. */
  private static List<File> tracks(File list, Map<String, File> by) {
    List<File> out = new ArrayList<>();
    if (Machine.ending(list.getName()).equals("ccd")) {
      File f = by.get(bare(list.getName()).toLowerCase(Locale.US) + ".img");
      if (f != null) out.add(f);
      return out;
    }
    for (String n : called(list)) {
      File f = by.get(n.toLowerCase(Locale.US));
      if (f != null && !out.contains(f)) out.add(f);
    }
    return out;
  }

  /** All the files of these discs: the lists, and what they call. */
  static List<File> files(String... discs) {
    List<File> out = new ArrayList<>();
    for (String p : discs) {
      File f = new File(p), dir = f.getParentFile();
      if (Machine.ending(p).equals("cue")) for (String n : called(f)) out.add(new File(dir, n));
      if (Machine.ending(p).equals("ccd")) for (String e : new String[] {".img", ".sub"}) out.add(new File(p.substring(0, p.lastIndexOf('.')) + e));
      out.add(f);
    }
    return out;
  }

  /** The names of the files in a .cue. */
  static List<String> called(File list) {
    List<String> out = new ArrayList<>();
    if (list.length() == 0 || list.length() > 1 << 16) return out;
    byte[] cue = new byte[(int) list.length()];
    try (DataInputStream in = new DataInputStream(new FileInputStream(list))) {
      in.readFully(cue);
    } catch (IOException e) {
      return out;
    }
    Charset utf = Charset.forName("UTF-8");
    String s = new String(cue, utf);
    if (s.indexOf('\ufffd') >= 0) s = new String(cue, RAW);
    Matcher m = Pattern.compile("(?im)^[\\s\\ufeff]*FILE\\s+(?:\"([^\"]+)\"|(\\S+))").matcher(s);
    while (m.find()) {
      String n = m.group(1) != null ? m.group(1) : m.group(2);
      out.add(n.substring(Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\')) + 1));
    }
    return out;
  }

  // ---- What is inside ---------------------------------------------------------------------------------------------

  /** Whether it is of the first PlayStation. */
  static boolean ours(File f) {
    try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
      byte[] h = new byte[16];
      in.readFully(h);
      String mark = new String(h, 0, 8, RAW);
      if (mark.startsWith("MComprHD")) return true; // It is not said outside what it is: the engine will tell.
      if (mark.startsWith("\0PBP")) {
        in.seek(0x24);
        int at = Integer.reverseBytes(in.readInt());
        if (at < 0x28 || at > in.length() - 16) return false;
        in.seek(at);
        in.readFully(h);
        return new String(h, RAW).matches("(?s)(PSISOIMG|PSTITLEIMG).*");
      }
      for (int[] kind : new int[][] {{SECTOR, 24}, {SECTOR, 16}, {2048, 0}, {2448, 24}, {2448, 16}, {2336, 8}}) {
        byte[] b = new byte[kind[0] * 48];
        long at = 16L * kind[0];
        if (in.length() < at + 2048) continue;
        in.seek(at);
        int n = 0;
        for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
        if (sony(b, n, kind[1])) return true;
      }
      return false;
    } catch (IOException e) {
      return false;
    }
  }

  /** b: from the sixteenth sector on. The second PlayStation says the same name, but it starts by another line. */
  static boolean sony(byte[] b, int n, int skip) {
    if (n < skip + 40 || !new String(b, skip + 1, 5, RAW).equals("CD001") || !new String(b, skip + 8, 11, RAW).equals("PLAYSTATION")) return false;
    return !new String(b, 0, n, RAW).contains("BOOT2");
  }
}
