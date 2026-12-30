package os.cloudpanels.play;

import android.graphics.*;
import android.os.Process;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.brisa.Print;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** All the drawings that a button may have, by what they are for; his own first. */
final class Catalog {
  interface Choice {
    void sign(String s);
  }

  private static final int ACROSS = 5, WIDE = 84;
  /** The ones that are not a drawing: its letters, and to bring one of his. */
  private static final String BRING = "+";
  private final Stage s;
  private final Kit k;
  private final Layout.Key b;
  private final Choice then;
  private final List<Object> rows = new ArrayList<>();
  private final Map<String, Integer> starts = new LinkedHashMap<>();
  private Kit.Sheet sheet;
  private ExecutorService work;

  /** For button b of what is on the screen now. */
  Catalog(Stage s, Layout.Key b, Choice then) {
    this.s = s;
    this.b = b;
    this.then = then;
    k = s.k;
  }

  void open() {
    work = Executors.newSingleThreadExecutor(r -> new Thread(() -> {
      Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT + 4);
      r.run();
    }, "catalogo"));
    sheet = k.sheet(T.s("What does {0} do?", real(s, b))).wide(620);
    sheet.say(T.s("Choose its drawing. Then drag it to where you want it."));
    HorizontalScrollView along = new HorizontalScrollView(s);
    along.setHorizontalScrollBarEnabled(false);
    LinearLayout chips = k.row();
    along.addView(chips);
    fill();
    for (Map.Entry<String, Integer> e : starts.entrySet()) {
      if (chips.getChildCount() > 0) k.gap(chips, 8);
      k.add(chips, k.chip(e.getKey(), false, () -> sheet.to(e.getValue())), -2, 42);
    }
    k.put(sheet.body, along);
    k.gap(sheet.body, 4);
    sheet.rows(rows::size, this::row);
    sheet.onClose = work::shutdownNow;
    sheet.show();
  }

  private void fill() {
    rows.clear();
    starts.clear();
    List<String> his = new ArrayList<>();
    his.add(Dress.LETTERS);
    his.add(BRING);
    his.addAll(Sticker.all(s));
    group(T.s("Mine"), his);
    for (Map.Entry<String, List<String>> g : Meaning.GROUPS.entrySet()) group(g.getKey(), g.getValue());
  }

  private void group(String name, List<String> l) {
    starts.put(name, rows.size());
    rows.add(name);
    for (int i = 0; i < l.size(); i += ACROSS) rows.add(l.subList(i, Math.min(l.size(), i + ACROSS)));
  }

  private View row(int i, View old) {
    Object what = rows.get(i);
    if (what instanceof String) {
      TextView t = old instanceof TextView ? (TextView) old : k.pad(k.strong("", 14, Ink.LIME), 2, 14, 0, 8);
      t.setText((String) what);
      return t;
    }
    LinearLayout r = old instanceof LinearLayout ? (LinearLayout) old : null;
    if (r == null) {
      r = k.pad(k.row(), 0, 0, 0, 8);
      for (int n = 0; n < ACROSS; n++) k.add(r, new Cell(), 0, WIDE + 34, 1);
    }
    List<?> l = (List<?>) what;
    for (int n = 0; n < ACROSS; n++) ((Cell) r.getChildAt(n)).show(n < l.size() ? (String) l.get(n) : null);
    return r;
  }

  /** The buttons of the console that it presses, as they are written on them. */
  static String real(Stage s, Layout.Key b) {
    if (b.combo != null) return b.combo.told(s.m, s.six);
    if (b.deed != null) return Plan.told(s.m, b.deed.plain() || s.plan == null ? s.six : s.plan.six, b.deed);
    return b.name;
  }

  // ---- One of them ------------------------------------------------------------------------------------------------

  /** Painted away from the screen: some of these are large pictures, and the list has to run under the finger. */
  private final Map<String, Bitmap> ready = Collections.synchronizedMap(new HashMap<>());

  private final class Cell extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private String sign;
    private String[] name = {};

    Cell() {
      super(s);
      k.act(this, () -> {
        if (sign == null) return;
        if (sign.equals(BRING)) {
          sheet.close();
          bring();
          return;
        }
        sheet.close();
        then.sign(sign);
      });
      k.hold(this, () -> {
        if (sign != null && sign.startsWith(Dress.OWN)) drop(sign);
      });
    }

    void show(String now) {
      sign = now;
      name = new String[0];
      setClickable(now != null);
      setFocusable(now != null);
      setContentDescription(now == null ? null : words(now));
      setImportantForAccessibility(now == null ? IMPORTANT_FOR_ACCESSIBILITY_NO : IMPORTANT_FOR_ACCESSIBILITY_YES);
      invalidate();
    }

    protected void drawableStateChanged() {
      super.drawableStateChanged();
      invalidate();
    }

    protected void onDraw(Canvas c) {
      if (sign == null) return;
      float u = k.density, x = getWidth() / 2f, y = (WIDE / 2f + 2) * u;
      boolean on = isPressed() || isFocused();
      Bitmap o = ready.get(sign);
      if (o != null) {
        float g = on ? 1.08f : 1, side = o.getWidth() * g / 2;
        c.drawBitmap(o, null, new RectF(x - side, y - side, x + side, y + side), p);
      } else if (!ready.containsKey(sign)) make(sign);
      p.setTypeface(k.medium);
      p.setTextSize(12.5f * u);
      p.setColor(on ? Ink.LIME : 0xffd3dce6);
      p.setTextAlign(Paint.Align.CENTER);
      if (name.length == 0) name = lines(words(sign), getWidth() - 4 * u);
      for (int i = 0; i < name.length; i++) c.drawText(name[i], x, (WIDE + 14 + 14.5f * i) * u, p);
    }

    /** In one line, or in two. */
    private String[] lines(String t, float room) {
      int cut = t.indexOf(' ');
      if (p.measureText(t) <= room || cut < 0) return new String[] {t};
      return new String[] {t.substring(0, cut), t.substring(cut + 1)};
    }

    private void make(String which) {
      ready.put(which, null);
      if (work.isShutdown()) return;
      work.execute(() -> {
        int side = Math.round((WIDE - 6) * k.density);
        Bitmap o = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        int color = s.plan != null && s.free ? s.plan.color : Plan.PLAIN;
        new Glass(color).round(new Canvas(o), side / 2f, side / 2f, side - 4, which.equals(Dress.LETTERS) || which.equals(BRING) ? "" : which, which.equals(BRING) ? "+" : b.name.isEmpty() ? real(s, b) : b.name, "", which.equals(BRING), false, k.semi);
        ready.put(which, o);
        postInvalidate();
      });
    }
  }

  private String words(String sign) {
    if (sign.equals(Dress.LETTERS)) return T.s("Only the letter");
    if (sign.equals(BRING)) return T.s("A drawing of mine");
    return sign.startsWith(Dress.OWN) ? T.s("Mine~2") : Meaning.of(sign);
  }

  // ---- His own ------------------------------------------------------------------------------------------------------

  /** From where it comes. */
  private void bring() {
    Kit.Sheet a = k.sheet(T.s("A drawing of mine"));
    a.say(T.s("The paper around it is cut out, and it gets a white edge, as a sticker."));
    a.go(T.s("One that I made in Draw"), "brush", Kit.MAIN, this::gallery);
    a.go(T.s("A picture of the tablet"), "image", Kit.SECOND, () -> s.picture(Dress.id(b)));
    a.go(T.s("Cancel"), null, Kit.GHOST, this::open);
    a.show();
  }

  private void drop(String sign) {
    k.confirm(T.s("Delete this drawing?"), T.s("The buttons that have it go back to their letters."), T.s("Delete"), Kit.DANGER, () -> {
      Signs.file(Sticker.folder(s), sign).delete();
      Signs.forget(sign);
      ready.remove(sign);
      s.arrange();
      fill();
      if (sheet.on()) sheet.again();
    });
  }

  /** What he drew in the other part of the app. */
  private void gallery() {
    Kit.Sheet a = k.sheet(T.s("One that I made in Draw")).wide(620);
    TextView wait = a.say(T.s("One moment…"));
    a.show();
    ExecutorService io = Executors.newSingleThreadExecutor(r -> new Thread(r, "desenhos"));
    a.onClose = io::shutdown;
    io.execute(() -> {
      List<File> l = Print.all(s);
      s.runOnUiThread(() -> {
        if (!a.on()) return;
        wait.setText(l.isEmpty() ? T.s("There is no drawing yet. Make one in Draw, with nothing around it, and come back.") : T.s("Tap the one that goes on the button."));
        if (l.isEmpty()) {
          a.go(T.s("Draw"), "brush", Kit.MAIN, () -> s.startActivity(new android.content.Intent().setClassName(s, "os.cloudpanels.brisa.Gallery")));
          a.fit();
          return;
        }
        int across = 4;
        a.rows((l.size() + across - 1) / across, (i, old) -> {
          LinearLayout r = old instanceof LinearLayout ? (LinearLayout) old : null;
          if (r == null) {
            r = k.pad(k.row(), 0, 0, 0, 10);
            for (int n = 0; n < across; n++) {
              if (n > 0) k.gap(r, 10);
              k.add(r, new Sheet(io, a), 0, 128, 1);
            }
          }
          for (int n = 0; n < across; n++) ((Sheet) r.getChildAt(2 * n)).show(i * across + n < l.size() ? l.get(i * across + n) : null);
          return r;
        });
        a.fit();
      });
    });
  }

  /** One of his drawings, small, on the paper of the list. */
  private final class Sheet extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final ExecutorService io;
    private File f;
    private Bitmap b;

    Sheet(ExecutorService io, Kit.Sheet from) {
      super(s);
      this.io = io;
      setBackground(Ink.touch(k.density, 0xffe9e4d8, 12, 0));
      k.act(this, () -> {
        if (b == null) return;
        Bitmap it = b;
        from.close();
        s.stick(Dress.id(Catalog.this.b), it);
      });
    }

    void show(File now) {
      f = now;
      b = null;
      setVisibility(now == null ? INVISIBLE : VISIBLE);
      invalidate();
      if (now == null || io.isShutdown()) return;
      setContentDescription(T.s("Drawing"));
      io.execute(() -> {
        if (f != now) return;
        Bitmap o = Print.small(now);
        post(() -> {
          if (f != now) return;
          b = o;
          invalidate();
        });
      });
    }

    protected void onDraw(Canvas c) {
      if (b == null) return;
      float in = 6 * k.density, w = getWidth() - 2 * in, h = getHeight() - 2 * in, z = Math.min(w / b.getWidth(), h / b.getHeight()), x = (getWidth() - b.getWidth() * z) / 2, y = (getHeight() - b.getHeight() * z) / 2;
      c.drawBitmap(b, null, new RectF(x, y, x + b.getWidth() * z, y + b.getHeight() * z), p);
    }
  }
}
