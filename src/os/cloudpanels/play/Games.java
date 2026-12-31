package os.cloudpanels.play;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/** Every game of the shelf, and what is known of each. Only of the main part of the app: the one where the game runs has none. */
public final class Games {
  /** The ones that came with the app, whose authors let them go free. The licence of each is in assets/licencas. */
  static final String[][] FREE = {
    {"horizontal-shooter.sfc", "Horizontal Shooter", "Marcus Rowe", "MIT, CC0"},
    {"miniplanets.md", "Miniplanets", "Javier Degirolmo", "zlib"},
    {"dragons-castle.md", "Dragon's Castle", "Javier Degirolmo", "zlib"},
    {"old-towers.md", "Old Towers", "Denis Grachev, Oleg Nikitin", "CC BY-NC-SA 4.0"},
    {"the-hat-chooses-the-wizard.gba", "The Hat Chooses the Wizard", "Corwin, Gwilym, Otto Halmén", "MPL 2.0, CC BY 3.0"},
  };

  /** Grows when one of the pictures that come with the app is changed. */
  private static final int LABELS = 1;

  private static Games one;
  final Context app;
  /** The disk: one thing at a time, away from the main thread. */
  final ExecutorService disk = Executors.newSingleThreadExecutor(r -> new Thread(r, "estante"));
  final Handler main = new Handler(Looper.getMainLooper());
  /** Never changed after: a new one takes its place. */
  private volatile List<Game> all = Collections.emptyList();
  /** What the shelf had of the consoles that are not here any more: it stays written, and so does everything that was saved of them. */
  private final List<JSONObject> old = new ArrayList<>();
  private volatile boolean ready;
  /** Told on the main thread when there is something new. */
  volatile Runnable onChange;

  private Games(Context c) {
    app = c.getApplicationContext();
    Box.room = app.getCacheDir();
    disk.execute(this::load);
  }

  public static synchronized Games of(Context c) {
    if (one == null) one = new Games(c);
    return one;
  }

  private File file() {
    return new File(Game.root(app), "estante.json");
  }

  private void load() {
    Map<String, Game> found = new LinkedHashMap<>();
    byte[] b = read(file());
    if (b == null) b = read(new File(file().getPath() + ".antes"));
    synchronized (old) {
      old.clear();
    }
    if (b != null)
      try {
        JSONArray a = new JSONArray(new String(b, "UTF-8"));
        for (int i = 0; i < a.length(); i++) {
          Game g = Game.from(a.getJSONObject(i));
          if (g != null) found.put(g.id, g);
          else synchronized (old) {
            old.add(a.getJSONObject(i));
          }
        }
      } catch (Exception broken) {
        // What can be found again will be.
      }
    boolean more = false;
    for (String[] f : FREE) {
      long size = size(f[0]);
      if (size <= 0) continue;
      Game g = new Game(Machine.named(f[0]), f[0], null, size);
      if (found.containsKey(g.id) || gone(g.id)) continue;
      g.title = f[1];
      g.free = true;
      found.put(g.id, g);
      more = true;
    }
    android.content.SharedPreferences p = app.getSharedPreferences("jogos", 0);
    boolean fresh = p.getInt("rotulos", 0) < LABELS;
    for (String[] f : FREE) dress(f[0], fresh, found);
    if (fresh) p.edit().putInt("rotulos", LABELS).apply();
    all = sorted(found.values());
    look();
    ready = true;
    if (more) write();
    told();
  }

  /**
   * The ones that came with the app bring their picture too: the first time, it takes its place on the cartridge. fresh: some of
   * these pictures are new, and take the place of the old ones; not of what he chose.
   */
  private void dress(String asset, boolean fresh, Map<String, Game> found) {
    Game g = new Game(Machine.named(asset), asset, null, size(asset)), had = found.get(g.id);
    File f = g.cover(app);
    if (!f.isFile() || fresh && had != null && !had.chosen)
      try {
        copy(app, "jogos/capas/" + asset + ".png", f);
      } catch (IOException e) {
        android.util.Log.w("duo", "capa", e);
      }
  }

  /** One of the app's own files. */
  static void copy(Context c, String asset, File to) throws IOException {
    try (InputStream in = c.getAssets().open(asset)) {
      byte[] b = new byte[in.available()];
      new DataInputStream(in).readFully(b);
      Moment.bytes(to, b);
    }
  }

  private long size(String asset) {
    try (InputStream in = app.getAssets().open("jogos/" + asset)) {
      return in.available(); // For one of the app's own files, all of it.
    } catch (IOException e) {
      return 0;
    }
  }

