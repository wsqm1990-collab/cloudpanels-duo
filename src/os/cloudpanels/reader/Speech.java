package os.cloudpanels.reader;

import android.graphics.Bitmap;
import android.graphics.RectF;
import java.util.*;

/**
 * The balloons and captions of a page, found on the tablet, without internet: letters are small marks
 * of about the same height, side by side in rows; rows close together make a block; and a block sits
 * on plain paper, unlike the shading and the windows of a drawing. Light letters on dark balloons are
 * found the same way. It is how CloudPanels does it, made lighter for this tablet.
 */
final class Speech {
  /** In parts of the page: the balloon, and the lettering in it. */
  final RectF at = new RectF(), text = new RectF();
  /** The height of its letters, in parts of the height of the page, and how many there are. */
  float letter;
  int letters;
  /** Already cut out of the page, when there was time for it. */
  volatile Balloon cut;

  /** Not on the main thread. */
  static List<Speech> find(Bitmap page) {
    float k = Math.min(1, 1180f / Math.max(page.getWidth(), page.getHeight()));
    int w = Math.max(1, Math.round(page.getWidth() * k)), h = Math.max(1, Math.round(page.getHeight() * k));
    Bitmap s = k < 1 ? Bitmap.createScaledBitmap(page, w, h, true) : page;
    byte[] luma = new byte[w * h];
    int[] line = new int[w];
    for (int y = 0; y < h; y++) {
      s.getPixels(line, 0, w, 0, y, w, 1);
      for (int x = 0; x < w; x++) {
        int c = line[x];
        luma[y * w + x] = (byte) ((54 * (c >> 16 & 255) + 183 * (c >> 8 & 255) + 19 * (c & 255)) >> 8);
      }
    }
    if (s != page) s.recycle();
    return find(luma, w, h);
  }

  static List<Speech> find(byte[] luma, int w, int h) {
    return w < 32 || h < 32 ? new ArrayList<Speech>() : new Finder(luma, w, h).all();
  }

  /** In the order they are read: panel by panel, and row by row inside each. */
  static List<Speech> ordered(List<Speech> all, List<RectF> panels, boolean rtl) {
    List<Speech> left = new ArrayList<>(all), out = new ArrayList<>();
    for (RectF p : panels) {
      List<Speech> in = new ArrayList<>();
      for (Iterator<Speech> i = left.iterator(); i.hasNext(); ) {
        Speech s = i.next();
        if (!p.contains(s.text.centerX(), s.text.centerY())) continue;
        in.add(s);
        i.remove();
      }
      rows(in, rtl);
      out.addAll(in);
    }
    if (left.isEmpty()) return out;
    // Out of every panel: where they would be by their height on the page.
    rows(left, rtl);
    if (out.isEmpty()) return left;
    for (Speech s : left) {
      int at = out.size();
      for (int i = 0; i < out.size(); i++)
        if (out.get(i).text.centerY() > s.text.centerY()) {
          at = i;
          break;
        }
      out.add(at, s);
    }
    return out;
  }

  private static void rows(List<Speech> l, boolean rtl) {
    Collections.sort(l, (a, b) -> Float.compare(a.at.top, b.at.top));
    List<Speech> out = new ArrayList<>();
    while (!l.isEmpty()) {
      Speech first = l.get(0);
      List<Speech> row = new ArrayList<>();
      for (Iterator<Speech> i = l.iterator(); i.hasNext(); ) {
        Speech s = i.next();
        float shared = Math.min(first.at.bottom, s.at.bottom) - Math.max(first.at.top, s.at.top);
        if (s != first && shared < .5f * Math.min(first.at.height(), s.at.height())) continue;
        row.add(s);
        i.remove();
      }
      Collections.sort(row, (a, b) -> rtl ? Float.compare(b.at.centerX(), a.at.centerX()) : Float.compare(a.at.centerX(), b.at.centerX()));
      out.addAll(row);
    }
    l.addAll(out);
  }

