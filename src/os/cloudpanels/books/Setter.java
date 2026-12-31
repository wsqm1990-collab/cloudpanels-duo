package os.cloudpanels.books;

import java.util.*;

/**
 * Puts a piece of a book on pages. The lines of a paragraph are chosen all together, as Donald Knuth and Michael Plass taught: the best
 * way is the one in which the spaces of all of them are the most alike, and not only the ones of the line of now.
 */
final class Setter {
  /** How he wants the pages. */
  static final class Shape {
    float width = 500, height = 900, size = 24, spacing = 1.42f;
    /** Straight on both sides; and cutting words. */
    boolean even = true, cuts = true;
    Syllables syllables;
  }

  private final Shape s;
  private final Ruler r;
  private Part part;
  private Pages out;
  /** How far down the page of now is used. */
  private float y;

  Setter(Shape s, Ruler r) {
    this.s = s;
    this.r = r;
  }

  /** Somebody does not want it any more. */
  volatile boolean stop;

  /** Null: it was told to stop. */
  Pages set(Part p) {
    part = p;
    out = new Pages(p, s.size, s.width, s.height);
    y = 0;
    out.opens(0);
    space = one(' ');
    Part.Block before = null;
    for (int i = 0; i < p.blocks.size(); i++) {
      if (stop) return null;
      Part.Block b = p.blocks.get(i);
      if (b.page && y > 0) turn();
      switch (b.kind) {
        case Part.Block.PICTURE: picture(b, i, before); break;
        case Part.Block.RULE: rule(b, i); break;
        case Part.Block.ROW: row(b, i, before); break;
        default: words(b, i, before);
      }
      before = b;
    }
    if (out.pages > 1 && out.first[out.pages - 1] == out.lines) out.pages--;
    out.first[out.pages] = out.lines;
    return out;
  }

  private void turn() {
    if (out.first[out.pages - 1] == out.lines) return;
    out.opens(out.lines);
    y = 0;
  }

  private float one(char c) {
    float[] w = new float[1];
    r.widths(new char[] {c}, 0, 1, 0, s.size, w, 0);
    return w[0];
  }

  private float space;

  /** The room above a block. */
  private float above(Part.Block b, Part.Block before) {
    float t = b.top;
    if (t != t) t = b.title > 0 && before != null ? 1.2f : 0;
    if (before == null) return Math.min(t * s.size, s.height * .3f);
    if (y == 0) return b.title > 0 && b.page ? Math.min(t, 3) * s.size : 0;
    return Math.min(t, 2.6f) * s.size;
  }

  // ---- Pictures and lines ---------------------------------------------------------------------------------------

  private void picture(Part.Block b, int i, Part.Block before) {
    int at = b.from;
    while (at < b.to && part.text[at] != Part.PICTURE) at++;
    Part.Picture p = part.picture(at);
    int[] z = p == null ? null : r.sides(p.name);
    if (z == null || z[0] < 1 || z[1] < 1) {
      if (p != null && p.says != null && p.says.trim().length() > 1 && part.blocks.size() == 1) out.line(at, at + 1, i, 0, 0, s.size, 0);
      return;
    }
    float side = s.width - (b.left + b.right) * s.size, w;
    // The points of a picture are the ones of a screen of a computer, which are larger than the ones of here.
    if (p.wide < 0) w = side * Math.min(1, -p.wide);
    else if (p.wide > 0) w = p.wide * s.size;
    else if (p.high > 0) w = p.high * s.size * z[0] / z[1];
    else w = z[0] * 1.5f;
    boolean alone = part.blocks.size() == 1 || part.blocks.size() <= 3 && part.length < 60;
    if (alone && z[0] >= 250) w = s.width;
    else if (z[0] >= 400 && w < side * .6f && p.wide >= 0) w = side * .6f;
    w = Math.min(w, alone ? s.width : side);
    float h = w * z[1] / z[0], most = s.height - (alone ? 0 : s.size * .2f);
    if (h > most) {
      w *= most / h;
      h = most;
    }
    float top = alone ? 0 : Math.max(above(b, before), y > 0 ? s.size * .7f : 0);
    if (y > 0 && y + top + h > s.height + 1) {
      turn();
      top = 0;
    }
    if (alone && b == part.blocks.get(part.blocks.size() - 1)) top = Math.max(0, (s.height - h) / 2);
    float x = b.align == Style.LEFT && w < side * .5f ? b.left * s.size : b.align == Style.RIGHT ? s.width - b.right * s.size - w : alone ? (s.width - w) / 2 : b.left * s.size + (side - w) / 2;
    int l = out.line(at, at + 1, i, x, w, h, Pages.PICTURE);
    y += top + h;
    out.y[l] = y;
    y += s.size * .35f;
  }

