package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** The sheet made smaller or larger around the drawing. */
final class Crop implements Slate.Mode {
  private static final String[] SHAPES = {T.s("Free"), T.s("As it is"), T.s("Square"), "3 : 4", "9 : 16", T.s("Comic")};
  private static final float[] RATIOS = {0, -1, 1, .75f, .5625f, .65f};
  private final Atelier a;
  private final Kit k;
  private final Slate s;
  private final Work d;
  private final RectF r;
  private int shape;
  private LinearLayout bar;
  private TextView about;
  private int held;
  private float x0, y0;
  private RectF was;
  private boolean done;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

  Crop(Atelier a) {
    this.a = a;
    k = a.k;
    s = a.slate;
    d = a.d;
    r = new RectF(0, 0, d.w, d.h);
  }

  void start() {
    a.mode(this);
    // Room around the sheet, so that it can be pulled outwards.
    s.fit(k.dp(46));
    bar = k.pad(k.col(), 12, 10, 12, 10);
    bar.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    bar.setClickable(true);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(k.dp(560), a.over.getWidth() - k.dp(16)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(10);
    a.over.addView(bar, lp);
    build();
  }

  private void build() {
    bar.removeAllViews();
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(k.tabs(SHAPES, null, shape, n -> {
      shape = n;
      float q = ratio();
      if (q > 0) {
        // As large as fits inside of what is chosen now.
        float w = Math.min(r.width(), r.height() * q), t = w / q, x = r.centerX(), y = r.centerY();
        r.set(x - w / 2, y - t / 2, x + w / 2, y + t / 2);
      }
      build();
      s.invalidate();
    }));
    k.put(bar, h);
    k.gap(bar, 8);
    about = k.put(bar, k.text("", 13, Ink.MUTED));
    k.gap(bar, 9);
    LinearLayout b = k.row();
    k.add(b, k.button(T.s("Cancel"), Kit.SECOND, () -> end(false)), 0, 46, 1);
    k.gap(b, 10);
    k.add(b, k.button(T.s("Use this canvas"), Kit.MAIN, () -> end(true)), 0, 46, 1.6f);
    k.put(bar, b);
    tell();
  }

  private float ratio() {
    return RATIOS[shape] < 0 ? d.w / (float) d.h : RATIOS[shape];
  }

  private int[] size() {
    return new int[] {Math.round(r.left), Math.round(r.top), Math.round(r.width()), Math.round(r.height())};
  }

  private boolean fits(int[] v) {
    return Work.size(v[2], v[3]) && Work.most(a, v[2], v[3]) >= d.used();
  }

  private void tell() {
    int[] v = size();
    boolean ok = fits(v);
    about.setText(v[2] + " × " + v[3] + "   ·   " + (ok ? T.s("up to {0} layers", Work.most(a, v[2], v[3])) : T.s("too large for the layers of this drawing")));
    about.setTextColor(ok ? Ink.MUTED : Ink.RED);
  }

  public void down(float x, float y) {
    float near = s.dp(30) / s.zoom;
    boolean l = Math.abs(x - r.left) < near, e = Math.abs(x - r.right) < near, t = Math.abs(y - r.top) < near, b = Math.abs(y - r.bottom) < near;
    boolean in = x > r.left - near && x < r.right + near && y > r.top - near && y < r.bottom + near;
    // Bits: left, right, top, bottom; 16: all of it.
    held = !in ? 0 : (l ? 1 : e ? 2 : 0) | (t ? 4 : b ? 8 : 0);
    if (in && held == 0) held = 16;
    x0 = x;
    y0 = y;
    was = new RectF(r);
  }

  public void move(float x, float y) {
    if (was == null || held == 0) return;
    float dx = x - x0, dy = y - y0, q = ratio();
    r.set(was);
    if (held == 16) r.offset(dx, dy);
    else {
      if ((held & 1) != 0) r.left = Math.min(was.left + dx, was.right - 64);
      if ((held & 2) != 0) r.right = Math.max(was.right + dx, was.left + 64);
      if ((held & 4) != 0) r.top = Math.min(was.top + dy, was.bottom - 64);
      if ((held & 8) != 0) r.bottom = Math.max(was.bottom + dy, was.top + 64);
      if (q > 0) {
        if ((held & 3) != 0) {
          float h = r.width() / q;
          if ((held & 4) != 0) r.top = r.bottom - h;
          else if ((held & 8) != 0) r.bottom = r.top + h;
          else {
            float m = was.centerY();
            r.top = m - h / 2;
            r.bottom = m + h / 2;
          }
        } else {
          float w = r.height() * q, m = was.centerX();
          r.left = m - w / 2;
          r.right = m + w / 2;
        }
      }
    }
    // It holds on to the borders of the sheet as it is.
    if (q == 0 || held == 16) {
      float near = s.dp(8) / s.zoom;
      if (held == 16) {
        float sx = Math.abs(r.left) < near ? -r.left : Math.abs(r.right - d.w) < near ? d.w - r.right : 0, sy = Math.abs(r.top) < near ? -r.top : Math.abs(r.bottom - d.h) < near ? d.h - r.bottom : 0;
        r.offset(sx, sy);
      } else {
        if (Math.abs(r.left) < near) r.left = 0;
        if (Math.abs(r.top) < near) r.top = 0;
        if (Math.abs(r.right - d.w) < near) r.right = d.w;
        if (Math.abs(r.bottom - d.h) < near) r.bottom = d.h;
      }
    }
    tell();
    s.invalidate();
  }

  public void up(float x, float y) {
    was = null;
  }

  public void cancel() {
    if (was != null) r.set(was);
    was = null;
    s.invalidate();
  }

  public void draw(Canvas c) {
    if (done) return;
    Path f = new Path();
    f.addRect(r, Path.Direction.CW);
    f.transform(s.to);
    Path all = new Path();
    all.setFillType(Path.FillType.EVEN_ODD);
    all.addRect(0, 0, s.getWidth(), s.getHeight(), Path.Direction.CW);
    all.addPath(f);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0x99080d14);
    c.drawPath(all, p);
    c.save();
    c.concat(s.to);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.2f / s.zoom);
    p.setColor(0x66ffffff);
    for (int i = 1; i < 3; i++) {
      c.drawLine(r.left + r.width() * i / 3, r.top, r.left + r.width() * i / 3, r.bottom, p);
      c.drawLine(r.left, r.top + r.height() * i / 3, r.right, r.top + r.height() * i / 3, p);
    }
    p.setStrokeWidth(2 / s.zoom);
    p.setColor(Ink.WARM);
    c.drawRect(r, p);
    p.setStrokeWidth(6 / s.zoom);
    p.setStrokeCap(Paint.Cap.ROUND);
    float u = Math.min(26 / s.zoom * k.density, Math.min(r.width(), r.height()) / 4), x = r.centerX(), y = r.centerY();
    float[] v = {r.left, r.top, r.left + u, r.top, r.left, r.top, r.left, r.top + u, r.right, r.top, r.right - u, r.top, r.right, r.top, r.right, r.top + u, r.left, r.bottom, r.left + u, r.bottom, r.left, r.bottom, r.left, r.bottom - u, r.right, r.bottom, r.right - u, r.bottom, r.right, r.bottom, r.right, r.bottom - u, x - u / 2, r.top, x + u / 2, r.top, x - u / 2, r.bottom, x + u / 2, r.bottom, r.left, y - u / 2, r.left, y + u / 2, r.right, y - u / 2, r.right, y + u / 2};
    c.drawLines(v, p);
    p.setStrokeCap(Paint.Cap.BUTT);
    c.restore();
  }

  private void end(boolean commit) {
    if (done) return;
    int[] v = size();
    boolean same = v[0] == 0 && v[1] == 0 && v[2] == d.w && v[3] == d.h;
    if (commit && !same && !fits(v)) {
      k.toast(T.s("This canvas does not fit in memory with the layers you have. Merge some or choose a smaller one."));
      return;
    }
    done = true;
    a.over.removeView(bar);
    if (s.mode == this) a.mode(null);
    if (!commit || same) {
      s.fit();
      return;
    }
    a.reshape(() -> Engine.crop(d.doc, v[0], v[1], v[2], v[3]), v[2], v[3]);
  }

  public void close() {
    end(false);
  }
}
