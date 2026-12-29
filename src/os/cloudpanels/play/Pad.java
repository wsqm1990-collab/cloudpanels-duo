package os.cloudpanels.play;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/**
 * The console in the hands: its body, when the tablet is upright, and its buttons, over the picture when it is lying down. Each
 * finger holds what is under it; between two buttons it holds both, and from the cross it may slide off without letting go.
 */
final class Pad extends View {
  interface Ear {
    /** The buttons of the console that are down now, and the ones that he made, one bit each. */
    void held(int bits, int made);

    void act(int what, boolean down);
  }

  private final Kit k;
  private final Ear ear;
  private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF r = new RectF();
  /** What the fingers feel. Null: nothing. */
  Feel feel;
  Layout layout;
  Skin skin;
  private Bitmap body;
  private final Map<Layout.Key, Bitmap[]> pics = new IdentityHashMap<>();
  /** Up to where a button hears the finger, and where its edge begins and ends for who has only the touch to know it. 1 is where it ends for the eye. */
  private static final float HEARS = 1.24f, EDGE = 1.02f, WELL = .86f;
  /** What each finger holds: the cross, for as long as it is down; or whatever is under it. */
  private final Layout.Key[] owner = new Layout.Key[10];
  /** The fingers that are already past the edge, one bit each: it is felt once, on the way out. */
  private int out;
  /** Since when the cross is down, and when the thumb last went from one side of it to another. */
  private long leaning, leaned;
  private final Set<Layout.Key> down = Collections.newSetFromMap(new IdentityHashMap<Layout.Key, Boolean>());
  private int cross, bits, made;
  /** How much the buttons show, from 0 to 1, when they are over the picture. */
  private float strength = .62f;
  private boolean hidden;
  /** On a page that scrolls: the fingers that come down here are of the buttons. */
  boolean trial;
  /** The place of the picture, that the body leaves open. */
  private final RectF glass = new RectF();
  private boolean lit = true;
  String name = "CLOUDE  OS";
  /** Changing the places of the buttons: this one hears the fingers instead. */
  Bench bench;

  Pad(Kit k, Ear ear) {
    super(k.a);
    this.k = k;
    this.ear = ear;
  }

  void set(Layout l, Skin s, RectF glass, float strength) {
    boolean other = s != skin || !this.glass.equals(glass) || layout == null || layout.land != l.land;
    layout = l;
    skin = s;
    this.glass.set(glass);
    this.strength = strength;
    drop();
    if (other) body = null;
    release();
    invalidate();
    removeCallbacks(ahead);
    postDelayed(ahead, 700);
  }

  /** The buttons as they are when pressed, one at a time and before they are needed: the first press of each one is as quick as the others. */
  private final Runnable ahead = new Runnable() {
    public void run() {
      if (layout == null || getWidth() == 0) return;
      for (Layout.Key b : layout.keys) {
        if (!b.on) continue;
        if (b.kind != Layout.CROSS) {
          Bitmap[] two = pics.get(b);
          if (two != null && two[1] != null) continue;
          picture(b, true);
        } else {
          int i = 1;
          while (i < 11 && ((WAYS >> i & 1) == 0 || crossed(b, i, false) != null)) i++;
          if (i == 11) continue;
          crossed(b, i, true);
        }
        postDelayed(this, 40);
        return;
      }
    }
  };
  /** The eight sides to where the cross may lean, one bit each: up 1, down 2, left 4, right 8, and the ones between two. */
  private static final int WAYS = 1 << 1 | 1 << 2 | 1 << 4 | 1 << 8 | 1 << 5 | 1 << 6 | 1 << 9 | 1 << 10;

  /** The pictures are made again: something changed its size or its colour. */
  void drop() {
    pics.clear();
  }

  void strength(float v) {
    strength = v;
    invalidate();
  }

  /** While a controller is in use, there is nothing over the picture. */
  void hide(boolean yes) {
    if (hidden == yes) return;
    hidden = yes;
    invalidate();
  }

  boolean hidden() {
    return hidden;
  }

  void lamp(boolean on) {
    if (lit == on) return;
    lit = on;
    if (body != null) invalidate();
  }

  // ---- What is seen ----------------------------------------------------------------------------------------

  private float u() {
    return k.density;
  }

