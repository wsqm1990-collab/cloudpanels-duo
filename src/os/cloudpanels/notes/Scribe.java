package os.cloudpanels.notes;

import android.content.*;
import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.T;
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
      T.s("Transcribe what is handwritten in this image, in the language it was written in. Keep the lines, the lists and the order. Do not correct the meaning or add anything. An illegible word becomes [?]. If there is nothing written, answer [vazio]. Answer with the text only.");

  private static String dates(int day, boolean hours) {
    int now = Days.today();
    return T.s("This image shows what a person wrote by hand in their planner. Today is {0}, {1}. The open page is for {2}.{3}\n\nAnswer only with a JSON object, nothing else:\n{{\"texto\":\"\",\"itens\":[{{\"titulo\":\"\",\"dia\":\"YYYY-MM-DD\",\"hora\":\"HH:MM\",\"ate\":\"\",\"repete\":\"\",\"nota\":\"\",\"tarefa\":false}]}\n\ntexto: everything they wrote, as written, in the same language and with the same lines. Do not correct the meaning or add anything. An illegible word becomes [?].\nitens: each thing that belongs to a day, in order: appointment, birthday, bill to pay, something to do. A plain thought or note is not an item; if there is none, leave the list empty.\ntitulo: short, without the day or the time, starting with a capital letter, in the language they wrote in.\ndia: the day they mean, counted from today (\"tomorrow\", \"Friday\", \"the 12th\"). A weekday or a day of the month with nothing else is the next one to come. If they did not mention a day, leave it empty.\nhora: only if they said it. \"3 in the afternoon\" is 15:00, \"noon\" is 12:00. If they did not say it, leave it empty.\nate: the time it ends, only if they said it.\nrepete: one of these four words, exactly as written here: dia (every day), semana (every week), mes (every month) or ano (every year), only if it is something that repeats; a birthday is ano. Otherwise, empty.\nnota: address, phone or another detail that does not fit in the title. If there is none, empty.\ntarefa: true for something to do; false for an appointment or a date.", named(now), Days.hour(Days.now()), named(day), hours ? T.s(" The hours printed on the left count: what is written on the line of an hour belongs to that hour. What is printed on the page is not part of what they wrote.") : "");
  }

  private static String named(int d) {
    return Days.whole(d) + " (" + iso(d) + ")";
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
