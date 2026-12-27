package os.cloudpanels.reader;

import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.CRC32;

/** Synthetic RAR5 records with marker payloads. No downloads or external files required. */
public final class RarStoreCheck {
  static byte[] join(byte[]... parts) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (byte[] b : parts) out.write(b, 0, b.length);
    return out.toByteArray();
  }

  static byte[] v(int... numbers) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (int n : numbers) {
      while (n >= 128) {
        out.write((n & 127) | 128);
        n >>>= 7;
      }
      out.write(n);
    }
    return out.toByteArray();
  }

  static byte[] crc(byte[] b) {
    CRC32 crc = new CRC32();
    crc.update(b);
    long x = crc.getValue();
    return new byte[] {(byte) x, (byte) (x >> 8), (byte) (x >> 16), (byte) (x >> 24)};
  }

  static byte[] block(byte[] body) {
    byte[] b = join(v(body.length), body);
    return join(crc(b), b);
  }

  static final byte[] MAGIC = v(82, 97, 114, 33, 26, 7, 1, 0);
  static final byte[] START = join(MAGIC, block(v(1, 0, 0)));
  static final byte[] END = block(v(5, 4, 0));

  static byte[] entry(String title, byte[] data, int method, int flags, byte[] extra)
      throws Exception {
    byte[] name = title.getBytes("UTF-8");
    byte[] h =
        join(
            v(2, flags | 2 | (extra.length > 0 ? 1 : 0)),
            extra.length == 0 ? extra : v(extra.length),
            v(data.length, 6, data.length, 32),
            new byte[4],
            crc(data),
            v(method, 0, name.length),
            name,
            extra);
    return join(block(h), data);
  }

  static final class Memory implements ArchiveIndex.Source {
    final byte[] data;
    int consumed;

    Memory(byte[] data) {
      this.data = data;
    }

    public long size() {
      return data.length;
    }

    public byte[] part(long start, int length) {
      if (start < 0 || length <= 0 || start > data.length - length)
        throw new AssertionError("out of bounds");
      consumed += length;
      return Arrays.copyOfRange(data, (int) start, (int) start + length);
    }
  }

  static int checks;

  static void ok(boolean b) {
    if (!b) throw new AssertionError("check " + (checks + 1));
    checks++;
  }

  static void reject(byte[] data) throws Exception {
    try {
      new RarStore(new Memory(data));
      throw new AssertionError("unexpected acceptance");
    } catch (IOException expected) {
      checks++;
    }
  }

  public static void main(String[] args) throws Exception {
    byte[] a = entry("página10.jpg", v(10, 10), 0, 0, v());
    byte[] b = entry("página2.png", v(2, 2, 2), 0, 0, v(2, 3, 0));
    byte[] ignored = entry("extra.txt", v(9), 0, 0, v());
    byte[] content = join(START, a, ignored, b, END);
    if (args.length == 1) {
      try (FileOutputStream f = new FileOutputStream(args[0])) {
        f.write(content);
      }
    }
    ok(RarStore.isV5(content) && !RarStore.isV5(new byte[7]));
    Memory m = new Memory(content);
    RarStore r = new RarStore(m);
    ok(r.count() == 2 && m.consumed == content.length - 6);
    ok(Arrays.equals(r.bytes(0), v(2, 2, 2)) && m.consumed == content.length - 3);
    ok(Arrays.equals(r.bytes(1), v(10, 10)) && m.consumed == content.length - 1);
    content[START.length + a.length - 1] ^= 1;
    try {
      r.bytes(1);
      throw new AssertionError("damaged page");
    } catch (IOException expected) {
      checks++;
    }
    byte[] longName =
        entry(new String(new char[170]).replace('\0', 'p') + ".webp", v(9), 0, 0, v());
    ok(new RarStore(new Memory(join(START, longName, END))).count() == 1);
    // Valid metadata with a 3-byte header size and no file CRC.
    byte[] extras = join(v(16385, 42), new byte[16384]);
    byte[] header = block(join(v(1, 1, extras.length, 0), extras));
    byte[] noCrc = block(join(v(2, 2, 1, 0, 1, 0, 0, 0, 5), "a.jpg".getBytes("UTF-8")));
    ok(new RarStore(new Memory(join(MAGIC, header, noCrc, v(31), END))).bytes(0)[0] == 31);
    reject(join(START, a));
    reject(join(START, ignored, END));
    reject(join(MAGIC, block(v(4, 0, 0)), a, END));
    reject(join(MAGIC, block(v(1, 0, 1)), a, END));
    reject(join(START, a, block(v(5, 4, 1))));
    reject(join(START, a, entry("b.jpg", v(1), 128, 0, v()), END));
    reject(join(START, a, entry("b.jpg", v(1), 0, 16, v()), END));
    reject(join(START, a, entry("b.jpg", v(1), 0, 0, v(1, 1)), END));
    reject(join(START, a, entry("b.jpg", v(1), 0, 0, v(1, 5)), END));
    reject(join(START, a, entry("b.jpg", v(1), 0, 0, v(2, 3)), END));
    reject(join(START, block(v(2, 2, 5000, 0, 5000)), END));
    reject(join(START, new byte[] {0, 0, 0, 0, -1, -1, -1}, END));
    content[START.length] ^= 1;
    reject(content);
    System.out.println("RarStore PASS " + checks);
  }
}
