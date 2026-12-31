package os.cloudpanels.books;

import java.nio.*;
import java.nio.charset.*;
import java.util.*;

/**
 * Reads the pages of a book as they are written: XHTML, the HTML of older ones, and the lists of an EPUB. What is badly written is read
 * too, as well as it can be: nothing here gives up.
 */
final class Markup {
  /** Who listens. The names come in small letters and without what is before the two points. */
  interface Ear {
    /** alone: it has nothing inside, and close() is not going to be said. */
    void open(String tag, Markup m, boolean alone);

    void close(String tag);

    /** b belongs to who reads: what matters in it is copied. */
    void text(char[] b, int from, int to);
  }

  // ---- What is written in a tag ----------------------------------------------------------------------

  private String[] names = new String[16], values = new String[16];
  private int count;

  /** Null: it was not written. */
  String get(String name) {
    for (int i = 0; i < count; i++) if (names[i].equals(name)) return values[i];
    // With something before it, as in xlink:href.
    for (int i = 0; i < count; i++) if (names[i].length() > name.length() && names[i].endsWith(name) && names[i].charAt(names[i].length() - name.length() - 1) == ':') return values[i];
    return null;
  }

  // ---- Reading ------------------------------------------------------------------------------------------

  private static final Set<String> VOID = new HashSet<>(Arrays.asList("br hr img input meta link col area base wbr embed source param track pagebreak".split(" ")));
  private final Map<String, String> known = new HashMap<>();
  private char[] out = new char[1024];

  /** html: with the rules of the pages, where some tags never have anything inside. Without it, any list. */
  static void read(char[] s, int n, boolean html, Ear ear) {
    new Markup().go(s, n, html, ear);
  }

  private void go(char[] s, int n, boolean html, Ear ear) {
    int i = 0;
    while (i < n) {
      if (s[i] != '<') {
        int from = i;
        while (i < n && s[i] != '<') i++;
        text(s, from, i, ear);
        continue;
      }
      char c = i + 1 < n ? s[i + 1] : 0;
      if (c == '!') {
        if (at(s, n, i, "<!--")) i = after(s, n, i + 4, "-->");
        else if (at(s, n, i, "<![CDATA[")) {
          int end = find(s, n, i + 9, "]]>");
          if (end > i + 9) ear.text(s, i + 9, end);
          i = Math.min(n, end + 3);
        } else i = declaration(s, n, i + 2);
      } else if (c == '?') i = after(s, n, i + 2, ">");
      else if (c == '/' && i + 2 < n && letter(s[i + 2])) {
        int from = i + 2, to = from;
        while (to < n && s[to] != '>' && s[to] > ' ' && s[to] != '<') to++;
        String tag = name(s, from, to);
        while (to < n && s[to] != '>' && s[to] != '<') to++;
        i = to < n && s[to] == '>' ? to + 1 : to;
        if (!html || !VOID.contains(tag)) ear.close(tag);
      } else if (letter(c)) i = tag(s, n, i + 1, html, ear);
      else {
        ear.text(s, i, i + 1); // Only a sign that somebody wrote.
        i++;
      }
    }
  }

  private int tag(char[] s, int n, int i, boolean html, Ear ear) {
    int from = i;
    while (i < n && s[i] > ' ' && s[i] != '>' && s[i] != '/' && s[i] != '<') i++;
    String tag = name(s, from, i);
    count = 0;
    boolean alone = false;
    while (i < n && s[i] != '>') {
      char c = s[i];
      if (c == '/') alone = true;
      if (c <= ' ' || c == '/' || c == '"' || c == '\'' || c == '=') {
        i++;
        continue;
      }
      if (c == '<') break; // It was never closed.
      alone = false;
      int a = i;
      while (i < n && s[i] > ' ' && s[i] != '=' && s[i] != '>' && s[i] != '/' && s[i] != '<') i++;
      String name = lower(s, a, i);
      while (i < n && s[i] <= ' ') i++;
      String value = "";
      if (i < n && s[i] == '=') {
        i++;
        while (i < n && s[i] <= ' ') i++;
        if (i < n && (s[i] == '"' || s[i] == '\'')) {
          char q = s[i++];
          int v = i;
          while (i < n && s[i] != q) i++;
          value = clean(s, v, i);
          i++;
        } else {
          int v = i;
          while (i < n && s[i] > ' ' && s[i] != '>') i++;
          if (i > v && i < n && s[i] == '>' && s[i - 1] == '/') i--;
          value = clean(s, v, i);
        }
      }
      if (count == names.length) {
        names = Arrays.copyOf(names, 2 * count);
        values = Arrays.copyOf(values, 2 * count);
      }
      names[count] = name;
      values[count++] = value;
    }
    if (i < n && s[i] == '>') i++;
    alone |= html && VOID.contains(tag);
    ear.open(tag, this, alone);
    if (alone) return i;
    if (html && (tag.equals("script") || tag.equals("style"))) {
      // What is inside is not of the page.
      int end = i;
      while (end < n && !(s[end] == '<' && end + 1 < n && s[end + 1] == '/' && end + 2 + tag.length() <= n && lower(s, end + 2, end + 2 + tag.length()).equals(tag))) end++;
      if (end > i) ear.text(s, i, end);
      i = end;
    }
    return i;
  }

