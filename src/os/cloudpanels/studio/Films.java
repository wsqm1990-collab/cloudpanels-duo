package os.cloudpanels.studio;

import android.graphics.*;

/** The small films of the tutorial, drawn frame by frame. t goes from 0 to 1 and starts over. */
final class Films {
  private static final int LIME = 0xffc6f65a, INK = 0xff0a1728, NIGHT = 0xff091422;
  private final Typeface bold;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF r = new RectF();
  private final Path path = new Path();

  Films(Typeface bold) {
    this.bold = bold;
  }

  /** In a frame w by h. What matters fits 100 by 92 in the middle. round: of the frame's corners. */
  void draw(Canvas c, int kind, float t, float w, float h, float round) {
    float u = Math.min(w / 100, h / 92);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xff0e2034);
    r.set(0, 0, w, h);
    c.drawRoundRect(r, round, round, p);
    c.save();
    c.translate((w - 100 * u) / 2, (h - 92 * u) / 2);
    c.scale(u, u);
    float[] at = {6, 9, 92, 14, 12, 82, 90, 74, 50, 4, 96, 46, 4, 44};
    for (int i = 0; i < at.length; i += 2) {
      p.setColor(i % 4 == 0 ? 0x66c6f65a : 0x55ffffff);
      c.drawCircle(at[i], at[i + 1], .55f, p);
    }
    if (kind == 0) doors(c, t);
    if (kind == 1) hold(c, t);
    if (kind == 2) cloud(c, t);
    if (kind == 3) turn(c, t);
    if (kind == 4) both(c, t);
    if (kind == 5) sketch(c, t);
    if (kind == 6) start(c, t);
    c.restore();
  }

  // ---- Pieces -------------------------------------------------------------------------

  private void box(Canvas c, float x, float y, float w, float h, float round, int color) {
    p.setStyle(Paint.Style.FILL);
    p.setColor(color);
    r.set(x, y, x + w, y + h);
    c.drawRoundRect(r, round, round, p);
  }

  private void line(Canvas c, int color, float width) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(width);
    p.setColor(color);
    c.drawPath(path, p);
    p.setStyle(Paint.Style.FILL);
  }

  private void word(Canvas c, String t, float x, float y, float size, int color, boolean middle) {
    p.setStyle(Paint.Style.FILL);
    p.setTypeface(bold);
    p.setTextSize(size);
    p.setColor(color);
    p.setTextAlign(middle ? Paint.Align.CENTER : Paint.Align.LEFT);
    c.drawText(t, x, y, p);
    p.setTextAlign(Paint.Align.LEFT);
  }

  private void tablet(Canvas c, float x, float y, float w, float h) {
    box(c, x - 3.4f, y - 5.2f, w + 6.8f, h + 12.1f, 4.8f, INK);
    box(c, x - 2.6f, y - 4.4f, w + 5.2f, h + 10.5f, 4, 0xfff1f3ee);
    box(c, x, y, w, h, 1.2f, NIGHT);
    box(c, x + w / 2 - 3.4f, y + h + 1.8f, 6.8f, 2.4f, 1.2f, 0xffc9d0cc);
    box(c, x + w / 2 - 2.4f, y - 2.7f, 4.8f, .8f, .4f, 0xffc9d0cc);
  }

  /** The two big buttons of the first screen. */
  private void home(Canvas c, float x, float y, float w, float h, int lit) {
    float g = 2, b = (h - 3 * g) / 2;
    box(c, x + g, y + g, w - 2 * g, b, 2.4f, lit == 0 ? 0xff3a6c9e : 0xff27496b);
    box(c, x + g, y + 2 * g + b, w - 2 * g, b, 2.4f, lit == 1 ? 0xffe5835a : 0xffb9633f);
    book(c, x + 6, y + g + 5);
    brush(c, x + 13.5f, y + 2 * g + b + 12.5f);
    word(c, "Ler", x + g + 3.5f, y + g + b - 4, 7, 0xffffffff, false);
    word(c, "Desenhar", x + g + 3.5f, y + 2 * g + 2 * b - 4, 5.4f, 0xffffffff, false);
  }

  private void book(Canvas c, float x, float y) {
    box(c, x - .7f, y - .7f, 14.4f, 10.4f, 1.2f, INK);
    box(c, x, y, 6.2f, 9, .7f, LIME);
    box(c, x + 6.8f, y, 6.2f, 9, .7f, 0xffe7f7c0);
    box(c, x + 1, y + 1.2f, 4.2f, 3, .4f, 0xff5c8d1f);
    box(c, x + 1, y + 5, 4.2f, 2.6f, .4f, 0xff5c8d1f);
    box(c, x + 7.8f, y + 1.2f, 4.2f, 1.4f, .4f, 0xff86a552);
    box(c, x + 7.8f, y + 3.4f, 4.2f, 4.2f, .4f, 0xff86a552);
  }

  private void brush(Canvas c, float x, float y) {
    c.save();
    c.rotate(42, x, y);
    box(c, x - 1.8f, y - 10.6f, 3.6f, 12.6f, 1.4f, INK);
    box(c, x - 1.1f, y - 9.9f, 2.2f, 9.6f, .8f, 0xffffe1bf);
    box(c, x - 1.2f, y - .8f, 2.4f, 2, .3f, 0xffdfe6ea);
    path.rewind();
    path.moveTo(x - 1.5f, y + 1.4f);
    path.lineTo(x + 1.5f, y + 1.4f);
    path.quadTo(x + 1.4f, y + 4.4f, x, y + 6.4f);
    path.quadTo(x - 1.4f, y + 4.4f, x - 1.5f, y + 1.4f);
    p.setColor(INK);
    c.drawPath(path, p);
    c.restore();
  }

  /** A gloved hand pointing, its fingertip at x, y. down: 0 in the air, 1 touching. two: two fingers. */
  private void hand(Canvas c, float x, float y, float down, boolean two) {
    float up = 1 - down;
    if (down > .3f) {
      p.setColor((int) (90 * down) << 24 | 0xffffff);
      c.drawCircle(x, y, 4.2f + 2 * up, p);
      if (two) c.drawCircle(x + 11.3f, y + 1.2f, 4.2f + 2 * up, p);
    }
    c.save();
    c.translate(x + up * 2.6f, y + up * 4);
    c.scale(1 + .05f * up, 1 + .05f * up);
    c.rotate(-16);
    for (int pass = 0; pass < 2; pass++) {
      float o = pass == 0 ? .95f : 0;
      int glove = pass == 0 ? INK : 0xfff8f6ee;
      c.save();
      c.rotate(-34, -1, 24);
      box(c, -6.6f - o, 11.5f - o, 5.2f + 2 * o, 14 + 2 * o, 2.6f + o, glove);
      c.restore();
      box(c, -3 - o, -1.6f - o, 6 + 2 * o, 24 + 2 * o, 3 + o, glove);
      if (two) box(c, 7.4f - o, 2.2f - o, 6 + 2 * o, 24 + 2 * o, 3 + o, glove);
      else box(c, 3.4f - o, 10.2f - o, 5.4f + 2 * o, 11 + 2 * o, 2.7f + o, glove);
      if (!two) box(c, 8.4f - o, 11.6f - o, 5 + 2 * o, 11 + 2 * o, 2.5f + o, glove);
      box(c, (two ? 13.8f : 13) - o, 13.6f - o, 4.2f + 2 * o, 10 + 2 * o, 2.1f + o, glove);
      box(c, -3 - o, 15 - o, (two ? 21 : 20.2f) + 2 * o, 17.5f + 2 * o, 5.4f + o, glove);
    }
    box(c, -2.4f - .95f, 30.2f - .95f, 19 + 1.9f, 7 + 1.9f, 2.6f, INK);
    box(c, -2.4f, 30.2f, 19, 7, 2, LIME);
    path.rewind();
    if (!two) {
      path.moveTo(3.2f, 13.5f);
      path.lineTo(3.2f, 20.5f);
      path.moveTo(8.6f, 14.5f);
      path.lineTo(8.6f, 20.5f);
    }
    path.moveTo(13.4f, 16);
    path.lineTo(13.4f, 21);
    line(c, 0x880a1728, .8f);
    c.restore();
  }

  /** Where a finger touches, without the hand. */
  private void touch(Canvas c, float x, float y, float down) {
    if (down <= 0) return;
    p.setStyle(Paint.Style.FILL);
    p.setColor((int) (110 * down) << 24 | 0xffffff);
    c.drawCircle(x, y, 5, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1);
    p.setColor((int) (255 * down) << 24 | LIME & 0xffffff);
    c.drawCircle(x, y, 5, p);
    p.setStyle(Paint.Style.FILL);
  }

  private void ripple(Canvas c, float x, float y, float t) {
    ripple(c, x, y, t, 0xffffff);
  }

  private void ripple(Canvas c, float x, float y, float t, int color) {
    if (t <= 0 || t >= 1) return;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.1f);
    p.setColor((int) (220 * (1 - t)) << 24 | color);
    c.drawCircle(x, y, 4 + 9 * t, p);
    p.setStyle(Paint.Style.FILL);
  }

  private void comic(Canvas c, float x, float y, float w, float h, int tone) {
    box(c, x, y, w, h, .6f, 0xfffaf6ea);
    float g = w * .06f, a = w - 2 * g;
    int[] ink =
        tone == 0
            ? new int[] {0xff3f79b8, 0xffe9a13b, 0xffd2574a, 0xff57a773}
            : new int[] {0xff7a4fa3, 0xff2f9c95, 0xfff0c04a, 0xffc24d6e};
    box(c, x + g, y + g, a, h * .32f, .3f, ink[0]);
    box(c, x + g, y + g * 2 + h * .32f, a * .47f, h * .28f, .3f, ink[1]);
    box(c, x + g * 2 + a * .44f, y + g * 2 + h * .32f, a * .56f - g, h * .28f, .3f, ink[2]);
    box(c, x + g, y + g * 3 + h * .6f, a, h - 4 * g - h * .6f, .3f, ink[3]);
    p.setColor(0xfffaf6ea);
    c.drawCircle(x + w * .3f, y + h * .16f, w * .09f, p);
    r.set(x + w * .52f, y + h * .08f, x + w * .86f, y + h * .2f);
    c.drawOval(r, p);
    c.drawCircle(x + w * .7f, y + h * .82f, w * .08f, p);
  }

  /** From 0 to 1 between a and b of the film, softly. */
  private static float part(float t, float a, float b) {
    float v = Math.max(0, Math.min(1, (t - a) / (b - a)));
    return v * v * (3 - 2 * v);
  }

  // ---- Films ----------------------------------------------------------------------------

  private void doors(Canvas c, float t) {
    tablet(c, 26, 9, 48, 72);
    home(c, 26, 9, 48, 72, t > .2f && t < .42f ? 0 : t > .7f && t < .92f ? 1 : -1);
    float go = part(t, .44f, .64f) - part(t, .95f, 1);
    float down = t < .5f ? part(t, .1f, .2f) - part(t, .34f, .44f) : part(t, .6f, .7f) - part(t, .84f, .94f);
    ripple(c, 55, 27, part(t, .2f, .44f));
    ripple(c, 55, 61, part(t, .7f, .94f));
    hand(c, 55, 27 + 34 * go, down, false);
  }

  private void hold(Canvas c, float t) {
    tablet(c, 26, 9, 48, 72);
    home(c, 26, 9, 48, 72, t > .15f && t < .6f ? 0 : -1);
    float open = part(t, .55f, .68f) - part(t, .94f, 1);
    if (open > 0) {
      c.save();
      c.clipRect(26, 9, 74, 81);
      float y = 81 - 72 * open;
      box(c, 26, y, 48, 74, 0, 0xff0b1a2b);
      box(c, 29, y + 4, 20, 2.6f, 1.3f, LIME);
      for (int i = 0; i < 9; i++) comic(c, 29 + i % 3 * 14.6f, y + 10 + i / 3 * 21, 12.6f, 18, i % 2);
      c.restore();
    }
    float down = part(t, .08f, .16f) - part(t, .56f, .64f);
    if (t > .16f && t < .58f) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2);
      p.setColor(0x55ffffff);
      c.drawCircle(52, 30, 9.5f, p);
      p.setColor(LIME);
      r.set(42.5f, 20.5f, 61.5f, 39.5f);
      c.drawArc(r, -90, 360 * part(t, .17f, .54f), false, p);
      p.setStyle(Paint.Style.FILL);
    }
    if (t < .7f) hand(c, 52, 30, down, false);
  }

  private void cloud(Canvas c, float t) {
    // The phone, with its code.
    box(c, 6.2f, 29.2f, 29.6f, 52.6f, 4.8f, INK);
    box(c, 7, 30, 28, 51, 4, 0xfff1f3ee);
    box(c, 9, 33.5f, 24, 43, 1.5f, 0xff16304a);
    box(c, 11.5f, 39, 19, 19, 1, 0xffffffff);
    java.util.Random random = new java.util.Random(5);
    p.setColor(INK);
    for (int i = 0; i < 64; i++)
      if (random.nextInt(100) < 52)
        c.drawRect(12.6f + i % 8 * 2.1f, 40.1f + i / 8 * 2.1f, 14.8f + i % 8 * 2.1f, 42.3f + i / 8 * 2.1f, p);
    for (int i = 0; i < 3; i++) {
      float x = i == 1 ? 24.4f : 12.6f, y = i == 2 ? 51.9f : 40.1f;
      box(c, x - .5f, y - .5f, 6, 6, .2f, 0xffffffff);
      box(c, x, y, 5, 5, .4f, INK);
      box(c, x + 1, y + 1, 3, 3, .2f, 0xffffffff);
      box(c, x + 1.7f, y + 1.7f, 1.6f, 1.6f, .1f, INK);
    }
    word(c, "MEGA", 21, 69, 5.6f, 0xffff6b5e, true);
    // The tablet looks at it, and then the covers come.
    tablet(c, 51, 25, 40, 58);
    float seen = part(t, .28f, .36f), come = part(t, .4f, .84f);
    if (come <= 0) {
      float k = 1 + .05f * (float) Math.sin(t * 40), a = 12 * k, b = 5;
      box(c, 63, 46, 16, 16, 1, 0xff223c56);
      for (int i = 0; i < 9; i++) if (i != 5) box(c, 65 + i % 3 * 4.4f, 48 + i / 3 * 4.4f, 3.2f, 3.2f, .4f, 0xff56718c);
      path.rewind();
      for (int i = 0; i < 4; i++) {
        float sx = i % 2 == 0 ? -1 : 1, sy = i < 2 ? -1 : 1;
        path.moveTo(71 + sx * a, 54 + sy * (a - b));
        path.lineTo(71 + sx * a, 54 + sy * a);
        path.lineTo(71 + sx * (a - b), 54 + sy * a);
      }
      line(c, seen > .5f ? LIME : 0xffffffff, 1.6f);
    } else {
      for (int i = 0; i < 6; i++) {
        float k = Math.max(0, Math.min(1, come * 7 - i));
        if (k > 0) comic(c, 54 + i % 3 * 12, 30 + i / 3 * 20 + 6 * (1 - k), 10.4f, 16, i % 2);
      }
      box(c, 54, 74.5f, 34, 2, 1, 0xff28405a);
      box(c, 54, 74.5f, 34 * come, 2, 1, LIME);
    }
    // The cloud, and the pages coming down.
    p.setColor(LIME);
    for (int i = 0; i < 4 && come > 0 && come < 1; i++) {
      float k = (t * 4 + i / 4f) % 1;
      c.drawCircle(56 + 13 * k, 19 + 8 * k * k, 1.1f, p);
    }
    for (int pass = 0; pass < 2; pass++) {
      float o = pass == 0 ? .8f : 0;
      int color = pass == 0 ? INK : 0xffdfeaf3;
      p.setColor(color);
      c.drawCircle(34, 15.5f, 6 + o, p);
      c.drawCircle(42.5f, 11.5f, 8 + o, p);
      c.drawCircle(51.5f, 15.5f, 6 + o, p);
      box(c, 28 - o, 14.6f - o, 29.5f + 2 * o, 7 + 2 * o, 3.5f + o, color);
    }
  }

  private void turn(Canvas c, float t) {
    tablet(c, 24, 8, 52, 73);
    c.save();
    c.clipRect(24, 8, 76, 81);
    float k = part(t, .2f, .4f), z = part(t, .62f, .76f) - part(t, .92f, 1);
    c.save();
    c.scale(1 + 1.1f * z, 1 + 1.1f * z, 38, 24);
    comic(c, 26 - 52 * k, 10, 48, 69, 0);
    comic(c, 78 - 52 * k, 10, 48, 69, 1);
    c.restore();
    c.restore();
    if (t < .54f) hand(c, 67 - 26 * k, 40, part(t, .08f, .16f) - part(t, .4f, .5f), false);
    else {
      float down = part(t, .55f, .61f) - part(t, .93f, 1), gap = 5 + 12 * z;
      path.rewind();
      path.moveTo(50 - gap, 44 + gap * .7f);
      path.lineTo(50 + gap, 44 - gap * .7f);
      line(c, (int) (120 * down) << 24 | 0xffffff, 1);
      touch(c, 50 - gap, 44 + gap * .7f, down);
      touch(c, 50 + gap, 44 - gap * .7f, down);
    }
  }

  private void both(Canvas c, float t) {
    box(c, 4.2f, 15.2f, 47.6f, 61.6f, 4.8f, INK);
    box(c, 5, 16, 46, 60, 4, 0xffd7dde0);
    box(c, 8, 19.5f, 40, 53, 1.2f, NIGHT);
    tablet(c, 63, 31, 31, 42);
    float k = part(t, .12f, .3f), back = part(t, .62f, .8f);
    comic(c, 9.5f, 21, 37, 50, t < .8f ? 0 : 1);
    comic(c, 64, 32, 29, 40, t < .3f || t >= .62f ? 1 : 0);
    chip(c, 28, 64, t < .8f ? "12" : "13");
    chip(c, 78.5f, 65, t < .3f ? "9" : t < .62f ? "12" : "13");
    word(c, "iPad", 28, 85, 5, 0xffc3d3e2, true);
    word(c, "Tablet", 78.5f, 89, 5, 0xffc3d3e2, true);
    // The page number goes from one to the other.
    path.rewind();
    path.moveTo(36, 11);
    path.quadTo(60, 1, 78, 20);
    line(c, 0x55ffffff, .8f);
    boolean there = t < .5f;
    float m = there ? k : 1 - back;
    if (there ? k > 0 && k < 1 : back > 0 && back < 1) {
      float q = 1 - m, x = q * q * 36 + 2 * q * m * 60 + m * m * 78, y = q * q * 11 + 2 * q * m + m * m * 20;
      box(c, x - 5.6f, y - 4.4f, 11.2f, 8.8f, 4.4f, LIME);
      word(c, there ? "12" : "13", x, y + 2, 5.6f, INK, true);
    }
  }

  private void chip(Canvas c, float x, float y, String n) {
    box(c, x - 7, y - 4, 14, 8, 4, 0xf0091422);
    word(c, n, x, y + 2.1f, 5.8f, LIME, true);
  }

  private void sketch(Canvas c, float t) {
    box(c, 11.2f, 9.2f, 77.6f, 71.6f, 3.8f, INK);
    box(c, 12, 10, 76, 70, 3, 0xfffbf9f2);
    // A fox, being drawn.
    path.rewind();
    path.moveTo(34, 60);
    path.quadTo(24, 44, 31, 20);
    path.lineTo(42, 31);
    path.quadTo(50, 28, 58, 31);
    path.lineTo(69, 20);
    path.quadTo(76, 44, 66, 60);
    path.quadTo(50, 74, 34, 60);
    float far = part(t, .04f, .68f);
    PathMeasure m = new PathMeasure(path, false);
    Path done = new Path();
    boolean undone = t > .86f;
    m.getSegment(0, m.getLength() * (undone ? .66f : far), done, true);
    float[] at = new float[2];
    m.getPosTan(m.getLength() * far, at, null);
    path.set(done);
    line(c, INK, 2.2f);
    p.setColor(INK);
    c.drawCircle(42, 45, 2, p);
    c.drawCircle(58, 45, 2, p);
    r.set(47.6f, 53, 52.4f, 56.4f);
    c.drawOval(r, p);
    if (t < .74f) {
      // The pen, and the side of the hand resting on the sheet.
      p.setColor(0x33ffa577);
      c.drawCircle(at[0] + 15, at[1] + 17, 10, p);
      c.save();
      c.rotate(-38, at[0], at[1]);
      box(c, at[0] - 2.8f, at[1] + 5, 5.6f, 32, 1.6f, INK);
      path.rewind();
      path.moveTo(at[0], at[1]);
      path.lineTo(at[0] - 2.4f, at[1] + 6.4f);
      path.lineTo(at[0] + 2.4f, at[1] + 6.4f);
      path.close();
      p.setColor(INK);
      c.drawPath(path, p);
      box(c, at[0] - 2, at[1] + 6, 4, 30, 1, 0xffffa577);
      box(c, at[0] - 2, at[1] + 12, 4, 2.4f, 0, 0xffffe1bf);
      c.restore();
    } else {
      float down = part(t, .78f, .84f) - part(t, .92f, .98f);
      ripple(c, 40, 40, part(t, .84f, .98f), 0x2f9c95);
      ripple(c, 51.3f, 41.2f, part(t, .84f, .98f), 0x2f9c95);
      hand(c, 40, 40, down, true);
    }
  }

  private void start(Canvas c, float t) {
    tablet(c, 26, 8, 48, 66);
    float k = part(t, .3f, .44f);
    if (k < 1) {
      box(c, 26, 8, 48, 66, 1.2f, 0xff2b4c78);
      for (int i = 0; i < 12; i++) box(c, 31 + i % 4 * 10.4f, 18 + i / 4 * 13, 7, 7, 2, 0x99ffffff);
    }
    if (k > 0) {
      c.save();
      c.clipRect(26, 74 - 66 * k, 74, 74);
      box(c, 26, 8, 48, 66, 1.2f, NIGHT);
      home(c, 26, 8, 48, 66, -1);
      c.restore();
    }
    ripple(c, 50, 77, part(t, .22f, .5f));
    if (t < .56f) {
      // Coming from the side, so that the button stays in sight.
      c.save();
      c.rotate(-62, 50, 77);
      hand(c, 50, 77, part(t, .12f, .22f) - part(t, .34f, .46f), false);
      c.restore();
    }
  }
}
