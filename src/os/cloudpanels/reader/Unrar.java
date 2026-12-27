package os.cloudpanels.reader;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * Decompresses one page of a RAR straight into memory: RAR 5, and the common kind of RAR 4. A page
 * never depends on the pages before it (solid archives are refused earlier), so the page itself is the
 * dictionary. Written for a slow processor: the usual case, a byte as it is, stays in local variables.
 */
final class Unrar {
  /** RAR 4 may also hold small programs or a text model. Rare in comics: left to the big library. */
  static final class Unusual extends IOException {}

  /** A canonical Huffman code: short codes by table, the rest by comparing with the limits. */
  private static final class Code {
    final int bits;
    final int[] limit = new int[16], first = new int[16];
    final short[] symbol, quick;

    Code(int size, int bits) {
      this.bits = bits;
      symbol = new short[size];
      quick = new short[1 << bits];
    }

    void set(byte[] lengths, int from) {
      int size = symbol.length;
      int[] count = new int[16], next = new int[16];
      for (int i = 0; i < size; i++) count[lengths[from + i]]++;
      count[0] = 0;
      for (int i = 1, upper = 0; i < 16; i++) {
        upper += count[i];
        limit[i] = upper << (16 - i);
        upper <<= 1;
        first[i] = next[i] = first[i - 1] + count[i - 1];
      }
      Arrays.fill(symbol, (short) 0);
      for (int i = 0; i < size; i++)
        if (lengths[from + i] != 0) symbol[next[lengths[from + i]]++] = (short) i;
      int len = 1;
      for (int c = 0; c < quick.length; c++) {
        int field = c << (16 - bits);
        while (len <= bits && field >= limit[len]) len++;
        if (len > bits) quick[c] = 0;
        else {
          int at = first[len] + ((field - limit[len - 1]) >>> (16 - len));
          quick[c] = (short) (at < size ? symbol[at] << 4 | len : 0);
        }
      }
    }
  }

  private static final int LITERAL = 256 << 4, QUICK = 11;

  private final byte[] in;
  private final int end;
  private int pos, hold, held; // hold: the next `held` bits, from its highest one.
  private final Code literals, distances, low, repeats, lengths = new Code(20, 7);
  private int blockEnd = Integer.MAX_VALUE;
  private boolean last;
  private byte[] table;

  private Unrar(byte[] in, int from, int packed, int l, int d, int o, int r) {
    this.in = in;
    pos = from;
    end = from + packed;
    literals = new Code(l, QUICK);
    distances = new Code(d, 7);
    low = new Code(o, 7);
    repeats = new Code(r, 7);
    table = new byte[l + d + o + r];
  }

  /** in: the compressed bytes from `from`, followed by at least 8 spare ones. */
  static byte[] five(byte[] in, int from, int packed, int size) throws IOException {
    ArchiveIndex.check(packed > 0 && size > 0 && in.length >= from + packed + 8);
    return new Unrar(in, from, packed, 306, 64, 16, 44).unpack5(size);
  }

  static byte[] four(byte[] in, int from, int packed, int size) throws IOException {
    ArchiveIndex.check(packed > 0 && size > 0 && in.length >= from + packed + 8);
    return new Unrar(in, from, packed, 299, 60, 17, 28).unpack4(size);
  }

  // ---- Bits ------------------------------------------------------------------

  private void fill() {
    while (held <= 24) {
      hold |= (pos < in.length ? in[pos] & 255 : 0) << (24 - held);
      pos++;
      held += 8;
    }
  }

  private int take(int n) {
    if (n == 0) return 0;
    if (n > 16) return take(n - 16) << 16 | take(16);
    fill();
    int v = hold >>> (32 - n);
    hold <<= n;
    held -= n;
    return v;
  }

