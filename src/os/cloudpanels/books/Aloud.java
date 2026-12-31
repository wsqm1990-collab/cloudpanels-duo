package os.cloudpanels.books;

import android.content.*;
import android.os.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Listen;

/**
 * The book read out loud by the tablet's own voice, sentence by sentence, from the page that is open. Without internet, and with the screen
 * off too: the buttons are then on the lock screen, in the notification and on the headphones.
 */
final class Aloud implements Listen.Player {
  /** Something that the voice says at once: a sentence, or a part of a long one. */
  private static final class Line {
    int part, from, to;
    /** More or less the letter where it begins. */
    int at;
    String say, id;
    /** It is not of the book. */
    boolean own;
  }

  private final Study s;
  private final Kit k;
  private final Volume v;
  private final SharedPreferences p;
  private final ExecutorService work = Executors.newSingleThreadExecutor();
  private TextToSpeech speech;
  private boolean ready, playing, closed;
  /** The sentence of now. */
  int part, from, to;
  /** From where the voice will be given more; and the piece that is there. */
  private int next, nextAt;
  private Part piece;
  private int pieceOf = -1;
  private boolean loading, over;
  /** Changes when what the voice was given is not wanted any more. */
  private int ticket, count;
  /** What the voice has and did not say yet, in order. */
  private final ArrayDeque<Line> given = new ArrayDeque<>();
  /** What is left of the sentence that is being given. */
  private final ArrayDeque<Line> rest = new ArrayDeque<>();

  Aloud(Study s) {
    this.s = s;
    k = s.k;
    v = s.v;
    p = s.pref();
    part = next = s.now.part;
    from = nextAt = s.now.from;
    to = from + 1;
    speech = new TextToSpeech(s.getApplicationContext(), status -> s.main.post(() -> {
      if (closed) return;
      ready = status == TextToSpeech.SUCCESS;
      if (ready) hear();
      String why = ready ? voice() : T.s("Android has no voice on this tablet. See Android voices.");
      if (why != null) mute(why);
      else if (playing) feed();
    }));
    build(true);
    play(true);
  }

  private void hear() {
    speech.setOnUtteranceProgressListener(new UtteranceProgressListener() {
      public void onStart(String id) {
        s.main.post(() -> began(id));
      }

      public void onDone(String id) {
        s.main.post(() -> done(id));
      }

      public void onError(String id) {
        s.main.post(() -> done(id));
      }
    });
  }

  // ---- What it says -----------------------------------------------------------------------------------------------------------------

  /** The voice always has what comes next: without it, there would be a silence between two sentences. */
  private void feed() {
    if (closed || !playing || !ready) return;
    while (given.size() < 3) {
      if (rest.isEmpty() && !more()) break;
      Line l = rest.poll();
      if (l == null) break;
      give(l);
    }
    if (given.isEmpty() && over && !loading) finished();
  }

  /** Another sentence goes to what is to be given. False: there is none yet, or no more. */
  private boolean more() {
    while (!over && !loading) {
      if (pieceOf != next) {
        load();
        return false;
      }
      int[] x = Says.next(piece, nextAt);
      if (x == null) {
        if (next + 1 >= v.parts()) over = true;
        else {
          next++;
          nextAt = 0;
        }
        continue;
      }
      nextAt = x[1];
      if (chapterEnds(x[0])) {
        over = true;
        break;
      }
      String all = Says.aloud(piece, x[0], x[1]);
      if (all.isEmpty()) continue;
      int before = 0;
      for (String b : Says.breaths(all, 240)) {
        Line l = new Line();
        l.part = next;
        l.from = x[0];
        l.to = x[1];
        l.at = x[0] + (int) ((x[1] - x[0]) * (long) before / Math.max(1, all.length()));
        l.say = b;
        before += b.length() + 1;
        rest.add(l);
      }
      return true;
    }
    return false;
  }

  private void load() {
    loading = true;
    final int n = next, mine = ticket;
    work.execute(() -> {
      Part got = null;
      try {
        got = v.part(n);
      } catch (Exception | OutOfMemoryError e) {
        android.util.Log.w("duo", "ouvir", e);
      }
      final Part x = got;
      s.main.post(() -> {
        loading = false;
        if (closed) return;
        if (mine == ticket || n == next) {
          piece = x;
          pieceOf = n;
          if (x == null) {
            // It can not be read: the one after it.
            if (n + 1 >= v.parts()) over = true;
            else {
              next = n + 1;
              nextAt = 0;
            }
            pieceOf = -1;
          }
        }
        feed();
      });
    });
  }

