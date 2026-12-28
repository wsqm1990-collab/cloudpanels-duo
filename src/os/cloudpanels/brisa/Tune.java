package os.cloudpanels.brisa;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Everything that changes what is drawn already: colours, blurs, effects, pushing the ink, and copying from elsewhere. */
final class Tune {
  private static final Object[][] ALL = {
    {T.s("Color"), null, 0},
    {T.s("Hue, saturation and brightness"), "sun", Engine.HSB},
    {T.s("Color balance"), "filter", Engine.BALANCE},
    {T.s("Curves"), "curve", Engine.CURVES},
    {T.s("Gradient map"), "image", Engine.GRADIENT},
    {T.s("Recolor"), "bucket", Engine.RECOLOR},
    {T.s("Posterize"), "layers", Engine.POSTER},
    {T.s("Opacity"), "blur", Engine.OPAQUE},
    {T.s("Blur"), null, 0},
    {T.s("Gaussian blur"), "blur", Engine.GAUSS},
    {T.s("Motion blur"), "arrow", Engine.MOTION},
    {T.s("Zoom blur"), "auto", Engine.ZOOM},
    {T.s("Effects"), null, 0},
    {T.s("Sharpen"), "diag", Engine.SHARPEN},
    {T.s("Noise"), "grid", Engine.NOISE},
    {T.s("Bloom"), "star", Engine.BLOOM},
    {T.s("Glitch"), "film", Engine.GLITCH},
    {T.s("Halftone"), "grid", Engine.HALFTONE},
    {T.s("Chromatic aberration"), "invert", Engine.FRINGE},
    {T.s("Move the ink"), null, 0},
    {T.s("Liquify"), "liquid", Engine.LIQUIFY},
    {T.s("Clone"), "stamp", -1}
  };
  private final Atelier a;
  private final Kit k;

  Tune(Atelier a) {
    this.a = a;
    k = a.k;
  }

  void show(View from) {
    a.quiet();
    Panel w = new Panel(a, T.s("Adjustments"), from, 340);
    for (Object[] o : ALL) {
      if (o[1] == null) {
        w.title(w.body, (String) o[0]);
        continue;
      }
      int kind = (Integer) o[2];
      w.line((String) o[1], (String) o[0], null, () -> begin((String) o[0], kind));
    }
    w.show();
  }

  void begin(String name, int kind) {
    String no = a.forbidden();
    if (no != null) {
      k.toast(no);
      return;
    }
    if (kind == -1) new Clone().start();
    else if (kind == Engine.LIQUIFY) new Liquid(name).start();
    else new Adjust(name, kind).start();
  }

  // ---- What they have in common ---------------------------------------------------------------------------

  private abstract class Under implements Slate.Mode {
    final String name;
    final Work d = a.d;
    final Slate s = a.slate;
    final Work.Layer l = d.now();
    final boolean mask = l.target() == l.mask;
    LinearLayout bar, in;
    boolean done;

    Under(String name) {
      this.name = name;
    }

    /** False: there is no room for it. */
    boolean open() {
      Engine.adjBegin(d.doc, l.target());
      a.mode(this);
      return true;
    }

