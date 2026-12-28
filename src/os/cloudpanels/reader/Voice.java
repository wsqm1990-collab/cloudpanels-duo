package os.cloudpanels.reader;

import android.graphics.*;
import android.speech.tts.*;
import android.util.Base64;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/**
 * The balloons of a page read out loud by the tablet's own voice, and in Portuguese. The assistant
 * reads each page once; what it said is kept, so the same page never costs twice.
 */
final class Voice {
  private final Reader r;
  private final Home a;
  private final Kit k;
  private LinearLayout panel, list;
  private ScrollView scroll;
  private ImageView play;
  private TextView state;
  private TextToSpeech speech;
  private boolean ready, playing, closed;
  private int page = -1, line = -1, ticket;
  private JSONObject script;
  private JSONArray lines = new JSONArray();
  private final Set<Integer> asked = new HashSet<>();

  Voice(Reader r) {
    this.r = r;
    a = r.a;
    k = a.k;
  }

  void open() {
    if (r.voice != null) return;
    if (!Oracle.on(a)) {
      Kit.Sheet s = k.sheet(T.s("Listen and translate"));
      s.say(T.s("The assistant reads the balloons on the page, translates them into your language and the tablet speaks them aloud. For that it needs your AI key, the same one from CloudPanels on the iPad."));
      s.go(T.s("Connect the assistant"), "assistant", Kit.MAIN, () -> {
        a.leaveReader();
        a.hall.go(Hall.ASSISTANT);
      });
      s.show();
      return;
    }
    r.voice = this;
    r.bars(false);
    build();
    speech = new TextToSpeech(a.getApplicationContext(), status -> a.main(() -> {
      ready = status == TextToSpeech.SUCCESS;
      if (ready) listen();
      buttons();
    }));
    if (!r.sides()) page(); // Otherwise the page comes again alone, and then it is read.
  }

  private boolean into() {
    return a.p.getBoolean("traduz", true);
  }

  /** The language that the pages are translated into: the one of the app, unless he wants another. */
  private String to() {
    return a.p.getString("vozPara", T.code());
  }

  /** As it is called in the language of the app. */
  private static String called(String code) {
    return new Locale(code).getDisplayLanguage(T.locale);
  }

  private void aim() {
    k.choose(T.s("Translate into"), Arrays.asList(T.NAMES), Arrays.asList(T.CODES).indexOf(to()), n -> {
      if (T.CODES[n].equals(to())) return;
      a.p.edit().putString("vozPara", T.CODES[n]).putBoolean("traduz", true).apply();
      asked.clear();
      quiet();
      build();
      this.page = -1;
      page();
    });
  }

