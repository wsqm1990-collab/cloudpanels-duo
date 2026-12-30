package os.cloudpanels.cloude;

import android.view.MotionEvent;

/**
 * Tells the pen, the fingers and the side of the hand apart, for the sheets where one draws and writes. To this screen a
 * pen without a battery is one more finger: of each contact it only says where it is and, more or less, how wide. And every
 * contact looks thin when it comes, for it spreads only after. So nothing is decided by how wide one is as it lands, and no
 * width by itself makes a contact useless for a gesture. What counts is when each of them came, which of them moves, and how
 * wide they have become beside the pen that is always used. Until that is known nothing is lost: the way of each one is kept.
 */
public final class Hand {
  public interface Sheet {
    /** Contact i starts to draw. False: it may not, here and now. */
    boolean start(MotionEvent e, int i);

    /** The same, but it has been on the sheet for a moment: n points, the first where it came down. */
    boolean from(MotionEvent e, int i, float[] x, float[] y, long[] t, int n);

    /** The one that draws did also this, from point k to n, while it was not clear what it was. */
    void more(MotionEvent e, int i, float[] x, float[] y, long[] t, int k, int n);

    void draw(MotionEvent e, int i);

    /** It goes up, and what it drew stays. */
    void lift(MotionEvent e, int i);

    /** What was being drawn never was. */
    void drop();

    /** A quick touch of the pen at x, y, known only now. */
    void dot(float x, float y);

    /** A second finger came while the first one draws. True: it was for the sheet, and it is not a gesture. */
    boolean second(MotionEvent e, int i);

    /** Whether two contacts are a gesture whatever they look like: something is being moved, or the hand is not looked after. */
    boolean open();

    /**
     * Two fingers hold the sheet, by where each of them landed. It moves with them from the first moment, while it may still be only a touch
     * of the two: then comes back().
     */
    void grip(float ax, float ay, float bx, float by);

    void pinch(MotionEvent e, int i, int j);

    /** They had not come to hold it: it is where it was before grip. */
    void back();

    /** One of the two goes up. ms: how long they held it. */
    void loose(MotionEvent e, int i, int j, long ms);

    /** A quick touch of so many fingers together. */
    void tap(int fingers);

    /** Three fingers or more, together, went so far from where they came. */
    void swipe(int fingers, float dx, float dy);

    /** Calls tick() after so long. */
    void wake(long ms);
  }

  /** Only for the screen where the touch is tried: what was understood. */
  public interface Heard {
    void heard(String what);
  }

  /** DRAW: one draws. TWO: two came together, and hold the sheet as soon as they move. MAYBE: the second one came later, not clear for what. TAP: one of two is up already. MORE: three or more. REST: nobody draws. GONE: nothing until all are up. */
  private static final int NONE = 0, DRAW = 1, TWO = 2, MAYBE = 3, TAP = 4, MORE = 5, REST = 6, GONE = 7;

  private static final int MOST = 32, WAY = 160;
  /** After so long a contact is as wide as it is. */
  private static final int SETTLED = 55;
  private final Sheet sheet;
  private final float dp;
  /** How wide the pen that is used here looks, and how many strokes said so. */
  public float usual;
  public int known;
  /** Whether the hand may rest on the sheet. */
  public boolean guard = true;
  public Heard heard;
  /** The thinnest and the widest that this screen has said: if they are the same, it does not know. */
  private float thinnest = Float.MAX_VALUE, widest;

  private int state = NONE, one = -1, two = -1, watch = -1, most, came, tapped, strangers;
  private long first, twoAt, tapAt, moreAt, alone;
  private boolean moved, swiped, dotted, brushed;
  /** The sheet already goes with the two fingers, and it is not sure yet that they hold it. */
  private boolean leaning;
  /** The one that was drawing when the second came has its stroke on the sheet still, up to this point of its way. */
  private boolean begun;
  private int kept;
  private float dotX, dotY, sizes;
  private int counted;
  // Of each contact, by its number: where and when it came, how far it has been, how wide it got, the way it went.
  private final float[] x = new float[MOST], y = new float[MOST], nowX = new float[MOST], nowY = new float[MOST], far = new float[MOST], wide = new float[MOST], markX = new float[MOST], markY = new float[MOST];
  private final long[] at = new long[MOST];
  private final boolean[] pen = new boolean[MOST];
  private final float[][] wayX = new float[MOST][], wayY = new float[MOST][];
  private final long[][] wayT = new long[MOST][];
  private final int[] way = new int[MOST];

