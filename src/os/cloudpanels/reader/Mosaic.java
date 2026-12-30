package os.cloudpanels.reader;

import android.graphics.*;
import android.os.Process;
import java.util.*;

/**
 * The page on the screen in small squares, each one made at the very size at which it is seen: this is what makes the letters sharp. They
 * come out of the full page in some thousandths of a second each: the ones in sight first, then the ones to where the page is going. While
 * one is not here yet, the plain picture shows in its place, and nobody waits for anything.
 */
final class Mosaic implements Runnable {
  interface Screen {
    /** There is something new to show. Any thread. */
    void fresh();
  }

  static final int SIDE = 256;
  /** How many squares at most: the ones that fill the screen, twice. */
  private static final int MOST = 52;

  private static final class Square {
    final int col, row;
    final Bitmap b;

    Square(int col, int row, Bitmap b) {
      this.col = col;
      this.row = row;
      this.b = b;
    }
  }

  /** The squares of one page at one size. */
  private static final class Sheet {
    final Pages.Leaf leaf;
    /** The page, in points of the screen at that size. */
    final float w, h;
    final int cols, rows;
    final Square[] all;

    Sheet(Pages.Leaf l, float w, float h) {
      leaf = l;
      this.w = w;
      this.h = h;
      cols = (int) Math.ceil(w / SIDE);
      rows = (int) Math.ceil(h / SIDE);
      all = new Square[cols * rows];
    }
  }

  /** A part of a page for somebody else: the balloon that comes closer. */
  private static final class Cut {
    Pages.Leaf leaf;
    RectF part;
    int w;
    Pages.Picture to;
  }

  private final Screen screen;
  private final android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
  // Guarded by this.
  private Sheet now, old, told;
  private final ArrayDeque<Bitmap> free = new ArrayDeque<>();
  private final ArrayDeque<Cut> cuts = new ArrayDeque<>();
  private int made, most = MOST;
  private boolean ended;
  /** What is in sight of the page, in points of the screen from its corner, and to where it goes, in points a second. */
  private int x0, y0, x1, y1;
  private float vx, vy;

  Mosaic(Screen s) {
    screen = s;
  }

  void start() {
    new Thread(this, "mosaico").start();
  }

  synchronized void stop() {
    ended = true;
    notifyAll();
  }

  // ---- From the main thread --------------------------------------------------------------------------------

  /**
   * What is on the screen now: the page is w by h points at this size, and what is seen of it goes from (x0, y0) to (x1, y1). still: the size
   * is not changing, and it is worth making squares of it. Before each drawing.
   */
  synchronized void look(Pages.Leaf leaf, float w, float h, int x0, int y0, int x1, int y1, float vx, float vy, boolean still) {
    if (now != null && now.leaf != leaf) {
      give(now);
      give(old);
      now = old = null;
    }
    if (leaf.plates == null) return;
    boolean same = now != null && Math.abs(now.w - w) < .2f;
    if (!same && still) {
      give(old);
      // The ones of before serve for a while longer, when they have more to show than the plain picture.
      old = now != null && now.w > leaf.pic.getWidth() * 1.02f ? now : null;
      if (old == null) give(now);
      else {
        // Only the ones that are in sight.
        float k = old.w / w;
        for (int i = 0; i < old.all.length; i++) {
          Square q = old.all[i];
          if (q == null || q.col * SIDE < x1 * k && (q.col + 1) * SIDE > x0 * k && q.row * SIDE < y1 * k && (q.row + 1) * SIDE > y0 * k) continue;
          free.add(q.b);
          old.all[i] = null;
        }
      }
      now = new Sheet(leaf, w, h);
      same = true;
    }
    if (!same) return;
    x0 = Math.max(0, x0);
    y0 = Math.max(0, y0);
    x1 = Math.min((int) Math.ceil(w), x1);
    y1 = Math.min((int) Math.ceil(h), y1);
    if (now == told && x0 == this.x0 && y0 == this.y0 && x1 == this.x1 && y1 == this.y1) return;
    told = now;
    this.x0 = x0;
    this.y0 = y0;
    this.x1 = x1;
    this.y1 = y1;
    this.vx = vx;
    this.vy = vy;
    notifyAll();
  }

  /** Nothing of the page is on the screen any more. */
  synchronized void leave() {
    give(now);
    give(old);
    now = old = null;
  }

