package os.cloudpanels.reader;

import java.util.*;
import java.util.regex.*;
import org.json.JSONObject;

/** Finds in his library a story that somebody spoke of: the same series, number and time; the same volume of a manga; or the collected edition with its name. */
final class Stories {
  static final class Entry {
    final String id, title, series, year, name, folder;
    /** Below zero: it has none. */
    final double issue;

    Entry(String id, String title, String series, String issue, String year, String name, String folder) {
      this.id = id;
      this.title = title;
      this.series = series;
      this.year = year;
      this.name = name;
      this.folder = folder;
      this.issue = issue.matches("\\d{1,7}(\\.\\d{1,3})?") ? Double.parseDouble(issue) : -1;
    }
  }

  private static final class Item {
    Entry of;
    String name, title = "";
    int volume, year, folder;
  }

  /** What is known of where a story is: the comic that has it, or that surely none does. Neither: it is not clear, and nothing is said. */
  static final class Found {
    String id;
    boolean absent;
  }

  /** Series that went by two names, and until when the first was used. */
  private static final String[][] TWO = {
    {"x men", "uncanny x men", "1981"}, {"hulk", "incredible hulk", ""}, {"iron man", "invincible iron man", ""}, {"thor", "mighty thor", ""}, {"spectacular spider man", "peter parker spectacular spider man", ""},
    {"captain america", "captain america falcon", ""}, {"green lantern", "green lantern green arrow", ""}, {"daredevil", "daredevil black widow", ""}, {"secret wars", "marvel super heroes secret wars", "1985"}
  };
  private static final Pattern KIND = Pattern.compile("\\b(?:tpbs?|hc|gn|ogn|omnibus|compendium|integral|encadernado|treasury edition|masterworks|(?:epic|ultimate|complete) collection|deluxe edition)\\b"),
      WORDS = Pattern.compile("\\b(?:tpbs?|hc|gn|ogn|omnibus|compendium|integral|encadernado|treasury|masterworks|epic|deluxe|collection|collected|complete|edition|edicao|edicion|digital|remastered)\\b"),
      VOLUME = Pattern.compile("\\b(?:vol(?:ume)?\\.?|v)\\s*0*(\\d{1,3})\\b", Pattern.CASE_INSENSITIVE), YEAR = Pattern.compile("\\b((?:19|20)\\d\\d)\\b");

  private final Map<String, List<Item>> series = new HashMap<>();
  private final List<Item> volumes = new ArrayList<>();

  private static String spaced(String s) {
    return s.replaceAll("\\s+", " ").trim();
  }

  private static String outside(String s) {
    return s.replaceAll("\\([^)]*\\)|\\[[^\\]]*\\]", " ");
  }

  private static String bare(String s) {
    return spaced(Wiki.fold(outside(s)).replaceAll("\\b(?:volume|vol|v)\\s?\\d+\\b", " ").replaceAll("\\b(?:the|and|e)\\b", " "));
  }

  static int year(String s) {
    Matcher m = YEAR.matcher(s);
    return m.find() ? Integer.parseInt(m.group(1)) : 0;
  }

  private static String plain(double n) {
    return n == Math.rint(n) ? "" + (long) n : "" + n;
  }

  /** Not on the main thread, with thousands of them. */
  Stories(List<Entry> all) {
    for (Entry e : all) {
      String title = outside(e.title);
      Matcher m = VOLUME.matcher(title);
      Item i = new Item();
      i.of = e;
      i.volume = m.find() ? Integer.parseInt(m.group(1)) : 0;
      String name = bare(e.series);
      if (e.issue >= 0) name = name.replaceFirst("\\s0*" + Pattern.quote(plain(e.issue)) + "$", "");
      int y = year(e.year);
      if (y == 0) y = year(e.title);
      i.year = y == 0 ? year(e.name) : y;
      i.folder = year(e.folder.substring(e.folder.lastIndexOf(" / ") < 0 ? 0 : e.folder.lastIndexOf(" / ") + 3));
      if (e.issue < 0 || KIND.matcher(Wiki.fold(e.title)).find() || i.volume > 0 && !VOLUME.matcher(title).replaceFirst(" ").matches("(?s).*\\d.*")) {
        i.name = spaced(WORDS.matcher(name).replaceAll(" "));
        i.title = spaced(WORDS.matcher(bare(e.title)).replaceAll(" "));
        volumes.add(i);
      } else {
        i.name = name;
        List<Item> l = series.get(name);
        if (l == null) series.put(name, l = new ArrayList<>());
        l.add(i);
      }
    }
  }

