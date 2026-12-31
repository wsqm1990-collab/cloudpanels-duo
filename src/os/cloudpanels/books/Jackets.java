package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.util.LruCache;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.ArchiveIndex;

/** The covers: the one that comes in each book; and for a book that has none, one made here, with its name and who wrote it. */
final class Jackets {
  interface Ear {
    /** Something is known of this book that was not. */
    void came(String id);
  }

  private static Jackets one;

  static synchronized Jackets of(Books b) {
    if (one == null) one = new Jackets(b);
    return one;
  }

  /** How wide they are kept. */
  private static final int WIDE = 330;
  private final Books books;
  private final Context app;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final ExecutorService disk = Executors.newSingleThreadExecutor();
  private final LruCache<String, Bitmap> had = new LruCache<String, Bitmap>(7 << 20) {
    protected int sizeOf(String k, Bitmap b) {
      return b.getByteCount();
    }
  };
  // Only on the main thread.
  private final Set<String> asked = new HashSet<>();
  Ear ear;

  private Jackets(Books b) {
    books = b;
    app = b.app;
  }

  private File file(Book b) {
    return new File(books.covers, b.id + ".jpg");
  }

  /** As large as the place where it goes. Null: it is on its way, and the ear will know. */
  Bitmap get(final Book b, final int w, final int h) {
    final String key = b.id + "/" + w;
    Bitmap x = had.get(key);
    if (x != null || w < 1 || h < 1 || !asked.add(key)) return x;
    final boolean own = b.cover;
    final String title = b.title, author = b.author;
    want(key, () -> {
      Bitmap got = own ? load(file(b), w, h) : null;
      if (got == null)
        try {
          got = made(app, title, author, w, h);
        } catch (RuntimeException | OutOfMemoryError e) {
          android.util.Log.w("duo", "capa", e);
        }
      final Bitmap g = got;
      main.post(() -> {
        asked.remove(key);
        if (g == null) return;
        had.put(key, g);
        if (ear != null) ear.came(b.id);
      });
    });
    return null;
  }

  /** The ones that are asked for. When the shelf goes by quickly, only the last ones are still on the screen. */
  private final LinkedHashMap<String, Runnable> wanted = new LinkedHashMap<>();
  private static final int SCREEN = 48;
  private boolean drawing;

  private void want(String key, Runnable r) {
    synchronized (wanted) {
      wanted.put(key, r);
      for (Iterator<String> i = wanted.keySet().iterator(); wanted.size() > SCREEN; ) {
        asked.remove(i.next());
        i.remove();
      }
      if (drawing) return;
      drawing = true;
    }
    disk.execute(this::draw);
  }

  private void draw() {
    while (true) {
      Runnable r;
      synchronized (wanted) {
        Iterator<Runnable> i = wanted.values().iterator();
        if (!i.hasNext()) {
          drawing = false;
          return;
        }
        r = i.next();
        i.remove();
      }
      r.run();
    }
  }

  /** It changed: the ones in the memory are the ones of before. */
  void forget(String id) {
    for (String k : had.snapshot().keySet()) if (k.startsWith(id + "/")) had.remove(k);
  }

  void light() {
    had.evictAll();
  }

  /** It fills its place; when it is of another shape, all of it shows, over its own colours. */
  private static Bitmap load(File f, int w, int h) {
    try {
      byte[] all = Books.read(f);
      Bitmap b = all == null ? null : Pen.small(all, w, h);
      if (b == null) return null;
      Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
      Canvas c = new Canvas(out);
      Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
      float bw = b.getWidth(), bh = b.getHeight(), shape = bw / bh, place = w / (float) h;
      if (shape > place * .8f && shape < place * 1.28f) {
        float k = Math.max(w / bw, h / bh), x = (w - bw * k) / 2, y = (h - bh * k) / 2;
        c.drawBitmap(b, null, new RectF(x, y, x + bw * k, y + bh * k), p);
      } else {
        c.drawColor(dim(average(b)));
        float k = Math.min(w / bw, h / bh), x = (w - bw * k) / 2, y = (h - bh * k) / 2;
        c.drawBitmap(b, null, new RectF(x, y, x + bw * k, y + bh * k), p);
      }
      return out;
    } catch (OutOfMemoryError e) {
      return null;
    }
  }

