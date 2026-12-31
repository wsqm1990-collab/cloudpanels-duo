package os.cloudpanels.books;

import java.util.*;

/**
 * Where a letter is in the whole book: in which chapter, on which page, and how much is left. At first only the size of each piece is
 * known; the rest is filled in while somebody goes through all of them, and stays for the next time.
 */
final class Where {
  final List<Volume.Chapter> chapters;
  private final int[] weights;
  /** The letters of each piece. Below zero: not known yet. */
  final int[] letters;
  /** Where each chapter begins in its piece. Below zero: not known yet. */
  final int[] begins;
  /** The pages of each piece, as they look now; and in which page of its piece each chapter begins. Null: not all of them were counted. */
  volatile int[] pages, starts;

  /** Each piece is a page of the file, and is called by its number even when it shows in several times. */
  private boolean flat;

  /** The pages are the ones of the file: there is nothing to count. */
  void flat() {
    flat = true;
    int[] one = new int[letters.length];
    Arrays.fill(one, 1);
    Arrays.fill(letters, 1000);
    Arrays.fill(begins, 0);
    starts = new int[begins.length];
    pages = one;
  }

  Where(List<Volume.Chapter> chapters, int[] weights) {
    this.chapters = chapters;
    this.weights = weights;
    letters = new int[weights.length];
    begins = new int[chapters.size()];
    Arrays.fill(letters, -1);
    for (int i = 0; i < begins.length; i++) begins[i] = chapters.get(i).at == null ? 0 : chapters.get(i).at.startsWith("@") ? Integer.parseInt(chapters.get(i).at.substring(1)) : -1;
  }

  /** A piece is open: what it has is known from now on. */
  void saw(int part, Part p) {
    letters[part] = p.length;
    for (int i = 0; i < begins.length; i++) {
      Volume.Chapter c = chapters.get(i);
      if (c.part != part || c.at == null || c.at.startsWith("@")) continue;
      Integer at = p.names.get(c.at);
      begins[i] = at == null ? 0 : at;
    }
  }

  boolean whole() {
    for (int n : letters) if (n < 0) return false;
    return true;
  }

  /** How many letters a piece has, or seems to have. */
  private double size(int part) {
    if (letters[part] >= 0) return letters[part];
    double l = 0, w = 0;
    for (int i = 0; i < letters.length; i++)
      if (letters[i] > 400) {
        l += letters[i];
        w += weights[i];
      }
    return weights[part] * (w > 0 ? l / w : .6);
  }

  double all() {
    double n = 0;
    for (int i = 0; i < letters.length; i++) n += size(i);
    return Math.max(1, n);
  }

  /** The letters before this one. */
  double before(int part, int at) {
    double n = 0;
    for (int i = 0; i < part && i < letters.length; i++) n += size(i);
    return n + Math.min(at, size(Math.min(part, letters.length - 1)));
  }

  /** The piece that is at this much of the book, and the letter in it: from 0 to 1. */
  int[] at(double much) {
    double n = much * all();
    for (int i = 0; i < letters.length; i++) {
      double s = size(i);
      if (n < s || i == letters.length - 1) return new int[] {i, (int) Math.max(0, Math.min(n, s - 1))};
      n -= s;
    }
    return new int[] {0, 0};
  }

  int total() {
    int[] p = pages;
    if (p == null) return 0;
    int n = 0;
    for (int i : p) n += i;
    return n;
  }

  /** The number of a page of a piece, from 1. 0: nobody knows yet. */
  int number(int part, int page) {
    int[] p = pages;
    if (p == null) return 0;
    int n = flat ? 1 : page + 1;
    for (int i = 0; i < part; i++) n += p[i];
    return n;
  }

  /** On which page a chapter begins. 0: nobody knows yet. */
  int start(int chapter) {
    int[] s = starts;
    return s == null ? 0 : number(chapters.get(chapter).part, s[chapter]);
  }

  /** The piece where page n is, from 1, and which one of its pages it is. */
  int[] page(int n) {
    int[] p = pages;
    if (p == null) return null;
    n--;
    for (int i = 0; i < p.length; i++) {
      if (n < p[i]) return new int[] {i, Math.max(0, n)};
      n -= p[i];
    }
    return new int[] {p.length - 1, Math.max(0, p[p.length - 1] - 1)};
  }

  /** The chapter of a letter. Below zero: it comes before the first one. */
  int chapter(int part, int at) {
    int best = -1;
    for (int i = 0; i < begins.length; i++) {
      int p = chapters.get(i).part;
      if (p < part || p == part && Math.max(0, begins[i]) <= at) best = i;
    }
    return best;
  }

  /** The name of the chapter where a letter is, or of the one it is inside of. */
  String name(int part, int at) {
    int i = chapter(part, at);
    return i < 0 ? "" : chapters.get(i).name;
  }

  /** The letters until the next chapter. */
  double left(int part, int at) {
    double here = before(part, at), next = all();
    for (int i = 0; i < begins.length; i++) {
      int p = chapters.get(i).part;
      if (p < part || p == part && Math.max(0, begins[i]) <= at) continue;
      next = Math.min(next, before(p, Math.max(0, begins[i])));
    }
    return Math.max(0, next - here);
  }
}
