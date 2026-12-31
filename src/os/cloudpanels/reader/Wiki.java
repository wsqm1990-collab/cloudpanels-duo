package os.cloudpanels.reader;

import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;

/**
 * Wikipedia, for who asks who somebody is: free, without a key, and open to any program. The article is read here, and only what matters
 * for the comic being read goes to the assistant: facts to write from, for a small part of the price and of the wait of a search. Only the
 * name of the article, or the words looked for, leaves the tablet: nothing about him.
 */
final class Wiki {
  /** Who goes and gets it. */
  interface Post {
    JSONObject get(String address) throws Exception;
  }

  static final class Article {
    final String title, section, text, url;

    Article(String title, String section, String text, String url) {
      this.title = title;
      this.section = section;
      this.text = text;
      this.url = url;
    }
  }

  /** What there is for one name. */
  static final class About {
    /** Its article, and where it is. Empty: it has none. */
    String title = "", url = "";
    /** How its story begins; what leads to the comic being read; and all of it, to check facts against. */
    String start = "", past = "", known = "";
    /** What the articles of who is on the page with it say of it: whose, and what. */
    final List<String[]> people = new ArrayList<>();
  }

  /** Somebody to be looked for: as he is known, and his article when it is known. */
  static final class Name {
    final String who, wiki;

    Name(String who, String wiki) {
      this.who = who;
      this.wiki = wiki;
    }
  }

  private static final String HOME = "https://en.wikipedia.org/";
  private final Post post;
  /** The articles of this session. One that is not there is kept too, as nothing. */
  private final Map<String, Object> kept = Collections.synchronizedMap(new LinkedHashMap<String, Object>());

  Wiki(Post post) {
    this.post = post;
  }

  /** Letters and digits only, small and without accents: to compare names. */
  static String fold(String s) {
    if (s == null) return "";
    return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("[\\u0300-\\u036f]", "").toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
  }

  // ---- Asking -------------------------------------------------------------------------------------------

  private JSONObject ask(String... pairs) throws Exception {
    StringBuilder s = new StringBuilder(HOME).append("w/api.php?action=query&format=json&formatversion=2");
    for (int i = 0; i < pairs.length; i += 2) s.append('&').append(pairs[i]).append('=').append(URLEncoder.encode(pairs[i + 1], "UTF-8"));
    JSONObject q = post.get(s.toString()).optJSONObject("query");
    return q == null ? new JSONObject() : q;
  }

  /** An article by its title, or the section that a shortcut leads to. Null: there is none. */
  Article read(String title) throws Exception {
    String t = title.replaceAll("[\\x00-\\x1f#<>\\[\\]|{}]", " ").replaceAll("\\s+", " ").trim();
    if (t.length() > 200) t = t.substring(0, 200);
    if (t.isEmpty()) return null;
    JSONObject q = ask("redirects", "1", "prop", "extracts|pageprops", "ppprop", "disambiguation", "explaintext", "1", "exsectionformat", "wiki", "titles", t);
    JSONArray pages = q.optJSONArray("pages"), way = q.optJSONArray("redirects");
    JSONObject p = pages == null ? null : pages.optJSONObject(0);
    if (p == null || p.optBoolean("missing")) return null;
    String text = p.optString("extract").trim();
    JSONObject props = p.optJSONObject("pageprops");
    if (text.isEmpty() || props != null && props.has("disambiguation")) return null;
    String section = "";
    for (int i = 0; way != null && i < way.length(); i++) {
      String to = way.optJSONObject(i) == null ? "" : way.optJSONObject(i).optString("tofragment");
      if (!to.isEmpty()) section = to;
    }
    String name = p.optString("title");
    return new Article(name, section.replace('_', ' '), text, HOME + "wiki/" + URLEncoder.encode(name.replace(' ', '_'), "UTF-8"));
  }

  /** "Professor X (Charles Xavier)": both names. */
  static List<String> names(String s) {
    List<String> out = new ArrayList<>();
    for (String x : String.valueOf(s).split("[()/,]| (?i:aka) ")) {
      String f = fold(x);
      if (f.length() > 2) out.add(f);
    }
    return out;
  }

  private static final Pattern LIST = Pattern.compile("^(?:list of|lista d|liste d)", Pattern.CASE_INSENSITIVE),
      CAST = Pattern.compile("character|personage|personnage|figur", Pattern.CASE_INSENSITIVE),
      OTHER = Pattern.compile("\\((?:[^)]*\\b)?(?:film|tv series|television|video game|soundtrack|album|song|episode|season \\d+)\\b[^)]*\\)$", Pattern.CASE_INSENSITIVE);

