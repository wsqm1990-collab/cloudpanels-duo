package os.cloudpanels.reader;

import android.graphics.Bitmap;
import android.graphics.RectF;
import java.util.*;

/** Split clean gutters at preview resolution, preserving each outer margin. */
final class Panels {
  private int w, h;
  private int[] rgb;
  private final ArrayList<RectF> list = new ArrayList<RectF>();
  private final boolean rtl;

  Panels(Bitmap b, boolean rtl) {
    this.rtl = rtl;
    float f = Math.min(1f, 360f / Math.max(b.getWidth(), b.getHeight()));
    w = Math.max(1, Math.round(b.getWidth() * f));
    h = Math.max(1, Math.round(b.getHeight() * f));
    Bitmap p = Bitmap.createScaledBitmap(b, w, h, true);
    rgb = new int[w * h];
    p.getPixels(rgb, 0, w, 0, 0, w, h);
    if (p != b) p.recycle();
  }

  static ArrayList<RectF> detect(Bitmap b, boolean rtl) {
    Panels p = new Panels(b, rtl);
    p.split(0, 0, p.w, p.h, 0);
    if (p.list.size() <= 1) p.list.clear();
    return p.list;
  }

  boolean clear(int fixed, int start, int end, boolean yLine) {
    int white = 0, black = 0;
    for (int i = start; i < end; i++) {
      int c = rgb[yLine ? fixed * w + i : i * w + fixed],
          r = (c >> 16) & 255,
          g = (c >> 8) & 255,
          b = c & 255;
      if (r > 237 && g > 237 && b > 237) white++;
      if (r < 16 && g < 16 && b < 16) black++;
    }
    return Math.max(white, black) >= (end - start) * .991;
  }

  int cut(int a, int b, int left, int right, boolean horizontal) {
    int min = Math.max(9, (horizontal ? h : w) / 9), begin = -1, best = -1, wide = 1;
    for (int i = a + min; i < b - min; i++) {
      if (clear(i, left, right, horizontal)) {
        if (begin < 0) begin = i;
      } else if (begin >= 0) {
        if (i - begin > wide) {
          wide = i - begin;
          best = (begin + i) / 2;
        }
        begin = -1;
      }
    }
    return best;
  }

  void split(int l, int t, int r, int b, int depth) {
    if (depth < 6 && list.size() < 32) {
      int k = cut(t, b, l, r, true);
      if (k >= 0) {
        split(l, t, r, k, depth + 1);
        split(l, k, r, b, depth + 1);
        return;
      }
      k = cut(l, r, t, b, false);
      if (k >= 0) {
        if (!rtl) {
          split(l, t, k, b, depth + 1);
          split(k, t, r, b, depth + 1);
        } else {
          split(k, t, r, b, depth + 1);
          split(l, t, k, b, depth + 1);
        }
        return;
      }
    }
    list.add(
        new RectF(
            Math.max(0, l - 3) / (float) w,
            Math.max(0, t - 3) / (float) h,
            Math.min(w, r + 3) / (float) w,
            Math.min(h, b + 3) / (float) h));
  }
}
