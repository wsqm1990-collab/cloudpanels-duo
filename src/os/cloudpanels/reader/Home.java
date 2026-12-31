package os.cloudpanels.reader;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.net.*;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/** Where one reads: the library, and the comic that is open. */
public final class Home extends Activity implements Light.Own {
  SharedPreferences p;
  Kit k;
  Places places;
  Facts facts;
  Stash stash;
  Shelves shelves;
  Together together;
  Covers covers;
  Library lib;
  Links links;
  Hall hall;
  final Handler handler = new Handler();
  final ExecutorService work = Executors.newSingleThreadExecutor();
  /** The letters of the covers. */
  Typeface regular, bold;
  volatile boolean ended, visible;
  volatile Reader reader;
  Book sample;

  static int bound(int v, int lo, int hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  int dp(float n) {
    return Math.round(n * k.density);
  }

  void main(Runnable fn) {
    handler.post(
        () -> {
          if (!ended) fn.run();
        });
  }

  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus) Kit.whole(this);
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    Health.watch(this);
    Meter.begin(Meter.HOME);
    p = getSharedPreferences("independent", MODE_PRIVATE);
    k = new Kit(this);
    regular = k.regular;
    bold = k.semi;
    SecureNet.init(this);
    places = Places.of(this);
    facts = Facts.of(this);
    stash = new Stash(this);
    shelves = Shelves.of(this);
    together = Together.of(this);
    covers = new Covers(this, stash);
    covers.fetch = p.getBoolean("covers", true);
    if (!p.contains("eco")) p.edit().putBoolean("eco", true).apply();
    Kit.whole(this);
    Kit.room(this);
    sample();
    lib = new Library(this);
    links = new Links(this);
    hall = new Hall(this);
    lib.heard = hall;
    route(getIntent());
  }

  private void sample() {
    File f = new File(getFilesDir(), "Lumen.cbz");
    sample = new Book(f, null, true);
    work.execute(
        () -> {
          try {
            android.content.res.AssetFileDescriptor fd = getAssets().openFd("Lumen.cbz");
            long size = fd.getLength();
            fd.close();
            if (!f.isFile() || f.length() != size) copy(getAssets().open("Lumen.cbz"), f, 2 * ArchiveIndex.MB);
          } catch (Exception e) {
            // Everything else works without it.
          }
        });
  }

  /** Where the first screen asked to go: back to the page, or into the library. */
  private void route(Intent i) {
    String to = i.getStringExtra("destino");
    if ("retomar".equals(to)) {
      resumeLast();
      return;
    }
    hall.show();
    if ("ia".equals(to)) hall.go(Hall.ASSISTANT);
    lib.load("pastas".equals(to) ? links::folders : "mega".equals(to) ? links.mine::go : null);
  }

  /** With a comic open, the page has the warm light in its own colours. */
  public boolean warms() {
    if (reader == null) return false;
    reader.appearance();
    return true;
  }

  public void onTrimMemory(int level) {
    super.onTrimMemory(level);
    if (level >= TRIM_MEMORY_RUNNING_LOW) new Thread(Account::rest, "mega").start();
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    k.closeAll();
    String to = i.getStringExtra("destino");
    if ("retomar".equals(to)) {
      if (reader != null && p.getString("ultimaId", "").equals(reader.book.id)) return;
      if (reader != null) quit();
      resumeLast();
    } else {
      if (reader != null) leaveReader();
      if ("pastas".equals(to)) links.folders();
      else if ("mega".equals(to)) links.mine.go();
      else if ("ia".equals(to)) hall.go(Hall.ASSISTANT);
    }
  }

  /** Straight to the page where the reading stopped, before anything else is looked up. */
  void resumeLast() {
    String id = p.getString("ultimaId", "");
    if (id.isEmpty()) {
      hall.show();
      lib.load(null);
      return;
    }
    FrameLayout dark = new FrameLayout(this);
    dark.setBackgroundColor(Color.BLACK);
    TextView name = k.text(p.getString("ultimaTitulo", ""), 16, Ink.MUTED);
    name.setGravity(Gravity.CENTER);
    k.pad(name, 30, 0);
    dark.addView(name, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    setContentView(dark);
    work.execute(
        () -> {
          Book b = id.equals(sample.id) ? sample : shelves.last();
          // The file it opens from: its own, or the copy saved on the card.
          File f = b == null ? null : b.local != null ? b.local : Saver.kept(this, b.remote.node);
          main(() -> settle(b, f, name, 0));
        });
  }

  /** Turned on a moment ago, the tablet may still be reading the card where the comic is. */
  private void settle(Book b, File f, TextView say, int waited) {
    if (ended || reader != null) return;
    if (f != null && !f.isFile() && Card.coming(f) && waited < 60000) {
      if (waited == 0) say.setText(T.s("{0}\n\nWaiting for the memory card…", p.getString("ultimaTitulo", "")));
      handler.postDelayed(() -> settle(b, f, say, waited + 500), 500);
      return;
    }
    if (b != null && (b.sample || b.remote != null || f != null && f.isFile())) {
      start(b, true);
      return;
    }
    if (b != null && Card.away(f)) k.toast(T.s("The memory card is out of the tablet."));
    else {
      String was = p.getString("ultimaTitulo", T.s("The last comic"));
      boolean lost = b == null && Vault.lost(this);
      shelves.forgetLast();
      if (!lost) k.toast(T.s("{0}: no longer available here.", was));
    }
    hall.show();
    lib.load(null);
  }

  /** The first page of a comic is on the screen. */
  void opened(Reader r) {
    if (!lib.loaded) lib.load(null);
    handler.postDelayed(this::ahead, 6000);
    if (r.page == 0 && r.paper.leaf != null) {
      Bitmap first = r.paper.leaf.pic;
      work.execute(() -> covers.made(r.book, first));
    } else handler.postDelayed(() -> cover(r, 0), 9000);
    if (!p.getBoolean("zonas", false)) {
      p.edit().putBoolean("zonas", true).apply();
      Zones.over(this, r.frame);
    }
  }

  /** Opened in the middle: the first screen and the shelves want its cover all the same. Once its pages are all known, it is one page more. */
  private void cover(Reader r, int times) {
    if (ended || reader != r) return;
    if (r.known()) work.execute(() -> covers.now(r.book));
    else if (times < 40) handler.postDelayed(() -> cover(r, times + 1), 9000);
  }

  static void copy(InputStream in, File file, long limit) throws Exception {
    File tmp = new File(file.getPath() + ".part");
    try {
      FileOutputStream out = new FileOutputStream(tmp);
      try {
        int n;
        byte[] buf = new byte[32768];
        while ((n = in.read(buf)) != -1) {
          limit -= n;
          ArchiveIndex.check(limit >= 0);
          out.write(buf, 0, n);
        }
      } finally {
        out.close();
      }
      ArchiveIndex.check(tmp.renameTo(file));
    } finally {
      if (tmp.exists()) tmp.delete();
      in.close();
    }
  }

  // ---- What is written down about each comic -----------------------------------------------------

  long at(Book b) {
    return places.get(b.id).time;
  }

  boolean has(Book b, String key) {
    Places.Place at = places.get(b.id);
    return key.equals("done") ? at.done : key.equals("fav") ? at.fav : at.later;
  }

  /** key: fav, later or done. */
  void mark(Book b, String key, boolean yes) {
    Places.Place at = places.get(b.id).copy();
    if (key.equals("fav")) at.fav = yes;
    if (key.equals("later")) at.later = yes;
    if (key.equals("done")) {
      long now = System.currentTimeMillis();
      at.done = yes;
      at.time = yes ? now : 0;
      at.change = now;
      if (yes) {
        at.later = false;
      } else at.page = at.panel = 0;
      together.soon(2500);
    }
    places.put(b.id, at);
    if (key.equals("done") && yes) over(b.id);
  }

  /** Many at once. The ones that are like that already stay as they are. */
  void mark(List<Book> all, String key, boolean yes) {
    for (Book b : all) if (yes ? !has(b, key) : has(b, key) || key.equals("done") && active(b)) mark(b, key, yes);
  }

  /** This one is finished: the first screen goes back to what he was reading before it. */
  void over(String id) {
    boolean was = id.equals(p.getString("ultimaId", ""));
    shelves.done(id);
    if (!was) return;
    Book last = null;
    long time = 0;
    for (Book b : lib.all()) {
      Places.Place at = places.get(b.id);
      if (b.id.equals(id) || !at.started() || at.time <= time) continue;
      last = b;
      time = at.time;
    }
    if (last != null) shelves.remember(last, places.get(last.id).page, places.get(last.id).total);
  }

  boolean active(Book b) {
    return places.get(b.id).started();
  }

  String pageText(Book b) {
    Places.Place at = places.get(b.id);
    if (at.done) return T.s("Read~3");
    if (at.started()) return T.s("Page {0}{1}", at.page + 1, at.total > 0 ? T.s(" of {0}", at.total) : "");
    return T.s("Unread~2");
  }

  Set<String> groups() {
    Set<String> s = new TreeSet<>(ArchiveIndex::order);
    s.addAll(p.getStringSet("groups", new HashSet<String>()));
    return s;
  }

  ArrayList<String> members(String s) {
    ArrayList<String> a = new ArrayList<>();
    String val = p.getString("list." + s, "");
    if (!val.isEmpty()) Collections.addAll(a, val.split(","));
    return a;
  }

  void setMembers(String s, ArrayList<String> a) {
    p.edit().putString("list." + s, android.text.TextUtils.join(",", a)).apply();
  }

  // ---- Files from outside ---------------------------------------------------------------------------

  File own() {
    File d = new File(getFilesDir(), "Imports");
    d.mkdirs();
    return d;
  }

  /** A place in the library for a comic made on this tablet. Null: there is no room for it. */
  public static File shelf(android.content.Context c, String title) {
    File d = new File(c.getFilesDir(), "Imports");
    d.mkdirs();
    if (d.getUsableSpace() < 60L * ArchiveIndex.MB) return null;
    String base = title.replaceAll("[\\\\/:*?\"<>|\\x00-\\x1f]", " ").replaceAll(" +", " ").trim();
    if (base.isEmpty()) base = T.s("My comic");
    File f = new File(d, base + ".cbz");
    for (int i = 2; f.exists(); i++) f = new File(d, base + " " + i + ".cbz");
    return f;
  }

  void fileIntent(boolean restore) {
    try {
      startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), restore ? 53 : 51);
    } catch (RuntimeException e) {
      k.toast(T.s("Android did not open the chooser. Use Folder on the tablet or card."));
    }
  }

  static final class Permissions {
    static boolean ask(Activity a) {
      if (a.checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE") == PackageManager.PERMISSION_GRANTED) return false;
      a.requestPermissions(new String[] {"android.permission.READ_EXTERNAL_STORAGE"}, 77);
      return true;
    }
  }

  @Override
  public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
    if (req == 77 && grants.length > 0 && grants[0] == 0) links.browse();
    else if (req == 77) fileIntent(false);
  }

  File unique(String raw) throws IOException {
    String name = raw.replaceAll("[\\\\/\\p{Cntrl}]", "_").trim();
    ArchiveIndex.check(
        name.contains(".")
            && name.length() <= 180
            && !name.startsWith(".")
            && ArchiveIndex.supported(name));
    File f = new File(own(), name);
    int i = 1;
    while (f.exists()) f = new File(own(), "(" + (++i) + ") " + name);
    return f;
  }

  @Override
  protected void onActivityResult(int req, int code, Intent i) {
    super.onActivityResult(req, code, i);
    if (req == 92) {
      links.scanned(i);
      return;
    }
    if (req == 93) {
      hall.key(i);
      return;
    }
    if (code != RESULT_OK || i == null || i.getData() == null) return;
    Uri uri = i.getData();
    if (req == 90) links.read(uri);
    else if (req == 53) k.confirm(T.s("Restore"), T.s("Join the reading data in the backup with what is here? Where both have the same comic, the backup wins."), T.s("Restore"), () -> handle(53, uri));
    else handle(req, uri);
  }

  void handle(int req, Uri uri) {
    work.execute(
        () -> {
          try {
            ContentResolver resolver = getContentResolver();
            if (req == 52) {
              JSONObject data = new JSONObject();
              data.put("app", "os.cloudpanels.reader/1");
              for (Map.Entry<String, ?> en : p.getAll().entrySet()) {
                String k = en.getKey();
                if (!safeKey(k)) continue;
                Object v = en.getValue();
                if (v instanceof Set) v = new JSONArray((Collection) v);
                data.put(k, v);
              }
              // The places in the very shape Duo 0.3 writes and reads.
              for (Map.Entry<String, Places.Place> en : places.copy().entrySet()) {
                String id = en.getKey();
                Places.Place at = en.getValue();
                if (at.time > 0 || at.page > 0)
                  data.put(id + ".time", at.time).put(id + ".page", at.page).put(id + ".total", Math.max(0, at.total)).put(id + ".panel", at.panel);
                if (at.done) data.put(id + ".done", true);
                if (at.fav) data.put(id + ".fav", true);
                if (at.later) data.put(id + ".later", true);
              }
              OutputStream o = resolver.openOutputStream(uri, "wt");
              try {
                o.write(data.toString().getBytes("UTF-8"));
              } finally {
                o.close();
              }
              main(() -> k.toast(T.s("Backup saved")));
              return;
            }
            if (req == 53) {
              JSONObject data =
                  new JSONObject(
                      new String(
                          ArchiveIndex.read(resolver.openInputStream(uri), 4 * ArchiveIndex.MB),
                          "UTF-8"));
              ArchiveIndex.check("os.cloudpanels.reader/1".equals(data.optString("app")));
              SharedPreferences.Editor ed = p.edit();
              Map<String, Places.Place> read = new HashMap<>();
              Iterator<String> keys = data.keys();
              while (keys.hasNext()) {
                String k = keys.next();
                if (!safeKey(k)) continue;
                Object v = data.get(k);
                if (k.equals("groups") && v instanceof JSONArray) {
                  TreeSet<String> joined = new TreeSet<>(groups());
                  JSONArray a = (JSONArray) v;
                  for (int i = 0; i < Math.min(500, a.length()); i++)
                    if (a.getString(i).length() <= 65) joined.add(a.getString(i));
                  ed.putStringSet(k, joined);
                } else if (k.startsWith("list.") && v instanceof String)
                  ed.putString(k, (String) v);
                else if (k.endsWith(".marks") && v instanceof String)
                  ed.putString(k, new JSONObject((String) v).toString());
                else {
                  int dot = k.lastIndexOf('.');
                  if (dot < 0) continue;
                  String id = k.substring(0, dot), what = k.substring(dot + 1);
                  Places.Place at = read.get(id);
                  if (at == null) read.put(id, at = places.get(id).copy());
                  boolean number = v instanceof Number, sign = v instanceof Boolean;
                  if (what.equals("time") && number) at.time = at.change = Math.max(0, data.getLong(k));
                  if (what.equals("page") && number) at.page = bound(data.getInt(k), 0, 10000);
                  if (what.equals("total") && number) at.total = bound(data.getInt(k), 0, 10000);
                  if (what.equals("panel") && number) at.panel = bound(data.getInt(k), -1, 500);
                  if (what.equals("done") && sign) at.done = (Boolean) v;
                  if (what.equals("fav") && sign) at.fav = (Boolean) v;
                  if (what.equals("later") && sign) at.later = (Boolean) v;
                }
              }
              for (Map.Entry<String, Places.Place> en : read.entrySet()) places.put(en.getKey(), en.getValue());
              ed.apply();
              main(
                  () -> {
                    k.toast(T.s("Backup restored"));
                    hall.again();
                  });
              return;
            }
            if (req != 51) return;
            String n = uri.getLastPathSegment();
            android.database.Cursor info =
                resolver.query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (info != null)
              try {
                if (info.moveToFirst()) n = info.getString(0);
              } finally {
                info.close();
              }
            File dest = unique(n);
            copy(resolver.openInputStream(uri), dest, own().getUsableSpace() - 200L * ArchiveIndex.MB);
            main(
                () -> {
                  lib.scan();
                  hall.into(lib.tablet);
                  k.toast(T.s("Imported"));
                });
          } catch (Throwable e) {
            main(() -> k.toast(e instanceof OutOfMemoryError ? T.s("Not enough memory for this file.") : T.s("Could not open it. Check the file.")));
          }
        });
  }

  boolean safeKey(String k) {
    return k.equals("groups")
        || k.startsWith("list.")
        || k.matches("(lumen|[a-f0-9]{32})\\.(time|page|panel|total|done|fav|later|marks)");
  }

  void backup() {
    try {
      startActivityForResult(
          new Intent(Intent.ACTION_CREATE_DOCUMENT)
              .addCategory(Intent.CATEGORY_OPENABLE)
              .setType("application/json")
              .putExtra(Intent.EXTRA_TITLE, "CloudPanels-OS-" + System.currentTimeMillis() + ".json"),
          52);
    } catch (RuntimeException e) {
      k.toast(T.s("Android did not open the chooser."));
    }
  }

  // ---- How one reads -----------------------------------------------------------------------------------

  private static final String[] TURNS = {T.s("Swipe and tap"), T.s("Only swipe"), T.s("Only tap the sides")},
      MOTIONS = {T.s("Slide"), T.s("Smooth~2"), T.s("No animation")},
      PACES = {T.s("Fast"), T.s("Normal"), T.s("Slow")},
      FIRM = {T.s("Very light"), T.s("Light"), T.s("Balanced"), T.s("Firm"), T.s("Very firm")},
      TALKS = {T.s("Off~2"), T.s("On tap"), T.s("Automatic~2")},
      SLOW = {T.s("Slow~2"), T.s("Normal"), T.s("Fast~2")},
      NEAR = {T.s("Off~2"), T.s("Normal"), T.s("Large"), T.s("Extra large")};

  /** One of a few, in a line of its own. */
  private void one(LinearLayout c, String icon, String name, String about, String[] of, int now, Kit.Pick pick) {
    TextView[] v = new TextView[1];
    int[] at = {now};
    v[0] =
        k.select(
            of[now],
            () ->
                k.choose(
                    name,
                    Arrays.asList(of),
                    at[0],
                    n -> {
                      at[0] = n;
                      v[0].setText(of[n]);
                      pick.at(n);
                    }));
    k.setting(c, icon, name, about, v[0]);
  }

  private void put(String key, int n) {
    p.edit().putInt(key, n).apply();
    if (reader != null) reader.changed();
  }

  /** How balloons are read. */
  void balloonOptions(LinearLayout c) {
    LinearLayout in = k.col();
    k.put(c, in);
    balloons(in);
  }

  private void balloons(LinearLayout c) {
    c.removeAllViews();
    k.setting(c, "zoomin", T.s("Enlarge on tap"), T.s("Tap a balloon and it comes closer."), k.flip(T.s("Enlarge balloons"), p.getBoolean("baloes", true), yes -> set("baloes", yes)));
    one(c, "speak", T.s("Balloon by balloon"), T.s("Going forward shows the next balloon, enlarged, before turning the page. On Automatic, it follows your pace."), TALKS, bound(p.getInt("falas", 0), 0, 2), n -> {
      boolean other = n > 0 && p.getInt("perto", 0) > 0;
      if (other) p.edit().putInt("perto", 0).apply();
      put("falas", n);
      if (!other) return;
      balloons(c);
      k.toast(T.s("The readable balloons were turned off: only one of the two at a time."));
    });
    one(c, "clock", T.s("Automatic pace"), null, SLOW, bound(p.getInt("falasRitmo", 1), 0, 2), n -> put("falasRitmo", n));
    one(c, "panels", T.s("Readable balloons"), T.s("Reading by panel. When the letters would be small on this screen, the panel shows whole first; then its balloons come closer by themselves, in reading order. Nothing is skipped."), NEAR, bound(p.getInt("perto", 0), 0, 3), n -> near(c, n));
    k.setting(c, "globe", T.s("Translate balloons"), T.s("Hold a finger on a balloon to see it in your language, in writing, with the original words below."), k.flip(T.s("Translate balloons"), Who.into(p), yes -> Who.into(this, yes, () -> balloons(c))));
    k.setting(c, "search", T.s("Who is this?"), T.s("Hold a finger on a balloon to see who the names in it are. The assistant tells it without giving away what happens in the comic."), k.flip(T.s("Who is this?"), Who.on(p), yes -> {
      p.edit().putBoolean("baloesTraduz", Who.into(p)).putBoolean("quem", yes).apply();
      if (yes) Who.welcome(this);
    }));
  }

  /** They only come closer reading by panel, and not when it already goes balloon by balloon. */
  private void near(LinearLayout c, int n) {
    boolean by = reader != null ? reader.guided : p.getBoolean("guided", false), other = p.getInt("falas", 0) != 0;
    p.edit().putInt("perto", n).apply();
    if (n > 0 && other) p.edit().putInt("falas", 0).apply();
    if (n > 0 && !by) {
      if (reader != null && reader.ready) reader.panels(true);
      else p.edit().putBoolean("guided", true).apply();
      k.toast(T.s("Reading by panel was turned on too: it is there that the balloons come closer."));
    } else {
      if (reader != null) reader.changed();
      if (n > 0 && other) k.toast(T.s("Balloon by balloon was turned off: only one of the two at a time."));
    }
    balloons(c);
  }

  void readingOptions(LinearLayout c) {
    k.setting(c, "rotate", T.s("Reading direction"), T.s("Manga is read from right to left."), k.flip(T.s("Manga, from right to left"), p.getBoolean("rtl", false), yes -> set("rtl", yes)));
    one(c, "arrow", T.s("Turn the page with"), null, TURNS, bound(p.getInt("turn", 0), 0, 2), n -> p.edit().putInt("turn", n).apply());
    k.setting(c, "sound", T.s("Volume buttons turn the page"), null, k.flip(T.s("Turn with the volume"), p.getBoolean("vol", false), yes -> set("vol", yes)));
    one(c, "image", T.s("Page animation"), null, MOTIONS, p.contains("vira") ? bound(p.getInt("vira", 0), 0, 2) : p.getBoolean("slide", true) ? 0 : 2, n -> p.edit().putInt("vira", n).apply());
    one(c, "clock", T.s("Animation speed"), null, PACES, bound(p.getInt("ritmo", 1), 0, 2), n -> p.edit().putInt("ritmo", n).apply());
    one(c, "diag", T.s("Swipe force"), T.s("How far the finger has to go to change pages."), FIRM, bound(p.getInt("peso", 2), 1, 5) - 1, n -> p.edit().putInt("peso", n + 1).apply());
    k.setting(c, "grid", T.s("Quick menu"), T.s("A tap with two fingers at once opens large buttons for what you use most."), k.flip(T.s("Quick menu with two fingers"), p.getBoolean("rapido", false), yes -> set("rapido", yes)));
    k.setting(c, "sun", T.s("Keep the screen on while reading"), T.s("For 15 minutes without a touch."), k.flip(T.s("Screen on"), p.getBoolean("stay", true), yes -> set("stay", yes)));
    k.setting(c, "tool", T.s("Lighter pages"), T.s("Less memory, faster turns."), k.flip(T.s("Light pages"), p.getBoolean("eco", false), yes -> set("eco", yes)));
  }

  private void set(String key, boolean yes) {
    p.edit().putBoolean(key, yes).apply();
    if (reader != null) reader.changed();
  }

  /** The settings of the tablet. */
  void system() {
    startActivity(new Intent(this, Desk.class).putExtra("destino", "ajustes"));
  }

  // ---- Opening and leaving a comic ------------------------------------------------------------------------

  void start(Book b) {
    start(b, false);
  }

  /** Opens it at a page (from zero) other than the one where the reading stopped. */
  void start(Book b, int page) {
    start(b, false);
    reader.first(page);
  }

  void start(Book b, boolean resuming) {
    if (reader != null) reader.stop();
    k.closeAll();
    covers.pause(true);
    if (!resuming) shelves.access.edit().putString("ultimaOrdem", hall.reading(b)).apply();
    if (!hall.own.isEmpty()) p.edit().putString(b.key("collection"), hall.own).apply();
    else if (!resuming && !places.get(b.id).started()) p.edit().remove(b.key("collection")).apply();
    reader = new Reader(this, b);
    reader.tip = hall.tip(b);
    setContentView(reader.frame);
    Light.warm(this);
    Meter.end(Meter.HOME);
    reader.open(resuming);
    together.reading(reader);
  }

  /** Not on the main thread. The collection he reads it through, and what comes before it there: for who is asked about a name in it. */
  void through(Book b, Folk.Place to) {
    Library.Stock stock = lib.stock();
    String order = shelves.access.getString("ultimaOrdem", ""), own = p.getString(b.key("collection"), "");
    List<String> names = new ArrayList<>();
    int at = -1;
    if (!order.isEmpty())
      for (Orders.Order o : Orders.all(this)) {
        if (at >= 0 || !o.name.equals(order)) continue;
        names.clear();
        for (Orders.Part x : o.parts) {
          Book n = stock.find(x);
          if (at < 0 && n != null && n.id.equals(b.id)) at = names.size();
          names.add(!x.missing.isEmpty() ? x.missing : n != null ? n.title : Hall.plain(x.name));
        }
        if (at >= 0) to.through = o.name;
      }
    if (at < 0 && !own.isEmpty() && groups().contains(own)) {
      names.clear();
      for (String id : members(own)) {
        Book n = stock.get(id);
        if (n == null) continue;
        if (at < 0 && id.equals(b.id)) at = names.size();
        names.add(n.title);
      }
      if (at >= 0) to.through = own;
    }
    if (at < 0) return;
    to.place = at + 1;
    to.of = names.size();
    to.before.addAll(names.subList(Math.max(0, at - 5), at));
  }

  /** What comes after it: in its collection, or in its folder. */
  Book next(Book b) {
    return next(b, lib.stock());
  }

  Book next(Book b, Library.Stock stock) {
    if (b.sample) return null;
    String key = p.getString(b.key("collection"), "");
    if (!key.isEmpty() && groups().contains(key)) {
      ArrayList<String> ids = members(key);
      int pos = ids.indexOf(b.id);
      if (pos >= 0) {
        for (int i = pos + 1; i < ids.size(); i++) {
          Book n = stock.get(ids.get(i));
          if (n != null) return n;
        }
        return null;
      }
    }
    return stock.after(b.id);
  }

  /** The same, following the order made on the iPad when it was opened from there. */
  void following(Book b, Next then) {
    after(b, 1, all -> then.is(all.isEmpty() ? null : all.get(0)));
  }

  interface Chain {
    void are(List<Book> all);
  }

  /** The next ones, up to so many, in the order they are being read. */
  void after(Book b, int many, Chain then) {
    String name = shelves.access.getString("ultimaOrdem", "");
    if (name.isEmpty()) {
      then.are(chain(b, many));
      return;
    }
    work.execute(
        () -> {
          final Library.Stock stock = lib.stock();
          List<Book> found = null;
          for (Orders.Order o : Orders.all(this)) {
            if (found != null || !o.name.equals(name)) continue;
            boolean past = false;
            List<Book> out = new ArrayList<>();
            for (Orders.Part x : o.parts) {
              Book n = stock.find(x);
              if (n == null) continue;
              if (past && !n.id.equals(b.id) && out.size() < many) out.add(n);
              past |= n.id.equals(b.id);
            }
            if (past) found = out;
          }
          final List<Book> all = found;
          main(() -> then.are(all != null ? all : chain(b, many)));
        });
  }

  private List<Book> chain(Book b, int many) {
    List<Book> out = new ArrayList<>();
    for (Book n = next(b); n != null && out.size() < many && !out.contains(n); n = next(n)) out.add(n);
    return out;
  }

  /** Reading without internet, by itself: the comic being read and the next two stay on the tablet. */
  void ahead() {
    long limit = p.getLong("adiante", 0);
    if (ended || !lib.loaded) return;
    Book now = reader != null ? reader.book : null;
    if (now == null) for (Book x : lib.all()) if (active(x) && (now == null || at(x) > at(now))) now = x;
    if (limit <= 0) {
      if (Saver.own(this) > 0) Saver.ahead(this, new ArrayList<Cloud>(), x -> true, 0);
      return;
    }
    if (now == null || Thrift.quiet(this)) return;
    Book first = now;
    after(
        first,
        2,
        next -> {
          List<Cloud> keep = new ArrayList<>();
          if (first.remote != null && !(has(first, "done") && reader == null)) keep.add(first.remote);
          for (Book n : next) if (n.remote != null) keep.add(n.remote);
          Set<String> over = new HashSet<>();
          for (Book x : lib.all()) if (x.node() != null && has(x, "done")) over.add(x.node());
          Saver.ahead(this, keep, over::contains, limit);
        });
  }

  interface Next {
    void is(Book b);
  }

  private void quit() {
    k.closeAll();
    if (reader != null) reader.stop();
    reader = null;
    together.reading(null);
    covers.pause(false);
  }

  void leaveReader() {
    quit();
    Kit.whole(this);
    if (!lib.loaded) lib.load(null);
    hall.show();
  }

  public void onConfigurationChanged(android.content.res.Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    if (reader != null) reader.turned();
    else hall.show();
  }

  public void onBackPressed() {
    if (reader != null) {
      if (!reader.back()) leaveReader();
      return;
    }
    if (!hall.back()) super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (reader != null && reader.key(key, e.getRepeatCount())) return true;
    if (key == KeyEvent.KEYCODE_MENU && reader == null) {
      if (e.getRepeatCount() == 0) {
        if (k.open.isEmpty()) Quick.panel(k, this::system);
        else k.closeAll();
      }
      return true;
    }
    return super.onKeyDown(key, e);
  }

  /** The Wi-Fi and the card come and go, and are late when the tablet has just been turned on. */
  private final BroadcastReceiver arrivals =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (ended || !visible || reader != null || !lib.loaded) return;
          if (!ConnectivityManager.CONNECTIVITY_ACTION.equals(i.getAction())) {
            if (!isInitialStickyBroadcast()) lib.scan();
          } else if (Net.online(c)) {
            together.visit();
            lib.online();
            handler.postDelayed(Home.this::ahead, 9000);
          }
        }
      };

  protected void onResume() {
    super.onResume();
    visible = true;
    Kit.whole(this);
    Light.warm(this);
    IntentFilter card = new IntentFilter(Intent.ACTION_MEDIA_MOUNTED);
    card.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
    card.addDataScheme("file");
    registerReceiver(arrivals, card);
    registerReceiver(arrivals, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
    together.onChange = () -> hall.changed(false);
    Saver.onChange = () -> hall.changed(false);
    together.visit();
    shelves.warm();
    Saver.awaken(this);
  }

  public void onPause() {
    visible = false;
    unregisterReceiver(arrivals);
    if (reader != null) reader.remember();
    together.onChange = null;
    Saver.onChange = null;
    together.leave();
    super.onPause();
  }

  public void onDestroy() {
    if (reader != null) reader.stop();
    ended = true;
    lib.close();
    hall.close();
    k.closeAll();
    together.reading(null);
    together.session = new ArrayList<>();
    handler.removeCallbacksAndMessages(null);
    work.shutdown();
    covers.close();
    super.onDestroy();
  }
}
