package os.cloudpanels.notes;

import android.graphics.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The lists, side by side, and one of them open. */
final class Lists {
  private final Planner a;
  private final Kit k;
  private final Store store;
  private Store.List_ now;
  private boolean typing;
  private int scrolled;
  /** Where the new line is written, and what was in it when the screen had to be made again. */
  private EditText field;
  private String half = "";

  Lists(Planner a) {
    this.a = a;
    k = a.k;
    store = a.store;
  }

  void open(Store.List_ l) {
    now = l;
    scrolled = 0;
    field = null;
    half = "";
  }

  /** The screen will be made again: a line half written is not lost, nor the keyboard. */
  void leaving() {
    if (field == null) return;
    typing |= field.hasFocus() && a.findViewById(android.R.id.content).getPaddingBottom() > 0; // The keyboard is open.
    half = field.getText().toString();
    field = null;
  }

  /** True when a list was open. */
  boolean back() {
    if (now == null) return false;
    now = null;
    field = null;
    a.show();
    return true;
  }

  View view() {
    if (now != null && !store.lists.contains(now)) now = null;
    return now == null ? all() : one();
  }

  private View all() {
    boolean narrow = k.width() < 460;
    LinearLayout v = k.col();
    LinearLayout mine = a.head(v, T.s("Lists"), null);
    k.add(mine, k.icon("find", T.s("Search"), 22, Ink.MUTED, 0, a::find), 46, 46);
    k.gap(mine, 6);
    k.add(mine, k.button(narrow ? "" : T.s("New"), "plus", Kit.MAIN, this::fresh), -2, 44).setContentDescription(T.s("New list"));
    ScrollView s = new ScrollView(a);
    s.setVerticalFadingEdgeEnabled(false);
    LinearLayout in = k.pad(k.col(), narrow ? 12 : 18, 8, narrow ? 12 : 18, 18);
    s.addView(in);
    k.add(v, s, -1, 0, 1);
    if (store.lists.isEmpty()) {
      k.gap(in, 60);
      ImageView p = new ImageView(a);
      p.setImageDrawable(k.glyph("list", 58, 0xff31506a));
      LinearLayout c = k.col();
      c.setGravity(Gravity.CENTER_HORIZONTAL);
      k.add(c, p, 60, 60);
      k.gap(c, 16);
      k.add(c, k.title(T.s("No lists yet"), 22), -2, -2);
      k.gap(c, 8);
      TextView t = k.text(T.s("Shopping, what to read, what to draw, what to take. Touch New, or start with one of these."), 15, Ink.MUTED);
      t.setGravity(Gravity.CENTER);
      k.add(c, t, 380, -2);
      k.gap(c, 18);
      LinearLayout r = k.row();
      String[] names = {T.s("Shopping"), T.s("To read"), T.s("To draw")};
      for (int i = 0; i < 3; i++) {
        String n = names[i];
        int color = Store.COLORS[i];
        if (i > 0) k.gap(r, 9);
        k.add(r, k.button(n, Kit.SECOND, () -> add(n, color)), -2, 46);
      }
      k.add(c, r, -2, -2);
      k.put(in, c);
      return v;
    }
    int columns = k.land() ? 3 : narrow ? 1 : 2;
    LinearLayout[] col = new LinearLayout[columns];
    LinearLayout r = k.row();
    r.setGravity(Gravity.TOP);
    for (int i = 0; i < columns; i++) {
      if (i > 0) k.gap(r, 12);
      k.add(r, col[i] = k.col(), 0, -2, 1);
    }
    k.put(in, r);
    int[] high = new int[columns];
    for (Store.List_ l : store.lists) {
      int c = 0;
      for (int i = 1; i < columns; i++) if (high[i] < high[c]) c = i;
      k.put(col[c], card(l));
      k.gap(col[c], 12);
      high[c] += 3 + Math.min(6, Math.max(1, l.rows.size()));
    }
    return v;
  }

