package os.cloudpanels.reader;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;

/**
 * The covers on the shelves. Each one is made once, from the first page, and kept small on the
 * tablet. They are made one at a time, the ones on the screen first, and never while reading.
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
  private boolean paused, ended;
  private Book making;
  /** Whether covers may be brought from MEGA (each one is a whole page). */
  volatile boolean fetch = true;

  Covers(Context c, Stash stash) {
    app = c.getApplicationContext();
    this.stash = stash;
    new Thread(this::reading, "covers").start();
    new Thread(this::making, "covers-new").start();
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
      if (making != null) making.drop();
    }
    notifyAll();
  }

  synchronized void close() {
    ended = true;
    pause(true);
    memory.evictAll();
  }

  synchronized void clear() {
    memory.evictAll();
    hopeless.clear();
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
    Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
    Canvas c = new Canvas(small);
    c.drawColor(Color.WHITE);
    c.drawBitmap(page, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    small.compress(Bitmap.CompressFormat.JPEG, 84, out);
    stash.keepCover(id, out.toByteArray());
    return small;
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
      Bitmap b = null;
      if (f.length() > 0)
        try {
          BitmapFactory.Options o = new BitmapFactory.Options();
          o.inPreferredConfig = Bitmap.Config.RGB_565;
          b = BitmapFactory.decodeFile(f.getPath(), o);
        } catch (Throwable ignored) {
        }
      if (b != null) give(a, b);
      else
        synchronized (this) {
          if (!paused && a.make) slow.addFirst(a);
          while (slow.size() > 24) slow.pollLast();
          notifyAll();
        }
    }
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
      }
      if (!a.frame.wants(a.book.id)) continue;
      Book own = a.book.own();
      boolean here = own.local != null || Saver.saved(app, own.remote.node) != null || stash.hasPage(own.id, 0);
      if (!here && !(fetch && Net.free(app))) continue;
      synchronized (this) {
        if (paused) continue;
        making = own;
        own.ready();
      }
      try {
        byte[] data = own.local == null ? stash.page(own.id, 0, false) : null;
        Bitmap page;
        if (data != null) page = Book.decode(data, 310, false, null);
        else {
          if (own.isPdf() && !here) continue; // The whole file only for its cover: no.
          own.open(app, stash);
          if (own.isPdf()) page = own.reach(0) ? own.draw(0, 400) : null;
          else {
            if (!own.reach(0)) continue;
            data = own.bytes(0);
            if (own.away()) stash.keepPage(own.id, 0, data); // Opening it will be immediate too.
            page = Book.decode(data, 310, false, null);
          }
        }
        if (page != null) give(a, keep(own.id, page));
      } catch (Throwable e) {
        synchronized (this) {
          // Without a connection, another time. A file that can not be read has no cover.
          if (!paused && !(e instanceof InterruptedIOException) && !Trouble.passes(e)) hopeless.add(own.id);
        }
        if (Trouble.passes(e)) SystemClock.sleep(3000);
      } finally {
        synchronized (this) {
          making = null;
        }
        own.release();
      }
    }
  }

  private void rest() {
    try {
      wait();
    } catch (InterruptedException ignored) {
    }
  }
}
