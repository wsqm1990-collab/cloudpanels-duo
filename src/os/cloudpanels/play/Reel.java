package os.cloudpanels.play;

import android.graphics.*;

/** The moving pictures of the lessons. t goes from 0 to 1, over and over; what does not change is painted only once. */
final class Reel {
  static final int[] LONG = {5200, 5600, 5200, 5200, 6400};
  private final Typeface strong, medium;
  private final Paint p = new Paint(7), dots = new Paint(1);
  private final RectF r = new RectF();
  private final Toy toy = new Toy();
  private int w, h, kind = -1;
  private float u, round;
  private Bitmap back;
  private Bitmap[] parts = {};

  Reel(Typeface strong, Typeface medium) {
    this.strong = strong;
    this.medium = medium;
  }

  void draw(Canvas c, int kind, float t, int w, int h, float round) {
    if (w <= 0 || h <= 0) return;
    if (kind != this.kind || w != this.w || h != this.h) {
      this.kind = kind;
      this.w = w;
      this.h = h;
      this.round = round;
      u = Math.min(w / 540f, h / (kind == 4 ? 430f : 560f));
      back = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      scenery(new Canvas(back));
    }
    p.setAlpha(255);
    c.drawBitmap(back, 0, 0, p);
    c.save();
    c.translate(w / 2f, h / 2f);
    c.scale(u, u);
    switch (kind) {
      case 0: shelf(c, t); break;
      case 1: hands(c, t); break;
      case 2: rewind(c, t); break;
      case 4: covers(c, t); break;
      default: bring(c, t);
    }
    c.restore();
  }

  private void shade(Shader s) {
    p.setColor(0xff000000);
    p.setShader(s);
  }

  private void scenery(Canvas c) {
    int[][] sky = {{0xff20304a, 0xff0e1622}, {0xff3a2a5c, 0xff140f22}, {0xff243a6b, 0xff0e1428}, {0xff1f4a4a, 0xff0c1a1e}, {0xff2c2f5e, 0xff0f1226}};
    r.set(0, 0, w, h);
    shade(new LinearGradient(0, 0, w * .3f, h, sky[kind][0], sky[kind][1], Shader.TileMode.CLAMP));
    c.drawRoundRect(r, round, round, p);
    p.setShader(null);
    Path in = new Path();
    in.addRoundRect(r, round, round, Path.Direction.CW);
    c.save();
    c.clipPath(in);
    // Dots of the printed page, larger toward the corner.
    p.setColor(0x12ffffff);
    float step = 17 * u;
    for (int j = 0; j * step < h + step; j++)
      for (int i = 0; i * step < w + step; i++) {
        float d = (float) i * step / w * .6f + (float) j * step / h * .8f - .5f;
        if (d > .05f) c.drawCircle(i * step + (j % 2) * step / 2, j * step, Math.min(.46f, d * .5f) * step, p);
      }
    c.restore();
    c.save();
    c.translate(w / 2f, h / 2f);
    c.scale(u, u);
    float k = Math.max(1, u);
    if (kind == 0) {
      Machine[] m = {Machine.SNES, Machine.NES, Machine.MD, Machine.GB, Machine.GBA, Machine.ATARI};
      parts = new Bitmap[6];
      for (int i = 0; i < 6; i++) parts[i] = cart(m[i], 150, i);
    } else if (kind == 1) {
      parts = new Bitmap[] {console(Skin.ALL[1], strong, medium), lying()};
    } else if (kind == 2) {
      Bitmap[] b = new Bitmap[2];
      for (int i = 0; i < 2; i++) {
        b[i] = Bitmap.createBitmap(130, 130, Bitmap.Config.ARGB_8888);
        Path a = new Path();
        for (int n = 0; n < 2; n++) {
          float x = 12 - (n * 8 - 7.5f);
          a.moveTo(x, 5.5f);
          a.lineTo(x - 7.5f, 12);
          a.lineTo(x, 18.5f);
          a.close();
        }
        Skin.ALL[0].pill(new Canvas(b[i]), 65, 65, 118, 118, "", a, medium, i == 1);
      }
      parts = b;
      screen(c, -230, -205, 460, 322);
    } else if (kind == 4) {
      parts = new Bitmap[12];
    } else {
      parts = new Bitmap[] {cart(Machine.MD, 104, 2), cart(Machine.GB, 104, 3), cart(Machine.NES, 104, 1)};
      tablet(c);
    }
    c.restore();
  }

