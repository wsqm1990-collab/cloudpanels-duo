package os.cloudpanels.books;

import java.util.*;
import java.util.regex.Pattern;
import os.cloudpanels.reader.ArchiveIndex;

/** Which files are books: by how their names end and, for the kinds that serve for everything, by the folders where they are. */
public final class Kind {
  public static final int NO = 0, EPUB = 1, MOBI = 2, TEXT = 3, PDF = 4, SHUT = 5;

  private static final Pattern PLACE =
      Pattern.compile("(?<![a-z])(?:livros?|e-?books?|e-?livros?|books?|kindle|kobo|calibre|leituras?|romances?|literatura|apostilas?|libros?|novelas?|livres?|libri|libro|bucher|buch|novels?|epubs?|mobis?)(?![a-z])"),
      COMICS = Pattern.compile("(?<![a-z])(?:hqs?|gibis?|quadrinhos?|comics?|comic ?books?|cbr|cbz|mangas?|tebeos?|fumett[io]|graphic|omnibus|jogos?|games?|roms?)(?![a-z])");

  private Kind() {}

  static String ending(String name) {
    int dot = name.lastIndexOf('.');
    return dot < 0 || name.length() - dot > 6 ? "" : name.substring(dot + 1).toLowerCase(Locale.US);
  }

  public static int of(String name) {
    if (name.startsWith(".")) return NO;
    switch (ending(name)) {
      case "epub":
        return EPUB;
      case "mobi":
      case "azw":
      case "azw3":
      case "prc":
        return MOBI;
      case "txt":
        return TEXT;
      case "pdf":
        return PDF;
      case "kfx":
      case "acsm":
      case "azw8":
      case "lit":
      case "djvu":
      case "fb2":
      case "ibooks":
      case "lrf":
        return SHUT;
      default:
        return NO;
    }
  }

  /** Whether it is worth to remember that this file is there. */
  public static boolean kept(String name, long size) {
    return size > 500 && of(name) != NO;
  }

  /** Whether the folders where something is say that what they have are books. */
  static boolean place(String folders) {
    String s = ArchiveIndex.norm(folders);
    return PLACE.matcher(s).find() && !COMICS.matcher(s).find();
  }

  /** Where a file is, and what it is called. */
  public interface Seen<T> {
    String name(T t);

    String place(T t);
  }

  /**
   * The books among these. A .pdf and a .txt may be anything: they are books when their folder says so, or when they are beside others that
   * can be nothing else.
   */
  public static <T> List<T> only(Collection<T> all, Seen<T> seen) {
    Map<String, Boolean> places = new HashMap<>();
    for (T t : all) {
      int k = of(seen.name(t));
      if (k == EPUB || k == MOBI) places.put(seen.place(t), true);
    }
    List<T> l = new ArrayList<>();
    for (T t : all) {
      int k = of(seen.name(t));
      if (k == NO) continue;
      if (k == TEXT || k == PDF) {
        String at = seen.place(t);
        Boolean yes = places.get(at);
        if (yes == null) places.put(at, yes = place(at));
        if (!yes) continue;
      }
      l.add(t);
    }
    return l;
  }

  /** Of a file that is called like this, the name of the book; and in who[0], who seems to have written it. */
  static String title(String name, String[] who) {
    int dot = name.lastIndexOf('.');
    String s = (dot > 0 ? name.substring(0, dot) : name).replace('_', ' ').replaceAll("(?i)\\b(?:z-?lib(?:rary)?(?:\\.\\w+)?|libgen(?:\\.\\w+)?|le livros?|lelivros?(?:\\.\\w+)?|pdfdrive(?:\\.com)?|oceanofpdf(?:\\.com)?|epub|mobi|azw3|retail)\\b", " ").replaceAll("\\(\\s*\\)|\\[\\s*\\]", " ").replaceAll("\\s+", " ").trim();
    if (!s.contains(" ") && s.contains(".")) s = s.replace('.', ' ');
    java.util.regex.Matcher m = Pattern.compile("^(.{2,})\\s*[(\\[]([^()\\[\\]]{4,60})[)\\]]$").matcher(s);
    if (m.matches() && person(m.group(2))) {
      who[0] = m.group(2).trim();
      s = m.group(1).trim();
    } else {
      int i = s.lastIndexOf(" - ");
      if (i > 1 && i < s.length() - 4) {
        // One side is who wrote it: the one that looks like the name of somebody.
        String a = s.substring(0, i).trim(), b = s.substring(i + 3).trim();
        boolean x = person(a), y = person(b);
        if (y && (!x || a.length() >= b.length() || !b.contains(" "))) {
          who[0] = b;
          s = a;
        } else if (x && !a.contains(" - ")) {
          who[0] = a;
          s = b;
        }
      }
    }
    s = s.replaceAll("^[\\s\\-–.,_]+|[\\s\\-–,_]+$", "");
    return s.isEmpty() ? name : s;
  }

  private static final Pattern NAME = Pattern.compile("(?:\\p{Lu}[\\p{L}'’.\\-]*|d[aeo]s?|von|van|de|la|le|du|del|e|y|and|&|,)(?:[ ,]+(?:\\p{Lu}[\\p{L}'’.\\-]*|d[aeo]s?|von|van|de|la|le|du|del|e|y|and|&)){0,7}");
  private static final Pattern WORDS = Pattern.compile("(?i)(?<!\\p{L})(?:o|a|os|as|um|uma|the|an|el|los|las|une?|il|lo|der|die|das|vol(?:ume)?|livro|book|parte|part|edi[cç][aã]o)(?!\\p{L})");

  /** Whether these words look like the name of somebody. */
  private static boolean person(String s) {
    return s.length() > 3 && s.length() < 60 && NAME.matcher(s).matches() && !WORDS.matcher(s).find();
  }
}
