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
                  if (going != null && had >> 19 != done[0] >> 19 && !going.out(done[0], whole)) throw new Stopped();
                }
              });
        }
        if (path != null && new File(path).length() != h.getFullUnpackSize()) return Crate.BROKEN;
      }
      return i < last ? Crate.BROKEN : 0;
    } catch (Stopped e) {
      return Crate.STOPPED;
    } catch (OutOfMemoryError e) {
      return Crate.MEMORY;
    } catch (Exception e) {
      for (Throwable t = e; t != null; t = t.getCause()) if (t instanceof Stopped) return Crate.STOPPED;
      if (e instanceof FileNotFoundException) throw (IOException) e;
      return Crate.BROKEN;
    }
  }
}
