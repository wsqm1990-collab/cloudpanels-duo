package os.cloudpanels.studio;

import android.graphics.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.reader.Meter;

class Board extends View {
  static final String[] names = {
    "Caneta",
    "Lápis",
    "Marcador",
    "Pincel",
    "Aerógrafo",
    "Retícula",
    "Borracha",
    "Balde",
    "Conta-gotas",
    "Reta",
    "Retângulo",
    "Elipse"
  };
  final Studio ui;
  final Sheet d;
  final Bitmap trail;
  final Canvas brush;
  final Paint ink = new Paint(3),
      bmp = new Paint(),
      overlay = new Paint(),
      paper = new Paint(),
      guide = new Paint(3);
  final PorterDuffXfermode remove = new PorterDuffXfermode(PorterDuff.Mode.DST_OUT);
  final Rect dirty = new Rect(), part = new Rect(), motion = new Rect();
  final RectF box = new RectF();
  final Path curve = new Path();
  int mode, prev, color;
  int[] diam = {5, 7, 34, 19, 64, 40, 30}, strength = {100, 90, 58, 100, 40, 100, 100};
  int smooth = 2, tolerance = 16;
  boolean all = true, grid, flip, penOnly, pressure = true, guard = true;
  float fit = 1, scale = 1, tx, ty, zoom = 1;
  boolean live, moved, locked;
  float startX, startY, lastX, lastY, midX, midY, width, lastP = 1;
  float dist, zoom0, ax, ay, cx, cy;
  long twoTime;
  Sheet.Patch patch;

