package os.cloudpanels.reader;

import static os.cloudpanels.reader.Home.*;

import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import org.json.*;

final class Reader {
  final Home a;
  final Book book;
  final SharedPreferences p;
  FrameLayout frame;
  final Paper paper;
  final LinearLayout top, bottom;
  final TextView loading, pageLabel, guide;
  final SeekBar progress;
  volatile boolean stopped;
  boolean resuming, ready, busy, guided, controls, interaction, displayedLast;
  volatile int ticket;
  int page, total, which = -1, queued = -1, priorPage = -1;
  Bitmap ahead, prior;
  ArrayList<RectF> boxes = new ArrayList<>();
  final Runnable sleep =
      () -> {
        if (!stopped) frame.setKeepScreenOn(false);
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
    frame.addView(loading, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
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
    progress.setOnSeekBarChangeListener(
        new SeekBar.OnSeekBarChangeListener() {
          public void onStartTrackingTouch(SeekBar s) {
            interaction = true;
          }

          public void onProgressChanged(SeekBar s, int n, boolean byUser) {
            if (byUser) pageLabel.setText((n + 1) + " / " + total);
          }

          public void onStopTrackingTouch(SeekBar s) {
            interaction = false;
            load(s.getProgress(), 0);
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
    bars(false);
    appearance();
  }

  void open(boolean resume) {
    resuming = resume;
    if (!a.list.isEmpty()) p.edit().putString(book.key("collection"), a.list).apply();
    else if (a.tab == 0 && !a.active(book)) p.edit().remove(book.key("collection")).apply();
    wake();
    int pos = p.getInt(book.key("page"), 0);
    if (resuming) pos = Math.max(0, p.getInt("ultimaPagina", pos + 1) - 1);
    load(pos, guided ? p.getInt(book.key("panel"), 0) : 0);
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
  }

  void update() {
    progress.setEnabled(ready);
    progress.setMax(Math.max(0, total - 1));
    progress.setProgress(page);
    pageLabel.setText((page + 1) + " / " + total);
    guide.setText(
        guided
            ? (which >= 0 ? (which + 1) + " / " + boxes.size() : t("Whole", "Inteira", "Entera"))
            : t("Panels", "Quadros", "Viñetas"));
    guide.setTextColor(guided ? BLACK : INK);
    guide.setBackground(a.shape(guided ? LIME : RAISED, 12, 0));
  }

  void remember() {
    if (!ready || stopped || page >= total) return;
    SharedPreferences.Editor e = p.edit();
    a.recordLast(e, book, page, total);
    e.putInt(book.key("page"), page)
        .putInt(book.key("total"), total)
        .putInt(book.key("panel"), guided ? which : 0)
        .putLong(book.key("time"), System.currentTimeMillis())
        .apply();
  }

  void stop() {
    stopped = true;
    ticket++;
    frame.setKeepScreenOn(false);
    a.handler.removeCallbacks(sleep);
    a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (!a.work.isShutdown()) a.work.execute(book::release);
    ahead = null;
    prior = null;
    paper.pic = null;
  }

  void load(int index, int panel) {
    if (stopped) return;
    wake();
    int token = ++ticket;
    busy = true;
    boolean backwards = index < page;
    Bitmap hit = index == queued ? ahead : index == priorPage ? prior : null;
    if (hit != null) {
      deliver(index, panel, hit, backwards);
      return;
    }
    loading.setText(t("Loading…", "Carregando…", "Cargando…"));
    loading.setVisibility(View.VISIBLE);
    loading.setOnClickListener(null);
    int size = p.getBoolean("eco", false) ? 1000 : 1730;
    a.work.execute(
        () -> {
          if (stopped || token != ticket) return;
          try {
            if (book.remote != null)
              book.monitor =
                  new Book.Monitor() {
                    public boolean stopped() {
                      return stopped || ticket != token;
                    }

                    public void progress(int percent) {
                      a.main(
                          () -> {
                            if (!stopped && token == ticket)
                              loading.setText(
                                  "Preparando "
                                      + book.ext.toUpperCase(Locale.US)
                                      + "  ·  "
                                      + percent
                                      + "%");
                          });
                    }
                  };
            book.load(a);
            int count = book.count();
            int n = bound(index, 0, count - 1);
            Bitmap bm = book.image(a, n, size);
            a.main(
                () -> {
                  if (stopped || token != ticket) return;
                  total = count;
                  deliver(n, panel, bm, backwards);
                });
          } catch (Throwable e) {
            a.main(
                () -> {
                  if (stopped || token != ticket) return;
                  busy = false;
                  if (resuming && !ready) {
                    String reason = "Não foi possível retomar a HQ. Confira o arquivo.";
                    if ("space".equals(e.getMessage())) reason = "Falta espaço para uma cópia temporária.";
                    else if ("bigfile".equals(e.getMessage())) reason = "Máximo de 300 MB para CBR e 128 MB para PDF.";
                    else if (book.remote != null) reason = "Não foi possível retomar. " + MegaDesk.error(e);
                    a.leaveReader(reason);
                    return;
                  }
                  bars(true);
                  paper.slide = 0;
                  paper.invalidate();
                  loading.setText(
                      t(
                          "Could not open • Tap to retry",
                          "Não abriu • Toque para tentar",
                          "Error • Toca para reintentar"));
                  loading.setOnClickListener(x -> load(index, panel));
                  if ("space".equals(e.getMessage()))
                    a.toast("Falta espaço para uma cópia temporária.");
                  else if ("bigfile".equals(e.getMessage()))
                    a.toast("Máximo de 300 MB para CBR e 128 MB para PDF.");
                  else if (book.remote != null
                      && (e instanceof java.net.SocketException
                          || e instanceof javax.net.ssl.SSLException
                          || e instanceof java.net.UnknownHostException
                          || e instanceof java.net.SocketTimeoutException
                          || String.valueOf(e.getMessage()).startsWith("http")
                          || String.valueOf(e.getMessage()).startsWith("mega")))
                    a.toast(MegaDesk.error(e));
                  else
                    a.toast(
                        book.ext.matches("rar|cbr")
                            ? t(
                                "Use non-solid RAR 4 or CBZ.",
                                "Use RAR 4 não sólido, RAR 5 sem compressão ou CBZ.",
                                "Usa RAR 4 no sólido o CBZ.")
                            : t(
                                "Check format and page size.",
                                "Confira o formato e o tamanho da página.",
                                "Comprueba formato y tamaño."));
                });
          }
        });
  }

  void deliver(int n, int panel, Bitmap bm, boolean backwards) {
    if (stopped) return;
    if (ready && n != page) {
      prior = paper.pic;
      priorPage = page;
    }
    page = n;
    ready = true;
    busy = false;
    loading.setVisibility(View.GONE);
    paper.pic = bm;
    paper.slide = 0;
    boxes.clear();
    if (guided) boxes = Panels.detect(bm, rtl());
    which = !guided || boxes.isEmpty() || panel < 0 ? -1 : Math.min(panel, boxes.size() - 1);
    paper.reset(backwards);
    update();
    remember();
    if (page + 1 == total && !displayedLast) {
      displayedLast = true;
      a.toast(
          t(
              "Last page · advance to finish",
              "Última página · avance para concluir",
              "Última página · avanza para terminar"));
    }
    if (page + 1 < total && !p.getBoolean("eco", false) && book.remote == null) {
      int next = page + 1, tag = ticket;
      if (priorPage == next) {
        ahead = prior;
        queued = next;
        return;
      }
      ahead = null;
      queued = -1;
      a.work.execute(
          () -> {
            if (stopped || tag != ticket) return;
            try {
              Bitmap bmp = book.image(a, next, 1730);
              a.main(
                  () -> {
                    if (!stopped && tag == ticket) {
                      ahead = bmp;
                      queued = next;
                    }
                  });
            } catch (Throwable ignore) {
            }
          });
    } else {
      queued = -1;
      ahead = null;
    }
  }

  void step(int delta) {
    if (!ready || busy || interaction) return;
    wake();
    paper.slide = 0;
    if (guided && !boxes.isEmpty()) {
      if (delta > 0 && which >= 0) {
        which++;
        if (which == boxes.size()) which = -1;
        paper.reset(false);
        remember();
        update();
        return;
      }
      if (delta < 0 && (which > 0 || which == -1)) {
        which = which < 0 ? boxes.size() - 1 : which - 1;
        paper.reset(false);
        remember();
        update();
        return;
      }
    }
    int next = page + delta;
    if (next < 0) {
      paper.reset(false);
      return;
    }
    if (next >= total) {
      complete();
      return;
    }
    load(next, delta < 0 ? -1 : 0);
  }

  void complete() {
    if (!ready) return;
    a.clearLast(book.id);
    p.edit().putBoolean(book.key("done"), true).putBoolean(book.key("later"), false).apply();
    if (a.desk != null) {
      Book nextCloud = a.desk.following(book);
      if (nextCloud != null) a.start(nextCloud);
      else a.leaveReader();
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
    guided = !guided;
    p.edit().putBoolean("guided", guided).apply();
    boxes.clear();
    if (guided) boxes = Panels.detect(paper.pic, rtl());
    which = boxes.isEmpty() ? -1 : 0;
    paper.reset(false);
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
          if (ready && guided) {
            boxes = Panels.detect(paper.pic, rtl());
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
    a.desc(v, t("Page", "Página", "Página") + "  " + (page + 1) + " / " + total);
    LinearLayout strip = a.row();
    HorizontalScrollView holder = new HorizontalScrollView(a);
    holder.addView(strip);
    a.put(v, holder);
    int first = Math.max(0, page - 2);
    for (int n = first; n < Math.min(total, first + 5); n++) {
      final int position = n;
      LinearLayout card = a.stack();
      card.setGravity(Gravity.CENTER);
      a.pad(card, 4, 6);
      card.setBackground(a.shape(position == page ? LIME : RAISED, 8, 0));
      ImageView im = new ImageView(a);
      a.add(card, im, 69, 100, 0);
      a.add(card, a.tx("" + (n + 1), 13, n == page ? BLACK : INK, true), -2, -2, 0);
      a.action(
          card,
          () -> {
            a.dismiss();
            load(position, 0);
          });
      a.add(strip, card, -2, -2, 0);
      a.space(strip, 6);
      if (position == page) im.setImageBitmap(paper.pic);
      else if (book.remote == null)
        a.covers.execute(
            () -> {
              try {
                if (stopped) return;
                Bitmap thumb = book.image(a, position, 150);
                a.main(() -> im.setImageBitmap(thumb));
              } catch (Throwable ignore) {
              }
            });
    }
    a.space(v, 12);
    EditText e = a.field("1 – " + total, "");
    e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
    a.put(v, e);
    a.btn(
        v,
        t("Go", "Ir para a página", "Ir"),
        true,
        () -> {
          try {
            int dest = Integer.parseInt(e.getText().toString());
            if (dest < 1 || dest > total) throw new Exception();
            a.dismiss();
            load(dest - 1, 0);
          } catch (Exception ex) {
            e.setError("1 – " + total);
          }
        });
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
                }
                load(n, panel);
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

  final class Paper extends View {
    final Paint ink =
        new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    Bitmap pic;
    float z = 1, cx, cy, slide, downX, downY, oldX, oldY, base = 1;
    boolean pinching, moved, multi;
    final GestureDetector gestures;
    final ScaleGestureDetector scale;

    Paper() {
      super(a);
      setClickable(true);
      scale =
          new ScaleGestureDetector(
              a,
              new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                public boolean onScaleBegin(ScaleGestureDetector s) {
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

                public boolean onSingleTapConfirmed(MotionEvent e) {
                  if (stopped || multi || moved) return true;
                  float n = e.getX() / getWidth();
                  int sign = rtl() ? -1 : 1;
                  if (ready && p.getInt("turn", 0) != 1 && n < .25f) step(-sign);
                  else if (ready && p.getInt("turn", 0) != 1 && n > .75f) step(sign);
                  else bars(!controls);
                  return true;
                }

                public boolean onDoubleTap(MotionEvent e) {
                  if (pic == null) return false;
                  if (z > base * 1.03f) reset(false);
                  else zoom(2.1f, e.getX(), e.getY());
                  return true;
                }
              });
    }

    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
      reset(false);
    }

    void reset(boolean back) {
      int w = getWidth(), h = getHeight();
      if (pic == null || w == 0 || h == 0) return;
      float pw = pic.getWidth(), ph = pic.getHeight(), fit = Math.min(w / pw, h / ph);
      z = base = fit;
      cx = w / 2f;
      cy = h / 2f;
      slide = 0;
      if (guided && which >= 0 && which < boxes.size()) {
        RectF r = boxes.get(which);
        z = base = Math.min(w / (pw * r.width()), h / (ph * r.height()));
        cx += (.5f - r.centerX()) * pw * z;
        cy += (.5f - r.centerY()) * ph * z;
      } else {
        int mode = p.getInt("fit", 0);
        if (mode == 1) z = base = w / pw;
        if (mode == 2) z = base = Math.max(w / pw, h / ph);
        if (ph * z > h) cy = back ? h - ph * z / 2 : ph * z / 2;
        if (pw * z > w) cx = back != rtl() ? w - pw * z / 2 : pw * z / 2;
      }
      invalidate();
    }

    void zoom(float f, float x, float y) {
      if (pic == null || base <= 0) return;
      float next = Math.min(Math.max(base * 5, 5), Math.max(base, z * f));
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
    }

    void clamp() {
      float hw = pic.getWidth() * z / 2, hh = pic.getHeight() * z / 2;
      cx = 2 * hw <= getWidth() ? getWidth() / 2f : Math.max(getWidth() - hw, Math.min(hw, cx));
      cy = 2 * hh <= getHeight() ? getHeight() / 2f : Math.max(getHeight() - hh, Math.min(hh, cy));
    }

    protected void onDraw(Canvas c) {
      if (pic == null || pic.isRecycled()) return;
      float w = pic.getWidth() * z, h = pic.getHeight() * z;
      c.save();
      c.translate(slide, 0);
      c.clipRect(0, 0, getWidth(), getHeight());
      RectF pageRect = new RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2);
      if (guided && which >= 0 && which < boxes.size() && z <= base * 1.001f) {
        RectF focus = boxes.get(which);
        if (p.getBoolean("dim", false)) {
          ink.setAlpha(58);
          c.drawBitmap(pic, null, pageRect, ink);
          ink.setAlpha(255);
        }
        c.clipRect(
            pageRect.left + w * focus.left,
            pageRect.top + h * focus.top,
            pageRect.left + w * focus.right,
            pageRect.top + h * focus.bottom);
      }
      c.drawBitmap(pic, null, pageRect, ink);
      c.restore();
      if (slide != 0 && !guided) {
        int neighbor = page + (slide < 0 ? 1 : -1) * (rtl() ? -1 : 1);
        Bitmap other = neighbor == priorPage ? prior : neighbor == queued ? ahead : null;
        if (other != null) {
          float fit =
              Math.min(
                  getWidth() / (float) other.getWidth(), getHeight() / (float) other.getHeight());
          float ow = other.getWidth() * fit, oh = other.getHeight() * fit;
          float x = slide + (slide < 0 ? getWidth() : -getWidth()) + (getWidth() - ow) / 2,
              y = (getHeight() - oh) / 2;
          c.drawBitmap(other, null, new RectF(x, y, x + ow, y + oh), ink);
        }
      }
    }

    public boolean onTouchEvent(MotionEvent e) {
      wake();
      int act = e.getActionMasked();
      if (act == MotionEvent.ACTION_DOWN) {
        downX = oldX = e.getX();
        downY = oldY = e.getY();
        moved = false;
        multi = false;
        slide = 0;
      }
      if (e.getPointerCount() > 1) multi = true;
      scale.onTouchEvent(e);
      gestures.onTouchEvent(e);
      if (multi || pinching || pic == null || !ready || busy) return true;
      float x = e.getX(), y = e.getY(), dx = x - downX, dy = y - downY;
      boolean pan = z > base * 1.02f;
      if (act == MotionEvent.ACTION_MOVE) {
        if (!moved && Math.max(Math.abs(dx), Math.abs(dy)) < dp(7)) return true;
        moved = true;
        if (pan
            || (!guided
                && (pic.getHeight() * z > getHeight() + 1
                    || pic.getWidth() * z > getWidth() + 1))) {
          float before = cx;
          cx += x - oldX;
          cy += y - oldY;
          clamp();
          if (!pan && Math.abs(dx) > Math.abs(dy) && p.getInt("turn", 0) != 2)
            slide += x - oldX - (cx - before);
        } else if (Math.abs(dx) > Math.abs(dy) && p.getInt("turn", 0) != 2) slide = dx;
        oldX = x;
        oldY = y;
        invalidate();
      }
      if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
        float amount = slide;
        if (!moved && Math.abs(dx) > dp(12) && !pan) amount = dx;
        slide = 0;
        invalidate();
        if (act == MotionEvent.ACTION_UP
            && !pan
            && Math.abs(dx) > Math.abs(dy) * 1.1f
            && p.getInt("turn", 0) != 2
            && (Math.abs(amount) > getWidth() * .15f
                || (Math.abs(amount) > dp(28) && e.getEventTime() - e.getDownTime() < 340))) {
          step((amount < 0 ? 1 : -1) * (rtl() ? -1 : 1));
        }
      }
      return true;
    }
  }
}
