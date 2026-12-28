package os.cloudpanels.reader;

import android.content.*;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.T;

/**
 * Keeps this tablet and the owner's other devices on the same page, through the same sync account the
 * CloudPanels app on the iPad uses. Nothing runs until he signs in here. Whether what is read here
 * also goes to the others is his choice; before the first time, the shared list is kept as it was.
 */
public final class Together {
  public interface Done {
    /** null: it worked. On the main thread. */
    void done(String trouble);
  }

  private static final long EVERY = 180000;
  private static Together instance;

  public static synchronized Together of(Context c) {
    if (instance == null) instance = new Together(c.getApplicationContext());
    return instance;
  }

  private final Context app;
  private final SharedPreferences prefs;
  private final Places places;
  private final Shelves shelves;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ScheduledExecutorService line = Executors.newSingleThreadScheduledExecutor();
  private Sync sync;
  private ScheduledFuture<?> next;
  private volatile Reader reader;
  private volatile boolean busy;
  private volatile long lastAt;
  private long taken; // The newest place that came from another device.
  private final Set<String> over = new HashSet<>(); // Finished on another device in this round.
  private volatile String trouble = "";
  /** Told on the main thread when something may look different: places, or whether it is working. */
  public volatile Runnable onChange;
  /** The folder open for this session only, which is not kept anywhere. */
  volatile List<Book> session = new ArrayList<>();

  private List<Sync.Item> items;
  private long itemsStamp;

  private Together(Context c) {
    app = c;
    prefs = c.getSharedPreferences("junto", Context.MODE_PRIVATE);
    places = Places.of(c);
    shelves = Shelves.of(c);
    SecureNet.init(c);
  }

  // ---- The account -------------------------------------------------------------------

  public boolean on() {
    return prefs.contains("sessao");
  }

  public String email() {
    return prefs.getString("email", "");
  }

  /** Whether what is read here goes to the other devices too. */
  public boolean gives() {
    return prefs.getBoolean("enviar", false);
  }

  public void gives(boolean yes) {
    prefs.edit().putBoolean("enviar", yes).apply();
    soon(0);
  }

  public boolean asked() {
    return prefs.contains("enviar");
  }

  private Sync sync() throws Exception {
    if (sync != null) return sync;
    sync =
        new Sync(
            Net.SYNC,
            Net.SYNC_PORT,
            Net.SYNC_KEY,
            Net.sockets(),
            new Sync.Keep() {
              public String load() {
                try {
                  String s = prefs.getString("sessao", "");
                  return s.isEmpty() ? "" : new String(Vault.unlockText(app, s), "UTF-8");
                } catch (Exception lost) {
                  return "";
                }
              }

              public void save(String refresh) throws Exception {
                SharedPreferences.Editor e = prefs.edit();
                if (refresh.isEmpty()) e.remove("sessao").remove("visto");
                else e.putString("sessao", Vault.lockText(app, refresh.getBytes("UTF-8")));
                if (!e.commit()) throw new IOException("vault");
              }

              public void before(String list) throws IOException {
                File f = new File(app.getFilesDir(), "lista-antes-do-duo.json");
                if (!f.exists() && !Stash.write(f, list.getBytes("UTF-8"))) throw new IOException("space");
              }

              public void collections(org.json.JSONObject shared) {
                Orders.keep(app, shared);
              }
            });
    String seen = prefs.getString("visto", "");
    int bar = seen.indexOf('/');
    if (bar > 0 && seen.substring(bar + 1).equals("" + stamp())) sync.seen = Long.parseLong(seen.substring(0, bar));
    return sync;
  }

  public void signIn(final String email, final String password, final Done done) {
    line.execute(
        () -> {
          String bad = null;
          try {
            sync().signIn(email, password);
            prefs.edit().putString("email", email.trim()).commit();
            trouble = "";
          } catch (Throwable e) {
            bad = words(e, true);
          }
          final String said = bad;
          main.post(() -> done.done(said));
          if (bad == null) run(true);
          tell();
        });
  }

