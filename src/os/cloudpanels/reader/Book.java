package os.cloudpanels.reader;

import android.content.*;
import android.graphics.*;
import android.os.*;
import com.github.junrar.*;
import com.github.junrar.rarfile.*;
import com.shockwave.pdfium.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;

/** All indexing, file access and rasterisation happen outside the UI thread. */
final class Book {
  final String title, folder, ext, id, searchTag;
  File local;
  private boolean temporary;
  final Cloud remote;
  final boolean sample;
  private ArchiveIndex index;
  private RarStore v5;

  interface Monitor {
    boolean stopped();

    void progress(int n);
  }

  volatile Monitor monitor;
  private ArrayList<FileHeader> headers;
  private volatile int total;

  Book(File f, Cloud cloud, boolean demo) {
    sample = demo;
    local = f;
    remote = cloud;
    String n = demo ? "Lumen · Signal 07.cbz" : f != null ? f.getName() : cloud.name;
    ext = ArchiveIndex.ext(n);
    title = n.lastIndexOf('.') > 0 ? n.substring(0, n.lastIndexOf('.')) : n;
    folder = demo ? "CloudPanels" : f != null ? f.getParent() : cloud.dir;
    searchTag = cloud == null ? "" : ArchiveIndex.norm(title + " " + folder);
    id = demo ? "lumen" : hash(f != null ? "file:" + f.getPath() : "mega:" + cloud.node);
  }

