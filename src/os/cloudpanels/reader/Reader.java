package os.cloudpanels.reader;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/** The comic on the screen: turning, zooming, panels, and where it is. */
final class Reader implements Pages.Screen {
  final Home a;
  final Book book;
  final SharedPreferences p;
  final Places places;
  Pages pages;
  FrameLayout frame;
  final Paper paper;
  private final Kit k;
  private LinearLayout top, bottom, tools;
  final TextView loading, banner;
  private TextView number, name;
  private Kit.Slider progress;
  /** Reading out loud, when it is on. */
  Voice voice;
  /** What is written on the pages, for who listens and for who asks who somebody is. */
  final Script script;
  /** Who the names in a balloon are, when he holds a finger on it. */
  final Who who;
  /** Nobody sees the page: the screen is off, or the lock or another app is over it. A movement that is not drawn never ends: there is none. */
  private boolean asleep;
  /** The screen is off: said by who listens. */
  private boolean dark;
  volatile boolean stopped;
  boolean resuming, ready, guided, controls, interaction, displayedLast, finished;
  /** Nothing was turned here yet: a newer place from another device can be followed right away. */
  boolean untouched = true;
  long openedAt;
  int page, total, which = -1;
  /** The page asked for that is not here yet, or -1. */
  int waiting = -1, waitPanel, waitWay;
  ArrayList<RectF> boxes = new ArrayList<>();
  /** Reading by panel, with the balloons coming closer: which of the views of this panel it is, from 1. 0: all of it. */
  int part;
  /** For each panel, or for the whole page when it has none: what is lit, and then what is seen from near, one after the other. */
  private RectF[][] views = {};
  /** The balloons of what is on the screen, and the one that is out. */
  private List<Speech> mine = new ArrayList<>();
  private int said = -1;
  /** The next balloon was asked for before they were found. */
  private boolean pending;
  private final ExecutorService eyes = Executors.newSingleThreadExecutor();
  /** What the reading order of the iPad says about this comic. */
  Orders.Part tip;
  final Runnable sleep =
      () -> {
        if (!stopped) frame.setKeepScreenOn(false);
      };
  final Runnable patience = this::patience;
  final Runnable again =
      () -> {
        if (!stopped && waiting >= 0) ask(waiting, waitPanel, waitWay);
      };

  int dp(float f) {
    return a.dp(f);
  }

  boolean rtl() {
    return p.getBoolean("rtl", false);
  }

  /** Balloon by balloon. 0: off, 1: by touch, 2: by itself. */
  int steps() {
    return p.getInt("falas", 0);
  }

  Reader(Home app, Book b) {
    a = app;
    k = a.k;
    book = b;
    p = a.p;
    places = a.places;
    script = new Script(this);
    who = new Who(this);
    guided = p.getBoolean("guided", false);
    frame = new FrameLayout(a);
    frame.setBackgroundColor(Color.BLACK);
    paper = new Paper();
    frame.addView(paper, new FrameLayout.LayoutParams(-1, -1));
    loading = k.strong(T.s("Opening the comic…"), 15, Ink.TEXT);
    loading.setGravity(Gravity.CENTER);
    k.pad(loading, 22, 15);
    loading.setBackground(Ink.box(k.density, 0xf2172230, 14, Ink.LINE));
    FrameLayout.LayoutParams middle = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    middle.leftMargin = middle.rightMargin = dp(24);
    loading.setVisibility(View.GONE);
    frame.addView(loading, middle);
    banner = k.strong("", 15, Ink.ONLIME);
    banner.setGravity(Gravity.CENTER);
    k.pad(banner, 18, 13);
    banner.setBackground(Ink.box(k.density, Ink.LIME, 24, 0));
    banner.setVisibility(View.GONE);
    FrameLayout.LayoutParams low = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    low.setMargins(dp(20), 0, dp(20), dp(26));
    frame.addView(banner, low);
    frame.setOnHierarchyChangeListener(
        new ViewGroup.OnHierarchyChangeListener() {
          public void onChildViewAdded(View in, View v) {
            warm(v);
          }

          public void onChildViewRemoved(View in, View v) {}
        });
    chrome();
    appearance();
  }

  /** The bars above and below, as in CloudPanels. */
  private void chrome() {
    if (top != null) {
      frame.removeView(top);
      frame.removeView(bottom);
    }
    boolean narrow = k.width() < 460;
    top = k.pad(k.row(), 8, 8, 12, 8);
    top.setBackgroundColor(0xf0101823);
    top.setClickable(true);
    TextView close = k.button(narrow ? "" : T.s("Library"), "back", Kit.GHOST, a::leaveReader);
    close.setContentDescription(T.s("Close the reader"));
    k.pad(close, 8, 8);
    k.add(top, close, narrow ? 44 : -2, 46);
    LinearLayout now = k.col();
    now.setGravity(Gravity.CENTER_HORIZONTAL);
    TextView eyebrow = k.eyebrow(T.s("Reading now"));
    k.add(now, eyebrow, -2, -2);
    k.gap(now, 4);
    name = k.one(k.strong(book.title, 14.5f, Ink.TEXT));
    name.setGravity(Gravity.CENTER);
    k.put(now, name);
    k.gap(top, 6);
    k.add(top, now, 0, -2, 1);
    k.gap(top, 6);
    TextView done = k.button(narrow ? "" : T.s("Mark as read~2"), "check", Kit.SECOND, this::complete);
    done.setTextSize(13);
    k.pad(done, 12, 7);
    done.setMinHeight(dp(42));
    done.setContentDescription(T.s("Mark as read~2"));
    k.add(top, done, narrow ? 46 : -2, 44);
    frame.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

    bottom = k.pad(k.col(), 10, 6, 10, 8);
    bottom.setBackgroundColor(0xf0101823);
    bottom.setClickable(true);
    LinearLayout nav = k.row();
    k.add(nav, k.icon("back", T.s("Previous page"), () -> step(rtl() ? 1 : -1)), 46, 46);
    progress =
        k.slider(
            T.s("Page"),
            0,
            Math.max(1, total - 1),
            page,
            (n, up) -> {
              interaction = !up;
              number.setText(number(n));
              if (up) jump(n, 0);
            });
    k.add(nav, progress, 0, 46, 1);
    k.add(nav, k.icon("next", T.s("Next page"), () -> step(rtl() ? -1 : 1)), 46, 46);
    k.gap(nav, 4);
    number = k.strong("—", 14, Ink.TEXT);
    number.setGravity(Gravity.CENTER);
    k.pad(number, 12, 0);
    number.setBackground(Ink.touch(k.density, Ink.DEEP, 8, 0xff303d50));
    number.setContentDescription(T.s("Page number"));
    k.act(number, this::navigator);
    k.add(nav, number, -2, 42);
    k.put(bottom, nav);
    k.gap(bottom, 4);
    tools = k.row();
    HorizontalScrollView along = new HorizontalScrollView(a);
    along.setHorizontalScrollBarEnabled(false);
    along.setFillViewport(true);
    along.addView(tools, new FrameLayout.LayoutParams(-1, -2));
    k.put(bottom, along);
    frame.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    bars(controls);
    update();
  }

  /** What one reaches for while reading. */
  private void tools() {
    tools.removeAllViews();
    tool("panels", guided ? (which >= 0 && !boxes.isEmpty() ? T.s("Panel {0} / {1}", which + 1, boxes.size()) : T.s("Whole page")) : T.s("By panel"), guided, this::togglePanels);
    tool("globe", T.s("Translate"), Who.into(p), () -> Who.into(a, !Who.into(p), null));
    tool("speak", steps() == 0 ? T.s("Balloons") : said >= 0 ? T.s("Balloon {0} / {1}", said + 1, mine.size()) : steps() == 1 ? T.s("Balloon by balloon~2") : T.s("Automatic~2"), steps() != 0 || p.getBoolean("baloes", true), this::balloons);
    if (tip != null && !tip.tip.isEmpty()) {
      int in = tip.in(page + 1);
      int[] s = in < 0 ? null : tip.stretches.get(in);
      tool("assistant", s == null ? T.s("Tip") : T.s("Tip: {0} of {1}", page + 2 - s[0], s[1] + 1 - s[0]), s != null, this::hint);
    }
    tool("grid", T.s("Pages"), false, this::navigator);
    tool("reading", os.cloudpanels.cloude.T.s("Bookmark"), false, this::bookmarks);
    tool("sun", T.s("Look"), false, this::options);
    tool("more", T.s("More"), false, this::more);
  }

