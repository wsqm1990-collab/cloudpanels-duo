package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** Moving, sizing, turning and bending what is in a layer. It is painted again only once, at the end. */
final class Move implements Slate.Mode {
  private static final String[] WAYS = {T.s("Free"), T.s("Uniform"), T.s("Distort"), T.s("Warp")};
  private static final int FREE = 0, EVEN = 1, LEAN = 2, BEND = 3, NET = 14;
  private final Atelier a;
  private final Kit k;
  private final Slate s;
  private final Work d;
  private int way;
  private boolean pixels, sticky = true, done;
  private long piece;
  private Work.Layer l;
  private Bitmap pic, above;
  private final int[] box = new int[4];
  private int w, h;
  /** The corners, from the top left on, clockwise. */
  private float[] q = new float[8];
  private float[] first;
  /** The sixteen points of the bend. */
  private float[] net;
  private LinearLayout bar;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private int held = -1;
  private float downX, downY;
  private float[] was;
  private double turnFrom;

  Move(Atelier a) {
    this.a = a;
    k = a.k;
    s = a.slate;
    d = a.d;
    way = Math.min(1, a.p.getInt("transformar", 1));
  }

  void start(Runnable then) {
    l = d.now();
    try {
      piece = Engine.lift(d.doc, l.target(), true, box);
      if (piece == 0) {
        Engine.patchFree(d.doc, Engine.patchEnd(d.doc));
        k.toast(Engine.chosen(d.doc) ? T.s("There is nothing from this layer in the selection.") : T.s("This layer is empty."));
        return;
      }
      w = box[2] - box[0];
      h = box[3] - box[1];
      float f = Math.min(1, 1100f / Math.max(w, h));
      pic = Bitmap.createBitmap(Math.max(1, Math.round(w * f)), Math.max(1, Math.round(h * f)), Bitmap.Config.ARGB_8888);
      Engine.pieceTo(piece, w, h, pic);
      int i = d.layers.indexOf(l);
      if (i < d.layers.size() - 1) {
        float g = Math.min(1, 1000f / Math.max(d.w, d.h));
        above = Bitmap.createBitmap(Math.max(1, Math.round(d.w * g)), Math.max(1, Math.round(d.h * g)), Bitmap.Config.ARGB_8888);
        d.show();
        Engine.some(d.doc, i + 1, d.layers.size(), 0, above);
      }
    } catch (OutOfMemoryError e) {
      k.toast(T.s("Not enough memory to move this."));
      undo();
      s.all();
      return;
    }
    q = new float[] {box[0], box[1], box[2], box[1], box[2], box[3], box[0], box[3]};
    first = q.clone();
    a.mode(this);
    s.all();
    build();
  }

  private void build() {
    if (bar != null) a.over.removeView(bar);
    bar = k.pad(k.col(), 10, 9, 10, 9);
    bar.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    bar.setClickable(true);
    LinearLayout r = k.row();
    HorizontalScrollView hs = new HorizontalScrollView(a);
    hs.setHorizontalScrollBarEnabled(false);
    hs.addView(k.tabs(WAYS, null, way, n -> {
      if (n == BEND && way != BEND) bend();
      else if (way == BEND && n != BEND) square();
      if (way == LEAN && n < LEAN) square();
      way = n;
      a.p.edit().putInt("transformar", Math.min(1, n)).apply();
      build();
      s.invalidate();
    }));
    k.add(r, hs, 0, -2, 1);
    k.put(bar, r);
    k.gap(bar, 6);
    LinearLayout t = k.row();
    tool(t, "fliph", T.s("Flip"), false, () -> flip(true));
    tool(t, "flipv", T.s("Upside down"), false, () -> flip(false));
    tool(t, "turn45", T.s("Rotate 45°"), false, () -> spin(45));
    tool(t, "fitin", T.s("Fit"), false, this::fit);
    tool(t, "auto", T.s("Snap"), sticky, () -> {
      sticky = !sticky;
      build();
    });
    tool(t, "grid", pixels ? T.s("Pixels") : T.s("Soft"), pixels, () -> {
      pixels = !pixels;
      build();
    });
    tool(t, "reset", T.s("Go back"), false, () -> {
      q = first.clone();
      net = null;
      if (way >= LEAN) way = EVEN;
      build();
      s.invalidate();
    });
    k.put(bar, t);
    k.gap(bar, 8);
    LinearLayout b = k.row();
    k.add(b, k.button(T.s("Cancel"), Kit.SECOND, () -> {
      end(false);
    }), 0, 46, 1);
    k.gap(b, 10);
    k.add(b, k.button(T.s("Done"), Kit.MAIN, () -> end(true)), 0, 46, 1.6f);
    k.put(bar, b);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(k.dp(560), a.over.getWidth() - k.dp(16)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(10);
    a.over.addView(bar, lp);
  }

  private void tool(LinearLayout r, String icon, String name, boolean on, Runnable x) {
    LinearLayout l = k.pad(k.col(), 1, 6);
    l.setGravity(Gravity.CENTER);
    l.setBackground(Ink.touch(k.density, on ? 0x26ffa06a : 0x00101010, 11, 0));
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph(icon, 20, on ? Ink.WARM : Ink.TEXT));
    k.add(l, v, 21, 21);
    k.gap(l, 4);
    TextView t = k.one(k.text(name, 11, on ? Ink.WARM : Ink.MUTED));
    t.setGravity(Gravity.CENTER);
    k.add(l, t, -2, -2);
    l.setContentDescription(name);
    k.act(l, x);
    k.add(r, l, 0, -2, 1);
  }

