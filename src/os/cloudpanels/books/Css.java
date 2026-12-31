package os.cloudpanels.books;

import java.util.*;

/** What the sheets of style of a book ask for, as far as a page of this tablet listens to them. */
final class Css {
  /** Where another sheet, that a sheet asks for, comes from. Null: it is not there. */
  interface More {
    String sheet(String name);
  }

  /** What an element says of itself. */
  static final class Tag {
    final String name, id;
    final String[] kinds;
    /** The one that is just before it, in the same place. Null: it is the first. */
    final Tag before;

    Tag(String name, String id, String kinds, Tag before) {
      this.name = name;
      this.id = id;
      this.before = before;
      this.kinds = kinds == null || kinds.trim().isEmpty() ? NO : kinds.trim().split("\\s+");
    }
  }

  private static final String[] NO = {};

  // ---- The rules ----------------------------------------------------------------------------------------

  private static final class Simple {
    String name, id;
    String[] kinds = NO;
    /** What it needs that is never true here, as :hover. */
    boolean never;
    /** Straight inside of the one that is said before it; or right after that one. */
    boolean child, beside;

    boolean is(Tag t) {
      if (never || name != null && !name.equals(t.name) || id != null && !id.equals(t.id)) return false;
      for (String k : kinds) {
        boolean has = false;
        for (String m : t.kinds) has |= m.equals(k);
        if (!has) return false;
      }
      return true;
    }
  }

  private static final class Rule {
    Simple[] path;
    int weight, order;
    Ask[] asks;
  }

  private final Map<String, List<Rule>> kinds = new HashMap<>(), names = new HashMap<>(), ids = new HashMap<>();
  private final List<Rule> any = new ArrayList<>();
  private int order;
  /** Some rule asks what comes before an element. */
  boolean beside;

  boolean empty() {
    return order == 0;
  }

  /** The rules of a sheet, after the ones that are already here. */
  void add(String s, More more) {
    add(s, more, 0);
  }

  private void add(String s, More more, int deep) {
    s = s.replaceAll("(?s)/\\*.*?\\*/", " ").replace("<!--", " ").replace("-->", " ");
    int i = 0, n = s.length();
    while (i < n) {
      char c = s.charAt(i);
      if (c <= ' ' || c == '}' || c == ';') {
        i++;
        continue;
      }
      if (c == '@') {
        int open = s.indexOf('{', i), end = s.indexOf(';', i);
        String at = s.substring(i, open < 0 ? end < 0 ? n : end : end < 0 ? open : Math.min(open, end)).toLowerCase(Locale.US).trim();
        if (open < 0 || end >= 0 && end < open) {
          if (at.startsWith("@import") && more != null && deep < 4) {
            String name = s.substring(i + 7, end < 0 ? n : end).replaceAll("(?i)url\\(|[\"')]", " ").trim().split("\\s+")[0], in = more.sheet(name);
            if (in != null) add(in, more, deep + 1);
          }
          i = end < 0 ? n : end + 1;
          continue;
        }
        int close = close(s, open);
        if (at.startsWith("@media") && listens(at)) add(s.substring(open + 1, close), more, deep + 1);
        i = close + 1;
        continue;
      }
      int open = s.indexOf('{', i);
      if (open < 0) return;
      int close = s.indexOf('}', open);
      if (close < 0) close = n;
      Ask[] asks = asks(s.substring(open + 1, close));
      if (asks.length > 0) for (String one : s.substring(i, open).split(",")) rule(one.trim(), asks);
      i = close + 1;
    }
  }

  private static int close(String s, int open) {
    int in = 0;
    for (int i = open; i < s.length(); i++) {
      if (s.charAt(i) == '{') in++;
      else if (s.charAt(i) == '}' && --in == 0) return i;
    }
    return s.length();
  }

  private static boolean listens(String media) {
    return !media.contains("print") && !media.contains("amzn-mobi") && !media.contains("not ") && !media.contains("width") && !media.contains("height") && !media.contains("orientation") && !media.contains("dark") && !media.contains("aural") && !media.contains("speech");
  }

