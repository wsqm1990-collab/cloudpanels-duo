package os.cloudpanels.reader;

import android.app.*;
import android.content.*;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.*;
import android.view.KeyEvent;
import java.util.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.duo.lite.R;

/**
 * Keeps a comic being read aloud with the screen off: Android leaves the app alone, the processor and the Wi-Fi stay awake for as long as
 * somebody listens, and the buttons are in the notification, on the lock screen and on the headphones. All of it on the main thread.
 */
public final class Listen extends Service {
  /** Who reads. */
  public interface Player {
    boolean playing();

    String title();

    /** From 1; and how many there are, or zero while nobody knows. */
    int page();

    int pages();

    void play(boolean yes);

    void turn(int way);

    /** Where it is, in its own words. Null: the number of the page says it. */
    String where();

    /** What the notification opens. Null: the comic. */
    Intent open(Context c);
  }

  public static final int BACK = 1, PLAY = 2, NEXT = 3;
  private static final int NOTE = 9;
  /** Renewed with each page and each pause: if anything ever breaks, the tablet still goes to sleep. */
  private static final long LONG = 15 * 60000;

  private static Player who;
  private static Listen one;
  private static final List<Runnable> ears = new ArrayList<>();

  // ---- For who reads ----------------------------------------------------------------------------------

  public static void begin(Context c, Player p) {
    // Only one at a time: a book and a comic are not read together.
    if (who != null && who != p) who.play(false);
    who = p;
    if (one == null) c.startService(new Intent(c, Listen.class));
    changed(p);
  }

  /** It stopped, went on, or is on another page. */
  public static void changed(Player p) {
    if (who != p) return;
    if (one != null) one.fresh();
    tell();
  }

  public static void end(Player p) {
    if (who != p) return;
    who = null;
    if (one != null) one.stopSelf();
    tell();
  }

  private static void tell() {
    for (Runnable r : new ArrayList<>(ears)) r.run();
  }

  // ---- For the lock screen and for who saves the battery --------------------------------------------------

  /** Something is being listened to, or it was stopped a moment ago. */
  public static boolean on() {
    return who != null;
  }

  public static boolean playing() {
    return who != null && who.playing();
  }

  /** A big volume is being looked through, for its tip. */
  public static boolean reading() {
    return Tomes.going();
  }

  public static String title() {
    return who == null ? "" : who.title();
  }

  public static String where() {
    String own = who == null ? null : who.where();
    return own != null ? own : who == null ? "" : who.pages() > 0 ? T.s("Page {0} of {1}", who.page(), who.pages()) : T.s("Page {0}", who.page());
  }

  public static void press(int what) {
    if (who == null) return;
    if (what == PLAY) who.play(!who.playing());
    else who.turn(what == BACK ? -1 : 1);
  }

  public static void hear(Runnable r) {
    ears.add(r);
  }

  public static void deaf(Runnable r) {
    ears.remove(r);
  }

  // ---- What Android sees ------------------------------------------------------------------------------------

  private PowerManager.WakeLock awake;
  private WifiManager.WifiLock wifi;
  private AudioManager sound;
  /** Another app has the sound for a moment, and gives it back. */
  private boolean yielded, focused;
  private ComponentName keys;

  private final AudioManager.OnAudioFocusChangeListener focus =
      now -> {
        Player p = who;
        if (p == null) return;
        if (now == AudioManager.AUDIOFOCUS_GAIN) {
          if (yielded) p.play(true);
          yielded = false;
        } else if (now == AudioManager.AUDIOFOCUS_LOSS || now == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
          yielded = p.playing() && now == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT;
          if (!yielded) focused = false;
          p.play(false);
        }
      };

