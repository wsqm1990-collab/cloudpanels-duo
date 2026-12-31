package os.cloudpanels.books;

import java.util.*;

/**
 * The text of a PDF, where there are no words, nor lines, nor paragraphs: only letters, each one put in a place of a page. From their places
 * the lines are found; from the lines, what is a paragraph, a title, a note, and what is only the header that every page has. What comes out
 * is written as any other book.
 */
final class Lines {
  private static final class Line {
    /** What it says; and the same with the small numbers above the line between two signs of their own. */
    String text, show;
    float left, right, top, bottom, size;
    int page;
    /** The column of the page in which it is, from the left. */
    int column;
  }

  private static final class Page {
    float width, height;
    final List<Line> lines = new ArrayList<>();
    /** It has no letters, or almost none: only its picture says what is in it. */
    boolean picture;
  }

  private final List<Page> pages = new ArrayList<>();

  // ---- The letters of a page ------------------------------------------------------------------------------------------------

  /** n letters, in the order of the file: which one, its box (left, bottom, right, top) and its size. What has no box was put there by who read it. */
  void page(char[] c, float[] box, float[] size, int n, float width, float height) {
    Page p = new Page();
    p.width = width;
    p.height = height;
    StringBuilder s = new StringBuilder();
    Line l = null;
    float last = 0, sizes = 0;
    int many = 0, letters = 0;
    boolean space = false, up = false;
    for (int i = 0; i < n; i++) {
      char x = c[i];
      float a = box[4 * i], b = box[4 * i + 1], d = box[4 * i + 2], t = box[4 * i + 3], z = size[i];
      boolean blank = x <= ' ' && x != 2 || x == '\u00a0' || Character.isWhitespace(x), none = d - a <= 0 && t - b <= 0;
      if (blank || none && x != 2 && x != '\ufffe') {
        space = true;
        continue;
      }
      if (x == 2 || x == '\ufffe' || x == '\u00ad') x = '-';
      if (none) { // The mark of a word that was cut: it goes with the letter before it.
        if (l != null) s.append(x);
        continue;
      }
      if (z <= 0) z = Math.max(1, t - b);
      if (l != null) {
        float over = Math.min(t, l.top) - Math.max(b, l.bottom), high = Math.min(t - b, l.top - l.bottom), gap = a - last;
        boolean same = over > .28f * Math.max(.1f, high) && gap > -1.2f * z && gap < Math.max(3.2f * z, 26);
        // A comma or a dot is so low that it is almost of the next line.
        if (!same && high < .4f * z && gap > -z && gap < 1.6f * z && b < l.top && t > l.bottom - .3f * z) same = true;
        if (!same) {
          if (up) s.append(DOWN);
          up = false;
          close(p, l, s, sizes, many);
          l = null;
        } else if ((space || gap > .24f * z) && s.length() > 0 && gap > .06f * z) s.append(' ');
      }
      if (l == null) {
        l = new Line();
        l.left = a;
        l.right = d;
        l.top = t;
        l.bottom = b;
        l.page = pages.size();
        s.setLength(0);
        sizes = 0;
        many = 0;
      }
      boolean high = many > 0 && Character.isDigit(x) && z < .8f * sizes / many && b > l.bottom + .12f * sizes / many;
      if (high != up) s.append(high ? UP : DOWN);
      up = high;
      s.append(x);
      last = d;
      if (high) z = sizes / many;
      l.left = Math.min(l.left, a);
      l.right = Math.max(l.right, d);
      l.top = Math.max(l.top, t);
      l.bottom = Math.min(l.bottom, b);
      sizes += z;
      many++;
      letters++;
      space = false;
    }
    if (up) s.append(DOWN);
    if (l != null) close(p, l, s, sizes, many);
    p.picture = letters < 12;
    if (p.picture) p.lines.clear();
    columns(p);
    pages.add(p);
  }

  private static final char UP = '\ue001', DOWN = '\ue002';

