package os.cloudpanels.cloude;

import android.app.Activity;
import android.content.*;
import android.os.*;
import android.view.Gravity;
import android.widget.TextView;

/**
 * Opens the app again, from the start. It lives in a process of its own, so that it is still there when the other one goes:
 * the words of a screen are chosen when it is made, and a new language needs all of them made again.
 */
public final class Again extends Activity {
  /** How many drawings and pages are being written to the disk now, by any screen. */
  public static final java.util.concurrent.atomic.AtomicInteger writing = new java.util.concurrent.atomic.AtomicInteger();

  /** where: what the start is asked to open then, as in "ajustes". */
  static void go(Activity a, String where) {
    go(a, where, 60);
  }

  /** Not in the middle of a drawing being saved: a large one takes a few seconds. */
  private static void go(Activity a, String where, int more) {
    if (writing.get() > 0 && more > 0) {
      new Handler(Looper.getMainLooper()).postDelayed(() -> go(a, where, more - 1), 250);
      return;
    }
    Gate.pass();
    a.startActivity(new Intent(a, Again.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION).putExtra("era", android.os.Process.myPid()).putExtra("destino", where));
    a.overridePendingTransition(0, 0);
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    // In this process the words are already the new ones.
    Kit k = new Kit(this);
    TextView t = k.text(T.s("Changing the language…"), 15, Ink.MUTED);
    t.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    t.setPadding(k.dp(24), 0, k.dp(24), k.dp(96));
    setContentView(t);
    Kit.whole(this);
    final Handler h = new Handler();
    // A moment for what was still being written.
    h.postDelayed(() -> {
      int old = getIntent().getIntExtra("era", 0);
      if (old > 0 && old != android.os.Process.myPid()) android.os.Process.killProcess(old);
      h.postDelayed(() -> {
        startActivity(new Intent(this, Desk.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION).putExtra("destino", getIntent().getStringExtra("destino")).putExtra("voltou", true));
        overridePendingTransition(0, 0);
        finish();
        h.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 1500);
      }, 250);
    }, 450);
  }
}
