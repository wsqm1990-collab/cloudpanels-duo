package os.cloudpanels.books;

import java.util.*;

/** Makes a piece of a book out of a page of it, as it is written there. */
final class Weaver implements Markup.Ear {
  /** What a page asks of the book that it is in. */
  interface Of {
    /** The rules of the sheets with these names, as the page calls them, and then the ones that the page itself has. */
    Css sheets(List<String> names, String own);

    /** The whole name of something that the page calls by this one. */
    String whole(String name);
  }

  /** How it is written there, for all the ones that are in the same place and are called the same. */
  private static final class Look {
    final Style s;
    final Map<String, Look> inside = new HashMap<>();

    Look(Style s) {
      this.s = s;
    }
  }

  private static final class Level {
    String tag;
    Look look;
    Css.Tag says;
    boolean block;
    float left, right;
    /** Of a list: how many there were, or -1 when they have no number. */
    int number;
    /** The last thing that ended inside of it. */
    Css.Tag last;
    /** What is written here goes along with this link. */
    Part.Link link;
    String kind;
  }

  private static final Set<String> BLOCKS = new HashSet<>(Arrays.asList(("html body p div h1 h2 h3 h4 h5 h6 blockquote ul ol li dl dt dd pre center table tbody thead tfoot tr caption section article aside header footer nav figure "
      + "figcaption address hr form fieldset main hgroup details summary").split(" ")));
  /** What is in these is not for who reads. */
  private static final Set<String> SILENT = new HashSet<>(Arrays.asList("head script style title rt rp audio video template noscript select textarea button annotation".split(" ")));

  private final Of of;
  final Part part = new Part();
  /** What the common words of the book have as their size. */
  private final float base;
  private final List<Level> levels = new ArrayList<>();
  private final List<Css.Tag> path = new ArrayList<>();
  private final List<String> sheets = new ArrayList<>();
  private final StringBuilder own = new StringBuilder();
  private Css css = new Css();
  private boolean dressed, inHead, inStyle;
  /** Inside of how many that say nothing. */
  private int silent, drawing;
  /** The block that is open. Null: none has letters yet. */
  private Part.Block block;
  /** A space is due before the next letter; and where the line begins. */
  private boolean space;
  /** How the word before that space was written. */
  private int spaceHow;
  private float spaceSize;
  private float gap = Float.NaN;
  private boolean page;
  private String mark;
  private final List<String> waiting = new ArrayList<>();
  private Part.Block row;
  /** The line of a table that is open has something already. */
  private boolean begun;
  private final List<Integer> cells = new ArrayList<>();
  private int columns, table = -1;

  Weaver(Of of, float base) {
    this.of = of;
    this.base = base;
    Level l = new Level();
    l.tag = "";
    l.look = new Look(new Style());
    l.block = true;
    l.says = new Css.Tag("", null, null, null);
    levels.add(l);
  }

  static Part weave(char[] s, int n, Of of, float base) {
    Weaver w = new Weaver(of, base);
    Markup.read(s, n, true, w);
    return w.end();
  }

  Part end() {
    close();
    name();
    part.trim();
    return part;
  }

  private Level top() {
    return levels.get(levels.size() - 1);
  }

  // ---- Tags -----------------------------------------------------------------------------------------------------

