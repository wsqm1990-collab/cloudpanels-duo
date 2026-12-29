package os.cloudpanels.play;

import android.content.Context;
import java.io.*;
import java.nio.charset.Charset;
import java.util.*;
import java.util.regex.*;
import os.cloudpanels.reader.ArchiveIndex;

/** The games that come inside another file: they are taken out only once, to the card. */
final class Zips {
  private Zips() {}

  static String name(String s) {
    return s.substring(Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\')) + 1);
  }

  /** The folder where it is, only the last one. */
  static String folder(String s) {
    int at = Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\'));
    return at <= 0 ? "" : name(s.substring(0, at));
  }

  /** A name that every card takes. */
  static String clean(String name) {
    String s = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
    while (s.endsWith(".")) s = s.substring(0, s.length() - 1).trim();
    int dot = s.lastIndexOf('.');
    // Each letter with an accent is two or three bytes, and a name may have 255.
    if (s.length() > 110) s = dot > s.length() - 8 ? s.substring(0, 100).trim() + s.substring(dot) : s.substring(0, 110).trim();
    return s.isEmpty() ? "_" : s;
  }

  // ---- The ones that he put on the card: their file stays, and what comes out goes to a folder of the app ---------------------------------

  /** Its discs: the one that it is in or, when each has its own, all of them. */
  private static List<String> of(Game g) {
    return Arrays.asList(g.discs != null ? g.discs : new String[] {g.path});
  }

  /** The file that opens it, when it was already taken out. Null: it was not. */
  static File had(Context c, Game g) throws IOException {
    for (File box : c.getExternalFilesDirs("Jogos")) {
      File f = box == null ? null : ready(new File(box, "ps1/zip-" + g.id), of(g));
      if (f != null) return f;
    }
    return null;
  }

  /** The discs out of their box, or out of the box of each one. */
  static File open(Context c, Game g, Going going) throws IOException {
    File had = had(c, g);
    if (had != null) return had;
    List<String> all = of(g);
    long size = 0;
    for (String p : all)
      try (Box b = Box.open(new File(p))) {
        for (Box.One o : Peek.discs(b)) size += Math.max(0, o.size);
      }
    File box = Carrier.place(c, size);
    if (box == null) throw new IOException("lugar");
    File dir = new File(box, "ps1/zip-" + g.id);
    Games.wipe(dir);
    try {
      long[] done = {0};
      for (String p : all)
        try (Box b = Box.open(new File(p))) {
          discs(b, dir, Disc.bare(name(p)), going, done, size);
          beside(new File(p), dir);
        }
      List<File> discs = new ArrayList<>();
      // With more than one game in there, this one is the one of its name.
      for (Disc.Pack p : Disc.in(dir.listFiles(), new HashSet<String>())) if (discs.isEmpty() || Disc.set(p.discs.get(0).getName()).equalsIgnoreCase(Disc.set(name(g.inner)))) discs = p.discs;
      if (discs.isEmpty()) throw new Box.Shut(Peek.OTHER, "discs");
      StringBuilder l = new StringBuilder(), said = new StringBuilder();
      for (File f : discs) l.append(f.getPath()).append('\n');
      if (discs.size() > 1) Moment.bytes(new File(dir, "discos.m3u"), l.toString().getBytes("UTF-8"));
      said.append(discs.size() > 1 ? "discos.m3u" : discs.get(0).getName());
      for (String p : all) said.append('\n').append(name(p));
      Moment.bytes(new File(dir, "pronto.txt"), said.toString().getBytes("UTF-8"));
      File f = ready(dir, all);
      if (f == null) throw new IOException("size");
      return f;
    } catch (IOException e) {
      Games.wipe(dir);
      throw e;
    }
  }

  /** An .ecm is only the track: the list of its disc is beside it, on the card. */
  private static void beside(File f, File dir) throws IOException {
    if (!Machine.ending(f.getName()).equals("ecm")) return;
    String bare = Disc.bare(f.getName());
    for (String e : new String[] {"cue", "sbi", "sub"}) {
      File x = new File(f.getParentFile(), bare + "." + e), to = new File(dir, x.getName());
      // With tracks of music in other files, they would have to come too: the game plays without them.
      if (x.isFile() && !to.exists() && (!e.equals("cue") || Disc.called(x).size() == 1)) Game.copy(new FileInputStream(x), to);
    }
  }

  /** The file that opens what was already taken out of these same ones. Null: it was not, or not all of it. */
  private static File ready(File dir, List<String> from) throws IOException {
    byte[] b = Games.read(new File(dir, "pronto.txt"));
    if (b == null) return null;
    String[] l = new String(b, "UTF-8").split("\n");
    if (l.length != from.size() + 1) return null;
    for (int i = 0; i < from.size(); i++) if (!l[i + 1].equals(name(from.get(i)))) return null;
    File f = new File(dir, l[0]);
    return f.isFile() ? f : null;
  }

  /** What was taken out of its box goes away with it. */
  static void forget(Context c, Game g) {
    for (File box : c.getExternalFilesDirs("Jogos")) if (box != null) Games.wipe(new File(box, "ps1/zip-" + g.id));
  }

  // ---- Out of its box -----------------------------------------------------------------------------------------------------------------------

  /**
   * The discs of a box, out of it, to this folder, where they all live together. title: what it is called, for the files whose own
   * names say nothing. done: how many bytes had come out before, of all that there will be.
   */
  static void discs(Box b, File dir, String title, Going going, long[] done, long all) throws IOException {
    // Nothing is in its place until everything is out.
    File out = new File(dir, "saindo");
    Games.wipe(out);
    Map<Box.One, File> to = new LinkedHashMap<>();
    Map<String, Integer> folders = new LinkedHashMap<>();
    List<String> names = new ArrayList<>();
    long mine = 0;
    for (Box.One o : Peek.discs(b)) {
      String way = o.name.substring(0, o.name.length() - name(o.name).length());
      Integer n = folders.get(way);
      if (n == null) {
        folders.put(way, n = names.size());
        names.add(folder(o.name));
      }
      File f = new File(out, n + "/" + clean(name(o.name)));
      f.getParentFile().mkdirs();
      to.put(o, f);
      mine += Math.max(0, o.size);
    }
    if (to.isEmpty()) throw new Box.Shut(Peek.NOTHING, "discs");
    long before = done[0];
    try {
      b.out(to, going == null ? null : (n, whole) -> going.out(before + n, all), all);
      for (int i = 0; i < names.size(); i++) settle(new File(out, String.valueOf(i)), dir, title, names.get(i), names.size() > 1 ? i + 1 : 0);
    } finally {
      Games.wipe(out);
    }
    done[0] = before + mine;
  }

  /**
   * The files of one folder go to the place where they will live. When their names say nothing ("game.bin", "EBOOT.PBP"), or are
   * already of others there, they get another, and so does what the .cue says of them. folder: the one where they were; which: its
   * number, when there are others.
   */
  static void settle(File from, File dir, String title, String folder, int which) throws IOException {
    File[] all = from.listFiles();
    if (all == null) return;
    Arrays.sort(all, (a, b) -> ArchiveIndex.order(a.getName(), b.getName()));
    // Each disc with its tracks and its lists: the ones that have the same name.
    Map<String, List<File>> sets = new LinkedHashMap<>();
    for (File f : all) {
      if (!f.isFile() || f.getName().startsWith(".") || f.getName().endsWith(".part")) continue;
      String k = Disc.set(f.getName()).toLowerCase(Locale.US) + "|" + Disc.number(f.getName());
      List<File> l = sets.get(k);
      if (l == null) sets.put(k, l = new ArrayList<>());
      l.add(f);
    }
    int number = Disc.number(title + ".");
    // The tracks may have names of their own, that only the list knows: then there is one disc in this folder, and it is all of it.
    if (sets.size() > 1 && lists(all) == 1 && !numbered(sets)) {
      List<File> l = new ArrayList<>();
      for (List<File> s : sets.values()) l.addAll(s);
      sets.clear();
      sets.put("", l);
    }
    for (Map.Entry<String, List<File>> x : sets.entrySet()) {
      List<File> l = x.getValue();
      File main = l.get(0);
      for (File f : l) if (Disc.list(Machine.ending(f.getName())) || Disc.whole(Machine.ending(f.getName()))) main = f;
      String bare = Disc.bare(main.getName());
      boolean poor = Covers.poor(bare) || number > 0 && Disc.number(main.getName()) != number;
      for (File f : l) poor |= new File(dir, f.getName()).exists();
      if (!poor) {
        for (File f : l) move(f, new File(dir, f.getName()));
        continue;
      }
      int n = Disc.number(main.getName()) > 0 ? Disc.number(main.getName()) : Disc.number(folder + ".");
      boolean good = !folder.isEmpty() && !Covers.poor(folder) && Disc.number(folder + ".") == 0;
      String name = good && (which > 0 || Covers.poor(Disc.same(title + "."))) ? folder : Disc.same(title + ".");
      if (number > 0) n = number;
      if (n == 0 && !name.equals(folder)) n = which; // Without a name of its own, the folder is of one more disc of the same game.
      if (n > 0) name += " (Disc " + n + ")";
      String fresh = clean(name);
      for (int i = 2; taken(dir, fresh, l); i++) fresh = clean(name + " [" + i + "]");
      call(l, dir, fresh);
    }
  }

  private static int lists(File[] all) {
    int n = 0;
    for (File f : all) if (Disc.list(Machine.ending(f.getName())) && !Machine.ending(f.getName()).equals("m3u")) n++;
    return n;
  }

  private static boolean numbered(Map<String, List<File>> sets) {
    for (String k : sets.keySet()) if (!k.endsWith("|0")) return true;
    return false;
  }

  private static boolean taken(File dir, String bare, List<File> l) {
    for (File f : l) if (new File(dir, bare + "." + Machine.ending(f.getName())).exists()) return true;
    return false;
  }

  /** The files of a disc get this name, and the list that calls them learns it. */
  private static void call(List<File> l, File dir, String bare) throws IOException {
    Map<String, String> names = new HashMap<>();
    int tracks = 0, track = 0;
    for (File f : l) if (Disc.track(Machine.ending(f.getName()))) tracks++;
    List<File> lists = new ArrayList<>();
    for (File f : l) {
      String e = Machine.ending(f.getName());
      if (e.equals("m3u")) continue; // It says where the discs were.
      if (e.equals("cue")) {
        lists.add(f);
        continue;
      }
      // The first keeps the name of the disc: what goes beside it has to be called as it is.
      String n = bare + (Disc.track(e) && tracks > 1 && track++ > 0 ? String.format(Locale.US, " (Track %02d)", track) : "") + "." + e;
      names.put(f.getName().toLowerCase(Locale.US), n);
      move(f, new File(dir, n));
    }
    for (File f : lists) {
      byte[] b = Games.read(f);
      if (b == null) continue;
      Charset utf = Charset.forName("UTF-8");
      String s = new String(b, utf);
      if (s.indexOf('\ufffd') >= 0) s = new String(b, Charset.forName("ISO-8859-1"));
      Matcher m = Pattern.compile("(?im)^([\\s\\ufeff]*FILE\\s+)(?:\"([^\"]+)\"|(\\S+))").matcher(s);
      StringBuffer o = new StringBuffer();
      while (m.find()) {
        String now = names.get(name(m.group(2) != null ? m.group(2) : m.group(3)).toLowerCase(Locale.US));
        if (now == null && tracks == 1) for (String only : names.values()) if (Disc.track(Machine.ending(only))) now = only;
        m.appendReplacement(o, Matcher.quoteReplacement(m.group(1) + '"' + (now != null ? now : name(m.group(2) != null ? m.group(2) : m.group(3))) + '"'));
      }
      m.appendTail(o);
      Moment.bytes(new File(dir, bare + ".cue"), o.toString().getBytes(utf));
      f.delete();
    }
  }

  private static void move(File f, File to) throws IOException {
    if (f.equals(to)) return;
    to.getParentFile().mkdirs();
    if (!f.renameTo(to)) throw new IOException("name");
  }

  /** The cartridges of a box, out of it, each one to the folder of its console. */
  static List<Game> cartridges(Box b, File home, Going going, long all) throws IOException {
    Map<Box.One, File> to = new LinkedHashMap<>();
    Map<File, Machine> of = new LinkedHashMap<>();
    for (Box.One o : Peek.cartridges(b)) {
      Machine m = Peek.of(b, o);
      if (m == null) continue;
      File dir = new File(home, m.id);
      dir.mkdirs();
      File f = free(dir, clean(name(o.name)), o.size, of.keySet());
      of.put(f, m);
      if (f.length() != o.size) to.put(o, f);
    }
    if (!to.isEmpty()) b.out(to, going, all);
    List<Game> l = new ArrayList<>();
    for (Map.Entry<File, Machine> x : of.entrySet()) l.add(new Game(x.getValue(), x.getKey().getPath(), null, x.getKey().length()));
    return l;
  }

  /** Where a file with this name may go: where the same one is or, if another has its name, beside it. */
  static File free(File dir, String name, long size, Collection<File> taken) {
    File f = new File(dir, name);
    String e = Machine.ending(name), bare = e.isEmpty() ? name : name.substring(0, name.length() - e.length() - 1);
    for (int i = 2; f.exists() && f.length() != size || taken.contains(f); i++) f = new File(dir, bare + " [" + i + "]" + (e.isEmpty() ? "" : "." + e));
    return f;
  }
}
