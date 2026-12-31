package os.cloudpanels.books;

import android.content.Intent;
import android.text.SpannableStringBuilder;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Oracle;

/**
 * What the assistant says of some words of a book, with his own key and only when he asks: what they mean right there, how they are in his
 * language, and who somebody is, by what he already read. Each thing is asked once, and stays on the tablet.
 */
final class Ask {
  private Ask() {}

  /** What was answered in each book. The oldest ones leave when they are too many. */
  private static final int MOST = 500;
  private static JSONObject had;
  private static String of = "";

  private static File file(Study s) {
    return new File(s.books.notes(s.b).getParentFile(), s.b.id + ".perguntas");
  }

  private static synchronized JSONObject kept(Study s, String key) {
    if (had == null || !of.equals(s.b.id)) {
      of = s.b.id;
      byte[] b = Books.read(file(s));
      try {
        had = b == null ? new JSONObject() : new JSONObject(new String(b, "UTF-8"));
      } catch (Exception e) {
        had = new JSONObject();
      }
    }
    return had.optJSONObject(key);
  }

  private static synchronized void keep(Study s, String key, JSONObject answer) {
    if (had == null || !of.equals(s.b.id)) kept(s, key);
    try {
      had.put(key, answer.put("q", System.currentTimeMillis()));
      if (had.length() > MOST) {
        String old = null;
        long least = Long.MAX_VALUE;
        for (Iterator<String> i = had.keys(); i.hasNext(); ) {
          String k = i.next();
          long t = had.getJSONObject(k).optLong("q");
          if (t < least) {
            least = t;
            old = k;
          }
        }
        had.remove(old);
      }
      final byte[] b = had.toString().getBytes("UTF-8");
      final File f = file(s);
      s.books.disk.execute(() -> Books.write(f, b));
    } catch (Exception e) {
      android.util.Log.w("duo", "perguntas", e);
    }
  }

  // ---- Before the first time ---------------------------------------------------------------------------------------------------------------

  /** Whether it may ask now. Otherwise he is told what is missing, or what it is, and go comes when he agrees. */
  private static boolean ready(final Study s, final Runnable go) {
    boolean key = Oracle.on(s);
    if (key && s.kept("perguntasDito", false)) return true;
    final Kit.Sheet x = s.k.sheet(T.s("Ask the assistant"));
    x.say(T.s("It tells what a word means in that sentence, translates what you choose, and says who somebody is by what you already read, without giving away what comes next."));
    x.say(T.s("Only the sentence and the name of the book go to the AI; for Who is this?, the parts that you already read where the name is. It uses the credit of your AI key: less than a cent for a word, a cent or two for a character. What was already asked stays on the tablet."));
    if (key)
      x.go(T.s("Ask"), "assistant", Kit.MAIN, () -> {
        s.keep("perguntasDito", true);
        go.run();
      });
    else
      x.go(T.s("Connect the assistant"), "assistant", Kit.MAIN, () -> {
        s.keep("perguntasDito", true);
        s.startActivity(new Intent().setClassName(s, "os.cloudpanels.reader.Home").putExtra("destino", "ia"));
      });
    x.show();
    return false;
  }

  private interface Work {
    JSONObject get() throws Exception;
  }

  private interface Told {
    void it(JSONObject answer);
  }

