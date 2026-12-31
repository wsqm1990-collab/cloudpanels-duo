package os.cloudpanels.reader;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.CRC32;

/** Obedece ao roteiro fardo.mjs: as HQs fechadas como uma coisa só (CB7 e CBR em bloco), no aparelho e no MEGA. Uso: Fardos pasta link solido4 solido5 */
public final class Fardos {
  private static final Map<String, Bale> todos = new HashMap<>();
  private static final Map<String, Object> fim = Collections.synchronizedMap(new HashMap<>());

  private static String soma(byte[] b) throws Exception {
    StringBuilder s = new StringBuilder();
    for (byte x : java.security.MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x", x));
    return s.substring(0, 16);
  }

  private static String porque(Throwable e) {
    return e instanceof InterruptedIOException ? "parou" : e.getClass().getSimpleName() + ":" + e.getMessage();
  }

  /** Um RAR com os nomes trocados por outros do mesmo tamanho, que terminam como figuras, e as somas dos cabeçalhos certas de novo. */
  private static byte[] figuras(byte[] b) throws Exception {
    boolean cinco = b[6] == 1;
    for (int at = cinco ? 8 : 7; at < b.length - 7; ) {
      CRC32 c = new CRC32();
      if (cinco) {
        int p = at + 4, n = 0;
        for (int k = 0; ; k += 7) {
          n |= (b[p] & 127) << k;
          if (b[p++] >= 0) break;
        }
        int end = p + n;
        long[] v = new long[3];
        int q = p;
        for (int i = 0; i < 2 + 2 && i < 4; i++) {
          long x = 0;
          for (int k = 0; ; k += 7) {
            x |= (long) (b[q] & 127) << k;
            if (b[q++] >= 0) break;
          }
          if (i == 0) v[0] = x; // O que é.
          if (i == 1) v[1] = x; // Os sinais.
          if (i == 1 && (x & 3) == 0) break;
          if (i == ((v[1] & 1) != 0 ? 3 : 2) && (v[1] & 2) != 0) {
            v[2] = x;
            break;
          }
        }
        if (v[0] == 2) nome(b, p, end);
        c.update(b, at + 4, end - at - 4);
        for (int i = 0; i < 4; i++) b[at + i] = (byte) (c.getValue() >> 8 * i);
        at = end + (int) v[2];
      } else {
        int tipo = b[at + 2] & 255, sinais = b[at + 3] & 255 | (b[at + 4] & 255) << 8, n = b[at + 5] & 255 | (b[at + 6] & 255) << 8;
        long mais = (sinais & 0x8000) != 0 ? (b[at + 7] & 255L) | (b[at + 8] & 255L) << 8 | (b[at + 9] & 255L) << 16 | (b[at + 10] & 255L) << 24 : 0;
        if (tipo == 0x7b) break;
        if (tipo == 0x74) nome(b, at, at + n);
        c.update(b, at + 2, n - 2);
        b[at] = (byte) c.getValue();
        b[at + 1] = (byte) (c.getValue() >> 8);
        at += n + mais;
      }
    }
    return b;
  }

  /** O ponto e as letras depois dele, no fim do nome, viram ".jpg" sem mudar o tamanho. */
  private static void nome(byte[] b, int from, int to) {
    for (int i = to - 1; i > from + 4; i--) {
      if (b[i] != '.' || b[i - 1] < 33) continue;
      int end = i + 1;
      while (end < to && (b[end] >= 'a' && b[end] <= 'z' || b[end] >= '0' && b[end] <= '9')) end++;
      if (end - i < 2 || i - 4 < from) continue;
      byte[] f = ".jpg".getBytes();
      System.arraycopy(f, 0, b, end - 4, 4);
      return;
    }
  }

  public static void main(String[] a) throws Exception {
    File dir = new File(a[0]);
    android.content.Context c = new android.content.Context(new File(dir, "app"));
    Map<String, Cloud> longe = new HashMap<>();
    for (Cloud x : Cloud.list(a[1], (n, size) -> true)) longe.put(x.name, x);
    Files.write(new File(dir, "s4.cbr").toPath(), figuras(Files.readAllBytes(new File(a[2]).toPath())));
    Files.write(new File(dir, "s5.cbr").toPath(), figuras(Files.readAllBytes(new File(a[3]).toPath())));
    BufferedReader in = new BufferedReader(new InputStreamReader(System.in, "UTF-8"));
    PrintStream out = new PrintStream(System.out, true, "UTF-8");
    out.println("pronto");
    for (String l; (l = in.readLine()) != null; ) {
      String[] q = l.split("\t");
      Bale b = q.length > 1 ? todos.get(q[1]) : null;
      String r = "ok";
      try {
        switch (q[0]) {
          case "abre": // nome da conversa, arquivo (longe:... ou o caminho), e "lado" quando ninguém está lendo
            boolean la = q[2].startsWith("longe:");
            String id = Integer.toHexString(q[2].hashCode());
            Bale n = Bale.of(c, id, la ? null : new File(q[2]), la ? longe.get(q[2].substring(6)) : null, q.length > 3);
            todos.put(q[1], n);
            StringBuilder s = new StringBuilder().append(n.count());
            for (int i = 0; i < n.count(); i++) s.append('|').append(n.name(i)).append(n.has(i) ? "*" : "");
            r = s.toString();
            break;
          case "inteira": // Está toda aqui, de outro dia?
            boolean lb = q[2].startsWith("longe:");
            Bale w = Bale.whole(c, Integer.toHexString(q[2].hashCode()), lb ? null : new File(q[2]), lb ? longe.get(q[2].substring(6)) : null, false);
            r = String.valueOf(w != null);
            if (w != null) w.close();
            break;
          case "vai":
            b.go(() -> fim.merge("novas " + q[1], 1, (x, y) -> (Integer) x + 1));
            break;
          case "le":
            b.ready();
            long t = System.nanoTime();
            r = soma(b.bytes(Integer.parseInt(q[2]))) + "\t" + (System.nanoTime() - t) / 1000000;
            break;
          case "espera": // O mesmo, sem segurar a conversa.
            b.ready();
            final String chave = q[1] + " " + q[2];
            fim.remove(chave);
            new Thread(() -> {
              try {
                fim.put(chave, soma(b.bytes(Integer.parseInt(q[2]))));
              } catch (Throwable e) {
                fim.put(chave, porque(e));
              }
            }).start();
            break;
          case "veio":
            r = String.valueOf(fim.get(q[1] + " " + q[2]));
            break;
          case "novas":
            r = String.valueOf(fim.get("novas " + q[1]));
            break;
          case "quanto":
            r = b.percent() + "\t" + b.whole();
            break;
          case "aqui":
            StringBuilder v = new StringBuilder();
            for (int i = 0; i < b.count(); i++) v.append(b.has(i) ? '1' : '0');
            r = v.toString();
            break;
          case "larga":
            b.drop();
            break;
          case "capa":
            r = soma(b.alone(Integer.parseInt(q[2])));
            break;
          case "fecha":
            b.close();
            break;
          case "guarda":
            r = Bale.size(c) + "\t" + Saver.reading.get();
            break;
          case "limpa":
            Bale.clear(c);
            break;
          case "acabou": // O volume já foi olhado.
            Bale.over(c);
            break;
          case "some": // O Android precisou do lugar.
            File[] f = new File(c.getCacheDir(), "fardo").listFiles();
            for (File x : f) new File(x, q[1]).delete();
            break;
          case "rar": { // O CBR se diz em bloco?
            Rar k = new Rar(new ArchiveIndex.Local(new File(q[1])));
            r = k.chained() + "\t" + k.old() + "\t" + k.count();
            break;
          }
          case "mao": // Ainda há alguém tirando páginas?
            int vivos = 0;
            for (Thread h : Thread.getAllStackTraces().keySet()) if (h.getName().equals("fardo") || h.getName().equals("corrente")) vivos++;
            r = String.valueOf(vivos);
            break;
          case "fim":
            System.exit(0);
            break;
          default:
            r = "?";
        }
      } catch (Throwable e) {
        r = "erro " + porque(e);
        if (System.getenv("VER") != null) e.printStackTrace();
      }
      out.println(r.replace("\n", " "));
    }
  }
}
