package android.graphics;

public class Bitmap {
  public enum Config {ARGB_8888}

  private final int w, h;

  private Bitmap(int w, int h) {
    this.w = w;
    this.h = h;
  }

  public static Bitmap createBitmap(int w, int h, Config c) {
    if (w < 1 || h < 1) throw new IllegalArgumentException(w + "x" + h);
    return new Bitmap(w, h);
  }

  public int getWidth() {
    return w;
  }

  public int getHeight() {
    return h;
  }

  public static Bitmap createScaledBitmap(Bitmap b, int w, int h, boolean f) {
    return b;
  }
}
