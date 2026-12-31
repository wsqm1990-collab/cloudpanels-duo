package os.cloudpanels.play;

import android.graphics.*;
import os.cloudpanels.cloude.Ink;

/**
 * What is seen of the control by sliding, over the buttons that are there: from the one that is held, where the thumb may go and what is
 * there, beyond the thumb that covers it. At rest there are only two small marks. Each state is painted once, before it is needed.
 */
final class Guide {
  private static final int REST = 0, HELD = 1, ABOVE = 2, ASIDE = 3, BOTH = 4;
  private static final int BACK = 0xe8101926;
  private final Slide s;
  private final String base, up, left;
  private final String[] does;
  private final float u;
  private final Typeface strong, plain;
  /** The button, when it goes around a corner. Null: it is round, or long. */
  private final Layout.Key bent;
  /** The middle of the button, and half of how wide and how high it is. */
  private final float x, y, a, b;
  /** The middle of what is above it, and of what is beside it; and how large each one is. */
  final float ux, uy, lx, ly, r;
  /** The part of the screen that it takes. */
  final Rect box = new Rect();
  /** Where each word goes, by the button that it is of. Null: that one has none. */
  private final RectF[] words = new RectF[3];
  private final Bitmap[] all = new Bitmap[5];
  /** For who hears the screen. */
  final String told;

  /**
   * does: what each one is for: the one that is held, the one above and the one beside. bent: as above. x, y: its middle; w, h: its size;
   * wide, high: the screen.
   */
  Guide(Slide s, Slide.Kind q, String[] does, Layout.Key bent, float x, float y, float w, float h, float wide, float high, float u, Typeface strong, Typeface plain) {
    this.s = s;
    this.does = does;
    this.bent = bent;
    told = s.words(q);
    this.x = x;
    this.y = y;
    this.u = u;
    this.strong = strong;
    this.plain = plain;
    a = w / 2;
    b = h / 2;
    base = q.name(s.base);
    up = q.name(s.up);
    left = q.name(s.left);
    r = Math.max(22 * u, Math.min(29 * u, Math.min(w, h) * .33f));
    // Beyond the thumb, which covers some seven millimetres to each side of where it touches.
    float far = 74 * u, edge = 5 * u, tall = 9.5f * u;
    ux = x;
    uy = Math.max(edge + r, y - Math.max(b + r + 22 * u, far + r * .9f));
    lx = Math.max(edge + r, x - Math.max(a + r + 22 * u, far + r * .9f));
    ly = y;
    RectF whole = new RectF(x - a, y - b, x + a, y + b);
    whole.inset(-13 * u, -13 * u);
    if (bent != null) whole.union(bent.x * wide - bent.size / 2 * u, bent.y * high - bent.high() / 2 * u, bent.x * wide + bent.size / 2 * u, bent.y * high + bent.high() / 2 * u);
    if (s.up != 0) whole.union(ux - r, uy - r, ux + r, uy + r);
    if (s.left != 0) whole.union(lx - r, ly - r, lx + r, ly + r);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    write(p);
    for (int i = 0; i < 3; i++) {
      if (does[i].isEmpty() || i == 1 && s.up == 0 || i == 2 && s.left == 0) continue;
      // Below its button; but the one above has the arrow there, and its word goes to the side.
      float half = p.measureText(does[i]) / 2 + 7 * u, side = ux - r - 6 * u - half;
      float at = i == 0 ? x : i == 2 ? lx : side - half > edge ? side : ux + r + 6 * u + half, below = i == 0 ? y + b + 15 * u : i == 1 ? uy : ly + r + 12 * u;
      at = Math.max(half + edge, Math.min(wide - half - edge, at));
      below = Math.max(tall + edge, Math.min(high - tall - 2 * u, below));
      words[i] = new RectF(at - half, below - tall, at + half, below + tall);
      whole.union(words[i]);
    }
    whole.inset(-2 * u, -2 * u);
    whole.roundOut(box);
    if (!box.intersect(0, 0, (int) wide, (int) high)) box.set(0, 0, 1, 1);
  }

  private static int state(boolean held, int ways) {
    return !held ? REST : ways == (Swipe.UP | Swipe.LEFT) ? BOTH : (ways & Swipe.UP) != 0 ? ABOVE : (ways & Swipe.LEFT) != 0 ? ASIDE : HELD;
  }

  /** The next one that was not painted yet. False: they all were. */
  boolean ahead() {
    for (int i = 0; i < BOTH; i++)
      if (all[i] == null) {
        make(i);
        return true;
      }
    return false;
  }

  void draw(Canvas c, boolean held, int ways, Paint p) {
    int i = state(held, ways);
    if (all[i] == null) make(i);
    p.setAlpha(255);
    c.drawBitmap(all[i], box.left, box.top, p);
  }

