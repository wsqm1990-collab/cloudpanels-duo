package os.cloudpanels.play;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Depot;
import os.cloudpanels.reader.Health;

/** The games: a room with each console in its place, and the shelf of each one, with every game on its cartridge. */
public final class Arcade extends Activity {
  /** The room; every game; the favourites. Any other shelf has the name of its console. */
  static final String ROOM = "sala", EVERY = "tudo", LOVED = "favoritos";
  private static final int PLAY = 1;
  Kit k;
  Games games;
  private SharedPreferences p;
  Carts carts;
  private Faces faces;
  private Dresser dresser;
  private Room room;
  /** Every place of the shelves that are on the screen, for the ones whose picture changes. */
  final List<Place> places = new ArrayList<>();
  private FrameLayout under;
  private ListView list;
  private LinearLayout head;
  private Rows rows;
  private FrameLayout all;
  private String shelf = ROOM, search = "";
  private boolean active, land;
  private int columns = 3;
  private Lesson lesson;
  final Handler main = new Handler(Looper.getMainLooper());
  /** The game that is open now, and whether it went dark with it open. */
  private String open;
  private long dark;

  // ---- Coming and going ------------------------------------------------------------------------------------------

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    k = new Kit(this);
    games = Games.of(this);
    p = getSharedPreferences("jogos", MODE_PRIVATE);
    shelf = p.getString("lugar", ROOM);
    carts = new Carts(this, k.semi);
    faces = Faces.of(this);
    dresser = new Dresser(this, k, games);
    if (b != null) {
      open = b.getString("aberto");
      dresser.waits(b.getString("capa"));
    }
    all = new FrameLayout(this);
    setContentView(all);
    int seen = p.getInt("aula", p.getBoolean("licao", false) ? 1 : 0);
    if (seen < LESSON) lesson(seen > 0);
    else page();
    if (b == null) order(getIntent());
    registerReceiver(painted, new IntentFilter(Painter.DONE));
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    order(i);
  }

  /** From the first screen: straight to the last game, to the ones in MEGA, or only to the shelf. */
  private void order(Intent i) {
    String to = i.getStringExtra("destino");
    if (to == null || lesson != null) return;
    i.removeExtra("destino");
    if (to.equals("mega")) ready(this::mega);
    if (!to.equals("retomar")) return;
    ready(() -> {
      Game g = games.latest();
      if (g != null) launch(g, false);
    });
  }

  /** As soon as the list is here. */
  private void ready(Runnable r) {
    if (games.ready()) r.run();
    else main.postDelayed(() -> {
      if (!isFinishing()) ready(r);
    }, 40);
  }

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putString("aberto", open);
    b.putString("capa", dresser.waits());
  }

  protected void onResume() {
    super.onResume();
    active = true;
    Kit.whole(this);
    Light.warm(this);
    games.onChange = this::changed;
    games.again();
    if (lesson == null) fill();
    watch();
    entered();
    Thrift.playing();
    faces.ear = this::repaint;
    main.postDelayed(dress, 1200);
    main.postDelayed(paint, 1500);
    games.disk.execute(() -> left = games.left());
  }

  protected void onPause() {
    active = false;
    if (games.onChange != null) games.onChange = null;
    faces.ear = null;
    faces.rest();
    main.removeCallbacks(dress);
    main.removeCallbacks(paint);
    main.removeCallbacks(late);
    super.onPause();
  }

  protected void onDestroy() {
    unregisterReceiver(painted);
    k.closeAll();
    super.onDestroy();
  }

  public void onWindowFocusChanged(boolean yes) {
    super.onWindowFocusChanged(yes);
    if (yes) Kit.whole(this);
  }

  public void onConfigurationChanged(android.content.res.Configuration c) {
    super.onConfigurationChanged(c);
    carts.clear();
    if (lesson != null) lesson.turned();
    else page();
    k.turned();
  }

  public void onBackPressed() {
    if (lesson != null) {
      if (!lesson.back()) learned();
    } else if (!search.isEmpty()) {
      search = "";
      fill();
    } else if (!shelf.equals(ROOM)) shelf(ROOM);
    else super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (key == KeyEvent.KEYCODE_MENU && e.getRepeatCount() == 0 && lesson == null) {
      if (k.open.isEmpty()) options();
      else k.closeAll();
      return true;
    }
    return super.onKeyDown(key, e);
  }

  /** Which lesson is the one of now. Who saw the one of before only sees what is of another way: the controller in the hands. */
  private static final int LESSON = 2;

  private void lesson(boolean short_) {
    lesson = new Lesson(k, short_, this::learned);
    all.removeAllViews();
    all.addView(lesson.view(), new FrameLayout.LayoutParams(-1, -1));
    all.setBackgroundColor(0xff0a1018);
  }

  private void learned() {
    p.edit().putBoolean("licao", true).putInt("aula", LESSON).apply();
    lesson = null;
    page();
    fill();
    order(getIntent());
  }

  // ---- The screen ----------------------------------------------------------------------------------------------------

  private void page() {
    all.removeAllViews();
    places.clear();
    list = null;
    door = "";
    land = k.land();
    all.setBackgroundColor(0xff0a1018);
    LinearLayout l = k.col();
    boolean narrow = k.width() < 420;
    LinearLayout top = k.pad(k.row(), narrow ? 6 : 14, 10, narrow ? 8 : 16, 4);
    k.add(top, k.icon("back", T.s("Back"), this::onBackPressed), 46, 46);
    k.gap(top, 4);
    k.add(top, k.title(T.s("Play"), 27), -2, -2);
    k.gap(top, 14);
    seeking = k.one(k.text("", 13, Ink.MUTED));
    seeking.setGravity(Gravity.RIGHT);
    k.add(top, seeking, 0, -2, 1);
    k.gap(top, 6);
    seek();
    k.add(top, k.icon("search", T.s("Search"), this::search), 46, 46);
    k.add(top, k.icon("plus", T.s("Add games"), this::more), 46, 46);
    k.add(top, k.icon("more", T.s("More options"), this::options), 46, 46);
    k.put(l, top);
    under = new FrameLayout(this);
    k.add(l, under, -1, 0, 1);
    room = new Room(this);
    under.addView(room, new FrameLayout.LayoutParams(-1, -1));
    all.addView(l, new FrameLayout.LayoutParams(-1, -1));
    Kit.whole(this);
    Light.warm(this);
    fill();
  }

  /** The shelf of one console, or of what he looked for. */
  private void grid() {
    int side = k.width() < 420 ? 14 : 24;
    list = new ListView(this);
    list.setDivider(null);
    list.setCacheColorHint(0);
    list.setSelector(new android.graphics.drawable.ColorDrawable(0));
    list.setItemsCanFocus(true);
    list.setVerticalFadingEdgeEnabled(false);
    list.setVerticalScrollBarEnabled(false);
    head = k.col();
    head.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
    list.addHeaderView(head, null, false);
    View end = new View(this);
    end.setLayoutParams(new AbsListView.LayoutParams(-1, k.dp(24)));
    list.addFooterView(end, null, false);
    columns = Math.max(2, Math.min(6, (k.width() - 2 * side) / 168));
    rows = new Rows(side);
    list.setAdapter(rows);
    under.addView(list, new FrameLayout.LayoutParams(-1, -1));
  }

  private void changed() {
    if (lesson != null || !active) return;
    fill();
    main.removeCallbacks(dress);
    main.postDelayed(dress, 2500);
  }

  /** The covers of the games that have come. */
  private final Runnable dress = new Runnable() {
    public void run() {
      if (!active) return;
      if (games.ready() && !Thrift.quiet(Arcade.this)) faces.look(games.all(), false);
      else main.postDelayed(this, 4000); // Saving the battery, they wait for the charger.
    }
  };

  private List<Game> shown() {
    List<Game> l = new ArrayList<>();
    String s = plain(search);
    for (Game g : games.all()) {
      if (!s.isEmpty()) {
        if (plain(g.title).contains(s)) l.add(g);
        continue;
      }
      if (shelf.equals(EVERY) || shelf.equals(LOVED) && g.loved || g.machine.id.equals(shelf)) l.add(g);
    }
    return l;
  }

  private static String plain(String s) {
    return java.text.Normalizer.normalize(s.toLowerCase(T.locale), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
  }

  private void fill() {
    if (room == null || lesson != null) return;
    if (!shelf.equals(ROOM) && !shelf.equals(EVERY) && !shelf.equals(LOVED) && Machine.of(shelf) == null) shelf = ROOM;
    boolean here = shelf.equals(ROOM) && search.isEmpty();
    room.setVisibility(here ? View.VISIBLE : View.GONE);
    if (here) {
      if (list != null) {
        // With its places: the ones of the room are others.
        for (Iterator<Place> i = places.iterator(); i.hasNext(); ) if (!within(room, i.next())) i.remove();
        under.removeView(list);
        list = null;
      }
      if (games.ready()) enter();
      return;
    }
    if (list == null) grid();
    head.removeAllViews();
    int side = k.width() < 420 ? 14 : 24;
    List<Game> l = shown();
    Machine m = search.isEmpty() ? Machine.of(shelf) : null;
    if (m != null) k.put(head, place(m, l.size()));
    else {
      LinearLayout r = k.pad(k.row(), side, 10, side, 6);
      String s = !search.isEmpty() ? T.s("Searching for “{0}”", search) : shelf.equals(LOVED) ? T.s("Favorites") : T.s("All the games");
      k.add(r, k.one(k.title(s, 22)), 0, -2, 1);
      if (!search.isEmpty())
        k.add(r, k.button(T.s("Clear"), Kit.SECOND, () -> {
          search = "";
          fill();
        }), -2, 44);
      else k.add(r, k.text(Room.many(l.size()), 14, Ink.MUTED), -2, -2);
      k.put(head, r);
    }
    LinearLayout in = k.pad(k.col(), side, 4, side, 4);
    k.put(head, in);
    if (Carrier.on() || Carrier.failed > 0) k.put(in, moving());
    if (l.isEmpty() && games.ready() && m != null) k.put(in, nothing(m));
    else if (l.isEmpty() && games.ready()) {
      k.gap(in, 26);
      TextView t = k.text(!search.isEmpty() ? T.s("No game with this name.") : shelf.equals(LOVED) ? T.s("Hold a cartridge and choose Favorite to have it here.") : T.s("No games here yet."), 15, Ink.MUTED);
      t.setGravity(Gravity.CENTER);
      k.put(in, t);
    }
    rows.set(l);
  }

  private static boolean within(View all, View v) {
    for (ViewParent p = v.getParent(); p != null; p = p.getParent()) if (p == all) return true;
    return false;
  }

  /** What is at the door of the room: the last game, what is coming, and how to bring his. */
  private void enter() {
    Game last = games.latest();
    boolean own = false, moving = Carrier.on() || Carrier.failed > 0;
    for (Game g : games.all()) own |= !g.free;
    boolean bring = last != null && !own && !moving;
    String sign = (last == null ? "-" : last.id + last.title + last.seconds + new File(last.folder(this), "auto.jpg").lastModified()) + "/" + moving + Carrier.on() + Carrier.failed + "/" + bring;
    // Made only when it is going to be shown: the room keeps what it has while the sign is the same.
    View[] v = new View[3];
    if (!sign.equals(door)) {
      door = sign;
      v[0] = last != null ? room.new Again(last) : welcome();
      v[1] = moving ? moving() : null;
      v[2] = bring ? bring() : null;
    }
    room.set(games.all(), v, sign);
  }

  private String door = "";

  /** The console whose shelf this is. */
  private View place(Machine m, int n) {
    FrameLayout f = new FrameLayout(this);
    f.addView(new Room.Light(this, m, false), new FrameLayout.LayoutParams(-1, k.dp(land ? 214 : 256)));
    LinearLayout t = k.pad(k.col(), k.width() < 420 ? 14 : 24, land ? 40 : 54, 0, 0);
    room.head(t, m, k.text(Room.many(n), 14, 0xffaebccb), 30);
    int time = 0;
    for (Game g : games.all()) if (g.machine == m) time += g.seconds;
    if (time >= 60) {
      k.gap(t, 4);
      k.put(t, k.text(T.s("{0} played", time(time)), 14, 0xffaebccb));
    }
    f.addView(t, new FrameLayout.LayoutParams(Math.round(k.dp(k.width()) * .47f), -2));
    return f;
  }

  /** A console that has no game yet: what it plays, and how a game comes to it. */
  private View nothing(Machine m) {
    LinearLayout c = k.card();
    k.pad(c, 20, 18);
    k.put(c, k.title(T.s("No games of {0} yet", m.title()), 21));
    k.gap(c, 7);
    k.put(c, k.text(Room.how(m), 15, Ink.MUTED));
    k.gap(c, 14);
    k.put(c, k.button(T.s("Add games"), "plus", Kit.MAIN, this::more));
    return c;
  }

  /** How the search for the real covers goes, while it goes. */
  private TextView seeking;

  private void seek() {
    if (seeking != null) seeking.setText(faces.busy ? faces.how() : "");
  }

  void shelf(String which) {
    shelf = which;
    p.edit().putString("lugar", which).apply();
    fill();
    if (list != null) list.setSelection(0);
  }

  static String time(int seconds) {
    int h = seconds / 3600, m = seconds / 60 % 60;
    return h > 0 ? T.s("{0} h {1} min", h, m) : T.s("{0} min", m);
  }

  /** Before the first game. */
  private View welcome() {
    LinearLayout c = k.card();
    k.pad(c, 20, 18);
    k.put(c, k.title(T.s("Pick a cartridge"), 24));
    k.gap(c, 7);
    k.put(c, k.text(T.s("These games came with the app: their authors let them go free. Try one, and then bring yours with the + button."), 15, Ink.MUTED));
    return c;
  }

  private View bring() {
    LinearLayout c = k.card();
    k.pad(c, 16, 12);
    k.setting(c, "plus", T.s("Bring your games"), T.s("From the card, from MEGA or from the phone."), k.button(T.s("Add"), Kit.SECOND, this::more));
    return c;
  }

  // ---- What is coming from MEGA ----------------------------------------------------------------------------------------------

  private TextView coming;

  private View moving() {
    LinearLayout c = k.card();
    k.pad(c, 16, 12);
    LinearLayout r = k.row();
    coming = k.text(carrying(), 14.5f, Ink.TEXT);
    k.add(r, coming, 0, -2, 1);
    k.gap(r, 10);
    boolean on = Carrier.on();
    k.add(r, k.button(on ? T.s("Stop") : T.s("OK"), Kit.SECOND, () -> {
      if (Carrier.on()) Carrier.cancel();
      Carrier.failed = 0;
      main.postDelayed(this::fill, 300);
    }), -2, 44);
    k.put(c, r);
    return c;
  }

  private String carrying() {
    String open = Carrier.opening;
    if (open != null) return T.s("Opening {0}   ·   {1}%", open, Carrier.out);
    if (!Carrier.on()) return Carrier.failed == 1 ? T.s("One game did not come. {0}", Carrier.why) : T.s("{0} games did not come. {1}", Carrier.failed, Carrier.why);
    return T.s("Bringing from MEGA: {0} of {1}   ·   {2}%", Math.min(Carrier.total, Carrier.done + 1), Carrier.total, Carrier.all > 0 ? 100 * Carrier.bytes / Carrier.all : 0);
  }

  private void watch() {
    if (!active) return;
    boolean on = Carrier.on();
    if (on && coming != null) coming.setText(carrying());
    if (on) main.postDelayed(this::watch, 800);
    else if (carried) fill();
    carried = on;
  }

  private boolean carried;

  // ---- The cartridges ------------------------------------------------------------------------------------------------------------

  private final class Rows extends BaseAdapter {
    private final int side;
    private List<Game> l = new ArrayList<>();

    Rows(int side) {
      this.side = side;
    }

    void set(List<Game> now) {
      l = now;
      notifyDataSetChanged();
    }

    public int getCount() {
      return (l.size() + columns - 1) / columns;
    }

    public Object getItem(int i) {
      return i;
    }

    public long getItemId(int i) {
      return i;
    }

    public boolean areAllItemsEnabled() {
      return false;
    }

    public boolean isEnabled(int i) {
      return false;
    }

    public View getView(int i, View old, ViewGroup parent) {
      LinearLayout r = (LinearLayout) old;
      if (r == null || r.getChildCount() != columns) {
        r = new LinearLayout(Arcade.this);
        k.pad(r, side, 8, side, 6);
        for (int n = 0; n < columns; n++) k.add(r, new Place(Arcade.this), 0, -2, 1);
      }
      Machine m = Machine.of(shelf);
      for (int n = 0; n < columns; n++) ((Place) r.getChildAt(n)).set(i * columns + n < l.size() ? l.get(i * columns + n) : null, n == 0, n == columns - 1, m == null ? 0xff6f8299 : Room.light(m));
      return r;
    }
  }

  // ---- The faces of the games ---------------------------------------------------------------------------------------------------------

  private final LinkedHashSet<Game> faceless = new LinkedHashSet<>();
  private String painting;

  void want(Game g) {
    if (!g.gone && p.getInt("semcapa-" + g.id, 0) < 2) faceless.add(g);
  }

  /** One at a time, while the shelf is on the screen and nothing else is going on. */
  private final Runnable paint = new Runnable() {
    public void run() {
      if (!active || painting != null) return;
      // While the real covers come, the opening screens wait: they may not be needed.
      if (faceless.isEmpty() || Thrift.quiet(Arcade.this) || faces.busy) {
        main.postDelayed(this, 1500);
        return;
      }
      Game g = faceless.iterator().next();
      faceless.remove(g);
      if (g.cover(Arcade.this).isFile() || g.box(Arcade.this).isFile() || g.gone || !playable()) {
        main.post(this);
        return;
      }
      painting = g.id;
      p.edit().putInt("semcapa-" + g.id, p.getInt("semcapa-" + g.id, 0) + 1).apply();
      games.disk.execute(() -> {
        try {
          File f = g.file(Arcade.this);
          startService(new Intent(Arcade.this, Painter.class).putExtra(Stage.ID, g.id).putExtra(Stage.MACHINE, g.machine.id).putExtra(Stage.FILE, f.getPath()));
          main.postDelayed(late, 60000);
        } catch (Exception e) {
          main.post(late);
        }
      });
    }
  };

  private final Runnable late = () -> {
    painting = null;
    if (active) main.post(this.paint);
  };

  private final BroadcastReceiver painted = new BroadcastReceiver() {
    public void onReceive(Context c, Intent i) {
      main.removeCallbacks(late);
      String id = i.getStringExtra(Stage.ID);
      if (i.getBooleanExtra(Painter.GOOD, false)) {
        p.edit().remove("semcapa-" + id).apply();
        repaint(id);
      }
      painting = null;
      if (active) main.postDelayed(paint, 450);
    }
  };

  /** Null: none of them. */
  private void repaint(String id) {
    seek();
    if (id == null) return;
    carts.forget(id);
    for (Place x : places) if (x.g != null && x.g.id.equals(id)) x.again();
  }

  // ---- Playing ---------------------------------------------------------------------------------------------------------------------------------

  private static Boolean neon;

  /** The engines need what every ARM of these years has; and the emulator is of another kind. */
  private static boolean playable() {
    if (neon == null) {
      neon = !Build.CPU_ABI.startsWith("armeabi");
      if (!neon)
        try (BufferedReader in = new BufferedReader(new FileReader("/proc/cpuinfo"))) {
          for (String l; (l = in.readLine()) != null; ) if (l.startsWith("Features") && (l + " ").contains(" neon ")) neon = true;
        } catch (IOException e) {
          neon = true;
        }
    }
    return neon;
  }

  private boolean launching;
  /** When the game that is open now had been played the last time. */
  private long before;

  void launch(Game g, boolean fresh) {
    launch(g, fresh, g.falls >= 2 ? Stage.CAREFUL : Stage.USUAL);
  }

  private void launch(Game g, boolean fresh, int safe) {
    if (launching || isFinishing()) return;
    if (!playable()) {
      k.confirm(T.s("This device cannot run the games"), T.s("Its processor lacks what the engines need."), T.s("OK"), () -> {});
      return;
    }
    launching = true;
    main.postDelayed(() -> launching = false, 1500);
    games.disk.execute(() -> {
      File f;
      try {
        f = g.file(this);
      } catch (IOException e) {
        main.post(() -> {
          launching = false;
          if (isFinishing()) return;
          if (e instanceof Box.Shut) {
            k.confirm(T.s("This file does not open"), Peek.words(((Box.Shut) e).why), T.s("OK"), () -> {});
            return;
          }
          games.again();
          k.confirm(T.s("The game is not in its place"), T.s("Check that the memory card is in. If the file went to another folder, look for games again."), T.s("Look again"), this::look);
        });
        return;
      }
      File file = f;
      main.post(() -> {
        if (isFinishing()) return;
        faces.hush();
        if (painting != null) {
          // It was not its fault: another day it is tried again.
          p.edit().putInt("semcapa-" + painting, Math.max(0, p.getInt("semcapa-" + painting, 1) - 1)).apply();
          painting = null;
        }
        main.removeCallbacks(late);
        Painter.stop(this);
        carts.light();
        open = g.id;
        // Already now: with the home button, this screen goes away together with the game, and hears nothing more of it.
        before = g.played;
        g.played = System.currentTimeMillis();
        games.save();
        p.edit().putString("aberto", g.id).apply();
        startActivityForResult(
            new Intent(this, Stage.class).putExtra(Stage.ID, g.id).putExtra(Stage.MACHINE, g.machine.id).putExtra(Stage.TITLE, g.title).putExtra(Stage.FILE, file.getPath()).putExtra(Stage.FRESH, fresh).putExtra(Stage.SAFE, safe),
            PLAY);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
      });
    });
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (dresser.came(what, result, i) || what != PLAY) return;
    String id = open != null ? open : p.getString("aberto", "");
    open = null;
    launching = false;
    p.edit().remove("aberto").apply();
    ready(() -> {
      Game g = games.get(id);
      if (g == null) return;
      if (result != RESULT_OK || i == null) {
        fell(g, Games.fell(this, g.played));
        return;
      }
      int why = i.getIntExtra(Stage.WHY, 0);
      if (why == Stage.REFUSED) g.played = before;
      else {
        g.falls = 0;
        g.played = System.currentTimeMillis();
      }
      if (i.getBooleanExtra("capa", false)) {
        g.chosen = true;
        faces.screen(g);
      }
      if (i.hasExtra(Stage.SPEED)) Pace.heard(this, g.machine, i.getIntExtra(Stage.SPEED, 100), i.getIntExtra(Stage.SEEN, 0), i.getIntArrayExtra(Stage.STUCK));
      games.save();
      games.again();
      if (why == Stage.DARK) {
        // It comes back by itself, when it was a short pause.
        long at = SystemClock.elapsedRealtime();
        Gate.when(() -> {
          if (active && !isFinishing() && SystemClock.elapsedRealtime() - at < 15 * 60000L) launch(g, false);
        });
      }
    });
  }

  /** It closed without saying anything. sure: the engine fell; otherwise it was Android that closed it, to have more memory, and the game has no fault. */
  private void fell(Game g, boolean sure) {
    if (sure) g.falls++;
    games.save();
    Kit.Sheet s = k.sheet(T.s("The game closed by itself"));
    if (!sure) {
      s.say(T.s("Android closed it, to have more memory for something else. The game goes on from the last time that it was saved."));
      s.go(T.s("Continue"), "play", Kit.MAIN, () -> launch(g, false));
      s.go(T.s("Leave it"), null, Kit.GHOST, () -> {});
      s.show();
      return;
    }
    s.say(T.s("Only the game closed: everything else is in its place, and so is what was saved. It may work another way."));
    s.go(T.s("Try the safe way"), "play", Kit.MAIN, () -> launch(g, false, g.falls >= 2 ? Stage.SAFEST : Stage.CAREFUL));
    s.go(T.s("Start over, without the last moment"), "again", Kit.SECOND, () -> launch(g, true, Stage.USUAL));
    s.go(T.s("Leave it"), null, Kit.GHOST, () -> {});
    s.show();
  }

  // ---- One game ----------------------------------------------------------------------------------------------------------------------------------

  void about(Game g) {
    Kit.Sheet s = k.sheet(g.title);
    String size = g.size >= 1 << 20 ? String.format(T.locale, "%.1f MB", g.size / 1048576f) : (g.size >> 10) + " KB";
    StringBuilder t = new StringBuilder(g.machine.title()).append("   ·   ").append(size);
    if (g.seconds >= 60) t.append('\n').append(T.s("{0} played", time(g.seconds)));
    Board board = g.machine == Machine.MAME ? Board.of(g.path) : null;
    if (board != null) t.append('\n').append(board.year.isEmpty() ? board.name + ".zip" : board.year + "   ·   " + board.name + ".zip").append(board.version().isEmpty() ? "" : "\n" + board.version());
    if (g.gone) t.append('\n').append(T.s("The file is not in its place."));
    // As it is on the shelf, and beside it what is known of it.
    LinearLayout r = k.row();
    ImageView face = new ImageView(this);
    int fw = land ? 118 : 158, fh = land ? 92 : 124;
    Bitmap now = carts.get(g, k.dp(fw), k.dp(fh), face::setImageBitmap, null);
    if (now != null) face.setImageBitmap(now);
    k.add(r, face, fw, fh);
    k.gap(r, 18);
    LinearLayout copy = k.col();
    k.put(copy, k.text(t, 14.5f, Ink.MUTED));
    if (g.free) for (String[] f : Games.FREE) if (f[0].equals(g.path)) {
      k.gap(copy, 8);
      k.put(copy, k.text(T.s("By {0}. Free: {1}.", f[2], f[3]), 14.5f, Ink.MUTED));
    }
    k.add(r, copy, 0, -2, 1);
    k.gap(s.body, 6);
    k.put(s.body, r);
    k.gap(s.body, 6);
    String bad = board == null || g.gone ? "" : warn(g, board);
    if (!bad.isEmpty()) {
      k.put(s.body, k.text(bad, 14.5f, 0xffffc98a));
      k.gap(s.body, 8);
    }
    s.go(g.played > 0 ? T.s("Continue") : T.s("Play"), "play", Kit.MAIN, () -> launch(g, false));
    if (g.played > 0) s.go(T.s("Start over"), "again", Kit.SECOND, () -> k.confirm(T.s("Start over?"), T.s("The game opens from the beginning. What the cartridge keeps by itself stays, and so do the moments you saved."), T.s("Start over"), () -> launch(g, true)));
    s.go(g.loved ? T.s("Remove from favorites") : T.s("Favorite"), "heart", Kit.SECOND, () -> {
      g.loved = !g.loved;
      games.save();
    });
    s.go(T.s("Change the name"), "edit", Kit.SECOND, () -> k.ask(T.s("Name of the game"), g.title, g.title, T.s("Save"), n -> {
      g.title = n;
      games.add(new ArrayList<Game>());
    }));
    s.go(T.s("Change the cover"), "image", Kit.SECOND, () -> dresser.one(g, null));
    s.go(T.s("Take off the shelf"), "trash", Kit.DANGER, () -> out(g));
    s.show();
  }

  /** What may keep a board from running here. Empty: nothing that is known. */
  private static String warn(Game g, Board b) {
    if (b.disc) return T.s("Besides this file, this machine had a hard disk, which is too large to play here.");
    StringBuilder l = new StringBuilder();
    File in = new File(g.path).getParentFile();
    for (Board n : b.needs()) if (!new File(in, n.name + ".zip").isFile()) l.append(l.length() > 0 ? ", " : "").append(n.name).append(".zip");
    if (l.length() > 0) return T.s("This game needs another file beside it, in the same folder: {0}.", l);
    if (b.bad) return T.s("The engine itself says that this machine does not run well in it.");
    return b.heavy ? T.s("This machine was a powerful one: on this tablet the game may go slowly.") : "";
  }

  private void out(Game g) {
    boolean ours = !g.free && g.path.contains("/" + getPackageName() + "/");
    Kit.Sheet s = k.sheet(T.s("Take off the shelf?"));
    s.say(g.free ? T.s("It came with the app: it can come back, in More options.") : ours ? T.s("The file that came from MEGA leaves the card too. In MEGA nothing changes.") : T.s("The file stays where it is, on the tablet or on the card."));
    s.go(T.s("Take it off, and keep what I saved"), null, Kit.MAIN, () -> away(g, ours, false));
    s.go(T.s("Take it off, with what I saved"), null, Kit.DANGER, () -> away(g, ours, true));
    s.go(T.s("Cancel"), null, Kit.SECOND, () -> {});
    s.show();
  }

  private void away(Game g, boolean file, boolean everything) {
    games.remove(g, everything);
    games.disk.execute(() -> {
      if (!file) return;
      // Other boards may take from this one what they do not have.
      if (g.machine == Machine.MAME)
        for (Game o : games.all()) {
          Board b = o.machine == Machine.MAME ? Board.of(o.path) : null;
          if (b != null) for (Board n : b.needs()) if (g.path.endsWith("/" + n.name + ".zip")) return;
        }
      new File(g.path).delete();
    });
    if (!g.free && !file) {
      Set<String> no = new HashSet<>(p.getStringSet("nao", new HashSet<String>()));
      no.add(g.id);
      p.edit().putStringSet("nao", no).apply();
    }
  }

  // ---- Looking for games -------------------------------------------------------------------------------------------------------------------------------

  private void search() {
    k.ask(T.s("Search"), T.s("Name of the game"), search, T.s("Search"), s -> {
      search = s;
      fill();
      if (list != null) list.setSelection(0);
    });
  }

  void more() {
    Kit.Sheet s = k.sheet(T.s("Add games"));
    s.go(T.s("Look on the tablet and on the card"), "card", Kit.MAIN, this::look);
    s.go(T.s("From my MEGA"), "cloud", Kit.SECOND, this::mega);
    s.go(T.s("From a MEGA link"), "link", Kit.SECOND, this::link);
    s.go(T.s("From the phone, by Bluetooth"), "tablet", Kit.SECOND, this::phone);
    s.say(T.s("The shelf opens the files of games you own: .sfc and .smc of the Super Nintendo, .md and .gen of the Mega Drive and .gba of the Game Boy Advance, also inside a .zip, a .7z or a .rar; and the games of the arcades, each one a .zip with its short name, such as sf2.zip."));
    s.show();
  }

  void look() {
    if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      requestPermissions(new String[] {android.Manifest.permission.READ_EXTERNAL_STORAGE}, 7);
      return;
    }
    Kit.Sheet s = k.sheet(T.s("Looking for games"));
    LinearLayout r = k.row();
    k.add(r, new ProgressBar(this), 42, 42);
    k.gap(r, 16);
    TextView say = k.text(T.s("Going through the folders…"), 14.5f, Ink.MUTED);
    k.add(r, say, 0, -2, 1);
    k.put(s.body, r);
    k.gap(s.body, 10);
    Finder f = new Finder(this);
    s.onClose = () -> f.stop = true;
    s.go(T.s("Stop"), null, Kit.SECOND, () -> {});
    s.show();
    Runnable count = new Runnable() {
      public void run() {
        if (!s.on()) return;
        if (f.count > 0) say.setText(f.count == 1 ? T.s("1 game found…") : T.s("{0} games found…", f.count));
        main.postDelayed(this, 300);
      }
    };
    main.post(count);
    Set<String> no = p.getStringSet("nao", new HashSet<String>());
    new Thread("procura") {
      public void run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
        List<Game> found = new ArrayList<>(f.everywhere());
        int seen = found.size();
        for (Iterator<Game> i = found.iterator(); i.hasNext(); ) if (no.contains(i.next().id)) i.remove();
        int n = games.add(found);
        main.post(() -> {
          if (isFinishing()) return;
          s.onClose = null;
          s.close();
          told(n, seen);
        });
      }
    }.start();
  }

  public void onRequestPermissionsResult(int what, String[] names, int[] given) {
    if (what == 7 && given.length > 0 && given[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) look();
  }

  private void told(int n, int seen) {
    if (n > 0) {
      k.toast(n == 1 ? T.s("1 new game on the shelf") : T.s("{0} new games on the shelf", n));
      fill();
      return;
    }
    Kit.Sheet s = k.sheet(seen > 0 ? T.s("Nothing new") : T.s("No games found"));
    s.say(seen > 0 ? T.s("The games that are on the tablet and on the card are already on the shelf.") : T.s("Copy the files of your games to a folder called Games, on the memory card or in the memory of the tablet, and look again."));
    if (!p.getStringSet("nao", new HashSet<String>()).isEmpty())
      s.go(T.s("Bring back the ones I took off"), "again", Kit.SECOND, () -> {
        p.edit().remove("nao").apply();
        look();
      });
    s.go(T.s("OK"), null, Kit.MAIN, () -> {});
    s.show();
  }

  private void phone() {
    Kit.Sheet s = k.sheet(T.s("From the phone, by Bluetooth"));
    s.say(T.s("1. On the phone, open the files, choose the game and tap Share, Bluetooth.\n2. Choose the tablet, and accept the file here.\n3. Come back to this screen and tap the button below."));
    s.go(T.s("I sent it: look for games"), "search", Kit.MAIN, this::look);
    s.show();
  }

  // ---- From MEGA -------------------------------------------------------------------------------------------------------------------------------------------------

  private void mega() {
    fetch(T.s("Your games in MEGA"), () -> Depot.mine(this), () -> {
      entering = true;
      startActivity(new Intent().setClassName(this, "os.cloudpanels.reader.Home").putExtra("destino", "mega").putExtra("volta", true));
    });
  }

  /** He went to sign in: with the account open, he comes back to the list. */
  private boolean entering;

  private void entered() {
    if (!entering) return;
    entering = false;
    games.disk.execute(() -> {
      if (Depot.open()) main.post(() -> {
        if (active) mega();
      });
    });
  }

  private void link() {
    Kit.Sheet s = k.sheet(T.s("From a MEGA link"));
    EditText v = k.field("https://mega.nz/folder/…", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 600);
    v.setSingleLine();
    s.say(T.s("The link of a file or of a folder of yours, with the key that comes after the #."));
    k.put(s.body, v);
    Runnable ok = () -> {
      String uri = v.getText().toString().trim();
      if (uri.isEmpty()) return;
      s.close();
      fetch(T.s("Games in this link"), () -> Depot.link(uri), null);
    };
    k.enter(v, ok);
    s.stay(T.s("Open"), null, Kit.MAIN, ok);
    s.show();
    k.keyboard(v);
  }

  private void fetch(String name, Fetch.Ask ask, Runnable enter) {
    new Fetch(this, k, games, this::bring).start(name, ask, enter);
  }

  private void bring(List<Depot.Item> l) {
    long sum = 0;
    for (Depot.Item i : l) {
      Peek in = Peek.had(this, i);
      sum += i.size + (in == null ? 0 : in.size); // What is inside, once it is out.
    }
    long need = sum;
    games.disk.execute(() -> {
      File box = Carrier.place(this, need);
      main.post(() -> {
        if (box == null) {
          k.confirm(T.s("There is no room"), T.s("The tablet and the card do not have room for all of this. Bring fewer games at a time, or free some space."), T.s("OK"), () -> {});
          return;
        }
        Carrier.add(this, l);
        carried = true;
        fill();
        watch();
      });
    });
  }

  // ---- The rest ------------------------------------------------------------------------------------------------------------------------------------------------------

  private void options() {
    Kit.Sheet s = k.sheet(T.s("Play"));
    s.go(T.s("Add games"), "plus", Kit.MAIN, this::more);
    if (games.missing()) s.go(T.s("Bring back the free games"), "again", Kit.SECOND, games::restore);
    s.go(T.s("How it works"), "play", Kit.SECOND, () -> lesson(false));
    s.go(T.s("Covers of the games"), "image", Kit.SECOND, dresser::all);
    s.go(T.s("Feel of the buttons"), "touch", Kit.SECOND, () -> {
      Game last = games.latest();
      Touch.open(k, last == null ? Machine.SNES : last.machine);
    });
    s.go(T.s("Speed on this tablet"), "clock", Kit.SECOND, this::speeds);
    s.go(T.s("Who made the engines and the free games"), "info", Kit.SECOND, this::credits);
    if (left > 0) s.go(T.s("Games of the consoles that left: {0}", much(left)), "trash", Kit.SECOND, this::clear);
    s.show();
  }

  /** What the files of the consoles that are not here any more take on the card, in bytes. */
  private volatile long left;

  private static String much(long n) {
    return n >= 1 << 30 ? String.format(T.locale, "%.1f GB", n / 1073741824f) : Math.max(1, n >> 20) + " MB";
  }

  private void clear() {
    Kit.Sheet s = k.sheet(T.s("Games of the consoles that left"));
    s.say(T.s("They came from your MEGA to the tablet, and take {0}. In MEGA they stay as they are. What you saved in each game is kept here, in any case.", much(left)));
    s.go(T.s("Leave them where they are"), null, Kit.MAIN, () -> {});
    s.go(T.s("Delete them from the tablet"), "trash", Kit.DANGER, () -> games.disk.execute(() -> {
      games.clear();
      left = games.left();
      main.post(() -> k.toast(T.s("Done.")));
    }));
    s.show();
  }

  private void speeds() {
    Kit.Sheet s = k.sheet(T.s("Speed on this tablet"));
    List<String[]> l = Pace.lines(this);
    s.say(l.isEmpty() ? T.s("Play for a while with each console, and here you see how fast each one ran on this tablet. 100% is the speed of the real one.") : T.s("How each console ran here, on average: how many pictures it showed in a second, and its speed. 100% is the speed of the real one."));
    for (String[] x : l) {
      LinearLayout r = k.pad(k.row(), 0, 6);
      k.add(r, k.text(x[0], 15, Ink.MUTED), 0, -2, 1);
      k.add(r, k.text(x[2], 13.5f, Ink.DIM), -2, -2);
      k.gap(r, 12);
      TextView much = k.strong(x[1], 15, Ink.TEXT);
      much.setGravity(Gravity.RIGHT);
      k.add(r, much, 48, -2);
      k.put(s.body, r);
      if (!x[3].isEmpty()) k.put(s.body, k.pad(k.text(T.s("The last time: {0}", x[3]), 13.5f, Ink.DIM), 0, 0, 0, 8));
    }
    s.go(T.s("OK"), null, Kit.MAIN, () -> {});
    s.show();
  }

  private void credits() {
    Kit.Sheet s = k.sheet(T.s("Who made this possible"));
    s.say(T.s("The engines are free projects, made by many people over many years. CLOUDE OS only gives them a shelf, a screen and buttons, and is free as they ask. The code of all of them comes with each version, on the page of the app."));
    s.say("Snes9x 2005  ·  Snes9x, " + T.s("non-commercial") + "\nPicoDrive  ·  PicoDrive, " + T.s("non-commercial") + "\ngpSP  ·  GPL 2\nMAME 2003-Plus  ·  MAME, " + T.s("non-commercial") + "\nlibretro  ·  MIT\nlibarchive  ·  BSD\nXZ Utils  ·  0BSD");
    s.say(T.s("The consoles and the controllers are from the photos of Evan-Amos, who gave them to everybody. The television, the arcade and what is around them were made for CLOUDE OS."));
    s.say(T.s("The games that came with the app:"));
    StringBuilder o = new StringBuilder();
    for (String[] f : Games.FREE) o.append(o.length() > 0 ? "\n" : "").append(f[1]).append("  ·  ").append(f[2]).append("  ·  ").append(f[3]);
    s.say(o);
    s.say(T.s("The covers come from libretro-thumbnails, kept by volunteers, and the list that tells which is the one of each game was made from libretro-database (CC BY-SA 4.0). Each cover belongs to who made its game."));
    s.say(T.s("The names of the consoles belong to their owners, and are here only to say which games each engine opens."));
    s.go(T.s("Read the licenses"), "file", Kit.SECOND, this::licences);
    s.show();
  }

  private void licences() {
    List<String> names = new ArrayList<>();
    try {
      for (String n : getAssets().list("licencas")) names.add(n.replace(".txt", ""));
    } catch (IOException e) {
      return;
    }
    k.choose(T.s("Read the licenses"), names, -1, n -> {
      try (InputStream in = getAssets().open("licencas/" + names.get(n) + ".txt")) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int i; (i = in.read(b)) > 0; ) o.write(b, 0, i);
        Kit.Sheet s = k.sheet(names.get(n)).wide(620);
        TextView t = k.text(o.toString("UTF-8"), 12, Ink.MUTED);
        k.put(s.body, t);
        s.show();
      } catch (IOException e) {
        k.toast(T.s("This part is not in the app."));
      }
    });
  }
}
