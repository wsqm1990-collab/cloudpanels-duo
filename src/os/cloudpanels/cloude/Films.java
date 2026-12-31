package os.cloudpanels.cloude;

import android.graphics.*;

/** The small films of the tutorial, drawn frame by frame. t goes from 0 to 1 and starts over. */
final class Films {
  /** What moves under the hand goes with it. */
  static final int GLIDE = 10;
  private static final int LIME = 0xffc5ef62, INK = 0xff0a1119, NIGHT = 0xff0e151f, CARD = 0xff1b2736;
  private final Typeface bold;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF r = new RectF();
  private final Path path = new Path();

  Films(Typeface bold) {
    this.bold = bold;
  }

  /** How many points of the screen there are in one of here. */
  private float unit = 1;
  private final Path large = new Path();
  private final Matrix grow = new Matrix();

  /**
   * The shape in hand, with the paint in hand. The graphics chip gets it already as large as it will be seen: of a small one it would make
   * a small picture, and stretch it. by: how much larger still the canvas makes it.
   */
  private void shape(Canvas c, float by) {
    float k = unit * by, w = p.getStrokeWidth();
    grow.setScale(k, k);
    path.transform(grow, large);
    p.setStrokeWidth(w * k);
    c.save();
    c.scale(1 / k, 1 / k);
    c.drawPath(large, p);
    c.restore();
    p.setStrokeWidth(w);
  }

  /** In a frame w by h. What matters fits 100 by 92 in the middle. round: of the frame's corners. */
  void draw(Canvas c, int kind, float t, float w, float h, float round) {
    float u = unit = Math.min(w / 100, h / 92);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xff131d2a);
    r.set(0, 0, w, h);
    c.drawRoundRect(r, round, round, p);
    c.save();
    c.translate((w - 100 * u) / 2, (h - 92 * u) / 2);
    c.scale(u, u);
    float[] at = {6, 9, 92, 14, 12, 82, 90, 74, 50, 4, 96, 46, 4, 44};
    for (int i = 0; i < at.length; i += 2) {
      p.setColor(i % 4 == 0 ? 0x66c5ef62 : 0x55ffffff);
      c.drawCircle(at[i], at[i + 1], .55f, p);
    }
    if (kind == 0) wake(c, t);
    if (kind == 1) doors(c, t);
    if (kind == 2) cloud(c, t);
    if (kind == 3) turn(c, t);
    if (kind == 4) both(c, t);
    if (kind == 5) sketch(c, t);
    if (kind == 6) panel(c, t);
    if (kind == 7) start(c, t);
    if (kind == 8) write(c, t);
    if (kind == 9) unlock(c, t);
    if (kind == GLIDE) glide(c, t);
    if (kind == Clip.HOLD) hold(c, t);
    if (kind == Clip.BOOK) pages(c, t);
    if (kind == Clip.WORD) meaning(c, t);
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
    shape(c, 1);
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

  /** The first screen, small. lit: 0 the comic, 1 the drawing, 2 the buttons below. */
  private void home(Canvas c, float x, float y, float w, float h, int lit) {
    float k = h / 72;
    c.save();
    c.translate(x, y);
    c.scale(1, k);
    box(c, 4, 4, 3.2f, 2.6f, .6f, LIME);
    box(c, 8.4f, 4.5f, 9, 1.6f, .8f, 0xfff3f5f8);
    box(c, w - 9, 4.5f, 5, 1.8f, .6f, 0xff8593a7);
    word(c, "21:46", 3.6f, 17.6f, 10.5f, 0xfff3f5f8, false);
    box(c, 3, 21.5f, w - 6, 23, 2.4f, lit == 0 ? 0xff2d4056 : CARD);
    comic(c, 5.4f, 23.8f, 12.4f, 18.4f, 1);
    box(c, 20.5f, 25, 15, 2.5f, .8f, LIME);
    box(c, 20.5f, 30, 20, 2.2f, 1, 0xfff3f5f8);
    box(c, 20.5f, 34, 13, 1.6f, .8f, 0xff8593a7);
    box(c, 20.5f, 38.4f, 13, 1.2f, .6f, 0xff33445a);
    box(c, 20.5f, 38.4f, 6, 1.2f, .6f, LIME);
    p.setColor(LIME);
    c.drawCircle(w - 7.4f, 39.6f, 3, p);
    float half = (w - 7.4f) / 2, right = 4.4f + half;
    box(c, 3, 46.5f, half, 14.6f, 2.4f, lit == 1 ? 0xfff29a6b : 0xffd97c52);
    p.setColor(0xfffff0c8);
    c.drawCircle(3 + half / 2, 52, 4.4f, p);
    fox(c, 3 + half / 2, 53.4f);
    box(c, right, 46.5f, half, 14.6f, 2.4f, lit == 3 ? 0xff3d7ba3 : 0xff2a5877);
    leaf(c, right + half / 2, 53, 9.5f);
    for (int i = 0; i < 4; i++) box(c, 3 + i * (w - 4.6f) / 4, 63, (w - 4.6f) / 4 - 1.4f, 6.4f, 1.6f, i == 0 || lit == 2 && i == 1 ? LIME : CARD);
    c.restore();
  }

