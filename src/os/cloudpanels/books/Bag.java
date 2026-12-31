package os.cloudpanels.books;

import java.io.*;
import java.nio.charset.Charset;
import java.util.*;
import java.util.zip.*;
import os.cloudpanels.reader.ArchiveIndex;

/** A .zip, on the tablet or far away: the names of what it has, and any of them without the others. */
final class Bag {
  private static final class One {
    String name;
    long at;
    int size, packed, how;
    boolean locked;
  }

  private static final Charset UTF = Charset.forName("UTF-8");
  private final ArchiveIndex.Source from;
  private final Map<String, One> all = new LinkedHashMap<>();
  /** The same names in small letters, for the books whose links do not agree with them. */
  private final Map<String, One> loose = new HashMap<>();

  Bag(ArchiveIndex.Source s) throws Exception {
    from = s;
    long total = s.size();
    if (total < 22) throw new IOException("format");
    int len = (int) Math.min(total, 65557), p = len - 22;
    byte[] tail = s.part(total - len, len);
    while (p >= 0 && (word(tail, p) != 0x06054b50 || p + 22 + two(tail, p + 20) > len)) p--;
    if (p < 0) throw new IOException("format");
    long size = word(tail, p + 12), at = word(tail, p + 16);
    if (size > 24 << 20 || at + size > total) throw new IOException("format");
    // Some have something before the first file: what the end says is then short of the truth.
    long begins = total - len + p - size, shift = begins - at;
    if (shift != 0 && shift < 1 << 20 && shift > 0) at = begins;
    else shift = 0;
    long in = at - (total - len);
    byte[] dir = in >= 0 && in + size <= len ? Arrays.copyOfRange(tail, (int) in, (int) (in + size)) : s.part(at, (int) size);
    for (int i = 0; i + 46 <= dir.length && word(dir, i) == 0x02014b50L; ) {
      int n = two(dir, i + 28), next = i + 46 + n + two(dir, i + 30) + two(dir, i + 32);
      if (i + 46 + n > dir.length) break;
      One o = new One();
      o.name = new String(dir, i + 46, n, UTF).replace('\\', '/');
      o.locked = (two(dir, i + 8) & 1) != 0;
      o.how = two(dir, i + 10);
      o.packed = (int) word(dir, i + 20);
      o.size = (int) word(dir, i + 24);
      o.at = word(dir, i + 42) + shift;
      if (!o.name.endsWith("/")) {
        all.put(o.name, o);
        loose.put(o.name.toLowerCase(Locale.US), o);
      }
      i = next;
    }
    if (all.isEmpty()) throw new IOException("format");
  }

  private static int two(byte[] b, int p) {
    return b[p] & 255 | (b[p + 1] & 255) << 8;
  }

  private static long word(byte[] b, int p) {
    return two(b, p) | (long) two(b, p + 2) << 16;
  }

  Set<String> names() {
    return all.keySet();
  }

  private One find(String name) {
    One o = all.get(name);
    return o != null ? o : loose.get(name.toLowerCase(Locale.US));
  }

  boolean has(String name) {
    return find(name) != null;
  }

  /** How large it is once it is out. */
  int size(String name) {
    One o = find(name);
    return o == null ? 0 : o.size;
  }

  /** Null: there is no such file. */
  byte[] get(String name, int most) throws Exception {
    One o = find(name);
    if (o == null) return null;
    if (o.locked) throw new IOException("locked");
    if (o.size < 0 || o.packed < 0 || o.size > most || o.packed > most) throw new IOException("large");
    if (o.size == 0) return new byte[0];
    long room = from.size() - o.at;
    byte[] b = from.part(o.at, (int) Math.min(room, o.packed + 30L + 2 * o.name.length() + 160));
    if (b.length < 30 || word(b, 0) != 0x04034b50L) throw new IOException("format");
    int first = 30 + two(b, 26) + two(b, 28);
    if (first + o.packed > b.length) {
      if (first + o.packed > room) throw new IOException("format");
      b = from.part(o.at + first, o.packed);
      first = 0;
    }
    if (o.how == 0) return Arrays.copyOfRange(b, first, first + o.size);
    if (o.how != 8) throw new IOException("format");
    byte[] out = new byte[o.size];
    Inflater f = new Inflater(true);
    try {
      f.setInput(b, first, o.packed);
      int n = 0;
      while (n < out.length) {
        int r = f.inflate(out, n, out.length - n);
        if (r <= 0) throw new IOException("format");
        n += r;
      }
    } catch (DataFormatException e) {
      throw new IOException("format");
    } finally {
      f.end();
    }
    return out;
  }
}
