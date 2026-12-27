package os.cloudpanels.reader;

import android.content.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.duo.lite.R;

/** The library as in CloudPanels: its five parts, its folders, its shelves and its collections. */
final class Hall implements Library.Heard, Grid.Taps {
  static final int LIBRARY = 0, READING = 1, COLLECTIONS = 2, ASSISTANT = 3, SETTINGS = 4;
  private static final String[] NAMES = {"Biblioteca", "Leitura", "Coleções", "Assistente", "Ajustes"}, ICONS = {"library", "reading", "collections", "assistant", "settings"};
  private static final String[] SORTS = {"Título", "Lidas recentemente", "Série", "Editora", "Ano", "Tamanho"}, GROUPS = {"Sem agrupar", "Por série", "Por editora", "Por ano", "Por pasta"};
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
  private static final int FEW = 250;
  private final java.util.concurrent.ExecutorService helper = java.util.concurrent.Executors.newSingleThreadExecutor();

  Hall(Home a) {
    this.a = a;
    k = a.k;
    lib = a.lib;
    sort = a.p.getInt("ordem", 0);
    group = a.p.getInt("grupo", 0);
    mode = a.p.getInt("modo", FOLDERS);
    racks = a.p.getBoolean("estante", false);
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
    brand.setContentDescription("CloudPanels. Voltar ao início.");
    k.add(top, brand, -2, 46);
    if (k.land()) k.add(top, search(), 0, -2, 1);
    else k.push(top);
    if (!narrow()) {
      Bits bits = new Bits(k, true);
      k.act(bits, () -> Quick.panel(k, a::system));
      k.add(top, bits, -2, -2);
      k.gap(top, 14);
    }
    k.add(top, k.button(narrow() ? "+" : "+  Adicionar", Kit.MAIN, () -> a.links.add()), -2, 44).setContentDescription("Adicionar quadrinhos");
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
    search.setHint(narrow() ? "Buscar…" : "Buscar títulos, editoras, personagens…");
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
    wipe = k.icon("close", "Limpar a busca", 18, Ink.MUTED, 0, () -> search.setText(""));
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
      TextView t = k.strong(NAMES[i], narrow() ? 11 : 12, on ? Ink.LIME : 0xff8494a9);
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
    asked++;
    helper.shutdownNow();
  }

