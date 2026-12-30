package os.cloudpanels.play;

import java.util.*;
import os.cloudpanels.cloude.T;

/** The consoles, each with what makes it look and work like itself. */
public enum Machine {
  SNES("snes", "snes9x", "sfc smc swc fig", 0xff8d7bdc),
  MD("md", "picodrive", "md gen smd 68k", 0xff3f7fd0),
  GBA("gba", "gpsp", "gba agb", 0xff6a63d6),
  /** The machines of the arcades. Its games are boxes, and it is the name of the box that says which one it is: see Board. */
  MAME("mame", "mame", "", 0xffff7a3c);

  // The buttons, as the engines know them. The last two are only of the controllers of Bluetooth.
  static final int B = 0, Y = 1, SELECT = 2, START = 3, UP = 4, DOWN = 5, LEFT = 6, RIGHT = 7, A = 8, X = 9, L = 10, R = 11, L2 = 12, R2 = 13, L3 = 14, R3 = 15;

  /** What it is called in the folders, and never changes. */
  public final String id;
  final String engine;
  private final Set<String> endings;
  private final String files;
  /** The colour of its things on the shelf. */
  public final int color;

  Machine(String id, String engine, String endings, int color) {
    this.id = id;
    this.engine = engine;
    this.endings = endings.isEmpty() ? Collections.<String>emptySet() : new HashSet<>(Arrays.asList(endings.split(" ")));
    files = "." + endings.replace(" ", ", .");
    this.color = color;
  }

  /** How the names of its files end. */
  String endings() {
    return files;
  }

  public String title() {
    switch (this) {
      case SNES: return "Super Nintendo";
      case MD: return "Mega Drive";
      case GBA: return "Game Boy Advance";
      default: return T.s("Arcade");
    }
  }

  /** The one that goes in the hand: its screen has a net of points, and not lines. */
  boolean pocket() {
    return this == GBA;
  }

  static Machine of(String id) {
    for (Machine m : values()) if (m.id.equals(id)) return m;
    return null;
  }

  static String ending(String name) {
    int at = name.lastIndexOf('.');
    return at < 0 ? "" : name.substring(at + 1).toLowerCase(Locale.US);
  }

  /** The one that a file is for, by its name. Null: it is not a game, or it may be of more than one. */
  public static Machine named(String file) {
    String e = ending(file);
    for (Machine m : values()) if (m.endings.contains(e)) return m;
    return null;
  }

  /** Whether a file that is far away is a game, as far as its name and its size tell. The .md of the Mega Drive is also how many people end the name of a text, which is small. */
  public static boolean file(String name, long size) {
    if (size < 1024 || size > 64L << 20 || name.startsWith(".") || named(name) == null) return false;
    return !ending(name).equals("md") || size >= 65536 && size <= 12 << 20;
  }

  /** Of the files that end in .bin, the ones of the Mega Drive say so inside. */
  static Machine inside(byte[] head) {
    if (head.length < 0x110) return null;
    return new String(head, 0x100, 16, java.nio.charset.Charset.forName("US-ASCII")).contains("SEGA") ? MD : null;
  }

  /** As the public collection of covers calls it. */
  String library() {
    switch (this) {
      case SNES: return "Nintendo - Super Nintendo Entertainment System";
      case MD: return "Sega - Mega Drive - Genesis";
      case GBA: return "Nintendo - Game Boy Advance";
      default: return "MAME";
    }
  }

  /** One that had games that shook what one had in the hands. */
  boolean shakes() {
    return this == GBA;
  }

  /** The library that runs this file. light: with the lighter sound, asked for by him. */
  String engine(java.io.File f, boolean light) {
    return this == SNES && (light || helped(f)) ? "snes9xleve" : engine;
  }

