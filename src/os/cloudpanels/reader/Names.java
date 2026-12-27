package os.cloudpanels.reader;

import java.text.Normalizer;

/**
 * File names in the very order the iPad app puts them (its browser's English order, numbers by
 * value), so that page 40 is the same page on both. The table below was taken from that order.
 */
final class Names {
  /** Spaces, punctuation and symbols, first to last. They all come before digits and letters. */
  private static final String MARKS =
      "\u0085 \u203e_\u2017-\u2010\u2012\u2013\u2014\u2015\u2053,\u3001;\u204f:!"
          + "\u203c\u2049\u00a1?\u2048\u2047\u00bf\u203d.\u2025\u2026\u3002\u00b7\u2055"
          + "\u2056\u2058\u2059\u205a\u205b\u205c\u205d\u205e'\u2039\u203a\"\u00ab\u00bb()["
          + "]{}\u2045\u2046\u300a\u300b\u300c\u300d\u300e\u300f\u3010\u3011\u2016\u00a7"
          + "\u00b6\u204b@*\u204e\u2051/\\&\u204a#%\u2030\u2031\u2020\u2021\u2022\u2023"
          + "\u2027\u2043\u204c\u204d\u2032\u2033\u2034\u2057\u2035\u2036\u2037\u2038\u203b"
          + "\u203f\u2054\u2040\u2050\u2041\u2042`\u00b4^\u00af\u00a8\u00b8\u00b0\u00a9"
          + "\u00ae\u2190\u2192\u2191\u2193+\u00b1\u00f7\u00d7<=>\u00ac|\u00a6~\u2052\u2044"
          + "\u2605\u2606\u00a4\u00a2$\u00a3\u00a5\u20ac";

  /** Pairs: a sign, and the one in MARKS it counts as. */
  private static final String SAME = "\u00a0 \u3000 \u2011\u2010\u2024.\u2018'\u2019'\u201a'\u201b'\u201c\"\u201d\"\u201e\"\u201f\"";

  /** Letters that are not a plain letter with an accent, and what they count as. */
  private static final String LETTERS =
      "\u00aaa \u00bao \u00c6ae \u00d0d \u00d8o \u00dfss \u00e6ae \u00f0d \u00f8o "
          + "\u0110d \u0111d \u0126h \u0127h \u0132ij \u0133ij \u013fl \u0140l \u0141l "
          + "\u0142l \u0152oe \u0153oe \u017fs \u2116no \u2122tm ";

  private static final int DIGITS = 1000, ALPHA = 2000, OTHER = 3000;
  private static final char[] WEIGHT = new char[0x3020];
  private static final java.util.HashMap<Character, String> WIDE = new java.util.HashMap<>();

  static {
    for (int i = 0; i < MARKS.length(); i++) WEIGHT[MARKS.charAt(i)] = (char) (i + 1);
    for (int i = 0; i < SAME.length(); i += 2) WEIGHT[SAME.charAt(i)] = WEIGHT[SAME.charAt(i + 1)];
    for (char c = 'a'; c <= 'z'; c++) WEIGHT[c] = WEIGHT[c - 32] = (char) (ALPHA + c);
    for (String s : LETTERS.trim().split(" ")) WIDE.put(s.charAt(0), s.substring(1));
  }

  private Names() {}

  /** What a name is compared by. Worth keeping when many names are put in order. */
  static int[] key(String name) {
    boolean plain = true;
    for (int i = 0; i < name.length() && plain; i++) plain = name.charAt(i) < 0x7f;
    String s = plain ? name : Normalizer.normalize(name, Normalizer.Form.NFD);
    int[] key = new int[s.length() + 8];
    int n = 0;
    for (int i = 0; i < s.length(); i++) {
      if (n + 4 > key.length) key = java.util.Arrays.copyOf(key, key.length * 2);
      char c = s.charAt(i);
      if (c >= '0' && c <= '9') {
        int end = i;
        while (end < s.length() && s.charAt(end) >= '0' && s.charAt(end) <= '9') end++;
        while (i < end - 1 && s.charAt(i) == '0') i++;
        int size = end - i;
        if (n + size + 1 > key.length) key = java.util.Arrays.copyOf(key, key.length * 2 + size);
        key[n++] = DIGITS + Math.min(size, 900);
        while (i < end) key[n++] = s.charAt(i++);
        i--;
        continue;
      }
      String wide = c < 0x80 ? null : WIDE.get(c);
      if (wide != null) {
        for (int k = 0; k < wide.length(); k++) key[n++] = WEIGHT[wide.charAt(k)];
        continue;
      }
      int w = c < WEIGHT.length ? WEIGHT[c] : 0;
      if (w == 0) {
        int type = Character.getType(c);
        if (type == Character.NON_SPACING_MARK
            || type == Character.ENCLOSING_MARK
            || type == Character.CONTROL
            || type == Character.FORMAT) continue;
        w = Character.isLetterOrDigit(c) ? OTHER + Character.toLowerCase(c) : DIGITS - 1;
      }
      key[n++] = w;
    }
    return java.util.Arrays.copyOf(key, n);
  }

  /** Two names, the same as by their keys. Nothing is made while both are plain letters, as most are. */
  static int order(String a, String b) {
    int n = a.length(), m = b.length();
    for (int i = 0, j = 0; ; ) {
      char x = i < n ? a.charAt(i) : 'a', y = j < m ? b.charAt(j) : 'a';
      if (x < ' ' || x > '~' || y < ' ' || y > '~') return compare(key(a), key(b));
      if (i == n || j == m) return i < n ? 1 : j < m ? -1 : 0;
      boolean p = x >= '0' && x <= '9', q = y >= '0' && y <= '9';
      if (p != q || !p) {
        int v = p ? DIGITS : WEIGHT[x], w = q ? DIGITS : WEIGHT[y];
        if (v != w) return v < w ? -1 : 1;
        i++;
        j++;
        continue;
      }
      int e = i, f = j;
      while (e < n && a.charAt(e) >= '0' && a.charAt(e) <= '9') e++;
      while (f < m && b.charAt(f) >= '0' && b.charAt(f) <= '9') f++;
      while (i < e - 1 && a.charAt(i) == '0') i++;
      while (j < f - 1 && b.charAt(j) == '0') j++;
      if (e - i > 800 || f - j > 800) return compare(key(a), key(b));
      if (e - i != f - j) return e - i < f - j ? -1 : 1;
      for (; i < e; i++, j++) if (a.charAt(i) != b.charAt(j)) return a.charAt(i) < b.charAt(j) ? -1 : 1;
    }
  }

  static int compare(int[] a, int[] b) {
    int n = Math.min(a.length, b.length);
    for (int i = 0; i < n; i++) if (a[i] != b[i]) return a[i] < b[i] ? -1 : 1;
    return a.length == b.length ? 0 : a.length < b.length ? -1 : 1;
  }
}
