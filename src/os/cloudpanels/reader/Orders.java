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
    /** When it is in separate stretches: the first page and the last of each, and what begins there. */
    final List<int[]> stretches = new ArrayList<>();
    final List<String> heads = new ArrayList<>();
    /** It was made here, from the volume itself: see Tomes. */
    boolean exact;

    /** The stretch that a page, from 1, is in. -1: none of them. */
    int in(int n) {
      for (int i = 0; i < stretches.size(); i++) if (n >= stretches.get(i)[0] && n <= stretches.get(i)[1]) return i;
      return -1;
    }

    /** What a tip says, as the iPad and this tablet write it. */
    void told(JSONObject x) {
      tip = x.optString("text").trim();
      chapter = x.optString("chapter").trim();
      page = Math.max(0, x.optInt("page"));
      end = Math.max(0, x.optInt("endPage"));
      stretches.clear();
      heads.clear();
      JSONArray all = x.optJSONArray("parts");
      for (int i = 0; all != null && i < all.length(); i++) {
        JSONObject p = all.optJSONObject(i);
        if (p == null || p.optInt("page") < 1 || p.optInt("endPage") < p.optInt("page")) continue;
        stretches.add(new int[] {p.optInt("page"), p.optInt("endPage")});
        heads.add(p.optString("chapter").trim());
      }
      if (stretches.isEmpty() && page > 0 && end >= page) {
        stretches.add(new int[] {page, end});
        heads.add(chapter);
      }
    }
  }

  static final class Order {
    String name = "";
    /** The same on every device, whatever it is called. */
    String id = "";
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
        String id = keys.next();
        JSONObject o = all.optJSONObject(id);
        if (o == null || o.optBoolean("deleted") || o.optString("name").trim().isEmpty()) continue;
        Order one = read(o);
        one.id = id;
        out.add(one);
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
      at[k].told(x);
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
