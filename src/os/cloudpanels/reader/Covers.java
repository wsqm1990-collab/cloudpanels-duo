package os.cloudpanels.reader;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;

/**
 * The covers on the shelves. Each one is made once, from the first page, and kept small on the
 * tablet, the ones on the screen first, and never while reading. A few are looked for at the same
 * time: in a CBR with its pages in no order, all of them have to be found to know which one is the cover.
 */
final class Covers {
  interface Frame {
    /** Still showing this comic, and on the screen. */
    boolean wants(String id);

    void cover(Bitmap b);
  }

  private static final class Ask {
    final Book book;
    final Frame frame;
    final boolean make;

    Ask(Book b, Frame f, boolean make) {
      book = b;
      frame = f;
      this.make = make;
    }
  }

  private final Context app;
  private final Stash stash;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final LruCache<String, Bitmap> memory =
      new LruCache<String, Bitmap>(6 * ArchiveIndex.MB) {
        protected int sizeOf(String k, Bitmap b) {
          return b.getByteCount();
        }
      };
  private final ArrayDeque<Ask> quick = new ArrayDeque<>(), slow = new ArrayDeque<>();
  private final Set<String> hopeless = new HashSet<>();
  private final List<Book> making = new ArrayList<>();
  /** The ones being made, and who else asked for each. */
  private final Map<String, List<Ask>> busy = new HashMap<>();
  /** Big ones with the pages in no order, left half looked through when they went off the screen. */
  private final Map<String, Book> aside = new LinkedHashMap<>();
  private final Object brush = new Object();
  private boolean paused, ended;
  private static final int HANDS = 3;
  /** Whether covers may be brought from MEGA (each one is a whole page). */
  volatile boolean fetch = true;

  Covers(Context c, Stash stash) {
    app = c.getApplicationContext();
    this.stash = stash;
    new Thread(this::reading, "covers").start();
    for (int i = 0; i < HANDS; i++) new Thread(this::making, "covers-new").start();
  }

  /** The cover if it is at hand. Otherwise it goes to the frame later, if there is one. */
  Bitmap get(Book b, Frame f) {
    return get(b, f, true);
  }

  /** make: whether it is worth making one, when there is none yet. */
  Bitmap get(Book b, Frame f, boolean make) {
    Bitmap hit = memory.get(b.id);
    if (hit != null) return hit;
    synchronized (this) {
      if (hopeless.contains(b.id)) return null;
      quick.addFirst(new Ask(b, f, make));
      notifyAll();
    }
    return null;
  }

  synchronized void pause(boolean yes) {
    paused = yes;
    if (yes) {
      slow.clear();
      for (Book b : making) b.drop();
    }
    notifyAll();
  }

  synchronized void close() {
    ended = true;
    pause(true);
    memory.evictAll();
    final List<Book> all = new ArrayList<>(aside.values());
    aside.clear();
    new Thread(
            () -> {
              for (Book b : all) b.release();
            },
            "covers-end")
        .start();
  }

  synchronized void clear() {
    memory.evictAll();
    hopeless.clear();
  }

  /** Whether this comic has its true cover here. Looks at the card: not on the main thread. */
  boolean has(Book b) {
    return b.sample || stash.cover(b.id).length() > 0;
  }

  /** The cover of the comic being read, for when it was opened in the middle. Not on the main thread. */
  void now(Book b) {
    if (has(b)) return;
    Book own = b.own();
    try {
      boolean here = here(own);
      if (!here && !(fetch && Net.free(app))) return;
      own.ready();
      make(own, here, null);
    } catch (Throwable another) {
      return; // Another time: this one was not asked for.
    } finally {
      own.release();
    }
  }

  /** The first page was read anyway. */
  void made(Book b, Bitmap page) {
    if (b.sample || stash.cover(b.id).length() > 0) return;
    try {
      keep(b.id, page);
    } catch (Throwable ignored) {
    }
  }

  private Bitmap keep(String id, Bitmap page) throws IOException {
    int w = 240, h = Math.max(60, Math.min(480, Math.round(240f * page.getHeight() / page.getWidth())));
    // Android makes a photo out of 16 bits darker and greener than it was: only the one that stays in the memory is of 16.
    Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(small);
    c.drawColor(Color.WHITE);
    c.drawBitmap(page, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    small.compress(Bitmap.CompressFormat.JPEG, 84, out);
    stash.keepCover(id, out.toByteArray());
    Bitmap slim = small.copy(Bitmap.Config.RGB_565, false);
    return slim == null ? small : slim;
  }

  // ---- What is on the tablet already ------------------------------------------------

  private void reading() {
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT + 2);
    while (true) {
      Ask a;
      synchronized (this) {
        while (quick.isEmpty() && !ended) rest();
        if (ended) return;
        a = quick.pollFirst();
        while (quick.size() > 60) quick.pollLast(); // Gone by while scrolling.
      }
      if (!a.frame.wants(a.book.id)) continue;
      File f = stash.cover(a.book.id);
      // One from before may be another page of it, when it is a CBR. Any other kind shows it until it is looked at again.
      boolean doubt = f.length() == 0;
      if (doubt && !a.book.ext.matches("cbr|rar")) f = stash.olderCover(a.book.id);
      Bitmap b = small(f);
      if (b != null) give(a, b);
      if (b == null || doubt)
        synchronized (this) {
          if (!paused && a.make) slow.addFirst(a);
          while (slow.size() > 24) slow.pollLast();
          notifyAll();
        }
    }
  }

