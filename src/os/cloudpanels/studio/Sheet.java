package os.cloudpanels.studio;

import android.content.*;
import android.graphics.*;
import android.net.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

final class Sheet {
  static final int M = 1024 * 1024;
  static final long heap = Runtime.getRuntime().maxMemory();
  final int w, h, max = heap < 52 * M ? 3 : 5;
  File file;
  String title;
  boolean paper = true;
  int at, version = 0, saved = -1, memory;
  ArrayList<L> layers = new ArrayList<>();
  static final String EXT = ".cpstudio";

  static void ok(boolean x) throws IOException {
    if (!x) throw new IOException("Arquivo inválido ou muito grande");
  }

  static boolean size(int w, int h) {
    return w >= 48 && h >= 48 && w <= 1600 && h <= 1600 && w * h <= M;
  }

  static Bitmap blank(int a, int b) {
    Bitmap m = Bitmap.createBitmap(a, b, Bitmap.Config.ARGB_8888);
    m.setDensity(0);
    return m;
  }

  static final class L {
    final Bitmap b;
    String name;
    int alpha = 255;
    boolean on = true;
    String key;

    L(Bitmap image, String n) {
      b = image;
      b.setDensity(0);
      if (b.getConfig() == Bitmap.Config.ARGB_8888) b.setHasAlpha(true);
      name = n;
      mark();
    }

    void mark() {
      key = UUID.randomUUID().toString() + ".png";
    }
  }

  Sheet(File folder, int x, int y, String n) {
    if (!size(x, y)) throw new IllegalArgumentException();
    w = x;
    h = y;
    title = n;
    file = new File(folder, UUID.randomUUID() + EXT);
  }

  void init() {
    layers.add(new L(blank(w, h), "Camada 1"));
  }

  L now() {
    return layers.get(at);
  }

  void render(Canvas c) {
    if (paper) c.drawColor(Color.WHITE);
    Paint p = new Paint(3);
    for (L l : layers)
      if (l.on) {
        p.setAlpha(l.alpha);
        c.drawBitmap(l.b, 0, 0, p);
      }
  }

  int pick(int x, int y) {
    Bitmap b = blank(1, 1);
    Canvas c = new Canvas(b);
    c.translate(-x, -y);
    render(c);
    int v = b.getPixel(0, 0);
    b.recycle();
    return v;
  }

