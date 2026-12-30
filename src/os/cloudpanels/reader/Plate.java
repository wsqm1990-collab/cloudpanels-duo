package os.cloudpanels.reader;

import android.graphics.*;
import android.os.Build;
import java.io.*;

/**
 * A page as large as it is in its file. It stays out of the memory of Java, which on this tablet is small, and any part of it comes out in
 * some thousandths of a second, at the very size at which it is seen (see /plate). The way of Android for this shows, in some pictures,
 * the part that was asked for in black and white: here it is never used.
 */
final class Plate {
  private static final boolean HERE = load();
  /** More than this does not fit: it is kept a little smaller. */
  static final int MOST = 7500000;
  /** Its size in the file, and as it is kept. */
  final int w, h, pw, ph;
  private long at;

  private Plate(long at, int w, int h, int pw, int ph) {
    this.at = at;
    this.w = w;
    this.h = h;
    this.pw = pw;
    this.ph = ph;
  }

  private static boolean load() {
    try {
      boolean quick = !Build.CPU_ABI.startsWith("armeabi");
      if (!quick)
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
          for (String l; (l = in.readLine()) != null; ) quick |= l.startsWith("Features") && (l + " ").contains(" neon ");
        }
      if (quick) System.loadLibrary("folha");
      return quick;
    } catch (Throwable e) {
      android.util.Log.w("duo", "folha", e);
      return false;
    }
  }

  private static native long open(byte[] data, int most, int wide, boolean half, boolean heeds, int[] out);

  private static native boolean size(byte[] data, int[] out);

  private static native long from(Bitmap b);

  private static native boolean part(long page, Bitmap to, int left, int top, int w, int h, double x, double y, double sx, double sy, boolean keen);

  private static native void shut(long page);

  /** The one that is being opened now, by who heeds it, is not wanted any more. */
  private static native void stop(boolean yes);

  static void drop(boolean yes) {
    dropped = yes;
    if (HERE) stop(yes);
  }

  /** Whether that one did not open because it was told to stop, and not because it is damaged. */
  static boolean dropped() {
    return dropped;
  }

  private static volatile boolean dropped;

  private static boolean jpeg(byte[] b) {
    return b.length > 3 && (b[0] & 255) == 0xff && (b[1] & 255) == 0xd8;
  }

  /** The whole page, of any kind of picture. heeds: it stops when it is told to. Null: it does not open like this, or there is no memory for it. */
  static Plate of(byte[] data, boolean heeds) {
    if (!HERE) return null;
    int[] v = new int[4];
    if (jpeg(data)) {
      long at = open(data, MOST, 0, true, heeds, v);
      return at == 0 ? null : new Plate(at, v[0], v[1], v[2], v[3]);
    }
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(data, 0, data.length, o);
    int w = o.outWidth, h = o.outHeight, by = 1;
    if (w <= 0 || h <= 0 || (long) w * h > 200000000L) return null;
    while ((long) (w / by) * (h / by) > MOST) by *= 2;
    o.inJustDecodeBounds = false;
    o.inPreferredConfig = Bitmap.Config.RGB_565;
    o.inSampleSize = by;
    Bitmap b = null;
    try {
      b = BitmapFactory.decodeByteArray(data, 0, data.length, o);
      long at = b == null ? 0 : from(b);
      return at == 0 ? null : new Plate(at, w, h, b.getWidth(), b.getHeight());
    } catch (OutOfMemoryError e) {
      return null;
    } finally {
      if (b != null) b.recycle();
    }
  }

  /** The picture of a JPEG, no larger than so many points on its longest side, nor than so many in all. Null: it is another kind, or damaged. */
  static Bitmap small(byte[] data, float side, float area, Bitmap spare) {
    int[] v = new int[4];
    if (!HERE || !jpeg(data) || !size(data, v)) return null;
    float k = fits(v[0], v[1], side, area);
    long at = open(data, MOST, Math.round(v[0] * k), false, false, v);
    if (at == 0) return null;
    Plate p = new Plate(at, v[0], v[1], v[2], v[3]);
    try {
      return p.picture(side, area, spare, side < 700);
    } finally {
      p.shut();
    }
  }

  private static float fits(int w, int h, float side, float area) {
    return Math.min(1, Math.min(side / Math.max(w, h), (float) Math.sqrt(area / ((double) w * h))));
  }

  /** The same, of one that is open. spare: a picture that nobody needs any more, whose memory is used again. keen: as in part. */
  Bitmap picture(float side, float area, Bitmap spare, boolean keen) {
    float k = Math.min(fits(w, h, side, area), pw / (float) w);
    int a = Math.max(1, Math.round(w * k)), b = Math.max(1, Math.round(h * k));
    // Half of it is ready, and nearly as large.
    if (pw / 2 <= a && pw / 2 > a * .8f) {
      a = pw / 2;
      b = ph / 2;
    }
    Bitmap o = paper(a, b, spare);
    return part(o, 0, 0, a, b, 0, 0, pw / (double) a, ph / (double) b, keen) ? o : null;
  }

  /** One of the size of all the others: then the memory of one serves any other. */
  private static final int USUAL = 1700000;

  static Bitmap paper(int w, int h, Bitmap spare) {
    int need = w * h * 2;
    if (spare != null && spare.isMutable() && !spare.isRecycled() && spare.getConfig() == Bitmap.Config.RGB_565 && spare.getAllocationByteCount() >= need && need > spare.getAllocationByteCount() / 3) {
      if (spare.getWidth() != w || spare.getHeight() != h) spare.reconfigure(w, h, Bitmap.Config.RGB_565);
      return spare;
    }
    if (w * h < 700000 || w * h > USUAL) return Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
    Bitmap b = Bitmap.createBitmap(1000, USUAL / 1000, Bitmap.Config.RGB_565);
    if (w != 1000 || h != USUAL / 1000) b.reconfigure(w, h, Bitmap.Config.RGB_565);
    return b;
  }

  /**
   * What is seen from (x, y), in points of it as it is kept, at so many of them for each point of the picture. keen: what is seen from far
   * keeps its edges, and the letters read better. False: it went away.
   */
  synchronized boolean part(Bitmap to, int left, int top, int wide, int high, double x, double y, double sx, double sy, boolean keen) {
    return at != 0 && part(at, to, left, top, wide, high, x, y, sx, sy, keen);
  }

  long bytes() {
    return pw * (long) ph * 5 / 2;
  }

  synchronized void shut() {
    if (at != 0) shut(at);
    at = 0;
  }

  protected void finalize() {
    shut();
  }
}