  private void give(Sheet s) {
    if (s == null) return;
    for (int i = 0; i < s.all.length; i++) {
      if (s.all[i] != null) free.add(s.all[i].b);
      s.all[i] = null;
    }
  }

  /** Whether all that is in sight of this page, at this size, is here: then the plain picture does not have to be painted. */
  synchronized boolean whole(Pages.Leaf leaf, float w) {
    Sheet s = now;
    if (s == null || s.leaf != leaf || Math.abs(s.w - w) >= .2f || x1 <= x0 || y1 <= y0) return false;
    for (int r = y0 / SIDE; r <= (y1 - 1) / SIDE; r++) for (int c = x0 / SIDE; c <= (x1 - 1) / SIDE; c++) if (s.all[r * s.cols + c] == null) return false;
    if (old != null) {
      give(old);
      old = null;
    }
    return true;
  }

  private final Rect from = new Rect();
  private final RectF to = new RectF();

  /** The squares that are here, with the corner of the page at (left, top). exact, stretched: how they are painted at their size, and at another. */
  synchronized void draw(Canvas c, Pages.Leaf leaf, float left, float top, float w, Paint exact, Paint stretched) {
    if (old != null && old.leaf == leaf) put(c, old, left, top, w / old.w, stretched);
    if (now == null || now.leaf != leaf) return;
    boolean same = Math.abs(now.w - w) < .2f;
    // From far, the plain picture has as much as these ones, stretched.
    if (same || now.w > leaf.pic.getWidth() * 1.02f) put(c, now, left, top, same ? 1 : w / now.w, same ? exact : stretched);
  }

  private void put(Canvas c, Sheet s, float left, float top, float k, Paint p) {
    float step = SIDE * k;
    int wide = c.getWidth(), high = c.getHeight();
    for (Square q : s.all) {
      if (q == null) continue;
      float x = left + q.col * step, y = top + q.row * step;
      if (x >= wide || y >= high || x + step <= 0 || y + step <= 0) continue;
      int w = Math.min(SIDE, Math.round(s.w) - q.col * SIDE), h = Math.min(SIDE, Math.round(s.h) - q.row * SIDE);
      if (w <= 0 || h <= 0) continue;
      if (k == 1 && w == SIDE && h == SIDE) c.drawBitmap(q.b, x, y, p);
      else {
        from.set(0, 0, w, h);
        to.set(x, y, x + w * k, y + h * k);
        c.drawBitmap(q.b, from, to, p);
      }
    }
  }

  /** A part of the page (in parts of one) by its full size, so many points wide. It is told on the main thread. */
  synchronized void cut(Pages.Leaf leaf, RectF part, int w, Pages.Picture to) {
    Cut c = new Cut();
    c.leaf = leaf;
    c.part = part;
    c.w = Math.max(16, Math.min(w, 2000));
    c.to = to;
    cuts.add(c);
    notifyAll();
  }

  // ---- The thread ------------------------------------------------------------------------------------------

