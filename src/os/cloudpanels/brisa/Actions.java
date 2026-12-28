package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** What is not drawing: bringing things in, the sheet itself, sending it out, its film, and the settings. */
final class Actions {
  private static final String[] PAGES = {"Adicionar", "Folha", "Enviar", "Filme", "Ajustes", "Ajuda"};
  private static int page;
  private final Atelier a;
  private final Kit k;
  private final Work d;
  private Panel w;
  private LinearLayout in;

  Actions(Atelier a) {
    this.a = a;
    k = a.k;
    d = a.d;
  }

  void show(View from) {
    a.quiet();
    w = new Panel(a, "Ações", from, 452);
    fill();
    w.show();
  }

  private void fill() {
    w.body.removeAllViews();
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    LinearLayout tabs = k.tabs(PAGES, null, page, n -> {
      page = n;
      fill();
    });
    h.addView(tabs);
    k.put(w.body, h);
    h.post(() -> {
      View v = ((ViewGroup) h.getChildAt(0)).getChildAt(Math.min(page, ((ViewGroup) h.getChildAt(0)).getChildCount() - 1));
      if (v != null) h.scrollTo(Math.max(0, v.getLeft() - k.dp(60)), 0);
    });
    k.gap(w.body, 8);
    in = k.put(w.body, k.col());
    if (page == 0) add();
    else if (page == 1) sheet();
    else if (page == 2) share();
    else if (page == 3) film();
    else if (page == 4) prefs();
    else help();
    w.fit();
  }

  private void add() {
    w.line(in, "image", "Imagem do tablet", "Uma foto, um quadro salvo, uma referência.", () -> {
      w.close();
      a.ask("image/*", Atelier.PHOTO);
    });
    w.line(in, "text", "Texto", "Título, assinatura, efeito de som.", () -> {
      w.close();
      new Letter(a).fresh(false);
    });
    w.line(in, "balloon", "Balão de quadrinhos", "Fala, pensamento, grito, narração.", () -> {
      w.close();
      new Letter(a).fresh(true);
    });
    w.line(in, "panels", "Quadros de página", "As molduras de uma página, numa camada.", this::panels);
    w.line(in, "copy", "Copiar e colar", "Também com três dedos para baixo.", () -> {
      w.close();
      a.clipboard();
    });
  }

  private void panels() {
    w.close();
    Kit.Sheet s = k.sheet("Quadros da página");
    s.say("Entram numa camada nova, por cima. Desenhe nas camadas de baixo.");
    LinearLayout r = null;
    for (int i = 1; i < Pages.NAMES.length; i++) {
      int n = i;
      if (i % 2 == 1) {
        if (r != null) k.gap(s.body, 9);
        k.put(s.body, r = k.row());
      } else k.gap(r, 9);
      k.add(r, k.button(Pages.NAMES[i], Kit.SECOND, () -> {
        s.close();
        try {
          Bitmap b = Pages.frames(d.w, d.h, n);
          d.at = d.layers.size() - 1;
          a.insert(b, "Quadros", 0, 0, false);
          b.recycle();
        } catch (OutOfMemoryError e) {
          k.toast("Pouca memória para mais uma camada.");
        }
      }), 0, 48, 1);
    }
    s.show();
  }

  // ---- The sheet -------------------------------------------------------------------------------------

  private void sheet() {
    k.put(in, k.text(d.w + " × " + d.h + " pontos   ·   " + d.layers.size() + (d.layers.size() == 1 ? " camada" : " camadas") + " de " + d.most(), 12.5f, Ink.DIM));
    k.gap(in, 6);
    w.line(in, "crop", "Cortar ou aumentar a folha", "Arraste as bordas sobre o desenho.", () -> {
      w.close();
      new Crop(a).start();
    });
    w.line(in, "fitin", "Mudar o tamanho do desenho", "Tudo cresce ou encolhe junto.", this::resize);
    w.with(in, "film", "Animação", "Cada camada vira um quadro.", k.flip("Animação", d.frames.on, yes -> {
      d.frames.on = yes;
      d.version++;
      a.slate.all();
      a.strip();
    }));
    boolean guide = a.slate.guide.kind != Guide.NONE;
    w.line(in, "guide", "Guias de desenho", guide ? Guide.KINDS[a.slate.guide.kind] + (a.slate.guide.assist ? ", conduzindo o traço" : "") : "Grade, isométrica, perspectiva e simetria.", () -> {
      w.close();
      new Rule(a).start();
    });
    w.with(in, "image", "Janela de referência", "O desenho inteiro ou uma foto, sempre à vista. Toque nela e a cor vem para o pincel.", k.flip("Janela de referência", a.mirror != null, yes -> {
      w.close();
      a.mirror(yes);
    }));
    w.line(in, "fliph", "Virar a folha na horizontal", null, () -> flip(true));
    w.line(in, "flipv", "Virar a folha na vertical", null, () -> flip(false));
    w.line(in, "edit", "Nome do desenho", d.title, () -> {
      w.close();
      k.ask("Nome do desenho", "Nome", d.title, "Salvar", s -> {
        if (s.trim().isEmpty()) return;
        d.title = s.trim().length() > 60 ? s.trim().substring(0, 60) : s.trim();
        d.version++;
        a.save(null);
      });
    });
  }