  public void signOut(final Runnable then) {
    line.execute(
        () -> {
          try {
            sync().signOut();
          } catch (Throwable ignored) {
          }
          prefs.edit().remove("sessao").remove("email").remove("enviar").remove("enviado").remove("visto").commit();
          Orders.forget(app);
          trouble = "";
          tell();
          main.post(then);
        });
  }

  /** How it is going, in one line. */
  public String state() {
    if (!on()) return trouble.equals("SIGNED_OUT") ? T.s("The account asked you to sign in again.") : T.s("Off~2");
    if (busy) return T.s("Updating…");
    if (!trouble.isEmpty()) return trouble;
    long at = prefs.getLong("ultima", 0);
    if (at == 0) return T.s("On");
    long min = (System.currentTimeMillis() - at) / 60000;
    return min < 1 ? T.s("Updated just now") : min < 60 ? T.s("Updated {0} min ago", min) : min < 1440 ? T.s("Updated {0} h ago", min / 60) : T.s("Updated {0}{1} ago", min / 1440, min < 2880 ? T.s(" day") : T.s(" days"));
  }

  private static String words(Throwable e, boolean entering) {
    String code = e instanceof Sync.Fail ? ((Sync.Fail) e).code : "";
    if (code.equals("LOGIN")) return T.s("The email or the password is not right.");
    if (code.equals("SIGNED_OUT")) return entering ? T.s("The account did not accept the sign-in.") : "SIGNED_OUT";
    if (code.equals("BUSY")) return T.s("The account is busy. Try in a few minutes.");
    if (code.isEmpty() && e.getMessage() != null && e.getMessage().equals("vault"))
      return T.s("The tablet could not save the sign-in safely.");
    return Net.offline(e) ? T.s("No internet at the moment.") : T.s("The account did not answer now.");
  }

  /** Whether the service answers. */
  void probe() throws Exception {
    sync().probe();
  }

  // ---- When ---------------------------------------------------------------------------

  private boolean dirty() {
    return gives() && places.newest() > prefs.getLong("enviado", 0);
  }

  public synchronized void soon(long ms) {
    if (!on()) return;
    if (next != null) next.cancel(false);
    next = line.schedule(() -> run(false), ms, TimeUnit.MILLISECONDS);
  }

  /** The app came into sight. */
  public void visit() {
    if (on() && (System.currentTimeMillis() - lastAt > 45000 || dirty())) soon(0);
  }

  /** The app goes out of sight: what was read goes out now. */
  public void leave() {
    places.flush();
    if (on() && dirty()) soon(0);
  }

  /** The comic open now, or null. Its place goes out every few minutes, and when it is closed. */
  void reading(Reader r) {
    boolean closed = r == null && reader != null;
    reader = r;
    if (closed) soon(1200);
    else if (r != null) line.schedule(() -> tick(r), EVERY, TimeUnit.MILLISECONDS);
  }

  private void tick(Reader r) {
    if (reader != r) return;
    if (on() && r.a.visible) run(false);
    line.schedule(() -> tick(r), EVERY, TimeUnit.MILLISECONDS);
  }

  // ---- The places -----------------------------------------------------------------------

  private long stamp() {
    long s = session.size();
    for (String k : shelves.keys()) s = s * 31 + shelves.when(k) / 1000 + k.hashCode();
    return s;
  }

  private static Sync.Item item(Cloud f) {
    return new Sync.Item("mega:" + f.node, f.name, f.size(), Book.hash("mega:" + f.node));
  }

  /** Every comic known here: the saved folders, the one open now, and the tablet's own files. */
  private List<Sync.Item> items() {
    long now = stamp();
    if (items != null && now == itemsStamp) return items;
    Map<String, Sync.Item> all = new LinkedHashMap<>();
    for (String k : shelves.keys()) {
      List<Cloud> kept = shelves.kept(k);
      if (kept != null) for (Cloud f : kept) if (!all.containsKey(f.node)) all.put(f.node, item(f));
    }
    for (Book b : session) if (!all.containsKey(b.remote.node)) all.put(b.remote.node, item(b.remote));
    for (Map.Entry<String, Long> f : shelves.keptLocal().entrySet()) {
      String name = f.getKey().substring(f.getKey().lastIndexOf('/') + 1), id = Book.hash("file:" + f.getKey());
      all.put(f.getKey(), new Sync.Item("duo:" + id, name, f.getValue(), id));
    }
    items = new ArrayList<>(all.values());
    itemsStamp = now;
    return items;
  }

