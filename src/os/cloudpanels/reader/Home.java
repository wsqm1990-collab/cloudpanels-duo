package os.cloudpanels.reader;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.text.*;
import android.util.LruCache;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import os.cloudpanels.duo.lite.R;

public final class Home extends Activity {
  static final int BG = 0xff081422,
      PANEL = 0xff112339,
      RAISED = 0xff1a324a,
      LINE = 0xff263d54,
      INK = 0xfff4f6f0,
      SOFT = 0xffaec2d4,
      LIME = 0xffc5f659,
      GRAY = 0xff7894ac,
      BLACK = 0xff102016;
  SharedPreferences p;
  final Handler handler = new Handler();
  final ExecutorService work = Executors.newSingleThreadExecutor(),
      covers = Executors.newSingleThreadExecutor();
  Typeface regular, bold;
  int lang = 0;
  volatile boolean ended;
  boolean loaded;
  volatile int cloudGen = 0, gen = 0;
  int tab = 0, filter = 0, displayN = 36, order = 0, scrollY;
  String query = "", where = "", list = "", status = "";
  LinearLayout root, body;
  ScrollView scroll;
  Dialog sheet;
  volatile Reader reader;
  MegaDesk desk;
  ArrayList<Book> shelf = new ArrayList<Book>(), online = new ArrayList<Book>();
  String link;
  Book sample;
  final LruCache<String, Bitmap> thumb =
      new LruCache<String, Bitmap>(3 * 1024 * 1024) {
        protected int sizeOf(String k, Bitmap b) {
          return b.getByteCount();
        }
      };

  static int bound(int v, int lo, int hi) {
    return Math.max(lo, Math.min(hi, v));
  }

  int dp(float n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  int width() {
    return (int)
        (getResources().getDisplayMetrics().widthPixels
            / getResources().getDisplayMetrics().density);
  }

  String t(String en, String pt, String es) {
    return lang == 1 ? pt : lang == 2 ? es : en;
  }

  String cancel() {
    return t("Cancel", "Cancelar", "Cancelar");
  }

  String version() {
    return "CLOUDPANELS DUO     /     0.3.0";
  }

  void toast(String s) {
    if (!ended) Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  void main(Runnable fn) {
    handler.post(
        () -> {
          if (!ended) fn.run();
        });
  }

  static String error(Throwable x) {
    return x instanceof OutOfMemoryError
        ? "size"
        : x instanceof javax.net.ssl.SSLException ? "tls" : "open";
  }

  void err(String e) {
    toast(
        e.equals("tls")
            ? t(
                "Secure connection failed. Try a local file.",
                "A conexão segura falhou. Tente um arquivo local.",
                "Falló la conexión segura. Prueba un archivo local.")
            : e.equals("size")
                ? t(
                    "Not enough memory. Try a smaller page.",
                    "Memória insuficiente. Use uma página menor.",
                    "Memoria insuficiente. Prueba una página menor.")
                : t(
                    "Unable to open this item. Check the file or connection.",
                    "Não foi possível abrir. Confira o arquivo ou a conexão.",
                    "No se pudo abrir. Revisa el archivo o la conexión."));
  }

  GradientDrawable shape(int color, int radius, int stroke) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(dp(radius));
    if (stroke != 0) g.setStroke(dp(1), stroke);
    return g;
  }

  void pad(View v, int x, int y) {
    v.setPadding(dp(x), dp(y), dp(x), dp(y));
  }

  LinearLayout stack() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    return l;
  }

  LinearLayout row() {
    LinearLayout l = new LinearLayout(this);
    l.setGravity(Gravity.CENTER_VERTICAL);
    l.setOrientation(LinearLayout.HORIZONTAL);
    return l;
  }

  void add(LinearLayout parent, View v, int w, int h, float weight) {
    parent.addView(v, new LinearLayout.LayoutParams(w > 0 ? dp(w) : w, h > 0 ? dp(h) : h, weight));
  }

  void put(LinearLayout l, View v) {
    add(l, v, -1, -2, 0);
  }

  void space(LinearLayout l, int n) {
    add(l, new View(this), n, n, 0);
  }

  TextView tx(String s, float size, int color, boolean strong) {
    TextView v = new TextView(this);
    v.setText(s);
    v.setTypeface(strong ? bold : regular);
    v.setTextSize(size);
    v.setTextColor(color);
    v.setIncludeFontPadding(false);
    v.setGravity(Gravity.CENTER_VERTICAL);
    v.setLineSpacing(dp(2), 1);
    return v;
  }

  TextView line(String s, int size, int color, boolean strong) {
    TextView v = tx(s, size, color, strong);
    v.setMaxLines(1);
    v.setEllipsize(TextUtils.TruncateAt.END);
    return v;
  }

  void action(View v, Runnable fn) {
    v.setClickable(true);
    v.setFocusable(true);
    v.setOnClickListener(x -> fn.run());
    v.setOnTouchListener(
        (x, e) -> {
          int a = e.getActionMasked();
          if (a == 0) x.setAlpha(.65f);
          if (a == 1 || a == 3) x.setAlpha(1);
          return false;
        });
  }

  TextView button(String s, boolean primary, Runnable fn) {
    TextView v = tx(s, 15, primary ? BLACK : INK, true);
    v.setGravity(Gravity.CENTER);
    pad(v, 14, 11);
    v.setMinHeight(dp(48));
    v.setBackground(shape(primary ? LIME : RAISED, 14, 0));
    action(v, fn);
    return v;
  }

  void btn(LinearLayout parent, String s, boolean primary, Runnable fn) {
    space(parent, 9);
    put(parent, button(s, primary, fn));
  }

  void heading(LinearLayout parent, String s) {
    space(parent, 18);
    put(parent, tx(s.toUpperCase(Locale.ROOT), 12, LIME, true));
    space(parent, 8);
  }

  void desc(LinearLayout parent, String text) {
    space(parent, 8);
    put(parent, tx(text, 15, SOFT, false));
    space(parent, 6);
  }

  View logo() {
    ImageView im = new ImageView(this);
    im.setImageResource(R.drawable.cloud);
    return im;
  }

  LinearLayout brand(boolean small) {
    LinearLayout r = row();
    add(r, logo(), small ? 36 : 46, small ? 36 : 46, 0);
    space(r, 10);
    add(r, tx("CloudPanels", small ? 19 : 22, INK, true), -2, -2, 0);
    space(r, 7);
    TextView v = tx("DUO", 12, LIME, true);
    pad(v, 6, 3);
    v.setBackground(shape(0xff203b38, 6, 0));
    add(r, v, -2, -2, 0);
    return r;
  }

  void dismiss() {
    if (sheet != null) {
      sheet.dismiss();
      sheet = null;
    }
  }

  void dialog(String title, LinearLayout content) {
    dismiss();
    Dialog d = new Dialog(this, android.R.style.Theme_Holo_NoActionBar);
    sheet = d;
    d.requestWindowFeature(Window.FEATURE_NO_TITLE);
    LinearLayout wrap = stack();
    wrap.setBackground(shape(PANEL, 22, LINE));
    pad(wrap, 20, 18);
    LinearLayout r = row();
    add(r, tx(title, 21, INK, true), 0, -2, 1);
    space(r, 10);
    TextView close = button("×", false, this::dismiss);
    close.setTextSize(22);
    close.setContentDescription(t("Close", "Fechar", "Cerrar"));
    pad(close, 7, 2);
    add(r, close, 46, 46, 0);
    put(wrap, r);
    space(wrap, 6);
    ScrollView sv = new ScrollView(this);
    sv.addView(content);
    add(wrap, sv, -1, -2, 1);
    d.setContentView(wrap);
    d.setCanceledOnTouchOutside(true);
    d.setOnDismissListener(
        x -> {
          if (sheet == d) sheet = null;
        });
    Window win = d.getWindow();
    win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
    win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    win.setDimAmount(.7f);
    win.setGravity(Gravity.CENTER);
    win.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    d.show();
    win.setLayout(dp(Math.min(width() - 24, 500)), WindowManager.LayoutParams.WRAP_CONTENT);
  }

  EditText field(String hint, String value) {
    EditText e = new EditText(this);
    e.setText(value);
    e.setSingleLine(true);
    e.setHint(hint);
    e.setHintTextColor(GRAY);
    e.setTypeface(regular);
    e.setTextColor(INK);
    e.setTextSize(16);
    pad(e, 13, 12);
    e.setBackground(shape(BG, 12, LINE));
    e.setMinHeight(dp(51));
    return e;
  }

  interface Input {
    void accept(String val);
  }

