package os.cloudpanels.notes;

import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.brisa.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.*;

/** A notebook that is open: one page at a time, and the pens at hand. */
public final class Writer extends Table {
  private static final int[] INKS = {0xff1c2a44, 0xff2457b3, 0xffb3261e, 0xff1f7a4d, 0xff6b3fa0, 0xffb3541e, 0xff101010, 0xffe9eef5};
  private static final int[] LIGHTS = {0xffffe34d, 0xff9bf06a, 0xff7fd6ff, 0xffffa6c9, 0xffffbf66, 0xffc9a8ff};
  Leaf leaf;
  private Notebook book;
  private int at;
  private boolean ended;
  private FrameLayout root;
  private LinearLayout top;
  private TextView count;
  private ImageView undo, redo;
  private final ImageView[] tools = new ImageView[5];
  private LinearLayout holder;
  private Swatch swatch;
  private TextView pill;
  private final Handler handler = new Handler();
  private final ExecutorService io = Executors.newSingleThreadExecutor();

  int tool, kind, markColor = LIGHTS[0];
  float size = 5, markSize = 30;
  boolean rubFine;
  private Awake awake;

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.SKY;
    Pictures.ready();
    Kit.whole(this);
    awake = new Awake(this);
    book = Notebook.of(this, getIntent().getStringExtra("caderno"));
    if (book == null) {
      finish();
      return;
    }
    if (book.days()) book.pages.add("d" + getIntent().getIntExtra("dia", Days.today()));
    at = b != null ? b.getInt("em", book.at) : getIntent().getIntExtra("folha", book.at);
    at = Math.max(0, Math.min(at, book.pages.size() - 1));
    color = p.getInt("tinta", INKS[0]);
    second = p.getInt("tinta3", INKS[1]);
    kind = p.getInt("caneta", Page.PEN);
    size = p.getFloat("canetaGrossa", 5);
    markColor = p.getInt("marcaCor", LIGHTS[0]);
    markSize = p.getFloat("marcaGrossa", 30);
    rubFine = p.getBoolean("borrachaFina", false);
    root = new FrameLayout(this);
    root.setBackgroundColor(0xff0b1118);
    setContentView(root);
    leaf = new Leaf(this);
    leaf.penOnly = p.getBoolean("soCaneta", false);
    leaf.touch.guard = p.getBoolean("guard", true);
    leaf.touch.usual = p.getFloat("touch", 0);
    leaf.touch.known = p.getInt("touches", 0);
    build();
    open(at);
    Health.wake(this);
  }

  private void build() {
    shut();
    root.removeAllViews();
    int bar = k.dp(52);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
    lp.topMargin = bar;
    root.addView(leaf, lp);
    over = new FrameLayout(this);
    root.addView(over, new FrameLayout.LayoutParams(-1, -1));
    top = k.pad(k.row(), 4, 3, 6, 3);
    top.setBackgroundColor(0xff0f1722);
    top.setClickable(true);
    boolean narrow = k.width() < 560;
    int w = narrow ? 38 : 43;
    k.add(top, icon("back", T.s("Back"), v -> leave()), w, 46);
    if (!book.days()) {
      // The pages in a place of their own: two arrows to the left side by side would be a riddle.
      LinearLayout book = k.row();
      book.setBackground(Ink.box(k.density, 0xff182432, 12, 0));
      if (!narrow) k.add(book, icon("previous", T.s("Previous page"), v -> turn(-1)), 34, 38);
      count = k.strong("", 13.5f, Ink.TEXT);
      count.setGravity(Gravity.CENTER);
      count.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
      k.act(count, this::pages);
      k.add(book, count, 56, 38);
      if (!narrow) k.add(book, icon("next", T.s("Next page"), v -> turn(1)), 34, 38);
      k.add(top, book, -2, 38);
    } else {
      count = null;
      int day = Integer.parseInt(book.pages.get(at).substring(1));
      TextView t = k.one(k.strong(narrow ? Days.near(day) : Days.brief(day), 14.5f, Ink.TEXT));
      k.add(top, t, narrow ? 90 : 170, -2);
    }
    k.push(top);
    undo = icon("undo", T.s("Undo"), v -> step(true));
    redo = icon("redo", T.s("Redo"), v -> step(false));
    k.add(top, undo, w, 46);
    if (!narrow) k.add(top, redo, w, 46);
    k.gap(top, 4);
    String[] icons = {"pen", "marker", "eraser", "lasso", "text"}, names = {T.s("Pen"), T.s("Highlighter"), T.s("Eraser"), T.s("Lasso"), T.s("Type")};
    for (int i = 0; i < 5; i++) {
      int n = i;
      tools[i] = icon(icons[i], names[i], v -> take(n, v));
      k.add(top, tools[i], w, 46);
    }
    k.gap(top, 2);
    k.add(top, swatch = new Swatch(), w, 46);
    k.add(top, icon("more", T.s("More"), v -> more(v)), w - 4, 46);
    over.addView(top, new FrameLayout.LayoutParams(-1, bar, Gravity.TOP));
    pill = k.button(T.s("Turn into text"), "text", Kit.SECOND, this::clean);
    pill.setTextSize(13.5f);
    k.pad(pill, 13, 5);
    pill.setMinHeight(k.dp(40));
    pill.setBackground(Ink.touch(k.density, 0xf0182432, 20, 0xff3a5a75));
    FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
    at.setMargins(0, bar + k.dp(8), k.dp(10), 0);
    over.addView(pill, at);
    pill.setVisibility(View.GONE);
    Light.warm(this);
    update();
    if (leaf.holding()) chose();
  }

  private ImageView icon(String icon, String name, View.OnClickListener l) {
    ImageView v = new ImageView(this);
    v.setScaleType(ImageView.ScaleType.CENTER);
    v.setImageDrawable(k.glyph(icon, 22, 0xffd5dde8));
    v.setBackground(Ink.touch(k.density, 0x00101010, 11, 0));
    v.setContentDescription(name);
    v.setFocusable(true);
    v.setOnClickListener(l);
    return v;
  }

  void update() {
    String[] icons = {"pen", "marker", "eraser", "lasso", "text"};
    for (int i = 0; i < 5; i++) {
      tools[i].setImageDrawable(k.glyph(icons[i], 22, tool == i ? Ink.SKY : 0xffd5dde8));
      tools[i].setBackground(Ink.touch(k.density, tool == i ? 0x268fd3ff : 0x00101010, 11, 0));
    }
    undo.setAlpha(leaf.undoes() ? 1 : .32f);
    redo.setAlpha(leaf.redoes() ? 1 : .32f);
    if (count != null) count.setText((at + 1) + " / " + book.pages.size());
    swatch.invalidate();
  }

  private final class Swatch extends View {
    private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

    Swatch() {
      super(Writer.this);
      setContentDescription(T.s("Color"));
      k.act(this, () -> {
        if (tool == Leaf.MARK) pen(this);
        else colors(this);
      });
    }

    protected void onDraw(Canvas c) {
      float r = k.dp(13), x = getWidth() / 2f, y = getHeight() / 2f;
      q.setStyle(Paint.Style.FILL);
      q.setColor(tool == Leaf.MARK ? markColor : Paper.seen(color, leaf.page.tint));
      c.drawCircle(x, y, r, q);
      q.setStyle(Paint.Style.STROKE);
      q.setStrokeWidth(k.dp(1.5f));
      q.setColor(0x90ffffff);
      c.drawCircle(x, y, r, q);
    }
  }

  // ---- The pens ------------------------------------------------------------------------------------------

  private void take(int n, View from) {
    boolean same = tool == n;
    shut();
    if (n != Leaf.LASSO) leaf.let();
    tool = n;
    update();
    if (n == Leaf.LASSO && !same) k.toast(T.s("Draw around what you want to move, copy or delete"));
    else if (n == Leaf.TYPE && !same) k.toast(T.s("Tap the page where the text starts"));
    else if (same && n == Leaf.RUB) rubber(from);
    else if (same && n < Leaf.RUB) pen(from);
    else if (same && n == Leaf.LASSO) {
      if (!Leaf.clip.isEmpty() || !Leaf.clipWords.isEmpty()) leaf.paste();
      else k.toast(T.s("Draw around what you want to move, copy or delete"));
    }
  }

  private void rubber(View from) {
    Panel w = new Panel(this, T.s("Eraser"), from, 330);
    k.put(w.body, k.tabs(new String[] {T.s("Whole stroke"), T.s("Only where it passes")}, null, rubFine ? 1 : 0, n -> {
      rubFine = n == 1;
      p.edit().putBoolean("borrachaFina", rubFine).apply();
      w.close();
    }));
    k.gap(w.body, 8);
    w.line("trash", T.s("Clear the page"), T.s("You can undo it."), leaf::wipe);
    w.show();
  }

  /** What the pen is like: its tip, how thick, and its ink. */
  private void pen(View from) {
    boolean mark = tool == Leaf.MARK;
    Panel w = new Panel(this, mark ? T.s("Highlighter") : T.s("Pen"), from, 360);
    View[] try_ = new View[1];
    if (!mark) {
      LinearLayout room = k.put(w.body, k.col());
      Runnable[] fill = new Runnable[1];
      fill[0] = () -> {
        room.removeAllViews();
        room.addView(k.tabs(new String[] {T.s("Ballpoint"), T.s("Ink pen"), T.s("Pencil")}, null, kind, n -> {
          kind = n;
          fill[0].run();
          try_[0].invalidate();
        }));
      };
      fill[0].run();
      k.gap(w.body, 6);
    }
    try_[0] = new View(this) {
      private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);

      protected void onDraw(Canvas c) {
        float h = getHeight(), x = getWidth();
        q.setStyle(Paint.Style.FILL);
        q.setColor(Paper.back(leaf.page.tint));
        c.drawRoundRect(new RectF(0, 0, x, h), k.dp(11), k.dp(11), q);
        Path g = new Path();
        g.moveTo(x * .12f, h * .62f);
        g.cubicTo(x * .32f, h * .05f, x * .46f, h * 1.1f, x * .62f, h * .45f);
        g.cubicTo(x * .72f, h * .1f, x * .8f, h * .85f, x * .9f, h * .42f);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeCap(Paint.Cap.ROUND);
        q.setStrokeWidth((mark ? markSize : size) * leaf.scale);
        q.setColor(mark ? markColor & 0xffffff | 0x99000000 : Paper.seen(color, leaf.page.tint));
        if (kind == Page.PENCIL && !mark) q.setAlpha(190);
        c.drawPath(g, q);
      }
    };
    k.add(w.body, try_[0], -1, 66);
    k.gap(w.body, 4);
    w.dial(w.body, T.s("Thickness"), mark ? 10 : 2, mark ? 80 : 30, Math.round(mark ? markSize : size), "", (n, up) -> {
      if (mark) markSize = n;
      else size = n;
      try_[0].invalidate();
    });
    k.gap(w.body, 8);
    LinearLayout r = k.row();
    for (int c : mark ? LIGHTS : INKS) {
      FrameLayout f = new FrameLayout(this);
      View v = new View(this);
      v.setBackground(Ink.box(k.density, mark ? c : Paper.seen(c, leaf.page.tint), 16, 0x66ffffff));
      f.addView(v, new FrameLayout.LayoutParams(k.dp(30), k.dp(30), Gravity.CENTER));
      if (c == (mark ? markColor : color)) f.setBackground(Ink.box(k.density, 0x228fd3ff, 12, 0x998fd3ff));
      f.setContentDescription(T.s("Ink~2"));
      k.act(f, () -> {
        if (mark) markColor = c;
        else paint(c);
        update();
        w.close();
      });
      k.add(r, f, 0, 42, 1);
    }
    k.put(w.body, r);
    if (!mark) {
      k.gap(w.body, 8);
      k.put(w.body, k.button(T.s("More colors"), "palette", Kit.SECOND, () -> {
        w.close();
        colors(from);
      }));
    }
    w.onClose = this::keepTools;
    w.show();
  }

  protected void paint(int c) {
    color = c | 0xff000000;
    if (tool == Leaf.RUB || tool == Leaf.MARK) tool = Leaf.WRITE;
    if (leaf.holding()) leaf.recolor(color);
    update();
  }

  protected Bitmap glance(int side) {
    return Notebook.picture(this, leaf.page, side, true);
  }

  protected String called() {
    return book.name;
  }

  protected void keepTools() {
    p.edit().putInt("tinta", color).putInt("tinta3", second).putInt("caneta", kind).putFloat("canetaGrossa", size).putInt("marcaCor", markColor).putFloat("marcaGrossa", markSize).putFloat("touch", leaf.touch.usual).putInt("touches", leaf.touch.known).apply();
  }

  // ---- What the page asks for ---------------------------------------------------------------------------------

  /** A finger came down. */
  void touched() {
    shut();
    if (pill != null) pill.setVisibility(View.GONE);
    handler.removeCallbacks(rest);
    handler.postDelayed(rest, 1600);
  }

  void did() {
    update();
    handler.removeCallbacks(rest);
    handler.postDelayed(rest, 1600);
    handler.removeCallbacks(later);
    handler.postDelayed(later, 5000);
  }

  void step(boolean back) {
    shut();
    if (!leaf.step(back)) k.toast(back ? T.s("Nothing to undo") : T.s("Nothing to redo"));
    update();
  }

  /** Typed words, new or to be put right. */
  void type(float x, float y) {
    Page.Words old = leaf.at(x, y);
    Kit.Sheet s = k.sheet(old == null ? T.s("Type") : T.s("Change the text"));
    EditText e = k.field(T.s("Write here"), old == null ? "" : old.text, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 4000);
    e.setSingleLine(false);
    e.setMinLines(3);
    e.setMaxLines(8);
    e.setGravity(Gravity.TOP);
    k.put(s.body, e);
    float[] big = {old == null ? p.getFloat("letra", 34) : old.size};
    k.gap(s.body, 6);
    LinearLayout r = k.row();
    k.add(r, k.text(T.s("Font"), 13.5f, Ink.MUTED), 60, -2);
    k.add(r, k.slider(T.s("Letter size"), 16, 90, Math.round(big[0]), (n, up) -> big[0] = n), 0, 40, 1);
    k.put(s.body, r);
    s.go(T.s("Done"), "check", Kit.MAIN, () -> {
      p.edit().putFloat("letra", big[0]).apply();
      leaf.write(old, e.getText().toString().trim(), x, y, old == null ? color : old.color, big[0]);
    });
    if (old != null) s.go(T.s("Delete"), "trash", Kit.DANGER, () -> leaf.write(old, "", 0, 0, 0, 0));
    s.show();
    k.keyboard(e);
  }

  /** Something is in the lasso: what can be done with it. */
  void chose() {
    letGo();
    holder = k.pad(k.row(), 8, 6);
    holder.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    holder.setClickable(true);
    Object[][] all = {
      {"copy", T.s("Copy"), (Runnable) () -> {
        leaf.copy();
        k.toast(T.s("Copied. Tap the lasso again to paste"));
      }},
      {"stamp", T.s("Repeat"), (Runnable) () -> {
        leaf.copy();
        leaf.paste();
      }},
      {"text", T.s("Turn into text"), (Runnable) this::clean},
      {"palette", T.s("Color"), (Runnable) () -> colors(null)},
      {"trash", T.s("Delete"), (Runnable) leaf::remove},
      {"check", T.s("Done"), (Runnable) leaf::let}
    };
    pill();
    for (Object[] o : all) {
      LinearLayout l = k.pad(k.col(), k.width() < 480 ? 6 : 11, 5);
      l.setGravity(Gravity.CENTER);
      l.setBackground(Ink.touch(k.density, 0x00101010, 11, 0));
      ImageView v = new ImageView(this);
      v.setImageDrawable(k.glyph((String) o[0], 21, Ink.TEXT));
      k.add(l, v, 22, 22);
      k.gap(l, 4);
      k.add(l, k.text((String) o[1], 12, Ink.MUTED), -2, -2);
      l.setContentDescription((String) o[1]);
      k.act(l, (Runnable) o[2]);
      k.add(holder, l, -2, -2);
    }
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(14);
    over.addView(holder, lp);
  }

  void letGo() {
    if (holder != null) over.removeView(holder);
    holder = null;
    pill();
  }

  /** The button that turns the writing into typed words. While he writes it is out of the way. */
  private void pill() {
    handler.removeCallbacks(rest);
    if (pill == null) return;
    boolean any = false;
    if (leaf != null && !leaf.holding()) for (Page.Mark m : leaf.page.marks) any |= m.kind != Page.MARKER;
    pill.setVisibility(any ? View.VISIBLE : View.GONE);
  }

  private final Runnable rest = this::pill;

  // ---- Pages ------------------------------------------------------------------------------------------------------

  private void open(int n) {
    at = n;
    Page g;
    try {
      g = Page.read(book.page(book.pages.get(at)));
    } catch (IOException | RuntimeException e) {
      // It is kept as it is, for who may know how to mend it.
      File f = book.page(book.pages.get(at));
      f.renameTo(new File(f + ".estragada"));
      k.toast(T.s("This page did not open. It was kept apart."));
      g = new Page();
    }
    if (!book.page(book.pages.get(at)).isFile()) {
      g.paper = book.paper;
      g.tint = book.tint;
    }
    leaf.open(g);
    pill();
    if (!book.days()) book.at = at;
    update();
  }

  /** False: there is no page there. At the end, a new one. */
  boolean turn(int by) {
    int to = at + by;
    if (book.days()) return false;
    if (to < 0) {
      k.toast(T.s("This is the first page"));
      return false;
    }
    if (to >= book.pages.size()) {
      if (leaf.page.empty()) {
        k.toast(T.s("This is already a new page"));
        return false;
      }
      save(null);
      book.pages.add(UUID.randomUUID().toString());
      keepBook();
    } else save(null);
    open(to);
    return true;
  }

  private void keepBook() {
    try {
      book.save();
    } catch (IOException e) {
      k.toast(T.s("Could not save the notebook. Check whether there is room on the tablet."));
    }
  }

  /** All the pages, small. */
  private void pages() {
    save(() -> {
      if (ended) return;
      Kit.Sheet s = k.sheet(book.name).wide(560);
      GridLayout g = new GridLayout(this);
      int columns = k.width() < 480 ? 3 : 4, w = (Math.min(560, k.width() - 28) - 40 - (columns - 1) * 10) / columns;
      g.setColumnCount(columns);
      for (int i = 0; i <= book.pages.size(); i++) {
        int n = i;
        LinearLayout c = k.col();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView v = new ImageView(this);
        v.setScaleType(ImageView.ScaleType.FIT_XY);
        int pad = k.dp(i == at ? 3 : 1);
        v.setPadding(pad, pad, pad, pad);
        v.setBackground(Ink.box(k.density, i == at ? Ink.SKY : 0xff38465a, 4, 0));
        if (i < book.pages.size()) {
          File f = book.look(book.pages.get(i));
          Bitmap b = f.isFile() ? BitmapFactory.decodeFile(f.getPath()) : null;
          if (b == null) v.setImageDrawable(new android.graphics.drawable.ColorDrawable(Paper.back(book.tint)));
          else v.setImageBitmap(b);
          k.act(v, () -> {
            s.close();
            open(n);
          });
          k.hold(v, () -> {
            s.close();
            one(n);
          });
          v.setContentDescription(T.s("Page {0}", i + 1));
        } else {
          v.setScaleType(ImageView.ScaleType.CENTER);
          v.setImageDrawable(k.glyph("plus", 26, Ink.SKY));
          v.setBackground(Ink.touch(k.density, Ink.RAISED, 6, 0xff38465a));
          v.setContentDescription(T.s("New page"));
          k.act(v, () -> {
            s.close();
            book.pages.add(UUID.randomUUID().toString());
            keepBook();
            open(book.pages.size() - 1);
          });
        }
        k.add(c, v, w, w * Page.H / Page.W);
        k.gap(c, 4);
        k.add(c, k.text(i < book.pages.size() ? "" + (i + 1) : T.s("New"), 12.5f, i == at ? Ink.SKY : Ink.DIM), -2, -2);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = k.dp(w);
        lp.setMargins(0, 0, i % columns == columns - 1 ? 0 : k.dp(10), k.dp(12));
        g.addView(c, lp);
      }
      s.body.addView(g);
      s.say(T.s("Hold a page to move it, repeat it or delete it."));
      s.show();
    });
  }

  /** What can be done with a page as a whole. */
  private void one(int n) {
    Kit.Sheet s = k.sheet(T.s("Page {0}", n + 1));
    if (n > 0) s.go(T.s("One place earlier"), "previous", Kit.SECOND, () -> shift(n, -1));
    if (n < book.pages.size() - 1) s.go(T.s("One place later"), "next", Kit.SECOND, () -> shift(n, 1));
    s.go(T.s("Repeat this page"), "copy", Kit.SECOND, () -> {
      String id = UUID.randomUUID().toString();
      try {
        copy(book.page(book.pages.get(n)), book.page(id));
        if (book.look(book.pages.get(n)).isFile()) copy(book.look(book.pages.get(n)), book.look(id));
      } catch (IOException e) {
        k.toast(T.s("Could not repeat the page."));
        return;
      }
      book.pages.add(n + 1, id);
      keepBook();
      open(n + 1);
    });
    if (book.pages.size() > 1) s.go(T.s("Delete the page"), "trash", Kit.DANGER, () -> k.confirm(T.s("Delete page {0}?", n + 1), T.s("This cannot be undone."), T.s("Delete"), Kit.DANGER, () -> {
      String id = book.pages.remove(n);
      book.page(id).delete();
      book.look(id).delete();
      keepBook();
      leaf.page.saved = leaf.page.version;
      open(Math.max(0, Math.min(at > n ? at - 1 : at, book.pages.size() - 1)));
    }));
    s.show();
  }

  private void shift(int n, int by) {
    Collections.swap(book.pages, n, n + by);
    if (at == n) at = n + by;
    else if (at == n + by) at = n;
    keepBook();
    update();
    pages();
  }

  static void copy(File from, File to) throws IOException {
    try (FileInputStream in = new FileInputStream(from);
        FileOutputStream o = new FileOutputStream(to)) {
      byte[] b = new byte[32768];
      for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
    }
  }

  // ---- More -----------------------------------------------------------------------------------------------------------

  private void more(View from) {
    shut();
    leaf.stop();
    Panel w = new Panel(this, null, from, 340);
    w.line("page", T.s("Paper"), Paper.NAMES[leaf.page.paper] + ", " + Paper.TINTS[leaf.page.tint & 3].toLowerCase(T.locale), this::paper);
    w.line("text", T.s("Turn into text"), T.s("Your handwriting becomes typed text. The whole page, or only what is in the lasso."), this::clean);
    w.line("share", T.s("Export as PDF"), book.days() ? T.s("This page.") : T.s("The whole notebook, or only this page."), this::print);
    w.line("image", T.s("Export as an image"), T.s("This page, as PNG."), () -> Send.picture(this, k, io, book.name, leaf.page));
    w.with(w.body, null, T.s("Only the pen writes"), T.s("For pens the tablet recognizes. The finger only moves the page."), k.flip(T.s("Only the pen writes"), leaf.penOnly, yes -> {
      leaf.penOnly = yes;
      p.edit().putBoolean("soCaneta", yes).apply();
    }));
    w.with(w.body, null, T.s("Ignore the palm"), null, k.flip(T.s("Ignore the palm"), leaf.touch.guard, yes -> {
      leaf.touch.guard = yes;
      p.edit().putBoolean("guard", yes).apply();
    }));
    w.line("zoomin", T.s("Gestures"), T.s("Two fingers move and zoom; sideways, they turn the page. A tap with two undoes, with three redoes. Tap here to practice."), () -> {
      w.close();
      startActivity(new Intent(this, Practice.class));
    });
    w.show();
  }

  private void paper() {
    papers(k, T.s("Page paper"), leaf.page.paper, leaf.page.tint, (kind, tint) -> {
      leaf.paper(kind, tint);
      if (book.days()) return;
      book.paper = kind;
      book.tint = tint;
      keepBook();
    });
  }

  interface Chosen {
    void it(int paper, int tint);
  }

  /** The papers side by side. */
  static void papers(Kit k, String title, int paper, int tint, Chosen then) {
    Kit.Sheet s = k.sheet(title).wide(540);
    int[] now = {paper, tint & 3};
    LinearLayout in = k.put(s.body, k.col());
    Runnable[] fill = new Runnable[1];
    fill[0] = () -> {
      in.removeAllViews();
      HorizontalScrollView h = new HorizontalScrollView(k.a);
      h.setHorizontalScrollBarEnabled(false);
      h.addView(k.tabs(Paper.TINTS, null, now[1], n -> {
        now[1] = n;
        fill[0].run();
      }));
      k.put(in, h);
      k.gap(in, 12);
      LinearLayout r = null;
      int columns = 5, w = (Math.min(540, k.width() - 28) - 40 - (columns - 1) * 9) / columns;
      for (int i = 0; i < Paper.NAMES.length; i++) {
        int n = i;
        if (i % columns == 0) {
          if (r != null) k.gap(in, 12);
          k.put(in, r = k.row());
        } else k.gap(r, 9);
        LinearLayout c = k.col();
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView v = new ImageView(k.a);
        Bitmap b = Bitmap.createBitmap(k.dp(w), k.dp(w * Page.H / Page.W), Bitmap.Config.ARGB_8888);
        Canvas o = new Canvas(b);
        o.scale(b.getWidth() / (float) Page.W, b.getWidth() / (float) Page.W);
        Paper.draw(o, i, now[1], Ink.medium(k.a));
        v.setImageBitmap(b);
        int pad = k.dp(i == now[0] ? 3 : 1);
        v.setPadding(pad, pad, pad, pad);
        v.setBackground(Ink.box(k.density, i == now[0] ? Ink.SKY : 0xff38465a, 5, 0));
        k.add(c, v, w, w * Page.H / Page.W);
        k.gap(c, 5);
        TextView t = k.most(k.text(Paper.NAMES[i], 11.5f, i == now[0] ? Ink.SKY : Ink.MUTED), 2);
        t.setGravity(Gravity.CENTER);
        k.add(c, t, -2, -2);
        c.setContentDescription(Paper.NAMES[i]);
        k.act(c, () -> {
          now[0] = n;
          fill[0].run();
        });
        k.add(r, c, w, -2);
      }
    };
    fill[0].run();
    s.go(T.s("Use this paper"), "check", Kit.MAIN, () -> then.it(now[0], now[1]));
    s.show();
  }

  private void print() {
    save(() -> {
      if (ended) return;
      if (book.days() || book.pages.size() == 1) {
        Send.pdf(this, k, io, book, Collections.singletonList(book.pages.get(at)));
        return;
      }
      Kit.Sheet s = k.sheet(T.s("Export as PDF"));
      s.go(T.s("The whole notebook ({0} pages)", book.pages.size()), "page", Kit.MAIN, () -> Send.pdf(this, k, io, book, new ArrayList<>(book.pages)));
      s.go(T.s("Only this page"), "file", Kit.SECOND, () -> Send.pdf(this, k, io, book, Collections.singletonList(book.pages.get(at))));
      s.show();
    });
  }

  /** The day of this page. Below zero: it is of a notebook. */
  private int day() {
    return book.days() ? Integer.parseInt(book.pages.get(at).substring(1)) : -1;
  }

  /** From the pen to typed words: what is in the lasso, or the whole page. Only when he asks, and only that goes to the AI. */
  private void clean() {
    shut();
    List<Page.Mark> marks = leaf.writing();
    if (marks.isEmpty()) {
      k.toast(leaf.holding() ? T.s("There is no handwriting inside the lasso") : T.s("There is no handwriting on this page"));
      return;
    }
    if (!Oracle.on(this)) {
      Pen.offer(k, () -> type(120, 200));
      return;
    }
    int day = day();
    boolean hours = day >= 0 && !leaf.holding() && leaf.page.paper == Paper.DAY;
    Bitmap b;
    if (hours) {
      // On the page of a day, what is on the line of an hour is of that hour.
      Page g = new Page();
      g.marks.addAll(marks);
      g.paper = Paper.DAY;
      g.tint = 1;
      b = Notebook.picture(this, g, 900, true);
    } else b = Scribe.picture(marks);
    Kit.Sheet s = k.sheet(T.s("Reading your handwriting…"));
    s.say(leaf.holding() ? T.s("Only what is in the lasso goes to the AI. It takes a few seconds.") : T.s("Only this page goes to the AI. It takes a few seconds."));
    boolean[] stop = {false};
    s.onClose = () -> stop[0] = true;
    s.show();
    io.execute(
        () -> {
          Scribe.Read got = null;
          String why = null;
          try {
            got = Scribe.read(this, b, day, hours);
            if (got.text.isEmpty()) why = T.s("I found no letters here.");
          } catch (Throwable e) {
            why = Oracle.trouble(e);
          }
          Scribe.Read r = got;
          String bad = why;
          handler.post(
              () -> {
                if (ended || stop[0]) return;
                s.close();
                if (bad != null) k.toast(bad);
                else cleaned(r, marks);
              });
        });
  }

  private void cleaned(Scribe.Read r, List<Page.Mark> marks) {
    Kit.Sheet s = k.sheet(T.s("It became text")).wide(560);
    EditText e = k.field("", r.text, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 20000);
    e.setSingleLine(false);
    e.setMaxLines(k.land() ? 5 : 11);
    e.setGravity(Gravity.TOP);
    k.put(s.body, e);
    s.say(T.s("Check and correct it here, if needed."));
    s.go(T.s("Replace the handwriting with the text"), "text", Kit.MAIN, () -> {
      leaf.swap(marks, e.getText().toString().trim());
      k.toast(T.s("To go back to your handwriting, tap undo"));
    });
    Store st = Store.of(this);
    if (!r.items.isEmpty()) s.go(r.items.size() == 1 ? T.s("Add to the planner: {0}", r.items.get(0).title) : T.s("Add to the planner ({0})", r.items.size()), "agenda", Kit.SECOND, () -> Pen.several(k, p, st, r.items, kept -> k.toast(kept.size() == 1 ? T.s("Added to the planner") : T.s("{0} added to the planner", kept.size()))));
    k.gap(s.body, 10);
    LinearLayout two = k.row();
    k.add(two, k.button(T.s("Turn into a list"), "list", Kit.SECOND, () -> {
      s.close();
      Store.List_ l = new Store.List_();
      l.name = book.days() ? T.s("From the planner") : book.name;
      for (String x : Pen.lines(e.getText().toString())) {
        Store.Row q = new Store.Row();
        q.text = x;
        l.rows.add(q);
      }
      if (l.rows.isEmpty()) return;
      st.lists.add(0, l);
      st.changed();
      k.toast(T.s("List made in Write, on the Lists tab"));
    }), 0, 48, 1);
    k.gap(two, 10);
    k.add(two, k.button(T.s("Copy"), "copy", Kit.SECOND, () -> {
      s.close();
      ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("texto", e.getText().toString()));
      k.toast(T.s("Copied"));
    }), 0, 48, 1);
    k.put(s.body, two);
    if (!book.days()) s.go(T.s("Put on a new page"), "page", Kit.SECOND, () -> {
      save(null);
      book.pages.add(at + 1, UUID.randomUUID().toString());
      keepBook();
      open(at + 1);
      leaf.write(null, e.getText().toString().trim(), 120, 150, Paper.ink(leaf.page.tint), 32);
    });
    s.show();
  }

  // ---- Keeping -----------------------------------------------------------------------------------------------------------

  private final Runnable later = () -> save(null);

  /** What changed goes to its file; then runs what comes next. */
  void save(Runnable then) {
    handler.removeCallbacks(later);
    Page g = leaf.page;
    if (g.version == g.saved) {
      if (then != null) then.run();
      return;
    }
    byte[] b;
    try {
      b = g.bytes();
    } catch (IOException e) {
      if (then != null) then.run();
      return;
    }
    int ver = g.version;
    String id = book.pages.get(at);
    List<Page.Mark> marks = new ArrayList<>(g.marks);
    List<Page.Words> words = new ArrayList<>(g.words);
    int paper = g.paper, tint = g.tint;
    if (!book.days()) keepBook();
    Again.writing.incrementAndGet();
    io.execute(
        () -> {
          boolean ok;
          try {
            if (marks.isEmpty() && words.isEmpty() && book.days()) {
              book.page(id).delete();
              book.look(id).delete();
            } else {
              Page.write(book.page(id), b);
              Notebook.look(this, book.look(id), marks, words, paper, tint);
            }
            ok = true;
          } catch (IOException | OutOfMemoryError e) {
            ok = book.page(id).isFile() && book.page(id).length() == b.length;
          } finally {
            Again.writing.decrementAndGet();
          }
          boolean done = ok;
          handler.post(
              () -> {
                if (done) g.saved = Math.max(g.saved, ver);
                else if (!ended) k.toast(T.s("The page was not saved. Check whether there is room on the tablet."));
                if (then != null) then.run();
              });
        });
  }

  private void leave() {
    leaf.stop();
    leaf.let();
    save(null);
    finish();
  }

  public void onUserInteraction() {
    super.onUserInteraction();
    awake.touched();
  }

  protected void onPause() {
    awake.leave();
    Health.at(this, null);
    if (leaf != null) {
      leaf.stop();
      keepTools();
      save(null);
    }
    super.onPause();
  }

  protected void onResume() {
    super.onResume();
    awake.come();
    Health.at(this, "caderno");
    if (leaf != null) {
      leaf.touch.usual = p.getFloat("touch", 0);
      leaf.touch.known = p.getInt("touches", 0);
    }
    Kit.whole(this);
    Light.warm(this);
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (what == Out.ASKED && result == RESULT_OK && i != null && i.getData() != null) Out.finish(this, k, io, i.getData());
  }

  protected void onSaveInstanceState(Bundle b) {
    b.putInt("em", at);
    super.onSaveInstanceState(b);
  }

  protected void onDestroy() {
    ended = true;
    k.closeAll();
    if (leaf != null) leaf.close();
    io.shutdown();
    super.onDestroy();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    build();
  }

  public void onBackPressed() {
    if (shut()) return;
    if (leaf.holding()) leaf.let();
    else leave();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (book != null && !book.days() && (key == KeyEvent.KEYCODE_VOLUME_DOWN || key == KeyEvent.KEYCODE_VOLUME_UP)) {
      if (e.getRepeatCount() == 0) turn(key == KeyEvent.KEYCODE_VOLUME_DOWN ? 1 : -1);
      return true;
    }
    return super.onKeyDown(key, e);
  }
}
