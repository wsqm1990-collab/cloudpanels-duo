package os.cloudpanels.brisa;

import android.graphics.*;
import java.util.*;
import os.cloudpanels.cloude.T;

/** What a stroke wanted to be: a line, an arc, an ellipse, or a figure with corners. */
final class Form {
  static final int LINE = 0, ARC = 1, ELLIPSE = 2, CORNERS = 3;
  int kind;
  /** The corners; or, in an ellipse, nothing: it is in cx, cy, rx, ry, a. */
  final List<float[]> at = new ArrayList<>();
  float cx, cy, rx, ry, a;
  boolean closed, exact;
  private Form base;
  private int held = -1;

  String name() {
    if (kind == LINE) return T.s("Line");
    if (kind == ARC) return T.s("Arc");
    if (kind == ELLIPSE) return Math.abs(rx - ry) < Math.max(rx, ry) * .015f ? T.s("Circle") : T.s("Ellipse");
    if (!closed) return T.s("Lines");
    int n = at.size();
    return n == 3 ? T.s("Triangle") : n == 4 ? (exact ? T.s("Square") : straight() ? T.s("Rectangle") : T.s("Quadrilateral")) : T.s("Shape");
  }

  private Form twin() {
    Form f = new Form();
    f.kind = kind;
    for (float[] p : at) f.at.add(p.clone());
    f.cx = cx;
    f.cy = cy;
    f.rx = rx;
    f.ry = ry;
    f.a = a;
    f.closed = closed;
    f.exact = exact;
    return f;
  }

  private static float len(float[] p, float[] q) {
    return (float) Math.hypot(p[0] - q[0], p[1] - q[1]);
  }

  private static float off(float[] p, float[] a, float[] b) {
    float l = len(a, b);
    return l < .001f ? len(p, a) : Math.abs((b[0] - a[0]) * (a[1] - p[1]) - (a[0] - p[0]) * (b[1] - a[1])) / l;
  }

  /** The points that matter: what is left out is never farther than e. */
  private static void few(List<float[]> p, int i, int j, float e, List<float[]> out) {
    int k = -1;
    float most = e;
    for (int n = i + 1; n < j; n++) {
      float o = off(p.get(n), p.get(i), p.get(j));
      if (o > most) {
        most = o;
        k = n;
      }
    }
    if (k < 0) {
      out.add(p.get(j));
      return;
    }
    few(p, i, k, e, out);
    few(p, k, j, e, out);
  }

  /** near: how far the ends may be apart for it to be closed. Null: it is only a stroke. */
  static Form of(List<float[]> raw, float near) {
    List<float[]> p = new ArrayList<>();
    for (float[] q : raw) if (p.isEmpty() || len(p.get(p.size() - 1), q) > near * .12f) p.add(q);
    if (p.size() < 3) return null;
    float all = 0, x0 = 1e9f, y0 = 1e9f, x1 = -1e9f, y1 = -1e9f;
    for (int i = 0; i < p.size(); i++) {
      if (i > 0) all += len(p.get(i - 1), p.get(i));
      x0 = Math.min(x0, p.get(i)[0]);
      y0 = Math.min(y0, p.get(i)[1]);
      x1 = Math.max(x1, p.get(i)[0]);
      y1 = Math.max(y1, p.get(i)[1]);
    }
    float size = (float) Math.hypot(x1 - x0, y1 - y0);
    if (size < near * 1.4f) return null;
    float[] s = p.get(0), e = p.get(p.size() - 1);
    float ends = len(s, e), worst = 0;
    for (float[] q : p) worst = Math.max(worst, off(q, s, e));
    Form f = new Form();
    if (ends > size * .7f && worst < Math.max(near * .35f, ends * .055f) && all < ends * 1.25f) {
      f.kind = LINE;
      f.at.add(s.clone());
      f.at.add(e.clone());
      return f;
    }
    f.closed = ends < Math.max(near * 1.6f, all * .16f);
    if (f.closed) {
      // How well an ellipse explains it.
      float round = f.ellipse(p);
      List<float[]> c = corners(p, size, true);
      if (round < .075f && !(c.size() == 4 && round > .045f)) {
        f.kind = ELLIPSE;
        return f;
      }
      if (c.size() >= 3 && c.size() <= 12) {
        f.kind = CORNERS;
        f.at.addAll(c);
        f.square();
        return f;
      }
      if (round < .16f) {
        f.kind = ELLIPSE;
        return f;
      }
      return null;
    }
    List<float[]> c = corners(p, size, false);
    if (c.size() == 2 || arc(p, s, e) < .05f) {
      // One bend, always to the same side.
      f.kind = ARC;
      f.at.add(s.clone());
      f.at.add(middle(p, all).clone());
      f.at.add(e.clone());
      return f;
    }
    if (c.size() > 12) return null;
    f.kind = CORNERS;
    f.at.addAll(c);
    return f;
  }

