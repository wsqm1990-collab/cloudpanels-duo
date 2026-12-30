package os.cloudpanels.play;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * What there is to do in one game: to jump, to talk, to run away. Each thing has its name, its drawing, and what it presses in the
 * console. It is made by the AI when he asks for it, or came with the game; whatever comes from outside is checked here, piece by piece.
 */
final class Plan {
  /** More than these do not fit under two thumbs; and how many of them the thumb reaches without the hand moving, besides the first. */
  static final int MOST = 12, NEAR = 5, STEPS = 6;
  /** The engine has room for so many moves of its own, after the ones that he makes. */
  private static final int CHAINS = 8;
  /** The side to where one looks, and the other one: the last that the thumb went to. They are not buttons of any console. */
  static final int AHEAD = 1 << 14, BEHIND = 1 << 15;
  /** How much of the game the AI said that it knows. */
  static final int NOTHING = 0, SOME = 1, WELL = 2;
  static final int PLAIN = 0xffc5ef62;

  /** One thing to do. */
  static final class Deed {
    /** What is written on it, and the rest of what it does. */
    String label = "", about = "";
    /** The drawing. Empty: its letters. */
    String sign = "";
    /** What it presses: all of one step together, and one step after the other. */
    final List<Integer> steps = new ArrayList<>();
    int way = Combo.HOLD;
    /** One touch leaves it down, and another lets go. */
    boolean stays;
    /** For the hand of the stick. */
    boolean left;
    /** How far from where the thumb rests: 0, under it; 1, around it; 2, as far as it goes. */
    int reach = 1;
    /** Of the same attack made weak, medium or strong, which one it is: 1, 2 or 3. 0: there is only one. */
    int strength;

    /** The same for as long as it presses the same: that is how it finds the place where he left it. */
    String id() {
      StringBuilder s = new StringBuilder("a").append(way);
      for (int b : steps) s.append('-').append(Integer.toHexString(b));
      return s.toString();
    }

    /** Only buttons that are down for as long as the finger is: nobody has to count pictures for it. */
    boolean plain() {
      return way == Combo.HOLD && steps.size() == 1 && !sided();
    }

    boolean sided() {
      for (int b : steps) if ((b & (AHEAD | BEHIND)) != 0) return true;
      return false;
    }

    int bits() {
      return plain() ? steps.get(0) : 0;
    }

    /** For the engine, to who looks to one side. */
    Combo combo(boolean right) {
      Combo c = new Combo(id() + (right ? "r" : "l"));
      for (int b : steps) c.steps.add(sides(b, right));
      c.way = way;
      c.pace = way == Combo.AGAIN ? 0 : 1;
      return c;
    }
  }

  static int sides(int b, boolean right) {
    int out = b & ~(AHEAD | BEHIND);
    if ((b & AHEAD) != 0) out |= 1 << (right ? Machine.RIGHT : Machine.LEFT);
    if ((b & BEHIND) != 0) out |= 1 << (right ? Machine.LEFT : Machine.RIGHT);
    return out;
  }

  /** What the game is called, and something worth knowing before playing. */
  String game = "", tip = "";
  int known = WELL;
  /** The one of the game. */
  int color = PLAIN;
  /** Up, down and the sides, and nothing in between. */
  boolean four;
  /** What the stick also holds when it is pushed all the way, and what that does. */
  int far;
  String farther = "";
  /** The game wants the stick of the PlayStation, and not the cross. */
  boolean analog;
  /** Two rows of equal ones, as in the arcades, and not one large with the others around it: where all of them are used the same. */
  boolean rows;
  /** So many in the two rows; and around them, no more than so many. */
  static final int ROWS = 6, AROUND = 4;
  /** Made for the controller of six buttons of the Mega Drive. */
  boolean six;
  /** It came with the app. */
  boolean ours;
  final List<Deed> deeds = new ArrayList<>();

