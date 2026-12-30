package os.cloudpanels.play;

import android.content.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.*;

/** What was seen inside of a file, also of one that is far away, without bringing it: which games it has or, without any, why. */
public final class Peek {
  /** Why there is no game for here. The first ones are in Crate. */
  static final int NOTHING = 20, LARGE = 22, CONSOLE = 23, KIND = 24, COMMON = 25;
  /** How large a file that has others inside may be: no cartridge, and no board, is near that. */
  static final long SOME = 512L << 20;

  /** Of which console. Null: there is none, or they are of more than one. */
  Machine machine;
  /** How many games there are. */
  int games;
  /** How much it takes, once out. */
  long size;
  /** How many pictures it has, and how many files in all; as far as was seen, when there are more. */
  int pictures, files;
  boolean more;
  /** 0: nothing is wrong. */
  int why;

  // ---- Looking --------------------------------------------------------------------------------------------------------

  /** One that is in MEGA. It asks for some hundreds of KB. Not on the main thread. stop: where to say that it is not wanted any more. */
  static Peek at(Depot.Item i, Blocks[] stop) throws Exception {
    Peek l = new Peek();
    l.why = i.why;
    if (l.why != 0) return l;
    Blocks b = new Blocks(i.source());
    if (stop != null) stop[0] = b;
    try {
      return in(b, i.name);
    } catch (Box.Shut e) {
      l.why = e.why;
      return l;
    }
  }

  /** What there is in these bytes, whose file has this name. */
  static Peek in(Blocks b, String name) throws IOException {
    try (Box box = Box.open(b)) {
      if (box != null) {
        Peek l = in(box, name);
        if (l.more) l.size = Math.max(l.size, 2 * b.size()); // About that.
        return l;
      }
    }
    Peek l = new Peek();
    l.files = 1;
    String e = Machine.ending(name);
    Machine m = e.equals("bin") || e.equals("rom") ? Machine.inside(b.some(0, 0x200)) : Machine.named(name);
    if (m == null) l.why = NOTHING;
    else l.found(m);
    return l;
  }

  private void found(Machine m) {
    machine = games == 0 || machine == m ? m : null;
    games++;
  }

  /** name: the one of the box itself, which for a board of an arcade is all that there is to know it. */
  static Peek in(Box b, String name) throws IOException {
    Peek l = new Peek();
    l.files = b.all.size();
    l.more = b.more;
    for (Box.One o : b.all) if (ArchiveIndex.image(o.name)) l.pictures++;
    for (Box.One o : cartridges(b)) {
      l.size += o.size;
      l.found(of(b, o));
    }
    if (l.games == 0 && board(b, name)) l.found(Machine.MAME);
    if (l.games == 0) l.why = b.torn ? Crate.BROKEN : l.pictures == 0 && Board.part(name) ? COMMON : NOTHING;
    return l;
  }

  /** Whether it is the box of a board of an arcade: it has the name of one, and what it has inside is neither pages nor papers. */
  static boolean board(Box b, String name) {
    if (!Board.is(name) || b.all.isEmpty()) return false;
    int other = 0;
    for (Box.One o : b.all) if (ArchiveIndex.image(o.name) || Machine.ending(o.name).matches("txt|pdf|html?|xml|mp3|docx?|epub|exe|apk")) other++;
    return other * 3 < b.all.size();
  }

  // ---- What of a box is of a game ---------------------------------------------------------------------------------------

  /** The cartridges that it has. */
  static List<Box.One> cartridges(Box b) throws IOException {
    List<Box.One> l = new ArrayList<>();
    int doubts = 0;
    for (Box.One o : b.all) {
      String n = Zips.name(o.name), e = Machine.ending(n);
      if (n.startsWith(".") || o.size < 1024 || o.size > 64L << 20) continue;
      if (e.equals("bin") || e.equals("rom")) {
        if (o.size >= 65536 && doubts++ < 12 && of(b, o) != null) l.add(o);
      } else if (Machine.file(n, o.size)) l.add(o);
    }
    return l;
  }