  private View card(Store.List_ l) {
    LinearLayout c = k.pad(k.col(), 15, 13, 13, 13);
    c.setBackground(Ink.touch(k.density, Ink.mix(0xff141d29, l.color, .1f), 16, Ink.mix(0xff1e2a39, l.color, .25f)));
    LinearLayout h = k.row();
    k.add(h, k.one(k.strong(l.name, 17, Ink.TEXT)), 0, -2, 1);
    k.gap(h, 8);
    k.add(h, k.strong("" + l.left(), 14, l.color), -2, -2);
    k.put(c, h);
    k.gap(c, 9);
    int n = 0;
    for (Store.Row w : l.rows) {
      if (w.done) continue;
      if (n++ >= 6) break;
      LinearLayout r = k.pad(k.row(), 0, 4);
      View dot = new View(a);
      dot.setBackground(Ink.box(k.density, 0, 5, Ink.alpha(l.color, .8f)));
      k.add(r, dot, 14, 14);
      k.gap(r, 9);
      k.add(r, k.one(k.text(w.text, 14, 0xffd9e0ea)), 0, -2, 1);
      k.put(c, r);
    }
    if (l.left() > 6) k.put(c, k.text(T.s("{0} more", l.left() - 6), 12.5f, Ink.DIM));
    if (l.left() == 0) k.put(c, k.text(l.rows.isEmpty() ? T.s("Empty") : T.s("All done"), 13.5f, Ink.DIM));
    c.setContentDescription(T.s("List {0}", l.name));
    k.act(c, () -> {
      open(l);
      a.show();
    });
    k.hold(c, () -> options(l));
    return c;
  }

  private void fresh() {
    k.ask(T.s("New list"), T.s("Name"), "", T.s("Create"), n -> add(n, Store.COLORS[store.lists.size() % Store.COLORS.length]));
  }

  private void add(String name, int color) {
    Store.List_ l = new Store.List_();
    l.name = name.length() > 60 ? name.substring(0, 60) : name;
    l.color = color;
    store.lists.add(0, l);
    store.changed(false);
    open(l);
    typing = true;
    a.show();
  }

  private void options(Store.List_ l) {
    Kit.Sheet s = k.sheet(l.name);
    LinearLayout r = k.row();
    for (int c : Store.COLORS) {
      FrameLayout f = new FrameLayout(a);
      View v = new View(a);
      v.setBackground(Ink.box(k.density, c, 14, l.color == c ? 0xffffffff : 0));
      f.addView(v, new FrameLayout.LayoutParams(k.dp(27), k.dp(27), Gravity.CENTER));
      f.setContentDescription(T.s("List color"));
      k.act(f, () -> {
        l.color = c;
        s.close();
        store.changed();
      });
      k.add(r, f, 0, 46, 1);
    }
    k.put(s.body, r);
    s.go(T.s("Rename"), "edit", Kit.SECOND, () -> k.ask(T.s("List name"), T.s("Name"), l.name, T.s("Save"), n -> {
      l.name = n.length() > 60 ? n.substring(0, 60) : n;
      store.changed();
    }));
    boolean some = false;
    for (Store.Row w : l.rows) some |= w.done;
    if (some) {
      s.go(T.s("Uncheck everything"), "reset", Kit.SECOND, () -> {
        for (Store.Row w : l.rows) w.done = false;
        store.changed();
      });
      s.go(T.s("Remove what is done"), "check", Kit.SECOND, () -> {
        for (Iterator<Store.Row> i = l.rows.iterator(); i.hasNext(); ) if (i.next().done) i.remove();
        store.changed();
      });
    }
    s.go(T.s("Delete the list"), "trash", Kit.DANGER, () -> k.confirm(T.s("Delete “{0}”?", l.name), T.s("There is no way back."), T.s("Delete"), Kit.DANGER, () -> {
      store.lists.remove(l);
      store.changed();
    }));
    s.show();
  }

  // ---- One list ----------------------------------------------------------------------------------------

