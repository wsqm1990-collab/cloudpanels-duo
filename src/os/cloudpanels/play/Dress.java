package os.cloudpanels.play;

import android.content.SharedPreferences;
import java.util.*;
import org.json.*;

/**
 * What he made of the buttons of one game: the drawing that he put on each one, its name and its colour. The console, the AI and the
 * combos say how a button begins; this is what he said after them, and it wins. What each button presses never changes here.
 */
final class Dress {
  /** The drawing of who wants only the letters, where there was another drawing. */
  static final String LETTERS = "-";
  /** The drawings that are his own begin like this, and have the name of a file after it. */
  static final String OWN = "meu:";
  /** Up to so many letters are read on a button. */
  static final int LONG = 14;

  static final class Look {
    /** Empty: as it came. */
    String sign = "", name = "";
    /** 0: the one of the game. */
    int color;

    boolean bare() {
      return sign.isEmpty() && name.isEmpty() && color == 0;
    }
  }

  private final Map<String, Look> all = new LinkedHashMap<>();

  /** What tells a button from the others, whatever it looks like: what it presses. */
  static String id(Layout.Key k) {
    return k.combo != null || k.deed != null && !k.deed.plain() ? k.id : "b" + Integer.toHexString(k.bits);
  }

  /** Whether a button may be dressed: not the ones of the app, nor what he walks with. */
  static boolean fits(Layout.Key k) {
    return k.act == 0 && !k.walks();
  }

  /** Null: he said nothing of this one. */
  Look of(Layout.Key k) {
    return fits(k) ? all.get(id(k)) : null;
  }

  /** id: as in id(). Null for what stays as it is. */
  void put(String id, String sign, String name, Integer color) {
    Look was = all.get(id), l = new Look();
    if (was == null) was = l;
    l.sign = sign != null ? sign : was.sign;
    l.name = name == null ? was.name : name.length() > LONG ? name.substring(0, LONG).trim() : name;
    l.color = color != null ? color : was.color;
    // Another drawing, and what was written for the one of before does not serve any more.
    if (sign != null && name == null && !sign.equals(was.sign)) l.name = "";
    if (l.bare()) all.remove(id);
    else all.put(id, l);
  }

  /** Every button as it came. */
  void clear() {
    all.clear();
  }

  boolean empty() {
    return all.isEmpty();
  }

  /** The drawings of his that are in use here. */
  Set<String> signs() {
    Set<String> s = new HashSet<>();
    for (Look l : all.values()) if (l.sign.startsWith(OWN)) s.add(l.sign);
    return s;
  }

  // ---- Where it is kept ---------------------------------------------------------------------------------------

  private static String place(String game) {
    return "roupa-" + game;
  }

  /** Null: in this game he never made a controller of his own. */
  static Dress load(SharedPreferences p, String game) {
    String s = p.getString(place(game), null);
    if (s == null) return null;
    Dress d = new Dress();
    try {
      JSONObject o = new JSONObject(s);
      for (Iterator<String> i = o.keys(); i.hasNext(); ) {
        String id = i.next();
        JSONArray a = o.optJSONArray(id);
        if (a == null) continue;
        Look l = new Look();
        l.sign = a.optString(0);
        l.name = a.optString(1);
        l.color = a.optInt(2);
        if (!l.sign.isEmpty() && !l.sign.equals(LETTERS) && !l.sign.startsWith(OWN) && !Signs.has(l.sign)) l.sign = "";
        if (!l.bare()) d.all.put(id, l);
      }
    } catch (JSONException broken) {
      android.util.Log.w("duo", "roupa", broken);
    }
    return d;
  }

  void save(SharedPreferences p, String game) {
    try {
      JSONObject o = new JSONObject();
      for (Map.Entry<String, Look> e : all.entrySet()) o.put(e.getKey(), new JSONArray().put(e.getValue().sign).put(e.getValue().name).put(e.getValue().color));
      p.edit().putString(place(game), o.toString()).commit();
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  static void forget(SharedPreferences p, String game) {
    p.edit().remove(place(game)).commit();
  }
}
