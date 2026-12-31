package os.cloudpanels.books;

import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The chapters of the book, and the pages that he marked. */
final class Index {
  private static int last;
  private final Study s;
  private final Kit k;
  private final Kit.Sheet sheet;

  static void open(Study s) {
    if (s.where != null && s.marks != null) new Index(s, s.where.chapters.isEmpty() || last == 1 && !s.marks.all.isEmpty() ? 1 : 0);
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
    k.add(r, k.tabs(new String[] {T.s("Chapters"), T.s("Marks")}, null, tab, n -> {
      fill(n);
      sheet.fit();
      if (n == 0) here();
    }), -2, -2);
    k.put(sheet.body, r);
    k.gap(sheet.body, 8);
    if (tab == 0 && s.where.chapters.isEmpty()) sheet.say(T.s("This book does not say which chapters it has."));
    else if (tab == 0) sheet.rows(s.where.chapters.size(), this::chapter);
    else if (s.marks.all.isEmpty()) sheet.say(T.s("No page marked yet. With the book open, tap the top right corner of a page to mark it."));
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

  private View mark(int i, View old) {
    Marks.Mark m = s.marks.all.get(i);
    LinearLayout r = k.pad(k.row(), 12, 8, 2, 8);
    r.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    LinearLayout copy = k.col();
    String c = s.where.name(m.part, m.at);
    double much = s.where.before(m.part, m.at) / s.where.all();
    k.put(copy, k.one(k.text((c.isEmpty() ? "" : c + "   ·   ") + (int) (100 * much) + "%", 12.5f, Ink.LIME)));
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
