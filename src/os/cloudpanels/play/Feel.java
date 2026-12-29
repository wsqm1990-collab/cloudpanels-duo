package os.cloudpanels.play;

import android.content.*;
import android.media.*;
import android.os.*;
import android.os.Process;
import android.view.InputDevice;
import java.io.*;
import java.util.Random;

/**
 * What the thumbs feel: the glass is flat, and a button is not. The motor of a tablet like this one is a weight that turns: it only
 * goes on and off, and takes a while to gather speed. So all there is to play with is how long each push lasts, and the silence
 * between two of them. While it gathers speed, twice as long is felt four times as much. With it goes the sound of a button, for
 * who wants it; and the games that shook the controller shake here.
 */
final class Feel {
  /** What shakes. */
  interface Motor {
    boolean there();

    /** Silence and push, silence and push, in milliseconds. again: over and over, until something else is asked for. */
    void go(long[] pattern, boolean again);

    void stop();
  }

  /** A test puts one of its own here. */
  static Motor made;

  /** What was pressed: a button of the right hand, one of the ones above, the cross, one of the middle, one that he made, one that presses step by step, one of the app. */
  static final int FACE = 0, ABOVE = 1, CROSS = 2, MIDDLE = 3, COMBO = 4, CHAIN = 5, OWN = 6;
  /** How long the push is, next to the one of a button of the right hand. */
  private static final float[] PART = {1, 1.2f, .9f, .75f, 1.35f, .8f, .75f};
  /** How long that one is: off, light, medium and strong. */
  private static final int[] LONG = {0, 22, 36, 56};
  /** With less than this the weight does not even start to move, and with more it is not a button any more. */
  private static final int LEAST = 14, MOST = 84;
  /** The weight goes on turning for some time after it is off. */
  private static final int STILL = 40;
  /** A press shorter than this is one knock, and not two: there is no time for the weight to stop in between. */
  static final int BRIEF = 120;
  /** The games ask for more and less strength, and the motor has only one: in pieces, it is felt less. */
  private static final long[][] TURN = {null, {40, 35}, {25, 60}, {0, 400}};

  private final Context c;
  private final Machine m;
  private final float[] nature;
  private final Motor motor;
  private final HandlerThread thread = new HandlerThread("toque", Process.THREAD_PRIORITY_URGENT_DISPLAY);
  private final Handler hand;
  private int force, sound;
  private boolean back, edge;
  private volatile boolean games;
  /** When the motor is still again. */
  private long quiet;
  /** How hard the game shakes now: 0 to 3. */
  private volatile int turning;
  /** Who has the game in the hands. 0: the screen. */
  private int holder;
  // These are of the thread of the motor.
  private boolean away;
  private Motor far;
  private SoundPool pool;
  private int down, up;

  Feel(Context c, Machine m) {
    this.c = c.getApplicationContext();
    this.m = m;
    nature = nature(m);
    motor = made != null ? made : new Weight((Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE));
    thread.start();
    hand = new Handler(thread.getLooper());
    tell();
  }

  private static final class Weight implements Motor {
    private final Vibrator v;

    Weight(Vibrator v) {
      this.v = v;
    }

    public boolean there() {
      return v != null && v.hasVibrator();
    }

    public void go(long[] pattern, boolean again) {
      if (pattern.length == 2 && !again) v.vibrate(pattern[1]);
      else v.vibrate(pattern, again ? 0 : -1);
    }

    public void stop() {
      v.cancel();
    }
  }

