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
  private static final String[] ASKS = {"O que devo ler em seguida?", "O que eu já li?", "O que falta na minha coleção?", "Monte uma ordem de leitura"};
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
      return "[[c" + number.get(b.id) + "]] " + f.title + (f.series.equals(f.title) ? "" : " | série: " + f.series) + (f.issue.isEmpty() ? "" : " #" + f.issue) + (f.year.isEmpty() ? "" : " (" + f.year + ")")
          + " | pasta: " + b.where + " | " + (at.done ? "lida" : at.started() ? "em andamento, página " + (at.page + 1) + (at.total > 0 ? " de " + at.total : "") : "não lida") + (at.fav ? " | favorita" : "");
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
    k.put(in, k.eyebrow("Seu universo de quadrinhos"));
    k.gap(in, 9);
    k.put(in, k.title("Assistente", narrow ? 27 : 32));
    k.gap(in, 8);
    k.put(in, k.text("Pergunte o que ler, ordens de leitura, o que falta na sua coleção ou a opinião dele sobre uma série.", 14.5f, Ink.MUTED));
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
    field = k.field("Pergunte sobre sua biblioteca…", draft, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE, 2000);
    field.setMaxLines(4);
    field.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI);
    k.add(bar, field, 0, -2, 1);
    k.gap(bar, 9);
    ImageView send = k.icon("arrow", "Perguntar", 24, Ink.ONLIME, Ink.LIME, () -> {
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
    k.put(copy, k.strong("Roleta da sorte", 17, Ink.TEXT));
    k.gap(copy, 4);
    k.put(copy, k.text("Na dúvida do que ler? Gire a roleta: sua próxima saga é uma surpresa.", 13.5f, Ink.MUTED));
    k.gap(copy, 4);
    TextView sagas = k.put(copy, k.text("Contando suas sagas…", 13, Ink.LIME));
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
    k.add(c, k.button("Girar", Kit.MAIN, () -> new Wheel(a).open()), -2, 46);
    k.act(c, () -> new Wheel(a).open());
    k.put(in, c);
  }

  private static String counted(List<Wheel.Saga> all) {
    int fresh = 0, stopped = 0;
    for (Wheel.Saga s : all) {
      if (s.state == 0) fresh++;
      if (s.state == 1) stopped++;
    }
    return fresh + " não começadas   ·   " + stopped + " começadas e paradas";
  }

  private void setup(LinearLayout in) {
    LinearLayout c = k.card();
    k.put(c, k.strong("Ligue o seu assistente", 17, Ink.TEXT));
    k.gap(c, 7);
    k.put(c, k.text("O assistente usa a IA Claude, da Anthropic, com a sua própria chave: a mesma do CloudPanels do iPad serve. O uso é cobrado pela Anthropic, normalmente alguns centavos por conversa. A roleta acima não precisa dela.", 14, Ink.MUTED));
    k.gap(c, 12);
    String[] steps = {
      "No celular, abra console.anthropic.com e entre na sua conta.",
      "Em Billing, veja se há um pouco de crédito.",
      "Em API Keys, toque em Create Key e copie a chave.",
      "No arquivo CloudPanels_QR do celular, cole a chave e toque em Gerar QR Code. Depois, toque aqui em Ler QR da chave."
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
    k.add(r, k.button("Ler QR da chave", "camera", Kit.MAIN, () -> {
      try {
        a.startActivityForResult(new Intent(a, QRScan.class).putExtra("chave", true), 93);
      } catch (RuntimeException e) {
        k.toast("A câmera não abriu. Digite a chave.");
      }
    }), -2, 48);
    k.gap(r, 10);
    k.add(r, k.button("Digitar a chave", Kit.SECOND, this::type), -2, 48);
    k.put(c, r);
    k.put(in, c);
  }

  private void type() {
    Kit.Sheet s = k.sheet("Chave da IA").guarded();
    s.say("A chave começa com sk-ant-. Ela fica trancada neste tablet.");
    EditText v = k.secret("sk-ant-…");
    v.setFilters(new InputFilter[] {new InputFilter.LengthFilter(320)});
    k.put(s.body, v);
    TextView say = s.say("");
    say.setTextColor(Ink.WARM);
    s.stay("Salvar chave", "lock", Kit.MAIN, () -> {
      String key = v.getText().toString().trim();
      if (!Oracle.good(key)) {
        say.setText("Esta não parece uma chave inteira. Ela começa com sk-ant-.");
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
        k.toast(kept ? "Assistente ligado" : "O Android não conseguiu proteger a chave. Tente de novo.");
        a.hall.again();
      });
    });
  }

  private void draw() {
    log.removeAllViews();
    if (talk.isEmpty()) {
      k.put(log, k.strong("Experimente perguntar", 14, Ink.MUTED));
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
      k.add(foot, foot("Apagar a conversa", () -> k.confirm("Apagar a conversa?", "Só as mensagens daqui. Suas coleções ficam.", "Apagar", () -> {
        talk.clear();
        save();
        draw();
      })), -2, 44);
      k.gap(foot, 18);
    }
    if (!busy) k.add(foot, foot("Trocar a chave da IA", () -> k.confirm("Trocar a chave?", "A chave guardada neste tablet será apagada. A do iPad não muda.", "Apagar a chave", () -> {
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
    TextView who = k.strong(s.mine ? "Você" : "Assistente", 12, s.mine ? Ink.LIME : Ink.DIM);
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
    String name = s.offer.optString("name", "Coleção");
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
      k.add(r, k.most(k.text(b != null ? b.title : x.optString("missing", "?") + " (falta)", 14, b == null ? Ink.DIM : Ink.TEXT), 2), 0, -2, 1);
      k.put(box, r);
      if (b != null && !x.optString("note").isEmpty()) k.put(box, k.pad(k.text(x.optString("note"), 12.5f, Ink.MUTED), 28, 2, 0, 0));
      k.gap(box, 6);
    }
    if (order.length() > 14) k.put(box, k.text("e mais " + (order.length() - 14), 13.5f, Ink.MUTED));
    k.gap(box, 6);
    boolean made = a.groups().contains(name) && a.members(name).equals(ids);
    k.put(box, k.text(ids.size() + (ids.size() == 1 ? " história sua" : " histórias suas") + (missing > 0 ? ", " + missing + (missing == 1 ? " que falta" : " que faltam") : ""), 13, Ink.MUTED));
    k.gap(box, 11);
    TextView go = k.button(made ? "Coleção criada" : a.groups().contains(name) ? "Trocar a coleção" : "Criar coleção", "collections", made ? Kit.SECOND : Kit.MAIN, () -> {
      Set<String> all = a.groups();
      all.add(name);
      a.p.edit().putStringSet("groups", all).apply();
      a.setMembers(name, ids);
      k.toast("Coleção criada: " + name);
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
    step = "Pensando…";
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
        say("Pesquisando na web…");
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
        say(b.optString("name").equals("propose_collection") ? "Montando a coleção…" : "Consultando sua biblioteca…");
        String said = run(b.optString("name"), b.optJSONObject("input"), index, out);
        results.put(new JSONObject().put("type", "tool_result").put("tool_use_id", b.optString("id")).put("content", said));
      }
      turns.put(new JSONObject().put("role", "user").put("content", results));
      say("Pensando…");
    }
    out.text = "A pesquisa ficou longa demais. Tente uma pergunta mais direta.";
  }

  private static JSONObject tool(String name, String about, String... fields) throws JSONException {
    JSONObject all = new JSONObject();
    for (int i = 0; i < fields.length; i += 3) all.put(fields[i], new JSONObject().put("type", fields[i + 1]).put("description", fields[i + 2]));
    return new JSONObject().put("name", name).put("description", about).put("input_schema", new JSONObject().put("type", "object").put("properties", all));
  }

  private static JSONArray tools() throws JSONException {
    JSONArray t = new JSONArray();
    t.put(tool("search_library", "Busca na biblioteca inteira do usuário por título, série, editora, personagem, ano ou pasta. Retorna cada revista com seu código [[cN]], pasta e situação de leitura.",
        "query", "string", "Palavras para buscar; vazio lista tudo.", "status", "string", "any, unread, reading ou finished.", "folder", "string", "Limitar a uma pasta, pelo caminho.", "offset", "integer", "A partir de qual resultado."));
    t.put(tool("list_folder", "Mostra uma pasta da biblioteca: subpastas com contagens e as revistas dentro dela. Sem caminho, mostra a raiz.", "path", "string", "Caminho da pasta.", "offset", "integer", "A partir de qual revista."));
    t.put(tool("series_status", "Situação de uma série na coleção: edições que ele tem, quais leu e quais números faltam entre as que tem.", "series", "string", "Nome da série."));
    t.put(tool("reading_history", "Histórico de leitura.", "status", "string", "reading, finished ou unread.", "offset", "integer", "A partir de qual resultado."));
    t.put(tool("my_collections", "As coleções que o usuário já tem no tablet. Com name, mostra o conteúdo dela na ordem.", "name", "string", "Nome de uma coleção."));
    JSONObject offer = tool("propose_collection", "Propõe ao usuário uma coleção na ordem de leitura, ou a mudança de uma que já existe com o mesmo nome. O app mostra um cartão com a ordem e só o usuário cria, tocando no botão.", "name", "string", "Nome da coleção.");
    JSONObject item = new JSONObject()
        .put("ref", new JSONObject().put("type", "string").put("description", "Código de uma revista da biblioteca, como c12."))
        .put("missing", new JSONObject().put("type", "string").put("description", "Edição da ordem que não está na biblioteca, como \"Civil War #3\"."))
        .put("note", new JSONObject().put("type", "string").put("description", "Só para volumes grandes: o que ler dele, em uma frase curta."));
    offer.getJSONObject("input_schema").getJSONObject("properties").put("order", new JSONObject().put("type", "array").put("description", "A ordem de leitura completa.").put("items", new JSONObject().put("type", "object").put("properties", item)));
    offer.getJSONObject("input_schema").put("required", new JSONArray().put("name").put("order"));
    t.put(offer);
    return t;
  }

  private String page(List<Book> l, int from, Index x) {
    StringBuilder s = new StringBuilder();
    int to = Math.min(l.size(), from + 50);
    for (Book b : l.subList(Math.min(from, l.size()), to)) s.append(x.line(b)).append('\n');
    s.append(l.size()).append(" no total.");
    if (to < l.size()) s.append(" Para ver mais, use offset ").append(to).append('.');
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
        return l.isEmpty() ? "Nada encontrado na biblioteca com esses termos." : page(l, from, x);
      }
      case "list_folder": {
        String want = ArchiveIndex.norm(in.optString("path")).trim(), hit = "";
        if (!want.isEmpty()) {
          for (String f : x.folders.keySet()) if (ArchiveIndex.norm(f).equals(want)) hit = f;
          if (hit.isEmpty()) for (String f : x.folders.keySet()) if (ArchiveIndex.norm(f).endsWith(want) && (hit.isEmpty() || f.length() < hit.length())) hit = f;
          if (hit.isEmpty()) return "Pasta não encontrada. Use search_library.";
        }
        StringBuilder s = new StringBuilder("Pasta: " + (hit.isEmpty() ? "(raiz)" : hit) + "\n");
        for (Map.Entry<String, int[]> e : x.folders.entrySet()) {
          String f = e.getKey();
          if (hit.isEmpty() ? f.contains(" / ") : !f.startsWith(hit + " / ") || f.indexOf(" / ", hit.length() + 3) > 0) continue;
          s.append("- ").append(f).append(": ").append(e.getValue()[0]).append(" revistas, ").append(e.getValue()[1]).append(" lidas\n");
        }
        for (Book b : x.books) if (hit.equals(b.where)) l.add(b);
        return s + (l.isEmpty() ? "Nenhuma revista direto nela." : "Revistas nesta pasta:\n" + page(l, from, x));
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
        if (l.isEmpty()) return "Essa série não está na biblioteca.";
        List<Integer> gaps = new ArrayList<>();
        if (!has.isEmpty()) for (int i = has.first(); i < has.last() && gaps.size() < 80; i++) if (!has.contains(i)) gaps.add(i);
        return l.size() + " edições, " + done + " lidas. Faltando entre as que tem: " + (gaps.isEmpty() ? "nenhuma" : gaps) + ".\n" + page(l, from, x);
      }
      case "reading_history": {
        String s = in.optString("status", "reading");
        for (Book b : x.books) if (status(b, s)) l.add(b);
        if (!s.equals("unread")) Collections.sort(l, (p, q) -> Long.compare(a.at(q), a.at(p)));
        return l.isEmpty() ? "Nenhuma revista nessa situação." : page(l, from, x);
      }
      case "my_collections": {
        String want = in.optString("name").trim();
        StringBuilder s = new StringBuilder();
        for (String g : a.groups()) {
          if (!want.isEmpty() && !g.equalsIgnoreCase(want)) continue;
          s.append(g).append(": ").append(a.members(g).size()).append(" revistas\n");
          if (!want.isEmpty()) for (Book b : x.books) if (a.members(g).contains(b.id)) s.append(x.line(b)).append('\n');
        }
        return s.length() == 0 ? "Nenhuma coleção com esse nome no tablet." : s.toString();
      }
      case "propose_collection": {
        JSONArray order = in.optJSONArray("order"), kept = new JSONArray();
        if (order == null || order.length() == 0) return "A ordem veio vazia.";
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
        if (mine == 0) return "Nenhum código da biblioteca na ordem. Use os códigos cN das ferramentas.";
        out.offer = new JSONObject().put("name", in.optString("name", "Coleção")).put("order", kept);
        return "Cartão mostrado: " + mine + " revistas da biblioteca. O usuário decide se cria.";
      }
      default:
        return "Ferramenta desconhecida.";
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
    s.append("Total: ").append(x.books.size()).append(" revistas, ").append(done).append(" lidas.\nPastas:\n");
    int n = 0;
    for (Map.Entry<String, int[]> e : x.folders.entrySet()) {
      if (e.getKey().split(" / ").length > 3 || n++ > 120) continue;
      s.append("- ").append(e.getKey()).append(": ").append(e.getValue()[0]).append(", ").append(e.getValue()[1]).append(" lidas\n");
    }
    few(s, "Lendo agora", now, 12, x);
    few(s, "Lidas há pouco", read, 15, x);
    few(s, "Favoritas", fav, 20, x);
    if (!a.groups().isEmpty()) s.append("Coleções no tablet: ").append(TextUtils.join("; ", a.groups())).append('\n');
    return "Você é o assistente pessoal de quadrinhos do usuário, dentro do CloudPanels, um leitor de HQs, agora num tablet de 7 polegadas. Prestativo, entusiasmado com quadrinhos, direto e com um toque de bom humor, sem exagerar.\n\n"
        + "Responda em português do Brasil, de forma curta e fácil de ler: parágrafos curtos, listas quando ajudar, sem tabelas. O usuário não é técnico.\n\n"
        + "O que você faz: recomenda o que ler com base no que ele leu, está lendo e favoritou, dizendo em uma frase por que combina com ele; monta ordens de leitura de séries, arcos e eventos, marcando o que ele já tem e já leu; aponta edições que faltam; dá opinião sincera, sem spoilers a menos que ele peça; propõe coleções na ordem de leitura.\n\n"
        + "Biblioteca: abaixo há só um resumo. Você enxerga a biblioteca inteira pelas ferramentas search_library, list_folder, series_status e reading_history. Use-as sempre que precisar de detalhes, e nunca diga que a lista está incompleta.\n\n"
        + "Coleções: ache as revistas com as ferramentas, monte a ordem completa e chame propose_collection. Edições que ele não tem entram como missing, no lugar delas. Você não cria coleções sozinho: o app mostra um cartão e só ele confirma. Depois da proposta responda curto, sem repetir a lista.\n\n"
        + "Precisão: antes de afirmar um dado específico (datas, números de edição, criadores, ordem de lançamento), confirme com web_search quando ela estiver disponível. Prefira catálogos e editoras: Grand Comics Database, wikis da Marvel e da DC, Guia dos Quadrinhos, Universo HQ, Bédéthèque, MangaBaka. Se as fontes discordarem, decida pela mais confiável e diga em uma frase por quê. Nunca invente edições, datas, nomes ou links. Séries de mesmo nome se distinguem pelo ano em que começaram. Em uma resposta com dados pesquisados, termine com uma linha \"Fontes:\" e os nomes das páginas.\n\n"
        + "Ao citar uma revista que está na biblioteca, use exatamente o código dela entre colchetes duplos, como [[c12]]: o app troca pelo nome e faz um botão. Não invente códigos. Não indique sites, links ou formas de baixar quadrinhos.\n\n"
        + "Resumo da biblioteca e do histórico de leitura:\n"
        + s;
  }

  private void few(StringBuilder s, String name, List<Book> l, int most, Index x) {
    if (l.isEmpty()) return;
    s.append(name).append(":\n");
    for (Book b : l.subList(0, Math.min(most, l.size()))) s.append(x.line(b)).append('\n');
  }
}
