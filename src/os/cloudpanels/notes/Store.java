package os.cloudpanels.notes;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/** The agenda and the lists. All of it is in memory, and each change goes to a file at once. */
public final class Store {
  static final int ONCE = 0, DAILY = 1, WORK = 2, WEEKLY = 3, MONTHLY = 4, YEARLY = 5;
  static final String[] REPEATS = {T.s("Does not repeat"), T.s("Every day"), T.s("Monday to Friday"), T.s("Every week"), T.s("Every month"), T.s("Every year")};
  /** The colours of what is written down. */
  static final int[] COLORS = {0xff8fd3ff, 0xffc5ef62, 0xffffa06a, 0xffff8fa3, 0xffc9a4ff, 0xffffd166, 0xff7fe0c3, 0xffb8c4d4};

  /** Something with a day: at an hour or the whole of it, once or again and again. */
  static final class Item {
    String id = UUID.randomUUID().toString(), title = "", note = "";
    /** last: the last day of something that takes many. until: when it stops repeating; 0: never. */
    int day, last, from = -1, to = -1, repeat, until, color = COLORS[0];
    /** Minutes before. -1: it is quiet. */
    int warn = -1;
    /** It rings until somebody comes. */
    boolean loud;
    /** It has a box to tick. */
    boolean task;
    final Set<Integer> done = new HashSet<>(), skip = new HashSet<>();
    /** Comes from this list. Null: only in the agenda. */
    List_ list;
    Row row;

    boolean on(int d) {
      if (d < day || until > 0 && d > until || skip.contains(d)) return false;
      switch (repeat) {
        case DAILY: return true;
        case WORK: return Days.week(d) > 0 && Days.week(d) < 6;
        case WEEKLY: return (d - day) % 7 == 0;
        case MONTHLY: {
          int[] a = Days.date(day), b = Days.date(d);
          return b[2] == Math.min(a[2], Days.month(b[0], b[1]));
        }
        case YEARLY: {
          int[] a = Days.date(day), b = Days.date(d);
          return a[1] == b[1] && b[2] == Math.min(a[2], Days.month(b[0], b[1]));
        }
        default: return d <= Math.max(day, last);
      }
    }

    boolean ticked(int d) {
      return row != null ? row.done : done.contains(repeat == ONCE ? day : d);
    }

    String when() {
      return from < 0 ? "" : Days.hour(from) + (to > from ? " – " + Days.hour(to) : "");
    }

    Item copy() {
      Item i = new Item();
      i.title = title;
      i.note = note;
      i.day = day;
      i.last = last;
      i.from = from;
      i.to = to;
      i.repeat = repeat;
      i.until = until;
      i.color = color;
      i.warn = warn;
      i.loud = loud;
      i.task = task;
      return i;
    }

    JSONObject write() throws JSONException {
      JSONObject o = new JSONObject().put("id", id).put("t", title).put("d", day).put("c", color);
      if (!note.isEmpty()) o.put("n", note);
      if (last > day) o.put("l", last);
      if (from >= 0) o.put("f", from);
      if (to >= 0) o.put("e", to);
      if (repeat != 0) o.put("r", repeat);
      if (until != 0) o.put("u", until);
      if (warn >= 0) o.put("w", warn);
      if (loud) o.put("a", true);
      if (task) o.put("k", true);
      if (!done.isEmpty()) o.put("ok", new JSONArray(done));
      if (!skip.isEmpty()) o.put("x", new JSONArray(skip));
      return o;
    }

    static Item read(JSONObject o) throws JSONException {
      Item i = new Item();
      i.id = o.getString("id");
      i.title = o.getString("t");
      i.day = o.getInt("d");
      i.color = o.optInt("c", COLORS[0]);
      i.note = o.optString("n");
      i.last = o.optInt("l");
      i.from = o.optInt("f", -1);
      i.to = o.optInt("e", -1);
      i.repeat = Math.max(0, Math.min(5, o.optInt("r")));
      i.until = o.optInt("u");
      i.warn = o.optInt("w", -1);
      i.loud = o.optBoolean("a");
      i.task = o.optBoolean("k");
      numbers(o.optJSONArray("ok"), i.done);
      numbers(o.optJSONArray("x"), i.skip);
      return i;
    }

    private static void numbers(JSONArray a, Set<Integer> to) {
      for (int i = 0; a != null && i < a.length(); i++) to.add(a.optInt(i));
    }
  }

  /** One line of a list. */
  static final class Row {
    String id = UUID.randomUUID().toString(), text = "";
    boolean done;
    /** With a day it shows in the agenda too. 0: none. */
    int day, at = -1, warn = -1;
  }

  /** A list to tick off: the shopping, what to draw, what to read. */
  static final class List_ {
    String id = UUID.randomUUID().toString(), name = "";
    int color = COLORS[1];
    final List<Row> rows = new ArrayList<>();

    int left() {
      int n = 0;
      for (Row r : rows) if (!r.done) n++;
      return n;
    }
  }

  private static Store instance;
  private final Context app;
  private final File folder;
  final List<Item> items = new ArrayList<>();
  final List<List_> lists = new ArrayList<>();
  private final ExecutorService disk = Executors.newSingleThreadExecutor();
  private final Handler main = new Handler(Looper.getMainLooper());
  /** Something could not be read: it is not written over. */
  private boolean hurtItems, hurtLists;
  /** Who is told when something changes. */
  Runnable heard;

  /** On the main thread. It reads its small files the first time. */
  public static synchronized Store of(Context c) {
    if (instance == null) instance = new Store(c.getApplicationContext());
    return instance;
  }

