package os.cloudpanels.reader;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.os.Process;
import java.io.*;
import java.net.SocketTimeoutException;
import java.util.*;

/**
 * The pages of the comic being read, made ready on a thread of their own: the one wanted first, then
 * the ones after it, then what is left to find out about the file. Turning a page only shows what is
 * ready already.
 */
final class Pages implements Runnable {
  /** All of it on the main thread. */
  interface Screen {
    void ready(int n);

    void trouble(int n, Throwable why);

    /** The number of pages is known, or grew. */
    void counted();

    /** The numbers were not in the order of the file: page from is page to. */
    void moved(int from, int to);
  }

  interface Picture {
    void show(Bitmap b);
  }

  static final class Leaf {
    final Bitmap pic;
    final String name;
    ArrayList<RectF> boxes;
    /** Its balloons in the order they are read. Null: nobody looked yet. */
    volatile List<Speech> words;
    boolean looking;

    Leaf(Bitmap pic, String name) {
      this.pic = pic;
      this.name = name;
    }
  }

  private static final int IDLE = -1, OPEN = -2, STEP = -3, SHARP = -4, THUMB = -5;
  private final Context app;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Book book;
  private final Stash stash;
  private final Screen screen;
  private final int limit;

  // Guarded by this.
  private final Map<Integer, Leaf> ready = new HashMap<>();
  private final Set<Integer> failed = new HashSet<>();
  private final ArrayDeque<Bitmap> spare = new ArrayDeque<>();
  private final ArrayDeque<Object[]> thumbs = new ArrayDeque<>();
  private int want, way = 1, doing = IDLE;
  private boolean opened, noOpen, noStep, ended, guided, rtl;
  private Rect sharp;
  private int sharpPage = -1, sharpWidth;
  private Picture sharpTo;

  // Only for this thread.
  private BitmapRegionDecoder regions;
  private int regionsPage = -1;
  private long told;

  /** How many pages, as far as known. Until complete, it only grows. */
  volatile int count;
  /** The same by the size of the file, before all were found. */
  volatile int about;
  volatile boolean complete;

  Pages(Context c, Book book, Stash stash, Screen screen, int limit, int first, int total) {
    app = c.getApplicationContext();
    this.book = book;
    this.stash = stash;
    this.screen = screen;
    this.limit = limit;
    want = first;
    count = total;
  }

  void start() {
    new Thread(this, "pages").start();
  }

  synchronized void panels(boolean guided, boolean rtl) {
    this.guided = guided;
    this.rtl = rtl;
  }

  // ---- From the main thread ----------------------------------------------------

  /** The page wanted now, when it is ready. Otherwise screen.ready or screen.trouble will tell. */
  synchronized Leaf want(int n, int way) {
    want = n;
    this.way = way < 0 ? -1 : 1;
    failed.clear();
    noOpen = noStep = false;
    Leaf l = ready.get(n);
    if (l == null && (doing >= 0 && doing != n || doing == SHARP || doing == THUMB)) book.drop();
    notifyAll();
    return l;
  }

  synchronized Leaf at(int n) {
    return ready.get(n);
  }

  /** Page n is on the screen and nothing else is: the ones far from it are not needed any more. */
  synchronized void settle(int n) {
    for (Iterator<Map.Entry<Integer, Leaf>> i = ready.entrySet().iterator(); i.hasNext(); ) {
      Map.Entry<Integer, Leaf> e = i.next();
      int gap = (e.getKey() - n) * way;
      if (gap >= -1 && gap <= 2) continue;
      if (spare.size() < 2 && e.getValue().pic.isMutable()) spare.add(e.getValue().pic);
      i.remove();
    }
    if (sharpPage >= 0 && sharpPage != n) sharp = null;
    notifyAll();
  }

  /**
   * Part of page n (in ten-thousandths of it) by its own full size, for when it is seen from near.
   * width: how many dots of the screen it takes.
   */
  synchronized void sharpen(int n, Rect part, int width, Picture to) {
    sharpPage = n;
    sharp = part;
    sharpWidth = width;
    sharpTo = to;
    notifyAll();
  }

  synchronized void thumb(int n, Picture to) {
    thumbs.add(new Object[] {n, to});
    notifyAll();
  }

  synchronized void noThumbs() {
    thumbs.clear();
  }