  void ask(String title, String hint, String value, boolean secret, Input done) {
    LinearLayout b = stack();
    space(b, 10);
    EditText e = field(hint, value);
    if (secret) {
      e.setInputType(
          InputType.TYPE_CLASS_TEXT
              | InputType.TYPE_TEXT_VARIATION_PASSWORD
              | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
      e.setSaveEnabled(false);
    }
    put(b, e);
    Runnable ok =
        () -> {
          String v = e.getText().toString().trim();
          e.setText("");
          dismiss();
          done.accept(v);
        };
    e.setOnEditorActionListener(
        (v, id, event) -> {
          ok.run();
          return true;
        });
    btn(b, t("Done", "Concluir", "Listo"), true, ok);
    dialog(title, b);
    e.requestFocus();
    sheet
        .getWindow()
        .setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
                | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
  }

  void confirm(String title, String what, String yes, Runnable fn) {
    LinearLayout r = stack();
    desc(r, what);
    btn(
        r,
        yes,
        true,
        () -> {
          dismiss();
          fn.run();
        });
    btn(r, cancel(), false, this::dismiss);
    dialog(title, r);
  }

  void immersive() {
    getWindow().getDecorView().setSystemUiVisibility(Build.VERSION.SDK_INT >= 19 ? 5894 : 4);
  }

  public void onWindowFocusChanged(boolean focus) {
    super.onWindowFocusChanged(focus);
    if (focus) immersive();
  }

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    p = getSharedPreferences("independent", MODE_PRIVATE);
    lang = bound(p.getInt("lang", 1), 0, 2);
    SecureNet.init(this);
    p.edit().putBoolean("start", true).apply();
    if (!p.contains("eco")) p.edit().putBoolean("eco", true).apply();
    File[] expired = getCacheDir().listFiles((dir, n) -> n.startsWith("duo-hq-"));
    if (expired != null) for (File old : expired) old.delete();
    regular = Typeface.createFromAsset(getAssets(), "regular.ttf");
    bold = Typeface.createFromAsset(getAssets(), "bold.ttf");
    immersive();
    LinearLayout wait = stack();
    wait.setGravity(Gravity.CENTER);
    wait.setBackgroundColor(BG);
    putCentered(wait, brand(false));
    setContentView(wait);
    File f = new File(getFilesDir(), "Lumen.cbz");
    sample = new Book(f, null, true);
    work.execute(
        () -> {
          try {
            android.content.res.AssetFileDescriptor fd = getAssets().openFd("Lumen.cbz");
            long size = fd.getLength();
            fd.close();
            if (!f.isFile() || f.length() != size)
              copy(getAssets().open("Lumen.cbz"), f, 2 * ArchiveIndex.MB);
          } catch (Exception e) {
            main(() -> err("open"));
          }
          main(
              () -> {
                loaded = true;
                String route = getIntent().getStringExtra("destino");
                if ("retomar".equals(route)) {
                  resumeLast();
                } else if ("mega".equals(route)) {
                  desk = new MegaDesk(this);
                  desk.enter();
                } else {
                  refresh();
                  if ("link".equals(route)) mega();
                }
              });
        });
  }

  void resumeLast() {
    String id = p.getString("ultimaId", "");
    String source = p.getString("ultimaFonte", "");
    if (id.isEmpty() || p.getBoolean(id + ".done", false)) {
      if (!id.isEmpty()) clearLast(id);
      if ("local".equals(source)) refresh();
      else mega();
    } else if ("mega".equals(source)) {
      desk = new MegaDesk(this);
      String key = desk.prefs.getString("ultimaPasta", "");
      if (key.isEmpty() || !desk.prefs.contains("box-" + key)) {
        clearLast(id);
        desk.landing("O acesso à última HQ não está salvo. Abra a pasta novamente.");
      } else desk.load("", key, id);
    } else refresh(id);
  }

  void clearLast(String id) {
    if (id.isEmpty() || !id.equals(p.getString("ultimaId", ""))) return;
    p.edit().remove("ultimaId").remove("ultimaTitulo").remove("ultimaPagina")
        .remove("ultimaTotal").remove("ultimaFonte").apply();
    getSharedPreferences("shelves", MODE_PRIVATE).edit().remove("ultimaPasta").apply();
  }

  void recordLast(SharedPreferences.Editor e, Book b, int page, int total) {
    if (has(b, "done")) {
      clearLast(b.id);
      return;
    }
    SharedPreferences access = getSharedPreferences("shelves", MODE_PRIVATE);
    if (b.remote != null) {
      if (desk == null || desk.current.isEmpty() || !access.contains("box-" + desk.current)) {
        // A session-only link must not become a permanent shortcut.
        clearLast(p.getString("ultimaId", ""));
        return;
      }
      if (!desk.current.equals(access.getString("ultimaPasta", "")))
        access.edit().putString("ultimaPasta", desk.current).apply();
    } else if (access.contains("ultimaPasta")) access.edit().remove("ultimaPasta").apply();
    String title = b.title;
    if (title.contains("/") || title.contains("\\") || title.contains("mega.nz#")) title = "HQ";
    e.putString("ultimaId", b.id).putString("ultimaTitulo", title.substring(0, Math.min(128, title.length())))
        .putInt("ultimaPagina", page + 1).putInt("ultimaTotal", total)
        .putString("ultimaFonte", b.remote == null ? "local" : "mega");
  }

  void putCentered(LinearLayout v, View a) {
    LinearLayout line = row();
    line.setGravity(Gravity.CENTER);
    add(line, a, -2, -2, 0);
    put(v, line);
  }

  static void copy(InputStream in, File file, long limit) throws Exception {
    File tmp = new File(file.getPath() + ".part");
    try {
      FileOutputStream out = new FileOutputStream(tmp);
      try {
        int n;
        byte[] buf = new byte[32768];
        while ((n = in.read(buf)) != -1) {
          limit -= n;
          ArchiveIndex.check(limit >= 0);
          out.write(buf, 0, n);
        }
      } finally {
        out.close();
      }
      ArchiveIndex.check(tmp.renameTo(file));
    } finally {
      if (tmp.exists()) tmp.delete();
      in.close();
    }
  }

  void chooseLanguage(Runnable then) {
    LinearLayout l = stack();
    String[] names = {"English", "Português (Brasil)", "Español"};
    for (int i = 0; i < 3; i++) {
      int j = i;
      btn(
          l,
          names[i],
          i == lang,
          () -> {
            lang = j;
            p.edit().putInt("lang", j).apply();
            dismiss();
            then.run();
          });
    }
    dialog("Language  /  Idioma", l);
  }

  void welcome() {
    gen++;
    ScrollView sv = new ScrollView(this);
    sv.setFillViewport(true);
    sv.setBackgroundColor(BG);
    LinearLayout v = stack();
    v.setGravity(Gravity.CENTER_VERTICAL);
    int m = width() > 500 ? 42 : 22;
    pad(v, m, 24);
    LinearLayout logo = row();
    add(logo, brand(width() < 460), 0, -2, 1);
    add(
        logo,
        button(
            (width() < 420
                    ? new String[] {"EN", "PT", "ES"}
                    : new String[] {"EN  /  Idioma", "PT  /  Idioma", "ES  /  Idioma"})
                [lang],
            false,
            () -> chooseLanguage(this::welcome)),
        -2,
        -2,
        0);
    put(v, logo);
    space(v, 29);
    put(
        v,
        tx(
            t(
                "Your comics,\nready to read.",
                "Seus quadrinhos,\nsempre à mão.",
                "Tus cómics,\nsiempre a mano."),
            width() > 480 ? 40 : 31,
            INK,
            true));
    space(v, 12);
    put(
        v,
        tx(
            t(
                "Start with a three-page story. No account needed.",
                "Experimente uma história de três páginas. Não precisa de conta.",
                "Prueba una historia de tres páginas. Sin cuenta."),
            16,
            SOFT,
            false));
    space(v, 24);
    LinearLayout card = row();
    card.setBackground(shape(PANEL, 20, LINE));
    pad(card, 16, 16);
    int w = width() >= 510 ? 160 : Math.max(75, width() / 4);
    ImageView cover = cover(sample);
    add(card, cover, w, w * 3 / 2, 0);
    space(card, 18);
    LinearLayout info = stack();
    put(info, tx(t("SAMPLE", "AMOSTRA", "EJEMPLO"), 12, LIME, true));
    space(info, 8);
    put(info, tx("Lumen", width() > 450 ? 30 : 23, INK, true));
    put(info, tx("Signal 07", 16, SOFT, false));
    space(info, 15);
    put(
        info,
        tx(
            t(
                "Swipe to turn pages. Tap the center for tools.",
                "Deslize para virar. Toque no centro para ver os controles.",
                "Desliza para pasar. Toca el centro para ver controles."),
            14,
            SOFT,
            false));
    add(card, info, 0, -2, 1);
    put(v, card);
    Runnable demo =
        () -> {
          p.edit().putBoolean("start", true).apply();
          shelf.clear();
          shelf.add(sample);
          start(sample);
        };
    action(card, demo);
    space(v, 12);
    btn(v, t("Try the reader", "Testar o leitor", "Probar el lector"), true, demo);
    btn(
        v,
        t("Open library", "Abrir biblioteca", "Abrir biblioteca"),
        false,
        () -> {
          p.edit().putBoolean("start", true).apply();
          refresh();
        });
    space(v, 18);
    putCentered(
        v,
        tx(
            t(
                "Home screen is optional in Settings.",
                "Tela inicial opcional em Ajustes.",
                "Inicio opcional en Ajustes."),
            13,
            SOFT,
            false));
    sv.addView(v);
    setContentView(sv);
  }

