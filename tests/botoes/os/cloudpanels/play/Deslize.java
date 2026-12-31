package os.cloudpanels.play;

import android.content.SharedPreferences;
import android.graphics.*;
import java.io.*;
import java.util.*;

/**
 * O controle por deslize, com dedos de mentira sobre o controle de verdade: os casos da especificação dele, em cada videogame, em pé e deitado, em
 * cada visual; o que fica guardado, e o que se faz com o que está estragado; e muitos dedos ao acaso, comparados com a regra escrita de outro jeito.
 * Com uma pasta, escreve nela o que cada jogo receberia, quadro por quadro: é o que o ensaio dos motores confere.
 */
final class Deslize {
  private static int mesas;

  private static void ok(boolean yes, String what) {
    Botoes.ok(yes, what);
  }

  /** Um controle na mão, com o deslize e sem ele: os dois com os mesmos botões, nos mesmos lugares. */
  private static final class Mao {
    final Botoes.Mesa com, sem;
    final Slide s;
    final Slide.Kind q;
    final String onde, falta;
    final Layout.Key base;
    /** Quanto o dedo anda para o outro entrar. */
    final float in;

    Mao(String onde, Monta m, Slide.Kind q, Slide s, SharedPreferences p) {
      this.onde = onde + " " + q.id() + ": ";
      this.q = q;
      this.s = s;
      com = m.faz();
      sem = m.faz();
      falta = desliza(com, s, q, m.imagem(), p);
      com.draw();
      Layout.Key b = null;
      for (Layout.Key k : com.l.keys) if (k.on && k.bits == s.base && k.made < 0) b = k;
      base = b;
      in = b == null ? 0 : Swipe.in(Pad.wide(b), s.sense, 1);
      mesas++;
    }

    float x() {
      return base.x * com.pad.wide;
    }

    float y() {
      return base.y * com.pad.tall;
    }

    /** Que botões estão apertados, sem os lados. */
    String tem() {
      return nomes(q, com.bits);
    }

    void toca(int id) {
      com.down(id, x(), y());
    }

    void anda(int id, double dx, double dy) {
      com.move(id, x() + (float) dx, y() + (float) dy);
    }
  }

  private interface Monta {
    Botoes.Mesa faz();

    default RectF imagem() {
      return faz().vidro;
    }
  }

  /** O que a tela do jogo faz quando se arruma. */
  static String desliza(Botoes.Mesa t, Slide s, Slide.Kind q, RectF imagem, SharedPreferences p) {
    String falta = t.pad.slide(s, q, t.l, imagem, t.pad.wide, t.pad.tall, p);
    t.pad.set(t.l, new Skin(), imagem, 1);
    return falta;
  }

  static String nomes(Slide.Kind q, int bits) {
    StringBuilder s = new StringBuilder();
    for (Machine.Knob b : q.knobs()) if ((bits & 1 << b.bit) != 0) s.append(s.length() > 0 ? "+" : "").append(b.name);
    if ((bits & 0xf0) != 0) s.append(s.length() > 0 ? " " : "").append((bits & 16) != 0 ? "c" : "").append((bits & 32) != 0 ? "b" : "").append((bits & 64) != 0 ? "e" : "").append((bits & 128) != 0 ? "d" : "");
    return s.toString();
  }

  public static void main(String[] a) throws Exception {
    limites();
    guardado();
    iguais();
    android.content.res.AssetManager as = new android.content.res.AssetManager();
    for (Machine m : new Machine[] {Machine.GBA, Machine.SNES, Machine.MD, Machine.MAME})
      for (int tipo = 0; tipo < (m == Machine.MD ? 2 : m == Machine.MAME ? 5 : 1); tipo++) {
        boolean six = m == Machine.MD && tipo == 1 || m == Machine.MAME && tipo > 2;
        int botoes = m == Machine.MAME ? tipo + 2 : 6;
        for (int land = 0; land < 2; land++) {
          boolean deitado = land == 1;
          String lado = deitado ? " deitado" : " em pé";
          for (int empe = 0; empe < (m == Machine.MAME && !deitado && botoes < 4 ? 2 : 1); empe++) {
            Scene c = Scene.of(as, Scene.which(m, deitado, six, empe == 1));
            for (float vezes : new float[] {1, 1.3f}) tudo("como era" + lado + (empe > 0 ? ", tela em pé" : "") + (vezes > 1 ? ", tela maior" : ""), () -> new Botoes.Mesa(m, c, six, botoes, new ArrayList<>(), vezes), m, six, botoes);
            // Com os botões de combo dele nos lugares que há.
            for (int quantos = 1; quantos <= 4; quantos++) {
              List<Combo> dele = new ArrayList<>();
              for (int i = 0; i < quantos; i++) {
                Combo x = new Combo("c" + i);
                x.steps.add(1 << Machine.START);
                dele.add(x);
              }
              tudo("como era" + lado + (empe > 0 ? ", tela em pé" : "") + ", com " + quantos + " combos", () -> new Botoes.Mesa(m, c, six, botoes, dele, 1), m, six, botoes);
            }
          }
          for (int livre = 0; livre < 2; livre++) {
            boolean flutua = livre == 1;
            tudo((flutua ? "sobre a imagem" : "outro visual") + lado, () -> new Botoes.Mesa(m, deitado, six, botoes, flutua), m, six, botoes);
          }
        }
      }
    if (!cobre.isEmpty()) System.out.println("Deitado, o atalho fica sobre a imagem em " + cobre.size() + ": " + cobre);
    if (a.length > 0) fitas(new File(a[0]));
    System.out.println("O controle por deslize, em " + mesas + " controles: " + Botoes.right + " certos, " + Botoes.wrong + " errados");
    if (Botoes.wrong > 0) System.exit(1);
  }