  private int next(Code c) {
    fill();
    int e = c.quick[hold >>> (32 - c.bits)], len;
    if (e != 0) {
      len = e & 15;
      hold <<= len;
      held -= len;
      return e >>> 4;
    }
    int field = hold >>> 16 & 0xfffe;
    len = c.bits + 1;
    while (len < 15 && field >= c.limit[len]) len++;
    int at = c.first[len] + ((field - c.limit[len - 1]) >>> (16 - len));
    hold <<= len;
    held -= len;
    return at >= 0 && at < c.symbol.length ? c.symbol[at] : 0;
  }

  /** To the start of the next whole byte. */
  private void align() {
    pos -= held / 8;
    hold = held = 0;
  }

  /** The code lengths of the four codes, themselves in a code. add: they are changes to the last. */
  private void tables(boolean add) throws IOException {
    byte[] t = new byte[20];
    for (int i = 0; i < 20; i++) {
      int len = take(4);
      if (len == 15) {
        int zeros = take(4);
        if (zeros > 0) {
          i += zeros + 1; // zeros + 2 of them, one counted by the loop.
          continue;
        }
      }
      t[i] = (byte) len;
    }
    lengths.set(t, 0);
    t = new byte[table.length];
    for (int i = 0; i < t.length; ) {
      ArchiveIndex.check(pos - held / 8 <= end);
      int n = next(lengths);
      if (n < 16) {
        t[i] = (byte) (add ? n + table[i] & 15 : n);
        i++;
        continue;
      }
      int run = (n & 1) == 0 ? take(3) + 3 : take(7) + 11;
      byte value = 0;
      if (n < 18) {
        ArchiveIndex.check(i > 0);
        value = t[i - 1];
      }
      while (run-- > 0 && i < t.length) t[i++] = value;
    }
    table = t;
    int at = 0;
    for (Code c : new Code[] {literals, distances, low, repeats}) {
      c.set(t, at);
      at += c.symbol.length;
    }
  }

  // ---- RAR 5 -----------------------------------------------------------------

  private void block5() throws IOException {
    align();
    ArchiveIndex.check(pos + 3 <= end);
    int flags = in[pos] & 255, sum = in[pos + 1] & 255, n = (flags >> 3 & 3) + 1, size = 0;
    ArchiveIndex.check(n < 4 && pos + 2 + n <= end);
    for (int i = 0; i < n; i++) size |= (in[pos + 2 + i] & 255) << (8 * i);
    ArchiveIndex.check((0x5a ^ flags ^ size & 255 ^ size >> 8 & 255 ^ size >> 16 & 255) == sum);
    pos += 2 + n;
    ArchiveIndex.check(size > 0 && size <= end - pos);
    blockEnd = (pos + size - 1) * 8 + (flags & 7) + 1;
    last = (flags & 0x40) != 0;
    if ((flags & 0x80) != 0) tables(false);
  }

  private int length5(int slot) {
    if (slot < 8) return 2 + slot;
    int bits = slot / 4 - 1;
    return 2 + ((4 | slot & 3) << bits) + take(bits);
  }

