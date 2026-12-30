import android.graphics.*;
import android.graphics.Bitmap.Config;
import java.io.*;
import java.util.*;
/** De que cor sai cada tipo de JPEG, do jeito que o app abre as páginas. */
public class Cores {
  static float cor(Bitmap b) { long s = 0, n = 0; int w = b.getWidth(), h = b.getHeight(); int[] l = new int[w];
    for (int y = 0; y < h; y += 5) { b.getPixels(l, 0, w, 0, y, w, 1); for (int x = 0; x < w; x += 3) { int r = l[x] >> 16 & 255, g = l[x] >> 8 & 255, a = l[x] & 255; s += Math.max(r, Math.max(g, a)) - Math.min(r, Math.min(g, a)); n++; } }
    return s / (float) n; }
  static byte[] le(File f) throws IOException { try (RandomAccessFile r = new RandomAccessFile(f, "r")) { byte[] b = new byte[(int) r.length()]; r.readFully(b); return b; } }
  static void diz(File out, String nome, String como, Bitmap b, long t) throws IOException {
    float c = b == null ? -1 : cor(b); System.out.println(String.format(Locale.US, "%-18s %-16s %9s  cor %5.1f  %4d ms%s", nome, como, b == null ? "nada" : b.getWidth() + "x" + b.getHeight(), c, t, c < 32 && !nome.startsWith("20") ? "   <<<<" : ""));
    if (b != null && c < 32 && !nome.startsWith("20")) { Bitmap s = Bitmap.createScaledBitmap(b, 360, Math.max(1, 360 * b.getHeight() / b.getWidth()), true); try (FileOutputStream o = new FileOutputStream(new File(out, nome + "-" + como.replace(' ', '_').replace('/', '-') + ".png"))) { s.compress(Bitmap.CompressFormat.PNG, 100, o); } } }
  static Bitmap abre(byte[] d, int by, Config k, boolean mut, Bitmap velho) { BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = k; o.inSampleSize = by; o.inMutable = mut; o.inTempStorage = new byte[32768]; if (velho != null) { o.inBitmap = velho; try { return BitmapFactory.decodeByteArray(d, 0, d.length, o); } catch (IllegalArgumentException e) { return null; } } return BitmapFactory.decodeByteArray(d, 0, d.length, o); }
  public static void main(String[] a) throws Exception {
    File[] all = new File(a[0]).listFiles(); Arrays.sort(all); File out = new File(a[1]); out.mkdirs(); Bitmap velho = null;
    for (File f : all) { String n = f.getName().replace(".jpg", ""); byte[] d = le(f);
      for (int by = 1; by <= 4; by *= 2) { long t = System.currentTimeMillis(); Bitmap b = abre(d, by, Config.RGB_565, true, null); diz(out, n, "565 /" + by, b, System.currentTimeMillis() - t); if (by == 2) velho = velho == null ? b : velho; }
      if (velho != null) { long t = System.currentTimeMillis(); Bitmap b = abre(d, 2, Config.RGB_565, true, velho); diz(out, n, "565 /2 usado", b, System.currentTimeMillis() - t); }
      long t0 = System.currentTimeMillis(); Bitmap q = abre(d, 2, Config.ARGB_8888, false, null); diz(out, n, "8888 /2", q, System.currentTimeMillis() - t0);
      try { long t = System.currentTimeMillis(); BitmapRegionDecoder r = BitmapRegionDecoder.newInstance(d, 0, d.length, false); System.out.println(n + " índice " + (System.currentTimeMillis() - t) + " ms");
        int w = r.getWidth(), h = r.getHeight();
        for (int by = 1; by <= 2; by *= 2) for (int k = 0; k < 3; k++) { Rect p = k == 0 ? new Rect(0, 0, w, h / 2) : k == 1 ? new Rect(w / 7, h / 5, w * 6 / 7, h * 4 / 5) : new Rect(w / 2, h / 2, w, h);
          BitmapFactory.Options o = new BitmapFactory.Options(); o.inPreferredConfig = Config.RGB_565; o.inSampleSize = by; t = System.currentTimeMillis(); Bitmap b = r.decodeRegion(p, o); diz(out, n, "parte" + k + " /" + by, b, System.currentTimeMillis() - t); }
        r.recycle();
      } catch (Throwable e) { System.out.println(n + " parte: " + e); }
      System.gc(); } } }