  private View one() {
    boolean narrow = k.width() < 460;
    LinearLayout v = k.col();
    LinearLayout mine = a.head(v, now.name, this::back);
    k.add(mine, k.icon("more", T.s("List options"), 22, Ink.MUTED, 0, () -> options(now)), 46, 46);
    ScrollView s = new ScrollView(a);
    s.setVerticalFadingEdgeEnabled(false);
    LinearLayout in = k.pad(k.col(), narrow ? 10 : 18, 4, narrow ? 10 : 18, 20);
    s.addView(in);
    // What is still to be done first; the new line right after it.
    List<Store.Row> open = new ArrayList<>(), done = new ArrayList<>();
    for (Store.Row w : now.rows) (w.done ? done : open).add(w);
    for (Store.Row w : open) {
      k.put(in, line(w));
      k.gap(in, 6);
    }
    LinearLayout add = k.pad(k.row(), 12, 2, 6, 2);
    add.setBackground(Ink.box(k.density, 0xff0c141e, 12, 0xff2c394b));
    ImageView p = new ImageView(a);
    p.setImageDrawable(k.glyph("plus", 20, now.color));
    k.add(add, p, 22, 22);
    k.gap(add, 8);
    EditText e = field = k.field(T.s("One more line"), half, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 200);
    e.setSingleLine();
    e.setBackgroundColor(0);
    k.add(add, e, 0, 50, 1);
    k.add(add, k.icon("pen", T.s("Write the list with the pen"), 21, now.color, 0, () -> a.quill(-1, now.name, r -> written(now, r.text), () -> k.keyboard(e))), 44, 46);
    k.put(in, add);
    k.enter(e, () -> {
      String t = e.getText().toString().trim();
      if (t.isEmpty()) return;
      Store.Row w = new Store.Row();
      w.text = t;
      int last = 0;
      for (int i = 0; i < now.rows.size(); i++) if (!now.rows.get(i).done) last = i + 1;
      now.rows.add(last, w);
      store.changed(false);
      // Only the new line comes in: the field stays where it is, with the keyboard open for the next one.
      View r = k.put(in, line(w));
      k.gap(in, 6);
      View g = in.getChildAt(in.getChildCount() - 1);
      in.removeView(r);
      in.removeView(g);
      int here = in.indexOfChild(add);
      in.addView(r, here);
      in.addView(g, here + 1);
      e.setText("");
      s.post(() -> {
        int low = add.getBottom() + k.dp(14) - s.getHeight();
        if (low > s.getScrollY()) s.smoothScrollTo(0, low);
      });
    });
    if (typing) {
      typing = false;
      e.setSelection(e.length());
      k.keyboard(e);
    }
    if (!done.isEmpty()) {
      k.gap(in, 18);
      k.put(in, k.strong(done.size() + (done.size() == 1 ? T.s(" done") : T.s(" done~2")), 13, Ink.DIM));
      k.gap(in, 8);
      for (Store.Row w : done) {
        k.put(in, line(w));
        k.gap(in, 6);
      }
    }
    k.add(v, s, -1, 0, 1);
    int to = scrolled;
    s.post(() -> s.scrollTo(0, to));
    s.getViewTreeObserver().addOnScrollChangedListener(() -> {
      if (s.isShown()) scrolled = s.getScrollY();
    });
    return v;
  }

