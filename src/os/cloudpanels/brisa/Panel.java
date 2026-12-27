package os.cloudpanels.brisa;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** A window that hangs from a button, with the sheet still in sight around it. */
public final class Panel {
  final Table a;
  final Kit k;
  public final LinearLayout body, head;
  private final FrameLayout veil;
  private final LinearLayout card;
  public final ScrollView scroll;
  private final View from;
  private final int wide;
  public Runnable onClose;
  private boolean on;

  /** from: the button it comes from; null: the middle of the screen. */
  public Panel(Table a, String title, View from, int wide) {
    this.a = a;
    this.from = from;
    k = a.k;
    this.wide = Math.min(wide, k.width() - 16);
    veil = new FrameLayout(a);
    veil.setOnClickListener(v -> close());
    card = k.col();
    card.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    card.setClickable(true);
    head = k.pad(k.row(), 18, 6, 8, 2);
    if (title != null) {
      k.add(head, k.one(k.title(title, 18)), 0, 44, 1).setGravity(Gravity.CENTER_VERTICAL);
      k.put(card, head);
    }
    scroll = new ScrollView(a);
    scroll.setVerticalFadingEdgeEnabled(false);
    body = k.pad(k.col(), 14, title == null ? 14 : 2, 14, 14);
    scroll.addView(body);
    k.add(card, scroll, -1, 0, 1);
  }

  /** Without the scroll of its own: what goes inside scrolls by itself. */
  public LinearLayout fixed(int height) {
    card.removeView(scroll);
    LinearLayout in = k.pad(k.col(), 10, 2, 10, 10);
    k.add(card, in, -1, height);
    tall = -2;
    return in;
  }

  private int tall = -3;

  public Panel show() {
    if (a.panel != null) a.panel.close();
    a.panel = this;
    on = true;
    card.measure(View.MeasureSpec.makeMeasureSpec(k.dp(wide), View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
    place();
    a.over.addView(veil, new FrameLayout.LayoutParams(-1, -1));
    card.setAlpha(0);
    card.setTranslationY(-k.dp(8));
    card.animate().alpha(1).translationY(0).setDuration(120).start();
    return this;
  }

  private void place() {
    int w = k.dp(wide), room = a.over.getHeight() - k.dp(66), h;
    if (tall == -2) h = Math.min(room, card.getMeasuredHeight());
    else {
      scroll.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
      h = Math.min(room, scroll.getMeasuredHeight() + (head.getParent() == null ? 0 : k.dp(54)) + k.dp(2));
    }
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h);
    if (from == null) {
      lp.gravity = Gravity.CENTER;
    } else {
      int[] at = new int[2], me = new int[2];
      from.getLocationInWindow(at);
      a.over.getLocationInWindow(me);
      int mid = at[0] - me[0] + from.getWidth() / 2;
      lp.leftMargin = Math.max(k.dp(8), Math.min(a.over.getWidth() - w - k.dp(8), mid - w / 2));
      lp.topMargin = k.dp(58);
    }
    if (card.getParent() == null) veil.addView(card, lp);
    else card.setLayoutParams(lp);
  }

  /** What is inside changed its size. */
  public void fit() {
    if (on) place();
  }

  public boolean on() {
    return on;
  }

  public void close() {
    if (!on) return;
    on = false;
    if (a.panel == this) a.panel = null;
    a.over.removeView(veil);
    if (onClose != null) onClose.run();
  }

  /** A line that does something. */
  public LinearLayout line(LinearLayout in, String icon, String name, String about, Runnable r) {
    LinearLayout l = k.pad(k.row(), 10, 9);
    l.setBackground(Ink.touch(k.density, 0x00101010, 10, 0));
    if (icon != null) {
      ImageView v = new ImageView(a);
      v.setImageDrawable(k.glyph(icon, 21, Ink.WARM));
      k.add(l, v, 24, 24);
      k.gap(l, 13);
    }
    LinearLayout t = k.col();
    k.put(t, k.text(name, 15, Ink.TEXT));
    if (about != null) {
      k.gap(t, 2);
      k.put(t, k.text(about, 12, Ink.MUTED));
    }
    k.add(l, t, 0, -2, 1);
    l.setMinimumHeight(k.dp(46));
    l.setContentDescription(name);
    k.act(l, r);
    k.put(in, l);
    return l;
  }

  public LinearLayout line(String icon, String name, String about, Runnable r) {
    return line(body, icon, name, about, () -> {
      close();
      r.run();
    });
  }

  /** The same, with something at the end of the line. */
  public LinearLayout with(LinearLayout in, String icon, String name, String about, View end) {
    LinearLayout l = line(in, icon, name, about, () -> {});
    l.setClickable(false);
    l.setBackground(null);
    k.gap(l, 10);
    l.addView(end);
    return l;
  }

  /** A slider with its name and its number. */
  public Kit.Slider dial(LinearLayout in, String name, int least, int most, int now, String unit, Kit.Slid slid) {
    LinearLayout r = k.pad(k.row(), 4, 3, 4, 0);
    k.add(r, k.text(name, 13.5f, Ink.TEXT), 0, -2, 1);
    TextView v = k.text(now + unit, 13.5f, Ink.MUTED);
    k.add(r, v, -2, -2);
    k.put(in, r);
    Kit.Slider s =
        k.slider(
            name,
            least,
            most,
            now,
            (n, up) -> {
              v.setText(n + unit);
              slid.to(n, up);
            });
    k.add(in, s, -1, 40);
    return s;
  }

  public void title(LinearLayout in, String s) {
    k.gap(in, 8);
    k.put(in, k.strong(s, 13, Ink.WARM));
    k.gap(in, 6);
  }
}
