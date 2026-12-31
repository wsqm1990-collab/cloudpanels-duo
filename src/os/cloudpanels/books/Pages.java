package os.cloudpanels.books;

import java.util.*;

/** A piece of a book put on pages: where each line begins and ends, and in which place of its page it is. */
final class Pages {
  static final int CUT = 1, PICTURE = 2, RULE = 4, MARK = 8, DROP = 16;

  final Part part;
  /** The size of the common letters. */
  final float size;
  final float width, height;

  int lines;
  int[] from = new int[256], to = new int[256], block = new int[256];
  /** x: where it begins. y: where its letters stand. more: what each space has besides its own room. */
  float[] x = new float[256], y = new float[256], more = new float[256], tall = new float[256];
  byte[] kind = new byte[256];
  /** Page p has the lines from first[p] to first[p + 1]. */
  int pages;
  int[] first = new int[32];

  Pages(Part p, float size, float width, float height) {
    part = p;
    this.size = size;
    this.width = width;
    this.height = height;
  }

  int line(int from, int to, int block, float x, float more, float tall, int kind) {
    if (lines == this.from.length) {
      int n = 2 * lines;
      this.from = Arrays.copyOf(this.from, n);
      this.to = Arrays.copyOf(this.to, n);
      this.block = Arrays.copyOf(this.block, n);
      this.x = Arrays.copyOf(this.x, n);
      this.y = Arrays.copyOf(this.y, n);
      this.more = Arrays.copyOf(this.more, n);
      this.tall = Arrays.copyOf(this.tall, n);
      this.kind = Arrays.copyOf(this.kind, n);
    }
    this.from[lines] = from;
    this.to[lines] = to;
    this.block[lines] = block;
    this.x[lines] = x;
    this.more[lines] = more;
    this.tall[lines] = tall;
    this.kind[lines] = (byte) kind;
    return lines++;
  }

  /** A new page begins with this line. */
  void opens(int line) {
    if (pages + 1 >= first.length) first = Arrays.copyOf(first, 2 * first.length);
    first[pages++] = line;
    first[pages] = line;
  }

  /** The first letter of a page. */
  int start(int page) {
    if (page >= pages || lines == 0) return part.length;
    int at = Integer.MAX_VALUE;
    // The large letter of the beginning comes before the lines that go around it.
    for (int i = first[page]; i < Math.min(first[page] + 3, first[page + 1]); i++) at = Math.min(at, from[i]);
    return at == Integer.MAX_VALUE ? part.length : at;
  }

  /** Where a page ends: the first letter that is not in it. */
  int end(int page) {
    return page + 1 >= pages ? part.length : start(page + 1);
  }

  /** The page in which a letter is. */
  int page(int letter) {
    int a = 0, b = pages - 1;
    while (a < b) {
      int m = (a + b + 1) / 2;
      if (start(m) <= letter) a = m;
      else b = m - 1;
    }
    return Math.max(0, a);
  }

  // ---- For who draws -----------------------------------------------------------------------------------------

  interface Brush {
    void words(char[] t, int from, int to, int how, float size, float x, float y);

    void picture(Part.Picture p, float x, float y, float w, float h);

    void rule(float x, float y, float w);

    void mark(String s, float x, float y, float size);
  }

  private float[] wide = new float[512];

  /** What there is on a page, one thing after the other. */
  void draw(int page, Ruler r, Brush b) {
    for (int i = first[page]; i < first[page + 1]; i++) line(i, r, b);
  }

  private void line(int i, Ruler r, Brush b) {
    int k = kind[i];
    float at = x[i], base = y[i];
    if ((k & RULE) != 0) {
      b.rule(at, base, more[i]);
      return;
    }
    if ((k & PICTURE) != 0) {
      b.picture(part.picture(from[i]), at, base - tall[i], more[i], tall[i]);
      return;
    }
    if ((k & MARK) != 0) {
      String m = part.blocks.get(block[i]).mark;
      char[] c = m.toCharArray();
      float w = width(r, c, 0, c.length, 0, size);
      b.mark(m, Math.max(0, at - w - size * .45f), base, size);
    }
    if ((k & DROP) != 0) {
      int run = part.run(from[i]);
      b.words(part.text, from[i], to[i], part.how[run], tall[i], at, base);
      return;
    }
    int n = to[i] - from[i];
    if (n > wide.length) wide = new float[n * 2];
    for (int run = part.run(from[i]); run < part.runs && part.at[run] < to[i]; run++) {
      int f = Math.max(from[i], part.at[run]), t = Math.min(to[i], part.end(run)), how = part.how[run];
      float s = part.size[run] * size, rise = (how & Part.UP) != 0 ? -size * .36f : (how & Part.DOWN) != 0 ? size * .14f : 0;
      if (t <= f) continue;
      r.widths(part.text, f, t, how, s, wide, 0);
      int w = f;
      float sum = 0;
      for (int c = f; c <= t; c++) {
        char l = c < t ? part.text[c] : 0;
        boolean gap = c < t && more[i] != 0 && (l == ' ' || l == '\u00a0'), own = l == Part.PICTURE || l == '\u00ad';
        if (c == t || gap || own) {
          if (c > w) b.words(part.text, w, c, how, s, at, base + rise);
          at += sum;
          sum = 0;
          w = c;
          if (own) {
            if (l == Part.PICTURE) {
              float[] z = inline(part.picture(c), r);
              if (z != null) {
                b.picture(part.picture(c), at, base - z[1] * .86f, z[0], z[1]);
                at += z[0];
              }
            }
            w = c + 1;
            continue;
          }
          if (gap) {
            // The space goes along with the word that comes after it, already with its room.
            at += wide[c - f] + more[i];
            w = c + 1;
            continue;
          }
        }
        if (c < t) sum += l == '\u200b' ? 0 : wide[c - f];
      }
      if ((kind[i] & CUT) != 0 && t == to[i]) b.words(HYPHEN, 0, 1, how & ~Part.LINK, s, at, base + rise);
    }
  }

