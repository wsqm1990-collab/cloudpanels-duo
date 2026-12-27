package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/**
 * What is known of each comic: series, number, publisher, year, characters. It comes from the name of
 * the file and of its folders, as in CloudPanels, and from what he writes over it.
 */
final class Facts {
  static final String[] KEYS = {"title", "series", "volume", "issue", "publisher", "year", "characters", "tags"};

  static final class Fact {
    String title = "", series = "", volume = "", issue = "", publisher = "", year = "";
    List<String> characters = Collections.emptyList(), tags = Collections.emptyList();
    boolean mine;
    /** What a search looks at, besides the name of the file and of its folder. */
    String more = "";
  }

  private static final String[] HOUSES = {
    "Marvel", "DC", "Vertigo", "Image", "Dark Horse", "IDW", "Boom", "Dynamite", "Valiant", "Panini", "Abril", "Devir", "Mythos", "JBC",
    "Conrad", "Pipoca & Nanquim", "Opera Graphica", "Bonelli", "Disney", "Wildstorm", "Titan", "Archie", "Oni", "Fantagraphics", "Darkside", "Ebal", "RGE", "Globo",
    "Shueisha", "Kodansha", "Shogakukan", "Humanoids", "Avatar", "Top Cow", "Aftershock", "2000 AD", "Icon", "Max", "NewPOP", "Comix Zone", "Trem Fantasma", "Turma da Mônica"
  };
  private static Facts instance;
  private final File file;
  // Asked from the screen and from who gathers what goes on it, at the same time.
  private final Map<String, JSONObject> written = new ConcurrentHashMap<>();
  private final Map<String, Fact> made = new ConcurrentHashMap<>();
  private final Map<String, String> houses = new ConcurrentHashMap<>(), parts = new ConcurrentHashMap<>();
  private final ExecutorService disk = Executors.newSingleThreadExecutor();
  /** One more each time that something written changes: what was being made from before is not kept. */
  private volatile int turn;

  static synchronized Facts of(Context c) {
    if (instance == null) instance = new Facts(new File(c.getFilesDir(), "detalhes.json"));
    return instance;
  }

  private Facts(File f) {
    file = f;
    byte[] b = Stash.read(f);
    if (b == null) return;
    try {
      JSONObject o = new JSONObject(new String(b, "UTF-8"));
      for (Iterator<String> i = o.keys(); i.hasNext(); ) {
        String id = i.next();
        written.put(id, o.getJSONObject(id));
      }
    } catch (Exception damaged) {
      f.renameTo(new File(f.getPath() + ".danificado"));
    }
  }

  /** Quick, but not for thousands on the main thread. */
  Fact get(Book b) {
    Fact f = made.get(b.id);
    if (f != null) return f;
    int now = turn;
    f = make(b);
    synchronized (made) {
      if (now == turn) made.put(b.id, f);
    }
    return f;
  }

  private Fact make(Book b) {
    Fact f = guess(b.title);
    f.publisher = house(b.where != null ? b.where : b.folder);
    JSONObject o = written.get(b.id);
    if (o == null) {
      boolean same = b.title.indexOf('_') < 0 && b.title.contains(f.series);
      f.more = same ? f.publisher.isEmpty() ? "" : ArchiveIndex.norm(f.publisher) : ArchiveIndex.norm(f.title + "\n" + f.series + "\n" + f.publisher);
      return f;
    }
    f.mine = true;
    f.title = o.optString("title", f.title);
    f.series = o.optString("series", f.series);
    f.volume = o.optString("volume", f.volume);
    f.issue = o.optString("issue", f.issue);
    f.publisher = o.optString("publisher", f.publisher);
    f.year = o.optString("year", f.year);
    if (o.has("characters")) f.characters = list(o.optString("characters"));
    if (o.has("tags")) f.tags = list(o.optString("tags"));
    f.more = ArchiveIndex.norm(f.title + "\n" + f.series + "\n" + f.publisher + "\n" + f.year + "\n" + f.characters + "\n" + f.tags);
    return f;
  }

  static List<String> list(String s) {
    List<String> out = new ArrayList<>();
    for (String x : s.split(",")) if (!x.trim().isEmpty() && !out.contains(x.trim())) out.add(x.trim());
    return out;
  }

