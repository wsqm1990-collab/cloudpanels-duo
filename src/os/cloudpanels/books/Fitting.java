package os.cloudpanels.books;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** Where he fits the page to his eyes: it stays below, and the page above changes as he touches. */
final class Fitting {
  private final Study s;
  private final Kit k;
  final LinearLayout view;
  private final LinearLayout body;
  private int tab;
  private static int last;

  Fitting(Study s) {
    this.s = s;
    k = s.k;
    view = k.pad(k.col(), 18, 12, 18, 16);
    view.setBackgroundColor(0xff101823);
    view.setClickable(true);
    LinearLayout head = k.row();
    k.add(head, body = k.col(), 0, -2, 1); // Only to know its width; it goes to its place right after.
    head.removeAllViews();
    tab = last;
    tabs = k.row();
    k.add(head, tabs, 0, -2, 1);
    k.add(head, k.icon("close", T.s("Close"), 20, Ink.MUTED, 0, () -> s.fit(false)), 46, 46);
    k.put(view, head);
    k.gap(view, 12);
    k.put(view, body);
    fill();
  }

  private final LinearLayout tabs;

  private void fill() {
    last = tab;
    tabs.removeAllViews();
    k.add(tabs, k.tabs(new String[] {T.s("Letters"), T.s("Page"), T.s("Light~2")}, null, tab, n -> {
      tab = n;
      fill();
    }), -2, -2);
    body.removeAllViews();
    if (tab == 0) letters();
    else if (tab == 1) page();
    else {
      Quick.light(k, body);
      k.gap(body, 6);
      k.put(body, k.text(T.s("The warm light is kind to the eyes at night."), 13, Ink.DIM));
    }
  }

  private void letters() {
    HorizontalScrollView along = new HorizontalScrollView(s);
    along.setHorizontalScrollBarEnabled(false);
    LinearLayout r = k.row();
    for (int i = 0; i < Look.FACES.length; i++) {
      final int n = i;
      boolean on = i == s.look.face;
      if (i > 0) k.gap(r, 9);
      LinearLayout c = k.pad(k.col(), 8, 7);
      c.setGravity(Gravity.CENTER);
      c.setBackground(Ink.touch(k.density, on ? 0xff22312c : Ink.RAISED, 12, on ? 0xffc5ef62 : 0));
      TextView big = new TextView(s);
      big.setText("Aa");
      big.setTypeface(Pen.face(s, i, 0));
      big.setTextSize(26 * Look.TO[i]);
      big.setTextColor(on ? Ink.LIME : Ink.TEXT);
      big.setIncludeFontPadding(false);
      big.setGravity(Gravity.CENTER);
      k.add(c, big, -2, 36);
      k.gap(c, 3);
      k.add(c, k.text(Look.NAMES[i], 12.5f, on ? Ink.LIME : Ink.MUTED), -2, -2);
      c.setContentDescription(Look.NAMES[i]);
      k.act(c, () -> {
        s.look.face = n;
        s.restyle();
        fill();
      });
      k.add(r, c, 104, 74);
    }
    along.addView(r);
    k.put(body, along);
    k.gap(body, 14);
    LinearLayout size = k.row();
    TextView small = k.strong("A", 15, Ink.TEXT), large = k.strong("A", 27, Ink.TEXT);
    Kit.Slider[] at = new Kit.Slider[1];
    k.add(size, step(small, T.s("Smaller letters"), -1, at), 52, 48);
    k.gap(size, 8);
    at[0] = k.slider(T.s("Size of the letters"), 0, Look.SIZES.length - 1, s.look.size, (v, done) -> {
      if (!done || v == s.look.size) return;
      s.look.size = v;
      s.restyle();
    });
    k.add(size, at[0], 0, 48, 1);
    k.gap(size, 8);
    k.add(size, step(large, T.s("Larger letters"), 1, at), 52, 48);
    k.put(body, size);
  }

