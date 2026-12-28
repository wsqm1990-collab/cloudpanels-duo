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
    return new Game(Machine.PS1, f.getPath(), (list != null ? list : best).getName(), best.getSize());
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

  /** The disc out of its ZIP. */
  static File open(Context c, Game g, Game.Going going) throws IOException {
    for (File box : c.getExternalFilesDirs("Jogos")) {
      File had = box == null ? null : ready(new File(box, "ps1/zip-" + g.id));
      if (had != null) return had;
    }
    try (ZipFile z = new ZipFile(g.path)) {
      List<ZipEntry> some = new ArrayList<>();
      long all = 0, done = 0;
      for (Enumeration<? extends ZipEntry> i = z.entries(); i.hasMoreElements(); ) {
        ZipEntry e = i.nextElement();
        String x = Machine.ending(e.getName());
        if (e.isDirectory() || !Disc.track(x) && !Disc.whole(x) && !Disc.list(x) && !x.equals("sub")) continue;
        some.add(e);
        all += Math.max(0, e.getSize());
      }
      File box = Carrier.place(c, all);
      if (box == null) throw new IOException("lugar");
      File dir = new File(box, "ps1/zip-" + g.id);
      Games.wipe(dir);
      dir.mkdirs();
      byte[] b = new byte[1 << 17];
      for (ZipEntry e : some) {
        File to = new File(dir, name(e.getName()));
        try (InputStream in = z.getInputStream(e); OutputStream out = new FileOutputStream(to)) {
          for (int n; (n = in.read(b)) > 0; ) {
            out.write(b, 0, n);
            done += n;
            if (going != null && !going.out(done, all)) {
              out.close();
              Games.wipe(dir);
              throw new InterruptedIOException();
            }
          }
        }
      }
      Moment.bytes(new File(dir, "pronto.txt"), name(g.inner).getBytes("UTF-8"));
      return ready(dir);
    }
  }

  /** The file that opens a disc that was already taken out. Null: it was not, or not all of it. */
  private static File ready(File dir) throws IOException {
    byte[] b = Games.read(new File(dir, "pronto.txt"));
    if (b == null) return null;
    File f = new File(dir, new String(b, "UTF-8"));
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