  @SuppressWarnings("deprecation")
  private void give(Line l) {
    l.id = ticket + "/" + count++;
    given.add(l);
    HashMap<String, String> q = new HashMap<>();
    q.put(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, l.id);
    if (speech.speak(l.say, TextToSpeech.QUEUE_ADD, q) != TextToSpeech.SUCCESS) {
      given.remove(l);
      stop(T.s("The voice of Android stopped answering. Tap to try again."));
      return;
    }
    if (given.size() == 1) watch(l);
  }

  /** Some voices forget to say that they ended: after much more time than it takes, it goes on. */
  private void watch(final Line l) {
    s.main.postDelayed(() -> {
      if (!closed && playing && given.peek() == l) done(l.id);
    }, 9000 + (long) (l.say.length() * 160 * 100L / Math.max(50, speed())));
  }

  private void began(String id) {
    Line l = given.peek();
    if (closed || !playing || l == null || !l.id.equals(id) || l.own) return;
    part = l.part;
    from = l.from;
    to = l.to;
    s.hear(l.part, l.from, l.to, l.at);
    if (asleepAt > 0 && SystemClock.elapsedRealtime() > asleepAt) {
      stop(null);
      asleepAt = 0;
      p.edit().putInt("vozDormir", 0).apply();
      build(panel != null);
      return;
    }
    Listen.changed(this);
  }

  private void done(String id) {
    if (closed || given.isEmpty() || !id.startsWith(ticket + "/")) return;
    // What came before the one that ended was said too, even if nobody told.
    while (!given.isEmpty()) {
      Line l = given.poll();
      if (l.id.equals(id)) break;
    }
    if (!given.isEmpty()) watch(given.peek());
    feed();
  }

  private void finished() {
    boolean end = next + 1 >= v.parts() && (pieceOf != next || Says.next(piece, nextAt) == null);
    stop(null);
    if (end) {
      say.setText(T.s("The end"));
      s.heard();
    } else {
      // The chapter ended, and that is where it was to stop.
      over = false;
      p.edit().putInt("vozDormir", 0).apply();
      build(panel != null);
    }
  }

  // ---- From here, and until when ---------------------------------------------------------------------------------------------------------

  /** Whether the sentence of now is on this page. */
  boolean within(Leaf l) {
    return l.part == part && l.from < to && l.to > from;
  }

  /** He went to another page: the voice goes along. */
  void go(Leaf l) {
    go(l.part, l.from);
  }

  private void go(int part, int at) {
    boolean was = playing;
    cut();
    this.part = next = part;
    nextAt = from = at;
    to = at + 1;
    over = false;
    chapter = -2;
    if (was) feed();
  }

  /** What the voice had is not wanted any more. */
  private void cut() {
    ticket++;
    given.clear();
    rest.clear();
    if (speech != null) speech.stop();
  }

  public boolean playing() {
    return playing;
  }

  public void play(boolean yes) {
    if (closed || yes == playing) return;
    if (!yes) {
      stop(null);
      return;
    }
    String why = ready ? voice() : null;
    if (why != null) {
      mute(why);
      return;
    }
    playing = true;
    over = false;
    chapter = -2;
    // From the beginning of the sentence where it stopped.
    next = part;
    nextAt = from;
    int m = p.getInt("vozDormir", 0);
    asleepAt = m > 0 ? SystemClock.elapsedRealtime() + m * 60000L : 0;
    Listen.begin(s, this);
    if (ready) feed();
    fresh();
  }

  private void stop(String why) {
    playing = false;
    cut();
    Listen.changed(this);
    s.books.keep();
    fresh();
    if (why != null) say.setText(why);
  }

  /** One sentence back, or on. */
  private void step(int way) {
    if (pieceOf != part) {
      go(part, from);
      return;
    }
    int[] x = way < 0 ? Says.before(piece, from) : Says.next(piece, to);
    int at = x == null ? from : x[0];
    boolean was = playing;
    go(part, at);
    if (!was) s.hear(part, at, x == null ? to : x[1], at);
    if (!was && x != null) to = x[1];
  }