  /** The tablet's own files were looked through again. */
  void changedLocal() {
    line.execute(() -> items = null);
  }

  private final Sync.Shelf shelf =
      new Sync.Shelf() {
        public Sync.Place get(Sync.Item i) {
          Places.Place m = places.get(i.id);
          if (m.change <= 0) return null;
          Sync.Place p = new Sync.Place();
          p.count = Math.max(1, m.about());
          p.page = Math.min(m.page, p.count - 1);
          p.panel = Math.max(0, m.panel);
          p.whole = m.panel < 0;
          p.status = m.done ? "finished" : m.time > 0 ? "reading" : "unread";
          p.at = m.change;
          return p;
        }

        public void put(Sync.Item i, Sync.Place p) {
          take(i.id, p);
        }
      };

  private void take(String id, Sync.Place p) {
    Places.Place m = places.get(id).copy();
    m.page = p.page;
    m.total = Math.max(p.count, 1);
    m.panel = p.whole ? -1 : p.panel;
    m.done = p.status.equals("finished");
    if (m.done) {
      m.later = false;
      over.add(id);
    }
    m.time = p.status.equals("unread") ? 0 : p.at;
    m.change = p.at;
    taken = Math.max(taken, p.at);
    places.put(id, m);
  }

  /** The reader goes to where the other device is: the same place, at the same time. */
  void follow(String id, Sync.Place p) {
    take(id, p);
  }

  // ---- One round -------------------------------------------------------------------------

  private void run(boolean fresh) {
    if (!on()) {
      tell();
      return;
    }
    busy = true;
    tell();
    final Reader now = reader;
    try {
      Library.polite();
      Sync s = sync();
      // More comics here than the last time: they may have places waiting in the list.
      if (fresh || items != null && stamp() != itemsStamp) s.seen = -1;
      long mark = places.newest();
      boolean give = gives();
      Sync.Result r = s.run(this::items, shelf, now == null ? null : now.book.id, dirty(), give);
      SharedPreferences.Editor e = prefs.edit().putLong("ultima", System.currentTimeMillis());
      long newest = places.newest();
      if (give) e.putLong("enviado", newest <= Math.max(mark, taken) ? newest : mark);
      e.putString("visto", s.seen + "/" + stamp()).apply();
      lastAt = System.currentTimeMillis();
      trouble = "";
      final Sync.Place ahead = r.ahead;
      if (ahead != null) main.post(() -> now.elsewhere(ahead));
      if (r.taken > 0) latest();
    } catch (Throwable e) {
      trouble = words(e, false);
    } finally {
      busy = false;
      tell();
    }
  }

  /** "Ler" goes to whatever was read last, on any of the devices. */
  private void latest() {
    if (reader != null) return;
    String id = shelves.reading.getString("ultimaId", "");
    Places.Place mine = id.isEmpty() ? null : places.get(id), best = null;
    Sync.Item found = null;
    for (Sync.Item i : items()) {
      Places.Place p = places.get(i.id);
      if (p.started() && (best == null || p.time > best.time)) {
        best = p;
        found = i;
      }
    }
    if (over.contains(id)) {
      shelves.done(id);
      mine = null;
    }
    over.clear();
    if (best == null || mine != null && mine.started() && mine.time > best.time) return;
    Book b = null;
    if (found.key.startsWith("mega:"))
      for (String k : shelves.keys()) {
        List<Cloud> kept = b == null ? shelves.kept(k) : null;
        if (kept == null) continue;
        for (Cloud f : kept)
          if (("mega:" + f.node).equals(found.key)) {
            b = new Book(null, f, false);
            b.shelf = k;
          }
      }
    else
      for (String path : shelves.keptLocal().keySet())
        if (Book.hash("file:" + path).equals(found.id)) b = new Book(new File(path), null, false);
    if (b != null) shelves.follow(b, best);
  }

  private void tell() {
    final Runnable r = onChange;
    if (r != null) main.post(r);
  }
}