  private void rule(Part.Block b, int i) {
    float top = y == 0 ? 0 : b.top * s.size, h = s.size * .5f;
    if (y + top + h > s.height) turn();
    else y += top;
    int l = out.line(b.from, b.to, i, s.width * .36f, s.width * .28f, h, Pages.RULE);
    y += h;
    out.y[l] = y - h / 2;
  }

  // ---- Words ----------------------------------------------------------------------------------------------------------

  private float[] wide = new float[2048], sum = new float[2048];
  private int[] gaps = new int[2048];
  /** The lines of the block of now, before they have a page. */
  private int count;
  private int[] lineFrom = new int[64], lineTo = new int[64];
  private boolean[] lineCut = new boolean[64];
  private float[] lineWide = new float[64];

  private void add(int from, int to, boolean cut, float wide) {
    if (count == lineFrom.length) {
      lineFrom = Arrays.copyOf(lineFrom, 2 * count);
      lineTo = Arrays.copyOf(lineTo, 2 * count);
      lineCut = Arrays.copyOf(lineCut, 2 * count);
      lineWide = Arrays.copyOf(lineWide, 2 * count);
    }
    lineFrom[count] = from;
    lineTo[count] = to;
    lineCut[count] = cut;
    lineWide[count++] = wide;
  }

  /** The room of every letter from a to b. */
  private void measure(int a, int b) {
    int n = b - a;
    if (n + 1 > wide.length) {
      wide = new float[n + n / 2 + 1];
      sum = new float[n + n / 2 + 1];
      gaps = new int[n + n / 2 + 1];
    }
    for (int run = part.run(a); run < part.runs && part.at[run] < b; run++) {
      int f = Math.max(a, part.at[run]), t = Math.min(b, part.end(run));
      if (t > f) r.widths(part.text, f, t, part.how[run], part.size[run] * s.size, wide, f - a);
    }
    sum[0] = 0;
    gaps[0] = 0;
    for (int i = 0; i < n; i++) {
      char c = part.text[a + i];
      if (c == '\u00ad' || c == '\u200b' || c == '\n') wide[i] = 0;
      else if (c == Part.PICTURE) {
        float[] z = out.inline(part.picture(a + i), r);
        wide[i] = z == null ? 0 : z[0];
      }
      sum[i + 1] = sum[i] + wide[i];
      gaps[i + 1] = gaps[i] + (c == ' ' || c == '\u00a0' ? 1 : 0);
    }
  }

  /** How tall the line of these letters is, and how far down in it they stand. */
  private final float[] tall = new float[2];