  private static boolean letter(char c) {
    return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '_';
  }

  /** Without what comes before the two points. */
  private String name(char[] s, int from, int to) {
    for (int i = from; i < to; i++) if (s[i] == ':') from = i + 1;
    String t = lower(s, from, to), had = known.get(t);
    if (had == null) known.put(t, had = t);
    return had;
  }

  private static String lower(char[] s, int from, int to) {
    for (int i = from; i < to; i++) if (s[i] >= 'A' && s[i] <= 'Z') return new String(s, from, to - from).toLowerCase(Locale.US);
    return new String(s, from, to - from);
  }

  private static boolean at(char[] s, int n, int i, String what) {
    if (i + what.length() > n) return false;
    for (int k = 0; k < what.length(); k++) if (s[i + k] != what.charAt(k)) return false;
    return true;
  }

  private static int find(char[] s, int n, int i, String what) {
    for (; i < n; i++) if (s[i] == what.charAt(0) && at(s, n, i, what)) return i;
    return n;
  }

  private static int after(char[] s, int n, int i, String what) {
    return Math.min(n, find(s, n, i, what) + what.length());
  }

  /** What is between the marks of a DOCTYPE, which may have others inside. */
  private static int declaration(char[] s, int n, int i) {
    int in = 0;
    for (; i < n; i++) {
      if (s[i] == '[') in++;
      else if (s[i] == ']') in--;
      else if (s[i] == '>' && in <= 0) return i + 1;
    }
    return n;
  }

  // ---- The letters that are written with a name --------------------------------------------------------------

  private void text(char[] s, int from, int to, Ear ear) {
    int i = from;
    while (i < to && s[i] != '&') i++;
    if (i == to) {
      ear.text(s, from, to);
      return;
    }
    int n = unfold(s, from, to);
    ear.text(out, 0, n);
  }

  private String clean(char[] s, int from, int to) {
    for (int i = from; i < to; i++) if (s[i] == '&') return new String(out, 0, unfold(s, from, to));
    return new String(s, from, to - from);
  }

  private int unfold(char[] s, int from, int to) {
    if (out.length < to - from) out = new char[2 * (to - from)];
    int n = 0;
    for (int i = from; i < to; i++) {
      char c = s[i];
      if (c == '&') {
        int e = i + 1;
        while (e < to && e < i + 34 && (Character.isLetterOrDigit(s[e]) || s[e] == '#' && e == i + 1)) e++;
        int code = e > i + 1 ? code(s, i + 1, e) : -1;
        if (code > 0) {
          n += Character.toChars(code, out, n);
          i = e < to && s[e] == ';' ? e : e - 1;
          continue;
        }
      }
      out[n++] = c;
    }
    return n;
  }

  private static int code(char[] s, int from, int to) {
    if (s[from] == '#') {
      boolean hex = to > from + 1 && (s[from + 1] == 'x' || s[from + 1] == 'X');
      int v = 0;
      for (int i = from + (hex ? 2 : 1); i < to; i++) {
        int d = Character.digit(s[i], hex ? 16 : 10);
        if (d < 0 || v > 0x10ffff) return -1;
        v = v * (hex ? 16 : 10) + d;
      }
      // What Windows has where the others have nothing.
      if (v >= 0x80 && v < 0xa0) return WINDOWS.charAt(v - 0x80);
      return v == 0 || v > 0x10ffff || v >= 0xd800 && v < 0xe000 ? -1 : v;
    }
    Integer c = Named.ALL.get(new String(s, from, to - from));
    return c == null ? -1 : c;
  }

