package os.cloudpanels.brisa;

import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/**
 * A small window that floats over the sheet: the whole drawing while one works from near, or a picture
 * to look at. One finger takes a color from it; two bring it nearer; its top moves it, its corner sizes it.
 */
final class Mirror extends FrameLayout {
  private final Atelier a;
  private final Kit k;
  private final Look look;
  private final LinearLayout tabs;
  private Bitmap sheet, picture;
  /** 0: the drawing. 1: a picture of his. */
  private int which;
  private boolean flipped;
  private final Matrix m = new Matrix(), back = new Matrix();
  /** How near, and where the middle of the window looks at (0 to 1). */
  private float zoom = 1, mx = .5f, my = .5f;
  private final Runnable fresh = this::fresh;

  Mirror(Atelier a) {
    super(a);
    this.a = a;
    k = a.k;
    setBackground(Ink.box(k.density, 0xfa172230, 14, 0xff35465c));
    setClickable(true);
    LinearLayout all = k.col();
    LinearLayout top = k.pad(new Bar(), 4, 2, 2, 2);
    tabs = k.row();
    k.add(top, tabs, -2, -2);
    k.push(top);
    k.add(top, a.icon("fliph", T.s("Mirror the reference"), v -> {
      flipped = !flipped;
      place();
    }), 34, 36);
    k.add(top, a.icon("close", T.s("Close the reference"), v -> a.mirror(false)), 34, 36);
    k.add(all, top, -1, 40);
    look = new Look();
    k.add(all, look, -1, 0, 1);
    addView(all, new LayoutParams(-1, -1));
    names();
    // The corner that makes it larger.
    ImageView corner = new ImageView(a);
    corner.setImageDrawable(k.glyph("corner", 16, 0xb0dfe7f2));
    corner.setScaleType(ImageView.ScaleType.CENTER);
    corner.setContentDescription(T.s("Reference size"));
    addView(corner, new LayoutParams(k.dp(34), k.dp(34), Gravity.RIGHT | Gravity.BOTTOM));
    size(corner);
    fresh();
  }

  private void names() {
    tabs.removeAllViews();
    tabs.addView(k.tabs(new String[] {T.s("Canvas"), T.s("Image")}, null, which, n -> {
      if (n == 1 && (picture == null || which == 1)) {
        a.back = this::brought;
        a.ask("image/*", Atelier.MIRROR);
      }
      which = n;
      zoom = 1;
      mx = my = .5f;
      names();
      place();
    }));
  }

  private void brought(Uri u) {
    a.io.execute(() -> {
      Bitmap b = null;
      try {
        b = Work.picture(a, u, 1100);
      } catch (Exception | OutOfMemoryError e) {
        // Told below.
      }
      Bitmap got = b;
      a.handler.post(() -> {
        if (a.ended) return;
        if (got == null) {
          k.toast(T.s("Could not open this image."));
          return;
        }
        picture = got;
        which = 1;
        names();
        place();
      });
    });
  }

  /** The drawing changed: the window follows when the hand rests. */
  void later() {
    a.handler.removeCallbacks(fresh);
    a.handler.postDelayed(fresh, 260);
  }

  private void fresh() {
    Work d = a.d;
    if (d == null || d.doc == 0 || a.slate == null || a.slate.frozen) return;
    float s = Math.min(1, 900f / Math.max(d.w, d.h));
    int w = Math.max(1, Math.round(d.w * s)), h = Math.max(1, Math.round(d.h * s));
    try {
      if (sheet == null || sheet.getWidth() != w || sheet.getHeight() != h) sheet = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Engine.shrink(d.doc, 0, sheet);
    } catch (OutOfMemoryError e) {
      sheet = null;
    }
    place();
  }

  private Bitmap now() {
    return which == 1 ? picture : sheet;
  }

  private void place() {
    Bitmap b = now();
    int w = look.getWidth(), h = look.getHeight();
    if (b != null && w > 0 && h > 0) {
      float s = Math.min(w / (float) b.getWidth(), h / (float) b.getHeight()) * zoom, bw = b.getWidth() * s, bh = b.getHeight() * s;
      mx = bw <= w ? .5f : Math.max(w / bw / 2, Math.min(1 - w / bw / 2, mx));
      my = bh <= h ? .5f : Math.max(h / bh / 2, Math.min(1 - h / bh / 2, my));
      m.setScale(s, s);
      m.postTranslate(w / 2f - mx * bw, h / 2f - my * bh);
      if (flipped) m.postScale(-1, 1, w / 2f, 0);
      m.invert(back);
    }
    look.invalidate();
  }

  void shut() {
    a.handler.removeCallbacks(fresh);
    sheet = picture = null;
  }

  private final class Look extends View {
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final ScaleGestureDetector pinch;
    private float x, y, px, py;
    private boolean two, picked;

    Look() {
      super(a);
      setContentDescription(T.s("Reference"));
      pinch = new ScaleGestureDetector(a, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
        public boolean onScale(ScaleGestureDetector s) {
          zoom = Math.max(1, Math.min(8, zoom * s.getScaleFactor()));
          place();
          return true;
        }
      });
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      place();
    }