  /** A leaf of a calendar, its middle at x, y. */
  private void leaf(Canvas c, float x, float y, float side) {
    c.save();
    c.rotate(-4, x, y);
    box(c, x - side * .46f, y - side * .5f, side * .92f, side, side * .1f, 0xfff8f2e4);
    box(c, x - side * .46f, y - side * .5f, side * .92f, side * .24f, side * .1f, 0xffe2583e);
    word(c, "27", x, y + side * .3f, side * .5f, 0xff22262f, true);
    c.restore();
  }

  private void fox(Canvas c, float x, float y) {
    fox(c, x, y, 1);
  }

  /** by: how much larger the canvas makes it. */
  private void fox(Canvas c, float x, float y, float by) {
    path.rewind();
    path.moveTo(x - 4.6f, y + 1);
    path.lineTo(x - 4.2f, y - 6);
    path.lineTo(x - 1.6f, y - 3.4f);
    path.lineTo(x + 1.6f, y - 3.4f);
    path.lineTo(x + 4.2f, y - 6);
    path.lineTo(x + 4.6f, y + 1);
    path.quadTo(x + 2, y + 4.6f, x, y + 5);
    path.quadTo(x - 2, y + 4.6f, x - 4.6f, y + 1);
    p.setColor(0xffe8562a);
    shape(c, by);
    p.setColor(INK);
    c.drawCircle(x - 1.9f, y, .6f, p);
    c.drawCircle(x + 1.9f, y, .6f, p);
    c.drawCircle(x, y + 3, .7f, p);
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

  private void wake(Canvas c, float t) {
    tablet(c, 26, 9, 48, 72);
    float up = part(t, .04f, .2f) - part(t, .4f, .5f), on = part(t, .44f, .6f) - part(t, .95f, 1);
    if (up > 0) {
      // The sign, before anything else.
      c.save();
      c.scale(.7f + .3f * up, .7f + .3f * up, 50, 44);
      book(c, 43.5f, 36);
      c.restore();
      word(c, "Cloude OS", 50, 58, 5, up > .6f ? 0xfff3f5f8 : 0xff5b6a7d, true);
    }
    if (on > 0) {
      c.save();
      c.clipRect(26, 9, 74, 9 + 72 * on);
      box(c, 26, 9, 48, 72, 1.2f, NIGHT);
      home(c, 26, 9, 48, 72, -1);
      c.restore();
    }
  }

  private void doors(Canvas c, float t) {
    tablet(c, 26, 9, 48, 72);
    home(c, 26, 9, 48, 72, t > .2f && t < .42f ? 0 : t > .7f && t < .92f ? 1 : -1);
    float go = part(t, .44f, .64f) - part(t, .95f, 1);
    float down = t < .5f ? part(t, .1f, .2f) - part(t, .34f, .44f) : part(t, .6f, .7f) - part(t, .84f, .94f);
    ripple(c, 52, 44, part(t, .2f, .44f));
    ripple(c, 52, 64, part(t, .7f, .94f));
    hand(c, 52, 44 + 20 * go, down, false);
  }

  /** A page written by hand, and the day that gets a mark in the month. */
  private void write(Canvas c, float t) {
    tablet(c, 8, 9, 48, 72);
    box(c, 8, 9, 48, 72, 1.2f, 0xfff7f1e3);
    p.setColor(0xffd9cdb2);
    for (float y = 22; y < 78; y += 7) c.drawRect(8, y, 56, y + .5f, p);
    p.setColor(0xffeab5ab);
    c.drawRect(14, 9, 14.6f, 81, p);
    // Three lines of writing, one after the other.
    float go = part(t, .06f, .62f) * 3, px = 0, py = 0;
    for (int i = 0; i < 3; i++) {
      float k = Math.max(0, Math.min(1, go - i)), len = i == 1 ? 34 : i == 2 ? 24 : 30, y = 21 + 14 * i;
      if (k <= 0) continue;
      path.rewind();
      for (int j = 0; j <= 60 * k; j++) {
        float u = j / 60f, x = 17 + len * u, h = (float) (Math.sin(u * 34 + i * 2) * 2.1 + Math.sin(u * 15 + i) * 1.1);
        px = x;
        py = y - 2.6f + h;
        if (j == 0) path.moveTo(px, py);
        else path.lineTo(px, py);
      }
      line(c, 0xff24508f, 1.1f);
    }
    // The month, with the day that lights up.
    float in = part(t, .5f, .66f) - part(t, .95f, 1), lit = part(t, .72f, .8f);
    if (in > 0) {
      c.save();
      c.translate(0, 8 * (1 - in));
      box(c, 58.8f, 27.8f, 38.4f, 38.4f, 3.6f, INK);
      box(c, 60, 29, 36, 36, 3, 0xff172838);
      word(c, T.s("December"), 63, 36, 4.6f, 0xfff3f5f8, false);
      for (int i = 0; i < 28; i++) {
        boolean day = i == 17;
        float x = 63 + i % 7 * 4.6f, y = 40 + i / 7 * 6;
        box(c, x, y, 3.6f, 4.6f, .8f, day && lit > 0 ? 0xff8fd3ff : 0xff2b3f55);
      }
      if (lit > 0) ripple(c, 63 + 3 * 4.6f + 1.8f, 54.3f, part(t, .72f, .94f), 0x8fd3ff);
      c.restore();
    }
    if (t < .64f && go > 0) {
      // The pen, with its tip where the ink is.
      c.save();
      c.translate(px, py);
      c.rotate(38);
      box(c, -1.9f, -26.9f, 3.8f, 24, 1.6f, INK);
      box(c, -1.2f, -26.2f, 2.4f, 21, 1, LIME);
      path.rewind();
      path.moveTo(-1.6f, -4);
      path.lineTo(1.6f, -4);
      path.lineTo(0, 0);
      path.close();
      p.setColor(INK);
      shape(c, 1);
      c.restore();
    }
  }

  private void panel(Canvas c, float t) {
    tablet(c, 26, 9, 48, 72);
    home(c, 26, 9, 48, 72, t < .3f ? 2 : -1);
    float up = part(t, .2f, .36f) - part(t, .93f, 1), slide = part(t, .46f, .76f);
    if (up > 0) {
      c.save();
      c.clipRect(26, 9, 74, 81);
      p.setColor((int) (0x90 * up) << 24);
      c.drawRect(26, 9, 74, 81, p);
      float y = 81 - 44 * up;
      box(c, 28, y, 44, 48, 3, 0xff223146);
      for (int i = 0; i < 4; i++) box(c, 31 + i * 9.9f, y + 4, 8.4f, 8.4f, 2, i == 0 ? LIME : 0xff30425a);
      float k = .3f + .55f * slide;
      box(c, 31, y + 18, 38, 1.8f, .9f, 0xff3a4c63);
      box(c, 31, y + 18, 38 * k, 1.8f, .9f, LIME);
      p.setColor(0xffffffff);
      c.drawCircle(31 + 38 * k, y + 18.9f, 2.6f, p);
      box(c, 31, y + 27, 38, 1.8f, .9f, 0xff3a4c63);
      box(c, 31, y + 27, 15, 1.8f, .9f, 0xffffa06a);
      p.setColor(0xffffffff);
      c.drawCircle(46, y + 27.9f, 2.6f, p);
      c.restore();
      if (t > .36f && t < .86f) hand(c, 31 + 38 * k, y + 19.5f, part(t, .38f, .44f) - part(t, .78f, .84f), false);
    } else hand(c, 44, 75, part(t, .06f, .14f) - part(t, .18f, .24f), false);
    if (slide > 0 && up > 0) {
      p.setColor((int) (0x1c * slide) << 24 | 0xffffff);
      r.set(26, 9, 74, 81);
      c.drawRoundRect(r, 1.2f, 1.2f, p);
    }
  }

  /** He enters in his MEGA, opens a folder, and the comics come down. */
  private void cloud(Canvas c, float t) {
    tablet(c, 29, 24, 42, 58);
    float mail = part(t, .04f, .14f), pass = part(t, .17f, .3f), go = part(t, .33f, .38f) * (1 - part(t, .41f, .46f));
    float pick = part(t, .55f, .6f) * (1 - part(t, .63f, .68f)), come = part(t, .66f, .92f);
    if (t < .44f) {
      word(c, "MEGA", 50, 38, 6.4f, 0xffff6b5e, true);
      box(c, 33, 42.5f, 34, 7.4f, 1.6f, CARD);
      box(c, 35.6f, 45.3f, 23 * mail, 1.9f, .9f, 0xfff3f5f8);
      box(c, 33, 52, 34, 7.4f, 1.6f, CARD);
      p.setColor(0xfff3f5f8);
      for (int i = 0; i < (int) (8 * pass + .01f); i++) c.drawCircle(37 + 3.1f * i, 55.7f, 1, p);
      box(c, 33, 63, 34, 8.6f, 2, go > .4f ? 0xffe2f7a8 : LIME);
      word(c, T.s("Sign in"), 50, 69.6f, 4.6f, INK, true);
      if (go > 0) hand(c, 57, 68, go, false);
    } else if (come <= 0) {
      String[] names = {T.s("Comics~2"), T.s("Photos"), T.s("Work")};
      for (int i = 0; i < 3; i++) {
        float y = 32 + 13 * i;
        box(c, 32, y, 36, 11, 2, i == 0 && pick > .4f ? 0xff35506c : CARD);
        box(c, 34.6f, y + 3, 3.4f, 2, .6f, i == 0 ? LIME : 0xff56718c);
        box(c, 34.6f, y + 3.8f, 7, 4.6f, .8f, i == 0 ? LIME : 0xff56718c);
        word(c, names[i], 44.5f, y + 7.2f, 4.6f, 0xfff3f5f8, false);
      }
      if (pick > 0) hand(c, 58, 38, pick, false);
    } else {
      for (int i = 0; i < 6; i++) {
        float k = Math.max(0, Math.min(1, come * 7 - i));
        if (k > 0) comic(c, 32 + i % 3 * 12.6f, 30 + i / 3 * 20 + 6 * (1 - k), 10.8f, 16.6f, i % 2);
      }
      box(c, 32, 74.5f, 36, 2, 1, 0xff28405a);
      box(c, 32, 74.5f, 36 * come, 2, 1, LIME);
    }
    // The cloud, and the pages coming down.
    p.setColor(LIME);
    for (int i = 0; i < 4 && come > 0 && come < 1; i++) {
      float k = (t * 4 + i / 4f) % 1;
      c.drawCircle(50 + (i % 2 == 0 ? -5 : 5), 20 + 9 * k, 1.1f, p);
    }
    for (int pass0 = 0; pass0 < 2; pass0++) {
      float o = pass0 == 0 ? .8f : 0;
      int color = pass0 == 0 ? INK : 0xffdfeaf3;
      p.setColor(color);
      c.drawCircle(41.2f, 14, 6 + o, p);
      c.drawCircle(49.7f, 10, 8 + o, p);
      c.drawCircle(58.7f, 14, 6 + o, p);
      box(c, 35.2f - o, 13.1f - o, 29.5f + 2 * o, 7 + 2 * o, 3.5f + o, color);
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
    word(c, T.s("Tablet"), 78.5f, 89, 5, 0xffc3d3e2, true);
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
    box(c, x - 7, y - 4, 14, 8, 4, 0xf00e151f);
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
      shape(c, 1);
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

  /** Some points joined, a stroke of ink across the screen, and the tablet is open. */
  private void unlock(Canvas c, float t) {
    float x = 26, y = 8, w = 48, h = 66, go = part(t, .70f, .86f), cut = part(t, .62f, .70f), mid = y + h / 2;
    tablet(c, x, y, w, h);
    if (go > 0) home(c, x, y, w, h, -1);
    for (int half = 0; half < 2 && go < 1; half++) {
      float d = go * h / 2;
      c.save();
      c.clipRect(x, half == 0 ? y : mid + d, x + w, half == 0 ? mid - d : y + h);
      c.translate(0, half == 0 ? -d : d);
      guard(c, x, y, w, h);
      points(c, x + w / 2 - 12, y + 25, part(t, .12f, .54f), cut);
      c.restore();
      if (cut > 0) box(c, x, (half == 0 ? mid - d : mid + d) - .7f * (1 - go), w * cut, 1.4f * (1 - go), 0, 0xffb4ff3a);
    }
    if (t < .6f) {
      float[] at = way(x + w / 2 - 12, y + 25, part(t, .12f, .54f));
      hand(c, at[0], at[1], part(t, .06f, .12f) - part(t, .54f, .6f), false);
    }
  }

  /** A page that goes with the finger, and a drawing that two of them bring near and turn. */
  private void glide(Canvas c, float t) {
    float x = 7, y = 14, w = 38, h = 58, go = part(t, .08f, .40f), back = part(t, .55f, .88f), s = 34 * (go - back);
    tablet(c, x, y, w, h);
    c.save();
    c.clipRect(x, y, x + w, y + h);
    comic(c, x + .5f, y + .5f - s, w - 1, 91, 0);
    c.restore();
    float down = part(t, .02f, .08f) - part(t, .40f, .46f) + part(t, .49f, .55f) - part(t, .88f, .94f), at = t < .475f ? y + 48 - 34 * go : y + 14 + 34 * back;
    touch(c, x + w * .62f, at, down);
    x = 55;
    float near = part(t, .12f, .46f) - part(t, .60f, .92f), gap = 8 + 9 * near, turn = (float) Math.toRadians(-52 + 34 * near);
    tablet(c, x, y, w, h);
    c.save();
    c.clipRect(x, y, x + w, y + h);
    box(c, x, y, w, h, 0, 0xff121a23);
    c.save();
    c.translate(x + w / 2, y + h / 2);
    c.rotate(34 * near);
    c.scale(1 + .9f * near, 1 + .9f * near);
    box(c, -14, -20, 28, 40, .5f, 0xfffbf9f2);
    c.scale(2, 2);
    fox(c, 0, 0, 2 + 1.8f * near);
    c.restore();
    c.restore();
    float dx = (float) Math.cos(turn) * gap, dy = (float) Math.sin(turn) * gap, hold = part(t, .06f, .12f) - part(t, .92f, .97f);
    touch(c, x + w / 2 - dx, y + h / 2 - dy, hold);
    touch(c, x + w / 2 + dx, y + h / 2 + dy, hold);
  }

  /** Lying down, to have room for what is written: a finger held on a balloon, and what it says comes up below, with a name. */
  private void hold(Canvas c, float t) {
    float x = 9, y = 12, w = 82, h = 60, down = part(t, .10f, .18f) - part(t, .42f, .5f), up = part(t, .34f, .46f) - part(t, .94f, 1);
    boolean english = T.code().equals("en");
    tablet(c, x, y, w, h);
    c.save();
    c.clipRect(x, y, x + w, y + h);
    box(c, x, y, w, h, 0, 0xfffaf6ea);
    box(c, x + 2, y + 2, w - 4, h - 4, .4f, 0xff3f79b8);
    // Hills, a moon, and somebody who speaks.
    p.setColor(0xfff6e7a8);
    c.drawCircle(x + 14, y + 13, 6, p);
    path.rewind();
    path.moveTo(x + 2, y + 44);
    path.quadTo(x + 26, y + 28, x + 50, y + 44);
    path.quadTo(x + 66, y + 34, x + w - 2, y + 42);
    path.lineTo(x + w - 2, y + h - 2);
    path.lineTo(x + 2, y + h - 2);
    path.close();
    p.setColor(0xff254a75);
    shape(c, 1);
    box(c, x + 15, y + 34, 15, 30, 6, 0xffd2574a);
    p.setColor(0xfff0c9a0);
    c.drawCircle(x + 22.5f, y + 29.5f, 6.4f, p);
    path.rewind();
    path.moveTo(x + 15.8f, y + 29);
    path.quadTo(x + 17, y + 20.5f, x + 24, y + 21.6f);
    path.quadTo(x + 30, y + 22, x + 29.2f, y + 28);
    path.quadTo(x + 24, y + 24.5f, x + 15.8f, y + 29);
    path.close();
    p.setColor(0xff2a1c18);
    shape(c, 1);
    float swell = 1 + .08f * down;
    c.save();
    c.scale(swell, swell, x + 54, y + 17);
    path.rewind();
    path.moveTo(x + 40, y + 21);
    path.lineTo(x + 31, y + 28);
    path.lineTo(x + 47, y + 25);
    path.close();
    p.setColor(0xffffffff);
    shape(c, swell);
    r.set(x + 35, y + 6.5f, x + 75, y + 27);
    c.drawOval(r, p);
    word(c, english ? "\u00a1HOLA!" : "HELLO!", x + 55, y + 19.4f, 7.4f, 0xff10161f, true);
    c.restore();
    if (up > 0) {
      float top = y + h - 25.5f * up;
      box(c, x + 4, top, w - 8, 23, 2.6f, 0xf7172230);
      word(c, T.s("Hello!"), x + 8, top + 8, 6.4f, 0xfff3f5f8, false);
      word(c, english ? "\u00a1HOLA!" : "HELLO!", x + 8, top + 12.6f, 3, 0xff8593a7, false);
      box(c, x + 8, top + 14.8f, 15, 5.8f, 1.8f, LIME);
      word(c, "Lia", x + 15.5f, top + 18.9f, 3.6f, INK, true);
    }
    c.restore();
    ripple(c, x + 57, y + 17, part(t, .18f, .42f));
    if (t < .56f) hand(c, x + 57, y + 17, down, false);
  }

  /** One page of a book: only the shape of its lines. grow: how large the letters are. */
  private void lines(Canvas c, float x, float y, float w, float h, int seed, boolean title, float grow) {
    box(c, x, y, w, h, 0, 0xfff9f5ea);
    float at = y + 9, step = 4.1f * grow, thick = 1.5f * grow, side = 6;
    if (title) {
      box(c, x + w * .28f, at, w * .44f, 2.6f * grow, 1.3f, 0xff4a4238);
      at += 9 * grow;
    }
    for (int i = 0; at + thick < y + h - 7; i++, at += step) {
      int n = (i * 7 + seed * 5) % 11;
      float from = n == 3 ? 4 * grow : 0, to = n == 2 ? w * .34f : 0;
      box(c, x + side + from, at, w - 2 * side - from - to, thick, thick / 2, 0xff8d8374);
    }
  }

  /** A finger turns the page, and then the letters grow. */
  private void pages(Canvas c, float t) {
    float x = 26, y = 9, w = 48, h = 72, go = part(t, .2f, .36f), grow = 1 + .75f * (part(t, .58f, .7f) - part(t, .95f, 1));
    tablet(c, x, y, w, h);
    c.save();
    c.clipRect(x, y, x + w, y + h);
    lines(c, x, y, w, h, 4, false, grow);
    if (go < 1) {
      lines(c, x - (w + 3) * go, y, w, h, 1, true, 1);
      box(c, x - (w + 3) * go + w, y, 1.6f, h, 0, 0x33000000);
    }
    if (t > .5f) {
      // Where the size is chosen: the small letter, the large one, and what goes between them.
      float up = part(t, .5f, .56f) - part(t, .93f, .98f), top = y + h - 15 * up;
      box(c, x, top, w, 16, 0, 0xf7101823);
      word(c, "A", x + 5, top + 9.4f, 4.6f, 0xfff3f5f8, false);
      word(c, "A", x + w - 10.5f, top + 10.4f, 8, 0xfff3f5f8, false);
      box(c, x + 11, top + 7, w - 24, 1.4f, .7f, 0xff35445a);
      float k = (w - 24) * (.25f + .45f * part(t, .58f, .7f));
      box(c, x + 11, top + 7, k, 1.4f, .7f, LIME);
      p.setColor(LIME);
      c.drawCircle(x + 11 + k, top + 7.7f, 2.1f, p);
    }
    c.restore();
    ripple(c, x + w - 8, 46, part(t, .16f, .36f));
    if (t < .46f) hand(c, x + w - 8, 46, part(t, .08f, .16f) - part(t, .3f, .4f), false);
    else {
      float k = (w - 24) * (.25f + .45f * part(t, .58f, .7f));
      hand(c, x + 11 + k, y + h - 7.3f, part(t, .52f, .57f) - part(t, .74f, .82f), false);
    }
  }

  /** A finger held on a word: it gets a color, and what it means comes up from below. */
  private void meaning(Canvas c, float t) {
    float x = 9, y = 12, w = 82, h = 60, down = part(t, .08f, .16f) - part(t, .42f, .5f), lit = part(t, .18f, .24f) - part(t, .95f, 1), up = part(t, .34f, .46f) - part(t, .94f, 1);
    String word = T.s("dawn");
    tablet(c, x, y, w, h);
    c.save();
    c.clipRect(x, y, x + w, y + h);
    box(c, x, y, w, h, 0, 0xfff9f5ea);
    p.setTypeface(bold);
    p.setTextSize(7.2f);
    float wide = p.measureText(word), from = x + 41 - wide / 2, step = 7.2f;
    for (int i = 0; i < 9; i++) {
      float at = y + 7 + i * step, end = i == 4 ? w * .3f : 0;
      if (i != 2) box(c, x + 7 + (i == 5 ? 5 : 0), at, w - 14 - end - (i == 5 ? 5 : 0), 2.2f, 1.1f, 0xff8d8374);
      else {
        box(c, x + 7, at, from - x - 10, 2.2f, 1.1f, 0xff8d8374);
        box(c, from + wide + 3, at, x + w - 10 - from - wide, 2.2f, 1.1f, 0xff8d8374);
      }
    }
    float base = y + 7 + 2 * step + 3.6f;
    if (lit > 0) box(c, from - 1.4f, base - 6.8f, (wide + 2.8f) * lit, 9, 1.2f, 0xffffdd6b);
    word(c, word, from, base, 7.2f, 0xff29231c, false);
    if (up > 0) {
      float top = y + h - 26 * up;
      box(c, x + 4, top, w - 8, 23.5f, 2.6f, 0xf7172230);
      word(c, word, x + 8, top + 8, 6.2f, 0xfff3f5f8, false);
      int[] paint = {0xffffdd6b, 0xffa9e58a, 0xffa5d2f6, 0xfff6b4d2};
      for (int i = 0; i < paint.length; i++) {
        p.setColor(paint[i]);
        c.drawCircle(x + w - 34 + i * 7.4f, top + 6, 2.5f, p);
      }
      String says = T.s("The light that comes before the sun.");
      p.setTypeface(bold);
      p.setTextSize(3.9f);
      float size = 3.9f * Math.min(1, (w - 17) / p.measureText(says));
      word(c, says, x + 8, top + 14.2f, size, 0xffc9d2de, false);
      box(c, x + 8, top + 17.6f, w * .42f, 1.4f, .7f, 0xff44546b);
    }
    c.restore();
    ripple(c, x + 41, base - 2.4f, part(t, .16f, .4f));
    if (t < .56f) hand(c, x + 41, base - 2.4f, down, false);
  }

  private static final int[] WAY = {0, 1, 4, 6, 7, 5};

  /** Where the finger is, when it has done this much of the way. */
  private static float[] way(float x, float y, float done) {
    float s = done * (WAY.length - 1);
    int i = Math.min(WAY.length - 2, (int) s), a = WAY[i], b = WAY[i + 1];
    float f = s - i;
    return new float[] {x + 12 * (a % 3 + (b % 3 - a % 3) * f), y + 12 * (a / 3 + (b / 3 - a / 3) * f)};
  }

  private void points(Canvas c, float x, float y, float done, float gone) {
    int k = (int) (255 * (1 - gone)) << 24;
    float s = done * (WAY.length - 1);
    if (done > 0) {
      path.rewind();
      path.moveTo(x + 12 * (WAY[0] % 3), y + 12 * (WAY[0] / 3));
      for (int i = 1; i <= s; i++) path.lineTo(x + 12 * (WAY[i] % 3), y + 12 * (WAY[i] / 3));
      float[] at = way(x, y, done);
      path.lineTo(at[0], at[1]);
      line(c, k | 0x05070d, 2.6f);
      line(c, k | 0xb4ff3a, 1.5f);
    }
    for (int i = 0; i < 9; i++) {
      boolean on = false;
      for (int j = 0; j < WAY.length; j++) on |= WAY[j] == i && done > 0 && j <= s + .1f;
      float px = x + 12 * (i % 3), py = y + 12 * (i / 3);
      p.setColor(k | (on ? 0xb4ff3a : 0xe4263f));
      c.drawCircle(px, py, 3.1f, p);
      p.setColor(k | 0x0a1122);
      c.drawCircle(px, py, 2.6f, p);
      p.setColor(k | (on ? 0xc9ff5e : 0xe9edf5));
      c.drawCircle(px, py, 1.1f, p);
    }
  }

  /** The one who guards the tablet, against the moon. */
  private void guard(Canvas c, float x, float y, float w, float h) {
    box(c, x, y, w, h, 1.2f, 0xff14264d);
    p.setColor(0xff9cc4ee);
    c.drawCircle(x + 27, y + 21, 10, p);
    p.setColor(0xff0d1a38);
    for (int i = 0; i < 7; i++) c.drawRect(x + i * 7.2f, y + 41 + i * 5 % 7, x + i * 7.2f + 4.4f, y + h, p);
    p.setColor(0xffd0243c);
    for (int i = 0; i < 6; i++) c.drawRect(x + 2 + i * 8.1f, y + 49 + i * 3 % 5, x + 2.8f + i * 8.1f, y + 52 + i * 3 % 5, p);
    p.setColor(0xff05070d);
    path.rewind();
    // The rock, the coat in the wind and the hair.
    path.moveTo(x + 8, y + h);
    path.lineTo(x + 15, y + 52);
    path.lineTo(x + 38, y + 50);
    path.lineTo(x + 44, y + h);
    path.close();
    path.moveTo(x + 22, y + 21);
    path.quadTo(x + 16, y + 24, x + 16, y + 34);
    path.quadTo(x + 8, y + 42, x + 3, y + 43);
    path.quadTo(x + 9, y + 47, x + 14, y + 45);
    path.lineTo(x + 20, y + 53);
    path.lineTo(x + 34, y + 53);
    path.lineTo(x + 32, y + 34);
    path.quadTo(x + 33, y + 24, x + 27, y + 21);
    path.close();
    shape(c, 1);
    c.drawCircle(x + 24.5f, y + 17.5f, 3.6f, p);
    path.rewind();
    path.moveTo(x + 27, y + 14.6f);
    path.quadTo(x + 20, y + 13, x + 14, y + 19);
    path.quadTo(x + 19, y + 19, x + 21, y + 25);
    path.close();
    shape(c, 1);
    // The pen, planted like a sword, and its ink.
    box(c, x + 34.6f, y + 24, 2.8f, 23, 1.2f, 0xff05070d);
    p.setColor(0xffb4ff3a);
    path.rewind();
    path.moveTo(x + 34.3f, y + 46.5f);
    path.lineTo(x + 37.7f, y + 46.5f);
    path.lineTo(x + 36, y + 52);
    path.close();
    shape(c, 1);
    box(c, x + 35.6f, y + 52, .8f, 7, .4f, 0xffb4ff3a);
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