  private static void tudo(String onde, Monta m, Machine v, boolean six, int botoes) {
    Slide.Kind q = new Slide.Kind(v, six, botoes, v == Machine.MAME ? "placa" : "");
    for (int atalho = 0; atalho < 2; atalho++) {
      Slide s = Slide.first(q, "");
      ok(s.base != 0 && s.up != 0 && (s.left != 0) == (q.knobs().size() > 2) && s.one == 0 && !s.shakes && s.sense == Slide.NORMAL, onde + "o começo de " + q.id());
      if (atalho == 1) s.couple(q, true);
      SharedPreferences p = new SharedPreferences();
      lugar(new Mao(onde, m, q, s, p));
      curva(new Mao(onde, m, q, s, p));
      itens(new Mao(onde, m, q, s, p));
      if (atalho == 1) carregado(new Mao(onde, m, q, s, p));
      treme(new Mao(onde, m, q, s, p));
      avulsos(new Mao(onde, m, q, s, p));
      curto(new Mao(onde, m, q, s, p));
      perdido(new Mao(onde, m, q, s, p), m, p);
      acaso(onde, m, q, p, atalho * 31 + botoes);
    }
  }

  // ---- 1 a 7 ----------------------------------------------------------------------------------------------------

  /** Tudo o que aparece cabe na tela; o atalho não fica em cima de nada; e o botão que fica apertado é um botão só. */
  private static void lugar(Mao t) {
    float w = t.com.pad.wide, h = t.com.pad.tall;
    ok(t.base != null, t.onde + "há o botão que fica apertado");
    Guide g = t.com.pad.guia();
    ok(g != null && g.box.left >= 0 && g.box.top >= 0 && g.box.right <= w && g.box.bottom <= h, t.onde + "o que se vê cabe na tela");
    ok(g.ux - g.r >= 0 && g.uy - g.r >= 0 && g.lx - g.r >= 0, t.onde + "as letras cabem na tela: " + g.ux + ", " + g.uy + ", " + g.lx + ", raio " + g.r);
    // As letras aparecem para fora do dedo, que cobre uns sete milímetros para cada lado.
    ok(t.s.up == 0 || t.y() - g.uy >= 60, t.onde + "a letra de cima fica fora do dedo: " + (t.y() - g.uy));
    ok(t.s.left == 0 || t.x() - g.lx >= 60, t.onde + "a letra da esquerda fica fora do dedo: " + (t.x() - g.lx));
    for (int held = 0; held < 2; held++) for (int way = 0; way < 4; way++) g.draw(new Canvas(), held == 1, way, new Paint());
    Layout.Key a = t.com.l.pair;
    ok(t.falta.isEmpty(), t.onde + t.falta);
    ok((a != null) == (t.s.one != 0), t.onde + "o atalho está quando deve");
    if (a == null) return;
    float mm = t.com.escala * 170 / 25.4f, x = a.x * w, y = a.y * h;
    ok(a.size / mm >= 6.6f, t.onde + "o atalho tem o tamanho de um dedo: " + a.size / mm);
    ok(x > w * .4f, t.onde + "o atalho fica do lado direito: " + x);
    ok(Math.hypot(x - t.x(), y - t.y()) / mm < 62, t.onde + "e perto do polegar: " + Math.hypot(x - t.x(), y - t.y()) / mm);
    ok(x - a.size / 2 >= 0 && x + a.size / 2 <= w && y - a.size / 2 >= 0 && y + a.size / 2 <= h, t.onde + "inteiro na tela");
    for (Layout.Key o : t.com.l.keys) {
      if (o == a || !o.on) continue;
      if (o.arc != null) {
        double perto = 1e9;
        for (float v = o.arc[4]; v <= o.arc[5]; v++)
          for (float r = o.arc[2]; r <= o.arc[3]; r += 2) {
            double e = Math.toRadians(v);
            perto = Math.min(perto, Math.hypot(x - o.arc[0] - o.arc[6] * Math.cos(e) * r, y - o.arc[1] + Math.sin(e) * r));
          }
        ok(perto > a.size / 2 - 1, t.onde + "o atalho em cima da curva de " + o.id + ": " + perto + ", e tem " + a.size / 2);
        continue;
      }
      boolean redondo = o.kind == Layout.ROUND || o.walks();
      float ow = o.size / 2, oh = o.high() / 2;
      double vao = redondo ? Math.hypot(x - o.x * w, y - o.y * h) - ow - a.size / 2 : Math.hypot(Math.max(0, Math.abs(x - o.x * w) - ow), Math.max(0, Math.abs(y - o.y * h) - oh)) - a.size / 2;
      ok(vao > -1, t.onde + "o atalho em cima de " + o.id + ": " + vao);
    }
    RectF i = t.com.vidro;
    boolean fora = x + a.size / 2 <= i.left + 1 || x - a.size / 2 >= i.right - 1 || y + a.size / 2 <= i.top + 1 || y - a.size / 2 >= i.bottom - 1;
    if (w < h) ok(fora, t.onde + "em pé, o atalho não cobre o jogo");
    else if (!fora) cobre.add(t.onde);
  }

  /** Deitado, com os botões sobre a imagem, às vezes não há outro lugar. */
  static final Set<String> cobre = new TreeSet<>();

  /** 01: a curva com o salto. O da esquerda segue apertado do começo ao fim. */
  private static void curva(Mao t) {
    float[] d = Botoes.lado(t.com, 8);
    t.com.down(0, d[0], d[1]);
    t.com.move(0, d[2], d[3]);
    ok(t.tem().equals("d"), t.onde + "01, só a direção: " + t.tem());
    t.toca(1);
    String a = t.q.name(t.s.base), r = junto(t.q, t.s.base | t.s.up);
    ok(t.tem().equals(a + " d"), t.onde + "01, a base no primeiro toque: " + t.tem());
    int antes = t.com.tells;
    t.anda(1, 0, -t.in - 1);
    ok(t.tem().equals(r + " d") && t.com.tells == antes + 1, t.onde + "01, para cima: " + t.tem());
    t.anda(1, 0, 0);
    ok(t.tem().equals(a + " d") && t.com.tells == antes + 2, t.onde + "01, de volta ao centro: " + t.tem());
    t.com.up(1);
    ok(t.tem().equals("d"), t.onde + "01, sem o polegar direito: " + t.tem());
    t.com.up(0);
    ok(t.com.bits == 0, t.onde + "01, e nada");
  }

  private static String junto(Slide.Kind q, int bits) {
    return nomes(q, bits);
  }

