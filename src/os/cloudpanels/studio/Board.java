package os.cloudpanels.studio;

import android.graphics.*;
import android.view.*;
import java.util.*;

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
  boolean all = true, grid, flip, penOnly, pressure = true;
  float fit = 1, scale = 1, tx, ty, zoom = 1;
  boolean live, multi, moved, locked;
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

  void gestures(MotionEvent e, boolean start) {
    float x = (e.getX(0) + e.getX(1)) / 2, y = (e.getY(0) + e.getY(1)) / 2;
    float span = Math.max(1, len(e.getX(1) - e.getX(0), e.getY(1) - e.getY(0)));
    if (start) {
      finish(false);
      multi = true;
      moved = false;
      twoTime = e.getEventTime();
      cx = x;
      cy = y;
      dist = span;
      ax = (x - tx) / scale;
      ay = (y - ty) / scale;
      zoom0 = zoom;
      return;
    }
    if (len(x - cx, y - cy) > ui.dp(7) || Math.abs(span - dist) > ui.dp(8)) moved = true;
    if (!moved) return;
    zoom = Math.max(.45f, Math.min(12f, zoom0 * span / dist));
    scale = fit * zoom;
    tx = Math.max(ui.dp(42) - d.w * scale, Math.min(getWidth() - ui.dp(42), x - ax * scale));
    ty = Math.max(ui.dp(42) - d.h * scale, Math.min(getHeight() - ui.dp(42), y - ay * scale));
    invalidate();
    ui.zoomChanged();
  }

  boolean pen(MotionEvent e) {
    return e.getToolType(0) == MotionEvent.TOOL_TYPE_STYLUS;
  }

  float pressure(MotionEvent e, int h) {
    if (!pressure || !pen(e) || mode >= 7) return 1;
    float p = h < 0 ? e.getPressure() : e.getHistoricalPressure(h);
    return p <= 0 ? lastP : .22f + .78f * Math.min(1, p);
  }

  boolean contact;

  public boolean onTouchEvent(MotionEvent e) {
    if (locked) return true;
    try {
      int a = e.getActionMasked();
      float x = mx(e.getX()), y = my(e.getY());
      switch (a) {
        case 0:
          multi = false;
          contact = false;
          if (penOnly && !pen(e) || !inside(x, y)) return true;
          if (mode == 8) {
            int pick = d.pick((int) x, (int) y);
            if ((pick >>> 24) != 0) ui.useColor(pick | 0xff000000);
            tool(prev);
            return true;
          }
          if (!d.now().on || d.now().alpha == 0) {
            ui.toast("A camada está oculta. Abra Camadas para exibi-la.");
            return true;
          }
          contact = true;
          if (mode != 7) begin(x, y, pressure(e, -1));
          break;
        case 5:
          if (e.getPointerCount() == 2) gestures(e, true);
          else moved = true;
          break;
        case 2:
          if (multi) {
            if (e.getPointerCount() == 2) gestures(e, false);
            break;
          }
          if (live) {
            if (mode < 9)
              for (int i = 0; i < e.getHistorySize(); i++)
                move(mx(e.getHistoricalX(i)), my(e.getHistoricalY(i)), pressure(e, i), false);
            move(x, y, pressure(e, -1), false);
            repaint();
          }
          break;
        case 1:
          if (multi) {
            if (!moved && e.getEventTime() - twoTime < 270) ui.step(true);
            multi = false;
            break;
          }
          if (contact && mode == 7 && inside(x, y)) {
            if (d.fill((int) x, (int) y, color, tolerance, all)) {
              ui.changed();
              invalidate();
            }
          } else if (live) {
            move(x, y, pressure(e, -1), true);
            finish(true);
          }
          break;
        case 3:
          finish(false);
          multi = false;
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
