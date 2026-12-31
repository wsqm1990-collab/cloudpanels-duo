package os.cloudpanels.play;

import android.content.SharedPreferences;
import android.graphics.RectF;
import java.util.*;
import org.json.*;

/** Where each button of the screen is, how large, and what it presses: for one console, with the tablet upright or lying down. */
final class Layout {
  static final int CROSS = 0, ROUND = 1, PILL = 2, SMALL = 3, STICK = 4;
  /** What the buttons of the app itself do. */
  static final int MENU = 1, BACK = 2, FAST = 3, KEEP = 4, WHOLE = 5;

  static final class Key {
    final String id, name, icon;
    final int kind;
    /** The buttons of the console it holds down, one bit each. */
    final int bits;
    /** One of the app's. 0: it is of the console. */
    final int act;
    /** For the colour: which one of the right hand it is. */
    int order;
    /** The middle, as a part of the width and of the height; and how wide, in points. */
    float x, y, size;
    boolean on = true;
    /** One that he made, and which one of them it is. */
    Combo combo;
    int made = -1;
    /** Which one the engine was told of, the last time that it went down: the move to one side, or to the other. */
    int live;
    /** Since when it is down. */
    long since;
    /** It is down because of a finger that is on another one, and slid. */
    boolean slid;
    /** He hid it, and it shows only because it is the one that the control by sliding holds. */
    boolean lent;
    /** One that says what it does in this game, and whether it is the one of every moment. */
    Plan.Deed deed;
    boolean first;
    /** What he made of it. Null: nothing. */
    Dress.Look look;
    /** It was long and is round now, or the other way round: it may be over another one. */
    private boolean turned;
    /** What it is in the picture of the console as it was; and then how high it is, and the shape of one that goes around a corner. */
    Scene.Part part;
    float tall;
    float[] arc;

    Key(String id, int kind, String name, String icon, int bits, int act) {
      this.id = id;
      this.kind = kind;
      this.name = name;
      this.icon = icon;
      this.bits = bits;
      this.act = act;
    }

    /** One touch leaves it down. */
    boolean stays() {
      return deed != null && deed.stays;
    }

    /** The drawing on it. Empty: its letters. */
    String sign() {
      if (look != null && !look.sign.isEmpty()) return look.sign.equals(Dress.LETTERS) ? "" : look.sign;
      return deed != null ? deed.sign : "";
    }

    /** What is written on it: what he wrote, what his drawing is called, or how it came. */
    String label() {
      if (look != null && !look.name.isEmpty()) return look.name;
      return look != null && Signs.has(look.sign) ? Meaning.of(look.sign) : name;
    }

    /** Of the same attack, the weak, the medium or the strong one. */
    int strength() {
      return deed != null && (look == null || look.sign.isEmpty()) ? deed.strength : 0;
    }

    /** One button of the console, and only one: the thumb may be on it and on the one beside. */
    boolean alone() {
      return kind == ROUND && made < 0 && Integer.bitCount(bits) == 1;
    }

    /** Where the thumb walks: the cross, or the stick. */
    boolean walks() {
      return kind == CROSS || kind == STICK;
    }

    float high() {
      return tall > 0 ? tall : kind == PILL ? size * (size > 125 ? .32f : .345f) : size;
    }

    /** What it is for the finger. */
    int feel() {
      if (combo != null) return combo.steps.size() > 1 ? Feel.CHAIN : Feel.COMBO;
      if (deed != null) return deed.steps.size() > 1 || deed.way == Combo.AGAIN ? Feel.CHAIN : kind == SMALL ? Feel.MIDDLE : Integer.bitCount(deed.steps.get(0)) > 1 ? Feel.COMBO : Feel.FACE;
      if (act != 0) return Feel.OWN;
      if (kind == ROUND) return Feel.FACE;
      return (bits & (1 << Machine.L | 1 << Machine.R)) != 0 ? Feel.ABOVE : Feel.MIDDLE;
    }
  }

  final List<Key> keys = new ArrayList<>();
  /** The short cut of the control by sliding: two buttons under one finger. Null: there is none here. */
  Key pair;
  final Machine machine;
  final boolean land, six;
  /** The buttons float over the picture, with no console around them. */
  final boolean free;
  /** What each one does in this game. Null: they are the ones of the console, with their letters. */
  final Plan plan;
  /** The console as it was, around the picture. Null: another look. */
  final Scene scene;
  /** Of the scene on this screen: how many times as large it is, and where it begins. */
  float times = 1, left, above;
  /** What there is to walk with, as in Walk. */
  final int walk;
  private final String game;
  /** Where his thumbs rest, when he said it. */
  private final float[] hands;
  private final float w, h, top;
  /** How many buttons the game has, when it is one of an arcade. */
  private final int buttons;
  private final List<Combo> combos;
  /** What he made of the buttons of this game. Null: nothing, and they are the ones of every game of this console. */
  private final Dress dress;

  /** w, h: the screen, in points. top: where the picture ends, when the tablet is upright. */
  Layout(Machine m, boolean land, boolean six, float w, float h, float top, List<Combo> combos) {
    this(m, land, six, w, h, top, combos, false, null, "", null, Walk.CROSS, null, 6);
  }

  Layout(Machine m, boolean land, boolean six, float w, float h, float top, List<Combo> combos, boolean free, Plan plan, String game, float[] hands, int walk) {
    this(m, land, six, w, h, top, combos, free, plan, game, hands, walk, null, 6);
  }

