package os.cloudpanels.play;

import android.content.Context;
import android.os.Environment;
import java.io.*;
import java.util.*;

/** Goes through the tablet and the card, looking for games. */
final class Finder {
  private static final int DEEP = 9, MANY = 60000;
  private static final String LIKELY = ".*(jogo|game|juego|jeu|gioc|spiel|rom|emul|retro|snes|nintend|mega|sega|genesis|boy|gba|mame|arcade|fliperama|neo.?geo|cps|bluetooth|download|cloude).*";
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

  /** One folder, chosen by him: in there every box is looked into. */
  Collection<Game> in(File folder) {
    walk(folder, 0, true);
    return found.values();
  }

  private void walk(File dir, int depth, boolean sure) {
    if (stop || depth > DEEP || seen > MANY) return;
    File[] all = dir.listFiles();
    if (all == null) return;
    boolean likely = sure || dir.getName().toLowerCase(Locale.US).matches(LIKELY);
    for (File f : all) {
      if (stop) return;
      seen++;
      String n = f.getName();
      if (n.startsWith(".")) continue;
      if (Machine.ending(n).isEmpty() || f.isDirectory()) {
        // The folders of the other apps, and the photos, are none of our business.
        if (f.isDirectory() && !(depth == 0 && n.matches("Android|DCIM|LOST\\.DIR"))) walk(f, depth + 1, likely);
      } else if (likely || Machine.named(n) != null) {
        for (Game g : of(f, likely)) if (found.put(g.id, g) == null) count++;
      }
    }
  }

  /** The games in a file: one, or none; more than one only in a box. */
  static List<Game> of(File f, boolean likely) {
    String n = f.getName(), e = Machine.ending(n);
    long size = f.length();
    if (Box.is(n)) return likely && size > 512 && size <= Peek.SOME ? boxed(f) : Collections.<Game>emptyList();
    Game g = Box.part(n) > 1 ? null : loose(f, n, e, size, likely);
    return g == null ? Collections.<Game>emptyList() : Collections.singletonList(g);
  }

  private static Game loose(File f, String n, String e, long size, boolean likely) {
    if (size < 512 || size > 64L << 20) return null;
    Machine m = Machine.named(n);
    if (m == null && (!likely || !e.equals("bin") && !e.equals("rom"))) return null;
    // Endings that other files use too: a look inside tells.
    if (m == null || e.equals("md") || e.equals("gen") || e.equals("fig")) {
      Machine in = Machine.inside(head(f));
      if (m == null) m = in;
      else if (m == Machine.MD && in != Machine.MD) return null;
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

  /** The games in a box, and not the pages of a comic: all its cartridges or, without any, the board of an arcade that it is. */
  private static List<Game> boxed(File f) {
    List<Game> l = new ArrayList<>();
    try (Box b = Box.open(f)) {
      if (b.all.size() > 1500) return l;
      for (Box.One o : Peek.cartridges(b)) {
        Machine m = Peek.of(b, o);
        if (m != null) l.add(new Game(m, f.getPath(), o.name, o.size));
      }
      if (l.isEmpty() && Peek.board(b, f.getName())) l.add(new Game(Machine.MAME, f.getPath(), null, f.length()));
      return l;
    } catch (IOException | RuntimeException broken) {
      return l;
    }
  }
}
