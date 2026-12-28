package os.cloudpanels.play;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** Where a button that presses others is made: a ready one with a touch, or one put together piece by piece. */
final class Mixer {
  interface Done {
    /** What is left of it. Null: it was taken away. */
    void with(Combo c);
  }

  private final Stage s;
  private final Kit k;
  private Combo c;
  private boolean fresh, next;
  private Kit.Sheet sheet;
  private TextView line, ok;
  private LinearLayout more;
  private Done done;

  Mixer(Stage s) {
    this.s = s;
    k = s.k;
  }

  // ---- The ready ones ----------------------------------------------------------------------------------------

  /** The first page: one touch, and there it is. */
  void choose(Done then) {
    Kit.Sheet a = k.sheet(T.s("New combo button")).wide(580);
    a.say(T.s("One button that presses several at once. Tap a ready one, and drag it to where you want it."));
    grid(a, Combo.ready(s.m, s.six), 5, then);
    List<Combo> rapid = Combo.rapid(s.m, s.six);
    part(a, T.s("Turbo: presses by itself, over and over"));
    grid(a, rapid, 5, then);
    List<Combo> moves = Combo.moves(s.m, s.six);
    if (!moves.isEmpty()) {
      part(a, T.s("In sequence, for fighting games"));
      grid(a, moves, 3, then);
    }
    a.go(T.s("Put together another one"), "edit", Kit.MAIN, () -> edit(null, then));
    a.show();
  }

  private void part(Kit.Sheet a, String name) {
    k.gap(a.body, 12);
    k.put(a.body, k.strong(name, 13.5f, Ink.LIME));
    k.gap(a.body, 7);
  }

  private void grid(Kit.Sheet a, List<Combo> l, int across, Done then) {
    LinearLayout r = null;
    int n = across;
    for (Combo x : l) {
      String told = x.told(s.m, s.six) + (x.way == Combo.AGAIN ? " »" : "");
      int wide = across > 3 && told.length() > 9 ? 2 : 1; // SELECT + START
      if (n + wide > across) {
        rest(r, across - n);
        if (r != null) k.gap(a.body, 8);
        k.put(a.body, r = k.row());
        n = 0;
      } else k.gap(r, 8);
      TextView v = k.fit(k.strong(told, 15, Ink.TEXT));
      v.setGravity(Gravity.CENTER);
      k.pad(v, 4, 0);
      v.setBackground(Ink.touch(k.density, Ink.RAISED, 11, 0xff38465a));
      v.setContentDescription(told);
      k.act(v, () -> {
        a.close();
        then.with(x);
      });
      k.add(r, v, 0, 48, wide);
      n += wide;
    }
    rest(r, across - n);
  }

  /** The room of the ones that are not there, for the others to have the same size. */
  private void rest(LinearLayout r, int n) {
    for (; r != null && n > 0; n--) {
      k.gap(r, 8);
      k.add(r, new Space(s), 0, 1, 1);
    }
  }

  // ---- Piece by piece ------------------------------------------------------------------------------------------

