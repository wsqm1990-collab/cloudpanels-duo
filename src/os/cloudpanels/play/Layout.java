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
    /** The buttons of the console it holds down, one bit each; and the ones it presses over and over. */
    final int bits, turbo;
    /** One of the app's. 0: it is of the console. */
    final int act;
    /** For the colour: which one of the right hand it is. */
    int order;
    /** The middle, as a part of the width and of the height; and how wide, in points. */
    float x, y, size;
    boolean on = true;

    Key(String id, int kind, String name, String icon, int bits, int turbo, int act) {
      this.id = id;
      this.kind = kind;
      this.name = name;
      this.icon = icon;
      this.bits = bits;
      this.turbo = turbo;
      this.act = act;
    }

    float high() {
      return kind == PILL ? size * (size > 125 ? .32f : .345f) : size;
    }
  }

  final List<Key> keys = new ArrayList<>();
  final Machine machine;
  final boolean land, six;
  private final float w, h, top;

  /** w, h: the screen, in points. top: where the picture ends, when the tablet is upright. */
  Layout(Machine m, boolean land, boolean six, float w, float h, float top) {
    machine = m;
    this.land = land;
    this.six = six;
    this.w = w;
    this.h = h;
    this.top = top;
    first();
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

  private void first() {
    keys.clear();
    if (land) lying();
    else standing();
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
      Key k = new Key("k" + i, ROUND, f[i].name, null, 1 << f[i].bit, 0, 0);
      k.order = i;
      put(k, cx + at[i][0] * s, cy + at[i][1] * s, size * s);
    }
    // The ones that he may add: two at once, and the ones that press by themselves.
    if (f.length > 1) {
      int a = machine == Machine.SNES ? 1 : f.length == 2 ? 0 : 1, b = machine == Machine.SNES ? 0 : f.length == 2 ? 1 : 2;
      Key two = new Key("dois", ROUND, f[a].name + f[b].name, null, 1 << f[a].bit | 1 << f[b].bit, 0, 0);
      two.order = b;
      two.on = false;
      put(two, cx, cy - 128 * s, 70 * s);
    }
    for (int i = 0; i < Math.min(2, f.length); i++) {
      int n = f.length == 2 ? 1 - i : f.length > 3 && machine == Machine.SNES ? (i == 0 ? 2 : 1) : i;
      Key t = new Key("t" + n, ROUND, f[n].name + "»", null, 0, 1 << f[n].bit, 0);
      t.order = n;
      t.on = false;
      put(t, cx + (i == 0 ? 60 : -60) * s, cy + 132 * s, 66 * s);
    }
  }

  private void middle(float cx, float y, float apart, float size) {
    Machine.Knob[] m = machine.middle(six);
    for (int i = 0; i < m.length; i++) put(new Key("m" + i, PILL, m[i].name, null, 1 << m[i].bit, 0, 0), cx + (i - (m.length - 1) / 2f) * apart, y, size);
  }

  private void standing() {
    float room = h - top, y = top + room * .47f, s = Math.min(1, w / 600);
    boolean shoulders = machine.shoulders().length > 0;
    if (shoulders) y += 14 * s;
    put(new Key("cruz", CROSS, "", null, 0, 0, 0), 150 * s, y, 232 * s);
    face(w - 152 * s, y, s);
    Machine.Knob[] l = machine.shoulders();
    for (int i = 0; i < l.length; i++) put(new Key("o" + i, PILL, l[i].name, null, 1 << l[i].bit, 0, 0), i == 0 ? 92 * s : w - 92 * s, top + 40 * s, 150 * s);
    middle(w / 2, h - 86 * s, 128 * s, 112 * s);
    small(w / 2, top + 40 * s, 62 * s, 48 * s, false);
  }

  private void lying() {
    float s = Math.min(1.1f, h / 600), y = h * .655f;
    put(new Key("cruz", CROSS, "", null, 0, 0, 0), 132 * s, y, 216 * s);
    face(w - 138 * s, y, s * .94f);
    Machine.Knob[] l = machine.shoulders();
    for (int i = 0; i < l.length; i++) put(new Key("o" + i, PILL, l[i].name, null, 1 << l[i].bit, 0, 0), i == 0 ? 84 * s : w - 84 * s, 112 * s, 142 * s);
    Machine.Knob[] m = machine.middle(six);
    for (int i = 0; i < m.length; i++) put(new Key("m" + i, PILL, m[i].name, null, 1 << m[i].bit, 0, 0), m.length == 1 || i == 1 ? w - 72 * s : 72 * s, h - 32 * s, 106 * s);
    small(w - 44 * s, 38 * s, 58 * s, 46 * s, true);
  }

  /** The ones of the app: back in time, the menu, faster; and a quick save, for who wants it. */
  private void small(float x, float y, float apart, float size, boolean corner) {
    Key back = new Key("volta", SMALL, "", "tras", 0, 0, BACK), menu = new Key("menu", SMALL, "", "menu", 0, 0, MENU), fast = new Key("rapido", SMALL, "", "frente", 0, 0, FAST), keep = new Key("salva", SMALL, "", "salva", 0, 0, KEEP);
    if (corner) {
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

  // ---- As he left it -------------------------------------------------------------------------------------------

  private String name() {
    return "botoes-" + machine.id + (six ? "-seis" : "") + (land ? "-deitado" : "-pe");
  }

  void load(SharedPreferences p) {
    first();
    String s = p.getString(name(), null);
    if (s == null) return;
    try {
      JSONObject o = new JSONObject(s);
      for (Key k : keys) {
        JSONArray a = o.optJSONArray(k.id);
        if (a == null) continue;
        k.x = bound((float) a.getDouble(0), 0, 1);
        k.y = bound((float) a.getDouble(1), 0, 1);
        k.size = bound((float) a.getDouble(2), 30, 420);
        k.on = a.getInt(3) != 0;
      }
    } catch (JSONException broken) {
      first();
    }
  }

  void save(SharedPreferences p) {
    try {
      JSONObject o = new JSONObject();
      for (Key k : keys) o.put(k.id, new JSONArray().put(round(k.x)).put(round(k.y)).put(round(k.size)).put(k.on ? 1 : 0));
      p.edit().putString(name(), o.toString()).commit();
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  void reset(SharedPreferences p) {
    p.edit().remove(name()).commit();
    first();
  }

  private static double round(float v) {
    return Math.round(v * 10000) / 10000.0;
  }

  static float bound(float v, float a, float b) {
    return v < a ? a : v > b ? b : v;
  }
}