  /** 02: dois itens. O extra entra duas vezes; a base, uma só. */
  private static void itens(Mao t) {
    if (t.s.left == 0) return;
    int[] liga = new int[32];
    t.com.ouve = (de, para) -> {
      for (int i = 0; i < 32; i++) if ((para & ~de & 1 << i) != 0) liga[i]++;
    };
    t.toca(0);
    for (int i = 0; i < 2; i++) {
      t.anda(0, -t.in * 1.2f, 3);
      ok(t.com.bits == (t.s.base | t.s.left), t.onde + "02, o item: " + t.tem());
      t.anda(0, -2, 1);
      ok(t.com.bits == t.s.base, t.onde + "02, de volta: " + t.tem());
    }
    ok(liga[Integer.numberOfTrailingZeros(t.s.left)] == 2 && liga[Integer.numberOfTrailingZeros(t.s.base)] == 1, t.onde + "02, quantas vezes cada um entrou");
    t.com.up(0);
    ok(t.com.bits == 0, t.onde + "02, solta");
  }

  /** 03: o extra fica apertado enquanto o polegar está lá; e o atalho entra inteiro na primeira vez. */
  private static void carregado(Mao t) {
    t.toca(0);
    ok(t.com.bits == t.s.base, t.onde + "03, primeiro a base");
    t.anda(0, 0, -t.in - 2);
    int antes = t.com.tells;
    for (int i = 0; i < 90; i++) t.anda(0, i % 3 - 1, -t.in - 2 - i % 4);
    ok(t.com.bits == (t.s.base | t.s.up) && t.com.tells == antes, t.onde + "03, segura sem repetir: " + (t.com.tells - antes));
    t.anda(0, 0, 0);
    ok(t.com.bits == t.s.base, t.onde + "03, e solta só o poder");
    t.com.up(0);
    antes = t.com.tells;
    float x = t.com.l.pair.x * t.com.pad.wide, y = t.com.l.pair.y * t.com.pad.tall;
    t.com.down(3, x, y);
    ok(t.com.bits == (t.s.one | t.s.two) && t.com.tells == antes + 1, t.onde + "03, o atalho de uma vez: " + t.tem());
    // Fica até o dedo levantar, por onde ele passe, e não aperta mais nada.
    for (int i = 0; i < 20; i++) t.com.move(3, x - i * 12, y + i * 9);
    ok(t.com.bits == (t.s.one | t.s.two) && t.com.tells == antes + 1, t.onde + "03, o atalho fica: " + t.tem());
    t.com.up(3);
    ok(t.com.bits == 0, t.onde + "03, o atalho solta os dois");
    // Com o atalho e a base ao mesmo tempo, um dedo não solta o que o outro segura.
    t.toca(0);
    t.com.down(3, x, y);
    t.com.up(0);
    ok(t.com.bits == (t.s.one | t.s.two), t.onde + "03, a base saiu, o atalho fica");
    t.toca(0);
    t.com.up(3);
    ok(t.com.bits == t.s.base, t.onde + "03, o atalho saiu, a base fica: " + t.tem());
    t.com.up(0);
  }

  /** 04: o tremor não faz nada, a diagonal fica como estava, e trocar de lado é de uma vez. */
  private static void treme(Mao t) {
    Random r = new Random(5);
    Layout.Key b = t.base;
    float d = Pad.wide(b);
    t.toca(0);
    int antes = t.com.tells;
    for (int i = 0; i < 400; i++) {
      double g = r.nextDouble() * 6.2832, q = r.nextDouble() * (t.in - .6f);
      t.anda(0, Math.cos(g) * q, Math.sin(g) * q);
    }
    ok(t.com.bits == t.s.base && t.com.tells == antes, t.onde + "04, o tremor: " + t.tem());
    for (int lado = 0; lado < 4; lado++) {
      t.anda(0, 0, 0);
      float s = t.in * 1.6f, dx = lado % 2 == 0 ? -s : s, dy = lado < 2 ? -s : s;
      t.anda(0, dx, dy);
      t.anda(0, dx * 1.1f, dy);
      t.anda(0, dx, dy * 1.1f);
      ok(t.com.bits == t.s.base && t.com.tells == antes, t.onde + "04, na diagonal: " + t.tem());
    }
    t.anda(0, 0, 0);
    // Para baixo e para a direita não há nada.
    t.anda(0, 0, d);
    t.anda(0, d, 0);
    ok(t.com.bits == t.s.base && t.com.tells == antes, t.onde + "04, para onde não há nada: " + t.tem());
    t.anda(0, 0, 0);
    if (t.s.left != 0) {
      int[] errados = {0};
      t.com.ouve = (de, para) -> {
        if ((para & t.s.base) == 0 || (para & t.s.up) != 0 && (para & t.s.left) != 0) errados[0]++;
      };
      for (int volta = 0; volta < 3; volta++) {
        antes = t.com.tells;
        // De cima para a esquerda, em arco, sem passar pelo centro; e de volta.
        for (int g = 90; g <= 180; g += 3) t.anda(0, Math.cos(Math.toRadians(g)) * t.in * 1.5, -Math.sin(Math.toRadians(g)) * t.in * 1.5);
        ok(t.com.bits == (t.s.base | t.s.left) && t.com.tells == antes + 2, t.onde + "04, em arco para a esquerda: " + t.tem() + " em " + (t.com.tells - antes));
        for (int g = 180; g >= 90; g -= 3) t.anda(0, Math.cos(Math.toRadians(g)) * t.in * 1.5, -Math.sin(Math.toRadians(g)) * t.in * 1.5);
        ok(t.com.bits == (t.s.base | t.s.up) && t.com.tells == antes + 3, t.onde + "04, e para cima outra vez: " + t.tem());
        // De um salto só.
        t.anda(0, -t.in * 1.5, 0);
        ok(t.com.bits == (t.s.base | t.s.left) && t.com.tells == antes + 4, t.onde + "04, de um salto");
        // Dali para baixo: o extra sai.
        t.anda(0, 0, t.in * 1.5);
        ok(t.com.bits == t.s.base, t.onde + "04, para um lado sem nada, o extra sai");
        t.anda(0, 0, 0);
      }
      ok(errados[0] == 0, t.onde + "04, os dois extras juntos, ou a base solta: " + errados[0]);
    }
    t.com.up(0);
    ok(t.com.bits == 0, t.onde + "04, solta");
  }

