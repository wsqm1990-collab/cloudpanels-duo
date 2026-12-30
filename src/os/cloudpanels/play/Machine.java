package os.cloudpanels.play;

import java.util.*;
import os.cloudpanels.cloude.T;

/** The consoles, each with what makes it look and work like itself. */
public enum Machine {
  NES("nes", "fceumm", "nes unf unif", 0xffd8504a),
  SNES("snes", "snes9x", "sfc smc swc fig", 0xff8d7bdc),
  MD("md", "picodrive", "md gen smd 68k", 0xff3f7fd0),
  SMS("sms", "picodrive", "sms sg", 0xffd05a3f),
  GG("gg", "picodrive", "gg", 0xff36a3a0),
  GB("gb", "gambatte", "gb dmg", 0xff8aa04a),
  GBC("gbc", "gambatte", "gbc cgb", 0xffc65fb0),
  GBA("gba", "gpsp", "gba agb", 0xff6a63d6),
  ATARI("atari", "stella", "a26", 0xffc9853a),
  PS1("ps1", "pcsx", "cue chd pbp m3u", 0xff7f8fae);

  // The buttons, as the engines know them.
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
    this.endings = new HashSet<>(Arrays.asList(endings.split(" ")));
    files = "." + endings.replace(" ", ", .");
    this.color = color;
  }

  /** How the names of its files end. */
  String endings() {
    return files;
  }

  public String title() {
    switch (this) {
      case NES: return T.s("NES");
      case SNES: return "Super Nintendo";
      case MD: return "Mega Drive";
      case SMS: return "Master System";
      case GG: return "Game Gear";
      case GB: return "Game Boy";
      case GBC: return "Game Boy Color";
      case GBA: return "Game Boy Advance";
      case PS1: return "PlayStation";
      default: return "Atari 2600";
    }
  }

  /** The same in few letters. */
  String brief() {
    switch (this) {
      case NES: return "NES";
      case SNES: return "SNES";
      case MD: return "Mega";
      case SMS: return "Master";
      case GG: return "Gear";
      case GB: return "GB";
      case GBC: return "Color";
      case GBA: return "Advance";
      case PS1: return "PS1";
      default: return "Atari";
    }
  }

  /** One that goes in the hand: its screen has a net of points, and not lines. */
  boolean pocket() {
    return this == GB || this == GBC || this == GBA || this == GG;
  }

  /** One whose games are discs: they are large, more than one file each, and a moment of them is large too. */
  boolean disc() {
    return this == PS1;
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

  /**
   * Whether a file that is far away is a game, as far as its name and its size tell. The .md of the Mega Drive is also how many
   * people end the name of a text, which is small; and the .dmg of the Game Boy, of the discs of the Mac.
   */
  public static boolean file(String name, long size) {
    if (Disc.far(name, size)) return true;
    if (size < 1024 || size > 64L << 20 || name.startsWith(".") || named(name) == null) return false;
    String e = ending(name);
    return e.equals("md") ? size >= 65536 && size <= 12 << 20 : !e.equals("dmg") || size <= 8 << 20 && size % 16384 == 0;
  }

  /** Of a file that is far away and is a part of a game in discs: the name that all the parts of that game have. Null: it is not. */
  public static String set(String name, long size) {
    return Disc.far(name, size) ? Disc.set(name) : Disc.boxed(name) && size > 2 << 20 ? Disc.same(name) : null;
  }

  /** Whether it is the part that says that it is a game, and not only a track, that may be of anything. */
  public static boolean head(String name) {
    String e = ending(name);
    return Disc.list(e) || Disc.whole(e) || Disc.boxed(name);
  }

  /** Of the files that end in .bin, the ones of the Mega Drive say so inside. */
  static Machine inside(byte[] head, long size) {
    if (head.length >= 0x110) {
      String s = new String(head, 0x100, 16, java.nio.charset.Charset.forName("US-ASCII"));
      if (s.contains("SEGA")) return MD;
    }
    return size > 0 && size <= 65536 && size % 1024 == 0 ? ATARI : null;
  }

  /** As the public collection of covers calls it. */
  String library() {
    switch (this) {
      case NES: return "Nintendo - Nintendo Entertainment System";
      case SNES: return "Nintendo - Super Nintendo Entertainment System";
      case MD: return "Sega - Mega Drive - Genesis";
      case SMS: return "Sega - Master System - Mark III";
      case GG: return "Sega - Game Gear";
      case GB: return "Nintendo - Game Boy";
      case GBC: return "Nintendo - Game Boy Color";
      case GBA: return "Nintendo - Game Boy Advance";
      case PS1: return "Sony - PlayStation";
      default: return "Atari - 2600";
    }
  }

  /** One that had games that shook what one had in the hands. */
  boolean shakes() {
    return this == PS1 || this == GB || this == GBC || this == GBA;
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

  /** The ones for the right thumb, from the left to the right and from the bottom up. six: with the other three of the Mega Drive. */
  Knob[] face(boolean six) {
    switch (this) {
      case SNES: return new Knob[] {new Knob("Y", Y), new Knob("B", B), new Knob("A", A), new Knob("X", X)};
      case MD: return six
          ? new Knob[] {new Knob("A", Y), new Knob("B", B), new Knob("C", A), new Knob("X", L), new Knob("Y", X), new Knob("Z", R)}
          : new Knob[] {new Knob("A", Y), new Knob("B", B), new Knob("C", A)};
      case SMS:
      case GG: return new Knob[] {new Knob("1", B), new Knob("2", A)};
      case ATARI: return new Knob[] {new Knob("●", B)};
      case PS1: return new Knob[] {new Knob("□", Y), new Knob("✕", B), new Knob("○", A), new Knob("△", X)};
      default: return new Knob[] {new Knob("B", B), new Knob("A", A)};
    }
  }

  /** One for each side: the first is of the left hand, the second of the right. The other two are above these. */
  Knob[] shoulders() {
    if (this == PS1) return new Knob[] {new Knob("L1", L), new Knob("R1", R), new Knob("L2", L2), new Knob("R2", R2)};
    return this == SNES || this == GBA ? new Knob[] {new Knob("L", L), new Knob("R", R)} : new Knob[0];
  }

  /** The small ones in the middle. */
  Knob[] middle(boolean six) {
    switch (this) {
      case MD: return six ? new Knob[] {new Knob("MODE", SELECT), new Knob("START", START)} : new Knob[] {new Knob("START", START)};
      case SMS: return new Knob[] {new Knob("PAUSE", START)};
      case GG: return new Knob[] {new Knob("START", START)};
      case ATARI: return new Knob[] {new Knob("SELECT", SELECT), new Knob("RESET", START)};
      default: return new Knob[] {new Knob("SELECT", SELECT), new Knob("START", START)};
    }
  }

  /** How many processors there are, also the ones that sleep. */
  static int hands() {
    int n = Runtime.getRuntime().availableProcessors();
    try (java.io.BufferedReader in = new java.io.BufferedReader(new java.io.FileReader("/sys/devices/system/cpu/present"))) {
      String s = in.readLine(); // "0-1"
      if (s != null) n = Math.max(n, 1 + Integer.parseInt(s.trim().replaceAll(".*[-,]", "")));
    } catch (java.io.IOException | NumberFormatException unknown) {
      // Then only the ones that it told.
    }
    return n;
  }

  /** What the engine is told, for this console to be at its best on this tablet. */
  void prepare(Map<String, String> o) {
    switch (this) {
      case NES:
        o.put("fceumm_sndquality", "High");
        break;
      case SNES:
        o.put("snes9x_2005_frameskip", "auto");
        break;
      case MD:
      case SMS:
      case GG:
        o.put("picodrive_frameskip", "auto");
        break;
      case GBA:
        o.put("gpsp_frameskip", "auto");
        o.put("gpsp_rtc_time_source", "system");
        // The fast way is made for ARM; in the emulator, which is of another kind, nothing would show.
        if (System.getProperty("os.arch", "").matches("i.86|x86.*")) o.put("gpsp_drc", "disabled");
        break;
      case ATARI:
        o.put("stella2014_mix_frames", "ghost_65"); // Many of its games draw half of the things in each picture.
        break;
      case PS1:
        o.put("pcsx_rearmed_frameskip_type", "auto");
        o.put("pcsx_rearmed_memcard2", "none");
        o.put("pcsx_rearmed_analog_combo", "disabled"); // L1 and R1 with SELECT are of the game.
        // The picture, the sound and the translation of the program go to the other processor. The engine only counts the ones that are awake
        // as it begins, and one of the two of this tablet may be asleep just then: the whole game would be made by the other alone.
        for (String part : new String[] {"gpu_thread_rendering", "drc_thread", "spu_thread"}) o.put("pcsx_rearmed_" + part, hands() > 1 ? "enabled" : "disabled");
        // What comes next in the disc, almost half a second of it: the card stops for a while now and then.
        o.put("pcsx_rearmed_cd_readahead", "64");
        if (System.getProperty("os.arch", "").matches("i.86|x86.*")) o.put("pcsx_rearmed_drc", "disabled");
        break;
      default:
        o.put("gambatte_rumble_level", "10");
        o.put("gambatte_gb_colorization", "auto");
        o.put("gambatte_gb_internal_palette", "GB - Pocket");
    }
  }
}
