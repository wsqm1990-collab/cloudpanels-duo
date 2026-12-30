package os.cloudpanels.play;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;

/** What is seen of a scene: everything that does not move, and the pictures of what is pressed, at rest and pressed. */
final class Scenery {
  final Scene scene;
  /** Everything that does not move, with the hole where the picture goes. */
  final Bitmap body;
  private final Bitmap sheet;

  private Scenery(Scene scene, Bitmap body, Bitmap sheet) {
    this.scene = scene;
    this.body = body;
    this.sheet = sheet;
  }

  /** Brings it from the app: a tenth of a second on this tablet. title: what is lit above the screen of an arcade. Null: it is not there, or there is no memory. */
  static Scenery load(AssetManager a, Scene scene, String title, Typeface face) {
    if (scene == null) return null;
    try {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inMutable = scene.sign != null;
      Bitmap body, sheet;
      try (InputStream in = a.open("retro/" + scene.name + ".webp")) {
        body = BitmapFactory.decodeStream(in, null, o);
      }
      try (InputStream in = a.open("retro/" + scene.name + "-pecas.webp")) {
        sheet = BitmapFactory.decodeStream(in);
      }
      if (body == null || sheet == null) return null;
      if (scene.sign != null) lit(new Canvas(body), scene.sign, title, face);
      return new Scenery(scene, body, sheet);
    } catch (IOException | OutOfMemoryError e) {
      android.util.Log.w("duo", "cena", e);
      return null;
    }
  }

