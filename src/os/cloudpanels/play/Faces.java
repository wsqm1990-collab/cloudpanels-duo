package os.cloudpanels.play;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.os.Process;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.cloude.Thrift;
import os.cloudpanels.reader.Posters;

/**
 * The real covers: finds out which game each file is, brings the picture of its box from the public collection, once, and keeps
 * it here. One at a time and away from the screen; only over Wi-Fi, unless he asks.
 */
final class Faces {
  /** Told on the main thread. id: the game that has another face. Null: the search went on, or ended. */
  interface Ear {
    void face(String id);
  }

  /** How large it is kept, how long to wait before asking again for one that was not there, and what is kept of each game. */
  private static final int LARGE = 420, DAYS = 30;
  private static final String HAS = "=", NONE = "0", OWN = "-";

  /** The ones whose authors let their cover go free too: it came with the app. */
  private static final Set<String> HERE = Collections.singleton("2048.a26");

  private static Faces one;
  private final Context c;
  private final SharedPreferences p;
  private final Handler main = new Handler(Looper.getMainLooper());
  /** The one that looks and writes; and the ones that bring what he is choosing from. */
  private final ThreadPoolExecutor work = pool(1), sight = pool(3);
  volatile Ear ear;
  /** The list that was read last: the games come in the order of their consoles. */
  private String list = "";
  private Covers covers;
  volatile boolean busy, stop;
  volatile int done, all;
  /** Why it stopped before the end. Null: it did not. */
  volatile Throwable trouble;
  /** What came to the shelf while it was looking. Only on the main thread. */
  private Set<Game> later;
  private boolean askedLater;

  private Faces(Context c) {
    this.c = c.getApplicationContext();
    p = this.c.getSharedPreferences("capas", 0);
  }

  private static ThreadPoolExecutor pool(int n) {
    ThreadPoolExecutor t = new ThreadPoolExecutor(n, n, 8, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>(), r -> new Thread(() -> {
      Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
      r.run();
    }, "capas"));
    t.allowCoreThreadTimeOut(true);
    return t;
  }

  static synchronized Faces of(Context c) {
    if (one == null) one = new Faces(c);
    return one;
  }

  /** Whether it looks for them by itself. */
  boolean on() {
    return p.getBoolean("sozinho", true);
  }

  void on(boolean yes) {
    p.edit().putBoolean("sozinho", yes).apply();
    if (!yes) {
      stop = true;
      later = null;
    }
  }

  private void told(String id) {
    main.post(() -> {
      if (ear != null) ear.face(id);
    });
  }

  // ---- The whole shelf ----------------------------------------------------------------------------------------

  /** Whether the cover of this one is still to be looked for. again: also if it was not there the last time. */
  private boolean missing(Game g, boolean again) {
    if (g.gone || g.box(c).isFile()) return false;
    String s = p.getString(g.id, "");
    // He had put a moment of the game on it, before there were covers: it stays.
    if (s.equals(OWN) || s.isEmpty() && g.chosen || g.free && ours(g) == null) return false;
    return !s.startsWith(NONE) || again || Math.abs(System.currentTimeMillis() / 86400000L - Long.parseLong(s.substring(1))) > DAYS;
  }

  /** Those that have none. asked: he wants it now, whatever the battery and the connection. */
  void look(Collection<Game> games, boolean asked) {
    if (busy) {
      if (later == null) later = new LinkedHashSet<>();
      later.addAll(games);
      askedLater |= asked;
      return;
    }
    if (!asked && (!on() || Thrift.quiet(c)) || !net(asked)) return;
    List<Game> l = new ArrayList<>();
    for (Game g : games) if (missing(g, asked)) l.add(g);
    if (l.isEmpty()) return;
    Collections.sort(l, (a, b) -> a.machine.compareTo(b.machine));
    busy = true;
    stop = false;
    trouble = null;
    done = 0;
    all = l.size();
    Iterator<Game> left = l.iterator();
    // One at a time: what he asks for meanwhile goes in between.
    work.execute(new Runnable() {
      private int bad;

      public void run() {
        if (stop || bad > 2 || !left.hasNext() || !net(asked)) {
          covers = null;
          list = "";
          main.post(Faces.this::ended);
          return;
        }
        try {
          Game g = left.next();
          if (missing(g, asked)) find(g);
          bad = 0;
        } catch (Throwable e) {
          // The next one may come; after three, the connection is not good, and the rest is for another time.
          android.util.Log.w("duo", "capa", e);
          trouble = e;
          bad++;
        }
        done++;
        told(null);
        work.execute(this);
      }
    });
  }

