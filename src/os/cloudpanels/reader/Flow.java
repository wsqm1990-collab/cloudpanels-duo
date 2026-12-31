package os.cloudpanels.reader;

import android.os.SystemClock;
import java.io.*;
import os.cloudpanels.play.Sack;

/**
 * The bytes of a comic in MEGA for who reads it from one end to the other: asked for once, and not piece by piece, which would be a wait
 * for each piece. What is read here and there, as the list at the end of the file, is asked for apart.
 */
final class Flow implements Sack.Bytes {
  /** How much comes ahead of who reads; how far it may jump without asking again; and from how much left on it is worth it. */
  private static final int ROOM = 1 << 20, LEAP = 1 << 18, WORTH = 1 << 20;
  /** How many times it tries again, without anything new, before it gives up. */
  private static final int PATIENCE = 12;
  private final Cloud file, side;
  private final Sack.Bytes apart;
  private final byte[] ring = new byte[ROOM];
  /** What is in the ring, by its place in the file. */
  private long from, to;
  /** Where the last one that was read ended, and how many in a row. */
  private long next = -1;
  private int row;
  private int turn;
  private boolean on;
  private Exception why;

  Flow(Cloud file) {
    this.file = file;
    side = file.twin();
    side.ready();
    apart = Sack.blocks(side);
  }

  public long size() {
    return file.size();
  }

  public int read(long at, byte[] b, int n) throws IOException {
    if (at < 0 || at >= size()) return 0;
    row = at == next ? row + 1 : 0;
    int got = 0;
    synchronized (this) {
      if (on && (at < from || at > to + LEAP)) end();
      if (!on && row >= 2 && size() - at > WORTH) begin(at);
      if (on) got = take(at, b, n);
    }
    if (got == 0) got = apart.read(at, b, n);
    next = at + got;
    return got;
  }

  /** Nobody reads it any more. */
  void close() {
    synchronized (this) {
      end();
    }
    side.drop();
  }

  // ---- All of this with this ------------------------------------------------------------------------------

  private void end() {
    if (!on) return;
    on = false;
    turn++;
    notifyAll();
    file.drop();
  }

  private void begin(long at) {
    final int mine = ++turn;
    on = true;
    why = null;
    from = to = at;
    file.ready();
    new Thread(() -> bring(at, mine), "corrente").start();
  }

  private void bring(long at, int mine) {
    Exception bad = null;
    for (int tries = 0; ; tries++) {
      bad = null;
      try {
        file.copy(at, (b, n) -> pour(b, n, mine));
      } catch (Exception e) {
        bad = e;
      }
      // The Wi-Fi went away for a moment: to stop now would be to begin the whole file again.
      synchronized (this) {
        if (turn != mine) return;
        if (to > at) tries = 0;
        at = to;
      }
      if (bad == null || !Net.offline(bad) || tries >= PATIENCE) break;
      SystemClock.sleep(4000);
    }
    synchronized (this) {
      if (turn != mine) return;
      why = bad != null ? bad : to == size() ? null : new EOFException();
      notifyAll();
    }
  }

  private synchronized void pour(byte[] b, int n, int mine) throws InterruptedException, IOException {
    for (int i = 0; i < n; ) {
      while (turn == mine && to - from >= ROOM) wait();
      if (turn != mine) throw new InterruptedIOException();
      int at = (int) (to % ROOM), some = (int) Math.min(Math.min(n - i, ROOM - at), ROOM - (to - from));
      System.arraycopy(b, i, ring, at, some);
      i += some;
      to += some;
      notifyAll();
    }
  }

  private int take(long at, byte[] b, int n) throws IOException {
    int mine = turn;
    while (at >= to) {
      from = to; // What was jumped over.
      notifyAll();
      if (why != null) {
        Exception e = why;
        end();
        throw e instanceof IOException ? (IOException) e : new IOException(e);
      }
      try {
        wait();
      } catch (InterruptedException e) {
        throw new InterruptedIOException();
      }
      if (turn != mine) throw new InterruptedIOException();
    }
    from = at;
    int got = (int) Math.min(n, to - at);
    for (int i = 0; i < got; ) {
      int k = (int) ((at + i) % ROOM), some = Math.min(got - i, ROOM - k);
      System.arraycopy(ring, k, b, i, some);
      i += some;
    }
    from = at + got;
    notifyAll();
    return got;
  }
}
