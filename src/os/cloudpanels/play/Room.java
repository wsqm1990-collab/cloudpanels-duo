package os.cloudpanels.play;

import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.io.InputStream;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** The games room: what he was playing, and then each console in its place, under its own light, with its games on a shelf below it. */
final class Room extends ScrollView {
  /** The most that a shelf of the room has: the others are one touch away. */
  private static final int MOST = 14;
  private static final Machine[] ORDER = {Machine.SNES, Machine.MD, Machine.GBA, Machine.MAME};

  private final Arcade a;
  private final Kit k;
  private final boolean land;
  private final LinearLayout top, ends;
  private final List<Band> bands = new ArrayList<>();
  private String above = "", below = "";

  Room(Arcade a) {
    super(a);
    this.a = a;
    k = a.k;
    land = k.land();
    setVerticalScrollBarEnabled(false);
    setVerticalFadingEdgeEnabled(false);
    LinearLayout l = k.col();
    top = k.col();
    k.put(l, top);
    for (Machine m : ORDER) {
      Band b = new Band(m);
      bands.add(b);
      k.put(l, b);
    }
    ends = k.pad(k.col(), side(), 6, side(), 26);
    k.put(l, ends);
    addView(l, new LayoutParams(-1, -2));
  }

  private int side() {
    return k.width() < 420 ? 14 : 24;
  }

  /** How the light of each one is. */
  static int light(Machine m) {
    switch (m) {
      case SNES: return 0xffa795f2;
      case MD: return 0xff3b7bff;
      case GBA: return 0xff7d86ff;
      default: return 0xffff5ab0;
    }
  }

  /** When it came to the world, and what it was. */
  static String born(Machine m) {
    switch (m) {
      case SNES: return "1990   ·   16 bits";
      case MD: return "1988   ·   16 bits";
      case GBA: return "2001   ·   32 bits";
      default: return "MAME";
    }
  }

  static String many(int n) {
    return n == 0 ? T.s("No games yet") : n == 1 ? T.s("1 game") : T.s("{0} games", n);
  }

