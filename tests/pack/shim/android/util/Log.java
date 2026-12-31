package android.util;

/** Só no computador: os avisos vão para a tela. */
public class Log {
  public static int w(String t, String m, Throwable e) {
    System.out.println("  aviso: " + m + " " + e);
    return 0;
  }

  public static int w(String t, String m) {
    System.out.println("  aviso: " + m);
    return 0;
  }
}
