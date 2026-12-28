package os.cloudpanels.brisa;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** The first time in the studio: five small scenes that move, and a few words. */
final class Help {
  private static final String[][] PAGES = {
    {T.s("The three tools"), T.s("Brush, smudge and eraser are up there. Touch once to use one. Touch the lit one again to choose another brush: there are 48, and you can make your own.")},
    {T.s("The two bars on the side"), T.s("The top one changes the size, the bottom one the opacity. Drag. To go slower, move your finger away from the bar.")},
    {T.s("Two fingers move the canvas"), T.s("With two fingers you move, rotate and zoom. A tap with two undoes, a tap with three redoes. A quick pinch shows the whole canvas.")},
    {T.s("Wait at the end of the stroke"), T.s("Did a line or a circle come out crooked? Do not lift your finger: in half a second it becomes perfect. To fill, drag the color circle onto the canvas.")},
    {T.s("Layers"), T.s("Sketch on one layer, ink on another and put the colors below. Each one has opacity, blending and a mask. Touch the one in use to see the rest.")}
  };
  private final Atelier a;
  private final Kit k;
  private int at;

  Help(Atelier a) {
    this.a = a;
    k = a.k;
  }

  /** then: after it is closed. */
  void show(Runnable then) {
    Kit.Sheet s = k.sheet(null).wide(470);
    s.onClose = then;
    s.dialog.setCanceledOnTouchOutside(false);
    Film f = new Film();
    k.pad(s.body, 18, 18, 18, 16);
    k.add(s.body, f, -1, k.land() ? 170 : 220);
    k.gap(s.body, 16);
    TextView name = k.put(s.body, k.title("", 22)), about = k.put(s.body, k.text("", 15, Ink.MUTED));
    k.pad(about, 0, 7, 0, 0);
    about.setMinLines(k.width() < 420 ? 5 : 4);
    about.setGravity(Gravity.TOP);
    k.gap(s.body, 14);
    LinearLayout r = k.row();
    TextView skip = k.button(T.s("Skip"), Kit.GHOST, s::close);
    k.add(r, skip, -2, 48);
    k.push(r);
    TextView count = k.text("", 13, Ink.DIM);
    k.add(r, count, -2, -2);
    k.push(r);
    TextView[] go = new TextView[1];
    Runnable fill = () -> {
      name.setText(PAGES[at][0]);
      about.setText(PAGES[at][1]);
      count.setText(T.s("{0} of {1}", at + 1, PAGES.length));
      go[0].setText(at == PAGES.length - 1 ? T.s("Draw") : T.s("Next"));
      skip.setText(at == 0 ? T.s("Skip") : T.s("Go back"));
      f.start();
    };
    go[0] = k.button(T.s("Next"), Kit.MAIN, () -> {
      if (at == PAGES.length - 1) {
        s.close();
        return;
      }
      at++;
      fill.run();
    });
    k.act(skip, () -> {
      if (at == 0) s.close();
      else {
        at--;
        fill.run();
      }
    });
    k.add(r, go[0], -2, 48);
    k.put(s.body, r);
    fill.run();
    s.show();
  }

  /** The scenes, on a stage of 200 by 110. */
  private final class Film extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private long from;

    Film() {
      super(a);
    }

    void start() {
      from = SystemClock.uptimeMillis();
      invalidate();
    }

