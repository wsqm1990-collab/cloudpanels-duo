package os.cloudpanels.play;

import android.graphics.*;
import android.view.View;
import os.cloudpanels.cloude.Ink;

/** The ways to walk, as they are on the screen: to be seen, and to be chosen. */
final class Ways {
  private Ways() {}

  /** Around x, y, in a place so wide. g: the ones of glass; null: the ones of the material k. held: the side to where one is pushed. */
  static void paint(Canvas c, Glass g, Skin k, int walk, float x, float y, float size, int held) {
    if (!Walk.both(walk)) {
      one(c, g, k, walk == Walk.STICK, x, y, size, held);
      return;
    }
    boolean stick = Walk.leads(walk);
    float a = size * .7f, b = size * .52f;
    one(c, g, k, stick, x - size * .17f, y - size * .15f, a, held);
    one(c, g, k, !stick, x + size * .27f, y + size * .25f, b, 0);
  }

  private static void one(Canvas c, Glass g, Skin k, boolean stick, float x, float y, float size, int held) {
    if (!stick) {
      if (g != null) g.cross(c, x, y, size, held);
      else k.cross(c, x, y, size * 1.08f, held);
      return;
    }
    float dx = (held >> 3 & 1) - (held >> 2 & 1), dy = (held >> 1 & 1) - (held & 1), n = (float) Math.max(1, Math.hypot(dx, dy)), far = size * .15f;
    if (g != null) {
      g.ring(c, x, y, size, held, false, false);
      g.knob(c, x + dx / n * far, y + dy / n * far, size * Glass.KNOB, held != 0, "");
    } else {
      k.well(c, x, y, size, held);
      k.cap(c, x + dx / n * far, y + dy / n * far, size * Glass.KNOB, held != 0);
    }
  }

  /** One of the three, as it is, to be chosen. */
  static final class Tile extends View {
    private final Stage s;
    private final int walk;
    private final boolean on;
    /** Null: as in the game now. */
    private final Plan plan;
    private Bitmap b;

    Tile(Stage s, int walk, boolean on, Plan plan, Runnable r) {
      super(s);
      this.s = s;
      this.walk = walk;
      this.on = on;
      this.plan = plan;
      setContentDescription(Walk.name(walk));
      s.k.act(this, r);
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      if (w == 0) return;
      float u = s.k.density;
      if (b == null || b.getWidth() != w) {
        b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        paint(new Canvas(b), w, h, u);
      }
      c.drawBitmap(b, 0, 0, null);
      if (!on && !isPressed() && !isFocused()) return;
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3 * u);
      p.setColor(Ink.LIME);
      c.drawRoundRect(new RectF(1.5f * u, 1.5f * u, w - 1.5f * u, h - 1.5f * u), 12 * u, 12 * u, p);
    }

    private void paint(Canvas c, int w, int h, float u) {
      Path in = new Path();
      in.addRoundRect(new RectF(0, 0, w, h), 13 * u, 13 * u, Path.Direction.CW);
      c.clipPath(in);
      boolean free = plan != null || s.free;
      Plan q = plan != null ? plan : s.plan;
      Skin k = Skin.of(s.p.getString("material", "noite"));
      if (free) c.drawColor(0xff1d4a68);
      else k.body(c, w + 40 * u, h + 70 * u, new RectF(0, -400 * u, w + 40 * u, -100 * u), u, "", s.k.medium);
      float foot = 26 * u, size = Math.min(w * .86f, (h - foot) * .9f);
      Ways.paint(c, free ? new Glass(q == null ? Plan.PLAIN : q.color) : null, k, walk, w / 2f, (h - foot) / 2, size, 0);
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(0xd8080b10);
      c.drawRect(0, h - foot, w, h, p);
      p.setColor(0xffffffff);
      p.setTypeface(s.k.medium);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTextSize(12.5f * u);
      c.drawText(Walk.name(walk), w / 2f, h - 8.5f * u, p);
    }

    protected void drawableStateChanged() {
      super.drawableStateChanged();
      invalidate();
    }
  }
}