  /** What the buttons of each console were like: how hard they went in and how much was felt when they came back; and their sound: how high, how long, and how much of it is only a knock. */
  private static float[] nature(Machine m) {
    switch (m) {
      case NES: return new float[] {1, .7f, 1250, 5, .5f};
      case SNES: return new float[] {.9f, .66f, 900, 6, .35f};
      case MD: return new float[] {1.15f, .62f, 680, 7, .4f};
      case SMS: return new float[] {1.1f, .7f, 1050, 5, .55f};
      case GG: return new float[] {.9f, .7f, 1400, 4, .45f};
      case GB: return new float[] {.9f, .74f, 1750, 3.5f, .5f};
      case GBC: return new float[] {.86f, .76f, 1950, 3.5f, .45f};
      case GBA: return new float[] {.8f, .8f, 2250, 3, .4f};
      case PS1: return new float[] {.95f, .62f, 780, 6, .25f};
      default: return new float[] {1.35f, .8f, 520, 8, .8f}; // The stick of the Atari cracks.
    }
  }

  // ---- What he chose ---------------------------------------------------------------------------------------

  /** The shelf and the game are two processes, and each one may change it: it is read again every time. */
  static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("toque", Context.MODE_MULTI_PROCESS);
  }

  /** 0: off. 1 to 3: light, medium, strong. */
  static int force(Context c) {
    // Before there were strengths there was only yes or no.
    return prefs(c).getInt("forca", c.getSharedPreferences("controles", Context.MODE_MULTI_PROCESS).getBoolean("treme", true) ? 2 : 0);
  }

  static boolean games(Context c) {
    return prefs(c).getBoolean("jogo", true);
  }

  /** Something of it changed. */
  void tell() {
    SharedPreferences p = prefs(c);
    force = motor.there() ? Math.max(0, Math.min(3, force(c))) : 0;
    back = p.getBoolean("soltar", true);
    edge = p.getBoolean("borda", true);
    games = p.getBoolean("jogo", true);
    sound = p.getInt("clique", 0);
    if (!games) game(0);
    if (sound > 0) hand.post(this::load);
  }

  /** Whether this tablet has what to shake with. */
  boolean there() {
    return motor.there();
  }

  // ---- The buttons -----------------------------------------------------------------------------------------

  /** Of two that go down together, or come back, the one that is felt. -1: none yet. */
  static int stronger(int a, int b) {
    return a < 0 || PART[b] > PART[a] ? b : a;
  }

  void down(int kind) {
    click(false, 1);
    if (force == 0 || turning > 0 && holder == 0) return;
    long ms = ms(PART[kind]);
    // The one that goes step by step knocks twice.
    if (kind == CHAIN) push(0, ms, 55, ms);
    else push(0, ms);
  }

  private long ms(float part) {
    return Math.max(LEAST, Math.min(MOST, Math.round(LONG[force] * part * nature[0])));
  }

  /** held: for how long it was down. */
  void up(int kind, long held) {
    if (held >= BRIEF) click(true, .8f);
    if (back && held >= BRIEF) soft(nature[1] * PART[kind]);
  }

  /** The thumb went from one side of the cross to another. */
  void lean() {
    click(true, .6f);
    soft(.7f);
  }

  /** The finger is slipping off the button. */
  void rim() {
    if (edge) soft(.62f);
  }

  /** One that may be missed: only when the weight is still. */
  private void soft(float part) {
    if (force == 0 || turning > 0 && holder == 0 || SystemClock.uptimeMillis() < quiet) return;
    push(0, ms(part));
  }

  private void push(long... pattern) {
    long all = STILL;
    for (long x : pattern) all += x;
    quiet = SystemClock.uptimeMillis() + all;
    hand.post(() -> motor.go(pattern, false));
  }

  // ---- The games -------------------------------------------------------------------------------------------

  /** s: how much the game shakes the controller now, up to 255. Any thread may say it. */
  void game(int s) {
    int step = !games || s < 20 ? 0 : s < 70 ? 1 : s < 150 ? 2 : 3;
    if (step == turning) return;
    turning = step;
    hand.post(() -> turn(step));
  }

  private void turn(int step) {
    Motor w = away ? far : motor.there() ? motor : null;
    if (w == null) return;
    if (step == 0) w.stop();
    else w.go(TURN[step], true);
  }

  /** Who has the game in the hands: the screen, or a controller, which may have a motor of its own. The one that is on a table does not shake. */
  void hands(InputDevice d) {
    int id = d == null ? 0 : d.getId();
    if (id == holder) return;
    holder = id;
    hand.post(() -> {
      if (turning > 0) turn(0);
      Vibrator v = d == null ? null : d.getVibrator();
      away = d != null;
      far = v != null && v.hasVibrator() ? new Weight(v) : null;
      if (turning > 0) turn(turning);
    });
  }

  void close() {
    hand.post(() -> {
      if (turning > 0) turn(0);
      if (pool != null) pool.release();
      pool = null;
      thread.quit();
    });
  }

  // ---- The sound -------------------------------------------------------------------------------------------

  private void click(boolean up, float much) {
    if (sound == 0) return;
    float v = (sound == 1 ? .28f : .85f) * much;
    hand.post(() -> {
      int id = up ? this.up : down;
      if (pool != null && id != 0) pool.play(id, v, v, 1, 0, 1);
    });
  }

  @SuppressWarnings("deprecation")
  private void load() {
    if (pool != null) return;
    int rate = 44100;
    try {
      // At the rate of the tablet, Android has a shorter way for it to the speaker.
      rate = Integer.parseInt(((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE));
    } catch (NumberFormatException unknown) {
      // The usual one.
    }
    try {
      File a = wave(rate, false), b = wave(rate, true);
      pool = new SoundPool(3, AudioManager.STREAM_MUSIC, 0);
      down = pool.load(a.getPath(), 1);
      up = pool.load(b.getPath(), 1);
    } catch (IOException full) {
      android.util.Log.w("duo", "clique", full);
    }
  }

  private File wave(int rate, boolean up) throws IOException {
    File f = new File(c.getCacheDir(), "clique-" + m.id + "-" + rate + (up ? "-b" : "-a") + ".wav");
    if (f.length() > 100) return f;
    short[] s = sound(m, rate, up);
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    int n = s.length * 2;
    o.write("RIFF".getBytes("US-ASCII"));
    four(o, 36 + n);
    o.write("WAVEfmt ".getBytes("US-ASCII"));
    four(o, 16);
    four(o, 1 | 1 << 16);
    four(o, rate);
    four(o, rate * 2);
    four(o, 2 | 16 << 16);
    o.write("data".getBytes("US-ASCII"));
    four(o, n);
    for (short x : s) {
      o.write(x);
      o.write(x >> 8);
    }
    File t = new File(f.getPath() + "." + Process.myPid());
    try (FileOutputStream out = new FileOutputStream(t)) {
      out.write(o.toByteArray());
    }
    if (!t.renameTo(f)) throw new IOException("clique");
    return f;
  }

  private static void four(ByteArrayOutputStream o, int v) {
    for (int i = 0; i < 4; i++) o.write(v >> 8 * i);
  }

  /** The plastic that hits the bottom, and rings for a moment; and, higher and lighter, when it hits the top. */
  static short[] sound(Machine m, int rate, boolean up) {
    float[] k = nature(m);
    double high = k[2] * (up ? 1.3 : 1), ring = k[3] / 1000 * (up ? .7 : 1), knock = k[4], most = 0, last = 0;
    double[] v = new double[rate * 45 / 1000];
    Random z = new Random(7);
    for (int i = 0; i < v.length; i++) {
      double t = (double) i / rate, body = Math.sin(2 * Math.PI * high * t) * Math.exp(-t / ring) + .45 * Math.sin(2 * Math.PI * high * 2.31 * t) * Math.exp(-t / (ring * .55));
      last += (z.nextDouble() * 2 - 1 - last) * .55;
      v[i] = Math.min(1, t / .0004) * (body * (1 - knock * .6) + 1.5 * knock * last * Math.exp(-t / .0018));
      most = Math.max(most, Math.abs(v[i]));
    }
    short[] s = new short[v.length];
    for (int i = 0; i < s.length; i++) s[i] = (short) Math.round(v[i] / most * 29000 * Math.min(1, (s.length - i) / (rate * .004)));
    return s;
  }
}
