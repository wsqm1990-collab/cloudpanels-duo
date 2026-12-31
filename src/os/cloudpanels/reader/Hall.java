package os.cloudpanels.reader;

import android.content.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.duo.lite.R;

/** The library as in CloudPanels: its five parts, its folders, its shelves and its collections. */
final class Hall implements Library.Heard, Grid.Taps {
  static final int LIBRARY = 0, READING = 1, COLLECTIONS = 2, ASSISTANT = 3, SETTINGS = 4;
  private static final String[] NAMES = {T.s("Library"), T.s("Reading"), T.s("Collections"), T.s("Assistant"), T.s("Settings")}, ICONS = {"library", "reading", "collections", "assistant", "settings"};
  private static final String[] SORTS = {T.s("Title"), T.s("Recently read"), T.s("Series"), T.s("Publisher"), T.s("Year"), T.s("Size")}, GROUPS = {T.s("No grouping"), T.s("By series"), T.s("By publisher"), T.s("By year"), T.s("By folder")};
  static final int FOLDERS = 0, ALL = 1, FAVORITES = 2, LATER = 3, HERE = 4;

  final Home a;
  final Kit k;
  private final Library lib;
  int tab, mode, status;
  private int sort, group;
  /** The folders as shelves of a shop, instead of a grid. */
  private boolean racks;
  String path = "", publisher = "", series = "", character = "", query = "";
  /** The collection open: of the iPad, or one made here. */
  Orders.Order order;
  String own = "";
  private List<Orders.Order> orders;
  private Set<String> picked;
  private FrameLayout content;
  private LinearLayout nav, frame;
  private EditText search;
  private View wipe;
  private TextView state, saving;
  private ListView list;
  private ScrollView scroll;
  private final Map<String, int[]> spots = new HashMap<>();
  private Muse muse;
  private boolean quiet;
  /** Which screen is the one drawn now: what was asked for may still be on its way. */
  private String drawn = "";
  private volatile int asked;
  private int shown;
  /** With no more comics than this, a screen is gathered at once, without going to the background. */
  static final int FEW = 250;
  private final java.util.concurrent.ExecutorService helper = java.util.concurrent.Executors.newSingleThreadExecutor();

  Hall(Home a) {
    this.a = a;
    k = a.k;
    lib = a.lib;
    sort = a.p.getInt("ordem", 0);
    group = a.p.getInt("grupo", 0);
    mode = a.p.getInt("modo", FOLDERS);
    racks = a.p.getBoolean("estante", false);
    Tomes.heard.add(line);
    Tomes.onOver = over;
    if (Tomes.late != null) k.toast(Tomes.late);
    Tomes.late = null;
  }

  private boolean narrow() {
    return k.width() < 460;
  }

  private int edge() {
    return narrow() ? 14 : 22;
  }

  // ---- The frame around everything -----------------------------------------------------------

  /** Puts the library on the screen. */
  void show() {
    if (a.ended || a.reader != null) return;
    keepSpot();
    frame = k.col();
    frame.setBackgroundColor(Ink.BG);
    frame.setFocusableInTouchMode(true);
    LinearLayout top = k.pad(k.row(), edge(), 9, edge(), 5);
    LinearLayout brand = k.row();
    ImageView sign = new ImageView(a);
    sign.setImageResource(R.drawable.sinal);
    k.add(brand, sign, 34, 34);
    k.gap(brand, 9);
    android.text.SpannableString name = new SpannableString("CloudPanels");
    name.setSpan(new Face(k.semi), 0, 5, 0);
    k.add(brand, k.one(k.text(name, narrow() ? 19 : 22, Ink.TEXT)), -2, -2);
    k.act(brand, a::finish);
    brand.setContentDescription(T.s("CloudPanels. Back to the start."));
    k.add(top, brand, -2, 46);
    if (k.land()) k.add(top, search(), 0, -2, 1);
    else k.push(top);
    if (!narrow()) {
      Bits bits = new Bits(k, true);
      k.act(bits, () -> Quick.panel(k, a::system));
      k.add(top, bits, -2, -2);
      k.gap(top, 14);
    }
    k.add(top, k.button(narrow() ? "+" : T.s("+  Add"), Kit.MAIN, () -> a.links.add()), -2, 44).setContentDescription(T.s("Add comics"));
    k.put(frame, top);
    if (!k.land()) k.put(frame, search());
    k.rule(frame);
    content = new FrameLayout(a);
    k.add(frame, content, -1, 0, 1);
    k.rule(frame);
    nav = k.row();
    nav.setBackgroundColor(Ink.DEEP);
    k.put(frame, nav);
    a.setContentView(frame);
    Light.warm(a);
    fill();
  }

  private static final class Face extends android.text.style.MetricAffectingSpan {
    private final android.graphics.Typeface f;

    Face(android.graphics.Typeface f) {
      this.f = f;
    }

    public void updateDrawState(TextPaint p) {
      p.setTypeface(f);
    }

    public void updateMeasureState(TextPaint p) {
      p.setTypeface(f);
    }
  }

