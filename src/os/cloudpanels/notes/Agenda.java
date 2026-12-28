package os.cloudpanels.notes;

import android.content.Intent;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The days: one, a week of them as in a paper agenda, or the whole month. */
final class Agenda {
  private static final int DAY = 0, WEEK = 1, MONTH = 2, HOUR = 58;
  private final Planner a;
  private final Kit k;
  private final Store store;
  private int mode, at;
  private int scrolled = -1;

  Agenda(Planner a) {
    this.a = a;
    k = a.k;
    store = a.store;
    mode = a.p.getInt("agendaModo", MONTH);
    at = Days.today();
  }

  /** The day that is open. */
  int at() {
    return at;
  }

  /** Goes to this day. */
  void day(int d) {
    at = d;
    set(DAY);
  }

  private void set(int m) {
    mode = m;
    scrolled = -1;
    a.p.edit().putInt("agendaModo", m).apply();
  }

  /** The next one, or the one before. */
  void move(int by) {
    if (mode == DAY) at += by;
    else if (mode == WEEK) at += 7 * by;
    else {
      int[] d = Days.date(at);
      int m = d[1] - 1 + by, y = d[0] + (m < 0 ? -1 : m > 11 ? 1 : 0);
      m = (m + 12) % 12;
      at = Days.of(y, m + 1, Math.min(d[2], Days.month(y, m + 1)));
    }
    scrolled = -1;
    a.show();
  }

  View view() {
    boolean narrow = k.width() < 460;
    LinearLayout v = k.col();
    LinearLayout mine = a.head(v, T.s("Planner"), null);
    k.add(mine, k.icon("find", T.s("Search"), 22, Ink.MUTED, 0, a::find), 46, 46);
    k.gap(mine, 2);
    k.add(mine, k.icon("pen", T.s("Plan with the pen"), 22, Ink.SKY, 0x1c8fd3ff, () -> a.quill(at, "", a::wrote, () -> new Editor(a).fresh(at, -1))), 46, 44);
    k.gap(mine, 8);
    k.add(mine, k.button(narrow ? "" : T.s("Add~3"), "plus", Kit.MAIN, () -> new Editor(a).fresh(at, -1)), -2, 44).setContentDescription(T.s("Add~3"));
    LinearLayout r = k.pad(k.row(), narrow ? 8 : 16, 4, narrow ? 10 : 20, 10);
    k.add(r, k.icon("previous", T.s("Before"), 20, Ink.TEXT, 0, () -> move(-1)), 38, 44);
    TextView t = k.fit(k.strong(name(), narrow ? 15 : 17, Ink.TEXT));
    t.setGravity(Gravity.CENTER);
    k.act(t, () -> Editor.pick(k, at, d -> {
      at = d;
      scrolled = -1;
      a.show();
    }));
    t.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    k.add(r, t, 0, 44, 1);
    k.add(r, k.icon("next", T.s("Later"), 20, Ink.TEXT, 0, () -> move(1)), 38, 44);
    k.gap(r, 6);
    if (at != Days.today() || narrow) {
      k.add(r, k.chip(T.s("Today"), at == Days.today(), () -> {
        at = Days.today();
        scrolled = -1;
        a.show();
      }), -2, 40);
      k.gap(r, 8);
    }
    LinearLayout tabs = k.tabs(new String[] {T.s("Day"), T.s("Week"), T.s("Month")}, null, mode, n -> {
      set(n);
      a.show();
    });
    if (!narrow) k.add(r, tabs, -2, -2);
    k.put(v, r);
    if (narrow) {
      LinearLayout q = k.pad(k.row(), 12, 0, 12, 10);
      q.setGravity(Gravity.CENTER);
      k.add(q, tabs, -2, -2);
      k.put(v, q);
    }
    k.add(v, mode == DAY ? one() : mode == WEEK ? week() : month(), -1, 0, 1);
    return v;
  }

  private String name() {
    int[] d = Days.date(at);
    if (mode == MONTH) return big(Days.monthly(d[0], d[1]));
    if (mode == WEEK) {
      int[] f = Days.date(Days.begin(at)), l = Days.date(Days.begin(at) + 6);
      return Days.yearly(f[1] != l[1] ? T.s("{1} {0} to {3} {2}", f[2], Days.MON[f[1] - 1], l[2], Days.MON[l[1] - 1]) : T.s("{2} {0} to {1}", f[2], l[2], Days.MONTHS[l[1] - 1]), l[0]);
    }
    return Days.yearly(big(k.width() < 700 && at != Days.today() ? Days.brief(at) : Days.whole(at)), d[0]);
  }