  /**
   * free: they float. plan: of this game, or null. game: which one it is, for the place of each button to be only of it. hands: as in
   * rest(), or null. walk: as in Walk. dress: what he made of them, or null. buttons: how many the game has, when it is one of an arcade.
   */
  Layout(Machine m, boolean land, boolean six, float w, float h, float top, List<Combo> combos, boolean free, Plan plan, String game, float[] hands, int walk, Dress dress, int buttons) {
    machine = m;
    this.buttons = buttons;
    this.dress = free ? dress : null;
    this.walk = walk;
    this.free = free;
    this.plan = free ? plan : null;
    this.game = game;
    this.hands = free && hands != null && hands.length == 4 ? hands : null;
    this.land = land;
    this.six = six;
    this.w = w;
    this.h = h;
    this.top = top;
    this.combos = combos;
    scene = null;
    first(null);
  }

  /** The console as it was, whose buttons are where they were. buttons: how many the game has, when it is one of an arcade. */
  Layout(Machine m, Scene scene, boolean six, float w, float h, List<Combo> combos, int buttons) {
    machine = m;
    this.scene = scene;
    this.six = six;
    this.w = w;
    this.h = h;
    this.combos = combos;
    this.buttons = buttons;
    land = w > h;
    free = false;
    plan = null;
    dress = null;
    hands = null;
    game = "";
    walk = m == Machine.MAME ? Walk.STICK : Walk.CROSS;
    times = Math.min(w / scene.wide, h / scene.high);
    left = (w - scene.wide * times) / 2;
    above = (h - scene.high * times) / 2;
    top = above + scene.picture.bottom * times;
    was(buttons);
  }

  /** Each thing of the picture becomes something to press. */
  private void was(int buttons) {
    Machine.Knob[] f = machine.face(six), up = machine.shoulders();
    for (Scene.Part q : scene.parts) {
      Key k;
      int n = q.id.charAt(q.id.length() - 1) - '0';
      switch (q.kind) {
        case "cruz": k = new Key("cruz", CROSS, "", null, 0, 0); break;
        case "alavanca": k = new Key("alavanca", STICK, "", null, 0, 0); break;
        case "app": k = new Key(q.id, SMALL, "", null, 0, q.id.equals("menu") ? MENU : q.id.equals("volta") ? BACK : q.id.equals("rapido") ? FAST : WHOLE); break;
        default: {
          int bit;
          if (q.id.startsWith("m")) bit = n == 0 ? Machine.SELECT : Machine.START;
          else if (q.id.startsWith("o")) bit = up[n].bit;
          else if (machine == Machine.MAME) {
            // Up to three are one row. With four, two and two; and with more, the first three are above.
            int which = buttons <= 3 || scene.part("k3") == null ? n : buttons == 4 ? new int[] {0, 1, 9, 2, 3, 9}[n] : new int[] {3, 4, 5, 0, 1, 2}[n];
            if (which >= buttons) continue;
            bit = new int[] {Machine.B, Machine.A, Machine.Y, Machine.X, Machine.L, Machine.R}[which];
          } else bit = f[n].bit;
          k = new Key(q.id, q.id.startsWith("k") ? ROUND : PILL, name(bit), null, 1 << bit, 0);
          k.order = n;
        }
      }
      k.part = q;
      k.x = (left + q.x * times) / w;
      k.y = (above + q.y * times) / h;
      k.size = q.w * times;
      k.tall = q.h * times;
      if (q.arc != null) {
        k.arc = q.arc.clone();
        k.arc[0] = left + q.arc[0] * times;
        k.arc[1] = above + q.arc[1] * times;
        k.arc[2] *= times;
        k.arc[3] *= times;
      }
      keys.add(k);
    }
    int at = 0;
    for (int i = 0; i < combos.size() && at < scene.rooms.size(); i++) {
      Combo c = combos.get(i);
      float[] r = scene.rooms.get(at++);
      Key k = new Key(c.id, ROUND, c.label(machine, six), null, 0, 0);
      k.combo = c;
      k.made = i;
      k.x = (left + r[0] * times) / w;
      k.y = (above + r[1] * times) / h;
      k.size = r[2] * times;
      keys.add(k);
    }
  }

  /** What is written on the button that presses this. */
  private String name(int bit) {
    for (Machine.Knob[] some : new Machine.Knob[][] {machine.face(six), machine.shoulders(), machine.middle(six)}) for (Machine.Knob b : some) if (b.bit == bit) return b.name;
    return "";
  }

  Key get(String id) {
    for (Key k : keys) if (k.id.equals(id)) return k;
    return null;
  }

  // ---- For the control by sliding -------------------------------------------------------------------------------

  private static final String PAIR = "atalho";

  /** The button that presses this one and nothing else, for as long as the finger is on it. Null: there is none here. */
  Key alone(int bit) {
    Key hidden = null;
    for (Key k : keys)
      if (k.bits == bit && k.act == 0 && k.made < 0 && !k.walks() && !k.stays()) {
        if (k.on) return k;
        hidden = k;
      }
    return hidden;
  }

  /**
   * The short cut, as near as there is room to the button that is held: not over another one, nor over the picture, where it can be helped.
   * near: that button. picture: where the game is seen, in points. False: there is no room for it.
   */
  boolean pair(SharedPreferences p, String name, int bits, Key near, RectF picture) {
    Key k = new Key(PAIR, ROUND, name, null, bits, 0);
    if (scene == null) k = dressed(k);
    k.size = size(k.kind == PILL, land) * scale();
    if (scene != null) {
      // The photo of each controller has a few places for buttons that it did not have: the ones that he made come first.
      float[] best = null;
      double least = 1e9;
      for (int i = combos.size(); i < scene.rooms.size(); i++) {
        float[] r = scene.rooms.get(i);
        float x = left + r[0] * times, y = above + r[1] * times;
        double d = far(x, y, r[2] * times / 2, near, times);
        if (d >= least || x < w / 2) continue;
        least = d;
        best = r;
      }
      if (best != null) {
        k.x = (left + best[0] * times) / w;
        k.y = (above + best[1] * times) / h;
        k.size = best[2] * times;
        keys.add(pair = k);
        return true;
      }
    } else if (back(k, kept(p))) {
      k.on = true;
      keys.add(pair = k);
      return true;
    }
    float s = scale();
    for (int go = 0; go < 4; go++, k.size *= .9f)
      if (close(k, near, picture, (go == 0 ? 8 : 4) * s, go < 2)) {
        keys.add(pair = k);
        return true;
      }
    return false;
  }

