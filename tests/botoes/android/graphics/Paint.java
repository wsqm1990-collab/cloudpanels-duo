package android.graphics;

public class Paint {
  public static final int FILTER_BITMAP_FLAG = 2, ANTI_ALIAS_FLAG = 1;

  public enum Style {FILL, STROKE}

  public enum Cap {ROUND}

  public enum Join {ROUND}

  public Paint() {}

  public Paint(int flags) {}

  public void setAlpha(int a) {
    if (a < 0 || a > 255) throw new IllegalArgumentException("alpha " + a);
  }

  public void setXfermode(PorterDuffXfermode x) {}

  public void setStyle(Style s) {}

  public void setColor(int c) {}

  public void setStrokeWidth(float w) {}

  public void setStrokeCap(Cap c) {}

  public void setStrokeJoin(Join j) {}
}
