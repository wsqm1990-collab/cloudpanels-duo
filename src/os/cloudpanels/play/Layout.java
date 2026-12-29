package os.cloudpanels.play;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

/** Where each button of the screen is, how large, and what it presses: for one console, with the tablet upright or lying down. */
final class Layout {
  static final int CROSS = 0, ROUND = 1, PILL = 2, SMALL = 3;
  /** What the buttons of the app itself do. */
  static final int MENU = 1, BACK = 2, FAST = 3, KEEP = 4;

  static final class Key {
    final String id, name, icon;
    final int kind;
    /** The buttons of the console it holds down, one bit each. */
    final int bits;
    /** One of the app's. 0: it is of the console. */
    final int act;
    /** For the colour: which one of the right hand it is. */
    int order;
    /** The middle, as a part of the width and of the height; and how wide, in points. */
    float x, y, size;
    boolean on = true;
    /** One that he made, and which one of them it is. */
    Combo combo;
    int made = -1;
    /** Since when it is down. */
    long since;

    Key(String id, int kind, String name, String icon, int bits, int act) {
      this.id = id;
      this.kind = kind;
      this.name = name;
      this.icon = icon;
      this.bits = bits;
      this.act = act;
    }

    float high() {
      return kind == PILL ? size * (size > 125 ? .32f : .345f) : size;
    }

    /** What it is for the finger. */
    int feel() {
      if (combo != null) return combo.steps.size() > 1 ? Feel.CHAIN : Feel.COMBO;
      if (act != 0) return Feel.OWN;
      if (kind == ROUND) return Feel.FACE;
      return (bits & (1 << Machine.L | 1 << Machine.R | 1 << Machine.L2 | 1 << Machine.R2)) != 0 ? Feel.ABOVE : Feel.MIDDLE;
    }
  }

  final List<Key> keys = new ArrayList<>();
  final Machine machine;
  final boolean land, six;
  private final float w, h, top;
  private final List<Combo> combos;

  /** w, h: the screen, in points. top: where the picture ends, when the tablet is upright. */
  Layout(Machine m, boolean land, boolean six, float w, float h, float top, List<Combo> combos) {
    machine = m;
    this.land = land;
    this.six = six;
    this.w = w;
    this.h = h;
    this.top = top;
    this.combos = combos;
    first(null);
  }

  Key get(String id) {
    for (Key k : keys) if (k.id.equals(id)) return k;
    return null;
  }

  private Key put(Key k, float x, float y, float size) {
    k.x = x / w;
    k.y = y / h;
    k.size = size;
    keys.add(k);
    return k;
  }

  // ---- As it comes ------------------------------------------------------------------------------------------

  /** kept: as he left it. Null: as it comes. */
  private void first(JSONObject kept) {
    keys.clear();
    if (land) lying();
    else standing();
    for (Key k : keys) back(k, kept);
    mine(kept);
  }

  /** The ones that he made: where he left them, and the others where there is room. */
  private void mine(JSONObject kept) {
    float s = land ? Math.min(1.1f, h / 600) : Math.min(1, w / 600);
    List<Key> lost = new ArrayList<>();
    for (int i = 0; i < combos.size(); i++) {
      Combo c = combos.get(i);
      Key k = new Key(c.id, c.wide ? PILL : ROUND, c.label(machine, six), null, 0, 0);
      k.combo = c;
      k.made = i;
      k.size = size(c.wide, land) * s;
      if (back(k, kept)) keys.add(k);
      else lost.add(k);
    }
    for (Key k : lost) {
      if (!room(k, 7 * s, s)) {
        k.size *= .8f;
        if (!room(k, 2 * s, s)) room(k, -1000, s);
      }
      keys.add(k);
    }
  }

  /** Beside the right hand first, then beside the left one, and then below. air: how far from the others at least. */
  private boolean room(Key k, float air, float s) {
    float half = k.size / 2, tall = k.high() / 2, edge = 12 * s, step = 8 * s, best = Float.MAX_VALUE;
    int up = machine.shoulders().length;
    float above = land ? (up > 2 ? 226 : 214) * s : top + (up > 2 ? 150 : up > 0 ? 106 : 46) * s, below = h - (land ? 40 : 46) * s;
    for (float y = (land ? 0 : top) + tall + 4 * s; y <= h - tall - 6 * s; y += 2 * s)
      for (int side = 0; side < 2; side++)
        for (float in = 0; in <= w / 2; in += step) {
          float cost = Math.min(3 * Math.abs(y - above), 300 * s + 3 * Math.abs(y - below)) + in + side * 190 * s;
          if (air > 0 && cost >= best) break;
          float x = side == 0 ? w - half - edge - in : half + edge + in, apart = apart(k, x, y);
          if (air < 0) cost = -apart; // There is no room any more: the least crowded place.
          if (apart < air || cost >= best) continue;
          best = cost;
          k.x = x / w;
          k.y = y / h;
        }
    return best < Float.MAX_VALUE;
  }

