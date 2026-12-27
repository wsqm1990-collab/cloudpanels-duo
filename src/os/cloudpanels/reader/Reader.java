package os.cloudpanels.reader;

import static os.cloudpanels.reader.Home.*;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

/** The comic on the screen: turning, zooming, panels, and where it is. */
final class Reader implements Pages.Screen {
  final Home a;
  final Book book;
  final SharedPreferences p;
  final Places places;
  Pages pages;
  FrameLayout frame;
  final Paper paper;
  final LinearLayout top, bottom;
  final TextView loading, pageLabel, guide, banner;
  final SeekBar progress;
  volatile boolean stopped;
  boolean resuming, ready, guided, controls, interaction, displayedLast, finished;
  /** Nothing was turned here yet: a newer place from another device can be followed right away. */
  boolean untouched = true;
  long openedAt;
  int page, total, which = -1;
  /** The page asked for that is not here yet, or -1. */
  int waiting = -1, waitPanel, waitWay;
  ArrayList<RectF> boxes = new ArrayList<>();
  final Runnable sleep =
      () -> {
        if (!stopped) frame.setKeepScreenOn(false);
      };
  final Runnable patience = this::patience;
  final Runnable again =
      () -> {
        if (!stopped && waiting >= 0) ask(waiting, waitPanel, waitWay);
      };

  String t(String en, String pt, String es) {
    return a.t(en, pt, es);
  }

  int dp(float f) {
    return a.dp(f);
  }

  boolean rtl() {
    return p.getBoolean("rtl", false);
  }

  Reader(Home app, Book b) {
    a = app;
    book = b;
    p = a.p;
    places = a.places;
    int size = a.width() < 440 ? 13 : 15;
    guided = p.getBoolean("guided", false);
    frame = new FrameLayout(a);
    frame.setBackgroundColor(Color.BLACK);
    paper = new Paper();
    frame.addView(paper, new FrameLayout.LayoutParams(-1, -1));
    loading = a.tx(t("Opening comic…", "Abrindo HQ…", "Abriendo cómic…"), 15, INK, true);
    loading.setGravity(Gravity.CENTER);
    a.pad(loading, 22, 14);
    loading.setBackground(a.shape(0xf0112339, 15, LINE));
    FrameLayout.LayoutParams middle = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    middle.leftMargin = middle.rightMargin = dp(24);
    loading.setVisibility(View.GONE);
    frame.addView(loading, middle);
    top = a.row();
    top.setBackgroundColor(0xf4081422);
    a.pad(top, 10, 9);
    TextView close = a.button(t("‹  Done", "‹  Sair", "‹  Salir"), false, a::leaveReader);
    a.add(top, close, -2, 48, 0);
    a.space(top, 10);
    a.add(top, a.line(book.title, size, INK, true), 0, -2, 1);
    a.space(top, 6);
    TextView menu = a.button("•••", false, this::options);
    menu.setContentDescription(t("Reading appearance", "Ajustes de leitura", "Ajustes de lectura"));
    a.add(top, menu, 57, 48, 0);
    frame.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
    bottom = a.stack();
    bottom.setBackgroundColor(0xf6081422);
    a.pad(bottom, 10, 9);
    LinearLayout nav = a.row();
    TextView prev = a.button("‹", false, () -> step(rtl() ? 1 : -1)),
        next = a.button("›", false, () -> step(rtl() ? -1 : 1));
    prev.setTextSize(22);
    next.setTextSize(22);
    a.pad(next, 0, 1);
    a.pad(prev, 0, 1);
    a.add(nav, prev, 48, 46, 0);
    progress = new SeekBar(a);
    progress.setMax(1);
    progress.setEnabled(false);
    a.lime(progress);
    progress.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar s) {
            interaction = true;
          }

          public void onProgressChanged(SeekBar s, int n, boolean byUser) {
            if (byUser) pageLabel.setText(number(n));
          }

