package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import android.os.ParcelFileDescriptor;
import com.shockwave.pdfium.*;
import java.io.*;
import java.util.*;

/** A PDF that is open: its pages, drawn as they are, and the letters that are on them. */
final class Pdf {
  /** The library does one thing at a time, whoever asks: this is what it holds while it draws. */
  private static Object lock = new Object();
  private static boolean reads;

  static {
    try {
      java.lang.reflect.Field f = PdfiumCore.class.getDeclaredField("lock");
      f.setAccessible(true);
      lock = f.get(null);
      System.loadLibrary("glifo");
      reads = ready();
    } catch (Exception | LinkageError e) {
      android.util.Log.w("duo", "letras do PDF", e);
      reads = false;
    }
  }

  private static native boolean ready();

  private static native long text(long page);

  private static native int count(long text);

  private static native void read(long text, char[] letters, float[] boxes, float[] sizes, int n);

  private static native void shut(long text);

  private final PdfiumCore engine;
  private final File file;
  private PdfDocument doc;
  private int used;
  final int pages;

  Pdf(Context c, File f) throws IOException {
    engine = new PdfiumCore(c);
    file = f;
    try {
      again();
      pages = engine.getPageCount(doc);
    } catch (PdfPasswordException e) {
      close();
      throw new IOException("password");
    } catch (IOException | RuntimeException | LinkageError e) {
      close();
      throw new IOException(e instanceof FileNotFoundException ? "gone" : "format");
    }
    if (pages < 1 || pages > 20000) {
      close();
      throw new IOException("format");
    }
  }

  private void again() throws IOException {
    close();
    ParcelFileDescriptor pd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
    try {
      doc = engine.newDocument(pd);
    } finally {
      if (doc == null) pd.close();
    }
    used = 0;
  }

  synchronized void close() {
    if (doc != null) engine.closeDocument(doc);
    doc = null;
  }

  /** The page, ready to be asked about. A page stays in the memory until the file is closed: now and then, it is closed and opened. */
  private long page(int n) throws IOException {
    if (doc == null || used++ >= 12) again();
    return engine.openPage(doc, n);
  }

  /** Its width and its height, in points. */
  synchronized int[] size(int n) throws IOException {
    page(n);
    int w = engine.getPageWidthPoint(doc, n), h = engine.getPageHeightPoint(doc, n);
    return w > 0 && h > 0 ? new int[] {w, h} : new int[] {595, 842};
  }

  /** Draws the page as if it were w by h, with its corner at x, y of this picture. */
  synchronized void draw(int n, Bitmap b, int x, int y, int w, int h) throws IOException {
    page(n);
    b.eraseColor(Color.WHITE);
    engine.renderPageBitmap(doc, b, n, x, y, w, h);
  }

  Bitmap small(int n, int wide) throws IOException {
    return small(n, wide, Bitmap.Config.RGB_565);
  }

  private Bitmap small(int n, int wide, Bitmap.Config kind) throws IOException {
    int[] s = size(n);
    int h = Math.max(1, Math.min(wide * 3, Math.round(wide * s[1] / (float) s[0])));
    Bitmap b = Bitmap.createBitmap(wide, h, kind);
    draw(n, b, 0, 0, wide, h);
    return b;
  }

  /** The page as a photo, for who only knows photos. */
  byte[] photo(int n, int wide) throws IOException {
    // Android makes a photo out of 16 bits darker and greener than it was.
    Bitmap b;
    try {
      b = small(n, wide, Bitmap.Config.ARGB_8888);
    } catch (OutOfMemoryError e) {
      b = small(n, wide);
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream(80000);
    b.compress(Bitmap.CompressFormat.JPEG, 84, out);
    return out.toByteArray();
  }

  /** The letters of a page go to who knows how to join them. */
  synchronized void letters(int n, Lines to) throws IOException {
    int[] s = size(n);
    char[] c = {};
    float[] boxes = {}, sizes = {};
    if (reads) {
      long page = page(n);
      synchronized (lock) {
        long t = text(page);
        if (t != 0)
          try {
            int many = count(t);
            c = new char[many];
            boxes = new float[4 * many];
            sizes = new float[many];
            read(t, c, boxes, sizes, many);
          } finally {
            shut(t);
          }
      }
    }
    to.page(c, boxes, sizes, c.length, s[0], s[1]);
  }

  /** The chapters, when the file says which ones it has. */
  synchronized List<Lines.Mark> marks() {
    List<Lines.Mark> l = new ArrayList<>();
    try {
      if (doc == null) again();
      marks(engine.getTableOfContents(doc), 0, l);
    } catch (IOException | RuntimeException e) {
      l.clear();
    }
    return l;
  }

  private void marks(List<PdfDocument.Bookmark> from, int deep, List<Lines.Mark> to) {
    for (PdfDocument.Bookmark b : from) {
      int n = (int) b.getPageIdx();
      if (n >= 0 && n < pages && b.getTitle() != null && !b.getTitle().trim().isEmpty()) to.add(new Lines.Mark(b.getTitle().trim(), deep, n));
      if (deep < 5 && b.hasChildren()) marks(b.getChildren(), deep + 1, to);
    }
  }

  /** What the file says of itself: the title and who wrote it. Often it is nothing, or the name of another file. */
  synchronized String[] says() {
    try {
      PdfDocument.Meta m = engine.getDocumentMeta(doc);
      return new String[] {good(m.getTitle()), good(m.getAuthor())};
    } catch (RuntimeException e) {
      return new String[] {"", ""};
    }
  }

  private static String good(String s) {
    s = s == null ? "" : s.trim();
    return s.length() < 3 || s.length() > 160 || s.matches("(?i).*\\.(?:docx?|pdf|indd|qxd|pmd|odt|rtf|p65|cdr)\\b.*|microsoft word.*|untitled.*|sem t[i\u00ed]tulo.*|documento?\\d*|user|admin.*|usu[a\u00e1]rio.*|owner|\\d+|.*\\\\.*|.*\ufffd.*") ? "" : s;
  }
}