  static final String WINDOWS = "\u20ac\u0081\u201a\u0192\u201e\u2026\u2020\u2021\u02c6\u2030\u0160\u2039\u0152\u008d\u017d\u008f\u0090\u2018\u2019\u201c\u201d\u2022\u2013\u2014\u02dc\u2122\u0161\u203a\u0153\u009d\u017e\u0178";

  private static final class Named {
    static final Map<String, Integer> ALL = new HashMap<>();

    static {
      String[] s = ("amp 26 lt 3c gt 3e quot 22 apos 27 nbsp a0 "
          + "AElig c6 Aacute c1 Acirc c2 Agrave c0 Alpha 391 Aring c5 Atilde c3 Auml c4 Beta 392 Ccedil c7 Chi 3a7 Dagger 2021 "
          + "Delta 394 ETH d0 Eacute c9 Ecirc ca Egrave c8 Epsilon 395 Eta 397 Euml cb Gamma 393 Iacute cd Icirc ce Igrave cc "
          + "Iota 399 Iuml cf Kappa 39a Lambda 39b Mu 39c Ntilde d1 Nu 39d OElig 152 Oacute d3 Ocirc d4 Ograve d2 Omega 3a9 "
          + "Omicron 39f Oslash d8 Otilde d5 Ouml d6 Phi 3a6 Pi 3a0 Prime 2033 Psi 3a8 Rho 3a1 Scaron 160 Sigma 3a3 THORN de "
          + "Tau 3a4 Theta 398 Uacute da Ucirc db Ugrave d9 Upsilon 3a5 Uuml dc Xi 39e Yacute dd Yuml 178 Zeta 396 aacute e1 "
          + "acirc e2 acute b4 aelig e6 agrave e0 alefsym 2135 alpha 3b1 and 2227 ang 2220 aring e5 asymp 2248 atilde e3 auml e4 "
          + "bdquo 201e beta 3b2 brvbar a6 bull 2022 cap 2229 ccedil e7 cedil b8 cent a2 chi 3c7 circ 2c6 clubs 2663 cong 2245 "
          + "copy a9 crarr 21b5 cup 222a curren a4 dArr 21d3 dagger 2020 darr 2193 deg b0 delta 3b4 diams 2666 divide f7 eacute e9 "
          + "ecirc ea egrave e8 empty 2205 emsp 2003 ensp 2002 epsilon 3b5 equiv 2261 eta 3b7 eth f0 euml eb euro 20ac exist 2203 "
          + "fnof 192 forall 2200 frac12 bd frac14 bc frac34 be frasl 2044 gamma 3b3 ge 2265 hArr 21d4 harr 2194 hearts 2665 "
          + "hellip 2026 iacute ed icirc ee iexcl a1 igrave ec image 2111 infin 221e int 222b iota 3b9 iquest bf isin 2208 iuml ef "
          + "kappa 3ba lArr 21d0 lambda 3bb lang 2329 laquo ab larr 2190 lceil 2308 ldquo 201c le 2264 lfloor 230a lowast 2217 "
          + "loz 25ca lrm 200e lsaquo 2039 lsquo 2018 macr af mdash 2014 micro b5 middot b7 minus 2212 mu 3bc nabla 2207 ndash 2013 "
          + "ne 2260 ni 220b not ac notin 2209 nsub 2284 ntilde f1 nu 3bd oacute f3 ocirc f4 oelig 153 ograve f2 oline 203e "
          + "omega 3c9 omicron 3bf oplus 2295 or 2228 ordf aa ordm ba oslash f8 otilde f5 otimes 2297 ouml f6 para b6 part 2202 "
          + "permil 2030 perp 22a5 phi 3c6 pi 3c0 piv 3d6 plusmn b1 pound a3 prime 2032 prod 220f prop 221d psi 3c8 rArr 21d2 "
          + "radic 221a rang 232a raquo bb rarr 2192 rceil 2309 rdquo 201d real 211c reg ae rfloor 230b rho 3c1 rlm 200f "
          + "rsaquo 203a rsquo 2019 sbquo 201a scaron 161 sdot 22c5 sect a7 shy ad sigma 3c3 sigmaf 3c2 sim 223c spades 2660 "
          + "sub 2282 sube 2286 sum 2211 sup 2283 sup1 b9 sup2 b2 sup3 b3 supe 2287 szlig df tau 3c4 there4 2234 theta 3b8 "
          + "thetasym 3d1 thinsp 2009 thorn fe tilde 2dc times d7 trade 2122 uArr 21d1 uacute fa uarr 2191 ucirc fb ugrave f9 "
          + "uml a8 upsih 3d2 upsilon 3c5 uuml fc weierp 2118 xi 3be yacute fd yen a5 yuml ff zeta 3b6 zwj 200d zwnj 200c").split(" ");
      for (int i = 0; i < s.length; i += 2) ALL.put(s[i], Integer.parseInt(s[i + 1], 16));
    }
  }

