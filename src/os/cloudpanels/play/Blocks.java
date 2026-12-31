package os.cloudpanels.play;

import java.io.*;
import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** The bytes of a file, here or far away, by stretches. What was already asked for is not asked for again. */
final class Blocks implements Sack.Bytes {
  private static final int SIZE = 1 << 15, KEPT = 40;
  private final ArchiveIndex.Source from;
  private final long size;
  private final Map<Long, byte[]> had =
      new LinkedHashMap<Long, byte[]>(64, .75f, true) {
        protected boolean removeEldestEntry(Map.Entry<Long, byte[]> e) {
          return size() > KEPT;
        }
      };
  /** How many times something was asked for. */
  int asked;
  /** It is not wanted any more. */
  volatile boolean stop;

  Blocks(ArchiveIndex.Source from) {
    this.from = from;
    size = from.size();
  }

  Blocks(File f) {
    this(new ArchiveIndex.Local(f));
  }

  /** Called by pack.c too, by this name. */
  public long size() {
    return size;
  }

  /** How many came, from this place on, up to n. Zero: it is over. Called by pack.c too, by this name. */
  public int read(long at, byte[] to, int n) throws IOException {
    int got = 0;
    while (got < n && at < size && at >= 0) {
      long k = at / SIZE;
      byte[] b = had.get(k);
      if (b == null) {
        if (got > 0) break; // What is here first: it may be enough.
        b = bring(k, (Math.min(size, at + n) - 1) / SIZE);
      }
      int skip = (int) (at - k * SIZE), some = Math.min(n - got, b.length - skip);
      System.arraycopy(b, skip, to, got, some);
      got += some;
      at += some;
    }
    return got;
  }

  /** From this one on, as many as are wanted now and are not here. */
  private byte[] bring(long k, long last) throws IOException {
    int many = 1;
    while (k + many <= last && many < KEPT / 2 && !had.containsKey(k + many)) many++;
    if (stop) throw new InterruptedIOException();
    int n = (int) Math.min(size - k * SIZE, (long) many * SIZE);
    byte[] all;
    try {
      all = from.part(k * SIZE, n);
      asked++;
    } catch (IOException | RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new IOException(e);
    }
    if (all.length != n) throw new EOFException();
    byte[] first = null;
    for (int i = 0; i < many; i++) {
      byte[] b = Arrays.copyOfRange(all, i * SIZE, Math.min(n, (i + 1) * SIZE));
      had.put(k + i, b);
      if (i == 0) first = b;
    }
    return first;
  }

  /** As much as there is, up to this many. */
  byte[] some(long at, int n) throws IOException {
    byte[] b = new byte[(int) Math.max(0, Math.min(n, size - at))], t = new byte[Math.min(1 << 17, b.length)];
    int got = 0;
    for (int r; got < b.length && (r = read(at + got, t, Math.min(t.length, b.length - got))) > 0; got += r) System.arraycopy(t, 0, b, got, r);
    return got == b.length ? b : Arrays.copyOf(b, got);
  }
}
