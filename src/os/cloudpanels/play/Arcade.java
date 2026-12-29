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

/** The shelf: every game, on the cartridge of its console, and the last one ready to go on. */
public final class Arcade extends Activity {
  static final String ALL = "tudo", LOVED = "favoritos";
  private static final int PLAY = 1;
  Kit k;
  Games games;
  private SharedPreferences p;
  private Carts carts;
  private Faces faces;
  private Dresser dresser;
  private ListView list;
  private LinearLayout head;
  private Rows rows;
  private FrameLayout all;
  private String shelf = ALL, search = "";
  private boolean active, land;
  private int columns = 3;
  private Lesson lesson;
  private final Handler main = new Handler(Looper.getMainLooper());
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
    shelf = p.getString("prateleira", ALL);
    carts = new Carts(this, k.semi);
    faces = Faces.of(this);
    dresser = new Dresser(this, k, games);
    if (b != null) {
      open = b.getString("aberto");
      dresser.waits(b.getString("capa"));
    }
    all = new FrameLayout(this);
    setContentView(all);
    if (!p.getBoolean("licao", false)) lesson();
    else page();
    if (b == null) order(getIntent());
    registerReceiver(painted, new IntentFilter(Painter.DONE));
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    order(i);
  }

  /** From the first screen: straight to the last game, or only to the shelf. */
  private void order(Intent i) {
    if (!"retomar".equals(i.getStringExtra("destino")) || lesson != null) return;
    i.removeExtra("destino");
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
    } else if (!shelf.equals(ALL)) shelf(ALL);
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

  private void lesson() {
    lesson = new Lesson(k, this::learned);
    all.removeAllViews();
    all.addView(lesson.view(), new FrameLayout.LayoutParams(-1, -1));
    all.setBackgroundColor(0xff0a1018);
  }

  private void learned() {
    p.edit().putBoolean("licao", true).apply();
    lesson = null;
    page();
    fill();
    order(getIntent());
  }

  // ---- The screen ----------------------------------------------------------------------------------------------------

  private void page() {
    all.removeAllViews();
    land = k.land();
    all.setBackgroundColor(0xff0a1018);
    LinearLayout l = k.col();
    boolean narrow = k.width() < 420;
    int side = narrow ? 14 : 24;
    LinearLayout top = k.pad(k.row(), narrow ? 6 : 14, 10, narrow ? 8 : 16, 4);
    k.add(top, k.icon("back", T.s("Back"), this::finish), 46, 46);
    k.gap(top, 4);
    k.add(top, k.title(T.s("Play"), 27), 0, -2, 1);
    k.add(top, k.icon("search", T.s("Search"), this::search), 46, 46);
    k.add(top, k.icon("plus", T.s("Add games"), this::more), 46, 46);
    k.add(top, k.icon("more", T.s("More options"), this::options), 46, 46);
    k.put(l, top);
    list = new ListView(this);
    list.setDivider(null);
    list.setCacheColorHint(0);
    list.setSelector(new android.graphics.drawable.ColorDrawable(0));
    list.setItemsCanFocus(true);
    list.setVerticalFadingEdgeEnabled(false);
    list.setVerticalScrollBarEnabled(false);
    head = k.pad(k.col(), side, 6, side, 6);
    head.setLayoutParams(new AbsListView.LayoutParams(-1, -2));
    list.addHeaderView(head, null, false);
    View end = new View(this);
    end.setLayoutParams(new AbsListView.LayoutParams(-1, k.dp(24)));
    list.addFooterView(end, null, false);
    columns = Math.max(2, Math.min(6, (k.width() - 2 * side) / 168));
    rows = new Rows(side);
    list.setAdapter(rows);
    k.add(l, list, -1, 0, 1);
    all.addView(l, new FrameLayout.LayoutParams(-1, -1));
    Kit.whole(this);
    Light.warm(this);
    fill();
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
      if (shelf.equals(ALL) || shelf.equals(LOVED) && g.loved || g.machine.id.equals(shelf)) l.add(g);
    }
    return l;
  }

  private static String plain(String s) {
    return java.text.Normalizer.normalize(s.toLowerCase(T.locale), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
  }

  private void fill() {
    if (head == null) return;
    head.removeAllViews();
    boolean own = false;
    for (Game g : games.all()) own |= !g.free;
    if (search.isEmpty()) {
      Game last = games.latest();
      if (last != null) k.add(head, new Again(last), -1, land ? 176 : 206);
      else if (games.ready()) k.put(head, welcome());
      k.gap(head, 14);
    }
    if (Carrier.on() || Carrier.failed > 0) {
      k.put(head, moving());
      k.gap(head, 12);
    } else if (last() && !own && search.isEmpty()) {
      k.put(head, bring());
      k.gap(head, 12);
    }
    if (!search.isEmpty()) {
      LinearLayout r = k.row();
      k.add(r, k.one(k.strong(T.s("Searching for “{0}”", search), 16, Ink.TEXT)), 0, -2, 1);
      k.add(r, k.button(T.s("Clear"), Kit.SECOND, () -> {
        search = "";
        fill();
      }), -2, 44);
      k.put(head, r);
    } else if (games.ready()) k.put(head, tabs());
    List<Game> l = shown();
    Machine bare = search.isEmpty() ? Machine.of(shelf) : null;
    if (l.isEmpty() && games.ready() && bare != null) {
      k.gap(head, 14);
      k.put(head, nothing(bare));
    } else if (l.isEmpty() && games.ready()) {
      k.gap(head, 26);
      TextView t = k.text(!search.isEmpty() ? T.s("No game with this name.") : shelf.equals(LOVED) ? T.s("Hold a cartridge and choose Favorite to have it here.") : T.s("No games here yet."), 15, Ink.MUTED);
      t.setGravity(Gravity.CENTER);
      k.put(head, t);
    }
    rows.set(l);
  }

  private boolean last() {
    return games.latest() != null;
  }

  /** A console that has no game yet: what it plays, and how a game comes to it. */
  private View nothing(Machine m) {
    LinearLayout c = k.card();
    k.pad(c, 20, 18);
    k.put(c, k.title(T.s("No games of {0} yet", m.title()), 21));
    k.gap(c, 7);
    String s = m.disc()
        ? T.s("The console is ready, and waits for the first disc. It plays .chd, .pbp, .iso and .cue with its .bin. A disc has from 100 to 700 MB: put it on the memory card, or bring it from your MEGA.")
        : T.s("The console is ready, and waits for the first game. It plays files that end in {0}, also inside a .zip. Put them on the memory card, send them from the phone or bring them from your MEGA.", m.endings());
    k.put(c, k.text(s, 15, Ink.MUTED));
    k.gap(c, 14);
    k.put(c, k.button(T.s("Add games"), "plus", Kit.MAIN, this::more));
    return c;
  }

  /** The consoles, and under them all the games, and the favourites. */
  private View tabs() {
    Map<Machine, Integer> n = new EnumMap<>(Machine.class);
    int loved = 0;
    for (Game g : games.all()) {
      Integer c = n.get(g.machine);
      n.put(g.machine, c == null ? 1 : c + 1);
      if (g.loved) loved++;
    }
    if (!shelf.equals(ALL) && !shelf.equals(LOVED) && Machine.of(shelf) == null || shelf.equals(LOVED) && loved == 0) shelf = ALL;
    LinearLayout l = k.col();
    k.put(l, new Rack(k, n, Machine.of(shelf), m -> shelf(m == null ? ALL : m.id)));
    k.gap(l, 12);
    LinearLayout r = k.row();
    k.add(r, tab(T.s("All"), games.all().size(), 0, ALL), -2, 42);
    if (loved > 0) {
      k.gap(r, 8);
      k.add(r, tab(T.s("Favorites"), loved, 0xffff919d, LOVED), -2, 42);
    }
    k.gap(r, 14);
    seeking = k.one(k.text("", 13, Ink.MUTED));
    seeking.setGravity(Gravity.RIGHT);
    k.add(r, seeking, 0, -2, 1);
    seek();
    k.put(l, r);
    return l;
  }

  /** How the search for the real covers goes, while it goes. */
  private TextView seeking;

  private void seek() {
    if (seeking != null) seeking.setText(faces.busy ? faces.how() : "");
  }

  private View tab(String name, int n, int color, String which) {
    boolean on = shelf.equals(which);
    TextView v = on ? k.strong(name + "  " + n, 13.5f, Ink.LIME) : k.text(name + "  " + n, 13.5f, Ink.MUTED);
    v.setSingleLine();
    k.pad(v, 14, 0);
    v.setBackground(Ink.touch(k.density, on ? Ink.alpha(Ink.LIME, .12f) : 0x00101010, 11, on ? Ink.alpha(Ink.LIME, .36f) : 0xff2c3a4c));
    if (color != 0) {
      android.graphics.drawable.GradientDrawable dot = Ink.box(k.density, color, 5, 0);
      dot.setBounds(0, 0, k.dp(9), k.dp(9));
      v.setCompoundDrawables(dot, null, null, null);
      v.setCompoundDrawablePadding(k.dp(8));
    }
    v.setContentDescription(name);
    k.act(v, () -> shelf(which));
    return v;
  }

  private void shelf(String which) {
    shelf = which;
    p.edit().putString("prateleira", which).apply();
    fill();
  }

  // ---- The card of the last game -----------------------------------------------------------------------------------------

  /** The last game, on the screen where it stopped, with its colours all around. */
  private final class Again extends FrameLayout {
    Again(Game g) {
      super(Arcade.this);
      File shot = new File(g.folder(Arcade.this), "auto.jpg");
      File f = shot.isFile() ? shot : g.cover(Arcade.this).isFile() ? g.cover(Arcade.this) : null;
      Glow glow = new Glow(f, g.machine.color);
      addView(glow, new LayoutParams(-1, -1));
      LinearLayout r = k.pad(k.row(), 14, 14, 16, 14);
      addView(r, new LayoutParams(-1, -1));
      Pic pic = new Pic(Arcade.this, k.dp(10));
      pic.fy = .5f;
      if (f != null) pic.load(f, null, 1000);
      else pic.plain = Ink.mix(g.machine.color, 0xff000000, .35f);
      int high = (land ? 176 : 206) - 28;
      k.add(r, pic, Math.min(k.width() * 44 / 100, Math.round(high * 4 / 3f)), -1);
      k.gap(r, 18);
      LinearLayout copy = k.col();
      TextView label = k.strong(T.s("KEEP PLAYING"), 11.5f, Ink.ONLIME);
      k.pad(label, 9, 6);
      label.setBackground(Ink.box(k.density, Ink.LIME, 6, 0));
      k.add(copy, label, -2, -2);
      k.gap(copy, 11);
      k.put(copy, k.most(k.title(g.title, 22), 2));
      k.gap(copy, 5);
      k.put(copy, k.one(k.text(g.machine.title() + (g.seconds >= 60 ? "   ·   " + time(g.seconds) : ""), 13.5f, 0xffd3dce6)));
      k.push(copy);
      k.add(copy, k.middle(T.s("Continue"), "play", Kit.MAIN, () -> launch(g, false)), -1, 48);
      k.add(r, copy, 0, -1, 1);
      View press = new View(Arcade.this);
      press.setBackground(Ink.touch(k.density, 0, 20, 0));
      addView(press, 1, new LayoutParams(-1, -1));
      k.act(press, () -> launch(g, false));
      k.hold(press, () -> about(g));
      press.setContentDescription(g.title);
    }
  }

  /** A picture so far out of focus that only its colours are left. */
  private final class Glow extends View {
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private Bitmap b;

    Glow(File f, int color) {
      super(Arcade.this);
      setBackground(Ink.box(k.density, Ink.mix(color, 0xff0d1520, .7f), 20, 0xff2c3b4e));
      if (f == null) return;
      games.disk.execute(() -> {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 8;
        Bitmap s = BitmapFactory.decodeFile(f.getPath(), o);
        if (s == null) return;
        Bitmap t = Bitmap.createScaledBitmap(s, 7, 5, true);
        main.post(() -> {
          b = t;
          invalidate();
        });
      });
    }

    protected void onDraw(Canvas c) {
      if (b == null) return;
      BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
      Matrix m = new Matrix();
      m.setScale(getWidth() / 7f, getHeight() / 5f);
      s.setLocalMatrix(m);
      p.setShader(s);
      RectF r = new RectF(1, 1, getWidth() - 1, getHeight() - 1);
      p.setColor(0xff000000);
      c.drawRoundRect(r, k.dp(20), k.dp(20), p);
      p.setShader(null);
      p.setColor(0x8c0a1018);
      c.drawRoundRect(r, k.dp(20), k.dp(20), p);
    }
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
        for (int n = 0; n < columns; n++) k.add(r, new Case(), 0, -2, 1);
      }
      for (int n = 0; n < columns; n++) ((Case) r.getChildAt(n)).set(i * columns + n < l.size() ? l.get(i * columns + n) : null, n == 0, n == columns - 1);
      return r;
    }
  }

  /** One place on the shelf: the cartridge, the plank it stands on, and its name. */
  private final class Case extends LinearLayout {
    private final Stand stand = new Stand();
    private final TextView name = k.most(k.text("", 13, 0xffd7e0ea), 2);
    private Game g;

    Case() {
      super(Arcade.this);
      setOrientation(VERTICAL);
      name.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
      name.setLineSpacing(0, 1.12f);
      k.pad(name, 8, 7, 8, 0);
      k.add(this, stand, -1, 164);
      k.add(this, name, -1, 44);
      k.act(this, () -> {
        if (g != null) stand.go(() -> launch(g, false));
      });
      k.hold(this, () -> {
        if (g != null) about(g);
      });
    }

    void set(Game now, boolean first, boolean last) {
      g = now;
      name.setText(g == null ? "" : g.title);
      name.setTextColor(g != null && g.gone ? Ink.DIM : 0xffd7e0ea);
      setContentDescription(g == null ? null : g.title);
      setClickable(g != null);
      setFocusable(g != null);
      setImportantForAccessibility(g == null ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES);
      stand.set(g, first, last);
    }

    protected void drawableStateChanged() {
      super.drawableStateChanged();
      stand.pressed(isPressed() || isFocused());
    }
  }

  private final class Stand extends View {
    private final Paint p = new Paint(3), line = new Paint(1);
    private final RectF r = new RectF();
    private Game g;
    private Bitmap b;
    private boolean first, last, down;
    private float leaves;

    Stand() {
      super(Arcade.this);
    }

    void set(Game now, boolean first, boolean last) {
      if (now != g) b = null;
      g = now;
      this.first = first;
      this.last = last;
      leaves = 0;
      ask();
      invalidate();
    }

    void pressed(boolean yes) {
      if (down == yes) return;
      down = yes;
      invalidate();
    }

    /** It goes up, as when it is taken to the console. */
    void go(Runnable then) {
      android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1);
      a.setDuration(170);
      a.addUpdateListener(x -> {
        leaves = (Float) x.getAnimatedValue();
        invalidate();
      });
      a.start();
      main.postDelayed(then, 120);
      main.postDelayed(() -> {
        leaves = 0;
        invalidate();
      }, 1500);
    }

    private void ask() {
      int w = getWidth(), h = getHeight() - k.dp(12);
      if (g == null || w == 0) return;
      Game mine = g;
      b = carts.get(g, w - k.dp(16), h - k.dp(8), x -> {
        if (mine != g) return;
        b = x;
        invalidate();
      });
      if (!g.cover(Arcade.this).isFile() && !g.box(Arcade.this).isFile()) want(g);
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      ask();
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), plank = k.dp(12), y = h - plank;
      // The plank goes from one side to the other of the row.
      line.setShader(new LinearGradient(0, y, 0, h, 0xff34465c, 0xff1a2533, Shader.TileMode.CLAMP));
      line.setColor(0xff000000);
      r.set(first ? 0 : -20, y, last ? w : w + 20, h);
      c.save();
      c.clipRect(0, 0, w, h);
      c.drawRoundRect(r, k.dp(4), k.dp(4), line);
      line.setShader(null);
      line.setColor(0x40ffffff);
      c.drawRect(first ? k.dp(3) : 0, y, last ? w - k.dp(3) : w, y + Math.max(1, k.density), line);
      c.restore();
      if (g == null || b == null) return;
      float bw = b.getWidth(), x = (w - bw) / 2;
      // Its shadow on the plank.
      line.setColor(0x66000000);
      r.set(x + bw * .08f, y - k.dp(2), x + bw * .92f, y + k.dp(5));
      c.drawOval(r, line);
      float s = down ? .955f : 1;
      c.save();
      c.scale(s, s, w / 2, y);
      p.setAlpha(Math.round((g.gone ? 90 : 255) * (1 - leaves)));
      c.drawBitmap(b, x, y - b.getHeight() - leaves * k.dp(26), p);
      if (g.loved) {
        float cx = x + bw - k.dp(13), cy = y - k.dp(16);
        line.setColor(0xf0121b28);
        c.drawCircle(cx, cy, k.dp(13), line);
        c.translate(cx - k.dp(8), cy - k.dp(8));
        k.glyph("heart", 16, 0xffff919d).draw(c);
      }
      c.restore();
    }
  }

  // ---- The faces of the games ---------------------------------------------------------------------------------------------------------

  private final LinkedHashSet<Game> faceless = new LinkedHashSet<>();
  private String painting;

  private void want(Game g) {
    if (g.gone || p.getInt("semcapa-" + g.id, 0) >= 2) return;
    // A disc comes out of its ZIP when he plays it, and not only for its picture.
    if (g.machine.disc() && g.inner != null && g.played == 0) return;
    faceless.add(g);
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
          File f = g.machine.disc() && g.inner != null ? Zips.had(Arcade.this, g) : g.file(Arcade.this);
          startService(new Intent(Arcade.this, Painter.class).putExtra(Stage.ID, g.id).putExtra(Stage.MACHINE, g.machine.id).putExtra(Stage.FILE, f.getPath()));
          main.postDelayed(late, g.machine.disc() ? 200000 : 40000);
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
    if (list == null || lesson != null) return;
    for (int i = 0; i < list.getChildCount(); i++)
      if (list.getChildAt(i) instanceof LinearLayout && list.getChildAt(i) != head)
        for (int n = 0; n < ((LinearLayout) list.getChildAt(i)).getChildCount(); n++) {
          View v = ((LinearLayout) list.getChildAt(i)).getChildAt(n);
          if (v instanceof Case && ((Case) v).g != null && ((Case) v).g.id.equals(id)) ((Case) v).stand.ask();
        }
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
    launch(g, fresh, g.falls >= 2);
  }

  private void launch(Game g, boolean fresh, boolean safe) {
    if (launching || isFinishing()) return;
    if (!playable()) {
      k.confirm(T.s("This device cannot run the games"), T.s("Its processor lacks what the engines need."), T.s("OK"), () -> {});
      return;
    }
    launching = true;
    main.postDelayed(() -> launching = false, 1500);
    Wait wait = g.machine.disc() && g.inner != null ? new Wait(g) : null;
    games.disk.execute(() -> {
      File f;
      try {
        f = g.file(this, wait);
        if (wait != null && !wait.end()) return;
      } catch (IOException e) {
        boolean gave = wait != null && !wait.end(), full = "lugar".equals(e.getMessage());
        main.post(() -> {
          launching = false;
          if (gave || isFinishing()) return;
          if (full) {
            k.confirm(T.s("There is no room"), T.s("This disc has to come out of its ZIP, and the tablet and the card do not have room for it."), T.s("OK"), () -> {});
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

  /** While a disc comes out of its ZIP: it takes minutes, and happens only once. */
  private final class Wait implements Game.Going, Runnable {
    private final Game g;
    private Kit.Sheet s;
    private TextView say;
    private volatile long done, all;
    private volatile boolean gave, over;

    Wait(Game g) {
      this.g = g;
      main.postDelayed(this, 700);
    }

    public boolean out(long done, long all) {
      this.done = done;
      this.all = all;
      return !gave;
    }

    /** False: he did not want to wait. */
    boolean end() {
      over = true;
      main.post(() -> {
        if (s == null) return;
        s.onClose = null;
        s.close();
      });
      return !gave;
    }

    public void run() {
      if (over || isFinishing()) return;
      if (s == null) {
        s = k.sheet(g.title);
        s.say(T.s("The disc is coming out of its ZIP, to the card. It happens only the first time, and takes a few minutes."));
        LinearLayout r = k.row();
        k.add(r, new ProgressBar(Arcade.this), 42, 42);
        k.gap(r, 16);
        say = k.strong("", 15, Ink.TEXT);
        k.add(r, say, 0, -2, 1);
        k.put(s.body, r);
        k.gap(s.body, 10);
        s.go(T.s("Stop"), null, Kit.SECOND, () -> {});
        s.onClose = () -> gave = true;
        s.dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        s.show();
      }
      say.setText(all <= 0 ? "" : T.s("{0} of {1} MB", done >> 20, all >> 20));
      main.postDelayed(this, 500);
    }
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
        fell(g);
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
      if (i.hasExtra(Stage.SPEED)) Pace.heard(this, g.machine, i.getIntExtra(Stage.SPEED, 100), i.getIntExtra(Stage.SEEN, 0));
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

  /** The engine closed without saying anything. */
  private void fell(Game g) {
    g.falls++;
    games.save();
    Kit.Sheet s = k.sheet(T.s("The game closed by itself"));
    s.say(T.s("Only the game closed: everything else is in its place, and so is what was saved. It may work another way."));
    s.go(T.s("Try the safe way"), "play", Kit.MAIN, () -> launch(g, false, true));
    s.go(T.s("Start over, without the last moment"), "again", Kit.SECOND, () -> launch(g, true, false));
    s.go(T.s("Leave it"), null, Kit.GHOST, () -> {});
    s.show();
  }

  // ---- One game ----------------------------------------------------------------------------------------------------------------------------------

  private void about(Game g) {
    Kit.Sheet s = k.sheet(g.title);
    String size = g.size >= 1 << 20 ? String.format(T.locale, "%.1f MB", g.size / 1048576f) : (g.size >> 10) + " KB";
    StringBuilder t = new StringBuilder(g.machine.title()).append("   ·   ").append(size);
    if (g.seconds >= 60) t.append('\n').append(T.s("{0} played", time(g.seconds)));
    if (g.discs != null) t.append('\n').append(T.s("{0} discs", g.discs.length));
    if (g.gone) t.append('\n').append(T.s("The file is not in its place."));
    // As it is on the shelf, and beside it what is known of it.
    LinearLayout r = k.row();
    ImageView face = new ImageView(this);
    int fw = land ? 118 : 158, fh = land ? 92 : 124;
    Bitmap now = carts.get(g, k.dp(fw), k.dp(fh), face::setImageBitmap);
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
      if (g.machine.disc()) Zips.forget(this, g);
      if (!file) return;
      if (!g.machine.disc() || g.inner != null) {
        new File(g.path).delete();
        return;
      }
      for (File f : Disc.files(g.discs != null ? g.discs : new String[] {g.path})) f.delete();
      new File(g.path).getParentFile().delete(); // Its folder, when nothing else is in it.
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
      list.setSelection(0);
    });
  }

  private void more() {
    Kit.Sheet s = k.sheet(T.s("Add games"));
    s.go(T.s("Look on the tablet and on the card"), "card", Kit.MAIN, this::look);
    s.go(T.s("From my MEGA"), "cloud", Kit.SECOND, this::mega);
    s.go(T.s("From a MEGA link"), "link", Kit.SECOND, this::link);
    s.go(T.s("From the phone, by Bluetooth"), "tablet", Kit.SECOND, this::phone);
    s.say(T.s("The shelf opens the files of games you own: .nes, .sfc, .md, .sms, .gg, .gb, .gbc, .gba and .a26, and the discs of PlayStation: .cue with its .bin, .chd, .pbp and .iso. They may be inside a .zip."));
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

  private interface Ask {
    List<Depot.Item> of() throws Exception;
  }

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

  /** enter: where one goes to open the account, when that is what is missing. */
  private void fetch(String name, Ask ask, Runnable enter) {
    Kit.Sheet s = k.sheet(name).wide(600);
    k.gap(s.body, 8);
    LinearLayout r = k.row();
    k.add(r, new ProgressBar(this), 42, 42);
    k.gap(r, 16);
    k.add(r, k.text(T.s("Asking MEGA…"), 14.5f, Ink.MUTED), 0, -2, 1);
    k.put(s.body, r);
    k.gap(s.body, 8);
    s.show();
    new Thread("mega") {
      public void run() {
        List<Depot.Item> got = null;
        Throwable bad = null;
        boolean in = true;
        try {
          if (enter != null) {
            os.cloudpanels.reader.Shelves.of(Arcade.this);
            in = Depot.open();
          }
          if (in) got = ask.of();
        } catch (Throwable e) {
          bad = e;
        }
        List<Depot.Item> l = got;
        Throwable why = bad;
        boolean entered = in;
        main.post(() -> {
          if (!s.on()) return;
          s.body.removeAllViews();
          if (!entered) {
            s.say(T.s("Sign in to your MEGA first, with the email and the password. It is the same sign-in of the comics."));
            s.go(T.s("Sign in to MEGA"), "lock", Kit.MAIN, enter);
          } else if (why != null) {
            s.say(Depot.trouble(why));
            s.go(T.s("Try again"), "sync", Kit.MAIN, () -> fetch(name, ask, enter));
          } else choose(s, l);
          s.fit();
        });
      }
    }.start();
  }

  /** The ones there are, to bring all or some. */
  private void choose(Kit.Sheet s, List<Depot.Item> l) {
    Set<String> had = new HashSet<>();
    for (Game g : games.all()) had.add(g.id);
    List<Depot.Item> fresh = new ArrayList<>();
    long sum = 0;
    for (Depot.Item i : l) {
      Machine m = Machine.named(i.name);
      if (i.parts != null && Carrier.has(this, i)) continue;
      if (m != null && had.contains(Game.hash(m.id + "/" + i.name.toLowerCase(Locale.US) + "/" + i.size))) continue;
      fresh.add(i);
      sum += i.size;
    }
    if (fresh.isEmpty()) {
      s.say(l.isEmpty() ? T.s("No games found there. The files need to end in .nes, .sfc, .md, .sms, .gg, .gb, .gbc, .gba or .a26, or be discs of PlayStation: .cue with its .bin, .chd or .pbp. A .zip is found when its folder has a name like Games.") : T.s("All of these are already on the shelf."));
      s.go(T.s("OK"), null, Kit.MAIN, () -> {});
      return;
    }
    s.say(T.s("They come to the card, and are played without internet. In MEGA nothing changes."));
    s.go(fresh.size() == 1 ? T.s("Bring it") : T.s("Bring all: {0} games, {1} MB", fresh.size(), Math.max(1, sum >> 20)), "save", Kit.MAIN, () -> bring(fresh));
    if (fresh.size() == 1) {
      s.say(fresh.get(0).name);
      return;
    }
    boolean[] on = new boolean[fresh.size()];
    TextView some = s.stay(T.s("Or tap the ones you want"), null, Kit.SECOND, () -> {
      List<Depot.Item> o = new ArrayList<>();
      for (int i = 0; i < on.length; i++) if (on[i]) o.add(fresh.get(i));
      if (o.isEmpty()) return;
      s.close();
      bring(o);
    });
    k.gap(s.body, 6);
    s.rows(fresh.size(), (i, old) -> {
      View v = k.line(old, "cart", Covers.pretty(fresh.get(i).name), kind(fresh.get(i)), () -> {
        on[i] = !on[i];
        int n = 0;
        for (boolean b : on) if (b) n++;
        some.setText(n == 0 ? T.s("Or tap the ones you want") : n == 1 ? T.s("Bring the one chosen") : T.s("Bring the {0} chosen", n));
        s.again();
      });
      v.setAlpha(1);
      v.setBackground(on[i] ? Ink.box(k.density, Ink.alpha(Ink.LIME, .14f), 12, Ink.alpha(Ink.LIME, .5f)) : null);
      return v;
    });
  }

  private static String kind(Depot.Item i) {
    Machine m = Machine.named(i.name);
    return (m == null ? "ZIP" : m.title()) + "   ·   " + (i.size >= 1 << 20 ? String.format(T.locale, "%.1f MB", i.size / 1048576f) : (i.size >> 10) + " KB");
  }

  private void bring(List<Depot.Item> l) {
    long sum = 0;
    for (Depot.Item i : l) sum += i.size;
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
    s.go(T.s("How it works"), "play", Kit.SECOND, this::lesson);
    s.go(T.s("Covers of the games"), "image", Kit.SECOND, dresser::all);
    s.go(T.s("Feel of the buttons"), "touch", Kit.SECOND, () -> {
      Game last = games.latest();
      Touch.open(k, last == null ? Machine.SNES : last.machine);
    });
    s.go(T.s("Speed on this tablet"), "clock", Kit.SECOND, this::speeds);
    s.go(T.s("Who made the engines and the free games"), "info", Kit.SECOND, this::credits);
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
    }
    s.go(T.s("OK"), null, Kit.MAIN, () -> {});
    s.show();
  }

  private void credits() {
    Kit.Sheet s = k.sheet(T.s("Who made this possible"));
    s.say(T.s("The engines are free projects, made by many people over many years. CLOUDE OS only gives them a shelf, a screen and buttons, and is free as they ask. The code of all of them comes with each version, on the page of the app."));
    s.say("FCEUmm  ·  GPL 2\nSnes9x 2005  ·  Snes9x, " + T.s("non-commercial") + "\nPicoDrive  ·  PicoDrive, " + T.s("non-commercial") + "\nGambatte  ·  GPL 2\ngpSP  ·  GPL 2\nPCSX ReARMed  ·  GPL 2\nStella 2014  ·  GPL 2\nlibretro  ·  MIT");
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
