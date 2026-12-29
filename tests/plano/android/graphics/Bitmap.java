package android.graphics;

import java.io.OutputStream;

public class Bitmap {
  public enum CompressFormat {JPEG}

  public int getWidth() {
    return 256;
  }

  public int getHeight() {
    return 224;
  }

  public static Bitmap createScaledBitmap(Bitmap b, int w, int h, boolean f) {
    return b;
  }

  public boolean compress(CompressFormat f, int q, OutputStream o) {
    try {
      o.write(new byte[] {1, 2, 3});
    } catch (java.io.IOException never) {
      return false;
    }
    return true;
  }
}
