package os.cloudpanels.reader;

import android.content.*;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.security.SecureRandom;
import java.util.*;
import os.cloudpanels.cloude.*;

/** The lucky wheel: it picks the next saga, by chance, out of everything not read yet. */
final class Wheel {
  private static final long STILL = 7 * 86400000L;
  private static final int SLICES = 12;

  static final class Saga {
    String key, name;
    final List<Book> books = new ArrayList<>();
    int done, going;
    long last;
    Book next;
    /** 0 not started, 1 started and stopped, 2 being read, 3 finished. */
    int state;
  }

  private final Home a;
  private final Kit k;
  private final SecureRandom chance = new SecureRandom();
  private int kind;
  private String scope = "";

  Wheel(Home a) {
    this.a = a;
    k = a.k;
  }

  private static final java.util.regex.Pattern NUMBER = java.util.regex.Pattern.compile("(?i)^(?:(?:vol(?:ume)?|v|book|livro|tomo|season|temporada|parte?|arco?|ano|year|cap[ií]tulo|edi[cç][aã]o|n[ºo°])\\.?\\s*)?#?\\d+[a-z]?$|^\\d+\\s*[-–—.:)_].*");

  /** A saga is a folder with comics right inside. One outside any folder stands on its own. */
  static List<Saga> sagas(Home a) {
    Map<String, Saga> all = new LinkedHashMap<>();
    for (Book b : a.lib.all()) {
      if (b.sample) continue;
      String w = b.where == null ? "" : b.where;
      boolean alone = w.isEmpty() || w.indexOf(" / ") < 0;
      String key = alone ? "·" + b.id : w;
      Saga s = all.get(key);
      if (s == null) {
        all.put(key, s = new Saga());
        s.key = key;
        int end = w.lastIndexOf(" / "), up = end < 1 ? -1 : w.lastIndexOf(" / ", end - 1);
        String last = end < 0 ? w : w.substring(end + 3);
        // "Volume 2" says little without the folder that it is in.
        s.name = alone ? b.title : up >= 0 && NUMBER.matcher(last).matches() ? w.substring(up + 3, end) + " · " + last : last;
      }
      s.books.add(b);
    }
    long cut = System.currentTimeMillis() - STILL;
    for (Saga s : all.values()) {
      Book.sort(s.books);
      int at = -1;
      for (int i = 0; i < s.books.size(); i++) {
        Places.Place p = a.places.get(s.books.get(i).id);
        if (p.done) s.done++;
        else if (p.started()) s.going++;
        else continue;
        if (at < 0 || p.time >= s.last) {
          at = i;
          s.last = p.time;
        }
      }
      if (at >= 0 && !a.places.get(s.books.get(at).id).done) s.next = s.books.get(at);
      for (int i = at + 1; s.next == null && i < s.books.size(); i++) if (!a.has(s.books.get(i), "done")) s.next = s.books.get(i);
      for (int i = 0; s.next == null && i < s.books.size(); i++) if (!a.has(s.books.get(i), "done")) s.next = s.books.get(i);
      s.state = s.done == s.books.size() ? 3 : s.done + s.going == 0 ? 0 : s.last >= cut ? 2 : 1;
    }
    return new ArrayList<>(all.values());
  }

  private List<Saga> pool(List<Saga> all) {
    List<Saga> l = new ArrayList<>();
    for (Saga s : all) if ((s.state == 0 && kind != 2 || s.state == 1 && kind != 1) && (scope.isEmpty() || s.key.equals(scope) || s.key.startsWith(scope + " / "))) l.add(s);
    return l;
  }

  void open() {
    if (a.lib.all().size() <= Hall.FEW) {
      open(sagas(a));
      return;
    }
    k.toast(T.s("Getting the wheel ready…"));
    new Thread("roleta") {
      public void run() {
        Library.polite();
        final List<Saga> all = sagas(a);
        a.main(() -> open(all));
      }
    }.start();
  }

  private void open(List<Saga> all) {
    Kit.Sheet s = k.sheet(T.s("Wheel of fortune")).wide(560);
    s.say(T.s("A surprise: the wheel chooses your next saga among everything you have not read yet."));
    LinearLayout top = k.col();
    k.put(s.body, top);
    Disc disc = new Disc();
    int side = Math.min(k.width() - 90, k.land() ? 250 : 360);
    LinearLayout middle = k.col();
    middle.setGravity(Gravity.CENTER_HORIZONTAL);
    k.gap(middle, 12);
    k.add(middle, disc, side, side + 14);
    k.put(s.body, middle);
    LinearLayout under = k.col();
    k.put(s.body, under);
    chips(s, top, under, disc, all);
    s.show();
  }

