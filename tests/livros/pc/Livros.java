package os.cloudpanels.books;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** Os livros sem Android: o que cada arquivo diz de si, as linhas e as páginas sem perder uma letra, as sílabas, e arquivos estragados. */
public class Livros {
  private static int certos, falhas;

  private static void ok(boolean sim, String o) {
    if (sim) certos++;
    else {
      falhas++;
      if (falhas < 30) System.out.println("FALHA " + o);
    }
  }

  /** Uma letra de mentira: cada uma com a sua largura, e sempre a mesma. */
  private static final Ruler REGUA = new Ruler() {
    public void widths(char[] t, int from, int to, int how, float size, float[] out, int at) {
      for (int i = from; i < to; i++) out[at + i - from] = size * (t[i] == ' ' ? .25f : "ijl.,;:!'|".indexOf(t[i]) >= 0 ? .26f : "mwMW—".indexOf(t[i]) >= 0 ? .85f : Character.isUpperCase(t[i]) ? .66f : .5f + (t[i] % 7) * .012f) * ((how & Part.BOLD) != 0 ? 1.06f : 1);
    }

    public float rise(int how, float size) {
      return size * .95f;
    }

    public float fall(int how, float size) {
      return size * .27f;
    }

    public int[] sides(String name) {
      return new int[] {400 + name.length() * 7, 300};
    }
  };

  static Volume abre(ArchiveIndex.Source s, String nome) throws Exception {
    byte[] b = s.part(0, (int) Math.min(68, s.size()));
    if (b.length > 4 && b[0] == 'P' && b[1] == 'K') {
      Epub e = new Epub(s);
      e.list();
      return e;
    }
    if (b.length == 68 && new String(b, "ISO-8859-1").startsWith("BOOKMOBI", 60)) {
      Mobi m = new Mobi(s);
      m.open();
      return m;
    }
    return new Plain(s.part(0, (int) s.size()), nome);
  }

  /** Um arquivo na memória, para estragar sem gravar. */
  private static ArchiveIndex.Source solto(final byte[] b) {
    return new ArchiveIndex.Source() {
      public long size() {
        return b.length;
      }

      public byte[] part(long start, int length) throws Exception {
        if (start < 0 || length < 0 || start + length > b.length) throw new IOException("format");
        return Arrays.copyOfRange(b, (int) start, (int) start + length);
      }
    };
  }

  private static Setter.Shape forma(float w, float h, float z, boolean reto, Syllables s) {
    Setter.Shape f = new Setter.Shape();
    f.width = w;
    f.height = h;
    f.size = z;
    f.even = reto;
    f.syllables = s;
    f.cuts = s != null;
    return f;
  }

