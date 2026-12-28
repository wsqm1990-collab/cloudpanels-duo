package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** Setting the guides: which one, how wide, and where its points are. */
final class Rule implements Slate.Mode {
  private static final int[] COLORS = {0xff58c4dc, 0xffff7a59, 0xff7bd88f, 0xffb58cff, 0xff14181f, 0xffffffff};
  private final Atelier a;
  private final Kit k;
  private final Slate s;
  private final Guide g;
  private LinearLayout bar;
  private int held = -1;
  private boolean done;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

  Rule(Atelier a) {
    this.a = a;
    k = a.k;
    s = a.slate;
    g = s.guide;
  }

  void start() {
    if (g.kind == Guide.NONE) {
      g.kind = Guide.GRID;
      g.assist = true;
    }
    a.mode(this);
    build();
  }

  private void build() {
    if (bar != null) a.over.removeView(bar);
    bar = k.pad(k.col(), 12, 9, 12, 10);
    bar.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    bar.setClickable(true);
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(k.tabs(Guide.KINDS, null, g.kind, n -> {
      if (n == Guide.MIRROR && g.kind != Guide.MIRROR) {
        g.at = new float[] {.5f, .5f};
        g.assist = true;
      }
      if (n == Guide.FLIGHT && g.kind != Guide.FLIGHT) g.at = new float[] {.5f, .4f};
      g.kind = n;
      build();
      s.invalidate();
    }));
    k.put(bar, h);
    if (g.kind == Guide.GRID || g.kind == Guide.ISO) dial(T.s("Spacing"), 8, 400, g.step, n -> g.step = n);
    if (g.kind == Guide.MIRROR) {
      k.gap(bar, 8);
      HorizontalScrollView q = new HorizontalScrollView(a);
      q.setHorizontalScrollBarEnabled(false);
      q.addView(k.tabs(Guide.MIRRORS, null, g.mirror - 1, n -> {
        g.mirror = n + 1;
        build();
        s.invalidate();
      }));
      k.put(bar, q);
      if (g.mirror == 4) dial(T.s("Parts"), 2, 16, g.slices, n -> g.slices = n);
      k.setting(bar, null, T.s("Rotate instead of mirroring"), null, k.flip(T.s("Rotate instead of mirroring"), g.turned, yes -> g.turned = yes));
    }
    if (g.kind == Guide.FLIGHT) {
      k.gap(bar, 7);
      k.put(bar, k.text(T.s("Touch the canvas to place a vanishing point, up to three. Drag to move them."), 12.5f, Ink.MUTED));
      if (g.at.length > 2) {
        k.gap(bar, 4);
        k.put(bar, k.button(T.s("Remove the last point"), "close", Kit.GHOST, () -> {
          g.at = java.util.Arrays.copyOf(g.at, g.at.length - 2);
          build();
          s.invalidate();
        }));
      }
    }
    if (g.kind != Guide.NONE) {
      dial(T.s("Line strength"), 10, 100, g.strength, n -> g.strength = n);
      LinearLayout r = k.row();
      for (int c : COLORS) {
        View v = new View(a);
        v.setBackground(Ink.box(k.density, c, 15, g.color == c ? 0xffffffff : 0x44ffffff));
        v.setContentDescription(T.s("Guide color"));
        LinearLayout box = k.pad(k.row(), 6, 6);
        box.setGravity(Gravity.CENTER);
        if (g.color == c) box.setBackground(Ink.box(k.density, 0x22ffa06a, 12, 0x99ffa06a));
        k.add(box, v, 30, 30);
        k.act(box, () -> {
          g.color = c;
          build();
          s.invalidate();
        });
        k.add(r, box, 0, 44, 1);
      }
      k.gap(bar, 4);
      k.put(bar, r);
      k.setting(bar, null, g.kind == Guide.MIRROR ? T.s("Repeat the stroke") : T.s("Guide the stroke"), g.kind == Guide.MIRROR ? T.s("What you do on one side shows up on the other.") : T.s("The stroke follows the lines of the guide."), k.flip(T.s("Assistant"), g.assist, yes -> g.assist = yes));
    }
    k.gap(bar, 8);
    k.put(bar, k.button(T.s("Done"), Kit.MAIN, a::quiet));
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(k.dp(560), a.over.getWidth() - k.dp(16)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(10);
    a.over.addView(bar, lp);
  }

  private interface Num {
    void is(int n);
  }

  private void dial(String name, int least, int most, int now, Num x) {
    LinearLayout r = k.row();
    k.add(r, k.one(k.text(name, 13, Ink.TEXT)), 112, -2);
    TextView v = k.text("" + now, 13, Ink.MUTED);
    v.setGravity(Gravity.RIGHT);
    k.add(r, k.slider(name, least, most, now, (n, up) -> {
      v.setText("" + n);
      x.is(n);
      s.invalidate();
    }), 0, 40, 1);
    k.add(r, v, 40, -2);
    k.gap(bar, 4);
    k.put(bar, r);
  }

  public void down(float x, float y) {
    held = -1;
    if (g.kind != Guide.FLIGHT && g.kind != Guide.MIRROR) return;
    float best = s.dp(34) / s.zoom;
    for (int i = 0; i < g.at.length; i += 2) {
      float f = (float) Math.hypot(g.at[i] * a.d.w - x, g.at[i + 1] * a.d.h - y);
      if (f < best) {
        best = f;
        held = i;
      }
    }
    if (held < 0 && g.kind == Guide.FLIGHT && g.at.length < 6) {
      g.at = java.util.Arrays.copyOf(g.at, g.at.length + 2);
      held = g.at.length - 2;
      build();
    }
    move(x, y);
  }

  public void move(float x, float y) {
    if (held < 0) return;
    float u = x / a.d.w, v = y / a.d.h;
    if (Math.abs(u - .5f) * a.d.w * s.zoom < s.dp(8)) u = .5f;
    if (Math.abs(v - .5f) * a.d.h * s.zoom < s.dp(8)) v = .5f;
    if (g.kind == Guide.MIRROR) {
      u = Math.max(0, Math.min(1, u));
      v = Math.max(0, Math.min(1, v));
    }
    g.at[held] = Math.max(-3, Math.min(4, u));
    g.at[held + 1] = Math.max(-3, Math.min(4, v));
    s.invalidate();
  }

  public void up(float x, float y) {
    held = -1;
  }

  public void cancel() {
    held = -1;
  }

  public void draw(Canvas c) {
    if (g.kind != Guide.FLIGHT && g.kind != Guide.MIRROR) return;
    for (int i = 0; i < g.at.length; i += 2) {
      float[] q = {g.at[i] * a.d.w, g.at[i + 1] * a.d.h};
      s.to.mapPoints(q);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0x55000000);
      c.drawCircle(q[0], q[1] + s.dp(1), s.dp(12), p);
      p.setColor(0xffffffff);
      c.drawCircle(q[0], q[1], s.dp(11), p);
      p.setColor(g.color);
      c.drawCircle(q[0], q[1], s.dp(8), p);
    }
  }

  public void close() {
    if (done) return;
    done = true;
    if (bar != null) a.over.removeView(bar);
    if (s.mode == this) a.mode(null);
    a.d.version++; // The guides belong to the drawing.
    s.invalidate();
  }
}
