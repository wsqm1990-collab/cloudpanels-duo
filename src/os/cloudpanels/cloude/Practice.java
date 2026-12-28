package os.cloudpanels.cloude;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/**
 * Where the pen and the fingers are tried, one gesture at a time, on a sheet that does what they say. Meanwhile the app
 * learns how wide the pen looks on this screen. And when a gesture does not work, here it is written what the screen told.
 */
public final class Practice extends Activity {
  private static final String[][] STEPS = {
    {T.s("Make three strokes with the pen"), T.s("This way the app learns the size of its tip and stops mistaking it for a finger. No pen? Use a finger.")},
    {T.s("Tap with two fingers together"), T.s("A quick tap, anywhere on the canvas. The last stroke goes away: that is undo.")},
    {T.s("Now, with three fingers together"), T.s("The stroke comes back: that is redo.")},
    {T.s("Zoom in with two fingers"), T.s("Put both down and spread them, as on a photo. Closing your fingers moves the canvas away.")},
    {T.s("Rotate with two fingers"), T.s("Put both down and turn, as if turning a sheet of paper on the table.")},
    {T.s("Pinch very quickly"), T.s("Close both fingers in a single move. The whole canvas comes back to the screen.")},
    {T.s("Rest your hand and make a stroke"), T.s("Rest your hand on the screen, as on paper, and make a stroke with the pen. Only the pen draws.")}
  };
  private static final String[] SHORT = {T.s("the pen"), T.s("undo with two fingers"), T.s("redo with three fingers"), T.s("zoom"), T.s("rotate"), T.s("the whole canvas"), T.s("the resting hand")};
  private Kit k;
  private SharedPreferences p;
  private Paper paper;
  private LinearLayout card;
  private TextView eyebrow, title, about, skip, numbers;
  private Marks marks;
  private int step, lines;
  private final boolean[] good = new boolean[STEPS.length];
  private boolean resting, figures;
  private final Handler handler = new Handler();
  private final Runnable ahead = () -> next(true);
  private final LinkedList<String> heard = new LinkedList<>();

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    os.cloudpanels.reader.Health.watch(this);
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.WARM;
    Kit.whole(this);
    p.edit().putBoolean("treino", true).apply(); // Nobody has to invite to it any more.
    if (b != null) {
      step = b.getInt("passo");
      boolean[] g = b.getBooleanArray("certos");
      if (g != null) System.arraycopy(g, 0, good, 0, Math.min(g.length, good.length));
      figures = b.getBoolean("numeros");
    }
    build();
  }

  protected void onSaveInstanceState(Bundle b) {
    b.putInt("passo", step);
    b.putBooleanArray("certos", good);
    b.putBoolean("numeros", figures);
  }

  public void onWindowFocusChanged(boolean on) {
    if (on) Kit.whole(this);
  }

  public void onConfigurationChanged(android.content.res.Configuration c) {
    super.onConfigurationChanged(c);
    build();
  }

  protected void onDestroy() {
    super.onDestroy();
    handler.removeCallbacksAndMessages(null);
  }

  protected void onPause() {
    super.onPause();
    if (paper != null && paper.hand.known > 0) p.edit().putFloat("touch", paper.hand.usual).putInt("touches", paper.hand.known).apply();
  }

  private void build() {
    boolean land = k.land();
    LinearLayout all = land ? k.row() : k.col();
    all.setBackgroundColor(0xff0b1118);
    FrameLayout stage = new FrameLayout(this);
    Paper old = paper;
    paper = new Paper(old);
    stage.addView(paper, new FrameLayout.LayoutParams(-1, -1));
    LinearLayout top = k.pad(k.row(), 6, 4, 10, 4);
    top.setBackgroundColor(0xe60f1722);
    top.setClickable(true);
    k.add(top, k.icon("back", T.s("Go back"), this::finish), 46, 46);
    k.add(top, k.one(k.title(T.s("Gesture practice"), 18)), 0, -2, 1);
    k.add(top, k.button(T.s("Numbers"), "info", Kit.GHOST, () -> figures(!figures)), -2, 46);
    stage.addView(top, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));
    numbers = k.pad(k.text("", 13, 0xffd5e3f2), 14, 11);
    numbers.setTypeface(Typeface.MONOSPACE);
    numbers.setLineSpacing(0, 1.25f);
    numbers.setBackground(Ink.box(k.density, 0xff0f1a26, 12, 0xff38465a));
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
    lp.setMargins(k.dp(10), k.dp(62), k.dp(10), 0);
    stage.addView(numbers, lp);
    card = k.pad(k.col(), 22, 16, 22, 16);
    card.setBackgroundColor(Ink.SURFACE);
    marks = new Marks();
    k.add(card, marks, Kit.FILL, 12);
    k.gap(card, 13);
    eyebrow = k.put(card, k.eyebrow(""));
    k.gap(card, 7);
    title = k.put(card, k.title("", 25));
    k.gap(card, 8);
    about = k.put(card, k.text("", 15.5f, Ink.MUTED));
    about.setMinLines(3);
    about.setGravity(Gravity.TOP);
    if (land) k.push(card);
    else k.gap(card, 12);
    skip = k.button("", Kit.SECOND, () -> {});
    k.add(card, skip, Kit.FILL, 48);
    if (land) {
      k.add(all, stage, 0, Kit.FILL, 1.7f);
      k.add(all, card, 0, Kit.FILL, 1);
    } else {
      k.add(all, stage, Kit.FILL, 0, 1);
      k.add(all, card, Kit.FILL, -2);
    }
    setContentView(all);
    figures(figures);
    fill();
  }

  private void fill() {
    marks.invalidate();
    resting = false;
    card.setBackgroundColor(Ink.SURFACE);
    title.setTextColor(Ink.TEXT);
    if (step < STEPS.length) {
      eyebrow.setText(Kit.spaced(T.s("{0} OF {1}", step + 1, STEPS.length)));
      title.setText(STEPS[step][0]);
      about.setText(STEPS[step][1]);
      set(skip, T.s("It did not work, skip"), () -> next(false));
      return;
    }
    StringBuilder miss = new StringBuilder();
    for (int i = 0; i < good.length; i++) if (!good[i]) miss.append(miss.length() == 0 ? "" : ", ").append(SHORT[i]);
    boolean all = miss.length() == 0;
    eyebrow.setText(Kit.spaced(all ? T.s("READY") : T.s("ALMOST")));
    title.setText(all ? T.s("The gestures are working") : T.s("Missing: {0}", miss));
    about.setText(
        all
            ? T.s("They work in drawings and in notebooks. Four fingers hide the buttons, and three fingers down open copy and paste.")
            : T.s("Touch Numbers, up there, repeat the gesture on the canvas and send a photo of this screen to Claude. That is what helps fix it."));
    set(skip, all ? T.s("Start drawing") : T.s("Practice again"), all ? this::finish : this::again);
  }

  private void set(TextView v, String s, Runnable r) {
    v.setText(s);
    v.setContentDescription(s);
    k.act(v, r);
  }

  private void again() {
    step = 0;
    lines = 0;
    Arrays.fill(good, false);
    paper.clean();
    fill();
  }

  private void next(boolean ok) {
    if (step >= STEPS.length) return;
    good[step] = ok;
    if (step == 0 && !ok) paper.example();
    step++;
    fill();
  }

  /** The gesture of this step was made. */
  private void done(int which) {
    if (step != which || resting) return;
    resting = true;
    good[which] = true;
    marks.invalidate();
    card.setBackgroundColor(0xff22301f);
    title.setTextColor(Ink.LIME);
    title.setText(which == 0 ? T.s("Yes! Now I know your pen") : T.s("Yes! It worked"));
    skip.setText(T.s("Next"));
    skip.setContentDescription(T.s("Next"));
    k.act(skip, () -> {
      handler.removeCallbacks(ahead);
      next(true);
    });
    paper.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
    handler.postDelayed(ahead, 1700);
  }

  private void figures(boolean on) {
    figures = on;
    numbers.setVisibility(on ? View.VISIBLE : View.GONE);
    tell(null);
  }

  private void hear(String s) {
    heard.addFirst(s);
    while (heard.size() > 6) heard.removeLast();
  }

  /** What the screen is called and how it says a width, once something touched it. */
  private String screen = "";
  /** The widest that each contact of this gesture has been. */
  private final Map<Integer, Integer> widths = new LinkedHashMap<>();

  /** Each contact of the gesture as it goes; at its end, a line that stays. */
  private void follow(MotionEvent e) {
    if (screen.isEmpty()) {
      InputDevice d = e.getDevice();
      InputDevice.MotionRange r = d == null ? null : d.getMotionRange(MotionEvent.AXIS_TOUCH_MAJOR);
      screen = (d == null ? "?" : d.getName()) + (r == null ? T.s(", no width") : T.s(", width up to {0}", Math.round(r.getMax())));
    }
    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) widths.clear();
    for (int i = 0; i < e.getPointerCount(); i++) {
      Integer was = widths.get(e.getPointerId(i));
      widths.put(e.getPointerId(i), Math.max(was == null ? 0 : was, Math.round(e.getTouchMajor(i))));
    }
    if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) hear(T.s("Android took the touch for itself"));
    if (e.getActionMasked() != MotionEvent.ACTION_UP) return;
    StringBuilder s = new StringBuilder();
    for (int w : widths.values()) s.append(s.length() == 0 ? "" : ", ").append(w);
    hear(T.s("Touched: {0}{1}{2}, {3} ms", widths.size(), widths.size() == 1 ? T.s(" point, width ") : T.s(" points, widths "), s, e.getEventTime() - e.getDownTime()));
  }

  /** What the screen says, in numbers. Nothing here says who he is or what he draws. */
  private void tell(MotionEvent e) {
    if (!figures) return;
    StringBuilder s = new StringBuilder();
    Hand h = paper.hand;
    s.append(T.s("Pen: ")).append(h.known == 0 ? T.s("I have not learned it yet") : T.s("{0} wide, {1} strokes", Math.round(h.usual), h.known));
    if (!screen.isEmpty()) s.append(T.s("\nScreen: ")).append(screen);
    if (e != null && e.getActionMasked() != MotionEvent.ACTION_UP) {
      for (int i = 0; i < e.getPointerCount(); i++)
        s.append(T.s("\nTouch ")).append(i + 1).append(T.s(": width ")).append(Math.round(e.getTouchMajor(i))).append(T.s(", largest ")).append(Math.round(h.wide(e.getPointerId(i)))).append(", ").append(name(h, e.getPointerId(i)));
    }
    for (String x : heard) s.append("\n· ").append(x);
    numbers.setText(s);
  }

  private static String name(Hand h, int id) {
    int n = h.looks(id);
    return n == Hand.PEN ? T.s("pen") : n == Hand.PALM ? T.s("hand") : T.s("finger");
  }

  // ---- The steps, in little pieces -------------------------------------------------------------------------

  private final class Marks extends View {
    private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Marks() {
      super(Practice.this);
    }

    protected void onDraw(Canvas c) {
      int n = STEPS.length;
      float gap = k.dp(6), w = (getWidth() - gap * (n - 1)) / n, h = k.dp(5), y = (getHeight() - h) / 2;
      for (int i = 0; i < n; i++) {
        r.set(i * (w + gap), y, i * (w + gap) + w, y + h);
        q.setColor(good[i] ? Ink.LIME : i == step ? Ink.WARM : 0xff33435a);
        c.drawRoundRect(r, h / 2, h / 2, q);
      }
    }
  }

  // ---- The sheet ---------------------------------------------------------------------------------------------

  /** A small sheet with the fox on it. Its strokes are only lines: here nothing is kept. */
  private final class Paper extends View implements Hand.Sheet {
    private static final float W = 480, H = 600;
    final Hand hand = new Hand(this, k.density);
    private final Matrix to = new Matrix(), from = new Matrix(), was = new Matrix();
    private final List<Path> ink = new ArrayList<>(), gone = new ArrayList<>();
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), word = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float[] pt = new float[2];
    private Path now;
    private Bitmap art;
    private float lastX, lastY, startX, startY, long_, midX, midY, dist, angle, zoom = 1, turn;
    private MotionEvent seen;

    Paper(Paper old) {
      super(Practice.this);
      setContentDescription(T.s("Practice canvas"));
      hand.guard = p.getBoolean("guard", true);
      hand.heard = s -> hear(s);
      if (old != null) {
        ink.addAll(old.ink);
        hand.usual = old.hand.usual;
        hand.known = old.hand.known;
      } else if (step > 0) {
        hand.usual = p.getFloat("touch", 0);
        hand.known = p.getInt("touches", 0);
      }
      line.setStyle(Paint.Style.STROKE);
      line.setStrokeCap(Paint.Cap.ROUND);
      line.setStrokeJoin(Paint.Join.ROUND);
      word.setTypeface(k.semi);
      word.setTextAlign(Paint.Align.CENTER);
      new Thread(this::load, "practice-art").start();
    }

    private void load() {
      try {
        Bitmap b = Bitmap.createBitmap(384, 384, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 2;
        for (String s : new String[] {"brisa1.png", "brisa2.png"})
          try (java.io.InputStream in = getAssets().open(s)) {
            Bitmap q = BitmapFactory.decodeStream(in, null, o);
            c.drawBitmap(q, null, new RectF(0, 0, 384, 384), fill);
            q.recycle();
          }
        new Handler(Looper.getMainLooper()).post(() -> {
          art = b;
          invalidate();
        });
      } catch (java.io.IOException | OutOfMemoryError e) {
        art = null; // Without the fox, the sheet is only paper.
      }
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      whole();
    }

    void clean() {
      ink.clear();
      gone.clear();
      hand.forget();
      whole();
    }

    /** For who skipped the first step: something to undo. */
    void example() {
      Path q = new Path();
      q.moveTo(90, 480);
      q.cubicTo(180, 400, 280, 560, 390, 470);
      ink.add(q);
      gone.clear();
      invalidate();
    }

    private void whole() {
      if (getWidth() == 0) return;
      float top = k.dp(66), s = Math.min((getWidth() - k.dp(36)) / W, (getHeight() - top - k.dp(18)) / H);
      to.setScale(s, s);
      to.postTranslate((getWidth() - W * s) / 2, top + (getHeight() - top - k.dp(6) - H * s) / 2);
      placed();
    }

    private void placed() {
      to.invert(from);
      invalidate();
    }

    protected void onDraw(Canvas c) {
      c.save();
      c.concat(to);
      r.set(0, 0, W, H);
      fill.setColor(0x55000000);
      c.drawRect(4, 7, W + 5, H + 8, fill);
      fill.setColor(0xfff7f2e6);
      c.drawRect(r, fill);
      fill.setColor(0xff000000);
      if (art != null) {
        r.set(W - 340, 22, W, 362);
        c.drawBitmap(art, null, r, fill);
      }
      line.setColor(0xff14233b);
      line.setStrokeWidth(4.6f);
      for (Path q : ink) c.drawPath(q, line);
      if (now != null) c.drawPath(now, line);
      c.restore();
      MotionEvent e = seen;
      if (e == null) return;
      int up = e.getActionMasked() == MotionEvent.ACTION_POINTER_UP ? e.getActionIndex() : -1;
      for (int i = 0; i < e.getPointerCount(); i++) {
        if (i == up) continue;
        int kind = hand.looks(e.getPointerId(i)), color = kind == Hand.PEN ? Ink.WARM : kind == Hand.PALM ? 0xff8593a7 : 0xff2f8fd6;
        float size = kind == Hand.PEN ? k.dp(15) : Math.max(k.dp(26), Math.min(k.dp(90), e.getTouchMajor(i) * .62f));
        fill.setColor(Ink.alpha(color, .2f));
        c.drawCircle(e.getX(i), e.getY(i), size, fill);
        line.setColor(color);
        line.setStrokeWidth(k.dp(2.4f));
        c.drawCircle(e.getX(i), e.getY(i), size, line);
        word.setTextSize(k.dp(13));
        word.setColor(0xff000000 | color);
        c.drawText(name(hand, e.getPointerId(i)), e.getX(i), Math.max(k.dp(74), e.getY(i) - size - k.dp(7)), word);
      }
      fill.setColor(0xff000000);
    }

    public boolean onTouchEvent(MotionEvent e) {
      hand.touch(e);
      if (seen != null) seen.recycle();
      follow(e);
      int act = e.getActionMasked();
      seen = act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL ? null : MotionEvent.obtain(e);
      tell(e);
      invalidate();
      return true;
    }

    // What the hand means here.

    private void add(float x, float y) {
      pt[0] = x;
      pt[1] = y;
      from.mapPoints(pt);
      if (now.isEmpty()) now.moveTo(pt[0], pt[1]);
      else now.quadTo(lastX, lastY, (lastX + pt[0]) / 2, (lastY + pt[1]) / 2);
      lastX = pt[0];
      lastY = pt[1];
      long_ = Math.max(long_, (float) Math.hypot(x - startX, y - startY));
    }

    private boolean begin(float x, float y) {
      now = new Path();
      startX = x;
      startY = y;
      long_ = 0;
      add(x, y);
      return true;
    }

    public boolean start(MotionEvent e, int i) {
      return begin(e.getX(i), e.getY(i));
    }

    public boolean from(MotionEvent e, int i, float[] x, float[] y, long[] t, int n) {
      begin(x[0], y[0]);
      more(e, i, x, y, t, 1, n);
      return true;
    }

    public void more(MotionEvent e, int i, float[] x, float[] y, long[] t, int j, int n) {
      if (now == null) return;
      for (; j < n; j++) add(x[j], y[j]);
    }

    public void draw(MotionEvent e, int i) {
      if (now == null) return;
      for (int h = 0; h < e.getHistorySize(); h++) add(e.getHistoricalX(i, h), e.getHistoricalY(i, h));
      add(e.getX(i), e.getY(i));
    }

    public void lift(MotionEvent e, int i) {
      if (now == null) return;
      draw(e, i);
      now.lineTo(lastX, lastY);
      boolean real = long_ > k.dp(24);
      ink.add(now);
      gone.clear();
      now = null;
      while (ink.size() > 40) ink.remove(0);
      hear(T.s("One stroke{0}, {1} long", e.getPointerCount() > 1 ? T.s(", with the hand resting") : "", Math.round(long_)));
      if (!real) return;
      if (step == 0 && ++lines >= 3) done(0);
      if (step == 6 && e.getPointerCount() > 1) done(6);
    }

    public void drop() {
      now = null;
    }

    public void dot(float x, float y) {
      begin(x, y);
      now.lineTo(lastX + .1f, lastY);
      ink.add(now);
      now = null;
      gone.clear();
      hear(T.s("One dot from the pen"));
      invalidate();
    }

    public boolean second(MotionEvent e, int i) {
      return false;
    }

    public boolean open() {
      return !hand.guard;
    }

    public void grip(MotionEvent e, int i, int j) {
      was.set(to);
      midX = (e.getX(i) + e.getX(j)) / 2;
      midY = (e.getY(i) + e.getY(j)) / 2;
      dist = Math.max(1, (float) Math.hypot(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)));
      angle = (float) Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i));
      zoom = 1;
      turn = 0;
    }

    public void pinch(MotionEvent e, int i, int j) {
      zoom = (float) Math.hypot(e.getX(j) - e.getX(i), e.getY(j) - e.getY(i)) / dist;
      turn = (float) Math.toDegrees(Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i)) - angle);
      if (turn > 180) turn -= 360;
      if (turn < -180) turn += 360;
      float s = Math.max(.3f, Math.min(6, zoom));
      to.set(was);
      to.postTranslate(-midX, -midY);
      to.postScale(s, s);
      to.postRotate(turn);
      to.postTranslate((e.getX(i) + e.getX(j)) / 2, (e.getY(i) + e.getY(j)) / 2);
      placed();
    }

    public void loose(MotionEvent e, int i, int j, long ms) {
      hear(T.s("Pinch of {0} ms: {1}%, {2}°", ms, Math.round(zoom * 100), Math.round(turn)));
      boolean quick = i >= 0 && ms < 330 && zoom < .62f;
      if (quick) {
        whole();
        done(5);
      } else if (zoom > 1.18f || zoom < .8f) done(3);
      if (Math.abs(turn) > 13) done(4);
    }

    public void tap(int n) {
      if (n == 2 && !ink.isEmpty()) gone.add(ink.remove(ink.size() - 1));
      if (n == 3 && !gone.isEmpty()) ink.add(gone.remove(gone.size() - 1));
      invalidate();
      if (n == 2) done(1);
      if (n == 3) done(2);
    }

    public void swipe(int n, float dx, float dy) {}

    public void wake(long ms) {
      handler.postDelayed(() -> {
        hand.tick(SystemClock.uptimeMillis());
        tell(null);
        invalidate();
      }, ms);
    }
  }
}
