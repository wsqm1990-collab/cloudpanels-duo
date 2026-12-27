package os.cloudpanels.reader;

import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/** A shelf as in a comic shop: covers side by side, a little crooked, behind the rail with its name. */
final class Rack extends FrameLayout {
  static final int MOST = 14;
  private static final int COVER = 108, TALL = 128, RAIL = 50;
  private final Home a;
  private final Kit k;
  private final Grid.Taps taps;
  private final LinearLayout row;
  private final HorizontalScrollView along;
  private final TextView name, count, all;

  Rack(Home a, Grid.Taps taps) {
    super(a);
    this.a = a;
    this.taps = taps;
    k = a.k;
    along = new HorizontalScrollView(a);
    along.setHorizontalScrollBarEnabled(false);
    along.setClipToPadding(false);
    along.setPadding(k.dp(16), 0, k.dp(16), 0);
    row = new LinearLayout(a);
    row.setClipChildren(false);
    row.setPadding(0, k.dp(8), 0, 0);
    along.addView(row, new FrameLayout.LayoutParams(-2, -1));
    along.setClipChildren(false);
    addView(along, new LayoutParams(-1, k.dp(TALL + RAIL)));
    LinearLayout rail = k.row();
    android.graphics.drawable.LayerDrawable plank =
        new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {new android.graphics.drawable.ColorDrawable(0xff34465c), new android.graphics.drawable.ColorDrawable(0xff1e2a3a)});
    plank.setLayerInset(1, 0, k.dp(2), 0, 0);
    rail.setBackground(plank);
    k.pad(rail, 16, 2, 10, 0);
    rail.setClickable(true);
    name = k.one(k.strong("", 11, Ink.ONLIME));
    k.pad(name, 9, 6);
    name.setBackground(Ink.box(k.density, Ink.LIME, 5, 0));
    name.setMaxWidth(k.dp(260));
    k.add(rail, name, -2, -2);
    k.gap(rail, 10);
    count = k.one(k.text("", 13, Ink.MUTED));
    k.add(rail, count, 0, -2, 1);
    all = k.strong("", 13.5f, Ink.TEXT);
    all.setGravity(Gravity.CENTER_VERTICAL);
    all.setCompoundDrawables(null, null, k.glyph("next", 16, Ink.TEXT), null);
    all.setCompoundDrawablePadding(k.dp(4));
    k.pad(all, 10, 0);
    k.add(rail, all, -2, RAIL - 2);
    addView(rail, new LayoutParams(-1, k.dp(RAIL), Gravity.BOTTOM));
    setLayoutParams(new AbsListView.LayoutParams(-1, k.dp(TALL + RAIL)));
  }

  void show(String label, String note, String more, List<Book> books, Runnable go) {
    name.setText(label.toUpperCase(new Locale("pt")));
    count.setText(note == null ? "" : note);
    all.setText(more == null ? "" : more);
    all.setVisibility(more == null ? View.GONE : View.VISIBLE);
    if (go != null) {
      k.act(all, go);
      all.setContentDescription(more + ": " + label);
    }
    int n = Math.min(MOST, books.size());
    while (row.getChildCount() < n) {
      int i = row.getChildCount();
      Tile t = new Tile(a, true);
      t.setRotation(i % 2 == 0 ? -1.5f : 1.5f);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.dp(COVER), k.dp(COVER * 3 / 2));
      if (i > 0) lp.leftMargin = -k.dp(20);
      row.addView(t, lp);
      k.act(t, () -> taps.open(t.book()));
      k.hold(t, () -> taps.more(t.book()));
    }
    for (int i = 0; i < row.getChildCount(); i++) {
      Tile t = (Tile) row.getChildAt(i);
      t.setVisibility(i < n ? View.VISIBLE : View.GONE);
      if (i < n) t.show(books.get(i), taps.note(books.get(i)));
    }
    along.scrollTo(0, 0);
  }

  void refresh() {
    for (int i = 0; i < row.getChildCount(); i++) if (row.getChildAt(i).getVisibility() == View.VISIBLE) ((Tile) row.getChildAt(i)).refresh();
  }
}
