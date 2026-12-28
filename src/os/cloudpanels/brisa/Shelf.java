package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;

/** The brushes, by families, each with a stroke of its own. And the workshop where they are made. */
final class Shelf {
  private static final String[] TITLES = {T.s("Brushes"), T.s("Smudge"), T.s("Eraser")};
  private static final ExecutorService looks = Executors.newSingleThreadExecutor();
  private static final Map<String, Bitmap> kept = new LinkedHashMap<String, Bitmap>(64, .75f, true) {
    protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
      return size() > 70;
    }
  };
  private final Atelier a;
  private final Kit k;
  private Panel w;
  private LinearLayout sets, list;
  private String set;

  Shelf(Atelier a) {
    this.a = a;
    k = a.k;
  }

  void show(View from) {
    w = new Panel(a, TITLES[a.tool], from, 440);
    k.add(w.head, k.icon("plus", T.s("New brush~2"), 20, Ink.WARM, 0, this::more), 44, 42);
    LinearLayout in = w.fixed(Math.min(620, k.height() - 140)), r = k.row();
    r.setGravity(Gravity.TOP);
    k.add(in, r, -1, 0, 1);
    ScrollView left = new ScrollView(a), right = new ScrollView(a);
    left.setVerticalScrollBarEnabled(false);
    sets = k.col();
    left.addView(sets);
    list = k.col();
    right.addView(list);
    k.add(r, left, 122, -1);
    k.gap(r, 8);
    k.add(r, right, 0, -1, 1);
    set = a.brush().set;
    fill();
    w.show();
  }

  /** Where a new brush comes from. */
  private void more() {
    Kit.Sheet s = k.sheet(T.s("New brush~2"));
    s.go(T.s("A copy of the one in use"), "brush", Kit.MAIN, () -> {
      Brush b = a.brush().twin();
      b.name = T.s("My brush");
      take(Collections.singletonList(b), true);
    });
    s.go(T.s("A stamp, made from an image"), "image", Kit.SECOND, () -> want("image/*", u -> bring(u, true)));
    s.go(T.s("Bring brushes from Procreate"), "upload", Kit.SECOND, () -> want("*/*", u -> bring(u, false)));
    s.say(T.s("For the stamp, a dark drawing on a light background works, or one with a transparent background. From Procreate, .brush and .brushset files work: the shape, the paper and the main numbers come along, and the stroke is similar."));
    s.show();
  }

  private void want(String type, Atelier.Got then) {
    if (w != null) w.close();
    a.back = then;
    a.ask(type, Atelier.TIP);
  }

  /** Reads what he chose, away from the screen. */
  private void bring(android.net.Uri u, boolean picture) {
    a.busy(T.s("Bringing it in…"));
    a.io.execute(() -> {
      List<Brush> got = new ArrayList<>();
      java.io.File t = null;
      try {
        t = java.io.File.createTempFile("pincel", ".tmp", a.getCacheDir());
        try (java.io.InputStream in = a.getContentResolver().openInputStream(u);
            java.io.OutputStream o = new java.io.FileOutputStream(t)) {
          Work.ok(in != null);
          Work.copy(in, o, 300L * Work.M);
        }
        if (!picture && Bring.is(t)) got.addAll(Bring.read(t));
        else {
          Bitmap b = Work.picture(a, u, 1024);
          if (b != null) {
            got.add(Bring.stamp(b));
            b.recycle();
          }
        }
      } catch (Exception | OutOfMemoryError e) {
        got.clear();
      } finally {
        if (t != null) t.delete();
      }
      a.handler.post(() -> {
        if (a.ended) return;
        a.idle();
        if (got.isEmpty()) k.toast(picture ? T.s("Could not open this image.") : T.s("I found no brushes in this file."));
        else take(got, got.size() == 1);
      });
    });
  }

  /** They are his now. One alone goes to the workshop. */
  private void take(List<Brush> some, boolean lab) {
    for (Brush b : some) {
      b.set = Brush.MINE;
      b.own = true;
    }
    int n = Bring.add(a.mine, some);
    Brush.keep(a.p, a.mine);
    a.hold(some.get(0));
    if (w != null) w.close();
    if (lab) lab(a.brush());
    else k.toast(T.s("{0} new brushes in My brushes", n));
  }

  private String fresh(String base) {
    for (int i = 1; ; i++) {
      String s = i == 1 ? base : base + " " + i;
      boolean taken = false;
      for (Brush b : a.mine) taken |= b.name.equals(s);
      if (!taken) return s;
    }
  }

  private void fill() {
    sets.removeAllViews();
    LinkedHashSet<String> names = new LinkedHashSet<>();
    if (!a.mine.isEmpty()) names.add(Brush.MINE);
    for (Brush b : a.library) names.add(b.set);
    if (!names.contains(set)) set = names.iterator().next();
    for (String s : names) {
      boolean on = s.equals(set);
      TextView t = on ? k.strong(T.name(s), 13.5f, Ink.WARM) : k.text(T.name(s), 13.5f, Ink.TEXT);
      k.pad(t, 11, 12);
      t.setBackground(Ink.touch(k.density, on ? 0x22ffa06a : 0x00101010, 9, 0));
      k.act(t, () -> {
        set = s;
        fill();
      });
      k.put(sets, t);
    }
    list.removeAllViews();
    for (Brush b : set.equals(Brush.MINE) ? a.mine : a.library) if (b.set.equals(set)) card(b);
    ((ScrollView) list.getParent()).scrollTo(0, 0);
  }

  private void card(Brush b) {
    boolean on = b.id().equals(a.brush().id());
    LinearLayout l = k.pad(k.col(), 11, 7, 6, 8);
    l.setBackground(Ink.touch(k.density, on ? 0xff2b2723 : 0xff101925, 11, on ? 0x80ffa06a : 0xff223044));
    LinearLayout r = k.row();
    k.add(r, k.one(on ? k.strong(b.shown(), 13.5f, Ink.WARM) : k.text(b.shown(), 13.5f, Ink.TEXT)), 0, -2, 1);
    k.add(r, k.icon("settings", T.s("Adjust {0}", b.shown()), 17, on ? Ink.WARM : Ink.DIM, 0, () -> {
      a.hold(b.id().equals(a.brush().id()) ? a.brush() : b);
      w.close();
      lab(a.brush());
    }), 42, 32);
    k.put(l, r);
    ImageView v = new ImageView(a);
    v.setScaleType(ImageView.ScaleType.FIT_XY);
    k.add(l, v, -1, 48);
    look(a, b, v);
    l.setContentDescription(b.shown());
    k.act(l, () -> {
      a.hold(b);
      w.close();
    });
    k.put(list, l);
    k.gap(list, 7);
  }

  /** A stroke of this brush, painted apart. */
  static void look(Atelier a, Brush b, ImageView v) {
    StringBuilder id = new StringBuilder(b.id());
    if (b.own) id.append(Arrays.hashCode(b.n)).append(b.tip).append(b.paper);
    String key = id.toString();
    Bitmap hit;
    synchronized (kept) {
      hit = kept.get(key);
    }
    v.setTag(key);
    if (hit != null) {
      v.setImageBitmap(hit);
      return;
    }
    Brush c = b.twin();
    looks.execute(
        () -> {
          Bitmap q;
          try {
            q = Bitmap.createBitmap(280, 48, Bitmap.Config.ARGB_8888);
            float[] n = c.numbers(1, true);
            n[Engine.OPACITY] = Math.max(.5f, c.n[Engine.OPACITY]);
            n[Engine.BLEND] = 0;
            Engine.preview(n, 0xfff1ece6, q, true);
          } catch (Throwable e) {
            return;
          }
          synchronized (kept) {
            kept.put(key, q);
          }
          a.handler.post(() -> {
            if (key.equals(v.getTag())) v.setImageBitmap(q);
          });
        });
  }

  // ---- The workshop --------------------------------------------------------------------------------------------

  static final String[] SHAPES = {T.s("Round"), T.s("Charcoal"), T.s("Bristles"), T.s("Splatter"), T.s("Flat"), T.s("Spray"), T.s("Canvas"), T.s("Spark"), T.s("Grass"), T.s("Cloud"), T.s("Bubble"), T.s("Ink~2"), T.s("Oil"), T.s("Strands")};
  static final String[] GRAINS = {T.s("Smooth"), T.s("Paper"), T.s("Rough paper"), T.s("Fabric"), T.s("Grain"), T.s("Halftone"), T.s("Hatching"), T.s("Wood"), T.s("Stain"), T.s("Plaster"), T.s("Weave")};

  /** Every number of a brush, and a place to try it. */
  private void lab(Brush b) {
    Panel q = new Panel(a, b.shown(), null, 560);
    Brush was = b.twin();
    LinearLayout in = q.body;
    Trial t = new Trial(b);
    k.add(in, t, -1, 150);
    k.gap(in, 6);
    k.put(in, k.text(T.s("Scribble here to try it."), 12.5f, Ink.DIM));
    q.title(in, T.s("Shape~2"));
    k.put(in, picks(q, false, b, t));
    dial(q, b, t, T.s("Hardness"), Engine.HARD, 0, 100, 100, "%");
    dial(q, b, t, T.s("Flatness"), Engine.ROUND, 5, 100, 100, "%");
    dial(q, b, t, T.s("Angle"), Engine.ANGLE, -90, 90, 180 / (float) Math.PI, "°");
    k.setting(in, null, T.s("Follow the stroke"), T.s("The shape turns with the direction of the hand."), k.flip(T.s("Follow the stroke"), b.n[Engine.FOLLOW] > 0, yes -> {
      b.n[Engine.FOLLOW] = yes ? 1 : 0;
      t.again();
    }));
    q.title(in, T.s("Stroke"));
    dial(q, b, t, T.s("Space between marks"), Engine.SPACING, 1, 200, 100, "%");
    dial(q, b, t, T.s("Scatter"), Engine.SCATTER, 0, 200, 100, "%");
    dial(q, b, t, T.s("Steady the hand"), Engine.SMOOTH, 0, 100, 100, "%");
    dial(q, b, t, T.s("Marks per step"), Engine.COUNT, 1, 8, 1, "");
    q.title(in, T.s("Tips"));
    dial(q, b, t, T.s("Taper at the start"), Engine.TIN, 0, 20, 1, "×");
    dial(q, b, t, T.s("Taper at the end"), Engine.TOUT, 0, 20, 1, "×");
    dial(q, b, t, T.s("Size at the tip"), Engine.TSIZE, 0, 100, 100, "%");
    dial(q, b, t, T.s("Strength at the tip"), Engine.TALPHA, 0, 100, 100, "%");
    q.title(in, T.s("Paper"));
    k.put(in, picks(q, true, b, t));
    dial(q, b, t, T.s("How much shows"), Engine.GDEPTH, 0, 100, 100, "%");
    dial(q, b, t, T.s("Paper size"), Engine.GSCALE, 20, 400, 100, "%");
    dial(q, b, t, T.s("Paper contrast"), Engine.GCONTRAST, 0, 100, 100, "%");
    k.setting(in, null, T.s("Relief"), T.s("The ink only takes on the high parts of the paper, like pencil and chalk."), k.flip(T.s("Relief"), b.n[Engine.GHEIGHT] > 0, yes -> {
      b.n[Engine.GHEIGHT] = yes ? 1 : 0;
      t.again();
    }));
    q.title(in, T.s("Ink~2"));
    dial(q, b, t, T.s("Flow"), Engine.FLOW, 1, 100, 100, "%");
    dial(q, b, t, T.s("Stroke transparency"), Engine.OPACITY, 5, 100, 100, "%");
    k.setting(in, null, T.s("Single coat"), T.s("The stroke does not get darker where it passes twice."), k.flip(T.s("Single coat"), b.n[Engine.GLAZE] > 0, yes -> {
      b.n[Engine.GLAZE] = yes ? 1 : 0;
      t.again();
    }));
    dial(q, b, t, T.s("Mix with what is below"), Engine.WET, 0, 100, 100, "%");
    dial(q, b, t, T.s("Pull the color from below"), Engine.PULL, 0, 100, 100, "%");
    TextView[] mode = new TextView[1];
    mode[0] = k.select(Work.MODES[(int) b.n[Engine.BLEND]], () -> k.choose(T.s("Brush blending"), Arrays.asList(Work.MODES), (int) b.n[Engine.BLEND], n -> {
      b.n[Engine.BLEND] = n;
      mode[0].setText(Work.MODES[n]);
      t.again();
    }));
    k.setting(in, null, T.s("Blending"), null, mode[0]);
    q.title(in, T.s("Variation"));
    dial(q, b, t, T.s("Size"), Engine.JSIZE, 0, 100, 100, "%");
    dial(q, b, t, T.s("Strength"), Engine.JALPHA, 0, 100, 100, "%");
    dial(q, b, t, T.s("Rotation"), Engine.JANGLE, 0, 100, 100, "%");
    dial(q, b, t, T.s("Hue"), Engine.HUE, 0, 100, 100, "%");
    dial(q, b, t, T.s("Saturation"), Engine.SAT, 0, 100, 100, "%");
    dial(q, b, t, T.s("Brightness"), Engine.VAL, 0, 100, 100, "%");
    q.title(in, T.s("Hand speed"));
    k.put(in, k.text(T.s("This tablet's pen does not feel pressure. Speed plays that part: to the left, faster gets thinner or lighter."), 12.5f, Ink.DIM));
    dial(q, b, t, T.s("Changes the size"), Engine.VSIZE, -100, 100, 100, "%");
    dial(q, b, t, T.s("Changes the strength"), Engine.VALPHA, -100, 100, 100, "%");
    q.title(in, T.s("Limits"));
    q.dial(in, T.s("Smallest size"), 1, 100, Math.max(1, Math.round(b.least)), " px", (v, up) -> b.least = Math.min(v, b.most - 1));
    q.dial(in, T.s("Largest size"), 5, 800, Math.round(b.most), " px", (v, up) -> b.most = Math.max(v, b.least + 1));
    k.gap(in, 12);
    if (b.own) {
      LinearLayout r = k.row();
      k.add(r, k.button(T.s("Rename"), "edit", Kit.SECOND, () -> k.ask(T.s("Brush name"), T.s("Name"), b.name, T.s("Save"), s -> {
        if (s.trim().isEmpty()) return;
        String old = b.name, id = b.id();
        b.name = "";
        b.name = s.trim().equals(old) ? old : fresh(s.trim());
        for (int i = 0; i < a.mine.size(); i++) if (a.mine.get(i).id().equals(id)) a.mine.set(i, b.twin());
        Brush.keep(a.p, a.mine);
        a.keepTools();
        q.close();
        lab(b);
      })), 0, 46, 1);
      k.gap(r, 9);
      k.add(r, k.button(T.s("Delete"), "trash", Kit.DANGER, () -> k.confirm(T.s("Delete “{0}”?", b.name), T.s("Drawings made with it do not change."), T.s("Delete"), Kit.DANGER, () -> {
        for (Iterator<Brush> i = a.mine.iterator(); i.hasNext(); ) if (i.next().id().equals(b.id())) i.remove();
        Brush.keep(a.p, a.mine);
        q.onClose = null;
        q.close();
        a.hold(a.library.get(0));
      })), 0, 46, 1);
      k.put(in, r);
      k.gap(in, 8);
    }
    k.put(in, k.button(b.own ? T.s("Make another from this one") : T.s("Save as my brush"), "plus", Kit.MAIN, () -> {
      Brush c = b.twin();
      c.set = Brush.MINE;
      c.own = true;
      c.name = fresh(b.shown());
      a.mine.add(c);
      Brush.keep(a.p, a.mine);
      a.hold(c);
      q.onClose = null;
      q.close();
      k.toast(T.s("“{0}” is in My brushes", c.name));
    }));
    if (!b.own) {
      k.gap(in, 8);
      k.put(in, k.button(T.s("Back to how it was"), "reset", Kit.SECOND, () -> {
        for (Brush o : a.library) if (o.id().equals(b.id())) a.hold(o);
        q.onClose = null;
        q.close();
      }));
    }
    q.onClose = () -> {
      // His own are kept as they are left; the ones of the app only stay changed in the hand.
      if (b.own) {
        for (int i = 0; i < a.mine.size(); i++) if (a.mine.get(i).id().equals(b.id())) a.mine.set(i, b.twin());
        Brush.keep(a.p, a.mine);
      } else if (!Arrays.equals(was.n, b.n) || was.tip != b.tip || was.paper != b.paper) k.toast(T.s("Adjusted only until you change brushes. To keep it, use Save as my brush."));
      a.keepTools();
      a.update();
    };
    q.show();
  }

  private void dial(Panel q, Brush b, Trial t, String name, int i, int least, int most, float by, String unit) {
    q.dial(q.body, name, least, most, Math.round(b.n[i] * by), unit, (v, up) -> {
      b.n[i] = v / by;
      if (up) t.again();
    });
  }

  /** The shapes, or the papers, to choose one. */
  private View picks(Panel q, boolean grain, Brush b, Trial t) {
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    LinearLayout r = k.row();
    h.addView(r);
    String[] names = grain ? GRAINS : SHAPES;
    int at = grain ? Engine.GRAIN : Engine.SHAPE;
    ImageView[] all = new ImageView[names.length + 1];
    String own = grain ? b.paper : b.tip;
    if (own != null) {
      ImageView v = all[names.length] = cell(r, T.s("The one it came with"), true);
      byte[] px = Tips.read(own);
      if (px != null) {
        int[] c = new int[64 * 64];
        for (int i = 0; i < c.length; i++) c[i] = 0x00ffffff | (px[(i / 64) * 4 * Tips.SIDE + (i % 64) * 4] & 255) << 24;
        v.setImageBitmap(Bitmap.createBitmap(c, 64, 64, Bitmap.Config.ARGB_8888));
      }
      k.act(v, () -> {
        if (grain) b.paper = own;
        else b.tip = own;
        lit(all, names.length);
        t.again();
      });
    }
    for (int i = 0; i < names.length; i++) {
      int n = i;
      ImageView v = all[i] = cell(r, names[i], own == null && (int) b.n[at] == i);
      Bitmap pic = Bitmap.createBitmap(grain ? 96 : 64, grain ? 96 : 64, Bitmap.Config.ARGB_8888);
      if (i > 0 || !grain) Engine.texture(grain, i, pic);
      v.setImageBitmap(pic);
      k.act(v, () -> {
        b.n[at] = n;
        if (grain) b.paper = null;
        else b.tip = null;
        if (grain && n > 0 && b.n[Engine.GDEPTH] == 0) b.n[Engine.GDEPTH] = 1;
        lit(all, n);
        t.again();
      });
    }
    ImageView more = cell(r, T.s("Image"), false);
    more.setImageDrawable(k.glyph("plus", 24, Ink.WARM));
    more.setContentDescription(grain ? T.s("Paper from an image") : T.s("Shape from an image"));
    k.act(more, () -> {
      q.onClose = null;
      q.close();
      want("image/*", u -> dress(b, grain, u));
    });
    return h;
  }

  private ImageView cell(LinearLayout r, String name, boolean on) {
    LinearLayout c = k.col();
    c.setGravity(Gravity.CENTER_HORIZONTAL);
    ImageView v = new ImageView(a);
    v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
    v.setPadding(k.dp(8), k.dp(8), k.dp(8), k.dp(8));
    v.setBackground(Ink.touch(k.density, 0xff0f1722, 11, on ? Ink.WARM : 0xff263345));
    v.setContentDescription(name);
    k.add(c, v, 62, 62);
    k.gap(c, 4);
    k.add(c, k.text(name, 11.5f, Ink.MUTED), -2, -2);
    k.add(r, c, -2, -2);
    k.gap(r, 8);
    return v;
  }

  private void lit(ImageView[] all, int n) {
    for (int j = 0; j < all.length; j++) if (all[j] != null) all[j].setBackground(Ink.touch(k.density, 0xff0f1722, 11, j == n ? Ink.WARM : 0xff263345));
  }

  /** The brush gets the shape, or the paper, of a picture. */
  private void dress(Brush b, boolean grain, android.net.Uri u) {
    a.busy(T.s("Bringing the image…"));
    a.io.execute(() -> {
      String id = null;
      try {
        Bitmap p = Work.picture(a, u, 1024);
        id = Tips.keep(Tips.of(p, grain, false, false));
        p.recycle();
      } catch (Exception | OutOfMemoryError e) {
        id = null;
      }
      String got = id;
      a.handler.post(() -> {
        if (a.ended) return;
        a.idle();
        if (got == null) k.toast(T.s("Could not open this image."));
        else if (grain) {
          b.paper = got;
          if (b.n[Engine.GDEPTH] == 0) b.n[Engine.GDEPTH] = 1;
        } else b.tip = got;
        if (b.own) {
          for (int i = 0; i < a.mine.size(); i++) if (a.mine.get(i).id().equals(b.id())) a.mine.set(i, b.twin());
          Brush.keep(a.p, a.mine);
        }
        a.hold(b);
        lab(a.brush());
      });
    });
  }

  /** A small sheet that forgets. */
  private final class Trial extends View {
    private final Brush b;
    private long doc;
    private int layer, w, h, seed = 5;
    private Bitmap pic;
    private final int[] box = new int[4];
    private long t0;

    Trial(Brush b) {
      super(a);
      this.b = b;
      setContentDescription(T.s("Place to try it"));
    }

    protected void onSizeChanged(int nw, int nh, int ow, int oh) {
      if (doc != 0) Engine.close(doc);
      w = nw;
      h = nh;
      doc = Engine.open(w, h);
      layer = Engine.layerNew(doc);
      Engine.show(doc, new int[] {layer, 255, 0, 1, 0}, 1, 0xfff7f3ec);
      pic = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      again();
    }

    protected void onDetachedFromWindow() {
      super.onDetachedFromWindow();
      if (doc != 0) Engine.close(doc);
      doc = 0;
    }

    private float[] numbers() {
      float[] n = b.numbers(a.d.scale());
      n[Engine.SIZE] = Math.min(h * .5f, Math.max(1, n[Engine.SIZE] * a.slate.zoom));
      return n;
    }

    /** One stroke, with the numbers as they are now. */
    void again() {
      if (doc == 0) return;
      Engine.layerClear(doc, layer, 0);
      float[] p = new float[60 * 4];
      for (int i = 0; i < 60; i++) {
        double s = i / 59.0;
        p[i * 4] = (float) (w * (.1 + .8 * s));
        p[i * 4 + 1] = (float) (h * (.5 - .26 * Math.sin(s * 2 * Math.PI)));
        p[i * 4 + 2] = 1;
        p[i * 4 + 3] = (float) (i * 9 / (.5 + Math.sin(s * Math.PI)));
      }
      Engine.strokeBegin(doc, layer, Engine.PAINT, numbers(), a.color, false, 1, 77);
      Engine.strokeTo(doc, p, 60, box);
      dry();
    }

    private void dry() {
      Engine.strokeEnd(doc, true, box);
      Engine.patchFree(doc, Engine.patchEnd(doc));
      paint();
    }

    private void paint() {
      Engine.compose(doc, 0, 0, w, h);
      Engine.get(doc, 0, pic);
      invalidate();
    }

    protected void onDraw(Canvas c) {
      if (pic != null) c.drawBitmap(pic, 0, 0, null);
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (doc == 0) return true;
      int act = e.getActionMasked();
      if (act == MotionEvent.ACTION_DOWN) {
        getParent().requestDisallowInterceptTouchEvent(true);
        t0 = e.getEventTime();
        Engine.strokeBegin(doc, layer, Engine.PAINT, numbers(), a.color, false, 1, ++seed);
      }
      int n = e.getHistorySize() + 1;
      float[] p = new float[n * 4];
      for (int i = 0; i < n; i++) {
        boolean last = i == n - 1;
        p[i * 4] = last ? e.getX() : e.getHistoricalX(i);
        p[i * 4 + 1] = last ? e.getY() : e.getHistoricalY(i);
        p[i * 4 + 2] = 1;
        p[i * 4 + 3] = (last ? e.getEventTime() : e.getHistoricalEventTime(i)) - t0;
      }
      Engine.strokeTo(doc, p, n, box);
      if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) dry();
      else paint();
      return true;
    }
  }
}