  public Hand(Sheet s, float density) {
    sheet = s;
    dp = density;
  }

  public static final int PEN = 0, FINGER = 1, PALM = 2;

  /** What the contact with this number looks like by now. */
  public int looks(int id) {
    int k = id & MOST - 1;
    return fine(k) ? PEN : broad(k) ? PALM : FINGER;
  }

  /** The widest it has been. */
  public float wide(int id) {
    return wide[id & MOST - 1];
  }

  /** Whatever it was doing stops, and nothing more happens until the hand is up. */
  public void stop() {
    leaning = false;
    if (state != NONE) state = GONE;
  }

  public void forget() {
    known = 0;
    usual = 0;
  }

  // ---- What each contact looks like --------------------------------------------------------------

  /** Some screens say the same width for everything, and then it means nothing. */
  private float width(MotionEvent e, int i) {
    float w = Math.max(0, e.getTouchMajor(i));
    if (w > 0) {
      thinnest = Math.min(thinnest, w);
      widest = Math.max(widest, w);
    }
    return widest > thinnest * 1.25f ? w : 0;
  }

  private boolean knows() {
    return known >= 3 && widest > thinnest * 1.25f;
  }

  private static float len(float a, float b) {
    return (float) Math.sqrt(a * a + b * b);
  }

  private static int id(MotionEvent e, int i) {
    return e.getPointerId(i) & MOST - 1;
  }

  private void note(MotionEvent e, int i) {
    int k = id(e, i);
    x[k] = nowX[k] = markX[k] = e.getX(i);
    y[k] = nowY[k] = markY[k] = e.getY(i);
    at[k] = e.getEventTime();
    far[k] = 0;
    wide[k] = width(e, i);
    pen[k] = e.getToolType(i) == MotionEvent.TOOL_TYPE_STYLUS;
    if (wayX[k] == null) {
      wayX[k] = new float[WAY];
      wayY[k] = new float[WAY];
      wayT[k] = new long[WAY];
    }
    way[k] = 0;
    pass(k, x[k], y[k], at[k]);
  }

  private void pass(int k, float px, float py, long t) {
    if (way[k] == WAY) return;
    wayX[k][way[k]] = px;
    wayY[k][way[k]] = py;
    wayT[k][way[k]++] = t;
  }