          public void onStopTrackingTouch(SeekBar s) {
            interaction = false;
            jump(s.getProgress(), 0);
          }
        });
    a.add(nav, progress, 0, 46, 1);
    a.add(nav, next, 48, 46, 0);
    a.put(bottom, nav);
    a.space(bottom, 7);
    LinearLayout tools = a.row();
    pageLabel = a.button("—", false, this::navigator);
    a.pad(pageLabel, 4, 5);
    pageLabel.setTextSize(size);
    a.add(tools, pageLabel, 0, 48, 1.0f);
    a.space(tools, 7);
    guide = a.button(t("Panels", "Quadros", "Viñetas"), false, this::togglePanels);
    a.pad(guide, 4, 5);
    guide.setTextSize(size);
    a.add(tools, guide, 0, 48, 1);
    a.space(tools, 7);
    TextView marks = a.button(t("Bookmarks", "Marcas", "Marcas"), false, this::bookmarks);
    marks.setTextSize(size);
    a.pad(marks, 4, 5);
    a.add(tools, marks, 0, 48, 1);
    a.put(bottom, tools);
    frame.addView(bottom, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    banner = a.tx("", 15, BLACK, true);
    banner.setGravity(Gravity.CENTER);
    a.pad(banner, 18, 13);
    banner.setBackground(a.shape(LIME, 24, 0));
    banner.setVisibility(View.GONE);
    FrameLayout.LayoutParams low = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    low.setMargins(dp(20), 0, dp(20), dp(26));
    frame.addView(banner, low);
    bars(false);
    appearance();
  }

  void open(boolean resume) {
    resuming = resume;
    openedAt = SystemClock.elapsedRealtime();
    Meter.begin(Meter.OPEN);
    if (!a.list.isEmpty()) p.edit().putString(book.key("collection"), a.list).apply();
    else if (a.tab == 0 && !places.get(book.id).started()) p.edit().remove(book.key("collection")).apply();
    wake();
    Places.Place at = places.get(book.id);
    page = at.page;
    total = Math.max(0, at.total);
    int panel = guided ? at.panel : 0;
    // Read to the end before: again from the start.
    if (at.done && total > 0 && page >= total - 1) page = panel = 0;
    pages = new Pages(a, book, a.stash, this, p.getBoolean("eco", false) ? 1000 : 1730, page, total);
    pages.panels(guided, rtl());
    if (book.remote != null) book.monitor = percent -> a.main(() -> whole(percent));
    pages.start();
    ask(page, panel, 1);
  }

  /** Asked to begin somewhere else. */
  void first(int n) {
    untouched = false;
    ask(n, 0, 1);
  }

  private void whole(int percent) {
    if (stopped || ready) return;
    loading.setVisibility(View.VISIBLE);
    loading.setText("Baixando o PDF inteiro   ·   " + percent + "%");
  }

  void wake() {
    a.handler.removeCallbacks(sleep);
    frame.setKeepScreenOn(p.getBoolean("stay", true));
    if (frame.getKeepScreenOn()) a.handler.postDelayed(sleep, 900000);
  }

  void bars(boolean visible) {
    controls = visible;
    int v = visible ? View.VISIBLE : View.GONE;
    top.setVisibility(v);
    bottom.setVisibility(v);
    if (visible) banner.setVisibility(View.GONE);
  }

  /** Whether the number of pages is known for sure. */
  boolean known() {
    return pages != null && pages.complete;
  }

  String number(int n) {
    return (n + 1) + " / " + (known() || total > n && places.get(book.id).total == total ? "" + total : "…");
  }

  void update() {
    progress.setEnabled(ready);
    progress.setMax(Math.max(0, total - 1));
    progress.setProgress(page);
    pageLabel.setText(number(page));
    guide.setText(
        guided
            ? (which >= 0 ? (which + 1) + " / " + boxes.size() : t("Whole", "Inteira", "Entera"))
            : t("Panels", "Quadros", "Viñetas"));
    guide.setTextColor(guided ? BLACK : INK);
    guide.setBackground(a.shape(guided ? LIME : RAISED, 12, 0));
  }

  /** The number to write down. Below zero while it is a guess: the file is still being looked through. */
  private int count(Places.Place old) {
    if (known()) return pages.count;
    if (old.total > 1 && old.total >= total) return old.total;
    return -Math.max(page + 2, pages.about > 0 ? pages.about : -old.total);
  }

  void remember() {
    if (!ready || stopped || finished) return;
    Places.Place old = places.get(book.id);
    int panel = guided ? which : 0, count = count(old);
    boolean moved = old.page != page || old.panel != panel || old.time == 0;
    if (moved || old.total != count) {
      Places.Place now = old.copy();
      now.page = page;
      now.panel = panel;
      now.total = count;
      if (moved) {
        now.time = System.currentTimeMillis();
        now.change = now.time;
      }
      places.put(book.id, now);
    }
    a.shelves.remember(book, page, count);
  }

  void stop() {
    if (stopped) return;
    remember();
    stopped = true;
    Meter.drop(Meter.OPEN);
    Meter.drop(Meter.TURN);
    frame.setKeepScreenOn(false);
    a.handler.removeCallbacks(sleep);
    a.handler.removeCallbacks(patience);
    a.handler.removeCallbacks(again);
    a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (pages != null) pages.stop();
    if (ready && paper.leaf != null && !book.sample) a.shelves.picture(paper.leaf.pic);
    paper.leaf = paper.other = null;
    paper.patch = null;
  }

  // ---- Getting pages -----------------------------------------------------------

  /** Shows page n now if it is ready, or as soon as it is. */
  private void ask(int n, int panel, int way) {
    if (stopped) return;
    wake();
    a.handler.removeCallbacks(patience);
    a.handler.removeCallbacks(again);
    Pages.Leaf leaf = pages.want(n, way);
    if (leaf != null) {
      waiting = -1;
      present(n, panel, leaf, way);
      return;
    }
    waiting = n;
    waitPanel = panel;
    waitWay = way;
    loading.setOnClickListener(null);
    loading.setClickable(false);
    a.handler.postDelayed(patience, ready ? 160 : 500);
    if (!ready) loading.setText(t("Opening comic…", "Abrindo HQ…", "Abriendo cómic…"));
  }

  /** The page takes a while: how much of it is here already. */
  private void patience() {
    if (stopped || waiting < 0) return;
    int percent = book.percent();
    boolean looking = book.away() && !known() && waiting >= pages.count;
    if (Cloud.solving && book.away()) loading.setText(MegaDesk.SOLVING);
    else if (book.monitor == null || ready || !book.isPdf())
      loading.setText(
          looking && waiting > 1
              ? "Procurando a página " + (waiting + 1) + "   ·   " + pages.count
              : percent < 0
                  ? t("Loading…", "Carregando…", "Cargando…")
                  : "Página " + (waiting + 1) + "   ·   " + percent + "%");
    loading.setVisibility(View.VISIBLE);
    a.handler.postDelayed(patience, 300);
  }

  private void settled() {
    waiting = -1;
    a.handler.removeCallbacks(patience);
    a.handler.removeCallbacks(again);
    loading.setVisibility(View.GONE);
  }

  public void ready(int n) {
    if (stopped) return;
    if (n != waiting) {
      paper.invalidate(); // It may be the neighbour being pulled in.
      return;
    }
    Pages.Leaf leaf = pages.at(n);
    if (leaf == null) return;
    int panel = waitPanel, way = waitWay;
    settled();
    present(n, panel, leaf, way);
  }

  public void counted() {
    if (stopped) return;
    int before = total;
    if (known() || pages.count > total) total = Math.max(pages.count, ready ? page + 1 : 1);
    if (!ready || total == before && !known()) return;
    update();
    if (known()) remember();
  }

  public void moved(int from, int to) {
    if (stopped) return;
    if (waiting == from) waiting = to;
    if (page != from) return;
    page = to;
    update();
    remember();
  }

  public void trouble(int n, Throwable e) {
    if (stopped || waiting != n) return;
    a.handler.removeCallbacks(patience);
    if ("end".equals(e.getMessage())) {
      // Past the last page, found only now; or the file is shorter than it was.
      settled();
      total = pages.count;
      if (ready && page + 1 >= total) complete();
      else ask(Math.max(0, total - 1), 0, -1);
      return;
    }
    Meter.drop(Meter.OPEN);
    Meter.drop(Meter.TURN);
    String why = Trouble.of(e);
    boolean net = book.away() && Trouble.passes(e);
    loading.setText(why + (net ? "\n\nTento de novo sozinho. Toque para tentar já." : "\n\nToque para tentar de novo."));
    loading.setVisibility(View.VISIBLE);
    loading.setOnClickListener(x -> ask(n, waitPanel, waitWay));
    if (!ready) bars(true);
    if (net) a.handler.postDelayed(again, 6000);
  }

  // ---- Showing them ------------------------------------------------------------

  private void present(int n, int panel, Pages.Leaf leaf, int way) {
    Meter.end(Meter.TURN);
    boolean near = ready && Math.abs(n - page) == 1 && paper.leaf != null && !guided;
    if (near && p.getBoolean("slide", true)) paper.bring(leaf, way, () -> arrive(n, panel, leaf, way < 0));
    else arrive(n, panel, leaf, way < 0);
  }

  private void arrive(int n, int panel, Pages.Leaf leaf, boolean backwards) {
    if (stopped) return;
    boolean first = !ready;
    if (!first && n != page) untouched = false;
    page = n;
    ready = true;
    total = Math.max(total, page + 1);
    paper.leaf = leaf;
    paper.patch = null;
    loading.setVisibility(View.GONE);
    boxes = !guided ? new ArrayList<RectF>() : leaf.boxes != null ? leaf.boxes : Panels.detect(leaf.pic, rtl());
    which = !guided || boxes.isEmpty() || panel < 0 ? -1 : Math.min(panel, boxes.size() - 1);
    paper.reset(backwards);
    pages.settle(n);
    update();
    remember();
    if (first) {
      Meter.end(Meter.OPEN);
      a.opened(this);
    }
    if (known() && page + 1 == total && total > 1 && !displayedLast && !first) {
      displayedLast = true;
      a.toast(
          t(
              "Last page · advance to finish",
              "Última página · avance para concluir",
              "Última página · avanza para terminar"));
    }
  }

  void jump(int n, int panel) {
    paper.hurry();
    if (!ready || n == page && waiting < 0 && !guided) return;
    ask(n, panel, 1);
  }

  void step(int delta) {
    if (!ready || interaction) return;
    wake();
    untouched = false;
    paper.hurry();
    if (waiting >= 0) {
      // Still waiting for the next one: the other way goes back to the page on the screen.
      if (delta * waitWay < 0) {
        settled();
        pages.want(page, 1);
      }
      return;
    }
    if (guided && !boxes.isEmpty()) {
      if (delta > 0 && which >= 0) {
        which++;
        if (which == boxes.size()) which = -1;
        paper.travel();
        remember();
        update();
        return;
      }
      if (delta < 0 && (which > 0 || which == -1)) {
        which = which < 0 ? boxes.size() - 1 : which - 1;
        paper.travel();
        remember();
        update();
        return;
      }
    }
    int next = page + delta;
    if (next < 0) {
      paper.back();
      return;
    }
    if (known() && next >= total) {
      complete();
      return;
    }
    Meter.begin(Meter.TURN);
    ask(next, delta < 0 ? -1 : 0, delta);
  }

  /** The other devices went further in this same comic. */
  void elsewhere(Sync.Place there) {
    if (stopped || there == null || there.page == page && ready) return;
    int n = known() ? Math.min(there.page, total - 1) : there.page;
    if (untouched && SystemClock.elapsedRealtime() - openedAt < 25000) {
      a.toast("Página " + (n + 1) + ", onde você parou no outro aparelho");
      jumpTo(n, there);
      return;
    }
    banner.setText("No outro aparelho você está na página " + (n + 1) + "   ·   Ir");
    banner.setVisibility(View.VISIBLE);
    a.action(
        banner,
        () -> {
          banner.setVisibility(View.GONE);
          jumpTo(n, there);
        });
    a.handler.postDelayed(() -> banner.setVisibility(View.GONE), 15000);
  }

  private void jumpTo(int n, Sync.Place there) {
    paper.hurry();
    a.together.follow(book.id, there); // The same place at the same time, not a new reading of it.
    ask(n, guided && !there.whole ? there.panel : 0, 1);
  }

  void complete() {
    if (!ready) return;
    Places.Place done = places.get(book.id).copy();
    done.done = true;
    done.later = false;
    done.page = page;
    done.total = Math.max(total, 1);
    done.time = done.change = System.currentTimeMillis();
    places.put(book.id, done);
    finished = true;
    a.shelves.done(book.id);
    if (a.desk != null) {
      Book nextCloud = a.desk.following(book);
      if (nextCloud != null) {
        a.toast("Próxima: " + nextCloud.title);
        a.start(nextCloud);
      } else {
        a.toast("Marcada como lida");
        a.leaveReader();
      }
      return;
    }
    Book next = a.next(book);
    if (next == null) {
      a.toast(t("Marked as read", "Marcada como lida", "Marcado como leído"));
      a.leaveReader();
      return;
    }
    String context = p.getString(book.key("collection"), "");
    if (!context.isEmpty()) p.edit().putString(next.key("collection"), context).apply();
    a.start(next);
  }

  void togglePanels() {
    if (!ready) return;
    paper.hurry();
    guided = !guided;
    p.edit().putBoolean("guided", guided).apply();
    pages.panels(guided, rtl());
    boxes = guided ? Panels.detect(paper.leaf.pic, rtl()) : new ArrayList<RectF>();
    which = boxes.isEmpty() ? -1 : 0;
    paper.travel();
    update();
    remember();
    if (guided) {
      bars(false);
      a.toast(
          boxes.isEmpty()
              ? t(
                  "No clear borders · whole page",
                  "Sem divisões claras · página inteira",
                  "Sin bordes claros · página completa")
              : boxes.size() + t(" panels", " quadros", " viñetas"));
    }
  }

  void appearance() {
    int bg = p.getInt("bg", 0);
    frame.setBackgroundColor(new int[] {Color.BLACK, 0xfffaf7ed, 0xffe6d1ac}[bg]);
    float bright = p.getInt("brightness", 100) / 100f, contrast = p.getInt("contrast", 100) / 100f;
    float scale = bright * contrast, offset = 128 * (1 - contrast) * bright;
    paper.ink.setColorFilter(
        scale == 1 && offset == 0
            ? null
            : new ColorMatrixColorFilter(
                new float[] {
                  scale, 0, 0, 0, offset, 0, scale, 0, 0, offset, 0, 0, scale, 0, offset, 0, 0, 0,
                  1, 0
                }));
    paper.invalidate();
  }

  void slider(LinearLayout v, String label, String key, int from, int to) {
    int current = p.getInt(key, 100);
    TextView caption = a.tx(label + "   " + current + "%", 14, SOFT, true);
    a.space(v, 12);
    a.put(v, caption);
    SeekBar bar = new SeekBar(a);
    a.lime(bar);
    bar.setMax(to - from);
    bar.setProgress(current - from);
    bar.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onProgressChanged(SeekBar s, int x, boolean user) {
            if (user) {
              caption.setText(label + "   " + (x + from) + "%");
              p.edit().putInt(key, x + from).apply();
              appearance();
            }
          }

          public void onStartTrackingTouch(SeekBar s) {}

          public void onStopTrackingTouch(SeekBar s) {}
        });
    a.add(v, bar, -1, 41, 0);
  }

  void options() {
    LinearLayout v = a.stack();
    slider(v, t("Brightness", "Brilho", "Brillo"), "brightness", 40, 120);
    slider(v, t("Contrast", "Contraste", "Contraste"), "contrast", 60, 160);
    int bg = p.getInt("bg", 0);
    String[] backgrounds = {
      t("Black", "Preto", "Negro"), t("Paper", "Papel", "Papel"), t("Sepia", "Sépia", "Sepia")
    };
    a.btn(
        v,
        t("Background", "Fundo", "Fondo") + "   ·   " + backgrounds[bg],
        false,
        () -> {
          p.edit().putInt("bg", (bg + 1) % 3).apply();
          appearance();
          options();
        });
    int fit = p.getInt("fit", 0);
    String[] fs = {
      t("Whole page", "Página inteira", "Página entera"),
      t("Fit width", "Ajustar à largura", "Ajustar al ancho"),
      t("Fill screen", "Preencher tela", "Rellenar pantalla")
    };
    a.btn(
        v,
        t("Page fit", "Enquadramento", "Encuadre") + "   ·   " + fs[fit],
        false,
        () -> {
          p.edit().putInt("fit", (fit + 1) % 3).apply();
          paper.reset(false);
          options();
        });
    a.option(v, "slide", "Página desliza ao virar", true, this::options);
    a.option(
        v,
        "dim",
        t(
            "Show other panels dimmed",
            "Mostrar outros quadros escurecidos",
            "Atenuar otras viñetas"),
        false,
        () -> {
          paper.invalidate();
          options();
        });
    a.readingOptions(
        v,
        () -> {
          wake();
          pages.panels(guided, rtl());
          if (ready && guided) {
            boxes = Panels.detect(paper.leaf.pic, rtl());
            which = boxes.isEmpty() ? -1 : 0;
            update();
          }
          paper.reset(false);
          options();
        });
    a.btn(
        v,
        t("Reset appearance", "Restaurar aparência", "Restablecer apariencia"),
        false,
        () -> {
          p.edit().remove("bg").remove("brightness").remove("contrast").remove("fit").apply();
          appearance();
          paper.reset(false);
          options();
        });
    a.btn(
        v,
        t("Mark as read and finish", "Marcar como lida e concluir", "Marcar como leído y terminar"),
        true,
        () -> {
          a.dismiss();
          complete();
        });
    a.dialog(t("Reading", "Leitura", "Lectura"), v);
  }

  void navigator() {
    if (!ready) return;
    LinearLayout v = a.stack();
    a.desc(v, t("Page", "Página", "Página") + "  " + number(page));
    LinearLayout strip = a.row();
    HorizontalScrollView holder = new HorizontalScrollView(a);
    holder.setHorizontalScrollBarEnabled(false);
    holder.addView(strip);
    a.put(v, holder);
    pages.noThumbs();
    int count = known() ? total : pages.count, first = Math.max(0, page - 6), last = Math.min(count, page + 13);
    for (int n = first; n < last; n++) {
      final int position = n;
      LinearLayout card = a.stack();
      card.setGravity(Gravity.CENTER);
      a.pad(card, 4, 6);
      card.setBackground(a.shape(position == page ? LIME : RAISED, 8, 0));
      ImageView im = new ImageView(a);
      a.add(card, im, 69, 100, 0);
      a.add(card, a.tx("" + (n + 1), 13, n == page ? BLACK : INK, true), -2, -2, 0);
      card.setContentDescription("Página " + (n + 1));
      a.action(
          card,
          () -> {
            a.dismiss();
            jump(position, 0);
          });
      a.add(strip, card, -2, -2, 0);
      a.space(strip, 6);
      Pages.Leaf leaf = pages.at(position);
      if (leaf != null) im.setImageBitmap(leaf.pic);
      else if (pages.near(position)) pages.thumb(position, im::setImageBitmap);
    }
    final int shown = page - first;
    holder.post(() -> holder.scrollTo(Math.max(0, shown - 2) * dp(83), 0));
    a.space(v, 12);
    String range = known() ? "1 – " + total : "Número da página";
    EditText e = a.field(range, "");
    e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    e.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
    a.put(v, e);
    Runnable go =
        () -> {
          try {
            int dest = Integer.parseInt(e.getText().toString());
            if (dest < 1 || known() && dest > total || dest > 10000) throw new Exception();
            a.dismiss();
            jump(dest - 1, 0);
          } catch (Exception ex) {
            e.setError(range);
          }
        };
    e.setOnEditorActionListener(
        (x, id, event) -> {
          go.run();
          return true;
        });
    a.btn(v, t("Go", "Ir para a página", "Ir"), true, go);
    a.dialog(t("Page navigator", "Páginas", "Páginas"), v);
  }

  void bookmarks() {
    if (!ready) return;
    LinearLayout d = a.stack();
    String key = book.key("marks");
    JSONObject data;
    try {
      data = new JSONObject(p.getString(key, "{}"));
    } catch (Exception e) {
      data = new JSONObject();
    }
    final JSONObject marks = data;
    String here = page + ":" + which;
    a.btn(
        d,
        marks.has(here)
            ? t("Edit note", "Editar nota", "Editar nota")
            : t("Bookmark this position", "Marcar posição", "Marcar posición"),
        true,
        () ->
            a.ask(
                t("Note", "Anotação", "Nota"),
                t("Optional", "Opcional", "Opcional"),
                marks.optString(here),
                false,
                v -> {
                  try {
                    marks.put(here, v);
                    p.edit().putString(key, marks.toString()).apply();
                    bookmarks();
                  } catch (Exception ignore) {
                  }
                }));
    ArrayList<String> ids = new ArrayList<>();
    Iterator<String> itr = marks.keys();
    while (itr.hasNext()) {
      String id = itr.next();
      if (id.matches("[0-9]{1,5}:-?[0-9]{1,3}")) ids.add(id);
    }
    Collections.sort(ids, ArchiveIndex::order);
    for (String id : ids) {
      int n = Integer.parseInt(id.split(":")[0]), panel = Integer.parseInt(id.split(":")[1]);
      LinearLayout r = a.row();
      a.space(d, 8);
      TextView v =
          a.button(
              (n + 1) + (panel < 0 ? "" : " · " + (panel + 1)) + "  " + marks.optString(id),
              false,
              () -> {
                a.dismiss();
                if (panel >= 0) {
                  guided = true;
                  p.edit().putBoolean("guided", true).apply();
                  pages.panels(true, rtl());
                }
                if (n == page) {
                  boxes = guided ? Panels.detect(paper.leaf.pic, rtl()) : boxes;
                  which = panel < boxes.size() ? panel : -1;
                  paper.travel();
                  update();
                } else jump(n, panel);
              });
      a.add(r, v, 0, -2, 1);
      a.space(r, 6);
      a.add(
          r,
          a.button(
              "×",
              false,
              () -> {
                marks.remove(id);
                p.edit().putString(key, marks.toString()).apply();
                bookmarks();
              }),
          48,
          48,
          0);
      a.put(d, r);
    }
    a.dialog(t("Bookmarks", "Marcadores", "Marcadores"), d);
  }

  boolean key(int k, int repeats) {
    if (k == KeyEvent.KEYCODE_MENU) {
      bars(!controls);
      return true;
    }
    int dir = 0;
    if (k == KeyEvent.KEYCODE_VOLUME_DOWN && p.getBoolean("vol", false)
        || k == KeyEvent.KEYCODE_PAGE_DOWN
        || k == KeyEvent.KEYCODE_SPACE) dir = 1;
    if (k == KeyEvent.KEYCODE_VOLUME_UP && p.getBoolean("vol", false)
        || k == KeyEvent.KEYCODE_PAGE_UP) dir = -1;
    if (k == KeyEvent.KEYCODE_DPAD_RIGHT) dir = rtl() ? -1 : 1;
    if (k == KeyEvent.KEYCODE_DPAD_LEFT) dir = rtl() ? 1 : -1;
    if (k == KeyEvent.KEYCODE_PLUS || k == KeyEvent.KEYCODE_EQUALS || k == KeyEvent.KEYCODE_MINUS) {
      paper.zoom(
          k == KeyEvent.KEYCODE_MINUS ? .75f : 1.33f,
          paper.getWidth() / 2f,
          paper.getHeight() / 2f);
      return true;
    }
    if (dir != 0) {
      if (repeats == 0) step(dir);
      return true;
    }
    return false;
  }

  /** The page itself: where it is, how near, and how it goes from one to the next. */
  final class Paper extends View {
    final Paint ink = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    Pages.Leaf leaf, other; // other: the one coming in.
    float z = 1, cx, cy, slide, downX, downY, oldX, oldY, base = 1;
    boolean pinching, moved, multi;
    final GestureDetector gestures;
    final ScaleGestureDetector scale;
    private final RectF pageRect = new RectF(), sideRect = new RectF(), focus = new RectF();

    // A movement under way: the page sliding, or going from one panel to another.
    private long since;
    private int length;
    private float slideFrom, slideTo;
    private float[] viewFrom, viewTo;
    private Runnable after;

    // Part of the page by its full size, when seen from near.
    Bitmap patch;
    private final RectF patchAt = new RectF();
    private final Runnable sharpen = this::sharpen;

    Paper() {
      super(a);
      setClickable(true);
      setContentDescription("Página da HQ");
      scale =
          new ScaleGestureDetector(
              a,
              new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                public boolean onScaleBegin(ScaleGestureDetector s) {
                  hurry();
                  pinching = true;
                  multi = true;
                  slide = 0;
                  return true;
                }

                public boolean onScale(ScaleGestureDetector s) {
                  zoom(s.getScaleFactor(), s.getFocusX(), s.getFocusY());
                  return true;
                }

                public void onScaleEnd(ScaleGestureDetector s) {
                  pinching = false;
                }
              });
      gestures =
          new GestureDetector(
              a,
              new GestureDetector.SimpleOnGestureListener() {
                public boolean onDown(MotionEvent e) {
                  return true;
                }

                public boolean onSingleTapUp(MotionEvent e) {
                  // The sides turn at once. Only the middle waits to see if it is a double tap.
                  if (stopped || multi || moved || z > base * 1.03f) return true;
                  int side = side(e);
                  if (side != 0) step(side);
                  return true;
                }

                public boolean onSingleTapConfirmed(MotionEvent e) {
                  if (stopped || multi || moved) return true;
                  int side = side(e);
                  if (side == 0) bars(!controls);
                  else if (z > base * 1.03f) step(side);
                  return true;
                }

                public boolean onDoubleTap(MotionEvent e) {
                  if (leaf == null) return false;
                  if (z > base * 1.03f) back();
                  else if (side(e) == 0) zoom(2.1f, e.getX(), e.getY());
                  else return onSingleTapUp(e); // Two quick turns.
                  return true;
                }
              });
    }

    /** -1, 1: a side of the screen that turns the page. 0: the middle. */
    private int side(MotionEvent e) {
      if (!ready || p.getInt("turn", 0) == 1) return 0;
      float n = e.getX() / getWidth();
      return n < .25f ? (rtl() ? 1 : -1) : n > .75f ? (rtl() ? -1 : 1) : 0;
    }

    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
      hurry();
      reset(false);
    }

    /** Where a page goes when it first shows: how near, and the middle of it. */
    private float[] place(Bitmap pic, int panel, boolean back) {
      int w = getWidth(), h = getHeight();
      float pw = pic.getWidth(), ph = pic.getHeight(), z = Math.min(w / pw, h / ph), cx = w / 2f, cy = h / 2f;
      if (guided && panel >= 0 && panel < boxes.size()) {
        RectF r = boxes.get(panel);
        z = Math.min(w / (pw * r.width()), h / (ph * r.height()));
        cx += (.5f - r.centerX()) * pw * z;
        cy += (.5f - r.centerY()) * ph * z;
      } else if (!guided) {
        int mode = p.getInt("fit", 0);
        if (mode == 1) z = w / pw;
        if (mode == 2) z = Math.max(w / pw, h / ph);
        if (ph * z > h + 1) cy = back ? h - ph * z / 2 : ph * z / 2;
        if (pw * z > w + 1) cx = back != rtl() ? w - pw * z / 2 : pw * z / 2;
      }
      return new float[] {z, cx, cy};
    }

    void reset(boolean back) {
      if (leaf == null || getWidth() == 0 || getHeight() == 0) return;
      stay();
      float[] v = place(leaf.pic, which, back);
      z = base = v[0];
      cx = v[1];
      cy = v[2];
      slide = 0;
      patch = null;
      invalidate();
    }

    // ---- Movements ---------------------------------------------------------------

    private void stay() {
      after = null;
      viewFrom = viewTo = null;
      other = null;
    }

    /** Whatever is on its way arrives now. */
    void hurry() {
      Runnable r = after;
      if (r == null) return;
      if (viewTo != null) view(viewTo);
      stay();
      slide = 0;
      invalidate();
      r.run();
    }

    private void go(int ms, Runnable then) {
      since = SystemClock.uptimeMillis();
      length = ms;
      after = then;
      invalidate();
    }

    /** The next page pushes this one out. way 1: forward. */
    void bring(Pages.Leaf next, int way, Runnable then) {
      hurry();
      int sign = way * (rtl() ? -1 : 1);
      if (slide != 0 && slide * sign > 0) slide = 0;
      slideFrom = slide;
      slideTo = -sign * getWidth();
      other = next;
      // A page already halfway in has less to go.
      go((int) (90 + 110 * Math.abs(slideTo - slideFrom) / Math.max(1, getWidth())), then);
    }

    /** From the panel on the screen to the one wanted now. */
    void travel() {
      hurry();
      if (leaf == null) return;
      if (!p.getBoolean("slide", true) || getWidth() == 0) {
        reset(false);
        return;
      }
      slide = 0;
      patch = null;
      float[] to = place(leaf.pic, which, false);
      viewFrom = new float[] {z, cx, cy};
      viewTo = to;
      base = to[0];
      slideFrom = slideTo = 0;
      go(190, () -> {});
    }

    /** The page as it was before the zoom. */
    void back() {
      travel();
    }

    private void view(float[] v) {
      z = v[0];
      cx = v[1];
      cy = v[2];
    }

    private boolean advance() {
      float t = Math.min(1, (SystemClock.uptimeMillis() - since) / (float) length), e = 1 - (1 - t) * (1 - t);
      slide = slideFrom + (slideTo - slideFrom) * e;
      if (viewTo != null)
        for (int i = 0; i < 3; i++) {
          float v = viewFrom[i] + (viewTo[i] - viewFrom[i]) * e;
          if (i == 0) z = v;
          else if (i == 1) cx = v;
          else cy = v;
        }
      return t < 1;
    }

    void zoom(float f, float x, float y) {
      if (leaf == null || base <= 0) return;
      hurry();
      float next = Math.min(Math.max(base * 5, 4), Math.max(base, z * f));
      if (next <= base + .00001f) {
        reset(false);
        return;
      }
      cx = x + (cx - x) * next / z;
      cy = y + (cy - y) * next / z;
      z = next;
      slide = 0;
      clamp();
      invalidate();
      calm();
    }

    void clamp() {
      float hw = leaf.pic.getWidth() * z / 2, hh = leaf.pic.getHeight() * z / 2;
      cx = 2 * hw <= getWidth() ? getWidth() / 2f : Math.max(getWidth() - hw, Math.min(hw, cx));
      cy = 2 * hh <= getHeight() ? getHeight() / 2f : Math.max(getHeight() - hh, Math.min(hh, cy));
    }

    // ---- Small letters -------------------------------------------------------------

    /** Once it stops moving, the part being looked at is read again by its full size. */
    private void calm() {
      removeCallbacks(sharpen);
      postDelayed(sharpen, 260);
    }

    private void sharpen() {
      if (stopped || leaf == null || pinching || after != null || z < 1.02f || waiting >= 0) return;
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z, x = cx - w / 2, y = cy - h / 2;
      float mx = getWidth() * .2f, my = getHeight() * .2f; // Some more around it, to drag a little.
      final RectF part =
          new RectF(
              Math.max(0, (-x - mx) / w),
              Math.max(0, (-y - my) / h),
              Math.min(1, (getWidth() - x + mx) / w),
              Math.min(1, (getHeight() - y + my) / h));
      if (part.width() <= 0 || part.height() <= 0) return;
      final int n = page;
      Rect r =
          new Rect(
              (int) (part.left * 10000),
              (int) (part.top * 10000),
              (int) Math.ceil(part.right * 10000),
              (int) Math.ceil(part.bottom * 10000));
      pages.sharpen(
          n,
          r,
          (int) (w * part.width()),
          b -> {
            if (stopped || page != n || leaf == null) return;
            patch = b;
            patchAt.set(r.left / 10000f, r.top / 10000f, r.right / 10000f, r.bottom / 10000f);
            invalidate();
          });
    }

    // ---- Drawing ---------------------------------------------------------------

    protected void onDraw(Canvas c) {
      if (leaf == null || leaf.pic.isRecycled()) return;
      boolean more = after != null && advance();
      float w = leaf.pic.getWidth() * z, h = leaf.pic.getHeight() * z;
      pageRect.set(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
      if (Math.abs(slide) < getWidth()) {
        c.save();
        c.translate(slide, 0);
        c.clipRect(0, 0, getWidth(), getHeight());
        if (guided && which >= 0 && which < boxes.size() && z <= base * 1.001f && viewTo == null) {
          RectF box = boxes.get(which);
          if (p.getBoolean("dim", false)) {
            ink.setAlpha(58);
            c.drawBitmap(leaf.pic, null, pageRect, ink);
            ink.setAlpha(255);
          }
          c.clipRect(
              pageRect.left + w * box.left,
              pageRect.top + h * box.top,
              pageRect.left + w * box.right,
              pageRect.top + h * box.bottom);
        }
        c.drawBitmap(leaf.pic, null, pageRect, ink);
        if (patch != null && z > 1) {
          focus.set(
              pageRect.left + w * patchAt.left,
              pageRect.top + h * patchAt.top,
              pageRect.left + w * patchAt.right,
              pageRect.top + h * patchAt.bottom);
          c.drawBitmap(patch, null, focus, ink);
        }
        c.restore();
      }
      if (slide != 0 && !guided) {
        int way = (slide < 0 ? 1 : -1) * (rtl() ? -1 : 1);
        Pages.Leaf side = other != null ? other : pages.at(page + way);
        if (side != null && !side.pic.isRecycled()) {
          float[] v = place(side.pic, -1, way < 0);
          float sw = side.pic.getWidth() * v[0] / 2, sh = side.pic.getHeight() * v[0] / 2;
          float x = slide + (slide < 0 ? getWidth() : -getWidth());
          sideRect.set(x + v[1] - sw, v[2] - sh, x + v[1] + sw, v[2] + sh);
          c.save();
          c.clipRect(x, 0, x + getWidth(), getHeight());
          c.drawBitmap(side.pic, null, sideRect, ink);
          c.restore();
        }
      }
      if (more) postInvalidateOnAnimation();
      else if (after != null) {
        final Runnable mine = after;
        post(
            () -> {
              if (after == mine) hurry();
            });
      }
    }

    // ---- Touch -------------------------------------------------------------------

    public boolean onTouchEvent(MotionEvent e) {
      wake();
      int act = e.getActionMasked();
      if (act == MotionEvent.ACTION_DOWN) {
        hurry();
        downX = oldX = e.getX();
        downY = oldY = e.getY();
        moved = false;
        multi = false;
        slide = 0;
        banner.setVisibility(View.GONE);
      }
      if (e.getPointerCount() > 1) multi = true;
      scale.onTouchEvent(e);
      gestures.onTouchEvent(e);
      if (multi || pinching || leaf == null || !ready || waiting >= 0 || after != null) {
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) calm();
        return true;
      }
      float x = e.getX(), y = e.getY(), dx = x - downX, dy = y - downY;
      boolean pan = z > base * 1.02f, turns = p.getInt("turn", 0) != 2;
      if (act == MotionEvent.ACTION_MOVE) {
        if (!moved && Math.max(Math.abs(dx), Math.abs(dy)) < dp(7)) return true;
        moved = true;
        boolean large = leaf.pic.getHeight() * z > getHeight() + 1 || leaf.pic.getWidth() * z > getWidth() + 1;
        if (pan || !guided && large) {
          float before = cx;
          cx += x - oldX;
          cy += y - oldY;
          clamp();
          if (!pan && Math.abs(dx) > Math.abs(dy) && turns) slide += x - oldX - (cx - before);
        } else if (Math.abs(dx) > Math.abs(dy) && turns) slide = guided ? dx * .3f : dx;
        oldX = x;
        oldY = y;
        invalidate();
      }
      if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
        float amount = guided ? dx : slide;
        if (!moved && Math.abs(dx) > dp(12) && !pan) amount = dx;
        boolean turn =
            act == MotionEvent.ACTION_UP
                && !pan
                && Math.abs(dx) > Math.abs(dy) * 1.1f
                && turns
                && (Math.abs(amount) > getWidth() * .15f
                    || Math.abs(amount) > dp(28) && e.getEventTime() - e.getDownTime() < 340);
        if (pan) calm();
        if (turn) step((amount < 0 ? 1 : -1) * (rtl() ? -1 : 1));
        // Not enough to turn, or nothing there to turn to yet: the page goes back to its place.
        if (after == null && slide != 0) {
          slideFrom = slide;
          slideTo = 0;
          go(120, () -> {});
        }
      }
      return true;
    }
  }
}