  /** How good a place is for the short cut, the less the better: near the one that is held, and out of the ways where the thumb slides, and where it sees what is there. half: of how large it is. */
  private float far(float x, float y, float half, Key near, float s) {
    float dx = x - near.x * w, dy = y - near.y * h;
    boolean way = dx < 0 && Math.abs(dy) < half + 24 * s || dy < 0 && Math.abs(dx) < half + 24 * s;
    return (float) Math.hypot(dx, dy) + (way ? 90 * s : dx < 0 && dy < 0 ? 45 * s : 0);
  }

  /** The nearest place to that one, for the thumb that is on it. off: only where the picture is not. */
  private boolean close(Key k, Key near, RectF picture, float air, boolean off) {
    float s = scale(), a = k.size / 2, b = k.high() / 2, best = Float.MAX_VALUE, edge = 7 * s;
    for (float y = b + edge; y <= h - b - edge; y += 4 * s)
      for (float x = Math.max(a + edge, w * .4f); x <= w - a - edge; x += 4 * s) {
        float cost = far(x, y, Math.max(a, b), near, s);
        if (cost >= best || apart(k, x, y) < air) continue;
        if (off && x + a > picture.left && x - a < picture.right && y + b > picture.top && y - b < picture.bottom) continue;
        best = cost;
        k.x = x / w;
        k.y = y / h;
      }
    return best < Float.MAX_VALUE;
  }

  private Key put(Key k, float x, float y, float size) {
    Key d = dressed(k);
    d.x = x / w;
    d.y = y / h;
    d.size = d != k ? ROUNDED * scale() : size;
    keys.add(d);
    return d;
  }

  /** How wide a long one is, when it gets a drawing and becomes round. */
  static final float ROUNDED = 84;

  /** With what he made of it. A long one has no room for a drawing: with one, it is as round as the others. */
  private Key dressed(Key k) {
    if (dress != null) k.look = dress.of(k);
    if (k.look == null || k.sign().isEmpty() || k.kind != PILL) return k;
    Key r = new Key(k.id, ROUND, k.name, null, k.bits, k.act);
    r.order = k.order;
    r.on = k.on;
    r.combo = k.combo;
    r.made = k.made;
    r.deed = k.deed;
    r.look = k.look;
    r.turned = true;
    return r;
  }

  // ---- As it comes ------------------------------------------------------------------------------------------

  /** kept: as he left it. Null: as it comes. */
  private void first(JSONObject kept) {
    keys.clear();
    pair = null;
    if (plan != null) fan();
    else if (land) lying();
    else standing();
    List<Key> fresh = new ArrayList<>();
    for (Key k : keys) if (!back(k, kept)) fresh.add(k);
    // The long ones and the small ones give way to the thumbs, and not the other way round.
    List<Key> yields = new ArrayList<>();
    if (plan == null) for (Key k : fresh) if (k.on && (k.kind == PILL || k.kind == SMALL)) yields.add(k);
    for (Key k : yields) k.on = false;
    for (Key k : fresh) if (k.id.startsWith(LESS)) aside(k);
    for (Key k : yields) {
      k.on = true;
      beside(k);
    }
    List<Key> lost = mine(kept);
    if (plan != null && kept != null) {
      // The AI changed something, and he had moved the others: a new one does not go over them.
      float s = scale();
      for (Key k : fresh) if (k.on && k.kind == ROUND && apart(k, k.x * w, k.y * h) < 0) room(k, 5 * s, s);
    }
    if (plan != null) others(kept);
    for (Key k : keys) if (k.turned && k.on && apart(k, k.x * w, k.y * h) < 0) beside(k);
    settle(lost);
  }

  private float scale() {
    return land ? Math.min(1.1f, h / 600) : Math.min(1, w / 600);
  }

  /** The ones that he made, where he left them. What comes back are the ones that have no place yet. */
  private List<Key> mine(JSONObject kept) {
    float s = scale();
    List<Key> lost = new ArrayList<>();
    for (int i = 0; i < combos.size(); i++) {
      Combo c = combos.get(i);
      Key k = new Key(c.id, c.wide ? PILL : ROUND, c.label(machine, six), null, 0, 0);
      k.combo = c;
      k.made = i;
      k = dressed(k);
      k.size = size(k.kind == PILL, land) * s;
      // Where each button says what it does, the ones that are for every game of this console wait to be called.
      k.on = plan == null || c.only;
      if (back(k, kept)) keys.add(k);
      else lost.add(k);
    }
    return lost;
  }

  /** Where there is room. */
  private void settle(List<Key> lost) {
    float s = scale();
    for (Key k : lost) {
      if (!room(k, 7 * s, s)) {
        k.size *= .8f;
        if (!room(k, 2 * s, s)) room(k, -1000, s);
      }
      keys.add(k);
    }
  }

