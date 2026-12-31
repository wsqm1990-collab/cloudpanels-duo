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
    // The same file twice in a folder.
    s = s.replaceAll("\\s*\\(\\d{1,2}\\)$", "");
    java.util.regex.Matcher m = Pattern.compile("^(.{2,})\\s*[(\\[]([^()\\[\\]]{4,60})[)\\]]$").matcher(s), f = Pattern.compile("^[(\\[]([^()\\[\\]]{4,60})[)\\]]\\s*[-–]?\\s*(.{2,})$").matcher(s);
    if (m.matches() && person(m.group(2)) > 0) {
      who[0] = m.group(2).trim();
      s = m.group(1).trim();
    } else if (f.matches() && person(f.group(1)) > 0) {
      who[0] = f.group(1).trim();
      s = f.group(2).trim();
    } else {
      // One end is who wrote it: the one that looks the most like the name of somebody. When both do, the name of the book comes first.
      int i = s.indexOf(" - "), j = s.lastIndexOf(" - ");
      if (i > 0) {
        String a = s.substring(0, i).trim(), b = s.substring(j + 3).trim();
        int x = person(a), y = person(b);
        // With more than one of them, only what is surely a name.
        if (i != j && x < 2) x = 0;
        if (i != j && y < 2) y = 0;
        if (y > 0 && y >= x) {
          who[0] = b;
          s = s.substring(0, j).trim();
        } else if (x > 0) {
          who[0] = a;
          s = s.substring(i + 3).trim();
        }
      }
    }
    if (who[0] != null) who[0] = said(who[0]);
    s = s.replaceAll("^[\\s\\-–.,_]+|[\\s\\-–,_]+$", "");
    return s.isEmpty() ? name : s;
  }

  private static final Pattern NAME = Pattern.compile("(?:\\p{Lu}[\\p{L}'’.\\-]*|d[aeo]s?|von|van|de|la|le|du|del|e|y|and|&|,)(?:[ ,]+(?:\\p{Lu}[\\p{L}'’.\\-]*|d[aeo]s?|von|van|de|la|le|du|del|e|y|and|&)){0,7}");
  private static final Pattern WORDS = Pattern.compile("(?i)(?<!\\p{L})(?:o|a|os|as|um|uma|the|an|el|los|las|une?|il|lo|der|die|das|vol(?:ume)?|livro|book|parte|part|edi[cç][aã]o)(?!\\p{L})");

  /** The name of a person as it is said, and not as it is put in order: "Assis, Machado de". */
  static String said(String s) {
    int c = s.indexOf(',');
    if (c <= 0 || c != s.lastIndexOf(',') || s.indexOf(';') >= 0 || s.indexOf('&') >= 0) return s;
    String first = s.substring(c + 1).trim();
    return first.isEmpty() || first.matches("(?i)(?:jr|sr|filho|neto|junior|j\u00fanior|ph\\.? ?d|m\\.? ?d)\\.?") ? s : first + " " + s.substring(0, c).trim();
  }

  /** First names that many writers have, to tell a name from a title that looks like one; and the ones who are known by only one. */
  private static final String GIVEN = " adelia adolfo agatha albert aldous alexandre alfredo alice aluisio alvares amos ana andre andrzej anna anne anthony anton antonio ariano aristoteles arthur artur augusto barbara beatriz bernard blaise boris brandon bram bruno camilo carl carla carlos carolina castro cecilia charles charlotte christian christopher clarice clive colleen conan conn cora daniel daniela dan dante david dean denis diana djamila domingos don douglas drauzio eca edgar eduardo elena eliana elisabeth elizabeth emily eric erich erico ernest ernesto esopo euclides evaristo fabio felipe ferreira fernanda fernando fiodor florbela franz frank frederick friedrich gabriel george gilberto giovanni goncalves graciliano graham guimaraes gustave gustavo hannah harlan haruki helena henry herman hermann hilda homero honore ian ignacio immanuel isaac isabel italo itamar ivan jack jacob james jane janaina jean jeff jenny jo joanne joao joaquim joe johann john jojo jon jorge jose joseph jostein joyce judith jules julia julio karen karl kate katherine kazuo ken khaled kim lauren laura laurentino leo leon leonardo lev lewis lia liev lima louis lourenco lucia luis luiz luiza lya lygia machado manuel marcel marcelo marcia marcos margaret maria mario mark markus martha martin mary mateus matthew max mia michael michel miguel milan milton moacyr monteiro murilo napoleon neil nelson nicholas nicolau noam nora octavia olavo oscar oswald patricia patrick paul paula paulo pedro peter philip philippe platao plinio rachel rafael raphael raul ray rebecca renato ricardo richard rick robert roberto robin rodrigo ronaldo rubem ruth ruy sally sara sarah sergio sidney sigmund silvia simone sofocles sophia stendhal stephen stephenie steven stieg susan suzanne sylvia taylor thomas tiago tolstoi toni ursula valter veronica victor vinicius virginia virgilio vladimir voltaire walter william wilson yuval zibia ";
  private static final String ALONE = " aristoteles confucio dante epicteto esopo euripides herodoto homero maquiavel moliere ovidio platao plutarco seneca sofocles stendhal sun tzu virgilio voltaire xenofonte ";

  /** How much these words look like the name of somebody: 0, nothing; 1, they may be one; 2, they are. */
  private static int person(String s) {
    if (s.length() < 4 || s.length() > 59 || !NAME.matcher(s).matches() || WORDS.matcher(s).find()) return 0;
    String n = ArchiveIndex.norm(s), one = " " + n.split("[ ,.]+")[0] + " ";
    if (ALONE.contains(" " + n + " ")) return 2;
    if (!s.contains(" ") && !s.contains(".")) return 0;
    return GIVEN.contains(one) || s.matches("(?:\\p{Lu}\\. ?){1,4}\\p{Lu}.*") || s.matches("\\p{Lu}[^,]+, \\p{Lu}.*") ? 2 : 1;
  }
}