  /**
   * What the name of the file says. It is asked for thousands of names in a row, on a small processor:
   * looked through by hand, because each regular expression costs this Android as much as all of this.
   */
  static Fact guess(String name) {
    Fact f = new Fact();
    String stem = name.replace('_', ' ');
    f.title = stem.trim();
    int[] at = new int[4];
    if (volume(stem, 0, at)) f.volume = stem.substring(at[2], at[3]);
    int y = year(stem);
    if (y >= 0) f.year = stem.substring(y, y + 4);
    String s = apart(apart(stem, '[', ']', false), '(', ')', true);
    if (volume(s, 0, at)) {
      StringBuilder left = new StringBuilder(s.length());
      int from = 0;
      do {
        left.append(s, from, at[0]);
        from = at[1];
      } while (volume(s, from, at));
      s = left.append(s, from, s.length()).toString();
    }
    s = s.trim();
    if (issue(stem, at)) {
      f.issue = stem.substring(at[2], at[1]);
      if (issue(s, at)) s = s.substring(0, at[0]) + s.substring(at[1]);
    } else {
      int cut = last(s, at);
      if (cut >= 0) {
        f.issue = s.substring(at[2], s.length());
        s = s.substring(0, cut);
      }
    }
    int zeros = 0;
    while (zeros + 1 < f.issue.length() && f.issue.charAt(zeros) == '0' && digit(f.issue.charAt(zeros + 1))) zeros++;
    f.issue = f.issue.substring(zeros);
    // What is left ends without the dash or the colon that came before the number.
    int end = s.length();
    while (end > 0 && space(s.charAt(end - 1))) end--;
    if (end > 0 && (s.charAt(end - 1) == '-' || s.charAt(end - 1) == '\u2013' || s.charAt(end - 1) == ':')) {
      end--;
      while (end > 0 && space(s.charAt(end - 1))) end--;
      s = s.substring(0, end);
    }
    s = single(s).trim();
    f.series = s.isEmpty() ? f.title : s;
    return f;
  }

  private static boolean digit(char c) {
    return c >= '0' && c <= '9';
  }

  private static boolean space(char c) {
    return c == ' ' || c >= '\t' && c <= '\r';
  }

  /** Whether a word begins or ends between what is before i and what is at i. */
  private static boolean word(String s, int i) {
    return i >= 0 && i < s.length() && (Character.isLetterOrDigit(s.charAt(i)) || s.charAt(i) == '_');
  }

  private static boolean says(String s, int i, String small) {
    if (i + small.length() > s.length()) return false;
    for (int k = 0; k < small.length(); k++) if ((s.charAt(i + k) | 32) != small.charAt(k)) return false;
    return true;
  }

  /** "v2", "vol. 02", "Volume 2". at: where all of it begins and ends, and where the number does. */
  private static boolean volume(String s, int from, int[] at) {
    for (int i = from; i < s.length(); i++) {
      if ((s.charAt(i) | 32) != 'v' || word(s, i - 1)) continue;
      for (int way = 0; way < 2; way++) {
        int j = i + 1;
        if (way == 0) {
          if (!says(s, i, "vol")) continue;
          j = i + 3;
          if (says(s, j, "ume")) j += 3;
          if (j < s.length() && s.charAt(j) == '.') j++;
        }
        while (j < s.length() && space(s.charAt(j))) j++;
        int first = j;
        while (j < s.length() && digit(s.charAt(j))) j++;
        if (j == first || word(s, j)) continue;
        while (first < j - 1 && s.charAt(first) == '0') first++;
        at[0] = i;
        at[1] = at[3] = j;
        at[2] = first;
        return true;
      }
    }
    return false;
  }

  private static boolean century(String s, int i) {
    return i + 4 <= s.length() && (s.charAt(i) == '1' && s.charAt(i + 1) == '9' || s.charAt(i) == '2' && s.charAt(i + 1) == '0') && digit(s.charAt(i + 2)) && digit(s.charAt(i + 3));
  }

  private static int year(String s) {
    for (int i = 0; i + 4 <= s.length(); i++) if (century(s, i) && !word(s, i - 1) && !word(s, i + 4)) return i;
    return -1;
  }

  /** Without what is between these two. dated: only when a year comes first, as in "(2011-2013)". */
  private static String apart(String s, char open, char close, boolean dated) {
    int from = 0;
    StringBuilder left = null;
    for (int i = s.indexOf(open); i >= 0; i = s.indexOf(open, i)) {
      int j = s.indexOf(close, i + 1);
      if (j < 0) break;
      if (dated && !century(s, i + 1)) {
        i++;
        continue;
      }
      if (left == null) left = new StringBuilder(s.length());
      left.append(s, from, i);
      i = from = j + 1;
    }
    return left == null ? s : left.append(s, from, s.length()).toString();
  }

  /** "#12", "# 1.5", "#7a". */
  private static boolean issue(String s, int[] at) {
    for (int i = s.indexOf('#'); i >= 0; i = s.indexOf('#', i + 1)) {
      int j = i + 1;
      while (j < s.length() && space(s.charAt(j))) j++;
      int first = j;
      if (j < s.length() && s.charAt(j) == '-') j++;
      int end = number(s, j);
      if (end < 0) continue;
      at[0] = i;
      at[1] = end;
      at[2] = first;
      return true;
    }
    return false;
  }

