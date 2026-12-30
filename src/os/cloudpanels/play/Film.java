package os.cloudpanels.play;

import android.content.Context;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.View;
import os.cloudpanels.cloude.Ink;

/** One of the moving pictures of the games, over and over, for as long as it is on the screen. */
public final class Film extends View {
  public static final int SHELF = 0, HANDS = 1, REWIND = 2, BRING = 3, COVERS = 4, ERA = 5, AIR = 6, WALK = 7, CRAFT = 8;
  private final Reel reel;
  private final float round;
  private int kind;
  private long since;

  public Film(Context c, int kind, float round) {
    super(c);
    this.round = round;
    Signs.from(c.getAssets());
    reel = new Reel(Ink.semi(c), Ink.medium(c));
    reel.assets = c.getAssets();
    show(kind);
  }

  public void show(int n) {
    kind = n;
    since = SystemClock.uptimeMillis();
    invalidate();
  }

  protected void onDraw(Canvas c) {
    int all = Reel.LONG[kind];
    reel.draw(c, kind, (SystemClock.uptimeMillis() - since) % all / (float) all, getWidth(), getHeight(), round);
    if (getWindowToken() != null && isShown()) postInvalidateDelayed(40);
  }
}