  private Bitmap cart(Machine m, int side, int face) {
    Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    toy.draw(30 + face * 57, Toy.roof(30 + face * 57 + 52) > Toy.H ? 60 : Toy.roof(30 + face * 57 + 52), face % 3, false, face * 11);
    Bitmap own = Bitmap.createBitmap(Toy.W, Toy.H, Bitmap.Config.ARGB_8888);
    new Canvas(own).drawBitmap(toy.b, 0, 0, null);
    Cart.paint(new Canvas(b), side, side, m, own, "", strong);
    return b;
  }

  /** The frame of a television, or almost. */
  private void screen(Canvas c, float x, float y, float w, float h) {
    r.set(x - 14, y - 14, x + w + 14, y + h + 14);
    p.setColor(0x50000000);
    r.offset(0, 8);
    c.drawRoundRect(r, 24, 24, p);
    r.offset(0, -8);
    p.setColor(0xff080c13);
    c.drawRoundRect(r, 24, 24, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2);
    p.setColor(0x30ffffff);
    c.drawRoundRect(r, 24, 24, p);
    p.setStyle(Paint.Style.FILL);
  }

  private void game(Canvas c, Bitmap b, float x, float y, float w, float h, float round) {
    BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    Matrix m = new Matrix();
    m.setScale(w / b.getWidth(), h / b.getHeight());
    m.postTranslate(x, y);
    s.setLocalMatrix(m);
    dots.setColor(0xff000000);
    dots.setShader(s);
    dots.setFilterBitmap(false);
    r.set(x, y, x + w, y + h);
    c.drawRoundRect(r, round, round, dots);
    dots.setShader(null);
  }

  private static float ease(float t) {
    t = t < 0 ? 0 : t > 1 ? 1 : t;
    return t * t * (3 - 2 * t);
  }

  private static float land(float t) {
    t = t < 0 ? 0 : t > 1 ? 1 : t;
    float s = 1.70158f;
    return (t -= 1) * t * ((s + 1) * t + s) + 1;
  }

  // ---- The shelf fills up ----------------------------------------------------------------------------------------------

  private void shelf(Canvas c, float t) {
    for (int row = 0; row < 2; row++) {
      float y = -20 + row * 214;
      r.set(-248, y, 248, y + 16);
      shade(new LinearGradient(0, y, 0, y + 16, 0xff4a607c, 0xff26354a, Shader.TileMode.CLAMP));
      c.drawRoundRect(r, 5, 5, p);
      p.setShader(null);
      p.setColor(0x50ffffff);
      c.drawRect(-244, y, 244, y + 1.5f, p);
      for (int i = 0; i < 3; i++) {
        int n = row * 3 + i;
        float in = (t - .04f - n * .055f) / .11f, out = ease((t - .93f) / .06f);
        if (in <= 0) continue;
        float up = (1 - land(in)) * 190, jump = n == 1 ? (float) Math.sin(Math.PI * ease((t - .6f) / .16f)) * 34 : 0;
        p.setAlpha(Math.round(255 * ease(in * 1.6f) * (1 - out)));
        float x = -163 + i * 163;
        c.drawBitmap(parts[n], x - 75, y - 150 - up - jump, p);
        p.setAlpha(255);
      }
    }
  }

  // ---- Each one with its cover -------------------------------------------------------------------------------------------

  private static final Machine[] SHOP = {Machine.MD, Machine.SNES, Machine.NES, Machine.GBA, Machine.ATARI, Machine.GB};
  /** Of games that never were: how wide the box is for its height, its three colours and its name. */
  private static final float[] WIDTH = {.7f, 1.36f, .72f, 1, .74f, 1};
  private static final int[][] PRINT = {{0xffff9a3c, 0xffd42a5b, 0xfffff1b8}, {0xff34c6d8, 0xff2247a8, 0xffffffff}, {0xffffd84a, 0xffe2562c, 0xffffffff}, {0xffb06cf0, 0xff3b2391, 0xffffe066}, {0xff5fd38a, 0xff12624f, 0xfffff7d6}, {0xffff7f8f, 0xff8c2050, 0xffffffff}};
  private static final String[] NAMES = {"LUMEN", "TURBO", "PIXEL", "BRISA", "RETRO", "DUO"};

