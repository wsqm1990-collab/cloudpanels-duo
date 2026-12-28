package os.cloudpanels.brisa;

import android.graphics.*;
import android.os.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.Meter;
import os.cloudpanels.cloude.Hand;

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
  boolean penOnly, holdPick = true, holdShape = true;
  /** The sheet is changing its size: nobody looks at it meanwhile. */
  boolean frozen;
  /** Who is on the sheet: the pen, the fingers or the side of the hand. */
  final Hand hand;

  Slate(Atelier a, Work d) {
    super(a);
    this.a = a;
    this.d = d;
    guide = new Guide(this);
    hand = new Hand(new Fingers(), a.k.density);
    setFocusable(true);
    setContentDescription(T.s("Drawing canvas"));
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
    busy = false;
    hand.stop();
    settle();
  }

  // ---- Shapes that become themselves when the finger waits ----------------------------------------------------

  private final Runnable still = this::still;
  private float restX, restY;

  private void still() {
    if (!busy) return;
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

  /** One of them is doing something on the sheet. */
  private boolean busy;
  private long touched;
  private float farX, farY, lastX, lastY, travel, midX, midY, dist, angle, startDist;
  private boolean perfect;
  private final Matrix grip = new Matrix();

  private static float len(float x, float y) {
    return (float) Math.sqrt(x * x + y * y);
  }

  private void grip(MotionEvent e, int i, int j) {
    hold();
    midX = (e.getX(i) + e.getX(j)) / 2;
    midY = (e.getY(i) + e.getY(j)) / 2;
    dist = startDist = Math.max(1, len(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
    angle = (float) Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i));
    grip.set(to);
  }

  private void pinch(MotionEvent e, int i, int j) {
    float x = (e.getX(i) + e.getX(j)) / 2, y = (e.getY(i) + e.getY(j)) / 2, span = Math.max(1, len(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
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

  private float pressure(MotionEvent e, int i, int h) {
    if (!pen(e, i)) return 1;
    float p = h < 0 ? e.getPressure(i) : e.getHistoricalPressure(i, h);
    return p <= 0 ? 1 : Math.min(1, p);
  }

  /** Pointer i starts to draw, at sx, sy. False: it does not. */
  private boolean start(MotionEvent e, int i, float sx, float sy, long time) {
    busy = false;
    if (penOnly && !pen(e, i)) return false;
    float[] p = at(sx, sy);
    float x = p[0], y = p[1];
    t0 = time;
    farX = lastX = restX = sx;
    farY = lastY = restY = sy;
    travel = 0;
    if (picker) {
      picking = true;
      found = a.color;
      a.colorBefore = a.color;
      look(farX, farY);
      return busy = true;
    }
    if (mode != null) {
      mode.down(x, y);
      return busy = true;
    }
    if (waiting) {
      if (a.shaping && form.grab(x, y, dp(26) / zoom)) return busy = true;
      dry();
      if (a.wasShaping) { // The touch that ends the editing does not draw.
        a.wasShaping = false;
        return false;
      }
    }
    if (source != null && Math.hypot(x - source[0], y - source[1]) * zoom < dp(26)) {
      ringing = true;
      return busy = true;
    }
    String no = a.forbidden();
    if (no != null) {
      a.k.toast(no);
      return false;
    }
    if (source != null) {
      Engine.cloneFrom(d.doc, d.now().target(), Math.round(source[0] - x), Math.round(source[1] - y));
      sourceNow = source.clone();
      farOff = new float[] {source[0] - x, source[1] - y};
    }
    begin(x, y, pressure(e, i, -1));
    handler.removeCallbacks(still);
    handler.postDelayed(still, 520);
    return busy = true;
  }

  private void motion(MotionEvent e, int i) {
    if (!busy) return;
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
    went(ex, ey, e.getEventTime());
  }

  private void went(float ex, float ey, long time) {
    send();
    touched = time;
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
    busy = false;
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
  }

  /** A quick pinch, all closed: the whole sheet again. */
  private boolean zoomed(MotionEvent e, int i, int j) {
    return i >= 0 && j >= 0 && len(e.getX(i) - e.getX(j), e.getY(i) - e.getY(j)) < startDist * .62f;
  }

  /** What the hand means, on this sheet. */
  private final class Fingers implements Hand.Sheet {
    public boolean start(MotionEvent e, int i) {
      return Slate.this.start(e, i, e.getX(i), e.getY(i), e.getEventTime());
    }

    public boolean from(MotionEvent e, int i, float[] x, float[] y, long[] t, int n) {
      if (!Slate.this.start(e, i, x[0], y[0], t[0])) return false;
      more(e, i, x, y, t, 1, n);
      return true;
    }

    public void more(MotionEvent e, int i, float[] x, float[] y, long[] t, int k, int n) {
      if (!live || form != null || mode != null) {
        motion(e, i);
        return;
      }
      for (; k < n; k++) {
        float[] p = at(x[k], y[k]);
        add(p[0], p[1], pressure(e, i, -1), t[k] - t0);
        travel = Math.max(travel, len(x[k] - farX, y[k] - farY));
      }
      lastX = e.getX(i);
      lastY = e.getY(i);
      went(lastX, lastY, e.getEventTime());
    }

    public void draw(MotionEvent e, int i) {
      motion(e, i);
    }

    public void lift(MotionEvent e, int i) {
      Slate.this.lift(e, i);
    }

    public void drop() {
      if (mode != null && busy) mode.cancel();
      if (!waiting) finish(false);
      else if (busy && form != null) form.drop();
      picking = ringing = busy = false;
      sourceNow = null;
      handler.removeCallbacks(still);
    }

    public void dot(float x, float y) {
      if (penOnly || picker || mode != null || waiting || source != null || a.forbidden() != null) return;
      float[] p = at(x, y);
      t0 = android.os.SystemClock.uptimeMillis();
      begin(p[0], p[1], 1);
      finish(true);
    }

    public boolean second(MotionEvent e, int i) {
      if (!busy || form == null || waiting) return false;
      // A second finger makes the shape perfect: a circle, a square, a straight angle.
      perfect = true;
      form.perfect();
      redraw();
      a.formed(form.name());
      return true;
    }

    public boolean open() {
      return mode != null || !hand.guard;
    }

    public void grip(MotionEvent e, int i, int j) {
      Slate.this.grip(e, i, j);
    }

    public void pinch(MotionEvent e, int i, int j) {
      Slate.this.pinch(e, i, j);
    }

    public void loose(MotionEvent e, int i, int j, long ms) {
      if (ms < 330 && zoomed(e, i, j)) fit();
      settle();
    }

    public void tap(int fingers) {
      if (fingers == 2) a.step(true);
      else if (fingers == 3) a.step(false);
      else a.alone();
    }

    public void swipe(int fingers, float dx, float dy) {
      if (!pasted && sweeps == 0 && dy > dp(46) && Math.abs(dx) < dy) {
        pasted = true;
        a.clipboard();
      }
      if (!pasted && Math.abs(dx) > dp(60) && Math.abs(dx) > Math.abs(dy) * 1.5f) scrub(dx);
    }

    public void wake(long ms) {
      handler.postDelayed(() -> hand.tick(android.os.SystemClock.uptimeMillis()), ms);
    }
  }

  private int sweeps;
  private float sweep;
  private boolean pasted;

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
    try {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
        sweeps = 0;
        pasted = perfect = false;
        a.touched();
      }
      hand.touch(e);
      if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) settle();
    } catch (OutOfMemoryError err) {
      live = false;
      Engine.strokeEnd(d.doc, false, box);
      d.forget();
      hand.stop();
      a.k.toast(T.s("Not enough memory. Merge layers or use a smaller canvas."));
    }
    return true;
  }
}
