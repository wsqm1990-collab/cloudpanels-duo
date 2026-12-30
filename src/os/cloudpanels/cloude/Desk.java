package os.cloudpanels.cloude;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.content.*;
import android.net.ConnectivityManager;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import os.cloudpanels.duo.lite.R;
import os.cloudpanels.notes.Days;
import os.cloudpanels.notes.Store;
import os.cloudpanels.play.Booth;
import os.cloudpanels.play.Film;
import os.cloudpanels.play.Games;
import os.cloudpanels.play.Touch;
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Shelves;
import os.cloudpanels.reader.Together;
import os.cloudpanels.reader.Updater;

/** What the tablet shows when it is turned on: the hour, and the way back to what one was doing. */
public final class Desk extends Activity {
  private static final int START = 0, SETTINGS = 1, TOUR = 2, TONGUE = 3;
  private Kit k;
  private SharedPreferences pref, reading;
  private Together together;
  private int page;
  private boolean active;
  private Tour tour;
  private TextView clock, date, news;
  private Read read;
  private Draw draw;
  private Write write;
  private Play play;
  private final BroadcastReceiver ear =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (Intent.ACTION_TIME_TICK.equals(i.getAction()) || Intent.ACTION_TIME_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
            Clock.mend(c);
            tick();
            return;
          }
          // With the tablet just turned on, this screen is here before the Wi-Fi.
          if (page == START) fill();
          if (Health.calm() || !Updater.online(c)) return;
          together.visit();
          if (page < TOUR) Care.news(Desk.this, Desk.this::fill);
        }
      };

  protected void onCreate(Bundle state) {
    super.onCreate(state);
    Health.watch(this);
    os.cloudpanels.notes.Pictures.ready();
    k = new Kit(this);
    pref = getSharedPreferences("prefs", MODE_PRIVATE);
    reading = getSharedPreferences("independent", MODE_PRIVATE);
    together = Together.of(this);
    if (!reading.contains("vol")) reading.edit().putBoolean("vol", true).apply();
    if (!pref.contains("dedicated")) pref.edit().putBoolean("dedicated", true).apply();
    if (!T.chosen(this)) tongue();
    else open(state != null && state.getInt("page") == SETTINGS || "ajustes".equals(getIntent().getStringExtra("destino")));
    Health.wake(this);
  }

  private void open(boolean settings) {
    if (!pref.getBoolean("tour060", false) || "tutorial".equals(getIntent().getStringExtra("destino"))) tour();
    else if (settings) settings();
    else start();
    getIntent().removeExtra("destino");
  }

  /** Before anything else is said. */
  private void tongue() {
    page = TONGUE;
    root(Tongue.first(k, () -> open(false)));
  }

  protected void onSaveInstanceState(Bundle b) {
    b.putInt("page", page);
    super.onSaveInstanceState(b);
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    k.closeAll();
    if (page == TONGUE) return;
    if ("tutorial".equals(i.getStringExtra("destino"))) {
      i.removeExtra("destino");
      tour();
    } else if ("ajustes".equals(i.getStringExtra("destino"))) {
      i.removeExtra("destino");
      settings();
    } else if (page != START && !(page == TOUR && i.getBooleanExtra("voltou", false))) start();
    else Kit.whole(this);
  }

  protected void onResume() {
    super.onResume();
    active = true;
    Kit.whole(this);
    Light.warm(this);
    IntentFilter f = new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION);
    f.addAction(Intent.ACTION_TIME_TICK);
    f.addAction(Intent.ACTION_TIME_CHANGED);
    f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    registerReceiver(ear, f);
    together.onChange = this::fill;
    if (!Health.calm()) {
      Games.of(this).hear(this::fill);
      together.visit();
      Shelves.of(this).warm();
      if (page < TOUR) Care.news(this, this::fill);
    }
    if (page == START) {
      tick();
      fill();
    } else if (page == SETTINGS) settings();
  }

  protected void onPause() {
    unregisterReceiver(ear);
    active = false;
    together.onChange = null;
    together.leave();
    if (!Health.calm()) Games.of(this).hear(null);
    super.onPause();
  }

  protected void onDestroy() {
    k.closeAll();
    super.onDestroy();
  }

  public void onWindowFocusChanged(boolean yes) {
    super.onWindowFocusChanged(yes);
    if (yes) Kit.whole(this);
  }

  public void onConfigurationChanged(android.content.res.Configuration c) {
    super.onConfigurationChanged(c);
    if (page == START) start();
    else if (page == SETTINGS) settings();
    else if (page == TONGUE) tongue();
    else tour.turned();
    k.turned();
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (what == Smith.PICTURE && result == RESULT_OK && i != null && i.getData() != null) Smith.came(k, i.getData());
  }

  public void onBackPressed() {
    if (page == TOUR) {
      if (!tour.back()) start();
    } else if (page == SETTINGS) start();
    else if (page == TONGUE || !Care.home(this)) super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (key == KeyEvent.KEYCODE_MENU && e.getRepeatCount() == 0 && page < TOUR) {
      if (k.open.isEmpty()) Quick.panel(k, page == SETTINGS ? null : this::settings);
      else k.closeAll();
      return true;
    }
    return super.onKeyDown(key, e);
  }

  private void root(View v) {
    v.setBackgroundColor(0xff0a1018);
    setContentView(v);
    Kit.whole(this);
    Light.warm(this);
  }

  /** The tutorial: by itself the first time, and whenever it is asked for. */
  private void tour() {
    page = TOUR;
    // Who already saw the first one goes straight to what is new.
    boolean before = pref.getBoolean("tour050", false), seen = before && !pref.getBoolean("tour060", false);
    SharedPreferences.Editor e = pref.edit().putBoolean("tour050", true).putBoolean("tour060", true);
    if (!before) e.putInt("novidade", NEWS);
    e.apply();
    tour = new Tour(k, this::start);
    root(tour.view());
    if (seen) tour.go(5);
  }

  private void go(String activity, String where) {
    try {
      startActivity(new Intent().setClassName(this, activity).putExtra("destino", where));
      overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    } catch (ActivityNotFoundException e) {
      k.toast(T.s("This part is not in the app."));
    }
  }

  private static final int NEWS = 190;

  /** What came with this version, told once to who was here before it. */
  private void once() {
    int seen = pref.getInt("novidade", 0);
    if (!active || page != START || Health.calm() || seen >= NEWS || !k.open.isEmpty() || Gate.isShut()) return;
    // Who skipped a version hears of that one first, and of this one the next time.
    pref.edit().putInt("novidade", seen < 110 ? 110 : seen < 120 ? 120 : seen < 130 ? 130 : seen < 140 ? 140 : seen < 150 ? 150 : seen < 160 ? 160 : seen < 170 ? 170 : seen < 180 ? 180 : NEWS).apply();
    if (seen >= 180) {
      Kit.Sheet s = k.sheet(T.s("New: a controller that you make"));
      k.add(s.body, new Film(this, Film.CRAFT, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("In each game, tap a button and choose its drawing: a fist for the A that hits, someone jumping for the B. Then drag it to where you want it, and pinch it to make it larger."));
      s.say(T.s("A drawing that you made in Draw can be a button too."));
      s.say(T.s("Open a game, and in its menu tap Controller."));
      s.go(T.s("See the shelf"), "pad", Kit.MAIN, () -> toPlay(""));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.show();
      return;
    }
    if (seen >= 170) {
      Kit.Sheet s = k.sheet(T.s("New: everything goes with your finger"));
      k.add(s.body, new Clip(k).show(Films.GLIDE, T.s("The page and the drawing go with the fingers")), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("Comics: the page goes with your finger, glides when you let go, and always has its true colors."));
      s.say(T.s("Drawing: with two fingers, the sheet comes near, moves and turns at once."));
      s.say(T.s("PlayStation: the game has the whole tablet for itself, and the rest waits while you play."));
      s.go(T.s("Open the comics"), "book", Kit.MAIN, () -> toRead(""));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.show();
      return;
    }
    if (seen >= 160) {
      Kit.Sheet s = k.sheet(T.s("New: you choose how to walk"));
      k.add(s.body, new Film(this, Film.WALK, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("In each game you choose how to walk: with the cross, with the stick, which stays in its place, or with both. On the PlayStation the stick is real: push it a little to go slowly, and all the way to run."));
      s.go(T.s("See the shelf"), "pad", Kit.MAIN, () -> toPlay(""));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("Open a game, and in its menu tap Controller."));
      s.show();
      return;
    }
    if (seen >= 150) {
      Kit.Sheet s = k.sheet(T.s("New: buttons made for each game"));
      k.add(s.body, new Film(this, Film.AIR, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("The AI finds out which game it is and makes buttons that show what each one does, around your thumbs. The free games that came with the app already have theirs."));
      s.go(T.s("See the shelf"), "pad", Kit.MAIN, () -> toPlay(""));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("Open a game, and in its menu tap Controller."));
      s.show();
      return;
    }
    if (seen >= 140) {
      Kit.Sheet s = k.sheet(T.s("New: all your games in MEGA"));
      k.add(s.body, new Film(this, Film.BOXES, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("The list finds your games in any folder, and opens .7z and .rar too. When one does not open, it says why."));
      s.go(T.s("See my games in MEGA"), "cloud", Kit.MAIN, () -> toPlay("mega"));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("It is in Play, in the + button."));
      s.show();
      return;
    }
    if (seen >= 130) {
      Kit.Sheet s = k.sheet(T.s("New: the real covers"));
      k.add(s.body, new Film(this, Film.COVERS, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("Each game of the shelf is recognized, and its real cover comes over Wi-Fi, once. The ten consoles are always in sight too, and the ones without games say how to bring them."));
      s.go(T.s("See the shelf"), "pad", Kit.MAIN, () -> toPlay(""));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("If a cover comes wrong, hold the game and tap Change the cover."));
      s.show();
      return;
    }
    if (seen >= 120) {
      Touch.news(k);
      return;
    }
    if (seen >= 110) {
      Kit.Sheet s = k.sheet(T.s("New: battery saving"));
      k.gap(s.body, 6);
      LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(k.dp(196), k.dp(102));
      at.gravity = Gravity.CENTER_HORIZONTAL;
      s.body.addView(new Power.Cell(k, 78, false, true), at);
      k.gap(s.body, 12);
      s.say(T.s("The battery lasts longer, and nothing gets slower: less light, a screen that goes dark by itself, and Wi-Fi and Bluetooth only when they are of use."));
      s.go(T.s("See how it works"), "leaf", Kit.MAIN, () -> Power.open(k, null));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("It starts off. It is in Settings, Battery."));
      s.show();
      return;
    }
    if (seen >= 80) {
      if (seen >= 100) {
        Kit.Sheet s = k.sheet(T.s("New: PlayStation"));
        k.add(s.body, new Film(this, Film.HANDS, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
        k.gap(s.body, 10);
        s.say(T.s("The discs of the first PlayStation play on the shelf too: the .cue with its .bin, .chd, .pbp or .iso, from the card or from your MEGA. A game of more than one disc is only one box."));
        s.go(T.s("See the shelf"), "pad", Kit.MAIN, () -> toPlay(""));
        s.go(T.s("Later"), null, Kit.SECOND, () -> {});
        s.show();
        return;
      }
      Kit.Sheet s = k.sheet(T.s("New: play the classics"));
      k.add(s.body, new Film(this, Film.SHELF, k.dp(16)), Kit.FILL, k.land() ? 190 : 330);
      k.gap(s.body, 10);
      s.say(T.s("The consoles you grew up with are in CLOUDE OS now: NES, Super Nintendo, Mega Drive, Master System, Game Boy, Game Boy Advance, Atari and PlayStation."));
      s.go(T.s("See the shelf"), "pad", Kit.MAIN, () -> toPlay(""));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("It is on the home screen, in Play."));
      s.show();
      return;
    }
    if (seen >= 70) {
      Kit.Sheet s = k.sheet(T.s("New: lock screen"));
      Pic p = new Pic(this, k.dp(14));
      p.fy = .2f;
      p.load(null, "tranca/guardiao-pe.webp", 400);
      k.add(s.body, p, Kit.FILL, k.land() ? 170 : 330);
      k.gap(s.body, 8);
      s.say(T.s("The tablet can now lock, with a picture of yours, a number code or a drawn pattern."));
      s.go(T.s("Choose how to open"), "lock", Kit.MAIN, () -> Smith.open(k, null));
      s.go(T.s("Later"), null, Kit.SECOND, () -> {});
      s.say(T.s("It is in Settings, Lock screen."));
      s.show();
      return;
    }
    Kit.Sheet s = k.sheet(T.s("New: your MEGA in here"));
    s.say(T.s("Now you sign in to MEGA with your email and password, as in CloudPanels on the iPad, and choose the folder right on the tablet. The QR code and the link still work."));
    s.go(T.s("Sign in to MEGA"), "cloud", Kit.MAIN, () -> toRead("mega"));
    s.go(T.s("Later"), null, Kit.SECOND, () -> {});
    s.say(T.s("It is in Library, Add."));
    s.show();
  }

  private void toRead(String where) {
    go("os.cloudpanels.reader.Home", where);
  }

  /** art: the drawing to go on with. Null: all of them. */
  private void toDraw(File art) {
    // The gallery waits below the drawing: the button that says Galeria leads to it.
    Intent all = new Intent().setClassName(this, "os.cloudpanels.brisa.Gallery");
    if (art == null) startActivity(all);
    else startActivities(new Intent[] {all, new Intent().setClassName(this, "os.cloudpanels.brisa.Atelier").putExtra("arquivo", art.getName())});
    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
  }

  /** where: "retomar", to the last game; anything else, the shelf. */
  private void toPlay(String where) {
    go("os.cloudpanels.play.Arcade", where);
  }

  // ---- The first screen ----------------------------------------------------------------

  private void start() {
    page = START;
    boolean land = k.land(), narrow = k.width() < 420;
    LinearLayout all = land ? k.row() : k.col();
    k.pad(all, narrow ? 14 : 24, land ? 14 : 16, narrow ? 14 : 24, land ? 16 : 22);
    LinearLayout first = land ? k.col() : all;
    if (land) k.add(all, first, 0, Kit.FILL, .78f);

    LinearLayout top = k.row();
    ImageView sign = new ImageView(this);
    sign.setImageResource(R.drawable.sinal);
    k.add(top, sign, 32, 32);
    k.gap(top, 9);
    k.add(top, k.title(T.s("Cloude"), 21), -2, -2);
    k.gap(top, 6);
    TextView os = k.title("OS", 21);
    os.setTextColor(Ink.LIME);
    k.add(top, os, -2, -2);
    k.push(top);
    Bits bits = new Bits(k, false);
    k.act(bits, () -> Quick.panel(k, this::settings));
    k.add(top, bits, -2, -2);
    k.add(first, top, Kit.FILL, 44);

    clock = k.text("", Math.min(land ? 92 : 112, k.width() * (land ? .1f : .2f)), Ink.TEXT);
    clock.setTypeface(Ink.clock(this));
    clock.setLineSpacing(0, 1);
    clock.setTranslationX(-k.dp(5));
    k.gap(first, land ? 4 : 10);
    k.add(first, clock, -2, -2);
    date = k.text("", land ? 17 : 19, Ink.MUTED);
    k.add(first, date, -2, -2);
    news = k.text("", 14, Ink.LIME);
    news.setMinHeight(k.dp(36));
    k.act(news, this::told);
    k.add(first, news, -2, -2);
    if (land) k.push(first);
    else k.gap(first, 6);

    LinearLayout doors = land ? k.col() : all;
    if (land) {
      k.gap(all, 22);
      k.add(all, doors, 0, Kit.FILL, 1);
    }
    k.add(doors, read = new Read(), Kit.FILL, 0, 1.16f);
    k.gap(doors, 16);
    LinearLayout two = k.row();
    k.add(two, draw = new Draw(), 0, Kit.FILL, 1);
    k.gap(two, narrow ? 10 : 16);
    k.add(two, write = new Write(), 0, Kit.FILL, 1);
    k.gap(two, narrow ? 10 : 16);
    k.add(two, play = new Play(), 0, Kit.FILL, 1);
    k.add(doors, two, Kit.FILL, 0, 1);
    if (!land) k.gap(all, 16);
    k.add(first, quick(), Kit.FILL, land ? 88 : 96);
    root(all);
    tick();
    fill();
    new Handler().post(this::once);
  }

  private LinearLayout quick() {
    LinearLayout r = k.row();
    boolean on = Radio.level(this) >= 0;
    k.add(r, Quick.square(k, on ? "wifi" : "nowifi", "Wi-Fi", on, () -> Quick.networks(k)), 0, Kit.FILL, 1);
    k.gap(r, 13);
    k.add(r, Quick.square(k, "sun", T.s("Brightness"), false, () -> Quick.panel(k, this::settings)), 0, Kit.FILL, 1);
    k.gap(r, 13);
    k.add(r, Quick.square(k, "sound", T.s("Sound"), false, () -> Quick.panel(k, this::settings)), 0, Kit.FILL, 1);
    k.gap(r, 13);
    k.add(r, Quick.square(k, "settings", T.s("Settings"), false, this::settings), 0, Kit.FILL, 1);
    r.setTag(on);
    quick = r;
    return r;
  }

  private LinearLayout quick;

  private void tick() {
    if (page != START || clock == null) return;
    clock.setText(Bits.hour(this));
    date.setText(Days.whole(Days.today()));
  }

  /** What was read or drawn may have changed, here or on the iPad. */
  private void fill() {
    if (page != START || read == null || !active) return;
    read.fill();
    draw.fill();
    write.fill();
    play.fill();
    String s = Health.calm()
        ? T.s("The app closed by itself twice. Tap to see.")
        : Care.fresh != null ? T.s("New version of CLOUDE OS. Tap to update.") : together.on() ? T.s("Along with the iPad   ·   {0}", together.state()) : "";
    news.setText(s);
    news.setTextColor(Health.calm() || Care.fresh != null ? Ink.LIME : Ink.DIM);
    boolean on = Radio.level(this) >= 0;
    if (quick != null && !Boolean.valueOf(on).equals(quick.getTag())) {
      LinearLayout p = (LinearLayout) quick.getParent();
      int at = p.indexOfChild(quick);
      ViewGroup.LayoutParams lp = quick.getLayoutParams();
      p.removeViewAt(at);
      p.addView(quick(), at, lp);
    }
  }

  private void told() {
    if (Health.calm()) Care.maintenance(k);
    else if (Care.fresh != null) Care.renew(k);
    else if (together.on()) Care.account(k, this::fill);
  }

  /** Back to the comic, or into the library. */
  private final class Read extends FrameLayout {
    private final Pic cover = new Pic(Desk.this, k.dp(9));
    private final TextView label, name, where, how;
    private final Part part = new Part();
    private boolean any;

    Read() {
      super(Desk.this);
      setBackground(Ink.touch(k.density, Ink.SURFACE, 20, 0xff263447));
      LinearLayout r = k.pad(k.row(), 18, 18);
      addView(r, new LayoutParams(-1, -1));
      cover.fy = 0;
      r.addView(cover, new LinearLayout.LayoutParams(-2, -1));
      k.gap(r, 22);
      LinearLayout copy = k.col();
      label = k.strong("", 11.5f, Ink.ONLIME);
      k.pad(label, 9, 6);
      label.setBackground(Ink.box(k.density, Ink.LIME, 6, 0));
      k.add(copy, label, -2, -2);
      k.gap(copy, 14);
      name = k.put(copy, k.most(k.title("", k.width() < 420 ? 22 : 29), 3));
      k.gap(copy, 9);
      where = k.put(copy, k.text("", 16, Ink.MUTED));
      k.gap(copy, 14);
      k.add(copy, part, -1, 6);
      k.gap(copy, 8);
      how = k.put(copy, k.text("", 13.5f, Ink.DIM));
      k.push(copy);
      LinearLayout foot = k.row();
      TextView all = k.button(T.s("Library"), "library", Kit.SECOND, () -> toRead("biblioteca"));
      k.add(foot, all, -2, 48);
      k.push(foot);
      ImageView go = k.icon("arrow", T.s("Read"), 25, Ink.ONLIME, Ink.LIME, this::open);
      go.setBackground(Ink.touch(k.density, Ink.LIME, 28, 0));
      k.add(foot, go, 56, 56);
      k.put(copy, foot);
      k.add(r, copy, 0, -1, 1);
      k.act(this, this::open);
      setContentDescription(T.s("Read"));
    }

    private void open() {
      toRead(any ? "retomar" : "biblioteca");
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      super.onSizeChanged(w, h, ow, oh);
      int side = Math.min(w * 2 / 5, (h - k.dp(36)) * 2 / 3);
      ViewGroup.LayoutParams lp = cover.getLayoutParams();
      if (side > 0 && lp.width != side) {
        lp.width = side;
        post(cover::requestLayout);
      }
    }

    void fill() {
      any = !reading.getString("ultimaId", "").isEmpty();
      int at = reading.getInt("ultimaPagina", 1), of = reading.getInt("ultimaTotal", 0);
      label.setText(any ? T.s("KEEP READING") : T.s("START HERE"));
      name.setText(any ? reading.getString("ultimaTitulo", T.s("Comic")) : T.s("Your comics"));
      where.setText(any ? T.s("Page {0}{1}", at, of > 0 ? T.s(" of {0}", of) : "") : T.s("From MEGA, from the tablet or from the memory card."));
      how.setText(any && reading.getBoolean("ultimaLonge", false) ? T.s("You stopped on the iPad") : "");
      part.set(any && of > 0 ? at / (float) of : 0);
      File f = Health.calm() ? null : Shelves.of(Desk.this).cover();
      cover.load(f, "capa-ler.jpg", 240);
    }
  }

  /** How far a comic was read. */
  private final class Part extends View {
    private final android.graphics.Paint p = new android.graphics.Paint(1);
    private final android.graphics.RectF r = new android.graphics.RectF();
    private float part;

    Part() {
      super(Desk.this);
    }

    void set(float x) {
      part = Math.max(0, Math.min(1, x));
      setVisibility(x > 0 ? VISIBLE : INVISIBLE);
      invalidate();
    }

    protected void onDraw(android.graphics.Canvas c) {
      float h = getHeight(), w = getWidth();
      r.set(0, 0, w, h);
      p.setColor(0xff2c3a4b);
      c.drawRoundRect(r, h / 2, h / 2, p);
      r.right = Math.max(h, w * part);
      p.setColor(Ink.LIME);
      c.drawRoundRect(r, h / 2, h / 2, p);
    }
  }

  /** What the doors below have in common: a picture, a name, a line, and a button to the rest. */
  private abstract class Door extends FrameLayout {
    final TextView what;

    Door(View picture, String name, String icon, String all, Runnable open, Runnable rest) {
      super(Desk.this);
      boolean narrow = k.width() < 420;
      addView(picture, new LayoutParams(-1, -1));
      LinearLayout foot = k.pad(k.col(), narrow ? 10 : 14, 0, narrow ? 8 : 11, 12);
      LinearLayout r = k.row();
      k.add(r, k.fit(k.title(name, narrow ? 17 : 23)), 0, -2, 1);
      if (!narrow) {
        // The line of the name leads to the last thing; this one, to all of them.
        ImageView v = k.icon(icon, all, 20, Ink.TEXT, 0, rest);
        v.setBackground(Ink.touch(k.density, 0xb8141a24, 13, 0x40ffffff));
        k.gap(r, 4);
        k.add(r, v, 44, 44);
      }
      k.put(foot, r);
      k.gap(foot, 3);
      what = k.most(k.text("", narrow ? 12 : 13.5f, 0xffe3e3ea), 2);
      what.setMinLines(2);
      k.put(foot, what);
      addView(foot, new LayoutParams(-1, -2, Gravity.BOTTOM));
      View press = new View(Desk.this);
      press.setBackground(Ink.touch(k.density, 0, 20, 0));
      addView(press, 1, new LayoutParams(-1, -1));
      k.act(press, open);
      if (narrow) k.hold(press, rest);
      press.setContentDescription(name);
    }

    abstract void fill();
  }

  /** Back to the drawing, or into the gallery. */
  private final class Draw extends Door {
    private final Pic pic;

    Draw() {
      this(new Pic(Desk.this, k.dp(20)));
    }

    private Draw(Pic p) {
      super(p, T.s("Draw"), "grid", T.s("Gallery"), () -> toDraw(Health.calm() ? null : art()), () -> toDraw(null));
      pic = p;
      pic.shade = .62f;
      pic.fy = .22f;
    }

    void fill() {
      File art = art(), look = new File(getFilesDir(), "capa-desenho.jpg");
      what.setText(art == null ? T.s("Start a new drawing") : pref.getString("lastArtName", T.s("Continue the drawing")));
      boolean mine = art != null && !Health.calm() && art.getName().equals(pref.getString("lookOf", "")) && look.isFile();
      pic.load(mine ? look : null, "capa-desenhar.jpg", 380);
    }
  }

  /** The last drawing. Null: there is none. */
  private File art() {
    String id = pref.getString("lastArt", "");
    if (!id.endsWith(".cpstudio") || id.indexOf('/') >= 0 || Health.stuck(this, id)) return null;
    File f = new File(new File(getFilesDir(), "desenhos"), id);
    return f.isFile() ? f : null;
  }

  private void toWrite(int part) {
    startActivity(new Intent().setClassName(this, "os.cloudpanels.notes.Planner").putExtra("parte", part));
    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
  }

  /** The agenda, with the leaf of today, and the notebooks. */
  private final class Write extends Door {
    Write() {
      super(new Day(), T.s("Write"), "notebook", T.s("Notebooks"), () -> toWrite(0), () -> toWrite(1));
    }

    void fill() {
      String[] s = Store.of(Desk.this).next();
      what.setText(s == null ? T.s("Nothing planned for today") : s[1].isEmpty() ? s[0] : s[1] + ": " + s[0]);
      getChildAt(0).invalidate();
    }
  }

  /** Back to the last game, or to the shelf with all of them. */
  private final class Play extends Door {
    private final Booth booth;
    private boolean any;

    Play() {
      this(new Booth(Desk.this, k.dp(20)));
    }

    private Play(Booth b) {
      super(b, T.s("Play"), "pad", T.s("All the games"), () -> toPlay(Desk.this.play.any ? "retomar" : ""), () -> toPlay(""));
      booth = b;
    }

    void fill() {
      Games.Last l = Health.calm() ? null : Games.of(Desk.this).last();
      any = l != null;
      what.setText(l == null ? T.s("The consoles of before, on one shelf") : l.title);
      booth.show(l == null ? null : l.picture);
    }
  }

  /** A leaf of a calendar with the day of today, on a table at night. Painted once for each day. */
  private final class Day extends View {
    private final android.graphics.Paint p = new android.graphics.Paint(3);
    private final android.graphics.RectF r = new android.graphics.RectF();
    private android.graphics.Bitmap pic;
    private int day;

    Day() {
      super(Desk.this);
    }

    protected void onDraw(android.graphics.Canvas c) {
      int w = getWidth(), h = getHeight(), today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
      if (w == 0 || h == 0) return;
      if (pic == null || day != today || pic.getWidth() != w || pic.getHeight() != h) {
        pic = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        day = today;
        paint(new android.graphics.Canvas(pic), w, h);
        p.reset();
        p.setFlags(3);
        p.setShader(new android.graphics.BitmapShader(pic, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
      }
      r.set(0, 0, w, h);
      c.drawRoundRect(r, 20 * k.density, 20 * k.density, p);
    }

    private void paint(android.graphics.Canvas c, float w, float h) {
      float u = k.density, side = Math.min(w * .62f, h * .58f), round = 9 * u;
      p.reset();
      p.setFlags(3);
      p.setShader(new android.graphics.LinearGradient(0, 0, w * .5f, h, 0xff2a5877, 0xff0d1a27, android.graphics.Shader.TileMode.CLAMP));
      c.drawPaint(p);
      p.setShader(null);
      p.setColor(0x14ffffff);
      c.drawCircle(w * .82f, h * .16f, w * .34f, p);
      Calendar t = Calendar.getInstance();
      c.save();
      c.translate(w * .5f, h * .07f + side * .5f);
      for (int i = 0; i < 2; i++) {
        // The leaf of tomorrow, a little turned, and over it the one of today.
        c.save();
        c.rotate(i == 0 ? 7 : -3);
        r.set(-side * .46f, -side * .5f, side * .46f, side * .5f);
        p.setColor(0x33000000);
        c.save();
        c.translate(0, 4 * u);
        c.drawRoundRect(r, round, round, p);
        c.restore();
        p.setColor(i == 0 ? 0xffd9cfb8 : 0xfff8f2e4);
        c.drawRoundRect(r, round, round, p);
        if (i == 1) {
          android.graphics.Path head = new android.graphics.Path();
          float left = r.left, up = r.top, right = r.right;
          head.addRoundRect(new android.graphics.RectF(left, up, right, up + side * .235f), new float[] {round, round, round, round, 0, 0, 0, 0}, android.graphics.Path.Direction.CW);
          p.setColor(0xffe2583e);
          c.drawPath(head, p);
          p.setTextAlign(android.graphics.Paint.Align.CENTER);
          p.setTypeface(k.semi);
          p.setTextSize(side * .115f);
          String[] tile = Days.tile(Days.today());
          p.setColor(0xfffff4ea);
          c.drawText(tile[0].toUpperCase(T.locale), 0, up + side * .16f, p);
          p.setTypeface(Ink.title(Desk.this));
          p.setTextSize(side * .47f);
          p.setColor(0xff22262f);
          c.drawText("" + t.get(Calendar.DAY_OF_MONTH), 0, up + side * .69f, p);
          p.setTypeface(k.medium);
          p.setTextSize(side * .1f);
          p.setColor(0xff8a7f69);
          c.drawText(tile[1].replace("-feira", ""), 0, up + side * .87f, p);
        }
        c.restore();
      }
      c.restore();
      p.setShader(new android.graphics.LinearGradient(0, h * .52f, 0, h, 0x000d1a27, 0xf00a141e, android.graphics.Shader.TileMode.CLAMP));
      c.drawPaint(p);
      p.setShader(null);
    }
  }

  // ---- The settings ---------------------------------------------------------------------

  private int settingsAt;

  private void settings() {
    ScrollView before = page == SETTINGS ? (ScrollView) findViewById(7) : null;
    if (before != null) settingsAt = before.getScrollY();
    page = SETTINGS;
    LinearLayout all = k.col();
    boolean narrow = k.width() < 420;
    LinearLayout top = k.pad(k.row(), narrow ? 6 : 14, 10, narrow ? 14 : 24, 4);
    k.add(top, k.icon("back", T.s("Back"), this::start), 46, 46);
    k.gap(top, 4);
    k.add(top, k.title(T.s("Settings"), 27), 0, -2, 1);
    k.add(top, new Bits(k, true), -2, -2);
    k.put(all, top);
    ScrollView scroll = new ScrollView(this);
    scroll.setId(7);
    LinearLayout in = k.pad(k.col(), narrow ? 14 : 24, 8, narrow ? 14 : 24, 28);
    scroll.addView(in);
    k.add(all, scroll, -1, 0, 1);

    LinearLayout c = part(in, T.s("Screen and sound"));
    Quick.light(k, c);
    Quick.sound(k, c);
    k.setting(c, "clock", T.s("Turn the screen off automatically"), T.s("After a while without touching the tablet."), k.select(rest(Light.rest(this)), this::rest));
    k.setting(c, "rotate", T.s("Rotate the screen with the tablet"), null, k.flip(T.s("Rotate the screen"), Light.turns(this), yes -> Light.turns(this, yes)));

    c = part(in, T.s("Battery"));
    k.line(c, "leaf", T.s("Battery saving"), Power.state(this), () -> Power.open(k, () -> {
      if (page == SETTINGS) settings();
    }));

    c = part(in, T.s("Lock screen"));
    k.line(c, "lock", T.s("Picture, code or pattern"), Smith.state(this), () -> Smith.open(k, () -> {
      if (page == SETTINGS) settings();
    }));

    c = part(in, T.s("Connections"));
    String net = Radio.name(this);
    k.line(c, "wifi", "Wi-Fi", net.isEmpty() ? Radio.on(this) ? T.s("No network") : T.s("Off~2") : net, () -> Quick.networks(k));
    BluetoothAdapter blue = Quick.blue();
    k.setting(c, "link", T.s("Bluetooth"), T.s("To bring files from the phone."), k.flip(T.s("Bluetooth"), blue != null && blue.isEnabled(), yes -> {
      if (!Quick.blue(yes)) Quick.system(k, Settings.ACTION_BLUETOOTH_SETTINGS);
    }));
    k.line(c, "sync", T.s("Read along with the iPad"), together.on() ? together.email() + "   ·   " + together.state() : T.s("Off~2"), () -> Care.account(k, this::settings));

    c = part(in, T.s("Reading"));
    k.line(c, "cloud", T.s("MEGA folders"), T.s("Sign in, choose folders or use a link."), () -> toRead("pastas"));
    k.setting(c, "sound", T.s("Turn pages with the volume"), T.s("Volume − goes forward and volume + goes back."), k.flip(T.s("Turn with the volume"), reading.getBoolean("vol", false), yes -> reading.edit().putBoolean("vol", yes).apply()));

    c = part(in, T.s("System"));
    boolean home = Care.home(this);
    if (home) k.line(c, "home", T.s("Back to the Samsung home"), T.s("CLOUDE OS stops opening by itself."), () -> Care.leave(k));
    else k.line(c, "home", T.s("Use as the tablet's system"), T.s("It starts straight into CLOUDE OS, and the home button comes back here."), () -> Care.settle(k));
    if (Updater.possible()) k.line(c, "sync", T.s("Update CLOUDE OS"), Care.fresh != null ? T.s("Version {0} ready to download.", Care.fresh.name) : T.s("You are on {0}.", Care.version(this)), () -> Care.renew(k));
    rooms(c);
    // In English too: whoever chose a language by mistake has to find the way back.
    k.line(c, "globe", T.code().equals("en") ? T.s("Language") : T.s("Language") + "  ·  Language", T.named(), () -> Tongue.choose(k));
    k.line(c, "calendar", T.s("Date and time"), null, () -> Quick.system(k, Settings.ACTION_DATE_SETTINGS));
    k.line(c, "play", T.s("See the tutorial"), null, this::tour);
    k.line(c, "tool", T.s("Maintenance"), T.s("Memory, connections and what to do if something fails."), () -> Care.maintenance(k));
    k.line(c, "tablet", T.s("Android settings"), null, () -> Quick.system(k, Settings.ACTION_SETTINGS));
    root(all);
    scroll.post(() -> scroll.scrollTo(0, settingsAt));
  }

  private LinearLayout part(LinearLayout in, String name) {
    k.gap(in, 14);
    k.put(in, k.strong(name, 13.5f, Ink.LIME));
    k.gap(in, 9);
    return k.put(in, k.card());
  }

  private static final int[] RESTS = {30, 60, 120, 300, 600, 1800};

  private static String rest(int s) {
    return s < 60 ? T.s("{0} seconds", s) : s / 60 + (s < 120 ? T.s(" minute") : T.s(" minutes"));
  }

  private void rest() {
    List<String> names = new ArrayList<>();
    int on = -1;
    for (int i = 0; i < RESTS.length; i++) {
      names.add(rest(RESTS[i]));
      if (RESTS[i] == Light.rest(this)) on = i;
    }
    k.choose(T.s("Turn the screen off automatically"), names, on, n -> {
      if (!Light.rest(this, RESTS[n])) Quick.system(k, Settings.ACTION_DISPLAY_SETTINGS);
      settings();
    });
  }

  /** The room left inside the tablet and on the card. */
  private void rooms(LinearLayout c) {
    LinearLayout box = k.setting(c, "card", T.s("Storage"), null, null);
    LinearLayout copy = (LinearLayout) box.getChildAt(2);
    final Handler main = new Handler();
    // A large card may take some seconds to say how much is free, the first time.
    new Thread("cartão") {
      public void run() {
        File[] places = getExternalFilesDirs(null);
        final long[] in = room(getFilesDir()), card = places.length > 1 && places[1] != null ? room(places[1]) : null;
        main.post(
            () -> {
              if (isFinishing()) return;
              room(copy, T.s("Tablet"), in);
              if (card != null) room(copy, T.s("Card"), card);
              else {
                k.gap(copy, 5);
                k.put(copy, k.text(T.s("No memory card in the tablet."), 13, Ink.MUTED));
              }
            });
      }
    }.start();
  }

  private static long[] room(File f) {
    try {
      StatFs s = new StatFs(f.getPath());
      return new long[] {s.getAvailableBytes(), s.getTotalBytes()};
    } catch (RuntimeException e) {
      return null;
    }
  }

  private void room(LinearLayout copy, String name, long[] n) {
    if (n == null || n[1] <= 0) return;
    k.gap(copy, 7);
    k.put(copy, k.text(T.s("{0}   ·   {1} free of {2}", name, gigas(n[0]), gigas(n[1])), 13, Ink.MUTED));
    k.gap(copy, 6);
    Part p = new Part();
    k.add(copy, p, -1, 5);
    p.set(Math.max(.01f, 1 - n[0] / (float) n[1]));
  }

  static String gigas(long n) {
    return n >= 1L << 30 ? String.format(T.locale, "%.1f GB", n / (double) (1L << 30)) : (n >> 20) + " MB";
  }
}