  // ---- Finding them --------------------------------------------------------------------------------

  private static final class Mark {
    int x0, y0, x1, y1, count;
  }

  private static class Line {
    int x0 = 1 << 30, y0 = 1 << 30, x1 = -1, y1 = -1, bars, pieces, wide;
    float h;
    final List<int[]> spans = new ArrayList<>();
    final Heights heights = new Heights();
  }

  private static final class Block extends Line {
    int bx0, by0, bx1, by1, lines, letters, sides, closed;
    float px, even;
    boolean light;
    final List<Line> rows = new ArrayList<>();

    float area() {
      return (bx1 - bx0 + 1f) * (by1 - by0 + 1f);
    }

    /** Even paper on every side: a balloon or a box, for sure. */
    boolean clear() {
      return sides >= 4 && even <= 16;
    }
  }

  private static final class Heights {
    int[] v = new int[16];
    int n;

    void add(int h) {
      if (n == v.length) v = Arrays.copyOf(v, n * 2);
      v[n++] = h;
    }

    float at(float share) {
      if (n == 0) return 0;
      int[] s = Arrays.copyOf(v, n);
      Arrays.sort(s);
      return s[Math.min(n - 1, (int) (n * share))];
    }
  }

  private static final class Finder {
    final byte[] luma;
    final int w, h;
    /** 1: dark ink, 2: light ink. */
    final byte[] ink;
    int[] parent;
    byte of;

    Finder(byte[] luma, int w, int h) {
      this.luma = luma;
      this.w = w;
      this.h = h;
      ink = new byte[w * h];
    }

    /** What is much darker, or lighter, than what is around it. */
    void separate() {
      int r = Math.max(6, Math.round(Math.min(w, h) * .012f));
      int[] col = new int[w];
      for (int y = 0; y < Math.min(h, r); y++) for (int x = 0, i = y * w; x < w; x++, i++) col[x] += luma[i] & 255;
      for (int y = 0; y < h; y++) {
        if (y + r < h) for (int x = 0, i = (y + r) * w; x < w; x++, i++) col[x] += luma[i] & 255;
        if (y - r - 1 >= 0) for (int x = 0, i = (y - r - 1) * w; x < w; x++, i++) col[x] -= luma[i] & 255;
        int rows = Math.min(h, y + r + 1) - Math.max(0, y - r), sum = 0;
        for (int x = 0; x < Math.min(w, r); x++) sum += col[x];
        for (int x = 0, i = y * w; x < w; x++, i++) {
          if (x + r < w) sum += col[x + r];
          if (x - r - 1 >= 0) sum -= col[x - r - 1];
          int v = luma[i] & 255, room = (Math.min(w, x + r + 1) - Math.max(0, x - r)) * rows;
          if (v < 150 && (v + 28) * room < sum) ink[i] = 1;
          else if (v > 130 && (v - 28) * room > sum) ink[i] = 2;
        }
      }
    }

    int root(int l) {
      while (parent[l] != l) {
        parent[l] = parent[parent[l]];
        l = parent[l];
      }
      return l;
    }

    void join(int a, int b) {
      a = root(a);
      b = root(b);
      if (a < b) parent[b] = a;
      else parent[a] = b;
    }