  private static int average(Bitmap b) {
    long r = 0, g = 0, l = 0;
    int n = 0;
    for (int i = 0; i < 8; i++)
      for (int j = 0; j < 8; j++) {
        int c = b.getPixel(i * (b.getWidth() - 1) / 7, j * (b.getHeight() - 1) / 7);
        r += Color.red(c);
        g += Color.green(c);
        l += Color.blue(c);
        n++;
      }
    return Color.rgb((int) (r / n), (int) (g / n), (int) (l / n));
  }

  private static int dim(int c) {
    return Color.rgb(Color.red(c) * 2 / 5, Color.green(c) * 2 / 5, Color.blue(c) * 2 / 5);
  }

  // ---- For a book without one ---------------------------------------------------------------------------------------------------

  /** The cloth, and what is stamped on it. */
  private static final int[][] CLOTHS = {
    {0xff24425f, 0xfff2e3bd}, {0xff6e2b34, 0xfff5e2c4}, {0xff2e5545, 0xfff3ead0}, {0xff4b3a67, 0xfff0e2f4}, {0xff8a5a24, 0xfffdf1d8}, {0xff20303a, 0xffc5ef62},
    {0xff7c3f58, 0xfffbe7ea}, {0xff3a5f73, 0xffeef5ee}, {0xff5b5a2e, 0xfff8f1d0}, {0xff33414f, 0xfff4c98a}
  };

  static Bitmap made(Context c, String title, String author, int w, int h) {
    Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
    Canvas g = new Canvas(out);
    int[] cloth = CLOTHS[(int) (Long.parseLong(Book.hash(title).substring(0, 8), 16) % CLOTHS.length)];
    g.drawColor(cloth[0]);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Light from above, and the fold beside the spine.
    p.setShader(new LinearGradient(0, 0, w * .4f, h, 0x22ffffff, 0x26000000, Shader.TileMode.CLAMP));
    g.drawRect(0, 0, w, h, p);
    p.setShader(new LinearGradient(0, 0, w * .09f, 0, new int[] {0x30000000, 0x08000000, 0x2affffff, 0x24000000, 0}, new float[] {0, .5f, .62f, .74f, 1}, Shader.TileMode.CLAMP));
    g.drawRect(0, 0, w * .09f, h, p);
    p.setShader(null);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(Math.max(1, w / 130f));
    p.setColor(cloth[1] & 0xffffff | 0x90000000);
    float l = w * .15f, t = w * .075f;
    g.drawRect(l, t, w - t, h - t, p);
    p.setStyle(Paint.Style.FILL);
    TextPaint x = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    x.setColor(cloth[1]);
    x.setTypeface(Pen.face(c, 0, 1));
    int in = (int) (w - t - l - w * .1f);
    StaticLayout s = null;
    for (float size = w * .155f; size > w * .06f; size *= .9f) {
      x.setTextSize(size);
      s = new StaticLayout(title, x, in, Layout.Alignment.ALIGN_CENTER, 1.06f, 0, false);
      float widest = 0;
      for (String word : title.split("\\s+")) widest = Math.max(widest, x.measureText(word));
      if (widest <= in && s.getHeight() <= h * .52f) break;
    }
    g.save();
    float middle = l + (w - t - l) / 2;
    g.translate(middle - in / 2f, Math.max(h * .15f, h * .40f - s.getHeight() / 2f));
    g.clipRect(0, 0, in, h * .60f);
    s.draw(g);
    g.restore();
    p.setColor(cloth[1] & 0xffffff | 0xa0000000);
    g.drawRect(middle - w * .07f, h * .725f, middle + w * .07f, h * .725f + Math.max(1, w / 110f), p);
    if (!author.isEmpty()) {
      TextPaint y = new TextPaint(x);
      y.setTypeface(Pen.face(c, 0, 0));
      y.setTextSize(w * .073f);
      StaticLayout a = new StaticLayout(author, y, in, Layout.Alignment.ALIGN_CENTER, 1.05f, 0, false);
      g.save();
      g.translate(middle - in / 2f, h * .765f);
      g.clipRect(0, 0, in, h * .175f);
      a.draw(g);
      g.restore();
    }
    return out;
  }