  private static boolean list(String title) {
    return LIST.matcher(title).find();
  }

  private static String plain(String title) {
    return fold(title.replaceAll("\\s*\\([^)]*\\)\\s*$", ""));
  }

  private static boolean words(String part, String whole) {
    return Arrays.asList(whole.split(" ")).containsAll(Arrays.asList(part.split(" ")));
  }

  private static boolean says(String folded, List<String> names) {
    for (String n : names) if ((" " + folded + " ").contains(" " + n + " ")) return true;
    return false;
  }

  /** The article about this name, when its title is not known. */
  Article find(String name, String hint) throws Exception {
    List<String> names = names(name);
    if (names.isEmpty()) return null;
    String look = (name.replaceAll("[()\"]", " ") + " " + hint + " comics").replaceAll("\\s+", " ").trim();
    JSONArray hits = ask("list", "search", "srlimit", "6", "srnamespace", "0", "srprop", "", "srsearch", look.length() > 280 ? look.substring(0, 280) : look).optJSONArray("search");
    // Not the films, the series and the games with the same name.
    List<String> same = new ArrayList<>(), first = new ArrayList<>(), close = new ArrayList<>(), lists = new ArrayList<>();
    for (int i = 0; hits != null && i < hits.length(); i++) {
      String t = hits.optJSONObject(i) == null ? "" : hits.optJSONObject(i).optString("title");
      if (t.isEmpty() || OTHER.matcher(t).find()) continue;
      String p = plain(t);
      if (names.contains(p)) same.add(t);
      else {
        boolean near = false, begins = false;
        for (String n : names) {
          near |= words(p, n) || words(n, p);
          begins |= n.split(" ")[0].equals(p.split(" ")[0]);
        }
        if (near && !t.contains(":")) (begins ? first : close).add(t);
      }
      if (list(t) && CAST.matcher(t).find() && lists.isEmpty()) lists.add(t);
    }
    // Its own article or, without one, a list of characters where it may be. Never just anything that came.
    same.addAll(first);
    same.addAll(close);
    List<String> own = new ArrayList<>(same.subList(0, Math.min(2, same.size())));
    for (String t : own) {
      Article a = read(t);
      if (a != null) return a;
    }
    for (String t : lists) {
      Article a = own.contains(t) ? null : read(t);
      if (a != null && says(fold(a.text), names)) return a;
    }
    return null;
  }

  private Article fetched(Name n, boolean search, String series) {
    String key = fold(n.wiki.isEmpty() ? n.who : n.wiki);
    if (key.isEmpty()) return null;
    Object had = kept.get(key);
    if (had != null) return had instanceof Article ? (Article) had : null;
    try {
      Article a = n.wiki.isEmpty() ? null : read(n.wiki);
      if (a == null && search) a = find(n.who, series);
      kept.put(key, a == null ? "" : a);
      synchronized (kept) {
        while (kept.size() > 30) kept.remove(kept.keySet().iterator().next());
      }
      return a;
    } catch (Exception e) {
      return null; // Another time: the card is written without it.
    }
  }

  /**
   * What it has for the card of a name, cut for the comic being read. people: who speaks to it, or of it. about: what is at hand, the ones
   * on the page and the saga. Null: nothing, or it did not come in time.
   */
  About about(Name name, List<Name> people, List<String> about, String series, int year, long ms) {
    ExecutorService hands = Executors.newFixedThreadPool(3);
    try {
      long until = System.nanoTime() + ms * 1000000;
      Future<Article> own = hands.submit(() -> fetched(name, true, series));
      List<Future<Article>> others = new ArrayList<>();
      for (Name p : people.subList(0, Math.min(2, people.size()))) others.add(hands.submit(() -> fetched(p, false, series)));
      Article a = wait(own, until);
      About out = new About();
      if (a != null) {
        out.title = a.title;
        out.url = a.url;
        out.known = a.text;
        out.start = stretches(a, true, about, name.who, series, year, 5000);
        out.past = stretches(a, false, about, name.who, series, year, 9000);
      }
      for (int i = 0; i < others.size(); i++) {
        Article b = wait(others.get(i), until);
        if (b == null || a != null && b.title.equals(a.title)) continue;
        String said = mentions(b, a != null ? name.who + "/" + plain(a.title) : name.who, series, year, 4000);
        if (!said.isEmpty()) out.people.add(new String[] {people.get(i).who, said});
      }
      return out.start.isEmpty() && out.people.isEmpty() ? null : out;
    } finally {
      hands.shutdownNow();
    }
  }

