package os.cloudpanels.reader;

import java.util.*;

/**
 * Readable balloons, reading by panel. A panel whose letters would show too small on this screen is shown whole first, as the artist framed
 * it, and then its balloons come closer, a few at a time and in the order they are read, at a size that reads well. None is skipped: one
 * that breaks out of its panel, or sits between two, goes with the panel it belongs to. It is how CloudPanels does it. Only geometry, in
 * parts of the page: {left, top, right, bottom}.
 */
final class Closer {
  /** A balloon as it was found: all of it, its letters, and how tall they are. */
  static final class Said {
    final double[] at, text;
    final double letter;

    Said(double[] at, double[] text, double letter) {
      this.at = at;
      this.text = valid(text) ? text : at;
      this.letter = letter;
    }
  }

  /** What one looks at, a step after the other. */
  static final class Step {
    /** What fills the screen, and the panel it is of: only that is lit. */
    final double[] view, frame;
    /** Which panel it is; which of its views from near, from 1, or 0 for the panel itself; and how many there are. */
    final int panel, part, parts;

    Step(double[] view, double[] frame, int panel, int part, int parts) {
      this.view = view;
      this.frame = frame;
      this.panel = panel;
      this.part = part;
      this.parts = parts;
    }
  }

  private Closer() {}

  private static double w(double[] r) {
    return r[2] - r[0];
  }

  private static double h(double[] r) {
    return r[3] - r[1];
  }

  private static boolean valid(double[] r) {
    return r != null && w(r) > 0 && h(r) > 0;
  }

  private static double[] union(double[] a, double[] b) {
    return new double[] {Math.min(a[0], b[0]), Math.min(a[1], b[1]), Math.max(a[2], b[2]), Math.max(a[3], b[3])};
  }

  private static double shared(double[] a, double[] b) {
    return Math.max(0, Math.min(a[2], b[2]) - Math.max(a[0], b[0])) * Math.max(0, Math.min(a[3], b[3]) - Math.max(a[1], b[1]));
  }

  private static double[] within(double[] r) {
    return new double[] {Math.max(0, r[0]), Math.max(0, r[1]), Math.min(1, r[2]), Math.min(1, r[3])};
  }

  /** What of a balloon has to be seen: its letters, with about a letter and a half of the balloon around them. */
  static double[] box(Said b, double aspect) {
    double y = b.letter * 1.4, x = y / aspect;
    double[] all = union(b.at, b.text), t = b.text;
    return within(new double[] {Math.max(all[0], t[0] - x), Math.max(all[1], t[1] - y), Math.min(all[2], t[2] + x), Math.min(all[3], t[3] + y)});
  }

  /** Row by row from the top. One that starts level with the upper part of the first of a row is in that row. */
  static List<Said> order(List<Said> all, boolean rtl) {
    List<Said> down = new ArrayList<>(all);
    Collections.sort(down, (a, b) -> Double.compare(a.text[1], b.text[1]));
    List<List<Said>> rows = new ArrayList<>();
    for (Said s : down) {
      List<Said> row = rows.isEmpty() ? null : rows.get(rows.size() - 1);
      if (row == null || s.text[1] >= row.get(0).text[1] + h(row.get(0).text) * .6) rows.add(row = new ArrayList<>());
      row.add(s);
    }
    List<Said> out = new ArrayList<>();
    for (List<Said> row : rows) {
      Collections.sort(row, (a, b) -> rtl ? Double.compare(b.text[2], a.text[2]) : Double.compare(a.text[0], b.text[0]));
      out.addAll(row);
    }
    return out;
  }

  /** The panel it belongs to: the smallest that holds its letters, the one that has the most of them, or the nearest. */
  static int owner(List<double[]> panels, Said s) {
    double x = (s.text[0] + s.text[2]) / 2, y = (s.text[1] + s.text[3]) / 2, least = Double.MAX_VALUE, most = 0;
    int best = -1;
    for (int i = 0; i < panels.size(); i++) {
      double[] p = panels.get(i);
      if (x < p[0] || x > p[2] || y < p[1] || y > p[3] || w(p) * h(p) >= least) continue;
      least = w(p) * h(p);
      best = i;
    }
    if (best >= 0) return best;
    for (int i = 0; i < panels.size(); i++) {
      double n = shared(panels.get(i), s.text);
      if (n > most) {
        most = n;
        best = i;
      }
    }
    if (best >= 0) return best;
    least = Double.MAX_VALUE;
    for (int i = 0; i < panels.size(); i++) {
      double[] p = panels.get(i);
      double gap = Math.hypot(Math.max(Math.max(p[0] - x, 0), x - p[2]), Math.max(Math.max(p[1] - y, 0), y - p[3]));
      if (gap < least) {
        least = gap;
        best = i;
      }
    }
    return best;
  }

  /** Where a view of this size begins: around the middle of what is read, and inside the panel for as long as it fits there. */
  private static double begin(double middle, double size, double low, double high) {
    if (size >= 1) return 0;
    double at = middle - size / 2;
    at = size >= high - low ? Math.min(Math.max(at, high - size), low) : Math.min(Math.max(at, low), high - size);
    return Math.min(Math.max(at, 0), 1 - size);
  }

