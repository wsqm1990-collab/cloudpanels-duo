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
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Shelves;
import os.cloudpanels.reader.Together;
import os.cloudpanels.reader.Updater;

/** What the tablet shows when it is turned on: the hour, and the way back to what one was doing. */
public final class Desk extends Activity {
  private static final int START = 0, SETTINGS = 1, TOUR = 2;
  private Kit k;
  private SharedPreferences pref, reading;
  private Together together;
  private int page;
  private boolean active;
  private Tour tour;
  private TextView clock, date, news;
  private Read read;
  private Draw draw;
  private final BroadcastReceiver ear =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          if (Intent.ACTION_TIME_TICK.equals(i.getAction()) || Intent.ACTION_TIME_CHANGED.equals(i.getAction()) || Intent.ACTION_TIMEZONE_CHANGED.equals(i.getAction())) {
            tick();
            return;
          }
          // With the tablet just turned on, this screen is here before the Wi-Fi.
          if (page == START) fill();
          if (Health.calm() || !Updater.online(c)) return;
          together.visit();
          if (page != TOUR) Care.news(Desk.this, Desk.this::fill);
        }
      };

  protected void onCreate(Bundle state) {
    super.onCreate(state);
    Health.watch(this);
    k = new Kit(this);
    pref = getSharedPreferences("prefs", MODE_PRIVATE);
    reading = getSharedPreferences("independent", MODE_PRIVATE);
    together = Together.of(this);
    if (!reading.contains("vol")) reading.edit().putBoolean("vol", true).apply();
    if (!pref.contains("dedicated")) pref.edit().putBoolean("dedicated", true).apply();
    if (!pref.getBoolean("tour050", false) || "tutorial".equals(getIntent().getStringExtra("destino"))) tour();
    else if (state != null && state.getInt("page") == SETTINGS) settings();
    else start();
    Health.wake(this);
  }

  protected void onSaveInstanceState(Bundle b) {
    b.putInt("page", page);
    super.onSaveInstanceState(b);
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    k.closeAll();
    if ("tutorial".equals(i.getStringExtra("destino"))) {
      i.removeExtra("destino");
      tour();
    } else if ("ajustes".equals(i.getStringExtra("destino"))) {
      i.removeExtra("destino");
      settings();
    } else if (page != START) start();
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
      together.visit();
      Shelves.of(this).warm();
      if (page != TOUR) Care.news(this, this::fill);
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
    else tour.turned();
    k.turned();
  }

  public void onBackPressed() {
    if (page == TOUR) {
      if (!tour.back()) start();
    } else if (page == SETTINGS) start();
    else if (!Care.home(this)) super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (key == KeyEvent.KEYCODE_MENU && e.getRepeatCount() == 0 && page != TOUR) {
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
    pref.edit().putBoolean("tour050", true).apply();
    tour = new Tour(k, this::start);
    root(tour.view());
  }

  private void go(String activity, String where) {
    try {
      startActivity(new Intent().setClassName(this, activity).putExtra("destino", where));
      overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
    } catch (ActivityNotFoundException e) {
      k.toast("Esta parte não está no app.");
    }
  }

  private void toRead(String where) {
    go("os.cloudpanels.reader.Home", where);
  }

  /** art: the drawing to go on with. Null: all of them. */
  private void toDraw(File art) {
    startActivity(new Intent().setClassName(this, art == null ? "os.cloudpanels.brisa.Gallery" : "os.cloudpanels.brisa.Atelier").putExtra("arquivo", art == null ? null : art.getName()));
    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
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
    k.add(top, k.title("Cloude", 21), -2, -2);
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
    k.add(doors, draw = new Draw(), Kit.FILL, 0, 1);
    if (!land) k.gap(all, 16);
    k.add(first, quick(), Kit.FILL, land ? 88 : 96);
    root(all);
    tick();
    fill();
  }

  private LinearLayout quick() {
    LinearLayout r = k.row();
    boolean on = Radio.level(this) >= 0;
    k.add(r, Quick.square(k, on ? "wifi" : "nowifi", "Wi-Fi", on, () -> Quick.networks(k)), 0, Kit.FILL, 1);
    k.gap(r, 13);
    k.add(r, Quick.square(k, "sun", "Brilho", false, () -> Quick.panel(k, this::settings)), 0, Kit.FILL, 1);
    k.gap(r, 13);
    k.add(r, Quick.square(k, "sound", "Som", false, () -> Quick.panel(k, this::settings)), 0, Kit.FILL, 1);
    k.gap(r, 13);
    k.add(r, Quick.square(k, "settings", "Ajustes", false, this::settings), 0, Kit.FILL, 1);
    r.setTag(on);
    quick = r;
    return r;
  }

  private LinearLayout quick;

  private static final String[] DAYS = {"domingo", "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado"};
  private static final String[] MONTHS = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"};

  private void tick() {
    if (page != START || clock == null) return;
    clock.setText(Bits.hour(this));
    Calendar t = Calendar.getInstance();
    int d = t.get(Calendar.DAY_OF_MONTH);
    date.setText(DAYS[t.get(Calendar.DAY_OF_WEEK) - 1] + ", " + (d == 1 ? "1º" : "" + d) + " de " + MONTHS[t.get(Calendar.MONTH)]);
  }

  /** What was read or drawn may have changed, here or on the iPad. */
  private void fill() {
    if (page != START || read == null || !active) return;
    read.fill();
    draw.fill();
    String s = Health.calm()
        ? "O app fechou sozinho 2 vezes. Toque para ver."
        : Care.fresh != null ? "Versão nova do CLOUDE OS. Toque para atualizar." : together.on() ? "Junto com o iPad   ·   " + together.state() : "";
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
      TextView all = k.button("Biblioteca", "library", Kit.SECOND, () -> toRead("biblioteca"));
      k.add(foot, all, -2, 48);
      k.push(foot);
      ImageView go = k.icon("arrow", "Ler", 25, Ink.ONLIME, Ink.LIME, this::open);
      go.setBackground(Ink.touch(k.density, Ink.LIME, 28, 0));
      k.add(foot, go, 56, 56);
      k.put(copy, foot);
      k.add(r, copy, 0, -1, 1);
      k.act(this, this::open);
      setContentDescription("Ler");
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
      label.setText(any ? "CONTINUAR LENDO" : "COMECE POR AQUI");
      name.setText(any ? reading.getString("ultimaTitulo", "HQ") : "Suas HQs");
      where.setText(any ? "Página " + at + (of > 0 ? " de " + of : "") : "Do MEGA, do tablet ou do cartão de memória.");
      how.setText(any && reading.getBoolean("ultimaLonge", false) ? "Você parou no iPad" : "");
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

  /** Back to the drawing, or into the gallery. */
  private final class Draw extends FrameLayout {
    private final Pic pic = new Pic(Desk.this, k.dp(20));
    private final TextView what;

    Draw() {
      super(Desk.this);
      pic.shade = .62f;
      pic.fy = .22f;
      addView(pic, new LayoutParams(-1, -1));
      LinearLayout foot = k.pad(k.row(), 20, 16);
      LinearLayout copy = k.col();
      k.put(copy, k.title("Desenhar", 27));
      k.gap(copy, 3);
      what = k.put(copy, k.one(k.text("", 15, 0xffe3dfe6)));
      k.add(foot, copy, 0, -2, 1);
      TextView all = k.button("Galeria", "grid", Kit.SECOND, () -> toDraw(null));
      all.setBackground(Ink.touch(k.density, 0xcc1b1420, 11, 0x40ffffff));
      k.add(foot, all, -2, 46);
      addView(foot, new LayoutParams(-1, -2, Gravity.BOTTOM));
      View press = new View(Desk.this);
      press.setBackground(Ink.touch(k.density, 0, 20, 0));
      addView(press, 1, new LayoutParams(-1, -1));
      k.act(press, this::open);
      press.setContentDescription("Desenhar");
    }

    private File art() {
      String id = pref.getString("lastArt", "");
      if (!id.endsWith(".cpstudio") || id.indexOf('/') >= 0) return null;
      File f = new File(new File(getFilesDir(), "desenhos"), id);
      return f.isFile() ? f : null;
    }

    private void open() {
      toDraw(Health.calm() ? null : art());
    }

    void fill() {
      File art = art(), look = new File(getFilesDir(), "capa-desenho.jpg");
      what.setText(art == null ? "Comece um desenho novo" : pref.getString("lastArtName", "Continuar o desenho"));
      boolean mine = art != null && !Health.calm() && art.getName().equals(pref.getString("lookOf", "")) && look.isFile();
      pic.load(mine ? look : null, "capa-desenhar.jpg", 380);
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
    k.add(top, k.icon("back", "Voltar", this::start), 46, 46);
    k.gap(top, 4);
    k.add(top, k.title("Ajustes", 27), 0, -2, 1);
    k.add(top, new Bits(k, true), -2, -2);
    k.put(all, top);
    ScrollView scroll = new ScrollView(this);
    scroll.setId(7);
    LinearLayout in = k.pad(k.col(), narrow ? 14 : 24, 8, narrow ? 14 : 24, 28);
    scroll.addView(in);
    k.add(all, scroll, -1, 0, 1);

    LinearLayout c = part(in, "Tela e som");
    Quick.light(k, c);
    Quick.sound(k, c);
    k.setting(c, "clock", "Apagar a tela sozinha", "Depois de um tempo sem tocar no tablet.", k.select(rest(Light.rest(this)), this::rest));
    k.setting(c, "rotate", "Girar a tela com o tablet", null, k.flip("Girar a tela", Light.turns(this), yes -> Light.turns(this, yes)));

    c = part(in, "Conexões");
    String net = Radio.name(this);
    k.line(c, "wifi", "Wi-Fi", net.isEmpty() ? Radio.on(this) ? "Nenhuma rede" : "Desligado" : net, () -> Quick.networks(k));
    BluetoothAdapter blue = Quick.blue();
    k.setting(c, "link", "Bluetooth", "Para trazer arquivos do celular.", k.flip("Bluetooth", blue != null && blue.isEnabled(), yes -> {
      if (!Quick.blue(yes)) Quick.system(k, Settings.ACTION_BLUETOOTH_SETTINGS);
    }));
    k.line(c, "sync", "Ler junto com o iPad", together.on() ? together.email() + "   ·   " + together.state() : "Desligado", () -> Care.account(k, this::settings));

    c = part(in, "Leitura");
    k.line(c, "cloud", "Pastas do MEGA", "Trazer, trocar ou remover o link de uma pasta.", () -> toRead("pastas"));
    k.setting(c, "sound", "Virar páginas com o volume", "Volume − avança e volume + volta.", k.flip("Virar com o volume", reading.getBoolean("vol", false), yes -> reading.edit().putBoolean("vol", yes).apply()));

    c = part(in, "Sistema");
    boolean home = Care.home(this);
    if (home) k.line(c, "home", "Voltar ao início da Samsung", "O CLOUDE OS deixa de abrir sozinho.", () -> Care.leave(k));
    else k.line(c, "home", "Usar como sistema do tablet", "Liga já no CLOUDE OS, e o botão de início volta para cá.", () -> Care.settle(k));
    if (Updater.possible()) k.line(c, "sync", "Atualizar o CLOUDE OS", Care.fresh != null ? "Versão " + Care.fresh.name + " pronta para baixar." : "Você está na " + Care.version(this) + ".", () -> Care.renew(k));
    rooms(c);
    k.line(c, "calendar", "Data e hora", null, () -> Quick.system(k, Settings.ACTION_DATE_SETTINGS));
    k.line(c, "play", "Ver o tutorial", null, this::tour);
    k.line(c, "tool", "Manutenção", "Memória, conexões e o que fazer se algo falhar.", () -> Care.maintenance(k));
    k.line(c, "tablet", "Configurações do Android", null, () -> Quick.system(k, Settings.ACTION_SETTINGS));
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
    return s < 60 ? s + " segundos" : s / 60 + (s < 120 ? " minuto" : " minutos");
  }

  private void rest() {
    List<String> names = new ArrayList<>();
    int on = -1;
    for (int i = 0; i < RESTS.length; i++) {
      names.add(rest(RESTS[i]));
      if (RESTS[i] == Light.rest(this)) on = i;
    }
    k.choose("Apagar a tela sozinha", names, on, n -> {
      if (!Light.rest(this, RESTS[n])) Quick.system(k, Settings.ACTION_DISPLAY_SETTINGS);
      settings();
    });
  }

  /** The room left inside the tablet and on the card. */
  private void rooms(LinearLayout c) {
    File[] places = getExternalFilesDirs(null);
    long[] in = room(getFilesDir()), card = places.length > 1 ? room(places[1]) : null;
    LinearLayout box = k.setting(c, "card", "Espaço", null, null);
    LinearLayout copy = (LinearLayout) box.getChildAt(2);
    room(copy, "Tablet", in);
    if (card != null) room(copy, "Cartão", card);
    else {
      k.gap(copy, 5);
      k.put(copy, k.text("Nenhum cartão de memória no tablet.", 13, Ink.MUTED));
    }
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
    k.put(copy, k.text(name + "   ·   " + gigas(n[0]) + " livres de " + gigas(n[1]), 13, Ink.MUTED));
    k.gap(copy, 6);
    Part p = new Part();
    k.add(copy, p, -1, 5);
    p.set(Math.max(.01f, 1 - n[0] / (float) n[1]));
  }

  static String gigas(long n) {
    return n >= 1L << 30 ? String.format(new Locale("pt", "BR"), "%.1f GB", n / (double) (1L << 30)) : (n >> 20) + " MB";
  }
}