  /** The things to do. stick: there is one on the screen, and pushing it all the way does the rest; without it, that is one more button. */
  List<Deed> deeds(boolean stick) {
    if (stick || far == 0) return deeds;
    int near = 0;
    for (Deed d : deeds) {
      if (d.plain() && d.steps.get(0) == far) return deeds;
      if (!d.left && d.reach == 1) near++;
    }
    Deed run = new Deed();
    run.label = farther.isEmpty() ? T.s("Run") : farther;
    run.sign = "run";
    run.steps.add(far);
    run.reach = !rows && near < NEAR ? 1 : 2;
    List<Deed> l = new ArrayList<>(deeds);
    int at = 0;
    while (at < l.size() && !l.get(at).left && l.get(at).reach <= run.reach) at++;
    l.add(at, run);
    return l;
  }

  // ---- For the engine -----------------------------------------------------------------------------------------

  /** The ones that it has to count pictures for, after the ones that he made. Of one that depends on the side, two: to the right, and to the left. */
  List<Combo> chains() {
    List<Combo> l = new ArrayList<>();
    for (Deed d : deeds) {
      if (d.plain()) continue;
      l.add(d.combo(true));
      if (d.sided()) l.add(d.combo(false));
    }
    return l;
  }

  /** Which one of them it is, with so many of his before. */
  int at(Deed which, int before) {
    for (Deed d : deeds) {
      if (d == which) return before;
      if (!d.plain()) before += d.sided() ? 2 : 1;
    }
    return -1;
  }

  // ---- What it presses, in words ----------------------------------------------------------------------------

  /** The name of a button for who does not have the drawing of it: the ones that the AI may use, and no other. */
  static String name(Machine.Knob k) {
    switch (k.name) {
      case "□": return "SQUARE";
      case "✕": return "CROSS";
      case "○": return "CIRCLE";
      case "△": return "TRIANGLE";
      case "●": return "FIRE";
      default: return k.name;
    }
  }

  static List<Machine.Knob> knobs(Machine m, boolean six) {
    List<Machine.Knob> l = new ArrayList<>();
    for (Machine.Knob[] k : new Machine.Knob[][] {m.face(six), m.shoulders(), m.middle(six)}) Collections.addAll(l, k);
    return l;
  }

  private static int bit(Machine m, boolean six, String s) {
    switch (s) {
      case "UP": return 1 << Machine.UP;
      case "DOWN": return 1 << Machine.DOWN;
      case "LEFT": return 1 << Machine.LEFT;
      case "RIGHT": return 1 << Machine.RIGHT;
      case "FORWARD": return AHEAD;
      case "BACK": return BEHIND;
    }
    for (Machine.Knob k : knobs(m, six)) if (name(k).equals(s) || k.name.equals(s)) return 1 << k.bit;
    return 0;
  }

  /** "L+R", or "DOWN, DOWN+FORWARD, FORWARD+A". Empty: something in it does not exist in this console. */
  static List<Integer> steps(Machine m, boolean six, String s) {
    List<Integer> out = new ArrayList<>();
    for (String step : s.toUpperCase(Locale.US).split(",")) {
      int bits = 0;
      for (String one : step.split("\\+")) {
        String t = one.trim().replaceAll("[^A-Z0-9□✕○△●]", "");
        if (t.isEmpty()) continue;
        int b = bit(m, six, t);
        if (b == 0) return new ArrayList<>();
        bits |= b;
      }
      if (bits != 0 && out.size() < STEPS) out.add(bits);
    }
    return out;
  }

  private static String written(Machine m, boolean six, List<Integer> steps) {
    StringBuilder s = new StringBuilder();
    for (int b : steps) {
      if (s.length() > 0) s.append(", ");
      String plus = "";
      for (String d : new String[] {"UP", "DOWN", "LEFT", "RIGHT", "FORWARD", "BACK"})
        if ((b & bit(m, six, d)) != 0) {
          s.append(plus).append(d);
          plus = "+";
        }
      for (Machine.Knob k : knobs(m, six))
        if ((b & 1 << k.bit) != 0) {
          s.append(plus).append(name(k));
          plus = "+";
        }
    }
    return s.toString();
  }

