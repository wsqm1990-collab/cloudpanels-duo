package os.cloudpanels.play;

import java.io.*;
import java.util.*;

/** The games that come inside another file: each one is taken out to the folder of its console. */
final class Zips {
  private Zips() {}

  static String name(String s) {
    return s.substring(Math.max(s.lastIndexOf('/'), s.lastIndexOf('\\')) + 1);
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

  /** The cartridges of a box, out of it, each one to the folder of its console. title: what the box is called, for the ones whose own name says nothing, such as "game.sfc". */
  static List<Game> cartridges(Box b, String title, File home, Going going, long all) throws IOException {
    Map<Box.One, File> to = new LinkedHashMap<>();
    Map<File, Machine> of = new LinkedHashMap<>();
    for (Box.One o : Peek.cartridges(b)) {
      Machine m = Peek.of(b, o);
      if (m == null) continue;
      File dir = new File(home, m.id);
      dir.mkdirs();
      String n = name(o.name);
      if (Covers.poor(Box.bare(n))) n = title + "." + Machine.ending(n);
      File f = free(dir, clean(n), o.size, of.keySet());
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
