package os.cloudpanels.books;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** Some words of the page that he holds: the two ends that can be pulled, and what can be done with them. */
final class Grasp extends View {
  private final Study s;
  private final Kit k;
  /** The words; and the first one, that the finger took. */
  int part, from, to;
  private int first, last;
  /** They are painted already. Null: they are not. */
  Marks.Glow glow;
  private final List<float[]> boxes = new ArrayList<>();
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final RectF r = new RectF();
  private View bar;
  /** The end that the finger has: -1, where they begin; 1, where they end; 0, none. */
  private int end;
  private float downX, downY, offX, offY;
  private final float d;

  Grasp(Study s, int part, int from, int to) {
    super(s);
    this.s = s;
    k = s.k;
    d = k.density;
    this.part = part;
    this.from = first = from;
    this.to = last = to;
    measure();
    setContentDescription(words());
  }

  String words() {
    return s.now == null || s.now.g == null ? "" : s.now.g.part.words(from, to).replaceAll("\\s+", " ").trim();
  }

  // ---- The first finger, that is still on the page ---------------------------------------------------------------------------------

  /** It goes on, and takes the words on its way. */
  void pull(float x, float y) {
    int l = s.letter(x, y, true);
    if (l < 0) return;
    int[] w = reach(l);
    set(Math.min(first, w[0]), Math.max(last, w[1]));
  }

  /** The word at a letter; or only the sign that is there. */
  private int[] reach(int l) {
    Part t = s.now.g.part;
    char c = t.text[l];
    int[] w = Character.isLetterOrDigit(c) || c == '\u00ad' ? Says.word(t, l) : null;
    return w != null ? w : c <= ' ' || c == '\u00a0' ? new int[] {l, l} : new int[] {l, l + 1};
  }

  private void set(int a, int b) {
    if (a == from && b == to || b <= a) return;
    from = a;
    to = b;
    measure();
    invalidate();
  }

  /** Whether an end of them is in the finger. */
  boolean pulled() {
    return end != 0;
  }

  /** Another page is on the screen. */
  void moved() {
    measure();
    invalidate();
  }

  /** Where they are on the page of now. */
  void measure() {
    boxes.clear();
    Leaf l = s.now;
    if (l == null || l.g == null || l.part != part || !(s.maker instanceof Words)) return;
    Words w = (Words) s.maker;
    for (int i = 0; i < w.columns() && l.page + i < l.g.pages; i++)
      for (float[] b : l.g.boxes(l.page + i, from, to, s.ruler())) boxes.add(new float[] {b[0] + w.left(i), b[1] + w.above(), b[2] + w.left(i), b[3] + w.above()});
  }

  protected void onDraw(Canvas c) {
    if (boxes.isEmpty()) return;
    int ink = Look.PAPERS[s.look.paper][3];
    p.setStyle(Paint.Style.FILL);
    p.setColor(ink & 0xffffff | 0x4d000000);
    for (float[] b : boxes) {
      r.set(b[0] - 2 * d, b[1], b[2] + 2 * d, b[3]);
      c.drawRoundRect(r, 3 * d, 3 * d, p);
    }
    p.setColor(ink);
    float[] a = boxes.get(0), z = boxes.get(boxes.size() - 1);
    if (begins()) knob(c, a[0] - 2 * d, a[1], a[3]);
    if (finishes()) knob(c, z[2] + 2 * d, z[1], z[3]);
  }

  /** The words go on from the page before, or to the next one: there is no end to pull there. */
  private boolean begins() {
    return s.now != null && from >= s.now.from;
  }

  private boolean finishes() {
    return s.now != null && to <= s.now.to;
  }

  private void knob(Canvas c, float x, float up, float low) {
    c.drawRect(x - 1.2f * d, up, x + 1.2f * d, low + 3 * d, p);
    c.drawCircle(x, low + 10 * d, 9 * d, p);
  }

  // ---- Pulling the ends --------------------------------------------------------------------------------------------------------------------

  private float far(float x, float y, boolean start) {
    if (boxes.isEmpty() || !(start ? begins() : finishes())) return 9999;
    float[] b = boxes.get(start ? 0 : boxes.size() - 1);
    return (float) Math.hypot(x - (start ? b[0] : b[2]), y - b[3] - 8 * d);
  }

  private final Runnable over = new Runnable() {
    public void run() {
      // It waits in the corner: the words go on in the next page.
      if (end == 0) return;
      s.along(end);
      postDelayed(this, 900);
    }
  };

