package os.cloudpanels.play;

import android.app.Activity;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.graphics.*;
import android.media.AudioManager;
import android.os.*;
import android.os.Process;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.Awake;
import os.cloudpanels.cloude.Calm;
import os.cloudpanels.cloude.Gate;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;
import os.cloudpanels.cloude.Thrift;

/**
 * The game on the screen. It lives in a process of its own: the engines are not Java and not ours, and if one of them falls, only
 * the game closes. When it ends, the process ends too, and the next game finds everything clean.
 */
public final class Stage extends Activity implements SurfaceHolder.Callback, Pad.Ear {
  /** What comes with the order to open: which game, and how. */
  static final String ID = "id", FILE = "arquivo", MACHINE = "console", TITLE = "titulo", FRESH = "novo", SAFE = "seguro";
  /** What goes back: why it closed, how fast it went, and how many pictures it showed in a second. */
  static final String WHY = "motivo", SPEED = "velocidade", SEEN = "vistas", STUCK = "engasgos";
  /** How careful it is with a game that fell: in the usual way; without threads; and with nothing of what makes it fast. */
  static final int USUAL = 0, CAREFUL = 1, SAFEST = 2;
  static final int DARK = 2, REFUSED = 3;
  private static final int EVERY = 45000;

  Kit k;
  SharedPreferences p;
  Machine m;
  String id, title, engine;
  File folder;
  final double[] facts = new double[6];
  Loop loop;
  Feel feel;
  Pad pad;
  Keys keys;
  boolean six;
  private File game;
  private SurfaceView glass;
  FrameLayout all;
  private Menu menu;
  private View veil;
  private TextView note, meter;
  private final Handler main = new Handler(Looper.getMainLooper());
  /** The disk: what is kept goes there in order, and the last thing before leaving is to wait for it. While the game runs, it comes after everybody else. */
  final ExecutorService disk = Executors.newSingleThreadExecutor(r -> new Thread(r, "guarda"));
  private boolean opened, gone, broken, again;
  /** The picture of the cartridge was chosen here. */
  volatile boolean chosen;
  private long since, played;
  /** For how long it was played before today, in seconds. */
  private int before;
  private int touch, touchMade, sum;
  /** How many discs the game has, and which one is in. */
  volatile int discs, disc;
  /** The buttons that he made, for this console and for this game. */
  List<Combo> combos = new ArrayList<>();
  /** The buttons float over the picture, with no console around them; and what each one does in this game. Null: nobody said it yet. */
  boolean free;
  Plan plan;
  /** What he made of the buttons of this game. Null: he never did anything of them. */
  Dress dress;
  /** What he walks with in it, as in Walk. */
  int walk = Walk.CROSS;
  /** Of the PlayStation: whether the game listens to the sticks now, as Engine.analog says. */
  int listens;
  /** The ANALOG button of the controller was already pressed for him so many times: a game that turns it off again has its reasons. */
  private volatile int presses;
  /** One that the AI made and he did not see yet; and whether it is making one now. */
  Plan made;
  boolean asking;
  /** How many times he pressed each one that says what it does: with a few, he does not need its name any more. */
  Map<String, Integer> used = new HashMap<>();
  private boolean backing, hurry, stay;
  private Awake awake;
  /** Every thing that the engine is told, by the name it has there. */
  final Map<String, String> wishes = new LinkedHashMap<>();
  /** Where the picture is, in points of the screen. */
  final RectF shown = new RectF();
  double fast, seen;
  int counted;
  /** The times that it stood still, by their reason, and the longest: as in play/pace.h. */
  final int[] stuck = new int[6];
  /** How many seconds in a row it was slower than the console. */
  private int slow;

