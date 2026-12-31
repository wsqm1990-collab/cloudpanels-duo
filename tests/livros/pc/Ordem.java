package os.cloudpanels.books;

import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** A ordem da estante: a mesma de quem arrumasse tudo de novo a cada vez, e que nunca se contradiz. */
public final class Ordem {
  private static int certos, falhas;

  private static void ok(boolean sim, String o) {
    if (sim) certos++;
    else if (++falhas < 40) System.out.println("FALHA " + o);
  }

  private static final class Um {
    String nome;
    boolean lido;
    long hora;
  }

  private static String nome(Random r) {
    String[] p = "o a de do casa rio mar sol lua 1 2 10 100 noite dia vento Águas último Ílhavo Zé ano 007 & - (2)".split(" ");
    StringBuilder s = new StringBuilder();
    for (int i = 0, n = 1 + r.nextInt(4); i < n; i++) s.append(i > 0 ? " " : "").append(p[r.nextInt(p.length)]);
    return s.toString();
  }

  private static boolean emOrdem(List<Um> l) {
    for (int i = 1; i < l.size(); i++) if (ArchiveIndex.order(l.get(i - 1).nome, l.get(i).nome) > 0) return false;
    return true;
  }

  public static void main(String[] a) {
    int rodadas = a.length > 0 ? Integer.parseInt(a[0]) : 400;
    Random r = new Random(5);
    for (int q = 0; q < rodadas; q++) {
      Row<Um> row = new Row<>(u -> u.nome);
      List<Um> todos = new ArrayList<>();
      int passos = 1 + r.nextInt(12);
      for (int p = 0; p < passos; p++) {
        int novos = r.nextInt(r.nextInt(4) == 0 ? 300 : 12);
        List<Um> l = new ArrayList<>();
        for (int i = 0; i < novos; i++) {
          Um u = new Um();
          u.nome = nome(r);
          l.add(u);
        }
        todos.addAll(l);
        if (r.nextBoolean()) row.come(Row.sort(l, u -> u.nome));
        else for (Um u : l) row.comes(u);
        for (int i = 0, n = todos.isEmpty() ? 0 : r.nextInt(r.nextInt(5) == 0 ? 120 : 6); i < n; i++) todos.get(r.nextInt(todos.size())).nome = nome(r);
        List<Um> tem = row.all();
        ok(tem.size() == todos.size() && new HashSet<>(tem).equals(new HashSet<>(todos)), "não são os mesmos: " + tem.size() + " de " + todos.size());
        ok(emOrdem(tem), "fora de ordem, com " + tem.size());
      }
    }
    // Os últimos primeiro: com horas muito juntas umas das outras, que é quando uma comparação ingênua se contradiz.
    for (int q = 0; q < rodadas * 5; q++) {
      int n = r.nextInt(q % 9 == 0 ? 900 : 90);
      List<Um> l = new ArrayList<>();
      long hora = 1700000000000L;
      for (int i = 0; i < n; i++) {
        Um u = new Um();
        u.nome = nome(r);
        u.lido = r.nextInt(6) == 0;
        u.hora = hora += r.nextInt(4) == 0 ? 0 : r.nextInt(r.nextInt(5) == 0 ? 400000 : 70000);
        l.add(u);
      }
      Collections.shuffle(l, r);
      Collections.sort(l, (x, y) -> ArchiveIndex.order(x.nome, y.nome));
      long[] quando = new long[n];
      boolean[] so = new boolean[n];
      for (int i = 0; i < n; i++) {
        quando[i] = l.get(i).hora;
        so[i] = l.get(i).lido;
      }
      List<Um> tem = Row.late(l, quando, so);
      ok(tem.size() == n && new HashSet<>(tem).equals(new HashSet<>(l)), "sumiu algum dos últimos");
      long antes = Long.MAX_VALUE;
      for (Um u : tem)
        if (u.lido) {
          ok(u.hora <= antes, "os lidos não estão pela hora");
          antes = u.hora;
        }
      // Os outros: de um grupo para o seguinte sempre há mais de um minuto, e dentro dele é pelo nome.
      Um x = null;
      long menor = 0;
      for (Um u : tem) {
        if (u.lido) continue;
        if (x != null) ok(u.hora < menor || ArchiveIndex.order(x.nome, u.nome) <= 0, "dentro do grupo, " + x.nome + " antes de " + u.nome);
        menor = x == null || u.hora < menor - 60000 ? u.hora : Math.min(menor, u.hora);
        x = u;
      }
    }
    // Quanto custa, com cinco mil.
    List<Um> l = new ArrayList<>();
    for (int i = 0; i < 5000; i++) {
      Um u = new Um();
      u.nome = nome(r) + " " + nome(r);
      l.add(u);
    }
    Row<Um> row = new Row<>(u -> u.nome);
    long t0 = System.nanoTime();
    row.come(Row.sort(l, u -> u.nome));
    long t1 = System.nanoTime();
    for (int i = 0; i < 50; i++) {
      l.get(r.nextInt(l.size())).nome = nome(r);
      row.all();
    }
    long t2 = System.nanoTime();
    ok(emOrdem(row.all()), "fora de ordem no fim");
    System.out.printf("ordem: 5000 em %.1f ms; depois de mudar um, %.2f ms%n", (t1 - t0) / 1e6, (t2 - t1) / 50e6);
    System.out.println(certos + " certos, " + falhas + " falhas");
    if (falhas > 0) System.exit(1);
  }
}
