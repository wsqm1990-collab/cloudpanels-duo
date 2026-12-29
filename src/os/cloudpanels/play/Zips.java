package os.cloudpanels.play;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** The discs that come in a ZIP: they are taken out only once, to the card, the first time that they are played. */
final class Zips {
  private Zips() {}

  /** The disc in a ZIP. Null: there is none. */
  static Game disc(File f, ZipFile z) throws IOException {
    ZipEntry list = null, best = null;
    for (Enumeration<? extends ZipEntry> all = z.entries(); all.hasMoreElements(); ) {
      ZipEntry e = all.nextElement();
      String x = Machine.ending(e.getName());
      if (e.isDirectory()) continue;
      if (x.equals("cue") && (list == null || e.getName().compareTo(list.getName()) < 0)) list = e;
      if ((Disc.track(x) || Disc.whole(x)) && e.getSize() > 4 << 20 && (best == null || e.getSize() > best.getSize())) best = e;
    }
    if (best == null) return null;
    if (!Disc.whole(Machine.ending(best.getName())) && !ours(z, best)) return null;
    Game g = new Game(Machine.PS1, f.getPath(), (list != null ? list : best).getName(), best.getSize());
    String n = name(g.inner);
    if (Disc.number(n) > 0) g.title = Covers.pretty(Disc.same(n) + ".");
    return g;
  }

  /** The beginning of the track says of what it is. */
  private static boolean ours(ZipFile z, ZipEntry e) throws IOException {
    byte[] b = new byte[64 * 2352];
    int n = 0;
    try (InputStream in = z.getInputStream(e)) {
      for (int r; n < b.length && (r = in.read(b, n, b.length - n)) > 0; ) n += r;
    }
    for (int[] kind : new int[][] {{2352, 24}, {2352, 16}, {2048, 0}}) {
      int at = 16 * kind[0];
      if (n > at + 4096 && Disc.sony(Arrays.copyOfRange(b, at, n), n - at, kind[1])) return true;
    }
    return false;
  }

  /** What of a ZIP is of its discs. */
  private static List<ZipEntry> some(ZipFile z) {
    List<ZipEntry> l = new ArrayList<>();
    for (Enumeration<? extends ZipEntry> i = z.entries(); i.hasMoreElements(); ) {
      ZipEntry e = i.nextElement();
      String x = Machine.ending(e.getName());
      if (!e.isDirectory() && (Disc.track(x) || Disc.whole(x) || Disc.list(x) || x.equals("sub"))) l.add(e);
    }
    return l;
  }

  private static List<String> of(Game g) {
    List<String> zips = new ArrayList<>();
    for (String p : g.discs != null ? g.discs : new String[] {g.path}) if (new File(p).isFile()) zips.add(p);
    return zips;
  }

  /** The file that opens it, when it was already taken out. Null: it was not. */
  static File had(Context c, Game g) throws IOException {
    List<String> zips = of(g);
    for (File box : c.getExternalFilesDirs("Jogos")) {
      File f = box == null ? null : ready(new File(box, "ps1/zip-" + g.id), zips);
      if (f != null) return f;
    }
    return null;
  }

  /** The discs out of their ZIP, or out of the ZIP of each one. */
  static File open(Context c, Game g, Game.Going going) throws IOException {
    List<String> zips = of(g);
    if (zips.isEmpty()) throw new FileNotFoundException();
    File had = had(c, g);
    if (had != null) return had;
    long all = 0;
    for (String p : zips)
      try (ZipFile z = new ZipFile(p)) {
        for (ZipEntry e : some(z)) all += Math.max(0, e.getSize());
      }
    File box = Carrier.place(c, all);
    if (box == null) throw new IOException("lugar");
    File dir = new File(box, "ps1/zip-" + g.id);
    Games.wipe(dir);
    try {
      return out(dir, zips, name(g.inner), all, going);
    } catch (IOException e) {
      Games.wipe(dir);
      throw e;
    }
  }

  private static File out(File dir, List<String> zips, String first, long all, Game.Going going) throws IOException {
    List<File> discs = new ArrayList<>();
    byte[] b = new byte[1 << 17];
    long done = 0;
    for (int i = 0; i < zips.size(); i++) {
      // Each ZIP to its own folder: two of them may call their files by the same names.
      File box = zips.size() > 1 ? new File(dir, String.valueOf(i + 1)) : dir;
      box.mkdirs();
      try (ZipFile z = new ZipFile(zips.get(i))) {
        for (ZipEntry e : some(z))
          try (InputStream in = z.getInputStream(e); OutputStream out = new FileOutputStream(new File(box, name(e.getName())))) {
            for (int n; (n = in.read(b)) > 0; ) {
              out.write(b, 0, n);
              done += n;
              if (going != null && !going.out(done, all)) throw new InterruptedIOException();
            }
          }
      }
      Disc.Pack best = null;
      for (Disc.Pack p : Disc.in(box.listFiles(), new HashSet<String>())) if (best == null || i == 0 && p.discs.contains(new File(box, first))) best = p;
      if (best != null) discs.addAll(best.discs);
      else if (i == 0) discs.add(new File(box, first));
    }
    StringBuilder l = new StringBuilder(), said = new StringBuilder();
    for (File f : discs) l.append(f.getPath()).append('\n');
    if (discs.size() > 1) Moment.bytes(new File(dir, "discos.m3u"), l.toString().getBytes("UTF-8"));
    said.append(discs.size() > 1 ? "discos.m3u" : discs.get(0).getPath().substring(dir.getPath().length() + 1));
    for (String p : zips) said.append('\n').append(name(p));
    Moment.bytes(new File(dir, "pronto.txt"), said.toString().getBytes("UTF-8"));
    File f = ready(dir, zips);
    if (f == null) throw new IOException("size");
    return f;
  }

  /** The file that opens what was already taken out of these same ZIPs. Null: it was not, or not all of it. */
  private static File ready(File dir, List<String> zips) throws IOException {
    byte[] b = Games.read(new File(dir, "pronto.txt"));
    if (b == null) return null;
    String[] l = new String(b, "UTF-8").split("\n");
    if (l.length != zips.size() + 1) return null;
    for (int i = 0; i < zips.size(); i++) if (!l[i + 1].equals(name(zips.get(i)))) return null;
    File f = new File(dir, l[0]);
    return f.isFile() ? f : null;
  }

  static String name(String s) {
    return s.substring(Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\')) + 1);
  }

  /** What was taken out of its ZIP goes away with it. */
  static void forget(Context c, Game g) {
    for (File box : c.getExternalFilesDirs("Jogos")) if (box != null) Games.wipe(new File(box, "ps1/zip-" + g.id));
  }
}