    void card() {
      if (bar != null) a.over.removeView(bar);
      bar = k.pad(k.col(), 14, 8, 14, 10);
      bar.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
      bar.setClickable(true);
      in = k.col();
      ScrollView v = new ScrollView(a);
      v.addView(in);
      LinearLayout h = k.row();
      k.add(h, k.one(k.strong(name, 15, Ink.TEXT)), 0, 40, 1).setGravity(Gravity.CENTER_VERTICAL);
      head(h);
      k.put(bar, h);
      k.add(bar, v, -1, -2);
      k.gap(bar, 8);
      LinearLayout b = k.row();
      k.add(b, k.button(T.s("Cancel"), Kit.SECOND, () -> end(false)), 0, 46, 1);
      k.gap(b, 10);
      k.add(b, k.button(T.s("Done"), Kit.MAIN, () -> end(true)), 0, 46, 1.6f);
      k.put(bar, b);
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(k.dp(560), a.over.getWidth() - k.dp(16)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
      lp.bottomMargin = k.dp(10);
      a.over.addView(bar, lp);
    }

    void head(LinearLayout h) {}

    void shut() {
      if (bar != null) a.over.removeView(bar);
      if (s.mode == this) a.mode(null);
      a.hint(null);
    }

    void end(boolean commit) {
      if (done) return;
      done = true;
      int[] b = new int[4];
      Engine.adjEnd(d.doc, commit, b);
      if (commit && d.patched(l, mask)) a.did();
      else Engine.patchFree(d.doc, Engine.patchEnd(d.doc));
      shut();
      s.all();
    }

    public void close() {
      end(true);
    }

    public void cancel() {}

    public void draw(Canvas c) {}

    public void down(float x, float y) {}

    public void move(float x, float y) {}

    public void up(float x, float y) {}

    /** One slider, that changes a number. */
    Kit.Slider dial(String name, int least, int most, int now, String unit, Kit.Slid slid) {
      LinearLayout r = k.row();
      k.add(r, k.one(k.text(name, 13, Ink.TEXT)), 112, -2);
      TextView v = k.text(now + unit, 13, Ink.MUTED);
      v.setGravity(Gravity.RIGHT);
      Kit.Slider q = k.slider(name, least, most, now, slid);
      q.shown = (n, up) -> v.setText(n + unit);
      k.add(r, q, 0, 40, 1);
      k.add(r, v, 52, -2);
      k.put(in, r);
      return q;
    }
  }

  // ---- By sliders ----------------------------------------------------------------------------------------------

  private final class Adjust extends Under {
    private final int kind;
    private final float[] v = new float[16];
    private byte[] lut;
    private Kit.Slider main;
    private int part, pick;
    private boolean aims, before;
    private long last, cost;
    private float fromX;
    private int fromV;
    private Curve curve;

    Adjust(String name, int kind) {
      super(name);
      this.kind = kind;
    }

    void start() {
      open();
      card();
      fields();
      apply(true);
      if (main != null) a.flash(T.s("Slide on the canvas to adjust"));
    }

    void head(LinearLayout h) {
      ImageView eye = k.icon("eye", T.s("See how it was"), 20, Ink.MUTED, 0, () -> {});
      eye.setOnTouchListener((x, e) -> {
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
          before = act == MotionEvent.ACTION_DOWN;
          apply(true);
        }
        return true;
      });
      k.add(h, eye, 42, 40);
      if (!mask) {
        TextView t = k.button(T.s("With the brush"), "brush", Kit.GHOST, this::pencil);
        t.setTextSize(13);
        k.pad(t, 8, 4);
        k.add(h, t, -2, 40);
      }
    }

    private void one(int i, String name, int least, int most, int now, float by, String unit) {
      v[i] = now * by;
      Kit.Slider q = dial(name, least, most, now, unit, (n, up) -> {
        v[i] = n * by;
        apply(up);
      });
      if (main == null) main = q;
    }

    private void tabs(String[] names, int on, Kit.Pick pick) {
      HorizontalScrollView h = new HorizontalScrollView(a);
      h.setHorizontalScrollBarEnabled(false);
      h.addView(k.tabs(names, null, on, pick));
      k.put(in, h);
      k.gap(in, 6);
    }

