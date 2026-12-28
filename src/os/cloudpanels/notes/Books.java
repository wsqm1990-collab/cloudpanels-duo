package os.cloudpanels.notes;

import android.content.Intent;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The notebooks, with their covers. */
final class Books {
  private final Planner a;
  private final Kit k;

  Books(Planner a) {
    this.a = a;
    k = a.k;
  }

  void open(Notebook b) {
    a.startActivity(new Intent(a, Writer.class).putExtra("caderno", b.folder.getName()));
  }

  View view() {
    boolean narrow = k.width() < 460;
    LinearLayout v = k.col();
    LinearLayout mine = a.head(v, T.s("Notebooks"), null);
    k.add(mine, k.icon("find", T.s("Search"), 22, Ink.MUTED, 0, a::find), 46, 46);
    k.gap(mine, 6);
    k.add(mine, k.button(narrow ? "" : T.s("New~2"), "plus", Kit.MAIN, this::fresh), -2, 44).setContentDescription(T.s("New notebook"));
    ScrollView s = new ScrollView(a);
    s.setVerticalFadingEdgeEnabled(false);
    LinearLayout in = k.pad(k.col(), narrow ? 14 : 22, 12, narrow ? 14 : 22, 24);
    s.addView(in);
    k.add(v, s, -1, 0, 1);
    List<Notebook> all = Notebook.all(a);
    int room = k.width() - (k.land() ? 92 : 0) - (narrow ? 28 : 44), columns = Math.max(2, room / 176), w = (room - 18 * (columns - 1)) / columns;
    LinearLayout r = null;
    for (int i = 0; i <= all.size(); i++) {
      if (i % columns == 0) {
        if (r != null) k.gap(in, 20);
        k.put(in, r = k.row());
        r.setGravity(Gravity.TOP);
      } else k.gap(r, 18);
      k.add(r, i < all.size() ? book(all.get(i), w) : plus(w), w, -2);
    }
    if (all.isEmpty()) {
      k.gap(in, 24);
      k.put(in, k.text(T.s("A notebook has as many pages as you want, on the paper you want. Inside, a tap with two fingers undoes, and the volume button turns the page."), 14.5f, Ink.MUTED));
    }
    return v;
  }

  private View book(Notebook b, int w) {
    LinearLayout c = k.col();
    View v = new Cover(b.cover, b.name, b.folder);
    k.add(c, v, w, Math.round(w * 1.36f));
    k.gap(c, 9);
    k.put(c, k.most(k.strong(b.name, 14.5f, Ink.TEXT), 2));
    k.gap(c, 2);
    k.put(c, k.text(b.pages.size() + (b.pages.size() == 1 ? T.s(" page") : T.s(" pages")), 12.5f, Ink.DIM));
    c.setContentDescription(T.s("Notebook {0}", b.name));
    k.act(c, () -> open(b));
    k.hold(c, () -> options(b));
    return c;
  }