  // ---- What the buttons do ---------------------------------------------------------------------------

  private float cx() {
    return (q[0] + q[2] + q[4] + q[6]) / 4;
  }

  private float cy() {
    return (q[1] + q[3] + q[5] + q[7]) / 4;
  }

  private void every(Matrix m) {
    m.mapPoints(q);
    if (net != null) m.mapPoints(net);
    s.invalidate();
  }

  private void flip(boolean across) {
    Matrix m = new Matrix();
    // By the lines of the piece itself, however it was turned.
    float t = (float) Math.toDegrees(Math.atan2(q[3] - q[1], q[2] - q[0]));
    m.setRotate(-t, cx(), cy());
    m.postScale(across ? -1 : 1, across ? 1 : -1, cx(), cy());
    m.postRotate(t, cx(), cy());
    every(m);
  }

  private void spin(float deg) {
    Matrix m = new Matrix();
    m.setRotate(deg, cx(), cy());
    every(m);
  }

  /** As large as fits in the sheet, standing straight. */
  private void fit() {
    float f = Math.min(d.w / (float) w, d.h / (float) h), x = (d.w - w * f) / 2, y = (d.h - h * f) / 2;
    q = new float[] {x, y, x + w * f, y, x + w * f, y + h * f, x, y + h * f};
    if (net != null) bend();
    s.invalidate();
  }

  /** Out of a bend or a lean: a figure of straight sides again, about where it was. */
  private void square() {
    net = null;
    float x = cx(), y = cy();
    float ux = (q[2] - q[0] + q[4] - q[6]) / 4, uy = (q[3] - q[1] + q[5] - q[7]) / 4, vx = (q[6] - q[0] + q[4] - q[2]) / 4, vy = (q[7] - q[1] + q[5] - q[3]) / 4;
    q = new float[] {x - ux - vx, y - uy - vy, x + ux - vx, y + uy - vy, x + ux + vx, y + uy + vy, x - ux + vx, y - uy + vy};
  }

  /** The sixteen points, spread evenly over the figure as it is. */
  private void bend() {
    net = new float[32];
    for (int j = 0; j < 4; j++)
      for (int i = 0; i < 4; i++) {
        float u = i / 3f, v = j / 3f;
        for (int c = 0; c < 2; c++) net[(j * 4 + i) * 2 + c] = (q[c] * (1 - u) + q[2 + c] * u) * (1 - v) + (q[6 + c] * (1 - u) + q[4 + c] * u) * v;
      }
  }

  // ---- Where each point goes ----------------------------------------------------------------------------

  private Matrix matrix() {
    Matrix m = new Matrix();
    m.setPolyToPoly(new float[] {0, 0, w, 0, w, h, 0, h}, 0, q, 0, 4);
    return m;
  }

  /** The points of a net of n by n squares over the piece, in the drawing. */
  private float[] points(int n) {
    float[] v = new float[(n + 1) * (n + 1) * 2];
    if (net == null) {
      for (int j = 0, i = 0; j <= n; j++)
        for (int x = 0; x <= n; x++) {
          v[i++] = w * x / (float) n;
          v[i++] = h * j / (float) n;
        }
      matrix().mapPoints(v);
      return v;
    }
    for (int j = 0, i = 0; j <= n; j++) {
      float[] y = curve(j / (float) n);
      for (int x = 0; x <= n; x++) {
        float[] c = curve(x / (float) n);
        float px = 0, py = 0;
        for (int b = 0; b < 4; b++)
          for (int e = 0; e < 4; e++) {
            px += net[(b * 4 + e) * 2] * y[b] * c[e];
            py += net[(b * 4 + e) * 2 + 1] * y[b] * c[e];
          }
        v[i++] = px;
        v[i++] = py;
      }
    }
    return v;
  }

