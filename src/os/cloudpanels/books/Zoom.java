package os.cloudpanels.books;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** One picture of the book, as large as he wants: a map, a drawing, a table that came as a photo. */
final class Zoom extends View {
  static void open(Study a, Volume v, String name, boolean dark) {
    new Thread("figura") {
      public void run() {
        Bitmap b = null;
        try {
          byte[] all = v.picture(name);
          if (all != null) b = Pen.small(all, 1600, 1600);
        } catch (Exception | OutOfMemoryError e) {
          b = null;
        }
        final Bitmap got = b;
        a.main.post(() -> {
          if (got != null && !a.isFinishing()) show(a, a.k, got);
        });
      }
    }.start();
  }

  static void show(Activity a, Kit k, Bitmap b) {
    final Dialog d = new Dialog(a, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
    FrameLayout f = new FrameLayout(a);
    f.setBackgroundColor(0xff0a1018);
    f.addView(new Zoom(a, b, k.density, d::dismiss), new FrameLayout.LayoutParams(-1, -1));
    ImageView x = k.icon("close", T.s("Close"), 22, Ink.TEXT, 0xb0172230, d::dismiss);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.dp(48), k.dp(48), Gravity.TOP | Gravity.RIGHT);
    lp.setMargins(0, k.dp(12), k.dp(12), 0);
    f.addView(x, lp);
    d.setContentView(f);
    Gate.sheet(a, d, true);
    d.setOnDismissListener(z -> Gate.sheet(a, d, false));
    d.show();
  }

  private final Bitmap b;
  private final Runnable close;
  private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), white = new Paint();
  private final Matrix m = new Matrix();
  /** How large, against the size in which it fits; and where its middle is. */
  private float z = 1, cx, cy, fit = 1;
  private final ScaleGestureDetector two;
  private final GestureDetector one;

  private Zoom(Context c, Bitmap b, float density, Runnable close) {
    super(c);
    this.b = b;
    this.close = close;
    white.setColor(0xffffffff);
    setContentDescription(T.s("Picture of the book"));
    two = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
      public boolean onScale(ScaleGestureDetector d) {
        float to = Math.max(1, Math.min(8, z * d.getScaleFactor())), k = to / z;
        cx = d.getFocusX() + (cx - d.getFocusX()) * k;
        cy = d.getFocusY() + (cy - d.getFocusY()) * k;
        z = to;
        hold();
        return true;
      }
    });
    one = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
      public boolean onDown(MotionEvent e) {
        return true;
      }

      public boolean onScroll(MotionEvent a, MotionEvent e, float dx, float dy) {
        cx -= dx;
        cy -= dy;
        hold();
        return true;
      }

      public boolean onDoubleTap(MotionEvent e) {
        float to = z > 1.2f ? 1 : 2.6f, k = to / z;
        cx = e.getX() + (cx - e.getX()) * k;
        cy = e.getY() + (cy - e.getY()) * k;
        z = to;
        hold();
        return true;
      }

      public boolean onSingleTapConfirmed(MotionEvent e) {
        if (z <= 1.05f) close.run();
        return true;
      }
    });
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    fit = Math.min(w / (float) b.getWidth(), h / (float) b.getHeight());
    cx = w / 2f;
    cy = h / 2f;
    z = 1;
  }

  /** It does not leave the screen. */
  private void hold() {
    float w = b.getWidth() * fit * z, h = b.getHeight() * fit * z;
    cx = w <= getWidth() ? getWidth() / 2f : Math.max(getWidth() - w / 2, Math.min(w / 2, cx));
    cy = h <= getHeight() ? getHeight() / 2f : Math.max(getHeight() - h / 2, Math.min(h / 2, cy));
    invalidate();
  }

  public boolean onTouchEvent(MotionEvent e) {
    two.onTouchEvent(e);
    if (!two.isInProgress()) one.onTouchEvent(e);
    return true;
  }

  protected void onDraw(Canvas c) {
    float s = fit * z, w = b.getWidth() * s, h = b.getHeight() * s;
    if (b.hasAlpha()) c.drawRect(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, white);
    m.setScale(s, s);
    m.postTranslate(cx - w / 2, cy - h / 2);
    c.drawBitmap(b, m, p);
  }
}