  private View search() {
    LinearLayout r = k.land() ? k.pad(k.row(), 22, 0) : k.pad(k.row(), edge(), 4, edge(), 11);
    LinearLayout box = k.pad(k.row(), 14, 0, 4, 0);
    box.setBackground(Ink.box(k.density, Ink.DEEP, 10, 0xff303d50));
    ImageView glass = new ImageView(a);
    glass.setImageDrawable(k.glyph("search", 19, Ink.MUTED));
    k.add(box, glass, 20, 20);
    k.gap(box, 11);
    search = new EditText(a);
    search.setHint(narrow() ? T.s("Search…") : T.s("Search titles, publishers, characters…"));
    search.setHintTextColor(0xff8b9aad);
    search.setTextColor(Ink.TEXT);
    search.setTypeface(k.regular);
    search.setTextSize(15.5f);
    search.setSingleLine();
    search.setBackground(null);
    search.setPadding(0, 0, 0, 0);
    search.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
    search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    search.setText(query);
    k.add(box, search, 0, 46, 1);
    wipe = k.icon("close", T.s("Clear the search"), 18, Ink.MUTED, 0, () -> search.setText(""));
    wipe.setVisibility(query.isEmpty() ? View.INVISIBLE : View.VISIBLE);
    k.add(box, wipe, 44, 44);
    k.add(r, box, 0, 48, 1);
    final Runnable find =
        () -> {
          String now = search.getText().toString().trim();
          if (now.equals(query)) return;
          keepSpot();
          query = now;
          tab = LIBRARY;
          order = null;
          own = "";
          fill();
        };
    search.addTextChangedListener(
        new TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(Editable s) {
            if (quiet) return;
            wipe.setVisibility(s.length() == 0 ? View.INVISIBLE : View.VISIBLE);
            search.removeCallbacks(find);
            search.postDelayed(find, 260);
          }
        });
    search.setOnEditorActionListener(
        (v, i, e) -> {
          keyboard(false);
          return true;
        });
    return r;
  }

  void keyboard(boolean yes) {
    if (yes || search == null) return;
    ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(), 0);
    frame.requestFocus();
  }

  private void clearSearch() {
    query = "";
    if (search == null || search.length() == 0) return;
    quiet = true;
    search.setText("");
    quiet = false;
    wipe.setVisibility(View.INVISIBLE);
  }

  private void bar() {
    nav.removeAllViews();
    if (picked != null) {
      picking();
      return;
    }
    for (int i = 0; i < NAMES.length; i++) {
      int n = i;
      boolean on = tab == i;
      LinearLayout l = k.col();
      l.setGravity(Gravity.CENTER);
      ImageView v = new ImageView(a);
      v.setImageDrawable(k.glyph(ICONS[i], 23, on ? Ink.LIME : 0xff8494a9));
      k.add(l, v, 24, 24);
      k.gap(l, 5);
      TextView t = k.fit(k.strong(NAMES[i], narrow() ? 11 : 12, on ? Ink.LIME : 0xff8494a9));
      t.setGravity(Gravity.CENTER);
      k.add(l, t, -2, -2);
      l.setContentDescription(NAMES[i]);
      l.setBackground(Ink.touch(k.density, 0x00101010, 0, 0));
      k.act(l, () -> go(n));
      k.add(nav, l, 0, 66, 1);
    }
  }

  void go(int target) {
    keepSpot();
    keyboard(false);
    boolean again = target == tab;
    tab = target;
    order = null;
    own = "";
    picked = null;
    clearSearch();
    if (again && target == LIBRARY) {
      path = "";
      status = 0;
      publisher = series = character = "";
    }
    fill();
  }

  /** Into a folder of the library. */
  void into(Library.Root r) {
    keepSpot();
    clearSearch();
    tab = LIBRARY;
    mode(FOLDERS);
    status = 0;
    publisher = series = character = "";
    order = null;
    own = "";
    picked = null;
    path = lib.used().size() == 1 ? "" : r.name;
    if (frame == null) show();
    else fill();
  }

  private void mode(int m) {
    mode = m;
    a.p.edit().putInt("modo", m).apply();
  }

  /**
   * What the frame holds, for the part that is open. With many comics it is gathered in the background, and what was
   * there stays until it is ready: the screen answers all the time.
   */
  void fill() {
    if (content == null || a.reader != null) return;
    final int mine = ++asked;
    bar();
    if (tab == ASSISTANT || tab == SETTINGS) {
      empty();
      if (tab == SETTINGS) settings();
      else {
        if (muse == null) muse = new Muse(a);
        content.addView(muse.view());
      }
      settle();
      return;
    }
    final Ask q = new Ask();
    if (q.stock.all.size() <= FEW) {
      draw(q, gather(q, mine));
      return;
    }
    a.handler.postDelayed(
        () -> {
          if (mine == asked && shown != asked) patience(q);
        },
        content.getChildCount() == 0 ? 120 : 450);
    helper.execute(
        () -> {
          if (mine != asked) return;
          Library.polite();
          final Found f = gather(q, mine);
          if (f != null)
            a.main(
                () -> {
                  if (mine == asked && content != null && a.reader == null) draw(q, f);
                });
        });
  }

  void close() {
    Tomes.heard.remove(line);
    if (Tomes.onOver == over) Tomes.onOver = null;
    asked++;
    helper.shutdownNow();
  }

  private void empty() {
    list = null;
    scroll = null;
    volume = null;
    state = saving = null;
    if (muse != null) muse.leave();
    content.removeAllViews();
  }

  /** It is taking a while: something says so. */
  private void patience(Ask q) {
    if (content == null || a.reader != null) return;
    empty();
    LinearLayout c = k.col();
    c.setGravity(Gravity.CENTER_HORIZONTAL);
    k.add(c, new ProgressBar(a), 46, 46);
    k.gap(c, 14);
    k.add(c, k.text(String.format(T.locale, T.s("Organizing %,d comics…"), q.stock.all.size()), 14.5f, Ink.MUTED), -2, -2);
    content.addView(c, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    drawn = "";
  }

  private void draw(Ask q, Found f) {
    if (drawn.equals(spot())) keepSpot(); // He may have moved it while the new one was on its way.
    empty();
    if (q.tab == LIBRARY) library(q, f);
    else if (q.tab == READING) reading(f);
    else if (q.order != null || !q.own.isEmpty()) collection(q, f);
    else collections(f);
    settle();
  }

  private void settle() {
    shown = asked;
    words();
    drawn = spot();
    int[] at = spots.get(drawn);
    if (at != null && list != null) list.setSelectionFromTop(at[0], at[1]);
    if (at != null && scroll != null) {
      ScrollView s = scroll;
      s.post(() -> s.scrollTo(0, at[0]));
    }
  }

  // ---- What goes on the screen, gathered ---------------------------------------------------------

  /** What was asked for, as it was at that moment: he may touch something else meanwhile. */
  private final class Ask {
    final int tab = Hall.this.tab, mode = Hall.this.mode, status = Hall.this.status, sort = Hall.this.sort, group = Hall.this.group;
    final boolean racks = Hall.this.racks, picking = picked != null;
    final String path = Hall.this.path, base = Hall.this.base(), query = Hall.this.query, publisher = Hall.this.publisher, series = Hall.this.series, character = Hall.this.character, own = Hall.this.own;
    final Orders.Order order = Hall.this.order;
    final List<Orders.Order> orders = Hall.this.orders;
    final Library.Stock stock = lib.stock();
    final String wanted = ArchiveIndex.norm(query).trim();
    final boolean finding = !wanted.isEmpty(), folders = mode == FOLDERS && !finding;
    final boolean narrowed = status != 0 || !publisher.isEmpty() || !series.isEmpty() || !character.isEmpty();
    /** The folders as the shelves of a shop. */
    final boolean shop = folders && racks && !picking && !narrowed && !stock.all.isEmpty();
  }

  /** Some comics under one name. */
  private static final class Bunch {
    final String name;
    final List<Book> books = new ArrayList<>();

    Bunch(String name) {
      this.name = name;
    }
  }

  private static final class Found {
    /** Of the library: what is in this part of it, and what the filters leave. */
    final List<Book> in = new ArrayList<>(), out = new ArrayList<>();
    List<Stack.Pile> piles = new ArrayList<>();
    List<Bunch> sets;
    List<String> houses = new ArrayList<>(), lines = new ArrayList<>(), people = new ArrayList<>();
    int favorites, later, here;
    Book last;
    /** Being read, and read, the last ones first. */
    final List<Book> now = new ArrayList<>(), done = new ArrayList<>();
    List<Book> next = new ArrayList<>();
    /** Collections made here, and of the iPad. */
    final List<Stack.Pile> mine = new ArrayList<>(), theirs = new ArrayList<>();
    /** One collection. */
    final List<Integer> places = new ArrayList<>();
    final Map<String, Orders.Part> tips = new HashMap<>();
    final StringBuilder gone = new StringBuilder();
    int missing;
  }

  /** Null: it is not wanted any more. */
  private Found gather(Ask q, int mine) {
    Found f = new Found();
    if (q.tab == LIBRARY) {
      if (!library(q, f, mine)) return null;
    } else if (q.tab == READING) read(q, f);
    else if (q.order != null || !q.own.isEmpty()) collection(q.order, q.own, q.stock, f);
    else collections(q, f);
    return mine == asked ? f : null;
  }

  private boolean library(Ask q, Found f, int mine) {
    // Thousands of comics are in some dozens of folders: what each folder is here is found out once.
    Map<String, Object> spots = new HashMap<>();
    Map<String, Stack.Pile> piles = new HashMap<>();
    String deep = q.base + " / ";
    long newest = 0;
    int n = 0;
    for (Book b : q.stock.all) {
      if ((++n & 127) == 0 && mine != asked) return false;
      Places.Place at = a.places.get(b.id);
      boolean here = b.remote == null || Saver.has(a, b.remote.node);
      if (at.fav) f.favorites++;
      if (at.later) f.later++;
      if (here) f.here++;
      if (at.started() && (f.last == null || at.time > newest)) {
        f.last = b;
        newest = at.time;
      }
      if (q.shop && q.path.isEmpty()) read(b, at, f);
      if (!q.folders) {
        if (q.finding ? a.facts.holds(b, q.wanted) : q.mode == FAVORITES ? at.fav : q.mode == LATER ? at.later : q.mode != HERE || here) f.in.add(b);
        continue;
      }
      String w = b.where == null ? "" : b.where;
      Object spot = spots.get(w);
      if (spot == null) {
        if (w.equals(q.base)) spot = f.in;
        else if (!q.base.isEmpty() && !w.startsWith(deep)) spot = f;
        else {
          int from = q.base.isEmpty() ? 0 : deep.length(), end = w.indexOf(" / ", from);
          String name = w.substring(from, end < 0 ? w.length() : end);
          Stack.Pile p = piles.get(name);
          if (p == null) {
            piles.put(name, p = new Stack.Pile());
            p.name = name;
            p.path = q.base.isEmpty() ? name : deep + name;
          }
          spot = p;
        }
        spots.put(w, spot);
      }
      if (spot == f.in) f.in.add(b);
      if (!(spot instanceof Stack.Pile)) continue;
      Stack.Pile p = (Stack.Pile) spot;
      p.count++;
      if (at.done) p.done++;
      if (at.started()) p.going++;
      if (p.top.size() < 3) p.top.add(b);
      if (q.racks && p.front.size() < Rack.MOST) p.front.add(b);
    }
    f.piles = new ArrayList<>(piles.values());
    final Map<String, int[]> keys = new HashMap<>();
    for (Stack.Pile p : f.piles) keys.put(p.name, Names.key(p.name));
    Collections.sort(f.piles, (x, y) -> {
      int r = Names.compare(keys.get(x.name), keys.get(y.name));
      return r != 0 ? r : x.name.compareTo(y.name);
    });
    if (q.shop && q.path.isEmpty()) next(q.stock, f);
    if (f.in.isEmpty()) return true;
    boolean facts = !q.shop || q.narrowed;
    Set<String> houses = new LinkedHashSet<>(), lines = new LinkedHashSet<>(), people = new LinkedHashSet<>();
    for (Book b : f.in) {
      if ((++n & 127) == 0 && mine != asked) return false;
      if (facts) {
        Facts.Fact x = a.facts.get(b);
        if (!x.publisher.isEmpty()) houses.add(x.publisher);
        if (!x.series.isEmpty()) lines.add(x.series);
        people.addAll(x.characters);
      }
      if (fits(q, b)) f.out.add(b);
    }
    f.houses = ArchiveIndex.names(houses);
    f.lines = ArchiveIndex.names(lines);
    f.people = ArchiveIndex.names(people);
    if (mine != asked) return false;
    order(f.out, q.sort);
    if (q.group != 0 && !q.shop) f.sets = sets(f.out, q.group);
    return true;
  }

  private boolean fits(Ask q, Book b) {
    Places.Place at = a.places.get(b.id);
    if (q.status == 1 && (at.done || at.started()) || q.status == 2 && !at.started() || q.status == 3 && !at.done) return false;
    if (q.publisher.isEmpty() && q.series.isEmpty() && q.character.isEmpty()) return true;
    Facts.Fact f = a.facts.get(b);
    return (q.publisher.isEmpty() || f.publisher.equals(q.publisher)) && (q.series.isEmpty() || f.series.equals(q.series)) && (q.character.isEmpty() || f.characters.contains(q.character));
  }

  /** By name; or by something else first, and then by name. What they are compared by is made only once for each. */
  private void order(List<Book> l, int sort) {
    Book.sort(l);
    if (sort == 0) return;
    Map<String, Long> rank = null;
    if (sort != 1 && sort != 5) {
      Set<String> all = new HashSet<>();
      for (Book b : l) all.add(name(b, sort));
      rank = rank(all);
    }
    Ranked[] by = new Ranked[l.size()];
    for (int i = 0; i < by.length; i++) {
      by[i] = new Ranked();
      Book b = by[i].book = l.get(i);
      by[i].at = sort == 1 ? -a.at(b) : sort == 5 ? -b.size() : rank.get(name(b, sort));
    }
    Arrays.sort(by, (x, y) -> Long.compare(x.at, y.at));
    for (int i = 0; i < by.length; i++) l.set(i, by[i].book);
  }

  private static final class Ranked {
    Book book;
    long at;
  }

  private String name(Book b, int sort) {
    Facts.Fact f = a.facts.get(b);
    return sort == 2 ? f.series : sort == 3 ? f.publisher : f.year;
  }

  /** The place of each name in their order. The same one for names that count as the same; without any, at the end. */
  private static Map<String, Long> rank(Collection<String> all) {
    final Map<String, int[]> keys = new HashMap<>();
    List<String> in = new ArrayList<>();
    for (String s : all)
      if (!keys.containsKey(s)) {
        keys.put(s, Names.key(s));
        in.add(s);
      }
    Collections.sort(in, (x, y) -> x.isEmpty() != y.isEmpty() ? (x.isEmpty() ? 1 : -1) : Names.compare(keys.get(x), keys.get(y)));
    Map<String, Long> out = new HashMap<>();
    long n = 0;
    String before = null;
    for (String s : in) {
      if (before == null || before.isEmpty() != s.isEmpty() || Names.compare(keys.get(before), keys.get(s)) != 0) n++;
      out.put(s, n);
      before = s;
    }
    return out;
  }

  private List<Bunch> sets(List<Book> l, int group) {
    String[] names = new String[l.size()];
    for (int i = 0; i < names.length; i++) {
      Book b = l.get(i);
      Facts.Fact f = a.facts.get(b);
      names[i] = group == 1 ? f.series : group == 2 ? f.publisher : group == 3 ? f.year : b.where == null ? "" : b.where.substring(b.where.lastIndexOf(" / ") < 0 ? 0 : b.where.lastIndexOf(" / ") + 3);
    }
    Map<String, Long> rank = rank(Arrays.asList(names));
    TreeMap<Long, Bunch> by = new TreeMap<>();
    for (int i = 0; i < names.length; i++) {
      Long at = rank.get(names[i]);
      Bunch s = by.get(at);
      if (s == null) by.put(at, s = new Bunch(names[i]));
      s.books.add(l.get(i));
    }
    return new ArrayList<>(by.values());
  }

  private static void read(Book b, Places.Place at, Found f) {
    if (at.started()) f.now.add(b);
    else if (at.done && at.time > 0) f.done.add(b);
  }

  private void read(Ask q, Found f) {
    for (Book b : q.stock.all) read(b, a.places.get(b.id), f);
    next(q.stock, f);
  }

  /** The last ones first, and what comes after each of the last ones read. */
  private void next(Library.Stock stock, Found f) {
    order(f.now, 1);
    order(f.done, 1);
    LinkedHashMap<String, Book> out = new LinkedHashMap<>();
    for (Book b : f.done.subList(0, Math.min(8, f.done.size()))) {
      Book n = a.next(b, stock);
      if (n != null && !a.active(n) && !a.has(n, "done")) out.put(n.id, n);
    }
    f.next = new ArrayList<>(out.values());
  }

  private void collections(Ask q, Found f) {
    for (Book b : q.stock.all) {
      Places.Place at = a.places.get(b.id);
      if (at.fav) f.favorites++;
      if (at.later) f.later++;
    }
    for (String name : a.groups()) {
      Stack.Pile p = new Stack.Pile();
      p.name = name;
      p.what = name;
      List<String> ids = a.members(name);
      for (String id : ids) add(p, q.stock.get(id));
      p.note = many(ids.size());
      f.mine.add(p);
    }
    if (q.orders != null)
      for (Orders.Order o : q.orders) {
        Stack.Pile p = new Stack.Pile();
        p.name = o.name;
        p.what = o;
        int all = 0;
        for (Orders.Part x : o.parts) {
          if (x.missing.isEmpty()) all++;
          add(p, q.stock.find(x));
        }
        p.note = many(all) + (o.ordered ? T.s(" in the order") : "");
        f.theirs.add(p);
      }
  }

  private void collection(Orders.Order order, String own, Library.Stock stock, Found f) {
    int place = 0;
    if (order != null)
      for (Orders.Part x : order.parts) {
        Book b = stock.find(x);
        place++;
        if (b == null) {
          if (++f.missing <= 6) f.gone.append(f.gone.length() == 0 ? "" : ", ").append(x.missing.isEmpty() ? plain(x.name) : x.missing);
          continue;
        }
        if (f.tips.containsKey(b.id)) continue;
        f.tips.put(b.id, x);
        f.places.add(place);
        f.out.add(b);
      }
    else
      for (String id : a.members(own)) {
        Book b = stock.get(id);
        place++;
        if (b == null) f.missing++;
        else {
          f.places.add(place);
          f.out.add(b);
        }
      }
    // The tips made on this tablet, over the ones of the iPad.
    JSONObject made = Tomes.tips(a, set(order, own));
    for (Book b : f.out) {
      JSONObject x = made.optJSONObject(b.id);
      if (x == null) continue;
      Orders.Part p = new Orders.Part(), was = f.tips.get(b.id);
      if (was != null) {
        p.key = was.key;
        p.name = was.name;
        p.size = was.size;
      }
      p.told(x);
      p.exact = true;
      f.tips.put(b.id, p);
    }
  }

  /** Which collection it is, for the tips made here. */
  private static String set(Orders.Order order, String own) {
    return order != null ? "ipad:" + order.id : own.isEmpty() ? "" : "own:" + own;
  }

  // ---- The detailed tip of a big volume ------------------------------------------------------------------------

  private static final java.util.regex.Pattern BIG = java.util.regex.Pattern.compile("(?:^|[^a-z0-9])(?:omnibus|tpb|trade[\\s_-]*paperback|hc|hardcover|capa[\\s_-]*dura|deluxe|absolute|encadernad[oa]s?|colecao[\\s_-]*historica|biblioteca[\\s_-]*historica|compendium|compendio|epic[\\s_-]*collection|masterworks|essential|showcase[\\s_-]*presents|library[\\s_-]*edition|definitive|edicao[\\s_-]*definitiva|complete[\\s_-]*collection|colecao[\\s_-]*completa|integral|antologia|anthology)(?:$|[^a-z0-9])");

  /** Many issues in one file, as far as one can tell from outside. */
  private boolean big(Book b) {
    return a.places.get(b.id).total >= 60 || b.size() >= 120L * ArchiveIndex.MB || BIG.matcher(ArchiveIndex.norm(b.title)).find();
  }

  /** At the top of a collection, while a volume is being looked through: which one, and how far it is. */
  private LinearLayout volume;
  private final Runnable line = this::line;

  private void line() {
    if (volume != null) working(volume, Tomes.line());
  }

  private void working(LinearLayout in, String now) {
    if (in.getChildCount() > 0 && !now.isEmpty()) {
      ((TextView) in.getChildAt(0)).setText("✦ " + now);
      return;
    }
    in.removeAllViews();
    in.setVisibility(now.isEmpty() ? View.GONE : View.VISIBLE);
    if (now.isEmpty()) return;
    k.add(in, k.most(k.text("✦ " + now, 14, Ink.LIME), 4), 0, -2, 1);
    k.gap(in, 8);
    k.add(in, k.button(T.s("Stop"), Kit.SECOND, Tomes::stop), -2, 42);
  }

  private LinearLayout worker() {
    LinearLayout r = k.pad(k.row(), 15, 10, 8, 10);
    r.setBackground(Ink.box(k.density, 0xff22312c, 10, 0x66c5ef62));
    return r;
  }

  /** The sheet of a comic that shows its tip, and which comic. */
  private Kit.Sheet detail;
  private Book detailed;
  private final Tomes.Over over = this::over;

  /** A volume was looked through, or not. */
  private void over(String id, JSONObject made, String said) {
    k.toast(said);
    if (made == null) return;
    Orders.Part p = new Orders.Part();
    p.told(made);
    p.exact = true;
    if (a.reader != null) {
      if (!a.reader.book.id.equals(id)) return;
      a.reader.tip = p;
      a.reader.update();
      return;
    }
    if (tab == COLLECTIONS) again();
    if (detail == null || !detail.on() || !detailed.id.equals(id)) return;
    detail.close();
    details(detailed, p);
  }

  private void exact(Kit.Sheet s, Book b, Orders.Part tip) {
    final String set = tab == COLLECTIONS ? set(order, own) : "";
    if (set.isEmpty() || b.sample || !big(b) && (tip == null || tip.tip.isEmpty())) return;
    detail = s;
    detailed = b;
    a.work.execute(() -> Tomes.map(a, b.id)); // By the time that he asks, it is known if this one was already looked through.
    final LinearLayout here = k.put(s.body, k.col());
    final Runnable[] draw = {null};
    draw[0] = () -> {
      String now = Tomes.told(b.id);
      if (now != null && here.getChildCount() == 2 && here.getChildAt(1) instanceof LinearLayout) {
        working((LinearLayout) here.getChildAt(1), now);
        return;
      }
      here.removeAllViews();
      k.gap(here, 9);
      if (now == null) {
        TextView v = k.button(tip != null && tip.exact ? T.s("Make the detailed tip again") : T.s("Detailed tip, with the exact pages"), "assistant", Kit.SECOND, () -> {
          if (Tomes.going()) k.toast(T.s("Another volume is being read now. Wait for it to finish."));
          else before(s, b, tip, set);
        });
        v.setGravity(Gravity.CENTER_VERTICAL);
        k.put(here, v);
        return;
      }
      LinearLayout r = worker();
      working(r, now);
      k.put(here, r);
      if (s.on()) s.fit();
    };
    draw[0].run();
    Tomes.heard.add(draw[0]);
    s.onClose = () -> Tomes.heard.remove(draw[0]);
  }

  /** What it takes, before it begins. */
  private void before(Kit.Sheet from, Book b, Orders.Part tip, String set) {
    if (!Oracle.on(a)) {
      k.toast(T.s("This uses the AI key of the assistant. Save yours first."));
      return;
    }
    boolean again = Tomes.known(b.id), far = b.local == null && !Saver.has(a, b.remote.node);
    k.confirm(T.s("Detailed tip"), again ? T.s("This volume was already read. Now only the tip is written again, for this collection.") : T.s("The volume is read whole, page by page, only once{0}, and the assistant finds on which page each issue begins. Then the tip tells the exact pages to read.\n\nIt takes some minutes, more for a large omnibus, and you can go on using the tablet. It uses the credit of your AI key: from some cents to about half a dollar, in an omnibus of a thousand pages.", far ? T.s(" (it comes from MEGA: {0})", Links.size(b.size())) : "") + (far && !Net.free(a) ? T.s("\n\nThe tablet is not on Wi-Fi now: it would come through the mobile internet.") : ""), T.s("Begin"), () -> {
      Facts.Fact f = a.facts.get(b);
      StringBuilder what = new StringBuilder();
      for (String[] x : new String[][] {{"series ", f.series}, {"volume ", f.volume}, {"year ", f.year}, {"publisher ", f.publisher}}) if (!x[1].isEmpty()) what.append(what.length() == 0 ? "" : "; ").append(x[0]).append(x[1]);
      Tomes.begin(a, b, f.title.isEmpty() ? b.title : f.title, what.toString(), set, around(b, tip));
      if (from.on()) from.fit();
    });
  }

  /** The collection that is open, as the assistant reads it, with this volume marked. */
  private String around(Book b, Orders.Part tip) {
    StringBuilder s = new StringBuilder("Collection: ").append(order != null ? order.name : own).append("\nItems, in order:");
    Library.Stock stock = lib.stock();
    int n = 0;
    if (order != null)
      for (Orders.Part x : order.parts) {
        if (++n > 400) break;
        Book y = stock.find(x);
        boolean me = y != null && y.id.equals(b.id);
        s.append('\n').append(me ? "► " : "").append(n).append(". ").append(!x.missing.isEmpty() ? "(not in the library) " + x.missing : plain(x.name));
        if (y != null && a.places.get(y.id).total > 0) s.append(" — ").append(a.places.get(y.id).total).append(" pages");
        if (!x.tip.isEmpty()) s.append(" — present tip: ").append(x.tip);
      }
    else
      for (String id : a.members(own)) {
        if (++n > 400) break;
        Book y = stock.get(id);
        if (y == null) continue;
        s.append('\n').append(id.equals(b.id) ? "► " : "").append(n).append(". ").append(y.title);
        if (id.equals(b.id) && tip != null && !tip.tip.isEmpty()) s.append(" — present tip: ").append(tip.tip);
      }
    return s.toString();
  }

  /** On to the assistant, with something already said about what he is reading. */
  void talk(String question, String answer) {
    if (muse == null) muse = new Muse(a);
    muse.said(question, answer);
    go(ASSISTANT);
  }

  /** The key of the assistant came from the camera. */
  void key(Intent i) {
    if (muse == null) muse = new Muse(a);
    muse.scanned(i);
  }

  private String spot() {
    return tab + "|" + mode + "|" + path + "|" + query + "|" + own + "|" + (order == null ? "" : order.name);
  }

  private void keepSpot() {
    if (content == null || drawn.isEmpty()) return;
    if (list != null && list.getChildCount() > 0) spots.put(drawn, new int[] {list.getFirstVisiblePosition(), list.getChildAt(0).getTop()});
    else if (scroll != null) spots.put(drawn, new int[] {scroll.getScrollY(), 0});
  }

  /** Back one step. False: there is nowhere to go back to here. */
  boolean back() {
    if (picked != null) {
      picked = null;
      again();
      return true;
    }
    if (!query.isEmpty()) {
      keepSpot();
      clearSearch();
      fill();
      return true;
    }
    if (order != null || !own.isEmpty()) {
      keepSpot();
      order = null;
      own = "";
      fill();
      return true;
    }
    if (tab == LIBRARY && !path.isEmpty() && mode == FOLDERS) {
      up();
      return true;
    }
    if (tab != LIBRARY) {
      go(LIBRARY);
      return true;
    }
    return false;
  }

  private void up() {
    keepSpot();
    int i = path.lastIndexOf(" / ");
    path = i < 0 ? "" : path.substring(0, i);
    fill();
  }

  /** The same thing, drawn again where it was. */
  void again() {
    keepSpot();
    fill();
  }

  public void changed(boolean whole) {
    if (a.ended || a.reader != null || content == null) return;
    if (whole && tab != ASSISTANT && tab != SETTINGS) {
      if (search != null && search.hasFocus()) {
        int from = search.getSelectionStart();
        again();
        search.requestFocus();
        search.setSelection(Math.max(0, Math.min(search.length(), from)));
      } else again();
    } else {
      words();
      // While something is on its way it is left alone: it comes with this already in it.
      if (asked == shown && (saving == null) == !Saver.jobs(a).isEmpty() && tab == LIBRARY && list != null) again();
      Grid.refresh(list);
    }
  }

  /** The lines that change by themselves: MEGA being asked, copies being saved. */
  private void words() {
    if (state != null) {
      StringBuilder s = new StringBuilder();
      for (Library.Root r : lib.used())
        if (!r.state.isEmpty() && !(Account.over && r.mine())) s.append(s.length() == 0 ? "" : "\n").append(lib.used().size() > 1 && r.mega() ? r.name + ": " : "").append(r.state);
      if (!lib.loaded) s.append(T.s("Opening the library…"));
      if (Account.over) s.append(s.length() == 0 ? "" : "\n").append(T.s("MEGA ended this tablet's sign-in. Tap here to sign in again."));
      state.setText(s);
      state.setTextColor(Account.over ? Ink.WARM : Ink.DIM);
      state.setVisibility(s.length() == 0 ? View.GONE : View.VISIBLE);
      if (Account.over) k.act(state, a.links.mine::enter);
      else {
        state.setOnClickListener(null);
        state.setClickable(false);
        state.setFocusable(false);
      }
    }
    if (saving == null) return;
    List<Saver.Job> all = Saver.jobs(a);
    int left = 0;
    Saver.Job now = null;
    for (Saver.Job j : all)
      if (!j.failed) {
        left++;
        if (now == null) now = j;
      }
    saving.setText(
        all.isEmpty()
            ? T.s("Everything saved on the tablet.")
            : now == null
                ? T.s("{0} Tap to see.", all.size() + (all.size() == 1 ? T.s(" comic was not saved.") : T.s(" comics were not saved.")))
                : (left == 1 ? T.s("Saving 1 comic") : T.s("Saving {0} comics", left)) + "   ·   " + (now.why.isEmpty() ? now.percent() + "%" : now.why) + "\n" + now.file.name);
  }

  // ---- Heads ----------------------------------------------------------------------------------

  private LinearLayout head(String title, String about, View beside) {
    LinearLayout h = k.col();
    if (k.land()) about = null;
    k.gap(h, k.land() ? 12 : 18);
    if (!k.land()) {
      k.put(h, k.eyebrow(T.s("Your comics universe")));
      k.gap(h, 9);
    }
    LinearLayout r = k.row();
    k.add(r, k.most(k.title(title, narrow() ? 27 : 32), 2), 0, -2, 1);
    if (beside != null) {
      k.gap(r, 12);
      k.add(r, beside, -2, -2);
    }
    k.put(h, r);
    if (about != null) {
      k.gap(h, 8);
      k.put(h, k.text(about, 14.5f, Ink.MUTED));
    }
    k.gap(h, k.land() ? 10 : 16);
    return h;
  }

  private View along(LinearLayout in) {
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(in);
    return h;
  }

  private void body(Grid g, View head) {
    list = g.view(head);
    LinearLayout holder = k.pad(k.col(), edge(), 0);
    k.add(holder, list, -1, 0, 1);
    content.addView(holder, new FrameLayout.LayoutParams(-1, -1));
  }

  private int room() {
    return k.width() - 2 * edge();
  }

  private LinearLayout page() {
    scroll = new ScrollView(a);
    LinearLayout in = k.pad(k.col(), edge(), 0, edge(), 26);
    scroll.addView(in);
    content.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
    return in;
  }

  static String many(int n) {
    return n + (n == 1 ? T.s(" comic") : T.s(" comics"));
  }

  // ---- Library ---------------------------------------------------------------------------------

  /** The folder at the top, when everything comes from a single place. */
  private String base() {
    List<Library.Root> u = lib.used();
    return !path.isEmpty() ? path : u.size() == 1 ? u.get(0).name : "";
  }

  private void library(Ask q, Found f) {
    final boolean finding = q.finding, folders = q.folders, asked = q.narrowed, shop = q.shop;
    final List<Book> in = f.in, out = f.out;
    final int all = q.stock.all.size();
    Book last = f.last;
    LinearLayout h, beside = k.row();
    if (folders && all > 0) k.add(beside, views(), -2, -2);
    if (!in.isEmpty() && !shop) {
      if (beside.getChildCount() > 0) k.gap(beside, 9);
      k.add(beside, small(picked != null ? T.s("Done") : T.s("Select"), () -> {
        picked = picked != null ? null : new HashSet<String>();
        again();
      }), -2, -2);
    }
    if (finding) h = head(T.s("Search~2"), T.s("“{0}” across the whole library.", query), null);
    else h = head(T.s("Library"), mode == FOLDERS ? T.s("Your folders, the way you organized them in MEGA.") : T.s("Every story, exactly where you left off."), beside);
    if (!finding) {
      String[] names = {T.s("Folders"), T.s("All stories   {0}", all), T.s("Favorites   {0}", f.favorites), T.s("Read later   {0}", f.later), T.s("On the tablet   {0}", f.here)};
      k.put(h, along(k.tabs(names, new String[] {"folder", null, "heart", "reading", "tablet"}, mode, n -> {
        keepSpot();
        mode(n);
        picked = null;
        fill();
      })));
      k.gap(h, 12);
    }
    state = k.pad(k.put(h, k.text("", 13, Ink.DIM)), 0, 6);
    if (!Saver.jobs(a).isEmpty()) {
      k.gap(h, 4);
      LinearLayout card = k.pad(k.row(), 15, 12);
      card.setBackground(Ink.touch(k.density, Ink.SURFACE, 12, Ink.LINE));
      saving = k.text("", 14, Ink.TEXT);
      k.add(card, saving, 0, -2, 1);
      k.act(card, () -> a.links.jobs());
      k.put(h, card);
      k.gap(h, 12);
    }
    if (folders && path.isEmpty() && !asked) {
      if (lib.loaded && lib.empty()) welcome(h);
      if (last == null && all == 1) last = q.stock.all.get(0);
      if (last != null) {
        hero(h, last, a.active(last) ? T.s("Keep reading") : T.s("Start here"), null);
        k.gap(h, 18);
      }
    }
    if (folders && !path.isEmpty()) {
      k.put(h, crumbs());
      k.gap(h, 8);
    }
    if (shop) {
      shop(h, f);
      return;
    }
    if (!in.isEmpty()) filters(h, f);
    Grid g = new Grid(a, room(), this);
    g.picked = picked;
    for (Stack.Pile p : f.piles) p.note = many(p.count) + (p.done == p.count ? T.s("   ·   all read") : "");
    if (!f.piles.isEmpty() && !asked) {
      if (path.isEmpty() || !out.isEmpty()) g.words(path.isEmpty() ? T.s("Folders") : T.s("In this folder"), f.piles.size() + (f.piles.size() == 1 ? T.s(" folder") : T.s(" folders")));
      g.piles(f.piles);
    }
    if (!out.isEmpty() || !in.isEmpty() || finding) {
      if (f.sets != null) for (Bunch s : f.sets) g.words(s.name.isEmpty() ? T.s("Not given") : s.name, many(s.books.size())).books(s.books);
      else {
        if (!out.isEmpty()) g.words(many(out.size()), finding ? null : from());
        g.books(out);
      }
    }
    if (out.isEmpty() && (!in.isEmpty() || finding || !folders)) nothing(h, finding, asked);
    body(g, h);
  }

  /** Grid or shelves. */
  private View views() {
    LinearLayout r = k.pad(k.row(), 3, 3);
    r.setBackground(Ink.box(k.density, Ink.DEEP, 10, 0xff303d50));
    String[] icons = {"grid", "rack"}, names = {T.s("View as a grid"), T.s("View as a shelf")};
    for (int i = 0; i < 2; i++) {
      boolean mine = i == 1, on = racks == mine;
      ImageView v = new ImageView(a);
      v.setScaleType(ImageView.ScaleType.CENTER);
      v.setImageDrawable(k.glyph(icons[i], 19, on ? Ink.LIME : Ink.MUTED));
      v.setBackground(Ink.touch(k.density, on ? 0xff2a3a2e : 0x00101010, 8, on ? 0x66c5ef62 : 0));
      v.setContentDescription(names[i]);
      k.act(v, () -> {
        if (racks == mine) return;
        racks = mine;
        a.p.edit().putBoolean("estante", mine).apply();
        fill();
      });
      k.add(r, v, 42, 34);
    }
    return r;
  }

  /** The library as the shelves of a comic shop. */
  private void shop(LinearLayout h, Found f) {
    Grid g = new Grid(a, room(), this);
    if (f.now.size() > 1) g.rack(T.s("Keep reading"), many(f.now.size() - 1), T.s("See all"), f.now.subList(1, f.now.size()), () -> go(READING));
    if (!f.next.isEmpty()) g.rack(T.s("Next read"), null, null, f.next, null);
    if (!f.out.isEmpty())
      g.rack(T.s("In this folder"), many(f.out.size()), T.s("See all"), f.out, () -> {
        keepSpot();
        racks = false;
        a.p.edit().putBoolean("estante", false).apply();
        fill();
      });
    for (Stack.Pile p : f.piles)
      g.rack(p.name, many(p.count) + (p.done == p.count ? T.s("   ·   all read~2") : p.done > 0 ? "   ·   " + p.done + (p.done == 1 ? T.s(" read") : T.s(" read~2")) : ""), T.s("Open folder"), p.front, () -> open(p));
    body(g, h);
  }

  private void nothing(LinearLayout h, boolean finding, boolean asked) {
    k.gap(h, 6);
    LinearLayout box = k.card();
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    k.pad(box, 24, 26);
    TextView t = k.strong(finding || asked ? T.s("No stories found") : mode == FAVORITES ? T.s("No favorites yet") : mode == LATER ? T.s("Nothing saved for later") : T.s("No comics saved here"), 16, Ink.TEXT);
    t.setGravity(Gravity.CENTER);
    k.put(box, t);
    k.gap(box, 7);
    TextView v = k.text(finding ? T.s("Try another word.") : asked ? T.s("Try changing the filters.") : mode == HERE ? T.s("Tap the three dots on a comic and then Save on the tablet to read without internet.") : T.s("Tap the three dots on a comic to mark it."), 14, Ink.MUTED);
    v.setGravity(Gravity.CENTER);
    k.put(box, v);
    if (asked) {
      k.gap(box, 14);
      k.add(box, k.button(T.s("Clear filters"), Kit.SECOND, this::plain), -2, -2);
    }
    k.put(h, box);
    k.gap(h, 14);
  }

  private void plain() {
    status = 0;
    publisher = series = character = "";
    again();
  }

  private TextView small(String s, Runnable r) {
    TextView v = k.button(s, Kit.SECOND, r);
    v.setMinHeight(k.dp(40));
    v.setTextSize(13.5f);
    k.pad(v, 14, 6);
    return v;
  }

  /** Until there is anything to read. */
  private void welcome(LinearLayout h) {
    LinearLayout c = k.card();
    k.put(c, k.title(T.s("A whole universe.\nAlways within reach."), 24));
    k.gap(c, 9);
    k.put(c, k.text(T.s("Sign in to your MEGA and choose a folder, or bring a folder from the card. Your page will be waiting when you come back."), 14.5f, Ink.MUTED));
    k.gap(c, 16);
    LinearLayout r = narrow() ? k.col() : k.row();
    k.add(r, k.button(T.s("Open from MEGA"), "cloud", Kit.MAIN, () -> a.links.add()), -2, 48);
    k.gap(r, 10);
    k.add(r, k.button(T.s("Folder on the card"), "card", Kit.SECOND, () -> a.links.browse()), -2, 48);
    k.put(c, r);
    k.put(h, c);
    k.gap(h, 16);
  }

  /** The comic to go back to, large. */
  private void hero(LinearLayout h, Book b, String label, Orders.Part tip) {
    LinearLayout c = k.pad(k.row(), 15, 15);
    c.setBackground(Ink.touch(k.density, Ink.SURFACE, 14, Ink.LINE));
    int w = narrow() ? 84 : 104;
    Tile t = new Tile(a, true);
    t.setClickable(false);
    t.setFocusable(false);
    t.show(b, "");
    k.add(c, t, w, w * 3 / 2);
    k.gap(c, 18);
    LinearLayout copy = k.col();
    TextView l = k.strong(label.toUpperCase(T.locale), 11.5f, Ink.ONLIME);
    k.pad(l, 9, 6);
    l.setBackground(Ink.box(k.density, Ink.LIME, 5, 0));
    k.add(copy, l, -2, -2);
    k.gap(copy, 11);
    k.put(copy, k.most(k.title(b.title, narrow() ? 18 : 22), 2));
    k.gap(copy, 9);
    Places.Place at = a.places.get(b.id);
    if (at.started()) {
      ProgressBar p = new ProgressBar(a, null, android.R.attr.progressBarStyleHorizontal);
      p.setProgressDrawable(track());
      p.setMax(1000);
      p.setProgress(Math.max(12, (int) (1000 * at.part())));
      k.add(copy, p, -1, 4);
      k.gap(copy, 9);
    }
    k.put(copy, k.text(at.started() ? T.s("Page {0}{1}", at.page + 1, at.total > 0 ? T.s(" of {0}", at.total) : "") : tip != null && tip.page > 0 ? T.s("Read from page {0}{1}", tip.page, tip.end > tip.page ? T.s(" to {0}", tip.end) : "") : Links.size(b.size()), 14, Ink.MUTED));
    k.gap(copy, 12);
    LinearLayout r = k.row();
    k.add(r, k.button(at.started() ? T.s("Continue") : T.s("Read"), Kit.MAIN, () -> open(b)), -2, 44);
    k.gap(r, 9);
    k.add(r, k.button(T.s("Details"), Kit.SECOND, () -> details(b, tip)), -2, 44);
    k.put(copy, r);
    k.add(c, copy, 0, -2, 1);
    k.act(c, () -> open(b));
    k.hold(c, () -> details(b, tip));
    k.put(h, c);
  }

  private android.graphics.drawable.Drawable track() {
    android.graphics.drawable.LayerDrawable d =
        new android.graphics.drawable.LayerDrawable(
            new android.graphics.drawable.Drawable[] {
              Ink.box(k.density, 0xff354152, 2, 0),
              new android.graphics.drawable.ClipDrawable(Ink.box(k.density, Ink.LIME, 2, 0), Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL)
            });
    d.setId(0, android.R.id.background);
    d.setId(1, android.R.id.progress);
    return d;
  }

  /** Library / Marvel / X-Men */
  private View crumbs() {
    LinearLayout r = k.row();
    crumb(r, T.s("Library"), "", false);
    String[] parts = path.split(" / ");
    StringBuilder to = new StringBuilder();
    for (int i = 0; i < parts.length; i++) {
      to.append(i == 0 ? "" : " / ").append(parts[i]);
      k.add(r, k.text("/", 14, Ink.DIM), -2, -2);
      crumb(r, parts[i], to.toString(), i == parts.length - 1);
    }
    LinearLayout all = k.row();
    HorizontalScrollView h = (HorizontalScrollView) along(r);
    k.add(all, h, 0, -2, 1);
    h.post(() -> h.fullScroll(View.FOCUS_RIGHT));
    k.gap(all, 6);
    String here = path;
    k.add(all, k.icon("more", T.s("Folder options"), 22, Ink.MUTED, 0, () -> folder(here)), 46, 46);
    return all;
  }

  private void crumb(LinearLayout r, String name, String to, boolean last) {
    TextView t = last ? k.strong(name, 14.5f, Ink.TEXT) : k.text(name, 14.5f, Ink.LIME);
    k.pad(t, r.getChildCount() == 0 ? 0 : 9, 12, 9, 12);
    if (!last)
      k.act(
          t,
          () -> {
            keepSpot();
            path = to;
            fill();
          });
    k.add(r, t, -2, -2);
  }

  private void filters(LinearLayout h, Found f) {
    LinearLayout r = k.row();
    String[] names = {T.s("All stories"), T.s("Unread"), T.s("In progress"), T.s("Read~2")};
    for (int i = 0; i < 4; i++) {
      int n = i;
      if (i > 0) k.gap(r, 8);
      k.add(r, k.chip(names[i], status == i, () -> {
        status = n;
        again();
      }), -2, -2);
    }
    k.put(h, along(r));
    k.gap(h, 9);
    LinearLayout s = k.row();
    if (f.houses.size() > 1 || !publisher.isEmpty()) pick(s, T.s("Publisher"), T.s("All publishers"), f.houses, publisher, v -> publisher = v);
    if (f.lines.size() > 1 || !series.isEmpty()) pick(s, T.s("Series"), T.s("All series"), f.lines, series, v -> series = v);
    if (!f.people.isEmpty() || !character.isEmpty()) pick(s, T.s("Character"), T.s("All characters"), f.people, character, v -> character = v);
    k.add(s, k.select(SORTS[sort], () -> k.choose(T.s("Sort by"), Arrays.asList(SORTS), sort, n -> {
      sort = n;
      a.p.edit().putInt("ordem", n).apply();
      again();
    })), -2, -2);
    k.gap(s, 8);
    k.add(s, k.select(GROUPS[group], () -> k.choose(T.s("Group"), Arrays.asList(GROUPS), group, n -> {
      group = n;
      a.p.edit().putInt("grupo", n).apply();
      again();
    })), -2, -2);
    k.put(h, along(s));
    k.gap(h, 6);
  }

  private void pick(LinearLayout r, String title, String none, List<String> all, String now, Kit.Said said) {
    List<String> names = new ArrayList<>(all);
    names.add(0, none);
    k.add(r, k.select(now.isEmpty() ? none : now, () -> k.choose(title, names, now.isEmpty() ? 0 : names.indexOf(now), n -> {
      said.it(n == 0 ? "" : names.get(n));
      again();
    })), -2, -2);
    k.gap(r, 8);
  }

  private String from() {
    boolean mega = !lib.roots.isEmpty(), here = !lib.tablet.books.isEmpty();
    return mega && here ? T.s("MEGA · TABLET") : mega ? "MEGA" : T.s("TABLET");
  }

  // ---- What the covers do -------------------------------------------------------------------------

  public void open(Book b) {
    if (picked != null) {
      if (!picked.remove(b.id)) picked.add(b.id);
      bar();
      Grid.refresh(list);
      return;
    }
    keepSpot();
    keyboard(false);
    a.start(b);
  }

  public void more(Book b) {
    if (picked != null) {
      open(b);
      return;
    }
    keepSpot();
    details(b, tip(b));
  }

  public void open(Stack.Pile p) {
    if (picked != null) return;
    keepSpot();
    keyboard(false);
    if (p.what instanceof Orders.Order) order = (Orders.Order) p.what;
    else if (p.what instanceof String) own = (String) p.what;
    else path = p.path;
    fill();
  }

  public void more(Stack.Pile p) {
    if (p.what instanceof String) manage((String) p.what);
    else if (p.what == null) folder(p.path);
    else open(p);
  }

  public String note(Book b) {
    Orders.Part t = tip(b);
    if (t != null && t.page > 0) return T.s("Read from p. {0}{1}", t.page, t.end > t.page ? T.s(" to {0}", t.end) : "");
    Facts.Fact f = a.facts.get(b);
    return (f.issue.isEmpty() ? "" : "#" + f.issue + "   ·   ") + (b.sample ? T.s("Sample") : Links.size(b.size()));
  }

  // ---- Choosing several -------------------------------------------------------------------------------

  private void picking() {
    int n = picked.size();
    LinearLayout r = k.pad(k.row(), 10, 8);
    k.add(r, k.icon("close", T.s("Leave the selection"), () -> {
      picked = null;
      again();
    }), 46, 48);
    k.gap(r, 4);
    k.add(r, k.one(k.strong(n == 0 ? T.s("Tap the covers") : n + (n == 1 ? T.s(" selected~3") : T.s(" selected~4")), 14.5f, Ink.TEXT)), 0, -2, 1);
    String[][] does = {{"check", T.s("Mark as read")}, {"heart", T.s("Favorite")}, {"collections", T.s("Add to a collection")}, {"tablet", T.s("Save on the tablet")}};
    for (int i = 0; i < does.length; i++) {
      int what = i;
      ImageView v = k.icon(does[i][0], does[i][1], 23, n == 0 ? Ink.DIM : Ink.LIME, 0, () -> all(what));
      v.setEnabled(n > 0);
      k.hold(v, () -> k.toast(does[what][1]));
      k.add(r, v, 52, 48);
    }
    k.add(nav, r, 0, 66, 1);
  }

  private List<Book> chosen() {
    List<Book> l = new ArrayList<>();
    for (Book b : lib.all()) if (picked.contains(b.id)) l.add(b);
    return l;
  }

  private void all(int what) {
    List<Book> l = chosen();
    if (l.isEmpty()) return;
    if (what == 2) {
      into(l);
      return;
    }
    if (what == 3) a.links.save(l);
    else a.mark(l, what == 0 ? "done" : "fav", true);
    if (what < 2) k.toast(l.size() + (what == 0 ? (l.size() == 1 ? T.s(" marked as read") : T.s(" marked as read~2")) : (l.size() == 1 ? T.s(" more favorite") : T.s(" more favorites"))));
    picked = null;
    again();
  }

  // ---- A whole folder ------------------------------------------------------------------------------------

  private void folder(String where) {
    List<Book> l = new ArrayList<>();
    String deep = where + " / ";
    for (Book b : lib.all()) if (b.where != null && (b.where.equals(where) || b.where.startsWith(deep))) l.add(b);
    String name = where.substring(where.lastIndexOf(" / ") < 0 ? 0 : where.lastIndexOf(" / ") + 3);
    Kit.Sheet s = k.sheet(name);
    s.say(many(l.size()));
    if (!path.equals(where)) s.go(T.s("Open the folder"), "folder", Kit.MAIN, () -> {
      keepSpot();
      path = where;
      fill();
    });
    Book next = null;
    for (Book b : l) if (!a.has(b, "done") && (next == null || a.active(b) && !a.active(next))) next = b;
    if (next != null) {
      Book go = next;
      s.go((a.active(go) ? T.s("Continue ") : T.s("Read ")) + go.title, "play", Kit.SECOND, () -> a.start(go));
    }
    boolean away = false;
    for (Book b : l) away |= b.remote != null;
    if (away) s.go(T.s("Save the whole folder on the tablet"), "tablet", Kit.SECOND, () -> a.links.save(l));
    s.go(T.s("Add everything to a collection"), "collections", Kit.SECOND, () -> into(l));
    s.go(T.s("Mark all as read"), "check", Kit.SECOND, () ->
        k.confirm(name, T.s("Mark {0} as read?", many(l.size())), os.cloudpanels.cloude.T.s("Mark"), () -> {
          a.mark(l, "done", true);
          again();
        }));
    s.go(T.s("Mark all as unread"), null, Kit.SECOND, () ->
        k.confirm(name, T.s("The page where you stopped in each one will be forgotten."), os.cloudpanels.cloude.T.s("Mark"), () -> {
          a.mark(l, "done", false);
          again();
        }));
    for (Library.Root r : lib.roots) if (r.name.equals(where)) s.go(T.s("MEGA folder options"), "cloud", Kit.SECOND, () -> a.links.folders());
    s.show();
  }

  // ---- One comic ----------------------------------------------------------------------------------------------

  void details(Book b, Orders.Part tip) {
    Kit.Sheet s = k.sheet(null).wide(560);
    Places.Place at = a.places.get(b.id);
    Facts.Fact f = a.facts.get(b);
    LinearLayout top = k.row();
    top.setGravity(Gravity.TOP);
    int w = narrow() ? 92 : 124;
    Tile t = new Tile(a, true);
    t.setClickable(false);
    t.show(b, "");
    k.add(top, t, w, w * 3 / 2);
    k.gap(top, 18);
    LinearLayout copy = k.col();
    k.put(copy, k.most(k.title(f.title, 21), 4));
    k.gap(copy, 8);
    StringBuilder what = new StringBuilder();
    for (String x : new String[] {f.publisher, f.series.equals(f.title) ? "" : f.series, f.volume.isEmpty() ? "" : T.s("Volume {0}", f.volume), f.issue.isEmpty() ? "" : T.s("Issue {0}", f.issue), f.year}) if (!x.isEmpty()) what.append(what.length() == 0 ? "" : "   ·   ").append(x);
    if (what.length() > 0) {
      k.put(copy, k.text(what, 13.5f, Ink.MUTED));
      k.gap(copy, 5);
    }
    if (!f.characters.isEmpty()) {
      k.put(copy, k.text(TextUtils.join(", ", f.characters), 13.5f, Ink.MUTED));
      k.gap(copy, 5);
    }
    k.put(copy, k.text(b.ext.toUpperCase(Locale.US) + "   ·   " + Links.size(b.size()) + "   ·   " + a.pageText(b), 13.5f, Ink.MUTED));
    if (b.where != null) {
      k.gap(copy, 5);
      k.put(copy, k.most(k.text(b.where, 12.5f, Ink.DIM), 2));
    }
    k.add(top, copy, 0, -2, 1);
    k.add(top, k.icon("close", T.s("Close"), 20, Ink.MUTED, 0, s::close), 44, 44);
    k.put(s.body, top);
    if (tip != null && !tip.tip.isEmpty()) {
      k.gap(s.body, 8);
      s.say(T.s("What to read: {0}", tip.tip));
    }
    k.gap(s.body, 8);
    s.go(at.started() ? T.s("Continue on page {0}", at.page + 1) : at.done ? T.s("Read again") : T.s("Read now"), "play", Kit.MAIN, () -> open(b));
    if (tip != null && tip.page > 0) s.go(T.s("Open {0}at page {1}", tip.chapter.isEmpty() ? "" : T.s("at {0}, ", tip.chapter), tip.page), "reading", Kit.SECOND, () -> a.start(b, tip.page - 1));
    if (at.started() && at.page > 0) s.go(T.s("Read from the start"), null, Kit.SECOND, () -> a.start(b, 0));
    exact(s, b, tip);
    k.gap(s.body, 12);
    LinearLayout marks = k.row();
    mark(s, marks, b, "fav", "heart", T.s("Favorite~2"));
    k.gap(marks, 9);
    mark(s, marks, b, "later", "reading", T.s("Read later"));
    k.gap(marks, 9);
    mark(s, marks, b, "done", "check", T.s("Read~3"));
    k.put(s.body, marks);
    k.gap(s.body, 3);
    String node = b.remote == null ? null : b.remote.node;
    if (b.node() != null && Saver.auto(a, b.node()))
      s.go(T.s("Keep on the tablet"), "tablet", Kit.SECOND, () -> {
        Saver.keep(a, b.node());
        k.toast(T.s("It stays on the tablet until you delete it"));
      });
    if (b.node != null || node != null && Saver.has(a, node))
      s.go(T.s("Delete the copy on the tablet"), "trash", Kit.SECOND, () ->
          k.confirm(b.title, T.s("It deletes only the copy on this tablet. The comic stays in MEGA, and the page where you stopped is still remembered."), T.s("Delete"), Kit.DANGER, () -> {
            Saver.remove(a, b.node());
            lib.scan();
            Grid.refresh(list);
            k.toast(T.s("Copy deleted"));
          }));
    else if (node != null && Saver.percent(node) >= 0)
      s.go(T.s("Stop saving"), "close", Kit.SECOND, () -> {
        Saver.cancel(a, node);
        again();
      });
    else if (node != null) s.go(T.s("Save on the tablet to read without internet"), "tablet", Kit.SECOND, () -> a.links.save(Collections.singletonList(b)));
    else if (b.local != null && !b.sample && a.own().equals(b.local.getParentFile()))
      s.go(T.s("Delete the imported copy"), "trash", Kit.SECOND, () ->
          k.confirm(b.title, T.s("It deletes only the copy inside the app. The original file stays where it is."), T.s("Delete"), Kit.DANGER, () -> {
            if (b.local.delete()) {
              a.shelves.done(b.id);
              lib.scan();
            } else k.toast(T.s("Could not delete it now."));
          }));
    s.go(T.s("Add to a collection"), "collections", Kit.SECOND, () -> into(Collections.singletonList(b)));
    s.go(T.s("Edit details"), "edit", Kit.SECOND, () -> edit(b));
    related(s, b, f);
    s.show();
  }

  private void mark(Kit.Sheet s, LinearLayout r, Book b, String key, String icon, String name) {
    boolean on = a.has(b, key);
    TextView v = k.button(name, icon, Kit.SECOND, () -> {
      a.mark(b, key, !on);
      s.close();
      if (list != null) Grid.refresh(list);
      again();
      k.toast(on ? T.s("{0}: removed", name) : key.equals("done") ? T.s("Marked as read") : key.equals("fav") ? T.s("In your favorites") : T.s("Saved for later"));
    });
    v.setTextSize(13.5f);
    v.setSingleLine();
    k.pad(v, 11, 8);
    if (on) {
      v.setTextColor(Ink.LIME);
      v.setCompoundDrawables(k.glyph(icon, 18, Ink.LIME), null, null, null);
      v.setBackground(Ink.touch(k.density, 0xff22312c, 10, 0x66c5ef62));
    }
    k.add(r, v, 0, -2, 1);
  }

  /** Others of the same series, the next ones first. Looked for while what is known already shows. */
  private void related(Kit.Sheet s, Book b, Facts.Fact f) {
    if (f.series.isEmpty()) return;
    final LinearLayout here = k.put(s.body, k.col());
    final Library.Stock stock = lib.stock();
    helper.execute(
        () -> {
          Library.polite();
          List<Book> before = new ArrayList<>(), after = new ArrayList<>();
          int at = stock.place(b.id);
          for (int i = 0; i < stock.all.size(); i++) if (i != at && a.facts.get(stock.all.get(i)).series.equalsIgnoreCase(f.series)) (i > at ? after : before).add(stock.all.get(i));
          after.addAll(before);
          if (after.isEmpty()) return;
          a.main(() -> {
            if (!s.on()) return;
            k.gap(here, 18);
            k.put(here, k.strong(T.s("From the same series"), 15, Ink.TEXT));
            k.gap(here, 10);
            LinearLayout r = k.row();
            for (Book x : after.subList(0, Math.min(10, after.size()))) {
              Tile t = new Tile(a, false);
              t.show(x, note(x));
              k.act(t, () -> {
                s.close();
                details(x, null);
              });
              k.add(r, t, 104, -2);
              k.gap(r, 12);
            }
            k.put(here, along(r));
            s.fit();
          });
        });
  }

  private void edit(Book b) {
    Facts.Fact f = a.facts.get(b);
    Kit.Sheet s = k.sheet(T.s("Edit details"));
    s.say(T.s("Organize it your way. These changes stay on this tablet; the file does not change."));
    String[] names = {T.s("Title"), T.s("Series"), T.s("Volume"), T.s("Issue"), T.s("Publisher"), T.s("Year"), T.s("Characters, separated by commas"), T.s("Tags, separated by commas")};
    String[] now = {f.title, f.series, f.volume, f.issue, f.publisher, f.year, TextUtils.join(", ", f.characters), TextUtils.join(", ", f.tags)};
    EditText[] in = new EditText[names.length];
    for (int i = 0; i < names.length; i++) {
      k.gap(s.body, 8);
      k.put(s.body, k.text(names[i], 12.5f, Ink.MUTED));
      k.gap(s.body, 5);
      in[i] = k.put(s.body, k.field("", now[i]));
      in[i].setSingleLine();
    }
    k.gap(s.body, 6);
    s.go(T.s("Save changes"), null, Kit.MAIN, () -> {
      Map<String, String> m = new HashMap<>();
      for (int i = 0; i < in.length; i++) if (!in[i].getText().toString().trim().equals(now[i]) || f.mine) m.put(Facts.KEYS[i], in[i].getText().toString());
      if (!m.isEmpty()) a.facts.write(b, m);
      again();
      k.toast(T.s("Changes saved"));
    });
    if (f.mine) s.go(T.s("Go back to what the file name says"), null, Kit.SECOND, () -> {
      a.facts.write(b, new HashMap<String, String>());
      again();
    });
    s.show();
  }

  // ---- Reading now ------------------------------------------------------------------------------------------------

  private void reading(Found f) {
    final List<Book> now = f.now, done = f.done;
    LinearLayout h = head(T.s("Keep reading"), T.s("Pick up where you left off."), null);
    if (now.isEmpty() && done.isEmpty()) {
      LinearLayout c = k.card();
      k.put(c, k.strong(T.s("A good story is waiting"), 17, Ink.TEXT));
      k.gap(c, 6);
      k.put(c, k.text(T.s("Start a comic and it will show up here with your page saved."), 14.5f, Ink.MUTED));
      k.gap(c, 14);
      k.add(c, k.button(T.s("Open the library"), "library", Kit.MAIN, () -> go(LIBRARY)), -2, 46);
      k.put(h, c);
    }
    if (!now.isEmpty()) {
      hero(h, now.get(0), T.s("Keep reading"), null);
      k.gap(h, 16);
    }
    Grid g = new Grid(a, room(), this);
    if (now.size() > 1) g.words(T.s("In progress"), many(now.size() - 1)).books(now.subList(1, now.size()));
    if (!f.next.isEmpty()) g.words(T.s("Next reads"), T.s("IN THE ORDER OF YOUR SERIES")).books(f.next);
    if (!done.isEmpty()) g.words(T.s("Read recently"), null).books(done.subList(0, Math.min(12, done.size())));
    body(g, h);
  }

  // ---- Collections --------------------------------------------------------------------------------------------------

  private void collections(Found f) {
    if (orders == null) {
      orders = new ArrayList<>();
      a.work.execute(() -> {
        List<Orders.Order> all = Orders.all(a);
        a.main(() -> {
          orders = all;
          if (tab == COLLECTIONS && a.reader == null) again();
        });
      });
    }
    LinearLayout h = head(T.s("Collections"), T.s("Make your own reading orders, sagas and favorites."), k.button(T.s("+  New collection"), Kit.MAIN, () -> fresh(null)));
    LinearLayout two = k.row();
    k.add(two, smart("heart", T.s("Favorites"), f.favorites, FAVORITES, 0xff1c2a28, 0xff334337), 0, 96, 1);
    k.gap(two, 14);
    k.add(two, smart("reading", T.s("Read later"), f.later, LATER, 0xff1b2b3b, 0xff334153), 0, 96, 1);
    k.put(h, two);
    k.gap(h, 16);
    final List<Stack.Pile> mine = f.mine, theirs = f.theirs;
    if (mine.isEmpty() && theirs.isEmpty()) {
      LinearLayout c = k.card();
      k.pad(c, 24, 26);
      c.setGravity(Gravity.CENTER_HORIZONTAL);
      k.put(c, k.strong(T.s("Your stories, your shelves"), 17, Ink.TEXT)).setGravity(Gravity.CENTER);
      k.gap(c, 7);
      k.put(c, k.text(a.together.on() ? T.s("Make a collection for a character, an event or whatever you like. The ones on the iPad show up here too.") : T.s("Make a collection for a character, an event or whatever you like. Sign in to the iPad account to see the ones from there."), 14, Ink.MUTED)).setGravity(Gravity.CENTER);
      if (!a.together.on()) {
        k.gap(c, 14);
        k.add(c, k.button(T.s("Sign in to the iPad account"), "sync", Kit.SECOND, () -> Care.account(k, this::again)), -2, 46);
      }
      k.put(h, c);
    }
    Grid g = new Grid(a, room(), this);
    if (!mine.isEmpty()) g.words(T.s("On this tablet"), null).piles(mine);
    if (!theirs.isEmpty()) g.words(T.s("From the iPad"), null).piles(theirs);
    body(g, h);
  }

  private void add(Stack.Pile p, Book b) {
    if (b == null) return;
    p.count++;
    if (a.has(b, "done")) p.done++;
    else if (a.active(b)) p.going++;
    if (p.top.size() < 3) p.top.add(b);
  }

  private LinearLayout smart(String icon, String name, int n, int what, int fill, int line) {
    LinearLayout c = k.pad(k.row(), 16, 0);
    c.setBackground(Ink.touch(k.density, fill, 12, line));
    ImageView v = new ImageView(a);
    v.setScaleType(ImageView.ScaleType.CENTER);
    v.setImageDrawable(k.glyph(icon, 22, Ink.LIME));
    v.setBackground(Ink.box(k.density, 0x14c5ef62, 9, 0x33c5ef62));
    k.add(c, v, 44, 44);
    k.gap(c, 13);
    LinearLayout copy = k.col();
    k.put(copy, k.one(k.strong(name, 15.5f, Ink.TEXT)));
    k.gap(copy, 3);
    k.put(copy, k.one(k.text(many(n), 12.5f, Ink.MUTED)));
    k.add(c, copy, 0, -2, 1);
    c.setContentDescription(name);
    k.act(c, () -> {
      keepSpot();
      tab = LIBRARY;
      mode(what);
      fill();
    });
    return c;
  }

  private Map<String, Orders.Part> tips;

  /** What the iPad says about reading this one, in the collection that is open. */
  Orders.Part tip(Book b) {
    return order == null && own.isEmpty() || tips == null ? null : tips.get(b.id);
  }

  private void collection(Ask q, Found f) {
    final Orders.Order order = q.order;
    final String own = q.own;
    final List<Book> books = f.out;
    final StringBuilder gone = f.gone;
    final int missing = f.missing;
    tips = f.tips;
    for (int i = 0; i < books.size(); i++) books.get(i).place(f.places.get(i));
    String name = order != null ? order.name : own, mine = own;
    LinearLayout h = k.col();
    k.gap(h, 12);
    TextView up = k.text(T.s("‹  All collections"), 14.5f, Ink.LIME);
    k.pad(up, 0, 10);
    k.act(up, this::back);
    k.add(h, up, -2, -2);
    LinearLayout r = k.row();
    k.add(r, k.most(k.title(name, narrow() ? 25 : 30), 3), 0, -2, 1);
    if (order == null) {
      k.gap(r, 10);
      k.add(r, small(T.s("Edit"), () -> manage(mine)), -2, -2);
    }
    k.put(h, r);
    k.gap(h, 7);
    k.put(h, k.text(many(books.size()) + (order != null ? (order.ordered ? T.s(" in the iPad's reading order") : T.s(", from the iPad")) : ""), 14.5f, Ink.MUTED));
    k.gap(h, 16);
    volume = k.put(h, worker());
    ((LinearLayout.LayoutParams) volume.getLayoutParams()).bottomMargin = k.dp(14);
    working(volume, Tomes.line());
    Book next = null;
    for (Book b : books) if (next == null && !a.has(b, "done")) next = b;
    if (next != null) {
      hero(h, next, order != null && order.ordered ? T.s("The next in the order") : T.s("To read now"), tip(next));
      k.gap(h, 14);
    }
    if (missing > 0) {
      LinearLayout note = k.card();
      k.put(note, k.text(gone.length() == 0 ? missing + (missing == 1 ? T.s(" comic in this collection is not on the tablet now.") : T.s(" comics in this collection are not on the tablet now.")) : (missing == 1 ? T.s("Missing from your library: ") : T.s("Missing from your library, {0}: ", missing)) + gone + (missing > 6 ? "…" : "."), 13.5f, Ink.MUTED));
      k.put(h, note);
      k.gap(h, 14);
    }
    if (books.isEmpty() && missing == 0) k.put(h, k.text(T.s("This shelf is waiting for stories. In the library, tap the three dots on a comic and then Add to a collection."), 14.5f, Ink.MUTED));
    Grid g = new Grid(a, room(), this);
    g.numbers = order == null || order.ordered;
    g.books(books);
    body(g, h);
  }

  static String plain(String file) {
    int dot = file.lastIndexOf('.');
    return dot > 0 ? file.substring(0, dot) : file;
  }

  /** Chooses the collection some comics go to. */
  private void into(List<Book> l) {
    Kit.Sheet s = k.sheet(T.s("Add to a collection"));
    s.go(T.s("New collection"), "plus", Kit.MAIN, () -> fresh(l));
    for (String name : a.groups()) {
      LinkedHashSet<String> ids = new LinkedHashSet<>(a.members(name));
      boolean has = true;
      for (Book b : l) has &= ids.contains(b.id);
      boolean in = has;
      s.go((in ? T.s("Remove from ") : "") + name, in ? "check" : "collections", Kit.SECOND, () -> {
        for (Book b : l)
          if (in) ids.remove(b.id);
          else ids.add(b.id);
        a.setMembers(name, new ArrayList<>(ids));
        picked = null;
        again();
        k.toast(in ? T.s("Removed from {0}", name) : T.s("In {0}", name));
      });
    }
    s.show();
  }

  private void fresh(List<Book> l) {
    k.ask(T.s("New collection"), T.s("Collection name"), "", T.s("Create"), name -> {
      if (name.length() > 65) name = name.substring(0, 65);
      Set<String> all = a.groups();
      all.add(name);
      a.p.edit().putStringSet("groups", all).apply();
      LinkedHashSet<String> ids = new LinkedHashSet<>(a.members(name));
      if (l != null) for (Book b : l) ids.add(b.id);
      a.setMembers(name, new ArrayList<>(ids));
      picked = null;
      if (l == null) {
        keepSpot();
        tab = COLLECTIONS;
        own = name;
        fill();
      } else {
        again();
        k.toast(T.s("In {0}", name));
      }
    });
  }

  private void manage(String name) {
    manage(name, 0);
  }

  /** at: the one just touched, to be on the screen again. */
  private void manage(String name, int at) {
    Kit.Sheet s = k.sheet(name);
    ArrayList<String> ids = a.members(name);
    if (!ids.isEmpty()) s.say(T.s("Use the arrows to change the reading order."));
    boolean few = ids.size() <= 24;
    if (few) for (int i = 0; i < ids.size(); i++) k.put(s.body, member(s, name, ids, i));
    s.go(T.s("Rename~2"), "edit", Kit.SECOND, () -> k.ask(T.s("Rename collection"), T.s("Collection name"), name, T.s("Save"), v -> {
      Set<String> all = a.groups();
      all.remove(name);
      all.add(v);
      a.p.edit().putStringSet("groups", all).remove("list." + name).apply();
      a.setMembers(v, ids);
      Tomes.renamed(a, "own:" + name, "own:" + v);
      if (own.equals(name)) own = v;
      again();
    }));
    s.go(T.s("Delete collection"), "trash", Kit.DANGER, () ->
        k.confirm(name, T.s("The collection goes away from here. The comics stay in the library."), T.s("Delete~2"), Kit.DANGER, () -> {
          Set<String> all = a.groups();
          all.remove(name);
          a.p.edit().putStringSet("groups", all).remove("list." + name).apply();
          Tomes.renamed(a, "own:" + name, null);
          own = "";
          again();
        }));
    s.onClose = this::again;
    if (!few) s.rows(ids.size(), (i, old) -> member(s, name, ids, i));
    s.show();
    if (!few && at > 3) s.to(at - 3);
  }

  /** One of a collection: its place, and what moves it. */
  private View member(Kit.Sheet s, String name, ArrayList<String> ids, int n) {
    Book b = lib.get(ids.get(n));
    LinearLayout r = k.row();
    k.add(r, k.strong((n + 1) + "", 13.5f, Ink.LIME), n < 999 ? 30 : 40, -2);
    k.add(r, k.most(k.text(b == null ? T.s("Off the tablet now") : b.title, 14.5f, b == null ? Ink.DIM : Ink.TEXT), 2), 0, -2, 1);
    ImageView up = k.icon("up", T.s("Move up"), 19, n == 0 ? Ink.FAINT : Ink.MUTED, 0, () -> {
      Collections.swap(ids, n, n - 1);
      a.setMembers(name, ids);
      s.close();
      manage(name, n - 1);
    });
    up.setEnabled(n > 0);
    k.add(r, up, 44, 46);
    k.add(r, k.icon("close", T.s("Remove from the collection"), 18, Ink.MUTED, 0, () -> {
      ids.remove(n);
      a.setMembers(name, ids);
      s.close();
      manage(name, n);
    }), 44, 46);
    return r;
  }

  /** The collection being read, or an empty text. */
  String reading(Book b) {
    return order != null && tips != null && tips.containsKey(b.id) ? order.name : "";
  }

  // ---- Settings of the library -----------------------------------------------------------------------------------------

  private void settings() {
    LinearLayout in = page();
    in.addView(head(T.s("Settings"), T.s("More comfort for many stories."), null));
    LinearLayout c = part(in, T.s("Reading"));
    a.readingOptions(c);
    c = part(in, T.s("Balloons"));
    a.balloonOptions(c);
    c = part(in, T.s("Library"));
    k.line(c, "folder", T.s("Library folders"), T.s("MEGA account, links, tablet and card."), () -> a.links.folders());
    toggle(c, "image", T.s("Covers of the MEGA comics"), T.s("Each new cover brings the first page of the comic."), "covers", true, () -> a.covers.fetch = a.p.getBoolean("covers", true));
    toggle(c, "wifi", T.s("Save comics only over Wi-Fi"), null, "wifi", true, null);
    ahead(c);
    k.line(c, "folder", T.s("Organize MEGA"), T.s("The comics you have read that are still outside the read folder."), this::tidy);
    toggle(c, "book", T.s("Hide the sample comic"), null, "hide", false, () -> lib.load(null));
    k.line(c, "tablet", T.s("Copying now"), Saver.jobs(a).isEmpty() ? T.s("Nothing in the queue.") : T.s("{0} in the queue.", Saver.jobs(a).size()), () -> a.links.jobs());
    c = part(in, T.s("Sync between devices"));
    k.line(c, "sync", T.s("Read along with the iPad"), a.together.on() ? a.together.email() + "   ·   " + a.together.state() : T.s("Off~2"), () -> Care.account(k, this::again));
    c = part(in, T.s("Your reading memory"));
    k.line(c, "upload", T.s("Export backup"), T.s("Progress, collections, notes and favorites. No files or links."), a::backup);
    k.line(c, "file", T.s("Import backup"), null, () -> a.fileIntent(true));
    c = part(in, T.s("Tablet"));
    k.line(c, "settings", T.s("CLOUDE OS settings"), T.s("Wi-Fi, screen, sound, updates and maintenance."), a::system);
    k.line(c, "info", T.s("Licenses"), T.s("CloudPanels on CLOUDE OS {0}", Care.version(a)), this::licenses);
  }

  private static final int[] ROOM = {0, 500, 2048, 5120, 10240, 20480};

  private static String room(int mega) {
    return mega == 0 ? T.s("Off") : T.s("Up to {0}", mega < 1024 ? mega + " MB" : mega / 1024 + " GB");
  }

  /** The comic being read and the next two, kept here by themselves. */
  private void ahead(LinearLayout c) {
    int now = 0;
    long limit = a.p.getLong("adiante", 0) / ArchiveIndex.MB;
    List<String> names = new ArrayList<>();
    for (int i = 0; i < ROOM.length; i++) {
      names.add(room(ROOM[i]));
      if (ROOM[i] == limit) now = i;
    }
    int at = now, n = Saver.owned(a);
    TextView v = k.select(names.get(now), () -> k.choose(T.s("Automatic offline reading"), names, at, i -> {
      a.p.edit().putLong("adiante", (long) ROOM[i] * ArchiveIndex.MB).apply();
      a.ahead();
      again();
      k.toast(i == 0 ? T.s("The automatic copies leave the tablet") : T.s("The comic you are reading and the next 2 stay on the tablet"));
    }));
    k.setting(c, "tablet", T.s("Automatic offline reading"), limit > 0 ? T.s("Here now: {0}   ·   {1}", many(n), Links.size(Saver.own(a))) : T.s("It keeps the comic you are reading and the next 2 by itself, and deletes the ones you finish."), v);
  }

  /** What was read and is still out of the folder of the ones read. Only a list. */
  private void tidy() {
    Kit.Sheet s = k.sheet(T.s("Organize MEGA")).wide(620);
    Map<String, List<Book>> done = new HashMap<>();
    Map<String, Integer> whole = new HashMap<>();
    Map<String, Boolean> away = new HashMap<>();
    int total = 0;
    boolean shelf = false;
    for (Book b : lib.all()) {
      if (b.remote == null) continue;
      String w = b.where == null ? "" : b.where;
      Boolean apart = away.get(w);
      if (apart == null) {
        apart = false;
        for (String part : w.split(" / ")) apart |= ArchiveIndex.norm(part).trim().matches("(?:already |ja |ya |deja |gia |schon )?(?:lid[oa]s?|leid[oa]s?|read|lue?s?|lett[aeio]|gelesen)");
        away.put(w, apart);
      }
      shelf |= apart;
      if (apart) continue;
      whole.put(w, (whole.containsKey(w) ? whole.get(w) : 0) + 1);
      if (!a.has(b, "done")) continue;
      List<Book> l = done.get(w);
      if (l == null) done.put(w, l = new ArrayList<>());
      l.add(b);
      total++;
    }
    TreeMap<String, List<Book>> by = new TreeMap<>((p, q) -> {
      int r = ArchiveIndex.order(p, q);
      return r != 0 ? r : p.compareTo(q);
    });
    by.putAll(done);
    s.say(T.s("It is only a list: nothing changes in MEGA. You move the comics there when you want, and the page where you stopped goes along."));
    if (total == 0) s.say(T.s("All in order: {0}", shelf ? T.s("the comics you finished are already in the read folder.") : T.s("there are no MEGA comics read to the end yet.")));
    else {
      k.put(s.body, k.strong(total + (total == 1 ? T.s(" comic read in ") : T.s(" comics read in ")) + by.size() + (by.size() == 1 ? T.s(" folder") : T.s(" folders")), 15.5f, Ink.LIME));
      if (!shelf) s.say(T.s("I found no folder called Read, so everything you finished shows up."));
      int shown = 0;
      for (Map.Entry<String, List<Book>> e : by.entrySet()) {
        if (shown++ == 40) {
          s.say(T.s("And {0} more folders.", by.size() - 40));
          break;
        }
        k.gap(s.body, 12);
        LinearLayout c = k.put(s.body, k.card());
        boolean every = e.getValue().size() == whole.get(e.getKey());
        k.put(c, k.most(k.strong(e.getKey().isEmpty() ? T.s("Main folder") : e.getKey(), 14.5f, Ink.TEXT), 2));
        k.gap(c, 4);
        k.put(c, k.text(T.s("{0} of {1} read{2}", e.getValue().size(), whole.get(e.getKey()), every ? T.s(". You can move the whole folder.") : "."), 13, every ? Ink.LIME : Ink.MUTED));
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < Math.min(8, e.getValue().size()); i++) names.append(i == 0 ? "" : "\n").append(e.getValue().get(i).title);
        if (e.getValue().size() > 8) names.append(T.s("\nand ")).append(e.getValue().size() - 8);
        k.gap(c, 7);
        k.put(c, k.text(names, 13, Ink.MUTED));
      }
    }
    s.show();
  }

  private LinearLayout part(LinearLayout in, String name) {
    k.gap(in, 6);
    k.put(in, k.strong(name, 13.5f, Ink.LIME));
    k.gap(in, 9);
    LinearLayout c = k.put(in, k.card());
    k.gap(in, 14);
    return c;
  }

  void toggle(LinearLayout c, String icon, String name, String about, String key, boolean def, Runnable then) {
    k.setting(c, icon, name, about, k.flip(name, a.p.getBoolean(key, def), yes -> {
      a.p.edit().putBoolean(key, yes).apply();
      if (then != null) then.run();
    }));
  }

  private void licenses() {
    Kit.Sheet s = k.sheet(T.s("Licenses"));
    try {
      for (String f : a.getAssets().list("licenses"))
        s.go(f.replace(".txt", ""), "file", Kit.SECOND, () -> {
          Kit.Sheet t = k.sheet(f.replace(".txt", "")).wide(700);
          try {
            t.say(new String(ArchiveIndex.read(a.getAssets().open("licenses/" + f), 65536), "UTF-8"));
          } catch (Exception e) {
            t.say(T.s("Could not open."));
          }
          t.show();
        });
    } catch (java.io.IOException e) {
      s.say(T.s("Could not open."));
    }
    s.show();
  }
}
