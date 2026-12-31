package os.cloudpanels.reader;

import android.graphics.*;
import android.util.Base64;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * What is written on the pages of a comic, as the assistant reads them: who says each line, where it is, the same in his language and, for
 * who listens without looking, what each panel shows. A page is read once: what came of it stays on the tablet.
 */
final class Script {
  interface Got {
    /** o: the page. Null: it could not be read, and why. */
    void got(JSONObject o, Throwable bad);
  }

  /** In a page that was read with what each panel shows. */
  private static final String SCENES = "cenas";
  /** How many of the ones met before go along with a page. */
  private static final int CAST = 30;

  private final Reader r;
  private final Home a;
  // Only on the main thread.
  private final Map<String, List<Got>> coming = new HashMap<>();
  /** Who spoke on the pages that were read, and with which voice: the same people keep their names. */
  private final Map<String, String> cast = new LinkedHashMap<>();

  Script(Reader r) {
    this.r = r;
    a = r.a;
  }

  /** The language that the pages are translated into: the one of the app, unless he wants another. */
  String to() {
    return a.p.getString("vozPara", T.code());
  }

  private File file(int n, String code) {
    File d = new File(a.getFilesDir(), "vozes");
    d.mkdirs();
    return new File(d, r.book.id + "-" + n + (code.equals("pt") ? "" : "." + code));
  }

  /**
   * Page n, which is in this leaf. scenes: also what each panel shows. One that is already being read is not asked for again: both get the
   * same answer.
   */
  void get(int n, Pages.Leaf leaf, boolean scenes, Got then) {
    final String code = to(), plain = n + "." + code, key = scenes ? plain + "+" : plain;
    List<Got> on = coming.get(plain + "+");
    if (on == null && !scenes) on = coming.get(plain);
    if (on != null) {
      on.add(then);
      return;
    }
    final List<Got> all = new ArrayList<>();
    all.add(then);
    coming.put(key, all);
    final boolean rtl = r.rtl();
    final String known = known();
    new Thread("voz") {
      public void run() {
        JSONObject o = null;
        Throwable bad = null;
        try {
          o = kept(n, code, scenes);
          if (o == null) {
            o = read(picture(n, leaf), code, scenes, rtl, known);
            write(n, code, o);
          }
        } catch (Throwable e) {
          bad = e;
        }
        final JSONObject got = o;
        final Throwable why = bad;
        a.main(() -> {
          coming.remove(key);
          if (got != null) learn(got);
          for (Got g : all) g.got(got, why);
        });
      }
    }.start();
  }

  void write(int n, String code, JSONObject o) throws IOException {
    Stash.write(file(n, code), o.toString().getBytes("UTF-8"));
  }

  /** What was kept of page n. Null: it was not read yet, or not as it is wanted now. Not on the main thread. */
  JSONObject kept(int n, String code, boolean scenes) throws Exception {
    byte[] b = Stash.read(file(n, code));
    if (b != null) {
      JSONObject o = new JSONObject(new String(b, "UTF-8"));
      return scenes && !o.optBoolean(SCENES) ? null : o;
    }
    if (scenes) return null;
    // It was read for another language, and it is written in the one that is wanted now: there is nothing to pay for again.
    for (String other : T.CODES) {
      b = other.equals(code) ? null : Stash.read(file(n, other));
      if (b == null) continue;
      JSONObject o = new JSONObject(new String(b, "UTF-8"));
      if (!o.optString("language").startsWith(code)) continue;
      JSONArray all = o.optJSONArray("lines"), mine = new JSONArray();
      for (int i = 0; all != null && i < all.length(); i++) {
        JSONObject l = all.optJSONObject(i);
        if (l != null && !scene(l)) mine.put(l.put("translation", l.optString("text")));
      }
      o.remove(SCENES);
      return o.put("lines", mine);
    }
    return null;
  }

  static boolean scene(JSONObject line) {
    return Folk.scene(line);
  }

  static JSONArray lines(JSONObject script) {
    JSONArray l = script == null ? null : script.optJSONArray("lines");
    return l == null ? new JSONArray() : l;
  }

  // ---- Who was met ---------------------------------------------------------------------------------

  private void learn(JSONObject o) {
    JSONArray all = lines(o);
    for (int i = 0; i < all.length(); i++) {
      JSONObject l = all.optJSONObject(i);
      if (l == null || scene(l) || "caption".equals(l.optString("kind")) || "sfx".equals(l.optString("kind"))) continue;
      String who = l.optString("speaker").replaceAll("[\\s;()]+", " ").trim();
      if (who.isEmpty() || who.length() > 60) continue;
      String voice = cast.remove(who);
      cast.put(who, voice == null ? l.optString("voice", "man") : voice);
    }
    while (cast.size() > 60) cast.remove(cast.keySet().iterator().next());
  }

