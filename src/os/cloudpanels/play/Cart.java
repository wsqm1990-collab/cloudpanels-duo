package os.cloudpanels.play;

import android.graphics.*;
import java.util.*;

/**
 * A game as it stands on the shelf. With its real cover, it is the box that was in the shops, and the cartridge behind it. Without
 * one, a cartridge in the shape of its console, with the opening screen of the game itself on the label; and before that screen is
 * known, the label is made here: the colour of the console, stars, and the name.
 */
final class Cart {
  private Cart() {}

  /** How wide it is for its height. */
  static float shape(Machine m) {
    switch (m) {
      case SNES: return 1.32f;
      case MD: return 1.18f;
      case GBA: return 1.5f;
      default: return .6f; // Not a cartridge: the whole cabinet.
    }
  }

  private static int plastic(Machine m) {
    switch (m) {
      case SNES: return 0xffc9c7d4;
      case MD: return 0xff2a2e38;
      case GBA: return 0xff565c6e;
      default: return 0xff211d29;
    }
  }

  /** Paints it in the middle of the room it is given. Gives back where the label is. */
  static RectF paint(Canvas c, float width, float height, Machine m, Bitmap cover, String title, Typeface face) {
    float w = Math.min(width, height * shape(m)), h = w / shape(m);
    if (h > height) {
      h = height;
      w = h * shape(m);
    }
    float x = (width - w) / 2, y = height - h, u = w / 170;
    int body = plastic(m);
    Paint p = new Paint(7);
    Path o = outline(m, x, y, w, h);
    // Thickness, under it and to the right.
    p.setColor(Skin.dark(body, .52f));
    c.save();
    c.translate(2.4f * u, 0);
    c.drawPath(o, p);
    c.restore();
    shade(p, new LinearGradient(x, y, x + w * .4f, y + h, Skin.light(body, .16f), Skin.dark(body, .16f), Shader.TileMode.CLAMP));
    c.drawPath(o, p);
    p.setShader(null);
    c.save();
    c.clipPath(o);
    RectF r = details(c, m, x, y, w, h, u, body, p);
    c.restore();
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.4f * u);
    shade(p, new LinearGradient(x, y, x, y + h, 0x70ffffff, 0x10ffffff, Shader.TileMode.CLAMP));
    c.drawPath(o, p);
    p.setShader(null);
    p.setStyle(Paint.Style.FILL);
    if (m == Machine.MAME) {
      if (cover != null && cover.getHeight() > cover.getWidth() * 1.1f) {
        // A screen that stood up is narrower, with black at its sides.
        p.setColor(0xff060508);
        c.drawRect(r, p);
        float half = Math.min(r.width(), r.height() * cover.getWidth() / cover.getHeight()) / 2;
        r = new RectF(r.centerX() - half, r.top, r.centerX() + half, r.bottom);
      }
      lit(c, x, y, w, h, title, face, p);
    }
    label(c, r, 5 * u, u, m, cover, title, face, p);
    return r;
  }

  /** The box, whole and in the shape it had, and the cartridge that came out of it. art: what was on the front. */
  static void box(Canvas c, float width, float height, Machine m, Bitmap art, Typeface face) {
    float a = Math.max(.5f, Math.min(1.8f, (float) art.getWidth() / art.getHeight())), side = Math.max(2, width * .028f), h = height, w = h * a, cw, ch;
    boolean tall = a < .92f;
    // One that is wide or square leaves room above it; one that is tall, beside it.
    if (!tall) {
      h = Math.min(height * .86f, (width * .93f - side) / a);
      w = h * a;
    }
    float k = shape(m), group, x, y = height - h, cx;
    if (tall) {
      ch = Math.min(height * .6f, width * .62f / k);
      cw = ch * k;
      group = Math.min(width, w + side + cw * .5f);
      x = (width - group) / 2;
      cx = x + group - cw;
    } else {
      cw = Math.min(w * .8f, height * .8f * k);
      ch = cw / k;
      x = (width - w - side) / 2;
      cx = x + (w - cw) * .62f;
    }
    c.save();
    c.translate(cx, tall ? 0 : y - ch * .2f - (height - ch));
    paint(c, cw, height, m, art, "", face);
    c.restore();
    Paint p = new Paint(7);
    // The shadow of the box on what is behind it.
    p.setMaskFilter(new BlurMaskFilter(side * 1.6f, BlurMaskFilter.Blur.NORMAL));
    p.setColor(0x90000000);
    c.save();
    c.clipRect(0, 0, width, height);
    c.drawRect(x + side * .6f, y + side * .2f, x + w + side * 1.7f, height + side, p);
    c.restore();
    p.setMaskFilter(null);
    // The side of the card, darker, with the colour that the cover has at its edge.
    int edge = art.getPixel(art.getWidth() - 1, art.getHeight() / 2);
    Path t = new Path();
    t.moveTo(x + w, y);
    t.lineTo(x + w + side, y + side * .7f);
    t.lineTo(x + w + side, height);
    t.lineTo(x + w, height);
    t.close();
    shade(p, new LinearGradient(x + w, 0, x + w + side, 0, Skin.dark(edge | 0xff000000, .5f), Skin.dark(edge | 0xff000000, .72f), Shader.TileMode.CLAMP));
    c.drawPath(t, p);
    p.setShader(null);
    RectF r = new RectF(x, y, x + w, height);
    p.setColor(0xff000000);
    p.setFilterBitmap(true);
    c.drawBitmap(art, null_(art), r, p);
    // The light on the card, and its edges.
    shade(p, new LinearGradient(r.left, r.top, r.right, r.bottom, new int[] {0x34ffffff, 0x08ffffff, 0x00ffffff, 0x20000000}, new float[] {0, .28f, .55f, 1}, Shader.TileMode.CLAMP));
    c.drawRect(r, p);
    p.setShader(null);
    p.setColor(0x58ffffff);
    c.drawRect(r.left, r.top, r.right, r.top + Math.max(1, side * .16f), p);
    c.drawRect(r.left, r.top, r.left + Math.max(1, side * .16f), r.bottom, p);
  }

  private static void shade(Paint p, Shader s) {
    p.setColor(0xff000000);
    p.setShader(s);
  }

  private static Path outline(Machine m, float x, float y, float w, float h) {
    Path p = new Path();
    float k = w * .035f;
    RectF r = new RectF(x, y, x + w, y + h);
    switch (m) {
      case SNES: {
        // Shoulders at both sides, lower than the middle.
        float s = w * .105f, d = h * .1f;
        p.moveTo(x + s + k * 2, y);
        p.lineTo(x + w - s - k * 2, y);
        p.quadTo(x + w - s, y, x + w - s, y + k * 2);
        p.lineTo(x + w - s, y + d);
        p.lineTo(x + w - k * 2, y + d);
        p.quadTo(x + w, y + d, x + w, y + d + k * 2);
        p.lineTo(x + w, y + h);
        p.lineTo(x, y + h);
        p.lineTo(x, y + d + k * 2);
        p.quadTo(x, y + d, x + k * 2, y + d);
        p.lineTo(x + s, y + d);
        p.lineTo(x + s, y + k * 2);
        p.quadTo(x + s, y, x + s + k * 2, y);
        p.close();
        return p;
      }
      case MD: {
        // The top is one long curve.
        p.moveTo(x, y + h);
        p.lineTo(x, y + h * .2f);
        p.quadTo(x, y + h * .07f, x + w * .1f, y + h * .055f);
        p.quadTo(x + w * .5f, y - h * .045f, x + w * .9f, y + h * .055f);
        p.quadTo(x + w, y + h * .07f, x + w, y + h * .2f);
        p.lineTo(x + w, y + h);
        p.close();
        return p;
      }
      case GBA: {
        float s = w * .055f, d = h * .7f;
        p.moveTo(x + k * 1.6f, y);
        p.lineTo(x + w - k * 1.6f, y);
        p.quadTo(x + w, y, x + w, y + k * 1.6f);
        p.lineTo(x + w, y + d);
        p.lineTo(x + w - s, y + d + s * .7f);
        p.lineTo(x + w - s, y + h);
        p.lineTo(x + s, y + h);
        p.lineTo(x + s, y + d + s * .7f);
        p.lineTo(x, y + d);
        p.lineTo(x, y + k * 1.6f);
        p.quadTo(x, y, x + k * 1.6f, y);
        p.close();
        return p;
      }
      default: {
        // The cabinet: the head, the panel that comes to the hands, and the body down to the floor.
        float s = w * .05f, a = h * .53f, b = h * .605f;
        p.moveTo(x + s, y);
        p.lineTo(x + w - s, y);
        p.lineTo(x + w - s * 1.4f, a + y);
        p.lineTo(x + w, y + b);
        p.lineTo(x + w, y + h);
        p.lineTo(x, y + h);
        p.lineTo(x, y + b);
        p.lineTo(x + s * 1.4f, a + y);
        p.close();
        return p;
      }
    }
  }

  /** The panel above the screen, with a light inside and the name of the game. */
  private static void lit(Canvas c, float x, float y, float w, float h, String title, Typeface face, Paint p) {
    RectF r = new RectF(x + w * .09f, y + h * .025f, x + w * .91f, y + h * .125f);
    shade(p, new LinearGradient(0, r.top, 0, r.bottom, 0xff5a1a9c, 0xffff5a3c, Shader.TileMode.CLAMP));
    c.drawRect(r, p);
    p.setShader(null);
    if (title.isEmpty()) return;
    String s = title.toUpperCase(os.cloudpanels.cloude.T.locale);
    p.setTypeface(face);
    p.setTextAlign(Paint.Align.CENTER);
    p.setTextSize(r.height() * .62f);
    float most = r.width() * .94f, wide = p.measureText(s);
    if (wide > most) p.setTextSize(Math.max(r.height() * .36f, p.getTextSize() * most / wide));
    while (s.length() > 3 && p.measureText(s) > most) s = s.substring(0, s.length() - 1).trim();
    p.setColor(0xfffff4d8);
    c.drawText(s, r.centerX(), r.centerY() + p.getTextSize() * .35f, p);
    p.setTextAlign(Paint.Align.LEFT);
  }

  /** The grooves of the plastic. Gives back the place of the label. */
  private static RectF details(Canvas c, Machine m, float x, float y, float w, float h, float u, int body, Paint p) {
    int deep = Skin.fade(Skin.dark(body, .45f), .75f), high = 0x38ffffff;
    switch (m) {
      case SNES:
        for (int s = 0; s < 2; s++)
          for (int i = 0; i < 3; i++) groove(c, s == 0 ? x + w * .025f : x + w * .915f, y + h * (.24f + i * .07f), w * .06f, 3 * u, deep, high, p);
        for (int i = 0; i < 2; i++) groove(c, x + w * .2f, y + h * (.88f + i * .05f), w * .6f, 2.4f * u, deep, high, p);
        return new RectF(x + w * .135f, y + h * .085f, x + w * .865f, y + h * .815f);
      case MD:
        for (int i = 0; i < 4; i++) groove(c, x + w * .07f, y + h * (.865f + i * .034f), w * .86f, 1.8f * u, deep, high, p);
        return new RectF(x + w * .085f, y + h * .115f, x + w * .915f, y + h * .82f);
      case GBA:
        groove(c, x + w * .3f, y + h * .87f, w * .4f, 3 * u, deep, high, p);
        return new RectF(x + w * .075f, y + h * .095f, x + w * .925f, y + h * .75f);
      default: {
        // The strips of colour on the edges, the frame of the screen, the panel with its stick and its buttons, and the door of the coins.
        p.setColor(0xffff7a2c);
        c.drawRect(x, y + h * .605f, x + w * .022f, y + h, p);
        c.drawRect(x + w * .978f, y + h * .605f, x + w, y + h, p);
        c.drawRect(x + w * .05f, y, x + w * .075f, y + h * .53f, p);
        c.drawRect(x + w * .925f, y, x + w * .95f, y + h * .53f, p);
        p.setColor(0xff0b0a0e);
        c.drawRect(x + w * .085f, y + h * .14f, x + w * .915f, y + h * .515f, p);
        Path t = new Path();
        t.moveTo(x + w * .07f, y + h * .53f);
        t.lineTo(x + w * .93f, y + h * .53f);
        t.lineTo(x + w, y + h * .605f);
        t.lineTo(x, y + h * .605f);
        t.close();
        p.setColor(0xff39324a);
        c.drawPath(t, p);
        p.setColor(0xffc64ad8);
        c.drawRect(x, y + h * .6f, x + w, y + h * .611f, p);
        p.setColor(0xffd8dbe2);
        c.drawRect(x + w * .255f, y + h * .52f, x + w * .28f, y + h * .57f, p);
        p.setColor(0xffe0261f);
        c.drawCircle(x + w * .268f, y + h * .515f, w * .052f, p);
        int[] colors = {0xffe5352c, 0xffffc62e, 0xff2f8bff};
        for (int i = 0; i < 3; i++) {
          p.setColor(colors[i]);
          c.drawOval(new RectF(x + w * (.5f + i * .125f), y + h * .556f, x + w * (.585f + i * .125f), y + h * .582f), p);
        }
        p.setColor(0xff2c2835);
        c.drawRect(x + w * .28f, y + h * .69f, x + w * .72f, y + h * .92f, p);
        for (int i = 0; i < 2; i++) {
          p.setColor(0xffe0261f);
          c.drawRect(x + w * (.35f + i * .19f), y + h * .73f, x + w * (.45f + i * .19f), y + h * .795f, p);
        }
        return new RectF(x + w * .125f, y + h * .16f, x + w * .875f, y + h * .16f + w * .75f * .75f);
      }
    }
  }

  private static void groove(Canvas c, float x, float y, float w, float h, int deep, int high, Paint p) {
    RectF r = new RectF(x, y + h * .5f, x + w, y + h * 1.5f);
    float k = Math.min(w, h) / 2;
    p.setColor(high);
    c.drawRoundRect(r, k, k, p);
    r.offset(0, -h * .5f);
    p.setColor(deep);
    c.drawRoundRect(r, k, k, p);
  }

  private static void label(Canvas c, RectF r, float round, float u, Machine m, Bitmap cover, String title, Typeface face, Paint p) {
    RectF rim = new RectF(r);
    rim.inset(-1.6f * u, -1.6f * u);
    p.setColor(0x66000000);
    c.drawRoundRect(rim, round + 1.6f * u, round + 1.6f * u, p);
    Path in = new Path();
    in.addRoundRect(r, round, round, Path.Direction.CW);
    c.save();
    c.clipPath(in);
    if (cover != null) {
      // The whole height, cut at the sides, and with clean squares when it grows.
      float k = Math.max(r.width() / cover.getWidth(), r.height() / cover.getHeight()), w = cover.getWidth() * k, h = cover.getHeight() * k;
      p.setColor(0xff000000);
      p.setFilterBitmap(k < 1.5f);
      c.drawBitmap(cover, null_(cover), new RectF(r.centerX() - w / 2, r.centerY() - h / 2, r.centerX() + w / 2, r.centerY() + h / 2), p);
    } else blank(c, r, u, m, title, face, p);
    // The shine of the paper.
    shade(p, new LinearGradient(r.left, r.top, r.right, r.bottom, new int[] {0x3cffffff, 0x0affffff, 0x00ffffff, 0x1a000000}, new float[] {0, .3f, .55f, 1}, Shader.TileMode.CLAMP));
    c.drawRect(r, p);
    p.setShader(null);
    c.restore();
  }

  private static Rect null_(Bitmap b) {
    return new Rect(0, 0, b.getWidth(), b.getHeight());
  }

  /** The label of a game whose face is not known yet. */
  private static void blank(Canvas c, RectF r, float u, Machine m, String title, Typeface face, Paint p) {
    int a = m.color;
    shade(p, new LinearGradient(r.left, r.top, r.right, r.bottom, Skin.light(a, .12f), Skin.dark(a, .55f), Shader.TileMode.CLAMP));
    c.drawRect(r, p);
    p.setShader(null);
    Random z = new Random(title.hashCode());
    float q = r.width() / 26;
    for (int i = 0; i < 26; i++) {
      p.setColor(Skin.fade(0xffffffff, .1f + z.nextFloat() * .4f));
      float x = r.left + (float) Math.floor(z.nextFloat() * 26) * q, y = r.top + (float) Math.floor(z.nextFloat() * r.height() / q) * q, s = z.nextInt(5) == 0 ? q : q * .5f;
      c.drawRect(x, y, x + s, y + s, p);
    }
    // Hills of squares, each game with its own.
    float base = z.nextFloat() * 6;
    for (int row = 0; row < 2; row++) {
      p.setColor(Skin.dark(a, row == 0 ? .5f : .72f));
      for (int i = 0; i < 27; i++) {
        double k = Math.sin(base + i * .37 + row * 2) + Math.sin(base * 2 + i * .83) * .6;
        float h = r.height() * (row == 0 ? .3f : .17f) + (float) Math.round(k * 2.2) * q;
        c.drawRect(r.left + i * q, r.bottom - h, r.left + i * q + q + .5f, r.bottom, p);
      }
    }
    // The name, in up to four lines, as large as it fits.
    p.setTypeface(face);
    p.setTextAlign(Paint.Align.CENTER);
    float size = r.height() * .2f;
    List<String> l = lines(title, r.width() * .88f, size, p);
    while (size > r.height() * .085f && (l.size() > 3 || widest(l, p) > r.width() * .9f)) l = lines(title, r.width() * .88f, size *= .92f, p);
    if (l.size() > 4) l = l.subList(0, 4);
    float lead = size * 1.12f, y = r.top + r.height() * .44f - lead * (l.size() - 1) / 2 + size * .3f;
    for (String s : l) {
      p.setColor(0x80000000);
      c.drawText(s, r.centerX() + size * .06f, y + size * .07f, p);
      p.setColor(0xffffffff);
      c.drawText(s, r.centerX(), y, p);
      y += lead;
    }
    p.setTextAlign(Paint.Align.LEFT);
  }

  private static float widest(List<String> l, Paint p) {
    float w = 0;
    for (String s : l) w = Math.max(w, p.measureText(s));
    return w;
  }

  private static List<String> lines(String s, float w, float size, Paint p) {
    p.setTextSize(size);
    List<String> out = new ArrayList<>();
    String now = "";
    for (String word : s.split(" ")) {
      String more = now.isEmpty() ? word : now + " " + word;
      if (now.isEmpty() || p.measureText(more) <= w) now = more;
      else {
        out.add(now);
        now = word;
      }
    }
    out.add(now);
    return out;
  }
}