  RectF place(Layout.Key b) {
    float w = b.size * u(), h = b.high() * u(), x = b.x * getWidth(), y = b.y * getHeight();
    r.set(x - w / 2, y - h / 2, x + w / 2, y + h / 2);
    return r;
  }

  private Bitmap picture(Layout.Key b, boolean pressed) {
    Bitmap[] two = pics.get(b);
    if (two == null) pics.put(b, two = new Bitmap[2]);
    int i = pressed ? 1 : 0;
    if (two[i] != null) return two[i];
    float w = b.size * u(), h = b.high() * u();
    int air = pressed ? Math.round(2 * Skin.GLOW * u()) + 4 : 12; // The light goes out of it.
    int side = Math.max(2, Math.round(w)) + air, tall = Math.max(2, Math.round(h)) + air;
    Bitmap o = Bitmap.createBitmap(side, tall, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(o);
    float x = side / 2f, y = tall / 2f;
    if (pressed) skin.halo(c, x, y, w, h, Skin.GLOW * u());
    if (b.combo != null) {
      int own = skin.combo(b.combo.color);
      if (b.kind == Layout.ROUND) skin.round(c, x, y, w, own, b.name, k.semi, pressed);
      else skin.pill(c, x, y, w, h, b.name, null, k.semi, pressed, own);
    } else if (b.kind == Layout.ROUND) skin.round(c, x, y, w, skin.key(layout.machine, b.order, layout.machine.face(layout.six).length), b.name, k.semi, pressed);
    else skin.pill(c, x, y, w, h, b.name, b.icon == null ? null : icon(b.icon), b.kind == Layout.PILL && b.name.length() == 1 ? k.semi : k.medium, pressed);
    return two[i] = o;
  }

  private static Path icon(String name) {
    Path t = new Path();
    switch (name) {
      case "menu":
        for (int i = 0; i < 3; i++) {
          t.moveTo(4, 6 + 6 * i);
          t.lineTo(20, 6 + 6 * i);
        }
        break;
      case "salva":
        t.moveTo(12, 3);
        t.lineTo(12, 14);
        t.moveTo(7, 9.5f);
        t.lineTo(12, 14.5f);
        t.lineTo(17, 9.5f);
        t.moveTo(4, 16);
        t.lineTo(4, 20);
        t.lineTo(20, 20);
        t.lineTo(20, 16);
        break;
      default: {
        float d = name.equals("tras") ? -1 : 1;
        for (int i = 0; i < 2; i++) {
          float x = 12 + d * (i * 8 - 7.5f);
          t.moveTo(x, 5.5f);
          t.lineTo(x + d * 7.5f, 12);
          t.lineTo(x, 18.5f);
          t.close();
        }
      }
    }
    return t;
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    body = null;
    pics.clear();
  }

  protected void onDraw(Canvas c) {
    if (layout == null || getWidth() == 0) return;
    if (!layout.land) {
      if (body == null) {
        body = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        Canvas b = new Canvas(body);
        skin.body(b, getWidth(), getHeight(), glass, u(), name, k.medium);
        Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
        hole.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        b.drawRoundRect(glass, 5 * u(), 5 * u(), hole);
      }
      p.setAlpha(255);
      c.drawBitmap(body, 0, 0, p);
      skin.lamp(c, glass.left + 18 * u(), glass.bottom + 29 * u(), u(), lit);
    }
    if (hidden && layout.land && bench == null) return;
    float s = layout.land ? strength : 1;
    for (Layout.Key b : layout.keys) {
      if (!b.on && bench == null) continue;
      boolean pressed = bench == null && (b.kind == Layout.CROSS ? cross != 0 : down.contains(b));
      Bitmap o = b.kind == Layout.CROSS ? crossed(b, bench == null ? cross : 0, true) : picture(b, pressed);
      RectF q = place(b);
      p.setAlpha(Math.round(255 * (!b.on ? .25f : pressed ? Math.min(1, s + .25f) : s)));
      c.drawBitmap(o, q.centerX() - o.getWidth() / 2f, q.centerY() - o.getHeight() / 2f, p);
    }
    if (bench != null) bench.draw(c, line);
  }

  private final Bitmap[] crosses = new Bitmap[16];
  private float crossSize;
  private Skin crossSkin;

  /** The cross, leaning to where it is pressed: nine pictures, each made the first time it is needed. make: false only asks for it. */
  private Bitmap crossed(Layout.Key b, int held, boolean make) {
    float w = b.size * u();
    if (w != crossSize || crossSkin != skin) {
      Arrays.fill(crosses, null);
      crossSize = w;
      crossSkin = skin;
    }
    if (crosses[held] == null && make) {
      int side = Math.round(w) + (held == 0 ? 8 : Math.round(2 * Skin.GLOW * u()) + 4);
      Bitmap o = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(o);
      if (held != 0) skin.beam(c, side / 2f, side / 2f, w, held, Skin.GLOW * u());
      skin.cross(c, side / 2f, side / 2f, w, held);
      crosses[held] = o;
    }
    return crosses[held];
  }

  // ---- What is held ------------------------------------------------------------------------------------------

  /** Lets go of everything. */
  void release() {
    Arrays.fill(owner, null);
    for (Layout.Key b : new ArrayList<>(down)) if (b.act != 0) ear.act(b.act, false);
    down.clear();
    cross = out = 0;
    if (bits != 0 || made != 0) ear.held(bits = 0, made = 0);
    invalidate();
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (layout == null) return false;
    if (bench != null) return bench.touch(e);
    int what = e.getActionMasked(), at = e.getActionIndex();
    if (hidden && layout.land) {
      // The first touch only brings them back.
      if (what == MotionEvent.ACTION_DOWN) hide(false);
      return true;
    }
    if (what == MotionEvent.ACTION_CANCEL) {
      release();
      return true;
    }
    if (feel != null) feel.hands(null);
    int fresh = -1;
    if (what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_POINTER_DOWN) {
      fresh = e.getPointerId(at);
      if (fresh < owner.length) owner[fresh] = grabs(e.getX(at), e.getY(at));
      if (trial) getParent().requestDisallowInterceptTouchEvent(true);
    }
    int now = 0, many = 0, lean = 0;
    boolean slips = false;
    Set<Layout.Key> held = Collections.newSetFromMap(new IdentityHashMap<Layout.Key, Boolean>());
    for (int i = 0; i < e.getPointerCount(); i++) {
      int id = e.getPointerId(i);
      if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_POINTER_UP && i == at) {
        if (id < owner.length) owner[id] = null;
        out &= ~(1 << id);
        continue;
      }
      Layout.Key mine = id < owner.length ? owner[id] : null;
      float x = e.getX(i), y = e.getY(i), d = 0;
      boolean on = mine != null && mine.kind == Layout.CROSS;
      if (on) {
        lean |= lean(mine, x, y);
        d = far(mine, x, y);
      } else if (mine != null && mine.act != 0) held.add(mine);
      else d = under(x, y, held);
      if (d < WELL) out &= ~(1 << id);
      else if (d > EDGE && (out >> id & 1) == 0) {
        out |= 1 << id;
        slips |= id != fresh && (on || d < HEARS);
      }
    }
    for (Layout.Key b : held) {
      now |= b.bits;
      if (b.made >= 0) many |= 1 << b.made;
    }
    now |= (lean & 1) << Machine.UP | (lean >> 1 & 1) << Machine.DOWN | (lean >> 2 & 1) << Machine.LEFT | (lean >> 3 & 1) << Machine.RIGHT;
    // The console first, and only then the screen.
    if (now != bits || many != made) ear.held(now, many);
    felt(held, lean, slips, e.getEventTime());
    for (Layout.Key b : held) if (b.act != 0 && !down.contains(b)) ear.act(b.act, true);
    for (Layout.Key b : down) if (b.act != 0 && !held.contains(b)) ear.act(b.act, false);
    for (Layout.Key b : layout.keys) if (b.kind == Layout.CROSS ? lean != cross : held.contains(b) != down.contains(b)) stain(b);
    bits = now;
    made = many;
    cross = lean;
    down.clear();
    down.addAll(held);
    return true;
  }

