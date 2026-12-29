package os.cloudpanels.play;

import android.graphics.*;
import os.cloudpanels.cloude.Ink;

/**
 * The buttons that float over the picture: round, clear as glass, with the drawing of what they do, as in the games made for phones.
 * There is no console around them, only the game. Each one is painted once, to a picture of its own.
 */
final class Glass {
  /** The small words have their letters where they belong, and not each one on the nearest dot. */
  private static final int SHARP = Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG;
  /** The light of the one that is pressed, and of the first of them all. */
  final int color;

  Glass(int color) {
    this.color = color;
  }

  private static void shade(Paint p, Shader s) {
    p.setColor(0xff000000);
    p.setShader(s);
  }

  // ---- A whole one --------------------------------------------------------------------------------------------------

  /** Whatever it is, in its place: over the game, and in the small picture that shows what the AI made. named: with the name under the drawing. */
  void key(Canvas c, Layout.Key b, float x, float y, float w, float h, boolean down, boolean named, Typeface strong, Typeface plain) {
    if (b.icon != null) pill(c, x, y, w, h, "", Pad.icon(b.icon), plain, down);
    else if (b.kind == Layout.PILL) pill(c, x, y, w, h, b.name, null, b.name.length() < 3 ? strong : plain, down);
    else {
      String sign = b.deed != null ? b.deed.sign : "";
      Glass g = b.combo != null && b.combo.color > 0 ? new Glass(Combo.COLORS[b.combo.color]) : this;
      g.round(c, x, y, w, sign, b.name, named ? b.name : "", b.first || g != this, down, strong, b.deed != null ? b.deed.strength : 0);
    }
  }

  /** All of them, and the stick where it rests: a picture of the whole screen. u: how large a point is in it. */
  void all(Canvas c, Layout l, float w, float h, float u, boolean named, Typeface strong, Typeface plain) {
    for (Layout.Key b : l.keys) {
      if (!b.on) continue;
      float x = b.x * w, y = b.y * h, a = b.size * u, t = b.high() * u;
      if (b.kind == Layout.STICK) {
        ring(c, x, y, a, 0, l.plan != null && l.plan.four, false);
        knob(c, x, y, a * KNOB, false, "");
      } else key(c, b, x, y, a, t, false, named, strong, plain);
    }
  }

  // ---- The round ones -------------------------------------------------------------------------------------------

  void round(Canvas c, float x, float y, float size, String sign, String letters, String name, boolean first, boolean down, Typeface face) {
    round(c, x, y, size, sign, letters, name, first, down, face, 0);
  }

  /**
   * sign: the drawing; empty: the letters. name: what is written under the drawing; empty: nothing. first: the one of every moment.
   * strength: of the same attack, the weak one has one dot above the drawing, the medium one two, and the strong one three.
   */
  void round(Canvas c, float x, float y, float size, String sign, String letters, String name, boolean first, boolean down, Typeface face, int strength) {
    float r = size / 2;
    Paint p = new Paint(SHARP);
    disc(c, x, y, r, first, down, p);
    boolean drawn = !sign.isEmpty(), named = drawn && !name.isEmpty() && size > 58;
    int ink = down ? 0xff10151d : 0xf7ffffff;
    if (drawn) {
      float line = Math.max(9.5f, size * .137f), low = strength > 0 ? size * .035f : 0;
      p.setTypeface(face);
      p.setTextSize(line);
      // A name of two words takes two lines: in one, nobody would read it.
      int cut = named && p.measureText(name) > size * .58f ? half(name) : -1;
      p.setColor(ink);
      if (!down) p.setShadowLayer(size * .03f, 0, size * .012f, 0x99000000);
      Signs.draw(c, sign, x, y + low - (cut > 0 ? size * .13f : named ? size * .085f : 0), size * (cut > 0 ? .38f : named ? .47f : .58f) - low, p);
      for (int i = 0; i < strength; i++) c.drawCircle(x + (i - (strength - 1) / 2f) * size * .1f, y - size * .38f, size * .032f, p);
      p.clearShadowLayer();
      if (cut > 0) {
        write(c, name.substring(0, cut), x, y + size * .19f, size * .78f, line, face, ink, down, p);
        write(c, name.substring(cut + 1), x, y + size * .325f, size * .64f, line, face, ink, down, p);
      } else if (named) write(c, name, x, y + size * .31f, size * .66f, line, face, ink, down, p);
    } else write(c, letters, x, y, size * .74f, size * (letters.length() == 1 ? .46f : .3f), face, ink, down, p);
  }

  /** The space that leaves the two halves most alike. Below zero: it is one word. */
  private static int half(String s) {
    int best = -1;
    for (int i = s.indexOf(' '); i > 0; i = s.indexOf(' ', i + 1)) if (best < 0 || Math.abs(s.length() - 1 - 2 * i) < Math.abs(s.length() - 1 - 2 * best)) best = i;
    return best;
  }

