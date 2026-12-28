package os.cloudpanels.reader;

import java.io.*;
import java.security.MessageDigest;

/** O leitor de RAR contra amostras públicas, com o resultado tirado da biblioteca de referência. */
public final class RarCheck {
  public static void main(String[] args) throws Exception {
    File dir = new File(args[0]);
    int good = 0;
    String last = "";
    Rar rar = null;
    BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(new File(dir, "esperado.tsv")), "UTF-8"));
    for (String line; (line = in.readLine()) != null; ) {
      String[] c = line.split("\t");
      if (!c[0].equals(last)) {
        rar = new Rar(new ArchiveIndex.Local(new File(dir, last = c[0])), true);
        while (rar.step()) {}
        // O índice guardado tem de dar no mesmo.
        ByteArrayOutputStream kept = new ByteArrayOutputStream();
        rar.save(new DataOutputStream(kept));
        rar = Rar.kept(new ArchiveIndex.Local(new File(dir, last)), new DataInputStream(new ByteArrayInputStream(kept.toByteArray())));
      }
      int i = 0;
      while (i < rar.count() && !rar.name(i).replace('\\', '/').equals(c[1])) i++;
      if (i == rar.count()) throw new Exception("FAIL falta " + c[0] + " " + c[1]);
      byte[] b = rar.bytes(i);
      StringBuilder sha = new StringBuilder();
      for (byte x : MessageDigest.getInstance("SHA-256").digest(b)) sha.append(Integer.toHexString((x & 255) + 256).substring(1));
      if (b.length != Integer.parseInt(c[2]) || !sha.toString().equals(c[3])) throw new Exception("FAIL " + c[0] + " " + c[1]);
      good++;
    }
    String[][] pulos={{"p1.jpg","p10.jpg","sim"},{"p9.jpg","p10.jpg","nao"},{"p001.jpg","p002.jpg","nao"},{"v 1/23.jpg","v 10/1.jpg","sim"},{"v 1/23.jpg","v 2/1.jpg","nao"},{"Capa.jpg","p1.jpg","nao"},{"P1.jpg","p2.jpg","nao"},{"1.jpg","100.jpg","sim"}};
    for(String[] x:pulos) if(Rar.leaps(x[0],x[1])!=x[2].equals("sim")) throw new Exception("pulo "+x[0]+" → "+x[1]);
    primeira("001.jpg", 2, "HQ", "001.jpg", "002.jpg", "003.jpg", "004.jpg");
    primeira("HQ 5-000.jpg", 2, "HQ 5", "HQ 5-000.jpg", "HQ 5-001.jpg", "HQ 5-002.jpg");
    primeira("Batman 023 (2012)/p00.jpg", 2, "Batman 023 (2012) (Digital)", "Batman 023 (2012)/p00.jpg", "Batman 023 (2012)/p01.jpg", "Batman 023 (2012)/p02.jpg");
    primeira("01a.jpg", 2, "HQ", "01a.jpg", "01b.jpg", "02.jpg");
    primeira("Cap 1/01.jpg", 2, "Mangá", "Cap 1/01.jpg", "Cap 1/02.jpg", "Cap 1/03.jpg", "Cap 2/01.jpg", "Cap 2/02.jpg");
    // Uma pasta com um número que o título não tem pode ser um capítulo do meio: espera, até ter certeza.
    String[] muitas = new String[60];
    for (int i = 0; i < 60; i++) muitas[i] = "Extra 7/" + (i < 9 ? "0" : "") + (i + 1) + ".jpg";
    primeira("Extra 7/01.jpg", 41, "Mangá", muitas);
    // Fora de ordem, a primeira só se sabe no fim.
    primeira("001.jpg", 0, "HQ", "017.jpg", "002.jpg", "001.jpg", "018.jpg", "003.jpg");
    primeira("01.jpg", 0, "HQ", "05.jpg", "06.jpg", "07.jpg", "01.jpg", "02.jpg");
    primeira("1.jpg", 0, "HQ", "1.jpg", "10.jpg", "11.jpg", "2.jpg");
    primeira("01.jpg", 0, "HQ", "capa.jpg", "01.jpg", "02.jpg");
    primeira("Cap 01/01.jpg", 0, "Mangá", "Cap 17/01.jpg", "Cap 17/02.jpg", "Cap 18/01.jpg", "Cap 01/01.jpg", "Cap 01/02.jpg");
    primeira("a.jpg", 0, "HQ", "b.jpg", "a.jpg");
    primeira("7.jpg", 1, "HQ", "7.jpg");
    // Num arquivo em bloco, só o primeiro se lê sozinho.
    Rar bloco = new Rar(new Memoria(rar(true, "09.jpg", "01.jpg", "02.jpg")), false);
    while (bloco.step()) {}
    if (bloco.bytes(2)[0] != '0') throw new Exception("o primeiro do bloco");
    try {
      bloco.bytes(0);
      throw new Exception("leu do meio de um bloco");
    } catch (Rar.Unread certo) {
      if (!certo.why.equals("solid")) throw certo;
    }
    System.out.println("RAR OK " + good + ", e a primeira página verdadeira");
  }

  static final class Memoria implements ArchiveIndex.Source {
    final byte[] b;
    int pedidos;

    Memoria(byte[] b) {
      this.b = b;
    }

    public long size() {
      return b.length;
    }

    public byte[] part(long p, int n) {
      pedidos++;
      return java.util.Arrays.copyOfRange(b, (int) p, (int) p + n);
    }
  }

  /** certa: a primeira página. cedo: com quantas achadas já se tem certeza dela; 0: só no fim. */
  private static void primeira(String certa, int cedo, String titulo, String... nomes) throws Exception {
    Rar r = new Rar(new Memoria(rar(false, nomes)), false);
    r.titled(titulo);
    while (!r.firm(0) && r.step()) {}
    if (!r.name(0).equals(certa)) throw new Exception("a capa seria " + r.name(0) + ", e é " + certa);
    if (cedo == 0 ? !r.complete() : !(r.count() == cedo && (!r.complete() || nomes.length == cedo))) throw new Exception(certa + ": certeza com " + r.count() + ", e não com " + cedo);
    while (r.step()) {}
    if (!r.name(0).equals(certa) || r.count() != nomes.length) throw new Exception("a lista inteira dá " + r.name(0));
  }

  /** Um RAR 4 sem compressão, com um arquivo pequeno de cada nome, nesta ordem. */
  private static byte[] rar(boolean bloco, String... nomes) throws Exception {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    out.write(new byte[] {0x52, 0x61, 0x72, 0x21, 0x1a, 7, 0});
    cabeca(out, 0x73, bloco ? 8 : 0, new byte[6]);
    for (int i = 0; i < nomes.length; i++) {
      byte[] nome = nomes[i].getBytes("UTF-8"), dado = (nomes[i] + " ").getBytes("UTF-8");
      java.util.zip.CRC32 soma = new java.util.zip.CRC32();
      soma.update(dado);
      ByteArrayOutputStream h = new ByteArrayOutputStream();
      palavra(h, dado.length, 4);
      palavra(h, dado.length, 4);
      h.write(2);
      palavra(h, soma.getValue(), 4);
      palavra(h, 0x50000000, 4);
      h.write(29);
      h.write(bloco && i > 0 ? 0x33 : 0x30);
      palavra(h, nome.length, 2);
      palavra(h, 0x20, 4);
      h.write(nome);
      cabeca(out, 0x74, 0x8000 | (bloco && i > 0 ? 0x10 : 0), h.toByteArray());
      out.write(dado);
    }
    cabeca(out, 0x7b, 0x4000, new byte[0]);
    return out.toByteArray();
  }

  private static void palavra(ByteArrayOutputStream o, long v, int n) {
    for (int i = 0; i < n; i++) o.write((int) (v >> 8 * i) & 255);
  }

  private static void cabeca(ByteArrayOutputStream out, int tipo, int marcas, byte[] resto) throws Exception {
    ByteArrayOutputStream h = new ByteArrayOutputStream();
    h.write(tipo);
    palavra(h, marcas, 2);
    palavra(h, resto.length + 7, 2);
    h.write(resto);
    java.util.zip.CRC32 soma = new java.util.zip.CRC32();
    soma.update(h.toByteArray());
    palavra(out, soma.getValue() & 0xffff, 2);
    out.write(h.toByteArray());
  }
}