  private boolean net(boolean asked) {
    return asked ? Posters.online(c) : Posters.ready(c);
  }

  private void ended() {
    busy = false;
    Set<Game> l = later;
    boolean asked = askedLater;
    later = null;
    askedLater = false;
    if (l != null) look(l, asked);
    if (ear != null) ear.face(null);
  }

  /** A game begins: the tablet is all its own. The rest comes when he is back on the shelf. */
  void hush() {
    stop = true;
    later = null;
    askedLater = false;
  }

  /** The shelf is not in sight: what is only good to look with does not need to be here. */
  void rest() {
    work.execute(() -> {
      if (busy) return;
      covers = null;
      list = "";
    });
  }

  /** It left the shelf, with everything. */
  void forget(Game g) {
    g.box(c).delete();
    p.edit().remove(g.id).apply();
  }

  private void find(Game g) throws Exception {
    for (String at : which(g)) {
      byte[] b = Games.read(seen(at));
      if (b == null) b = Posters.cover(at.substring(0, at.indexOf('/')), at.substring(at.indexOf('/') + 1));
      if (b == null || !keep(g, b)) continue;
      p.edit().putString(g.id, HAS + at).apply();
      told(g.id);
      return;
    }
    p.edit().putString(g.id, NONE + System.currentTimeMillis() / 86400000L).apply();
  }

  /** Puts in its place the cover that came with the app. Not if he chose another for this game. */
  void dress(Game g) {
    if (!HERE.contains(g.path) || g.box(c).isFile() || p.contains(g.id)) return;
    try {
      Games.copy(c, "jogos/caixas/" + g.path + ".jpg", g.box(c));
    } catch (IOException e) {
      android.util.Log.w("duo", "capa", e);
    }
  }

  // ---- Which game it is -------------------------------------------------------------------------------------------

  private static String ours(Game g) {
    for (String[] o : Covers.OURS) if (o[0].equals(g.path)) return library(o[1]) + "/" + o[2];
    return null;
  }

  private static String library(String list) {
    return list.equals("sg") ? "Sega - SG-1000" : Machine.of(list).library();
  }

  /** The list of this console. A game of the first Game Boy may be with the ones of the second, and the other way round. */
  private static String[] lists(Game g) {
    if (g.machine == Machine.SMS && name(g).toLowerCase(Locale.US).endsWith(".sg")) return new String[] {"sg"};
    if (g.machine == Machine.GB) return new String[] {"gb", "gbc"};
    if (g.machine == Machine.GBC) return new String[] {"gbc", "gb"};
    return new String[] {g.machine.id};
  }

  private Covers covers(String l) throws IOException {
    if (!l.equals(list) || covers == null) {
      covers = new Covers(c.getAssets().open("capas/" + l + ".txt"), c.getAssets().open("capas/" + l + ".bin"));
      list = l;
    }
    return covers;
  }

  /** The name of its file, as it came. */
  private static String name(Game g) {
    String s = g.inner != null ? g.inner : g.path;
    return s.substring(s.lastIndexOf('/') + 1);
  }

  /** Where its cover is, the surest first. Only what there is no doubt about: none is better than the one of another game. */
  private List<String> which(Game g) throws IOException {
    List<String> out = new ArrayList<>();
    if (g.free) {
      out.add(ours(g));
      return out;
    }
    String file = name(g);
    int[] numbers = null;
    for (String l : lists(g)) {
      Covers all = covers(l);
      Covers.Found f = all.named(file, 4);
      // Inside a ZIP the name may say little, and the one of the ZIP itself more.
      if (!f.sure && g.inner != null) f = all.named(g.path.substring(g.path.lastIndexOf('/') + 1), 4);
      if (!f.sure) {
        if (numbers == null) numbers = numbers(g);
        for (int n : numbers) {
          String s = n == 0 ? null : all.known(n);
          if (s != null) {
            out.add(library(l) + "/" + s);
            return out;
          }
        }
      }
      // The name that he gave it.
      if (!f.sure && !g.title.equals(Covers.pretty(file))) f = all.named(g.title, 4);
      if (!f.sure) continue;
      for (String s : f.names) if (Covers.same(s, f.names.get(0))) out.add(library(l) + "/" + s);
      return out;
    }
    return out;
  }

