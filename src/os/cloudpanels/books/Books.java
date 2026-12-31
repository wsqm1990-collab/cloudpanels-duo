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
  private final File home, list, few;
  final File covers;
  /** Whatever touches the disk, one thing after the other. */
  final ExecutorService disk = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  // Only on the main thread, from here on.
  private final Map<String, Book> all = new LinkedHashMap<>();
  private static final Row.Name<Book> TITLE = Book::order, WRITER = Book::writer;
  private final Row<Book> titles = new Row<>(TITLE), writers = new Row<>(WRITER);
  private boolean ready;
  /** Told on the main thread when something changed. */
  Runnable onChange;

  private Books(Context c) {
    app = c;
    home = new File(c.getFilesDir(), "livros");
    covers = new File(home, "capas");
    covers.mkdirs();
    list = new File(home, "livros.json");
    few = new File(home, "mudados.json");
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

  private void put(Book b) {
    all.put(b.id, b);
    titles.comes(b);
    writers.comes(b);
  }

  /** The ones that show: with a file on the tablet, or in MEGA. */
  List<Book> shown() {
    return shown(all.values());
  }

  /** The same, in the order of the titles, or of who wrote them. */
  List<Book> inOrder(boolean writer) {
    return shown((writer ? writers : titles).all());
  }

  private static List<Book> shown(Collection<Book> of) {
    List<Book> l = new ArrayList<>(of.size());
    for (Book b : of) if (!b.hidden && (b.here() || b.loan != null)) l.add(b);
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

  /** How long something with all of the books took: with thousands of them, it is good to know. */
  static void took(String what, int books, long since) {
    long ms = (System.nanoTime() - since) / 1000000;
    if (ms > 60) android.util.Log.i("duo", "estante: " + what + ", " + books + " livros, " + ms + " ms");
  }

  private void load() {
    long since = System.nanoTime();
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
    // What changed after all of them were written.
    byte[] last = read(few);
    final List<Book> after = new ArrayList<>();
    if (last != null)
      try {
        Map<String, Integer> at = new HashMap<>();
        for (int i = 0; i < had.size(); i++) at.put(had.get(i).id, i);
        JSONArray a = new JSONObject(new String(last, "UTF-8")).getJSONArray("livros");
        for (int i = 0; i < a.length(); i++) {
          Book x = Book.from(a.getJSONObject(i));
          Integer n = at.get(x.id);
          if (n != null && had.get(n).read > x.read) continue;
          if (n == null) had.add(x);
          else had.set(n, x);
          after.add(x);
        }
      } catch (Exception e) {
        few.delete();
      }
    final Set<String> ids = new HashSet<>();
    for (Book x : had) {
      if (x.path != null && !new File(x.path).isFile()) x.path = null;
      ids.add(x.prepare().id);
    }
    final List<Row.Spot<Book>> t = Row.sort(had, TITLE), w = Row.sort(had, WRITER);
    final Set<String> said = new HashSet<>(picks().getStringSet("quais", new HashSet<String>())), old = pref().getStringSet("escolhidos", new HashSet<String>());
    if (!old.isEmpty()) {
      // They were among the settings until 0.24.
      said.addAll(old);
      if (picks().edit().putStringSet("quais", new HashSet<>(said)).commit()) pref().edit().remove("escolhidos").apply();
    }
    took("lida", had.size(), since);
    main.post(() -> {
      for (Book x : had) all.put(x.id, x);
      for (Book x : after) aside.put(x.id, x);
      titles.come(t);
      writers.come(w);
      picked.addAll(said);
      ready = true;
      changed();
    });
    final Found loans = sift(Lender.kept(app), said, ids);
    main.post(() -> {
      loans(loans);
      changed();
    });
  }

  /** With more than this, to write all of them takes seconds in this tablet. */
  private static final int MANY = 400, ASIDE = 60;
  /** The ones that changed since all of them were written. With many books only these are written, in a small file. */
  private final Map<String, Book> aside = new LinkedHashMap<>();
  /** There is something to write; whole: in the large list. */
  private boolean some, whole;
  /** Until what there is in MEGA is known, a book of there seems to be nowhere. */
  private boolean told;
  private long when;
  private final Runnable keep = this::keep;

  private void soon(int ms) {
    long t = SystemClock.uptimeMillis() + ms;
    if (some && when <= t) return;
    some = true;
    when = t;
    main.removeCallbacks(keep);
    main.postAtTime(keep, t);
  }

  /** Many of them changed. Soon: many changes together are written once. */
  void save() {
    whole = true;
    soon(700);
  }

  /** Only this one changed. */
  void save(Book b) {
    aside.put(b.id, b);
    soon(700);
  }

  /** He listens to this one, and is a little further: it is no hurry, for it is so all the time. */
  void heard(Book b) {
    aside.put(b.id, b);
    soon(12000);
  }

  /** Now: he is leaving. */
  void keep() {
    main.removeCallbacks(keep);
    if (!ready) {
      if (some) main.postDelayed(keep, 700);
      return;
    }
    if (!some) return;
    some = false;
    Latest.is(app, latest());
    if (whole || all.size() <= MANY || aside.size() > ASIDE) {
      whole = false;
      aside.clear();
      final List<Book> l = new ArrayList<>(all.size());
      for (Book b : titles.all()) if (!told || b.here() || b.loan != null || b.read > 0 || b.loved || b.hidden) l.add(b);
      disk.execute(() -> write(list, l));
    } else {
      final List<Book> l = new ArrayList<>(aside.values());
      disk.execute(() -> write(few, l));
    }
  }

  /** One at a time, away from the screen. What changes in a book while it is written is written again: every change asks for another time. */
  private void write(File to, List<Book> l) {
    long since = System.nanoTime();
    File tmp = new File(to.getPath() + ".novo");
    try {
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        Writer w = new BufferedWriter(new OutputStreamWriter(out, "UTF-8"), 1 << 15);
        w.write("{\"livros\":[");
        for (int i = 0; i < l.size(); i++) {
          if (i > 0) w.write(',');
          w.write(l.get(i).json().toString());
        }
        w.write("]}");
        w.flush();
        out.getFD().sync();
      }
      if (tmp.renameTo(to)) {
        if (to == list) few.delete();
        took("guardada", l.size(), since);
        return;
      }
    } catch (Exception e) {
      android.util.Log.w("duo", "livros", e);
    }
    tmp.delete();
    if (to == list) main.post(() -> whole = true); // Another time.
  }

  void changed() {
    if (onChange != null) onChange.run();
  }

  // ---- What each book has besides: its marks ----------------------------------------------------------------------------------

  File notes(Book b) {
    return new File(home, b.id + ".json");
  }

  // ---- From MEGA -----------------------------------------------------------------------------------------------------------------

  /** What there is in MEGA, already told apart: with thousands of files, it is not work for the thread of the screen. */
  private static final class Found {
    final List<Lender.Loan> books = new ArrayList<>(), others = new ArrayList<>();
    final List<String> twins = new ArrayList<>();
    final Set<String> shut = new TreeSet<>();
    /** The ones that the shelf did not have, also in order. */
    final Map<String, Book> made = new HashMap<>();
    List<Row.Spot<Book>> titles, writers;
  }

  /** What he said that is of books: files, by what MEGA calls them or by where they are on the tablet; and folders, with all there is in them. */
  private final Set<String> picked = new HashSet<>();

  /** Apart from the settings: it may be long, and those are written at every page. */
  private SharedPreferences picks() {
    return app.getSharedPreferences("livros-escolhidos", Context.MODE_PRIVATE);
  }

  private void pick(Collection<String> l) {
    if (picked.addAll(l)) picks().edit().putStringSet("quais", new HashSet<>(picked)).apply();
  }

  private static String folder(String place) {
    return "d:" + place;
  }

  /** had: the ones of the shelf. */
  private static Found sift(List<Lender.Loan> now, Set<String> chosen, Set<String> had) {
    Found f = new Found();
    Set<Lender.Loan> is = new LinkedHashSet<>(Kind.only(now, new Kind.Seen<Lender.Loan>() {
      public String name(Lender.Loan l) {
        return l.name;
      }

      public String place(Lender.Loan l) {
        return l.place;
      }
    }));
    for (Lender.Loan l : now) {
      int k = Kind.of(l.name);
      if (k == Kind.SHUT) f.shut.add(l.name);
      else if (chosen.contains(l.id) || chosen.contains(folder(l.place))) is.add(l);
      else if (!is.contains(l)) f.others.add(l);
    }
    for (Lender.Loan l : is) {
      if (Kind.of(l.name) == Kind.SHUT) continue;
      f.books.add(l);
      f.twins.add(Book.twin(l.name, l.size));
      if (!had.contains("m" + l.id)) f.made.put(l.id, Book.of(l).prepare());
    }
    f.titles = Row.sort(f.made.values(), TITLE);
    f.writers = Row.sort(f.made.values(), WRITER);
    return f;
  }

  /** These are the ones in MEGA now. How many of them are new here. */
  private int loans(Found now) {
    long since = System.nanoTime();
    told = true;
    Map<String, Book> twins = new HashMap<>();
    for (Book b : all.values()) if (b.here()) twins.put(b.twin(), b);
    for (Book b : all.values()) b.loan = null;
    others.clear();
    others.addAll(now.others);
    shut.clear();
    shut.addAll(now.shut);
    int fresh = 0;
    boolean other = false;
    long time = System.currentTimeMillis();
    Set<String> once = new HashSet<>();
    for (int i = 0; i < now.books.size(); i++) {
      Lender.Loan l = now.books.get(i);
      String twin = now.twins.get(i);
      Book b = all.get("m" + l.id), same = twins.get(twin);
      if (b == null && same != null) {
        same.loan = l; // The same file is on the tablet already: it is the same book.
        once.add(twin);
        continue;
      }
      if (!once.add(twin) && (b == null || b.read == 0)) continue; // Twice in MEGA, in two folders.
      if (b == null) {
        b = now.made.get(l.id);
        if (b == null) put(b = Book.of(l));
        else all.put(b.id, b);
        b.added = time;
        fresh++;
      } else {
        b.loan = l;
        if (!b.file.equals(l.name) || !b.place.equals(l.place) || b.size != l.size) {
          b.named(l.name, l.place, l.size);
          other = true;
        }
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
        other = true;
      }
    }
    titles.come(stay(now.titles));
    writers.come(stay(now.writers));
    if (fresh > 0 || other) save();
    took("do MEGA", now.books.size(), since);
    return fresh;
  }

  /** Without the ones that did not come to the shelf: they are twice in MEGA, or on the tablet already. */
  private List<Row.Spot<Book>> stay(List<Row.Spot<Book>> l) {
    List<Row.Spot<Book>> out = new ArrayList<>(l.size());
    for (Row.Spot<Book> x : l) if (all.get(x.x.id) == x.x) out.add(x);
    return out;
  }

  /** What could be a book, in folders that do not say it; and the names of the ones that do not open here. */
  final List<Lender.Loan> others = new ArrayList<>();
  final Set<String> shut = new TreeSet<>();

  /** He says that these are books; and all that there is in these folders, also what comes later. */
  void choose(Collection<Lender.Loan> l, Collection<File> near, Collection<String> folders) {
    Set<String> now = new HashSet<>();
    for (String s : folders) now.add(folder(s));
    for (Lender.Loan x : l) {
      now.add(x.id);
      Book b = all.get("m" + x.id);
      if (b == null) {
        b = Book.of(x);
        b.added = System.currentTimeMillis();
        put(b);
      }
      b.loan = x;
      b.hidden = false;
      b.chosen = true;
    }
    Map<String, Book> twins = new HashMap<>();
    if (!near.isEmpty()) for (Book b : all.values()) twins.put(b.twin(), b);
    for (File f : near) {
      now.add(f.getPath());
      Book b = twins.get(Book.twin(f.getName(), f.length()));
      if (b == null) {
        b = Book.of(f);
        b.added = System.currentTimeMillis();
        put(b);
      } else if (b.path == null) {
        b.path = f.getPath();
        b.ours = false;
      }
      b.hidden = false;
      b.chosen = true;
    }
    pick(now);
    others.removeAll(new HashSet<>(l));
    loose.removeAll(new HashSet<>(near));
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
    final Set<String> ids = new HashSet<>(all.keySet()), chosen = new HashSet<>(picked);
    new Thread("livros do MEGA") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        Found l = null;
        Throwable bad = null;
        try {
          l = sift(Lender.all(app), chosen, ids);
        } catch (Throwable e) {
          bad = e;
        }
        final Found got = l;
        final Throwable why = bad;
        main.post(() -> {
          asking = false;
          int n = -1;
          if (got != null) {
            n = loans(got);
            pref().edit().putLong("visto", System.currentTimeMillis()).apply();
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
    choose(good, Collections.<File>emptyList(), Collections.<String>emptyList());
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
          if (then != null) then.said(n, null);
          changed();
        });
      }
    }.start();
  }

  private int files(List<File> found, List<File> books, List<File> own) {
    Map<String, Book> twins = new HashMap<>();
    Set<String> there = new HashSet<>();
    for (Book b : all.values()) twins.put(b.twin(), b);
    int fresh = 0;
    boolean other = false;
    loose.clear();
    List<File> l = new ArrayList<>(books);
    Set<File> is = new HashSet<>(books);
    for (File f : found)
      if (!is.contains(f)) {
        if (picked.contains(f.getPath()) || picked.contains(folder(String.valueOf(f.getParent())))) l.add(f);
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
        put(b);
        twins.put(b.twin(), b);
        fresh++;
      } else if (b.path == null) {
        b.path = f.getPath();
        b.ours = false;
        other = true;
      }
    }
    for (File f : own) there.add(f.getPath());
    // What was there, and is not any more; with the card out, it comes back with it.
    for (Book b : all.values())
      if (b.path != null && !there.contains(b.path) && !new File(b.path).isFile()) {
        b.path = null;
        other = true;
      }
    if (fresh > 0 || other) save();
    return fresh;
  }

  /** One file, that he chose or that another app gave. */
  Book add(File f) {
    pick(Collections.singleton(f.getPath()));
    loose.remove(f);
    for (Book b : all.values())
      if (b.size == f.length() && b.file.equalsIgnoreCase(f.getName())) {
        if (b.path == null) {
          b.path = f.getPath();
          b.ours = false;
        }
        b.hidden = false;
        save(b);
        return b;
      }
    Book b = Book.of(f);
    b.added = System.currentTimeMillis();
    b.chosen = true;
    put(b);
    save(b);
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
    save(b);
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
    save(b);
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
          save(b);
        }
        if (then != null && !gave) then.said(why == null ? 0 : -1, why);
        changed();
      });
    });
  }
}