  public void open(String tag, Markup m, boolean alone) {
    if (tag.equals("head")) inHead = true;
    if (inHead) {
      if (tag.equals("link") && "stylesheet".equalsIgnoreCase(m.get("rel")) && m.get("href") != null) sheets.add(m.get("href"));
      if (tag.equals("style")) inStyle = true;
      if (tag.equals("body")) inHead = false;
      else if (!tag.equals("html")) return;
    }
    if (tag.equals("style")) {
      inStyle = true;
      return;
    }
    if (tag.equals("svg")) drawing++;
    if (drawing > 0 && !tag.equals("image")) {
      if (alone && tag.equals("svg")) drawing--;
      return;
    }
    if (tag.equals("body") || !dressed && !tag.equals("html")) dress();
    if (SILENT.contains(tag)) {
      if (!alone) silent++;
      return;
    }
    if (silent > 0) return;
    switch (tag) {
      case "br":
        turn();
        return;
      case "pagebreak":
        close();
        page = true;
        return;
      case "hr":
        rule(m);
        return;
      case "img":
      case "image":
        picture(m);
        return;
      case "wbr":
        if (block != null) put('\u200b');
        return;
    }
    // Who writes without closing: one of these ends the one before.
    if (tag.equals("li")) until("li", "ul ol");
    else if (tag.equals("p")) until("p", "div td th li blockquote section body table");
    else if (tag.equals("tr")) until("tr", "table");
    else if (tag.equals("td") || tag.equals("th")) until2("tr table");
    else if (tag.equals("dt") || tag.equals("dd")) until(tag.equals("dt") ? "dd" : "dt", "dl");
    Level up = top(), l = new Level();
    l.tag = tag;
    String id = m.get("id"), kind = m.get("class"), mine = m.get("style");
    if (id == null && tag.equals("a")) id = m.get("name");
    l.says = new Css.Tag(tag, id, kind, up.last);
    path.add(l.says);
    boolean plain = mine == null && m.get("align") == null && (m.get("width") == null && m.get("height") == null || tag.equals("table")) && !(tag.equals("font") || tag.equals("td") || tag.equals("ol") || tag.equals("ul"));
    String key = plain ? kind == null && id == null ? tag : tag + "." + kind + "#" + (css.empty() ? "" : id) : null;
    if (key != null && css.beside && up.last != null) key += "+" + up.last.name + Arrays.toString(up.last.kinds) + (up.last.before == null ? "" : up.last.before.name);
    l.look = key == null ? null : up.look.inside.get(key);
    if (l.look == null) {
      Style s = up.look.s.inner();
      common(tag, s, m);
      css.dress(path, mine, s, up.look.s.size);
      String side = m.get("align");
      if (side != null && s.align == up.look.s.align) s.align = side.equalsIgnoreCase("center") ? Style.CENTER : side.equalsIgnoreCase("right") ? Style.RIGHT : side.equalsIgnoreCase("justify") ? Style.EVEN : s.align;
      l.look = new Look(s);
      if (key != null) up.look.inside.put(key, l.look);
    }
    Style s = l.look.s;
    l.block = s.shows == 0 ? BLOCKS.contains(tag) : s.shows == 1 || s.shows == 3;
    // The page of the tablet has margins of its own, that he chooses.
    boolean all = tag.equals("body") || tag.equals("html");
    l.left = all ? 0 : up.left + s.left;
    l.right = all ? 0 : up.right + s.right;
    l.link = up.link;
    l.kind = m.get("type");
    if (id != null && !id.isEmpty()) waiting.add(id);
    String where = !tag.equals("a") ? null : m.get("filepos") != null ? "filepos:" + m.get("filepos") : m.get("href");
    if (where != null && !where.isEmpty()) {
      Part.Link k = new Part.Link();
      k.from = -1;
      k.where = where;
      k.note = "noteref".equals(l.kind) || "doc-noteref".equals(m.get("role"));
      l.link = k;
    }
    levels.add(l);
    if (s.hidden) silent++;
    else if (l.block) begins(tag, s, m);
    else if (tag.equals("td") || tag.equals("th") || s.shows == 4) cell();
    if (alone) close(tag);
  }

