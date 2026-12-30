package os.cloudpanels.play;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** One place on a shelf: the cartridge, the plank it stands on with its thread of light, and its name. */
final class Place extends LinearLayout {
  private final Arcade a;
  private final Kit k;
  private final Stand stand;
  private final TextView name;
  /** Null: nothing stands here. */
  Game g;
  /** How many more there are, for the last place of a row that does not show all. */
  private int more;
  private Runnable then;

  Place(Arcade a) {
    super(a);
    this.a = a;
    k = a.k;
    stand = new Stand();
    name = k.most(k.text("", 13, 0xffd7e0ea), 2);
    setOrientation(VERTICAL);
    name.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
    name.setLineSpacing(0, 1.12f);
    k.pad(name, 8, 9, 8, 0);
    k.add(this, stand, -1, 164);
    k.add(this, name, -1, 46);
    k.act(this, () -> {
      if (g != null) stand.go(() -> a.launch(g, false));
      else if (then != null) then.run();
    });
    k.hold(this, () -> {
      if (g != null) a.about(g);
    });
    a.places.add(this);
  }

  /** first, last: at the ends of the plank. light: the colour of the thread under it. */
  void set(Game now, boolean first, boolean last, int light) {
    g = now;
    more = 0;
    then = null;
    put(g == null ? "" : g.title, first, last, light);
  }

  /** The last one: how many are not here, and what shows them. */
  void rest(int n, int light, Runnable r) {
    g = null;
    more = n;
    then = r;
    put(T.s("See all"), false, true, light);
  }

  private void put(String s, boolean first, boolean last, int light) {
    boolean any = g != null || then != null;
    name.setText(s);
    name.setTextColor(g != null && g.gone ? Ink.DIM : 0xffd7e0ea);
    setContentDescription(any ? s : null);
    setClickable(any);
    setFocusable(any);
    setLongClickable(g != null);
    setImportantForAccessibility(any ? IMPORTANT_FOR_ACCESSIBILITY_YES : IMPORTANT_FOR_ACCESSIBILITY_NO);
    stand.set(first, last, light);
  }

  /** Its picture changed. */
  void again() {
    stand.b = null;
    stand.asked = null;
    stand.invalidate();
  }

  protected void drawableStateChanged() {
    super.drawableStateChanged();
    if (stand != null) stand.pressed(isPressed() || isFocused());
  }

  private final class Stand extends View {
    private final Paint p = new Paint(3), line = new Paint(1);
    private final RectF r = new RectF();
    private Bitmap b;
    /** The game whose cartridge was asked for. It is only when this place shows that it is. */
    private Game asked;
    private Shader wood, under;
    private boolean first, last, down;
    private float leaves;
    private int light;

    Stand() {
      super(a);
    }

    void set(boolean first, boolean last, int light) {
      if (asked != g) {
        b = null;
        asked = null;
      }
      this.first = first;
      this.last = last;
      if (this.light != light) under = null;
      this.light = light;
      leaves = 0;
      invalidate();
    }

    void pressed(boolean yes) {
      if (down == yes) return;
      down = yes;
      invalidate();
    }

    /** It goes up, as when it is taken to the console. */
    void go(Runnable then) {
      android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(0, 1);
      v.setDuration(170);
      v.addUpdateListener(x -> {
        leaves = (Float) x.getAnimatedValue();
        invalidate();
      });
      v.start();
      a.main.postDelayed(then, 120);
      a.main.postDelayed(() -> {
        leaves = 0;
        invalidate();
      }, 1500);
    }

    private void ask() {
      int w = getWidth(), h = getHeight() - k.dp(15);
      if (w == 0) return;
      Game mine = asked = g;
      b = a.carts.get(g, w - k.dp(16), h - k.dp(8), x -> {
        if (mine != g) return;
        b = x;
        invalidate();
      }, () -> a.want(mine));
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      wood = under = null;
      asked = null;
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), y = h - k.dp(15), low = h - k.dp(4), one = Math.max(1, k.density);
      if (wood == null) wood = new LinearGradient(0, y, 0, low, 0xff3a4a60, 0xff18212e, Shader.TileMode.CLAMP);
      if (under == null) under = new LinearGradient(0, low, 0, h, light & 0xffffff | 0x70000000, light & 0xffffff, Shader.TileMode.CLAMP);
      if (g != null && asked != g) ask();
      // The plank goes from one side to the other of the row, and the light runs along its lower edge.
      c.save();
      c.clipRect(0, 0, w, h);
      line.setColor(0xff000000);
      line.setShader(under);
      c.drawRect(first ? k.dp(3) : 0, low, last ? w - k.dp(3) : w, h, line);
      line.setShader(wood);
      r.set(first ? 0 : -20, y, last ? w : w + 20, low);
      c.drawRoundRect(r, k.dp(4), k.dp(4), line);
      line.setShader(null);
      line.setColor(0x40ffffff);
      c.drawRect(first ? k.dp(3) : 0, y, last ? w - k.dp(3) : w, y + one, line);
      line.setColor(Skin.light(light, .25f));
      c.drawRect(first ? k.dp(4) : 0, low - 1.5f * one, last ? w - k.dp(4) : w, low, line);
      c.restore();
      if (more > 0) {
        float s = down ? .955f : 1, bw = k.dp(84), bh = k.dp(84), x = (w - bw) / 2;
        c.save();
        c.scale(s, s, w / 2, y);
        r.set(x, y - bh - k.dp(18), x + bw, y - k.dp(18));
        line.setColor(Ink.mix(light, 0xff0d1622, .78f));
        c.drawRoundRect(r, k.dp(20), k.dp(20), line);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(1.4f * one);
        line.setColor(Ink.alpha(light, .7f));
        c.drawRoundRect(r, k.dp(20), k.dp(20), line);
        line.setStyle(Paint.Style.FILL);
        line.setColor(0xfff2f6fa);
        line.setTypeface(k.semi);
        line.setTextAlign(Paint.Align.CENTER);
        line.setTextSize(k.dp(24));
        c.drawText("+" + more, w / 2, r.centerY() + k.dp(8.5f), line);
        c.restore();
        return;
      }
      if (g == null || b == null) return;
      float bw = b.getWidth(), x = (w - bw) / 2;
      // Its shadow on the plank.
      line.setColor(0x66000000);
      r.set(x + bw * .08f, y - k.dp(2), x + bw * .92f, y + k.dp(5));
      c.drawOval(r, line);
      float s = down ? .955f : 1;
      c.save();
      c.scale(s, s, w / 2, y);
      p.setAlpha(Math.round((g.gone ? 90 : 255) * (1 - leaves)));
      c.drawBitmap(b, x, y - b.getHeight() - leaves * k.dp(26), p);
      if (g.loved) {
        float cx = x + bw - k.dp(13), cy = y - k.dp(16);
        line.setColor(0xf0121b28);
        c.drawCircle(cx, cy, k.dp(13), line);
        c.translate(cx - k.dp(8), cy - k.dp(8));
        k.glyph("heart", 16, 0xffff919d).draw(c);
      }
      c.restore();
    }
  }
}
