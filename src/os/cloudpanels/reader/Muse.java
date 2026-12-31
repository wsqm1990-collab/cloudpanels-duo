package os.cloudpanels.reader;

import android.content.*;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/** The comics assistant: the lucky wheel, and a talk with who knows the whole library. */
final class Muse {
  private static final String[] ASKS = {T.s("What should I read next?"), T.s("What have I read?"), T.s("What is missing from my collection?"), T.s("Make a reading order")};
  private static final int KEPT = 40;

  private static final class Said {
    boolean mine;
    String text = "";
    /** A collection it proposes: name, and what goes in it in order. */
    JSONObject offer;
    /** The comics it speaks of. */
    final Map<String, String> refs = new LinkedHashMap<>();
  }

  /** The library as it was when the question was asked. */
  private final class Index {
    final List<Book> books = new ArrayList<>();
    final Map<String, Integer> number = new HashMap<>();
    final TreeMap<String, int[]> folders = new TreeMap<>(ArchiveIndex::order);

    /** Not on the main thread. */
    Index() {
      Map<String, int[]> by = new HashMap<>();
      for (Book b : a.lib.all()) {
        if (b.sample) continue;
        books.add(b);
        number.put(b.id, books.size());
        String w = b.where == null ? "" : b.where;
        int[] n = by.get(w);
        if (n == null) by.put(w, n = new int[2]);
        n[0]++;
        if (a.has(b, "done")) n[1]++;
      }
      for (Map.Entry<String, int[]> e : by.entrySet())
        for (String w = e.getKey(); !w.isEmpty(); ) {
          int[] n = folders.get(w);
          if (n == null) folders.put(w, n = new int[2]);
          n[0] += e.getValue()[0];
          n[1] += e.getValue()[1];
          int i = w.lastIndexOf(" / ");
          w = i < 0 ? "" : w.substring(0, i);
        }
    }

    Book of(String ref) {
      try {
        return books.get(Integer.parseInt(ref.replaceAll("[^0-9]", "")) - 1);
      } catch (RuntimeException none) {
        return null;
      }
    }

    String line(Book b) {
      Facts.Fact f = a.facts.get(b);
      Places.Place at = a.places.get(b.id);
      return T.s("[[c{0}]] {1}{2}{3}{4} | folder: {5} | {6}{7}", number.get(b.id), f.title, f.series.equals(f.title) ? "" : T.s(" | series: {0}", f.series), f.issue.isEmpty() ? "" : " #" + f.issue, f.year.isEmpty() ? "" : " (" + f.year + ")", b.where, at.done ? T.s("read") : at.started() ? T.s("in progress, page {0}{1}", at.page + 1, at.total > 0 ? T.s(" of {0}", at.total) : "") : T.s("unread"), at.fav ? T.s(" | favorite") : "");
    }
  }

  private final Home a;
  private final Kit k;
  private final List<Said> talk = new ArrayList<>();
  private LinearLayout log;
  private ScrollView scroll;
  private EditText field;
  private TextView thinking;
  private String step = "";
  private boolean busy;
  private int ticket;
  private String draft = "";

  Muse(Home a) {
    this.a = a;
    k = a.k;
    load();
  }

  private SharedPreferences prefs() {
    return a.getSharedPreferences("assistente", Context.MODE_PRIVATE);
  }

  private void load() {
    try {
      JSONArray all = new JSONArray(prefs().getString("conversa", "[]"));
      for (int i = 0; i < all.length(); i++) {
        JSONObject o = all.getJSONObject(i);
        Said s = new Said();
        s.mine = o.optBoolean("eu");
        s.text = o.optString("texto");
        s.offer = o.optJSONObject("oferta");
        JSONObject r = o.optJSONObject("refs");
        for (Iterator<String> j = r == null ? new ArrayList<String>().iterator() : r.keys(); j.hasNext(); ) {
          String key = j.next();
          s.refs.put(key, r.getString(key));
        }
        talk.add(s);
      }
    } catch (JSONException damaged) {
      talk.clear();
    }
  }

  private void save() {
    JSONArray all = new JSONArray();
    try {
      for (Said s : talk.subList(Math.max(0, talk.size() - KEPT), talk.size())) all.put(new JSONObject().put("eu", s.mine).put("texto", s.text).put("oferta", s.offer).put("refs", new JSONObject(new HashMap<Object, Object>(s.refs))));
    } catch (JSONException never) {
      return;
    }
    prefs().edit().putString("conversa", all.toString()).apply();
  }

