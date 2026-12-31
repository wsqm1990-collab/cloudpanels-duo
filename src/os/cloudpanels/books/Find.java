package os.cloudpanels.books;

/** Finds words in a piece of a book, whatever their accents and capitals, and even when they were cut in the middle. */
final class Find {
  private Find() {}

  /** The plain letter that each one of the first ones is. */
  private static final char[] PLAIN = new char[0x250];

  static {
    for (char c = 0; c < PLAIN.length; c++) {
      String s = c < 0xc0 ? "" + c : java.text.Normalizer.normalize("" + c, java.text.Normalizer.Form.NFD);
      PLAIN[c] = Character.toLowerCase(s.charAt(0));
    }
    String odd = "\u00e6a\u00c6a\u00f8o\u00d8o\u0153o\u0152o\u00dfs\u0131i\u0142l\u0141l\u00f0d\u00d0d\u00fet\u00det\u00aaa\u00bao\u00a0 ";
    for (int i = 0; i < odd.length(); i += 2) PLAIN[odd.charAt(i)] = odd.charAt(i + 1);
  }

  static char plain(char c) {
    if (c < PLAIN.length) return PLAIN[c];
    switch (c) {
      case '\u2018': case '\u2019': case '\u02bc': return '\'';
      case '\u201c': case '\u201d': case '\u201e': return '"';
      case '\u2010': case '\u2011': case '\u2013': case '\u2014': return '-';
      case '\u2002': case '\u2003': case '\u2009': case '\u202f': return ' ';
      default: return Character.toLowerCase(c);
    }
  }

  /** What is not seen, and does not count. */
  private static boolean silent(char c) {
    return c == '\u00ad' || c == '\u200b' || c == '\u2060' || c == '\ufeff';
  }

  private static boolean blank(char c) {
    return c == ' ' || c == '\n' || c == '\t' || c == '\u00a0' || c >= '\u2000' && c <= '\u200a' || c == '\u202f' || c == '\u3000';
  }

  /** What he wrote, as it is looked for. */
  static char[] what(String s) {
    StringBuilder b = new StringBuilder();
    for (char c : s.trim().toCharArray()) {
      if (silent(c)) continue;
      if (blank(c)) {
        if (b.length() > 0 && b.charAt(b.length() - 1) != ' ') b.append(' ');
      } else b.append(plain(c));
    }
    return b.toString().toCharArray();
  }

  static String fold(String s) {
    return new String(what(s));
  }

  /** The first time that it shows from here on: where it begins, and where it ends. Null: it does not. */
  static int[] next(Part p, char[] what, int from) {
    if (what.length == 0) return null;
    char first = what[0];
    char[] t = p.text;
    int n = p.length;
    for (int i = Math.max(0, from); i < n; i++) {
      char c = t[i];
      if ((c < PLAIN.length ? PLAIN[c] : plain(c)) != first) continue;
      int k = 1, j = i + 1;
      while (k < what.length && j < n) {
        c = t[j];
        if (silent(c)) {
          j++;
          continue;
        }
        if (what[k] == ' ') {
          if (!blank(c)) break;
          while (j < n && (blank(t[j]) || silent(t[j]))) j++;
          k++;
          continue;
        }
        if (plain(c) != what[k]) break;
        k++;
        j++;
      }
      if (k == what.length) return new int[] {i, j};
    }
    return null;
  }

  /** Some words before it and after it, in one line; at[0] and at[1]: where in them it is. */
  static String around(Part p, int from, int to, int before, int after, int[] at) {
    int a = Math.max(0, from - before), b = Math.min(p.length, to + after);
    Part.Block k = p.blocks.isEmpty() ? null : p.blocks.get(p.block(from));
    if (k != null) {
      a = Math.max(a, k.from);
      b = Math.min(b, Math.max(to, k.to));
    }
    while (a > 0 && a < from && !blank(p.text[a - 1])) a++;
    while (b < p.length && b > to && !blank(p.text[b])) b--;
    String x = tidy(p.words(a, from)), y = tidy(p.words(from, to)), z = tidy(p.words(to, b));
    if (k != null && a > k.from) x = "\u2026" + x;
    if (k != null && b < k.to) z = z + "\u2026";
    x = x.replaceAll("^\\s+", "");
    at[0] = x.length();
    at[1] = x.length() + y.length();
    return x + y + z;
  }

  private static String tidy(String s) {
    return s.replaceAll("[\\s\u00a0]+", " ");
  }
}