  private void tall(int from, int to) {
    float most = 0, up = 0;
    int how = 0;
    for (int run = part.run(from); run < part.runs && part.at[run] < to; run++) {
      int h = part.how[run];
      float z = part.size[run];
      if ((h & (Part.UP | Part.DOWN)) != 0) z = Math.min(z, .72f);
      if (z > most) {
        most = z;
        how = h;
      }
    }
    if (most == 0) most = 1;
    // Large letters do not need as much room between their lines.
    float z = most * s.size, factor = most > 1.15f ? Math.min(s.spacing, 1.24f) : s.spacing, h = Math.max(z, s.size * .8f) * factor;
    float a = r.rise(how, z), d = r.fall(how, z);
    tall[0] = h;
    tall[1] = (h - a - d) / 2 + a;
    for (int i = from; i < to; i++)
      if (part.text[i] == Part.PICTURE) {
        float[] p = out.inline(part.picture(i), r);
        if (p != null) up = Math.max(up, p[1] * .86f + s.size * .1f - tall[1]);
      }
    if (up > 0) {
      tall[0] += up;
      tall[1] += up;
    }
  }

  private void words(Part.Block b, int index, Part.Block before) {
    boolean middle = b.align == Style.CENTER || b.align == Style.RIGHT;
    float left = b.left * s.size, room = s.width - left - b.right * s.size;
    if (room < s.width * .4f) {
      left = Math.min(left, s.width * .4f);
      room = s.width - left - Math.min(b.right * s.size, s.width * .2f);
    }
    float in = 0;
    boolean plain = b.title == 0 && !middle && !b.pre && b.mark == null;
    if (b.indent == b.indent) in = middle ? 0 : b.indent * s.size;
    else if (plain && before != null && before.title == 0 && before.kind == Part.Block.WORDS && !(b.top > .5f) && before.align != Style.CENTER) in = 1.35f * s.size;
    in = Math.max(-left, Math.min(in, room * .5f));
    int from = b.from, to = b.to;
    count = 0;
    measure(from, to);
    base = from;
    boolean even = s.even && !middle && !b.pre && b.title == 0 && b.align != Style.LEFT || s.even && b.align == Style.LEFT && plain;
    boolean cuts = s.cuts && s.syllables != null && b.title == 0 && !b.pre && b.align != Style.CENTER;
    // The large letter of the beginning, that the first lines go around.
    float dropped = 0, dropSize = 0;
    int drops = 0;
    if (b.drop > 0 && b.drop < to - from && !middle) {
      float line = s.size * s.spacing;
      drops = 3;
      int how = part.how[part.run(from)];
      // Its top goes along with the one of the first line, and its foot with the one of the last.
      dropSize = ((drops - 1) * line + s.size * .7f) / .7f;
      float w = Pages.width(r, part.text, from, from + b.drop, how, dropSize);
      if (w > room * .36f || (sum[to - from] - sum[b.drop]) < room * drops) drops = 0;
      else {
        dropped = w + s.size * .12f;
        from += b.drop;
        while (from < to && part.text[from] == ' ') from++;
        in = 0;
      }
    }
    int at = from;
    for (int i = 0; i < drops && at < to; i++) at = greedy(at, to, room - dropped);
    int around = count;
    while (at < to) {
      int end = at;
      while (end < to && part.text[end] != '\n') end++;
      if (end == at) add(at, at, false, 0);
      else lines(at, end, room, at == from && around == 0 ? in : b.indent < 0 && b.indent == b.indent ? 0 : 0, even, cuts, middle || b.title > 0);
      at = end + 1;
    }
    if (count == 0) return;
    // On pages: a title goes along with what it is the title of, and no line stays by itself.
    float top = above(b, before), all = 0;
    for (int i = 0; i < count; i++) {
      tall(lineFrom[i], Math.max(lineTo[i], lineFrom[i] + 1));
      all += tall[0];
    }
    float line = s.size * s.spacing;
    if (y > 0 && b.title > 0 && y + top + all + 2.2f * line + s.size * .5f > s.height) {
      turn();
      top = above(b, before);
    }
    if (y > 0 && drops > 0 && y + top + drops * line > s.height) {
      turn();
      top = 0;
    }
    y += top;
    int here = 0;
    for (int i = 0; i < count; i++) {
      tall(lineFrom[i], Math.max(lineTo[i], lineFrom[i] + 1));
      float h = tall[0], stand = tall[1];
      if (y > 0 && y + h > s.height + .5f) {
        int back = 0;
        // Only one line left for the next page: another one goes with it. Only one here: it goes with the others.
        if (count - i == 1 && i - here >= 2 && count > 2) back = 1;
        if (i - here == 1 && here == 0 && count > 1) back = 1;
        if (here == 0 && i - back <= 1 && count > 1 && i > 0) back = i;
        if (drops > 0 && here == 0 && i - back < drops) back = i;
        if (back > 0 && i - back >= here && !(i - back == here && here > 0)) {
          i -= back;
          out.lines -= back + (drops > 0 && i == 0 ? 1 : 0);
        }
        if (out.first[out.pages - 1] >= out.lines && y - top <= 0) {
          // It does not fit in any page: it stays here.
          y = 0;
        } else {
          turn();
          y = 0;
        }
        here = i;
        tall(lineFrom[i], Math.max(lineTo[i], lineFrom[i] + 1));
        h = tall[0];
        stand = tall[1];
      }
      if (i == 0 && drops > 0) {
        int l = out.line(b.from, b.from + b.drop, index, left, 0, dropSize, Pages.DROP);
        out.y[l] = y + stand + (drops - 1) * line;
      }
      float in2 = i < around ? dropped : i == 0 ? in : 0, wide = room - in2, slack = wide - lineWide[i], more = 0;
      int n = gaps[lineTo[i] - base] - gaps[lineFrom[i] - base];
      boolean last = lineTo[i] >= to || part.text[lineTo[i]] == '\n';
      if (even && n > 0 && (!last || slack < 0)) {
        more = slack / n;
        // So few words that they would be too far from each other: the line ends before.
        if (more > space * 3.2f) more = 0;
      }
      float x = left + in2 + (b.align == Style.CENTER ? slack / 2 : b.align == Style.RIGHT ? slack : 0);
      int l = out.line(lineFrom[i], lineTo[i], index, Math.max(0, x), more, h, (lineCut[i] ? Pages.CUT : 0) | (i == 0 && b.mark != null ? Pages.MARK : 0));
      out.y[l] = y + stand;
      y += h;
    }
  }