  /** The headphones came off: the tablet does not go on out loud. */
  private final BroadcastReceiver plug =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (who != null) who.play(false);
        }
      };

  private static final class Channel {
    static Notification.Builder on(Context c) {
      NotificationManager n = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
      n.createNotificationChannel(new NotificationChannel("ouvir", T.s("Reading aloud"), NotificationManager.IMPORTANCE_LOW));
      return new Notification.Builder(c, "ouvir");
    }

    static void front(Service s, Notification n) {
      s.startForeground(NOTE, n, 2); // Something being played.
    }
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  public void onCreate() {
    super.onCreate();
    one = this;
    awake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:ouvir");
    awake.setReferenceCounted(false);
    wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL, "duo:ouvir");
    wifi.setReferenceCounted(false);
    sound = (AudioManager) getSystemService(AUDIO_SERVICE);
    registerReceiver(plug, new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY));
    keys = new ComponentName(this, Keys.class);
    sound.registerMediaButtonEventReceiver(keys);
  }

  public int onStartCommand(Intent i, int flags, int id) {
    String what = i == null ? null : i.getAction();
    if (what != null) press(Integer.parseInt(what));
    fresh();
    if (who == null) stopSelf();
    return START_NOT_STICKY;
  }

  public void onDestroy() {
    one = null;
    stopForeground(true);
    ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).cancel(NOTE);
    if (awake.isHeld()) awake.release();
    if (wifi.isHeld()) wifi.release();
    sound.abandonAudioFocus(focus);
    sound.unregisterMediaButtonEventReceiver(keys);
    unregisterReceiver(plug);
    super.onDestroy();
  }

  private void fresh() {
    boolean on = playing();
    if (on) {
      awake.acquire(LONG);
      if (!wifi.isHeld()) wifi.acquire();
      if (!focused) focused = sound.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    } else {
      if (awake.isHeld()) awake.release();
      if (wifi.isHeld()) wifi.release();
      if (focused && !yielded) sound.abandonAudioFocus(focus);
      focused &= yielded;
    }
    Notification n = note(on);
    if (Build.VERSION.SDK_INT >= 29) Channel.front(this, n);
    else startForeground(NOTE, n);
    // While it is stopped, he may sweep it away.
    if (!on) stopForeground(false);
  }

  private Notification note(boolean on) {
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? Channel.on(this) : new Notification.Builder(this);
    int flags = Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0;
    Intent own = who == null ? null : who.open(this), open = own != null ? own : new Intent(this, Home.class).putExtra("destino", "retomar").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
    return b.setSmallIcon(R.drawable.icon)
        .setOngoing(on)
        .setShowWhen(false)
        .setContentTitle(title())
        .setContentText(where())
        .setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | flags))
        .addAction(android.R.drawable.ic_media_previous, T.s("Back"), press(BACK, flags))
        .addAction(on ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play, on ? T.s("Pause") : T.s("Listen"), press(PLAY, flags))
        .addAction(android.R.drawable.ic_media_next, T.s("Next~2"), press(NEXT, flags))
        .build();
  }

  private PendingIntent press(int what, int flags) {
    return PendingIntent.getService(this, what, new Intent(this, Listen.class).setAction("" + what), PendingIntent.FLAG_UPDATE_CURRENT | flags);
  }

  /** The buttons of the headphones. */
  public static final class Keys extends BroadcastReceiver {
    public void onReceive(Context c, Intent i) {
      KeyEvent e = i.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
      if (e == null || e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0 || who == null) return;
      switch (e.getKeyCode()) {
        case KeyEvent.KEYCODE_HEADSETHOOK:
        case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
          press(PLAY);
          break;
        case KeyEvent.KEYCODE_MEDIA_PLAY:
          who.play(true);
          break;
        case KeyEvent.KEYCODE_MEDIA_PAUSE:
        case KeyEvent.KEYCODE_MEDIA_STOP:
          who.play(false);
          break;
        case KeyEvent.KEYCODE_MEDIA_NEXT:
          press(NEXT);
          break;
        case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
          press(BACK);
          break;
      }
    }
  }
}