  static String big(String s) {
    return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
  }

  private static final int DAYOFF = 0xffff9f8f;

  /** A page written by hand for this day. */
  private File note(int d) {
    return new File(new File(Notebook.root(a), Notebook.DAYS), "d" + d + ".folha");
  }

  private void write(int d) {
    a.startActivity(new Intent(a, Writer.class).putExtra("caderno", Notebook.DAYS).putExtra("dia", d));
  }

  // ---- The month ----------------------------------------------------------------------------------------

  private View month() {
    int[] d = Days.date(at);
    int first = Days.of(d[0], d[1], 1), start = Days.begin(first), rows = (first - start + Days.month(d[0], d[1]) + 6) / 7;
    LinearLayout v = k.pad(k.col(), k.width() < 460 ? 6 : 14, 0, k.width() < 460 ? 6 : 14, 10);
    LinearLayout h = k.row();
    for (int i = 0; i < 7; i++) {
      int w = (i + Days.FIRST) % 7;
      TextView t = k.strong(Days.SHORT[w], 12, w == 0 || w == 6 ? Ink.DIM : Ink.MUTED);
      t.setGravity(Gravity.CENTER);
      k.add(h, t, 0, 24, 1);
    }
    k.put(v, h);
    k.gap(v, 4);
    for (int y = 0; y < rows; y++) {
      LinearLayout r = k.row();
      for (int x = 0; x < 7; x++) {
        k.add(r, new Cell(start + y * 7 + x, d[1]), 0, -1, 1);
        if (x < 6) k.gap(r, 4);
      }
      k.add(v, r, -1, 0, 1);
      if (y < rows - 1) k.gap(v, 4);
    }
    return v;
  }

  /** A day of the month, with as much as fits in it. */
  private final class Cell extends View {
    private final int day;
    private final boolean in;
    private final List<Store.Item> all;
    private final String feast;
    private final boolean pen;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.text.TextPaint w = new android.text.TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Cell(int day, int month) {
      super(a);
      this.day = day;
      in = Days.date(day)[1] == month;
      all = store.day(day);
      feast = Days.holiday(day);
      pen = note(day).isFile();
      StringBuilder s = new StringBuilder(Days.whole(day));
      if (feast != null) s.append(", ").append(feast);
      for (Store.Item i : all) s.append(". ").append(i.title);
      setContentDescription(s);
      setBackground(Ink.touch(k.density, day == Days.today() ? 0xff1b3346 : in ? 0xff141d29 : 0xff0f161f, 10, day == at ? Ink.SKY : day == Days.today() ? 0xff3a6f91 : 0xff1e2a39));
      k.act(this, () -> {
        if (at == day) set(DAY);
        at = day;
        if (mode == DAY || all.isEmpty() && !pen) set(DAY);
        a.show();
      });
      k.hold(this, () -> new Editor(a).fresh(day, -1));
    }

