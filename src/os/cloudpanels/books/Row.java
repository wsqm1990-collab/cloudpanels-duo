package os.cloudpanels.books;

import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/**
 * Many things in order, each one where its name puts it. To put all of them in order is long work: it is done once, away from the
 * screen; and then only the ones that changed look for their place again.
 */
final class Row<T> {
  interface Name<T> {
    String of(T x);
  }

  /** One of them, and the name that it had when it got its place. */
  static final class Spot<T> {
    final T x;
    final String by;

    Spot(T x, String by) {
      this.x = x;
      this.by = by;
    }
  }

  private static final Comparator<Spot<?>> BY = (a, b) -> ArchiveIndex.order(a.by, b.by);
  /** More than these find their place faster all together. */
  private static final int FEW = 40;
  private final Name<T> name;
  private List<Spot<T>> in = new ArrayList<>();
  private final List<T> loose = new ArrayList<>();

  Row(Name<T> name) {
    this.name = name;
  }

  /** The long work. The ones of the same name stay as they came. */
  static <T> List<Spot<T>> sort(Collection<T> l, Name<T> name) {
    List<Spot<T>> out = new ArrayList<>(l.size());
    for (T x : l) out.add(new Spot<>(x, name.of(x)));
    Collections.sort(out, BY);
    return out;
  }

  /** A new one: its place is found when somebody asks. */
  void comes(T x) {
    loose.add(x);
  }

  /** New ones, already in order among them. */
  void come(List<Spot<T>> l) {
    if (in.isEmpty()) {
      in = new ArrayList<>(l);
      return;
    }
    List<Spot<T>> out = new ArrayList<>(in.size() + l.size());
    int i = 0, j = 0, n = in.size(), m = l.size();
    while (i < n && j < m) out.add(BY.compare(in.get(i), l.get(j)) <= 0 ? in.get(i++) : l.get(j++));
    while (i < n) out.add(in.get(i++));
    while (j < m) out.add(l.get(j++));
    in = out;
  }

  /** All of them, in order. */
  List<T> all() {
    int n = 0;
    for (int i = 0; i < in.size(); i++) {
      Spot<T> s = in.get(i);
      if (!s.by.equals(name.of(s.x))) loose.add(s.x); // It has another name now.
      else {
        if (n < i) in.set(n, s);
        n++;
      }
    }
    if (n < in.size()) in.subList(n, in.size()).clear();
    if (loose.size() > FEW) come(sort(loose, name));
    else
      for (T x : loose) {
        Spot<T> s = new Spot<>(x, name.of(x));
        int at = Collections.binarySearch(in, s, BY);
        in.add(at < 0 ? -at - 1 : at, s);
      }
    loose.clear();
    List<T> out = new ArrayList<>(in.size());
    for (int i = 0; i < in.size(); i++) out.add(in.get(i).x);
    return out;
  }

  /** What came within this time of the one before came together with it. */
  private static final long TOGETHER = 60000;

  /**
   * The last ones first. The ones that came together stay in the order that they have: all of them get the hour of the last of them, so
   * that each one has only one place, whatever it is compared with. alone: its hour is its own.
   */
  static <T> List<T> late(List<T> l, long[] when, boolean[] alone) {
    int n = l.size(), m = 0;
    long[] s = new long[n];
    for (int i = 0; i < n; i++) if (!alone[i]) s[m++] = when[i];
    Arrays.sort(s, 0, m);
    long[] as = new long[m];
    for (int i = m - 1; i >= 0; i--) as[i] = i < m - 1 && s[i + 1] - s[i] <= TOGETHER ? as[i + 1] : s[i];
    final long[] at = new long[n];
    List<Integer> order = new ArrayList<>(n);
    for (int i = 0; i < n; i++) {
      at[i] = alone[i] ? when[i] : as[Arrays.binarySearch(s, 0, m, when[i])];
      order.add(i);
    }
    Collections.sort(order, (a, b) -> Long.compare(at[b], at[a]));
    List<T> out = new ArrayList<>(n);
    for (int i : order) out.add(l.get(i));
    return out;
  }
}