    /** The marks of one ink that could be letters. */
    List<Mark> marks(int[] labels) {
      parent = new int[8192];
      int next = 1;
      for (int y = 0; y < h; y++) {
        for (int x = 0, i = y * w; x < w; x++, i++) {
          if (ink[i] != of) {
            labels[i] = 0;
            continue;
          }
          int l = x > 0 ? labels[i - 1] : 0;
          if (y > 0) {
            int up = i - w;
            for (int j = x > 0 ? -1 : 0; j <= (x < w - 1 ? 1 : 0); j++) {
              int o = labels[up + j];
              if (o == 0 || o == l) continue;
              if (l == 0) l = o;
              else join(l, o);
            }
          }
          if (l == 0) {
            if (next == parent.length) parent = Arrays.copyOf(parent, next * 2);
            parent[next] = next;
            l = next++;
          }
          labels[i] = l;
        }
      }
      int[] number = new int[next];
      int n = 0;
      for (int l = 1; l < next; l++) {
        int r = root(l);
        number[l] = r == l ? n++ : number[r];
      }
      int[] x0 = new int[n], y0 = new int[n], x1 = new int[n], y1 = new int[n], count = new int[n];
      Arrays.fill(x0, w);
      Arrays.fill(y0, -1);
      for (int y = 0; y < h; y++)
        for (int x = 0, i = y * w; x < w; x++, i++) {
          if (labels[i] == 0) continue;
          int m = number[labels[i]];
          labels[i] = m + 1;
          if (y0[m] < 0) y0[m] = y;
          y1[m] = y;
          if (x < x0[m]) x0[m] = x;
          if (x > x1[m]) x1[m] = x;
          count[m]++;
        }
      // Sizes as a part of the page; a strip or a spread counts as the single page it is part of.
      float scale = Math.min(w * 1.55f, Math.max(h, w * .78f)), least = Math.max(5, scale * .0035f), most = scale * .045f;
      List<Mark> out = new ArrayList<>();
      for (int m = 0; m < n; m++) {
        int mw = x1[m] - x0[m] + 1, mh = y1[m] - y0[m] + 1;
        float fill = count[m] / (float) (mw * mh);
        if (mh < least || mh > most || mw < Math.max(1, mh * .1f) || fill < .1f || fill > .82f && mw >= mh * .35f) continue;
        if (x0[m] == 0 || y0[m] == 0 || x1[m] == w - 1 || y1[m] == h - 1) continue;
        // Letters that touch make a whole word: wide, but as inky as letters are.
        if (mw > mh * 3.2f && (mw > mh * 9 || fill < .3f || fill > .75f)) continue;
        if (fill < .42f && mw > mh * .4f && slanted(labels, m + 1, x0[m], y0[m], x1[m], y1[m], count[m])) continue;
        Mark k = new Mark();
        k.x0 = x0[m];
        k.y0 = y0[m];
        k.x1 = x1[m];
        k.y1 = y1[m];
        k.count = count[m];
        out.add(k);
      }
      return out;
    }

    /** A long thin slanted stroke: rain or shading, not a letter. */
    boolean slanted(int[] labels, int l, int x0, int y0, int x1, int y1, int n) {
      double sx = 0, sy = 0, xx = 0, yy = 0, xy = 0;
      for (int y = y0; y <= y1; y++)
        for (int x = x0, i = y * w + x0; x <= x1; x++, i++) {
          if (labels[i] != l) continue;
          int dx = x - x0, dy = y - y0;
          sx += dx;
          sy += dy;
          xx += dx * dx;
          yy += dy * dy;
          xy += dx * dy;
        }
      double mx = sx / n, my = sy / n, a = xx / n - mx * mx, b = yy / n - my * my, c = xy / n - mx * my;
      double root = Math.sqrt((a - b) * (a - b) / 4 + c * c), major = (a + b) / 2 + root, minor = Math.max(1e-6, (a + b) / 2 - root);
      double angle = Math.toDegrees(Math.abs(Math.atan2(2 * c, a - b) / 2));
      return major / minor > 12 && angle > 20 && angle < 70;
    }