  private static Bitmap small(File f) {
    if (f.length() == 0) return null;
    try {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inPreferredConfig = Bitmap.Config.RGB_565;
      return BitmapFactory.decodeFile(f.getPath(), o);
    } catch (Throwable damaged) {
      return null;
    }
  }

  private Bitmap kept(String id) {
    return small(stash.cover(id));
  }

  private void give(Ask a, Bitmap b) {
    memory.put(a.book.id, b);
    main.post(
        () -> {
          if (a.frame.wants(a.book.id)) a.frame.cover(b);
        });
  }

  // ---- What must be made --------------------------------------------------------------

  private void making() {
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
    while (true) {
      Ask a;
      synchronized (this) {
        while ((slow.isEmpty() || paused) && !ended) rest();
        if (ended) return;
        a = slow.pollFirst();
        if (busy.containsKey(a.book.id)) {
          busy.get(a.book.id).add(a); // Another hand has it, and will give it to this one too.
          continue;
        }
      }
      if (!a.frame.wants(a.book.id)) continue;
      boolean here = here(a.book);
      if (!here && !(fetch && Net.free(app))) continue;
      Book own;
      synchronized (this) {
        if (paused) continue;
        if (busy.containsKey(a.book.id)) {
          busy.get(a.book.id).add(a);
          continue;
        }
        own = aside.remove(a.book.id);
        if (own == null) own = a.book.own();
        busy.put(own.id, new ArrayList<>());
        making.add(own);
        own.ready();
      }
      Bitmap cover = null;
      try {
        cover = make(own, here, a);
      } catch (Throwable e) {
        synchronized (this) {
          // Without a connection, another time. A file that can not be read has no cover.
          if (!paused && !(e instanceof InterruptedIOException) && !Trouble.passes(e)) hopeless.add(own.id);
        }
        if (Trouble.passes(e)) SystemClock.sleep(3000);
      } finally {
        List<Ask> all;
        synchronized (this) {
          making.remove(own);
          all = busy.remove(own.id);
        }
        if (cover != null || !shelve(own)) own.release();
        if (cover != null) {
          give(a, cover);
          for (Ask o : all) give(o, cover);
        }
      }
    }
  }

  /** Whether anybody still shows this one and has no cover for it. */
  private boolean wanted(Ask a) {
    if (a.frame.wants(a.book.id)) return true;
    List<Ask> all;
    synchronized (this) {
      List<Ask> q = busy.get(a.book.id);
      all = q == null ? new ArrayList<>() : new ArrayList<>(q);
    }
    for (Ask o : all) if (o.frame.wants(o.book.id)) return true;
    return false;
  }

  /** What was found of a long one is kept for when it is on the screen again. */
  private boolean shelve(Book own) {
    if (!own.mixed()) return false;
    Book old = null;
    synchronized (this) {
      if (ended) return false;
      aside.put(own.id, own);
      if (aside.size() > 8) old = aside.remove(aside.keySet().iterator().next());
    }
    if (old != null) old.release();
    return true;
  }

  private boolean here(Book b) {
    return b.local != null || Saver.saved(app, b.remote.node) != null || stash.hasPage(b.id, 0);
  }

  /** The true first page, small, and kept. Null: it is not worth it now. a: who asked for it. */
  private Bitmap make(Book own, boolean here, Ask a) throws Exception {
    byte[] data = own.local == null ? stash.page(own.id, 0, false) : null;
    if (data == null) {
      if (own.isPdf() && !here) return null; // The whole file only for its cover: no.
      own.open(app, stash);
      if (!own.isRar() && stash.trust(own.id)) return kept(own.id); // The one from before was right.
      if (own.isPdf()) {
        synchronized (brush) {
          return own.reach(0) ? keep(own.id, own.draw(0, 400)) : null;
        }
      }
      for (int n = 1; !own.firm(0) && own.more(); n++)
        if (a != null && n % 6 == 0 && !wanted(a)) return null; // It went off the screen: the others first.
      if (own.count() == 0) return null;
      synchronized (brush) {
        data = own.glance(0);
      }
      if (own.away()) stash.keepPage(own.id, 0, data); // Opening it will be immediate too.
    }
    synchronized (brush) { // One picture in memory at a time.
      return keep(own.id, Book.decode(data, 310, false, null));
    }
  }

  private void rest() {
    try {
      wait();
    } catch (InterruptedException ignored) {
    }
  }
}