  /** One line with as much as fits in it: for the ones around the large letter. */
  private int greedy(int at, int to, float room) {
    int end = at, next = at;
    for (int i = at; i <= to; i++) {
      boolean stop = i == to || part.text[i] == '\n', gap = stop || part.text[i] == ' ';
      if (!gap) continue;
      if (sum[i - base] - sum[at - base] > room + space * .2f && end > at) break;
      end = i;
      next = stop ? i + 1 : i + 1;
      if (stop) break;
    }
    add(at, end, false, sum[end - base] - sum[at - base]);
    return Math.min(next, to);
  }

  // ---- The lines of a paragraph ------------------------------------------------------------------------------------------

  /** Where the letters that are measured begin. */
  private int base;
  private int nodes;
  /** Each place where a line may end: until where it shows, where the next one begins, and what it costs to get there. */
  private int[] ends = new int[256], nexts = new int[256], ways = new int[256], rank = new int[256];
  private boolean[] cut = new boolean[256];
  private float[] cost = new float[256];
  private byte[] fit = new byte[256];
  private int[] live = new int[128];
  private int alive;
  private float hyphen;

  private int node(int end, int next, boolean c) {
    if (nodes == ends.length) {
      int n = 2 * nodes;
      ends = Arrays.copyOf(ends, n);
      nexts = Arrays.copyOf(nexts, n);
      ways = Arrays.copyOf(ways, n);
      rank = Arrays.copyOf(rank, n);
      cut = Arrays.copyOf(cut, n);
      cost = Arrays.copyOf(cost, n);
      fit = Arrays.copyOf(fit, n);
    }
    ends[nodes] = end;
    nexts[nodes] = next;
    cut[nodes] = c;
    ways[nodes] = -1;
    cost[nodes] = Float.MAX_VALUE;
    return nodes++;
  }