  /** How far a button in this place would be from the one that is nearest. Less than zero: over it. */
  private float apart(Key k, float x, float y) {
    float near = 1000, tall = k.high() / 2, flat = k.size / 2 - tall;
    for (Key o : keys) {
      if (!o.on) continue;
      float t = o.high() / 2, dx = Math.max(0, Math.abs(x - o.x * w) - flat - (o.size / 2 - t)), dy = y - o.y * h;
      near = Math.min(near, (float) Math.sqrt(dx * dx + dy * dy) - tall - t);
    }
    return near;
  }

  static float size(boolean wide, boolean land) {
    return land ? wide ? 112 : 64 : wide ? 126 : 72;
  }

  /** The whole hand of buttons around one point. s: how large everything is; one: the size of a button. */
  private void face(float cx, float cy, float s) {
    Machine.Knob[] f = machine.face(six);
    float[][] at;
    float size;
    switch (f.length) {
      case 1: at = new float[][] {{0, 0}}; size = 134; break;
      case 2: at = new float[][] {{-58, 31}, {58, -31}}; size = 112; break;
      case 3: at = new float[][] {{-88, 40}, {0, 2}, {88, -32}}; size = 94; break;
      case 4: at = new float[][] {{-66, 0}, {0, 64}, {66, 0}, {0, -64}}; size = 92; break;
      default: at = new float[][] {{-88, 74}, {0, 46}, {88, 18}, {-88, -26}, {0, -54}, {88, -82}}; size = 84;
    }
    for (int i = 0; i < f.length; i++) {
      Key k = new Key("k" + i, ROUND, f[i].name, null, 1 << f[i].bit, 0);
      k.order = i;
      put(k, cx + at[i][0] * s, cy + at[i][1] * s, size * s);
    }
  }

  private void middle(float cx, float y, float apart, float size) {
    Machine.Knob[] m = machine.middle(six);
    for (int i = 0; i < m.length; i++) put(new Key("m" + i, PILL, m[i].name, null, 1 << m[i].bit, 0), cx + (i - (m.length - 1) / 2f) * apart, y, size);
  }

  private void standing() {
    float room = h - top, y = top + room * .47f, s = Math.min(1, w / 600);
    boolean shoulders = machine.shoulders().length > 0;
    Machine.Knob[] l = machine.shoulders();
    if (shoulders) y += (l.length > 2 ? 42 : 14) * s;
    put(new Key("cruz", CROSS, "", null, 0, 0), 150 * s, y, 232 * s);
    face(w - 152 * s, y, s);
    for (int i = 0; i < l.length; i++) put(new Key("o" + i, PILL, l[i].name, null, 1 << l[i].bit, 0), i % 2 == 0 ? 92 * s : w - 92 * s, top + (l.length > 2 && i < 2 ? 96 : 40) * s, 150 * s);
    middle(w / 2, h - 86 * s, 128 * s, 112 * s);
    small(w / 2, top + 40 * s, 62 * s, 48 * s, false);
  }

  private void lying() {
    float s = Math.min(1.1f, h / 600), y = h * .655f;
    put(new Key("cruz", CROSS, "", null, 0, 0), 132 * s, y, 216 * s);
    face(w - 138 * s, y, s * .94f);
    Machine.Knob[] l = machine.shoulders();
    for (int i = 0; i < l.length; i++) put(new Key("o" + i, PILL, l[i].name, null, 1 << l[i].bit, 0), i % 2 == 0 ? 84 * s : w - 84 * s, (l.length > 2 && i < 2 ? 160 : l.length > 2 ? 104 : 112) * s, 142 * s);
    Machine.Knob[] m = machine.middle(six);
    for (int i = 0; i < m.length; i++) put(new Key("m" + i, PILL, m[i].name, null, 1 << m[i].bit, 0), m.length == 1 || i == 1 ? w - 72 * s : 72 * s, h - 32 * s, 106 * s);
    small(w - 44 * s, 38 * s, 58 * s, 46 * s, true);
  }

  /** The ones of the app: back in time, the menu, faster; and a quick save, for who wants it. */
  private void small(float x, float y, float apart, float size, boolean corner) {
    Key back = new Key("volta", SMALL, "", "tras", 0, BACK), menu = new Key("menu", SMALL, "", "menu", 0, MENU), fast = new Key("rapido", SMALL, "", "frente", 0, FAST), keep = new Key("salva", SMALL, "", "salva", 0, KEEP);
    if (machine.disc()) {
      // Here time does not go back.
      put(menu, corner ? x : x - apart / 2, y, size);
      put(fast, corner ? x - apart : x + apart / 2, y, size);
      put(keep, corner ? 44 * size / 46 : x, corner ? y : y + apart, size);
    } else if (corner) {
      put(menu, x, y, size);
      put(fast, x - apart, y, size);
      put(back, 44 * size / 46, y, size);
      put(keep, 44 * size / 46 + apart, y, size);
    } else {
      put(back, x - apart, y, size);
      put(menu, x, y, size);
      put(fast, x + apart, y, size);
      put(keep, x, y + apart, size);
    }
    keep.on = false;
  }

