package os.cloudpanels.reader;

import android.graphics.*;
import android.view.*;
import android.widget.FrameLayout;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.T;

/** Shown once over the first comic: where to touch. */
final class Zones extends View {
  private final Home a;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path arrow = new Path();

  static void over(Home a, FrameLayout frame) {
    Zones z = new Zones(a);
    frame.addView(z, new FrameLayout.LayoutParams(-1, -1));
  }

  private Zones(Home a) {
    super(a);
    this.a = a;
    setContentDescription(
        T.s("How to read. Touch the right side to go forward, the left side to go back and the middle to see the controls."));
    setOnClickListener(v -> ((ViewGroup) getParent()).removeView(this));
  }

  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    float side = w * .25f;
    c.drawColor(0xc40a1018);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0x30c5ef62);
    c.drawRect(0, 0, side, h, p);
    c.drawRect(w - side, 0, w, h, p);
    p.setColor(0x70c5ef62);
    p.setStrokeWidth(a.dp(1));
    c.drawLine(side, 0, side, h, p);
    c.drawLine(w - side, 0, w - side, h, p);
    arrow(c, side / 2, h * .4f, -1);
    arrow(c, w - side / 2, h * .4f, 1);
    text(c, T.s("Go back"), side / 2, h * .4f + a.dp(50), 17, true, Ink.TEXT);
    text(c, T.s("Next~2"), w - side / 2, h * .4f + a.dp(50), 17, true, Ink.TEXT);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(a.dp(3));
    p.setColor(Ink.LIME);
    float x = w / 2f, y = h * .4f;
    for (int i = -1; i <= 1; i++) c.drawLine(x - a.dp(15), y + i * a.dp(9), x + a.dp(15), y + i * a.dp(9), p);
    p.setStyle(Paint.Style.FILL);
    text(c, T.s("Controls"), x, y + a.dp(50), 17, true, Ink.TEXT);
    y = h * .62f;
    text(c, T.s("Slide to turn the page."), x, y, 15, false, Ink.TEXT);
    text(c, T.s("Two taps, or two fingers: zoom."), x, y + a.dp(25), 15, false, Ink.TEXT);
    text(c, T.s("Volume buttons turn the page too."), x, y + a.dp(50), 15, false, Ink.TEXT);
    text(c, T.s("Touch a balloon and it comes closer."), x, y + a.dp(75), 15, false, Ink.TEXT);
    text(c, T.s("Touch to start"), x, h - a.dp(46), 16, true, Ink.LIME);
  }

  private void arrow(Canvas c, float x, float y, int way) {
    float u = a.dp(13);
    arrow.rewind();
    arrow.moveTo(x - way * u * .5f, y - u);
    arrow.lineTo(x + way * u * .5f, y);
    arrow.lineTo(x - way * u * .5f, y + u);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(a.dp(4));
    p.setColor(Ink.LIME);
    c.drawPath(arrow, p);
    p.setStyle(Paint.Style.FILL);
  }

  private void text(Canvas c, String s, float x, float y, int size, boolean strong, int color) {
    p.setTypeface(strong ? a.bold : a.regular);
    p.setTextSize(a.dp(size));
    p.setTextAlign(Paint.Align.CENTER);
    p.setColor(color);
    c.drawText(s, x, y, p);
  }
}
