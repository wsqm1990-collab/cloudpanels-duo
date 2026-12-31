package os.cloudpanels.play;

/** Só no computador: conta o que o polegar sentiria. */
final class Feel {
  static final int FACE = 0, ABOVE = 1, CROSS = 2, MIDDLE = 3, COMBO = 4, CHAIN = 5, OWN = 6;
  int downs, ups, leans, rims, slids;

  static int stronger(int a, int b) {
    return Math.max(a, b);
  }

  void down(int kind) {
    downs++;
  }

  void up(int kind, long held) {
    ups++;
  }

  void lean() {
    leans++;
  }

  void rim() {
    rims++;
  }

  void slid() {
    slids++;
  }

  void hands(Object d) {}
}
