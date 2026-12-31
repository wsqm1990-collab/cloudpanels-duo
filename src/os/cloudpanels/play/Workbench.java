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
  private Layout.Key on, before;
  private LinearLayout bar;
  private TextView name;
  private Kit.Slider size;
  private TextView seen, change;
  private float dx, dy, reach, was;
  private boolean moved;
  /** The lines that the button fell in with. */
  private float guideX = -1, guideY = -1;
  /** He is making a controller of his own: a touch on a button gives it a drawing. */
  private final boolean own;
  private TextView drawing;

  Workbench(Stage s, Runnable end) {
    this(s, false, end);
  }

  Workbench(Stage s, boolean own, Runnable end) {
    this.s = s;
    this.own = own;
    this.end = end;
    k = s.k;
    pad = s.pad;
  }

  void open() {
    pad.bench = this;
    pad.hide(false);
    bar = k.pad(k.col(), 16, 12, 16, 12);
    bar.setBackground(Ink.box(k.density, 0xff101926, 16, 0xff35445a));
    bar.setClickable(true);
    LinearLayout r = k.row();
    name = k.one(k.strong("", 15.5f, Ink.TEXT));
    k.add(r, name, 0, -2, 1);
    k.gap(r, 8);
    k.add(r, k.button(T.s("As it came"), Kit.GHOST, this::reset), -2, 44);
    k.gap(r, 6);
    k.add(r, k.button(T.s("Done"), "check", Kit.MAIN, this::leave), -2, 44);
    k.put(bar, r);
    k.gap(bar, 6);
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
    k.gap(bar, 8);
    r = k.row();
    if (own) {
      drawing = k.fit(k.button(T.s("Drawing"), "brush", Kit.SECOND, this::draws));
      k.add(r, drawing, 0, 46, 1);
      k.gap(r, 8);
      change = k.fit(k.button(T.s("Name and color"), "edit", Kit.SECOND, this::dub));
      k.add(r, change, 0, 46, 1.15f);
      k.gap(r, 8);
      k.add(r, k.fit(k.button(T.s("New button"), "plus", Kit.SECOND, this::make)), 0, 46, 1);
    } else {
      k.add(r, k.button(T.s("New combo button"), "plus", Kit.SECOND, this::make), 0, 46, 1);
      k.gap(r, 8);
      change = k.button(T.s("Change the combo"), "edit", Kit.SECOND, this::change);
      k.add(r, change, 0, 46, 1);
    }
    k.put(bar, r);
    s.all.addView(bar);
    turned();
  }

  /** In its place, for the screen as it is now. */
  public void turned() {
    int w = Math.min(s.all.getWidth() - k.dp(24), k.dp(560));
    FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(w, -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP);
    at.topMargin = k.dp(12);
    bar.setLayoutParams(at);
    pick(null);
    pad.invalidate();
  }

  public void leave() {
    pad.layout.save(s.p);
    pad.bench = null;
    s.all.removeView(bar);
    s.arrange();
    end.run();
    if (!own || s.dress == null || s.dress.empty() || s.p.getBoolean("montar-lados", false)) return;
    // Said once: he would think that what he did upright was lost.
    s.p.edit().putBoolean("montar-lados", true).apply();
    k.toast(k.land() ? T.s("With the tablet upright the drawings are the same, and the places are others. Turn it and arrange them too.") : T.s("With the tablet on its side the drawings are the same, and the places are others. Turn it and arrange them too."));
  }

  // ---- The controller of his own ---------------------------------------------------------------------------------------

  /** Which drawing goes on the button in hand. */
  private void draws() {
    if (on == null || !Dress.fits(on)) return;
    String which = Dress.id(on);
    new Catalog(s, on, sign -> s.dressed(which, sign, null, null)).open();
  }

  /** The buttons were made again: the one in hand is the one with this look. */
  void again(String which) {
    Layout.Key now = null;
    for (Layout.Key b : pad.layout.keys) if (which != null && Dress.fits(b) && Dress.id(b).equals(which) && (now == null || b.on)) now = b;
    pick(now);
    pad.invalidate();
  }

  /** What is written on it, and its colour. */
  private void dub() {
    if (on == null || !Dress.fits(on)) return;
    String which = Dress.id(on), was = on.label();
    int color = on.look == null ? 0 : on.look.color;
    Kit.Sheet a = k.sheet(T.s("Name and color"));
    EditText v = k.field(T.s("Up to {0} letters", Dress.LONG), was);
    v.setSingleLine();
    v.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(Dress.LONG)});
    k.gap(a.body, 6);
    k.put(a.body, v);
    k.gap(a.body, 14);
    int[] chosen = {color};
    LinearLayout r = k.row();
    List<View> dots = new ArrayList<>();
    for (int i = 0; i < Combo.COLORS.length; i++) {
      int c = i == 0 ? 0 : Combo.COLORS[i];
      if (i > 0) k.push(r);
      View d = new View(s) {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

        protected void onDraw(Canvas o) {
          float x = getWidth() / 2f, y = getHeight() / 2f, u = k.density;
          if (chosen[0] == c) {
            q.setStyle(Paint.Style.STROKE);
            q.setStrokeWidth(2.6f * u);
            q.setColor(0xffffffff);
            o.drawCircle(x, y, x - 3 * u, q);
            q.setStyle(Paint.Style.FILL);
          }
          q.setColor(c == 0 ? s.plan != null ? s.plan.color : Plan.PLAIN : c);
          o.drawCircle(x, y, x - 8 * u, q);
        }
      };
      d.setContentDescription(i == 0 ? T.s("The color of the game") : T.s("Color {0}", i));
      k.act(d, () -> {
        chosen[0] = c;
        for (View o : dots) o.invalidate();
      });
      dots.add(d);
      k.add(r, d, 42, 42);
    }
    k.put(a.body, r);
    k.gap(a.body, 6);
    Runnable done = () -> {
      String name = v.getText().toString().trim();
      a.close();
      s.dressed(which, null, name.equals(was) ? null : name, chosen[0]);
    };
    k.enter(v, done);
    a.stay(T.s("Save"), "check", Kit.MAIN, done);
    a.show();
  }

  private void reset() {
    if (own) {
      Kit.Sheet a = k.sheet(T.s("Put everything back?"));
      a.go(T.s("Only the places and the sizes"), null, Kit.SECOND, () -> s.undressed(false));
      a.go(T.s("Also the drawings that I chose"), null, Kit.DANGER, () -> s.undressed(true));
      a.go(T.s("Cancel"), null, Kit.GHOST, () -> {});
      a.show();
      return;
    }
    k.confirm(T.s("Put everything back?"), T.s("The buttons of this console go back to where they came, with the tablet as it is now."), T.s("Put back"), () -> {
      pad.layout.reset(s.p);
      pad.drop();
      pick(null);
      pad.invalidate();
    });
  }

  // ---- The ones that he makes ----------------------------------------------------------------------------------------

  void make() {
    if (s.combos.size() >= Combo.MANY) {
      k.toast(T.s("There is no room for another one. Delete one that you do not use."));
      return;
    }
    new Mixer(s).choose(c -> {
      if (c == null) return;
      s.combos.add(c);
      renew(c.id);
      if (own) draws();
      else k.toast(T.s("Now drag it to where you want it."));
    });
  }

  private void change() {
    if (on == null || on.combo == null) return;
    Combo was = on.combo;
    new Mixer(s).edit(was, c -> {
      for (int i = 0; i < s.combos.size(); i++)
        if (s.combos.get(i).id.equals(was.id)) {
          if (c == null) s.combos.remove(i);
          else s.combos.set(i, c);
          break;
        }
      renew(c == null ? null : c.id);
      if (c == null) Layout.forget(s.p, was.id);
    });
  }

  /** With one more, one less or one that is different, and the others where they are. */
  private void renew(String id) {
    pad.layout.save(s.p);
    s.combined();
    s.arrange();
    pad.layout.save(s.p);
    pick(id == null ? null : pad.layout.get(id));
    pad.invalidate();
  }

  private void flip() {
    if (on == null) return;
    if (own && on.combo != null) {
      change();
      return;
    }
    // Without the menu there would be no way out but the back button.
    if (on.act == Layout.MENU && on.on) {
      k.toast(T.s("The menu button always stays."));
      return;
    }
    if (on == pad.layout.pair) {
      k.toast(T.s("This one is of the slide control: it goes away there, in Touch mode."));
      return;
    }
    on.on = !on.on;
    on.lent = false;
    pick(on);
    pad.invalidate();
  }

  private void pick(Layout.Key b) {
    on = b;
    name.setText(b == null ? own ? T.s("Tap a button of the game") : T.s("Touch a button and drag it") : title(b));
    size.setEnabled(b != null);
    seen.setEnabled(b != null);
    boolean mine = own && b != null && b.combo != null;
    seen.setText(mine ? T.s("Change") : b == null || b.on ? T.s("Hide") : T.s("Show"));
    change.setEnabled(b != null && (own ? Dress.fits(b) : b.combo != null));
    if (own) drawing.setEnabled(b != null && Dress.fits(b));
    if (b != null) size.set(Math.round(b.size));
  }

  private String title(Layout.Key b) {
    if (own && Dress.fits(b)) {
      String real = Catalog.real(s, b), label = b.label();
      return real.equals(label) || label.isEmpty() ? real : real + "   ·   " + label;
    }
    switch (b.id) {
      case "cruz":
      case "segundo-cruz": return T.s("Cross");
      case "alavanca":
      case "segundo-alavanca": return T.s("Stick");
      case "volta": return T.s("Go back in time");
      case "rapido": return T.s("Faster");
      case "menu": return T.s("Menu");
      case "salva": return T.s("Quick save");
      case "tela": return s.free ? T.s("The console around the game") : T.s("Only the game");
      default: return b.combo == null ? b.name : T.s("Combo {0}", b.combo.name.isEmpty() ? b.combo.told(s.m, s.six) : b.combo.name);
    }
  }

  // ---- With the fingers ----------------------------------------------------------------------------------------------

  public boolean touch(MotionEvent e) {
    float w = pad.getWidth(), h = pad.getHeight();
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN: {
        before = on;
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
        if (e.getPointerCount() == 2) {
          // Two fingers around a small button, and none of them on it: it is for the one that he had in hand.
          if (on == null) pick(before);
          if (on != null) {
            reach = apart(e);
            was = on.size;
          }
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
        boolean tap = own && on != null && !moved && reach == 0 && e.getActionMasked() == MotionEvent.ACTION_UP;
        reach = 0;
        guideX = guideY = -1;
        pad.invalidate();
        if (tap && Dress.fits(on)) draws();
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
    if (own) for (Layout.Key b : pad.layout.keys) if (Dress.fits(b) && !b.sign().isEmpty()) tag(c, b, p);
  }

  /** Under a drawing, which button of the console it is. */
  private void tag(Canvas c, Layout.Key b, Paint p) {
    RectF q = pad.place(b);
    float u = k.density, x = q.centerX(), y = q.bottom + 3 * u;
    String t = Catalog.real(s, b);
    p.setTypeface(k.semi);
    p.setTextSize(12 * u);
    p.setTextAlign(Paint.Align.CENTER);
    float half = p.measureText(t) / 2 + 7 * u;
    p.setColor(0xf0101926);
    c.drawRoundRect(new RectF(x - half, y - 9 * u, x + half, y + 9 * u), 9 * u, 9 * u, p);
    p.setColor(b == on ? Ink.LIME : 0xffd3dce6);
    c.drawText(t, x, y - (p.ascent() + p.descent()) / 2, p);
    p.setTextAlign(Paint.Align.LEFT);
  }
}