  /** What is the same in every copy of it: the sum of the file, or the code of the disc. */
  private int[] numbers(Game g) {
    if (g.gone) return new int[0];
    try {
      if (g.machine.disc()) return new int[] {code(g)};
      try (ZipFile z = g.inner == null ? null : new ZipFile(g.path);
          InputStream in = z == null ? new FileInputStream(g.path) : z.getInputStream(z.getEntry(g.inner))) {
        // What some programs put before the game is not of the game: 512 bytes in the Super Nintendo, 16 in the NES.
        int skip = g.machine == Machine.SNES && g.size % 1024 == 512 ? 512 : g.machine == Machine.NES ? 16 : 0;
        byte[] b = new byte[1 << 15], head = new byte[skip];
        new DataInputStream(in).readFully(head);
        CRC32 whole = new CRC32(), bare = new CRC32();
        whole.update(head);
        for (int n; (n = in.read(b)) > 0; ) {
          whole.update(b, 0, n);
          if (skip > 0) bare.update(b, 0, n);
        }
        return skip > 0 ? new int[] {(int) whole.getValue(), (int) bare.getValue()} : new int[] {(int) whole.getValue()};
      }
    } catch (IOException | RuntimeException e) {
      return new int[0];
    }
  }

  /** The code that is printed on the disc: it is also in it, at the beginning. */
  private static int code(Game g) throws IOException {
    int n = Covers.serial(name(g));
    if (n != 0 || g.inner != null) return n;
    for (File f : Disc.files(new String[] {g.discs != null ? g.discs[0] : g.path})) {
      if (f.length() < 1 << 20) continue;
      try (InputStream in = new FileInputStream(f)) {
        byte[] b = new byte[1 << 18];
        for (int part = 0, had = 0; part < 10; part++) {
          int got = in.read(b, had, b.length - had);
          if (got <= 0) break;
          int end = had + got;
          for (int i = 0; i + 12 <= end; i++)
            if (b[i] == 'S' && (b[i + 1] == 'L' || b[i + 1] == 'C') && (b[i + 3] == 'S' || b[i + 3] == 'M') && b[i + 6] >= '0' && b[i + 6] <= '9') {
              n = Covers.serial(new String(b, i, 12, "ISO-8859-1"));
              if (n != 0) return n;
            }
          had = Math.min(16, end);
          System.arraycopy(b, end - had, b, 0, had);
        }
      }
      break;
    }
    return 0;
  }

  // ---- Its picture --------------------------------------------------------------------------------------------------

  private boolean keep(Game g, byte[] b) throws IOException {
    Bitmap s = open(b, LARGE);
    if (s == null) return false;
    Moment.picture(g.box(c), s);
    return true;
  }

  /** No larger than this, and without the empty borders that some have. Null: it is not a picture. */
  static Bitmap open(byte[] b, int large) {
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(b, 0, b.length, o);
    if (o.outWidth < 40 || o.outHeight < 40) return null;
    int n = 1;
    while (Math.max(o.outWidth, o.outHeight) / (n * 2) >= large) n *= 2;
    o = new BitmapFactory.Options();
    o.inSampleSize = n;
    Bitmap s = BitmapFactory.decodeByteArray(b, 0, b.length, o);
    return s == null ? null : fit(s, large);
  }

