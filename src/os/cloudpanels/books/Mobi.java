package os.cloudpanels.books;

import java.io.*;
import java.nio.charset.Charset;
import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/**
 * The files that were made for the Kindle: MOBI, PRC and AZW, with one long page of old HTML, and AZW3, which has inside the pieces of an
 * EPUB, taken apart. Some files have both, and then it is the newer one that is read. The ones that a store closed stay closed.
 */
final class Mobi extends Volume {
  private static final int NONE = -1, MOST = 32 << 20;

  private final ArchiveIndex.Source from;
  private final int[] records;
  /** Where the part that is read begins, among the records. */
  private int start;
  private int kind, count, extra, huff, huffs, pictures, ncx, fragments, skeletons, flows, first201 = NONE, first202 = NONE;
  private long length;
  private boolean newer;
  private Charset as = Charset.forName("UTF-8");

  /** All that is written in it. */
  private byte[] raw;
  /** The sheets, and the drawings, that come after the pages. */
  private final List<int[]> streams = new ArrayList<>();

  /** One of its pieces: from where to where in the whole, or how it is put together. */
  private static final class Piece {
    int from, to;
    /** Where each fragment enters, and how long it is. */
    int skeleton;
    int[][] fragments;
  }

  private final List<Piece> pieces = new ArrayList<>();
  /** The places where some link leads to, in order. */
  private int[] marks = {};
  private int[] inserts = {};
  private final Map<String, Css> sheets = new HashMap<>();

  Mobi(ArchiveIndex.Source s) throws Exception {
    from = s;
    if (s.size() < 200) throw new IOException("format");
    byte[] h = s.part(0, 78);
    String what = new String(h, 60, 8, "US-ASCII");
    if (new String(h, 0, 3, "US-ASCII").equals("TPZ") || new String(h, 0, 4, "US-ASCII").equals("CONT") || new String(h, 1, 6, "US-ASCII").equals("DRMION")) throw new IOException("kfx");
    if (!what.equals("BOOKMOBI") && !what.equals("TEXtREAd")) throw new IOException("format");
    int n = two(h, 76);
    if (n < 1 || 78 + 8L * n > s.size()) throw new IOException("format");
    byte[] l = s.part(78, 8 * n);
    records = new int[n + 1];
    for (int i = 0; i < n; i++) records[i] = four(l, 8 * i);
    records[n] = (int) Math.min(Integer.MAX_VALUE, s.size());
    for (int i = 0; i < n; i++) if (records[i] < 0 || records[i] > records[i + 1]) throw new IOException("format");
    title = tidy(new String(h, 0, 32, "windows-1252").replace('_', ' ').replaceAll("\0.*", ""));
    head(record(0), 0);
  }

  private static int two(byte[] b, int p) {
    return p + 2 > b.length ? 0 : (b[p] & 255) << 8 | b[p + 1] & 255;
  }

  private static int four(byte[] b, int p) {
    return p + 4 > b.length || p < 0 ? NONE : b[p] << 24 | (b[p + 1] & 255) << 16 | (b[p + 2] & 255) << 8 | b[p + 3] & 255;
  }

  private byte[] record(int i) throws Exception {
    if (i < 0 || i >= records.length - 1) throw new IOException("format");
    int n = records[i + 1] - records[i];
    return n == 0 ? new byte[0] : from.part(records[i], n);
  }

  // ---- What it says of itself ------------------------------------------------------------------------------------

