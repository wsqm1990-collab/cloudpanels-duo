package os.cloudpanels.play;

import com.github.junrar.Archive;
import com.github.junrar.rarfile.FileHeader;
import java.io.*;
import java.util.List;

/** The RAR from before 2013, by the library in Java that knows every kind of it. It is many times slower: only for what the other one does not open. */
final class Older {
  private Older() {}

  static boolean knows(File f) {
    try {
      byte[] h = new Blocks(f).some(0, 7);
      return h.length == 7 && h[0] == 'R' && h[1] == 'a' && h[2] == 'r' && h[3] == '!' && h[4] == 0x1a && h[5] == 7 && h[6] == 0;
    } catch (IOException e) {
      return false;
    }
  }

  private static final class Stopped extends RuntimeException {}

  /** All of it from the beginning, each one asked about when its turn comes: see Sack. */
  static int each(File f, Sack.Each to) throws IOException {
    long[] done = {0};
    try (Archive a = new Archive(f, null)) {
      int i = 0;
      for (FileHeader h : a.getFileHeaders()) {
        if (h.isDirectory() || h.isSplitBefore()) continue;
        String path = to.where(i++, h.getFullUnpackSize());
        if (path != null && path.isEmpty()) return 0;
        if (!whole(a, h, path, done, n -> to.out(n))) return Crate.BROKEN;
      }
      return 0;
    } catch (OutOfMemoryError e) {
      return Crate.MEMORY;
    } catch (Exception e) {
      return why(e);
    }
  }

  private interface Told {
    boolean out(long done);
  }

  /** One of them to its place or, without one, only by. False: it did not come whole. */
  private static boolean whole(Archive a, FileHeader h, String path, long[] done, Told told) throws Exception {
    try (OutputStream out = path == null ? null : new BufferedOutputStream(new FileOutputStream(path), 1 << 17)) {
      a.extractFile(
          h,
          new OutputStream() {
            public void write(int b) throws IOException {
              write(new byte[] {(byte) b}, 0, 1);
            }

            public void write(byte[] b, int from, int n) throws IOException {
              if (out == null) return;
              out.write(b, from, n);
              long had = done[0];
              done[0] += n;
              if (told != null && had >> 19 != done[0] >> 19 && !told.out(done[0])) throw new Stopped();
            }
          });
    }
    return path == null || new File(path).length() == h.getFullUnpackSize();
  }

  private static int why(Exception e) throws IOException {
    for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof Stopped) return Crate.STOPPED;
    if (e instanceof FileNotFoundException) throw (IOException) e;
    return Crate.BROKEN;
  }

  /** Why it did not open, as in Crate. first: when it is in parts, the others are found by their names. */
  static int out(File first, String[] to, List<Box.One> all, Going going, long whole) throws IOException {
    int last = -1;
    for (int i = 0; i < to.length; i++) if (to[i] != null) last = i;
    long[] done = {0};
    try (Archive a = new Archive(first, null)) {
      boolean chain = a.getMainHeader() != null && a.getMainHeader().isSolid();
      for (FileHeader h : a.getFileHeaders()) chain |= h.isSolid();
      int i = -1;
      for (FileHeader h : a.getFileHeaders()) {
        if (h.isDirectory() || h.isSplitBefore()) continue;
        if (++i > last) break;
        if (i >= all.size() || h.getFullUnpackSize() != all.get(i).size) return Crate.BROKEN; // It does not see the same files.
        String path = to[i];
        // When each one goes on from the one before it, they all have to go by.
        if (path == null && !chain) continue;
        if (!whole(a, h, path, done, going == null ? null : n -> going.out(n, whole))) return Crate.BROKEN;
      }
      return i < last ? Crate.BROKEN : 0;
    } catch (OutOfMemoryError e) {
      return Crate.MEMORY;
    } catch (Exception e) {
      return why(e);
    }
  }
}
