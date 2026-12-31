package os.cloudpanels.books;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Health;

/** One book, open. */
public final class Study extends Activity implements Folio.Hand, Maker.Edges {
  static final String BOOK = "livro";
  /** How fast a page goes, in thousandths of a second. */
  private static final int SPEED = 230;
  Kit k;
  Books books;
  Book b;
  private SharedPreferences p;
  Look look;
  private Folio folio;
  Maker maker;
  Volume v;
  Where where;
  Marks marks;
  private Awake awake;
  final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService work = Executors.newSingleThreadExecutor();
  private FrameLayout all;
  private LinearLayout top, bottom;
  private TextView say, number, chapter, again;
  /** What shows while the book is not here yet. */
  private LinearLayout wait;
  private Kit.Slider slider;
  private ImageView ribbon;
  private Fitting fitting;
  private boolean controls, sliding;
  private String id;

  // ---- Coming and going ------------------------------------------------------------------------------------------------

  protected void onCreate(Bundle s) {
    super.onCreate(s);
    setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
    Health.watch(this);
    k = new Kit(this);
    Kit.whole(this);
    books = Books.of(this);
    p = books.pref();
    look = Look.of(p);
    awake = new Awake(this);
    all = new FrameLayout(this);
    setContentView(all);
    folio = new Folio(this, k.density, this) {
      protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        if (w > 0 && h > 0) main.post(Study.this::sized);
      }
    };
    folio.paper = Look.PAPERS[look.paper][0];
    all.setBackgroundColor(folio.paper);
    all.addView(folio, new FrameLayout.LayoutParams(-1, -1));
    chrome();
    waiting();
    id = s != null ? s.getString(BOOK) : getIntent().getStringExtra(BOOK);
    ready();
  }

  private void waiting() {
    if (wait != null) all.removeView(wait);
    wait = k.pad(k.col(), 40, 0);
    wait.setGravity(Gravity.CENTER);
    say = k.text(T.s("Opening…"), 16, Look.PAPERS[look.paper][2]);
    say.setGravity(Gravity.CENTER);
    k.add(wait, say, -2, -2);
    all.addView(wait, 1, new FrameLayout.LayoutParams(-1, -1));
  }

  /** As soon as the list of the books is here. */
  private void ready() {
    if (isFinishing()) return;
    if (!books.ready()) {
      main.postDelayed(this::ready, 30);
      return;
    }
    b = books.get(id);
    if (b == null || b.path == null) {
      finish();
      return;
    }
    title();
    final File f = new File(b.path), notes = books.notes(b);
    final Context app = getApplicationContext();
    work.execute(() -> {
      try {
        final Marks m = new Marks(notes);
        final Volume x = f.length() > 0 && Opening.kind(new os.cloudpanels.reader.ArchiveIndex.Local(f)) == Kind.PDF ? pdf(app, f, m) : Opening.open(f);
        if (x == null) return; // He left before it was ready.
        if (x.chapters.isEmpty()) x.chapters.addAll(m.chapters(x.parts()));
        final Where w = whereabouts(x);
        final Maker made = album != null ? new Sheets(album) : new Words(app, x, w);
        if (album != null) w.flat();
        if (made instanceof Words) ((Words) made).marks = m;
        made.edges = this;
        made.face = Pen.face(app, 0, 0);
        main.post(() -> opened(x, w, m, made));
      } catch (Throwable e) {
        main.post(() -> failed(e));
      }
    });
  }

  // ---- A PDF -------------------------------------------------------------------------------------------------------------

  /** The file whose pages show as they are. Null: what shows are words. */
  private volatile Pdf album;
  /** It is a PDF; and it has words that can be taken out of its pages. */
  private volatile boolean paged, speaks = true;
  private volatile boolean enough;
  /** The page of the file where he was, in the other way of reading it. Below zero: nowhere. */
  private int goal = -1;

  /** On the thread that works. Its words, when it has them; otherwise its pages. */
  private Volume pdf(Context app, File f, Marks m) throws Exception {
    paged = true;
    album = null;
    Pdf p = new Pdf(app, f);
    if (b.view == Book.WORDS) {
      File to = Flow.file(books, b);
      Flow flow = Flow.kept(p, to);
      if (flow == null && (speaks = Flow.speaks(p))) {
        enough = false;
        main.post(this::preparing);
        flow = Flow.make(p, to, (n, of) -> {
          if (n % 3 == 0) main.post(() -> prepared(100 * n / of));
          return !enough && !isFinishing();
        });
        if (isFinishing()) {
          p.close();
          return null;
        }
      }
      if (flow != null) {
        speaks = true;
        if (goal >= 0) {
          b.part = flow.piece(goal);
          b.at = flow.place(b.part, goal);
          goal = -1;
        }
        m.turn(flow);
        return flow;
      }
      // Photos of pages, or he did not want to wait.
      if (goal < 0 && b.read > 0 && b.part > 0) goal = b.part;
      b.view = Book.PAGES;
      b.part = Math.max(0, goal);
      b.at = 0;
    }
    goal = -1;
    album = p;
    m.turn(null);
    return new Sheets.Album(p);
  }

  private void preparing() {
    if (wait == null || isFinishing()) return;
    prepared(0);
    k.gap(wait, 18);
    k.add(wait, k.button(T.s("See the pages as they are"), "image", Kit.SECOND, () -> enough = true), -2, 48);
  }

  private void prepared(int percent) {
    if (say != null) say.setText(T.s("Taking the words out of this PDF, to make them as large as you want: {0}%\nOnly the first time.", percent));
  }

  /** From the words to the pages as they are, or the other way around, at the same place. */
  private void swap() {
    if (now == null || !paged) return;
    unhear();
    int page = album != null ? now.part : v instanceof Flow ? ((Flow) v).page(now.g.part, now.part, now.from) : 0;
    if (album != null && !speaks) {
      k.toast(T.s("This PDF only has photos of pages: there are no words to take out."));
      return;
    }
    boolean words = album != null;
    bars(false);
    fit(false);
    round++;
    maker.hurry();
    looks = "";
    final Volume x = v;
    work.execute(x::close);
    main.removeCallbacks(count);
    marks.keep(books);
    leave(now);
    leave(next);
    leave(back);
    now = next = back = null;
    after = before = false;
    maker = null;
    v = null;
    width = height = 0;
    pen = null;
    forget();
    folio.show(null);
    b.view = words ? Book.WORDS : Book.PAGES;
    if (words) goal = page;
    else {
      b.part = page;
      b.at = 0;
    }
    books.save(b);
    waiting();
    chrome();
    ready();
  }

  private void failed(Throwable e) {
    if (isFinishing()) return;
    if (!(e instanceof IOException)) android.util.Log.w("duo", "livro", e);
    if (b != null && Opening.sure(e)) {
      b.shut = String.valueOf(e.getMessage());
      books.save(b);
    }
    unwait();
    Kit.Sheet s = k.sheet(T.s("This book does not open"));
    s.say(Opening.words(e));
    s.go(T.s("Back to the books"), "reading", Kit.MAIN, () -> {});
    s.onClose = this::finish;
    s.show();
  }

  private static Where whereabouts(Volume x) {
    int[] weights = new int[x.parts()];
    for (int i = 0; i < weights.length; i++) weights[i] = Math.max(1, x.weight(i));
    return new Where(x.chapters, weights);
  }

  private void unwait() {
    if (wait != null) all.removeView(wait);
    wait = null;
  }

  private void opened(Volume x, Where w, Marks m, Maker made) {
    if (isFinishing()) {
      x.close();
      return;
    }
    v = x;
    where = w;
    marks = m;
    maker = made;
    // The name of a PDF is the one of its file, and its cover is still to be made.
    if (b.looked != 1 && !paged) b.known(v);
    b.shut = "";
    b.read = System.currentTimeMillis();
    b.ended = false;
    books.save(b);
    chrome();
    title();
    sized();
    if (!p.getBoolean("aulaLer", false)) {
      p.edit().putBoolean("aulaLer", true).apply();
      hints();
    }
  }

  protected void onSaveInstanceState(Bundle s) {
    super.onSaveInstanceState(s);
    s.putString(BOOK, id);
  }

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    Light.warm(this);
    awake.come();
    since = SystemClock.elapsedRealtime();
  }

  protected void onPause() {
    awake.leave();
    since = 0;
    if (b != null) books.keep();
    super.onPause();
  }

  protected void onDestroy() {
    round++;
    unhear();
    if (maker != null) maker.hurry();
    main.removeCallbacksAndMessages(null);
    k.closeAll();
    final Volume x = v;
    if (x != null) Seek.forget(x);
    work.execute(() -> {
      if (x != null) x.close();
    });
    work.shutdown();
    super.onDestroy();
  }

  public void onWindowFocusChanged(boolean yes) {
    super.onWindowFocusChanged(yes);
    if (yes) Kit.whole(this);
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    release();
    if (aloud != null) aloud.build(false);
    boolean open = fitting != null;
    if (open) fit(false);
    chrome();
    title();
    if (open) fit(true);
  }

  public void onBackPressed() {
    if (hint != null) unhint();
    else if (grasp != null) release();
    else if (fitting != null) fit(false);
    else if (controls) bars(false);
    else super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP || key == KeyEvent.KEYCODE_PAGE_DOWN || key == KeyEvent.KEYCODE_PAGE_UP) {
      boolean sound = key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP;
      // While the book is read aloud, they are of the voice.
      if (sound && (aloud != null || !p.getBoolean("volume", true))) return super.onKeyDown(key, e);
      if (e.getRepeatCount() % 4 == 0) turn(key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_PAGE_DOWN ? 1 : -1);
      return true;
    }
    if (key == KeyEvent.KEYCODE_DPAD_RIGHT || key == KeyEvent.KEYCODE_DPAD_LEFT) {
      if (!controls && fitting == null) {
        turn(key == KeyEvent.KEYCODE_DPAD_RIGHT ? 1 : -1);
        return true;
      }
    }
    if (key == KeyEvent.KEYCODE_MENU && e.getRepeatCount() == 0) {
      release();
      if (!k.open.isEmpty()) k.closeAll();
      else if (fitting != null) fit(false);
      else bars(!controls);
      return true;
    }
    return super.onKeyDown(key, e);
  }

  public boolean onKeyUp(int key, KeyEvent e) {
    // Without the sound that Android makes for them.
    if ((key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP) && aloud == null && p.getBoolean("volume", true)) return true;
    return super.onKeyUp(key, e);
  }

  // ---- The pages -----------------------------------------------------------------------------------------------------------

  /** Changes when everything that was asked for before is not wanted any more. */
  private volatile int round;
  volatile Leaf now;
  private Leaf next, back;
  /** Whether what is beside is known already, even if there is nothing there. */
  private boolean after, before;
  /** He asked for the next one, or the one before, and it is still being made. */
  private int want;
  /** The pictures that nobody uses any more. */
  private final Deque<Bitmap> pool = new ArrayDeque<>();
  private final List<Bitmap> old = new ArrayList<>();
  private int width, height;

  /** The page has a size, or another one. */
  private void sized() {
    if (maker == null || folio.getWidth() == 0 || folio.getWidth() == width && folio.getHeight() == height) return;
    width = folio.getWidth();
    height = folio.getHeight();
    synchronized (pool) {
      pool.clear();
    }
    old.clear();
    shape();
  }

  /** How many times it was made again: only the last one counts. */
  private volatile int shapes;

  /** All of it again, as he wants it now, and at the same words. */
  private void shape() {
    final int s = ++shapes, w = width, h = height;
    final Maker m = maker;
    final Look l = look.twin();
    final float d = k.density;
    if (album == null) marks.tell(where, look.mark(w, h));
    maker.hurry();
    work.execute(() -> {
      if (s == shapes) m.shape(l, w, h, d);
    });
    go(b.part, b.at);
    main.removeCallbacks(count);
    if (where.pages == null) main.postDelayed(count, 2500);
  }

  /** To this letter of this piece. */
  private void go(final int part, final int at) {
    reach(m -> m.at(part, at));
  }

  private interface Way {
    Leaf to(Maker m) throws Exception;
  }

  private void reach(final Way way) {
    final int r = ++round;
    want = 0;
    maker.hurry();
    work.execute(() -> {
      if (r != round) return;
      try {
        maker.ready();
        final Leaf l = way.to(maker);
        if (l == null) throw new IOException("format");
        maker.draw(l, spare());
        main.post(() -> {
          if (r == round) arrived(l);
          else leave(l);
        });
      } catch (InterruptedException gone) {
        // Somebody wants another thing by now.
      } catch (Throwable e) {
        main.post(() -> {
          if (r == round) failed(e);
        });
      }
    });
  }

  private void arrived(Leaf l) {
    release();
    leave(now);
    leave(next);
    leave(back);
    now = l;
    next = back = null;
    after = before = false;
    unwait();
    folio.show(l.pic);
    moved();
    beside(1);
    beside(-1);
  }

  private Bitmap spare() {
    synchronized (pool) {
      return pool.poll();
    }
  }

  /** Its picture may be used for another one, as soon as it is not on the screen. */
  private void leave(Leaf l) {
    if (l != null && l.pic != null) old.add(l.pic);
    if (folio.moving()) return;
    Bitmap on = folio.shown();
    synchronized (pool) {
      for (Iterator<Bitmap> i = old.iterator(); i.hasNext(); ) {
        Bitmap x = i.next();
        if (x == on || now != null && x == now.pic || next != null && x == next.pic || back != null && x == back.pic) continue;
        if (pool.size() < 2) pool.add(x);
        i.remove();
      }
    }
  }

  /** Makes the one beside this one, before he asks for it. */
  private void beside(final int way) {
    final int r = round;
    final Leaf of = now;
    work.execute(() -> {
      if (r != round || of != now) return;
      Leaf got = null;
      try {
        got = maker.beside(of, way);
        if (got != null) maker.draw(got, spare());
      } catch (InterruptedException gone) {
        return;
      } catch (Throwable e) {
        android.util.Log.w("duo", "página", e);
        got = null;
      }
      final Leaf l = got;
      main.post(() -> {
        if (r != round || of != now) {
          leave(l);
          return;
        }
        if (way > 0) {
          next = l;
          after = true;
        } else {
          back = l;
          before = true;
        }
        if (want == way) {
          want = 0;
          turn(way);
        }
      });
    });
  }

  public Bitmap side(int way) {
    Leaf l = way > 0 ? next : back;
    return l == null ? null : l.pic;
  }

  public void edge(int way) {
    if (way > 0 && after && next == null) over();
  }

  public void turn(int way) {
    awake.touched();
    if (now == null) return;
    Leaf l = way > 0 ? next : back;
    if (l == null) {
      if (way > 0 ? after : before) edge(way);
      else want = way;
      return;
    }
    if (way > 0) paced();
    if (grasp != null && !grasp.pulled()) release();
    if (flash != null && !(l.part == flash[0] && l.from < flash[2] && l.to > flash[1])) flash = null;
    Leaf was = now;
    if (way > 0) {
      leave(back);
      back = was;
      before = true;
      next = null;
      after = false;
    } else {
      leave(next);
      next = was;
      after = true;
      back = null;
      before = false;
    }
    now = l;
    folio.slide(l.pic, way, p.getBoolean("desliza", true) ? SPEED : 0);
    moved();
    beside(way);
    if (again != null && ++turned >= 4) forget();
  }

  /** Where he is now is written down, and shown. */
  private void moved() {
    Leaf l = now;
    b.part = l.part;
    b.at = l.from;
    b.done = behind(l);
    b.read = System.currentTimeMillis();
    books.save(b);
    folio.mark(marks.in(l.part, l.from, l.to) != null);
    if (grasp != null) grasp.moved();
    if (aloud != null && !aloud.within(l)) aloud.go(l);
    light();
    if (controls) told();
  }

  // ---- How fast he reads ------------------------------------------------------------------------------------------------------

  /** Since when this page is on the screen. */
  private long since;

  private void paced() {
    long t = SystemClock.elapsedRealtime(), ms = since == 0 ? 0 : t - since;
    since = t;
    int n = now.to - now.from;
    // Too fast, he is looking for something; too slow, he went for a coffee.
    if (ms < 4000 || ms > 240000 || n < 200) return;
    float here = Math.max(250, Math.min(3500, n * 60000f / ms));
    p.edit().putFloat("ritmo", p.getFloat("ritmo", 950) * .85f + here * .15f).apply();
  }

  /** How long it takes to read so many letters. */
  private String time(double letters) {
    int m = (int) Math.max(1, Math.round(letters / p.getFloat("ritmo", 950)));
    return m < 60 ? T.s("{0} min", m) : m % 60 == 0 ? T.s("{0} h", m / 60) : T.s("{0} h {1} min", m / 60, m % 60);
  }

  // ---- What goes around the page -------------------------------------------------------------------------------------------------

  static final int PAGE = 0, CHAPTER = 1, BOOK_ = 2, NOTHING = 3;

  /** On the thread that makes the pages. */
  public String[] of(Leaf l) {
    int foot = p.getInt("rodape", PAGE);
    String name = where.name(l.part, l.from), low = "";
    if (name.isEmpty()) name = b.title;
    if (foot == PAGE) low = page(l);
    else if (foot == CHAPTER) low = T.s("{0} left in the chapter", time(where.left(l.part, l.to)));
    else if (foot == BOOK_) low = T.s("{0} left in the book", time(where.all() - where.before(l.part, l.to)));
    return new String[] {name, low, foot == NOTHING ? "" : percent(l) + "%"};
  }

  /** How much of the book was read at the end of this page, in ten thousand. The shelf says the same as the foot of the page. */
  private int behind(Leaf l) {
    double at = where.before(l.part, l.to) / where.all();
    return at > .9995 ? 10000 : (int) (10000 * at);
  }

  private int percent(Leaf l) {
    return behind(l) / 100;
  }

  private String page(Leaf l) {
    int n = where.number(l.part, l.page), of = where.total();
    if (n == 0) return "";
    return maker.columns() == 2 && l.g != null && l.page + 1 < l.g.pages ? T.s("Pages {0} and {1} of {2}", n, n + 1, of) : T.s("Page {0} of {1}", n, of);
  }

  /** The same pages, with what is around them as it is known now. */
  private void around() {
    if (now == null) return;
    final int r = round;
    final Leaf of = now;
    work.execute(() -> {
      if (r != round || of != now) return;
      final Leaf l = new Leaf(of.part, of.page, of.from, of.to, of.g);
      try {
        maker.draw(l, spare());
      } catch (Throwable e) {
        return;
      }
      main.post(() -> {
        if (r != round || of != now) {
          leave(l);
          return;
        }
        leave(next);
        leave(back);
        now = l;
        next = back = null;
        after = before = false;
        folio.show(l.pic);
        leave(of);
        if (controls) told();
        beside(1);
        beside(-1);
      });
    });
  }

  // ---- How many pages it has ------------------------------------------------------------------------------------------------------

  private final Runnable count = this::counting;

  /** Goes through the whole book, slowly and with nobody waiting, to know how many pages it has as it looks now. */
  private void counting() {
    if (!(maker instanceof Words) || where.pages != null || isFinishing()) return;
    final int r = round, w = width, h = height;
    final Look l = look.twin();
    final String mark = l.mark(w, h);
    final Volume x = v;
    final Where at = where;
    final Setter.Shape s = new Setter.Shape();
    final Context app = getApplicationContext();
    looks = mark;
    final Words apart = new Words(app, x, at);
    apart.shape(l, w, h, k.density);
    apart.fill(s);
    new Thread("páginas") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        try {
          Pen pen = new Pen(app, x, l);
          int[] pages = new int[x.parts()], starts = new int[at.begins.length];
          final List<Volume.Chapter> found = new ArrayList<>();
          long began = SystemClock.elapsedRealtime();
          for (int i = 0; i < pages.length; i++) {
            if (!mark.equals(looks) || !Calm.rest(app, () -> mark.equals(looks))) return;
            Part part = x.part(i);
            at.saw(i, part);
            if (s.syllables == null && l.cuts) s.syllables = Words.syllables(app, x);
            Pages g = new Setter(s, pen).set(part);
            pages[i] = g.lines == 0 ? 0 : g.pages;
            if (starts.length == 0) titles(part, i, found);
            for (int c = 0; c < starts.length; c++) if (at.chapters.get(c).part == i) starts[c] = g.lines == 0 ? 0 : g.page(Math.max(0, at.begins[c]));
          }
          android.util.Log.i("duo", "livro: " + pages.length + " partes contadas em " + (SystemClock.elapsedRealtime() - began) + " ms");
          main.post(() -> {
            if (!mark.equals(looks) || isFinishing()) return;
            if (starts.length == 0 && found.size() > 1) {
              // The book did not say which chapters it has, but its titles do: from now on they are known.
              marks.chapters(found);
              x.chapters.addAll(found);
              where = whereabouts(x);
              Words w2 = new Words(app, x, where);
              w2.edges = Study.this;
              w2.face = maker.face;
              w2.marks = marks;
              maker.hurry();
              maker = w2;
              marks.keep(books);
              shape();
              return;
            }
            at.starts = starts;
            at.pages = pages;
            marks.counted(at, mark);
            marks.keep(books);
            around();
          });
        } catch (Throwable e) {
          android.util.Log.w("duo", "contar páginas", e);
        }
      }
    }.start();
  }

  /** The titles that are in a piece. One right after the other are the same: "Chapter 3", and below it its name. */
  private static void titles(Part p, int part, List<Volume.Chapter> to) {
    Part.Block before = null;
    int n = 0;
    for (Part.Block b : p.blocks) {
      if (b.title > 0 && b.title <= 3 && b.kind == Part.Block.WORDS && n < 12) {
        String s = p.words(b.from, b.to).replaceAll("\\s+", " ").trim();
        if (!s.isEmpty() && s.length() < 160) {
          boolean under = before != null && before.title > 0 && !to.isEmpty() && to.get(to.size() - 1).part == part;
          if (under) {
            Volume.Chapter c = to.remove(to.size() - 1);
            to.add(new Volume.Chapter(c.name + "  \u00b7  " + s, 0, part, c.at));
          } else {
            to.add(new Volume.Chapter(s, 0, part, n == 0 ? null : "@" + b.from));
            n++;
          }
        }
      }
      before = b;
    }
  }

  /** The look whose pages are being counted. */
  private volatile String looks = "";

  // ---- The finger ---------------------------------------------------------------------------------------------------------------------

  public void touched() {
    awake.touched();
  }

  public void tap(float x, float y) {
    if (fitting != null) {
      fit(false);
      return;
    }
    if (controls) {
      bars(false);
      return;
    }
    if (now == null) return;
    if (on(x, y) || painted(x, y)) return;
    int w = folio.getWidth(), h = folio.getHeight();
    if (y > h - 40 * k.density && x < w * .5f) {
      foot();
      return;
    }
    if (y < 44 * k.density && x > w - 76 * k.density) {
      bookmark();
      return;
    }
    if (x < w * .28f) turn(-1);
    else if (x > w * .68f) turn(1);
    else bars(true);
  }

  /** What is said below changes, from one thing to the other. */
  private void foot() {
    p.edit().putInt("rodape", (p.getInt("rodape", PAGE) + 1) % 4).apply();
    around();
  }

  /** The letter that is under a finger. Below zero: none. */
  int letter(float x, float y, boolean near) {
    if (!(maker instanceof Words) || now.g == null) return -1;
    Words w = (Words) maker;
    for (int i = 0; i < w.columns() && now.page + i < now.g.pages; i++) {
      float left = w.left(i);
      if (x < left - 20 * k.density || x > left + w.wide() + 20 * k.density) continue;
      return now.g.letter(now.page + i, x - left, y - w.above(), near, ruler());
    }
    return -1;
  }

  private Pen pen;
  private String penOf = "";

  /** For this thread: the one of the pages is of the other. */
  Pen ruler() {
    String m = look.mark(width, height);
    if (pen == null || !penOf.equals(m)) {
      pen = new Pen(this, v, look.twin());
      penOf = m;
    }
    return pen;
  }

  /** A link is followed. A picture is only seen closer when it is held: a tap on it does what it does on the words. */
  private boolean on(float x, float y) {
    int l = letter(x, y, false);
    Part.Link link = l < 0 ? null : now.g.part.link(l);
    if (link == null) return false;
    follow(link);
    return true;
  }

  public void hold(float x, float y) {
    if (controls || fitting != null || now == null) return;
    if (album != null) {
      Zoom.open(this, v, "pagina:" + now.part, look.dark());
      return;
    }
    int l = letter(x, y, false);
    if (l < 0) return;
    Part.Picture pic = now.g.part.text[l] == Part.PICTURE ? now.g.part.picture(l) : null;
    if (pic != null) {
      Zoom.open(this, v, pic.name, look.dark());
      return;
    }
    Marks.Glow g = marks.glow(now.part, l);
    int[] w = g != null ? new int[] {g.from, g.to} : Says.word(now.g.part, l);
    if (w != null) grasp(w[0], w[1], g);
  }

  public void pull(float x, float y) {
    if (grasp != null && grasp.glow == null) grasp.pull(x, y);
  }

  public void drop() {
    if (grasp != null) grasp.bar();
  }

  public void pinch(int way) {
    if (album != null && way > 0 && now != null) {
      Zoom.open(this, v, "pagina:" + now.part, look.dark());
      return;
    }
    int n = Math.max(0, Math.min(Look.SIZES.length - 1, look.size + way));
    if (n == look.size || !(maker instanceof Words)) return;
    look.size = n;
    restyle();
    k.toast(way > 0 ? T.s("Larger letters") : T.s("Smaller letters"));
  }

  // ---- The words that he holds, and the ones that he painted ----------------------------------------------------------------------------------------

  private Grasp grasp;

  private void grasp(int from, int to, Marks.Glow g) {
    release();
    forget();
    flash = null;
    light();
    folio.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    grasp = new Grasp(this, now.part, from, to);
    grasp.glow = g;
    all.addView(grasp, all.indexOfChild(folio) + 1, new FrameLayout.LayoutParams(-1, -1));
  }

  void release() {
    if (grasp == null) return;
    grasp.unbar();
    all.removeView(grasp);
    grasp = null;
  }

  /** The end that he pulls is waiting at the corner: the words go on in the page beside this one. */
  void along(int way) {
    Leaf l = way > 0 ? next : back;
    if (grasp != null && l != null && l.part == grasp.part) turn(way);
  }

  /** On the words that he painted, a tap shows what can be done with them; and on the sign of a note, what he wrote. */
  private boolean painted(float x, float y) {
    if (!(maker instanceof Words) || now.g == null) return false;
    Words w = (Words) maker;
    for (Marks.Glow g : marks.glows(now.part, now.from, now.to)) {
      if (g.note.isEmpty() || g.to > now.to) continue;
      for (int i = 0; i < w.columns() && now.page + i < now.g.pages; i++)
        for (float[] q : now.g.boxes(now.page + i, g.to - 1, g.to, ruler()))
          if (Math.hypot(x - q[2] - w.left(i) - 4 * k.density, y - q[1] - w.above() - 2 * k.density) < 24 * k.density) {
            write(g);
            return true;
          }
    }
    // At the sides, the page is turned: also where he painted.
    if (x < folio.getWidth() * .28f || x > folio.getWidth() * .68f) return false;
    int l = letter(x, y, false);
    Marks.Glow g = l < 0 ? null : marks.glow(now.part, l);
    if (g == null) return false;
    grasp(g.from, g.to, g);
    grasp.bar();
    return true;
  }

  /** The words in his hand, painted. Null: there are none. */
  private Marks.Glow glow(int color) {
    if (grasp == null || now == null || now.g == null) return null;
    Marks.Glow g = grasp.glow != null ? grasp.glow : new Marks.Glow();
    g.part = grasp.part;
    g.from = grasp.from;
    g.to = grasp.to;
    g.words = grasp.words();
    g.color = color;
    g.leaf = v instanceof Flow ? ((Flow) v).page(now.g.part, now.part, g.from) : -1;
    return g;
  }

  private void glowed(Marks.Glow g) {
    marks.paint(g);
    marks.settle(g.part, now.g.part);
    marks.keep(books);
    around();
  }

  void paint(int color) {
    Marks.Glow g = glow(color);
    if (g == null) return;
    p.edit().putInt("grifo", color).apply();
    release();
    glowed(g);
  }

  /** The ends of words that were painted already are somewhere else now. */
  void reshape() {
    if (grasp == null || grasp.glow == null) return;
    Marks.Glow g = glow(grasp.glow.color);
    if (g != null) glowed(g);
  }

  void unpaint() {
    if (grasp == null || grasp.glow == null) return;
    Marks.Glow g = grasp.glow;
    if (g.note.isEmpty()) erase(g);
    else k.confirm(T.s("Take the highlight off?"), T.s("What you wrote about it goes too."), T.s("Take it off"), () -> erase(g));
  }

  void erase(Marks.Glow g) {
    release();
    marks.erase(g);
    marks.keep(books);
    around();
  }

  void note() {
    Marks.Glow g = glow(grasp != null && grasp.glow != null ? grasp.glow.color : p.getInt("grifo", 0));
    if (g == null) return;
    release();
    write(g);
  }

  /** What the pen wrote comes back to here. */
  private EditText page;

  /** What he has to say about these words. */
  void write(final Marks.Glow g) {
    Kit.Sheet s = k.sheet(T.s("Note"));
    s.dialog.setCanceledOnTouchOutside(false); // A tap outside would lose what he wrote.
    TextView q = k.most(k.text("\u201c" + g.words + "\u201d", 14, Ink.MUTED), 4);
    q.setTypeface(Pen.face(this, look.face, 0));
    k.put(s.body, q);
    k.gap(s.body, 12);
    EditText e = k.field(T.s("What do you want to remember?"), g.note, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 6000);
    e.setMinLines(4);
    e.setMaxLines(9);
    e.setGravity(Gravity.TOP | Gravity.LEFT);
    e.setSelection(e.length());
    k.put(s.body, e);
    k.gap(s.body, 6);
    page = e;
    final boolean[] done = {false};
    s.stay(T.s("Save"), "check", Kit.MAIN, () -> {
      done[0] = true;
      g.note = e.getText().toString().trim();
      s.close();
      glowed(g);
    });
    s.stay(T.s("Write with the pen"), "edit", Kit.SECOND, () -> startActivityForResult(os.cloudpanels.notes.Quill.ask(this, -1, T.s("Note")), os.cloudpanels.notes.Quill.ASKED));
    if (!g.note.isEmpty())
      s.stay(T.s("Erase the note"), "trash", Kit.DANGER, () -> {
        done[0] = true;
        g.note = "";
        s.close();
        glowed(g);
      });
    // Closed in any other way, what he wrote is not lost.
    s.onClose = () -> {
      page = null;
      String t = e.getText().toString().trim();
      if (done[0] || t.equals(g.note) || isFinishing()) return;
      g.note = t;
      glowed(g);
      k.toast(T.s("Changes saved"));
    };
    s.show();
    if (g.note.isEmpty()) k.keyboard(e);
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (what != os.cloudpanels.notes.Quill.ASKED || result != RESULT_OK || i == null || page == null) return;
    String t = os.cloudpanels.notes.Quill.said(i);
    if (t.isEmpty()) return;
    if (page.length() > 0) page.append("\n");
    page.append(t);
  }

  void copy() {
    if (grasp == null) return;
    ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(b.title, grasp.words()));
    release();
    k.toast(T.s("Copied"));
  }

  /** The sentence where the words in his hand are; more than one, when they go over the end of it. */
  private String around(int from, int to) {
    Part t = now.g.part;
    int[] a = Says.sentence(t, from), z = Says.sentence(t, Math.max(from, to - 1));
    return t.words(a == null ? from : a[0], z == null ? to : z[1]).replaceAll("\\s+", " ").trim();
  }

  void sense() {
    if (grasp == null) return;
    String w = grasp.words(), a = around(grasp.from, grasp.to), before = Says.prior(now.g.part, grasp.from);
    release();
    if (Gloss.of(this, w)) Gloss.open(this, w, before, a);
    else Ask.sense(this, w, a);
  }

  void translate() {
    if (grasp == null) return;
    String w = grasp.words(), a = around(grasp.from, grasp.to);
    release();
    Ask.translate(this, w, a);
  }

  void who() {
    if (grasp == null) return;
    String w = grasp.words();
    int part = grasp.part, to = now.to;
    release();
    Ask.who(this, w, part, to);
  }

  SharedPreferences pref() {
    return p;
  }

  /** These words are the name of somebody or of something: they show with a capital in the middle of a sentence, or are kept so by others. */
  boolean name(String w) {
    Part t = now.g.part;
    char[] what = Find.what(w);
    int seen = 0;
    for (int[] x = Find.next(t, what, 0); x != null && seen < 24; x = Find.next(t, what, x[1])) {
      seen++;
      if (!Character.isUpperCase(t.text[x[0]])) return false;
      int a = x[0] - 1;
      while (a >= 0 && t.text[a] == ' ') a--;
      if (a >= 0 && (Character.isLetter(t.text[a]) || t.text[a] == ',')) return true;
    }
    return false;
  }

  // ---- Listening ---------------------------------------------------------------------------------------------------------------------------

  private Aloud aloud;
  /** Whether somebody sees the page. */
  private boolean seen;

  private void listen() {
    if (aloud != null || now == null) return;
    if (album != null) {
      k.toast(speaks ? T.s("To listen, first tap Only the words.") : T.s("This PDF only has photos of pages: there are no words to take out."));
      return;
    }
    if (kept("ouvirDito", false)) {
      begin();
      return;
    }
    Kit.Sheet s = k.sheet(T.s("Listen to the book"));
    s.say(T.s("The tablet reads out loud with its own voice, from this page on, and the page goes along. It needs no internet, and costs nothing."));
    s.say(T.s("Press the power button: the screen goes off and the reading goes on. To pause, light the screen: the buttons are on the lock screen and in the notification. The button of the headphones works too."));
    s.go(T.s("Listen"), "play", Kit.MAIN, () -> {
      keep("ouvirDito", true);
      begin();
    });
    s.show();
  }

  private void begin() {
    bars(false);
    release();
    forget();
    if (now != null && aloud == null) aloud = new Aloud(this);
  }

  void unhear() {
    if (aloud == null) return;
    Aloud a = aloud;
    aloud = null;
    a.close();
    unflash();
  }

  /** Something of the voice that shows over the page. */
  void over(View x, FrameLayout.LayoutParams lp) {
    all.addView(x, lp);
  }

  /** The voice is at this sentence, more or less at this letter of it: the page goes along. With the screen off, only the place is kept. */
  void hear(int part, int from, int to, int at) {
    if (!seen) {
      b.part = part;
      b.at = from;
      b.done = (int) Math.min(9999, Math.round(10000 * where.before(part, from) / where.all()));
      b.read = System.currentTimeMillis();
      books.heard(b);
      return;
    }
    flash = new int[] {part, from, to};
    if (now != null && now.part == part && at >= now.from && at < now.to) light();
    else if (next != null && next.part == part && at >= next.from && at < next.to) turn(1);
    else go(part, at);
  }

  /** The voice got to the end of the book. */
  void heard() {
    if (seen) over();
  }

  protected void onStart() {
    super.onStart();
    seen = true;
    if (aloud != null && now != null) {
      flash = new int[] {aloud.part, aloud.from, aloud.to};
      if (aloud.within(now)) light();
      else go(aloud.part, aloud.from);
    }
  }

  protected void onStop() {
    seen = false;
    super.onStop();
  }

  // ---- What shows for a moment over the words: what was looked for, and what is being said -------------------------------------------------------------

  /** Piece, beginning and end. Null: nothing. */
  private int[] flash;

  void flash(int part, int from, int to) {
    flash = new int[] {part, from, to};
    light();
  }

  void unflash() {
    flash = null;
    light();
  }

  private void light() {
    List<float[]> l = null;
    if (flash != null && now != null && now.g != null && now.part == flash[0] && maker instanceof Words) {
      Words w = (Words) maker;
      l = new ArrayList<>();
      for (int i = 0; i < w.columns() && now.page + i < now.g.pages; i++)
        for (float[] q : now.g.boxes(now.page + i, flash[1], flash[2], ruler())) l.add(new float[] {q[0] + w.left(i), q[1] + w.above(), q[2] + w.left(i), q[3] + w.above()});
    }
    folio.light(l, look.dark() ? 0x553f8f2a : 0x5586d11f);
  }

  // ---- To somewhere else --------------------------------------------------------------------------------------------------------------------

  /** Where he was before a jump. */
  private int wasPart, wasAt, turned;

  void jump(final int part, final int at) {
    remember();
    go(part, at);
  }

  /** To the words that he painted. In a PDF whose pages show as they are, to the page where they are. */
  void show(Marks.Glow g) {
    if (album != null && g.leaf >= 0) jump(g.leaf, 0);
    else show(g.part, g.from, g.to);
  }

  /** Where in the book something is, in few words. */
  String spot(int part, int at) {
    String c = where.name(part, at);
    return (c.isEmpty() ? "" : c + "   ·   ") + (int) (100 * where.before(part, at) / where.all()) + "%";
  }

  void find(String what) {
    if (v == null || now == null) return;
    if (album != null) {
      k.toast(speaks ? T.s("To search, first tap Only the words.") : T.s("This PDF only has photos of pages: there are no words to take out."));
      return;
    }
    bars(false);
    release();
    Seek.open(this, what);
  }

  /** To these words, that shine when he gets there. */
  void show(int part, int from, int to) {
    flash = new int[] {part, from, to};
    jump(part, from);
  }

  /** name: the place in the piece, as the book calls it. Null: only the letter is known. */
  void jump(final int part, final int at, final String name) {
    remember();
    reach(m -> {
      Integer to = name == null ? null : v.part(part).names.get(name);
      return m.at(part, to == null ? at : to);
    });
  }

  /** A mark was taken off, from the list of them. */
  void unmarked() {
    if (now == null) return;
    folio.mark(marks.in(now.part, now.from, now.to) != null);
    if (controls) told();
  }

  private void remember() {
    if (now == null) return;
    wasPart = now.part;
    wasAt = now.from;
    turned = 0;
    int n = where.number(now.part, now.page);
    if (again != null) all.removeView(again);
    again = k.button(n > 0 ? T.s("Back to page {0}", n) : T.s("Back to where I was"), "back", Kit.SECOND, () -> {
      int a = wasPart, c = wasAt;
      forget();
      go(a, c);
    });
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, k.dp(46), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(56);
    all.addView(again, 1, lp);
    main.removeCallbacks(forget);
    main.postDelayed(forget, 60000);
  }

  private final Runnable forget = this::forget;

  private void forget() {
    main.removeCallbacks(forget);
    if (again != null) all.removeView(again);
    again = null;
  }

  private void follow(final Part.Link link) {
    final int from = now.part;
    work.execute(() -> {
      try {
        final Volume.Spot s = v.find(link.where, from);
        if (s == null) {
          main.post(() -> k.toast(T.s("This link leads out of the book.")));
          return;
        }
        Part there = v.part(s.part);
        Integer place = s.at == null ? null : there.names.get(s.at);
        final int at = place == null ? 0 : place;
        // A note is short, and is read here: he does not have to leave the page.
        final String note = link.note || link.to - link.from <= 5 && place != null ? note(there, at) : null;
        main.post(() -> {
          if (isFinishing()) return;
          if (note == null) jump(s.part, at);
          else {
            Kit.Sheet n = k.sheet(T.s("Note~2"));
            TextView t = n.say(note);
            t.setTypeface(Pen.face(this, look.face, 0));
            t.setTextSize(17);
            t.setTextColor(Ink.TEXT);
            n.go(T.s("Go there"), "arrow", Kit.SECOND, () -> jump(s.part, at));
            n.show();
          }
        });
      } catch (Exception | OutOfMemoryError e) {
        main.post(() -> k.toast(T.s("This link leads nowhere in the book.")));
      }
    });
  }

  /** What a note says. Null: it is not one, but a place of the book. */
  private static String note(Part p, int at) {
    int i = p.block(at);
    if (i >= p.blocks.size() || p.blocks.get(i).title > 0) return null;
    StringBuilder s = new StringBuilder();
    for (int n = 0; i < p.blocks.size() && n < 5; i++, n++) {
      Part.Block x = p.blocks.get(i);
      if (x.kind != Part.Block.WORDS || x.title > 0) break;
      if (n > 0) {
        // Where the next note begins, this one is over.
        boolean other = false;
        for (int to : p.names.values()) if (to >= x.from && to <= x.from + 4) other = true;
        if (other) break;
      }
      if (s.length() > 0) s.append("\n\n");
      s.append(p.words(Math.max(n == 0 ? Math.min(at, x.to) : 0, x.from), x.to).trim());
    }
    return s.length() < 2 || s.length() > 2600 ? null : s.toString();
  }

  // ---- The bars ------------------------------------------------------------------------------------------------------------------------------------

  private void chrome() {
    if (top != null) all.removeView(top);
    if (bottom != null) all.removeView(bottom);
    boolean narrow = k.width() < 420;
    top = k.pad(k.row(), 6, 5, 6, 5);
    top.setBackgroundColor(0xff101823);
    top.setClickable(true);
    k.add(top, k.icon("back", T.s("Back to the books"), this::finish), 48, 48);
    k.gap(top, 4);
    LinearLayout names = k.col();
    TextView name = k.one(k.strong("", 15.5f, Ink.TEXT)), who = k.one(k.text("", 12.5f, Ink.MUTED));
    k.put(names, name);
    k.gap(names, 2);
    k.put(names, who);
    names.setTag(new TextView[] {name, who});
    k.add(top, names, 0, -2, 1);
    ribbon = k.icon("reading", T.s("Mark this page"), this::bookmark);
    k.add(top, ribbon, 48, 48);
    k.add(top, k.icon("more", T.s("More options"), this::more), 48, 48);
    all.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

    bottom = k.pad(k.col(), narrow ? 10 : 18, 10, narrow ? 10 : 18, 8);
    bottom.setBackgroundColor(0xff101823);
    bottom.setClickable(true);
    LinearLayout line = k.row();
    chapter = k.one(k.text("", 13, Ink.MUTED));
    k.add(line, chapter, 0, -2, 1);
    k.gap(line, 10);
    number = k.strong("", 13.5f, Ink.TEXT);
    k.act(number, this::to);
    k.add(line, number, -2, 30);
    number.setGravity(Gravity.CENTER_VERTICAL);
    k.put(bottom, line);
    slider = k.slider(T.s("Place in the book"), 0, 1000, 0, (n, up) -> {
      sliding = !up;
      slid(n, up);
    });
    k.add(bottom, slider, -1, 44);
    k.gap(bottom, 2);
    LinearLayout tools = k.row();
    Ink.icon("letters", "M2.8 18.4 7.9 5.6l5.1 12.8M4.7 13.9h6.4M20.9 10.2v8.2M20.9 14.3a3.2 3.6 0 1 1-6.4 0a3.2 3.6 0 0 1 6.4 0Z");
    Ink.icon("contents", "M4 6.5h.01M8.4 6.5H20M4 12h.01M8.4 12H20M4 17.5h.01M8.4 17.5h8.4");
    tool(tools, "contents", T.s("Contents"), this::contents);
    tool(tools, "search", T.s("Search"), () -> find(""));
    if (album == null) tool(tools, "letters", T.s("Letters and page"), () -> fit(true));
    if (paged) tool(tools, album == null ? "image" : "letters", album == null ? T.s("Original page") : T.s("Only the words"), this::swap);
    tool(tools, look.dark() ? "sun" : "moon", look.dark() ? T.s("Light page") : T.s("Dark page"), this::night);
    tool(tools, "more", T.s("More"), this::more);
    k.put(bottom, tools);
    all.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    bars(controls);
  }

  private void tool(LinearLayout in, String icon, String name, Runnable r) {
    LinearLayout l = k.pad(k.col(), 4, 7);
    l.setGravity(Gravity.CENTER);
    l.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    ImageView x = new ImageView(this);
    x.setImageDrawable(k.glyph(icon, 23, Ink.TEXT));
    k.add(l, x, 24, 24);
    k.gap(l, 5);
    TextView t = k.fit(k.text(name, 12.5f, Ink.MUTED));
    t.setGravity(Gravity.CENTER);
    k.add(l, t, -2, -2);
    l.setContentDescription(name);
    k.act(l, r);
    k.add(in, l, 0, 62, 1);
  }

  private void title() {
    if (b == null || top == null) return;
    for (int i = 0; i < top.getChildCount(); i++)
      if (top.getChildAt(i).getTag() instanceof TextView[]) {
        TextView[] t = (TextView[]) top.getChildAt(i).getTag();
        t[0].setText(b.title);
        t[1].setText(b.author);
        t[1].setVisibility(b.author.isEmpty() ? View.GONE : View.VISIBLE);
      }
  }

  void bars(boolean yes) {
    if (yes) release();
    controls = yes;
    top.setVisibility(yes ? View.VISIBLE : View.GONE);
    bottom.setVisibility(yes ? View.VISIBLE : View.GONE);
    if (again != null) again.setVisibility(yes ? View.GONE : View.VISIBLE);
    if (yes && now != null) told();
  }

  /** What the bars say. */
  private void told() {
    if (now == null || sliding) return;
    int of = where.total(), n = where.number(now.part, now.page);
    String c = where.name(now.part, now.from);
    chapter.setText(c.isEmpty() ? b.title : c);
    number.setText(n > 0 ? T.s("{0} of {1}", n, of) : percent(now) + "%");
    slider.span(n > 0 ? Math.max(1, of - 1) : 1000);
    slider.set(n > 0 ? n - 1 : (int) (1000 * where.before(now.part, now.from) / where.all()));
    boolean on = marks.in(now.part, now.from, now.to) != null;
    ribbon.setImageDrawable(k.glyph("reading", 23, on ? Ink.LIME : Ink.TEXT));
    ribbon.setContentDescription(on ? T.s("Take the mark off") : T.s("Mark this page"));
  }

  private void slid(int n, boolean up) {
    if (now == null) return;
    int[] to = where.pages != null ? where.page(n + 1) : where.at(n / 1000.0);
    if (up) {
      remember();
      if (where.pages != null) reach(m -> m.page(to[0], to[1]));
      else go(to[0], to[1]);
      return;
    }
    number.setText(where.pages != null ? T.s("{0} of {1}", n + 1, where.total()) : n / 10 + "%");
    // The chapter of a page is known only by where the chapters begin.
    String c = "";
    if (where.pages != null) for (int i = 0; i < where.chapters.size(); i++) if (where.start(i) <= n + 1) c = where.chapters.get(i).name;
    if (where.pages == null) c = where.name(to[0], to[1]);
    chapter.setText(c);
  }

  // ---- What can be done -----------------------------------------------------------------------------------------------------------------------------

  void bookmark() {
    if (now == null) return;
    Marks.Mark m = marks.in(now.part, now.from, now.to);
    if (m != null) marks.remove(m);
    else {
      String w = now.g == null ? "" : now.g.part.words(now.from, Math.min(now.to, now.from + 160)).replaceAll("\\s+", " ").trim();
      int leaf = !paged ? -1 : album != null ? now.part : ((Flow) v).page(now.g.part, now.part, now.from);
      marks.add(now.part, now.from, w, b.view, leaf);
    }
    marks.keep(books);
    folio.mark(m == null);
    if (controls) told();
    else k.toast(m == null ? T.s("Page marked") : T.s("Mark taken off"));
  }

  private void contents() {
    Index.open(this);
  }

  private void night() {
    // To the dark one, and back to the one that he had.
    if (look.dark()) look.paper = p.getInt("fundoClaro", 0);
    else {
      p.edit().putInt("fundoClaro", look.paper).apply();
      look.paper = p.getInt("fundoEscuro", 5);
    }
    repaper();
    chrome();
    title();
    told();
  }

  /** Only the colours change: the pages stay as they are. */
  void repaper() {
    look.keep(p);
    if (look.dark()) p.edit().putInt("fundoEscuro", look.paper).apply();
    folio.paper = Look.PAPERS[look.paper][0];
    all.setBackgroundColor(folio.paper);
    pen = null;
    shape();
  }

  /** The letters, the lines or the margins changed. */
  void restyle() {
    look.keep(p);
    shape();
  }

  void fit(boolean yes) {
    if (fitting != null) all.removeView(fitting.view);
    fitting = null;
    if (!yes) {
      chrome();
      title();
      return;
    }
    bars(false);
    fitting = new Fitting(this);
    all.addView(fitting.view, new FrameLayout.LayoutParams(k.land() ? k.dp(520) : -1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
  }

  void keep(String key, boolean yes) {
    p.edit().putBoolean(key, yes).apply();
  }

  boolean kept(String key, boolean usual) {
    return p.getBoolean(key, usual);
  }

  /** To a page that he says. */
  private void to() {
    int of = where == null ? 0 : where.total();
    if (now == null) return;
    Kit.Sheet s = k.sheet(of > 0 ? T.s("Go to the page") : T.s("Go to a part of the book"));
    EditText e = k.field(of > 0 ? T.s("1 to {0}", of) : T.s("From 0 to 100%"), "", InputType.TYPE_CLASS_NUMBER, 5);
    k.put(s.body, e);
    Runnable ok = () -> {
      int n;
      try {
        n = Integer.parseInt(e.getText().toString().trim());
      } catch (NumberFormatException none) {
        return;
      }
      s.close();
      bars(false);
      remember();
      if (of > 0) {
        final int[] to = where.page(Math.max(1, Math.min(of, n)));
        reach(m -> m.page(to[0], to[1]));
      } else {
        int[] to = where.at(Math.min(100, n) / 100.0);
        go(to[0], to[1]);
      }
    };
    k.enter(e, ok);
    s.stay(T.s("Go"), "arrow", Kit.MAIN, ok);
    s.show();
    k.keyboard(e);
  }

  private void more() {
    if (b == null) return;
    Kit.Sheet s = k.sheet(b.title);
    s.go(T.s("Listen to the book"), "sound", Kit.MAIN, this::listen);
    s.go(T.s("Go to a page"), "search", Kit.SECOND, this::to);
    s.go(b.loved ? T.s("Remove from favorites") : T.s("Favorite"), "heart", Kit.SECOND, () -> {
      b.loved = !b.loved;
      books.save(b);
      k.toast(b.loved ? T.s("In your favorites") : T.s("Removed from favorites"));
    });
    s.go(T.s("I finished this book"), "check", Kit.SECOND, this::finished);
    if (v != null && v.about.length() > 20)
      s.go(T.s("What it is about"), "info", Kit.SECOND, () -> {
        Kit.Sheet a = k.sheet(b.title);
        a.say(v.about);
        a.show();
      });
    s.go(T.s("How to read"), "play", Kit.SECOND, () -> {
      bars(false);
      hints();
    });
    k.gap(s.body, 14);
    LinearLayout c = k.col();
    k.put(s.body, c);
    k.setting(c, "sound", T.s("Volume buttons turn the page"), null, k.flip(T.s("Turn with the volume"), kept("volume", true), yes -> keep("volume", yes)));
    k.setting(c, "image", T.s("The page slides when it turns"), null, k.flip(T.s("The page slides"), kept("desliza", true), yes -> keep("desliza", yes)));
    s.show();
  }

  // ---- The end ------------------------------------------------------------------------------------------------------------------------------------------

  /** After the last page. */
  private void over() {
    if (!k.open.isEmpty()) return;
    b.done = 10000;
    books.save(b);
    Kit.Sheet s = k.sheet(T.s("The end"));
    s.say(T.s("You got to the last page of {0}.", b.title));
    Book next = following();
    if (next != null)
      s.go(T.s("Read the next one: {0}", next.title), "play", Kit.MAIN, () -> {
        b.ended = true;
        b.done = 10000;
        books.save(b);
        books.keep();
        startActivity(new Intent(this, Cabinet.class).putExtra("destino", "abrir").putExtra(BOOK, next.id));
        finish();
      });
    s.go(T.s("Finish, and back to the books"), "check", next == null ? Kit.MAIN : Kit.SECOND, this::finished);
    s.go(T.s("Stay here"), null, Kit.SECOND, () -> {});
    s.show();
  }

  private void finished() {
    b.ended = true;
    b.done = 10000;
    books.save(b);
    books.keep();
    k.toast(T.s("Marked as read~2"));
    finish();
  }

  /** The next one of the same series. Null: it is not on the shelf. */
  private Book following() {
    if (b.series.isEmpty()) return null;
    Book best = null;
    for (Book x : books.shown()) if (x != b && x.series.equalsIgnoreCase(b.series) && x.number > b.number && (best == null || x.number < best.number)) best = x;
    return best;
  }

  // ---- How to read, the first time ------------------------------------------------------------------------------------------------------------------------

  private Hints hint;

  private void hints() {
    if (hint != null) return;
    hint = new Hints(this, k, this::unhint);
    all.addView(hint, new FrameLayout.LayoutParams(-1, -1));
  }

  private void unhint() {
    if (hint != null) all.removeView(hint);
    hint = null;
  }
}