  /** As páginas de um pedaço: todas as letras, uma vez, na ordem, dentro da folha. */
  private static int confere(Part p, Setter.Shape f, String onde) {
    Pages g = new Setter(f, REGUA).set(p);
    boolean[] viu = new boolean[p.length + 1];
    int antes = -1, erros = falhas;
    float baixo = 0;
    for (int page = 0; page < g.pages; page++) {
      baixo = -1;
      ok(g.first[page + 1] > g.first[page] || g.lines == 0, onde + ": página " + page + " vazia");
      ok(g.page(g.start(page)) == page || g.start(page) == p.length, onde + ": a letra do começo da página " + page + " está na " + g.page(g.start(page)));
      for (int l = g.first[page]; l < g.first[page + 1]; l++) {
        for (int i = g.from[l]; i < g.to[l]; i++) {
          ok(!viu[i], onde + ": letra " + i + " duas vezes");
          viu[i] = true;
        }
        if ((g.kind[l] & (Pages.PICTURE | Pages.RULE | Pages.DROP)) != 0) continue;
        boolean linha = p.blocks.get(g.block[l]).kind == Part.Block.WORDS;
        if (linha) {
          ok(g.from[l] >= antes, onde + ": fora de ordem na linha " + l);
          antes = g.from[l];
          ok(g.y[l] >= baixo, onde + ": a linha " + l + " subiu");
          baixo = g.y[l];
        }
        float[] e = g.edges(l, REGUA);
        float fim = e[e.length - 1] + ((g.kind[l] & Pages.CUT) != 0 ? f.size * .51f : 0);
        // Só o que não tem onde ser cortado passa da folha, e os espaços do fim não contam.
        ok(fim <= f.width + f.size * .6f || new String(p.text, g.from[l], g.to[l] - g.from[l]).trim().indexOf(' ') < 0 || p.blocks.get(g.block[l]).pre, onde + ": a linha " + l + " vai até " + fim + " de " + f.width + ": " + new String(p.text, g.from[l], g.to[l] - g.from[l]));
        ok(g.y[l] <= f.height + 1 || g.first[page + 1] - g.first[page] == 1, onde + ": a linha " + l + " está abaixo da folha: " + g.y[l]);
      }
      if (falhas > erros + 5) return g.pages;
    }
    int faltam = 0;
    for (Part.Block b : p.blocks)
      if (b.kind == Part.Block.WORDS)
        for (int i = b.from; i < b.to; i++)
          if (!viu[i] && p.text[i] > ' ' && p.text[i] != Part.PICTURE && p.text[i] != '\u00ad' && p.text[i] != '\u200b' && p.text[i] != '\u00a0' && p.text[i] != '\u3000') faltam++;
    ok(faltam == 0, onde + ": " + faltam + " letras sumiram");
    // O dedo acha a letra que está debaixo dele.
    Random r = new Random(7);
    for (int k = 0; k < 40 && g.lines > 0; k++) {
      int l = r.nextInt(g.lines);
      if (g.kind[l] != 0 || g.to[l] - g.from[l] < 2 || p.blocks.get(g.block[l]).kind != Part.Block.WORDS) continue;
      int page = 0;
      while (g.first[page + 1] <= l) page++;
      float[] e = g.edges(l, REGUA);
      int c = r.nextInt(g.to[l] - g.from[l]);
      if (e[c + 1] - e[c] < 1) continue;
      int a = g.letter(page, (e[c] + e[c + 1]) / 2, g.y[l] - f.size * .3f, false, REGUA);
      ok(a == g.from[l] + c, onde + ": o dedo na letra " + (g.from[l] + c) + " achou a " + a);
    }
    return g.pages;
  }

  private static String[] silaba(Syllables s, String... w) {
    String[] o = new String[w.length];
    for (int i = 0; i < w.length; i++) {
      char[] c = w[i].toCharArray();
      byte[] k = s.cuts(c, 0, c.length);
      StringBuilder b = new StringBuilder();
      int p = 0;
      if (k != null)
        for (byte x : k) {
          b.append(w[i], p, x).append('-');
          p = x;
        }
      o[i] = b.append(w[i].substring(p)).toString();
    }
    return o;
  }

