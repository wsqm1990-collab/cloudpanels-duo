package os.cloudpanels.play;

import android.graphics.*;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;

/** The tube of a television that is turned on: a line of light in the middle, and the picture opens from it. Turned off, it is the other way, down to a dot. */
final class Beam extends View {
  /** How long each part takes: the line, and the picture. And how much of it goes by, at most, from one time it is drawn to the next. */
  private static final int LINE = 110, WHOLE = 230, STEP = 40;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path glass = new Path();
  private final RectF r = new RectF();
  private final boolean on;
  private Runnable then;
  /** Where it is, and when it was drawn last. When a game opens the tablet is busy, and by the clock alone it would be over before it was seen. */
  private long t, last;

  /** Over this part of the screen, and under the one that is on top, when there is one. wait: how long until it begins. */
  static void turn(FrameLayout all, RectF at, boolean under, boolean on, int wait, Runnable then) {
    Beam b = new Beam(all, on, then);
    FrameLayout.LayoutParams l = new FrameLayout.LayoutParams((int) at.width(), (int) at.height());
    l.leftMargin = (int) at.left;
    l.topMargin = (int) at.top;
    b.t = -wait;
    all.addView(b, under ? all.getChildCount() - 1 : -1, l);
  }

  private Beam(FrameLayout all, boolean on, Runnable then) {
    super(all.getContext());
    this.on = on;
    this.then = then;
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    glass.reset();
    float round = Math.min(w, h) * .055f;
    glass.addRoundRect(new RectF(0, 0, w, h), round, round, Path.Direction.CW);
  }

  protected void onDraw(Canvas c) {
    long now = AnimationUtils.currentAnimationTimeMillis();
    if (last > 0) t += Math.max(0, Math.min(STEP, now - last));
    last = now;
    if (t >= LINE + WHOLE) {
      end();
      if (on) return;
    }
    long at = Math.max(0, Math.min(LINE + WHOLE, t));
    if (!on) at = LINE + WHOLE - at;
    float w = getWidth(), h = getHeight(), line = ease(at / (float) LINE), open = ease((at - LINE) / (float) WHOLE), high = Math.max(3, h * open), wide = w * line;
    c.clipPath(glass);
    p.setShader(null);
    p.setColor(0xff000000);
    c.drawRect(0, 0, w, (h - high) / 2, p);
    c.drawRect(0, (h + high) / 2, w, h, p);
    if (line < 1) {
      c.drawRect(0, 0, (w - wide) / 2, h, p);
      c.drawRect((w + wide) / 2, 0, w, h, p);
    }
    // The light of the whole picture, all in one line: the more it opens, the less of it there is in each part.
    int light = Math.round(255 * (1 - open));
    if (light > 0 && wide > 1) {
      r.set((w - wide) / 2, (h - high) / 2, (w + wide) / 2, (h + high) / 2);
      p.setColor(light << 24 | 0xf2f6ff);
      c.drawRect(r, p);
      for (int i = 1; i < 5; i++) {
        p.setColor(light / (i * 3 + 1) << 24 | 0xbcd2ff);
        c.drawRect(r.left, r.top - 4 * i, r.right, r.top, p);
        c.drawRect(r.left, r.bottom, r.right, r.bottom + 4 * i, p);
      }
    }
    postInvalidateOnAnimation();
  }

  private static float ease(float x) {
    float y = 1 - Math.max(0, Math.min(1, x));
    return 1 - y * y * y;
  }

  private void end() {
    Runnable r = then;
    if (r == null && !on) return;
    then = null;
    post(() -> {
      // Turned off, it stays dark until the game is gone.
      if (on && getParent() != null) ((FrameLayout) getParent()).removeView(this);
      if (r != null) r.run();
    });
  }
}