  /** Beside the right hand first, then beside the left one, and then below. air: how far from the others at least. */
  private boolean room(Key k, float air, float s) {
    float half = k.size / 2, tall = k.high() / 2, edge = 12 * s, step = 8 * s, best = Float.MAX_VALUE;
    float above = land ? 214 * s : top + (machine.shoulders().length > 0 ? 106 : 46) * s, below = h - (land ? 40 : 46) * s;
    for (float y = (land ? 0 : top) + tall + 4 * s; y <= h - tall - 6 * s; y += 2 * s)
      for (int side = 0; side < 2; side++)
        for (float in = 0; in <= w / 2; in += step) {
          float cost = Math.min(3 * Math.abs(y - above), 300 * s + 3 * Math.abs(y - below)) + in + side * 190 * s;
          if (air > 0 && cost >= best) break;
          float x = side == 0 ? w - half - edge - in : half + edge + in, apart = apart(k, x, y);
          if (air < 0) cost = -apart; // There is no room any more: the least crowded place.
          if (apart < air || cost >= best) continue;
          best = cost;
          k.x = x / w;
          k.y = y / h;
        }
    return best < Float.MAX_VALUE;
  }

  /** How far a button in this place would be from the one that is nearest. Less than zero: over it. */
  private float apart(Key k, float x, float y) {
    float near = 1000, tall = k.high() / 2, flat = k.size / 2 - tall;
    for (Key o : keys) {
      if (!o.on || o == k) continue;
      float t = o.high() / 2, dx = Math.max(0, Math.abs(x - o.x * w) - flat - (o.size / 2 - t)), dy = y - o.y * h;
      near = Math.min(near, (float) Math.sqrt(dx * dx + dy * dy) - tall - t);
    }
    return near;
  }

  static float size(boolean wide, boolean land) {
    return land ? wide ? 112 : 64 : wide ? 126 : 72;
  }

  /** The whole hand of buttons around one point. s: how large everything is; one: the size of a button. */
  /** The buttons of the right hand. A machine of the arcades has only the ones that its game used. */
  private Machine.Knob[] right() {
    Machine.Knob[] f = machine.face(six);
    if (machine != Machine.MAME || buttons >= f.length || six) return f;
    f = f.clone();
    Arrays.sort(f, (a, b) -> a.name.compareTo(b.name));
    return Arrays.copyOf(f, buttons);
  }

  private void face(float cx, float cy, float s) {
    Machine.Knob[] f = right();
    float[][] at;
    float size;
    switch (f.length) {
      case 1: at = new float[][] {{0, 0}}; size = 134; break;
      case 2: at = new float[][] {{-58, 31}, {58, -31}}; size = 112; break;
      case 3: at = new float[][] {{-88, 40}, {0, 2}, {88, -32}}; size = 94; break;
      case 4: at = new float[][] {{-66, 0}, {0, 64}, {66, 0}, {0, -64}}; size = 92; break;
      default: at = new float[][] {{-88, 74}, {0, 46}, {88, 18}, {-88, -26}, {0, -54}, {88, -82}}; size = 84;
    }
    for (int i = 0; i < f.length; i++) {
      if (machine == Machine.MAME && f[i].name.compareTo(String.valueOf(buttons)) > 0) continue; // The sixth, of a game of five.
      Key k = new Key("k" + i, ROUND, f[i].name, null, 1 << f[i].bit, 0);
      k.order = i;
      put(k, cx + at[i][0] * s, cy + at[i][1] * s, size * s);
    }
  }

  private void middle(float cx, float y, float apart, float size) {
    Machine.Knob[] m = machine.middle(six);
    for (int i = 0; i < m.length; i++) put(new Key("m" + i, PILL, m[i].name, null, 1 << m[i].bit, 0), cx + (i - (m.length - 1) / 2f) * apart, y, size);
  }

  private void standing() {
    float room = h - top, y = top + room * .47f, s = Math.min(1, w / 600);
    boolean shoulders = machine.shoulders().length > 0;
    Machine.Knob[] l = machine.shoulders();
    if (shoulders) y += 14 * s;
    if (hands == null) {
      walk(150 * s, y, 232 * s, s);
      face(w - 152 * s, y, s);
    } else hold(s);
    for (int i = 0; i < l.length; i++) put(new Key("o" + i, PILL, l[i].name, null, 1 << l[i].bit, 0), i % 2 == 0 ? 92 * s : w - 92 * s, top + 40 * s, 150 * s);
    // With two things to walk with, the second one is down there: these go up, under the ones of the app.
    middle(w / 2, Walk.both(walk) ? top + 98 * s : h - 86 * s, 128 * s, 112 * s);
    small(w / 2, top + 40 * s, 62 * s, 48 * s, false);
  }

  private void lying() {
    float s = Math.min(1.1f, h / 600), y = h * .655f;
    if (hands == null) {
      walk(132 * s, y, 216 * s, s);
      face(w - 138 * s, y, s * .94f);
    } else hold(s * .94f);
    Machine.Knob[] l = machine.shoulders();
    for (int i = 0; i < l.length; i++) put(new Key("o" + i, PILL, l[i].name, null, 1 << l[i].bit, 0), i % 2 == 0 ? 84 * s : w - 84 * s, 112 * s, 142 * s);
    Machine.Knob[] m = machine.middle(six);
    for (int i = 0; i < m.length; i++) put(new Key("m" + i, PILL, m[i].name, null, 1 << m[i].bit, 0), m.length == 1 || i == 1 ? w - 72 * s : 72 * s, h - 32 * s, 106 * s);
    small(w - 44 * s, 38 * s, 58 * s, 46 * s, true);
  }

  /** What he walks with and the letters where he said that his thumbs are. */
  private void hold(float s) {
    int n = right().length;
    float half = (n < 3 ? 116 : n == 3 ? 137 : 134) * s, one = 232 * s, above = land ? 0 : top + 72 * s;
    float[] room = steps(one, s);
    float cx = within(w - hands[0], w / 2, w - half - 4 * s), lx = within(hands[2], room[0] + 4 * s, w / 2), over = lx + room[1] + 5 * s - (cx - half);
    if (over > 0) {
      // Neither hand goes over the other.
      float back = Math.min(over, Math.max(0, lx - room[0] - 4 * s));
      lx -= back;
      cx = Math.min(w - half - 4 * s, cx + over - back);
    }
    walkers(lx, within(h - hands[3], above + room[0], h - room[2] - 4 * s), one, s);
    face(cx, within(h - hands[1], above + half, h - half - (land ? 62 : 110) * s), s);
  }

