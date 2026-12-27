package os.cloudpanels.notes;

import android.content.*;
import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.reader.Oracle;

/**
 * Turns what was written by hand into typed words, with his own key of the AI. Only the writing he asks for goes there, as a
 * picture. When it is for the agenda, the day and the hour come apart from the words.
 */
final class Scribe {
  /** What was read. */
  static final class Read {
    /** As it was written, line by line. */
    String text = "";
    /** What in it is for a day. */
    final List<Store.Item> items = new ArrayList<>();
  }

  private Scribe() {}

  static boolean on(Context c) {
    return Oracle.on(c);
  }

  // ---- The picture ------------------------------------------------------------------------------------

  /** Only the strokes, black on white, with nothing around them: the smaller, the faster and the cheaper. */
  static Bitmap picture(List<Page.Mark> marks) {
    RectF r = null;
    for (Page.Mark m : marks) if (m.kind != Page.MARKER) if (r == null) r = new RectF(m.box); else r.union(m.box);
    if (r == null) return null;
    r.inset(-26, -26);
    float s = Math.min(2, Math.min(1180 / r.width(), 1180 / r.height()));
    Bitmap b = Bitmap.createBitmap(Math.max(64, Math.round(r.width() * s)), Math.max(64, Math.round(r.height() * s)), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    c.drawColor(Color.WHITE);
    c.scale(s, s);
    c.translate(-r.left, -r.top);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setColor(0xff101010);
    for (Page.Mark m : marks) {
      if (m.kind == Page.MARKER) continue;
      p.setStrokeWidth(Math.max(2.4f / s, Math.min(m.size, 7) * .8f));
      c.drawPath(way(m.p), p);
    }
    return b;
  }

  /** The way of the pen, without its corners. */
  static Path way(float[] p) {
    Path q = new Path();
    q.moveTo(p[0], p[1]);
    for (int i = 4; i < p.length; i += 4) q.quadTo(p[i - 4], p[i - 3], (p[i - 4] + p[i]) / 2, (p[i - 3] + p[i + 1]) / 2);
    q.lineTo(p[p.length - 4] + .1f, p[p.length - 3]);
    return q;
  }

  // ---- Asking --------------------------------------------------------------------------------------------

  /** Not on the main thread. day: the page of the agenda that is open; below zero: only the words are wanted. hours: the picture has the hours of the day printed on it. */
  static Read read(Context c, Bitmap b, int day, boolean hours) throws Exception {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    b.compress(hours ? Bitmap.CompressFormat.JPEG : Bitmap.CompressFormat.PNG, 84, o);
    JSONArray in = new JSONArray()
        .put(new JSONObject().put("type", "image").put("source", new JSONObject().put("type", "base64").put("media_type", hours ? "image/jpeg" : "image/png").put("data", Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP))))
        .put(new JSONObject().put("type", "text").put("text", day < 0 ? WORDS : dates(day, hours)));
    JSONObject r = Oracle.ask(c, new JSONObject().put("max_tokens", 3000).put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", in))));
    String said = Oracle.text(r).trim();
    Read out = new Read();
    if (day < 0) out.text = "[vazio]".equals(said) ? "" : said;
    else parse(out, said, day);
    return out;
  }

  private static final String WORDS =
      "Transcreva o que está escrito à mão nesta imagem, no idioma em que foi escrito. Mantenha as linhas, as listas e a ordem. "
          + "Não corrija o sentido nem acrescente nada. Uma palavra ilegível vira [?]. Se não houver nada escrito, responda [vazio]. Responda só com o texto.";

  private static String dates(int day, boolean hours) {
    int now = Days.today();
    return "Esta imagem tem o que uma pessoa escreveu à mão na agenda dela. Hoje é " + named(now) + ", " + Days.hour(Days.now()) + ". A folha aberta é a de " + named(day) + "."
        + (hours ? " As horas impressas à esquerda contam: o que está escrito na linha de uma hora é daquela hora. O que está impresso na folha não faz parte do que ela escreveu." : "")
        + "\n\nResponda só com um JSON, sem mais nada:\n"
        + "{\"texto\":\"\",\"itens\":[{\"titulo\":\"\",\"dia\":\"AAAA-MM-DD\",\"hora\":\"HH:MM\",\"ate\":\"\",\"repete\":\"\",\"nota\":\"\",\"tarefa\":false}]}\n\n"
        + "texto: tudo o que ela escreveu, como está escrito, com as mesmas linhas. Não corrija o sentido nem acrescente nada. Uma palavra ilegível vira [?].\n"
        + "itens: cada coisa que é para um dia, na ordem: compromisso, aniversário, conta a pagar, algo a fazer. O que é só pensamento ou anotação não é item; se não houver nenhum, a lista fica vazia.\n"
        + "titulo: curto, sem o dia nem a hora, começando com maiúscula.\n"
        + "dia: o dia de que ela fala, contado a partir de hoje (\"amanhã\", \"sexta\", \"dia 12\"). Um dia da semana ou do mês sem mais nada é o próximo que vier. Se ela não falou de dia, deixe vazio.\n"
        + "hora: só se ela disse. \"3 da tarde\" é 15:00, \"meio-dia\" é 12:00. Se não disse, deixe vazio.\n"
        + "ate: a hora em que termina, só se ela disse.\n"
        + "repete: dia, semana, mes ou ano, só se é algo que se repete; aniversário é ano. Se não, vazio.\n"
        + "nota: endereço, telefone ou outro detalhe que não cabe no título. Se não há, vazio.\n"
        + "tarefa: true para algo a fazer; false para um compromisso ou uma data.";
  }

  private static String named(int d) {
    return Days.whole(d) + " de " + Days.date(d)[0] + " (" + iso(d) + ")";
  }

  private static String iso(int d) {
    int[] x = Days.date(d);
    return String.format(Locale.US, "%04d-%02d-%02d", x[0], x[1], x[2]);
  }

  // ---- What came back ---------------------------------------------------------------------------------------

  /** Whatever is not as it was asked for is left out: at worst, only the words stay. */
  static void parse(Read out, String said, int day) {
    int a = said.indexOf('{'), z = said.lastIndexOf('}');
    JSONObject o;
    try {
      o = new JSONObject(said.substring(a, z + 1));
    } catch (JSONException | IndexOutOfBoundsException e) {
      out.text = said.replaceAll("^```\\w*|```$", "").trim();
      return;
    }
    out.text = o.optString("texto").trim();
    JSONArray all = o.optJSONArray("itens");
    for (int i = 0; all != null && i < Math.min(40, all.length()); i++) {
      JSONObject q = all.optJSONObject(i);
      if (q == null) continue;
      Store.Item it = new Store.Item();
      it.title = cut(q.optString("titulo"), 140);
      if (it.title.isEmpty()) continue;
      it.day = date(q.optString("dia"), day);
      it.from = minute(q.optString("hora"));
      it.to = it.from < 0 ? -1 : minute(q.optString("ate"));
      if (it.from >= 0 && it.to <= it.from) it.to = Math.min(1439, it.from + 60);
      it.note = cut(q.optString("nota"), 2000);
      it.task = q.optBoolean("tarefa");
      String r = q.optString("repete").toLowerCase(Locale.US);
      it.repeat = r.startsWith("dia") ? Store.DAILY : r.startsWith("sem") ? Store.WEEKLY : r.startsWith("m") ? Store.MONTHLY : r.startsWith("a") ? Store.YEARLY : Store.ONCE;
      out.items.add(it);
    }
    if (out.text.isEmpty()) {
      StringBuilder s = new StringBuilder();
      for (Store.Item i : out.items) s.append(s.length() == 0 ? "" : "\n").append(i.title);
      out.text = s.toString();
    }
  }

  private static String cut(String s, int most) {
    s = "null".equals(s) ? "" : s.trim();
    return s.length() > most ? s.substring(0, most) : s;
  }

  static int date(String s, int other) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})-(\\d{1,2})-(\\d{1,2})").matcher(s);
    if (!m.find()) return other;
    int y = Integer.parseInt(m.group(1)), n = Integer.parseInt(m.group(2)), d = Integer.parseInt(m.group(3));
    if (y < 1990 || y > 2100 || n < 1 || n > 12 || d < 1 || d > Days.month(y, n)) return other;
    return Days.of(y, n, d);
  }

  static int minute(String s) {
    java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2})\\s*[:hH]\\s*(\\d{2})?").matcher(s);
    if (!m.find()) return -1;
    int h = Integer.parseInt(m.group(1)), n = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
    return h > 23 || n > 59 ? -1 : h * 60 + n;
  }

  // ---- From one screen to another -------------------------------------------------------------------------------

  static Intent put(Intent i, Read r) {
    JSONArray all = new JSONArray();
    try {
      for (Store.Item x : r.items) all.put(x.write());
    } catch (JSONException e) {
      all = new JSONArray();
    }
    return i.putExtra("texto", r.text).putExtra("itens", all.toString());
  }

  static Read take(Intent i) {
    Read r = new Read();
    String s = i.getStringExtra("texto");
    if (s != null) r.text = s;
    try {
      JSONArray all = new JSONArray(String.valueOf(i.getStringExtra("itens")));
      for (int n = 0; n < all.length(); n++) r.items.add(Store.Item.read(all.getJSONObject(n)));
    } catch (JSONException e) {
      r.items.clear();
    }
    return r;
  }
}
