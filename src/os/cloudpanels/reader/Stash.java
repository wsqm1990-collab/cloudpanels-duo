package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;

/**
 * What came from MEGA and is worth keeping for a while, in the app's private storage: the last pages
 * read (so the comic opens where it was, at once, even without a connection), where the pages of each
 * CBR are, and the covers. Everything here can be thrown away and brought again.
 */
final class Stash {
  private static final long MB = 1024 * 1024;
  private final File pages, indexes, covers, older;
  private long total = -1;

  Stash(Context c) {
    // Until 0.7.3, the first picture found in a CBR was taken for its first page, and often it was not. What was
    // kept then has other names, and is not trusted.
    pages = folder(new File(c.getCacheDir(), "folhas"));
    indexes = folder(new File(c.getFilesDir(), "indices"));
    covers = folder(new File(c.getFilesDir(), COVERS));
    older = new File(c.getFilesDir(), "capas");
    final File was = new File(c.getCacheDir(), "paginas");
    if (was.isDirectory()) new Thread(() -> empty(was), "stash-old").start();
  }

  static final String COVERS = "capas2";

  private static void empty(File folder) {
    File[] all = folder.listFiles();
    if (all != null) for (File f : all) f.delete();
    folder.delete();
  }

  private static File folder(File f) {
    f.mkdirs();
    return f;
  }

  // ---- Pages -----------------------------------------------------------------

  private File page(String id, int n) {
    return new File(pages, id + "-" + n);
  }

  byte[] page(String id, int n, boolean touch) {
    File f = page(id, n);
    if (!f.isFile()) return null;
    if (touch) f.setLastModified(System.currentTimeMillis());
    return read(f);
  }

  boolean hasPage(String id, int n) {
    return page(id, n).isFile();
  }

  void keepPage(String id, int n, byte[] data) {
    File f = page(id, n);
    if (f.isFile() && f.length() == data.length) return;
    long most = Math.min(96 * MB, pages.getUsableSpace() / 6);
    if (data.length > most / 4 || !write(f, data)) return;
    synchronized (this) {
      if (total < 0) {
        total = 0;
        File[] all = pages.listFiles();
        if (all != null) for (File x : all) total += x.length();
      } else total += data.length;
      if (total > most) trim(pages, most * 3 / 4);
    }
  }

  /** The pages kept of one comic: its numbers were not right. */
  void forget(String id) {
    File[] all = pages.listFiles((d, n) -> n.startsWith(id + "-"));
    if (all != null) for (File f : all) f.delete();
  }

  private void trim(File folder, long most) {
    File[] all = folder.listFiles();
    if (all == null) return;
    final Map<File, Long> when = new HashMap<>();
    total = 0;
    for (File f : all) {
      when.put(f, f.lastModified());
      total += f.length();
    }
    Arrays.sort(all, (a, b) -> when.get(a).compareTo(when.get(b)));
    for (File f : all) {
      if (total <= most) return;
      total -= f.length();
      f.delete();
    }
  }

  // ---- Where the pages of a CBR are ------------------------------------------

  Rar index(String id, ArchiveIndex.Source source) {
    byte[] b = read(new File(indexes, id));
    if (b == null) return null;
    try {
      DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
      if (in.readLong() != source.size()) return null;
      return Rar.kept(source, in);
    } catch (IOException stale) {
      return null;
    }
  }

  void keepIndex(String id, ArchiveIndex.Source source, Rar rar) {
    try {
      ByteArrayOutputStream b = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(b);
      out.writeLong(source.size());
      rar.save(out);
      write(new File(indexes, id), b.toByteArray());
      File[] all = indexes.listFiles();
      if (all == null || all.length <= 400) return;
      final Map<File, Long> when = new HashMap<>();
      for (File f : all) when.put(f, f.lastModified());
      Arrays.sort(all, (x, y) -> when.get(x).compareTo(when.get(y)));
      for (int i = 0; i < all.length - 300; i++) all[i].delete();
    } catch (IOException ignored) {
    }
  }

  // ---- Covers ----------------------------------------------------------------

  File cover(String id) {
    return new File(covers, id);
  }

  void keepCover(String id, byte[] jpeg) {
    write(cover(id), jpeg);
    new File(older, id).delete();
  }

  /** A cover from before 0.7.4: right for a CBZ or a PDF, and not to be trusted for a CBR. */
  File olderCover(String id) {
    return new File(older, id);
  }

  /** It was right after all. */
  boolean trust(String id) {
    File f = new File(older, id);
    return f.length() > 0 && f.renameTo(cover(id));
  }

  // ----------------------------------------------------------------------------

  void clear() {
    for (File folder : new File[] {pages, indexes, covers, older}) {
      File[] all = folder.listFiles();
      if (all != null) for (File f : all) f.delete();
    }
    synchronized (this) {
      total = 0;
    }
  }

  long size() {
    long n = 0;
    for (File folder : new File[] {pages, indexes, covers, older}) {
      File[] all = folder.listFiles();
      if (all != null) for (File f : all) n += f.length();
    }
    return n;
  }

  static byte[] read(File f) {
    if (!f.isFile() || f.length() > ArchiveIndex.MAX) return null;
    try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
      byte[] b = new byte[(int) in.length()];
      in.readFully(b);
      return b;
    } catch (IOException e) {
      return null;
    }
  }

  static boolean write(File f, byte[] data) {
    File tmp = new File(f.getPath() + ".novo");
    try {
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        out.write(data);
      }
      if (tmp.renameTo(f)) return true;
    } catch (IOException ignored) {
    }
    tmp.delete();
    return false;
  }
}