  static final char[] HYPHEN = {'-'};

  static float width(Ruler r, char[] t, int from, int to, int how, float size) {
    float[] w = new float[to - from];
    r.widths(t, from, to, how, size, w, 0);
    float s = 0;
    for (float v : w) s += v;
    return s;
  }

  /** The room of a picture that is among the words. */
  float[] inline(Part.Picture p, Ruler r) {
    int[] s = p == null ? null : r.sides(p.name);
    if (s == null || s[0] <= 0 || s[1] <= 0) return null;
    float w = p.wide > 0 ? p.wide * size : p.wide < 0 ? -p.wide * width : p.high > 0 ? p.high * size * s[0] / s[1] : s[0] * size / 17, h = p.high > 0 && p.wide > 0 ? p.high * size : w * s[1] / s[0];
    float k = Math.min(1, Math.min(width / w, height * .5f / h));
    return new float[] {w * k, h * k};
  }

  // ---- For the finger ------------------------------------------------------------------------------------------

  /** The letter that is at a place of a page. Below zero: there is none there. near: the closest one of that line, then. */
  int letter(int page, float px, float py, boolean near, Ruler r) {
    int best = -1;
    float far = Float.MAX_VALUE;
    for (int i = first[page]; i < first[page + 1]; i++) {
      if ((kind[i] & (RULE | DROP)) != 0) continue;
      float top = (kind[i] & PICTURE) != 0 ? y[i] - tall[i] : y[i] - tall[i] * .78f, low = (kind[i] & PICTURE) != 0 ? y[i] : top + tall[i];
      float d = py < top ? top - py : py > low ? py - low : 0;
      if (i > first[page] && d == far && x[i] > px) continue; // Beside another one: the lines of a table.
      if (d <= far) {
        far = d;
        best = i;
      }
    }
    if (best < 0 || far > (near ? height : size * .5f)) return -1;
    if ((kind[best] & PICTURE) != 0) return px >= x[best] && px <= x[best] + more[best] || near ? from[best] : -1;
    float[] at = edges(best, r);
    int n = to[best] - from[best];
    if (px < at[0]) return near || px > at[0] - size ? from[best] : -1;
    for (int c = 0; c < n; c++) if (px < at[c + 1]) return from[best] + c;
    return near || px < at[n] + size ? Math.max(from[best], to[best] - 1) : -1;
  }

  /** Where each letter of a line begins; and at last, where the last one ends. */
  float[] edges(int i, Ruler r) {
    int n = to[i] - from[i];
    float[] at = new float[n + 1];
    at[0] = x[i];
    if (n > wide.length) wide = new float[n * 2];
    for (int run = part.run(from[i]); run < part.runs && part.at[run] < to[i]; run++) {
      int f = Math.max(from[i], part.at[run]), t = Math.min(to[i], part.end(run));
      if (t <= f) continue;
      r.widths(part.text, f, t, part.how[run], part.size[run] * size, wide, 0);
      for (int c = f; c < t; c++) {
        char l = part.text[c];
        float w = l == '\u00ad' || l == '\u200b' ? 0 : wide[c - f];
        if (l == Part.PICTURE) {
          float[] z = inline(part.picture(c), r);
          w = z == null ? 0 : z[0];
        }
        if (more[i] != 0 && (l == ' ' || l == '\u00a0')) w += more[i];
        at[c - from[i] + 1] = at[c - from[i]] + w;
      }
    }
    return at;
  }

  /** The boxes that cover the letters between two places, on a page: left, top, right, bottom of each one. */
  List<float[]> boxes(int page, int a, int b, Ruler r) {
    List<float[]> l = new ArrayList<>();
    for (int i = first[page]; i < first[page + 1]; i++) {
      if ((kind[i] & RULE) != 0 || to[i] <= a || from[i] >= b) continue;
      if ((kind[i] & PICTURE) != 0) {
        l.add(new float[] {x[i], y[i] - tall[i], x[i] + more[i], y[i]});
        continue;
      }
      if ((kind[i] & DROP) != 0) {
        l.add(new float[] {x[i], y[i] - tall[i] * .74f, x[i] + width(r, part.text, from[i], to[i], part.how[part.run(from[i])], tall[i]), y[i] + tall[i] * .04f});
        continue;
      }
      float[] at = edges(i, r);
      int f = Math.max(a, from[i]) - from[i], t = Math.min(b, to[i]) - from[i];
      while (t > f && part.text[from[i] + t - 1] == ' ') t--;
      if (t <= f) continue;
      float s = part.size[part.run(from[i] + f)] * size;
      l.add(new float[] {at[f], y[i] - s * .92f, at[t], y[i] + s * .30f});
    }
    return l;
  }
}