  /** Only the place of this one is painted again, with the light around it: the chip has the picture of the game to paint too. */
  private void stain(Layout.Key b) {
    RectF q = place(b);
    float out = Skin.GLOW * u() + 3;
    invalidate((int) (q.left - out), (int) (q.top - out), (int) (q.right + out) + 1, (int) (q.bottom + out) + 1);
  }

  /** One thing at a time for the thumbs: what goes down comes before what comes back, and the edge is the last. */
  private void felt(Set<Layout.Key> held, int lean, boolean slips, long now) {
    int hit = -1, back = -1;
    long most = 0;
    for (Layout.Key b : held) if (!down.contains(b)) {
      b.since = now;
      hit = Feel.stronger(hit, b.feel());
    }
    if (lean != 0 && cross == 0) {
      leaning = now;
      hit = Feel.stronger(hit, Feel.CROSS);
    }
    if (feel == null) return;
    if (hit >= 0) {
      feel.down(hit);
      return;
    }
    for (Layout.Key b : down) if (!held.contains(b)) {
      back = Feel.stronger(back, b.feel());
      most = Math.max(most, now - b.since);
    }
    if (lean == 0 && cross != 0) {
      back = Feel.stronger(back, Feel.CROSS);
      most = Math.max(most, now - leaning);
    }
    if (back >= 0) feel.up(back, most);
    else if (lean != cross) {
      // A thumb that rests between two sides would never be quiet.
      if (now - leaned > 110) feel.lean();
      leaned = now;
    } else if (slips) feel.rim();
  }