  private static boolean ideograph(char c) {
    return c >= 0x3040 && c <= 0x30ff || c >= 0x3400 && c <= 0x9fff || c >= 0xac00 && c <= 0xd7af || c >= 0xf900 && c <= 0xfaff || c >= 0xff00 && c <= 0xffef;
  }

  private void lines(int a, int b, float room, float in, boolean even, boolean cuts, boolean alike) {
    float all = sum[b - base] - sum[a - base];
    if (all <= room - in) {
      add(a, trim(a, b), false, sum[trim(a, b) - base] - sum[a - base]);
      return;
    }
    hyphen = one('-');
    nodes = alive = 0;
    int root = node(a, a, false);
    cost[root] = 0;
    live(root);
    int i = a;
    while (i < b && part.text[i] == ' ') i++;
    nexts[root] = i;
    boolean first = true;
    while (i < b) {
      int from = i;
      while (i < b && part.text[i] != ' ' && part.text[i] != '\u3000') i++;
      int to = i;
      while (i < b && (part.text[i] == ' ' || part.text[i] == '\u3000')) i++;
      // The dash of somebody that speaks stays with the first word.
      if (first && to - from == 1 && (part.text[from] == '\u2014' || part.text[from] == '\u2013' || part.text[from] == '-') && i < b) {
        first = false;
        while (i < b && part.text[i] != ' ') i++;
        to = i;
        while (i < b && part.text[i] == ' ') i++;
      }
      first = false;
      inside(from, to, b, room, in, even, cuts, alike);
      reach(node(to, i >= b ? b : i, false), i >= b, 0, room, in, even, alike);
    }
    // Back from the end to the beginning.
    int n = 0, last = nodes - 1;
    for (int k = last; ways[k] >= 0; k = ways[k]) n++;
    int at = count;
    for (int k = 0; k < n; k++) add(0, 0, false, 0);
    for (int k = last; ways[k] >= 0; k = ways[k]) {
      int w = at + --n, f = nexts[ways[k]];
      lineFrom[w] = f;
      lineTo[w] = ends[k];
      lineCut[w] = cut[k];
      lineWide[w] = sum[ends[k] - base] - sum[f - base] + (cut[k] ? hyphen : 0);
    }
  }

  private int trim(int a, int b) {
    while (b > a && part.text[b - 1] == ' ') b--;
    return b;
  }

  private void live(int n) {
    if (alive == live.length) live = Arrays.copyOf(live, 2 * alive);
    live[alive++] = n;
  }

