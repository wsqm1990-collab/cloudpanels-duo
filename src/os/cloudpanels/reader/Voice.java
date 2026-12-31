package os.cloudpanels.reader;

import android.content.*;
import android.graphics.*;
import android.os.PowerManager;
import android.os.SystemClock;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/**
 * The balloons of a page read out loud by the tablet's own voice, and in his language; also with the screen off, and then what each panel
 * shows is told too. The assistant reads each page once (see Script), so the same page never costs twice.
 */
final class Voice implements Listen.Player {
  private final Reader r;
  private final Home a;
  private final Kit k;
  private LinearLayout panel, list;
  private ScrollView scroll;
  private ImageView play;
  private TextView state;
  private TextToSpeech speech;
  /** playing: he listens, also while the next page is still to come. dark: the screen is off. stopped: it was that that stopped it. */
  private boolean ready, playing, closed, dark, stopped;
  private int page = -1, line = -1, ticket;
  private JSONObject script;
  private JSONArray lines = new JSONArray();
  /** The line on the list that each one is. */
  private View[] rows = {};
  /** The next pages: the ones being read, and the ones that were. */
  private final Set<Integer> asked = new HashSet<>(), done = new HashSet<>();
  /** Since when there is no internet, and whether it was said. */
  private long lost;
  private boolean said;

  Voice(Reader r) {
    this.r = r;
    a = r.a;
    k = a.k;
  }