  ImageView cover(Book book) {
    ImageView im = new ImageView(this);
    im.setBackground(shape(RAISED, 5, 0));
    im.setScaleType(ImageView.ScaleType.FIT_CENTER);
    im.setContentDescription(book.title);
    int key = gen;
    String id = book.id;
    Bitmap hit = thumb.get(id);
    if (hit != null) {
      im.setImageBitmap(hit);
      return im;
    }
    if (book.remote != null) {
      im.setImageResource(R.drawable.cloud);
      return im;
    }
    covers.execute(
        () -> {
          if (key != gen || ended) return;
          try {
            Bitmap b = book.image(this, 0, 310);
            Reader activeReader = reader;
            if (activeReader == null || activeReader.book != book) book.release();
            thumb.put(id, b);
            main(
                () -> {
                  if (key == gen) im.setImageBitmap(b);
                });
          } catch (Throwable e) {
            main(
                () -> {
                  if (key == gen) im.setImageResource(R.drawable.cloud);
                });
          }
        });
    return im;
  }

  void go(int target) {
    tab = target;
    filter = 0;
    where = "";
    list = "";
    query = "";
    displayN = 36;
    scrollY = 0;
    render();
  }

  void render() {
    if (!loaded || ended || reader != null || desk != null) return;
    gen++;
    root = stack();
    root.setBackgroundColor(BG);
    boolean compact = width() < 460;
    LinearLayout top = row();
    pad(top, compact ? 14 : 23, 12);
    add(top, brand(compact), 0, -2, 1);
    TextView plus =
        button(compact ? "+" : t("+  Add", "+  Adicionar", "+  Añadir"), true, this::addFiles);
    plus.setContentDescription(t("Add comics", "Adicionar HQs", "Añadir cómics"));
    add(top, plus, compact ? 49 : -2, 48, 0);
    put(root, top);
    scroll = new ScrollView(this);
    body = stack();
    pad(body, compact ? 15 : 24, 8);
    scroll.addView(body);
    add(root, scroll, -1, 0, 1);
    if (tab == 3) settings();
    else if (tab == 2 && list.isEmpty()) collections();
    else library();
    space(body, 24);
    LinearLayout nav = row();
    nav.setBackgroundColor(0xff0e2033);
    pad(nav, 4, 6);
    String[] labels = {
      t("Library", "Biblioteca", "Biblioteca"),
      t("Continue", "Continuar", "Continuar"),
      t("Collections", "Coleções", "Colecciones"),
      t("Settings", "Ajustes", "Ajustes")
    };
    for (int i = 0; i < 4; i++) {
      int target = i;
      LinearLayout item = stack();
      item.setGravity(Gravity.CENTER);
      int col = tab == i ? LIME : SOFT;
      add(item, new Icon(i, col), 25, 25, 0);
      space(item, 3);
      add(item, tx(labels[i], compact ? 11 : 13, col, true), -2, -2, 0);
      action(item, () -> go(target));
      add(nav, item, 0, 56, 1);
    }
    put(root, nav);
    setContentView(root);
    if (scrollY > 0) {
      int y = scrollY;
      ScrollView s = scroll;
      scroll.post(() -> s.scrollTo(0, y));
      scrollY = 0;
    }
  }

  final class Icon extends View {
    int which;
    Paint pen = new Paint(1);

    Icon(int n, int color) {
      super(Home.this);
      which = n;
      pen.setColor(color);
      pen.setStyle(Paint.Style.STROKE);
      pen.setStrokeWidth(1.9f);
      pen.setStrokeCap(Paint.Cap.ROUND);
      pen.setStrokeJoin(Paint.Join.ROUND);
    }

    protected void onDraw(Canvas c) {
      c.scale(getWidth() / 26f, getHeight() / 26f);
      if (which == 0) {
        c.drawRect(3, 4, 8, 22, pen);
        c.drawRect(8, 4, 13, 22, pen);
        c.drawLine(16, 5, 22, 21, pen);
        c.drawLine(4, 17, 12, 17, pen);
      }
      if (which == 1) {
        c.drawCircle(13, 13, 10, pen);
        c.drawLine(13, 7, 13, 13, pen);
        c.drawLine(13, 13, 17, 15, pen);
      }
      if (which == 2) {
        for (int y = 3; y < 18; y += 11)
          for (int x = 3; x < 18; x += 11)
            c.drawRoundRect(new RectF(x, y, x + 8, y + 8), 1, 1, pen);
      }
      if (which == 3) {
        for (int i = 0; i < 3; i++) {
          int y = 6 + i * 7, x = i == 1 ? 17 : 9;
          c.drawLine(3, y, x - 3, y, pen);
          c.drawLine(x + 3, y, 23, y, pen);
          c.drawCircle(x, y, 2.5f, pen);
        }
      }
    }
  }

  long at(Book b) {
    return p.getLong(b.key("time"), 0L);
  }

  boolean has(Book b, String key) {
    return p.getBoolean(b.key(key), false);
  }

  boolean active(Book b) {
    return !has(b, "done") && at(b) > 0;
  }

  String pageText(Book b) {
    int total = p.getInt(b.key("total"), b.sample ? 3 : 0);
    if (has(b, "done")) return t("Read", "Lida", "Leída");
    if (active(b))
      return t("Page ", "Pág. ", "Pág. ") + (p.getInt(b.key("page"), 0) + 1) + " / " + total;
    return b.ext.toUpperCase(Locale.US)
        + (b.sample
            ? t("   ·   Sample", "   ·   Amostra", "   ·   Ejemplo")
            : b.remote != null ? "   ·   MEGA" : "");
  }

  String all() {
    return t("All stories", "Todas", "Todas");
  }

  String fav() {
    return t("Favorites", "Favoritas", "Favoritas");
  }

  String later() {
    return t("Read later", "Ler depois", "Leer después");
  }

  String coll() {
    return t("Collections", "Coleções", "Colecciones");
  }

  String folders() {
    return t("Folders", "Pastas", "Carpetas");
  }

  Set<String> groups() {
    return new TreeSet<String>(p.getStringSet("groups", new HashSet<String>()));
  }

  ArrayList<String> members(String s) {
    ArrayList<String> a = new ArrayList<String>();
    String val = p.getString("list." + s, "");
    if (!val.isEmpty()) Collections.addAll(a, val.split(","));
    return a;
  }

  void setMembers(String s, ArrayList<String> a) {
    p.edit().putString("list." + s, TextUtils.join(",", a)).apply();
  }

  ArrayList<Book> items() {
    ArrayList<Book> a = new ArrayList<Book>();
    ArrayList<String> ids = members(list);
    String q = ArchiveIndex.norm(query);
    for (Book b : shelf) {
      if (!list.isEmpty() && !ids.contains(b.id)) continue;
      if (tab == 1 && !active(b)) continue;
      if (!where.isEmpty() && !b.folder.equals(where)) continue;
      if (filter == 1 && !has(b, "fav")
          || filter == 2 && !has(b, "later")
          || filter == 3 && !has(b, "done")
          || filter == 4 && has(b, "done")) continue;
      if (!q.isEmpty() && !ArchiveIndex.norm(b.title + " " + b.group() + " " + b.ext).contains(q))
        continue;
      a.add(b);
    }
    if (!list.isEmpty()) Collections.sort(a, (u, v) -> ids.indexOf(u.id) - ids.indexOf(v.id));
    else if (tab == 1 || order == 1)
      Collections.sort(a, (u, v) -> at(v) == at(u) ? 0 : at(v) > at(u) ? 1 : -1);
    else Collections.sort(a, (u, v) -> ArchiveIndex.order(u.title, v.title));
    return a;
  }