  private static float[] middle(List<float[]> p, float all) {
    float sum = 0;
    for (int i = 1; i < p.size(); i++) {
      sum += len(p.get(i - 1), p.get(i));
      if (sum >= all / 2) return p.get(i);
    }
    return p.get(p.size() / 2);
  }

  /** How far it is from the circle by its ends and its middle, in parts of its length. */
  private static float arc(List<float[]> p, float[] s, float[] e) {
    float all = 0;
    for (int i = 1; i < p.size(); i++) all += len(p.get(i - 1), p.get(i));
    float[] c = circle(s, middle(p, all), e);
    if (c == null) return 1;
    float w = 0;
    for (float[] q : p) w = Math.max(w, Math.abs((float) Math.hypot(q[0] - c[0], q[1] - c[1]) - c[2]));
    return w / all;
  }

  /** The circle by three points: its middle and its radius. */
  private static float[] circle(float[] a, float[] b, float[] c) {
    double d = 2 * (a[0] * (b[1] - c[1]) + b[0] * (c[1] - a[1]) + c[0] * (a[1] - b[1]));
    if (Math.abs(d) < 1e-3) return null;
    double p = a[0] * a[0] + a[1] * a[1], q = b[0] * b[0] + b[1] * b[1], r = c[0] * c[0] + c[1] * c[1];
    double x = (p * (b[1] - c[1]) + q * (c[1] - a[1]) + r * (a[1] - b[1])) / d, y = (p * (c[0] - b[0]) + q * (a[0] - c[0]) + r * (b[0] - a[0])) / d;
    return new float[] {(float) x, (float) y, (float) Math.hypot(a[0] - x, a[1] - y)};
  }

  private static List<float[]> corners(List<float[]> p, float size, boolean closed) {
    List<float[]> out = new ArrayList<>();
    float e = size * .055f;
    if (!closed) {
      out.add(p.get(0));
      few(p, 0, p.size() - 1, e, out);
      return copy(out);
    }
    // From the point farthest from the start, so that the start is not taken for a corner.
    int far = 0;
    for (int i = 0; i < p.size(); i++) if (len(p.get(i), p.get(0)) > len(p.get(far), p.get(0))) far = i;
    List<float[]> q = new ArrayList<>(p.subList(far, p.size()));
    q.addAll(p.subList(0, far + 1));
    out.add(q.get(0));
    few(q, 0, q.size() - 1, e, out);
    out.remove(out.size() - 1);
    // A corner nearly flat is not one.
    for (boolean again = true; again && out.size() > 3; ) {
      again = false;
      for (int i = 0; i < out.size(); i++) {
        float[] a = out.get((i + out.size() - 1) % out.size()), b = out.get(i), c = out.get((i + 1) % out.size());
        double t = Math.abs(Math.atan2(b[1] - a[1], b[0] - a[0]) - Math.atan2(c[1] - b[1], c[0] - b[0]));
        t = Math.min(t, 2 * Math.PI - t);
        if (t < .42 || len(a, b) < size * .09f) {
          out.remove(i);
          again = true;
          break;
        }
      }
    }
    return copy(out);
  }

  private static List<float[]> copy(List<float[]> l) {
    List<float[]> o = new ArrayList<>();
    for (float[] p : l) o.add(p.clone());
    return o;
  }