  private final BroadcastReceiver ear =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          // With the lock on, the game waits on the shelf: the lock covers the shelf, and then it comes back by itself.
          if (Intent.ACTION_SCREEN_OFF.equals(i.getAction()) && Gate.set(c)) leave(DARK);
        }
      };

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    again = b != null; // Android closed it while he was elsewhere, and opens it where it was.
    Signs.from(getAssets());
    os.cloudpanels.brisa.Pens.icons();
    Signs.his(Sticker.folder(this));
    Intent i = getIntent();
    id = i.getStringExtra(ID);
    m = Machine.of(i.getStringExtra(MACHINE));
    title = i.getStringExtra(TITLE);
    if (id == null || m == null || i.getStringExtra(FILE) == null) {
      finish();
      return;
    }
    game = new File(i.getStringExtra(FILE));
    folder = new File(Game.root(this), "guardado/" + id);
    folder.mkdirs();
    before = Games.time(folder);
    k = new Kit(this);
    p = getSharedPreferences("controles", MODE_PRIVATE);
    keys = new Keys(p);
    keys.combos = combos = Combo.load(p, m, id);
    six = m == Machine.MD && p.getBoolean("seis-" + id, false);
    free = Plan.floats(p, id);
    plan = Plan.load(p, id, m);
    if (plan == null) plan = Plan.ready(this, game, m);
    dress = Dress.load(p, id);
    used = Plan.used(p, id);
    engine = m.engine(game, p.getBoolean("leve-" + id, false));
    turned(p.getInt("girar", 0));
    setVolumeControlStream(AudioManager.STREAM_MUSIC);
    Window w = getWindow();
    awake = new Awake(this, 2);
    awake.over = this::pause;
    awake.come();
    Thrift.seat(this);
    w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xff000000));
    all = new FrameLayout(this) {
      protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        post(Stage.this::arrange);
      }
    };
    glass = new SurfaceView(this);
    glass.getHolder().addCallback(this);
    all.addView(glass, new FrameLayout.LayoutParams(-1, -1));
    feel = new Feel(this, m);
    pad = new Pad(k, this);
    pad.feel = feel;
    pad.used = used;
    if (m.disc()) pad.leans = (x, y) -> {
      leanX = x;
      leanY = y;
      leans();
    };
    walk = Walk.of(p, id, m, free ? plan : null);
    pad.say();
    all.addView(pad, new FrameLayout.LayoutParams(-1, -1));
    meter = k.text("", 12, 0xffd5e4f5);
    meter.setShadowLayer(3, 0, 1, 0xff000000);
    k.pad(meter, 8, 3);
    all.addView(meter, new FrameLayout.LayoutParams(-2, -2));
    note = k.strong("", 15, Ink.TEXT);
    note.setGravity(Gravity.CENTER);
    note.setMaxWidth(k.dp(430));
    k.pad(note, 18, 11);
    note.setBackground(Ink.box(k.density, 0xe6121b28, 14, 0x40ffffff));
    note.setVisibility(View.GONE);
    all.addView(note, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL));
    veil = veil();
    all.addView(veil, new FrameLayout.LayoutParams(-1, -1));
    menu = new Menu(this);
    setContentView(all);
    Kit.whole(this);
    registerReceiver(ear, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    loop = new Loop();
    loop.feel = feel;
    loop.start();
    loop.post(this::open);
  }

  /** While the console turns on. */
  private View veil() {
    LinearLayout l = k.col();
    l.setGravity(Gravity.CENTER);
    l.setBackgroundColor(0xff06090e);
    l.setClickable(true);
    ProgressBar turn = new ProgressBar(this);
    k.add(l, turn, 46, 46);
    k.gap(l, 20);
    TextView t = k.title(title, 24);
    t.setGravity(Gravity.CENTER);
    k.pad(t, 30, 0);
    k.add(l, t, -2, -2);
    k.gap(l, 6);
    k.add(l, k.text(m.title(), 14, Ink.MUTED), -2, -2);
    return l;
  }

  // ---- The engine ------------------------------------------------------------------------------------------

  /** On the thread of the game. */
  private void open() {
    Games.watch(this, m, engine);
    m.prepare(wishes);
    Look.tell(this, wishes);
    int safe = getIntent().getIntExtra(SAFE, USUAL);
    if (safe != USUAL && m.disc()) for (String part : new String[] {"gpu_thread_rendering", "drc_thread", "spu_thread"}) wishes.put("pcsx_rearmed_" + part, "disabled");
    if (safe == SAFEST || safe != USUAL && !m.disc()) {
      wishes.put("gpsp_drc", "disabled");
      wishes.put("picodrive_drc", "disabled");
      wishes.put("pcsx_rearmed_drc", "disabled");
      Engine.plain(true);
    }
    for (Map.Entry<String, String> e : wishes.entrySet()) Engine.option(e.getKey(), e.getValue());
    File sys = new File(Game.root(this), "sistema");
    sys.mkdirs();
    if (m.disc()) which();
    int bad = Engine.open(getApplicationInfo().nativeLibraryDir + "/lib" + engine + ".so", game.getPath(), sys.getPath(), folder.getPath());
    if (bad != 0) {
      main.post(() -> refused(bad));
      return;
    }
    if (m.disc()) {
      int n = Engine.discs();
      discs = n / 1000;
      disc = n % 1000;
    }
    byte[] battery = Games.read(new File(folder, "bateria.sav")), clock = Games.read(new File(folder, "relogio.rtc"));
    if (battery == null) battery = other();
    if (battery != null) Engine.remind(0, battery);
    if (clock != null) Engine.remind(1, clock);
    sum = Engine.sum(0);
    Engine.run(1, true);
    if (again || !getIntent().getBooleanExtra(FRESH, false)) {
      byte[] state = Moment.read(new File(folder, "auto.mom"), engine);
      if (state != null && Engine.back(state)) Engine.run(1, true);
    }
    Engine.combos(Combo.all(chains()));
    Engine.facts(facts);
    AudioManager a = (AudioManager) getSystemService(AUDIO_SERVICE);
    int rate = number(a.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE), 44100), burst = number(a.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER), 1024);
    Engine.start(getWindowManager().getDefaultDisplay().getRefreshRate(), rate, burst, p.getBoolean("voltar", true) && !m.disc() ? 8 : 0);
    Engine.rest(true);
    main.post(this::opened);
  }

  /** It begins with the disc that was in when he left: the moment of then says which. */
  private void which() {
    int i = again || !getIntent().getBooleanExtra(FRESH, false) ? Moment.disc(new File(folder, "auto.mom")) : 0;
    if (i <= 0) return;
    // The list has the file of each one. Without a list, they are all in the same file.
    byte[] list = game.getName().endsWith(".m3u") ? Games.read(game) : null;
    String[] l = list == null ? null : new String(list, java.nio.charset.Charset.forName("UTF-8")).split("\n");
    Engine.first(i, l == null ? game.getPath() : i < l.length ? l[i] : "");
  }

  /** Another disc goes in. */
  void insert(int i) {
    loop.post(() -> {
      boolean ok = change(i);
      main.post(() -> say(ok ? T.s("Disc {0} is in", i + 1) : T.s("This disc could not be read.")));
    });
  }

  /** The same, on the thread of the game. */
  boolean change(int i) {
    if (!Engine.disc(i)) return false;
    disc = i;
    return true;
  }

  /** Of which engine a moment is, and with which disc in. */
  String kind() {
    return m.disc() ? engine + "#" + disc : engine;
  }

  /** What another program had saved of this game, when it is beside the file, with the same name. */
  private byte[] other() {
    String name = game.getPath(), bare = name.substring(0, Math.max(name.lastIndexOf('/') + 1, name.lastIndexOf('.')));
    for (String e : new String[] {".srm", ".sav", ".SRM", ".SAV", ".mcr", ".mcd", ".MCR", ".MCD"}) {
      File f = new File(bare + e);
      if (f.length() >= 128 && f.length() <= 1 << 18) return Games.read(f);
    }
    return null;
  }

  /** Something of them changed: it is kept, and the engine is told. */
  void combined() {
    Combo.save(p, m, id, combos);
    chained();
  }

  /** What the engine has to press by itself: the ones that he made, and after them the ones of the plan of this game. */
  private List<Combo> chains() {
    List<Combo> l = new ArrayList<>(combos);
    if (free && plan != null) l.addAll(plan.chains());
    return l;
  }

  private void chained() {
    int[] all = Combo.all(chains());
    loop.post(() -> Engine.combos(all));
  }

  // ---- The buttons of this game ------------------------------------------------------------------------------

  /** The ones of the console, or the ones that float. Only in this game. */
  void floats(boolean yes) {
    free = yes;
    Plan.floats(p, id, yes);
    chained();
    arrange();
  }

  // ---- The controller that he makes ----------------------------------------------------------------------------

  /** From now on the buttons of this game are only of this game, and float, for each one to have its drawing. */
  void own() {
    if (dress == null) {
      if (plan == null) Layout.own(p, m, six, id);
      dress = new Dress();
      dress.save(p, id);
    }
    if (free) arrange();
    else floats(true);
  }

  /** The look of one button: which, as in Dress.id. Null for what stays as it is. */
  void dressed(String which, String sign, String name, Integer color) {
    if (dress == null || pad.layout == null) return;
    // One that was hidden, and now has a drawing, is to be used.
    if (sign != null) for (Layout.Key b : pad.layout.keys) if (Dress.fits(b) && Dress.id(b).equals(which)) b.on = true;
    pad.layout.save(p);
    dress.put(which, sign, name, color);
    dress.save(p, id);
    arrange();
    pad.layout.save(p);
    if (pad.bench instanceof Workbench) ((Workbench) pad.bench).again(which);
  }

  /** The buttons as they came. drawings: also without what he chose for them. */
  void undressed(boolean drawings) {
    if (drawings && dress != null) {
      dress.clear();
      dress.save(p, id);
    }
    Layout.forgetAll(p, id);
    arrange();
    if (pad.bench instanceof Workbench) ((Workbench) pad.bench).again(null);
  }

  private static final int PICTURE = 72;

  /** Any picture of the tablet, for this button. */
  void picture(String which) {
    // Android may close the game while he looks for it.
    p.edit().putString("espera-desenho", which).commit();
    for (String act : new String[] {Intent.ACTION_GET_CONTENT, Intent.ACTION_OPEN_DOCUMENT})
      try {
        startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICTURE);
        return;
      } catch (RuntimeException refused) {
        android.util.Log.w("duo", "desenho", refused);
      }
    k.toast(T.s("This part is not in the app."));
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    String which = what == PICTURE ? p.getString("espera-desenho", null) : null;
    if (which == null) return;
    p.edit().remove("espera-desenho").commit();
    if (result != RESULT_OK || i == null || i.getData() == null) return;
    android.net.Uri from = i.getData();
    disk.execute(() -> {
      Bitmap b = null;
      try {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(from)) {
          BitmapFactory.decodeStream(in, null, o);
        }
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 340) o.inSampleSize *= 2;
        try (InputStream in = getContentResolver().openInputStream(from)) {
          b = BitmapFactory.decodeStream(in, null, o);
        }
      } catch (Exception | OutOfMemoryError e) {
        android.util.Log.w("duo", "desenho", e);
      }
      Bitmap it = b;
      runOnUiThread(() -> {
        if (it != null) stick(which, it);
        else k.toast(T.s("This picture does not open."));
      });
    });
  }

  /** A picture becomes the drawing of this button. */
  void stick(String which, Bitmap b) {
    disk.execute(() -> {
      String s = null;
      try {
        s = Sticker.keep(this, b);
      } catch (IOException | OutOfMemoryError e) {
        android.util.Log.w("duo", "desenho", e);
      }
      String sign = s;
      runOnUiThread(() -> {
        if (sign == null) k.toast(T.s("There is nothing in this picture to cut out."));
        else {
          if (dress == null) own();
          dressed(which, sign, null, null);
        }
      });
    });
  }

  /** From now on the buttons of this game are these. Null: they go away. */
  void planned(Plan q) {
    // What the AI makes now is seen as it made it.
    if (dress != null) {
      Dress.forget(p, id);
      dress = null;
    }
    Plan.save(p, id, m, q);
    plan = q != null ? q : Plan.ready(this, game, m);
    if (q == null) Layout.forgetAll(p, id);
    else {
      if (m == Machine.MD && q.six != six) {
        six = q.six;
        p.edit().putBoolean("seis-" + id, six).commit();
        Look.tell(this, wishes);
        loop.post(() -> Engine.option("picodrive_input1", wishes.get("picodrive_input1")));
      }
    }
    presses = 0;
    floats(q != null);
  }

  /** Which controller the game finds: the one with motors and sticks, or the plain one. */
  void shaken() {
    if (!m.disc()) return;
    Look.tell(this, wishes);
    loop.post(() -> {
      for (String key : new String[] {"host_stick", "pcsx_rearmed_vibration", "host_dualshock"}) Engine.option(key, wishes.get(key));
    });
  }

  /** Whether the ANALOG button of the controller is to be pressed in this game: as he said; or as the AI said, where the game does not do it by itself. */
  boolean analog() {
    return p.getBoolean("analogico-" + id, free && plan != null && plan.analog);
  }

  void analog(boolean yes) {
    p.edit().putBoolean("analogico-" + id, yes).commit();
    presses = 0;
    loop.post(() -> {
      Engine.analog(yes ? 1 : 0);
      listen();
    });
  }

  /** On the thread of the game, now and then: whether it listens to the sticks. */
  private void listen() {
    if (!m.disc() || broken) return;
    int v = Engine.analog(-1);
    boolean knows = (v & 2) != 0, said = p.contains("analogico-" + id);
    if ((v & 5) == 4 && analog() && (said || !knows) && presses < 3) {
      presses++;
      v = Engine.analog(1);
    }
    int now = v;
    if (now != listens) main.post(() -> heard(now));
  }

  private void heard(int v) {
    if (gone) return;
    boolean begins = (v & 1) != 0 && (listens & 1) == 0;
    listens = v;
    pad.gentle = keys.analog = (v & 1) != 0;
    if (!begins || p.getBoolean("disse-analogico-" + id, false)) return;
    // Once for each game: it is worth knowing.
    p.edit().putBoolean("disse-analogico-" + id, true).commit();
    say(Walk.stick(walk) || pad.hidden() ? T.s("This game uses the analog stick: push it a little to go slowly, and all the way to run.") : T.s("This game uses the analog stick. It is in the menu, in Controller."));
  }

  private int leanX, leanY;

  /** The stick of the screen comes before the one of the controller. */
  private void leans() {
    if (!m.disc()) return;
    boolean mine = leanX != 0 || leanY != 0;
    int[] o = keys.sticks;
    Engine.lean(mine ? leanX : o[0], mine ? leanY : o[1], o[2], o[3]);
  }

  /** What the public collection of covers calls this game, when it knows it. */
  String known() {
    String s = getSharedPreferences("capas", 0).getString(id, "");
    return s.startsWith("=") ? s.substring(s.lastIndexOf('/') + 1) : "";
  }

  /** For whoever needs a row of names to choose from. */
  View choices(String[] names, int on, Kit.Pick pick) {
    return menu.choices(names, on, pick);
  }

  private static int number(String s, int other) {
    try {
      int n = Integer.parseInt(s);
      return n > 0 ? n : other;
    } catch (NumberFormatException e) {
      return other;
    }
  }

  private void opened() {
    if (gone) return;
    opened = true;
    arrange();
    veil.animate().alpha(0).setDuration(260).withEndAction(() -> all.removeView(veil));
    if (getIntent().getIntExtra(SAFE, USUAL) != USUAL) say(T.s("This is the safe way: slower, but it holds. The next time, it opens in the usual way again."));
    if (stay) return;
    play();
  }

  private void refused(int why) {
    if (gone) return;
    broken = true;
    Kit.Sheet s = k.sheet(T.s("This game did not open"));
    s.say(why == 2 ? T.s("The file is not in its place, or it could not be read. Check that the memory card is in.") : why == 1 ? T.s("The engine of this console did not start on this device.") : T.s("The file may be incomplete, or be of another console. Try another copy of the same game."));
    s.go(T.s("Back to the shelf"), "back", Kit.MAIN, () -> {});
    s.onClose = () -> leave(REFUSED);
    s.show();
  }

  // ---- Playing and stopping -------------------------------------------------------------------------------

  boolean playing() {
    return since > 0;
  }

  void play() {
    if (!opened || gone || since > 0) return;
    since = SystemClock.elapsedRealtime();
    disk.execute(() -> {
      Calm.playing(this, true);
      Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
    });
    ((AudioManager) getSystemService(AUDIO_SERVICE)).requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
    awake.come();
    pad.again();
    loop.rest(false);
    pad.lamp(true);
    main.removeCallbacks(tick);
    main.postDelayed(tick, 1000);
    // How fast it goes is counted from now, and not from before it stopped.
    loop.post(() -> {
      Engine.meter(numbers);
      measured = SystemClock.elapsedRealtime();
    });
  }

  private final AudioManager.OnAudioFocusChangeListener focus = what -> {
    if (what == AudioManager.AUDIOFOCUS_LOSS || what == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) main.post(this::pause);
  };

  /** The game stops, with everything kept; the picture stays. */
  void rest() {
    if (since > 0) played += SystemClock.elapsedRealtime() - since;
    since = 0;
    pad.release();
    keys.release();
    held();
    leans();
    loop.speed = 1;
    loop.back = backing = hurry = false;
    loop.rest(true);
    pad.lamp(false);
    awake.leave();
    main.removeCallbacks(tick);
    if ((plan != null || dress != null) && free) Plan.used(p, id, used);
    disk.execute(() -> Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT));
    keep();
    disk.execute(() -> Calm.playing(this, false));
  }

  void pause() {
    if (!opened || gone || menu.on() || pad.bench != null) return;
    rest();
    menu.open();
  }

  private long last;
  private final int[] numbers = new int[15];
  private String told = "";

  /** Once a second: how it goes; and now and then, what the cartridge keeps. */
  private final Runnable tick = new Runnable() {
    public void run() {
      if (since == 0) return;
      main.postDelayed(this, 1000);
      long now = SystemClock.elapsedRealtime();
      if (now - last > (m.disc() ? 3 * EVERY : EVERY)) { // A moment of a disc is large.
        last = now;
        keep();
      }
      loop.post(() -> {
        listen();
        Engine.meter(numbers);
        long at = SystemClock.elapsedRealtime();
        double each = facts[0] > 0 ? facts[0] : 60, second = (at - measured) / 1000.0, v = measured > 0 ? numbers[0] / second / each : 0;
        measured = at;
        if (v <= 0 || loop.speed > 1 || loop.back) return;
        fast += v;
        seen += numbers[1] / second;
        counted++;
        // As it begins, it is still finding its pace.
        if (counted > 3) {
          for (int i = 0; i < 4; i++) stuck[i] += numbers[9 + i];
          if (numbers[13] > stuck[4]) {
            stuck[4] = numbers[13];
            stuck[5] = numbers[14];
          }
          slow = v < .94 ? slow + 1 : 0;
          if (slow == 5) main.post(Stage.this::lighter);
        }
        String s = p.getBoolean("medidor", false) ? T.s("{0}%   {1} a second   {2} ms", Math.round(Math.min(1.02, v) * 100), numbers[1], String.format(T.locale, "%.1f", numbers[3] / 1000.0)) : "";
        if (!s.equals(told)) main.post(() -> meter.setText(told = s));
      });
    }
  };

  /** Some seconds in a row slower than the console: what is only for the eye and for the ear gets lighter, unless he already said how he wants it. */
  private void lighter() {
    if (!m.disc() || p.contains("leve-" + id) || since == 0) return;
    p.edit().putBoolean("leve-" + id, true).commit();
    lightened();
    say(T.s("This game is heavy for the tablet: its sound and picture got lighter, so that it runs better. It is in the menu, in Speed."));
  }

  /** He, or the game, changed how much there is of sound and picture. */
  void lightened() {
    Look.tell(this, wishes);
    loop.post(() -> {
      for (String key : new String[] {"spu_reverb", "spu_interpolation", "dithering"}) Engine.option("pcsx_rearmed_" + key, wishes.get("pcsx_rearmed_" + key));
    });
  }
  private long measured;

  /** The battery of the cartridge when it changed, and the moment of now, to come back to. */
  void keep() {
    if (!opened || broken) return;
    int time = before + (int) ((played + (since > 0 ? SystemClock.elapsedRealtime() - since : 0)) / 1000);
    loop.post(() -> {
      int n = Engine.sum(0);
      byte[] battery = n != sum ? Engine.memory(0) : null, clock = Engine.memory(1), state = state();
      sum = n;
      Bitmap b = shot();
      String kind = kind();
      disk.execute(() -> {
        try {
          if (battery != null) Moment.bytes(new File(folder, "bateria.sav"), battery);
          if (clock != null) Moment.bytes(new File(folder, "relogio.rtc"), clock);
          if (state != null) Moment.write(new File(folder, "auto.mom"), kind, state, b);
          Games.time(folder, time);
        } catch (IOException full) {
          main.post(() -> say(T.s("There is no room on the tablet to save the game.")));
        } finally {
          if (state != null) box.set(state);
        }
      });
    });
  }

  /** Where a moment waits to be written. The one of a disc is large, and on this Android each new one makes everything stop for a while. */
  private final java.util.concurrent.atomic.AtomicReference<byte[]> box = new java.util.concurrent.atomic.AtomicReference<>();

  /** Both on the thread of the game. */
  byte[] state() {
    Engine.facts(facts);
    int n = (int) facts[5];
    if (n <= 0 || n > 32 << 20) return null;
    byte[] b = box.getAndSet(null);
    if (b == null || b.length != n) b = new byte[n];
    return Engine.keep(b) ? b : null;
  }

  Bitmap shot() {
    Engine.facts(facts);
    int w = (int) facts[3], h = (int) facts[4];
    if (w <= 0 || h <= 0) return null;
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
    return Engine.shot(b) ? b : null;
  }

  // ---- Where things are --------------------------------------------------------------------------------------

  /** How much the buttons show over the picture. The ones that float are clear already. */
  int strength() {
    return p.getInt(free ? "forca-livre" : "forca", free ? 92 : 62);
  }

  void turned(int how) {
    setRequestedOrientation(how == 1 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT : how == 2 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE : ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
  }

  void arrange() {
    int w = all.getWidth(), h = all.getHeight();
    if (w == 0 || h == 0 || gone) return;
    boolean turns = pad.bench != null && pad.layout != null && pad.layout.land != w > h;
    if (turns && pad.bench instanceof Workbench) pad.layout.save(p); // What he was moving stays, on the side where it was.
    float d = k.density, aspect = facts[2] > .3 ? (float) facts[2] : 4 / 3f;
    boolean land = w > h;
    int how = p.getInt("proporcao", 0);
    float mostW = land ? w : w - 32 * d, mostH = land ? h : Math.min(h * .46f, h - 520 * d), pw = Math.min(mostW, mostH * aspect), ph = pw / aspect;
    if (how == 1 && facts[3] > 0) {
      // Each point of the console is the same whole number of points of the tablet.
      float n = Math.max(1, (float) Math.floor(Math.min(mostW / facts[3], mostH / facts[4])));
      pw = (float) facts[3] * n;
      ph = (float) facts[4] * n;
    } else if (how == 2) {
      pw = mostW;
      ph = land ? mostH : Math.min(mostH, mostW * 3 / 4);
    }
    pw = Math.round(pw);
    ph = Math.round(ph);
    float left = Math.round((w - pw) / 2), top = land ? Math.round((h - ph) / 2) : Math.round(34 * d);
    shown.set(left, top, left + pw, top + ph);
    FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) glass.getLayoutParams();
    int gw = land ? w : (int) pw, gh = land ? h : (int) ph;
    at.leftMargin = land ? 0 : (int) left;
    at.topMargin = land ? 0 : (int) top;
    at.width = gw;
    at.height = gh;
    at.gravity = Gravity.LEFT | Gravity.TOP;
    glass.setLayoutParams(at);
    walk = Walk.of(p, id, m, free ? plan : null);
    Layout l = new Layout(m, land, free && plan != null ? plan.six : six, w / d, h / d, (shown.bottom + 50 * d) / d, combos, free, plan, id, Grip.read(p, land), walk, dress);
    l.load(p);
    pad.still = !Walk.comes(p, free, walk);
    pad.gentle = (listens & 1) != 0;
    pad.names = p.getInt("nomes", 0);
    pad.set(l, Skin.of(p.getString("material", "noite")), shown, strength() / 100f);
    int x = land ? (int) left : 0, y = land ? (int) top : 0, pww = (int) pw, phh = (int) ph;
    int filter = Look.filter(p, m);
    boolean glow = p.getBoolean("luz", true);
    loop.post(() -> {
      Engine.place(x, y, pww, phh);
      Engine.look(filter, glow);
    });
    loop.redraw();
    FrameLayout.LayoutParams q = (FrameLayout.LayoutParams) meter.getLayoutParams();
    q.gravity = land ? Gravity.TOP | Gravity.CENTER_HORIZONTAL : Gravity.TOP | Gravity.RIGHT;
    q.topMargin = land ? 2 : (int) (shown.bottom + 15 * d);
    q.rightMargin = land ? 0 : (int) (w - shown.right + 8 * d);
    meter.setLayoutParams(q);
    q = (FrameLayout.LayoutParams) note.getLayoutParams();
    q.topMargin = (int) (shown.top + 18 * d);
    note.setLayoutParams(q);
    menu.turned();
    if (turns) pad.bench.turned();
  }

  public void surfaceCreated(SurfaceHolder h) {}

  public void surfaceChanged(SurfaceHolder h, int format, int w, int hh) {
    loop.surface(h.getSurface());
    loop.redraw();
  }

  public void surfaceDestroyed(SurfaceHolder h) {
    loop.surface(null);
  }

  // ---- The buttons ---------------------------------------------------------------------------------------------

  public void held(int bits, int made) {
    touch = bits;
    touchMade = made;
    held();
  }

  private void held() {
    int all = m.disc() ? -1 : (1 << Machine.L3) - 1; // The sticks that are also buttons are only of the PlayStation.
    Engine.pad(0, touch | keys.held(0) & all, touchMade | keys.made(0));
    Engine.pad(1, keys.held(1) & all, keys.made(1));
  }

  public void act(int what, boolean down) {
    switch (what) {
      case Layout.MENU:
        if (down) main.post(this::pause);
        break;
      case Layout.BACK:
        back(down);
        break;
      case Layout.FAST:
        hurry(down);
        break;
      case Layout.KEEP:
        if (down) quick();
        break;
    }
  }

  private void back(boolean yes) {
    if (backing == yes || !playing()) return;
    backing = loop.back = yes;
    if (!yes) {
      note.setVisibility(View.GONE);
      return;
    }
    say(p.getBoolean("voltar", true) ? T.s("Going back in time") : T.s("Going back in time is off, in the menu, Speed."), !p.getBoolean("voltar", true));
  }

  private void hurry(boolean yes) {
    if (hurry == yes || !playing()) return;
    hurry = yes;
    loop.speed = yes ? p.getInt("pressa", 3) : 1;
    if (yes) say(T.s("{0} times faster", loop.speed), false);
    else note.setVisibility(View.GONE);
  }

  /** The button that saves without opening anything. */
  private void quick() {
    if (!playing()) return;
    loop.post(() -> {
      byte[] state = state();
      Bitmap b = shot();
      String kind = kind();
      if (state == null) return;
      disk.execute(() -> {
        try {
          Moment.write(new File(folder, "1.mom"), kind, state, b);
          main.post(() -> say(T.s("Saved in place 1")));
        } catch (IOException full) {
          main.post(() -> say(T.s("There is no room on the tablet to save the game.")));
        }
      });
    });
  }

  private final Runnable quiet = () -> note.setVisibility(View.GONE);

  void say(String s) {
    say(s, true);
  }

  /** The same, also when the menu is over the game. */
  void tell(String s) {
    if (menu.on()) k.toast(s);
    else say(s);
  }

  private void say(String s, boolean passes) {
    note.setText(s);
    note.setVisibility(View.VISIBLE);
    main.removeCallbacks(quiet);
    if (passes) main.postDelayed(quiet, Math.min(6000, 1500 + 50 * s.length())); // As long as it takes to be read.
  }

  public boolean dispatchTouchEvent(MotionEvent e) {
    awake.touched();
    return super.dispatchTouchEvent(e);
  }

  public boolean dispatchKeyEvent(KeyEvent e) {
    awake.touched();
    if (gone || !opened) return super.dispatchKeyEvent(e);
    int code = e.getKeyCode();
    if (pad.bench != null) return super.dispatchKeyEvent(e);
    if (menu.on()) return menu.key(e) || super.dispatchKeyEvent(e);
    if (code == KeyEvent.KEYCODE_BUTTON_MODE || code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_ESCAPE) {
      if (e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0) pause();
      return true;
    }
    if (keys.key(e)) {
      felt(e.getDevice());
      return true;
    }
    return super.dispatchKeyEvent(e);
  }

  public boolean dispatchGenericMotionEvent(MotionEvent e) {
    awake.touched();
    if (gone || !opened || pad.bench != null) return super.dispatchGenericMotionEvent(e);
    if (menu.on()) return menu.motion(e) || super.dispatchGenericMotionEvent(e);
    if (keys.motion(e)) {
      felt(e.getDevice());
      return true;
    }
    return super.dispatchGenericMotionEvent(e);
  }

  /** The two triggers are time and speed, and the two buttons of the middle together are the menu. */
  private void felt(InputDevice d) {
    int n = keys.held(0), both = 1 << Machine.SELECT | 1 << Machine.START;
    if ((n & both) == both) {
      pause();
      return;
    }
    if (m != Machine.ATARI && !m.disc()) {
      back((n >> Machine.L2 & 1) != 0);
      hurry((n >> Machine.R2 & 1) != 0);
    }
    pad.hide(true);
    feel.hands(d);
    held();
    leans();
  }

  public void onBackPressed() {
    if (veil.getParent() != null && !opened) leave(0);
    else if (pad.bench != null) pad.bench.leave();
    else if (menu.on()) menu.back();
    else pause();
  }

  // ---- Coming and going ------------------------------------------------------------------------------------------

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    stay = false;
    // It finished opening while nobody was looking.
    if (opened && since == 0 && menu != null && !menu.on()) play();
  }

  protected void onPause() {
    super.onPause();
    if (gone) return;
    stay = !opened;
    pause();
  }

  protected void onStop() {
    super.onStop();
    settle(3000);
  }

  public void onWindowFocusChanged(boolean yes) {
    super.onWindowFocusChanged(yes);
    if (yes) Kit.whole(this);
  }

  public void onConfigurationChanged(android.content.res.Configuration c) {
    super.onConfigurationChanged(c);
    if (k != null) k.turned();
  }

  /** Until everything asked for before is on the disk. */
  private void settle(long ms) {
    if (loop == null) return;
    loop.now(() -> {}, ms);
    try {
      disk.submit(() -> {}).get(ms, TimeUnit.MILLISECONDS);
    } catch (Exception late) {
      android.util.Log.w("duo", "guarda lenta");
    }
  }

  void leave(int why) {
    if (gone) return;
    if (since > 0) rest();
    gone = true;
    settle(4000);
    Intent back = new Intent().putExtra(ID, id).putExtra(WHY, why);
    if (chosen) back.putExtra("capa", true);
    if (counted > 5) back.putExtra(SPEED, (int) Math.round(100 * fast / counted)).putExtra(SEEN, (int) Math.round(seen / counted)).putExtra(STUCK, stuck);
    setResult(RESULT_OK, back);
    if (why != DARK) Gate.left(this);
    finish();
    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
  }

  protected void onDestroy() {
    super.onDestroy();
    if (k != null) k.closeAll();
    if (loop == null) return;
    unregisterReceiver(ear);
    ((AudioManager) getSystemService(AUDIO_SERVICE)).abandonAudioFocus(focus);
    gone = true;
    feel.close();
    loop.quit();
    disk.shutdown();
    // The engines keep things of their own between one game and another: a new process has none of them.
    new Thread("fim") {
      public void run() {
        try {
          loop.join(2500);
          disk.awaitTermination(4, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
          // Then it is now.
        }
        Process.killProcess(Process.myPid());
      }
    }.start();
  }
}
