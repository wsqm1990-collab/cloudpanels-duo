package os.cloudpanels.play;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** Os jogos dentro de outros arquivos, no computador, com a biblioteca de verdade. Uso: Caixas pasta-das-amostras ensaio.bin nomes.txt */
public class Caixas {
  private static int falhas, certos;
  private static Path t;

  static void ve(String nome, Object veio, Object devia) {
    boolean ok = String.valueOf(veio).equals(String.valueOf(devia));
    if (!ok) System.out.println("FALHA " + nome + "\n   veio  " + veio + "\n   devia " + devia);
    if (ok) certos++;
    else falhas++;
  }

  static String soma(File f) throws Exception {
    return soma(Files.readAllBytes(f.toPath()));
  }

  static String soma(byte[] b) throws Exception {
    StringBuilder s = new StringBuilder();
    for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x));
    return s.toString();
  }

  static List<String> pasta(File d) {
    List<String> l = new ArrayList<>();
    for (File f : d.listFiles()) if (!f.getName().equals(".de")) l.add(f.getName());
    Collections.sort(l);
    return l;
  }

  static File nova(String nome) throws IOException {
    File d = Files.createTempDirectory(t, nome).toFile();
    return d;
  }

  private static byte[] zip(Object... pares) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(o)) {
      for (int i = 0; i < pares.length; i += 2) {
        z.putNextEntry(new java.util.zip.ZipEntry((String) pares[i]));
        z.write((byte[]) pares[i + 1]);
      }
    }
    return o.toByteArray();
  }

  private static File grava(File d, String nome, byte[] b) throws IOException {
    File f = new File(d, nome);
    f.getParentFile().mkdirs();
    Files.write(f.toPath(), b);
    return f;
  }

  /** Um .7z feito pelo ensaio (sete.py), com estes arquivos. */
  private static File sete(File d, String nome, String metodo, Object... pares) throws Exception {
    File dentro = nova("dentro");
    List<String> c = new ArrayList<>(Arrays.asList("python3", System.getProperty("sete"), new File(d, nome).getPath(), metodo, "16"));
    for (int i = 0; i < pares.length; i += 2) c.add(grava(dentro, i + "", (byte[]) pares[i + 1]).getPath() + "=" + pares[i]);
    Process p = new ProcessBuilder(c).inheritIO().start();
    if (p.waitFor() != 0) throw new IOException("sete.py");
    return new File(d, nome);
  }

  /** Conta os pedidos, como se cada um atravessasse a internet. */
  private static Blocks longe(File f) {
    return new Blocks(new ArchiveIndex.Local(f));
  }

  private static byte[] cue(String nome) {
    return ("FILE \"" + nome + "\" BINARY\r\n  TRACK 01 MODE2/2352\r\n    INDEX 01 00:00:00\r\n").getBytes();
  }

  public static void main(String[] a) throws Exception {
    t = Files.createTempDirectory("caixas");
    Box.room = nova("sala");
    byte[] disco = Files.readAllBytes(Paths.get(a[1])), outro = disco.clone(), musica = new byte[2352 * 2200];
    outro[2352 * 1000 + 30] = 9;
    for (int i = 0; i < musica.length; i++) musica[i] = (byte) (i * 7);
    nomes(a[2]);
    antigas(new File(a[0]));
    abrir(disco);
    olhar(disco, musica);
    tirar(disco, outro, musica);
    procurar(disco, outro);
    try (java.util.stream.Stream<Path> s = Files.walk(t)) {
      s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
    }
    System.out.println("caixas: " + certos + " certos, " + falhas + " errados");
    System.exit(falhas == 0 ? 0 : 1);
  }

  // ---- Pelo nome -------------------------------------------------------------------------------------------

  private static void nomes(String tabela) throws Exception {
    String[] nivel = {"nada", "nao abre", "olhar", "parece", "jogo"};
    for (String l : Files.readAllLines(Paths.get(tabela))) {
      if (l.isEmpty() || l.startsWith("#")) continue;
      String[] q = l.split("\t");
      long n = q[1].endsWith("MB") ? Long.parseLong(q[1].replace("MB", "")) << 20 : Long.parseLong(q[1]);
      ve(q[0] + " em " + q[2], nivel[Hint.of(q[0], n, q[2])], q[3]);
      if (!q[3].equals("nada")) ve("fica guardado: " + q[0], Hint.kept(q[0], n), true);
    }
    ve("partes", Box.part("a.part01.rar") + " " + Box.part("a.part12.rar") + " " + Box.part("a.7z.003") + " " + Box.part("a.r00") + " " + Box.part("a.rar") + " " + Box.part("a.zip.010") + " " + Box.part("a.mp4.001"), "1 12 3 2 0 10 0");
    ve("inteiro", Box.whole("Jogo.part01.rar") + " " + Box.whole("Jogo.7z.003") + " " + Box.whole("Jogo.r05") + " " + Box.whole("Jogo.zip"), "Jogo.rar Jogo.7z Jogo.rar Jogo.zip");
    ve("sem o fim", Box.bare("Jogo (USA).part01.rar") + "|" + Box.bare("Jogo.7z.001") + "|" + Box.bare("Jogo.bin.ecm") + "|" + Box.bare("Dr. Jogo.cue") + "|" + Box.bare(".x"), "Jogo (USA)|Jogo|Jogo|Dr. Jogo|.x");
    ve("caixas", Box.is("a.part1.rar") + " " + Box.is("a.part2.rar") + " " + Box.is("a.7z.001") + " " + Box.is("a.r00") + " " + Box.is("a.7Z") + " " + Box.is("a.bin.ecm") + " " + Box.is("a.bin"), "true false true false true true false");
    for (String s : new String[] {"EBOOT", "game", "Jogo 1", "CD1", "disc 2", "SLUS_012.34", "SCUS-94900", "PSX", "Nova pasta", "12", "cd"}) ve("nada diz: " + s, Covers.poor(s), true);
    for (String s : new String[] {"Crash Bandicoot", "1943", "Tekken 3", "Game Over", "R4", "Discworld", "SLUS_012.34 Crash Bandicoot", "2048", "CDs do Crash"}) ve("diz: " + s, Covers.poor(s), false);
    ve("titulos", Hint.title("EBOOT.PBP", "MEGA / My MEGA / Jogos / Crash Bandicoot 2") + "|" + Hint.title("EBOOT.PBP", "MEGA / My MEGA / PSX") + "|" + Hint.title("Tomba! (USA).part1.rar", "MEGA / My MEGA") + "|" + Hint.title("EBOOT.PBP", "MEGA"), "Crash Bandicoot 2|Eboot|Tomba!|Eboot");
    ve("discos", Disc.number("FINAL_FANTASY_VII_CD2.bin") + " " + Disc.number("FF7 (Disc 3 of 3).7z") + " " + Disc.number("Jogo (Disc 2).part1.rar") + " " + Disc.number("Compact Disc.zip") + " " + Disc.number("ABCD2.bin"), "2 3 2 0 0");
    ve("o que e de um disco", Disc.far("a.ccd", 900) + " " + Disc.far("a.sbi", 104) + " " + Disc.far("a.bin.ecm", 30 << 20) + " " + Disc.far("a.txt.ecm", 30 << 20) + " " + Disc.far("a.mdf", 2448L * 90000) + " " + Disc.far("a.bin", 900L << 21), "true true true false true false");
  }

  // ---- As amostras de RAR ------------------------------------------------------------------------------------

  /** Cada arquivo de cada amostra, pelos dois caminhos: a biblioteca rápida, com a outra atrás dela. */
  private static void antigas(File d) throws Exception {
    Map<String, Map<String, String>> devia = new TreeMap<>();
    for (String l : Files.readAllLines(new File(d, "esperado.tsv").toPath())) {
      String[] q = l.split("\t");
      if (q.length < 4) continue;
      if (!devia.containsKey(q[0])) devia.put(q[0], new HashMap<>());
      devia.get(q[0]).put(q[1].replace('\\', '/'), q[3]);
    }
    for (String n : devia.keySet()) {
      File to = nova("rar");
      try (Box b = Box.open(new File(d, n))) {
        int bons = 0;
        for (Box.One o : b.all) {
          String s = devia.get(n).get(o.name);
          if (s == null) continue; // Um que foi feito para não abrir, ou um atalho.
          File f = new File(to, "x");
          b.out(Collections.singletonMap(o, f), null, 1);
          ve(n + ": " + o.name, soma(f), s);
          bons++;
        }
        ve(n + " tem arquivos certos", bons > 0 || n.contains("lowdist"), true);
      }
      Games.wipe(to);
    }
  }

  // ---- Abrir ---------------------------------------------------------------------------------------------------

  private static void abrir(byte[] disco) throws Exception {
    File d = nova("abrir");
    byte[] ecm = null;
    for (String m : new String[] {"lzma1", "lzma2", "copia"}) {
      File f = sete(d, m + ".7z", m, "Ação/leia.txt", "oi".getBytes(), "Ação/Jogo.bin", disco);
      try (Box b = Box.open(f)) {
        ve(m + ": nomes", b.all.get(0).name + "|" + b.all.get(1).name + "|" + b.all.get(1).size, "Ação/leia.txt|Ação/Jogo.bin|" + disco.length);
        ve(m + ": começo", soma(b.head(b.all.get(1), 5000)), soma(Arrays.copyOf(disco, 5000)));
        long[] ouviu = {0, 0};
        File to = new File(d, "saiu");
        b.out(Collections.singletonMap(b.all.get(1), to), (n, all) -> {
          ouviu[0] = n;
          ouviu[1] = all;
          return true;
        }, 77);
        ve(m + ": igual", soma(to), soma(disco));
        ve(m + ": conta quanto saiu", ouviu[0] > 1 << 20 && ouviu[1] == 77, true);
        to.delete();
        String parou = "nao";
        try {
          b.out(Collections.singletonMap(b.all.get(1), to), (n, all) -> false, 77);
        } catch (InterruptedIOException e) {
          parou = "sim";
        }
        ve(m + ": desistiu, e nada fica", parou + to.exists(), "simfalse");
      }
      // Um pedaço trocado: a lista continua inteira, e o que está dentro não.
      byte[] torto = Files.readAllBytes(f.toPath());
      torto[torto.length / 2] ^= 64;
      try (Box b = Box.open(grava(d, "torto-" + m + ".7z", torto))) {
        File to = new File(d, "saiu");
        int porque = 0;
        try {
          b.out(Collections.singletonMap(b.all.get(1), to), null, 0);
        } catch (Box.Shut e) {
          porque = e.why;
        }
        ve(m + ": estragado no meio", porque + " " + to.exists(), Crate.BROKEN + " false");
      }
    }
    // O nome não importa: o que está dentro diz.
    Files.copy(new File(d, "lzma2.7z").toPath(), new File(d, "trocado.zip").toPath());
    try (Box b = Box.open(new File(d, "trocado.zip"))) {
      ve("7z chamado zip", b.all.size(), 2);
    }
    // Em partes.
    byte[] inteiro = Files.readAllBytes(new File(d, "lzma2.7z").toPath());
    int um = inteiro.length / 3 + 1;
    for (int i = 0; i < 3; i++) grava(d, "partes/J.7z.00" + (i + 1), Arrays.copyOfRange(inteiro, i * um, Math.min(inteiro.length, (i + 1) * um)));
    try (Box b = Box.open(new File(d, "partes/J.7z.001"))) {
      File to = new File(d, "saiu");
      b.out(Collections.singletonMap(b.all.get(1), to), null, 0);
      ve("em partes", soma(to), soma(disco));
      to.delete();
    }
    new File(d, "partes/J.7z.002").delete();
    ve("falta uma parte", porque(new File(d, "partes/J.7z.001")), true);
    ve("com senha", motivo(sete(d, "senha.7z", "senha", "a.bin", new byte[100])), Crate.LOCKED);
    ve("cortado", motivo(grava(d, "cortado.7z", Arrays.copyOf(inteiro, inteiro.length / 2))) != 0, true);
    ve("não é nada disso", motivo(grava(d, "texto.rar", "isto não é um rar, é um texto".getBytes("UTF-8"))), Crate.BROKEN);
    ve("vazio", motivo(grava(d, "vazio.7z", new byte[0])), Crate.BROKEN);
    // O .ecm: sozinho, e dentro dos outros.
    File bin = new File(System.getProperty("misto"));
    byte[] misto = Files.readAllBytes(bin.toPath());
    ecm = Files.readAllBytes(new File(bin.getPath() + ".ecm").toPath());
    for (File f : new File[] {grava(d, "Jogo.bin.ecm", ecm), sete(d, "ecm.7z", "lzma2", "Jogo.bin.ecm", ecm), grava(d, "ecm.zip", zip("Jogo.bin.ecm", ecm))})
      try (Box b = Box.open(f)) {
        File to = new File(d, "saiu.bin");
        ve(f.getName() + ": o nome do disco", b.all.get(0).name, "Jogo.bin");
        ve(f.getName() + ": começo", soma(b.head(b.all.get(0), 200000)).equals(soma(Arrays.copyOf(misto, 200000))) || Arrays.equals(Arrays.copyOf(b.head(b.all.get(0), 200000), 150000), Arrays.copyOf(misto, 150000)), true);
        b.out(Collections.singletonMap(b.all.get(0), to), null, 0);
        ve(f.getName() + ": igual", soma(to), soma(misto));
        to.delete();
      }
    // O sólido e o de antes: a biblioteca antiga assume.
    File solido = new File(System.getProperty("solido"));
    try (Box b = Box.open(solido)) {
      File to = new File(d, "saiu");
      String lista = "";
      for (Box.One o : b.all) lista += o.name + " ";
      ve("rar sólido: lista", lista.contains("README.md"), true);
      Box.One xml = b.all.get(1);
      b.out(Collections.singletonMap(xml, to), null, 1);
      ve("rar sólido: a outra biblioteca", xml.name + " " + soma(to), "addon/addon.xml " + System.getProperty("xml"));
    }
    Games.wipe(d);
  }

  private static boolean porque(File f) {
    int m = motivo(f);
    return m == Crate.BROKEN || m == Crate.PARTS || m == Crate.STRANGE;
  }

  private static int motivo(File f) {
    try (Box b = Box.open(f)) {
      return 0;
    } catch (Box.Shut e) {
      return e.why;
    } catch (IOException e) {
      return -1;
    }
  }

  // ---- Olhar de longe -----------------------------------------------------------------------------------------------

  private static String olha(File f, String nome) throws IOException {
    Blocks b = longe(f);
    Peek p = Peek.in(b, nome);
    return (p.machine == null ? "-" : p.machine.id) + " " + p.games + "/" + p.discs + (p.pictures > 0 ? " figuras " + p.pictures : "") + (p.why != 0 ? " porque " + p.why : "") + (b.asked > 9 ? " PEDIDOS " + b.asked : "");
  }

  private static void olhar(byte[] disco, byte[] musica) throws Exception {
    File d = nova("olhar");
    byte[] nes = new byte[40976], md = new byte[131072], dois = disco.clone();
    byte[] linha = "BOOT2 = cdrom0:\\SLUS".getBytes(), sega = "SEGA MEGA DRIVE ".getBytes();
    System.arraycopy(linha, 0, dois, 2352 * 23 + 24, linha.length);
    System.arraycopy(sega, 0, md, 0x100, sega.length);
    ve("disco num 7z", olha(sete(d, "a.7z", "lzma2", "Crash.cue", cue("Crash.bin"), "Crash.bin", disco), "a.7z"), "ps1 1/1");
    ve("disco num zip", olha(grava(d, "a.zip", zip("x/Crash.bin", disco, "x/Crash.cue", cue("Crash.bin"))), "a.zip"), "ps1 1/1");
    ve("faixas de música", olha(sete(d, "b.7z", "lzma2", "V (Track 2).bin", musica, "V (Track 1).bin", disco), "b.7z"), "ps1 1/1");
    ve("três discos", olha(sete(d, "c.7z", "lzma2", "F (Disc 1).bin", disco, "F (Disc 2).bin", disco, "F (Disc 3).bin", disco), "c.7z"), "ps1 1/3");
    ve("dois jogos", olha(sete(d, "d.7z", "lzma2", "Crash.bin", disco, "Tekken.bin", disco), "d.7z"), "ps1 2/1");
    ve("discos em pastas", olha(grava(d, "e.zip", zip("CD1/game.bin", disco, "CD2/game.bin", disco)), "e.zip"), "ps1 1/2");
    ve("do segundo PlayStation", olha(grava(d, "f.zip", zip("God.iso", dois)), "f.zip"), "- 0/0 porque 21");
    ve("cartuchos", olha(grava(d, "g.zip", zip("a.nes", nes, "b.nes", nes, "leia.txt", nes)), "g.zip"), "nes 2/0");
    ve("de dois videogames", olha(grava(d, "h.zip", zip("a.nes", nes, "Sonic.bin", md)), "h.zip"), "- 2/0");
    ve("uma HQ", olha(grava(d, "i.zip", zip("1.jpg", nes, "2.jpg", nes, "3.jpg", nes)), "i.zip"), "- 0/0 figuras 3 porque 20");
    ve("solto", olha(grava(d, "j.bin", disco), "j.bin"), "ps1 1/1");
    ve("solto sem fim no nome", olha(grava(d, "Tekken 3", disco), "Tekken 3"), "ps1 1/1");
    ve("solto, de outro", olha(grava(d, "k.iso", dois), "k.iso"), "- 0/0 porque 21");
    ve("um .bin do Mega", olha(grava(d, "l.bin", md), "l.bin"), "md 1/0");
    ve("um .bin de nada", olha(grava(d, "m.bin", new byte[3 << 20]), "m.bin"), "- 0/0 porque 21");
    ve("ecm", olha(sete(d, "n.7z", "lzma2", "Jogo.bin.ecm", Files.readAllBytes(Paths.get(System.getProperty("misto") + ".ecm"))), "n.7z"), "ps1 1/1");
    ve("pbp", olha(new File(System.getProperty("misto")).toPath().resolveSibling("ensaio.pbp").toFile(), "EBOOT.PBP"), "ps1 1/1");
    ve("senha", olha0(sete(d, "o.7z", "senha", "a.bin", disco)), Crate.LOCKED);
    Games.wipe(d);
  }

  private static int olha0(File f) throws IOException {
    try {
      Peek.in(longe(f), f.getName());
      return 0;
    } catch (Box.Shut e) {
      return e.why;
    }
  }

  // ---- Tirar, e que nome fica ------------------------------------------------------------------------------------------

  private static String tira(File caixa, String titulo) throws Exception {
    File dir = nova("ps1");
    try (Box b = Box.open(caixa)) {
      Zips.discs(b, dir, titulo, null, new long[1], 1);
    }
    return jogos(dir);
  }

  /** Os arquivos da pasta, e os jogos que eles fazem. */
  private static String jogos(File dir) throws Exception {
    StringBuilder s = new StringBuilder(pasta(dir).toString());
    File[] todos = dir.listFiles();
    Arrays.sort(todos);
    for (Game g : Finder.discs(todos, new HashSet<String>())) {
      s.append(" -> ").append(g.title).append(" x").append(g.discs == null ? 1 : g.discs.length);
      for (String p : g.discs == null ? new String[] {g.path} : g.discs) if (p.endsWith(".cue")) for (String c : Disc.called(new File(p))) if (!new File(dir, c).isFile()) s.append(" FALTA ").append(c);
    }
    return s.toString();
  }

  private static void tirar(byte[] disco, byte[] outro, byte[] musica) throws Exception {
    File d = nova("tirar");
    ve("nomes bons ficam", tira(sete(d, "a.7z", "lzma2", "Crash Bandicoot (USA).cue", cue("Crash Bandicoot (USA).bin"), "Crash Bandicoot (USA).bin", disco), "qualquer"), "[Crash Bandicoot (USA).bin, Crash Bandicoot (USA).cue] -> Crash Bandicoot x1");
    ve("nomes que nada dizem", tira(sete(d, "b.7z", "lzma2", "game.cue", cue("GAME.BIN"), "game.bin", disco), "Crash Bandicoot (USA)"), "[Crash Bandicoot (USA).bin, Crash Bandicoot (USA).cue] -> Crash Bandicoot x1");
    ve("o cue chama outro nome", tira(grava(d, "c.zip", zip("SLUS_012.34.cue", cue("C:\\x\\imagem.bin"), "SLUS_012.34.bin", disco)), "Tomba"), "[Tomba.bin, Tomba.cue] -> Tomba x1");
    ve("faixas", tira(grava(d, "d.zip", zip("game.cue", "FILE \"game (Track 1).bin\" BINARY\n TRACK 01 MODE2/2352\nFILE \"game (Track 2).bin\" BINARY\n TRACK 02 AUDIO\n".getBytes(), "game (Track 1).bin", disco, "game (Track 2).bin", musica)), "Vib"), "[Vib (Track 02).bin, Vib.bin, Vib.cue] -> Vib x1");
    ve("discos em pastas", tira(grava(d, "e.zip", zip("FF/CD1/game.bin", disco, "FF/CD1/game.cue", cue("game.bin"), "FF/CD2/game.bin", outro, "FF/CD2/game.cue", cue("game.bin"))), "Final Fantasy VII (USA)"), "[Final Fantasy VII (USA) (Disc 1).bin, Final Fantasy VII (USA) (Disc 1).cue, Final Fantasy VII (USA) (Disc 2).bin, Final Fantasy VII (USA) (Disc 2).cue] -> Final Fantasy VII x2");
    ve("um pacote de jogos", tira(grava(d, "f.zip", zip("Crash/game.bin", disco, "Tekken 3/game.bin", outro)), "Pacote"), "[Crash.bin, Tekken 3.bin] -> Crash x1 -> Tekken 3 x1");
    ve("ecm", tira(sete(d, "g.7z", "lzma2", "Tomba.bin.ecm", Files.readAllBytes(Paths.get(System.getProperty("misto") + ".ecm")), "Tomba.cue", cue("Tomba.bin")), "x"), "[Tomba.bin, Tomba.cue] -> Tomba x1");
    // Cada disco na sua caixa, com o mesmo nome dentro.
    File dir = nova("ps1");
    for (int i = 1; i < 4; i++)
      try (Box b = Box.open(sete(d, "h" + i + ".7z", "lzma2", "disc.cue", cue("disc.bin"), "disc.bin", i == 1 ? disco : outro))) {
        Zips.discs(b, dir, "Parasite Eve (USA) (Disc " + i + ")", null, new long[1], 1);
      }
    ve("cada disco na sua caixa", jogos(dir), "[Parasite Eve (USA) (Disc 1).bin, Parasite Eve (USA) (Disc 1).cue, Parasite Eve (USA) (Disc 2).bin, Parasite Eve (USA) (Disc 2).cue, Parasite Eve (USA) (Disc 3).bin, Parasite Eve (USA) (Disc 3).cue] -> Parasite Eve x3");
    // O que anda junto continua junto.
    ve("mdf e mds", tira(grava(d, "i.zip", zip("image.mdf", disco, "image.mds", new byte[600], "image.sbi", new byte[20])), "Medievil"), "[Medievil.mdf, Medievil.mds, Medievil.sbi] -> Medievil x1");
    File casa = nova("casa");
    byte[] nes = new byte[40976], outroNes = nes.clone();
    outroNes[99] = 1;
    try (Box b = Box.open(grava(d, "j.zip", zip("a/Mario.nes", nes, "b/Mario.nes", nes, "Sonic.nes", outroNes, "leia.txt", nes)))) {
      List<Game> l = Zips.cartridges(b, casa, null, 1);
      ve("cartuchos", l.size() + " " + pasta(new File(casa, "nes")), "3 [Mario [2].nes, Mario.nes, Sonic.nes]");
    }
    ve("nomes para o cartão", Zips.clean("Um: jogo? \"bom\".bin") + "|" + Zips.clean("...") + "|" + Zips.clean("fim. ."), "Um jogo bom .bin|_|fim");
    Games.wipe(d);
  }

  // ---- No cartão -----------------------------------------------------------------------------------------------------

  private static void procurar(byte[] disco, byte[] outro) throws Exception {
    File d = nova("cartao"), jogos = new File(d, "Jogos");
    android.content.Context c = new android.content.Context(nova("app"));
    byte[] nes = new byte[40976];
    new Random(1).nextBytes(nes);
    jogos.mkdirs();
    sete(jogos, "Crash Bandicoot (USA).7z", "lzma2", "game.cue", cue("game.bin"), "game.bin", disco);
    sete(jogos, "Pacote.7z", "lzma2", "Mario.nes", nes, "Luigi.nes", Arrays.copyOf(nes, 24592));
    for (int i = 1; i < 3; i++) sete(jogos, "Duplo (Disc " + i + ").7z", "lzma2", "d.bin", i == 1 ? disco : outro);
    grava(jogos, "Medo/EBOOT.PBP", Files.readAllBytes(Paths.get(System.getProperty("misto")).resolveSibling("ensaio.pbp")));
    grava(jogos, "Leve.bin.ecm", Files.readAllBytes(Paths.get(System.getProperty("misto") + ".ecm")));
    grava(jogos, "Leve.cue", cue("Leve.bin"));
    grava(jogos, "HQ.zip", zip("1.jpg", nes, "2.jpg", nes));
    byte[] sete = Files.readAllBytes(sete(d, "p.7z", "lzma2", "P.bin", disco).toPath());
    grava(jogos, "Partido.7z.001", Arrays.copyOf(sete, 3000));
    grava(jogos, "Partido.7z.002", Arrays.copyOfRange(sete, 3000, sete.length));
    Map<String, Game> l = new TreeMap<>();
    for (Game g : new Finder(c).in(d)) l.put(g.title, g);
    ve("no cartão", l.keySet(), "[Crash Bandicoot, Duplo, Leve, Luigi, Mario, Medo, P]");
    for (String n : new String[] {"Crash Bandicoot", "Duplo", "Leve", "P"}) {
      Game g = l.get(n);
      File f = g.file(c, null);
      ve(n + ": abre", f.isFile() && (f.getName().endsWith("m3u") || f.getName().endsWith("cue") || Disc.ours(f)), true);
      ve(n + ": da segunda vez já está", Zips.had(c, g), f);
    }
    ve("dois discos numa lista", new String(Files.readAllBytes(l.get("Duplo").file(c, null).toPath())).trim().split("\n").length, 2);
    ve("cartucho num 7z", soma(l.get("Mario").file(c)), soma(nes));
    Games.wipe(d);
  }
}
