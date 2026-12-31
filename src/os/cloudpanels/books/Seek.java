package os.cloudpanels.books;

import android.graphics.Typeface;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Looks for words in the whole book, and shows every place where they are. */
final class Seek {
  private static final class Hit {
    int part, from, to;
    CharSequence text;
  }

  /** More than these, and he has to say more words. */
  private static final int MOST = 300;
  /** What was looked for the last time: when he comes back from one of the places, the list is still here. */
  private static Seek last;

  private final Volume of;
  private final String what;
  private final List<Hit> hits = new ArrayList<>();
  private volatile boolean stop;
  private boolean over;
  private int percent;
  private Window on;

  private Seek(Volume v, String what) {
    of = v;
    this.what = what;
  }

  static void forget(Volume v) {
    if (last == null || last.of != v) return;
    last.stop = true;
    last.on = null;
    last = null;
  }

  static void open(Study s, String what) {
    what = what.trim();
    if (last != null && last.of != s.v) forget(last.of);
    if (!what.isEmpty() && (last == null || !last.what.equals(what))) begin(s, what);
    new Window(s, last);
  }

  private static void begin(final Study s, String what) {
    if (last != null) last.stop = true;
    final Seek q = last = new Seek(s.v, what);
    final char[] w = Find.what(what);
    if (w.length == 0) {
      last = null;
      return;
    }
    new Thread("busca no livro") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND + android.os.Process.THREAD_PRIORITY_MORE_FAVORABLE * 3);
        int n = q.of.parts(), many = 0;
        for (int i = 0; i < n && !q.stop && many < MOST; i++) {
          final List<Hit> got = new ArrayList<>();
          try {
            Part p = q.of.part(i);
            for (int[] x = Find.next(p, w, 0); x != null && many < MOST; x = Find.next(p, w, x[1])) {
              Hit h = new Hit();
              h.part = i;
              h.from = x[0];
              h.to = x[1];
              int[] at = new int[2];
              SpannableString t = new SpannableString(Find.around(p, x[0], x[1], 44, 96, at));
              t.setSpan(new ForegroundColorSpan(Ink.LIME), at[0], at[1], 0);
              t.setSpan(new StyleSpan(Typeface.BOLD), at[0], at[1], 0);
              h.text = t;
              got.add(h);
              many++;
            }
          } catch (Exception | OutOfMemoryError e) {
            android.util.Log.w("duo", "busca", e);
          }
          final int done = 100 * (i + 1) / n;
          final boolean end = i + 1 == n || many >= MOST;
          s.main.post(() -> {
            if (q.stop) return;
            q.hits.addAll(got);
            q.percent = done;
            q.over = end;
            if (q.on != null && (!got.isEmpty() || end || done % 5 == 0)) q.on.fresh();
          });
        }
      }
    }.start();
  }

  /** What shows on the screen. */
  private static final class Window {
    private final Study s;
    private final Kit k;
    private final Kit.Sheet sheet;
    private final TextView say;
    private Seek q;

    Window(final Study s, Seek had) {
      this.s = s;
      k = s.k;
      q = had;
      sheet = k.sheet(T.s("Search in the book")).wide(620);
      final EditText e = k.field(T.s("A word, a name or a few words"), q == null ? "" : q.what, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 80);
      e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
      e.setSingleLine();
      LinearLayout r = k.row();
      k.add(r, e, 0, -2, 1);
      k.gap(r, 8);
      Runnable go = () -> {
        String w = e.getText().toString().trim();
        if (w.isEmpty()) return;
        ((android.view.inputmethod.InputMethodManager) s.getSystemService(android.content.Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(e.getWindowToken(), 0);
        if (q != null) q.on = null;
        begin(s, w);
        q = last;
        if (q != null) q.on = this;
        fresh();
      };
      k.enter(e, go);
      k.add(r, k.icon("search", T.s("Search"), 22, Ink.ONLIME, Ink.LIME, go), 50, 50);
      k.put(sheet.body, r);
      k.gap(sheet.body, 8);
      say = k.text("", 13.5f, Ink.MUTED);
      k.put(sheet.body, say);
      sheet.rows(() -> q == null ? 0 : q.hits.size(), this::hit);
      sheet.onClose = () -> {
        if (q != null) q.on = null;
      };
      if (q != null) q.on = this;
      tell();
      sheet.show();
      if (q == null) k.keyboard(e);
    }

    private void tell() {
      int n = q == null ? 0 : q.hits.size();
      say.setText(q == null ? T.s("Accents and capitals make no difference.") : !q.over ? T.s("Searching… {0}%", q.percent) + (n > 0 ? "   ·   " + places(n) : "") : n == 0 ? T.s("These words are nowhere in the book.") : n >= MOST ? T.s("The first {0} places. With more words, there are fewer.", n) : places(n));
    }

    private static String places(int n) {
      return n == 1 ? T.s("1 place") : T.s("{0} places", n);
    }

    void fresh() {
      tell();
      sheet.again();
      sheet.fit();
    }

    private View hit(int i, View old) {
      final Hit h = q.hits.get(i);
      LinearLayout r = k.pad(k.col(), 12, 9, 12, 10);
      r.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
      k.put(r, k.one(k.text(s.spot(h.part, h.from), 12.5f, Ink.MUTED)));
      k.gap(r, 4);
      TextView t = k.most(k.text(h.text, 15, Ink.TEXT), 3);
      t.setTypeface(Pen.face(s, s.look.face, 0));
      k.put(r, t);
      k.act(r, () -> {
        sheet.close();
        s.bars(false);
        s.show(h.part, h.from, h.to);
      });
      return r;
    }
  }
}