  private byte[] unpack5(int size) throws IOException {
    final byte[] out = new byte[size], in = this.in;
    final short[] quick = literals.quick;
    ArrayList<int[]> filters = null;
    int o = 0, d0 = 0, d1 = 0, d2 = 0, d3 = 0, lastLength = 0;
    block5();
    while (true) {
      while (pos * 8 - held >= blockEnd) {
        ArchiveIndex.check(!last);
        block5();
      }
      // Bytes as they are, one after another: most of a picture.
      int p = pos, h = hold, n = held, stopBits = blockEnd, e;
      while (true) {
        while (n <= 24) {
          h |= (in[p++] & 255) << (24 - n);
          n += 8;
        }
        e = quick[h >>> (32 - QUICK)];
        if (e == 0 || e >= LITERAL) break;
        int len = e & 15;
        h <<= len;
        n -= len;
        out[o++] = (byte) (e >> 4);
        if (o == size || p * 8 - n >= stopBits) break;
      }
      pos = p;
      hold = h;
      held = n;
      if (o == size) break;
      if (e != 0 && e < LITERAL) continue; // The block ended.
      int s = next(literals), length, distance;
      if (s < 256) {
        out[o++] = (byte) s;
        if (o == size) break;
        continue;
      }
      if (s >= 262) {
        length = length5(s - 262);
        int slot = next(distances);
        distance = 1;
        if (slot < 4) distance += slot;
        else {
          int bits = slot / 2 - 1;
          distance += (2 | slot & 1) << bits;
          if (bits < 4) distance += take(bits);
          else {
            if (bits > 4) distance += take(bits - 4) << 4;
            distance += next(low);
          }
        }
        if (distance > 0x100) length++;
        if (distance > 0x2000) length++;
        if (distance > 0x40000) length++;
        d3 = d2;
        d2 = d1;
        d1 = d0;
        d0 = distance;
        lastLength = length;
      } else if (s == 256) {
        int start = data(), size0 = data(), type = take(3), channels = type == 0 ? take(5) + 1 : 0;
        ArchiveIndex.check(type < 4 && start >= 0 && size0 >= 0 && start <= size - o);
        if (filters == null) filters = new ArrayList<>();
        filters.add(new int[] {o + start, Math.min(size0, size - o - start), type, channels});
        continue;
      } else if (s == 257) {
        length = lastLength;
        distance = d0;
        if (length == 0) continue;
      } else {
        distance = s == 258 ? d0 : s == 259 ? d1 : s == 260 ? d2 : d3;
        if (s > 260) d3 = d2;
        if (s > 259) d2 = d1;
        if (s > 258) d1 = d0;
        d0 = distance;
        length = lastLength = length5(next(repeats));
      }
      o = copy(out, o, length, distance);
      if (o == size) break;
    }
    if (filters != null) for (int[] f : filters) apply(out, f);
    return out;
  }

  private static int copy(byte[] out, int o, int length, int distance) throws IOException {
    ArchiveIndex.check(distance > 0 && distance <= o);
    int stop = Math.min(out.length, o + length);
    if (length > 16 && distance >= length) System.arraycopy(out, o - distance, out, o, stop - o);
    else for (int i = o, j = o - distance; i < stop; ) out[i++] = out[j++];
    return stop;
  }

  private int data() {
    int n = take(2) + 1, v = 0;
    for (int i = 0; i < n; i++) v |= take(8) << (8 * i);
    return v;
  }

  // Matches always refer to the bytes before filtering, so the filters can wait for the end.
  private static void apply(byte[] b, int[] f) {
    int at = f[0], n = f[1], type = f[2];
    if (type == 0) {
      byte[] src = Arrays.copyOfRange(b, at, at + n);
      for (int c = 0, i = 0; c < f[3]; c++) {
        byte v = 0;
        for (int k = c; k < n; k += f[3]) b[at + k] = v -= src[i++];
      }
    } else if (type == 3) {
      for (int k = 0; k + 3 < n; k += 4) {
        int p = at + k;
        if ((b[p + 3] & 255) != 0xeb) continue;
        int v = (b[p] & 255 | (b[p + 1] & 255) << 8 | (b[p + 2] & 255) << 16) - p / 4;
        b[p] = (byte) v;
        b[p + 1] = (byte) (v >> 8);
        b[p + 2] = (byte) (v >> 16);
      }
    } else {
      for (int k = 0; k + 4 < n; ) {
        int c = b[at + k++] & 255;
        if (c != 0xe8 && (type != 2 || c != 0xe9)) continue;
        int p = at + k, offset = p & 0xffffff;
        int v = b[p] & 255 | (b[p + 1] & 255) << 8 | (b[p + 2] & 255) << 16 | b[p + 3] << 24;
        int w = v;
        if (v < 0) {
          if (v + offset >= 0) w = v + 0x1000000;
        } else if (v < 0x1000000) w = v - offset;
        if (w != v) for (int i = 0; i < 4; i++) b[p + i] = (byte) (w >> (8 * i));
        k += 4;
      }
    }
  }