  // ---- What he walks with ------------------------------------------------------------------------------------------

  /** Before the name of the smaller one of the two: its place is not the one of when it is alone. */
  private static final String LESS = "segundo-";
  /** How wide the smaller one is, and to where it is from the large one: below and to the inside, as on the PlayStation. */
  static final float LESSER = 122;
  private static final double TO = Math.toRadians(38);

  /** How wide the large one is, for the room that is given to it. The cross of a console has its own dish around it. */
  private float wide(float size) {
    return size * (Walk.leads(walk) ? .78f : free ? .8f : Walk.both(walk) ? .9f : 1);
  }

  private float to(float size, float s) {
    return wide(size) / 2 + (LESSER / 2 + 4) * s;
  }

  /** How much room they take from the middle of the large one: to the outside and up; to the inside; and down. */
  private float[] steps(float size, float s) {
    float r = wide(size) / 2, d = to(size, s), l = LESSER * s / 2;
    return Walk.both(walk) ? new float[] {r, Math.max(r, d * (float) Math.cos(TO) + l), Math.max(r, d * (float) Math.sin(TO) + l)} : new float[] {r, r, r};
  }

  private Key walker(boolean stick, boolean less) {
    return new Key((less ? LESS : "") + (stick ? "alavanca" : "cruz"), stick ? STICK : CROSS, "", null, 0, 0);
  }

  /** The cross or the stick; or the two of them, with one where the thumb rests. */
  private void walkers(float x, float y, float size, float s) {
    boolean stick = Walk.leads(walk);
    float d = to(size, s);
    put(walker(stick, false), x, y, wide(size));
    if (Walk.both(walk)) put(walker(!stick, true), x + d * (float) Math.cos(TO), y + d * (float) Math.sin(TO), LESSER * s);
  }

  /** In the corner, where the thumb is without him having said it. */
  private void walk(float x, float y, float size, float s) {
    walkers(x + (free || Walk.leads(walk) ? size * .06f : Walk.both(walk) ? -size * .04f : 0), y, size, s);
  }

  /** The smaller one is over another button: it goes to the nearest place where there is none, on the side of the hand that walks. */
  private void aside(Key k) {
    float air = 3 * scale(), x0 = k.x * w, y0 = k.y * h;
    if (apart(k, x0, y0) >= .8f * air) return;
    for (int more = 0; more < 3; more++, k.size *= .88f) {
      float r = k.size / 2, best = Float.MAX_VALUE, bx = x0, by = y0, step = 6 * scale();
      for (float y = (land ? 0 : top) + r + air; y <= h - r - air; y += step)
        for (float x = r + air; x <= w * .62f; x += step) {
          float d = (float) Math.hypot(x - x0, y - y0);
          if (d >= best || apart(k, x, y) < air) continue;
          best = d;
          bx = x;
          by = y;
        }
      if (best == Float.MAX_VALUE) continue;
      k.x = bx / w;
      k.y = by / h;
      return;
    }
  }

  /** One that is under the hands goes to the nearest place where there is nothing. */
  private void beside(Key k) {
    float s = scale(), air = 3 * s, x0 = k.x * w, y0 = k.y * h, a = k.size / 2 + air, b = k.high() / 2 + air, best = Float.MAX_VALUE, bx = x0, by = y0;
    if (apart(k, x0, y0) >= .8f * air) return;
    for (float y = (land ? 0 : top) + b; y <= h - b; y += 6 * s)
      for (float x = a; x <= w - a; x += 6 * s) {
        float d = (float) Math.hypot(x - x0, y - y0);
        if (d >= best || apart(k, x, y) < air) continue;
        best = d;
        bx = x;
        by = y;
      }
    k.x = bx / w;
    k.y = by / h;
  }

  // ---- Around the thumb ---------------------------------------------------------------------------------------

  /**
   * From where the thumb rests: how far the others are, and how large each one is. In a tablet of seven inches, a hundred of these
   * points are fifteen millimetres: the first is 17 wide, the ones around it are 12 wide and 17 away, and the last ones, 11 and 29.
   */
  static final float NEAR = 112, FAR = 194, FIRST = 112, SECOND = 78, THIRD = 72, STICK_WIDE = 166;
  /** What the one to walk with asks for in the arrangement of the console, to be as wide as this here. */
  private static final float WALK = STICK_WIDE / .78f;
  /** In two rows, they are all of one size: with three in each one, and with two. */
  static final float EQUAL = 84, EQUAL_FEW = 92;
  /** The thumb goes most easily to the inside, and a little up. */
  private static final float EASY = 157, FIRST_OF_ALL = 172;

  /** Where the thumbs rest: the right one, in points from the right side and from below; the left one, from the left side and from below. */
  static float[] rest(boolean land, float w, float h, float top) {
    float s = land ? Math.min(1.1f, h / 600) : Math.min(1, w / 600), y = land ? h * .355f : (h - top) * .47f;
    return new float[] {118 * s, y, 140 * s, y};
  }

  /** So many places around a point, in degrees, the easiest first. step: from one to the next. */
  private static List<Float> turns(int n, float step) {
    List<Float> l = new ArrayList<>();
    for (int i = 0; i < n; i++) l.add(EASY + step * ((n - 1) / 2f - i));
    Collections.sort(l, (x, y) -> Float.compare(Math.abs(x - FIRST_OF_ALL), Math.abs(y - FIRST_OF_ALL)));
    return l;
  }

