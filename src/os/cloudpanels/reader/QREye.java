package os.cloudpanels.reader;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.util.*;

/**
 * Finds the code in the square at the middle of a camera frame. The Tab 3 has no focus: what is near
 * comes soft and grainy, so each frame is read in more than one way before asking for another.
 */
final class QREye {
  private static final Map<DecodeHintType, Object> HARD =
      Collections.<DecodeHintType, Object>singletonMap(DecodeHintType.TRY_HARDER, Boolean.TRUE);

  private QREye() {}

  /** look: how many frames came before this one, to vary what is tried. Null: nothing readable. */
  static String find(byte[] light, int w, int h, int look) {
    if (light == null || w < 64 || h < 64 || (long) w * h > light.length) return null;
    int side = Math.min(w, h) & ~7, left = (w - side) / 2, top = (h - side) / 2, m = side / 2;
    // Four points in one: less grain, and four times less to go through.
    byte[] small = half(light, w, left, top, side);
    String s = read(new PlanarYUVLuminanceSource(small, m, m, 0, 0, m, m, false), false);
    if (s == null) s = read(new PlanarYUVLuminanceSource(small, m, m, 0, 0, m, m, false), true);
    if (s == null) {
      if (look % 3 == 2) {
        byte[] tiny = half(small, m, 0, 0, m & ~1);
        int t = m / 2;
        s = read(new PlanarYUVLuminanceSource(tiny, t, t, 0, 0, t, t, false), true);
      } else s = read(new PlanarYUVLuminanceSource(light, w, h, left, top, side, side, false), look % 3 == 1);
    }
    return s;
  }

  private static byte[] half(byte[] from, int w, int left, int top, int side) {
    int m = side / 2, k = 0;
    byte[] out = new byte[m * m];
    for (int y = 0; y < m; y++) {
      int a = (top + 2 * y) * w + left, b = a + w;
      for (int x = 0; x < m; x++, a += 2, b += 2)
        out[k++] = (byte) (((from[a] & 255) + (from[a + 1] & 255) + (from[b] & 255) + (from[b + 1] & 255) + 2) >> 2);
    }
    return out;
  }

  /** local: compare each part with what is around it, instead of the whole picture at once. */
  private static String read(LuminanceSource from, boolean local) {
    try {
      return new QRCodeReader()
          .decode(new BinaryBitmap(local ? new HybridBinarizer(from) : new GlobalHistogramBinarizer(from)), HARD)
          .getText();
    } catch (ReaderException | RuntimeException unreadable) {
      return null;
    }
  }
}
