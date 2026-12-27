package os.cloudpanels.reader;

import java.io.IOException;
import java.security.MessageDigest;
import java.util.concurrent.atomic.*;

/**
 * MEGA sometimes answers a request with a sum to be worked out before it goes on (HTTP 402 with
 * X-Hashcash), as its own apps do. The tablet needs about a minute, on both processor cores.
 */
final class Hashcash {
  private Hashcash() {}

  /** Someone waiting may give up. */
  interface Stop {
    boolean stopped();
  }

  static String solve(String challenge, Stop stop) throws Exception {
    String[] part = challenge.split(":");
    ArchiveIndex.check(part.length >= 4 && part[0].equals("1"));
    int ease = Integer.parseInt(part[1]);
    ArchiveIndex.check(ease >= 0 && ease < 256);
    final long limit = (((ease & 63) << 1) + 1L) << ((ease >> 6) * 7 + 3);
    byte[] token = Cloud.unpack(part[3]);
    ArchiveIndex.check(token.length == 48);
    final byte[] block = new byte[48 * 1024];
    for (int i = 0; i < block.length; i += 48) System.arraycopy(token, 0, block, i, 48);
    final AtomicReference<byte[]> found = new AtomicReference<>();
    final AtomicInteger counter = new AtomicInteger();
    final AtomicReference<Throwable> failed = new AtomicReference<>();
    Runnable work =
        () -> {
          try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            while (found.get() == null && failed.get() == null) {
              if (stop != null && stop.stopped()) throw new java.io.InterruptedIOException();
              int n = counter.getAndIncrement();
              byte[] prefix = {(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)};
              sha.update(prefix);
              for (int i = 0; i < 256; i++) sha.update(block); // 262144 times the token.
              byte[] d = sha.digest();
              long top = (d[0] & 255L) << 24 | (d[1] & 255) << 16 | (d[2] & 255) << 8 | d[3] & 255;
              if (top <= limit) found.compareAndSet(null, prefix);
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