  /** Something he asked elsewhere, and what was answered: the talk goes on from there. */
  void said(String question, String answer) {
    Said q = new Said(), r = new Said();
    q.mine = true;
    q.text = question;
    r.text = answer;
    talk.add(q);
    talk.add(r);
    save();
  }

  void leave() {
    if (field != null) draft = field.getText().toString();
  }

  // ---- On the screen --------------------------------------------------------------------------

  View view() {
    boolean narrow = k.width() < 460;
    int edge = narrow ? 14 : 22;
    LinearLayout all = k.col();
    scroll = new ScrollView(a);
    LinearLayout in = k.pad(k.col(), edge, 0, edge, 18);
    scroll.addView(in);
    k.add(all, scroll, -1, 0, 1);
    k.gap(in, 18);
    k.put(in, k.eyebrow(T.s("Your comics universe")));
    k.gap(in, 9);
    k.put(in, k.title(T.s("Assistant"), narrow ? 27 : 32));
    k.gap(in, 8);
    k.put(in, k.text(T.s("Ask what to read, for reading orders, what is missing from your collection or its opinion about a series."), 14.5f, Ink.MUTED));
    k.gap(in, 18);
    wheel(in);
    k.gap(in, 18);
    if (!Oracle.on(a)) {
      setup(in);
      field = null;
      return all;
    }
    log = k.put(in, k.col());
    draw();
    LinearLayout bar = k.pad(k.row(), edge, 9);
    bar.setBackgroundColor(Ink.DEEP);
    field = k.field(T.s("Ask about your library…"), draft, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 2000);
    field.setMaxLines(4);
    field.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
    k.add(bar, field, 0, -2, 1);
    k.gap(bar, 9);
    ImageView send = k.icon("arrow", T.s("Ask"), 24, Ink.ONLIME, Ink.LIME, () -> {
      String s = field.getText().toString().trim();
      if (s.isEmpty() || busy) return;
      field.setText("");
      ask(s);
    });
    k.add(bar, send, 50, 50);
    k.put(all, bar);
    if (!talk.isEmpty()) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    return all;
  }

  private void wheel(LinearLayout in) {
    LinearLayout c = k.pad(k.row(), 18, 16);
    c.setBackground(Ink.touch(k.density, 0xff1b2a3b, 14, 0xff2f4053));
    ImageView v = new ImageView(a);
    v.setImageDrawable(k.glyph("wheel", 44, Ink.LIME));
    k.add(c, v, 48, 48);
    k.gap(c, 16);
    LinearLayout copy = k.col();
    k.put(copy, k.strong(T.s("Lucky wheel"), 17, Ink.TEXT));
    k.gap(copy, 4);
    k.put(copy, k.text(T.s("Not sure what to read? Spin the wheel: your next saga is a surprise."), 13.5f, Ink.MUTED));
    k.gap(copy, 4);
    TextView sagas = k.put(copy, k.text(T.s("Counting your sagas…"), 13, Ink.LIME));
    if (a.lib.all().size() <= Hall.FEW) sagas.setText(counted(Wheel.sagas(a)));
    else
      new Thread("roleta") {
        public void run() {
          Library.polite();
          final String said = counted(Wheel.sagas(a));
          a.main(() -> sagas.setText(said));
        }
      }.start();
    k.add(c, copy, 0, -2, 1);
    k.gap(c, 12);
    k.add(c, k.button(os.cloudpanels.cloude.T.s("Spin"), Kit.MAIN, () -> new Wheel(a).open()), -2, 46);
    k.act(c, () -> new Wheel(a).open());
    k.put(in, c);
  }

  private static String counted(List<Wheel.Saga> all) {
    int fresh = 0, stopped = 0;
    for (Wheel.Saga s : all) {
      if (s.state == 0) fresh++;
      if (s.state == 1) stopped++;
    }
    return T.s("{0} not started   ·   {1} started and paused", fresh, stopped);
  }