  private void head(byte[] b, int at) throws Exception {
    start = at;
    kind = two(b, 0);
    length = four(b, 4) & 0xffffffffL;
    count = two(b, 8);
    if (two(b, 12) != 0) throw new IOException("locked");
    boolean mobi = b.length > 40 && b[16] == 'M' && b[17] == 'O' && b[18] == 'B' && b[19] == 'I';
    int size = mobi ? four(b, 20) : 0;
    ncx = fragments = skeletons = flows = NONE;
    extra = 0;
    if (!mobi) {
      as = null; // It does not say: what is inside will.
      return;
    }
    as = Charset.forName(four(b, 28) == 65001 ? "UTF-8" : "windows-1252");
    newer = four(b, 36) == 8;
    int name = four(b, 84), many = four(b, 88);
    if (name > 0 && many > 0 && name + many <= b.length) title = tidy(new String(b, name, many, as));
    language = tongue(four(b, 92));
    if (at == 0) pictures = four(b, 108);
    huff = four(b, 112);
    huffs = four(b, 116);
    if (size >= 228) extra = two(b, 242);
    if (size >= 232) ncx = four(b, 244);
    if (newer) {
      flows = four(b, 196) > 1 ? four(b, 192) : NONE; // With only one, the number that is there means nothing.
      fragments = four(b, 248);
      skeletons = four(b, 252);
    }
    int boundary = NONE, x = 16 + size;
    if ((four(b, 128) & 0x40) != 0 && x + 12 <= b.length && b[x] == 'E' && b[x + 1] == 'X') {
      StringBuilder who = new StringBuilder();
      for (int i = 0, p = x + 12, n = four(b, x + 8); i < n && p + 8 <= b.length; i++) {
        int t = four(b, p), len = four(b, p + 4);
        if (len < 8 || p + len > b.length) break;
        String s = t == 100 || t == 101 || t == 103 || t == 503 || t == 524 ? tidy(new String(b, p + 8, len - 8, as)) : "";
        if (t == 100 && who.length() < 90) who.append(who.length() == 0 ? "" : ", ").append(person(s));
        else if (t == 101) maker = s;
        else if (t == 103) about = tidy(s.replace("&lt;", "<").replace("&gt;", ">"));
        else if (t == 503 && !s.isEmpty()) title = s;
        else if (t == 524 && !s.isEmpty()) language = s.toLowerCase(Locale.US);
        else if (t == 121 && len == 12) boundary = four(b, p + 8);
        else if (t == 201 && len == 12 && at == 0) first201 = four(b, p + 8);
        else if (t == 202 && len == 12 && at == 0) first202 = four(b, p + 8);
        p += len;
      }
      if (who.length() > 0) author = who.toString();
    }
    if (at == 0 && !newer && boundary > 0 && boundary < records.length - 1) {
      byte[] k = record(boundary);
      if (k.length > 40 && k[16] == 'M' && k[17] == 'O' && four(k, 36) == 8) head(k, boundary);
    }
  }

  private static String tongue(int code) {
    switch (code & 0xff) {
      case 0x16: return "pt";
      case 0x09: return "en";
      case 0x0a: return "es";
      case 0x0c: return "fr";
      case 0x10: return "it";
      case 0x07: return "de";
      default: return "";
    }
  }

  // ---- What is written --------------------------------------------------------------------------------------------------

  /** Takes it all out, and finds where each piece is. Only who opens the book needs it. */
  void open() throws Exception {
    if (raw != null) return;
    if (length > MOST) throw new IOException("large");
    Squeezed out = kind == 17480 ? new Huffman() : kind == 2 ? new Palm() : kind == 1 ? (b, n, to) -> to.write(b, 0, n) : null;
    if (out == null) throw new IOException("format");
    Pool all = new Pool((int) length + 4096);
    for (int i = 1; i <= count && start + i < records.length - 1; i++) {
      byte[] b = record(start + i);
      out.out(b, trim(b), all);
      if (all.size() > MOST) throw new IOException("large");
    }
    raw = all.toByteArray();
    if (as == null) as = Charset.forName(Markup.plain(raw) ? "UTF-8" : "windows-1252");
    int text = raw.length;
    if (newer && flows >= 0 && start + flows < records.length - 1) {
      byte[] f = record(start + flows);
      if (f.length >= 12 && f[0] == 'F' && f[1] == 'D') {
        int n = Math.min(four(f, 8), (f.length - 12) / 8);
        for (int i = 0; i < n; i++) streams.add(new int[] {Math.min(raw.length, Math.max(0, four(f, 12 + 8 * i))), Math.min(raw.length, Math.max(0, four(f, 16 + 8 * i)))});
        if (n > 0) text = streams.get(0)[1];
      }
    }
    if (newer && skeletons >= 0) puzzle();
    if (pieces.isEmpty()) cut(text);
    targets(text);
  }

  private final class Pool extends ByteArrayOutputStream {
    Pool(int n) {
      super(Math.max(4096, n));
    }

