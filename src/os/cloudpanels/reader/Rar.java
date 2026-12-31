package os.cloudpanels.reader;

import static os.cloudpanels.reader.ArchiveIndex.check;
import static os.cloudpanels.reader.ArchiveIndex.shortAt;
import static os.cloudpanels.reader.ArchiveIndex.word;

import com.github.junrar.*;
import com.github.junrar.io.*;
import com.github.junrar.rarfile.*;
import java.io.*;
import java.util.*;
import java.util.zip.CRC32;
import os.cloudpanels.cloude.T;

/**
 * The pages of a CBR read from where they are, one at a time, also over the network: nothing comes
 * down but the page wanted. RAR 4 and RAR 5, stored or compressed. A RAR has no index at its start:
 * step() goes from one file to the next, skipping the pictures, until complete.
 */
final class Rar {
  /** why: solid, password, parts or version. */
  static final class Unread extends IOException {
    final String why;

    Unread(String why) {
      super("rar-" + why);
      this.why = why;
    }
  }

  private static final class Page {
    String name;
    long head, data, crc = -1;
    int headSize, packed, size, method; // method: how it is compressed, the version in the second byte, and ALONE.
    int[] key;
  }

  /** In a solid archive: this one does not need the ones before it. */
  private static final int ALONE = 1 << 30;
  private static final int HOP = 512, MOST = ArchiveIndex.LIMIT + 2000;
  private static final byte[] OLD = {0x52, 0x61, 0x72, 0x21, 0x1a, 7, 0};
  private static final byte[] NEW = {0x52, 0x61, 0x72, 0x21, 0x1a, 7, 1, 0};

  private ArchiveIndex.Source source;
  private final boolean five, everything;
  private final ArrayList<Page> pages = new ArrayList<>();
  private Map<Long, byte[]> quick; // RAR 5 may keep a copy of all the headers in one place.
  private long at;
  private int blocks, files;
  private boolean solid, inOrder = true;
  private int firm; // How many of the first pages have a sure number before the list is complete.
  /** 1: the first one found is the first page of all. -1: only the whole list tells which one is. 0: not known yet. */
  private int opening;
  private String title = "";
  private volatile boolean complete;
  private byte[] window = {};
  private long windowAt;

  static boolean is(byte[] first) {
    return starts(first, OLD) || starts(first, NEW);
  }

  private static boolean starts(byte[] b, byte[] magic) {
    if (b == null || b.length < magic.length) return false;
    for (int i = 0; i < magic.length; i++) if (b[i] != magic[i]) return false;
    return true;
  }

  Rar(ArchiveIndex.Source source) throws Exception {
    this(source, false);
  }

  /** first: the first bytes of the file, when they were already read to see what it is. */
  Rar(ArchiveIndex.Source source, byte[] first) throws Exception {
    this(source, first, false);
  }

  Rar(ArchiveIndex.Source source, boolean everything) throws Exception {
    this(source, new byte[0], everything);
  }

  private Rar(ArchiveIndex.Source source, byte[] known, boolean everything) throws Exception {
    this.source = source;
    this.everything = everything;
    window = known;
    byte[] first = look(0, 8);
    check(is(first));
    five = starts(first, NEW);
    at = five ? 8 : 7;
  }

  /** For the list kept from another time: see save(). */
  private Rar(ArchiveIndex.Source source, DataInputStream in) throws IOException {
    this.source = source;
    everything = false;
    five = in.readBoolean();
    solid = in.readBoolean();
    int n = in.readInt();
    check(n > 0 && n <= ArchiveIndex.LIMIT);
    boolean free = false;
    for (int i = 0; i < n; i++) {
      Page p = new Page();
      p.name = in.readUTF();
      p.head = in.readLong();
      p.headSize = in.readInt();
      p.data = in.readLong();
      p.packed = in.readInt();
      p.size = in.readInt();
      p.method = in.readInt();
      p.crc = in.readLong();
      check(p.data > 0 && p.packed > 0 && p.data + p.packed <= source.size());
      pages.add(p);
      free |= (p.method & ALONE) != 0;
    }
    check(!solid || free); // From before it was known which one stands alone: found again.
    complete = true;
  }

