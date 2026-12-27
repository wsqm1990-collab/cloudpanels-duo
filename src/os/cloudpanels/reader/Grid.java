package os.cloudpanels.reader;

import android.graphics.*;
import android.graphics.drawable.ColorDrawable;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Folders and covers, by the thousand if need be: only what is on the screen exists. */
final class Grid extends BaseAdapter {
  static final class Folder {
    final String name, path, note;

    Folder(String name, String path, String note) {
      this.name = name;
      this.path = path;
      this.note = note;
    }
  }

  interface Taps {
    void open(Book b);

    void more(Book b);

    void open(Folder f);

    void more(Folder f);

    /** What goes under the name. */
    String note(Book b);
  }

  private static final int GAP = 13;
  private final Home a;
  private final List<Folder> folders;
  private final List<Book> books;
  private final Taps taps;
  private final int columns;

  Grid(Home a, List<Folder> folders, List<Book> books, Taps taps) {
    this.a = a;
    this.folders = folders;
    this.books = books;
    this.taps = taps;
    columns = Home.bound((a.width() - 25) / 165, 2, 6);
  }

  ListView view(View header) {
    ListView list = new ListView(a);
    list.setCacheColorHint(Color.TRANSPARENT);
    list.setSelector(new ColorDrawable(Color.TRANSPARENT));
    list.setDivider(null);
    list.setItemsCanFocus(true);
    list.setVerticalFadingEdgeEnabled(false);
    if (header != null) list.addHeaderView(header, null, false);
    list.setAdapter(this);
    list.setFastScrollEnabled(getCount() > 14);
    return list;
  }

  /** Reading places and downloads, on the covers already there. */
  static void refresh(ListView list) {
    if (list == null || !(list.getAdapter() instanceof HeaderViewListAdapter)) return;
    Grid g = (Grid) ((HeaderViewListAdapter) list.getAdapter()).getWrappedAdapter();
    for (int i = 0; i < list.getChildCount(); i++) {
      if (!(list.getChildAt(i) instanceof LinearLayout)) continue;
      LinearLayout row = (LinearLayout) list.getChildAt(i);
      for (int k = 0; k < row.getChildCount(); k++)
        if (row.getChildAt(k) instanceof Tile && row.getChildAt(k).getVisibility() == View.VISIBLE) {
          Tile t = (Tile) row.getChildAt(k);
          t.show(t.book(), g.taps.note(t.book()));
        }
    }
  }

  public int getCount() {
    return folders.size() + (books.size() + columns - 1) / columns;
  }

  public Object getItem(int n) {
    return n;
  }

  public long getItemId(int n) {
    return n;
  }

  public int getViewTypeCount() {
    return 2;
  }

  public int getItemViewType(int n) {
    return n < folders.size() ? 0 : 1;
  }

  public boolean areAllItemsEnabled() {
    return false;
  }

  public boolean isEnabled(int n) {
    return false; // Each cover answers for itself.
  }

  public View getView(int n, View old, ViewGroup parent) {
    if (n < folders.size()) return folder(folders.get(n), (LinearLayout) old);
    LinearLayout row = (LinearLayout) old;
    if (row == null) {
      row = new LinearLayout(a);
      row.setPadding(0, 0, 0, a.dp(12));
      for (int i = 0; i < columns; i++) {
        Tile t = new Tile(a, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        if (i > 0) lp.leftMargin = a.dp(GAP);
        row.addView(t, lp);
        t.setOnClickListener(v -> taps.open(((Tile) v).book()));
        t.setOnLongClickListener(
            v -> {
              taps.more(((Tile) v).book());
              return true;
            });
      }
    }
    int first = (n - folders.size()) * columns;
    for (int i = 0; i < columns; i++) {
      Tile t = (Tile) row.getChildAt(i);
      if (first + i < books.size()) {
        Book b = books.get(first + i);
        t.setVisibility(View.VISIBLE);
        t.show(b, taps.note(b));
      } else t.setVisibility(View.INVISIBLE);
    }
    return row;
  }

  private View folder(Folder f, LinearLayout line) {
    if (line == null) {
      line = new LinearLayout(a);
      line.setPadding(0, 0, 0, a.dp(8));
      LinearLayout card = a.row();
      a.pad(card, 14, 10);
      card.setMinimumHeight(a.dp(66));
      a.add(card, new Sign(a), 34, 30, 0);
      a.space(card, 14);
      LinearLayout copy = a.stack();
      a.put(copy, a.line("", 17, Home.INK, true));
      a.space(copy, 3);
      a.put(copy, a.line("", 13, Home.SOFT, false));
      a.add(card, copy, 0, -2, 1);
      TextView next = a.tx("›", 24, Home.LIME, true);
      next.setGravity(Gravity.CENTER);
      a.add(card, next, 25, 40, 0);
      line.addView(card, new LinearLayout.LayoutParams(-1, -2));
      line.setTag(new Object[] {card, copy.getChildAt(0), copy.getChildAt(2)});
    }
    Object[] parts = (Object[]) line.getTag();
    View card = (View) parts[0];
    card.setBackground(a.shape(Home.PANEL, 14, Home.LINE));
    ((TextView) parts[1]).setText(f.name);
    ((TextView) parts[2]).setText(f.note);
    card.setContentDescription("Pasta " + f.name + ". " + f.note);
    a.action(card, () -> taps.open(f));
    card.setOnLongClickListener(
        v -> {
          taps.more(f);
          return true;
        });
    return line;
  }

  /** A folder. */
  private static final class Sign extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Sign(Home a) {
      super(a);
    }

    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), k = h / 8;
      p.setColor(0xff9cc64a);
      r.set(0, k * .4f, w * .52f, h * .6f);
      c.drawRoundRect(r, k, k, p);
      p.setColor(Home.LIME);
      r.set(0, k * 2f, w, h);
      c.drawRoundRect(r, k, k, p);
    }
  }
}
