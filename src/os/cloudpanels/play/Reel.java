package os.cloudpanels.play;

import android.graphics.*;

/** The moving pictures of the lessons. t goes from 0 to 1, over and over; what does not change is painted only once. */
final class Reel {
  static final int[] LONG = {5200, 5600, 5200, 5200, 6400, 6200, 7200, 9600, 9000};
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
      u = Math.min(w / 540f, h / (kind >= 4 ? 430f : 560f));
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
      case 5: boxes(c, t); break;
      case 6: air(c, t); break;
      case 7: walk(c, t); break;
      case 8: craft(c, t); break;
      default: bring(c, t);
    }
    c.restore();
  }

  private void shade(Shader s) {
    p.setColor(0xff000000);
    p.setShader(s);
  }

  private void scenery(Canvas c) {
    int[][] sky = {{0xff20304a, 0xff0e1622}, {0xff3a2a5c, 0xff140f22}, {0xff243a6b, 0xff0e1428}, {0xff1f4a4a, 0xff0c1a1e}, {0xff2c2f5e, 0xff0f1226}, {0xff1d4466, 0xff0b1422}, {0xff17424a, 0xff0a161d}, {0xff2b3f6e, 0xff0d1426}, {0xff5a2f3a, 0xff1a0e16}};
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
    } else if (kind == 5) {
      parts = new Bitmap[] {paper("RAR", 0xffb98ae8), paper("7Z", 0xffc6f04d), paper("ZIP", 0xffffb347), disc(), cart(Machine.PS1, 150, 1), cart(Machine.PS1, 150, 3), cart(Machine.PS1, 150, 5)};
      plank(c, 176);
    } else if (kind == 6) {
      parts = new Bitmap[AIR.length * 2 + 6];
      Glass g = new Glass(0xffffb84d);
      for (int i = 0; i < AIR.length; i++)
        for (int on = 0; on < 2; on++) parts[2 * i + on] = glass(g, i, on == 1);
      for (int i = 0; i < 4; i++) {
        // The letters that they were before.
        Bitmap b = Bitmap.createBitmap(70, 70, Bitmap.Config.ARGB_8888);
        Skin.ALL[0].round(new Canvas(b), 35, 35, 62, Skin.ALL[0].key(Machine.SNES, i, 4), new String[] {"Y", "B", "A", "X"}[i], strong, false);
        parts[AIR.length * 2 + i] = b;
      }
      for (int on = 0; on < 2; on++) parts[AIR.length * 2 + 4 + on] = cross(g, 128, on == 1 ? 8 : 0);
      screen(c, -250, -160, 500, 320);
    } else if (kind == 7) {
      Glass g = new Glass(0xffffb84d);
      // The cross, at rest and pressed; the stick, at rest, pushed and all the way; what the thumb pushes, at rest and in use; and the two small ones.
      parts = new Bitmap[] {cross(g, 150, 0), cross(g, 150, 8), ring(g, 146, 0, false), ring(g, 146, 8, false), ring(g, 146, 8, true), knob(g, 146, false), knob(g, 146, true), ring(g, 104, 0, false), knob(g, 104, false), glass(g, 0, false), glass(g, 1, false)};
      screen(c, -250, -160, 500, 320);
    } else if (kind == 8) {
      Glass g = new Glass(0xffffb84d);
      parts = new Bitmap[CRAFT.length * 2 + 1];
      for (int i = 0; i < parts.length; i++) {
        // The letter, and what he makes of it, that of the first one as large as it will be; and the same one when it is pressed.
        int one = Math.min(i / 2, CRAFT.length - 1), size = i == 1 || i == parts.length - 1 ? 112 : 74;
        boolean on = i == parts.length - 1;
        parts[i] = Bitmap.createBitmap(size + 40, size + 40, Bitmap.Config.ARGB_8888);
        Canvas o = new Canvas(parts[i]);
        float m = size / 2f + 20;
        if (on) one = 0;
        if (on) g.halo(o, m, m, size, size, 18);
        g.round(o, m, m, size, i % 2 == 1 || on ? (String) CRAFT[one][1] : "", (String) CRAFT[one][0], "", one == 0 && i > 0, on, strong);
      }
      screen(c, -250, -160, 500, 320);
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

  private void plank(Canvas c, float y) {
    r.set(-248, y, 248, y + 16);
    shade(new LinearGradient(0, y, 0, y + 16, 0xff4a7ba6, 0xff1f4363, Shader.TileMode.CLAMP));
    c.drawRoundRect(r, 5, 5, p);
    p.setShader(null);
    p.setColor(0x50ffffff);
    c.drawRect(-244, y, 244, y + 1.5f, p);
  }

  /** A file that has others inside, with the ending that it has: a sheet with a belt around it. */
  private Bitmap paper(String end, int color) {
    Bitmap b = Bitmap.createBitmap(130, 160, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Path a = new Path();
    a.moveTo(18, 6);
    a.lineTo(88, 6);
    a.lineTo(120, 38);
    a.lineTo(120, 142);
    a.quadTo(120, 154, 108, 154);
    a.lineTo(18, 154);
    a.quadTo(8, 154, 8, 144);
    a.lineTo(8, 16);
    a.quadTo(8, 6, 18, 6);
    a.close();
    shade(new LinearGradient(0, 0, 40, 160, 0xfff4f7fb, 0xffc3cfdd, Shader.TileMode.CLAMP));
    c.drawPath(a, p);
    p.setShader(null);
    Path fold = new Path();
    fold.moveTo(88, 6);
    fold.lineTo(120, 38);
    fold.lineTo(96, 38);
    fold.quadTo(88, 38, 88, 30);
    fold.close();
    p.setColor(0xff93a5b8);
    c.drawPath(fold, p);
    // The teeth of a zipper, from the top to the label.
    p.setColor(0xff8496aa);
    for (int i = 0; i < 9; i++) c.drawRect(i % 2 == 0 ? 40 : 48, 10 + i * 8, i % 2 == 0 ? 48 : 56, 15 + i * 8, p);
    p.setColor(color);
    r.set(0, 88, 130, 130);
    c.drawRoundRect(r, 8, 8, p);
    p.setColor(0x26000000);
    r.set(0, 122, 130, 130);
    c.drawRect(r, p);
    p.setColor(0xff101722);
    p.setTypeface(strong);
    p.setTextSize(30);
    p.setTextAlign(Paint.Align.CENTER);
    c.drawText(end, 65, 119, p);
    p.setTextAlign(Paint.Align.LEFT);
    return b;
  }

  private Bitmap disc() {
    Bitmap b = Bitmap.createBitmap(116, 116, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    p.setColor(0x40000000);
    c.drawCircle(58, 60, 56, p);
    shade(new SweepGradient(58, 58, new int[] {0xffd7dee8, 0xff8fb8e8, 0xffd9c4f0, 0xfff3e6c0, 0xffb9ecd2, 0xffe8edf4, 0xff9fb0c4, 0xffd7dee8}, null));
    c.drawCircle(58, 58, 55, p);
    p.setShader(null);
    p.setColor(0x55ffffff);
    c.drawCircle(58, 58, 24, p);
    p.setColor(0xff28364a);
    c.drawCircle(58, 58, 9, p);
    return b;
  }

  /** From each file comes the disc that was in it, and it ends in its box on the shelf. */
  private void boxes(Canvas c, float t) {
    float end = 1 - ease((t - .93f) / .06f);
    for (int i = 0; i < 3; i++) {
      float s = .05f + i * .27f, up = ease((t - s) / .07f) - ease((t - s - .2f) / .07f), q = ease((t - s - .06f) / .15f), full = ease((t - s - .2f) / .06f) * end, x = -163 + i * 163;
      // The place that waits for it.
      p.setColor(0x26ffffff);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2.5f);
      r.set(x - 64, 54, x + 64, 172);
      c.drawRoundRect(r, 8, 8, p);
      p.setStyle(Paint.Style.FILL);
      c.save();
      c.translate(x, -108 - 14 * up);
      c.scale(1 + .07f * up, 1 + .07f * up);
      p.setAlpha(q > 0 && end > 0 ? 255 - Math.round(105 * q * end) : 255);
      c.drawBitmap(parts[i], -65, -80, p);
      p.setAlpha(255);
      c.restore();
      if (q > 0 && full < 1 && end > 0) {
        c.save();
        c.translate(x + 26 * (float) Math.sin(Math.PI * q), -150 + 266 * q - 40 * (float) Math.sin(Math.PI * q));
        c.rotate(t * 1500);
        float k = .82f + .18f * q;
        c.scale(k, k);
        p.setAlpha(Math.round(255 * Math.min(1, q * 6) * end * (1 - full * .6f)));
        c.drawBitmap(parts[3], -58, -58, p);
        p.setAlpha(255);
        c.restore();
      }
      if (full > 0) {
        float pop = 1 + .09f * (float) Math.sin(Math.PI * full);
        c.save();
        c.translate(x, 176);
        c.scale(pop, pop);
        p.setAlpha(Math.round(255 * full));
        c.drawBitmap(parts[4 + i], -75, -138, p);
        p.setAlpha(255);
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

  // ---- The buttons of one game ---------------------------------------------------------------------------------------------------

  /** The drawing of each one, where it is, how large, and from which letter it came. */
  private static final Object[][] AIR = {{"jump", 172f, 62f, 84f, 1}, {"sword", 92f, 78f, 58f, 0}, {"magic", 110f, 4f, 58f, 3}, {"bag", 176f, -24f, 58f, 2}};

  private Bitmap glass(Glass g, int i, boolean on) {
    float size = (Float) AIR[i][3];
    int side = Math.round(size) + 40;
    Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    if (on) g.halo(c, side / 2f, side / 2f, size, size, 18);
    g.round(c, side / 2f, side / 2f, size, (String) AIR[i][0], "", "", i == 0, on, strong);
    return b;
  }

  private static Bitmap cross(Glass g, float size, int held) {
    int side = Math.round(size) + 40;
    Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    if (held != 0) g.beam(c, side / 2f, side / 2f, size, held, 18);
    g.cross(c, side / 2f, side / 2f, size, held);
    return b;
  }

  private static Bitmap ring(Glass g, float size, int held, boolean far) {
    int side = Math.round(size) + 10;
    Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    g.ring(new Canvas(b), side / 2f, side / 2f, size, held, false, far);
    return b;
  }

  private static Bitmap knob(Glass g, float size, boolean on) {
    float wide = size * Glass.KNOB;
    int side = Math.round(wide * 1.3f) + 6;
    Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    g.knob(new Canvas(b), side / 2f, side / 2f, wide, on, "");
    return b;
  }

  private void put(Canvas c, Bitmap b, float x, float y, float alpha) {
    p.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alpha))));
    c.drawBitmap(b, x - b.getWidth() / 2f, y - b.getHeight() / 2f, p);
  }

  /** The three ways to walk, one after the other: the cross; the stick, a little for slowly and all the way for running; and the two of them. */
  private void walk(Canvas c, float t) {
    float a = 1 - ease((t - .29f) / .04f), b = ease((t - .29f) / .04f) * (1 - ease((t - .71f) / .04f)), both = ease((t - .71f) / .04f) * (1 - ease((t - .97f) / .03f));
    a += ease((t - .97f) / .03f);
    // How far the stick is pushed, and how far he has gone until now.
    float lean = .42f * ease((t - .37f) / .03f) + .58f * ease((t - .53f) / .03f) - ease((t - .67f) / .02f);
    boolean press = t > .06f && t < .26f || t > .79f && t < .95f;
    float at = 260 * (Math.min(.26f, Math.max(.06f, t)) - .06f) + 150 * (Math.min(.53f, Math.max(.37f, t)) - .37f) + 620 * (Math.min(.68f, Math.max(.53f, t)) - .53f) + 260 * (Math.min(.95f, Math.max(.79f, t)) - .79f);
    boolean goes = press || t > .37f && t < .68f, runs = t > .54f && t < .68f;
    int foot = Toy.roof(Math.round(at) + 52);
    toy.draw(at, foot > Toy.H ? 84 : foot, goes ? (int) (t * (runs ? 170 : t < .53f && t > .37f ? 40 : 75)) % 2 : 0, false, (int) (t * 200));
    game(c, toy.b, -250, -160, 500, 320, 12);
    float x = -188, y = 100; // Large, and out of the way of who walks.
    put(c, parts[press ? 1 : 0], x, y, a);
    put(c, parts[lean > .7f ? 4 : lean > .1f ? 3 : 2], x, y, b);
    put(c, parts[lean > .1f ? 6 : 5], x + 36 * lean, y, b);
    put(c, parts[press ? 1 : 0], x, y - 12, both);
    put(c, parts[7], x + 97, y + 52, both);
    put(c, parts[8], x + 97, y + 52, both);
    put(c, parts[9], 184, 92, 1);
    put(c, parts[10], 98, 112, 1);
    p.setAlpha(255);
  }

  // ---- The controller that he makes ------------------------------------------------------------------------------------------------

  /** The letter, the drawing that he gives it, and where it was. */
  private static final Object[][] CRAFT = {{"A", "punch", 34f, 98f}, {"B", "jump", 108f, 66f}, {"C", "sword", 182f, 34f}};

  /** A finger touches a letter, and it is a drawing; takes it to another place; two fingers make it larger; and so with the others. */
  private void craft(Canvas c, float t) {
    float play = ease((t - .84f) / .03f) * (1 - ease((t - .975f) / .02f)), at = 150 + 330 * Math.max(0, Math.min(.98f, t) - .85f);
    boolean hit = t > .87f && t < .90f || t > .93f && t < .96f;
    int foot = Toy.roof(Math.round(at) + 52);
    toy.draw(at, foot > Toy.H ? 84 : foot, play > .5f ? (int) (t * 90) % 2 : 0, false, (int) (150 + (play > 0 ? t * 200 : 0)));
    game(c, toy.b, -250, -160, 500, 320, 12);
    if (play < 1) {
      p.setColor(Skin.fade(0xff0b0f18, .45f * (1 - play)));
      r.set(-250, -160, 250, 160);
      c.drawRoundRect(r, 12, 12, p);
      p.setColor(0xff000000);
    }
    float drag = ease((t - .22f) / .14f), grow = ease((t - .42f) / .12f);
    float[] turn = {ease((t - .09f) / .07f), ease((t - .63f) / .07f), ease((t - .76f) / .07f)};
    float back = ease((t - .975f) / .02f);
    for (int i = 0; i < CRAFT.length; i++) {
      float x = (Float) CRAFT[i][2], y = (Float) CRAFT[i][3], k = turn[i] * (1 - back), size = 1;
      if (i == 0) {
        x += (150 - x) * drag * (1 - back);
        y += (92 - y) * drag * (1 - back);
      } else {
        // They make room for the one that comes.
        x += (i == 1 ? -76 : -30) * drag * (1 - back);
        y += (i == 1 ? 34 : -36) * drag * (1 - back);
      }
      boolean drawn = k > .5f;
      Bitmap b = parts[drawn ? i == 0 && hit ? parts.length - 1 : 2 * i + 1 : 2 * i];
      if (i == 0 && drawn) size = (74 + 38 * grow) / 112;
      float wide = Math.max(.03f, Math.abs((float) Math.cos(k * Math.PI))) * size * (1 + .12f * (float) Math.sin(k * Math.PI)), high = size * (1 + .12f * (float) Math.sin(k * Math.PI));
      r.set(x - b.getWidth() / 2f * wide, y - b.getHeight() / 2f * high, x + b.getWidth() / 2f * wide, y + b.getHeight() / 2f * high);
      c.drawBitmap(b, null, r, p);
      // The fingers.
      float on = i == 0 ? tap(t, .04f, .11f) + tap(t, .19f, .38f) : tap(t, i == 1 ? .59f : .72f, i == 1 ? .66f : .79f);
      if (on > 0) finger(c, x + 4, y + 6, on);
      if (i == 0 && t > .39f && t < .58f) {
        float d = 26 + 30 * grow, a = tap(t, .39f, .58f);
        finger(c, x - d, y + d * .5f, a);
        finger(c, x + d, y - d * .5f, a);
      }
    }
  }

  /** From 0 to 1 and back, between a and b of the film. */
  private static float tap(float t, float a, float b) {
    return Math.max(0, Math.min(1, Math.min((t - a) / .025f, (b - t) / .025f)));
  }

  private void finger(Canvas c, float x, float y, float on) {
    p.setColor(Skin.fade(0xffffffff, .38f * on));
    c.drawCircle(x, y, 21, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(3.4f);
    p.setColor(Skin.fade(0xffc5ef62, on));
    c.drawCircle(x, y, 21, p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xff000000);
  }

  /** The letters of the console become what they do in this game, and go around the thumb; and then he plays with them. */
  private void air(Canvas c, float t) {
    float at = t * 430, jump = 0;
    boolean pressed = false;
    for (float j : new float[] {.6f, .82f}) {
      float k = (t - j) / .1f;
      if (k > 0 && k < 1) jump = (float) Math.sin(k * Math.PI);
      pressed |= t > j - .012f && t < j + .06f;
    }
    int foot = Toy.roof(Math.round(at) + 52);
    float y = foot > Toy.H ? 84 : foot;
    toy.draw(at, y - 26 * jump, jump > .05f ? 2 : (int) (t * 60) % 2, false, (int) (t * 200));
    game(c, toy.b, -250, -160, 500, 320, 12);
    float walk = ease((t - .44f) / .07f);
    int n = AIR.length * 2;
    float x0 = -168, y0 = 62;
    put(c, parts[walk > .5f ? n + 5 : n + 4], x0, y0, .35f + .65f * walk);
    p.setAlpha(255);
    float[][] was = {{128, 40}, {166, 78}, {204, 40}, {166, 2}};
    for (int i = 0; i < AIR.length; i++) {
      // One after the other: the letter goes away, and the drawing comes where the thumb wants it.
      float k = ease((t - .2f - i * .045f) / .13f), x = (Float) AIR[i][1], q = (Float) AIR[i][2];
      int letter = (Integer) AIR[i][4];
      float px = was[letter][0] + (x - was[letter][0]) * k, py = was[letter][1] + (q - was[letter][1]) * k;
      if (k < 1) {
        p.setAlpha(Math.round(255 * (1 - k)));
        c.drawBitmap(parts[n + letter], px - 35, py - 35, p);
      }
      if (k <= 0) continue;
      Bitmap b = parts[2 * i + (i == 0 && pressed ? 1 : 0)];
      float grow = .6f + .4f * land((t - .2f - i * .045f) / .16f);
      p.setAlpha(Math.round(255 * k));
      r.set(px - b.getWidth() / 2f * grow, py - b.getHeight() / 2f * grow, px + b.getWidth() / 2f * grow, py + b.getHeight() / 2f * grow);
      c.drawBitmap(b, null, r, p);
    }
    p.setAlpha(255);
    // The spark that does it.
    float k = (t - .14f) / .24f;
    if (k <= 0 || k >= 1) return;
    float sx = 60 + 170 * k, sy = 90 - 120 * (float) Math.sin(k * 2.6f), a = (float) Math.sin(k * Math.PI);
    p.setColor(Skin.fade(0xffffe9b0, a));
    for (int i = 0; i < 3; i++) {
      float z = (i == 0 ? 17 : 8) * a, zx = sx + (i == 1 ? -20 : i == 2 ? 17 : 0), zy = sy + (i == 1 ? 15 : i == 2 ? 20 : 0);
      Path s = new Path();
      s.moveTo(zx, zy - z);
      s.quadTo(zx, zy, zx + z, zy);
      s.quadTo(zx, zy, zx, zy + z);
      s.quadTo(zx, zy, zx - z, zy);
      s.quadTo(zx, zy, zx, zy - z);
      c.drawPath(s, p);
    }
    p.setColor(0xff000000);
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