  /** Every layer turns over; doing it again undoes it, so nothing needs to be kept. */
  private void flip(boolean across) {
    d.flip(across);
    a.slate.all();
    a.did();
  }

  private void resize() {
    w.close();
    Kit.Sheet s = k.sheet("Tamanho do desenho");
    s.say("Agora: " + d.w + " × " + d.h + ". Desfazer traz de volta o tamanho de antes, enquanto o desenho estiver aberto.");
    int[] v = {100};
    TextView t = k.strong(d.w + " × " + d.h, 20, Ink.TEXT);
    k.gap(s.body, 4);
    k.put(s.body, t);
    TextView n = k.text("", 13, Ink.MUTED);
    k.gap(s.body, 3);
    k.put(s.body, n);
    int most = 100;
    while (most < 300 && Work.size(Math.round(d.w * (most + 5) / 100f), Math.round(d.h * (most + 5) / 100f)) && Work.most(a, Math.round(d.w * (most + 5) / 100f), Math.round(d.h * (most + 5) / 100f)) >= Math.max(2, d.used())) most += 5;
    int least = Math.max(10, (int) Math.ceil(4800f / Math.min(d.w, d.h)));
    Kit.Slid tell = (x, up) -> {
      v[0] = x;
      int nw = Math.round(d.w * x / 100f), nh = Math.round(d.h * x / 100f);
      t.setText(nw + " × " + nh);
      n.setText(x + "%   ·   até " + Work.most(a, nw, nh) + " camadas");
    };
    k.put(s.body, k.slider("Tamanho", Math.min(least, 100), most, 100, tell));
    tell.to(100, true);
    s.go("Mudar", "check", Kit.MAIN, () -> {
      if (v[0] == 100) return;
      a.reshape(() -> Engine.scale(d.doc, Math.round(d.w * v[0] / 100f), Math.round(d.h * v[0] / 100f)), Math.round(d.w * v[0] / 100f), Math.round(d.h * v[0] / 100f));
    });
    s.show();
  }

  // ---- Sending it out ----------------------------------------------------------------------------------

  private void share() {
    k.put(in, k.text("O arquivo fica numa pasta do tablet, e de lá pode ir por Bluetooth ou e-mail.", 12.5f, Ink.DIM));
    k.gap(in, 6);
    out("image", "PNG", "A imagem perfeita. Com o fundo desligado, sai transparente.", Out.PNG);
    out("image", "JPEG", "Mais leve, para mandar.", Out.JPG);
    out("layers", "PSD com camadas", "Abre no Procreate do iPad e no Photoshop.", Out.PSD);
    out("file", "PDF", "Para imprimir.", Out.PDF);
    out("file", "Projeto da Brisa", "Tudo como está, para guardar uma cópia.", Out.PROJECT);
    out("layers", "PNG de cada camada", "Uma pasta com todas.", Out.LAYERS);
    out("film", "GIF das camadas", "Cada camada é um quadro.", Out.GIF);
    out("film", "Vídeo das camadas", "Cada camada é um quadro.", Out.MP4);
  }

  private void out(String icon, String name, String about, int kind) {
    w.line(in, icon, name, about, () -> {
      w.close();
      Out.make(a, kind);
    });
  }

  // ---- The film of how it was made -----------------------------------------------------------------------

