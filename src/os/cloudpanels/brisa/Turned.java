package os.cloudpanels.brisa;

import android.content.ContentResolver;
import android.net.Uri;
import java.io.*;

/** How much a photograph has to be turned to stand, as the camera wrote in it. */
public final class Turned {
  private Turned() {}

  public static int of(ContentResolver r, Uri uri) {
    try (InputStream in = new BufferedInputStream(r.openInputStream(uri))) {
      if (in.read() != 0xff || in.read() != 0xd8) return 0;
      for (int k = 0; k < 24; k++) {
        if (in.read() != 0xff) return 0;
        int kind = in.read(), n = (in.read() << 8 | in.read()) - 2;
        if (kind == 0xda || n < 0) return 0;
        byte[] b = new byte[kind == 0xe1 ? Math.min(n, 65536) : 0];
        int at = 0;
        while (at < b.length) {
          int m = in.read(b, at, b.length - at);
          if (m < 0) return 0;
          at += m;
        }
        for (long left = n - b.length; left > 0; ) {
          long m = in.skip(left);
          if (m <= 0) return 0;
          left -= m;
        }
        if (b.length < 20 || b[0] != 'E' || b[1] != 'x' || b[2] != 'i' || b[3] != 'f') continue;
        boolean little = b[6] == 'I';
        int dir = 6 + num(b, 10, 4, little), many = num(b, dir, 2, little);
        for (int i = 0; i < many; i++) {
          int e = dir + 2 + i * 12;
          if (num(b, e, 2, little) != 0x112) continue;
          int v = num(b, e + 8, 2, little);
          return v == 3 ? 180 : v == 6 ? 90 : v == 8 ? 270 : 0;
        }
        return 0;
      }
    } catch (Exception unreadable) {
      return 0;
    }
    return 0;
  }

  private static int num(byte[] b, int at, int n, boolean little) {
    int v = 0;
    for (int i = 0; i < n; i++) v |= (b[at + i] & 255) << 8 * (little ? i : n - 1 - i);
    return v;
  }
}
