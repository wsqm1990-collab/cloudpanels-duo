package os.cloudpanels.reader;

import android.content.*;
import android.graphics.*;
import android.os.*;
import com.shockwave.pdfium.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import os.cloudpanels.cloude.T;

/**
 * A comic: a file on the tablet, or one in a MEGA folder read a page at a time from where it is. What
 * it is comes from its first bytes, not from its name. Nothing here runs on the UI thread.
 */
final class Book {
  final String title, folder, ext, id;
  final File local;
  final Cloud remote;
  final boolean sample;
  /** For a copy saved from MEGA: which file it is there. */
  final String node;
  /** Which saved access it came from. Empty: a link used only this time. */
  String shelf = "";
  /** Where it is in the library, from the top: folders apart by " / ". */
  String where;
  private String tag;

  private ArchiveIndex.Source source;
  private ArchiveIndex zip;
  private Rar rar;
  private Pdf pdf;
  private volatile Bale bale;
  private boolean single, listed;
  private volatile boolean away;
  private Stash stash;

  interface Monitor {
    void progress(int percent);
  }

  /** For what must come down whole before the first page: a PDF, or one of the old CBR packed as one. */
  volatile Monitor monitor;
  /** It is coming down whole now. */
  volatile boolean fetching;

  Book(File f, Cloud cloud, boolean demo) {
    this(f, cloud, demo, demo ? "lumen" : hash(f != null && cloud == null ? "file:" + f.getPath() : "mega:" + cloud.node));
  }

  /** A copy saved from MEGA: the same comic as the one there, so both are always on the same page. */
  Book(File f, String node, String folder, String name) {
    local = f;
    remote = null;
    sample = false;
    this.node = node;
    ext = ArchiveIndex.ext(name);
    title = plain(name);
    this.folder = folder;
    id = hash("mega:" + node);
  }

  private Book(File f, Cloud cloud, boolean demo, String id) {
    sample = demo;
    local = f;
    remote = cloud;
    node = null;
    String n = demo ? "Lumen · Signal 07.cbz" : f != null ? f.getName() : cloud.name;
    ext = ArchiveIndex.ext(n);
    title = plain(n);
    folder = demo ? "CloudPanels" : f != null ? f.getParent() : cloud.dir;
    this.id = id;
  }

  /** Nobody is reading it: what it needs whole on the tablet has a place apart, and what is being read stays where it is. */
  private boolean aside;

  /** The same comic, to be looked through where nobody sees. */
  Book aside() {
    Book b = own();
    b.aside = true;
    return b;
  }

  /** The same comic, to be opened apart from this one. */
  Book own() {
    if (sample) return new Book(local, null, true);
    if (remote != null) return new Book(null, remote.twin(), false);
    return node != null ? new Book(local, node, folder, title + "." + ext) : new Book(local, null, false);
  }

  private static String plain(String n) {
    return n.lastIndexOf('.') > 0 ? n.substring(0, n.lastIndexOf('.')) : n;
  }

  private static final ThreadLocal<MessageDigest> SHA = new ThreadLocal<>();

