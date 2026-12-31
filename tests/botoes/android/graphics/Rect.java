package android.graphics;

public class Rect {
  public int left, top, right, bottom;

  public Rect() {}

  public Rect(int l, int t, int r, int b) {
    left = l;
    top = t;
    right = r;
    bottom = b;
  }

  public void set(int l, int t, int r, int b) {
    left = l;
    top = t;
    right = r;
    bottom = b;
  }

  public boolean intersect(int l, int t, int r, int b) {
    if (left >= r || l >= right || top >= b || t >= bottom) return false;
    set(Math.max(left, l), Math.max(top, t), Math.min(right, r), Math.min(bottom, b));
    return true;
  }

  public int width() {
    return right - left;
  }

  public int height() {
    return bottom - top;
  }
}