  /** What a tag means when no sheet says anything. */
  private void common(String tag, Style s, Markup m) {
    if (tag.equals("p") || tag.equals("div") || tag.equals("blockquote") || tag.length() == 2 && tag.charAt(0) == 'h') {
      // The ones of the Kindle have no sheets: the first line and the room above are said in the tag.
      String in = m.get("width"), up = m.get("height");
      if (in != null && !in.endsWith("%")) s.indent = Math.max(-6, Math.min(8, Css.length(in.matches("-?\\d+") ? in + "px" : in, s.size, s.indent)));
      if (up != null && !up.endsWith("%")) s.top = Math.max(0, Math.min(6, Css.length(up.matches("\\d+") ? up + "px" : up, s.size, s.top)));
    }
    switch (tag) {
      case "b": case "strong": s.bold = true; break;
      case "i": case "em": case "cite": case "dfn": case "var": case "address": s.italic = true; break;
      case "code": case "kbd": case "samp": case "tt": s.mono = true; break;
      case "u": case "ins": s.under = true; break;
      case "s": case "strike": case "del": s.strike = true; break;
      case "sup": s.shift = 1; s.size *= .72f; break;
      case "sub": s.shift = 2; s.size *= .72f; break;
      case "small": s.size *= .84f; break;
      case "big": s.size *= 1.18f; break;
      case "center": s.align = Style.CENTER; break;
      case "h1": title(s, 1.6f, true); break;
      case "h2": title(s, 1.4f, true); break;
      case "h3": title(s, 1.2f, false); break;
      case "h4": title(s, 1.08f, false); break;
      case "h5": case "h6": title(s, 1, false); break;
      case "blockquote": s.left += 1.4f; s.right += 1.4f; s.top = s.bottom = .7f; break;
      case "ul": case "ol": case "menu": s.left += 1.5f; s.top = s.bottom = .4f; s.indent = 0; break;
      case "li": s.top = s.bottom = .16f; s.indent = 0; break;
      case "dd": s.left += 1.4f; s.indent = 0; break;
      case "dt": s.bold = true; s.indent = 0; s.top = .5f; break;
      case "pre": s.pre = s.mono = true; s.size *= .86f; s.top = s.bottom = .6f; s.indent = 0; break;
      case "figure": s.top = s.bottom = .8f; s.indent = 0; break;
      case "figcaption": case "caption": s.size *= .86f; s.align = Style.CENTER; s.indent = 0; break;
      case "th": s.bold = true; break;
      case "font": {
        String z = m.get("size");
        if (z != null)
          try {
            int n = Integer.parseInt(z.trim().replace("+", ""));
            if (z.trim().startsWith("+") || n < 0) n += 3;
            s.size = new float[] {.63f, .75f, .87f, 1, 1.17f, 1.5f, 2, 2.6f}[Math.max(0, Math.min(7, n))];
          } catch (NumberFormatException e) {
            break;
          }
        break;
      }
    }
  }

  private static void title(Style s, float size, boolean middle) {
    s.bold = true;
    s.size *= size;
    s.indent = 0;
    s.top = 1;
    s.bottom = .7f;
    if (middle && s.align == Style.NONE) s.align = Style.CENTER;
  }

  /** The sheets are known now: what is said from here on is dressed with them. */
  private void dress() {
    if (dressed) return;
    dressed = true;
    css = of.sheets(sheets, own.toString());
  }

  public void close(String tag) {
    if (tag.equals("head")) {
      inHead = false;
      return;
    }
    if (tag.equals("style")) {
      inStyle = false;
      return;
    }
    if (inHead) return;
    if (tag.equals("svg")) {
      if (drawing > 0) drawing--;
      return;
    }
    if (drawing > 0) return;
    if (SILENT.contains(tag)) {
      if (silent > 0) silent--;
      return;
    }
    if (silent > 0 && !top().look.s.hidden) return;
    int i = levels.size() - 1;
    while (i > 0 && !levels.get(i).tag.equals(tag)) i--;
    // One that was never opened closes nothing. A block closes what was left open inside of it; a word does not close a block.
    if (i == 0) {
      if (tag.equals("p")) close();
      return;
    }
    if (!levels.get(i).block) for (int k = levels.size() - 1; k > i; k--) if (levels.get(k).block) return;
    while (levels.size() > i) pop();
  }

  private void until(String tag, String wall) {
    for (int i = levels.size() - 1; i > 0; i--) {
      String t = levels.get(i).tag;
      if (t.equals(tag)) {
        while (levels.size() > i) pop();
        return;
      }
      if ((" " + wall + " ").contains(" " + t + " ")) return;
    }
  }

  private void until2(String wall) {
    for (int i = levels.size() - 1; i > 0; i--) {
      String t = levels.get(i).tag;
      if (t.equals("td") || t.equals("th")) {
        while (levels.size() > i) pop();
        return;
      }
      if ((" " + wall + " ").contains(" " + t + " ")) return;
    }
  }

  private void pop() {
    Level l = levels.remove(levels.size() - 1);
    path.remove(path.size() - 1);
    top().last = l.says;
    Style s = l.look.s;
    if (l.link != null && l.link != top().link && l.link.from >= 0) l.link.to = part.length;
    if (s.hidden) {
      silent--;
      return;
    }
    if (l.tag.equals("tr") || s.shows == 3) {
      endRow();
      return;
    }
    if (l.tag.equals("table")) {
      endTable();
      gap = more(gap, .8f);
      return;
    }
    if (!l.block) return;
    close();
    if (s.bottom == s.bottom) gap = more(gap, s.bottom * s.size / base);
    page |= s.after;
  }

  private static float more(float a, float b) {
    return a != a ? b : b != b ? a : Math.max(a, b);
  }

