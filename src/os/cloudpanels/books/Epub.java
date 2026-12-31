package os.cloudpanels.books;

import java.io.IOException;
import java.util.*;
import os.cloudpanels.reader.ArchiveIndex;

/** An EPUB, of the second or of the third version: pages as the ones of the internet, in a .zip, and a list that puts them in order. */
final class Epub extends Volume {
  private static final int PAGE = 12 << 20, PICTURE = 20 << 20;

  private final Bag bag;
  private String home = "";

  private static final class Item {
    String name, kind, says;
  }

  private final Map<String, Item> items = new LinkedHashMap<>();
  private final List<Item> order = new ArrayList<>();
  private final Map<String, Integer> places = new HashMap<>();
  private String cover, contents;
  private final Map<String, Css> sheets = new HashMap<>();

  Epub(ArchiveIndex.Source s) throws Exception {
    this(new Bag(s));
  }

  Epub(Bag bag) throws Exception {
    this.bag = bag;
    String list = null;
    byte[] box = bag.get("META-INF/container.xml", 1 << 20);
    if (box != null) {
      String[] got = {null};
      read(box, new Quiet() {
        public void open(String tag, Markup m, boolean alone) {
          if (tag.equals("rootfile") && got[0] == null) got[0] = m.get("full-path");
        }
      });
      list = got[0];
    }
    // Without the paper that says where it is, it is looked for.
    if (list == null || !bag.has(list)) {
      list = null;
      for (String n : bag.names()) if (list == null && n.toLowerCase(Locale.US).endsWith(".opf")) list = n;
    }
    if (list == null) throw new IOException("format");
    locked();
    home = list;
    index(bag.get(list, 8 << 20));
    if (order.isEmpty()) throw new IOException("format");
  }

  /** The ones that a store closes have their pages scrambled. The letters may be, and that is no matter. */
  private void locked() throws Exception {
    byte[] b = bag.get("META-INF/encryption.xml", 4 << 20);
    if (b == null) return;
    boolean[] shut = {false};
    boolean[] fonts = {false};
    read(b, new Quiet() {
      public void open(String tag, Markup m, boolean alone) {
        if (tag.equals("encrypteddata")) fonts[0] = false;
        if (tag.equals("encryptionmethod")) {
          String how = String.valueOf(m.get("algorithm"));
          fonts[0] |= how.contains("idpf.org/2008/embedding") || how.contains("ns.adobe.com/pdf/enc#RC");
        }
        if (tag.equals("cipherreference") && !fonts[0] && String.valueOf(m.get("uri")).matches("(?i).*\\.(?:x?html?|xml|opf|ncx)")) shut[0] = true;
      }
    });
    if (shut[0]) throw new IOException("locked");
  }

  /** Listens only to what matters. */
  static class Quiet implements Markup.Ear {
    public void open(String tag, Markup m, boolean alone) {}

    public void close(String tag) {}

    public void text(char[] b, int from, int to) {}
  }

  static void read(byte[] b, Markup.Ear ear) {
    char[] s = Markup.letters(b);
    Markup.read(s, s.length, false, ear);
  }

  // ---- The list -----------------------------------------------------------------------------------------------

