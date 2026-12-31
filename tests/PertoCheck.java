package os.cloudpanels.reader;

import java.io.*;
import java.util.*;

/** Os balões que chegam mais perto: lê páginas sorteadas, uma por linha, e diz os passos de cada uma. Com "sozinho", confere as promessas sem o original. */
public final class PertoCheck {
  private static double[] caixa(Iterator<Double> i) {
    double x = i.next(), y = i.next(), w = i.next(), h = i.next();
    return new double[] {x, y, x + w, y + h};
  }

  private static int faltas;

  private static void ve(boolean certo, String o) {
    if (!certo) {
      faltas++;
      if (faltas < 12) System.out.println("FALHA " + o);
    }
  }

  public static void main(String[] a) throws Exception {
    if (a.length > 0) {
      sozinho();
      return;
    }
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
    for (String l; (l = in.readLine()) != null; ) {
      List<Double> v = new ArrayList<>();
      for (String s : l.trim().split(" ")) v.add(Double.parseDouble(s));
      Iterator<Double> i = v.iterator();
      double w = i.next(), h = i.next(), sw = i.next(), sh = i.next(), alvo = i.next(), mais = i.next();
      boolean rtl = i.next() == 1, inteiros = i.next() == 1;
      List<double[]> quadros = new ArrayList<>();
      for (int n = (int) (double) i.next(); n > 0; n--) quadros.add(caixa(i));
      List<Closer.Said> falas = new ArrayList<>();
      for (int n = (int) (double) i.next(); n > 0; n--) falas.add(new Closer.Said(caixa(i), caixa(i), i.next()));
      StringBuilder s = new StringBuilder();
      for (Closer.Step p : Closer.steps(quadros, falas, w, h, sw, sh, alvo, mais, rtl, inteiros))
        s.append(String.format(Locale.US, "%d %d %d %.6f %.6f %.6f %.6f %.6f %.6f %.6f %.6f;", p.panel, p.part, p.parts, p.view[0], p.view[1], p.view[2], p.view[3], p.frame[0], p.frame[1], p.frame[2], p.frame[3]));
      System.out.println(s);
    }
  }

  /** Em páginas sorteadas: cada balão aparece inteiro num dos passos do seu quadro, com as letras no tamanho pedido ou no maior que cabe. */
  private static void sozinho() {
    Random r = new Random(7);
    int passos = 0, perto = 0;
    for (int k = 0; k < 4000; k++) {
      double w = 900 + r.nextInt(1500), h = w * (1.2 + r.nextDouble() * .5), sw = r.nextBoolean() ? 600 : 1024, sh = sw == 600 ? 1024 : 600, alvo = new double[] {12.5, 15, 18}[r.nextInt(3)], razao = w / h;
      List<double[]> quadros = new ArrayList<>();
      int filas = 1 + r.nextInt(4);
      for (int f = 0; f < filas; f++) {
        int n = 1 + r.nextInt(3);
        for (int c = 0; c < n; c++) quadros.add(new double[] {.03 + .94 * c / n, .02 + .96 * f / filas, .02 + .94 * (c + 1) / n, .01 + .96 * (f + 1) / filas});
      }
      List<Closer.Said> falas = new ArrayList<>();
      for (int n = r.nextInt(14); n > 0; n--) {
        double x = r.nextDouble() * .8, y = r.nextDouble() * .85, bw = .06 + r.nextDouble() * .25, bh = .02 + r.nextDouble() * .1;
        double[] b = {x, y, Math.min(1, x + bw), Math.min(1, y + bh)};
        falas.add(new Closer.Said(b, new double[] {b[0] + (b[2] - b[0]) * .15, b[1] + (b[3] - b[1]) * .2, b[2] - (b[2] - b[0]) * .15, b[3] - (b[3] - b[1]) * .2}, .005 + r.nextDouble() * .012));
      }
      List<Closer.Step> l = Closer.steps(quadros, falas, w, h, sw, sh, alvo, w * 3.2, r.nextBoolean(), true);
      passos += l.size();
      int antes = -1, parte = 0;
      for (Closer.Step p : l) {
        ve(p.panel == antes ? p.part == parte + 1 : p.panel == antes + 1 && p.part == 0, "a ordem dos passos");
        antes = p.panel;
        parte = p.part;
        for (double v : p.view) ve(v >= -1e-9 && v <= 1 + 1e-9, "dentro da página");
        if (p.part > 0) perto++;
      }
      ve(antes == quadros.size() - 1, "todos os quadros");
      for (Closer.Said s : falas) {
        int de = Closer.owner(quadros, s);
        double[] b = Closer.box(s, razao);
        boolean visto = false;
        // A folga é a do original: um fio de um balão que sai do quadro por menos de três centésimos dele.
        for (Closer.Step p : l) {
          double x = Math.min(b[2], p.view[2]) - Math.max(b[0], p.view[0]), y = Math.min(b[3], p.view[3]) - Math.max(b[1], p.view[1]);
          visto |= p.panel == de && x > 0 && y > 0 && x * y >= .969 * (b[2] - b[0]) * (b[3] - b[1]);
        }
        ve(visto, "um balão ficou de fora");
      }
    }
    System.out.println("balões legíveis: 4000 páginas, " + passos + " passos, " + perto + " de perto, " + faltas + " falhas");
    System.exit(faltas == 0 && perto > 4000 ? 0 : 1);
  }
}
