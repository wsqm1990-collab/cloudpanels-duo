package os.cloudpanels.cloude;

/** No computador não há jogo aberto: ninguém espera. */
public final class Calm {
  public interface Will {
    boolean on();
  }

  public static boolean rest(android.content.Context c, Will w) {
    return w == null || w.on();
  }

  public static void moving() {}

  public static boolean still() {
    return true;
  }
}