  private void index(byte[] b) {
    final Map<String, String> metas = new HashMap<>();
    final List<String> spine = new ArrayList<>();
    final String[] at = {null, null, null};
    final List<String> makers = new ArrayList<>();
    read(b, new Markup.Ear() {
      private String now = "", role, asked, group;
      private final StringBuilder said = new StringBuilder();
      private boolean in;

      public void open(String tag, Markup m, boolean alone) {
        if (tag.equals("metadata")) in = true;
        if (tag.equals("item") && m.get("id") != null && m.get("href") != null) {
          Item i = new Item();
          i.name = from(home, m.get("href"));
          i.kind = String.valueOf(m.get("media-type")).toLowerCase(Locale.US);
          i.says = " " + m.get("properties") + " ";
          items.put(m.get("id"), i);
          if (i.says.contains(" cover-image ")) cover = i.name;
          if (i.says.contains(" nav ")) contents = i.name;
        } else if (tag.equals("spine")) at[0] = m.get("toc");
        else if (tag.equals("itemref") && m.get("idref") != null) spine.add(m.get("idref"));
        else if (tag.equals("reference") && String.valueOf(m.get("type")).toLowerCase(Locale.US).contains("cover") && m.get("href") != null) at[1] = from(home, m.get("href"));
        if (!in) return;
        if (tag.equals("meta") && m.get("name") != null && m.get("content") != null) metas.put(m.get("name").toLowerCase(Locale.US), m.get("content"));
        now = tag;
        role = m.get("role");
        asked = m.get("property");
        said.setLength(0);
      }

      public void text(char[] b, int from, int to) {
        if (in) said.append(b, from, to - from);
      }

      public void close(String tag) {
        if (tag.equals("metadata")) in = false;
        if (!in || !tag.equals(now)) return;
        String s = tidy(said.toString());
        now = "";
        if (s.isEmpty()) return;
        switch (tag) {
          case "title": if (title.isEmpty()) title = s; break;
          case "creator": if (role == null || role.equals("aut")) makers.add(person(s)); break;
          case "language": if (language.isEmpty()) language = s.toLowerCase(Locale.US); break;
          case "publisher": if (maker.isEmpty()) maker = s; break;
          case "description": if (about.isEmpty()) about = tidy(s.replace("&lt;", "<").replace("&gt;", ">")); break;
          case "meta":
            if ("belongs-to-collection".equals(asked) && series.isEmpty()) series = s;
            if ("group-position".equals(asked)) group = s;
            if (group != null && !series.isEmpty()) number = value(group);
            break;
        }
      }
    });
    StringBuilder who = new StringBuilder();
    for (int i = 0; i < Math.min(3, makers.size()); i++) who.append(i == 0 ? "" : ", ").append(makers.get(i));
    author = who.toString();
    if (metas.get("calibre:series") != null) {
      series = tidy(metas.get("calibre:series"));
      number = value(metas.get("calibre:series_index"));
    }
    for (String id : spine) {
      Item i = items.get(id);
      if (i == null || !bag.has(i.name) || places.containsKey(i.name)) continue;
      if (!i.kind.contains("html") && !i.kind.contains("xml") && !i.name.toLowerCase(Locale.US).matches(".*\\.x?html?") || i.kind.contains("svg")) {
        if (!i.kind.startsWith("image/")) continue;
      }
      places.put(i.name, order.size());
      order.add(i);
    }
    Item marked = metas.get("cover") == null ? null : items.get(metas.get("cover"));
    if (cover == null && marked != null && marked.kind.startsWith("image/")) cover = marked.name;
    if (cover == null)
      for (Map.Entry<String, Item> e : items.entrySet())
        if (cover == null && e.getValue().kind.startsWith("image/") && (e.getKey() + " " + e.getValue().name).toLowerCase(Locale.US).matches(".*(?:cover|capa|portada|couverture|copertina).*")) cover = e.getValue().name;
    first = at[1];
    Item ncx = at[0] == null ? null : items.get(at[0]);
    if (ncx == null) for (Item i : items.values()) if (ncx == null && i.kind.contains("dtbncx")) ncx = i;
    old = ncx == null ? null : ncx.name;
  }

  private String first, old;