  // ---- Looking inside --------------------------------------------------------------------------------------------------------------

  private final LinkedHashMap<String, Book> line = new LinkedHashMap<>();
  private boolean working;
  /** The shelf is on the screen. */
  private volatile boolean open;

  void open(boolean yes) {
    open = yes;
    if (!yes) ear = null;
  }

  private static boolean fresh(Book b) {
    return b.looked < 1 && b.looked > -3 && b.shut.isEmpty() && (b.here() || b.loan != null && b.kind != Kind.PDF);
  }

  /** These first, in this order; then the others. */
  void look(List<Book> first, List<Book> rest) {
    synchronized (line) {
      line.clear();
      for (Book b : first) if (fresh(b)) line.put(b.id, b);
      for (Book b : rest) if (fresh(b)) line.put(b.id, b);
      if (working || line.isEmpty()) return;
      working = true;
    }
    new Thread("capas dos livros") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        int troubles = 0;
        while (true) {
          final Book b;
          synchronized (line) {
            Iterator<Book> i = line.values().iterator();
            if (!i.hasNext() || !open || troubles > 3) {
              working = false;
              return;
            }
            b = i.next();
            i.remove();
          }
          if (!Calm.rest(app, () -> open)) continue;
          if (b.path == null && !os.cloudpanels.reader.Lender.free(app)) continue; // The Wi-Fi is gone, and the chip took its place.
          if (look(b)) troubles = 0;
          else troubles++;
        }
      }
    }.start();
  }

  /** False: the internet did not answer. */
  private boolean look(final Book b) {
    final String path = b.path;
    Volume v = null;
    byte[] face = null;
    Throwable bad = null;
    int kind = b.kind;
    try {
      ArchiveIndex.Source s = path != null ? new ArchiveIndex.Local(new File(path)) : new Reads(b.loan.source(), 5 << 20);
      if (s.size() < 1) throw new IOException("gone");
      if (kind == Kind.PDF) face = Sheets.cover(app, new File(path), WIDE);
      else {
        v = Opening.look(s, b.file);
        if (v != null) face = v.cover();
      }
    } catch (Throwable e) {
      bad = e;
    }
    boolean kept = false;
    if (face != null)
      try {
        kept = keep(face, file(b));
      } catch (Throwable e) {
        kept = false;
      }
    final Volume got = v;
    final Throwable why = bad;
    final boolean has = kept;
    main.post(() -> {
      if (got != null) b.known(got);
      else if (why == null) b.looked = 1;
      else if (Opening.sure(why)) {
        // Now it is known without bringing it: he does not wait for a book that does not open.
        b.shut = String.valueOf(why.getMessage());
        b.looked = 1;
      } else b.looked = Math.min(0, b.looked) - 1;
      if (has) b.cover = true;
      if (got != null || has) forget(b.id);
      books.save(b);
      if (ear != null) ear.came(b.id);
    });
    return why == null || path != null || Opening.sure(why) || "much".equals(why.getMessage());
  }

  private static boolean keep(byte[] face, File to) throws IOException {
    Bitmap b = Pen.small(face, WIDE, WIDE * 3 / 2);
    if (b == null || b.getWidth() < 30 || b.getHeight() < 30) return false;
    float k = Math.min(1, WIDE / (float) b.getWidth());
    int w = Math.max(1, Math.round(b.getWidth() * k)), h = Math.max(1, Math.round(b.getHeight() * k));
    Bitmap s = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); // Out of 16 bits, Android makes darker and greener photos.
    Canvas c = new Canvas(s);
    c.drawColor(0xffffffff);
    c.drawBitmap(b, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
    ByteArrayOutputStream out = new ByteArrayOutputStream(40000);
    s.compress(Bitmap.CompressFormat.JPEG, 86, out);
    return Books.write(to, out.toByteArray());
  }
}