  public static void main(String[] a) throws Exception {
    final File pasta = new File(a[0]), letras = new File(a[1]);
    int rodadas = a.length > 2 ? Integer.parseInt(a[2]) : 300;
    final Map<String, Syllables> silabas = new HashMap<>();
    for (String n : "pt en es fr it de".split(" ")) silabas.put(n, Syllables.of(n, x -> new FileInputStream(new File(letras, "silabas-" + x + ".txt"))));
    // As sílabas.
    String[][] casos = {
      {"pt", "extraordinariamente", "ex-tra-or-di-na-ri-a-men-te", "coração", "co-ra-ção", "carroça", "car-ro-ça", "transformação", "trans-for-ma-ção"},
      {"es", "corazón", "co-ra-zón"}, {"it", "bellezza", "bel-lez-za"}, {"de", "Silbentrennung", "Sil-ben-tren-nung"}, {"en", "hyphenation", "hy-phen-ation"}, {"fr", "bibliothèque", "bi-blio-thèque"}
    };
    for (String[] c : casos)
      for (int i = 1; i < c.length; i += 2) {
        String x = silaba(silabas.get(c[0]), c[i])[0];
        ok(x.replace("-", "").equals(c[i]) && x.contains("-"), c[0] + ": " + x);
        if (!x.equals(c[i + 1])) System.out.println("  " + c[0] + ": " + x + " (no dicionário, " + c[i + 1] + ")");
      }
    // O que cada arquivo diz de si.
    String[][] ditos = {
      // arquivo, título, autor, idioma, série, capítulos, capa
      {"Dom Casmurro - Machado de Assis.epub", "Dom Casmurro", "Machado de Assis", "pt", "", "sim"},
      {"Contos de Machado.mobi", "Contos", "Machado de Assis", "pt", "", "sim"},
      {"O Farol 1.epub", "O Farol, volume um", null, "pt", "O Farol", null},
      {"O Farol 2.epub", "O Farol, volume dois", null, "pt", "O Farol", null},
      {"Quincas de Ensaio.txt", null, null, null, "", "não"}
    };
    float[][] folhas = {{512, 916, 24}, {512, 916, 38}, {440, 480, 20}, {300, 500, 30}};
    for (String[] d : ditos) {
      File f = new File(pasta, d[0]);
      Volume v = abre(new ArchiveIndex.Local(f), f.getName());
      int todas = 0, paginas = 0;
      for (int i = 0; i < v.parts(); i++) {
        Part p = v.part(i);
        todas += p.length;
        for (int k = 0; k < folhas.length; k++) {
          float[] z = folhas[k];
          int n = confere(p, forma(z[0], z[1], z[2], k != 2, k == 3 ? null : silabas.get("pt")), d[0] + " parte " + i + " folha " + k);
          if (k == 0) paginas += n;
        }
        for (Part.Picture x : p.pictures) ok(v.picture(x.name) != null, d[0] + ": sem a figura " + x.name);
      }
      if (d[1] != null) ok(v.title.startsWith(d[1]), d[0] + ": título " + v.title);
      if (d[2] != null) ok(v.author.equals(d[2]), d[0] + ": autor " + v.author);
      if (d[3] != null) ok(v.language.startsWith(d[3]), d[0] + ": idioma " + v.language);
      ok(v.series.equals(d[4]), d[0] + ": série " + v.series);
      if (d[5] != null) ok((v.cover() != null) == d[5].equals("sim"), d[0] + ": capa");
      ok(!v.chapters.isEmpty() || d[0].endsWith(".mobi"), d[0] + ": sem capítulos");
      Where w = new Where(v.chapters, pesos(v));
      for (int i = 0; i < v.parts(); i++) w.saw(i, v.part(i));
      ok(w.whole(), d[0] + ": não ficou inteiro");
      for (Volume.Chapter c : v.chapters) ok(c.part >= 0 && c.part < v.parts() && (c.at == null || c.at.startsWith("@") || v.part(c.part).names.containsKey(c.at)), d[0] + ": o capítulo " + c.name + " não tem lugar");
      for (int k = 0; k <= 20; k++) {
        int[] at = w.at(k / 20.);
        ok(Math.abs(w.before(at[0], at[1]) / w.all() - k / 20.) < .01, d[0] + ": " + k * 5 + "% deu em " + w.before(at[0], at[1]) / w.all());
      }
      System.out.println("  " + d[0] + ": " + v.title + ", " + v.author + ", " + v.chapters.size() + " capítulos, " + todas + " letras, " + paginas + " páginas");
    }
    try {
      abre(new ArchiveIndex.Local(new File(pasta, "Trancado da loja.epub")), "");
      ok(false, "o livro trancado abriu");
    } catch (IOException e) {
      ok("locked".equals(e.getMessage()), "o trancado disse " + e);
    }
    // Quais arquivos são livros, e o que o nome diz.
    String[][] nomes = {
      {"Livros/Dom Casmurro.pdf", "sim"}, {"Downloads/Boleto.pdf", "não"}, {"HQs/Livros de arte/Spawn.pdf", "não"}, {"Meus ebooks/x.txt", "sim"}, {"Fotos/a.jpg", "não"}, {"Qualquer/O Alienista.epub", "sim"}, {"Qualquer/notas.txt", "sim"}, {"Kindle/novo.kfx", "sim"}, {"Comics/Batman.pdf", "não"}, {"Trabalho/lista.txt", "não"}
    };
    List<String> todos = new ArrayList<>();
    for (String[] n : nomes) todos.add(n[0]);
    List<String> so = Kind.only(todos, new Kind.Seen<String>() {
      public String name(String t) {
        return t.substring(t.lastIndexOf('/') + 1);
      }

      public String place(String t) {
        return t.substring(0, t.lastIndexOf('/'));
      }
    });
    for (String[] n : nomes) ok(so.contains(n[0]) == n[1].equals("sim"), "é livro? " + n[0]);
    String[][] titulos = {
      {"Dom Casmurro - Machado de Assis.epub", "Dom Casmurro", "Machado de Assis"}, {"Machado de Assis - Dom Casmurro.pdf", "Dom Casmurro", "Machado de Assis"}, {"O Senhor dos Aneis - A Sociedade do Anel.mobi", "O Senhor dos Aneis - A Sociedade do Anel", null}, {"1984 (George Orwell).epub", "1984", "George Orwell"},
      {"o_alienista.txt", "o alienista", null}, {"Batman - Ano Um.pdf", "Batman - Ano Um", null}, {"Duna - Frank Herbert.pdf", "Duna", "Frank Herbert"}, {"Harry Potter - J.K. Rowling.mobi", "Harry Potter", "J.K. Rowling"}, {"Anna Kariênina - Liev Tolstói.epub", "Anna Kariênina", "Liev Tolstói"},
      {"J. R. R. Tolkien - O Senhor dos Anéis - A Sociedade do Anel.pdf", "O Senhor dos Anéis - A Sociedade do Anel", "J. R. R. Tolkien"}, {"Memórias Póstumas de Brás Cubas - Machado de Assis.pdf", "Memórias Póstumas de Brás Cubas", "Machado de Assis"}, {"Assis, Machado de - Quincas Borba.txt", "Quincas Borba", "Machado de Assis"},
      {"Homero - Odisseia.epub", "Odisseia", "Homero"}, {"Duna - Messias.epub", "Duna - Messias", null}, {"[Stephen King] It - A Coisa.pdf", "It - A Coisa", "Stephen King"}, {"O Hobbit - J.R.R. Tolkien (1).pdf", "O Hobbit", "J.R.R. Tolkien"}, {"A Arte da Guerra (Sun Tzu) (z-lib.org).epub", "A Arte da Guerra", "Sun Tzu"}
    };
    for (String[] t : titulos) {
      String[] quem = new String[1];
      String x = Kind.title(t[0], quem);
      ok(x.equals(t[1]) && Objects.equals(quem[0], t[2]), t[0] + " virou " + x + " de " + quem[0]);
    }
    for (String nome : new String[] {"Dom Casmurro - Machado de Assis.epub", "Contos de Machado.mobi"}) impresso(abre(new ArchiveIndex.Local(new File(pasta, nome)), nome), silabas.get("pt"), nome);
    // Parágrafos ao acaso, em folhas ao acaso.
    Random r = new Random(11);
    for (int k = 0; k < rodadas; k++) {
      StringBuilder b = new StringBuilder("<html><body>");
      for (int n = 1 + r.nextInt(9); n > 0; n--) {
        String[] t = {"p", "p", "p", "p", "h2", "blockquote", "li", "pre", "div"};
        String tag = t[r.nextInt(t.length)];
        b.append('<').append(tag).append(r.nextInt(6) == 0 ? " style=\"text-align:center\"" : "").append('>');
        for (int m = r.nextInt(120); m >= 0; m--) {
          int len = 1 + r.nextInt(r.nextInt(12) == 0 ? 60 : 11);
          if (r.nextInt(18) == 0) b.append("<i>");
          for (int c = 0; c < len; c++) b.append((char) ("aeiouaeioubcdfglmnprstvãçéí".charAt(r.nextInt(27))));
          b.append(r.nextInt(9) == 0 ? "," : r.nextInt(30) == 0 ? "—" : r.nextInt(40) == 0 ? "&shy;" : "").append(r.nextInt(25) == 0 ? "</i>" : "").append(r.nextInt(50) == 0 ? "<br/>" : " ");
        }
        b.append("</").append(tag).append('>');
      }
      final char[] s = b.toString().toCharArray();
      Volume v = new Plain("x".getBytes("UTF-8"), "x.txt");
      Part p = Weaver.weave(s, s.length, v, 1);
      confere(p, forma(180 + r.nextInt(500), 260 + r.nextInt(700), 14 + r.nextInt(34), r.nextBoolean(), r.nextInt(4) == 0 ? null : silabas.get("pt")), "acaso " + k);
    }
    frases(abre(new ArchiveIndex.Local(new File(pasta, "Dom Casmurro - Machado de Assis.epub")), ""), silabas.get("pt"));
    // Arquivos estragados: ou abrem, ou dizem que não, sem demorar e sem derrubar nada.
    long pior = 0;
    int abriram = 0, recusados = 0;
    Map<String, Integer> porque = new TreeMap<>();
    for (String nome : new String[] {"Dom Casmurro - Machado de Assis.epub", "Contos de Machado.mobi", "O Farol 1.epub", "Quincas de Ensaio.txt"}) {
      byte[] bom = Files.readAllBytes(new File(pasta, nome).toPath());
      for (int k = 0; k < rodadas; k++) {
        byte[] m = bom.clone();
        if (k % 5 == 0) m = Arrays.copyOf(m, 1 + r.nextInt(m.length));
        else if (k % 5 == 1) {
          int de = r.nextInt(m.length), n = Math.min(m.length - de, 1 + r.nextInt(4000));
          Arrays.fill(m, de, de + n, (byte) r.nextInt(256));
        }
        // Os primeiros e os últimos bytes são os que dizem como o arquivo é.
        for (int n = r.nextInt(12); n > 0; n--) {
          int at = r.nextInt(3) == 0 ? r.nextInt(Math.min(m.length, 900)) : r.nextInt(3) == 0 ? m.length - 1 - r.nextInt(Math.min(m.length, 1500)) : r.nextInt(m.length);
          m[at] = (byte) r.nextInt(256);
        }
        long t0 = System.nanoTime();
        try {
          Volume v = abre(solto(m), nome);
          for (int i = 0; i < Math.min(12, v.parts()); i++)
            try {
              Part p = v.part(i);
              if (i < 3) new Setter(forma(512, 916, 24, true, silabas.get("pt")), REGUA).set(p);
            } catch (Exception e) {
              // Um pedaço estragado: os outros continuam.
            }
          v.cover();
          abriram++;
        } catch (Exception e) {
          recusados++;
          String q = e.getClass().getSimpleName() + (e instanceof IOException ? " " + e.getMessage() : "");
          porque.put(q, porque.containsKey(q) ? porque.get(q) + 1 : 1);
        } catch (Throwable e) {
          ok(false, nome + " estragado derrubou: " + e);
          e.printStackTrace(System.out);
        }
        long t = (System.nanoTime() - t0) / 1000000;
        if (t > pior) pior = t;
        ok(t < 8000, nome + " estragado demorou " + t + " ms");
      }
    }
    System.out.println("  estragados: " + abriram + " abriram, " + recusados + " disseram que não " + porque + ", o mais demorado em " + pior + " ms");
    System.out.println("livros: " + certos + " certos, " + falhas + " falhas");
    if (falhas > 0) System.exit(1);
  }

