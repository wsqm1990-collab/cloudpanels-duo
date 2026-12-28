package os.cloudpanels.brisa;

import android.content.SharedPreferences;
import java.io.File;
import java.util.*;
import org.json.*;

/** Drawings kept together in the gallery. The files do not change: this is only a list of who is with whom. */
final class Piles {
  private static final String KEY = "pilhasBrisa";

  private Piles() {}

  /** The name of the pile of each file that is in one. */
  static Map<String, String> all(SharedPreferences p) {
    Map<String, String> m = new TreeMap<>();
    try {
      JSONObject o = new JSONObject(p.getString(KEY, "{}"));
      for (Iterator<String> i = o.keys(); i.hasNext(); ) {
        String f = i.next();
        m.put(f, o.getString(f));
      }
    } catch (JSONException e) {
      return new TreeMap<>();
    }
    return m;
  }

  static List<String> names(SharedPreferences p) {
    TreeSet<String> s = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    s.addAll(all(p).values());
    return new ArrayList<>(s);
  }

  /** Null: back to the gallery, in no pile. */
  static void put(SharedPreferences p, Collection<String> files, String name) {
    Map<String, String> m = all(p);
    for (String f : files)
      if (name == null) m.remove(f);
      else m.put(f, name);
    keep(p, m);
  }

  static void rename(SharedPreferences p, String from, String to) {
    Map<String, String> m = all(p);
    for (Map.Entry<String, String> e : m.entrySet()) if (e.getValue().equals(from)) e.setValue(to);
    keep(p, m);
  }

  /** Forgets the drawings that are no longer here. */
  static void clean(SharedPreferences p, File folder) {
    Map<String, String> m = all(p);
    boolean any = false;
    for (Iterator<String> i = m.keySet().iterator(); i.hasNext(); )
      if (!new File(folder, i.next()).isFile()) {
        i.remove();
        any = true;
      }
    if (any) keep(p, m);
  }

  private static void keep(SharedPreferences p, Map<String, String> m) {
    p.edit().putString(KEY, new JSONObject(m).toString()).apply();
  }

  /** A name as he typed it, short enough for its tile. */
  static String tidy(String s) {
    String t = s.replaceAll("\\s+", " ").trim();
    return t.length() > 40 ? t.substring(0, 40).trim() : t;
  }
}