  private static void close(Page p, Line l, StringBuilder s, float sizes, int many) {
    l.show = s.toString().replaceAll("\\s+", " ").trim();
    l.text = l.show.replace("\ue001", "").replace("\ue002", "");
    l.size = sizes / Math.max(1, many);
    if (l.text.isEmpty()) return;
    // The other half of a line whose words are far from each other.
    if (!p.lines.isEmpty()) {
      Line b = p.lines.get(p.lines.size() - 1);
      float over = Math.min(b.top, l.top) - Math.max(b.bottom, l.bottom), gap = l.left - b.right;
      if (over > .6f * Math.min(b.top - b.bottom, l.top - l.bottom) && gap >= -l.size && gap < 1.5f * l.size) {
        b.text += (gap > .2f * l.size ? " " : "") + l.text;
        b.show += (gap > .2f * l.size ? " " : "") + l.show;
        b.right = Math.max(b.right, l.right);
        b.top = Math.max(b.top, l.top);
        b.bottom = Math.min(b.bottom, l.bottom);
        return;
      }
    }
    p.lines.add(l);
  }

  /** Two columns: the first one is read to the end before the other. */
  private static void columns(Page p) {
    int n = p.lines.size();
    if (n < 16) return;
    float middle = p.width / 2;
    int left = 0, right = 0, across = 0;
    for (Line l : p.lines)
      if (l.right < middle + p.width * .02f) left++;
      else if (l.left > middle - p.width * .02f) right++;
      else across++;
    if (left < n * .3f || right < n * .3f || across > n * .2f) return;
    for (Line l : p.lines) l.column = l.left > middle - p.width * .02f ? 1 : 0;
  }

  int count() {
    return pages.size();
  }

  /** How many of the pages say nothing by themselves. */
  int pictures() {
    int n = 0;
    for (Page p : pages) if (p.picture) n++;
    return n;
  }

  // ---- What every page has ----------------------------------------------------------------------------------------------------

  private static String key(String s) {
    return s.toLowerCase(Locale.US).replaceAll("[0-9ivxlc]+(?![\\p{L}])", "#").replaceAll("[^\\p{L}#]+", "");
  }

  private static boolean number(String s) {
    return s.matches("(?i)[\\s\\-\u2013\u2014|.\\[\\](]*(?:p(?:[a\u00e1]g(?:ina)?|age)?\\.?\\s*)?(?:\\d{1,4}|[ivxlc]{1,7})(?:\\s*(?:/|de|of|von|sur|di)\\s*\\d{1,4})?[\\s\\-\u2013\u2014|.\\[\\])]*");
  }

  /** The headers and the numbers leave: they would be in the middle of the sentences. */
  private void clean() {
    Map<String, Integer> many = new HashMap<>(), same = new HashMap<>();
    for (Page p : pages)
      for (Line l : ends(p)) {
        many.put(key(l.text), 1 + (many.containsKey(key(l.text)) ? many.get(key(l.text)) : 0));
        same.put(l.text, 1 + (same.containsKey(l.text) ? same.get(l.text) : 0));
      }
    for (Page p : pages) {
      List<Line> l = ends(p);
      for (Line x : l) {
        int n = many.get(key(x.text));
        // "Chapter 3" at the top of one page only is the title of the chapter; the same at the top of many is not.
        if (Plain.CHAPTER.matcher(x.text).matches() && !number(x.text)) n = same.get(x.text);
        if (number(x.text) || key(x.text).length() > 0 && x.text.length() < 110 && (n >= 4 || n >= 3 && n > pages.size() / 6)) p.lines.remove(x);
      }
    }
  }

  /** The two first lines of a page, and the two last ones. */
  private static List<Line> ends(Page p) {
    List<Line> l = new ArrayList<>(p.lines);
    Collections.sort(l, (a, b) -> Float.compare(b.top, a.top));
    if (l.size() <= 4) return l;
    List<Line> out = new ArrayList<>(l.subList(0, 2));
    out.addAll(l.subList(l.size() - 2, l.size()));
    return out;
  }

