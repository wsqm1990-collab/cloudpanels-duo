package os.cloudpanels.books;

import android.graphics.Bitmap;

/** What fills the screen at once: one page, or two side by side; and its picture. */
final class Leaf {
  final int part, page;
  /** The first letter in it, and the first one after it. */
  final int from, to;
  /** The pages of its piece. Null: it is a picture of a page. */
  final Pages g;
  Bitmap pic;

  Leaf(int part, int page, int from, int to, Pages g) {
    this.part = part;
    this.page = page;
    this.from = from;
    this.to = to;
    this.g = g;
  }

  boolean same(Leaf l) {
    return l != null && l.part == part && l.page == page && l.g == g;
  }
}