    /** Again what was written a little before. */
    void again(int back, int n) throws IOException {
      if (back <= 0 || back > count) throw new IOException("format");
      for (int i = 0; i < n; i++) write(buf[count - back]);
    }
  }

  private interface Squeezed {
    void out(byte[] b, int n, Pool to) throws Exception;
  }

  /** How much of a record is text: after it come small things for other programs. */
  private int trim(byte[] b) {
    int n = b.length;
    for (int f = extra >> 1; f != 0; f >>= 1)
      if ((f & 1) != 0) {
        int v = 0;
        for (int i = Math.max(0, n - 4); i < n; i++) {
          if ((b[i] & 0x80) != 0) v = 0;
          v = v << 7 | b[i] & 0x7f;
        }
        n = Math.max(0, n - v);
      }
    if ((extra & 1) != 0 && n > 0) n = Math.max(0, n - (b[n - 1] & 3) - 1);
    return n;
  }

  private static final class Palm implements Squeezed {
    public void out(byte[] b, int n, Pool to) throws IOException {
      for (int i = 0; i < n; ) {
        int c = b[i++] & 255;
        if (c >= 1 && c <= 8) {
          int m = Math.min(c, n - i);
          to.write(b, i, m);
          i += m;
        } else if (c < 0x80) to.write(c);
        else if (c >= 0xc0) {
          to.write(' ');
          to.write(c ^ 0x80);
        } else if (i < n) {
          c = c << 8 | b[i++] & 255;
          to.again(c >> 3 & 0x7ff, (c & 7) + 3);
        }
      }
    }
  }

  /** The tightest of the three: words of a list, each one with a number as short as it is common. */
  private final class Huffman implements Squeezed {
    private final int[] table = new int[256], low = new int[33], high = new int[33];
    private final List<byte[]> words = new ArrayList<>();
    private final List<Boolean> plain = new ArrayList<>();

    Huffman() throws Exception {
      byte[] h = record(start + huff);
      if (h.length < 24 || h[0] != 'H' || h[1] != 'U') throw new IOException("format");
      int a = four(h, 8), b = four(h, 12);
      for (int i = 0; i < 256; i++) table[i] = four(h, a + 4 * i);
      for (int i = 1; i <= 32; i++) {
        low[i] = four(h, b + 8 * (i - 1)) << (32 - i);
        high[i] = (int) (((four(h, b + 8 * (i - 1) + 4) + 1L) << (32 - i)) - 1);
      }
      for (int k = 1; k < huffs; k++) {
        byte[] d = record(start + huff + k);
        if (d.length < 16 || d[0] != 'C' || d[1] != 'D') throw new IOException("format");
        int all = four(d, 8), bits = four(d, 12), n = (int) Math.min(1L << bits, (long) all - words.size());
        for (int i = 0; i < n; i++) {
          int at = 16 + two(d, 16 + 2 * i), len = two(d, at);
          words.add(Arrays.copyOfRange(d, at + 2, Math.min(d.length, at + 2 + (len & 0x7fff))));
          plain.add((len & 0x8000) != 0);
        }
      }
    }

    public void out(byte[] b, int n, Pool to) throws Exception {
      out(b, n, to, 0);
    }

    private void out(byte[] b, int n, Pool to, int deep) throws Exception {
      if (deep > 32) throw new IOException("format");
      long left = 8L * n;
      long at = 0;
      while (true) {
        int code = bits(b, n, at), t = table[code >>> 24], len = t & 0x1f, most;
        if (len == 0) throw new IOException("format");
        if ((t & 0x80) != 0) most = (int) ((((t >>> 8) + 1L) << (32 - len)) - 1);
        else {
          while (len < 32 && (code & 0xffffffffL) < (low[len] & 0xffffffffL)) len++;
          most = high[len];
        }
        at += len;
        left -= len;
        if (left < 0) return;
        int r = (int) (((most & 0xffffffffL) - (code & 0xffffffffL)) >>> (32 - len));
        if (r < 0 || r >= words.size()) throw new IOException("format");
        if (!plain.get(r)) {
          byte[] w = words.get(r);
          if (w == null) throw new IOException("format");
          words.set(r, null);
          Pool p = new Pool(64);
          out(w, w.length, p, deep + 1);
          words.set(r, p.toByteArray());
          plain.set(r, true);
        }
        byte[] w = words.get(r);
        to.write(w, 0, w.length);
      }
    }