  private static float value(String s) {
    try {
      return s == null ? 0 : Float.parseFloat(s.trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  /** The list of chapters: asked for only by who opens the book, and not by who is after its cover. */
  void list() throws Exception {
    if (!chapters.isEmpty()) return;
    if (contents != null) {
      byte[] b = bag.get(contents, 4 << 20);
      if (b != null) read(b, new Nav(contents));
    }
    if (chapters.isEmpty() && old != null) {
      byte[] b = bag.get(old, 8 << 20);
      if (b != null) read(b, new Ncx(old));
    }
  }

  private void chapter(String name, int deep, String where, String base) {
    name = tidy(name);
    if (where == null || name.isEmpty()) return;
    Spot s = spot(where, base);
    if (s != null) chapters.add(new Chapter(name, Math.max(0, deep), s.part, s.at));
  }

  /** The one of the third version: a page with lists, one inside the other. */
  private final class Nav implements Markup.Ear {
    private final String base;
    private int deep = -1, out;
    private boolean in;
    private String where;
    private final StringBuilder said = new StringBuilder();

    Nav(String base) {
      this.base = base;
    }

    public void open(String tag, Markup m, boolean alone) {
      if (tag.equals("nav")) {
        String kind = " " + m.get("type") + " " + m.get("role") + " ";
        in = kind.contains(" toc ") || kind.contains("doc-toc") || kind.equals(" null null ") && chapters.isEmpty();
      }
      if (!in) return;
      if (tag.equals("ol")) deep++;
      if (tag.equals("a")) {
        where = m.get("href");
        said.setLength(0);
      }
    }

    public void close(String tag) {
      if (!in) return;
      if (tag.equals("nav")) in = false;
      if (tag.equals("ol")) deep--;
      if (tag.equals("a")) {
        chapter(said.toString(), deep, where, base);
        where = null;
      }
    }

    public void text(char[] b, int from, int to) {
      if (where != null) said.append(b, from, to - from);
    }
  }

  /** The one of before. */
  private final class Ncx implements Markup.Ear {
    private final String base;
    private int deep = -1;
    private boolean label, in;
    private String name;
    private final StringBuilder said = new StringBuilder();

    Ncx(String base) {
      this.base = base;
    }

    public void open(String tag, Markup m, boolean alone) {
      if (tag.equals("navmap")) in = true;
      if (!in) return;
      if (tag.equals("navpoint")) {
        deep++;
        name = null;
      }
      if (tag.equals("navlabel")) {
        label = true;
        said.setLength(0);
      }
      if (tag.equals("content") && name != null) {
        chapter(name, deep, m.get("src"), base);
        name = null;
      }
    }

    public void close(String tag) {
      if (tag.equals("navmap")) in = false;
      if (tag.equals("navpoint")) deep--;
      if (tag.equals("navlabel")) {
        label = false;
        name = said.toString();
      }
    }

    public void text(char[] b, int from, int to) {
      if (label) said.append(b, from, to - from);
    }
  }

  // ---- What a book has ---------------------------------------------------------------------------------------------

  int parts() {
    return order.size();
  }

  int weight(int n) {
    Item i = order.get(n);
    return i.kind.startsWith("image/") ? 0 : bag.size(i.name);
  }

  char[] page(int n) throws Exception {
    Item i = order.get(n);
    if (i.kind.startsWith("image/")) return ("<body><img src=\"/" + i.name.replace("&", "&amp;").replace("\"", "&quot;").replace("%", "%25") + "\"/></body>").toCharArray();
    byte[] b = bag.get(i.name, PAGE);
    if (b == null) throw new IOException("format");
    return Markup.letters(b);
  }

  byte[] picture(String name) throws Exception {
    return bag.get(name, PICTURE);
  }

  byte[] cover() throws Exception {
    if (cover != null && bag.has(cover)) return bag.get(cover, PICTURE);
    // The first picture of its first page, when it is only that.
    for (String name : new String[] {first, order.get(0).name}) {
      if (name == null || !bag.has(name) || bag.size(name) > 60000) continue;
      byte[] b = bag.get(name, 60000);
      if (name.toLowerCase(Locale.US).matches(".*\\.(?:jpe?g|png|gif|webp)")) return b;
      String[] got = {null};
      int[] words = {0};
      char[] s = Markup.letters(b);
      Markup.read(s, s.length, true, new Quiet() {
        private boolean head;

        public void open(String tag, Markup m, boolean alone) {
          if (tag.equals("head")) head = true;
          if (got[0] == null && (tag.equals("img") || tag.equals("image"))) got[0] = m.get("src") != null ? m.get("src") : m.get("href");
        }

        public void close(String tag) {
          if (tag.equals("head")) head = false;
        }

        public void text(char[] t, int from, int to) {
          if (!head) for (int i = from; i < to; i++) if (t[i] > ' ') words[0]++;
        }
      });
      if (got[0] != null && words[0] < 200) return bag.get(from(name, got[0]), PICTURE);
    }
    return null;
  }

  Spot find(String where, int part) {
    return spot(where, order.get(part).name);
  }

  private Spot spot(String where, String base) {
    if (where.matches("(?i)[a-z][a-z0-9+.-]*:.*")) return null;
    int cut = where.indexOf('#');
    String name = cut < 0 ? where : where.substring(0, cut), at = cut < 0 ? null : unescape(where.substring(cut + 1));
    String whole = name.isEmpty() ? base : from(base, name);
    Integer n = places.get(whole);
    if (n == null) for (Map.Entry<String, Integer> e : places.entrySet()) if (e.getKey().equalsIgnoreCase(whole)) n = e.getValue();
    return n == null ? null : new Spot(n, at == null || at.isEmpty() ? null : at);
  }

  public String whole(String name) {
    return from(order.get(now).name, name);
  }

  public Css sheets(List<String> names, String own) {
    final String page = order.get(now).name;
    StringBuilder key = new StringBuilder();
    List<String> all = new ArrayList<>();
    for (String n : names) {
      String w = from(page, n);
      all.add(w);
      key.append(w).append('\n');
    }
    key.append(own);
    Css c = sheets.get(key.toString());
    if (c != null) return c;
    c = new Css();
    for (final String w : all) {
      String s = sheet(w);
      if (s != null) c.add(s, n -> sheet(from(w, n)));
    }
    if (!own.isEmpty()) c.add(own, n -> sheet(from(page, n)));
    if (sheets.size() > 40) sheets.clear(); // Some books have rules of their own in each page.
    sheets.put(key.toString(), c);
    return c;
  }

  private String sheet(String name) {
    try {
      byte[] b = bag.get(name, 3 << 20);
      return b == null ? null : new String(Markup.letters(b));
    } catch (Exception damaged) {
      return null;
    }
  }
}
