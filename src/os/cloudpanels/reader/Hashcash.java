package os.cloudpanels.reader;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.concurrent.atomic.*;

/**
 * MEGA sometimes answers a request with a sum to be worked out before it goes on (HTTP 402 with X-Hashcash), as its own
 * apps do; to who enters with a password, always. It is a matter of luck: some two hundred and fifty tries, more or
 * less. The tablet needs about half a minute, on both processor cores.
 */
final class Hashcash {
  private Hashcash() {}

  /** Someone waiting may give up. */
  interface Stop {
    boolean stopped();
  }

  /** One try, by something that may be faster than Android's own. */
  interface Fast {
    int top(byte[] token, int n);
  }

  static volatile Fast fast;

  private static byte[] prefix(int n) {
    return new byte[] {(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)};
  }

  /** The first four bytes of the sum of one number and of 262144 times the token. */
  private static long top(MessageDigest sha, byte[] block, int n) {
    sha.update(prefix(n));
    for (int i = 0; i < 256; i++) sha.update(block);
    byte[] d = sha.digest();
    return (d[0] & 255L) << 24 | (d[1] & 255) << 16 | (d[2] & 255) << 8 | d[3] & 255;
  }

  static String solve(String challenge, Stop stop) throws Exception {
    String[] part = challenge.split(":");
    ArchiveIndex.check(part.length >= 4 && part[0].equals("1"));
    int ease = Integer.parseInt(part[1]);
    ArchiveIndex.check(ease >= 0 && ease < 256);
    final long limit = (((ease & 63) << 1) + 1L) << ((ease >> 6) * 7 + 3);
    final byte[] token = Cloud.unpack(part[3]);
    ArchiveIndex.check(token.length == 48);
    final byte[] block = new byte[48 * 1024];
    for (int i = 0; i < block.length; i += 48) System.arraycopy(token, 0, block, i, 48);
    final AtomicReference<byte[]> found = new AtomicReference<>();
    final AtomicInteger counter = new AtomicInteger();
    final AtomicReference<Throwable> failed = new AtomicReference<>();
    Runnable work =
        () -> {
          try {
            // Android's way, the one of the library that came with the app, and ours: each once, and then the quickest.
            MessageDigest[] sha = {MessageDigest.getInstance("SHA-256"), Net.digest("SHA-256")};
            Fast own = fast;
            long[] took = new long[3];
            for (int round = 0; found.get() == null && failed.get() == null; round++) {
              if (stop != null && stop.stopped()) throw new java.io.InterruptedIOException();
              int n = counter.getAndIncrement(), way = round;
              if (round > 2) {
                way = 0;
                for (int i = 1; i < 3; i++) if (took[i] > 0 && took[i] < took[way]) way = i;
              }
              if (way == 2 && own == null) way = 0;
              long began = System.nanoTime(), top;
              if (way < 2) top = top(sha[way], block, n);
              else {
                long ours = -1;
                try {
                  ours = own.top(token, n) & 0xffffffffL;
                } catch (LinkageError without) {
                  own = null;
                }
                took[2] = System.nanoTime() - began;
                // The first time, and when it says that this is the one, the other has to agree.
                top = own == null || round == 2 || ours <= limit ? top(sha[0], block, n) : ours;
                if (own == null || top != ours) {
                  own = null;
                  took[2] = 0;
                }
                began = 0;
              }
              if (began != 0) took[way] = Math.max(1, System.nanoTime() - began);
              if (top <= limit) found.compareAndSet(null, prefix(n));
            }
          } catch (Throwable e) {
            failed.compareAndSet(null, e);
          }
        };
    Thread other = null;
    if (Runtime.getRuntime().availableProcessors() > 1) {
      other = new Thread(work, "sum");
      other.setPriority(Thread.MIN_PRIORITY);
      other.start();
    }
    work.run();
    if (other != null) other.join();
    if (found.get() == null) throw new IOException("http402", failed.get());
    return "1:" + part[3] + ":" + Cloud.pack(found.get());
  }
}
