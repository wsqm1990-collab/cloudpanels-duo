package os.cloudpanels.reader;

import java.io.*;
import java.util.*;
import org.json.*;

/** Responde, uma linha por pedido, o que as partes de "Quem é este?" fazem sem Android: nomes, artigos, balões e a busca na biblioteca. */
public final class Quem {
  private static List<String> textos(JSONArray l) {
    List<String> out = new ArrayList<>();
    for (int i = 0; l != null && i < l.length(); i++) out.add(l.optString(i));
    return out;
  }

  static Object responde(JSONObject q) throws Exception {
    switch (q.getString("a")) {
      case "dobra":
        return Wiki.fold(q.getString("t"));
      case "trechos": {
        JSONObject x = q.getJSONObject("artigo");
        Wiki.Article a = new Wiki.Article(x.getString("title"), x.optString("section"), x.getString("text"), "");
        List<String> sobre = textos(q.optJSONArray("about"));
        return new JSONObject().put("start", Wiki.stretches(a, true, sobre, q.optString("name"), q.optString("series"), q.optInt("year"), q.optInt("limite", 5000)))
            .put("past", Wiki.stretches(a, false, sobre, q.optString("name"), q.optString("series"), q.optInt("year"), q.optInt("limite", 9000)))
            .put("fala", Wiki.mentions(a, q.optString("name"), q.optString("series"), q.optInt("year"), q.optInt("limite", 4000)));
      }
      case "sobre": {
        JSONObject net = q.getJSONObject("rede");
        List<String> pedidos = Collections.synchronizedList(new ArrayList<String>());
        Wiki w = new Wiki(u -> {
          String k = java.net.URLDecoder.decode(u.substring(u.indexOf("&formatversion=2") + 16), "UTF-8");
          pedidos.add(k);
          for (Iterator<String> i = net.keys(); i.hasNext(); ) {
            String key = i.next();
            if (k.endsWith("=" + key)) return net.getJSONObject(key);
          }
          return new JSONObject("{\"query\":{\"pages\":[{\"missing\":true}],\"search\":[]}}");
        });
        List<Wiki.Name> gente = new ArrayList<>();
        JSONArray p = q.optJSONArray("people");
        for (int i = 0; p != null && i < p.length(); i++) gente.add(new Wiki.Name(p.getJSONObject(i).getString("who"), p.getJSONObject(i).optString("wiki")));
        JSONObject n = q.getJSONObject("nome");
        Wiki.About a = w.about(new Wiki.Name(n.getString("who"), n.optString("wiki")), gente, textos(q.optJSONArray("about")), q.optString("series"), q.optInt("year"), 5000);
        JSONArray fala = new JSONArray();
        if (a != null) for (String[] f : a.people) fala.put(new JSONObject().put("name", f[0]).put("text", f[1]));
        Collections.sort(pedidos);
        return new JSONObject().put("title", a == null ? "nada" : a.title).put("start", a == null ? "" : a.start).put("past", a == null ? "" : a.past).put("people", fala).put("pedidos", new JSONArray(pedidos));
      }
      case "nomes": {
        JSONArray lines = q.getJSONArray("lines");
        JSONObject n = Folk.names(q.getString("resposta"), lines);
        List<Integer> t = new ArrayList<>();
        for (int i = 0; i < q.getJSONArray("tocadas").length(); i++) t.add(q.getJSONArray("tocadas").getInt(i));
        return new JSONObject().put("todos", n).put("aqui", new JSONArray(Folk.in(n, lines, t))).put("gente", new JSONArray(Folk.on(n, lines, t)));
      }
      case "certos":
        return Folk.sure(q.getString("t"), q.getString("fontes"));
      case "ficha": {
        JSONObject s = Folk.started(q.optJSONObject("in")), p = Folk.passed(q.optJSONObject("in"), q.optString("fontes"));
        return new JSONObject().put("comeco", s).put("passado", p);
      }
      case "mais": {
        JSONObject m = Folk.more(q.optJSONObject("in"), q.optBoolean("segredo"));
        return m == null ? "nada" : m;
      }
      case "linhas": {
        List<double[]> l = new ArrayList<>();
        JSONArray a = q.getJSONArray("lines"), b = q.getJSONArray("balloons");
        for (int i = 0; i < a.length(); i++) {
          JSONObject x = a.getJSONObject(i);
          l.add(Folk.spoken(x) || "caption".equals(x.optString("kind")) ? new double[] {x.optDouble("x", 0), x.optDouble("y", 0)} : null);
        }
        List<Match.Spot> f = new ArrayList<>();
        for (int i = 0; i < b.length(); i++) {
          JSONObject x = b.getJSONObject(i), t = x.getJSONObject("text");
          f.add(new Match.Spot(x.optDouble("x", 0), x.optDouble("y", 0), x.optDouble("width", 0), x.optDouble("height", 0), t.optDouble("x", 0) + t.optDouble("width", 0) / 2, t.optDouble("y", 0) + t.optDouble("height", 0) / 2, x.optDouble("letter", 0)));
        }
        JSONArray dono = new JSONArray();
        for (int i : Match.owners(l, f, q.optDouble("alto", 1.5))) dono.put(i);
        return new JSONObject().put("donos", dono).put("aqui", new JSONArray(Match.at(l, f, q.optDouble("x", 0), q.optDouble("y", 0), q.optDouble("alto", 1.5))));
      }
      case "achar": {
        List<Stories.Entry> l = new ArrayList<>();
        JSONArray a = q.getJSONArray("entries"), r = new JSONArray(), h = q.getJSONArray("stories");
        for (int i = 0; i < a.length(); i++) {
          JSONObject x = a.getJSONObject(i);
          l.add(new Stories.Entry(x.getString("id"), x.optString("title"), x.optString("series"), x.optString("issue"), x.optString("year"), x.optString("name"), x.optString("folder")));
        }
        Stories s = new Stories(l);
        for (int i = 0; i < h.length(); i++) {
          Stories.Found f = s.find(h.getJSONObject(i), q.optString("lendo"));
          r.put(f.id != null ? f.id : f.absent ? "nao tem" : "?");
        }
        return r;
      }
    }
    return volume(q);
  }

