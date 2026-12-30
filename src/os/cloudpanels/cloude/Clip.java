package os.cloudpanels.cloude;

import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;

/** A film of the tutorial, over and over, for as long as it is on the screen. */
final class Clip extends View {
  private static final int LOOP = 3400;
  private final Kit k;
  private final Films films;
  private int kind;
  private long since;

  Clip(Kit k) {
    super(k.a);
    this.k = k;
    films = new Films(k.title);
  }

  Clip show(int kind, String says) {
    this.kind = kind;
    since = SystemClock.uptimeMillis();
    setContentDescription(says);
    invalidate();
    return this;
  }

  protected void onDraw(Canvas c) {
    films.draw(c, kind, (SystemClock.uptimeMillis() - since) % LOOP / (float) LOOP, getWidth(), getHeight(), k.dp(24));
    if (getWindowToken() != null && isShown()) postInvalidateDelayed(40);
  }
}