  /** The places inside of a word where a line may end. */
  private void inside(int from, int to, int b, float room, float in, boolean even, boolean cuts, boolean alike) {
    float width = sum[to - base] - sum[from - base];
    boolean huge = width > room - Math.max(0, in);
    // Only the words that some line has no room for: the others are never cut.
    boolean need = huge;
    for (int k = 0; k < alive && !need; k++) {
      float start = sum[nexts[live[k]] - base], w = live[k] == 0 ? room - in : room;
      need = sum[to - base] - start > w * .97f && sum[from - base] - start < w - hyphen;
    }
    if (!need) return;
    int p = from;
    byte[] k = null;
    int word = -1, stop = -1, which = 0;
    for (int i = from; i < to; i++) {
      char c = part.text[i];
      if (cuts && i > stop && Character.isLetter(c)) {
        word = i;
        stop = i;
        while (stop + 1 < to && (Character.isLetter(part.text[stop + 1]) || part.text[stop + 1] == '\u00ad')) stop++;
        k = stop - word >= 3 ? s.syllables.cuts(part.text, word, stop + 1) : null;
        which = 0;
        // A name, or something in capitals, is cut only when there is no other way.
      }
      boolean dash = c == '-' || c == '\u2010' || c == '\u2014' || c == '\u2013' || c == '/' || c == '\u2026';
      if (dash && i > from && i + 2 < to && part.text[i + 1] != '-' && part.text[i + 1] != '\u2014' && !(part.text[i + 1] == '.' || part.text[i + 1] == ',') && (c != '-' && c != '/' || Character.isLetter(part.text[i + 1]) && Character.isLetter(part.text[i - 1])))
        reach(node(i + 1, i + 1, false), false, c == '/' ? 90 : 40, room, in, even, alike);
      else if (c == '\u200b' && i > from) reach(node(i, i + 1, false), false, 20, room, in, even, alike);
      else if (c == '\u00ad' && i > from + 1 && i + 2 < to) reach(node(i, i + 1, true), false, 55, room, in, even, alike);
      else if (i > from && (ideograph(c) || ideograph(part.text[i - 1])) && "\u3001\u3002\uff0c\uff0e\uff01\uff1f\u300d\u300f\uff09\u30fb\uff1a\uff1b\u30fc".indexOf(c) < 0 && "\u300c\u300e\uff08".indexOf(part.text[i - 1]) < 0) reach(node(i, i, false), false, 0, room, in, even, alike);
      else if (k != null && which < k.length && i == word + k[which]) {
        which++;
        reach(node(i, i, true), false, Character.isUpperCase(part.text[word]) ? 130 : even ? 60 : 140, room, in, even, alike);
      } else if (huge && i > from && (k == null || stop < i) && !Character.isLowSurrogate(c)) reach(node(i, i, false), false, 900, room, in, even, alike);
      else if (huge && k == null && i > from + 1) reach(node(i, i, true), false, 700, room, in, even, alike);
    }
  }

  /** The further from what is right, the worse, and faster and faster; but between two that are very bad, there is still one that is less. */
  private static float badness(float r) {
    r = Math.abs(r);
    return r < 3 ? 100 * r * r * r : 2700 + 1900 * (r - 3);
  }

  /** Which of the lines that may end here is the best one. */
  private void reach(int n, boolean end, float more, float room, float in, boolean even, boolean alike) {
    int kept = 0, best = -1;
    float least = Float.MAX_VALUE;
    byte how = 1;
    float nearest = Float.MAX_VALUE;
    int near = -1;
    for (int k = 0; k < alive; k++) {
      int a = live[k];
      float width = a == 0 ? room - in : room, wide = sum[ends[n] - base] - sum[Math.min(nexts[a], ends[n]) - base];
      int spaces = Math.max(0, gaps[ends[n] - base] - gaps[Math.min(nexts[a], ends[n]) - base]);
      float full = wide + (cut[n] ? hyphen : 0), slack = width - full, less = even ? spaces * space * .24f : 0;
      if (slack < -less - .01f) {
        if (-slack < nearest) {
          nearest = -slack;
          near = a;
        }
        // Further on there is only more: this one is out, unless it was only the hyphen that did not fit.
        if (wide - less <= width) live[kept++] = a;
        continue;
      }
      live[kept++] = a;
      float bad, ratio;
      if (alike) {
        // The lines of a title are as alike as they can be, and the last one too.
        ratio = slack / width;
        bad = 260 * ratio * ratio;
      } else if (even) {
        ratio = slack >= 0 ? slack / Math.max(space * .5f, spaces * space * .55f) : slack / Math.max(.01f, less);
        bad = end && slack >= 0 ? 0 : badness(ratio);
      } else {
        ratio = slack / (width * .2f);
        bad = end ? 0 : .6f * badness(ratio);
      }
      if (end && full < width * .09f) bad += 40; // Only the end of a word in the last line.
      byte f = (byte) (end && slack >= 0 ? 1 : ratio < -.5f ? 0 : ratio <= .5f ? 1 : ratio <= 1 ? 2 : 3);
      float d = (10 + bad + more) * (10 + bad + more);
      if (cut[n] && cut[a]) d += end ? 5000 : 3000 * (1 + rank[a]);
      if (Math.abs(f - fit[a]) > 1 && a > 0 && even) d += 3000;
      if (end && cut[a]) d += 5000;
      d += cost[a];
      if (d < least) {
        least = d;
        best = a;
        how = f;
      }
    }
    if (best < 0 && kept == 0 && near >= 0) {
      // Nothing fits, and something has to be done: the one that passes the edge the least.
      best = near;
      least = cost[near] + 1e8f;
    }
    alive = kept;
    if (best < 0) return;
    ways[n] = best;
    cost[n] = least;
    fit[n] = how;
    rank[n] = cut[n] ? cut[best] ? rank[best] + 1 : 0 : 0;
    live(n);
  }

