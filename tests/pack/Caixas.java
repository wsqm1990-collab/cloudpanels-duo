package os.cloudpanels.play;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** Os jogos dentro de outros arquivos, no computador, com a biblioteca de verdade. Uso: Caixas pasta-das-amostras nomes.txt */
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

  /** Um cartucho que não existe: a metade sorteada, e a metade repetida, para os compactadores terem o que fazer. */
  private static byte[] rom(int n, int semente) {
    byte[] b = new byte[n];
    new Random(semente).nextBytes(b);
    for (int i = n / 2; i < n; i++) b[i] = b[i % 977];
    return b;
  }

  /** O mesmo, com o que os de Mega Drive têm no começo. */
  private static byte[] mega(int n, int semente) {
    byte[] b = rom(n, semente), s = "SEGA MEGA DRIVE ".getBytes();
    System.arraycopy(s, 0, b, 0x100, s.length);
    return b;
  }

  public static void main(String[] a) throws Exception {
    t = Files.createTempDirectory("caixas");
    Box.room = nova("sala");
    Hint.from(new android.content.res.AssetManager());
    placas();
    nomes(a[1]);
    antigas(new File(a[0]));
    abrir(rom(5 << 20, 1));
    olhar();
    tirar();
    procurar();
    try (java.util.stream.Stream<Path> s = Files.walk(t)) {
      s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
    }
    System.out.println("caixas: " + certos + " certos, " + falhas + " errados");
    System.exit(falhas == 0 ? 0 : 1);
  }

  // ---- As placas dos fliperamas -------------------------------------------------------------------------------

  private static void placas() throws Exception {
    List<String> linhas = Files.readAllLines(Paths.get("assets/capas/placas.txt"));
    String antes = "";
    int sem = 0, grandes = 0;
    for (String l : linhas) {
      String n = l.substring(0, l.indexOf('\t'));
      if (n.compareTo(antes) <= 0) ve("em ordem", antes + " " + n, "");
      antes = n;
      Board b = Board.of(n + ".zip");
      if (b == null || !b.name.equals(n)) ve("cada uma é achada pelo nome", n, "");
      else {
        if (b.called().isEmpty() || b.called().matches(".*[\\[\\]()].*")) ve("um nome para gente", b.title + " => " + b.called(), "");
        if (!b.from.isEmpty() && b.needs().isEmpty()) sem++;
        if (b.buttons > 6) grandes++;
      }
    }
    ve("a lista toda", linhas.size() > 5000 && sem == 0, true);
    ve("nomes", Board.of("/x/Jogos/SF2.ZIP").called() + "|" + Board.of("gng.zip").called() + "|" + Board.of("pacman").called() + "|" + Board.of("mslug.zip").called(), "Street Fighter II - The World Warrior|Ghosts'n Goblins|Pac-Man|Metal Slug - Super Vehicle-001");
    ve("versões", Board.of("sf2").version() + "|" + Board.of("gng").version() + "|" + Board.of("frogger").version(), "World 910522|World set 1|");
    ve("de quem precisam", nomes(Board.of("mslug").needs()) + nomes(Board.of("pacman").needs()) + nomes(Board.of("sf2").needs()) + nomes(Board.of("sf2ce").needs()), "neogeo puckman ");
    ve("não é de ninguém", Board.of("chrono.zip") + " " + Board.of("umnomemuitocompridomesmo.zip") + " " + Board.of(""), "null null null");
    ve("jogo, parte e nada", Board.is("sf2.zip") + " " + Board.is("neogeo.zip") + " " + Board.part("neogeo.zip") + " " + Board.is("sf2.7z") + " " + Board.is("sf2"), "true false true false false");
    ve("tela em pé, e quantos botões", Board.of("pacman").tall + " " + Board.of("sf2").tall + " " + Board.of("sf2").buttons + " " + Board.of("mslug").buttons + " " + Board.of("galaga").buttons, "true false 6 4 1");
  }

  private static String nomes(List<Board> l) {
    StringBuilder s = new StringBuilder();
    for (Board b : l) s.append(b.name).append(' ');
    return s.toString();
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
    ve("o que os jogos de fliperama têm em comum também fica guardado", Hint.kept("neogeo.zip", 1 << 20), true);
    ve("partes", Box.part("a.part01.rar") + " " + Box.part("a.part12.rar") + " " + Box.part("a.7z.003") + " " + Box.part("a.r00") + " " + Box.part("a.rar") + " " + Box.part("a.zip.010") + " " + Box.part("a.mp4.001"), "1 12 3 2 0 10 0");
    ve("inteiro", Box.whole("Jogo.part01.rar") + " " + Box.whole("Jogo.7z.003") + " " + Box.whole("Jogo.r05") + " " + Box.whole("Jogo.zip"), "Jogo.rar Jogo.7z Jogo.rar Jogo.zip");
    ve("sem o fim", Box.bare("Jogo (USA).part01.rar") + "|" + Box.bare("Jogo.7z.001") + "|" + Box.bare("Dr. Jogo.sfc") + "|" + Box.bare(".x"), "Jogo (USA)|Jogo|Dr. Jogo|.x");
    ve("caixas", Box.is("a.part1.rar") + " " + Box.is("a.part2.rar") + " " + Box.is("a.7z.001") + " " + Box.is("a.r00") + " " + Box.is("a.7Z") + " " + Box.is("a.bin"), "true false true false true false");
    for (String s : new String[] {"game", "Jogo 1", "rom", "Nova pasta", "12"}) ve("nada diz: " + s, Covers.poor(s), true);
    for (String s : new String[] {"Crash Bandicoot", "1943", "Tekken 3", "Game Over", "R4", "2048"}) ve("diz: " + s, Covers.poor(s), false);
    ve("titulos", Hint.title("Tomba! (USA).part1.rar") + "|" + Hint.title("sf2.zip") + "|" + Hint.title("sf2.7z") + "|" + Hint.title("Chrono Trigger (USA).zip"), "Tomba!|Street Fighter II - The World Warrior|Sf2|Chrono Trigger");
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

  private static void abrir(byte[] jogo) throws Exception {
    File d = nova("abrir");
    for (String m : new String[] {"lzma1", "lzma2", "copia"}) {
      File f = sete(d, m + ".7z", m, "Ação/leia.txt", "oi".getBytes(), "Ação/Jogo.gba", jogo);
      try (Box b = Box.open(f)) {
        ve(m + ": nomes", b.all.get(0).name + "|" + b.all.get(1).name + "|" + b.all.get(1).size, "Ação/leia.txt|Ação/Jogo.gba|" + jogo.length);
        ve(m + ": começo", soma(b.head(b.all.get(1), 5000)), soma(Arrays.copyOf(jogo, 5000)));
        long[] ouviu = {0, 0};
        File to = new File(d, "saiu");
        b.out(Collections.singletonMap(b.all.get(1), to), (n, all) -> {
          ouviu[0] = n;
          ouviu[1] = all;
          return true;
        }, 77);
        ve(m + ": igual", soma(to), soma(jogo));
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
      ve("em partes", soma(to), soma(jogo));
      to.delete();
    }
    new File(d, "partes/J.7z.002").delete();
    ve("falta uma parte", porque(new File(d, "partes/J.7z.001")), true);
    ve("com senha", motivo(sete(d, "senha.7z", "senha", "a.gba", new byte[100])), Crate.LOCKED);
    ve("cortado", motivo(grava(d, "cortado.7z", Arrays.copyOf(inteiro, inteiro.length / 2))) != 0, true);
    ve("não é nada disso", motivo(grava(d, "texto.rar", "isto não é um rar, é um texto".getBytes("UTF-8"))), Crate.BROKEN);
    ve("vazio", motivo(grava(d, "vazio.7z", new byte[0])), Crate.BROKEN);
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
    return (p.machine == null ? "-" : p.machine.id) + " " + p.games + (p.pictures > 0 ? " figuras " + p.pictures : "") + (p.why != 0 ? " porque " + p.why : "") + (b.asked > 9 ? " PEDIDOS " + b.asked : "");
  }

  private static void olhar() throws Exception {
    File d = nova("olhar");
    byte[] um = rom(131072, 2), md = mega(131072, 3), foto = rom(41000, 4);
    ve("um cartucho num 7z", olha(sete(d, "a.7z", "lzma2", "Chrono.sfc", um), "a.7z"), "snes 1");
    ve("um cartucho num zip", olha(grava(d, "a.zip", zip("x/Zelda.gba", um, "x/leia.txt", foto)), "a.zip"), "gba 1");
    ve("dois jogos", olha(sete(d, "d.7z", "lzma2", "A.md", md, "B.gen", md), "d.7z"), "md 2");
    ve("de dois videogames", olha(grava(d, "h.zip", zip("a.smc", um, "Sonic.bin", md)), "h.zip"), "- 2");
    ve("de um que não está aqui", olha(grava(d, "g.zip", zip("a.nes", um)), "g.zip"), "- 0 porque 20");
    ve("uma HQ", olha(grava(d, "i.zip", zip("1.jpg", foto, "2.jpg", foto, "3.jpg", foto)), "i.zip"), "- 0 figuras 3 porque 20");
    ve("um .bin do Mega", olha(grava(d, "l.bin", md), "l.bin"), "md 1");
    ve("um .bin de nada", olha(grava(d, "m.bin", new byte[3 << 20]), "m.bin"), "- 0 porque 20");
    ve("uma placa de fliperama", olha(grava(d, "sf2.zip", zip("sf2e.30g", um, "sf2_9.12a", foto)), "sf2.zip"), "mame 1");
    ve("o que várias placas têm em comum", olha(grava(d, "neogeo.zip", zip("neo-geo.rom", um)), "neogeo.zip"), "- 0 porque 25");
    ve("uma HQ com o nome de uma placa", olha(grava(d, "sf2.zip", zip("1.jpg", foto, "2.jpg", foto)), "sf2.zip"), "- 0 figuras 2 porque 20");
    ve("um cartucho com o nome de uma placa", olha(grava(d, "sf2.zip", zip("Street Fighter II (USA).sfc", um)), "sf2.zip"), "snes 1");
    ve("senha", olha0(sete(d, "o.7z", "senha", "a.gba", um)), Crate.LOCKED);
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

  private static void tirar() throws Exception {
    File d = nova("tirar"), casa = nova("casa");
    byte[] um = rom(65536, 5), outro = um.clone();
    outro[99]++;
    try (Box b = Box.open(grava(d, "j.zip", zip("a/Mario.sfc", um, "b/Mario.sfc", um, "Zelda.sfc", outro, "leia.txt", um)))) {
      List<Game> l = Zips.cartridges(b, "Pacote", casa, null, 1);
      ve("cartuchos", l.size() + " " + pasta(new File(casa, "snes")), "3 [Mario [2].sfc, Mario.sfc, Zelda.sfc]");
    }
    casa = nova("casa");
    try (Box b = Box.open(sete(d, "k.7z", "lzma2", "game.sfc", um))) {
      List<Game> l = Zips.cartridges(b, "Chrono Trigger (USA)", casa, null, 1);
      ve("um nome que nada diz fica com o da caixa", l.get(0).title + " " + pasta(new File(casa, "snes")) + " " + soma(new File(l.get(0).path)).equals(soma(um)), "Chrono Trigger [Chrono Trigger (USA).sfc] true");
    }
    ve("nomes para o cartão", Zips.clean("Um: jogo? \"bom\".bin") + "|" + Zips.clean("...") + "|" + Zips.clean("fim. ."), "Um jogo bom .bin|_|fim");
    Games.wipe(d);
  }

  // ---- No cartão -----------------------------------------------------------------------------------------------------

  private static void procurar() throws Exception {
    File d = nova("cartao"), jogos = new File(d, "Jogos");
    android.content.Context c = new android.content.Context(nova("app"));
    byte[] um = rom(131072, 6), dois = rom(65536, 7), md = mega(262144, 8);
    jogos.mkdirs();
    sete(jogos, "Chrono Trigger (USA).7z", "lzma2", "game.sfc", um);
    sete(jogos, "Pacote.7z", "lzma2", "Mario.sfc", um, "Luigi.gba", dois);
    grava(jogos, "Mega/Torres.bin", md);
    grava(jogos, "Mega/notas.md", rom(90000, 9)); // Um texto, e não um jogo.
    grava(jogos, "Velho.nes", um);
    grava(jogos, "HQ.zip", zip("1.jpg", dois, "2.jpg", dois));
    grava(jogos, "mame/sf2.zip", zip("sf2e.30g", um));
    grava(jogos, "mame/neogeo.zip", zip("neo-geo.rom", um));
    grava(jogos, "mame/qualquer.zip", zip("x.1", um));
    byte[] sete = Files.readAllBytes(sete(d, "p.7z", "lzma2", "Partido.gba", um).toPath());
    grava(jogos, "Partido.7z.001", Arrays.copyOf(sete, 3000));
    grava(jogos, "Partido.7z.002", Arrays.copyOfRange(sete, 3000, sete.length));
    Map<String, Game> l = new TreeMap<>();
    for (Game g : new Finder(c).in(d)) l.put(g.title, g);
    ve("no cartão", l.keySet(), "[Chrono Trigger, Luigi, Mario, Partido, Street Fighter II - The World Warrior, Torres]");
    ve("cartucho num 7z", soma(l.get("Mario").file(c)), soma(um));
    ve("cartucho em partes", soma(l.get("Partido").file(c)), soma(um));
    ve("um nome que nada diz", soma(l.get("Chrono Trigger").file(c)), soma(um));
    Game sf2 = l.get("Street Fighter II - The World Warrior");
    ve("a placa fica onde está, com o nome dela", sf2.file(c).getPath() + " " + sf2.machine.id, new File(jogos, "mame/sf2.zip").getPath() + " mame");
    ve("e é a mesma com um arquivo a mais dentro", new Game(Machine.MAME, "/x/sf2.zip", null, 99).id, sf2.id);
    Games.wipe(d);
  }
}
