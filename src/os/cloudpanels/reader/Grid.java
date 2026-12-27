package os.cloudpanels.reader;

import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;

/** Folders and covers, by the thousand if need be: only what is on the screen exists. */
final class Grid extends BaseAdapter {
  interface Taps {
    void open(Book b);

    void more(Book b);

    void open(Stack.Pile p);

    void more(Stack.Pile p);

    /** What goes under the name. */
    String note(Book b);
  }

  private static final int WORDS = 0, PILES = 1, BOOKS = 2, RACK = 3;
  private static final int GAP = 18;

  private static final class Row {
    final int kind;
    String words, count, more;
    List<?> of;
    Runnable go;

    Row(int kind) {
      this.kind = kind;
    }
  }

  private final Home a;
  private final Taps taps;
  private final int columns;
  private final List<Row> rows = new ArrayList<>();
  /** Reading in an order: the number of each comic goes on its cover. */
  boolean numbers;
  Set<String> picked;

  Grid(Home a, int room, Taps taps) {
    this.a = a;
    this.taps = taps;
    columns = Math.max(2, Math.min(7, (room + GAP) / (160 + GAP)));
  }

  Grid words(String s, String count) {
    Row r = new Row(WORDS);
    r.words = s;
    r.count = count;
    rows.add(r);
    return this;
  }

  /** A shelf: some covers, and where the rest of them are. */
  Grid rack(String s, String count, String more, List<Book> books, Runnable go) {
    Row r = new Row(RACK);
    r.words = s;
    r.count = count;
    r.more = more;
    r.of = books;
    r.go = go;
    rows.add(r);
    return this;
  }

  Grid piles(List<Stack.Pile> all) {
    return cut(PILES, all);
  }

  Grid books(List<Book> all) {
    return cut(BOOKS, all);
  }

  private Grid cut(int kind, List<?> all) {
    for (int i = 0; i < all.size(); i += columns) {
      Row r = new Row(kind);
      r.of = all.subList(i, Math.min(all.size(), i + columns));
      rows.add(r);
    }
    return this;
  }

  ListView view(View header) {
    ListView list = new ListView(a);
    list.setCacheColorHint(Color.TRANSPARENT);
    list.setSelector(new ColorDrawable(Color.TRANSPARENT));
    list.setDivider(null);
    list.setItemsCanFocus(true);
    list.setVerticalFadingEdgeEnabled(false);
    list.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
    if (header != null) list.addHeaderView(header, null, false);
    View end = new View(a);
    end.setLayoutParams(new AbsListView.LayoutParams(-1, a.dp(20)));
    list.addFooterView(end, null, false);
    list.setAdapter(this);
    list.setFastScrollEnabled(getCount() > 16);
    return list;
  }

  /** Reading places and downloads, on the covers already there. */
  static void refresh(ListView list) {
    if (list == null || !(list.getAdapter() instanceof HeaderViewListAdapter)) return;
    Grid g = (Grid) ((HeaderViewListAdapter) list.getAdapter()).getWrappedAdapter();
    for (int i = 0; i < list.getChildCount(); i++) {
      if (list.getChildAt(i) instanceof Rack) ((Rack) list.getChildAt(i)).refresh();
      if (!(list.getChildAt(i) instanceof LinearLayout)) continue;
      LinearLayout row = (LinearLayout) list.getChildAt(i);
      for (int k = 0; k < row.getChildCount(); k++)
        if (row.getChildAt(k) instanceof Tile && row.getChildAt(k).getVisibility() == View.VISIBLE) g.fill((Tile) row.getChildAt(k), ((Tile) row.getChildAt(k)).book());
    }
  }

  private void fill(Tile t, Book b) {
    t.number = numbers ? b.place() : 0;
    t.picking = picked != null;
    t.picked = picked != null && picked.contains(b.id);
    t.show(b, taps.note(b));
  }

  public int getCount() {
    return rows.size();
  }

  public Object getItem(int n) {
    return n;
  }

  public long getItemId(int n) {
    return n;
  }

  public int getViewTypeCount() {
    return 4;
  }

  public int getItemViewType(int n) {
    return rows.get(n).kind;
  }

  public boolean areAllItemsEnabled() {
    return false;
  }

  public boolean isEnabled(int n) {
    return false; // Each cover answers for itself.
  }

  public View getView(int n, View old, ViewGroup parent) {
    Row what = rows.get(n);
    if (what.kind == WORDS) return words(what, (LinearLayout) old);
    if (what.kind == RACK) {
      Rack k = old == null ? new Rack(a, taps) : (Rack) old;
      @SuppressWarnings("unchecked")
      List<Book> books = (List<Book>) what.of;
      k.show(what.words, what.count, what.more, books, what.go);
      return k;
    }
    LinearLayout row = (LinearLayout) old;
    if (row == null) {
      row = new LinearLayout(a);
      row.setPadding(0, 0, 0, a.dp(what.kind == PILES ? 15 : 10));
      for (int i = 0; i < columns; i++) {
        View t = what.kind == PILES ? new Stack(a) : new Tile(a, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        if (i > 0) lp.leftMargin = a.dp(what.kind == PILES ? 14 : GAP);
        row.addView(t, lp);
        t.setOnClickListener(
            v -> {
              if (v instanceof Stack) taps.open(((Stack) v).pile());
              else if (((Tile) v).more()) taps.more(((Tile) v).book());
              else taps.open(((Tile) v).book());
            });
        t.setOnLongClickListener(
            v -> {
              if (v instanceof Stack) taps.more(((Stack) v).pile());
              else taps.more(((Tile) v).book());
              return true;
            });
      }
    }
    for (int i = 0; i < columns; i++) {
      View t = row.getChildAt(i);
      boolean there = i < what.of.size();
      t.setVisibility(there ? View.VISIBLE : View.INVISIBLE);
      if (!there) continue;
      if (t instanceof Stack) ((Stack) t).show((Stack.Pile) what.of.get(i));
      else fill((Tile) t, (Book) what.of.get(i));
    }
    return row;
  }

  private View words(Row what, LinearLayout l) {
    if (l == null) {
      l = a.k.pad(a.k.row(), 0, 10, 0, 14);
      a.k.add(l, a.k.one(a.k.title("", 20)), 0, -2, 1);
      a.k.gap(l, 10);
      a.k.add(l, a.k.text("", 12.5f, Ink.DIM), -2, -2);
    }
    ((TextView) l.getChildAt(0)).setText(what.words);
    ((TextView) l.getChildAt(2)).setText(what.count == null ? "" : what.count);
    return l;
  }
}
