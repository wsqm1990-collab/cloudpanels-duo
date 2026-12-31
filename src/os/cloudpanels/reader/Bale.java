package os.cloudpanels.reader;

import android.content.Context;
import android.os.Process;
import android.os.SystemClock;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.Calm;
import os.cloudpanels.play.Sack;

/**
 * A comic that was packed as one: a CB7, or a CBR made as a block. No page can be taken out alone, so all of them come out in the order
 * they are in, each to a file of its own, while the first ones are already being read. They stay on the tablet until another comic like it
 * is opened: until then, this one opens again at once, also without a connection.
 */
final class Bale {
  private static final class Page {
    String name;
    long size;
    /** Its number for who reads. */
    int number;
    /** Its place in the file, among all that is there; and how much comes out until it is whole. */
    int turn;
    long until;
    volatile boolean here;
  }

  private static final String FOLDER = "fardo", ASIDE = "fardo-volume", LIST = "lista";
  private static final int MARK = 0x46415244;
  /** Only one comes out at a time. Whoever has this may write in the folder, and empty it. */
  private static final Object HANDS = new Object(), OTHERS = new Object();
  /** How many pages somebody who reads is waiting for. */
  private static final java.util.concurrent.atomic.AtomicInteger waited = new java.util.concurrent.atomic.AtomicInteger();

  private final Context app;
  private final String id;
  private final File local;
  private final Cloud far;
  private final long length;
  /** Nobody is reading it: it is looked through for its tip. It has a folder of its own, and is never in the way of who reads. */
  private final boolean aside;
  /** In the order they are read. */
  private final ArrayList<Page> pages = new ArrayList<>();
  private volatile File folder;
  private volatile Runnable news;

  // The one that takes them out. Guarded by this.
  private Thread hand;
  private Flow flow;
  private Throwable trouble;
  private volatile boolean closed;
  /** How much came out since it began, and how much of that before the page of now. */
  private volatile long done, began;
  private volatile Page now;
  /** The page somebody waits for, and how much was still to come when he began. */
  private volatile Page wanted;
  private volatile long ahead;
  private volatile int drops, allowed;

  private Bale(Context c, String id, File local, Cloud far, boolean aside) {
    app = c.getApplicationContext();
    this.aside = aside;
    this.id = id;
    this.local = local;
    this.far = local != null ? null : far.twin();
    length = local != null ? local.length() : far.size();
  }

  /** local: the file, when it is on the tablet. far: where it is in MEGA, when it is not. */
  static Bale of(Context c, String id, File local, Cloud far, boolean aside) throws Exception {
    Bale b = new Bale(c, id, local, far, aside);
    if (!b.kept()) b.look();
    return b;
  }

  /** The same, only if all of it is on the tablet from another day: then nothing is asked of anybody. */
  static Bale whole(Context c, String id, File local, Cloud far, boolean aside) {
    Bale b = new Bale(c, id, local, far, aside);
    return b.kept() && b.whole() ? b : null;
  }

  // ---- What is in it ------------------------------------------------------------------------------------------

  private void look() throws Exception {
    final ArrayList<Page> all = new ArrayList<>();
    final int[] turn = {0};
    final long[] until = {0};
    if (far != null) far.ready();
    Sack.list(local, far == null ? null : Sack.blocks(far), (name, size) -> {
      until[0] += Math.max(0, size);
      int n = turn[0]++;
      if (!ArchiveIndex.image(name) || size <= 0 || all.size() >= ArchiveIndex.LIMIT) return;
      Page p = new Page();
      p.name = name;
      p.size = size;
      p.turn = n;
      p.until = until[0];
      all.add(p);
    });
    ArchiveIndex.check(!all.isEmpty());
    final Map<Page, int[]> keys = new IdentityHashMap<>();
    for (Page p : all) keys.put(p, Names.key(p.name));
    Collections.sort(all, (x, y) -> Names.compare(keys.get(x), keys.get(y)));
    for (Page p : all) {
      p.number = pages.size();
      pages.add(p);
    }
  }

  private static List<File> places(Context c, String name) {
    List<File> l = new ArrayList<>();
    l.add(new File(c.getCacheDir(), name));
    for (File d : c.getExternalCacheDirs()) if (d != null) l.add(new File(d, name));
    return l;
  }

  private List<File> places() {
    return places(app, aside ? ASIDE : FOLDER);
  }