  void open() {
    if (r.voice != null) return;
    if (!Oracle.on(a)) {
      Kit.Sheet s = k.sheet(T.s("Read aloud"));
      s.say(T.s("The assistant reads the balloons on the page and the tablet speaks them aloud, in your language. For that it needs your AI key, the same one from CloudPanels on the iPad."));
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
    dark = !((PowerManager) a.getSystemService(Context.POWER_SERVICE)).isScreenOn();
    IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
    f.addAction(Intent.ACTION_SCREEN_ON);
    a.registerReceiver(eye, f);
    r.dark(dark);
    if (!r.sides()) read(); // Otherwise the page comes again alone, and then it is read.
  }

  private boolean into() {
    return a.p.getBoolean("traduz", true);
  }

  private String to() {
    return r.script.to();
  }

  /** As it is called in the language of the app. */
  private static String called(String code) {
    return new Locale(code).getDisplayLanguage(T.locale);
  }

  private void aim() {
    k.choose(T.s("Translate into"), Arrays.asList(T.NAMES), Arrays.asList(T.CODES).indexOf(to()), n -> {
      if (T.CODES[n].equals(to())) return;
      a.p.edit().putString("vozPara", T.CODES[n]).putBoolean("traduz", true).apply();
      quiet();
      build();
      again();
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
    play.setEnabled(ready && (playing || script == null || heard(0) >= 0));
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
    k.setting(s.body, null, T.s("Go on with the screen off"), T.s("Press the power button and it goes on reading; the narrator also tells what each panel shows. The buttons are on the lock screen."), k.flip(T.s("Go on with the screen off"), after(), yes -> {
      s.close();
      without(yes);
    }));
    k.setting(s.body, null, T.s("Describe the scenes with the screen on"), T.s("The narrator also tells what each panel shows while you look. It uses about a quarter more credit for each page."), k.flip(T.s("Describe the scenes with the screen on"), told(), yes -> {
      a.p.edit().putBoolean("vozCenas", yes).apply();
      again();
    }));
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
      if (l == null || Script.scene(l)) continue;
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
    Listen.end(this);
    a.unregisterReceiver(eye);
    r.dark(false);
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
  void read() {
    if (closed || !r.ready || page == r.page) return;
    if (playing) hold();
    else quiet();
    page = r.page;
    script = null;
    lines = new JSONArray();
    line = -1;
    list.removeAllViews();
    rows = new View[0];
    r.paper.mark = null;
    state.setText(T.s("The assistant is reading the page…"));
    state.setOnClickListener(null);
    buttons();
    Listen.changed(this);
    final int mine = ++ticket;
    r.script.get(page, r.paper.leaf, scenes(), (o, bad) -> {
      if (closed || mine != ticket) return;
      if (o == null) {
        missing(mine, bad);
        return;
      }
      lost = 0;
      said = false;
      script = o;
      lines = Script.lines(o);
      show();
      if (playing) from(0);
      ahead();
    });
  }

  /** The page could not be read. Who listens waits for the internet to come back; anything else is said, and it stops. */
  private void missing(int mine, Throwable bad) {
    String why = Oracle.trouble(bad);
    long now = SystemClock.elapsedRealtime();
    if (lost == 0) lost = now;
    if (playing && (Net.offline(bad) || bad instanceof java.io.InterruptedIOException) && now - lost < WAIT) {
      state.setText(T.s("No connection. It goes on by itself when the internet is back."));
      if (r.asleep() && !said) say(T.s("No connection. It goes on by itself when the internet is back."));
      said = true;
      a.handler.postDelayed(() -> {
        if (closed || mine != ticket || !playing) return;
        page = -1;
        read();
      }, 7000);
      return;
    }
    boolean was = playing;
    quiet();
    state.setText(why);
    state.setOnClickListener(v -> {
      page = -1;
      read();
    });
    if (was && r.asleep()) say(why);
  }

  /** How long it waits for the internet. */
  private static final long WAIT = 10 * 60000;

  /** The next pages are read while this one is being spoken, one after the other: two of them when he does not have to look. */
  void ahead() {
    if (closed || !playing || !onward()) return;
    for (int n = page + 1; n <= page + (after() ? 2 : 1); n++) {
      if (r.known() && n >= r.total || asked.contains(n)) return;
      if (done.contains(n)) continue;
      Pages.Leaf leaf = r.pages.at(n, 1);
      if (leaf == null) return; // When it is here, the reader tells.
      final int next = n;
      asked.add(n);
      r.script.get(n, leaf, scenes(), (o, bad) -> {
        asked.remove(next);
        if (o == null) return;
        done.add(next);
        ahead();
      });
      return;
    }
  }

  /** At the end of a page it goes to the next one. */
  private boolean onward() {
    return r.asleep() && after() || a.p.getBoolean("vozVira", true);
  }

  // ---- Without looking --------------------------------------------------------------------------------

  /** The reading goes on with the screen off. */
  private boolean after() {
    return a.p.getBoolean("vozEscuro", false);
  }

  /** What each panel shows is told with the screen lit too. */
  private boolean told() {
    return a.p.getBoolean("vozCenas", false);
  }

  /** What each panel shows is wanted in the pages that are read from now on. */
  boolean scenes() {
    return after() || told();
  }

  /** What each panel shows is told now. */
  private boolean telling() {
    return told() || r.asleep() && after();
  }

  /** The screen went off, or it is lit again. */
  private final BroadcastReceiver eye =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          dim(Intent.ACTION_SCREEN_OFF.equals(i.getAction()));
        }
      };

  private void dim(boolean off) {
    if (closed || dark == off) return;
    dark = off;
    r.dark(off);
    if (off) {
      stopped = playing && !after();
      if (stopped) quiet();
      return;
    }
    if (!stopped) return;
    stopped = false;
    if (!a.p.getBoolean("vozEscuroDito", false)) Gate.when(this::offer);
  }

  /** The page is on the screen again. */
  void seen() {
    if (!closed) show();
  }

  /** Once: it stopped because the screen went off, and it does not have to. */
  private void offer() {
    if (closed) return;
    a.p.edit().putBoolean("vozEscuroDito", true).apply();
    Kit.Sheet s = k.sheet(T.s("The reading stopped"));
    s.say(T.s("It stopped because the screen went off. If you want, from now on it goes on with the screen off, and the narrator tells what each panel shows."));
    s.go(T.s("Go on with the screen off"), "moon", Kit.MAIN, () -> without(true));
    s.go(T.s("No, stop with the screen"), null, Kit.SECOND, () -> {});
    s.show();
  }

  /** To listen without looking, or not. */
  private void without(boolean yes) {
    a.p.edit().putBoolean("vozEscuro", yes).putBoolean("vozEscuroDito", true).apply();
    if (yes && playing) Listen.begin(a, this);
    if (!yes) Listen.end(this);
    again();
    if (!yes) return;
    Kit.Sheet s = k.sheet(T.s("Listening with the screen off"));
    s.say(T.s("1. Tap ▶ to listen.\n\n2. Press the power button: the screen goes off and the reading goes on, page after page.\n\n3. To pause or change the page, light the screen: the buttons are on the lock screen and in the notification. The button of the headphones works too."));
    s.say(T.s("The narrator tells what each panel shows. For that, the pages that were already read are read once more, and each page uses about a quarter more of the credit on your AI key."));
    s.show();
  }

  /** What is wanted of the pages changed: the one on the screen comes again, as it is wanted now. */
  private void again() {
    asked.clear();
    done.clear();
    page = -1;
    read();
  }

  // ---- What the buttons outside of the app ask for ------------------------------------------------------

  public boolean playing() {
    return playing;
  }

  public String title() {
    return r.book.title;
  }

  public int page() {
    return r.page + 1;
  }

  public int pages() {
    return r.known() ? r.total : 0;
  }

  public String where() {
    return null;
  }

  public Intent open(Context c) {
    return null;
  }

  public void play(boolean yes) {
    if (!closed && yes != playing) toggle();
  }

  public void turn(int way) {
    if (!closed) r.leap(way);
  }

  private String words(JSONObject l) {
    String t = into() ? l.optString("translation") : "";
    return t.isEmpty() ? l.optString("text") : t;
  }

  private void show() {
    list.removeAllViews();
    rows = new View[lines.length()];
    if (script == null) return;
    String lang = script.optString("language", "");
    int many = 0;
    for (int i = 0; i < lines.length(); i++) {
      JSONObject l = lines.optJSONObject(i);
      if (l == null || Script.scene(l) && !telling()) continue;
      int n = i;
      LinearLayout c = k.pad(k.col(), 12, 9);
      c.setBackground(Ink.touch(k.density, i == line ? 0x26c5ef62 : 0x00101010, 10, i == line ? 0x66c5ef62 : 0));
      String who = l.optString("speaker");
      boolean effect = l.optString("kind").equals("sfx"), scene = Script.scene(l);
      if (!who.isEmpty() && !effect) {
        k.put(c, k.strong(who, 12.5f, Ink.LIME));
        k.gap(c, 3);
      }
      TextView t = effect ? k.strong(words(l), 14, Ink.WARM) : k.text(words(l), scene ? 14.5f : 16, scene ? Ink.MUTED : Ink.TEXT);
      if (scene) t.setTypeface(t.getTypeface(), Typeface.ITALIC);
      else many++;
      k.put(c, t);
      if (into() && !l.optString("translation").equals(l.optString("text")) && !effect && !scene) {
        k.gap(c, 3);
        k.put(c, k.text(l.optString("text"), 12.5f, Ink.DIM));
      }
      k.act(c, () -> {
        if (playing) speak(n);
        else at(n);
      });
      k.put(list, c);
      k.gap(list, 4);
      rows[i] = c;
    }
    state.setText(many == 0 ? T.s("This page has no dialogue.") : many + (many == 1 ? T.s(" line") : T.s(" lines")) + (into() && !lang.startsWith(to()) && !lang.isEmpty() && !lang.equals("und") ? T.s(", in {0}", called(to())) : ""));
    buttons();
  }

  /** This is the line now: it shows in the list, and where it is on the page. */
  private void at(int n) {
    line = n;
    if (r.asleep()) return; // Nobody sees it.
    JSONObject l = lines.optJSONObject(n);
    r.paper.mark = l == null ? null : new PointF((float) l.optDouble("x", .5), (float) l.optDouble("y", .5));
    r.paper.invalidate();
    show();
    View v = n >= 0 && n < rows.length ? rows[n] : null;
    if (v != null) scroll.post(() -> scroll.smoothScrollTo(0, Math.max(0, v.getTop() - k.dp(30))));
  }

  /** The first line to be heard from this one on, or -1. */
  private int heard(int from) {
    for (int i = Math.max(0, from); i < lines.length(); i++) {
      JSONObject l = lines.optJSONObject(i);
      if (l != null && (telling() || !Script.scene(l))) return i;
    }
    return -1;
  }

  // ---- Out loud -----------------------------------------------------------------------------------

  private void toggle() {
    if (playing) {
      quiet();
      return;
    }
    playing = true;
    lost = 0;
    said = false;
    if (after()) Listen.begin(a, this);
    buttons();
    if (script == null) {
      if (state.hasOnClickListeners()) { // The last time it did not come.
        page = -1;
        read();
      }
      return;
    }
    from(line >= 0 && heard(line + 1) >= 0 ? line : 0);
    ahead();
  }

  private void quiet() {
    playing = false;
    hold();
    scene();
    Listen.changed(this);
  }

  /** The voice stops, and what is behind it goes on. */
  private void hold() {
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
    from(line + 1);
  }

  /** On from this line. When nothing else is said here, the next page. */
  private void from(int first) {
    int n = heard(first);
    if (n >= 0) {
      speak(n);
      return;
    }
    if (heard(0) >= 0) {
      next();
      return;
    }
    // Nobody talks in this page: some time to look at it, with its music.
    final int mine = ticket;
    scene();
    a.handler.postDelayed(() -> {
      if (!closed && playing && mine == ticket) next();
    }, r.asleep() ? 1200 : 3500);
  }

  private void next() {
    boolean last = r.known() && r.page + r.span() >= r.total;
    if (last || !onward()) {
      quiet();
      if (last && r.asleep()) say(T.s("End of {0}.", r.book.title));
      return;
    }
    r.leap(1);
  }

  /** Something that is not of the page, for who is not looking. */
  @SuppressWarnings("deprecation")
  private void say(String what) {
    if (speech == null || !ready || speech.isLanguageAvailable(T.locale) < TextToSpeech.LANG_AVAILABLE) return;
    speech.setLanguage(T.locale);
    speech.setPitch(1);
    speech.setSpeechRate(1);
    speech.speak(what, TextToSpeech.QUEUE_FLUSH, null);
  }

  @SuppressWarnings("deprecation")
  private void speak(int n) {
    JSONObject l = lines.optJSONObject(n);
    if (l == null || speech == null) {
      quiet();
      return;
    }
    at(n);
    if (!playing) {
      playing = true;
      if (after()) Listen.begin(a, this);
    }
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
    // What a panel shows is always told in his language.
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
