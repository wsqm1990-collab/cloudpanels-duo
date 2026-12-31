package os.cloudpanels.reader;

import android.content.SharedPreferences;
import android.graphics.RectF;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.HttpURLConnection;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/**
 * A finger held on a balloon. What it says shows in his language, in writing, with its own words in small letters below; and Who is this?
 * shows the names in it. A touch on one opens a short card: who or what it is, where it comes from, and what happened before this story
 * that made it matter here. Never what happens in the comic being read, nor after it. The assistant writes it, with his own key, from what
 * Wikipedia says of the name. Each page and each name is asked once, and stays on the tablet.
 */
final class Who {
  private final Reader r;
  private final Home a;
  private final Kit k;
  private final Wiki wiki = new Wiki(Who::get);

  Who(Reader r) {
    this.r = r;
    a = r.a;
    k = a.k;
  }

  /** Whether the names show. */
  static boolean on(SharedPreferences p) {
    return p.getBoolean("quem", false);
  }

  /** Whether what it says shows in his language. In 0.23.0 it came along with the names. */
  static boolean into(SharedPreferences p) {
    return p.getBoolean("baloesTraduz", on(p) && p.getBoolean("traduz", true));
  }

  /** Whether a finger held on a balloon asks for anything. */
  static boolean asks(SharedPreferences p) {
    return on(p) || into(p);
  }

  /** The translation of the balloons, on or off. The first time, the names come along: he only has to say if he does not want them. then: for who shows it. */
  static void into(Home a, boolean yes, Runnable then) {
    SharedPreferences.Editor e = a.p.edit().putBoolean("baloesTraduz", yes);
    if (yes && !a.p.contains("quem")) e.putBoolean("quem", true);
    boolean first = yes && !a.p.getBoolean("baloesTraduzDito", false);
    if (first) e.putBoolean("baloesTraduzDito", true);
    e.apply();
    if (!yes && a.reader != null) a.reader.who.hide();
    told(a, then);
    if (first || yes && !Oracle.on(a)) translator(a, then);
    else a.k.toast(yes ? T.s("Translation on: hold a finger on a balloon.") : T.s("Translation off."));
  }

  private static void told(Home a, Runnable then) {
    if (a.reader != null) a.reader.update();
    if (then != null) then.run();
  }

  /** How the translation is used, and what goes with it. */
  static void translator(Home a, Runnable then) {
    Kit k = a.k;
    Kit.Sheet s = k.sheet(T.s("Translate balloons"));
    Clip film = new Clip(k).show(Clip.HOLD, T.s("A finger held on a balloon, and the translation in writing"));
    k.add(s.body, film, Kit.FILL, k.land() ? 170 : 250);
    k.gap(s.body, 12);
    s.say(T.s("While reading, hold a finger on a balloon. What it says shows in writing, in your language, with the original words below."));
    LinearLayout c = k.col();
    k.put(s.body, c);
    choices(a, c, then);
    s.say(T.s("It uses the credit of your AI key: a cent or two for each page, only the first time. Then it stays on the tablet."));
    if (!Oracle.on(a)) s.go(T.s("Connect the assistant"), "assistant", Kit.MAIN, () -> {
      if (a.reader != null) a.leaveReader();
      a.hall.go(Hall.ASSISTANT);
    });
    else s.go(T.s("OK"), null, Kit.MAIN, () -> {});
    s.show();
  }

  /** What a finger held on a balloon shows. */
  private static void choices(Home a, LinearLayout c, Runnable then) {
    Kit k = a.k;
    k.setting(c, "globe", T.s("Translate balloons"), T.s("In writing, with the original words below."), k.flip(T.s("Translate balloons"), into(a.p), yes -> {
      a.p.edit().putBoolean("baloesTraduz", yes).putBoolean("baloesTraduzDito", true).apply();
      told(a, then);
    }));
    List<String> codes = Arrays.asList(T.CODES);
    TextView[] to = new TextView[1];
    to[0] = k.select(T.NAMES[codes.indexOf(a.p.getString("vozPara", T.code()))], () -> k.choose(T.s("Translate into"), Arrays.asList(T.NAMES), codes.indexOf(a.p.getString("vozPara", T.code())), n -> {
      a.p.edit().putString("vozPara", T.CODES[n]).apply();
      to[0].setText(T.NAMES[n]);
    }));
    k.setting(c, "book", T.s("Translate into"), null, to[0]);
    k.setting(c, "search", T.s("Who is this?"), T.s("The names in the balloon show too. Tap one to know who it is, without giving away what happens in the comic."), k.flip(T.s("Who is this?"), on(a.p), yes -> {
      // The translation stays as it was: until now it could be only following the names.
      a.p.edit().putBoolean("baloesTraduz", into(a.p)).putBoolean("quem", yes).apply();
      told(a, then);
    }));
  }

