package os.cloudpanels.brisa;

import java.io.IOException;
import java.util.*;

/** The compact lists that Apple's apps save, and the objects filed inside them. Only reads. */
final class Plist {
  /** A pointer to another object of the same file. */
  static final class Ref {
    final int at;

    Ref(int at) {
      this.at = at;
    }
  }

  private static final int DEEP = 24, MANY = 200000;
  private final byte[] b;
  private final int width, refs;
  private final int[] where;
  private int made;

  private Plist(byte[] b) throws IOException {
    this.b = b;
    ok(b.length > 40 && new String(b, 0, 8, "US-ASCII").equals("bplist00"));
    int t = b.length - 32;
    width = b[t + 6];
    refs = b[t + 7];
    long n = number(t + 8, 8), table = number(t + 24, 8);
    ok(width >= 1 && width <= 8 && refs >= 1 && refs <= 4 && n > 0 && n < MANY && table >= 8 && table + n * width <= t);
    where = new int[(int) n];
    for (int i = 0; i < n; i++) {
      long w = number((int) table + i * width, width);
      ok(w >= 8 && w < table);
      where[i] = (int) w;
    }
  }

  static boolean is(byte[] b) {
    return b.length > 40 && b[0] == 'b' && b[1] == 'p' && b[2] == 'l' && b[3] == 'i' && b[4] == 's' && b[5] == 't';
  }

  static Object read(byte[] b) throws IOException {
    Plist p = new Plist(b);
    return p.object((int) p.number(b.length - 16, 8), 0);
  }

  /** The main object of an archive, with the names of its fields; what it points to goes in its place. */
  static Map<String, Object> filed(byte[] b) throws IOException {
    Object all = read(b);
    ok(all instanceof Map);
    Object list = ((Map<?, ?>) all).get("$objects"), top = ((Map<?, ?>) all).get("$top");
    ok(list instanceof List && top instanceof Map);
    List<?> objects = (List<?>) list;
    Object root = ((Map<?, ?>) top).get("root");
    ok(root instanceof Ref && ((Ref) root).at < objects.size() && objects.get(((Ref) root).at) instanceof Map);
    Map<String, Object> out = new HashMap<>();
    for (Map.Entry<?, ?> e : ((Map<?, ?>) objects.get(((Ref) root).at)).entrySet()) {
      Object v = e.getValue();
      if (v instanceof Ref) v = ((Ref) v).at < objects.size() ? objects.get(((Ref) v).at) : null;
      if (v != null && !"$null".equals(v)) out.put(String.valueOf(e.getKey()), v);
    }
    return out;
  }

  private static void ok(boolean yes) throws IOException {
    if (!yes) throw new IOException("lista");
  }

  private long number(int at, int size) throws IOException {
    ok(at >= 0 && at + size <= b.length);
    long v = 0;
    for (int i = 0; i < size; i++) v = v << 8 | b[at + i] & 255;
    return v;
  }

  private Object object(int i, int depth) throws IOException {
    ok(i >= 0 && i < where.length && depth < DEEP && ++made < MANY);
    int at = where[i], kind = b[at] >> 4 & 15, low = b[at] & 15;
    at++;
    switch (kind) {
      case 0:
        return low == 8 ? Boolean.FALSE : low == 9 ? Boolean.TRUE : null;
      case 1:
        ok(low <= 4);
        return low == 4 ? number(at + 8, 8) : number(at, 1 << low);
      case 2:
        ok(low == 2 || low == 3);
        return low == 2 ? (double) Float.intBitsToFloat((int) number(at, 4)) : Double.longBitsToDouble(number(at, 8));
      case 3:
        return Double.longBitsToDouble(number(at, 8));
      case 8: {
        long to = low < 8 ? number(at, low + 1) : -1;
        ok(to >= 0 && to < MANY);
        return new Ref((int) to);
      }
    }
    int n = low;
    if (low == 15) {
      ok((b[at] >> 4 & 15) == 1 && (b[at] & 15) <= 3);
      int size = 1 << (b[at] & 15);
      long many = number(at + 1, size);
      ok(many >= 0 && many < b.length);
      n = (int) many;
      at += 1 + size;
    }
    switch (kind) {
      case 4:
        ok(at + n <= b.length);
        return Arrays.copyOfRange(b, at, at + n);
      case 5:
        ok(at + n <= b.length);
        return new String(b, at, n, "US-ASCII");
      case 6:
        ok(at + n * 2L <= b.length);
        return new String(b, at, n * 2, "UTF-16BE");
      case 10:
      case 12: {
        ok(at + (long) n * refs <= b.length);
        List<Object> l = new ArrayList<>();
        for (int k = 0; k < n; k++) l.add(object((int) number(at + k * refs, refs), depth + 1));
        return l;
      }
      case 13: {
        ok(at + 2L * n * refs <= b.length);
        Map<Object, Object> m = new HashMap<>();
        for (int k = 0; k < n; k++) m.put(object((int) number(at + k * refs, refs), depth + 1), object((int) number(at + (n + k) * refs, refs), depth + 1));
        return m;
      }
      default:
        throw new IOException("lista");
    }
  }
}
