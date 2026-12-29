package os.cloudpanels.play;

import android.content.Context;
import android.os.Environment;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Goes through the tablet and the card, looking for games. */
final class Finder {
  private static final int DEEP = 9, MANY = 60000;
  private static final String LIKELY = ".*(jogo|game|juego|jeu|gioc|spiel|rom|emul|retro|nes|snes|nintend|mega|sega|genesis|master|gear|boy|gb|gba|atari|2600|playst|psx|ps1|bluetooth|download|cloude).*";
  private final Context c;
  private final Map<String, Game> found = new LinkedHashMap<>();
  private int seen;
  volatile boolean stop;
  /** How many were found so far. */
  volatile int count;

  Finder(Context c) {
    this.c = c.getApplicationContext();
  }

  /** The memory of the tablet, the card, and whatever else is plugged in. */
  static List<File> roots(Context c) {
    Set<String> l = new LinkedHashSet<>();
    l.add(Environment.getExternalStorageDirectory().getAbsolutePath());
    for (String p : new String[] {"/storage/extSdCard", "/mnt/extSdCard", "/storage/sdcard1", "/mnt/sdcard/external_sd", "/storage/usbcard1", "/mnt/usbhost1", "/storage/UsbDriveA"}) {
      File f = new File(p);
      if (f.isDirectory() && f.canRead()) l.add(p);
    }
    File[] mount = new File("/storage").listFiles();
    if (mount != null) for (File f : mount) if (f.isDirectory() && f.canRead() && f.getName().matches("[a-fA-F0-9]{4}-[a-fA-F0-9]{4}")) l.add(f.getPath());
    List<File> out = new ArrayList<>();
    Set<String> real = new HashSet<>();
    for (String p : l)
      try {
        if (real.add(new File(p).getCanonicalPath())) out.add(new File(p));
      } catch (IOException e) {
        out.add(new File(p));
      }
    return out;
  }

  /** Everywhere. */
  Collection<Game> everywhere() {
    for (File f : roots(c)) walk(f, 0, false);
    // Its own folder on the card, where the ones of MEGA are kept.
    for (File f : c.getExternalFilesDirs("Jogos")) if (f != null) walk(f, 1, true);
    return found.values();
  }

  /** One folder, chosen by him: in there every ZIP is looked into. */
  Collection<Game> in(File folder) {
    walk(folder, 0, true);
    return found.values();
  }

  private void walk(File dir, int depth, boolean sure) {
    if (stop || depth > DEEP || seen > MANY) return;
    File[] all = dir.listFiles();
    if (all == null) return;
    boolean likely = sure || dir.getName().toLowerCase(Locale.US).matches(LIKELY);
    // The discs first: they are more than one file each, and the parts of one are not games.
    Set<String> parts = new HashSet<>();
    for (Game g : discs(all, parts)) if (found.put(g.id, g) == null) count++;
    for (File f : all) {
      if (stop) return;
      seen++;
      String n = f.getName();
      if (n.startsWith(".") || parts.contains(n.toLowerCase(Locale.US))) continue;
      if (Machine.ending(n).isEmpty() || f.isDirectory()) {
        // The folders of the other apps, and the photos, are none of our business.
        // And what was taken out of a ZIP is the game of that ZIP.
        if (f.isDirectory() && !(depth == 0 && n.matches("Android|DCIM|LOST\\.DIR")) && !n.matches("zip-[0-9a-f]{16}")) walk(f, depth + 1, likely);
      } else if (likely || Machine.named(n) != null) {
        Game g = of(f, likely);
        if (g != null && found.put(g.id, g) == null) count++;
      }
    }
  }

