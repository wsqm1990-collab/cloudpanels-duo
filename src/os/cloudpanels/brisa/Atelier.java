package os.cloudpanels.brisa;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Health;

/** Where one draws: the sheet, and around it only what the hand needs. */
public final class Atelier extends Table implements Light.Own {
  static final int BRUSH = 0, SMUDGE = 1, ERASER = 2;
  static final int PHOTO = 61, EXPORT = 62, FONT = 63, MIRROR = 64, TIP = 65;
  Work d;
  Slate slate;
  Reel reel;
  /** Ends the film that is playing over everything. */
  Runnable player;
  private Frames.Strip strip;

  interface Got {
    void it(android.net.Uri u);
  }

  /** Who waits for the file that he is choosing. */
  Got back;
  private FrameLayout root;
  private LinearLayout top, side;
  private TextView chip;
  private Swatch swatch;
  private ImageView undo, redo;
  private final ImageView[] tools = new ImageView[3];
  private Bar sizeBar, strongBar;
  private boolean hidden, front;
  private Awake awake;
  boolean ended;
  final Handler handler = new Handler();
  final ExecutorService io = Executors.newSingleThreadExecutor();

  int tool, colorBefore;
  List<Brush> library, mine;
  final Brush[] held = new Brush[3];
  /** A brush uncovers what was adjusted, or copies from elsewhere. */
  boolean revealing;
  /** The shape just made is being put right. */
  boolean shaping, wasShaping;
  /** Each tap fills. */
  boolean pouring;
  int threshold = 24;

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    Icons.ready();
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.WARM;
    Kit.whole(this);
    awake = new Awake(this);
    awake.busy = () -> wait != null;
    color = p.getInt("ink", color) | 0xff000000;
    second = p.getInt("tinta2", second) | 0xff000000;
    threshold = p.getInt("limiar", 24);
    for (String s : p.getString("coresUsadas", "").split(",")) if (!s.isEmpty()) recent.add((int) Long.parseLong(s, 16));
    library = Brush.library(this);
    mine = Brush.mine(p);
    Tips.home(this);
    List<Brush> used = new ArrayList<>(mine);
    io.execute(() -> Tips.clean(used));
    String[] first = {"Nanquim/Nanquim", "Pintura/Cerdas", "Pintura/Redondo"};
    for (int i = 0; i < 3; i++) {
      held[i] = find(p.getString("pincel" + i, first[i]));
      if (held[i] == null) held[i] = find(first[i]);
      if (held[i] == null) held[i] = library.get(0);
      held[i] = held[i].twin();
      held[i].size = p.getFloat("pincelTamanho" + i, held[i].size);
      held[i].strength = p.getFloat("pincelForca" + i, held[i].strength);
    }
    root = new FrameLayout(this);
    root.setBackgroundColor(0xff121a23);
    setContentView(root);
    busy(T.s("Opening…"));
    Bundle in = b != null && b.getString("arquivo") != null ? b : getIntent().getExtras() == null ? new Bundle() : getIntent().getExtras();
    File folder = new File(getFilesDir(), "desenhos");
    io.execute(
        () -> {
          Engine.start();
          Work w = null;
          Throwable why = null;
          try {
            w = bring(in, folder);
          } catch (Throwable e) {
            why = e;
          }
          Work got = w;
          Throwable bad = why;
          handler.post(() -> opened(got, bad));
        });
    Health.wake(this);
  }

  private Brush find(String id) {
    for (Brush b : mine) if (b.id().equals(id)) return b;
    for (Brush b : library) if (b.id().equals(id)) return b;
    return null;
  }

  /** A file, or a new sheet. Not on the main thread. */
  private Work bring(Bundle in, File folder) throws Exception {
    folder.mkdirs();
    String name = in.getString("arquivo");
    if (name != null) {
      if (name.indexOf('/') >= 0 || !name.endsWith(Work.EXT)) throw new IOException();
      return Work.read(this, new File(folder, name), false);
    }
    if (in.getBoolean("brisa")) return Work.demo(this, folder);
    int w = in.getInt("w", 900), h = in.getInt("h", 1536);
    Work.ok(Work.size(w, h));
    Work n = new Work(this, w, h, in.getString("nome", T.s("Drawing")));
    n.file = Work.fresh(folder);
    if (in.getString("pilha") != null) Piles.put(p, Collections.singleton(n.file.getName()), in.getString("pilha"));
    Work.Layer l = n.first(T.s("Layer 1"));
    int panels = in.getInt("quadros");
    if (panels > 0) {
      // The page of a comic: the frames above, the drawing below.
      Bitmap b = Pages.frames(w, h, panels);
      Work.Layer up = n.first(T.s("Panels"));
      Engine.put(n.doc, up.id, b, 0, 0);
      b.recycle();
      n.at = 0;
    }
    String photo = in.getString("foto");
    if (photo != null) {
      Bitmap b = Work.picture(this, android.net.Uri.parse(photo), Math.max(w, h));
      float s = Math.min(w / (float) b.getWidth(), h / (float) b.getHeight());
      Bitmap q = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(q);
      c.translate((w - b.getWidth() * s) / 2, (h - b.getHeight() * s) / 2);
      c.scale(s, s);
      c.drawBitmap(b, 0, 0, new Paint(Paint.FILTER_BITMAP_FLAG));
      Engine.put(n.doc, l.id, q, 0, 0);
      q.recycle();
      b.recycle();
      l.name = T.s("Photo");
      n.first(T.s("Layer 1"));
    }
    return n;
  }

  private void opened(Work w, Throwable why) {
    idle();
    if (ended) {
      if (w != null) w.close();
      return;
    }
    if (w == null) {
      k.toast(why instanceof OutOfMemoryError ? T.s("There is no free memory for this drawing.") : T.s("Could not open this drawing."));
      finish();
      return;
    }
    d = w;
    d.refresh();
    slate = new Slate(this, d);
    slate.penOnly = p.getBoolean("soCaneta", false);
    slate.hand.guard = p.getBoolean("guard", true);
    slate.holdPick = p.getBoolean("segurarCor", true);
    slate.holdShape = p.getBoolean("segurarForma", true);
    slate.hand.usual = p.getFloat("touch", 0);
    slate.hand.known = p.getInt("touches", 0);
    slate.guide.read(d.extra);
    reel = new Reel(this);
    build();
    remember();
    if (!p.getBoolean("ateliePrimeira", false)) {
      p.edit().putBoolean("ateliePrimeira", true).apply();
      handler.postDelayed(() -> {
        if (!ended && panel == null) new Help(this).show(this::invite);
      }, 500);
    } else handler.postDelayed(this::invite, 700);
  }

  /** Once: the fingers and the pen are tried on a sheet that is only for that, and the app learns the pen. */
  private void invite() {
    if (ended || !front || panel != null || p.getBoolean("treino", false) || !k.open.isEmpty()) return;
    p.edit().putBoolean("treino", true).apply();
    Kit.Sheet s = k.sheet(null).wide(440);
    k.pad(s.body, 22, 20, 22, 18);
    k.put(s.body, k.eyebrow(T.s("One minute")));
    k.gap(s.body, 8);
    k.put(s.body, k.title(T.s("Practice the finger gestures"), 23));
    k.gap(s.body, 9);
    k.put(s.body, k.text(T.s("Zoom and rotate with two fingers, undo with two, redo with three. In the practice the app learns the size of your pen, and stops mistaking it for your finger or your hand."), 15, Ink.MUTED));
    k.gap(s.body, 18);
    LinearLayout r = k.row();
    k.add(r, k.button(T.s("Later"), Kit.GHOST, s::close), 0, 50, 1);
    k.gap(r, 10);
    k.add(r, k.button(T.s("Practice now"), Kit.MAIN, () -> {
      s.close();
      practice();
    }), 0, 50, 1.5f);
    k.put(s.body, r);
    s.show();
  }

  void practice() {
    startActivity(new Intent(this, Practice.class));
  }

  // ---- The screen --------------------------------------------------------------------------------

  private void build() {
    if (panel != null) panel.close();
    root.removeAllViews();
    root.addView(slate, new FrameLayout.LayoutParams(-1, -1));
    over = new FrameLayout(this);
    root.addView(over, new FrameLayout.LayoutParams(-1, -1));
    top = k.pad(k.row(), 6, 3, 8, 3);
    top.setBackgroundColor(0xf00f1722);
    top.setClickable(true);
    boolean narrow = k.width() < 560;
    int w = narrow ? 42 : 46;
    k.add(top, k.button(narrow ? "" : T.s("Gallery"), "back", Kit.GHOST, this::leave), -2, 46).setContentDescription(T.s("Gallery"));
    k.pad(top.getChildAt(0), 6, 6);
    k.gap(top, 2);
    k.add(top, icon("tool", T.s("Actions"), v -> new Actions(this).show(v)), w, 46);
    k.add(top, icon("wand", T.s("Adjustments"), v -> new Tune(this).show(v)), w, 46);
    k.add(top, icon("lasso", T.s("Selection"), v -> choose()), w, 46);
    k.add(top, icon("arrowhead", T.s("Transform"), v -> transform()), w, 46);
    k.push(top);
    String[] icons = {"brush", "smudge", "eraser"}, names = {T.s("Brush"), T.s("Smudge"), T.s("Eraser")};
    for (int i = 0; i < 3; i++) {
      int n = i;
      tools[i] = icon(icons[i], names[i], v -> take(n, v));
      k.add(top, tools[i], w, 46);
    }
    k.add(top, icon("layers", T.s("Layers"), v -> new Stack(this).show(v)), w, 46);
    k.gap(top, 3);
    swatch = new Swatch(this);
    k.add(top, swatch, 44, 46);
    over.addView(top, new FrameLayout.LayoutParams(-1, k.dp(52), Gravity.TOP));

    side = k.pad(k.col(), 4, 9);
    side.setGravity(Gravity.CENTER_HORIZONTAL);
    side.setBackground(Ink.box(k.density, 0xe00f1722, 14, 0xff263345));
    side.setClickable(true);
    int room = k.height() - 52 - 40, bar = Math.max(110, Math.min(230, (room - 190) / 2));
    sizeBar = new Bar(this, false);
    k.add(side, sizeBar, 40, bar);
    k.gap(side, 6);
    ImageView mid = icon("picker", T.s("Eyedropper"), v -> {
      quiet();
      slate.picker = !slate.picker;
      hint(slate.picker ? T.s("Tap the color you want") : null);
    });
    k.hold(mid, fast::show);
    k.add(side, mid, 40, 40);
    k.gap(side, 6);
    strongBar = new Bar(this, true);
    k.add(side, strongBar, 40, Math.max(100, bar - 20));
    k.gap(side, 8);
    undo = icon("undo", T.s("Undo"), v -> step(true));
    redo = icon("redo", T.s("Redo"), v -> step(false));
    k.add(side, undo, 40, 42);
    k.add(side, redo, 40, 42);
    boolean left = !p.getBoolean("barraDireita", false);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | (left ? Gravity.LEFT : Gravity.RIGHT));
    lp.setMargins(k.dp(4), k.dp(52), k.dp(4), 0);
    over.addView(side, lp);

    strip = null;
    strip();

    chip = k.strong("", 13.5f, Ink.TEXT);
    chip.setGravity(Gravity.CENTER);
    k.pad(chip, 16, 9);
    chip.setBackground(Ink.box(k.density, 0xf0172230, 18, 0xff2c3a4d));
    chip.setVisibility(View.GONE);
    FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    at.topMargin = k.dp(62);
    over.addView(chip, at);
    gauge = k.strong("", 13.5f, Ink.TEXT);
    gauge.setGravity(Gravity.CENTER);
    gauge.setSingleLine();
    gauge.setBackground(Ink.box(k.density, 0xf0172230, 18, 0xff2c3a4d));
    gauge.setVisibility(View.GONE);
    gauged = -1;
    at = new FrameLayout.LayoutParams(k.dp(136), k.dp(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    at.topMargin = k.dp(62);
    over.addView(gauge, at);
    if (mirror != null) {
      if (mirror.getParent() != null) ((ViewGroup) mirror.getParent()).removeView(mirror);
      mirror.enter();
    }
    Light.warm(this);
    update();
  }

  /** The sheet moves with the fingers: it has the warm light in its own colours, and each thing over it in its own. */
  public boolean warms() {
    if (slate == null || over == null || slate.getParent() == null) return false;
    slate.tint(Light.tint(this));
    Light.small(over);
    for (int i = 0; i < root.getChildCount(); i++) if (root.getChildAt(i) != slate && root.getChildAt(i) != over) Light.small(root.getChildAt(i));
    return true;
  }

  final Fast fast = new Fast(this);

  /** The window of reference. Null: it is closed. */
  Mirror mirror;

  void mirror(boolean on) {
    if (on == (mirror != null)) return;
    if (on) {
      mirror = new Mirror(this);
      mirror.enter();
    } else {
      over.removeView(mirror);
      mirror.shut();
      mirror = null;
    }
  }

  /** What the bars take from the top and from the bottom of the sheet. */
  int head() {
    return hidden ? 0 : k.dp(52);
  }

  int foot() {
    return !hidden && d != null && d.frames.on ? k.dp(78) : 0;
  }

  /** The pictures of the animation, below, when it is on. */
  void strip() {
    if (strip != null) over.removeView(strip);
    strip = null;
    if (d.frames.on) {
      strip = new Frames.Strip(this);
      over.addView(strip, 0, new FrameLayout.LayoutParams(-1, k.dp(78), Gravity.BOTTOM));
    }
  }

  /** Something about the bars changed. */
  void rebuild() {
    quiet();
    build();
  }

  /** He chooses a file of the tablet. */
  void ask(String type, int code) {
    for (String act : new String[] {Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT})
      try {
        startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType(type), code);
        return;
      } catch (ActivityNotFoundException next) {
        continue;
      }
    k.toast(T.s("This tablet has nowhere to choose files from."));
  }

  /** The drawing as it was before its sheet was cut, while this drawing is open. */
  private boolean cut;

  private File before() {
    return new File(getCacheDir(), "antes-do-corte" + Work.EXT);
  }

  private static void copy(File from, File to) throws IOException {
    try (FileInputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
      Work.copy(in, out, Long.MAX_VALUE);
    }
  }

  /** The sheet as it was before, and the drawing with it. */
  private void uncut() {
    Kit.Sheet s = k.sheet(T.s("Go back to the previous canvas?"));
    s.say(T.s("The canvas returns to the size it had. What was drawn after the change goes away with it."));
    s.go(T.s("Back"), "undo", Kit.MAIN, () -> {
      busy(T.s("Restoring the canvas…"));
      save(() -> io.execute(() -> {
        File part = new File(d.file + ".part");
        boolean ok = true;
        try {
          copy(before(), part);
        } catch (IOException e) {
          ok = false;
        }
        ok = ok && part.renameTo(d.file);
        if (!ok) part.delete();
        boolean done = ok;
        handler.post(() -> {
          if (ended) return;
          if (done) again();
          else {
            idle();
            k.toast(T.s("Could not go back. The drawing stays as it is."));
          }
        });
      }));
    });
    s.go(T.s("Leave as it is"), null, Kit.SECOND, () -> {});
    s.show();
  }

  /** The same file, opened from the start. What is in memory goes first: both at once may not fit. */
  private void again() {
    String name = d.file.getName();
    Work w = d;
    if (reel != null) reel.close();
    reel = null;
    slate.d = null;
    d = null;
    root.removeAllViews();
    wait = null;
    busy(T.s("Opening…"));
    io.execute(() -> {
      w.close();
      handler.post(() -> {
        startActivity(new Intent(this, Atelier.class).putExtra("arquivo", name));
        overridePendingTransition(0, 0);
        finish();
      });
    });
  }

  /** The sheet gets another size. What it was stays in the file until it is done. */
  void reshape(Callable<Boolean> how, int w, int h) {
    quiet();
    busy(T.s("Adjusting the canvas…"));
    save(
        () -> {
          if (ended || d == null) return;
          d.forget();
          slate.frozen = true;
          io.execute(
              () -> {
                boolean ok, kept = true;
                try {
                  copy(d.file, before());
                } catch (IOException e) {
                  kept = false; // It will not be possible to undo it.
                }
                boolean can = kept;
                try {
                  ok = how.call();
                } catch (Exception | OutOfMemoryError e) {
                  ok = false;
                }
                boolean done = ok;
                handler.post(
                    () -> {
                      if (ended) return;
                      idle();
                      if (!done) {
                        // Back to how it was in the file.
                        k.toast(T.s("It did not fit in memory. The drawing stays as it was."));
                        again();
                        return;
                      }
                      cut = can;
                      d.resized(w, h);
                      slate.frozen = false;
                      d.refresh();
                      slate.fit();
                      update();
                      did();
                    });
              });
        });
  }

  ImageView icon(String icon, String name, View.OnClickListener l) {
    ImageView v = new ImageView(this);
    v.setScaleType(ImageView.ScaleType.CENTER);
    v.setImageDrawable(k.glyph(icon, 23, 0xffd5dde8));
    v.setBackground(Ink.touch(k.density, 0x00101010, 11, 0));
    v.setContentDescription(name);
    v.setFocusable(true);
    v.setOnClickListener(l);
    return v;
  }

  /** The margins that the bars take from the sheet. */
  void update() {
    if (top == null || d == null) return;
    String[] icons = {"brush", "smudge", "eraser"};
    for (int i = 0; i < 3; i++) {
      boolean on = tool == i;
      tools[i].setImageDrawable(k.glyph(icons[i], 23, on ? Ink.WARM : 0xffd5dde8));
      tools[i].setBackground(Ink.touch(k.density, on ? 0x26ffa06a : 0x00101010, 11, 0));
    }
    undo.setAlpha(d.undoes() || cut ? 1 : .32f);
    redo.setAlpha(d.redoes() ? 1 : .32f);
    swatch.invalidate();
    sizeBar.invalidate();
    strongBar.invalidate();
    if (strip != null) strip.later();
  }

  /** How near the sheet is, and how turned. Of a size that does not change: while two fingers move it, nothing else is put in its place again. */
  private TextView gauge;
  private int gauged = -1;
  private final Runnable gone = () -> {
    if (gauge != null) gauge.setVisibility(View.GONE);
  };

  /** The sheet was moved or brought nearer. */
  void moved() {
    if (over == null || slate == null || gauge == null || hidden || quietUntil >= SystemClock.uptimeMillis()) return;
    int z = Math.round(slate.zoom * 100), t = Math.abs(slate.turn) >= .5f ? Math.round(slate.turn) : 0;
    if (z * 1000 + t != gauged) {
      gauged = z * 1000 + t;
      gauge.setText(z + "%" + (t != 0 ? "   ·   " + t + "°" : ""));
    }
    if (chip.getVisibility() != View.GONE) chip.setVisibility(View.GONE);
    if (gauge.getVisibility() != View.VISIBLE) gauge.setVisibility(View.VISIBLE);
    handler.removeCallbacks(gone);
    handler.postDelayed(gone, 1100);
  }

  private long quietUntil;
  private final Runnable fade = () -> {
    if (chip != null) chip.setVisibility(View.GONE);
  };

  /** A word at the top, for a moment. */
  void flash(String s) {
    if (chip == null || hidden) return;
    gone.run();
    chip.setText(s);
    chip.setCompoundDrawables(null, null, null, null);
    chip.setClickable(false);
    chip.setVisibility(View.VISIBLE);
    handler.removeCallbacks(fade);
    handler.postDelayed(fade, 1100);
  }

  /** One that stays until it is taken away, and that may be touched. */
  void hint(String s) {
    hint(s, null, null);
  }

  void hint(String s, String icon, Runnable r) {
    if (chip == null) return;
    gone.run();
    handler.removeCallbacks(fade);
    if (s == null) {
      quietUntil = 0;
      chip.setVisibility(View.GONE);
      return;
    }
    quietUntil = Long.MAX_VALUE;
    chip.setText(s);
    chip.setCompoundDrawables(icon == null ? null : k.glyph(icon, 17, Ink.WARM), null, null, null);
    chip.setCompoundDrawablePadding(k.dp(8));
    chip.setVisibility(View.VISIBLE);
    if (r != null) k.act(chip, r);
    else {
      chip.setOnClickListener(null);
      chip.setClickable(false);
    }
  }

  /** Four fingers: only the sheet, or everything back. */
  void alone() {
    hidden = !hidden;
    if (panel != null) panel.close();
    over.setVisibility(hidden ? View.INVISIBLE : View.VISIBLE);
    slate.fit();
    if (hidden) k.toast(T.s("Four fingers again bring the controls back"));
  }

  // ---- Tools ----------------------------------------------------------------------------------------

  Brush brush() {
    return held[tool];
  }

  private void take(int n, View from) {
    quiet();
    if (tool == n && !revealing) {
      new Shelf(this).show(from);
      return;
    }
    tool = n;
    update();
  }

  /** Another brush for the tool in use. */
  void hold(Brush b) {
    held[tool] = b.twin();
    keepTools();
    update();
  }

  protected void keepTools() {
    SharedPreferences.Editor e = p.edit();
    for (int i = 0; i < 3; i++) e.putString("pincel" + i, held[i].id()).putFloat("pincelTamanho" + i, held[i].size).putFloat("pincelForca" + i, held[i].strength);
    StringBuilder s = new StringBuilder();
    for (int c : recent) s.append(s.length() == 0 ? "" : ",").append(Integer.toHexString(c));
    e.putInt("ink", color).putInt("tinta2", second).putInt("limiar", threshold).putString("coresUsadas", s.toString());
    if (slate != null) e.putFloat("touch", slate.hand.usual).putInt("touches", slate.hand.known);
    e.apply();
  }

  protected void paint(int c) {
    color = c | 0xff000000;
    if (swatch != null) swatch.invalidate();
  }

  protected Bitmap glance(int side) {
    Bitmap b = Bitmap.createBitmap(side, Math.max(8, side * d.h / d.w), Bitmap.Config.ARGB_8888);
    Engine.shrink(d.doc, 0, b);
    return b;
  }

  protected String called() {
    return d.title;
  }

  /** The colour that came from the sheet. */
  void picked(int c) {
    paint(c);
    hint(null);
    used();
  }

  /** Why one can not draw now; null when one can. */
  String forbidden() {
    Work.Layer l = d.now();
    if (pouring) return null;
    if (!l.on || d.dark.contains(l.group)) return T.s("The layer “{0}” is hidden. Open Layers to show it.", l.name);
    if (l.closed) return T.s("The layer “{0}” is locked.", l.name);
    return null;
  }

  /** A finger came down on the sheet. */
  void touched() {
    if (panel != null) panel.close();
  }

  /** Something was drawn. */
  void did() {
    if (tool == BRUSH && !revealing) used();
    update();
    if (mirror != null) mirror.later();
    reel.tick();
    handler.removeCallbacks(later);
    handler.postDelayed(later, 40000);
  }

  void step(boolean back) {
    quiet();
    if (!d.step(back)) {
      if (back && cut) {
        uncut();
        return;
      }
      flash(back ? T.s("Nothing to undo") : T.s("Nothing to redo"));
      return;
    }
    slate.render();
    if (mirror != null) mirror.later();
    flash(back ? T.s("Undone") : T.s("Redone"));
    update();
    handler.removeCallbacks(later);
    handler.postDelayed(later, 40000);
  }

  /** Whatever was half done is finished. */
  void quiet() {
    if (slate == null) return;
    if (panel != null) panel.close();
    slate.stop(true);
    if (slate.mode != null) slate.mode.close();
    slate.picker = false;
    if (pouring) {
      pouring = false;
      hint(null);
    }
  }

  void mode(Slate.Mode m) {
    slate.mode = m;
    slate.invalidate();
  }

  void wipe() {
    if (forbidden() != null) return;
    int[] b = new int[4];
    Engine.eraseAll(d.doc, d.now().target(), b);
    if (d.patched()) {
      slate.changed(b);
      flash(T.s("Layer cleared"));
      did();
    }
  }

  // ---- Shapes ----------------------------------------------------------------------------------------

  void formed(String name) {
    hint(name);
  }

  void formReady() {
    hint(T.s("Edit {0}", slate.form.name().toLowerCase(T.locale)), "edit", () -> {
      shaping = !shaping;
      if (shaping) {
        wasShaping = true;
        hint(T.s("Pull the points. Tap outside to finish"));
      }
      slate.invalidate();
    });
    handler.postDelayed(() -> {
      if (!ended && slate.waiting && !shaping) slate.dry();
    }, 6000);
  }

  void formGone() {
    hint(null);
    slate.invalidate();
  }

  // ---- Filling -------------------------------------------------------------------------------------------

  /** Fills from this point of the drawing. */
  boolean pour(float x, float y) {
    String no = d.now().closed || !d.now().on ? forbidden() : null;
    if (pouring && (d.now().closed || !d.now().on)) no = T.s("The layer is hidden or locked.");
    if (no != null) {
      k.toast(no);
      return false;
    }
    int[] b = new int[4];
    Work.Layer l = d.now();
    boolean mask = l.target() == l.mask;
    Engine.fill(d.doc, l.target(), (int) Math.floor(x), (int) Math.floor(y), color, threshold * 255 / 100, d.reference == null ? 0 : d.reference.id, l.lock && !mask, b);
    if (!d.patched(l, mask)) return false;
    slate.changed(b);
    return true;
  }

  /** Taps fill, one after the other. */
  void pourMore() {
    pouring = true;
    hint(T.s("Tap to fill. Here to finish"), "bucket", () -> {
      mode(null);
      pouring = false;
      hint(null);
    });
    mode(new Slate.Mode() {
      public void down(float x, float y) {}

      public void move(float x, float y) {}

      public void up(float x, float y) {
        if (pour(x, y)) did();
      }

      public void cancel() {}

      public void draw(Canvas c) {}

      public void close() {
        mode(null);
        pouring = false;
        hint(null);
      }
    });
  }

  // ---- Choosing and moving ---------------------------------------------------------------------------------

  void choose() {
    boolean on = slate.mode instanceof Choose;
    quiet();
    if (!on) new Choose(this).start();
  }

  void transform() {
    boolean on = slate.mode instanceof Move;
    quiet();
    if (on) return;
    String no = forbidden();
    if (no != null) k.toast(no);
    else new Move(this).start(null);
  }

  /** What was cut or copied, for as long as the studio is open. */
  private Bitmap clip;

  void clipboard() {
    slate.stop(false);
    Panel w = new Panel(this, T.s("Copy and paste"), null, 330);
    w.line("eraser", T.s("Cut"), null, () -> take(true, false));
    w.line("copy", T.s("Copy"), null, () -> take(false, false));
    w.line("layers", T.s("Copy all"), T.s("All the layers together."), () -> take(false, true));
    if (clip != null) w.line("file", T.s("Paste"), null, this::paste);
    w.line("copy", T.s("Copy and paste"), T.s("On a new layer."), () -> {
      if (take(false, false)) paste();
    });
    w.line("eraser", T.s("Cut and paste"), T.s("On a new layer."), () -> {
      if (take(true, false)) paste();
    });
    w.show();
  }

  private int clipX, clipY;

  boolean take(boolean cut, boolean all) {
    int[] b = new int[4];
    try {
      if (all) {
        Bitmap q = Bitmap.createBitmap(d.w, d.h, Bitmap.Config.ARGB_8888);
        Engine.get(d.doc, 0, q);
        clip = q;
        clipX = clipY = 0;
        k.toast(T.s("Copied"));
        return true;
      }
      Work.Layer l = d.now();
      if (cut && l.closed) {
        k.toast(T.s("The layer is locked."));
        return false;
      }
      long piece = Engine.lift(d.doc, l.id, cut, b);
      if (piece == 0) {
        k.toast(T.s("There is nothing here to copy."));
        return false;
      }
      clip = Bitmap.createBitmap(b[2] - b[0], b[3] - b[1], Bitmap.Config.ARGB_8888);
      Engine.pieceTo(piece, clip.getWidth(), clip.getHeight(), clip);
      Engine.pieceFree(piece);
      clipX = b[0];
      clipY = b[1];
      if (cut && d.patched(l, false)) {
        slate.changed(b);
        did();
      }
      k.toast(cut ? T.s("Cut out") : T.s("Copied"));
      return true;
    } catch (OutOfMemoryError e) {
      k.toast(T.s("Not enough memory to copy."));
      return false;
    }
  }

  void paste() {
    if (clip != null) insert(clip, T.s("Pasted"), clipX, clipY, true);
  }

  /** A picture comes in as a layer of its own, ready to be placed. */
  void insert(Bitmap b, String name, int x, int y, boolean move) {
    if (d.full()) {
      k.toast(T.s("This canvas has reached its limit of {0} layers. Merge some.", d.most()));
      return;
    }
    quiet();
    try {
      d.begin();
      Work.Layer l = d.add(name);
      Engine.put(d.doc, l.id, b, x, y);
      l.mark();
      d.end();
      Engine.selNone(d.doc);
      slate.all();
      did();
      if (move) new Move(this).start(null);
    } catch (OutOfMemoryError e) {
      d.end();
      k.toast(T.s("Not enough memory for another layer."));
    }
  }

  // ---- Keeping ----------------------------------------------------------------------------------------------------

  private final Runnable later = () -> save(null);
  private boolean saving;
  private Runnable then;

  void remember() {
    if (d == null || d.file == null) return;
    noted();
    p.edit().putString("lastArt", d.file.getName()).putString("lastArtName", d.title).apply();
  }

  /** What is on the screen, for the day in which the engine closes the app without a word. */
  private void noted() {
    String s = d != null && d.file != null ? d.file.getName() : getIntent().getStringExtra("arquivo");
    if (front) Health.at(this, s == null ? "novo" : s);
  }

  /** Writes down what changed, apart; then runs what comes next. */
  void save(Runnable after) {
    handler.removeCallbacks(later);
    if (after != null) then = after;
    if (saving) return;
    if (d == null || d.doc == 0 || d.version == d.saved && d.file.isFile()) {
      after();
      return;
    }
    Work.Save s;
    try {
      if (slate != null) slate.guide.write(d.extra);
      s = d.new Save();
    } catch (Throwable e) {
      d.forget(); // Some room, and once more.
      try {
        s = d.new Save();
      } catch (Throwable again) {
        k.toast(T.s("Could not save now: not enough memory."));
        after();
        return;
      }
    }
    saving = true;
    Work.Save job = s;
    Work of = d;
    Again.writing.incrementAndGet();
    io.execute(
        () -> {
          Throwable bad = null;
          try {
            job.write();
          } catch (Throwable e) {
            bad = e;
          } finally {
            Again.writing.decrementAndGet();
          }
          Throwable why = bad;
          handler.post(
              () -> {
                saving = false;
                if (why == null) {
                  job.done();
                  if (of == d) remember();
                  look();
                } else if (!ended) k.toast(T.s("The drawing was not saved. Check whether there is room on the tablet."));
                if (then != null && why == null && of.version != of.saved) save(null);
                else after();
              });
        });
  }

  private void after() {
    Runnable r = then;
    then = null;
    if (r != null) r.run();
  }

  /** The picture for the start screen. */
  private void look() {
    if (d == null || d.doc == 0) return;
    try {
      float s = Math.min(1, 720f / d.w);
      Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(d.w * s)), Math.max(1, Math.round(d.h * s)), Bitmap.Config.ARGB_8888);
      Engine.shrink(d.doc, 0, b);
      String name = d.file.getName();
      File f = new File(getFilesDir(), "capa-desenho.jpg");
      new Thread(
              () -> {
                Bitmap flat = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.RGB_565);
                flat.eraseColor(Color.WHITE);
                new Canvas(flat).drawBitmap(b, 0, 0, null);
                File t = new File(f + ".part");
                try (FileOutputStream out = new FileOutputStream(t)) {
                  flat.compress(Bitmap.CompressFormat.JPEG, 86, out);
                } catch (IOException e) {
                  return;
                }
                if (t.renameTo(f)) p.edit().putString("lookOf", name).apply();
              },
              "capa")
          .start();
    } catch (OutOfMemoryError e) {
      return; // The start screen shows the fox instead.
    }
  }

  private FrameLayout wait;

  void busy(String s) {
    if (wait != null) return;
    wait = new FrameLayout(this);
    wait.setClickable(true);
    wait.setBackgroundColor(0x990b1118);
    LinearLayout l = k.pad(k.row(), 22, 18);
    l.setBackground(Ink.box(k.density, 0xf5172230, 16, 0xff2c3a4d));
    ProgressBar b = new ProgressBar(this);
    k.add(l, b, 34, 34);
    k.gap(l, 16);
    k.add(l, k.strong(s, 15, Ink.TEXT), -2, -2);
    wait.addView(l, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    root.addView(wait, new FrameLayout.LayoutParams(-1, -1));
  }

  void idle() {
    if (wait != null) root.removeView(wait);
    wait = null;
  }

  void leave() {
    if (d == null) {
      finish();
      return;
    }
    quiet();
    keepTools();
    if (d.version == d.saved && d.file.isFile()) {
      finish();
      return;
    }
    busy(T.s("Saving…"));
    save(this::finish);
  }

  public void onUserInteraction() {
    super.onUserInteraction();
    awake.touched();
  }

  protected void onPause() {
    front = false;
    awake.leave();
    Health.at(this, null);
    if (d != null) {
      quiet();
      keepTools();
      save(null);
    }
    super.onPause();
  }

  protected void onResume() {
    super.onResume();
    front = true;
    awake.come();
    noted();
    if (slate != null) {
      // What was learned in the practice, or on a page of a notebook.
      slate.hand.usual = p.getFloat("touch", 0);
      slate.hand.known = p.getInt("touches", 0);
    }
    // Some may have come in through the gallery.
    List<Brush> now = Brush.mine(p);
    if (now.size() > mine.size()) {
      mine.clear();
      mine.addAll(now);
    }
    Kit.whole(this);
    Light.warm(this);
  }

  protected void onSaveInstanceState(Bundle b) {
    if (d != null && d.file != null && d.file.isFile()) b.putString("arquivo", d.file.getName());
    super.onSaveInstanceState(b);
  }

  protected void onDestroy() {
    ended = true;
    handler.removeCallbacksAndMessages(null);
    k.closeAll();
    Work w = d;
    if (reel != null) reel.close();
    if (mirror != null) mirror.shut();
    if (slate != null) slate.d = null;
    d = null;
    boolean gone = cut;
    // After what is still being written.
    io.execute(() -> {
      if (w != null) w.close();
      if (gone) before().delete();
    });
    io.shutdown();
    super.onDestroy();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    if (d == null) return;
    if (player != null) player.run();
    quiet();
    build();
  }

  public void onBackPressed() {
    if (wait != null) return;
    if (player != null) {
      player.run();
      return;
    }
    if (fast.shut()) return;
    if (panel != null) {
      panel.close();
      return;
    }
    if (hidden) {
      alone();
      return;
    }
    if (slate != null && (slate.mode != null || slate.waiting)) {
      quiet();
      return;
    }
    leave();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (d == null) return super.onKeyDown(key, e);
    if (key == KeyEvent.KEYCODE_MENU) {
      if (e.getRepeatCount() == 0) alone();
      return true;
    }
    if (key == KeyEvent.KEYCODE_VOLUME_DOWN && p.getBoolean("volumeDesfaz", true)) {
      if (e.getRepeatCount() == 0) step(true);
      return true;
    }
    if (key == KeyEvent.KEYCODE_VOLUME_UP && p.getBoolean("volumeDesfaz", true)) {
      if (e.getRepeatCount() == 0) step(false);
      return true;
    }
    return super.onKeyDown(key, e);
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (result != RESULT_OK || i == null || i.getData() == null || d == null) return;
    if (what == PHOTO) {
      busy(T.s("Importing the image…"));
      android.net.Uri u = i.getData();
      int most = Math.max(d.w, d.h);
      io.execute(
          () -> {
            Bitmap b = null;
            try {
              b = Work.picture(this, u, most);
            } catch (Throwable e) {
              b = null;
            }
            Bitmap got = b;
            handler.post(
                () -> {
                  if (ended) return;
                  idle();
                  if (got == null) k.toast(T.s("Could not open this image."));
                  else insert(got, T.s("Image"), (d.w - got.getWidth()) / 2, (d.h - got.getHeight()) / 2, true);
                });
          });
    } else if (what == EXPORT) Out.finish(this, i.getData());
    else if ((what == FONT || what == MIRROR || what == TIP) && back != null) {
      Got g = back;
      back = null;
      g.it(i.getData());
    }
  }

  // ---- The colour, and the two sliders -----------------------------------------------------------------------------

  /** The colour in use. A tap opens the colours; dragged over the sheet, it fills. */
  private static final class Swatch extends View {
    private final Atelier a;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float x0, y0;
    private boolean dragging, filled;
    private View dot;
    private final Runnable wait = this::settle;
    private float dropX, dropY, slideX;
    private int from;

    Swatch(Atelier a) {
      super(a);
      this.a = a;
      setContentDescription(T.s("Color"));
      setFocusable(true);
      setClickable(true);
    }

    protected void onDraw(Canvas c) {
      float r = Math.min(getWidth(), getHeight()) / 2f - a.k.dp(5), x = getWidth() / 2f, y = getHeight() / 2f;
      p.setStyle(Paint.Style.FILL);
      p.setColor(a.color);
      c.drawCircle(x, y, r, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(a.k.dp(1.5f));
      p.setColor(0x80ffffff);
      c.drawCircle(x, y, r, p);
    }

    public boolean performClick() {
      super.performClick();
      a.quietPanel();
      new Colors(a).show(this);
      return true;
    }

    public boolean onTouchEvent(MotionEvent e) {
      float x = e.getRawX(), y = e.getRawY();
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          x0 = x;
          y0 = y;
          dragging = filled = false;
          return true;
        case MotionEvent.ACTION_MOVE:
          if (!dragging && Math.hypot(x - x0, y - y0) > a.k.dp(16)) {
            dragging = true;
            a.quietPanel();
            a.slate.stop(true);
            dot = new View(a);
            dot.setBackground(Ink.box(a.k.density, a.color, 26, 0xccffffff));
            a.over.addView(dot, new FrameLayout.LayoutParams(a.k.dp(46), a.k.dp(46)));
          }
          if (!dragging) return true;
          if (filled) {
            // Still down after it filled: to the side, more or less of what is around.
            int t = Math.max(0, Math.min(100, from + (int) ((x - slideX) / a.k.dp(3))));
            if (t != a.threshold) {
              a.threshold = t;
              if (a.d.step(true)) a.slate.render();
              a.pour(dropX, dropY);
              a.hint(T.s("Threshold {0}%", t));
            }
            return true;
          }
          int[] at = new int[2];
          a.over.getLocationOnScreen(at);
          dot.setTranslationX(x - at[0] - a.k.dp(23));
          dot.setTranslationY(y - at[1] - a.k.dp(60));
          removeCallbacks(wait);
          if (y > at[1] + a.k.dp(80)) {
            float[] q = a.slate.at(x - at[0], y - at[1] - a.k.dp(37));
            dropX = q[0];
            dropY = q[1];
            slideX = x;
            postDelayed(wait, 480);
          } else dropX = -1;
          return true;
        case MotionEvent.ACTION_UP:
          removeCallbacks(wait);
          if (!dragging) performClick();
          else {
            if (!filled && dropX >= 0 && dropY >= 0) filled = a.pour(dropX, dropY);
            if (dot != null) a.over.removeView(dot);
            dot = null;
            if (filled) {
              a.did();
              a.used();
              a.hint(T.s("Keep filling"), "bucket", a::pourMore);
              postDelayed(() -> {
                if (!a.ended && !a.pouring && a.slate.mode == null && !a.slate.waiting) a.hint(null);
              }, 3500);
            } else a.hint(null);
          }
          dragging = false;
          return true;
        case MotionEvent.ACTION_CANCEL:
          removeCallbacks(wait);
          if (dot != null) a.over.removeView(dot);
          dot = null;
          dragging = false;
          return true;
      }
      return true;
    }

    private void settle() {
      if (!dragging || filled || dropX < 0) return;
      from = a.threshold;
      filled = a.pour(dropX, dropY);
      if (!filled) return;
      performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
      if (dot != null) dot.setVisibility(View.INVISIBLE);
      a.hint(T.s("Threshold {0}%   ·   slide sideways", a.threshold));
    }
  }

  void quietPanel() {
    if (panel != null) panel.close();
  }

  /** How thick, or how strong. The finger may go far to the side, to be more precise. */
  private static final class Bar extends View {
    private final Atelier a;
    private final boolean strong;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float y0, from;
    private Look look;

    Bar(Atelier a, boolean strong) {
      super(a);
      this.a = a;
      this.strong = strong;
      setContentDescription(strong ? T.s("Opacity") : T.s("Size"));
    }

    private float now() {
      Brush b = a.brush();
      return strong ? b.strength : b.size;
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), m = a.k.dp(8), v = now(), y = m + (h - 2 * m) * (1 - v);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xff43556c);
      if (strong) {
        r.set(w / 2 - a.k.dp(5), m, w / 2 + a.k.dp(5), h - m);
        c.drawRoundRect(r, a.k.dp(5), a.k.dp(5), p);
      } else {
        // Thicker where the brush is thicker.
        Path q = new Path();
        q.moveTo(w / 2 - a.k.dp(8), m);
        q.lineTo(w / 2 + a.k.dp(8), m);
        q.lineTo(w / 2 + a.k.dp(1.5f), h - m);
        q.lineTo(w / 2 - a.k.dp(1.5f), h - m);
        q.close();
        c.drawPath(q, p);
      }
      p.setColor(0xff8a98ab);
      for (float x : a.brush().marks) if (!strong) c.drawRect(w / 2 - a.k.dp(12), m + (h - 2 * m) * (1 - x) - 1, w / 2 + a.k.dp(12), m + (h - 2 * m) * (1 - x) + 1, p);
      p.setColor(0x40000000);
      r.set(w / 2 - a.k.dp(16), y - a.k.dp(7), w / 2 + a.k.dp(16), y + a.k.dp(9));
      c.drawRoundRect(r, a.k.dp(8), a.k.dp(8), p);
      p.setColor(0xffe9eef5);
      r.set(w / 2 - a.k.dp(16), y - a.k.dp(8), w / 2 + a.k.dp(16), y + a.k.dp(8));
      c.drawRoundRect(r, a.k.dp(8), a.k.dp(8), p);
    }

    public boolean onTouchEvent(MotionEvent e) {
      float h = getHeight() - 2 * a.k.dp(8);
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
        getParent().requestDisallowInterceptTouchEvent(true);
        a.quietPanel();
        y0 = e.getY();
        from = now();
        float at = 1 - (e.getY() - a.k.dp(8)) / h;
        if (Math.abs(at - from) > .09f) from = Math.max(0, Math.min(1, at));
        look = new Look(a);
        a.over.addView(look, new FrameLayout.LayoutParams(a.k.dp(190), a.k.dp(190), Gravity.CENTER));
      }
      float far = Math.max(1, Math.abs(e.getX() - getWidth() / 2f) / a.k.dp(70)), v = from - (e.getY() - y0) / h / far;
      v = Math.max(0, Math.min(1, v));
      if (strong) a.brush().strength = Math.max(.01f, v);
      else {
        for (float x : a.brush().marks) if (Math.abs(x - v) < .02f) v = x;
        a.brush().size = v;
      }
      invalidate();
      if (look != null) look.show(strong);
      if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
        a.over.removeView(look);
        look = null;
        a.keepTools();
      }
      return true;
    }
  }

  /** The brush in its true size on the screen, while its size changes. */
  private static final class Look extends View {
    private final Atelier a;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean strong;

    Look(Atelier a) {
      super(a);
      this.a = a;
    }

    void show(boolean strong) {
      this.strong = strong;
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight();
      Brush b = a.brush();
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xe6172230);
      c.drawRoundRect(new RectF(0, 0, w, h), a.k.dp(18), a.k.dp(18), p);
      float d = b.points(b.size, a.d.scale()), r = Math.min(d * a.slate.zoom / 2, h * .36f);
      p.setColor(a.color);
      p.setAlpha(strong ? Math.max(6, (int) (255 * b.strength)) : 255);
      c.drawCircle(w / 2, h * .43f, Math.max(1, r), p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(a.k.dp(1.3f));
      p.setColor(0xccffffff);
      c.drawCircle(w / 2, h * .43f, Math.max(1, r), p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(Ink.TEXT);
      p.setTypeface(a.k.semi);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTextSize(a.k.dp(15));
      c.drawText(strong ? Math.round(b.strength * 100) + "%" : (d < 10 ? String.format(T.locale, "%.1f", d) : "" + Math.round(d)) + " px", w / 2, h - a.k.dp(12), p);
    }
  }
}