  private Store(Context c) {
    app = c;
    folder = new File(c.getFilesDir(), "escrita");
    folder.mkdirs();
    try {
      JSONObject o = open("agenda.json");
      JSONArray a = o == null ? null : o.getJSONArray("itens");
      for (int i = 0; a != null && i < a.length(); i++) items.add(Item.read(a.getJSONObject(i)));
    } catch (IOException | JSONException e) {
      hurtItems = !keep("agenda.json");
    }
    try {
      JSONObject o = open("listas.json");
      JSONArray a = o == null ? null : o.getJSONArray("listas");
      for (int i = 0; a != null && i < a.length(); i++) {
        JSONObject l = a.getJSONObject(i);
        List_ x = new List_();
        x.id = l.getString("id");
        x.name = l.getString("nome");
        x.color = l.optInt("cor", x.color);
        JSONArray r = l.getJSONArray("linhas");
        for (int j = 0; j < r.length(); j++) {
          JSONObject q = r.getJSONObject(j);
          Row w = new Row();
          w.id = q.getString("id");
          w.text = q.getString("t");
          w.done = q.optBoolean("ok");
          w.day = q.optInt("d");
          w.at = q.optInt("f", -1);
          w.warn = q.optInt("w", -1);
          x.rows.add(w);
        }
        lists.add(x);
      }
    } catch (IOException | JSONException e) {
      hurtLists = !keep("listas.json");
    }
  }

  /** A file that did not open is put aside, not lost. */
  private boolean keep(String name) {
    return new File(folder, name).renameTo(new File(folder, name + ".estragado"));
  }

  private JSONObject open(String name) throws IOException, JSONException {
    File f = new File(folder, name);
    if (!f.isFile()) return null;
    byte[] b = new byte[(int) Math.min(f.length(), 16 << 20)];
    try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
      in.readFully(b);
    }
    return new JSONObject(new String(b, "UTF-8"));
  }

  static void save(File to, String text) throws IOException {
    File t = new File(to + ".part");
    try (FileOutputStream o = new FileOutputStream(t)) {
      o.write(text.getBytes("UTF-8"));
      o.getFD().sync();
    }
    if (!t.renameTo(to)) throw new IOException();
  }

  /** After any change. */
  void changed() {
    changed(true);
  }

  /** tell: whether the screen must be made again. */
  void changed(boolean tell) {
    try {
      JSONArray a = new JSONArray(), b = new JSONArray();
      for (Item i : items) a.put(i.write());
      for (List_ l : lists) {
        JSONArray r = new JSONArray();
        for (Row w : l.rows) {
          JSONObject q = new JSONObject().put("id", w.id).put("t", w.text);
          if (w.done) q.put("ok", true);
          if (w.day != 0) q.put("d", w.day).put("f", w.at).put("w", w.warn);
          r.put(q);
        }
        b.put(new JSONObject().put("id", l.id).put("nome", l.name).put("cor", l.color).put("linhas", r));
      }
      String x = new JSONObject().put("v", 1).put("itens", a).toString(), y = new JSONObject().put("v", 1).put("listas", b).toString();
      disk.execute(
          () -> {
            try {
              if (!hurtItems) save(new File(folder, "agenda.json"), x);
              if (!hurtLists) save(new File(folder, "listas.json"), y);
            } catch (IOException e) {
              return; // What is in memory goes with the next change.
            }
          });
    } catch (JSONException never) {
      return; // Plain words and numbers.
    }
    Bell.plan(app);
    if (tell && heard != null) main.post(heard);
  }

  // ---- What there is in a day ----------------------------------------------------------------------

  /** In the order of the hours; what takes the whole day comes first. The lines of the lists with a day come too. */
  List<Item> day(int d) {
    List<Item> v = new ArrayList<>();
    for (Item i : items) if (i.on(d)) v.add(i);
    for (List_ l : lists)
      for (Row r : l.rows) if (r.day == d) v.add(of(l, r));
    Collections.sort(v, (a, b) -> a.from != b.from ? Integer.compare(a.from, b.from) : a.title.compareToIgnoreCase(b.title));
    return v;
  }

  static Item of(List_ l, Row r) {
    Item i = new Item();
    i.id = r.id;
    i.title = r.text;
    i.day = i.last = r.day;
    i.from = r.at;
    i.warn = r.warn;
    i.color = l.color;
    i.task = true;
    i.list = l;
    i.row = r;
    return i;
  }

  void tick(Item i, int d, boolean yes) {
    if (i.row != null) i.row.done = yes;
    else {
      int at = i.repeat == ONCE ? i.day : d;
      if (yes) i.done.add(at);
      else i.done.remove(at);
    }
    changed();
  }

  /** What comes next today, for the first screen. Null: nothing more. */
  public String[] next() {
    int d = Days.today(), now = Days.now(), left = 0;
    Item best = null;
    for (Item i : day(d)) {
      if (i.task && i.ticked(d)) continue;
      left++;
      if (best == null && (i.from >= now || i.to > now)) best = i;
      if (best == null && i.from < 0 && left == 1) best = i;
    }
    if (best == null) return left == 0 ? null : new String[] {left + (left == 1 ? T.s(" thing for today") : T.s(" things for today")), ""};
    return new String[] {best.title, best.from >= 0 ? T.s("Today, {0}", Days.hour(best.from)) : T.s("Today")};
  }

  /** What has these words. */
  List<Item> find(String s) {
    String w = plain(s);
    List<Item> v = new ArrayList<>();
    for (Item i : items) if (plain(i.title + " " + i.note).contains(w)) v.add(i);
    for (List_ l : lists) for (Row r : l.rows) if (plain(r.text).contains(w)) v.add(of(l, r));
    return v;
  }

  static String plain(String s) {
    return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
  }
}