  /** but: the one that has just come. */
  private void follow(MotionEvent e, int but) {
    boolean undecided = state == TWO && !moved || state == MAYBE || state == MORE || state == TAP;
    for (int i = 0; i < e.getPointerCount(); i++) {
      if (i == but) continue;
      int k = id(e, i);
      // Once it draws or holds the sheet, its way is no longer needed.
      if (undecided || e.getEventTime() - at[k] < 400) {
        for (int h = 0; h < e.getHistorySize(); h++) pass(k, e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h));
        pass(k, e.getX(i), e.getY(i), e.getEventTime());
      }
      nowX[k] = e.getX(i);
      nowY[k] = e.getY(i);
      far[k] = Math.max(far[k], len(nowX[k] - x[k], nowY[k] - y[k]));
      wide[k] = Math.max(wide[k], width(e, i));
    }
  }

  /** As thin as the pen that is always used. */
  private boolean fine(int k) {
    return pen[k] || knows() && wide[k] <= usual * 1.5f + 1;
  }

  /** Too wide for a finger, on a screen that says how wide things are. */
  private boolean broad(int k) {
    return guard && !pen[k] && wide[k] > (knows() ? Math.max(usual * 3.2f, Math.min(84 * dp, usual * 5.5f)) : 84 * dp);
  }

  /** So wide that it does not draw even alone. */
  private boolean palm(int k) {
    return broad(k) && wide[k] > (knows() ? Math.max(usual * 4, Math.min(100 * dp, usual * 6.5f)) : 100 * dp);
  }

  /** Of a pen and the hand that holds it, which one is the pen. Below zero: they do not look like that, or it is too soon to tell. */
  private int nib(int a, int b, long now) {
    if (!guard) return -1;
    if (pen[a] != pen[b]) return pen[a] ? a : b;
    if (now - at[a] < SETTLED || now - at[b] < SETTLED) return -1;
    int thin = wide[a] < wide[b] ? a : b, big = thin == a ? b : a;
    if (wide[thin] <= 0) return -1;
    if (knows()) return fine(thin) && wide[big] > usual * 3.2f ? thin : -1;
    return wide[big] > 70 * dp && wide[big] > wide[thin] * 2.4f ? thin : -1;
  }

  private float since(int k) {
    return len(nowX[k] - markX[k], nowY[k] - markY[k]);
  }

  private void mark(int k) {
    markX[k] = nowX[k];
    markY[k] = nowY[k];
  }

  private void say(String s) {
    if (heard != null) heard.heard(s);
  }

  // ---- What it does ------------------------------------------------------------------------------

  private void draws(MotionEvent e, int i) {
    one = id(e, i);
    two = watch = -1;
    sizes = counted = 0;
    state = sheet.start(e, i) ? DRAW : REST;
  }

  private void back() {
    if (!leaning) return;
    leaning = false;
    sheet.back();
  }

  /** It was drawing all along, since it came down. */
  private void drew(MotionEvent e, int k) {
    back();
    int i = e.findPointerIndex(k);
    boolean on = begun && k == one;
    begun = false;
    if (i < 0) {
      sheet.drop();
      state = REST;
      return;
    }
    two = watch = -1;
    say(T.s("The pen, with the hand beside it"));
    if (on) {
      sheet.more(e, i, wayX[k], wayY[k], wayT[k], kept, way[k]);
      state = DRAW;
      return;
    }
    sheet.drop();
    one = k;
    sizes = counted = 0;
    state = sheet.from(e, i, wayX[k], wayY[k], wayT[k], way[k]) ? DRAW : REST;
  }

  /** Two that came together. What the first one drew waits, until it is clear what they are. */
  private void together(MotionEvent e, int a, int b) {
    begun = state == DRAW;
    kept = way[a];
    one = a;
    two = b;
    watch = -1;
    moved = leaning = false;
    twoAt = e.getEventTime();
    mark(a);
    mark(b);
    state = TWO;
  }

  /** The sheet goes with the two, from where they landed: whatever they did until now is not lost, and nobody waits to be sure. */
  private void lean(MotionEvent e, int i, int j) {
    if (!leaning && !moved) {
      sheet.drop();
      begun = false;
      sheet.grip(markX[one], markY[one], markX[two], markY[two]);
      leaning = true;
    }
    sheet.pinch(e, i, j);
  }

  private void grips(MotionEvent e) {
    int i = e.findPointerIndex(one), j = e.findPointerIndex(two);
    if (i < 0 || j < 0) return;
    state = TWO;
    lean(e, i, j);
    moved = true;
    leaning = false;
    say(T.s("Two fingers hold the canvas"));
  }

  /** Whether the two that came together already look like fingers, and not like a pen with the hand that holds it. */
  private boolean fingers(long now) {
    if (sheet.open()) return true;
    if (pen[one] || pen[two] || broad(one) || broad(two)) return false;
    boolean old = now - at[one] >= SETTLED && now - at[two] >= SETTLED;
    // What is wider than the pen is not the pen: that is known at once, for nothing gets thinner.
    if (knows()) return fine(one) == fine(two) && (old || !fine(one));
    return old;
  }

  /** Everything that the screen says about the hand goes through here. */
  public void touch(MotionEvent e) {
    int act = e.getActionMasked(), i = e.getActionIndex();
    long now = e.getEventTime();
    switch (act) {
      case MotionEvent.ACTION_DOWN:
        back();
        if (state != NONE) sheet.drop(); // The end of the last one was never told.
        begun = false;
        most = came = 1;
        first = now;
        one = two = watch = -1;
        tapped = 0;
        dotted = false;
        note(e, i);
        if (palm(id(e, i))) {
          one = id(e, i);
          state = REST;
        } else draws(e, i);
        break;
      case MotionEvent.ACTION_POINTER_DOWN:
        follow(e, i);
        note(e, i);
        most = Math.max(most, e.getPointerCount());
        came++;
        if (state == TAP && !dotted && !brushed && now - first < 330) {
          // One finger after the other, very fast: the first one is up before the last one comes.
          state = MORE;
          moreAt = now;
          alone = 0;
          swiped = false;
          one = two = -1;
          break;
        }
        if (state == TAP) settle(false);
        if (e.getPointerCount() == 2) second(e, i, now);
        else third(e, i, now);
        break;
      case MotionEvent.ACTION_MOVE:
        follow(e, -1);
        move(e, now);
        break;
      case MotionEvent.ACTION_POINTER_UP:
      case MotionEvent.ACTION_UP:
        follow(e, -1);
        up(e, i, now, act == MotionEvent.ACTION_UP);
        break;
      case MotionEvent.ACTION_CANCEL:
        back();
        sheet.drop();
        if (state == TWO && moved) sheet.loose(e, -1, -1, now - twoAt);
        state = NONE;
        break;
      default:
        break;
    }
  }

  /** Time went by without anything moving. */
  public void tick(long now) {
    if (state == TAP && now - tapAt >= 320) settle(false);
  }

  private void second(MotionEvent e, int i, long now) {
    int k = id(e, i);
    if (state == GONE || state == TWO || state == MAYBE || state == MORE) return;
    if (state == DRAW) {
      if (sheet.second(e, i)) return;
      if (sheet.open()) {
        together(e, one, k);
        return;
      }
      long late = now - at[one];
      if (far[one] > 12 * dp) {
        // A stroke under way goes on. But the first finger of a gesture may have left a little before the second one came.
        if (late < (fine(one) && knows() ? 170 : 300)) {
          watch = k;
          mark(one);
        }
        return;
      }
      if (late < (fine(one) && knows() ? 170 : 330)) {
        together(e, one, k);
        return;
      }
      maybe(k);
      return;
    }
    // Something rests on the sheet: the side of the hand, or a finger that may not draw now.
    int other = -1;
    for (int n = 0; n < e.getPointerCount(); n++) if (n != i) other = id(e, n);
    if (state == REST && other >= 0 && now - at[other] < 300) together(e, other, k);
    else draws(e, i);
  }

  /** One more came, late, and the one that draws has hardly moved. */
  private void maybe(int k) {
    state = MAYBE;
    begun = true;
    kept = way[one];
    two = k;
    mark(one);
  }

  private void third(MotionEvent e, int i, long now) {
    int k = id(e, i), n = e.getPointerCount();
    if (state == GONE || state == TWO && moved || state == DRAW && far[one] > 12 * dp) return;
    if (state == DRAW && now - at[one] > 330 || state == MAYBE) {
      // What was drawing has not moved. If it is not the pen, it is one more part of the hand that rests.
      boolean rests = knows() && !fine(one);
      if (state == MAYBE ? now - at[two] > 330 && (rests || !knows()) : rests) {
        sheet.drop();
        begun = false;
        draws(e, i);
      } else if (state == DRAW) maybe(k);
      return;
    }
    back();
    boolean resting = state == REST;
    for (int q = 0; q < n; q++) resting &= q == i || now - at[id(e, q)] > 250;
    if (resting || (state == MORE ? !swiped && now - moreAt > 450 : now - first > 700)) {
      // What rests on the sheet for a while is the hand. Now comes the pen, or one more part of the hand beside it.
      if (state != DRAW) {
        sheet.drop();
        begun = false;
        draws(e, i);
      }
      return;
    }
    if (state != MORE) {
      sheet.drop();
      begun = false;
      moreAt = now;
      alone = 0;
      swiped = false;
    }
    state = MORE;
    one = two = -1;
    for (int q = 0; q < n; q++) mark(id(e, q));
  }

  private void move(MotionEvent e, long now) {
    if (state == DRAW) {
      int i = e.findPointerIndex(one);
      if (i < 0) return;
      if (watch >= 0) {
        if (now - at[watch] > 420 || nib(one, watch, now) >= 0 || knows() && now - at[watch] >= SETTLED && fine(one) && wide[watch] > Math.max(wide[one], usual) * 1.9f) watch = -1;
        else if (far[watch] > 12 * dp && now - at[watch] >= SETTLED) {
          two = watch;
          watch = -1;
          twoAt = now;
          grips(e);
          return;
        }
      }
      if (palm(one) && far[one] < 14 * dp && now - at[one] < 260) {
        sheet.drop(); // A hand that lands: it starts small and spreads.
        state = REST;
        return;
      }
      float w = e.getTouchMajor(i);
      if (w > 0) {
        sizes += w;
        counted++;
      }
      sheet.draw(e, i);
    } else if (state == TWO) {
      int i = e.findPointerIndex(one), j = e.findPointerIndex(two);
      if (i < 0 || j < 0) return;
      if (moved) {
        sheet.pinch(e, i, j);
        return;
      }
      boolean open = sheet.open();
      int nib = open ? -1 : nib(one, two, now);
      if (nib >= 0) {
        drew(e, nib); // It was the pen, and the hand that holds it.
        return;
      }
      float p = since(one), q = since(two);
      if (leaning || Math.max(p, q) > 4 * dp && fingers(now)) lean(e, i, j);
      // At first a finger spreads, and its middle goes a little way without it having moved. A hand that settles, more.
      if (Math.max(p, q) < (!open && (broad(one) || broad(two)) ? 28 : now - twoAt < 170 ? 22 : 9) * dp) return;
      int mover = p > q ? one : two, still = p > q ? two : one;
      if (!open && guard && Math.min(p, q) < 6 * dp && knows()) {
        if (now - at[two] < SETTLED || now - at[one] < SETTLED) return; // In a moment it will be clear how wide they are.
        if (fine(mover) && wide[still] > Math.max(wide[mover], usual) * 1.9f) {
          drew(e, mover);
          return;
        }
      }
      grips(e);
    } else if (state == MAYBE) {
      int nib = nib(one, two, now);
      boolean clear = knows() && now - at[two] >= SETTLED, a = fine(one), b = fine(two);
      float p = since(one), q = since(two);
      if (nib == two) drew(e, two);
      else if (nib == one || clear && a && !b || way[one] == WAY) drew(e, one);
      else if (clear && !a && b && q > 5 * dp) drew(e, two);
      else if (p > 8 * dp && q > 8 * dp) grips(e);
      else if (Math.max(p, q) < 13 * dp) return;
      else if (clear && !a && !b) grips(e); // One finger is still, and the other one goes around it.
      else drew(e, q > p ? two : one); // The one that moves is the pen. The other one only rests.
    } else if (state == MORE) {
      int n = e.getPointerCount();
      if (n < 3) return;
      float dx = 0, dy = 0;
      int mover = -1, movers = 0, thin = -1, thins = 0;
      boolean hand = false;
      for (int k = 0; k < n; k++) {
        int q = id(e, k);
        dx += nowX[q] - markX[q];
        dy += nowY[q] - markY[q];
        float d = since(q);
        if (d > 14 * dp) mover = q;
        if (d > 6 * dp) movers++;
        if (!knows() || now - at[q] < 2 * SETTLED) continue;
        if (fine(q)) {
          thin = q;
          thins++;
        } else hand |= wide[q] > usual * 3.2f;
      }
      if (mover < 0 || movers != 1) alone = 0;
      else if (alone == 0) alone = now;
      // Of three fingers that go together, one always leaves a little before the others.
      if (guard && !swiped && (thins == 1 && hand || alone > 0 && now - alone > 75 && (fine(mover) || !knows()))) {
        drew(e, thins == 1 && hand ? thin : mover); // Two parts of the hand, and the pen.
        return;
      }
      dx /= n;
      dy /= n;
      float all = len(dx, dy);
      boolean same = all > 40 * dp;
      for (int k = 0; k < n; k++) same &= since(id(e, k)) > all * .45f; // All of them go, and not only one.
      if (same) swiped = true;
      if (swiped) sheet.swipe(most, dx, dy);
    } else if (state == TAP && now - tapAt >= 320) settle(false);
  }

  private void up(MotionEvent e, int i, long now, boolean last) {
    int k = id(e, i);
    if (state == DRAW && k == one) {
      boolean blot = guard && !pen[k] && knows() && !fine(k) && far[k] < 8 * dp && !sheet.open();
      if (blot) sheet.drop(); // The hand touched and left. It is not a dot: those are made with the pen.
      else {
        sheet.lift(e, i);
        learn(k);
      }
      state = REST;
      one = -1;
    } else if (state == TWO && (k == one || k == two)) {
      if (moved) {
        sheet.loose(e, e.findPointerIndex(one), e.findPointerIndex(two), now - twoAt);
        state = GONE;
      } else if (now - twoAt < 450) tap(k, k == one ? two : one, now);
      else {
        back();
        sheet.drop();
        begun = false;
        state = REST;
      }
    } else if (state == MAYBE && (k == one || k == two)) {
      if (now - at[two] < 330 && Math.max(since(one), since(two)) < 12 * dp && nib(one, two, now) < 0) tap(k, k == one ? two : one, now);
      else if (k == one) {
        drew(e, one);
        if (state == DRAW) sheet.lift(e, i);
        learn(k);
        state = REST;
      } else drew(e, one);
    } else if (state == TAP) {
      if (last) settle(now - tapAt < 330);
    } else if (state == MORE) {
      boolean hand = false;
      for (int n = 0; n < e.getPointerCount(); n++) hand |= n != i && knows() && wide[id(e, n)] > usual * 3.2f;
      if (guard && knows() && tapped == 0 && !last && !swiped && fine(k) && hand) {
        // The pen, very quick, with the hand resting in more than one place.
        if (far[k] < 9 * dp) sheet.dot(x[k], y[k]);
        else {
          drew(e, k);
          if (state == DRAW) sheet.lift(e, i);
        }
        state = REST;
        return;
      }
      if (tapped == 0 && !swiped && now - moreAt < 520) {
        tapped = came;
        tapAt = now;
        for (int n = 0; n < e.getPointerCount(); n++) if (broad(id(e, n))) tapped = -1; // The hand came and went.
      }
      if (last && tapped > 0 && now - tapAt < 420) {
        say(tapped == 3 ? T.s("Three fingers together") : T.s("{0} fingers together", tapped));
        sheet.tap(tapped);
      }
    }
    if (last) {
      state = NONE;
      tapped = 0;
    }
  }

  /** One of the two is up. If the other follows it at once, it was a touch of two fingers. */
  private void tap(int gone, int left, long now) {
    back();
    sheet.drop();
    begun = false;
    state = TAP;
    tapAt = now;
    dotted = far[gone] < 9 * dp && (!knows() || fine(gone) && !fine(left));
    brushed = nib(gone, left, now) >= 0 || !sheet.open() && (broad(gone) || broad(left));
    dotX = x[gone];
    dotY = y[gone];
    sheet.wake(330);
  }

  private void settle(boolean both) {
    state = both ? NONE : REST;
    if (both && !brushed) {
      say(T.s("Two fingers together"));
      sheet.tap(2);
    } else if (dotted) sheet.dot(dotX, dotY); // It was a dot of the pen, beside the hand that rests.
    dotted = false;
  }

  /** How wide the pen looks. A finger now and then does not change it; many of them in a row, with no pen, do. */
  private void learn(int k) {
    if (pen[k] || counted <= 3 || far[k] < 14 * dp) return;
    float w = sizes / counted;
    if (known >= 3 && w > usual * 1.7f) {
      if (++strangers < 40) return;
      known = 0;
    }
    strangers = 0;
    usual = known == 0 ? w : usual + (w - usual) * Math.max(w < usual ? .25f : .1f, 1f / (known + 1));
    known = Math.min(known + 1, 1000);
  }
}