  // ---- Blocks ------------------------------------------------------------------------------------------------------

  private void begins(String tag, Style s, Markup m) {
    if (row != null && (tag.equals("table") || tag.equals("tr"))) endRow(); // One table inside of another: what it has comes after.
    if (tag.equals("tr") || s.shows == 3) {
      close();
      row = new Part.Block();
      begun = false;
      cells.clear();
      return;
    }
    if (row != null && (tag.equals("p") || tag.equals("div") || tag.length() == 2 && tag.charAt(0) == 'h')) {
      if (block != null) turn(); // Another line in the same place.
      return;
    }
    close();
    if (s.top == s.top) gap = more(gap, s.top * s.size / base);
    page |= s.before;
    if (tag.equals("ul") || tag.equals("ol")) {
      top().number = tag.equals("ul") ? -1 : 0;
      try {
        if (m.get("start") != null) top().number = Integer.parseInt(m.get("start").trim()) - 1;
      } catch (NumberFormatException e) {
        top().number = 0;
      }
    }
    if (tag.equals("li")) {
      Level list = null;
      for (int i = levels.size() - 2; i > 0 && list == null; i--) if (levels.get(i).tag.equals("ul") || levels.get(i).tag.equals("ol")) list = levels.get(i);
      mark = null;
      if (list != null && s.marks) mark = list.number < 0 ? "\u2022" : number(++list.number, list.kind) + ".";
      else if (list != null && list.number >= 0) list.number++;
    }
    if (tag.equals("table")) {
      table = part.blocks.size();
      columns = 0;
    }
  }

  static String number(int n, String kind) {
    if ("a".equals(kind) || "A".equals(kind)) {
      String s = "";
      for (int i = n; i > 0; i = (i - 1) / 26) s = (char) ('a' + (i - 1) % 26) + s;
      return "A".equals(kind) ? s.toUpperCase(Locale.US) : s;
    }
    if (("i".equals(kind) || "I".equals(kind)) && n > 0 && n < 4000) {
      int[] v = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
      String[] w = {"m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i"};
      StringBuilder s = new StringBuilder();
      for (int i = 0; i < v.length; i++) while (n >= v[i]) {
        s.append(w[i]);
        n -= v[i];
      }
      return "I".equals(kind) ? s.toString().toUpperCase(Locale.US) : s.toString();
    }
    return "" + n;
  }

  /** The first letter of a new block is coming. */
  private Part.Block fresh() {
    Level l = null;
    for (int i = levels.size() - 1; l == null; i--) if (levels.get(i).block) l = levels.get(i);
    Style s = l.look.s;
    Part.Block b = row != null ? row : new Part.Block();
    b.from = part.length;
    b.align = s.align;
    b.left = Math.min(l.left, 6);
    b.right = Math.min(l.right, 5);
    // Only a paragraph has a way of its own of beginning. The lines of a poem are often each one in a box, and begin where they are.
    b.indent = s.indent == s.indent ? s.indent * s.size / base : l.tag.equals("p") || l.tag.isEmpty() || l.tag.equals("body") ? Float.NaN : 0;
    b.pre = s.pre;
    b.top = gap;
    b.bottom = s.bottom == s.bottom ? s.bottom * s.size / base : Float.NaN;
    b.page = page && !part.blocks.isEmpty();
    b.mark = mark;
    for (int i = levels.size() - 1; i > 0; i--) {
      String t = levels.get(i).tag;
      if (t.length() == 2 && t.charAt(0) == 'h' && t.charAt(1) >= '1' && t.charAt(1) <= '6') b.title = (byte) (t.charAt(1) - '0');
    }
    if (row != null) {
      b.kind = Part.Block.ROW;
      begun = true;
    }
    gap = Float.NaN;
    page = false;
    mark = null;
    space = false;
    part.blocks.add(b);
    return b;
  }

  /** The block that is open ends here. */
  private void close() {
    if (row != null) {
      space = false;
      return;
    }
    if (block == null) return;
    Part.Block b = block;
    block = null;
    space = false;
    while (part.length > b.from && (part.text[part.length - 1] == ' ' || part.text[part.length - 1] == '\n')) part.length--;
    b.to = part.length;
    settle(b);
  }

