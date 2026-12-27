package os.cloudpanels.brisa;

import android.graphics.Color;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Six things of his choice around the middle of the screen. Holding one of them changes it for another. */
final class Fast {
  private static final String[][] ALL = {
    {"nova", "layers", "Nova camada"}, {"virar", "fliph", "Virar a folha"}, {"copiar", "copy", "Copiar"}, {"colar", "file", "Colar"}, {"limpar", "eraser", "Limpar camada"}, {"referencia", "image", "Referência"},
    {"duplicar", "copy", "Duplicar camada"}, {"juntar", "merge", "Juntar com a de baixo"}, {"encher", "bucket", "Preencher camada"}, {"alfa", "clip", "Prender a tinta"}, {"inverter", "invert", "Inverter as cores"},
    {"recortar", "crop", "Recortar"}, {"caber", "fitin", "Caber na tela"}, {"trocar", "reset", "Trocar as duas cores"}, {"selecao", "lasso", "Seleção"}, {"transformar", "arrowhead", "Transformar"},
    {"matiz", "sun", "Matiz e brilho"}, {"guias", "guide", "Guias"}, {"barras", "eye", "Esconder as barras"}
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
    all.setContentDescription("Fechar o menu rápido");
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
      int far = (w + gap) / 2, side = i % 3 == 1 ? 22 : 0;
      lp.leftMargin = k.dp((i < 3 ? -far - side : far + side) * 2);
      lp.topMargin = k.dp((i % 3 - 1) * (h + gap) * 2);
      if (k.width() < 460) lp.leftMargin = k.dp((i < 3 ? -far : far) * 2);
      all.addView(b, lp);
      b.setScaleX(.8f);
      b.setScaleY(.8f);
      b.setAlpha(0);
      b.animate().scaleX(1).scaleY(1).alpha(1).setDuration(130).setStartDelay(i * 12).start();
    }
    TextView t = k.text("Segure um deles para trocar por outro", 12.5f, 0xffa9b6c6);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    lp.topMargin = k.dp(2 * (h + gap) * 2 - 40);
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
    k.choose("O que fica aqui", names, now, i -> {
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
        a.flash("Nova camada");
        return;
      case "duplicar":
        room(() -> d.copy(l));
        a.flash("Camada duplicada");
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
        if (i < 1) k.toast("Não há camada embaixo desta.");
        else {
          try {
            d.merge(i - 1, i);
          } catch (OutOfMemoryError e) {
            d.end();
            k.toast("Pouca memória para fundir. Salve e tente com menos camadas.");
            return;
          }
          done();
          a.flash("Camadas juntas");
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
        a.flash(l.lock ? "O pincel só pinta onde já há tinta" : "O pincel pinta em toda a camada");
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
        new Tune(a).begin("Matiz, saturação e brilho", Engine.HSB);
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
      k.toast("Esta folha chegou ao limite de " + a.d.most() + " camadas. Junte algumas.");
      return;
    }
    a.d.begin();
    try {
      r.run();
    } catch (OutOfMemoryError e) {
      k.toast("Pouca memória para mais uma camada.");
    }
    a.d.end();
    done();
  }

  private void done() {
    a.slate.all();
    a.did();
  }
}
