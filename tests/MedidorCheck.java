package os.cloudpanels.cloude;

import java.util.Random;

/** O medidor da bateria: quanto vai embora por hora, com e sem a economia, só com o que foi visto de verdade. */
public final class MedidorCheck {
  private static long now = 5000;

  public static void main(String[] a) {
    Gauge g = new Gauge();
    // Um tablet que gasta 12% por hora sem economizar e 8% economizando, contado a cada aviso do Android.
    float level = 90;
    is(g.rate(Gauge.LIT, false) < 0, "disse algo antes de ver");
    level = goes(g, level, 12, 0, 60);
    is(near(g.rate(Gauge.LIT, false), 12, .6f), "sem economia: " + g.rate(Gauge.LIT, false));
    is(g.rate(Gauge.LIT, true) < 0, "inventou o outro");
    level = goes(g, level, 8, 1, 90);
    is(near(g.rate(Gauge.LIT, true), 8, .6f), "economizando: " + g.rate(Gauge.LIT, true));
    // Na tomada e com a tela apagada, nada disto conta.
    float before = g.rate(Gauge.LIT, false);
    level = goes(g, level, 40, -1, 60);
    is(g.rate(Gauge.LIT, false) == before, "contou o que não devia");
    // Trocar de jeito a cada dois minutos: o pedaço do meio não é de ninguém, e não conta para nenhum dos dois.
    for (int i = 0; i < 20; i++) level = goes(g, level, i % 2 == 0 ? 12 : 8, i % 2, 2);
    is(near(g.rate(Gauge.LIT, false), 12, 1.2f) && near(g.rate(Gauge.LIT, true), 8, 1.2f), "misturou: " + g.rate(Gauge.LIT, false) + " e " + g.rate(Gauge.LIT, true));
    // O Android que descobre que estava errado, e a bateria trocada de lugar: um salto não é gasto.
    before = g.rate(Gauge.LIT, false);
    is(!g.lit(80, 0, now += 1000) && !g.lit(79, 0, now += 60000) && !g.lit(60, 0, now += 60000) && !g.lit(59, 0, now += 3000), "contou um salto");
    is(g.rate(Gauge.LIT, false) == before, "o salto mudou a conta");
    // O escuro: de uma ponta à outra do descanso.
    is(!g.dark(50, 50, false, 60000) && !g.dark(50, 60, false, 9 * 3600000L), "contou um descanso curto, ou com a tomada");
    is(g.dark(50, 41, false, 6 * 3600000L) && g.dark(80, 78, true, 8 * 3600000L), "não contou a noite");
    is(near(g.rate(Gauge.DARK, false), 1.5f, .01f) && near(g.rate(Gauge.DARK, true), .25f, .01f), "a noite: " + g.rate(Gauge.DARK, false) + " e " + g.rate(Gauge.DARK, true));
    // Guardado e lido de novo, em qualquer idioma; e o que veio estragado começa do nada.
    java.util.Locale.setDefault(java.util.Locale.GERMANY);
    Gauge h = Gauge.from(g.toString());
    is(near(h.rate(Gauge.LIT, false), g.rate(Gauge.LIT, false), .01f) && near(h.rate(Gauge.DARK, true), .25f, .01f), "não voltou igual: " + g);
    for (String s : new String[] {null, "", "x", "1 2 3 4 5 6 7 x", "1 2 3"}) is(Gauge.from(s).rate(Gauge.LIT, false) < 0, "leu o que não era: " + s);
    // Uma bateria que envelhece: a conta acompanha o que ela gasta agora, e não o de antes.
    for (int i = 0; i < 12; i++) goes(g, 95, 20, 0, 180);
    is(near(g.rate(Gauge.LIT, false), 20, 1.5f), "ficou presa no passado: " + g.rate(Gauge.LIT, false));
    // Avisos ao acaso: nunca uma conta impossível.
    Random r = new Random(3);
    for (int i = 0; i < 200000; i++) {
      now += r.nextInt(90000);
      if (r.nextInt(9) == 0) g.dark(r.nextInt(101), r.nextInt(101), r.nextBoolean(), r.nextInt(40000000));
      else g.lit(r.nextInt(101), r.nextInt(3) - 1, now);
      for (int k : new int[] {Gauge.LIT, Gauge.DARK})
        for (boolean s : new boolean[] {false, true}) {
          float x = g.rate(k, s);
          is(x == -1 || x >= 0 && x <= 400, "conta impossível: " + x);
        }
    }
    System.out.println("medidor da bateria: certo, também com saltos, tomada, pouco uso e avisos ao acaso");
  }

  /** Gasta tantos por cento por hora, por tantos minutos, com um aviso do Android a cada dez segundos. */
  private static float goes(Gauge g, float level, float rate, int how, int minutes) {
    for (int i = 0; i < minutes * 6; i++) {
      now += 10000;
      level = Math.max(1, level - rate / 360);
      g.lit((int) Math.ceil(level), how, now);
    }
    return level;
  }

  private static boolean near(float x, float to, float by) {
    return Math.abs(x - to) <= by;
  }

  private static void is(boolean yes, String what) {
    if (!yes) throw new AssertionError(what);
  }
}