  private View plus(int w) {
    LinearLayout c = k.col();
    c.setGravity(Gravity.CENTER);
    c.setBackground(Ink.touch(k.density, 0xff101924, 12, 0xff2c3d50));
    c.setMinimumHeight(k.dp(Math.round(w * 1.36f)));
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph("plus", 30, Ink.SKY));
    k.add(c, v, 32, 32);
    k.gap(c, 9);
    k.add(c, k.text(T.s("New notebook~2"), 13.5f, Ink.MUTED), -2, -2);
    c.setContentDescription(T.s("New notebook~2"));
    k.act(c, this::fresh);
    return c;
  }

  /** A cover with its spine, a label and an elastic. */
  private final class Cover extends View {
    private final int color;
    private final String name;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Cover(int color, String name, File folder) {
      super(a);
      this.color = color;
      this.name = name;
    }

    protected void onDraw(Canvas c) {
      float u = k.density, w = getWidth(), h = getHeight();
      p.setStyle(Paint.Style.FILL);
      // The pages, a little to the side.
      p.setColor(0xffe9e1cc);
      r.set(6 * u, 5 * u, w - u, h - u);
      c.drawRoundRect(r, 7 * u, 7 * u, p);
      p.setColor(0xffcfc5aa);
      for (int i = 0; i < 3; i++) c.drawRect(w - (2 + i * 1.6f) * u, 10 * u, w - (1.4f + i * 1.6f) * u, h - 8 * u, p);
      p.setShader(new LinearGradient(0, 0, w, h, Ink.mix(color, 0xffffffff, .14f), Ink.mix(color, 0xff000000, .18f), Shader.TileMode.CLAMP));
      r.set(0, 0, w - 6 * u, h - 5 * u);
      c.drawRoundRect(r, 8 * u, 8 * u, p);
      p.setShader(null);
      p.setColor(0x33000000);
      c.drawRect(12 * u, 0, 14.5f * u, h - 5 * u, p);
      p.setColor(0x1fffffff);
      c.drawRect(14.5f * u, 0, 15.5f * u, h - 5 * u, p);
      // The label.
      float l = 26 * u, t = h * .2f, e = w - 26 * u, b = h * .44f;
      p.setColor(0xfff6f0e0);
      r.set(l, t, e, b);
      c.drawRoundRect(r, 5 * u, 5 * u, p);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(1.2f * u);
      p.setColor(Ink.alpha(color, .5f));
      r.inset(4 * u, 4 * u);
      c.drawRoundRect(r, 3 * u, 3 * u, p);
      p.setStyle(Paint.Style.FILL);
      p.setTypeface(k.semi);
      p.setTextAlign(Paint.Align.CENTER);
      float size = 14 * u, room = e - l - 16 * u;
      p.setTextSize(size);
      while (size > 8.5f * u && p.measureText(name) > room) p.setTextSize(size -= u / 2);
      String s = name;
      while (s.length() > 1 && p.measureText(s) > room) s = s.substring(0, s.length() - 1);
      p.setColor(0xff2b2b30);
      c.drawText(s, (l + e) / 2, (t + b) / 2 + size * .35f, p);
      // The elastic.
      p.setColor(0x4d000000);
      c.drawRect(w - 25 * u, 0, w - 20 * u, h - 5 * u, p);
      p.setColor(Ink.mix(color, 0xffffffff, .3f));
      c.drawRect(w - 24.5f * u, 0, w - 20.5f * u, h - 5 * u, p);
    }
  }

  private void fresh() {
    Kit.Sheet s = k.sheet(T.s("New notebook~2")).wide(500);
    EditText e = k.field(T.s("Name"), "", android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 50);
    e.setSingleLine();
    k.put(s.body, e);
    k.gap(s.body, 14);
    int[] v = {Notebook.COVERS[(int) (Math.random() * Notebook.COVERS.length)], a.p.getInt("papel", Paper.LINES), a.p.getInt("papelCor", 0)};
    LinearLayout in = k.put(s.body, k.col());
    Runnable[] fill = new Runnable[1];
    fill[0] = () -> {
      in.removeAllViews();
      LinearLayout r = k.row();
      k.add(r, new Cover(v[0], "", null), 92, 126);
      k.gap(r, 16);
      LinearLayout c = k.col();
      k.put(c, k.text(T.s("Cover"), 13, Ink.DIM));
      k.gap(c, 4);
      LinearLayout q = k.row();
      for (int x : Notebook.COVERS) {
        FrameLayout f = new FrameLayout(a);
        View d = new View(a);
        d.setBackground(Ink.box(k.density, x, 12, v[0] == x ? 0xffffffff : 0));
        f.addView(d, new FrameLayout.LayoutParams(k.dp(25), k.dp(25), Gravity.CENTER));
        f.setContentDescription(T.s("Cover color"));
        k.act(f, () -> {
          v[0] = x;
          fill[0].run();
        });
        k.add(q, f, 0, 40, 1);
      }
      k.put(c, q);
      k.gap(c, 8);
      k.put(c, k.select(T.s("Paper: {0}, {1}", Paper.NAMES[v[1]], Paper.TINTS[v[2]].toLowerCase(T.locale)), () -> Writer.papers(k, T.s("Notebook paper"), v[1], v[2], (kind, tint) -> {
        v[1] = kind;
        v[2] = tint;
        fill[0].run();
      })));
      k.add(r, c, 0, -2, 1);
      k.put(in, r);
    };
    fill[0].run();
    s.go(T.s("Create"), "check", Kit.MAIN, () -> {
      String n = e.getText().toString().trim();
      try {
        Notebook b = Notebook.fresh(a, n.isEmpty() ? next() : n, v[0], v[1], v[2]);
        a.p.edit().putInt("papel", v[1]).putInt("papelCor", v[2]).apply();
        open(b);
      } catch (IOException x) {
        k.toast(T.s("Could not create it. Check whether there is room on the tablet."));
      }
    });
    s.show();
  }

  private String next() {
    int n = 1;
    Set<String> names = new HashSet<>();
    for (Notebook b : Notebook.all(a)) names.add(b.name);
    while (names.contains(T.s("Notebook {0}", n))) n++;
    return T.s("Notebook {0}", n);
  }

  private void options(Notebook b) {
    Kit.Sheet s = k.sheet(b.name);
    LinearLayout r = k.row();
    for (int c : Notebook.COVERS) {
      FrameLayout f = new FrameLayout(a);
      View v = new View(a);
      v.setBackground(Ink.box(k.density, c, 14, b.cover == c ? 0xffffffff : 0));
      f.addView(v, new FrameLayout.LayoutParams(k.dp(27), k.dp(27), Gravity.CENTER));
      f.setContentDescription(T.s("Cover color"));
      k.act(f, () -> {
        b.cover = c;
        s.close();
        keep(b);
      });
      k.add(r, f, 0, 46, 1);
    }
    k.put(s.body, r);
    s.go(T.s("Open"), "pen", Kit.MAIN, () -> open(b));
    s.go(T.s("Rename"), "edit", Kit.SECOND, () -> k.ask(T.s("Notebook name"), T.s("Name"), b.name, T.s("Save"), n -> {
      b.name = n.length() > 50 ? n.substring(0, 50) : n;
      keep(b);
    }));
    s.go(T.s("Export as PDF"), "share", Kit.SECOND, () -> Send.pdf(a, k, a.io, b, new ArrayList<>(b.pages)));
    s.go(T.s("Delete the notebook"), "trash", Kit.DANGER, () -> k.confirm(T.s("Delete “{0}”?", b.name), T.s("Its {0} pages go with it, and this cannot be undone. To keep them, export as PDF first.", b.pages.size()), T.s("Delete"), Kit.DANGER, () -> {
      b.delete();
      a.show();
    }));
    s.show();
  }

  private void keep(Notebook b) {
    try {
      b.save();
    } catch (IOException e) {
      k.toast(T.s("Could not save. Check whether there is room on the tablet."));
    }
    a.show();
  }
}