  private static Part tece(String s) throws Exception {
    return Weaver.weave(s.toCharArray(), s.length(), new Plain("x".getBytes("UTF-8"), "x.txt"), 1);
  }

  private static List<String> frasesDe(Part p) {
    List<String> l = new ArrayList<>();
    for (int[] s = Says.next(p, 0); s != null; s = Says.next(p, s[1])) l.add(p.words(s[0], s[1]).trim());
    return l;
  }

  /** As frases e as palavras: onde cada uma começa e acaba, como a voz as diz, e o que a busca acha. */
  private static void frases(Volume v, Syllables s) throws Exception {
    String[][] casos = {
      {"<p>O Sr. Pádua saiu. Voltou às 5h. \u201cVeja!\u201d, disse J. R. Tolkien. E d. Glória? Não sei\u2026 talvez.</p>", "O Sr. Pádua saiu.", "Voltou às 5h.", "\u201cVeja!\u201d, disse J. R. Tolkien.", "E d. Glória?", "Não sei\u2026 talvez."},
      {"<h2>CAPÍTULO XIV<br/>A INSCRIÇÃO</h2><p>\u2014 Já tinha rido.<a href=\"#n1\"><sup>1</sup></a> Papai quer ver? perguntou ela. Sim.</p>", "CAPÍTULO XIV\nA INSCRIÇÃO", "\u2014 Já tinha rido.1", "Papai quer ver? perguntou ela.", "Sim."},
      {"<p>No séc. XIX, o preço era 3.500 réis. Em 1.º de maio, mudou. \"Fim.\" Nada mais.</p>", "No séc. XIX, o preço era 3.500 réis.", "Em 1.º de maio, mudou.", "\"Fim.\"", "Nada mais."}
    };
    for (String[] c : casos) {
      List<String> l = frasesDe(tece("<html><body>" + c[0] + "</body></html>"));
      ok(l.equals(Arrays.asList(c).subList(1, c.length)), "frases: " + l);
    }
    Part t = tece("<html><body><h2>CAPÍTULO XIV<br/>A INSCRIÇÃO</h2><p>\u2014 Já tinha rido.<a href=\"#n1\"><sup>1</sup></a> No século XIX, porém \u2014 veja bem \u2014 D. Pedro II era o imperador, e MIL coisas.</p></body></html>");
    String[] dito = {"Capítulo 14, a inscrição", "Já tinha rido.", "No século 19, porém, veja bem, D. Pedro II era o imperador, e MIL coisas."};
    int n = 0;
    for (int[] x = Says.next(t, 0); x != null; x = Says.next(t, x[1])) {
      String d = Says.aloud(t, x[0], x[1]);
      ok(n < dito.length && d.equals(dito[n]), "a voz diria: " + d);
      n++;
    }
    int total = 0, palavras = 0, achados = 0;
    for (int i = 0; i < v.parts(); i++) {
      Part p = v.part(i);
      // Juntas, as frases são o texto inteiro, na ordem.
      int fim = 0;
      StringBuilder tudo = new StringBuilder(), eram = new StringBuilder();
      for (int[] x = Says.next(p, 0); x != null; x = Says.next(p, x[1])) {
        ok(x[0] >= fim && x[1] > x[0], "frase fora de ordem na parte " + i);
        int[] y = Says.sentence(p, (x[0] + x[1]) / 2);
        ok(y != null && y[1] == x[1], "a frase do meio de " + p.words(x[0], x[1]) + " é outra");
        int[] z = Says.before(p, x[1]);
        ok(z != null && z[0] == x[0], "a frase antes do fim de " + p.words(x[0], x[1]) + " é outra");
        for (String b : Says.breaths(Says.aloud(p, x[0], x[1]), 220)) ok(b.length() <= 220 && !b.isEmpty(), "fôlego de " + b.length());
        fim = x[1];
        total++;
        tudo.append(p.text, x[0], x[1] - x[0]);
      }
      for (Part.Block b : p.blocks) if (b.kind == Part.Block.WORDS || b.kind == Part.Block.ROW) eram.append(p.text, b.from, b.to - b.from);
      ok(tudo.toString().replaceAll("[^\\p{L}]", "").equals(eram.toString().replaceAll("[^\\p{L}]", "")), "as frases da parte " + i + " não são o texto inteiro");
      for (int k = 0; k < p.length; k += 7) {
        int[] w = Says.word(p, k);
        if (w == null) continue;
        palavras++;
        ok(w[0] < w[1] && p.words(w[0], w[1]).matches("[\\p{L}\\p{N}\\p{Mn}'\u2019\u2010-]+"), "palavra: " + p.words(w[0], w[1]));
      }
      for (String q : new String[] {"capitu", "CORAÇÃO", "coracao", "Mata-cavalos", "vista e de chapéu", "zzz"}) {
        char[] w = Find.what(q);
        String limpo = plano(new String(p.text, 0, p.length)), alvo = plano(q);
        int seria = 0, foram = 0;
        for (int at = limpo.indexOf(alvo); at >= 0; at = limpo.indexOf(alvo, at + 1)) seria++;
        for (int[] x = Find.next(p, w, 0); x != null; x = Find.next(p, w, x[0] + 1)) {
          foram++;
          int[] at = new int[2];
          String a = Find.around(p, x[0], x[1], 40, 60, at);
          ok(plano(a.substring(at[0], at[1])).equals(alvo), "em volta de " + q + ": " + a);
        }
        ok(seria == foram, "busca de " + q + " na parte " + i + ": " + foram + " em vez de " + seria);
        achados += foram;
      }
    }
    System.out.println("  " + total + " frases, " + palavras + " palavras debaixo do dedo, " + achados + " achados na busca");
  }