  /** How the names are used, when they are turned on. */
  static void welcome(Home a) {
    Kit.Sheet s = a.k.sheet(T.s("Who is this?"));
    s.say(T.s("1. While reading, hold a finger on a balloon. It comes closer, and the names in it show above or below it.\n\n2. Tap a name: a card tells who or what it is, where it comes from, and what happened before this story.\n\n3. It never tells what happens in the comic you are reading. The stories that come after it only show if you ask."));
    s.say(T.s("It uses the credit of your AI key: a few cents for each new name. What was already asked stays on the tablet, and costs nothing again."));
    if (!Oracle.on(a)) s.go(T.s("Connect the assistant"), "assistant", Kit.MAIN, () -> {
      if (a.reader != null) a.leaveReader();
      a.hall.go(Hall.ASSISTANT);
    });
    s.show();
  }

  private static JSONObject get(String address) throws Exception {
    HttpURLConnection c = Net.wiki(address);
    try {
      int status = c.getResponseCode();
      if (status != 200) throw new IOException("http" + status);
      return new JSONObject(new String(ArchiveIndex.read(c.getInputStream(), 4 * ArchiveIndex.MB), "UTF-8"));
    } finally {
      c.disconnect();
    }
  }

  // ---- The names, over the page ---------------------------------------------------------------------------

  /** How much of the screen the names may take, above or below. */
  static final int ROOM = 176;
  private LinearLayout strip;
  private boolean high;
  private int ticket;
  /** The pages whose names are being asked for, and who waits for each. */
  private final Map<Integer, List<Runnable>> naming = new HashMap<>();

  boolean shown() {
    return strip != null;
  }

  /** Whether they are above what he touched. */
  boolean above() {
    return high;
  }

  void hide() {
    ticket++;
    if (strip != null) r.frame.removeView(strip);
    strip = null;
  }

