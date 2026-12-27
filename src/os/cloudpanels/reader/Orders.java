package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;
import org.json.*;

/**
 * The collections and reading orders made on the iPad, to be read from here in the same order. They
 * come with the shared list and are only looked at: nothing here changes them.
 */
final class Orders {
  /** A comic in its place, or the name of one that is missing. */
  static final class Part {
    String key = "", name = "", missing = "", tip = "", chapter = "";
    long size;
    /** From one, where the part to read of a big volume begins. Zero: all of it. */
    int page, end;
  }

  static final class Order {
    String name = "";
    boolean ordered;
    final List<Part> parts = new ArrayList<>();
  }

  private Orders() {}

  private static File file(Context c) {
    return new File(c.getFilesDir(), "colecoes-do-ipad.json");
  }

  static void keep(Context c, JSONObject shared) {
    File f = file(c);
    if (shared == null || shared.length() == 0) {
      f.delete();
      return;
    }
    try {
      byte[] fresh = shared.toString().getBytes("UTF-8");
      if (!Arrays.equals(fresh, Stash.read(f))) Stash.write(f, fresh);
    } catch (UnsupportedEncodingException never) {
    }
  }

  static void forget(Context c) {
    file(c).delete();
  }

  static boolean any(Context c) {
    return file(c).length() > 2;
  }

  /** Not on the main thread. */
  static List<Order> all(Context c) {
    List<Order> out = new ArrayList<>();
    byte[] b = Stash.read(file(c));
    if (b == null) return out;
    try {
      JSONObject all = new JSONObject(new String(b, "UTF-8"));
      for (Iterator<String> keys = all.keys(); keys.hasNext(); ) {
        JSONObject o = all.optJSONObject(keys.next());
        if (o == null || o.optBoolean("deleted") || o.optString("name").trim().isEmpty()) continue;
        out.add(read(o));
      }
    } catch (Exception unreadable) {
      return out;
    }
    Collections.sort(out, (x, y) -> ArchiveIndex.order(x.name, y.name));
    return out;
  }

  static Order read(JSONObject o) {
    Order order = new Order();
    order.name = o.optString("name").trim();
    order.ordered = o.optBoolean("ordered");
    JSONArray comics = o.optJSONArray("comics"), missing = o.optJSONArray("missing"), notes = o.optJSONArray("notes");
    int n = comics == null ? 0 : comics.length();
    Part[] at = new Part[n];
    for (int i = 0; i < n; i++) {
      JSONObject x = comics.optJSONObject(i);
      if (x == null) continue;
      at[i] = new Part();
      at[i].key = x.optString("id");
      at[i].name = x.optString("name");
      at[i].size = x.optLong("size");
    }
    for (int i = 0; notes != null && i < notes.length(); i++) {
      JSONObject x = notes.optJSONObject(i);
      int k = x == null ? -1 : x.optInt("at", -1);
      if (k < 0 || k >= n || at[k] == null) continue;
      at[k].tip = x.optString("text").trim();
      at[k].chapter = x.optString("chapter").trim();
      at[k].page = Math.max(0, x.optInt("page"));
      at[k].end = Math.max(0, x.optInt("endPage"));
    }
    for (int i = 0; i <= n; i++) {
      for (int m = 0; missing != null && m < missing.length(); m++) {
        JSONObject x = missing.optJSONObject(m);
        int before = x == null ? -2 : x.optInt("at", -1);
        if (before != (i == n ? -1 : i) || x.optString("title").trim().isEmpty()) continue;
        Part gap = new Part();
        gap.missing = x.optString("title").trim();
        order.parts.add(gap);
      }
      if (i < n && at[i] != null) order.parts.add(at[i]);
    }
    return order;
  }
}
