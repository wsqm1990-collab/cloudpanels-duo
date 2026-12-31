package os.cloudpanels.play;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import java.util.List;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** Where the control by sliding of a game is chosen, piece by piece, and tried without the game hearing it. */
final class Tuner {
  private final Stage s;
  private final Kit k;
  private final Slide.Kind q;
  private final Slide d;
  private final Runnable forget;
  private final Stand stand;
  private final LinearLayout below;

  /** d: what he is choosing; it changes here, and it is kept elsewhere. forget: null when there is nothing kept. */
  Tuner(Stage s, Slide.Kind q, LinearLayout to, Slide d, Runnable forget) {
    this.s = s;
    this.q = q;
    this.d = d;
    this.forget = forget;
    k = s.k;
    k.put(to, k.text(T.s("Hold a button and slide without letting go: another one goes down with it. Back in the middle, only the second one comes up."), 14, Ink.MUTED));
    k.gap(to, 10);
    stand = k.add(to, new Stand(), Kit.FILL, 214);
    below = k.put(to, k.col());
    fill();
  }

  // ---- What there is to choose --------------------------------------------------------------------------------------------

  private interface Bit {
    void is(int bit);
  }

  private void changed() {
    fill();
    stand.renew();
  }

  private void fill() {
    below.removeAllViews();
    LinearLayout c = part(T.s("Stays down: {0}", q.name(d.base)), d.base, d.does, x -> d.does = x);
    knobs(c, d.base, 0, false, bit -> d.hold(bit));
    c = part(d.up == 0 ? T.s("Slide up") : T.s("Slide up: {0}", q.told(d.base, d.up)), d.up, d.above, x -> d.above = x);
    knobs(c, d.up, d.base, true, bit -> d.up = bit);
    c = part(d.left == 0 ? T.s("Slide left") : T.s("Slide left: {0}", q.told(d.base, d.left)), d.left, d.aside, x -> d.aside = x);
    knobs(c, d.left, d.base, true, bit -> d.left = bit);
    if (d.up != d.left) {
      k.gap(below, 10);
      k.put(below, k.button(T.s("Swap: what is above goes to the left"), "swap", Kit.SECOND, () -> {
        d.swap();
        changed();
      }));
    }
    c = Menu.part(k, below, T.s("Shortcut"));
    k.setting(c, null, T.s("One button that presses two"), d.one == 0 ? T.s("The two go down together, from the first instant.") : T.s("{0} is on the screen, near the right thumb.", q.name(d.one) + " + " + q.name(d.two)), k.flip(T.s("One button that presses two"), d.one != 0, yes -> {
      d.couple(q, yes);
      changed();
    }));
    if (d.one != 0) {
      k.gap(c, 12);
      knobs(c, d.one, 0, false, bit -> d.couple(bit, d.two));
      k.gap(c, 8);
      knobs(c, d.two, 0, false, bit -> d.couple(d.one, bit));
    }
    c = Menu.part(k, below, T.s("Sensitivity"));
    k.put(c, s.choices(new String[] {T.s("Low~3"), T.s("Normal"), T.s("High~3")}, d.sense, n -> {
      d.sense = n;
      changed();
    }));
    k.gap(c, 9);
    // An inch of the screen has so many points; whoever made it says how many of them there are.
    float mm = Swipe.in(stand.wide(), d.sense, k.density) / Math.max(60, s.getResources().getDisplayMetrics().ydpi) * 25.4f;
    k.put(c, k.text(T.s("The thumb slides about {0} mm for the other button to go down.", Math.round(mm)), 13.5f, Ink.MUTED));
    if (s.feel.there()) {
      k.setting(c, null, T.s("Vibrate when it changes"), T.s("A short tap each time the thumb gets to another button."), k.flip(T.s("Vibrate when it changes"), d.shakes, yes -> {
        d.shakes = yes;
        if (yes) s.feel.slid();
      }));
    }
    if (forget == null) return;
    k.gap(below, 18);
    k.put(below, k.button(T.s("Restore the default of this game"), "again", Kit.SECOND, forget));
  }

  /** bit: the button that it is about, and what he says that it does. 0: none. */
  private LinearLayout part(String name, int bit, String does, Kit.Said then) {
    k.gap(below, 8);
    LinearLayout r = k.row();
    k.add(r, k.one(k.strong(name, 14, Ink.LIME)), 0, -2, 1);
    if (bit != 0) {
      TextView t = k.button(does.isEmpty() ? T.s("What does it do?") : does, "edit", Kit.GHOST, () -> name(q.name(bit), does, then));
      t.setTextSize(13);
      t.setTextColor(Ink.MUTED);
      t.setMinHeight(k.dp(38));
      k.pad(t, 10, 0);
      k.add(r, t, -2, -2);
    }
    k.put(below, r);
    k.gap(below, bit != 0 ? 2 : 8);
    LinearLayout c = k.card();
    k.pad(c, 14, 13);
    return k.put(below, c);
  }

