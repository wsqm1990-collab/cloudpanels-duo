package os.cloudpanels.reader;

import android.graphics.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.T;

/**
 * A comic on a shelf, drawn in one go: its cover (or, until there is one, a plain one with its name),
 * how far it was read, whether it is saved here, and its name below.
 */
final class Tile extends View implements Covers.Frame {
  static final int[][] INKS = {
    {0xff3e4933, 0xff202f2b}, {0xff2f4b7c, 0xff182643}, {0xff6b3551, 0xff331a2e},
    {0xff7a4b2b, 0xff3a2214}, {0xff4d3f7e, 0xff241d43}, {0xff3d6378, 0xff1a2e3b}
  };
  static final int UNDER = 94;
  private final Home a;
  private final boolean bare;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF frame = new RectF(), other = new RectF();
  private final Matrix fit = new Matrix();
  private Book book;
  private Bitmap pic;
  private BitmapShader shader;
  private String[] name = {}, big = {};
  private String note = "", where = "";
  private float read, downX, downY;
  private boolean done, fav, later, saved;
  private int percent = -1;
  private LinearGradient plain;
  private volatile boolean gone;
  /** Its number in a reading order. */
  int number;
  boolean picking, picked;

  /** bare: only the cover. */
  Tile(Home a, boolean bare) {
    super(a);
    this.a = a;
    this.bare = bare;
    setFocusable(true);
    setClickable(true);
  }

  Book book() {
    return book;
  }

  void show(Book b, String note) {
    boolean same = book != null && book.id.equals(b.id);
    book = b;
    this.note = note;
    if (!same) {
      pic = null;
      shader = null;
      plain = null;
      name = big = new String[0];
    }
    refresh();
    if (pic == null) {
      Bitmap hit = a.covers.get(b, this);
      if (hit != null) cover(hit);
    }
    invalidate();
  }

  /** Only what changes while it stays on the screen. */
  void refresh() {
    if (book == null) return;
    Places.Place p = a.places.get(book.id);
    done = p.done;
    fav = p.fav;
    later = p.later;
    read = p.part();
    where = p.started() ? T.s("Page {0}{1}", p.page + 1, p.total > 0 ? " / " + p.total : "") : "";
    setContentDescription(book.title + ". " + (where.isEmpty() ? note : where));
    String node = book.remote != null ? book.remote.node : null;
    saved = node == null || Saver.has(a, node);
    int before = percent;
    percent = saved ? -1 : Saver.percent(node);
    if (before != percent) invalidate();
  }