  /** The glass itself: dark enough for white to be read on it, whatever is behind. */
  private void disc(Canvas c, float x, float y, float r, boolean first, boolean down, Paint p) {
    float edge = Math.max(1.6f, r * .048f);
    if (down) {
      shade(p, new RadialGradient(x, y, r, new int[] {0xf2ffffff, Skin.fade(Skin.mix(color, 0xffffffff, .45f), .95f)}, new float[] {.35f, 1}, Shader.TileMode.CLAMP));
      c.drawCircle(x, y, r - edge * .5f, p);
      p.setShader(null);
      return;
    }
    shade(p, new RadialGradient(x, y - r * .25f, r * 1.3f, first ? new int[] {Skin.fade(Skin.mix(color, 0xff000000, .55f), .5f), Skin.fade(Skin.mix(color, 0xff000000, .72f), .66f)} : new int[] {0x5c0a0f16, 0x8a05080d}, null, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r - edge * .5f, p);
    // A little light falls on it from above.
    shade(p, new LinearGradient(x, y - r, x, y + r * .15f, 0x38ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r - edge, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    // Dark outside of the white: on a bright sky, the white alone is lost.
    p.setStrokeWidth(edge * .9f);
    p.setColor(0x59000000);
    c.drawCircle(x, y, r - edge * .45f, p);
    p.setStrokeWidth(edge);
    p.setColor(first ? Skin.fade(Skin.mix(color, 0xffffffff, .35f), .95f) : 0xc8ffffff);
    c.drawCircle(x, y, r - edge * 1.35f, p);
    p.setStyle(Paint.Style.FILL);
  }

  private static void write(Canvas c, String s, float x, float y, float wide, float size, Typeface face, int ink, boolean down, Paint p) {
    if (s.isEmpty()) return;
    String icon = s.equals("□") ? "square" : s.equals("✕") ? "cross" : s.equals("○") ? "circle" : s.equals("△") ? "triangle" : null;
    if (icon != null) {
      float k = size * 1.05f / 24;
      p.setColor(ink);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2.7f);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      c.save();
      c.translate(x - 12 * k, y - 12 * k);
      c.scale(k, k);
      c.drawPath(Ink.icon(icon), p);
      c.restore();
      p.setStyle(Paint.Style.FILL);
      return;
    }
    p.setTypeface(face);
    p.setTextSize(size);
    float w = p.measureText(s);
    if (w > wide) p.setTextSize(size * Math.max(.68f, wide / w));
    if (p.measureText(s) > wide * 1.06f) {
      // Not even smaller: what fits.
      int n = s.length();
      while (n > 1 && p.measureText(s.substring(0, n) + ".") > wide * 1.06f) n--;
      s = s.substring(0, n).trim() + ".";
    }
    p.setTextAlign(Paint.Align.CENTER);
    p.setColor(ink);
    if (!down) p.setShadowLayer(2.4f, 0, 1, 0xb0000000);
    c.drawText(s, x, y - (p.ascent() + p.descent()) / 2, p);
    p.clearShadowLayer();
    p.setTextAlign(Paint.Align.LEFT);
  }

  // ---- The long and the small ones ---------------------------------------------------------------------------------

  void pill(Canvas c, float x, float y, float w, float h, String s, Path icon, Typeface face, boolean down) {
    float k = h / 2, edge = Math.max(1.4f, h * .04f);
    Paint p = new Paint(SHARP);
    RectF r = new RectF(x - w / 2 + edge, y - k + edge, x + w / 2 - edge, y + k - edge);
    if (down) {
      p.setColor(Skin.fade(Skin.mix(color, 0xffffffff, .6f), .95f));
      c.drawRoundRect(r, k, k, p);
    } else {
      p.setColor(0x7a070b11);
      c.drawRoundRect(r, k, k, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(edge);
      p.setColor(0xa8ffffff);
      c.drawRoundRect(r, k, k, p);
      p.setStyle(Paint.Style.FILL);
    }
    int ink = down ? 0xff10151d : 0xf2ffffff;
    if (icon == null) {
      write(c, s, x, y, w * .8f, h * (s.length() > 3 ? .42f : .54f), face, ink, down, p);
      return;
    }
    float q = Math.min(w, h) * .5f / 24;
    p.setColor(ink);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.4f);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    c.save();
    c.translate(x - 12 * q, y - 12 * q);
    c.scale(q, q);
    c.drawPath(icon, p);
    c.restore();
  }

  /** Around the one that is down. */
  void halo(Canvas c, float x, float y, float w, float h, float out) {
    Paint p = new Paint(SHARP);
    float k = h / 2;
    RectF r = new RectF(x - w / 2, y - k, x + w / 2, y + k);
    p.setMaskFilter(new BlurMaskFilter(out * .55f, BlurMaskFilter.Blur.NORMAL));
    p.setColor(Skin.fade(color, .85f));
    r.inset(-out * .18f, -out * .18f);
    c.drawRoundRect(r, k + out * .18f, k + out * .18f, p);
    p.setMaskFilter(null);
  }

  // ---- The stick ------------------------------------------------------------------------------------------------------

  /** How large the part under the thumb is, next to the whole. */
  static final float KNOB = .44f;

  /** Where the stick lives. held: up 1, down 2, left 4, right 8. four: only to the four sides. far: it is all the way there, where it does something more. */
  void ring(Canvas c, float x, float y, float size, int held, boolean four, boolean far) {
    float r = size / 2, edge = size * .014f;
    Paint p = new Paint(SHARP);
    shade(p, new RadialGradient(x, y, r, new int[] {0x2e05080d, 0x4a05080d, 0x7005080d}, new float[] {0, .7f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r - edge, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(edge * 1.2f);
    p.setColor(0x4d000000);
    c.drawCircle(x, y, r - edge * .6f, p);
    p.setStrokeWidth(edge * 1.5f);
    p.setColor(0x8cffffff);
    c.drawCircle(x, y, r - edge * 1.7f, p);
    if (held != 0) {
      float to = (float) Math.toDegrees(Math.atan2((held >> 1 & 1) - (held & 1), (held >> 3 & 1) - (held >> 2 & 1)));
      RectF q = new RectF(x - r + edge * 1.7f, y - r + edge * 1.7f, x + r - edge * 1.7f, y + r - edge * 1.7f);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeWidth(edge * (far ? 4.6f : 3.4f));
      p.setColor(far ? color : 0xf2ffffff);
      c.drawArc(q, to - (far ? 34 : 24), far ? 68 : 48, false, p);
    }
    p.setStyle(Paint.Style.FILL);
    // The sides it may go to.
    for (int i = 0; i < (four ? 4 : 8); i++) {
      double a = Math.toRadians(four ? i * 90 : i * 45);
      boolean wide = i % 2 == 0 || four;
      float d = r * .79f, px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
      p.setColor(wide ? 0xb8ffffff : 0x60ffffff);
      if (!wide) {
        c.drawCircle(px, py, size * .011f, p);
        continue;
      }
      float s = size * .034f;
      c.save();
      c.translate(px, py);
      c.rotate((float) Math.toDegrees(a));
      Path t = new Path();
      t.moveTo(s * .7f, 0);
      t.lineTo(-s * .5f, s);
      t.lineTo(-s * .5f, -s);
      t.close();
      c.drawPath(t, p);
      c.restore();
    }
  }

  /** What the thumb pushes. sign: what it does when it is all the way there; empty: nothing. */
  void knob(Canvas c, float x, float y, float size, boolean on, String sign) {
    float r = size / 2, edge = size * .035f;
    Paint p = new Paint(SHARP);
    int body = on ? Skin.mix(color, 0xffffffff, .55f) : 0xffffffff;
    p.setColor(0x52000000);
    c.drawCircle(x, y + edge * .6f, r, p);
    shade(p, new RadialGradient(x, y - r * .4f, r * 1.7f, Skin.fade(body, on ? .92f : .5f), Skin.fade(Skin.mix(body, 0xff000000, on ? .22f : .4f), on ? .86f : .42f), Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r - edge * .5f, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(edge);
    p.setColor(on ? 0xf2ffffff : 0xc0ffffff);
    c.drawCircle(x, y, r - edge, p);
    p.setStyle(Paint.Style.FILL);
    if (sign.isEmpty()) return;
    p.setColor(on ? 0xff10151d : 0xe6ffffff);
    Signs.draw(c, sign, x, y, size * .56f, p);
  }

  // ---- Behind them, with the tablet upright ------------------------------------------------------------------------------

  /** There is no picture under the hands then: a dark place, with a little of the colour of the game. glass: where the picture is. */
  void table(Canvas c, float w, float h, RectF glass, float u) {
    Paint p = new Paint(SHARP);
    shade(p, new LinearGradient(0, 0, 0, h, 0xff111823, 0xff06090e, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
    float y = (glass.bottom + h) / 2 + 40 * u;
    shade(p, new RadialGradient(w * .8f, y + 40 * u, w * .62f, Skin.fade(color, .2f), Skin.fade(color, 0), Shader.TileMode.CLAMP));
    c.drawRect(0, glass.bottom, w, h, p);
    shade(p, new RadialGradient(w * .2f, y + 40 * u, w * .5f, 0x1cffffff, 0x00ffffff, Shader.TileMode.CLAMP));
    c.drawRect(0, glass.bottom, w, h, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2 * u);
    p.setColor(Skin.fade(color, .55f));
    c.drawRoundRect(new RectF(glass.left - 4 * u, glass.top - 4 * u, glass.right + 4 * u, glass.bottom + 4 * u), 8 * u, 8 * u, p);
    p.setStyle(Paint.Style.FILL);
  }
}
