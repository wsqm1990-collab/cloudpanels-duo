package os.cloudpanels.notes;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.brisa.Out;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Health;

/** The part of the tablet for writing things down: the agenda, the notebooks and the lists. */
public final class Planner extends Activity {
  static final int AGENDA = 0, BOOKS = 1, LISTS = 2;
  private static final String[] NAMES = {T.s("Planner"), T.s("Notebooks"), T.s("Lists")}, ICONS = {"agenda", "notebook", "list"};
  Kit k;
  SharedPreferences p;
  Store store;
  final Handler handler = new Handler();
  final ExecutorService io = Executors.newSingleThreadExecutor();
  int page = AGENDA;
  Agenda agenda;
  Books books;
  Lists lists;
  private FrameLayout body;
  private LinearLayout nav;
  private boolean active;

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    Pictures.ready();
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.SKY;
    Kit.whole(this);
    Kit.room(this);
    store = Store.of(this);
    agenda = new Agenda(this);
    books = new Books(this);
    lists = new Lists(this);
    page = b != null ? b.getInt("parte") : where(getIntent());
    frame();
    Bell.plan(this);
    Health.wake(this);
    if (!p.getBoolean("escreverPrimeira", false)) {
      p.edit().putBoolean("escreverPrimeira", true).apply();
      handler.postDelayed(() -> {
        if (active && k.open.isEmpty()) welcome();
      }, 500);
    }
  }

  private int where(Intent i) {
    int n = i.getIntExtra("parte", -1);
    return n >= 0 && n < 3 ? n : p.getInt("escreverParte", AGENDA);
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    go(where(i));
  }

  protected void onSaveInstanceState(Bundle b) {
    b.putInt("parte", page);
    super.onSaveInstanceState(b);
  }

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    Light.warm(this);
    active = true;
    store.heard = () -> {
      if (active && page != BOOKS) show();
    };
    show();
  }

  protected void onPause() {
    active = false;
    store.heard = null;
    super.onPause();
  }

  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    k.closeAll();
    io.shutdown();
    super.onDestroy();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    frame();
    show();
  }

  public void onBackPressed() {
    if (page == LISTS && lists.back()) return;
    super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (key == KeyEvent.KEYCODE_MENU && e.getRepeatCount() == 0) {
      if (k.open.isEmpty()) Quick.panel(k, null);
      else k.closeAll();
      return true;
    }
    if (page == AGENDA && (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP)) {
      if (e.getRepeatCount() == 0) agenda.move(key == KeyEvent.KEYCODE_VOLUME_DOWN ? 1 : -1);
      return true;
    }
    return super.onKeyDown(key, e);
  }

  interface Got {
    void is(Scribe.Read r);
  }

  /** Who asked for what is being written with the pen. */
  private Got got;

  /** A sheet to write on with the pen. day: below zero, only words are wanted. typed: for who has no key of the AI and uses the keyboard. */
  void quill(int day, String what, Got then, Runnable typed) {
    if (!Scribe.on(this)) {
      Pen.offer(k, typed);
      return;
    }
    got = then;
    startActivityForResult(Quill.ask(this, day, what), Quill.ASKED);
  }

  /** Something was written for the agenda. */
  void wrote(Scribe.Read r) {
    if (r.items.size() > 1) Pen.several(k, p, store, r.items, kept -> {
      agenda.day(kept.get(0).day);
      show();
    });
    else new Editor(this).read(r, agenda.at());
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (what == Quill.ASKED) {
      Got g = got;
      got = null;
      if (result == RESULT_OK && i != null) (g == null ? (Got) this::wrote : g).is(Scribe.take(i));
      return;
    }
    if (what == Out.ASKED && result == RESULT_OK && i != null && i.getData() != null) Out.finish(this, k, io, i.getData());
  }

  // ---- The frame -------------------------------------------------------------------------------------

  private void frame() {
    boolean land = k.land();
    LinearLayout all = land ? k.row() : k.col();
    all.setBackgroundColor(Ink.BG);
    body = new FrameLayout(this);
    nav = land ? k.pad(k.col(), 8, 18) : k.pad(k.row(), 6, 3);
    nav.setBackgroundColor(0xff0b121b);
    if (land) {
      k.add(all, nav, 92, -1);
      k.add(all, body, 0, -1, 1);
    } else {
      k.add(all, body, -1, 0, 1);
      k.rule(all);
      k.add(all, nav, -1, 64);
    }
    setContentView(all);
    Light.warm(this);
  }

  void go(int n) {
    page = n;
    p.edit().putInt("escreverParte", n).apply();
    show();
  }

  void show() {
    if (body == null) return;
    lists.leaving();
    nav.removeAllViews();
    boolean land = k.land();
    for (int i = 0; i < NAMES.length; i++) {
      int n = i;
      boolean on = i == page;
      LinearLayout l = k.pad(k.col(), 4, 3);
      l.setGravity(Gravity.CENTER);
      l.setBackground(Ink.touch(k.density, 0x00101010, 12, 0));
      ImageView v = new ImageView(this);
      v.setImageDrawable(k.glyph(ICONS[i], 23, on ? Ink.SKY : Ink.MUTED));
      k.add(l, v, 24, 24);
      k.gap(l, 3);
      k.add(l, on ? k.strong(NAMES[i], 12, Ink.SKY) : k.text(NAMES[i], 12, Ink.MUTED), -2, -2);
      l.setContentDescription(NAMES[i]);
      k.act(l, () -> {
        if (page == LISTS && n == LISTS) lists.back();
        go(n);
      });
      if (land) k.add(nav, l, -1, 78);
      else k.add(nav, l, 0, -1, 1);
    }
    body.removeAllViews();
    body.addView(page == AGENDA ? agenda.view() : page == BOOKS ? books.view() : lists.view(), new FrameLayout.LayoutParams(-1, -1));
  }

  /** The line at the top of each part. Gives where its own buttons go. */
  LinearLayout head(LinearLayout in, String name, Runnable back) {
    boolean narrow = k.width() < 460;
    LinearLayout top = k.pad(k.row(), narrow ? 8 : 14, 8, narrow ? 12 : 20, 4);
    k.add(top, k.icon("back", back == null ? T.s("Home") : T.s("Go back"), back == null ? this::finish : back), 46, 48);
    k.gap(top, 4);
    k.add(top, k.one(k.title(name, narrow ? 21 : 25)), 0, -2, 1);
    LinearLayout mine = k.row();
    k.add(top, mine, -2, -2);
    if (!narrow && back == null) {
      k.gap(top, 12);
      Bits bits = new Bits(k, true);
      k.act(bits, () -> Quick.panel(k, null));
      k.add(top, bits, -2, -2);
    }
    k.put(in, top);
    return mine;
  }

  // ---- Looking for something ----------------------------------------------------------------------------

  void find() {
    k.ask(T.s("Search"), T.s("One word"), "", T.s("Search"), s -> {
      List<Store.Item> v = store.find(s);
      List<Notebook> n = new ArrayList<>();
      for (Notebook b : Notebook.all(this)) if (Store.plain(b.name).contains(Store.plain(s))) n.add(b);
      Kit.Sheet q = k.sheet("“" + s + "”");
      if (v.isEmpty() && n.isEmpty()) q.say(T.s("Nothing with this word. What is written by hand is not searched, only the name of the notebook."));
      for (Notebook b : n) k.line(q.body, "notebook", b.name, T.s("Notebook, {0}{1}", b.pages.size(), b.pages.size() == 1 ? T.s(" page") : T.s(" pages")), () -> {
        q.close();
        books.open(b);
      });
      int shown = 0;
      for (Store.Item i : v) {
        if (++shown > 40) break;
        k.line(q.body, i.list != null ? "list" : i.task ? "check" : "agenda", i.title, i.list != null ? T.s("List {0}", i.list.name) : Days.near(i.day) + (i.from >= 0 ? ", " + i.when() : "") + (i.repeat != 0 ? "   ·   " + Store.REPEATS[i.repeat].toLowerCase(T.locale) : ""), () -> {
          q.close();
          if (i.list != null) {
            lists.open(i.list);
            go(LISTS);
          } else {
            agenda.day(i.day);
            go(AGENDA);
          }
        });
      }
      q.show();
    });
  }

  private void welcome() {
    Kit.Sheet s = k.sheet(T.s("Write")).wide(500);
    String[][] all = {
      {"agenda", T.s("Planner"), T.s("Day, week and month, with the holidays. Touch a time to add something; what repeats and what reminds you goes in too.")},
      {"text", T.s("From the pen to text"), T.s("Touch the blue pen and write: dentist, Thursday at 3 pm. It becomes text, on the right day and time.")},
      {"pen", T.s("Page of the day"), T.s("Each day has a sheet to write by hand. It is next to the hours.")},
      {"notebook", T.s("Notebooks"), T.s("Ruled, squared, music and even comic script sheets. Write with the pen or with your finger.")},
      {"list", T.s("Lists"), T.s("To cross off: shopping, what to read, what to draw. A line with a date shows up in the planner.")},
      {"bell", T.s("Reminders"), T.s("A discreet card or an alarm clock, even with the tablet asleep.")}
    };
    for (String[] x : all) {
      LinearLayout r = k.pad(k.row(), 0, 9);
      ImageView v = new ImageView(this);
      v.setScaleType(ImageView.ScaleType.CENTER);
      v.setImageDrawable(k.glyph(x[0], 23, Ink.SKY));
      v.setBackground(Ink.box(k.density, 0x1c8fd3ff, 12, 0));
      k.add(r, v, 46, 46);
      k.gap(r, 14);
      LinearLayout t = k.col();
      k.put(t, k.strong(x[1], 16, Ink.TEXT));
      k.gap(t, 3);
      k.put(t, k.text(x[2], 13.5f, Ink.MUTED));
      k.add(r, t, 0, -2, 1);
      k.put(s.body, r);
    }
    s.go(T.s("Start"), null, Kit.MAIN, () -> {});
    s.show();
  }
}