  /** The games in discs that these files make; and in parts, in small letters, the names of the files that they take. */
  static List<Game> discs(File[] all, Set<String> parts) {
    List<Game> out = new ArrayList<>();
    if (all == null) return out;
    for (Disc.Pack p : Disc.in(all, parts)) {
      File f = p.discs.get(0);
      Game g = new Game(Machine.PS1, f.getPath(), null, p.size);
      if (p.discs.size() > 1) {
        g.title = Covers.pretty(Disc.same(f.getName()) + ".");
        g.discs = new String[p.discs.size()];
        for (int i = 0; i < g.discs.length; i++) g.discs[i] = p.discs.get(i).getPath();
      }
      out.add(g);
    }
    // They may also come each one in its ZIP.
    Map<String, TreeMap<Integer, File>> boxes = new LinkedHashMap<>();
    for (File f : all) {
      String n = f.getName();
      if (!Disc.boxed(n) || !f.isFile() || f.length() > Disc.most("zip")) continue;
      String k = Disc.same(n).toLowerCase(Locale.US);
      TreeMap<Integer, File> m = boxes.get(k);
      if (m == null) boxes.put(k, m = new TreeMap<>());
      if (!m.containsKey(Disc.number(n))) m.put(Disc.number(n), f);
    }
    for (TreeMap<Integer, File> m : boxes.values()) {
      File f = m.firstEntry().getValue();
      Game g = zipped(f);
      if (g == null || g.machine != Machine.PS1) continue;
      g.title = Covers.pretty(Disc.same(f.getName()) + ".");
      if (m.size() > 1) g.discs = new String[m.size()];
      int i = 0;
      for (File x : m.values()) {
        parts.add(x.getName().toLowerCase(Locale.US));
        if (g.discs != null) g.discs[i++] = x.getPath();
      }
      out.add(g);
    }
    return out;
  }

  /** The game in a file. Null: it is something else. */
  static Game of(File f, boolean likely) {
    String n = f.getName(), e = Machine.ending(n);
    long size = f.length();
    if (e.equals("zip")) return likely && size > 512 && size <= Disc.most(e) ? zipped(f) : null;
    if (size < 512 || size > 64L << 20) return null;
    Machine m = Machine.named(n);
    if (m == null && !e.equals("bin") && !e.equals("rom") || m == Machine.PS1) return null;
    if (m == null && !likely) return null;
    // Endings that other files use too: a look inside tells.
    if (m == null || e.equals("md") || e.equals("dmg") || e.equals("gen") || e.equals("fig")) {
      byte[] head = head(f);
      Machine in = Machine.inside(head, size);
      if (m == null) m = in;
      else if (m == Machine.MD && in != Machine.MD) return null;
      else if (e.equals("dmg") && !(head.length > 0x105 && (head[0x104] & 255) == 0xce && (head[0x105] & 255) == 0xed)) return null;
    }
    return m == null ? null : new Game(m, f.getPath(), null, size);
  }

  private static byte[] head(File f) {
    byte[] b = new byte[0x200];
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
      in.readFully(b);
      return b;
    } catch (IOException e) {
      return new byte[0];
    }
  }

  /** A ZIP with a game inside, and not with pages. */
  private static Game zipped(File f) {
    try (ZipFile z = new ZipFile(f)) {
      if (z.size() > 200) return null;
      Game best = Zips.disc(f, z);
      if (best != null || z.size() > 60) return best;
      for (Enumeration<? extends ZipEntry> all = z.entries(); all.hasMoreElements(); ) {
        ZipEntry e = all.nextElement();
        String n = e.getName();
        if (e.isDirectory() || e.getSize() < 512 || e.getSize() > 64L << 20) continue;
        Machine m = Machine.named(n);
        if (m == null && Machine.ending(n).equals("bin")) {
          byte[] b = new byte[0x200];
          try (DataInputStream in = new DataInputStream(z.getInputStream(e))) {
            in.readFully(b);
          } catch (IOException shorter) {
            b = new byte[0];
          }
          m = Machine.inside(b, e.getSize());
        }
        if (m != null && !(Machine.ending(n).equals("md") && e.getSize() < 65536) && (best == null || e.getSize() > best.size)) best = new Game(m, f.getPath(), n, e.getSize());
      }
      return best;
    } catch (IOException | RuntimeException broken) {
      return null;
    }
  }
}
