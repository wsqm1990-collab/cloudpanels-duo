package os.cloudpanels.books;

import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** A file that is far away, read by pieces that stay for a while: to look at the cover of a book asks for its bytes few times. */
final class Reads implements ArchiveIndex.Source {
  private static final int PIECE = 48 << 10;
  private final ArchiveIndex.Source s;
  private final Map<Integer, byte[]> had = new HashMap<>();
  private long much;
  /** How much of it may come, at most: to know what a book is called is not worth more. */
  private final long most;

  Reads(ArchiveIndex.Source s, long most) {
    this.s = s;
    this.most = most;
  }

  public long size() {
    return s.size();
  }

  public synchronized byte[] part(long start, int length) throws Exception {
    int a = (int) (start / PIECE), b = (int) ((start + Math.max(1, length) - 1) / PIECE);
    // What is missing, all of it at once.
    int from = a, to = b;
    while (from <= to && had.containsKey(from)) from++;
    while (to >= from && had.containsKey(to)) to--;
    if (from <= to) {
      long at = (long) from * PIECE, end = Math.min(s.size(), (long) (to + 1) * PIECE);
      if ((much += end - at) > most) throw new java.io.IOException("much");
      byte[] all = s.part(at, (int) (end - at));
      for (int i = from; i <= to; i++) had.put(i, Arrays.copyOfRange(all, (i - from) * PIECE, (int) Math.min(all.length, (i - from + 1L) * PIECE)));
    }
    byte[] out = new byte[length];
    for (int i = a; i <= b; i++) {
      byte[] p = had.get(i);
      long at = (long) i * PIECE;
      int f = (int) Math.max(0, start - at), t = (int) Math.min(p.length, start + length - at);
      if (t > f) System.arraycopy(p, f, out, (int) (at + f - start), t - f);
    }
    return out;
  }
}