  /** For him: "L + R", with the arrows and the drawings of the console. */
  static String told(Machine m, boolean six, Deed d) {
    StringBuilder s = new StringBuilder();
    for (int b : d.steps) {
      if (s.length() > 0) s.append("  ");
      String t = Combo.step(m, six, sides(b, true));
      s.append(t.replace("+", " + "));
    }
    return s + (d.way == Combo.AGAIN ? " »" : "");
  }

  // ---- What came from outside ----------------------------------------------------------------------------------

  /** Whatever is not as it should be is left out. Null: nothing was left. */
  static Plan read(JSONObject o, Machine m, boolean six) {
    Plan p = new Plan();
    p.six = six;
    p.game = cut(o.optString("game"), 60);
    p.tip = cut(o.optString("tip"), 200);
    String k = o.optString("known");
    p.known = "no".equals(k) ? NOTHING : "partly".equals(k) ? SOME : WELL;
    p.color = color(o.optString("color"));
    p.four = "4".equals(o.optString("stick").trim());
    p.analog = false; // Of when there was a console with a stick.
    p.rows = "rows".equals(o.optString("arrangement"));
    List<Integer> f = steps(m, six, o.optString("full_push"));
    if (f.size() == 1 && (f.get(0) & (AHEAD | BEHIND | 15 << Machine.UP)) == 0) {
      p.far = f.get(0);
      p.farther = cut(o.optString("full_push_label"), 24);
    }
    JSONArray a = o.optJSONArray("buttons");
    Set<String> seen = new HashSet<>();
    List<Deed> above = new ArrayList<>();
    int chains = 0;
    for (int i = 0; a != null && i < Math.min(40, a.length()); i++) {
      JSONObject q = a.optJSONObject(i);
      Deed d = q == null ? null : deed(q, m, six);
      if (d == null || !seen.add(d.id())) continue;
      if (!d.plain() && (chains += d.sided() ? 2 : 1) > CHAINS) continue;
      (middle(m, six, d) ? above : p.deeds).add(d);
    }
    // One that only uses the stick, and the button that begins: then that one is under the thumb.
    if (p.deeds.isEmpty() && !above.isEmpty()) p.deeds.add(above.remove(above.size() - 1));
    if (p.deeds.isEmpty()) return null;
    p.settle();
    for (Deed d : above) d.reach = 1;
    p.deeds.addAll(above);
    return p;
  }

  /**
   * Whatever the AI said, only one is under the thumb, no more than five are around it, and the others are farther: the nearest first,
   * and in the order in which they came.
   */
  void settle() {
    Deed first = null;
    for (Deed d : deeds) if (d.reach == 0 && !d.left && first == null) first = d;
    for (Deed d : deeds) if (!d.left && first == null) first = d;
    if (first == null) (first = deeds.get(0)).left = false;
    int left = 0;
    for (Deed d : deeds) if (d.left && ++left > 3) d.left = false; // The thumb of the stick has enough to do.
    int in = 0;
    if (rows) for (Deed d : deeds) if (!d.left && d.reach < 2) d.reach = ++in <= ROWS ? 1 : 2;
    rows &= in > 3;
    if (rows) {
      // In the order in which they came, the row above first; and what is not of them, or does not fit, around them.
      Collections.sort(deeds, (x, y) -> (x.left ? 3 : x.reach) - (y.left ? 3 : y.reach));
      int around = 0, other = 0;
      for (Iterator<Deed> i = deeds.iterator(); i.hasNext(); ) {
        Deed d = i.next();
        if (d.left ? ++other > 2 : d.reach == 2 && ++around > AROUND) i.remove();
      }
      return;
    }
    for (Deed d : deeds) d.reach = d == first ? 0 : Math.max(1, d.reach);
    Deed one = first;
    Collections.sort(deeds, (x, y) -> (x == one ? -1 : x.left ? 3 : x.reach) - (y == one ? -1 : y.left ? 3 : y.reach));
    int near = 0, all = 0;
    for (Iterator<Deed> i = deeds.iterator(); i.hasNext(); ) {
      Deed d = i.next();
      if (++all > MOST) {
        i.remove();
        continue;
      }
      if (d == first || d.left) continue;
      // With room to spare around the thumb, nothing has to be far.
      d.reach = ++near <= NEAR ? 1 : 2;
    }
  }