  /** What is here from another day. */
  private boolean kept() {
    List<File> all = places();
    // The ones he read serve here too, if they are all there.
    if (aside) all.addAll(places(app, FOLDER));
    for (File d : all) {
      File f = new File(d, id);
      byte[] b = Stash.read(new File(f, LIST));
      if (b == null) continue;
      try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(b))) {
        if (in.readInt() != MARK || in.readLong() != length) continue;
        int n = in.readInt();
        ArchiveIndex.check(n > 0 && n <= ArchiveIndex.LIMIT);
        for (int i = 0; i < n; i++) {
          Page p = new Page();
          p.name = in.readUTF();
          p.size = in.readLong();
          p.turn = in.readInt();
          p.until = in.readLong();
          p.number = i;
          p.here = new File(f, "" + i).length() == p.size;
          pages.add(p);
        }
        if (aside && d.getName().equals(FOLDER) && !whole()) {
          pages.clear();
          continue;
        }
        folder = f;
        return true;
      } catch (IOException damaged) {
        pages.clear();
      }
    }
    return false;
  }

  int count() {
    return pages.size();
  }

  String name(int i) {
    return pages.get(i).name;
  }

  boolean has(int i) {
    return i >= 0 && i < pages.size() && pages.get(i).here;
  }

  boolean whole() {
    for (Page p : pages) if (!p.here) return false;
    return true;
  }

  private File file(Page p) {
    return new File(folder, "" + p.number);
  }

  // ---- For who reads ------------------------------------------------------------------------------------------

  /** They begin to come out. news: each time that there is one more. */
  synchronized void go(Runnable news) {
    this.news = news;
    if (hand == null && !closed && !whole()) begin();
  }

  void ready() {
    allowed = drops;
  }

  /** The page being waited for is not wanted any more. The rest goes on. */
  void drop() {
    synchronized (this) {
      drops++;
      notifyAll();
    }
  }

  /** How much of the wait for a page is over, or -1. */
  int percent() {
    Page p = wanted;
    long all = ahead;
    return p == null || all <= 0 ? -1 : (int) Math.max(0, Math.min(99, 100 - 100 * left(p) / all));
  }

  /** How much has still to come out until this one is whole. */
  private long left(Page p) {
    long n = 0;
    Page at = now;
    for (Page q : pages) if (!q.here && q.turn <= p.turn) n += q.size;
    return at != null && at.turn <= p.turn ? n - Math.max(0, Math.min(at.size, done - began)) : n;
  }

  /** Waits for its turn. */
  byte[] bytes(int i) throws Exception {
    Page p = pages.get(i);
    if (p.size > ArchiveIndex.MAX) throw new IOException("bigpage");
    final int mine = allowed;
    for (int tries = 0; ; tries++) {
      synchronized (this) {
        if (!aside) waited.incrementAndGet();
        try {
          if (!p.here) ahead = left(p);
          while (!p.here) {
            if (closed || mine != drops) throw new InterruptedIOException();
            if (hand == null && trouble != null) {
              Throwable t = trouble;
              trouble = null; // When he tries again, it begins again.
              if (t instanceof Exception) throw (Exception) t;
              throw (Error) t;
            }
            if (hand == null) begin();
            wanted = p;
            wait(1000);
          }
        } finally {
          if (!aside) waited.decrementAndGet();
          if (wanted == p) wanted = null;
        }
      }
      byte[] b = Stash.read(file(p));
      if (b != null && b.length == p.size) return b;
      // Android needed the room, and took what was there.
      if (tries > 0) throw new IOException("gone");
      for (Page q : pages) if (q.here) q.here = file(q).length() == q.size;
    }
  }

  /** One page without the others, for a cover. Too much before it is a wait for nothing: then the cover comes with the reading. */
  byte[] alone(int i) throws Exception {
    Page p = pages.get(i);
    byte[] b = p.here ? Stash.read(file(p)) : null;
    if (b != null) return b;
    if (p.size > ArchiveIndex.MAX || p.until > (far == null ? 120L : 20L) * ArchiveIndex.MB) throw new IOException("far");
    if (far != null) far.ready();
    return Sack.one(local, far == null ? null : Sack.blocks(far), p.turn, (int) p.size);
  }

  void close() {
    Flow f;
    synchronized (this) {
      closed = true;
      news = null;
      f = flow;
      notifyAll();
    }
    if (f != null) f.close();
    else if (far != null) far.drop();
  }

  // ---- Taking them out ------------------------------------------------------------------------------------------

  /** With this. */
  private void begin() {
    trouble = null;
    done = began = 0;
    hand = new Thread(this::run, "fardo");
    hand.start();
  }

  /** Finds a place for them, where the ones of the last comic were. With the hands. */
  private void settle() throws IOException {
    long all = 0;
    for (Page p : pages) all += p.size;
    List<File> places = places();
    // Another one like this may have begun it meanwhile.
    for (File d : places) if (mine(new File(d, id))) return;
    empty(places);
    File room = null;
    for (int i = places.size() - 1; i >= 0; i--) {
      File d = places.get(i);
      if ((d.isDirectory() || d.mkdirs()) && d.getUsableSpace() > all + 48L * ArchiveIndex.MB) room = d;
    }
    if (room == null) throw new IOException("pack-room");
    File f = new File(room, id);
    if (!f.isDirectory() && !f.mkdirs()) throw new IOException("pack-room");
    for (Page p : pages) p.here = false;
    ByteArrayOutputStream b = new ByteArrayOutputStream();
    DataOutputStream out = new DataOutputStream(b);
    out.writeInt(MARK);
    out.writeLong(length);
    out.writeInt(pages.size());
    for (Page p : pages) {
      out.writeUTF(p.name);
      out.writeLong(p.size);
      out.writeInt(p.turn);
      out.writeLong(p.until);
    }
    if (!Stash.write(new File(f, LIST), b.toByteArray())) throw new IOException("pack-room");
    folder = f;
  }

  /** The folder has the list of this very comic: what is in it serves. */
  private boolean mine(File f) {
    byte[] b = Stash.read(new File(f, LIST));
    if (b == null) return false;
    try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(b))) {
      if (in.readInt() != MARK || in.readLong() != length || in.readInt() != pages.size()) return false;
    } catch (IOException damaged) {
      return false;
    }
    folder = f;
    for (Page p : pages) p.here = file(p).length() == p.size;
    return true;
  }

  private static void empty(List<File> places) {
    for (File d : places) {
      File[] all = d.listFiles();
      if (all == null) continue;
      for (File f : all) {
        File[] in = f.listFiles();
        if (in != null) for (File x : in) x.delete();
        f.delete();
      }
    }
  }

  /** All that is kept of any of them goes away. */
  static void clear(Context c) {
    synchronized (HANDS) {
      empty(places(c, FOLDER));
    }
  }

  /** The one that was looked through is not needed any more. */
  static void over(Context c) {
    synchronized (OTHERS) {
      empty(places(c, ASIDE));
    }
  }

  /** How much room they take. */
  static long size(Context c) {
    long n = 0;
    List<File> places = places(c, FOLDER);
    places.addAll(places(c, ASIDE));
    for (File d : places) {
      File[] all = d.listFiles();
      if (all == null) continue;
      for (File f : all) {
        File[] in = f.listFiles();
        if (in != null) for (File x : in) n += x.length();
      }
    }
    return n;
  }

  private void run() {
    // The first ones are being waited for.
    Process.setThreadPriority(aside ? Process.THREAD_PRIORITY_BACKGROUND : Process.THREAD_PRIORITY_DEFAULT + Process.THREAD_PRIORITY_LESS_FAVORABLE);
    if (far != null && !aside) Saver.reading.incrementAndGet();
    Throwable bad = null;
    Flow f = null;
    try {
      synchronized (aside ? OTHERS : HANDS) {
        if (closed) throw new InterruptedIOException();
        if (folder == null || !new File(folder, LIST).isFile()) settle();
        if (far != null) {
          f = new Flow(far.twin());
          synchronized (this) {
            flow = f;
            if (closed) throw new InterruptedIOException();
          }
        }
        final Map<Integer, Page> turns = new HashMap<>();
        for (Page p : pages) turns.put(p.turn, p);
        Sack.out(local, f, app.getCacheDir(), new Sack.Each() {
          public String where(int index, long size) {
            arrived();
            if (closed || whole()) return "";
            Page p = turns.get(index);
            if (p == null || p.here) return null;
            began = done;
            now = p;
            return file(p).getPath();
          }

          public boolean out(long n) {
            done = n;
            // Nobody waits, and a finger is moving the page: that goes first.
            while (!closed && (aside ? waited.get() > 0 || Saver.reading.get() > 0 || !Calm.still() : wanted == null && !Calm.still())) SystemClock.sleep(40);
            return !closed;
          }
        });
        arrived();
        if (!whole() && !closed) throw new IOException("format");
      }
    } catch (Throwable e) {
      bad = e;
    } finally {
      if (f != null) f.close();
      if (far != null && !aside) Saver.reading.decrementAndGet();
    }
    synchronized (this) {
      now = null;
      flow = null;
      hand = null;
      trouble = closed ? null : bad;
      notifyAll();
    }
  }

  /** The one before is whole in its place. */
  private void arrived() {
    Page p = now;
    if (p == null) return;
    synchronized (this) {
      now = null;
      p.here = file(p).length() == p.size;
      notifyAll();
    }
    Runnable r = news;
    if (r != null) r.run();
  }
}