  /** What it does in this game, for who wants to write it. */
  private void name(String button, String now, Kit.Said then) {
    Kit.Sheet a = k.ask(T.s("What does {0} do?", button), T.s("For instance: Accelerate"), now, T.s("Save"), x -> {
      then.it(Slide.cut(x));
      changed();
    });
    if (now.isEmpty()) return;
    a.go(T.s("Take the name away"), "close", Kit.SECOND, () -> {
      then.it("");
      changed();
    });
    a.fit();
  }

  /** The buttons of this console, side by side. but: one that is not there. none: also the choice of nothing. */
  private void knobs(LinearLayout c, int on, int but, boolean none, Bit then) {
    LinearLayout r = k.row();
    if (none) k.add(r, knob(T.s("Nothing~3"), on == 0, () -> then.is(0)), 0, 50, 1.4f);
    for (Machine.Knob b : q.knobs()) {
      int bit = 1 << b.bit;
      if (bit == but) continue;
      if (r.getChildCount() > 0) k.gap(r, 7);
      k.add(r, knob(b.name, on == bit, () -> then.is(bit)), 0, 50, 1);
    }
    k.put(c, r);
  }

  private TextView knob(String name, boolean on, Runnable r) {
    TextView v = k.fit(k.strong(name, name.length() > 2 ? 13.5f : 18, on ? Ink.ONLIME : Ink.TEXT));
    v.setGravity(Gravity.CENTER);
    k.pad(v, 4, 0);
    v.setBackground(on ? Ink.touch(k.density, Ink.LIME, 11, 0) : Ink.touch(k.density, Ink.RAISED, 11, 0xff38465a));
    v.setSelected(on);
    k.act(v, () -> {
      if (on) return;
      r.run();
      changed();
    });
    return v;
  }

  // ---- To try it -------------------------------------------------------------------------------------------------------------

  /** The button and the two others, as they will be under the thumb: it shows by itself how it is done, until he touches it. */
  private final class Stand extends View {
    private final Swipe swipe = new Swipe();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Skin skin = Skin.of(s.p.getString("material", "noite"));
    private Bitmap up, down, pair;
    private Guide guide;
    /** Of the button, and of the short cut. */
    private float x, y, size, px, py;
    /** His own finger is here. */
    private boolean his;
    private long since = SystemClock.uptimeMillis();
    private String said = "";

    Stand() {
      super(s);
      setBackground(Ink.box(k.density, 0xff0a111b, 14, 0xff2c394b));
      setContentDescription(T.s("Place to try it"));
    }

    /** How wide the real one is for the thumb, so that here the thumb goes as far as there. */
    float wide() {
      Layout.Key b = s.pad.layout == null ? null : s.pad.layout.alone(d.base);
      return b == null ? 78 * k.density : Pad.wide(b) * k.density;
    }

    void renew() {
      up = down = pair = null;
      guide = null;
      swipe.drop();
      his = false;
      since = SystemClock.uptimeMillis();
      invalidate();
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      super.onSizeChanged(w, h, ow, oh);
      renew();
    }

    private void make() {
      float u = k.density;
      size = Math.max(66 * u, Math.min(86 * u, wide()));
      x = getWidth() - 88 * u;
      y = getHeight() - 74 * u;
      List<Machine.Knob> all = q.knobs();
      Machine.Knob[] face = q.m.face(q.six);
      int order = -1;
      for (int i = 0; i < face.length; i++) if (1 << face[i].bit == d.base) order = i;
      int color = order < 0 ? skin.combo(0) : skin.key(q.m, order, face.length);
      up = one(size, color, q.name(d.base), false);
      down = one(size, color, q.name(d.base), true);
      if (d.one != 0) pair = one(62 * u, skin.combo(0), q.name(d.one) + "+" + q.name(d.two), false);
      px = 56 * u;
      py = getHeight() - 50 * u;
      guide = new Guide(d, q, new String[] {d.does, d.above, d.aside}, null, x, y, size, size, getWidth(), getHeight(), u, k.semi, k.medium);
    }

    private Bitmap one(float wide, int color, String name, boolean pressed) {
      int side = Math.round(wide + 2 * Skin.GLOW * k.density) + 4;
      Bitmap b = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(b);
      if (pressed) skin.halo(c, side / 2f, side / 2f, wide, wide, Skin.GLOW * k.density);
      skin.round(c, side / 2f, side / 2f, wide, color, name, k.semi, pressed);
      return b;
    }

    /** Where the thumb of the one who shows is, and how much it is seen; and it goes through the same as a real one. */
    private float[] show() {
      float in = Swipe.in(wide(), d.sense, k.density), far = in * 1.45f, t = SystemClock.uptimeMillis() - since;
      int[] ways = d.up != 0 && d.left != 0 ? new int[] {Swipe.UP, Swipe.LEFT} : d.up != 0 ? new int[] {Swipe.UP} : d.left != 0 ? new int[] {Swipe.LEFT} : new int[0];
      final int come = 450, rest = 800, go = 280, stay = 1100, end = 350, none = 650;
      int all = come + rest + ways.length * (2 * go + stay + rest) + end + none;
      if (t >= all) {
        since = SystemClock.uptimeMillis();
        t = 0;
      }
      float dx = 0, dy = 0, seen = 1;
      boolean on = t >= come && t < all - end - none;
      if (t < come) seen = t / come;
      else if (!on) seen = Math.max(0, 1 - (t - (all - end - none)) / end);
      float at = t - come - rest;
      for (int w : ways) {
        float n = at < 0 || at >= 2 * go + stay ? 0 : at < go ? ease(at / go) : at < go + stay ? 1 : 1 - ease((at - go - stay) / go);
        if (w == Swipe.UP) dy -= n * far;
        else dx -= n * far;
        at -= 2 * go + stay + rest;
      }
      if (!on) swipe.drop();
      else {
        if (!swipe.here(0)) {
          swipe.came(0);
          swipe.hold(0, x, y, wide(), d.sense, k.density);
        }
        swipe.moved(0, x + dx, y + dy, d.up != 0, d.left != 0);
      }
      return new float[] {x + dx, y + dy, seen, on ? 1 : 0};
    }