  // ---- RAR 4 (made by WinRAR 2.9 to 4) ----------------------------------------

  private static final int[] SIZES = {
    0, 1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 14, 16, 20, 24, 28, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224
  };
  private static final int[] SHORT = {0, 4, 8, 16, 32, 64, 128, 192}, SHORT_BITS = {2, 2, 3, 4, 5, 6, 6, 6};
  private static final int[] PLACES = new int[60], PLACE_BITS = new int[60];

  static {
    int[] many = {4, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 14, 0, 12};
    for (int bits = 0, slot = 0, at = 0; bits < many.length; bits++)
      for (int i = 0; i < many[bits]; i++, at += 1 << bits) {
        PLACES[slot] = at;
        PLACE_BITS[slot++] = bits;
      }
  }

  private void block4() throws IOException {
    align();
    ArchiveIndex.check(pos + 2 < end);
    if (take(1) != 0) throw new Unusual();
    tables(take(1) != 0);
  }

  private static int extra4(int slot) {
    return slot < 8 ? 0 : slot / 4 - 1;
  }

  private byte[] unpack4(int size) throws IOException {
    final byte[] out = new byte[size], in = this.in;
    final short[] quick = literals.quick;
    int o = 0, d0 = 0, d1 = 0, d2 = 0, d3 = 0, lastLength = 0, lastLow = 0, sameLow = 0;
    final int most = Math.min(in.length, end + 8);
    block4();
    while (o < size) {
      int p = pos, h = hold, n = held, e;
      while (true) {
        while (n <= 24) {
          h |= (p < most ? in[p] & 255 : 0) << (24 - n);
          p++;
          n += 8;
        }
        e = quick[h >>> (32 - QUICK)];
        if (e == 0 || e >= LITERAL) break;
        int len = e & 15;
        h <<= len;
        n -= len;
        out[o++] = (byte) (e >> 4);
        if (o == size) return out;
      }
      pos = p;
      hold = h;
      held = n;
      ArchiveIndex.check(p - n / 8 <= end);
      int s = next(literals), length, distance;
      if (s < 256) {
        out[o++] = (byte) s;
        continue;
      }
      if (s >= 271) {
        s -= 271;
        length = SIZES[s] + 3 + take(extra4(s));
        int slot = next(distances), bits = PLACE_BITS[slot];
        distance = PLACES[slot] + 1;
        if (slot > 9) {
          if (bits > 4) distance += take(bits - 4) << 4;
          if (sameLow > 0) {
            sameLow--;
            distance += lastLow;
          } else {
            int v = next(low);
            if (v == 16) sameLow = 15;
            else lastLow = v;
            distance += lastLow;
          }
        } else distance += take(bits);
        if (distance >= 0x2000) length++;
        if (distance >= 0x40000) length++;
        d3 = d2;
        d2 = d1;
        d1 = d0;
        d0 = distance;
        lastLength = length;
      } else if (s == 256) {
        ArchiveIndex.check(take(1) != 0); // Otherwise the file would end here, too short.
        block4();
        lastLow = sameLow = 0;
        continue;
      } else if (s == 257) {
        throw new Unusual();
      } else if (s == 258) {
        length = lastLength;
        distance = d0;
        if (length == 0) continue;
      } else if (s < 263) {
        distance = s == 259 ? d0 : s == 260 ? d1 : s == 261 ? d2 : d3;
        if (s > 261) d3 = d2;
        if (s > 260) d2 = d1;
        if (s > 259) d1 = d0;
        d0 = distance;
        int slot = next(repeats);
        length = lastLength = SIZES[slot] + 2 + take(extra4(slot));
      } else {
        s -= 263;
        distance = SHORT[s] + 1 + take(SHORT_BITS[s]);
        length = lastLength = 2;
        d3 = d2;
        d2 = d1;
        d1 = d0;
        d0 = distance;
      }
      o = copy(out, o, length, distance);
    }
    return out;
  }
}