  /** Some cartridges of the Super Nintendo have a processor of their own, and they are twice as heavy. */
  private static boolean helped(java.io.File f) {
    try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(f, "r")) {
      long skip = in.length() % 1024 == 512 ? 512 : 0;
      for (int at : new int[] {0x7fc0, 0xffc0}) {
        if (in.length() < skip + at + 0x40) continue;
        byte[] h = new byte[0x40];
        in.seek(skip + at);
        in.readFully(h);
        // The sum of the file and its opposite are written side by side: that is how one knows that this is the place.
        int a = h[0x1c] & 255 | (h[0x1d] & 255) << 8, b = h[0x1e] & 255 | (h[0x1f] & 255) << 8;
        if ((a ^ b) != 0xffff) continue;
        int kind = h[0x16] & 255;
        return kind >= 0x13 && kind <= 0x1a || kind == 0x34 || kind == 0x35 || kind == 0x43 || kind == 0x45;
      }
    } catch (java.io.IOException e) {
      return false; // Whoever opens it will say.
    }
    return false;
  }

  /** Whether a game of the Mega Drive says that it knows the controller of six buttons: in the list of what it works with. */
  static boolean sixes(java.io.File f) {
    try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(f, "r")) {
      byte[] b = new byte[16];
      in.seek(0x190);
      in.readFully(b);
      for (byte c : b) if (c == '6') return true;
    } catch (java.io.IOException e) {
      return false; // Whoever opens it will say.
    }
    return false;
  }

  // ---- What it has to press ------------------------------------------------------------------------

  /** A button of the console: what is written on it and which one it is. */
  static final class Knob {
    final String name;
    final int bit;

    Knob(String name, int bit) {
      this.name = name;
      this.bit = bit;
    }
  }

  /**
   * The ones for the right thumb, from the left to the right and from the bottom up. six: with the other three of the Mega Drive; and of an
   * arcade, one with two rows of three, and then the first one is above, as in the ones where one fights.
   */
  Knob[] face(boolean six) {
    switch (this) {
      case SNES: return new Knob[] {new Knob("Y", Y), new Knob("B", B), new Knob("A", A), new Knob("X", X)};
      case MD: return six
          ? new Knob[] {new Knob("A", Y), new Knob("B", B), new Knob("C", A), new Knob("X", L), new Knob("Y", X), new Knob("Z", R)}
          : new Knob[] {new Knob("A", Y), new Knob("B", B), new Knob("C", A)};
      case GBA: return new Knob[] {new Knob("B", B), new Knob("A", A)};
      default: return six
          ? new Knob[] {new Knob("4", X), new Knob("5", L), new Knob("6", R), new Knob("1", B), new Knob("2", A), new Knob("3", Y)}
          : new Knob[] {new Knob("3", Y), new Knob("1", B), new Knob("2", A), new Knob("4", X)};
    }
  }

  /** One for each side: the first is of the left hand, the second of the right. */
  Knob[] shoulders() {
    return this == SNES || this == GBA ? new Knob[] {new Knob("L", L), new Knob("R", R)} : new Knob[0];
  }

  /** The small ones in the middle. */
  Knob[] middle(boolean six) {
    switch (this) {
      case MD: return six ? new Knob[] {new Knob("MODE", SELECT), new Knob("START", START)} : new Knob[] {new Knob("START", START)};
      case MAME: return new Knob[] {new Knob("COIN", SELECT), new Knob("START", START)};
      default: return new Knob[] {new Knob("SELECT", SELECT), new Knob("START", START)};
    }
  }

  /** What the engine is told, for this console to be at its best on this tablet. */
  void prepare(Map<String, String> o) {
    switch (this) {
      case SNES:
        o.put("snes9x_2005_frameskip", "auto");
        break;
      case MD:
        o.put("picodrive_frameskip", "auto");
        break;
      case GBA:
        o.put("gpsp_frameskip", "auto");
        o.put("gpsp_rtc_time_source", "system");
        // The fast way is made for ARM; in the emulator, which is of another kind, nothing would show.
        if (System.getProperty("os.arch", "").matches("i.86|x86.*")) o.put("gpsp_drc", "disabled");
        break;
      default:
        String[] all = {
          // What its authors say about the games, in the first seconds, stays: they ask for it.
          "frameskip", "auto",
          // Each board with the processor that is written for this tablet, where it is known to do well.
          "cyclone_mode", "default",
          // The drawings that were on the glass of some of them take memory, and the picture has its own frame here.
          "display_artwork", "disabled", "vector_resolution", "640x480", "autosave_hiscore", "default"
        };
        for (int i = 0; i < all.length; i += 2) o.put("mame2003-plus_" + all[i], all[i + 1]);
    }
  }
}
