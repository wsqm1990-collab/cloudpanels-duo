package os.cloudpanels.brisa;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Six things of his choice around the middle of the screen. Holding one of them changes it for another. */
final class Fast {
  private static final String[][] ALL = {
    {"nova", "layers", T.s("New layer")}, {"virar", "fliph", T.s("Flip the canvas")}, {"copiar", "copy", T.s("Copy")}, {"colar", "file", T.s("Paste")}, {"limpar", "eraser", T.s("Clear layer")}, {"referencia", "image", T.s("Reference")},
    {"duplicar", "copy", T.s("Duplicate layer")}, {"juntar", "merge", T.s("Merge with the one below")}, {"encher", "bucket", T.s("Fill layer")}, {"alfa", "clip", T.s("Alpha lock")}, {"inverter", "invert", T.s("Invert colors")},
    {"recortar", "crop", T.s("Cut")}, {"caber", "fitin", T.s("Fit to the screen")}, {"trocar", "reset", T.s("Swap the two colors")}, {"selecao", "lasso", T.s("Selection")}, {"transformar", "arrowhead", T.s("Transform")},
    {"matiz", "sun", T.s("Hue and brightness")}, {"guias", "guide", T.s("Guides")}, {"barras", "eye", T.s("Hide the bars")}
  };
  private static final String USUAL = "nova,copiar,limpar,virar,colar,referencia";
  private final Atelier a;
  private Kit k;
  private FrameLayout all;

  Fast(Atelier a) {
    this.a = a;
  }

  private String[] mine() {
    String[] s = a.p.getString("rapidoBrisa", USUAL).split(",");
    return s.length == 6 ? s : USUAL.split(",");
  }

  private static String[] of(String key) {
    for (String[] x : ALL) if (x[0].equals(key)) return x;
    return ALL[0];
  }

  void show() {
    k = a.k;
    a.quiet();
    shut();
    all = new FrameLayout(a);
    all.setBackgroundColor(0x8c0b1118);
    all.setContentDescription(T.s("Close the quick menu"));
    k.act(all, this::shut);
    String[] keys = mine();
    // Two columns of three: large enough for a finger, and nothing under the hand.
    int w = 172, h = 66, gap = 14;
    for (int i = 0; i < 6; i++) {
      int n = i;
      String[] x = of(keys[i]);
      LinearLayout b = k.pad(k.row(), 15, 8, 10, 8);
      b.setBackground(Ink.touch(k.density, 0xfa1a2634, 20, 0xff3a4b61));
      ImageView v = new ImageView(a);
      v.setImageDrawable(k.glyph(x[1], 24, Ink.WARM));
      k.add(b, v, 26, 26);
      k.gap(b, 12);
      k.add(b, k.most(k.strong(x[2], 14, Ink.TEXT), 2), 0, -2, 1);
      b.setContentDescription(x[2]);
      k.act(b, () -> {
        shut();
        run(x[0]);
      });
      k.hold(b, () -> change(n));
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(k.dp(w), k.dp(h), Gravity.CENTER);
      // The middle pair stands a little further out, like a ring around the hand.
      int far = (w + gap) / 2 + (i % 3 == 1 && k.width() > 460 ? 30 : 0);
      lp.leftMargin = k.dp(i < 3 ? -far : far);
      lp.topMargin = k.dp((i % 3 - 1) * (h + gap));
      all.addView(b, lp);
      b.setScaleX(.8f);
      b.setScaleY(.8f);
      b.setAlpha(0);
      b.animate().scaleX(1).scaleY(1).alpha(1).setDuration(130).setStartDelay(i * 12).start();
    }
    TextView t = k.text(T.s("Hold one of them to change it"), 12.5f, 0xffa9b6c6);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    lp.topMargin = k.dp(3 * (h + gap) / 2 + 26);
    all.addView(t, lp);
    a.over.addView(all, new FrameLayout.LayoutParams(-1, -1));
  }

  boolean shut() {
    if (all == null) return false;
    if (all.getParent() != null) ((ViewGroup) all.getParent()).removeView(all);
    all = null;
    return true;
  }

  private void change(int n) {
    List<String> names = new ArrayList<>();
    String[] keys = mine();
    int now = 0;
    for (int i = 0; i < ALL.length; i++) {
      names.add(ALL[i][2]);
      if (ALL[i][0].equals(keys[n])) now = i;
    }
    k.choose(T.s("What goes here"), names, now, i -> {
      keys[n] = ALL[i][0];
      StringBuilder s = new StringBuilder();
      for (String x : keys) s.append(s.length() > 0 ? "," : "").append(x);
      a.p.edit().putString("rapidoBrisa", s.toString()).apply();
      show();
    });
  }

  private void run(String key) {
    Work d = a.d;
    if (d == null) return;
    Work.Layer l = d.now();
    int i = d.layers.indexOf(l);
    switch (key) {
      case "nova":
        room(() -> d.add(d.fresh()));
        a.flash(T.s("New layer"));
        return;
      case "duplicar":
        room(() -> d.copy(l));
        a.flash(T.s("Layer duplicated"));
        return;
      case "copiar":
        a.take(false, false);
        return;
      case "recortar":
        a.take(true, false);
        return;
      case "colar":
        a.paste();
        return;
      case "limpar":
        a.wipe();
        return;
      case "virar":
        d.flip(true);
        done();
        return;
      case "referencia":
        a.mirror(a.mirror == null);
        return;
      case "juntar":
        if (i < 1) k.toast(T.s("There is no layer below this one."));
        else {
          try {
            d.merge(i - 1, i);
          } catch (OutOfMemoryError e) {
            d.end();
            k.toast(T.s("Not enough memory to merge. Save and try with fewer layers."));
            return;
          }
          done();
          a.flash(T.s("Layers merged"));
        }
        return;
      case "encher":
        change(l, b -> Engine.fillAll(d.doc, l.id, a.color, l.lock, b));
        return;
      case "inverter":
        change(l, b -> {
          Engine.adjBegin(d.doc, l.id);
          Engine.adjApply(d.doc, Engine.INVERT, null, null, b);
          Engine.adjEnd(d.doc, true, b);
        });
        return;
      case "alfa":
        d.order();
        l.lock = !l.lock;
        done();
        a.flash(l.lock ? T.s("The brush only paints where there is ink already") : T.s("The brush paints on the whole layer"));
        return;
      case "caber":
        a.slate.fit();
        a.slate.render();
        return;
      case "trocar": {
        int c = a.color;
        a.paint(a.second);
        a.second = c | 0xff000000;
        a.update();
        return;
      }
      case "selecao":
        a.choose();
        return;
      case "transformar":
        a.transform();
        return;
      case "matiz":
        new Tune(a).begin(T.s("Hue, saturation and brightness"), Engine.HSB);
        return;
      case "guias":
        new Rule(a).start();
        return;
      default:
        a.alone();
    }
  }

  private interface Does {
    void it(int[] box);
  }

  private void change(Work.Layer l, Does x) {
    if (a.forbidden() != null) {
      k.toast(a.forbidden());
      return;
    }
    int[] b = new int[4];
    x.it(b);
    if (a.d.patched(l, false)) a.slate.changed(b);
    a.did();
  }

  private void room(Runnable r) {
    if (a.d.full()) {
      k.toast(T.s("This canvas has reached its limit of {0} layers. Merge some.", a.d.most()));
      return;
    }
    a.d.begin();
    try {
      r.run();
    } catch (OutOfMemoryError e) {
      k.toast(T.s("Not enough memory for another layer."));
    }
    a.d.end();
    done();
  }

  private void done() {
    a.slate.all();
    a.did();
  }
}