  /** The ones of one hand, by how far they are from the thumb and how large, and how much room they take to each side of it. */
  private static final class Bunch {
    final List<Plan.Deed> deeds = new ArrayList<>();
    final List<float[]> spots = new ArrayList<>();
    float left, right, up, down;

    /** size: of what is under the thumb itself. */
    Bunch(float size) {
      left = right = up = down = size / 2;
    }

    void add(List<Plan.Deed> l, float far, float size, List<Float> turns) {
      for (int i = 0; i < l.size(); i++) {
        double a = Math.toRadians(turns.get(i));
        add(l.get(i), (float) Math.cos(a) * far, -(float) Math.sin(a) * far, size);
      }
    }

    void add(Plan.Deed d, float x, float y, float size) {
      float r = size / 2;
      deeds.add(d);
      spots.add(new float[] {x, y, size});
      left = Math.max(left, r - x);
      right = Math.max(right, x + r);
      up = Math.max(up, r - y);
      down = Math.max(down, y + r);
    }
  }

  /** Two rows of equal ones, the first ones above, each row going up to the outside, as the thumb does. */
  private static List<float[]> rows(int n) {
    List<float[]> l = new ArrayList<>();
    int above = (n + 1) / 2;
    float step = n < 5 ? 100 : 88;
    for (int i = 0; i < n; i++) {
      boolean up = i < above;
      float x = ((up ? i : i - above) - ((up ? above : n - above) - 1) / 2f) * step;
      l.add(new float[] {x, (up ? -50 : 50) - x * .32f, n < 5 ? EQUAL_FEW : EQUAL});
    }
    return l;
  }

  /** Between the two, or halfway when they do not leave any room. */
  private static float within(float v, float a, float b) {
    return a > b ? (a + b) / 2 : bound(v, a, b);
  }

  /**
   * One for each thing to do, in the order in which the thumb needs them: the first is large and right where the thumb rests, neither at
   * the bottom nor in the corner, where it would have to bend; the next five are around it; and the others, around those. Or two rows of
   * equal ones, with the thumb in the middle of them.
   */
  private void fan() {
    float s = scale(), air = 5 * s;
    List<Plan.Deed> near = new ArrayList<>(), far = new ArrayList<>(), left = new ArrayList<>(), small = new ArrayList<>();
    Plan.Deed first = null;
    for (Plan.Deed d : plan.deeds(Walk.stick(walk)))
      if (d.reach == 0) first = d;
      else (Plan.middle(machine, six, d) ? small : d.left ? left : d.reach == 1 ? near : far).add(d);
    Bunch hand = new Bunch(plan.rows ? 0 : FIRST * s), other = new Bunch(wide(WALK * s));
    float[] room = steps(WALK * s, s);
    other.right = room[1];
    other.down = room[2];
    if (plan.rows) {
      List<float[]> at = rows(near.size());
      for (int i = 0; i < at.size(); i++) hand.add(near.get(i), at.get(i)[0] * s, at.get(i)[1] * s, at.get(i)[2] * s);
      hand.right += 24 * s; // Too close to the side of the screen, the thumb has to bend for the last ones.
    } else hand.add(near, NEAR * s, SECOND * s, turns(near.size(), near.size() < 5 ? 48 : 45));
    boolean few = plan.rows && near.size() < 5;
    hand.add(far, (few ? 162 : FAR) * s, THIRD * s, turns(far.size(), few ? 28 : 24));
    // The other hand has the stick, and only reaches what is above it.
    other.add(left, 131 * s, THIRD * s, Arrays.asList(90f, 53f, 127f));
    // Where the thumbs are, but with room around for all of them, and without one hand over the other.
    float[] at = hands == null ? rest(land, w, h, top) : hands;
    float above = land ? air : top + 72 * s, most = w * .36f; // No thumb rests farther than this.
    float cx = within(w - Math.min(most, at[0]), hand.left + air, w - hand.right - air), cy = within(h - at[1], above + hand.up, h - hand.down - air);
    float lx = within(Math.min(most, at[2]), other.left + air, w - other.right - air), ly = within(h - at[3], above + other.up, h - other.down - air);
    float over = lx + other.right + air - (cx - hand.left);
    if (over > 0) {
      float back = Math.min(over, Math.max(0, lx - other.left - air));
      lx -= back;
      cx = Math.min(w - hand.right - air, cx + over - back);
    }
    walkers(lx, ly, WALK * s, s);
    if (first != null) put(deed(first, ROUND), cx, cy, FIRST * s).first = true;
    for (int i = 0; i < hand.deeds.size(); i++) {
      Key k = put(deed(hand.deeds.get(i), ROUND), cx + hand.spots.get(i)[0], cy + hand.spots.get(i)[1], hand.spots.get(i)[2]);
      k.first = plan.rows && i < (near.size() + 1) / 2; // One row in the colour of the game, to tell it from the other.
    }
    for (int i = 0; i < other.deeds.size(); i++) put(deed(other.deeds.get(i), ROUND), lx + other.spots.get(i)[0], ly + other.spots.get(i)[1], other.spots.get(i)[2]);
    // The ones of the app, and the ones of the middle of the console, go above, out of the way of the thumbs.
    int from = keys.size();
    small(land ? w - 42 * s : w / 2, land ? 34 * s : top + 40 * s, (land ? 54 : 62) * s, (land ? 46 : 48) * s, land);
    Machine.Knob[] m = machine.middle(six);
    for (int i = m.length - 1; i >= 0; i--) {
      Plan.Deed d = null;
      for (Plan.Deed q : small) if (q.steps.get(0) == 1 << m[i].bit) d = q;
      Key k = d != null ? deed(d, SMALL) : new Key("m" + i, SMALL, m[i].name, null, 1 << m[i].bit, 0);
      // The last one begins the game: without it many do not leave the first picture.
      k.on = d != null || i == m.length - 1 && (first == null || first.bits() != k.bits);
      put(k, land ? w - 42 * s : i == m.length - 1 ? w - 46 * s : 46 * s, land ? (i == m.length - 1 ? 148 : 210) * s : top + 40 * s, 56 * s);
    }
    // With the hands high, the thumbs are where these were: they go to the nearest place along the edge.
    if (land) for (Key k : keys.subList(from, keys.size())) if (k.on && apart(k, k.x * w, k.y * h) < 3 * s) edge(k, s);
  }