    private float ease(float t) {
      return t * t * (3 - 2 * t);
    }

    protected void onDraw(Canvas c) {
      if (getWidth() == 0) return;
      if (guide == null) make();
      float u = k.density;
      float[] thumb = his ? null : show();
      boolean both = swipe.paired(0), held = swipe.holds(0) && !both;
      int way = swipe.way(0);
      p.setAlpha(255);
      Bitmap b = held ? down : up;
      c.drawBitmap(b, x - b.getWidth() / 2f, y - b.getHeight() / 2f, p);
      guide.draw(c, held, way, p);
      if (pair != null) {
        c.drawBitmap(pair, px - pair.getWidth() / 2f, py - pair.getHeight() / 2f, p);
        if (both) {
          p.setStyle(Paint.Style.STROKE);
          p.setStrokeWidth(3 * u);
          p.setColor(Ink.LIME);
          c.drawCircle(px, py, 35 * u, p);
          p.setStyle(Paint.Style.FILL);
        }
      }
      // What the game would hear.
      String now = both ? q.name(d.one) + " + " + q.name(d.two) : !held ? "" : q.told(d.base, way == Swipe.UP ? d.up : way == Swipe.LEFT ? d.left : 0);
      p.setTextAlign(Paint.Align.LEFT);
      p.setTypeface(k.medium);
      p.setTextSize(13 * u);
      p.setColor(Ink.MUTED);
      c.drawText(T.s("In the game"), 20 * u, 34 * u, p);
      p.setTypeface(k.semi);
      p.setTextSize(33 * u);
      p.setColor(now.isEmpty() ? Ink.DIM : Ink.LIME);
      c.drawText(now.isEmpty() ? "–" : now, 20 * u, 72 * u, p);
      p.setTypeface(k.medium);
      p.setTextSize(13 * u);
      p.setColor(Ink.DIM);
      float from = pair == null ? 20 * u : px + 42 * u;
      words(c, T.s("Try it here: nothing goes to the game."), from, pair == null ? getHeight() - 38 * u : py - 4 * u, guide.box.left - from - 8 * u);
      if (thumb != null) {
        p.setColor(Skin.fade(0xffffffff, (thumb[3] > 0 ? .34f : .2f) * thumb[2]));
        c.drawCircle(thumb[0], thumb[1], 23 * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.4f * u);
        p.setColor(Skin.fade(0xffffffff, .8f * thumb[2]));
        c.drawCircle(thumb[0], thumb[1], 23 * u, p);
        p.setStyle(Paint.Style.FILL);
        if (getWindowToken() != null && isShown()) postInvalidateDelayed(33);
      } else if (!now.equals(said)) setContentDescription(T.s("In the game: {0}", said = now));
    }

    /** In as many lines as it takes. */
    private void words(Canvas c, String t, float x, float y, float wide) {
      while (!t.isEmpty()) {
        int n = p.breakText(t, true, Math.max(40 * k.density, wide), null), at = n >= t.length() ? n : t.lastIndexOf(' ', n);
        if (at <= 0) at = n;
        c.drawText(t, 0, at, x, y, p);
        t = t.substring(at).trim();
        y += 17 * k.density;
      }
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (guide == null) return false;
      float tx = e.getX(), ty = e.getY(), u = k.density;
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          boolean on = Math.hypot(tx - x, ty - y) < size * .75f, two = pair != null && Math.hypot(tx - px, ty - py) < 46 * u;
          if (!on && !two) return false; // The page goes up and down with the finger.
          getParent().requestDisallowInterceptTouchEvent(true);
          removeCallbacks(alone);
          his = true;
          swipe.drop();
          swipe.came(0);
          if (on) swipe.hold(0, tx, ty, wide(), d.sense, u);
          else swipe.pair(0);
          s.feel.down(two ? Feel.COMBO : Feel.FACE);
          break;
        case MotionEvent.ACTION_MOVE:
          if (swipe.moved(0, tx, ty, d.up != 0, d.left != 0) && swipe.way(0) != Swipe.NONE && d.shakes) s.feel.slid();
          break;
        default:
          swipe.drop();
          postDelayed(alone, 2600);
      }
      invalidate();
      return true;
    }

    /** He let go some time ago: it goes on showing. */
    private final Runnable alone = this::renew;
  }
}
