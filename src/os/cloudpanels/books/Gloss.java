package os.cloudpanels.books;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.*;
import android.text.*;
import android.text.method.LinkMovementMethod;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.*;
import java.util.regex.*;
import os.cloudpanels.cloude.*;

/**
 * What the dictionary that comes with the app says of a word: at once, without internet, and for nothing. It is of Portuguese, and tells
 * all that a word can mean; what it means in one sentence, the assistant tells, and is a button away.
 */
final class Gloss {
  private static final int SIZE = 16;
  private static Lexicon words;

  private static synchronized Lexicon words(Context c) throws IOException {
    if (words != null) return words;
    final AssetFileDescriptor fd = c.getApplicationContext().getAssets().openFd("livros/palavras.dic");
    final FileInputStream in = new FileInputStream(fd.getFileDescriptor());
    final FileChannel all = in.getChannel();
    final long from = fd.getStartOffset();
    return words = new Lexicon(new Lexicon.Source() {
      public byte[] read(int at, int n) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(n);
        while (b.hasRemaining()) if (all.read(b, from + at + b.position()) < 0) throw new EOFException();
        return b.array();
      }

      public void close() throws IOException {
        in.close();
        fd.close();
      }
    });
  }

  /** Whether it is one word, of a book in Portuguese. */
  static boolean of(Study s, String word) {
    String w = Lexicon.trim(word);
    return !w.isEmpty() && w.length() < 60 && w.indexOf(' ') < 0 && w.indexOf('\n') < 0 && Character.isLetter(w.charAt(0)) && (s.v.language.startsWith("pt") || s.v.language.startsWith("por"));
  }

  /** before: the word right before it. */
  static void open(Study s, String word, String before, String sentence) {
    new Gloss(s, word, before, sentence);
  }

  private final Study s;
  private final Kit k;
  private final Kit.Sheet x;
  private final LinearLayout in;
  private final String word, before, sentence;
  /** The ones that he went through, from one word to another. */
  private final ArrayList<String> way = new ArrayList<>();
  private boolean gone;

  private Gloss(Study s, String word, String before, String sentence) {
    this.s = s;
    this.word = Lexicon.trim(word);
    this.before = before;
    this.sentence = sentence;
    k = s.k;
    x = k.sheet(this.word).wide(560);
    in = k.col();
    k.put(x.body, in);
    x.onClose = () -> gone = true;
    x.show();
    go(this.word);
  }

  private void go(final String w) {
    way.add(w);
    new Thread("dicionario") {
      public void run() {
        List<Lexicon.Entry> l = null;
        try {
          long t = System.nanoTime();
          l = words(s).find(w, w.equals(word) ? before : "");
          android.util.Log.i("duo", "dicionario: " + (System.nanoTime() - t) / 1000000 + " ms");
        } catch (Exception e) {
          android.util.Log.w("duo", "dicionario", e);
        }
        final List<Lexicon.Entry> found = l;
        s.main.post(() -> {
          if (gone || s.isFinishing()) return;
          tell(w, found);
          x.fit();
          x.to(-1);
        });
      }
    }.start();
  }

  private void tell(String w, List<Lexicon.Entry> l) {
    in.removeAllViews();
    x.call(w);
    LinearLayout r = k.row();
    if (way.size() > 1) {
      final String was = way.get(way.size() - 2);
      k.add(r, k.chip("\u2039  " + was, false, () -> {
        way.remove(way.size() - 1);
        go(way.remove(way.size() - 1));
      }), -2, 38);
      k.gap(r, 8);
    }
    if (w.equals(word)) {
      TextView v = k.chip(T.s("What it means in this sentence"), true, this::ask);
      v.setCompoundDrawables(k.glyph("assistant", 16, Ink.LIME), null, null, null);
      v.setCompoundDrawablePadding(k.dp(8));
      k.add(r, v, -2, 38);
    }
    if (l == null || l.isEmpty()) {
      k.put(in, k.text(l == null ? T.s("The dictionary did not open.") : T.s("This word is not in the dictionary that comes with the app."), 15, Ink.MUTED));
      k.gap(in, 14);
      if (r.getChildCount() > 0) k.put(in, r);
      return;
    }
    if (r.getChildCount() > 0) {
      k.put(in, r);
      k.gap(in, 6);
    }
    boolean first = true;
    for (Lexicon.Entry e : l) {
      if (!first) {
        k.gap(in, 12);
        k.rule(in);
      }
      first = false;
      k.gap(in, 10);
      // The first one, when it is the word that is written above, does not say it again.
      TextView t = k.text(entry(e, e != l.get(0) || !e.word.equalsIgnoreCase(w)), SIZE, Ink.TEXT);
      t.setTypeface(Pen.face(s, 0, 0));
      t.setLineSpacing(0, 1.16f);
      t.setMovementMethod(LinkMovementMethod.getInstance());
      t.setHighlightColor(0x33c5ef62);
      k.put(in, t);
    }
    k.gap(in, 16);
    k.put(in, k.text(T.s("Dicion\u00e1rio Aberto, by C\u00e2ndido de Figueiredo, from 1913, in the spelling of today."), 12, Ink.DIM));
  }

  private void ask() {
    x.close();
    Ask.sense(s, word, sentence);
  }

  /** The word, and all that it means. */
  private CharSequence entry(Lexicon.Entry e, boolean named) {
    SpannableStringBuilder b = new SpannableStringBuilder();
    if (named) {
      b.append(e.word);
      b.setSpan(new Letter(Pen.face(s, 0, 1), 1.3f), 0, b.length(), 0);
    }
    TextPaint small = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    small.setTypeface(Pen.face(s, 0, 0));
    small.setTextSize(k.dp(SIZE) * .84f);
    int n = 0, many = 0;
    for (Lexicon.Sense o : e.senses) many += o.says.length;
    for (Lexicon.Sense o : e.senses) {
      if (!o.kind.isEmpty() || !o.use.isEmpty()) {
        if (b.length() > 0) gap(b, n == 0 ? .16f : .38f);
        int at = b.length();
        b.append(o.kind);
        paint(b, at, Ink.LIME, .84f);
        if (!o.use.isEmpty()) {
          if (!o.kind.isEmpty()) b.append("   ");
          at = b.length();
          b.append(o.use);
          paint(b, at, Ink.MUTED, .84f);
          b.setSpan(new Letter(Pen.face(s, 0, 2), .86f), at, b.length(), 0);
        }
      }
      for (String d : o.says) {
        if (b.length() > 0) gap(b, .18f);
        int at = b.length();
        String mark = many > 1 ? ++n + "." : "";
        if (many > 1) {
          b.append(mark).append("\u2002");
          paint(b, at, Ink.DIM, .84f);
        }
        say(b, d);
        if (many > 1) b.setSpan(new LeadingMarginSpan.Standard(0, Math.round(small.measureText(mark + "\u2002"))), at, b.length(), 0);
      }
    }
    if (!e.from.isEmpty()) {
      gap(b, .4f);
      int at = b.length();
      say(b, T.s("Origin:") + " " + e.from);
      paint(b, at, Ink.MUTED, .84f);
    }
    return b;
  }

  /** A new line, with some more room above it: how much of a line. */
  private static void gap(SpannableStringBuilder b, float room) {
    b.append("\n");
    int at = b.length();
    b.append("\u200b\n");
    b.setSpan(new RelativeSizeSpan(room), at, b.length(), 0);
  }

  private static void paint(SpannableStringBuilder b, int at, int color, float size) {
    if (at == b.length()) return;
    b.setSpan(new ForegroundColorSpan(color), at, b.length(), 0);
    b.setSpan(new RelativeSizeSpan(size), at, b.length(), 0);
  }

  /** What leads to another word: "O mesmo que _x_", "Ver _x_". */
  private static final Pattern LEADS = Pattern.compile("(?:^|[ (])(?:O mesmo que|o mesmo que|Ver|ver|O mesmo ou melhor que|Forma antiga de|Diminutivo de|Compare com|Ato de|Ato ou efeito de|De) $");

  /** _so_ is slanted. */
  private void say(SpannableStringBuilder b, String d) {
    String[] p = d.split("_", -1);
    for (int i = 0; i < p.length; i++) {
      int at = b.length();
      b.append(p[i]);
      if (i % 2 == 0 || at == b.length()) continue;
      b.setSpan(new Letter(Pen.face(s, 0, 2), 1), at, b.length(), 0);
      final String to = p[i];
      if (to.indexOf(' ') >= 0 || !Character.isLetter(to.charAt(0)) || !LEADS.matcher(p[i - 1]).find() && !(i > 2 && p[i - 1].equals(", "))) continue;
      b.setSpan(new ClickableSpan() {
        public void onClick(View v) {
          go(to);
        }

        public void updateDrawState(TextPaint q) {
          q.setColor(Ink.LIME);
        }
      }, at, b.length(), 0);
    }
  }

  /** Another face for some letters of a line. */
  private static final class Letter extends MetricAffectingSpan {
    private final Typeface face;
    private final float size;

    Letter(Typeface face, float size) {
      this.face = face;
      this.size = size;
    }

    public void updateDrawState(TextPaint p) {
      updateMeasureState(p);
    }

    public void updateMeasureState(TextPaint p) {
      p.setTypeface(face);
      p.setTextSize(p.getTextSize() * size);
    }
  }
}