    /** The next 32 bits. After the end there are only zeros. */
    private int bits(byte[] b, int n, long at) {
      int i = (int) (at >> 3), s = (int) (at & 7);
      long v = 0;
      for (int k = 0; k < 5; k++) v = v << 8 | (i + k < n ? b[i + k] & 255 : 0);
      return (int) (v >> (8 - s));
    }
  }

  // ---- Its lists --------------------------------------------------------------------------------------------------------------

  private static final class Row {
    String name;
    final Map<Integer, int[]> has = new HashMap<>();

    int get(int tag, int i) {
      int[] v = has.get(tag);
      return v == null || i >= v.length ? NONE : v[i];
    }
  }

  private static final class Table {
    final List<Row> rows = new ArrayList<>();
    final Map<Integer, String> words = new HashMap<>();
  }

  private Table table(int at) throws Exception {
    Table t = new Table();
    byte[] b = record(start + at);
    if (b.length < 56 || b[0] != 'I' || b[1] != 'N') return t;
    int many = four(b, 24), says = four(b, 52), tags = four(b, 4);
    for (int j = 0, base = 0; j < says; j++, base += 0x10000) {
      byte[] c = record(start + at + many + 1 + j);
      for (int p = 0; p < c.length && c[p] != 0; ) {
        int key = p, n = 0;
        while (p < c.length) {
          int v = c[p++];
          n = n << 7 | v & 0x7f;
          if (v < 0) break;
        }
        n = Math.min(n, c.length - p);
        t.words.put(base + key, new String(c, p, n, as));
        p += n;
      }
    }
    if (tags < 0 || tags + 12 > b.length || b[tags] != 'T' || b[tags + 1] != 'A') return t;
    int bytes = four(b, tags + 8), end = Math.min(b.length, tags + four(b, tags + 4));
    for (int k = 1; k <= many; k++) {
      byte[] d = record(start + at + k);
      if (d.length < 28 || d[0] != 'I' || d[1] != 'N') continue;
      int list = four(d, 20), n = four(d, 24);
      for (int j = 0; j < n; j++) {
        int p = two(d, list + 4 + 2 * j), stop = j + 1 < n ? two(d, list + 6 + 2 * j) : list;
        if (p <= 0 || p >= d.length) continue;
        Row r = new Row();
        int len = d[p] & 255;
        r.name = new String(d, p + 1, Math.min(len, d.length - p - 1), "windows-1252");
        values(b, tags + 12, end, bytes, d, p + 1 + len, Math.min(stop, d.length), r);
        t.rows.add(r);
      }
    }
    return t;
  }

  private static void values(byte[] b, int tag, int end, int bytes, byte[] d, int at, int stop, Row r) {
    int[] p = {at + bytes};
    int control = 0;
    List<int[]> todo = new ArrayList<>();
    for (int i = tag; i + 4 <= end; i += 4) {
      int id = b[i] & 255, each = b[i + 1] & 255, mask = b[i + 2] & 255;
      if (b[i + 3] == 1) {
        control++;
        continue;
      }
      if (at + control >= d.length) return;
      int v = d[at + control] & mask;
      if (v == 0) continue;
      if (v == mask && Integer.bitCount(mask) > 1) todo.add(new int[] {id, -1, number(d, p), each});
      else todo.add(new int[] {id, v == mask ? 1 : v >> Integer.numberOfTrailingZeros(mask), 0, each});
    }
    for (int[] t : todo) {
      int[] got = new int[4];
      int n = 0;
      if (t[1] >= 0)
        for (int i = 0; i < t[1] * t[3] && p[0] < d.length; i++) {
          if (n == got.length) got = Arrays.copyOf(got, 2 * n);
          got[n++] = number(d, p);
        }
      else
        for (int to = p[0] + t[2]; p[0] < to && p[0] < d.length; ) {
          if (n == got.length) got = Arrays.copyOf(got, 2 * n);
          got[n++] = number(d, p);
        }
      r.has.put(t[0], Arrays.copyOf(got, n));
    }
  }