  private void rule(String s, Ask[] asks) {
    if (s.isEmpty()) return;
    List<Simple> path = new ArrayList<>();
    int weight = 0;
    boolean child = false, next = false;
    for (String w : s.replace(">", " > ").replace("+", " + ").replace("~", " ~ ").trim().split("\\s+")) {
      if (w.equals(">")) {
        child = true;
        continue;
      }
      if (w.equals("+") || w.equals("~")) {
        next = true;
        continue;
      }
      Simple p = new Simple();
      p.child = child;
      p.beside = next;
      child = next = false;
      int i = 0;
      List<String> kinds = new ArrayList<>();
      while (i < w.length()) {
        char c = w.charAt(i);
        int from = c == '.' || c == '#' || c == ':' || c == '[' || c == '*' ? i + 1 : i, to = from;
        if (c == '[') {
          p.never = true;
          break;
        }
        while (to < w.length() && ".#:[*".indexOf(w.charAt(to)) < 0) to++;
        String part = w.substring(from, to);
        if (c == '.') {
          kinds.add(part);
          weight += 100;
        } else if (c == '#') {
          p.id = part;
          weight += 10000;
        } else if (c == ':') {
          if (!part.equals("root") && !part.isEmpty()) p.never = true;
        } else if (c != '*') {
          int bar = part.lastIndexOf('|');
          p.name = part.substring(bar + 1).toLowerCase(Locale.US);
          weight++;
        }
        i = Math.max(to, i + 1);
      }
      if (p.never) return;
      p.kinds = kinds.toArray(NO);
      path.add(p);
    }
    if (path.isEmpty()) return;
    Rule r = new Rule();
    r.path = path.toArray(new Simple[0]);
    r.weight = weight;
    r.order = order++;
    r.asks = asks;
    for (Simple p : r.path) beside |= p.beside;
    Simple last = r.path[r.path.length - 1];
    if (last.id != null) put(ids, last.id, r);
    else if (last.kinds.length > 0) put(kinds, last.kinds[0], r);
    else if (last.name != null) put(names, last.name, r);
    else any.add(r);
  }

  private static void put(Map<String, List<Rule>> m, String key, Rule r) {
    List<Rule> l = m.get(key);
    if (l == null) m.put(key, l = new ArrayList<>());
    l.add(r);
  }

  private static final Comparator<Rule> LIGHTER = (a, b) -> a.weight != b.weight ? a.weight - b.weight : a.order - b.order;

  /** What is asked of the last one of these, which are one inside the other. own: what it asks of itself. */
  void dress(List<Tag> path, String own, Style s, float around) {
    Tag t = path.get(path.size() - 1);
    List<Rule> all = null;
    if (order > 0) {
      all = take(all, any, path);
      all = take(all, names.get(t.name), path);
      for (String k : t.kinds) all = take(all, kinds.get(k), path);
      if (t.id != null) all = take(all, ids.get(t.id), path);
    }
    if (all != null) {
      if (all.size() > 1) Collections.sort(all, LIGHTER);
      for (Rule r : all) for (Ask a : r.asks) if (!a.strong) a.of(s, around);
    }
    if (own != null && !own.isEmpty()) for (Ask a : asks(own)) a.of(s, around);
    if (all != null) for (Rule r : all) for (Ask a : r.asks) if (a.strong) a.of(s, around);
  }

  private static List<Rule> take(List<Rule> all, List<Rule> from, List<Tag> path) {
    if (from != null)
      for (Rule r : from)
        if (fits(r.path, r.path.length - 1, path, path.size() - 1, path.get(path.size() - 1)) && (all == null || !all.contains(r))) {
          if (all == null) all = new ArrayList<>();
          all.add(r);
        }
    return all;
  }

  /** t: the one that has to be p[i], in the place of path[at]. */
  private static boolean fits(Simple[] p, int i, List<Tag> path, int at, Tag t) {
    if (t == null || !p[i].is(t)) return false;
    if (i == 0) return true;
    if (p[i].beside) return fits(p, i - 1, path, at, t.before);
    if (p[i].child) return at > 0 && fits(p, i - 1, path, at - 1, path.get(at - 1));
    for (int k = at - 1; k >= 0; k--) if (fits(p, i - 1, path, k, path.get(k))) return true;
    return false;
  }

  // ---- What each one asks ---------------------------------------------------------------------------------------

  private static final int WEIGHT = 0, SLANT = 1, FAMILY = 2, LINE = 3, VARIANT = 4, SHOW = 5, WHITE = 6, CAPS = 7, SIZE = 8, ALIGN = 9, INDENT = 10, TOP = 11, BOTTOM = 12, LEFT = 13, RIGHT = 14, RISE = 15, BEFORE = 16, AFTER = 17, FLOAT = 18, MARK = 19, MORE = 20, LESS = 21;

  private static final class Ask {
    final int what;
    final String word;
    boolean strong;

    Ask(int what, String word) {
      this.what = what;
      this.word = word;
    }