  private static float[] curve(float t) {
    float u = 1 - t;
    return new float[] {u * u * u, 3 * u * u * t, 3 * u * t * t, t * t * t};
  }

  // ---- The finger ---------------------------------------------------------------------------------------------

  /** The knobs: four corners, four sides, and the one that turns; or the sixteen of the bend. */
  private float[] knobs() {
    if (way == BEND) return net;
    float[] v = new float[18];
    System.arraycopy(q, 0, v, 0, 8);
    for (int i = 0; i < 4; i++) {
      int j = (i + 1) % 4;
      v[8 + i * 2] = (q[i * 2] + q[j * 2]) / 2;
      v[9 + i * 2] = (q[i * 2 + 1] + q[j * 2 + 1]) / 2;
    }
    // Above the upper side, away from the middle.
    float dx = v[8] - cx(), dy = v[9] - cy(), f = Math.max(.001f, (float) Math.hypot(dx, dy)), far = s.dp(38) / s.zoom;
    v[16] = v[8] + dx / f * far;
    v[17] = v[9] + dy / f * far;
    return v;
  }

  public void down(float x, float y) {
    float[] v = knobs();
    held = -1;
    float best = s.dp(24) / s.zoom;
    for (int i = 0; i < v.length / 2; i++) {
      float f = (float) Math.hypot(v[2 * i] - x, v[2 * i + 1] - y);
      if (f < best) {
        best = f;
        held = i;
      }
    }
    downX = x;
    downY = y;
    was = way == BEND ? net.clone() : q.clone();
    turnFrom = Math.atan2(y - cy(), x - cx());
  }

  public void move(float x, float y) {
    if (was == null) return;
    float dx = x - downX, dy = y - downY;
    if (way == BEND) {
      if (held >= 0) {
        net[held * 2] = was[held * 2] + dx;
        net[held * 2 + 1] = was[held * 2 + 1] + dy;
      } else {
        // The nearest ones come along with the finger, the farther the less.
        float reach = Math.max(1, (float) Math.hypot(was[6] - was[0], was[7] - was[1]) * .42f);
        for (int i = 0; i < 16; i++) {
          float f = (float) Math.hypot(was[2 * i] - downX, was[2 * i + 1] - downY) / reach, g = (float) Math.exp(-f * f);
          net[2 * i] = was[2 * i] + dx * g;
          net[2 * i + 1] = was[2 * i + 1] + dy * g;
        }
      }
      q = new float[] {net[0], net[1], net[6], net[7], net[30], net[31], net[24], net[25]};
      s.invalidate();
      return;
    }
    q = was.clone();
    if (held < 0) {
      if (sticky) {
        // It holds on to the middle and the borders of the sheet.
        float[] b = bounds(q);
        float near = s.dp(9) / s.zoom;
        dx += stick(new float[] {b[0] + dx, (b[0] + b[2]) / 2 + dx, b[2] + dx}, new float[] {0, d.w / 2f, d.w}, near);
        dy += stick(new float[] {b[1] + dy, (b[1] + b[3]) / 2 + dy, b[3] + dy}, new float[] {0, d.h / 2f, d.h}, near);
      }
      for (int i = 0; i < 4; i++) {
        q[2 * i] += dx;
        q[2 * i + 1] += dy;
      }
    } else if (held == 8) {
      double t = Math.atan2(y - cy(), x - cx()) - turnFrom;
      float deg = (float) Math.toDegrees(t), now = (float) Math.toDegrees(Math.atan2(q[3] - q[1], q[2] - q[0]));
      if (sticky) {
        float whole = Math.round((now + deg) / 15) * 15;
        if (Math.abs(now + deg - whole) < 3) deg = whole - now;
      }
      Matrix m = new Matrix();
      m.setRotate(deg, cx(), cy());
      m.mapPoints(q);
    } else if (way == LEAN) {
      if (held < 4) {
        q[2 * held] += dx;
        q[2 * held + 1] += dy;
      } else for (int i : new int[] {held - 4, (held - 3) % 4}) {
        q[2 * i] += dx;
        q[2 * i + 1] += dy;
      }
    } else stretch(dx, dy);
    s.invalidate();
  }