  /** Whether each file is in its place: the card may be out. */
  private void look() {
    for (Game g : all) {
      g.gone = !g.free && !new File(g.path).isFile();
      if (g.played > 0) g.seconds = time(g.folder(app));
    }
  }

  /** For how long it was played, in seconds. It is the game that writes it, now and then: however it ends, it is there. */
  static int time(File folder) {
    byte[] b = read(new File(folder, "tempo.txt"));
    try {
      return b == null ? 0 : Integer.parseInt(new String(b, "US-ASCII").trim());
    } catch (UnsupportedEncodingException | NumberFormatException broken) {
      return 0;
    }
  }

  static void time(File folder, int seconds) throws IOException {
    Moment.bytes(new File(folder, "tempo.txt"), String.valueOf(seconds).getBytes("US-ASCII"));
  }

  static List<Game> sorted(Collection<Game> from) {
    List<Game> l = new ArrayList<>(from);
    Collections.sort(l, (a, b) -> {
      int c = os.cloudpanels.reader.ArchiveIndex.order(a.title, b.title);
      return c != 0 ? c : a.machine.compareTo(b.machine);
    });
    return l;
  }

  // ---- What there is --------------------------------------------------------------------------------------

  boolean ready() {
    return ready;
  }

  List<Game> all() {
    return all;
  }

  Game get(String id) {
    for (Game g : all) if (g.id.equals(id)) return g;
    return null;
  }

  /** The last one played. Null: none yet. */
  public static final class Last {
    public final String id, title, machine;
    final Machine of;
    /** The screen where it stopped, or its cover. Null: there is none. */
    public final File picture;

    Last(Game g, File picture) {
      id = g.id;
      title = g.title;
      of = g.machine;
      machine = of.title();
      this.picture = picture;
    }
  }

  Game latest() {
    Game l = null;
    for (Game g : all) if (g.played > 0 && !g.gone && (l == null || g.played > l.played)) l = g;
    return l;
  }

  public Last last() {
    Game l = latest();
    if (l == null) return null;
    File f = new File(l.folder(app), "auto.jpg");
    return new Last(l, f.isFile() ? f : l.cover(app).isFile() ? l.cover(app) : null);
  }

  /** For the first screen: called on the main thread when the shelf changes. */
  public void hear(Runnable r) {
    onChange = r;
  }

  // ---- What changes ----------------------------------------------------------------------------------------

  private void told() {
    main.post(() -> {
      if (onChange != null) onChange.run();
    });
  }

  /** New ones. How many were not here yet. */
  synchronized int add(Collection<Game> some) {
    Map<String, Game> m = new LinkedHashMap<>();
    for (Game g : all) m.put(g.id, g);
    int n = 0;
    for (Game g : some) {
      Game had = m.get(g.id);
      if (had == null) {
        g.added = System.currentTimeMillis();
        m.put(g.id, g);
        n++;
      } else if (had.gone || !had.free && !new File(had.path).isFile()) {
        had.path = g.path; // It only went to another folder.
        had.gone = false;
      }
    }
    all = sorted(m.values());
    save();
    return n;
  }

  synchronized void remove(Game g, boolean everything) {
    List<Game> l = new ArrayList<>(all);
    l.remove(g);
    all = l;
    if (g.free) app.getSharedPreferences("jogos", 0).edit().putBoolean("fora-" + g.id, true).apply();
    save();
    disk.execute(() -> {
      if (!everything) return;
      wipe(g.folder(app));
      g.cover(app).delete();
      Faces.of(app).forget(g);
    });
  }

  private boolean gone(String id) {
    return app.getSharedPreferences("jogos", 0).getBoolean("fora-" + id, false);
  }

  /** The free ones that were taken away come back. */
  void restore() {
    android.content.SharedPreferences p = app.getSharedPreferences("jogos", 0);
    android.content.SharedPreferences.Editor e = p.edit();
    for (String k : p.getAll().keySet()) if (k.startsWith("fora-")) e.remove(k);
    e.commit();
    disk.execute(this::load);
  }

  boolean missing() {
    for (String k : app.getSharedPreferences("jogos", 0).getAll().keySet()) if (k.startsWith("fora-")) return true;
    return false;
  }

  // ---- The consoles that left ---------------------------------------------------------------------------------

  /** The folders where the app had put, itself, the games of the consoles that it does not have any more. */
  private List<File> leftovers() {
    List<File> l = new ArrayList<>();
    for (File box : app.getExternalFilesDirs("Jogos"))
      if (box != null) for (String id : new String[] {"ps1", "nes", "sms", "gg", "gb", "gbc", "atari", "mame"}) if (new File(box, id).isDirectory()) l.add(new File(box, id));
    return l;
  }