  Bitmap flatten(int edge) {
    float s = Math.min(1f, edge / (float) Math.max(w, h));
    Bitmap b = blank(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
    Canvas c = new Canvas(b);
    c.scale(s, s);
    render(c);
    return b;
  }

  interface Op {
    void swap();

    int cost();
  }

  final LinkedList<Op> back = new LinkedList<>(), forward = new LinkedList<>();

  void reset() {
    back.clear();
    forward.clear();
    memory = 0;
  }

  void reserve(int bytes) {
    while (!back.isEmpty() && (memory + bytes > (max == 3 ? 4 : 7) * M || back.size() >= 36))
      memory -= back.removeFirst().cost();
  }

  void record(Op op) {
    for (Op o : forward) memory -= o.cost();
    forward.clear();
    reserve(op.cost());
    back.addLast(op);
    memory += op.cost();
    version++;
  }

  void step(boolean undo) {
    LinkedList<Op> src = undo ? back : forward, dst = undo ? forward : back;
    if (src.isEmpty()) return;
    Op k = src.removeLast();
    k.swap();
    dst.addLast(k);
    version++;
  }

  // A touched tile is saved once. Undo and redo reuse the same storage.
  final class Patch implements Op {
    final L l = now();
    final int cols = (w + 63) / 64;
    final int[][] buf = new int[cols * ((h + 63) / 64)][];
    int count = 0;

    public int cost() {
      return count + buf.length * 8 + 128;
    }

    void cover(Rect r) {
      for (int y = Math.max(0, r.top) / 64 * 64; y < Math.min(h, r.bottom); y += 64)
        for (int x = Math.max(0, r.left) / 64 * 64; x < Math.min(w, r.right); x += 64) {
          int i = (y / 64) * cols + x / 64;
          if (buf[i] != null) continue;
          int a = Math.min(w - x, 64), b = Math.min(h - y, 64);
          count += a * b * 4;
          reserve(count);
          buf[i] = new int[a * b];
          l.b.getPixels(buf[i], 0, a, x, y, a, b);
        }
    }

    void commit() {
      if (count > 0) {
        l.mark();
        record(this);
      }
    }

    public void swap() {
      int[] t = new int[4096];
      for (int i = 0; i < buf.length; i++)
        if (buf[i] != null) {
          int x = i % cols * 64,
              y = i / cols * 64,
              a = Math.min(w - x, 64),
              b = Math.min(h - y, 64);
          l.b.getPixels(t, 0, a, x, y, a, b);
          l.b.setPixels(buf[i], 0, a, x, y, a, b);
          System.arraycopy(t, 0, buf[i], 0, a * b);
        }
      l.mark();
      at = layers.indexOf(l);
    }
  }

  final class Layout implements Op {
    ArrayList<L> refs;
    int active;
    boolean bg;
    int[] alpha;
    String[] names;
    boolean[] show;
    int charge;

    Layout(boolean hold) {
      charge = 1024 + (hold ? w * h * 4 : 0);
      snapshot();
    }

    void snapshot() {
      active = at;
      bg = paper;
      refs = new ArrayList<>(layers);
      alpha = new int[max];
      names = new String[max];
      show = new boolean[max];
      int i = 0;
      for (L l : refs) {
        alpha[i] = l.alpha;
        names[i] = l.name;
        show[i++] = l.on;
      }
    }

    public int cost() {
      return charge;
    }

    public void swap() {
      Layout t = new Layout(false);
      layers = refs;
      at = active;
      paper = bg;
      int i = 0;
      for (L l : refs) {
        l.alpha = alpha[i];
        l.name = names[i];
        l.on = show[i++];
      }
      refs = t.refs;
      active = t.active;
      bg = t.bg;
      alpha = t.alpha;
      names = t.names;
      show = t.show;
    }
  }

  void add(Bitmap b, String name) {
    if (layers.size() >= max) return;
    Layout p = new Layout(true);
    layers.add(++at, new L(b, name));
    record(p);
  }

  void remove() {
    if (layers.size() < 2) return;
    Layout p = new Layout(true);
    layers.remove(at);
    at = Math.min(at, layers.size() - 1);
    record(p);
  }

  void shift(int delta) {
    int to = at + delta;
    if (to < 0 || to >= layers.size()) return;
    Layout p = new Layout(false);
    Collections.swap(layers, at, to);
    at = to;
    record(p);
  }

  void clear() {
    Patch p = new Patch();
    p.cover(new Rect(0, 0, w, h));
    now().b.eraseColor(0);
    p.commit();
  }

  // Four-neighbour flood fill can use all visible layers as the boundary.
  boolean fill(int x, int y, int ink, int tolerance, boolean all) {
    if (x < 0 || x >= w || y < 0 || y >= h) return false;
    Bitmap dst = now().b, b = all ? flatten(1600) : dst;
    int old = b.getPixel(x, y);
    if (!all && old == ink) return false;
    int[] a = new int[w * h];
    b.getPixels(a, 0, w, 0, 0, w, h);
    if (all) b.recycle();
    BitSet marked = new BitSet(w * h);
    int[] q = new int[w * h];
    int n = 1;
    q[0] = y * w + x;
    marked.set(q[0]);
    int left = x, top = y, right = x, bottom = y;
    for (int j = 0; j < n; j++) {
      int pos = q[j], u = pos % w, v = pos / w;
      left = Math.min(u, left);
      right = Math.max(u, right);
      top = Math.min(v, top);
      bottom = Math.max(v, bottom);
      for (int d = 0; d < 4; d++) {
        if (d == 0 && u == 0 || d == 1 && u == w - 1) continue;
        int k = pos + (d == 0 ? -1 : d == 1 ? 1 : d == 2 ? -w : w);
        if (k < 0 || k >= a.length || marked.get(k)) continue;
        int col = a[k];
        if (Math.abs((old >>> 24) - (col >>> 24)) <= tolerance
            && Math.abs((old & 255) - (col & 255)) <= tolerance
            && Math.abs(((old >> 8) & 255) - ((col >> 8) & 255)) <= tolerance
            && Math.abs(((old >> 16) & 255) - ((col >> 16) & 255)) <= tolerance) {
          marked.set(k);
          q[n++] = k;
        }
      }
    }
    if (all) dst.getPixels(a, 0, w, 0, 0, w, h);
    for (int i = 0; i < n; i++) a[q[i]] = ink;
    Patch p = new Patch();
    p.cover(new Rect(left, top, right + 1, bottom + 1));
    dst.setPixels(a, 0, w, 0, 0, w, h);
    p.commit();
    return true;
  }

  static void copy(InputStream in, OutputStream out, int bound) throws IOException {
    byte[] buf = new byte[32768];
    int len;
    while ((len = in.read(buf)) != -1) {
      bound -= len;
      ok(bound >= 0);
      out.write(buf, 0, len);
    }
  }

  static Bitmap asset(Context ctx, String name, int sub) throws IOException {
    try (InputStream in = ctx.getAssets().open(name + ".png")) {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inSampleSize = sub;
      o.inMutable = true;
      o.inPreferredConfig = Bitmap.Config.ARGB_8888;
      Bitmap b = BitmapFactory.decodeStream(in, null, o);
      ok(b != null);
      b.setDensity(0);
      return b;
    }
  }

  static Bitmap fox(Context ctx, int sub) throws Exception {
    Bitmap b = asset(ctx, "brisa0", sub);
    Canvas c = new Canvas(b);
    for (int i = 1; i <= 2; i++) {
      Bitmap l = asset(ctx, "brisa" + i, sub);
      c.drawBitmap(l, 0, 0, null);
      l.recycle();
    }
    return b;
  }

  static Sheet demo(Context c, File root) throws Exception {
    Sheet s = new Sheet(root, 768, 768, "Brisa");
    s.layers.add(new L(asset(c, "brisa0", 1), "Cenário"));
    s.layers.add(new L(asset(c, "brisa1", 1), "Cores"));
    if (s.max > 3) s.layers.add(new L(blank(768, 768), "Meus traços"));
    s.layers.add(new L(asset(c, "brisa2", 1), "Contorno"));
    s.at = s.layers.size() - 2;
    return s;
  }

  static Bitmap photo(Context context, Uri uri, int w, int h) throws Exception {
    ContentResolver resolver = context.getContentResolver();
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    try (InputStream s = resolver.openInputStream(uri)) {
      BitmapFactory.decodeStream(s, null, o);
    }
    ok(o.outHeight > 0 && o.outWidth > 0 && o.outWidth <= 20000 && o.outHeight <= 20000);
    o.inJustDecodeBounds = false;
    o.inSampleSize = 1;
    while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1650) o.inSampleSize *= 2;
    Bitmap b;
    try (InputStream s = resolver.openInputStream(uri)) {
      b = BitmapFactory.decodeStream(s, null, o);
    }
    ok(b != null);
    Bitmap out = blank(w, h);
    float r = Math.min((float) w / b.getWidth(), (float) h / b.getHeight());
    float x = (w - b.getWidth() * r) / 2f, y = (h - b.getHeight() * r) / 2f;
    new Canvas(out)
        .drawBitmap(b, null, new RectF(x, y, w - x, h - y), new Paint(Paint.FILTER_BITMAP_FLAG));
    b.recycle();
    return out;
  }

