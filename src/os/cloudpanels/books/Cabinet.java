package os.cloudpanels.books;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.*;

/** The books: a shelf only for them, with the ones on the tablet, on the card and in his MEGA. */
public final class Cabinet extends Activity implements Jackets.Ear {
  /** What the shelf shows: every book; or a list of who wrote them, of the series, or of the folders. */
  private static final int BOOKS = 0, AUTHORS = 1, SERIES = 2, FOLDERS = 3;
  private static final int EVERY = 0, READING = 1, NEW = 2, LOVED = 3, HERE = 4, DONE = 5;
  private static final int RECENT = 0, TITLE = 1, AUTHOR = 2;
  private static final String[] KINDS = {T.s("Books"), T.s("Authors"), T.s("Series~2"), T.s("Folders")}, WHICH = {T.s("All"), T.s("Reading~2"), T.s("Not started~2"), T.s("Favorites"), T.s("On the tablet"), T.s("Read~5")},
      ORDERS = {T.s("Recent"), T.s("Title"), T.s("Author")};
  Kit k;
  Books books;
  Jackets jackets;
  private SharedPreferences p;
  final Handler main = new Handler(Looper.getMainLooper());
  private FrameLayout all;
  private ListView list;
  private LinearLayout head;
  private Rows rows;
  private TextView state;
  private boolean active;
  private int kind, which, order, columns = 3, side = 24, gap = 18;
  private String search = "";
  /** The author, the series or the folder that is open. Null: none. */
  private String in;
  private final List<Spine> spines = new ArrayList<>();
  /** The book that he touched, and that is still on its way. */
  private String waits;

  // ---- Coming and going ----------------------------------------------------------------------------------------------

  protected void onCreate(Bundle s) {
    super.onCreate(s);
    Health.watch(this);
    k = new Kit(this);
    books = Books.of(this);
    jackets = Jackets.of(books);
    p = books.pref();
    kind = Math.max(0, Math.min(3, p.getInt("estante", 0)));
    which = Math.max(0, Math.min(DONE, p.getInt("quais", 0)));
    order = Math.max(0, Math.min(2, p.getInt("ordem", 0)));
    all = new FrameLayout(this);
    setContentView(all);
    page();
    if (s == null) order(getIntent());
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    order(i);
  }

  /** From the first screen, straight to the last book; from the end of a book, to the next one; from another app, to the file that it gave. */
  private void order(Intent i) {
    String to = i.getStringExtra("destino");
    final Uri file = Intent.ACTION_VIEW.equals(i.getAction()) ? i.getData() : null;
    final String id = i.getStringExtra(Study.BOOK);
    i.removeExtra("destino");
    i.setData(null);
    if (file != null) ready(() -> given(file));
    else if ("retomar".equals(to))
      ready(() -> {
        Book b = books.latest();
        if (b != null) tapped(b);
      });
    else if ("abrir".equals(to))
      ready(() -> {
        Book b = books.get(id);
        if (b != null) tapped(b);
      });
    else if ("mega".equals(to)) ready(this::mega);
  }

  /** As soon as the list is here. */
  private void ready(Runnable r) {
    if (isFinishing()) return;
    if (books.ready()) r.run();
    else main.postDelayed(() -> ready(r), 40);
  }

  protected void onResume() {
    super.onResume();
    active = true;
    Kit.whole(this);
    Light.warm(this);
    books.onChange = this::changed;
    jackets.ear = this;
    jackets.open(true);
    fill();
    ready(this::fresh);
    if (!p.getBoolean("aula", false)) {
      p.edit().putBoolean("aula", true).apply();
      main.postDelayed(() -> {
        if (active && k.open.isEmpty()) lesson();
      }, 450);
    }
    entered();
  }

  protected void onPause() {
    active = false;
    if (books.onChange != null) books.onChange = null;
    jackets.open(false);
    books.keep();
    super.onPause();
  }

  protected void onDestroy() {
    main.removeCallbacksAndMessages(null);
    k.closeAll();
    super.onDestroy();
  }

  public void onTrimMemory(int level) {
    super.onTrimMemory(level);
    if (level >= TRIM_MEMORY_BACKGROUND) jackets.light();
  }

  public void onWindowFocusChanged(boolean yes) {
    super.onWindowFocusChanged(yes);
    if (yes) Kit.whole(this);
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    page();
  }

  public void onBackPressed() {
    if (!search.isEmpty()) {
      search = "";
      fill();
    } else if (in != null) {
      in = null;
      fill();
    } else super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (key == KeyEvent.KEYCODE_MENU && e.getRepeatCount() == 0) {
      if (k.open.isEmpty()) options();
      else k.closeAll();
      return true;
    }
    return super.onKeyDown(key, e);
  }

  static boolean online(Context c) {
    NetworkInfo n = ((ConnectivityManager) c.getSystemService(CONNECTIVITY_SERVICE)).getActiveNetworkInfo();
    return n != null && n.isConnected();
  }

  /** Now and then it looks by itself for what is new. */
  private void fresh() {
    long now = System.currentTimeMillis();
    if (now - p.getLong("olhou", 0) > 3 * 60000 && allowed()) {
      p.edit().putLong("olhou", now).apply();
      books.look(null);
    }
    if (now - p.getLong("visto", 0) > 10 * 60000 && online(this)) books.refresh(null);
  }

  private boolean allowed() {
    return Build.VERSION.SDK_INT < 23 || checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED;
  }

  // ---- The screen ----------------------------------------------------------------------------------------------------------

