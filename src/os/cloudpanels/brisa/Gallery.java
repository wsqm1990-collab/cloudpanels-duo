package os.cloudpanels.brisa;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Home;

/** All the drawings, side by side. */
public final class Gallery extends Activity {
  private static final int FILE = 71, PHOTO = 72;
  private Kit k;
  private SharedPreferences p;
  private File folder;
  private FrameLayout root;
  private GridView grid;
  private final Handler handler = new Handler();
  private final ExecutorService io = Executors.newSingleThreadExecutor(), looks = Executors.newSingleThreadExecutor();
  private final Map<String, Bitmap> pics = new LinkedHashMap<String, Bitmap>(32, .75f, true) {
    protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
      return size() > 26;
    }
  };
  private List<Art> all = new ArrayList<>();
  /** What the grid shows: drawings, and piles of them. */
  private final List<Object> shown = new ArrayList<>();
  /** The pile that is open. Null: the whole gallery. */
  private String within;
  private Set<String> picked;
  private int columns, photoW, photoH;

  /** What is known of a drawing without opening it. */
  private static final class Art {
    File file;
    String name = T.s("Drawing"), about = "";
    int w = 3, h = 4;
  }

  private static final class Pile {
    String name;
    final List<Art> in = new ArrayList<>();
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    Icons.ready();
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.WARM;
    folder = new File(getFilesDir(), "desenhos");
    folder.mkdirs();
    File[] left = folder.listFiles((d, n) -> n.endsWith(".tmp") || n.endsWith(".part"));
    if (left != null) for (File f : left) f.delete();
    Piles.clean(p, folder);
    if (b != null) within = b.getString("pilha");
    root = new FrameLayout(this);
    root.setBackgroundColor(Ink.BG);
    setContentView(root);
    build();
    Health.wake(this);
    if (b == null) sent(getIntent());
  }

  protected void onSaveInstanceState(Bundle b) {
    b.putString("pilha", within);
    super.onSaveInstanceState(b);
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    sent(i);
  }

  /** A file that another app opens here, or sends. */
  private void sent(Intent i) {
    String what = i.getAction() == null ? "" : i.getAction();
    Uri u = what.equals(Intent.ACTION_VIEW) ? i.getData() : what.equals(Intent.ACTION_SEND) ? (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM) : null;
    if (u == null || !"file".equals(u.getScheme()) && !"content".equals(u.getScheme())) return;
    // Nothing that is ours already goes in by this door.
    if ("file".equals(u.getScheme()) && String.valueOf(u.getPath()).contains(getPackageName())) return;
    handler.post(() -> file(u));
  }

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    Light.warm(this);
    load();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    build();
    grid.setAdapter(cells);
  }

  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    k.closeAll();
    io.shutdown();
    looks.shutdownNow();
    super.onDestroy();
  }

  public void onBackPressed() {
    if (picked != null) {
      picked = null;
      build();
      grid.setAdapter(cells);
    } else if (within != null) into(null);
    else super.onBackPressed();
  }

  /** Opens a pile. Null: closes it. */
  private void into(String name) {
    within = name;
    arrange();
    build();
    grid.setAdapter(cells);
  }

  /** The drawings of this place, the newest first; a pile stands where its newest drawing would. */
  private void arrange() {
    Map<String, String> m = Piles.all(p);
    if (within != null) {
      boolean any = false;
      for (Art a : all) any |= within.equals(m.get(a.file.getName()));
      if (!any) within = null;
    }
    shown.clear();
    Map<String, Pile> made = new HashMap<>();
    for (Art a : all) {
      String n = m.get(a.file.getName());
      if (within != null ? within.equals(n) : n == null) shown.add(a);
      else if (within == null) {
        Pile q = made.get(n);
        if (q == null) {
          q = new Pile();
          q.name = n;
          made.put(n, q);
          shown.add(q);
        }
        q.in.add(a);
      }
    }
  }

  // ---- The screen ------------------------------------------------------------------------------------

  private void build() {
    root.removeAllViews();
    LinearLayout v = k.col();
    root.addView(v, new FrameLayout.LayoutParams(-1, -1));
    boolean narrow = k.width() < 420;
    LinearLayout top = k.pad(k.row(), narrow ? 6 : 12, 8, narrow ? 10 : 18, 8);
    if (picked == null) {
      k.add(top, within == null ? k.icon("back", T.s("Home"), this::finish) : k.icon("back", T.s("All drawings"), this::onBackPressed), 46, 48);
      k.gap(top, 4);
      k.add(top, k.one(k.title(within == null ? T.s("Drawings") : within, narrow ? 21 : 25)), 0, -2, 1);
      if (within != null) k.add(top, k.icon("edit", T.s("Rename the stack"), 21, Ink.MUTED, 0, () -> name(within)), 46, 48);
      k.add(top, k.icon("check", T.s("Select several"), 22, Ink.MUTED, 0, () -> {
        if (all.isEmpty()) return;
        picked = new HashSet<>();
        build();
        grid.setAdapter(cells);
      }), 46, 48);
      k.add(top, k.icon("upload", T.s("Bring a file"), 22, Ink.MUTED, 0, this::bring), 46, 48);
      k.gap(top, 8);
      k.add(top, k.button(T.s("New~2"), "plus", Kit.MAIN, this::fresh), -2, 46);
    } else {
      k.add(top, k.icon("close", T.s("Stop selecting"), this::onBackPressed), 46, 48);
      k.gap(top, 4);
      k.add(top, k.one(k.strong(picked.isEmpty() ? T.s("Touch the drawings") : picked.size() + (picked.size() == 1 ? T.s(" chosen") : T.s(" chosen~2")), 17, Ink.TEXT)), 0, -2, 1);
      TextView every = k.button(T.s("All"), Kit.SECOND, () -> {
        Set<String> s = new HashSet<>();
        for (Object o : shown) for (Art a : of(o)) s.add(a.file.getName());
        if (!picked.addAll(s)) picked.clear();
        build();
        grid.setAdapter(cells);
      });
      k.add(top, every, -2, 44);
    }
    k.put(v, top);
    grid = new GridView(this);
    columns = Math.max(2, (k.width() - 20) / 190);
    grid.setNumColumns(columns);
    int side = k.dp(narrow ? 12 : 18);
    grid.setPadding(side, k.dp(6), side, k.dp(22));
    grid.setClipToPadding(false);
    grid.setHorizontalSpacing(k.dp(14));
    grid.setVerticalSpacing(k.dp(16));
    grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
    grid.setVerticalFadingEdgeEnabled(false);
    k.add(v, grid, -1, 0, 1);
    if (picked != null) {
      LinearLayout bar = k.pad(k.row(), narrow ? 6 : 14, 5);
      bar.setBackgroundColor(0xff141f2c);
      deed(bar, "layers", T.s("Stack"), Ink.TEXT, this::pile);
      deed(bar, "book", T.s("Make a comic"), Ink.TEXT, some -> {
        leave();
        comic(some);
      });
      deed(bar, "copy", T.s("Duplicate"), Ink.TEXT, some -> {
        leave();
        twin(some);
      });
      deed(bar, "trash", T.s("Delete"), Ink.RED, this::remove);
      k.add(v, bar, -1, 66);
    }
    Light.warm(this);
  }

  private interface Deed {
    void on(List<Art> some);
  }

  private void deed(LinearLayout bar, String icon, String name, int tint, Deed does) {
    LinearLayout b = k.pad(k.col(), 4, 5);
    b.setGravity(Gravity.CENTER);
    b.setBackground(Ink.touch(k.density, 0, 14, 0));
    ImageView v = new ImageView(this);
    v.setImageDrawable(k.glyph(icon, 23, picked.isEmpty() ? Ink.DIM : tint == Ink.TEXT ? Ink.WARM : tint));
    k.add(b, v, 25, 25);
    k.gap(b, 3);
    k.add(b, k.one(k.strong(name, 12.5f, picked.isEmpty() ? Ink.DIM : tint)), -2, -2);
    b.setContentDescription(name);
    k.act(b, () -> {
      List<Art> some = chosen();
      if (some.isEmpty()) k.toast(T.s("Touch the drawings first"));
      else does.on(some);
    });
    k.add(bar, b, 0, -1, 1);
  }

  /** No longer choosing. */
  private void leave() {
    picked = null;
    build();
    grid.setAdapter(cells);
  }

  private static List<Art> of(Object o) {
    return o instanceof Pile ? ((Pile) o).in : Collections.singletonList((Art) o);
  }

  private List<Art> chosen() {
    List<Art> some = new ArrayList<>();
    for (Art a : all) if (picked != null && picked.contains(a.file.getName())) some.add(a);
    return some;
  }

  private boolean sample() {
    return picked == null && within == null && !p.getBoolean("brisaFora", false);
  }

  /** The list, the newest first. */
  private void load() {
    io.execute(
        () -> {
          File[] f = folder.listFiles((d, n) -> n.endsWith(Work.EXT));
          List<Art> v = new ArrayList<>();
          if (f != null) {
            Map<File, Long> when = new HashMap<>();
            for (File x : f) when.put(x, x.lastModified());
            Arrays.sort(f, (x, y) -> Long.compare(when.get(y), when.get(x)));
            for (File x : f) {
              Art a = new Art();
              a.file = x;
              try (ZipFile z = new ZipFile(x)) {
                org.json.JSONObject o = Work.about(z);
                a.name = o.getString("name");
                a.w = o.getInt("w");
                a.h = o.getInt("h");
                a.about = a.w + " × " + a.h;
              } catch (Exception | OutOfMemoryError e) {
                a.about = T.s("did not open");
              }
              v.add(a);
            }
          }
          handler.post(
              () -> {
                if (isDestroyed()) return;
                all = v;
                String was = within;
                arrange();
                if (was != within) build();
                if (grid.getAdapter() == null) grid.setAdapter(cells);
                else cells.notifyDataSetChanged();
              });
        });
  }

  private final BaseAdapter cells =
      new BaseAdapter() {
        public int getCount() {
          return shown.size() + (sample() ? 1 : 0);
        }

        public Object getItem(int i) {
          return i < shown.size() ? shown.get(i) : null;
        }

        public long getItemId(int i) {
          return i;
        }

        public View getView(int i, View old, ViewGroup in) {
          if (i >= shown.size()) return fox();
          Object o = shown.get(i);
          return o instanceof Pile ? heap((Pile) o) : cell((Art) o);
        }
      };

  private int side() {
    return (k.width() - (k.width() < 420 ? 24 : 36) - 14 * (columns - 1)) / columns;
  }

  private View cell(Art a) {
    boolean on = picked != null && picked.contains(a.file.getName());
    LinearLayout c = k.col();
    ImageView v = new ImageView(this);
    v.setScaleType(ImageView.ScaleType.FIT_CENTER);
    v.setBackground(Ink.touch(k.density, 0xff131d2a, 14, on ? Ink.WARM : 0xff223044));
    int in = k.dp(8);
    v.setPadding(in, in, in, in);
    if (on) v.setBackground(Ink.box(k.density, 0xff33291f, 14, Ink.WARM));
    int side = side();
    k.add(c, v, side, Math.round(side * 1.08f));
    k.gap(c, 8);
    k.put(c, k.one(k.strong(a.name, 14.5f, Ink.TEXT)));
    k.gap(c, 2);
    k.put(c, k.one(k.text(a.about, 12, Ink.DIM)));
    picture(a, v);
    c.setContentDescription(a.name);
    k.act(c, () -> {
      if (picked == null) {
        open(a);
        return;
      }
      if (!picked.remove(a.file.getName())) picked.add(a.file.getName());
      int at = grid.getFirstVisiblePosition();
      build();
      grid.setAdapter(cells);
      grid.setSelection(at);
    });
    if (picked == null) k.hold(c, () -> options(a));
    return c;
  }

  /** Up to four of its drawings, two by two. */
  private View heap(Pile q) {
    boolean on = picked != null;
    for (Art a : q.in) on &= picked != null && picked.contains(a.file.getName());
    LinearLayout c = k.col();
    FrameLayout f = new FrameLayout(this);
    f.setBackground(on ? Ink.box(k.density, 0xff33291f, 14, Ink.WARM) : Ink.touch(k.density, 0xff18222f, 14, 0xff2c3d54));
    int side = side(), tall = Math.round(side * 1.08f), edge = 9, gap = 6, w = (side - 2 * edge - gap) / 2, h = (tall - 2 * edge - gap) / 2;
    for (int i = 0; i < 4; i++) {
      ImageView v = new ImageView(this);
      v.setScaleType(ImageView.ScaleType.CENTER_CROP);
      v.setBackground(Ink.box(k.density, 0xff0f1823, 6, 0));
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.dp(w), k.dp(h));
      lp.leftMargin = k.dp(edge + (i % 2) * (w + gap));
      lp.topMargin = k.dp(edge + (i / 2) * (h + gap));
      f.addView(v, lp);
      if (i < q.in.size()) picture(q.in.get(i), v);
    }
    k.add(c, f, side, tall);
    k.gap(c, 8);
    k.put(c, k.one(k.strong(q.name, 14.5f, Ink.TEXT)));
    k.gap(c, 2);
    k.put(c, k.one(k.text(T.s("Stack  ·  {0}{1}", q.in.size(), q.in.size() == 1 ? T.s(" drawing") : T.s(" drawings")), 12, Ink.WARM)));
    c.setContentDescription(T.s("Stack {0}", q.name));
    k.act(c, () -> {
      if (picked == null) {
        into(q.name);
        return;
      }
      Set<String> s = new HashSet<>();
      for (Art a : q.in) s.add(a.file.getName());
      if (!picked.addAll(s)) picked.removeAll(s);
      int at = grid.getFirstVisiblePosition();
      build();
      grid.setAdapter(cells);
      grid.setSelection(at);
    });
    if (picked == null) k.hold(c, () -> {
      Kit.Sheet s = k.sheet(q.name);
      s.go(T.s("Open"), "layers", Kit.MAIN, () -> into(q.name));
      s.go(T.s("Rename"), "edit", Kit.SECOND, () -> name(q.name));
      s.go(T.s("Make a comic~2"), "book", Kit.SECOND, () -> comic(q.in));
      s.go(T.s("Undo the stack"), "undo", Kit.SECOND, () -> stack(q.in, null));
      s.say(T.s("Undoing only separates the drawings: they go back to the gallery."));
      s.show();
    });
    return c;
  }

  // ---- Piles ---------------------------------------------------------------------------------------------

  private void stack(List<Art> some, String name) {
    List<String> f = new ArrayList<>();
    for (Art a : some) f.add(a.file.getName());
    Piles.put(p, f, name);
    picked = null;
    arrange();
    build();
    grid.setAdapter(cells);
  }

  /** Where these go. */
  private void pile(List<Art> some) {
    Map<String, String> m = Piles.all(p);
    boolean in = false;
    for (Art a : some) in |= m.containsKey(a.file.getName());
    List<String> names = Piles.names(p);
    int n = 1;
    while (names.contains(T.s("Stack {0}", n))) n++;
    String usual = T.s("Stack {0}", n);
    Kit.Sheet s = k.sheet(T.s("Put in a stack"));
    s.go(T.s("New stack"), "plus", Kit.MAIN, () -> k.ask(T.s("Stack name"), T.s("Name"), usual, T.s("Create"), v -> {
      String t = Piles.tidy(v);
      stack(some, t.isEmpty() ? usual : t);
    }));
    for (String x : names) if (!x.equals(within)) s.go(x, "layers", Kit.SECOND, () -> stack(some, x));
    if (in) s.go(T.s("Take out of the stack"), "undo", Kit.SECOND, () -> stack(some, null));
    s.show();
  }

  private void name(String old) {
    k.ask(T.s("Stack name"), T.s("Name"), old, T.s("Save"), v -> {
      String t = Piles.tidy(v);
      if (t.isEmpty() || t.equals(old)) return;
      Piles.rename(p, old, t);
      if (old.equals(within)) within = t;
      arrange();
      build();
      grid.setAdapter(cells);
    });
  }

  private void picture(Art a, ImageView v) {
    String key = a.file.getName() + a.file.lastModified();
    v.setTag(key);
    Bitmap b = pics.get(key);
    if (b != null) {
      v.setImageBitmap(b);
      return;
    }
    looks.execute(
        () -> {
          Bitmap q;
          try {
            q = Work.look(a.file, k.dp(side()));
          } catch (Exception | OutOfMemoryError e) {
            return;
          }
          if (q == null) return;
          handler.post(
              () -> {
                pics.put(key, q);
                if (key.equals(v.getTag())) v.setImageBitmap(q);
              });
        });
  }

  /** The drawing that comes with the app, to play with. */
  private View fox() {
    LinearLayout c = k.col();
    ImageView v = new ImageView(this);
    v.setScaleType(ImageView.ScaleType.CENTER_CROP);
    v.setBackground(Ink.box(k.density, 0xff131d2a, 14, 0xff223044));
    int in = k.dp(8);
    v.setPadding(in, in, in, in);
    int side = side();
    k.add(c, v, side, Math.round(side * 1.08f));
    k.gap(c, 8);
    k.put(c, k.one(k.strong(T.s("Brisa, the fox"), 14.5f, Ink.TEXT)));
    k.gap(c, 2);
    k.put(c, k.one(k.text(T.s("To play with"), 12, Ink.WARM)));
    Bitmap b = pics.get("brisa");
    if (b != null) v.setImageBitmap(b);
    else looks.execute(() -> {
      try (InputStream s = getAssets().open("capa-desenhar.jpg")) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 3;
        Bitmap q = BitmapFactory.decodeStream(s, null, o);
        handler.post(() -> {
          if (q == null) return;
          pics.put("brisa", q);
          v.setImageBitmap(q);
        });
      } catch (IOException | OutOfMemoryError e) {
        return; // Without the picture it opens just the same.
      }
    });
    c.setContentDescription(T.s("Brisa, the fox. Example with layers"));
    k.act(c, () -> startActivity(new Intent(this, Atelier.class).putExtra("brisa", true)));
    k.hold(c, () -> k.confirm(T.s("Remove the example from here?"), T.s("It comes back in New, at the end of the list."), T.s("Remove"), () -> {
      p.edit().putBoolean("brisaFora", true).apply();
      cells.notifyDataSetChanged();
    }));
    return c;
  }

  private void open(Art a) {
    if (Health.stuck(this, a.file.getName())) {
      Kit.Sheet s = k.sheet(T.s("This drawing closed the app"));
      s.say(T.s("It happened the last two times it was open. It may need more memory than the tablet has free: close other apps, or turn the tablet off and on, and try again. Nothing was deleted."));
      s.go(T.s("Open anyway"), "brush", Kit.MAIN, () -> {
        Health.at(this, null);
        open(a);
      });
      s.go(T.s("Not now"), null, Kit.SECOND, () -> {});
      s.show();
      return;
    }
    startActivity(new Intent(this, Atelier.class).putExtra("arquivo", a.file.getName()));
  }

  // ---- What each one can do ----------------------------------------------------------------------------

  private void options(Art a) {
    Kit.Sheet s = k.sheet(a.name);
    s.go(T.s("Open"), "brush", Kit.MAIN, () -> open(a));
    s.go(T.s("Rename"), "edit", Kit.SECOND, () -> k.ask(T.s("Drawing name"), T.s("Name"), a.name, T.s("Save"), n -> rename(a, n)));
    s.go(T.s("Duplicate"), "copy", Kit.SECOND, () -> twin(Collections.singletonList(a)));
    s.go(within == null ? T.s("Put in a stack") : T.s("Move to another stack"), "layers", Kit.SECOND, () -> pile(Collections.singletonList(a)));
    s.go(T.s("Use on the lock screen"), "lock", Kit.SECOND, () -> io.execute(() -> {
      boolean ok;
      try {
        ok = os.cloudpanels.cloude.Smith.keep(this, Work.look(a.file, 1024), 0);
      } catch (Exception | OutOfMemoryError e) {
        ok = false;
      }
      boolean yes = ok;
      handler.post(() -> {
        if (yes) os.cloudpanels.cloude.Smith.chosen(k);
        else k.toast(T.s("This drawing could not be used. Open it and save it again."));
      });
    }));
    s.go(T.s("Keep a copy of the project"), "file", Kit.SECOND, () -> Out.place(this, k, io, a.name, Out.PROJECT, (f, step) -> {
      try (FileInputStream in = new FileInputStream(a.file);
          FileOutputStream o = new FileOutputStream(f)) {
        Work.copy(in, o, Long.MAX_VALUE);
      }
      return true;
    }));
    s.go(T.s("Delete"), "trash", Kit.DANGER, () -> remove(Collections.singletonList(a)));
    s.say(T.s("To share it as PNG, PSD or video, open the drawing and touch the wrench, at the top."));
    s.show();
  }

  /** Only the name in the file changes; the layers go as they are. */
  private void rename(Art a, String name) {
    String n = name.length() > 60 ? name.substring(0, 60) : name;
    io.execute(
        () -> {
          boolean ok;
          try {
            Work.rename(a.file, a.file, n);
            ok = true;
          } catch (Exception e) {
            ok = false;
          }
          boolean done = ok;
          handler.post(() -> {
            if (!done) k.toast(T.s("Could not rename."));
            else if (a.file.getName().equals(p.getString("lastArt", ""))) p.edit().putString("lastArtName", n).apply();
            load();
          });
        });
  }

  private void twin(List<Art> some) {
    k.toast(T.s("Duplicating…"));
    io.execute(
        () -> {
          boolean ok = true;
          Map<String, String> m = Piles.all(p);
          for (Art a : some)
            try {
              String n = a.name.length() > 52 ? a.name.substring(0, 52) : a.name;
              File to = Work.fresh(folder);
              Work.rename(a.file, to, T.s("{0} copy", n));
              if (m.containsKey(a.file.getName())) Piles.put(p, Collections.singleton(to.getName()), m.get(a.file.getName()));
            } catch (Exception e) {
              ok = false;
            }
          boolean done = ok;
          handler.post(() -> {
            if (!done) k.toast(T.s("Could not duplicate. Check whether there is room on the tablet."));
            load();
          });
        });
  }

  private void remove(List<Art> some) {
    k.confirm(some.size() == 1 ? T.s("Delete “{0}”?", some.get(0).name) : T.s("Delete {0} drawings?", some.size()), T.s("There is no way back. To keep it, make a copy of the project first."), T.s("Delete"), Kit.DANGER, () -> {
      for (Art a : some) {
        if (!a.file.delete()) continue;
        Reel.of(a.file).delete();
        Piles.put(p, Collections.singleton(a.file.getName()), null);
        if (a.file.getName().equals(p.getString("lastArt", ""))) p.edit().remove("lastArt").remove("lastArtName").remove("lookOf").apply();
      }
      picked = null;
      build();
      grid.setAdapter(cells);
      load();
    });
  }

  /** The drawings, one after the other, become a comic of the library. */
  private void comic(List<Art> some) {
    // In the order they were made, the way pages are drawn; the first one is the cover.
    List<Art> pages = new ArrayList<>(some);
    Collections.sort(pages, (a, b) -> a.name.compareToIgnoreCase(b.name));
    StringBuilder s = new StringBuilder(T.s("The pages go in by order of name:\n"));
    for (int i = 0; i < Math.min(8, pages.size()); i++) s.append("\n").append(i + 1).append(". ").append(pages.get(i).name);
    if (pages.size() > 8) s.append(T.s("\n… and ")).append(pages.size() - 8);
    Kit.Sheet q = k.sheet(T.s("Make a comic~2"));
    q.say(s);
    q.go(T.s("Choose the title"), "book", Kit.MAIN, () -> k.ask(T.s("Comic title"), T.s("Title"), T.s("My comic"), T.s("Create"), name -> {
      Kit.Sheet w = k.sheet(T.s("Putting the comic together…"));
      w.dialog.setCancelable(false);
      TextView t = w.say(T.s("Page 1 of {0}", pages.size()));
      w.show();
      io.execute(() -> {
        File to = Home.shelf(this, name);
        boolean ok = to != null;
        File part = new File(to + ".part");
        Engine.start();
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new BufferedOutputStream(new FileOutputStream(part)))) {
          z.setLevel(0);
          for (int i = 0; i < pages.size(); i++) {
            int n = i + 1;
            handler.post(() -> t.setText(T.s("Page {0} of {1}", n, pages.size())));
            Work d = Work.read(this, pages.get(i).file, false);
            Bitmap b = null;
            try {
              d.refresh();
              b = Bitmap.createBitmap(d.w, d.h, Bitmap.Config.ARGB_8888);
              Engine.some(d.doc, 0, d.layers.size(), d.paper ? d.color | 0xff000000 : Color.WHITE, b);
              z.putNextEntry(new java.util.zip.ZipEntry(String.format(Locale.US, "%03d.jpg", n)));
              Work.ok(b.compress(Bitmap.CompressFormat.JPEG, 92, z));
              z.closeEntry();
            } finally {
              d.close();
              if (b != null) b.recycle();
            }
          }
        } catch (Exception | OutOfMemoryError e) {
          ok = false;
        }
        ok = ok && part.renameTo(to);
        if (!ok) part.delete();
        boolean done = ok;
        handler.post(() -> {
          w.close();
          if (isDestroyed()) return;
          if (!done) {
            k.toast(T.s("Could not put the comic together. Check whether there is room on the tablet."));
            return;
          }
          Kit.Sheet r = k.sheet(T.s("Your comic is in the library"));
          r.say(T.s("“{0}” shows up in CloudPanels, with the ones that are on this tablet.", name));
          r.go(T.s("Read now"), "library", Kit.MAIN, () -> startActivity(new Intent(this, Home.class).putExtra("destino", "biblioteca")));
          r.go(T.s("Stay here"), null, Kit.SECOND, () -> {});
          r.show();
        });
      });
    }));
    q.show();
  }

  // ---- New ones -------------------------------------------------------------------------------------------

  private static final Object[][] SIZES = {
    {T.s("Tablet upright"), 900, 1536, T.s("Fills the screen. Good to start with.")},
    {T.s("Tablet sideways"), 1536, 900, T.s("Fills the screen on its side.")},
    {T.s("Comic page"), 1100, 1692, T.s("With the panels ready, if you like.")},
    {T.s("Square"), 1400, 1400, T.s("For Instagram.")},
    {T.s("Portrait for the phone"), 1080, 1920, T.s("Stories and wallpapers.")},
    {T.s("A5 sheet"), 1240, 1754, T.s("For small prints.")},
    {T.s("A4 sheet"), 1654, 2339, T.s("For printing. Few layers.")},
    {T.s("Light"), 768, 1024, T.s("Many layers, fast strokes.")}
  };

  private void fresh() {
    Kit.Sheet s = k.sheet(T.s("New canvas"));
    for (Object[] o : SIZES) {
      int w = (Integer) o[1], h = (Integer) o[2], most = Work.most(this, w, h);
      LinearLayout l = k.line(s.body, null, (String) o[0], T.s("{0} × {1}   ·   {2} layers\n{3}", w, h, most, o[3]), () -> {
        s.close();
        if (o[0].equals(T.s("Comic page"))) panels(w, h);
        else start(w, h, 0);
      });
      l.setContentDescription((String) o[0]);
    }
    s.go(T.s("Another size"), "edit", Kit.SECOND, this::other);
    s.go(T.s("From a photo"), "image", Kit.SECOND, () -> {
      photoW = 1200;
      photoH = 1200;
      ask("image/*", PHOTO);
    });
    if (p.getBoolean("brisaFora", false)) s.go(T.s("The fox example"), "star", Kit.SECOND, () -> {
      p.edit().remove("brisaFora").apply();
      startActivity(new Intent(this, Atelier.class).putExtra("brisa", true));
    });
    s.show();
  }

  private void panels(int w, int h) {
    Kit.Sheet s = k.sheet(T.s("Page panels~2"));
    LinearLayout r = null;
    for (int i = 0; i < Pages.NAMES.length; i++) {
      int n = i;
      if (i % 3 == 0) {
        if (r != null) k.gap(s.body, 12);
        k.put(s.body, r = k.row());
      } else k.gap(r, 12);
      LinearLayout c = k.pad(k.col(), 8, 9);
      c.setGravity(Gravity.CENTER_HORIZONTAL);
      c.setBackground(Ink.touch(k.density, Ink.RAISED, 12, 0xff38465a));
      ImageView v = new ImageView(this);
      Bitmap b = Bitmap.createBitmap(130, 200, Bitmap.Config.ARGB_8888);
      b.eraseColor(Color.WHITE);
      if (i > 0) new Canvas(b).drawBitmap(Pages.frames(130, 200, i), 0, 0, null);
      v.setImageBitmap(b);
      k.add(c, v, 78, 120);
      k.gap(c, 7);
      k.add(c, k.one(k.text(Pages.NAMES[i], 12.5f, Ink.TEXT)), -2, -2);
      c.setContentDescription(Pages.NAMES[i]);
      k.act(c, () -> {
        s.close();
        start(w, h, n);
      });
      k.add(r, c, 0, -2, 1);
    }
    s.show();
  }

  private void other() {
    Kit.Sheet s = k.sheet(T.s("Another size"));
    int[] v = {p.getInt("folhaW", 1200), p.getInt("folhaH", 1600)};
    TextView t = k.strong("", 22, Ink.TEXT), n = k.text("", 13.5f, Ink.MUTED);
    TextView[] go = new TextView[1];
    k.gap(s.body, 4);
    k.put(s.body, t);
    k.gap(s.body, 3);
    k.put(s.body, n);
    Runnable tell = () -> {
      t.setText(v[0] + " × " + v[1]);
      boolean ok = Work.size(v[0], v[1]);
      int most = ok ? Work.most(this, v[0], v[1]) : 0;
      n.setText(!ok ? T.s("Too large for this tablet.") : T.s("Up to {0} layers.{1}", most, most < 6 ? T.s(" A smaller canvas holds more.") : ""));
      n.setTextColor(ok ? Ink.MUTED : Ink.RED);
      if (go[0] != null) go[0].setEnabled(ok);
      if (go[0] != null) go[0].setAlpha(ok ? 1 : .4f);
    };
    k.gap(s.body, 8);
    k.put(s.body, k.text(T.s("Width"), 13, Ink.DIM));
    k.put(s.body, k.slider(T.s("Width"), 10, 200, v[0] / 20, (x, up) -> {
      v[0] = x * 20;
      tell.run();
    }));
    k.put(s.body, k.text(T.s("Height"), 13, Ink.DIM));
    k.put(s.body, k.slider(T.s("Height"), 10, 200, v[1] / 20, (x, up) -> {
      v[1] = x * 20;
      tell.run();
    }));
    go[0] = s.go(T.s("Create"), "check", Kit.MAIN, () -> {
      p.edit().putInt("folhaW", v[0]).putInt("folhaH", v[1]).apply();
      start(v[0], v[1], 0);
    });
    tell.run();
    s.show();
  }

  private void start(int w, int h, int panels) {
    startActivity(new Intent(this, Atelier.class).putExtra("w", w).putExtra("h", h).putExtra("quadros", panels).putExtra("nome", next()).putExtra("pilha", within));
  }

  private String next() {
    int n = 0;
    for (Art a : all) if (a.name.matches("(?:Drawing|Desenho|Dibujo|Dessin|Disegno|Zeichnung) [0-9]{1,6}")) n = Math.max(n, Integer.parseInt(a.name.substring(a.name.lastIndexOf(' ') + 1)));
    return T.s("Drawing {0}", n + 1);
  }

  // ---- From elsewhere ----------------------------------------------------------------------------------------

  private void bring() {
    Kit.Sheet s = k.sheet(T.s("Bring"));
    s.say(T.s("Brisa projects (.cpstudio), PSD files from Procreate or Photoshop, with their layers, images, brushes (.brush and .brushset) and palettes (.swatches) from Procreate."));
    s.go(T.s("Choose the file"), "file", Kit.MAIN, () -> ask("*/*", FILE));
    s.show();
  }

  private void ask(String type, int code) {
    for (String act : new String[] {Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT})
      try {
        startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType(type), code);
        return;
      } catch (ActivityNotFoundException next) {
        continue;
      }
    k.toast(T.s("This tablet has nowhere to choose files from."));
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (result != RESULT_OK || i == null || i.getData() == null) return;
    Uri u = i.getData();
    if (what == Atelier.EXPORT) Out.finish(this, k, io, u);
    else if (what == PHOTO) photo(u);
    else if (what == FILE) file(u);
  }

  /** A sheet in the shape of the picture. */
  private void photo(Uri u) {
    k.toast(T.s("Opening the image…"));
    io.execute(
        () -> {
          int w = 0, h = 0;
          try (InputStream in = getContentResolver().openInputStream(u)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, o);
            boolean side = Turned.of(getContentResolver(), u) % 180 != 0;
            w = side ? o.outHeight : o.outWidth;
            h = side ? o.outWidth : o.outHeight;
          } catch (Exception | OutOfMemoryError e) {
            w = 0;
          }
          float s = w <= 0 || h <= 0 ? 0 : Math.min(1, (float) Math.sqrt(1.7 * Work.M / ((double) w * h)));
          int nw = Math.max(64, Math.round(w * s)), nh = Math.max(64, Math.round(h * s));
          handler.post(
              () -> {
                if (s == 0 || !Work.size(nw, nh)) k.toast(T.s("This image did not open. Try PNG or JPG."));
                else startActivity(new Intent(this, Atelier.class).putExtra("w", nw).putExtra("h", nh).putExtra("nome", next()).putExtra("pilha", within).putExtra("foto", u.toString()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setData(u));
              });
        });
  }

  /** They go to the library of the studio. */
  private void brushes(List<Brush> more) {
    List<Brush> mine = Brush.mine(p);
    int n = Bring.add(mine, more);
    Brush.keep(p, mine);
    StringBuilder s = new StringBuilder();
    for (int i = 0; i < Math.min(8, n); i++) s.append(i == 0 ? "" : ", ").append(more.get(i).name);
    if (n > 8) s.append(T.s(" and ")).append(n - 8);
    Kit.Sheet q = k.sheet(n == 1 ? T.s("New brush") : T.s("{0} new brushes", n));
    q.say(T.s("{0}.\n\nThey are in the studio, under Brushes, My brushes. The stroke is close to the one in Procreate, not the same: you can fine-tune each one in the workshop.", s));
    q.go(T.s("Got it"), null, Kit.MAIN, () -> {});
    q.show();
  }

  /** A project, with its layers, or a picture. */
  private void file(Uri u) {
    Kit.Sheet s = k.sheet(T.s("Bringing it in…"));
    s.dialog.setCancelable(false);
    s.say(T.s("Reading the file. Large ones take a while."));
    s.show();
    io.execute(
        () -> {
          String bad = null, name = "file".equals(u.getScheme()) && u.getLastPathSegment() != null ? u.getLastPathSegment().replaceAll("[.][A-Za-z0-9]{2,9}$", "") : T.s("Imported");
          File got = null, t = null;
          boolean picture = false;
          List<Brush> more = new ArrayList<>();
          String palette = null;
          try {
            android.database.Cursor q = getContentResolver().query(u, new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (q != null) {
              if (q.moveToFirst() && q.getString(0) != null) name = q.getString(0).replaceAll("[.][A-Za-z0-9]{2,9}$", "");
              q.close();
            }
          } catch (RuntimeException unnamed) {
            // The name it had serves.
          }
          if (name.trim().isEmpty()) name = T.s("Imported");
          if (name.length() > 60) name = name.substring(0, 60);
          try {
            t = File.createTempFile("trazer", ".tmp", getCacheDir());
            try (InputStream in = getContentResolver().openInputStream(u);
                OutputStream o = new FileOutputStream(t)) {
              Work.ok(in != null);
              Work.copy(in, o, 400L * Work.M);
            }
            byte[] head = new byte[4];
            try (FileInputStream in = new FileInputStream(t)) {
              Work.ok(in.read(head) == 4);
            }
            if (Psd.is(t)) {
              Engine.start();
              Work w = Psd.read(this, t, name);
              try {
                File to = Work.fresh(folder);
                w.write(to);
                got = to;
              } finally {
                w.close();
              }
            } else if (head[0] == 'P' && head[1] == 'K' && (palette = Bring.palette(t, p)) != null) {
              got = null;
            } else if (head[0] == 'P' && head[1] == 'K' && Bring.is(t)) {
              Tips.home(this);
              more.addAll(Bring.read(t));
              Work.ok(!more.isEmpty());
            } else if (head[0] == 'P' && head[1] == 'K') {
              // Read from end to end before it is kept.
              Engine.start();
              Work w = Work.read(this, t, true);
              try {
                File to = Work.fresh(folder);
                w.write(to);
                got = to;
              } finally {
                w.close();
              }
            } else picture = true;
          } catch (OutOfMemoryError e) {
            bad = T.s("This drawing is too large for the memory of the tablet.");
          } catch (Exception e) {
            bad = "cores".equals(e.getMessage()) ? T.s("This PSD uses another kind of color. Save it as 8-bit RGB and try again.") : T.s("I did not recognize this file, or it is too large for the tablet.");
          } finally {
            if (t != null) t.delete();
          }
          File done = got;
          String why = bad;
          boolean pic = picture;
          String colors = palette;
          handler.post(
              () -> {
                s.close();
                if (!more.isEmpty()) {
                  brushes(more);
                  return;
                }
                if (colors != null) {
                  Kit.Sheet q = k.sheet(T.s("New palette~2"));
                  q.say(T.s("{0}.\n\nIt is in the studio: touch the color, at the top, and then Palettes.", colors));
                  q.go(T.s("Got it"), null, Kit.MAIN, () -> {});
                  q.show();
                  return;
                }
                if (pic) photo(u);
                else if (done == null) k.toast(why);
                else {
                  if (within != null) Piles.put(p, Collections.singleton(done.getName()), within);
                  startActivity(new Intent(this, Atelier.class).putExtra("arquivo", done.getName()));
                }
              });
        });
  }
}
