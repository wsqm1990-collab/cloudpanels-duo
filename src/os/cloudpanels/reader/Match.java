package os.cloudpanels.reader;

import java.util.*;

/**
 * Which lines of a page are in the balloon under the finger. The assistant tells where each line is, only about; the balloons found on
 * the tablet tell exactly where they are: each line goes to one of them, all at once, so that two that are close do not change places.
 */
final class Match {
  /** A balloon, in parts of the page: where it is, the middle of its letters, and how tall they are. */
  static final class Spot {
    final double x, y, w, h, tx, ty, letter;

    Spot(double x, double y, double w, double h, double tx, double ty, double letter) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      this.tx = tx;
      this.ty = ty;
      this.letter = letter;
    }
  }

  private static final double REACH = .12;

  private Match() {}

  /** How far a point is from a balloon, zero inside, and from its letters; in widths of the page. */
  private static double[] apart(double x, double y, Spot s, double tall) {
    double py = (s.letter > 0 ? s.letter : .01) * .7, px = py * tall;
    double dx = Math.max(Math.max(s.x - px - x, 0), x - s.x - s.w - px), dy = Math.max(Math.max(s.y - py - y, 0), y - s.y - s.h - py);
    return new double[] {Math.hypot(dx, dy * tall), Math.hypot(x - s.tx, (y - s.ty) * tall)};
  }

  /** The cheapest pairs of rows and columns, each one once, where any may stay alone at this price. For each row its column, or -1. */
  static int[] cheapest(double[][] costs, double alone) {
    int rows = costs.length, columns = rows == 0 ? 0 : costs[0].length;
    int[] out = new int[rows];
    Arrays.fill(out, -1);
    if (columns == 0) return out;
    int size = rows + columns;
    double big = 1e9;
    double[] u = new double[size + 1], v = new double[size + 1];
    int[] owner = new int[size + 1], way = new int[size + 1];
    for (int r = 1; r <= size; r++) {
      owner[0] = r;
      int column = 0;
      double[] least = new double[size + 1];
      Arrays.fill(least, Double.POSITIVE_INFINITY);
      boolean[] used = new boolean[size + 1];
      do {
        used[column] = true;
        int row = owner[column], next = 0;
        double delta = Double.POSITIVE_INFINITY;
        for (int c = 1; c <= size; c++) {
          if (used[c]) continue;
          int i = row - 1, j = c - 1;
          double cost = i < rows && j < columns ? Double.isInfinite(costs[i][j]) ? big : costs[i][j] : i < rows ? j - columns == i ? alone : big : j < columns ? i - rows == j ? alone : big : 0;
          double less = cost - u[row] - v[c];
          if (less < least[c]) {
            least[c] = less;
            way[c] = column;
          }
          if (least[c] < delta) {
            delta = least[c];
            next = c;
          }
        }
        for (int c = 0; c <= size; c++)
          if (used[c]) {
            u[owner[c]] += delta;
            v[c] -= delta;
          } else least[c] -= delta;
        column = next;
      } while (owner[column] != 0);
      do {
        int before = way[column];
        owner[column] = owner[before];
        column = before;
      } while (column != 0);
    }
    for (int c = 1; c <= columns; c++) {
      int row = owner[c] - 1;
      if (row >= 0 && row < rows && costs[row][c - 1] < big) out[row] = c - 1;
    }
    return out;
  }

  /** For each line the balloon it is in, or -1. lines: where each one is; null, it is not in a balloon. tall: the height of the page by its width. */
  static int[] owners(List<double[]> lines, List<Spot> found, double tall) {
    double[][] costs = new double[lines.size()][found.size()];
    for (int i = 0; i < costs.length; i++)
      for (int j = 0; j < found.size(); j++) {
        double[] at = lines.get(i), d = at == null ? null : apart(at[0], at[1], found.get(j), tall);
        costs[i][j] = d == null || d[0] > REACH ? Double.POSITIVE_INFINITY : d[0] + d[1] * .25;
      }
    int[] owner = cheapest(costs, REACH * .75);
    // One left over that is inside of a balloon that has another: two balloons found as one, or one read as two lines.
    for (int i = 0; i < owner.length; i++) if (owner[i] < 0 && lines.get(i) != null) owner[i] = under(found, lines.get(i)[0], lines.get(i)[1], tall);
    return owner;
  }

  /** The balloon under a point, or -1. */
  static int under(List<Spot> found, double x, double y, double tall) {
    int best = -1;
    double least = Double.POSITIVE_INFINITY;
    for (int i = 0; i < found.size(); i++) {
      double[] d = apart(x, y, found.get(i), tall);
      if (d[0] != 0 || d[1] >= least) continue;
      least = d[1];
      best = i;
    }
    return best;
  }

  /** The nearest line to a point, among the ones without a balloon or among all, no farther than so much. */
  private static int nearest(List<double[]> lines, int[] owner, boolean free, double x, double y, double tall, double most) {
    int best = -1;
    double least = Double.POSITIVE_INFINITY;
    for (int i = 0; i < lines.size(); i++) {
      double[] at = lines.get(i);
      if (at == null || free && owner[i] >= 0) continue;
      double d = Math.hypot(at[0] - x, (at[1] - y) * tall);
      if (d >= least) continue;
      least = d;
      best = i;
    }
    return least <= most ? best : -1;
  }

  /** The lines under the finger, in the order they are read. */
  static List<Integer> at(List<double[]> lines, List<Spot> found, double x, double y, double tall) {
    List<Integer> out = new ArrayList<>();
    int[] owner = owners(lines, found, tall);
    int one;
    if (found.isEmpty()) one = nearest(lines, owner, false, x, y, tall, .2);
    else {
      int under = under(found, x, y, tall);
      if (under >= 0) {
        for (int i = 0; i < owner.length; i++) if (owner[i] == under) out.add(i);
        if (!out.isEmpty()) return out;
        one = nearest(lines, owner, true, x, y, tall, .08);
      } else {
        // One that was not found, as many a coloured one.
        one = nearest(lines, owner, true, x, y, tall, .2);
        if (one < 0) one = nearest(lines, owner, false, x, y, tall, .1);
      }
    }
    if (one >= 0) out.add(one);
    return out;
  }
}
