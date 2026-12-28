package os.cloudpanels.cloude;

import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;

/** Where a code is typed or a pattern is drawn: in the lock itself, and where one makes them. */
final class Board extends LinearLayout {
  interface Said {
    /** done: the last figure is there, or the pen went up. */
    void now(String s, boolean done);
  }

  private static final int PLAIN = 0, WRONG = 1, RIGHT = 2;
  static final int INKED = 0xffb4ff3a, CORAL = 0xffff6f6a;

  final int kind;
  private final Kit k;
  private final boolean comic, trace;
  private final int size, accent;
  private final Said said;
  private final StringBuilder typed = new StringBuilder();
  private Count count;
  private Dots dots;
  private int state;
  private boolean busy;

  /** size: how many figures there are to type, or 0 when it is still to be made. cell: how much room each figure or each point has. */
  Board(Kit k, int kind, int size, boolean comic, boolean trace, float cell, Said said) {
    super(k.a);
    this.k = k;
    this.kind = kind;
    this.size = size;
    this.comic = comic;
    this.trace = trace;
    this.said = said;
    accent = comic ? INKED : Ink.LIME;
    setOrientation(VERTICAL);
    setGravity(Gravity.CENTER_HORIZONTAL);
    if (kind == Keep.DRAW) {
      int side = Math.round(cell * 3 * k.density);
      addView(dots = new Dots(), new LayoutParams(side, side));
      return;
    }
    addView(count = new Count(), new LayoutParams(-1, k.dp(38)));
    k.gap(this, Math.round(cell * .13f));
    String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "<"};
    int side = Math.round(cell * .84f), wide = Math.round(cell * 1.08f);
    for (int i = 0; i < 4; i++) {
      LinearLayout r = k.row();
      for (int j = 0; j < 3; j++) {
        String s = keys[i * 3 + j];
        FrameLayout f = new FrameLayout(k.a);
        if (!s.isEmpty()) f.addView(s.equals("<") ? eraser(side) : figure(s, side, cell), new FrameLayout.LayoutParams(k.dp(side), k.dp(side), Gravity.CENTER));
        k.add(r, f, wide, Math.round(cell));
      }
      addView(r, new LayoutParams(-2, -2));
    }
  }

  private View figure(String s, int side, float cell) {
    TextView v = new TextView(k.a);
    v.setText(s);
    v.setTypeface(comic ? Ink.impact(k.a) : k.medium);
    v.setTextSize(cell * (comic ? .39f : .31f));
    v.setGravity(Gravity.CENTER);
    v.setIncludeFontPadding(false);
    v.setTextColor(new ColorStateList(new int[][] {{android.R.attr.state_pressed}, {}}, new int[] {comic ? 0xff0a1403 : Ink.ONLIME, 0xffffffff}));
    StateListDrawable d = new StateListDrawable();
    d.addState(new int[] {android.R.attr.state_pressed}, round(accent, comic ? 0xff05070d : accent));
    d.addState(new int[0], round(comic ? 0xd2070b18 : 0xd016233f, comic ? 0xffe4263f : 0x38ffffff));
    v.setBackground(d);
    press(v, () -> type(s));
    return v;
  }

  private GradientDrawable round(int fill, int line) {
    GradientDrawable g = new GradientDrawable();
    g.setShape(GradientDrawable.OVAL);
    g.setColor(fill);
    g.setStroke(Math.max(1, Math.round((comic ? 2.4f : 1.2f) * k.density)), line);
    return g;
  }

  private View eraser(int side) {
    Ink.icon("erase", "M8.5 6H20v12H8.500L3 12ZM11.500 9.700l5 4.600M16.500 9.700l-5 4.600");
    ImageView v = k.icon("erase", T.s("Delete the last number"), 30, 0xffffffff, 0, null);
    press(v, this::erase);
    return v;
  }

  /** At the touch, and not when the finger leaves: who knows the code types it fast. */
  private void press(View v, Runnable r) {
    v.setClickable(true);
    v.setOnClickListener(x -> r.run()); // For who hears the screen.
    v.setOnTouchListener(
        (x, e) -> {
          int what = e.getActionMasked();
          if (what == MotionEvent.ACTION_DOWN) {
            x.setPressed(true);
            x.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            r.run();
          } else if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) x.postDelayed(() -> x.setPressed(false), 70);
          return true;
        });
  }

  void type(String s) {
    if (busy || !isEnabled() || kind != Keep.CODE) return;
    if (state != PLAIN) clear();
    if (typed.length() >= (size > 0 ? size : Keep.LONG)) return;
    typed.append(s);
    count.invalidate();
    said.now(typed.toString(), size > 0 && typed.length() == size);
  }

  void erase() {
    if (busy || !isEnabled() || kind != Keep.CODE) return;
    if (state != PLAIN) clear();
    if (typed.length() == 0) return;
    typed.setLength(typed.length() - 1);
    count.invalidate();
    said.now(typed.toString(), false);
  }

  /** While it is being looked at, nothing else is heard. */
  void busy(boolean yes) {
    busy = yes;
  }

  void clear() {
    removeCallbacks(over);
    state = PLAIN;
    busy = false;
    typed.setLength(0);
    if (count != null) count.invalidate();
    if (dots != null) dots.none();
  }

  private final Runnable over = this::clear;

  void wrong() {
    state = WRONG;
    busy = false;
    if (count != null) count.invalidate();
    if (dots != null) dots.invalidate();
    Animation a = new TranslateAnimation(0, k.dp(11), 0, 0);
    a.setDuration(330);
    a.setInterpolator(new CycleInterpolator(3));
    startAnimation(a);
    removeCallbacks(over);
    postDelayed(over, 900);
  }

  void right() {
    removeCallbacks(over);
    state = RIGHT;
    busy = true;
    if (count != null) count.invalidate();
    if (dots != null) dots.invalidate();
  }

  public void setEnabled(boolean yes) {
    super.setEnabled(yes);
    setAlpha(yes ? 1 : .34f);
  }

  public boolean onInterceptTouchEvent(MotionEvent e) {
    return !isEnabled();
  }

  public boolean onTouchEvent(MotionEvent e) {
    return !isEnabled();
  }

  // ---- The little marks ------------------------------------------------------------------------------

  /** The point of a pen in the comic, a star in the clouds: from -1 to 1. */
  static Path mark(boolean comic) {
    return Ink.svg(comic ? "M0 -1L.67 -.05Q.43 .67 0 1.1Q-.43 .67 -.67 -.05Z" : "M-1 0Q-.15 -.15 0 -1Q.15 -.15 1 0Q.15 .15 0 1Q-.15 .15 -1 0Z");
  }

  private final class Mark {
    private final Path shape = mark(comic);
    /** By how large they are: Android paints a path in the size it is written, and then stretches the picture. */
    private final android.util.SparseArray<Path> sizes = new android.util.SparseArray<>();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    void draw(Canvas c, float x, float y, float r, int color) {
      int n = Math.round(r * 4);
      Path q = sizes.get(n);
      if (q == null) {
        Matrix m = new Matrix();
        m.setScale(n / 4f, n / 4f);
        shape.transform(m, q = new Path());
        sizes.put(n, q);
      }
      c.save();
      c.translate(x, y);
      p.setStyle(Paint.Style.FILL);
      p.setColor(color);
      c.drawPath(q, p);
      if (comic) {
        p.setColor(0xff05070d);
        p.setStrokeWidth(.13f * r);
        c.drawLine(0, r, 0, .12f * r, p);
        c.drawCircle(0, -.02f * r, .17f * r, p);
      }
      c.restore();
    }
  }

  private int color() {
    return state == WRONG ? CORAL : comic ? 0xffc9ff5e : 0xffe6ffb0;
  }

  /** How many figures were typed. Never which. */
  private final class Count extends View {
    private final Mark mark = new Mark();

    Count() {
      super(k.a);
    }

    protected void onDraw(Canvas c) {
      int n = size > 0 ? size : Math.max(Keep.SHORT, typed.length());
      float gap = Math.min(k.dp(50), getWidth() / (n + 1f)), x = (getWidth() - gap * (n - 1)) / 2, y = getHeight() / 2f;
      for (int i = 0; i < n; i++) {
        boolean on = i < typed.length() || state == RIGHT;
        mark.draw(c, x + i * gap, y, k.dp(on ? 16 : 13), on ? color() : comic ? 0xff5b6478 : 0x55ffffff);
      }
      setContentDescription(T.s("{0} numbers", typed.length() + (size > 0 ? T.s(" of {0}", size) : "")));
    }
  }

  // ---- Nine points to join --------------------------------------------------------------------------

  private final class Dots extends View {
    private final Mark mark = new Mark();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] at = new float[9];
    private float x, y;
    private boolean drawing;
    private int finger;

    Dots() {
      super(k.a);
      p.setStrokeCap(Paint.Cap.ROUND);
      setContentDescription(T.s("Pattern"));
    }

    void none() {
      drawing = false;
      invalidate();
    }

    private float cx(int i) {
      return getWidth() * (i % 3 * 2 + 1) / 6f;
    }

    private float cy(int i) {
      return getHeight() * (i / 3 * 2 + 1) / 6f;
    }

    private boolean has(int i) {
      return typed.indexOf("" + i) >= 0;
    }

    private void join(int i) {
      if (has(i)) return;
      if (typed.length() > 0) {
        // The one between the two goes too, as anywhere else.
        int l = typed.charAt(typed.length() - 1) - '0', dx = i % 3 - l % 3, dy = i / 3 - l / 3;
        if (dx % 2 == 0 && dy % 2 == 0) join((i + l) / 2);
      }
      typed.append(i);
      at[i] = 1;
      performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
      said.now(typed.toString(), false);
    }

    private void go(float nx, float ny) {
      // A fast hand says little of its way: nothing in between is missed.
      float d = Math.max(Math.abs(nx - x), Math.abs(ny - y));
      int n = 1 + (int) (d / k.dp(14));
      float r = getWidth() * .115f;
      for (int s = 1; s <= n; s++) {
        float px = x + (nx - x) * s / n, py = y + (ny - y) * s / n;
        for (int i = 0; i < 9; i++) if (Math.hypot(px - cx(i), py - cy(i)) < r) join(i);
      }
      x = nx;
      y = ny;
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (busy || !Board.this.isEnabled()) return true;
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN:
          clear();
          getParent().requestDisallowInterceptTouchEvent(true);
          finger = e.getPointerId(0);
          drawing = true;
          x = e.getX();
          y = e.getY();
          go(x, y);
          break;
        case MotionEvent.ACTION_MOVE: {
          int i = e.findPointerIndex(finger);
          if (!drawing || i < 0) return true;
          for (int h = 0; h < e.getHistorySize(); h++) go(e.getHistoricalX(i, h), e.getHistoricalY(i, h));
          go(e.getX(i), e.getY(i));
          break;
        }
        case MotionEvent.ACTION_POINTER_UP:
          if (e.getPointerId(e.getActionIndex()) != finger) return true;
        case MotionEvent.ACTION_UP:
          if (!drawing) return true;
          drawing = false;
          if (typed.length() > 0) said.now(typed.toString(), true);
          break;
        case MotionEvent.ACTION_CANCEL:
          clear();
          break;
      }
      invalidate();
      return true;
    }

    protected void onDraw(Canvas c) {
      float u = getWidth() / 480f;
      boolean seen = trace || state != PLAIN;
      int ink = state == WRONG ? CORAL : comic ? INKED : 0xffd8ff8a;
      int n = typed.length();
      if (seen && n > 0) {
        // What shines around, what is around, the ink, and the light in the middle of it.
        float[] thick = comic ? new float[] {26, 13, 7.5f, 2} : new float[] {20, 5};
        int[] color = comic ? new int[] {Ink.alpha(ink, .20f), 0xff05070d, ink, state == WRONG ? 0xffffe0dc : 0xfff1ffd0} : new int[] {Ink.alpha(ink, .20f), state == WRONG ? ink : 0xffe6ffb0};
        for (int s = 0; s < thick.length; s++) {
          p.setStrokeWidth(thick[s] * u);
          p.setColor(color[s]);
          for (int i = 1; i < n; i++) line(c, typed.charAt(i - 1) - '0', typed.charAt(i) - '0');
          if (drawing) {
            int l = typed.charAt(n - 1) - '0';
            c.drawLine(cx(l), cy(l), x, y, p);
          }
        }
      }
      boolean more = false;
      for (int i = 0; i < 9; i++) {
        boolean on = seen && has(i);
        float grow = on ? at[i] : 0;
        if (at[i] > 0) {
          at[i] = Math.max(0, at[i] - .12f);
          more = true;
        }
        float r = (on ? 42 : 35) * u + 7 * u * grow, x = cx(i), y = cy(i);
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? comic ? 0xe00c1a08 : 0xe01c2f38 : comic ? 0xc0070b18 : 0x7a0b1530);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth((on ? 3 : comic ? 2.2f : 1.4f) * u);
        p.setColor(on ? ink : comic ? 0xffe4263f : 0x50ffffff);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.FILL);
        mark.draw(c, x, y, (on ? 19 : 16) * u * (comic ? 1 : on ? 1.3f : 1), on ? color() : comic ? 0xffe9edf5 : 0xfffff3c8);
      }
      if (more) postInvalidateOnAnimation();
    }

    private void line(Canvas c, int a, int b) {
      c.drawLine(cx(a), cy(a), cx(b), cy(b), p);
    }
  }
}
