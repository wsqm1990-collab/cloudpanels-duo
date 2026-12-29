package os.cloudpanels.play;

import android.content.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.*;

/** What was seen inside of a file, also of one that is far away, without bringing it: which games it has or, without any, why. */
public final class Peek {
  /** Why there is no game for here. The first ones are in Crate. */
  static final int NOTHING = 20, OTHER = 21, LARGE = 22, CONSOLE = 23, KIND = 24;

  /** Of which console. Null: there is none, or they are of more than one. */
  Machine machine;
  /** How many games there are; and of how many discs, when it is only one and in discs. */
  int games, discs;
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
    if (i.why != 0) {
      Peek l = new Peek();
      l.why = i.why;
      return l;
    }
    // Of a game in more than one file, the one where the game is: the list of the tracks says nothing of it.
    Depot.Item main = i;
    if (i.parts != null && !i.split) {
      main = null;
      for (Depot.Item p : i.parts) if (Box.is(p.name) && !Machine.ending(p.name).equals("ecm") || Disc.whole(Machine.ending(p.name)) || Disc.first(p.name)) if (main == null || Disc.number(p.name) < Disc.number(main.name)) main = p;
      if (main == null) for (Depot.Item p : i.parts) if (main == null || p.size > main.size) main = p;
    }
    Blocks b = new Blocks(main.source());
    if (stop != null) stop[0] = b;
    Peek l;
    try {
      l = in(b, main.name);
    } catch (Box.Shut e) {
      l = new Peek();
      l.why = e.why;
    }
    if (i.parts == null || i.split || l.games == 0) return l;
    Set<Integer> n = new HashSet<>();
    long all = 0;
    boolean boxed = false;
    for (Depot.Item p : i.parts) {
      if (Disc.number(p.name) > 0) n.add(Disc.number(p.name));
      boxed |= Box.is(p.name);
      all += p.size;
    }
    if (l.machine == Machine.PS1) l.discs = Math.max(l.discs, n.size());
    // Of the other discs, about as much as of the first.
    if (boxed && main.size > 0) l.size = l.size * Math.max(all, main.size) / main.size;
    else l.size = 0;
    return l;
  }

  /** What there is in these bytes, whose file has this name. */
  static Peek in(Blocks b, String name) throws IOException {
    try (Box box = Box.open(b, name)) {
      if (box != null) {
        Peek l = in(box);
        if (l.more) l.size = Math.max(l.size, 2 * b.size()); // About that.
        return l;
      }
    }
    Peek l = new Peek();
    l.files = 1;
    String e = Machine.ending(name);
    if (Disc.whole(e) || Disc.track(e) && b.size() > 2 << 20 || Machine.named(name) == null && !e.equals("bin")) {
      if (Disc.ours(b)) l.found(Machine.PS1);
      else l.why = Machine.inside(b.some(0, 0x200), b.size()) == Machine.MD ? 0 : OTHER;
      if (l.why == 0 && l.games == 0) l.found(Machine.MD);
      return l;
    }
    Machine m = e.equals("bin") ? Machine.inside(b.some(0, 0x200), b.size()) : Machine.named(name);
    if (m == null) l.why = NOTHING;
    else l.found(m);
    return l;
  }

  private void found(Machine m) {
    machine = games == 0 || machine == m ? m : null;
    games++;
    if (m.disc()) discs = Math.max(1, discs);
  }

  static Peek in(Box b) throws IOException {
    Peek l = new Peek();
    l.files = b.all.size();
    l.more = b.more;
    for (Box.One o : b.all) if (ArchiveIndex.image(o.name)) l.pictures++;
    Box.One first = disc(b);
    if (first != null && (Disc.whole(Machine.ending(first.name)) || Disc.ours(b.head(first, Disc.HEAD)))) {
      Set<String> all = new HashSet<>(), names = new HashSet<>();
      for (Box.One o : discs(b)) {
        l.size += Math.max(0, o.size);
        String e = Machine.ending(o.name), n = Zips.name(o.name);
        if (!Disc.whole(e) && !Disc.first(n)) continue;
        all.add(Disc.set(n).toLowerCase(Locale.US) + Disc.number(n) + (Covers.poor(Disc.bare(n)) ? Zips.folder(o.name) : ""));
        names.add(Covers.poor(Disc.bare(n)) ? "" : Disc.set(n).toLowerCase(Locale.US));
      }
      l.machine = Machine.PS1;
      l.games = Math.max(1, names.size());
      l.discs = l.games > 1 ? 1 : Math.max(1, all.size());
      return l;
    }
    for (Box.One o : cartridges(b)) {
      l.size += o.size;
      l.found(of(b, o));
    }
    if (l.games == 0) l.why = first != null ? OTHER : b.torn ? Crate.BROKEN : NOTHING;
    return l;
  }

  // ---- What of a box is of a game ---------------------------------------------------------------------------------------

  /** Everything that is of its discs. */
  static List<Box.One> discs(Box b) {
    List<Box.One> l = new ArrayList<>();
    for (Box.One o : b.all) {
      String e = Machine.ending(o.name);
      if (Disc.track(e) || Disc.whole(e) || Disc.list(e) || Disc.beside(e)) l.add(o);
    }
    return l;
  }

  /** Where the first of its discs begins: the first that is large enough, and not one of music. Null: it has none. */
  static Box.One disc(Box b) {
    Box.One best = null;
    for (int music = 0; music < 2 && best == null; music++)
      for (Box.One o : b.all) {
        String n = Zips.name(o.name), e = Machine.ending(n);
        if ((Disc.whole(e) || Disc.track(e) && (music == 1 || Disc.first(n))) && o.size > 4 << 20 && !n.startsWith(".") && (best == null || Disc.number(n) < Disc.number(Zips.name(best.name)))) best = o;
      }
    return best;
  }

  /** The games of all the other consoles that it has. */
  static List<Box.One> cartridges(Box b) throws IOException {
    List<Box.One> l = new ArrayList<>();
    int doubts = 0;
    for (Box.One o : b.all) {
      String n = Zips.name(o.name), e = Machine.ending(n);
      if (n.startsWith(".") || o.size < 1024 || o.size > 64L << 20) continue;
      Machine m = Machine.named(n);
      if (e.equals("bin") || e.equals("rom")) {
        if (doubts++ < 12 && of(b, o) != null) l.add(o);
      } else if (m != null && m != Machine.PS1 && Machine.file(n, o.size)) l.add(o);
    }
    return l;
  }

  /** Of which console one of them is. */
  static Machine of(Box b, Box.One o) throws IOException {
    String n = Zips.name(o.name), e = Machine.ending(n);
    return e.equals("bin") || e.equals("rom") ? Machine.inside(b.head(o, 0x200), o.size) : Machine.named(n);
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
      case OTHER: return T.s("It is a disc, but not of the first PlayStation.");
      case LARGE: return T.s("It is too large for the first PlayStation: it must be of another console.");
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
    return games > 1 ? m + "   ·   " + T.s("{0} games", games + (more ? "+" : "")) : discs > 1 ? m + "   ·   " + T.s("{0} discs", discs) : m;
  }

  // ---- What was already seen ----------------------------------------------------------------------------------------------------

  private static SharedPreferences seen(Context c) {
    return c.getSharedPreferences("vistos", 0);
  }

  /** What was seen in this one another day. Null: nobody looked. */
  static Peek had(Context c, Depot.Item i) {
    String[] v = seen(c).getString(i.key(), "").split("\\|");
    if (v.length < 8) return null;
    Peek l = new Peek();
    try {
      l.machine = Machine.of(v[0]);
      l.games = Integer.parseInt(v[1]);
      l.discs = Integer.parseInt(v[2]);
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
    s.append(machine == null ? "" : machine.id).append('|').append(games).append('|').append(discs).append('|').append(size).append('|').append(pictures).append('|').append(files).append('|').append(why).append('|').append(more ? "+" : ".");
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
