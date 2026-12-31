package os.cloudpanels.books;

import java.io.IOException;
import java.util.*;
import java.util.regex.Pattern;

/** A .txt: only letters. Where the paragraphs and the chapters are is found out from the way that it is written. */
final class Plain extends Volume {
  static final Pattern CHAPTER =
      Pattern.compile(
          "(?iu)(?:cap[ií]tulo|cap\\.|chapter|chapitre|capitolo|kapitel|parte|part|partie|teil|livro|book|libro|livre|buch|tomo|volume|canto|ato|act|acto|cena|scene|escena|letter|carta)\\s+(?:[ivxlcdm]+|\\d+|[\\p{L}]+)(?:\\s*[.:\u2013\u2014-].{0,70}|\\s+.{0,60})?"
              + "|(?:pr[oó]logo|ep[ií]logo|prologue|epilogue|pref[aá]cio|preface|introdu[cç][aã]o|introduction|introducci[oó]n|introduzione|einleitung|dedicat[oó]ria|p[oó]sf[aá]cio|agradecimentos|ap[eê]ndice|notas?(?: do autor)?)(?:\\s*[.:\u2013\u2014-].{0,70})?"
              + "|[IVXLCDM]{1,7}\\.?(?:\\s*[.:\u2013\u2014-]\\s*.{1,70})?|\\d{1,3}\\.?");

  private static final class Piece {
    String name;
    final StringBuilder text = new StringBuilder();
  }

  private final List<Piece> pieces = new ArrayList<>();

  Plain(byte[] b, String name) throws IOException {
    char[] s = Markup.letters(b);
    if (s.length == 0) throw new IOException("format");
    int odd = 0, seen = Math.min(s.length, 4000);
    for (int i = 0; i < seen; i++) if (s[i] < ' ' && s[i] != '\n' && s[i] != '\r' && s[i] != '\t' && s[i] != '\f' || s[i] == '\ufffd') odd++;
    if (odd > seen / 20) throw new IOException("format");
    String[] lines = new String(s).replace("\r\n", "\n").replace('\r', '\n').replace('\f', '\n').replace('\t', ' ').split("\n", -1);
    said(lines);
    read(lines);
  }

  /** The free ones that the volunteers type say what they are in their first lines. */
  private void said(String[] lines) {
    for (int i = 0; i < Math.min(60, lines.length); i++) {
      String l = lines[i].trim();
      if (l.matches("(?i)(?:title|t[ií]tulo): .{1,150}")) title = l.substring(l.indexOf(':') + 1).trim();
      else if (l.matches("(?i)(?:author|autora?): .{1,100}")) author = l.substring(l.indexOf(':') + 1).trim();
      else if (l.matches("(?i)language: .*")) {
        String w = l.toLowerCase(Locale.US);
        language = w.contains("portug") ? "pt" : w.contains("english") ? "en" : w.contains("spanish") ? "es" : w.contains("french") ? "fr" : w.contains("ital") ? "it" : w.contains("german") ? "de" : "";
      }
    }
  }

