package android.view;

import android.content.Context;
import android.graphics.Canvas;

/** Só no computador: tem tamanho, e mais nada. */
public class View {
  public int wide, tall;
  public CharSequence said;

  public View(Context c) {}

  public int getWidth() {
    return wide;
  }

  public int getHeight() {
    return tall;
  }

  public void invalidate() {}

  public void invalidate(int a, int b, int c, int d) {}

  public void setContentDescription(CharSequence s) {
    said = s;
  }

  public boolean postDelayed(Runnable r, long ms) {
    return true;
  }

  public boolean removeCallbacks(Runnable r) {
    return true;
  }

  public ViewParent getParent() {
    return no -> {};
  }

  public boolean onTouchEvent(MotionEvent e) {
    return false;
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {}

  protected void onDraw(Canvas c) {}
}