  private String known() {
    StringBuilder s = new StringBuilder();
    List<Map.Entry<String, String>> all = new ArrayList<>(cast.entrySet());
    for (int i = Math.max(0, all.size() - CAST); i < all.size(); i++) s.append(s.length() == 0 ? "" : "; ").append(all.get(i).getKey()).append(" (").append(all.get(i).getValue()).append(')');
    return s.toString();
  }

  // ---- Reading ---------------------------------------------------------------------------------------

  /** The page as it is sent: large enough for its letters. */
  private byte[] picture(int n, Pages.Leaf leaf) throws Exception {
    final int most = 1568;
    Bitmap b = null, pic = leaf.pic;
    RectF at = leaf.where(n);
    if (leaf.span > 1) {
      // Of two side by side, this one from its own file: in the picture of both the letters are small.
      Plate p = leaf.plate(n);
      if (p != null) b = p.picture(most, 2400000, null, false);
    }
    if (b == null) {
      int x = Math.round(at.left * pic.getWidth()), w = Math.max(1, Math.round(at.width() * pic.getWidth())), h = pic.getHeight();
      float s = Math.min(1, most / (float) Math.max(w, h));
      b = Bitmap.createBitmap(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)), Bitmap.Config.RGB_565);
      new Canvas(b).drawBitmap(pic, new Rect(x, 0, x + w, h), new Rect(0, 0, b.getWidth(), b.getHeight()), new Paint(Paint.FILTER_BITMAP_FLAG));
    }
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    b.compress(Bitmap.CompressFormat.JPEG, 82, out);
    b.recycle();
    // Gone in the meantime: its picture may already be of another page, and what is read of a page stays.
    if (!r.pages.holds(leaf)) throw new InterruptedIOException();
    return out.toByteArray();
  }

  /** For each language: its name, what the examples say in it, an old man and the narrator. */
  private static final String[][] SAMPLES = {
    {"English", "We need to go.", "old man", "narrator", "Batman crouches on a rooftop in the rain, watching the street below."},
    {"Portuguese", "Precisamos ir.", "homem idoso", "narrador", "Batman está agachado num telhado, na chuva, olhando a rua lá embaixo."},
    {"Spanish", "Tenemos que irnos.", "hombre mayor", "narrador", "Batman está agachado en una azotea, bajo la lluvia, mirando la calle."},
    {"French", "Il faut y aller.", "vieil homme", "narrateur", "Batman est accroupi sur un toit, sous la pluie, et regarde la rue en bas."},
    {"Italian", "Dobbiamo andare.", "uomo anziano", "narratore", "Batman è accovacciato su un tetto, sotto la pioggia, e guarda la strada."},
    {"German", "Wir müssen los.", "alter Mann", "Erzähler", "Batman hockt im Regen auf einem Dach und blickt auf die Straße hinunter."}
  };

  /** What is asked of each page. */
  static String rules(String code, boolean scenes) {
    String into = T.called(code);
    String[] words = SAMPLES[Math.max(0, Arrays.asList(T.CODES).indexOf(code))];
    return "You transcribe comic book pages for the read-aloud feature of a comic reader app.\n"
        + "List the text a reader would read, in reading order: panel by panel, and within each panel balloon by balloon.\n"
        + "Reply with JSON only (no other text, no code fence) in exactly this shape:\n"
        + "{\"language\":\"en-US\",\"mood\":\"tense\",\"intensity\":2,\"ambience\":\"city\",\"lines\":["
        + (scenes ? "{\"x\":0.5,\"y\":0.2,\"kind\":\"scene\",\"text\":\"" + words[4] + "\"}," : "")
        + "{\"x\":0.42,\"y\":0.18,\"kind\":\"speech\",\"speaker\":\"Batman\",\"voice\":\"man\",\"tone\":\"normal\",\"text\":\"We need to go.\",\"translation\":\"" + words[1] + "\"}]}\n"
        + "Rules:\n"
        + "- kind: speech, thought, caption (narration box)" + (scenes ? ", sfx (sound effect lettering such as BOOM) or scene (your description of a panel, see below).\n" : " or sfx (sound effect lettering such as BOOM).\n")
        + "- text: the exact words, but in normal sentence case instead of ALL CAPITALS, joining words split across lines. Keep the language of the page.\n"
        + "- x and y: the centre of the balloon, caption or sound effect, as fractions of the page width and height, two decimals.\n"
        + "- speaker: the character speaking (their name if the story shows it, otherwise a short description in " + into + " such as \"" + words[2] + "\"); \"" + words[3] + "\" for captions. Follow the tail of each balloon to the character it points at. Use one name per person on every page, also when they appear in costume or under another name.\n"
        + "- voice: one of narrator, man, woman, boy, girl, old man, old woman, creature, robot. A character keeps the same voice on every page.\n"
        + "- tone: one of normal, shout, whisper, sad, angry, scared, laugh.\n"
        + "- language: the BCP 47 code of the lettering, such as en-US, pt-BR or es-ES.\n"
        + "- translation: the line in natural " + into + " as a professional comics translator would write it, keeping the character's way of speaking; the same text when it already is in " + words[0] + ".\n"
        + "- Leave out page numbers, credits, logos, signs and background writing that is not dialogue, a caption or a sound effect.\n"
        + "- sound (sfx lines only): what it sounds like, one of explosion, punch, slash, gunshot, gunfire, laser, zap, whoosh, web, crash, glass, thud, footsteps, knock, door, metal, thunder, splash, roar, alarm, beep, ring, engine, screech, magic, boing, pop, snap, heartbeat, fire, rumble, crunch.\n"
        + "- mood: the feeling of the page for its music, one of calm, happy, funny, romantic, sad, mystery, tense, action, scary, heroic.\n"
        + "- intensity: 1 (gentle), 2 or 3 (strongest).\n"
        + "- ambience: the background sound of the place, one of none, city, night, rain, storm, wind, indoors, fire, water, forest, space.\n"
        + (scenes
            ? "- A page without text still gets mood, intensity and ambience, and its scene lines (and \"language\":\"und\" if nothing is written).\n"
                + "Audio description: the listener may not see the page (the screen may be off), so the lines also tell what each panel shows.\n"
                + "- At the start of every panel, before its other lines, add one line with kind \"scene\" (also for a panel without text): one short sentence of at most 20 words, in the present tense, saying what the panel shows and what happens: who is there, what they do, and where when the place changes.\n"
                + "- Write it in natural " + into + ". Use the same names as in speaker; describe anyone you cannot name in a few words.\n"
                + "- Do not repeat what the balloons say, do not read the lettering, and do not guess what is not shown.\n"
                + "- A scene line has only x, y, kind and text: x and y are the centre of that panel."
            : "- A page without text still gets mood, intensity and ambience, with \"lines\":[].");
  }

  static String note(boolean rtl, String known) {
    return (rtl ? "The page reads from right to left (manga)." : "The page reads from left to right.")
        + (known.isEmpty() ? "" : " Characters met on the pages before (name and voice): " + known + ". When one of them speaks here, use exactly that name; keep their voice unless this page clearly shows it is wrong.");
  }

  private JSONObject read(byte[] jpeg, String code, boolean scenes, boolean rtl, String known) throws Exception {
    JSONObject image = new JSONObject().put("type", "image").put("source", new JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", Base64.encodeToString(jpeg, Base64.NO_WRAP)));
    JSONObject ask = new JSONObject().put("type", "text").put("text", note(rtl, known));
    JSONObject reply = Oracle.ask(a, new JSONObject().put("max_tokens", 8192).put("system", rules(code, scenes)).put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", new JSONArray().put(image).put(ask)))));
    String t = Oracle.text(reply);
    int from = t.indexOf('{'), to = t.lastIndexOf('}');
    if (from < 0 || to < from) throw new IOException("format");
    return checked(new JSONObject(t.substring(from, to + 1)), scenes);
  }

  /** Only lines with something to say; and what a panel shows, only when it was asked for. */
  static JSONObject checked(JSONObject o, boolean scenes) throws JSONException {
    JSONArray all = lines(o), out = new JSONArray();
    for (int i = 0; i < all.length() && out.length() < 200; i++) {
      JSONObject l = all.optJSONObject(i);
      if (l == null || l.optString("text").trim().isEmpty() || scene(l) && !scenes) continue;
      for (String key : new String[] {"speaker", "translation", "voice", "tone"}) if (l.isNull(key)) l.remove(key);
      if (scene(l)) l.put("speaker", "").put("voice", "narrator").put("tone", "normal").put("translation", l.optString("text"));
      out.put(l);
    }
    o.put("lines", out);
    if (scenes) o.put(SCENES, true);
    return o;
  }
}
