package os.cloudpanels.notes;

import android.graphics.*;
import java.util.*;
import os.cloudpanels.cloude.T;

/** The papers: what is printed on a page before anybody writes. */
final class Paper {
  static final int PLAIN = 0, LINES = 1, SQUARES = 2, DOTS = 3, DAY = 4, LIST = 5, CORNELL = 6, STORY = 7, WEEK = 8, MUSIC = 9;
  static final String[] NAMES = {T.s("Smooth"), T.s("Ruled"), T.s("Squared"), T.s("Dotted"), T.s("Day"), T.s("List"), T.s("Study"), T.s("Comic script"), T.s("Week"), T.s("Music")};
  static final String[] TINTS = {T.s("Cream"), T.s("White"), T.s("Light blue"), T.s("Night")};
  private static final int[] BACK = {0xfff7f1e3, 0xffffffff, 0xffeaf2f8, 0xff151d28}, LINE = {0xffd9cdb2, 0xffd3dae3, 0xffc0d3e2, 0xff2d3a4b}, STRONG = {0xffc9ae7c, 0xffaebccc, 0xff95b5cf, 0xff48607b}, WORD = {0xff9c8a62, 0xff8794a5, 0xff6f93b2, 0xff7f93ab};
  /** Between two lines, and where the first one is. */
  static final float GAP = 57, TOP = 128;

  private Paper() {}

  static int back(int tint) {
    return BACK[tint & 3];
  }

  /** What one writes with on it, when nothing else was chosen. */
  static int ink(int tint) {
    return tint == 3 ? 0xffe9eef5 : 0xff1c2a44;
  }

  /** An ink as it is seen on this paper: the dark ones turn light on a dark page, and white turns gray on a light one. */
  static int seen(int c, int tint) {
    float r = Color.red(c) / 255f, g = Color.green(c) / 255f, b = Color.blue(c) / 255f;
    float top = Math.max(r, Math.max(g, b)), low = Math.min(r, Math.min(g, b)), l = (top + low) / 2, chroma = top - low, to;
    boolean plain = chroma < .25f;
    if ((tint & 3) == 3 && l < .62f) to = plain ? 1 - l * .5f : .67f;
    else if ((tint & 3) != 3 && l > .8f && plain) to = .42f;
    else return c;
    float rich = chroma <= 0 ? 0 : Math.min(plain ? .32f : .88f, chroma / (1 - Math.abs(2 * l - 1)));
    float span = (1 - Math.abs(2 * to - 1)) * rich, from = to - span / 2, k = chroma <= 0 ? 0 : span / chroma;
    return Color.argb(Color.alpha(c), Math.round((from + (r - low) * k) * 255), Math.round((from + (g - low) * k) * 255), Math.round((from + (b - low) * k) * 255));
  }

  /** On a canvas where one point is one of the page. */
  static void draw(Canvas c, int kind, int tint, Typeface face) {
    tint &= 3;
    int w = Page.W, h = Page.H;
    c.drawColor(BACK[tint]);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(LINE[tint]);
    p.setStrokeWidth(1.7f);
    q.setColor(STRONG[tint]);
    q.setStrokeWidth(2.4f);
    Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    t.setTypeface(face);
    t.setTextSize(25);
    t.setColor(WORD[tint]);
    switch (kind) {
      case LINES:
        for (float y = TOP; y < h - 20; y += GAP) c.drawLine(0, y, w, y, p);
        q.setColor(tint == 3 ? 0xff6b4450 : 0xffeab5ab);
        c.drawLine(96, 0, 96, h, q);
        break;
      case SQUARES:
        for (float x = 0; x < w; x += 40) c.drawLine(x, 0, x, h, p);
        for (float y = 0; y < h; y += 40) c.drawLine(0, y, w, y, p);
        break;
      case DOTS:
        p.setColor(STRONG[tint]);
        for (float y = 40; y < h; y += 40) for (float x = 40; x < w; x += 40) c.drawCircle(x, y, 2.3f, p);
        break;
      case DAY: {
        float top = 118, gap = (h - top - 34) / 18;
        for (int i = 0; i <= 17; i++) {
          float y = top + gap * i;
          c.drawLine(112, y, w - 24, y, i % 6 == 0 ? q : p);
          c.drawText(String.format(Locale.US, "%02d h", 6 + i), 26, y + 9, t);
          c.drawLine(112, y + gap / 2, 142, y + gap / 2, p);
        }
        c.drawLine(24, 84, w - 24, 84, q);
        break;
      }
      case LIST: {
        t.setTextSize(24);
        q.setStyle(Paint.Style.STROKE);
        for (float y = TOP + 20; y < h - 30; y += 70) {
          c.drawLine(110, y, w - 34, y, p);
          c.drawRoundRect(new RectF(40, y - 42, 80, y - 2), 9, 9, q);
        }
        break;
      }
      case CORNELL:
        for (float y = TOP; y < h - 330; y += GAP) c.drawLine(300, y, w, y, p);
        c.drawLine(280, 92, 280, h - 300, q);
        c.drawLine(0, 92, w, 92, q);
        c.drawLine(0, h - 300, w, h - 300, q);
        c.drawText(T.s("Subject"), 26, 60, t);
        c.drawText(T.s("Questions"), 26, 132, t);
        c.drawText(T.s("Summary"), 26, h - 262, t);
        break;
      case STORY: {
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeWidth(3);
        for (int i = 0; i < 3; i++) {
          float y = 96 + i * 498;
          c.drawRect(34, y, 556, y + 440, q);
          c.drawText(T.s("Frame"), 590, y + 26, t);
          for (int j = 0; j < 7; j++) c.drawLine(590, y + 82 + j * GAP, w - 30, y + 82 + j * GAP, p);
        }
        c.drawText(T.s("Page"), 34, 62, t);
        break;
      }
      case WEEK: {
        String[] d = {T.s("Sunday"), T.s("Monday~3"), T.s("Tuesday~2"), T.s("Wednesday~2"), T.s("Thursday~2"), T.s("Friday~2"), T.s("Saturday"), T.s("notes")};
        float cw = (w - 60) / 2f, ch = (h - 70) / 4f;
        for (int i = 0; i < 8; i++) {
          float x = 22 + (i % 2) * (cw + 16), y = 36 + (i / 2) * ch;
          c.drawText(d[i], x + 8, y + 24, t);
          c.drawLine(x, y + 38, x + cw, y + 38, q);
          for (float g = y + 38 + 52; g < y + ch - 18; g += 52) c.drawLine(x, g, x + cw, g, p);
        }
        break;
      }
      case MUSIC:
        p.setColor(STRONG[tint]);
        for (float y = 110; y + 80 < h; y += 168) for (int j = 0; j < 5; j++) c.drawLine(40, y + j * 19, w - 40, y + j * 19, p);
        break;
      default:
        break;
    }
  }
}
