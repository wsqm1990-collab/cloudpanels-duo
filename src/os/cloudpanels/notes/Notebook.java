package os.cloudpanels.notes;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.T;

/** A notebook: a folder with its pages, each in a file of its own, and a list that says in what order they go. */
final class Notebook {
  static final int[] COVERS = {0xff2f5d8c, 0xff8c3b3b, 0xff2f7a5d, 0xff7a5a2f, 0xff5a3f8c, 0xff2b3440, 0xffc26a2d, 0xffa8487a};
  /** The one of the agenda: each day has its page. */
  static final String DAYS = "dias";
  final File folder;
  String name = T.s("Notebook");
  int cover = COVERS[0], paper = Paper.LINES, tint, at;
  final List<String> pages = new ArrayList<>();
  long changed;

  private Notebook(File folder) {
    this.folder = folder;
  }

  static File root(Context c) {
    return new File(new File(c.getFilesDir(), "escrita"), "cadernos");
  }

  boolean days() {
    return folder.getName().equals(DAYS);
  }

  /** The newest first. Not the one of the agenda. */
  static List<Notebook> all(Context c) {
    List<Notebook> v = new ArrayList<>();
    File[] f = root(c).listFiles();
    if (f != null)
      for (File x : f)
        if (x.isDirectory() && !x.getName().equals(DAYS)) {
          Notebook n = open(x);
          if (n != null) v.add(n);
        }
    Collections.sort(v, (a, b) -> Long.compare(b.changed, a.changed));
    return v;
  }

  static Notebook of(Context c, String id) {
    if (id == null || !id.matches("[0-9a-z-]{1,40}")) return null;
    File f = new File(root(c), id);
    if (id.equals(DAYS)) {
      Notebook n = new Notebook(f);
      n.name = T.s("Planner");
      n.paper = Paper.DAY;
      return n;
    }
    return f.isDirectory() ? open(f) : null;
  }

  static Notebook fresh(Context c, String name, int cover, int paper, int tint) throws IOException {
    Notebook n = new Notebook(new File(root(c), UUID.randomUUID().toString()));
    n.name = name;
    n.cover = cover;
    n.paper = paper;
    n.tint = tint;
    n.pages.add(UUID.randomUUID().toString());
    n.save();
    return n;
  }

  private static Notebook open(File folder) {
    Notebook n = new Notebook(folder);
    File f = new File(folder, "caderno.json");
    n.changed = f.lastModified();
    try {
      byte[] b = new byte[(int) Math.min(f.length(), 1 << 20)];
      try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
        in.readFully(b);
      }
      JSONObject o = new JSONObject(new String(b, "UTF-8"));
      n.name = o.getString("nome");
      n.cover = o.optInt("capa", n.cover);
      n.paper = o.optInt("papel", n.paper);
      n.tint = o.optInt("cor");
      n.at = o.optInt("em");
      JSONArray a = o.getJSONArray("folhas");
      for (int i = 0; i < a.length(); i++) if (a.getString(i).matches("[0-9a-z-]{1,40}")) n.pages.add(a.getString(i));
    } catch (IOException | JSONException e) {
      // The list is gone, but the pages are not.
      File[] all = folder.listFiles((d, s) -> s.endsWith(".folha"));
      if (all == null || all.length == 0) return null;
      Arrays.sort(all, (x, y) -> Long.compare(x.lastModified(), y.lastModified()));
      for (File x : all) n.pages.add(x.getName().replace(".folha", ""));
      n.name = T.s("Recovered notebook");
    }
    if (n.pages.isEmpty()) n.pages.add(UUID.randomUUID().toString());
    n.at = Math.max(0, Math.min(n.at, n.pages.size() - 1));
    return n;
  }

  void save() throws IOException {
    if (days()) return;
    try {
      Store.save(made(), new JSONObject().put("nome", name).put("capa", cover).put("papel", paper).put("cor", tint).put("em", at).put("folhas", new JSONArray(pages)).toString());
      changed = System.currentTimeMillis();
    } catch (JSONException never) {
      return; // Plain words and numbers.
    }
  }

  private File made() {
    folder.mkdirs();
    return new File(folder, "caderno.json");
  }

  File page(String id) {
    return new File(folder, id + ".folha");
  }

  /** A small picture of the page. */
  File look(String id) {
    return new File(folder, id + ".jpg");
  }

  void delete() {
    File[] f = folder.listFiles();
    if (f != null) for (File x : f) x.delete();
    folder.delete();
  }

  // ---- A page as a picture -----------------------------------------------------------------------------

  /** Paper, ink and words, with plain lines: for the small pictures, for printing, and for reading what is written. */
  static void draw(Context c, Canvas o, List<Page.Mark> marks, List<Page.Words> words, int paper, int tint, boolean printed) {
    if (printed) Paper.draw(o, paper, tint, Ink.medium(c));
    else o.drawColor(Paper.back(tint));
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    Path q = new Path();
    for (int pass = 0; pass < 2; pass++)
      for (Page.Mark m : marks) {
        if ((m.kind == Page.MARKER) != (pass == 0)) continue;
        q.rewind();
        float x = m.p[0], y = m.p[1];
        q.moveTo(x, y);
        for (int i = 1; i < m.count(); i++) {
          float nx = m.p[4 * i], ny = m.p[4 * i + 1];
          q.quadTo(x, y, (x + nx) / 2, (y + ny) / 2);
          x = nx;
          y = ny;
        }
        q.lineTo(x + .01f, y);
        p.setStrokeWidth(m.size * (m.kind == Page.INK ? .8f : m.kind == Page.PENCIL ? .75f : .95f));
        p.setColor(m.kind == Page.MARKER ? m.color & 0xffffff | 0x70000000 : Paper.seen(m.color, tint));
        o.drawPath(q, p);
      }
    TextPaint t = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    t.setTypeface(Ink.text(c));
    for (Page.Words w : words) {
      t.setTextSize(w.size);
      t.setColor(Paper.seen(w.color, tint));
      o.save();
      o.translate(w.x, w.y);
      new StaticLayout(w.text, t, Math.max(20, Math.round(w.w)), Layout.Alignment.ALIGN_NORMAL, 1.12f, 0, false).draw(o);
      o.restore();
    }
  }

  static Bitmap picture(Context c, Page g, int wide, boolean printed) {
    Bitmap b = Bitmap.createBitmap(wide, wide * Page.H / Page.W, Bitmap.Config.ARGB_8888);
    Canvas o = new Canvas(b);
    o.scale(wide / (float) Page.W, wide / (float) Page.W);
    draw(c, o, g.marks, g.words, g.paper, g.tint, printed);
    return b;
  }

  /** Writes the small picture of a page. Not on the main thread. */
  static void look(Context c, File to, List<Page.Mark> marks, List<Page.Words> words, int paper, int tint) throws IOException {
    int w = 210;
    Bitmap b = Bitmap.createBitmap(w, w * Page.H / Page.W, Bitmap.Config.ARGB_8888);
    Canvas o = new Canvas(b);
    o.scale(w / (float) Page.W, w / (float) Page.W);
    draw(c, o, marks, words, paper, tint, true);
    File t = new File(to + ".part");
    try (FileOutputStream f = new FileOutputStream(t)) {
      b.compress(Bitmap.CompressFormat.JPEG, 84, f);
    }
    b.recycle();
    if (!t.renameTo(to)) t.delete();
  }
}
