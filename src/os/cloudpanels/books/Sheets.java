package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.*;

/** The pages of a PDF as they are: without their margins, and in pieces when a whole one would be too small to read. */
final class Sheets extends Maker {
  final Pdf pdf;
  /** What matters of each page: left, top, right and bottom, in parts of it. */
  private final Map<Integer, RectF> cuts = new HashMap<>();
  private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);

  Sheets(Pdf pdf) {
    this.pdf = pdf;
  }

  void shape(Look look, int width, int height, float density) {
    super.shape(look, width, height, density);
    int back = Look.PAPERS[look.paper][0];
    if (look.dark()) {
      // The white goes dark and the letters light: what is of a colour keeps something of it.
      float r = Color.red(back) / 255f, g = Color.green(back) / 255f, b = Color.blue(back) / 255f, top = .84f;
      paint.setColorFilter(new ColorMatrixColorFilter(new float[] {-(top - r), 0, 0, 0, 255 * top, 0, -(top - g), 0, 0, 255 * top, 0, 0, -(top - b), 0, 255 * top, 0, 0, 0, 1, 0}));
    } else paint.setColorFilter(new LightingColorFilter(0xff000000 | back, 0));
  }

  int side() {
    return Math.round(18 * density);
  }

  private RectF cut(int page) throws IOException {
    RectF r = cuts.get(page);
    if (r == null) cuts.put(page, r = edges(pdf.small(page, 170)));
    return r;
  }

  /** Where the ink begins and ends, with a little room around it. */
  private static RectF edges(Bitmap b) {
    int w = b.getWidth(), h = b.getHeight();
    int[] p = new int[w * h];
    b.getPixels(p, 0, w, 0, 0, w, h);
    int left = w, right = -1, top = h, low = -1;
    for (int y = 1; y < h - 1; y++) {
      int n = 0, a = w, z = -1;
      for (int x = 1; x < w - 1; x++) {
        int c = p[y * w + x];
        if (Color.red(c) + Color.green(c) + Color.blue(c) > 690) continue;
        n++;
        a = Math.min(a, x);
        z = x;
      }
      if (n < 2) continue; // A speck of dust of who scanned it.
      top = Math.min(top, y);
      low = y;
      left = Math.min(left, a);
      right = Math.max(right, z);
    }
    if (right < 0) return new RectF(0, 0, 1, 1);
    float x = .012f, y = .01f;
    RectF r = new RectF(Math.max(0, left / (float) w - x), Math.max(0, top / (float) h - y), Math.min(1, (right + 1) / (float) w + x), Math.min(1, (low + 1) / (float) h + y));
    // Of a page with only a line or two, the rest of it stays: they would be enormous.
    if (r.width() < .62f) {
      float m = Math.max(.31f, Math.min(.69f, r.centerX()));
      r.left = Math.min(r.left, m - .31f);
      r.right = Math.max(r.right, m + .31f);
    }
    if (r.height() < .5f) {
      r.top = Math.min(r.top, .06f);
      r.bottom = Math.max(r.bottom, Math.min(1, r.top + .6f));
    }
    return r;
  }

  /** How large the page is drawn, and into how many pieces it is cut. */
  private final class Plan {
    float w, h;
    RectF cut;
    int pieces = 1;
    float step;

    Plan(int page) throws IOException {
      int[] s = pdf.size(page);
      cut = cut(page);
      float wide = width - 2 * side(), high = height - above() - below(), shape = s[1] / (float) s[0];
      w = wide / cut.width();
      h = w * shape;
      float all = h * cut.height();
      if (all > high) {
        // A little narrower, and it fits whole: then it is whole.
        float k = high / all;
        if (k > .8f || width < height && k > .66f) {
          w *= k;
          h *= k;
        } else {
          step = high - 26 * density;
          pieces = (int) Math.ceil((all - 26 * density) / step - .04f);
          step = pieces > 1 ? (all - high) / (pieces - 1) : 0;
        }
      }
    }
  }

  private Leaf leaf(int page, int piece, int pieces) {
    piece = Math.max(0, Math.min(pieces - 1, piece));
    return new Leaf(page, piece, 1000 * piece / pieces, 1000 * (piece + 1) / pieces, null);
  }

  Leaf at(int part, int letter) throws IOException {
    int page = Math.max(0, Math.min(pdf.pages - 1, part)), n = new Plan(page).pieces;
    return leaf(page, (int) (letter * n / 1000f + .02f), n);
  }

  Leaf page(int part, int n) throws IOException {
    return at(part, 0);
  }

  Leaf beside(Leaf l, int way) throws IOException {
    int n = new Plan(l.part).pieces, to = l.page + way;
    if (to >= 0 && to < n) return leaf(l.part, to, n);
    int page = l.part + way;
    if (page < 0 || page >= pdf.pages) return null;
    n = new Plan(page).pieces;
    return leaf(page, way > 0 ? 0 : n - 1, n);
  }

  void inside(Leaf l, Canvas c) throws IOException {
    Plan p = new Plan(l.part);
    float cw = p.w * p.cut.width(), ch = p.h * p.cut.height(), high = height - above() - below();
    int w = Math.round(Math.min(cw, width)), h = Math.round(Math.min(ch, p.pieces > 1 ? high : ch));
    int x = Math.round(p.w * p.cut.left), y = Math.round(p.h * p.cut.top + l.page * p.step);
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    pdf.draw(l.part, b, -x, -y, Math.round(p.w), Math.round(p.h));
    c.drawBitmap(b, (width - w) / 2f, above() + (p.pieces > 1 ? 0 : Math.max(0, (high - h) / 2)), paint);
    b.recycle();
  }

  /** The same file, for who asks for its chapters and for what it says of itself. */
  static final class Album extends Volume {
    private final Pdf pdf;

    Album(Pdf p) {
      pdf = p;
      String[] s = p.says();
      title = s[0];
      author = s[1];
      for (Lines.Mark m : p.marks()) chapters.add(new Chapter(m.name, m.deep, m.page, null));
    }

    int parts() {
      return pdf.pages;
    }

    int weight(int part) {
      return 1;
    }

    char[] page(int part) {
      return new char[0];
    }

    byte[] picture(String name) throws IOException {
      return name.startsWith("pagina:") ? pdf.photo(Integer.parseInt(name.substring(7)), 1500) : null;
    }

    byte[] cover() throws IOException {
      return pdf.photo(0, 330);
    }

    Spot find(String where, int part) {
      return null;
    }

    public Css sheets(List<String> names, String own) {
      return new Css();
    }

    public String whole(String name) {
      return name;
    }

    void close() {
      pdf.close();
    }
  }

  /** The first page, for the shelf. */
  static byte[] cover(Context c, File f, int wide) throws IOException {
    Pdf p = new Pdf(c, f);
    try {
      return p.photo(0, wide);
    } finally {
      p.close();
    }
  }
}
