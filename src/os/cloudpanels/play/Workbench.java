package os.cloudpanels.play;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** The place where the buttons are taken to where he wants them, made larger or smaller, put on and taken off. */
final class Workbench implements Pad.Bench {
  private final Stage s;
  private final Kit k;
  private final Runnable end;
  private final Pad pad;
  private Layout.Key on;
  private LinearLayout bar;
  private TextView name;
  private Kit.Slider size;
  private TextView seen;
  private float dx, dy, reach, was;
  private boolean moved;
  /** The lines that the button fell in with. */
  private float guideX = -1, guideY = -1;

  Workbench(Stage s, Runnable end) {
    this.s = s;
    this.end = end;
    k = s.k;
    pad = s.pad;
  }

  void open() {
    pad.bench = this;
    pad.hide(false);
    bar = k.pad(k.col(), 16, 12, 16, 12);
    bar.setBackground(Ink.box(k.density, 0xf2101926, 16, 0xff35445a));
    bar.setClickable(true);
    LinearLayout r = k.row();
    name = k.one(k.strong("", 15.5f, Ink.TEXT));
    k.add(r, name, 0, -2, 1);
    k.gap(r, 8);
    k.add(r, k.button(T.s("As it came"), Kit.GHOST, this::reset), -2, 44);
    k.gap(r, 6);
    k.add(r, k.button(T.s("Done"), "check", Kit.MAIN, this::close), -2, 44);
    k.put(bar, r);
    r = k.row();
    k.add(r, k.text(T.s("Size~2"), 14, Ink.MUTED), -2, -2);
    size = k.slider(T.s("Size~2"), 34, 330, 100, (v, done) -> {
      if (on == null) return;
      on.size = v;
      pad.drop();
      pad.invalidate();
    });
    k.add(r, size, 0, 46, 1);
    k.gap(r, 8);
    seen = k.button("", Kit.SECOND, this::flip);
    k.add(r, seen, 132, 44);
    k.put(bar, r);
    int w = Math.min(s.all.getWidth() - k.dp(24), k.dp(560));
    FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(w, -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
    at.topMargin = k.dp(12);
    s.all.addView(bar, at);
    pick(null);
    pad.invalidate();
  }

  private void close() {
    pad.layout.save(s.p);
    pad.bench = null;
    s.all.removeView(bar);
    s.arrange();
    end.run();
  }

  private void reset() {
    k.confirm(T.s("Put everything back?"), T.s("The buttons of this console go back to where they came, with the tablet as it is now."), T.s("Put back"), () -> {
      pad.layout.reset(s.p);
      pad.drop();
      pick(null);
      pad.invalidate();
    });
  }

  private void flip() {
    if (on == null) return;
    // Without the menu there would be no way out but the back button.
    if (on.act == Layout.MENU && on.on) {
      k.toast(T.s("The menu button always stays."));
      return;
    }
    on.on = !on.on;
    pick(on);
    pad.invalidate();
  }

  private void pick(Layout.Key b) {
    on = b;
    name.setText(b == null ? T.s("Touch a button and drag it") : title(b));
    size.setEnabled(b != null);
    seen.setEnabled(b != null);
    seen.setText(b == null || b.on ? T.s("Hide") : T.s("Show"));
    if (b != null) size.set(Math.round(b.size));
  }

  private static String title(Layout.Key b) {
    switch (b.id) {
      case "cruz": return T.s("Cross");
      case "volta": return T.s("Go back in time");
      case "rapido": return T.s("Faster");
      case "menu": return T.s("Menu");
      case "salva": return T.s("Quick save");
      case "dois": return T.s("{0}: the two at once", b.name);
      default: return b.turbo != 0 ? T.s("{0}: presses by itself", b.name.substring(0, 1)) : b.name;
    }
  }

  // ---- With the fingers ----------------------------------------------------------------------------------------------

  public boolean touch(MotionEvent e) {
    float w = pad.getWidth(), h = pad.getHeight();
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: {
        Layout.Key best = null;
        float near = 1.35f;
        for (Layout.Key b : pad.layout.keys) {
          RectF q = pad.place(b);
          float d = Math.max(Math.abs(e.getX() - q.centerX()) / Math.max(q.width() / 2, k.dp(22)), Math.abs(e.getY() - q.centerY()) / Math.max(q.height() / 2, k.dp(22)));
          // The small ones, over the large ones.
          if (d < near && (best == null || b.size < best.size || d < near * .6f)) {
            best = b;
            near = d;
          }
        }
        pick(best);
        moved = false;
        if (best != null) {
          dx = best.x * w - e.getX();
          dy = best.y * h - e.getY();
        }
        pad.invalidate();
        return true;
      }
      case MotionEvent.ACTION_POINTER_DOWN:
        if (e.getPointerCount() == 2 && on != null) {
          reach = apart(e);
          was = on.size;
        }
        return true;
      case MotionEvent.ACTION_MOVE:
        if (on == null) return true;
        if (e.getPointerCount() >= 2 && reach > 0) {
          on.size = Layout.bound(was * apart(e) / reach, 34, 330);
          size.set(Math.round(on.size));
          pad.drop();
        } else if (reach == 0) {
          float x = e.getX() + dx, y = e.getY() + dy;
          if (!moved && Math.hypot(x - on.x * w, y - on.y * h) < k.dp(6)) return true;
          moved = true;
          float half = on.size * k.density / 2 * .6f;
          x = Layout.bound(x, half, w - half);
          y = Layout.bound(y, half, h - half);
          guideX = guideY = -1;
          // It falls in line with the others when it is almost there.
          for (Layout.Key b : pad.layout.keys) {
            if (b == on || !b.on) continue;
            if (guideX < 0 && Math.abs(b.x * w - x) < k.dp(5)) x = guideX = b.x * w;
            if (guideY < 0 && Math.abs(b.y * h - y) < k.dp(5)) y = guideY = b.y * h;
          }
          if (guideX < 0 && Math.abs(w / 2 - x) < k.dp(5)) x = guideX = w / 2;
          on.x = x / w;
          on.y = y / h;
          // The bar gets out of the way.
          FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) bar.getLayoutParams();
          int side = y < bar.getHeight() + k.dp(60) ? Gravity.BOTTOM : y > h - bar.getHeight() - k.dp(60) ? Gravity.TOP : at.gravity & Gravity.VERTICAL_GRAVITY_MASK;
          if ((at.gravity & Gravity.VERTICAL_GRAVITY_MASK) != side) {
            at.gravity = Gravity.CENTER_HORIZONTAL | side;
            at.bottomMargin = k.dp(12);
            bar.setLayoutParams(at);
          }
        }
        pad.invalidate();
        return true;
      case MotionEvent.ACTION_POINTER_UP:
        if (e.getPointerCount() == 2) reach = -1; // The finger that stays does not drag it: it would jump.
        return true;
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        reach = 0;
        guideX = guideY = -1;
        pad.invalidate();
        return true;
      default:
        return true;
    }
  }

  private static float apart(MotionEvent e) {
    return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
  }

  public void draw(Canvas c, Paint p) {
    p.setStyle(Paint.Style.STROKE);
    p.setColor(Ink.LIME);
    p.setStrokeWidth(k.density);
    if (guideX >= 0) c.drawLine(guideX, 0, guideX, pad.getHeight(), p);
    if (guideY >= 0) c.drawLine(0, guideY, pad.getWidth(), guideY, p);
    for (Layout.Key b : pad.layout.keys) {
      RectF q = pad.place(b);
      q.inset(-k.dp(5), -k.dp(5));
      p.setStrokeWidth((b == on ? 2.6f : 1.1f) * k.density);
      p.setColor(b == on ? Ink.LIME : b.on ? 0x66ffffff : 0x40ffffff);
      float round = b.kind == Layout.PILL ? q.height() / 2 : q.width() / 2;
      c.drawRoundRect(q, round, round, p);
    }
    p.setStyle(Paint.Style.FILL);
  }
}
