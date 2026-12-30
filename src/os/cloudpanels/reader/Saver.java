package os.cloudpanels.reader;

import android.app.*;
import android.content.*;
import android.net.wifi.WifiManager;
import android.os.*;
import java.io.*;
import java.net.SocketTimeoutException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.json.*;
import os.cloudpanels.cloude.Calm;
import os.cloudpanels.cloude.T;
import os.cloudpanels.duo.lite.R;

/**
 * Saves comics from MEGA on the memory card, one after the other, also while reading or with the
 * screen off. A connection that breaks goes on from where it was. The copy is the same comic as the
 * one in MEGA: same page, same favourites.
 */
public final class Saver extends Service {
  static final class Copy {
    String node, name, dir;
    File file;
    long size, time;
    /** Brought by itself, to read ahead: it may go by itself too. */
    volatile boolean auto;
  }

  static final class Job {
    Cloud file;
    String path = "";
    volatile String why = "";
    long order;
    volatile long done;
    volatile boolean failed, auto;

    int percent() {
      return (int) (done * 100 / Math.max(1, file.size()));
    }
  }

  // What the screen asks is answered without waiting for anybody: who changes it may be busy with the card or the vault.
  private static final Map<String, Copy> copies = new ConcurrentHashMap<>();
  private static final Map<String, Job> asked = new ConcurrentHashMap<>();
  /** The queue as it is now. Never changed after: a new one takes its place. */
  private static volatile List<Job> queue = Collections.emptyList();
  private static volatile boolean opened;
  private static boolean opening;
  // Guarded by Saver.class.
  private static final LinkedHashMap<String, Job> jobs = new LinkedHashMap<>();
  private static volatile Job current;
  private static Thread worker;

  /** Whether something is coming now, and not only waiting for the internet. */
  public static boolean going() {
    Job j = current;
    return j != null && j.why.isEmpty();
  }

  /** Told on the main thread, about once a second at most, while there is something new. */
  static volatile Runnable onChange;

  /** The reader is waiting for a page: it goes first. */
  static final java.util.concurrent.atomic.AtomicInteger reading = new java.util.concurrent.atomic.AtomicInteger();

  private static SharedPreferences prefs(Context c) {
    return c.getApplicationContext().getSharedPreferences("guardadas", MODE_PRIVATE);
  }

  // ---- What is saved -------------------------------------------------------------