    private void fields() {
      in.removeAllViews();
      main = null;
      float cx = d.w / 2f, cy = d.h / 2f;
      switch (kind) {
        case Engine.OPAQUE: one(0, T.s("Opacity"), 0, 100, 100, .01f, "%"); break;
        case Engine.HSB:
          one(0, T.s("Hue"), -180, 180, 0, 1 / 360f, "°");
          one(1, T.s("Saturation"), -100, 100, 0, .01f, "%");
          one(2, T.s("Brightness"), -100, 100, 0, .01f, "%");
          break;
        case Engine.BALANCE: {
          String[] parts = {T.s("Shadows"), T.s("Midtones"), T.s("Highlights")}, axes = {T.s("Cyan  ·  Red"), T.s("Magenta  ·  Green"), T.s("Yellow  ·  Blue")};
          tabs(parts, part, n -> {
            part = n;
            fields();
          });
          for (int i = 0; i < 3; i++) {
            int at = part * 3 + i;
            Kit.Slider q = dial(axes[i], -100, 100, Math.round(v[at] * 100), "", (n, up) -> {
              v[at] = n / 100f;
              apply(up);
            });
            if (main == null) main = q;
          }
          break;
        }
        case Engine.CURVES: {
          tabs(new String[] {T.s("All~2"), T.s("Red"), T.s("Green"), T.s("Blue")}, part, n -> {
            part = n;
            fields();
          });
          if (curve == null) curve = new Curve();
          curve.part = part;
          if (curve.getParent() != null) ((ViewGroup) curve.getParent()).removeView(curve);
          k.add(in, curve, -1, 210);
          k.gap(in, 4);
          k.put(in, k.text(T.s("Touch the line to add a point. Two taps on a point remove it."), 12, Ink.DIM));
          lut = curve.lut();
          break;
        }
        case Engine.GRADIENT: {
          HorizontalScrollView h = new HorizontalScrollView(a);
          h.setHorizontalScrollBarEnabled(false);
          LinearLayout r = k.row();
          for (int i = 0; i <= MAPS.length; i++) {
            int n = i;
            int[] c = colors(i);
            LinearLayout x = k.col();
            x.setGravity(Gravity.CENTER_HORIZONTAL);
            View w = new View(a);
            android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, c);
            g.setCornerRadius(k.dp(9));
            g.setStroke(k.dp(pick == i ? 2 : 1), pick == i ? Ink.WARM : 0x40ffffff);
            w.setBackground(g);
            k.add(x, w, 84, 38);
            k.gap(x, 4);
            k.add(x, k.text(i < MAPS.length ? (String) MAPS[i][0] : T.s("Your two"), 11.5f, pick == i ? Ink.WARM : Ink.MUTED), -2, -2);
            x.setContentDescription(i < MAPS.length ? (String) MAPS[i][0] : T.s("Your two colors"));
            k.act(x, () -> {
              pick = n;
              fields();
              apply(true);
            });
            k.add(r, x, -2, -2);
            k.gap(r, 8);
          }
          h.addView(r);
          k.put(in, h);
          lut = gradient(colors(pick));
          one(0, T.s("How much"), 0, 100, v[0] == 0 ? 100 : Math.round(v[0] * 100), .01f, "%");
          break;
        }
        case Engine.RECOLOR:
          k.put(in, k.text(T.s("Touch the color on the canvas that should change. It becomes the color in your hand."), 13, Ink.MUTED));
          one(0, T.s("Similar ones"), 0, 100, 18, .01f, "%");
          v[1] = v[2] = v[3] = -999;
          break;
        case Engine.POSTER: one(0, T.s("Tones"), 2, 16, 5, 1, ""); break;
        case Engine.GAUSS: one(0, T.s("Blur"), 0, 100, 8, .6f, "%"); break;
        case Engine.MOTION:
          one(0, T.s("Distance"), 0, 200, 30, d.scale(), " px");
          one(1, T.s("Direction"), 0, 180, 0, (float) Math.PI / 180, "°");
          break;
        case Engine.ZOOM:
          v[1] = cx;
          v[2] = cy;
          aims = true;
          one(0, T.s("Strength"), 0, 100, 30, .01f, "%");
          break;
        case Engine.SHARPEN: one(0, T.s("Sharpen"), 0, 100, 40, .01f, "%"); break;
        case Engine.NOISE:
          one(0, T.s("How much"), 0, 100, 25, .01f, "%");
          one(1, T.s("Size"), 1, 40, 1, Math.max(.7f, d.scale()), "");
          one(2, T.s("Turbulence"), 0, 100, 0, .01f, "%");
          k.setting(in, null, T.s("Colored"), null, k.flip(T.s("Colored noise"), v[3] == 0, yes -> {
            v[3] = yes ? 0 : 1;
            apply(true);
          }));
          break;
        case Engine.BLOOM:
          one(0, T.s("Light~2"), 0, 100, 60, .01f, "%");
          one(1, T.s("Reach"), 1, 100, 24, d.scale() * .8f, "");
          one(2, T.s("Only the lightest"), 0, 95, 55, .01f, "%");
          break;
        case Engine.GLITCH:
          tabs(new String[] {T.s("Stripes"), T.s("Wave"), T.s("Signal")}, (int) v[2], n -> {
            v[2] = n;
            fields();
            apply(true);
          });
          one(0, T.s("How much"), 0, 100, v[0] == 0 ? 45 : Math.round(v[0] * 100), .01f, "%");
          one(1, T.s("Height"), 4, 120, 26, d.scale(), "");
          break;
        case Engine.HALFTONE:
          tabs(new String[] {T.s("In color"), T.s("One ink")}, (int) v[1], n -> {
            v[1] = n;
            fields();
            apply(true);
          });
          one(0, T.s("Pixels"), 3, 40, v[0] == 0 ? 8 : Math.max(3, Math.round(v[0] / d.scale())), d.scale(), "");
          one(2, T.s("How much"), 0, 100, 100, .01f, "%");
          break;
        case Engine.FRINGE:
          tabs(new String[] {T.s("From the center"), T.s("To one side")}, v[3] > 0 ? 1 : 0, n -> {
            v[3] = n;
            fields();
            apply(true);
          });
          if (v[3] > 0) {
            aims = false;
            one(1, T.s("Sideways"), -60, 60, 8, d.scale(), " px");
            one(2, T.s("Downwards"), -60, 60, 0, d.scale(), " px");
          } else {
            v[1] = cx;
            v[2] = cy;
            aims = true;
            one(0, T.s("Strength"), 0, 100, 30, .01f, "%");
          }
          break;
      }
    }

