package os.cloudpanels.reader;

import android.os.SystemClock;
import java.util.*;

/**
 * How long things take on this tablet. Only the last times of each kind, in memory, while the app is
 * open: no titles, no folders, no addresses, and nothing is sent anywhere.
 */
public final class Meter {
  public static final String HOME = "Tela inicial",
      OPEN = "Abrir HQ até ver a página",
      TURN = "Virar página",
      FETCH = "Baixar uma página",
      DECODE = "Montar a imagem",
      LIST = "Lista do MEGA",
      STROKE = "Traço: do toque à tela",
      SAVE = "Salvar desenho";

  private static final int KEEP = 60;
  private static final Map<String, ArrayDeque<Integer>> times = new LinkedHashMap<>();
  private static final Map<String, Long> open = new HashMap<>();
  private static long bytes, bytesMs;

  static {
    for (String k : new String[] {HOME, OPEN, TURN, FETCH, DECODE, LIST, STROKE, SAVE})
      times.put(k, new ArrayDeque<>());
  }

  private Meter() {}

  public static synchronized void begin(String kind) {
    open.put(kind, SystemClock.elapsedRealtime());
  }

  /** Counts only what was begun and not dropped meanwhile. */
  public static synchronized void end(String kind) {
    Long t = open.remove(kind);
    if (t != null) add(kind, SystemClock.elapsedRealtime() - t);
  }

  public static synchronized void drop(String kind) {
    open.remove(kind);
  }

  public static synchronized void add(String kind, long ms) {
    ArrayDeque<Integer> q = times.get(kind);
    if (ms < 0 || ms > 600000) return;
    if (q.size() == KEEP) q.removeFirst();
    q.addLast((int) ms);
  }

  static synchronized void received(int n) {
    bytes += n;
  }

  static synchronized void receiving(long ms) {
    bytesMs += ms;
  }

  /** One line for each kind measured: how many, the usual time and the slow ones. */
  public static synchronized List<String[]> lines() {
    List<String[]> out = new ArrayList<>();
    for (Map.Entry<String, ArrayDeque<Integer>> e : times.entrySet()) {
      ArrayList<Integer> v = new ArrayList<>(e.getValue());
      if (v.isEmpty()) continue;
      Collections.sort(v);
      int n = v.size(), middle = v.get((n - 1) / 2), slow = v.get(Math.max(0, (int) Math.ceil(n * .95) - 1));
      out.add(new String[] {e.getKey(), time(middle), time(slow), "" + n});
    }
    return out;
  }

  public static synchronized String speed() {
    return bytesMs < 200 || bytes < 200000
        ? ""
        : String.format(new Locale("pt", "BR"), "%.1f MB/s", bytes / 1048.576 / bytesMs);
  }

  private static String time(int ms) {
    return ms < 1000 ? ms + " ms" : String.format(new Locale("pt", "BR"), "%.1f s", ms / 1000.0);
  }
}