  private void chips(Kit.Sheet s, LinearLayout top, LinearLayout under, Disc disc, List<Saga> all) {
    top.removeAllViews();
    top.addView(k.tabs(new String[] {T.s("All~3"), T.s("Not started"), T.s("Started and paused")}, null, kind, n -> {
      kind = n;
      chips(s, top, under, disc, all);
    }));
    // Folders with at least two sagas in the draw.
    TreeMap<String, Integer> scopes = new TreeMap<>(ArchiveIndex::order);
    for (Saga x : all)
      if (x.state < 2 && !x.key.startsWith("·"))
        for (int i = x.key.indexOf(" / "); i > 0; i = x.key.indexOf(" / ", i + 3)) {
          String f = x.key.substring(0, i);
          scopes.put(f, (scopes.containsKey(f) ? scopes.get(f) : 0) + 1);
        }
    List<String> names = new ArrayList<>();
    names.add(T.s("Whole library"));
    for (Map.Entry<String, Integer> e : scopes.entrySet()) if (e.getValue() > 1) names.add(e.getKey());
    if (names.size() > 1) {
      k.gap(top, 9);
      TextView v = k.select(T.s("Draw from: {0}", scope.isEmpty() ? names.get(0) : scope), () -> k.choose(T.s("Draw from"), names, Math.max(0, names.indexOf(scope)), n -> {
        scope = n == 0 ? "" : names.get(n);
        chips(s, top, under, disc, all);
      }));
      v.setMaxWidth(k.dp(480));
      k.add(top, v, -2, -2);
    }
    List<Saga> pool = pool(all);
    under.removeAllViews();
    k.gap(under, 8);
    TextView n = k.text(pool.isEmpty() ? T.s("No sagas for this choice. Try All, or another folder.") : pool.size() + (pool.size() == 1 ? T.s(" saga in the draw") : T.s(" sagas in the draw, any of them can come out")), 13.5f, Ink.MUTED);
    n.setGravity(Gravity.CENTER);
    k.put(under, n);
    k.gap(under, 12);
    TextView go = k.button(os.cloudpanels.cloude.T.s("Spin"), Kit.MAIN, () -> spin(s, under, disc, pool));
    go.setEnabled(!pool.isEmpty());
    k.put(under, go);
    k.gap(under, 8);
    TextView why = k.text(T.s("The sagas you finished and the ones you read in the last 7 days are left out."), 12.5f, Ink.DIM);
    why.setGravity(Gravity.CENTER);
    k.put(under, why);
    if (s.on()) s.fit();
  }

  private void spin(Kit.Sheet s, LinearLayout under, Disc disc, List<Saga> pool) {
    if (disc.spinning) return;
    SharedPreferences p = a.p;
    List<String> late = new ArrayList<>(Arrays.asList(p.getString("sorteadas", "").split("\n")));
    Set<String> out = new HashSet<>(late.subList(0, Math.max(0, Math.min(late.size(), Math.min(10, pool.size() - 8)))));
    List<Saga> l = new ArrayList<>();
    for (Saga x : pool) if (!out.contains(x.key)) l.add(x);
    if (l.isEmpty()) l = pool;
    Saga won = l.get(chance.nextInt(l.size()));
    late.remove(won.key);
    late.add(0, won.key);
    p.edit().putString("sorteadas", android.text.TextUtils.join("\n", late.subList(0, Math.min(12, late.size())))).apply();
    under.removeAllViews();
    k.gap(under, 14);
    TextView t = k.strong(T.s("Spinning…"), 16, Ink.MUTED);
    t.setGravity(Gravity.CENTER);
    k.put(under, t);
    disc.spin(chance.nextInt(SLICES), chance.nextFloat(), () -> {
      if (s.on()) won(s, under, disc, pool, won);
    });
  }

