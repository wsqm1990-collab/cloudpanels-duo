package os.cloudpanels.play;

import android.content.*;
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
  /** What is seen of the console, when it is as it was. */
  Scenery art;
  Skin skin;
  /** How the ones that float are painted. */
  private Glass air = new Glass(Plan.PLAIN);
  private Bitmap body;
  private final Map<Layout.Key, Bitmap[]> pics = new IdentityHashMap<>();
  /** Up to where a button hears the finger, and where its edge begins and ends for who has only the touch to know it. 1 is where it ends for the eye. */
  private static final float HEARS = 1.24f, EDGE = 1.02f, WELL = .86f;
  /** What each finger holds: the cross, for as long as it is down; or whatever is under it. */
  private final Layout.Key[] owner = new Layout.Key[10];
  /** The fingers that are already past the edge, one bit each: it is felt once, on the way out. */
  private int out;
  /** The last finger that came to the cross: with two on it, this is the one that counts, and never two sides that are opposite. */
  private int lead = -1;
  /** Since when the cross is down, and when the thumb last went from one side of it to another. */
  private long leaning, leaned;
  private final Set<Layout.Key> down = Collections.newSetFromMap(new IdentityHashMap<Layout.Key, Boolean>()), holds = Collections.newSetFromMap(new IdentityHashMap<Layout.Key, Boolean>());
  /** To where the cross is pressed, and to where the stick leans. */
  private int cross, tilt;
  private int bits, made;
  /** How much the buttons show, from 0 to 1, when they are over the picture. */
  private float strength = .62f;
  private boolean hidden;
  /** On a page that scrolls: the fingers that come down here are of the buttons. */
  boolean trial;
  /** The place of the picture, that the body leaves open. */
  private final RectF glass = new RectF();
  private boolean lit = true;
  /** The names under the drawings: 0, until he learned each one; 1, always; 2, never. And how many times he pressed each. */
  int names;
  Map<String, Integer> used = new HashMap<>();
  /** After so many, the drawing is enough. */
  static final int LEARNED = 6;
  /** The stick stays where it is drawn, and does not come to the finger. */
  boolean still = true;
  /** The ones that stay down by themselves until they are touched again. */
  private final Set<Layout.Key> stuck = Collections.newSetFromMap(new IdentityHashMap<Layout.Key, Boolean>());
  /** Where the stick is now, how far it leans, and whether it is all the way there. */
  private float sx, sy, kx, ky;
  private boolean rim;
  /** The last side to where he went: that is where whoever he moves looks. */
  private boolean right = true;
  private long painted;
  /** The control by sliding, when it is on in this game: the button that is held, what is seen around it, and what each finger is doing. Null: the buttons of always, and nothing of it is used. */
  private Slide slide;
  private Layout.Key base;
  private Guide guide;
  private final Swipe swipe = new Swipe();
  /** What is seen of it now: whether the button is held, and to where the thumb went. */
  private boolean grips;
  private int ways;
  /** The fingers that are down, and that the buttons heard come down. */
  private boolean busy;
  String name = "CLOUDE  OS";
  /** Changing the places of the buttons: this one hears the fingers instead. */
  Bench bench;

  Pad(Kit k, Ear ear) {
    super(k.a);
    this.k = k;
    this.ear = ear;
  }

  /**
   * The control by sliding goes onto these buttons, before set. s: null for the ones of always. q: of which controller. w, h: the screen, and
   * glass: where the picture is in it. What he has to know of it comes back: empty, nothing.
   */
  String slide(Slide s, Slide.Kind q, Layout l, RectF glass, int w, int h, SharedPreferences p) {
    slide = null;
    base = null;
    guide = null;
    Layout.Key held = s == null ? null : l.alone(s.base);
    if (held == null) return s == null ? "" : T.s("The button {0} is not on the screen in this style, and the classic control stays.", q.name(s.base));
    float u = u();
    held.lent = !held.on;
    held.on = true;
    boolean fits = s.one == 0 || l.pair(p, q.name(s.one) + "+" + q.name(s.two), s.one | s.two, held, new RectF(glass.left / u, glass.top / u, glass.right / u, glass.bottom / u));
    String[] does = {does(l, q, s.base, s.does), does(l, q, s.up, s.above), does(l, q, s.left, s.aside)};
    slide = s;
    base = held;
    float x = held.x * w, y = held.y * h, wide = held.size * u, high = held.high() * u;
    if (held.arc != null) {
      // One that goes around the corner: from the middle of its curve, where the thumb is.
      float[] a = held.arc;
      double turn = Math.toRadians((a[4] + a[5]) / 2), far = (a[2] + a[3]) / 2 * u;
      x = a[0] * u + a[6] * (float) (Math.cos(turn) * far);
      y = a[1] * u - (float) (Math.sin(turn) * far);
      wide = high = wide(held) * u;
    }
    guide = new Guide(s, q, does, held.arc == null ? null : held, x, y, wide, high, w, h, u, k.semi, k.medium);
    return fits ? "" : T.s("There is no room for the shortcut with the tablet like this.");
  }

  /** What one of them is for: as he said it, or as it is written on the button of this game. */
  private static String does(Layout l, Slide.Kind q, int bit, String his) {
    Layout.Key b = !his.isEmpty() || bit == 0 ? null : l.alone(bit);
    String s = b == null ? his : b.label();
    return s.equals(q.name(bit)) ? "" : Slide.cut(s);
  }

  void set(Layout l, Skin s, RectF glass, float strength) {
    boolean other = s != skin || !this.glass.equals(glass) || layout == null || layout.land != l.land || layout.free != l.free || layout.plan != l.plan || layout.scene != l.scene;
    // What stays down by itself is still down after a turn of the tablet.
    Set<String> kept = new HashSet<>();
    for (Layout.Key b : stuck) kept.add(b.id);
    stuck.clear();
    for (Layout.Key b : l.keys) if (b.stays() && b.on && kept.contains(b.id)) stuck.add(b);
    layout = l;
    skin = s;
    air = new Glass(l.plan == null ? Plan.PLAIN : l.plan.color);
    this.glass.set(glass);
    this.strength = strength;
    drop();
    if (other) body = null;
    release();
    again();
    say();
    invalidate();
    removeCallbacks(ahead);
    postDelayed(ahead, 700);
  }

  /** The buttons as they are when pressed, one at a time and before they are needed: the first press of each one is as quick as the others. */
  private final Runnable ahead = new Runnable() {
    public void run() {
      if (layout == null || getWidth() == 0) return;
      if (guide != null && guide.ahead()) {
        postDelayed(this, 40);
        return;
      }
      for (Layout.Key b : layout.keys) {
        if (!b.on) continue;
        if (b.kind == Layout.STICK) {
          if (b.part != null) continue;
          int i = 1;
          while (i < 11 && ((WAYS >> i & 1) == 0 || rings[i] != null)) i++;
          if (i == 11 && knobs[1] != null) continue;
          if (i == 11) knob(b, 1);
          else ring(b, i);
        } else if (b.kind != Layout.CROSS) {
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
    Arrays.fill(rings, null);
    Arrays.fill(knobs, null);
  }

  /** Whether it still needs its name. */
  private boolean named(Layout.Key b) {
    if (b.deed == null && b.sign().isEmpty() || names == 2) return false;
    Integer n = names == 1 ? null : used.get(what(b));
    return n == null || n < LEARNED;
  }

  /** What is learned of a button: what it presses, and the drawing that he put on it. */
  private static String what(Layout.Key b) {
    return b.look != null && !b.look.sign.isEmpty() ? Dress.id(b) + "=" + b.look.sign : b.deed != null ? b.deed.id() : Dress.id(b);
  }

  /** Once more. The one that he learned now loses its name. */
  private void learns(Layout.Key b) {
    if (b.deed == null && b.sign().isEmpty()) return;
    String id = what(b);
    Integer n = used.get(id);
    if (n != null && n >= LEARNED) return;
    used.put(id, n = n == null ? 1 : n + 1);
    if (n >= LEARNED && names == 0) pics.remove(b);
  }

  /** Back in the game: what was down by itself still is. */
  void again() {
    if (!stuck.isEmpty()) tell(0, 0);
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
    if (body != null && layout != null && layout.scene == null) invalidate();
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

  /** Where the stick is drawn: where the thumb took it, or where it waits. */
  private RectF post(Layout.Key b) {
    RectF q = place(b);
    if (cornered()) q.offset(sx - q.centerX(), sy - q.centerY());
    return q;
  }

  /** Whether some finger has the stick. */
  private boolean cornered() {
    for (Layout.Key o : owner) if (o != null && o.kind == Layout.STICK) return true;
    return false;
  }

  private Bitmap picture(Layout.Key b, boolean pressed) {
    Bitmap[] two = pics.get(b);
    if (two == null) pics.put(b, two = new Bitmap[2]);
    int i = pressed ? 1 : 0;
    if (two[i] != null) return two[i];
    if (b.part != null) return two[i] = art.picture(b.part, pressed, layout.times * u());
    float w = b.size * u(), h = b.high() * u();
    int more = pressed ? Math.round(2 * Skin.GLOW * u()) + 4 : 12; // The light goes out of it.
    int side = Math.max(2, Math.round(w)) + more, tall = Math.max(2, Math.round(h)) + more;
    Bitmap o = Bitmap.createBitmap(side, tall, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(o);
    float x = side / 2f, y = tall / 2f;
    if (layout.free) {
      if (pressed) air.halo(c, x, y, w, h, Skin.GLOW * u());
      air.key(c, b, x, y, w, h, pressed, named(b), k.semi, k.medium);
      return two[i] = o;
    }
    if (pressed) skin.halo(c, x, y, w, h, Skin.GLOW * u());
    if (b == layout.pair) skin.round(c, x, y, w, skin.combo(0), b.name, k.semi, pressed);
    else if (b.combo != null) {
      int own = skin.combo(b.combo.color);
      if (b.kind == Layout.ROUND) skin.round(c, x, y, w, own, b.name, k.semi, pressed);
      else skin.pill(c, x, y, w, h, b.name, null, k.semi, pressed, own);
    } else if (b.kind == Layout.ROUND) skin.round(c, x, y, w, skin.key(layout.machine, b.order, layout.machine.face(layout.six).length), b.name, k.semi, pressed);
    else skin.pill(c, x, y, w, h, b.name, b.icon == null ? null : icon(b.icon), b.kind == Layout.PILL && b.name.length() == 1 ? k.semi : k.medium, pressed);
    return two[i] = o;
  }

  static Path icon(String name) {
    Path t = new Path();
    switch (name) {
      case "menu":
        for (int i = 0; i < 3; i++) {
          t.moveTo(4, 6 + 6 * i);
          t.lineTo(20, 6 + 6 * i);
        }
        break;
      case "cheia": // Four corners that go apart.
        for (int i = 0; i < 4; i++) {
          float x = i % 2 == 0 ? 4 : 20, y = i < 2 ? 5.5f : 18.5f, dx = i % 2 == 0 ? 5.5f : -5.5f, dy = i < 2 ? 4.5f : -4.5f;
          t.moveTo(x + dx, y);
          t.lineTo(x, y);
          t.lineTo(x, y + dy);
        }
        break;
      case "tv":
        t.addRoundRect(new RectF(3, 8, 21, 20), 2.5f, 2.5f, Path.Direction.CW);
        t.moveTo(8, 3);
        t.lineTo(12, 7.5f);
        t.lineTo(16, 3);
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
    if (layout.scene != null) {
      was(c);
      return;
    }
    if (!layout.land) {
      if (body == null) {
        body = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        Canvas b = new Canvas(body);
        if (layout.free) air.table(b, getWidth(), getHeight(), glass, u());
        else skin.body(b, getWidth(), getHeight(), glass, u(), name, k.medium);
        Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
        hole.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
        b.drawRoundRect(glass, 5 * u(), 5 * u(), hole);
      }
      p.setAlpha(255);
      c.drawBitmap(body, 0, 0, p);
      if (!layout.free) skin.lamp(c, glass.left + 18 * u(), glass.bottom + 29 * u(), u(), lit);
    }
    if (hidden && over() && bench == null) return;
    float s = layout.land ? strength : 1;
    for (Layout.Key b : layout.keys) {
      if (!b.on && bench == null) continue;
      if (b.kind == Layout.STICK) {
        stick(c, b, s);
        continue;
      }
      boolean pressed = bench == null && (b.kind == Layout.CROSS ? cross != 0 : b.stays() ? stuck.contains(b) : down.contains(b));
      Bitmap o = b.kind == Layout.CROSS ? crossed(b, bench == null ? cross : 0, true) : picture(b, pressed);
      RectF q = place(b);
      p.setAlpha(Math.round(255 * (!b.on ? .25f : pressed ? Math.min(1, s + .25f) : s)));
      c.drawBitmap(o, q.centerX() - o.getWidth() / 2f, q.centerY() - o.getHeight() / 2f, p);
    }
    if (bench != null) bench.draw(c, line);
    else if (guide != null) guided(c);
  }

  /** Over the buttons: the ones that are down because of the thumb that slid, and to where it may go. */
  private void guided(Canvas c) {
    for (Layout.Key b : down) if (b.slid) Guide.ring(c, place(b), b, u(), line);
    guide.draw(c, grips, ways, p);
  }

  /** The console as it was. What does not move is one picture, with the hole for the game; and over it, each thing that is pressed. */
  private void was(Canvas c) {
    if (art == null) return;
    Bitmap b = art.body;
    float k = layout.times * u(), x = layout.left * u(), y = layout.above * u();
    p.setAlpha(255);
    if (x > .5f || y > .5f) {
      // On a screen of another shape, what is left at the sides is dark.
      line.setColor(0xff0b0807);
      c.drawRect(0, 0, x > .5f ? x + 1 : getWidth(), x > .5f ? getHeight() : y + 1, line);
      c.drawRect(x > .5f ? getWidth() - x - 1 : 0, x > .5f ? 0 : getHeight() - y - 1, getWidth(), getHeight(), line);
    }
    if (Math.abs(k - 1) < .001f) c.drawBitmap(b, x, y, p);
    else {
      r.set(x, y, x + layout.scene.wide * k, y + layout.scene.high * k);
      c.drawBitmap(b, null, r, p);
    }
    for (Layout.Key q : layout.keys) {
      if (!q.on) continue;
      if (q.kind == Layout.STICK) {
        RectF o = place(q);
        // It leans less than the thumb goes: the shaft of a real one is short.
        art.lever(c, q.part, o.centerX(), o.centerY(), kx * .46f, ky * .46f, k, p);
        continue;
      }
      Bitmap o = q.kind == Layout.CROSS ? crossed(q, cross, true) : picture(q, down.contains(q));
      if (o == null) continue;
      float cx = q.x * getWidth(), cy = q.y * getHeight();
      if (q.part != null) {
        cx += (q.part.px - q.part.x) * k;
        cy += (q.part.py - q.part.y) * k;
      }
      c.drawBitmap(o, cx - o.getWidth() / 2f, cy - o.getHeight() / 2f, p);
    }
    if (bench != null) bench.draw(c, line);
    else if (guide != null) guided(c);
  }

  /** With nothing of a console around them, they may all go away. */
  private boolean over() {
    return layout.scene == null && (layout.land || layout.free);
  }

  private final Bitmap[] rings = new Bitmap[32], knobs = new Bitmap[3];

  /** Around the stick: i says to where it leans, and with 16 that he runs. Made the first time it is needed. */
  private void ring(Layout.Key b, int i) {
    if (rings[i] != null) return;
    float w = b.size * u();
    int side = Math.round(w) + 8;
    rings[i] = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    Canvas o = new Canvas(rings[i]);
    if (layout.free) air.ring(o, side / 2f, side / 2f, w, i & 15, layout.plan != null && layout.plan.four, i > 15);
    else skin.well(o, side / 2f, side / 2f, w, i & 15);
  }

  /** Where the thumb rests: 0, alone; 1, held; 2, running. */
  private void knob(Layout.Key b, int n) {
    if (knobs[n] != null) return;
    float wide = b.size * u() * Glass.KNOB;
    int side = Math.round(wide * 1.3f) + 6; // With room for its shadow.
    knobs[n] = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
    Canvas o = new Canvas(knobs[n]);
    if (layout.free) air.knob(o, side / 2f, side / 2f, wide, n > 0, n == 2 ? "run" : "");
    else skin.cap(o, side / 2f, side / 2f, wide, n > 0);
  }

  private void stick(Canvas c, Layout.Key b, float s) {
    boolean held = bench == null && cornered(), run = held && rim && layout.plan != null && layout.plan.far != 0;
    RectF q = post(b);
    float x = q.centerX(), y = q.centerY();
    int i = (held ? tilt : 0) | (run ? 16 : 0), n = !held ? 0 : run ? 2 : 1;
    ring(b, i);
    knob(b, n);
    p.setAlpha(Math.round(255 * (!b.on ? .25f : held ? Math.min(1, s + .1f) : s)));
    c.drawBitmap(rings[i], x - rings[i].getWidth() / 2f, y - rings[i].getHeight() / 2f, p);
    if (held) {
      x += kx;
      y += ky;
    }
    c.drawBitmap(knobs[n], x - knobs[n].getWidth() / 2f, y - knobs[n].getHeight() / 2f, p);
  }

  private final Bitmap[] crosses = new Bitmap[16];
  private float crossSize;
  /** The material of the cross, or the colour of its light when it is of glass. */
  private Object crossLook;

  /** The cross, leaning to where it is pressed: nine pictures, each made the first time it is needed. make: false only asks for it. */
  private Bitmap crossed(Layout.Key b, int held, boolean make) {
    float w = b.size * u();
    Object look = b.part != null ? b.part : layout.free ? (Object) air.color : skin;
    if (w != crossSize || !look.equals(crossLook)) {
      Arrays.fill(crosses, null);
      crossSize = w;
      crossLook = look;
    }
    if (crosses[held] == null && make && b.part != null) crosses[held] = art.cross(b.part, held, layout.times * u());
    if (crosses[held] == null && make) {
      int side = Math.round(w) + (held == 0 ? 8 : Math.round(2 * Skin.GLOW * u()) + 4);
      Bitmap o = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(o);
      if (layout.free) {
        if (held != 0) air.beam(c, side / 2f, side / 2f, w, held, Skin.GLOW * u());
        air.cross(c, side / 2f, side / 2f, w, held);
      } else {
        if (held != 0) skin.beam(c, side / 2f, side / 2f, w, held, Skin.GLOW * u());
        skin.cross(c, side / 2f, side / 2f, w, held);
      }
      crosses[held] = o;
    }
    return crosses[held];
  }

  // ---- What is held ------------------------------------------------------------------------------------------

  /** Lets go of everything. */
  void release() {
    if (cornered()) {
      Arrays.fill(owner, null);
      still();
    }
    Arrays.fill(owner, null);
    // A finger that stays on the glass counts again only when it comes down again.
    swipe.drop();
    grips = busy = false;
    ways = 0;
    for (Layout.Key b : new ArrayList<>(down)) if (b.act != 0) ear.act(b.act, false);
    for (Layout.Key b : down) b.slid = false;
    down.clear();
    cross = tilt = out = 0;
    if (bits != 0 || made != 0) ear.held(bits = 0, made = 0);
    invalidate();
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (layout == null) return false;
    if (bench != null) return bench.touch(e);
    int what = e.getActionMasked(), at = e.getActionIndex();
    // With a finger still on one of them, it is heard until it leaves: otherwise that button would stay down.
    if (hidden && over() && !busy) {
      // The first touch only brings them back.
      if (what == MotionEvent.ACTION_DOWN) hide(false);
      return true;
    }
    if (what == MotionEvent.ACTION_CANCEL) {
      release();
      again();
      return true;
    }
    busy = what != MotionEvent.ACTION_UP;
    if (feel != null) feel.hands(null);
    int fresh = -1;
    if (what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_POINTER_DOWN) {
      fresh = e.getPointerId(at);
      if (slide != null) swipe.came(fresh);
      if (fresh < owner.length) {
        Layout.Key b = owner[fresh] = grabs(e.getX(at), e.getY(at));
        if (b == null) owner[fresh] = comes(e.getX(at), e.getY(at));
        else if (b.stays() && !stuck.remove(b)) stuck.add(b);
        if (b != null && b.kind == Layout.CROSS) lead = fresh;
        if (slide != null && b != null)
          if (b == base) swipe.hold(fresh, e.getX(at), e.getY(at), wide(b) * u(), slide.sense, u());
          else if (b == layout.pair) swipe.pair(fresh);
      }
      if (trial) getParent().requestDisallowInterceptTouchEvent(true);
    }
    int lean = 0, turn = 0;
    boolean slips = false, far = rim;
    Set<Layout.Key> held = holds;
    held.clear();
    // Of the control by sliding: whether some thumb has the button, to where it went, and what comes with it.
    boolean grip = false, slid = false;
    int led = 0, with = 0;
    for (int i = 0; i < e.getPointerCount(); i++) {
      int id = e.getPointerId(i);
      if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_POINTER_UP && i == at) {
        if (id < owner.length) {
          boolean stick = owner[id] != null && owner[id].kind == Layout.STICK;
          if (stick) smudge();
          owner[id] = null;
          if (stick) still();
        }
        swipe.left(id);
        out &= ~(1 << id);
        continue;
      }
      if (slide != null) {
        if (!swipe.here(id)) continue; // It is from before the game stopped, or the tablet turned.
        if (swipe.holds(id)) {
          // From here on it is of this and of nothing else, wherever it passes.
          if (swipe.paired(id)) {
            held.add(layout.pair);
            with |= layout.pair.bits;
            continue;
          }
          slid |= swipe.moved(id, e.getX(i), e.getY(i), slide.up != 0, slide.left != 0) && swipe.way(id) != Swipe.NONE;
          held.add(base);
          grip = true;
          led |= swipe.way(id);
          with |= swipe.way(id) == Swipe.UP ? slide.up : swipe.way(id) == Swipe.LEFT ? slide.left : 0;
          continue;
        }
      }
      Layout.Key mine = id < owner.length ? owner[id] : null;
      float x = e.getX(i), y = e.getY(i), d = 0;
      boolean on = mine != null && mine.walks();
      if (on && mine.kind == Layout.STICK) {
        turn |= walks(mine, x, y, e.getEventTime());
        slips |= rim && !far && layout.plan != null && layout.plan.far != 0; // Felt: from here on he runs.
      } else if (on) {
        int to = lean(mine, x, y);
        if (id == lead ? to != 0 : lean == 0) lean = to;
        d = far(mine, x, y);
      } else if (mine != null && (mine.act != 0 || mine.stays())) held.add(mine);
      else d = under(x, y, held);
      if (d < WELL) out &= ~(1 << id);
      else if (d > EDGE && (out >> id & 1) == 0) {
        out |= 1 << id;
        slips |= id != fresh && (on || d < HEARS);
      }
    }
    if (((lean | turn) & 12) != 0) right = ((lean | turn) & 8) != 0;
    if (slide != null) along(held, with);
    int now = with, many = 0;
    for (Layout.Key b : held) {
      if (b.stays()) continue;
      now |= b.bits;
      if (b.made < 0) continue;
      // Who begins a move looking to one side ends it looking there.
      if (!down.contains(b)) b.live = b.made + (b.deed != null && b.deed.sided() && !right ? 1 : 0);
      many |= 1 << b.live;
    }
    // Never two sides that are opposite: with a finger on each, the cross is the one that counts.
    int goes = lean == 0 ? turn : lean;
    now |= (goes & 1) << Machine.UP | (goes >> 1 & 1) << Machine.DOWN | (goes >> 2 & 1) << Machine.LEFT | (goes >> 3 & 1) << Machine.RIGHT;
    if (rim && layout.plan != null) now |= layout.plan.far;
    // The console first, and only then the screen.
    tell(now, many);
    felt(held, lean, turn, slips, e.getEventTime());
    if (slid && slide.shakes && feel != null) feel.slid();
    if (guide != null && (grip != grips || led != ways)) invalidate(guide.box.left, guide.box.top, guide.box.right, guide.box.bottom);
    grips = grip;
    ways = led;
    for (Layout.Key b : held) if (!down.contains(b)) {
      if (b.act != 0) ear.act(b.act, true);
      if (!b.slid) learns(b);
    }
    for (Layout.Key b : down) if (b.act != 0 && !held.contains(b)) ear.act(b.act, false);
    for (Layout.Key b : layout.keys) if (b.kind == Layout.STICK ? turn != tilt || rim != far : b.kind == Layout.CROSS ? lean != cross : held.contains(b) != down.contains(b)) stain(b);
    cross = lean;
    tilt = turn;
    for (Layout.Key b : down) if (!held.contains(b)) b.slid = false;
    down.clear();
    down.addAll(held);
    return true;
  }

  /** The buttons that go down because of a thumb that is on another one: they are seen going down too. */
  private void along(Set<Layout.Key> held, int with) {
    for (Layout.Key b : layout.keys) {
      if (!b.on || Integer.bitCount(b.bits) != 1 || b.act != 0 || b.stays()) continue;
      if (held.contains(b)) b.slid = false; // There is a finger on it.
      else if ((with & b.bits) != 0) {
        held.add(b);
        b.slid = true;
      }
    }
  }

  /** How wide a button is for the thumb that slides from it, in points: a long one, across. */
  static float wide(Layout.Key b) {
    return b.arc != null ? b.arc[3] - b.arc[2] : Math.min(b.size, b.high());
  }

  /** What is down now, with what stays down by itself. */
  private void tell(int now, int many) {
    for (Layout.Key b : stuck) now |= b.bits;
    if (now == bits && many == made) return;
    bits = now;
    made = many;
    ear.held(now, many);
  }

  // ---- The stick -----------------------------------------------------------------------------------------------

  /** A finger on the stick, or near it; or, when it comes to the finger, anywhere on its side where there is no button. */
  private Layout.Key comes(float x, float y) {
    if (cornered()) return null;
    for (Layout.Key b : layout.keys) {
      if (b.kind != Layout.STICK || !b.on) continue;
      RectF q = place(b);
      float w = getWidth(), h = getHeight(), reach = q.width() / 2;
      if (still ? Math.hypot(x - q.centerX(), y - q.centerY()) > reach * (Walk.both(layout.walk) ? 1.3f : 1.55f) : b.x < .5f ? x > w * .46f : x < w * .54f) return null;
      if (!still && y < (layout.land ? h * .16f : glass.bottom + 66 * u())) return null;
      stain(b);
      // Whole, or almost: with the thumb in the corner, a part of it goes out of the screen.
      sx = still ? q.centerX() : Layout.bound(x, reach * .72f, w - reach * .72f);
      sy = still ? q.centerY() : Layout.bound(y, reach * .72f, h - reach * .72f);
      kx = ky = 0;
      return b;
    }
    return null;
  }

  private void still() {
    kx = ky = 0;
    rim = false;
    smudge();
  }

  private void smudge() {
    for (Layout.Key b : layout.keys) if (b.kind == Layout.STICK) stain(b);
  }

  /** Where the thumb takes the stick: up 1, down 2, left 4, right 8. */
  private int walks(Layout.Key b, float x, float y, long now) {
    float reach = b.size * u() / 2, dx = x - sx, dy = y - sy, d = (float) Math.hypot(dx, dy), most = reach * 1.3f;
    if (d > most && !still) {
      // The thumb went on: it comes along, so that the way back is always short.
      smudge();
      float k = (d - most) / d;
      sx += dx * k;
      sy += dy * k;
      dx = x - sx;
      dy = y - sy;
      d = most;
    }
    float run = d == 0 ? 0 : Math.min(d, reach * .62f) / d;
    rim = d > reach * (rim ? .74f : .9f);
    float nx = dx * run, ny = dy * run;
    // The chip paints the game too: the knob follows the thumb some twenty times a second, and every time it changes sides.
    if (Math.hypot(nx - kx, ny - ky) > 2 && now - painted > 45) {
      painted = now;
      smudge();
      kx = nx;
      ky = ny;
      smudge();
    }
    if (d < reach * .2f) return 0;
    return side(dx, dy, tilt);
  }

  /** To which side the thumb goes. before: the one where it was. */
  private int side(float dx, float dy, int before) {
    if (layout.plan != null && layout.plan.four) {
      // Only one side at a time, and the one that he is on already holds a little more.
      boolean flat = Math.abs(dx) > Math.abs(dy) * ((before & 12) != 0 ? .8f : 1.25f);
      return flat ? dx > 0 ? 8 : 4 : dy > 0 ? 2 : 1;
    }
    return eight(Math.toDegrees(Math.atan2(dy, dx)));
  }

  /** Eight slices, the straight ones a little wider than the ones across. */
  private static int eight(double a) {
    int out = 0;
    if (Math.abs(a) < 65) out |= 8;
    if (Math.abs(a) > 115) out |= 4;
    if (a > 25 && a < 155) out |= 2;
    if (a < -25 && a > -155) out |= 1;
    return out;
  }

  /** Only the place of this one is painted again, with the light around it: the chip has the picture of the game to paint too. */
  private void stain(Layout.Key b) {
    RectF q = b.kind == Layout.STICK ? post(b) : place(b);
    float out = Skin.GLOW * u() + 3;
    if (b.part != null) {
      // The picture may be larger than the button, and with its middle in another place.
      float k = layout.times * u(), dx = (b.part.px - b.part.x) * k, dy = (b.part.py - b.part.y) * k;
      q.set(q.left + Math.min(0, dx), q.top + Math.min(0, dy), q.right + Math.max(0, dx), q.bottom + Math.max(0, dy));
      out = 12 * k + 3;
    }
    invalidate((int) (q.left - out), (int) (q.top - out), (int) (q.right + out) + 1, (int) (q.bottom + out) + 1);
  }

  /** One thing at a time for the thumbs: what goes down comes before what comes back, and the edge is the last. */
  private void felt(Set<Layout.Key> held, int lean, int turn, boolean slips, long now) {
    int hit = -1, back = -1;
    long most = 0;
    for (Layout.Key b : held) if (!down.contains(b)) {
      b.since = now;
      if (!b.slid) hit = Feel.stronger(hit, b.feel()); // The ones that come with another one have their own answer, for who wants it.
    }
    // The cross is a button. A stick has no knock of its own: it is only felt going from one side to another.
    if (lean != 0 && cross == 0) {
      leaning = now;
      hit = Feel.stronger(hit, Feel.CROSS);
    }
    if (feel == null) return;
    if (hit >= 0) {
      feel.down(hit);
      return;
    }
    for (Layout.Key b : down) if (!held.contains(b) && !b.slid) {
      back = Feel.stronger(back, b.feel());
      most = Math.max(most, now - b.since);
    }
    if (lean == 0 && cross != 0) {
      back = Feel.stronger(back, Feel.CROSS);
      most = Math.max(most, now - leaning);
    }
    if (back >= 0) feel.up(back, most);
    else if (slips && turn != 0) feel.rim();
    else if (lean != cross && lean != 0 || turn != tilt && turn != 0) {
      // A thumb that rests between two sides would never be quiet.
      if (now - leaned > 110) feel.lean();
      leaned = now;
    } else if (slips) feel.rim();
  }

  /** For the tests: what is seen of the control by sliding, and what a finger would take hold of. */
  Guide guia() {
    return guide;
  }

  Layout.Key pega(float x, float y) {
    return grabs(x, y);
  }

  /** What a finger takes hold of as it comes down. */
  private Layout.Key grabs(float x, float y) {
    Layout.Key best = null;
    float near = HEARS;
    for (Layout.Key b : layout.keys) {
      if (!b.on || b.kind == Layout.STICK) continue;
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
    if (b.arc != null) {
      // Around a corner: how far across it, and along it.
      float[] a = b.arc;
      float dx = (x - a[0] * u()) * a[6], dy = a[1] * u() - y, d = (float) Math.hypot(dx, dy), half = (a[3] - a[2]) * u() / 2;
      float turn = (float) Math.toDegrees(Math.atan2(dy, dx)), wide = (a[5] - a[4]) / 2;
      return Math.max(Math.abs(d - (a[2] + a[3]) * u() / 2) / half, Math.abs(turn - (a[4] + a[5]) / 2) / wide);
    }
    RectF q = place(b);
    float dx = Math.abs(x - q.centerX()), dy = Math.abs(y - q.centerY());
    if (b.kind != Layout.PILL) return (float) Math.hypot(dx, dy) / (q.width() / 2);
    float edge = (b.tall > 60 ? 4 : 14) * u(); // The thin ones are taller for the finger than for the eye.
    return Math.max(dx / (q.width() / 2), dy / (q.height() / 2 + edge));
  }

  /** Under a finger that did not start on the cross: one button, or the two that it is between. Says how far it is from the middle of the nearest. */
  private float under(float x, float y, Set<Layout.Key> held) {
    Layout.Key a = null, b = null;
    float da = HEARS, db = HEARS;
    for (Layout.Key t : layout.keys) {
      if (!t.on || t.walks() || t.act != 0 || t.stays() || t == layout.pair) continue;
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
    if (b != null && a.alone() && b.alone() && da > .5f && db - da < .42f) held.add(b);
    return da;
  }

  /** Where the thumb leans on the cross: up 1, down 2, left 4, right 8. */
  private int lean(Layout.Key b, float x, float y) {
    RectF q = place(b);
    float dx = x - q.centerX(), dy = y - q.centerY(), d = (float) Math.hypot(dx, dy);
    if (d < q.width() * .085f) return 0;
    return side(dx, dy, cross);
  }

  // ---- For who hears the screen --------------------------------------------------------------------------------

  void say() {
    if (trial) return; // Who put them there says what they are.
    String s = told();
    setContentDescription(guide == null ? s : s + ". " + guide.told);
  }

  private String told() {
    int w = layout == null ? Walk.CROSS : layout.walk;
    if (layout == null || !layout.free) {
      return Walk.both(w) ? T.s("Controller: cross and stick on the left, buttons on the right, menu in the middle") : w == Walk.STICK ? T.s("Controller: stick on the left, buttons on the right, menu in the middle") : T.s("Controller: cross on the left, buttons on the right, menu in the middle");
    }
    StringBuilder s = new StringBuilder(Walk.both(w) ? T.s("Controller: cross and stick on the left; on the right,") : w == Walk.STICK ? T.s("Controller: stick on the left; on the right,") : T.s("Controller: cross on the left; on the right,"));
    for (Layout.Key b : layout.keys) if (b.on && b.kind == Layout.ROUND) s.append(' ').append(b.name).append(',');
    s.setLength(s.length() - 1);
    return s.toString();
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