  private static int number(byte[] d, int[] p) {
    int v = 0;
    while (p[0] < d.length) {
      int c = d[p[0]++];
      v = v << 7 | c & 0x7f;
      if (c < 0) break;
    }
    return v;
  }

  // ---- The pieces -----------------------------------------------------------------------------------------------------------------

  /** The newer ones: each page is a skeleton, and what goes in it was cut in fragments. */
  private void puzzle() throws Exception {
    Table s = table(skeletons), f = fragments < 0 ? new Table() : table(fragments);
    inserts = new int[f.rows.size()];
    for (int i = 0; i < inserts.length; i++)
      try {
        inserts[i] = Integer.parseInt(f.rows.get(i).name.trim());
      } catch (NumberFormatException e) {
        inserts[i] = 0;
      }
    int next = 0;
    for (Row r : s.rows) {
      int many = Math.max(0, r.get(1, 0)), at = r.get(6, 0), len = r.get(6, 1), base = at + len;
      if (at < 0 || len < 0 || base > raw.length) return;
      Piece p = new Piece();
      p.from = at;
      p.skeleton = len;
      p.fragments = new int[Math.min(many, f.rows.size() - next)][];
      for (int i = 0; i < p.fragments.length; i++, next++) {
        int n = Math.max(0, f.rows.get(next).get(6, 1));
        if (base + n > raw.length) n = raw.length - base;
        p.fragments[i] = new int[] {inserts[next] - at, base, n};
        base += n;
      }
      p.to = base;
      pieces.add(p);
    }
  }

  private static final byte[] BREAK = "<mbp:pagebreak".getBytes(), BODY = "<body".getBytes();

  /** The older ones: one long page, that says where a new one begins. */
  private void cut(int text) {
    int from = Math.max(0, find(BODY, 0, text));
    if (from > 0) while (from < text && raw[from - 1] != '>') from++;
    for (int at = from; at < text; ) {
      int next = find(BREAK, at, text);
      if (next < 0) next = text;
      boolean any = false, tag = false;
      for (int i = at; i < next && !any; i++) {
        byte c = raw[i];
        if (c == '<') tag = !(i + 4 < next && raw[i + 1] == 'i' && raw[i + 2] == 'm' && raw[i + 3] == 'g') || (any = true);
        else if (c == '>') tag = false;
        else if (!tag && c != ' ' && c != '\n' && c != '\r' && c != '\t') any = true;
      }
      if (any) {
        Piece p = new Piece();
        p.from = at;
        p.to = next;
        pieces.add(p);
      } else if (!pieces.isEmpty()) pieces.get(pieces.size() - 1).to = next; // Nothing to show, but some link may lead here.
      at = next;
      while (at < text && raw[at] != '>') at++;
      at++;
      if (next == text) break;
    }
    if (pieces.isEmpty()) {
      Piece p = new Piece();
      p.to = text;
      pieces.add(p);
    }
  }

  private int find(byte[] what, int from, int to) {
    for (int i = from; i + what.length <= to; i++) {
      int k = 0;
      while (k < what.length && (raw[i + k] | (what[k] >= 'a' ? 0x20 : 0)) == what[k]) k++;
      if (k == what.length) return i;
    }
    return -1;
  }

  private static final byte[] PLACE = "filepos=".getBytes(), FID = "kindle:pos:fid:".getBytes();