  private void setup(LinearLayout in) {
    LinearLayout c = k.card();
    k.put(c, k.strong(T.s("Connect your assistant"), 17, Ink.TEXT));
    k.gap(c, 7);
    k.put(c, k.text(T.s("The assistant uses Claude, the AI made by Anthropic, with your own key: the same one from CloudPanels on the iPad works. Anthropic charges for the use, usually a few cents per conversation. The wheel above does not need it."), 14, Ink.MUTED));
    k.gap(c, 12);
    String[] steps = {
      T.s("On your phone, open console.anthropic.com and sign in to your account."),
      T.s("Under Billing, check whether there is some credit."),
      T.s("Under API Keys, tap Create Key and copy the key."),
      T.s("In the CloudPanels_QR file on your phone, paste the key and tap the button that makes the QR code. Then tap Read the key's QR here.")
    };
    for (int i = 0; i < steps.length; i++) {
      LinearLayout r = k.row();
      r.setGravity(Gravity.TOP);
      k.add(r, k.strong((i + 1) + ".", 14.5f, Ink.LIME), 24, -2);
      k.add(r, k.text(steps[i], 14.5f, Ink.TEXT), 0, -2, 1);
      k.put(c, r);
      k.gap(c, 7);
    }
    k.gap(c, 8);
    LinearLayout r = k.row();
    k.add(r, k.button(T.s("Read the key's QR"), "camera", Kit.MAIN, () -> {
      try {
        a.startActivityForResult(new Intent(a, QRScan.class).putExtra("chave", true), 93);
      } catch (RuntimeException e) {
        k.toast(T.s("The camera did not open. Type the key."));
      }
    }), -2, 48);
    k.gap(r, 10);
    k.add(r, k.button(T.s("Type the key"), Kit.SECOND, this::type), -2, 48);
    k.put(c, r);
    k.put(in, c);
  }

  private void type() {
    Kit.Sheet s = k.sheet(T.s("AI key")).guarded();
    s.say(T.s("The key starts with sk-ant-. It stays locked on this tablet."));
    EditText v = k.secret("sk-ant-…");
    v.setFilters(new InputFilter[] {new InputFilter.LengthFilter(320)});
    k.put(s.body, v);
    TextView say = s.say("");
    say.setTextColor(Ink.WARM);
    s.stay(T.s("Save key"), "lock", Kit.MAIN, () -> {
      String key = v.getText().toString().trim();
      if (!Oracle.good(key)) {
        say.setText(T.s("This does not look like a full key. It starts with sk-ant-."));
        s.fit();
        return;
      }
      v.setText("");
      s.close();
      keep(key);
    });
    s.show();
    k.keyboard(v);
  }

  void scanned(Intent i) {
    if (i == null) return;
    String key = i.getStringExtra("link"), bad = i.getStringExtra("erro");
    if (key != null && Oracle.good(key)) keep(key);
    else if (bad != null) k.toast(bad);
  }

  private void keep(String key) {
    a.work.execute(() -> {
      boolean ok = true;
      try {
        Oracle.key(a, key);
      } catch (Exception e) {
        ok = false;
      }
      boolean kept = ok;
      a.main(() -> {
        k.toast(kept ? T.s("Assistant connected") : T.s("Android could not protect the key. Try again."));
        a.hall.again();
      });
    });
  }

  private void draw() {
    log.removeAllViews();
    if (talk.isEmpty()) {
      k.put(log, k.strong(T.s("Try asking"), 14, Ink.MUTED));
      k.gap(log, 10);
      for (String s : ASKS) {
        TextView v = k.button(s, Kit.SECOND, () -> ask(s));
        v.setGravity(Gravity.CENTER_VERTICAL);
        k.put(log, v);
        k.gap(log, 8);
      }
    }
    for (Said s : talk) draw(s);
    thinking = k.text(step, 14, Ink.LIME);
    k.gap(log, 4);
    k.put(log, thinking);
    thinking.setVisibility(busy ? View.VISIBLE : View.GONE);
    k.gap(log, 8);
    LinearLayout foot = k.row();
    if (!talk.isEmpty() && !busy) {
      k.add(foot, foot(T.s("Delete the conversation"), () -> k.confirm(T.s("Delete the conversation?"), T.s("Only the messages here. Your collections stay."), T.s("Delete"), () -> {
        talk.clear();
        save();
        draw();
      })), -2, 44);
      k.gap(foot, 18);
    }
    if (!busy) k.add(foot, foot(T.s("Change the AI key"), () -> k.confirm(T.s("Change the key?"), T.s("The key kept on this tablet will be deleted. The one on the iPad does not change."), T.s("Delete the key"), () -> {
      Oracle.forget(a);
      a.hall.again();
    })), -2, 44);
    k.put(log, foot);
  }

  private TextView foot(String s, Runnable r) {
    TextView v = k.text(s, 13, Ink.DIM);
    k.act(v, r);
    return v;
  }