  private static Deed deed(JSONObject q, Machine m, boolean six) {
    Deed d = new Deed();
    d.steps.addAll(steps(m, six, q.optString("press")));
    if (d.steps.isEmpty()) return null;
    d.label = cut(q.optString("label"), 14);
    d.about = cut(q.optString("does"), 90);
    String s = q.optString("sign").trim().toLowerCase(Locale.US);
    if (Signs.has(s)) d.sign = s;
    String mode = q.optString("mode");
    if (d.steps.size() > 1) d.way = Combo.ONCE;
    else if ("turbo".equals(mode)) d.way = Combo.AGAIN;
    else d.stays = "toggle".equals(mode);
    d.left = "left".equals(q.optString("hand"));
    String r = q.optString("reach");
    d.reach = "main".equals(r) ? 0 : "far".equals(r) ? 2 : 1;
    d.strength = Math.max(0, Math.min(3, q.optInt("strength")));
    if (d.label.isEmpty() && d.sign.isEmpty()) d.label = cut(told(m, six, d), 14);
    return d;
  }

  /** One of the ones of the middle of the console. */
  static boolean middle(Machine m, boolean six, Deed d) {
    if (d.steps.size() != 1) return false;
    for (Machine.Knob k : m.middle(six)) if (d.steps.get(0) == 1 << k.bit) return true;
    return false;
  }

  /** In one line, without what is not to be read. */
  private static String cut(String s, int most) {
    if ("null".equals(s)) return "";
    s = s.replaceAll("[\\p{Cntrl}\\s]+", " ").trim();
    if (s.length() <= most) return s;
    int at = s.lastIndexOf(' ', most);
    return s.substring(0, at > most / 2 ? at : most).trim();
  }

  /** One that is seen over any picture: with light, and neither grey nor blinding. */
  private static int color(String s) {
    s = s.trim();
    if (!s.matches("#[0-9a-fA-F]{6}")) return PLAIN;
    float[] h = new float[3];
    int c = (int) Long.parseLong("ff" + s.substring(1), 16);
    if (c == 0xfff2f5f9) return c;
    Color.colorToHSV(c, h);
    if (h[1] < .12f) return 0xfff2f5f9;
    if (h[1] >= .415f && h[1] <= .785f && h[2] >= .93f) return c;
    h[1] = Math.max(.42f, Math.min(.78f, h[1]));
    h[2] = Math.max(.94f, h[2]);
    return Color.HSVToColor(h);
  }

  // ---- Where it is kept -------------------------------------------------------------------------------------------

