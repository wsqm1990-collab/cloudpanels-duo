package android.graphics;

public class RectF {
  public float left, top, right, bottom;

  public RectF() {}

  public RectF(float l, float t, float r, float b) {
    set(l, t, r, b);
  }

  public void set(float l, float t, float r, float b) {
    left = l;
    top = t;
    right = r;
    bottom = b;
  }

  public void set(RectF o) {
    set(o.left, o.top, o.right, o.bottom);
  }

  public float width() {
    return right - left;
  }

  public float height() {
    return bottom - top;
  }

  public float centerX() {
    return (left + right) / 2;
  }

  public float centerY() {
    return (top + bottom) / 2;
  }

  public void offset(float x, float y) {
    set(left + x, top + y, right + x, bottom + y);
  }

  public void inset(float x, float y) {
    set(left + x, top + y, right - x, bottom - y);
  }

  public void union(float l, float t, float r, float b) {
    set(Math.min(left, l), Math.min(top, t), Math.max(right, r), Math.max(bottom, b));
  }

  public void union(RectF o) {
    union(o.left, o.top, o.right, o.bottom);
  }

  public void roundOut(Rect to) {
    to.set((int) Math.floor(left), (int) Math.floor(top), (int) Math.ceil(right), (int) Math.ceil(bottom));
  }

  public boolean equals(Object x) {
    if (!(x instanceof RectF)) return false;
    RectF o = (RectF) x;
    return left == o.left && top == o.top && right == o.right && bottom == o.bottom;
  }

  public int hashCode() {
    return Float.floatToIntBits(left + 31 * top);
  }
}
