package os.cloudpanels.notes;

import android.graphics.*;
import android.os.*;
import android.text.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.brisa.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Meter;

/** The page on the screen, and the pen over it. The same engine of the drawings paints the ink. */
final class Leaf extends View {
  static final int WRITE = 0, MARK = 1, RUB = 2, LASSO = 3, TYPE = 4;
  private static final int BAND = 128;
  private final Writer a;
  Page page = new Page();
  private long doc;
  private int under, bright, ink;
  /** Points of the screen in one of the page, and where the page starts. */
  float scale = .6f, ox, oy;
  private Bitmap[] bands = {};
  private final int[] box = new int[4];
  private final float[] same = {1, 0, 0, 0, 1, 0, 0, 0, 1};
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), plain = new Paint(Paint.FILTER_BITMAP_FLAG);
  private final TextPaint type = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private final float[][] pens = new float[4][];

  // How the hand is known.
  boolean penOnly, guard = true;
  float usual;
  int known;

  /** What was done: what came and what went. Undoing is doing it backwards. */
  private static final class Step {
    final List<Page.Mark> in = new ArrayList<>(), out = new ArrayList<>();
    final List<Page.Words> wordsIn = new ArrayList<>(), wordsOut = new ArrayList<>();
    int paper = -1, tint, paperWas, tintWas;

    boolean empty() {
      return in.isEmpty() && out.isEmpty() && wordsIn.isEmpty() && wordsOut.isEmpty() && paper < 0;
    }
  }

  private final LinkedList<Step> back = new LinkedList<>(), forward = new LinkedList<>();
  private Step open;

  Leaf(Writer a) {
    super(a);
    this.a = a;
    setContentDescription("Página");
    pens[Page.PEN] = Pens.of(a, "Nanquim/Caneta técnica");
    pens[Page.INK] = Pens.of(a, "Nanquim/Nanquim");
    pens[Page.PENCIL] = Pens.of(a, "Esboço/Lápis HB");
    pens[Page.MARKER] = Pens.of(a, "Nanquim/Marcador");
    pens[Page.PEN][Engine.SMOOTH] = .32f;
    pens[Page.INK][Engine.SMOOTH] = .38f;
    // Letters are short: with the long points of the drawings, they would come apart.
    pens[Page.INK][Engine.TIN] = 2;
    pens[Page.INK][Engine.TOUT] = 3;
    pens[Page.INK][Engine.TSIZE] = .3f;
    pens[Page.MARKER][Engine.OPACITY] = 1;
    pens[Page.MARKER][Engine.FLOW] = 1;
    pens[Page.MARKER][Engine.BLEND] = 0;
  }

  private int dp(float n) {
    return a.k.dp(n);
  }

  // ---- The page and where it lies -----------------------------------------------------------------

  void open(Page g) {
    stop();
    page = g;
    back.clear();
    forward.clear();
    chosen.clear();
    chosenWords.clear();
    lasso.rewind();
    fit();
    render();
  }

  float least() {
    return Math.min(getWidth() / (float) Page.W, Math.max(.2f, getHeight() / (float) Page.H));
  }

  /** As wide as the screen allows. */
  private float usualScale() {
    return getWidth() > getHeight() ? Math.min(1.1f, getWidth() * .82f / Page.W) : least();
  }

  void fit() {
    if (getWidth() == 0) return;
    scale = usualScale();
    ox = (getWidth() - Page.W * scale) / 2;
    oy = Page.H * scale > getHeight() ? 0 : (getHeight() - Page.H * scale) / 2;
  }

  boolean fitted() {
    return Math.abs(scale - usualScale()) < .02f;
  }

  private void hold() {
    float w = Page.W * scale, h = Page.H * scale, m = dp(40);
    ox = w <= getWidth() ? (getWidth() - w) / 2 : Math.max(getWidth() - w - m, Math.min(m, ox));
    oy = h <= getHeight() ? (getHeight() - h) / 2 : Math.max(getHeight() - h - m, Math.min(m, oy));
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    close();
    if (w <= 0 || h <= 0) return;
    int n = (h + BAND - 1) / BAND;
    bands = new Bitmap[n];
    for (int i = 0; i < n; i++) {
      bands[i] = Bitmap.createBitmap(w, Math.min(BAND, h - i * BAND), Bitmap.Config.ARGB_8888);
      bands[i].setHasAlpha(false);
    }
    doc = Engine.open(w, h);
    if (doc == 0) {
      a.k.toast("Pouca memória para abrir a página.");
      return;
    }
    under = Engine.layerNew(doc);
    bright = Engine.layerNew(doc);
    ink = Engine.layerNew(doc);
    fit();
    render();
  }

  /** The memory of the engine goes back. */
  void close() {
    if (doc != 0) Engine.close(doc);
    doc = 0;
  }

  /** Everything again: the paper, and every stroke on it. */
  void render() {
    if (doc == 0) return;
    int w = getWidth(), h = getHeight();
    try {
      Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(b);
      c.drawColor(0xff0b1118);
      c.save();
      c.translate(ox, oy);
      c.scale(scale, scale);
      c.clipRect(0, 0, Page.W, Page.H);
      Paper.draw(c, page.paper, page.tint, Ink.medium(a));
      c.restore();
      Engine.put(doc, under, b, 0, 0);
      b.recycle();
    } catch (OutOfMemoryError e) {
      Engine.layerClear(doc, under, Paper.back(page.tint));
    }
    Engine.layerClear(doc, bright, 0);
    Engine.layerClear(doc, ink, 0);
    show();
    RectF seen = new RectF(-ox / scale, -oy / scale, (w - ox) / scale, (h - oy) / scale);
    for (Page.Mark m : page.marks) if (RectF.intersects(seen, m.box)) paint(m);
    Engine.compose(doc, 0, 0, w, h);
    view(0, 0, w, h);
  }

  private void show() {
    boolean dark = (page.tint & 3) == 3;
    Engine.show(doc, new int[] {under, 255, 0, Engine.ON, 0, bright, dark ? 90 : 130, dark ? 0 : 1, Engine.ON, 0, ink, 255, 0, Engine.ON, 0}, 3, 0xff0b1118);
  }

  private void view(int l, int t, int r, int b) {
    l = Math.max(0, l);
    t = Math.max(0, t);
    r = Math.min(getWidth(), r);
    b = Math.min(getHeight(), b);
    if (r <= l || b <= t) return;
    for (int i = t / BAND; i <= (b - 1) / BAND && i < bands.length; i++) Engine.view(doc, bands[i], i * BAND, l, Math.max(t, i * BAND), r, Math.min(b, (i + 1) * BAND), same, 1, 0);
    invalidate(l, t, r, b);
  }

  private void changed(int[] b) {
    if (b[2] <= b[0] || b[3] <= b[1]) return;
    Engine.compose(doc, b[0], b[1], b[2], b[3]);
    view(b[0], b[1], b[2], b[3]);
  }

  // ---- Strokes ------------------------------------------------------------------------------------------

  private float[] numbers(int kind, float size) {
    float[] n = pens[kind].clone();
    n[Engine.SIZE] = Math.max(.7f, size * scale);
    n[Engine.GSCALE] = Math.max(.05f, n[Engine.GSCALE] * scale);
    return n;
  }

  private static int seed(float x, float y) {
    return Math.round(x * 16) * 31 + Math.round(y * 16) + 7;
  }

  private int seen(int kind, int color) {
    return kind == Page.MARKER ? color : Paper.seen(color, page.tint);
  }

  /** A stroke that is already in the page. */
  private void paint(Page.Mark m) {
    int n = m.count();
    float[] q = new float[n * 4];
    for (int i = 0; i < q.length; i += 4) {
      q[i] = m.p[i] * scale + ox;
      q[i + 1] = m.p[i + 1] * scale + oy;
      q[i + 2] = m.p[i + 2];
      q[i + 3] = m.p[i + 3];
    }
    Engine.strokeBegin(doc, m.kind == Page.MARKER ? bright : ink, Engine.PAINT, numbers(m.kind, m.size), seen(m.kind, m.color), false, scale / Math.max(.01f, m.zoom), seed(m.p[0], m.p[1]));
    Engine.strokeTo(doc, q, n, box);
    Engine.strokeEnd(doc, true, box);
    Engine.patchFree(doc, Engine.patchEnd(doc));
  }

  /** This part of the page is painted again, and nothing around it. */
  private void mend(RectF r) {
    if (doc == 0) return;
    int l = (int) Math.floor(r.left * scale + ox) - 2, t = (int) Math.floor(r.top * scale + oy) - 2, e = (int) Math.ceil(r.right * scale + ox) + 2, b = (int) Math.ceil(r.bottom * scale + oy) + 2;
    l = Math.max(0, l);
    t = Math.max(0, t);
    e = Math.min(getWidth(), e);
    b = Math.min(getHeight(), b);
    if (e <= l || b <= t) return;
    Engine.selBox(doc, l, t, e, b);
    Engine.eraseAll(doc, bright, box);
    Engine.patchFree(doc, Engine.patchEnd(doc));
    Engine.eraseAll(doc, ink, box);
    Engine.patchFree(doc, Engine.patchEnd(doc));
    RectF q = new RectF((l - ox) / scale, (t - oy) / scale, (e - ox) / scale, (b - oy) / scale);
    for (Page.Mark m : page.marks) if (RectF.intersects(q, m.box)) paint(m);
    Engine.selNone(doc);
    changed(new int[] {l, t, e, b});
  }

  // ---- Undoing ----------------------------------------------------------------------------------------------

  private void done(Step s) {
    if (s == null || s.empty()) return;
    back.addLast(s);
    if (back.size() > 200) back.removeFirst();
    forward.clear();
    page.version++;
    a.did();
  }

  boolean undoes() {
    return !back.isEmpty();
  }

  boolean redoes() {
    return !forward.isEmpty();
  }

  boolean step(boolean undo) {
    stop();
    let();
    LinkedList<Step> from = undo ? back : forward, to = undo ? forward : back;
    if (from.isEmpty()) return false;
    Step s = from.removeLast();
    to.addLast(s);
    page.marks.removeAll(undo ? s.in : s.out);
    page.marks.addAll(undo ? s.out : s.in);
    page.words.removeAll(undo ? s.wordsIn : s.wordsOut);
    page.words.addAll(undo ? s.wordsOut : s.wordsIn);
    page.version++;
    if (s.paper >= 0) {
      page.paper = undo ? s.paperWas : s.paper;
      page.tint = undo ? s.tintWas : s.tint;
      render();
    } else {
      RectF r = null;
      for (List<Page.Mark> l : Arrays.asList(s.in, s.out)) for (Page.Mark m : l) if (r == null) r = new RectF(m.box); else r.union(m.box);
      if (r != null) mend(r);
    }
    invalidate();
    a.did();
    return true;
  }

  void paper(int kind, int tint) {
    if (kind == page.paper && tint == page.tint) return;
    Step s = new Step();
    s.paper = kind;
    s.tint = tint;
    s.paperWas = page.paper;
    s.tintWas = page.tint;
    page.paper = kind;
    page.tint = tint;
    done(s);
    render();
  }

  void wipe() {
    if (page.empty()) return;
    let();
    Step s = new Step();
    s.out.addAll(page.marks);
    s.wordsOut.addAll(page.words);
    page.marks.clear();
    page.words.clear();
    done(s);
    render();
  }

  // ---- The stroke under way ------------------------------------------------------------------------------------

  private boolean live;
  private float[] pts = new float[256], all = new float[1024];
  private int count, total;
  private long t0, touched;
  private int color;
  private float size;
  private int kind;

  private void begin(float x, float y, float force) {
    int tool = a.tool;
    kind = tool == MARK ? Page.MARKER : a.kind;
    color = tool == MARK ? a.markColor : a.color;
    size = tool == MARK ? a.markSize : a.size;
    count = total = 0;
    Engine.strokeBegin(doc, tool == MARK ? bright : ink, Engine.PAINT, numbers(kind, size), seen(kind, color), false, 1, seed((x - ox) / scale, (y - oy) / scale));
    live = true;
    add(x, y, force, 0);
    send();
  }

  private void add(float x, float y, float force, long t) {
    if ((count + 1) * 4 > pts.length) pts = Arrays.copyOf(pts, pts.length * 2);
    if ((total + 1) * 4 > all.length) all = Arrays.copyOf(all, all.length * 2);
    pts[count * 4] = x;
    pts[count * 4 + 1] = y;
    pts[count * 4 + 2] = force;
    pts[count * 4 + 3] = t;
    count++;
    all[total * 4] = (x - ox) / scale;
    all[total * 4 + 1] = (y - oy) / scale;
    all[total * 4 + 2] = force;
    all[total * 4 + 3] = t;
    total++;
  }

  private void send() {
    if (count == 0 || !live) return;
    Engine.strokeTo(doc, pts, count, box);
    count = 0;
    changed(box);
  }

  private void finish(boolean commit) {
    if (!live) return;
    if (commit) send();
    live = false;
    Engine.strokeEnd(doc, commit, box);
    int[] b = box.clone();
    Engine.patchFree(doc, Engine.patchEnd(doc));
    changed(b);
    if (!commit || total == 0) return;
    Page.Mark m = new Page.Mark();
    m.kind = kind;
    m.color = color;
    m.size = size;
    m.zoom = scale;
    m.p = Arrays.copyOf(all, total * 4);
    m.measure();
    // What is all outside of the page was not writing.
    if (!RectF.intersects(m.box, new RectF(0, 0, Page.W, Page.H))) return;
    page.marks.add(m);
    Step s = new Step();
    s.in.add(m);
    done(s);
  }

  // ---- Rubbing out ------------------------------------------------------------------------------------------------

  private float rubX, rubY;
  private boolean rubbing;

  private float reach() {
    return dp(a.rubFine ? 9 : 12) / scale;
  }

  private static float near(float px, float py, float ax, float ay, float bx, float by) {
    float dx = bx - ax, dy = by - ay, f = dx * dx + dy * dy, t = f < 1e-6f ? 0 : Math.max(0, Math.min(1, ((px - ax) * dx + (py - ay) * dy) / f)), x = ax + dx * t - px, y = ay + dy * t - py;
    return x * x + y * y;
  }

  private void rub(float x0, float y0, float x1, float y1) {
    float r = reach();
    RectF way = new RectF(Math.min(x0, x1) - r, Math.min(y0, y1) - r, Math.max(x0, x1) + r, Math.max(y0, y1) + r), hurt = null;
    int n = Math.max(1, (int) Math.ceil(Math.hypot(x1 - x0, y1 - y0) / (r * .7f)));
    List<Page.Mark> gone = new ArrayList<>(), come = new ArrayList<>();
    for (Page.Mark m : page.marks) {
      if (!RectF.intersects(way, m.box)) continue;
      float far = r + m.size / 2;
      far *= far;
      int c = m.count();
      boolean[] cut = new boolean[c];
      boolean any = false;
      for (int i = 0; i < c && (!any || a.rubFine); i++) {
        int j = Math.min(i + 1, c - 1);
        for (int k = 0; k <= n; k++) {
          float px = x0 + (x1 - x0) * k / n, py = y0 + (y1 - y0) * k / n;
          if (near(px, py, m.p[4 * i], m.p[4 * i + 1], m.p[4 * j], m.p[4 * j + 1]) < far) {
            cut[i] = any = true;
            break;
          }
        }
      }
      if (!any) continue;
      gone.add(m);
      if (hurt == null) hurt = new RectF(m.box);
      else hurt.union(m.box);
      if (!a.rubFine) continue;
      // The parts that were not touched stay.
      for (int i = 0; i < c; ) {
        if (cut[i]) {
          i++;
          continue;
        }
        int e = i;
        while (e < c && !cut[e]) e++;
        if (e - i >= 2) {
          Page.Mark q = m.copy();
          q.p = Arrays.copyOfRange(m.p, i * 4, e * 4);
          float t = q.p[3];
          for (int k = 3; k < q.p.length; k += 4) q.p[k] -= t;
          q.measure();
          come.add(q);
        }
        i = e;
      }
    }
    if (gone.isEmpty()) return;
    page.marks.removeAll(gone);
    page.marks.addAll(come);
    for (Page.Mark m : gone) if (!open.in.remove(m)) open.out.add(m);
    open.in.addAll(come);
    mend(hurt);
  }

  // ---- The lasso ------------------------------------------------------------------------------------------------------

  final List<Page.Mark> chosen = new ArrayList<>();
  final List<Page.Words> chosenWords = new ArrayList<>();
  private final Path lasso = new Path();
  private final List<float[]> rope = new ArrayList<>();
  private RectF hold;
  /** 1: being moved. 2: being made larger. */
  private int pulling;
  private float pullX, pullY, moveX, moveY, grow = 1;

  boolean holding() {
    return hold != null;
  }

  /** What was chosen is let go. */
  void let() {
    if (hold == null) return;
    hold = null;
    chosen.clear();
    chosenWords.clear();
    lasso.rewind();
    rope.clear();
    a.letGo();
    invalidate();
  }

  private boolean inside(float x, float y) {
    boolean in = false;
    for (int i = 0, j = rope.size() - 1; i < rope.size(); j = i++) {
      float[] u = rope.get(i), v = rope.get(j);
      if (u[1] > y != v[1] > y && x < (v[0] - u[0]) * (y - u[1]) / (v[1] - u[1]) + u[0]) in = !in;
    }
    return in;
  }

  private void choose() {
    chosen.clear();
    chosenWords.clear();
    for (Page.Mark m : page.marks) {
      int n = m.count(), in = 0;
      for (int i = 0; i < n; i++) if (inside(m.p[4 * i], m.p[4 * i + 1])) in++;
      if (in * 2 > n) chosen.add(m);
    }
    for (Page.Words w : page.words) {
      StaticLayout l = layout(w);
      if (inside(w.x + w.w / 2, w.y + l.getHeight() / 2f)) chosenWords.add(w);
    }
    rope.clear();
    lasso.rewind();
    measure();
    if (hold == null) {
      a.k.toast("Nada dentro do laço");
      invalidate();
      return;
    }
    a.chose();
    invalidate();
  }

  private void measure() {
    hold = null;
    for (Page.Mark m : chosen) if (hold == null) hold = new RectF(m.box); else hold.union(m.box);
    for (Page.Words w : chosenWords) {
      RectF r = new RectF(w.x, w.y, w.x + w.w, w.y + layout(w).getHeight());
      if (hold == null) hold = r;
      else hold.union(r);
    }
  }

  /** What was chosen changes: the old ones go and the new ones come, in a single step. */
  private void replace(List<Page.Mark> marks, List<Page.Words> words) {
    Step s = new Step();
    s.out.addAll(chosen);
    s.wordsOut.addAll(chosenWords);
    s.in.addAll(marks);
    s.wordsIn.addAll(words);
    RectF r = new RectF(hold);
    page.marks.removeAll(chosen);
    page.words.removeAll(chosenWords);
    page.marks.addAll(marks);
    page.words.addAll(words);
    chosen.clear();
    chosenWords.clear();
    chosen.addAll(marks);
    chosenWords.addAll(words);
    measure();
    if (hold != null) r.union(hold);
    done(s);
    mend(r);
    if (hold == null) {
      hold = new RectF();
      let();
    }
    invalidate();
  }

  void remove() {
    if (hold != null) replace(new ArrayList<>(), new ArrayList<>());
  }

  void recolor(int c) {
    List<Page.Mark> m = new ArrayList<>();
    List<Page.Words> w = new ArrayList<>();
    for (Page.Mark x : chosen) {
      Page.Mark y = x.copy();
      if (x.kind != Page.MARKER) y.color = c;
      m.add(y);
    }
    for (Page.Words x : chosenWords) {
      Page.Words y = x.copy();
      y.color = c;
      w.add(y);
    }
    replace(m, w);
  }

  private void transform(float dx, float dy, float f) {
    Matrix t = new Matrix();
    t.setScale(f, f, hold.left, hold.top);
    t.postTranslate(dx, dy);
    List<Page.Mark> m = new ArrayList<>();
    List<Page.Words> w = new ArrayList<>();
    for (Page.Mark x : chosen) {
      Page.Mark y = x.copy();
      y.move(t, f);
      m.add(y);
    }
    for (Page.Words x : chosenWords) {
      Page.Words y = x.copy();
      float[] q = {x.x, x.y};
      t.mapPoints(q);
      y.x = q[0];
      y.y = q[1];
      y.w *= f;
      y.size *= f;
      w.add(y);
    }
    replace(m, w);
  }

  /** Copies of the marks, for another place or another page. */
  static List<Page.Mark> clip = new ArrayList<>();
  static List<Page.Words> clipWords = new ArrayList<>();

  void copy() {
    clip = new ArrayList<>();
    clipWords = new ArrayList<>();
    for (Page.Mark m : chosen) clip.add(m.copy());
    for (Page.Words w : chosenWords) clipWords.add(w.copy());
  }

  void paste() {
    if (clip.isEmpty() && clipWords.isEmpty()) return;
    let();
    Step s = new Step();
    Matrix t = new Matrix();
    t.setTranslate(40, 40);
    for (Page.Mark m : clip) {
      Page.Mark y = m.copy();
      y.move(t, 1);
      s.in.add(y);
    }
    for (Page.Words w : clipWords) {
      Page.Words y = w.copy();
      y.x += 40;
      y.y += 40;
      s.wordsIn.add(y);
    }
    page.marks.addAll(s.in);
    page.words.addAll(s.wordsIn);
    chosen.addAll(s.in);
    chosenWords.addAll(s.wordsIn);
    measure();
    done(s);
    if (hold != null) mend(hold);
    a.chose();
    invalidate();
  }

  // ---- Typed words ---------------------------------------------------------------------------------------------------------

  private StaticLayout layout(Page.Words w) {
    type.setTypeface(Ink.text(a));
    type.setTextSize(w.size);
    type.setColor(Paper.seen(w.color, page.tint));
    return new StaticLayout(w.text, type, Math.max(20, Math.round(w.w)), Layout.Alignment.ALIGN_NORMAL, 1.12f, 0, false);
  }

  Page.Words at(float x, float y) {
    for (int i = page.words.size() - 1; i >= 0; i--) {
      Page.Words w = page.words.get(i);
      if (x > w.x - 14 && x < w.x + w.w + 14 && y > w.y - 14 && y < w.y + layout(w).getHeight() + 14) return w;
    }
    return null;
  }

  /** old: the one that is written again. text empty: it goes. */
  void write(Page.Words old, String text, float x, float y, int color, float size) {
    Step s = new Step();
    if (old != null) {
      s.wordsOut.add(old);
      page.words.remove(old);
    }
    if (!text.isEmpty()) {
      Page.Words w = old == null ? new Page.Words() : old.copy();
      w.text = text;
      w.color = color;
      w.size = size;
      if (old == null) {
        w.x = Math.max(20, Math.min(Page.W - 200, x));
        w.y = Math.max(10, Math.min(Page.H - 60, y - size));
        w.w = Math.max(180, Page.W - w.x - 40);
      }
      s.wordsIn.add(w);
      page.words.add(w);
    }
    done(s);
    invalidate();
  }

  // ---- On the screen ----------------------------------------------------------------------------------------------------------

  private boolean moving;
  private float wasScale, wasX, wasY;

  protected void onDraw(Canvas c) {
    if (moving) {
      c.drawColor(0xff0b1118);
      float f = scale / wasScale;
      c.save();
      c.translate(ox - wasX * f, oy - wasY * f);
      c.scale(f, f);
      for (int i = 0; i < bands.length; i++) c.drawBitmap(bands[i], 0, i * BAND, plain);
      c.restore();
    } else for (int i = 0; i < bands.length; i++) c.drawBitmap(bands[i], 0, i * BAND, null);
    if (live && touched > 0) {
      Meter.add(Meter.STROKE, SystemClock.uptimeMillis() - touched);
      touched = 0;
    }
    c.save();
    c.translate(ox, oy);
    c.scale(scale, scale);
    c.clipRect(0, 0, Page.W, Page.H);
    for (Page.Words w : page.words) {
      if (pulling != 0 && chosenWords.contains(w)) continue;
      c.save();
      c.translate(w.x, w.y);
      layout(w).draw(c);
      c.restore();
    }
    if (hold != null) pulled(c);
    if (!lasso.isEmpty()) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2.2f / scale);
      p.setColor(Ink.INKBLUE);
      p.setPathEffect(new DashPathEffect(new float[] {9 / scale, 6 / scale}, 0));
      c.drawPath(lasso, p);
      p.setPathEffect(null);
    }
    c.restore();
    if (rubbing) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(dp(1.4f));
      p.setColor(0xaa56657a);
      c.drawCircle(rubX, rubY, reach() * scale, p);
    }
  }

  /** What is chosen, where the finger has it now. */
  private void pulled(Canvas c) {
    RectF r = new RectF(hold.left + moveX, hold.top + moveY, hold.left + moveX + hold.width() * grow, hold.top + moveY + hold.height() * grow);
    if (pulling != 0) {
      c.save();
      c.translate(hold.left + moveX, hold.top + moveY);
      c.scale(grow, grow);
      c.translate(-hold.left, -hold.top);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      for (Page.Mark m : chosen) {
        Path q = new Path();
        q.moveTo(m.p[0], m.p[1]);
        for (int i = 1; i < m.count(); i++) q.lineTo(m.p[4 * i], m.p[4 * i + 1]);
        p.setStrokeWidth(m.size * .85f);
        p.setColor(m.kind == Page.MARKER ? m.color & 0xffffff | 0x66000000 : seen(m.kind, m.color));
        c.drawPath(q, p);
      }
      for (Page.Words w : chosenWords) {
        c.save();
        c.translate(w.x, w.y);
        layout(w).draw(c);
        c.restore();
      }
      c.restore();
    }
    float m = 10 / scale;
    r.inset(-m, -m);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(1.8f / scale);
    p.setColor(0xff3a78c8);
    p.setPathEffect(new DashPathEffect(new float[] {8 / scale, 6 / scale}, 0));
    c.drawRoundRect(r, m, m, p);
    p.setPathEffect(null);
    p.setStyle(Paint.Style.FILL);
    c.drawCircle(r.right, r.bottom, dp(9) / scale, p);
    p.setColor(0xffffffff);
    c.drawCircle(r.right, r.bottom, dp(4) / scale, p);
  }

  // ---- The hand ------------------------------------------------------------------------------------------------------------------

  private static final int NONE = 0, DOWN = 1, TWO = 2, MAYBE = 3, REST = 4, GONE = 5;
  private int hand, drawer, other, most;
  private long came, twoAt;
  private float farX, farY, lastX, lastY, travel, atX, atY, thenX, thenY, sizes, midX, midY, dist, firstX, startOx, startOy, startScale;
  private int counted;
  private boolean moved;

  private static boolean pen(MotionEvent e, int i) {
    return e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS;
  }

  private static float len(float x, float y) {
    return (float) Math.sqrt(x * x + y * y);
  }

  private boolean palm(MotionEvent e, int i) {
    return guard && known >= 3 && !pen(e, i) && e.getTouchMajor(i) > Math.max(dp(45), usual * 2.1f);
  }

  private static float force(MotionEvent e, int i, int h) {
    if (!pen(e, i)) return 1;
    float f = h < 0 ? e.getPressure(i) : e.getHistoricalPressure(i, h);
    return f <= 0 ? 1 : Math.min(1, f);
  }

  /** Whatever the hand was doing stops. */
  void stop() {
    end(false);
    hand = hand == NONE ? NONE : GONE;
    settle();
  }

  private void end(boolean commit) {
    finish(commit);
    if (rubbing) {
      rubbing = false;
      Step s = open;
      open = null;
      done(s);
      invalidate();
    }
    if (pulling != 0) {
      int what = pulling;
      float x = moveX, y = moveY, f = grow;
      pulling = 0;
      moveX = moveY = 0;
      grow = 1;
      if (commit && (Math.abs(x) + Math.abs(y) > 1 || f != 1)) transform(x, y, what == 2 ? f : 1);
      else if (hold != null) mendAll();
    }
    if (!rope.isEmpty()) {
      if (commit && rope.size() > 4) {
        lasso.close();
        choose();
      } else {
        rope.clear();
        lasso.rewind();
        invalidate();
      }
    }
  }

  private void mendAll() {
    mend(hold);
    invalidate();
  }

  private void start(MotionEvent e, int i) {
    hand = REST;
    if (penOnly && !pen(e, i)) return;
    float x = e.getX(i), y = e.getY(i), px = (x - ox) / scale, py = (y - oy) / scale;
    drawer = e.getPointerId(i);
    came = t0 = e.getEventTime();
    farX = lastX = x;
    farY = lastY = y;
    travel = sizes = 0;
    counted = 0;
    hand = DOWN;
    if (hold != null) {
      RectF r = new RectF(hold);
      float m = 10 / scale;
      r.inset(-m, -m);
      if (len(px - r.right, py - r.bottom) * scale < dp(26)) pulling = 2;
      else if (r.contains(px, py)) pulling = 1;
      else {
        let();
        if (a.tool != LASSO) hand = REST; // The touch that lets go does not write.
      }
      if (pulling != 0) {
        pullX = px;
        pullY = py;
        // It leaves the page while the finger has it.
        List<Page.Mark> keep = page.marks;
        RectF b = new RectF(hold);
        List<Page.Mark> rest = new ArrayList<>(keep);
        rest.removeAll(chosen);
        lend(rest, keep, b);
        return;
      }
      if (hand == REST) return;
    }
    switch (a.tool) {
      case RUB:
        open = new Step();
        rubbing = true;
        rubX = x;
        rubY = y;
        rub(px, py, px, py);
        invalidate();
        break;
      case LASSO:
        rope.clear();
        lasso.rewind();
        rope.add(new float[] {px, py});
        lasso.moveTo(px, py);
        break;
      case TYPE:
        break;
      default:
        begin(x, y, force(e, i, -1));
    }
  }

  /** Paints a part of the page with only some of its marks, and gives it all of them back. */
  private void lend(List<Page.Mark> some, List<Page.Mark> all, RectF where) {
    List<Page.Mark> kept = new ArrayList<>(all);
    all.clear();
    all.addAll(some);
    mend(where);
    all.clear();
    all.addAll(kept);
    invalidate();
  }

  private void two(MotionEvent e, int i, int j) {
    end(false);
    hand = TWO;
    drawer = e.getPointerId(i);
    other = e.getPointerId(j);
    moved = false;
    twoAt = e.getEventTime();
    firstX = midX = (e.getX(i) + e.getX(j)) / 2;
    midY = (e.getY(i) + e.getY(j)) / 2;
    dist = Math.max(1, len(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
    startOx = ox;
    startOy = oy;
    startScale = scale;
  }

  private void pinch(MotionEvent e) {
    int i = e.findPointerIndex(drawer), j = e.findPointerIndex(other);
    if (i < 0 || j < 0) return;
    float x = (e.getX(i) + e.getX(j)) / 2, y = (e.getY(i) + e.getY(j)) / 2, span = Math.max(1, len(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
    if (!moved) {
      if (len(x - midX, y - midY) <= dp(8) && Math.abs(span - dist) <= dp(10)) return;
      moved = moving = true;
      wasScale = scale;
      wasX = ox;
      wasY = oy;
      midX = x;
      midY = y;
      dist = span;
    }
    float f = Math.max(least() / startScale, Math.min(5 / startScale, span / dist));
    scale = startScale * f;
    ox = x - (midX - startOx) * f;
    oy = y - (midY - startOy) * f;
    lastX = x;
    if (scale > usualScale() * 1.03f) hold();
    invalidate();
  }

  private void settle() {
    if (!moving) return;
    moving = false;
    if (Math.abs(scale / usualScale() - 1) < .06f) scale = usualScale();
    hold();
    render();
  }

  private void arrive(MotionEvent e, int i) {
    if (hand == TWO || hand == MAYBE || hand == GONE || palm(e, i)) return;
    if (hand != DOWN) {
      start(e, i);
      return;
    }
    int first = e.findPointerIndex(drawer);
    if (first < 0 || travel > dp(12)) return;
    float wide = e.getTouchMajor(first), narrow = e.getTouchMajor(i);
    if (guard && narrow > 0 && wide > dp(45) && wide > narrow * 1.7f) {
      end(false); // The side of the hand had come first.
      start(e, i);
      return;
    }
    if (!guard || a.tool > MARK || e.getEventTime() - came < 150) {
      two(e, first, i);
      return;
    }
    hand = MAYBE;
    other = e.getPointerId(i);
    atX = e.getX(first);
    atY = e.getY(first);
    thenX = e.getX(i);
    thenY = e.getY(i);
  }

  private void motion(MotionEvent e) {
    if (hand == TWO) {
      pinch(e);
      return;
    }
    int i = e.findPointerIndex(drawer);
    if (hand == MAYBE) {
      int j = e.findPointerIndex(other);
      if (i < 0 || j < 0) return;
      float u = len(e.getX(i) - atX, e.getY(i) - atY), v = len(e.getX(j) - thenX, e.getY(j) - thenY);
      if (u > dp(7) && v > dp(7)) {
        two(e, i, j);
        return;
      }
      if (Math.max(u, v) < dp(13)) return;
      hand = DOWN;
      if (v > u) {
        // The one that came last is the pen, the other only rests.
        float x = thenX, y = thenY;
        end(false);
        start(e, j);
        if (hand != DOWN) return;
        if (live) {
          finish(false);
          begin(x, y, force(e, j, -1));
        }
        i = j;
      }
    }
    if (hand != DOWN || i < 0) return;
    float ex = e.getX(i), ey = e.getY(i);
    travel = Math.max(travel, len(ex - farX, ey - farY));
    if (palm(e, i) && travel < dp(12) && e.getEventTime() - came < 160) {
      end(false);
      hand = REST;
      return;
    }
    if (e.getTouchMajor(i) > 0) {
      sizes += e.getTouchMajor(i);
      counted++;
    }
    float px = (ex - ox) / scale, py = (ey - oy) / scale;
    if (pulling != 0) {
      if (pulling == 1) {
        moveX = px - pullX;
        moveY = py - pullY;
      } else grow = Math.max(.2f, Math.min(6, (float) (Math.hypot(px - hold.left, py - hold.top) / Math.max(1, Math.hypot(pullX - hold.left, pullY - hold.top)))));
      invalidate();
    } else if (rubbing) {
      rub((rubX - ox) / scale, (rubY - oy) / scale, px, py);
      rubX = ex;
      rubY = ey;
      invalidate();
    } else if (!rope.isEmpty()) {
      if (len(ex - lastX, ey - lastY) > 3) {
        rope.add(new float[] {px, py});
        lasso.lineTo(px, py);
        lastX = ex;
        lastY = ey;
        invalidate();
      }
    } else if (live) {
      for (int h = 0; h < e.getHistorySize(); h++) add(e.getHistoricalX(i, h), e.getHistoricalY(i, h), force(e, i, h), e.getHistoricalEventTime(h) - t0);
      add(ex, ey, force(e, i, -1), e.getEventTime() - t0);
      send();
      touched = e.getEventTime();
    }
  }

  private void lift(MotionEvent e, int i) {
    if (a.tool == TYPE && pulling == 0 && hand == DOWN) {
      if (travel < dp(10)) a.type((e.getX(i) - ox) / scale, (e.getY(i) - oy) / scale);
      return;
    }
    boolean wrote = live;
    if (live) add(e.getX(i), e.getY(i), force(e, i, -1), e.getEventTime() - t0);
    end(true);
    if (wrote && counted > 3 && !pen(e, i)) {
      float wide = sizes / counted;
      usual = known == 0 ? wide : usual + (wide - usual) * Math.max(.1f, 1f / (known + 1));
      known = Math.min(known + 1, 1000);
    }
  }

  private void leave(MotionEvent e, int i) {
    int id = e.getPointerId(i);
    if (hand == TWO && (id == drawer || id == other)) {
      boolean flat = Math.abs(startScale - usualScale()) < .03f && Math.abs(scale / startScale - 1) < .14f;
      if (!moved && most == 2 && e.getEventTime() - twoAt < 300) a.step(true);
      else if (moved && flat && Math.abs(lastX - firstX) > getWidth() * .2f) {
        // Two fingers to the side: another page.
        int by = lastX < firstX ? 1 : -1;
        moving = false;
        scale = startScale;
        ox = startOx;
        oy = startOy;
        if (!a.turn(by)) render();
      } else settle();
      hand = GONE;
    } else if (hand == DOWN && id == drawer) {
      lift(e, i);
      hand = REST;
    } else if (hand == MAYBE) {
      if (id == drawer) {
        lift(e, i);
        hand = REST;
      } else if (id == other) hand = DOWN;
    }
  }

  private long threeAt;

  public boolean onTouchEvent(MotionEvent e) {
    if (doc == 0) return true;
    int act = e.getActionMasked(), i = e.getActionIndex();
    try {
      switch (act) {
        case MotionEvent.ACTION_DOWN:
          most = 1;
          came = e.getEventTime();
          a.touched();
          hand = REST;
          if (!palm(e, i)) start(e, i);
          break;
        case MotionEvent.ACTION_POINTER_DOWN:
          most = Math.max(most, e.getPointerCount());
          if (e.getPointerCount() == 3 && hand == TWO && !moved) {
            threeAt = e.getEventTime();
            hand = GONE;
          } else arrive(e, i);
          break;
        case MotionEvent.ACTION_MOVE:
          motion(e);
          break;
        case MotionEvent.ACTION_POINTER_UP:
          leave(e, i);
          break;
        case MotionEvent.ACTION_UP:
          leave(e, i);
          if (most == 3 && threeAt > 0 && e.getEventTime() - threeAt < 320) a.step(false);
          threeAt = 0;
          end(false);
          hand = NONE;
          break;
        case MotionEvent.ACTION_CANCEL:
          end(false);
          settle();
          hand = NONE;
          break;
      }
    } catch (OutOfMemoryError err) {
      hand = GONE;
      a.k.toast("Pouca memória agora. A página foi guardada.");
      a.save(null);
    }
    return true;
  }
}
