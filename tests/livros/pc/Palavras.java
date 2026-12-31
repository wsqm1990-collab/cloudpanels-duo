package os.cloudpanels.books;

import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** O dicionário: abre inteiro, acha a palavra como ela está no livro, e um arquivo estragado não derruba nada. */
public final class Palavras {
  private static int certos, falhas;

  private static void ok(boolean sim, String o) {
    if (sim) certos++;
    else if (++falhas < 40) System.out.println("FALHA " + o);
  }

  private static Lexicon abre(final byte[] b) throws IOException {
    return new Lexicon(new Lexicon.Source() {
      public byte[] read(int at, int n) throws IOException {
        if (at < 0 || n < 0 || at + (long) n > b.length) throw new EOFException();
        return Arrays.copyOfRange(b, at, at + n);
      }

      public void close() {}
    });
  }

  /** Como está no livro, e a palavra que tem de aparecer primeiro; depois de uma barra, as que têm de aparecer em algum lugar. */
  private static final String CASOS =
      "recitando-me recitar, fechei fechar, corações coração, era ser/era, está estar, esta esta/este, são ser/são, olhos olho, denunciara denunciar, tirá-los tirar, sigo /seguir, homens homem, Agregado agregado, "
      + "amáveis amável, pequenininho pequenino, rapidamente rapidamente, versos verso, disse-me dizer, foi ser/ir, mulheres mulher, cansado cansado/cansar, via via/ver, lojas loja, guarda-chuvas guarda-chuva, sentamo-nos sentar, "
      + "amá-la-ei amar, pés pé, vós vós, avós /avô, maçãs maçã, fiz fazer, ouço ouvir, caiu cair, caía cair, paisagem paisagem, dados dar/dado, todas /todo, certas /certo, quis querer, cristã /cristão, espanhola espanhol, "
      + "podia poder, reveste /revestir, vítimas vítima, mas mas, más má, construído construir, destrói destruir, proíbe proibir, saúda saudar, males mal, cônsules cônsul, fiéis fiel, lençóis lençol, fáceis fácil, "
      + "cafezinho café, idéias ideia, raízes raiz, gases gás, países país, meses mês, vôo voo, freqüente frequente, lingüiça linguiça, trouxeram trazer, pusesse pôr, mantinha /manter, propôs propor, conheço conhecer, "
      + "durmo dormir, sentia sentir, vestiu vestir, perco perder, peço pedir, odeio odiar, passeia passear, conduz conduzir, jaz jazer, haveria haver, teriam ter, sermos ser, belíssima /belo, amiguinho /amigo, barquinhos barquinho, "
      + "alemães alemão, cães cão, mãos mão, azuis azul, anzóis anzol, funis funil, jovens jovem, viagens viagem, luzes luz, gatos gato, escrito escrito/escrever, descrita descrever, efetua efetuar, morais moral, trocar trocar, troçava troçar, trocava trocar, caçou caçar, conheça conhecer, anos ano, mais mais, cruéis cruel, atrevia-se atrever-se, queixou queixar-se, arrependido arrependido, curiosas /curioso, curou curar, daquelas daquela, adiantemos adiantar, aberta /abrir, morto morto/morrer, saudade saudade, sorumbático sorumbático, alcunha alcunha, casmurro casmurro";