  private static Article wait(Future<Article> f, long until) {
    try {
      return f.get(Math.max(1, (until - System.nanoTime()) / 1000000), TimeUnit.MILLISECONDS);
    } catch (Exception late) {
      return null;
    }
  }

  // ---- What of it matters -----------------------------------------------------------------------------------

  private static final Pattern MARK = Pattern.compile("^(={2,6})\\s*(.*?)\\s*\\1$"),
      SKIPPED = Pattern.compile("^(?:references?|external links?|further reading|see also|(?:foot)?notes?|citations?|bibliography|collected editions?|(?:in )?other media|adaptations?|television|films?|video games?|merchandise|.*reception|awards?.*|accolades|cultural (?:impact|influence)|legacy|sources|novels|toys)$"),
      LIFE = Pattern.compile("biograph|histor|origin|background|backstory|synopsis|plot|overview"), MAKING = Pattern.compile("publication|production|creation|development"),
      SKILL = Pattern.compile("powers|abilities|skills"), ELSE = Pattern.compile("other versions?|alternate|alternative"),
      DECADE = Pattern.compile("\\b((?:19|20)\\d0)s\\b"), YEAR = Pattern.compile("\\b((?:19|20)\\d\\d)\\b");

  private static final class Line {
    int at, order, level;
    String heading = "", text = "", folded;
    List<String> path = Collections.emptyList();
    boolean life, out;
    int near, hits;
  }

  /** Each paragraph under its heading, without the parts that are not about the story. */
  private static List<Line> paragraphs(String text) {
    List<Line> out = new ArrayList<>();
    String heading = "";
    List<Integer> levels = new ArrayList<>();
    List<String> path = new ArrayList<>();
    int skipping = 0;
    for (String raw : text.split("\n+")) {
      String line = raw.trim();
      if (line.isEmpty()) continue;
      Matcher m = MARK.matcher(line);
      if (m.find()) {
        int level = m.group(1).length();
        heading = m.group(2);
        for (int i = levels.size() - 1; i >= 0; i--)
          if (levels.get(i) >= level) {
            levels.remove(i);
            path.remove(i);
          }
        levels.add(level);
        path.add(fold(heading));
        if (skipping > 0 && level <= skipping) skipping = 0;
        if (skipping == 0 && SKIPPED.matcher(fold(heading)).find()) skipping = level;
        continue;
      }
      if (skipping > 0) continue;
      Line l = new Line();
      l.at = out.size();
      l.heading = heading;
      l.path = new ArrayList<>(path);
      l.text = line;
      l.folded = fold(line);
      out.add(l);
    }
    return out;
  }

  private static boolean any(Pattern p, List<String> path) {
    for (String s : path) if (p.matcher(s).find()) return true;
    return false;
  }

  private static boolean life(List<String> path) {
    for (String s : path) if (LIFE.matcher(s).find() && !MAKING.matcher(s).find()) return true;
    return false;
  }

  /** Each paragraph with what it is good for, for this comic. */
  private static List<Line> sort(Article a, List<String> about, String name, String series, int year) {
    List<Line> list = paragraphs(a.text);
    if (list.isEmpty()) return list;
    Set<String> own = new HashSet<>(names(name));
    String section = fold(a.section);
    if (!section.isEmpty()) own.add(section);
    // One section of a list ("List of One Piece characters", "Shanks").
    List<Line> sections = new ArrayList<>();
    for (Line l : list) for (String h : l.path) if (own.contains(h)) {
      sections.add(l);
      break;
    }
    if (!sections.isEmpty() && (!a.section.isEmpty() || !own.contains(plain(a.title)))) list = sections;
    else if (a.section.isEmpty() && !name.isEmpty()) {
      // An article about something else: only what speaks of the name. In a list of characters, only what is about it.
      List<String> names = names(name);
      List<Line> only = new ArrayList<>();
      if (list(a.title)) {
        for (Line l : list) for (String n : names) if ((l.folded + " ").startsWith(n + " ")) {
          only.add(l);
          break;
        }
        list = only;
      } else {
        boolean its = false;
        String title = plain(a.title);
        for (String n : names) its |= words(title, n) || words(n, title);
        if (!its) {
          for (int i = 0; i < list.size(); i++) if (says(list.get(i).folded, names) || i > 0 && says(list.get(i - 1).folded, names)) only.add(list.get(i));
          if (!only.isEmpty()) list = only;
        }
      }
    }
    Set<String> words = new LinkedHashSet<>();
    for (String s : about) words.addAll(names(s));
    words.addAll(names(series));
    words.removeAll(own);
    String theirs = fold(series);
    for (int i = 0; i < list.size(); i++) {
      Line l = list.get(i);
      l.order = i;
      l.life = life(l.path);
      List<Integer> years = new ArrayList<>();
      if (year > 0) {
        for (String h : l.path) for (Matcher m = DECADE.matcher(h); m.find(); ) years.add(Integer.parseInt(m.group(1)));
        for (Matcher m = YEAR.matcher(l.text); m.find(); ) years.add(Integer.parseInt(m.group(1)));
      }
      boolean later = !years.isEmpty();
      l.near = l.hits = 0;
      for (int y : years) {
        later &= y > year + 1;
        if (y <= year && y >= year - 5) l.near = Math.min(3, l.near + 1);
      }
      boolean elsewhere = false;
      if (any(ELSE, l.path)) {
        StringBuilder p = new StringBuilder();
        for (String h : l.path) p.append(h).append(' ');
        elsewhere = theirs.isEmpty() || !(p + " " + l.folded + " ").contains(theirs);
      }
      l.out = elsewhere || later;
      for (String s : words) if ((" " + l.folded + " ").contains(" " + s + " ")) l.hits++;
    }
    return list;
  }