  void library() {
    String title =
        tab == 0
            ? t("Library", "Biblioteca", "Biblioteca")
            : tab == 1 ? t("Continue reading", "Continuar lendo", "Seguir leyendo") : list;
    if (!where.isEmpty()) title = new File(where).getName();
    if (!where.isEmpty() || !list.isEmpty()) {
      TextView back = tx("‹  " + (tab == 2 ? coll() : folders()), 15, LIME, true);
      back.setMinHeight(dp(44));
      action(back, () -> go(tab));
      put(body, back);
    }
    LinearLayout h = row();
    add(h, line(title, width() < 400 ? 23 : 30, INK, true), 0, 48, 1);
    if (tab == 0) {
      TextView find =
          button(
              query.isEmpty() ? t("Search", "Buscar", "Buscar") : "×  " + query,
              false,
              () -> {
                if (!query.isEmpty()) {
                  query = "";
                  render();
                  return;
                }
                ask(
                    t("Search", "Buscar", "Buscar"),
                    t(
                        "Title, folder, format",
                        "Título, pasta, formato",
                        "Título, carpeta, formato"),
                    query,
                    false,
                    v -> {
                      query = v;
                      displayN = 36;
                      render();
                    });
              });
      find.setMaxWidth(dp(145));
      find.setMaxLines(1);
      find.setEllipsize(TextUtils.TruncateAt.END);
      add(h, find, -2, 48, 0);
    }
    put(body, h);
    if (!status.isEmpty()) desc(body, status);
    ArrayList<Book> a = items();
    if (tab == 0 && where.isEmpty() && filter == 0 && query.isEmpty() && !a.isEmpty()) {
      Book last = null;
      for (Book b : a) if (active(b) && (last == null || at(b) > at(last))) last = b;
      if (last == null && a.size() == 1 && a.get(0).sample) last = sample;
      if (last != null) {
        Book chosen = last;
        space(body, 16);
        LinearLayout hero = row();
        hero.setBackground(shape(PANEL, 18, LINE));
        pad(hero, 15, 15);
        int w = width() < 460 ? 86 : 115;
        add(hero, cover(last), w, w * 3 / 2, 0);
        space(hero, 18);
        LinearLayout copy = stack();
        put(
            copy,
            tx(
                active(last)
                    ? t("CONTINUE READING", "CONTINUAR LENDO", "SEGUIR LEYENDO")
                    : t("TRY THE READER", "TESTE O LEITOR", "PRUEBA EL LECTOR"),
                12,
                LIME,
                true));
        space(copy, 6);
        TextView name = tx(last.title, width() < 460 ? 19 : 23, INK, true);
        name.setMaxLines(2);
        name.setEllipsize(TextUtils.TruncateAt.END);
        put(copy, name);
        space(copy, 4);
        put(copy, tx(pageText(last), 14, SOFT, false));
        space(copy, 12);
        add(
            copy,
            button(
                active(last)
                    ? t("Resume   ›", "Continuar   ›", "Continuar   ›")
                    : t("Read   ›", "Ler   ›", "Leer   ›"),
                true,
                () -> start(chosen)),
            -2,
            46,
            0);
        add(hero, copy, 0, -2, 1);
        action(hero, () -> start(chosen));
        hero.setOnLongClickListener(
            x -> {
              details(chosen);
              return true;
            });
        put(body, hero);
        if (a.size() == 1 && last.sample) {
          heading(body, t("Build your library", "Monte sua biblioteca", "Crea tu biblioteca"));
          desc(
              body,
              t(
                  "Pick a folder on your tablet or microSD. Original files stay where they are.",
                  "Escolha uma pasta do tablet ou do microSD. Os arquivos originais ficam onde"
                      + " estão.",
                  "Elige una carpeta en tu tableta o microSD. Los originales se quedan en su"
                      + " sitio."));
          btn(body, t("Choose folder", "Escolher pasta", "Elegir carpeta"), false, this::browse);
          btn(
              body,
              t("Open MEGA link", "Abrir link do MEGA", "Abrir enlace MEGA"),
              false,
              this::mega);
          return;
        }
      }
    }
    if (tab == 0) {
      space(body, 16);
      HorizontalScrollView sv = new HorizontalScrollView(this);
      sv.setHorizontalScrollBarEnabled(false);
      LinearLayout chips = row();
      String[] titles = {
        all(),
        fav(),
        later(),
        t("Read", "Lidas", "Leídas"),
        t("Unread", "Não lidas", "No leídas"),
        folders()
      };
      for (int i = 0; i < titles.length; i++) {
        int val = i;
        TextView v =
            button(
                titles[i],
                i == filter,
                () -> {
                  if (val == 5) folderMenu();
                  else {
                    filter = val;
                    displayN = 36;
                    render();
                  }
                });
        v.setTextSize(14);
        pad(v, 14, 7);
        v.setMinHeight(dp(42));
        add(chips, v, -2, 42, 0);
        space(chips, 8);
      }
      sv.addView(chips);
      put(body, sv);
    }
    space(body, 10);
    LinearLayout small = row();
    add(small, tx(a.size() + t(" stories", " HQs", " cómics"), 14, SOFT, false), 0, -2, 1);
    if (tab == 0) {
      TextView sort =
          tx(
              order == 0
                  ? t("Title  ↓", "Título  ↓", "Título  ↓")
                  : t("Recent  ↓", "Recentes  ↓", "Recientes  ↓"),
              14,
              LIME,
              true);
      action(
          sort,
          () -> {
            order = 1 - order;
            render();
          });
      add(small, sort, -2, 44, 0);
    }
    if (tab == 2)
      add(small, button(t("Edit", "Editar", "Editar"), false, () -> editList(list)), -2, 44, 0);
    put(body, small);
    space(body, 5);
    if (a.isEmpty())
      desc(
          body,
          t(
              "No matching stories yet. Use Add or hold a cover for options.",
              "Nenhuma HQ aqui. Use Adicionar ou segure uma capa para ver as opções.",
              "No hay cómics. Usa Añadir o mantén pulsada una portada."));
    int columns = bound((width() - 25) / 165, 2, 6),
        w = (width() - (width() < 460 ? 30 : 48) - (columns - 1) * 13) / columns;
    LinearLayout line = null;
    for (int i = 0; i < a.size() && i < displayN; i++) {
      if (i % columns == 0) {
        line = row();
        line.setGravity(Gravity.TOP);
        put(body, line);
        space(body, 20);
      } else space(line, 13);
      Book b = a.get(i);
      LinearLayout v = stack();
      ImageView art = cover(b);
      add(v, art, -1, w * 3 / 2, 0);
      space(v, 5);
      int total = p.getInt(b.key("total"), 1), pos = p.getInt(b.key("page"), 0);
      LinearLayout bar = row();
      bar.setBackground(shape(LINE, 2, 0));
      View fill = new View(this);
      fill.setBackgroundColor(LIME);
      int prog =
          has(b, "done") ? w : active(b) ? Math.max(2, w * (pos + 1) / Math.max(1, total)) : 0;
      if (prog > 0) add(bar, fill, Math.min(w, prog), 3, 0);
      add(v, bar, -1, 3, 0);
      space(v, 6);
      put(v, line((has(b, "fav") ? "★ " : "") + b.title, 15, INK, true));
      LinearLayout foot = row();
      add(foot, line(pageText(b), 12, SOFT, false), 0, -2, 1);
      TextView more = tx("•••", 14, LIME, true);
      more.setGravity(Gravity.CENTER);
      action(more, () -> details(b));
      more.setContentDescription(t("Details", "Detalhes", "Detalles"));
      add(foot, more, 42, 38, 0);
      put(v, foot);
      action(v, () -> start(b));
      v.setOnLongClickListener(
          x -> {
            details(b);
            return true;
          });
      add(line, v, w, -2, 0);
    }
    if (a.size() > displayN)
      btn(
          body,
          t("Show more", "Mostrar mais", "Mostrar más"),
          false,
          () -> {
            displayN += 36;
            rerender();
          });
    if (a.size() > 0)
      desc(
          body,
          t(
              "Hold a cover for details.",
              "Segure a capa para ver detalhes.",
              "Mantén pulsada la portada para ver detalles."));
  }

  void rerender() {
    if (scroll != null) scrollY = scroll.getScrollY();
    render();
  }

