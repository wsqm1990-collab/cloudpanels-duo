package os.cloudpanels.brisa;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/** A brush: its numbers, and how thick and strong it is being used. */
final class Brush {
  /** As they are written in pinceis.txt, in the order of the engine. */
  static final String[] NAMES = {
    "shape", "grain", "size", "hard", "round", "angle", "follow", "spacing", "scatter", "count", "jsize", "jalpha", "jangle", "flow", "opacity",
    "glaze", "gscale", "gdepth", "gcontrast", "gmove", "gheight", "tin", "tout", "tsize", "talpha", "vsize", "valpha", "psize", "palpha", "smooth",
    "hue", "sat", "val", "wet", "pull", "blend"
  };
  static final String MINE = "Meus pincéis";

  String set = "", name = "";
  /** Points of a sheet 1200 wide. */
  float least = 1, most = 100;
  final float[] n = new float[Engine.NUMBERS];
  /** Where the two sliders are: 0 to 1. */
  float size = .33f, strength = 1;
  /** The size and strength he keeps coming back to, marked on the sliders. */
  final List<Float> marks = new ArrayList<>();
  boolean own;
  /** The shape and the paper that came from a picture. Null: the ones of the app. */
  String tip, paper;

  Brush() {
    n[Engine.HARD] = n[Engine.ROUND] = n[Engine.COUNT] = n[Engine.FLOW] = n[Engine.OPACITY] = n[Engine.GSCALE] = n[Engine.TALPHA] = 1;
    n[Engine.SPACING] = .08f;
  }

  /** The name as it is shown. The ones that come with the app are kept in Portuguese, and so are the drawings made with them. */
  String shown() {
    return own ? name : T.name(name);
  }

  String id() {
    return set + "/" + name;
  }

  Brush twin() {
    Brush b = new Brush();
    b.set = set;
    b.name = name;
    b.least = least;
    b.most = most;
    System.arraycopy(n, 0, b.n, 0, n.length);
    b.size = size;
    b.strength = strength;
    b.own = own;
    b.tip = tip;
    b.paper = paper;
    b.marks.addAll(marks);
    return b;
  }

  /** In points of a sheet this wide. */
  float points(float at, float scale) {
    return Math.max(.6f, (least + (most - least) * at * at) * scale);
  }

  /** What the engine wants, for a sheet of this scale. */
  float[] numbers(float scale) {
    return numbers(scale, false);
  }

  /** look: for the pictures of the library, which are made while the hand draws. */
  float[] numbers(float scale, boolean look) {
    float[] v = n.clone();
    if (tip != null) v[Engine.SHAPE] = Tips.place(false, tip, look);
    if (paper != null) v[Engine.GRAIN] = Tips.place(true, paper, look);
    v[Engine.SIZE] = points(size, scale);
    v[Engine.OPACITY] = n[Engine.OPACITY] * strength;
    v[Engine.GSCALE] = Math.max(.05f, n[Engine.GSCALE] * Math.max(.6f, scale));
    return v;
  }

  // ---- The library ---------------------------------------------------------------------

  static List<Brush> library(Context c) {
    List<Brush> all = new ArrayList<>();
    try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getAssets().open("pinceis.txt"), "UTF-8"))) {
      for (String l; (l = in.readLine()) != null; ) {
        String[] p = l.split("\\|");
        if (l.startsWith("#") || p.length < 6) continue;
        Brush b = new Brush();
        b.set = p[0];
        b.name = p[1];
        b.least = Float.parseFloat(p[2]);
        b.most = Float.parseFloat(p[3]);
        b.size = Float.parseFloat(p[4]);
        for (String x : p[5].trim().split(" +")) {
          int e = x.indexOf('='), i = Arrays.asList(NAMES).indexOf(x.substring(0, Math.max(0, e)));
          if (i >= 0) b.n[i] = Float.parseFloat(x.substring(e + 1));
        }
        all.add(b);
      }
    } catch (IOException missing) {
      all.add(new Brush());
    }
    return all;
  }

  JSONObject write() throws JSONException {
    JSONArray v = new JSONArray();
    for (float x : n) v.put((double) x);
    return new JSONObject().put("nome", name).put("menor", least).put("maior", most).put("n", v).put("tamanho", size).put("forca", strength).putOpt("forma", tip).putOpt("papel", paper);
  }

  static Brush read(JSONObject o) throws JSONException {
    Brush b = new Brush();
    b.set = MINE;
    b.own = true;
    b.name = o.getString("nome");
    b.least = Math.max(.5f, (float) o.getDouble("menor"));
    b.most = Math.max(b.least + 1, Math.min(1000, (float) o.getDouble("maior")));
    JSONArray v = o.getJSONArray("n");
    for (int i = 0; i < Math.min(v.length(), b.n.length); i++) {
      float x = (float) v.getDouble(i);
      if (!Float.isNaN(x) && !Float.isInfinite(x)) b.n[i] = x;
    }
    b.size = (float) o.optDouble("tamanho", .33);
    b.strength = (float) o.optDouble("forca", 1);
    b.tip = o.isNull("forma") ? null : o.getString("forma");
    b.paper = o.isNull("papel") ? null : o.getString("papel");
    return b;
  }

  static List<Brush> mine(SharedPreferences p) {
    List<Brush> all = new ArrayList<>();
    try {
      JSONArray a = new JSONArray(p.getString("meusPinceis", "[]"));
      for (int i = 0; i < a.length(); i++) all.add(read(a.getJSONObject(i)));
    } catch (JSONException broken) {
      return all;
    }
    return all;
  }

  static void keep(SharedPreferences p, List<Brush> mine) {
    try {
      JSONArray a = new JSONArray();
      for (Brush b : mine) a.put(b.write());
      p.edit().putString("meusPinceis", a.toString()).apply();
    } catch (JSONException never) {
      // Plain numbers and names.
    }
  }
}