    void of(Style s, float around) {
      switch (what) {
        case WEIGHT:
          if (word.startsWith("bold") || word.matches("[6-9]00")) s.bold = true;
          else if (word.equals("normal") || word.equals("lighter") || word.matches("[1-5]00")) s.bold = false;
          break;
        case SLANT:
          if (word.equals("italic") || word.startsWith("oblique")) s.italic = true;
          else if (word.equals("normal")) s.italic = false;
          break;
        case FAMILY:
          if (!word.equals("inherit")) s.mono = word.contains("mono") || word.contains("courier") || word.contains("consol");
          break;
        case LINE:
          if (word.contains("underline")) s.under = true;
          if (word.contains("line-through")) s.strike = true;
          if (word.contains("none")) s.under = s.strike = false;
          break;
        case VARIANT:
          if (word.contains("small-caps")) s.small = true;
          else if (word.equals("normal")) s.small = false;
          break;
        case SHOW:
          if (word.equals("none") || word.equals("hidden")) s.hidden = true;
          else if (word.equals("visible")) s.hidden = false;
          else if (word.equals("table-row")) s.shows = 3;
          else if (word.equals("table-cell")) s.shows = 4;
          else if (word.startsWith("inline")) s.shows = 2;
          else if (word.equals("block") || word.equals("list-item") || word.startsWith("table") || word.equals("flex") || word.equals("grid")) s.shows = 1;
          break;
        case WHITE:
          if (word.startsWith("pre")) s.pre = true;
          else if (word.equals("normal") || word.equals("nowrap")) s.pre = false;
          break;
        case CAPS:
          s.caps = (byte) (word.equals("uppercase") ? 1 : word.equals("lowercase") ? 2 : word.equals("capitalize") ? 3 : 0);
          break;
        case SIZE:
          float z = size(word, around);
          if (z > 0) s.size = z;
          break;
        case ALIGN:
          if (word.equals("center") || word.equals("-webkit-center")) s.align = Style.CENTER;
          else if (word.equals("right") || word.equals("end")) s.align = Style.RIGHT;
          else if (word.equals("left") || word.equals("start")) s.align = Style.LEFT;
          else if (word.equals("justify")) s.align = Style.EVEN;
          break;
        case INDENT:
          s.indent = Math.max(-6, Math.min(8, length(word, s.size, s.indent)));
          break;
        case TOP:
          s.top = Math.max(0, Math.min(12, length(word, s.size, s.top)));
          break;
        case BOTTOM:
          s.bottom = Math.max(0, Math.min(12, length(word, s.size, s.bottom)));
          break;
        case MORE: {
          float v = Math.max(0, Math.min(8, length(word, s.size, 0)));
          if (v > 0) s.top = (s.top == s.top ? s.top : 0) + v;
          break;
        }
        case LESS: {
          float v = Math.max(0, Math.min(8, length(word, s.size, 0)));
          if (v > 0) s.bottom = (s.bottom == s.bottom ? s.bottom : 0) + v;
          break;
        }
        case LEFT:
          s.left += side(word, s.size);
          break;
        case RIGHT:
          s.right += side(word, s.size);
          break;
        case RISE:
          if (word.equals("super") || word.equals("top") || word.equals("text-top")) s.shift = 1;
          else if (word.equals("sub") || word.equals("bottom") || word.equals("text-bottom")) s.shift = 2;
          else if (word.equals("baseline")) s.shift = 0;
          else {
            float up = length(word, s.size, 0);
            if (up > .15f && up < 2) s.shift = 1;
            else if (up < -.1f && up > -2) s.shift = 2;
          }
          break;
        case BEFORE:
          s.before = word.equals("always") || word.equals("page") || word.equals("left") || word.equals("right") || word.equals("recto") || word.equals("verso");
          break;
        case AFTER:
          s.after = word.equals("always") || word.equals("page") || word.equals("left") || word.equals("right");
          break;
        case FLOAT:
          s.floats = word.equals("left");
          break;
        case MARK:
          s.marks = !word.contains("none");
          break;
      }
    }
  }

  /** In letters of the size of the book: the ones of its own size are s of them. */
  private static float side(String word, float s) {
    float v = length(word, s, 0) * s;
    return v < 0 ? 0 : Math.min(v, 6);
  }