  /** A corner or a side is pulled, and the opposite one stays. */
  private void stretch(float dx, float dy) {
    float ux = (q[2] - q[0]) / 2, uy = (q[3] - q[1]) / 2, vx = (q[6] - q[0]) / 2, vy = (q[7] - q[1]) / 2, x = cx(), y = cy();
    int su = 0, sv = 0;
    if (held < 4) {
      su = held == 1 || held == 2 ? 1 : -1;
      sv = held >= 2 ? 1 : -1;
    } else if (held % 2 == 0) sv = held == 6 ? 1 : -1;
    else su = held == 5 ? 1 : -1;
    // The pull, in the sides of the piece.
    float det = ux * vy - uy * vx;
    if (Math.abs(det) < 1e-3f) return;
    float pu = (dx * vy - dy * vx) / det, pv = (ux * dy - uy * dx) / det;
    float fu = su == 0 ? 1 : 1 + su * pu / 2, fv = sv == 0 ? 1 : 1 + sv * pv / 2;
    if (way == EVEN) {
      float lu = (float) Math.hypot(ux, uy), lv = (float) Math.hypot(vx, vy), f;
      if (su != 0 && sv != 0) {
        // Along the diagonal.
        float gx = ux * su + vx * sv, gy = uy * su + vy * sv;
        f = 1 + (dx * gx + dy * gy) / (2 * (gx * gx + gy * gy));
      } else f = su != 0 ? fu : fv;
      fu = fv = f;
      if (lu * Math.abs(f) < 2 || lv * Math.abs(f) < 2) return;
    }
    if (Math.abs(fu) < .01f || Math.abs(fv) < .01f) return;
    float mx = x + (su == 0 ? 0 : su * ux * (fu - 1)) + (sv == 0 ? 0 : sv * vx * (fv - 1)), my = y + (su == 0 ? 0 : su * uy * (fu - 1)) + (sv == 0 ? 0 : sv * vy * (fv - 1));
    ux *= fu;
    uy *= fu;
    vx *= fv;
    vy *= fv;
    q = new float[] {mx - ux - vx, my - uy - vy, mx + ux - vx, my + uy - vy, mx + ux + vx, my + uy + vy, mx - ux + vx, my - uy + vy};
  }

  private static float[] bounds(float[] q) {
    float[] b = {1e9f, 1e9f, -1e9f, -1e9f};
    for (int i = 0; i < q.length; i += 2) {
      b[0] = Math.min(b[0], q[i]);
      b[1] = Math.min(b[1], q[i + 1]);
      b[2] = Math.max(b[2], q[i]);
      b[3] = Math.max(b[3], q[i + 1]);
    }
    return b;
  }

  private static float stick(float[] mine, float[] to, float near) {
    float best = near, by = 0;
    for (float m : mine) for (float t : to) if (Math.abs(t - m) < best) {
      best = Math.abs(t - m);
      by = t - m;
    }
    return by;
  }

  public void up(float x, float y) {
    if (was != null) move(x, y);
    was = null;
    held = -1;
  }

  public void cancel() {
    if (was != null) {
      if (way == BEND) net = was;
      else q = was;
    }
    was = null;
    held = -1;
    s.invalidate();
  }

  public void draw(Canvas c) {
    if (done) return;
    float[] v = points(NET);
    s.to.mapPoints(v);
    p.setAlpha(l.on ? l.opacity : 255);
    c.save();
    // Only over the sheet.
    Path sheet = new Path();
    sheet.addRect(0, 0, d.w, d.h, Path.Direction.CW);
    sheet.transform(s.to);
    if (Math.abs(s.turn % 90) < .01f) {
      RectF r = new RectF();
      sheet.computeBounds(r, true);
      c.clipRect(r);
    }
    c.drawBitmapMesh(pic, NET, NET, v, 0, null, 0, p);
    p.setAlpha(255);
    if (above != null) {
      Matrix m = new Matrix();
      m.setScale(d.w / (float) above.getWidth(), d.h / (float) above.getHeight());
      m.postConcat(s.to);
      c.drawBitmap(above, m, p);
    }
    c.restore();
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(s.dp(1.6f));
    float[] b = q.clone();
    s.to.mapPoints(b);
    if (way == BEND) {
      p.setColor(0x99ffa06a);
      int n = NET + 1;
      for (int i = 0; i < 4; i++) {
        int at = Math.round(i * NET / 3f);
        for (int j = 0; j < NET; j++) {
          c.drawLine(v[(at * n + j) * 2], v[(at * n + j) * 2 + 1], v[(at * n + j + 1) * 2], v[(at * n + j + 1) * 2 + 1], p);
          c.drawLine(v[(j * n + at) * 2], v[(j * n + at) * 2 + 1], v[((j + 1) * n + at) * 2], v[((j + 1) * n + at) * 2 + 1], p);
        }
      }
    } else {
      p.setColor(0xffffa06a);
      for (int i = 0; i < 4; i++) c.drawLine(b[2 * i], b[2 * i + 1], b[(2 * i + 2) % 8], b[(2 * i + 3) % 8], p);
    }
    float[] g = knobs().clone();
    s.to.mapPoints(g);
    if (way != BEND) c.drawLine(g[8], g[9], g[16], g[17], p);
    p.setStyle(Paint.Style.FILL);
    for (int i = 0; i < g.length / 2; i++) {
      boolean turn = way != BEND && i == 8, side = way != BEND && i >= 4 && i < 8;
      float r = s.dp(turn ? 9 : side ? 6.5f : 8.5f);
      p.setColor(0x55000000);
      c.drawCircle(g[2 * i], g[2 * i + 1] + s.dp(1), r + s.dp(1), p);
      p.setColor(0xffffffff);
      c.drawCircle(g[2 * i], g[2 * i + 1], r, p);
      p.setColor(turn ? 0xff58c98a : 0xffff8a4c);
      c.drawCircle(g[2 * i], g[2 * i + 1], r - s.dp(2.4f), p);
    }
  }