  // ---- What each line is --------------------------------------------------------------------------------------------------------

  static final class Mark {
    final String name;
    final int deep, page;

    /** page: from zero. */
    Mark(String name, int deep, int page) {
      this.name = name;
      this.deep = deep;
      this.page = page;
    }
  }

  /** What comes out: the pieces, written as the pages of any other book, and the chapters. */
  final List<String> pieces = new ArrayList<>();
  final List<Volume.Chapter> chapters = new ArrayList<>();
  /** The first page of each piece. */
  final List<Integer> firsts = new ArrayList<>();

  /** The size that most of the letters have. */
  private float body;

  private void usual() {
    Map<Integer, Integer> all = new HashMap<>();
    int best = 0;
    for (Page p : pages)
      for (Line l : p.lines) {
        int k = Math.round(l.size * 2), n = l.text.length() + (all.containsKey(k) ? all.get(k) : 0);
        all.put(k, n);
        if (n > (all.containsKey(best) ? all.get(best) : 0)) best = k;
      }
    body = Math.max(1, best / 2f);
  }

  /** The edges of the text in one column of a page, and how far a line is from the next one. */
  private static final class Frame {
    float left, right, step;
    boolean even;
  }

  private Frame frame(Page p, int column) {
    Frame f = new Frame();
    List<Float> lefts = new ArrayList<>(), rights = new ArrayList<>(), steps = new ArrayList<>();
    // The lines of the common letters; or all of them, on a page where everything is written in small ones.
    for (int any = 0; any < 2 && lefts.isEmpty(); any++) {
      Line before = null;
      for (Line l : p.lines) {
        if (l.column != column) continue;
        if ((any == 1 || Math.abs(l.size - body) < body * .12f) && l.text.length() > 12) {
          lefts.add(l.left);
          rights.add(l.right);
        }
        if (any == 0 && before != null && before.bottom > l.bottom) steps.add(before.bottom - l.bottom);
        before = l;
      }
    }
    if (lefts.isEmpty()) {
      f.left = p.width * .12f;
      f.right = p.width * .88f;
      f.step = body * 1.3f;
      return f;
    }
    Collections.sort(lefts);
    Collections.sort(rights);
    Collections.sort(steps);
    // The most common of the lefts, or the one that is before it: the others go in.
    f.left = lefts.get(0);
    int best = 0;
    for (float x : lefts) {
      int n = 0;
      for (float y : lefts) if (Math.abs(y - x) < body * .25f) n++;
      if (n > best * 1.15f) {
        best = n;
        f.left = x;
      }
    }
    // Where people talk, most of the lines begin a paragraph: the edge is further to the left, where only a few of them are.
    int begin = 0, there = 0, edge = 0;
    float least = f.left;
    for (Line l : p.lines) {
      if (l.column != column || l.text.length() < 3) continue;
      if (Math.abs(l.left - f.left) < body * .25f) {
        there++;
        if (!Character.isLowerCase(l.text.charAt(0))) begin++;
      } else if (f.left - l.left > body * .7f && f.left - l.left < body * 4 && Character.isLowerCase(l.text.charAt(0))) {
        edge++;
        least = Math.min(least, l.left);
      }
    }
    if (edge > 0 && begin > there * .7f) f.left = least;
    f.right = rights.get((int) (rights.size() * .82f));
    int near = 0;
    for (float r : rights) if (Math.abs(r - f.right) < body * .5f) near++;
    f.even = near > rights.size() * .45f;
    f.step = steps.isEmpty() ? body * 1.3f : steps.get(steps.size() / 2);
    return f;
  }

  /** The dots that go from a name to its page, in a list of chapters. */
  private static final java.util.regex.Pattern DOTS = java.util.regex.Pattern.compile("(?:[.\u2026\u00b7_]\\s?){5,}");

  // ---- The words that were cut at the end of a line ------------------------------------------------------------------------------