  /** The nearest free place along the three sides that are above the hands. */
  private void edge(Key k, float s) {
    float r = k.size / 2 + 8 * s, best = Float.MAX_VALUE, x0 = k.x * w, y0 = k.y * h, bx = x0, by = y0;
    for (int side = 0; side < 3; side++)
      for (float t = r; t <= (side == 1 ? w : h) - r; t += 6 * s) {
        float x = side == 0 ? w - r : side == 1 ? w - t : r, y = side == 1 ? r : t, cost = Math.abs(x - x0) + Math.abs(y - y0);
        if (cost >= best || apart(k, x, y) < 4 * s) continue;
        best = cost;
        bx = x;
        by = y;
      }
    k.x = bx / w;
    k.y = by / h;
  }

  private Key deed(Plan.Deed d, int kind) {
    Key k = new Key(d.id(), kind, d.label, null, d.bits(), 0);
    k.deed = d;
    if (!d.plain()) k.made = plan.at(d, combos.size());
    return k;
  }

  /** The buttons of the console that the plan forgot, or that the game does not use: hidden, but at hand. */
  private void others(JSONObject kept) {
    int used = plan.far;
    for (Plan.Deed d : plan.deeds) if (d.steps.size() == 1) for (int b : d.steps) if (Integer.bitCount(b) == 1) used |= b;
    float s = scale();
    for (Machine.Knob[] some : new Machine.Knob[][] {right(), machine.shoulders()})
      for (Machine.Knob b : some) {
        if ((used & 1 << b.bit) != 0) continue;
        Key k = dressed(new Key("o" + b.bit, ROUND, b.name, null, 1 << b.bit, 0));
        k.size = 66 * s;
        k.on = false;
        if (!back(k, kept) && !room(k, 5 * s, s)) room(k, -1000, s);
        keys.add(k);
      }
  }

  /** The ones of the app: only the game or what was around it, back in time, the menu, faster; and a quick save, for who wants it. */
  private void small(float x, float y, float apart, float size, boolean corner) {
    Key back = new Key("volta", SMALL, "", "tras", 0, BACK), menu = new Key("menu", SMALL, "", "menu", 0, MENU), fast = new Key("rapido", SMALL, "", "frente", 0, FAST), keep = new Key("salva", SMALL, "", "salva", 0, KEEP);
    Key whole = new Key("tela", SMALL, "", free ? "tv" : "cheia", 0, WHOLE);
    if (plan != null && corner) {
      // One below the other, beside the picture and not over it.
      put(menu, x, y, size);
      put(fast, x, y + apart, size);
      put(back, w - x, y, size);
      put(whole, w - x, y + apart, size);
      put(keep, w - x, y + 2 * apart, size);
    } else if (corner) {
      put(menu, x, y, size);
      put(fast, x - apart, y, size);
      put(back, 44 * size / 46, y, size);
      put(whole, 44 * size / 46 + apart, y, size);
      put(keep, 44 * size / 46 + 2 * apart, y, size);
    } else {
      put(whole, x - 1.5f * apart, y, size);
      put(back, x - .5f * apart, y, size);
      put(menu, x + .5f * apart, y, size);
      put(fast, x + 1.5f * apart, y, size);
      put(keep, x, y + apart, size);
    }
    keep.on = false;
  }

  static final int TRIAL_WIDE = 552, TRIAL_HIGH = 216;

  /** One of each kind side by side, only to be felt: the cross, the right hand and, between them, one of each of the others. */
  static Layout trial(Machine m, float w, float h) {
    Layout l = new Layout(m, true, false, w, h, 0, new ArrayList<>());
    l.keys.clear();
    float s = Math.min(w / TRIAL_WIDE, h / TRIAL_HIGH), y = h / 2;
    Machine.Knob[] f = m.face(false), up = m.shoulders(), mid = m.middle(false);
    float half = (f.length == 1 ? 67 : f.length == 3 ? 135 : 112) * .78f, right = w - (half + 24) * s;
    l.put(new Key("cruz", CROSS, "", null, 0, 0), 106 * s, y, 160 * s);
    l.face(right, y, .78f * s);
    float from = 194 * s, to = right - (half + 6) * s, x = (from + to) / 2, room = Math.min(170 * s, to - from);
    boolean two = up.length > 0;
    if (two) for (int i = 0; i < 2; i++) l.put(new Key("o" + i, PILL, up[i].name, null, 1 << up[i].bit, 0), x + (i - .5f) * room / 2, y - 68 * s, room / 2 - 5 * s);
    Machine.Knob start = mid[mid.length - 1];
    l.put(new Key("m0", PILL, start.name, null, 1 << start.bit, 0), x, y - (two ? 14 : 40) * s, Math.min(room, 104 * s));
    Combo c = Combo.fresh();
    c.steps.add(two ? 1 << up[0].bit | 1 << f[f.length - 1].bit : f.length > 1 ? 1 << f[0].bit | 1 << f[1].bit : 1 << Machine.UP | 1 << f[0].bit);
    Key k = new Key(c.id, ROUND, c.label(m, false), null, 0, 0);
    k.combo = c;
    k.made = 0;
    l.put(k, x, y + (two ? 50 : 32) * s, 70 * s);
    return l;
  }

