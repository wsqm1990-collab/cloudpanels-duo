package os.cloudpanels.reader;

import android.graphics.*;
import java.util.*;

/**
 * A balloon cut out of the page by its own shape, found on the tablet from where the finger touched:
 * its paper spreads until the line around it, and the letters are what is left inside.
 */
final class Balloon {
  /** Where it is, in parts of the page. */
  final RectF at = new RectF();
  /** The shape, over that part. */
  private final Bitmap mask;
  Bitmap pic;
  /** About how tall a letter is, in parts of the height of the page. */
  float letter;

  private Balloon(Bitmap mask) {
    this.mask = mask;
  }

  /** x, y: in parts of the page. Null: there is no balloon there. */
  static Balloon find(Bitmap page, float x, float y) {
    int pw = page.getWidth(), ph = page.getHeight();
    RectF win = new RectF(Math.max(0, x - .36f) * pw, Math.max(0, y - .24f) * ph, Math.min(1, x + .36f) * pw, Math.min(1, y + .24f) * ph);
    if (win.width() < 24 || win.height() < 24) return null;
    float k = Math.min(1, 460f / win.width());
    int w = Math.round(win.width() * k), h = Math.round(win.height() * k);
    Bitmap small = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(small);
    c.drawBitmap(page, new Rect((int) win.left, (int) win.top, (int) win.right, (int) win.bottom), new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
    int[] rgb = new int[w * h];
    small.getPixels(rgb, 0, w, 0, 0, w, h);
    small.recycle();
    int tx = Math.round((x * pw - win.left) * k), ty = Math.round((y * ph - win.top) * k);
    // White paper first; then whatever is under the finger: some balloons are dark, or coloured.
    Balloon b = spread(rgb, w, h, seed(rgb, w, h, tx, ty, 205, 256), w * h);
    if (b == null) b = spread(rgb, w, h, seed(rgb, w, h, tx, ty, 0, 205), w * h);
    if (b == null) return null;
    b.at.set(
        (win.left + b.at.left / k) / pw,
        (win.top + b.at.top / k) / ph,
        (win.left + b.at.right / k) / pw,
        (win.top + b.at.bottom / k) / ph);
    b.letter = b.letter / k / ph;
    return b;
  }

  /** The one that holds this lettering: by its shape, or else a plain box around it. */
  static Balloon of(Bitmap page, Speech s) {
    Balloon b = null;
    try {
      b = find(page, s.text.centerX(), s.text.centerY());
    } catch (RuntimeException | OutOfMemoryError e) {
      // The plain one, then.
    }
    float m = .012f;
    if (b != null && b.at.left <= s.text.left + m && b.at.right >= s.text.right - m && b.at.top <= s.text.top + m && b.at.bottom >= s.text.bottom - m) return b;
    float pw = page.getWidth() * s.at.width(), ph = page.getHeight() * s.at.height(), k = 220 / Math.max(1, Math.max(pw, ph));
    int w = Math.max(8, Math.round(pw * k)), h = Math.max(8, Math.round(ph * k));
    Bitmap mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    float r = Math.min(w, h) * .16f;
    new Canvas(mask).drawRoundRect(new RectF(0, 0, w, h), r, r, new Paint(Paint.ANTI_ALIAS_FLAG));
    b = new Balloon(mask);
    b.at.set(s.at);
    b.letter = s.letter;
    return b;
  }

  private static int light(int c) {
    return ((c >> 16 & 255) * 77 + (c >> 8 & 255) * 151 + (c & 255) * 28) >> 8;
  }

  /** From the finger, the nearest bit of paper so light: it may have come down on a letter. */
  private static int seed(int[] rgb, int w, int h, int tx, int ty, int from, int to) {
    int seed = -1, best = Integer.MAX_VALUE;
    for (int r = 0; r < 16 && seed < 0; r++)
      for (int dy = -r; dy <= r; dy++)
        for (int dx = -r; dx <= r; dx++) {
          if (Math.max(Math.abs(dx), Math.abs(dy)) != r) continue;
          int x = tx + dx, y = ty + dy, d = dx * dx + dy * dy;
          if (x < 2 || y < 2 || x >= w - 2 || y >= h - 2 || d >= best) continue;
          int here = light(rgb[y * w + x]), off = 0;
          if (here < from || here >= to) continue;
          // Paper is the same all around.
          for (int j = -1; j <= 1; j++) for (int i = -1; i <= 1; i++) off = Math.max(off, Math.abs(light(rgb[(y + j) * w + x + i]) - here));
          if (off > 22) continue;
          best = d;
          seed = y * w + x;
        }
    return seed;
  }

  private static Balloon spread(int[] rgb, int w, int h, int seed, int room) {
    if (seed < 0) return null;
    int s = rgb[seed], sr = s >> 16 & 255, sg = s >> 8 & 255, sb = s & 255;
    byte[] in = new byte[w * h];
    int[] line = new int[w * h];
    int head = 0, tail = 0, l = w, t = h, r = 0, b = 0;
    line[tail++] = seed;
    in[seed] = 1;
    while (head < tail) {
      int i = line[head++], x = i % w, y = i / w;
      // It reaches the edge of what was looked at: it is the page, not a balloon.
      if (x == 0 || y == 0 || x == w - 1 || y == h - 1) return null;
      if (x < l) l = x;
      if (x > r) r = x;
      if (y < t) t = y;
      if (y > b) b = y;
      for (int n = 0; n < 4; n++) {
        int j = i + (n == 0 ? 1 : n == 1 ? -1 : n == 2 ? w : -w), q = rgb[j];
        if (in[j] != 0) continue;
        int dr = Math.abs((q >> 16 & 255) - sr), dg = Math.abs((q >> 8 & 255) - sg), db = Math.abs((q & 255) - sb);
        if (dr > 46 || dg > 46 || db > 52 || dr + dg + db > 108) continue;
        in[j] = 1;
        line[tail++] = j;
      }
    }
    int bw = r - l + 1, bh = b - t + 1, area = tail;
    if (bw < 22 || bh < 14 || area < 380 || area < bw * bh * .3f || area > room * .72f) return null;
    // From outside inwards: what can not be reached is inside, the letters.
    int ow = bw + 6, oh = bh + 6;
    byte[] out = new byte[ow * oh];
    int[] far = new int[ow * oh];
    head = tail = 0;
    far[tail++] = 0;
    out[0] = 1;
    while (head < tail) {
      int i = far[head++], x = i % ow, y = i / ow;
      for (int n = 0; n < 4; n++) {
        int nx = x + (n == 0 ? 1 : n == 1 ? -1 : 0), ny = y + (n == 2 ? 1 : n == 3 ? -1 : 0);
        if (nx < 0 || ny < 0 || nx >= ow || ny >= oh) continue;
        int j = ny * ow + nx, px = nx - 3 + l, py = ny - 3 + t;
        if (out[j] != 0 || px >= 0 && py >= 0 && px < w && py < h && in[py * w + px] != 0) continue;
        out[j] = 1;
        far[tail++] = j;
      }
    }
    int inside = ow * oh - tail, marks = inside - area;
    if (marks < area * .012f || marks > area * 1.5f) return null; // Nothing written, or a drawing.
    // Neither white nor black: it takes more writing to tell it from a face or a wall.
    int tone = light(s);
    float letter = letters(in, out, w, l, t, ow, oh, tone > 205 || tone < 70 ? 2 : 5);
    if (letter <= 0) return null;
    // The line around it comes along: three more pixels, softly.
    int[] alpha = new int[ow * oh];
    for (int y = 0; y < oh; y++)
      for (int x = 0; x < ow; x++) {
        boolean near = false;
        for (int j = -2; j <= 2 && !near; j++)
          for (int i = -2; i <= 2 && !near; i++) {
            int nx = x + i, ny = y + j;
            near = nx >= 0 && ny >= 0 && nx < ow && ny < oh && out[ny * ow + nx] == 0;
          }
        alpha[y * ow + x] = near ? 0xffffffff : 0;
      }
    Bitmap m = Bitmap.createBitmap(alpha, ow, oh, Bitmap.Config.ARGB_8888);
    Balloon x = new Balloon(m);
    x.at.set(l - 3, t - 3, l - 3 + ow, t - 3 + oh);
    x.letter = letter;
    return x;
  }

  /** The usual height of the marks inside; zero when they do not look like writing. */
  private static float letters(byte[] in, byte[] out, int w, int l, int t, int ow, int oh, int least) {
    byte[] seen = new byte[ow * oh];
    int[] line = new int[ow * oh];
    List<Integer> tall = new ArrayList<>();
    for (int s = 0; s < ow * oh; s++) {
      if (seen[s] != 0 || out[s] != 0 || paper(in, w, l, t, ow, s)) continue;
      int head = 0, tail = 0, top = oh, low = 0;
      line[tail++] = s;
      seen[s] = 1;
      while (head < tail) {
        int i = line[head++], x = i % ow, y = i / ow;
        top = Math.min(top, y);
        low = Math.max(low, y);
        for (int n = 0; n < 4; n++) {
          int nx = x + (n == 0 ? 1 : n == 1 ? -1 : 0), ny = y + (n == 2 ? 1 : n == 3 ? -1 : 0);
          if (nx < 0 || ny < 0 || nx >= ow || ny >= oh) continue;
          int j = ny * ow + nx;
          if (seen[j] != 0 || out[j] != 0 || paper(in, w, l, t, ow, j)) continue;
          seen[j] = 1;
          line[tail++] = j;
        }
      }
      if (tail >= 4 && low - top >= 2) tall.add(low - top + 1);
    }
    if (tall.size() < least) return 0;
    Collections.sort(tall);
    float m = tall.get(tall.size() / 2);
    return m > oh * .8f ? 0 : m;
  }

  private static boolean paper(byte[] in, int w, int l, int t, int ow, int i) {
    int x = i % ow - 3 + l, y = i / ow - 3 + t;
    return x >= 0 && y >= 0 && x < w && y * w + x < in.length && in[y * w + x] != 0;
  }

  /** Puts the picture inside the shape. part: the same part of the page, at any size. */
  void fill(Bitmap from, Rect part, int width) {
    int h = Math.max(1, Math.round(width * part.height() / (float) Math.max(1, part.width())));
    Bitmap b = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    Rect all = new Rect(0, 0, width, h);
    Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    c.drawBitmap(from, part, all, p);
    p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
    c.drawBitmap(mask, null, all, p);
    pic = b;
  }

  /** The plain margins around a page, black or white, in parts of it. The whole page when there are none. */
  static RectF bare(Bitmap page) {
    RectF hit = cuts.get(page);
    if (hit != null) return hit;
    float k = Math.min(1, 220f / Math.max(page.getWidth(), page.getHeight()));
    int w = Math.max(8, Math.round(page.getWidth() * k)), h = Math.max(8, Math.round(page.getHeight() * k));
    Bitmap s = Bitmap.createScaledBitmap(page, w, h, true);
    int[] rgb = new int[w * h];
    s.getPixels(rgb, 0, w, 0, 0, w, h);
    if (s != page) s.recycle();
    int l = 0, t = 0, r = w, b = h;
    while (t < h / 5 && plain(rgb, w, 0, w, t, true)) t++;
    while (b > h * 4 / 5 && plain(rgb, w, 0, w, b - 1, true)) b--;
    while (l < w / 5 && plain(rgb, w, t, b, l, false)) l++;
    while (r > w * 4 / 5 && plain(rgb, w, t, b, r - 1, false)) r--;
    RectF cut = new RectF(Math.max(0, l - 1) / (float) w, Math.max(0, t - 1) / (float) h, Math.min(w, r + 1) / (float) w, Math.min(h, b + 1) / (float) h);
    if (cut.width() > .985f && cut.height() > .985f) cut.set(0, 0, 1, 1);
    cuts.put(page, cut);
    return cut;
  }

  private static final Map<Bitmap, RectF> cuts = new WeakHashMap<>();

  /** A line of paper: all near black or all near white, but for a few specks. */
  private static boolean plain(int[] rgb, int w, int from, int to, int at, boolean across) {
    int white = 0, black = 0;
    for (int i = from; i < to; i++) {
      int v = light(rgb[across ? at * w + i : i * w + at]);
      if (v > 232) white++;
      if (v < 24) black++;
    }
    return Math.max(white, black) >= (to - from) * .97f;
  }
}
