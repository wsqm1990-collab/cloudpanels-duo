package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Choosing a part of the sheet: by its colour, by hand, or by a figure. */
final class Choose implements Slate.Mode {
  private static final String[] WAYS = {T.s("Automatic"), T.s("Freehand"), T.s("Rectangle"), T.s("Ellipse")}, ICONS = {"auto", "lasso", "rect", "oval"}, OPS = {T.s("New"), T.s("Add~2"), T.s("Remove")};
  private static byte[] kept;
  private final Atelier a;
  private final Kit k;
  private final Slate s;
  private int way, op, tolerance;
  private LinearLayout bar;
  private final Path path = new Path();
  private boolean drawing;
  /** How far the finger went since it came down, on the screen. */
  private float far;
  private float x0, y0, x1, y1, lastX, lastY, fromX;
  private int fromT;
  private byte[] before;
  /** The outline by hand, still open: taps add straight sides. */
  private final List<float[]> corners = new ArrayList<>();
  private long downAt;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

  Choose(Atelier a) {
    this.a = a;
    k = a.k;
    s = a.slate;
    way = a.p.getInt("selecao", 1);
    tolerance = a.p.getInt("selecaoLimiar", 20);
  }

  void start() {
    a.mode(this);
    op = Engine.chosen(a.d.doc) ? 1 : 0;
    build();
    s.render();
  }

  private void build() {
    if (bar != null) a.over.removeView(bar);
    bar = k.pad(k.col(), 10, 9, 10, 9);
    bar.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    bar.setClickable(true);
    boolean any = Engine.chosen(a.d.doc);
    LinearLayout r = k.row();
    for (int i = 0; i < WAYS.length; i++) {
      int n = i;
      tool(r, ICONS[i], WAYS[i], way == i, () -> {
        way = n;
        a.p.edit().putInt("selecao", n).apply();
        path.rewind();
        corners.clear();
        build();
        s.invalidate();
      });
    }
    k.put(bar, r);
    k.gap(bar, 7);
    LinearLayout q = k.row();
    k.add(q, k.tabs(OPS, null, op, n -> {
      op = n;
      build();
    }), -2, -2);
    k.push(q);
    k.add(q, k.button(T.s("Done"), Kit.MAIN, () -> a.quiet()), -2, 42);
    k.put(bar, q);
    if (any || kept != null) {
      k.gap(bar, 7);
      LinearLayout t = k.row();
      if (any) {
        tool(t, "invert", T.s("Invert"), false, () -> after(() -> Engine.selInvert(a.d.doc)));
        tool(t, "copy", T.s("Copy"), false, () -> {
          if (a.take(false, false)) {
            a.quiet();
            a.paste();
          }
        });
        tool(t, "feather", T.s("Feather"), false, this::feather);
        tool(t, "bucket", T.s("Fill"), false, () -> {
          int[] b = new int[4];
          Work.Layer l = a.d.now();
          if (a.forbidden() != null) {
            k.toast(a.forbidden());
            return;
          }
          Engine.fillAll(a.d.doc, l.target(), a.color, l.lock, b);
          if (a.d.patched()) {
            s.changed(b);
            a.did();
          }
        });
        tool(t, "arrowhead", T.s("Move"), false, a::transform);
        tool(t, "reading", T.s("Save~2"), false, () -> {
          kept = Engine.selGet(a.d.doc);
          k.toast(T.s("Kept until the drawing is closed"));
          build();
        });
      }
      if (kept != null && kept.length == a.d.w * a.d.h) tool(t, "upload", T.s("Load"), false, () -> after(() -> Engine.selSet(a.d.doc, kept)));
      if (any) tool(t, "close", T.s("Clear"), false, () -> {
        op = 0;
        after(() -> Engine.selNone(a.d.doc));
      });
      k.put(bar, t);
    }
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(k.dp(560), a.over.getWidth() - k.dp(16)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(10);
    a.over.addView(bar, lp);
  }

  private void tool(LinearLayout r, String icon, String name, boolean on, Runnable x) {
    LinearLayout l = k.pad(k.col(), 2, 6);
    l.setGravity(Gravity.CENTER);
    l.setBackground(Ink.touch(k.density, on ? 0x26ffa06a : 0x00101010, 11, 0));
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph(icon, 21, on ? Ink.WARM : Ink.TEXT));
    k.add(l, v, 22, 22);
    k.gap(l, 4);
    TextView t = k.one(k.text(name, 11.5f, on ? Ink.WARM : Ink.MUTED));
    t.setGravity(Gravity.CENTER);
    k.add(l, t, -2, -2);
    l.setContentDescription(name);
    k.act(l, x);
    k.add(r, l, 0, -2, 1);
  }

  private void after(Runnable r) {
    r.run();
    s.render();
    build();
  }

  private void feather() {
    byte[] was = Engine.selGet(a.d.doc);
    Kit.Sheet q = k.sheet(T.s("Feather the edge"));
    TextView t = q.say("0 px");
    k.put(q.body, k.slider(T.s("Feather"), 0, 80, 0, (v, up) -> {
      t.setText(v + " px");
      if (!up) return;
      Engine.selSet(a.d.doc, was);
      if (v > 0) Engine.selFeather(a.d.doc, v);
      s.render();
    }));
    k.gap(q.body, 8);
    k.put(q.body, k.text(T.s("Grow or shrink"), 13, Ink.MUTED));
    k.gap(q.body, 6);
    LinearLayout r = k.row();
    k.add(r, k.button("− 2 px", Kit.SECOND, () -> after(() -> Engine.selGrow(a.d.doc, -2))), 0, 44, 1);
    k.gap(r, 9);
    k.add(r, k.button("+ 2 px", Kit.SECOND, () -> after(() -> Engine.selGrow(a.d.doc, 2))), 0, 44, 1);
    k.put(q.body, r);
    q.go(T.s("Done"), null, Kit.MAIN, () -> {});
    q.show();
  }

