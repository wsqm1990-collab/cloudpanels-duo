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
    /** About a thousand points wide: what shows at once, and where panels and balloons are looked for. */
    final Bitmap pic;
    /** The same by its full size, one page or two, from left to right. Null: it went away, or was never here. */
    volatile Plate[] plates;
    /** There is nothing better than the picture. */
    boolean plain;
    final String name;
    /** The first page in it, and how many: with the tablet lying down, two may go side by side. */
    int first, span = 1;
    /** Where the page on the right begins, from 0 to 1. */
    float fold = 1;
    /** The cover and the wide pages never have company. */
    private boolean alone;
    /** Of two, the first one is on the right. */
    private boolean turned;
    ArrayList<RectF> boxes;
    /** Its balloons in the order they are read. Null: nobody looked yet. */
    volatile List<Speech> words;
    boolean looking;

    Leaf(Bitmap pic, String name) {
      this.pic = pic;
      this.name = name;
    }

    /** Where page n is in the picture, in parts of it. */
    RectF where(int n) {
      if (span == 1) return new RectF(0, 0, 1, 1);
      boolean left = n == first != turned;
      return new RectF(left ? 0 : fold, 0, left ? fold : 1, 1);
    }

    /** Page n by its full size. Null: it is not here. */
    Plate plate(int n) {
      Plate[] l = plates;
      return l == null || l.length != span ? null : l[span == 1 || n == first != turned ? 0 : 1];
    }

    private long bytes() {
      Plate[] l = plates;
      long n = 0;
      if (l != null) for (Plate p : l) n += p.bytes();
      return n;
    }

    /** Only the picture stays. */
    private void lose() {
      Plate[] l = plates;
      plates = null;
      if (l != null) for (Plate p : l) p.shut();
    }
  }

  /** With two at a time, what is wanted is a page and the side from which one comes to it. */
  private static final int BACK = 1 << 28, LEAP = 1 << 29;
  private static final int IDLE = -1, OPEN = -2, STEP = -3, WHOLE = -4, THUMB = -5;
  private final Context app;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final Book book;
  private final Stash stash;
  private final Screen screen;
  private final int limit;
  /** How much memory the pages by their full size may take, in all. */
  private final long most;

  // Guarded by this.
  private final Map<Integer, Leaf> ready = new HashMap<>();
  private final Set<Integer> failed = new HashSet<>();
  private final ArrayDeque<Bitmap> spare = new ArrayDeque<>();
  private final ArrayDeque<Object[]> thumbs = new ArrayDeque<>();
  private int want, way = 1, doing = IDLE;
  private boolean opened, noOpen, noStep, ended, guided, rtl, pairs;

  // Only for this thread.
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
    android.app.ActivityManager.MemoryInfo m = new android.app.ActivityManager.MemoryInfo();
    ((android.app.ActivityManager) app.getSystemService(Context.ACTIVITY_SERVICE)).getMemoryInfo(m);
    most = Math.max(20, Math.min(limit > 1200 ? 64 : 32, (m.availMem - m.threshold) / 5 / ArchiveIndex.MB)) * ArchiveIndex.MB;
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
    empty();
    failed.clear();
    want = page(want);
    if (doing >= 0) drop();
    return true;
  }

  /** What is being brought or opened now is not wanted any more. With this. */
  private void drop() {
    book.drop();
    Plate.drop(true);
  }

  /** With this. */
  private void empty() {
    for (Leaf l : ready.values()) l.lose();
    ready.clear();
    spare.clear();
  }

  /**
   * The page wanted now, when it is ready. Otherwise screen.ready or screen.trouble will tell.
   * way: 1 from the page before it, -1 from the one after, 0 from anywhere else.
   */
  synchronized Leaf want(int n, int way) {
    int before = want;
    want = key(n, way);
    this.way = way < 0 ? -1 : 1;
    failed.clear();
    noOpen = noStep = false;
    Leaf l = find(want);
    if (doing == WHOLE ? want != before : l == null && (doing >= 0 && doing != want || doing == THUMB)) drop();
    notifyAll();
    return l;
  }

  synchronized Leaf at(int n, int way) {
    return find(key(n, way));
  }

  /** Whether this one is still here, with its own picture. */
  synchronized boolean holds(Leaf l) {
    return ready.containsValue(l);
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
        if (l.first + l.span >= n && l.first <= n + 2) continue;
        spare(l.pic);
        l.lose();
        i.remove();
        continue;
      }
      int gap = (e.getKey() - n) * way;
      if (gap >= -1 && gap <= 2) continue;
      spare(e.getValue().pic);
      e.getValue().lose();
      i.remove();
    }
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
    return book.here(n) || !pairs && ready.containsKey(n) || stash.hasPage(book.id, n);
  }

  synchronized void stop() {
    ended = true;
    drop();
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
        Plate.drop(false);
      }
      boolean net = book.away() || job == OPEN;
      if (net) Saver.reading.incrementAndGet();
      try {
        if (job == OPEN) open();
        else if (job == STEP) step();
        else if (job == WHOLE) whole();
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
    book.release();
    synchronized (this) {
      empty();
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
    if (now.plates == null && !now.plain) return WHOLE;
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
    // One whose turn to come out has not come yet is not worth standing still for: when it is here, it will be told.
    return n >= 0 && !(complete && page(n) >= count) && find(n) == null && !failed.contains(n) && (!book.packed() || near(page(n)));
  }

  private static boolean roomy() {
    Runtime r = Runtime.getRuntime();
    return r.maxMemory() - r.totalMemory() + r.freeMemory() > 22L * ArchiveIndex.MB;
  }

  private void open() throws Exception {
    book.open(app, stash);
    book.unpack(() -> {
      synchronized (this) {
        notifyAll();
      }
    });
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
        for (Leaf l : ready.values()) if (l != now) l.lose();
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
          publish(n, leaf(n, data, known ? book.name(n) : ""));
          return;
        } catch (InterruptedIOException e) {
          throw e;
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
      Leaf l = new Leaf(book.draw(n, limit), "");
      l.plain = true;
      publish(n, l);
      Meter.add(Meter.DECODE, SystemClock.elapsedRealtime() - start);
      return;
    }
    data = book.bytes(n);
    long read = SystemClock.elapsedRealtime();
    if (book.away() && !book.packed()) Meter.add(Meter.FETCH, read - start);
    Leaf l = leaf(n, data, book.name(n));
    Meter.add(Meter.DECODE, SystemClock.elapsedRealtime() - read);
    publish(n, l);
    if (book.away()) stash.keepPage(book.id, n, data);
  }

  /** How large the picture of a page is: what serves for the eye while the full page is not here, and to find panels and letters. */
  private float side() {
    return limit > 1200 ? 1700 : 1650;
  }

  private static final float AREA = 1700000;

  /** The page, and its picture. A page that comes long before its turn may be only the picture: the rest is for when it is wanted. */
  private Leaf leaf(int n, byte[] data, String name) throws IOException {
    boolean whole;
    synchronized (this) {
      whole = n == page(want) || kept() + 12L * ArchiveIndex.MB < most;
    }
    Plate p = whole ? plate(data) : null;
    Bitmap b = p == null ? null : p.picture(side(), AREA, spare(), false);
    if (b == null && p != null) p.shut();
    Leaf l = new Leaf(b != null ? b : Book.decode(data, limit, false, spare()), name);
    if (b != null) l.plates = new Plate[] {p};
    else l.plain = whole;
    return l;
  }

  /** Null: this one is only seen as Android opens it. */
  private static Plate plate(byte[] data) throws IOException {
    Plate p = Plate.of(data, true);
    if (p == null && Plate.dropped()) throw new InterruptedIOException();
    return p;
  }

  /** How much the full pages that are here take. With this. */
  private long kept() {
    long n = 0;
    for (Leaf l : ready.values()) n += l.bytes();
    return n;
  }

  /** What is more than the memory allows goes away, the farthest from the page being read first. With this. */
  private void fit() {
    Leaf now = find(want);
    while (kept() > most) {
      Leaf far = null;
      for (Leaf l : ready.values()) if (l != now && l.plates != null && (far == null || Math.abs(l.first - page(want)) > Math.abs(far.first - page(want)))) far = l;
      if (far == null) return;
      far.lose();
    }
  }

  /** The file of page n, from wherever it is. Null: it is not here any more. */
  private byte[] data(int n) throws Exception {
    byte[] b = book.away() ? stash.page(book.id, n, false) : null;
    if (b != null) return b;
    if (!reach(n)) return null;
    b = book.bytes(n);
    if (book.away()) stash.keepPage(book.id, n, b);
    return b;
  }

  /** The page on the screen by its full size: what there was of it was only the picture. */
  private void whole() throws Exception {
    Leaf l;
    synchronized (this) {
      l = find(want);
    }
    if (l == null) return;
    Plate[] all = new Plate[l.span];
    boolean dropped = false;
    try {
      for (int i = 0; i < l.span; i++) {
        byte[] b = data(l.first + i);
        Plate p = b == null ? null : plate(b);
        if (p == null) return;
        all[l.turned ? l.span - 1 - i : i] = p;
      }
      synchronized (this) {
        if (!ready.containsValue(l)) return;
        l.plates = all;
        all = null;
        fit();
      }
    } catch (InterruptedIOException e) {
      dropped = true;
      throw e;
    } finally {
      if (l.plates == null && !dropped) l.plain = true; // Another time it would be the same.
      if (all != null) for (Plate p : all) if (p != null) p.shut();
    }
    main.post(() -> screen.ready(l.first));
  }

  /** One page of two. */
  private static final class Half {
    final Plate plate;
    final Bitmap pic;
    final int w, h;

    Half(Plate p, Bitmap b) {
      plate = p;
      pic = b;
      w = p != null ? p.w : b.getWidth();
      h = p != null ? p.h : b.getHeight();
    }

    void shut() {
      if (plate != null) plate.shut();
    }
  }

  /** Page n and the one that goes with it, side by side as in an open comic. */
  private void two(int key) throws Exception {
    int n = page(key);
    boolean back = (key & BACK) != 0, leap = (key & LEAP) != 0;
    Half one = single(n);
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
    boolean alone = n == 0 || one.w >= one.h;
    // Forward, the next one; backward, the one before. Straight to a page: the even ones are on the left.
    int[] who = back ? new int[] {n - 1} : leap && n % 2 == 0 ? new int[] {n - 1, n + 1} : new int[] {n + 1};
    try {
      for (int i = 0; !alone && l == null && i < who.length; i++) {
        if (who[i] < 1) continue;
        Half other;
        try {
          other = single(who[i]);
        } catch (InterruptedIOException e) {
          throw e;
        } catch (IOException e) {
          if (Trouble.passes(e)) throw e;
          continue; // It is damaged: this one goes without company.
        }
        if (other == null) continue;
        if (other.w < other.h) l = who[i] < n ? join(who[i], other, one) : join(n, one, other);
        else other.shut();
      }
      if (l == null) {
        Bitmap b = one.pic != null ? one.pic : one.plate.picture(side(), AREA, spare(), false);
        if (b == null) throw new OutOfMemoryError();
        l = new Leaf(b, book.name(n));
        l.first = n;
        l.alone = alone;
        if (one.plate != null) l.plates = new Plate[] {one.plate};
        else l.plain = true;
      }
    } finally {
      if (l == null) one.shut();
    }
    synchronized (this) {
      if (!pairs) {
        l.lose(); // The tablet was turned in the meantime.
        return;
      }
      ready.put(key, l);
      fit();
    }
    main.post(() -> screen.ready(n));
  }

  private Leaf join(int first, Half a, Half b) {
    boolean manga;
    synchronized (this) {
      manga = rtl;
    }
    Half left = manga ? b : a, right = manga ? a : b;
    float h = Math.min(limit > 1200 ? 1300 : 900, Math.max(left.h, right.h));
    float lw = left.w * h / left.h, rw = right.w * h / right.h, s = Math.min(1, 2040 / (lw + rw));
    int w = Math.round((lw + rw) * s), fold = Math.round(lw * s), high = Math.round(h * s);
    Bitmap both = Plate.paper(w, high, spare());
    set(left, both, 0, fold, high);
    set(right, both, fold, w - fold, high);
    Leaf l = new Leaf(both, book.name(first));
    l.first = first;
    l.span = 2;
    l.fold = fold / (float) w;
    l.turned = manga;
    if (left.plate != null && right.plate != null) l.plates = new Plate[] {left.plate, right.plate};
    else {
      l.plain = true;
      left.shut();
      right.shut();
    }
    return l;
  }

  private static void set(Half p, Bitmap on, int x, int w, int h) {
    if (p.plate != null) p.plate.part(on, x, 0, w, h, 0, 0, p.plate.pw / (double) w, p.plate.ph / (double) h, false);
    else new Canvas(on).drawBitmap(p.pic, null, new Rect(x, 0, x + w, h), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG));
  }

  /** Page n, to go beside another. Null: the comic ends before it. */
  private Half single(int n) throws Exception {
    long start = SystemClock.elapsedRealtime();
    int side = Math.min(limit, 1150);
    byte[] data = null;
    if (book.away() && !book.isPdf()) data = stash.page(book.id, n, true);
    if (data != null)
      try {
        Plate p = plate(data);
        return new Half(p, p != null ? null : Book.decode(data, side, false, null));
      } catch (InterruptedIOException e) {
        throw e;
      } catch (IOException damaged) {
        stash.forget(book.id);
      }
    boolean there = reach(n);
    counted(there);
    if (!there) return null;
    if (book.isPdf()) return new Half(null, book.draw(n, side));
    data = book.bytes(n);
    long read = SystemClock.elapsedRealtime();
    if (book.away() && !book.packed()) Meter.add(Meter.FETCH, read - start);
    Plate p = plate(data);
    Half q = new Half(p, p != null ? null : Book.decode(data, side, false, null));
    Meter.add(Meter.DECODE, SystemClock.elapsedRealtime() - read);
    if (book.away()) stash.keepPage(book.id, n, data);
    return q;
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
      if (pairs) {
        leaf.lose(); // The tablet was turned in the meantime.
        return;
      }
      ready.put(n, leaf);
      fit();
    }
    main.post(() -> screen.ready(n));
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
    byte[] data = book.isPdf() ? null : book.here(n) ? book.bytes(n) : stash.page(book.id, n, false);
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
    for (Leaf l : ready.values()) if (l != now) l.lose();
    ready.clear();
    spare.clear();
    thumbs.clear();
    if (now != null) ready.put(want, now);
    System.gc();
  }
}