  /** The name of the game on the lit panel, as large as it fits. */
  private static void lit(Canvas c, RectF sign, String title, Typeface face) {
    if (title.isEmpty()) return;
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    p.setTypeface(face);
    p.setTextAlign(Paint.Align.CENTER);
    String s = title.toUpperCase(os.cloudpanels.cloude.T.locale);
    float most = sign.width() - 40, size = sign.height() * .62f;
    p.setTextSize(size);
    if (p.measureText(s) > most) p.setTextSize(size = Math.max(sign.height() * .3f, size * most / p.measureText(s)));
    while (s.length() > 4 && p.measureText(s) > most) s = s.substring(0, s.length() - 2).trim() + "…";
    Rect r = new Rect();
    p.getTextBounds("H", 0, 1, r);
    float x = sign.centerX(), y = sign.centerY() + r.height() / 2f;
    // The light behind the letters, a dark edge, and the letters.
    p.setMaskFilter(new BlurMaskFilter(size * .28f, BlurMaskFilter.Blur.NORMAL));
    p.setColor(0xb0ffd9f2);
    c.drawText(s, x, y, p);
    p.setMaskFilter(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(size * .17f);
    p.setColor(0xff2a0a3c);
    c.drawText(s, x, y + size * .03f, p);
    p.setStyle(Paint.Style.FILL);
    p.setShader(new LinearGradient(0, y - r.height(), 0, y, 0xffffffff, 0xffffe27a, Shader.TileMode.CLAMP));
    c.drawText(s, x, y, p);
  }

  /** The picture of one of them, k times as large. */
  Bitmap picture(Scene.Part q, boolean pressed, float k) {
    Rect r = pressed && q.down != null ? q.down : q.up;
    Bitmap b = Bitmap.createBitmap(sheet, r.left, r.top, r.width(), r.height());
    return Math.abs(k - 1) < .004f ? b : Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
  }

  /** The cross, sinking on the side where the thumb is: up 1, down 2, left 4, right 8. */
  Bitmap cross(Scene.Part q, int held, float k) {
    Bitmap b = picture(q, false, k);
    if (held == 0) return b;
    int w = b.getWidth(), h = b.getHeight();
    float dx = (held >> 3 & 1) - (held >> 2 & 1), dy = (held >> 1 & 1) - (held & 1), n = (float) Math.hypot(dx, dy);
    if (n == 0) return b;
    dx /= n;
    dy /= n;
    Bitmap o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(o);
    float[] from = {0, 0, w, 0, w, h, 0, h}, to = new float[8];
    for (int i = 0; i < 4; i++) {
      // The side that goes down is farther from the eye, and the other one comes up.
      float x = from[2 * i] - w / 2f, y = from[2 * i + 1] - h / 2f, deep = (x * dx + y * dy) / (w * .7071f), far = 1 - .05f * deep;
      to[2 * i] = w / 2f + x * far + dx * 1.5f * k;
      to[2 * i + 1] = h / 2f + y * far + dy * 1.5f * k;
    }
    Matrix m = new Matrix();
    m.setPolyToPoly(from, 0, to, 0, 4);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    c.drawBitmap(b, m, p);
    p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
    float r = w * .48f;
    p.setShader(new LinearGradient(w / 2f - dx * r, h / 2f - dy * r, w / 2f + dx * r, h / 2f + dy * r, new int[] {0x22ffffff, 0x00000000, 0x86000000}, new float[] {0, .42f, 1}, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
    return o;
  }

  private Bitmap ball;
  private float size;

  /** The stick of an arcade, leaning so much to each side: the shaft that comes out of the panel, and the ball at the end of it. */
  void lever(Canvas c, Scene.Part q, float x, float y, float dx, float dy, float k, Paint p) {
    if (ball == null || size != k) {
      ball = picture(q, false, k);
      size = k;
    }
    if (ball == null) return;
    float bx = x + dx, by = y + dy, r = ball.getWidth() / 2f;
    Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Its shadow falls on the panel, to the side where the light does not come from.
    t.setShader(new RadialGradient(bx + r * .25f + dx * .2f, by + r * .42f + dy * .2f, r * 1.25f, new int[] {0x99000000, 0x60000000, 0x00000000}, new float[] {0, .6f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(bx + r * .25f + dx * .2f, by + r * .42f + dy * .2f, r * 1.25f, t);
    float far = (float) Math.hypot(dx, dy);
    if (far > 1) {
      float nx = -dy / far, ny = dx / far, half = 6.5f * k;
      t.setShader(new LinearGradient(x - nx * half, y - ny * half, x + nx * half, y + ny * half, new int[] {0xff54575d, 0xfff2f4f7, 0xff7d8087, 0xff2c2e33}, new float[] {0, .35f, .7f, 1}, Shader.TileMode.CLAMP));
      t.setStrokeWidth(2 * half);
      t.setStrokeCap(Paint.Cap.ROUND);
      c.drawLine(x, y, bx, by, t);
    }
    c.drawBitmap(ball, bx - r, by - ball.getHeight() / 2f, p);
  }

  // ---- Small, for the shelf and the lessons -----------------------------------------------------------------------------

  /** One of them with everything that is pressed, half as large. game: what is on its screen. Null: only the hole. Null: there is no memory for it. */
  static Bitmap half(AssetManager a, Scene s, Bitmap game, String title, Typeface face) {
    if (s == null) return null;
    try {
      int w = s.wide / 2, h = s.high / 2;
      Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(b);
      Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
      if (game != null) {
        c.drawColor(0xff050608);
        c.drawBitmap(game, null, new RectF(s.picture.left / 2, s.picture.top / 2, s.picture.right / 2, s.picture.bottom / 2), p);
      }
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inSampleSize = 2;
      for (int i = 0; i < 2; i++)
        try (InputStream in = a.open("retro/" + s.name + (i == 0 ? "" : "-pecas") + ".webp")) {
          Bitmap t = BitmapFactory.decodeStream(in, null, o);
          if (t == null) return null;
          if (i == 0) {
            c.drawBitmap(t, null, new RectF(0, 0, w, h), p);
            continue;
          }
          for (Scene.Part x : s.parts) {
            float pw = x.up.width() / 2f, ph = x.up.height() / 2f;
            c.drawBitmap(t, new Rect(x.up.left / 2, x.up.top / 2, x.up.right / 2, x.up.bottom / 2), new RectF(x.px / 2 - pw / 2, x.py / 2 - ph / 2, x.px / 2 + pw / 2, x.py / 2 + ph / 2), p);
          }
        }
      if (s.sign != null) {
        c.scale(.5f, .5f);
        lit(c, s.sign, title, face);
      }
      return b;
    } catch (IOException | OutOfMemoryError e) {
      android.util.Log.w("duo", "cena", e);
      return null;
    }
  }

  /** Its upper part, so high, with round corners. */
  static Bitmap round(Bitmap b, int high, float round) {
    if (b == null) return null;
    Bitmap r = Bitmap.createBitmap(b.getWidth(), high, Bitmap.Config.ARGB_8888);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    p.setShader(new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
    new Canvas(r).drawRoundRect(new RectF(0, 0, b.getWidth(), high), round, round, p);
    return r;
  }

  /** Only what the picture was seen on, with a game in it. */
  static Bitmap seen(AssetManager a, Machine m, Bitmap game, String title, Typeface face) {
    Scene s = Scene.of(a, Scene.which(m, false, false, game != null && game.getHeight() > game.getWidth()));
    return s == null ? null : round(half(a, s, game == null ? Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888) : game, title, face), Math.round((s.picture.bottom + (m == Machine.GBA ? 84 : 44)) / 2), 12);
  }

  // ---- The photos of the shelf ----------------------------------------------------------------------------------------

  /** The console itself. Null: there is no memory for it now. */
  static Bitmap photo(AssetManager a, Machine m) {
    try (InputStream in = a.open("retro/foto-" + m.id + ".webp")) {
      return BitmapFactory.decodeStream(in);
    } catch (IOException | OutOfMemoryError e) {
      android.util.Log.w("duo", "foto", e);
      return null;
    }
  }
}