    List<Speech> all() {
      separate();
      int[] labels = new int[w * h];
      List<Block> found = new ArrayList<>();
      for (of = 1; of <= 2; of++) blocks(marks(labels), found);
      labels = null;
      parent = null;
      Collections.sort(found, (a, b) -> b.letters - a.letters);
      List<Block> kept = new ArrayList<>();
      for (Block b : found) {
        Block same = null;
        for (Block o : kept) if (together(o, b)) same = o;
        if (same != null) {
          merge(same, b);
          continue;
        }
        boolean twice = false;
        for (Block o : kept) twice |= overlap(b, o) > .4f * Math.min(b.area(), o.area());
        if (!twice) kept.add(b);
      }
      for (boolean again = true; again; ) {
        again = false;
        for (int i = 0; i < kept.size() && !again; i++)
          for (int j = i + 1; j < kept.size() && !again; j++)
            if (together(kept.get(i), kept.get(j))) {
              merge(kept.get(i), kept.get(j));
              kept.remove(j);
              again = true;
            }
      }
      // Lit windows stand in rows and columns.
      for (Iterator<Block> i = kept.iterator(); i.hasNext(); ) {
        Block b = i.next();
        if (b.light && !b.clear() && gridded(b)) i.remove();
      }
      // Credits, signatures and signs in the drawing are far smaller than the lettering.
      List<Float> sizes = new ArrayList<>();
      for (Block b : kept) for (int i = Math.min(40, b.letters); i > 0; i--) sizes.add(b.px);
      Collections.sort(sizes);
      float usual = sizes.isEmpty() ? 0 : sizes.get(sizes.size() / 2);
      List<Speech> out = new ArrayList<>();
      for (Block b : kept) {
        if (b.px < usual * .5f || b.px > usual * 2.4f) continue;
        if (b.light && !b.clear() && b.pieces - b.wide < 5 && b.px < usual * 1.2f) continue;
        Speech s = new Speech();
        s.at.set(b.bx0 / (float) w, b.by0 / (float) h, (b.bx1 + 1) / (float) w, (b.by1 + 1) / (float) h);
        s.text.set(b.x0 / (float) w, b.y0 / (float) h, (b.x1 + 1) / (float) w, (b.y1 + 1) / (float) h);
        s.letter = b.px / h;
        s.letters = b.letters;
        out.add(s);
        if (out.size() == 60) break;
      }
      return out;
    }

    /** An outline between two pieces: two balloons, not one. */
    boolean wall(Block a, Block b) {
      byte m = (byte) (a.light ? 2 : 1);
      if (Math.max(a.x0, b.x0) > Math.min(a.x1, b.x1)) {
        Block l = a.x1 < b.x0 ? a : b, r = l == a ? b : a;
        int top = Math.min(Math.max(a.y0, b.y0), Math.min(a.y1, b.y1)), low = Math.max(Math.max(a.y0, b.y0), Math.min(a.y1, b.y1));
        for (int x = l.x1 + 1; x < r.x0; x++) if (inky(x, top, low, true, m) > .6f) return true;
      }
      if (Math.max(a.y0, b.y0) > Math.min(a.y1, b.y1)) {
        Block u = a.y1 < b.y0 ? a : b, d = u == a ? b : a;
        int from = Math.min(Math.max(a.x0, b.x0), Math.min(a.x1, b.x1)), to = Math.max(Math.max(a.x0, b.x0), Math.min(a.x1, b.x1));
        for (int y = u.y1 + 1; y < d.y0; y++) if (inky(y, from, to, false, m) > .6f) return true;
      }
      return false;
    }

    float inky(int fixed, int from, int to, boolean upright, byte m) {
      int n = 0;
      for (int t = from; t <= to; t++) if (ink[upright ? t * w + fixed : fixed * w + t] == m) n++;
      return n / (float) Math.max(1, to - from + 1);
    }

    boolean together(Block a, Block b) {
      if (a.light != b.light) return false;
      float ratio = a.px / b.px;
      if (ratio < .74f || ratio > 1.35f) return false;
      float l = Math.max(a.px, b.px);
      int gx = Math.max(a.x0, b.x0) - Math.min(a.x1, b.x1), gy = Math.max(a.y0, b.y0) - Math.min(a.y1, b.y1);
      boolean near = gx <= l * 1.3f && gy <= l * 1.3f || overlap(a, b) > .2f * Math.min(a.area(), b.area()) && gx <= l * 3 && gy <= l * 2;
      return near && !wall(a, b);
    }