  static Bitmap fit(Bitmap s, int large) {
    int w = s.getWidth(), h = s.getHeight(), x0 = 0, y0 = 0, x1 = w, y1 = h;
    if (s.hasAlpha()) {
      while (x0 < x1 - 1 && clear(s, x0, y0, 1, y1 - y0)) x0++;
      while (x1 > x0 + 1 && clear(s, x1 - 1, y0, 1, y1 - y0)) x1--;
      while (y0 < y1 - 1 && clear(s, x0, y0, x1 - x0, 1)) y0++;
      while (y1 > y0 + 1 && clear(s, x0, y1 - 1, x1 - x0, 1)) y1--;
    }
    float k = Math.min(1, (float) large / Math.max(x1 - x0, y1 - y0));
    Bitmap o = Bitmap.createBitmap(Math.max(1, Math.round((x1 - x0) * k)), Math.max(1, Math.round((y1 - y0) * k)), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(o);
    c.drawColor(0xff15181e);
    c.drawBitmap(s, new Rect(x0, y0, x1, y1), new Rect(0, 0, o.getWidth(), o.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG));
    return o;
  }

  private static boolean clear(Bitmap b, int x, int y, int w, int h) {
    int[] p = new int[w * h];
    b.getPixels(p, 0, w, x, y, w, h);
    for (int c : p) if (c >>> 24 > 24) return false;
    return true;
  }

  // ---- What he chooses -------------------------------------------------------------------------------------------------

  /** Where the cover that it has came from. Null: it has none of the collection. */
  String now(Game g) {
    String s = p.getString(g.id, "");
    return s.startsWith(HAS) && g.box(c).isFile() ? s.substring(1) : null;
  }

  interface Some {
    void are(List<String> places);
  }

  /** The covers that may be the one of this game. words: what to look for. Null: what its file says. */
  void like(Game g, String words, int most, Some then) {
    work.execute(() -> {
      Set<String> out = new LinkedHashSet<>();
      try {
        if (now(g) != null) out.add(now(g));
        if (words == null) out.addAll(which(g));
        out.remove(null);
        for (String l : lists(g)) for (String s : covers(l).named(words != null ? words : g.free ? g.title : name(g), most).names) out.add(library(l) + "/" + s);
        if (words == null && out.size() < 3 && !g.free) for (String s : covers(lists(g)[0]).named(g.title, most).names) out.add(library(lists(g)[0]) + "/" + s);
      } catch (IOException e) {
        android.util.Log.w("duo", "capa", e);
      }
      List<String> l = new ArrayList<>(out);
      main.post(() -> then.are(l.size() > most ? l.subList(0, most) : l));
    });
  }

  interface Seen {
    /** Null: it did not come. */
    void now(Bitmap b);
  }

  /** The picture of one of them, to be looked at. */
  void see(String place, Seen then) {
    sight.execute(() -> {
      Bitmap b = null;
      try {
        byte[] all = bytes(place);
        if (all != null) b = open(all, LARGE);
      } catch (Throwable e) {
        android.util.Log.w("duo", "capa", e);
      }
      Bitmap done = b;
      main.post(() -> then.now(done));
    });
  }

  /** Where the ones that he looked at stay for a while. */
  private File seen(String place) {
    return new File(c.getCacheDir(), "capas/" + Game.hash(place) + ".png");
  }

  /** From here, when it was already seen. */
  private byte[] bytes(String place) throws Exception {
    File f = seen(place);
    byte[] b = Games.read(f);
    if (b != null) return b;
    b = Posters.cover(place.substring(0, place.indexOf('/')), place.substring(place.indexOf('/') + 1));
    if (b == null) return null;
    File[] old = f.getParentFile().listFiles();
    if (old != null && old.length > 40) for (File x : old) x.delete();
    Moment.bytes(f, b);
    return b;
  }

  /** One of the collection. */
  void choose(Game g, String place, Bitmap b) {
    put(g, b, HAS + place);
  }

  /** One of his. */
  void own(Game g, Bitmap b) {
    put(g, fit(b, LARGE), OWN);
  }

  private void put(Game g, Bitmap b, String mark) {
    work.execute(() -> {
      try {
        Moment.picture(g.box(c), b);
        p.edit().putString(g.id, mark).apply();
      } catch (IOException full) {
        android.util.Log.w("duo", "capa", full);
      }
      told(g.id);
    });
  }

  /** Without a box: the opening screen on the label. */
  void screen(Game g) {
    work.execute(() -> {
      g.box(c).delete();
      p.edit().putString(g.id, OWN).apply();
      told(g.id);
    });
  }

  /** Whether it can choose without the internet. */
  boolean here(Game g) {
    return HERE.contains(g.path);
  }

  /** As if it had just come to the shelf. */
  void again(Game g) {
    g.chosen = false;
    p.edit().remove(g.id).apply();
    work.execute(() -> {
      g.box(c).delete();
      dress(g);
      told(g.id);
    });
    main.postDelayed(() -> look(Collections.singleton(g), true), 200);
  }

  /** While it looks: which one it is at. */
  String how() {
    return T.s("Looking for the covers: {0} of {1}…", Math.min(all, done + 1), all);
  }

  /** How many games have their real cover. */
  int many(List<Game> games) {
    int n = 0;
    for (Game g : games) if (g.box(c).isFile()) n++;
    return n;
  }
}