  private void film() {
    java.io.File f = Reel.of(d.file);
    boolean any = f.length() > 200;
    k.put(in, k.text(any ? "A Brisa guarda o desenho a cada traço. Assista, ou leve em vídeo." : "Desenhe um pouco: a Brisa guarda cada traço e monta o filme sozinha.", 12.5f, Ink.DIM));
    k.gap(in, 6);
    if (any) {
      w.line(in, "play", "Assistir", "O desenho nascendo, do primeiro traço até agora.", () -> {
        w.close();
        a.reel.play();
      });
      out("film", "Vídeo de meio minuto", "Do tamanho certo para mostrar por aí.", Out.BRIEF);
      out("film", "Vídeo inteiro", "Todos os traços guardados.", Out.FILM);
      out("image", "GIF do desenho nascendo", "Pequeno, toca em qualquer lugar.", Out.REELGIF);
    }
    w.with(in, "camera", "Gravar enquanto desenho", null, k.flip("Gravar enquanto desenho", a.p.getBoolean("filmar", true), yes -> a.p.edit().putBoolean("filmar", yes).apply()));
    if (any) w.line(in, "trash", "Apagar o filme", Math.max(1, f.length() / Work.M) + " MB. O desenho continua.", () -> {
      w.close();
      k.confirm("Apagar o filme?", "O desenho não muda. Um filme novo começa no próximo traço.", "Apagar", Kit.DANGER, () -> {
        if (!f.delete()) k.toast("Não foi possível apagar.");
      });
    });
  }

  // ---- Settings -----------------------------------------------------------------------------------------------

  private void prefs() {
    Slate s = a.slate;
    w.line(in, "star", "Menu rápido", "Seis botões do que você mais usa. Abre também segurando o conta-gotas da barra do lado.", () -> {
      w.close();
      a.fast.show();
    });
    flip("Barras do lado direito", "Para quem desenha com a mão esquerda.", a.p.getBoolean("barraDireita", false), yes -> {
      a.p.edit().putBoolean("barraDireita", yes).apply();
      w.close();
      a.rebuild();
    });
    w.line(in, "zoomin", "Treino dos gestos", "Pinça, giro, desfazer e refazer com os dedos. O app aprende a sua caneta.", () -> {
      w.close();
      a.practice();
    });
    flip("Ignorar a palma da mão", "A mão descansa na tela sem riscar.", s.hand.guard, yes -> {
      s.hand.guard = yes;
      a.p.edit().putBoolean("guard", yes).apply();
    });
    flip("Só a caneta desenha", "Para canetas que o tablet reconhece como caneta. O dedo só move a folha.", s.penOnly, yes -> {
      s.penOnly = yes;
      a.p.edit().putBoolean("soCaneta", yes).apply();
    });
    flip("Segurar para colher a cor", "Dedo parado na folha abre o conta-gotas.", s.holdPick, yes -> {
      s.holdPick = yes;
      a.p.edit().putBoolean("segurarCor", yes).apply();
    });
    flip("Segurar para acertar a forma", "No fim do traço, espere: a linha fica reta, o círculo fica redondo.", s.holdShape, yes -> {
      s.holdShape = yes;
      a.p.edit().putBoolean("segurarForma", yes).apply();
    });
    flip("Volume desfaz e refaz", "Os botões do lado do tablet.", a.p.getBoolean("volumeDesfaz", true), yes -> a.p.edit().putBoolean("volumeDesfaz", yes).apply());
    w.with(in, null, "Ver espelhado", "Só a vista vira, para achar erros. O desenho não muda.", k.flip("Ver espelhado", s.flip, yes -> s.mirror()));
  }

  private void flip(String name, String about, boolean on, Kit.Turned t) {
    w.with(in, null, name, about, k.flip(name, on, t));
  }

  private void help() {
    w.line(in, "info", "Como a Brisa funciona", "O passeio da primeira vez, com desenhos.", () -> {
      w.close();
      new Help(a).show(() -> {});
    });
    w.line(in, "zoomin", "Treino dos gestos", "Um de cada vez, numa folha só para isso.", () -> {
      w.close();
      a.practice();
    });
    k.gap(in, 6);
    String[][] all = {
      {"2 dedos", "movem, giram e aproximam a folha"},
      {"Beliscão rápido", "a folha inteira na tela"},
      {"Toque com 2 dedos", "desfaz"},
      {"Toque com 3 dedos", "refaz"},
      {"3 dedos para baixo", "copiar e colar"},
      {"3 dedos esfregando", "limpa a camada"},
      {"Toque com 4 dedos", "só a folha, sem botões"},
      {"Segurar o dedo", "colhe a cor"},
      {"Segurar o conta-gotas", "abre o menu rápido, com seis botões que você escolhe"},
      {"Parar no fim do traço", "acerta a forma"},
      {"Arrastar o círculo da cor", "preenche onde soltar"}
    };
    for (String[] s : all) {
      LinearLayout r = k.pad(k.row(), 10, 7);
      TextView t = k.strong(s[0], 13.5f, Ink.WARM);
      k.add(r, t, 150, -2);
      k.gap(r, 8);
      k.add(r, k.text(s[1], 13.5f, Ink.TEXT), 0, -2, 1);
      k.put(in, r);
    }
  }
}
