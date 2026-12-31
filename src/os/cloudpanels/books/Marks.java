package os.cloudpanels.books;

import java.io.File;
import java.util.*;
import org.json.*;

/** What he left in a book, and what was counted in it: a file for each one. */
final class Marks {
  static final class Mark {
    int part, at;
    /** In a PDF, in which of its two ways it was made, and the page of the file. Below zero: it is not of a PDF. */
    int view, leaf = -1;
    /** How the page began. */
    String words = "";
    long when;
  }

  private final File file;
  /** In the order of the book. */
  final List<Mark> all = new ArrayList<>();
  private JSONObject counts = new JSONObject();
  private JSONArray letters, begins;
  /** The chapters that were found by their titles, in a book that does not say which ones it has. */
  private JSONArray found;

  synchronized void chapters(List<Volume.Chapter> l) {
    found = new JSONArray();
    try {
      for (Volume.Chapter c : l) found.put(new JSONArray().put(c.name).put(c.part).put(c.at == null ? "" : c.at));
    } catch (RuntimeException e) {
      found = null;
    }
  }

  List<Volume.Chapter> chapters(int parts) {
    List<Volume.Chapter> l = new ArrayList<>();
    for (int i = 0; found != null && i < found.length(); i++) {
      JSONArray c = found.optJSONArray(i);
      if (c != null && c.optInt(1) < parts) l.add(new Volume.Chapter(c.optString(0), 0, c.optInt(1), c.optString(2).isEmpty() ? null : c.optString(2)));
    }
    return l;
  }

  /** Not on the main thread. */
  Marks(File f) {
    file = f;
    byte[] b = Books.read(f);
    if (b == null) return;
    try {
      JSONObject o = new JSONObject(new String(b, "UTF-8"));
      JSONArray a = o.optJSONArray("marcas");
      for (int i = 0; a != null && i < a.length(); i++) {
        JSONObject x = a.getJSONObject(i);
        Mark m = new Mark();
        m.part = x.optInt("p");
        m.at = x.optInt("a");
        m.words = x.optString("t");
        m.when = x.optLong("q");
        m.view = x.optInt("v");
        m.leaf = x.optInt("l", -1);
        all.add(m);
      }
      if (o.optJSONObject("contas") != null) counts = o.getJSONObject("contas");
      letters = o.optJSONArray("letras");
      begins = o.optJSONArray("lugares");
      found = o.optJSONArray("titulos");
    } catch (Exception e) {
      android.util.Log.w("duo", "marcas", e);
    }
  }

  synchronized byte[] bytes() {
    try {
      JSONObject o = new JSONObject();
      JSONArray a = new JSONArray();
      for (Mark m : all) {
        JSONObject x = new JSONObject().put("p", m.part).put("a", m.at).put("t", m.words).put("q", m.when);
        a.put(m.leaf < 0 ? x : x.put("v", m.view).put("l", m.leaf));
      }
      return o.put("marcas", a).put("contas", counts).put("letras", letters).put("lugares", begins).put("titulos", found).toString().getBytes("UTF-8");
    } catch (Exception e) {
      return null;
    }
  }

  void keep(Books b) {
    final byte[] now = bytes();
    if (now != null) b.disk.execute(() -> Books.write(file, now));
  }

  /** The mark in this stretch of a piece. Null: there is none. */
  Mark in(int part, int from, int to) {
    for (Mark m : all) if (m.part == part && m.at >= from && m.at < Math.max(to, from + 1)) return m;
    return null;
  }

  /** The ones that were made while the PDF was read in the other way find their places in this one. flow: null when it is by pages. */
  void turn(Flow flow) throws Exception {
    for (Mark m : all) {
      if (m.leaf < 0 || m.view == (flow == null ? Book.PAGES : Book.WORDS)) continue;
      if (flow == null) {
        m.part = m.leaf;
        m.at = 0;
        m.view = Book.PAGES;
      } else {
        m.part = flow.piece(m.leaf);
        m.at = flow.place(m.part, m.leaf);
        m.view = Book.WORDS;
      }
    }
    Collections.sort(all, (a, b) -> a.part != b.part ? a.part - b.part : a.at - b.at);
  }

  /** leaf: the page of the file, in a PDF. */
  void add(int part, int at, String words, int view, int leaf) {
    Mark m = new Mark();
    m.view = view;
    m.leaf = leaf;
    m.part = part;
    m.at = at;
    m.words = words;
    m.when = System.currentTimeMillis();
    int i = 0;
    while (i < all.size() && (all.get(i).part < part || all.get(i).part == part && all.get(i).at < at)) i++;
    synchronized (this) {
      all.add(i, m);
    }
  }

  synchronized void remove(Mark m) {
    all.remove(m);
  }

  // ---- What was counted ----------------------------------------------------------------------------------------------------

  private static JSONArray array(int[] a) {
    JSONArray j = new JSONArray();
    for (int i : a) j.put(i);
    return j;
  }

  private static int[] ints(JSONArray j, int n) {
    if (j == null || j.length() != n) return null;
    int[] a = new int[n];
    for (int i = 0; i < n; i++) a[i] = j.optInt(i);
    return a;
  }

  /** Fills in what is known since another day. Whether the pages of this look were counted. */
  synchronized boolean tell(Where w, String look) {
    int[] l = ints(letters, w.letters.length), s = ints(begins, w.begins.length);
    if (l != null && s != null) {
      System.arraycopy(l, 0, w.letters, 0, l.length);
      System.arraycopy(s, 0, w.begins, 0, s.length);
    }
    JSONArray c = counts.optJSONArray(look);
    int[] p = c == null ? null : ints(c.optJSONArray(0), w.letters.length), t = c == null ? null : ints(c.optJSONArray(1), w.begins.length);
    w.starts = p == null ? null : t;
    w.pages = p;
    return p != null;
  }

  synchronized void counted(Where w, String look) {
    try {
      // Only the last looks: he does not go back to the others.
      if (counts.length() > 7) counts = new JSONObject();
      counts.put(look, new JSONArray().put(array(w.pages)).put(array(w.starts)));
      letters = array(w.letters);
      begins = array(w.begins);
    } catch (JSONException e) {
      android.util.Log.w("duo", "marcas", e);
    }
  }
}
