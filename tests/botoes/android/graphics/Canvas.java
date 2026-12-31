package android.graphics;

/** Só no computador: nada é desenhado, mas fica dito quantas figuras foram postas na tela. */
public class Canvas {
  public int put;

  public Canvas() {}

  public Canvas(Bitmap b) {}

  public void drawBitmap(Bitmap b, float x, float y, Paint p) {
    put++;
  }

  public void drawRoundRect(RectF r, float a, float b, Paint p) {}

  public void drawRect(float l, float t, float r, float b, Paint p) {}

  public void save() {}

  public void restore() {}

  public void translate(float x, float y) {}

  public void scale(float x, float y) {}

  public void drawPath(Path p, Paint q) {}

  public void drawCircle(float x, float y, float r, Paint p) {}

  public void drawArc(RectF r, float from, float sweep, boolean middle, Paint p) {}

  public void drawText(String s, float x, float y, Paint p) {}

  public void drawBitmap(Bitmap b, Object from, RectF to, Paint p) {}
}
