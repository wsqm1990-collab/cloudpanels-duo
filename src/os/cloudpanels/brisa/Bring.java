package os.cloudpanels.brisa;

import android.graphics.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import os.cloudpanels.cloude.T;

/** Brushes from elsewhere: the ones made for Procreate, and a picture that becomes the tip of a new one. */
final class Bring {
  private static final int MANY = 120;

  private Bring() {}

  /** A brush, or a set of them. */
  static boolean is(File f) {
    try (ZipFile z = new ZipFile(f)) {
      for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) if (e.nextElement().getName().endsWith("Brush.archive")) return true;
    } catch (IOException | RuntimeException no) {
      return false;
    }
    return false;
  }

  /** What could be understood of them, in the order of the set. */
  static List<Brush> read(File f) throws Exception {
    List<Brush> out = new ArrayList<>();
    try (ZipFile z = new ZipFile(f)) {
      List<String> at = new ArrayList<>();
      for (Enumeration<? extends ZipEntry> e = z.entries(); e.hasMoreElements(); ) {
        String n = e.nextElement().getName();
        // The second brush inside a double one stays out, and so does what a Mac adds.
        if (n.endsWith("Brush.archive") && !n.contains("Sub01/") && !n.startsWith("__MACOSX")) at.add(n.substring(0, n.length() - 13));
      }
      String order = order(z);
      Collections.sort(at, (a, b) -> Integer.compare(spot(order, a), spot(order, b)));
      for (String in : at) {
        if (out.size() >= MANY) break;
        try {
          out.add(one(z, in));
        } catch (IOException | RuntimeException | OutOfMemoryError broken) {
          continue; // The others may be fine.
        }
      }
    }
    return out;
  }

  /** A palette made for Procreate goes among his own. Null: this file is not one. Otherwise, what to tell him. */
  static String palette(File f, android.content.SharedPreferences p) {
    try (ZipFile z = new ZipFile(f)) {
      byte[] b = bytes(z, "Swatches.json", 4 << 20);
      if (b == null) return null;
      Object o = new org.json.JSONTokener(new String(b, "UTF-8")).nextValue();
      org.json.JSONArray all = o instanceof org.json.JSONArray ? (org.json.JSONArray) o : new org.json.JSONArray().put(o);
      StringBuilder said = new StringBuilder();
      for (int i = Math.min(all.length(), 30) - 1; i >= 0; i--) {
        org.json.JSONObject one = all.optJSONObject(i);
        org.json.JSONArray s = one == null ? null : one.optJSONArray("swatches");
        List<Integer> colors = new ArrayList<>();
        for (int k = 0; s != null && k < Math.min(s.length(), 200); k++) {
          org.json.JSONObject c = s.optJSONObject(k);
          if (c == null || !c.has("hue")) continue; // An empty place.
          float[] hsv = {(float) (c.optDouble("hue", 0) * 360) % 360, in((float) c.optDouble("saturation", 0), 0, 1), in((float) c.optDouble("brightness", 0), 0, 1)};
          colors.add(Color.HSVToColor(hsv));
        }
        if (colors.isEmpty()) continue;
        String name = one.optString("name", T.s("Palette"));
        if (name.length() > 40) name = name.substring(0, 40);
        Colors.join(p, name, colors);
        said.insert(0, (said.length() > 0 ? T.s("{0}, with {1} colors; ", name, colors.size()) : T.s("{0}, with {1} colors", name, colors.size())));
      }
      return said.length() == 0 ? null : said.toString();
    } catch (IOException | org.json.JSONException | RuntimeException no) {
      return null;
    }
  }

  private static String order(ZipFile z) {
    try {
      byte[] b = bytes(z, "brushset.plist", 1 << 20);
      if (b == null) return "";
      if (!Plist.is(b)) return new String(b, "UTF-8");
      Object o = Plist.read(b), l = o instanceof Map ? ((Map<?, ?>) o).get("brushes") : null;
      return l == null ? "" : l.toString();
    } catch (IOException | RuntimeException none) {
      return "";
    }
  }

  private static int spot(String order, String folder) {
    int i = folder.isEmpty() ? -1 : order.indexOf(folder.substring(0, folder.length() - 1));
    return i < 0 ? Integer.MAX_VALUE : i;
  }

  private static byte[] bytes(ZipFile z, String name, int most) throws IOException {
    ZipEntry e = z.getEntry(name);
    if (e == null || e.getSize() > most) return null;
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    try (InputStream in = z.getInputStream(e)) {
      Work.copy(in, o, most);
    } catch (IOException e2) {
      throw e2;
    } catch (Exception e2) {
      throw new IOException(e2);
    }
    return o.toByteArray();
  }

  private static Bitmap picture(ZipFile z, String name) throws IOException {
    byte[] b = bytes(z, name, 24 << 20);
    if (b == null) return null;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(b, 0, b.length, o);
    if (o.outWidth < 1 || o.outHeight < 1) return null;
    o.inJustDecodeBounds = false;
    while (Math.min(o.outWidth, o.outHeight) / (o.inSampleSize < 1 ? 1 : o.inSampleSize) >= 1024) o.inSampleSize = Math.max(1, o.inSampleSize) * 2;
    return BitmapFactory.decodeByteArray(b, 0, b.length, o);
  }

  private static Brush one(ZipFile z, String in) throws IOException {
    byte[] file = bytes(z, in + "Brush.archive", 4 << 20);
    if (file == null) throw new IOException();
    Map<String, Object> f = Plist.filed(file);
    Brush b = new Brush();
    b.set = Brush.MINE;
    b.own = true;
    Object name = f.get("name");
    b.name = name instanceof String && !((String) name).trim().isEmpty() ? ((String) name).trim() : T.s("Brush");
    if (b.name.length() > 40) b.name = b.name.substring(0, 40).trim();
    Bitmap tip = picture(z, in + "Shape.png"), paper = picture(z, in + "Grain.png");
    if (tip != null) {
      boolean turned = yes(f, "shapeInverted");
      b.tip = Tips.keep(Tips.of(tip, false, !turned, turned));
      tip.recycle();
    }
    if (paper != null) {
      boolean turned = yes(f, "textureInverted");
      b.paper = Tips.keep(Tips.of(paper, true, !turned, turned));
      paper.recycle();
    }
    map(f, b);
    return b;
  }

  static float num(Map<String, Object> f, String key, float usual) {
    Object v = f.get(key);
    float x = v instanceof Number ? ((Number) v).floatValue() : v instanceof Boolean ? (Boolean) v ? 1 : 0 : usual;
    return Float.isNaN(x) || Float.isInfinite(x) ? usual : x;
  }

  private static boolean yes(Map<String, Object> f, String key) {
    return num(f, key, 0) != 0;
  }

  private static float in(float v, float least, float most) {
    return Math.max(least, Math.min(most, v));
  }

  /**
   * Its numbers, said with ours. There is no force to feel here, so what followed the force of the pencil follows
   * the speed of the hand, a little.
   */
  static void map(Map<String, Object> f, Brush b) {
    float[] n = b.n;
    b.most = in(num(f, "maxSize", 1) * 220, 6, 800);
    b.least = in(num(f, "minSize", 0) * 220, .8f, b.most / 4);
    b.size = in(num(f, "paintSize", .33f), .08f, 1);
    b.strength = 1;
    n[Engine.HARD] = 1;
    n[Engine.SPACING] = in(num(f, "plotSpacing", .06f), .02f, 2);
    n[Engine.SCATTER] = in(num(f, "plotJitter", 0), 0, 2);
    n[Engine.SMOOTH] = in(Math.max(num(f, "plotSmoothing", 0), .12f), 0, 1);
    n[Engine.COUNT] = in(Math.round(num(f, "shapeCount", 1)), 1, 8);
    n[Engine.ROUND] = in(num(f, "shapeRoundness", 1), .05f, 1);
    n[Engine.JANGLE] = in(Math.max(num(f, "shapeScatter", 0), yes(f, "shapeRandomise") ? 1 : 0), 0, 1);
    n[Engine.FOLLOW] = num(f, "shapeRotation", 0) > .5f ? 1 : 0;
    float turn = num(f, "shapeOrientation", 0);
    n[Engine.ANGLE] = Math.abs(turn) <= 6.3f ? (float) Math.IEEEremainder(turn, Math.PI) : 0;
    n[Engine.FLOW] = in(num(f, "dynamicsGlazedFlow", 1), .05f, 1);
    n[Engine.OPACITY] = in(num(f, "maxOpacity", 1), .1f, 1);
    n[Engine.GLAZE] = 1;
    if (b.paper != null) {
      n[Engine.GDEPTH] = in(num(f, "grainDepth", 1), 0, 1);
      n[Engine.GSCALE] = in(num(f, "textureScale", .25f) * 4, .3f, 4);
      n[Engine.GCONTRAST] = in(num(f, "textureContrast", 0), 0, 1);
      float still = num(f, "textureMovement", 1);
      n[Engine.GMOVE] = still < .5f ? in(1 - still, 0, 1) : 0;
    }
    float start = Math.max(num(f, "taperStartLength", 0), num(f, "pencilTaperStartLength", 0)), end = Math.max(num(f, "taperEndLength", 0), num(f, "pencilTaperEndLength", 0));
    if (start > 0 || end > 0) {
      n[Engine.TIN] = in(start * 16, 0, 20);
      n[Engine.TOUT] = in(end * 16, 0, 20);
      n[Engine.TSIZE] = in(1 - Math.max(num(f, "taperSize", 1), num(f, "pencilTaperSize", 0)), .02f, 1);
      n[Engine.TALPHA] = in(1 - Math.max(num(f, "taperOpacity", 0), num(f, "pencilTaperOpacity", 0)), 0, 1);
    }
    float fast = num(f, "dynamicsSpeedSize", 0), faint = num(f, "dynamicsSpeedOpacity", 0);
    n[Engine.VSIZE] = in(fast != 0 ? fast : -.4f * in(num(f, "dynamicsPressureSize", 0), 0, 1), -1, 1);
    n[Engine.VALPHA] = in(faint != 0 ? faint : -.3f * in(num(f, "dynamicsPressureOpacity", 0), 0, 1), -1, 1);
    n[Engine.JSIZE] = in(num(f, "dynamicsJitterSize", 0), 0, 1);
    n[Engine.JALPHA] = in(num(f, "dynamicsJitterOpacity", 0), 0, 1);
    n[Engine.HUE] = in(num(f, "dynamicsJitterHue", 0), 0, 1);
    n[Engine.SAT] = in(num(f, "dynamicsJitterSaturation", 0), 0, 1);
    n[Engine.VAL] = in(Math.max(num(f, "dynamicsJitterLightness", 0), num(f, "dynamicsJitterDarkness", 0)), 0, 1);
    float mix = in(num(f, "dynamicsMix", 0), 0, 1);
    if (mix > .02f) {
      n[Engine.WET] = mix * .8f;
      n[Engine.PULL] = .06f;
    }
  }

  /** A stamp of this picture, ready to be adjusted. */
  static Brush stamp(Bitmap b) throws IOException {
    Brush c = new Brush();
    c.set = Brush.MINE;
    c.own = true;
    c.name = T.s("Stamp");
    c.least = 6;
    c.most = 420;
    c.size = .5f;
    c.tip = Tips.keep(Tips.of(b, false, false, false));
    c.n[Engine.SPACING] = .9f;
    c.n[Engine.GLAZE] = 1;
    c.n[Engine.SMOOTH] = .2f;
    return c;
  }

  /** With names that nobody has yet. */
  static int add(List<Brush> mine, List<Brush> more) {
    Set<String> taken = new HashSet<>();
    for (Brush b : mine) taken.add(b.name);
    for (Brush b : more) {
      String base = b.name;
      for (int i = 2; !taken.add(b.name); i++) b.name = base + " " + i;
      mine.add(b);
    }
    return more.size();
  }
}