  /** What there is now. Only what is new is made again. */
  void set(List<Game> all, View[] first, String sign) {
    if (!sign.equals(above)) {
      above = sign;
      top.removeAllViews();
      boolean any = false;
      for (View v : first)
        if (v != null) {
          k.gap(top, any ? 12 : 6);
          int s = k.dp(side());
          LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-1, v instanceof Again ? k.dp(land ? 190 : 236) : -2);
          at.setMargins(s, 0, s, 0);
          top.addView(v, at);
          any = true;
        }
      k.gap(top, any ? 14 : 0);
    }
    for (Band b : bands) {
      List<Game> l = new ArrayList<>();
      for (Game g : all) if (g.machine == b.m) l.add(g);
      b.set(l);
    }
    int loved = 0;
    for (Game g : all) if (g.loved) loved++;
    String s = loved + "/" + all.size();
    if (s.equals(below)) return;
    below = s;
    ends.removeAllViews();
    if (all.isEmpty()) return;
    LinearLayout r = k.row();
    if (loved > 0) {
      k.add(r, k.fit(k.button(T.s("Favorites") + "   " + loved, "heart", Kit.SECOND, () -> a.shelf(Arcade.LOVED))), 0, 50, 1);
      k.gap(r, 12);
    }
    k.add(r, k.fit(k.button(T.s("All the games") + "   " + all.size(), "grid", Kit.SECOND, () -> a.shelf(Arcade.EVERY))), 0, 50, 1);
    k.put(ends, r);
  }

  // ---- A console, and its games -----------------------------------------------------------------------------------

  private final class Band extends LinearLayout {
    final Machine m;
    private final TextView many;
    private final FrameLayout under;
    private LinearLayout shelf;
    private String sign = "";
    private TextView go;

    Band(Machine m) {
      super(a);
      this.m = m;
      setOrientation(land ? HORIZONTAL : VERTICAL);
      many = k.text("", 14, 0xffaebccb);
      FrameLayout f = new FrameLayout(a);
      f.addView(new Light(a, m, land), new FrameLayout.LayoutParams(-1, -1));
      LinearLayout t = k.pad(k.col(), side(), land ? 14 : 38, 0, 0);
      head(t, m, many, land ? 23 : 29);
      go = k.button("", Kit.SECOND, () -> {});
      if (!land) {
        k.gap(t, 15);
        k.add(t, go, -2, 44);
      }
      f.addView(t, new FrameLayout.LayoutParams(land ? -1 : Math.round(k.dp(k.width()) * .46f), -2));
      f.setContentDescription(m.title());
      k.act(f, () -> a.shelf(m.id));
      k.add(this, f, land ? 440 : -1, land ? 236 : 256);
      under = new FrameLayout(a);
      k.add(this, under, land ? 0 : -1, -2, land ? 1 : 0);
      if (land) setGravity(Gravity.CENTER_VERTICAL);
      else k.gap(this, 20);
    }

    void set(List<Game> l) {
      StringBuilder s = new StringBuilder().append(l.size());
      List<Game> some = first(l);
      for (Game g : some) s.append('/').append(g.id).append(g.title).append(g.loved).append(g.gone);
      if (s.toString().equals(sign)) return;
      sign = s.toString();
      many.setText(many(l.size()));
      go.setText(l.isEmpty() ? T.s("Add games") : T.s("See all"));
      go.setContentDescription(go.getText() + ", " + m.title());
      k.act(go, l.isEmpty() ? a::more : () -> a.shelf(m.id));
      under.removeAllViews();
      if (l.isEmpty()) {
        shelf = null;
        TextView t = k.text(how(m), 14.5f, 0xffa3b2c2);
        k.pad(t, land ? 6 : side(), 4, side(), 10);
        under.addView(t, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER_VERTICAL));
        return;
      }
      if (shelf == null) shelf = k.row();
      if (shelf.getParent() != null) ((ViewGroup) shelf.getParent()).removeView(shelf);
      HorizontalScrollView h = new HorizontalScrollView(a);
      h.setHorizontalScrollBarEnabled(false);
      h.setHorizontalFadingEdgeEnabled(false);
      h.setOverScrollMode(OVER_SCROLL_NEVER);
      h.setFillViewport(true);
      int pad = k.dp(side()), room = k.dp(k.width() - (land ? 440 : 0)) - pad - (land ? 0 : pad), wide = k.dp(148), fill = (room + wide - 1) / wide, rest = l.size() - some.size();
      // A shelf goes from one side to the other, also with one game on it; and when there are more, the last one that shows is cut, for people to see it.
      int n = Math.max(some.size() + (rest > 0 ? 1 : 0), fill);
      if (some.size() + (rest > 0 ? 1 : 0) <= room / wide) {
        n = room / wide;
        wide = room / n;
      }
      while (shelf.getChildCount() > n) {
        a.places.remove(shelf.getChildAt(n));
        shelf.removeViewAt(n);
      }
      for (int i = 0; i < n; i++) {
        Place p = i < shelf.getChildCount() ? (Place) shelf.getChildAt(i) : new Place(a);
        if (p.getParent() == null) shelf.addView(p);
        p.setLayoutParams(new LinearLayout.LayoutParams(wide, -2));
        if (rest > 0 && i == some.size()) p.rest(rest, light(m), () -> a.shelf(m.id));
        else p.set(i < some.size() ? some.get(i) : null, i == 0, i == n - 1, light(m));
      }
      shelf.setPadding(land ? 0 : pad, 0, pad, 0);
      shelf.setGravity(Gravity.TOP);
      h.addView(shelf, new HorizontalScrollView.LayoutParams(-2, -2));
      under.addView(h, new FrameLayout.LayoutParams(-1, -2));
    }
  }

  /** The last ones that he played, the favourites, and then all the others. */
  static List<Game> first(List<Game> l) {
    List<Game> o = new ArrayList<>(l);
    Collections.sort(o, (x, y) -> {
      if (x.played != y.played && (x.played > 0 || y.played > 0)) return Long.compare(y.played, x.played);
      return x.loved == y.loved ? 0 : x.loved ? -1 : 1;
    });
    return o.size() > MOST ? new ArrayList<>(o.subList(0, MOST - 1)) : o;
  }

  /** What a game of this console looks like in a folder, and how it comes here. */
  static String how(Machine m) {
    return m == Machine.MAME
        ? T.s("A game of the arcades is a .zip with a short name, such as sf2.zip. The name has to stay as it is: it tells which machine it was. Put them on the memory card, or bring them from your MEGA.")
        : T.s("It plays files that end in {0}, also inside a .zip, a .7z or a .rar. Put them on the memory card, send them from the phone or bring them from your MEGA.", m.endings());
  }

  /** The words on the place of a console. */
  void head(LinearLayout t, Machine m, TextView many, int size) {
    TextView e = k.strong(Kit.spaced(born(m)), 12, Skin.light(light(m), .28f));
    k.put(t, e);
    k.gap(t, land ? 4 : 8);
    k.put(t, k.title(m.title(), size));
    k.gap(t, land ? 4 : 7);
    k.put(t, many);
  }

  /** The console itself, on its table, with the light that turns on when it comes to the screen. */
  static final class Light extends View {
    private static final Handler main = new Handler(Looper.getMainLooper());
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect from = new Rect();
    private final RectF to = new RectF();
    private Bitmap b;
    private long since;

    Light(Arcade a, Machine m, boolean land) {
      super(a);
      String name = "retro/palco-" + m.id + (land ? "-deitado" : "") + ".webp";
      a.games.disk.execute(() -> {
        try (InputStream in = a.getAssets().open(name)) {
          Bitmap o = BitmapFactory.decodeStream(in);
          main.post(() -> {
            b = o;
            since = AnimationTime.now();
            invalidate();
          });
        } catch (java.io.IOException | OutOfMemoryError e) {
          android.util.Log.w("duo", "palco", e);
        }
      });
    }

    protected void onDraw(Canvas c) {
      if (b == null) return;
      float on = Math.min(1, (AnimationTime.now() - since) / 420f);
      // The right side is where the console is: that one is never cut.
      float k = Math.max((float) getWidth() / b.getWidth(), (float) getHeight() / b.getHeight()), w = b.getWidth() * k, h = b.getHeight() * k;
      from.set(0, 0, b.getWidth(), b.getHeight());
      to.set(getWidth() - w, getHeight() - h, getWidth(), getHeight());
      p.setAlpha(Math.round(255 * on));
      c.drawBitmap(b, from, to, p);
      if (on < 1) postInvalidateOnAnimation();
    }
  }

  private static final class AnimationTime {
    static long now() {
      return android.view.animation.AnimationUtils.currentAnimationTimeMillis();
    }
  }

  // ---- The last game --------------------------------------------------------------------------------------------------

  /** The last game, on the screen of its console where it stopped, with its colours all around. */
  final class Again extends FrameLayout {
    Again(Game g) {
      super(a);
      File shot = new File(g.folder(a), "auto.jpg"), f = shot.isFile() ? shot : g.cover(a).isFile() ? g.cover(a) : null;
      Glow glow = new Glow(g.machine.color);
      addView(glow, new LayoutParams(-1, -1));
      LinearLayout r = k.pad(k.row(), 0, 0, 20, 0);
      addView(r, new LayoutParams(-1, -1));
      ImageView tv = new ImageView(a);
      int high = land ? 190 : 236;
      k.add(r, tv, Math.min(k.width() * 47 / 100, Math.round(high * 1.12f)), -1);
      tv.setScaleType(ImageView.ScaleType.FIT_CENTER);
      k.gap(r, 16);
      a.games.disk.execute(() -> {
        Bitmap game = f == null ? null : BitmapFactory.decodeFile(f.getPath()), t = game == null ? null : Bitmap.createScaledBitmap(game, 7, 5, true);
        Bitmap mini = Scenery.seen(a.getAssets(), g.machine, game, g.title, Ink.impact(a));
        a.main.post(() -> {
          tv.setImageBitmap(mini);
          glow.set(t);
        });
      });
      LinearLayout copy = k.pad(k.col(), 0, 20);
      TextView label = k.strong(T.s("KEEP PLAYING"), 11.5f, Ink.ONLIME);
      k.pad(label, 9, 6);
      label.setBackground(Ink.box(k.density, Ink.LIME, 6, 0));
      k.add(copy, label, -2, -2);
      k.gap(copy, 12);
      k.put(copy, k.most(k.title(g.title, land ? 21 : 23), 2));
      k.gap(copy, 6);
      k.put(copy, k.one(k.text(g.machine.title() + (g.seconds >= 60 ? "   ·   " + Arcade.time(g.seconds) : ""), 13.5f, 0xffd3dce6)));
      k.push(copy);
      k.add(copy, k.middle(T.s("Continue"), "play", Kit.MAIN, () -> a.launch(g, false)), -1, 50);
      k.add(r, copy, 0, -1, 1);
      View press = new View(a);
      press.setBackground(Ink.touch(k.density, 0, 20, 0));
      addView(press, 1, new LayoutParams(-1, -1));
      k.act(press, () -> a.launch(g, false));
      k.hold(press, () -> a.about(g));
      press.setContentDescription(g.title);
    }
  }

  /** A picture so far out of focus that only its colours are left. */
  private final class Glow extends View {
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private Bitmap b;

    Glow(int color) {
      super(a);
      setBackground(Ink.box(k.density, Ink.mix(color, 0xff0d1520, .7f), 20, 0xff2c3b4e));
    }

    void set(Bitmap t) {
      b = t;
      invalidate();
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
}