  /** Os outros botões continuam sozinhos; quem começou no direcional fica com ele; e quem começou na base não aperta aquilo por cima de que passa. */
  private static void avulsos(Mao t) {
    for (Layout.Key k : t.com.l.keys) {
      if (!k.on || k == t.base || k == t.com.l.pair || Integer.bitCount(k.bits) != 1 || k.act != 0 || k.arc != null) continue;
      float x = k.x * t.com.pad.wide, y = k.y * t.com.pad.tall;
      t.com.down(2, x, y);
      ok(t.com.bits == k.bits, t.onde + "tocar em " + k.name + " aperta só ele: " + Integer.toHexString(t.com.bits));
      t.com.up(2);
      // A partir da base, por cima dele: no máximo a base e um dos extras.
      t.toca(1);
      for (int i = 1; i <= 12; i++) {
        t.com.move(1, t.x() + (x - t.x()) * i / 10, t.y() + (y - t.y()) * i / 10);
        ok((t.com.bits & ~(t.s.base | t.s.up | t.s.left)) == 0 && (t.com.bits & t.s.base) != 0, t.onde + "passando por cima de " + k.name + ": " + t.tem());
      }
      t.com.up(1);
      ok(t.com.bits == 0, t.onde + "e solta fora dele");
    }
    float[] d = Botoes.lado(t.com, 4);
    t.com.down(0, d[0], d[1]);
    t.com.move(0, d[2], d[3]);
    t.com.move(0, t.x(), t.y());
    ok((t.com.bits & 0xffff0f) == 0, t.onde + "o que começou no direcional não aperta a base: " + t.tem());
    t.com.up(0);
  }

  /** 06: o toque curto chega como no controle de sempre. */
  private static void curto(Mao t) {
    float x = t.x(), y = t.y();
    int a = t.com.tells, b = t.sem.tells;
    t.com.down(0, x, y);
    t.sem.down(0, x, y);
    ok(t.com.bits == t.sem.bits && t.com.bits == t.s.base, t.onde + "06, na mesma hora: " + t.tem());
    t.com.up(0);
    t.sem.up(0);
    ok(t.com.bits == 0 && t.com.tells - a == 2 && t.sem.tells - b == 2, t.onde + "06, desce e sobe uma vez");
    t.toca(0);
    a = t.com.tells;
    for (int i = 0; i < 300; i++) t.anda(0, 0, 0);
    ok(t.com.tells == a, t.onde + "06, segurar não repete");
    t.com.up(0);
  }

  /** 07: nada fica preso, e quem perdeu o dedo precisa de um toque novo. */
  private static void perdido(Mao t, Monta m, SharedPreferences p) {
    t.toca(0);
    t.anda(0, 0, -t.in - 1);
    t.com.cancel();
    ok(t.com.bits == 0, t.onde + "07, o Android levou o toque");
    // Para fora do botão, e da tela.
    t.toca(0);
    t.anda(0, 0, -t.com.pad.tall);
    ok(t.com.bits == (t.s.base | t.s.up), t.onde + "07, longe, ainda segura");
    t.com.up(0);
    ok(t.com.bits == 0, t.onde + "07, e solta fora");
    // A pausa, com o dedo na tela.
    t.toca(0);
    t.anda(0, 0, -t.in - 1);
    t.com.pad.release();
    ok(t.com.bits == 0, t.onde + "07, a pausa solta tudo");
    t.anda(0, 0, 0);
    t.anda(0, 0, -t.in - 1);
    ok(t.com.bits == 0, t.onde + "07, o toque de antes da pausa não vale: " + t.tem());
    t.com.down(1, t.x(), t.y());
    ok(t.com.bits == t.s.base, t.onde + "07, um toque novo vale, com o velho ainda na tela");
    t.com.up(0);
    ok(t.com.bits == t.s.base, t.onde + "07, e o velho, ao sair, não o solta: " + t.tem());
    t.com.up(1);
    ok(t.com.bits == 0, t.onde + "07, e nada fica");
    // A tela vira, ou ele muda de modo, com o dedo na tela.
    t.toca(0);
    t.com.novo(m.faz().l);
    desliza(t.com, null, t.q, t.com.vidro, p);
    ok(t.com.bits == 0, t.onde + "07, mudar de modo solta tudo");
    t.com.up(0);
    ok(t.com.bits == 0 && t.com.pad.guia() == null, t.onde + "07, e volta o controle de sempre");
    t.com.down(0, t.x(), t.y());
    t.com.move(0, t.x(), t.y() - t.in * 3);
    t.sem.down(0, t.x(), t.y());
    t.sem.move(0, t.x(), t.y() - t.in * 3);
    ok(t.com.bits == t.sem.bits, t.onde + "07, sem o deslize, é o de sempre: " + t.tem());
    t.com.up(0);
  }

  // ---- Dedos ao acaso ---------------------------------------------------------------------------------------------

  /** A regra, escrita aqui de outro jeito: um dedo que começou na base, e para onde ele foi. */
  private static final class Regra {
    final float x, y;
    int extra;
    final boolean atalho;

    Regra(float x, float y, boolean atalho) {
      this.x = x;
      this.y = y;
      this.atalho = atalho;
    }

    int bits(Slide s) {
      return atalho ? s.one | s.two : s.base | extra;
    }

    void anda(float px, float py, float in, float out, Slide s) {
      if (atalho) return;
      double dx = px - x, dy = py - y, longe = Math.hypot(dx, dy);
      boolean vertical = Math.abs(dy) >= 1.2 * Math.abs(dx), lateral = Math.abs(dx) >= 1.2 * Math.abs(dy);
      if (longe <= out) extra = 0;
      else if (longe < in || !vertical && !lateral) return;
      else extra = vertical ? dy < 0 ? s.up : 0 : dx < 0 ? s.left : 0;
    }
  }