  /** Where the number that begins at i ends: digits, more after a dot, and a letter. Below zero: there is none. */
  private static int number(String s, int i) {
    int j = i;
    while (j < s.length() && digit(s.charAt(j))) j++;
    if (j == i) return -1;
    if (j + 1 < s.length() && s.charAt(j) == '.' && digit(s.charAt(j + 1))) {
      j++;
      while (j < s.length() && digit(s.charAt(j))) j++;
    }
    if (j < s.length() && (s.charAt(j) | 32) >= 'a' && (s.charAt(j) | 32) <= 'z') j++;
    return j;
  }

  /** A number of up to three digits as the last word. Where it begins, with the dash before it. at[2]: the number. */
  private static int last(String s, int[] at) {
    int i = s.length();
    while (i > 0 && !space(s.charAt(i - 1))) i--;
    if (i == 0 || i == s.length() || number(s, i) != s.length()) return -1;
    int j = i;
    while (j < s.length() - 1 && s.charAt(j) == '0' && digit(s.charAt(j + 1))) j++;
    int n = 0;
    while (j + n < s.length() && digit(s.charAt(j + n))) n++;
    if (n > 3) return -1;
    at[2] = i--;
    return i >= 2 && (s.charAt(i - 1) == '-' || s.charAt(i - 1) == '\u2013') && space(s.charAt(i - 2)) ? i - 2 : i;
  }

  /** Each run of spaces as a single one. */
  private static String single(String s) {
    boolean clean = true;
    for (int i = 0; i < s.length() && clean; i++) clean = !space(s.charAt(i)) || s.charAt(i) == ' ' && (i == 0 || s.charAt(i - 1) != ' ');
    if (clean) return s;
    StringBuilder b = new StringBuilder(s.length());
    for (int i = 0; i < s.length(); i++) {
      if (!space(s.charAt(i))) b.append(s.charAt(i));
      else if (i == 0 || !space(s.charAt(i - 1))) b.append(' ');
    }
    return b.toString();
  }

  // ---- The publisher ---------------------------------------------------------------------------

  /** Their names as they are compared, made once. */
  private static final class Plain {
    static final String[] HOUSE = new String[HOUSES.length];

    static {
      for (int i = 0; i < HOUSES.length; i++) HOUSE[i] = ArchiveIndex.norm(HOUSES[i]);
    }
  }

  /** The publisher that a folder is named after, or nothing. */
  static String named(String folder) {
    String n = ArchiveIndex.norm(folder).trim();
    for (int i = 0; i < HOUSES.length; i++) {
      String w = Plain.HOUSE[i];
      int l = w.length();
      if (n.startsWith(w) ? n.length() == l || n.startsWith(" - ", l) || n.startsWith(" (", l) || n.startsWith(" comic", l) && (n.length() == l + 6 || n.length() == l + 7 && n.endsWith("s")) : n.length() == l + 8 && n.startsWith("editora ") && n.endsWith(w)) return HOUSES[i];
    }
    return "";
  }

  private String house(String where) {
    String hit = houses.get(where);
    if (hit != null) return hit;
    hit = "";
    for (int from = 0; hit.isEmpty() && from <= where.length(); ) {
      int end = where.indexOf(" / ", from);
      if (end < 0) end = where.length();
      String part = where.substring(from, end);
      hit = parts.get(part);
      if (hit == null) parts.put(part, hit = named(part));
      from = end + 3;
    }
    houses.put(where, hit);
    return hit;
  }

  /** What he wrote. An empty map: back to what the name says. */
  void write(Book b, Map<String, String> what) {
    JSONObject o = new JSONObject();
    try {
      for (Map.Entry<String, String> e : what.entrySet()) o.put(e.getKey(), e.getValue().trim());
    } catch (JSONException never) {
      return;
    }
    synchronized (made) {
      turn++;
      if (what.isEmpty()) written.remove(b.id);
      else written.put(b.id, o);
      made.remove(b.id);
    }
    disk.execute(
        () -> {
          try {
            Stash.write(file, new JSONObject(new HashMap<Object, Object>(written)).toString().getBytes("UTF-8"));
          } catch (UnsupportedEncodingException never) {
          }
        });
  }

  /** Folders have other names now, and the publisher comes from them. */
  void moved() {
    synchronized (made) {
      turn++;
      made.clear();
    }
  }

  /** What a search looks at. */
  boolean holds(Book b, String wanted) {
    return b.tag().contains(wanted) || get(b).more.contains(wanted);
  }
}