  static final int TRIAL_WIDE = 552, TRIAL_HIGH = 216;

  /** One of each kind side by side, only to be felt: the cross, the right hand and, between them, one of each of the others. */
  static Layout trial(Machine m, float w, float h) {
    Layout l = new Layout(m, true, false, w, h, 0, new ArrayList<>());
    l.keys.clear();
    float s = Math.min(w / TRIAL_WIDE, h / TRIAL_HIGH), y = h / 2;
    Machine.Knob[] f = m.face(false), up = m.shoulders(), mid = m.middle(false);
    float half = (f.length == 1 ? 67 : f.length == 3 ? 135 : 112) * .84f, right = w - (half + 24) * s;
    l.put(new Key("cruz", CROSS, "", null, 0, 0), 112 * s, y, 172 * s);
    l.face(right, y, .84f * s);
    float from = 204 * s, to = right - (half + 8) * s, x = (from + to) / 2, room = Math.min(150 * s, to - from);
    boolean two = up.length > 0;
    if (two) for (int i = 0; i < 2; i++) l.put(new Key("o" + i, PILL, up[i].name, null, 1 << up[i].bit, 0), x + (i - .5f) * room / 2, y - 66 * s, room / 2 - 5 * s);
    Machine.Knob start = mid[mid.length - 1];
    l.put(new Key("m0", PILL, start.name, null, 1 << start.bit, 0), x, y - (two ? 14 : 40) * s, Math.min(room, 104 * s));
    Combo c = Combo.fresh();
    c.steps.add(two ? 1 << up[0].bit | 1 << f[f.length - 1].bit : f.length > 1 ? 1 << f[0].bit | 1 << f[1].bit : 1 << Machine.UP | 1 << f[0].bit);
    Key k = new Key(c.id, ROUND, c.label(m, false), null, 0, 0);
    k.combo = c;
    k.made = 0;
    l.put(k, x, y + (two ? 50 : 32) * s, 70 * s);
    return l;
  }

  // ---- As he left it -------------------------------------------------------------------------------------------

  private String name() {
    return "botoes-" + machine.id + (six ? "-seis" : "") + (land ? "-deitado" : "-pe");
  }

  void load(SharedPreferences p) {
    first(kept(p));
  }

  private JSONObject kept(SharedPreferences p) {
    try {
      String s = p.getString(name(), null);
      return s == null ? null : new JSONObject(s);
    } catch (JSONException broken) {
      android.util.Log.w("duo", "botoes", broken);
      return null;
    }
  }

  /** The button goes to where he left it. False: he never touched this one. */
  private boolean back(Key k, JSONObject kept) {
    JSONArray a = kept == null ? null : kept.optJSONArray(k.id);
    if (a == null || a.length() < 4) return false;
    k.x = bound((float) a.optDouble(0, .5), 0, 1);
    k.y = bound((float) a.optDouble(1, .5), 0, 1);
    k.on = a.optInt(3, 1) != 0;
    if (k.combo == null || k.combo.wide == (a.optInt(4, 0) == 1)) k.size = bound((float) a.optDouble(2, 90), 30, 420);
    else {
      // It was round and is long now, or the other way round: it has the size of its kind, whole on the screen.
      k.x = bound(k.x, (k.size / 2 + 6) / w, 1 - (k.size / 2 + 6) / w);
      k.y = bound(k.y, (k.high() / 2 + 4) / h, 1 - (k.high() / 2 + 4) / h);
    }
    return true;
  }

  /** The ones that are not here, because they are of another game of this console, stay where they were. */
  void save(SharedPreferences p) {
    try {
      JSONObject o = kept(p);
      if (o == null) o = new JSONObject();
      for (Key k : keys) o.put(k.id, new JSONArray().put(round(k.x)).put(round(k.y)).put(round(k.size)).put(k.on ? 1 : 0).put(k.combo != null && k.combo.wide ? 1 : 0));
      p.edit().putString(name(), o.toString()).commit();
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  void reset(SharedPreferences p) {
    JSONObject o = kept(p);
    if (o != null) {
      for (Key k : keys) o.remove(k.id);
      p.edit().putString(name(), o.toString()).commit();
    }
    first(null);
  }

  /** One that he made and does not want any more leaves every place that it had. */
  static void forget(SharedPreferences p, String id) {
    SharedPreferences.Editor e = p.edit();
    for (Map.Entry<String, ?> x : p.getAll().entrySet())
      if (x.getKey().startsWith("botoes-"))
        try {
          JSONObject o = new JSONObject(String.valueOf(x.getValue()));
          if (o.remove(id) != null) e.putString(x.getKey(), o.toString());
        } catch (JSONException broken) {
          android.util.Log.w("duo", "botoes", broken);
        }
    e.commit();
  }

  private static double round(float v) {
    return Math.round(v * 10000) / 10000.0;
  }

  static float bound(float v, float a, float b) {
    return v < a ? a : v > b ? b : v;
  }
}