  // ---- From bytes to letters -----------------------------------------------------------------------------------

  private static final Charset UTF = Charset.forName("UTF-8"), LATIN = Charset.forName("windows-1252");

  /** As the page itself says that it is written; when it does not, UTF-8 if it can be. */
  static char[] letters(byte[] b) {
    if (b.length >= 2 && (b[0] & 255) == 0xfe && (b[1] & 255) == 0xff) return letters(b, 2, Charset.forName("UTF-16BE"));
    if (b.length >= 2 && (b[0] & 255) == 0xff && (b[1] & 255) == 0xfe) return letters(b, 2, Charset.forName("UTF-16LE"));
    if (b.length >= 3 && (b[0] & 255) == 0xef && (b[1] & 255) == 0xbb && (b[2] & 255) == 0xbf) return letters(b, 3, UTF);
    String head = new String(b, 0, Math.min(b.length, 1024), LATIN).toLowerCase(Locale.US);
    int at = head.startsWith("<?xml") ? head.indexOf("encoding=") : -1, skip = 9;
    if (at < 0 || at > 100) {
      at = head.indexOf("charset=");
      skip = 8;
    }
    if (at >= 0) {
      int from = at + skip;
      while (from < head.length() && (head.charAt(from) == '"' || head.charAt(from) == '\'' || head.charAt(from) == ' ')) from++;
      int to = from;
      while (to < head.length() && (Character.isLetterOrDigit(head.charAt(to)) || "-_:.".indexOf(head.charAt(to)) >= 0)) to++;
      String name = head.substring(from, to);
      // Many say one thing and are another: what is well written in UTF-8 is never by chance.
      if (!name.startsWith("utf") && !name.equals("us-ascii"))
        try {
          Charset said = name.equals("iso-8859-1") ? LATIN : Charset.forName(name);
          return plain(b) ? letters(b, 0, UTF) : letters(b, 0, said);
        } catch (IllegalArgumentException unknown) {
          return guess(b, 0);
        }
    }
    return guess(b, 0);
  }

  /** Whether it has letters of more than one byte, and all of them are well written in UTF-8. */
  static boolean plain(byte[] b) {
    boolean any = false;
    for (int i = 0; i < b.length; i++) {
      int c = b[i] & 255;
      if (c < 0x80) continue;
      int more = c >= 0xc2 && c < 0xe0 ? 1 : c >= 0xe0 && c < 0xf0 ? 2 : c >= 0xf0 && c < 0xf5 ? 3 : -1;
      if (more < 0) return false;
      for (; more > 0; more--) if (++i >= b.length || (b[i] & 0xc0) != 0x80) return i >= b.length && any;
      any = true;
    }
    return any;
  }

  static char[] guess(byte[] b, int from) {
    boolean high = false;
    for (int i = from; i < b.length && !high; i++) high = b[i] < 0;
    return letters(b, from, !high || plain(from == 0 ? b : Arrays.copyOfRange(b, from, b.length)) ? UTF : LATIN);
  }

  static char[] letters(byte[] b, int from, Charset as) {
    CharBuffer c = as.decode(ByteBuffer.wrap(b, from, b.length - from));
    char[] out = c.hasArray() ? c.array() : null;
    if (out != null && c.arrayOffset() == 0 && c.length() == out.length) return out;
    out = new char[c.length()];
    c.get(out);
    return out;
  }
}