  Board(Studio s, Sheet model) {
    super(s);
    ui = s;
    d = model;
    setBackgroundColor(0xff27364a);
    setFocusable(true);
    trail = Sheet.blank(d.w, d.h);
    brush = new Canvas(trail);
    Bitmap check = Sheet.blank(32, 32);
    Canvas c = new Canvas(check);
    check.eraseColor(0xffc6cdd6);
    Paint p = new Paint();
    p.setColor(0xfff4f6fa);
    c.drawRect(0, 0, 16, 16, p);
    c.drawRect(16, 16, 32, 32, p);
    paper.setShader(new BitmapShader(check, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    ink.setStrokeJoin(Paint.Join.ROUND);
    mode = prev = s.pref.getInt("brush", 0);
    color = s.pref.getInt("ink", 0xff111e32);
    smooth = s.pref.getInt("smooth", 2);
    all = s.pref.getBoolean("boundary", true);
    tolerance = s.pref.getInt("tolerance", 16);
    guard = s.pref.getBoolean("guard", true);
    usual = s.pref.getFloat("touch", 0);
    known = s.pref.getInt("touches", 0);
    for (int i = 0; i < 7; i++) {
      diam[i] = s.pref.getInt("d" + i, diam[i]);
      strength[i] = s.pref.getInt("s" + i, strength[i]);
    }
  }

  void prefs() {
    android.content.SharedPreferences.Editor p =
        ui.pref
            .edit()
            .putInt("ink", color)
            .putInt("brush", prev)
            .putInt("smooth", smooth)
            .putBoolean("boundary", all)
            .putBoolean("guard", guard)
            .putFloat("touch", usual)
            .putInt("touches", known)
            .putInt("tolerance", tolerance);
    for (int i = 0; i < 7; i++) p.putInt("d" + i, diam[i]).putInt("s" + i, strength[i]);
    p.apply();
  }

  int slot() {
    return mode <= 6 ? mode : 0;
  }

  int size() {
    return diam[slot()];
  }

  int alpha() {
    return strength[slot()];
  }

  void tool(int k) {
    finish(false);
    mode = k;
    if (k < 6) prev = k;
    ui.update();
  }

  void fit() {
    if (getWidth() == 0 || getHeight() == 0) return;
    fit =
        Math.max(
            .02f,
            Math.min(
                (getWidth() - ui.dp(12)) / (float) d.w, (getHeight() - ui.dp(12)) / (float) d.h));
    zoom = 1;
    scale = fit;
    tx = (getWidth() - d.w * scale) / 2;
    ty = (getHeight() - d.h * scale) / 2;
    invalidate();
    ui.zoomChanged();
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    fit();
  }

  float mx(float x) {
    float a = (x - tx) / scale;
    return flip ? d.w - a : a;
  }

  float my(float y) {
    return (y - ty) / scale;
  }

  boolean inside(float x, float y) {
    return x >= 0 && x < d.w && y >= 0 && y < d.h;
  }

  static float len(float x, float y) {
    return (float) Math.sqrt(x * x + y * y);
  }

  void preview(Canvas c) {
    overlay.setAlpha(alpha() * 255 / 100);
    overlay.setXfermode(mode == 6 ? remove : null);
    if (!dirty.isEmpty()) c.drawBitmap(trail, dirty, dirty, overlay);
    overlay.setXfermode(null);
  }

  protected void onDraw(Canvas c) {
    if (live && touched > 0) {
      Meter.add(Meter.STROKE, android.os.SystemClock.uptimeMillis() - touched);
      touched = 0;
    }
    c.save();
    c.translate(tx, ty);
    c.scale(scale, scale);
    if (flip) {
      c.translate(d.w, 0);
      c.scale(-1, 1);
    }
    c.clipRect(0, 0, d.w, d.h);
    if (d.paper) c.drawColor(Color.WHITE);
    else c.drawRect(0, 0, d.w, d.h, paper);
    bmp.setFilterBitmap(scale < 1.6f);
    for (Sheet.L l : d.layers)
      if (l.on) {
        boolean a = live && l == d.now();
        if (a && (mode == 6 || l.alpha != 255)) {
          int z = c.saveLayerAlpha(0, 0, d.w, d.h, l.alpha, Canvas.ALL_SAVE_FLAG);
          bmp.setAlpha(255);
          c.drawBitmap(l.b, 0, 0, bmp);
          preview(c);
          c.restoreToCount(z);
        } else {
          bmp.setAlpha(l.alpha);
          c.drawBitmap(l.b, 0, 0, bmp);
          if (a) preview(c);
        }
      }
    if (grid) {
      guide.setStrokeWidth(1 / scale);
      guide.setColor(0x426591b2);
      float u = (float) Math.min(d.w, d.h) / 8;
      for (float x = 0; x < d.w; x += u) c.drawLine(x, 0, x, d.h, guide);
      for (float y = 0; y < d.h; y += u) c.drawLine(0, y, d.w, y, guide);
    }
    c.restore();
  }

  void setup() {
    ink.setShader(null);
    ink.setStyle(Paint.Style.STROKE);
    ink.setColor(mode == 6 ? Color.BLACK : color);
    ink.setStrokeCap(mode == 2 ? Paint.Cap.SQUARE : Paint.Cap.ROUND);
    if (mode == 1 || mode == 5) {
      int side = mode == 1 ? 64 : 8;
      Bitmap g = Sheet.blank(side, side);
      int[] data = new int[side * side];
      Random r = new Random(117);
      for (int y = 0; y < side; y++)
        for (int x = 0; x < side; x++) {
          int a = mode == 1 ? 36 + r.nextInt(200) : len(x - 3.5f, y - 3.5f) < 2.7f ? 255 : 0;
          data[y * side + x] = (a << 24) | (color & 0xffffff);
        }
      g.setPixels(data, 0, side, 0, 0, side, side);
      ink.setShader(new BitmapShader(g, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT));
    }
  }

  void mark(float x, float y, float u, float v, float pad) {
    part.set(
        (int) Math.floor(Math.min(x, u) - pad),
        (int) Math.floor(Math.min(y, v) - pad),
        (int) Math.ceil(Math.max(x, u) + pad),
        (int) Math.ceil(Math.max(y, v) + pad));
    if (part.intersect(0, 0, d.w, d.h)) {
      dirty.union(part);
      motion.union(part);
      if (mode < 9) patch.cover(part);
    }
  }

  void repaint() {
    if (motion.isEmpty()) return;
    int l = flip ? d.w - motion.right : motion.left, r = flip ? d.w - motion.left : motion.right;
    invalidate(
        (int) (tx + l * scale) - 3,
        (int) (ty + motion.top * scale) - 3,
        (int) (tx + r * scale) + 3,
        (int) (ty + motion.bottom * scale) + 3);
    motion.setEmpty();
  }

  void clearTrail() {
    if (dirty.isEmpty()) return;
    brush.save();
    brush.clipRect(dirty);
    brush.drawColor(0, PorterDuff.Mode.CLEAR);
    brush.restore();
    motion.union(dirty);
    dirty.setEmpty();
  }

  void dab(float x, float y, float radius) {
    ink.setShader(
        new RadialGradient(
            x,
            y,
            Math.max(.5f, radius),
            0x65000000 | (color & 0xffffff),
            color & 0xffffff,
            Shader.TileMode.CLAMP));
    ink.setStyle(Paint.Style.FILL);
    brush.drawCircle(x, y, Math.max(.5f, radius), ink);
  }

  void shape(float x, float y) {
    clearTrail();
    mark(startX, startY, x, y, width + 3);
    ink.setStrokeWidth(width);
    box.set(Math.min(startX, x), Math.min(startY, y), Math.max(startX, x), Math.max(startY, y));
    if (mode == 9) brush.drawLine(startX, startY, x, y, ink);
    else if (mode == 10) brush.drawRect(box, ink);
    else brush.drawOval(box, ink);
  }

  void begin(float x, float y, float p) {
    live = true;
    patch = d.new Patch();
    setup();
    startX = lastX = midX = x;
    startY = lastY = midY = y;
    width = Math.max(.55f, size() * (mode == 3 ? .38f : 1f) * p);
    lastP = p;
    if (mode >= 9) {
      shape(x, y);
      repaint();
      return;
    }
    mark(x, y, x, y, width + 3);
    ink.setStrokeWidth(width);
    if (mode == 4) dab(x, y, width / 2);
    else brush.drawPoint(x, y, ink);
    repaint();
  }

  void move(float x, float y, float p, boolean end) {
    if (mode >= 9) {
      shape(x, y);
      return;
    }
    float s = end ? 1 : 1 / (1 + .17f * smooth);
    x = lastX + (x - lastX) * s;
    y = lastY + (y - lastY) * s;
    float u = end ? x : (lastX + x) * .5f, v = end ? y : (lastY + y) * .5f;
    float length = len(u - midX, v - midY);
    if (length < .18 && !end) return;
    float factor = mode == 3 ? (end ? .28f : Math.max(.25f, 1.13f - .035f * length)) : 1;
    float w = Math.max(.5f, size() * factor * (p + lastP) / 2);
    width = mode == 3 ? width * .56f + w * .44f : w;
    lastP = p;
    mark(midX, midY, x, y, width + 3);
    mark(midX, midY, lastX, lastY, width + 3);
    ink.setStrokeWidth(width);
    if (mode == 4) {
      int count = Math.min(256, Math.max(1, (int) Math.ceil(length / Math.max(1, width * .14f))));
      for (int j = 1; j <= count; j++)
        dab(midX + (u - midX) * j / count, midY + (v - midY) * j / count, width / 2);
    } else {
      curve.rewind();
      curve.moveTo(midX, midY);
      curve.quadTo(lastX, lastY, u, v);
      brush.drawPath(curve, ink);
    }
    lastX = x;
    lastY = y;
    midX = u;
    midY = v;
  }

  void finish(boolean commit) {
    if (!live) return;
    if (commit && !dirty.isEmpty()) {
      if (mode >= 9) patch.cover(dirty);
      preview(new Canvas(d.now().b));
      patch.commit();
    }
    live = false;
    patch = null;
    clearTrail();
    repaint();
    ink.setShader(null);
    if (commit) ui.changed();
  }

  // ---- Who touches the sheet ----------------------------------------------------------
  // One finger or the pen draws. Two fingers that come together move the sheet. A hand that rests
  // on it while drawing does neither, whether it comes after the pen or before it.

  /** DRAW: one pointer draws. TWO: the sheet moves. MAYBE: a second one came, not clear for what. */
  private static final int NONE = 0, DRAW = 1, TWO = 2, MAYBE = 3, REST = 4;
  private int hand = NONE, drawer = -1, other = -1;
  private long came;
  private float farX, farY, travel, atX, atY, thenX, thenY, sizes;
  private int counted;
  /** How wide the touches that draw usually are here, learned from the strokes made. */
  private float usual;
  private int known;

  private void two(MotionEvent e, int a, int b) {
    finish(false);
    hand = TWO;
    drawer = e.getPointerId(a);
    other = e.getPointerId(b);
    moved = false;
    twoTime = e.getEventTime();
    cx = (e.getX(a) + e.getX(b)) / 2;
    cy = (e.getY(a) + e.getY(b)) / 2;
    dist = Math.max(1, len(e.getX(b) - e.getX(a), e.getY(b) - e.getY(a)));
    ax = (cx - tx) / scale;
    ay = (cy - ty) / scale;
    zoom0 = zoom;
  }

  private void pinch(MotionEvent e) {
    int a = e.findPointerIndex(drawer), b = e.findPointerIndex(other);
    if (a < 0 || b < 0) return;
    float x = (e.getX(a) + e.getX(b)) / 2, y = (e.getY(a) + e.getY(b)) / 2;
    float span = Math.max(1, len(e.getX(b) - e.getX(a), e.getY(b) - e.getY(a)));
    if (len(x - cx, y - cy) > ui.dp(7) || Math.abs(span - dist) > ui.dp(8)) moved = true;
    if (!moved) return;
    zoom = Math.max(.45f, Math.min(12f, zoom0 * span / dist));
    scale = fit * zoom;
    tx = Math.max(ui.dp(42) - d.w * scale, Math.min(getWidth() - ui.dp(42), x - ax * scale));
    ty = Math.max(ui.dp(42) - d.h * scale, Math.min(getHeight() - ui.dp(42), y - ay * scale));
    invalidate();
    ui.zoomChanged();
  }

  boolean pen(MotionEvent e, int i) {
    return e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS;
  }

  /** Much wider than what draws here: the side of the hand. Only once that is known. */
  private boolean palm(MotionEvent e, int i) {
    return guard
        && known >= 3
        && !pen(e, i)
        && e.getTouchMajor(i) > Math.max(ui.dp(45), usual * 2.1f);
  }

  float pressure(MotionEvent e, int i, int h) {
    if (!pressure || !pen(e, i) || mode >= 7) return 1;
    float p = h < 0 ? e.getPressure(i) : e.getHistoricalPressure(i, h);
    return p <= 0 ? lastP : .22f + .78f * Math.min(1, p);
  }

  /** Pointer i starts to draw. */
  private void start(MotionEvent e, int i) {
    hand = REST;
    float x = mx(e.getX(i)), y = my(e.getY(i));
    if (penOnly && !pen(e, i) || !inside(x, y)) return;
    if (mode == 8) {
      int pick = d.pick((int) x, (int) y);
      if ((pick >>> 24) != 0) ui.useColor(pick | 0xff000000);
      tool(prev);
      return;
    }
    if (!d.now().on || d.now().alpha == 0) {
      ui.toast("A camada está oculta. Abra Camadas para exibi-la.");
      return;
    }
    hand = DRAW;
    drawer = e.getPointerId(i);
    came = e.getEventTime();
    farX = e.getX(i);
    farY = e.getY(i);
    travel = sizes = 0;
    counted = 0;
    if (mode != 7) begin(x, y, pressure(e, i, -1));
  }

  private void arrive(MotionEvent e, int i) {
    if (hand == TWO || hand == MAYBE || palm(e, i)) return;
    if (hand != DRAW) {
      start(e, i); // The hand was resting already, and now comes the pen.
      return;
    }
    int first = e.findPointerIndex(drawer);
    if (first < 0) return;
    if (!guard) {
      two(e, first, i);
      return;
    }
    if (travel > ui.dp(12)) return; // A stroke under way goes on, whatever else touches the sheet.
    float wide = e.getTouchMajor(first), narrow = e.getTouchMajor(i);
    if (narrow > 0 && wide > ui.dp(45) && wide > narrow * 1.7f) {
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
      float a = len(e.getX(i) - atX, e.getY(i) - atY), b = len(e.getX(k) - thenX, e.getY(k) - thenY);
      if (a > ui.dp(7) && b > ui.dp(7)) {
        two(e, i, k);
        return;
      }
      if (Math.max(a, b) < ui.dp(13)) return;
      hand = DRAW;
      if (b > a) {
        // The one that came last is the pen. The other one only rests.
        finish(false);
        float x = thenX, y = thenY;
        start(e, k);
        if (hand != DRAW) return;
        if (live) {
          finish(false);
          begin(mx(x), my(y), pressure(e, k, -1));
        }
        i = k;
      }
    }
    if (hand != DRAW || i < 0) return;
    travel = Math.max(travel, len(e.getX(i) - farX, e.getY(i) - farY));
    float wide = e.getTouchMajor(i);
    if (palm(e, i) && travel < ui.dp(12) && e.getEventTime() - came < 160) {
      finish(false); // A hand landing: it starts small and spreads.
      hand = REST;
      return;
    }
    if (wide > 0) {
      sizes += wide;
      counted++;
    }
    if (!live) return;
    if (mode < 9)
      for (int h = 0; h < e.getHistorySize(); h++)
        move(mx(e.getHistoricalX(i, h)), my(e.getHistoricalY(i, h)), pressure(e, i, h), false);
    move(mx(e.getX(i)), my(e.getY(i)), pressure(e, i, -1), false);
    repaint();
    touched = e.getEventTime();
  }

  private long touched;

  /** The one that was drawing goes up. */
  private void lift(MotionEvent e, int i) {
    float x = mx(e.getX(i)), y = my(e.getY(i));
    if (mode == 7) {
      if (inside(x, y) && d.fill((int) x, (int) y, color, tolerance, all)) {
        ui.changed();
        invalidate();
      }
      return;
    }
    if (!live) return;
    move(x, y, pressure(e, i, -1), true);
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
      if (!moved && e.getEventTime() - twoTime < 300) ui.step(true);
      hand = -1; // Nothing more until every finger is up.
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

  public boolean onTouchEvent(MotionEvent e) {
    if (locked) return true;
    try {
      int i = e.getActionIndex();
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          hand = REST;
          if (!palm(e, i)) start(e, i);
          break;
        case MotionEvent.ACTION_POINTER_DOWN:
          if (hand >= 0) arrive(e, i);
          break;
        case MotionEvent.ACTION_MOVE:
          motion(e);
          break;
        case MotionEvent.ACTION_POINTER_UP:
          leave(e, i);
          break;
        case MotionEvent.ACTION_UP:
          leave(e, i);
          finish(false);
          hand = NONE;
          break;
        case MotionEvent.ACTION_CANCEL:
          finish(false);
          hand = NONE;
          break;
      }
    } catch (OutOfMemoryError err) {
      finish(false);
      d.reset();
      ui.toast("Pouca memória. Tente um tamanho menor.");
    }
    return true;
  }
}
