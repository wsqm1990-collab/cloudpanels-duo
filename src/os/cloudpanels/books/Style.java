package os.cloudpanels.books;

/** How a piece of a book asks to be written. What nobody asked for says so: then the page decides. */
final class Style implements Cloneable {
  static final byte NONE = 0, LEFT = 1, CENTER = 2, RIGHT = 3, EVEN = 4;

  // ---- What goes down to what is inside ----
  boolean bold, italic, mono, under, strike, small, hidden, pre;
  /** 1: all in capitals. 2: all in small letters. 3: a capital in each word. */
  byte caps;
  /** 1 is the size of the common words of the book. */
  float size = 1;
  byte align;
  /** The first line, in letters of its own size. NaN: nobody asked. */
  float indent = Float.NaN;
  boolean marks = true;

  // ---- What is only of itself ----
  float top = Float.NaN, bottom = Float.NaN, left, right;
  /** Above the line, or below it. */
  byte shift;
  boolean before, after, floats;
  /** 0: as its tag. 1: a block of its own. 2: along with the words. 3: a line of a table. 4: a place in it. */
  byte shows;

  /** The one of something inside of this. */
  Style inner() {
    try {
      Style s = (Style) clone();
      s.top = s.bottom = Float.NaN;
      s.left = s.right = 0;
      s.shift = 0;
      s.before = s.after = s.floats = false;
      s.shows = 0;
      return s;
    } catch (CloneNotSupportedException never) {
      throw new AssertionError();
    }
  }
}
