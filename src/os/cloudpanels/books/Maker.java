package os.cloudpanels.books;

import android.graphics.*;

/** Makes the pages of the book that is open. Only on the thread that works for it. */
abstract class Maker {
  /** What goes around each page: above it, and below on both sides. */
  interface Edges {
    String[] of(Leaf l);
  }

  Look look;
  int width, height;
  float density = 1;
  Edges edges;

  /** Another look, or another size of the screen: everything has to be made again. */
  void shape(Look look, int width, int height, float density) {
    this.look = look;
    this.width = width;
    this.height = height;
    this.density = density;
  }

  /** The leaf where this letter of this piece is, without its picture. */
  abstract Leaf at(int part, int letter) throws Exception;

  /** Page n of a piece. */
  abstract Leaf page(int part, int n) throws Exception;

  /** The one that comes after, or before. Null: the book ends, or begins, here. */
  abstract Leaf beside(Leaf l, int way) throws Exception;

  /** What is in the middle of it. */
  abstract void inside(Leaf l, Canvas c) throws Exception;

  /** How many pages show at once. */
  int columns() {
    return 1;
  }

  /** What is being made is not wanted any more, until ready() says that something else is. */
  void hurry() {}

  void ready() {}

  private final Paint low = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  Typeface face;

  /** How much of the screen is left above and below for what goes around. */
  int above() {
    return Math.round(46 * density);
  }

  int below() {
    return Math.round(44 * density);
  }

  int side() {
    return Math.round(Look.MARGINS[look.margin] * density);
  }

  /** old: a picture that nobody needs any more. */
  void draw(Leaf l, Bitmap old) throws Exception {
    Bitmap b = old != null && old.getWidth() == width && old.getHeight() == height ? old : Bitmap.createBitmap(width, height, Bitmap.Config.RGB_565);
    int[] ink = Look.PAPERS[look.paper];
    b.eraseColor(ink[0]);
    Canvas c = new Canvas(b);
    inside(l, c);
    String[] e = edges == null ? null : edges.of(l);
    if (e != null) {
      low.setTypeface(face);
      low.setTextSize(12.5f * density);
      low.setColor(ink[2]);
      float x = Math.min(side(), 44 * density), w = width - 2 * x;
      String top = cut(e[0], w);
      c.drawText(top, (width - low.measureText(top)) / 2, 27 * density, low);
      float y = height - 17 * density, right = low.measureText(e[2]);
      c.drawText(cut(e[1], w - right - 14 * density), x, y, low);
      c.drawText(e[2], x + w - right, y, low);
    }
    l.pic = b;
  }

  private String cut(String s, float w) {
    if (low.measureText(s) <= w) return s;
    int n = low.breakText(s, true, w - low.measureText("…"), null);
    return s.substring(0, Math.max(0, n)).trim() + "…";
  }
}
