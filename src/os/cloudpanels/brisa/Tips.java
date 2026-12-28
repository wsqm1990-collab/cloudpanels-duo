package os.cloudpanels.brisa;

import android.content.Context;
import android.graphics.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * Shapes and papers that came from a picture. Each one is a small file; the engine has room for some at a time,
 * and the ones being used are put there.
 */
final class Tips {
  static final int SIDE = 256;
  /** The first ones are for the hand; the last ones for the pictures of the library, which are made apart. */
  private static final int HAND = 9, ROOM = 12;
  private static final String[][] held = new String[2][ROOM];
  private static final int[][] when = new int[2][ROOM];
  private static int clock;
  private static File folder;

  private Tips() {}

  static synchronized void home(Context c) {
    if (folder != null) return;
    folder = new File(c.getFilesDir(), "pinceis");
    folder.mkdirs();
  }

  /** Its number for the engine. 0, the plain one, when it is no longer here. */
  static synchronized int place(boolean grain, String id, boolean look) {
    int g = grain ? 1 : 0, from = look ? HAND : 0, to = look ? ROOM : HAND, oldest = from;
    int first = grain ? Shelf.GRAINS.length : Shelf.SHAPES.length;
    for (int i = from; i < to; i++) {
      if (id.equals(held[g][i])) {
        when[g][i] = ++clock;
        return first + i;
      }
      if (when[g][i] < when[g][oldest]) oldest = i;
    }
    byte[] px = read(id);
    if (px == null || !Engine.tip(grain, oldest, px)) return 0;
    held[g][oldest] = id;
    when[g][oldest] = ++clock;
    return first + oldest;
  }

  static byte[] read(String id) {
    if (folder == null || !id.matches("[0-9a-f]{16}")) return null;
    byte[] px = new byte[SIDE * SIDE];
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(new FileInputStream(new File(folder, id)))))) {
      in.readFully(px);
      return px;
    } catch (IOException e) {
      return null;
    }
  }

  static String keep(byte[] px) throws IOException {
    CRC32 a = new CRC32();
    a.update(px);
    Adler32 b = new Adler32();
    b.update(px);
    String id = String.format(Locale.US, "%08x%08x", a.getValue(), b.getValue());
    File f = new File(folder, id), t = new File(folder, id + ".novo");
    if (f.isFile()) return id;
    try (OutputStream o = new GZIPOutputStream(new FileOutputStream(t))) {
      o.write(px);
    }
    if (!t.renameTo(f)) throw new IOException();
    return id;
  }

  /** Only what some brush still uses stays. */
  static void clean(List<Brush> mine) {
    if (folder == null) return;
    Set<String> used = new HashSet<>();
    for (Brush b : mine) {
      if (b.tip != null) used.add(b.tip);
      if (b.paper != null) used.add(b.paper);
    }
    File[] all = folder.listFiles();
    if (all != null) for (File f : all) if (!used.contains(f.getName())) f.delete();
  }

  /**
   * How dark each point is. A shape is seen whole, in the middle of a square; a paper fills it. The ink is what is
   * not the colour of the corners, or what is not transparent.
   */
  static byte[] of(Bitmap b, boolean grain, boolean light, boolean dark) {
    Bitmap q = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
    float s = grain ? 0 : Math.min((SIDE - 2f) / b.getWidth(), (SIDE - 2f) / b.getHeight());
    RectF to = grain ? new RectF(0, 0, SIDE, SIDE) : new RectF((SIDE - b.getWidth() * s) / 2, (SIDE - b.getHeight() * s) / 2, (SIDE + b.getWidth() * s) / 2, (SIDE + b.getHeight() * s) / 2);
    Bitmap half = b;
    // By halves, so that a large picture does not lose its fine lines at once.
    while (half.getWidth() > 2 * to.width() && half.getHeight() > 2 * to.height()) {
      Bitmap h = Bitmap.createScaledBitmap(half, half.getWidth() / 2, half.getHeight() / 2, true);
      if (half != b && h != half) half.recycle();
      half = h;
    }
    new Canvas(q).drawBitmap(half, null, to, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
    if (half != b) half.recycle();
    int[] px = new int[SIDE * SIDE];
    q.getPixels(px, 0, SIDE, 0, 0, SIDE, SIDE);
    q.recycle();
    int l = Math.max(0, (int) to.left + 1), t = Math.max(0, (int) to.top + 1), r = Math.min(SIDE - 1, (int) to.right - 2), d = Math.min(SIDE - 1, (int) to.bottom - 2);
    int[] corners = {px[t * SIDE + l], px[t * SIDE + r], px[d * SIDE + l], px[d * SIDE + r]};
    int clear = 0, bright = 0;
    for (int c : corners) {
      if (c >>> 24 < 40) clear++;
      bright += lum(c);
    }
    boolean alpha = !grain && clear >= 2 && !light && !dark, turn = dark || !light && !alpha && !grain && bright > 4 * 128;
    byte[] out = new byte[SIDE * SIDE];
    for (int i = 0; i < px.length; i++) {
      int a = px[i] >>> 24, v = lum(px[i]);
      out[i] = (byte) (alpha ? a : (turn ? 255 - v : v) * a / 255);
    }
    return out;
  }

  private static int lum(int c) {
    return ((c >> 16 & 255) * 77 + (c >> 8 & 255) * 151 + (c & 255) * 28) >> 8;
  }
}