  /** Muitos dedos, sem ordem: a cada passo, o jogo recebe o que os dedos soltos dariam no controle de sempre, mais o que a regra diz dos outros. */
  private static void acaso(String onde, Monta m, Slide.Kind q, SharedPreferences p, int semente) {
    Random r = new Random(semente);
    for (int volta = 0; volta < 6; volta++) {
      Slide s = Slide.first(q, "");
      List<Machine.Knob> k = q.knobs();
      s.hold(1 << k.get(r.nextInt(k.size())).bit);
      s.up = r.nextInt(4) == 0 ? 0 : sorte(k, s.base, r);
      s.left = r.nextInt(4) == 0 ? 0 : sorte(k, s.base, r);
      if (r.nextBoolean()) {
        s.one = 1 << k.get(r.nextInt(k.size())).bit;
        s.two = sorte(k, s.one, r);
      }
      s.sense = r.nextInt(3);
      s.shakes = r.nextBoolean();
      Mao t = new Mao(onde, m, q, s, new SharedPreferences());
      if (!t.falta.isEmpty() || t.base == null) {
        ok(t.base != null && s.one != 0, t.onde + "falta alguma coisa: " + t.falta);
        if (t.base == null) continue;
      }
      float[] fora = {.6f, .45f, .32f}, dentro = {.34f, .25f, .18f};
      float d = Pad.wide(t.base), in = Math.max(22, Math.min(62, d * fora[s.sense])), out = in * dentro[s.sense] / fora[s.sense];
      ok(Math.abs(in - t.in) < .01f, t.onde + "a distância");
      Map<Integer, Regra> regras = new HashMap<>();
      Set<Integer> mortos = new HashSet<>();
      int entra = 0;
      for (int i = 0; i < 220; i++) {
        int id = r.nextInt(4);
        float w = t.com.pad.wide, h = t.com.pad.tall, x = r.nextFloat() * w, y = r.nextFloat() * h;
        if (!t.com.fingers.containsKey(id)) {
          if (r.nextInt(3) == 0) {
            x = t.x() + r.nextFloat() * d * .6f - d * .3f;
            y = t.y() + r.nextFloat() * d * .6f - d * .3f;
          }
          Layout.Key b = t.com.pad.pega(x, y);
          if (b == t.base || b != null && b == t.com.l.pair) regras.put(id, new Regra(x, y, b != t.base));
          else t.sem.down(id, x, y);
          t.com.down(id, x, y);
        } else if (r.nextInt(6) == 0) {
          boolean solto = !regras.containsKey(id) && !mortos.contains(id);
          regras.remove(id);
          mortos.remove(id);
          t.com.up(id);
          if (solto) t.sem.up(id);
        } else if (r.nextInt(70) == 0) {
          t.com.cancel();
          if (!t.sem.fingers.isEmpty()) t.sem.cancel();
          regras.clear();
          mortos.clear();
        } else if (r.nextInt(60) == 0) {
          // A pausa: os dedos que estão na tela deixam de valer.
          t.com.pad.release();
          t.com.pad.again();
          while (!t.sem.fingers.isEmpty()) t.sem.up(t.sem.fingers.firstKey());
          regras.clear();
          mortos.addAll(t.com.fingers.keySet());
        } else {
          float[] f = t.com.fingers.get(id);
          if (r.nextInt(4) != 0) {
            float passo = regras.containsKey(id) ? in * 1.4f : 60;
            x = Layout.bound(f[0] + (r.nextFloat() * 2 - 1) * passo, 0, w);
            y = Layout.bound(f[1] + (r.nextFloat() * 2 - 1) * passo, 0, h);
          }
          Regra g = regras.get(id);
          if (g != null) {
            int antes = g.extra;
            g.anda(x, y, in, out, s);
            if (g.extra != antes && g.extra != 0) entra++;
          } else if (!mortos.contains(id)) t.sem.move(id, x, y);
          t.com.move(id, x, y);
        }
        int quer = t.sem.bits;
        for (Regra g : regras.values()) quer |= g.bits(s);
        ok(t.com.bits == quer, t.onde + "ao acaso, passo " + i + ": " + Integer.toHexString(t.com.bits) + " e era " + Integer.toHexString(quer));
        ok(t.com.made == t.sem.made, t.onde + "os combos continuam iguais");
        if (t.com.fingers.isEmpty()) ok(t.com.bits == 0, t.onde + "sem dedos, ficou " + Integer.toHexString(t.com.bits));
      }
      if (s.up != 0 || s.left != 0) entradas += entra;
      if (!s.shakes) ok(t.com.feel.slids == 0, t.onde + "não vibra sem ele pedir");
      while (!t.com.fingers.isEmpty()) t.com.up(t.com.fingers.firstKey());
      ok(t.com.bits == 0, t.onde + "no fim, ficou " + Integer.toHexString(t.com.bits));
      for (Map.Entry<Integer, Integer> e : t.com.open.entrySet()) ok(e.getValue() == 0, t.onde + "o botão do aplicativo " + e.getKey() + " ficou apertado");
    }
  }

  private static int entradas;

  private static int sorte(List<Machine.Knob> k, int menos, Random r) {
    for (;;) {
      int b = 1 << k.get(r.nextInt(k.size())).bit;
      if (b != menos) return b;
    }
  }

  // ---- As distâncias, e o que fica guardado -----------------------------------------------------------------------------

  private static void limites() {
    ok(Swipe.in(80, Slide.NORMAL, 1) == 36, "com 80 de largura, entra aos 36: " + Swipe.in(80, Slide.NORMAL, 1));
    ok(Swipe.in(80, Slide.HIGH, 1) < 36 && Swipe.in(80, Slide.LOW, 1) > 36, "alta pede menos, baixa pede mais");
    Swipe s = new Swipe();
    s.came(3);
    s.hold(3, 100, 100, 80, Slide.NORMAL, 1);
    ok(!s.moved(3, 100, 64.2f, true, true) && s.way(3) == Swipe.NONE, "aos 35,8 ainda não");
    ok(s.moved(3, 100, 64, true, true) && s.way(3) == Swipe.UP, "aos 36 entra");
    ok(!s.moved(3, 100, 79.8f, true, true) && s.way(3) == Swipe.UP, "aos 20,2 ainda está");
    ok(s.moved(3, 100, 80, true, true) && s.way(3) == Swipe.NONE, "aos 20 sai");
    ok(!s.moved(3, 100, 70, true, true) && s.way(3) == Swipe.NONE, "e só volta aos 36");
    ok(s.moved(3, 60, 100, true, true) && s.way(3) == Swipe.LEFT, "para a esquerda");
    ok(!s.moved(3, 60, 62, true, true) && s.way(3) == Swipe.LEFT, "na diagonal fica como estava");
    ok(s.moved(3, 100, 62, true, true) && s.way(3) == Swipe.UP, "e troca de uma vez");
    ok(s.moved(3, 140, 100, true, true) && s.way(3) == Swipe.NONE, "para a direita não há nada");
    ok(!s.moved(3, 60, 100, true, false) && s.way(3) == Swipe.NONE, "sem nada à esquerda, nada");
    s.left(3);
    ok(!s.moved(3, 100, 0, true, true) && !s.holds(3) && !s.here(3), "o dedo que saiu não conta mais");
    // Num ponto do ecrã que vale mais do que um: as distâncias acompanham.
    ok(Swipe.in(160, Slide.NORMAL, 2) == 72, "o dobro de pontos, o dobro do caminho");
    ok(Swipe.in(30, Slide.HIGH, 1) == 22 && Swipe.in(300, Slide.LOW, 1) == 62, "nem menos do que o polegar treme, nem mais do que ele alcança");
  }