    private float ease(float t, float b, float e) {
      float x = Math.max(0, Math.min(1, (t - b) / (e - b)));
      return x * x * (3 - 2 * x);
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), u = Math.min(w / 200, h / 110);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xff0f1722);
      r.set(0, 0, w, h);
      c.drawRoundRect(r, k.dp(14), k.dp(14), p);
      c.save();
      c.translate((w - 200 * u) / 2, (h - 110 * u) / 2);
      c.scale(u, u);
      float t = (SystemClock.uptimeMillis() - from) % 4600 / 4600f;
      if (at == 0) tools(c, t);
      else if (at == 1) bars(c, t);
      else if (at == 2) hands(c, t);
      else if (at == 3) shapes(c, t);
      else layers(c, t);
      c.restore();
      postInvalidateDelayed(33);
    }

    private void box(Canvas c, float l, float t, float e, float b, float round, int color) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(color);
      r.set(l, t, e, b);
      c.drawRoundRect(r, round, round, p);
    }

    private void finger(Canvas c, float x, float y, float press) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(0x33ffffff);
      c.drawCircle(x, y, 8 + 3 * press, p);
      p.setColor(0xe6ffffff);
      c.drawCircle(x, y, 4.6f, p);
    }

    private void icon(Canvas c, String name, float x, float y, float size, int color) {
      Ink.Glyph g = k.glyph(name, 24, color);
      c.save();
      c.translate(x - size / 2, y - size / 2);
      float s = size / k.dp(24);
      c.scale(s, s);
      g.setBounds(0, 0, k.dp(24), k.dp(24));
      g.draw(c);
      c.restore();
    }

    private void stroke(Canvas c, Path q, float width, int color) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(width);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setColor(color);
      c.drawPath(q, p);
    }

    /** A part of a path, as the hand makes it. */
    private float[] part(Path q, float t, Path out) {
      PathMeasure m = new PathMeasure(q, false);
      float[] at = new float[2];
      out.rewind();
      m.getSegment(0, m.getLength() * t, out, true);
      out.rLineTo(0, 0);
      m.getPosTan(m.getLength() * t, at, null);
      return at;
    }

    private final Path one = new Path(), two = new Path();

    private void tools(Canvas c, float t) {
      box(c, 30, 12, 170, 34, 5, 0xff1b2736);
      String[] n = {"brush", "smudge", "eraser"};
      int on = t < .3f ? 0 : t < .52f ? 1 : 2;
      for (int i = 0; i < 3; i++) {
        float x = 62 + 38 * i;
        if (i == on) box(c, x - 12, 14, x + 12, 32, 4, 0x33ffa06a);
        icon(c, n[i], x, 23, 14, i == on ? Ink.WARM : 0xffd5dde8);
      }
      float e = ease(t, .62f, .74f);
      if (e > 0) {
        box(c, 40, 38, 160, 38 + 64 * e, 5, 0xff22303f);
        if (e == 1) for (int i = 0; i < 3; i++) {
          one.rewind();
          float y = 52 + 18 * i;
          one.moveTo(56, y + 3);
          one.cubicTo(80, y - 9, 104, y + 13, 144, y - 3);
          stroke(c, one, new float[] {1.2f, 3.6f, 6.5f}[i], new int[] {0xffe8eef6, 0xffffa06a, 0x889cc4e4}[i]);
        }
      }
      float x = t < .3f ? 62 : t < .52f ? 62 + 38 * ease(t, .3f, .36f) : 100 + 38 * ease(t, .52f, .58f);
      finger(c, x, 27, Math.max(0, 1 - Math.abs(t - .64f) * 20));
    }

    private void bars(Canvas c, float t) {
      box(c, 34, 8, 52, 102, 5, 0xff1b2736);
      float a = t < .5f ? .3f + .55f * ease(t, .06f, .4f) : .85f, b = t < .5f ? 1 : 1 - .65f * ease(t, .54f, .88f);
      box(c, 41.5f, 14, 44.5f, 52, 1.5f, 0xff44566d);
      box(c, 41.5f, 58, 44.5f, 96, 1.5f, 0xff44566d);
      float y1 = 52 - 38 * a, y2 = 96 - 38 * b;
      box(c, 37, y1 - 3, 49, y1 + 3, 3, 0xffe9eef5);
      box(c, 37, y2 - 3, 49, y2 + 3, 3, 0xffe9eef5);
      box(c, 74, 8, 170, 102, 6, 0xfff7f2e6);
      one.rewind();
      one.moveTo(90, 74);
      one.cubicTo(108, 22, 128, 92, 154, 34);
      stroke(c, one, 1 + 16 * a * a, Color.argb((int) (255 * b), 0xf0, 0x6a, 0x3a));
      finger(c, 46, t < .5f ? y1 : y2, 0);
    }

    private void hands(Canvas c, float t) {
      float z = 1 + .35f * ease(t, .05f, .3f) - .35f * ease(t, .8f, .9f), q = 14 * ease(t, .05f, .3f) - 14 * ease(t, .8f, .9f);
      c.save();
      c.clipRect(0, 2, 200, 108);
      c.translate(100, 55);
      c.rotate(q);
      c.scale(z, z);
      box(c, -34, -42, 34, 42, 3, 0xfff7f2e6);
      one.rewind();
      one.moveTo(-20, 14);
      one.cubicTo(-10, -26, 6, 30, 20, -12);
      stroke(c, one, 3.4f, 0xff14233b);
      boolean gone = t > .52f;
      two.rewind();
      two.moveTo(-20, 28);
      two.lineTo(22, 22);
      if (!gone) stroke(c, two, 3.4f, 0xffe5533d);
      c.restore();
      if (t < .34f) {
        float e = ease(t, .05f, .3f);
        finger(c, 100 - 16 - 22 * e, 55 + 16 + 14 * e, 0);
        finger(c, 100 + 16 + 22 * e, 55 - 16 - 14 * e, 0);
      } else if (t > .44f && t < .58f) {
        float d = 1 - Math.min(1, Math.abs(t - .51f) * 18);
        finger(c, 88, 70, d);
        finger(c, 112, 66, d);
      } else if (t > .8f && t < .93f) {
        float e = ease(t, .8f, .9f);
        finger(c, 62 + 22 * e, 85 - 14 * e, 0);
        finger(c, 138 - 22 * e, 25 + 14 * e, 0);
      }
    }

    private void shapes(Canvas c, float t) {
      box(c, 30, 6, 170, 104, 6, 0xfff7f2e6);
      one.rewind();
      // A circle by a hand that shakes.
      for (int i = 0; i <= 60; i++) {
        double q = i / 60.0 * 2 * Math.PI - 1.2;
        float d = 27 + 2.6f * (float) Math.sin(q * 5) + (i > 50 ? (i - 50) * .5f : 0);
        float x = 100 + d * (float) Math.cos(q) * 1.12f, y = 56 + d * (float) Math.sin(q);
        if (i == 0) one.moveTo(x, y);
        else one.lineTo(x, y);
      }
      float e = ease(t, .04f, .4f);
      float[] at = part(one, Math.max(.01f, e), two);
      if (t < .52f) {
        stroke(c, two, 3, 0xff14233b);
        finger(c, at[0], at[1], t > .4f ? 1 : 0);
        return;
      }
      float drop = ease(t, .64f, .8f);
      if (t > .82f) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xffffa24c);
        c.drawCircle(100, 56, 29 * Math.min(1, (t - .82f) * 14), p);
      }
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3);
      p.setColor(0xff14233b);
      c.drawCircle(100, 56, 29, p);
      if (t < .56f) finger(c, at[0], at[1], 1);
      else {
        float x = 158 - 58 * drop, y = 16 + 40 * drop;
        if (t < .84f) {
          p.setStyle(Paint.Style.FILL);
          p.setColor(0xffffffff);
          c.drawCircle(x, y, 7, p);
          p.setColor(0xffffa24c);
          c.drawCircle(x, y, 5.8f, p);
          if (t > .6f) finger(c, x + 3, y + 6, 0);
        }
      }
    }

    private void layers(Canvas c, float t) {
      float e = ease(t, .1f, .4f) - ease(t, .75f, .95f);
      String[] n = {T.s("Colors"), T.s("Ink"), T.s("Sketch")};
      for (int i = 0; i < 3; i++) {
        c.save();
        c.translate(64 + 0 * i, 64 - 20 * i * e);
        Matrix m = new Matrix();
        m.setPolyToPoly(new float[] {-34, -34, 34, -34, 34, 34, -34, 34}, 0, new float[] {-34 + 12 * e, -34 + 22 * e, 34 - 2 * e, -34 + 20 * e, 34 + 6 * e, 34 - 18 * e, -34 - 4 * e, 34 - 16 * e}, 0, 4);
        c.concat(m);
        if (i == 0) box(c, -34, -34, 34, 34, 2, 0xfff7f2e6);
        else if (e > .05f) box(c, -34, -34, 34, 34, 2, Color.argb((int) (70 * e), 255, 255, 255));
        if (i == 0) {
          p.setStyle(Paint.Style.FILL);
          p.setColor(0xffffa24c);
          c.drawCircle(0, 2, 20, p);
          p.setColor(0xfff06a3a);
          one.rewind();
          one.moveTo(-17, -8);
          one.lineTo(-14, -28);
          one.lineTo(-3, -17);
          one.close();
          one.moveTo(17, -8);
          one.lineTo(14, -28);
          one.lineTo(3, -17);
          one.close();
          c.drawPath(one, p);
        } else {
          one.rewind();
          one.addCircle(0, 2, 20, Path.Direction.CW);
          one.moveTo(-17, -8);
          one.lineTo(-14, -28);
          one.lineTo(-3, -17);
          one.moveTo(17, -8);
          one.lineTo(14, -28);
          one.lineTo(3, -17);
          stroke(c, one, i == 1 ? 2.2f : 1.1f, i == 1 ? 0xff14233b : 0x9958a6ff);
          if (i == 1) {
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(-7, 0, 2.3f, p);
            c.drawCircle(7, 0, 2.3f, p);
          }
        }
        c.restore();
      }
      for (int i = 0; i < 3; i++) {
        float y = 26 + 22 * i;
        box(c, 118, y - 8, 182, y + 9, 3, i == 1 ? 0xff33291f : 0xff1b2736);
        p.setTypeface(k.semi);
        p.setTextSize(7.6f);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(i == 1 ? Ink.WARM : 0xffd5dde8);
        c.drawText(n[2 - i], 124, y + 3.2f, p);
      }
    }
  }
}
