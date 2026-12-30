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
    String name = b.label();
    int own = b.look != null && b.look.color != 0 ? b.look.color : b.combo != null && b.combo.color > 0 ? Combo.COLORS[b.combo.color] : 0;
    Glass g = own != 0 ? new Glass(own) : this;
    if (b.icon != null) pill(c, x, y, w, h, "", Pad.icon(b.icon), plain, down);
    else if (b.kind == Layout.PILL) g.pill(c, x, y, w, h, name, null, name.length() < 3 ? strong : plain, down);
    else g.round(c, x, y, w, b.sign(), name, named ? name : "", b.first || g != this, down, strong, b.strength());
  }

  /** All of them, and what he walks with: a picture of the whole screen. u: how large a point is in it. */
  void all(Canvas c, Layout l, float w, float h, float u, boolean named, Typeface strong, Typeface plain) {
    for (Layout.Key b : l.keys) {
      if (!b.on) continue;
      float x = b.x * w, y = b.y * h, a = b.size * u, t = b.high() * u;
      if (b.kind == Layout.STICK) {
        ring(c, x, y, a, 0, l.plan != null && l.plan.four, false);
        knob(c, x, y, a * KNOB, false, "");
      } else if (b.kind == Layout.CROSS) cross(c, x, y, a, 0);
      else key(c, b, x, y, a, t, false, named, strong, plain);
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
    if (drawn && Signs.picture(sign) != null) {
      painted(c, x, y, size, sign, named ? name : "", down, face, strength, p);
      return;
    }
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

  /** The ones in colour, large enough to be seen without looking, with the name over the foot of the button. */
  private void painted(Canvas c, float x, float y, float size, String sign, String name, boolean down, Typeface face, int strength, Paint p) {
    float line = Math.max(9.5f, size * .137f), r = size / 2;
    p.setTypeface(face);
    p.setTextSize(line);
    int cut = !name.isEmpty() && p.measureText(name) > size * .62f ? half(name) : -1;
    float side = size * (name.isEmpty() ? .82f : cut > 0 ? .6f : .68f) * (down ? .94f : 1), at = y - (name.isEmpty() ? 0 : size * (cut > 0 ? .145f : .1f)) + (strength > 0 ? size * .02f : 0);
    // A light behind it, and it stands out of the dark glass.
    shade(p, new RadialGradient(x, at, side * .62f, new int[] {Skin.fade(Skin.mix(color, 0xffffffff, .55f), down ? .0f : .34f), Skin.fade(Skin.mix(color, 0xffffffff, .4f), 0)}, null, Shader.TileMode.CLAMP));
    c.drawCircle(x, at, Math.min(side * .62f, r * .96f), p);
    p.setShader(null);
    p.setColor(0xff000000);
    Signs.paint(c, sign, x, at, side, p);
    if (!name.isEmpty()) {
      if (cut > 0) {
        tag(c, name.substring(0, cut), x, y + size * .2f, size * .8f, line, face, down, p);
        tag(c, name.substring(cut + 1), x, y + size * .335f, size * .64f, line, face, down, p);
      } else tag(c, name, x, y + size * .325f, size * .68f, line, face, down, p);
    }
    if (strength == 0) return;
    // Weak, medium or strong: so many lights on a small dark plate, that no drawing hides.
    float dot = size * .045f, step = size * .125f, py = y - size * .4f, half = (strength - 1) / 2f * step + dot * 1.9f;
    p.setColor(0xf205080d);
    c.drawRoundRect(new RectF(x - half, py - dot * 1.75f, x + half, py + dot * 1.75f), dot * 1.75f, dot * 1.75f, p);
    p.setColor(down ? 0xffffffff : Skin.mix(color, 0xffffffff, .45f));
    for (int i = 0; i < strength; i++) c.drawCircle(x + (i - (strength - 1) / 2f) * step, py, dot, p);
  }

  /** A word with its own dark edge, to be read over any drawing. */
  private static void tag(Canvas c, String s, float x, float y, float wide, float size, Typeface face, boolean down, Paint p) {
    p.setTypeface(face);
    p.setTextSize(size);
    float w = p.measureText(s);
    if (w > wide) p.setTextSize(size * Math.max(.68f, wide / w));
    p.setTextAlign(Paint.Align.CENTER);
    float at = y - (p.ascent() + p.descent()) / 2;
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(size * .34f);
    p.setColor(0xff05080d);
    c.drawText(s, x, at, p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xffffffff);
    c.drawText(s, x, at, p);
    p.setTextAlign(Paint.Align.LEFT);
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

  // ---- The cross ------------------------------------------------------------------------------------------------------

  /** A plus with round corners: half of how wide its arms are, and how far they go. */
  private static Path plus(float x, float y, float arm, float far, float round) {
    Path t = new Path(), u = new Path();
    t.addRoundRect(new RectF(x - far, y - arm, x + far, y + arm), round, round, Path.Direction.CW);
    u.addRoundRect(new RectF(x - arm, y - far, x + arm, y + far), round, round, Path.Direction.CW);
    t.op(u, Path.Op.UNION);
    return t;
  }

  /** The cross of a controller, of glass. held: up 1, down 2, left 4, right 8. */
  void cross(Canvas c, float x, float y, float size, int held) {
    float r = size / 2, far = r * .94f, arm = r * .335f, round = r * .13f, edge = Math.max(1.8f, size * .0125f);
    Paint p = new Paint(SHARP);
    // The place where the thumb may be, more felt than seen.
    shade(p, new RadialGradient(x, y, r * 1.02f, new int[] {0x3c05080d, 0x3205080d, 0x0005080d}, new float[] {0, .82f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r * 1.02f, p);
    p.setShader(null);
    Path t = plus(x, y, arm, far, round);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(edge * 2.6f);
    p.setColor(0x6b000000);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.FILL);
    shade(p, new LinearGradient(x, y - far, x, y + far, new int[] {0xb03a4553, 0xb01a212b, 0xc00b1017}, null, Shader.TileMode.CLAMP));
    c.drawPath(t, p);
    // It leans to where it is pressed: that arm is lit, and the light goes to the middle.
    int dx = (held >> 3 & 1) - (held >> 2 & 1), dy = (held >> 1 & 1) - (held & 1);
    if (held != 0) {
      c.save();
      c.clipPath(t);
      for (int i = 0; i < 4; i++) {
        if ((held >> i & 1) == 0) continue;
        float ex = i == 2 ? -1 : i == 3 ? 1 : 0, ey = i == 0 ? -1 : i == 1 ? 1 : 0;
        shade(p, new LinearGradient(x + ex * far, y + ey * far, x + ex * arm * .3f, y + ey * arm * .3f, new int[] {Skin.fade(Skin.mix(color, 0xffffffff, .62f), .98f), Skin.fade(Skin.mix(color, 0xffffffff, .3f), .9f), Skin.fade(color, 0)}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
        c.drawRect(x + Math.min(ex * far, -arm), y + Math.min(ey * far, -arm), x + Math.max(ex * far, arm), y + Math.max(ey * far, arm), p);
      }
      c.restore();
    }
    // The light from above falls on the edges that look at it.
    c.save();
    c.clipPath(t);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(edge * 3.2f);
    p.setColor(0x2effffff);
    c.translate(0, edge * 1.6f);
    c.drawPath(t, p);
    c.restore();
    p.setStrokeWidth(edge);
    p.setColor(0xd4ffffff);
    c.drawPath(plus(x, y, arm - edge * .5f, far - edge * .5f, round), p);
    p.setStyle(Paint.Style.FILL);
    // The hollow in the middle, for the thumb to know where it is.
    shade(p, new RadialGradient(x - dx * arm * .1f, y + arm * .22f - dy * arm * .1f, arm * .82f, new int[] {0x24ffffff, 0x4c000000, 0x5a000000}, new float[] {0, .8f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, arm * .7f, p);
    p.setShader(null);
    for (int i = 0; i < 4; i++) {
      boolean on = (held >> i & 1) != 0;
      float ex = i == 2 ? -1 : i == 3 ? 1 : 0, ey = i == 0 ? -1 : i == 1 ? 1 : 0;
      p.setColor(on ? 0xff10151d : 0xf0ffffff);
      arrow(c, x + ex * far * .72f, y + ey * far * .72f, size * .062f, (float) Math.toDegrees(Math.atan2(ey, ex)), p);
    }
  }

  /** Around the arms that are pressed. */
  void beam(Canvas c, float x, float y, float size, int held, float out) {
    float r = size / 2, far = r * .94f, arm = r * .335f;
    Paint p = new Paint(SHARP);
    p.setMaskFilter(new BlurMaskFilter(out * .55f, BlurMaskFilter.Blur.NORMAL));
    p.setColor(Skin.fade(color, .8f));
    for (int i = 0; i < 4; i++) {
      if ((held >> i & 1) == 0) continue;
      float ex = i == 2 ? -1 : i == 3 ? 1 : 0, ey = i == 0 ? -1 : i == 1 ? 1 : 0;
      c.drawRoundRect(new RectF(x + Math.min(ex * far, -arm), y + Math.min(ey * far, -arm), x + Math.max(ex * far, arm), y + Math.max(ey * far, arm)), arm * .5f, arm * .5f, p);
    }
    p.setMaskFilter(null);
  }

  /** To the right, turned by so many degrees. */
  private static void arrow(Canvas c, float x, float y, float s, float turn, Paint p) {
    c.save();
    c.translate(x, y);
    c.rotate(turn);
    Path t = new Path();
    t.moveTo(s * .62f, 0);
    t.lineTo(-s * .42f, s * .74f);
    t.lineTo(-s * .42f, -s * .74f);
    t.close();
    // The corners are round: the line around it is of its own colour.
    p.setStyle(Paint.Style.FILL_AND_STROKE);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(s * .42f);
    c.drawPath(t, p);
    p.setStyle(Paint.Style.FILL);
    c.restore();
  }

  // ---- The stick ------------------------------------------------------------------------------------------------------

  /** How large the part under the thumb is, next to the whole. */
  static final float KNOB = .52f;

  /** Where the stick lives. held: up 1, down 2, left 4, right 8. four: only to the four sides. far: it is all the way there, where it does something more. */
  void ring(Canvas c, float x, float y, float size, int held, boolean four, boolean far) {
    float r = size / 2, edge = Math.max(1.8f, size * .0125f);
    Paint p = new Paint(SHARP);
    // A bowl: darker towards the edge, where it goes down.
    shade(p, new RadialGradient(x, y - r * .1f, r, new int[] {0x5a1c2530, 0x7a10161e, 0xb005080d}, new float[] {0, .62f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r - edge, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(edge * 1.6f);
    p.setColor(0x6b000000);
    c.drawCircle(x, y, r - edge * .3f, p);
    p.setStrokeWidth(edge);
    p.setColor(0xd4ffffff);
    c.drawCircle(x, y, r - edge * 1.3f, p);
    p.setStrokeWidth(edge * .7f);
    p.setColor(0x33ffffff);
    c.drawCircle(x, y, r * .655f, p);
    if (held != 0) {
      // The side to where he goes is lit, wide enough to be seen on both sides of the thumb.
      float to = (float) Math.toDegrees(Math.atan2((held >> 1 & 1) - (held & 1), (held >> 3 & 1) - (held >> 2 & 1))), in = edge * 1.3f, wide = far ? 112 : 84;
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeWidth(edge * (far ? 3.6f : 2.4f));
      p.setColor(Skin.mix(color, 0xffffffff, far ? .15f : .4f));
      c.drawArc(new RectF(x - r + in, y - r + in, x + r - in, y + r - in), to - wide / 2, wide, false, p);
    }
    p.setStyle(Paint.Style.FILL);
    // The sides it may go to.
    for (int i = 0; i < (four ? 4 : 8); i++) {
      double a = Math.toRadians(four ? i * 90 : i * 45);
      boolean wide = i % 2 == 0 || four;
      float d = r * .815f, px = x + (float) Math.cos(a) * d, py = y + (float) Math.sin(a) * d;
      p.setColor(wide ? 0xd8ffffff : 0x70ffffff);
      if (wide) arrow(c, px, py, size * .034f, (float) Math.toDegrees(a), p);
      else c.drawCircle(px, py, size * .0105f, p);
    }
  }

  /** What the thumb pushes: a cap of rubber, hollow in the middle. sign: what it does when it is all the way there; empty: nothing. */
  void knob(Canvas c, float x, float y, float size, boolean on, String sign) {
    float r = size / 2, edge = Math.max(1.4f, size * .02f);
    Paint p = new Paint(SHARP);
    // Its shadow in the bowl.
    shade(p, new RadialGradient(x, y + r * .16f, r * 1.12f, new int[] {0x96000000, 0x96000000, 0x00000000}, new float[] {0, .8f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y + r * .16f, r * 1.12f, p);
    // The side of the cap, and the rim that the thumb feels.
    shade(p, new LinearGradient(x, y - r, x, y + r, new int[] {0xff7f8b9a, 0xff3b4552, 0xff161c25}, new float[] {0, .5f, 1}, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r * .97f, p);
    shade(p, new LinearGradient(x, y - r * .8f, x, y + r * .8f, new int[] {0xff1b222c, 0xff3a4553, 0xff596676}, null, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r * .8f, p);
    boolean lit = on && sign.isEmpty(); // A drawing is seen better on the dark rubber.
    shade(p, new RadialGradient(x, y + r * .22f, r * .95f, lit ? new int[] {Skin.mix(color, 0xffffffff, .25f), Skin.mix(color, 0xff000000, .3f), Skin.mix(color, 0xff000000, .55f)} : new int[] {0xff55616f, 0xff323c48, 0xff1d242e}, null, Shader.TileMode.CLAMP));
    c.drawCircle(x, y, r * .74f, p);
    // The light from above stays on the upper half of the hollow, as a thin moon.
    Path moon = new Path(), rest = new Path();
    moon.addCircle(x, y, r * .7f, Path.Direction.CW);
    rest.addCircle(x + r * .05f, y + r * .13f, r * .71f, Path.Direction.CW);
    moon.op(rest, Path.Op.DIFFERENCE);
    shade(p, new LinearGradient(x - r * .5f, y - r * .7f, x + r * .4f, y + r * .1f, new int[] {0x8cffffff, 0x1effffff, 0x00ffffff}, new float[] {0, .6f, 1}, Shader.TileMode.CLAMP));
    c.drawPath(moon, p);
    p.setShader(null);
    // The bumps of the rubber.
    p.setColor(on ? 0x40ffffff : 0x2effffff);
    for (int i = 0; i < 24; i++) {
      double a = Math.toRadians(i * 15);
      c.drawCircle(x + (float) Math.cos(a) * r * .885f, y + (float) Math.sin(a) * r * .885f, r * .028f, p);
    }
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(edge);
    p.setColor(on ? sign.isEmpty() ? 0xffffffff : Skin.mix(color, 0xffffffff, .35f) : 0xc8ffffff);
    c.drawCircle(x, y, r * .97f - edge * .5f, p);
    p.setStyle(Paint.Style.FILL);
    if (sign.isEmpty()) return;
    p.setColor(0xff000000);
    if (Signs.paint(c, sign, x, y, size * .8f, p)) return;
    p.setColor(0xf2ffffff);
    Signs.draw(c, sign, x, y, size * .52f, p);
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
