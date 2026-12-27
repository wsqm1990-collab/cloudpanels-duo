package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * Where each comic is, and which are favourites: one small file, all of it in memory. (As separate
 * settings, some thousands of comics took seconds to load, and every page turned wrote them all.)
 */
public final class Places {
  /** Never changed once given out: a new one takes its place. */
  static final class Place {
    int page, panel; // From zero. Panel -1: the whole page.
    int total; // Pages in the comic. Below zero: about that many, by the size of the file.
    boolean done, fav, later;
    long time; // When it was last read, here or on another device. Zero: not started.
    long change; // When the place itself last changed, for the other devices.

    Place copy() {
      Place p = new Place();
      p.page = page;
      p.total = total;
      p.panel = panel;
      p.done = done;
      p.fav = fav;
      p.later = later;
      p.time = time;
      p.change = change;
      return p;
    }

    int about() {
      return Math.abs(total);
    }

    /** From 0 to 1, for the bar on the cover. */
    float part() {
      return !started() ? 0 : total == 0 ? .03f : Math.min(1, (page + 1f) / about());
    }

    boolean started() {
      return !done && time > 0;
    }
  }

  private static final int FORMAT = 0x44504c31, MOST = 60000;
  private static final Place NONE = new Place();
  private static Places instance;

  private final File file;
  private final Map<String, Place> all = new HashMap<>();
  private final ScheduledExecutorService disk = Executors.newSingleThreadScheduledExecutor();
  private ScheduledFuture<?> saving;
  private int version, saved;

  static synchronized Places of(Context c) {
    if (instance == null) instance = new Places(new File(c.getFilesDir(), "lugares"));
    return instance;
  }

  Places(File file) {
    this.file = file;
    if (!file.isFile()) return;
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file), 32768))) {
      ArchiveIndex.check(in.readInt() == FORMAT);
      int n = in.readInt();
      ArchiveIndex.check(n >= 0 && n <= MOST);
      for (int i = 0; i < n; i++) {
        String id = in.readUTF();
        Place p = new Place();
        int flags = in.readByte();
        p.done = (flags & 1) != 0;
        p.fav = (flags & 2) != 0;
        p.later = (flags & 4) != 0;
        p.page = in.readInt();
        p.total = in.readInt();
        p.panel = in.readInt();
        p.time = in.readLong();
        p.change = in.readLong();
        all.put(id, p);
      }
    } catch (IOException damaged) {
      // What could be read stays. The damaged file is kept apart, never written over.
      file.renameTo(new File(file.getPath() + ".danificado"));
    }
  }

  synchronized Place get(String id) {
    Place p = all.get(id);
    return p == null ? NONE : p;
  }

  synchronized void put(String id, Place p) {
    all.put(id, p);
    version++;
    later(1200);
  }

  synchronized Map<String, Place> copy() {
    return new HashMap<>(all);
  }

  /** The last change to send to the other devices. */
  synchronized long newest() {
    long t = 0;
    for (Place p : all.values()) t = Math.max(t, p.change);
    return t;
  }

  /** Written now rather than in a moment: the app is going out of sight. */
  synchronized void flush() {
    if (version != saved) later(0);
  }

  private void later(long ms) {
    if (saving != null) saving.cancel(false);
    saving = disk.schedule(this::write, ms, TimeUnit.MILLISECONDS);
  }

  void write() {
    Map<String, Place> now;
    int mine;
    synchronized (this) {
      now = new HashMap<>(all);
      mine = version;
    }
    File tmp = new File(file.getPath() + ".novo");
    try {
      try (FileOutputStream raw = new FileOutputStream(tmp)) {
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(raw, 32768));
        out.writeInt(FORMAT);
        out.writeInt(now.size());
        for (Map.Entry<String, Place> e : now.entrySet()) {
          Place p = e.getValue();
          out.writeUTF(e.getKey());
          out.writeByte((p.done ? 1 : 0) | (p.fav ? 2 : 0) | (p.later ? 4 : 0));
          out.writeInt(p.page);
          out.writeInt(p.total);
          out.writeInt(p.panel);
          out.writeLong(p.time);
          out.writeLong(p.change);
        }
        out.flush();
        raw.getFD().sync();
      }
      ArchiveIndex.check(tmp.renameTo(file));
      synchronized (this) {
        saved = mine;
      }
    } catch (IOException e) {
      tmp.delete(); // The one before stays as it was. The next change tries again.
    }
  }
}