  private void draw(Said s) {
    LinearLayout c = k.pad(k.col(), 16, 13);
    c.setBackground(Ink.box(k.density, s.mine ? 0xff24331f : Ink.SURFACE, 14, s.mine ? 0x40c5ef62 : Ink.LINE));
    TextView who = k.strong(s.mine ? T.s("You") : T.s("Assistant"), 12, s.mine ? Ink.LIME : Ink.DIM);
    k.put(c, who);
    k.gap(c, 6);
    TextView t = k.text(s.mine ? s.text : dress(s), 15.5f, Ink.TEXT);
    t.setLineSpacing(0, 1.34f);
    k.put(c, t);
    Library.Stock known = a.lib.stock();
    int n = 0;
    for (Map.Entry<String, String> e : s.refs.entrySet()) {
      Book b = known.get(e.getValue());
      if (b == null || n++ > 7) continue;
      k.gap(c, 8);
      TextView v = k.button(b.title, "book", Kit.SECOND, () -> a.hall.details(b, null));
      v.setTextSize(13.5f);
      k.put(c, v);
    }
    if (s.offer != null) offer(c, s);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    if (s.mine) lp.leftMargin = k.dp(k.width() < 460 ? 26 : 90);
    log.addView(c, lp);
    k.gap(log, 12);
  }

  /** The words of the answer, with the names of the comics where their codes were. */
  private CharSequence dress(Said s) {
    String text = s.text;
    Library.Stock known = a.lib.stock();
    Matcher m = Pattern.compile("\\[\\[(c\\d+)\\]\\]").matcher(text);
    StringBuffer out = new StringBuffer();
    while (m.find()) {
      Book b = known.get(String.valueOf(s.refs.get(m.group(1))));
      m.appendReplacement(out, Matcher.quoteReplacement(b == null ? "" : "**" + b.title + "**"));
    }
    m.appendTail(out);
    text = out.toString().replaceAll("\\[([^\\]]+)\\]\\((https?://[^)]+)\\)", "$1").replaceAll("(?m)^#{1,4}\\s*(.+)$", "**$1**").replaceAll("(?m)^\\s*[-*]\\s+", "•  ").replaceAll("\\*\\*\\s*\\*\\*", "").replaceAll("\n{3,}", "\n\n").trim();
    SpannableStringBuilder b = new SpannableStringBuilder();
    int at = 0;
    while (true) {
      int i = text.indexOf("**", at), j = i < 0 ? -1 : text.indexOf("**", i + 2);
      if (j < 0) break;
      b.append(text, at, i);
      int from = b.length();
      b.append(text, i + 2, j);
      b.setSpan(new Strong(k.semi), from, b.length(), 0);
      at = j + 2;
    }
    b.append(text.substring(at));
    return b;
  }

  private static final class Strong extends MetricAffectingSpan {
    private final android.graphics.Typeface f;

    Strong(android.graphics.Typeface f) {
      this.f = f;
    }

    public void updateDrawState(TextPaint p) {
      p.setTypeface(f);
    }

    public void updateMeasureState(TextPaint p) {
      p.setTypeface(f);
    }
  }

  /** A collection it put together. Only he makes it, with a touch. */
  private void offer(LinearLayout c, Said s) {
    JSONArray order = s.offer.optJSONArray("order");
    if (order == null) return;
    Library.Stock known = a.lib.stock();
    String name = s.offer.optString("name", T.s("Collection"));
    k.gap(c, 12);
    LinearLayout box = k.pad(k.col(), 14, 13);
    box.setBackground(Ink.box(k.density, Ink.DEEP, 12, 0x40c5ef62));
    k.put(box, k.strong(name, 16, Ink.LIME));
    k.gap(box, 8);
    ArrayList<String> ids = new ArrayList<>();
    int missing = 0;
    for (int i = 0; i < order.length(); i++) {
      JSONObject x = order.optJSONObject(i);
      if (x == null) continue;
      Book b = known.get(x.optString("id"));
      if (b != null) {
        if (!ids.contains(b.id)) ids.add(b.id);
      } else missing++;
      if (i >= 14) continue;
      LinearLayout r = k.row();
      k.add(r, k.strong((i + 1) + "", 13, b == null ? Ink.DIM : Ink.LIME), 28, -2);
      k.add(r, k.most(k.text(b != null ? b.title : T.s("{0} (missing)", x.optString("missing", "?")), 14, b == null ? Ink.DIM : Ink.TEXT), 2), 0, -2, 1);
      k.put(box, r);
      if (b != null && !x.optString("note").isEmpty()) k.put(box, k.pad(k.text(x.optString("note"), 12.5f, Ink.MUTED), 28, 2, 0, 0));
      k.gap(box, 6);
    }
    if (order.length() > 14) k.put(box, k.text(T.s("and {0} more", order.length() - 14), 13.5f, Ink.MUTED));
    k.gap(box, 6);
    boolean made = a.groups().contains(name) && a.members(name).equals(ids);
    k.put(box, k.text(ids.size() + (ids.size() == 1 ? T.s(" story of yours") : T.s(" stories of yours")) + (missing > 0 ? ", " + missing + (missing == 1 ? T.s(" missing") : T.s(" missing~2")) : ""), 13, Ink.MUTED));
    k.gap(box, 11);
    TextView go = k.button(made ? T.s("Collection made") : a.groups().contains(name) ? T.s("Replace the collection") : T.s("Make the collection"), "collections", made ? Kit.SECOND : Kit.MAIN, () -> {
      Set<String> all = a.groups();
      all.add(name);
      a.p.edit().putStringSet("groups", all).apply();
      a.setMembers(name, ids);
      k.toast(T.s("Collection made: {0}", name));
      draw();
    });
    go.setEnabled(!made && !ids.isEmpty());
    k.add(box, go, -2, 46);
    k.put(c, box);
  }

