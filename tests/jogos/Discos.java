package os.cloudpanels.play;

import java.io.*;
import java.nio.file.*;
import java.util.*;

/** Os jogos em disco, pelos arquivos de uma pasta: quais são, de quantos discos, e o que é parte de outro. Uso: Discos ensaio.bin */
public class Discos {
  private static int falhas;

  private static void ve(String nome, Object veio, Object devia) {
    boolean ok = String.valueOf(veio).equals(String.valueOf(devia));
    System.out.println((ok ? "ok    " : "FALHA ") + nome + (ok ? "" : "\n   veio  " + veio + "\n   devia " + devia));
    if (!ok) falhas++;
  }

  private static void escreve(Path d, String nome, String texto) throws IOException {
    Files.write(d.resolve(nome), texto.getBytes("UTF-8"));
  }

  public static void main(String[] a) throws Exception {
    byte[] disco = Arrays.copyOf(Files.readAllBytes(Paths.get(a[0])), 2352 * 600), outro = new byte[2352 * 600], dois = disco.clone(), linha = "BOOT2 = cdrom0:\\SLUS".getBytes();
    System.arraycopy(linha, 0, dois, 2352 * 23 + 24, linha.length);
    Path d = Files.createTempDirectory("discos");
    for (String n : new String[] {"Saga (USA) (Disc 1).bin", "Saga (USA) (Disc 2).bin", "Saga (USA) (Disc 3).bin", "Luta 3 (USA) (Track 1).bin", "solto.img", "Sombra (Disc 1).bin", "Sombra (Disc 2).bin", "salto.iso"}) Files.write(d.resolve(n), disco);
    Files.write(d.resolve("Luta 3 (USA) (Track 2).bin"), outro);
    Files.write(d.resolve("copia.bin"), outro);
    Files.write(d.resolve("do segundo.bin"), dois);
    for (int i = 1; i < 4; i++) escreve(d, "Saga (USA) (Disc " + i + ").cue", "FILE \"Saga (USA) (Disc " + i + ").bin\" BINARY\r\n  TRACK 01 MODE2/2352\r\n");
    escreve(d, "Luta 3 (USA).cue", "FILE \"Luta 3 (USA) (Track 1).bin\" BINARY\r\nTRACK 01 MODE2/2352\nFILE \"Luta 3 (USA) (Track 2).bin\" BINARY\nTRACK 02 AUDIO\n");
    escreve(d, "sem o arquivo.cue", "FILE \"nada.bin\" BINARY\n");
    escreve(d, "leia.txt", "x");
    Set<String> partes = new HashSet<>();
    List<String> l = new ArrayList<>();
    for (Disc.Pack p : Disc.in(d.toFile().listFiles(), partes)) l.add(p.discs.get(0).getName() + " x" + p.discs.size());
    Collections.sort(l);
    ve("numa pasta", l, "[Luta 3 (USA).cue x1, Saga (USA) (Disc 1).cue x3, Sombra (Disc 1).bin x2, salto.iso x1, solto.img x1]");
    ve("a faixa de musica nao e um jogo", partes.contains("luta 3 (usa) (track 2).bin"), true);
    ve("o que nao e disco fica para os outros", partes.contains("copia.bin"), false);
    ve("tudo o que e de um jogo", Disc.files(d + "/Luta 3 (USA).cue").size(), 3);
    ve("numeros", Disc.number("Jogo (Disc 2).cue") + " " + Disc.number("Jogo CD1.bin") + " " + Disc.number("Jogo (Disco 3 de 4).bin") + " " + Disc.number("Compact Discover.bin") + " " + Disc.number("Volante 2 (CD2).chd") + " " + Disc.number("Volante 2.chd"), "2 1 3 0 2 0");
    ve("nomes do conjunto", Disc.set("Luta 3 (USA) (Track 01).bin") + "|" + Disc.set("Luta 3 (USA).cue") + "|" + Disc.set("Saga (Disc 2) (Track 1).bin") + "|" + Disc.set("Volante 2 CD1.cue"), "Luta 3 (USA)|Luta 3 (USA)|Saga|Volante 2");
    ve("de longe", Disc.far("a.cue", 80) + " " + Disc.far("a.bin", 2352L * 200000) + " " + Disc.far("a.bin", 524288) + " " + Disc.far("programa.bin", 9000001) + " " + Disc.far("x.chd", 300000001) + " " + Disc.far("filme.iso", 2048L * 2000000), "true true false false true false");
    ve("a faixa do jogo", Disc.first("x (Track 1).bin") + " " + Disc.first("x (Track 02).bin") + " " + Disc.first("x.bin") + " " + Disc.first("x.cue"), "true false true false");
    // Os mesmos discos de outros jeitos: só os dados, e dois num arquivo só.
    for (String e : new String[] {"iso", "pbp"}) ve("." + e, Disc.ours(new File(a[0].replaceAll("bin$", e))), true);
    try (java.util.stream.Stream<Path> s = Files.walk(d)) {
      s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
    }
    System.exit(falhas == 0 ? 0 : 1);
  }
}