  /** The words that this file has inside of its lines: what tells whether a hyphen is of the word, or only of the line. */
  private final Set<String> known = new HashSet<>();
  private String tongue = "";
  private static final java.util.regex.Pattern WORD = java.util.regex.Pattern.compile("\\p{L}+(?:-\\p{L}+)*");

  private void known() {
    StringBuilder some = new StringBuilder();
    boolean cut = false;
    for (Page p : pages)
      for (Line l : p.lines) {
        if (some.length() < 60000) some.append(l.text).append('\n');
        java.util.regex.Matcher m = WORD.matcher(l.text);
        while (m.find()) if (!(cut && m.start() == 0) && !(m.end() == l.text.length() - 1 && l.text.endsWith("-")) && known.size() < 60000) known.add(m.group().toLowerCase(Locale.ROOT));
        cut = l.text.endsWith("-");
      }
    Part p = new Part();
    p.text = some.toString().toCharArray();
    p.length = p.text.length;
    tongue = Volume.tongue(p, "");
  }

  /** Whether the hyphen between these two is of the word itself, as in "disse-me", or only says that the line ended there. */
  boolean kept(String x, String y) {
    x = x.toLowerCase(Locale.ROOT);
    y = y.toLowerCase(Locale.ROOT);
    String last = x.substring(x.lastIndexOf('-') + 1), first = y.indexOf('-') < 0 ? y : y.substring(0, y.indexOf('-'));
    if (known.contains(x + y) || known.contains(last + first)) return false;
    if (known.contains(x + "-" + y) || known.contains(last + "-" + first)) return true;
    if (tongue.equals("fr")) return first.matches("il|ils|elles?|on|je|tu|ce|ci|l\u00e0|m\u00eames?|\u00eatre|y|en|moi|toi|nous|vous|bas|dire") && !last.isEmpty();
    if (!tongue.equals("pt")) return false;
    if (last.matches("rec\u00e9m|al\u00e9m|aqu\u00e9m|vice")) return true;
    switch (first) {
      case "feira":
      case "feiras":
        return last.matches("(?:segunda|ter\u00e7a|quarta|quinta|sexta)s?");
      case "o":
      case "a":
      case "os":
      case "as":
        return true;
      case "ei":
      case "\u00e1":
      case "\u00e1s":
      case "emos":
      case "\u00e3o":
      case "ia":
      case "ias":
      case "iam":
        // "dar-te-ei": only after one of the others.
        return last.matches("[mts]e|lhes?|[nv]os|l?[oa]s?");
      case "lo":
      case "la":
      case "los":
      case "las":
        return last.matches(".*[\u00e1\u00ea\u00f4\u00ed\u00e9]|[nv]o|ei") || last.endsWith("i") && !last.matches("qui|asi|esti|(?:in)?tranqui|vaci|argi|pupi|mochi|vi|fi|si|mi|chinchi");
      case "no":
      case "na":
      case "nas":
        return last.matches(".*(?:am|em|\u00e3o|\u00f5e)");
      case "nos":
        return last.matches(".*(?:am|em|\u00e3o|\u00f5e|ou|eu|iu|sse|ava|[ai]r|ndo|\u00e1|\u00ea)|.{2,}mo");
      case "me":
        return last.matches(".*(?:ou|eu|iu)") || !last.matches(".*(?:u|\u00fa|or|fir|cri|gi)|no|fo|to|co|so|li|ti|qua|in|ane|le");
      case "te":
        return last.matches(".*(?:ou|eu|iu|sse|ava|ia|\u00e1|\u00ea|\u00f4|ste|ndo)");
      case "se":
        return !last.matches(".*[sn]|qua|ba|fra|te|cri|cau|pau|do|ca|fa|va|hip\u00f3te|s\u00ednte|an\u00e1li|par\u00e1fra|pr\u00f3te|parali");
      case "lhe":
      case "lhes":
        return !last.matches("deta|enta|va|fo|mo|esco|aco|reco|enco|traba|espa|embru|embara");
      case "vos":
        return last.matches("digo|dou|dei|darei|direi|rogo|mando|ide|vou|desejo|.+(?:ai|ndo|\u00e7o)");
      default:
        return false;
    }
  }