  // ---- The finger ---------------------------------------------------------------------------------------------

  public void down(float x, float y) {
    drawing = true;
    far = 0;
    x0 = x1 = lastX = x;
    y0 = y1 = lastY = y;
    downAt = android.os.SystemClock.uptimeMillis();
    if (way == 0) {
      before = Engine.selGet(a.d.doc);
      fromX = x;
      fromT = tolerance;
      auto();
    } else if (way == 1) {
      if (corners.isEmpty()) {
        path.rewind();
        path.moveTo(x, y);
      } else path.lineTo(x, y);
      corners.add(new float[] {x, y});
    }
    s.invalidate();
  }

  private void auto() {
    Engine.selSet(a.d.doc, before);
    Engine.selAuto(a.d.doc, a.d.reference == null ? 0 : a.d.reference.id, (int) Math.floor(x0), (int) Math.floor(y0), tolerance * 255 / 100, op);
    s.render();
    a.hint(T.s("Threshold {0}%   ·   slide sideways", tolerance));
  }

  public void move(float x, float y) {
    if (!drawing) return;
    far = Math.max(far, (float) Math.hypot(x - x0, y - y0) * s.zoom);
    x1 = x;
    y1 = y;
    if (way == 0) {
      int t = Math.max(0, Math.min(100, fromT + (int) ((x - fromX) * s.zoom / s.dp(4))));
      if (t != tolerance) {
        tolerance = t;
        auto();
      }
      return;
    }
    if (way == 1 && Math.hypot(x - lastX, y - lastY) * s.zoom > 2.5f) {
      path.lineTo(x, y);
      lastX = x;
      lastY = y;
    }
    s.invalidate();
  }

  public void up(float x, float y) {
    if (!drawing) return;
    drawing = false;
    move(x, y);
    x1 = x;
    y1 = y;
    if (way == 0) {
      a.hint(null);
      a.p.edit().putInt("selecaoLimiar", tolerance).apply();
      if (op == 0) op = 1;
      build();
      return;
    }
    if (way == 1) {
      float[] f = corners.get(0);
      boolean tap = far < s.dp(9);
      boolean home = corners.size() > 1 && Math.hypot(x - f[0], y - f[1]) * s.zoom < s.dp(22);
      if (tap && !home) {
        a.hint(T.s("Touch the starting point to close"));
        return; // A straight side; it goes on.
      }
      path.close();
      corners.clear();
      a.hint(null);
    } else {
      if (Math.hypot(x1 - x0, y1 - y0) * s.zoom < s.dp(8)) return;
      path.rewind();
      RectF r = new RectF(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1));
      if (way == 2) path.addRect(r, Path.Direction.CW);
      else path.addOval(r, Path.Direction.CW);
    }
    put();
  }

  /** The path becomes part of what is chosen. */
  private void put() {
    RectF r = new RectF();
    path.computeBounds(r, true);
    if (!r.intersect(0, 0, a.d.w, a.d.h) || r.width() < 1 || r.height() < 1) {
      path.rewind();
      s.invalidate();
      return;
    }
    int l = (int) Math.floor(r.left), t = (int) Math.floor(r.top), w = (int) Math.ceil(r.right) - l, h = (int) Math.ceil(r.bottom) - t;
    try {
      Bitmap b = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(b);
      c.translate(-l, -t);
      Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
      c.drawPath(path, q);
      Engine.selPut(a.d.doc, b, l, t, op);
      b.recycle();
    } catch (OutOfMemoryError e) {
      k.toast(T.s("Not enough memory for this selection."));
    }
    path.rewind();
    if (op == 0) op = 1;
    s.render();
    build();
  }

  public void cancel() {
    drawing = false;
    if (way == 0 && before != null) {
      Engine.selSet(a.d.doc, before);
      s.render();
    }
    if (way != 1) path.rewind();
    a.hint(null);
    s.invalidate();
  }

  public void draw(Canvas c) {
    c.save();
    c.concat(s.to);
    Path q = path;
    if (drawing && way >= 2) {
      q = new Path();
      RectF r = new RectF(Math.min(x0, x1), Math.min(y0, y1), Math.max(x0, x1), Math.max(y0, y1));
      if (way == 2) q.addRect(r, Path.Direction.CW);
      else q.addOval(r, Path.Direction.CW);
    }
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(2.4f / s.zoom);
    p.setColor(0xcc101820);
    p.setPathEffect(null);
    c.drawPath(q, p);
    p.setStrokeWidth(1.4f / s.zoom);
    p.setColor(0xffffffff);
    p.setPathEffect(new DashPathEffect(new float[] {7 / s.zoom, 5 / s.zoom}, 0));
    c.drawPath(q, p);
    p.setPathEffect(null);
    if (way == 1 && !corners.isEmpty()) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(Ink.WARM);
      c.drawCircle(corners.get(0)[0], corners.get(0)[1], s.dp(7) / s.zoom, p);
    }
    c.restore();
  }

  public void close() {
    if (bar != null) a.over.removeView(bar);
    a.hint(null);
    if (a.slate.mode == this) a.mode(null);
    s.render();
  }

  static void forget() {
    kept = null;
  }
}