  /** What they take, in bytes. Not on the main thread. */
  long left() {
    long n = 0;
    for (File f : leftovers()) n += size(f);
    return n;
  }

  private static long size(File f) {
    File[] in = f.listFiles();
    if (in == null) return f.length();
    long n = 0;
    for (File x : in) n += size(x);
    return n;
  }

  /** Only these files, and never what was saved of a game. */
  void clear() {
    List<File> l = leftovers();
    synchronized (old) {
      for (Iterator<JSONObject> i = old.iterator(); i.hasNext(); ) {
        String path = real(new File(i.next().optString("p")));
        for (File f : l)
          if (path.startsWith(real(f) + "/")) {
            i.remove();
            break;
          }
      }
    }
    for (File f : l) wipe(f);
    write();
  }

  /** The memory of the tablet has more than one name. */
  private static String real(File f) {
    try {
      return f.getCanonicalPath();
    } catch (IOException e) {
      return f.getPath();
    }
  }

  /** Something of one of them changed. */
  void save() {
    told();
    disk.execute(this::write);
  }

  void again() {
    disk.execute(() -> {
      look();
      told();
    });
  }

  private void write() {
    try {
      JSONArray a = new JSONArray();
      for (Game g : all) a.put(g.json());
      synchronized (old) {
        for (JSONObject o : old) a.put(o);
      }
      File f = file(), before = new File(f.getPath() + ".antes"), part = new File(f.getPath() + ".part");
      f.getParentFile().mkdirs();
      try (FileOutputStream out = new FileOutputStream(part)) {
        out.write(a.toString().getBytes("UTF-8"));
        out.getFD().sync();
      }
      if (f.isFile()) f.renameTo(before);
      part.renameTo(f);
    } catch (Exception full) {
      android.util.Log.w("duo", "estante", full);
    }
  }

  // ---- When one of them falls -------------------------------------------------------------------------------

  private static File fell(Context c) {
    return new File(Game.root(c), "queda.txt");
  }

  /** Whether an engine fell since then, and not only that Android closed the game. */
  static boolean fell(Context c, long since) {
    return fell(c).lastModified() >= since - 2000;
  }

  /** Whether games are coming from MEGA now. */
  public static boolean bringing() {
    return Carrier.on();
  }

  /** From the process of the game, before the engine begins: whatever happens next has where to be written. */
  static void watch(Context c, Machine m, String engine) {
    File f = fell(c);
    f.getParentFile().mkdirs();
    String version = "";
    try {
      android.content.pm.PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
      version = p.versionName + " (" + p.versionCode + ")";
    } catch (android.content.pm.PackageManager.NameNotFoundException never) {
      // Then without it.
    }
    String head = "CLOUDE OS " + version + "   ·   Android " + android.os.Build.VERSION.RELEASE + "   ·   " + android.os.Build.MODEL + "\n" + m.title() + "   ·   " + engine;
    Engine.fall(f.getPath(), head);
    Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
      android.util.Log.e("duo", "jogo", e);
      try {
        StringBuilder s = new StringBuilder(head).append('\n').append(e.getClass().getName());
        StackTraceElement[] at = e.getStackTrace();
        for (int i = 0; i < Math.min(9, at.length); i++) s.append('\n').append(at[i].getClassName().replace("os.cloudpanels.", "")).append('.').append(at[i].getMethodName()).append(':').append(at[i].getLineNumber());
        Moment.bytes(f, s.toString().getBytes("UTF-8"));
      } catch (Throwable nothing) {
        // It is closing anyway.
      }
      android.os.Process.killProcess(android.os.Process.myPid());
    });
  }

  /** Why the last one fell: no titles. Null: none did. */
  public static String fall(Context c) {
    byte[] b = read(fell(c));
    try {
      return b == null ? null : T.when(fell(c).lastModified(), false) + "\n" + new String(b, "UTF-8");
    } catch (UnsupportedEncodingException never) {
      return null;
    }
  }

  public static void forget(Context c) {
    fell(c).delete();
  }

  static byte[] read(File f) {
    if (!f.isFile() || f.length() == 0) return null;
    byte[] b = new byte[(int) f.length()];
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
      in.readFully(b);
      return b;
    } catch (IOException e) {
      return null;
    }
  }

  static void wipe(File f) {
    File[] in = f.listFiles();
    if (in != null) for (File x : in) wipe(x);
    f.delete();
  }
}
