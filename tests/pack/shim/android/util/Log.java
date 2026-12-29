package android.util;

public class Log {
  public static int w(String t, String m, Throwable e) {
    System.out.println("  aviso " + m + ": " + e);
    return 0;
  }
}
