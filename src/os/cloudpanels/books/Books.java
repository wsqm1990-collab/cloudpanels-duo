package os.cloudpanels.books;

import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import os.cloudpanels.cloude.Calm;
import os.cloudpanels.reader.Lender;

/** The shelf of books: which ones there are, on the tablet, on the card and in his MEGA, and where he is in each one. */
final class Books {
  private static Books instance;

  static synchronized Books of(Context c) {
    if (instance == null) instance = new Books(c.getApplicationContext());
    return instance;
  }

  final Context app;
  private final File home, list;
  final File covers;
  /** Whatever touches the disk, one thing after the other. */
  final ExecutorService disk = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  // Only on the main thread, from here on.
  private final Map<String, Book> all = new LinkedHashMap<>();
  private boolean ready;
  /** Told on the main thread when something changed. */
  Runnable onChange;

  private Books(Context c) {
    app = c;
    home = new File(c.getFilesDir(), "livros");
    covers = new File(home, "capas");
    covers.mkdirs();
    list = new File(home, "livros.json");
    disk.execute(this::load);
  }

  SharedPreferences pref() {
    return app.getSharedPreferences("livros", Context.MODE_PRIVATE);
  }

  boolean ready() {
    return ready;
  }

  Book get(String id) {
    return id == null ? null : all.get(id);
  }

  /** The ones that show: with a file on the tablet, or in MEGA. */
  List<Book> shown() {
    List<Book> l = new ArrayList<>();
    for (Book b : all.values()) if (!b.hidden && (b.here() || b.loan != null)) l.add(b);
    return l;
  }

  /** The one that he was reading the last time. Null: none. */
  Book latest() {
    Book best = null;
    for (Book b : all.values()) if (b.read > 0 && !b.ended && !b.hidden && (b.here() || b.loan != null) && (best == null || b.read > best.read)) best = b;
    return best;
  }

  // ---- On the disk ----------------------------------------------------------------------------------------------------------

  static byte[] read(File f) {
    try (RandomAccessFile in = new RandomAccessFile(f, "r")) {
      byte[] b = new byte[(int) in.length()];
      in.readFully(b);
      return b;
    } catch (IOException e) {
      return null;
    }
  }