  private void read(String[] lines) {
    // Lines of much the same width, that end because the width ended: they are only broken paragraphs.
    int[] wide = new int[400];
    int full = 0, blank = 0;
    for (String l : lines) {
      int n = l.trim().length();
      if (n == 0) blank++;
      else {
        full++;
        wide[Math.min(n, 399)]++;
      }
    }
    int most = 0, sum = 0;
    for (int i = 399; i > 0 && sum < full / 20 + 1; i--) {
      sum += wide[i];
      most = i;
    }
    int near = 0;
    for (int i = Math.max(1, most * 3 / 4); i <= Math.min(399, most + 6); i++) near += wide[i];
    boolean broken = most >= 30 && most <= 130 && near > full * .45f;
    boolean apart = blank > full / 60;
    Piece now = new Piece();
    pieces.add(now);
    StringBuilder open = new StringBuilder();
    boolean empty = true, titled = false;
    int before = 0, had = 0;
    for (int i = 0; i < lines.length; i++) {
      String raw = lines[i], l = raw.trim();
      // A title too long for its line goes on in the next one.
      if (empty && i + 2 < lines.length && l.length() > 3 && l.length() <= 80 && lines[i + 2].trim().isEmpty() && l.equals(l.toUpperCase(Locale.US)) && l.matches("(?u)(?:CAP[\u00cdI]TULO|CHAPTER|CHAPITRE|CAPITOLO|KAPITEL)\\b.*")) {
        String more = lines[i + 1].trim();
        if (!more.isEmpty() && more.length() <= 80 && more.equals(more.toUpperCase(Locale.US))) {
          raw = l = l + " " + more;
          lines[++i] = "";
        }
      }
      if (l.isEmpty()) {
        if (open.length() > 0) end(now, open);
        empty = true;
        before = 0;
        had++;
        continue;
      }
      // Right below the number of a chapter, its name.
      if (titled && l.length() <= 80 && !l.startsWith("\u2014") && !l.startsWith("- ") && (l.equals(l.toUpperCase(Locale.US)) && l.matches(".*\\p{Lu}{2}.*") || !l.matches(".*[.,;:!?\u2026]$") && (i + 1 >= lines.length || lines[i + 1].trim().isEmpty()))) {
        now.text.setLength(now.text.length() - 5);
        now.text.append("<br/>").append(clean(l)).append("</h2>");
        now.name += "  \u00b7  " + l;
        titled = false;
        empty = true;
        had = 0;
        continue;
      }
      titled = false;
      boolean alone = (empty || !broken) && (i + 1 >= lines.length || lines[i + 1].trim().isEmpty() || !broken);
      if (alone && l.length() <= 90 && title(l, had)) {
        if (open.length() > 0) end(now, open);
        if (now.text.length() > 0) pieces.add(now = new Piece());
        if (now.name == null) now.name = l;
        now.text.append("<h2>").append(clean(l)).append("</h2>");
        titled = l.length() <= 24 || l.matches("(?i).*[.:\u2013\u2014-]");
        empty = true;
        before = 0;
        had = 0;
        continue;
      }
      boolean begins = raw.length() > 1 && raw.charAt(0) <= ' ' && raw.length() - raw.replaceAll("^\\s+", "").length() >= 2;
      // In a broken one, a line that is much shorter than the others was the last of its paragraph.
      if (open.length() > 0 && (!broken || begins && !apart || !apart && before < most * .72f || l.startsWith("\u2014") || l.startsWith("- "))) end(now, open);
      if (open.length() > 0) {
        int n = open.length();
        if (open.charAt(n - 1) == '-' && n > 1 && Character.isLetter(open.charAt(n - 2)) && Character.isLowerCase(l.charAt(0))) open.setLength(n - 1);
        else open.append(' ');
      }
      open.append(l);
      before = l.length();
      empty = false;
      had = 0;
    }
    if (open.length() > 0) end(now, open);
    for (int i = pieces.size() - 1; i >= 0; i--) if (pieces.get(i).text.length() == 0 && pieces.size() > 1) pieces.remove(i);
    for (int i = 0; i < pieces.size(); i++) if (pieces.get(i).name != null) chapters.add(new Chapter(pieces.get(i).name, 0, i, null));
    // Two or three may be only by chance.
    if (chapters.size() < 2) chapters.clear();
  }

  private static boolean title(String l, int blanks) {
    if (CHAPTER.matcher(l).matches()) return !l.matches("(?i)(?:livro|book|parte|part|carta|letter|ato|act|nota|notas)\\s+(?:de|do|da|of|the|que|para|to|a|o)\\b.*") && !l.matches(".*[,;]$");
    // In capitals and by itself, with room above it.
    return blanks >= 2 && l.length() >= 4 && l.length() <= 60 && l.equals(l.toUpperCase(Locale.US)) && l.matches(".*\\p{Lu}{3}.*") && !l.matches(".*[,;:]$");
  }

  private static void end(Piece p, StringBuilder open) {
    String s = open.toString();
    open.setLength(0);
    p.text.append(s.matches("[*\u2022\u2217#~_= .-]{1,20}") ? "<p style=\"text-align:center;margin:1em 0\">" : "<p>").append(clean(s)).append("</p>");
  }

  private static String clean(String s) {
    return s.replace("&", "&amp;").replace("<", "&lt;");
  }

  int parts() {
    return pieces.size();
  }

  int weight(int n) {
    return pieces.get(n).text.length();
  }

  char[] page(int n) {
    return pieces.get(n).text.toString().toCharArray();
  }

  byte[] picture(String name) {
    return null;
  }

  byte[] cover() {
    return null;
  }

  Spot find(String where, int part) {
    return null;
  }

  public Css sheets(List<String> names, String own) {
    return new Css();
  }

  public String whole(String name) {
    return name;
  }
}
