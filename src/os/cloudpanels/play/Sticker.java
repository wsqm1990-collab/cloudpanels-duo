package os.cloudpanels.play;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.*;

/** The drawings of the buttons that are his own: cut out of one of his drawings, or of any picture, with a white edge around, as a sticker. */
final class Sticker {
  static final int SIDE = 156;
  private static final int EDGE = 5, WORK = 340;

  private Sticker() {}

  static File folder(Context c) {
    return new File(c.getFilesDir(), "sinais");
  }

  /** All of his, the last one first. */
  static List<String> all(Context c) {
    File[] f = folder(c).listFiles((d, n) -> n.endsWith(".png"));
    List<String> l = new ArrayList<>();
    if (f == null) return l;
    final Map<String, Long> when = new HashMap<>();
    for (File x : f) {
      String s = Dress.OWN + x.getName().substring(0, x.getName().length() - 4);
      l.add(s);
      when.put(s, x.lastModified());
    }
    Collections.sort(l, (x, y) -> Long.compare(when.get(y), when.get(x)));
    return l;
  }

  /** What it is called from now on. Null: there is nothing in the picture to cut out. Not on the main thread. */
  static String keep(Context c, Bitmap b) throws IOException {
    Bitmap o = cut(b);
    if (o == null) return null;
    File d = folder(c);
    if (!d.isDirectory() && !d.mkdirs()) throw new IOException("sinais");
    String s = Dress.OWN + Long.toString(System.currentTimeMillis(), 36);
    File to = Signs.file(d, s), part = new File(to + ".parte");
    try (FileOutputStream f = new FileOutputStream(part)) {
      if (!o.compress(Bitmap.CompressFormat.PNG, 100, f)) throw new IOException("png");
      f.getFD().sync();
    }
    if (!part.renameTo(to)) {
      part.delete();
      throw new IOException("sinais");
    }
    return s;
  }

  // ---- The scissors -------------------------------------------------------------------------------------------

  private static Bitmap cut(Bitmap b) {
    float k = Math.min(1, WORK / (float) Math.max(b.getWidth(), b.getHeight()));
    int w = Math.max(1, Math.round(b.getWidth() * k)), h = Math.max(1, Math.round(b.getHeight() * k));
    Bitmap s = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    new Canvas(s).drawBitmap(b, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
    int[] px = new int[w * h];
    s.getPixels(px, 0, w, 0, 0, w, h);
    int[] in = Scissors.pieces(px, w, h);
    if (in == null) return null;
    s.setPixels(px, 0, w, 0, 0, w, h);
    int bw = in[2] - in[0], bh = in[3] - in[1];
    float room = SIDE - 2 * EDGE - 2, z = room / Math.max(bw, bh), x = (SIDE - bw * z) / 2, y = (SIDE - bh * z) / 2;
    Bitmap o = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
    new Canvas(o).drawBitmap(s, new Rect(in[0], in[1], in[2], in[3]), new RectF(x, y, x + bw * z, y + bh * z), new Paint(Paint.FILTER_BITMAP_FLAG));
    int[] q = new int[SIDE * SIDE];
    o.getPixels(q, 0, SIDE, 0, 0, SIDE, SIDE);
    o.setPixels(Scissors.edged(q, SIDE, EDGE), 0, SIDE, 0, 0, SIDE, SIDE);
    return o;
  }
}