  private void tool(String icon, String name, boolean on, Runnable r) {
    LinearLayout l = k.pad(k.col(), 4, 6);
    l.setGravity(Gravity.CENTER);
    l.setBackground(Ink.touch(k.density, on ? 0x1fc5ef62 : 0x00101010, 10, 0));
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph(icon, 21, on ? Ink.LIME : Ink.TEXT));
    k.add(l, v, 22, 22);
    k.gap(l, 5);
    TextView t = k.fit(k.text(name, 12, on ? Ink.LIME : Ink.MUTED));
    t.setGravity(Gravity.CENTER);
    k.add(l, t, -2, -2);
    l.setContentDescription(name);
    k.act(l, r);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(56), 1);
    l.setMinimumWidth(dp(66));
    tools.addView(l, lp);
  }

  /** The tablet was turned. */
  void turned() {
    who.hide();
    chrome();
    if (voice != null) voice.turned();
    sides();
  }

  /** Two pages side by side: the tablet lying down, whole pages, and nothing else beside them. */
  private boolean side() {
    return p.getBoolean("dupla", true) && k.land() && !guided && voice == null && p.getInt("fit", 0) == 0;
  }

  /** One page at a time or two, whatever fits now. True: the page on the screen was asked for again. */
  boolean sides() {
    if (pages == null || !pages.pairs(side(), rtl())) return false;
    if (stopped || !ready && waiting < 0) return true;
    ask(waiting >= 0 ? waiting : page, guided ? 0 : which, 0);
    return true;
  }

  /** How many pages are on the screen, and whether one is among them. */
  int span() {
    return paper.leaf == null ? 1 : paper.leaf.span;
  }

  private boolean on(int n) {
    return n >= page && n < page + span();
  }

  private String here() {
    return span() == 2 ? (page + 1) + "–" + number(page + 1) : number(page);
  }

  /** Something about how one reads was changed. */
  void changed() {
    wake();
    if (pages != null) pages.panels(guided, rtl());
    if (sides()) return;
    if (ready && guided && paper.leaf != null) {
      ArrayList<RectF> all = Panels.detect(paper.leaf.pic, rtl());
      if (!all.equals(boxes)) which = all.isEmpty() ? -1 : 0;
      boxes = all;
    }
    part = 0;
    plan();
    update();
    paper.reset(false);
    hush();
    gather();
    listen(paper.leaf);
    pace();
  }

  /** One step back that is not leaving. */
  boolean back() {
    if (who.shown()) {
      who.hide();
      if (steps() == 0) paper.shut();
      return true;
    }
    if (voice != null) {
      voice.close();
      return true;
    }
    if (paper.balloon != null) {
      hush();
      paper.shut();
      return true;
    }
    return false;
  }

  void open(boolean resume) {
    resuming = resume;
    openedAt = SystemClock.elapsedRealtime();
    Meter.begin(Meter.OPEN);
    wake();
    Places.Place at = places.get(book.id);
    page = at.page;
    total = Math.max(0, at.total);
    int panel = guided ? at.panel : 0;
    // Read to the end before: again from the start.
    if (at.done && total > 0 && page >= total - 1) page = panel = 0;
    pages = new Pages(a, book, a.stash, this, p.getBoolean("eco", false) ? 1000 : 1730, page, total);
    pages.panels(guided, rtl());
    pages.pairs(side(), rtl());
    if (book.remote != null) book.monitor = percent -> a.main(() -> whole(percent));
    pages.start();
    paper.mosaic.start();
    ask(page, panel, 0);
  }

  /** Asked to begin somewhere else. */
  void first(int n) {
    untouched = false;
    ask(n, 0, 0);
  }

  private void whole(int percent) {
    if (stopped || ready) return;
    loading.setVisibility(View.VISIBLE);
    loading.setText(book.isPdf() ? T.s("Downloading the whole PDF   ·   {0}%", percent) : T.s("Downloading the whole comic   ·   {0}%", percent));
  }

  void wake() {
    a.handler.removeCallbacks(sleep);
    frame.setKeepScreenOn(p.getBoolean("stay", true) && !asleep && !Gate.isShut());
    if (frame.getKeepScreenOn()) a.handler.postDelayed(sleep, os.cloudpanels.cloude.Awake.most(a));
  }

  void bars(boolean visible) {
    controls = visible;
    int v = visible ? View.VISIBLE : View.GONE;
    top.setVisibility(v);
    bottom.setVisibility(v);
    if (visible) {
      banner.setVisibility(View.GONE);
      tools();
    }
    pace();
  }

  /** Whether the number of pages is known for sure. */
  boolean known() {
    return pages != null && pages.complete;
  }

  String number(int n) {
    return (n + 1) + " / " + (known() || total > n && places.get(book.id).total == total ? "" + total : "…");
  }

  void update() {
    if (progress == null) return;
    progress.setEnabled(ready);
    progress.span(Math.max(1, total - 1));
    if (!interaction) progress.set(on(total - 1) ? total - 1 : page);
    number.setText(here());
    if (controls) tools();
  }

  /** The number to write down. Below zero while it is a guess: the file is still being looked through. */
  private int count(Places.Place old) {
    if (known()) return pages.count;
    if (old.total > 1 && old.total >= total) return old.total;
    return -Math.max(page + 2, pages.about > 0 ? pages.about : -old.total);
  }

  void remember() {
    if (!ready || stopped || finished) return;
    Places.Place old = places.get(book.id);
    int panel = guided ? which : 0, count = count(old);
    boolean moved = old.page != page || old.panel != panel || old.time == 0;
    if (moved || old.total != count) {
      Places.Place now = old.copy();
      now.page = page;
      now.panel = panel;
      now.total = count;
      if (moved) {
        now.time = System.currentTimeMillis();
        now.change = now.time;
      }
      places.put(book.id, now);
    }
    a.shelves.remember(book, page, count);
  }

  void stop() {
    if (stopped) return;
    who.hide();
    if (voice != null) voice.close();
    remember();
    stopped = true;
    Meter.drop(Meter.OPEN);
    Meter.drop(Meter.TURN);
    frame.setKeepScreenOn(false);
    a.handler.removeCallbacks(sleep);
    a.handler.removeCallbacks(patience);
    a.handler.removeCallbacks(again);
    a.handler.removeCallbacks(beat);
    eyes.shutdownNow();
    a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (pages != null) pages.stop();
    paper.mosaic.stop();
    paper.leaf = paper.other = null;
    paper.balloon = null;
  }

  // ---- Getting pages -----------------------------------------------------------

  /** Shows page n now if it is ready, or as soon as it is. */
  private void ask(int n, int panel, int way) {
    if (stopped) return;
    wake();
    a.handler.removeCallbacks(patience);
    a.handler.removeCallbacks(again);
    Pages.Leaf leaf = pages.want(n, way);
    if (leaf != null) {
      waiting = -1;
      present(n, panel, leaf, way);
      return;
    }
    waiting = n;
    waitPanel = panel;
    waitWay = way;
    loading.setOnClickListener(null);
    loading.setClickable(false);
    a.handler.postDelayed(patience, ready ? 160 : 500);
    if (!ready) loading.setText(T.s("Opening the comic…"));
  }

  /** The page takes a while: how much of it is here already. */
  private void patience() {
    if (stopped || waiting < 0) return;
    int percent = book.percent();
    boolean looking = book.away() && !known() && waiting >= pages.count;
    if (Cloud.solving && book.away()) loading.setText(Links.SOLVING);
    else if (pages.sorting) loading.setText(T.s("Putting the pages in order   ·   {0} of {1}", pages.count, Math.max(pages.count, pages.about)));
    else if (book.monitor == null || ready || !book.isPdf() && !book.fetching)
      loading.setText(
          looking && waiting > 1
              ? T.s("Looking for page {0}   ·   {1}", waiting + 1, pages.count)
              : percent < 0
                  ? T.s("Loading…")
                  : book.packed() ? T.s("Unpacking page {0}   ·   {1}%", waiting + 1, percent) : T.s("Page {0}   ·   {1}%", waiting + 1, percent));
    loading.setVisibility(View.VISIBLE);
    a.handler.postDelayed(patience, 300);
  }

  private void settled() {
    waiting = -1;
    a.handler.removeCallbacks(patience);
    a.handler.removeCallbacks(again);
    loading.setVisibility(View.GONE);
  }

  public void ready(int n) {
    if (stopped) return;
    if (n != waiting) {
      paper.invalidate(); // It may be the neighbour being pulled in.
      if (paper.leaf != null && paper.leaf.words != null) listen(pages.at(page + span(), 1));
      if (voice != null) voice.ahead();
      return;
    }
    Pages.Leaf leaf = pages.at(n, waitWay);
    if (leaf == null) return;
    int panel = waitPanel, way = waitWay;
    settled();
    present(n, panel, leaf, way);
  }

  public void counted() {
    if (stopped) return;
    int before = total;
    if (known() || pages.count > total) total = Math.max(pages.count, ready ? page + span() : 1);
    if (!ready || total == before && !known()) return;
    update();
    if (known()) remember();
  }

  public void moved(int from, int to) {
    if (stopped) return;
    if (waiting == from) {
      waiting = to;
      waitWay = 0;
    }
    if (page != from) return;
    page = to;
    update();
    remember();
    if (span() == 2) ask(to, 0, 0); // Another one goes beside it now.
  }

  public void trouble(int n, Throwable e) {
    if (stopped || waiting != n) return;
    a.handler.removeCallbacks(patience);
    if ("end".equals(e.getMessage())) {
      // Past the last page, found only now; or the file is shorter than it was.
      settled();
      total = pages.count;
      if (ready && page + span() >= total) complete();
      else ask(Math.max(0, total - 1), 0, -1);
      return;
    }
    Meter.drop(Meter.OPEN);
    Meter.drop(Meter.TURN);
    String why = Trouble.of(e);
    boolean net = book.away() && Trouble.passes(e);
    loading.setText(why + (net ? T.s("\n\nI will try again by myself. Tap to try now.") : T.s("\n\nTap to try again.")));
    loading.setVisibility(View.VISIBLE);
    loading.setOnClickListener(x -> ask(n, waitPanel, waitWay));
    if (!ready) bars(true);
    if (net) a.handler.postDelayed(again, 6000);
  }

  // ---- Showing them ------------------------------------------------------------

  private void present(int n, int panel, Pages.Leaf leaf, int way) {
    Meter.end(Meter.TURN);
    boolean after = leaf.first == page + span(), before = leaf.first + leaf.span == page;
    if (ready && (after || before) && paper.leaf != null && !guided && motion() < 2) paper.bring(leaf, before ? -1 : 1, () -> arrive(panel, leaf, way < 0));
    else arrive(panel, leaf, way < 0);
  }

  private void arrive(int panel, Pages.Leaf leaf, boolean backwards) {
    if (stopped) return;
    boolean first = !ready;
    int n = leaf.first, from = page + span() - 1;
    if (!first && n != page) untouched = false;
    who.hide();
    page = n;
    ready = true;
    total = Math.max(total, page + leaf.span);
    paper.leaf = leaf;
    loading.setVisibility(View.GONE);
    boxes = !guided ? new ArrayList<RectF>() : leaf.boxes != null ? leaf.boxes : Panels.detect(leaf.pic, rtl());
    which = !guided || boxes.isEmpty() || panel < 0 ? -1 : Math.min(panel, boxes.size() - 1);
    part = 0;
    plan();
    paper.reset(backwards);
    hush();
    gather();
    pages.settle(n);
    update();
    remember();
    if (voice != null) voice.read();
    listen(leaf);
    pace();
    if (tip != null && !first) along(from);
    if (first) {
      Meter.end(Meter.OPEN);
      a.opened(this);
    }
    if (known() && page + span() == total && total > 1 && !displayedLast && !first) {
      displayedLast = true;
      k.toast(
          T.s("Last page · go forward to finish"));
    }
  }

  /** A word when a part of what the tip says to read begins, and when it ends. from: the last page that was on the screen. */
  private void along(int from) {
    if (tip.stretches.isEmpty()) {
      if (tip.page > 0 && on(tip.page - 1)) k.toast(T.s("✦ The part in the tip starts here"));
      return;
    }
    for (int i = 0; i < tip.stretches.size(); i++) {
      int[] s = tip.stretches.get(i);
      // Going forward, one or two pages at a time, past the last page of it.
      if (from + 1 >= s[0] && from + 1 <= s[1] && page + 1 > s[1] && page - from <= 2) {
        if (i + 1 == tip.stretches.size()) k.toast(T.s("✦ End of the part in the tip"));
        else if (!on(tip.stretches.get(i + 1)[0] - 1)) {
          int next = tip.stretches.get(i + 1)[0];
          banner.setText(T.s("✦ End of this part of the tip   ·   Go to page {0}", next));
          banner.setVisibility(View.VISIBLE);
          k.act(banner, () -> {
            banner.setVisibility(View.GONE);
            jump(next - 1, 0);
          });
          a.handler.postDelayed(() -> banner.setVisibility(View.GONE), 15000);
        }
        return;
      }
      if (on(s[0] - 1)) {
        k.toast(i == 0 ? T.s("✦ The part in the tip starts here") : T.s("✦ The next part of the tip starts here"));
        return;
      }
    }
  }

  void jump(int n, int panel) {
    paper.hurry();
    if (!ready || on(n) && waiting < 0 && !guided) return;
    ask(n, panel, 0);
  }

  /** 0: the page slides, 1: it fades into the next, 2: it just changes. */
  private int motion() {
    return asleep ? 2 : p.contains("vira") ? p.getInt("vira", 0) : p.getBoolean("slide", true) ? 0 : 2;
  }

  /** To the next page, or the one before, whatever is still to be seen in this one: for who listens. */
  void leap(int way) {
    if (!ready || stopped || waiting >= 0) return;
    int n = way > 0 ? page + span() : page - 1;
    if (n < 0 || known() && n >= total) return;
    paper.hurry();
    ask(n, 0, way);
  }

  boolean asleep() {
    return asleep;
  }

  void dark(boolean yes) {
    dark = yes;
    sight();
  }

  private void sight() {
    boolean now = dark || !paper.isShown() || paper.getWindowVisibility() != View.VISIBLE;
    if (stopped || asleep == now) return;
    if (now) paper.hurry();
    asleep = now;
    paper.invalidate();
    if (now) return;
    wake();
    if (voice != null) voice.seen();
  }

  /** One step: the next balloon when going balloon by balloon, the next panel, or the next page. */
  void step(int delta) {
    if (ready && !interaction && waiting < 0 && steps() != 0) {
      paper.hurry();
      if (talk(delta)) {
        wake();
        untouched = false;
        return;
      }
    }
    turn(delta);
  }

  /** The next panel or page, whatever is still to be said in this one. */
  private void turn(int delta) {
    if (!ready || interaction) return;
    wake();
    untouched = false;
    paper.hurry();
    if (waiting >= 0) {
      // Still waiting for the next one: the other way goes back to the page on the screen.
      if (delta * waitWay < 0) {
        settled();
        pages.want(page, 0);
      }
      return;
    }
    if (guided && closer(delta)) return;
    if (guided && !boxes.isEmpty()) {
      if (delta > 0 && which >= 0) {
        which++;
        part = 0;
        if (which == boxes.size()) which = -1;
        moved();
        return;
      }
      if (delta < 0 && (which > 0 || which == -1)) {
        which = which < 0 ? boxes.size() - 1 : which - 1;
        part = parts(which);
        moved();
        return;
      }
    }
    int next = delta > 0 ? page + span() : page - 1;
    if (next < 0) {
      paper.back();
      return;
    }
    if (known() && next >= total) {
      complete();
      return;
    }
    Meter.begin(Meter.TURN);
    ask(next, delta < 0 ? -1 : 0, delta);
  }

  // ---- Balloons that come closer by themselves -------------------------------------------------

  /** How tall a capital letter should be on the screen, reading by panel. 0: the balloons stay where they are. */
  private float letters() {
    int n = guided && steps() == 0 ? p.getInt("perto", 0) : 0;
    return n <= 0 ? 0 : new float[] {12.5f, 15, 18}[Math.min(n, 3) - 1] * k.density;
  }

  /** What is to be seen from near in this page, once its balloons were found. Until then, only its panels. */
  private void plan() {
    views = new RectF[Math.max(1, boxes.size())][];
    for (int i = 0; i < views.length; i++) views[i] = new RectF[] {boxes.isEmpty() ? WHOLE : boxes.get(i)};
    Pages.Leaf leaf = paper.leaf;
    float target = letters();
    if (target > 0 && leaf != null && leaf.words != null && !leaf.words.isEmpty() && paper.getWidth() > 0 && paper.getHeight() > 0) {
      List<double[]> panels = new ArrayList<>();
      for (RectF[] v : views) panels.add(sides(v[0]));
      List<Closer.Said> all = new ArrayList<>();
      for (Speech s : leaf.words) all.add(new Closer.Said(sides(s.at), sides(s.text), s.letter));
      Plate[] full = leaf.plates;
      double wide = full != null && full.length == 1 ? full[0].w : leaf.pic.getWidth();
      List<List<RectF>> now = new ArrayList<>();
      for (Closer.Step s : Closer.steps(panels, all, leaf.pic.getWidth(), leaf.pic.getHeight(), paper.getWidth(), paper.getHeight(), target, wide * 3.2, rtl(), true)) {
        if (s.part == 0) now.add(new ArrayList<RectF>());
        now.get(s.panel).add(new RectF((float) s.view[0], (float) s.view[1], (float) s.view[2], (float) s.view[3]));
      }
      for (int i = 0; i < views.length; i++) views[i] = now.get(i).toArray(new RectF[0]);
    }
    part = Math.min(part, parts(which));
  }

  private static double[] sides(RectF r) {
    return new double[] {r.left, r.top, r.right, r.bottom};
  }

  private RectF[] views(int panel) {
    int i = boxes.isEmpty() ? 0 : panel;
    return i >= 0 && i < views.length ? views[i] : null;
  }

  /** How many views from near this panel has. */
  private int parts(int panel) {
    RectF[] v = guided ? views(panel) : null;
    return v == null ? 0 : v.length - 1;
  }

  /** What fills the screen now, reading by panel. Null: the whole page. */
  private RectF focus() {
    RectF[] v = guided ? views(which) : null;
    return v == null || part >= v.length || which < 0 && part == 0 ? null : v[part];
  }

  /** The panel on the screen: all the rest is covered. Null: nothing is. */
  private RectF lit() {
    RectF[] v = guided && which >= 0 ? views(which) : null;
    return v == null ? null : v[0];
  }

  /** The next view from near of the same panel, or the one before. False: it is time to go to another. */
  private boolean closer(int delta) {
    Pages.Leaf leaf = paper.leaf;
    if (delta > 0 && letters() > 0 && leaf != null && leaf.words == null && !pending && (which >= 0 || boxes.isEmpty())) {
      wait(leaf); // Nobody looked at this page yet: a moment, so that none is skipped.
      return true;
    }
    int n = part + delta;
    if (n < 0 || n > parts(which) || n == part) return false;
    part = n;
    moved(true);
    return true;
  }

  /** To another panel of the same page. */
  private void moved() {
    moved(false);
  }

  /** within: it is still the same panel. */
  private void moved(boolean within) {
    who.hide();
    hush();
    paper.travel(within);
    gather();
    remember();
    update();
    pace();
  }

  // ---- Balloon by balloon --------------------------------------------------------------------

  private void hush() {
    said = -1;
    if (pending) loading.setVisibility(View.GONE);
    pending = false;
  }

  /** Finds the balloons of a page that is here, and then those of the page after it. */
  private void listen(Pages.Leaf leaf) {
    if (steps() == 0 && letters() == 0 || leaf == null || leaf.words != null || leaf.looking || stopped) return;
    leaf.looking = true;
    boolean rtl = rtl(), cuts = steps() != 0;
    eyes.execute(
        () -> {
          android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
          List<Speech> l;
          try {
            l = Speech.ordered(Speech.find(leaf.pic), Panels.detect(leaf.pic, rtl), rtl);
          } catch (Throwable e) {
            l = new ArrayList<>(); // The page left in the meantime, or there is no memory for it now.
          }
          leaf.words = l;
          a.main(() -> heard(leaf));
          if (cuts) for (Speech s : l) {
            if (stopped) return;
            try {
              s.cut = Balloon.of(leaf.pic, s);
            } catch (Throwable e) {
              return;
            }
          }
        });
  }

  private void heard(Pages.Leaf leaf) {
    if (stopped || paper.leaf != leaf) return;
    gather();
    RectF before = focus();
    plan();
    boolean asked = pending;
    hush();
    if (asked) step(1);
    else {
      // The panel may have grown a little, to take in a balloon that breaks out of it.
      RectF now = focus();
      if (before != null && now != null && !before.equals(now)) paper.again();
      update();
      pace();
    }
    listen(pages.at(page + span(), 1));
  }

  /** The balloons of the page, or only those of the panel. */
  private void gather() {
    mine = new ArrayList<>();
    if (steps() == 0 || paper.leaf == null || paper.leaf.words == null) return;
    RectF in = guided && which >= 0 && which < boxes.size() ? boxes.get(which) : null;
    for (Speech s : paper.leaf.words) if (in == null || in.contains(s.text.centerX(), s.text.centerY())) mine.add(s);
  }

  /** The next step was asked for before the balloons of the page were found. */
  private void wait(Pages.Leaf leaf) {
    pending = true;
    listen(leaf);
    loading.setOnClickListener(null);
    loading.setClickable(false);
    loading.setText(T.s("Looking for the balloons…"));
    loading.setVisibility(View.VISIBLE);
  }

  /** One more balloon, or one less. False: nothing is left to say here, it is time to turn. */
  private boolean talk(int delta) {
    Pages.Leaf leaf = paper.leaf;
    if (leaf == null) return false;
    if (leaf.words == null) {
      if (delta < 0 || pending) {
        hush();
        return false;
      }
      wait(leaf);
      return true;
    }
    int n = said + delta;
    if (n < -1 || n >= mine.size() || n == -1 && said < 0) {
      hush();
      paper.shut();
      return false;
    }
    said = n;
    if (n < 0) paper.shut();
    else paper.lift(mine.get(n));
    if (controls) tools();
    pace();
    return true;
  }

  /** Going by itself: when this one had time to be read, the next. */
  private final Runnable beat = this::beat;

  private void beat() {
    if (stopped || !ready || steps() != 2 || controls || voice != null || !k.open.isEmpty() || waiting >= 0) return;
    if (known() && page + span() >= total && said + 1 >= mine.size() && which < 0) return;
    step(1);
  }

  private void pace() {
    a.handler.removeCallbacks(beat);
    if (steps() != 2 || controls || stopped) return;
    float slow = new float[] {1.6f, 1, .65f}[Math.max(0, Math.min(2, p.getInt("falasRitmo", 1)))];
    long ms = said >= 0 && said < mine.size() ? 900 + 62L * mine.get(said).letters : mine.isEmpty() ? 4200 : 1900;
    a.handler.postDelayed(beat, (long) (ms * slow));
  }

  /** What the reading order says about this one. */
  private void hint() {
    Kit.Sheet s = k.sheet(T.s("What to read"));
    s.say(tip.tip);
    if (tip.stretches.size() > 1) {
      k.gap(s.body, 6);
      for (int i = 0; i < tip.stretches.size(); i++) {
        int[] x = tip.stretches.get(i);
        String to = x[1] > x[0] ? T.s("Pages {0} to {1}", x[0], x[1]) : T.s("Page {0}", x[0]);
        s.go(to + (tip.heads.get(i).isEmpty() ? "" : "   ·   " + tip.heads.get(i)), "reading", tip.in(page + 1) == i ? Kit.MAIN : Kit.SECOND, () -> jump(x[0] - 1, 0));
      }
    } else if (tip.page > 0) {
      String to = tip.end > tip.page ? T.s("Pages {0} to {1}", tip.page, tip.end) : T.s("From page {0} on", tip.page);
      s.say(to + (tip.chapter.isEmpty() ? "" : "   ·   " + tip.chapter));
      s.go(T.s("Go to page {0}", tip.page), "reading", Kit.MAIN, () -> jump(tip.page - 1, 0));
    }
    s.show();
  }

  /** What one uses the most, large, at a touch of two fingers. */
  void quick() {
    if (!ready) return;
    paper.hurry();
    Kit.Sheet s = k.sheet(T.s("Quick menu"));
    String[] by = {T.s("Off~2"), T.s("On tap"), T.s("Automatic~2")};
    boolean pop = p.getBoolean("baloes", true), cut = p.getBoolean("corte", false);
    LinearLayout[] row = new LinearLayout[1];
    big(s, row, 0, "panels", T.s("By panel"), guided ? T.s("On") : T.s("Off~2"), guided, this::togglePanels);
    big(s, row, 1, "speak", T.s("Balloon by balloon"), by[steps()], steps() != 0, () -> {
      p.edit().putInt("falas", (steps() + 1) % 3).apply();
      changed();
      k.toast(T.s("Balloon by balloon: {0}", by[steps()].toLowerCase(T.locale)));
    });
    big(s, row, 2, "zoomin", T.s("Enlarge balloons"), pop ? T.s("On") : T.s("Off~2"), pop, () -> p.edit().putBoolean("baloes", !pop).apply());
    big(s, row, 3, "image", T.s("Crop margins"), cut ? T.s("On") : T.s("Off~2"), cut, () -> {
      p.edit().putBoolean("corte", !cut).apply();
      paper.reset(false);
    });
    boolean into = Who.into(p), names = Who.on(p);
    big(s, row, 4, "globe", T.s("Translate balloons"), into ? T.s("On") : T.s("Off~2"), into, () -> Who.into(a, !into, null));
    big(s, row, 5, "search", T.s("Who is this?"), names ? T.s("On") : T.s("Off~2"), names, () -> {
      p.edit().putBoolean("baloesTraduz", into).putBoolean("quem", !names).apply();
      update();
      if (!names) Who.welcome(a);
    });
    big(s, row, 6, "grid", T.s("Pages"), here(), false, this::navigator);
    big(s, row, 7, "reading", os.cloudpanels.cloude.T.s("Bookmark"), T.s("This page"), false, this::bookmarks);
    big(s, row, 8, "sun", T.s("Look"), T.s("Brightness and background"), false, this::options);
    big(s, row, 9, "sound", T.s("Read aloud"), T.s("With the voice of the tablet"), false, () -> new Voice(this).open());
    s.show();
  }

  private void big(Kit.Sheet s, LinearLayout[] row, int n, String icon, String name, String now, boolean on, Runnable r) {
    if (n % 2 == 0) {
      if (n > 0) k.gap(s.body, 10);
      k.put(s.body, row[0] = k.row());
    } else k.gap(row[0], 10);
    LinearLayout l = k.pad(k.row(), 15, 14);
    l.setBackground(Ink.touch(k.density, on ? 0xff22312c : Ink.RAISED, 12, on ? 0x66c5ef62 : 0));
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph(icon, 24, on ? Ink.LIME : Ink.TEXT));
    k.add(l, v, 26, 26);
    k.gap(l, 12);
    LinearLayout copy = k.col();
    k.put(copy, k.fit(k.strong(name, 15, Ink.TEXT)));
    k.gap(copy, 3);
    k.put(copy, k.fit(k.text(now, 12.5f, on ? Ink.LIME : Ink.MUTED)));
    k.add(l, copy, 0, -2, 1);
    l.setContentDescription(name + ": " + now);
    k.act(l, () -> {
      s.close();
      r.run();
    });
    k.add(row[0], l, 0, -2, 1);
  }

  /** The other devices went further in this same comic. */
  void elsewhere(Sync.Place there) {
    if (stopped || there == null || on(there.page) && ready) return;
    int n = known() ? Math.min(there.page, total - 1) : there.page;
    if (untouched && SystemClock.elapsedRealtime() - openedAt < 25000) {
      k.toast(T.s("Page {0}, where you stopped on the other device", n + 1));
      jumpTo(n, there);
      return;
    }
    banner.setText(T.s("On the other device you are on page {0}   ·   Go", n + 1));
    banner.setVisibility(View.VISIBLE);
    k.act(
        banner,
        () -> {
          banner.setVisibility(View.GONE);
          jumpTo(n, there);
        });
    a.handler.postDelayed(() -> banner.setVisibility(View.GONE), 15000);
  }

  private void jumpTo(int n, Sync.Place there) {
    paper.hurry();
    a.together.follow(book.id, there); // The same place at the same time, not a new reading of it.
    ask(n, guided && !there.whole ? there.panel : 0, 0);
  }

  void complete() {
    if (!ready) return;
    Places.Place done = places.get(book.id).copy();
    done.done = true;
    done.later = false;
    done.page = page + span() - 1;
    done.total = Math.max(total, 1);
    done.time = done.change = System.currentTimeMillis();
    places.put(book.id, done);
    finished = true;
    a.over(book.id);
    a.following(
        book,
        next -> {
          if (stopped) return;
          if (next == null) {
            k.toast(T.s("Marked as read"));
            a.leaveReader();
            return;
          }
          Kit.Sheet s = k.sheet(T.s("End of {0}", book.title));
          s.say(T.s("Marked as read. The next one is {0}.", next.title));
          String context = p.getString(book.key("collection"), "");
          boolean[] on = {false};
          s.go(T.s("Read {0}", next.title), "play", Kit.MAIN, () -> {
            on[0] = true;
            if (!context.isEmpty()) p.edit().putString(next.key("collection"), context).apply();
            a.start(next, false);
          });
          s.go(T.s("Back to the library"), "library", Kit.SECOND, () -> {
            on[0] = true;
            a.leaveReader();
          });
          s.onClose = () -> {
            if (!on[0] && !stopped && a.reader == this) a.leaveReader();
          };
          s.show();
        });
  }

  void togglePanels() {
    if (!ready) return;
    if (!panels(!guided)) {
      if (guided) bars(false);
      return;
    }
    if (guided) {
      bars(false);
      k.toast(boxes.isEmpty() ? T.s("No clear divisions: whole page") : T.s("{0} panels", boxes.size()));
    }
  }

  /** By panel, or not. False: the page was asked for again, and is still to come. */
  boolean panels(boolean on) {
    paper.hurry();
    guided = on;
    p.edit().putBoolean("guided", guided).apply();
    pages.panels(guided, rtl());
    if (sides()) return false;
    boxes = guided ? Panels.detect(paper.leaf.pic, rtl()) : new ArrayList<RectF>();
    which = boxes.isEmpty() ? -1 : 0;
    part = 0;
    plan();
    moved();
    listen(paper.leaf);
    return true;
  }

  /** How the balloons are read. */
  private void balloons() {
    Kit.Sheet s = k.sheet(T.s("Balloons"));
    a.balloonOptions(s.body);
    s.show();
  }

  private static final String[] PAPERS = {T.s("Black"), T.s("Paper"), T.s("Sepia")}, FITS = {T.s("Whole page~2"), T.s("Fit the width"), T.s("Fill the screen")};

  void options() {
    Kit.Sheet s = k.sheet(T.s("Reading look"));
    level(s.body, "sun", T.s("Screen brightness"), 0, 100, Light.get(a), (v, done) -> Light.set(a, v, done));
    level(s.body, "moon", T.s("Warm light"), 0, 100, Light.warmth(a), (v, done) -> Light.warmth(a, v));
    level(s.body, "image", T.s("Lighten the page"), 40, 140, p.getInt("brightness", 100), (v, done) -> tone("brightness", v));
    level(s.body, "filter", T.s("Contrast"), 60, 160, p.getInt("contrast", 100), (v, done) -> tone("contrast", v));
    k.gap(s.body, 10);
    three(s, T.s("Background"), PAPERS, "bg", this::appearance);
    k.gap(s.body, 10);
    three(s, T.s("Framing"), FITS, "fit", () -> {
      if (!sides()) paper.reset(false);
    });
    k.gap(s.body, 12);
    k.setting(s.body, null, T.s("Crop margins"), T.s("It takes off the white or black border and leaves the drawing larger."), k.flip(T.s("Crop margins"), p.getBoolean("corte", false), yes -> {
      p.edit().putBoolean("corte", yes).apply();
      paper.reset(false);
    }));
    k.setting(s.body, null, T.s("Two pages with the tablet sideways"), T.s("Side by side, like an open magazine. The cover and the wide pages stay alone."), k.flip(T.s("Two pages sideways"), p.getBoolean("dupla", true), yes -> {
      p.edit().putBoolean("dupla", yes).apply();
      sides();
    }));
    k.setting(s.body, null, T.s("Darken the other panels"), T.s("When reading by panel, the rest of the page appears dimmed."), k.flip(T.s("Darken the others"), p.getBoolean("dim", false), yes -> {
      p.edit().putBoolean("dim", yes).apply();
      paper.invalidate();
    }));
    s.go(T.s("Back to normal"), null, Kit.SECOND, () -> {
      p.edit().remove("bg").remove("brightness").remove("contrast").remove("fit").remove("corte").apply();
      appearance();
      if (!sides()) paper.reset(false);
    });
    s.show();
  }

  private void tone(String key, int v) {
    p.edit().putInt(key, v).apply();
    appearance();
  }

  private void level(LinearLayout in, String icon, String name, int from, int to, int now, Kit.Slid slid) {
    LinearLayout r = k.row();
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph(icon, 20, Ink.MUTED));
    k.add(r, v, 22, 22);
    k.gap(r, 10);
    k.add(r, k.text(name, 14, Ink.TEXT), 118, -2);
    k.add(r, k.slider(name, from, to, now, slid), 0, 46, 1);
    k.put(in, r);
  }

  private void three(Kit.Sheet s, String name, String[] of, String key, Runnable then) {
    k.put(s.body, k.text(name, 13, Ink.MUTED));
    k.gap(s.body, 7);
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    LinearLayout[] tabs = new LinearLayout[1];
    Kit.Pick[] pick = new Kit.Pick[1];
    pick[0] = n -> {
      p.edit().putInt(key, n).apply();
      then.run();
      h.removeAllViews();
      h.addView(k.tabs(of, null, n, pick[0]));
    };
    h.addView(k.tabs(of, null, p.getInt(key, 0), pick[0]));
    k.put(s.body, h);
  }

  /** The rest of what can be done with the comic open. */
  private void more() {
    Kit.Sheet s = k.sheet(book.title);
    s.go(T.s("Translate balloons"), "globe", Kit.MAIN, () -> Who.translator(a, null));
    boolean fav = a.has(book, "fav");
    s.go(fav ? T.s("Remove from favorites") : T.s("Favorite~2"), "heart", Kit.SECOND, () -> {
      a.mark(book, "fav", !fav);
      k.toast(fav ? T.s("Removed from favorites") : T.s("In your favorites"));
    });
    if (book.remote != null && !Saver.has(a, book.remote.node)) s.go(T.s("Save on the tablet to read without internet"), "tablet", Kit.SECOND, () -> a.links.save(Collections.singletonList(book)));
    s.go(T.s("Read this page aloud"), "sound", Kit.SECOND, () -> new Voice(this).open());
    s.go(T.s("How to turn the pages"), "info", Kit.SECOND, () -> {
      bars(false);
      Zones.over(a, frame);
    });
    k.gap(s.body, 14);
    a.readingOptions(s.body);
    s.show();
  }

  /** Every page, small, to go straight to one. */
  void navigator() {
    if (!ready) return;
    Kit.Sheet s = k.sheet(T.s("Browse the pages")).wide(620);
    LinearLayout go = k.row();
    EditText e = k.field(known() ? T.s("1 to {0}", total) : T.s("Page number"), "", android.text.InputType.TYPE_CLASS_NUMBER, 5);
    e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
    k.add(go, e, 0, 50, 1);
    k.gap(go, 10);
    Runnable to =
        () -> {
          int dest = 0;
          try {
            dest = Integer.parseInt(e.getText().toString());
          } catch (NumberFormatException none) {
            // Told below.
          }
          if (dest < 1 || known() && dest > total || dest > 10000) {
            e.setError(known() ? T.s("From 1 to {0}", total) : T.s("Type a number"));
            return;
          }
          s.close();
          jump(dest - 1, 0);
        };
    k.enter(e, to);
    k.add(go, k.button(T.s("Go"), Kit.MAIN, to), 70, 50);
    k.put(s.body, go);
    k.gap(s.body, 14);
    pages.noThumbs();
    int count = known() ? total : pages.count, across = Math.max(3, Math.min(5, (Math.min(k.width() - 28, 620) - 40) / 104));
    int first = Math.max(0, page - page % across - across * 2), last = Math.min(count, first + across * 8);
    if (first > 0) k.put(s.body, k.button(T.s("Before page {0}", first + 1), "up", Kit.GHOST, () -> {
      s.close();
      jump(Math.max(0, first - 1), 0);
      navigator();
    }));
    LinearLayout row = null;
    for (int n = first; n < last; n++) {
      if ((n - first) % across == 0) {
        row = k.row();
        k.put(s.body, row);
        k.gap(s.body, 9);
      } else k.gap(row, 9);
      k.add(row, small(s, n), 0, -2, 1);
    }
    if (row != null) for (int n = last - first; n % across != 0; n++) {
      k.gap(row, 9);
      k.add(row, new Space(a), 0, 1, 1);
    }
    if (last < count) k.put(s.body, k.button(T.s("After page {0}", last), "down", Kit.GHOST, () -> {
      s.close();
      jump(last, 0);
      navigator();
    }));
    s.show();
  }

  private View small(Kit.Sheet s, int n) {
    LinearLayout card = k.pad(k.col(), 5, 5, 5, 7);
    card.setGravity(Gravity.CENTER_HORIZONTAL);
    boolean here = on(n), told = tip != null && tip.in(n + 1) >= 0;
    card.setBackground(Ink.touch(k.density, here ? 0x2ac5ef62 : Ink.DEEP, 9, here ? Ink.LIME : told ? 0x99c5ef62 : Ink.LINE));
    ImageView im = new ImageView(a);
    im.setScaleType(ImageView.ScaleType.FIT_CENTER);
    k.add(card, im, -1, 122);
    k.gap(card, 5);
    k.add(card, k.strong((told ? "✦ " : "") + (n + 1), 12.5f, here || told ? Ink.LIME : Ink.MUTED), -2, -2);
    card.setContentDescription(T.s("Page {0}", n + 1));
    k.act(card, () -> {
      s.close();
      jump(n, 0);
    });
    Pages.Leaf leaf = pages.at(n, 0);
    if (leaf != null && leaf.span == 1) im.setImageBitmap(leaf.pic);
    else if (pages.near(n) || Net.free(a)) pages.thumb(n, im::setImageBitmap); // From far away too, with Wi-Fi.
    return card;
  }

  private JSONObject marks() {
    try {
      return new JSONObject(p.getString(book.key("marks"), "{}"));
    } catch (JSONException e) {
      return new JSONObject();
    }
  }

  private void marks(JSONObject o) {
    p.edit().putString(book.key("marks"), o.toString()).apply();
  }

  void bookmarks() {
    if (!ready) return;
    Kit.Sheet s = k.sheet(T.s("Bookmarks"));
    JSONObject marks = marks();
    String here = page + ":" + which;
    s.go(marks.has(here) ? T.s("Change the note on this page") : T.s("Bookmark page {0}", page + 1), "reading", Kit.MAIN, () -> note(here));
    ArrayList<String> ids = new ArrayList<>();
    for (Iterator<String> i = marks.keys(); i.hasNext(); ) {
      String id = i.next();
      if (id.matches("[0-9]{1,5}:-?[0-9]{1,3}")) ids.add(id);
    }
    Collections.sort(ids, ArchiveIndex::order);
    if (ids.isEmpty()) s.say(T.s("This comic has no bookmarks yet."));
    else k.gap(s.body, 10);
    for (String id : ids) {
      int n = Integer.parseInt(id.split(":")[0]), panel = Integer.parseInt(id.split(":")[1]);
      LinearLayout r = k.pad(k.row(), 12, 4, 2, 4);
      r.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
      LinearLayout copy = k.col();
      k.put(copy, k.strong(T.s("Page {0}{1}", n + 1, panel < 0 || !guided ? "" : T.s(", panel {0}", panel + 1)), 15, Ink.TEXT));
      if (!marks.optString(id).isEmpty()) k.put(copy, k.most(k.text(marks.optString(id), 13.5f, Ink.MUTED), 3));
      k.add(r, copy, 0, -2, 1);
      k.add(r, k.icon("edit", T.s("Edit note"), 18, Ink.MUTED, 0, () -> {
        s.close();
        note(id);
      }), 44, 46);
      k.add(r, k.icon("trash", T.s("Delete bookmark"), 18, Ink.MUTED, 0, () -> {
        marks.remove(id);
        marks(marks);
        s.close();
        bookmarks();
      }), 44, 46);
      k.act(r, () -> {
        s.close();
        if (n == page) return;
        jump(n, guided ? panel : 0);
      });
      k.put(s.body, r);
    }
    s.show();
  }

  private void note(String id) {
    Kit.Sheet s = k.sheet(T.s("Page {0}", Integer.parseInt(id.split(":")[0]) + 1));
    EditText v = k.field(T.s("A note, if you like"), marks().optString(id));
    k.put(s.body, v);
    Runnable r = () -> {
      JSONObject o = marks();
      try {
        o.put(id, v.getText().toString().trim());
      } catch (JSONException never) {
        return;
      }
      marks(o);
      s.close();
      k.toast(T.s("Page bookmarked"));
    };
    k.enter(v, r);
    k.gap(s.body, 4);
    s.stay(T.s("Save bookmark"), null, Kit.MAIN, r);
    s.show();
  }

  void appearance() {
    int bg = p.getInt("bg", 0);
    float bright = p.getInt("brightness", 100) / 100f, contrast = p.getInt("contrast", 100) / 100f;
    float scale = bright * contrast, offset = 128 * (1 - contrast) * bright;
    // The warm light goes in the same way: passing the whole screen through a filter would be to paint everything twice.
    float[] warm = Light.tint(a);
    float g = warm == null ? 1 : warm[1], b = warm == null ? 1 : warm[2];
    ColorFilter all =
        scale == 1 && offset == 0 && warm == null
            ? null
            : new ColorMatrixColorFilter(
                new float[] {
                  scale, 0, 0, 0, offset, 0, scale * g, 0, 0, offset * g, 0, 0, scale * b, 0, offset * b, 0, 0, 0,
                  1, 0
                });
    paper.ink.setColorFilter(all);
    paper.exact.setColorFilter(all);
    paper.veil.setColorFilter(warm == null ? null : Light.filter(warm));
    int back = new int[] {Color.BLACK, 0xfffaf7ed, 0xffe6d1ac}[bg];
    frame.setBackgroundColor(Color.rgb(Color.red(back), Math.round(Color.green(back) * g), Math.round(Color.blue(back) * b)));
    paper.invalidate();
    for (int i = 0; i < frame.getChildCount(); i++) warm(frame.getChildAt(i));
  }

  private void warm(View v) {
    if (v != paper) Light.small(v);
  }

  boolean key(int k, int repeats) {
    if (k == KeyEvent.KEYCODE_MENU) {
      bars(!controls);
      return true;
    }
    int dir = 0;
    // While it reads aloud, the buttons of the volume are of the voice.
    boolean vol = voice == null && p.getBoolean("vol", false);
    if (k == KeyEvent.KEYCODE_VOLUME_DOWN && vol
        || k == KeyEvent.KEYCODE_PAGE_DOWN
        || k == KeyEvent.KEYCODE_SPACE) dir = 1;
    if (k == KeyEvent.KEYCODE_VOLUME_UP && vol
        || k == KeyEvent.KEYCODE_PAGE_UP) dir = -1;
    if (k == KeyEvent.KEYCODE_DPAD_RIGHT) dir = rtl() ? -1 : 1;
    if (k == KeyEvent.KEYCODE_DPAD_LEFT) dir = rtl() ? 1 : -1;
    if (k == KeyEvent.KEYCODE_PLUS || k == KeyEvent.KEYCODE_EQUALS || k == KeyEvent.KEYCODE_MINUS) {
      paper.zoom(
          k == KeyEvent.KEYCODE_MINUS ? .75f : 1.33f,
          paper.getWidth() / 2f,
          paper.getHeight() / 2f);
      return true;
    }
    if (dir != 0) {
      if (repeats == 0) step(dir);
      return true;
    }
    return false;
  }

  private static final RectF WHOLE = new RectF(0, 0, 1, 1);

  /** The page itself: where it is, how near, and how it goes from one to the next. */
  final class Paper extends View implements Mosaic.Screen {
    /** exact: for what is already at the size of the screen. */
    final Paint ink = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), exact = new Paint();
    Pages.Leaf leaf, other; // other: the one coming in.
    /** What makes the letters sharp, at any size. */
    final Mosaic mosaic = new Mosaic(this);
    float z = 1, cx, cy, slide, base = 1;
    final GestureDetector gestures;
    private final RectF pageRect = new RectF(), sideRect = new RectF();

    // The fingers: where the one came down, the middle of all of them now, and how far they are from it.
    private float downX, downY, gx, gy, gap;
    /** pinching: two fingers are changing the size. moved: it is not a touch any more. multi: there were two or more. caught: it held a page that was still going. */
    private boolean pinching, moved, multi, touched, caught;
    /** Which way one finger goes, for as long as it is down. */
    private static final int ACROSS = 1, ALONG = 2;
    private int way;
    /** The page was already at its beginning, or at its end, when the finger came down. */
    private boolean first, last;
    private VelocityTracker speed;
    /** The page goes on by itself after the finger let go of it. */
    private final OverScroller glide = new OverScroller(a);
    private boolean rolling;
    private long woke;

    // A movement under way: the page sliding, or going from one panel to another.
    private long since;
    private int length;
    private float slideFrom, slideTo;
    /** The next page comes from below or from above, and not from the side; and it is still to come. */
    private boolean upright, pulled;
    /** The next page comes through this one instead of pushing it. */
    private boolean fade;
    private float eased;
    // Two fingers that only touch.
    private boolean two;
    private long twoAt;
    private final float[] twoXY = new float[4], twoView = new float[3];
    private float[] viewFrom, viewTo;
    /** While it goes from one place of a panel to another, the other panels stay covered. */
    private boolean covered;
    private Runnable after;

    // To where the page goes, for who makes it sharp: in points a second.
    private float vx, vy, seenX, seenY;
    private long seen;
    /** The two fingers stopped for a moment: what they are looking at is worth making sharp. */
    private boolean paused;
    private final Runnable pause =
        () -> {
          paused = true;
          invalidate();
        };

    /** The line being read out loud: where it is on the page. */
    PointF mark;

    /** The balloon that came closer, and how far it is on its way. */
    Balloon balloon;
    private long popped;
    private boolean leaving;
    private float bk, bx, by;
    /** What a balloon that comes out leaves free, for the names in it. */
    private float above, below;
    /** The part of the page that counts: all of it, or without its margins. */
    private RectF cut = new RectF(0, 0, 1, 1);

    Paper() {
      super(a);
      setClickable(true);
      setContentDescription(T.s("Comic page~2"));
      glide.setFriction(ViewConfiguration.getScrollFriction() * .75f);
      gestures =
          new GestureDetector(
              a,
              new GestureDetector.SimpleOnGestureListener() {
                public boolean onDown(MotionEvent e) {
                  return true;
                }

                public void onLongPress(MotionEvent e) {
                  if (stopped || multi || moved || caught || !ready || leaf == null || after != null) return;
                  boolean asks = Who.asks(p), up = e.getY() > getHeight() * .5f;
                  // The names go where the finger is not, and the balloon leaves them their place.
                  above = asks && up ? dp(Who.ROOM) : 0;
                  below = asks && !up ? dp(Who.ROOM) : 0;
                  boolean out = pop(e.getX(), e.getY());
                  above = below = 0;
                  float px = (e.getX() - cx) / (leaf.pic.getWidth() * z) + .5f, py = (e.getY() - cy) / (leaf.pic.getHeight() * z) + .5f;
                  asks &= px > 0 && py > 0 && px < 1 && py < 1;
                  if (asks) who.hold(px, py, up);
                  if (out || asks) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                }

                public boolean onSingleTapUp(MotionEvent e) {
                  // The sides turn at once. Only the middle waits to see if it is a double tap.
                  if (stopped || multi || moved || touched || caught || z > base * 1.03f) return true;
                  int side = side(e);
                  if (side != 0) step(side);
                  return true;
                }

                public boolean onSingleTapConfirmed(MotionEvent e) {
                  if (stopped || multi || moved || touched || caught) return true;
                  int side = side(e);
                  if (side == 0) {
                    if (balloon != null) shut();
                    else if (controls || !p.getBoolean("baloes", true) || !pop(e.getX(), e.getY())) bars(!controls);
                  }
                  else if (z > base * 1.03f) step(side);
                  return true;
                }

                public boolean onDoubleTap(MotionEvent e) {
                  if (leaf == null || touched) return false;
                  if (z > base * 1.03f) back();
                  else if (side(e) == 0) near(2.1f, e.getX(), e.getY());
                  else return onSingleTapUp(e); // Two quick turns.
                  return true;
                }
              });
    }

    public void fresh() {
      postInvalidateOnAnimation();
    }

    /** -1, 1: a side of the screen that turns the page. 0: the middle. */
    private int side(MotionEvent e) {
      if (!ready || p.getInt("turn", 0) == 1) return 0;
      float n = e.getX() / getWidth();
      return n < .25f ? (rtl() ? 1 : -1) : n > .75f ? (rtl() ? -1 : 1) : 0;
    }

    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
      hurry();
      plan();
      reset(false);
    }

    /** The lock came over it, or another app, or it is on the screen again. Later, because what follows changes what is around it. */
    protected void onVisibilityChanged(View of, int now) {
      super.onVisibilityChanged(of, now);
      a.handler.post(Reader.this::sight);
    }

    protected void onWindowVisibilityChanged(int now) {
      super.onWindowVisibilityChanged(now);
      a.handler.post(Reader.this::sight);
    }

    /** Where a page goes when it first shows: how near, and the middle of it. in: the part of it that fills the screen; null, all of it. */
    private float[] place(Bitmap pic, RectF in, boolean back) {
      int w = getWidth(), h = getHeight();
      float pw = pic.getWidth(), ph = pic.getHeight(), z = Math.min(w / pw, h / ph), cx = w / 2f, cy = h / 2f;
      if (guided && in != null) {
        RectF r = in, all = lit();
        z = Math.min(w / (pw * r.width()), h / (ph * r.height()));
        cx += (.5f - r.centerX()) * pw * z;
        cy += (.5f - r.centerY()) * ph * z;
        // From near, a panel that still fits from side to side, or from top to bottom, stays in the middle of the screen.
        if (all != null && !all.equals(in)) {
          if (pw * all.width() * z <= w + 1) cx = w / 2f + (.5f - all.centerX()) * pw * z;
          if (ph * all.height() * z <= h + 1) cy = h / 2f + (.5f - all.centerY()) * ph * z;
        }
      } else if (!guided) {
        int mode = p.getInt("fit", 0);
        RectF r = cut(pic);
        float rw = pw * r.width(), rh = ph * r.height();
        z = mode == 1 ? w / rw : mode == 2 ? Math.max(w / rw, h / rh) : Math.min(w / rw, h / rh);
        cx += (.5f - r.centerX()) * pw * z;
        cy += (.5f - r.centerY()) * ph * z;
        // Taller or wider than the screen: from the corner where one starts.
        if (rh * z > h + 1) cy = back ? h - (r.bottom - .5f) * ph * z : (.5f - r.top) * ph * z;
        if (rw * z > w + 1) cx = back != rtl() ? w - (r.right - .5f) * pw * z : (.5f - r.left) * pw * z;
      }
      return new float[] {z, cx, cy};
    }

    private RectF cut(Bitmap pic) {
      return !guided && p.getBoolean("corte", false) ? Balloon.bare(pic) : WHOLE;
    }

    void reset(boolean back) {
      if (leaf == null || getWidth() == 0 || getHeight() == 0) return;
      stay();
      balloon = null;
      cut = cut(leaf.pic);
      float[] v = place(leaf.pic, focus(), back);
      z = base = v[0];
      cx = v[1];
      cy = v[2];
      slide = 0;
      invalidate();
    }

    // ---- Movements ---------------------------------------------------------------

    private void stay() {
      after = null;
      viewFrom = viewTo = null;
      other = null;
      fade = upright = false;
      rolling = false;
      glide.abortAnimation();
    }

    private int at(int ms) {
      return (int) (ms * new float[] {.65f, 1, 1.9f}[Math.max(0, Math.min(2, p.getInt("ritmo", 1)))]);
    }

    /** Whatever is on its way arrives now. */
    void hurry() {
      rolling = false;
      glide.abortAnimation();
      Runnable r = after;
      if (r == null) return;
      if (viewTo != null) view(viewTo);
      stay();
      slide = 0;
      invalidate();
      r.run();
    }

    private void go(int ms, Runnable then) {
      since = SystemClock.uptimeMillis();
      length = ms;
      after = then;
      invalidate();
    }

    /** The next page pushes this one out. way 1: forward. */
    void bring(Pages.Leaf next, int way, Runnable then) {
      boolean up = upright || pulled; // It was the finger that pulled it from below.
      float from = up == upright ? slide : 0;
      hurry();
      pulled = false;
      if (motion() == 1) {
        slide = slideFrom = slideTo = 0;
        other = next;
        fade = true;
        balloon = null;
        go(at(230), then);
        return;
      }
      upright = up;
      slide = from;
      int sign = up ? way : way * (rtl() ? -1 : 1), whole = Math.max(1, up ? getHeight() : getWidth());
      if (slide != 0 && slide * sign > 0) slide = 0;
      slideFrom = slide;
      slideTo = -sign * whole;
      other = next;
      // A page already halfway in has less to go.
      go(at((int) (90 + 110 * Math.abs(slideTo - slideFrom) / whole)), then);
    }

    /** The same panel, whose place changed a little. Not while he is moving it. */
    void again() {
      if (after == null && !pinching && !rolling && slide == 0 && z <= base * 1.001f) travel(true);
    }

    /** From the panel on the screen to the one wanted now. */
    void travel() {
      travel(false);
    }

    /** within: it stays inside of the same panel, and the others stay covered. */
    void travel(boolean within) {
      hurry();
      if (leaf == null) return;
      if (motion() == 2 || getWidth() == 0) {
        reset(false);
        return;
      }
      slide = 0;
      balloon = null;
      float[] to = place(leaf.pic, focus(), false);
      covered = within;
      viewFrom = new float[] {z, cx, cy};
      viewTo = to;
      base = to[0];
      slideFrom = slideTo = 0;
      go(at(190), () -> {});
    }

    /** The page as it was before the zoom. */
    void back() {
      travel();
    }

    private void view(float[] v) {
      z = v[0];
      cx = v[1];
      cy = v[2];
    }

    private boolean advance() {
      float t = Math.min(1, (SystemClock.uptimeMillis() - since) / (float) length), e = 1 - (1 - t) * (1 - t);
      slide = slideFrom + (slideTo - slideFrom) * e;
      eased = e;
      if (viewTo != null)
        for (int i = 0; i < 3; i++) {
          float v = viewFrom[i] + (viewTo[i] - viewFrom[i]) * e;
          if (i == 0) z = v;
          else if (i == 1) cx = v;
          else cy = v;
        }
      return t < 1;
    }

    /** The nearest that it comes. */
    private float most() {
      return Math.max(base * 5, 4);
    }

    /** As near as f times what it is now, around this place, at once. */
    void zoom(float f, float x, float y) {
      if (leaf == null || base <= 0) return;
      hurry();
      size(z * f, x, y);
      slide = 0;
      invalidate();
    }

    private void size(float next, float x, float y) {
      next = Math.min(most(), Math.max(base, next));
      if (next <= base * 1.0001f && guided) {
        view(place(leaf.pic, focus(), false));
        return;
      }
      cx = x + (cx - x) * next / z;
      cy = y + (cy - y) * next / z;
      z = next;
      clamp();
    }

    /** The same, but one sees it coming. */
    private void near(float f, float x, float y) {
      hurry();
      if (motion() == 2) {
        zoom(f, x, y);
        return;
      }
      float[] from = {z, cx, cy};
      size(z * f, x, y);
      viewTo = new float[] {z, cx, cy};
      viewFrom = from;
      view(from);
      slide = slideFrom = slideTo = 0;
      go(at(170), () -> {});
    }

    void clamp() {
      cx = clamp(cx, leaf.pic.getWidth() * z, cut.left, cut.right, getWidth());
      cy = clamp(cy, leaf.pic.getHeight() * z, cut.top, cut.bottom, getHeight());
    }

    private float clamp(float c, float size, float from, float to, float room) {
      if (size * (to - from) <= room) return room / 2 + (.5f - (from + to) / 2) * size;
      return Math.max(room - (to - .5f) * size, Math.min((.5f - from) * size, c));
    }

    /** Whether the page, or what counts of it, is taller than the screen. */
    private boolean tall() {
      return leaf.pic.getHeight() * cut.height() * z > getHeight() + 1;
    }

    // ---- Balloons --------------------------------------------------------------------

    /** The balloon under the finger comes closer. False: there is none there. */
    private boolean pop(float x, float y) {
      if (leaf == null || balloon != null || after != null) return false;
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z;
      float px = (x - cx + w / 2) / w, py = (y - cy + h / 2) / h;
      if (px <= 0 || py <= 0 || px >= 1 || py >= 1) return false;
      Balloon b;
      try {
        b = Balloon.find(leaf.pic, px, py);
      } catch (OutOfMemoryError e) {
        return false;
      }
      return b != null && raise(b, false);
    }

    /** The one whose turn it is. */
    void lift(Speech s) {
      if (leaf == null) return;
      try {
        raise(s.cut != null ? s.cut : Balloon.of(leaf.pic, s), true);
      } catch (OutOfMemoryError e) {
        balloon = null;
      }
    }

    /** always: even when it is large enough where it is, to show that it is its turn. */
    private boolean raise(Balloon b, boolean always) {
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z;
      float bw = b.at.width() * w, bh = b.at.height() * h, letter = b.letter * h;
      // Until its letters read well, within the screen.
      float room = getHeight() - above - below;
      float k = Math.min(Math.min(getWidth() * .94f / bw, room * (room < getHeight() ? .92f : .8f) / bh), Math.max(1.5f, dp(21) / Math.max(2, letter)));
      if (k < 1.12f && !always) return false;
      k = Math.max(k, 1.04f);
      Rect part = new Rect((int) (b.at.left * leaf.pic.getWidth()), (int) (b.at.top * leaf.pic.getHeight()), (int) Math.ceil(b.at.right * leaf.pic.getWidth()), (int) Math.ceil(b.at.bottom * leaf.pic.getHeight()));
      int wide = Math.max(24, Math.round(bw * k));
      b.fill(leaf.pic, part, wide);
      balloon = b;
      bk = k;
      // It opens where it is, as far as it fits.
      float hw = bw * k / 2, hh = bh * k / 2, m = dp(10);
      bx = Math.max(hw + m, Math.min(getWidth() - hw - m, cx - w / 2 + b.at.centerX() * w));
      by = Math.max(above + hh + m, Math.min(getHeight() - below - hh - m, cy - h / 2 + b.at.centerY() * h));
      if (2 * hw + 2 * m > getWidth()) bx = getWidth() / 2f;
      if (2 * hh + 2 * m > room) by = above + room / 2;
      popped = SystemClock.uptimeMillis();
      leaving = false;
      invalidate();
      // The same balloon by the full size of the page.
      final Pages.Leaf on = leaf;
      mosaic.cut(
          on,
          new RectF(b.at),
          wide,
          s -> {
            if (stopped || leaf != on || balloon != b || s == null) return;
            b.fill(s, new Rect(0, 0, s.getWidth(), s.getHeight()), wide);
            invalidate();
          });
      return true;
    }

    void shut() {
      if (balloon == null || leaving) return;
      leaving = true;
      popped = SystemClock.uptimeMillis();
      invalidate();
    }

    final Paint veil = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);

    private void balloon(Canvas c) {
      float t = Math.min(1, (SystemClock.uptimeMillis() - popped) / 170f), e = 1 - (1 - t) * (1 - t) * (1 - t);
      if (leaving) e = 1 - e;
      Balloon b = balloon;
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z;
      float x0 = cx - w / 2 + b.at.centerX() * w, y0 = cy - h / 2 + b.at.centerY() * h, k = 1 + (bk - 1) * e;
      float x = x0 + (bx - x0) * e, y = y0 + (by - y0) * e, hw = b.at.width() * w * k / 2, hh = b.at.height() * h * k / 2;
      c.drawColor((int) (0x9a * e) << 24);
      sideRect.set(x - hw, y - hh, x + hw, y + hh);
      veil.setAlpha(255);
      c.drawBitmap(b.pic, null, sideRect, veil);
      if (t < 1) postInvalidateOnAnimation();
      else if (leaving) {
        balloon = null;
        postInvalidateOnAnimation();
      }
    }

    // ---- Drawing ---------------------------------------------------------------

    /** How fast the page goes over the screen, or the screen over the page. */
    private void pace() {
      long now = SystemClock.uptimeMillis(), ms = now - seen;
      if (ms <= 0) return;
      if (ms > 100) vx = vy = 0;
      else {
        vx += ((seenX - cx) * 1000 / ms - vx) * .5f;
        vy += ((seenY - cy) * 1000 / ms - vy) * .5f;
      }
      seenX = cx;
      seenY = cy;
      seen = now;
    }

    protected void onDraw(Canvas c) {
      if (leaf == null || leaf.pic.isRecycled()) return;
      boolean more = after != null && advance();
      if (rolling && after == null) {
        if (glide.computeScrollOffset()) {
          cx = glide.getCurrX();
          cy = glide.getCurrY();
          clamp();
          more = true;
        } else rolling = false;
      }
      pace();
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z;
      int wide = getWidth(), high = getHeight();
      // On whole points of the screen: it is there that what is sharp looks sharp.
      float left = Math.round(cx - w / 2), top = Math.round(cy - h / 2);
      pageRect.set(left, top, left + w, top + h);
      if (Math.abs(slide) < (upright ? high : wide)) {
        c.save();
        c.translate(upright ? 0 : Math.round(slide), upright ? Math.round(slide) : 0);
        c.clipRect(0, 0, wide, high);
        float x0 = 0, y0 = 0, x1 = wide, y1 = high;
        RectF box = lit();
        if (box != null && (viewTo == null ? z <= base * 1.001f : covered)) {
          if (p.getBoolean("dim", false)) {
            ink.setAlpha(58);
            c.drawBitmap(leaf.pic, null, pageRect, ink);
            ink.setAlpha(255);
          }
          x0 = Math.max(0, left + w * box.left);
          y0 = Math.max(0, top + h * box.top);
          x1 = Math.min(wide, left + w * box.right);
          y1 = Math.min(high, top + h * box.bottom);
          c.clipRect(x0, y0, x1, y1);
        }
        mosaic.look(leaf, w, h, (int) (x0 - left), (int) (y0 - top), (int) Math.ceil(x1 - left), (int) Math.ceil(y1 - top), vx, vy, viewTo == null && (!pinching || paused));
        if (!mosaic.whole(leaf, w)) c.drawBitmap(leaf.pic, null, pageRect, ink);
        mosaic.draw(c, leaf, left, top, w, exact, ink);
        c.restore();
      }
      if (fade && other != null && !other.pic.isRecycled()) {
        float[] v = place(other.pic, null, false);
        float sw = other.pic.getWidth() * v[0] / 2, sh = other.pic.getHeight() * v[0] / 2;
        sideRect.set(v[1] - sw, v[2] - sh, v[1] + sw, v[2] + sh);
        // The one leaving goes away too, where the new one does not cover it.
        c.drawColor((frameColor() & 0xffffff) | (int) (255 * eased) << 24);
        ink.setAlpha((int) (255 * eased));
        c.drawBitmap(other.pic, null, sideRect, ink);
        ink.setAlpha(255);
      }
      if (slide != 0 && !guided) {
        int way = (slide < 0 ? 1 : -1) * (!upright && rtl() ? -1 : 1);
        Pages.Leaf side = other != null ? other : beside(way);
        if (side != null && !side.pic.isRecycled()) {
          float[] v = place(side.pic, null, way < 0);
          float sw = side.pic.getWidth() * v[0] / 2, sh = side.pic.getHeight() * v[0] / 2;
          float x = upright ? 0 : slide + (slide < 0 ? wide : -wide), y = !upright ? 0 : slide + (slide < 0 ? high : -high);
          sideRect.set(x + v[1] - sw, y + v[2] - sh, x + v[1] + sw, y + v[2] + sh);
          c.save();
          c.clipRect(x, y, x + wide, y + high);
          c.drawBitmap(side.pic, null, sideRect, ink);
          c.restore();
        }
      }
      if (mark != null && slide == 0) {
        veil.setStyle(Paint.Style.STROKE);
        veil.setStrokeWidth(dp(4));
        veil.setColor(0xb00e151f);
        float mx = pageRect.left + w * mark.x, my = pageRect.top + h * mark.y;
        c.drawCircle(mx, my, dp(27), veil);
        veil.setStrokeWidth(dp(2.5f));
        veil.setColor(Ink.LIME);
        c.drawCircle(mx, my, dp(27), veil);
        veil.setStyle(Paint.Style.FILL);
      }
      if (balloon != null) balloon(c);
      if (more) postInvalidateOnAnimation();
      else if (after != null) {
        final Runnable mine = after;
        post(
            () -> {
              if (after == mine) hurry();
            });
      }
    }

    /** The page that comes after this one, or before. Null: it is not here yet, or there is none. */
    private Pages.Leaf beside(int way) {
      return way > 0 ? pages.at(page + span(), 1) : pages.at(page - 1, -1);
    }

    // ---- Touch -------------------------------------------------------------------

    /** Two fingers down and up again at once, without going anywhere. */
    private boolean pair(MotionEvent e) {
      int act = e.getActionMasked(), n = e.getPointerCount();
      if (act == MotionEvent.ACTION_POINTER_DOWN) {
        two = n == 2 && e.getEventTime() - e.getDownTime() < 180;
        twoAt = e.getEventTime();
        if (two) {
          for (int i = 0; i < 2; i++) {
            twoXY[i * 2] = e.getX(i);
            twoXY[i * 2 + 1] = e.getY(i);
          }
          twoView[0] = z;
          twoView[1] = cx;
          twoView[2] = cy;
        }
      } else if (two && act == MotionEvent.ACTION_MOVE && n == 2) {
        for (int i = 0; i < 2; i++) two &= Math.abs(e.getX(i) - twoXY[i * 2]) < dp(14) && Math.abs(e.getY(i) - twoXY[i * 2 + 1]) < dp(14);
      } else if (two && act == MotionEvent.ACTION_POINTER_UP) {
        two = false;
        if (e.getEventTime() - twoAt >= 280) return false;
        view(twoView); // They moved it a little, without wanting to.
        invalidate();
        return true;
      }
      return false;
    }

    public boolean onTouchEvent(MotionEvent e) {
      int act = e.getActionMasked();
      if (act == MotionEvent.ACTION_DOWN || e.getEventTime() - woke > 2000) {
        woke = e.getEventTime();
        wake();
      }
      if (act == MotionEvent.ACTION_DOWN) {
        // With a balloon out, any touch only puts it back; unless one goes from balloon to balloon.
        touched = balloon != null && steps() == 0;
        if (touched) shut();
        if (who.shown()) {
          who.hide();
          touched = true;
        }
        two = false;
        caught = rolling;
        hurry();
        downX = e.getX();
        downY = e.getY();
        moved = multi = pinching = upright = pulled = false;
        way = 0;
        slide = 0;
        if (leaf != null && leaf.pic != null) {
          float h = leaf.pic.getHeight() * z;
          first = cy >= (.5f - cut.top) * h - 2;
          last = cy <= getHeight() - (cut.bottom - .5f) * h + 2;
        }
        if (speed == null) speed = VelocityTracker.obtain();
        speed.clear();
        if (banner.getVisibility() != View.GONE) banner.setVisibility(View.GONE);
      }
      if (touched) return true;
      Calm.moving();
      if (speed != null) speed.addMovement(e);
      if (e.getPointerCount() > 1) multi = true;
      if (p.getBoolean("rapido", false) && pair(e)) {
        pinching = false;
        quick();
        return true;
      }
      gestures.onTouchEvent(e);
      follow(e);
      if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
        if (pinching) {
          pinching = false;
          removeCallbacks(pause);
          invalidate();
        }
        if (leaf != null && ready && after == null) let(e, act == MotionEvent.ACTION_UP);
        slip();
      }
      return true;
    }

    private void slip() {
      if (speed != null) speed.recycle();
      speed = null;
    }

    /** Where the fingers are now, and what the page does for them. */
    private void follow(MotionEvent e) {
      int act = e.getActionMasked(), n = e.getPointerCount(), gone = act == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1, many = 0;
      float x = 0, y = 0, d = 0;
      for (int i = 0; i < n; i++) {
        if (i == gone) continue;
        x += e.getX(i);
        y += e.getY(i);
        many++;
      }
      x /= many;
      y /= many;
      if (many > 1) {
        for (int i = 0; i < n; i++) if (i != gone) d += (float) Math.hypot(e.getX(i) - x, e.getY(i) - y);
        d = Math.max(dp(14), d / many);
      }
      float dx = x - gx, dy = y - gy, f = gap > 0 && d > 0 ? d / gap : 1;
      gx = x;
      gy = y;
      gap = d;
      if (act != MotionEvent.ACTION_MOVE) {
        // One finger more, or one less: it goes on from where they are now.
        if (act == MotionEvent.ACTION_POINTER_UP && many == 1) {
          downX = x;
          downY = y;
          if (leaf != null && z > base * 1.02f) moved = true;
          if (speed != null) speed.clear();
          if (pinching) {
            pinching = false;
            removeCallbacks(pause);
            invalidate();
          }
        }
        return;
      }
      if (leaf == null || !ready || after != null) return;
      if (many > 1) {
        if (!pinching) {
          if (upright || slide != 0) slide = 0;
          pinching = true;
          if (balloon != null) shut();
        }
        cx += dx;
        cy += dy;
        size(z * f, x, y);
        if (Math.abs(f - 1) > .002f) {
          paused = false;
          removeCallbacks(pause);
          postDelayed(pause, 110);
        }
        invalidate();
      } else drag(x, y, dx, dy);
    }

    /** One finger. */
    private void drag(float x, float y, float dx, float dy) {
      float ax = x - downX, ay = y - downY;
      boolean near = z > base * 1.02f, turns = p.getInt("turn", 0) != 2 && waiting < 0 && !multi;
      if (!moved) {
        if (Math.max(Math.abs(ax), Math.abs(ay)) < dp(6)) return;
        moved = true;
        if (balloon != null) shut();
        // Nothing of what the finger did until now is lost.
        dx = ax;
        dy = ay;
      }
      if (way == 0) way = Math.abs(ax) > Math.abs(ay) ? ACROSS : ALONG;
      if (near) {
        cx += dx;
        cy += dy;
        clamp();
      } else if (way == ACROSS) {
        if (guided) {
          if (turns) slide = ax * .3f;
        } else {
          // Wider than the screen, it moves first; and then the next page comes.
          float before = cx;
          cx += dx;
          clamp();
          if (turns) slide += dx - (cx - before);
        }
      } else if (!guided && (tall() || upright)) {
        // The same from top to bottom: at the end of a page the next one comes after it, as in a roll of paper.
        float back = upright ? slide : 0;
        if (back != 0 && (back > 0) != (dy > 0)) {
          float left = back + dy;
          boolean over = (left > 0) != (back > 0);
          slide = over ? 0 : left;
          dy = over ? left : 0;
        }
        float before = cy;
        cy += dy;
        clamp();
        float more = dy - (cy - before);
        if (more != 0 && turns && (more > 0 ? first : last)) {
          upright = true;
          slide += beside(more > 0 ? -1 : 1) != null ? more : more * .4f;
        }
      }
      invalidate();
    }

    /** The last finger went away: the page goes on, turns, or comes back to its place. */
    private void let(MotionEvent e, boolean up) {
      float ax = e.getX() - downX, ay = e.getY() - downY, sx = 0, sy = 0;
      if (speed != null) {
        speed.computeCurrentVelocity(1000, ViewConfiguration.get(a).getScaledMaximumFlingVelocity());
        sx = speed.getXVelocity();
        sy = speed.getYVelocity();
      }
      boolean near = z > base * 1.02f, turns = p.getInt("turn", 0) != 2 && waiting < 0 && !multi;
      int firm = Math.max(1, Math.min(5, p.getInt("peso", 2)));
      if (upright && slide != 0) {
        // From below or from above: a good push, or far enough.
        boolean turn = up && turns && (Math.abs(slide) > getHeight() * new float[] {.06f, .1f, .16f, .24f, .32f}[firm - 1] || slide * sy > 0 && Math.abs(sy) > dp(420));
        if (turn) {
          pulled = true;
          Reader.this.turn(slide < 0 ? 1 : -1);
        }
        home();
        return;
      }
      if (up && moved && (near || way == ALONG && !guided && tall())) {
        roll(near ? sx : 0, sy);
        return;
      }
      float amount = guided ? ax : slide;
      if (!moved && Math.abs(ax) > dp(12) && !near) amount = ax;
      boolean turn =
          up
              && !near
              && Math.abs(ax) > Math.abs(ay) * 1.1f
              && turns
              && (Math.abs(amount) > getWidth() * new float[] {.08f, .15f, .24f, .34f, .45f}[firm - 1]
                  || Math.abs(amount) > dp(new int[] {18, 28, 46, 70, 100}[firm - 1]) && e.getEventTime() - e.getDownTime() < 340);
      if (turn) Reader.this.turn((amount < 0 ? 1 : -1) * (rtl() ? -1 : 1));
      home();
    }

    /** Not enough to turn, or nothing there to turn to yet: the page goes back to its place. */
    private void home() {
      if (after != null || slide == 0) return;
      slideFrom = slide;
      slideTo = 0;
      go(120, () -> upright = false);
    }

    /** It goes on by itself, slower and slower, up to its edge. */
    private void roll(float sx, float sy) {
      if (Math.hypot(sx, sy) < dp(60)) return;
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z;
      float x0 = clamp(-1e6f, w, cut.left, cut.right, getWidth()), x1 = clamp(1e6f, w, cut.left, cut.right, getWidth());
      float y0 = clamp(-1e6f, h, cut.top, cut.bottom, getHeight()), y1 = clamp(1e6f, h, cut.top, cut.bottom, getHeight());
      glide.fling(Math.round(cx), Math.round(cy), Math.round(sx), Math.round(sy), (int) Math.floor(x0), (int) Math.ceil(x1), (int) Math.floor(y0), (int) Math.ceil(y1));
      rolling = true;
      invalidate();
    }

    private int frameColor() {
      return new int[] {Color.BLACK, 0xfffaf7ed, 0xffe6d1ac}[Math.max(0, Math.min(2, p.getInt("bg", 0)))];
    }
  }
}