    protected void onDraw(Canvas c) {
      float u = k.density, wide = getWidth(), high = getHeight(), x = 7 * u, y = 20 * u;
      boolean off = feast != null || Days.week(day) == 0;
      w.setTypeface(k.semi);
      w.setTextSize(14.5f * u);
      w.setColor(!in ? 0xff4d5b6d : off ? DAYOFF : Ink.TEXT);
      c.drawText("" + Days.date(day)[2], x, y, w);
      if (pen) {
        Ink.Glyph g = k.glyph("pen", 13, 0xffd8c79a);
        g.setBounds(0, 0, k.dp(13), k.dp(13));
        c.save();
        c.translate(wide - 19 * u, 8 * u);
        g.draw(c);
        c.restore();
      }
      y += 7 * u;
      w.setTypeface(k.medium);
      w.setTextSize(10.5f * u);
      float line = 15.5f * u;
      if (feast != null && y + line < high) {
        // In two lines when it does not fit in one, and a little smaller for a long word.
        w.setColor(in ? 0xccff9f8f : 0x66ff9f8f);
        float room = wide - 2 * x + 4 * u;
        int b = -1;
        if (w.measureText(feast) > room) {
          b = feast.lastIndexOf(' ', w.breakText(feast, true, room, null));
          if (b < 1) b = feast.indexOf(' ');
        }
        for (String s : b < 1 ? new String[] {feast} : new String[] {feast.substring(0, b), feast.substring(b + 1)}) {
          if (y + line >= high) break;
          w.setTextSize(10.5f * u * Math.max(.78f, Math.min(1, room / w.measureText(s))));
          c.drawText(cut(s, room), x, y + 11 * u, w);
          w.setTextSize(10.5f * u);
          y += s.length() == feast.length() || feast.endsWith(s) ? line : 12.5f * u;
        }
      }
      for (int i = 0; i < all.size(); i++) {
        if (y + line * (i < all.size() - 1 ? 2 : 1) > high - 2 * u) {
          w.setColor(Ink.DIM);
          c.drawText("+" + (all.size() - i), x, y + 11 * u, w);
          break;
        }
        Store.Item q = all.get(i);
        boolean ok = q.task && q.ticked(day);
        p.setColor(Ink.alpha(q.color, ok ? .07f : .2f));
        r.set(3.5f * u, y + 1 * u, wide - 3.5f * u, y + line - 1 * u);
        c.drawRoundRect(r, 3.5f * u, 3.5f * u, p);
        p.setColor(Ink.alpha(q.color, ok ? .35f : 1));
        r.right = 6 * u;
        c.drawRoundRect(r, 1.5f * u, 1.5f * u, p);
        w.setColor(ok ? Ink.DIM : in ? Ink.TEXT : Ink.DIM);
        w.setStrikeThruText(ok);
        c.drawText(cut(q.title, wide - 13 * u), 9 * u, y + 11.3f * u, w);
        w.setStrikeThruText(false);
        y += line;
      }
    }

    private String cut(String s, float room) {
      int n = w.breakText(s, true, room, null);
      return n < s.length() ? s.substring(0, n) : s;
    }
  }

  // ---- The week, as in a paper agenda ---------------------------------------------------------------------

  private View week() {
    boolean land = k.land();
    int columns = land ? 4 : 2, from = Days.begin(at);
    LinearLayout v = k.pad(k.col(), 14, 0, 14, 12);
    LinearLayout r = null;
    for (int i = 0; i < 8; i++) {
      if (i % columns == 0) {
        if (r != null) k.gap(v, 10);
        k.add(v, r = k.row(), -1, 0, 1);
      } else k.gap(r, 10);
      k.add(r, i < 7 ? box(from + i) : loose(), 0, -1, 1);
    }
    return v;
  }

  private View box(int d) {
    boolean now = d == Days.today();
    LinearLayout c = k.pad(k.col(), 11, 9, 9, 7);
    c.setBackground(Ink.touch(k.density, now ? 0xff1b3346 : 0xff141d29, 14, now ? 0xff3a6f91 : 0xff1e2a39));
    LinearLayout h = k.row();
    String feast = Days.holiday(d);
    k.add(h, k.strong("" + Days.date(d)[2], 21, feast != null || Days.week(d) == 0 ? DAYOFF : Ink.TEXT), -2, -2);
    k.gap(h, 8);
    k.add(h, k.one(k.text(feast != null ? feast : Days.WEEK[Days.week(d)].replace("-feira", ""), 13, feast != null ? 0xccff9f8f : Ink.MUTED)), 0, -2, 1);
    if (note(d).isFile()) {
      ImageView p = new ImageView(a);
      p.setImageDrawable(k.glyph("pen", 15, 0xffd8c79a));
      k.add(h, p, 16, 16);
    }
    k.put(c, h);
    k.gap(c, 7);
    List<Store.Item> all = store.day(d);
    int most = k.land() ? 7 : 5;
    for (int i = 0; i < Math.min(all.size(), all.size() > most ? most - 1 : most); i++) k.put(c, small(all.get(i), d));
    if (all.size() > most) k.put(c, k.text(T.s("{0} more", all.size() - most + 1), 12, Ink.DIM));
    c.setContentDescription(Days.whole(d));
    k.act(c, () -> {
      day(d);
      a.show();
    });
    k.hold(c, () -> new Editor(a).fresh(d, -1));
    return c;
  }