  // ---- The talk ------------------------------------------------------------------------------------

  private void say(String s) {
    a.main(() -> {
      step = s;
      if (thinking != null) thinking.setText(s);
    });
  }

  private void ask(String question) {
    if (busy) return;
    a.hall.keyboard(false);
    Said q = new Said();
    q.mine = true;
    q.text = question;
    talk.add(q);
    busy = true;
    step = T.s("Thinking…");
    draw();
    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    final int mine = ++ticket;
    final JSONArray turns = new JSONArray();
    try {
      List<Said> last = talk.subList(Math.max(0, talk.size() - 15), talk.size());
      String before = "";
      for (Said s : last) {
        String role = s.mine ? "user" : "assistant";
        if (turns.length() == 0 && !s.mine || role.equals(before) || s.text.isEmpty()) continue;
        // The codes of an older answer may be of other comics by now.
        turns.put(new JSONObject().put("role", role).put("content", s.mine ? s.text : plain(s)));
        before = role;
      }
    } catch (JSONException never) {
      return;
    }
    new Thread("assistente") {
      public void run() {
        Library.polite();
        final Index index = new Index();
        Said r = new Said();
        String bad = null;
        try {
          talk(turns, system(index), index, r);
        } catch (Throwable e) {
          bad = Oracle.trouble(e);
        }
        final String trouble = bad;
        a.main(() -> {
          if (mine != ticket) return;
          busy = false;
          if (trouble != null && r.text.isEmpty()) {
            talk.remove(q);
            draft = question;
          } else {
            Matcher m = Pattern.compile("\\[\\[(c\\d+)\\]\\]").matcher(r.text);
            while (m.find()) {
              Book b = index.of(m.group(1));
              if (b != null) r.refs.put(m.group(1), b.id);
            }
            talk.add(r);
            save();
          }
          if (a.hall.tab != Hall.ASSISTANT || a.reader != null) return;
          draw();
          if (trouble != null) {
            field.setText(draft);
            k.toast(trouble);
          }
          scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        });
      }
    }.start();
  }

  private String plain(Said s) {
    Library.Stock known = a.lib.stock();
    Matcher m = Pattern.compile("\\[\\[(c\\d+)\\]\\]").matcher(s.text);
    StringBuffer out = new StringBuffer();
    while (m.find()) {
      Book b = known.get(String.valueOf(s.refs.get(m.group(1))));
      m.appendReplacement(out, Matcher.quoteReplacement(b == null ? "" : b.title));
    }
    m.appendTail(out);
    return out.toString();
  }

  private void talk(JSONArray turns, String system, Index index, Said out) throws Exception {
    boolean web = true;
    for (int round = 0; round < 12; round++) {
      JSONArray tools = tools();
      if (web) tools.put(new JSONObject().put("type", "web_search_20250305").put("name", "web_search").put("max_uses", 5));
      JSONObject body =
          new JSONObject()
              .put("max_tokens", 8192)
              .put("system", new JSONArray().put(new JSONObject().put("type", "text").put("text", system).put("cache_control", new JSONObject().put("type", "ephemeral"))))
              .put("messages", turns)
              .put("tools", tools);
      JSONObject reply;
      try {
        reply = Oracle.ask(a, body);
      } catch (java.io.IOException e) {
        if (web && "ia400".equals(e.getMessage())) {
          web = false; // This account can not search: it answers with what it knows.
          continue;
        }
        throw e;
      }
      JSONArray content = reply.optJSONArray("content");
      if (content == null || content.length() == 0) return;
      turns.put(new JSONObject().put("role", "assistant").put("content", content));
      String stop = reply.optString("stop_reason"), text = Oracle.text(reply);
      if (stop.equals("pause_turn")) {
        say(T.s("Searching the web…"));
        continue;
      }
      if (!stop.equals("tool_use")) {
        out.text = text.trim();
        return;
      }
      JSONArray results = new JSONArray();
      for (int i = 0; i < content.length(); i++) {
        JSONObject b = content.getJSONObject(i);
        if (!"tool_use".equals(b.optString("type"))) continue;
        say(b.optString("name").equals("propose_collection") ? T.s("Putting the collection together…") : T.s("Looking in your library…"));
        String said = run(b.optString("name"), b.optJSONObject("input"), index, out);
        results.put(new JSONObject().put("type", "tool_result").put("tool_use_id", b.optString("id")).put("content", said));
      }
      turns.put(new JSONObject().put("role", "user").put("content", results));
      say(T.s("Thinking…"));
    }
    out.text = T.s("The search took too long. Try a more direct question.");
  }

