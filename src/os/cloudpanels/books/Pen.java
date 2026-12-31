package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import java.util.*;

/** Measures the letters and draws them, in the face that he chose. For one thread at a time: each one has its own. */
final class Pen implements Ruler, Pages.Brush {
  private static final Map<String, Typeface> faces = new HashMap<>();

  /** Face n; bold 1, italic 2. */
  static synchronized Typeface face(Context c, int n, int how) {
    String name = Look.FACES[n] + "-" + (how & 3);
    Typeface t = faces.get(name);
    if (t == null)
      try {
        faces.put(name, t = Typeface.createFromAsset(c.getAssets(), "livros/" + name + (n == 4 ? ".otf" : ".ttf")));
      } catch (RuntimeException e) {
        faces.put(name, t = Typeface.create(Typeface.SERIF, how & 3));
      }
    return t;
  }

  private final Context c;
  private final Volume v;
  private final Look look;
  private final Paint[] paints = new Paint[8];
  private final float[] sizes = new float[8];
  private float[] some = new float[512];
  private final Paint.FontMetrics m = new Paint.FontMetrics();
  private final Paint plain = new Paint(Paint.ANTI_ALIAS_FLAG), film = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
  private final Rect from = new Rect();
  private final RectF to = new RectF();
  /** Where the page is on the canvas. */
  Canvas on;
  float dx, dy;

  Pen(Context c, Volume v, Look look) {
    this.c = c;
    this.v = v;
    this.look = look;
    if (look.dark()) film.setColorFilter(new LightingColorFilter(0xffcccccc, 0));
  }

  private Paint paint(int how, float size) {
    int n = how & (Part.BOLD | Part.ITALIC | Part.MONO);
    Paint p = paints[n];
    if (p == null) {
      p = paints[n] = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
      p.setHinting(Paint.HINTING_OFF);
      p.setTypeface((n & Part.MONO) != 0 ? Typeface.create(Typeface.MONOSPACE, n & 3) : face(c, look.face, n));
    }
    if (sizes[n] != size) {
      sizes[n] = size;
      p.setTextSize((n & Part.MONO) != 0 ? size * .84f : size);
    }
    return p;
  }

  // ---- Measuring ------------------------------------------------------------------------------------------------------

  public void widths(char[] t, int from, int to, int how, float size, float[] out, int at) {
    Paint p = paint(how, size);
    int n = to - from;
    if (at == 0 && out.length >= n) {
      p.getTextWidths(t, from, n, out);
      return;
    }
    if (some.length < n) some = new float[n + n / 2];
    p.getTextWidths(t, from, n, some);
    System.arraycopy(some, 0, out, at, n);
  }

  public float rise(int how, float size) {
    paint(how, size).getFontMetrics(m);
    return -m.ascent;
  }

  public float fall(int how, float size) {
    paint(how, size).getFontMetrics(m);
    return m.descent;
  }

  /** The sides of the pictures that were already asked for: they are the same for every pen. */
  private static final Map<String, int[]> sides = new HashMap<>();
  private static Volume whose;

  public int[] sides(String name) {
    synchronized (sides) {
      if (whose != v) {
        whose = v;
        sides.clear();
      }
      if (sides.containsKey(name)) return sides.get(name);
    }
    int[] s = null;
    try {
      byte[] b = v.picture(name);
      if (b != null) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(b, 0, b.length, o);
        if (o.outWidth > 0 && o.outHeight > 0) s = new int[] {o.outWidth, o.outHeight};
      }
    } catch (Exception | OutOfMemoryError e) {
      s = null;
    }
    synchronized (sides) {
      if (whose == v) sides.put(name, s);
    }
    return s;
  }

  // ---- Drawing ----------------------------------------------------------------------------------------------------------

  private int color(int how) {
    return Look.PAPERS[look.paper][(how & Part.LINK) != 0 ? 3 : 1];
  }

  public void words(char[] t, int from, int to, int how, float size, float x, float y) {
    Paint p = paint(how, size);
    p.setColor(color(how));
    on.drawText(t, from, to - from, dx + x, dy + y, p);
    if ((how & (Part.UNDER | Part.STRIKE)) == 0) return;
    float w = p.measureText(t, from, to - from), thick = Math.max(1, size * .05f);
    plain.setColor(p.getColor());
    if ((how & Part.UNDER) != 0) on.drawRect(dx + x, dy + y + size * .1f, dx + x + w, dy + y + size * .1f + thick, plain);
    if ((how & Part.STRIKE) != 0) on.drawRect(dx + x, dy + y - size * .26f, dx + x + w, dy + y - size * .26f + thick, plain);
  }

  public void picture(Part.Picture p, float x, float y, float w, float h) {
    Bitmap b = bitmap(p.name, Math.round(w), Math.round(h));
    if (b == null) return;
    from.set(0, 0, b.getWidth(), b.getHeight());
    to.set(dx + x, dy + y, dx + x + w, dy + y + h);
    // A drawing without a background would not show on a dark page.
    if (b.hasAlpha() && look.dark()) {
      plain.setColor(0xffdddddd);
      on.drawRect(to, plain);
    }
    on.drawBitmap(b, from, to, film);
  }

  public void rule(float x, float y, float w) {
    plain.setColor(Look.PAPERS[look.paper][2]);
    on.drawRect(dx + x, dy + y, dx + x + w, dy + y + Math.max(1, w / 180), plain);
  }

  public void mark(String s, float x, float y, float size) {
    Paint p = paint(0, size);
    p.setColor(color(0));
    on.drawText(s, dx + x, dy + y, p);
  }

  /** Under the words that he painted. noted: he wrote something about them, and there is a sign of it where they end. */
  void glow(List<float[]> boxes, int color, boolean noted) {
    float d = look.size(1) / 24;
    plain.setColor(Look.GLOWS[look.dark() ? 1 : 0][color & 3]);
    for (float[] b : boxes) {
      to.set(dx + b[0] - 2 * d, dy + b[1], dx + b[2] + 2 * d, dy + b[3]);
      on.drawRoundRect(to, 4 * d, 4 * d, plain);
    }
    if (!noted || boxes.isEmpty()) return;
    float[] b = boxes.get(boxes.size() - 1);
    float x = dx + b[2] + 4 * d, y = dy + b[1] + 2 * d, r = 7.5f * d;
    plain.setColor(Look.PAPERS[look.paper][3]);
    to.set(x - r, y - r, x + r, y + r * .8f);
    on.drawRoundRect(to, 3 * d, 3 * d, plain);
    plain.setColor(Look.PAPERS[look.paper][0]);
    for (int i = -1; i < 2; i += 2) on.drawRect(x - r * .55f, y - r * .1f + i * r * .32f - .7f * d, x + r * (i < 0 ? .55f : .2f), y - r * .1f + i * r * .32f + .7f * d, plain);
  }

  /** A picture of the book, not much larger than what is asked for. */
  Bitmap bitmap(String name, int w, int h) {
    try {
      byte[] b = v.picture(name);
      return b == null ? null : small(b, w, h);
    } catch (Exception | OutOfMemoryError e) {
      return null;
    }
  }

  static Bitmap small(byte[] b, int w, int h) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(b, 0, b.length, o);
    if (o.outWidth < 1) return null;
    int n = 1;
    while (o.outWidth / (n * 2) >= w && o.outHeight / (n * 2) >= h) n *= 2;
    while ((long) (o.outWidth / n) * (o.outHeight / n) > 6000000) n *= 2;
    o.inJustDecodeBounds = false;
    o.inSampleSize = n;
    return BitmapFactory.decodeByteArray(b, 0, b.length, o);
  }
}