  /** The answer that is kept; or a new one, with something that moves while it does not come. */
  private static void get(final Study s, final Kit.Sheet x, final LinearLayout in, final String key, final Work work, final Told told) {
    final Kit k = s.k;
    in.removeAllViews();
    final boolean[] gone = {false};
    final Runnable close = x.onClose;
    x.onClose = () -> {
      gone[0] = true;
      if (close != null) close.run();
    };
    LinearLayout r = k.pad(k.row(), 0, 10);
    ProgressBar turn = new ProgressBar(s);
    k.add(r, turn, 30, 30);
    k.gap(r, 12);
    k.add(r, k.text(T.s("Asking the assistant…"), 15, Ink.MUTED), 0, -2, 1);
    k.put(in, r);
    new Thread("pergunta") {
      public void run() {
        JSONObject a = kept(s, key);
        Throwable bad = null;
        if (a == null)
          try {
            a = work.get();
            keep(s, key, a);
          } catch (Throwable e) {
            bad = e;
            android.util.Log.w("duo", "pergunta", e);
          }
        final JSONObject answer = a;
        final Throwable why = bad;
        s.main.post(() -> {
          if (gone[0] || s.isFinishing()) return;
          in.removeAllViews();
          if (why == null) told.it(answer);
          else {
            k.put(in, k.text(Oracle.trouble(why), 15, Ink.MUTED));
            k.gap(in, 12);
            k.put(in, k.button(T.s("Try again"), "again", Kit.SECOND, () -> get(s, x, in, key, work, told)));
          }
          x.fit();
        });
      }
    }.start();
  }

  private static String clean(String s, int most) {
    s = s.replaceAll("[*_`#]+", "").replaceAll("[ \\t]+", " ").trim();
    return s.length() > most ? s.substring(0, most).trim() + "\u2026" : s;
  }

  private static JSONObject field(String about) throws JSONException {
    return new JSONObject().put("type", "string").put("description", about);
  }

  private static JSONObject list(String about) throws JSONException {
    return new JSONObject().put("type", "array").put("items", new JSONObject().put("type", "string")).put("description", about);
  }

  private static JSONObject form(String name, String about, JSONObject fields, String... needed) throws JSONException {
    return new JSONObject().put("name", name).put("description", about).put("input_schema", new JSONObject().put("type", "object").put("properties", fields).put("required", new JSONArray(Arrays.asList(needed))));
  }

  private static String book(Study s) {
    return "Book: \"" + s.b.title + "\"" + (s.b.author.isEmpty() ? "" : ", by " + s.b.author) + (s.v.language.isEmpty() ? "" : ". It is written in: " + s.v.language);
  }

  // ---- What some words mean ------------------------------------------------------------------------------------------------------------------

  static void sense(final Study s, final String words, final String sentence) {
    if (!ready(s, () -> sense(s, words, sentence))) return;
    final Kit k = s.k;
    final Kit.Sheet x = k.sheet(words.length() > 80 ? words.substring(0, 80) + "\u2026" : words);
    final LinearLayout in = k.col();
    k.put(x.body, in);
    final String to = T.code();
    get(s, x, in, "s/" + to + "/" + new String(Find.what(words)) + "/" + Integer.toHexString(sentence.hashCode()), () -> {
      String mine = T.called(to);
      JSONObject f = new JSONObject()
          .put("base", field("The word as a dictionary has it, in the language of the book: the verb in the infinitive, the noun in the singular. For more than one word, the expression."))
          .put("kind", field("What kind of word it is, in " + mine + ", in small letters: noun, verb, adjective, expression…"))
          .put("here", field("What it means in this sentence, in " + mine + ", in at most 30 simple words. Not a definition that uses the same word."))
          .put("also", list("At most 3 other common meanings, in " + mine + ", a few words each. Empty when there are none that matter."))
          .put("same", list("At most 5 words that could be in its place in this sentence, in the language of the book."))
          .put("translation", field("When the book is not in " + mine + ": how to say these words here in " + mine + ", in a few words. When it is, empty."));
      return Oracle.form(s, "You are the dictionary inside of an e-reader. The reader held a finger on some words of a book, and wants to know what they mean right there. The reader is not a specialist: be short and plain, with no markdown. Old spellings and regional words are explained as what they are. Never tell what happens in the book.",
          book(s) + "\nSentence: \"" + clean(sentence, 900) + "\"\nWords: \"" + clean(words, 200) + "\"", form("meaning", "What the words mean, filled in.", f, "base", "kind", "here", "also", "same", "translation"), 0, "low");
    }, a -> {
      String base = clean(a.optString("base"), 80), kind = clean(a.optString("kind"), 60), over = clean(a.optString("translation"), 160);
      SpannableStringBuilder h = new SpannableStringBuilder(base);
      if (!kind.isEmpty()) {
        int at = h.length();
        h.append(h.length() > 0 ? "   \u00b7   " : "").append(kind);
        h.setSpan(new ForegroundColorSpan(Ink.MUTED), at, h.length(), 0);
      }
      if (h.length() > 0) k.put(in, k.strong(h, 15.5f, Ink.LIME));
      if (!over.isEmpty()) {
        k.gap(in, 8);
        k.put(in, k.strong(over, 19, Ink.TEXT));
      }
      k.gap(in, 8);
      TextView t = k.text(clean(a.optString("here"), 500), 17, Ink.TEXT);
      t.setLineSpacing(0, 1.2f);
      k.put(in, t);
      String also = join(a.optJSONArray("also"), "\n\u2022 ", 3), same = join(a.optJSONArray("same"), ", ", 5);
      if (!also.isEmpty()) {
        k.gap(in, 12);
        k.put(in, k.text(T.s("It can also mean:") + "\n\u2022 " + also, 14.5f, Ink.MUTED));
      }
      if (!same.isEmpty()) {
        k.gap(in, 10);
        k.put(in, k.text(T.s("In its place: {0}", same), 14.5f, Ink.MUTED));
      }
    });
    x.show();
  }