  // ---- The lines of a table ---------------------------------------------------------------------------------------------------

  private void row(Part.Block b, int index, Part.Block before) {
    int n = Math.max(b.cells.length, Math.max(1, b.columns));
    float gap = s.size * .7f, room = s.width - b.left * s.size, wide = (room - gap * (n - 1)) / n;
    if (wide < s.size * 3.2f) {
      // Too many places side by side for this page: one under the other.
      int from = b.from;
      for (int c = 0; c < b.cells.length; from = b.cells[c++] + 1) cell(from, b.cells[c], index, b.left * s.size + (c == 0 ? 0 : s.size), room - (c == 0 ? 0 : s.size), c == 0 ? .5f : 0);
      return;
    }
    // All of them, before knowing if they fit: the row goes whole to one page.
    float top = before != null && before.kind == Part.Block.ROW ? s.size * .3f : Math.max(above(b, before), s.size * .4f), most = 0;
    if (y == 0) top = 0;
    int start = out.lines, from = b.from;
    float[] ys = new float[64];
    for (int c = 0; c < b.cells.length; from = b.cells[c++] + 1) {
      if (b.cells[c] <= from) continue;
      count = 0;
      base = from;
      measure(from, b.cells[c]);
      for (int at = from, end; at < b.cells[c]; at = end + 1) {
        end = at;
        while (end < b.cells[c] && part.text[end] != '\n') end++;
        if (end > at) lines(at, end, wide, 0, false, s.cuts && s.syllables != null, false);
      }
      float h = 0;
      for (int i = 0; i < count; i++) {
        tall(lineFrom[i], Math.max(lineTo[i], lineFrom[i] + 1));
        int l = out.line(lineFrom[i], lineTo[i], index, b.left * s.size + c * (wide + gap), 0, tall[0], lineCut[i] ? Pages.CUT : 0);
        out.y[l] = h + tall[1];
        h += tall[0];
      }
      most = Math.max(most, h);
    }
    if (most > s.height) {
      out.lines = start;
      from = b.from;
      for (int c = 0; c < b.cells.length; from = b.cells[c++] + 1) cell(from, b.cells[c], index, b.left * s.size, room, c == 0 ? .5f : 0);
      return;
    }
    if (y > 0 && y + top + most > s.height) {
      // The lines are already there: it is only where the page begins that changes.
      out.opens(start);
      out.first[out.pages] = out.lines;
      y = top = 0;
    }
    for (int l = start; l < out.lines; l++) out.y[l] += y + top;
    y += top + most;
  }

  private void cell(int from, int to, int index, float left, float room, float top) {
    if (to <= from) return;
    count = 0;
    base = from;
    measure(from, to);
    for (int at = from, end; at < to; at = end + 1) {
      end = at;
      while (end < to && part.text[end] != '\n') end++;
      if (end > at) lines(at, end, room, 0, false, s.cuts && s.syllables != null, false);
    }
    if (y > 0) y += top * s.size;
    for (int i = 0; i < count; i++) {
      tall(lineFrom[i], Math.max(lineTo[i], lineFrom[i] + 1));
      if (y > 0 && y + tall[0] > s.height + .5f) turn();
      int l = out.line(lineFrom[i], lineTo[i], index, left, 0, tall[0], lineCut[i] ? Pages.CUT : 0);
      out.y[l] = y + tall[1];
      y += tall[0];
    }
  }
}