  // ---- The end ---------------------------------------------------------------------------------------------------

  /** Everything back where it was. */
  private void undo() {
    int id = Engine.patchEnd(d.doc);
    if (id != 0) {
      Engine.patchSwap(d.doc, id, box);
      Engine.patchFree(d.doc, id);
    }
    free();
  }

  private void free() {
    if (piece != 0) Engine.pieceFree(piece);
    piece = 0;
    pic = above = null;
  }

  private void end(boolean commit) {
    if (done) return;
    done = true;
    if (bar != null) a.over.removeView(bar);
    if (s.mode == this) a.mode(null);
    boolean same = net == null && java.util.Arrays.equals(q, first), masked = l.target() == l.mask;
    if (!commit || same) {
      undo();
      s.all();
      return;
    }
    d.begin();
    try {
      int[] b = new int[4];
      if (net != null) Engine.landMesh(d.doc, l.target(), piece, w, h, 28, 28, points(28), pixels, b);
      else {
        // Moved only: whole points, so that nothing is lost.
        boolean slid = Math.abs(q[2] - q[0] - w) < .01f && Math.abs(q[3] - q[1]) < .01f && Math.abs(q[7] - q[1] - h) < .01f && Math.abs(q[6] - q[0]) < .01f && Math.abs(q[4] - q[2]) < .01f && Math.abs(q[5] - q[7]) < .01f;
        if (slid) {
          float x = Math.round(q[0]), y = Math.round(q[1]);
          q = new float[] {x, y, x + w, y, x + w, y + h, x, y + h};
        }
        Matrix m = matrix(), i = new Matrix();
        float[] v = new float[9];
        if (m.invert(i)) {
          i.getValues(v);
          Engine.land(d.doc, l.target(), piece, w, h, v, pixels || slid, b);
        }
        if (l.mask != 0 && !masked && !Engine.chosen(d.doc)) along(m, slid);
      }
      if (masked || l.mask == 0 || net != null || Engine.chosen(d.doc)) d.patched(l, masked);
    } catch (OutOfMemoryError e) {
      k.toast(T.s("Not enough memory to finish."));
    }
    d.end();
    free();
    if (Engine.chosen(d.doc)) Engine.selNone(d.doc);
    s.all();
    a.did();
  }

  /** The mask of the layer goes the same way. */
  private void along(Matrix m, boolean slid) {
    d.patched(l, false);
    int[] b = new int[4];
    long mask = Engine.lift(d.doc, l.mask, true, b);
    if (mask == 0) {
      Engine.patchFree(d.doc, Engine.patchEnd(d.doc));
      return;
    }
    Matrix g = new Matrix(), i = new Matrix();
    g.setTranslate(b[0] - box[0], b[1] - box[1]);
    g.postConcat(m); // From the piece of the mask to the drawing.
    float[] v = new float[9];
    if (g.invert(i)) {
      i.getValues(v);
      Engine.land(d.doc, l.mask, mask, b[2] - b[0], b[3] - b[1], v, pixels || slid, new int[4]);
    }
    Engine.pieceFree(mask);
    d.patched(l, true);
  }

  public void close() {
    end(true);
  }
}
