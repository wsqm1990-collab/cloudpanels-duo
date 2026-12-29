package android.graphics;

/** Só no computador: nada é desenhado. */
public class Canvas {
  public void save() {}

  public void restore() {}

  public void translate(float x, float y) {}

  public void scale(float x, float y) {}

  public void drawPath(Path p, Paint q) {}

  public void drawBitmap(Bitmap b, Object from, RectF to, Paint p) {}
}