  /** was: the one to change. Null: a new one. */
  void edit(Combo was, Done then) {
    fresh = was == null;
    c = fresh ? Combo.fresh() : was.copy();
    done = then;
    next = false;
    sheet = k.sheet(fresh ? T.s("New combo button") : T.s("Change the combo")).wide(580);
    if (fresh) sheet.say(T.s("Tap the buttons that go together. With Then, the next ones are pressed after them."));
    LinearLayout r = k.pad(k.row(), 14, 0, 4, 0);
    r.setBackground(Ink.box(k.density, 0xff0a111b, 12, 0xff2c394b));
    line = k.most(k.title("", 23), 2);
    line.setTextColor(Ink.LIME);
    line.setGravity(Gravity.CENTER_VERTICAL);
    k.add(r, line, 0, 64, 1);
    k.add(r, k.icon("erase", T.s("Erase the last one"), this::less), 50, 50);
    k.put(sheet.body, r);
    k.gap(sheet.body, 10);
    int u = 1 << Machine.UP, d = 1 << Machine.DOWN, a = 1 << Machine.LEFT, b = 1 << Machine.RIGHT;
    keys(new String[] {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"}, new int[] {u, u | b, b, d | b, d, d | a, a, u | a}, 0);
    List<Machine.Knob> all = new ArrayList<>();
    Collections.addAll(all, s.m.shoulders());
    List<Machine.Knob> face = new ArrayList<>(Arrays.asList(s.m.face(s.six)));
    all.addAll(face);
    k.gap(sheet.body, 8);
    knobs(all);
    k.gap(sheet.body, 8);
    r = k.row();
    for (Machine.Knob x : s.m.middle(s.six)) {
      k.add(r, key(x.name, 1 << x.bit), 0, 50, 1);
      k.gap(r, 8);
    }
    k.add(r, k.button(T.s("Then~2") + "  ›", Kit.SECOND, () -> {
      next = !c.steps.isEmpty();
      say();
    }), 0, 50, 1.5f);
    k.put(sheet.body, r);
    more = k.put(sheet.body, k.col());
    ok = sheet.stay(fresh ? T.s("Create the button") : T.s("Done"), "check", Kit.MAIN, () -> {
      if (c.steps.isEmpty()) return;
      sheet.close();
      done.with(c);
    });
    if (!fresh) sheet.go(T.s("Delete this combo"), "trash", Kit.DANGER, () -> done.with(null));
    say();
    sheet.show();
  }

  private void keys(String[] names, int[] bits, int gap) {
    LinearLayout r = k.row();
    for (int i = 0; i < names.length; i++) {
      if (i > 0) k.gap(r, 6);
      k.add(r, key(names[i], bits[i]), 0, 50, 1);
    }
    k.put(sheet.body, r);
  }

  private void knobs(List<Machine.Knob> l) {
    LinearLayout r = k.row();
    for (int i = 0; i < l.size(); i++) {
      if (i > 0) k.gap(r, 8);
      k.add(r, key(l.get(i).name, 1 << l.get(i).bit), 0, 54, 1);
    }
    k.put(sheet.body, r);
  }

  private TextView key(String name, int bits) {
    TextView v = k.fit(k.strong(name, 17, Ink.TEXT));
    v.setGravity(Gravity.CENTER);
    v.setBackground(Ink.touch(k.density, Ink.RAISED, 11, 0xff38465a));
    v.setContentDescription(name);
    k.act(v, () -> press(bits));
    return v;
  }

  private static final int CROSS = 1 << Machine.UP | 1 << Machine.DOWN | 1 << Machine.LEFT | 1 << Machine.RIGHT;

  private void press(int bits) {
    int last = c.steps.size() - 1;
    if (last < 0 || next) {
      if (c.steps.size() >= Combo.STEPS) return;
      c.steps.add(bits);
      if (last == 0 && c.way == Combo.HOLD) c.way = Combo.ONCE; // A sequence, most times, is a blow.
    } else {
      int b = c.steps.get(last);
      // The cross points to one side only; and a button that is already there leaves.
      if ((bits & CROSS) != 0) b = (b & CROSS) == bits ? b & ~CROSS : b & ~CROSS | bits;
      else b ^= bits;
      if (b == 0) c.steps.remove(last);
      else c.steps.set(last, b);
    }
    next = false;
    say();
  }

  private void less() {
    if (next) next = false;
    else if (!c.steps.isEmpty()) c.steps.remove(c.steps.size() - 1);
    say();
  }

  private void say() {
    String t = c.told(s.m, s.six);
    line.setText(t.isEmpty() ? "…" : next ? t + "   …" : t);
    line.setTextColor(t.isEmpty() ? Ink.DIM : Ink.LIME);
    ok.setEnabled(!t.isEmpty());
    rest();
  }

  // ---- How it does it, and how it looks --------------------------------------------------------------------------

  private void head(String name) {
    k.gap(more, 11);
    k.put(more, k.strong(name, 13.5f, Ink.LIME));
    k.gap(more, 6);
  }

  private void rest() {
    more.removeAllViews();
    if (c.steps.isEmpty()) return;
    boolean many = c.steps.size() > 1;
    head(T.s("While the finger is on it"));
    k.put(more, s.choices(new String[] {many ? T.s("Hold the last one") : T.s("Hold them"), T.s("Only once"), T.s("Over and over")}, c.way, n -> {
      c.way = n;
      rest();
    }));
    if (many || c.way != Combo.HOLD) {
      head(T.s("Speed"));
      k.put(more, s.choices(new String[] {T.s("Quick"), T.s("Normal"), T.s("Slow~2")}, c.pace, n -> {
        c.pace = n;
        rest();
      }));
    }
    if (c.sided()) {
      k.gap(more, 9);
      k.put(more, k.button(T.s("Turn it to the other side: ← and → change places"), "swap", Kit.SECOND, () -> {
        c.flip();
        say();
      }));
    }
    head(T.s("The button"));
    LinearLayout r = k.row();
    k.add(r, new Look(), 74, 74);
    k.gap(r, 12);
    LinearLayout col = k.col();
    k.put(col, k.button(c.name.isEmpty() ? T.s("Give it a name") : T.s("Name: {0}", c.name), "edit", Kit.SECOND, () -> k.ask(T.s("Name of the button"), T.s("Up to 9 letters"), c.name, T.s("Save"), x -> {
      c.name = x.length() > 9 ? x.substring(0, 9) : x;
      rest();
    })));
    k.gap(col, 8);
    k.put(col, s.choices(new String[] {T.s("Round"), T.s("Long")}, c.wide ? 1 : 0, n -> {
      c.wide = n == 1;
      rest();
    }));
    k.add(r, col, 0, -2, 1);
    k.put(more, r);
    k.gap(more, 10);
    r = k.row();
    for (int i = 0; i < Combo.COLORS.length; i++) {
      if (i > 0) k.push(r);
      k.add(r, new Dot(i), 42, 42);
    }
    k.put(more, r);
    head(T.s("Where it is"));
    k.put(more, s.choices(new String[] {T.s("Only in this game"), T.s("In all of {0}", s.m.title())}, c.only ? 0 : 1, n -> {
      c.only = n == 0;
      rest();
    }));
    k.gap(more, 9);
    k.put(more, k.button(c.button == 0 ? T.s("Also on a button of the Bluetooth controller") : T.s("On the Bluetooth controller: {0}", Combo.button(c.button)), "pad", Kit.SECOND, this::hear));
    k.gap(more, 4);
    sheet.fit();
  }

  /** The button as it will be. */
  private final class Look extends View {
    Look() {
      super(s);
      setContentDescription(c.label(s.m, s.six));
    }

    protected void onDraw(Canvas o) {
      float w = getWidth(), h = getHeight();
      Skin skin = Skin.of(s.p.getString("material", "noite"));
      if (c.wide) skin.pill(o, w / 2, h / 2, w - 4, (w - 4) * .4f, c.label(s.m, s.six), null, k.semi, false, skin.combo(c.color));
      else skin.round(o, w / 2, h / 2, w - 4, skin.combo(c.color), c.label(s.m, s.six), k.semi, false);
    }
  }

  private final class Dot extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int n;

    Dot(int n) {
      super(s);
      this.n = n;
      setContentDescription(T.s("Color {0}", n + 1));
      k.act(this, () -> {
        c.color = n;
        rest();
      });
    }

    protected void onDraw(Canvas o) {
      float x = getWidth() / 2f, y = getHeight() / 2f, u = k.density;
      if (c.color == n) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.6f * u);
        p.setColor(Ink.LIME);
        o.drawCircle(x, y, x - 3 * u, p);
        p.setStyle(Paint.Style.FILL);
      }
      p.setColor(Skin.of(s.p.getString("material", "noite")).combo(n));
      o.drawCircle(x, y, x - 8 * u, p);
    }
  }

  // ---- On a controller that is not on the screen -------------------------------------------------------------------

  private void hear() {
    Kit.Sheet a = k.sheet(T.s("Bluetooth controller"));
    a.say(T.s("Press the button of the controller that will do this combo. It stops doing what it did before."));
    a.dialog.setOnKeyListener((d, code, e) -> {
      if (!Keys.outside(e.getDevice(), code)) return false;
      if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) took(a, code);
      return true;
    });
    a.dialog.getWindow().getDecorView().setOnGenericMotionListener((v, e) -> {
      int t = Keys.trigger(e);
      if (t != 0) took(a, t);
      return t != 0;
    });
    if (c.button != 0) a.go(T.s("Leave it only on the screen"), null, Kit.SECOND, () -> {
      c.button = 0;
      rest();
    });
    a.go(T.s("Cancel"), null, Kit.GHOST, () -> {});
    a.show();
  }

  private void took(Kit.Sheet a, int key) {
    if (!a.on()) return;
    a.close();
    c.button = key;
    rest();
  }
}