  private void settle(Part.Block b) {
    boolean words = false;
    int pictures = 0;
    for (int i = b.from; i < b.to && !words; i++) {
      char c = part.text[i];
      if (c == Part.PICTURE) pictures++;
      else if (c > ' ' && c != '\u00a0' && c != '\u200b' && c != '\ufeff' && c != '\u3000') words = true;
    }
    if (!words && pictures == 0) {
      // Only there to leave some room.
      part.blocks.remove(part.blocks.size() - 1);
      part.length = b.from;
      while (part.runs > 0 && part.at[part.runs - 1] > part.length) part.runs--;
      for (Map.Entry<String, Integer> e : part.names.entrySet()) if (e.getValue() > b.from) e.setValue(b.from);
      gap = more(gap, (b.top != b.top ? 0 : b.top) + 1);
      page |= b.page;
      return;
    }
    if (!words && pictures == 1) b.kind = Part.Block.PICTURE;
    part.letter('\n');
  }

  private void cell() {
    if (row == null) return;
    if (!begun) {
      // The first one: from here on it is a block as the others.
      block = fresh();
      return;
    }
    trail();
    cells.add(part.length);
    part.letter('\t');
    space = false;
  }

  private void trail() {
    while (part.length > row.from && (part.text[part.length - 1] == ' ' || part.text[part.length - 1] == '\n')) part.length--;
  }

  private void endRow() {
    Part.Block b = row;
    row = null;
    block = null;
    if (b == null || !begun) return;
    while (part.length > b.from && (part.text[part.length - 1] == ' ' || part.text[part.length - 1] == '\n')) part.length--;
    cells.add(part.length);
    b.to = part.length;
    b.cells = new int[cells.size()];
    for (int i = 0; i < b.cells.length; i++) b.cells[i] = cells.get(i);
    int full = 0;
    for (int i = 0, from = b.from; i < b.cells.length; from = b.cells[i++] + 1) if (b.cells[i] > from) full++;
    columns = Math.max(columns, b.cells.length);
    if (full <= 1) {
      // Only one of its places has something: it is as any other block.
      b.kind = Part.Block.WORDS;
      b.cells = null;
      int from = b.from, to = b.to;
      while (from < to && part.text[from] == '\t') from++;
      while (to > from && part.text[to - 1] == '\t') to--;
      b.from = from;
      b.to = to;
      if (full == 0) {
        part.blocks.remove(part.blocks.size() - 1);
        part.letter('\n');
        return;
      }
    }
    settle(b);
  }

  private void endTable() {
    close();
    for (int i = Math.max(0, table); i < part.blocks.size(); i++) if (part.blocks.get(i).kind == Part.Block.ROW) part.blocks.get(i).columns = columns;
    table = -1;
  }

  private void rule(Markup m) {
    close();
    if (row != null) return;
    block = fresh();
    block.kind = Part.Block.RULE;
    name();
    part.style(0, 1);
    part.letter('\u2014');
    Part.Block b = block;
    block = null;
    b.to = part.length;
    b.align = Style.CENTER;
    b.top = more(b.top, .9f);
    b.bottom = .9f;
    gap = .9f;
    part.letter('\n');
  }

  // ---- Letters ----------------------------------------------------------------------------------------------------------

  private void name() {
    if (waiting.isEmpty()) return;
    for (String s : waiting) if (!part.names.containsKey(s)) part.names.put(s, part.length);
    waiting.clear();
  }

  /** One that is really written: whatever was waiting for it comes first. */
  private void put(char c) {
    if (block == null) block = fresh();
    if (space) {
      space = false;
      if (part.length > block.from && part.text[part.length - 1] != '\n' && part.text[part.length - 1] != '\t') {
        part.style(spaceHow, spaceSize);
        part.letter(' ');
      }
    }
    write(c);
  }

