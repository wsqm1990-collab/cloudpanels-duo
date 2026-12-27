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
    System.out.println("RAR OK " + good);
  }
}
