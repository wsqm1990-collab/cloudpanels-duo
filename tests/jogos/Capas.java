package os.cloudpanels.play;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** A capa de cada jogo: pelos nomes que os arquivos costumam ter, e pelo número do arquivo. */
public class Capas {
  private static final Map<String, Covers> abertas = new HashMap<>();

  static Covers abre(String q) throws IOException {
    Covers c = abertas.get(q);
    if (c == null) abertas.put(q, c = new Covers(new FileInputStream("assets/capas/" + q + ".txt"), new FileInputStream("assets/capas/" + q + ".bin")));
    return c;
  }

  static void igual(Object era, Object veio, String o) {
    if (!Objects.equals(era, veio)) throw new AssertionError(o + ": " + veio + ", e era para ser " + era);
  }

  public static void main(String[] a) throws Exception {
    int certos = 0, erros = 0;
    for (String l : Files.readAllLines(Paths.get(a[0]), StandardCharsets.UTF_8)) {
      if (l.isEmpty() || l.startsWith("#")) continue;
      String[] p = l.split("\\|");
      Covers.Found f = abre(p[0]).named(p[1], 6);
      String v = f.sure ? f.names.get(0) : "-";
      if (v.equals(p[2])) certos++;
      else {
        erros++;
        System.out.println(l + "   veio: " + v + " " + f.names);
      }
    }
    if (erros > 0) throw new AssertionError(erros + " nomes com a capa errada");
    // O que se oferece para ele escolher tem de lembrar o nome, e não só o número.
    igual(0, abre("md").named("Ralph 4.md", 6).names.size(), "parecidos com Ralph 4");
    if (abre("snes").named("Donkey Kong 2.smc", 6).names.size() < 3) throw new AssertionError("poucos parecidos com Donkey Kong 2");
    // Pelo número: um jogo livre que está na lista, com um nome que nada diz; e um que não está.
    byte[] b = Files.readAllBytes(Paths.get("assets/jogos/old-towers.md"));
    igual("Old Towers (World)", abre("md").known(soma(b)), "pelo número");
    igual(null, abre("md").known(12345), "um número qualquer");
    // As capas dos jogos livres que o app sabe de cor têm de estar na lista.
    for (String[] o : Covers.OURS) {
      boolean tem = false;
      for (String l : Files.readAllLines(Paths.get("assets/capas/" + Machine.named(o[0]).id + ".txt"), StandardCharsets.UTF_8)) {
        String[] x = l.split("\t");
        for (int i = 1; i < x.length; i++) tem |= (x[0] + " " + x[i]).equals(o[1]);
      }
      if (!tem) throw new AssertionError("não está na coleção: " + o[1]);
    }
    System.out.println("capas: " + certos + " nomes certos");
  }

  private static int soma(byte[] b) {
    java.util.zip.CRC32 c = new java.util.zip.CRC32();
    c.update(b);
    return (int) c.getValue();
  }
}
