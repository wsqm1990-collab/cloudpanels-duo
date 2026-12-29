package os.cloudpanels.play;

import android.graphics.*;
import os.cloudpanels.cloude.T;

/**
 * What the console in the hands is made of: its colours and how each piece of it is painted. Every piece is painted once,
 * to a picture of its own, so there may be as much light and shade as one likes.
 */
final class Skin {
  private static final int PLAIN = 0, CLEAR = 1, COMIC = 2;
  final String id;
  private final int kind, top, bottom, bezel, engraved, plate, ink;
  /** The buttons of the right hand. 0: each console has its own colours. */
  private final int key;
  /** The light that says it is on. */
  final int lamp;

  private Skin(String id, int kind, int top, int bottom, int bezel, int engraved, int plate, int key, int ink, int lamp) {
    this.id = id;
    this.kind = kind;
    this.top = top;
    this.bottom = bottom;
    this.bezel = bezel;
    this.engraved = engraved;
    this.plate = plate;
    this.key = key;
    this.ink = ink;
    this.lamp = lamp;
  }

  static final Skin[] ALL = {
    new Skin("noite", PLAIN, 0xff26344a, 0xff121b29, 0xff060a10, 0xff8fa3bd, 0xff131c2a, 0, 0xffffffff, 0xffc8f54b),
    new Skin("gibi", COMIC, 0xffffd23a, 0xfff7b51c, 0xff14121a, 0xff14121a, 0xffe5352c, 0xffe5352c, 0xffffffff, 0xff2fb4ff),
    new Skin("cristal", CLEAR, 0xff5d4a86, 0xff33264f, 0xff0b0911, 0xffd9ccff, 0xff1d1730, 0xff8d6bff, 0xffffffff, 0xff7dffda),
    new Skin("rubi", PLAIN, 0xffc22a35, 0xff7a121d, 0xff14060a, 0xffffc9c4, 0xff20090d, 0xfff3e6d6, 0xff7a121d, 0xffffe27a),
    new Skin("marfim", PLAIN, 0xfff2ead9, 0xffd5cab3, 0xff3a3840, 0xff7d745f, 0xff2f3037, 0xffd2523f, 0xffffffff, 0xffff5b46),
    new Skin("cobalto", PLAIN, 0xff2f6fd8, 0xff123a86, 0xff070d1a, 0xffcfe0ff, 0xff0d1c3b, 0xffffc93d, 0xff143a80, 0xffffc93d),
  };

  static Skin of(String id) {
    for (Skin s : ALL) if (s.id.equals(id)) return s;
    return ALL[0];
  }

  String title() {
    switch (id) {
      case "noite": return T.s("Night");
      case "gibi": return T.s("Comic book");
      case "cristal": return T.s("Crystal");
      case "rubi": return T.s("Ruby");
      case "marfim": return T.s("Ivory");
      default: return T.s("Cobalt");
    }
  }

  // ---- Colours ---------------------------------------------------------------------------------------

  static int mix(int a, int b, float t) {
    int c = 0;
    for (int s = 0; s < 32; s += 8) c |= Math.round((a >>> s & 255) + ((b >>> s & 255) - (a >>> s & 255)) * t) << s;
    return c;
  }

  static int light(int c, float t) {
    return mix(c, c | 0xffffff, t);
  }

  static int dark(int c, float t) {
    return mix(c, c & 0xff000000, t);
  }

  static int fade(int c, float t) {
    return c & 0xffffff | Math.round((c >>> 24) * t) << 24;
  }

  /** The colour of a button of the right hand. */
  int key(Machine m, int i, int n) {
    if (key != 0) return key;
    switch (m) {
      case SNES: return new int[] {0xff2e9e5b, 0xffe0b12f, 0xffd8433c, 0xff3f74d8}[i % 4];
      case MD: return i < 3 ? 0xff35435a : 0xff2a3547;
      case NES: return 0xffd23b35;
      case SMS: return 0xffd8503c;
      case GG: return 0xff2fa39b;
      case GB: return 0xffa83a72;
      case GBC: return 0xffb44bc0;
      case GBA: return 0xff6f63dd;
      case PS1: return kind == COMIC ? 0xfffff3d0 : 0xff2b3444;
      default: return 0xffd98a34;
    }
  }

  /** Of the ones that he made. 0: one that is of no other button. */
  int combo(int n) {
    return n > 0 ? Combo.COLORS[n] : kind == COMIC ? 0xff2b7fe0 : kind == CLEAR ? 0xff27a79a : key != 0 ? mix(top, 0xff14121a, .35f) : 0xff7c5fd0;
  }

  private int letter(int face) {
    // On a light one, dark letters.
    int light = ((face >> 16 & 255) * 3 + (face >> 8 & 255) * 6 + (face & 255)) / 10;
    return light > 176 ? 0xff1b1a22 : key != 0 && face == key ? ink : 0xffffffff;
  }