    private void apply(boolean whole) {
      long now = SystemClock.uptimeMillis();
      if (!whole && cost > 70 && now - last < cost * 2) return; // The tablet needs its time: only some of the way.
      int[] b = new int[4];
      float[] q = v.clone();
      if (before) {
        // As it was: an effect that does nothing.
        Engine.adjApply(d.doc, Engine.HSB, new float[3], null, b);
      } else if (kind == Engine.RECOLOR && v[1] < 0) Engine.adjApply(d.doc, Engine.HSB, new float[3], null, b);
      else {
        if (kind == Engine.RECOLOR) {
          q[4] = Color.red(a.color);
          q[5] = Color.green(a.color);
          q[6] = Color.blue(a.color);
        }
        Engine.adjApply(d.doc, kind, q, lut, b);
      }
      s.changed(b);
      last = SystemClock.uptimeMillis();
      cost = last - now;
    }

    /** What was adjusted hides, and the brush brings it back where he wants. */
    private void pencil() {
      apply(true);
      done = true;
      if (!Engine.adjPencil(d.doc)) return;
      shut();
      s.all();
      a.revealing = true;
      a.tool = Atelier.BRUSH;
      a.update();
      a.hint(T.s("Paint where the adjustment should show. Here to finish"), "check", () -> {
        a.revealing = false;
        Engine.cloneFrom(d.doc, 0, 0, 0);
        a.hint(null);
      });
    }

    // On the sheet: the point it comes from, or the first slider.