  static Rar kept(ArchiveIndex.Source source, DataInputStream in) throws IOException {
    return new Rar(source, in);
  }

  /** Only file names, places and sizes: the next opening needs no search. */
  synchronized void save(DataOutputStream out) throws IOException {
    check(complete);
    out.writeBoolean(five);
    out.writeBoolean(solid);
    out.writeInt(pages.size());
    for (Page p : pages) {
      out.writeUTF(p.name);
      out.writeLong(p.head);
      out.writeInt(p.headSize);
      out.writeLong(p.data);
      out.writeInt(p.packed);
      out.writeInt(p.size);
      out.writeInt(p.method);
      out.writeLong(p.crc);
    }
  }

  /** The pages found so far; all of them when complete. */
  synchronized int count() {
    return pages.size();
  }

  boolean complete() {
    return complete;
  }

  /** What the comic is called: a folder inside it with the same numbers is its own, and not a chapter. */
  synchronized void titled(String s) {
    title = s;
  }

  /**
   * Whether page i will still be page i when the list is complete. Folders are saved in the order of
   * Windows, where 10 comes right after 1: until 2 is found, 10 looks like the second page. And many a
   * CBR has its pages in no order at all: the first one in the file is the cover only when the names say so.
   */
  synchronized boolean firm(int i) {
    return complete || opening > 0 && inOrder && i < firm;
  }

  /** Its pages are in no order: nothing is sure before all of them are found. */
  synchronized boolean mixed() {
    return !complete && pages.size() > 1 && (opening < 0 || !inOrder);
  }

  synchronized String name(int i) {
    return pages.get(i).name;
  }

  synchronized int find(String name) {
    for (int i = 0; i < pages.size(); i++) if (pages.get(i).name.equals(name)) return i;
    return -1;
  }

  /** RAR 4 or 5, and how the first page is kept: for the diagnosis screen. */
  synchronized String kind() {
    Page p = pages.isEmpty() ? null : pages.get(0);
    boolean stored = p != null && stored(p);
    return (five ? "RAR 5" : "RAR 4") + (p == null ? "" : stored ? T.s(", not compressed") : T.s(", compressed"));
  }

  private boolean stored(Page p) {
    return (p.method & 255) == (five ? 0 : 0x30);
  }

  // ---- Finding the pages -----------------------------------------------------

  /** Bytes from p on, at least n when the file has them. One short request serves small headers. */
  private byte[] look(long p, int n) throws Exception {
    n = (int) Math.min(n, source.size() - p);
    check(n > 0);
    if (p < windowAt || p + n > windowAt + window.length) {
      int size = (int) Math.min(Math.max(n, HOP), source.size() - p);
      window = source.part(p, size);
      windowAt = p;
    }
    int from = (int) (p - windowAt);
    return from == 0 ? window : Arrays.copyOfRange(window, from, window.length);
  }

  /** Goes to the next file. Returns false when there are no more. */
  synchronized boolean step() throws Exception {
    if (complete) return false;
    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
    boolean more = ++blocks <= MOST && (five ? five() : four());
    if (more) return true;
    check(!pages.isEmpty());
    for (Page p : pages) if (p.key == null) p.key = Names.key(p.name);
    Collections.sort(pages, (a, b) -> Names.compare(a.key, b.key));
    window = new byte[0];
    quick = null;
    complete = true;
    return false;
  }

  /**
   * Packed as one: some page only opens after all the ones before it went by. The first files of it tell: in the old kind, when the
   * first page is compressed, only the second one does.
   */
  synchronized boolean chained() throws Exception {
    while (!complete && blocks < 24 && pages.size() < 3 && (blocks < 1 || solid || !five && (pages.isEmpty() || pages.size() < 2 && !stored(pages.get(0)))) && step()) {}
    if (solid) for (Page p : pages) if (!stored(p) && (p.method & ALONE) == 0) return true;
    return false;
  }

  /** From before 2013. */
  boolean old() {
    return !five;
  }

  /** About how many pages, while the list goes on: by how much of the file those found take. */
  synchronized int guess() {
    int n = pages.size();
    if (complete || n < 1 || at < 1) return n;
    return (int) Math.max(n + 1, Math.min(ArchiveIndex.LIMIT, Math.round(n * (double) source.size() / at)));
  }

