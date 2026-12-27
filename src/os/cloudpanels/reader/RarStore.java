package os.cloudpanels.reader;

import static os.cloudpanels.reader.ArchiveIndex.check;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.zip.CRC32;

/**
 * Single-volume RAR5, store method only. Index original headers, never Quick Open copies. Format:
 * https://www.rarlab.com/technote.htm
 */
final class RarStore {
  private static final byte[] MAGIC = {0x52, 0x61, 0x72, 0x21, 0x1a, 7, 1, 0};
  private final ArchiveIndex.Source source;
  private final ArrayList<Page> pages = new ArrayList<>();

  static boolean isV5(byte[] first8) {
    if (first8 == null || first8.length < MAGIC.length) return false;
    for (int i = 0; i < MAGIC.length; i++) if (first8[i] != MAGIC[i]) return false;
    return true;
  }

  private static final class Page {
    final String name;
    final long offset, crc;
    final int length;

    Page(String name, long offset, int length, long crc) {
      this.name = name;
      this.offset = offset;
      this.length = length;
      this.crc = crc;
    }
  }

  private static final class Cursor {
    final byte[] data;
    int pos, end;

    Cursor(byte[] data, int start) {
      this.data = data;
      pos = start;
      end = data.length;
    }

    long vint() throws IOException {
      long value = 0;
      for (int shift = 0; shift < 63; shift += 7) {
        check(pos < end);
        int b = data[pos++] & 255;
        value |= (long) (b & 127) << shift;
        if (b < 128) return value;
      }
      // Only zero padding is allowed above the signed offset range.
      check(pos < end && data[pos++] == 0);
      return value;
    }

    long u32() throws IOException {
      check(end - pos >= 4);
      pos += 4;
      return ArchiveIndex.word(data, pos - 4);
    }

    void extras(boolean file) throws IOException {
      check(pos == end);
      end = data.length;
      while (pos < end) {
        long size = vint();
        check(size > 0 && size <= end - pos);
        end = pos + (int) size;
        long type = vint();
        if (file) check(type != 1 && type != 5); // Encrypted file or redirection.
        pos = end;
        end = data.length;
      }
    }
  }

  private byte[] read(long start, int length) throws Exception {
    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
    byte[] bytes = source.part(start, length);
    check(bytes != null && bytes.length == length);
    return bytes;
  }

  RarStore(ArchiveIndex.Source source) throws Exception {
    this.source = source;
    long size = source.size(), at = MAGIC.length;
    check(size >= at && isV5(read(0, MAGIC.length)));
    int budget = 4 * ArchiveIndex.MB;
    for (int block = 0; ; block++) {
      check(block < ArchiveIndex.LIMIT + 2000 && size - at >= 7);
      // CRC32 + at most three size bytes. Every valid block has at least seven bytes.
      byte[] first = read(at, 7);
      Cursor prefix = new Cursor(first, 4);
      long length = prefix.vint();
      check(length >= 2 && length <= 65536 && length <= budget);
      budget -= (int) length;
      int rest = (int) length - (7 - prefix.pos);
      check(rest >= 0 && rest <= size - at - 7);
      byte[] body = new byte[(int) length];
      System.arraycopy(first, prefix.pos, body, 0, 7 - prefix.pos);
      if (rest > 0) System.arraycopy(read(at + 7, rest), 0, body, 7 - prefix.pos, rest);
      at += 7 + rest;
      CRC32 crc = new CRC32();
      crc.update(first, 4, prefix.pos - 4);
      crc.update(body);
      check(crc.getValue() == ArchiveIndex.word(first, 0));

      Cursor h = new Cursor(body, 0);
      long type = h.vint(), flags = h.vint();
      check((flags & 0x18) == 0); // Never follow a split block across volumes.
      long extra = (flags & 1) != 0 ? h.vint() : 0;
      long packed = (flags & 2) != 0 ? h.vint() : 0;
      check(extra <= h.end - h.pos && packed <= size - at);
      h.end -= (int) extra;
      if (block == 0) {
        check(type == 1 && packed == 0 && (h.vint() & 7) == 0); // No volumes or solid streams.
      } else if (type == 2 || type == 3) {
        entry(h, type == 2, at, packed);
      } else {
        // Only the end marker is valid here. Includes rejecting header encryption (type 4).
        check(type == 5 && packed == 0 && h.vint() == 0);
      }
      h.extras(type == 2 || type == 3);
      if (type == 5) break;
      at += packed;
    }
    check(!pages.isEmpty());
    Collections.sort(pages, (a, b) -> ArchiveIndex.order(a.name, b.name));
  }

  private void entry(Cursor h, boolean file, long offset, long packed) throws IOException {
    long flags = h.vint(), size = h.vint();
    check((flags & 8) == 0 && size == packed);
    h.vint(); // OS attributes.
    if ((flags & 2) != 0) h.u32();
    long crc = (flags & 4) != 0 ? h.u32() : -1;
    long compression = h.vint();
    check((compression & 0x3c0) == 0); // No solid dependency (0x40), method 0 (0x380).
    h.vint(); // Host OS.
    long n = h.vint();
    check(n > 0 && n <= 4096 && n == h.end - h.pos);
    String name = new String(h.data, h.pos, (int) n, "UTF-8");
    h.pos = h.end;
    if (file && (flags & 1) == 0 && ArchiveIndex.image(name)) {
      check(pages.size() < ArchiveIndex.LIMIT && packed > 0 && packed <= ArchiveIndex.MAX);
      pages.add(new Page(name, offset, (int) packed, crc));
    }
  }

  int count() {
    return pages.size();
  }

  byte[] bytes(int i) throws Exception {
    check(i >= 0 && i < pages.size());
    Page p = pages.get(i);
    byte[] data = read(p.offset, p.length);
    if (p.crc >= 0) {
      CRC32 crc = new CRC32();
      crc.update(data);
      check(crc.getValue() == p.crc);
    }
    return data;
  }
}