  /** px, py: where the finger is, in parts of what is on the screen. up: the names go above. */
  void hold(float px, float py, boolean up) {
    final Pages.Leaf leaf = r.paper.leaf;
    if (leaf == null) return;
    hide();
    if (r.controls) r.bars(false);
    high = up;
    int page = leaf.first;
    if (leaf.span > 1 && !leaf.where(page).contains(px, .5f)) page++;
    final int n = page, mine = ticket;
    final RectF at = leaf.where(n);
    final float x = (px - at.left) / at.width();
    build();
    if (!Oracle.on(a)) {
      say(T.s("This uses the AI key of the assistant. Save yours first."), Ink.TEXT);
      k.gap(strip, 9);
      k.add(strip, k.button(T.s("Connect the assistant"), "assistant", Kit.SECOND, () -> {
        a.leaveReader();
        a.hall.go(Hall.ASSISTANT);
      }), -2, 44);
      return;
    }
    say(into(a.p) ? T.s("Translating…") : T.s("Reading the page…"), Ink.MUTED);
    // Meanwhile the balloons are looked for here: they tell exactly which one the finger is on.
    final List<Match.Spot> found = Collections.synchronizedList(new ArrayList<Match.Spot>());
    final float tall = leaf.pic.getHeight() / (leaf.pic.getWidth() * at.width());
    final Thread eyes = new Thread("quem-baloes") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        try {
          List<Speech> all = leaf.words;
          if (all == null) all = Speech.find(leaf.pic);
          if (!r.pages.holds(leaf)) return;
          for (Speech s : all)
            if (at.contains(s.text.centerX(), .5f))
              found.add(new Match.Spot((s.at.left - at.left) / at.width(), s.at.top, s.at.width() / at.width(), s.at.height(), (s.text.centerX() - at.left) / at.width(), s.text.centerY(), s.letter));
        } catch (Throwable without) {
          // The nearest line, then.
        }
      }
    };
    eyes.start();
    r.script.get(n, leaf, r.voice != null && r.voice.scenes(), (o, bad) -> {
      if (mine != ticket || strip == null) return;
      if (o == null) {
        strip.removeAllViews();
        say(Oracle.trouble(bad), Ink.TEXT);
        return;
      }
      new Thread("quem") {
        public void run() {
          try {
            eyes.join(5000);
          } catch (InterruptedException e) {
            return;
          }
          final JSONArray lines = Script.lines(o);
          List<double[]> where = new ArrayList<>();
          for (int i = 0; i < lines.length(); i++) {
            JSONObject l = lines.optJSONObject(i);
            where.add(Folk.spoken(l) ? new double[] {l.optDouble("x", .5), l.optDouble("y", .5)} : null);
          }
          final List<Integer> touched;
          synchronized (found) {
            touched = Match.at(where, new ArrayList<>(found), x, py, tall);
          }
          a.main(() -> {
            if (mine == ticket && strip != null) balloon(n, o, lines, touched);
          });
        }
      }.start();
    });
  }

  private void build() {
    strip = k.pad(k.col(), 16, 12, 16, 13);
    strip.setBackground(Ink.box(k.density, 0xf7172230, 16, 0xff35445a));
    strip.setClickable(true);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(r.frame.getWidth() - k.dp(24), k.dp(620)), -2, (high ? Gravity.TOP : Gravity.BOTTOM) | Gravity.CENTER_HORIZONTAL);
    lp.setMargins(0, k.dp(12), 0, k.dp(12) + (r.voice != null && !high ? ((FrameLayout.LayoutParams) r.paper.getLayoutParams()).bottomMargin : 0));
    r.frame.addView(strip, lp);
  }

  private TextView say(String s, int color) {
    return k.put(strip, k.most(k.text(s, 14.5f, color), 5));
  }

  /** What is in the balloon: the same in his language, with its own words below, and its names. */
  private void balloon(int n, JSONObject o, JSONArray lines, List<Integer> touched) {
    strip.removeAllViews();
    if (touched.isEmpty()) {
      say(into(a.p) ? T.s("No balloon here. Hold the finger on top of one.") : T.s("I found no words there."), Ink.MUTED);
      return;
    }
    if (into(a.p)) {
      StringBuilder into = new StringBuilder(), said = new StringBuilder();
      for (int i : touched) {
        JSONObject l = lines.optJSONObject(i);
        String was = l.optString("text"), is = l.optString("translation");
        into.append(into.length() == 0 ? "" : "\n").append(is.isEmpty() ? was : is);
        said.append(said.length() == 0 ? "" : "\n").append(was);
      }
      k.put(strip, k.most(k.strong(into.toString(), 17, Ink.TEXT), 9));
      if (!into.toString().equals(said.toString())) {
        k.gap(strip, 7);
        k.put(strip, k.most(k.text(said, 13, Ink.MUTED), 5));
      }
      if (!on(a.p)) return;
      k.gap(strip, 11);
    }
    final TextView state = say(T.s("Looking for names…"), Ink.MUTED);
    final int mine = ticket;
    names(n, o, lines, bad -> {
      if (mine != ticket || strip == null) return;
      if (bad != null) {
        state.setText(T.s("Could not look for the names now. {0}", Oracle.trouble(bad)));
        return;
      }
      List<JSONObject> all;
      try {
        all = Folk.in(o.optJSONObject("nomes"), lines, touched);
      } catch (JSONException never) {
        all = Collections.emptyList();
      }
      if (all.isEmpty()) {
        // Below the translation there is nothing to say of it.
        if (into(a.p)) strip.removeViews(strip.getChildCount() - 2, 2);
        else state.setText(T.s("No names in this balloon."));
        return;
      }
      strip.removeView(state);
      k.put(strip, k.eyebrow(T.s("Who is this?")));
      k.gap(strip, 8);
      HorizontalScrollView along = new HorizontalScrollView(a);
      along.setHorizontalScrollBarEnabled(false);
      LinearLayout row = k.row();
      final List<JSONObject> names = all;
      for (int i = 0; i < names.size(); i++) {
        final int which = i;
        if (i > 0) k.gap(row, 8);
        k.add(row, k.chip(label(names.get(i)), true, () -> open(n, o, lines, touched, names, which)), -2, 42);
      }
      along.addView(row);
      k.put(strip, along);
    });
  }

  private static String label(JSONObject name) {
    return name.optString("name") + (name.optBoolean("speaking") ? T.s(" · speaking") : "");
  }

  private interface Done {
    void done(Throwable bad);
  }

  /** The names on a page: asked for once, with its words only, and kept with them. */
  private void names(int n, JSONObject o, JSONArray lines, Done then) {
    JSONObject had = o.optJSONObject("nomes");
    if (had != null && had.optInt("v") == Folk.VERSION && had.optJSONArray("lines") != null && had.optJSONArray("lines").length() == lines.length()) {
      then.done(null);
      return;
    }
    final Throwable[] bad = {null};
    final JSONObject[] got = {null};
    Runnable tell = () -> {
      // Whoever asked for the same page with another copy of it gets the names too.
      if (got[0] != null)
        try {
          o.put("nomes", got[0]);
        } catch (JSONException never) {
          return;
        }
      then.done(bad[0]);
    };
    List<Runnable> all = naming.get(n);
    if (all != null) {
      all.add(tell);
      return;
    }
    final List<Runnable> wait = new ArrayList<>();
    wait.add(tell);
    naming.put(n, wait);
    final String about = comic(), code = r.script.to();
    new Thread("quem") {
      public void run() {
        try {
          boolean any = false;
          for (int i = 0; i < lines.length(); i++) any |= Folk.spoken(lines.optJSONObject(i));
          String reply = "{\"names\":[],\"speakers\":[]}";
          if (any)
            reply = Oracle.text(Oracle.ask(a, new JSONObject().put("max_tokens", 3000).put("system", Folk.namesPrompt()).put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", Folk.namesRequest(lines, about))))));
          got[0] = Folk.names(reply, lines);
          JSONObject kept = r.script.kept(n, code, false);
          if (kept != null && Script.lines(kept).length() == lines.length()) r.script.write(n, code, kept.put("nomes", got[0]));
        } catch (Throwable e) {
          bad[0] = e;
        }
        a.main(() -> {
          naming.remove(n);
          for (Runnable x : wait) x.run();
        });
      }
    }.start();
  }

  // ---- Where he is ------------------------------------------------------------------------------------------------

  /** "Uncanny X-Men 221 (1987) — series Uncanny X-Men, no. 221, 1987, Marvel (file: …)" */
  private String comic() {
    Facts.Fact f = a.facts.get(r.book);
    String title = Folk.clean(f.title.isEmpty() ? r.book.title : f.title, 160);
    List<String> more = new ArrayList<>();
    if (!f.series.isEmpty() && !f.series.equals(title)) more.add("series " + Folk.clean(f.series, 100));
    if (!f.volume.isEmpty()) more.add("volume " + f.volume);
    if (!f.issue.isEmpty()) more.add("no. " + f.issue);
    if (!f.year.isEmpty()) more.add(f.year);
    if (!f.publisher.isEmpty()) more.add(f.publisher);
    return title + (more.isEmpty() ? "" : " — " + android.text.TextUtils.join(", ", more)) + (r.book.title.equals(title) ? "" : " (file: " + Folk.clean(r.book.title, 200) + ")");
  }

  /** Not on the main thread: it reads what was kept. */
  private Folk.Place place(int n, JSONObject o, JSONArray lines, List<Integer> touched, int pages) throws Exception {
    Folk.Place p = new Folk.Place();
    Facts.Fact f = a.facts.get(r.book);
    p.comic = comic();
    p.folder = r.book.where == null ? "" : r.book.where;
    p.series = f.series.isEmpty() ? f.title : f.series;
    p.year = f.year.isEmpty() ? r.book.title : f.year;
    p.page = n + 1;
    p.pages = pages;
    Tome.Piece in = Tomes.at(a, r.book, n + 1);
    if (in != null) {
      p.part = in.label;
      p.partFrom = in.from;
      p.partTo = in.to;
    }
    a.through(r.book, p);
    for (int i = Math.max(0, n - 2); i < n; i++) {
      JSONObject before = r.script.kept(i, r.script.to(), false);
      if (before != null && Script.lines(before).length() > 0) p.earlier.put(i + 1, Script.lines(before));
    }
    p.lines = lines;
    p.touched = touched;
    p.people = Folk.on(o.optJSONObject("nomes"), lines, touched);
    return p;
  }

  // ---- The card -----------------------------------------------------------------------------------------------------

  /** What is being found out about a name. It goes on with the card closed: it is paid for, and it stays. Only on the main thread. */
  private static final class Job {
    final JSONObject name;
    final File file;
    /** The part that says who it is; the one that says how it got here; and both, as they are kept. */
    JSONObject start, past, card, more;
    String source = "";
    Throwable bad, worse;
    boolean busy, asking;
    Folk.Place place;
    Runnable changed;

    Job(JSONObject name, File file) {
      this.name = name;
      this.file = file;
    }

    void tell() {
      if (changed != null) changed.run();
    }
  }

  private final Map<String, Job> jobs = new HashMap<>();

  /** A big volume is many stories: there the card is of the place in it too. */
  private Job job(int n, JSONObject name) {
    int total = r.known() ? r.total : 0;
    Tome.Piece in = Tomes.known(r.book, n + 1);
    String at = in != null ? "p" + in.from : total >= 80 ? "~" + n / 24 : "";
    String key = Book.hash("quem1|" + r.book.id + "|" + at + "|" + Wiki.fold(name.optString("who", name.optString("name"))) + "|" + T.code());
    Job j = jobs.get(key);
    if (j == null || j.bad != null) {
      File d = new File(a.getFilesDir(), "quem");
      d.mkdirs();
      jobs.put(key, j = new Job(name, new File(d, key)));
    }
    return j;
  }

  private void open(int n, JSONObject o, JSONArray lines, List<Integer> touched, List<JSONObject> names, int which) {
    hide();
    r.paper.shut();
    final Kit.Sheet s = k.sheet(names.get(which).optString("name")).wide(620);
    final String speaker = touched.isEmpty() ? "" : lines.optJSONObject(touched.get(0)).optString("speaker");
    final Job[] now = {null};
    final boolean[] later = {false};
    final Runnable[] draw = {null};
    final int[] at = {which};
    Kit.Pick pick = i -> {
      if (now[0] != null) now[0].changed = null;
      at[0] = i;
      later[0] = false;
      Job j = now[0] = job(n, names.get(i));
      j.changed = draw[0];
      if (j.card == null && !j.busy) find(j, n, o, lines, touched);
      draw[0].run();
    };
    draw[0] = () -> {
      if (!s.on() && now[0] == null) return;
      card(s, now[0], names, at[0], speaker, pick, later, draw[0]);
      if (s.on()) s.fit();
    };
    s.onClose = () -> {
      if (now[0] != null) now[0].changed = null;
    };
    pick.at(which);
    s.show();
  }

  private void card(Kit.Sheet s, Job j, List<JSONObject> names, int at, String speaker, Kit.Pick pick, boolean[] later, Runnable draw) {
    LinearLayout c = s.body;
    c.removeAllViews();
    if (names.size() > 1) {
      HorizontalScrollView along = new HorizontalScrollView(a);
      along.setHorizontalScrollBarEnabled(false);
      LinearLayout row = k.row();
      for (int i = 0; i < names.size(); i++) {
        final int which = i;
        if (i > 0) k.gap(row, 8);
        k.add(row, k.chip(label(names.get(i)), i == at, () -> pick.at(which)), -2, 42);
      }
      along.addView(row);
      k.put(c, along);
      k.gap(c, 14);
    }
    JSONObject start = j.card != null ? j.card : j.start, past = j.card != null ? j.card : j.past;
    s.call(start != null ? start.optString("name") : j.name.optString("name"));
    if (start == null) {
      if (j.bad != null) failed(c, j.bad, () -> pick.at(at));
      else k.put(c, k.text(T.s("Looking up {0}…", j.name.optString("name")), 15, Ink.LIME));
      k.gap(c, 8);
      return;
    }
    if (!start.optString("role").isEmpty()) {
      k.put(c, k.strong(start.optString("role"), 14, Ink.LIME));
      k.gap(c, 9);
    }
    words(c, start.optString("who"));
    part(c, T.s("Origin"), start.optString("origin"));
    if (past == null) {
      title(c, T.s("The story so far"));
      if (j.bad != null) failed(c, j.bad, () -> pick.at(at));
      else k.put(c, k.text(T.s("Looking at the earlier stories…"), 14.5f, Ink.LIME));
      k.gap(c, 8);
      return;
    }
    part(c, T.s("The story so far"), past.optString("sofar"));
    List<JSONObject> ties = Folk.relations(past, speaker);
    if (!ties.isEmpty()) {
      title(c, T.s("Relation"));
      for (JSONObject t : ties) {
        android.text.SpannableStringBuilder b = new android.text.SpannableStringBuilder(t.optString("with") + ": " + t.optString("text"));
        b.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, t.optString("with").length() + 1, 0);
        words(c, b);
        k.gap(c, 5);
      }
    }
    if (j.card != null && !j.card.optString("source").isEmpty() && (j.more == null || j.more.optJSONArray("sources") == null || j.more.optJSONArray("sources").length() == 0)) {
      k.gap(c, 12);
      k.put(c, k.text(T.s("Source: {0}", "Wikipedia"), 12.5f, Ink.DIM));
    }
    if (j.card == null) return;
    if (j.more != null) more(c, j, later, draw);
    else if (j.asking) {
      k.gap(c, 16);
      k.put(c, k.text(T.s("Looking for the other stories…"), 14.5f, Ink.LIME));
    } else {
      if (j.worse != null) {
        k.gap(c, 14);
        k.put(c, k.text(Oracle.trouble(j.worse), 14, Ink.WARM));
      }
      k.gap(c, 7);
      s.stay(T.s("Other stories with it"), "library", Kit.SECOND, () -> others(j));
    }
    s.stay(T.s("Ask the assistant more"), "assistant", Kit.SECOND, () -> {
      s.close();
      ask(j);
    });
  }

  private void failed(LinearLayout c, Throwable bad, Runnable again) {
    k.put(c, k.text(T.s("Could not find this out now. {0}", Oracle.trouble(bad)), 14.5f, Ink.WARM));
    k.gap(c, 11);
    k.add(c, k.button(T.s("Try again"), Kit.SECOND, again), -2, 46);
  }

  private void title(LinearLayout c, String s) {
    k.gap(c, 16);
    k.put(c, k.eyebrow(s));
    k.gap(c, 6);
  }

  private void words(LinearLayout c, CharSequence s) {
    TextView t = k.text(s, 15.5f, Ink.TEXT);
    t.setLineSpacing(0, 1.3f);
    k.put(c, t);
  }

  private void part(LinearLayout c, String name, String s) {
    if (s.isEmpty()) return;
    title(c, name);
    words(c, s);
  }

  // ---- Finding out ------------------------------------------------------------------------------------------------------

  private void find(Job j, int n, JSONObject o, JSONArray lines, List<Integer> touched) {
    j.busy = true;
    j.bad = null;
    final int pages = r.known() ? r.total : 0;
    final String code = T.code();
    new Thread("quem") {
      public void run() {
        Throwable bad = null;
        try {
          final Folk.Place p = place(n, o, lines, touched, pages);
          byte[] b = Stash.read(j.file);
          final JSONObject kept = b == null ? null : new JSONObject(new String(b, "UTF-8"));
          a.main(() -> j.place = p);
          if (kept != null && kept.optInt("v") == Folk.VERSION && kept.optJSONObject("card") != null) {
            a.main(() -> {
              j.card = kept.optJSONObject("card");
              j.more = kept.optJSONObject("more");
            });
          } else write(j, p, code);
        } catch (Throwable e) {
          bad = e;
        }
        final Throwable why = bad;
        a.main(() -> {
          j.busy = false;
          j.bad = why;
          j.tell();
        });
      }
    }.start();
  }

  private Wiki.About about(JSONObject name, Folk.Place p) {
    String self = Wiki.fold(name.optString("who"));
    List<Wiki.Name> people = new ArrayList<>();
    List<String> about = new ArrayList<>();
    for (JSONObject x : p.people) {
      if (Wiki.fold(x.optString("who")).equals(self)) continue;
      about.add(x.optString("who"));
      if (!x.optString("wiki").isEmpty()) people.add(new Wiki.Name(x.optString("who"), x.optString("wiki")));
    }
    if (!p.through.isEmpty()) about.add(p.through);
    // Inside a big volume, the series and the year are the ones of the issue he is in.
    String in = Folk.clean(p.part.replaceAll("#.*$", ""), 80), series = in.isEmpty() ? p.series : in;
    int year = Stories.year(in.isEmpty() ? p.year : p.part);
    return wiki.about(new Wiki.Name(name.optString("who", name.optString("name")), name.optString("wiki")), people, about, series, year, 9000);
  }

  private void write(Job j, Folk.Place p, String code) throws Exception {
    final Wiki.About w = about(j.name, p);
    final JSONObject card = new JSONObject();
    if (w == null || w.start.isEmpty()) {
      JSONObject in = Oracle.form(a, Folk.cardPrompt(code), Folk.cardRequest(j.name, p, w, code), Folk.cardForm(), 1, "medium"), start = Folk.started(in), past = Folk.passed(in, Folk.all(w));
      if (start == null) throw new IOException("format");
      Folk.into(card, start);
      Folk.into(card, past == null ? new JSONObject().put("sofar", "") : past);
    } else {
      final boolean secret = j.name.optBoolean("secret");
      // Both parts at the same time: who it is shows as soon as it is here.
      final Object[] other = {null};
      Thread second = new Thread("quem-antes") {
        public void run() {
          try {
            JSONObject x = Folk.passed(Oracle.form(a, Folk.pastPrompt(code), Folk.pastRequest(j.name, p, w, code), Folk.pastForm(), 1, "medium"), Folk.all(w));
            other[0] = x == null ? new IOException("format") : x;
          } catch (Throwable e) {
            other[0] = e;
          }
        }
      };
      second.start();
      final JSONObject start = Folk.started(Oracle.form(a, Folk.startPrompt(code), Folk.startRequest(j.name, p, w, code), Folk.startForm(), 0, secret ? "medium" : "low"));
      if (start == null) throw new IOException("format");
      a.main(() -> {
        j.start = start;
        j.tell();
      });
      second.join();
      if (other[0] instanceof Throwable) {
        Throwable e = (Throwable) other[0];
        throw e instanceof Exception ? (Exception) e : new IOException(e);
      }
      Folk.into(card, start);
      Folk.into(card, (JSONObject) other[0]);
      if (!secret && !w.url.isEmpty()) card.put("source", w.url);
    }
    keep(j.file, new JSONObject().put("v", Folk.VERSION).put("card", card));
    a.main(() -> j.card = card);
  }

  private static void keep(File f, JSONObject o) throws UnsupportedEncodingException {
    Stash.write(f, o.toString().getBytes("UTF-8"));
    File[] all = f.getParentFile().listFiles();
    if (all == null || all.length <= 1500) return;
    final Map<File, Long> when = new HashMap<>();
    for (File x : all) when.put(x, x.lastModified());
    Arrays.sort(all, (x, y) -> when.get(x).compareTo(when.get(y)));
    for (int i = 0; i < 200; i++) all[i].delete();
  }

  // ---- The other stories ---------------------------------------------------------------------------------------------------

  private void others(Job j) {
    j.asking = true;
    j.worse = null;
    j.tell();
    final Folk.Place p = j.place;
    final String code = T.code();
    new Thread("quem") {
      public void run() {
        Throwable bad = null;
        try {
          final JSONObject m = Folk.more(Oracle.form(a, Folk.morePrompt(code), Folk.moreRequest(j.name, p, about(j.name, p), j.card, code), Folk.moreForm(), 2, "low"), j.name.optBoolean("secret"));
          if (m == null) throw new IOException("format");
          keep(j.file, new JSONObject().put("v", Folk.VERSION).put("card", j.card).put("more", m));
          a.main(() -> j.more = m);
        } catch (Throwable e) {
          bad = e;
        }
        final Throwable why = bad;
        a.main(() -> {
          j.asking = false;
          j.worse = why;
          j.tell();
        });
      }
    }.start();
  }

  private void more(LinearLayout c, Job j, boolean[] later, Runnable draw) {
    JSONObject m = j.more;
    if (!m.has("achei")) {
      // As the library is now: looked for each time that it is opened.
      seek(m, j);
    }
    if (m.optJSONObject("before") != null) {
      title(c, T.s("Before this one"));
      story(c, m.optJSONObject("before"), m.optJSONObject("before").optString("note"));
    }
    JSONArray all = m.optJSONArray("stories");
    boolean any = false;
    for (int i = 0; all != null && i < all.length(); i++) {
      JSONObject x = all.optJSONObject(i);
      if ("after".equals(x.optString("when"))) continue;
      if (!any) title(c, T.s("Also appears in"));
      any = true;
      story(c, x, x.optString("note"));
    }
    if (m.optJSONObject("first") != null) {
      JSONObject x = m.optJSONObject("first");
      title(c, T.s("First appearance"));
      story(c, x, x.optString("date") + (x.optString("date").isEmpty() || x.optString("note").isEmpty() ? "" : " · ") + x.optString("note"));
    }
    // What comes after this comic: even a title may give something away. The button is always there, for that alone would tell something.
    if (!later[0]) {
      k.gap(c, 12);
      TextView v = k.text(T.s("Show later stories (may spoil)"), 14, Ink.LIME);
      k.pad(v, 0, 10);
      k.act(v, () -> {
        later[0] = true;
        draw.run();
      });
      k.add(c, v, -2, -2);
    } else {
      title(c, T.s("After this one"));
      any = false;
      for (int i = 0; all != null && i < all.length(); i++)
        if ("after".equals(all.optJSONObject(i).optString("when"))) {
          any = true;
          story(c, all.optJSONObject(i), "");
        }
      if (!any) k.put(c, k.text(T.s("No later stories to show."), 14, Ink.MUTED));
    }
    JSONArray from = m.optJSONArray("sources");
    if (from == null || from.length() == 0) return;
    List<String> sites = new ArrayList<>();
    for (int i = 0; i < from.length(); i++) if (!sites.contains(from.optJSONObject(i).optString("title"))) sites.add(from.optJSONObject(i).optString("title"));
    k.gap(c, 12);
    k.put(c, k.text(T.s("Sources: {0}", android.text.TextUtils.join(" · ", sites)), 12.5f, Ink.DIM));
  }

  private void story(LinearLayout c, JSONObject x, String under) {
    LinearLayout l = k.row(), copy = k.col();
    k.put(copy, k.text(Folk.title(x), 15, Ink.TEXT));
    if (!under.isEmpty()) {
      k.gap(copy, 3);
      k.put(copy, k.text(under, 13, Ink.MUTED));
    }
    Book b = x.optString("achei").isEmpty() ? null : a.lib.stock().get(x.optString("achei"));
    if (b == null && x.optBoolean("falta")) {
      k.gap(copy, 3);
      k.put(copy, k.text(T.s("Not in your library"), 12.5f, Ink.DIM));
    }
    k.add(l, copy, 0, -2, 1);
    if (b != null) {
      k.gap(l, 10);
      k.add(l, k.button(T.s("Open"), Kit.SECOND, () -> {
        k.closeAll();
        a.start(b);
      }), -2, 42);
    }
    k.put(c, l);
    k.gap(c, 10);
  }

  /** Which of them he has. */
  private void seek(JSONObject m, Job j) {
    final List<JSONObject> all = new ArrayList<>();
    if (m.optJSONObject("before") != null) all.add(m.optJSONObject("before"));
    if (m.optJSONObject("first") != null) all.add(m.optJSONObject("first"));
    JSONArray l = m.optJSONArray("stories");
    for (int i = 0; l != null && i < l.length(); i++) all.add(l.optJSONObject(i));
    try {
      m.put("achei", true);
    } catch (JSONException never) {
      return;
    }
    final String[][] keys = new String[all.size()][];
    for (int i = 0; i < keys.length; i++) keys[i] = Stories.keys(all.get(i));
    new Thread("quem-acervo") {
      public void run() {
        Library.polite();
        // Only the ones that share a word with some of them: a library has thousands.
        List<Stories.Entry> some = new ArrayList<>();
        next:
        for (Book b : a.lib.all()) {
          if (b.sample) continue;
          String tag = b.tag();
          for (String[] one : keys) for (String w : one) if (tag.contains(w)) {
            Facts.Fact f = a.facts.get(b);
            some.add(new Stories.Entry(b.id, f.title.isEmpty() ? b.title : f.title, f.series, f.issue, f.year, b.title, b.where == null ? "" : b.where));
            continue next;
          }
        }
        final Stories s = new Stories(some);
        final boolean none = some.isEmpty();
        final List<Stories.Found> found = new ArrayList<>();
        for (JSONObject x : all) found.add(s.find(x, r.book.id));
        a.main(() -> {
          try {
            for (int i = 0; i < all.size(); i++) all.get(i).put("achei", found.get(i).id).put("falta", none || found.get(i).absent);
          } catch (JSONException never) {
            return;
          }
          j.tell();
        });
      }
    }.start();
  }

  /** On to the assistant, that already knows what the card says. */
  private void ask(Job j) {
    JSONObject c = j.card;
    StringBuilder s = new StringBuilder("**").append(c.optString("name")).append("**");
    if (!c.optString("role").isEmpty()) s.append(" — ").append(c.optString("role"));
    s.append("\n\n").append(c.optString("who"));
    if (!c.optString("origin").isEmpty()) s.append("\n\n**").append(T.s("Origin")).append(":** ").append(c.optString("origin"));
    if (!c.optString("sofar").isEmpty()) s.append("\n\n**").append(T.s("The story so far")).append(":** ").append(c.optString("sofar"));
    String question = T.s("Who is {0}? I am reading {1} (page {2}).", c.optString("name"), r.book.title, r.page + 1);
    a.leaveReader();
    a.hall.talk(question, s.toString());
  }
}