  /** The three dots beside the name were touched, not the comic. */
  boolean more() {
    int w = getWidth();
    return !bare && downY > coverHeight(w) && downX > w - a.dp(46);
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
      downX = e.getX();
      downY = e.getY();
    }
    return super.onTouchEvent(e);
  }

  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    gone = false;
  }

  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    gone = true;
  }

  public boolean wants(String id) {
    Book b = book;
    return b != null && b.id.equals(id) && !gone;
  }

  public void cover(Bitmap b) {
    pic = b;
    shader = null;
    invalidate();
  }

  private int coverHeight(int w) {
    return bare ? getMeasuredHeight() : w * 3 / 2;
  }

  protected void onMeasure(int w, int h) {
    int width = MeasureSpec.getSize(w);
    setMeasuredDimension(width, bare ? MeasureSpec.getSize(h) : width * 3 / 2 + a.dp(UNDER));
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    name = big = new String[0];
    shader = null;
    plain = null;
  }

  protected void drawableStateChanged() {
    super.drawableStateChanged();
    invalidate();
  }

  protected void onDraw(Canvas c) {
    if (book == null) return;
    int w = getWidth(), h = coverHeight(w), r = a.dp(6);
    frame.set(0, 0, w, h);
    paint.setStyle(Paint.Style.FILL);
    paint.setAlpha(255);
    if (pic != null) {
      if (shader == null) {
        shader = new BitmapShader(pic, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float s = Math.max(w / (float) pic.getWidth(), h / (float) pic.getHeight());
        fit.setScale(s, s);
        fit.postTranslate((w - pic.getWidth() * s) / 2, (h - pic.getHeight() * s) * .25f);
        shader.setLocalMatrix(fit);
      }
      paint.setColor(0xffffffff);
      paint.setShader(shader);
      c.drawRoundRect(frame, r, r, paint);
      paint.setShader(null);
    } else plain(c, w, h, r);
    if (done) {
      paint.setColor(0x960e151f);
      c.drawRoundRect(frame, r, r, paint);
    }
    // In the corners: what kind of file, a favourite, its place in an order.
    paint.setTypeface(a.bold);
    String kind = book.ext.toUpperCase(Locale.US);
    paint.setTextSize(a.dp(10));
    float tw = paint.measureText(kind);
    other.set(w - tw - a.dp(19), h - a.dp(28), w - a.dp(7), h - a.dp(8));
    paint.setColor(0xc0071017);
    c.drawRoundRect(other, a.dp(4), a.dp(4), paint);
    paint.setColor(0xe6f1f5f9);
    c.drawText(kind, other.left + a.dp(6), other.bottom - a.dp(6.3f), paint);
    float left = a.dp(7);
    if (done) left = pill(c, left, T.s("READ"), Ink.LIME, Ink.ONLIME);
    else if (number > 0) left = pill(c, left, number + "º", 0xe6071017, Ink.LIME);
    if (fav || later) sign(c, w - a.dp(17), a.dp(17), fav ? "heart" : "reading");
    if (percent >= 0) ring(c, w / 2f, h / 2f);
    if (picking) {
      paint.setColor(picked ? Ink.LIME : 0xcc0e151f);
      c.drawCircle(a.dp(20), a.dp(20), a.dp(13), paint);
      paint.setStyle(Paint.Style.STROKE);
      paint.setStrokeWidth(a.dp(2));
      paint.setColor(picked ? Ink.LIME : 0xffffffff);
      c.drawCircle(a.dp(20), a.dp(20), a.dp(13), paint);
      if (picked) {
        c.drawRoundRect(frame, r, r, paint);
        paint.setColor(Ink.ONLIME);
        icon(c, "check", a.dp(20), a.dp(20), a.dp(18));
      }
      paint.setStyle(Paint.Style.FILL);
    }
    if (isPressed()) {
      paint.setColor(0x38c5ef62);
      c.drawRoundRect(frame, r, r, paint);
    }
    if (bare) return;
    under(c, w, h);
  }

  private void under(Canvas c, int w, int h) {
    paint.setTypeface(a.bold);
    paint.setTextSize(a.dp(14));
    if (name.length == 0) name = wrap(book.title, w - a.dp(22), 2);
    paint.setColor(Ink.TEXT);
    float y = h + a.dp(21);
    for (String s : name) {
      c.drawText(s, 0, y, paint);
      y += a.dp(18);
    }
    paint.setColor(Ink.DIM);
    for (int i = 0; i < 3; i++) c.drawCircle(w - a.dp(3), h + a.dp(11 + 5 * i), a.dp(1.7f), paint);
    paint.setTypeface(a.regular);
    paint.setTextSize(a.dp(12));
    paint.setColor(Ink.MUTED);
    if (read > 0 && !done) {
      y -= a.dp(3);
      other.set(0, y, w, y + a.dp(3));
      paint.setColor(0xff354152);
      c.drawRoundRect(other, a.dp(1.5f), a.dp(1.5f), paint);
      other.right = Math.max(a.dp(5), w * read);
      paint.setColor(Ink.LIME);
      c.drawRoundRect(other, a.dp(1.5f), a.dp(1.5f), paint);
      paint.setColor(Ink.MUTED);
      c.drawText(clip(where, w), 0, y + a.dp(19), paint);
      return;
    }
    c.drawText(clip(note, w), 0, y, paint);
    if (saved && book.remote != null) {
      paint.setTypeface(a.bold);
      paint.setColor(Ink.LIME);
      paint.setStyle(Paint.Style.STROKE);
      icon(c, "check", a.dp(6), y + a.dp(13), a.dp(13));
      paint.setStyle(Paint.Style.FILL);
      c.drawText(T.s("On the device"), a.dp(16), y + a.dp(17), paint);
    }
  }

  private void icon(Canvas c, String name, float x, float y, float side) {
    paint.setStrokeCap(Paint.Cap.ROUND);
    paint.setStrokeJoin(Paint.Join.ROUND);
    paint.setStrokeWidth(2.4f);
    c.save();
    c.translate(x - side / 2, y - side / 2);
    c.scale(side / 24, side / 24);
    c.drawPath(Ink.icon(name), paint);
    c.restore();
  }

  private float pill(Canvas c, float x, String s, int fill, int ink) {
    paint.setTypeface(a.bold);
    paint.setTextSize(a.dp(10.5f));
    float w = paint.measureText(s) + a.dp(12);
    other.set(x, a.dp(7), x + w, a.dp(26));
    paint.setColor(fill);
    c.drawRoundRect(other, a.dp(4), a.dp(4), paint);
    paint.setColor(ink);
    c.drawText(s, x + a.dp(6), a.dp(20.5f), paint);
    return other.right + a.dp(5);
  }

  private void sign(Canvas c, float x, float y, String icon) {
    paint.setColor(0xd9071017);
    c.drawCircle(x, y, a.dp(12), paint);
    paint.setColor(icon.equals("heart") ? 0xffff919d : Ink.SKY);
    paint.setStyle(Paint.Style.FILL_AND_STROKE);
    icon(c, icon, x, y, a.dp(14));
    paint.setStyle(Paint.Style.FILL);
  }

  /** Until the cover is here: a book of its own colour with the name on it. */
  private void plain(Canvas c, int w, int h, int r) {
    if (plain == null) {
      int[] ink = INKS[(book.id.hashCode() & 0x7fffffff) % INKS.length];
      plain = new LinearGradient(0, 0, w, h, ink[0], ink[1], Shader.TileMode.CLAMP);
    }
    paint.setColor(0xffffffff);
    paint.setShader(plain);
    c.drawRoundRect(frame, r, r, paint);
    paint.setShader(null);
    paint.setColor(0x22ffffff);
    c.drawRect(a.dp(9), 0, a.dp(10), h, paint);
    int pad = a.dp(19);
    paint.setTypeface(a.bold);
    paint.setTextSize(Math.min(a.dp(17), w / 8f));
    if (big.length == 0) big = wrap(book.title, w - pad - a.dp(10), bare ? 4 : 5);
    paint.setColor(0xe6ffffff);
    float line = paint.getTextSize() * 1.2f, y = h * .42f - line * (big.length - 1) / 2;
    for (String s : big) {
      c.drawText(s, pad, y, paint);
      y += line;
    }
  }

  /** On its way to the tablet. */
  private void ring(Canvas c, float x, float y) {
    float r = a.dp(27);
    paint.setColor(0xd9071017);
    c.drawCircle(x, y, r + a.dp(5), paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeCap(Paint.Cap.BUTT);
    paint.setStrokeWidth(a.dp(4));
    paint.setColor(0xff38465a);
    c.drawCircle(x, y, r, paint);
    paint.setColor(Ink.LIME);
    other.set(x - r, y - r, x + r, y + r);
    c.drawArc(other, -90, 3.6f * percent, false, paint);
    paint.setStyle(Paint.Style.FILL);
    paint.setTypeface(a.bold);
    paint.setTextSize(a.dp(14));
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setColor(Ink.TEXT);
    c.drawText(percent + "%", x, y + a.dp(5), paint);
    paint.setTextAlign(Paint.Align.LEFT);
  }

  private String clip(String s, float room) {
    return clip(paint, s, room);
  }

  static String clip(Paint paint, String s, float room) {
    if (paint.measureText(s) <= room) return s;
    int n = paint.breakText(s, true, room - paint.measureText("…"), null);
    return s.substring(0, Math.max(0, n)).trim() + "…";
  }

  private String[] wrap(String s, float room, int most) {
    return wrap(paint, s, room, most);
  }

  /** At most so many lines, broken between words. */
  static String[] wrap(Paint paint, String s, float room, int most) {
    List<String> out = new ArrayList<>();
    String left = s.trim();
    while (!left.isEmpty()) {
      if (out.size() == most - 1 || paint.measureText(left) <= room) {
        out.add(clip(paint, left, room));
        break;
      }
      int n = Math.max(1, paint.breakText(left, true, room, null)), cut = left.lastIndexOf(' ', n);
      if (cut <= 0) cut = n;
      out.add(left.substring(0, cut).trim());
      left = left.substring(cut).trim();
    }
    return out.toArray(new String[0]);
  }
}
