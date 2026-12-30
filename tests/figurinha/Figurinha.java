import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** A tesoura dos desenhos dele: o que é papel sai, o branco de dentro fica, e a foto vira um círculo. */
public final class Figurinha {
  static int certos, falhas;

  static void ve(String nome, boolean ok, Object como) {
    if (ok) certos++;
    else {
      falhas++;
      System.out.println("FALHA " + nome + ": " + como);
    }
  }

  static int[] folha(int w, int h, int cor) {
    int[] p = new int[w * h];
    java.util.Arrays.fill(p, cor);
    return p;
  }

  static void anel(int[] p, int w, int cx, int cy, int r, int grosso, int linha, int dentro) {
    for (int i = 0; i < p.length; i++) {
      double d = Math.hypot(i % w - cx, i / w - cy);
      if (d <= r - grosso) {
        if (dentro != 0) p[i] = dentro;
      } else if (d <= r) p[i] = linha;
    }
  }

  static void grava(int[] p, int w, String f) throws Exception {
    if (f == null) return;
    BufferedImage b = new BufferedImage(w, p.length / w, BufferedImage.TYPE_INT_ARGB);
    b.setRGB(0, 0, w, p.length / w, p, 0, w);
    ImageIO.write(b, "png", new File(f));
  }

  public static void main(String[] a) throws Exception {
    Class<?> c = Class.forName("os.cloudpanels.play.Scissors");
    java.lang.reflect.Method pieces = c.getDeclaredMethod("pieces", int[].class, int.class, int.class), edged = c.getDeclaredMethod("edged", int[].class, int.class, int.class);
    pieces.setAccessible(true);
    edged.setAccessible(true);
    // Um anel preto com branco dentro, num papel creme: o creme de fora sai, o branco de dentro fica.
    int w = 200, h = 160;
    int[] p = folha(w, h, 0xfff7f1e3);
    anel(p, w, 100, 80, 50, 6, 0xff101010, 0xffffffff);
    int[] onde = (int[]) pieces.invoke(null, p, w, h);
    ve("o papel saiu", p[0] == 0 && p[80 * w + 20] == 0, Integer.toHexString(p[0]));
    ve("o branco de dentro ficou", p[80 * w + 100] == 0xffffffff, Integer.toHexString(p[80 * w + 100]));
    ve("de onde até onde", onde[0] >= 49 && onde[0] <= 51 && onde[2] >= 150 && onde[2] <= 152 && onde[1] >= 29 && onde[3] <= 132, java.util.Arrays.toString(onde));
    // O mesmo sem fundo nenhum.
    p = folha(w, h, 0);
    anel(p, w, 60, 60, 30, 6, 0xffd8433c, 0);
    onde = (int[]) pieces.invoke(null, p, w, h);
    ve("já estava recortado", p[60 * w + 60] == 0 && onde[0] == 30 && onde[2] == 91, java.util.Arrays.toString(onde));
    // Uma foto, sem papel em volta: um círculo.
    p = new int[w * h];
    for (int i = 0; i < p.length; i++) p[i] = 0xff000000 | (i % w * 255 / w) << 16 | (i / w * 255 / h) << 8 | (i * 31 & 255);
    onde = (int[]) pieces.invoke(null, p, w, h);
    ve("a foto vira um círculo", p[0] >>> 24 == 0 && p[80 * w + 100] >>> 24 == 255 && onde[2] - onde[0] >= 158 && onde[2] - onde[0] <= 161, java.util.Arrays.toString(onde));
    // Um papel vazio não dá em nada.
    ve("papel vazio", pieces.invoke(null, folha(w, h, 0xffffffff), w, h) == null, "não era para haver nada");
    ve("nada", pieces.invoke(null, folha(w, h, 0), w, h) == null, "não era para haver nada");
    // Um desenho que toca a borda do papel não some.
    p = folha(w, h, 0xffffffff);
    for (int y = 40; y < 120; y++) for (int x = 0; x < 90; x++) p[y * w + x] = 0xff2f86d6;
    onde = (int[]) pieces.invoke(null, p, w, h);
    ve("o que toca a borda fica", onde != null && onde[0] == 0 && onde[2] == 90 && p[80 * w + 10] == 0xff2f86d6, java.util.Arrays.toString(onde));
    // A borda branca em volta, com a largura certa, e o desenho igual por dentro.
    int s = 60;
    p = folha(s, s, 0);
    for (int y = 20; y < 40; y++) for (int x = 20; x < 40; x++) p[y * s + x] = 0xff123456;
    int[] o = (int[]) edged.invoke(null, p, s, 5);
    ve("o desenho igual por dentro", o[30 * s + 30] == 0xff123456, Integer.toHexString(o[30 * s + 30]));
    ve("branco em volta", o[30 * s + 16] == 0xffffffff && o[30 * s + 44 - 1] == 0xffffffff, Integer.toHexString(o[30 * s + 16]));
    ve("e mais nada depois", o[30 * s + 13] == 0 && o[0] == 0, Integer.toHexString(o[30 * s + 13]));
    if (a.length > 0) grava(o, s, a[0]);
    // Milhares de folhas sorteadas: nenhuma derruba.
    java.util.Random r = new java.util.Random(3);
    for (int n = 0; n < 3000; n++) {
      int lw = 1 + r.nextInt(40), lh = 1 + r.nextInt(40);
      int[] q = folha(lw, lh, r.nextInt(3) == 0 ? 0 : 0xff000000 | r.nextInt(1 << 24));
      for (int k = r.nextInt(lw * lh + 1); k > 0; k--) q[r.nextInt(q.length)] = r.nextInt(4) == 0 ? 0 : r.nextInt();
      int[] v = (int[]) pieces.invoke(null, q, lw, lh);
      ve("dentro da folha", v == null || v[0] >= 0 && v[1] >= 0 && v[2] <= lw && v[3] <= lh && v[0] < v[2] && v[1] < v[3], lw + "x" + lh);
    }
    System.out.println("Figurinhas: " + certos + " certos, " + falhas + " falhas");
    if (falhas > 0) System.exit(1);
  }
}