  void details(Book b) {
    LinearLayout d = stack();
    desc(d, b.group() + "   ·   " + pageText(b));
    btn(
        d,
        at(b) > 0 ? t("Resume", "Continuar", "Continuar") : t("Read", "Ler", "Leer"),
        true,
        () -> {
          dismiss();
          start(b);
        });
    for (String key : new String[] {"fav", "later", "done"}) {
      boolean yes = has(b, key);
      String s =
          key.equals("fav")
              ? fav()
              : key.equals("later")
                  ? later()
                  : t("Mark as read", "Marcar como lida", "Marcar como leído");
      if (yes && key.equals("done"))
        s = t("Mark as unread", "Marcar como não lida", "Marcar como no leído");
      btn(
          d,
          (yes && !key.equals("done") ? "✓   " : "") + s,
          false,
          () -> {
            SharedPreferences.Editor e = p.edit().putBoolean(b.key(key), !yes);
            if (!yes && key.equals("done")) clearLast(b.id);
            if (yes && key.equals("done"))
              e.putInt(b.key("page"), 0).putInt(b.key("panel"), -1).putLong(b.key("time"), 0);
            e.apply();
            dismiss();
            rerender();
          });
    }
    btn(
        d,
        t("Add to collection", "Adicionar à coleção", "Añadir a colección"),
        false,
        () -> groupPicker(b));
    if (b.local != null && !b.sample && b.local.getParentFile().equals(own()))
      btn(
          d,
          t("Remove private copy", "Remover cópia privada", "Eliminar copia privada"),
          false,
          () ->
              confirm(
                  b.title,
                  t(
                      "Remove the imported copy from this app? Your original file stays in place.",
                      "Remover só a cópia importada neste app? O arquivo de origem permanece no"
                          + " lugar.",
                      "¿Quitar la copia de esta app? El original se conserva."),
                  t("Remove", "Remover", "Quitar"),
                  () -> {
                    if (b.local.delete()) {
                      clearLast(b.id);
                      thumb.remove(b.id);
                      refresh();
                    } else err("open");
                  }));
    if (b.remote != null)
      btn(
          d,
          t("Save offline", "Salvar offline", "Guardar sin conexión"),
          false,
          () -> saveRemote(b));
    dialog(b.title, d);
  }

  void folderMenu() {
    LinearLayout d = stack();
    TreeMap<String, Integer> dirs = new TreeMap<>();
    for (Book b : shelf)
      dirs.put(b.folder, 1 + (dirs.containsKey(b.folder) ? dirs.get(b.folder) : 0));
    btn(
        d,
        all(),
        true,
        () -> {
          dismiss();
          go(0);
        });
    TreeSet<String> roots = new TreeSet<>(p.getStringSet("roots", new HashSet<String>()));
    for (String path : dirs.keySet()) {
      String title = path;
      for (String s : roots)
        if (path.startsWith(s)) title = new File(s).getName() + path.substring(s.length());
      btn(
          d,
          title + "   ·   " + dirs.get(path),
          false,
          () -> {
            dismiss();
            where = path;
            query = "";
            filter = 0;
            displayN = 36;
            render();
          });
    }
    dialog(folders(), d);
  }

  void groupPicker(Book b) {
    LinearLayout d = stack();
    btn(d, t("New collection", "Nova coleção", "Nueva colección"), true, () -> newList(b));
    for (String s : groups()) {
      ArrayList<String> ids = members(s);
      boolean has = ids.contains(b.id);
      btn(
          d,
          (has ? "✓   " : "") + s,
          false,
          () -> {
            if (has) ids.remove(b.id);
            else ids.add(b.id);
            setMembers(s, ids);
            dismiss();
            rerender();
          });
    }
    dialog(coll(), d);
  }

  void newList(Book initial) {
    ask(
        coll(),
        t("Collection name", "Nome da coleção", "Nombre de colección"),
        "",
        false,
        s -> {
          if (s.isEmpty() || s.length() > 65) return;
          Set<String> gs = groups();
          gs.add(s);
          p.edit().putStringSet("groups", gs).apply();
          if (initial != null) {
            ArrayList<String> ids = members(s);
            if (!ids.contains(initial.id)) ids.add(initial.id);
            setMembers(s, ids);
          }
          go(2);
        });
  }

  void editList(String name) {
    LinearLayout d = stack();
    desc(
        d,
        t(
            "Move a story up or remove it from this list.",
            "Mova uma HQ para cima ou retire da lista.",
            "Sube un cómic o sácalo de la lista."));
    ArrayList<String> ids = members(name);
    for (int i = 0; i < ids.size(); i++) {
      String id = ids.get(i);
      int j = i;
      String s = t("Unavailable", "Indisponível", "No disponible");
      for (Book bk : shelf) if (bk.id.equals(id)) s = bk.title;
      LinearLayout r = row();
      add(r, line((i + 1) + "   " + s, 14, INK, true), 0, -2, 1);
      if (i > 0)
        add(
            r,
            button(
                "↑",
                false,
                () -> {
                  Collections.swap(ids, j, j - 1);
                  setMembers(name, ids);
                  render();
                  editList(name);
                }),
            45,
            45,
            0);
      space(r, 6);
      add(
          r,
          button(
              "−",
              false,
              () -> {
                ids.remove(id);
                setMembers(name, ids);
                render();
                editList(name);
              }),
          45,
          45,
          0);
      space(d, 7);
      put(d, r);
    }
    btn(
        d,
        t("Delete collection", "Excluir coleção", "Eliminar colección"),
        false,
        () ->
            confirm(
                name,
                t("Files are kept.", "Os arquivos serão mantidos.", "Tus archivos se conservarán."),
                t("Delete", "Excluir", "Eliminar"),
                () -> {
                  Set<String> gs = groups();
                  gs.remove(name);
                  p.edit().putStringSet("groups", gs).remove("list." + name).apply();
                  go(2);
                }));
    dialog(name, d);
  }

  void collections() {
    put(body, tx(coll(), 29, INK, true));
    desc(
        body,
        t(
            "Hold a cover to add a story. Edit to change the reading order.",
            "Segure a capa para incluir uma HQ. Use Editar para mudar a ordem de leitura.",
            "Mantén la portada pulsada para añadir un cómic. Edita para cambiar el orden."));
    btn(body, t("New collection", "Nova coleção", "Nueva colección"), true, () -> newList(null));
    for (String s : groups())
      btn(
          body,
          s + "   ·   " + members(s).size(),
          false,
          () -> {
            list = s;
            render();
          });
    heading(body, t("Shelves", "Estantes", "Estanterías"));
    btn(
        body,
        fav(),
        false,
        () -> {
          tab = 0;
          filter = 1;
          render();
        });
    btn(
        body,
        later(),
        false,
        () -> {
          tab = 0;
          filter = 2;
          render();
        });
  }

  File own() {
    File d = new File(getFilesDir(), "Imports");
    d.mkdirs();
    return d;
  }

  void collect(File dir, Set<String> visited, Map<String, Book> out, int depth) throws Exception {
    if (depth > 14 || visited.size() > 3000 || out.size() >= 6000 || ended) return;
    if (!visited.add(dir.getCanonicalPath())) return;
    File[] children = dir.listFiles();
    if (children == null) return;
    for (File f : children) {
      if (f.getName().startsWith(".") || f.getName().equals("Android") || !f.canRead()) continue;
      if (out.size() >= 6000) return;
      if (f.isDirectory()) {
        if (f.getCanonicalFile().equals(new File(dir.getCanonicalFile(), f.getName())))
          collect(f, visited, out, depth + 1);
      } else if (f.isFile() && ArchiveIndex.supported(f.getName())) {
        Book b = new Book(f, null, false);
        out.put(b.id, b);
      }
    }
  }

  int refreshID;

  void refresh() {
    refresh("");
  }