  private static String plano(String s) {
    return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("[\\p{Mn}\u00ad]", "").replaceAll("[\\s\u00a0]+", " ").toLowerCase(Locale.ROOT);
  }

  /** O livro impresso num PDF, com cabeçalho e número em cada página, e as palavras tiradas de volta dele: os parágrafos têm de ser os mesmos. */
  private static void impresso(Volume v, Syllables s, String nome) throws Exception {
    final Lines l = new Lines();
    List<String> eram = new ArrayList<>();
    int n = 0;
    for (int i = 0; i < v.parts(); i++) {
      Part p = v.part(i);
      final Pages g = new Setter(forma(320, 470, 11, true, s), REGUA).set(p);
      for (Part.Block b : p.blocks)
        if (b.kind == Part.Block.WORDS && b.title == 0 && b.to - b.from > 60) eram.add(new String(p.text, b.from, b.to - b.from).replaceAll("[\\s\u00a0\ufffc]+", " ").trim());
      for (int k = 0; k < g.pages; k++) {
        n++;
        final StringBuilder c = new StringBuilder();
        final List<float[]> q = new ArrayList<>();
        final List<Float> z = new ArrayList<>();
        final int numero = n;
        Pages.Brush pena = new Pages.Brush() {
          public void words(char[] t, int from, int to, int how, float size, float x, float y) {
            float[] w = new float[to - from];
            REGUA.widths(t, from, to, how, size, w, 0);
            for (int j = from; j < to; j++) {
              // O sinal de que a palavra foi cortada, como os PDFs o têm.
              c.append(t == Pages.HYPHEN ? '\u0002' : t[j]);
              float pe = 595 - 62 - y;
              q.add(new float[] {50 + x, pe - (("gjpqy,;ç".indexOf(t[j]) >= 0) ? size * .2f : 0), 50 + x + w[j - from], pe + size * (".,".indexOf(t[j]) >= 0 ? .1f : "aceimnorsuvxzç".indexOf(t[j]) >= 0 ? .48f : .7f)});
              z.add(size);
              x += w[j - from];
            }
            c.append(' ');
            q.add(new float[4]);
            z.add(0f);
          }

          public void picture(Part.Picture p, float x, float y, float w, float h) {}

          public void rule(float x, float y, float w) {}

          public void mark(String s, float x, float y, float size) {}
        };
        char[] cima = nome.substring(0, 12).toUpperCase().toCharArray(), baixo = ("" + numero).toCharArray();
        pena.words(cima, 0, cima.length, 0, 8, 120, -24);
        g.draw(k, REGUA, pena);
        pena.words(baixo, 0, baixo.length, 0, 9, 155, 500);
        float[] caixas = new float[4 * q.size()], tamanhos = new float[q.size()];
        for (int j = 0; j < q.size(); j++) {
          System.arraycopy(q.get(j), 0, caixas, 4 * j, 4);
          tamanhos[j] = z.get(j);
        }
        l.page(c.toString().toCharArray(), caixas, tamanhos, q.size(), 420, 595);
      }
    }
    l.pictures();
    l.write(new ArrayList<Lines.Mark>());
    Set<String> sao = new HashSet<>();
    StringBuilder tudo = new StringBuilder();
    for (String x : l.pieces) {
      Part p = Weaver.weave(x.toCharArray(), x.length(), v, 1);
      for (Part.Block b : p.blocks) {
        String t = new String(p.text, b.from, b.to - b.from).replaceAll("[\\s\u00a0\ufffc]+", " ").trim();
        sao.add(t);
        tudo.append(t).append('\n');
      }
    }
    int iguais = 0;
    String falta = "";
    for (String x : eram)
      if (sao.contains(x)) iguais++;
      else {
        // O que mais se parece com ele, e onde os dois deixam de ser iguais.
        String perto = "";
        for (String y : sao) if (y.length() > 20 && x.startsWith(y.substring(0, 20))) perto = y;
        int k = 0;
        while (k < Math.min(x.length(), perto.length()) && x.charAt(k) == perto.charAt(k)) k++;
        String d = "«" + x.substring(Math.max(0, k - 30), Math.min(x.length(), k + 30)) + "» virou «" + (perto.isEmpty() ? "?" : perto.substring(Math.max(0, k - 30), Math.min(perto.length(), k + 30))) + "»";
        if (System.getenv("TUDO") != null) System.out.println("    " + d);
        if (falta.isEmpty()) falta = d;
      }
    ok(iguais >= eram.size() * .96, nome + " impresso: só " + iguais + " de " + eram.size() + " parágrafos voltaram iguais; o primeiro que não: " + falta);
    ok(!tudo.toString().contains(nome.substring(0, 12).toUpperCase()), nome + " impresso: o cabeçalho ficou no meio do texto");
    System.out.println("  " + nome + " impresso em " + n + " páginas de PDF: " + iguais + " de " + eram.size() + " parágrafos voltaram iguais, " + l.chapters.size() + " capítulos");
  }

  private static int[] pesos(Volume v) {
    int[] w = new int[v.parts()];
    for (int i = 0; i < w.length; i++) w[i] = v.weight(i);
    return w;
  }
}
