package os.cloudpanels.reader;

import android.os.Build;
import android.os.Environment;
import android.os.SystemClock;
import java.io.File;

/**
 * The memory card is there some time after the tablet is turned on, later than the first screen, and
 * it can be taken out. What is on it is not lost: it is waited for, or left as it was.
 */
final class Card {
  private static final long SETTLING = 120000;

  private Card() {}

  private static String state(File f) {
    try {
      String s = Build.VERSION.SDK_INT >= 21 ? Environment.getExternalStorageState(f) : Environment.getStorageState(f);
      return s == null ? Environment.MEDIA_UNKNOWN : s;
    } catch (RuntimeException e) {
      return Environment.MEDIA_UNKNOWN;
    }
  }

  /** The place where this file is, or was, does not answer now. */
  static boolean away(File f) {
    String s = state(f);
    return !s.equals(Environment.MEDIA_MOUNTED)
        && !s.equals(Environment.MEDIA_MOUNTED_READ_ONLY)
        && !s.equals(Environment.MEDIA_UNKNOWN);
  }

  /** And it is on its way: worth waiting a little for. */
  static boolean coming(File f) {
    if (!away(f)) return false;
    String s = state(f);
    return s.equals(Environment.MEDIA_UNMOUNTED)
        || s.equals(Environment.MEDIA_CHECKING)
        || SystemClock.elapsedRealtime() < SETTLING;
  }
}