  private void page() {
    all.removeAllViews();
    spines.clear();
    lines.clear();
    all.setBackgroundColor(0xff0a1018);
    boolean narrow = k.width() < 420;
    side = narrow ? 16 : 24;
    gap = narrow ? 14 : 18;
    columns = Math.max(2, Math.min(7, Math.round((k.width() - 2 * side + gap) / (narrow ? 130f : 178f))));
    LinearLayout l = k.col(), top = k.pad(k.row(), narrow ? 6 : 14, 10, narrow ? 8 : 16, 4);
    k.add(top, k.icon("back", T.s("Back"), this::onBackPressed), 46, 46);
    k.gap(top, 4);
    k.add(top, k.title(T.s("Books"), 27), -2, -2);
    k.gap(top, 14);
    state = k.one(k.text("", 13, Ink.MUTED));
    state.setGravity(Gravity.RIGHT);
    k.add(top, state, 0, -2, 1);
    k.gap(top, 6);
    k.add(top, k.icon("search", T.s("Search"), this::search), 46, 46);
    k.add(top, k.icon("plus", T.s("Add books"), this::more), 46, 46);
    k.add(top, k.icon("more", T.s("More options"), this::options), 46, 46);
    k.put(l, top);
    list = new ListView(this);
    list.setDivider(null);
    list.setCacheColorHint(0);
    list.setSelector(new android.graphics.drawable.ColorDrawable(0));
    list.setItemsCanFocus(true);
    list.setVerticalFadingEdgeEnabled(false);
    list.setVerticalScrollBarEnabled(false);
    list.setOnScrollListener(new AbsListView.OnScrollListener() {
      public void onScrollStateChanged(AbsListView v, int state) {
        if (state == SCROLL_STATE_IDLE) covers();
      }

      public void onScroll(AbsListView v, int first, int many, int of) {
        Calm.moving();
      }
    });
    head = k.col();
    head.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
    list.addHeaderView(head, null, false);
    View end = new View(this);
    end.setLayoutParams(new AbsListView.LayoutParams(-1, k.dp(26)));
    list.addFooterView(end, null, false);
    list.setAdapter(rows = new Rows());
    k.add(l, list, -1, 0, 1);
    all.addView(l, new FrameLayout.LayoutParams(-1, -1));
    Kit.whole(this);
    Light.warm(this);
    fill();
  }

  /** What changes while a book comes is only its place on the shelf. */
  private void changed() {
    if (!active) return;
    if (books.bringing() && !shape().equals(shaped)) {
      fill();
      return;
    }
    if (books.bringing()) {
      for (Spine s : spines) if (s.b != null) s.again();
      told();
      return;
    }
    fill();
  }

  private String shaped = "";

  /** What the shelf has, in a word: to know if it is another one. */
  private String shape() {
    int n = 0, here = 0;
    for (Book b : books.shown()) {
      n++;
      if (b.here()) here++;
    }
    return n + "/" + here;
  }

  private void told() {
    if (state == null) return;
    state.setText(!books.ready() ? T.s("Opening the library…") : books.asking() ? Lender.solving() ? T.s("MEGA asked for a sum…") : T.s("Looking in MEGA…") : "");
  }

  public void came(String id) {
    if (!active) return;
    for (Spine s : spines) if (s.b != null && s.b.id.equals(id)) s.again();
    for (Line l : lines) l.came(id);
    if (big != null && id.equals(big.getTag())) face();
  }

  // ---- Which books --------------------------------------------------------------------------------------------------------------

  private boolean passes(Book b) {
    if (which == READING) return b.read > 0 && !b.ended;
    if (which == NEW) return b.read == 0 && !b.ended;
    if (which == LOVED) return b.loved;
    if (which == HERE) return b.here();
    if (which == DONE) return b.ended;
    return true;
  }

  private final Map<String, String> folds = new HashMap<>();

  /** Without accents and in small letters. Many books have the same author, and are in the same folder. */
  private String fold(String s) {
    String f = folds.get(s);
    if (f == null) folds.put(s, f = ArchiveIndex.norm(s));
    return f;
  }

  private static String key(int kind, Book b) {
    return kind == AUTHORS ? b.who() : kind == SERIES ? b.series : b.folder();
  }

  private List<Book> shown() {
    boolean groups = in == null && search.isEmpty() && kind != BOOKS;
    int how = kind == SERIES && search.isEmpty() ? 9 : !groups ? order : kind == AUTHORS ? AUTHOR : TITLE;
    String[] words = ArchiveIndex.norm(search).trim().split("\\s+");
    String group = in == null ? null : fold(in);
    List<Book> l = new ArrayList<>();
    for (Book b : books.inOrder(how == AUTHOR)) {
      if (!search.isEmpty()) {
        boolean yes = true;
        for (String w : words) yes &= b.words().contains(w);
        if (yes) l.add(b);
      } else if (group != null ? fold(key(kind, b)).equals(group) : kind != BOOKS || passes(b)) l.add(b);
    }
    if (how == 9) Collections.sort(l, (a, b) -> Float.compare(a.number, b.number));
    if (how != RECENT) return l;
    long[] when = new long[l.size()];
    boolean[] alone = new boolean[l.size()];
    for (int i = 0; i < when.length; i++) {
      Book b = l.get(i);
      alone[i] = b.read > 0;
      when[i] = Math.max(b.read, b.added);
    }
    return Row.late(l, when, alone);
  }

  private void fill() {
    if (rows == null) return;
    long since = System.nanoTime();
    shaped = shape();
    told();
    head.removeAllViews();
    big = null;
    List<Book> l = shown();
    boolean first = search.isEmpty() && in == null;
    if (first) {
      Book last = books.latest();
      if (last != null) {
        k.put(head, k.pad(door(last), side, 8, side, 10));
      }
      kinds();
    } else {
      LinearLayout r = k.pad(k.row(), side, 10, side, 12);
      k.add(r, k.most(k.title(!search.isEmpty() ? T.s("Searching for “{0}”", search) : in.isEmpty() ? T.s("Without a name") : in, 22), 2), 0, -2, 1);
      k.gap(r, 10);
      if (!search.isEmpty())
        k.add(r, k.button(T.s("Clear"), Kit.SECOND, () -> {
          search = "";
          fill();
        }), -2, 44);
      else k.add(r, k.text(many(l.size()), 14, Ink.MUTED), -2, -2);
      k.put(head, r);
    }
    boolean groups = first && kind != BOOKS;
    if (groups) rows.groups(l);
    else rows.books(l);
    if (l.isEmpty() && books.ready()) nothing(first);
    main.removeCallbacks(cover);
    main.postDelayed(cover, 500);
    Books.took("arrumada", l.size(), since);
  }