  private static String escape(String s) {
    return DOTS.matcher(s).replaceAll("\u2026 ").replace("&", "&amp;").replace("<", "&lt;").replace("\ue001", "<sup>").replace("\ue002", "</sup>");
  }

  private StringBuilder out, open;
  /** How the block that is open is written. Null: nothing is open. */
  private String tag;
  private final StringBuilder notes = new StringBuilder();
  private boolean full;

  private void shut() {
    if (tag != null) {
      out.append('<').append(tag).append('>').append(open).append("</").append(tag.split(" ")[0]).append('>');
      tag = null;
    }
    open.setLength(0);
    // A note of the foot of the page waits for the end of the paragraph that it is in the middle of.
    if (notes.length() > 0) {
      out.append(notes);
      notes.setLength(0);
    }
  }

  /** The line goes on with what is open. at: the name of the page that begins with it, or nothing. */
  private void join(String s, String at) {
    int n = open.length();
    if (n > 1 && open.charAt(n - 1) == '-' && Character.isLetter(open.charAt(n - 2)) && Character.isLowerCase(s.charAt(0))) {
      int from = n - 1, to = 0;
      while (from > 0 && (Character.isLetter(open.charAt(from - 1)) || open.charAt(from - 1) == '-')) from--;
      while (to < s.length() && (Character.isLetter(s.charAt(to)) || s.charAt(to) == '-' && to + 1 < s.length() && Character.isLetter(s.charAt(to + 1)))) to++;
      if (!kept(open.substring(from, n - 1), s.substring(0, to))) open.setLength(n - 1);
    } else if (n > 0 && !(open.charAt(n - 1) == '/' || open.charAt(n - 1) == '\u2014' && n > 1 && open.charAt(n - 2) != ' ')) open.append(' ');
    open.append(at).append(escape(s));
  }