  /** The buttons of the lock screen and of the headphones: a paragraph back, or on. */
  public void turn(int way) {
    if (closed) return;
    if (pieceOf != part || piece.blocks.isEmpty()) {
      go(part, from);
      return;
    }
    int n = piece.block(from) + way;
    if (way < 0 && from > piece.blocks.get(Math.max(0, n + 1)).from + 40) n++;
    if (n >= piece.blocks.size()) go(Math.min(v.parts() - 1, part + 1), 0);
    else go(part, n < 0 ? 0 : piece.blocks.get(n).from);
  }

  /** The chapter in which it began, when it is to stop at the end of it. */
  private int chapter = -2;
  /** When it stops by itself, in the time of the tablet. 0: never. */
  private long asleepAt;

  private boolean chapterEnds(int at) {
    if (p.getInt("vozDormir", 0) != -1) return false;
    int c = s.where.chapter(next, at);
    if (chapter == -2) chapter = c;
    return c != chapter;
  }

  // ---- The voice --------------------------------------------------------------------------------------------------------------------------------

  private int speed() {
    return p.getInt("vozRapidez", 100);
  }

  /** It can not talk: why shows, with the button that leads to the voices. */
  private void mute(String why) {
    stop(null);
    build(true);
    say.setText(why);
  }

  /** The one of the language of the book. What is said when there is none; null, when there is. */
  private String voice() {
    String code = v.language.isEmpty() ? T.code() : v.language;
    String[] tag = (code.length() == 2 ? T.tag(code) : code).split("[-_]");
    Locale to = new Locale(tag[0], tag.length > 1 && tag[1].length() == 2 ? tag[1].toUpperCase(Locale.US) : "");
    if (speech.isLanguageAvailable(to) < TextToSpeech.LANG_AVAILABLE) return T.s("Android has no voice in {0}. See Android voices.", to.getDisplayLanguage(T.locale));
    speech.setLanguage(to);
    speech.setPitch(1);
    speech.setSpeechRate(speed() / 100f);
    return null;
  }

  // ---- What shows -----------------------------------------------------------------------------------------------------------------------------------------

  /** With everything; or only a small one, at the foot of the page, between the number and the percentage. */
  private LinearLayout panel, pill;
  private TextView say;
  private ImageView big, small;
  private final Runnable fold = this::fold;

  private void fold() {
    if (panel != null && playing && k.open.isEmpty()) build(false);
  }