  static String hash(String s) {
    try {
      MessageDigest sha = SHA.get();
      if (sha == null) SHA.set(sha = MessageDigest.getInstance("SHA-256"));
      byte[] v = sha.digest(s.getBytes("UTF-8"));
      char[] t = new char[32];
      for (int i = 0; i < 16; i++) {
        t[2 * i] = "0123456789abcdef".charAt(v[i] >> 4 & 15);
        t[2 * i + 1] = "0123456789abcdef".charAt(v[i] & 15);
      }
      return new String(t);
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  private int[] sorted;
  private int place;
  /** Where it is in the last list of everything that was made. */
  int order;

  /** Its place in the reading order on the screen. */
  int place() {
    return place;
  }

  void place(int n) {
    place = n;
  }

  static void sort(List<Book> all) {
    for (Book b : all) if (b.sorted == null) b.sorted = Names.key(b.title);
    Collections.sort(all, (a, b) -> Names.compare(a.sorted, b.sorted));
  }

  /** What a search looks at. */
  String tag() {
    if (tag == null) tag = ArchiveIndex.norm(title + " " + folder + " " + ext);
    return tag;
  }

  private long bytes;

  /** From the list kept from another day: the card does not have to be asked. */
  Book sized(long n) {
    bytes = n;
    return this;
  }

  String group() {
    return remote == null && local != null && !sample && folder.startsWith("/") ? new File(folder).getName() : folder;
  }

  String key(String s) {
    return id + "." + s;
  }

  /** Which file it is in MEGA, if it is from there. */
  String node() {
    return remote != null ? remote.node : node;
  }

  /** Asked by each cover on the screen: the card says it only once. */
  long size() {
    if (local == null) return remote.size();
    if (bytes <= 0) bytes = local.length();
    return bytes;
  }

  // ---- Opening -----------------------------------------------------------------

  /** Whether its pages come over the network. */
  boolean away() {
    return away;
  }

  /** Whether page i can be had now, without waiting for the network, nor for the ones packed before it. */
  boolean here(int i) {
    Bale b = bale;
    return b != null ? b.has(i) : !away;
  }

  /** Its pages were packed as one, and are coming out of it one after the other. */
  boolean packed() {
    return bale != null;
  }

  /** What was packed as one begins to come out. news: each time that there is one more page, from any thread. */
  void unpack(Runnable news) {
    Bale b = bale;
    if (b != null) b.go(news);
  }

  boolean isPdf() {
    return ext.equals("pdf") || pdf != null;
  }

  synchronized void open(Context c, Stash stash) throws Exception {
    if (source != null) return;
    this.stash = stash;
    File f = local != null ? local : Saver.saved(c, remote.node);
    if (f != null && !(f.isFile() && f.canRead())) throw new FileNotFoundException("gone");
    ArchiveIndex.Source s = f != null ? new ArchiveIndex.Local(f) : remote;
    ArchiveIndex.check(s.size() > 0);
    away = f == null;
    try {
      recognize(c, s, f);
      source = s;
    } finally {
      if (source == null) release();
    }
  }

  private void recognize(Context c, ArchiveIndex.Source s, File f) throws Exception {
    if (ArchiveIndex.image("p." + ext)) {
      single = true;
      return;
    }
    // One that was packed as a whole, and all of it is here from another day.
    if (!ext.equals("pdf") && (bale = Bale.whole(c, id, f, remote, aside)) != null) return;
    IOException first = null;
    if (ArchiveIndex.zipped("." + ext))
      try {
        zip = new ArchiveIndex(s, false);
        return;
      } catch (IOException e) {
        if (!"format".equals(e.getMessage())) throw e;
        first = e; // Many a .cbz is a RAR with another name, and the other way round.
      }
    if (away && stash != null && ext.matches("cbr|rar") && (rar = stash.index(id, s)) != null) {
      listed = true;
      if (!rar.chained()) return;
    }
    byte[] b = s.part(0, (int) Math.min(512, s.size()));
    if (Rar.is(b)) {
      if (rar == null) (rar = new Rar(s, b)).titled(title);
      if (!rar.chained()) return;
      // The old kind of it only opens from a file on the tablet.
      boolean old = rar.old();
      rar = null;
      listed = false;
      bale = Bale.of(c, id, f == null && old ? fetch(c) : f, remote, aside);
    }
    else if (starts(b, "%PDF") || ext.equals("pdf")) pdf = new Pdf(c, f != null ? f : fetch(c));
    else if (starts(b, "7z\u00bc\u00af\u0027\u001c")) bale = Bale.of(c, id, f, remote, aside);
    else if (ext.matches("tar|cbt") || b.length > 262 && new String(b, 257, 5, "US-ASCII").equals("ustar"))
      zip = new ArchiveIndex(s, true);
    else if (first != null) throw first;
    else {
      ArchiveIndex.check(starts(b, "PK"));
      zip = new ArchiveIndex(s, false);
    }
  }

  private static boolean starts(byte[] b, String magic) {
    if (b.length < magic.length()) return false;
    for (int i = 0; i < magic.length(); i++) if ((b[i] & 255) != magic.charAt(i)) return false;
    return true;
  }

  /** A PDF can only be opened whole, and so can some CBR. The last one stays here, so opening it again is immediate. */
  private File fetch(Context c) throws Exception {
    final long length = remote.size();
    final String read = "duo-pdf-", kind = aside ? "duo-volume-" : read, name = kind + id + ".pdf";
    List<File> places = new ArrayList<>();
    places.add(c.getCacheDir());
    for (File d : c.getExternalCacheDirs()) if (d != null) places.add(d);
    if (aside) for (File d : places) if (new File(d, read + id + ".pdf").length() == length) return new File(d, read + id + ".pdf");
    for (File d : places) {
      File f = new File(d, name);
      if (f.length() == length) return f;
      others(d, kind);
    }
    File room = null;
    for (int i = places.size() - 1; i >= 0; i--)
      if (places.get(i).getUsableSpace() > length + 64L * ArchiveIndex.MB) room = places.get(i);
    if (room == null) throw new IOException("space");
    File f = new File(room, name), part = new File(room, name + ".part");
    final long[] done = {0};
    fetching = true;
    try {
      try (FileOutputStream out = new FileOutputStream(part)) {
        remote.copy(
            0,
            (b, n) -> {
              out.write(b, 0, n);
              int before = (int) (done[0] * 100 / length);
              done[0] += n;
              Monitor m = monitor;
              if (m != null && done[0] * 100 / length != before) m.progress((int) (done[0] * 100 / length));
            });
      }
      ArchiveIndex.check(done[0] == length && part.renameTo(f));
      return f;
    } finally {
      fetching = false;
      part.delete();
    }
  }

  private static void others(File d, String kind) {
    File[] all = d.listFiles((x, n) -> n.startsWith(kind));
    if (all != null) for (File o : all) o.delete();
  }

  /** What was brought whole only to be looked through goes away. */
  static void over(Context c) {
    others(c.getCacheDir(), "duo-volume-");
    for (File d : c.getExternalCacheDirs()) if (d != null) others(d, "duo-volume-");
    Bale.over(c);
  }

  synchronized void release() {
    if (pdf != null) pdf.close();
    if (bale != null) bale.close();
    bale = null;
    source = null;
    zip = null;
    rar = null;
    pdf = null;
    single = listed = false;
    monitor = null;
  }

  // ---- Transfers ---------------------------------------------------------------

  void ready() {
    if (remote != null) remote.ready();
    Bale b = bale;
    if (b != null) b.ready();
  }

  /** Whatever is coming down is not wanted any more. */
  void drop() {
    if (remote != null) remote.drop();
    Bale b = bale;
    if (b != null) b.drop();
  }

  /** 0 to 100 of the page coming down now, or -1. */
  int percent() {
    Bale b = bale;
    if (b != null) return b.percent();
    return remote == null || !away || remote.goal < 100000 ? -1 : (int) (remote.got * 100L / remote.goal);
  }

  // ---- Pages -------------------------------------------------------------------

  /** Pages found so far. */
  synchronized int count() {
    return single ? 1 : zip != null ? zip.count() : rar != null ? rar.count() : bale != null ? bale.count() : pdf != null ? pdf.pages : 0;
  }

  /** The number of pages, or about how many while they are still being found. */
  synchronized int guess() {
    return rar != null ? rar.guess() : count();
  }

  synchronized boolean complete() {
    return rar == null || rar.complete();
  }

  /** Looks for one more page. False when there are no more. */
  synchronized boolean more() throws Exception {
    if (rar == null || !rar.step()) {
      if (rar != null && !listed && away && stash != null) stash.keepIndex(id, source, rar);
      listed = true;
      return false;
    }
    return true;
  }

  /** Looks until page i is found and its number is sure. False: there is no such page. */
  boolean reach(int i) throws Exception {
    while (!firm(i) && more()) {}
    return i >= 0 && i < count();
  }

  /** Page i is already found, and its number will not change. */
  synchronized boolean firm(int i) {
    return rar == null || rar.firm(i);
  }

  /** A CBR whose pages are in no order: only after all are found one knows which is the first. */
  synchronized boolean mixed() {
    return rar != null && rar.mixed();
  }

  /** What it is, and not what its name says. After open(). */
  synchronized boolean isRar() {
    return rar != null;
  }

  /** The file of page i inside the comic, by which it is found again if numbers change. */
  synchronized String name(int i) {
    return rar != null && i >= 0 && i < rar.count() ? rar.name(i) : "";
  }

  /** Where page i is inside of the comic, whatever kind of file it is; the folders may be its chapters. */
  synchronized String path(int i) {
    String s = zip != null ? zip.name(i) : rar != null ? rar.name(i) : bale != null ? bale.name(i) : "";
    return s.replace('\\', '/');
  }

  /** What a catalogue program wrote about it, inside of the file. Empty: nothing. */
  synchronized String about() {
    try {
      return zip == null ? "" : zip.about();
    } catch (Exception damaged) {
      return "";
    }
  }

  synchronized int find(String name) {
    return rar == null ? -1 : rar.find(name);
  }

  /** How the file is made, for the diagnosis screen. */
  synchronized String kind() {
    return rar != null ? rar.kind() : bale != null ? "7Z" : pdf != null ? "PDF" : single ? T.s("Image") : ext.matches("tar|cbt") ? "TAR" : "ZIP";
  }

  synchronized byte[] bytes(int i) throws Exception {
    ArchiveIndex.check(i >= 0 && i < count());
    if (zip != null) return zip.bytes(i);
    if (rar != null) return rar.bytes(i);
    if (bale != null) return bale.bytes(i);
    ArchiveIndex.check(source.size() <= ArchiveIndex.MAX);
    return source.part(0, (int) source.size());
  }

  /** Page i for its cover: nothing that takes long begins because of it. */
  synchronized byte[] glance(int i) throws Exception {
    return bale != null ? bale.alone(i) : bytes(i);
  }

  synchronized Bitmap draw(int i, int limit) throws Exception {
    ArchiveIndex.check(i >= 0 && i < count());
    return pdf.bitmap(i, limit);
  }

  /** One page by itself, for a cover. */
  synchronized Bitmap image(Context c, Stash stash, int i, int limit) throws Exception {
    open(c, stash);
    ArchiveIndex.check(reach(i));
    return pdf != null ? draw(i, limit) : decode(glance(i), limit, false, null);
  }

  /**
   * The picture in memory, no bigger than this screen can show. spare: one that is not needed any
   * more, whose memory is used again: on this Android each new one makes everything stop for a while.
   */
  static Bitmap decode(byte[] bytes, int limit, boolean rich, Bitmap spare) throws IOException {
    Bitmap own = rich ? null : Plate.small(bytes, Math.min(limit * 1.65f, 1700), limit < 400 ? 150000 : 1700000, spare);
    if (own != null) return own;
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inJustDecodeBounds = true;
    BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
    int w = o.outWidth, h = o.outHeight;
    ArchiveIndex.check(w > 0 && h > 0 && (long) w * h <= 200000000L);
    o.inJustDecodeBounds = false;
    o.inPreferredConfig = rich ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
    int by = 1;
    // 2048 is as much as the graphics of this tablet take in one picture.
    while (Math.max(w, h) / by > Math.min(limit * 1.65, 2048) || (long) (w / by) * (h / by) > (limit < 400 ? 150000 : 2500000))
      by *= 2;
    o.inSampleSize = by;
    o.inMutable = true;
    o.inTempStorage = new byte[32768];
    Bitmap b = null;
    if (spare != null) {
      o.inBitmap = spare;
      try {
        b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
      } catch (IllegalArgumentException doesNotFit) {
        b = null;
      }
      o.inBitmap = null;
    }
    if (b == null) b = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, o);
    ArchiveIndex.check(b != null);
    return b;
  }

  private static final class Pdf {
    private final PdfiumCore engine;
    private final File file;
    private PdfDocument doc;
    private int used;
    final int pages;

    Pdf(Context c, File f) throws Exception {
      engine = new PdfiumCore(c);
      file = f;
      again();
      pages = engine.getPageCount(doc);
      if (pages < 1 || pages > ArchiveIndex.LIMIT) {
        close();
        throw new IOException("format");
      }
    }

    private void again() throws Exception {
      close();
      ParcelFileDescriptor pd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
      try {
        doc = engine.newDocument(pd);
      } finally {
        if (doc == null) pd.close();
      }
      used = 0;
    }

    void close() {
      if (doc != null) engine.closeDocument(doc);
      doc = null;
    }

    Bitmap bitmap(int page, int target) throws Exception {
      if (used++ >= 10) again(); // Pages stay in memory until the document is closed.
      engine.openPage(doc, page);
      int w = engine.getPageWidthPoint(doc, page), h = engine.getPageHeightPoint(doc, page);
      ArchiveIndex.check(w > 0 && h > 0);
      float factor = Math.min(target, 1580) / (float) Math.max(w, h);
      int dw = Math.max(1, Math.round(w * factor)), dh = Math.max(1, Math.round(h * factor));
      Bitmap out = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888);
      out.eraseColor(Color.WHITE);
      engine.renderPageBitmap(doc, out, page, 0, 0, dw, dh);
      return out;
    }
  }
}