  private void empty() {
    list = null;
    scroll = null;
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
    k.add(c, k.text(String.format(new Locale("pt", "BR"), "Organizando %,d quadrinhos…", q.stock.all.size()), 14.5f, Ink.MUTED), -2, -2);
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
        p.note = many(all) + (o.ordered ? " na ordem" : "");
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
      if (!lib.loaded) s.append("Abrindo a biblioteca…");
      if (Account.over) s.append(s.length() == 0 ? "" : "\n").append("O MEGA encerrou a entrada deste tablet. Toque aqui para entrar de novo.");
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
            ? "Tudo salvo no tablet."
            : now == null
                ? all.size() + (all.size() == 1 ? " HQ não foi salva." : " HQs não foram salvas.") + " Toque para ver."
                : (left == 1 ? "Salvando 1 HQ" : "Salvando " + left + " HQs") + "   ·   " + (now.why.isEmpty() ? now.percent() + "%" : now.why) + "\n" + now.file.name);
  }

  // ---- Heads ----------------------------------------------------------------------------------

  private LinearLayout head(String title, String about, View beside) {
    LinearLayout h = k.col();
    if (k.land()) about = null;
    k.gap(h, k.land() ? 12 : 18);
    if (!k.land()) {
      k.put(h, k.eyebrow("Seu universo de quadrinhos"));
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
    return n + (n == 1 ? " quadrinho" : " quadrinhos");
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
      k.add(beside, small(picked != null ? "Pronto" : "Selecionar", () -> {
        picked = picked != null ? null : new HashSet<String>();
        again();
      }), -2, -2);
    }
    if (finding) h = head("Busca", "“" + query + "” em toda a biblioteca.", null);
    else h = head("Biblioteca", mode == FOLDERS ? "Suas pastas, do jeito que você organizou no MEGA." : "Cada história, exatamente onde você parou.", beside);
    if (!finding) {
      String[] names = {"Pastas", "Todas as histórias   " + all, "Favoritos   " + f.favorites, "Ler depois   " + f.later, "No tablet   " + f.here};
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
        hero(h, last, a.active(last) ? "Continuar lendo" : "Comece por aqui", null);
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
    for (Stack.Pile p : f.piles) p.note = many(p.count) + (p.done == p.count ? "   ·   tudo lido" : "");
    if (!f.piles.isEmpty() && !asked) {
      if (path.isEmpty() || !out.isEmpty()) g.words(path.isEmpty() ? "Pastas" : "Nesta pasta", f.piles.size() + (f.piles.size() == 1 ? " pasta" : " pastas"));
      g.piles(f.piles);
    }
    if (!out.isEmpty() || !in.isEmpty() || finding) {
      if (f.sets != null) for (Bunch s : f.sets) g.words(s.name.isEmpty() ? "Não informado" : s.name, many(s.books.size())).books(s.books);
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
    String[] icons = {"grid", "rack"}, names = {"Ver em grade", "Ver como estante"};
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
    if (f.now.size() > 1) g.rack("Continuar lendo", many(f.now.size() - 1), "Ver tudo", f.now.subList(1, f.now.size()), () -> go(READING));
    if (!f.next.isEmpty()) g.rack("Próxima leitura", null, null, f.next, null);
    if (!f.out.isEmpty())
      g.rack("Nesta pasta", many(f.out.size()), "Ver tudo", f.out, () -> {
        keepSpot();
        racks = false;
        a.p.edit().putBoolean("estante", false).apply();
        fill();
      });
    for (Stack.Pile p : f.piles)
      g.rack(p.name, many(p.count) + (p.done == p.count ? "   ·   todas lidas" : p.done > 0 ? "   ·   " + p.done + (p.done == 1 ? " lida" : " lidas") : ""), "Abrir pasta", p.front, () -> open(p));
    body(g, h);
  }

  private void nothing(LinearLayout h, boolean finding, boolean asked) {
    k.gap(h, 6);
    LinearLayout box = k.card();
    box.setGravity(Gravity.CENTER_HORIZONTAL);
    k.pad(box, 24, 26);
    TextView t = k.strong(finding || asked ? "Nenhuma história encontrada" : mode == FAVORITES ? "Nenhum favorito ainda" : mode == LATER ? "Nada guardado para depois" : "Nenhuma HQ salva aqui", 16, Ink.TEXT);
    t.setGravity(Gravity.CENTER);
    k.put(box, t);
    k.gap(box, 7);
    TextView v = k.text(finding ? "Tente outra palavra." : asked ? "Tente mudar os filtros." : mode == HERE ? "Toque nos três pontos de uma HQ e em Salvar no tablet para ler sem internet." : "Toque nos três pontos de uma HQ para marcar.", 14, Ink.MUTED);
    v.setGravity(Gravity.CENTER);
    k.put(box, v);
    if (asked) {
      k.gap(box, 14);
      k.add(box, k.button("Limpar filtros", Kit.SECOND, this::plain), -2, -2);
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
    k.put(c, k.title("Um universo inteiro.\nSempre ao seu alcance.", 24));
    k.gap(c, 9);
    k.put(c, k.text("Entre no seu MEGA e escolha uma pasta, ou traga uma pasta do cartão. Sua página estará esperando quando você voltar.", 14.5f, Ink.MUTED));
    k.gap(c, 16);
    LinearLayout r = narrow() ? k.col() : k.row();
    k.add(r, k.button("Abrir do MEGA", "cloud", Kit.MAIN, () -> a.links.add()), -2, 48);
    k.gap(r, 10);
    k.add(r, k.button("Pasta do cartão", "card", Kit.SECOND, () -> a.links.browse()), -2, 48);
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
    TextView l = k.strong(label.toUpperCase(new Locale("pt")), 11.5f, Ink.ONLIME);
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
    k.put(copy, k.text(at.started() ? "Página " + (at.page + 1) + (at.total > 0 ? " de " + at.total : "") : tip != null && tip.page > 0 ? "Ler da página " + tip.page + (tip.end > tip.page ? " à " + tip.end : "") : Links.size(b.size()), 14, Ink.MUTED));
    k.gap(copy, 12);
    LinearLayout r = k.row();
    k.add(r, k.button(at.started() ? "Continuar" : "Ler", Kit.MAIN, () -> open(b)), -2, 44);
    k.gap(r, 9);
    k.add(r, k.button("Detalhes", Kit.SECOND, () -> details(b, tip)), -2, 44);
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
    crumb(r, "Biblioteca", "", false);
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
    k.add(all, k.icon("more", "Opções da pasta", 22, Ink.MUTED, 0, () -> folder(here)), 46, 46);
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
    String[] names = {"Todas as histórias", "Não lidas", "Em andamento", "Lidas"};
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
    if (f.houses.size() > 1 || !publisher.isEmpty()) pick(s, "Editora", "Todas as editoras", f.houses, publisher, v -> publisher = v);
    if (f.lines.size() > 1 || !series.isEmpty()) pick(s, "Série", "Todas as séries", f.lines, series, v -> series = v);
    if (!f.people.isEmpty() || !character.isEmpty()) pick(s, "Personagem", "Todos os personagens", f.people, character, v -> character = v);
    k.add(s, k.select(SORTS[sort], () -> k.choose("Ordenar por", Arrays.asList(SORTS), sort, n -> {
      sort = n;
      a.p.edit().putInt("ordem", n).apply();
      again();
    })), -2, -2);
    k.gap(s, 8);
    k.add(s, k.select(GROUPS[group], () -> k.choose("Agrupar", Arrays.asList(GROUPS), group, n -> {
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
    return mega && here ? "MEGA · TABLET" : mega ? "MEGA" : "TABLET";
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
    if (t != null && t.page > 0) return "Ler da p. " + t.page + (t.end > t.page ? " à " + t.end : "");
    Facts.Fact f = a.facts.get(b);
    return (f.issue.isEmpty() ? "" : "#" + f.issue + "   ·   ") + (b.sample ? "Amostra" : Links.size(b.size()));
  }

  // ---- Choosing several -------------------------------------------------------------------------------

  private void picking() {
    int n = picked.size();
    LinearLayout r = k.pad(k.row(), 10, 8);
    k.add(r, k.icon("close", "Sair da seleção", () -> {
      picked = null;
      again();
    }), 46, 48);
    k.gap(r, 4);
    k.add(r, k.one(k.strong(n == 0 ? "Toque nas capas" : n + (n == 1 ? " escolhida" : " escolhidas"), 14.5f, Ink.TEXT)), 0, -2, 1);
    String[][] does = {{"check", "Marcar como lidas"}, {"heart", "Favoritar"}, {"collections", "Adicionar à coleção"}, {"tablet", "Salvar no tablet"}};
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
    if (what < 2) k.toast(l.size() + (what == 0 ? (l.size() == 1 ? " marcada como lida" : " marcadas como lidas") : (l.size() == 1 ? " favorita a mais" : " favoritas a mais")));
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
    if (!path.equals(where)) s.go("Abrir a pasta", "folder", Kit.MAIN, () -> {
      keepSpot();
      path = where;
      fill();
    });
    Book next = null;
    for (Book b : l) if (!a.has(b, "done") && (next == null || a.active(b) && !a.active(next))) next = b;
    if (next != null) {
      Book go = next;
      s.go((a.active(go) ? "Continuar " : "Ler ") + go.title, "play", Kit.SECOND, () -> a.start(go));
    }
    boolean away = false;
    for (Book b : l) away |= b.remote != null;
    if (away) s.go("Salvar a pasta toda no tablet", "tablet", Kit.SECOND, () -> a.links.save(l));
    s.go("Adicionar tudo a uma coleção", "collections", Kit.SECOND, () -> into(l));
    s.go("Marcar todas como lidas", "check", Kit.SECOND, () ->
        k.confirm(name, "Marcar " + many(l.size()) + " como lidas?", "Marcar", () -> {
          a.mark(l, "done", true);
          again();
        }));
    s.go("Marcar todas como não lidas", null, Kit.SECOND, () ->
        k.confirm(name, "A página em que você parou em cada uma será esquecida.", "Marcar", () -> {
          a.mark(l, "done", false);
          again();
        }));
    for (Library.Root r : lib.roots) if (r.name.equals(where)) s.go("Opções da pasta do MEGA", "cloud", Kit.SECOND, () -> a.links.folders());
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
    for (String x : new String[] {f.publisher, f.series.equals(f.title) ? "" : f.series, f.volume.isEmpty() ? "" : "Volume " + f.volume, f.issue.isEmpty() ? "" : "Edição " + f.issue, f.year}) if (!x.isEmpty()) what.append(what.length() == 0 ? "" : "   ·   ").append(x);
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
    k.add(top, k.icon("close", "Fechar", 20, Ink.MUTED, 0, s::close), 44, 44);
    k.put(s.body, top);
    if (tip != null && !tip.tip.isEmpty()) s.say("O que ler: " + tip.tip);
    k.gap(s.body, 8);
    s.go(at.started() ? "Continuar na página " + (at.page + 1) : at.done ? "Ler de novo" : "Ler agora", "play", Kit.MAIN, () -> open(b));
    if (tip != null && tip.page > 0) s.go("Abrir " + (tip.chapter.isEmpty() ? "" : "em " + tip.chapter + ", ") + "na página " + tip.page, "reading", Kit.SECOND, () -> a.start(b, tip.page - 1));
    if (at.started() && at.page > 0) s.go("Ler do começo", null, Kit.SECOND, () -> a.start(b, 0));
    k.gap(s.body, 12);
    LinearLayout marks = k.row();
    mark(s, marks, b, "fav", "heart", "Favorito");
    k.gap(marks, 9);
    mark(s, marks, b, "later", "reading", "Ler depois");
    k.gap(marks, 9);
    mark(s, marks, b, "done", "check", "Lida");
    k.put(s.body, marks);
    k.gap(s.body, 3);
    String node = b.remote == null ? null : b.remote.node;
    if (b.node() != null && Saver.auto(a, b.node()))
      s.go("Manter no tablet", "tablet", Kit.SECOND, () -> {
        Saver.keep(a, b.node());
        k.toast("Fica no tablet até você apagar");
      });
    if (b.node != null || node != null && Saver.has(a, node))
      s.go("Apagar a cópia do tablet", "trash", Kit.SECOND, () ->
          k.confirm(b.title, "Apaga só a cópia deste tablet. A HQ continua no MEGA, e a página em que você parou continua lembrada.", "Apagar", Kit.DANGER, () -> {
            Saver.remove(a, b.node());
            lib.scan();
            Grid.refresh(list);
            k.toast("Cópia apagada");
          }));
    else if (node != null && Saver.percent(node) >= 0)
      s.go("Parar de salvar", "close", Kit.SECOND, () -> {
        Saver.cancel(a, node);
        again();
      });
    else if (node != null) s.go("Salvar no tablet para ler sem internet", "tablet", Kit.SECOND, () -> a.links.save(Collections.singletonList(b)));
    else if (b.local != null && !b.sample && a.own().equals(b.local.getParentFile()))
      s.go("Apagar a cópia importada", "trash", Kit.SECOND, () ->
          k.confirm(b.title, "Apaga só a cópia que está dentro do app. O arquivo de origem continua no lugar.", "Apagar", Kit.DANGER, () -> {
            if (b.local.delete()) {
              a.shelves.done(b.id);
              lib.scan();
            } else k.toast("Não foi possível apagar agora.");
          }));
    s.go("Adicionar à coleção", "collections", Kit.SECOND, () -> into(Collections.singletonList(b)));
    s.go("Editar detalhes", "edit", Kit.SECOND, () -> edit(b));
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
      k.toast(on ? name + ": tirado" : key.equals("done") ? "Marcada como lida" : key.equals("fav") ? "Nos favoritos" : "Guardada para depois");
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
            k.put(here, k.strong("Da mesma série", 15, Ink.TEXT));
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
    Kit.Sheet s = k.sheet("Editar detalhes");
    s.say("Organize do seu jeito. Estas alterações ficam neste tablet; o arquivo não muda.");
    String[] names = {"Título", "Série", "Volume", "Edição", "Editora", "Ano", "Personagens, separados por vírgula", "Etiquetas, separadas por vírgula"};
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
    s.go("Salvar alterações", null, Kit.MAIN, () -> {
      Map<String, String> m = new HashMap<>();
      for (int i = 0; i < in.length; i++) if (!in[i].getText().toString().trim().equals(now[i]) || f.mine) m.put(Facts.KEYS[i], in[i].getText().toString());
      if (!m.isEmpty()) a.facts.write(b, m);
      again();
      k.toast("Alterações salvas");
    });
    if (f.mine) s.go("Voltar ao que diz o nome do arquivo", null, Kit.SECOND, () -> {
      a.facts.write(b, new HashMap<String, String>());
      again();
    });
    s.show();
  }

  // ---- Reading now ------------------------------------------------------------------------------------------------

  private void reading(Found f) {
    final List<Book> now = f.now, done = f.done;
    LinearLayout h = head("Continuar lendo", "Continue de onde parou.", null);
    if (now.isEmpty() && done.isEmpty()) {
      LinearLayout c = k.card();
      k.put(c, k.strong("Uma boa história está esperando", 17, Ink.TEXT));
      k.gap(c, 6);
      k.put(c, k.text("Comece um quadrinho e ele aparecerá aqui com sua página salva.", 14.5f, Ink.MUTED));
      k.gap(c, 14);
      k.add(c, k.button("Abrir a biblioteca", "library", Kit.MAIN, () -> go(LIBRARY)), -2, 46);
      k.put(h, c);
    }
    if (!now.isEmpty()) {
      hero(h, now.get(0), "Continuar lendo", null);
      k.gap(h, 16);
    }
    Grid g = new Grid(a, room(), this);
    if (now.size() > 1) g.words("Em andamento", many(now.size() - 1)).books(now.subList(1, now.size()));
    if (!f.next.isEmpty()) g.words("Próximas leituras", "NA ORDEM DAS SUAS SÉRIES").books(f.next);
    if (!done.isEmpty()) g.words("Lidas há pouco", null).books(done.subList(0, Math.min(12, done.size())));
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
    LinearLayout h = head("Coleções", "Crie suas próprias ordens de leitura, sagas e favoritos.", k.button("+  Nova coleção", Kit.MAIN, () -> fresh(null)));
    LinearLayout two = k.row();
    k.add(two, smart("heart", "Favoritos", f.favorites, FAVORITES, 0xff1c2a28, 0xff334337), 0, 96, 1);
    k.gap(two, 14);
    k.add(two, smart("reading", "Ler depois", f.later, LATER, 0xff1b2b3b, 0xff334153), 0, 96, 1);
    k.put(h, two);
    k.gap(h, 16);
    final List<Stack.Pile> mine = f.mine, theirs = f.theirs;
    if (mine.isEmpty() && theirs.isEmpty()) {
      LinearLayout c = k.card();
      k.pad(c, 24, 26);
      c.setGravity(Gravity.CENTER_HORIZONTAL);
      k.put(c, k.strong("Suas histórias, suas estantes", 17, Ink.TEXT)).setGravity(Gravity.CENTER);
      k.gap(c, 7);
      k.put(c, k.text(a.together.on() ? "Crie uma coleção para um personagem, um evento ou o que você gostar. As do iPad também aparecem aqui." : "Crie uma coleção para um personagem, um evento ou o que você gostar. Entre na conta do iPad para ver as de lá.", 14, Ink.MUTED)).setGravity(Gravity.CENTER);
      if (!a.together.on()) {
        k.gap(c, 14);
        k.add(c, k.button("Entrar na conta do iPad", "sync", Kit.SECOND, () -> Care.account(k, this::again)), -2, 46);
      }
      k.put(h, c);
    }
    Grid g = new Grid(a, room(), this);
    if (!mine.isEmpty()) g.words("Neste tablet", null).piles(mine);
    if (!theirs.isEmpty()) g.words("Do iPad", null).piles(theirs);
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
    return order == null || tips == null ? null : tips.get(b.id);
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
    TextView up = k.text("‹  Todas as coleções", 14.5f, Ink.LIME);
    k.pad(up, 0, 10);
    k.act(up, this::back);
    k.add(h, up, -2, -2);
    LinearLayout r = k.row();
    k.add(r, k.most(k.title(name, narrow() ? 25 : 30), 3), 0, -2, 1);
    if (order == null) {
      k.gap(r, 10);
      k.add(r, small("Editar", () -> manage(mine)), -2, -2);
    }
    k.put(h, r);
    k.gap(h, 7);
    k.put(h, k.text(many(books.size()) + (order != null ? (order.ordered ? " na ordem de leitura do iPad" : ", do iPad") : ""), 14.5f, Ink.MUTED));
    k.gap(h, 16);
    Book next = null;
    for (Book b : books) if (next == null && !a.has(b, "done")) next = b;
    if (next != null) {
      hero(h, next, order != null && order.ordered ? "A próxima da ordem" : "Para ler agora", tip(next));
      k.gap(h, 14);
    }
    if (missing > 0) {
      LinearLayout note = k.card();
      k.put(note, k.text(gone.length() == 0 ? missing + (missing == 1 ? " HQ desta coleção não está no tablet agora." : " HQs desta coleção não estão no tablet agora.") : (missing == 1 ? "Falta na sua biblioteca: " : "Faltam na sua biblioteca " + missing + ": ") + gone + (missing > 6 ? "…" : "."), 13.5f, Ink.MUTED));
      k.put(h, note);
      k.gap(h, 14);
    }
    if (books.isEmpty() && missing == 0) k.put(h, k.text("Esta estante está esperando por histórias. Na biblioteca, toque nos três pontos de uma HQ e em Adicionar à coleção.", 14.5f, Ink.MUTED));
    Grid g = new Grid(a, room(), this);
    g.numbers = order == null || order.ordered;
    g.books(books);
    body(g, h);
  }

  private static String plain(String file) {
    int dot = file.lastIndexOf('.');
    return dot > 0 ? file.substring(0, dot) : file;
  }

  /** Chooses the collection some comics go to. */
  private void into(List<Book> l) {
    Kit.Sheet s = k.sheet("Adicionar à coleção");
    s.go("Nova coleção", "plus", Kit.MAIN, () -> fresh(l));
    for (String name : a.groups()) {
      LinkedHashSet<String> ids = new LinkedHashSet<>(a.members(name));
      boolean has = true;
      for (Book b : l) has &= ids.contains(b.id);
      boolean in = has;
      s.go((in ? "Tirar de " : "") + name, in ? "check" : "collections", Kit.SECOND, () -> {
        for (Book b : l)
          if (in) ids.remove(b.id);
          else ids.add(b.id);
        a.setMembers(name, new ArrayList<>(ids));
        picked = null;
        again();
        k.toast(in ? "Tirada de " + name : "Em " + name);
      });
    }
    s.show();
  }

  private void fresh(List<Book> l) {
    k.ask("Nova coleção", "Nome da coleção", "", "Criar", name -> {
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
        k.toast("Em " + name);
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
    if (!ids.isEmpty()) s.say("Use as setas para mudar a ordem de leitura.");
    boolean few = ids.size() <= 24;
    if (few) for (int i = 0; i < ids.size(); i++) k.put(s.body, member(s, name, ids, i));
    s.go("Renomear", "edit", Kit.SECOND, () -> k.ask("Renomear coleção", "Nome da coleção", name, "Salvar", v -> {
      Set<String> all = a.groups();
      all.remove(name);
      all.add(v);
      a.p.edit().putStringSet("groups", all).remove("list." + name).apply();
      a.setMembers(v, ids);
      if (own.equals(name)) own = v;
      again();
    }));
    s.go("Excluir coleção", "trash", Kit.DANGER, () ->
        k.confirm(name, "A coleção some daqui. As HQs continuam na biblioteca.", "Excluir", Kit.DANGER, () -> {
          Set<String> all = a.groups();
          all.remove(name);
          a.p.edit().putStringSet("groups", all).remove("list." + name).apply();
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
    k.add(r, k.most(k.text(b == null ? "Fora do tablet agora" : b.title, 14.5f, b == null ? Ink.DIM : Ink.TEXT), 2), 0, -2, 1);
    ImageView up = k.icon("up", "Subir", 19, n == 0 ? Ink.FAINT : Ink.MUTED, 0, () -> {
      Collections.swap(ids, n, n - 1);
      a.setMembers(name, ids);
      s.close();
      manage(name, n - 1);
    });
    up.setEnabled(n > 0);
    k.add(r, up, 44, 46);
    k.add(r, k.icon("close", "Tirar da coleção", 18, Ink.MUTED, 0, () -> {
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
    in.addView(head("Ajustes", "Mais conforto para muitas histórias.", null));
    LinearLayout c = part(in, "Leitura");
    a.readingOptions(c);
    c = part(in, "Balões");
    a.balloonOptions(c);
    c = part(in, "Biblioteca");
    k.line(c, "folder", "Pastas da biblioteca", "Conta do MEGA, links, tablet e cartão.", () -> a.links.folders());
    toggle(c, "image", "Capas das HQs do MEGA", "Cada capa nova traz a primeira página da HQ.", "covers", true, () -> a.covers.fetch = a.p.getBoolean("covers", true));
    toggle(c, "wifi", "Salvar HQs só pelo Wi-Fi", null, "wifi", true, null);
    ahead(c);
    k.line(c, "folder", "Organizar o MEGA", "As HQs que você já leu e ainda estão fora da pasta de lidas.", this::tidy);
    toggle(c, "book", "Esconder a HQ de amostra", null, "hide", false, () -> lib.load(null));
    k.line(c, "tablet", "Copiando agora", Saver.jobs(a).isEmpty() ? "Nada na fila." : Saver.jobs(a).size() + " na fila.", () -> a.links.jobs());
    c = part(in, "Sincronizar entre aparelhos");
    k.line(c, "sync", "Ler junto com o iPad", a.together.on() ? a.together.email() + "   ·   " + a.together.state() : "Desligado", () -> Care.account(k, this::again));
    c = part(in, "Sua memória de leitura");
    k.line(c, "upload", "Exportar backup", "Progresso, coleções, anotações e favoritos. Sem arquivos nem links.", a::backup);
    k.line(c, "file", "Importar backup", null, () -> a.fileIntent(true));
    c = part(in, "Tablet");
    k.line(c, "settings", "Ajustes do CLOUDE OS", "Wi-Fi, tela, som, atualização e manutenção.", a::system);
    k.line(c, "info", "Licenças", "CloudPanels no CLOUDE OS " + Care.version(a), this::licenses);
  }

  private static final int[] ROOM = {0, 500, 2048, 5120, 10240, 20480};

  private static String room(int mega) {
    return mega == 0 ? "Desligada" : "Até " + (mega < 1024 ? mega + " MB" : mega / 1024 + " GB");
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
    TextView v = k.select(names.get(now), () -> k.choose("Leitura offline automática", names, at, i -> {
      a.p.edit().putLong("adiante", (long) ROOM[i] * ArchiveIndex.MB).apply();
      a.ahead();
      again();
      k.toast(i == 0 ? "As cópias automáticas saem do tablet" : "A HQ que você lê e as 2 próximas ficam no tablet");
    }));
    k.setting(c, "tablet", "Leitura offline automática", limit > 0 ? "Agora aqui: " + many(n) + "   ·   " + Links.size(Saver.own(a)) : "Guarda sozinha a HQ que você está lendo e as 2 próximas, e apaga as que você terminar.", v);
  }

  /** What was read and is still out of the folder of the ones read. Only a list. */
  private void tidy() {
    Kit.Sheet s = k.sheet("Organizar o MEGA").wide(620);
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
        for (String part : w.split(" / ")) apart |= ArchiveIndex.norm(part).trim().matches("lid[oa]s?|read|leid[oa]s?|ja lid[oa]s?");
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
    s.say("É só uma lista: nada muda no MEGA. Você move as HQs lá quando quiser, e a página em que parou vai junto.");
    if (total == 0) s.say("Tudo em ordem: " + (shelf ? "as HQs que você terminou já estão na pasta de lidas." : "ainda não há HQs do MEGA lidas até o fim."));
    else {
      k.put(s.body, k.strong(total + (total == 1 ? " HQ lida em " : " HQs lidas em ") + by.size() + (by.size() == 1 ? " pasta" : " pastas"), 15.5f, Ink.LIME));
      if (!shelf) s.say("Não achei uma pasta chamada Lidos ou Lidas, por isso aparece tudo o que você terminou.");
      int shown = 0;
      for (Map.Entry<String, List<Book>> e : by.entrySet()) {
        if (shown++ == 40) {
          s.say("E mais " + (by.size() - 40) + " pastas.");
          break;
        }
        k.gap(s.body, 12);
        LinearLayout c = k.put(s.body, k.card());
        boolean every = e.getValue().size() == whole.get(e.getKey());
        k.put(c, k.most(k.strong(e.getKey().isEmpty() ? "Pasta principal" : e.getKey(), 14.5f, Ink.TEXT), 2));
        k.gap(c, 4);
        k.put(c, k.text(e.getValue().size() + " de " + whole.get(e.getKey()) + " lidas" + (every ? ". Dá para mover a pasta inteira." : "."), 13, every ? Ink.LIME : Ink.MUTED));
        StringBuilder names = new StringBuilder();
        for (int i = 0; i < Math.min(8, e.getValue().size()); i++) names.append(i == 0 ? "" : "\n").append(e.getValue().get(i).title);
        if (e.getValue().size() > 8) names.append("\ne mais ").append(e.getValue().size() - 8);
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
    Kit.Sheet s = k.sheet("Licenças");
    try {
      for (String f : a.getAssets().list("licenses"))
        s.go(f.replace(".txt", ""), "file", Kit.SECOND, () -> {
          Kit.Sheet t = k.sheet(f.replace(".txt", "")).wide(700);
          try {
            t.say(new String(ArchiveIndex.read(a.getAssets().open("licenses/" + f), 65536), "UTF-8"));
          } catch (Exception e) {
            t.say("Não foi possível abrir.");
          }
          t.show();
        });
    } catch (java.io.IOException e) {
      s.say("Não foi possível abrir.");
    }
    s.show();
  }
}