  private void won(Kit.Sheet s, LinearLayout under, Disc disc, List<Saga> pool, Saga x) {
    under.removeAllViews();
    k.gap(under, 12);
    LinearLayout c = k.pad(k.row(), 14, 14);
    c.setBackground(Ink.box(k.density, 0xff1f2d2b, 14, 0x66c5ef62));
    Tile t = new Tile(a, true);
    t.setClickable(false);
    t.show(x.next, "");
    k.add(c, t, 84, 126);
    k.gap(c, 16);
    LinearLayout copy = k.col();
    k.put(copy, k.strong(T.s("Your next saga"), 12.5f, Ink.LIME));
    k.gap(copy, 5);
    k.put(copy, k.most(k.title(x.name, 21), 3));
    k.gap(copy, 6);
    int n = x.books.size();
    k.put(copy, k.text(x.state == 0 ? T.s("Not started, {0}{1}", n, n == 1 ? T.s(" story") : T.s(" stories")) : T.s("{0} of {1} read", x.done, n), 13.5f, Ink.MUTED));
    k.gap(copy, 3);
    k.put(copy, k.most(k.text((x.state == 0 ? T.s("It starts with ") : T.s("Up next: ")) + x.next.title, 13.5f, Ink.MUTED), 2));
    k.add(c, copy, 0, -2, 1);
    k.put(under, c);
    k.gap(under, 11);
    LinearLayout r = k.row();
    k.add(r, k.button(T.s("Spin again"), Kit.SECOND, () -> spin(s, under, disc, pool)), 0, 48, 1);
    k.gap(r, 10);
    k.add(r, k.button(x.state == 0 ? T.s("Start reading") : T.s("Continue"), Kit.MAIN, () -> {
      s.close();
      a.start(x.next);
    }), 0, 48, 1.2f);
    k.put(under, r);
    s.fit();
  }

  /** The wheel itself: its slices hide what is under them. */
  private final class Disc extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float turn, from, to;
    private long since;
    boolean spinning;
    private Runnable then;

    Disc() {
      super(a);
      setContentDescription(T.s("Wheel"));
    }

    void spin(int slice, float inside, Runnable then) {
      this.then = then;
      spinning = true;
      from = turn % 360;
      // The slice stops under the hand at the top, never right on an edge.
      float size = 360f / SLICES;
      to = 360 * 6 - (slice + .18f + .64f * inside) * size;
      since = SystemClock.uptimeMillis();
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), u = k.density, cx = w / 2, cy = getHeight() - w / 2, ra = w / 2 - 6 * u;
      if (spinning) {
        float t = Math.min(1, (SystemClock.uptimeMillis() - since) / 3600f), e = 1 - (float) Math.pow(1 - t, 3.4);
        turn = from + (to - from) * e;
        if (t < 1) postInvalidateOnAnimation();
        else {
          spinning = false;
          post(then);
        }
      }
      c.save();
      c.rotate(turn, cx, cy);
      r.set(cx - ra, cy - ra, cx + ra, cy + ra);
      p.setStyle(Paint.Style.FILL);
      for (int i = 0; i < SLICES; i++) {
        p.setColor(i % 2 == 0 ? Ink.LIME : 0xff22324a);
        c.drawArc(r, -90 + i * 360f / SLICES, 360f / SLICES + .3f, true, p);
      }
      p.setTypeface(k.title);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTextSize(ra * .2f);
      for (int i = 0; i < SLICES; i++) {
        c.save();
        c.rotate((i + .5f) * 360f / SLICES, cx, cy);
        p.setColor(i % 2 == 0 ? 0xff2d3d12 : 0xff8fa8c8);
        c.drawText("?", cx, cy - ra * .7f, p);
        c.restore();
      }
      p.setTextAlign(Paint.Align.LEFT);
      c.restore();
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(5 * u);
      p.setColor(0xfff3f5f8);
      c.drawCircle(cx, cy, ra, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xfff3f5f8);
      c.drawCircle(cx, cy, ra * .17f, p);
      p.setColor(Ink.BG);
      c.drawCircle(cx, cy, ra * .1f, p);
      Path hand = new Path();
      hand.moveTo(cx - 13 * u, cy - ra - 7 * u);
      hand.lineTo(cx + 13 * u, cy - ra - 7 * u);
      hand.lineTo(cx, cy - ra + 19 * u);
      hand.close();
      p.setColor(Ink.WARM);
      c.drawPath(hand, p);
    }
  }
}
