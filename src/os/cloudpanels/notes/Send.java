package os.cloudpanels.notes;

import android.app.Activity;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import java.io.*;
import java.util.*;
import java.util.concurrent.Executor;
import os.cloudpanels.brisa.Out;
import os.cloudpanels.cloude.Kit;

/** Pages that leave the tablet, to be printed or kept elsewhere. */
final class Send {
  private Send() {}

  /** The ink goes as lines, not as a picture: it stays sharp at any size. */
  static void pdf(Activity a, Kit k, Executor io, Notebook book, List<String> pages) {
    Out.place(a, k, io, book.name, Out.PDF, (f, step) -> {
      PdfDocument d = new PdfDocument();
      try (FileOutputStream o = new FileOutputStream(f)) {
        int w = 526, h = 842, n = 0; // As tall as an A4 leaf.
        for (String id : pages) {
          File x = book.page(id);
          Page g;
          try {
            g = Page.read(x);
          } catch (IOException e) {
            continue;
          }
          if (!x.isFile()) {
            g.paper = book.paper;
            g.tint = book.tint;
          }
          PdfDocument.Page q = d.startPage(new PdfDocument.PageInfo.Builder(w, h, n + 1).create());
          Canvas c = q.getCanvas();
          c.scale(w / (float) Page.W, h / (float) Page.H);
          Notebook.draw(a, c, g.marks, g.words, g.paper, g.tint, true);
          d.finishPage(q);
          if (!step.at(++n, pages.size())) return false;
        }
        if (n == 0) return false;
        d.writeTo(o);
        return true;
      } finally {
        d.close();
      }
    });
  }

  static void picture(Activity a, Kit k, Executor io, String name, Page g) {
    List<Page.Mark> marks = new ArrayList<>(g.marks);
    List<Page.Words> words = new ArrayList<>(g.words);
    int paper = g.paper, tint = g.tint;
    Out.place(a, k, io, name, Out.PNG, (f, step) -> {
      Bitmap b = Bitmap.createBitmap(1250, 2000, Bitmap.Config.ARGB_8888);
      try (FileOutputStream o = new FileOutputStream(f)) {
        Canvas c = new Canvas(b);
        c.scale(1.25f, 1.25f);
        Notebook.draw(a, c, marks, words, paper, tint, true);
        return b.compress(Bitmap.CompressFormat.PNG, 100, o);
      } finally {
        b.recycle();
      }
    });
  }
}
