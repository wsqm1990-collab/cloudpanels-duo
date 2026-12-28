package os.cloudpanels.reader;

import android.graphics.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.T;

/** A folder, or a collection: a pile of its covers, its name, and how much of it was read. */
final class Stack extends View {
  static final class Pile {
    String name = "", path = "", note = "";
    int count, done, going;
    /** The ones on top, in order. */
    final List<Book> top = new ArrayList<>();
    /** For the shelves: some more of them. */
    final List<Book> front = new ArrayList<>();
    Object what;
  }

  static final int TALL = 214;
  private static final float[][] AT = {{.5f, 0, 1}, {.29f, -8, .86f}, {.71f, 8, .86f}};
  private static final int[] SHADES = {0xff26364a, 0xff1e2b3b, 0xff243245};
  private final Home a;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF r = new RectF();
  private final Side[] sides = {new Side(), new Side(), new Side()};
  private String[] name = {};
  private Pile pile;
  private volatile boolean gone;

  private final class Side implements Covers.Frame {
    volatile String id = "";
    Bitmap pic;

    public boolean wants(String id) {
      return !gone && id.equals(this.id);
    }

    public void cover(Bitmap b) {
      pic = b;
      invalidate();
    }
  }

  Stack(Home a) {
    super(a);
    this.a = a;
    setFocusable(true);
    setClickable(true);
  }

  Pile pile() {
    return pile;
  }

  void show(Pile what) {
    if (pile != what) name = new String[0];
    pile = what;
    setContentDescription(T.s("Folder {0}. {1}", what.name, what.note));
    for (int i = 0; i < 3; i++) {
      Book b = i < what.top.size() ? what.top.get(i) : null;
      String id = b == null ? "" : b.id;
      if (id.equals(sides[i].id) && sides[i].pic != null) continue;
      sides[i].id = id;
      sides[i].pic = b == null ? null : a.covers.get(b, sides[i], i == 0);
    }
    invalidate();
  }

  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    gone = false;
  }

  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    gone = true;
  }

  protected void onMeasure(int w, int h) {
    setMeasuredDimension(MeasureSpec.getSize(w), a.dp(TALL));
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    name = new String[0];
  }

  protected void drawableStateChanged() {
    super.drawableStateChanged();
    invalidate();
  }

  protected void onDraw(Canvas c) {
    if (pile == null) return;
    int w = getWidth(), h = getHeight();
    float u = a.dp(1), line = Math.max(1, u);
    r.set(line / 2, line / 2, w - line / 2, h - line / 2);
    p.setStyle(Paint.Style.FILL);
    p.setColor(isPressed() ? 0xff20303f : 0xff162130);
    c.drawRoundRect(r, 12 * u, 12 * u, p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(line);
    p.setColor(isPressed() ? 0xff7b9857 : 0xff2a3849);
    c.drawRoundRect(r, 12 * u, 12 * u, p);
    p.setStyle(Paint.Style.FILL);
    float ch = 112 * u, cw = ch * 2 / 3;
    for (int i = 2; i >= 0; i--) {
      if (i > 0 && pile.count <= i) continue;
      float k = AT[i][2];
      c.save();
      c.translate(w * AT[i][0], 16 * u + ch);
      c.rotate(AT[i][1]);
      c.scale(k, k);
      r.set(-cw / 2 - 1.5f * u, -ch - 1.5f * u, cw / 2 + 1.5f * u, 1.5f * u);
      p.setColor(0xff0d1520);
      c.drawRoundRect(r, 6 * u, 6 * u, p);
      r.set(-cw / 2, -ch, cw / 2, 0);
      Bitmap b = sides[i].pic;
      if (b != null) {
        // The cover fills its place, from the top.
        float s = Math.max(cw / b.getWidth(), ch / b.getHeight()), sw = cw / s, sh = ch / s;
        Rect part = new Rect((int) ((b.getWidth() - sw) / 2), 0, (int) ((b.getWidth() + sw) / 2), (int) Math.min(b.getHeight(), sh));
        c.drawBitmap(b, part, r, p);
        if (i > 0) {
          p.setColor(0x500e151f);
          c.drawRect(r, p);
        }
      } else {
        p.setColor(SHADES[i]);
        c.drawRoundRect(r, 5 * u, 5 * u, p);
        if (i == 0) {
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeCap(Paint.Cap.ROUND);
          p.setStrokeJoin(Paint.Join.ROUND);
          p.setColor(0xff7d92ab);
          p.setStrokeWidth(1.5f);
          c.save();
          c.translate(-14 * u, -ch / 2 - 14 * u);
          c.scale(28 * u / 24, 28 * u / 24);
          c.drawPath(Ink.icon("folder"), p);
          c.restore();
          p.setStyle(Paint.Style.FILL);
        }
      }
      c.restore();
    }
    float x = 13 * u, y = 16 * u + ch + 25 * u;
    p.setTypeface(a.bold);
    p.setTextSize(14.5f * u);
    if (name.length == 0) name = Tile.wrap(p, pile.name, w - 2 * x, 2);
    p.setColor(Ink.TEXT);
    for (String s : name) {
      c.drawText(s, x, y, p);
      y += 18 * u;
    }
    p.setTypeface(a.regular);
    p.setTextSize(12 * u);
    p.setColor(0xffa5b3c5);
    c.drawText(Tile.clip(p, pile.note, w - 2 * x), x, y - u, p);
    if (pile.done > 0 || pile.going > 0) {
      float part = pile.count == 0 ? 0 : (pile.done + pile.going * .5f) / pile.count, by = h - 13 * u;
      r.set(x, by, w - x, by + 2.5f * u);
      p.setColor(0xff354152);
      c.drawRoundRect(r, u, u, p);
      r.right = x + Math.max(4 * u, (w - 2 * x) * part);
      p.setColor(Ink.LIME);
      c.drawRoundRect(r, u, u, p);
    }
  }
}