    static float overlap(Block a, Block b) {
      return Math.max(0f, Math.min(a.bx1, b.bx1) - Math.max(a.bx0, b.bx0) + 1) * Math.max(0f, Math.min(a.by1, b.by1) - Math.max(a.by0, b.by0) + 1);
    }

    static void merge(Block a, Block b) {
      a.px = (a.px * a.letters + b.px * b.letters) / (a.letters + b.letters);
      a.letters += b.letters;
      a.pieces += b.pieces;
      a.wide += b.wide;
      a.bars += b.bars;
      a.x0 = Math.min(a.x0, b.x0);
      a.y0 = Math.min(a.y0, b.y0);
      a.x1 = Math.max(a.x1, b.x1);
      a.y1 = Math.max(a.y1, b.y1);
      a.bx0 = Math.min(a.bx0, b.bx0);
      a.by0 = Math.min(a.by0, b.by0);
      a.bx1 = Math.max(a.bx1, b.bx1);
      a.by1 = Math.max(a.by1, b.by1);
      a.rows.addAll(b.rows);
    }

    static boolean gridded(Block b) {
      List<Line> rows = new ArrayList<>(b.rows);
      Collections.sort(rows, (x, y) -> x.y0 - y.y0);
      int same = 0, all = 0;
      for (int i = 1; i < rows.size(); i++)
        for (int[] s : rows.get(i).spans) {
          all++;
          for (int[] o : rows.get(i - 1).spans)
            if (Math.abs(o[0] - s[0]) <= 2 && Math.abs(o[1] - s[1]) <= 2) {
              same++;
              break;
            }
        }
      return all >= 4 && same >= all * .6f;
    }

    /** Between two marks side by side there is no upright of ink. */
    boolean open(Mark a, Mark b) {
      Mark l = a.x1 < b.x0 ? a : b, r = l == a ? b : a;
      int top = Math.max(a.y0, b.y0), low = Math.min(a.y1, b.y1);
      for (int x = l.x1 + 1; x < r.x0; x++) if (inky(x, top, low, true, of) > .6f) return false;
      return true;
    }