  private View line(Store.Row w) {
    LinearLayout r = k.pad(k.row(), 10, 5, 4, 5);
    r.setMinimumHeight(k.dp(52));
    r.setBackground(Ink.touch(k.density, w.done ? 0xff101722 : 0xff151f2c, 12, 0));
    ImageView b = new ImageView(a);
    b.setScaleType(ImageView.ScaleType.CENTER);
    if (w.done) b.setImageDrawable(k.glyph("check", 16, Ink.ONLIME));
    b.setBackground(Ink.touch(k.density, w.done ? Ink.alpha(now.color, .7f) : 0x00101010, 8, now.color));
    b.setContentDescription((w.done ? T.s("Done: ") : T.s("To do: ")) + w.text);
    k.act(b, () -> {
      w.done = !w.done;
      store.changed();
    });
    k.add(r, b, 28, 28);
    k.gap(r, 13);
    LinearLayout t = k.col();
    TextView x = k.text(w.text, 16, w.done ? Ink.DIM : Ink.TEXT);
    if (w.done) x.setPaintFlags(x.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
    k.put(t, x);
    if (w.day != 0) {
      k.gap(t, 2);
      boolean late = !w.done && w.day < Days.today();
      k.put(t, k.text(Agenda.big(Days.near(w.day)) + (w.at >= 0 ? ", " + Days.hour(w.at) : "") + (w.warn >= 0 ? T.s("   ·   with a reminder") : ""), 12.5f, late ? Ink.RED : Ink.MUTED));
    }
    k.add(r, t, 0, -2, 1);
    ImageView d = k.icon("drag", T.s("Move: {0}", w.text), 19, 0xff5a6a7e, 0, () -> {});
    k.add(r, d, 44, 42);
    if (!w.done) drag(d, r, w);
    k.act(r, () -> change(w));
    return r;
  }

  /** What was written with the pen: each line of it is one of the list. */
  private void written(Store.List_ l, String text) {
    int last = 0;
    for (int i = 0; i < l.rows.size(); i++) if (!l.rows.get(i).done) last = i + 1;
    for (String s : Pen.lines(text)) {
      Store.Row w = new Store.Row();
      w.text = s;
      l.rows.add(last++, w);
    }
    store.changed();
  }

  private void change(Store.Row w) {
    Kit.Sheet s = k.sheet(T.s("Line"));
    EditText e = k.field(T.s("What it is"), w.text, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 200);
    k.put(s.body, e);
    k.gap(s.body, 10);
    LinearLayout in = k.put(s.body, k.col());
    int[] v = {w.day, w.at, w.warn};
    Runnable[] fill = new Runnable[1];
    fill[0] = () -> {
      in.removeAllViews();
      LinearLayout r = k.row();
      k.add(r, k.select(v[0] == 0 ? T.s("No date") : Agenda.big(Days.near(v[0])), () -> Editor.pick(k, v[0] == 0 ? Days.today() : v[0], d -> {
        v[0] = d;
        fill[0].run();
      })), 0, 44, 1);
      if (v[0] != 0) {
        k.gap(r, 8);
        k.add(r, k.select(v[1] < 0 ? T.s("No time") : Days.hour(v[1]), () -> Editor.clock(k, T.s("What time"), v[1], true, m -> {
          v[1] = m;
          v[2] = Editor.suits(v[2], m);
          fill[0].run();
        })), 0, 44, 1);
      }
      k.put(in, r);
      if (v[0] != 0) {
        k.gap(in, 9);
        LinearLayout q = k.row();
        k.add(q, Editor.warn(k, v[2], v[1], n -> {
          v[2] = n;
          fill[0].run();
        }), 0, 44, 1);
        k.gap(q, 8);
        k.add(q, k.button(T.s("Remove the date"), Kit.SECOND, () -> {
          v[0] = 0;
          v[1] = v[2] = -1;
          fill[0].run();
        }), 0, 44, 1);
        k.put(in, q);
      }
      s.fit();
    };
    fill[0].run();
    k.gap(s.body, 12);
    LinearLayout b = k.row();
    k.add(b, k.button(T.s("Delete"), "trash", Kit.DANGER, () -> {
      s.close();
      now.rows.remove(w);
      store.changed();
    }), 0, 50, 1);
    k.gap(b, 10);
    k.add(b, k.button(T.s("Save"), "check", Kit.MAIN, () -> {
      String t = e.getText().toString().trim();
      if (!t.isEmpty()) w.text = t;
      w.day = v[0];
      w.at = v[1];
      w.warn = v[2];
      s.close();
      store.changed();
    }), 0, 50, 1.4f);
    k.put(s.body, b);
    s.show();
  }

  /** By its handle the line goes up and down. */
  private void drag(View handle, View line, Store.Row w) {
    float[] y = new float[1];
    handle.setOnTouchListener((v, e) -> {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          v.getParent().requestDisallowInterceptTouchEvent(true);
          y[0] = e.getRawY();
          line.setAlpha(.8f);
          return true;
        case MotionEvent.ACTION_MOVE:
          line.setTranslationY(e.getRawY() - y[0]);
          return true;
        case MotionEvent.ACTION_UP: {
          ViewGroup in = (ViewGroup) line.getParent();
          float mid = line.getY() + line.getHeight() / 2f;
          int to = 0, at = 0;
          List<Store.Row> open = new ArrayList<>();
          for (Store.Row x : now.rows) if (!x.done) open.add(x);
          // The lines and the gaps between them take turns.
          for (int i = 0; i < open.size(); i++) {
            View c = in.getChildAt(i * 2);
            if (c == line) {
              at = i;
              continue;
            }
            if (c.getTop() + c.getHeight() / 2f < mid) to++;
          }
          if (to != at) {
            open.remove(w);
            open.add(to, w);
            List<Store.Row> all = new ArrayList<>(open);
            for (Store.Row x : now.rows) if (x.done) all.add(x);
            now.rows.clear();
            now.rows.addAll(all);
            store.changed();
          } else {
            line.setTranslationY(0);
            line.setAlpha(1);
          }
          return true;
        }
        default:
          line.setTranslationY(0);
          line.setAlpha(1);
          return true;
      }
    });
  }
}