  /** Every place where something leads to gets a name, before the pages are made. */
  private void targets(int text) throws Exception {
    TreeSet<Integer> all = new TreeSet<>();
    if (newer)
      for (int i = find(FID, 0, raw.length); i >= 0; i = find(FID, i + 15, raw.length)) {
        int p = place(new String(raw, i, Math.min(40, raw.length - i), "US-ASCII"));
        if (p >= 0) all.add(p);
      }
    else
      for (int i = find(PLACE, 0, text); i >= 0; i = find(PLACE, i + 8, text)) {
        int p = digits(i + 8);
        if (p >= 0) all.add(p);
      }
    if (ncx > 0) {
      Table t = table(ncx);
      for (Row r : t.rows) {
        int[] fid = r.has.get(6);
        int p = fid != null && fid.length > 1 && fid[0] < inserts.length ? inserts[fid[0]] + fid[1] : r.get(1, 0), piece = p < 0 ? -1 : piece(p);
        String name = tidy(Markup6.clean(String.valueOf(t.words.get(r.get(3, 0)))));
        if (piece < 0 || name.isEmpty() || name.equals("null")) continue;
        all.add(p);
        chapters.add(new Chapter(name, Math.max(0, r.get(4, 0)), piece, "k" + p));
      }
      // In the order in which they are in the book, and not first all the parts and then all the chapters.
      boolean sorted = true;
      for (int i = 1; i < chapters.size(); i++) sorted &= mark(chapters.get(i)) >= mark(chapters.get(i - 1));
      if (!sorted) Collections.sort(chapters, (a, b) -> mark(a) != mark(b) ? mark(a) - mark(b) : a.deep - b.deep);
    }
    marks = new int[all.size()];
    int n = 0;
    for (int p : all) marks[n++] = p;
    if (chapters.isEmpty() && !newer) contents(text);
  }

  private static int mark(Chapter c) {
    return Integer.parseInt(c.at.substring(1));
  }

  private int digits(int i) {
    while (i < raw.length && (raw[i] == '"' || raw[i] == '\'')) i++;
    int v = 0, from = i;
    while (i < raw.length && raw[i] >= '0' && raw[i] <= '9' && i < from + 12) v = v * 10 + raw[i++] - '0';
    return i == from ? -1 : v;
  }

