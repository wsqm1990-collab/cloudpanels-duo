package os.cloudpanels.books;

import java.io.*;
import java.util.*;

/** A book that is open, whatever kind of file it is: its pieces, one at a time, what they are called, and its pictures. */
abstract class Volume implements Weaver.Of {
  /** One line of the list of chapters. */
  static final class Chapter {
    final String name;
    final int deep;
    /** Which piece it is in, and the name of the place there. Null: at its beginning. */
    final int part;
    final String at;

    Chapter(String name, int deep, int part, String at) {
      this.name = name;
      this.deep = deep;
      this.part = part;
      this.at = at;
    }
  }

  /** A place in the book. */
  static final class Spot {
    final int part;
    final String at;

    Spot(int part, String at) {
      this.part = part;
      this.at = at;
    }
  }

  String title = "", author = "", language = "", about = "", series = "", maker = "";
  float number;
  final List<Chapter> chapters = new ArrayList<>();
  /** What the common words of this book have as their size, against what a page has when it says nothing. 0: nobody looked yet. */
  float base;

  /** In how many pieces it comes. */
  abstract int parts();

  /** How large each one is, more or less: only to know which has the most of the book. */
  abstract int weight(int part);

  /** What is written in a piece. */
  abstract char[] page(int part) throws Exception;

  /** A picture, by its whole name. Null: it is not there. */
  abstract byte[] picture(String name) throws Exception;

  /** The picture of its cover. Null: it has none. */
  abstract byte[] cover() throws Exception;

  /** Where a link leads to. part: the piece where it is. Null: out of the book. */
  abstract Spot find(String where, int part);

  /** Which piece is being made now: the names of its pictures and of its sheets are told from there. */
  protected int now;

  /** Piece n, ready to be put on pages. One at a time. */
  synchronized Part part(int n) throws Exception {
    if (base == 0) base = common();
    return weave(n, base);
  }

  private static final String[][] COMMON = {
    {"pt", " não que uma um com para se do da os as é mas ele ela foi dos na no por mais muito seu sua eu quando era como também já "},
    {"en", " the and of to in that was he it his with for as had you not be at on by which her she but this from they "},
    {"es", " que de la el en y a los se del las un por con no una su para es al lo como más pero sus le ya o fue había "},
    {"fr", " de la le et les des en un du une que est pour qui dans a par plus pas au sur ne se il elle ce son avec je vous "},
    {"it", " di che la il un a per in una non sono si da come con del ma le i alla nel lo gli ha era della suo più anche "},
    {"de", " der die und in den von zu das mit sich des auf für ist im dem nicht ein eine als auch es an werden aus er hat dass sie "}
  };

  /** The language that it is really written in: what a file says of itself is often wrong, or nothing. */
  static String tongue(Part p, String said) {
    int[] many = new int[COMMON.length];
    int words = 0;
    for (int i = 0; i < p.length && words < 4000; ) {
      while (i < p.length && !Character.isLetter(p.text[i])) i++;
      int from = i;
      while (i < p.length && Character.isLetter(p.text[i])) i++;
      if (i == from) continue;
      words++;
      if (i - from > 6) continue;
      String w = " " + new String(p.text, from, i - from).toLowerCase(Locale.ROOT) + " ";
      for (int k = 0; k < many.length; k++) if (COMMON[k][1].contains(w)) many[k]++;
    }
    int best = 0;
    for (int k = 1; k < many.length; k++) if (many[k] > many[best]) best = k;
    return words < 60 || many[best] < words / 8 ? said : COMMON[best][0];
  }

  private Part weave(int n, float base) throws Exception {
    now = n;
    char[] s = page(n);
    Part p = Weaver.weave(s, s.length, this, base);
    if (p.blocks.isEmpty()) {
      // A page with nothing that can be shown is still a page.
      p.text = new char[] {'\n'};
      p.length = 1;
    }
    return p;
  }

  /** The size that most of the letters have, in the piece that has the most of them. */
  private float common() throws Exception {
    int most = 0;
    for (int i = 1; i < parts(); i++) if (weight(i) > weight(most)) most = i;
    Part p = weave(most, 1);
    Map<Float, Integer> all = new HashMap<>();
    float best = 1;
    int many = 0, sum = 0;
    for (int i = 0; i < p.runs; i++) {
      int n = p.end(i) - p.at[i];
      Integer had = all.get(p.size[i]);
      all.put(p.size[i], n += had == null ? 0 : had);
      sum += p.end(i) - p.at[i];
      if (n > many) {
        many = n;
        best = p.size[i];
      }
    }
    String is = tongue(p, language);
    if (!language.startsWith(is)) language = is;
    return sum < 600 || best < .5f || best > 2.2f ? 1 : best;
  }

  void close() {}

  // ---- What every kind needs --------------------------------------------------------------------------------------

  /** A name that is told from another one: "../a/b.html" from "text/c.html". */
  static String from(String base, String name) {
    int cut = name.indexOf('?');
    if (cut >= 0) name = name.substring(0, cut);
    name = unescape(name);
    if (name.startsWith("/")) return name.substring(1);
    List<String> way = new ArrayList<>(Arrays.asList(base.split("/", -1)));
    way.remove(way.size() - 1);
    for (String s : name.split("/", -1)) {
      if (s.equals("..")) {
        if (!way.isEmpty()) way.remove(way.size() - 1);
      } else if (!s.equals(".")) way.add(s);
    }
    StringBuilder b = new StringBuilder();
    for (String s : way) b.append(b.length() == 0 ? "" : "/").append(s);
    return b.toString();
  }

  /** The letters that a link writes with a %. */
  static String unescape(String s) {
    if (s.indexOf('%') < 0) return s;
    try {
      byte[] in = s.getBytes("UTF-8"), out = new byte[in.length];
      int n = 0;
      for (int i = 0; i < in.length; i++) {
        int a = i + 2 < in.length && in[i] == '%' ? Character.digit(in[i + 1], 16) : -1, b = a < 0 ? -1 : Character.digit(in[i + 2], 16);
        if (b < 0) out[n++] = in[i];
        else {
          out[n++] = (byte) (a << 4 | b);
          i += 2;
        }
      }
      return new String(out, 0, n, "UTF-8");
    } catch (UnsupportedEncodingException never) {
      return s;
    }
  }

  /** The name of a person as it is said, and not as it is put in order: "Assis, Machado de". */
  static String person(String s) {
    s = tidy(s);
    int c = s.indexOf(',');
    if (c <= 0 || c != s.lastIndexOf(',') || s.indexOf(';') >= 0 || s.indexOf('&') >= 0) return s;
    String first = s.substring(c + 1).trim();
    return first.isEmpty() || first.matches("(?i)(?:jr|sr|filho|neto|junior|júnior|ph\\.? ?d|m\\.? ?d)\\.?") ? s : first + " " + s.substring(0, c).trim();
  }

  static String tidy(String s) {
    return s.replaceAll("<[^>]{0,200}>", " ").replaceAll("[\\s\u00a0\u200b\ufeff]+", " ").trim();
  }
}