  private static String join(JSONArray a, String between, int most) {
    StringBuilder b = new StringBuilder();
    for (int i = 0, n = 0; a != null && i < a.length() && n < most; i++) {
      String w = clean(a.optString(i), 160);
      if (w.isEmpty()) continue;
      b.append(n++ == 0 ? "" : between).append(w);
    }
    return b.toString();
  }

  // ---- The same, in his language ------------------------------------------------------------------------------------------------------------------

  static void translate(final Study s, final String words, final String sentence) {
    if (!ready(s, () -> translate(s, words, sentence))) return;
    final Kit k = s.k;
    final Kit.Sheet x = k.sheet(T.s("Translation"));
    final LinearLayout in = k.col();
    // A book in the language of the app is translated into another one: the one that he chose the last time.
    String code = s.pref().getString("traduzPara", "");
    if (code.isEmpty()) code = !s.v.language.startsWith(T.code()) ? T.code() : T.code().equals("en") ? "es" : "en";
    into(s, x, in, words, sentence, code);
    x.show();
  }

  private static void into(final Study s, final Kit.Sheet x, final LinearLayout in, final String words, final String sentence, final String code) {
    final Kit k = s.k;
    x.body.removeAllViews();
    final List<String> codes = Arrays.asList(T.CODES);
    LinearLayout r = k.row();
    k.add(r, k.text(T.s("Into"), 14, Ink.MUTED), -2, -2);
    k.gap(r, 10);
    k.add(r, k.select(T.NAMES[Math.max(0, codes.indexOf(code))], () -> k.choose(T.s("Translate into"), Arrays.asList(T.NAMES), codes.indexOf(code), n -> {
      s.pref().edit().putString("traduzPara", T.CODES[n]).apply();
      into(s, x, in, words, sentence, T.CODES[n]);
      x.fit();
    })), -2, -2);
    k.put(x.body, r);
    k.gap(x.body, 12);
    if (in.getParent() != null) ((ViewGroup) in.getParent()).removeView(in);
    k.put(x.body, in);
    k.gap(x.body, 14);
    TextView was = k.text(words, 14, Ink.MUTED);
    was.setTypeface(Pen.face(s, s.look.face, 0));
    k.put(x.body, was);
    get(s, x, in, "t/" + code + "/" + words.hashCode() + "/" + words.length(), () -> {
      JSONObject f = new JSONObject().put("text", field("The translation, and nothing else."));
      return Oracle.form(s, "You translate pieces of a book for somebody who is reading it, into " + T.called(code) + ". Faithful, and as somebody of that language would write it: the tone, the time in which it was written and who is speaking stay. The names of people and places stay as readers of that language know them. Translate only the piece; the sentence around it is there to help. No comments, no markdown.",
          book(s) + (sentence.length() > words.length() ? "\nAround it: \"" + clean(sentence, 900) + "\"" : "") + "\nPiece:\n" + (words.length() > 4000 ? words.substring(0, 4000) : words), form("translation", "The piece, translated.", f, "text"), 0, "low");
    }, a -> {
      TextView t = k.text(clean(a.optString("text"), 9000), 18, Ink.TEXT);
      t.setTypeface(Pen.face(s, s.look.face, 0));
      t.setLineSpacing(0, 1.24f);
      k.put(in, t);
    });
  }