  void refresh(String resumeId) {
    int serial = ++refreshID;
    TreeSet<String> paths = new TreeSet<>(p.getStringSet("roots", new HashSet<String>()));
    paths.add(own().getPath());
    if (shelf.isEmpty()) shelf.add(sample);
    if (resumeId.isEmpty()) render();
    work.execute(
        () -> {
          Set<String> checked = new HashSet<>();
          Map<String, Book> result = new LinkedHashMap<>();
          boolean bad = false;
          for (String path : paths)
            try {
              File f = new File(path);
              if (!f.canRead()) bad = true;
              else collect(f, checked, result, 0);
            } catch (Exception e) {
              bad = true;
            }
          boolean missed = bad;
          main(
              () -> {
                if (serial != refreshID) return;
                status =
                    missed
                        ? t(
                            "A folder is unavailable. Check the card.",
                            "Uma pasta está indisponível. Confira o cartão.",
                            "Falta una carpeta. Revisa la tarjeta.")
                        : result.size() >= 6000
                            ? t(
                                "Showing 6,000 stories.",
                                "Exibindo 6 mil histórias.",
                                "Se muestran 6000 cómics.")
                            : "";
                shelf.clear();
                shelf.addAll(result.values());
                shelf.addAll(online);
                if (!p.getBoolean("hide", false)) shelf.add(sample);
                if (!resumeId.isEmpty() && !isFinishing() && desk == null && reader == null && tab == 0) {
                  for (Book b : shelf)
                    if (b.id.equals(resumeId) && b.remote == null && !has(b, "done")) {
                      start(b, true);
                      return;
                    }
                  toast("A última HQ não está disponível. Confira a pasta ou o cartão.");
                }
                if (shelf.isEmpty() && status.isEmpty())
                  status =
                      t(
                          "Use Add to open a comic.",
                          "Use Adicionar para abrir uma HQ.",
                          "Pulsa Añadir para abrir un cómic.");
                rerender();
              });
        });
  }

  void addFiles() {
    LinearLayout d = stack();
    desc(
        d,
        t(
            "Read originals in place or import a private copy.",
            "Leia na pasta de origem ou importe uma cópia privada.",
            "Lee desde la carpeta o importa una copia privada."));
    if (Build.VERSION.SDK_INT < 30)
      btn(
          d,
          t("Choose folder or microSD", "Escolher pasta ou microSD", "Elegir carpeta o microSD"),
          true,
          this::browse);
    btn(
        d,
        t("Import file", "Importar arquivo", "Importar archivo"),
        Build.VERSION.SDK_INT >= 30,
        () -> {
          dismiss();
          fileIntent(false);
        });

    btn(d, t("Open MEGA link", "Abrir link do MEGA", "Abrir enlace MEGA"), false, this::mega);
    btn(
        d,
        t("Refresh library", "Atualizar biblioteca", "Actualizar biblioteca"),
        false,
        () -> {
          dismiss();
          refresh();
        });
    desc(
        d,
        t("Local files", "Arquivos locais", "Archivos locales")
            + "  ·  CBZ, ZIP, CBR (RAR 4), CBT, TAR, JPG, PNG, WebP"
            + (Build.VERSION.SDK_INT >= 19 ? ", PDF" : ""));
    dialog(t("Add comics", "Adicionar HQs", "Añadir cómics"), d);
  }

  void fileIntent(boolean restore) {
    try {
      Intent i =
          new Intent(
              Build.VERSION.SDK_INT >= 19
                  ? "android.intent.action.OPEN_DOCUMENT"
                  : Intent.ACTION_GET_CONTENT);
      i.addCategory(Intent.CATEGORY_OPENABLE);
      i.setType("*/*");
      startActivityForResult(i, restore ? 53 : 51);
    } catch (Exception ex) {
      toast(
          t(
              "No file picker. Try Choose folder.",
              "Sem seletor. Use Escolher pasta.",
              "Usa Elegir carpeta."));
    }
  }

  void browse() {
    dismiss();
    if (Build.VERSION.SDK_INT >= 30) {
      fileIntent(false);
      return;
    }
    if (Build.VERSION.SDK_INT >= 23 && Permissions.ask(this)) return;
    LinkedHashSet<String> roots = new LinkedHashSet<>();
    roots.add(Environment.getExternalStorageDirectory().getAbsolutePath());
    for (String path :
        new String[] {
          "/storage/extSdCard",
          "/mnt/extSdCard",
          "/storage/sdcard1",
          "/mnt/sdcard/external_sd",
          "/storage/usbcard1",
          "/mnt/usbhost1"
        }) {
      File d = new File(path);
      if (d.isDirectory() && d.canRead()) roots.add(path);
    }
    File[] mount = new File("/storage").listFiles();
    if (mount != null)
      for (File f : mount)
        if (f.isDirectory() && f.canRead() && f.getName().matches("[a-fA-F0-9]{4}-[a-fA-F0-9]{4}"))
          roots.add(f.getPath());
    LinearLayout d = stack();
    int n = 0;
    for (String path : roots) {
      String label =
          n++ == 0
              ? t("Internal storage", "Memória interna", "Almacenamiento interno")
              : "microSD / USB";
      btn(d, label + "\n" + path, false, () -> pick(new File(path), new File(path)));
    }
    dialog(folders(), d);
  }

  private static class Permissions {
    static boolean ask(Activity a) {
      if (a.checkSelfPermission("android.permission.READ_EXTERNAL_STORAGE")
          == PackageManager.PERMISSION_GRANTED) return false;
      a.requestPermissions(new String[] {"android.permission.READ_EXTERNAL_STORAGE"}, 77);
      return true;
    }
  }

  @Override
  public void onRequestPermissionsResult(int req, String[] perms, int[] grants) {
    if (req == 77 && grants.length > 0 && grants[0] == 0) browse();
    else if (req == 77) fileIntent(false);
  }

  void pick(File folder, File base) {
    LinearLayout d = stack();
    desc(d, folder.getPath());
    btn(
        d,
        t("Add this folder", "Adicionar esta pasta", "Añadir esta carpeta"),
        true,
        () -> {
          Set<String> roots = new TreeSet<>(p.getStringSet("roots", new HashSet<String>()));
          roots.add(folder.getPath());
          p.edit().putStringSet("roots", roots).apply();
          dismiss();
          go(0);
          refresh();
          toast(t("Scanning…", "Buscando HQs…", "Buscando…"));
        });
    btn(
        d,
        t("‹  Back", "‹  Voltar", "‹  Atrás"),
        false,
        () -> {
          if (folder.equals(base)) browse();
          else pick(folder.getParentFile(), base);
        });
    File[] fs = folder.listFiles();
    int count = 0;
    if (fs != null) {
      Arrays.sort(fs, (a, b) -> ArchiveIndex.order(a.getName(), b.getName()));
      for (File f : fs) {
        if (f.getName().startsWith(".")) continue;
        if (f.isDirectory() && f.canRead())
          btn(d, f.getName() + "   ›", false, () -> pick(f, base));
        else if (f.isFile() && ArchiveIndex.supported(f.getName())) count++;
      }
    }
    desc(
        d,
        count
            + t(
                " files here. Subfolders will also be scanned.",
                " arquivos aqui. As subpastas também serão lidas.",
                " archivos aquí. También se leerán las subcarpetas."));
    dialog(folders(), d);
  }

  void sources() {
    Set<String> roots = new TreeSet<>(p.getStringSet("roots", new HashSet<String>()));
    LinearLayout d = stack();
    desc(
        d,
        t(
            "Tap to unlink. Original files and progress are kept.",
            "Toque para desvincular. Os originais e o progresso serão mantidos.",
            "Pulsa para desvincular sin borrar archivos ni progreso."));
    for (String s : roots)
      btn(
          d,
          s,
          false,
          () -> {
            roots.remove(s);
            p.edit().putStringSet("roots", roots).apply();
            dismiss();
            refresh();
          });
    btn(d, t("Add folder", "Adicionar pasta", "Añadir carpeta"), true, this::browse);
    dialog(folders(), d);
  }

  File unique(String raw) throws IOException {
    String name = raw.replaceAll("[\\\\/\\p{Cntrl}]", "_").trim();
    ArchiveIndex.check(
        name.contains(".")
            && name.length() <= 180
            && !name.startsWith(".")
            && ArchiveIndex.supported(name));
    File f = new File(own(), name);
    int i = 1;
    while (f.exists()) f = new File(own(), "(" + (++i) + ") " + name);
    return f;
  }

  @Override
  protected void onActivityResult(int req, int code, Intent i) {
    super.onActivityResult(req, code, i);
    if (req == 92) {
      if (desk != null && i != null) {
        if (code == RESULT_OK && i.getStringExtra("link") != null) {
          try {
            desk.load(Cloud.normalize(i.getStringExtra("link")), "");
          } catch (Exception error) {
            desk.landing("O QR não contém o link completo. Inclua a chave da pasta ou revista.");
          }
        } else if (i.getStringExtra("erro") != null) desk.landing(i.getStringExtra("erro"));
      }
      return;
    }
    if (code != RESULT_OK || i == null || i.getData() == null) return;
    Uri uri = i.getData();
    if (req == 90 && desk != null) {
      desk.importLink(uri);
      return;
    }
    if (req == 53) {
      confirm(
          t("Restore", "Restaurar", "Restaurar"),
          t(
              "Merge reading data? Matching positions will be replaced.",
              "Juntar dados de leitura? Posições correspondentes serão substituídas.",
              "¿Combinar lecturas y reemplazar posiciones coincidentes?"),
          t("Restore", "Restaurar", "Restaurar"),
          () -> handle(53, uri));
      return;
    }
    handle(req, uri);
  }