  public boolean onTouchEvent(MotionEvent e) {
    float x = e.getX(), y = e.getY();
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        downX = x;
        downY = y;
        float a = far(x, y, true), z = far(x, y, false);
        end = Math.min(a, z) > 34 * d ? 0 : a < z ? -1 : 1;
        if (end != 0) {
          float[] b = boxes.get(end < 0 ? 0 : boxes.size() - 1);
          // What is under the finger is the knob; the words are above it.
          offX = (end < 0 ? b[0] + 3 * d : b[2] - 3 * d) - x;
          offY = (b[1] + b[3]) / 2 - y;
          unbar();
        }
        return true;
      case MotionEvent.ACTION_MOVE:
        if (end == 0) return true;
        Calm.moving();
        removeCallbacks(over);
        if (end > 0 && y > getHeight() - 70 * d && x > getWidth() * .7f || end < 0 && y < 60 * d && x < getWidth() * .3f) postDelayed(over, 650);
        int l = s.letter(x + offX, y + offY, true);
        if (l < 0) return true;
        int[] w = reach(l);
        if (end < 0) set(Math.min(w[0], to - 1), to);
        else set(from, Math.max(w[1], from + 1));
        return true;
      case MotionEvent.ACTION_UP:
      case MotionEvent.ACTION_CANCEL:
        removeCallbacks(over);
        if (end != 0) {
          end = 0;
          first = from;
          last = to;
          tidy();
          if (glow != null) s.reshape();
          bar();
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.hypot(x - downX, y - downY) < 24 * d) s.release();
        return true;
      default:
        return true;
    }
  }

  /** Without the empty places at the ends. */
  private void tidy() {
    Part t = s.now == null || s.now.g == null ? null : s.now.g.part;
    if (t == null) return;
    while (to > from + 1 && t.text[to - 1] <= ' ') to--;
    while (from < to - 1 && t.text[from] <= ' ') from++;
    setContentDescription(words());
  }

  // ---- What can be done with them -----------------------------------------------------------------------------------------------------------

  void unbar() {
    if (bar != null) ((ViewGroup) bar.getParent()).removeView(bar);
    bar = null;
  }

  void bar() {
    unbar();
    if (s.now == null || boxes.isEmpty()) {
      s.release();
      return;
    }
    Ink.icon("copy", "M9 8.5h9a1.5 1.5 0 0 1 1.5 1.5v9a1.5 1.5 0 0 1-1.5 1.5H9A1.5 1.5 0 0 1 7.500 19v-9A1.5 1.5 0 0 1 9 8.5ZM4.500 15.500v-10A1.5 1.5 0 0 1 6 4h10");
    LinearLayout b = k.pad(k.col(), 8, 7);
    b.setBackground(Ink.box(k.density, 0xff172230, 15, 0xff3d4d63));
    b.setClickable(true);
    LinearLayout one = k.row();
    one.setGravity(Gravity.CENTER_VERTICAL);
    for (int i = 0; i < 4; i++) {
      final int n = i;
      View dot = new Dot(Look.GLOWS[0][n], glow != null && glow.color == n);
      dot.setContentDescription(T.s("Highlight in {0}", Look.GLOW[n].toLowerCase(T.locale)));
      k.act(dot, () -> s.paint(n));
      k.add(one, dot, 44, 46);
    }
    k.gap(one, 4);
    k.add(one, k.icon("edit", T.s("Write a note"), 21, Ink.TEXT, 0, s::note), 46, 46);
    k.add(one, k.icon("copy", T.s("Copy"), 21, Ink.TEXT, 0, s::copy), 46, 46);
    k.add(one, k.icon("search", T.s("Search in the book"), 21, Ink.TEXT, 0, () -> s.find(words())), 46, 46);
    if (glow != null) k.add(one, k.icon("trash", T.s("Take the highlight off"), 21, 0xffff8f8f, 0, s::unpaint), 46, 46);
    k.add(b, one, -2, -2);
    k.gap(b, 5);
    LinearLayout two = k.row();
    word(two, T.s("Meaning"), s::sense);
    k.gap(two, 6);
    word(two, T.s("Translate"), s::translate);
    if (named()) {
      k.gap(two, 6);
      word(two, T.s("Who is this?"), s::who);
    }
    k.add(b, two, -1, -2);
    bar = b;
    b.measure(View.MeasureSpec.makeMeasureSpec(getWidth(), View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(getHeight(), View.MeasureSpec.AT_MOST));
    int w = b.getMeasuredWidth(), h = b.getMeasuredHeight();
    float[] a = boxes.get(0), z = boxes.get(boxes.size() - 1);
    float left = boxes.size() == 1 ? (a[0] + a[2]) / 2 - w / 2f : (getWidth() - w) / 2f;
    // Above the words; or below them, away from the knobs; or in the middle of them, when they take the whole page.
    float y = a[1] - h - 12 * d;
    if (y < 8 * d) y = z[3] + 26 * d;
    if (y + h > getHeight() - 8 * d) y = (getHeight() - h) / 2f;
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2);
    lp.leftMargin = Math.round(Math.max(8 * d, Math.min(getWidth() - w - 8 * d, left)));
    lp.topMargin = Math.round(y);
    ((FrameLayout) getParent()).addView(b, lp);
  }

  private void word(LinearLayout in, String name, Runnable go) {
    TextView t = k.fit(k.chip(name, false, go));
    t.setGravity(Gravity.CENTER);
    k.add(in, t, 0, 42, 1);
  }

  /** They look like the name of somebody, or of some place: with a capital, and not only because a sentence begins there. */
  private boolean named() {
    String w = words();
    if (w.length() < 2 || w.length() > 48 || !Character.isUpperCase(w.charAt(0)) || w.split(" ").length > 6 || w.matches(".*[.!?;:].+")) return false;
    int[] f = Says.sentence(s.now.g.part, from);
    if (f == null || w.contains(" ")) return true;
    int a = f[0];
    while (a < from && !Character.isLetterOrDigit(s.now.g.part.text[a])) a++;
    return a < from || s.name(w);
  }

  private final class Dot extends View {
    private final int color;
    private final boolean on;

    Dot(int color, boolean on) {
      super(s);
      this.color = color;
      this.on = on;
    }

    protected void onDraw(Canvas c) {
      float x = getWidth() / 2f, y = getHeight() / 2f;
      p.setStyle(Paint.Style.FILL);
      p.setColor(color);
      c.drawCircle(x, y, 13 * d, p);
      if (!on) return;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(2.4f * d);
      p.setColor(Ink.LIME);
      c.drawCircle(x, y, 17.5f * d, p);
    }
  }
}