  /** 08 e 09: por jogo e por tipo de controle; o que não serve sai sozinho, com o motivo, e o que não se lê não se perde. */
  private static void guardado() throws Exception {
    SharedPreferences p = new SharedPreferences();
    Slide.Kind gba = new Slide.Kind(Machine.GBA, false, 6, ""), snes = new Slide.Kind(Machine.SNES, false, 6, ""), md3 = new Slide.Kind(Machine.MD, false, 6, ""), md6 = new Slide.Kind(Machine.MD, true, 6, "");
    Slide.Kind tres = new Slide.Kind(Machine.MAME, false, 3, "blockout"), dois = new Slide.Kind(Machine.MAME, false, 2, "scramble"), outra = new Slide.Kind(Machine.MAME, false, 3, "tmnt");
    ok(letras(gba).equals("ABLR") && letras(snes).equals("ABLRXY") && letras(md3).equals("ABC") && letras(md6).equals("ABCXYZ") && letras(tres).equals("123") && letras(dois).equals("12"), "os botões de cada um: " + letras(gba) + " " + letras(snes) + " " + letras(md3) + " " + letras(md6) + " " + letras(tres) + " " + letras(dois));
    for (Slide.Kind q : new Slide.Kind[] {gba, snes, md3, md6, tres, dois}) for (Machine.Knob b : q.knobs()) ok(b.bit != Machine.START && b.bit != Machine.SELECT, "nunca começar, nem ficha");
    ok(Slide.load(p, "jogo-1", gba).slide == null && Slide.load(p, "jogo-1", gba).why.isEmpty(), "08, num jogo novo não há nada: é o clássico");
    Slide s = Slide.first(gba, "Mario Kart: Super Circuit (USA)");
    ok(gba.name(s.base).equals("A") && gba.name(s.up).equals("R") && gba.name(s.left).equals("L") && s.does.equals("Accelerate"), "o começo da corrida no GBA");
    Slide k = Slide.first(snes, "Super Mario Kart");
    ok(snes.name(k.base).equals("B") && snes.name(k.up).equals("R") && snes.name(k.left).equals("A"), "e no Super Nintendo");
    k = Slide.first(md3, "");
    ok(md3.told(k.base, k.up).equals("B + C") && md3.told(k.base, k.left).equals("B + A"), "e no Mega Drive");
    k = Slide.first(tres, "");
    ok(tres.told(k.base, k.up).equals("1 + 2") && tres.told(k.base, k.left).equals("1 + 3"), "e no fliperama");
    k = Slide.first(dois, "");
    ok(dois.told(k.base, k.up).equals("1 + 2") && k.left == 0, "09, com dois botões, a segunda direção fica sem função");
    s.couple(gba, true);
    s.sense = Slide.HIGH;
    s.shakes = true;
    s.above = "Pulo";
    s.save(p, "jogo-1", gba);
    String texto = p.getString("deslize-jogo-1-1-gba-pad", "");
    org.json.JSONObject o = new org.json.JSONObject(texto);
    ok(o.getInt("version") == 1 && o.getString("system").equals("gba") && o.getString("gameId").equals("jogo-1") && o.getInt("player") == 1 && o.getString("device").equals("gba-pad") && o.getString("touchMode").equals("slide") && o.getString("base").equals("A") && o.getJSONObject("extra").getString("up").equals("R") && o.getJSONObject("extra").getString("left").equals("L") && o.getJSONArray("shortcut").getString(0).equals("A") && o.getJSONArray("shortcut").getString(1).equals("R") && o.getString("sensitivity").equals("high") && o.getBoolean("haptics"), "o que fica guardado: " + texto);
    ok(iguais(Slide.load(p, "jogo-1", gba).slide, s), "08, volta igual");
    ok(Slide.load(p, "jogo-2", gba).slide == null, "08, o outro jogo continua no clássico");
    ok(Slide.load(p, "jogo-1", snes).slide == null, "e o de outro videogame também");
    Slide b = Slide.first(gba, "");
    b.save(p, "jogo-2", gba);
    b.save(p, "jogo-10", gba);
    s.on = false;
    s.save(p, "jogo-1", gba);
    Slide.Kept volta = Slide.load(p, "jogo-1", gba);
    ok(volta.slide != null && !volta.slide.on && volta.slide.sense == Slide.HIGH && volta.slide.above.equals("Pulo"), "08, no clássico, o que ele escolheu espera pela próxima vez");
    Slide.forget(p, "jogo-1");
    ok(Slide.load(p, "jogo-1", gba).slide == null && Slide.load(p, "jogo-2", gba).slide != null && Slide.load(p, "jogo-10", gba).slide != null, "08, restaurar é só deste jogo");
    // Mega Drive: o que serve num controle serve no outro, enquanto ele não tiver o dele.
    k = Slide.first(md3, "");
    k.save(p, "sonic", md3);
    ok(iguais(Slide.load(p, "sonic", md6).slide, k), "09, de três para seis botões");
    k.up = md6.bit("X");
    k.save(p, "sonic", md6);
    ok(md3.name(Slide.load(p, "sonic", md3).slide.up).equals("C") && md6.name(Slide.load(p, "sonic", md6).slide.up).equals("X"), "09, e cada um com o seu");
    p.edit().remove("deslize-sonic-1-md-pad-3").commit();
    volta = Slide.load(p, "sonic", md3);
    ok(volta.slide != null && volta.slide.up == 0 && volta.slide.left == md3.bit("A") && volta.why.contains("X"), "09, de seis para três, o que ele não tem sai, com o motivo: " + volta.why);
    // Fliperama: por máquina, e pelo número de botões.
    k = Slide.first(tres, "");
    k.save(p, "caixa", tres);
    ok(Slide.load(p, "caixa", dois).slide == null, "09, outra máquina, outro controle");
    volta = Slide.load(p, "caixa", outra);
    ok(volta.slide == null && volta.broken && !volta.why.isEmpty(), "09, a mesma ficha com outra máquina não serve: " + volta.why);
    // O exemplo que está escrito na especificação.
    volta = Slide.read("{\n  \"version\": 1,\n  \"system\": \"gba\",\n  \"gameId\": \"corrida\",\n  \"player\": 1,\n  \"device\": \"gba-pad\",\n  \"touchMode\": \"slide\",\n  \"base\": \"A\",\n  \"extra\": { \"up\": \"R\", \"left\": \"L\" },\n  \"shortcut\": [\"A\", \"R\"],\n  \"sensitivity\": \"normal\",\n  \"haptics\": false\n}", "corrida", gba, false);
    ok(volta.slide != null && volta.slide.on && volta.why.isEmpty() && gba.told(volta.slide.base, volta.slide.up).equals("A + R") && gba.told(volta.slide.base, volta.slide.left).equals("A + L") && gba.told(volta.slide.one, volta.slide.two).equals("A + R") && volta.slide.sense == Slide.NORMAL && !volta.slide.shakes, "o exemplo da especificação");
    // Estragado, de outra versão, ou com pedaços que não servem.
    Object[][] casos = {
      {"{\"version\":1,", true, ""}, {"", true, ""}, {"[]", true, ""}, {"{}", true, ""}, {troca(texto, "\"version\":1", "\"version\":9"), true, ""}, {troca(texto, "\"touchMode\":\"slide\"", "\"touchMode\":\"trava\""), true, ""},
      {troca(texto, "\"base\":\"A\"", "\"base\":\"Q\""), true, "Q"}, {troca(texto, "\"base\":\"A\"", "\"base\":\"START\""), true, "START"}, {troca(texto, "\"player\":1", "\"player\":2"), true, ""}, {troca(texto, "\"device\":\"gba-pad\"", "\"device\":\"nada\""), true, ""},
      {troca(texto, "\"up\":\"R\"", "\"up\":\"Y\""), false, "Y"}, {troca(texto, "\"left\":\"L\"", "\"left\":\"A\""), false, "A"}, {troca(texto, "[\"A\",\"R\"]", "[\"R\",\"R\"]"), false, ""}, {troca(texto, "[\"A\",\"R\"]", "[\"A\",\"X\"]"), false, ""}, {troca(texto, "[\"A\",\"R\"]", "[\"A\"]"), false, ""}, {troca(texto, "\"sensitivity\":\"high\"", "\"sensitivity\":\"turbo\""), false, null}
    };
    for (Object[] c : casos) {
      Slide.Kept x = Slide.read((String) c[0], "jogo-1", gba, false);
      ok(x.broken == (Boolean) c[1] && (x.slide == null) == (Boolean) c[1], "se está estragado, fica o clássico: " + c[0]);
      ok(c[2] == null ? x.why.isEmpty() && x.slide.sense == Slide.NORMAL : !x.why.isEmpty() && x.why.contains((String) c[2]), "e ele sabe por quê: " + x.why);
    }
    Slide.Kept x = Slide.read((String) casos[10][0], "jogo-1", gba, false);
    ok(x.slide.up == 0 && gba.name(x.slide.left).equals("L") && x.slide.one != 0, "só o gesto que não serve sai");
    x = Slide.read((String) casos[11][0], "jogo-1", gba, false);
    ok(x.slide.left == 0 && gba.name(x.slide.up).equals("R"), "a própria base não serve de extra");
    x = Slide.read((String) casos[12][0], "jogo-1", gba, false);
    ok(x.slide.one == 0 && x.slide.up != 0, "e o atalho repetido sai sozinho");
    p.edit().putString("deslize-jogo-9-1-gba-pad", "lixo").commit();
    ok(Slide.load(p, "jogo-9", gba).broken, "não se lê");
    ok("lixo".equals(p.getString("deslize-jogo-9-1-gba-pad", null)), "e continua lá");
    b.save(p, "jogo-9", gba);
    ok("lixo".equals(p.getString("deslize-jogo-9-1-gba-pad-antes", null)) && Slide.load(p, "jogo-9", gba).slide != null, "guardar outro não perde o que não se lia");
    // O que ele muda.
    s = Slide.first(gba, "");
    s.hold(gba.bit("R"));
    ok(gba.told(s.base, s.up).equals("R + A") && gba.name(s.left).equals("L"), "escolher para base o que era extra troca os dois de lugar");
    s.swap();
    ok(gba.name(s.up).equals("L") && gba.name(s.left).equals("A"), "inverter");
    s.couple(gba, true);
    s.couple(s.two, s.two);
    ok(s.one != s.two && s.one != 0 && s.two != 0, "o atalho nunca tem dois iguais");
    int um = s.one;
    s.couple(um, um);
    ok(s.one != s.two, "nem do outro lado");
    s.couple(gba, false);
    ok(s.one == 0 && s.two == 0, "e pode não haver nenhum");
    // O que ele escreve não quebra nada.
    s.does = Slide.cut("  um nome\nmuito, mas muito comprido \"mesmo\" ");
    ok(s.does.length() <= Slide.LONG && !s.does.contains("\n"), "o nome cabe: " + s.does);
    s.above = "\"{0}\\";
    ok(iguais(Slide.read(s.write("z", gba), "z", gba, false).slide, s), "e volta como ele escreveu");
  }