  // ---- As he left it -------------------------------------------------------------------------------------------

  private String name() {
    return "botoes-" + (plan != null || dress != null ? "livre-" + game : (free ? "livre-" : "") + many(machine, six, buttons)) + (land ? "-deitado" : "-pe");
  }

  /** The consoles whose games have the same buttons, and so the same places for them. */
  private static String many(Machine m, boolean six, int buttons) {
    return m.id + (six ? "-seis" : m == Machine.MAME && buttons < 4 ? "-" + buttons : "");
  }

  /** From now on this game has its own places: they begin as the ones of the other games of this console, where he may have moved them. */
  static void own(SharedPreferences p, Machine m, boolean six, int buttons, String game) {
    SharedPreferences.Editor e = p.edit();
    for (String side : new String[] {"-deitado", "-pe"}) {
      String s = p.getString("botoes-livre-" + many(m, six, buttons) + side, null);
      if (s != null && !p.contains("botoes-livre-" + game + side)) e.putString("botoes-livre-" + game + side, s);
    }
    e.commit();
  }

  /** Every button of this game goes back to where it came. */
  static void forgetAll(SharedPreferences p, String game) {
    p.edit().remove("botoes-livre-" + game + "-deitado").remove("botoes-livre-" + game + "-pe").commit();
  }

  void load(SharedPreferences p) {
    if (scene == null) first(kept(p));
  }

  private JSONObject kept(SharedPreferences p) {
    try {
      String s = p.getString(name(), null);
      return s == null ? null : new JSONObject(s);
    } catch (JSONException broken) {
      android.util.Log.w("duo", "botoes", broken);
      return null;
    }
  }

  /** The button goes to where he left it. False: he never touched this one. */
  private boolean back(Key k, JSONObject kept) {
    JSONArray a = kept == null ? null : kept.optJSONArray(k.id);
    if (a == null && kept != null && k.walks() && !k.id.startsWith(LESS)) {
      // He had taken the other one there: that is where his thumb is.
      a = kept.optJSONArray(k.kind == STICK ? "cruz" : "alavanca");
      if (a == null || a.length() < 4) return false;
      float one = free ? .975f : .78f;
      k.x = bound((float) a.optDouble(0, .5), 0, 1);
      k.y = bound((float) a.optDouble(1, .5), 0, 1);
      k.size = bound((float) a.optDouble(2, 160) * (k.kind == STICK ? one : 1 / one), 30, 420);
      return true;
    }
    if (a == null || a.length() < 4) return false;
    k.x = bound((float) a.optDouble(0, .5), 0, 1);
    k.y = bound((float) a.optDouble(1, .5), 0, 1);
    k.on = a.optInt(3, 1) != 0;
    // Before each one could have a drawing, only the combos could be long or round: the others were always as they came.
    boolean was = a.length() > 5 ? a.optInt(5) == PILL : k.combo != null ? a.optInt(4, 0) == 1 : k.look != null && k.kind == ROUND && long_(k.bits);
    k.turned = !k.walks() && was != (k.kind == PILL);
    if (!k.turned) k.size = bound((float) a.optDouble(2, 90), 30, 420);
    else {
      // It was round and is long now, or the other way round: it has the size of its kind, whole on the screen.
      k.x = bound(k.x, (k.size / 2 + 6) / w, 1 - (k.size / 2 + 6) / w);
      k.y = bound(k.y, (k.high() / 2 + 4) / h, 1 - (k.high() / 2 + 4) / h);
    }
    return true;
  }

  /** Whether the console has it as a long button: the ones above, and the ones of the middle. */
  private boolean long_(int bits) {
    for (Machine.Knob[] some : new Machine.Knob[][] {machine.shoulders(), machine.middle(six)}) for (Machine.Knob b : some) if (1 << b.bit == bits) return true;
    return false;
  }

  /** The ones that are not here, because they are of another game of this console, stay where they were. */
  void save(SharedPreferences p) {
    if (scene != null) return;
    try {
      JSONObject o = kept(p);
      if (o == null) o = new JSONObject();
      for (Key k : keys) o.put(k.id, new JSONArray().put(round(k.x)).put(round(k.y)).put(round(k.size)).put(k.on && !k.lent ? 1 : 0).put(k.combo != null && k.combo.wide ? 1 : 0).put(k.kind));
      p.edit().putString(name(), o.toString()).commit();
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
  }

  void reset(SharedPreferences p) {
    JSONObject o = kept(p);
    if (o != null) {
      for (Key k : keys) o.remove(k.id);
      // Also of what he does not walk with now: it would take the other one to where it was.
      for (String id : new String[] {"cruz", "alavanca", LESS + "cruz", LESS + "alavanca"}) o.remove(id);
      p.edit().putString(name(), o.toString()).commit();
    }
    first(null);
  }

  /** One that he made and does not want any more leaves every place that it had. */
  static void forget(SharedPreferences p, String id) {
    SharedPreferences.Editor e = p.edit();
    for (Map.Entry<String, ?> x : p.getAll().entrySet())
      if (x.getKey().startsWith("botoes-"))
        try {
          JSONObject o = new JSONObject(String.valueOf(x.getValue()));
          if (o.remove(id) != null) e.putString(x.getKey(), o.toString());
        } catch (JSONException broken) {
          android.util.Log.w("duo", "botoes", broken);
        }
    e.commit();
  }

  private static double round(float v) {
    return Math.round(v * 10000) / 10000.0;
  }

  static float bound(float v, float a, float b) {
    return v < a ? a : v > b ? b : v;
  }
}
