package os.cloudpanels.cloude;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;

/**
 * A tablet with two small processors does one thing well at a time. While a game runs, or a finger moves something on the screen, what
 * nobody is looking at waits: what comes from MEGA, the boxes that are being opened, the covers.
 */
public final class Calm {
  /** Whether who works still wants to. */
  public interface Will {
    boolean on();
  }

  private Calm() {}

  // ---- In the process of the game -------------------------------------------------------------------------

  private static FileLock mine;

  /**
   * The game runs, or it stopped. It holds a file for as long as it runs: however its process ends, Android lets go of the file, and
   * nobody waits for a game that is not there any more. Not on the main thread.
   */
  public static synchronized void playing(Context c, boolean yes) {
    try {
      if (yes == (mine != null)) return;
      if (yes) mine = open(c).getChannel().lock();
      else {
        FileLock l = mine;
        mine = null;
        l.channel().close();
      }
    } catch (IOException | RuntimeException e) {
      android.util.Log.w("duo", "calma", e); // Then nobody waits.
    }
  }

  private static RandomAccessFile open(Context c) throws IOException {
    return new RandomAccessFile(new File(c.getFilesDir(), "jogando"), "rw");
  }

  // ---- In the others --------------------------------------------------------------------------------------

  private static long asked;
  private static boolean game;
  private static volatile long moving;

  /** A finger is moving something now. */
  public static void moving() {
    moving = SystemClock.uptimeMillis() + 350;
  }

  public static boolean still() {
    return SystemClock.uptimeMillis() >= moving;
  }

  /** Whether a game is running. */
  public static synchronized boolean playing(Context c) {
    long now = SystemClock.uptimeMillis();
    if (asked != 0 && now - asked < 400) return game;
    asked = now;
    game = false;
    try (RandomAccessFile f = open(c)) {
      FileLock l = f.getChannel().tryLock();
      if (l == null) game = true;
      else l.release();
    } catch (IOException | OverlappingFileLockException e) {
      game = false;
    }
    return game;
  }

  /** Whoever works where nobody sees stops here for as long as it takes. False: it is not wanted any more. */
  public static boolean rest(Context c, Will w) {
    while (w == null || w.on()) {
      boolean still = still();
      if (still && !playing(c)) return true;
      SystemClock.sleep(still ? 500 : 60);
    }
    return false;
  }
}
