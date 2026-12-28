package os.cloudpanels.cloude;

import android.graphics.*;
import android.view.View;
import java.util.*;

/** The hour over the picture of the lock, and the day under it: thin and quiet, or as on the cover of a comic. */
final class Hour extends View {
  private static final String[] DAYS = {"domingo", "segunda-feira", "terça-feira", "quarta-feira", "quinta-feira", "sexta-feira", "sábado"};
  private static final String[] MONTHS = {"janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"};

  private final Kit k;
  private final boolean comic, day, middle;
  /** How tall the letters of the hour are, in dp. */
  private final float size;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
  private Bitmap pic;
  private String hour = "", date = "";

  Hour(Kit k, float size, boolean comic, boolean day, boolean middle) {
    super(k.a);
    this.k = k;
    this.size = size * k.density;
    this.comic = comic;
    this.day = day;
    this.middle = middle;
    tick();
  }

  void tick() {
    String h = Bits.hour(getContext());
    Calendar t = Calendar.getInstance();
    int d = t.get(Calendar.DAY_OF_MONTH);
    String s = DAYS[t.get(Calendar.DAY_OF_WEEK) - 1] + ", " + (d == 1 ? "1º" : "" + d) + " de " + MONTHS[t.get(Calendar.MONTH)];
    if (h.equals(hour) && s.equals(date)) return;
    hour = h;
    date = s;
    setContentDescription(day ? hour + ", " + date : hour);
    pic = null;
    invalidate();
  }

  private float line() {
    return comic ? size * .175f : size * .165f;
  }

  protected void onMeasure(int w, int h) {
    setMeasuredDimension(MeasureSpec.getSize(w), Math.round(size * (comic ? 1.02f : .92f) + (day ? line() * 1.95f : 0)));
  }

  /** Painted once for each minute, letter by letter, which the graphics chip does not do well with letters this big. */
  private void paint(Canvas c, float w) {
    Typeface big = comic ? Ink.impact(getContext()) : Ink.clock(getContext());
    p.setTextAlign(Paint.Align.LEFT);
    p.setTypeface(big);
    p.setTextSize(size);
    float wide = p.measureText(hour), lean = comic ? size * .10f : 0, x = middle ? (w - wide) / 2 : comic ? size * .06f : 0, y = size * (comic ? .90f : .80f);
    if (!comic) {
      p.setShadowLayer(size * .10f, 0, size * .02f, 0x66000000);
      p.setColor(0xffffffff);
      c.drawText(hour, x, y, p);
      if (day) {
        p.setTypeface(k.medium);
        p.setTextSize(line());
        p.setShadowLayer(line() * .4f, 0, line() * .06f, 0x88000000);
        c.drawText(date, middle ? (w - p.measureText(date)) / 2 : size * .03f, y + line() * 1.95f, p);
      }
      p.clearShadowLayer();
      return;
    }
    c.save();
    c.translate(0, y);
    c.skew(-.12f, 0);
    p.setStrokeJoin(Paint.Join.ROUND);
    for (int i = 0; i < 2; i++) {
      // Behind, the same in red, a little down and to the side.
      float d = i == 0 ? size * .05f : 0;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(size * (i == 0 ? .085f : .07f));
      p.setColor(0xff05070d);
      c.drawText(hour, x + d, d, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(i == 0 ? 0xffd0142f : 0xffffffff);
      c.drawText(hour, x + d, d, p);
    }
    if (day) {
      String s = date.toUpperCase(new Locale("pt"));
      p.setTypeface(Ink.balloon(getContext()));
      p.setTextSize(line());
      float at = middle ? (w - p.measureText(s)) / 2 : size * .08f, down = line() * 1.52f;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(line() * .24f);
      p.setColor(0xff05070d);
      c.drawText(s, at, down, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xffffffff);
      c.drawText(s, at, down, p);
    }
    c.restore();
  }

  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    if (w == 0 || h == 0) return;
    if (pic == null || pic.getWidth() != w || pic.getHeight() != h) {
      pic = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      paint(new Canvas(pic), w);
    }
    c.drawBitmap(pic, 0, 0, null);
  }
}