  /** What a finger takes hold of as it comes down. */
  private Layout.Key grabs(float x, float y) {
    Layout.Key best = null;
    float near = HEARS;
    for (Layout.Key b : layout.keys) {
      if (!b.on) continue;
      float d = far(b, x, y);
      if (d < (b.kind == Layout.CROSS ? 1.16f : near)) {
        if (b.kind == Layout.CROSS && best != null) continue;
        best = b;
        near = d;
      }
    }
    return best;
  }

  /** How far from the middle: 1 is the edge. */
  private float far(Layout.Key b, float x, float y) {
    RectF q = place(b);
    float dx = Math.abs(x - q.centerX()), dy = Math.abs(y - q.centerY());
    if (b.kind != Layout.PILL) return (float) Math.hypot(dx, dy) / (q.width() / 2);
    float edge = 14 * u(); // The thin ones are taller for the finger than for the eye.
    return Math.max(dx / (q.width() / 2), dy / (q.height() / 2 + edge));
  }

  /** Under a finger that did not start on the cross: one button, or the two that it is between. Says how far it is from the middle of the nearest. */
  private float under(float x, float y, Set<Layout.Key> held) {
    Layout.Key a = null, b = null;
    float da = HEARS, db = HEARS;
    for (Layout.Key t : layout.keys) {
      if (!t.on || t.kind == Layout.CROSS || t.act != 0) continue;
      float d = far(t, x, y);
      if (d < da) {
        b = a;
        db = da;
        a = t;
        da = d;
      } else if (d < db) {
        b = t;
        db = d;
      }
    }
    if (a == null) return HEARS;
    held.add(a);
    if (b != null && a.kind == Layout.ROUND && b.kind == Layout.ROUND && a.made < 0 && b.made < 0 && da > .5f && db - da < .42f) held.add(b);
    return da;
  }

  /** Where the thumb leans on the cross: up 1, down 2, left 4, right 8. */
  private int lean(Layout.Key b, float x, float y) {
    RectF q = place(b);
    float dx = x - q.centerX(), dy = y - q.centerY(), d = (float) Math.hypot(dx, dy);
    if (d < q.width() * .085f) return 0;
    // Eight slices, the straight ones a little wider than the ones across.
    double a = Math.toDegrees(Math.atan2(dy, dx));
    int out = 0;
    if (Math.abs(a) < 65) out |= 8;
    if (Math.abs(a) > 115) out |= 4;
    if (a > 25 && a < 155) out |= 2;
    if (a < -25 && a > -155) out |= 1;
    return out;
  }

  // ---- For who hears the screen --------------------------------------------------------------------------------

  void say() {
    setContentDescription(T.s("Controller: cross on the left, buttons on the right, menu in the middle"));
  }

  /** The table where the buttons are taken to other places. */
  interface Bench {
    boolean touch(MotionEvent e);

    void draw(Canvas c, Paint p);

    /** Everything stays as it is now, and it closes. */
    void leave();

    /** The tablet was turned. */
    void turned();
  }

  static int lime() {
    return Ink.LIME;
  }
}
