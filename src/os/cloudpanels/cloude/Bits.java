package os.cloudpanels.cloude;

import android.content.*;
import android.graphics.*;
import android.os.BatteryManager;
import android.view.View;
import java.util.*;

/** The hour, the Wi-Fi and the battery, in the corner of every screen. */
public final class Bits extends View {
  private final Kit k;
  private final boolean hour;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF r = new RectF();
  private int percent = -1, level = -1;
  private boolean plugged, listening;
  private Ink.Glyph leaf;
  /** Over a picture: all in white, with a little shadow. */
  boolean bright;
  private String now = "";
  private boolean saving;
  private final Runnable thrift = () -> {
    if (saving == Thrift.on()) return;
    saving = Thrift.on();
    requestLayout();
    invalidate();
  };
  private final BroadcastReceiver ear =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          hear(i);
        }
      };

  public Bits(Kit k, boolean hour) {
    super(k.a);
    this.k = k;
    this.hour = hour;
    setContentDescription(T.s("Battery and Wi-Fi"));
  }

  public static int battery(Context c) {
    Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    return i == null ? -1 : percent(i);
  }

  static int percent(Intent i) {
    int n = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), of = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
    return n < 0 || of <= 0 ? -1 : Math.min(100, Math.round(100f * n / of));
  }

  public static String hour(Context c) {
    Clock.mend(c);
    Calendar t = Calendar.getInstance();
    return String.format(Locale.US, "%02d:%02d", t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE));
  }

  private void hear(Intent i) {
    if (Intent.ACTION_BATTERY_CHANGED.equals(i.getAction())) {
      int n = percent(i);
      boolean in = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
      if (n == percent && in == plugged) return;
      percent = n;
      plugged = in;
    } else {
      now = hour(getContext());
      level = Radio.level(getContext());
    }
    invalidate();
  }

  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    now = hour(getContext());
    level = Radio.level(getContext());
    IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
    f.addAction(Intent.ACTION_TIME_TICK);
    f.addAction(Intent.ACTION_TIME_CHANGED);
    f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    f.addAction("android.net.conn.CONNECTIVITY_CHANGE");
    f.addAction("android.net.wifi.RSSI_CHANGED");
    getContext().registerReceiver(ear, f);
    listening = true;
    Thrift.hear(thrift);
    thrift.run();
  }

  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    if (listening) getContext().unregisterReceiver(ear);
    listening = false;
    Thrift.deaf(thrift);
  }

  protected void onMeasure(int w, int h) {
    setMeasuredDimension(k.dp((hour ? 160 : 96) + (saving ? 20 : 0)), k.dp(40));
  }

  protected void onDraw(Canvas c) {
    float u = k.density, y = getHeight() / 2f, x = getWidth() - 2 * u;
    p.setTypeface(k.medium);
    p.setTextSize(13.5f * u);
    p.setTextAlign(Paint.Align.RIGHT);
    // The battery.
    if (percent >= 0) {
      boolean low = percent < 15 && !plugged;
      String s = percent + "%";
      p.setStyle(Paint.Style.FILL);
      p.setColor(low ? Ink.WARM : bright ? 0xffffffff : Ink.MUTED);
      c.drawText(s, x, y + 4.8f * u, p);
      x -= p.measureText(s) + 7 * u;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1.4f * u);
      p.setColor(low ? Ink.WARM : bright ? 0xffffffff : Ink.DIM);
      r.set(x - 23 * u, y - 5.5f * u, x - 3 * u, y + 5.5f * u);
      c.drawRoundRect(r, 3 * u, 3 * u, p);
      p.setStyle(Paint.Style.FILL);
      r.set(x - 1.8f * u, y - 2.2f * u, x, y + 2.2f * u);
      c.drawRoundRect(r, u, u, p);
      p.setColor(plugged ? Ink.LIME : low ? Ink.WARM : bright ? 0xffffffff : 0xffd6dee8);
      r.set(x - 21 * u, y - 3.5f * u, x - 21 * u + Math.max(2 * u, 16 * u * percent / 100), y + 3.5f * u);
      c.drawRoundRect(r, 1.5f * u, 1.5f * u, p);
      x -= 23 * u + 11 * u;
      if (saving) {
        // A leaf: the battery is being saved.
        if (leaf == null) leaf = k.glyph("leaf", 16, Ink.LIME);
        c.save();
        c.translate(x - 13 * u, y - leaf.getIntrinsicHeight() / 2f);
        leaf.draw(c);
        c.restore();
        x -= 20 * u;
      }
    }
    // The Wi-Fi: a dot and three waves, lit as far as it reaches.
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeWidth(1.8f * u);
    float cx = x - 9 * u, cy = y + 6 * u;
    for (int i = 1; i < 4; i++) {
      float d = 4.1f * u * i;
      r.set(cx - d, cy - d, cx + d, cy + d);
      p.setColor(level >= i ? bright ? 0xffffffff : 0xffd6dee8 : bright ? 0x55ffffff : 0xff3b495b);
      c.drawArc(r, 225, 90, false, p);
    }
    p.setStyle(Paint.Style.FILL);
    p.setColor(level >= 0 ? bright ? 0xffffffff : 0xffd6dee8 : bright ? 0x55ffffff : 0xff3b495b);
    c.drawCircle(cx, cy - .4f * u, 1.7f * u, p);
    if (hour) {
      p.setColor(Ink.TEXT);
      p.setTypeface(k.semi);
      p.setTextSize(14 * u);
      p.setTextAlign(Paint.Align.LEFT);
      c.drawText(now, 2 * u, y + 5 * u, p);
    }
  }
}