  private View small(Store.Item i, int d) {
    boolean ok = i.task && i.ticked(d);
    LinearLayout r = k.pad(k.row(), 0, 3);
    View bar = new View(a);
    bar.setBackground(Ink.box(k.density, Ink.alpha(i.color, ok ? .35f : 1), 2, 0));
    k.add(r, bar, 4, 16);
    k.gap(r, 7);
    if (i.from >= 0) {
      k.add(r, k.strong(Days.hour(i.from), 12, ok ? Ink.DIM : i.color), -2, -2);
      k.gap(r, 7);
    }
    TextView t = k.one(k.text(i.title, 13, ok ? Ink.DIM : Ink.TEXT));
    if (ok) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
    k.add(r, t, 0, -2, 1);
    return r;
  }

  /** The last box of the week: what the lists still ask for. */
  private View loose() {
    LinearLayout c = k.pad(k.col(), 11, 9, 9, 7);
    c.setBackground(Ink.touch(k.density, 0xff10261f, 14, 0xff1f4537));
    LinearLayout h = k.row();
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph("list", 18, 0xff7fe0c3));
    k.add(h, v, 20, 24);
    k.gap(h, 8);
    k.add(h, k.strong(T.s("Lists"), 15, Ink.TEXT), 0, -2, 1);
    k.put(c, h);
    k.gap(c, 7);
    int n = 0;
    for (Store.List_ l : store.lists)
      for (Store.Row q : l.rows) {
        if (q.done || q.day != 0 || n++ >= 5) continue;
        LinearLayout r = k.pad(k.row(), 0, 3);
        View dot = new View(a);
        dot.setBackground(Ink.box(k.density, 0, 4, l.color));
        k.add(r, dot, 12, 12);
        k.gap(r, 8);
        k.add(r, k.one(k.text(q.text, 13, Ink.TEXT)), 0, -2, 1);
        k.put(c, r);
      }
    if (n == 0) k.put(c, k.text(T.s("Nothing to cross off"), 13, Ink.DIM));
    k.act(c, () -> a.go(Planner.LISTS));
    c.setContentDescription(T.s("Lists"));
    return c;
  }

  // ---- One day --------------------------------------------------------------------------------------------------

  private View one() {
    boolean narrow = k.width() < 460, land = k.land();
    LinearLayout v = narrow ? k.col() : k.row();
    k.pad(v, narrow ? 12 : 16, 0, narrow ? 12 : 16, 10);
    LinearLayout left = k.col(), right = k.col();
    List<Store.Item> whole = new ArrayList<>(), hours = new ArrayList<>();
    for (Store.Item i : store.day(at)) (i.from < 0 ? whole : hours).add(i);
    ScrollView s = new ScrollView(a);
    s.setVerticalFadingEdgeEnabled(false);
    s.addView(hours(hours));
    String feast = Days.holiday(at);
    if (feast != null) {
      TextView t = k.strong(feast, 13.5f, DAYOFF);
      k.pad(t, 12, 9);
      t.setBackground(Ink.box(k.density, 0x1fff9f8f, 10, 0));
      k.put(left, t);
      k.gap(left, 8);
    }
    for (Store.Item i : whole) {
      k.put(left, row(i));
      k.gap(left, 6);
    }
    k.add(left, s, -1, 0, 1);
    if (narrow) {
      k.put(v, page(64));
      k.gap(v, 10);
      k.add(v, left, -1, 0, 1);
    } else {
      k.add(v, left, 0, -1, land ? 1.5f : 1.36f);
      k.gap(v, 14);
      k.add(right, page(0), -1, 0, 1);
      k.add(v, right, 0, -1, 1);
    }
    int now = Days.now(), to = scrolled >= 0 ? scrolled : k.dp(HOUR * (at == Days.today() ? Math.max(0, now / 60f - 1.5f) : hours.isEmpty() ? 7 : Math.max(0, hours.get(0).from / 60f - 1)));
    s.post(() -> s.scrollTo(0, to));
    s.getViewTreeObserver().addOnScrollChangedListener(() -> {
      if (s.isShown()) scrolled = s.getScrollY();
    });
    return v;
  }

  /** What takes the whole day, or only has a box to tick. */
  private View row(Store.Item i) {
    boolean ok = i.task && i.ticked(at);
    LinearLayout r = k.pad(k.row(), 10, 7, 8, 7);
    r.setBackground(Ink.touch(k.density, Ink.mix(0xff141d29, i.color, ok ? .04f : .16f), 10, 0));
    if (i.task) {
      r.addView(box(i, at));
      k.gap(r, 9);
    } else {
      View bar = new View(a);
      bar.setBackground(Ink.box(k.density, i.color, 2, 0));
      k.add(r, bar, 4, 24);
      k.gap(r, 10);
    }
    TextView t = k.most(k.text(i.title, 14.5f, ok ? Ink.DIM : Ink.TEXT), 2);
    if (ok) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
    k.add(r, t, 0, -2, 1);
    marks(r, i);
    r.setMinimumHeight(k.dp(42));
    r.setContentDescription(i.title);
    k.act(r, () -> open(i));
    return r;
  }

  private void marks(LinearLayout r, Store.Item i) {
    for (String s : new String[] {i.repeat != 0 ? "repeat" : null, i.warn >= 0 ? "bell" : null}) {
      if (s == null) continue;
      k.gap(r, 6);
      ImageView v = new ImageView(a);
      v.setImageDrawable(k.glyph(s, 14, Ink.MUTED));
      k.add(r, v, 15, 15);
    }
  }

  private void open(Store.Item i) {
    if (i.list != null) {
      a.lists.open(i.list);
      a.go(Planner.LISTS);
    } else new Editor(a).open(i, at);
  }

  /** The box to tick. */
  private View box(Store.Item i, int d) {
    ImageView v = new ImageView(a);
    boolean ok = i.ticked(d);
    v.setScaleType(ImageView.ScaleType.CENTER);
    if (ok) v.setImageDrawable(k.glyph("check", 15, Ink.ONLIME));
    v.setBackground(Ink.touch(k.density, ok ? i.color : 0x00101010, 7, i.color));
    v.setContentDescription((ok ? T.s("Done: ") : T.s("To do: ")) + i.title);
    k.act(v, () -> store.tick(i, d, !ok));
    v.setLayoutParams(new LinearLayout.LayoutParams(k.dp(25), k.dp(25)));
    return v;
  }

  /** The hours of the day, and over them what has an hour. */
  private View hours(List<Store.Item> all) {
    int left = 50;
    FrameLayout f = new FrameLayout(a) {
      private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

      protected void onDraw(Canvas c) {
        float u = k.density;
        p.setTypeface(k.medium);
        p.setTextSize(11.5f * u);
        for (int h = 0; h < 24; h++) {
          float y = h * HOUR * u + 8 * u;
          p.setColor(0xff1f2c3b);
          c.drawRect(left * u, y, getWidth(), y + Math.max(1, u), p);
          p.setColor(0xff172230);
          c.drawRect(left * u, y + HOUR * u / 2, getWidth(), y + HOUR * u / 2 + Math.max(1, u), p);
          p.setColor(h < 7 || h > 21 ? 0xff56657a : Ink.MUTED);
          c.drawText(String.format(Locale.US, "%02d:00", h), 4 * u, y + 4 * u, p);
        }
        if (at == Days.today()) {
          float y = Days.now() / 60f * HOUR * u + 8 * u;
          p.setColor(0xffff6b5e);
          c.drawCircle(left * u, y, 4 * u, p);
          c.drawRect(left * u, y - u, getWidth(), y + u, p);
        }
      }
    };
    f.setWillNotDraw(false);
    f.setMinimumHeight(k.dp(24 * HOUR + 20));
    float[] y0 = new float[1];
    f.setOnTouchListener((v, e) -> {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) y0[0] = e.getY();
      return false;
    });
    f.setContentDescription(T.s("Hours of the day"));
    k.act(f, () -> new Editor(a).fresh(at, Math.max(0, Math.min(23 * 60 + 30, (int) ((y0[0] - k.dp(8)) / k.dp(HOUR) * 2) * 30))));
    // Those that meet at the same time share the width.
    int width = k.width() < 460 ? k.width() - 24 : (int) ((k.width() - (k.land() ? 92 : 0) - 46) * (k.land() ? 1.5f / 2.5f : 1.36f / 2.36f));
    List<List<Store.Item>> groups = new ArrayList<>();
    int until = -1;
    for (Store.Item i : all) {
      if (groups.isEmpty() || i.from >= until) {
        groups.add(new ArrayList<>());
        until = -1;
      }
      groups.get(groups.size() - 1).add(i);
      until = Math.max(until, end(i));
    }
    for (List<Store.Item> g : groups) {
      List<Integer> ends = new ArrayList<>();
      Map<Store.Item, Integer> column = new HashMap<>();
      for (Store.Item i : g) {
        int c = 0;
        while (c < ends.size() && ends.get(c) > i.from) c++;
        if (c == ends.size()) ends.add(end(i));
        else ends.set(c, end(i));
        column.put(i, c);
      }
      int n = ends.size(), room = (width - left - 4) / n;
      for (Store.Item i : g) {
        boolean ok = i.task && i.ticked(at);
        int high = Math.max(27, (end(i) - i.from) * HOUR / 60 - 2);
        LinearLayout b = high < 46 ? k.row() : k.col();
        k.pad(b, 9, high < 46 ? 3 : 7, 6, 3);
        android.graphics.drawable.Drawable back = Ink.touch(k.density, Ink.mix(0xff141d29, i.color, ok ? .1f : .3f), 9, Ink.alpha(i.color, ok ? .2f : .65f));
        b.setBackground(back);
        TextView t = k.strong(i.title, 13.5f, ok ? Ink.DIM : Ink.TEXT);
        if (ok) t.setPaintFlags(t.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
        if (high < 46) {
          if (i.task) {
            View q = box(i, at);
            q.setLayoutParams(new LinearLayout.LayoutParams(k.dp(20), k.dp(20)));
            b.addView(q);
            k.gap(b, 7);
          }
          k.add(b, k.one(t), 0, -2, 1);
          k.gap(b, 6);
          if (room > 130) k.add(b, k.text(Days.hour(i.from), 12, Ink.MUTED), -2, -2);
        } else {
          LinearLayout l = k.row();
          if (i.task) {
            View q = box(i, at);
            q.setLayoutParams(new LinearLayout.LayoutParams(k.dp(20), k.dp(20)));
            l.addView(q);
            k.gap(l, 7);
          }
          k.add(l, k.most(t, high < 80 ? 1 : 3), 0, -2, 1);
          marks(l, i);
          k.put(b, l);
          k.gap(b, 3);
          k.put(b, k.one(k.text(i.when() + (i.note.isEmpty() ? "" : "   ·   " + i.note.replace('\n', ' ')), 12, Ink.MUTED)));
        }
        b.setContentDescription(i.title + ", " + i.when());
        k.act(b, () -> open(i));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.dp(room - 4), k.dp(high));
        lp.leftMargin = k.dp(left + 6 + column.get(i) * room);
        lp.topMargin = k.dp(9 + i.from * HOUR / 60);
        f.addView(b, lp);
      }
    }
    return f;
  }

  private static int end(Store.Item i) {
    return Math.min(1440, i.to > i.from ? Math.max(i.to, i.from + 25) : i.from + 30);
  }

  /** The page of the day: a small picture of what was written by hand. low: only a line of this height. */
  private View page(int low) {
    FrameLayout f = new FrameLayout(a);
    int back = Paper.back(0);
    f.setBackground(Ink.touch(k.density, back, 14, 0));
    File look = new File(new File(Notebook.root(a), Notebook.DAYS), "d" + at + ".jpg");
    boolean any = note(at).isFile() && look.isFile();
    LinearLayout c = k.pad(k.col(), 14, 12, 14, 12);
    LinearLayout h = k.row();
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph("pen", 19, 0xff6f5d33));
    k.add(h, v, 20, 22);
    k.gap(h, 8);
    k.add(h, k.fit(k.strong(T.s("Page of the day"), 14.5f, 0xff3b3322)), 0, -2, 1);
    k.put(c, h);
    if (any && low == 0) {
      Bitmap b = BitmapFactory.decodeFile(look.getPath());
      ImageView g = new ImageView(a);
      g.setImageBitmap(b);
      g.setScaleType(ImageView.ScaleType.FIT_START);
      k.gap(c, 8);
      k.add(c, g, -1, 0, 1);
    } else if (low == 0) {
      k.gap(c, 10);
      k.add(c, new View(a) {
        private final Paint p = new Paint();

        protected void onDraw(Canvas o) {
          p.setColor(0xffdccfb1);
          for (float y = k.dp(20); y < getHeight(); y += k.dp(27)) o.drawRect(0, y, getWidth(), y + Math.max(1, k.density), p);
        }
      }, -1, 0, 1);
      k.gap(c, 8);
      k.put(c, k.text(T.s("Tap to write by hand"), 13, 0xff8a7a55));
    }
    f.addView(c, new FrameLayout.LayoutParams(-1, low > 0 ? k.dp(low) : -1));
    f.setContentDescription(T.s("Page of the day"));
    k.act(f, () -> write(at));
    return f;
  }
}
