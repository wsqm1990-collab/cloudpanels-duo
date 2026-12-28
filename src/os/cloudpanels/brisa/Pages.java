package os.cloudpanels.brisa;

import android.graphics.*;
import os.cloudpanels.cloude.T;

/** The frames of a comic page, ready to be drawn in. */
final class Pages {
  static final String[] NAMES = {T.s("No panels"), T.s("4 panels"), T.s("6 panels"), T.s("Opening and 3"), T.s("Column and 3"), T.s("3 strips")};

  private Pages() {}

  /** Parts of the page, inside its margins: left, top, right, bottom. */
  private static float[][] of(int kind) {
    switch (kind) {
      case 1: return new float[][] {{0, 0, .5f, .5f}, {.5f, 0, 1, .5f}, {0, .5f, .5f, 1}, {.5f, .5f, 1, 1}};
      case 2: return new float[][] {{0, 0, .5f, .334f}, {.5f, 0, 1, .334f}, {0, .334f, .5f, .667f}, {.5f, .334f, 1, .667f}, {0, .667f, .5f, 1}, {.5f, .667f, 1, 1}};
      case 3: return new float[][] {{0, 0, 1, .55f}, {0, .55f, .334f, 1}, {.334f, .55f, .667f, 1}, {.667f, .55f, 1, 1}};
      case 4: return new float[][] {{0, 0, .45f, 1}, {.45f, 0, 1, .334f}, {.45f, .334f, 1, .667f}, {.45f, .667f, 1, 1}};
      default: return new float[][] {{0, 0, 1, .334f}, {0, .334f, 1, .667f}, {0, .667f, 1, 1}};
    }
  }

  static Bitmap frames(int w, int h, int kind) {
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    c.drawColor(Color.WHITE);
    float m = w * .055f, g = w * .013f;
    Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
    line.setStyle(Paint.Style.STROKE);
    line.setStrokeJoin(Paint.Join.MITER);
    line.setStrokeWidth(Math.max(3, w * .0042f));
    line.setColor(0xff14181f);
    for (float[] q : of(kind)) {
      RectF r = new RectF(m + (w - 2 * m) * q[0] + (q[0] > 0 ? g : 0), m + (h - 2 * m) * q[1] + (q[1] > 0 ? g : 0), m + (w - 2 * m) * q[2] - (q[2] < 1 ? g : 0), m + (h - 2 * m) * q[3] - (q[3] < 1 ? g : 0));
      c.drawRect(r, cut);
      c.drawRect(r, line);
    }
    return b;
  }
}