  /** The strength of a colour also holds back the shades: they are asked for with a full one. */
  private static void shade(Paint p, Shader s) {
    p.setColor(0xff000000);
    p.setShader(s);
  }

  // ---- The body ------------------------------------------------------------------------------------------

  /** The whole of it, with the hole of the screen. glass: where the picture shows. u: one point of the tablet. */
  void body(Canvas c, float w, float h, RectF glass, float u, String name, Typeface face) {
    Paint p = new Paint(7);
    RectF r = new RectF();
    shade(p, new LinearGradient(0, 0, w * .35f, h, top, bottom, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
    p.setShader(null);
    if (kind == CLEAR) inside(c, w, h, glass, u, p);
    if (kind == COMIC) dots(c, w, h, glass, u, p);
    else {
      // The light comes from the top left.
      shade(p, new RadialGradient(w * .18f, glass.bottom + (h - glass.bottom) * .1f, w * .8f, 0x30ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
      c.drawRect(0, 0, w, h, p);
      shade(p, new LinearGradient(0, h - 90 * u, 0, h, 0x00000000, 0x46000000, Shader.TileMode.CLAMP));
      c.drawRect(0, h - 90 * u, w, h, p);
      p.setShader(null);
    }
    frame(c, w, glass, u, p, r);
    sockets(c, w, h, u, p);
    engrave(c, name, w / 2, glass.bottom + 33 * u, 12.5f * u, face, p);
  }

  /** The dark frame around the glass. */
  private void frame(Canvas c, float w, RectF glass, float u, Paint p, RectF r) {
    float round = 16 * u;
    r.set(glass.left - 12 * u, glass.top - 30 * u, glass.right + 12 * u, glass.bottom + 50 * u);
    if (r.left < 5 * u) {
      r.left = 5 * u;
      r.right = w - 5 * u;
    }
    if (kind == COMIC) {
      p.setColor(0xff14121a);
      c.drawRoundRect(r, round + 4 * u, round + 4 * u, p);
      r.inset(4 * u, 4 * u);
      p.setColor(0xff2a2733);
      c.drawRoundRect(r, round, round, p);
      return;
    }
    r.offset(0, 1.6f * u);
    p.setColor(0x40ffffff);
    c.drawRoundRect(r, round, round, p);
    r.offset(0, -1.6f * u);
    shade(p, new LinearGradient(0, r.top, 0, r.bottom, new int[] {light(bezel, .12f), bezel, light(bezel, .07f)}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
    c.drawRoundRect(r, round, round, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.4f * u);
    p.setColor(0x26ffffff);
    r.inset(.7f * u, .7f * u);
    c.drawRoundRect(r, round, round, p);
    p.setStyle(Paint.Style.FILL);
  }

  /** What holds it together: four screws, and the slots where the sound comes out. */
  private void sockets(Canvas c, float w, float h, float u, Paint p) {
    float[] at = {20 * u, h - 20 * u, w - 20 * u, h - 20 * u};
    for (int i = 0; i < 4; i += 2) {
      p.setColor(kind == COMIC ? 0xff14121a : 0x5a000000);
      c.drawCircle(at[i], at[i + 1], 7 * u, p);
      p.setColor(kind == COMIC ? 0xfffff3d0 : light(bottom, .25f));
      c.drawCircle(at[i], at[i + 1], 5.2f * u, p);
      p.setColor(kind == COMIC ? 0xff14121a : dark(bottom, .55f));
      p.setStrokeWidth(1.7f * u);
      p.setStyle(Paint.Style.STROKE);
      c.drawLine(at[i] - 3 * u, at[i + 1] - 3 * u, at[i] + 3 * u, at[i + 1] + 3 * u, p);
      c.drawLine(at[i] + 3 * u, at[i + 1] - 3 * u, at[i] - 3 * u, at[i + 1] + 3 * u, p);
      p.setStyle(Paint.Style.FILL);
    }
    RectF r = new RectF();
    for (int i = 0; i < 6; i++) {
      c.save();
      c.translate(w - 64 * u - i * 15 * u, h - 38 * u);
      c.rotate(24);
      r.set(-2.8f * u, -21 * u, 2.8f * u, 21 * u);
      if (kind != COMIC) {
        r.offset(1.2f * u, 1.2f * u);
        p.setColor(0x30ffffff);
        c.drawRoundRect(r, 3 * u, 3 * u, p);
        r.offset(-1.2f * u, -1.2f * u);
      }
      p.setColor(kind == COMIC ? 0xff14121a : 0x78000000);
      c.drawRoundRect(r, 3 * u, 3 * u, p);
      c.restore();
    }
  }

  private void engrave(Canvas c, String s, float x, float y, float size, Typeface face, Paint p) {
    p.setTypeface(face);
    p.setTextSize(size);
    p.setTextAlign(Paint.Align.CENTER);
    p.setColor(kind == PLAIN && engraved == ALL[4].engraved ? 0xffb9b2a2 : kind == COMIC ? 0xfffff3d0 : fade(engraved, .85f));
    c.drawText(s, x, y, p);
    p.setTextAlign(Paint.Align.LEFT);
  }

  /** Through the clear plastic: the board, its tracks and its pieces. */
  private void inside(Canvas c, float w, float h, RectF glass, float u, Paint p) {
    java.util.Random z = new java.util.Random(11);
    float y0 = glass.bottom + 44 * u;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    for (int i = 0; i < 46; i++) {
      float x = z.nextFloat() * w, y = y0 + z.nextFloat() * (h - y0);
      Path t = new Path();
      t.moveTo(x, y);
      for (int k = 0; k < 3; k++) {
        float a = 20 * u + z.nextFloat() * 90 * u, d = (z.nextInt(3) - 1) * a * .5f;
        if (z.nextBoolean()) {
          t.lineTo(x += a, y);
          t.lineTo(x += Math.abs(d), y += d);
        } else {
          t.lineTo(x, y += a);
          t.lineTo(x += d, y += Math.abs(d));
        }
      }
      p.setStrokeWidth((i % 5 == 0 ? 3.4f : 1.7f) * u);
      p.setColor(i % 3 == 0 ? 0x2e9ef7d2 : 0x20ffffff);
      c.drawPath(t, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0x38ffe2a0);
      c.drawCircle(x, y, 3.2f * u, p);
      p.setStyle(Paint.Style.STROKE);
    }
    p.setStyle(Paint.Style.FILL);
    RectF r = new RectF();
    float[][] chips = {{.5f, .42f, 118, 74}, {.18f, .9f, 74, 46}, {.8f, .16f, 62, 40}, {.36f, .13f, 54, 32}};
    for (float[] k : chips) {
      float x = w * k[0], y = y0 + (h - y0) * k[1], a = k[2] * u / 2, b = k[3] * u / 2;
      p.setColor(0x40e6d8a8);
      for (float q = -a + 6 * u; q < a - 3 * u; q += 9 * u) {
        c.drawRect(x + q, y - b - 6 * u, x + q + 4 * u, y - b, p);
        c.drawRect(x + q, y + b, x + q + 4 * u, y + b + 6 * u, p);
      }
      r.set(x - a, y - b, x + a, y + b);
      p.setColor(0x7a0d0a14);
      c.drawRoundRect(r, 4 * u, 4 * u, p);
      p.setColor(0x24ffffff);
      c.drawCircle(r.left + 9 * u, r.top + 9 * u, 3 * u, p);
    }
    shade(p, new LinearGradient(0, y0, w, h, fade(light(top, .2f), .52f), fade(bottom, .62f), Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
    p.setShader(null);
  }

  /** The dots of the printed page, larger toward one side, and rays from behind the screen. */
  private void dots(Canvas c, float w, float h, RectF glass, float u, Paint p) {
    float x0 = w * .5f, y0 = glass.centerY();
    p.setColor(0x38ffffff);
    for (int i = 0; i < 26; i += 2) {
      Path t = new Path();
      t.moveTo(x0, y0);
      for (int k = 0; k < 2; k++) {
        double a = Math.PI * 2 * (i + k) / 26;
        t.lineTo(x0 + (float) Math.cos(a) * h * 1.3f, y0 + (float) Math.sin(a) * h * 1.3f);
      }
      t.close();
      c.drawPath(t, p);
    }
    p.setColor(0xfff08a1a);
    float step = 13 * u;
    for (int j = 0; j * step * .87f < h; j++)
      for (int i = 0; i * step < w + step; i++) {
        float x = i * step + (j % 2) * step / 2, y = j * step * .87f, d = (y / h * .75f + x / w * .35f) - .35f;
        if (d > .06f) c.drawCircle(x, y, Math.min(.5f, d * .62f) * step, p);
      }
  }

  // ---- The light of what is pressed ----------------------------------------------------------------------

  /** How far out of the button its light goes, in points: a thumb covers the button, and what is seen is what is around it. */
  static final int GLOW = 22;

  /** Around a button that is down. out: as far as it goes. */
  void halo(Canvas c, float x, float y, float w, float h, float out) {
    Paint p = new Paint(7);
    if (kind == COMIC) {
      burst(c, x, y, w / 2 - 3, h / 2 - 3, 0, 360, out, p);
      return;
    }
    RectF r = new RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
    float k = h / 2;
    r.inset(-out * .3f, -out * .3f);
    p.setMaskFilter(new BlurMaskFilter(out * .62f, BlurMaskFilter.Blur.NORMAL));
    p.setColor(lamp);
    c.drawRoundRect(r, k + out * .3f, k + out * .3f, p);
    p.setMaskFilter(null);
    r.inset(out * .2f, out * .2f);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(out * .11f);
    p.setColor(light(lamp, .55f));
    c.drawRoundRect(r, k + out * .1f, k + out * .1f, p);
  }

  /** The same for the cross: only on the side to where it leans. */
  void beam(Canvas c, float x, float y, float size, int held, float out) {
    Paint p = new Paint(7);
    float s = size / 2, to = (float) Math.toDegrees(Math.atan2(down(held), right(held)));
    if (kind == COMIC) {
      burst(c, x, y, s - 3, s - 3, to - 54, 108, out, p);
      return;
    }
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    RectF r = new RectF(x - s, y - s, x + s, y + s);
    p.setMaskFilter(new BlurMaskFilter(out * .55f, BlurMaskFilter.Blur.NORMAL));
    p.setStrokeWidth(out * .8f);
    p.setColor(lamp);
    c.drawArc(r, to - 40, 80, false, p);
    p.setMaskFilter(null);
    r.inset(-out * .1f, -out * .1f);
    p.setStrokeWidth(out * .13f);
    p.setColor(light(lamp, .55f));
    c.drawArc(r, to - 40, 80, false, p);
  }

  private static int right(int held) {
    return (held >> 3 & 1) - (held >> 2 & 1);
  }

  private static int down(int held) {
    return (held >> 1 & 1) - (held & 1);
  }

  /** The points of a blow, as in the comic books, that come from behind it. a, b: half of what it is behind; from, sweep: which part of the turn. */
  private void burst(Canvas c, float x, float y, float a, float b, float from, float sweep, float out, Paint p) {
    int n = Math.round(sweep / 360 * Math.max(16, (a + b) / out * 3.4f));
    boolean whole = sweep >= 360;
    float square = a - b;
    Path t = new Path();
    for (int i = 0; i <= 2 * n; i++) {
      if (whole && i == 2 * n) break;
      double g = Math.toRadians(from + sweep * i / (2 * n));
      float far = i % 2 == 0 ? 0 : out * (i % 4 == 1 ? .97f : .66f), cos = (float) Math.cos(g), sin = (float) Math.sin(g);
      // A long one is a round one that was pulled to the sides.
      float px = x + cos * (b + far) + square * Math.max(-1, Math.min(1, cos * 1.6f)), py = y + sin * (b + far);
      if (i == 0) t.moveTo(px, py);
      else t.lineTo(px, py);
    }
    if (!whole) t.lineTo(x, y);
    t.close();
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xffffffff);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(out * .12f);
    p.setColor(0xff14121a);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.FILL);
  }

  // ---- The pieces --------------------------------------------------------------------------------------

  /** The dish and the cross. held: up 1, down 2, left 4, right 8. */
  void cross(Canvas c, float x, float y, float size, int held) {
    float s = size / 2, arm = s * .33f, reach = s * .84f, u = size / 220;
    Paint p = new Paint(7);
    RectF r = new RectF();
    if (kind == COMIC) {
      p.setColor(0xff14121a);
      c.drawCircle(x, y, s, p);
      p.setColor(0xfffff3d0);
      c.drawCircle(x, y, s - 5 * u, p);
    } else {
      shade(p, new RadialGradient(x, y - s * .15f, s * 1.1f, new int[] {fade(dark(bottom, .55f), .95f), fade(dark(bottom, .4f), .8f), fade(bottom, .0f)}, new float[] {0, .86f, .93f}, Shader.TileMode.CLAMP));
      c.drawCircle(x, y, s, p);
      p.setShader(null);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2 * u);
      shade(p, new LinearGradient(x, y - s, x, y + s, 0x50000000, 0x48ffffff, Shader.TileMode.CLAMP));
      c.drawCircle(x, y, s - 2 * u, p);
      p.setShader(null);
      p.setStyle(Paint.Style.FILL);
    }
    float round = arm * .34f;
    // It is one piece, on a ball in the middle: the side that is pressed goes down and looks shorter, and the other one comes up.
    float dx = right(held), dy = down(held), sunk = reach * .945f, up = reach * 1.012f;
    Path t = plus(x, y, arm, dy < 0 ? sunk : dy > 0 ? up : reach, dy > 0 ? sunk : dy < 0 ? up : reach, dx < 0 ? sunk : dx > 0 ? up : reach, dx > 0 ? sunk : dx < 0 ? up : reach, round);
    if (kind != COMIC) {
      p.setMaskFilter(new BlurMaskFilter(9 * u, BlurMaskFilter.Blur.NORMAL));
      p.setColor(0x9a000000);
      c.save();
      c.translate(-dx * 6 * u, 7 * u - dy * 6 * u);
      c.drawPath(t, p);
      c.restore();
      p.setMaskFilter(null);
      p.setColor(dark(plate, .45f));
      c.save();
      c.translate(-dx * 2.5f * u, 4 * u - dy * 2.5f * u);
      c.drawPath(t, p);
      c.restore();
    }
    shade(p, new LinearGradient(x - reach, y - reach, x + reach, y + reach, light(plate, kind == COMIC ? .0f : .2f), kind == COMIC ? plate : dark(plate, .12f), Shader.TileMode.CLAMP));
    c.drawPath(t, p);
    if (held != 0) {
      // The light falls less on what goes down.
      float n = (float) Math.hypot(dx, dy), ex = dx / n * reach, ey = dy / n * reach;
      shade(p, new LinearGradient(x - ex, y - ey, x + ex, y + ey, new int[] {0x2cffffff, 0, 0x78000000}, new float[] {0, .45f, 1}, Shader.TileMode.CLAMP));
      c.drawPath(t, p);
    }
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(kind == COMIC ? 5 * u : 1.6f * u);
    p.setColor(kind == COMIC ? 0xff14121a : 0x30ffffff);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.FILL);
    // The hollow for the thumb.
    float mid = arm * .74f;
    shade(p, new LinearGradient(x, y - mid, x, y + mid, 0x55000000, 0x24ffffff, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, mid, p);
    p.setShader(null);
    for (int i = 0; i < 4; i++) {
      boolean on = (held & 1 << i) != 0;
      float far = on ? sunk : reach;
      c.save();
      c.rotate(new int[] {0, 180, 270, 90}[i], x, y);
      if (on) {
        int lit = kind == COMIC ? 0xffffd23a : lamp;
        shade(p, new LinearGradient(x, y - far, x, y - arm, fade(lit, .75f), fade(lit, .0f), Shader.TileMode.CLAMP));
        r.set(x - arm + 2 * u, y - far + 2 * u, x + arm - 2 * u, y - arm * .6f);
        c.drawRoundRect(r, round, round, p);
        p.setShader(null);
      }
      Path a = new Path();
      float top_ = y - far + arm * .42f, b = arm * .4f;
      a.moveTo(x, top_);
      a.lineTo(x + b, top_ + b * 1.15f);
      a.lineTo(x - b, top_ + b * 1.15f);
      a.close();
      p.setColor(on ? kind == COMIC ? 0xff14121a : 0xffffffff : kind == COMIC ? 0xfffff3d0 : 0x6affffff);
      c.drawPath(a, p);
      c.restore();
    }
  }

  /** Where the stick lives: the same dish as the one of the cross. held: up 1, down 2, left 4, right 8. */
  void well(Canvas c, float x, float y, float size, int held) {
    float s = size / 2, u = size / 180;
    Paint p = new Paint(7);
    if (kind == COMIC) {
      p.setColor(0xff14121a);
      c.drawCircle(x, y, s, p);
      p.setColor(0xfffff3d0);
      c.drawCircle(x, y, s - 5 * u, p);
      p.setColor(0xff2a2733);
      c.drawCircle(x, y, s * .8f, p);
    } else {
      shade(p, new LinearGradient(x, y - s, x, y + s, dark(bottom, .5f), light(top, .1f), Shader.TileMode.CLAMP));
      c.drawCircle(x, y, s, p);
      // It goes down to the dark, where the arm of the stick comes from.
      shade(p, new RadialGradient(x, y + s * .06f, s * .95f, new int[] {0xff05070b, 0xff0b0f15, dark(bottom, .62f)}, new float[] {0, .7f, 1}, Shader.TileMode.CLAMP));
      c.drawCircle(x, y, s * .94f, p);
      p.setShader(null);
    }
    p.setStyle(Paint.Style.FILL);
    for (int i = 0; i < 4; i++) {
      boolean on = (held & 1 << i) != 0;
      c.save();
      c.rotate(new int[] {0, 180, 270, 90}[i], x, y);
      Path a = new Path();
      float b = s * .085f, t = y - s * .9f;
      a.moveTo(x, t);
      a.lineTo(x + b, t + b * 1.15f);
      a.lineTo(x - b, t + b * 1.15f);
      a.close();
      p.setColor(on ? kind == COMIC ? 0xffd8433c : lamp : kind == COMIC ? 0xff14121a : 0x6affffff);
      c.drawPath(a, p);
      c.restore();
    }
  }

  /** What the thumb pushes: rubber, with a rim and a hollow. on: under the thumb. */
  void cap(Canvas c, float x, float y, float size, boolean on) {
    float s = size / 2, u = size / 100;
    Paint p = new Paint(7);
    if (kind == COMIC) {
      p.setColor(0xff14121a);
      c.drawCircle(x, y + 3 * u, s, p);
      p.setColor(on ? 0xffffd23a : plate);
      c.drawCircle(x, y, s - 5 * u, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(4 * u);
      p.setColor(0xff14121a);
      c.drawCircle(x, y, s - 4 * u, p);
      c.drawCircle(x, y, s * .6f, p);
      p.setStyle(Paint.Style.FILL);
      return;
    }
    shade(p, new RadialGradient(x, y + 8 * u, s * 1.14f, new int[] {0xb0000000, 0xb0000000, 0x00000000}, new float[] {0, .8f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y + 8 * u, s * 1.14f, p);
    int rubber = 0xff232a34;
    shade(p, new LinearGradient(x, y - s, x, y + s, new int[] {light(rubber, .36f), light(rubber, .1f), dark(rubber, .55f)}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, s * .97f, p);
    shade(p, new LinearGradient(x, y - s * .8f, x, y + s * .8f, dark(rubber, .5f), light(rubber, .24f), Shader.TileMode.CLAMP));
    c.drawCircle(x, y, s * .78f, p);
    shade(p, new RadialGradient(x, y + s * .2f, s * .95f, on ? new int[] {mix(lamp, 0xffffffff, .2f), dark(lamp, .45f), dark(lamp, .72f)} : new int[] {light(rubber, .22f), light(rubber, .06f), dark(rubber, .3f)}, null, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, s * .72f, p);
    p.setShader(null);
    p.setColor(0x30ffffff);
    for (int i = 0; i < 24; i++) {
      double a = Math.toRadians(i * 15);
      c.drawCircle(x + (float) Math.cos(a) * s * .875f, y + (float) Math.sin(a) * s * .875f, s * .026f, p);
    }
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.4f * u);
    p.setColor(0x48ffffff);
    c.drawCircle(x, y, s * .96f, p);
    p.setStyle(Paint.Style.FILL);
  }

  /** a: half of how wide each arm is; up, down, left, right: how far each one goes; k: how round the corners are. */
  private static Path plus(float x, float y, float a, float up, float down, float left, float right, float k) {
    Path p = new Path();
    p.moveTo(x - a + k, y - up);
    p.lineTo(x + a - k, y - up);
    p.quadTo(x + a, y - up, x + a, y - up + k);
    p.lineTo(x + a, y - a);
    p.lineTo(x + right - k, y - a);
    p.quadTo(x + right, y - a, x + right, y - a + k);
    p.lineTo(x + right, y + a - k);
    p.quadTo(x + right, y + a, x + right - k, y + a);
    p.lineTo(x + a, y + a);
    p.lineTo(x + a, y + down - k);
    p.quadTo(x + a, y + down, x + a - k, y + down);
    p.lineTo(x - a + k, y + down);
    p.quadTo(x - a, y + down, x - a, y + down - k);
    p.lineTo(x - a, y + a);
    p.lineTo(x - left + k, y + a);
    p.quadTo(x - left, y + a, x - left, y + a - k);
    p.lineTo(x - left, y - a + k);
    p.quadTo(x - left, y - a, x - left + k, y - a);
    p.lineTo(x - a, y - a);
    p.lineTo(x - a, y - up + k);
    p.quadTo(x - a, y - up, x - a + k, y - up);
    p.close();
    return p;
  }

  /** A round button with its letter. */
  void round(Canvas c, float x, float y, float size, int face, String s, Typeface type, boolean down) {
    float r = size / 2 * .88f, u = size / 90;
    Paint p = new Paint(7);
    if (kind == COMIC) {
      p.setColor(0xff14121a);
      c.drawCircle(x + 4 * u, y + 5 * u, r, p);
      if (down) {
        // All the way in: it covers the shadow it had.
        x += 4 * u;
        y += 5 * u;
      }
      c.drawCircle(x, y, r, p);
      p.setColor(down ? dark(face, .12f) : face);
      c.drawCircle(x, y, r - 4 * u, p);
      p.setColor(0x66ffffff);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(4 * u);
      p.setStrokeCap(Paint.Cap.ROUND);
      c.drawArc(new RectF(x - r + 11 * u, y - r + 11 * u, x + r - 11 * u, y + r - 11 * u), 188, 62, false, p);
      p.setStyle(Paint.Style.FILL);
    } else {
      // The well it goes into.
      shade(p, new LinearGradient(x, y - r, x, y + r, 0x70000000, 0x30ffffff, Shader.TileMode.CLAMP));
      c.drawCircle(x, y, size / 2 * .985f, p);
      p.setShader(null);
      p.setColor(fade(dark(bottom, .5f), .9f));
      c.drawCircle(x, y, size / 2 * .94f, p);
      if (down) {
        // At the bottom of the well: smaller, darker, and with the shadow of the wall on it.
        float well = size / 2 * .94f;
        r *= .95f;
        y += 2.5f * u;
        shade(p, new RadialGradient(x, y + r * .5f, r * 1.7f, new int[] {light(face, .1f), dark(face, .12f), dark(face, .42f)}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        shade(p, new RadialGradient(x, y + r * .2f, r * 1.24f, new int[] {0, 0, 0x96000000}, new float[] {0, .7f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f * u);
        shade(p, new LinearGradient(x, y - well, x, y + well, 0xb0000000, fade(lamp, .8f), Shader.TileMode.CLAMP));
        c.drawCircle(x, y - 2.5f * u, well, p);
      } else {
        p.setMaskFilter(new BlurMaskFilter(7 * u, BlurMaskFilter.Blur.NORMAL));
        p.setColor(0x90000000);
        c.drawCircle(x, y + 5 * u, r * .96f, p);
        p.setMaskFilter(null);
        p.setColor(dark(face, .45f));
        c.drawCircle(x, y + 2 * u, r, p);
        y -= 2.5f * u;
        shade(p, new RadialGradient(x - r * .3f, y - r * .45f, r * 1.7f, new int[] {light(face, .34f), face, dark(face, .26f)}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r - u, p);
        shade(p, new LinearGradient(x, y - r, x, y + r * .3f, 0x66ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.2f * u);
        c.drawCircle(x, y, r - 3 * u, p);
      }
      p.setStyle(Paint.Style.FILL);
      p.setShader(null);
    }
    int shape = s.length() == 1 ? SHAPES.indexOf(s) : -1;
    if (shape >= 0) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(r * .155f);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setColor(key != 0 ? letter(face) : (kind == COMIC ? new int[] {0xffcf3f88, 0xff2b6fd6, 0xffe6352b, 0xff1c9464} : new int[] {0xffe88db8, 0xff82abf2, 0xfff26a61, 0xff43cc9e})[shape]);
      symbol(c, shape, x, y, r * .46f, p);
      return;
    }
    float tall = room(s, r * (s.length() > 2 ? .62f : s.length() > 1 ? .72f : .98f), r * (s.length() > 4 ? 1.44f : 1.56f), type, p);
    int cut = tall < r * .46f ? cut(s) : 0;
    if (cut == 0) {
      write(c, s, x, y, tall, letter(face), type, down, p);
      return;
    }
    // Too much for one line: two, that can be read.
    String a = s.substring(0, cut).trim(), b = s.substring(cut).trim();
    tall = Math.min(room(a, r * .54f, r * 1.42f, type, p), room(b, r * .54f, r * 1.42f, type, p));
    write(c, a, x, y - tall * .58f, tall, letter(face), type, down, p);
    write(c, b, x, y + tall * .58f, tall, letter(face), type, down, p);
  }

  /** The four buttons that have a sign, and not a letter. The fonts of Android 4.4 have them small, or do not have them. */
  static final String SHAPES = "□✕○△";

  /** How wide a name is, where each sign takes the room of a large letter. */
  private static float wide(String s, Paint p) {
    float w = 0;
    int from = 0;
    for (int i = 0; i <= s.length(); i++)
      if (i == s.length() || SHAPES.indexOf(s.charAt(i)) >= 0) {
        if (i > from) w += p.measureText(s.substring(from, i));
        if (i < s.length()) w += p.getTextSize() * .92f;
        from = i + 1;
      }
    return w;
  }

  /** A name with signs in it, from x on. */
  private void mixed(Canvas c, String s, float x, float y, float size, int color, Paint p) {
    Rect b = new Rect();
    p.setTextAlign(Paint.Align.LEFT);
    p.getTextBounds("X", 0, 1, b);
    float by = y - (b.top + b.bottom) / 2f;
    int from = 0;
    for (int i = 0; i <= s.length(); i++) {
      int shape = i < s.length() ? SHAPES.indexOf(s.charAt(i)) : -1;
      if (i < s.length() && shape < 0) continue;
      if (i > from) {
        String t = s.substring(from, i);
        p.setStyle(Paint.Style.FILL);
        if (kind != COMIC) {
          p.setColor(0x55000000);
          c.drawText(t, x, by + size * .045f, p);
        }
        p.setColor(color);
        c.drawText(t, x, by, p);
        x += p.measureText(t);
      }
      if (shape >= 0) {
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(size * .12f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        symbol(c, shape, x + size * .46f, y, size * .33f, p);
        p.setStyle(Paint.Style.FILL);
        x += size * .92f;
      }
      from = i + 1;
    }
  }

  /** The four that have no letter: a square, a cross, a circle and a triangle. */
  private static void symbol(Canvas c, int shape, float x, float y, float r, Paint p) {
    if (shape == 2) {
      c.drawCircle(x, y, r * 1.04f, p);
      return;
    }
    Path t = new Path();
    float q = r * .88f;
    if (shape == 0) t.addRect(x - q, y - q, x + q, y + q, Path.Direction.CW);
    else if (shape == 1) {
      t.moveTo(x - q, y - q);
      t.lineTo(x + q, y + q);
      t.moveTo(x + q, y - q);
      t.lineTo(x - q, y + q);
    } else {
      t.moveTo(x, y - r * 1.12f);
      t.lineTo(x + r * 1.08f, y + r * .74f);
      t.lineTo(x - r * 1.08f, y + r * .74f);
      t.close();
    }
    c.drawPath(t, p);
  }

  /** Where a long name may be cut in two, the nearest to the middle: before a "+", at a space, or between two arrows. 0: nowhere. */
  private static int cut(String s) {
    int best = 0, n = s.length();
    for (int i = 1; i < n; i++) {
      char a = s.charAt(i - 1), b = s.charAt(i);
      if (b != '+' && b != ' ' && (a == '+' || Character.isLetterOrDigit(a) || Character.isLetterOrDigit(b))) continue;
      if (best == 0 || Math.abs(2 * i - n) < Math.abs(2 * best - n)) best = i;
    }
    return best;
  }

  /** The size for the words to fit. */
  private static float room(String s, float size, float wide, Typeface type, Paint p) {
    p.setTypeface(type);
    p.setTextSize(size);
    float w = wide(s, p);
    return w > wide ? size * wide / w : size;
  }

  private void write(Canvas c, String s, float x, float y, float size, int color, Typeface type, boolean down, Paint p) {
    p.setTypeface(type);
    p.setTextSize(size);
    p.setTextAlign(Paint.Align.CENTER);
    Rect b = new Rect();
    for (int i = 0; i < SHAPES.length(); i++)
      if (s.indexOf(SHAPES.charAt(i)) >= 0) {
        mixed(c, s, x - wide(s, p) / 2, y, size, color, p);
        return;
      }
    p.getTextBounds(s, 0, s.length(), b);
    float by = y - (b.top + b.bottom) / 2f;
    if (kind != COMIC) {
      p.setColor(0x55000000);
      c.drawText(s, x, by + size * .045f, p);
    }
    p.setColor(color);
    c.drawText(s, x, by, p);
    p.setTextAlign(Paint.Align.LEFT);
  }

  /** A long button: the ones of the shoulders and the small ones in the middle. icon: instead of the words. */
  void pill(Canvas c, float x, float y, float w, float h, String s, Path icon, Typeface type, boolean down) {
    pill(c, x, y, w, h, s, icon, type, down, 0);
  }

  /** own: a colour of its own. 0: the one of the material. */
  void pill(Canvas c, float x, float y, float w, float h, String s, Path icon, Typeface type, boolean down, int own) {
    Paint p = new Paint(7);
    RectF r = new RectF(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
    float u = h / 40, k = h * .5f;
    int face = own != 0 ? own : kind == COMIC ? 0xfffff3d0 : kind == CLEAR ? 0xff4a3a75 : light(plate, .12f);
    if (kind == COMIC) {
      p.setColor(0xff14121a);
      r.inset(2 * u, 2 * u);
      r.offset(3 * u, 4 * u);
      c.drawRoundRect(r, k, k, p);
      if (!down) r.offset(-3 * u, -4 * u);
      c.drawRoundRect(r, k, k, p);
      r.inset(3.2f * u, 3.2f * u);
      p.setColor(down ? own != 0 ? dark(face, .12f) : 0xffffd23a : face);
      c.drawRoundRect(r, k, k, p);
    } else {
      shade(p, new LinearGradient(x, r.top, x, r.bottom, 0x66000000, 0x34ffffff, Shader.TileMode.CLAMP));
      c.drawRoundRect(r, k, k, p);
      p.setShader(null);
      r.inset(2.4f * u, 2.4f * u);
      p.setColor(dark(face, down ? .7f : .5f));
      c.drawRoundRect(r, k, k, p);
      if (down) {
        r.inset(1.6f * u, 1.6f * u);
        r.offset(0, 1.2f * u);
        shade(p, new LinearGradient(x, r.top, x, r.bottom, new int[] {dark(face, .55f), dark(face, .2f), dark(face, .06f)}, new float[] {0, .34f, 1}, Shader.TileMode.CLAMP));
      } else {
        r.bottom -= 2.6f * u;
        shade(p, new LinearGradient(x, r.top, x, r.bottom, light(face, .2f), dark(face, .1f), Shader.TileMode.CLAMP));
      }
      c.drawRoundRect(r, k, k, p);
      p.setShader(null);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1.2f * u);
      p.setColor(down ? fade(lamp, .5f) : 0x26ffffff);
      r.inset(.8f * u, .8f * u);
      c.drawRoundRect(r, k, k, p);
      p.setStyle(Paint.Style.FILL);
    }
    int color = own != 0 ? letter(face) : kind == COMIC ? 0xff14121a : down ? lamp : 0xe6ffffff;
    if (icon != null) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setColor(color);
      p.setStrokeWidth(1.9f);
      c.save();
      float z = h * .6f / 24;
      c.translate(r.centerX() - 12 * z, r.centerY() - 12 * z);
      c.scale(z, z);
      c.drawPath(icon, p);
      c.restore();
    } else write(c, s, r.centerX(), r.centerY(), room(s, h * (own != 0 ? .46f : .4f), r.width() - h * .7f, type, p), color, type, down, p);
  }

  /** The light that says that it is on. */
  void lamp(Canvas c, float x, float y, float u, boolean on) {
    Paint p = new Paint(7);
    p.setColor(on ? fade(lamp, .28f) : 0);
    c.drawCircle(x, y, 8 * u, p);
    p.setColor(on ? lamp : 0xff2a2f38);
    c.drawCircle(x, y, 4 * u, p);
    p.setColor(0x99ffffff);
    c.drawCircle(x - 1.2f * u, y - 1.2f * u, 1.3f * u, p);
  }
}
