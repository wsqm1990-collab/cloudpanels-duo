package os.cloudpanels.brisa;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.view.View;
import android.widget.FrameLayout;
import java.util.*;
import os.cloudpanels.cloude.Kit;

/** A screen with something to draw or write on: what the windows over it and the colours have to know. */
public abstract class Table extends Activity {
  public Kit k;
  public SharedPreferences p;
  /** What goes over the sheet: bars, windows, hints. */
  public FrameLayout over;
  Panel panel;
  public int color = 0xff14233b, second = 0xffffffff;
  public final List<Integer> recent = new ArrayList<>();

  /** Another colour in the hand. */
  protected abstract void paint(int c);

  /** The sheet, small, for the colours that are in it. Null: there is nothing to see. */
  protected abstract Bitmap glance(int side);

  /** What its palette is called. */
  protected abstract String called();

  /** The colours and the tools in use are written down. */
  protected abstract void keepTools();

  /** It goes among the last ones used. */
  public void used() {
    recent.remove((Integer) color);
    recent.add(0, color);
    while (recent.size() > 14) recent.remove(recent.size() - 1);
  }

  /** The window of the colours. */
  public void colors(View from) {
    new Colors(this).show(from);
  }

  /** True when a window was open, and now is not. */
  public boolean shut() {
    if (panel == null) return false;
    panel.close();
    return true;
  }
}