  // ---- Who somebody is, by what he already read ---------------------------------------------------------------------------------------------------------

  private static final class Seen {
    int part, from, to;
    CharSequence text;
  }

  /** part, to: until where he read. */
  static void who(final Study s, final String name, final int part, final int to) {
    final Kit k = s.k;
    final Kit.Sheet x = k.sheet(name).wide(620);
    final LinearLayout in = k.col();
    k.put(x.body, in);
    final TextView say = k.text(T.s("Looking for where the name showed…"), 13.5f, Ink.MUTED);
    k.gap(x.body, 14);
    k.put(x.body, say);
    final List<Seen> seen = new ArrayList<>();
    x.rows(() -> seen.size(), (i, old) -> {
      final Seen e = seen.get(i);
      LinearLayout r = k.pad(k.col(), 12, 9, 12, 10);
      r.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
      k.put(r, k.one(k.text(s.spot(e.part, e.from), 12.5f, Ink.MUTED)));
      k.gap(r, 4);
      TextView t = k.most(k.text(e.text, 14.5f, Ink.TEXT), 3);
      t.setTypeface(Pen.face(s, s.look.face, 0));
      k.put(r, t);
      k.act(r, () -> {
        x.close();
        s.show(e.part, e.from, e.to);
      });
      return r;
    });
    final boolean[] gone = {false};
    x.onClose = () -> gone[0] = true;
    x.show();
    final Volume v = s.v;
    new Thread("quem e") {
      public void run() {
        final List<Seen> all = new ArrayList<>();
        final List<String> pieces = new ArrayList<>();
        try {
          char[] w = Find.what(name);
          for (int i = 0; i <= part && i < v.parts() && !gone[0]; i++) {
            Part p = v.part(i);
            int last = -1;
            for (int[] h = Find.next(p, w, 0); h != null; h = Find.next(p, w, h[1])) {
              if (i == part && h[0] >= to) break;
              // Not inside of another word: "Ana" is not in "Mariana".
              if (h[0] > 0 && Character.isLetter(p.text[h[0] - 1]) || h[1] < p.length && Character.isLetter(p.text[h[1]])) continue;
              Seen e = new Seen();
              e.part = i;
              e.from = h[0];
              e.to = h[1];
              int[] at = new int[2];
              android.text.SpannableString t = new android.text.SpannableString(Find.around(p, h[0], h[1], 60, 110, at));
              t.setSpan(new ForegroundColorSpan(Ink.LIME), at[0], at[1], 0);
              e.text = t;
              all.add(e);
              if (h[0] < last) continue; // It is in the piece of before already.
              int a = Math.max(0, h[0] - 260), b = Math.min(i == part ? Math.min(p.length, to) : p.length, h[1] + 420);
              while (a > 0 && p.text[a - 1] > ' ') a--;
              pieces.add(p.words(a, b).replaceAll("\\s+", " ").trim());
              last = b;
            }
          }
        } catch (Exception | OutOfMemoryError e) {
          android.util.Log.w("duo", "quem", e);
        }
        final String given = some(pieces);
        s.main.post(() -> {
          if (gone[0] || s.isFinishing()) return;
          // The first time that it showed, and then the last ones: they are the ones that he may want to see again.
          if (!all.isEmpty()) seen.add(all.get(0));
          for (int i = all.size() - 1; i > 0 && seen.size() < 40; i--) seen.add(all.get(i));
          say.setText(all.isEmpty() ? T.s("The name does not show before this page.") : all.size() == 1 ? T.s("Where it showed until here: once") : T.s("Where it showed until here: {0} times. The first one, and then the last ones.", all.size()));
          x.again();
          x.fit();
          if (!all.isEmpty()) tell(s, x, in, name, given, all.size());
        });
      }
    }.start();
  }

