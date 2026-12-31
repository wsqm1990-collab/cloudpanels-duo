package os.cloudpanels.books;

import android.graphics.*;
import android.text.*;
import android.view.*;
import os.cloudpanels.cloude.*;

/** One book on the shelf: its cover, what it is called, and how much of it was read. */
final class Spine extends View {
  private final Cabinet a;
  private final Kit k;
  private final float d;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private final RectF r = new RectF();
  private final Path clip = new Path();
  Book b;
  /** The height of the cover against its width. */
  static final float TALL = 1.5f;
  private StaticLayout title;
  private String said = "";
  private int wide;
  private boolean pressed;

  Spine(Cabinet a) {
    super(a);
    this.a = a;
    k = a.k;
    d = k.density;
    setOnClickListener(v -> {
      if (b != null) a.tapped(b);
    });
    setOnLongClickListener(v -> {
      if (b == null) return false;
      a.about(b);
      return true;
    });
  }

  void set(Book b) {
    this.b = b;
    setVisibility(b == null ? INVISIBLE : VISIBLE);
    again();
  }

  void again() {
    if (b == null) return;
    said = b.title;
    title = null;
    int per = a.books.percent(b);
    setContentDescription(
        b.title + ". " + (b.author.isEmpty() ? "" : b.author + ". ") + (per >= 0 ? T.s("Coming from MEGA: {0}%", per) : b.ended ? T.s("Read~4") : b.done > 0 ? T.s("{0}% read", Math.max(1, b.done / 100)) : b.here() ? T.s("On the tablet") : T.s("In MEGA")));
    invalidate();
  }

  static int height(float d, int w) {
    return Math.round(w * TALL + 66 * d);
  }

  protected void onMeasure(int w, int h) {
    int x = MeasureSpec.getSize(w);
    setMeasuredDimension(x, height(d, x));
  }

  protected void drawableStateChanged() {
    super.drawableStateChanged();
    boolean now = isPressed();
    if (now != pressed) {
      pressed = now;
      invalidate();
    }
  }

  protected void onDraw(Canvas c) {
    if (b == null) return;
    int w = getWidth(), h = Math.round(w * TALL);
    if (w != wide) {
      wide = w;
      clip.rewind();
      r.set(0, 0, w, h);
      clip.addRoundRect(r, 5 * d, 5 * d, Path.Direction.CW);
    }
    Bitmap face = a.jackets.get(b, w, h);
    r.set(0, 0, w, h);
    if (face == null) {
      p.setColor(Ink.RAISED);
      c.drawRoundRect(r, 5 * d, 5 * d, p);
    } else {
      p.setColor(0xffffffff);
      BitmapShader s = new BitmapShader(face, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
      p.setShader(s);
      c.drawRoundRect(r, 5 * d, 5 * d, p);
      p.setShader(null);
    }
    int per = a.books.percent(b);
    if (per >= 0) {
      // On its way: dark, with a ring that closes.
      p.setColor(0xb80a1018);
      c.drawRoundRect(r, 5 * d, 5 * d, p);
      float x = w / 2f, y = h / 2f, q = Math.min(26 * d, w * .22f);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(4 * d);
      p.setColor(0x44ffffff);
      c.drawCircle(x, y, q, p);
      p.setColor(Ink.LIME);
      r.set(x - q, y - q, x + q, y + q);
      c.drawArc(r, -90, 3.6f * Math.max(3, per), false, p);
      p.setStyle(Paint.Style.FILL);
      t.setTypeface(k.semi);
      t.setTextSize(13 * d);
      t.setColor(Ink.TEXT);
      t.setTextAlign(Paint.Align.CENTER);
      c.drawText(per + "%", x, y + 4.6f * d, t);
      t.setTextAlign(Paint.Align.LEFT);
    } else {
      if (b.ended) tag(c, T.s("Read~4"), h, 0xffe9edf2, 0xff101823);
      else if (b.done > 0 || b.read > 0) tag(c, Math.max(1, b.done / 100) + "%", h, Ink.LIME, 0xff101823);
      if (!b.here()) badge(c, w - 17 * d, 17 * d, "cloud", Ink.TEXT);
    }
    if (b.loved) badge(c, 17 * d, 17 * d, "heart", 0xffff8f86);
    if (!b.shut.isEmpty()) badge(c, 17 * d, (b.loved ? 45 : 17) * d, "lock", 0xffffd27a);
    if (pressed) {
      r.set(0, 0, w, h);
      p.setColor(0x33ffffff);
      c.drawRoundRect(r, 5 * d, 5 * d, p);
    }
    // What it is called, and who wrote it.
    if (title == null) {
      t.setTypeface(k.medium);
      t.setTextSize(13.5f * d);
      TextPaint own = new TextPaint(t);
      own.setColor(Ink.TEXT);
      title = lines(said, own, w, 2);
    }
    c.save();
    c.translate(0, h + 8 * d);
    title.draw(c);
    c.restore();
    if (!b.author.isEmpty()) {
      t.setTypeface(k.regular);
      t.setTextSize(12 * d);
      t.setColor(Ink.MUTED);
      c.drawText(TextUtils.ellipsize(b.author, t, w, TextUtils.TruncateAt.END).toString(), 0, h + 8 * d + title.getHeight() + 14 * d, t);
    }
  }

  private static StaticLayout lines(String s, TextPaint p, int w, int most) {
    StaticLayout l = new StaticLayout(s, p, w, Layout.Alignment.ALIGN_NORMAL, 1.04f, 0, false);
    if (l.getLineCount() <= most) return l;
    int from = l.getLineStart(most - 1);
    CharSequence last = TextUtils.ellipsize(s.substring(from).trim(), p, w, TextUtils.TruncateAt.END);
    return new StaticLayout(s.substring(0, from) + last, p, w, Layout.Alignment.ALIGN_NORMAL, 1.04f, 0, false);
  }

  private void tag(Canvas c, String s, int h, int back, int ink) {
    t.setTypeface(k.semi);
    t.setTextSize(11.5f * d);
    float w = t.measureText(s) + 14 * d;
    r.set(7 * d, h - 27 * d, 7 * d + w, h - 7 * d);
    p.setColor(back);
    c.drawRoundRect(r, 6 * d, 6 * d, p);
    t.setColor(ink);
    c.drawText(s, 14 * d, h - 13 * d, t);
  }

  private final java.util.Map<String, Ink.Glyph> glyphs = new java.util.HashMap<>();

  private void badge(Canvas c, float x, float y, String icon, int ink) {
    p.setColor(0xc40a1018);
    c.drawCircle(x, y, 12.5f * d, p);
    Ink.Glyph g = glyphs.get(icon);
    if (g == null) glyphs.put(icon, g = k.glyph(icon, 15, ink));
    int q = Math.round(7.5f * d);
    g.setBounds(Math.round(x) - q, Math.round(y) - q, Math.round(x) + q, Math.round(y) + q);
    g.draw(c);
  }
}
