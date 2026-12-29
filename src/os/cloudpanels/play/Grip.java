package os.cloudpanels.play;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/**
 * Finds out where his thumbs rest: he holds the tablet as he plays, and touches with one and then with the other. The buttons that
 * float go around those two points, in every game, with the tablet as it is now.
 */
final class Grip implements Pad.Bench {
  private final Stage s;
  private final Kit k;
  private final Runnable end;
  private final Pad pad;
  /** 0: the right thumb. 1: the left one. 2: it is done, and they may be tried. */
  private int step;
  private float rx, ry, lx, ly;
  private boolean down;
  private LinearLayout bar, last;
  private TextView title, text;

  Grip(Stage s, Runnable end) {
    this.s = s;
    this.end = end;
    k = s.k;
    pad = s.pad;
  }

  /** Where it is kept, for the tablet as it is held. */
  static String place(boolean land) {
    return land ? "maos-deitado" : "maos-pe";
  }

  /** From the right side and from below; from the left side and from below. Null: he never said it. */
  static float[] read(android.content.SharedPreferences p, boolean land) {
    String[] a = p.getString(place(land), "").split(" ");
    if (a.length != 4) return null;
    float[] o = new float[4];
    try {
      for (int i = 0; i < 4; i++) o[i] = Float.parseFloat(a[i]);
    } catch (NumberFormatException e) {
      return null;
    }
    return o;
  }

  void open() {
    pad.bench = this;
    pad.hide(false);
    bar = k.pad(k.col(), 18, 13, 18, 14);
    bar.setBackground(Ink.box(k.density, 0xf5101926, 16, 0xff35445a));
    bar.setClickable(true);
    title = k.put(bar, k.title("", 21));
    k.gap(bar, 4);
    text = k.put(bar, k.text("", 14.5f, 0xffc3cfdc));
    last = k.put(bar, k.row());
    s.all.addView(bar);
    turned();
  }

  public void turned() {
    int w = Math.min(s.all.getWidth() - k.dp(28), k.dp(440));
    FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(w, -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
    // Between the two hands: out of the way of both.
    at.topMargin = k.dp(pad.layout.land ? 22 : 40);
    bar.setLayoutParams(at);
    ask(0);
  }

  private void ask(int n) {
    step = n;
    down = false;
    title.setText(n == 0 ? T.s("Your right thumb") : n == 1 ? T.s("Now the left one") : T.s("The buttons went to your thumbs"));
    text.setText(n == 0 ? T.s("Hold the tablet the way you play. Without stretching, touch where the thumb falls.") : n == 1 ? T.s("In the same way, touch where the left thumb falls.") : T.s("It is like this in every game with floating buttons, with the tablet held this way. See if you reach them all."));
    last.removeAllViews();
    k.pad(last, 0, 10, 0, 0);
    if (n < 2) {
      k.add(last, k.button(T.s("Cancel"), Kit.SECOND, this::leave), 0, 46, 1);
      if (s.p.contains(place(pad.layout.land))) {
        k.gap(last, 9);
        k.add(last, k.button(T.s("As it came"), Kit.SECOND, this::reset), 0, 46, 1);
      }
    } else {
      k.add(last, k.button(T.s("Do it again"), Kit.SECOND, () -> ask(0)), 0, 46, 1);
      k.gap(last, 9);
      k.add(last, k.button(T.s("Done"), "check", Kit.MAIN, this::leave), 0, 46, 1);
    }
    pad.invalidate();
  }

  private void reset() {
    s.p.edit().remove(place(pad.layout.land)).commit();
    s.arrange();
    leave();
  }

  public void leave() {
    pad.bench = null;
    s.all.removeView(bar);
    s.arrange();
    end.run();
  }

  public boolean touch(MotionEvent e) {
    if (step == 2) return true;
    float w = pad.getWidth(), h = pad.getHeight(), x = e.getX(), y = e.getY();
    boolean mine = step == 0 ? x > w / 2 : x < w / 2;
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        down = mine;
        // falls through
      case MotionEvent.ACTION_MOVE:
        if (!down) return true;
        if (step == 0) {
          rx = x;
          ry = y;
        } else {
          lx = x;
          ly = y;
        }
        pad.invalidate();
        return true;
      case MotionEvent.ACTION_UP:
        if (!down) return true;
        if (step == 0) ask(1);
        else keep(w, h);
        return true;
      default:
        return true;
    }
  }

  private void keep(float w, float h) {
    float d = k.density;
    boolean land = pad.layout.land;
    s.p.edit().putString(place(land), Math.round((w - rx) / d) + " " + Math.round((h - ry) / d) + " " + Math.round(lx / d) + " " + Math.round((h - ly) / d)).commit();
    // In this game they go there too, even the ones that he had taken to other places.
    pad.layout.reset(s.p);
    s.arrange();
    ask(2);
  }

  public void draw(Canvas c, Paint p) {
    float w = pad.getWidth(), h = pad.getHeight();
    if (step == 2) return;
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xb805080d);
    c.drawRect(0, 0, w, h, p);
    // Only the side that is asked for is lit.
    float from = step == 0 ? w / 2 : 0;
    p.setColor(0x1cffffff);
    c.drawRect(from, 0, from + w / 2, h, p);
    if (step == 1) mark(c, p, rx, ry, true);
    if (down) mark(c, p, step == 0 ? rx : lx, step == 0 ? ry : ly, false);
    else hint(c, p, step == 0 ? w * .84f : w * .16f, h * (pad.layout.land ? .64f : .74f));
    p.setStyle(Paint.Style.FILL);
  }

  private void mark(Canvas c, Paint p, float x, float y, boolean kept) {
    p.setStyle(Paint.Style.STROKE);
    p.setColor(kept ? 0x99c5ef62 : Ink.LIME);
    p.setStrokeWidth(3 * k.density);
    c.drawCircle(x, y, k.dp(46), p);
    p.setStrokeWidth(1.5f * k.density);
    c.drawCircle(x, y, k.dp(74), p);
    p.setStyle(Paint.Style.FILL);
    p.setColor(kept ? 0x55c5ef62 : 0x99c5ef62);
    c.drawCircle(x, y, k.dp(22), p);
  }

  /** The print of a thumb, more or less where it will be. */
  private void hint(Canvas c, Paint p, float x, float y) {
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(3.4f * k.density);
    p.setColor(0x8cffffff);
    RectF r = new RectF();
    for (int i = 0; i < 4; i++) {
      float a = k.dp(9 + i * 10), b = a * 1.28f;
      r.set(x - a, y - b, x + a, y + b);
      c.drawArc(r, 150 + i * 9, 240 - i * 6, false, p);
    }
  }
}
