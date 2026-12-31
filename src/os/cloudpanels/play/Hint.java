package os.cloudpanels.play;

import java.util.*;
import java.util.regex.Pattern;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.ArchiveIndex;

/** What a file that is far away seems to be, before anyone looks inside it: only by its name, its size and the folders where it is. */
public final class Hint {
  /** It is one; it seems one; only a look inside will tell; it is one, but it does not open here; it is something else. */
  public static final int GAME = 4, LIKELY = 3, MAYBE = 2, SHUT = 1, NO = 0;

  /** The folders that say that what they have are games. */
  private static final Pattern PLACE = Pattern.compile("(?<![a-z])(?:jogos?|games?|gaming|juegos?|jeux?|giochi|gioco|spiele?|roms?|emul\\w*|retro\\w*|s?nes|super ?nes|nintend\\w*|mega ?drive|sega|genesis|game ?boy\\w*|gba|cartuchos?|arcades?|fliperamas?|videogames?)(?![a-z])");
  /** What the people who keep games write after their names, and nobody else does. */
  private static final Pattern MARK =
      Pattern.compile(
          "\\((?:[^()]*, ?)?(?:usa|eua|europe|japan|world|brazil|france|germany|spain|italy|korea|asia|australia)(?:,[^()]*)?\\)|\\((?:en|ja),|\\[(?:!|u|e|j|ntsc[^\\]]*|pal[^\\]]*|b\\d|h\\d\\w*|t[+-][^\\]]*)\\]|\\bntsc\\b|\\(pal\\)|\\broms?\\b|\\((?:rev|unl|proto|beta|hack)\\b[^()]*\\)",
          Pattern.CASE_INSENSITIVE);
  /** Of consoles that are not in the app; and what does not open here. */
  private static final Set<String> OTHERS = set("nes unf unif sms sg gg gb gbc cgb dmg a26 n64 z64 v64 ndd nds dsi 3ds cia cci gcm rvz gcz wbfs wia wux nsp xci nsz cso dax pbp chd gdi cdi pce sgx a52 a78 lnx ngp ngc ws wsc vb 32x col int vec j64 jag"), KINDS = set("ace arj zst bz2 xz");

  /**
   * The machines of the arcades are not here, and their files are of a kind that nothing else is: a short name in a .zip, which says which
   * machine it was, in a folder that says that they are of the arcades. The same folder may have cartridges, when it speaks of their consoles.
   */
  private static final Pattern ARCADE = Pattern.compile("(?<![a-z])(?:arcades?|fliperamas?|recreativas?|mame\\d*(?:plus)?|fb ?neo|fb ?alpha|neo ?geo|cps ?\\d?)(?![a-z])"),
      HERE = Pattern.compile("(?<![a-z])(?:s?nes|super ?nes|nintend\\w*|mega ?drive|sega|genesis|game ?boy\\w*|gba)(?![a-z])"), SHORT = Pattern.compile("[a-z0-9_]{2,16}\\.(?:zip|7z)|[A-Z0-9_]{2,16}\\.(?:ZIP|7Z)");

  private Hint() {}

  private static Set<String> set(String s) {
    return new HashSet<>(Arrays.asList(s.split(" ")));
  }

  /** Whether the folders where something is say that it is a game. */
  static boolean place(String folders) {
    return PLACE.matcher(ArchiveIndex.norm(folders)).find();
  }

  /** Whether its own name does. */
  static boolean mark(String name) {
    return MARK.matcher(name).find();
  }

  /** Whether it is one of the machines of the arcades. */
  private static boolean arcade(String name, String folders) {
    if (!SHORT.matcher(name).matches()) return false;
    String in = ArchiveIndex.norm(folders);
    return ARCADE.matcher(in).find() && !HERE.matcher(in).find();
  }

  /** folders: where it is, as he sees it. */
  public static int of(String name, long size, String folders) {
    if (name.startsWith(".") || size < 14) return NO;
    String e = Machine.ending(name);
    boolean likely = place(folders) || mark(name);
    if (Box.part(name) > 0 || Box.is(name)) return size > Peek.SOME ? NO : arcade(name, folders) ? SHUT : likely ? LIKELY : size >= 1 << 15 ? MAYBE : NO;
    // The .bin of the Mega Drive: what is inside says that it is one.
    if (e.equals("bin")) return place(folders) && size >= 65536 && size <= 8 << 20 && size % 1024 == 0 ? LIKELY : NO;
    if (Machine.file(name, size)) return GAME;
    if (OTHERS.contains(e)) return size >= 1 << 13 ? SHUT : NO;
    return KINDS.contains(e) && likely && size >= 1 << 20 ? SHUT : NO;
  }

  /** Why one that is SHUT is so: one of the reasons in Peek. */
  public static int why(String name, long size) {
    String e = Machine.ending(name);
    return OTHERS.contains(e) || Box.is(name) ? Peek.CONSOLE : KINDS.contains(e) ? Peek.KIND : Peek.LARGE;
  }

  /** One part, or more, is not there: see Peek. */
  public static final int PARTS = Crate.PARTS;

  /** Which part of a file that was split it is, and what the whole would be called. */
  public static int part(String name) {
    return Box.part(name);
  }

  public static String whole(String name) {
    return Box.whole(name);
  }

  /** Whether it ends in a way that, among what people keep, is almost always a game. */
  public static boolean rare(String name) {
    String e = Machine.ending(whole(name));
    return !e.equals("zip") && !e.equals("rar");
  }

  private static final Pattern COMICS = Pattern.compile("(?<![a-z])(?:hqs?|gibis?|quadrinhos?|comics?|cbr|cbz|mangas?|marvel|dc|graphic|omnibus|edicao|livros?|books?|ebooks?|musicas?|music|fotos?|photos?|videos?|filmes?|movies?)(?![a-z])|#\\d");

  /** Whether the names around it speak of comics, or of other things that people keep. */
  public static boolean other(String name, String place) {
    return COMICS.matcher(ArchiveIndex.norm(place + "/" + name)).find();
  }

  /** The name of the game. */
  public static String title(String name) {
    return Covers.pretty(Box.bare(name) + ".");
  }

  /** Whether it is worth to remember that this file is there: in some folder it would be a game. */
  public static boolean kept(String name, long size) {
    return of(name, size, "jogos") > NO;
  }
}