  /** Of which console one of them is. */
  static Machine of(Box b, Box.One o) throws IOException {
    String n = Zips.name(o.name), e = Machine.ending(n);
    return e.equals("bin") || e.equals("rom") ? Machine.inside(b.head(o, 0x200)) : Machine.named(n);
  }

  // ---- In words ---------------------------------------------------------------------------------------------------------------

  /** Why there is no game for here, in words. */
  String words() {
    return why == NOTHING && pictures > 1 ? T.s("There are {0} pictures inside, and no game.", pictures + (more ? "+" : "")) : words(why);
  }

  static String words(int why) {
    switch (why) {
      case Crate.BROKEN: return T.s("The file is damaged or incomplete.");
      case Crate.LOCKED: return T.s("It has a password, and files with a password do not open here. Open it on the phone and send what is inside.");
      case Crate.PARTS: return T.s("It was split into parts, and one of them is missing.");
      case Crate.MEMORY: return T.s("Opening it takes more memory than the tablet has. As a .zip it opens.");
      case Crate.ROOM: return T.s("There is no more room on the card.");
      case LARGE: return T.s("It is too large for the consoles that are here.");
      case COMMON: return T.s("It is not a game: it is what several games of the arcades have in common. It comes along with them.");
      case CONSOLE: return T.s("It is of a console that is not here.");
      case Crate.STRANGE:
      case KIND: return T.s("Files of this kind do not open here. As a .zip it opens.");
      default: return T.s("There is no game in this file.");
    }
  }

  /** What it is, in a few words. */
  String what() {
    if (games == 0) return words();
    String m = machine == null ? T.s("More than one console") : machine.title();
    return games > 1 ? m + "   ·   " + T.s("{0} games", games + (more ? "+" : "")) : m;
  }

  // ---- What was already seen ----------------------------------------------------------------------------------------------------

  private static SharedPreferences seen(Context c) {
    return c.getSharedPreferences("vistos", 0);
  }

  /** What was seen in this one another day. Null: nobody looked. */
  static Peek had(Context c, Depot.Item i) {
    String[] v = seen(c).getString(i.key(), "").split("\\|");
    if (v.length < 8 || !v[2].equals("m")) return null; // The ones from when there were other consoles here are looked into again.
    Peek l = new Peek();
    try {
      l.machine = Machine.of(v[0]);
      l.games = Integer.parseInt(v[1]);
      l.size = Long.parseLong(v[3]);
      l.pictures = Integer.parseInt(v[4]);
      l.files = Integer.parseInt(v[5]);
      l.why = Integer.parseInt(v[6]);
      l.more = v[7].equals("+");
    } catch (NumberFormatException e) {
      return null;
    }
    return l;
  }

  /** ids: the games that came of it to the shelf, or null. */
  void keep(Context c, Depot.Item i, Collection<Game> came) {
    if (why == Crate.FAR || why == Crate.STOPPED) return;
    SharedPreferences p = seen(c);
    SharedPreferences.Editor e = p.edit();
    if (p.getAll().size() > 4000) e.clear();
    StringBuilder s = new StringBuilder();
    s.append(machine == null ? "" : machine.id).append('|').append(games).append("|m|").append(size).append('|').append(pictures).append('|').append(files).append('|').append(why).append('|').append(more ? "+" : ".");
    if (came != null) for (Game g : came) s.append('|').append(g.id);
    e.putString(i.key(), s.toString()).apply();
  }

  /** Whether everything that came of this one is still on the shelf. */
  static boolean came(Context c, Depot.Item i, Games g) {
    String[] v = seen(c).getString(i.key(), "").split("\\|");
    for (int n = 8; n < v.length; n++) {
      Game x = g.get(v[n]);
      if (x == null || x.gone) return false;
    }
    return v.length > 8;
  }
}