  void build(boolean whole) {
    unbuild();
    Ink.icon("pause", "M8 5v14M16 5v14");
    if (say == null) say = k.most(k.text("", 13.5f, Ink.MUTED), 2);
    else if (say.getParent() != null) ((ViewGroup) say.getParent()).removeView(say);
    if (!whole) {
      pill = k.row();
      pill.setBackground(Ink.box(k.density, 0xff172230, 20, 0xff3d4d63));
      small = k.icon("play", T.s("Listen"), 18, Ink.LIME, 0, () -> play(!playing));
      k.add(pill, small, 58, 40);
      k.add(pill, k.icon("up", T.s("Listening options"), 18, Ink.TEXT, 0, () -> build(true)), 50, 40);
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, k.dp(40), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
      lp.bottomMargin = k.dp(2);
      s.over(pill, lp);
      fresh();
      return;
    }
    panel = k.pad(k.col(), 14, 10, 14, 12);
    panel.setBackgroundColor(0xff101823);
    panel.setClickable(true);
    LinearLayout r = k.row();
    k.add(r, say, 0, -2, 1);
    k.gap(r, 8);
    k.add(r, k.icon("sound", T.s("Android voices"), 20, Ink.MUTED, 0, this::voices), 44, 40);
    k.add(r, k.icon("down", T.s("Hide"), 20, Ink.MUTED, 0, () -> build(false)), 44, 40);
    k.add(r, k.icon("close", T.s("Stop listening"), 20, Ink.MUTED, 0, s::unhear), 44, 40);
    k.put(panel, r);
    k.gap(panel, 6);
    LinearLayout c = k.row();
    c.setGravity(Gravity.CENTER_VERTICAL);
    k.add(c, k.icon("rewind", T.s("One sentence back"), 22, Ink.TEXT, Ink.RAISED, () -> step(-1)), 54, 48);
    k.gap(c, 8);
    big = k.icon("play", T.s("Listen"), 26, Ink.ONLIME, Ink.LIME, () -> play(!playing));
    k.add(c, big, 70, 52);
    k.gap(c, 8);
    k.add(c, k.icon("fast", T.s("One sentence on"), 22, Ink.TEXT, Ink.RAISED, () -> step(1)), 54, 48);
    k.gap(c, 14);
    LinearLayout w = k.col();
    final TextView n = k.one(k.text(T.s("Speed: {0}%", speed()), 12.5f, Ink.MUTED));
    k.put(w, n);
    k.add(w, k.slider(T.s("Speed"), 60, 200, speed(), (x, up) -> {
      n.setText(T.s("Speed: {0}%", x));
      if (!up) return;
      p.edit().putInt("vozRapidez", x).apply();
      if (ready) speech.setSpeechRate(x / 100f);
      if (playing) go(part, from);
    }), -1, 36);
    k.add(c, w, 0, -2, 1);
    k.put(panel, c);
    k.gap(panel, 8);
    LinearLayout t = k.row();
    k.add(t, k.text(T.s("Stop by itself"), 13.5f, Ink.MUTED), 0, -2, 1);
    k.add(t, k.select(sleep(p.getInt("vozDormir", 0)), this::sleep), -2, -2);
    k.put(panel, t);
    s.over(panel, new FrameLayout.LayoutParams(k.land() ? k.dp(560) : -1, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    fresh();
  }

  private void unbuild() {
    s.main.removeCallbacks(fold);
    if (panel != null) ((ViewGroup) panel.getParent()).removeView(panel);
    if (pill != null) ((ViewGroup) pill.getParent()).removeView(pill);
    panel = pill = null;
    big = small = null;
  }

  private void fresh() {
    s.main.removeCallbacks(fold);
    if (playing) s.main.postDelayed(fold, 7000);
    String name = playing ? T.s("Stop") : T.s("Listen");
    if (big != null) {
      big.setImageDrawable(k.glyph(playing ? "pause" : "play", 26, Ink.ONLIME));
      big.setContentDescription(name);
    }
    if (small != null) {
      small.setImageDrawable(k.glyph(playing ? "pause" : "play", 18, Ink.LIME));
      small.setContentDescription(name);
    }
    say.setText(playing ? T.s("With the power button, the screen goes off and the reading goes on.") : T.s("Tap to go on from the sentence where it stopped."));
  }

  private static final int[] SLEEPS = {0, 15, 30, 45, 60, -1};

  private static String sleep(int m) {
    return m == 0 ? T.s("Never") : m < 0 ? T.s("At the end of the chapter") : T.s("In {0} min", m);
  }

  private void sleep() {
    List<String> l = new ArrayList<>();
    int on = 0;
    for (int i = 0; i < SLEEPS.length; i++) {
      l.add(sleep(SLEEPS[i]));
      if (SLEEPS[i] == p.getInt("vozDormir", 0)) on = i;
    }
    k.choose(T.s("Stop by itself"), l, on, n -> {
      p.edit().putInt("vozDormir", SLEEPS[n]).apply();
      asleepAt = SLEEPS[n] > 0 ? SystemClock.elapsedRealtime() + SLEEPS[n] * 60000L : 0;
      chapter = -2;
      build(true);
    });
  }

  private void voices() {
    try {
      s.startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
    } catch (RuntimeException e) {
      k.toast(T.s("Android on this tablet does not have that screen."));
    }
  }

  // ---- Outside of the app -----------------------------------------------------------------------------------------------------------------------------------------

  public String title() {
    return s.b.title;
  }

  public int page() {
    return 0;
  }

  public int pages() {
    return 0;
  }

  public String where() {
    return s.spot(part, from);
  }

  public Intent open(Context c) {
    return new Intent(c, Study.class).putExtra(Study.BOOK, s.b.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
  }

  void close() {
    if (closed) return;
    stop(null);
    closed = true;
    unbuild();
    Listen.end(this);
    if (speech != null) speech.shutdown();
    speech = null;
    work.shutdown();
  }
}