  private static JSONObject tool(String name, String about, String... fields) throws JSONException {
    JSONObject all = new JSONObject();
    for (int i = 0; i < fields.length; i += 3) all.put(fields[i], new JSONObject().put("type", fields[i + 1]).put("description", fields[i + 2]));
    return new JSONObject().put("name", name).put("description", about).put("input_schema", new JSONObject().put("type", "object").put("properties", all));
  }

  private static JSONArray tools() throws JSONException {
    JSONArray t = new JSONArray();
    t.put(tool("search_library", T.s("Searches the user's whole library by title, series, publisher, character, year or folder. Returns each comic with its code [[cN]], folder and reading status."),
        "query", "string", T.s("Words to search for; empty lists everything."), "status", "string", T.s("any, unread, reading or finished."), "folder", "string", T.s("Limit to one folder, by its path."), "offset", "integer", T.s("Which result to start from.")));
    t.put(tool("list_folder", T.s("Shows a folder of the library: subfolders with counts and the comics inside it. Without a path, shows the root."), "path", "string", T.s("Path of the folder."), "offset", "integer", T.s("Which comic to start from.")));
    t.put(tool("series_status", T.s("Status of a series in the collection: issues the user has, which ones were read and which numbers are missing among those they have."), "series", "string", T.s("Name of the series.")));
    t.put(tool("reading_history", T.s("Reading history."), "status", "string", T.s("reading, finished or unread."), "offset", "integer", T.s("Which result to start from.")));
    t.put(tool("my_collections", T.s("The collections the user already has on the tablet. With name, shows its content in order."), "name", "string", T.s("Name of a collection.")));
    JSONObject offer = tool("propose_collection", T.s("Proposes to the user a collection in reading order, or a change to one that already exists with the same name. The app shows a card with the order and only the user creates it, by tapping the button."), "name", "string", T.s("Name of the collection."));
    JSONObject item = new JSONObject()
        .put("ref", new JSONObject().put("type", "string").put("description", T.s("Code of a comic in the library, such as c12.")))
        .put("missing", new JSONObject().put("type", "string").put("description", T.s("An issue of the order that is not in the library, such as \"Civil War #3\".")))
        .put("note", new JSONObject().put("type", "string").put("description", T.s("Only for large volumes: what to read from it, in one short sentence.")));
    offer.getJSONObject("input_schema").getJSONObject("properties").put("order", new JSONObject().put("type", "array").put("description", T.s("The full reading order.")).put("items", new JSONObject().put("type", "object").put("properties", item)));
    offer.getJSONObject("input_schema").put("required", new JSONArray().put("name").put("order"));
    t.put(offer);
    return t;
  }

  private String page(List<Book> l, int from, Index x) {
    StringBuilder s = new StringBuilder();
    int to = Math.min(l.size(), from + 50);
    for (Book b : l.subList(Math.min(from, l.size()), to)) s.append(x.line(b)).append('\n');
    s.append(l.size()).append(T.s(" in total."));
    if (to < l.size()) s.append(T.s(" To see more, use offset ")).append(to).append('.');
    return s.toString();
  }

  private boolean status(Book b, String s) {
    boolean done = a.has(b, "done"), on = a.active(b);
    return s.isEmpty() || s.equals("any") || s.equals("finished") && done || s.equals("reading") && on || s.equals("unread") && !done && !on;
  }