  private void write(char c) {
    Level l = top();
    Style s = l.look.s;
    float size = s.size / base;
    if (s.caps == 1) c = Character.toUpperCase(c);
    else if (s.caps == 2) c = Character.toLowerCase(c);
    else if (s.caps == 3 && (part.length == block.from || part.text[part.length - 1] <= ' ')) c = Character.toUpperCase(c);
    if (s.small && Character.isLowerCase(c)) {
      c = Character.toUpperCase(c);
      size *= .8f;
    }
    byte shift = 0;
    for (int i = levels.size() - 1; i > 0 && !levels.get(i).block && shift == 0; i--) shift = levels.get(i).look.s.shift;
    if (l.link != null && l.link.from < 0) {
      if (c == ' ') l.link = l.link; // It begins with the first word.
      else {
        l.link.from = part.length;
        l.link.to = Integer.MAX_VALUE;
        part.links.add(l.link);
      }
    }
    int how = (s.bold ? Part.BOLD : 0) | (s.italic ? Part.ITALIC : 0) | (s.mono ? Part.MONO : 0) | (shift == 1 ? Part.UP : shift == 2 ? Part.DOWN : 0) | (s.under && l.link == null ? Part.UNDER : 0) | (s.strike ? Part.STRIKE : 0) | (l.link != null && l.link.from >= 0 ? Part.LINK : 0);
    // Some books write the first letter of a chapter very large, and the words go around it.
    if (size > 1.45f && s.floats && part.length - block.from == block.drop && c > ' ' && block.drop < 3 && block.kind == Part.Block.WORDS) block.drop++;
    size = Math.max(.62f, Math.min(2.4f, size));
    // The names are put before the letter, and not before the space that was due.
    if (c != ' ' || waiting.isEmpty()) name();
    part.style(how, Math.round(size * 50) / 50f);
    part.letter(c);
  }

  /** The line ends here, and the block goes on. */
  private void turn() {
    if (block == null) {
      gap = more(gap, 0);
      if (row == null && !part.blocks.isEmpty()) gap = Math.min(2.5f, (gap != gap ? 0 : gap) + .9f);
      return;
    }
    space = false;
    while (part.length > block.from && part.text[part.length - 1] == ' ') part.length--;
    if (part.length == block.from) return;
    int n = part.length, had = 0;
    while (n > block.from && part.text[n - 1] == '\n' && had < 3) {
      n--;
      had++;
    }
    if (had < 2) write('\n');
  }

  public void text(char[] b, int from, int to) {
    if (inStyle) {
      own.append(b, from, to - from);
      return;
    }
    if (silent > 0 || inHead || drawing > 0) return;
    boolean pre = top().look.s.pre;
    for (int i = from; i < to; i++) {
      char c = b[i];
      if (c == '\r' || c == '\u200c' || c == '\ufeff') continue;
      if (pre) {
        if (c == '\n') {
          if (block != null) write('\n');
        } else if (c == '\t') for (int k = 0; k < 4; k++) put('\u00a0');
        else put(c == ' ' ? '\u00a0' : c);
        continue;
      }
      if (c == ' ' || c == '\n' || c == '\t' || c == '\f') {
        if (block != null && !space && part.runs > 0) {
          space = true;
          // A space inside of a link goes along with it; one between two things is of neither.
          Level l = top();
          boolean same = l.link != null && l.link.from >= 0 || l.look.s.under;
          spaceHow = part.how[part.runs - 1] & (same ? ~0 : ~(Part.LINK | Part.UNDER | Part.UP | Part.DOWN | Part.MONO));
          spaceSize = part.size[part.runs - 1];
        }
        continue;
      }
      if (c < ' ') continue;
      put(c);
    }
  }

  // ---- Pictures ---------------------------------------------------------------------------------------------------------------

  private void picture(Markup m) {
    String src = m.get("src");
    if (src == null) src = m.get("href");
    if (src == null && m.get("recindex") != null) src = "recindex:" + m.get("recindex");
    if (src == null || src.isEmpty()) return;
    String id = m.get("id");
    if (id != null) waiting.add(id);
    Part.Picture p = new Part.Picture();
    p.name = of.whole(src);
    p.says = m.get("alt");
    if (drawing == 0) {
      p.wide = side(m.get("width"), m.get("style"), "width");
      p.high = side(m.get("height"), m.get("style"), "height");
    }
    put(Part.PICTURE);
    p.at = part.length - 1;
    part.pictures.add(p);
  }

  private static float side(String said, String style, String what) {
    if (style != null)
      for (String one : style.split(";")) {
        int c = one.indexOf(':');
        if (c > 0 && one.substring(0, c).trim().equalsIgnoreCase(what)) said = one.substring(c + 1).trim().toLowerCase(Locale.US);
      }
    if (said == null || said.isEmpty()) return 0;
    said = said.trim();
    try {
      if (said.endsWith("%")) return -Float.parseFloat(said.substring(0, said.length() - 1).trim()) / 100;
      if (Character.isDigit(said.charAt(said.length() - 1))) return Float.parseFloat(said) / 16;
    } catch (NumberFormatException e) {
      return 0;
    }
    return Math.max(0, Css.length(said, 1, 0));
  }
}