  /** The front of a box: rays, somebody with a cape, and the name in large letters. */
  private Bitmap poster(int n) {
    float a = WIDTH[n];
    int w = Math.round(a >= 1 ? 260 : 260 * a), h = Math.round(w / a);
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    int[] ink = PRINT[n];
    shade(new LinearGradient(0, 0, w * .2f, h, ink[0], ink[1], Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
    p.setShader(null);
    float x = w * .5f, y = h * .64f, far = w + h;
    p.setColor(0x2cffffff);
    for (int i = 0; i < 12; i++) {
      double from = Math.PI * 2 * i / 12 + n, to = from + Math.PI / 12;
      Path ray = new Path();
      ray.moveTo(x, y);
      ray.lineTo(x + far * (float) Math.cos(from), y + far * (float) Math.sin(from));
      ray.lineTo(x + far * (float) Math.cos(to), y + far * (float) Math.sin(to));
      ray.close();
      c.drawPath(ray, p);
    }
    p.setColor(Skin.dark(ink[1], .45f));
    for (int i = 0; i < 9; i++) c.drawRect(w * i / 9f, h * (.86f + .05f * ((i * 5 + n) % 3)), w * (i + 1) / 9f + 1, h, p);
    float side = Math.min(w * .8f, h * .56f);
    p.setColor(0xff000000);
    p.setFilterBitmap(false);
    c.drawBitmap(Toy.hero(n % 3), null, new RectF(x - side / 2, h * .94f - side, x + side / 2, h * .94f), p);
    p.setFilterBitmap(true);
    p.setTypeface(strong);
    p.setTextSkewX(-.16f);
    p.setTextAlign(Paint.Align.CENTER);
    p.setTextSize(100);
    p.setTextSize(Math.min(100 * w * .86f / p.measureText(NAMES[n]), h * .3f));
    float base = h * .08f + p.getTextSize() * .76f;
    p.setColor(Skin.dark(ink[1], .6f));
    p.setStyle(Paint.Style.FILL_AND_STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(p.getTextSize() * .16f);
    c.drawText(NAMES[n], x + 2, base + 3, p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(ink[2]);
    c.drawText(NAMES[n], x, base, p);
    p.setTextSkewX(0);
    p.setTextAlign(Paint.Align.LEFT);
    return b;
  }

  /** The next of them that is not painted yet. One in each picture: a slow tablet does not stop for all of them. */
  private void stock() {
    for (int i = 0; i < 12; i++) {
      if (parts[i] != null) continue;
      if (i < 6) parts[i] = cart(SHOP[i], 156, i);
      else {
        parts[i] = Bitmap.createBitmap(156, 156, Bitmap.Config.ARGB_8888);
        Cart.box(new Canvas(parts[i]), 156, 156, SHOP[i - 6], poster(i - 6), strong);
      }
      return;
    }
  }

  /** They stand with a screen of the game on the label, and one after the other turn into what was in the shops. */
  private void covers(Canvas c, float t) {
    stock();
    for (int row = 0; row < 2; row++) {
      float y = -20 + row * 214;
      r.set(-248, y, 248, y + 16);
      shade(new LinearGradient(0, y, 0, y + 16, 0xff56609c, 0xff2a3166, Shader.TileMode.CLAMP));
      c.drawRoundRect(r, 5, 5, p);
      p.setShader(null);
      p.setColor(0x50ffffff);
      c.drawRect(-244, y, 244, y + 1.5f, p);
      for (int i = 0; i < 3; i++) {
        int n = row * 3 + i;
        float q = ease((t - .1f - n * .075f) / .1f) - ease((t - .92f) / .07f), x = -163 + i * 163, wide = Math.max(.02f, Math.abs(1 - 2 * q)), pop = 1 + .1f * (float) Math.sin(Math.PI * q);
        c.save();
        c.translate(x, y);
        c.scale(wide * pop, pop);
        p.setAlpha(255);
        Bitmap b = parts[q > .5f && parts[n + 6] != null ? n + 6 : n];
        if (b != null) c.drawBitmap(b, -78, -156, p);
        c.restore();
      }
    }
  }

  // ---- Upright and lying down ---------------------------------------------------------------------------------------------

  static final int WIDE = 300, HIGH = 500;
  static final RectF GLASS = new RectF(24, 40, 276, 216);

  /** The tablet as a console: the body, the cross and the buttons, with the hole for the picture. */
  static Bitmap console(Skin s, Typeface strong, Typeface medium) {
    Bitmap b = Bitmap.createBitmap(WIDE, HIGH, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Path in = new Path();
    in.addRoundRect(new RectF(0, 0, WIDE, HIGH), 26, 26, Path.Direction.CW);
    c.clipPath(in);
    s.body(c, WIDE, HIGH, GLASS, .55f, "", medium);
    s.cross(c, 82, 350, 122, 0);
    s.round(c, 196, 368, 60, s.key(Machine.NES, 0, 2), "B", strong, false);
    s.round(c, 252, 336, 60, s.key(Machine.NES, 1, 2), "A", strong, false);
    s.pill(c, 118, 456, 58, 21, "SELECT", null, medium, false);
    s.pill(c, 184, 456, 58, 21, "START", null, medium, false);
    return b;
  }

  private Bitmap lying() {
    Bitmap b = Bitmap.createBitmap(500, 300, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Skin s = Skin.ALL[1];
    s.beam(c, 66, 216, 104, 8, 12);
    s.cross(c, 66, 216, 104, 8);
    s.round(c, 408, 236, 52, 0xffe5352c, "B", strong, false);
    s.halo(c, 454, 200, 52, 52, 14);
    s.round(c, 454, 200, 52, 0xffe5352c, "A", strong, true);
    return b;
  }

  private void hands(Canvas c, float t) {
    // Upright, a turn, lying down, and the turn back.
    float turn = ease((t - .3f) / .12f) - ease((t - .86f) / .12f);
    float at = t * 330;
    int foot = Toy.roof(Math.round(at) + 52);
    float y = foot > Toy.H ? 74 - 14 * (float) Math.abs(Math.sin(t * 40)) : foot;
    toy.draw(at, Math.min(y, 84), foot > Toy.H ? 2 : (int) (t * 46) % 2, false, (int) (t * 170));
    c.save();
    c.rotate(-90 * turn);
    float half = 1 - Math.abs(turn - .5f) * 2;
    c.scale(1 - half * .06f, 1 - half * .06f);
    p.setColor(0x55000000);
    r.set(-150, -240, 150, 264);
    c.drawRoundRect(r, 30, 30, p);
    if (turn < .999f) {
      p.setAlpha(Math.round(255 * (1 - turn)));
      c.drawBitmap(parts[0], -150, -250, p);
      p.setAlpha(255);
    }
    if (turn > .001f) {
      p.setColor(Skin.fade(0xff05070c, turn));
      r.set(-150, -250, 150, 250);
      c.drawRoundRect(r, 26, 26, p);
    }
    c.restore();
    // The picture turns against the tablet, and grows.
    float gw = GLASS.width() + (472 - GLASS.width()) * turn, gh = GLASS.height() + (276 - GLASS.height()) * turn, cy = (GLASS.centerY() - 250) * (1 - turn);
    c.save();
    c.scale(1 - half * .06f, 1 - half * .06f);
    game(c, toy.b, -gw / 2, cy - gh / 2, gw, gh, 6 + 10 * turn);
    if (turn > .5f) {
      p.setAlpha(Math.round(225 * (turn - .5f) * 2));
      c.drawBitmap(parts[1], -250, -150, p);
      p.setAlpha(255);
    }
    c.restore();
  }

  // ---- Back in time ------------------------------------------------------------------------------------------------------------

  /** He runs, jumps late and falls; time goes back; he jumps at the right moment. */
  private void rewind(Canvas c, float t) {
    float at, y;
    int pose;
    boolean back = t > .4f && t < .62f;
    if (t < .4f) {
      at = run(t);
      y = fall(at);
    } else if (back) {
      at = run(.4f - (t - .4f) / .22f * .3f);
      y = fall(at);
    } else {
      at = run(.1f) + (t - .62f) * 520;
      float x = at + 52, j = (x - 74) / 66;
      y = j > 0 && j < 1 ? 84 - 6 * j - (float) Math.sin(Math.PI * j) * 34 : Toy.roof(Math.round(x));
      if (y > Toy.H) y = 78;
    }
    int feet = Toy.roof(Math.round(at) + 52);
    pose = y < Math.min(feet, 90) - 2 || y > 88 ? 2 : Math.floorMod((int) (at / 9), 2);
    toy.draw(at, y, pose, back, (int) (t * 190));
    game(c, toy.b, -230, -205, 460, 322, 10);
    // The button, and the finger on it.
    float down = back ? 1 : 0;
    p.setAlpha(255);
    c.drawBitmap(parts[(int) down], -65, 130, p);
    if (back) {
      p.setColor(0x40c5ef62);
      float q = (t * 9) % 1;
      c.drawCircle(0, 195, 62 + q * 34, p);
    }
    float f = ease((t - .34f) / .06f) - ease((t - .62f) / .06f);
    p.setColor(Skin.fade(0xfff3d3b4, Math.max(0, f)));
    c.save();
    c.translate(20 + (1 - f) * 70, 214 + (1 - f) * 80);
    c.rotate(-24);
    r.set(-21, -12, 21, 150);
    c.drawRoundRect(r, 21, 21, p);
    p.setColor(Skin.fade(0xffffe9d8, Math.max(0, f)));
    r.set(-13, -6, 13, 20);
    c.drawRoundRect(r, 11, 11, p);
    c.restore();
  }

  private static float run(float t) {
    return -52 + 20 + t * 390;
  }

  private static float fall(float at) {
    float x = at + 52;
    return x < 92 ? 84 : Math.min(150, 84 + (x - 92) * (x - 92) * .06f);
  }

  // ---- Where they come from --------------------------------------------------------------------------------------------------------

  private void tablet(Canvas c) {
    r.set(-98, 20, 98, 270);
    p.setColor(0x50000000);
    c.drawRoundRect(new RectF(-98, 30, 98, 280), 22, 22, p);
    p.setColor(0xff0a0f17);
    c.drawRoundRect(r, 22, 22, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2);
    p.setColor(0x40ffffff);
    c.drawRoundRect(r, 22, 22, p);
    p.setStyle(Paint.Style.FILL);
    r.set(-86, 34, 86, 256);
    shade(new LinearGradient(0, 34, 0, 256, 0xff1c2a3d, 0xff0f1824, Shader.TileMode.CLAMP));
    c.drawRoundRect(r, 10, 10, p);
    p.setShader(null);
    for (int i = 0; i < 2; i++) {
      p.setColor(0xff3b4f6a);
      r.set(-78, 138 + i * 98, 78, 145 + i * 98);
      c.drawRoundRect(r, 3, 3, p);
    }
    place(c, -168, -170, 0);
    place(c, 0, -206, 1);
    place(c, 168, -170, 2);
  }

  /** The card, the cloud and the phone. */
  private void place(Canvas c, float x, float y, int which) {
    p.setColor(0x24ffffff);
    c.drawCircle(x, y, 62, p);
    p.setColor(0xfff3f5f8);
    Path a = new Path();
    if (which == 0) {
      a.moveTo(x - 24, y - 32);
      a.lineTo(x + 10, y - 32);
      a.lineTo(x + 26, y - 14);
      a.lineTo(x + 26, y + 32);
      a.lineTo(x - 24, y + 32);
      a.close();
      c.drawPath(a, p);
      p.setColor(0xff1f4a4a);
      for (int i = 0; i < 4; i++) c.drawRect(x - 17 + i * 9, y - 26, x - 12 + i * 9, y - 12, p);
      p.setTypeface(strong);
      p.setTextSize(17);
      p.setTextAlign(Paint.Align.CENTER);
      c.drawText("SD", x + 1, y + 20, p);
    } else if (which == 1) {
      c.drawCircle(x - 18, y + 6, 18, p);
      c.drawCircle(x + 4, y - 9, 25, p);
      c.drawCircle(x + 26, y + 9, 15, p);
      r.set(x - 34, y + 4, x + 38, y + 24);
      c.drawRoundRect(r, 10, 10, p);
      p.setColor(0xffd9272e);
      p.setTypeface(strong);
      p.setTextSize(25);
      p.setTextAlign(Paint.Align.CENTER);
      c.drawText("M", x + 3, y + 12, p);
    } else {
      r.set(x - 19, y - 35, x + 19, y + 35);
      c.drawRoundRect(r, 7, 7, p);
      p.setColor(0xff1f4a4a);
      r.set(x - 14, y - 27, x + 14, y + 23);
      c.drawRoundRect(r, 3, 3, p);
      c.drawCircle(x, y + 29, 3, p);
    }
    p.setTextAlign(Paint.Align.LEFT);
  }

  private void bring(Canvas c, float t) {
    float[][] from = {{-168, -170}, {0, -206}, {168, -170}}, to = {{-40, 138}, {40, 138}, {0, 236}};
    for (int i = 0; i < 3; i++) {
      float q = ease((t - .08f - i * .2f) / .24f), out = ease((t - .92f) / .07f);
      if (q <= 0) continue;
      float x = from[i][0] + (to[i][0] - from[i][0]) * q, y = from[i][1] + (to[i][1] - 32 - from[i][1]) * q - (float) Math.sin(Math.PI * q) * 40, s = .95f - .25f * q;
      c.save();
      c.translate(x, y);
      c.rotate((1 - q) * (i - 1) * 16);
      c.scale(s, s);
      p.setAlpha(Math.round(255 * Math.min(1, q * 5) * (1 - out)));
      c.drawBitmap(parts[i], -52, -58, p);
      p.setAlpha(255);
      c.restore();
    }
  }
}