  /** Around a button that is down because of the thumb that is on another one. q: its place. */
  static void ring(Canvas c, RectF q, Layout.Key k, float u, Paint p) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(3 * u);
    p.setColor(Ink.LIME);
    if (k.arc != null) {
      float[] a = k.arc;
      float mid = (a[2] + a[3]) / 2 * u, x = a[0] * u, y = a[1] * u;
      RectF o = new RectF(x - mid, y - mid, x + mid, y + mid);
      // Along the middle of it: the angles of Android go down, and the ones of a corner on the left go the other way round.
      float from = a[6] > 0 ? -a[5] : 180 + a[4];
      p.setStrokeCap(Paint.Cap.ROUND);
      c.drawArc(o, from + 6, a[5] - a[4] - 12, false, p);
      p.setStrokeCap(Paint.Cap.BUTT);
    } else {
      q.inset(-3 * u, -3 * u);
      float round = k.kind == Layout.PILL ? q.height() / 2 : q.width() / 2;
      c.drawRoundRect(q, round, round, p);
    }
    p.setStyle(Paint.Style.FILL);
  }

  // ---- One of them ----------------------------------------------------------------------------------------------------

  private void make(int i) {
    Bitmap o = Bitmap.createBitmap(Math.max(1, box.width()), Math.max(1, box.height()), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(o);
    c.translate(-box.left, -box.top);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    boolean over = i == ABOVE || i == BOTH, beside = i == ASIDE || i == BOTH;
    if (i == REST) {
      if (s.up != 0) mark(c, x, y - b - 5 * u, 0, -1, p);
      if (s.left != 0) mark(c, x - a - 5 * u, y, -1, 0, p);
    } else {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3.4f * u);
      p.setColor(Ink.LIME);
      float e = 4 * u, round = Math.min(a, b) + e;
      if (bent != null) ring(c, null, bent, u, p);
      else c.drawRoundRect(new RectF(x - a - e, y - b - e, x + a + e, y + b + e), round, round, p);
      if (s.up != 0) {
        arrow(c, x, y - b - 6 * u, ux, uy + r + 4 * u, over, p);
        ball(c, ux, uy, up, over, p);
      }
      if (s.left != 0) {
        arrow(c, x - a - 6 * u, y, lx + r + 4 * u, ly, beside, p);
        ball(c, lx, ly, left, beside, p);
      }
      for (int n = 0; n < 3; n++) if (words[n] != null) word(c, does[n], words[n], n == 0 || (n == 1 ? over : beside), p);
    }
    all[i] = o;
  }

  /** At rest: that there is somewhere to go to. */
  private void mark(Canvas c, float x, float y, float dx, float dy, Paint p) {
    float n = 7 * u, h = 4.6f * u;
    Path t = new Path();
    t.moveTo(x - dy * n, y - dx * n);
    t.lineTo(x + dx * h, y + dy * h);
    t.lineTo(x + dy * n, y + dx * n);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(5.4f * u);
    p.setColor(0x8c05080d);
    c.drawPath(t, p);
    p.setStrokeWidth(2.8f * u);
    p.setColor(Ink.LIME);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.FILL);
  }

  private void arrow(Canvas c, float x, float y, float tx, float ty, boolean on, Paint p) {
    float far = (float) Math.hypot(tx - x, ty - y);
    if (far < 8 * u) return;
    float dx = (tx - x) / far, dy = (ty - y) / far, n = 6 * u;
    Path t = new Path();
    t.moveTo(x, y);
    t.lineTo(tx, ty);
    t.moveTo(tx - dx * n - dy * n, ty - dy * n - dx * n);
    t.lineTo(tx, ty);
    t.lineTo(tx - dx * n + dy * n, ty - dy * n + dx * n);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(6.4f * u);
    p.setColor(0x9905080d);
    c.drawPath(t, p);
    p.setStrokeWidth(3.2f * u);
    p.setColor(on ? Ink.LIME : 0xffe9eef5);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.FILL);
  }

  /** The other button: its letter, and whether it is down. */
  private void ball(Canvas c, float x, float y, String name, boolean on, Paint p) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(on ? Ink.LIME : BACK);
    c.drawCircle(x, y, r, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.6f * u);
    p.setColor(on ? 0xffffffff : 0xffc3cfdc);
    c.drawCircle(x, y, r - 1.3f * u, p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(on ? Ink.ONLIME : 0xffffffff);
    p.setTypeface(strong);
    p.setTextAlign(Paint.Align.CENTER);
    p.setTextSize(r * .98f);
    c.drawText(name, x, y - (p.ascent() + p.descent()) / 2, p);
  }

  private void write(Paint p) {
    p.setStyle(Paint.Style.FILL);
    p.setTypeface(plain);
    p.setTextAlign(Paint.Align.CENTER);
    p.setTextSize(13 * u);
  }

  private void word(Canvas c, String t, RectF at, boolean on, Paint p) {
    write(p);
    p.setColor(BACK);
    c.drawRoundRect(at, at.height() / 2, at.height() / 2, p);
    p.setColor(on ? Ink.LIME : 0xffe9eef5);
    c.drawText(t, at.centerX(), at.centerY() - (p.ascent() + p.descent()) / 2, p);
  }
}
