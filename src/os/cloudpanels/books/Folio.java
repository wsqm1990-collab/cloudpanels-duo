package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.SystemClock;
import android.view.*;
import android.view.animation.DecelerateInterpolator;
import java.util.List;
import os.cloudpanels.cloude.Calm;

/** The page on the screen. It goes with the finger, like a sheet over the next one. */
class Folio extends View {
  /** Who knows what the pages are. */
  interface Hand {
    void tap(float x, float y);

    void hold(float x, float y);

    /** The finger that is held goes on to here; and then it leaves. */
    void pull(float x, float y);

    void drop();

    /** The leaf at this side, ready to be seen. Null: it is not made yet, or there is none. */
    Bitmap side(int way);

    /** The finger took it to that side. */
    void turn(int way);

    /** There is nothing on that side. */
    void edge(int way);

    /** Two fingers: larger, or smaller. */
    void pinch(int way);

    void touched();
  }

  private final Hand hand;
  private final float density;
  private final Paint p = new Paint(), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final GradientDrawable shade = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0x3a000000, 0x10000000, 0});
  /** The one that stays below, and the one that goes over it; and where this one is. */
  private Bitmap still, moving;
  private float shift, from, to;
  private long began;
  private int time;
  private final DecelerateInterpolator ease = new DecelerateInterpolator(1.7f);
  int paper = 0xfff9f5ea;
  /** The page has a mark. */
  private boolean marked;
  private Runnable after;

  Folio(Context c, float density, Hand hand) {
    super(c);
    this.hand = hand;
    this.density = density;
    slop = ViewConfiguration.get(c).getScaledTouchSlop();
    hold = ViewConfiguration.getLongPressTimeout();
    setFocusable(true);
  }

  /** This one, without going from anywhere. */
  void show(Bitmap b) {
    end();
    still = b;
    moving = null;
    invalidate();
  }

  void mark(boolean yes) {
    if (marked == yes) return;
    marked = yes;
    invalidate();
  }

  Bitmap shown() {
    return still;
  }

  /** From the one that is here to this one, which comes from that side. */
  void slide(Bitmap b, int way, int ms) {
    boolean dragged = moving != null && drag != 0;
    end();
    if (still == null || ms <= 0 || way == 0) {
      show(b);
      return;
    }
    float w = getWidth();
    if (way > 0) {
      moving = still;
      still = b;
      from = dragged ? shift : 0;
      to = -w - 14 * density;
    } else {
      moving = b;
      from = dragged ? shift : -w - 14 * density;
      to = 0;
    }
    final Bitmap last = b;
    start(ms, () -> {
      still = last;
      moving = null;
    });
  }

  private void start(int ms, Runnable then) {
    shift = from;
    time = Math.max(60, (int) (ms * Math.min(1, Math.abs(to - from) / Math.max(1, getWidth()))));
    began = SystemClock.uptimeMillis();
    after = then;
    drag = 0;
    postInvalidateOnAnimation();
  }

  /** Whatever was moving is in its place. */
  void end() {
    Runnable r = after;
    after = null;
    drag = 0;
    if (r != null) r.run();
  }

  boolean moving() {
    return after != null;
  }

  protected void onDraw(Canvas c) {
    if (after != null) {
      float t = Math.min(1, (SystemClock.uptimeMillis() - began) / (float) time);
      shift = from + (to - from) * ease.getInterpolation(t);
      Calm.moving();
      if (t >= 1) end();
      else postInvalidateOnAnimation();
    }
    if (still == null) c.drawColor(paper);
    else c.drawBitmap(still, 0, 0, p);
    if (moving != null) {
      float right = shift + getWidth();
      c.drawBitmap(moving, shift, 0, p);
      shade.setBounds((int) right, 0, (int) (right + 14 * density), getHeight());
      shade.draw(c);
    }
    if (lit != null && moving == null) {
      ink.setColor(shine);
      for (float[] b : lit) {
        box.set(b[0] - 3 * density, b[1], b[2] + 3 * density, b[3]);
        c.drawRoundRect(box, 4 * density, 4 * density, ink);
      }
    }
    if (marked) {
      // A ribbon, at the corner.
      float x = getWidth() - 34 * density, w = 15 * density, h = 30 * density;
      ribbon.rewind();
      ribbon.moveTo(x, -1);
      ribbon.lineTo(x + w, -1);
      ribbon.lineTo(x + w, h);
      ribbon.lineTo(x + w / 2, h - 6 * density);
      ribbon.lineTo(x, h);
      ribbon.close();
      ink.setColor(0xffc8452f);
      c.drawPath(ribbon, ink);
    }
  }

  private final Path ribbon = new Path();
  /** What shines over the words, while the page is still. Null: nothing. */
  private List<float[]> lit;
  private int shine;
  private final RectF box = new RectF();

  void light(List<float[]> boxes, int color) {
    if (boxes == null && lit == null) return;
    lit = boxes;
    shine = color;
    invalidate();
  }

  // ---- The finger -----------------------------------------------------------------------------------------------------------

  private final int slop, hold;
  private float downX, downY, lastX;
  private long downAt;
  /** 0: still; 1: it goes to the next one; -1: to the one before. */
  private int drag;
  private boolean held, two, gone;
  private float apart;
  private VelocityTracker speed;
  private final Runnable long_ = this::held;

  private void held() {
    if (drag != 0 || two || gone) return;
    held = true;
    hand.hold(downX, downY);
  }

  public boolean onTouchEvent(MotionEvent e) {
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        hand.touched();
        Calm.moving();
        end();
        downX = lastX = e.getX();
        downY = e.getY();
        downAt = e.getEventTime();
        held = two = gone = false;
        drag = 0;
        speed = VelocityTracker.obtain();
        speed.addMovement(e);
        postDelayed(long_, hold);
        return true;
      case MotionEvent.ACTION_POINTER_DOWN:
        removeCallbacks(long_);
        if (e.getPointerCount() == 2 && drag == 0) {
          two = true;
          apart = far(e);
        }
        return true;
      case MotionEvent.ACTION_MOVE:
        if (speed != null) speed.addMovement(e);
        if (two) {
          if (e.getPointerCount() < 2 || gone) return true;
          float k = far(e) / Math.max(1, apart);
          if (k > 1.28f || k < .78f) {
            gone = true;
            hand.pinch(k > 1 ? 1 : -1);
          }
          return true;
        }
        move(e.getX(), e.getY());
        return true;
      case MotionEvent.ACTION_UP:
        removeCallbacks(long_);
        up(e);
        return true;
      case MotionEvent.ACTION_CANCEL:
        removeCallbacks(long_);
        if (drag != 0) back();
        if (held) hand.drop();
        free();
        return true;
      default:
        return true;
    }
  }

  private static float far(MotionEvent e) {
    return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
  }

  private void free() {
    if (speed != null) speed.recycle();
    speed = null;
  }

  private void move(float x, float y) {
    if (held) hand.pull(x, y);
    if (held || gone) return;
    Calm.moving();
    float dx = x - downX, dy = y - downY;
    if (drag == 0) {
      if (Math.abs(dx) < slop && Math.abs(dy) < slop) return;
      removeCallbacks(long_);
      if (Math.abs(dx) < Math.abs(dy) * 1.1f) {
        gone = Math.abs(dy) > 3 * slop; // Up or down: it is not to turn the page.
        return;
      }
      int way = dx < 0 ? 1 : -1;
      Bitmap b = hand.side(way);
      if (b == null) {
        gone = true;
        hand.edge(way);
        return;
      }
      drag = way;
      downX = x; // From here on: it does not jump.
      if (way > 0) {
        moving = still;
        still = b;
        shift = 0;
      } else {
        moving = b;
        shift = -getWidth();
      }
      dx = 0;
    }
    lastX = x;
    shift = drag > 0 ? Math.min(0, dx) : Math.min(0, -getWidth() + Math.max(0, dx) * 1.06f);
    invalidate();
  }

  private void up(MotionEvent e) {
    if (drag != 0) {
      speed.computeCurrentVelocity(1000);
      float v = speed.getXVelocity(), done = drag > 0 ? -shift / getWidth() : 1 + shift / getWidth();
      boolean go = drag > 0 ? v < -260 * density || done > .32f && v < 200 * density : v > 260 * density || done > .32f && v > -200 * density;
      if (go) {
        int way = drag;
        Bitmap was = way > 0 ? moving : still;
        // As it was before the finger: who turns it does the rest, from where it is.
        if (way > 0) still = was;
        hand.turn(way);
      } else back();
    } else if (held) hand.drop();
    else if (!two && !gone && Math.hypot(e.getX() - downX, e.getY() - downY) < 2 * slop && e.getEventTime() - downAt < 700) hand.tap(e.getX(), e.getY());
    free();
  }

  /** It was not enough: back to where it was. */
  private void back() {
    final Bitmap was = drag > 0 ? moving : still;
    from = shift;
    to = drag > 0 ? 0 : -getWidth() - 14 * density;
    start(180, () -> {
      still = was;
      moving = null;
    });
  }
}
