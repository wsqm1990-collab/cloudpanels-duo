package os.cloudpanels.reader;

import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;

/** Read-only, random-access comic pages. No archive pathname is ever written to disk. */
public final class ArchiveIndex {
  public static final int MB = 1024 * 1024, MAX = 24 * MB, LIMIT = 10000;

  /** Without accents, in small letters. Asked for thousands of names in a row: no regular expressions. */
  public static String norm(String s) {
    int n = s.length(), i = 0;
    while (i < n && s.charAt(i) < 0x80 && (s.charAt(i) < 'A' || s.charAt(i) > 'Z')) i++;
    if (i == n) return s;
    boolean plain = true;
    for (int j = i; j < n && plain; j++) plain = s.charAt(j) < 0x80;
    if (plain) {
      char[] t = s.toCharArray();
      for (; i < n; i++) if (t[i] >= 'A' && t[i] <= 'Z') t[i] += 32;
      return new String(t);
    }
    String d = Normalizer.normalize(s, Normalizer.Form.NFD);
    StringBuilder b = new StringBuilder(d.length());
    for (int j = 0, c; j < d.length(); j += Character.charCount(c)) {
      c = d.codePointAt(j);
      int type = c < 0x300 ? 0 : Character.getType(c);
      if (type != Character.NON_SPACING_MARK && type != Character.ENCLOSING_MARK && type != Character.COMBINING_SPACING_MARK) b.appendCodePoint(c);
    }
    return b.toString().toLowerCase(Locale.US);
  }

  /** Zero when both names count as the same: the order they already have is then kept. */
  public static int order(String a, String b) {
    return Names.order(a, b);
  }

  /** In order, each one once: names that count as the same are the same one, as it was written first. */
  static List<String> names(Collection<String> all) {
    final Map<String, int[]> keys = new HashMap<>();
    List<String> out = new ArrayList<>(all);
    for (String s : out) if (!keys.containsKey(s)) keys.put(s, Names.key(s));
    Collections.sort(out, (x, y) -> Names.compare(keys.get(x), keys.get(y)));
    List<String> once = new ArrayList<>(out.size());
    int[] before = null;
    for (String s : out) {
      int[] k = keys.get(s);
      if (before == null || Names.compare(before, k) != 0) once.add(s);
      before = k;
    }
    return once;
  }

  public static String ext(String s) {
    return s.substring(s.lastIndexOf('.') + 1).toLowerCase(Locale.US);
  }

  /** A page, by the same rule as the iPad app: nothing hidden, nothing inside __MACOSX. */
  public static boolean image(String name) {
    String n = name.replace('\\', '/');
    for (int from = 0, end; from <= n.length(); from = end + 1) {
      end = n.indexOf('/', from);
      if (end < 0) end = n.length();
      if (n.startsWith(".", from) || n.regionMatches(from, "__MACOSX", 0, 8) && end == from + 8)
        return false;
    }
    int dot = n.lastIndexOf('.');
    if (dot < 0) return false;
    String e = n.substring(dot + 1);
    return e.equalsIgnoreCase("jpg")
        || e.equalsIgnoreCase("jpeg")
        || e.equalsIgnoreCase("png")
        || e.equalsIgnoreCase("webp");
  }

  public static boolean zipped(String s) {
    return ext(s).matches("zip|cbz");
  }

  public static boolean supported(String s) {
    return zipped(s) || image(s) || ext(s).matches("cbr|rar|cb7|cbt|tar|pdf");
  }

  public interface Source {
    long size();

    byte[] part(long start, int length) throws Exception;
  }

  public static final class Local implements Source {
    final File file;

    public Local(File f) {
      file = f;
    }

    public long size() {
      return file.length();
    }

    public byte[] part(long p, int n) throws IOException {
      check(p >= 0 && n >= 0 && n <= MAX + 65536 && p <= size() - n);
      RandomAccessFile r = new RandomAccessFile(file, "r");
      try {
        r.seek(p);
        byte[] data = new byte[n];
        r.readFully(data);
        return data;
      } finally {
        r.close();
      }
    }
  }

  static void check(boolean ok) throws IOException {
    if (!ok) throw new IOException("format");
  }

  static int shortAt(byte[] b, int p) {
    return (b[p] & 255) | ((b[p + 1] & 255) << 8);
  }

  static long word(byte[] b, int p) {
    return shortAt(b, p) + 65536L * shortAt(b, p + 2);
  }

  private static final class Page {
    String name;
    long offset, crc;
    int length, compressed, mode;

    Page(String n, long p, int size, int z, int code, long sum) {
      name = n;
      offset = p;
      length = size;
      compressed = z;
      mode = code;
      crc = sum;
    }
  }

  final ArrayList<Page> pages = new ArrayList<Page>();
  final Source source;
  /** What a catalogue program wrote about the comic (ComicInfo.xml). */
  private Page about;

  public ArchiveIndex(Source src, boolean tar) throws Exception {
    source = src;
    if (tar) readTar();
    else readZip();
    check(!pages.isEmpty());
    Collections.sort(pages, (a, b) -> order(a.name, b.name));
  }