  private static String troca(String t, String a, String b) {
    if (!t.contains(a)) throw new IllegalStateException(a + " não está em " + t);
    return t.replace(a, b);
  }

  private static String letras(Slide.Kind q) {
    StringBuilder s = new StringBuilder();
    for (Machine.Knob b : q.knobs()) s.append(b.name);
    return s.toString();
  }

  private static boolean iguais(Slide a, Slide b) {
    return a != null && a.on == b.on && a.base == b.base && a.up == b.up && a.left == b.left && a.one == b.one && a.two == b.two && a.sense == b.sense && a.shakes == b.shakes && a.does.equals(b.does) && a.above.equals(b.above) && a.aside.equals(b.aside);
  }

  /** 08: com o deslize desligado, o controle é o de sempre, evento por evento. */
  private static void iguais() {
    Random r = new Random(3);
    Slide.Kind q = new Slide.Kind(Machine.SNES, false, 6, "");
    for (int i = 0; i < 40; i++) {
      boolean land = r.nextBoolean();
      Botoes.Mesa a = new Botoes.Mesa(Machine.SNES, land, false, 6, i % 2 == 0), b = new Botoes.Mesa(Machine.SNES, land, false, 6, i % 2 == 0);
      desliza(b, null, q, b.vidro, new SharedPreferences());
      for (int n = 0; n < 200; n++) {
        int id = r.nextInt(3);
        float x = r.nextFloat() * a.pad.wide, y = r.nextFloat() * a.pad.tall;
        boolean sobe = r.nextInt(4) == 0;
        for (Botoes.Mesa t : new Botoes.Mesa[] {a, b})
          if (!t.fingers.containsKey(id)) t.down(id, x, y);
          else if (sobe) t.up(id);
          else t.move(id, x, y);
        ok(a.bits == b.bits && a.tells == b.tells && a.acts.equals(b.acts) && a.feel.downs == b.feel.downs && a.feel.ups == b.feel.ups, "08, desligado, é igual ao de sempre");
      }
    }
  }

