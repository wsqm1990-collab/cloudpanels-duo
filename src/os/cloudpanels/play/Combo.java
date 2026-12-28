package os.cloudpanels.play;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/** A button made by him, that presses others: all together, or one step after the other. */
final class Combo {
  /** What happens for as long as the finger is on it: they stay down; they are pressed once; over and over. */
  static final int HOLD = 0, ONCE = 1, AGAIN = 2;
  static final int MANY = 24, STEPS = 16;
  /** How many pictures of the game each step lasts. */
  private static final int[] PACES = {2, 4, 8};
  /** Of the material, and the ones he may choose. */
  static final int[] COLORS = {0, 0xffd8433c, 0xffe8862e, 0xffe5b92f, 0xff3c9f5c, 0xff2f86d6, 0xff8a63d8, 0xffd45a9c, 0xffe9edf2, 0xff39455a};
  private static final int DIRECTIONS = 1 << Machine.UP | 1 << Machine.DOWN | 1 << Machine.LEFT | 1 << Machine.RIGHT;

  final String id;
  /** Empty: it is called by what it presses. */
  String name = "";
  final List<Integer> steps = new ArrayList<>();
  int way = HOLD, pace = 1, color;
  /** A long one, and not a round one. */
  boolean wide;
  /** Only for the game where it was made. */
  boolean only = true;
  /** The button of a real controller that does the same. 0: none. */
  int button;

  Combo(String id) {
    this.id = id;
  }

  static Combo fresh() {
    return new Combo("c" + Long.toString(System.currentTimeMillis(), 36) + Integer.toString(new Random().nextInt(1296), 36));
  }

