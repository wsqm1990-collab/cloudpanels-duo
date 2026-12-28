package os.cloudpanels.brisa;

import android.graphics.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/** Lines that help: a net, one for buildings seen from a corner, points of flight, and mirrors. */
final class Guide {
  static final int NONE = 0, GRID = 1, ISO = 2, FLIGHT = 3, MIRROR = 4;
  static final String[] KINDS = {T.s("Off"), T.s("Grid"), T.s("Isometric"), T.s("Perspective"), T.s("Symmetry")};
  static final String[] MIRRORS = {T.s("Vertical"), T.s("Horizontal"), T.s("Quadrant"), T.s("Radial")};
  private final Slate s;
  int kind, mirror = 1, slices = 6, step = 80, color = 0xff58c4dc, strength = 55;
  boolean assist, turned;
  /** Points of flight, or the middle of the mirrors, in parts of the sheet. */
  float[] at = {.5f, .5f};
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path path = new Path();

  // Which way the stroke goes, when the guide leads it.
  private float x0, y0, ux, uy;
  private boolean leading, chosen;

  Guide(Slate s) {
    this.s = s;
  }

  void read(JSONObject o) {
    JSONObject g = o.optJSONObject("guide");
    kind = NONE;
    if (g == null) return;
    kind = Math.max(0, Math.min(4, g.optInt("kind")));
    mirror = Math.max(1, Math.min(4, g.optInt("mirror", 1)));
    slices = Math.max(2, Math.min(24, g.optInt("slices", 6)));
    step = Math.max(8, Math.min(600, g.optInt("step", 80)));
    color = g.optInt("color", color);
    strength = Math.max(10, Math.min(100, g.optInt("strength", 55)));
    assist = g.optBoolean("assist");
    turned = g.optBoolean("turned");
    JSONArray a = g.optJSONArray("at");
    if (a == null || a.length() < 2) return;
    at = new float[Math.min(6, a.length() / 2 * 2)];
    for (int i = 0; i < at.length; i++) at[i] = (float) a.optDouble(i, .5);
  }

  void write(JSONObject o) {
    try {
      JSONArray a = new JSONArray();
      for (float x : at) a.put((double) x);
      o.put("guide", new JSONObject().put("kind", kind).put("mirror", mirror).put("slices", slices).put("step", step).put("color", color).put("strength", strength).put("assist", assist).put("turned", turned).put("at", a));
    } catch (JSONException never) {
      // Plain numbers.
    }
  }

  /** The engine repeats each touch on the other sides. */
  void mirror(Work d) {
    boolean on = kind == MIRROR && assist;
    Engine.mirror(d.doc, on ? mirror : 0, at[0] * d.w, at[1] * d.h, 0, slices, turned);
  }

  // ---- Leading the stroke -----------------------------------------------------------------------

  void first(float x, float y) {
    x0 = x;
    y0 = y;
    leading = assist && kind != NONE && kind != MIRROR;
    chosen = false;
  }

  boolean undecided() {
    return leading && !chosen;
  }

  /** The finger is gone before it was clear: it goes as it was. */
  void decide() {
    if (undecided()) leading = false;
  }

  /** Puts a point on the line that the stroke follows. */
  void snap(float[] q) {
    if (!leading) return;
    float dx = q[0] - x0, dy = q[1] - y0, far = (float) Math.hypot(dx, dy);
    if (!chosen) {
      if (far < s.dp(9) / s.zoom) return;
      float best = -1;
      float[] ways = ways();
      for (int i = 0; i < ways.length; i += 2) {
        float c = Math.abs(dx * ways[i] + dy * ways[i + 1]) / far;
        if (c <= best) continue;
        best = c;
        ux = ways[i];
        uy = ways[i + 1];
      }
      chosen = true;
    }
    float t = dx * ux + dy * uy;
    q[0] = x0 + ux * t;
    q[1] = y0 + uy * t;
  }

  /** The ways a stroke may go from where it started. */
  private float[] ways() {
    float c = (float) Math.cos(Math.PI / 6), i = .5f;
    if (kind == GRID) return new float[] {1, 0, 0, 1, .70711f, .70711f, .70711f, -.70711f};
    if (kind == ISO) return new float[] {c, i, c, -i, 0, 1};
    float[] w = new float[at.length + 4];
    int n = 0;
    for (int k = 0; k < at.length; k += 2) {
      float dx = at[k] * s.d.w - x0, dy = at[k + 1] * s.d.h - y0, f = Math.max(1, (float) Math.hypot(dx, dy));
      w[n++] = dx / f;
      w[n++] = dy / f;
    }
    if (at.length < 6) {
      w[n++] = 0;
      w[n++] = 1;
    }
    if (at.length < 4) {
      w[n++] = 1;
      w[n] = 0;
    }
    return w;
  }

  // ---- On the screen ---------------------------------------------------------------------------------

  private void line(Canvas c, float a, float b, float x, float y) {
    path.moveTo(a, b);
    path.lineTo(x, y);
  }

  void draw(Canvas c) {
    if (kind == NONE || s.d == null) return;
    int w = s.d.w, h = s.d.h;
    c.save();
    c.concat(s.to);
    c.clipRect(0, 0, w, h);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.2f / s.zoom);
    p.setColor(color & 0xffffff | strength * 255 / 100 << 24);
    path.rewind();
    float gap = Math.max(step, 5 / s.zoom);
    if (kind == GRID) {
      for (float x = w / 2f % gap; x < w; x += gap) line(c, x, 0, x, h);
      for (float y = h / 2f % gap; y < h; y += gap) line(c, 0, y, w, y);
    } else if (kind == ISO) {
      float k = (float) Math.tan(Math.PI / 6), dy = gap, dx = gap * (float) Math.cos(Math.PI / 6);
      for (float x = w / 2f % dx; x < w; x += dx) line(c, x, 0, x, h);
      for (float y = -w * k; y < h; y += dy) line(c, 0, y, w, y + w * k);
      for (float y = 0; y < h + w * k; y += dy) line(c, 0, y, w, y - w * k);
    } else if (kind == FLIGHT) {
      float far = w + h;
      for (int i = 0; i < at.length; i += 2) {
        float x = at[i] * w, y = at[i + 1] * h;
        for (int j = 0; j < 36; j++) {
          double q = Math.PI * 2 * j / 36;
          line(c, x, y, x + (float) Math.cos(q) * far * 3, y + (float) Math.sin(q) * far * 3);
        }
      }
      line(c, 0, at[1] * h, w, (at.length > 3 ? at[3] : at[1]) * h);
    } else {
      float x = at[0] * w, y = at[1] * h;
      if (mirror == 1 || mirror == 3) line(c, x, 0, x, h);
      if (mirror == 2 || mirror == 3) line(c, 0, y, w, y);
      if (mirror == 4) for (int j = 0; j < slices; j++) {
        double q = Math.PI * 2 * j / slices;
        line(c, x, y, x + (float) Math.cos(q) * (w + h), y + (float) Math.sin(q) * (w + h));
      }
      p.setStrokeWidth(2.2f / s.zoom);
    }
    c.drawPath(path, p);
    c.restore();
  }
}