  static boolean write(File f, byte[] b) {
    File tmp = new File(f.getPath() + ".novo");
    try {
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        out.write(b);
        out.getFD().sync();
      }
      if (tmp.renameTo(f)) return true;
    } catch (IOException e) {
      android.util.Log.w("duo", "livros", e);
    }
    tmp.delete();
    return false;
  }

  private void load() {
    final List<Book> had = new ArrayList<>();
    byte[] b = read(list);
    if (b != null)
      try {
        JSONArray a = new JSONObject(new String(b, "UTF-8")).getJSONArray("livros");
        for (int i = 0; i < a.length(); i++) had.add(Book.from(a.getJSONObject(i)));
      } catch (Exception e) {
        // Better another list than losing where he was: this one stays aside.
        list.renameTo(new File(home, "livros-estragado.json"));
      }
    for (Book x : had) if (x.path != null && !new File(x.path).isFile()) x.path = null;
    main.post(() -> {
      for (Book x : had) all.put(x.id, x);
      ready = true;
      changed();
    });
    final List<Lender.Loan> loans = Lender.kept(app);
    main.post(() -> {
      loans(loans);
      changed();
    });
  }

  private boolean saving;

  /** Soon: many changes together are written once. */
  void save() {
    if (saving) return;
    saving = true;
    main.postDelayed(this::keep, 700);
  }

  /** Now: he is leaving. */
  void keep() {
    if (!ready) return;
    Latest.is(app, latest());
    saving = false;
    JSONArray a = new JSONArray();
    try {
      for (Book b : all.values()) if (b.here() || b.loan != null || b.read > 0 || b.loved || b.hidden) a.put(b.json());
      final byte[] text = new JSONObject().put("livros", a).toString().getBytes("UTF-8");
      disk.execute(() -> write(list, text));
    } catch (JSONException | UnsupportedEncodingException e) {
      android.util.Log.w("duo", "livros", e);
    }
  }

  void changed() {
    if (onChange != null) onChange.run();
  }

  // ---- What each book has besides: its marks ----------------------------------------------------------------------------------

  File notes(Book b) {
    return new File(home, b.id + ".json");
  }

  // ---- From MEGA -----------------------------------------------------------------------------------------------------------------

  /** These are the ones in MEGA now. How many of them are new here. */
  private int loans(List<Lender.Loan> now) {
    Map<String, Book> twins = new HashMap<>();
    for (Book b : all.values()) if (b.here()) twins.put(Book.twin(b.file, b.size), b);
    for (Book b : all.values()) b.loan = null;
    Set<String> chosen = pref().getStringSet("escolhidos", new HashSet<String>());
    final List<Lender.Loan> found = Kind.only(now, new Kind.Seen<Lender.Loan>() {
      public String name(Lender.Loan l) {
        return l.name;
      }

      public String place(Lender.Loan l) {
        return l.place;
      }
    });
    Set<Lender.Loan> is = new LinkedHashSet<>(found);
    others.clear();
    shut.clear();
    for (Lender.Loan l : now) {
      int k = Kind.of(l.name);
      if (k == Kind.SHUT) shut.add(l.name);
      else if (chosen.contains(l.id)) is.add(l);
      else if (!is.contains(l)) others.add(l);
    }
    int fresh = 0;
    Set<String> once = new HashSet<>();
    for (Lender.Loan l : is) {
      if (Kind.of(l.name) == Kind.SHUT) continue;
      String twin = Book.twin(l.name, l.size);
      Book b = all.get("m" + l.id), same = twins.get(twin);
      if (b == null && same != null) {
        same.loan = l; // The same file is on the tablet already: it is the same book.
        once.add(twin);
        continue;
      }
      if (!once.add(twin) && (b == null || b.read == 0)) continue; // Twice in MEGA, in two folders.
      if (b == null) {
        b = Book.of(l);
        b.added = System.currentTimeMillis();
        all.put(b.id, b);
        fresh++;
      } else {
        b.loan = l;
        b.place = l.place;
        if (!b.file.equals(l.name)) b.named(l.name, l.place, l.size);
      }
      if (same != null && same != b && b.path == null) {
        // It was only on the tablet until now: what he read there goes along.
        b.path = same.path;
        if (same.read > b.read) {
          b.part = same.part;
          b.at = same.at;
          b.done = same.done;
          b.read = same.read;
          b.ended = same.ended;
        }
        b.loved |= same.loved;
        same.path = null;
      }
    }
    return fresh;
  }

  /** What could be a book, in folders that do not say it; and the names of the ones that do not open here. */
  final List<Lender.Loan> others = new ArrayList<>();
  final Set<String> shut = new TreeSet<>();

  /** He says that these are books. */
  void choose(List<Lender.Loan> l) {
    Set<String> now = new HashSet<>(pref().getStringSet("escolhidos", new HashSet<String>()));
    for (Lender.Loan x : l) {
      now.add(x.id);
      Book b = all.get("m" + x.id);
      if (b == null) {
        b = Book.of(x);
        b.added = System.currentTimeMillis();
        all.put(b.id, b);
      }
      b.loan = x;
      b.hidden = false;
      b.chosen = true;
    }
    pref().edit().putStringSet("escolhidos", now).apply();
    others.removeAll(l);
    save();
    changed();
  }

  interface Said {
    /** fresh: how many are new. Below zero: it did not work, and bad says why. */
    void said(int fresh, Throwable bad);
  }

  /** It is asking MEGA now. */
  private boolean asking;
  private final List<Said> waiting = new ArrayList<>();

  boolean asking() {
    return asking;
  }

  /** Asks MEGA which ones there are now. */
  void refresh(Said then) {
    if (then != null) waiting.add(then);
    if (asking) return;
    asking = true;
    new Thread("livros do MEGA") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        List<Lender.Loan> l = null;
        Throwable bad = null;
        try {
          l = Lender.all(app);
        } catch (Throwable e) {
          bad = e;
        }
        final List<Lender.Loan> got = l;
        final Throwable why = bad;
        main.post(() -> {
          asking = false;
          int n = -1;
          if (got != null) {
            n = loans(got);
            pref().edit().putLong("visto", System.currentTimeMillis()).apply();
            save();
          }
          List<Said> all = new ArrayList<>(waiting);
          waiting.clear();
          for (Said s : all) s.said(n, why);
          changed();
        });
      }
    }.start();
    changed();
  }

  /** The list of a link that he gave: all of it is books, for he says so. */
  int linked(List<Lender.Loan> l) {
    int before = shown().size();
    List<Lender.Loan> good = new ArrayList<>();
    for (Lender.Loan x : l) if (Kind.of(x.name) != Kind.SHUT) good.add(x);
    choose(good);
    return shown().size() - before;
  }

  // ---- On the tablet and on the card ---------------------------------------------------------------------------------------------

  /** Where to look: the memory of the tablet, the card, and whatever else is plugged in. */
  static List<File> roots() {
    Set<String> l = new LinkedHashSet<>();
    l.add(Environment.getExternalStorageDirectory().getAbsolutePath());
    for (String p : new String[] {"/storage/extSdCard", "/mnt/extSdCard", "/storage/sdcard1", "/mnt/sdcard/external_sd", "/storage/usbcard1", "/storage/UsbDriveA"}) {
      File f = new File(p);
      if (f.isDirectory() && f.canRead()) l.add(p);
    }
    File[] mount = new File("/storage").listFiles();
    if (mount != null) for (File f : mount) if (f.isDirectory() && f.canRead() && f.getName().matches("[a-fA-F0-9]{4}-[a-fA-F0-9]{4}")) l.add(f.getPath());
    List<File> out = new ArrayList<>();
    Set<String> real = new HashSet<>();
    for (String p : l)
      try {
        if (real.add(new File(p).getCanonicalPath())) out.add(new File(p));
      } catch (IOException e) {
        out.add(new File(p));
      }
    return out;
  }

  private static void walk(File dir, int depth, List<File> into, int[] seen) {
    if (depth > 9 || seen[0] > 60000) return;
    File[] l = dir.listFiles();
    if (l == null) return;
    for (File f : l) {
      seen[0]++;
      String n = f.getName();
      if (n.startsWith(".")) continue;
      if (Kind.of(n) != Kind.NO && f.isFile()) {
        if (f.length() > 500) into.add(f);
      } else if (Kind.ending(n).isEmpty() || f.isDirectory()) {
        // The folders of the other apps, and the photos, are none of our business.
        if (f.isDirectory() && !(depth == 0 && n.matches("Android|DCIM|LOST\\.DIR"))) walk(f, depth + 1, into, seen);
      }
    }
  }

  private boolean looking;
  /** Files that could be books, in folders that do not say it. */
  final List<File> loose = new ArrayList<>();

  /** Goes through the tablet and the card. then: how many are new. */
  void look(Said then) {
    if (looking) return;
    looking = true;
    new Thread("procura livros") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        final List<File> found = new ArrayList<>();
        int[] seen = {0};
        for (File r : roots()) walk(r, 0, found, seen);
        final List<File> books = Kind.only(found, new Kind.Seen<File>() {
          public String name(File f) {
            return f.getName();
          }

          public String place(File f) {
            return String.valueOf(f.getParent());
          }
        });
        // The ones that came from MEGA, in the folder of the app.
        final List<File> own = new ArrayList<>();
        for (File d : app.getExternalFilesDirs("Livros")) {
          File[] l = d == null ? null : d.listFiles();
          if (l != null) for (File f : l) if (f.isFile() && Kind.of(f.getName()) != Kind.NO) own.add(f);
        }
        main.post(() -> {
          looking = false;
          int n = files(found, books, own);
          save();
          if (then != null) then.said(n, null);
          changed();
        });
      }
    }.start();
  }

  private int files(List<File> found, List<File> books, List<File> own) {
    Map<String, Book> twins = new HashMap<>();
    Set<String> there = new HashSet<>();
    for (Book b : all.values()) twins.put(Book.twin(b.file, b.size), b);
    int fresh = 0;
    Set<String> chosen = pref().getStringSet("escolhidos", new HashSet<String>());
    loose.clear();
    List<File> l = new ArrayList<>(books);
    for (File f : found)
      if (!books.contains(f)) {
        if (chosen.contains(f.getPath())) l.add(f);
        else if (Kind.of(f.getName()) != Kind.SHUT) loose.add(f);
      }
    for (File f : l) {
      if (Kind.of(f.getName()) == Kind.SHUT) {
        shut.add(f.getName());
        continue;
      }
      there.add(f.getPath());
      Book b = twins.get(Book.twin(f.getName(), f.length()));
      if (b == null) {
        b = Book.of(f);
        b.added = f.lastModified() > 0 ? Math.min(System.currentTimeMillis(), f.lastModified()) : System.currentTimeMillis();
        all.put(b.id, b);
        twins.put(Book.twin(b.file, b.size), b);
        fresh++;
      } else if (b.path == null) {
        b.path = f.getPath();
        b.ours = false;
      }
    }
    for (File f : own) there.add(f.getPath());
    // What was there, and is not any more; with the card out, it comes back with it.
    for (Book b : all.values()) if (b.path != null && !there.contains(b.path) && !new File(b.path).isFile()) b.path = null;
    return fresh;
  }

  /** One file, that he chose or that another app gave. */
  Book add(File f) {
    Set<String> now = new HashSet<>(pref().getStringSet("escolhidos", new HashSet<String>()));
    now.add(f.getPath());
    pref().edit().putStringSet("escolhidos", now).apply();
    loose.remove(f);
    for (Book b : all.values())
      if (b.size == f.length() && b.file.equalsIgnoreCase(f.getName())) {
        if (b.path == null) {
          b.path = f.getPath();
          b.ours = false;
        }
        b.hidden = false;
        save();
        return b;
      }
    Book b = Book.of(f);
    b.added = System.currentTimeMillis();
    b.chosen = true;
    all.put(b.id, b);
    save();
    return b;
  }

  // ---- Off the tablet, off the shelf ---------------------------------------------------------------------------------------------

  /** The copy that the app brought leaves; the book stays, in MEGA. */
  void drop(Book b) {
    if (!b.ours || b.path == null) return;
    final File f = new File(b.path);
    b.path = null;
    b.ours = false;
    disk.execute(f::delete);
    save();
    changed();
  }

  /** How much the books that the app brought take. */
  long much() {
    long n = 0;
    for (Book b : all.values()) if (b.ours && b.path != null) n += b.size;
    return n;
  }

  /** Off the shelf. The file stays where it is, unless the app brought it. */
  void hide(Book b) {
    b.hidden = true;
    if (b.ours) drop(b);
    save();
    changed();
  }

  int hidden() {
    int n = 0;
    for (Book b : all.values()) if (b.hidden && (b.here() || b.loan != null)) n++;
    return n;
  }

  void back() {
    for (Book b : all.values()) b.hidden = false;
    save();
    changed();
  }

  // ---- Bringing one from MEGA -------------------------------------------------------------------------------------------------------

  /** The card, when there is one with room. Null: there is no room anywhere. */
  File place(long need) {
    File[] l = app.getExternalFilesDirs("Livros");
    for (int i = l.length - 1; i >= 0; i--)
      if (l[i] != null && (l[i].isDirectory() || l[i].mkdirs()) && l[i].getUsableSpace() - (i > 0 ? 20L : 120L << 20) > need) return l[i];
    return null;
  }

  /** The ones on their way: how much of each is here, in a hundred. */
  private final Map<String, Integer> coming = new LinkedHashMap<>();
  private final Set<String> stopped = Collections.synchronizedSet(new HashSet<String>());
  private final ExecutorService road = Executors.newSingleThreadExecutor();

  /** Below zero: it is not on its way. */
  int percent(Book b) {
    Integer n = coming.get(b.id);
    return n == null ? -1 : n;
  }

  boolean bringing() {
    return !coming.isEmpty();
  }

  void stop(Book b) {
    stopped.add(b.id);
    coming.remove(b.id);
    changed();
  }

  /** Brings it whole to the tablet. then: 0 when it is here; otherwise why not. */
  void bring(final Book b, final Said then) {
    if (coming.containsKey(b.id) || b.loan == null) return;
    stopped.remove(b.id);
    coming.put(b.id, 0);
    final Lender.Loan l = b.loan;
    changed();
    road.execute(() -> {
      Throwable bad = null;
      File to = null;
      PowerManager.WakeLock awake = ((PowerManager) app.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "duo:livros");
      android.net.wifi.WifiManager.WifiLock wifi = ((android.net.wifi.WifiManager) app.getSystemService(Context.WIFI_SERVICE)).createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL, "duo:livros");
      awake.acquire();
      wifi.acquire();
      try {
        if (stopped.contains(b.id)) throw new InterruptedIOException();
        File dir = place(l.size);
        if (dir == null) throw new IOException("room");
        String n = l.name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim();
        int dot = n.lastIndexOf('.');
        String end = dot > 0 ? n.substring(dot) : "", name = n.substring(0, dot > 0 ? Math.min(dot, 80) : Math.min(80, n.length()));
        to = new File(dir, name + " [" + l.id + "]" + end);
        if (to.length() != l.size) {
          final long[] told = {0};
          Lender.bring(l, to, done -> {
            long now = SystemClock.uptimeMillis();
            if (now - told[0] > 250) {
              told[0] = now;
              final int p = (int) Math.min(99, 100 * done / Math.max(1, l.size));
              main.post(() -> {
                if (!coming.containsKey(b.id)) return;
                coming.put(b.id, p);
                changed();
              });
            }
            return !stopped.contains(b.id) && Calm.rest(app, () -> !stopped.contains(b.id));
          });
        }
      } catch (Throwable e) {
        bad = e;
        if (!(e instanceof InterruptedIOException)) android.util.Log.w("duo", "trazer livro", e);
      } finally {
        wifi.release();
        awake.release();
      }
      final Throwable why = bad;
      final File here = to;
      main.post(() -> {
        coming.remove(b.id);
        boolean gave = stopped.remove(b.id);
        if (why == null) {
          b.path = here.getPath();
          b.ours = true;
          save();
        }
        if (then != null && !gave) then.said(why == null ? 0 : -1, why);
        changed();
      });
    });
  }
}
