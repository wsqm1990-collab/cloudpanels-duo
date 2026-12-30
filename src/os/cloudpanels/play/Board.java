package os.cloudpanels.play;

import android.content.res.AssetManager;
import java.io.*;
import java.util.*;

/**
 * One board of the arcades, as the engine knows it. A game of an arcade is a .zip with a short name that never changes, and the name says
 * which board it is: sf2.zip, pacman.zip. Some need what is in the .zip of another one: of the game that they are a version of, or of what all
 * the boards of one maker had in common.
 */
final class Board {
  /** The short name, and the one of the board where it gets what it does not have. Empty: it has everything. */
  final String name, from, title, year;
  final int buttons;
  /** Its screen stands up; it may be too much for the tablet; it needs a disc, that nobody keeps with it; it does not run well, not even in the engine; it is only what others have in common. */
  final boolean tall, heavy, disc, bad, common;

  private Board(String line) {
    String[] l = line.split("\t", 5);
    name = l[0];
    from = l[1];
    year = l[2];
    String how = l[3];
    title = l[4];
    buttons = how.charAt(0) - '0';
    tall = how.indexOf('v') > 0;
    bad = how.indexOf('x') > 0;
    heavy = how.indexOf('z') > 0;
    disc = how.indexOf('c') > 0;
    common = how.indexOf('b') > 0;
  }

  // ---- The list -------------------------------------------------------------------------------------------------

  private static AssetManager assets;
  /** The file as it is, in the order of the names, and where each line begins. */
  private static byte[] all;
  private static int[] lines;

  /** Where the list is: said as the app begins. It is only read when someone asks for the first name. */
  static void from(AssetManager a) {
    assets = a;
  }

  private static synchronized boolean ready() {
    if (all != null) return all.length > 0;
    if (assets == null) return false;
    all = new byte[0];
    try (InputStream in = assets.open("capas/placas.txt")) {
      ByteArrayOutputStream o = new ByteArrayOutputStream(300000);
      byte[] b = new byte[1 << 16];
      for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
      byte[] t = o.toByteArray();
      int n = 0;
      for (byte c : t) if (c == '\n') n++;
      int[] at = new int[n];
      for (int i = 0, k = 0, from = 0; i < t.length; i++)
        if (t[i] == '\n') {
          at[k++] = from;
          from = i + 1;
        }
      lines = at;
      all = t;
      return true;
    } catch (IOException e) {
      android.util.Log.w("duo", "placas", e);
      return false;
    }
  }

  /** By the name of the file: with its ending or without it. Null: no board has this name. */
  static Board of(String file) {
    String s = file.substring(file.lastIndexOf('/') + 1).toLowerCase(Locale.US);
    if (s.endsWith(".zip")) s = s.substring(0, s.length() - 4);
    if (s.isEmpty() || s.length() > 16 || !ready()) return null;
    for (int a = 0, b = lines.length - 1; a <= b; ) {
      int m = (a + b) >>> 1, c = compare(s, lines[m]);
      if (c == 0) return new Board(line(lines[m]));
      if (c < 0) b = m - 1;
      else a = m + 1;
    }
    return null;
  }

  private static int compare(String s, int at) {
    for (int i = 0; ; i++) {
      int a = i < s.length() ? s.charAt(i) : -1, b = all[at + i] == '\t' ? -1 : all[at + i];
      if (a != b) return a - b;
      if (a < 0) return 0;
    }
  }

  private static String line(int at) {
    int end = at;
    while (all[end] != '\n') end++;
    try {
      return new String(all, at, end - at, "UTF-8");
    } catch (UnsupportedEncodingException never) {
      throw new IllegalStateException(never);
    }
  }

  /** Whether a file with this name may be a game of an arcade: a .zip with the name of a board. */
  static boolean is(String file) {
    if (!Machine.ending(file).equals("zip")) return false;
    Board b = of(file);
    return b != null && !b.common;
  }

  /** The same, also of the ones that are only for others to use. */
  static boolean part(String file) {
    return Machine.ending(file).equals("zip") && of(file) != null;
  }

  /** The other boards that this one needs, the nearest first. */
  List<Board> needs() {
    List<Board> l = new ArrayList<>();
    for (Board b = this; !b.from.isEmpty() && l.size() < 4; l.add(b)) if ((b = of(b.from)) == null) break;
    return l;
  }

  /** Its name for people: without what tells one version from another. */
  String called() {
    // Twice: some have one inside of the other, as in "(World[Q] set 1)".
    String in = "\\s*[(\\[][^()\\[\\]]*[)\\]]", s = title.replaceAll(in, "").replaceAll(in, "").replaceAll("\\)+$", "").trim();
    // Two names, the one of Japan and the one of the others: the first is enough, unless it is only a piece of one.
    int cut = s.indexOf(" / ");
    if (cut > 3) s = s.substring(0, cut);
    return s.isEmpty() ? title : s;
  }

  /** Which version it is: "World 910522". Empty: there is nothing to tell. */
  String version() {
    int at = title.indexOf('('), end = title.lastIndexOf(')');
    return at > 0 && end > at ? title.substring(at + 1, end).replaceAll("\\[[^\\]]*\\]", "").replace(") (", ", ") : "";
  }
}
