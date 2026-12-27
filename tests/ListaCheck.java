package os.cloudpanels.brisa;

import java.nio.file.*;
import java.util.*;

/** As listas compactas da Apple, onde ficam os pincéis do Procreate: lidas certo, e sem travar com as estragadas. */
public final class ListaCheck {
  public static void main(String[] a) throws Exception {
    byte[] b = Files.readAllBytes(Paths.get(a[0]));
    Map<String, Object> f = Plist.filed(b);
    is("Triângulo ✎".equals(f.get("name")), "nome: " + f.get("name"));
    is(Math.abs(((Number) f.get("plotSpacing")).doubleValue() - .9) < 1e-9, "espaço");
    is(((Number) f.get("shapeCount")).intValue() == 3, "marcas");
    is(Math.abs(((Number) f.get("dynamicsJitterHue")).doubleValue() - .25) < 1e-9, "matiz");
    is(Boolean.FALSE.equals(f.get("shapeInverted")), "invertida");
    is(!f.containsKey("bundledShapePath"), "o que é nada não entra");
    Random r = new Random(5);
    int read = 0;
    for (int i = 0; i < 60000; i++) {
      byte[] c = b.clone();
      for (int k = 0; k <= i % 7; k++) c[r.nextInt(c.length)] = (byte) r.nextInt(256);
      if (i % 5 == 0) c = Arrays.copyOf(c, r.nextInt(c.length));
      try {
        Plist.filed(c);
        read++;
      } catch (java.io.IOException refused) {
        continue;
      }
    }
    System.out.println("listas da Apple: certas, e 60000 estragadas sem travar (" + read + " ainda se liam)");
  }

  private static void is(boolean yes, String what) {
    if (!yes) throw new AssertionError(what);
  }
}