  /** O mapa de um volume grande, e a dica com as páginas. */
  private static Object volume(JSONObject q) throws Exception {
    switch (q.getString("a")) {
      case "capitulos": {
        List<Map.Entry<Integer, String>> m = new ArrayList<>();
        JSONArray b = q.optJSONArray("bookmarks");
        for (int i = 0; b != null && i < b.length(); i++) m.add(new AbstractMap.SimpleEntry<>(b.getJSONObject(i).getInt("page"), b.getJSONObject(i).optString("label")));
        return partes(Tome.chapters(textos(q.getJSONArray("names")), m));
      }
      case "marcas": {
        JSONArray r = new JSONArray();
        for (Map.Entry<Integer, String> e : Tome.marks(q.getString("xml"))) r.put(e.getKey() + "=" + e.getValue());
        return r;
      }
      case "comecos":
        return partes(Tome.starts(q.getString("t"), q.optInt("from", 1), q.optInt("to", 100000)));
      case "mapa": {
        List<Tome.Piece> l = Tome.starts(q.getString("t"), 1, 100000), some = new ArrayList<>(), out = new ArrayList<>();
        for (Tome.Piece p : l) if (p.kind.equals("issue")) some.add(p);
        Tome.nearer(q.getString("perto"), some);
        for (Tome.Piece p : l) if (!p.kind.equals("none")) out.add(p);
        Tome t = Tome.of(Tome.of(out, q.getInt("paginas"), false).json());
        JSONArray r = new JSONArray();
        if (t != null) for (Tome.Piece p : t.pieces) r.put(p.from + "-" + p.to + " " + p.kind + " " + p.label);
        return r;
      }
      case "dica": {
        JSONObject t = Tome.tip(q.optJSONObject("in"), q.optInt("paginas", 100000));
        return t == null ? "nada" : t;
      }
      case "texto": {
        Tome t = Tome.of(Tome.starts(q.getString("t"), 1, 1000), q.getInt("paginas"), false);
        return t.text("Volume") + "|" + (t.at(q.getInt("em")) == null ? "-" : t.at(q.getInt("em")).label);
      }
    }
    return "?";
  }

  private static JSONArray partes(List<Tome.Piece> l) {
    JSONArray r = new JSONArray();
    for (Tome.Piece p : l) r.put(p.from + " " + p.kind + " " + p.label);
    return r;
  }

  /** Duas respostas iguais, sem olhar a ordem dos nomes. */
  private static boolean igual(Object a, Object b) throws Exception {
    if (a instanceof JSONObject && b instanceof JSONObject) {
      JSONObject x = (JSONObject) a, y = (JSONObject) b;
      Set<String> nomes = new TreeSet<>();
      for (JSONObject o : new JSONObject[] {x, y}) for (Iterator<String> i = o.keys(); i.hasNext(); ) nomes.add(i.next());
      for (String n : nomes) if (x.isNull(n) != y.isNull(n) || !x.isNull(n) && !igual(x.get(n), y.get(n))) return false;
      return true;
    }
    if (a instanceof JSONArray && b instanceof JSONArray) {
      JSONArray x = (JSONArray) a, y = (JSONArray) b;
      if (x.length() != y.length()) return false;
      for (int i = 0; i < x.length(); i++) if (!igual(x.opt(i), y.opt(i))) return false;
      return true;
    }
    return a instanceof Number && b instanceof Number ? ((Number) a).doubleValue() == ((Number) b).doubleValue() : String.valueOf(a).equals(String.valueOf(b));
  }

  /** Sem argumentos, responde ao que chega. Com um arquivo de casos, confere cada um: o pedido e a resposta certa. */
  public static void main(String[] a) throws Exception {
    BufferedReader in = new BufferedReader(new InputStreamReader(a.length > 0 ? new FileInputStream(a[0]) : System.in, "UTF-8"));
    PrintStream out = new PrintStream(System.out, true, "UTF-8");
    int certos = 0, ruins = 0;
    for (String l; (l = in.readLine()) != null; ) {
      JSONObject q = new JSONObject(l);
      if (a.length > 0) {
        Object certo = q.get("r"), veio = new JSONObject(new JSONObject().put("r", responde(q.getJSONObject("q"))).toString()).get("r");
        if (igual(certo, veio)) certos++;
        else if (ruins++ < 5) out.println("DIFERENTE " + q.getJSONObject("q").getString("a") + "\n  era  " + certo + "\n  veio " + veio);
        continue;
      }
      Object r;
      try {
        r = responde(q);
      } catch (Exception e) {
        r = "erro " + e.getMessage();
      }
      out.println(new JSONObject().put("r", r));
    }
    if (a.length == 0) return;
    out.println("nomes, cartões e volumes: " + certos + " casos certos" + (ruins > 0 ? ", " + ruins + " diferentes" : ""));
    if (ruins > 0) System.exit(1);
  }
}
