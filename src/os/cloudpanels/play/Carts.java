package os.cloudpanels.play;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.util.LruCache;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/** The cartridges already painted, and the ones being painted: away from the screen, the last asked for first. */
final class Carts {
  interface Ready {
    void now(Bitmap b);
  }

  private final Context c;
  private final Typeface face;
  private final Handler main = new Handler(Looper.getMainLooper());
  private final LruCache<String, Bitmap> kept =
      new LruCache<String, Bitmap>(9 << 20) {
        protected int sizeOf(String k, Bitmap b) {
          return b.getByteCount();
        }
      };
  private final ThreadPoolExecutor work = new ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, new LinkedBlockingDeque<Runnable>() {
    public boolean offer(Runnable r) {
      return super.offerFirst(r);
    }
  }, r -> new Thread(r, "cartuchos"));

  Carts(Context c, Typeface face) {
    this.c = c.getApplicationContext();
    this.face = face;
  }

  private String key(Game g, int w, int h) {
    return g.id + "/" + w + "/" + h + "/" + g.title;
  }

  /** The one there is. Null: it comes in a moment. bare: told when the game has no picture of its own yet. The files are only looked for here, and not by who draws. */
  Bitmap get(Game g, int w, int h, Ready then, Runnable bare) {
    String k = key(g, w, h);
    Bitmap b = kept.get(k);
    if (b != null) return b;
    work.execute(() -> {
      Bitmap o = kept.get(k);
      if (o == null)
        try {
          android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
          o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
          Bitmap box = cover(g.box(c)), label = box != null ? null : cover(g.cover(c));
          if (box != null) Cart.box(new Canvas(o), w, h, g.machine, box, face);
          else Cart.paint(new Canvas(o), w, h, g.machine, label, g.title, face);
          kept.put(k, o);
          if (box == null && label == null && bare != null) main.post(bare);
        } catch (OutOfMemoryError e) {
          kept.evictAll();
          return;
        }
      Bitmap done = o;
      main.post(() -> then.now(done));
    });
    return null;
  }

  private static Bitmap cover(File f) {
    if (!f.isFile()) return null;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inPreferredConfig = Bitmap.Config.RGB_565;
    return BitmapFactory.decodeFile(f.getPath(), o);
  }

  /** A game begins, and needs the memory more. */
  void light() {
    kept.evictAll();
  }

  /** The label changed. */
  void forget(String id) {
    for (String k : kept.snapshot().keySet()) if (k.startsWith(id + "/")) kept.remove(k);
  }

  void clear() {
    kept.evictAll();
  }
}