  private String run(String name, JSONObject in, Index x, Said out) throws JSONException {
    if (in == null) in = new JSONObject();
    int from = Math.max(0, in.optInt("offset"));
    List<Book> l = new ArrayList<>();
    switch (name) {
      case "search_library": {
        String[] words = ArchiveIndex.norm(in.optString("query")).replaceAll("[^a-z0-9]+", " ").trim().split(" ");
        // A number is that number: 7 is not 17.
        Pattern[] numbers = new Pattern[words.length];
        for (int i = 0; i < words.length; i++) if (words[i].matches("\\d+")) numbers[i] = Pattern.compile("(^|[^0-9])0*" + words[i] + "([^0-9]|$)");
        String folder = ArchiveIndex.norm(in.optString("folder"));
        next:
        for (Book b : x.books) {
          if (!status(b, in.optString("status")) || !folder.isEmpty() && !ArchiveIndex.norm(String.valueOf(b.where)).contains(folder)) continue;
          Facts.Fact f = a.facts.get(b);
          String hay = " " + ArchiveIndex.norm(b.title + " " + b.where + " " + f.series + " " + f.publisher + " " + f.year + " " + f.characters + " " + f.tags).replaceAll("[^a-z0-9]+", " ") + " ";
          for (int i = 0; i < words.length; i++) if (!words[i].isEmpty() && (numbers[i] != null ? !numbers[i].matcher(hay).find() : !hay.contains(words[i]))) continue next;
          l.add(b);
        }
        return l.isEmpty() ? T.s("Nothing found in the library with these terms.") : page(l, from, x);
      }
      case "list_folder": {
        String want = ArchiveIndex.norm(in.optString("path")).trim(), hit = "";
        if (!want.isEmpty()) {
          for (String f : x.folders.keySet()) if (ArchiveIndex.norm(f).equals(want)) hit = f;
          if (hit.isEmpty()) for (String f : x.folders.keySet()) if (ArchiveIndex.norm(f).endsWith(want) && (hit.isEmpty() || f.length() < hit.length())) hit = f;
          if (hit.isEmpty()) return T.s("Folder not found. Use search_library.");
        }
        StringBuilder s = new StringBuilder(T.s("Folder: {0}\n", hit.isEmpty() ? T.s("(root)") : hit));
        for (Map.Entry<String, int[]> e : x.folders.entrySet()) {
          String f = e.getKey();
          if (hit.isEmpty() ? f.contains(" / ") : !f.startsWith(hit + " / ") || f.indexOf(" / ", hit.length() + 3) > 0) continue;
          s.append("- ").append(f).append(": ").append(e.getValue()[0]).append(T.s(" comics, ")).append(e.getValue()[1]).append(T.s(" read\n"));
        }
        for (Book b : x.books) if (hit.equals(b.where)) l.add(b);
        return s + (l.isEmpty() ? T.s("No comics directly in it.") : T.s("Comics in this folder:\n{0}", page(l, from, x)));
      }
      case "series_status": {
        String want = ArchiveIndex.norm(in.optString("series")).trim();
        TreeSet<Integer> has = new TreeSet<>();
        int done = 0;
        for (Book b : x.books) {
          Facts.Fact f = a.facts.get(b);
          if (want.isEmpty() || !ArchiveIndex.norm(f.series + " " + f.title).contains(want)) continue;
          l.add(b);
          if (a.has(b, "done")) done++;
          if (f.issue.matches("\\d{1,4}")) has.add(Integer.parseInt(f.issue));
        }
        if (l.isEmpty()) return T.s("This series is not in the library.");
        List<Integer> gaps = new ArrayList<>();
        if (!has.isEmpty()) for (int i = has.first(); i < has.last() && gaps.size() < 80; i++) if (!has.contains(i)) gaps.add(i);
        return T.s("{0} issues, {1} read. Missing among those they have: {2}.\n{3}", l.size(), done, gaps.isEmpty() ? T.s("none") : gaps, page(l, from, x));
      }
      case "reading_history": {
        String s = in.optString("status", "reading");
        for (Book b : x.books) if (status(b, s)) l.add(b);
        if (!s.equals("unread")) Collections.sort(l, (p, q) -> Long.compare(a.at(q), a.at(p)));
        return l.isEmpty() ? T.s("No comics with that status.") : page(l, from, x);
      }
      case "my_collections": {
        String want = in.optString("name").trim();
        StringBuilder s = new StringBuilder();
        for (String g : a.groups()) {
          if (!want.isEmpty() && !g.equalsIgnoreCase(want)) continue;
          s.append(g).append(": ").append(a.members(g).size()).append(T.s(" comics\n"));
          if (!want.isEmpty()) for (Book b : x.books) if (a.members(g).contains(b.id)) s.append(x.line(b)).append('\n');
        }
        return s.length() == 0 ? T.s("No collection with that name on the tablet.") : s.toString();
      }
      case "propose_collection": {
        JSONArray order = in.optJSONArray("order"), kept = new JSONArray();
        if (order == null || order.length() == 0) return T.s("The order came empty.");
        int mine = 0;
        for (int i = 0; i < Math.min(400, order.length()); i++) {
          JSONObject o = order.optJSONObject(i);
          if (o == null) continue;
          Book b = o.optString("ref").isEmpty() ? null : x.of(o.optString("ref"));
          if (b != null) {
            kept.put(new JSONObject().put("id", b.id).put("note", o.optString("note")));
            mine++;
          } else if (!o.optString("missing").isEmpty()) kept.put(new JSONObject().put("missing", o.optString("missing")));
        }
        if (mine == 0) return T.s("No library codes in the order. Use the cN codes from the tools.");
        out.offer = new JSONObject().put("name", in.optString("name", T.s("Collection"))).put("order", kept);
        return T.s("Card shown: {0} comics from the library. The user decides whether to create it.", mine);
      }
      default:
        return T.s("Unknown tool.");
    }
  }