  /** Words that a comic with this story has in its name, small and without accents: one of the series, one of its other names, one of the saga. */
  static String[] keys(JSONObject story) {
    String said = story.optString("series"), name = bare(said.isEmpty() ? story.optString("title").replaceAll("\\s*#.*$", "") : said);
    List<String> out = new ArrayList<>();
    for (String s : new String[] {name, bare(story.optString("arc"))}) if (!s.isEmpty()) out.add(longest(s));
    for (String[] t : TWO) if (t[0].equals(name) || t[1].equals(name)) out.add(longest(t[0].equals(name) ? t[1] : t[0]));
    return out.toArray(new String[0]);
  }

  private static String longest(String s) {
    String best = "";
    for (String w : s.split(" ")) if (w.length() > best.length()) best = w;
    return best;
  }

  /** 3: the same year. 2: one apart. 1: plausible by the first year of its folder. 0: nobody knows. -1: another run. */
  private static int fit(Item i, int year, double number) {
    if (i.year > 0 && year > 0) return i.year == year ? 3 : Math.abs(i.year - year) == 1 ? 2 : -1;
    if (i.folder > 0 && year > 0) {
      double since = year - i.folder;
      return since >= number / 12 - 3 && since <= number / 6 + 3 ? 1 : -1;
    }
    return 0;
  }

  /** reading: the comic that is open, which is never the answer. */
  Found find(JSONObject story, String reading) {
    Found out = new Found();
    if (series.isEmpty() && volumes.isEmpty()) return out;
    String said = story.optString("series"), name = bare(said.isEmpty() ? story.optString("title").replaceAll("\\s*#.*$", "") : said);
    int year = year(story.optString("year")), volume = story.optString("volume").isEmpty() ? 0 : Integer.parseInt(story.optString("volume").substring(0, Math.min(6, story.optString("volume").length())));
    double number = story.optString("number").isEmpty() ? -1 : Double.parseDouble(story.optString("number"));
    if (name.isEmpty()) return out;
    if (volume > 0) {
      for (Item i : volumes) if (out.id == null && i.name.equals(name) && i.volume == volume && !i.of.id.equals(reading)) out.id = i.of.id;
      if (out.id == null && series.containsKey(name)) for (Item i : series.get(name)) if (out.id == null && i.of.issue == volume && !i.of.id.equals(reading)) out.id = i.of.id;
      if (out.id != null) return out;
    }
    List<String> names = new ArrayList<>();
    names.add(name);
    for (String[] t : TWO) if ((t[0].equals(name) || t[1].equals(name)) && (t[2].isEmpty() || year > 0 && year <= Integer.parseInt(t[2]))) names.add(t[0].equals(name) ? t[1] : t[0]);
    boolean unsure = false;
    int best = -1;
    if (number >= 0)
      for (String key : names) {
        if (!series.containsKey(key)) continue;
        for (Item i : series.get(key)) {
          if (i.of.issue != number || i.of.id.equals(reading)) continue;
          int f = fit(i, year, number);
          if (f < 0) continue;
          // By another name, or without a year to tell its runs apart: only when nothing else could be meant.
          if (!key.equals(name) && f < 2 || f == 0 && number < 100) {
            unsure = true;
            continue;
          }
          if (out.id == null || f > best) {
            out.id = i.of.id;
            best = f;
          }
        }
      }
    if (out.id != null) return out;
    // A collected edition: the miniseries itself, or the name of the saga after the one of the series. It is never older than the story.
    String arc = bare(story.optString("arc")), whole = volume == 0 && (number < 0 || number == 1) ? name : "";
    List<String> words = Arrays.asList(name.split(" "));
    for (Item i : volumes) {
      if (i.of.id.equals(reading) || i.year > 0 && year > 0 && i.year < year - 1) continue;
      if (!whole.isEmpty() && i.title.equals(whole) && i.volume <= 1) {
        out.id = i.of.id;
        return out;
      }
      if (arc.length() < 4) continue;
      if (i.title.equals(arc) || i.title.endsWith(" " + arc) && words.containsAll(Arrays.asList(i.title.substring(0, i.title.length() - arc.length() - 1).split(" ")))) {
        out.id = i.of.id;
        return out;
      }
      if ((" " + i.title + " ").contains(" " + arc + " ")) unsure = true;
    }
    out.absent = !unsure;
    for (Item i : volumes) if (i.name.equals(name) || i.title.startsWith(name + " ")) out.absent = false;
    return out;
  }
}