  private static final class Group {
    double[] box, view;
    double wide;
    final List<Said> all = new ArrayList<>();
  }

  /** The screen, the page and what is wanted of them, for all the views of one page. */
  private static final class Lens {
    double aspect, w, h, wanted;
    double[] frame;

    /** How wide the page is on the screen when this fills it. */
    double wide(double[] r) {
      return Math.min(w / Closer.w(r), h * aspect / Closer.h(r));
    }

    /** One balloon larger than the screen at that size is shown whole, a little smaller. */
    void look(Group g, double[] box) {
      double wide = Math.min(wanted, wide(box) * .97), x = w / wide, y = h * aspect / wide;
      double[] b = union(frame, box);
      double left = begin(box[0] + Closer.w(box) / 2, x, b[0], b[2]), top = begin(box[1] + Closer.h(box) / 2, y, b[1], b[3]);
      g.box = box;
      g.view = new double[] {left, top, left + Math.min(1, x), top + Math.min(1, y)};
      g.wide = wide;
    }
  }

  private static boolean seen(double[] view, double[] r) {
    return r[0] >= view[0] - 1e-9 && r[1] >= view[1] - 1e-9 && r[2] <= view[2] + 1e-9 && r[3] <= view[3] + 1e-9;
  }

  /**
   * panels: in the order they are read. w, h: the page. sw, sh: the screen. target: how tall a capital letter should be there; most: the
   * widest the page may be shown, so that the drawing does not blur. lead: false leaves out the panels themselves, and only what is seen
   * from near stays: for a page without panels, that was just shown whole.
   */
  static List<Step> steps(List<double[]> panels, List<Said> said, double w, double h, double sw, double sh, double target, double most, boolean rtl, boolean lead) {
    List<Step> out = new ArrayList<>();
    double aspect = w / h;
    List<List<Said>> owned = new ArrayList<>();
    for (int i = 0; i < panels.size(); i++) owned.add(new ArrayList<Said>());
    if (target > 0 && w > 0 && h > 0 && sw > 0 && sh > 0)
      for (Said s : said) {
        int i = valid(s.at) && s.letter > 0 ? owner(panels, s) : -1;
        if (i >= 0) owned.get(i).add(s);
      }
    for (int i = 0; i < panels.size(); i++) {
      double[] panel = panels.get(i), frame = panel;
      List<Said> mine = owned.get(i);
      // What reaches out of the panel is taken in, so that none is cut.
      for (Said s : mine) {
        double[] b = box(s, aspect);
        if (shared(frame, b) / (w(b) * h(b)) < .97) frame = union(frame, b);
      }
      if (frame != panel) frame = within(frame);
      List<Group> near = mine.isEmpty() || !valid(frame) ? new ArrayList<Group>() : near(frame, mine, aspect, sw, sh, target, most, rtl);
      if (lead) out.add(new Step(frame, frame, i, 0, near.size()));
      for (int n = 0; n < near.size(); n++) out.add(new Step(near.get(n).view, frame, i, n + 1, near.size()));
    }
    return out;
  }

  private static List<Group> near(double[] frame, List<Said> mine, double aspect, double sw, double sh, double target, double most, boolean rtl) {
    double[] letters = new double[mine.size()];
    for (int i = 0; i < letters.length; i++) letters[i] = mine.get(i).letter;
    Arrays.sort(letters);
    double letter = letters[letters.length >> 1];
    Lens l = new Lens();
    l.aspect = aspect;
    l.w = sw;
    l.h = sh;
    l.frame = frame;
    l.wanted = Math.min(most, target * aspect / letter);
    List<Group> groups = new ArrayList<>();
    double whole = l.wide(frame);
    // They read well already, or coming closer would hardly help.
    if (letter * whole / aspect >= target * .92 || l.wanted < whole * 1.18) return groups;
    double wide = sw / l.wanted, high = sh * aspect / l.wanted;
    for (Said s : order(mine, rtl)) {
      double[] b = box(s, aspect);
      Group last = groups.isEmpty() ? null : groups.get(groups.size() - 1);
      if (last != null) {
        // The next one joins the view when it is seen whole there, or when the view can move to take both in.
        double[] both = union(last.box, b);
        if (last.wide >= l.wanted * .999 && seen(last.view, b) || w(both) <= wide * .94 && h(both) <= high * .94) {
          Group g = new Group();
          l.look(g, both);
          boolean all = seen(g.view, b);
          for (Said o : last.all) all &= seen(g.view, box(o, aspect));
          if (all) {
            last.box = g.box;
            last.view = g.view;
            last.wide = g.wide;
            last.all.add(s);
            continue;
          }
        }
      }
      Group g = new Group();
      l.look(g, b);
      g.all.add(s);
      groups.add(g);
    }
    // One hardly closer than the panel itself would only be one more touch.
    for (Iterator<Group> i = groups.iterator(); i.hasNext(); ) if (i.next().wide < whole * 1.18) i.remove();
    return groups;
  }
}
