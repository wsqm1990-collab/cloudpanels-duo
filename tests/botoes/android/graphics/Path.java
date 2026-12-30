package android.graphics;

public class Path {
  public enum FillType {EVEN_ODD}

  public enum Direction {CW}

  public void setFillType(FillType t) {}

  public void moveTo(float x, float y) {}

  public void lineTo(float x, float y) {}

  public void close() {}

  public void addRoundRect(RectF r, float a, float b, Direction d) {}
}