  /** marks: the chapters that the file says that it has. Empty: they are looked for. */
  void write(List<Mark> marks) {
    clean();
    usual();
    known();
    boolean said = marks.size() >= 2;
    // Where a piece begins: at the chapters of the first level, or of the second one when they are too few.
    Set<Integer> cuts = new TreeSet<>();
    if (said) {
      int deep = 0;
      for (int d = 0; d < 3; d++) {
        int n = 0;
        for (Mark m : marks) if (m.deep <= d) n++;
        deep = d;
        if (n >= 4 && pages.size() / (float) n <= 40) break;
      }
      for (Mark m : marks) if (m.deep <= deep) cuts.add(m.page);
    }
    out = new StringBuilder();
    open = new StringBuilder();
    tag = null;
    List<Mark> found = new ArrayList<>();
    int begins = 0;
    Line before = null, note = null;
    Frame old = null;
    boolean indents = indents();
    for (int i = 0; i < pages.size(); i++) {
      Page p = pages.get(i);
      Line head = p.lines.isEmpty() ? null : p.lines.get(0);
      boolean chapter = !said && head != null && title(p, 0) && (Plain.CHAPTER.matcher(head.text).matches() || head.size > body * 1.3f && i > 2);
      if (i > begins && (cuts.contains(i) || chapter && i - begins >= 2 || i - begins >= 45 && !(full && head != null && goesOn(p, head, before, old, indents)))) {
        shut();
        piece(begins);
        begins = i;
        before = null;
      }
      String at = "<a id=\"p" + (i + 1) + "\"></a>";
      if (p.picture) {
        shut();
        out.append("<p>").append(at).append("<img src=\"pagina:").append(i).append("\" alt=\"\"/></p>");
        before = null;
        full = false;
        continue;
      }
      Frame[] f = {frame(p, 0), null};
      boolean first = true;
      for (int k = 0; k < p.lines.size(); k++) {
        Line l = p.lines.get(k);
        if (l.column == 1 && f[1] == null) f[1] = frame(p, 1);
        Frame in = f[l.column];
        float indent = l.left - in.left, wide = Math.max(1, in.right - in.left);
        boolean small = l.size < body * .9f && l.bottom < p.height * .45f && (l.text.matches("(?:\\d{1,3}|\\*{1,3}|\u2020|\\[\\d+\\])[\\s.)].*") || note != null && note.page == i && note.bottom - l.top < l.size * 1.3f);
        if (small) {
          note = l;
          if (notes.length() > 0 && !l.text.matches("(?:\\d{1,3}|\\*{1,3}|\u2020|\\[\\d+\\])[\\s.)].*")) {
            int cut = notes.charAt(notes.length() - 5) == '-' && Character.isLowerCase(l.text.charAt(0)) ? 1 : 0;
            notes.delete(notes.length() - 4 - cut, notes.length()).append(cut == 0 ? " " : "").append(escape(l.text)).append("</p>");
          }
          else notes.append("<p style=\"font-size:.82em;text-indent:0;margin:.3em 0 .3em 1em\">").append(escape(l.text)).append("</p>");
          continue; // Who comes next goes on from the line above the notes.
        }
        boolean under = tag != null && tag.startsWith("h2") && before != null && before.page == i && Plain.CHAPTER.matcher(before.text).matches() && l.text.length() < 80 && before.bottom - l.top < l.size * 3
            && (l.text.equals(l.text.toUpperCase(Locale.US)) || Math.abs(indent - (in.right - l.right)) < body * .8f && indent > body * 1.2f) && !l.text.matches(".*[-,;]$");
        if (under || title(p, k)) {
          String level = under ? "h3 style=\"text-align:center\"" : l.size > body * 1.32f || Plain.CHAPTER.matcher(l.text).matches() ? "h2" : "h3";
          boolean more = tag != null && tag.equals(level) && before != null && before.page == i && Math.abs(before.size - l.size) < l.size * .1f && before.bottom - l.top < l.size * 1.2f;
          if (more) {
            open.append("<br/>").append(escape(l.text));
            if (!found.isEmpty()) found.set(found.size() - 1, new Mark(found.get(found.size() - 1).name + " " + l.text, found.get(found.size() - 1).deep, i));
          } else {
            shut();
            tag = level;
            if (first) open.append(at);
            open.append(escape(l.text));
            if (level.equals("h2")) found.add(new Mark(l.text, 0, i));
            else if (before != null && before.page == i && !found.isEmpty() && found.get(found.size() - 1).name.equals(before.text) && before.text.length() < 26) found.set(found.size() - 1, new Mark(before.text + "  \u00b7  " + l.text, 0, i));
          }
          first = false;
          before = l;
          full = false;
          old = in;
          continue;
        }
        boolean centre = indent > body * 1.6f && Math.abs(indent - (in.right - l.right)) < body * 1.3f && l.text.length() < 70, fresh;
        if (tag == null || tag.startsWith("h") || before == null) fresh = true;
        else if (centre != tag.contains("center")) fresh = true;
        else if (centre) fresh = !(before.page == i && before.bottom - l.bottom < in.step * 1.5f);
        else if (before.page != i || before.column != l.column) fresh = !goesOn(p, l, before, old, indents);
        else {
          boolean dots = DOTS.matcher(l.text).find() || DOTS.matcher(before.text).find();
          boolean dash = l.text.startsWith("\u2014") || l.text.startsWith("\u2013 ") || l.text.startsWith("\u2022") || l.text.startsWith("- ");
          float was = before.left - in.left;
          fresh = dots || before.bottom - l.bottom > in.step * 1.5f || Math.abs(before.size - l.size) > l.size * .14f || !full && ends(before.text) || in.right - before.right > wide * .3f
              || indent > body * .7f && Math.abs(indent - was) > body * .5f || indent < -body * 2.5f || dash && ends(before.text) && (indent > -body * .3f)
              // Two paragraphs, one after the other, and the first one is of only one line that goes to the edge.
              || indents && indent > body * .7f && ends(before.text) && !Character.isLowerCase(l.text.charAt(0));
        }
        if (fresh) {
          shut();
          tag = centre ? "p style=\"text-align:center;text-indent:0\"" : indents ? "p" : "p style=\"margin-top:.8em;text-indent:0\"";
          if (first) open.append(at);
          open.append(escape(l.show));
        } else {
          join(l.show, first ? at : "");
        }
        first = false;
        full = in.right - l.right < Math.max(body * 1.7f, in.even ? 0 : wide * .16f);
        before = l;
        old = in;
      }
      if (first) out.append(tag == null ? at : "");
    }
    shut();
    piece(begins);
    chapters(said ? marks : found);
  }