  private static final class Taken {
    final Set<Line> all = new HashSet<>();
    final int limit;
    int used;

    Taken(int limit) {
      this.limit = limit;
    }

    void take(Line l) {
      if (l == null || all.contains(l) || used + l.text.length() > limit) return;
      all.add(l);
      used += l.text.length() + 1;
    }
  }

  private static double score(Line l) {
    return l.hits * 2 + l.near + (l.life ? 1.5 : 0);
  }

  /**
   * What to read of an article for one comic. start: the opening, how the story of its life begins, and what it can do. Otherwise, what
   * speaks of what is at hand, and of the years just before the comic. Never what is only about later years, nor its other versions.
   */
  static String stretches(Article a, boolean start, List<String> about, String name, String series, int year, int limit) {
    List<Line> found = sort(a, about, name, series, year), open = new ArrayList<>(), life = new ArrayList<>();
    if (found.isEmpty()) return "";
    int sum = 0;
    for (Line l : found) {
      if (l.out) continue;
      open.add(l);
      if (l.life) life.add(l);
      sum += l.text.length() + 1;
    }
    Taken k = new Taken(limit);
    if (sum <= limit) for (Line l : open) k.take(l);
    else if (start) {
      int n = 0;
      for (Line l : open) if (l.path.isEmpty() && n++ < 2) k.take(l);
      for (Line l : life.subList(0, Math.min(4, life.size()))) k.take(l);
      for (Line l : open) if (any(SKILL, l.path)) {
        k.take(l);
        break;
      }
      for (Line l : open) {
        if (k.used > 1500) break;
        k.take(l);
      }
    } else {
      List<Line> best = new ArrayList<>();
      for (Line l : open) if (l.hits > 0 || l.near > 0) best.add(l);
      Collections.sort(best, (p, q) -> score(p) != score(q) ? Double.compare(score(q), score(p)) : q.order - p.order);
      for (Line l : best) k.take(l);
      for (Line l : life) k.take(l);
      for (Line l : open) k.take(l);
    }
    return laid(found, k.all);
  }

  /** What the article of somebody else says of this name, the latest first when it is too much. */
  static String mentions(Article a, String name, String series, int year, int limit) {
    List<String> names = names(name);
    if (names.isEmpty()) return "";
    List<Line> speaking = new ArrayList<>();
    for (Line l : sort(a, Collections.<String>emptyList(), "", series, year)) if (!l.out && says(l.folded, names)) speaking.add(l);
    List<Line> near = new ArrayList<>(speaking);
    Collections.sort(near, (p, q) -> q.near != p.near ? q.near - p.near : p.life != q.life ? (q.life ? 1 : -1) : q.order - p.order);
    Set<Line> all = new HashSet<>();
    int used = 0;
    for (Line l : near)
      if (used + l.text.length() <= limit) {
        used += l.text.length() + 1;
        all.add(l);
      }
    return laid(speaking, all);
  }

  /** In the order of the article, with a mark where something was left out. */
  private static String laid(List<Line> found, Set<Line> some) {
    StringBuilder s = new StringBuilder();
    int last = -1;
    String heading = null;
    for (Line l : found) {
      if (!some.contains(l)) continue;
      if (last >= 0 && l.at != last + 1) s.append("[…]\n");
      if (!l.heading.equals(heading)) {
        heading = l.heading;
        if (!heading.isEmpty()) s.append("== ").append(heading).append(" ==\n");
      }
      s.append(l.text).append('\n');
      last = l.at;
    }
    return s.length() == 0 ? "" : s.substring(0, s.length() - 1);
  }
}