  private void add(Page p) throws IOException {
    check(pages.size() < ArchiveIndex.LIMIT);
    p.key = Names.key(p.name);
    Page before = pages.isEmpty() ? null : pages.get(pages.size() - 1);
    if (before != null && Names.compare(before.key, p.key) > 0) inOrder = false;
    if (before != null && opening == 0) opening = opening(pages.get(0).name, before.name, p.name, pages.size());
    if (firm == pages.size() && (before == null || !leaps(before.name, p.name))) firm++;
    pages.add(p);
  }

  /** What is known of the first page once one more is found, the n-th (from zero), after before. */
  private int opening(String first, String before, String next, int n) {
    if (n == 1 && !opens(file(first), file(next)) && folder(first).equals(folder(next))) return -1;
    String own = folder(first), other = folder(next);
    if (!own.equals(other)) return n == 1 ? -1 : opens(own, other) ? 1 : -1; // Chapters: from 0 or 1, and one after the other.
    // A folder with a number that is not in the name of the comic may be a chapter, with others before it.
    return own.isEmpty() || known(own) || n >= 40 ? 1 : 0;
  }

  private static String file(String name) {
    return name.substring(cut(name));
  }

  private static String folder(String name) {
    return name.substring(0, cut(name));
  }

  private static int cut(String name) {
    return Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1;
  }

  /** Every number in it above 1 is in the title too. */
  private boolean known(String folder) {
    for (int i = 0; i < folder.length(); i++) {
      if (!digit(folder.charAt(i))) continue;
      long v = number(folder, i);
      while (i + 1 < folder.length() && digit(folder.charAt(i + 1))) i++;
      if (v < 2) continue;
      boolean there = false;
      for (int j = 0; j < title.length() && !there; j++) {
        if (!digit(title.charAt(j))) continue;
        there = number(title, j) == v;
        while (j + 1 < title.length() && digit(title.charAt(j + 1))) j++;
      }
      if (!there) return false;
    }
    return true;
  }

  /** The number that starts at i. */
  private static long number(String s, int i) {
    long v = 0;
    for (; i < s.length() && digit(s.charAt(i)); i++) v = Math.min(v * 10 + s.charAt(i) - '0', Long.MAX_VALUE / 100);
    return v;
  }

  /** Whether a, with b right after it, can only be the first of all: 0 and 1, 1 and 2, 00a and 00b. */
  static boolean opens(String a, String b) {
    int n = Math.min(a.length(), b.length()), i = 0;
    while (i < n && Character.toLowerCase(a.charAt(i)) == Character.toLowerCase(b.charAt(i))) i++;
    int s = i;
    while (s > 0 && digit(a.charAt(s - 1))) s--;
    if (s >= a.length() || s >= b.length() || !digit(a.charAt(s)) || !digit(b.charAt(s))) return false;
    long x = number(a, s), y = number(b, s);
    if (x != y) return x == 0 || x == 1 && y == 2;
    if (x > 1 || i >= n) return false;
    char p = Character.toLowerCase(a.charAt(i)), q = Character.toLowerCase(b.charAt(i));
    return !digit(p) && !digit(q) && q >= 'a' && q <= 'z' && (p < 'a' || p == 'a' && q == 'b');
  }

  /** From 1 to 10: numbers of different lengths that do not follow each other. */
  static boolean leaps(String a, String b) {
    int i = 0, j = 0;
    while (i < a.length() && j < b.length()) {
      boolean x = digit(a.charAt(i)), y = digit(b.charAt(j));
      if (!x || !y) {
        if (x != y || Character.toLowerCase(a.charAt(i)) != Character.toLowerCase(b.charAt(j))) return false;
        i++;
        j++;
        continue;
      }
      int p = i, q = j;
      while (p < a.length() && digit(a.charAt(p))) p++;
      while (q < b.length() && digit(b.charAt(q))) q++;
      if (!a.substring(i, p).equals(b.substring(j, q))) {
        if (p - i == q - j) return false;
        if (p - i > 15 || q - j > 15) return true;
        return Long.parseLong(b.substring(j, q)) != Long.parseLong(a.substring(i, p)) + 1;
      }
      i = p;
      j = q;
    }
    return false;
  }

