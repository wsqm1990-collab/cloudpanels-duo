package os.cloudpanels.play;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;
import java.util.*;

/**
 * A console as it was: its controller, from photos of a real one, and what its picture was seen on, with the place of everything that is
 * pressed. The middle of each controller is shorter than it was, for the buttons to have the size of the thumbs. What is here comes ready in
 * assets/retro (cenas.txt says where each thing is).
 */
final class Scene {
  /** One thing that is pressed: where the finger finds it, and where its pictures are among the others, at rest and pressed. */
  static final class Part {
    final String id, kind;
    final float x, y, w, h;
    /** The middle of the picture, that is not always the one of the button: some are under the body, or have their name beside them. */
    final float px, py;
    final Rect up, down;
    /** One that goes around a corner: the middle of the circle, from where to where it is, and from which angle to which, and to which side. Null: it is not so. */
    float[] arc;

    Part(String[] l) {
      id = l[1];
      kind = l[2];
      x = f(l[3]);
      y = f(l[4]);
      w = f(l[5]);
      h = f(l[6]);
      up = rect(l, 7);
      px = f(l[11]);
      py = f(l[12]);
      down = l.length > 16 ? rect(l, 13) : null;
    }

    private static Rect rect(String[] l, int at) {
      int x = Integer.parseInt(l[at]), y = Integer.parseInt(l[at + 1]);
      return new Rect(x, y, x + Integer.parseInt(l[at + 2]), y + Integer.parseInt(l[at + 3]));
    }
  }

  private static float f(String s) {
    return Float.parseFloat(s);
  }

  final String name;
  final int wide, high;
  /** Where the picture of the game goes, and where its name is lit. Null: nowhere. */
  RectF picture = new RectF(), sign;
  /** What the picture was seen on: a television, the glass of an arcade, or the one of a console of the hand. */
  String glass = "";
  final List<Part> parts = new ArrayList<>();
  /** Where there is room for the buttons that he makes: the middle and how wide. */
  final List<float[]> rooms = new ArrayList<>();
  private Bitmap body, sheet;

  private Scene(String name, int wide, int high) {
    this.name = name;
    this.wide = wide;
    this.high = high;
  }

  Part part(String id) {
    for (Part p : parts) if (p.id.equals(id)) return p;
    return null;
  }

  // ---- Which one ---------------------------------------------------------------------------------------------------

  /** six: the controller of the Mega Drive with more buttons. tall: a game of an arcade whose screen stood up. */
  static String which(Machine m, boolean land, boolean six, boolean tall) {
    String side = land ? "-deitado" : "-pe";
    return m == Machine.MD ? (six ? "md6" : "md3") + side : m == Machine.MAME ? "mame" + side + (tall ? "-alto" : "") : m.id + side;
  }

  private static Map<String, Scene> all;

  static synchronized Scene of(AssetManager a, String name) {
    if (all == null)
      try (BufferedReader in = new BufferedReader(new InputStreamReader(a.open("retro/cenas.txt"), "UTF-8"))) {
        Map<String, Scene> l = new HashMap<>();
        Scene s = null;
        for (String t; (t = in.readLine()) != null; ) {
          String[] x = t.split(" ");
          switch (x[0]) {
            case "cena": l.put(x[1], s = new Scene(x[1], Integer.parseInt(x[2]), Integer.parseInt(x[3]))); break;
            case "imagem": s.picture = new RectF(f(x[1]), f(x[2]), f(x[3]), f(x[4])); break;
            case "letreiro": s.sign = new RectF(f(x[1]), f(x[2]), f(x[3]), f(x[4])); break;
            case "filtro": s.glass = x[1]; break;
            case "tecla": s.parts.add(new Part(x)); break;
            case "arco": {
              float[] v = new float[x.length - 2];
              for (int i = 0; i < v.length; i++) v[i] = f(x[i + 2]);
              s.part(x[1]).arc = v;
              break;
            }
            case "vaga": s.rooms.add(new float[] {f(x[1]), f(x[2]), f(x[3])}); break;
            default: // What is said to people.
          }
        }
        all = l;
      } catch (IOException | RuntimeException e) {
        android.util.Log.e("duo", "cenas", e);
        return null;
      }
    return all.get(name);
  }

  // ---- Its pictures -------------------------------------------------------------------------------------------------

  /** Brings them from the app: a tenth of a second on this tablet. title: what is lit above the screen of an arcade. False: they are not there, or there is no memory. */
  synchronized boolean load(AssetManager a, String title, Typeface face) {
    if (body != null) return true;
    try {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inMutable = sign != null;
      try (InputStream in = a.open("retro/" + name + ".webp")) {
        body = BitmapFactory.decodeStream(in, null, o);
      }
      try (InputStream in = a.open("retro/" + name + "-pecas.webp")) {
        sheet = BitmapFactory.decodeStream(in);
      }
      if (sign != null && body != null) lit(new Canvas(body), title, face);
    } catch (IOException | OutOfMemoryError e) {
      android.util.Log.w("duo", "cena", e);
      body = null;
    }
    if (body == null || sheet == null) drop();
    return body != null;
  }

  synchronized void drop() {
    body = sheet = null;
  }

  /** Everything that does not move, with the hole where the picture goes. */
  Bitmap body() {
    return body;
  }

  /** The name of the game on the lit panel, as large as it fits. */
  private void lit(Canvas c, String title, Typeface face) {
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
  synchronized Bitmap picture(Part q, boolean pressed, float k) {
    Rect r = pressed && q.down != null ? q.down : q.up;
    if (sheet == null) return null;
    Bitmap b = Bitmap.createBitmap(sheet, r.left, r.top, r.width(), r.height());
    return Math.abs(k - 1) < .004f ? b : Bitmap.createScaledBitmap(b, Math.max(1, Math.round(b.getWidth() * k)), Math.max(1, Math.round(b.getHeight() * k)), true);
  }

  /** The cross, sinking on the side where the thumb is: up 1, down 2, left 4, right 8. */
  Bitmap cross(Part q, int held, float k) {
    Bitmap b = picture(q, false, k);
    if (b == null || held == 0) return b;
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
  void lever(Canvas c, Part q, float x, float y, float dx, float dy, float k, Paint p) {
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
          for (Part x : s.parts) {
            float pw = x.up.width() / 2f, ph = x.up.height() / 2f;
            c.drawBitmap(t, new Rect(x.up.left / 2, x.up.top / 2, x.up.right / 2, x.up.bottom / 2), new RectF(x.px / 2 - pw / 2, x.py / 2 - ph / 2, x.px / 2 + pw / 2, x.py / 2 + ph / 2), p);
          }
        }
      if (s.sign != null) {
        c.scale(.5f, .5f);
        s.lit(c, title, face);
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
    Scene s = of(a, which(m, false, false, game != null && game.getHeight() > game.getWidth()));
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
