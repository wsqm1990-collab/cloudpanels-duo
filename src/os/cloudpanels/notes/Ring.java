package os.cloudpanels.notes;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** The reminder on the screen: a card over whatever is there, or an alarm that waits for somebody. */
public final class Ring extends Activity implements Gate.Free {
  private MediaPlayer sound;
  private final Handler handler = new Handler();
  private String title, about;
  private boolean loud, shown;

  static void show(Context c, String title, String about, boolean loud) {
    c.startActivity(new Intent(c, Ring.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NO_USER_ACTION).putExtra("t", title).putExtra("s", about).putExtra("a", loud));
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    begin(getIntent());
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    begin(i);
  }

  private void begin(Intent i) {
    title = i.getStringExtra("t") == null ? T.s("Reminder") : i.getStringExtra("t");
    about = i.getStringExtra("s") == null ? "" : i.getStringExtra("s");
    loud = i.getBooleanExtra("a", false);
    Kit k = new Kit(this);
    k.accent = Ink.SKY;
    FrameLayout all = new FrameLayout(this);
    all.setBackgroundColor(loud ? 0xe60a1018 : 0x660a1018);
    LinearLayout c = k.pad(k.col(), 22, 20, 22, 20);
    c.setBackground(Ink.box(k.density, 0xfa172230, 22, 0xff35506a));
    LinearLayout h = k.row();
    ImageView v = new ImageView(this);
    v.setImageDrawable(k.glyph("bell", 26, Ink.SKY));
    k.add(h, v, 28, 28);
    k.gap(h, 12);
    k.add(h, k.strong(Bits.hour(this), 17, Ink.SKY), 0, -2, 1);
    k.put(c, h);
    k.gap(c, 14);
    k.put(c, k.most(k.title(title, loud ? 30 : 25), 4));
    if (!about.isEmpty()) {
      k.gap(c, 8);
      k.put(c, k.text(about, 16, Ink.MUTED));
    }
    k.gap(c, 20);
    LinearLayout r = k.row();
    k.add(r, k.button(T.s("In 10 min"), "clock", Kit.SECOND, () -> {
      Bell.later(this, title, about, loud, 10);
      finish();
    }), 0, 54, 1);
    k.gap(r, 11);
    k.add(r, k.button(T.s("Got it"), "check", Kit.MAIN, this::finish), 0, 54, 1);
    k.put(c, r);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.dp(Math.min(500, k.width() - 32)), -2, loud ? Gravity.CENTER : Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    lp.topMargin = loud ? 0 : k.dp(26);
    all.addView(c, lp);
    setContentView(all);
    Kit.whole(this);
    Light.warm(this);
    c.setTranslationY(-k.dp(40));
    c.setAlpha(0);
    c.animate().translationY(0).alpha(1).setDuration(240).start();
    play();
    handler.removeCallbacksAndMessages(null);
    // The quiet one goes away by itself; the loud one tries again later.
    handler.postDelayed(() -> {
      if (loud) Bell.later(this, title, about, true, 10);
      finish();
    }, loud ? 180000 : 45000);
    shown = true;
  }

  private void play() {
    hush();
    try {
      Uri u = RingtoneManager.getActualDefaultRingtoneUri(this, loud ? RingtoneManager.TYPE_ALARM : RingtoneManager.TYPE_NOTIFICATION);
      if (u == null) u = RingtoneManager.getDefaultUri(loud ? RingtoneManager.TYPE_ALARM : RingtoneManager.TYPE_NOTIFICATION);
      if (u == null) return;
      sound = new MediaPlayer();
      sound.setAudioStreamType(loud ? AudioManager.STREAM_ALARM : AudioManager.STREAM_NOTIFICATION);
      sound.setDataSource(this, u);
      sound.setLooping(loud);
      sound.prepare();
      sound.start();
    } catch (java.io.IOException | RuntimeException silent) {
      hush(); // The card on the screen is enough.
    }
    Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
    if (v != null && v.hasVibrator()) v.vibrate(loud ? new long[] {0, 500, 400, 500, 400, 500} : new long[] {0, 180, 120, 180}, -1);
  }

  private void hush() {
    if (sound == null) return;
    try {
      sound.release();
    } catch (RuntimeException gone) {
      sound = null;
    }
    sound = null;
  }

  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    hush();
    super.onDestroy();
  }

  public void onBackPressed() {
    finish();
  }
}
