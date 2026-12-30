package os.cloudpanels.brisa;

import android.content.Context;
import android.graphics.Bitmap;
import java.io.File;
import java.util.*;

/** The drawings of the gallery for the other parts of the app: only to be looked at. */
public final class Print {
  private Print() {}

  /** The last one that he changed, first. Not on the main thread. */
  public static List<File> all(Context c) {
    File[] f = new File(c.getFilesDir(), "desenhos").listFiles((d, n) -> n.endsWith(Work.EXT));
    List<File> l = new ArrayList<>();
    if (f == null) return l;
    final Map<File, Long> when = new HashMap<>();
    for (File x : f) when.put(x, x.lastModified());
    Collections.addAll(l, f);
    Collections.sort(l, (x, y) -> Long.compare(when.get(y), when.get(x)));
    return l;
  }

  /** Small, with nothing where there is no paper. Null: it does not open. Not on the main thread. */
  public static Bitmap small(File f) {
    try {
      return Work.look(f, 224);
    } catch (Exception | OutOfMemoryError e) {
      return null;
    }
  }
}