  JSONObject write(Machine m) {
    try {
      JSONArray a = new JSONArray();
      for (Deed d : deeds)
        a.put(new JSONObject().put("label", d.label).put("does", d.about).put("sign", d.sign).put("press", written(m, six, d.steps))
            .put("mode", d.way == Combo.AGAIN ? "turbo" : d.stays ? "toggle" : d.steps.size() > 1 ? "sequence" : "hold").put("reach", d.reach == 0 ? "main" : d.reach == 1 ? "near" : "far").put("hand", d.left ? "left" : "right").put("strength", d.strength));
      return new JSONObject().put("game", game).put("known", known == NOTHING ? "no" : known == SOME ? "partly" : "yes").put("color", String.format("#%06x", color & 0xffffff))
          .put("arrangement", rows ? "rows" : "thumb").put("stick", four ? "4" : "8").put("analog", analog).put("full_push", far == 0 ? "" : written(m, six, Collections.singletonList(far))).put("full_push_label", farther).put("tip", tip).put("six_buttons", six).put("buttons", a);
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  private static String place(String id) {
    return "plano-" + id;
  }

  /** The one of this game. Null: it has none yet. */
  static Plan load(SharedPreferences p, String id, Machine m) {
    String s = p.getString(place(id), null);
    if (s == null) return null;
    try {
      JSONObject o = new JSONObject(s);
      return read(o, m, o.optBoolean("six_buttons"));
    } catch (JSONException broken) {
      android.util.Log.w("duo", "plano", broken);
      return null;
    }
  }

  static void save(SharedPreferences p, String id, Machine m, Plan plan) {
    SharedPreferences.Editor e = p.edit();
    if (plan == null) e.remove(place(id));
    else e.putString(place(id), plan.write(m).toString());
    e.commit();
  }

  /** The ones that came with the app, for the games that came with it. Null: this is another game. */
  static Plan ready(Context c, java.io.File game, Machine m) {
    java.io.File in = game.getParentFile();
    if (in == null || !"livres".equals(in.getName())) return null;
    try (java.io.InputStream f = c.getAssets().open("jogos/controles.json")) {
      JSONObject o = new JSONObject(new String(Covers.all(f), "UTF-8")).optJSONObject(game.getName());
      if (o == null) return null;
      Plan p = read(o, m, o.optBoolean("six_buttons"));
      if (p == null) return null;
      // Their words are in the languages of the app.
      for (Deed d : p.deeds) {
        d.label = T.of(d.label);
        d.about = T.of(d.about);
      }
      p.farther = T.of(p.farther);
      p.tip = T.of(p.tip);
      p.ours = true;
      return p;
    } catch (java.io.IOException | JSONException e) {
      android.util.Log.w("duo", "controles", e);
      return null;
    }
  }

  /** How many times each one was pressed. */
  static Map<String, Integer> used(SharedPreferences p, String id) {
    Map<String, Integer> m = new HashMap<>();
    try {
      JSONObject o = new JSONObject(p.getString("uso-" + id, "{}"));
      for (Iterator<String> i = o.keys(); i.hasNext(); ) {
        String k = i.next();
        m.put(k, o.optInt(k));
      }
    } catch (JSONException broken) {
      android.util.Log.w("duo", "uso", broken);
    }
    return m;
  }

  static void used(SharedPreferences p, String id, Map<String, Integer> m) {
    p.edit().putString("uso-" + id, new JSONObject(m).toString()).commit();
  }

  /** How the console looks in a game: as it was; of one of the materials of the app; or only the game, with buttons that float over it. */
  static final int ERA = 0, BODY = 1, AIR = 2;

  /** As he said for this game, or for all of them. */
  static int look(SharedPreferences p, String id) {
    String s = p.getString("estilo-" + id, p.getString("estilo", ""));
    return s.equals("livre") ? AIR : s.equals("corpo") ? BODY : ERA;
  }

  static void look(SharedPreferences p, String id, int how) {
    p.edit().putString("estilo-" + id, how == AIR ? "livre" : how == BODY ? "corpo" : "era").commit();
  }

  /** The first time with the consoles as they were, they are seen in every game; but the games with a controller of his own keep it. */
  static void fresh(SharedPreferences p) {
    if (p.getBoolean("era-vista", false)) return;
    SharedPreferences.Editor e = p.edit().putBoolean("era-vista", true).remove("estilo");
    for (String key : p.getAll().keySet())
      if (key.startsWith("estilo-") && !p.contains("plano-" + key.substring(7)) && !p.contains("roupa-" + key.substring(7))) e.remove(key);
    e.commit();
  }

  // ---- Without anybody to ask ---------------------------------------------------------------------------------------

  /** What the last step of a sequence of a game is for whoever hears the screen, or reads the list. */
  String whole(Deed d) {
    return d.about.isEmpty() ? d.label : d.label.isEmpty() ? d.about : d.label + ": " + d.about;
  }

  static String sure(int known) {
    return known == WELL ? "" : known == SOME ? T.s("The AI knows a little of this game: try it before you keep it.") : T.s("The AI does not know this game: this is a guess by the picture and by the kind of game.");
  }
}