  private static boolean digit(char c) {
    return c >= '0' && c <= '9';
  }

  private boolean wanted(String name) {
    return everything || ArchiveIndex.image(name);
  }

  private boolean four() throws Exception {
    long size = source.size();
    if (size - at < 7) return false;
    byte[] h = look(at, 64);
    int type = h[2] & 255, flags = shortAt(h, 3), length = shortAt(h, 5);
    if (length < 7 || type < 0x72 || type > 0x7b || length > size - at) return ended();
    if (h.length < length) h = look(at, length);
    CRC32 crc = new CRC32();
    crc.update(h, 2, length - 2);
    boolean file = type == 0x74 || type == 0x7a;
    if (file && (crc.getValue() & 0xffff) != shortAt(h, 0)) return ended();
    if (type == 0x7b) return false;
    long packed = (flags & 0x8000) != 0 && length >= 11 ? word(h, 7) : 0;
    if (type == 0x73) {
      if ((flags & 0x80) != 0) throw new Unread("password");
      if ((flags & 1) != 0) throw new Unread("parts");
      solid = (flags & 8) != 0;
    }
    if (file) {
      check(length >= 32);
      long unpacked = word(h, 11);
      if ((flags & 0x100) != 0) {
        packed += word(h, 32) << 32;
        unpacked += word(h, 36) << 32;
      }
      if (type == 0x74 && (flags & 0xe0) != 0xe0) {
        int from = (flags & 0x100) != 0 ? 40 : 32, n = shortAt(h, 26);
        check(n > 0 && from + n <= length);
        String name = name(h, from, n, (flags & 0x200) != 0);
        if (wanted(name) && packed > 0) {
          if ((flags & 4) != 0) throw new Unread("password");
          if ((flags & 3) != 0) throw new Unread("parts");
          if (at + length + packed > size) return ended(); // Cut short: the pages before it are good.
          Page p = new Page();
          p.name = name;
          p.head = at;
          p.headSize = length;
          p.data = at + length;
          p.method = h[25] & 255 | (h[24] & 255) << 8 | (((h[24] & 255) > 15 ? (flags & 0x10) == 0 : files == 0) ? ALONE : 0);
          p.crc = word(h, 16);
          if ((h[24] & 255) > 15 && (flags & 0x10) != 0) solid = true; // Some say it only here.
          fits(p, packed, unpacked);
          add(p);
        }
        files++;
      }
    }
    at += length + packed;
    return true;
  }

  /** The end came before its time. What was found is still worth reading. */
  private boolean ended() throws IOException {
    check(!pages.isEmpty());
    return false;
  }