    public void down(float x, float y) {
      if (kind == Engine.RECOLOR) {
        int c = Engine.pick(d.doc, (int) x, (int) y, l.id);
        if (c >>> 24 == 0) return;
        v[1] = Color.red(c);
        v[2] = Color.green(c);
        v[3] = Color.blue(c);
        apply(true);
        return;
      }
      fromX = x;
      fromV = main == null ? 0 : main.now;
      if (aims) move(x, y);
    }

    public void move(float x, float y) {
      if (kind == Engine.RECOLOR || kind == Engine.CURVES) return;
      if (aims) {
        v[1] = x;
        v[2] = y;
        apply(false);
        s.invalidate();
        return;
      }
      if (main == null) return;
      int n = Math.max(main.from, Math.min(main.to, fromV + Math.round((x - fromX) * s.zoom / (s.getWidth() * .8f) * (main.to - main.from))));
      if (n == main.now) return;
      main.set(n);
      main.tell(false);
    }

    public void up(float x, float y) {
      if (kind == Engine.RECOLOR) return;
      if (aims || main != null) apply(true);
    }

    public void draw(Canvas c) {
      if (!aims) return;
      float[] q = {v[1], v[2]};
      s.to.mapPoints(q);
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(s.dp(3));
      p.setColor(0x88000000);
      c.drawCircle(q[0], q[1], s.dp(15), p);
      p.setStrokeWidth(s.dp(1.6f));
      p.setColor(0xffffffff);
      c.drawCircle(q[0], q[1], s.dp(15), p);
      c.drawCircle(q[0], q[1], s.dp(2), p);
    }

    /** The line that says how dark becomes how light. */
    private final class Curve extends View {
      int part;
      private final List<List<float[]>> all = new ArrayList<>();
      private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      private int held = -1;
      private long tapped;

      Curve() {
        super(a);
        setContentDescription(T.s("Curve"));
        for (int i = 0; i < 4; i++) all.add(new ArrayList<>(Arrays.asList(new float[] {0, 0}, new float[] {1, 1})));
      }

      private float at(List<float[]> c, float x) {
        int n = c.size();
        if (x <= c.get(0)[0]) return c.get(0)[1];
        if (x >= c.get(n - 1)[0]) return c.get(n - 1)[1];
        int i = 0;
        while (i < n - 2 && x > c.get(i + 1)[0]) i++;
        float[] a = c.get(i), b = c.get(i + 1);
        float h = Math.max(1e-4f, b[0] - a[0]), t = (x - a[0]) / h, m0 = slope(c, i), m1 = slope(c, i + 1), t2 = t * t, t3 = t2 * t;
        float y = (2 * t3 - 3 * t2 + 1) * a[1] + (t3 - 2 * t2 + t) * h * m0 + (-2 * t3 + 3 * t2) * b[1] + (t3 - t2) * h * m1;
        return Math.max(0, Math.min(1, y));
      }

      private float slope(List<float[]> c, int i) {
        float[] a = c.get(Math.max(0, i - 1)), b = c.get(Math.min(c.size() - 1, i + 1));
        return (b[1] - a[1]) / Math.max(1e-4f, b[0] - a[0]);
      }

      byte[] lut() {
        byte[] o = new byte[1024];
        for (int j = 0; j < 4; j++) for (int i = 0; i < 256; i++) o[j * 256 + i] = (byte) Math.round(at(all.get(j), i / 255f) * 255);
        return o;
      }

      protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xff0d1520);
        c.drawRoundRect(new RectF(0, 0, w, h), k.dp(10), k.dp(10), p);
        p.setColor(0xff223044);
        p.setStrokeWidth(1);
        for (int i = 1; i < 4; i++) {
          c.drawLine(w * i / 4, 0, w * i / 4, h, p);
          c.drawLine(0, h * i / 4, w, h * i / 4, p);
        }
        int color = new int[] {0xffffffff, 0xffff6b62, 0xff6fdc7c, 0xff6ea8ff}[part];
        List<float[]> q = all.get(part);
        Path line = new Path();
        for (int i = 0; i <= 100; i++) {
          float x = i / 100f, y = at(q, x);
          if (i == 0) line.moveTo(x * w, h - y * h);
          else line.lineTo(x * w, h - y * h);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(k.dp(2));
        p.setColor(color);
        c.drawPath(line, p);
        p.setStyle(Paint.Style.FILL);
        for (float[] x : q) c.drawCircle(x[0] * w, h - x[1] * h, k.dp(7), p);
      }

