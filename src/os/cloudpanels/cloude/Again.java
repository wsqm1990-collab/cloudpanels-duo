package os.cloudpanels.cloude;

import android.app.Activity;
import android.content.*;
import android.os.*;

/**
 * Opens the app again, from the start. It lives in a process of its own, so that it is still there when the other one goes:
 * the words of a screen are chosen when it is made, and a new language needs all of them made again.
 */
public final class Again extends Activity {
  /** where: what the start is asked to open then, as in "ajustes". */
  static void go(Activity a, String where) {
    Gate.pass();
    a.startActivity(new Intent(a, Again.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION).putExtra("era", android.os.Process.myPid()).putExtra("destino", where));
    a.overridePendingTransition(0, 0);
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    final Handler h = new Handler();
    // A moment for what was still being written.
    h.postDelayed(() -> {
      int old = getIntent().getIntExtra("era", 0);
      if (old > 0 && old != android.os.Process.myPid()) android.os.Process.killProcess(old);
      h.postDelayed(() -> {
        startActivity(new Intent(this, Desk.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION).putExtra("destino", getIntent().getStringExtra("destino")));
        overridePendingTransition(0, 0);
        finish();
        h.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 1500);
      }, 250);
    }, 450);
  }
}
