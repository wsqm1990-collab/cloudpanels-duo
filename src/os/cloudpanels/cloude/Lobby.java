package os.cloudpanels.cloude;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import os.cloudpanels.reader.Health;

/** Nothing but the lock, in front of a screen that is not of this app. It goes away when the lock opens. */
public final class Lobby extends Activity {
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    setContentView(new View(this));
    Kit.whole(this);
  }

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    if (!Gate.isShut()) finish();
  }

  public void onBackPressed() {
    if (!Gate.isShut()) finish();
  }
}