  public static void main(String[] a) throws Exception {
    byte[] b = Files.readAllBytes(new File(a[0]).toPath());
    Lexicon x = abre(b);
    long t = System.nanoTime();
    int n = 0;
    for (String c : CASOS.split(", ")) {
      String w = c.substring(0, c.indexOf(' ')), r = c.substring(w.length() + 1);
      String[] p = r.split("/", -1);
      List<Lexicon.Entry> l = x.find(w);
      n++;
      ok(!l.isEmpty(), w + ": nada");
      if (l.isEmpty()) continue;
      Set<String> tem = new LinkedHashSet<>();
      for (Lexicon.Entry e : l) {
        tem.add(e.word);
        ok(!e.senses.isEmpty() && e.senses.get(0).says[0].length() > 1, w + ": sem significado");
      }
      if (!p[0].isEmpty() && p.length < 2 || p.length > 1 && !p[0].isEmpty()) ok(l.get(0).word.equals(p[0]), w + ": primeiro veio " + tem);
      for (int i = 1; i < p.length; i++) if (!p[i].isEmpty()) ok(tem.contains(p[i]), w + ": sem " + p[i] + ", só " + tem);
      ok(l.size() <= 12, w + ": " + l.size());
    }
    long media = (System.nanoTime() - t) / 1000 / n;
    // O que vem antes diz se é o que se faz ou uma coisa.
    for (String c : "se casa casar, a casa casa, a era era, que era ser, não falta faltar, uma falta falta, ele canta cantar, no canto canto, eu canto cantar, a pena pena, o olhar olhar, me conta contar, uma conta conta".split(", ")) {
      String[] p = c.split(" ");
      ok(x.find(p[1], p[0]).get(0).word.equals(p[2]), c + ": veio " + x.find(p[1], p[0]).get(0).word);
    }
    for (String w : new String[] {"", " ", "—", "xyzzy", "123", "'", "-", "a-", "çççç", "não me esqueças", "\u00ad", "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"}) ok(x.find(w).size() < 7, "«" + w + "»");
    for (Lexicon.Entry e : x.find("trocar")) ok(!e.word.equals("troçar"), "trocar levou a troçar");
    ok(x.find("«Dom»").get(0).word.equals("dom"), "com aspas em volta");
    ok(x.find("den\u00adúncia,").get(0).word.equals("denúncia"), "com um hífen que não se vê");
    // Todas as palavras, uma por uma: em ordem, sem repetir, e cada uma com o que dizer.
    Set<String> chaves = new HashSet<>();
    int entradas = 0;
    String antes = "";
    for (String k : x.keys()) {
      ok(k.compareTo(antes) > 0, "fora de ordem: " + antes + " e " + k);
      antes = k;
      chaves.add(k);
      ok(k.equals(Find.fold(k)), "com acento: " + k);
    }
    int i = 0;
    for (String k : chaves) {
      if (i++ % 7 != 0) continue;
      List<Lexicon.Entry> l = x.of(k);
      ok(!l.isEmpty(), "não abre: " + k);
      for (Lexicon.Entry e : l) {
        entradas++;
        String w0 = Find.fold(e.word);
        ok(w0.equals(k) || w0.equals(k + "-se"), k + " diz " + e.word);
        for (Lexicon.Sense s : e.senses) for (String d : s.says) ok(d.length() > 0 && d.indexOf('\u0004') < 0, k + ": " + d);
      }
    }
    ok(chaves.size() > 100000, "só " + chaves.size() + " palavras");
    // Estragado: uma palavra que não vem, e nunca uma queda.
    Random acaso = new Random(11);
    int recusou = 0;
    String[] w = CASOS.split(", ");
    for (int r = 0; r < 400; r++) {
      byte[] m = r % 4 == 0 ? Arrays.copyOf(b, acaso.nextInt(b.length)) : b.clone();
      if (m.length > 0) for (int q = 0, z = 1 + acaso.nextInt(30); q < z; q++) m[acaso.nextInt(r % 2 == 0 ? Math.min(m.length, 9000) : m.length)] = (byte) acaso.nextInt(256);
      try {
        Lexicon y = abre(m);
        for (int q = 0; q < 12; q++) y.find(w[acaso.nextInt(w.length)].split(" ")[0]);
      } catch (IOException e) {
        recusou++;
      } catch (Throwable e) {
        ok(false, "estragado: " + e);
      }
      certos++;
    }
    System.out.printf("dicionário: %d palavras, %d vistas por inteiro, %d µs por procura, %d estragados recusados%n", chaves.size(), entradas, media, recusou);
    System.out.println(certos + " certos, " + falhas + " falhas");
    if (falhas > 0) System.exit(1);
  }
}