  private static void fits(Page p, long packed, long size) {
    p.packed = packed > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) packed;
    p.size = size > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) size;
  }

  private static String name(byte[] h, int from, int n, boolean wide) throws IOException {
    byte[] raw = Arrays.copyOfRange(h, from, from + n);
    if (wide) {
      int zero = 0;
      while (zero < n && raw[zero] != 0) zero++;
      if (zero < n) return FileNameDecoder.decode(raw, zero + 1);
      return new String(raw, "UTF-8");
    }
    return new String(raw, "UTF-8").replace("\ufffd", "_");
  }

  private boolean five() throws Exception {
    long size = source.size();
    if (size - at < 7) return ended();
    byte[] kept = quick == null ? null : quick.get(at);
    byte[] h = kept != null ? kept : look(at, 64);
    Reading r = new Reading(h, 4, h.length);
    long length = r.vint();
    if (length < 2 || length > 0x200000 || length > size - at) return ended();
    int start = r.p, end = start + (int) length;
    if (h.length < end) h = look(at, end);
    if (h.length < end) return ended();
    CRC32 crc = new CRC32();
    crc.update(h, 4, end - 4);
    if (crc.getValue() != word(h, 0)) return ended();
    r = new Reading(h, start, end);
    int type = (int) r.vint();
    long flags = r.vint(), extra = (flags & 1) != 0 ? r.vint() : 0, packed = (flags & 2) != 0 ? r.vint() : 0;
    check(extra <= end - r.p && packed >= 0 && packed <= size);
    int extraAt = end - (int) extra;
    if (type == 4) throw new Unread("password");
    if (type == 5) return false;
    if (type == 1) {
      long archive = r.vint();
      if ((archive & 1) != 0) throw new Unread("parts");
      solid = (archive & 4) != 0;
      quickOpen(h, extraAt, end);
    } else if (type == 2) {
      long file = r.vint(), unpacked = r.vint();
      r.vint(); // Attributes.
      if ((file & 2) != 0) r.p += 4;
      long sum = -1;
      if ((file & 4) != 0) {
        check(r.p + 4 <= extraAt);
        sum = word(h, r.p);
        r.p += 4;
      }
      long how = r.vint();
      r.vint(); // The system it was made on.
      int n = (int) r.vint();
      check(n > 0 && n <= extraAt - r.p);
      String name = new String(h, r.p, n, "UTF-8");
      if ((file & 1) == 0 && wanted(name) && packed > 0) {
        if ((flags & 0x18) != 0) throw new Unread("parts");
        boolean link = false;
        for (Reading x = new Reading(h, extraAt, end); x.p < end; ) {
          int next = (int) x.vint();
          next += x.p;
          check(next > x.p && next <= end);
          long record = x.vint();
          if (record == 1) throw new Unread("password");
          if (record == 5) link = true;
          x.p = next;
        }
        if (at + end + packed > size) return ended();
        if (!link) {
          if ((how & 0x3f) != 0 && (how >> 7 & 7) != 0) throw new Unread("version");
          check((file & 8) == 0);
          Page p = new Page();
          p.name = name;
          p.head = at;
          p.headSize = end;
          p.data = at + end;
          p.method = (int) (how >> 7 & 7) | ((how & 0x40) == 0 ? ALONE : 0);
          p.crc = sum;
          fits(p, packed, unpacked);
          add(p);
        }
      }
    }
    at += end + packed;
    return true;
  }

  /** The copy of all headers that WinRAR leaves at the end, when there is one: two requests in all. */
  private void quickOpen(byte[] h, int from, int end) {
    long main = at;
    try {
      long place = 0;
      for (Reading x = new Reading(h, from, end); x.p < end; ) {
        int next = (int) x.vint();
        next += x.p;
        check(next > x.p && next <= end);
        if (x.vint() == 1 && (x.vint() & 1) != 0) place = x.vint();
        x.p = next;
      }
      if (place <= 0 || main + place >= source.size() - 7) return;
      long qo = main + place;
      byte[] b = source.part(qo, (int) Math.min(65536, source.size() - qo));
      Reading r = new Reading(b, 4, b.length);
      long length = r.vint();
      int headEnd = r.p + (int) length;
      check(length > 0 && headEnd <= b.length && r.vint() == 3);
      long flags = r.vint();
      if ((flags & 1) != 0) r.vint();
      long data = (flags & 2) != 0 ? r.vint() : 0;
      check(data > 0 && data <= 4 * ArchiveIndex.MB && qo + headEnd + data <= source.size());
      int stop = headEnd + (int) data;
      if (stop > b.length) b = source.part(qo, stop);
      Map<Long, byte[]> found = new HashMap<>();
      for (r = new Reading(b, headEnd, stop); r.p < stop; ) {
        r.p += 4;
        int next = (int) r.vint();
        next += r.p;
        check(next > r.p && next <= stop);
        r.vint();
        long back = r.vint();
        int n = (int) r.vint();
        check(n > 0 && n <= next - r.p);
        found.put(qo - back, Arrays.copyOfRange(b, r.p, r.p + n));
        r.p = next;
      }
      quick = found;
    } catch (Exception withoutIt) {
      quick = null; // One header at a time, then.
    }
  }

  private static final class Reading {
    final byte[] b;
    final int end;
    int p;

    Reading(byte[] b, int p, int end) {
      this.b = b;
      this.p = p;
      this.end = end;
    }

    long vint() throws IOException {
      long v = 0;
      for (int shift = 0; shift < 70; shift += 7) {
        check(p < end);
        int c = b[p++] & 255;
        if (shift < 63) v |= (long) (c & 127) << shift;
        if (c < 128) return v;
      }
      throw new IOException("format");
    }
  }

  // ---- Reading a page --------------------------------------------------------

  byte[] bytes(int i) throws Exception {
    Page p;
    synchronized (this) {
      p = pages.get(i);
    }
    if (p.size > ArchiveIndex.MAX || p.packed > ArchiveIndex.MAX) throw new IOException("bigpage");
    check(p.size > 0 && p.packed > 0);
    if (stored(p)) {
      check(p.packed == p.size);
      return sound(whole(p.data, p.packed), p);
    }
    if (solid && (p.method & ALONE) == 0) throw new Unread("solid"); // It needs all the ones before it.
    if (five) {
      byte[] in = Arrays.copyOf(whole(p.data, p.packed), p.packed + 8);
      return sound(Unrar.five(in, 0, p.packed, p.size), p);
    }
    return old(p);
  }

  /** The bytes of a page. The header after the last page found comes along, saving a request. */
  private byte[] whole(long from, int n) throws Exception {
    long end = from + n;
    int more = complete || at != end ? 0 : (int) Math.min(HOP, source.size() - end);
    if (more <= 0) return source.part(from, n);
    byte[] b = source.part(from, n + more);
    synchronized (this) {
      window = Arrays.copyOfRange(b, n, n + more);
      windowAt = end;
    }
    return Arrays.copyOf(b, n);
  }

  private static byte[] sound(byte[] page, Page p) throws IOException {
    if (p.crc >= 0) {
      CRC32 crc = new CRC32();
      crc.update(page);
      check(crc.getValue() == p.crc);
    }
    return page;
  }

  private byte[] old(Page p) throws Exception {
    byte[] page = whole(p.head, p.headSize + p.packed);
    int version = p.method >> 8 & 255;
    if (version == 29 || version == 36)
      try {
        byte[] in = Arrays.copyOf(page, page.length + 8);
        return sound(Unrar.four(in, p.headSize, p.packed, p.size), p);
      } catch (IOException | IndexOutOfBoundsException other) {
        // Something unusual in it. The big library is slower and knows more.
      }
    return older(page, p);
  }

  /** A little RAR 4 in memory with this page alone, for the library that knows every kind of it. */
  private static byte[] older(byte[] page, Page p) throws Exception {
    byte[] rar = new byte[20 + page.length + 7];
    System.arraycopy(OLD, 0, rar, 0, 7);
    byte[] main = {(byte) 0xcf, (byte) 0x90, 0x73, 0, 0, 13, 0, 0, 0, 0, 0, 0, 0};
    System.arraycopy(main, 0, rar, 7, 13);
    System.arraycopy(page, 0, rar, 20, page.length);
    byte[] end = {(byte) 0xc4, 0x3d, 0x7b, 0, 0x40, 7, 0};
    System.arraycopy(end, 0, rar, 20 + page.length, 7);
    final byte[] out = new byte[p.size];
    class Into extends OutputStream {
      int n;

      public void write(int b) throws IOException {
        check(n < out.length);
        out[n++] = (byte) b;
      }

      public void write(byte[] b, int from, int count) throws IOException {
        check(count <= out.length - n);
        System.arraycopy(b, from, out, n, count);
        n += count;
      }
    }
    Into into = new Into();
    try (Archive a = new Archive(new Memory(rar))) {
      List<FileHeader> files = a.getFileHeaders();
      check(files.size() == 1);
      a.extractFile(files.get(0), into);
    }
    check(into.n == out.length);
    return out;
  }

  private static final class Memory implements VolumeManager {
    final byte[] rar;

    Memory(byte[] rar) {
      this.rar = rar;
    }

    public Volume nextArchive(Archive archive, Volume before) {
      if (before != null) return null;
      return new Volume() {
        public IReadOnlyAccess getReadOnlyAccess() {
          return new ReadOnlyAccessByteArray(rar);
        }

        public long getLength() {
          return rar.length;
        }

        public Archive getArchive() {
          return archive;
        }
      };
    }
  }
}
