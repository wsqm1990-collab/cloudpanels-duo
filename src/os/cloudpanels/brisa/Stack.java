package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The layers: which one is in use, how each one mixes, and in what order they lie. */
final class Stack {
  private final Atelier a;
  private final Kit k;
  private final Work d;
  private Panel w;
  private Rows list;
  private TextView count;
  private Set<Work.Layer> picked;
  private final List<View> rows = new ArrayList<>();

  Stack(Atelier a) {
    this.a = a;
    k = a.k;
    d = a.d;
  }

  /** The one that is being dragged goes over the others. */
  private static final class Rows extends LinearLayout {
    View front;

    Rows(Atelier a) {
      super(a);
      setOrientation(VERTICAL);
      setChildrenDrawingOrderEnabled(true);
    }

    protected int getChildDrawingOrder(int n, int i) {
      int at = front == null ? -1 : indexOfChild(front);
      return at < 0 ? i : i == n - 1 ? at : i >= at ? i + 1 : i;
    }
  }

  void show(View from) {
    a.slate.stop(true);
    w = new Panel(a, "Camadas", from, 352);
    count = k.text("", 12.5f, Ink.DIM);
    k.add(w.head, count, -2, -2);
    k.gap(w.head, 6);
    k.add(w.head, k.icon("check", "Selecionar várias", 19, Ink.MUTED, 0, () -> {
      picked = picked == null ? new HashSet<Work.Layer>() : null;
      fill();
    }), 40, 42);
    k.add(w.head, k.icon("plus", "Nova camada", 21, Ink.WARM, 0, () -> {
      if (full()) return;
      try {
        d.begin();
        d.add(d.fresh());
        d.end();
      } catch (OutOfMemoryError e) {
        d.end();
        k.toast("Pouca memória para mais uma camada.");
      }
      again();
    }), 42, 42);
    k.pad(w.body, 8, 0, 8, 10);
    k.put(w.body, list = new Rows(a));
    fill();
    w.show();
  }

  private boolean full() {
    if (!d.full()) return false;
    k.toast("Nesta folha cabem " + d.most() + " camadas. Junte algumas, ou use uma folha menor.");
    return true;
  }

  /** After any change to the layers. */
  private void again() {
    a.slate.all();
    a.update();
    a.did();
    if (w.on()) fill();
  }

  private void fill() {
    int at = w.scroll.getScrollY();
    list.removeAllViews();
    rows.clear();
    count.setText(d.used() + " de " + d.most());
    if (picked != null) bar();
    int group = 0;
    for (int i = d.layers.size() - 1; i >= 0; i--) {
      Work.Layer l = d.layers.get(i);
      if (l.group != group) {
        group = l.group;
        if (group != 0) header(group);
      }
      if (l.group != 0 && d.shut.contains(l.group)) continue;
      row(l);
      if (l.mask != 0) mask(l);
    }
    paper();
    w.fit();
    w.scroll.post(() -> w.scroll.scrollTo(0, at));
  }

  private void bar() {
    LinearLayout r = k.row();
    String[] names = {"Agrupar", "Fundir", "Apagar"};
    Runnable[] does = {
      () -> {
        List<Work.Layer> l = chosen();
        if (l.size() < 2) k.toast("Escolha pelo menos duas camadas.");
        else {
          d.group(l);
          picked = null;
          again();
        }
      },
      () -> {
        List<Work.Layer> l = chosen();
        if (l.size() < 2) {
          k.toast("Escolha pelo menos duas camadas.");
          return;
        }
        int from = d.layers.indexOf(l.get(0)), to = d.layers.indexOf(l.get(l.size() - 1));
        if (to - from + 1 != l.size()) {
          k.toast("Para fundir, as camadas precisam estar juntas na lista.");
          return;
        }
        melt(from, to);
        picked = null;
        again();
      },
      () -> {
        List<Work.Layer> l = chosen();
        if (l.isEmpty()) return;
        if (l.size() >= d.layers.size()) {
          k.toast("Uma camada tem de ficar.");
          return;
        }
        d.begin();
        for (Work.Layer x : l) d.remove(x);
        d.end();
        picked = null;
        again();
      }
    };
    for (int i = 0; i < 3; i++) {
      if (i > 0) k.gap(r, 7);
      TextView t = k.button(names[i], Kit.SECOND, does[i]);
      t.setTextSize(13);
      k.pad(t, 6, 6);
      k.add(r, t, 0, 42, 1);
    }
    k.put(list, r);
    k.gap(list, 9);
  }