  // Saved artwork is a ZIP of named PNG layers, a preview and a JSON manifest.
  static JSONObject metadata(ZipFile z) throws Exception {
    ByteArrayOutputStream buf = new ByteArrayOutputStream();
    ZipEntry e = z.getEntry("project.json");
    ok(e != null);
    try (InputStream in = z.getInputStream(e)) {
      copy(in, buf, 32768);
    }
    JSONObject j = new JSONObject(buf.toString("UTF-8"));
    ok(
        "CPS/1".equals(j.optString("format"))
            && j.getString("name").length() <= 80
            && size(j.getInt("w"), j.getInt("h")));
    return j;
  }

  static Bitmap decode(ZipFile z, String n, int w, int h) throws IOException {
    ZipEntry e = z.getEntry(n);
    ok(e != null && e.getSize() <= 6 * M && e.getSize() > 0);
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    try (InputStream in = z.getInputStream(e)) {
      BitmapFactory.decodeStream(in, null, o);
    }
    ok(
        o.outWidth > 0
            && o.outHeight > 0
            && (w == 0
                ? (o.outWidth <= 224 && o.outHeight <= 224)
                : (w == o.outWidth && h == o.outHeight)));
    o.inJustDecodeBounds = false;
    o.inMutable = true;
    o.inPreferredConfig = Bitmap.Config.ARGB_8888;
    try (InputStream in = z.getInputStream(e)) {
      Bitmap b = BitmapFactory.decodeStream(in, null, o);
      ok(b != null);
      b.setDensity(0);
      return b;
    }
  }