    void blocks(List<Mark> marks, List<Block> out) {
      int n = marks.size();
      if (n < 3) return;
      Collections.sort(marks, (a, b) -> a.y0 + a.y1 - b.y0 - b.y1);
      parent = new int[n];
      for (int i = 0; i < n; i++) parent[i] = i;
      for (int i = 0; i < n; i++) {
        Mark a = marks.get(i);
        int ha = a.y1 - a.y0 + 1, ca = a.y0 + a.y1;
        for (int j = i + 1; j < n; j++) {
          Mark b = marks.get(j);
          int hb = b.y1 - b.y0 + 1;
          if (b.y0 + b.y1 - ca > Math.max(ha, hb)) break;
          if (ha < hb * .55f || ha > hb * 1.8f) continue;
          int low = Math.min(ha, hb), gap = Math.max(a.x0, b.x0) - Math.min(a.x1, b.x1) - 1;
          if (gap > low * 1.7f || Math.min(a.y1, b.y1) - Math.max(a.y0, b.y0) + 1 < low * .55f) continue;
          if (gap > low * 1.15f && !open(a, b)) continue;
          join(i, j);
        }
      }
      Map<Integer, Line> by = new HashMap<>();
      for (int i = 0; i < n; i++) {
        Mark m = marks.get(i);
        int r = root(i), mh = m.y1 - m.y0 + 1, mw = m.x1 - m.x0 + 1;
        Line l = by.get(r);
        if (l == null) by.put(r, l = new Line());
        l.spans.add(new int[] {m.x0, m.x1});
        l.x0 = Math.min(l.x0, m.x0);
        l.y0 = Math.min(l.y0, m.y0);
        l.x1 = Math.max(l.x1, m.x1);
        l.y1 = Math.max(l.y1, m.y1);
        for (int c = mw > mh * 1.6f ? Math.max(2, Math.round(mw / (mh * .8f))) : 1; c > 0; c--) l.heights.add(mh);
        l.pieces++;
        if (mw > mh * 1.6f) l.wide++;
        if (mw < mh * .3f) l.bars++;
      }
      List<Line> lines = new ArrayList<>();
      for (Line l : by.values()) {
        l.h = l.heights.at(.5f);
        if (l.pieces >= 2 && l.x1 - l.x0 + 1 >= l.h * 1.2f) lines.add(l);
      }
      Collections.sort(lines, (a, b) -> a.y0 != b.y0 ? a.y0 - b.y0 : a.x0 - b.x0);
      n = lines.size();
      parent = new int[n];
      for (int i = 0; i < n; i++) parent[i] = i;
      for (int i = 0; i < n; i++) {
        Line a = lines.get(i);
        for (int j = i + 1; j < n; j++) {
          Line b = lines.get(j);
          float lh = (a.h + b.h) / 2;
          if (b.y0 - a.y1 > lh * 1.1f) break;
          if (b.y0 - a.y1 < -lh * .3f || a.h < b.h * .7f || a.h > b.h * 1.45f) continue;
          if (Math.min(a.x1, b.x1) - Math.max(a.x0, b.x0) <= 0) continue;
          float middle = Math.abs(a.x0 + a.x1 - b.x0 - b.x1) / 2f, left = Math.abs(a.x0 - b.x0);
          if (middle > Math.max(a.x1 - a.x0, b.x1 - b.x0) * .45f + lh && left > lh * 1.5f) continue;
          boolean clear = true;
          for (int y = a.y1 + 1; y < b.y0 && clear; y++) clear = inky(y, Math.max(a.x0, b.x0), Math.min(a.x1, b.x1), false, of) <= .3f;
          if (clear) join(i, j);
        }
      }
      Map<Integer, List<Line>> stacks = new LinkedHashMap<>();
      for (int i = 0; i < n; i++) {
        List<Line> s = stacks.get(root(i));
        if (s == null) stacks.put(root(i), s = new ArrayList<>());
        s.add(lines.get(i));
      }
      for (List<Line> s : stacks.values()) judge(s, 0, out);
    }

    /** What does not sit on plain paper as a whole may still hold blocks that do. */
    void judge(List<Line> rows, int depth, List<Block> out) {
      Block b = block(rows);
      if (b != null) {
        out.add(b);
        return;
      }
      if (rows.size() < 2 || depth > 6) return;
      int cut = 1, widest = Integer.MIN_VALUE;
      for (int i = 1; i < rows.size(); i++) {
        int gap = rows.get(i).y0 - rows.get(i - 1).y1;
        if (gap <= widest) continue;
        widest = gap;
        cut = i;
      }
      judge(rows.subList(0, cut), depth + 1, out);
      judge(rows.subList(cut, rows.size()), depth + 1, out);
    }

    Block block(List<Line> rows) {
      Block b = new Block();
      b.light = of == 2;
      for (Line l : rows) {
        b.x0 = Math.min(b.x0, l.x0);
        b.y0 = Math.min(b.y0, l.y0);
        b.x1 = Math.max(b.x1, l.x1);
        b.y1 = Math.max(b.y1, l.y1);
        for (int i = 0; i < l.heights.n; i++) b.heights.add(l.heights.v[i]);
        b.lines++;
        b.bars += l.bars;
        b.pieces += l.pieces;
        b.wide += l.wide;
        b.rows.add(l);
      }
      b.letters = b.heights.n;
      if (b.letters < 2) return null;
      float middle = b.heights.at(.5f), off = 0;
      for (int i = 0; i < b.letters; i++) off += (b.heights.v[i] - middle) * (b.heights.v[i] - middle);
      // Letters of one hand are of one height; and nearly only uprights are the folds of a drawing.
      if (Math.sqrt(off / b.letters) / middle > .38 || b.bars > b.pieces * .6f) return null;
      float tall = b.heights.at(.8f);
      b.px = tall > middle * 1.2f ? tall : middle;
      if (!paper(b)) return null;
      // Two marks far apart are the eyes of a face, not a word.
      if (b.letters < 3 && b.pieces == 2 && b.lines == 1) {
        int[] p = b.rows.get(0).spans.get(0), q = b.rows.get(0).spans.get(1);
        if (Math.max(p[0], q[0]) - Math.min(p[1], q[1]) > b.px * .7f) return null;
      }
      // A word or two counts only inside a clear balloon.
      if ((b.pieces < 3 || b.pieces - b.wide < 2) && (b.sides < 4 || b.closed < 4 || b.even > 16)) return null;
      return b;
    }

