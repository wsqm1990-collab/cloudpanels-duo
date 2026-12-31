package os.cloudpanels.books;

import java.util.*;

/** A piece of a book, as it was written: its letters, how each one is written, and the blocks that they make. Nothing here knows of pages. */
final class Part {
  static final int BOLD = 1, ITALIC = 2, MONO = 4, UP = 8, DOWN = 16, UNDER = 32, STRIKE = 64, LINK = 128;
  /** In the place of a picture. */
  static final char PICTURE = '\ufffc';

  char[] text = new char[4096];
  int length;

  /** Run k goes from at[k] until where the next one begins. */
  int runs;
  int[] at = new int[64], how = new int[64];
  float[] size = new float[64];

  static final class Block {
    static final byte WORDS = 0, PICTURE = 1, RULE = 2, ROW = 3;
    byte kind = WORDS, align;
    /** 1 to 6: it is a title. */
    byte title;
    int from, to;
    /** In letters of the size of the book. NaN: nobody asked, and the page decides. */
    float indent = Float.NaN, top = Float.NaN, bottom = Float.NaN, left, right;
    /** On a page of its own from here on; the words keep their lines. */
    boolean page, pre;
    /** What is before it, in a list. */
    String mark;
    /** How many of its letters are the large one of the beginning. */
    int drop;
    /** A line of a table: where each of its places ends. */
    int[] cells;
    /** How many places the table has. */
    int columns;
  }

  final List<Block> blocks = new ArrayList<>();

  static final class Picture {
    int at;
    String name, says;
    /** As the page asks for it, in letters of the size of the book; 0: nobody asked. Below zero: a part of the width of the page. */
    float wide, high;
  }

  final List<Picture> pictures = new ArrayList<>();

  static final class Link {
    int from, to;
    String where;
    /** It says of itself that it is the number of a note. */
    boolean note;
  }

  final List<Link> links = new ArrayList<>();
  /** The places that have a name. */
  final Map<String, Integer> names = new HashMap<>();

  void letter(char c) {
    if (length == text.length) text = Arrays.copyOf(text, length * 2);
    text[length++] = c;
  }

  /** What comes from here on is written like this. */
  void style(int how, float size) {
    if (runs > 0 && this.how[runs - 1] == how && this.size[runs - 1] == size) return;
    if (runs > 0 && at[runs - 1] == length) runs--;
    if (runs > 0 && this.how[runs - 1] == how && this.size[runs - 1] == size) return;
    if (runs == at.length) {
      at = Arrays.copyOf(at, 2 * runs);
      this.how = Arrays.copyOf(this.how, 2 * runs);
      this.size = Arrays.copyOf(this.size, 2 * runs);
    }
    at[runs] = length;
    this.how[runs] = how;
    this.size[runs++] = size;
  }

  /** The run in which a letter is. */
  int run(int i) {
    int k = Arrays.binarySearch(at, 0, runs, i);
    return k >= 0 ? k : Math.max(0, -k - 2);
  }

  int end(int run) {
    return run + 1 < runs ? at[run + 1] : length;
  }

  /** The block in which a letter is, or the one after it. */
  int block(int i) {
    int a = 0, b = blocks.size() - 1;
    while (a < b) {
      int m = (a + b) / 2;
      if (blocks.get(m).to <= i) a = m + 1;
      else b = m;
    }
    return a;
  }

  Picture picture(int i) {
    int a = 0, b = pictures.size() - 1;
    while (a <= b) {
      int m = (a + b) / 2, p = pictures.get(m).at;
      if (p == i) return pictures.get(m);
      if (p < i) a = m + 1;
      else b = m - 1;
    }
    return null;
  }

  /** The link that is on a letter. Null: none. */
  Link link(int i) {
    int a = 0, b = links.size() - 1;
    while (a <= b) {
      int m = (a + b) / 2;
      Link l = links.get(m);
      if (i < l.from) b = m - 1;
      else if (i >= l.to) a = m + 1;
      else return l;
    }
    return null;
  }

  /** The words between two places, without what is not a word. */
  String words(int from, int to) {
    StringBuilder s = new StringBuilder(Math.max(0, to - from));
    for (int i = Math.max(0, from); i < Math.min(length, to); i++) if (text[i] != PICTURE && text[i] != '\u00ad') s.append(text[i] == '\t' ? ' ' : text[i]);
    return s.toString();
  }

  /** Nothing else is coming. */
  void trim() {
    text = Arrays.copyOf(text, length);
    at = Arrays.copyOf(at, runs);
    how = Arrays.copyOf(how, runs);
    size = Arrays.copyOf(size, runs);
  }
}
