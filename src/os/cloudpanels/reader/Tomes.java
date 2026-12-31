package os.cloudpanels.reader;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.wifi.WifiManager;
import android.os.*;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.Calm;
import os.cloudpanels.cloude.T;
import os.cloudpanels.duo.lite.R;

/**
 * The detailed tip of a big volume in a collection: the volume is looked through once, where each issue begins and ends is kept, and its
 * tip gets the exact pages. The tips made here stay on the tablet: the collection of the iPad is not touched.
 */
final class Tomes {
  private Tomes() {}

  // ---- The maps ---------------------------------------------------------------------------------------------

  /** What was read of each one: its map, or that there is none. */
  private static final Map<String, Object> known = Collections.synchronizedMap(new HashMap<String, Object>());

  private static File file(Context c, String id) {
    return new File(new File(c.getFilesDir(), "volumes"), id);
  }

  /** Not on the main thread. Null: this one was never looked through. */
  static Tome map(Context c, String id) {
    Object had = known.get(id);
    if (had == null) {
      Tome t = null;
      byte[] b = Stash.read(file(c, id));
      try {
        if (b != null) t = Tome.of(new JSONObject(new String(b, "UTF-8")));
      } catch (Exception damaged) {
        t = null;
      }
      known.put(id, had = t == null ? "" : t);
    }
    return had instanceof Tome ? (Tome) had : null;
  }

  private static void keep(Context c, String id, Tome t) throws Exception {
    File f = file(c, id);
    f.getParentFile().mkdirs();
    Stash.write(f, t.json().toString().getBytes("UTF-8"));
    known.put(id, t);
  }

  static boolean known(String id) {
    return known.get(id) instanceof Tome;
  }

  /** Which issue of the volume a page is of, from 1. Null: nobody knows. */
  static Tome.Piece at(Context c, Book b, int page) {
    Tome t = map(c, b.id);
    return t == null ? null : t.at(page);
  }

  /** The same, only if it was already read from the card. */
  static Tome.Piece known(Book b, int page) {
    Object t = known.get(b.id);
    return t instanceof Tome ? ((Tome) t).at(page) : null;
  }

  // ---- The tips -----------------------------------------------------------------------------------------------

  private static File tips(Context c) {
    return new File(c.getFilesDir(), "dicas.json");
  }

  /** The tips made here for a collection, by the comic. Not on the main thread. */
  static synchronized JSONObject tips(Context c, String collection) {
    byte[] b = Stash.read(tips(c));
    try {
      JSONObject all = b == null ? null : new JSONObject(new String(b, "UTF-8")), o = all == null ? null : all.optJSONObject(collection);
      return o == null ? new JSONObject() : o;
    } catch (Exception damaged) {
      return new JSONObject();
    }
  }

  private static synchronized void tip(Context c, String collection, String id, JSONObject tip) throws Exception {
    byte[] b = Stash.read(tips(c));
    JSONObject all;
    try {
      all = b == null ? new JSONObject() : new JSONObject(new String(b, "UTF-8"));
    } catch (JSONException damaged) {
      all = new JSONObject();
    }
    JSONObject o = all.optJSONObject(collection);
    if (o == null) all.put(collection, o = new JSONObject());
    o.put(id, tip);
    Stash.write(tips(c), all.toString().getBytes("UTF-8"));
  }

  /** A collection has another name now, and its tips go along. now: null, it is gone. */
  static synchronized void renamed(Context c, String was, String now) {
    byte[] b = Stash.read(tips(c));
    if (b == null) return;
    try {
      JSONObject all = new JSONObject(new String(b, "UTF-8"));
      Object o = all.remove(was);
      if (o == null) return;
      if (now != null) all.put(now, o);
      Stash.write(tips(c), all.toString().getBytes("UTF-8"));
    } catch (Exception damaged) {
      return;
    }
  }

  // ---- Making one -------------------------------------------------------------------------------------------------

  private static final class Job {
    final Book book;
    final String title, details, collection, around;
    volatile boolean stop;
    volatile String told = T.s("Preparing…");
    volatile int percent;

    Job(Book b, String title, String details, String collection, String around) {
      book = b;
      this.title = title;
      this.details = details;
      this.collection = collection;
      this.around = around;
    }
  }

  interface Over {
    /** tip: the new one, or null when there is none. said: what there is to tell. */
    void over(String id, JSONObject tip, String said);
  }

  private static volatile Job job;
  /** Told each time that something changes. Only on the main thread, as the two after it. */
  static final Set<Runnable> heard = new LinkedHashSet<>();
  static Over onOver;
  /** It ended when nobody was looking. */
  static String late;
  private static final Handler main = new Handler(Looper.getMainLooper());

  static boolean going() {
    return job != null;
  }

