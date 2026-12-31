package os.cloudpanels.books;

import java.util.*;
import java.util.regex.*;

/** The words and the sentences of a piece: where each one begins and ends, for a finger and for a voice; and how to say them. */
final class Says {
  private Says() {}

  private static boolean letter(char c) {
    return Character.isLetterOrDigit(c) || c == '\u00ad' || Character.getType(c) == Character.NON_SPACING_MARK;
  }

  private static boolean joins(char c) {
    return c == '-' || c == '\u2010' || c == '\'' || c == '\u2019';
  }

  /** The word where a letter is, or the one closest to it: where it begins, and where it ends. Null: there is none near. */
  static int[] word(Part p, int i) {
    if (i < 0 || i >= p.length) return null;
    if (!letter(p.text[i])) {
      int near = -1;
      for (int d = 1; d <= 3 && near < 0; d++) {
        if (i + d < p.length && letter(p.text[i + d])) near = i + d;
        else if (i - d >= 0 && letter(p.text[i - d])) near = i - d;
      }
      if (near < 0) return null;
      i = near;
    }
    int a = i, b = i + 1;
    while (a > 0 && (letter(p.text[a - 1]) || a > 1 && joins(p.text[a - 1]) && Character.isLetter(p.text[a - 2]) && Character.isLetter(p.text[a]))) a--;
    while (b < p.length && (letter(p.text[b]) || b + 1 < p.length && joins(p.text[b]) && Character.isLetter(p.text[b + 1]) && Character.isLetter(p.text[b - 1]))) b++;
    return new int[] {a, b};
  }

  /** The word right before a place, with nothing but blanks between them. Nothing: a comma, a dash or a new line is there. */
  static String prior(Part p, int from) {
    int i = from - 1;
    while (i >= 0 && (p.text[i] == ' ' || p.text[i] == '\u00a0')) i--;
    if (i < 0 || i == from - 1 || !letter(p.text[i])) return "";
    int[] w = word(p, i);
    return w == null ? "" : p.words(w[0], w[1]);
  }

  // ---- Sentences ------------------------------------------------------------------------------------------------------------------

  private static final Set<String> SHORT = new HashSet<>(Arrays.asList(("s\u00e9c sec sr sra srs srta dr dra drs prof profa d dom st sta sto s v vs v.s ex exa exma exmo ilmo ilma pe p pp pág págs pag pags cap caps vol vols n nº no num art ed eds op cit cf etc jr av tel fig figs ref aprox a.c d.c a.m p.m "
      + "mr mrs ms rev gen col capt sgt lt gov sen rep mt no nos dept est inc ltd co i.e e.g al jan feb mar apr jun jul aug sep sept oct nov dec sig dott avv m mme mlle mm ste mgr bzw z.b d.h u.a hr fr nr usw ca bd hrsg ud uds dña lic ing arq").split(" ")));

  private static boolean ends(char c) {
    return c == '.' || c == '!' || c == '?' || c == '\u2026' || c == '\u3002' || c == '\uff01' || c == '\uff1f';
  }

  private static boolean closes(char c) {
    return ends(c) || c == '"' || c == '\'' || c == '\u201d' || c == '\u2019' || c == '\u00bb' || c == ')' || c == ']';
  }

  /** From here, until where a sentence goes: never out of its block, nor of its place in a table. */
  private static int end(Part p, Part.Block b, int from) {
    int stop = b.to;
    if (b.cells != null) for (int c : b.cells) if (c > from && c < stop) stop = c;
    if (b.title > 0) return stop;
    for (int i = from; i < stop; i++) {
      char c = p.text[i];
      if (c == '\n' && i > from + 1 && i + 1 < stop && (Character.isUpperCase(p.text[i + 1]) || p.text[i + 1] == '\u2014' || p.text[i + 1] == '\n')) return i + 1;
      if (!ends(c)) continue;
      int k = i + 1;
      // What closes goes along with it, and so does the number of a note.
      while (k < stop && (closes(p.text[k]) || note(p, k))) k++;
      if (k >= stop) return stop;
      if (c > 0x3000) return k;
      if (!blank(p.text[k])) continue;
      int n = k;
      while (n < stop && blank(p.text[n])) n++;
      if (n >= stop) return stop;
      char x = p.text[n];
      if (Character.isLowerCase(x) || ",;:)".indexOf(x) >= 0) continue; // "O que? disse ele": it goes on.
      if (c == '.' && k == i + 1) {
        int a = i;
        while (a > from && (Character.isLetter(p.text[a - 1]) || p.text[a - 1] == '.' || p.text[a - 1] == '\u00ba')) a--;
        String w = new String(p.text, a, i - a).toLowerCase(Locale.ROOT);
        // "J. R. R.", "Sr. Fulano".
        if (w.length() == 1 && Character.isUpperCase(p.text[a]) && Character.isUpperCase(x) || SHORT.contains(w) && !(w.equals("no") || w.equals("al") || w.equals("mar") || w.equals("s") && !Character.isUpperCase(p.text[a]))) continue;
      }
      return n;
    }
    return stop;
  }

  private static boolean blank(char c) {
    return c == ' ' || c == '\u00a0' || c == '\n' || c == '\t' || c == '\u3000';
  }

  /** The number of a note: small, above the line. */
  private static boolean note(Part p, int i) {
    if ((p.how[p.run(i)] & Part.UP) == 0) return false;
    char c = p.text[i];
    return Character.isDigit(c) || c == '*' || c == '[' || c == ']' || c == '\u2020' || p.link(i) != null;
  }