  private static boolean ends(String s) {
    return s.matches("(?s).*[.!?:;\u2026\u201d\"\u00bb)\\]\u2014][\\d*\u00b9\u00b2\u00b3]{0,3}$");
  }

  /** Whether the first line of a page goes on with the paragraph of the page before. */
  private boolean goesOn(Page p, Line l, Line before, Frame old, boolean indents) {
    if (before == null || old == null || Math.abs(before.size - l.size) > l.size * .14f) return false;
    Frame in = frame(p, l.column);
    if (l.left - in.left > body * .7f) return false;
    if (Character.isLowerCase(l.text.charAt(0))) return true;
    if (!full) return !ends(before.text);
    return indents || !ends(before.text);
  }

  /** Whether the paragraphs of this book begin a little to the right. */
  private boolean indents() {
    int in = 0, all = 0;
    for (int i = 0; i < pages.size(); i += Math.max(1, pages.size() / 24)) {
      Page p = pages.get(i);
      if (p.picture) continue;
      Frame f = frame(p, 0);
      for (Line l : p.lines) {
        if (l.column != 0 || Math.abs(l.size - body) > body * .12f) continue;
        all++;
        float x = l.left - f.left;
        if (x > body * .7f && x < body * 5) in++;
      }
    }
    return in > all / 22;
  }

  /** A title: larger than the rest; or a short line alone, in capitals or with the name of a chapter. */
  private boolean title(Page p, int k) {
    Line l = p.lines.get(k);
    int n = l.text.length();
    if (n > 110 || n < 1 || !l.text.matches(".*[\\p{L}\\d].*")) return false;
    if (l.size > body * 1.16f && !(n > 70 && l.text.matches(".*[.,;]$"))) return true;
    if (l.size < body * .92f || n > 70) return false;
    float above = k == 0 ? 99 : p.lines.get(k - 1).bottom - l.top, below = k + 1 >= p.lines.size() ? 99 : l.bottom - p.lines.get(k + 1).top;
    boolean alone = above > l.size * .9f && below > l.size * .55f;
    if (!alone) return false;
    if (Plain.CHAPTER.matcher(l.text).matches() && !l.text.matches(".*[,;]$") && !number(l.text)) return true;
    return n >= 4 && l.text.equals(l.text.toUpperCase(Locale.US)) && l.text.matches(".*\\p{Lu}{3}.*") && !l.text.matches(".*[,;:]$") && above > l.size * 1.4f;
  }

  private void piece(int from) {
    if (out.length() == 0) return;
    pieces.add(out.toString());
    firsts.add(from);
    out.setLength(0);
  }

  private void chapters(List<Mark> l) {
    for (Mark m : l) {
      int k = 0;
      while (k + 1 < firsts.size() && firsts.get(k + 1) <= m.page) k++;
      String name = m.name.replaceAll("\\s+", " ").trim();
      if (!name.isEmpty()) chapters.add(new Volume.Chapter(name.length() > 160 ? name.substring(0, 160) + "\u2026" : name, m.deep, k, "p" + (m.page + 1)));
    }
    if (chapters.size() < 2) chapters.clear();
  }
}