  private List<Work.Layer> chosen() {
    List<Work.Layer> l = new ArrayList<>();
    for (Work.Layer x : d.layers) if (picked != null && picked.contains(x)) l.add(x);
    return l;
  }

  private void melt(int from, int to) {
    try {
      d.merge(from, to);
    } catch (OutOfMemoryError e) {
      d.end();
      k.toast("Pouca memória para fundir. Salve e tente com menos camadas.");
    }
  }

  // ---- Rows --------------------------------------------------------------------------------------------

  private void header(int g) {
    LinearLayout r = k.pad(k.row(), 10, 4, 6, 4);
    r.setBackground(Ink.touch(k.density, 0xff1b2736, 10, 0));
    r.setTag(g);
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph(d.shut.contains(g) ? "next" : "down", 17, Ink.MUTED));
    k.add(r, v, 18, 18);
    k.gap(r, 10);
    k.add(r, k.one(k.strong(d.groups.get(g), 14, Ink.TEXT)), 0, -2, 1);
    k.add(r, eye(!d.dark.contains(g), d.groups.get(g), () -> {
      d.order();
      if (!d.dark.remove(g)) d.dark.add(g);
      again();
    }), 40, 40);
    r.setContentDescription("Grupo " + d.groups.get(g));
    k.act(r, () -> {
      if (!d.shut.remove(g)) d.shut.add(g);
      fill();
    });
    k.hold(r, () -> {
      Kit.Sheet s = k.sheet(d.groups.get(g));
      s.go("Mudar o nome", "edit", Kit.SECOND, () -> k.ask("Nome do grupo", "Nome", d.groups.get(g), "Salvar", n -> {
        if (n.trim().isEmpty()) return;
        d.order();
        d.groups.put(g, n.trim());
        again();
      }));
      s.go("Fundir o grupo numa camada", "merge", Kit.SECOND, () -> {
        int from = -1, to = -1;
        for (int i = 0; i < d.layers.size(); i++) if (d.layers.get(i).group == g) {
          if (from < 0) from = i;
          to = i;
        }
        melt(from, to);
        again();
      });
      s.go("Desfazer o grupo", "group", Kit.SECOND, () -> {
        d.ungroup(g);
        again();
      });
      s.show();
    });
    k.put(list, r);
    k.gap(list, 5);
    rows.add(r);
  }

  private ImageView eye(boolean on, String name, Runnable r) {
    ImageView v = new ImageView(a);
    v.setScaleType(ImageView.ScaleType.CENTER);
    v.setImageDrawable(k.glyph(on ? "eye" : "noeye", 20, on ? Ink.TEXT : Ink.DIM));
    v.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    v.setContentDescription((on ? "Esconder " : "Mostrar ") + name);
    k.act(v, r);
    return v;
  }

  private View thumb(int id, Work.Layer l, boolean mask) {
    int side = k.dp(52);
    float s = Math.min(side / (float) d.w, side / (float) d.h);
    Bitmap b = mask ? null : l.thumb;
    if (b == null || l.seen != l.version) {
      b = Bitmap.createBitmap(Math.max(1, Math.round(d.w * s)), Math.max(1, Math.round(d.h * s)), Bitmap.Config.ARGB_8888);
      Engine.shrink(d.doc, id, b);
      if (!mask) {
        l.thumb = b;
        l.seen = l.version;
      }
    }
    Bitmap pic = b;
    return new View(a) {
      private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);

      protected void onDraw(Canvas c) {
        float x = (getWidth() - pic.getWidth()) / 2f, y = (getHeight() - pic.getHeight()) / 2f, q = k.dp(6);
        c.save();
        c.clipRect(x, y, x + pic.getWidth(), y + pic.getHeight());
        c.drawColor(mask ? Color.WHITE : 0xffe9edf2);
        p.setColor(0xffc9d1db);
        if (!mask) for (int j = 0; j * q < pic.getHeight(); j++) for (int i = j & 1; i * q < pic.getWidth(); i += 2) c.drawRect(x + i * q, y + j * q, x + (i + 1) * q, y + (j + 1) * q, p);
        c.restore();
        c.drawBitmap(pic, x, y, p);
      }
    };
  }

  private void row(Work.Layer l) {
    boolean now = d.now() == l && !d.masking && picked == null, in = picked != null && picked.contains(l);
    LinearLayout r = k.pad(k.row(), l.group != 0 ? 20 : 8, 5, 5, 5);
    r.setBackground(Ink.touch(k.density, now ? 0xff33291f : in ? 0xff22312c : 0xff111a26, 11, now ? 0x99ffa06a : in ? 0x99c5ef62 : 0xff223044));
    r.setTag(l);
    if (l.clip) {
      ImageView v = new ImageView(a);
      v.setImageDrawable(k.glyph("clip", 16, Ink.MUTED));
      k.add(r, v, 18, 18);
      k.gap(r, 5);
    }
    k.add(r, thumb(l.id, l, false), 54, 54);
    k.gap(r, 11);
    LinearLayout t = k.col();
    k.put(t, k.one(now ? k.strong(l.name, 14, Ink.TEXT) : k.text(l.name, 14, l.on ? Ink.TEXT : Ink.DIM)));
    StringBuilder s = new StringBuilder();
    if (l.opacity < 255) s.append(Math.round(l.opacity / 2.55f)).append("%");
    if (l.lock) s.append(s.length() > 0 ? "  ·  " : "").append("transparência presa");
    if (l.closed) s.append(s.length() > 0 ? "  ·  " : "").append("bloqueada");
    if (l == d.reference) s.append(s.length() > 0 ? "  ·  " : "").append("referência");
    if (s.length() > 0) {
      k.gap(t, 3);
      k.put(t, k.one(k.text(s, 11.5f, Ink.DIM)));
    }
    k.add(r, t, 0, -2, 1);
    if (picked == null) {
      TextView m = k.strong(Work.SIGNS[l.mode], 14, l.mode == 0 && l.opacity == 255 ? Ink.MUTED : Ink.WARM);
      m.setGravity(Gravity.CENTER);
      m.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
      m.setContentDescription("Mesclagem e opacidade de " + l.name);
      k.act(m, () -> blend(l));
      k.add(r, m, 38, 44);
      k.add(r, eye(l.on, l.name, () -> {
        d.order();
        l.on = !l.on;
        again();
      }), 40, 44);
    }
    r.setContentDescription(l.name);
    k.act(r, () -> {
      if (picked != null) {
        if (!picked.remove(l)) picked.add(l);
        fill();
      } else if (d.now() == l && !d.masking) options(l);
      else {
        d.at = d.layers.indexOf(l);
        d.masking = false;
        if (d.frames.on) a.slate.all(); // Another picture of the animation.
        a.update();
        fill();
      }
    });
    if (picked == null) drag(r, l);
    k.put(list, r);
    k.gap(list, 5);
    rows.add(r);
  }

  private void mask(Work.Layer l) {
    boolean now = d.now() == l && d.masking;
    LinearLayout r = k.pad(k.row(), l.group != 0 ? 44 : 32, 4, 5, 4);
    r.setBackground(Ink.touch(k.density, now ? 0xff33291f : 0xff0f1722, 11, now ? 0x99ffa06a : 0xff1d2938));
    k.add(r, thumb(l.mask, l, true), 40, 40);
    k.gap(r, 11);
    k.add(r, k.one(k.text("Máscara", 13.5f, now ? Ink.TEXT : Ink.MUTED)), 0, -2, 1);
    k.add(r, k.icon("trash", "Tirar a máscara de " + l.name, 17, Ink.DIM, 0, () -> {
      d.unmask(l);
      again();
    }), 40, 40);
    r.setContentDescription("Máscara de " + l.name);
    k.act(r, () -> {
      d.at = d.layers.indexOf(l);
      d.masking = true;
      a.update();
      fill();
      k.toast("Preto esconde, branco mostra");
    });
    k.put(list, r);
    k.gap(list, 5);
  }

  private void paper() {
    LinearLayout r = k.pad(k.row(), 8, 5, 5, 5);
    r.setBackground(Ink.touch(k.density, 0xff111a26, 11, 0xff223044));
    View v = new View(a);
    v.setBackground(Ink.box(k.density, d.color | 0xff000000, 7, 0x55ffffff));
    v.setAlpha(d.paper ? 1 : .35f);
    k.gap(r, 7);
    k.add(r, v, 40, 40);
    k.gap(r, 18);
    k.add(r, k.text("Cor do fundo", 14, d.paper ? Ink.TEXT : Ink.DIM), 0, -2, 1);
    k.add(r, eye(d.paper, "o fundo", () -> {
      d.order();
      d.paper = !d.paper;
      again();
    }), 40, 44);
    r.setContentDescription("Cor do fundo");
    k.act(r, () -> {
      Kit.Sheet s = k.sheet("Cor do fundo");
      s.go("Usar a cor que está na mão", "brush", Kit.MAIN, () -> back(a.color));
      s.go("Branco", null, Kit.SECOND, () -> back(Color.WHITE));
      s.go("Papel", null, Kit.SECOND, () -> back(0xfff7f1e3));
      s.go("Preto", null, Kit.SECOND, () -> back(0xff101418));
      s.show();
    });
    k.put(list, r);
  }

  private void back(int c) {
    d.order();
    d.color = c;
    d.paper = true;
    again();
  }

  // ---- What each one can do -------------------------------------------------------------------------------

  private void options(Work.Layer l) {
    Kit.Sheet s = k.sheet(l.name);
    int i = d.layers.indexOf(l);
    LinearLayout[] row = new LinearLayout[1];
    int[] n = {0};
    does(s, row, n, "edit", "Mudar o nome", () -> k.ask("Nome da camada", "Nome", l.name, "Salvar", v -> {
      if (v.trim().isEmpty()) return;
      d.order();
      l.name = v.trim().length() > 50 ? v.trim().substring(0, 50) : v.trim();
      again();
    }));
    does(s, row, n, "copy", "Duplicar", () -> {
      if (full()) return;
      try {
        d.begin();
        d.copy(l);
        d.end();
      } catch (OutOfMemoryError e) {
        d.end();
        k.toast("Pouca memória para mais uma camada.");
      }
      again();
    });
    does(s, row, n, "bucket", "Preencher", () -> act(l, b -> Engine.fillAll(d.doc, l.id, a.color, l.lock, b)));
    does(s, row, n, "eraser", "Limpar", () -> act(l, b -> Engine.eraseAll(d.doc, l.id, b)));
    does(s, row, n, "lasso", "Selecionar o desenho", () -> {
      w.close();
      Engine.selLayer(d.doc, l.id, 0);
      new Choose(a).start();
    });
    does(s, row, n, "invert", "Inverter as cores", () -> act(l, b -> {
      Engine.adjBegin(d.doc, l.id);
      Engine.adjApply(d.doc, Engine.INVERT, null, null, b);
      Engine.adjEnd(d.doc, true, b);
    }));
    if (i > 0) does(s, row, n, "merge", "Fundir com a de baixo", () -> {
      melt(i - 1, i);
      again();
    });
    if (i > 0) does(s, row, n, "group", "Agrupar com a de baixo", () -> {
      d.group(Arrays.asList(d.layers.get(i - 1), l));
      again();
    });
    if (l.mask == 0) does(s, row, n, "mask", "Máscara", () -> {
      if (full()) return;
      try {
        d.begin();
        d.mask(l);
        d.end();
      } catch (OutOfMemoryError e) {
        d.end();
        k.toast("Pouca memória para a máscara.");
      }
      again();
      k.toast("Pinte de preto o que quer esconder");
    });
    if (l.group != 0) does(s, row, n, "group", "Tirar do grupo", () -> {
      d.move(l, i, 0);
      again();
    });
    if (d.layers.size() > 1) does(s, row, n, "trash", "Apagar", () -> {
      d.remove(l);
      again();
    });
    k.gap(s.body, 8);
    flip(s, "Prender a transparência", "O pincel só pinta onde já há tinta.", l.lock, v -> l.lock = v);
    if (i > 0) flip(s, "Recortar pela de baixo", "Só aparece onde a camada de baixo tem tinta.", l.clip, v -> l.clip = v);
    flip(s, "Camada de referência", "O balde e a seleção automática olham os contornos dela.", d.reference == l, v -> d.reference = v ? l : null);
    flip(s, "Bloquear", "Ninguém mexe nela sem querer.", l.closed, v -> l.closed = v);
    s.show();
  }

  private void does(Kit.Sheet s, LinearLayout[] row, int[] n, String icon, String name, Runnable r) {
    if (n[0]++ % 2 == 0) {
      if (n[0] > 1) k.gap(s.body, 8);
      k.put(s.body, row[0] = k.row());
    } else k.gap(row[0], 8);
    TextView t = k.button(name, icon, Kit.SECOND, () -> {
      s.close();
      r.run();
    });
    t.setTextSize(13.5f);
    k.pad(t, 11, 8);
    k.add(row[0], t, 0, 48, 1);
  }

  private void flip(Kit.Sheet s, String name, String about, boolean on, Kit.Turned t) {
    k.setting(s.body, null, name, about, k.flip(name, on, v -> {
      d.order();
      t.to(v);
      again();
    }));
  }

  private interface Does {
    void it(int[] box);
  }

  private void act(Work.Layer l, Does x) {
    if (l.closed) {
      k.toast("A camada está bloqueada.");
      return;
    }
    int[] b = new int[4];
    x.it(b);
    d.patched(l, false);
    again();
  }

  /** How it mixes with what is below. */
  private void blend(Work.Layer l) {
    Panel q = new Panel(a, l.name, null, 330);
    boolean[] kept = {false};
    Runnable keep = () -> {
      if (!kept[0]) d.order();
      kept[0] = true;
    };
    q.dial(q.body, "Opacidade", 0, 100, Math.round(l.opacity / 2.55f), "%", (v, up) -> {
      keep.run();
      l.opacity = Math.round(v * 2.55f);
      live(up);
    });
    k.gap(q.body, 4);
    LinearLayout all = k.col();
    TextView[] t = new TextView[Work.MODES.length];
    for (int m : Work.ORDER) {
      if (m == 1 || m == 6 || m == 11 || m == 18 || m == 22) k.rule(all);
      boolean on = m == l.mode;
      t[m] = k.text(Work.MODES[m], 14.5f, on ? Ink.WARM : Ink.TEXT);
      k.pad(t[m], 12, 10);
      t[m].setBackground(Ink.touch(k.density, on ? 0x22ffa06a : 0x00101010, 9, 0));
      k.act(t[m], () -> {
        keep.run();
        int was = l.mode;
        l.mode = m;
        t[was].setTextColor(Ink.TEXT);
        t[was].setBackground(Ink.touch(k.density, 0x00101010, 9, 0));
        t[m].setTextColor(Ink.WARM);
        t[m].setBackground(Ink.touch(k.density, 0x22ffa06a, 9, 0));
        live(true);
      });
      k.put(all, t[m]);
    }
    k.put(q.body, all);
    q.onClose = () -> {
      a.slate.all();
      if (kept[0]) a.did();
    };
    q.show();
  }

  /** While a slider runs, half the size is enough. */
  private void live(boolean whole) {
    if (whole || a.slate.zoom > .6f) a.slate.all();
    else {
      d.show();
      Engine.quick(d.doc);
      a.slate.render();
    }
  }

  // ---- Changing the order ---------------------------------------------------------------------------------------

  private void drag(View r, Work.Layer l) {
    float[] y = new float[2];
    boolean[] on = {false};
    r.setOnLongClickListener(v -> {
      on[0] = true;
      v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
      v.getParent().requestDisallowInterceptTouchEvent(true);
      list.front = v;
      v.setAlpha(.86f);
      y[1] = y[0];
      return true;
    });
    r.setOnTouchListener((v, e) -> {
      y[0] = e.getRawY();
      if (!on[0]) return false;
      if (e.getActionMasked() == MotionEvent.ACTION_MOVE) v.setTranslationY(e.getRawY() - y[1]);
      else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
        on[0] = false;
        list.front = null;
        if (e.getActionMasked() == MotionEvent.ACTION_UP) drop(v, l);
        fill();
      }
      return true;
    });
  }

  private void drop(View v, Work.Layer l) {
    float y = v.getY() + v.getHeight() / 2f;
    View up = null, down = null;
    for (View r : rows) {
      if (r == v) continue;
      if (r.getTop() + r.getHeight() / 2f < y) up = r;
      else {
        down = r;
        break;
      }
    }
    Object above = up == null ? null : up.getTag(), below = down == null ? null : down.getTag();
    int group = above instanceof Integer ? (Integer) above : above instanceof Work.Layer && below instanceof Work.Layer && ((Work.Layer) above).group == ((Work.Layer) below).group ? ((Work.Layer) above).group : above instanceof Work.Layer && l.group == ((Work.Layer) above).group ? l.group : 0;
    if (group != 0 && !d.groups.containsKey(group)) group = 0;
    List<Work.Layer> rest = new ArrayList<>(d.layers);
    rest.remove(l);
    int to;
    if (below instanceof Work.Layer) to = rest.indexOf(below) + 1;
    else if (below instanceof Integer) {
      // Above a whole group.
      to = 0;
      for (int i = 0; i < rest.size(); i++) if (rest.get(i).group == (Integer) below) to = i + 1;
    } else to = above instanceof Work.Layer ? rest.indexOf(above) : 0;
    if (above instanceof Integer && d.shut.contains((Integer) above)) group = 0;
    if (to == d.layers.indexOf(l) && group == l.group) return;
    d.move(l, to, group);
    a.slate.all();
    a.did();
  }
}
