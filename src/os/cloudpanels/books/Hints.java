package os.cloudpanels.books;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import os.cloudpanels.cloude.*;

/** Over the page, the first time: where to touch. */
final class Hints extends View {
  private final Kit k;
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
  private final Path way = new Path();

  Hints(Context c, Kit k, Runnable done) {
    super(c);
    this.k = k;
    setContentDescription(T.s("How to read a book. Tap the right side to go on, the left side to go back, and the middle to see the buttons."));
    setOnClickListener(v -> done.run());
  }

  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    float a = w * .28f, b = w * .68f, d = k.density;
    c.drawColor(0xee0a1018);
    p.setStyle(Paint.Style.FILL);
    p.setColor(0x26c5ef62);
    c.drawRect(0, 0, a, h, p);
    c.drawRect(b, 0, w, h, p);
    p.setColor(0x66c5ef62);
    p.setStrokeWidth(d);
    c.drawLine(a, 0, a, h, p);
    c.drawLine(b, 0, b, h, p);
    float y = h * .36f;
    arrow(c, a / 2, y, -1);
    arrow(c, (b + w) / 2, y, 1);
    text(c, T.s("Back"), a / 2, y + 48 * d, 17, true, Ink.TEXT);
    text(c, T.s("Go on~2"), (b + w) / 2, y + 48 * d, 17, true, Ink.TEXT);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(3 * d);
    p.setColor(Ink.LIME);
    float x = (a + b) / 2;
    for (int i = -1; i <= 1; i++) c.drawLine(x - 15 * d, y + i * 9 * d, x + 15 * d, y + i * 9 * d, p);
    text(c, T.s("Buttons"), x, y + 48 * d, 17, true, Ink.TEXT);
    // The corner that marks the page.
    way.rewind();
    float rx = w - 34 * d;
    way.moveTo(rx, 0);
    way.lineTo(rx + 15 * d, 0);
    way.lineTo(rx + 15 * d, 30 * d);
    way.lineTo(rx + 7.5f * d, 24 * d);
    way.lineTo(rx, 30 * d);
    way.close();
    p.setStyle(Paint.Style.FILL);
    p.setColor(0xffc8452f);
    c.drawPath(way, p);
    p.setTextAlign(Paint.Align.RIGHT);
    line(c, T.s("Tap this corner to mark the page"), rx - 12 * d, 24 * d, 14, Ink.TEXT);
    y = h * .56f;
    String[] say = {T.s("Or slide the page with the finger."), T.s("Two fingers make the letters larger."), T.s("The volume buttons turn the page too."), T.s("Hold a word to know what it means, or to highlight it."), T.s("Hold a picture to see it up close."), T.s("In the middle: letters, page, contents and light.")};
    for (String s : say) {
      text(c, s, w / 2f, y, 15, false, Ink.TEXT);
      y += 27 * d;
    }
    text(c, T.s("Tap to start"), w / 2f, h - 46 * d, 16, true, Ink.LIME);
  }

  private void arrow(Canvas c, float x, float y, int to) {
    float u = 13 * k.density;
    way.rewind();
    way.moveTo(x - to * u * .5f, y - u);
    way.lineTo(x + to * u * .5f, y);
    way.lineTo(x - to * u * .5f, y + u);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    p.setStrokeWidth(4 * k.density);
    p.setColor(Ink.LIME);
    c.drawPath(way, p);
  }

  private void text(Canvas c, String s, float x, float y, float size, boolean strong, int color) {
    p.setTextAlign(Paint.Align.CENTER);
    p.setTypeface(strong ? k.semi : k.regular);
    line(c, s, x, y, size, color);
  }

  private void line(Canvas c, String s, float x, float y, float size, int color) {
    p.setStyle(Paint.Style.FILL);
    p.setTextSize(size * k.density);
    p.setColor(color);
    float w = p.measureText(s), most = getWidth() - 28 * k.density;
    if (w > most) p.setTextSize(size * k.density * most / w);
    c.drawText(s, x, y, p);
  }
}
