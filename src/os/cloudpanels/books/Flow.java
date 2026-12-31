package os.cloudpanels.books;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * The words of a PDF, taken out of its pages so that they can be as large as he wants. It takes a while the first time, for the whole book is
 * read; what came out stays on the tablet.
 */
final class Flow extends Volume {
  interface Going {
    /** False: he does not want it any more. */
    boolean on(int page, int of);
  }

  private static final int VERSION = 1;
  private final Pdf pdf;
  private final byte[][] pieces;
  private final int[] sizes;
  /** The first page of each piece, from zero. */
  final int[] firsts;

  static File file(Books b, Book x) {
    File d = new File(b.covers.getParentFile(), "texto");
    d.mkdirs();
    return new File(d, x.id);
  }

  /** Whether it has letters, or only photos of pages: some of them tell. */
  static boolean speaks(Pdf pdf) throws IOException {
    Lines l = new Lines();
    int n = Math.min(9, pdf.pages);
    for (int i = 0; i < n; i++) pdf.letters(pdf.pages <= 9 ? i : (int) ((i + .5f) * pdf.pages / n), l);
    return l.pictures() * 2 < n || l.pictures() < n && n < 3;
  }

  /** Null: he gave up in the middle. */
  static Flow make(Pdf pdf, File to, Going going) throws Exception {
    Lines l = new Lines();
    for (int i = 0; i < pdf.pages; i++) {
      if (!going.on(i, pdf.pages)) return null;
      pdf.letters(i, l);
    }
    l.write(pdf.marks());
    ByteArrayOutputStream all = new ByteArrayOutputStream(1 << 16);
    try (DataOutputStream out = new DataOutputStream(all)) {
      out.writeInt(VERSION);
      out.writeInt(pdf.pages);
      out.writeInt(l.pieces.size());
      for (int i = 0; i < l.pieces.size(); i++) {
        byte[] b = l.pieces.get(i).getBytes("UTF-8");
        ByteArrayOutputStream z = new ByteArrayOutputStream(b.length / 2 + 64);
        try (DeflaterOutputStream d = new DeflaterOutputStream(z)) {
          d.write(b);
        }
        out.writeInt(l.firsts.get(i));
        out.writeInt(b.length);
        out.writeInt(z.size());
        z.writeTo(out);
      }
      out.writeInt(l.chapters.size());
      for (Chapter c : l.chapters) {
        out.writeUTF(c.name);
        out.writeInt(c.deep);
        out.writeInt(c.part);
        out.writeUTF(c.at);
      }
    }
    Books.write(to, all.toByteArray());
    return new Flow(pdf, all.toByteArray());
  }

  /** The one that was made another day. Null: there is none. */
  static Flow kept(Pdf pdf, File from) {
    byte[] b = Books.read(from);
    if (b == null) return null;
    try {
      return new Flow(pdf, b);
    } catch (IOException | RuntimeException e) {
      return null;
    }
  }

  private Flow(Pdf pdf, byte[] all) throws IOException {
    this.pdf = pdf;
    try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(all))) {
      if (in.readInt() != VERSION || in.readInt() != pdf.pages) throw new IOException("format");
      int n = in.readInt();
      pieces = new byte[n][];
      sizes = new int[n];
      firsts = new int[n];
      for (int i = 0; i < n; i++) {
        firsts[i] = in.readInt();
        sizes[i] = in.readInt();
        pieces[i] = new byte[in.readInt()];
        in.readFully(pieces[i]);
      }
      for (int c = in.readInt(); c > 0; c--) chapters.add(new Chapter(in.readUTF(), in.readInt(), in.readInt(), in.readUTF()));
    }
    if (pieces.length == 0) throw new IOException("format");
    String[] s = pdf.says();
    title = s[0];
    author = s[1];
  }

  int parts() {
    return pieces.length;
  }

  int weight(int n) {
    return sizes[n];
  }

  char[] page(int n) throws Exception {
    byte[] b = new byte[sizes[n]];
    try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(pieces[n])))) {
      in.readFully(b);
    }
    return new String(b, "UTF-8").toCharArray();
  }

  private String last = "";
  private byte[] had;

  synchronized byte[] photo(String name) throws Exception {
    if (!name.equals(last)) {
      had = pdf.photo(Integer.parseInt(name.substring(7)), 1100);
      last = name;
    }
    return had;
  }

  byte[] picture(String name) throws Exception {
    return name.startsWith("pagina:") ? photo(name) : null;
  }

  byte[] cover() throws Exception {
    return pdf.photo(0, 330);
  }

  Spot find(String where, int part) {
    return null;
  }

  public Css sheets(List<String> names, String own) {
    return new Css();
  }

  public String whole(String name) {
    return name;
  }

  /** The piece where a page of the file is. */
  int piece(int page) {
    int k = 0;
    while (k + 1 < firsts.length && firsts[k + 1] <= page) k++;
    return k;
  }

  /** Where a page of the file begins, in its piece. */
  int place(int piece, int page) throws Exception {
    Integer at = null;
    Part p = part(piece);
    // The letters of a page may have gone to the end of the one before.
    for (int i = page; i >= firsts[piece] && at == null; i--) at = p.names.get("p" + (i + 1));
    return at == null ? 0 : at;
  }

  /** The page of the file, from zero, where a letter of a piece is. */
  int page(Part p, int part, int at) {
    int best = firsts[part];
    for (Map.Entry<String, Integer> e : p.names.entrySet())
      if (e.getValue() <= at && e.getKey().matches("p\\d+")) best = Math.max(best, Integer.parseInt(e.getKey().substring(1)) - 1);
    return best;
  }

  void close() {
    pdf.close();
  }
}
