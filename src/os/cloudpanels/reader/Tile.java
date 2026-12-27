package os.cloudpanels.reader;

import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import java.util.*;

/**
 * A comic on a shelf, drawn in one go: its cover (or, until there is one, a plain one with its name),
 * how far it was read, whether it is saved here, and its name below.
 */
final class Tile extends View implements Covers.Frame {
  private static final int[][] INKS = {
    {0xff2f4b7c, 0xff182643}, {0xff6b3551, 0xff331a2e}, {0xff2d6a5f, 0xff12332f},
    {0xff7a4b2b, 0xff3a2214}, {0xff4d3f7e, 0xff241d43}, {0xff3d6378, 0xff1a2e3b}
  };
  private final Home a;
  private final boolean bare;
  private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF frame = new RectF(), other = new RectF();
  private final Matrix fit = new Matrix();
  private Book book;
  private Bitmap pic;
  private BitmapShader shader;
  private String[] name = {}, big = {};
  private String note = "";
  private float read;
  private boolean done, fav, saved;
  private int percent = -1;
  private LinearGradient plain;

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
    setContentDescription(b.title + ". " + note);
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
    read = p.started() ? Math.min(1, (p.page + 1f) / Math.max(1, p.total)) : 0;
    String node = book.remote != null ? book.remote.node : null;
    saved = node != null && Saver.has(a, node);
    int before = percent;
    percent = node == null || saved ? -1 : Saver.percent(node);
    if (before != percent) invalidate();
  }

  private volatile boolean gone;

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
    setMeasuredDimension(width, bare ? MeasureSpec.getSize(h) : width * 3 / 2 + a.dp(62));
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
    int w = getWidth(), h = coverHeight(w), r = a.dp(9);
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
    if (fav) badge(c, a.dp(17), a.dp(17), "★", 0xffffd166);
    if (saved) arrow(c, w - a.dp(17), a.dp(17));
    if (done) {
      paint.setColor(0xb0081422);
      c.drawRoundRect(frame, r, r, paint);
      badge(c, w / 2f, h / 2f, "✓", Home.LIME);
    } else if (read > 0) {
      float y = h - a.dp(11);
      other.set(a.dp(8), y, w - a.dp(8), y + a.dp(5));
      paint.setColor(0xc0081422);
      c.drawRoundRect(other, a.dp(3), a.dp(3), paint);
      other.right = other.left + Math.max(a.dp(5), other.width() * read);
      paint.setColor(Home.LIME);
      c.drawRoundRect(other, a.dp(3), a.dp(3), paint);
    }
    if (percent >= 0) ring(c, w / 2f, h / 2f);
    if (isPressed()) {
      paint.setColor(0x40c5f659);
      c.drawRoundRect(frame, r, r, paint);
    }
    if (bare) return;
    paint.setTypeface(a.bold);
    paint.setTextSize(a.dp(14));
    if (name.length == 0) name = wrap(book.title, w, 2);
    paint.setColor(Home.INK);
    float y = h + a.dp(18);
    for (String s : name) {
      c.drawText(s, 0, y, paint);
      y += a.dp(17);
    }
    paint.setTypeface(a.regular);
    paint.setTextSize(a.dp(12));
    paint.setColor(Home.SOFT);
    c.drawText(clip(note, w), 0, y, paint);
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
    c.drawRect(a.dp(9), 0, a.dp(11), h, paint);
    int pad = a.dp(20);
    paint.setTypeface(a.bold);
    paint.setTextSize(Math.min(a.dp(17), w / 8f));
    if (big.length == 0) big = wrap(book.title, w - pad - a.dp(10), bare ? 4 : 5);
    paint.setColor(0xe6ffffff);
    float line = paint.getTextSize() * 1.2f, y = h * .42f - line * (big.length - 1) / 2;
    for (String s : big) {
      c.drawText(s, pad, y, paint);
      y += line;
    }
    paint.setTextSize(a.dp(11));
    paint.setColor(0x99ffffff);
    c.drawText(book.ext.toUpperCase(Locale.US), pad, h - a.dp(20), paint);
  }

  private void badge(Canvas c, float x, float y, String sign, int color) {
    paint.setColor(0xd9081422);
    c.drawCircle(x, y, a.dp(12), paint);
    paint.setColor(color);
    paint.setTypeface(Typeface.DEFAULT_BOLD);
    paint.setTextSize(a.dp(15));
    paint.setTextAlign(Paint.Align.CENTER);
    c.drawText(sign, x, y + a.dp(5), paint);
    paint.setTextAlign(Paint.Align.LEFT);
  }

  /** Saved on the tablet. */
  private void arrow(Canvas c, float x, float y) {
    paint.setColor(Home.LIME);
    c.drawCircle(x, y, a.dp(12), paint);
    paint.setColor(Home.BLACK);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(a.dp(2));
    paint.setStrokeCap(Paint.Cap.ROUND);
    float u = a.dp(5);
    c.drawLine(x, y - u, x, y + u * .5f, paint);
    c.drawLine(x - u * .7f, y - u * .1f, x, y + u * .6f, paint);
    c.drawLine(x + u * .7f, y - u * .1f, x, y + u * .6f, paint);
    c.drawLine(x - u, y + u * 1.15f, x + u, y + u * 1.15f, paint);
    paint.setStyle(Paint.Style.FILL);
  }

  /** On its way to the tablet. */
  private void ring(Canvas c, float x, float y) {
    float r = a.dp(27);
    paint.setColor(0xd9081422);
    c.drawCircle(x, y, r + a.dp(5), paint);
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeCap(Paint.Cap.BUTT);
    paint.setStrokeWidth(a.dp(4));
    paint.setColor(0xff38506a);
    c.drawCircle(x, y, r, paint);
    paint.setColor(Home.LIME);
    other.set(x - r, y - r, x + r, y + r);
    c.drawArc(other, -90, 3.6f * percent, false, paint);
    paint.setStyle(Paint.Style.FILL);
    paint.setTypeface(a.bold);
    paint.setTextSize(a.dp(14));
    paint.setTextAlign(Paint.Align.CENTER);
    paint.setColor(Home.INK);
    c.drawText(percent + "%", x, y + a.dp(5), paint);
    paint.setTextAlign(Paint.Align.LEFT);
  }

  private String clip(String s, float room) {
    if (paint.measureText(s) <= room) return s;
    int n = paint.breakText(s, true, room - paint.measureText("…"), null);
    return s.substring(0, Math.max(0, n)).trim() + "…";
  }

  /** At most so many lines, broken between words. */
  private String[] wrap(String s, float room, int most) {
    List<String> out = new ArrayList<>();
    String left = s.trim();
    while (!left.isEmpty()) {
      if (out.size() == most - 1 || paint.measureText(left) <= room) {
        out.add(clip(left, room));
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