  private void build() {
    if (panel != null) r.frame.removeView(panel);
    boolean land = k.land();
    panel = k.pad(k.col(), 16, 10, 16, 0);
    panel.setBackgroundColor(0xf7101823);
    panel.setClickable(true);
    LinearLayout top = k.row();
    play = k.icon("play", T.s("Listen"), 24, Ink.ONLIME, Ink.LIME, this::toggle);
    k.add(top, play, 48, 46);
    k.gap(top, 12);
    state = k.most(k.text("", 13.5f, Ink.MUTED), 2);
    k.add(top, state, 0, -2, 1);
    k.gap(top, 8);
    TextView to = k.chip(T.NAMES[Arrays.asList(T.CODES).indexOf(to())], into(), () -> {
      a.p.edit().putBoolean("traduz", !into()).apply();
      quiet();
      build();
      show();
    });
    k.add(top, to, -2, -2);
    k.gap(top, 6);
    k.add(top, k.icon("more", T.s("Voice options"), this::options), 42, 46);
    k.add(top, k.icon("close", T.s("Close"), this::close), 42, 46);
    k.put(panel, top);
    k.gap(panel, 8);
    scroll = new ScrollView(a);
    list = k.pad(k.col(), 0, 0, 0, 16);
    scroll.addView(list);
    k.add(panel, scroll, -1, 0, 1);
    int w = r.frame.getWidth(), h = r.frame.getHeight();
    FrameLayout.LayoutParams lp = land ? new FrameLayout.LayoutParams(Math.round(w * .42f), -1, Gravity.RIGHT) : new FrameLayout.LayoutParams(-1, Math.round(h * .42f), Gravity.BOTTOM);
    r.frame.addView(panel, lp);
    // The page keeps to the part that is left.
    FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) r.paper.getLayoutParams();
    at.rightMargin = land ? lp.width : 0;
    at.bottomMargin = land ? 0 : lp.height;
    r.paper.setLayoutParams(at);
    buttons();
  }

  void turned() {
    r.frame.post(() -> {
      if (closed) return;
      build();
      show();
    });
  }

  private void buttons() {
    if (play == null) return;
    play.setImageDrawable(playing ? pause() : k.glyph("play", 24, Ink.ONLIME));
    play.setContentDescription(playing ? T.s("Stop") : T.s("Listen"));
    play.setEnabled(ready && lines.length() > 0);
    play.setAlpha(play.isEnabled() ? 1 : .45f);
  }

  private Ink.Glyph pause() {
    Ink.icon("pause", "M8 5v14M16 5v14");
    return k.glyph("pause", 24, Ink.ONLIME);
  }

  private void options() {
    Kit.Sheet s = k.sheet(T.s("Voice"));
    int speed = a.p.getInt("rapidez", 100);
    TextView t = s.say(T.s("Speed: {0}%", speed));
    k.put(s.body, k.slider(T.s("Speed"), 60, 180, speed, (v, done) -> {
      t.setText(T.s("Speed: {0}%", v));
      if (done) a.p.edit().putInt("rapidez", v).apply();
    }));
    k.gap(s.body, 8);
    k.setting(s.body, null, T.s("Translate into"), T.s("The language button, beside it, turns the translation on and off."), k.select(T.NAMES[Arrays.asList(T.CODES).indexOf(to())], () -> {
      s.close();
      aim();
    }));
    k.setting(s.body, null, T.s("Turn the page automatically"), T.s("At the end of each page, it turns and goes on reading."), k.flip(T.s("Turn automatically"), a.p.getBoolean("vozVira", true), yes -> a.p.edit().putBoolean("vozVira", yes).apply()));
    k.setting(s.body, null, T.s("Background music"), T.s("It follows the mood of each page: calm, tense, action. Made right here on the tablet."), k.flip(T.s("Background music"), music(), yes -> {
      a.p.edit().putBoolean("vozMusica", yes).apply();
      scene();
    }));
    k.setting(s.body, null, T.s("Sounds and effects"), T.s("Rain, city, wind, and the big letters become sound: BOOM, CRASH, KNOCK KNOCK."), k.flip(T.s("Sounds and effects"), effects(), yes -> {
      a.p.edit().putBoolean("vozSons", yes).apply();
      scene();
    }));
    s.go(T.s("Android voices"), "sound", Kit.SECOND, () -> {
      try {
        a.startActivity(new android.content.Intent("com.android.settings.TTS_SETTINGS"));
      } catch (RuntimeException e) {
        k.toast(T.s("Android on this tablet does not have that screen."));
      }
    });
    s.say(T.s("Each new page uses a little of the credit on your AI key. The ones already read are kept."));
    s.show();
  }

  // ---- Music and sounds ------------------------------------------------------------------------------

  private Band band;

  private boolean music() {
    return a.p.getBoolean("vozMusica", false);
  }

  private boolean effects() {
    return a.p.getBoolean("vozSons", false);
  }

  /** What is heard behind the voice now. Only while it reads. */
  private void scene() {
    boolean on = playing && (music() || effects());
    if (band == null && !on) return;
    if (band == null) band = new Band();
    band.set(music(), effects());
    if (!on || script == null) {
      band.hush();
      return;
    }
    band.scene(script.optString("mood", guess()), strength(), script.optString("ambience", "none"));
  }

  private int strength() {
    return script == null ? 2 : Math.max(1, Math.min(3, script.optInt("intensity", 2)));
  }

  /** A page read before there was music: from the way they talk. */
  private String guess() {
    int all = 0, loud = 0, sad = 0, glad = 0, big = 0;
    for (int i = 0; i < lines.length(); i++) {
      JSONObject l = lines.optJSONObject(i);
      if (l == null) continue;
      String tone = l.optString("tone");
      all++;
      if (tone.equals("shout") || tone.equals("angry") || tone.equals("scared")) loud++;
      if (tone.equals("sad")) sad++;
      if (tone.equals("laugh")) glad++;
      if (l.optString("kind").equals("sfx")) big++;
    }
    return all == 0 ? "calm" : big > 0 && loud > 0 ? "action" : loud * 2 >= all ? "tense" : sad * 2 >= all ? "sad" : glad * 2 >= all ? "happy" : "calm";
  }

  void close() {
    if (closed) return;
    closed = true;
    ticket++;
    quiet();
    if (band != null) band.close();
    band = null;
    if (speech != null) speech.shutdown();
    speech = null;
    r.voice = null;
    r.paper.mark = null;
    r.frame.removeView(panel);
    FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) r.paper.getLayoutParams();
    at.rightMargin = at.bottomMargin = 0;
    r.paper.setLayoutParams(at);
    r.sides();
  }

  // ---- The page -----------------------------------------------------------------------------

  /** Another page is on the screen. */
  void page() {
    if (closed || !r.ready || page == r.page) return;
    boolean on = playing;
    if (on) still();
    else quiet();
    page = r.page;
    script = null;
    lines = new JSONArray();
    line = -1;
    list.removeAllViews();
    r.paper.mark = null;
    state.setText(T.s("The assistant is reading the page…"));
    buttons();
    final int mine = ++ticket, n = page;
    fetch(n, r.paper.leaf.pic, (o, bad) -> {
      if (closed || mine != ticket) return;
      if (o == null) {
        quiet();
        state.setText(bad);
        state.setOnClickListener(v -> {
          page = -1;
          page();
        });
        return;
      }
      state.setOnClickListener(null);
      script = o;
      lines = o.optJSONArray("lines") == null ? new JSONArray() : o.optJSONArray("lines");
      show();
      if (lines.length() == 0) {
        state.setText(T.s("This page has no dialogue."));
        if (on) {
          // Nobody talks here: some time to look at it, with its music.
          playing = true;
          buttons();
          scene();
          a.handler.postDelayed(() -> {
            if (!closed && playing && mine == ticket) next();
          }, 3500);
        }
      } else if (on) speak(0);
      ahead();
    });
  }

  private interface Got {
    void got(JSONObject o, String trouble);
  }

  private File file(int n) {
    return file(n, to());
  }

  private File file(int n, String code) {
    File d = new File(a.getFilesDir(), "vozes");
    d.mkdirs();
    return new File(d, r.book.id + "-" + n + (code.equals("pt") ? "" : "." + code));
  }

  private void fetch(int n, Bitmap pic, Got then) {
    File f = file(n);
    final Bitmap page = pic;
    new Thread("voz") {
      public void run() {
        JSONObject o = null;
        String bad = null;
        try {
          byte[] kept = Stash.read(f);
          if (kept != null) o = new JSONObject(new String(kept, "UTF-8"));
          else if ((o = known(n)) == null) {
            o = read(page);
            Stash.write(f, o.toString().getBytes("UTF-8"));
          }
        } catch (Throwable e) {
          bad = Oracle.trouble(e);
        }
        final JSONObject got = o;
        final String why = bad;
        a.main(() -> then.got(got, why));
      }
    }.start();
  }

  /** The page was read before for another language, and it is written in the one that is wanted now: there is nothing to pay for again. */
  private JSONObject known(int n) throws Exception {
    for (String code : T.CODES) {
      byte[] kept = code.equals(to()) ? null : Stash.read(file(n, code));
      if (kept == null) continue;
      JSONObject o = new JSONObject(new String(kept, "UTF-8"));
      if (!o.optString("language").startsWith(to())) continue;
      JSONArray all = o.optJSONArray("lines");
      for (int i = 0; all != null && i < all.length(); i++) if (all.optJSONObject(i) != null) all.getJSONObject(i).put("translation", all.getJSONObject(i).optString("text"));
      return o;
    }
    return null;
  }

  /** The next page is read while this one is being spoken. */
  private void ahead() {
    if (!playing || !a.p.getBoolean("vozVira", true)) return;
    int n = page + 1;
    Pages.Leaf leaf = r.pages.at(n, 1);
    if (leaf == null || !asked.add(n) || file(n).exists()) return;
    fetch(n, leaf.pic, (o, bad) -> asked.remove(n));
  }

  /** For each language: its name, what the example says in it, an old man and the narrator. */
  private static final String[][] SAMPLES = {
    {"English", "We need to go.", "old man", "narrator"},
    {"Portuguese", "Precisamos ir.", "homem idoso", "narrador"},
    {"Spanish", "Tenemos que irnos.", "hombre mayor", "narrador"},
    {"French", "Il faut y aller.", "vieil homme", "narrateur"},
    {"Italian", "Dobbiamo andare.", "uomo anziano", "narratore"},
    {"German", "Wir müssen los.", "alter Mann", "Erzähler"}
  };

  private JSONObject read(Bitmap pic) throws Exception {
    float s = Math.min(1, 1568f / Math.max(pic.getWidth(), pic.getHeight()));
    Bitmap b = Bitmap.createScaledBitmap(pic, Math.round(pic.getWidth() * s), Math.round(pic.getHeight() * s), true);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    b.compress(Bitmap.CompressFormat.JPEG, 82, out);
    if (b != pic) b.recycle();
    String into = T.called(to());
    String[] words = SAMPLES[Arrays.asList(T.CODES).indexOf(to())];
    String rules =
        "You transcribe comic book pages for the read-aloud feature of a comic reader app.\n"
            + "List the text a reader would read, in reading order: panel by panel, and within each panel balloon by balloon.\n"
            + "Reply with JSON only (no other text, no code fence) in exactly this shape:\n"
            + "{\"language\":\"en-US\",\"mood\":\"tense\",\"intensity\":2,\"ambience\":\"city\",\"lines\":[{\"x\":0.42,\"y\":0.18,\"kind\":\"speech\",\"speaker\":\"Batman\",\"voice\":\"man\",\"tone\":\"normal\",\"text\":\"We need to go.\",\"translation\":\"" + words[1] + "\"}]}\n"
            + "Rules:\n"
            + "- kind: speech, thought, caption (narration box) or sfx (sound effect lettering such as BOOM).\n"
            + "- text: the exact words, but in normal sentence case instead of ALL CAPITALS, joining words split across lines. Keep the language of the page.\n"
            + "- x and y: the centre of the balloon, caption or sound effect, as fractions of the page width and height, two decimals.\n"
            + "- speaker: the character speaking (their name if the story shows it, otherwise a short description in " + into + " such as \"" + words[2] + "\"); \"" + words[3] + "\" for captions. Follow the tail of each balloon to the character it points at.\n"
            + "- voice: one of narrator, man, woman, boy, girl, old man, old woman, creature, robot.\n"
            + "- tone: one of normal, shout, whisper, sad, angry, scared, laugh.\n"
            + "- language: the BCP 47 code of the lettering, such as en-US, pt-BR or es-ES.\n"
            + "- translation: the line in natural " + into + " as a professional comics translator would write it, keeping the character's way of speaking; the same text when it already is in " + words[0] + ".\n"
            + "- Leave out page numbers, credits, logos, signs and background writing that is not dialogue, a caption or a sound effect.\n"
            + "- sound (sfx lines only): what it sounds like, one of explosion, punch, slash, gunshot, gunfire, laser, zap, whoosh, web, crash, glass, thud, footsteps, knock, door, metal, thunder, splash, roar, alarm, beep, ring, engine, screech, magic, boing, pop, snap, heartbeat, fire, rumble, crunch.\n"
            + "- mood: the feeling of the page for its music, one of calm, happy, funny, romantic, sad, mystery, tense, action, scary, heroic.\n"
            + "- intensity: 1 (gentle), 2 or 3 (strongest).\n"
            + "- ambience: the background sound of the place, one of none, city, night, rain, storm, wind, indoors, fire, water, forest, space.\n"
            + "- A page without text still gets mood, intensity and ambience, with \"lines\":[].";
    JSONObject image = new JSONObject().put("type", "image").put("source", new JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)));
    JSONObject ask = new JSONObject().put("type", "text").put("text", r.rtl() ? "The page reads from right to left (manga)." : "The page reads from left to right.");
    JSONObject reply = Oracle.ask(a, new JSONObject().put("max_tokens", 8192).put("system", rules).put("messages", new JSONArray().put(new JSONObject().put("role", "user").put("content", new JSONArray().put(image).put(ask)))));
    String t = Oracle.text(reply);
    int from = t.indexOf('{'), to = t.lastIndexOf('}');
    if (from < 0 || to < from) throw new IOException("format");
    return new JSONObject(t.substring(from, to + 1));
  }

  private String words(JSONObject l) {
    String t = into() ? l.optString("translation") : "";
    return t.isEmpty() ? l.optString("text") : t;
  }

  private void show() {
    list.removeAllViews();
    if (script == null) return;
    String lang = script.optString("language", "");
    state.setText(lines.length() == 0 ? T.s("This page has no dialogue.") : lines.length() + (lines.length() == 1 ? T.s(" line") : T.s(" lines")) + (into() && !lang.startsWith(to()) && !lang.isEmpty() && !lang.equals("und") ? T.s(", in {0}", called(to())) : ""));
    for (int i = 0; i < lines.length(); i++) {
      JSONObject l = lines.optJSONObject(i);
      if (l == null) continue;
      int n = i;
      LinearLayout c = k.pad(k.col(), 12, 9);
      c.setBackground(Ink.touch(k.density, i == line ? 0x26c5ef62 : 0x00101010, 10, i == line ? 0x66c5ef62 : 0));
      String who = l.optString("speaker");
      boolean effect = l.optString("kind").equals("sfx");
      if (!who.isEmpty() && !effect) {
        k.put(c, k.strong(who, 12.5f, Ink.LIME));
        k.gap(c, 3);
      }
      TextView t = effect ? k.strong(words(l), 14, Ink.WARM) : k.text(words(l), 16, Ink.TEXT);
      k.put(c, t);
      if (into() && !l.optString("translation").equals(l.optString("text")) && !effect) {
        k.gap(c, 3);
        k.put(c, k.text(l.optString("text"), 12.5f, Ink.DIM));
      }
      k.act(c, () -> {
        if (playing) speak(n);
        else at(n);
      });
      k.put(list, c);
      k.gap(list, 4);
    }
    buttons();
  }

  /** This is the line now: it shows in the list, and where it is on the page. */
  private void at(int n) {
    line = n;
    JSONObject l = lines.optJSONObject(n);
    r.paper.mark = l == null ? null : new PointF((float) l.optDouble("x", .5), (float) l.optDouble("y", .5));
    r.paper.invalidate();
    show();
    View v = n >= 0 && n * 2 < list.getChildCount() ? list.getChildAt(n * 2) : null;
    if (v != null) scroll.post(() -> scroll.smoothScrollTo(0, Math.max(0, v.getTop() - k.dp(30))));
  }

  // ---- Out loud -----------------------------------------------------------------------------------

  private void toggle() {
    if (playing) {
      quiet();
      return;
    }
    playing = true;
    buttons();
    speak(line >= 0 && line < lines.length() - 1 ? line : 0);
    ahead();
  }

  private void quiet() {
    still();
    scene();
  }

  /** The voice stops, and what is behind it goes on. */
  private void still() {
    playing = false;
    if (speech != null) speech.stop();
    if (band != null) band.duck(false);
    buttons();
  }

  private void listen() {
    speech.setOnUtteranceProgressListener(
        new UtteranceProgressListener() {
          public void onStart(String id) {}

          public void onDone(String id) {
            a.main(() -> after(id));
          }

          public void onError(String id) {
            a.main(() -> after(id));
          }
        });
  }

  private void after(String id) {
    if (closed || !playing || !id.equals(ticket + "/" + line)) return;
    if (band != null) band.duck(false);
    if (line + 1 < lines.length()) speak(line + 1);
    else next();
  }

  private void next() {
    if (!a.p.getBoolean("vozVira", true) || r.known() && page + 1 >= r.total) {
      quiet();
      return;
    }
    playing = true;
    int now = r.page;
    r.step(1);
    // In guided reading the page may take a few steps.
    if (r.page == now && r.waiting < 0 && r.guided) r.jump(now + 1, 0);
  }

  @SuppressWarnings("deprecation")
  private void speak(int n) {
    JSONObject l = lines.optJSONObject(n);
    if (l == null || speech == null) {
      quiet();
      return;
    }
    at(n);
    playing = true;
    buttons();
    scene();
    if (l.optString("kind").equals("sfx")) {
      // The big letters are a sound, not a word that somebody says.
      float time = band == null || !effects() ? 0 : band.play(l.has("sound") ? l.optString("sound") : Band.heard(l.optString("text")), strength());
      String id = ticket + "/" + n;
      a.handler.postDelayed(() -> after(id), time == 0 ? 60 : (long) Math.min(1400, 150 + time * 550));
      return;
    }
    if (band != null) band.duck(true);
    String lang = into() || l.optString("translation").equals(l.optString("text")) ? T.tag(to()) : script.optString("language", "en-US");
    String[] tag = lang.split("[-_]");
    Locale to = new Locale(tag[0], tag.length > 1 ? tag[1] : "");
    int has = speech.isLanguageAvailable(to);
    if (has < TextToSpeech.LANG_AVAILABLE) {
      quiet();
      state.setText(T.s("Android has no voice in {0}. See ⋯, Android voices.", to.getDisplayLanguage(T.locale)));
      return;
    }
    speech.setLanguage(to);
    String who = l.optString("voice"), tone = l.optString("tone");
    float pitch = who.equals("man") ? .88f : who.equals("woman") ? 1.18f : who.equals("boy") || who.equals("girl") ? 1.42f : who.startsWith("old") ? .8f : who.equals("creature") ? .6f : who.equals("robot") ? .7f : 1;
    float rate = a.p.getInt("rapidez", 100) / 100f * (tone.equals("shout") || tone.equals("scared") ? 1.1f : tone.equals("sad") || tone.equals("whisper") ? .9f : 1);
    speech.setPitch(pitch);
    speech.setSpeechRate(rate);
    HashMap<String, String> p = new HashMap<>();
    p.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, ticket + "/" + n);
    speech.speak(words(l), TextToSpeech.QUEUE_FLUSH, p);
    r.wake();
  }
}