  /** On the main thread it does not wait: what there is comes in a moment, and is told. */
  private static void open(final Context c) {
    if (opened) return;
    if (Looper.myLooper() == Looper.getMainLooper()) {
      if (opening) return;
      opening = true;
      Shelves.of(c).disk.execute(() -> open(c));
      return;
    }
    synchronized (Saver.class) {
      if (opened) return;
      List<Job> before = new ArrayList<>();
      List<String> lost = new ArrayList<>();
      for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet())
        try {
          JSONObject o = new JSONObject((String) e.getValue());
          if (e.getKey().startsWith("ok-")) {
            Copy k = new Copy();
            k.node = e.getKey().substring(3);
            k.name = o.getString("n");
            k.dir = o.getString("d");
            k.file = new File(o.getString("p"));
            k.size = o.getLong("s");
            k.time = o.optLong("t");
            k.auto = o.optBoolean("a");
            copies.put(k.node, k);
          } else if (e.getKey().startsWith("ask-")) {
            DataInputStream in =
                new DataInputStream(new ByteArrayInputStream(Vault.unlockText(c, o.getString("b"))));
            String share = in.readUTF(), node = in.readUTF(), name = in.readUTF(), dir = in.readUTF();
            long size = in.readLong();
            byte[] secret = new byte[in.readByte()];
            in.readFully(secret);
            Job j = new Job();
            j.file = new Cloud(share.isEmpty() ? null : share, node, name, dir, size, secret);
            j.path = o.optString("p");
            j.order = o.optLong("o");
            j.auto = o.optBoolean("a");
            j.why = o.optString("w");
            j.failed = !j.why.isEmpty();
            if (!j.path.isEmpty()) j.done = new File(j.path + ".part").length();
            before.add(j);
          }
        } catch (Exception unreadable) {
          lost.add(e.getKey());
        }
      if (!lost.isEmpty()) {
        SharedPreferences.Editor e = prefs(c).edit();
        for (String k : lost) e.remove(k);
        e.commit();
      }
      Collections.sort(before, (a, b) -> Long.compare(a.order, b.order));
      for (Job j : before) jobs.put(j.file.node, j);
      lined();
      opened = true;
    }
    changed();
  }

  /** The queue changed. With Saver.class. */
  private static void lined() {
    asked.keySet().retainAll(jobs.keySet());
    asked.putAll(jobs);
    queue = Collections.unmodifiableList(new ArrayList<>(jobs.values()));
  }

  /** The copy on the tablet, when there is one and its card is in place. */
  static File saved(Context c, String node) {
    open(c);
    Copy k = copies.get(node);
    return k != null && k.file.length() == k.size ? k.file : null;
  }

  /** Where the copy is, even while its card is not in place. Null: there is none. */
  static File kept(Context c, String node) {
    open(c);
    Copy k = copies.get(node);
    return k == null ? null : k.file;
  }

  static boolean has(Context c, String node) {
    if (!opened) open(c);
    return copies.containsKey(node);
  }

  static List<Copy> copies(Context c) {
    open(c);
    List<Copy> all = new ArrayList<>(copies.values());
    final Map<Copy, int[]> keys = new IdentityHashMap<>();
    for (Copy k : all) keys.put(k, Names.key(k.dir + " / " + k.name));
    Collections.sort(all, (a, b) -> Names.compare(keys.get(a), keys.get(b)));
    return all;
  }

  static List<Job> jobs(Context c) {
    open(c);
    return queue;
  }

  /** The saved ones as comics of the tablet's own library. */
  static List<Book> books(Context c) {
    List<Book> out = new ArrayList<>();
    for (Copy k : copies(c)) if (k.file.isFile()) out.add(new Book(k.file, k.node, k.dir, k.name));
    return out;
  }

  /** 0 to 100 while on its way, or -1. */
  static int percent(String node) {
    Job j = asked.get(node);
    return j == null || j.failed ? -1 : j.percent();
  }

  // ---- Asking ----------------------------------------------------------------------

  /** Where the next one goes: the card when it is there. */
  static final class Room {
    File folder;
    long free;
    boolean card;
  }

  static Room room(Context c, long need) {
    File[] all = c.getExternalFilesDirs("HQs");
    Room best = null;
    for (int i = all.length - 1; i >= 0; i--) {
      if (all[i] == null || !all[i].isDirectory() && !all[i].mkdirs()) continue;
      Room r = new Room();
      r.folder = all[i];
      r.free = all[i].getUsableSpace();
      r.card = i > 0;
      long spare = (r.card ? 40L : 250L) * ArchiveIndex.MB; // The system needs some room of its own.
      if (r.free - spare > need) return r;
      if (best == null) best = r;
    }
    if (best != null && need == 0) return best;
    return null;
  }

  static void add(Context c, List<Cloud> files) {
    add(c, files, false);
  }

  private static void add(final Context c, final List<Cloud> files, final boolean auto) {
    Shelves.of(c).disk.execute(
        () -> {
          open(c);
          List<Job> mine = new ArrayList<>();
          long now = System.currentTimeMillis();
          for (Cloud f : files) {
            if (saved(c, f.node) != null) {
              if (!auto) keep(c, f.node);
              continue;
            }
            synchronized (Saver.class) {
              Job j = jobs.get(f.node);
              if (j == null) {
                j = new Job();
                j.file = f.twin();
                j.order = now++;
                j.auto = auto;
                jobs.put(f.node, j);
              }
              j.auto &= auto;
              j.failed = false;
              j.why = "";
              mine.add(j);
            }
          }
          synchronized (Saver.class) {
            lined();
          }
          changed();
          write(c, mine);
          wake(c);
        });
  }

  // ---- Reading ahead ---------------------------------------------------------------

  static boolean auto(Context c, String node) {
    open(c);
    Copy k = copies.get(node);
    return k != null && k.auto;
  }

  /** A copy that came by itself is his now: it stays. */
  static void keep(Context c, String node) {
    open(c);
    Copy k = copies.get(node);
    if (k == null || !k.auto) return;
    k.auto = false;
    write(c, k);
  }

  /** How much the ones that came by themselves take. */
  static long own(Context c) {
    open(c);
    long sum = 0;
    for (Copy k : copies.values()) if (k.auto) sum += k.size;
    for (Job j : queue) if (j.auto) sum += j.file.size();
    return sum;
  }

  static int owned(Context c) {
    open(c);
    int n = 0;
    for (Copy k : copies.values()) if (k.auto) n++;
    return n;
  }

  interface Done {
    boolean is(String node);
  }

  /**
   * Keeps these, the most wanted first, within so many bytes. Only copies that came by themselves
   * ever go: first the ones read to the end, then the oldest that are not wanted now.
   */
  static void ahead(final Context c, final List<Cloud> keep, final Done over, final long limit) {
    Shelves.of(c).disk.execute(() -> plan(c, keep, over, limit));
  }

  private static void plan(Context c, List<Cloud> keep, Done over, long limit) {
    List<Cloud> bring = new ArrayList<>();
    List<String> drop = new ArrayList<>(), stop = new ArrayList<>();
    open(c);
    Set<String> wanted = new HashSet<>();
    for (Cloud f : keep) wanted.add(f.node);
    List<Copy> mine = new ArrayList<>();
    long used = 0;
    for (Copy k : copies.values()) {
      if (!k.auto) continue;
      if (!wanted.contains(k.node) && over.is(k.node)) drop.add(k.node);
      else {
        mine.add(k);
        used += k.size;
      }
    }
    for (Job j : queue) if (j.auto && !wanted.contains(j.file.node)) stop.add(j.file.node);
    final List<String> order = new ArrayList<>();
    for (Cloud f : keep) order.add(f.node);
    // The first to give way comes first: not wanted, oldest; then the least wanted.
    Collections.sort(
        mine,
        (x, y) -> {
          int a = order.indexOf(x.node), b = order.indexOf(y.node);
          return a < 0 && b < 0 ? Long.compare(x.time, y.time) : a < 0 ? -1 : b < 0 ? 1 : b - a;
        });
    while (used > limit && !mine.isEmpty()) {
      Copy k = mine.remove(0);
      drop.add(k.node);
      used -= k.size;
    }
    for (Cloud f : keep) {
      if (copies.containsKey(f.node) && !drop.contains(f.node) || asked.containsKey(f.node)) continue;
      while (used + f.size() > limit && !mine.isEmpty() && !wanted.contains(mine.get(0).node)) {
        Copy k = mine.remove(0);
        drop.add(k.node);
        used -= k.size;
      }
      if (f.size() <= 0 || used + f.size() > limit || room(c, f.size()) == null) continue;
      used += f.size();
      bring.add(f);
    }
    for (String n : stop) cancel(c, n);
    for (String n : drop) remove(c, n);
    if (!bring.isEmpty()) add(c, bring, true);
  }

  private static String text(Copy k) {
    try {
      JSONObject o = new JSONObject().put("n", k.name).put("d", k.dir).put("p", k.file.getPath()).put("s", k.size).put("t", k.time);
      if (k.auto) o.put("a", true);
      return o.toString();
    } catch (JSONException never) {
      return "{}"; // Plain words and numbers.
    }
  }

  private static void write(final Context c, final Copy k) {
    Shelves.of(c).disk.execute(() -> prefs(c).edit().putString("ok-" + k.node, text(k)).commit());
  }

  static void again(final Context c) {
    Shelves.of(c).disk.execute(
        () -> {
          open(c);
          for (Job j : queue) {
            j.failed = false;
            j.why = "";
          }
          write(c, queue);
          wake(c);
        });
  }

  /** At the start of the app: what was left halfway goes on. */
  static void awaken(final Context c) {
    Shelves.of(c).disk.execute(() -> wake(c.getApplicationContext()));
  }

  private static void wake(Context c) {
    open(c);
    boolean any = false;
    for (Job j : queue) any |= !j.failed;
    if (any) c.startService(new Intent(c, Saver.class));
    changed();
  }

  static void cancel(final Context c, final String node) {
    final Job gone;
    synchronized (Saver.class) {
      gone = jobs.remove(node);
      lined();
    }
    if (gone != null) gone.file.drop();
    Shelves.of(c).disk.execute(
        () -> {
          prefs(c).edit().remove("ask-" + node).commit();
          if (gone == null) return;
          SystemClock.sleep(400); // The one writing it stops first.
          if (!gone.path.isEmpty()) new File(gone.path + ".part").delete();
        });
    changed();
  }

  static void remove(final Context c, final String node) {
    open(c);
    final Copy k = copies.remove(node);
    Shelves.of(c).disk.execute(
        () -> {
          prefs(c).edit().remove("ok-" + node).commit();
          if (k == null) return;
          k.file.delete();
          File up = k.file.getParentFile();
          if (up != null && !up.getName().equals("HQs")) up.delete(); // Only if nothing else is in it.
        });
    changed();
  }

  private static String text(Context c, Job j) throws Exception {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    DataOutputStream out = new DataOutputStream(bytes);
    out.writeUTF(j.file.share == null ? "" : j.file.share);
    out.writeUTF(j.file.node);
    out.writeUTF(j.file.name);
    out.writeUTF(j.file.dir);
    out.writeLong(j.file.size());
    out.writeByte(j.file.secret.length);
    out.write(j.file.secret);
    return new JSONObject()
        .put("b", Vault.lockText(c, bytes.toByteArray()))
        .put("p", j.path)
        .put("o", j.order)
        .put("a", j.auto)
        .put("w", j.why)
        .toString();
  }

  /** All of them at once: each time that something is written, Android writes the whole file again. Not on the main thread. */
  private static void write(Context c, List<Job> all) {
    SharedPreferences.Editor e = prefs(c).edit();
    try {
      for (Job j : all) if (wanted(j)) e.putString("ask-" + j.file.node, text(c, j));
    } catch (Exception withoutVault) {
      // They are saved all the same, as long as the app stays open.
    }
    e.commit();
  }

  private static long told;

  private static void changed() {
    final Runnable r = onChange;
    if (r != null) new Handler(Looper.getMainLooper()).post(r);
  }

  // ---- Working ---------------------------------------------------------------------

  private PowerManager.WakeLock awake;
  private WifiManager.WifiLock wifi;
  private NotificationManager notes;

  public IBinder onBind(Intent i) {
    return null;
  }

  public void onCreate() {
    super.onCreate();
    Health.watch(this);
    SecureNet.init(this);
    Shelves.of(this); // The files of his account open with what is kept there.
    notes = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
    awake = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:hqs");
    awake.setReferenceCounted(false);
    wifi =
        ((WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE))
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "duo:hqs");
    wifi.setReferenceCounted(false);
    if (Build.VERSION.SDK_INT >= 26) Channel.make(notes);
  }

  private static final class Channel {
    static void make(NotificationManager n) {
      n.createNotificationChannel(
          new NotificationChannel("hqs", T.s("Saving comics"), NotificationManager.IMPORTANCE_LOW));
    }

    static Notification.Builder on(Context c) {
      return new Notification.Builder(c, "hqs");
    }

    static void front(Service s, Notification n) {
      s.startForeground(7, n, 1); // Data being brought.
    }
  }

  public int onStartCommand(Intent i, int flags, int id) {
    if (Build.VERSION.SDK_INT >= 29) Channel.front(this, note());
    else startForeground(7, note());
    if (i == null && Health.calm()) { // Brought back by Android after closing by itself.
      stopSelf();
      return START_NOT_STICKY;
    }
    synchronized (Saver.class) {
      if (worker == null) {
        worker = new Thread(this::work, "saver");
        worker.start();
      }
    }
    return START_STICKY;
  }

  private Notification note() {
    Job j = current;
    int left = 0;
    for (Job x : queue) if (!x.failed) left++;
    Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? Channel.on(this) : new Notification.Builder(this);
    Intent open = new Intent().setClassName(this, "os.cloudpanels.studio.Studio");
    int flags = Build.VERSION.SDK_INT >= 23 ? 0x04000000 : 0;
    b.setSmallIcon(R.drawable.icon)
        .setOngoing(true)
        .setContentTitle(left > 1 ? T.s("Saving {0} comics on the tablet", left) : T.s("Saving a comic on the tablet"))
        .setContentText(j == null ? T.s("Preparing…") : j.why.isEmpty() ? j.percent() + "%" : j.why)
        .setProgress(100, j == null ? 0 : j.percent(), j == null)
        .setContentIntent(PendingIntent.getActivity(this, 0, open, flags));
    return b.build();
  }

  private void tell(boolean now) {
    long t = SystemClock.elapsedRealtime();
    if (!now && t - told < 1000) return;
    told = t;
    notes.notify(7, note());
    changed();
  }

  private static synchronized Job next() {
    current = null;
    for (Job j : jobs.values())
      if (!j.failed) {
        current = j;
        break;
      }
    if (current == null) worker = null;
    return current;
  }

  private void work() {
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
    open(this);
    int waits = 0;
    for (Job j; (j = next()) != null; ) {
      try {
        awake.acquire();
        wifi.acquire();
        j.why = "";
        j.file.ready();
        if (late(j)) {
          j.why = T.s("Waiting for the memory card…");
          tell(true);
          SystemClock.sleep(3000);
          continue;
        }
        if (!allowed()) throw new java.net.SocketException(WIFI);
        save(j);
        waits = 0;
      } catch (Throwable e) {
        boolean dropped = e instanceof InterruptedIOException && !(e instanceof SocketTimeoutException);
        if (!dropped && Trouble.passes(e)) {
          j.why = WIFI.equals(e.getMessage()) ? T.s("Waiting for Wi-Fi…") : T.s("Waiting for the internet…");
          tell(true);
          awake.release();
          wifi.release();
          SystemClock.sleep(Math.min(60000, 8000L << Math.min(3, waits++)));
        } else if (!dropped) {
          j.why = Trouble.of(e);
          j.failed = true;
          write(this, Collections.singletonList(j));
        }
      }
      tell(true);
    }
    awake.release();
    wifi.release();
    stopForeground(true);
    stopSelf();
    changed();
  }

  /** The card has the first half of this one, or is where they go, and it is not in place yet. */
  private boolean late(Job j) {
    String last = prefs(this).getString("lugar", ""), at = j.path.isEmpty() ? last : j.path;
    return !at.isEmpty() && !new File(at).exists() && Card.coming(new File(at));
  }

  private static final String WIFI = "wifi";
  private long looked;

  /** Whole comics only come over Wi-Fi, unless he says otherwise. */
  private boolean allowed() {
    return !onlyWifi(this) || Net.free(this);
  }

  static boolean onlyWifi(Context c) {
    return c.getSharedPreferences("independent", MODE_PRIVATE).getBoolean("wifi", true);
  }

  private static boolean wanted(Job j) {
    synchronized (Saver.class) {
      return jobs.get(j.file.node) == j;
    }
  }

  private void save(Job j) throws Exception {
    long size = j.file.size();
    File target = j.path.isEmpty() ? null : new File(j.path);
    File part = target == null ? null : new File(j.path + ".part");
    if (part == null || !part.isFile()) {
      Room room = room(this, size);
      if (room == null) throw new IOException("space");
      target = name(room.folder, j.file);
      part = new File(target.getPath() + ".part");
      j.path = target.getPath();
      prefs(this).edit().putString("lugar", room.folder.getPath()).commit();
      write(this, Collections.singletonList(j));
    } else if (part.getParentFile().getUsableSpace() < size - part.length() + 4L * ArchiveIndex.MB)
      throw new IOException("space");
    try (RandomAccessFile out = new RandomAccessFile(part, "rw")) {
      // After a power cut the last piece may be there only in name.
      long from = Math.max(0, Math.min(out.length(), size) - 2L * ArchiveIndex.MB);
      from -= from % 16;
      out.setLength(from);
      out.seek(from);
      j.done = from;
      tell(true);
      j.file.copy(
          from,
          (b, n) -> {
            if (!wanted(j)) throw new InterruptedIOException();
            long now = SystemClock.elapsedRealtime();
            if (now - looked > 3000) {
              looked = now;
              if (!allowed()) throw new java.net.SocketException(WIFI);
            }
            out.write(b, 0, n);
            j.done += n;
            tell(false);
            for (int i = 0; reading.get() > 0 && i < 40; i++) SystemClock.sleep(50);
            Calm.rest(this, () -> wanted(j));
          });
      ArchiveIndex.check(out.length() == size);
      out.getFD().sync();
    }
    if (!wanted(j)) {
      part.delete();
      return;
    }
    if (target.exists()) target.delete();
    if (!part.renameTo(target)) throw new IOException("format");
    Copy k = new Copy();
    k.node = j.file.node;
    k.name = j.file.name;
    k.dir = j.file.dir;
    k.file = target;
    k.size = size;
    k.time = System.currentTimeMillis();
    k.auto = j.auto;
    boolean still;
    synchronized (Saver.class) {
      if (still = jobs.get(k.node) == j) {
        copies.put(k.node, k);
        jobs.remove(k.node);
        lined();
      }
    }
    if (still) prefs(this).edit().putString("ok-" + k.node, text(k)).remove("ask-" + k.node).commit();
    else target.delete(); // Given up at the last moment.
  }

  /** A name the card accepts, in a folder named as in MEGA. */
  private static File name(File root, Cloud f) {
    String dir = f.dir.substring(f.dir.lastIndexOf(" / ") + (f.dir.contains(" / ") ? 3 : 0));
    File folder = new File(root, plain(dir, 60));
    folder.mkdirs();
    int dot = f.name.lastIndexOf('.');
    String base = plain(f.name.substring(0, Math.max(0, dot)), 120), ext = f.name.substring(Math.max(0, dot));
    File file = new File(folder, base + ext);
    for (int i = 2; file.exists(); i++) file = new File(folder, base + " (" + i + ")" + ext);
    return file;
  }

  private static String plain(String s, int most) {
    s = s.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").replaceAll("\\s+", " ").trim();
    if (s.length() > most) s = s.substring(0, most).trim();
    s = s.replaceAll("^\\.+|[. ]+$", "");
    return s.isEmpty() ? "HQ" : s;
  }
}