    /** Whether it sits on plain paper, and how far that goes. */
    boolean paper(Block b) {
      int pad = Math.max(2, Math.round(b.px * .4f));
      int x0 = Math.max(0, b.x0 - pad), y0 = Math.max(0, b.y0 - pad), x1 = Math.min(w - 1, b.x1 + pad), y1 = Math.min(h - 1, b.y1 + pad);
      long sum = 0, squares = 0, inks = 0;
      int n = 0, m = 0;
      for (int y = y0; y <= y1; y++)
        for (int x = x0, i = y * w + x0; x <= x1; x++, i++) {
          int v = luma[i] & 255;
          if (ink[i] == of) {
            m++;
            inks += v;
          } else {
            n++;
            sum += v;
            squares += v * v;
          }
        }
      if (n == 0 || m == 0) return false;
      float mean = sum / (float) n, spread = (float) Math.sqrt(Math.max(0, squares / (double) n - (double) mean * mean)), dense = m / (float) (n + m);
      if (dense < .04f || dense > .5f || Math.abs(mean - inks / (float) m) < 90 || (b.light ? mean > 120 : mean < 90) || spread > 34) return false;
      int bx0 = x0, by0 = y0, bx1 = x1, by1 = y1, reach = Math.round(b.px * 2.6f), t;
      for (t = 0; t < reach && bx0 > 0; t++, bx0--) if (even(bx0 - 1, by0, by1, true, mean) < .8f) break;
      if (t < reach && bx0 > 0) b.closed++;
      for (t = 0; t < reach && bx1 < w - 1; t++, bx1++) if (even(bx1 + 1, by0, by1, true, mean) < .8f) break;
      if (t < reach && bx1 < w - 1) b.closed++;
      for (t = 0; t < reach && by0 > 0; t++, by0--) if (even(by0 - 1, bx0, bx1, false, mean) < .8f) break;
      if (t < reach && by0 > 0) b.closed++;
      for (t = 0; t < reach && by1 < h - 1; t++, by1++) if (even(by1 + 1, bx0, bx1, false, mean) < .8f) break;
      if (t < reach && by1 < h - 1) b.closed++;
      b.sides = (bx0 == x0 ? 0 : 1) + (bx1 == x1 ? 0 : 1) + (by0 == y0 ? 0 : 1) + (by1 == y1 ? 0 : 1);
      if (b.sides < 2) return false;
      int o = Math.round(b.px * .35f);
      b.bx0 = Math.max(0, bx0 - o);
      b.by0 = Math.max(0, by0 - o);
      b.bx1 = Math.min(w - 1, bx1 + o);
      b.by1 = Math.min(h - 1, by1 + o);
      b.even = Math.round(spread);
      return true;
    }

    /** The middle half of a side: how much of it is the same paper. */
    float even(int fixed, int from, int to, boolean upright, float mean) {
      int quarter = (to - from) / 4, good = 0, all = 0;
      for (int t = from + quarter; t <= to - quarter; t++) {
        int i = upright ? t * w + fixed : fixed * w + t;
        all++;
        if (ink[i] != of && Math.abs((luma[i] & 255) - mean) <= 34) good++;
      }
      return all == 0 ? 0 : good / (float) all;
    }
  }
}