  private View step(TextView t, String name, int way, Kit.Slider[] at) {
    t.setGravity(Gravity.CENTER);
    t.setBackground(Ink.touch(k.density, Ink.RAISED, 10, 0));
    t.setContentDescription(name);
    k.act(t, () -> {
      int n = Math.max(0, Math.min(Look.SIZES.length - 1, s.look.size + way));
      if (n == s.look.size) return;
      s.look.size = n;
      at[0].set(n);
      s.restyle();
    });
    return t;
  }

  private void page() {
    LinearLayout r = k.row();
    for (int i = 0; i < Look.PAPERS.length; i++) {
      final int n = i;
      if (i > 0) k.gap(r, 8);
      TextView c = new TextView(s);
      c.setText("A");
      c.setGravity(Gravity.CENTER);
      c.setIncludeFontPadding(false);
      c.setTypeface(Pen.face(s, 0, 0));
      c.setTextSize(21);
      c.setTextColor(Look.PAPERS[i][1]);
      c.setBackground(Ink.touch(k.density, Look.PAPERS[i][0], 12, i == s.look.paper ? 0xffc5ef62 : 0xff3a4a5f));
      c.setContentDescription(Look.PAPER[i]);
      k.act(c, () -> {
        s.look.paper = n;
        s.repaper();
        fill();
      });
      k.add(r, c, 0, 50, 1);
    }
    k.put(body, r);
    k.gap(body, 12);
    LinearLayout two = k.row();
    k.add(two, three(T.s("Lines"), s.look.space, true, n -> {
      s.look.space = n;
      s.restyle();
      fill();
    }), 0, -2, 1);
    k.gap(two, 14);
    k.add(two, three(T.s("Margins"), s.look.margin, false, n -> {
      s.look.margin = n;
      s.restyle();
      fill();
    }), 0, -2, 1);
    k.put(body, two);
    k.gap(body, 6);
    k.setting(body, null, T.s("Straight on both sides"), null, k.flip(T.s("Straight on both sides"), s.look.even, yes -> {
      s.look.even = yes;
      s.restyle();
    }));
    k.setting(body, null, T.s("Split words at the end of the line"), null, k.flip(T.s("Split words"), s.look.cuts, yes -> {
      s.look.cuts = yes;
      s.restyle();
    }));
    if (k.land())
      k.setting(body, null, T.s("Two pages side by side"), null, k.flip(T.s("Two pages side by side"), s.look.two, yes -> {
        s.look.two = yes;
        s.restyle();
      }));
  }

  /** Three ways of the same thing, drawn as they are. */
  private LinearLayout three(String name, int on, final boolean lines, Kit.Pick pick) {
    LinearLayout c = k.col();
    k.put(c, k.text(name, 13, Ink.MUTED));
    k.gap(c, 6);
    LinearLayout r = k.row();
    String[] says = lines ? new String[] {T.s("Close lines"), T.s("Usual lines"), T.s("Open lines")} : new String[] {T.s("Narrow margins"), T.s("Usual margins"), T.s("Wide margins")};
    for (int i = 0; i < 3; i++) {
      final int n = i;
      if (i > 0) k.gap(r, 7);
      final int ink = i == on ? Ink.LIME : Ink.MUTED;
      View v = new View(s) {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        protected void onDraw(Canvas g) {
          float d = k.density, w = getWidth(), h = getHeight(), side = lines ? w * .28f : w * (.2f + .07f * n), gap = lines ? (4.6f + 1.9f * n) * d : 6 * d;
          p.setColor(ink);
          p.setStrokeWidth(1.7f * d);
          p.setStrokeCap(Paint.Cap.ROUND);
          int many = lines ? 3 : 4;
          for (int l = 0; l < many; l++) {
            float y = h / 2 + (l - (many - 1) / 2f) * gap;
            g.drawLine(side, y, w - side, y, p);
          }
        }
      };
      v.setBackground(Ink.touch(k.density, i == on ? 0xff22312c : Ink.RAISED, 10, i == on ? 0x99c5ef62 : 0));
      v.setContentDescription(says[i]);
      k.act(v, () -> pick.at(n));
      k.add(r, v, 0, 46, 1);
    }
    k.put(c, r);
    return c;
  }
}
