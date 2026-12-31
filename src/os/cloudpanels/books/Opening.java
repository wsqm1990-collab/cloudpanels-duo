package os.cloudpanels.books;

import java.io.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.ArchiveIndex;

/** Opens whatever he has, by what the file is and not by what it is called. */
final class Opening {
  private Opening() {}

  /** What a file is by how it begins: one of the kinds. */
  static int kind(ArchiveIndex.Source s) throws Exception {
    byte[] b = s.part(0, (int) Math.min(68, s.size()));
    if (b.length > 4 && b[0] == 'P' && b[1] == 'K' && b[2] == 3) return Kind.EPUB;
    String t = new String(b, "ISO-8859-1");
    if (b.length == 68 && (t.startsWith("BOOKMOBI", 60) || t.startsWith("TEXtREAd", 60))) return Kind.MOBI;
    if (t.contains("%PDF")) return Kind.PDF;
    if (t.startsWith("CONT") || t.startsWith("\u00eaDRMION")) throw new IOException("kfx");
    if (t.contains("<fulfillmentToken")) throw new IOException("acsm");
    for (int i = 0; i < Math.min(b.length, 32); i++) if (b[i] == 0 && !(b[0] == (byte) 0xff || b[0] == (byte) 0xfe)) throw new IOException("format");
    return Kind.TEXT;
  }

  /** Only what it is called, who wrote it and its cover. For a book that is far away too. */
  static Volume look(ArchiveIndex.Source s, String name) throws Exception {
    switch (kind(s)) {
      case Kind.EPUB:
        return new Epub(s);
      case Kind.MOBI:
        return new Mobi(s);
      case Kind.PDF:
        return null;
      default:
        return new Plain(s.part(0, (int) Math.min(s.size(), 60000)), name);
    }
  }

  /** All of it, to be read. Not a PDF, which has its own way. */
  static Volume open(File f) throws Exception {
    ArchiveIndex.Source s = new ArchiveIndex.Local(f);
    if (s.size() < 1) throw new IOException("gone");
    switch (kind(s)) {
      case Kind.EPUB:
        Epub e = new Epub(s);
        e.list();
        return e;
      case Kind.MOBI:
        Mobi m = new Mobi(s);
        m.open();
        return m;
      case Kind.PDF:
        throw new IOException("pdf");
      default:
        if (s.size() > 24 << 20) throw new IOException("large");
        return new Plain(Books.read(f), f.getName());
    }
  }

  /** Whether trying again another day would be the same. */
  static boolean sure(Throwable e) {
    String m = String.valueOf(e.getMessage());
    return m.equals("locked") || m.equals("kfx") || m.equals("acsm") || m.equals("format") || m.equals("password");
  }

  static String words(Throwable e) {
    if (e instanceof OutOfMemoryError) return T.s("This book is too large for the memory of the tablet.");
    return words(String.valueOf(e.getMessage()));
  }

  static String words(String why) {
    switch (why) {
      case "password":
        return T.s("This PDF has a password, and files with a password do not open here.");
      case "locked":
        return T.s("This book is protected by the shop where it was bought, and opens only in the app or in the device of that shop. The ones without that protection open here.");
      case "kfx":
        return T.s("This file is of the newest kind of the Kindle (KFX), which only the Kindle itself opens. The same book as EPUB, MOBI or AZW3 opens here.");
      case "acsm":
        return T.s("This is not the book yet: it is a ticket that the app of the shop changes for the book.");
      case "large":
        return T.s("This book is too large for the memory of the tablet.");
      case "gone":
        return T.s("The file is no longer in its place. Check that the memory card is in.");
      default:
        return T.s("This file is damaged, or is not a book of a kind that the tablet knows. EPUB, MOBI, AZW3, PDF and TXT open here.");
    }
  }
}
