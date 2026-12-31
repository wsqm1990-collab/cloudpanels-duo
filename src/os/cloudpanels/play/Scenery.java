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

  /** Brings it from the app: a tenth of a second on this tablet. Null: it is not there, or there is no memory. */
  static Scenery load(AssetManager a, Scene scene) {
    if (scene == null) return null;
    try {
      Bitmap body, sheet;
      try (InputStream in = a.open("retro/" + scene.name + ".webp")) {
        body = BitmapFactory.decodeStream(in);
      }
      try (InputStream in = a.open("retro/" + scene.name + "-pecas.webp")) {
        sheet = BitmapFactory.decodeStream(in);
      }
      return body == null || sheet == null ? null : new Scenery(scene, body, sheet);
    } catch (IOException | OutOfMemoryError e) {
      android.util.Log.w("duo", "cena", e);
      return null;
    }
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

  // ---- Small, for the shelf and the lessons -----------------------------------------------------------------------------

  /** One of them with everything that is pressed, half as large. game: what is on its screen. Null: only the hole. Null: there is no memory for it. */
  static Bitmap half(AssetManager a, Scene s, Bitmap game) {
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
  static Bitmap seen(AssetManager a, Machine m, Bitmap game) {
    Scene s = Scene.of(a, Scene.which(m, false, false));
    return s == null ? null : round(half(a, s, game == null ? Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888) : game), Math.round((s.picture.bottom + (m == Machine.GBA ? 84 : 44)) / 2), 12);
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