  /** The sentence that begins here, or the first one after. Null: there are no more in this piece. */
  static int[] next(Part p, int from) {
    from = Math.max(0, from);
    for (int n = p.block(from); n < p.blocks.size(); n++) {
      Part.Block b = p.blocks.get(n);
      if (b.kind != Part.Block.WORDS && b.kind != Part.Block.ROW || b.to <= from) continue;
      for (int a = Math.max(from, b.from); a < b.to; ) {
        while (a < b.to && (blank(p.text[a]) || p.text[a] == Part.PICTURE)) a++;
        if (a >= b.to) break;
        int e = end(p, b, a);
        for (int i = a; i < e; i++) if (Character.isLetterOrDigit(p.text[i]) && !note(p, i)) return new int[] {a, e};
        a = Math.max(e, a + 1);
      }
    }
    return null;
  }

  /** The sentence in which a letter is. */
  static int[] sentence(Part p, int i) {
    if (p.blocks.isEmpty()) return null;
    Part.Block b = p.blocks.get(p.block(i));
    int a = b.from;
    while (a < b.to) {
      int e = Math.max(a + 1, end(p, b, a));
      if (i < e) return new int[] {a, e};
      a = e;
    }
    return null;
  }

  /** The one that begins before this place. Null: there is none in this piece. */
  static int[] before(Part p, int at) {
    int[] last = null;
    int n = Math.min(p.block(Math.max(0, at - 1)), p.blocks.size() - 1);
    for (int from = n < 0 ? 0 : p.blocks.get(Math.max(0, n - 3)).from; ; ) {
      int[] s = next(p, from);
      if (s == null || s[0] >= at) return last;
      last = s;
      from = s[1];
    }
  }

  // ---- As it is said --------------------------------------------------------------------------------------------------------------------

  private static final Pattern ROMAN = Pattern.compile("(?<![\\p{L}\\p{N}])(M{0,3}(?:CM|CD|D?C{0,3})(?:XC|XL|L?X{0,3})(?:IX|IV|V?I{0,3}))(?![\\p{L}\\p{N}])");
  private static final Pattern CENTURY = Pattern.compile("(?i)(?<!\\p{L})(s[e\u00e9]culos?|sec(?:olo|oli)|si\u00e8cles?|siglos?|cap[i\u00ed]tulos?|chapter|chapitre|capitolo|kapitel|livro|book|libro|livre|buch|parte|part|partie|teil|tomo|tome|volume|vol\\.|ato|act|acto|atto|cena|scene|escena|canto)\\s+$");

  private static int number(String r) {
    int n = 0;
    String s = "IVXLCDM";
    int[] v = {1, 5, 10, 50, 100, 500, 1000};
    for (int i = 0; i < r.length(); i++) {
      int a = v[s.indexOf(r.charAt(i))], b = i + 1 < r.length() ? v[s.indexOf(r.charAt(i + 1))] : 0;
      n += a < b ? -a : a;
    }
    return n;
  }

  /** What the voice is given to say, of this stretch: without the numbers of the notes, and with nothing that would be spelled. */
  static String aloud(Part p, int from, int to) {
    StringBuilder s = new StringBuilder();
    for (int i = from; i < to; i++) {
      char c = p.text[i];
      if (c == '\u00ad' || c == '\u200b' || c == Part.PICTURE || note(p, i)) continue;
      if (c == '\n' || c == '\t') {
        // Two lines of a title are two things; the ones of a poem already have what they need.
        char l = s.length() == 0 ? ' ' : s.charAt(s.length() - 1);
        s.append(Character.isLetterOrDigit(l) ? ", " : " ");
      } else s.append(c == '\u00a0' ? ' ' : c);
    }
    String t = s.toString().replaceAll("^[\\s\u2014\u2013\u2022\\-]+", "").replaceAll("\\s+[\u2014\u2013]\\s*|(?<=[.!?,;\u201d\"])[\u2014\u2013]\\s*", ", ").replaceAll("\\s*([,;.:!?])(?:\\s*,)+", "$1").replaceAll("[*_#~|\u2022]+", " ").replaceAll("\\s+", " ").trim();
    boolean title = p.blocks.get(p.block(from)).title > 0;
    Matcher m = ROMAN.matcher(t);
    StringBuffer o = new StringBuffer();
    while (m.find()) {
      String r = m.group(1);
      boolean yes = !r.isEmpty() && (title && (r.length() > 1 || r.equals("V") || r.equals("X") || r.equals("I")) || CENTURY.matcher(t.substring(0, m.start())).find()) && !(title && r.matches("[CDLM]|MM|MI|DI|CD|MIL|DIM"));
      m.appendReplacement(o, yes ? String.valueOf(number(r)) : Matcher.quoteReplacement(m.group()));
    }
    t = m.appendTail(o).toString();
    // Everything in capitals would be spelled, letter by letter.
    int up = 0, all = 0;
    for (int i = 0; i < t.length(); i++)
      if (Character.isLetter(t.charAt(i))) {
        all++;
        if (Character.isUpperCase(t.charAt(i))) up++;
      }
    if (all > 5 && up > all * .8f) t = t.substring(0, 1) + t.substring(1).toLowerCase(Locale.ROOT);
    return t;
  }

  /** In pieces that are not too long for the voice: cut where somebody would breathe. */
  static List<String> breaths(String s, int most) {
    List<String> l = new ArrayList<>();
    while (s.length() > most) {
      int at = -1;
      for (int i = most - 1; i > most / 3 && at < 0; i--) if (";:,\u2014".indexOf(s.charAt(i)) >= 0 && i + 1 < s.length() && s.charAt(i + 1) == ' ') at = i + 1;
      for (int i = most - 1; i > most / 3 && at < 0; i--) if (s.charAt(i) == ' ') at = i;
      if (at < 0) at = most;
      l.add(s.substring(0, at).trim());
      s = s.substring(at).trim();
    }
    if (!s.isEmpty()) l.add(s);
    return l;
  }
}
