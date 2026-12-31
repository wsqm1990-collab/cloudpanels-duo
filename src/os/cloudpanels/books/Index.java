package os.cloudpanels.books;

import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The chapters of the book, the pages that he marked, and the words that he painted. */
final class Index {
  private static int last;
  private final Study s;
  private final Kit k;
  private final Kit.Sheet sheet;

  static void open(Study s) {
    if (s.where != null && s.marks != null) new Index(s, last == 2 && !s.marks.glows.isEmpty() ? 2 : s.where.chapters.isEmpty() || last == 1 && !s.marks.all.isEmpty() ? 1 : 0);
  }

  private Index(Study s, int tab) {
    this.s = s;
    k = s.k;
    sheet = k.sheet(T.s("Contents")).wide(620);
    fill(tab);
    sheet.show();
    if (tab == 0) here();
  }

  private void fill(int tab) {
    last = tab;
    sheet.single();
    sheet.body.removeAllViews();
    LinearLayout r = k.row();
    k.add(r, k.tabs(new String[] {T.s("Chapters"), T.s("Marks"), T.s("Highlights~2")}, null, tab, n -> {
      fill(n);
      sheet.fit();
      if (n == 0) here();
    }), -2, -2);
    k.put(sheet.body, r);
    k.gap(sheet.body, 8);
    if (tab == 0 && s.where.chapters.isEmpty()) sheet.say(T.s("This book does not say which chapters it has."));
    else if (tab == 0) sheet.rows(s.where.chapters.size(), this::chapter);
    else if (tab == 2 && s.marks.glows.isEmpty()) sheet.say(T.s("Nothing highlighted yet. Hold a finger on a word, pull the ends to take more of them, and choose a color. There you can also write a note."));
    else if (tab == 2) {
      sheet.stay(T.s("Save them in a file"), "save", Kit.SECOND, this::file);
      sheet.rows(() -> s.marks.glows.size(), this::glow);
    } else if (s.marks.all.isEmpty()) sheet.say(T.s("No page marked yet. With the book open, tap the top right corner of a page to mark it."));
    else sheet.rows(() -> s.marks.all.size(), this::mark);
  }

  private int on() {
    return s.b == null ? -1 : s.where.chapter(s.b.part, s.b.at);
  }

  /** To where he is. */
  private void here() {
    int n = on();
    if (n > 5) sheet.to(n - 3);
  }

  private View chapter(int i, View old) {
    Volume.Chapter c = s.where.chapters.get(i);
    boolean on = i == on();
    LinearLayout r = k.pad(k.row(), 12 + 16 * Math.min(4, c.deep), 13, 12, 13);
    r.setBackground(Ink.touch(k.density, on ? 0x22c5ef62 : 0x00101010, 10, 0));
    TextView t = c.deep == 0 ? k.strong(c.name, 15.5f, on ? Ink.LIME : Ink.TEXT) : k.text(c.name, 15, on ? Ink.LIME : 0xffc3cfdc);
    k.add(r, k.most(t, 3), 0, -2, 1);
    int n = s.where.start(i);
    if (n > 0) {
      k.gap(r, 12);
      k.add(r, k.text(String.valueOf(n), 13.5f, on ? Ink.LIME : Ink.DIM), -2, -2);
    }
    k.act(r, () -> {
      sheet.close();
      s.bars(false);
      s.jump(c.part, Math.max(0, s.where.begins[i]), c.at);
    });
    return r;
  }

  /** Some words that he painted, and what he wrote about them. */
  private View glow(int i, View old) {
    final Marks.Glow g = s.marks.glows.get(i);
    LinearLayout r = k.pad(k.row(), 10, 9, 2, 9);
    r.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    View ink = new View(s);
    ink.setBackground(Ink.box(k.density, Look.GLOWS[0][g.color & 3], 2, 0));
    k.add(r, ink, 4, -1);
    k.gap(r, 12);
    LinearLayout copy = k.col();
    k.put(copy, k.one(k.text(s.spot(g.part, g.from), 12.5f, Ink.MUTED)));
    k.gap(copy, 4);
    TextView t = k.most(k.text(g.words, 15, Ink.TEXT), 4);
    t.setTypeface(Pen.face(s, s.look.face, 0));
    k.put(copy, t);
    if (!g.note.isEmpty()) {
      k.gap(copy, 5);
      k.put(copy, k.most(k.text(g.note, 14, Ink.LIME), 4));
    }
    k.add(r, copy, 0, -2, 1);
    k.gap(r, 6);
    k.add(r, k.icon("trash", T.s("Take the highlight off"), 20, Ink.DIM, 0, () -> k.confirm(T.s("Take the highlight off?"), g.note.isEmpty() ? T.s("The words stay in the book: only the color goes.") : T.s("What you wrote about it goes too."), T.s("Take it off"), () -> {
      s.erase(g);
      if (s.marks.glows.isEmpty()) fill(2);
      else sheet.again();
    })), 46, 46);
    k.act(r, () -> {
      sheet.close();
      s.bars(false);
      s.show(g);
    });
    return r;
  }

  /** All of them, as text that any app opens. */
  private void file() {
    StringBuilder b = new StringBuilder(s.b.title).append(s.b.author.isEmpty() ? "" : "\n" + s.b.author).append("\n");
    for (Marks.Glow g : s.marks.glows) {
      b.append("\n").append(s.spot(g.part, g.from)).append("\n\u201c").append(g.words).append("\u201d\n");
      if (!g.note.isEmpty()) b.append(T.s("Note")).append(": ").append(g.note).append("\n");
    }
    final byte[] all;
    try {
      all = b.toString().replace("\n", "\r\n").getBytes("UTF-8");
    } catch (java.io.UnsupportedEncodingException never) {
      return;
    }
    final String name = (s.b.title.length() > 60 ? s.b.title.substring(0, 60) : s.b.title).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", " ").trim() + " - " + T.s("Highlights~2").toLowerCase(T.locale) + ".txt";
    final java.io.File dir = new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS), "CLOUDE OS"), f = new java.io.File(dir, name);
    s.books.disk.execute(() -> {
      dir.mkdirs();
      final boolean ok = Books.write(f, all);
      if (ok) android.media.MediaScannerConnection.scanFile(s.getApplicationContext(), new String[] {f.getPath()}, null, null);
      s.main.post(() -> k.toast(ok ? T.s("Saved in Download, in the CLOUDE OS folder") : T.s("It was not possible to save the file.")));
    });
  }

  private View mark(int i, View old) {
    Marks.Mark m = s.marks.all.get(i);
    LinearLayout r = k.pad(k.row(), 12, 8, 2, 8);
    r.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    LinearLayout copy = k.col();
    k.put(copy, k.one(k.text(s.spot(m.part, m.at), 12.5f, Ink.LIME)));
    k.gap(copy, 4);
    k.put(copy, k.most(k.text(m.words.isEmpty() ? T.s("A page with a picture") : m.words, 14.5f, Ink.TEXT), 3));
    k.add(r, copy, 0, -2, 1);
    k.gap(r, 6);
    k.add(r, k.icon("trash", T.s("Take the mark off"), 20, Ink.DIM, 0, () -> {
      s.marks.remove(m);
      s.marks.keep(s.books);
      s.unmarked();
      if (s.marks.all.isEmpty()) fill(1);
      else sheet.again();
    }), 46, 46);
    k.act(r, () -> {
      sheet.close();
      s.bars(false);
      s.jump(m.part, m.at, null);
    });
    return r;
  }
}