  /** The first ones, the last ones, and some from the middle: not more than what is needed to know who it is. */
  private static String some(List<String> all) {
    int n = all.size(), most = 14;
    Set<Integer> take = new TreeSet<>();
    for (int i = 0; i < Math.min(4, n); i++) take.add(i);
    for (int i = Math.max(0, n - 4); i < n; i++) take.add(i);
    for (int i = 1; i < 7 && take.size() < Math.min(most, n); i++) take.add(i * (n - 1) / 7);
    StringBuilder b = new StringBuilder();
    for (int i : take) if (b.length() < 9000) b.append("\n[").append(i + 1).append(" of ").append(n).append("] ").append(all.get(i));
    return b.toString();
  }

  private static void tell(final Study s, final Kit.Sheet x, final LinearLayout in, final String name, final String pieces, int times) {
    final Kit k = s.k;
    final String to = T.code(), plain = new String(Find.what(name));
    // What was said when he had read less is still true, but by now there may be more to say.
    int known = 0;
    for (int n = times; n > 0 && known == 0; n--) if (kept(s, "q/" + to + "/" + plain + "/" + n) != null) known = n;
    final int at = known > 0 && times < known * 3 / 2 + 4 ? known : times;
    if (known == 0 || at == times && known != times)
      if (!ready(s, () -> who(s, name, s.b.part, Math.max(s.b.at + 1, s.now == null ? 0 : s.now.to)))) {
        x.close();
        return;
      }
    get(s, x, in, "q/" + to + "/" + plain + "/" + at, () -> {
      String mine = T.called(to);
      JSONObject f = new JSONObject()
          .put("who", field("Who or what it is, in " + mine + ", in one to three short sentences: first what matters the most to remember it."))
          .put("ties", list("At most 4 ties to other people of the story that the pieces tell, in " + mine + ", a few words each, as in \"mother of Bento\". Empty when there are none, or when it is not somebody."));
      return Oracle.form(s, "Somebody is in the middle of a book, came across a name, and does not remember who that is. You get pieces of the book, all of them from before the place where the reader is.\n"
          + "- Say who it is only by what these pieces tell. If you know the book, forget it: never tell, nor hint at, anything that the pieces do not show, not even that there is something to come.\n"
          + "- If it is a real person, place or thing of the world that the book only mentions, say in one sentence what it is.\n"
          + "- If the pieces do not tell who it is, say what is known until here, and that the book did not tell more yet.\n"
          + "- Write in " + mine + ", plainly, with no markdown and without mentioning the pieces.",
          book(s) + "\nName: \"" + clean(name, 80) + "\"\nPieces, in the order of the book:" + pieces, form("who", "Who it is, filled in.", f, "who", "ties"), 0, "low");
    }, a -> {
      TextView t = k.text(clean(a.optString("who"), 900), 17, Ink.TEXT);
      t.setLineSpacing(0, 1.22f);
      k.put(in, t);
      String ties = join(a.optJSONArray("ties"), "   \u00b7   ", 4);
      if (!ties.isEmpty()) {
        k.gap(in, 8);
        k.put(in, k.text(ties, 14.5f, Ink.LIME));
      }
      k.gap(in, 6);
      k.put(in, k.text(T.s("Only by what you already read."), 12.5f, Ink.DIM));
    });
    x.fit();
  }
}
