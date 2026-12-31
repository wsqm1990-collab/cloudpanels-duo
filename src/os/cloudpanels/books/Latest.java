package os.cloudpanels.books;

import android.content.*;
import android.graphics.Bitmap;
import java.io.File;
import os.cloudpanels.cloude.*;

/** The book that he was reading, for the first screen: what it is called, how much of it was read, and its cover. */
public final class Latest {
  private Latest() {}

  private static SharedPreferences pref(Context c) {
    return c.getSharedPreferences("livros", Context.MODE_PRIVATE);
  }

  /** b: null when there is none any more. */
  static void is(Context c, Book b) {
    SharedPreferences.Editor e = pref(c).edit();
    if (b == null) e.remove("ultimoId");
    else e.putString("ultimoId", b.id).putString("ultimoTitulo", b.title).putString("ultimoAutor", b.author).putInt("ultimoQuanto", Math.max(1, b.done / 100));
    e.apply();
  }

  public static boolean any(Context c) {
    return !pref(c).getString("ultimoId", "").isEmpty();
  }

  public static String title(Context c) {
    return pref(c).getString("ultimoTitulo", "");
  }

  public static String author(Context c) {
    return pref(c).getString("ultimoAutor", "");
  }

  /** In a hundred. */
  public static int much(Context c) {
    return pref(c).getInt("ultimoQuanto", 0);
  }

  /** How many books came from MEGA to the tablet or to the card, and how much they take. */
  public static long[] kept(Context c) {
    long[] n = {0, 0};
    for (File d : c.getExternalFilesDirs("Livros")) {
      File[] l = d == null ? null : d.listFiles();
      if (l == null) continue;
      for (File f : l)
        if (f.isFile()) {
          n[0]++;
          n[1] += f.length();
        }
    }
    return n;
  }

  /** Its cover; or one made here, for a book without any, and for who has no book yet. */
  public static void cover(final Context c, final Pic to) {
    final boolean any = any(c);
    final File f = new File(new File(c.getFilesDir(), "livros/capas"), pref(c).getString("ultimoId", "") + ".jpg");
    if (any && f.isFile()) {
      to.setTag(null);
      to.load(f, null, 200);
      return;
    }
    final String title = any ? title(c) : T.s("Your books"), author = any ? author(c) : "", key = title + "/" + author;
    if (key.equals(to.getTag())) return;
    to.setTag(key);
    to.drop();
    new Thread("capa feita") {
      public void run() {
        final Bitmap b;
        try {
          b = Jackets.made(c.getApplicationContext(), title, author, 220, 330);
        } catch (RuntimeException | OutOfMemoryError e) {
          return;
        }
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
          if (key.equals(to.getTag())) to.show(b);
        });
      }
    }.start();
  }
}