  synchronized boolean near(int n) {
    return !book.away() || ready.containsKey(n) || stash.hasPage(book.id, n);
  }

  synchronized void stop() {
    ended = true;
    book.drop();
    notifyAll();
  }

  // ---- The thread --------------------------------------------------------------

  public void run() {
    Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + Process.THREAD_PRIORITY_LESS_FAVORABLE);
    while (true) {
      int job;
      synchronized (this) {
        while (!ended && (job = pick()) == IDLE)
          try {
            wait();
          } catch (InterruptedException ignored) {
          }
        if (ended) break;
        job = pick();
        doing = job;
        book.ready();
      }
      boolean net = book.away() || job == OPEN;
      if (net) Saver.reading.incrementAndGet();
      try {
        if (job == OPEN) open();
        else if (job == STEP) step();
        else if (job == SHARP) sharp();
        else if (job == THUMB) thumb();
        else load(job);
      } catch (OutOfMemoryError e) {
        lighten();
        fail(job, e);
      } catch (InterruptedIOException e) {
        if (e instanceof SocketTimeoutException) fail(job, e); // Otherwise it was dropped on purpose.
      } catch (Throwable e) {
        fail(job, e);
      } finally {
        if (net) Saver.reading.decrementAndGet();
        synchronized (this) {
          doing = IDLE;
        }
      }
    }
    if (regions != null) regions.recycle();
    book.release();
    synchronized (this) {
      ready.clear();
      spare.clear();
    }
  }

  private int pick() {
    boolean have = ready.containsKey(want);
    if (!opened) {
      if (!have && !failed.contains(want) && stash.hasPage(book.id, want)) return want;
      if (!noOpen) return OPEN;
      return IDLE;
    }
    if (!have) return failed.contains(want) ? IDLE : want;
    if (sharp != null) return SHARP;
    if (due(want + way)) return want + way;
    if (due(want - way) && near(want - way)) return want - way;
    if (due(want + 2 * way) && roomy()) return want + 2 * way;
    if (!thumbs.isEmpty()) return THUMB;
    return complete || noStep ? IDLE : STEP;
  }

  private boolean due(int n) {
    return n >= 0 && !(complete && n >= count) && !ready.containsKey(n) && !failed.contains(n);
  }

  private static boolean roomy() {
    Runtime r = Runtime.getRuntime();
    return r.maxMemory() - r.totalMemory() + r.freeMemory() > 22L * ArchiveIndex.MB;
  }

  private void open() throws Exception {
    book.open(app, stash);
    synchronized (this) {
      opened = true;
    }
    counted(true);
  }

  private void step() throws Exception {
    book.more();
    counted(false);
  }

  private void counted(boolean now) {
    boolean whole = book.complete(), ended = whole && !complete;
    int n = book.count();
    if (whole || n > count) count = n;
    about = book.guess();
    if (whole) complete = true;
    long t = SystemClock.elapsedRealtime();
    if (ended && book.name(0).length() > 0) renumber();
    if (!ended && !now && t - told < 400) return;
    told = t;
    main.post(screen::counted);
  }

  /** The file was not in reading order after all: each page goes to its own number. */
  private void renumber() {
    synchronized (this) {
      Map<Integer, Leaf> fresh = new HashMap<>();
      boolean changed = false;
      for (Map.Entry<Integer, Leaf> e : ready.entrySet()) {
        int from = e.getKey(), to = e.getValue().name.isEmpty() ? -1 : book.find(e.getValue().name);
        if (to < 0 || to == from) {
          if (!fresh.containsKey(from)) fresh.put(from, e.getValue());
          continue;
        }
        fresh.put(to, e.getValue());
        changed = true;
        if (from == want) {
          want = to;
          main.post(() -> screen.moved(from, to));
        }
      }
      if (!changed) return;
      ready.clear();
      ready.putAll(fresh);
    }
    stash.forget(book.id);
  }

  private void load(int n) throws Exception {
    long start = SystemClock.elapsedRealtime();
    byte[] data = null;
    boolean fresh = false, known;
    synchronized (this) {
      known = opened;
    }
    if (!known || book.away() && !book.isPdf()) {
      data = stash.page(book.id, n, true);
      if (data != null)
        try {
          publish(n, new Leaf(Book.decode(data, limit, false, spare()), known ? book.name(n) : ""));
          return;
        } catch (IOException damaged) {
          stash.forget(book.id);
        }
      if (!known) return;
    }
    boolean there = book.reach(n);
    counted(there);
    if (!there) {
      // It has fewer pages than the place kept says, or this one is past the end.
      boolean mine;
      synchronized (this) {
        mine = n == want;
        failed.add(n);
      }
      if (mine) main.post(() -> screen.trouble(n, new IOException("end")));
      return;
    }
    if (book.isPdf()) {
      publish(n, new Leaf(book.draw(n, limit), ""));
      Meter.add(Meter.DECODE, SystemClock.elapsedRealtime() - start);
      return;
    }
    data = book.bytes(n);
    long read = SystemClock.elapsedRealtime();
    if (book.away()) Meter.add(Meter.FETCH, read - start);
    Bitmap pic = Book.decode(data, limit, false, spare());
    Meter.add(Meter.DECODE, SystemClock.elapsedRealtime() - read);
    publish(n, new Leaf(pic, book.name(n)));
    if (book.away()) stash.keepPage(book.id, n, data);
  }

  private synchronized Bitmap spare() {
    return spare.poll();
  }

  private void publish(int n, Leaf leaf) {
    boolean panels, manga;
    synchronized (this) {
      panels = guided;
      manga = rtl;
    }
    if (panels) leaf.boxes = Panels.detect(leaf.pic, manga);
    synchronized (this) {
      ready.put(n, leaf);
    }
    main.post(() -> screen.ready(n));
  }

  private void sharp() throws Exception {
    Rect part;
    int n, width;
    Picture to;
    synchronized (this) {
      part = sharp;
      n = sharpPage;
      width = sharpWidth;
      to = sharpTo;
      sharp = null;
    }
    if (part == null || book.isPdf()) return;
    if (regionsPage != n) {
      if (regions != null) regions.recycle();
      regions = null;
      byte[] data = book.away() ? stash.page(book.id, n, false) : book.bytes(n);
      if (data == null) return;
      regions = BitmapRegionDecoder.newInstance(data, 0, data.length, false);
      regionsPage = n;
    }
    Rect r = new Rect();
    r.set(
        part.left * regions.getWidth() / 10000,
        part.top * regions.getHeight() / 10000,
        part.right * regions.getWidth() / 10000,
        part.bottom * regions.getHeight() / 10000);
    if (r.width() < 8 || r.height() < 8) return;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inPreferredConfig = Bitmap.Config.RGB_565;
    o.inSampleSize = 1;
    while (r.width() / (o.inSampleSize * 2) >= width
        || Math.max(r.width(), r.height()) / o.inSampleSize > 2048
        || (long) r.width() * r.height() / o.inSampleSize / o.inSampleSize > 3500000L) o.inSampleSize *= 2;
    Bitmap b = regions.decodeRegion(r, o);
    if (b != null) main.post(() -> to.show(b));
  }

  private void thumb() throws Exception {
    Object[] t;
    synchronized (this) {
      t = thumbs.poll();
    }
    if (t == null) return;
    int n = (Integer) t[0];
    Picture to = (Picture) t[1];
    if (!near(n) || !book.reach(n)) return;
    byte[] data = book.isPdf() ? null : book.away() ? stash.page(book.id, n, false) : book.bytes(n);
    Bitmap b = book.isPdf() ? book.draw(n, 150) : data == null ? null : Book.decode(data, 150, false, null);
    if (b != null) main.post(() -> to.show(b));
  }

  private void fail(int job, Throwable e) {
    int n;
    boolean mine;
    synchronized (this) {
      n = want;
      if (job == OPEN) noOpen = true;
      if (job == STEP) noStep = true;
      if (job >= 0) failed.add(job);
      mine = !ready.containsKey(want) && (job == OPEN || job == want);
      if (ended) return;
    }
    if (mine) main.post(() -> screen.trouble(n, e));
  }

  /** Memory ran out: only the page being read stays. */
  private synchronized void lighten() {
    Leaf now = ready.get(want);
    ready.clear();
    spare.clear();
    thumbs.clear();
    if (now != null) ready.put(want, now);
    if (regions != null) regions.recycle();
    regions = null;
    regionsPage = -1;
    System.gc();
  }
}
