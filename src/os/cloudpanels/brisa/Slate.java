package os.cloudpanels.brisa;

import android.graphics.*;
import android.os.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.reader.Meter;

/**
 * The sheet on the screen, and the hand over it. One finger or the pen draws; two move, turn and bring
 * it near; a hand that rests on it does nothing. The engine paints the bitmaps that this view shows.
 */
final class Slate extends View {
  /** Something else that takes the finger for a while: choosing, moving, adjusting. In points of the drawing. */
  interface Mode {
    void down(float x, float y);

    void move(float x, float y);

    void up(float x, float y);

    void cancel();

    void draw(Canvas c);

    /** The way it ends when he goes to do something else. */
    void close();
  }

  private static final int BAND = 128;
  final Atelier a;
  Work d;
  Mode mode;
  /** From the drawing to the screen, and back. */
  final Matrix to = new Matrix(), from = new Matrix();
  private final float[] inverse = new float[9], pair = new float[2];
  float zoom = 1, turn;
  boolean flip;
  private Bitmap[] bands = {};
  private final Paint plain = new Paint(Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final int[] box = new int[4];
  private final Rect area = new Rect();
  private final RectF space = new RectF();
  private final Handler handler = new Handler();

  // The stroke.
  private boolean live;
  private float[] points = new float[4 * 64];
  private int count, strokes;
  private long t0;
  private int tool;
  /** All the points of the stroke, to see what shape it wanted to be. */
  private final ArrayList<float[]> trace = new ArrayList<>();
  Form form;
  /** The shape that is still wet, after the finger is gone. */
  boolean waiting;
  private float[] formAt;
  Guide guide;

  // Settings, kept by Atelier.
  boolean penOnly, guard = true, holdPick = true, holdShape = true;
  /** The sheet is changing its size: nobody looks at it meanwhile. */
  boolean frozen;
  float usual;
  int known;

  Slate(Atelier a, Work d) {
    super(a);
    this.a = a;
    this.d = d;
    guide = new Guide(this);
    setFocusable(true);
    setContentDescription("Folha de desenho");
    to.reset();
  }

  int dp(float n) {
    return a.k.dp(n);
  }

  // ---- Where the sheet is ----------------------------------------------------------------------

  void fit() {
    fit(dp(8));
  }

  /** The whole sheet, between the bars. */
  void fit(int margin) {
    if (getWidth() == 0 || getHeight() == 0 || d == null) return;
    int top = a.head(), room = getHeight() - top - a.foot();
    float s = Math.min((getWidth() - 2 * margin) / (float) d.w, (room - 2 * margin) / (float) d.h);
    to.setScale(flip ? -s : s, s);
    to.postTranslate((getWidth() - (flip ? -1 : 1) * d.w * s) / 2, top + (room - d.h * s) / 2);
    placed();
    render();
  }

  /** The matrix changed. */
  private void placed() {
    to.invert(from);
    from.getValues(inverse);
    float[] v = new float[9];
    to.getValues(v);
    zoom = (float) Math.hypot(v[0], v[3]);
    turn = (float) Math.toDegrees(Math.atan2(v[3], v[0] * (flip ? -1 : 1)));
    if (flip) turn = -(float) Math.toDegrees(Math.atan2(-v[3], -v[0]));
    a.moved();
  }

  void mirror() {
    flip = !flip;
    to.postScale(-1, 1, getWidth() / 2f, 0);
    placed();
    render();
  }

  /** What part of the drawing is a point of the screen. */
  float[] at(float x, float y) {
    pair[0] = x;
    pair[1] = y;
    from.mapPoints(pair);
    return pair;
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    int n = (h + BAND - 1) / BAND;
    bands = new Bitmap[w > 0 && h > 0 ? n : 0];
    for (int i = 0; i < bands.length; i++) {
      bands[i] = Bitmap.createBitmap(w, Math.min(BAND, h - i * BAND), Bitmap.Config.ARGB_8888);
      bands[i].setHasAlpha(false);
    }
    if (ow > 0 && oh > 0) {
      // The same part stays in the middle.
      to.postTranslate((w - ow) / 2f, (h - oh) / 2f);
      placed();
      if (Math.abs(w - ow) > w / 4) fit();
      else render();
    } else fit();
  }

  /** Paints the whole screen again. */
  void render() {
    render(0, 0, getWidth(), getHeight());
  }

  private void render(int l, int t, int r, int b) {
    if (d == null || d.doc == 0 || frozen) return;
    l = Math.max(0, l);
    t = Math.max(0, t);
    r = Math.min(getWidth(), r);
    b = Math.min(getHeight(), b);
    if (r <= l || b <= t) return;
    for (int i = t / BAND; i <= (b - 1) / BAND && i < bands.length; i++) Engine.view(d.doc, bands[i], i * BAND, l, Math.max(t, i * BAND), r, Math.min(b, (i + 1) * BAND), inverse, zoom, 0);
    invalidate(l, t, r, b);
  }

  /** This part of the drawing changed. */
  void changed(int[] b) {
    if (b[2] <= b[0] || b[3] <= b[1] || frozen) return;
    Engine.compose(d.doc, b[0], b[1], b[2], b[3]);
    shown(b);
  }

  /** The same, when it was put together already. */
  void shown(int[] b) {
    space.set(b[0], b[1], b[2], b[3]);
    to.mapRect(space);
    int more = zoom < .5f ? 4 : 2;
    render((int) Math.floor(space.left) - more, (int) Math.floor(space.top) - more, (int) Math.ceil(space.right) + more, (int) Math.ceil(space.bottom) + more);
  }

  void all() {
    if (frozen) return;
    d.refresh();
    render();
  }

  // ---- Drawing on the screen ------------------------------------------------------------------------

  /** While it moves: a small copy of the sheet, and the screen as it was, both moved by the tablet's own hand. */
  private Bitmap copy;
  private final Matrix was = new Matrix(), move = new Matrix(), fitted = new Matrix();
  private boolean moving;

  private void hold() {
    if (moving) return;
    float k = Math.min(1, 900f / Math.max(d.w, d.h));
    int w = Math.max(1, Math.round(d.w * k)), h = Math.max(1, Math.round(d.h * k));
    try {
      if (copy == null || copy.getWidth() != w || copy.getHeight() != h) copy = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Engine.shrink(d.doc, 0, copy);
      if (d.paper) copy.setHasAlpha(false);
    } catch (OutOfMemoryError e) {
      copy = null;
    }
    was.set(to);
    moving = true;
  }

  private void settle() {
    if (!moving) return;
    moving = false;
    render();
  }

  protected void onDraw(Canvas c) {
    if (moving) {
      c.drawColor(0xff121a23);
      if (copy != null) {
        fitted.setScale(d.w / (float) copy.getWidth(), d.h / (float) copy.getHeight());
        fitted.postConcat(to);
        c.drawBitmap(copy, fitted, plain);
      }
      Matrix back = new Matrix();
      was.invert(back);
      move.set(back);
      move.postConcat(to);
      c.save();
      c.concat(move);
      for (int i = 0; i < bands.length; i++) c.drawBitmap(bands[i], 0, i * BAND, plain);
      c.restore();
    } else for (int i = 0; i < bands.length; i++) c.drawBitmap(bands[i], 0, i * BAND, null);
    if (live && touched > 0) {
      Meter.add(Meter.STROKE, SystemClock.uptimeMillis() - touched);
      touched = 0;
    }
    guide.draw(c);
    if (mode != null) mode.draw(c);
    if (waiting && form != null && a.shaping) form.draw(this, c, line);
    if (source != null) ring(c);
    if (picking) loupe(c);
  }

  // ---- The colour under the finger --------------------------------------------------------------------

  private boolean picking;
  private float pickX, pickY;
  private int found;

  private void look(float x, float y) {
    pickX = x;
    pickY = y;
    float[] p = at(x, y);
    int c = Engine.pick(d.doc, (int) p[0], (int) p[1], 0);
    if (c >>> 24 != 0) found = c | 0xff000000;
    invalidate();
  }

  private void loupe(Canvas c) {
    float r = dp(58), y = Math.max(r + dp(8), pickY - dp(66)), x = Math.max(r + dp(8), Math.min(getWidth() - r - dp(8), pickX));
    line.setStyle(Paint.Style.STROKE);
    line.setStrokeWidth(dp(20));
    space.set(x - r + dp(11), y - r + dp(11), x + r - dp(11), y + r - dp(11));
    line.setColor(found);
    c.drawArc(space, 180, 180, false, line);
    line.setColor(a.colorBefore);
    c.drawArc(space, 0, 180, false, line);
    line.setStrokeWidth(dp(3));
    line.setColor(0xffffffff);
    c.drawCircle(x, y, r, line);
    line.setColor(0x66000000);
    line.setStrokeWidth(dp(1));
    c.drawCircle(x, y, r + dp(2), line);
    c.drawCircle(x, y, r - dp(21), line);
    line.setColor(0xffffffff);
    c.drawCircle(pickX, pickY, dp(3), line);
  }

  /** With one finger down, the colour under it is taken until it goes up. */
  boolean picker;

  /** Where the brush copies from, in points of the drawing. Null: it does not copy. */
  float[] source;
  private boolean ringing;
  private float[] sourceNow, farOff;

  private void ring(Canvas c) {
    float[] v = (sourceNow != null ? sourceNow : source).clone();
    to.mapPoints(v);
    line.setStyle(Paint.Style.STROKE);
    line.setStrokeWidth(dp(4));
    line.setColor(0x77000000);
    c.drawCircle(v[0], v[1], dp(18), line);
    line.setStrokeWidth(dp(2));
    line.setColor(0xffffffff);
    c.drawCircle(v[0], v[1], dp(18), line);
    line.setColor(Ink.WARM);
    c.drawCircle(v[0], v[1], dp(3), line);
  }

  // ---- Strokes ------------------------------------------------------------------------------------------

  /** The wet shape, or whatever was still open, dries now. */
  void dry() {
    if (!waiting) return;
    waiting = false;
    form = null;
    a.shaping = false;
    finish(true);
    a.formGone();
  }

  private void begin(float x, float y, float p) {
    Work.Layer l = d.now();
    count = 0;
    trace.clear();
    strokes++;
    tool = a.tool;
    Brush b = a.brush();
    float[] n = b.numbers(d.scale());
    boolean mask = l.target() == l.mask;
    int color = a.color;
    if (mask) {
      int g = (Color.red(color) * 77 + Color.green(color) * 151 + Color.blue(color) * 28) >> 8;
      color = Color.rgb(g, g, g);
    }
    int as = tool == Atelier.SMUDGE ? Engine.SMUDGE : tool == Atelier.ERASER ? Engine.ERASE : a.revealing ? Engine.REVEAL : Engine.PAINT;
    if (as == Engine.ERASE && mask) {
      as = Engine.PAINT; // On a mask, rubbing out is hiding.
      color = Color.BLACK;
    }
    if (as == Engine.SMUDGE) n[Engine.OPACITY] = .35f + .63f * b.strength;
    if (as == Engine.ERASE) n[Engine.BLEND] = 0;
    guide.mirror(d);
    Engine.strokeBegin(d.doc, l.target(), as, n, color, l.lock && !mask, 1 / Math.max(.01f, zoom), 7919 * strokes + 13);
    live = true;
    guide.first(x, y);
    add(x, y, p, 0);
    send();
  }

  private void add(float x, float y, float p, long t) {
    if ((count + 1) * 4 > points.length) points = Arrays.copyOf(points, points.length * 2);
    pair[0] = x;
    pair[1] = y;
    if (trace.size() < 6000) trace.add(new float[] {x, y});
    guide.snap(pair);
    points[count * 4] = pair[0];
    points[count * 4 + 1] = pair[1];
    points[count * 4 + 2] = p;
    points[count * 4 + 3] = t;
    count++;
  }

  private void send() {
    if (count == 0) return;
    if (guide.undecided()) return; // It is not clear yet along which line it goes.
    Engine.strokeTo(d.doc, points, count, box);
    count = 0;
    changed(box);
  }

  /** The stroke ends: it dries into the layer, or it never happened. */
  private void finish(boolean commit) {
    handler.removeCallbacks(still);
    if (!live) return;
    if (commit && count > 0) {
      guide.decide();
      send();
    }
    live = false;
    form = null;
    Work.Layer l = d.now();
    boolean mask = l.target() == l.mask;
    Engine.strokeEnd(d.doc, commit, box);
    int[] b = box.clone();
    boolean did = commit && d.patched(l, mask);
    if (!commit) Engine.patchFree(d.doc, Engine.patchEnd(d.doc));
    changed(b);
    if (did) a.did();
  }

  /** Whatever is on its way stops here. commit: what is on the sheet stays. */
  void stop(boolean commit) {
    if (waiting) {
      if (commit) dry();
      else {
        waiting = false;
        a.shaping = false;
        finish(false);
        a.formGone();
      }
    } else finish(commit);
    picking = false;
    hand = hand == NONE ? NONE : GONE;
    settle();
  }

  // ---- Shapes that become themselves when the finger waits ----------------------------------------------------

  private final Runnable still = this::still;
  private float restX, restY;

  private void still() {
    if (hand != DRAW && hand != MAYBE) return;
    if (travel < dp(9)) {
      if (!holdPick || mode != null || picker || a.revealing) return;
      finish(false);
      picking = true;
      a.colorBefore = a.color;
      found = a.color;
      performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
      look(farX, farY);
      return;
    }
    if (!live || !holdShape || form != null || tool == Atelier.SMUDGE || trace.size() < 6) return;
    Form f = Form.of(trace, dp(14) / zoom);
    if (f == null) return;
    form = f;
    formAt = at(lastX, lastY).clone();
    performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    redraw();
    a.formed(f.name());
  }

  /** The shape as it is now, with the brush in use. */
  void redraw() {
    if (form == null) return;
    float[] p = form.path(Math.max(1f, .7f / zoom));
    Engine.strokePath(d.doc, p, p.length / 4, box);
    count = 0;
    changed(box);
    invalidate();
  }

  // ---- Who touches the sheet -----------------------------------------------------------------------------------

  /** DRAW: one pointer draws. TWO: the sheet moves. MAYBE: a second one came, not clear for what. GONE: nothing more until all are up. */
  private static final int NONE = 0, DRAW = 1, TWO = 2, MAYBE = 3, REST = 4, GONE = 5, MORE = 6;
  private int hand = NONE, drawer = -1, other = -1, most;
  private long came, twoAt, touched;
  private float farX, farY, lastX, lastY, travel, atX, atY, thenX, thenY, sizes, midX, midY, dist, angle, startDist;
  private int counted;
  private boolean moved, perfect;
  private final Matrix grip = new Matrix();

  private static float len(float x, float y) {
    return (float) Math.sqrt(x * x + y * y);
  }

  private void two(MotionEvent e, int i, int j) {
    if (mode != null && hand == DRAW) mode.cancel();
    finish(false);
    picking = false;
    hand = TWO;
    drawer = e.getPointerId(i);
    other = e.getPointerId(j);
    moved = false;
    twoAt = e.getEventTime();
    midX = (e.getX(i) + e.getX(j)) / 2;
    midY = (e.getY(i) + e.getY(j)) / 2;
    dist = startDist = Math.max(1, len(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
    angle = (float) Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i));
    grip.set(to);
  }

  private void pinch(MotionEvent e) {
    int i = e.findPointerIndex(drawer), j = e.findPointerIndex(other);
    if (i < 0 || j < 0) return;
    float x = (e.getX(i) + e.getX(j)) / 2, y = (e.getY(i) + e.getY(j)) / 2, span = Math.max(1, len(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
    if (!moved) {
      if (len(x - midX, y - midY) <= dp(8) && Math.abs(span - dist) <= dp(10)) return;
      moved = true;
      hold();
      // From here on, so that it does not jump.
      midX = x;
      midY = y;
      dist = span;
      angle = (float) Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i));
    }
    float s = span / dist, now = (float) Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i));
    float[] v = new float[9];
    grip.getValues(v);
    float z = (float) Math.hypot(v[0], v[3]), least = Math.min(.12f, fitZoom() * .4f), most = 32;
    s = Math.max(least / z, Math.min(most / z, s));
    float deg = (float) Math.toDegrees(now - angle);
    // Straight again, when it is nearly so.
    float whole = turnOf(v) + deg, near = Math.round(whole / 90) * 90;
    if (Math.abs(whole - near) < 5) deg += near - whole;
    to.set(grip);
    to.postTranslate(-midX, -midY);
    to.postScale(s, s);
    to.postRotate(deg);
    to.postTranslate(x, y);
    // It never leaves the screen for good.
    space.set(0, 0, d.w, d.h);
    to.mapRect(space);
    float m = dp(60);
    to.postTranslate(space.right < m ? m - space.right : space.left > getWidth() - m ? getWidth() - m - space.left : 0, space.bottom < m ? m - space.bottom : space.top > getHeight() - m ? getHeight() - m - space.top : 0);
    placed();
    invalidate();
  }

  private float turnOf(float[] v) {
    return (float) Math.toDegrees(flip ? Math.atan2(v[3], v[0]) - Math.PI : Math.atan2(v[3], v[0]));
  }

  private float fitZoom() {
    return Math.min((getWidth() - dp(16)) / (float) d.w, (getHeight() - a.head() - a.foot() - dp(16)) / (float) d.h);
  }

  private static boolean pen(MotionEvent e, int i) {
    return e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS;
  }

  /** Much wider than what draws here: the side of the hand. Only once that is known. */
  private boolean palm(MotionEvent e, int i) {
    return guard && known >= 3 && !pen(e, i) && e.getTouchMajor(i) > Math.max(dp(45), usual * 2.1f);
  }

  private float pressure(MotionEvent e, int i, int h) {
    if (!pen(e, i)) return 1;
    float p = h < 0 ? e.getPressure(i) : e.getHistoricalPressure(i, h);
    return p <= 0 ? 1 : Math.min(1, p);
  }

  /** Pointer i starts to draw. */
  private void start(MotionEvent e, int i) {
    hand = REST;
    if (penOnly && !pen(e, i)) return;
    float[] p = at(e.getX(i), e.getY(i));
    float x = p[0], y = p[1];
    drawer = e.getPointerId(i);
    came = e.getEventTime();
    t0 = came;
    farX = lastX = restX = e.getX(i);
    farY = lastY = restY = e.getY(i);
    travel = sizes = 0;
    counted = 0;
    if (picker) {
      hand = DRAW;
      picking = true;
      found = a.color;
      a.colorBefore = a.color;
      look(farX, farY);
      return;
    }
    if (mode != null) {
      hand = DRAW;
      mode.down(x, y);
      return;
    }
    if (waiting) {
      if (a.shaping && form.grab(x, y, dp(26) / zoom)) {
        hand = DRAW;
        return;
      }
      dry();
      if (a.wasShaping) { // The touch that ends the editing does not draw.
        a.wasShaping = false;
        return;
      }
    }
    if (source != null && Math.hypot(x - source[0], y - source[1]) * zoom < dp(26)) {
      hand = DRAW;
      ringing = true;
      return;
    }
    String no = a.forbidden();
    if (no != null) {
      a.k.toast(no);
      return;
    }
    hand = DRAW;
    if (source != null) {
      Engine.cloneFrom(d.doc, d.now().target(), Math.round(source[0] - x), Math.round(source[1] - y));
      sourceNow = source.clone();
      farOff = new float[] {source[0] - x, source[1] - y};
    }
    begin(x, y, pressure(e, i, -1));
    handler.removeCallbacks(still);
    handler.postDelayed(still, 520);
  }

  private void arrive(MotionEvent e, int i) {
    if (hand == TWO || hand == MAYBE || hand == GONE || palm(e, i)) return;
    if (hand == DRAW && form != null && !waiting) {
      // A second finger makes the shape perfect: a circle, a square, a straight angle.
      perfect = true;
      form.perfect();
      redraw();
      a.formed(form.name());
      return;
    }
    if (hand != DRAW) {
      start(e, i); // The hand was resting already, and now comes the pen.
      return;
    }
    int first = e.findPointerIndex(drawer);
    if (first < 0) return;
    if (!guard || mode != null) {
      two(e, first, i);
      return;
    }
    if (travel > dp(12)) return; // A stroke under way goes on, whatever else touches the sheet.
    float wide = e.getTouchMajor(first), narrow = e.getTouchMajor(i);
    if (narrow > 0 && wide > dp(45) && wide > narrow * 1.7f) {
      finish(false); // The side of the hand had come first.
      start(e, i);
      return;
    }
    if (e.getEventTime() - came < 150) {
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
      int k = e.findPointerIndex(other);
      if (i < 0 || k < 0) return;
      float p = len(e.getX(i) - atX, e.getY(i) - atY), q = len(e.getX(k) - thenX, e.getY(k) - thenY);
      if (p > dp(7) && q > dp(7)) {
        two(e, i, k);
        return;
      }
      if (Math.max(p, q) < dp(13)) return;
      hand = DRAW;
      if (q > p) {
        // The one that came last is the pen. The other one only rests.
        finish(false);
        float x = thenX, y = thenY;
        start(e, k);
        if (hand != DRAW) return;
        if (live) {
          finish(false);
          float[] w = at(x, y);
          begin(w[0], w[1], pressure(e, k, -1));
        }
        i = k;
      }
    }
    if (hand != DRAW || i < 0) return;
    float ex = e.getX(i), ey = e.getY(i);
    travel = Math.max(travel, len(ex - farX, ey - farY));
    lastX = ex;
    lastY = ey;
    if (picking) {
      look(ex, ey);
      return;
    }
    if (ringing) {
      float[] p = at(ex, ey);
      source = new float[] {p[0], p[1]};
      invalidate();
      return;
    }
    float wide = e.getTouchMajor(i);
    if (mode == null && palm(e, i) && travel < dp(12) && e.getEventTime() - came < 160) {
      finish(false); // A hand landing: it starts small and spreads.
      hand = REST;
      return;
    }
    if (wide > 0) {
      sizes += wide;
      counted++;
    }
    if (mode != null) {
      for (int h = 0; h < e.getHistorySize(); h++) {
        float[] p = at(e.getHistoricalX(i, h), e.getHistoricalY(i, h));
        mode.move(p[0], p[1]);
      }
      float[] p = at(ex, ey);
      mode.move(p[0], p[1]);
      return;
    }
    if (waiting) {
      float[] p = at(ex, ey);
      form.drag(p[0], p[1]);
      redraw();
      return;
    }
    if (!live) return;
    if (form != null) {
      float[] p = at(ex, ey);
      form.follow(formAt[0], formAt[1], p[0], p[1], perfect);
      redraw();
      return;
    }
    for (int h = 0; h < e.getHistorySize(); h++) {
      float[] p = at(e.getHistoricalX(i, h), e.getHistoricalY(i, h));
      add(p[0], p[1], pressure(e, i, h), e.getHistoricalEventTime(h) - t0);
    }
    float[] p = at(ex, ey);
    if (sourceNow != null) {
      sourceNow[0] = p[0] + farOff[0];
      sourceNow[1] = p[1] + farOff[1];
      invalidate();
    }
    add(p[0], p[1], pressure(e, i, -1), e.getEventTime() - t0);
    send();
    touched = e.getEventTime();
    if (len(ex - restX, ey - restY) > dp(6)) {
      restX = ex;
      restY = ey;
      handler.removeCallbacks(still);
      handler.postDelayed(still, 520);
    }
  }

  /** The one that was drawing goes up. */
  private void lift(MotionEvent e, int i) {
    handler.removeCallbacks(still);
    float[] p = at(e.getX(i), e.getY(i));
    if (sourceNow != null) {
      sourceNow = null; // The ring waits where it was.
      invalidate();
    }
    if (ringing) {
      ringing = false;
      return;
    }
    if (picking) {
      picking = false;
      picker = false;
      a.picked(found);
      invalidate();
      return;
    }
    if (mode != null) {
      mode.up(p[0], p[1]);
      return;
    }
    if (waiting) {
      form.drop();
      invalidate();
      return;
    }
    if (!live) return;
    if (form != null) {
      waiting = true; // Wet until something else is done, so that it can be put right.
      a.formReady();
      return;
    }
    add(p[0], p[1], pressure(e, i, -1), e.getEventTime() - t0);
    finish(true);
    if (counted > 3 && !pen(e, i)) {
      float wide = sizes / counted;
      usual = known == 0 ? wide : usual + (wide - usual) * Math.max(.1f, 1f / (known + 1));
      known = Math.min(known + 1, 1000);
    }
  }

  private void leave(MotionEvent e, int i) {
    int id = e.getPointerId(i);
    if (hand == TWO && (id == drawer || id == other)) {
      if (!moved && most == 2 && e.getEventTime() - twoAt < 300) a.step(true);
      else if (moved && e.getEventTime() - twoAt < 260 && dist < startDist * 1.4f && zoomed(e)) fit();
      settle();
      hand = GONE;
    } else if (hand == DRAW && id == drawer) {
      lift(e, i);
      hand = REST;
    } else if (hand == MAYBE) {
      if (id == drawer) {
        lift(e, i);
        hand = REST;
      } else if (id == other) hand = DRAW;
    }
  }

  /** A quick pinch, all closed: the whole sheet again. */
  private boolean zoomed(MotionEvent e) {
    int i = e.findPointerIndex(drawer), j = e.findPointerIndex(other);
    return i >= 0 && j >= 0 && len(e.getX(i) - e.getX(j), e.getY(i) - e.getY(j)) < startDist * .62f;
  }

  // Three and four fingers.
  private long threeAt;
  private float threeY, threeX;
  private boolean threeMoved;

  private float mean(MotionEvent e, boolean x) {
    float s = 0;
    for (int i = 0; i < e.getPointerCount(); i++) s += x ? e.getX(i) : e.getY(i);
    return s / e.getPointerCount();
  }

  /** True: it was for more than two fingers. */
  private boolean many(MotionEvent e) {
    int act = e.getActionMasked(), n = e.getPointerCount();
    if (act == MotionEvent.ACTION_POINTER_DOWN && n >= 3) {
      boolean wide = false;
      for (int i = 0; i < n; i++) wide |= palm(e, i);
      if (hand == DRAW && travel > dp(12) || wide || e.getEventTime() - came > 500 && hand != MORE) return false;
      if (hand != MORE) {
        if (mode != null && hand == DRAW) mode.cancel();
        finish(false);
        settle();
        threeAt = e.getEventTime();
        threeMoved = false;
      }
      hand = MORE;
      threeX = mean(e, true);
      threeY = mean(e, false);
      return true;
    }
    if (hand != MORE) return false;
    if (act == MotionEvent.ACTION_MOVE && n == most) {
      float dx = mean(e, true) - threeX, dy = mean(e, false) - threeY;
      if (!threeMoved && dy > dp(46) && Math.abs(dx) < dy) {
        threeMoved = true;
        a.clipboard();
      } else if (!threeMoved && Math.abs(dx) > dp(40)) threeMoved = true;
      if (Math.abs(dx) > dp(60) && Math.abs(dx) > Math.abs(dy) * 1.5f) scrub(dx);
    }
    if (act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_UP) {
      if (!threeMoved && e.getEventTime() - threeAt < 420 && most > 0) {
        if (most == 3) a.step(false);
        else if (most >= 4) a.alone();
        most = 0;
      }
      if (act == MotionEvent.ACTION_UP) hand = NONE;
    }
    return true;
  }

  private int sweeps;
  private float sweep;

  /** Three fingers rubbing from side to side: the layer is wiped. */
  private void scrub(float dx) {
    if (sweeps == 0 || Math.signum(dx) != Math.signum(sweep)) {
      sweep = dx;
      sweeps++;
      if (sweeps == 3) {
        sweeps = -100;
        a.wipe();
      }
    }
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (d == null || d.doc == 0 || frozen) return true;
    int act = e.getActionMasked();
    try {
      int i = e.getActionIndex();
      if (act == MotionEvent.ACTION_DOWN) {
        most = 1;
        sweeps = 0;
        came = e.getEventTime();
        perfect = false;
        a.touched();
      }
      most = most == 0 ? 0 : Math.max(most, e.getPointerCount());
      if (many(e)) return true;
      switch (act) {
        case MotionEvent.ACTION_DOWN:
          hand = REST;
          if (!palm(e, i)) start(e, i);
          break;
        case MotionEvent.ACTION_POINTER_DOWN:
          arrive(e, i);
          break;
        case MotionEvent.ACTION_MOVE:
          motion(e);
          break;
        case MotionEvent.ACTION_POINTER_UP:
          leave(e, i);
          break;
        case MotionEvent.ACTION_UP:
          leave(e, i);
          if (!waiting) finish(false);
          hand = NONE;
          break;
        case MotionEvent.ACTION_CANCEL:
          if (mode != null) mode.cancel();
          if (!waiting) finish(false);
          picking = false;
          settle();
          hand = NONE;
          break;
      }
    } catch (OutOfMemoryError err) {
      live = false;
      Engine.strokeEnd(d.doc, false, box);
      d.forget();
      hand = GONE;
      a.k.toast("Pouca memória. Junte camadas ou use uma folha menor.");
    }
    return true;
  }
}