  /** Finds the ellipse of these points; how badly it fits, in parts of its size. */
  private float ellipse(List<float[]> p) {
    // Evenly along the way, so that slow parts do not weigh more.
    double sx = 0, sy = 0, xx = 0, yy = 0, xy = 0, w = 0;
    for (int i = 0; i < p.size(); i++) {
      float[] a = p.get(i), b = p.get((i + 1) % p.size());
      double l = len(a, b), x = (a[0] + b[0]) / 2, y = (a[1] + b[1]) / 2;
      sx += x * l;
      sy += y * l;
      xx += x * x * l;
      yy += y * y * l;
      xy += x * y * l;
      w += l;
    }
    double mx = sx / w, my = sy / w;
    xx = xx / w - mx * mx;
    yy = yy / w - my * my;
    xy = xy / w - mx * my;
    double t = .5 * Math.atan2(2 * xy, xx - yy), c = Math.cos(t), s = Math.sin(t);
    cx = (float) mx;
    cy = (float) my;
    a = (float) t;
    float u0 = 1e9f, u1 = -1e9f, v0 = 1e9f, v1 = -1e9f;
    for (float[] q : p) {
      float u = (float) ((q[0] - mx) * c + (q[1] - my) * s), v = (float) (-(q[0] - mx) * s + (q[1] - my) * c);
      u0 = Math.min(u0, u);
      u1 = Math.max(u1, u);
      v0 = Math.min(v0, v);
      v1 = Math.max(v1, v);
    }
    float du = (u0 + u1) / 2, dv = (v0 + v1) / 2;
    cx += (float) (du * c - dv * s);
    cy += (float) (du * s + dv * c);
    rx = Math.max(1, (u1 - u0) / 2);
    ry = Math.max(1, (v1 - v0) / 2);
    float off = 0;
    for (float[] q : p) {
      float u = (float) ((q[0] - cx) * c + (q[1] - cy) * s) / rx, v = (float) (-(q[0] - cx) * s + (q[1] - cy) * c) / ry;
      off += Math.abs((float) Math.hypot(u, v) - 1);
    }
    return off / p.size();
  }

  private boolean straight() {
    if (at.size() != 4) return false;
    for (int i = 0; i < 4; i++) {
      float[] a = at.get(i), b = at.get((i + 1) % 4), c = at.get((i + 2) % 4);
      float d = (b[0] - a[0]) * (c[0] - b[0]) + (b[1] - a[1]) * (c[1] - b[1]);
      if (Math.abs(d) > .03f * len(a, b) * len(b, c)) return false;
    }
    return true;
  }

  /** Four corners nearly straight become a rectangle. */
  private void square() {
    if (at.size() != 4) return;
    for (int i = 0; i < 4; i++) {
      float[] a = at.get(i), b = at.get((i + 1) % 4), c = at.get((i + 2) % 4);
      float d = ((b[0] - a[0]) * (c[0] - b[0]) + (b[1] - a[1]) * (c[1] - b[1])) / Math.max(1, len(a, b) * len(b, c));
      if (Math.abs(d) > .3f) return;
    }
    rectangle(false);
  }