    protected void onDraw(Canvas c) {
      c.drawColor(0xff0d141d);
      Bitmap b = now();
      if (b != null) c.drawBitmap(b, m, p);
      else {
        p.setColor(Ink.DIM);
        p.setTypeface(k.medium);
        p.setTextSize(k.dp(12.5f));
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(T.s("Touch Image to choose"), getWidth() / 2f, getHeight() / 2f, p);
      }
      if (picked) {
        float r = k.dp(20), cy = Math.max(r * 1.2f, y - k.dp(46));
        p.setStyle(Paint.Style.FILL);
        p.setColor(a.color);
        c.drawCircle(x, cy, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(k.dp(2.5f));
        p.setColor(0xffffffff);
        c.drawCircle(x, cy, r, p);
        p.setStyle(Paint.Style.FILL);
      }
    }

    private void pick() {
      Bitmap b = now();
      if (b == null) return;
      float[] q = {x, y};
      back.mapPoints(q);
      int bx = (int) q[0], by = (int) q[1];
      if (bx < 0 || by < 0 || bx >= b.getWidth() || by >= b.getHeight()) return;
      int c = b.getPixel(bx, by);
      if (Color.alpha(c) < 40) return;
      picked = true;
      a.paint(c | 0xff000000);
    }

    public boolean onTouchEvent(MotionEvent e) {
      pinch.onTouchEvent(e);
      int act = e.getActionMasked();
      float ax = 0, ay = 0;
      int n = e.getPointerCount();
      for (int i = 0; i < n; i++) {
        ax += e.getX(i) / n;
        ay += e.getY(i) / n;
      }
      if (act == MotionEvent.ACTION_DOWN) two = false;
      if (n > 1) {
        if (two && act == MotionEvent.ACTION_MOVE && now() != null) {
          float s = Math.min(getWidth() / (float) now().getWidth(), getHeight() / (float) now().getHeight()) * zoom;
          mx -= (ax - px) / (now().getWidth() * s) * (flipped ? -1 : 1);
          my -= (ay - py) / (now().getHeight() * s);
          place();
        }
        two = true;
        picked = false;
      } else if (!two && (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_MOVE)) {
        x = ax;
        y = ay;
        pick();
        invalidate();
      }
      px = ax;
      py = ay;
      if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
        picked = false;
        invalidate();
      }
      return true;
    }
  }

  // ---- Where it is ---------------------------------------------------------------------------------------

  /** The window goes with its bar, even when the finger starts on a button of it: in some languages they take the whole bar. */
  private final class Bar extends LinearLayout {
    private float x, y;
    private int left, up;

    Bar() {
      super(a);
      setGravity(Gravity.CENTER_VERTICAL);
    }

    private void down(MotionEvent e) {
      FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) Mirror.this.getLayoutParams();
      x = e.getRawX();
      y = e.getRawY();
      left = lp.leftMargin;
      up = lp.topMargin;
    }

    public boolean onInterceptTouchEvent(MotionEvent e) {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) down(e);
      return e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.hypot(e.getRawX() - x, e.getRawY() - y) > k.dp(9);
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) down(e);
      else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) Mirror.this.getLayoutParams();
        lp.leftMargin = Math.round(left + e.getRawX() - x);
        lp.topMargin = Math.round(up + e.getRawY() - y);
        keep(lp);
      } else save();
      return true;
    }
  }

  private void size(View by) {
    float[] at = new float[4];
    by.setOnTouchListener((v, e) -> {
      LayoutParams lp = (LayoutParams) getLayoutParams();
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
        at[0] = e.getRawX();
        at[1] = e.getRawY();
        at[2] = lp.width;
        at[3] = lp.height;
      } else if (e.getActionMasked() == MotionEvent.ACTION_MOVE) {
        lp.width = Math.round(at[2] + e.getRawX() - at[0]);
        lp.height = Math.round(at[3] + e.getRawY() - at[1]);
        keep(lp);
      } else save();
      return true;
    });
  }

  /** Inside the screen, whatever its size. */
  private void keep(LayoutParams lp) {
    int w = a.over.getWidth() > 0 ? a.over.getWidth() : k.dp(k.width()), h = a.over.getHeight() > 0 ? a.over.getHeight() : k.dp(k.height());
    lp.width = Math.max(k.dp(190), Math.min(w - k.dp(16), lp.width));
    lp.height = Math.max(k.dp(150), Math.min(h - k.dp(70), lp.height));
    lp.leftMargin = Math.max(k.dp(4), Math.min(w - lp.width - k.dp(4), lp.leftMargin));
    lp.topMargin = Math.max(k.dp(56), Math.min(h - lp.height - k.dp(4), lp.topMargin));
    setLayoutParams(lp);
  }

  private void save() {
    LayoutParams lp = (LayoutParams) getLayoutParams();
    a.p.edit().putInt("refX", lp.leftMargin).putInt("refY", lp.topMargin).putInt("refL", lp.width).putInt("refA", lp.height).apply();
  }

  void enter() {
    LayoutParams lp = new LayoutParams(a.p.getInt("refL", k.dp(228)), a.p.getInt("refA", k.dp(270)), Gravity.LEFT | Gravity.TOP);
    lp.leftMargin = a.p.getInt("refX", k.dp(k.width() - 236));
    lp.topMargin = a.p.getInt("refY", k.dp(62));
    a.over.addView(this, 0, lp);
    keep(lp);
  }
}
