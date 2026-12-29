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
  private static final Pattern PLACE = Pattern.compile("(?<![a-z])(?:jogos?|games?|gaming|juegos?|jeux?|giochi|gioco|spiele?|roms?|emul\\w*|retro\\w*|s?nes|super ?nes|nintend\\w*|mega ?drive|sega|genesis|master ?system|game ?gear|game ?boy\\w*|gb[ac]?|atari\\w*|2600|play ?st\\w*|psx|ps ?1|ps ?one|cartuchos?|arcade|fliperama|videogames?)(?![a-z])");
  /** What the people who keep games write after their names, and nobody else does. */
  private static final Pattern MARK =
      Pattern.compile(
          "\\((?:[^()]*, ?)?(?:usa|eua|europe|japan|world|brazil|france|germany|spain|italy|korea|asia|australia)(?:,[^()]*)?\\)|\\((?:en|ja),|\\[(?:!|u|e|j|ntsc[^\\]]*|pal[^\\]]*|b\\d|h\\d\\w*|t[+-][^\\]]*)\\]|\\bntsc\\b|\\(pal\\)|\\bpsx\\b|\\bps ?1\\b|\\bpsone\\b|playstation(?! ?[2-5])|\\broms?\\b|\\((?:rev|unl|proto|beta|hack)\\b[^()]*\\)|(?<![a-z])s[cl][aeukp][sd][ _-]?\\d{3}[._]?\\d{2}(?!\\d)",
          Pattern.CASE_INSENSITIVE);
  /** Of consoles that are not in the app; and what no engine here opens. */
  private static final Set<String> OTHERS = set("n64 z64 v64 ndd nds dsi 3ds cia cci gcm rvz gcz wbfs wia wux nsp xci nsz cso dax gdi cdi pce sgx a52 a78 lnx ngp ngc ws wsc vb 32x col int vec j64 jag"), KINDS = set("nrg daa uif isz ace arj zst bz2 xz");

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

  /** folders: where it is, as he sees it. */
  public static int of(String name, long size, String folders) {
    if (name.startsWith(".") || size < 14) return NO;
    String e = Machine.ending(name);
    boolean likely = place(folders) || mark(name);
    if (Box.part(name) > 0 || Box.is(name) && !e.equals("ecm")) return size > Disc.SOME ? SHUT : likely ? LIKELY : size >= 1 << 16 ? MAYBE : NO;
    if (Disc.whole(e) && Disc.far(name, size) || e.equals("cue") && Disc.far(name, size)) return GAME;
    if (Disc.track(Machine.ending(Disc.plain(name)))) {
      if (size > Disc.ONE) return e.equals("iso") || size % 2048 == 0 || Disc.raw(size) ? SHUT : NO;
      if (Disc.far(name, size) && (likely || Disc.raw(size) || e.equals("ecm"))) return LIKELY;
      if (Disc.far(name, size) && e.equals("iso")) return MAYBE;
      // The .bin of the Mega Drive and of the Atari: what is inside says which one it is, or that it is of neither.
      return e.equals("bin") && place(folders) && size >= 2048 && size <= 8 << 20 && size % 1024 == 0 ? LIKELY : NO;
    }
    if (Disc.far(name, size)) return LIKELY; // What goes beside a disc.
    if (Machine.file(name, size)) return GAME;
    if (OTHERS.contains(e)) return size >= 1 << 16 ? SHUT : NO;
    if (KINDS.contains(e)) return likely && size >= 1 << 20 ? SHUT : NO;
    // Without an ending, or with one that is only a piece of the name; but of whole sectors, as nothing else is.
    return size > 10 << 20 && size <= Disc.ONE && Disc.raw(size) && !e.matches("mp[34]|avi|mkv|wav|jpe?g|png|pdf|docx?|apk|exe|cbr|cbz") ? MAYBE : NO;
  }

  /** Why one that is SHUT is so: one of the reasons in Peek. */
  public static int why(String name, long size) {
    String e = Machine.ending(name);
    return OTHERS.contains(e) ? Peek.CONSOLE : KINDS.contains(e) ? Peek.KIND : Peek.LARGE;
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

  /** Whether it has a disc in it, and not only something about one. */
  public static boolean holds(String name, long size) {
    String e = Machine.ending(Disc.plain(name));
    return size > 1 << 20 && (Box.is(name) || Disc.track(e) || Disc.whole(e));
  }

  /** Whether it only says which tracks a disc has. */
  public static boolean lists(String name) {
    return Disc.list(Machine.ending(name));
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

  /** The name of the game. When the one of the file says nothing, its folder does: "Crash / EBOOT.PBP". */
  public static String title(String name, String place) {
    String bare = Disc.bare(name), up = Zips.name(place.replace(" / ", "/")).trim();
    return Covers.pretty((Covers.poor(bare) && !Covers.poor(up) && place.contains(" / ") && !up.equals(T.s("My MEGA")) ? up : bare) + ".");
  }

  /** Whether it is worth to remember that this file is there: in some folder it would be a game. */
  public static boolean kept(String name, long size) {
    return of(name, size, "jogos") > NO;
  }
}
