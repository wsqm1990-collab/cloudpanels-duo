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
    /** The first page in it, and how many: with the tablet lying down, two may go side by side. */
    int first, span = 1;
    /** Where the page on the right begins, from 0 to 1, and whether the first one is there. */
    private float fold = 1;
    private boolean manga;
    /** The cover and the wide pages never have company. */
    private boolean alone;
    ArrayList<RectF> boxes;
    /** Its balloons in the order they are read. Null: nobody looked yet. */
    volatile List<Speech> words;
    boolean looking;

    Leaf(Bitmap pic, String name) {
      this.pic = pic;
      this.name = name;
    }

  }

  /** With two at a time, what is wanted is a page and the side from which one comes to it. */
  private static final int BACK = 1 << 28, LEAP = 1 << 29;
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
  private boolean opened, noOpen, noStep, ended, guided, rtl, pairs;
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
  /** The pages of this file are in no order: all of them are being found, to know which one is the first. */
  volatile boolean sorting;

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

  /** One page at a time, or two. True: it changed, and what was ready does not serve any more. */
  synchronized boolean pairs(boolean on, boolean rtl) {
    boolean other = on != pairs || on && rtl != this.rtl;
    pairs = on;
    this.rtl = rtl;
    if (!other) return false;
    ready.clear();
    spare.clear();
    failed.clear();
    sharp = null;
    want = page(want);
    if (doing >= 0) book.drop();
    return true;
  }

  /**
   * The page wanted now, when it is ready. Otherwise screen.ready or screen.trouble will tell.
   * way: 1 from the page before it, -1 from the one after, 0 from anywhere else.
   */
  synchronized Leaf want(int n, int way) {
    want = key(n, way);
    this.way = way < 0 ? -1 : 1;
    failed.clear();
    noOpen = noStep = false;
    Leaf l = find(want);
    if (l == null && (doing >= 0 && doing != want || doing == SHARP || doing == THUMB)) book.drop();
    notifyAll();
    return l;
  }

  synchronized Leaf at(int n, int way) {
    return find(key(n, way));
  }

  private int key(int n, int way) {
    return !pairs || n <= 0 ? n : way < 0 ? n | BACK : way == 0 ? n | LEAP : n;
  }

  private static int page(int key) {
    return key < 0 ? key : key & ~(BACK | LEAP);
  }

  /** What is ready for this, even if it was made ready for something else. */
  private Leaf find(int key) {
    Leaf l = ready.get(key);
    if (l != null || !pairs) return l;
    int n = page(key);
    for (Leaf q : ready.values()) {
      boolean sure = q.span == 2 || q.alone;
      if ((key & LEAP) != 0 ? n >= q.first && n < q.first + q.span : sure && n == ((key & BACK) != 0 ? q.first + q.span - 1 : q.first)) return q;
    }
    return null;
  }

  /** Page n is on the screen and nothing else is: the ones far from it are not needed any more. */
  synchronized void settle(int n) {
    for (Iterator<Map.Entry<Integer, Leaf>> i = ready.entrySet().iterator(); i.hasNext(); ) {
      Map.Entry<Integer, Leaf> e = i.next();
      if (pairs) {
        Leaf l = e.getValue();
        if (l.first + l.span < n || l.first > n + 2) i.remove();
        continue;
      }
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
    return !book.away() || !pairs && ready.containsKey(n) || stash.hasPage(book.id, n);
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
        else if (paired()) two(job);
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
    Leaf now = find(want);
    boolean have = now != null;
    if (!opened) {
      if (!have && !pairs && !failed.contains(want) && stash.hasPage(book.id, want)) return want;
      if (!noOpen) return OPEN;
      return IDLE;
    }
    if (!have) return failed.contains(want) ? IDLE : want;
    if (sharp != null) return SHARP;
    if (pairs) {
      int next = key(now.first + now.span, 1), last = now.first > 0 ? key(now.first - 1, -1) : IDLE;
      int one = way > 0 ? next : last, other = way > 0 ? last : next;
      if (due(one)) return one;
      if (due(other) && near(page(other))) return other;
      if (!thumbs.isEmpty()) return THUMB;
      return complete || noStep ? IDLE : STEP;
    }
    if (due(want + way)) return want + way;
    if (due(want - way) && near(want - way)) return want - way;
    if (due(want + 2 * way) && roomy()) return want + 2 * way;
    if (!thumbs.isEmpty()) return THUMB;
    return complete || noStep ? IDLE : STEP;
  }

  private synchronized boolean paired() {
    return pairs;
  }

  private boolean due(int n) {
    return n >= 0 && !(complete && page(n) >= count) && find(n) == null && !failed.contains(n);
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

  /** Page n is found, and its number is sure. False: there is no such page. */
  private boolean reach(int n) throws Exception {
    try {
      while (!book.firm(n)) {
        boolean more = book.more();
        sorting = more && book.mixed();
        counted(false);
        if (!more) break;
      }
    } finally {
      sorting = false;
    }
    return n >= 0 && n < book.count();
  }

  /** The file was not in reading order after all: each page goes to its own number. */
  private void renumber() {
    synchronized (this) {
      if (pairs) {
        // Who is beside whom changed too: all of it again, from the page being read.
        Leaf now = find(want);
        int from = page(want), to = now == null || now.name.isEmpty() ? from : book.find(now.name);
        boolean same = true;
        for (Leaf l : ready.values()) same &= l.name.isEmpty() || book.find(l.name) == l.first;
        if (same) return;
        int at = to < 0 ? from : to;
        ready.clear();
        want = key(at, 0);
        main.post(() -> screen.moved(now == null ? from : now.first, at));
        stash.forget(book.id);
        return;
      }
      Map<Integer, Leaf> fresh = new HashMap<>();
      boolean changed = false;
      for (Map.Entry<Integer, Leaf> e : ready.entrySet()) {
        int from = e.getKey(), to = e.getValue().name.isEmpty() ? -1 : book.find(e.getValue().name);
        if (to < 0 || to == from) {
          if (!fresh.containsKey(from)) fresh.put(from, e.getValue());
          continue;
        }
        fresh.put(to, e.getValue());
        e.getValue().first = to;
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
    boolean there = reach(n);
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

  /** Page n and the one that goes with it, side by side as in an open comic. */
  private void two(int key) throws Exception {
    int n = page(key);
    boolean back = (key & BACK) != 0, leap = (key & LEAP) != 0;
    Bitmap one = single(n);
    if (one == null) {
      boolean mine;
      synchronized (this) {
        mine = key == want;
        failed.add(key);
      }
      if (mine) main.post(() -> screen.trouble(n, new IOException("end")));
      return;
    }
    Leaf l = null;
    boolean alone = n == 0 || one.getWidth() >= one.getHeight();
    // Forward, the next one; backward, the one before. Straight to a page: the even ones are on the left.
    int[] who = back ? new int[] {n - 1} : leap && n % 2 == 0 ? new int[] {n - 1, n + 1} : new int[] {n + 1};
    for (int i = 0; !alone && l == null && i < who.length; i++) {
      if (who[i] < 1) continue;
      Bitmap other;
      try {
        other = single(who[i]);
      } catch (InterruptedIOException e) {
        throw e;
      } catch (IOException e) {
        if (Trouble.passes(e)) throw e;
        continue; // It is damaged: this one goes without company.
      }
      if (other == null) continue;
      if (other.getWidth() < other.getHeight()) l = who[i] < n ? join(who[i], other, one) : join(n, one, other);
      spare(other);
    }
    if (l == null) {
      l = new Leaf(one, book.name(n));
      l.first = n;
      l.alone = alone;
    } else spare(one);
    synchronized (this) {
      if (!pairs) return;
      ready.put(key, l);
    }
    main.post(() -> screen.ready(n));
  }

  private Leaf join(int first, Bitmap a, Bitmap b) {
    boolean manga;
    synchronized (this) {
      manga = rtl;
    }
    Bitmap left = manga ? b : a, right = manga ? a : b;
    float h = Math.min(limit > 1200 ? 1300 : 900, Math.max(left.getHeight(), right.getHeight()));
    float lw = left.getWidth() * h / left.getHeight(), rw = right.getWidth() * h / right.getHeight(), s = Math.min(1, 2040 / (lw + rw));
    int w = Math.round((lw + rw) * s), fold = Math.round(lw * s), high = Math.round(h * s);
    Bitmap both = Bitmap.createBitmap(w, high, Bitmap.Config.RGB_565);
    Canvas c = new Canvas(both);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    c.drawBitmap(left, null, new Rect(0, 0, fold, high), p);
    c.drawBitmap(right, null, new Rect(fold, 0, w, high), p);
    Leaf l = new Leaf(both, book.name(first));
    l.first = first;
    l.span = 2;
    l.fold = fold / (float) w;
    l.manga = manga;
    return l;
  }

  /** Page n as a picture. Null: the comic ends before it. */
  private Bitmap single(int n) throws Exception {
    long start = SystemClock.elapsedRealtime();
    int side = Math.min(limit, 1150);
    if (book.away() && !book.isPdf()) {
      byte[] kept = stash.page(book.id, n, true);
      if (kept != null)
        try {
          return Book.decode(kept, side, false, spare());
        } catch (IOException damaged) {
          stash.forget(book.id);
        }
    }
    boolean there = reach(n);
    counted(there);
    if (!there) return null;
    if (book.isPdf()) return book.draw(n, side);
    byte[] data = book.bytes(n);
    long read = SystemClock.elapsedRealtime();
    if (book.away()) Meter.add(Meter.FETCH, read - start);
    Bitmap b = Book.decode(data, side, false, spare());
    Meter.add(Meter.DECODE, SystemClock.elapsedRealtime() - read);
    if (book.away()) stash.keepPage(book.id, n, data);
    return b;
  }

  private synchronized Bitmap spare() {
    return spare.poll();
  }

  private synchronized void spare(Bitmap b) {
    if (spare.size() < 2 && b.isMutable()) spare.add(b);
  }

  private void publish(int n, Leaf leaf) {
    boolean panels, manga;
    synchronized (this) {
      panels = guided;
      manga = rtl;
    }
    if (panels) leaf.boxes = Panels.detect(leaf.pic, manga);
    leaf.first = n;
    synchronized (this) {
      if (pairs) return; // The tablet was turned in the meantime.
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
    Leaf l = null;
    synchronized (this) {
      if (pairs) for (Leaf q : ready.values()) if (q.first == n && q.span == 2) l = q;
    }
    Bitmap b = l == null ? region(n, part, width) : both(l, part, width);
    if (b != null) main.post(() -> to.show(b));
  }

  /** The same with two pages side by side: the part may take some of each. */
  private Bitmap both(Leaf l, Rect part, int width) throws Exception {
    int w = Math.max(16, Math.min(width, 2000)), h = Math.round(w * (part.height() * (float) l.pic.getHeight()) / (part.width() * (float) l.pic.getWidth()));
    float s = Math.min(1, (float) Math.sqrt(3000000.0 / Math.max(1, (long) w * h)));
    w = Math.round(w * s);
    h = Math.round(Math.min(2040, h * s));
    if (h < 8) return null;
    Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
    Canvas c = new Canvas(out);
    float fold = l.fold * 10000, k = w / (float) part.width();
    for (int i = 0; i < 2; i++) {
      float from = i == 0 ? 0 : fold, till = i == 0 ? fold : 10000, a = Math.max(part.left, from), b = Math.min(part.right, till);
      if (b - a < 10) continue;
      Rect mine = new Rect(Math.round((a - from) * 10000 / (till - from)), part.top, Math.round((b - from) * 10000 / (till - from)), part.bottom);
      Bitmap q = region(i == 0 != l.manga ? l.first : l.first + 1, mine, Math.round((b - a) * k));
      if (q == null) return null;
      c.drawBitmap(q, null, new RectF((a - part.left) * k, 0, (b - part.left) * k, h), new Paint(Paint.FILTER_BITMAP_FLAG));
      q.recycle();
    }
    return out;
  }

  private Bitmap region(int n, Rect part, int width) throws Exception {
    if (regionsPage != n) {
      if (regions != null) regions.recycle();
      regions = null;
      regionsPage = -1;
      byte[] data = book.away() ? stash.page(book.id, n, false) : book.bytes(n);
      if (data == null) return null;
      regions = BitmapRegionDecoder.newInstance(data, 0, data.length, false);
      regionsPage = n;
    }
    Rect r = new Rect();
    r.set(
        part.left * regions.getWidth() / 10000,
        part.top * regions.getHeight() / 10000,
        part.right * regions.getWidth() / 10000,
        part.bottom * regions.getHeight() / 10000);
    if (r.width() < 8 || r.height() < 8) return null;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inPreferredConfig = Bitmap.Config.RGB_565;
    o.inSampleSize = 1;
    while (r.width() / (o.inSampleSize * 2) >= width
        || Math.max(r.width(), r.height()) / o.inSampleSize > 2048
        || (long) r.width() * r.height() / o.inSampleSize / o.inSampleSize > 3500000L) o.inSampleSize *= 2;
    return regions.decodeRegion(r, o);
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
      n = page(want);
      if (job == OPEN) noOpen = true;
      if (job == STEP) noStep = true;
      if (job >= 0) failed.add(job);
      mine = find(want) == null && (job == OPEN || job == want);
      if (ended) return;
    }
    if (mine) main.post(() -> screen.trouble(n, e));
  }

  /** Memory ran out: only the page being read stays. */
  private synchronized void lighten() {
    Leaf now = find(want);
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