  private void readZip() throws Exception {
    long total = source.size();
    check(total >= 22);
    int len = (int) Math.min(total, 65557);
    byte[] tail = source.part(total - len, len);
    int p = len - 22;
    while (p >= 0 && (word(tail, p) != 0x06054b50 || p + 22 + shortAt(tail, p + 20) != len)) p--;
    check(p >= 0 && word(tail, p + 4) == 0);
    int count = shortAt(tail, p + 10);
    long size = word(tail, p + 12), at = word(tail, p + 16);
    check(count > 0 && count <= LIMIT + 2000 && size <= 4 * MB && at + size <= total - 22);
    // Most central directories are already part of the last 64 KiB fetched over HTTPS.
    long inTail = at - (total - len);
    byte[] dir =
        inTail >= 0 && inTail + size <= len
            ? Arrays.copyOfRange(tail, (int) inTail, (int) (inTail + size))
            : source.part(at, (int) size);
    int i = 0;
    for (int k = 0; k < count; k++) {
      check(i + 46 <= dir.length && word(dir, i) == 0x02014b50L);
      int n = shortAt(dir, i + 28), next = i + 46 + n + shortAt(dir, i + 30) + shortAt(dir, i + 32);
      check(next <= dir.length);
      String path = new String(dir, i + 46, n, "UTF-8");
      if (image(path)) {
        check((shortAt(dir, i + 8) & 1) == 0 && pages.size() < LIMIT);
        pages.add(
            new Page(
                path,
                word(dir, i + 42),
                (int) word(dir, i + 24),
                (int) word(dir, i + 20),
                shortAt(dir, i + 10),
                word(dir, i + 16)));
      } else if (about == null && (path.equalsIgnoreCase("ComicInfo.xml") || path.toLowerCase(Locale.US).endsWith("/comicinfo.xml")) && word(dir, i + 24) < MB)
        about = new Page(path, word(dir, i + 42), (int) word(dir, i + 24), (int) word(dir, i + 20), shortAt(dir, i + 10), word(dir, i + 16));
      i = next;
    }
  }

  private void readTar() throws Exception {
    int count = 0;
    long pos = 0;
    while (pos + 512 <= source.size() && count++ < LIMIT + 2000) {
      byte[] h = source.part(pos, 512);
      if (h[0] == 0) break;
      String file = new String(h, 0, 100, "UTF-8").trim();
      long length = Long.parseLong(new String(h, 124, 12, "US-ASCII").trim(), 8);
      check(length >= 0 && length <= source.size() - pos - 512);
      if ((h[156] == 48 || h[156] == 0) && image(file)) {
        check(pages.size() < LIMIT && length <= Integer.MAX_VALUE);
        pages.add(new Page(file, pos + 512, (int) length, 0, -1, 0));
      }
      pos += 512 + ((length + 511) / 512) * 512;
    }
  }

  public int count() {
    return pages.size();
  }

  String name(int i) {
    return pages.get(i).name;
  }

  /** What is written about it in the file. Empty: nothing. */
  String about() throws Exception {
    return about == null ? "" : new String(bytes(about), "UTF-8");
  }

  public byte[] bytes(int index) throws Exception {
    return bytes(pages.get(index));
  }

  private byte[] bytes(Page p) throws Exception {
    check(p.length > 0 && p.length <= MAX && p.compressed >= 0 && p.compressed <= MAX);
    if (p.mode == -1) return source.part(p.offset, p.length);
    check((p.mode == 8 || p.mode == 0) && p.offset + 30 <= source.size());
    int amount = (int) Math.min(source.size() - p.offset, p.compressed + 512L);
    byte[] packet = source.part(p.offset, amount);
    check(
        word(packet, 0) == 0x04034b50L
            && (shortAt(packet, 6) & 1) == 0
            && shortAt(packet, 8) == p.mode);
    int first = 30 + shortAt(packet, 26) + shortAt(packet, 28);
    check(p.offset + first + p.compressed <= source.size());
    if (first + p.compressed > packet.length) {
      packet = source.part(p.offset + first, p.compressed);
      first = 0;
    }
    byte[] out;
    if (p.mode == 0) {
      check(p.length == p.compressed);
      out = Arrays.copyOfRange(packet, first, first + p.length);
    } else {
      out = new byte[p.length];
      Inflater f = new Inflater(true);
      try {
        f.setInput(packet, first, p.compressed);
        int off = 0;
        while (off < out.length) {
          int r = f.inflate(out, off, out.length - off);
          check(r > 0);
          off += r;
        }
        if (!f.finished()) check(f.inflate(new byte[1]) == 0 && f.finished());
      } finally {
        f.end();
      }
    }
    CRC32 crc = new CRC32();
    crc.update(out);
    check(crc.getValue() == p.crc);
    return out;
  }

  static byte[] read(InputStream in, int max) throws IOException {
    try {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      byte[] buf = new byte[16384];
      int n;
      while ((n = in.read(buf)) != -1) {
        check(n <= max - out.size());
        out.write(buf, 0, n);
      }
      return out.toByteArray();
    } finally {
      in.close();
    }
  }
}
