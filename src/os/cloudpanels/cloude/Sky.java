package os.cloudpanels.cloude;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.view.View;
import java.io.*;
import java.util.*;

/** The picture of the lock, and the little that moves in it. */
final class Sky extends View {
  /** The hero of the owner's comics, on guard; the fox and the robot reading on a cloud; a picture of the owner. */
  static final int GUARD = 0, CLOUDS = 1, MINE = 2;
  static final String[] NAMES = {T.s("The Guardian"), T.s("In the clouds"), T.s("A picture of mine")};
  private static final String[] HOURS = {"noite", "manha", "dia", "tarde"};
  /** So long after somebody touches the tablet, it rests too. */
  private static final int LIFE = 16000;

  private static Bitmap pic, bits, eyes;
  private static String from = "";
  private String shown = "";

  final int look;
  private final Context c;
  private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), pen = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Matrix m = new Matrix(), q = new Matrix();
  private final Rect cell = new Rect();
  private final RectF r = new RectF();
  private final float density;
  private final boolean still;
  private Bitmap b;
  private LinearGradient over, under;
  private float scale, left, top;
  private long until, born, going;
  /** How dark it is, for what is written over it: 0 as it is, 1 with a code to type. */
  private float dark, dim;
  private Runnable end;
  private float[] rain;
  private int night, visor;

  Sky(Context c, int look, boolean still) {
    super(c);
    this.c = c;
    this.look = look;
    this.still = still;
    density = c.getResources().getDisplayMetrics().density;
    born = SystemClock.uptimeMillis();
    pen.setStrokeCap(Paint.Cap.ROUND);
  }

  static File mine(Context c) {
    return new File(c.getFilesDir(), "tranca.jpg");
  }

  /** Which picture there is to show: the one chosen, or the first when the owner's is not there. */
  static int which(Context c, int look) {
    return look == MINE && !mine(c).isFile() ? GUARD : look;
  }

  static int hour() {
    int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    return h < 5 || h >= 19 ? 0 : h < 8 ? 1 : h < 17 ? 2 : 3;
  }

  /** The file of a picture among the ones of the app. */
  static String file(int look, boolean flat) {
    return "tranca/" + (look == GUARD ? "guardiao" : HOURS[hour()]) + (flat ? "-deitado" : "-pe") + ".webp";
  }

  /** Nobody is looking any more. */
  static void drop() {
    pic = bits = eyes = null;
    from = "";
  }

  private static Bitmap read(Context c, String asset) {
    try (InputStream in = c.getAssets().open(asset)) {
      return BitmapFactory.decodeStream(in);
    } catch (IOException | OutOfMemoryError e) {
      return null;
    }
  }

  private void load(int w, int h) {
    boolean flat = w > h;
    String name = look == MINE ? "minha" + mine(c).lastModified() : file(look, flat);
    shown = name;
    if (!name.equals(from) || pic == null) {
      pic = null;
      from = name;
      if (look == MINE)
        try {
          pic = BitmapFactory.decodeFile(mine(c).getPath());
        } catch (OutOfMemoryError e) {
          pic = null;
        }
      else {
        pic = read(c, name);
        if (pic == null && flat) pic = read(c, file(look, false));
      }
    }
    if (look == CLOUDS && bits == null) {
      bits = read(c, "tranca/cartas.png");
      eyes = read(c, "tranca/olhos.png");
    }
    b = pic;
    if (b == null) return;
    scale = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
    left = (w - b.getWidth() * scale) / 2;
    // What matters is a little above the middle.
    top = (h - b.getHeight() * scale) * (b.getHeight() > b.getWidth() && flat ? .16f : .4f);
    m.setScale(scale, scale);
    m.postTranslate(left, top);
    night = look == CLOUDS && hour() == 0 ? 1 : 0;
    if (look == CLOUDS && b.getWidth() == (flat ? 1024 : 600)) visor = b.getPixel(flat ? 822 : 432, flat ? 311 : 590);
    p.setFilterBitmap(Math.abs(scale - 1) > .001f);
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    if (w > 0 && h > 0) load(w, h);
    int ink = look == GUARD ? 0x04060e : 0x050a1c;
    over = new LinearGradient(0, 0, 0, h * .26f, ink | (look == MINE ? 0x99000000 : 0x8c000000), ink, Shader.TileMode.CLAMP);
    under = new LinearGradient(0, h * .8f, 0, h, ink, ink | 0xd0000000, Shader.TileMode.CLAMP);
    rain = null;
  }

  /** The hour may be another one since the tablet was locked, and the sky with it. */
  void fresh() {
    int w = getWidth(), h = getHeight();
    if (look != CLOUDS || w == 0 || h == 0 || file(look, w > h).equals(shown)) return;
    load(w, h);
    invalidate();
  }

  /** Darker, for figures and stars to be seen over it. */
  void dim(boolean yes, boolean now) {
    dim = yes ? 1 : 0;
    if (now) dark = dim;
    woke();
  }

  void woke() {
    until = SystemClock.uptimeMillis() + LIFE;
    invalidate();
  }

  /** It opens, and then there is nothing left of it. */
  void part(Runnable end) {
    this.end = end;
    going = SystemClock.uptimeMillis();
    invalidate();
  }

  private static float ease(float t) {
    return t < .5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
  }

  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    long now = SystemClock.uptimeMillis();
    if (going > 0) {
      float t = Math.min(1, (now - going) / (look == GUARD ? 430f : 340f));
      if (look == GUARD) slash(c, w, h, t);
      else fade(c, w, h, t);
      if (t < 1) postInvalidateOnAnimation();
      else if (end != null) {
        Runnable r = end;
        end = null;
        post(r);
      }
      return;
    }
    if (dark != dim) {
      dark += Math.signum(dim - dark) * .17f;
      if (Math.abs(dim - dark) < .1f) dark = dim;
    }
    picture(c, w, h, now);
    p.setColor(0xffffffff);
    if (dark < 1) {
      p.setAlpha(Math.round(255 * (1 - dark)));
      p.setShader(over);
      c.drawRect(0, 0, w, h * .26f, p);
      p.setShader(under);
      c.drawRect(0, h * .8f, w, h, p);
      p.setShader(null);
      p.setAlpha(255);
    }
    if (dark > 0) c.drawColor(Ink.alpha(look == GUARD ? 0xff04060e : 0xff050a1c, (look == GUARD ? .72f : .76f) * dark));
    if (dark != dim) postInvalidateOnAnimation();
    else if (!still && now < until && dark < 1 && look != MINE) postInvalidateDelayed(look == GUARD ? 40 : 50);
  }

  private void picture(Canvas c, int w, int h, long now) {
    if (b == null) {
      c.drawColor(look == GUARD ? 0xff0a1226 : 0xff12285a);
      return;
    }
    p.setAlpha(255);
    c.drawBitmap(b, m, p);
    if (dark == 1) return;
    float t = (now - born) / 1000f;
    if (look == GUARD) storm(c, w, h, t);
    else if (look == CLOUDS) cards(c, w > h, t);
  }

  // ---- On guard: rain, lightning and ink ------------------------------------------------------------

  private void storm(Canvas c, int w, int h, float t) {
    if (still) return;
    int n = 44;
    if (rain == null) rain = new float[n * 4];
    for (int i = 0; i < n; i++) {
      // Each drop has its own place, haste and length, always the same.
      float a = luck(i * 12.9898f), z = luck(i * 78.233f), long_ = h * (.035f + .05f * z), fast = h * (1.1f + .9f * z);
      float y = (luck(i * 37.719f) * h * 1.2f + t * fast) % (h * 1.2f) - h * .1f, x = a * w * 1.2f - y * .13f;
      rain[i * 4] = x;
      rain[i * 4 + 1] = y;
      rain[i * 4 + 2] = x + long_ * .13f;
      rain[i * 4 + 3] = y - long_;
    }
    pen.setStrokeWidth(1.3f * density);
    pen.setColor(0x4ab9d4ff);
    c.drawLines(rain, pen);
    // Now and then the sky lights up, twice.
    float x = t % 9.7f;
    if (x > 3.1f && x < 3.62f) {
      float l = x < 3.2f ? 1 : x < 3.28f ? .1f : (3.62f - x) / .34f;
      c.drawColor(Math.round(38 * l) << 24 | 0xcfe4ff);
    }
  }

  private static float luck(float x) {
    double s = Math.sin(x) * 43758.5453;
    return (float) (s - Math.floor(s));
  }

  /** A stroke of ink cuts the screen in two, and the halves go away. */
  private void slash(Canvas c, int w, int h, float t) {
    float cut = Math.min(1, t / .30f), go = t < .26f ? 0 : ease((t - .26f) / .74f), y = h * .5f, d = go * h * .56f, u = density;
    if (b != null) {
      c.save();
      c.clipRect(0, 0, w, y - d);
      c.translate(0, -d);
      p.setAlpha(255);
      c.drawBitmap(b, m, p);
      c.restore();
      c.save();
      c.clipRect(0, y + d, w, h);
      c.translate(0, d);
      c.drawBitmap(b, m, p);
      c.restore();
    }
    float a = 1 - go;
    pen.setColor(Ink.alpha(0xffb4ff3a, .34f * a));
    pen.setStrokeWidth(26 * u * a);
    for (int i = -1; i < 2; i += 2) if (a > 0 && (i < 0 || d > 0)) c.drawLine(0, y + i * d, w * cut, y + i * d, pen);
    pen.setColor(Ink.alpha(0xffe9ffc2, a));
    pen.setStrokeWidth(5 * u * a);
    for (int i = -1; i < 2; i += 2) if (a > 0 && (i < 0 || d > 0)) c.drawLine(0, y + i * d, w * cut, y + i * d, pen);
  }

  // ---- On the cloud: the pictures that fly out of the comic ------------------------------------------

  private static final float[][] CARDS = {{4, -92, -9, .92f}, {44, -166, 11, .80f}, {-12, -224, -14, .66f}, {34, -284, 9, .52f}, {-8, -334, -8, .38f}};

  private void cards(Canvas c, boolean flat, float t) {
    if (bits == null) return;
    // Where the group stands in the picture, as it was drawn.
    float gx = flat ? 700 : 306, gy = flat ? 424 : 706, e = flat ? .90f : .93f;
    p.setFilterBitmap(true);
    p.setColorFilter(night == 0 ? null : new LightingColorFilter(0xeaeeff, 0));
    for (int i = 0; i < CARDS.length; i++) {
      float[] k = CARDS[i];
      float s = e * k[3] / 2 * scale, y = still ? 0 : (float) Math.sin(t * 1.5f + i * 1.3f) * 5, g = still ? 0 : (float) Math.sin(t * 1.1f + i * 2.1f) * 2.4f;
      q.setTranslate(-64, -80);
      q.postRotate(k[2] + g);
      q.postScale(s, s);
      q.postTranslate(left + (gx + k[0] * e) * scale, top + (gy + (k[1] + y) * e) * scale);
      cell.set(i * 128, 0, i * 128 + 128, 160);
      c.save();
      c.concat(q);
      r.set(0, 0, 128, 160);
      c.drawBitmap(bits, cell, r, p);
      c.restore();
    }
    p.setColorFilter(null);
    p.setFilterBitmap(Math.abs(scale - 1) > .001f);
    // The robot blinks.
    float x = t % 4.3f;
    if (!still && visor != 0 && x > 4.05f && x < 4.2f) {
      c.save();
      c.translate(left + (gx + 158 * e) * scale, top + (gy - 132 * e) * scale);
      c.scale(e * scale, e * scale);
      c.rotate(-7);
      pen.setStyle(Paint.Style.FILL);
      pen.setColor(visor);
      r.set(-42.5f, -8.5f, -29.5f, 15.5f);
      c.drawRect(r, pen);
      r.set(-14.5f, -8.5f, -1.5f, 15.5f);
      c.drawRect(r, pen);
      pen.setColor(0xffd9fb84);
      pen.setStrokeWidth(3.6f);
      c.drawLine(-40, 4, -32, 4, pen);
      c.drawLine(-12, 4, -4, 4, pen);
      c.restore();
    }
  }

  /** The fox opens her eyes, and all of it goes up like a mist. */
  private void fade(Canvas c, int w, int h, float t) {
    if (b == null) return;
    float go = ease(Math.max(0, (t - .15f) / .85f)), s = 1 + .07f * go;
    c.save();
    c.scale(s, s, w / 2f, h / 2f);
    int a = Math.round(255 * (1 - go));
    p.setAlpha(a);
    c.drawBitmap(b, m, p);
    if (look == CLOUDS && eyes != null) {
      boolean flat = w > h;
      float gx = flat ? 700 : 306, gy = flat ? 424 : 706, e = flat ? .90f : .93f, z = .535f * e * scale;
      q.setScale(z, z);
      q.postTranslate(left + (gx + (-392 + 410 * .535f) * e) * scale, top + (gy + (-334 + 275 * .535f) * e) * scale);
      p.setFilterBitmap(true);
      c.drawBitmap(eyes, q, p);
    }
    c.restore();
    p.setAlpha(255);
  }
}