  // ---- O que cada jogo recebe, quadro por quadro -------------------------------------------------------------------------

  /** Uma partida inteira em cada videogame: o que os dedos fizeram, e o que o motor deve ler em cada quadro. */
  private static void fitas(File pasta) throws IOException {
    pasta.mkdirs();
    Object[][] jogos = {{"gba", Machine.GBA, false, 6}, {"snes", Machine.SNES, false, 6}, {"md3", Machine.MD, false, 6}, {"md6", Machine.MD, true, 6}, {"mame4", Machine.MAME, false, 4}, {"mame2", Machine.MAME, false, 2}};
    for (Object[] j : jogos) {
      Machine m = (Machine) j[1];
      boolean six = (Boolean) j[2];
      int botoes = (Integer) j[3];
      Slide.Kind q = new Slide.Kind(m, six, botoes, m == Machine.MAME ? "placa" : "");
      Slide s = Slide.first(q, "");
      s.couple(q, true);
      Scene c = Scene.of(new android.content.res.AssetManager(), Scene.which(m, false, six, false));
      Mao t = new Mao("fita", () -> new Botoes.Mesa(m, c, six, botoes, new ArrayList<>(), 1), q, s, new SharedPreferences());
      List<int[]> quadros = new ArrayList<>();
      StringBuilder conta = new StringBuilder();
      Fita f = (nome, n) -> {
        conta.append(quadros.size()).append('|').append(n).append('|').append(t.tem()).append('|').append(nome).append('\n');
        for (int i = 0; i < n; i++) quadros.add(new int[] {t.com.bits, 0});
      };
      f.vai("nada", 40);
      // 01: a curva com o salto.
      float[] d = Botoes.lado(t.com, 8);
      t.com.down(0, d[0], d[1]);
      t.com.move(0, d[2], d[3]);
      f.vai("01 direção", 6);
      t.toca(1);
      f.vai("01 base", 9);
      t.anda(1, 1, -t.in - 1);
      f.vai("01 base e cima", 7);
      t.anda(1, 0, -3);
      f.vai("01 base outra vez", 8);
      t.com.up(1);
      f.vai("01 só a direção", 5);
      // 02: dois itens seguidos.
      t.toca(1);
      f.vai("02 base", 4);
      for (int i = 0; i < 2; i++) {
        t.anda(1, -t.in - 1, 2);
        f.vai("02 item", 3);
        t.anda(1, 0, 0);
        f.vai("02 base", 3);
      }
      t.com.up(1);
      t.com.up(0);
      f.vai("02 nada", 4);
      // 03: o poder carregado, e o atalho.
      t.toca(1);
      f.vai("03 base", 2);
      t.anda(1, 0, -t.in - 4);
      f.vai("03 carrega", 60);
      t.anda(1, 0, 0);
      f.vai("03 solta", 6);
      t.com.up(1);
      f.vai("03 nada", 3);
      for (int i = 1; i < 6; i++) {
        t.com.down(2, t.com.l.pair.x * t.com.pad.wide, t.com.l.pair.y * t.com.pad.tall);
        f.vai("03 atalho", i);
        t.com.up(2);
        f.vai("03 nada", i);
      }
      // 04: de um lado para o outro, sem passar pelo centro, um quadro por passo.
      t.toca(1);
      for (int volta = 0; volta < 4; volta++)
        for (int g = 80; g <= 190; g += 10) {
          double x = Math.toRadians(volta % 2 == 0 ? g : 270 - g);
          t.anda(1, Math.cos(x) * t.in * 1.4, -Math.sin(x) * t.in * 1.4);
          f.vai("04 arco", 1);
        }
      t.com.up(1);
      f.vai("04 nada", 3);
      // 06: toques de um quadro só.
      for (int i = 0; i < 6; i++) {
        t.toca(1);
        f.vai("06 toque", 1);
        t.com.up(1);
        f.vai("06 nada", 2);
      }
      // 07: a pausa, com o polegar na tela.
      t.toca(1);
      t.anda(1, 0, -t.in - 1);
      f.vai("07 base e cima", 5);
      t.com.pad.release();
      f.vai("07 pausa", 5);
      t.anda(1, 2, -t.in - 6);
      f.vai("07 o toque velho", 5);
      t.com.up(1);
      f.vai("07 nada", 12);
      try (DataOutputStream o = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(new File(pasta, j[0] + ".fita"))))) {
        for (int[] x : quadros) for (int y : x) o.writeInt(Integer.reverseBytes(y));
      }
      try (Writer o = new OutputStreamWriter(new FileOutputStream(new File(pasta, j[0] + ".txt")), "UTF-8")) {
        o.write(conta.toString());
      }
    }
  }

  private interface Fita {
    void vai(String nome, int quadros);
  }
}