  /** What is being done for this comic. Null: nothing. */
  static String told(String id) {
    Job j = job;
    return j == null || !j.book.id.equals(id) ? null : j.told;
  }

  /** The volume of now, and what is being done with it. */
  static String line() {
    Job j = job;
    return j == null ? "" : j.title + "\n" + j.told;
  }

  static void stop() {
    Job j = job;
    if (j == null || j.stop) return;
    say(j, T.s("Stopping…"), j.percent);
    j.stop = true;
    j.book.drop();
  }

  /** around: the collection, as the assistant reads it. */
  static void begin(Context c, Book b, String title, String details, String collection, String around) {
    if (job != null) return;
    final Context app = c.getApplicationContext();
    final Job j = job = new Job(b.aside(), title, details, collection, around);
    app.startService(new Intent(app, Work.class));
    new Thread("volume") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        String said;
        JSONObject made = null;
        try {
          made = work(app, j);
          said = T.s("The tip of {0} now has the exact pages.", title);
        } catch (Throwable e) {
          android.util.Log.w("duo", "volume", e);
          String m = String.valueOf(e.getMessage());
          said = j.stop ? T.s("Stopped. What was already looked at is kept for the next time.") : m.equals("one") ? T.s("This file has only one page.") : m.equals("many") ? T.s("This file has too many pages to be looked through.") : m.startsWith("ia") || m.equals("format-ia") ? Oracle.trouble(e) : Trouble.of(e);
        } finally {
          j.book.release();
        }
        // What was brought whole stays only if it is still needed: when the connection fell in the middle.
        if (made != null || j.stop) Book.over(app);
        final String all = said;
        final JSONObject tip = made;
        main.post(() -> {
          job = null;
          if (Work.one != null) Work.one.stopSelf();
          tell();
          if (onOver != null) onOver.over(j.book.id, tip, all);
          else late = all;
        });
      }
    }.start();
    changed();
  }

  private static void changed() {
    main.post(() -> {
      if (Work.one != null && job != null) Work.one.fresh();
      tell();
    });
  }

  private static void tell() {
    for (Runnable r : new ArrayList<>(heard)) r.run();
  }

  private static void say(Job j, String s, int percent) {
    if (j.stop || j.told.equals(s)) return;
    j.told = s;
    j.percent = percent;
    changed();
  }

  private static void check(Job j) throws IOException {
    if (j.stop) throw new InterruptedIOException();
  }

  /** The tip, already written down. */
  private static JSONObject work(Context c, Job j) throws Exception {
    Tome t = map(c, j.book.id);
    if (t == null) {
      t = look(c, j);
      keep(c, j.book.id, t);
      clear(new File(c.getCacheDir(), "volumes"));
    }
    check(j);
    say(j, T.s("Writing the tip…"), 98);
    JSONObject tip = Tome.tip(Oracle.form(c, Tome.tipPrompt(T.code()), j.around + "\n\nVolume: " + j.title + "\nMap of the volume: " + t.text(j.title) + "\n\nWrite the detailed tip of this volume, with the exact pages.", Tome.tipForm(), 2, "medium"), t.pages);
    if (tip == null) throw new IOException("format-ia");
    check(j);
    tip(c, j.collection, j.book.id, tip);
    return tip;
  }

  /** How much room the sheets of one that was not finished take. */
  static long size(Context c) {
    long n = 0;
    File[] all = new File(c.getCacheDir(), "volumes").listFiles();
    if (all != null) for (File d : all) {
      File[] in = d.listFiles();
      if (in != null) for (File f : in) n += f.length();
    }
    return n;
  }

  static void clear(File folder) {
    File[] all = folder.listFiles();
    if (all != null) for (File f : all) {
      if (f.isDirectory()) clear(f);
      f.delete();
    }
  }

  // ---- Looking through it ---------------------------------------------------------------------------------------------

  private static Tome look(Context c, Job j) throws Exception {
    Book b = j.book;
    b.ready();
    b.monitor = percent -> say(j, T.s("Bringing the volume to the tablet: {0}%", percent), percent / 4);
    b.open(c, new Stash(c));
    b.unpack(null);
    for (int n = 0; !b.complete() && b.more(); n++) {
      check(j);
      if (n % 10 == 0) say(j, T.s("Finding the pages: {0}", b.count()), 0);
    }
    final int count = b.count();
    if (count < 2) throw new IOException("one");
    if (count > Tome.MOST) throw new IOException("many");
    List<String> names = new ArrayList<>();
    for (int i = 0; i < count; i++) names.add(b.path(i));
    List<Tome.Piece> marked = Tome.chapters(names, Tome.marks(b.about()));
    if (marked.size() >= 2) return Tome.of(marked, count, true);
    // One stopped in the middle goes on from there; of another volume, nothing is worth keeping.
    File top = new File(c.getCacheDir(), "volumes"), d = new File(top, b.id);
    File[] others = top.listFiles();
    if (others != null) for (File f : others) if (!f.equals(d)) {
      clear(f);
      f.delete();
    }
    d.mkdirs();
    List<File> sheets = new ArrayList<>();
    int[] lost = {0};
    for (int from = 1; from <= count; from += Tome.PER) {
      File f = new File(d, "folha-" + from + ".jpg");
      if (f.length() == 0) sheet(c, j, f, from, count, lost);
      sheets.add(f);
    }
    List<Tome.Piece> starts = new ArrayList<>(), issues = new ArrayList<>(), out = new ArrayList<>();
    for (int at = 0; at < sheets.size(); at += Tome.SHEETS) {
      check(j);
      int to = Math.min(sheets.size(), at + Tome.SHEETS), first = at * Tome.PER + 1, last = Math.min(count, to * Tome.PER);
      say(j, T.s("Finding where each issue begins: pages {0} to {1}", first, last), 70 + 14 * at / sheets.size());
      List<Object> parts = new ArrayList<Object>(sheets.subList(at, to));
      parts.add(Tome.startsPrompt(j.title, count, first, last, j.details));
      starts.addAll(Tome.starts(asked(c, new File(d, "comecos-" + first + ".txt"), "starts", parts), first, last));
    }
    for (Tome.Piece p : starts) if (p.kind.equals("issue")) issues.add(p);
    // The first page of each issue from near, and the opening of the volume, for its table of contents.
    int front = issues.isEmpty() ? 0 : Math.min(4, issues.get(0).from - 1);
    for (int at = 0; at < issues.size(); at += Tome.NEAR) {
      check(j);
      List<Tome.Piece> some = issues.subList(at, Math.min(issues.size(), at + Tome.NEAR));
      say(j, T.s("Reading which issue each one is: {0} of {1}", at + some.size(), issues.size()), 84 + 13 * at / issues.size());
      List<Integer> opening = new ArrayList<>(), pages = new ArrayList<>(), all = new ArrayList<>();
      for (int p = 1; at == 0 && p <= front; p++) opening.add(p);
      for (Tome.Piece p : some) pages.add(p.from);
      all.addAll(opening);
      all.addAll(pages);
      List<Object> parts = new ArrayList<>();
      for (int p : all) {
        check(j);
        File f = new File(d, "perto-" + p + ".jpg");
        if (f.length() == 0) near(b, p - 1, f);
        parts.add("Page " + p);
        parts.add(f);
      }
      parts.add(Tome.nearPrompt(j.title, count, pages, opening));
      Tome.nearer(asked(c, new File(d, "leitura-" + pages.get(0) + "-" + pages.size() + ".txt"), "pages", parts), some);
    }
    for (Tome.Piece p : starts) if (!p.kind.equals("none")) out.add(p);
    return Tome.of(out, count, false);
  }

  /** Each answer is paid for: it stays until the volume is done, for when something stops it in the middle. */
  private static String asked(Context c, File kept, String list, List<Object> parts) throws Exception {
    byte[] b = Stash.read(kept);
    if (b != null) return new String(b, "UTF-8");
    String s = Oracle.look(c, Tome.SYSTEM, parts);
    if (!Tome.has(s, list)) throw new IOException("format-ia");
    Stash.write(kept, s.getBytes("UTF-8"));
    return s;
  }

  private static Bitmap page(Book b, int i, int side) throws Exception {
    b.ready();
    return b.isPdf() ? b.draw(i, side) : Book.decode(b.bytes(i), Math.round(side / 1.65f), false, null);
  }

  /** Twenty pages, small, each with its number under it. */
  private static void sheet(Context c, Job j, File to, int from, int count, int[] lost) throws Exception {
    final int side = Tome.SIDE, w = side / Tome.ACROSS, h = side / Tome.DOWN, band = 32, pad = 6;
    Bitmap all = Bitmap.createBitmap(side, side, Bitmap.Config.RGB_565);
    Canvas on = new Canvas(all);
    on.drawColor(Color.WHITE);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    p.setTypeface(Typeface.DEFAULT_BOLD);
    p.setTextAlign(Paint.Align.CENTER);
    for (int i = 0; i < Tome.PER && from + i <= count; i++) {
      // A game, a finger on the screen, and the pages of who is reading go first.
      if (!Calm.rest(c, () -> !j.stop)) check(j);
      for (int n = 0; Saver.reading.get() > 0 && n < 60 && !j.stop; n++) SystemClock.sleep(50);
      check(j);
      say(j, T.s("Reading the volume: page {0} of {1}", from + i, count), 70 * (from + i) / count);
      Bitmap pic = null;
      for (int tries = 0; tries < 2 && pic == null; tries++)
        try {
          pic = page(j.book, from + i - 1, 330);
        } catch (Exception | OutOfMemoryError e) {
          check(j);
          if (tries == 0 && Trouble.passes(e)) SystemClock.sleep(4000);
        }
      // Many in a row that do not come: the connection is gone, and nothing is made of empty pages.
      lost[0] = pic == null ? lost[0] + 1 : 0;
      if (lost[0] >= 8) {
        all.recycle();
        throw j.book.away() ? new java.net.SocketTimeoutException() : new IOException("format");
      }
      int x = i % Tome.ACROSS * w, y = i / Tome.ACROSS * h, aw = w - 2 * pad, ah = h - band - 2 * pad;
      if (pic != null) {
        float s = Math.min(aw / (float) pic.getWidth(), ah / (float) pic.getHeight()), pw = pic.getWidth() * s, ph = pic.getHeight() * s, left = x + pad + (aw - pw) / 2, top = y + pad + ah - ph;
        on.drawBitmap(pic, null, new RectF(left, top, left + pw, top + ph), p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xff8a8a8a);
        on.drawRect(left, top, left + pw, top + ph, p);
        p.setStyle(Paint.Style.FILL);
        pic.recycle();
      } else {
        p.setColor(0xffe6e6e6);
        on.drawRect(x + pad, y + pad, x + pad + aw, y + pad + ah, p);
        p.setColor(0xff777777);
        p.setTextSize(28);
        on.drawText("?", x + w / 2f, y + pad + ah / 2f, p);
      }
      p.setColor(0xff111111);
      on.drawRect(x + pad, y + h - pad - band, x + pad + aw, y + h - pad, p);
      p.setColor(Color.WHITE);
      p.setTextSize(24);
      on.drawText("" + (from + i), x + w / 2f, y + h - pad - band / 2f + 9, p);
    }
    write(all, to, 80);
  }

  private static void near(Book b, int i, File to) throws Exception {
    Bitmap pic = page(b, i, 1100);
    float s = Math.min(1, Math.min(640f / pic.getWidth(), 960f / pic.getHeight()));
    Bitmap small = s < 1 ? Bitmap.createScaledBitmap(pic, Math.max(1, Math.round(pic.getWidth() * s)), Math.max(1, Math.round(pic.getHeight() * s)), true) : pic;
    if (small != pic) pic.recycle();
    write(small, to, 82);
  }

  private static void write(Bitmap b, File to, int quality) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    b.compress(Bitmap.CompressFormat.JPEG, quality, out);
    b.recycle();
    if (!Stash.write(to, out.toByteArray())) throw new IOException("pack-room");
  }

  // ---- What Android sees ---------------------------------------------------------------------------------------------------

  /** Keeps the tablet awake for as long as it takes, also with the screen off, and tells how far it is. */
  public static final class Work extends Service {
    private static final int NOTE = 10;
    private static Work one;
    private PowerManager.WakeLock awake;
    private WifiManager.WifiLock wifi;

    public IBinder onBind(Intent i) {
      return null;
    }

    public void onCreate() {
      super.onCreate();
      one = this;
      awake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:volume");
      awake.setReferenceCounted(false);
      wifi = ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE)).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "duo:volume");
      wifi.setReferenceCounted(false);
    }

    public int onStartCommand(Intent i, int flags, int id) {
      if (i != null && "parar".equals(i.getAction())) Tomes.stop();
      fresh();
      if (job == null) stopSelf();
      return START_NOT_STICKY;
    }

    public void onDestroy() {
      one = null;
      if (awake.isHeld()) awake.release();
      if (wifi.isHeld()) wifi.release();
      super.onDestroy();
    }

    private static final class Channel {
      static Notification.Builder on(Context c) {
        ((NotificationManager) c.getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("volume", T.s("Detailed tips"), NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(c, "volume");
      }

      static void front(Service s, Notification n) {
        s.startForeground(NOTE, n, 1); // Data being brought.
      }
    }

    private void fresh() {
      Job j = job;
      if (j != null) {
        awake.acquire(10 * 60000);
        wifi.acquire();
      }
      int flags = Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0;
      Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? Channel.on(this) : new Notification.Builder(this);
      Intent open = new Intent().setClassName(this, "os.cloudpanels.studio.Studio");
      b.setSmallIcon(R.drawable.icon).setOngoing(true).setShowWhen(false).setContentTitle(j == null ? T.s("Detailed tips") : j.title).setContentText(j == null ? "" : j.told)
          .setProgress(100, j == null ? 0 : j.percent, false).setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
          .addAction(android.R.drawable.ic_menu_close_clear_cancel, T.s("Stop"), PendingIntent.getService(this, 1, new Intent(this, Work.class).setAction("parar"), PendingIntent.FLAG_UPDATE_CURRENT | flags));
      if (Build.VERSION.SDK_INT >= 29) Channel.front(this, b.build());
      else startForeground(NOTE, b.build());
    }
  }
}
