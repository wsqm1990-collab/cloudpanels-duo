package os.cloudpanels.books;

import java.io.*;
import java.util.*;

/**
 * Where a word may be cut at the end of a line, by the way that Frank Liang found for TeX: small pieces of words that say, for each place
 * between two letters, how good or how bad it is to cut there. The pieces of each language come from the people of hyph-utf8.
 */
final class Syllables {
  /** Letters of the pieces, all together; and where each piece begins in them, in order. */
  private final char[] letters;
  private final int[] starts;
  /** The numbers of each piece, one more than its letters. */
  private final byte[] says;
  /** The pieces that begin with each letter. */
  private final Map<Character, int[]> first = new HashMap<>();
  private final Map<String, int[]> except = new HashMap<>();
  private final int left, right;
  private final int[] points = new int[80];
  private final char[] word = new char[80];
  private final Map<String, byte[]> known = new LinkedHashMap<String, byte[]>(512, .75f, true) {
    protected boolean removeEldestEntry(Map.Entry<String, byte[]> e) {
      return size() > 4000;
    }
  };

  /** pieces: one for each line, as in ".ab1c", in the order of their letters; the words that are out of the rule begin with =. */
  Syllables(String pieces, int left, int right) {
    this.left = left;
    this.right = right;
    String[] l = pieces.split("\n");
    int n = 0, size = 0;
    for (String s : l)
      if (!s.isEmpty() && s.charAt(0) != '=') {
        n++;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) < '0' || s.charAt(i) > '9') size++;
      }
    letters = new char[size];
    starts = new int[n + 1];
    says = new byte[size + n];
    int k = 0, at = 0;
    char now = 0;
    int from = 0;
    for (String s : l) {
      if (s.isEmpty()) continue;
      if (s.charAt(0) == '=') {
        String w = s.substring(1).replace("-", "");
        List<Integer> cuts = new ArrayList<>();
        for (int i = 1, c = 0; i < s.length(); i++) if (s.charAt(i) == '-') cuts.add(c); else c++;
        int[] c = new int[cuts.size()];
        for (int i = 0; i < c.length; i++) c[i] = cuts.get(i);
        except.put(w, c);
        continue;
      }
      starts[k] = at;
      int digit = 0;
      for (int i = 0; i < s.length(); i++) {
        char c = s.charAt(i);
        if (c >= '0' && c <= '9') digit = c - '0';
        else {
          says[at + k] = (byte) digit;
          digit = 0;
          letters[at++] = c;
        }
      }
      says[at + k] = (byte) digit;
      char a = letters[starts[k]];
      if (a != now) {
        if (now != 0) first.put(now, new int[] {from, k});
        now = a;
        from = k;
      }
      k++;
    }
    if (now != 0) first.put(now, new int[] {from, k});
    starts[k] = at;
  }

  /** The places of a word where it may be cut: how many letters stay before. Null: none. */
  synchronized byte[] cuts(char[] t, int from, int to) {
    int n = to - from;
    if (n < left + right || n > 60) return null;
    String w = new String(t, from, n).toLowerCase(Locale.ROOT);
    if (w.length() != n) return null;
    byte[] had = known.get(w);
    if (had != null) return had.length == 0 ? null : had;
    had = find(w);
    known.put(w, had == null ? new byte[0] : had);
    return had;
  }

  private byte[] find(String w) {
    int n = w.length();
    int[] ex = except.get(w);
    Arrays.fill(points, 0, n + 3, 0);
    if (ex != null) for (int c : ex) points[c + 1] = 1;
    else {
      word[0] = word[n + 1] = '.';
      w.getChars(0, n, word, 1);
      for (int i = 0; i <= n; i++) {
        int[] r = first.get(word[i]);
        if (r == null) continue;
        int a = r[0], b = r[1];
        // All the pieces that the letters from here on begin with: the range gets smaller with each letter.
        for (int len = 1; i + len <= n + 2 && a < b; len++) {
          // The one that ends here is the first of its range.
          if (starts[a + 1] - starts[a] == len) {
            for (int k = 0, at = starts[a] + a; k <= len; k++) if (says[at + k] > points[i + k]) points[i + k] = says[at + k];
            a++;
          }
          if (i + len > n + 1) break;
          char c = word[i + len];
          a = edge(a, b, len, c);
          b = edge(a, b, len, (char) (c + 1));
        }
      }
    }
    int many = 0;
    for (int i = left; i <= n - right; i++) if ((points[i + 1] & 1) != 0) many++;
    if (many == 0) return null;
    byte[] out = new byte[many];
    for (int i = left, k = 0; i <= n - right; i++) if ((points[i + 1] & 1) != 0) out[k++] = (byte) i;
    return out;
  }

  /** The first piece, from a to b, whose letter at this place is not before c. */
  private int edge(int a, int b, int at, char c) {
    while (a < b) {
      int m = (a + b) >>> 1, s = starts[m];
      if (s + at >= starts[m + 1] || letters[s + at] < c) a = m + 1;
      else b = m;
    }
    return a;
  }

  // ---- One for each language ---------------------------------------------------------------------------------

  interface Shelf {
    /** Null: there is none with this name. */
    InputStream open(String name) throws IOException;
  }

  private static final Map<String, Syllables> all = new HashMap<>();
  /** How many letters stay together at least, at each side of the cut. */
  private static final String[] KNOWN = {"pt", "en", "es", "fr", "it", "de"};
  private static final int[] LEFT = {2, 2, 2, 2, 2, 2}, RIGHT = {3, 3, 2, 3, 2, 3};

  /** The one of a language, as "pt-BR". Null: its words are not cut. */
  static synchronized Syllables of(String language, Shelf from) {
    String code = language == null || language.length() < 2 ? "" : language.substring(0, 2).toLowerCase(Locale.US);
    if (language != null && language.toLowerCase(Locale.US).startsWith("por")) code = "pt";
    if (language != null && language.toLowerCase(Locale.US).startsWith("spa")) code = "es";
    if (language != null && language.toLowerCase(Locale.US).startsWith("ger")) code = "de";
    int k = Arrays.asList(KNOWN).indexOf(code);
    if (k < 0) return null;
    Syllables had = all.get(code);
    if (had != null || all.containsKey(code)) return had;
    try (InputStream in = from.open(code)) {
      if (in != null) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        had = new Syllables(new String(o.toByteArray(), "UTF-8"), LEFT[k], RIGHT[k]);
      }
    } catch (IOException missing) {
      had = null;
    }
    all.put(code, had);
    return had;
  }
}