  static class Thumb {
    Bitmap art;
    String name, spec;

    Thumb(File f) throws Exception {
      try (ZipFile z = new ZipFile(f)) {
        JSONObject o = metadata(z);
        name = o.getString("name");
        spec = o.getInt("w") + " × " + o.getInt("h");
        art = decode(z, "preview.png", 0, 0);
      }
    }
  }

  HashSet<String> cached = new HashSet<>();

  static Sheet read(File folder, File f, boolean duplicate) throws Exception {
    ok(f.length() <= 34 * M);
    try (ZipFile z = new ZipFile(f)) {
      JSONObject o = metadata(z);
      Sheet d = new Sheet(folder, o.getInt("w"), o.getInt("h"), o.getString("name"));
      d.paper = o.getBoolean("paper");
      d.at = o.getInt("active");
      JSONArray rows = o.getJSONArray("layers");
      ok(rows.length() > 0 && rows.length() <= d.max && d.at >= 0 && d.at < rows.length());
      for (int i = 0; i < rows.length(); i++) {
        JSONObject r = rows.getJSONObject(i);
        String k = r.getString("png");
        ok(
            k.matches("[0-9a-f-]{36}[.]png")
                && !d.cached.contains(k)
                && r.getString("name").length() <= 50);
        L layer = new L(decode(z, k, d.w, d.h), r.getString("name"));
        layer.on = r.getBoolean("on");
        layer.alpha = r.getInt("opacity");
        ok(layer.alpha >= 0 && layer.alpha <= 255);
        layer.key = k;
        d.layers.add(layer);
        d.cached.add(k);
      }
      if (duplicate) d.cached.clear();
      else {
        d.file = f;
        d.saved = 0;
      }
      return d;
    }
  }

  // Capture dirty layers on the UI thread. Compress off-thread, then replace the
  // old project with one same-directory rename. Later strokes get fresh keys.
  final class Save {
    String meta;
    final int ver = version;
    Bitmap cover;
    Map<String, Bitmap> images = new LinkedHashMap<>();

    Save() throws Exception {
      JSONObject o =
          new JSONObject()
              .put("name", title)
              .put("w", w)
              .put("h", h)
              .put("active", at)
              .put("paper", paper)
              .put("format", "CPS/1");
      JSONArray a = new JSONArray();
      for (L l : layers) {
        a.put(
            new JSONObject()
                .put("name", l.name)
                .put("opacity", l.alpha)
                .put("on", l.on)
                .put("png", l.key));
        images.put(
            l.key,
            cached.contains(l.key) && file.exists()
                ? null
                : l.b.copy(Bitmap.Config.ARGB_8888, false));
      }
      meta = o.put("layers", a).toString();
      cover = flatten(224);
    }

    void confirm() {
      cached = new HashSet<>(images.keySet());
      saved = ver;
    }

    void write() throws Exception {
      File tmp = new File(file + ".tmp");
      try {
        try (FileOutputStream os = new FileOutputStream(tmp);
            ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(os, 32768));
            ZipFile old = file.exists() ? new ZipFile(file) : null) {
          z.setLevel(0);
          z.putNextEntry(new ZipEntry("project.json"));
          z.write(meta.getBytes("UTF-8"));
          z.closeEntry();
          z.putNextEntry(new ZipEntry("preview.png"));
          ok(cover.compress(Bitmap.CompressFormat.PNG, 100, z));
          z.closeEntry();
          for (String k : images.keySet()) {
            z.putNextEntry(new ZipEntry(k));
            Bitmap b = images.get(k);
            if (b != null) ok(b.compress(Bitmap.CompressFormat.PNG, 100, z));
            else
              try (InputStream in = old.getInputStream(old.getEntry(k))) {
                copy(in, z, 6 * M);
              }
            z.closeEntry();
          }
          z.finish();
          z.flush();
          os.getFD().sync();
        }
        ok(tmp.renameTo(file));
      } finally {
        for (Bitmap b : images.values()) if (b != null) b.recycle();
        cover.recycle();
        if (tmp.exists()) tmp.delete();
      }
    }
  }
}