  private void rectangle(boolean even) {
    float[] a = at.get(0), b = at.get(1), c = at.get(2), d = at.get(3);
    double t = Math.atan2(b[1] - a[1] + c[1] - d[1], b[0] - a[0] + c[0] - d[0]);
    // Standing straight, when it nearly does.
    double q = Math.round(t / (Math.PI / 2)) * Math.PI / 2;
    if (Math.abs(t - q) < .14) t = q;
    float mx = (a[0] + b[0] + c[0] + d[0]) / 4, my = (a[1] + b[1] + c[1] + d[1]) / 4;
    float w = (len(a, b) + len(c, d)) / 4, h = (len(b, c) + len(d, a)) / 4;
    if (even) w = h = (w + h) / 2;
    float x = (float) Math.cos(t), y = (float) Math.sin(t);
    // The side from b to c may turn either way.
    float side = Math.signum((b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]));
    float[][] k = {{-w, -h}, {w, -h}, {w, h}, {-w, h}};
    for (int i = 0; i < 4; i++) {
      float u = k[i][0], v = k[i][1] * side;
      at.set(i, new float[] {mx + u * x - v * y, my + u * y + v * x});
    }
  }

  /** A circle, a square, all sides the same, or a line at a round angle. */
  void perfect() {
    exact = true;
    if (kind == ELLIPSE) {
      rx = ry = (rx + ry) / 2;
      a = 0;
    } else if (kind == LINE) {
      float[] p = at.get(0), q = at.get(1);
      double l = len(p, q), t = Math.round(Math.atan2(q[1] - p[1], q[0] - p[0]) / (Math.PI / 12)) * Math.PI / 12;
      at.set(1, new float[] {p[0] + (float) (l * Math.cos(t)), p[1] + (float) (l * Math.sin(t))});
    } else if (kind == CORNERS && closed) {
      int n = at.size();
      if (n == 4) rectangle(true);
      else {
        float x = 0, y = 0, r = 0;
        for (float[] p : at) {
          x += p[0] / n;
          y += p[1] / n;
        }
        for (float[] p : at) r += (float) Math.hypot(p[0] - x, p[1] - y) / n;
        double t = Math.atan2(at.get(0)[1] - y, at.get(0)[0] - x), way = Math.signum((at.get(1)[0] - x) * (at.get(0)[1] - y) - (at.get(1)[1] - y) * (at.get(0)[0] - x)) * -1;
        t = Math.round(t / (Math.PI / 12)) * Math.PI / 12;
        for (int i = 0; i < n; i++) at.set(i, new float[] {x + (float) (r * Math.cos(t + way * 2 * Math.PI * i / n)), y + (float) (r * Math.sin(t + way * 2 * Math.PI * i / n))});
      }
    }
    base = null;
  }

  private float[] center() {
    if (kind == ELLIPSE) return new float[] {cx, cy};
    float x = 0, y = 0;
    for (float[] p : at) {
      x += p[0] / at.size();
      y += p[1] / at.size();
    }
    return new float[] {x, y};
  }

  /** The finger that is still down makes it larger and turns it. */
  void follow(float x0, float y0, float x, float y, boolean even) {
    if (base == null) base = twin();
    if (kind == LINE) {
      float[] p = at.get(0), q = base.at.get(1);
      float ex = q[0] + x - x0, ey = q[1] + y - y0;
      if (even) {
        double l = Math.hypot(ex - p[0], ey - p[1]), t = Math.round(Math.atan2(ey - p[1], ex - p[0]) / (Math.PI / 12)) * Math.PI / 12;
        ex = p[0] + (float) (l * Math.cos(t));
        ey = p[1] + (float) (l * Math.sin(t));
      }
      at.set(1, new float[] {ex, ey});
      return;
    }
    float[] c = base.center();
    double r0 = Math.max(1, Math.hypot(x0 - c[0], y0 - c[1])), r = Math.hypot(x - c[0], y - c[1]);
    double k = Math.max(.05, r / r0), t = Math.atan2(y - c[1], x - c[0]) - Math.atan2(y0 - c[1], x0 - c[0]);
    if (even) t = Math.round(t / (Math.PI / 12)) * Math.PI / 12;
    float co = (float) (Math.cos(t) * k), si = (float) (Math.sin(t) * k);
    if (kind == ELLIPSE) {
      rx = (float) (base.rx * k);
      ry = (float) (base.ry * k);
      a = (float) (base.a + t);
      return;
    }
    for (int i = 0; i < at.size(); i++) {
      float dx = base.at.get(i)[0] - c[0], dy = base.at.get(i)[1] - c[1];
      at.set(i, new float[] {c[0] + dx * co - dy * si, c[1] + dx * si + dy * co});
    }
  }

  // ---- Putting it right afterwards ----------------------------------------------------------------

  /** What can be held: the corners, or the ends of the two axes. */
  private List<float[]> knobs() {
    if (kind != ELLIPSE) return at;
    List<float[]> k = new ArrayList<>();
    float c = (float) Math.cos(a), s = (float) Math.sin(a);
    k.add(new float[] {cx + rx * c, cy + rx * s});
    k.add(new float[] {cx - ry * s, cy + ry * c});
    k.add(new float[] {cx - rx * c, cy - rx * s});
    k.add(new float[] {cx + ry * s, cy - ry * c});
    return k;
  }

  private float heldX, heldY;

  boolean grab(float x, float y, float near) {
    List<float[]> k = knobs();
    held = -1;
    float best = near;
    for (int i = 0; i < k.size(); i++) {
      float d = (float) Math.hypot(k.get(i)[0] - x, k.get(i)[1] - y);
      if (d < best) {
        best = d;
        held = i;
      }
    }
    if (held < 0) {
      float[] c = center();
      if (Math.hypot(c[0] - x, c[1] - y) < near * 1.3f) held = 99;
    }
    heldX = x;
    heldY = y;
    return held >= 0;
  }

  void drag(float x, float y) {
    float dx = x - heldX, dy = y - heldY;
    if (held == 99) {
      cx += dx;
      cy += dy;
      for (float[] p : at) {
        p[0] += dx;
        p[1] += dy;
      }
    } else if (kind == ELLIPSE) {
      float r = Math.max(1, (float) Math.hypot(x - cx, y - cy));
      double t = Math.atan2(y - cy, x - cx) - held * Math.PI / 2;
      a = (float) t;
      if (exact) rx = ry = r;
      else if (held % 2 == 0) rx = r;
      else ry = r;
    } else if (held >= 0 && held < at.size()) {
      float[] p = at.get(held);
      p[0] += dx;
      p[1] += dy;
      exact = false;
    }
    heldX = x;
    heldY = y;
  }

  void drop() {
    held = -1;
  }

  void draw(Slate s, Canvas c, Paint p) {
    List<float[]> k = new ArrayList<>(knobs());
    k.add(center());
    float[] q = new float[2];
    for (int i = 0; i < k.size(); i++) {
      q[0] = k.get(i)[0];
      q[1] = k.get(i)[1];
      s.to.mapPoints(q);
      boolean mid = i == k.size() - 1;
      p.setStyle(Paint.Style.FILL);
      p.setColor(0x55000000);
      c.drawCircle(q[0], q[1] + s.dp(1), s.dp(mid ? 8 : 11), p);
      p.setColor(mid ? 0xffff9f62 : 0xffffffff);
      c.drawCircle(q[0], q[1], s.dp(mid ? 7 : 10), p);
      p.setColor(mid ? 0xffffffff : 0xff3a86ff);
      c.drawCircle(q[0], q[1], s.dp(mid ? 3 : 7), p);
    }
  }

  // ---- As points ------------------------------------------------------------------------------------------

  private final List<Float> out = new ArrayList<>();

  private void put(float x, float y) {
    out.add(x);
    out.add(y);
    out.add(1f);
    out.add(out.size() * 2f);
  }

  /** x, y, pressure and time, one after the other. */
  float[] path(float step) {
    out.clear();
    if (kind == ELLIPSE) {
      int n = Math.max(24, Math.min(720, (int) (Math.PI * (rx + ry) / Math.max(2, step * 3))));
      float c = (float) Math.cos(a), s = (float) Math.sin(a);
      for (int i = 0; i <= n; i++) {
        double t = 2 * Math.PI * i / n;
        float u = (float) (rx * Math.cos(t)), v = (float) (ry * Math.sin(t));
        put(cx + u * c - v * s, cy + u * s + v * c);
      }
    } else if (kind == ARC) {
      float[] p = at.get(0), m = at.get(1), e = at.get(2), o = circle(p, m, e);
      if (o == null || o[2] > 40 * len(p, e)) {
        put(p[0], p[1]);
        put(m[0], m[1]);
        put(e[0], e[1]);
      } else {
        double t0 = Math.atan2(p[1] - o[1], p[0] - o[0]), t1 = Math.atan2(m[1] - o[1], m[0] - o[0]), t2 = Math.atan2(e[1] - o[1], e[0] - o[0]);
        while (t1 < t0) t1 += 2 * Math.PI;
        while (t2 < t0) t2 += 2 * Math.PI;
        if (t1 > t2) t2 -= 2 * Math.PI; // The other way around.
        int n = Math.max(12, Math.min(720, (int) (Math.abs(t2 - t0) * o[2] / Math.max(2, step * 3))));
        for (int i = 0; i <= n; i++) {
          double t = t0 + (t2 - t0) * i / n;
          put(o[0] + (float) (o[2] * Math.cos(t)), o[1] + (float) (o[2] * Math.sin(t)));
        }
      }
    } else {
      for (float[] p : at) put(p[0], p[1]);
      if (closed) put(at.get(0)[0], at.get(0)[1]);
    }
    float[] v = new float[out.size()];
    for (int i = 0; i < v.length; i++) v[i] = out.get(i);
    return v;
  }
}