  private static Ask[] asks(String s) {
    List<Ask> l = new ArrayList<>();
    for (String one : s.split(";")) {
      int at = one.indexOf(':');
      if (at < 0) continue;
      String name = one.substring(0, at).trim().toLowerCase(Locale.US), v = one.substring(at + 1).trim().toLowerCase(Locale.US);
      boolean strong = v.endsWith("!important");
      if (strong) v = v.substring(0, v.length() - 10).trim();
      if (v.isEmpty()) continue;
      int from = l.size();
      switch (name) {
        case "font-weight": l.add(new Ask(WEIGHT, v)); break;
        case "font-style": l.add(new Ask(SLANT, v)); break;
        case "font-family": l.add(new Ask(FAMILY, v)); break;
        case "text-decoration":
        case "text-decoration-line": l.add(new Ask(LINE, v)); break;
        case "font-variant":
        case "font-variant-caps": l.add(new Ask(VARIANT, v)); break;
        case "display":
        case "visibility": l.add(new Ask(SHOW, v)); break;
        case "white-space": l.add(new Ask(WHITE, v)); break;
        case "text-transform": l.add(new Ask(CAPS, v)); break;
        case "font-size": l.add(new Ask(SIZE, v)); break;
        case "text-align": l.add(new Ask(ALIGN, v)); break;
        case "text-indent": l.add(new Ask(INDENT, v)); break;
        case "vertical-align": l.add(new Ask(RISE, v)); break;
        case "page-break-before":
        case "break-before": l.add(new Ask(BEFORE, v)); break;
        case "page-break-after":
        case "break-after": l.add(new Ask(AFTER, v)); break;
        case "float": l.add(new Ask(FLOAT, v)); break;
        case "list-style":
        case "list-style-type": l.add(new Ask(MARK, v)); break;
        case "margin-top": l.add(new Ask(TOP, v)); break;
        case "margin-bottom": l.add(new Ask(BOTTOM, v)); break;
        case "padding-top": l.add(new Ask(MORE, v)); break;
        case "padding-bottom": l.add(new Ask(LESS, v)); break;
        case "margin-left":
        case "padding-left": l.add(new Ask(LEFT, v)); break;
        case "margin-right":
        case "padding-right": l.add(new Ask(RIGHT, v)); break;
        case "padding":
        case "margin": {
          String[] w = v.split("\\s+");
          l.add(new Ask(name.equals("margin") ? TOP : MORE, w[0]));
          l.add(new Ask(name.equals("margin") ? BOTTOM : LESS, w.length > 2 ? w[2] : w[0]));
          l.add(new Ask(RIGHT, w.length > 1 ? w[1] : w[0]));
          l.add(new Ask(LEFT, w.length > 3 ? w[3] : w.length > 1 ? w[1] : w[0]));
          break;
        }
        case "font":
          if (v.contains("bold")) l.add(new Ask(WEIGHT, "bold"));
          if (v.contains("italic")) l.add(new Ask(SLANT, "italic"));
          if (v.contains("small-caps")) l.add(new Ask(VARIANT, "small-caps"));
          for (String w : v.split("\\s+"))
            if (w.matches("[\\d.]+(?:px|pt|em|rem|%).*")) {
              l.add(new Ask(SIZE, w.replaceFirst("/.*", "")));
              break;
            }
          break;
      }
      if (strong) for (int i = from; i < l.size(); i++) l.get(i).strong = true;
    }
    return l.toArray(new Ask[0]);
  }

  // ---- Measures -------------------------------------------------------------------------------------------------------

  private static float number(String w, String unit) {
    try {
      return Float.parseFloat(w.substring(0, w.length() - unit.length()).trim());
    } catch (NumberFormatException e) {
      return Float.NaN;
    }
  }

  /** In letters of the size s. other: when it says nothing that is understood. */
  static float length(String w, float s, float other) {
    float v;
    if (w.equals("0")) return 0;
    if (w.endsWith("rem")) v = number(w, "rem") / s;
    else if (w.endsWith("em")) v = number(w, "em");
    else if (w.endsWith("ex")) v = number(w, "ex") / 2;
    else if (w.endsWith("px")) v = number(w, "px") / 16 / s;
    else if (w.endsWith("pt")) v = number(w, "pt") / 12 / s;
    else if (w.endsWith("%")) v = number(w, "%") * .22f / s; // Of the page, that has some twenty of them.
    else if (w.endsWith("in")) v = number(w, "in") * 6 / s;
    else if (w.endsWith("cm")) v = number(w, "cm") * 2.36f / s;
    else if (w.endsWith("mm")) v = number(w, "mm") * .236f / s;
    else v = Float.NaN;
    return v != v ? other : v;
  }

  /** How large the letters are, when the ones around them have the size around. 0: it is not understood. */
  static float size(String w, float around) {
    float v;
    switch (w) {
      case "xx-small": return .6f;
      case "x-small": return .75f;
      case "small": return .87f;
      case "medium": return 1;
      case "large": return 1.17f;
      case "x-large": return 1.5f;
      case "xx-large": return 2;
      case "smaller": return around * .83f;
      case "larger": return around * 1.2f;
    }
    if (w.endsWith("rem")) v = number(w, "rem");
    else if (w.endsWith("em")) v = number(w, "em") * around;
    else if (w.endsWith("%")) v = number(w, "%") / 100 * around;
    else if (w.endsWith("px")) v = number(w, "px") / 16;
    else if (w.endsWith("pt")) v = number(w, "pt") / 12;
    else if (w.endsWith("ex")) v = number(w, "ex") / 2 * around;
    else v = 0;
    return v != v || v < 0 ? 0 : v;
  }
}
