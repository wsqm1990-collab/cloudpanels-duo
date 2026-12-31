package os.cloudpanels.cloude;

import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;

/** A film of the tutorial, over and over, for as long as it is on the screen. */
public final class Clip extends View {
  /** A finger held on a balloon of a comic. */
  public static final int HOLD = 11;
  /** A book whose page turns, and whose letters grow. */
  public static final int BOOK = 12;
  /** A finger held on a word of a book. */
  public static final int WORD = 13;
  private static final int LOOP = 3400;
  private final Kit k;
  private final Films films;
  private int kind;
  private long since;

  public Clip(Kit k) {
    super(k.a);
    this.k = k;
    films = new Films(k.title);
  }

  public Clip show(int kind, String says) {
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