  void handle(int req, Uri uri) {
    work.execute(
        () -> {
          try {
            ContentResolver resolver = getContentResolver();
            if (req == 52) {
              JSONObject data = new JSONObject();
              data.put("app", "os.cloudpanels.reader/1");
              for (Map.Entry<String, ?> en : p.getAll().entrySet()) {
                String k = en.getKey();
                if (!safeKey(k)) continue;
                Object v = en.getValue();
                if (v instanceof Set) v = new JSONArray((Collection) v);
                data.put(k, v);
              }
              OutputStream o = resolver.openOutputStream(uri, "wt");
              try {
                o.write(data.toString().getBytes("UTF-8"));
              } finally {
                o.close();
              }
              main(() -> toast(t("Backup saved", "Backup salvo", "Copia guardada")));
              return;
            }
            if (req == 53) {
              JSONObject data =
                  new JSONObject(
                      new String(
                          ArchiveIndex.read(resolver.openInputStream(uri), 4 * ArchiveIndex.MB),
                          "UTF-8"));
              ArchiveIndex.check("os.cloudpanels.reader/1".equals(data.optString("app")));
              SharedPreferences.Editor ed = p.edit();
              Iterator<String> keys = data.keys();
              while (keys.hasNext()) {
                String k = keys.next();
                if (!safeKey(k)) continue;
                Object v = data.get(k);
                if (k.equals("groups") && v instanceof JSONArray) {
                  TreeSet<String> joined = new TreeSet<>(groups());
                  JSONArray a = (JSONArray) v;
                  for (int i = 0; i < Math.min(500, a.length()); i++)
                    if (a.getString(i).length() <= 65) joined.add(a.getString(i));
                  ed.putStringSet(k, joined);
                } else if (k.startsWith("list.") && v instanceof String)
                  ed.putString(k, (String) v);
                else if (k.endsWith(".time") && v instanceof Number) ed.putLong(k, data.getLong(k));
                else if (k.matches(".*\\.(page|total|panel)") && v instanceof Number)
                  ed.putInt(k, bound(data.getInt(k), -1, 10000));
                else if (k.matches(".*\\.(done|fav|later)") && v instanceof Boolean)
                  ed.putBoolean(k, (Boolean) v);
                else if (k.endsWith(".marks") && v instanceof String)
                  ed.putString(k, new JSONObject((String) v).toString());
              }
              ed.apply();
              main(
                  () -> {
                    toast(t("Backup restored", "Backup restaurado", "Copia restaurada"));
                    go(0);
                  });
              return;
            }
            if (req != 51) return;
            String n = uri.getLastPathSegment();
            android.database.Cursor info =
                resolver.query(uri, new String[] {OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (info != null)
              try {
                if (info.moveToFirst()) n = info.getString(0);
              } finally {
                info.close();
              }
            File dest = unique(n);
            copy(resolver.openInputStream(uri), dest, 400L * ArchiveIndex.MB);
            main(
                () -> {
                  go(0);
                  refresh();
                  toast(t("Imported", "Importado", "Importado"));
                });
          } catch (Throwable e) {
            main(() -> err(error(e)));
          }
        });
  }

  boolean safeKey(String k) {
    return k.equals("groups")
        || k.startsWith("list.")
        || k.matches("(lumen|[a-f0-9]{32})\\.(time|page|panel|total|done|fav|later|marks)");
  }

  void backup() {
    try {
      Intent i =
          new Intent("android.intent.action.CREATE_DOCUMENT")
              .addCategory(Intent.CATEGORY_OPENABLE)
              .setType("application/json")
              .putExtra(
                  Intent.EXTRA_TITLE, "CloudPanels-OS-" + System.currentTimeMillis() + ".json");
      startActivityForResult(i, 52);
    } catch (Exception e) {
      err("open");
    }
  }

  void mega() {
    dismiss();
    desk = new MegaDesk(this);
    desk.enter();
  }

  void saveRemote(Book b) {
    confirm(
        t("Save offline", "Salvar offline", "Guardar sin conexión"),
        (1 + (b.remote.size() - 1) / ArchiveIndex.MB) + " MB  ·  " + b.title,
        t("Save", "Salvar", "Guardar"),
        () -> {
          toast(t("Downloading…", "Baixando… mantenha o leitor aberto.", "Descargando…"));
          int ticket = cloudGen;
          work.execute(
              () -> {
                File tmp = null;
                try {
                  ArchiveIndex.check(b.remote.size() <= 300L * ArchiveIndex.MB);
                  File dest = unique(b.remote.name);
                  tmp = new File(dest.getPath() + ".part");
                  FileOutputStream out = new FileOutputStream(tmp);
                  try {
                    for (long i = 0; i < b.remote.size(); i += ArchiveIndex.MB) {
                      ArchiveIndex.check(ticket == cloudGen && !ended);
                      out.write(
                          b.remote.part(i, (int) Math.min(b.remote.size() - i, ArchiveIndex.MB)));
                    }
                  } finally {
                    out.close();
                  }
                  if (ArchiveIndex.zipped(b.remote.name)) {
                    ArchiveIndex check = new ArchiveIndex(new ArchiveIndex.Local(tmp), false);
                    for (int i = 0; i < check.count(); i++) {
                      ArchiveIndex.check(ticket == cloudGen && !ended);
                      check.bytes(i);
                    }
                  }
                  ArchiveIndex.check(ticket == cloudGen && !ended);
                  ArchiveIndex.check(tmp.renameTo(dest));
                  main(
                      () -> {
                        toast(t("Saved", "Salvo", "Guardado"));
                        refresh();
                      });
                } catch (Throwable e) {
                  if (tmp != null) tmp.delete();
                  main(() -> err(error(e)));
                }
              });
        });
  }

  void option(LinearLayout section, String key, String text, boolean def, Runnable after) {
    boolean on = p.getBoolean(key, def);
    LinearLayout r = row();
    pad(r, 14, 12);
    r.setMinimumHeight(dp(53));
    r.setBackground(shape(PANEL, 13, 0));
    add(r, tx(text, 15, INK, true), 0, -2, 1);
    space(r, 8);
    TextView flag =
        tx(on ? t("On", "Sim", "Sí") : t("Off", "Não", "No"), 13, on ? LIME : SOFT, true);
    pad(flag, 10, 5);
    flag.setBackground(shape(on ? 0xff223f35 : RAISED, 8, 0));
    add(r, flag, -2, -2, 0);
    space(section, 6);
    put(section, r);
    action(
        r,
        () -> {
          p.edit().putBoolean(key, !on).apply();
          after.run();
        });
  }

  void settings() {
    put(body, tx(t("Settings", "Ajustes", "Ajustes"), 30, INK, true));
    desc(body, version() + "   ·   Android " + Build.VERSION.RELEASE);
    btn(
        body,
        t("Language", "Idioma", "Idioma")
            + "   ·   "
            + new String[] {"English", "Português", "Español"}[lang],
        false,
        () -> chooseLanguage(this::render));
    if (!getSharedPreferences("prefs", MODE_PRIVATE).getBoolean("dedicated", false)) {
      heading(body, t("Home screen", "Tela inicial", "Pantalla de inicio"));
      desc(
          body,
          t(
              "Optional. Press Home to return to the main menu. Android settings remain accessible.",
              "Opcional. O botão Início retorna ao menu Ler e Desenhar. Os ajustes do Android"
                  + " continuam acessíveis.",
              "Opcional. El botón de inicio vuelve al menú. Los ajustes de Android siguen"
                  + " accesibles."));
      btn(
          body,
          t("Use as Home", "Usar como tela inicial", "Usar como inicio"),
          true,
          this::enableHome);
      if (homeEnabled())
        btn(
            body,
            t("Restore Android Home", "Restaurar início do Android", "Restaurar inicio de Android"),
            false,
            this::resetHome);
      btn(
          body,
          t("Android settings", "Configurações do Android", "Ajustes de Android"),
          false,
          () -> system("android.settings.SETTINGS"));
    }
    heading(body, t("Reading", "Leitura", "Lectura"));
    readingOptions(body, this::rerender);
    heading(body, t("Library", "Biblioteca", "Biblioteca"));
    if (Build.VERSION.SDK_INT < 30)
      btn(
          body,
          t("Manage folders", "Gerenciar pastas", "Gestionar carpetas"),
          false,
          this::sources);
    btn(
        body,
        (link == null
                ? t("Connect", "Conectar", "Conectar")
                : t("Manage", "Gerenciar", "Gestionar"))
            + " MEGA",
        false,
        this::mega);
    option(
        body, "hide", t("Hide sample", "Ocultar amostra", "Ocultar ejemplo"), false, this::refresh);
    btn(body, t("Show tutorial", "Mostrar tutorial", "Ver tutorial"), false, this::welcome);
    if (Build.VERSION.SDK_INT >= 19) {
      heading(body, t("Reading backup", "Backup de leitura", "Copia de lectura"));
      desc(
          body,
          t(
              "CLOUDPANELS DUO only. Includes progress, collections, notes and favorites. No files"
                  + " or links.",
              "Só para o CLOUDPANELS DUO. Inclui progresso, coleções, anotações e favoritos. Não"
                  + " inclui arquivos nem links.",
              "Solo para CLOUDPANELS DUO. Incluye progreso, colecciones, notas y favoritos. Sin"
                  + " imágenes ni enlaces."));
      btn(body, t("Export backup", "Exportar backup", "Exportar copia"), false, this::backup);
      btn(
          body,
          t("Import backup", "Importar backup", "Importar copia"),
          false,
          () -> fileIntent(true));
    }
    heading(body, t("About", "Sobre", "Acerca de"));
    desc(
        body,
        "CloudPanels Duo   ·   "
            + Build.MODEL
            + "\n"
            + t(
                "Independent edition for personal reading.",
                "Edição independente para leitura pessoal.",
                "Edición independiente de lectura personal."));
    btn(
        body,
        t("Licenses", "Licenças", "Licencias"),
        false,
        () -> {
          LinearLayout l = stack();
          try {
            for (String f : getAssets().list("licenses"))
              btn(
                  l,
                  f,
                  false,
                  () -> {
                    try {
                      LinearLayout v = stack();
                      desc(
                          v,
                          new String(
                              ArchiveIndex.read(getAssets().open("licenses/" + f), 65536),
                              "UTF-8"));
                      dialog(f, v);
                    } catch (Exception ex) {
                      err("open");
                    }
                  });
          } catch (Exception ignored) {
          }
          dialog("CloudPanels Duo", l);
        });
  }

  void readingOptions(LinearLayout v, Runnable update) {
    option(
        v,
        "vol",
        t("Turn with volume buttons", "Virar com volume", "Pasar con volumen"),
        false,
        update);
    option(
        v,
        "rtl",
        t("Right to left · Manga", "Direita para esquerda · Mangá", "Derecha a izquierda · Manga"),
        false,
        update);
    option(
        v,
        "stay",
        t(
            "Keep awake for 15 minutes",
            "Manter tela acesa por 15 min",
            "Mantener pantalla activa 15 min"),
        true,
        update);
    option(
        v,
        "eco",
        t(
            "Lighter pages · less memory",
            "Páginas leves · menos memória",
            "Páginas ligeras · menos memoria"),
        false,
        update);
    String[] gestures = {
      t("Swipe and tap", "Deslize e toque", "Deslizar y tocar"),
      t("Swipe only", "Só deslize", "Solo deslizar"),
      t("Tap sides", "Só toque lateral", "Solo tocar lados")
    };
    int g = p.getInt("turn", 0);
    btn(
        v,
        t("Turn pages", "Virar páginas", "Pasar páginas") + "   ·   " + gestures[g],
        false,
        () -> {
          p.edit().putInt("turn", (g + 1) % 3).apply();
          update.run();
        });
  }

  ComponentName component() {
    return new ComponentName(this, getPackageName() + ".Inicio");
  }

  boolean homeEnabled() {
    return getPackageManager().getComponentEnabledSetting(component())
        == PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
  }

  void enableHome() {
    String s = t("Use as Home", "Usar como tela inicial", "Usar como inicio");
    confirm(
        s,
        t(
            "Select CLOUDPANELS DUO and test Just once first. To leave this mode, open Settings →"
                + " Restore Android Home.",
            "Selecione CloudPanels Duo e teste primeiro em Só uma vez. Para sair, abra Ajustes →"
                + " Restaurar início do Android.",
            "Elige CLOUDPANELS DUO y prueba Solo una vez. Para salir abre Ajustes → Restaurar"
                + " inicio de Android."),
        s,
        () -> {
          try {
            getPackageManager()
                .setComponentEnabledSetting(
                    component(),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP);
            render();
            if (Build.VERSION.SDK_INT >= 21) system("android.settings.HOME_SETTINGS");
            else {
              homeIntent();
              toast(
                  t(
                      "If needed, clear defaults for your current Home in Android settings.",
                      "Se necessário, limpe os padrões do início atual nas configurações do"
                          + " Android.",
                      "Si hace falta, borra los valores predeterminados del inicio actual."));
            }
          } catch (Exception e) {
            err("open");
          }
        });
  }

  void homeIntent() {
    startActivity(
        new Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }

  void resetHome() {
    try {
      PackageManager pm = getPackageManager();
      pm.clearPackagePreferredActivities(getPackageName());
      pm.setComponentEnabledSetting(
          component(),
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
          PackageManager.DONT_KILL_APP);
      render();
      homeIntent();
    } catch (Exception ex) {
      system("android.settings.SETTINGS");
    }
  }

  void system(String s) {
    try {
      startActivity(new Intent(s));
    } catch (Exception e) {
      if (!s.equals("android.settings.SETTINGS")) system("android.settings.SETTINGS");
      else err("open");
    }
  }

  void start(Book b) {
    start(b, false);
  }

  void start(Book b, boolean resuming) {
    if (b.ext.equals("pdf") && Build.VERSION.SDK_INT < 19) {
      toast(t("PDF needs Android 4.4", "PDF requer Android 4.4", "PDF requiere Android 4.4"));
      return;
    }
    if (desk == null && scroll != null) scrollY = scroll.getScrollY();
    if (reader != null) reader.stop();
    gen++;
    dismiss();
    reader = new Reader(this, b);
    setContentView(reader.frame);
    reader.open(resuming);
  }

  Book next(Book b) {
    String key = p.getString(b.key("collection"), "");
    if (!key.isEmpty() && groups().contains(key)) {
      ArrayList<String> a = members(key);
      int pos = a.indexOf(b.id);
      if (pos >= 0) {
        for (int i = pos + 1; i < a.size(); i++)
          for (Book bk : shelf) if (bk.id.equals(a.get(i))) return bk;
        return null;
      }
    }
    if (b.sample) return null;
    Book next = null;
    for (Book item : shelf)
      if (item.folder.equals(b.folder)
          && ArchiveIndex.order(item.title, b.title) > 0
          && (next == null || ArchiveIndex.order(item.title, next.title) < 0)) next = item;
    return next;
  }

  void leaveReader() {
    leaveReader("");
  }

  void leaveReader(String error) {
    dismiss();
    if (reader != null) reader.stop();
    reader = null;
    immersive();
    if (desk != null) {
      if (error.isEmpty()) desk.show();
      else desk.landing(error);
      return;
    }
    if (!error.isEmpty()) toast(error);
    refresh();
  }

  @Override
  public void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    if (intent.hasCategory(Intent.CATEGORY_HOME) && loaded && p.getBoolean("start", false)) {
      dismiss();
      if (reader != null) leaveReader();
      go(0);
    }
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    if (!loaded || reader != null || desk != null) return;
    dismiss();
    if (!p.getBoolean("start", false)) welcome();
    else rerender();
  }

  public void onBackPressed() {
    if (reader != null) {
      leaveReader();
      return;
    }
    if (desk != null) {
      desk.back();
      return;
    }
    if (!loaded) {
      super.onBackPressed();
      return;
    }
    if (tab != 0 || !list.isEmpty() || !where.isEmpty() || !query.isEmpty() || filter != 0) {
      go(0);
      return;
    }

    super.onBackPressed();
  }

  public boolean onKeyDown(int key, KeyEvent e) {
    if (reader != null && reader.key(key, e.getRepeatCount())) return true;
    if (key == KeyEvent.KEYCODE_MENU && reader == null && loaded && desk == null) {
      go(3);
      return true;
    }
    return super.onKeyDown(key, e);
  }

  public void onPause() {
    if (reader != null) reader.remember();
    super.onPause();
  }

  public void onDestroy() {
    ended = true;
    if (desk != null) desk.close();
    cloudGen++;
    link = null;
    dismiss();
    if (reader != null) reader.stop();
    handler.removeCallbacksAndMessages(null);
    work.shutdown();
    covers.shutdownNow();
    thumb.evictAll();
    super.onDestroy();
  }
}