  Combo copy() {
    try {
      return from(json(), only);
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  // ---- What it says ------------------------------------------------------------------------------------------

  /** The names of the buttons of one step, in the order that people say them: the directions, the ones above, and the others. */
  static String step(Machine m, boolean six, int bits) {
    StringBuilder s = new StringBuilder();
    int d = bits & DIRECTIONS;
    if (d != 0) {
      boolean u = (d & 1 << Machine.UP) != 0, b = (d & 1 << Machine.DOWN) != 0, l = (d & 1 << Machine.LEFT) != 0, r = (d & 1 << Machine.RIGHT) != 0;
      s.append(u ? l ? "↖" : r ? "↗" : "↑" : b ? l ? "↙" : r ? "↘" : "↓" : l ? "←" : "→");
    }
    Machine.Knob[] face = m.face(six).clone();
    Arrays.sort(face, (x, y) -> x.name.compareTo(y.name)); // "A + B", wherever each one is.
    for (Machine.Knob[] k : new Machine.Knob[][] {m.shoulders(), face, m.middle(six)})
      for (Machine.Knob x : k)
        if ((bits & 1 << x.bit) != 0) s.append(s.length() > 0 ? "+" : "").append(x.name);
    return s.toString();
  }

  /** As it is written down: "L + A", or "↓  ↘  → + Y". */
  String told(Machine m, boolean six) {
    StringBuilder s = new StringBuilder();
    for (int b : steps) s.append(s.length() > 0 ? "   " : "").append(b == 0 ? "…" : step(m, six, b).replace("+", " + "));
    return s.toString();
  }

  /** What is written on the button. */
  String label(Machine m, boolean six) {
    if (!name.isEmpty()) return name;
    StringBuilder s = new StringBuilder();
    for (int b : steps) s.append(step(m, six, b));
    if (way == AGAIN && s.length() < 4) s.append("»");
    return s.toString();
  }

  /** The other side of the screen: left is right. */
  void flip() {
    for (int i = 0; i < steps.size(); i++) {
      int b = steps.get(i), l = b >> Machine.LEFT & 1, r = b >> Machine.RIGHT & 1;
      steps.set(i, b & ~(1 << Machine.LEFT | 1 << Machine.RIGHT) | l << Machine.RIGHT | r << Machine.LEFT);
    }
  }

  boolean sided() {
    for (int b : steps) if ((b & (1 << Machine.LEFT | 1 << Machine.RIGHT)) != 0) return true;
    return false;
  }

  /** For the engine: how many steps, how long each one lasts, what happens while it is held, and each step. */
  static int[] all(List<Combo> l) {
    int n = 0;
    for (Combo c : l) n += 3 + c.steps.size();
    int[] o = new int[n];
    int at = 0;
    for (Combo c : l) {
      o[at++] = c.steps.size();
      o[at++] = PACES[c.pace];
      o[at++] = c.way;
      for (int b : c.steps) o[at++] = b;
    }
    return o;
  }

  // ---- The ones that come ready ---------------------------------------------------------------------------------

  /** The pairs that people need most in this console: each of the ones above with each of the ones below first of all. */
  static List<Combo> ready(Machine m, boolean six) {
    List<Combo> l = new ArrayList<>();
    Machine.Knob[] face = m.face(six), up = m.shoulders(), middle = m.middle(six);
    for (Machine.Knob s : up) for (Machine.Knob f : face) l.add(one(1 << s.bit | 1 << f.bit));
    if (up.length >= 2) l.add(one(1 << up[0].bit | 1 << up[1].bit));
    if (up.length == 4) {
      l.add(one(1 << up[2].bit | 1 << up[3].bit));
      l.add(one(1 << up[0].bit | 1 << up[2].bit));
      l.add(one(1 << up[1].bit | 1 << up[3].bit));
    }
    for (int i = 0; i < face.length; i++)
      for (int j = i + 1; j < face.length; j++)
        if (face.length < 5 || j == i + 1 && i != 2 || j == i + 3) l.add(one(1 << face[i].bit | 1 << face[j].bit));
    if (m == Machine.MD) for (int i = 0; i + 2 < face.length; i += 3) l.add(one(1 << face[i].bit | 1 << face[i + 1].bit | 1 << face[i + 2].bit));
    for (Machine.Knob f : face) l.add(one(1 << Machine.DOWN | 1 << f.bit));
    for (Machine.Knob f : face) l.add(one(1 << Machine.UP | 1 << f.bit));
    if (middle.length == 2 && m != Machine.ATARI) l.add(one(1 << middle[0].bit | 1 << middle[1].bit));
    return l;
  }

  /** One button that presses itself over and over. */
  static List<Combo> rapid(Machine m, boolean six) {
    List<Combo> l = new ArrayList<>();
    for (Machine.Knob f : m.face(six)) {
      Combo c = one(1 << f.bit);
      c.way = AGAIN;
      c.pace = 0;
      l.add(c);
    }
    return l;
  }

  /** The movements of the fighting games, for who looks to the right. */
  static List<Combo> moves(Machine m, boolean six) {
    List<Combo> l = new ArrayList<>();
    Machine.Knob[] face = m.face(six);
    if (face.length < 2) return l;
    int u = 1 << Machine.UP, d = 1 << Machine.DOWN, a = 1 << Machine.LEFT, r = 1 << Machine.RIGHT, hit = 1 << face[m == Machine.MD && six ? 3 : 0].bit;
    l.add(some(d, d | r, r | hit));
    l.add(some(d, d | a, a | hit));
    l.add(some(r, d, d | r | hit));
    l.add(some(r, d | r, d, d | a, a | hit));
    l.add(some(a, d | a, d, d | r, r | hit));
    l.add(some(r, r));
    return l;
  }

  private static Combo one(int bits) {
    Combo c = fresh();
    c.steps.add(bits);
    return c;
  }

  private static Combo some(int... bits) {
    Combo c = fresh();
    for (int b : bits) c.steps.add(b);
    c.way = ONCE;
    c.wide = true;
    return c;
  }

  // ---- Where they are kept ----------------------------------------------------------------------------------------

  private static String place(Machine m, String game) {
    return "combos-" + m.id + (game == null ? "" : "-" + game);
  }

  /** The ones of this console, and then the ones of this game. */
  static List<Combo> load(SharedPreferences p, Machine m, String game) {
    List<Combo> l = new ArrayList<>();
    for (String g : new String[] {null, game})
      try {
        JSONArray a = new JSONArray(p.getString(place(m, g), "[]"));
        for (int i = 0; i < a.length() && l.size() < MANY; i++) {
          Combo c = from(a.getJSONObject(i), g != null);
          if (!c.steps.isEmpty()) l.add(c);
        }
      } catch (JSONException broken) {
        android.util.Log.w("duo", "combos", broken);
      }
    return l;
  }

  static void save(SharedPreferences p, Machine m, String game, List<Combo> l) {
    JSONArray all = new JSONArray(), mine = new JSONArray();
    try {
      for (Combo c : l) (c.only ? mine : all).put(c.json());
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
    p.edit().putString(place(m, null), all.toString()).putString(place(m, game), mine.toString()).commit();
  }

  private JSONObject json() throws JSONException {
    JSONArray s = new JSONArray();
    for (int b : steps) s.put(b);
    return new JSONObject().put("id", id).put("nome", name).put("passos", s).put("jeito", way).put("passo", pace).put("cor", color).put("largo", wide).put("tecla", button);
  }

  private static Combo from(JSONObject o, boolean only) throws JSONException {
    Combo c = new Combo(o.getString("id"));
    c.name = o.optString("nome");
    JSONArray s = o.getJSONArray("passos");
    for (int i = 0; i < Math.min(STEPS, s.length()); i++) c.steps.add(s.getInt(i) & 0x3fff);
    c.way = Math.max(HOLD, Math.min(AGAIN, o.optInt("jeito")));
    c.pace = Math.max(0, Math.min(PACES.length - 1, o.optInt("passo", 1)));
    c.color = Math.max(0, Math.min(COLORS.length - 1, o.optInt("cor")));
    c.wide = o.optBoolean("largo");
    c.button = o.optInt("tecla");
    c.only = only;
    return c;
  }

  /** The name that a button of a real controller has for people. */
  static String button(int key) {
    if (key == 0) return T.s("None");
    String s = android.view.KeyEvent.keyCodeToString(key).replace("KEYCODE_", "").replace("BUTTON_", "").replace("DPAD_", "").replace('_', ' ');
    return s.isEmpty() ? "" + key : s;
  }
}