  static String hash(String s) {
    try {
      byte[] v = MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"));
      StringBuilder t = new StringBuilder();
      for (int i = 0; i < 16; i++) t.append(Integer.toHexString((v[i] & 255) + 256).substring(1));
      return t.toString();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  String group() {
    return remote == null && local != null && !sample ? new File(folder).getName() : folder;
  }

  String key(String s) {
    return id + "." + s;
  }

  int count() {
    return total;
  }

  synchronized void release() {
    if (temporary && local != null) {
      local.delete();
      local = null;
      temporary = false;
    }
    index = null;
    v5 = null;
    monitor = null;
    headers = null;
    total = 0;
  }

  synchronized void load(Context c) throws Exception {
    if (total > 0) return;
    if (local == null && remote != null && ext.matches("cbr|rar|pdf")) {
      long length = remote.size();
      if (length < 1 || length > (ext.equals("pdf") ? 128L : 300L) * ArchiveIndex.MB)
        throw new IOException("bigfile");
      if (c.getCacheDir().getUsableSpace() < length + 16L * ArchiveIndex.MB)
        throw new IOException("space");
      File tmp = File.createTempFile("duo-hq-", "." + ext, c.getCacheDir());
      try {
        try (FileOutputStream out = new FileOutputStream(tmp)) {
          for (long i = 0; i < length; i += ArchiveIndex.MB) {
            if (Thread.currentThread().isInterrupted() || monitor != null && monitor.stopped())
              throw new InterruptedIOException();
            if (monitor != null) monitor.progress((int) (i * 100 / length));
            out.write(remote.part(i, (int) Math.min(ArchiveIndex.MB, length - i)));
          }
        }
        local = tmp;
        temporary = true;
      } finally {
        if (!temporary) tmp.delete();
      }
    }
    if (local != null) ArchiveIndex.check(local.isFile() && local.canRead());
    if (ext.matches("cbz|zip|cbt|tar")) {
      index =
          new ArchiveIndex(
              local != null ? new ArchiveIndex.Local(local) : remote, ext.matches("tar|cbt"));
      total = index.count();
    } else if (ext.matches("rar|cbr")) {
      ArchiveIndex.Local raw = new ArchiveIndex.Local(local);
      if (raw.size() >= 8 && RarStore.isV5(raw.part(0, 8))) {
        v5 = new RarStore(raw);
        total = v5.count();
        return;
      }
      Archive archive = new Archive(local, null);
      try {
        headers = new ArrayList<FileHeader>();
        ArchiveIndex.check(!archive.isEncrypted());
        for (FileHeader h : archive.getFileHeaders()) {
          if (!h.isDirectory() && ArchiveIndex.image(rarName(h))) {
            ArchiveIndex.check(
                !h.isSplitAfter()
                    && !h.isSplitBefore()
                    && !h.isEncrypted()
                    && !h.isSolid()
                    && headers.size() < 10000);
            headers.add(h);
          }
        }
        Collections.sort(headers, (a, b) -> ArchiveIndex.order(rarName(a), rarName(b)));
        ArchiveIndex.check(headers.size() > 0);
        total = headers.size();
      } finally {
        archive.close();
      }
    } else if (ext.equals("pdf")) {
      if (Build.VERSION.SDK_INT < 19) throw new IOException("pdf");
      ArchiveIndex.check(local.length() <= 128L * ArchiveIndex.MB);
      total = Pdf.count(c, local);
    } else total = 1;
  }

  static String rarName(FileHeader h) {
    return h.isUnicode() && h.getFileNameW() != null && h.getFileNameW().length() > 0
        ? h.getFileNameW()
        : h.getFileNameString();
  }

  private byte[] extract(int i) throws Exception {
    if (index != null) return index.bytes(i);
    if (v5 != null) return v5.bytes(i);
    if (headers != null) {
      final FileHeader old = headers.get(i);
      long n = old.getFullUnpackSize();
      ArchiveIndex.check(n > 0 && n <= ArchiveIndex.MAX);
      Archive archive = new Archive(local, null);
      try {
        for (FileHeader h : archive.getFileHeaders())
          if (h.getPositionInFile() == old.getPositionInFile() && h.getFullUnpackSize() == n) {
            final byte[] buf = new byte[(int) n];
            class Bounded extends OutputStream {
              int p = 0;

              public void write(int b) throws IOException {
                ArchiveIndex.check(p < buf.length);
                buf[p++] = (byte) b;
              }

              public void write(byte[] a, int j, int k) throws IOException {
                ArchiveIndex.check(k <= buf.length - p);
                System.arraycopy(a, j, buf, p, k);
                p += k;
              }
            }
            Bounded dest = new Bounded();
            archive.extractFile(h, dest);
            ArchiveIndex.check(dest.p == buf.length);
            return buf;
          }
      } finally {
        archive.close();
      }
      throw new IOException("cbr");
    }
    ArchiveIndex.Source s = local == null ? remote : new ArchiveIndex.Local(local);
    ArchiveIndex.check(s.size() > 0 && s.size() <= ArchiveIndex.MAX);
    return s.part(0, (int) s.size());
  }

  synchronized Bitmap image(Context c, int i, int limit) throws Exception {
    load(c);
    ArchiveIndex.check(i >= 0 && i < total);
    if (ext.equals("pdf")) return Pdf.bitmap(c, local, i, limit);
    byte[] bytes = extract(i);
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
    int w = o.outWidth, h = o.outHeight;
    ArchiveIndex.check(w > 0 && h > 0 && (long) w * h <= 100000000L);
    o.inJustDecodeBounds = false;
    o.inPreferredConfig = Bitmap.Config.RGB_565;
    int sampleSize = 1;
    while ((Math.max(w, h) / sampleSize > limit * 1.65)
        || (long) (w / sampleSize) * (h / sampleSize) > (limit < 400 ? 150000 : 2500000))
      sampleSize *= 2;
    o.inSampleSize = sampleSize;
    Bitmap b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
    ArchiveIndex.check(b != null);
    return b;
  }

  private static class Pdf {
    static int count(Context c, File f) throws Exception {
      PdfiumCore engine = new PdfiumCore(c);
      ParcelFileDescriptor pd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
      PdfDocument doc = null;
      try {
        doc = engine.newDocument(pd);
        int pages = engine.getPageCount(doc);
        ArchiveIndex.check(pages > 0 && pages <= 10000);
        return pages;
      } finally {
        if (doc != null) engine.closeDocument(doc);
        else pd.close();
      }
    }

    static Bitmap bitmap(Context c, File f, int page, int target) throws Exception {
      PdfiumCore engine = new PdfiumCore(c);
      ParcelFileDescriptor pd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
      PdfDocument doc = null;
      try {
        doc = engine.newDocument(pd);
        engine.openPage(doc, page);
        int w = engine.getPageWidthPoint(doc, page), h = engine.getPageHeightPoint(doc, page);
        ArchiveIndex.check(w > 0 && h > 0);
        float factor = Math.min(target, 1580) / (float) Math.max(w, h);
        int dw = Math.max(1, Math.round(w * factor)), dh = Math.max(1, Math.round(h * factor));
        Bitmap out = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888);
        out.eraseColor(Color.WHITE);
        engine.renderPageBitmap(doc, out, page, 0, 0, dw, dh);
        return out;
      } finally {
        if (doc != null) engine.closeDocument(doc);
        else pd.close();
      }
    }
  }
}