  static String many(int n) {
    return n == 1 ? T.s("1 book") : T.s("{0} books", n);
  }

  /** How far the line of the filters went to the side. */
  private int shift;

  private void kinds() {
    HorizontalScrollView h = new HorizontalScrollView(this);
    h.setHorizontalScrollBarEnabled(false);
    h.setClipToPadding(false);
    k.pad(h, side, 6, side, 0);
    h.addView(k.tabs(KINDS, null, kind, n -> {
      kind = n;
      p.edit().putInt("estante", n).apply();
      fill();
    }));
    k.put(head, h);
    if (kind != BOOKS) {
      k.gap(head, 12);
      return;
    }
    LinearLayout r = k.pad(k.row(), side, 12, side, 14);
    HorizontalScrollView along = new HorizontalScrollView(this);
    along.setHorizontalScrollBarEnabled(false);
    LinearLayout chips = k.row();
    View[] on = new View[1];
    for (int i = 0; i < WHICH.length; i++) {
      final int n = i;
      if (i > 0) k.gap(chips, 8);
      View c = k.chip(WHICH[i], i == which, () -> {
        which = n;
        shift = along.getScrollX();
        p.edit().putInt("quais", n).apply();
        fill();
      });
      if (i == which) on[0] = c;
      k.add(chips, c, -2, 40);
    }
    along.addView(chips);
    along.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
      public void onLayoutChange(View v, int a, int b, int c, int d, int e, int f, int g, int h) {
        // Where they were, and with the chosen one in sight.
        along.removeOnLayoutChangeListener(this);
        int w = along.getWidth(), x = Math.max(shift, on[0].getRight() - w);
        along.scrollTo(Math.min(x, on[0].getLeft()), 0);
      }
    });
    k.add(r, along, 0, -2, 1);
    k.gap(r, 10);
    k.add(r, k.icon("sort", T.s("Order: {0}", ORDERS[order]), this::orders), 44, 44);
    k.put(head, r);
  }

  private void orders() {
    k.choose(T.s("Order of the books"), Arrays.asList(ORDERS), order, n -> {
      order = n;
      p.edit().putInt("ordem", n).apply();
      fill();
    });
  }

  private ImageView big;

  /** The one that he is reading, large. */
  private View door(final Book b) {
    LinearLayout out = k.col(), c = k.pad(k.row(), 14, 14);
    c.setBackground(Ink.touch(k.density, 0xff142030, 16, 0xff2a3a4e));
    big = new ImageView(this);
    big.setTag(b.id);
    big.setScaleType(ImageView.ScaleType.FIT_XY);
    int w = k.land() ? 92 : 112;
    k.add(c, big, w, Math.round(w * Spine.TALL));
    face();
    k.gap(c, 18);
    LinearLayout copy = k.col();
    TextView tag = k.pad(k.strong(T.s("KEEP READING"), 10.5f, 0xff101823), 9, 4);
    tag.setBackground(Ink.box(k.density, Ink.LIME, 6, 0));
    k.add(copy, tag, -2, -2);
    k.gap(copy, 10);
    k.put(copy, k.most(k.title(b.title, 21), 2));
    if (!b.author.isEmpty()) {
      k.gap(copy, 4);
      k.put(copy, k.one(k.text(b.author, 14, Ink.MUTED)));
    }
    k.gap(copy, 12);
    k.add(copy, new Bar(b.done / 10000f), -1, 5);
    k.gap(copy, 7);
    k.put(copy, k.text(T.s("{0}% read", Math.max(1, b.done / 100)), 13, Ink.MUTED));
    k.add(c, copy, 0, -2, 1);
    c.setContentDescription(T.s("Keep reading {0}", b.title));
    k.act(c, () -> tapped(b));
    k.put(out, c);
    return out;
  }

  private void face() {
    Book b = big == null ? null : books.get((String) big.getTag());
    if (b == null) return;
    int w = k.dp(k.land() ? 92 : 112);
    Bitmap x = jackets.get(b, w, Math.round(w * Spine.TALL));
    if (x != null) big.setImageBitmap(x);
  }

  /** How much was read. */
  private final class Bar extends View {
    private final float much;
    private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

    Bar(float much) {
      super(Cabinet.this);
      this.much = much;
    }

    protected void onDraw(Canvas c) {
      float h = getHeight(), w = getWidth();
      RectF r = new RectF(0, 0, w, h);
      q.setColor(0xff2a3a4e);
      c.drawRoundRect(r, h / 2, h / 2, q);
      r.right = Math.max(h, w * much);
      q.setColor(Ink.LIME);
      c.drawRoundRect(r, h / 2, h / 2, q);
    }
  }

  /** No book: why, and what to do. */
  private void nothing(boolean first) {
    LinearLayout c = k.pad(k.col(), side + 10, 34, side + 10, 10);
    c.setGravity(Gravity.CENTER_HORIZONTAL);
    boolean any = !books.shown().isEmpty();
    String say = !search.isEmpty() ? T.s("No book with these words in its name.") : any ? which == LOVED ? T.s("Hold a book and choose Favorite to have it here.") : T.s("No book here.") : books.asking() ? T.s("Looking for your books in MEGA. The first time takes a little.") : T.s("No books here yet. They come from your MEGA, from the memory card or from the phone.");
    TextView t = k.text(say, 16, Ink.MUTED);
    t.setGravity(Gravity.CENTER);
    k.put(c, t);
    if (!any && first && search.isEmpty()) {
      k.gap(c, 18);
      k.add(c, k.button(T.s("Add books"), "plus", Kit.MAIN, this::more), -2, 50);
    }
    k.put(head, c);
  }

  // ---- The rows ----------------------------------------------------------------------------------------------------------------------

  private static final class Group {
    String name;
    final List<Book> books = new ArrayList<>();
  }

  private final class Rows extends BaseAdapter {
    private List<Book> books = new ArrayList<>();
    private List<Group> groups;

    void books(List<Book> l) {
      books = l;
      groups = null;
      notifyDataSetChanged();
      list.setFastScrollEnabled(getCount() > 24);
    }

    void groups(List<Book> l) {
      Map<String, Group> m = new LinkedHashMap<>();
      for (Book b : l) {
        String name = key(kind, b);
        if (name.isEmpty() && kind == SERIES) continue;
        String k = fold(name);
        Group g = m.get(k);
        if (g == null) {
          m.put(k, g = new Group());
          g.name = name;
        }
        g.books.add(b);
      }
      groups = new ArrayList<>(m.values());
      final Map<Group, String> names = new IdentityHashMap<>();
      // Without a name, the last one: after every letter of ours.
      for (Group g : groups) names.put(g, g.name.isEmpty() ? "\u9fa5" : kind == AUTHORS ? g.books.get(0).surname() : fold(g.name));
      Collections.sort(groups, (a, b) -> ArchiveIndex.order(names.get(a), names.get(b)));
      books = l;
      notifyDataSetChanged();
      list.setFastScrollEnabled(getCount() > 24);
      if (kind == SERIES && groups.isEmpty() && !l.isEmpty()) {
        TextView t = k.pad(k.text(T.s("No book here says that it is of a series."), 15, Ink.MUTED), side, 26, side, 0);
        t.setGravity(Gravity.CENTER);
        k.put(head, t);
      }
    }

    public int getCount() {
      return groups != null ? groups.size() : (books.size() + columns - 1) / columns;
    }

    public Object getItem(int i) {
      return i;
    }

    public long getItemId(int i) {
      return i;
    }

    public boolean areAllItemsEnabled() {
      return false;
    }

    public boolean isEnabled(int i) {
      return false; // Each book answers for itself.
    }

    public int getViewTypeCount() {
      return 2;
    }

    public int getItemViewType(int i) {
      return groups != null ? 1 : 0;
    }

    public View getView(int i, View old, ViewGroup parent) {
      if (groups != null) return group(groups.get(i), old);
      LinearLayout r = (LinearLayout) old;
      if (r == null) {
        r = k.pad(k.row(), side, 0, side, 16);
        r.setGravity(Gravity.TOP);
        for (int c = 0; c < columns; c++) {
          if (c > 0) k.gap(r, gap);
          Spine s = new Spine(Cabinet.this);
          spines.add(s);
          k.add(r, s, 0, -2, 1);
        }
      }
      int at = i * columns;
      for (int c = 0; c < r.getChildCount(); c++)
        if (r.getChildAt(c) instanceof Spine) {
          ((Spine) r.getChildAt(c)).set(at < books.size() ? books.get(at) : null);
          at++;
        }
      return r;
    }

    private View group(Group g, View old) {
      Line l = old == null ? new Line() : (Line) old.getTag();
      l.is(g);
      return l.all;
    }
  }

  /** A line of the authors, of the series and of the folders: the first covers, the name, and how many books there are in it. */
  private final class Line {
    private static final int WIDE = 40;
    final LinearLayout all = k.pad(k.row(), side, 9, side, 9);
    private final ImageView[] faces = new ImageView[3];
    private final TextView name = k.most(k.strong("", 16, Ink.TEXT), 2), much = k.text("", 13, Ink.MUTED);
    private Group g;

    Line() {
      LinearLayout three = k.row();
      for (int i = 0; i < faces.length; i++) {
        if (i > 0) k.gap(three, 5);
        faces[i] = new ImageView(Cabinet.this);
        faces[i].setScaleType(ImageView.ScaleType.FIT_XY);
        k.add(three, faces[i], WIDE, Math.round(WIDE * Spine.TALL));
      }
      k.add(all, three, -2, -2);
      k.gap(all, 16);
      LinearLayout copy = k.col();
      k.put(copy, name);
      k.gap(copy, 4);
      k.put(copy, much);
      k.add(all, copy, 0, -2, 1);
      ImageView go = new ImageView(Cabinet.this);
      go.setImageDrawable(k.glyph("next", 18, Ink.DIM));
      k.add(all, go, 20, 20);
      all.setBackground(Ink.touch(k.density, 0x000a1018, 0, 0));
      k.act(all, () -> {
        in = g.name;
        fill();
        list.setSelection(0);
      });
      all.setTag(this);
      lines.add(this);
    }

    void is(Group g) {
      this.g = g;
      name.setText(g.name.isEmpty() ? kind == AUTHORS ? T.s("Author not known") : T.s("Without a folder") : g.name);
      much.setText(many(g.books.size()));
      all.setContentDescription(g.name + ". " + many(g.books.size()));
      for (int i = 0; i < faces.length; i++) face(i);
    }

    private void face(int i) {
      ImageView v = faces[i];
      boolean any = i < g.books.size();
      Bitmap b = any ? jackets.get(g.books.get(i), k.dp(WIDE), k.dp(WIDE * Spine.TALL)) : null;
      v.setImageBitmap(b);
      v.setBackgroundColor(any && b == null ? Ink.RAISED : 0);
    }

    /** The cover of one of them came. */
    void came(String id) {
      for (int i = 0; i < faces.length && i < g.books.size(); i++) if (g.books.get(i).id.equals(id)) face(i);
    }
  }

  private final List<Line> lines = new ArrayList<>();

  private final Runnable cover = this::covers;

  /** The covers of the ones on the screen come first. */
  private void covers() {
    if (!active || !books.ready()) return;
    List<Book> first = new ArrayList<>(), rest = new ArrayList<>();
    for (Spine s : spines) if (s.b != null && s.isShown() && s.getGlobalVisibleRect(new Rect())) first.add(s.b);
    // Like the covers of the comics: only through Wi-Fi. This tablet also takes a chip, and its data cost money.
    boolean near = online(this) && Lender.free(this), far = near && !Thrift.quiet(this);
    // From the ones on the screen on, and not all of them: with thousands of books, it would never end.
    int at = rows.groups != null ? 0 : Math.max(0, list.getFirstVisiblePosition() - 1) * columns;
    for (int i = at, n = rows.books.size(); i < n && rest.size() < 240; i++) if (rows.books.get(i).here() || far) rest.add(rows.books.get(i));
    if (!near) for (Iterator<Book> i = first.iterator(); i.hasNext(); ) if (!i.next().here()) i.remove();
    jackets.look(first, rest);
  }

  // ---- One book -----------------------------------------------------------------------------------------------------------------------------

  void tapped(final Book b) {
    if (!b.shut.isEmpty()) {
      Kit.Sheet s = k.sheet(b.title);
      s.say(Opening.words(b.shut));
      s.go(T.s("OK"), null, Kit.MAIN, () -> {});
      s.go(T.s("Try again"), "again", Kit.SECOND, () -> {
        b.shut = "";
        b.looked = 0;
        books.save(b);
        tapped(b);
      });
      s.show();
      return;
    }
    if (b.path != null && !new File(b.path).isFile()) {
      b.path = null;
      books.save(b);
      if (b.loan == null) {
        k.confirm(T.s("The book is not in its place"), T.s("Check that the memory card is in. If the file went to another folder, look for books again."), T.s("Look again"), this::look);
        return;
      }
    }
    if (b.here()) {
      waits = null;
      read(b);
      return;
    }
    if (books.percent(b) >= 0) {
      Kit.Sheet s = k.sheet(b.title);
      s.say(T.s("It is coming from your MEGA, and opens by itself when it gets here."));
      s.go(T.s("Go on"), null, Kit.MAIN, () -> waits = b.id);
      s.go(T.s("Stop"), null, Kit.DANGER, () -> books.stop(b));
      s.show();
      return;
    }
    if (b.loan == null) return;
    if (!online(this)) {
      k.confirm(T.s("This book is only in MEGA"), T.s("Without internet it does not come. The ones without the little cloud are on the tablet, and open at any time."), T.s("OK"), () -> {});
      return;
    }
    paid(b, () -> come(b));
  }

  /** Through the chip, a large book is only brought when he knows it: that data costs money. */
  private void paid(Book b, Runnable then) {
    if (Lender.free(this) || b.loan.size < 3 << 20) then.run();
    else k.confirm(b.title, T.s("This book has {0}, and the tablet is not on Wi-Fi now: it would come through the mobile internet.", much(b.loan.size)), T.s("Bring it"), then);
  }

  /** It comes, and opens by itself. */
  private void come(final Book b) {
    waits = b.id;
    books.bring(b, (n, bad) -> {
      if (bad != null) {
        if (active && k.open.isEmpty()) k.confirm(T.s("The book did not come"), "room".equals(bad.getMessage()) ? T.s("There is no more room, on the tablet or on the card.") : Lender.trouble(bad), T.s("Try again"), () -> tapped(b));
        else k.toast(T.s("The book did not come"));
        return;
      }
      // Only if he is still waiting for it, and not for another one.
      if (active && b.id.equals(waits) && k.open.isEmpty()) read(b);
    });
  }

  private boolean leaving;

  private void read(Book b) {
    if (leaving) return;
    leaving = true;
    main.postDelayed(() -> leaving = false, 900);
    waits = null;
    startActivity(new Intent(this, Study.class).putExtra(Study.BOOK, b.id));
    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
  }

  static String much(long n) {
    return n >= 1 << 30 ? String.format(T.locale, "%.1f GB", n / 1073741824f) : n >= 1 << 20 ? String.format(T.locale, "%.1f MB", n / 1048576f) : Math.max(1, n >> 10) + " KB";
  }

  void about(final Book b) {
    Kit.Sheet s = k.sheet(b.title);
    LinearLayout r = k.row();
    ImageView face = new ImageView(this);
    face.setScaleType(ImageView.ScaleType.FIT_XY);
    int w = 104;
    Bitmap x = jackets.get(b, k.dp(w), k.dp(w * Spine.TALL));
    if (x == null) dress(face, b, k.dp(w), k.dp(w * Spine.TALL), 14);
    else face.setImageBitmap(x);
    k.add(r, face, w, Math.round(w * Spine.TALL));
    k.gap(r, 16);
    StringBuilder t = new StringBuilder();
    if (!b.author.isEmpty()) t.append(b.author).append('\n');
    if (!b.series.isEmpty()) t.append(b.series).append(b.number > 0 ? "  ·  " + (b.number == (int) b.number ? String.valueOf((int) b.number) : String.valueOf(b.number)) : "").append('\n');
    t.append(Kind.ending(b.file).toUpperCase(Locale.US)).append("   ·   ").append(much(b.size)).append('\n');
    t.append(b.ended ? T.s("Read~4") : b.read > 0 ? T.s("{0}% read", Math.max(1, b.done / 100)) : T.s("Not started~2")).append('\n');
    t.append(b.here() ? b.ours ? T.s("On the tablet, and in your MEGA") : T.s("On the tablet") : T.s("Only in your MEGA"));
    TextView info = k.text(t, 14.5f, Ink.MUTED);
    info.setLineSpacing(0, 1.25f);
    k.add(r, info, 0, -2, 1);
    k.put(s.body, r);
    k.gap(s.body, 4);
    s.say(b.place + (b.place.startsWith("/") ? "/" : " / ") + b.file);
    s.go(b.read > 0 && !b.ended ? T.s("Continue") : T.s("Read"), "play", Kit.MAIN, () -> tapped(b));
    s.go(b.loved ? T.s("Remove from favorites") : T.s("Favorite"), "heart", Kit.SECOND, () -> {
      b.loved = !b.loved;
      books.save(b);
      fill();
    });
    s.go(b.ended ? T.s("Mark as not read") : T.s("Mark as read~3"), "check", Kit.SECOND, () -> {
      b.ended = !b.ended;
      if (!b.ended) b.done = Math.min(b.done, 9900);
      books.save(b);
      fill();
    });
    if (!b.here() && b.loan != null && books.percent(b) < 0) s.go(T.s("Bring to the tablet, to read without internet"), "tablet", Kit.SECOND, () -> paid(b, () -> books.bring(b, (n, bad) -> {
      if (bad != null) k.toast(Lender.trouble(bad));
    })));
    if (b.ours && b.here()) s.go(T.s("Take off the tablet, and leave in MEGA"), "cloud", Kit.SECOND, () -> books.drop(b));
    s.go(T.s("Take off the shelf"), "trash", Kit.DANGER, () -> k.confirm(T.s("Take off the shelf?"), b.ours ? T.s("The copy that came to the tablet leaves with it. In MEGA nothing changes, and it can come back in More options.") : T.s("The file stays where it is, and the book can come back in More options."), T.s("Take it off"), () -> books.hide(b)));
    s.show();
  }

  /** The cover, as soon as it was read from the file. */
  private void dress(final ImageView face, final Book b, final int w, final int h, final int tries) {
    Bitmap x = jackets.get(b, w, h);
    if (x == null && tries > 0) main.postDelayed(() -> dress(face, b, w, h, tries - 1), 60);
    else face.setImageBitmap(x != null ? x : Jackets.made(this, b.title, b.author, w, h));
  }

  // ---- Looking for books ---------------------------------------------------------------------------------------------------------------------------

  private void search() {
    k.ask(T.s("Search"), T.s("Title, author or series"), search, T.s("Search"), s -> {
      search = s;
      fill();
      list.setSelection(0);
    });
  }

  private void more() {
    Kit.Sheet s = k.sheet(T.s("Add books"));
    s.go(T.s("From my MEGA"), "cloud", Kit.MAIN, this::mega);
    s.go(T.s("Look on the tablet and on the card"), "card", Kit.SECOND, this::look);
    s.go(T.s("From a MEGA link"), "link", Kit.SECOND, this::link);
    s.go(T.s("From the phone, by Bluetooth"), "tablet", Kit.SECOND, this::phone);
    int n = books.others.size() + books.loose.size();
    if (n > 0) s.go(T.s("PDFs and texts of other folders: {0}", n), "file", Kit.SECOND, this::others);
    s.say(T.s("EPUB, MOBI, AZW3, PDF and TXT open here. EPUB and MOBI show wherever they are; a PDF or a TXT shows by itself when its folder is of books."));
    s.show();
  }

  void look() {
    if (!allowed()) {
      requestPermissions(new String[] {android.Manifest.permission.READ_EXTERNAL_STORAGE}, 7);
      return;
    }
    k.toast(T.s("Going through the folders…"));
    books.look((n, bad) -> {
      if (active) k.toast(n == 0 ? T.s("Nothing new on the tablet or on the card") : n == 1 ? T.s("1 new book on the shelf") : T.s("{0} new books on the shelf", n));
    });
  }

  public void onRequestPermissionsResult(int what, String[] names, int[] given) {
    if (what == 7 && given.length > 0 && given[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) look();
  }

  private void phone() {
    Kit.Sheet s = k.sheet(T.s("From the phone, by Bluetooth"));
    s.say(T.s("1. On the phone, open the files, choose the book and tap Share, Bluetooth.\n2. Choose the tablet, and accept the file here.\n3. Come back to this screen and tap the button below."));
    s.go(T.s("I sent it: look for books"), "search", Kit.MAIN, this::look);
    s.show();
  }

  /** The ones that could be anything: he says which are books. */
  /** A folder with files that could be books. */
  private static final class Drawer {
    final String place;
    final List<Object> files = new ArrayList<>();
    /** He wants all of it, and what comes later. */
    boolean whole;

    Drawer(String place) {
      this.place = place;
    }

    static void put(Map<String, Drawer> all, String place, Object file) {
      Drawer d = all.get(place);
      if (d == null) all.put(place, d = new Drawer(place));
      d.files.add(file);
    }

    /** The last of the folders. */
    String name() {
      String s = place.replaceAll("[ /]+$", "");
      return s.substring(s.lastIndexOf('/') + 1).trim();
    }
  }

  private static String called(Object file) {
    return file instanceof File ? ((File) file).getName() : ((Lender.Loan) file).name;
  }

  private void others() {
    Map<String, Drawer> places = new HashMap<>();
    for (File f : books.loose) Drawer.put(places, String.valueOf(f.getParent()), f);
    for (Lender.Loan x : books.others) Drawer.put(places, x.place, x);
    final List<Object> l = new ArrayList<>();
    final Map<Object, Drawer> of = new IdentityHashMap<>();
    for (Row.Spot<Drawer> d : Row.sort(places.values(), (Drawer x) -> x.place)) {
      if (d.x.files.size() > 1) l.add(d.x);
      for (Row.Spot<Object> f : Row.sort(d.x.files, Cabinet::called)) {
        l.add(f.x);
        of.put(f.x, d.x);
      }
    }
    final Set<Object> on = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
    Kit.Sheet s = k.sheet(T.s("Which ones are books?")).wide(620);
    TextView[] go = new TextView[1];
    s.say(T.s("They are in folders that do not say it. Choose the whole folder, or only the ones that you want on the shelf of books."));
    go[0] = s.stay(T.s("Choose some"), "check", Kit.MAIN, () -> {
      if (on.isEmpty()) return;
      s.close();
      List<Lender.Loan> far = new ArrayList<>();
      List<File> near = new ArrayList<>();
      Set<String> whole = new HashSet<>();
      for (Object o : on) {
        if (o instanceof File) near.add((File) o);
        else far.add((Lender.Loan) o);
        if (of.get(o).whole) whole.add(of.get(o).place);
      }
      books.choose(far, near, whole);
      fill();
      k.toast(on.size() == 1 ? T.s("1 new book on the shelf") : T.s("{0} new books on the shelf", on.size()));
    });
    s.rows(l.size(), (i, old) -> {
      final Object o = l.get(i);
      final Drawer d = o instanceof Drawer ? (Drawer) o : null, in = of.get(o);
      final boolean yes = d != null ? d.whole : on.contains(o);
      LinearLayout r = k.pad(k.row(), d == null && in.files.size() > 1 ? 24 : 4, d == null ? 9 : 14, 4, d == null ? 9 : 6);
      ImageView v = new ImageView(this);
      v.setImageDrawable(k.glyph(yes ? "check" : d != null ? "folder" : o instanceof File ? "card" : "cloud", 20, yes ? Ink.LIME : d != null ? Ink.TEXT : Ink.DIM));
      k.add(r, v, 24, 24);
      k.gap(r, 12);
      LinearLayout copy = k.col();
      if (d != null) {
        k.put(copy, k.most(k.strong(d.name(), 16, yes ? Ink.LIME : Ink.TEXT), 2));
        k.gap(copy, 2);
        k.put(copy, k.most(k.text(yes ? T.s("The whole folder, and what comes to it later") : T.s("{0} files. Touch here for the whole folder.", d.files.size()), 13, Ink.MUTED), 2));
        k.gap(copy, 2);
        k.put(copy, k.one(k.text(d.place, 12.5f, Ink.DIM)));
      } else {
        k.put(copy, k.most(k.text(called(o), 15, yes ? Ink.LIME : Ink.TEXT), 2));
        k.gap(copy, 2);
        k.put(copy, k.one(k.text(in.files.size() > 1 ? much(o instanceof File ? ((File) o).length() : ((Lender.Loan) o).size) : in.place, 12.5f, Ink.DIM)));
      }
      k.add(r, copy, 0, -2, 1);
      r.setBackground(Ink.touch(k.density, 0x00101010, 8, 0));
      k.act(r, () -> {
        if (d != null) {
          d.whole = !d.whole;
          if (d.whole) on.addAll(d.files);
          else for (Object f : d.files) on.remove(f);
        } else if (on.remove(o)) in.whole = false;
        else on.add(o);
        go[0].setText(on.isEmpty() ? T.s("Choose some") : T.s("Put on the shelf: {0}", on.size()));
        s.again();
      });
      return r;
    });
    s.show();
  }

  // ---- From MEGA ----------------------------------------------------------------------------------------------------------------------------------------

  /** He went to sign in: with the account open, he comes back to the books. */
  private boolean entering;

  private void entered() {
    if (!entering) return;
    entering = false;
    books.disk.execute(() -> {
      if (Lender.open(this)) main.post(() -> {
        if (active) seek();
      });
    });
  }

  private void mega() {
    books.disk.execute(() -> {
      final boolean open = Lender.open(this);
      final String who = Lender.who(this);
      final int links = Lender.given(this);
      main.post(() -> {
        if (isFinishing()) return;
        if (open || links > 0) {
          Kit.Sheet s = k.sheet(T.s("Your books in MEGA"));
          s.say(open ? T.s("The account {0} is the same of the comics. The books show wherever they are in it.", who) : T.s("The books come from the links that you gave."));
          s.go(T.s("Look for new ones now"), "sync", Kit.MAIN, this::seek);
          if (!open) s.go(T.s("Sign in to MEGA"), "lock", Kit.SECOND, this::enter);
          if (links > 0) s.go(T.s("Forget the links that I gave here"), "trash", Kit.DANGER, () -> k.confirm(T.s("Forget the links?"), T.s("The books that came only from them leave the shelf. In MEGA nothing changes."), T.s("Forget"), Kit.DANGER, () -> books.disk.execute(() -> {
            try {
              Lender.forget(this);
            } catch (Exception e) {
              android.util.Log.w("duo", "links", e);
            }
            main.post(this::seek);
          })));
          s.show();
          return;
        }
        Kit.Sheet s = k.sheet(T.s("From my MEGA"));
        s.say(T.s("Sign in once with the email and the password of your MEGA, the same way as for the comics. Then the books show here by themselves. Nothing there is changed."));
        s.go(T.s("Sign in to MEGA"), "lock", Kit.MAIN, this::enter);
        s.go(T.s("From a MEGA link"), "link", Kit.SECOND, this::link);
        s.show();
      });
    });
  }

  private void enter() {
    entering = true;
    startActivity(new Intent().setClassName(this, "os.cloudpanels.reader.Home").putExtra("destino", "mega").putExtra("volta", true));
  }

  private void seek() {
    if (!online(this)) {
      k.toast(T.s("The tablet is without internet now."));
      return;
    }
    books.refresh((n, bad) -> {
      if (!active) return;
      if (bad != null) {
        k.confirm(T.s("MEGA did not answer"), Lender.trouble(bad), T.s("Try again"), this::seek);
        return;
      }
      int all = 0;
      for (Book b : books.shown()) if (b.loan != null) all++;
      k.toast(n > 0 ? n == 1 ? T.s("1 new book on the shelf") : T.s("{0} new books on the shelf", n) : all == 0 ? T.s("No books found in your MEGA") : T.s("Nothing new: {0} in MEGA", many(all)));
    });
  }

  private void link() {
    Kit.Sheet s = k.sheet(T.s("From a MEGA link"));
    EditText v = k.field("https://mega.nz/folder/…", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 600);
    v.setSingleLine();
    s.say(T.s("The link of a book or of a folder of books, with the key that comes after the #. It stays locked on this tablet."));
    k.put(s.body, v);
    Runnable ok = () -> {
      final String uri = v.getText().toString().trim();
      if (uri.isEmpty()) return;
      s.close();
      k.toast(T.s("Looking in MEGA…"));
      new Thread("link de livros") {
        public void run() {
          List<Lender.Loan> l = null;
          Throwable bad = null;
          try {
            l = Lender.add(Cabinet.this, uri);
          } catch (Throwable e) {
            bad = e;
          }
          final List<Lender.Loan> got = l;
          final Throwable why = bad;
          main.post(() -> {
            if (isFinishing()) return;
            if (why != null) {
              k.confirm(T.s("The link did not open"), Lender.trouble(why), T.s("OK"), () -> {});
              return;
            }
            int n = got.isEmpty() ? 0 : books.linked(got);
            k.toast(got.isEmpty() ? T.s("No books in this link") : n == 1 ? T.s("1 new book on the shelf") : T.s("{0} new books on the shelf", n));
            fill();
          });
        }
      }.start();
    };
    k.enter(v, ok);
    s.stay(T.s("Open"), null, Kit.MAIN, ok);
    s.show();
    k.keyboard(v);
  }

  /** A file that another app gave: from the files of the tablet, or that has just come by Bluetooth. */
  private void given(final Uri u) {
    if ("file".equals(u.getScheme()) && u.getPath() != null) {
      File f = new File(u.getPath());
      if (f.isFile()) tapped(books.add(f));
      else k.toast(T.s("The file is no longer in its place."));
      return;
    }
    new Thread("livro de outro app") {
      public void run() {
        File to = null;
        try (InputStream in = getContentResolver().openInputStream(u)) {
          File dir = books.place(1 << 20);
          String name = String.valueOf(u.getLastPathSegment()).replaceAll(".*[/:]", "").replaceAll("[^\\p{L}\\p{N} ._()\\[\\]-]", " ").trim();
          if (Kind.of(name) == Kind.NO) name = name + ".epub";
          to = new File(dir, name);
          try (FileOutputStream out = new FileOutputStream(to)) {
            byte[] b = new byte[32768];
            for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
          }
        } catch (Exception e) {
          to = null;
        }
        final File f = to;
        main.post(() -> {
          if (f == null) k.toast(T.s("The file did not open."));
          else tapped(books.add(f));
        });
      }
    }.start();
  }

  // ---- The rest --------------------------------------------------------------------------------------------------------------------------------------------------

  private void options() {
    Kit.Sheet s = k.sheet(T.s("Books"));
    s.go(T.s("Add books"), "plus", Kit.MAIN, this::more);
    s.go(T.s("How it works"), "play", Kit.SECOND, this::lesson);
    long much = books.much();
    if (much > 0) s.go(T.s("Books that came from MEGA: {0} on the tablet", much(much)), "tablet", Kit.SECOND, this::room);
    if (books.hidden() > 0) s.go(T.s("Bring back the ones I took off: {0}", books.hidden()), "again", Kit.SECOND, books::back);
    if (!books.shut.isEmpty())
      s.go(T.s("Files that do not open here: {0}", books.shut.size()), "lock", Kit.SECOND, () -> {
        Kit.Sheet x = k.sheet(T.s("Files that do not open here"));
        x.say(T.s("They are of kinds that only one app or one device opens, such as the KFX of the newest Kindles. The same books as EPUB, MOBI or AZW3 open here."));
        StringBuilder t = new StringBuilder();
        int n = 0;
        for (String name : books.shut) if (n++ < 40) t.append(t.length() > 0 ? "\n" : "").append(name);
        x.say(t);
        x.show();
      });
    s.go(T.s("Who made the letters"), "info", Kit.SECOND, this::credits);
    s.show();
  }

  private void room() {
    int n = 0;
    for (Book b : books.shown()) if (b.ours && b.ended) n++;
    final int read = n;
    Kit.Sheet s = k.sheet(T.s("Room on the tablet"));
    s.say(T.s("The books that you open come from MEGA to the tablet, to be read without internet. They take {0}. In MEGA they stay as they are.", much(books.much())));
    s.go(T.s("Leave them where they are"), null, Kit.MAIN, () -> {});
    if (read > 0) s.go(T.s("Take off the ones already read: {0}", read), "check", Kit.SECOND, () -> {
      for (Book b : books.shown()) if (b.ours && b.ended) books.drop(b);
    });
    s.go(T.s("Take all of them off the tablet"), "trash", Kit.DANGER, () -> {
      for (Book b : books.shown()) if (b.ours) books.drop(b);
    });
    s.show();
  }

  private void lesson() {
    Kit.Sheet s = k.sheet(T.s("Your books"));
    k.add(s.body, new Clip(k).show(Clip.BOOK, T.s("A finger turns the page of a book, and the letters grow")), Kit.FILL, k.land() ? 170 : 290);
    k.gap(s.body, 10);
    s.say(T.s("A place only for them, apart from the comics. The books of your MEGA show here by themselves, and so do the ones on the memory card."));
    s.say(T.s("Tap a cover to read. The ones with a little cloud come from MEGA first, and then stay on the tablet, to be read without internet."));
    s.say(T.s("Hold a cover to see more of the book. With a book open, tap the middle of the page to change the letters, the background and the light."));
    s.go(T.s("Start"), "reading", Kit.MAIN, () -> {});
    s.show();
  }

  private void credits() {
    Kit.Sheet s = k.sheet(T.s("Who made the letters"));
    s.say(T.s("The faces are free, made by many people who gave them to everybody. Here only the letters of our languages came, with names of their own."));
    s.say("Literata  ·  The Literata Project Authors  ·  OFL 1.1\nEB Garamond  ·  Georg Duffner, Octavio Pardo  ·  OFL 1.1\nBitter Pro  ·  Sol Matas, Huerta Tipográfica  ·  OFL 1.1\nAtkinson Hyperlegible  ·  Braille Institute  ·  OFL 1.1\nOpenDyslexic  ·  Abbie Gonzalez  ·  OFL 1.1");
    s.say(T.s("Where each word can be split at the end of a line comes from hyph-utf8, kept by the volunteers of TeX."));
    s.go(T.s("Read the licenses"), "file", Kit.SECOND, () -> {
      final List<String> names = new ArrayList<>();
      try {
        for (String n : getAssets().list("licencas")) if (n.startsWith("Letters") || n.startsWith("Words")) names.add(n.replace(".txt", ""));
      } catch (IOException e) {
        return;
      }
      k.choose(T.s("Read the licenses"), names, -1, n -> {
        try (InputStream in = getAssets().open("licencas/" + names.get(n) + ".txt")) {
          ByteArrayOutputStream o = new ByteArrayOutputStream();
          byte[] b = new byte[8192];
          for (int i; (i = in.read(b)) > 0; ) o.write(b, 0, i);
          Kit.Sheet x = k.sheet(names.get(n)).wide(620);
          k.put(x.body, k.text(o.toString("UTF-8"), 12, Ink.MUTED));
          x.show();
        } catch (IOException e) {
          k.toast(T.s("This part is not in the app."));
        }
      });
    });
    s.show();
  }
}