  private String system(Index x) {
    StringBuilder s = new StringBuilder();
    int done = 0;
    List<Book> now = new ArrayList<>(), read = new ArrayList<>(), fav = new ArrayList<>();
    for (Book b : x.books) {
      if (a.has(b, "done")) {
        done++;
        if (a.at(b) > 0) read.add(b);
      }
      if (a.active(b)) now.add(b);
      if (a.has(b, "fav")) fav.add(b);
    }
    Comparator<Book> late = (p, q) -> Long.compare(a.at(q), a.at(p));
    Collections.sort(now, late);
    Collections.sort(read, late);
    s.append(T.s("Total: ")).append(x.books.size()).append(T.s(" comics, ")).append(done).append(T.s(" read.\nFolders:\n"));
    int n = 0;
    for (Map.Entry<String, int[]> e : x.folders.entrySet()) {
      if (e.getKey().split(" / ").length > 3 || n++ > 120) continue;
      s.append("- ").append(e.getKey()).append(": ").append(e.getValue()[0]).append(", ").append(e.getValue()[1]).append(T.s(" read\n"));
    }
    few(s, T.s("Reading now"), now, 12, x);
    few(s, T.s("Read recently"), read, 15, x);
    few(s, T.s("Favorites~2"), fav, 20, x);
    if (!a.groups().isEmpty()) s.append(T.s("Collections on the tablet: ")).append(TextUtils.join("; ", a.groups())).append('\n');
    return T.s("You are the user's personal comics assistant, inside CloudPanels, a comic reader, now on a 7-inch tablet. Helpful, enthusiastic about comics, direct and with a touch of good humor, without overdoing it.\n\nAnswer in English, short and easy to read: short paragraphs, lists when they help, no tables. If the user writes in another language, answer in that language. The user is not technical.\n\nWhat you do: recommend what to read based on what they have read, are reading and have marked as favorite, saying in one sentence why it suits them; build reading orders for series, arcs and events, marking what they already have and have read; point out missing issues; give an honest opinion, without spoilers unless they ask; propose collections in reading order.\n\nLibrary: below there is only a summary. You can see the whole library through the tools search_library, list_folder, series_status and reading_history. Use them whenever you need details, and never say the list is incomplete.\n\nCollections: find the comics with the tools, build the full order and call propose_collection. Issues they do not have go in as missing, in their place. You do not create collections on your own: the app shows a card and only the user confirms. After the proposal answer briefly, without repeating the list.\n\nAccuracy: before stating a specific fact (dates, issue numbers, creators, release order), confirm it with web_search when it is available. Prefer catalogs and publishers: Grand Comics Database, the Marvel and DC wikis, Guia dos Quadrinhos, Universo HQ, Bédéthèque, MangaBaka. If the sources disagree, go with the most reliable one and say why in one sentence. Never make up issues, dates, names or links. Series with the same name are told apart by the year they started. In an answer with researched facts, end with a line \"Sources:\" and the names of the pages.\n\nWhen you mention a comic that is in the library, use exactly its code in double brackets, like [[c12]]: the app replaces it with the name and makes a button. Do not make up codes. Do not point to sites, links or ways to download comics.\n\nSummary of the library and of the reading history:\n{0}", s);
  }

  private void few(StringBuilder s, String name, List<Book> l, int most, Index x) {
    if (l.isEmpty()) return;
    s.append(name).append(":\n");
    for (Book b : l.subList(0, Math.min(most, l.size()))) s.append(x.line(b)).append('\n');
  }
}
