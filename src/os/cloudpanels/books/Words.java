package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** The pages of a book that is made of words: they are as large as he wants. */
final class Words extends Maker {
  private final Context c;
  final Volume v;
  final Where where;
  private Pen pen;
  private volatile Setter setter;
  private Syllables syllables;
  private final Setter.Shape shape = new Setter.Shape();
  /** The pieces that are ready: the one of now, and the ones beside it. */
  private final LinkedHashMap<Integer, Pages> had = new LinkedHashMap<Integer, Pages>(8, .75f, true) {
    protected boolean removeEldestEntry(Map.Entry<Integer, Pages> e) {
      return size() > 4;
    }
  };
  private int gap;
  /** Where he painted. Null: who counts the pages does not need to know. */
  Marks marks;

  Words(Context c, Volume v, Where where) {
    this.c = c;
    this.v = v;
    this.where = where;
  }

  int columns() {
    return look.two && width > height && width > 760 * density ? 2 : 1;
  }

  void shape(Look look, int width, int height, float density) {
    super.shape(look, width, height, density);
    had.clear();
    pen = new Pen(c, v, look);
    fill(shape);
    setter = null;
  }

  /** Where the words go, for whoever puts them on pages. */
  void fill(Setter.Shape s) {
    int in = width - 2 * side();
    gap = Math.round(side() * 1.15f);
    s.width = columns() == 2 ? (in - gap) / 2f : in;
    s.height = height - above() - below();
    s.size = look.size(density);
    s.spacing = Look.SPACES[look.space];
    s.even = look.even;
    s.cuts = look.cuts;
  }

  /** The syllables of the language of this book. Known only after a piece of it was opened. */
  static Syllables syllables(Context c, Volume v) {
    return Syllables.of(v.language, name -> {
      try {
        return c.getAssets().open("livros/silabas-" + name + ".txt");
      } catch (java.io.IOException e) {
        return null;
      }
    });
  }

  private volatile boolean stop;

  void hurry() {
    stop = true;
    Setter s = setter;
    if (s != null) s.stop = true;
  }

  void ready() {
    stop = false;
  }

  Pages lay(int part) throws Exception {
    Pages g = had.get(part);
    if (g != null) return g;
    Part p = v.part(part);
    where.saw(part, p);
    if (marks != null) marks.settle(part, p);
    if (syllables == null && look.cuts) syllables = syllables(c, v);
    shape.syllables = syllables;
    Setter s = setter = new Setter(shape, pen);
    if (stop) s.stop = true;
    g = s.set(p);
    setter = null;
    if (g == null) throw new InterruptedException();
    had.put(part, g);
    return g;
  }

  private Leaf leaf(int part, Pages g, int page) {
    int n = columns();
    page -= page % n;
    return new Leaf(part, page, g.start(page), page + n >= g.pages ? g.part.length : g.start(page + n), g);
  }

  Leaf at(int part, int letter) throws Exception {
    part = Math.max(0, Math.min(v.parts() - 1, part));
    Pages g = lay(part);
    if (g.pages == 0 || g.lines == 0) {
      // There is nothing in this one: the next that has something, or the one before.
      Leaf near = after(part);
      return near != null ? near : earlier(part);
    }
    return leaf(part, g, g.page(Math.min(letter, Math.max(0, g.part.length - 1))));
  }

  Leaf page(int part, int n) throws Exception {
    Pages g = lay(part);
    if (g.lines == 0) return at(part, 0);
    return leaf(part, g, Math.max(0, Math.min(g.pages - 1, n)));
  }

  private Leaf after(int part) throws Exception {
    for (int i = part + 1; i < v.parts(); i++) {
      Pages g = lay(i);
      if (g.lines > 0) return leaf(i, g, 0);
    }
    return null;
  }

  private Leaf earlier(int part) throws Exception {
    for (int i = part - 1; i >= 0; i--) {
      Pages g = lay(i);
      if (g.lines > 0) return leaf(i, g, g.pages - 1);
    }
    return null;
  }

  Leaf beside(Leaf l, int way) throws Exception {
    int to = l.page + way * columns();
    Pages g = lay(l.part);
    if (to >= 0 && to < g.pages) return leaf(l.part, g, to);
    return way > 0 ? after(l.part) : earlier(l.part);
  }

  void inside(Leaf l, Canvas c) {
    pen.on = c;
    pen.dy = above();
    for (int i = 0; i < columns() && l.page + i < l.g.pages; i++) {
      pen.dx = left(i);
      if (marks != null) {
        int a = l.g.start(l.page + i), b = l.g.end(l.page + i);
        for (Marks.Glow g : marks.glows(l.part, a, b)) pen.glow(l.g.boxes(l.page + i, g.from, g.to, pen), g.color, !g.note.isEmpty() && g.to <= b);
      }
      l.g.draw(l.page + i, pen, pen);
    }
  }

  /** Where column i begins. */
  float left(int i) {
    return side() + i * (shape.width + gap);
  }

  float wide() {
    return shape.width;
  }
}