      public boolean onTouchEvent(MotionEvent e) {
        float x = Math.max(0, Math.min(1, e.getX() / getWidth())), y = Math.max(0, Math.min(1, 1 - e.getY() / getHeight()));
        List<float[]> q = all.get(part);
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
          getParent().requestDisallowInterceptTouchEvent(true);
          held = -1;
          for (int i = 0; i < q.size(); i++) if (Math.hypot((q.get(i)[0] - x) * getWidth(), (q.get(i)[1] - y) * getHeight()) < k.dp(24)) held = i;
          if (held > 0 && held < q.size() - 1 && e.getEventTime() - tapped < 320) {
            q.remove(held);
            held = -1;
          } else if (held < 0 && q.size() < 12) {
            int i = 0;
            while (i < q.size() && q.get(i)[0] < x) i++;
            q.add(i, new float[] {x, y});
            held = i;
          }
          tapped = e.getEventTime();
        }
        if (held >= 0) {
          float[] z = q.get(held);
          float least = held == 0 ? 0 : q.get(held - 1)[0] + .02f, most = held == q.size() - 1 ? 1 : q.get(held + 1)[0] - .02f;
          z[0] = Math.max(least, Math.min(most, x));
          z[1] = y;
        }
        boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
        lut = lut();
        apply(up);
        invalidate();
        return true;
      }
    }
  }

  private static final Object[][] MAPS = {
    {T.s("Brisa"), new int[] {0xff1b1430, 0xff7a2f2c, 0xfff07f3c, 0xffffe7b8}},
    {T.s("Night"), new int[] {0xff070b1e, 0xff2a3a7c, 0xffb05bb0, 0xffffd9a0}},
    {T.s("Forest"), new int[] {0xff0c1a14, 0xff2f6143, 0xffa9c866, 0xfffaf7c8}},
    {T.s("Sea"), new int[] {0xff041421, 0xff0f4c6b, 0xff3fb0b8, 0xffe8fff7}},
    {T.s("Sepia"), new int[] {0xff20140c, 0xff7a5333, 0xffd9b88a, 0xfffff6e2}},
    {T.s("Two inks"), new int[] {0xff1d2f8f, 0xffff4d6d, 0xfffff4e6}},
    {T.s("Ember"), new int[] {0xff120308, 0xff8c1127, 0xffff6a1a, 0xffffe66b, 0xffffffff}},
    {T.s("Black and white"), new int[] {0xff000000, 0xffffffff}}
  };

  private int[] colors(int i) {
    return i < MAPS.length ? (int[]) MAPS[i][1] : new int[] {a.color, a.second};
  }

  private static byte[] gradient(int[] c) {
    byte[] o = new byte[768];
    for (int i = 0; i < 256; i++) {
      float t = i / 255f * (c.length - 1);
      int j = Math.min(c.length - 2, (int) t);
      int m = Ink.mix(c[j], c[j + 1], t - j);
      o[i * 3] = (byte) Color.red(m);
      o[i * 3 + 1] = (byte) Color.green(m);
      o[i * 3 + 2] = (byte) Color.blue(m);
    }
    return o;
  }

  // ---- Pushing the ink ---------------------------------------------------------------------------------------------

  private final class Liquid extends Under {
    private final String[] ways = {T.s("Push"), T.s("Twirl"), T.s("Twirl the other way"), T.s("Pinch"), T.s("Inflate"), T.s("Crystals"), T.s("Undo little by little")};
    private int way, size = 34, power = 55;
    private float x, y, px, py;
    private boolean on;

    Liquid(String name) {
      super(name);
    }

    void start() {
      open();
      card();
      HorizontalScrollView h = new HorizontalScrollView(a);
      h.setHorizontalScrollBarEnabled(false);
      fill(h);
      k.put(in, h);
      k.gap(in, 6);
      dial(T.s("Size"), 5, 100, size, "%", (n, up) -> {
        size = n;
        s.invalidate();
      });
      dial(T.s("Strength"), 1, 100, power, "%", (n, up) -> power = n);
    }

    private void fill(HorizontalScrollView h) {
      h.removeAllViews();
      h.addView(k.tabs(ways, null, way, n -> {
        way = n;
        int at = h.getScrollX();
        fill(h);
        h.post(() -> h.scrollTo(at, 0));
      }));
    }

    private float radius() {
      return Math.max(12, size / 100f * Math.min(d.w, d.h) * .5f);
    }

    /** While the finger rests, the ones that do not need it to move go on. */
    private final Runnable again = this::again;

    private void again() {
      if (!on || done) return;
      if (way != 0) {
        int[] b = new int[4];
        Engine.liquify(d.doc, way, x, y, 0, 0, radius(), power / 100f, b);
        s.changed(b);
      }
      a.handler.postDelayed(again, 45);
    }

    public void down(float x, float y) {
      this.x = px = x;
      this.y = py = y;
      on = true;
      a.handler.removeCallbacks(again);
      a.handler.post(again);
      s.invalidate();
    }

    public void move(float x, float y) {
      this.x = x;
      this.y = y;
      float dx = x - px, dy = y - py, r = radius();
      if (way == 0 && Math.hypot(dx, dy) > 1.5f) {
        // In small pushes, so that a quick hand does not tear it.
        int n = Math.max(1, (int) Math.ceil(Math.hypot(dx, dy) / (r * .3f)));
        int[] b = new int[4], all = null;
        for (int i = 1; i <= Math.min(n, 12); i++) {
          Engine.liquify(d.doc, 0, px + dx * i / n, py + dy * i / n, dx / n, dy / n, r, power / 100f, b);
          if (b[2] <= b[0]) continue;
          if (all == null) all = b.clone();
          else {
            all[0] = Math.min(all[0], b[0]);
            all[1] = Math.min(all[1], b[1]);
            all[2] = Math.max(all[2], b[2]);
            all[3] = Math.max(all[3], b[3]);
          }
        }
        if (all != null) s.changed(all);
        px = x;
        py = y;
      }
      s.invalidate();
    }

    public void up(float x, float y) {
      on = false;
      a.handler.removeCallbacks(again);
      s.invalidate();
    }

    public void cancel() {
      up(0, 0);
    }

    public void draw(Canvas c) {
      if (!on) return;
      float[] q = {x, y};
      s.to.mapPoints(q);
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(s.dp(1.4f));
      p.setColor(0xccffffff);
      c.drawCircle(q[0], q[1], radius() * s.zoom, p);
    }

    void end(boolean commit) {
      on = false;
      a.handler.removeCallbacks(again);
      super.end(commit);
    }
  }

  // ---- Copying from elsewhere ------------------------------------------------------------------------------------------

  /** The place it copies from is a ring that can be dragged; the brush paints from there. */
  final class Clone {
    void start() {
      Slate s = a.slate;
      a.tool = Atelier.BRUSH;
      a.update();
      s.source = new float[] {a.d.w / 2f, a.d.h / 2f};
      a.revealing = true;
      s.invalidate();
      a.hint(T.s("Drag the ring to the source and paint. Here to finish"), "stamp", () -> {
        s.source = null;
        a.revealing = false;
        Engine.cloneFrom(a.d.doc, 0, 0, 0);
        a.hint(null);
        s.invalidate();
      });
    }
  }
}