  /** Without a list of its own, there is often a page that is one: the guide says where. */
  private void contents(int text) {
    byte[] what = "type=\"toc\"".getBytes();
    int at = find(what, 0, Math.min(text, 200000));
    if (at < 0) return;
    int from = at, to = at;
    while (from > 0 && raw[from] != '<') from--;
    while (to < text && raw[to] != '>') to++;
    int p = find(PLACE, from, to);
    int page = p < 0 ? -1 : digits(p + 8);
    if (page < 0 || page >= text) return;
    int end = find(BREAK, page, text);
    String s = new String(raw, page, (end < 0 ? Math.min(text, page + 200000) : end) - page, as);
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?is)<a[^>]*filepos=[\"']?(\\d+)[^>]*>(.*?)</a>").matcher(s);
    while (m.find() && chapters.size() < 2000) {
      int where = Integer.parseInt(m.group(1)), piece = piece(where);
      String name = tidy(Markup6.clean(m.group(2)));
      if (piece >= 0 && !name.isEmpty()) chapters.add(new Chapter(name, 0, piece, "k" + where));
    }
  }

  /** The words of a name, without the marks. */
  private static final class Markup6 {
    static String clean(String s) {
      if (s.indexOf('&') < 0 && s.indexOf('<') < 0) return s;
      StringBuilder b = new StringBuilder();
      char[] c = s.toCharArray();
      Markup.read(c, c.length, true, new Epub.Quiet() {
        public void text(char[] t, int from, int to) {
          b.append(t, from, to - from);
        }
      });
      return b.toString();
    }
  }

  private int piece(int p) {
    int best = -1;
    for (int i = 0; i < pieces.size(); i++) if (pieces.get(i).from <= p) best = i;
    return best < 0 && !pieces.isEmpty() ? 0 : best;
  }

  /** "kindle:pos:fid:0001:off:0000000000", as a place in the whole. */
  private int place(String s) {
    int f = s.indexOf("fid:"), o = s.indexOf("off:");
    if (f < 0 || o < 0) return -1;
    int row = base32(s, f + 4, 4), off = base32(s, o + 4, 10);
    return row < 0 || off < 0 || row >= inserts.length ? -1 : inserts[row] + off;
  }

  private static int base32(String s, int from, int most) {
    int v = 0, i = from;
    for (; i < s.length() && i < from + most; i++) {
      int d = Character.digit(s.charAt(i), 32);
      if (d < 0) break;
      v = v << 5 | d;
    }
    return i == from ? -1 : v;
  }

  int parts() {
    return pieces.size();
  }

  int weight(int n) {
    return pieces.get(n).to - pieces.get(n).from;
  }

  char[] page(int n) throws Exception {
    Piece p = pieces.get(n);
    byte[] b;
    if (p.fragments == null) b = Arrays.copyOfRange(raw, p.from, p.to);
    else {
      b = new byte[p.to - p.from];
      System.arraycopy(raw, p.from, b, 0, p.skeleton);
      int len = p.skeleton;
      for (int[] f : p.fragments) {
        int at = Math.max(0, Math.min(len, f[0]));
        System.arraycopy(b, at, b, at + f[2], len - at);
        System.arraycopy(raw, f[1], b, at, f[2]);
        len += f[2];
      }
    }
    // The names of the places, each one before the tag or the word where it is.
    int a = Arrays.binarySearch(marks, p.from);
    if (a < 0) a = -a - 1;
    ByteArrayOutputStream out = new ByteArrayOutputStream(b.length + 1024);
    int done = 0, edge = p.fragments == null && n + 1 < pieces.size() ? pieces.get(n + 1).from : p.to;
    for (; a < marks.length && marks[a] < edge; a++) {
      int at = Math.min(b.length, marks[a] - p.from);
      for (int i = at - 1; i >= 0 && i > at - 2000; i--) {
        if (b[i] == '>') break;
        if (b[i] == '<') {
          at = i;
          break;
        }
      }
      at = Math.max(done, at);
      out.write(b, done, at - done);
      out.write(("<a id=\"k" + marks[a] + "\"/>").getBytes("US-ASCII"));
      done = at;
    }
    out.write(b, done, b.length - done);
    return Markup.letters(out.toByteArray(), 0, as);
  }

  Spot find(String where, int part) {
    int p = -1;
    if (where.startsWith("filepos:")) {
      try {
        p = Integer.parseInt(where.substring(8));
      } catch (NumberFormatException e) {
        return null;
      }
    } else if (where.startsWith("kindle:pos:")) p = place(where);
    int n = p < 0 ? -1 : piece(p);
    return n < 0 ? null : new Spot(n, "k" + p);
  }

  // ---- Pictures and sheets ----------------------------------------------------------------------------------------------------------

  public String whole(String name) {
    return name;
  }

  byte[] picture(String name) throws Exception {
    if (name.startsWith("recindex:")) return resource(Integer.parseInt(name.substring(9).trim()));
    if (name.startsWith("kindle:embed:")) return resource(base32(name, 13, 8));
    if (name.startsWith("kindle:flow:")) {
      // A drawing that only has a picture inside: most of the covers are so.
      String s = stream(name);
      int at = s == null ? -1 : s.indexOf("kindle:embed:");
      return at < 0 ? null : resource(base32(s, at + 13, 4));
    }
    return null;
  }

  private byte[] resource(int n) throws Exception {
    int at = pictures + n - 1;
    if (n < 1 || at < 0 || at >= records.length - 1) return null;
    byte[] b = record(at);
    return image(b) ? b : null;
  }

  private static boolean image(byte[] b) {
    if (b.length < 12) return false;
    int a = b[0] & 255, c = b[1] & 255;
    return a == 0xff && c == 0xd8 || a == 0x89 && c == 'P' || a == 'G' && c == 'I' || a == 'B' && c == 'M' || a == 'R' && c == 'I' && b[8] == 'W';
  }

  private String stream(String name) {
    int n = base32(name, 12, 8);
    return n < 1 || n >= streams.size() ? null : new String(raw, streams.get(n)[0], streams.get(n)[1] - streams.get(n)[0], as);
  }

  byte[] cover() throws Exception {
    for (int n : new int[] {first201, first202}) {
      byte[] b = n < 0 || n > 100000 ? null : resource(n + 1);
      if (b != null) return b;
    }
    return null;
  }

  public Css sheets(List<String> names, String own) {
    String key = names + own;
    Css c = sheets.get(key);
    if (c != null) return c;
    c = new Css();
    for (String n : names) {
      String s = n.startsWith("kindle:flow:") ? stream(n) : null;
      if (s != null) c.add(s, m -> m.startsWith("kindle:flow:") ? stream(m) : null);
    }
    if (!own.isEmpty()) c.add(own, null);
    if (sheets.size() > 40) sheets.clear();
    sheets.put(key, c);
    return c;
  }
}