  public void run() {
    // After who draws, and before who opens the pages that come next.
    Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + 2 * Process.THREAD_PRIORITY_LESS_FAVORABLE);
    while (true) {
      Cut cut = null;
      Sheet s;
      int at = -1;
      Bitmap b = null;
      synchronized (this) {
        while (!ended && (cut = cuts.poll()) == null) {
          at = next();
          if (at >= 0 && (b = empty()) != null) break;
          try {
            wait();
          } catch (InterruptedException e) {
            ended = true;
          }
        }
        if (ended) break;
        s = now;
      }
      if (cut != null) {
        make(cut);
        continue;
      }
      boolean ok = part(s.leaf, b, SIDE, SIDE, at % s.cols * SIDE, at / s.cols * SIDE, s.w, s.h);
      synchronized (this) {
        if (ok && s == now && s.all[at] == null) s.all[at] = new Square(at % s.cols, at / s.cols, b);
        else free.add(b);
        if (!ok && s == now) {
          // The full page went away: the next time that it is looked at, everything begins again.
          give(now);
          now = null;
        }
      }
      if (ok) screen.fresh();
    }
    synchronized (this) {
      now = old = null;
      free.clear();
      cuts.clear();
    }
  }

  /** How far the one that next() found is from what is in sight. */
  private float away;

  /** How far a square is from what is in sight; half of it, when the page is going that way. */
  private float far(int col, int row) {
    float dx = Math.max(0, Math.max(x0 - (col + 1) * SIDE, col * SIDE - x1)), dy = Math.max(0, Math.max(y0 - (row + 1) * SIDE, row * SIDE - y1));
    if (dx > 0 && Math.abs(vx) > 60 && vx > 0 == col * SIDE >= x1) dx *= .5f;
    if (dy > 0 && Math.abs(vy) > 60 && vy > 0 == row * SIDE >= y1) dy *= .5f;
    return Math.max(dx, dy);
  }

  /** The square that is missed the most: in sight, from the middle to the edges; and then around it. -1: none. */
  private int next() {
    Sheet s = now;
    if (s == null || s.leaf.plates == null || x1 <= x0 || y1 <= y0) return -1;
    int best = -1;
    float least = 0;
    // As far as it goes in a third of a second, and always a little.
    int left = x0 - 70 - (int) Math.max(0, Math.min(900, -vx * .33f)), right = x1 + 70 + (int) Math.max(0, Math.min(900, vx * .33f));
    int top = y0 - 70 - (int) Math.max(0, Math.min(1100, -vy * .33f)), bottom = y1 + 70 + (int) Math.max(0, Math.min(1100, vy * .33f));
    float mx = (x0 + x1) / 2f, my = (y0 + y1) / 2f;
    for (int r = Math.max(0, top / SIDE); r < s.rows && r * SIDE < bottom; r++)
      for (int c = Math.max(0, left / SIDE); c < s.cols && c * SIDE < right; c++) {
        if (s.all[r * s.cols + c] != null) continue;
        float d = far(c, r), n = d > 0 ? 10000 + d : (float) Math.hypot((c + .5f) * SIDE - mx, (r + .5f) * SIDE - my);
        if (best >= 0 && n >= least) continue;
        best = r * s.cols + c;
        least = n;
        away = d;
      }
    return best;
  }

  /** Where the next one is made. Null: there is no more room, and what there is serves better as it is. */
  private Bitmap empty() {
    Bitmap b = free.poll();
    if (b != null) return b;
    if (made < most)
      try {
        b = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.RGB_565);
        made++;
        return b;
      } catch (OutOfMemoryError e) {
        most = made;
      }
    // The farthest one gives its place; but never one that is on the screen.
    int far = -1;
    float d = away;
    for (int i = 0; i < now.all.length; i++) {
      if (now.all[i] == null) continue;
      float n = far(i % now.cols, i / now.cols);
      if (n > 0 && n > d) {
        far = i;
        d = n;
      }
    }
    if (far < 0) return null;
    b = now.all[far].b;
    now.all[far] = null;
    return b;
  }

  private void make(Cut c) {
    float w = c.w / c.part.width(), h = w * c.leaf.pic.getHeight() / c.leaf.pic.getWidth(), high = h * c.part.height();
    float k = Math.min(1, Math.min(2040 / high, (float) Math.sqrt(3000000 / (c.w * high))));
    Bitmap b = null;
    try {
      b = Bitmap.createBitmap(Math.max(1, Math.round(c.w * k)), Math.max(1, Math.round(high * k)), Bitmap.Config.RGB_565);
      if (!part(c.leaf, b, b.getWidth(), b.getHeight(), Math.round(c.part.left * w * k), Math.round(c.part.top * h * k), w * k, h * k)) b = null;
    } catch (OutOfMemoryError e) {
      b = null; // The one that there is will do.
    }
    Bitmap out = b;
    main.post(() -> c.to.show(out));
  }

  /** What is seen from (x, y) of a page that takes w by h points of the screen: of one page or, side by side, of two. */
  private static boolean part(Pages.Leaf leaf, Bitmap to, int wide, int high, int x, int y, double w, double h) {
    Plate[] l = leaf.plates;
    if (l == null) return false;
    if (l.length == 1) return l[0].part(to, 0, 0, wide, high, x * l[0].pw / w, y * l[0].ph / h, l[0].pw / w, l[0].ph / h, true);
    double fold = leaf.fold * w;
    int cut = (int) Math.max(0, Math.min(wide, Math.round(fold) - x));
    boolean ok = true;
    if (cut > 0) ok = l[0].part(to, 0, 0, cut, high, x * l[0].pw / fold, y * l[0].ph / h, l[0].pw / fold, l[0].ph / h, true);
    if (cut < wide) ok &= l[1].part(to, cut, 0, wide - cut, high, (x + cut - fold) * l[1].pw / (w - fold), y * l[1].ph / h, l[1].pw / (w - fold), l[1].ph / h, true);
    return ok;
  }
}
