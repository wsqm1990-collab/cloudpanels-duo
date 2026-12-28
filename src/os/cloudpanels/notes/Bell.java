package os.cloudpanels.notes;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
import os.cloudpanels.cloude.Clock;
import os.cloudpanels.cloude.T;

/** What has to be remembered at an hour. Only the next one is given to Android; each one that rings asks for the one after it. */
public final class Bell extends BroadcastReceiver {
  static final String RING = "os.cloudpanels.notes.TOCAR", LATER = "os.cloudpanels.notes.ADIADO";
  /** What the tablet missed while it was off still counts for this long. */
  private static final long LATE = 12 * 3600000L;

  /** One time that rings. */
  static final class Time {
    long at;
    int day;
    Store.Item item;
  }

  /** Everything that rings after this moment and until that one, in order. */
  static List<Time> between(Store s, long from, long to) {
    List<Time> v = new ArrayList<>();
    int first = Days.today() - 2, last = first + 70;
    List<Store.Item> all = new ArrayList<>();
    for (Store.Item i : s.items) if (i.warn >= 0) all.add(i);
    for (Store.List_ l : s.lists) for (Store.Row r : l.rows) if (r.day != 0 && r.warn >= 0 && !r.done) all.add(Store.of(l, r));
    for (Store.Item i : all)
      for (int d = Math.max(first, i.day); d <= last; d++) {
        // What takes many days rings only at the start.
        if (!i.on(d) || i.repeat == Store.ONCE && d != i.day || i.task && i.ticked(d)) {
          if (i.repeat == Store.ONCE && d > i.day) break;
          continue;
        }
        // Without an hour, at nine in the morning.
        long at = Days.at(d, i.from >= 0 ? i.from : 540) - i.warn * 60000L;
        if (at <= from || at > to) continue;
        Time t = new Time();
        t.at = at;
        t.day = d;
        t.item = i;
        v.add(t);
      }
    Collections.sort(v, (a, b) -> Long.compare(a.at, b.at));
    return v;
  }

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("sino", Context.MODE_PRIVATE);
  }

  private static PendingIntent call(Context c, String what) {
    return PendingIntent.getBroadcast(c, what.equals(RING) ? 1 : 2, new Intent(c, Bell.class).setAction(what), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0));
  }

  private static void set(Context c, long at, String what) {
    AlarmManager m = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    PendingIntent p = call(c, what);
    try {
      if (at <= 0) m.cancel(p);
      else if (Build.VERSION.SDK_INT >= 23) m.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p);
      else m.setExact(AlarmManager.RTC_WAKEUP, at, p);
    } catch (RuntimeException refused) {
      return; // Newer systems may say no; then it only shows on the first screen.
    }
  }

  /** Asks Android for the next one. */
  static void plan(Context c) {
    long now = System.currentTimeMillis();
    List<Time> v = between(Store.of(c), now, now + 60 * 86400000L);
    set(c, v.isEmpty() ? 0 : v.get(0).at, RING);
  }

  /** Again in a while. */
  static void later(Context c, String title, String about, boolean loud, int minutes) {
    long at = System.currentTimeMillis() + minutes * 60000L;
    prefs(c).edit().putLong("adiado", at).putString("adiadoT", title).putString("adiadoS", about).putBoolean("adiadoA", loud).apply();
    set(c, at, LATER);
  }

  public void onReceive(Context c, Intent i) {
    Clock.mend(c);
    PowerManager.WakeLock w = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "cloude:sino");
    w.acquire(8000);
    String what = i.getAction() == null ? "" : i.getAction();
    SharedPreferences p = prefs(c);
    long now = System.currentTimeMillis();
    if (what.equals(LATER)) {
      String t = p.getString("adiadoT", "");
      p.edit().remove("adiado").remove("adiadoT").apply();
      if (!t.isEmpty()) Ring.show(c, t, p.getString("adiadoS", ""), p.getBoolean("adiadoA", false));
      return;
    }
    boolean start = !what.equals(RING);
    long seen = p.getLong("visto", now - 60000);
    // From the last one that rang until now; the tablet may have been off, or its clock may have changed.
    List<Time> due = between(Store.of(c), Math.max(seen, now - LATE), now + 1500);
    p.edit().putLong("visto", now + 1500).apply();
    long later = p.getLong("adiado", 0);
    if (start && later > 0) set(c, Math.max(now + 3000, later), LATER);
    if (!due.isEmpty()) {
      Time t = due.get(due.size() - 1);
      boolean loud = false;
      for (Time x : due) loud |= x.item.loud && now - x.at < 600000;
      String about = due.size() > 1 ? T.s("and {0} more", due.size() - 1) : t.item.from < 0 ? Days.near(t.day) : t.item.warn == 0 ? T.s("now, {0}", Days.hour(t.item.from)) : T.s("{0}, at {1}", Days.near(t.day), Days.hour(t.item.from));
      Ring.show(c, t.item.title, about, loud);
    }
    plan(c);
  }
}
