package os.cloudpanels.reader;

import java.util.*;
import java.util.regex.*;
import org.json.*;
import os.cloudpanels.cloude.T;

/**
 * Where each issue begins and ends inside of a big volume, for tips with the exact pages. First what the file itself says: its marks, a
 * folder for each chapter, the names of its pages. Otherwise it is looked through: small numbered pictures of every page, twenty to a
 * sheet, where the assistant points out what begins on which page, and then those pages from near, to read which issue it is. It is how
 * CloudPanels does it.
 */
final class Tome {
  static final int VERSION = 1, MOST = 2000;
  /** A sheet: so many pages across and down, each with its number under it; and how large it is. */
  static final int ACROSS = 5, DOWN = 4, SIDE = 1100, PER = ACROSS * DOWN;
  /** How many go in each question. */
  static final int SHEETS = 10, NEAR = 10;
  private static final int PIECES = 400, CHAPTERS = 300;

  /** A part of it: from which page to which, counted from 1; an issue, something else that is not a story, or its opening. */
  static final class Piece {
    int from, to;
    String kind = "issue", label = "";

    Piece(int from, String kind, String label) {
      this.from = from;
      this.kind = kind;
      this.label = label;
    }
  }

  int pages;
  /** The file itself says it. Otherwise it was looked through. */
  boolean told;
  List<Piece> pieces = new ArrayList<>();

  // ---- What is kept -----------------------------------------------------------------------------------------

  JSONObject json() throws JSONException {
    JSONArray all = new JSONArray();
    for (Piece p : pieces) all.put(new JSONObject().put("from", p.from).put("to", p.to).put("kind", p.kind).put("label", p.label));
    return new JSONObject().put("v", VERSION).put("pages", pages).put("told", told).put("pieces", all);
  }

  static Tome of(JSONObject o) {
    JSONArray all = o == null || o.optInt("v") != VERSION ? null : o.optJSONArray("pieces");
    if (all == null || all.length() == 0) return null;
    Tome t = new Tome();
    t.pages = o.optInt("pages");
    t.told = o.optBoolean("told");
    for (int i = 0; i < all.length(); i++) {
      JSONObject x = all.optJSONObject(i);
      Piece p = new Piece(x.optInt("from"), x.optString("kind"), x.optString("label"));
      p.to = x.optInt("to");
      t.pieces.add(p);
    }
    return t;
  }

  /** The issue that this page is of. Null: none that has a name. */
  Piece at(int page) {
    for (Piece p : pieces) if (p.kind.equals("issue") && !p.label.isEmpty() && page >= p.from && page <= p.to) return p;
    return null;
  }

  static Tome of(List<Piece> starts, int pages, boolean told) {
    TreeMap<Integer, Piece> by = new TreeMap<>();
    for (Piece p : starts) if (p.from >= 1 && p.from <= pages && !by.containsKey(p.from)) by.put(p.from, new Piece(p.from, p.kind, p.label));
    if (pages > 0 && !by.containsKey(1)) by.put(1, new Piece(1, "front", ""));
    Tome t = new Tome();
    t.pages = pages;
    t.told = told;
    for (Piece p : by.values()) if (t.pieces.size() < PIECES) t.pieces.add(p);
    for (int i = 0; i < t.pieces.size(); i++) t.pieces.get(i).to = i + 1 < t.pieces.size() ? t.pieces.get(i + 1).from - 1 : pages;
    return t;
  }

  // ---- What the file says --------------------------------------------------------------------------------------

  private static String stem(String name) {
    return name.substring(name.lastIndexOf('/') + 1).replaceFirst("(?i)\\.[a-z0-9]{2,5}$", "");
  }

  /** The name of a page without its number: what stays names the chapter. */
  private static String bare(String name) {
    return stem(name).replaceFirst("(?i)[\\s._-]*(?:p(?:g|age)?)?[\\s._-]*\\d+[a-z]?$", "").replaceFirst("[\\s._-]+$", "").trim();
  }

  private static String readable(String s) {
    return Folk.clean(s.replaceAll("_+", " ").replaceFirst("\\s*-\\s*$", ""), 120);
  }

  /** Runs of pages with the same name, when they look like chapters: at least two, each name once, and about three pages or more each. */
  private static List<int[]> runs(List<String> keys) {
    List<int[]> out = new ArrayList<>();
    Set<String> seen = new HashSet<>();
    for (int i = 0; i < keys.size(); i++) {
      if (i > 0 && keys.get(i).equals(keys.get(i - 1))) {
        out.get(out.size() - 1)[1]++;
        continue;
      }
      if (!seen.add(keys.get(i))) return null;
      out.add(new int[] {i, 1});
    }
    return out.size() < 2 || out.size() > CHAPTERS || out.size() > keys.size() / 3.0 ? null : out;
  }

  /** names: the pages in the order they are read, by their paths in the file. marks: the page of each mark, from zero, and what is written on it. Empty: the file does not say. */
  static List<Piece> chapters(List<String> names, List<Map.Entry<Integer, String>> marks) {
    List<Piece> out = new ArrayList<>();
    int count = names.size();
    if (count < 4) return out;
    Set<Integer> seen = new HashSet<>();
    for (Map.Entry<Integer, String> m : marks) {
      String label = Folk.clean(m.getValue(), 120);
      if (m.getKey() >= 0 && m.getKey() < count && !label.isEmpty() && seen.add(m.getKey())) out.add(new Piece(m.getKey() + 1, "issue", label));
    }
    if (out.size() >= 2) {
      Collections.sort(out, (p, q) -> p.from - q.from);
      return out.size() > CHAPTERS ? new ArrayList<>(out.subList(0, CHAPTERS)) : out;
    }
    out.clear();
    // A folder for each chapter. The one that all the pages are in is not one.
    List<String> folders = new ArrayList<>(), plain = new ArrayList<>();
    String common = null;
    for (String n : names) {
      String f = n.lastIndexOf('/') < 0 ? "" : n.substring(0, n.lastIndexOf('/') + 1);
      folders.add(f);
      if (common == null) common = f;
      while (!f.startsWith(common)) common = common.lastIndexOf('/', common.length() - 2) < 0 ? "" : common.substring(0, common.lastIndexOf('/', common.length() - 2) + 1);
      plain.add(bare(n).toLowerCase(Locale.ROOT));
    }
    List<String> own = new ArrayList<>();
    for (String f : folders) own.add(f.length() == common.length() ? "" : f.substring(common.length(), f.length() - 1));
    List<int[]> runs = runs(own);
    if (runs != null && !own.contains("")) {
      for (int[] r : runs) out.add(new Piece(r[0] + 1, "issue", readable(own.get(r[0]).substring(own.get(r[0]).lastIndexOf('/') + 1))));
      return out;
    }
    runs = runs(plain);
    if (runs == null || plain.contains("")) return out;
    int many = 0;
    for (int[] r : runs) if (r[1] >= 3) many++;
    if (many >= 2) for (int[] r : runs) out.add(new Piece(r[0] + 1, "issue", readable(bare(names.get(r[0])))));
    return out;
  }

  /** The marks that a catalogue program left in a comic (ComicInfo). */
  static List<Map.Entry<Integer, String>> marks(String xml) {
    List<Map.Entry<Integer, String>> out = new ArrayList<>();
    Matcher m = Pattern.compile("<Page\\b([^>]*)>").matcher(xml);
    while (m.find()) {
      Matcher page = Pattern.compile("\\bImage\\s*=\\s*[\"'](\\d{1,5})[\"']").matcher(m.group(1)), label = Pattern.compile("\\bBookmark\\s*=\\s*\"([^\"]*)\"|\\bBookmark\\s*=\\s*'([^']*)'").matcher(m.group(1));
      if (!page.find() || !label.find()) continue;
      String s = label.group(1) != null ? label.group(1) : label.group(2);
      out.add(new AbstractMap.SimpleEntry<>(Integer.parseInt(page.group(1)), s.replace("&quot;", "\"").replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")));
    }
    return out;
  }

  // ---- What is asked --------------------------------------------------------------------------------------------------

  static final String SYSTEM = "You look at the pages of a collected comics volume (omnibus, TPB, hardcover, integral edition) to say exactly where each part of it begins. Answer only with the JSON asked for, without any text around it.";

  static String startsPrompt(String title, int pages, int from, int to, String details) {
    return "Volume: " + title + " — " + pages + " pages in the file." + (details.isEmpty() ? "" : "\nWhat is known of the file: " + details)
        + "\nThe pictures are sheets with small pictures of pages " + from + " to " + to + ", in reading order: from left to right and from top to bottom, one sheet after the other. The number in the dark band under each small picture is the number of the page in the file: use exactly that number.\n"
        + "Find each page where a new part begins:\n"
        + "- \"issue\": the beginning of an issue or of a chapter of a story. In a collected volume, each issue usually begins with its cover reproduced (logo, number, price or bar code) or with an opening page with title and credits. When the cover comes and then the opening page, the beginning is the cover.\n"
        + "- \"extra\": the beginning of material that is not a story: introduction or afterword in text, cover gallery, sketches, interviews, letters, advertisements, biographies.\n"
        + "- \"front\": the opening of the volume (its cover, title page, credits, contents).\n"
        + "A page that only goes on with the story of the one before is not the beginning of anything. Each issue begins only once: do not mark pages in the middle of it.\n"
        + "In label, write what can be read on the page (series and number of the issue, or the title of the chapter); null if it can not be read.\n"
        + "Answer only with: {\"starts\":[{\"page\":N,\"kind\":\"issue\",\"label\":\"Series #N\"}]}";
  }

  static String nearPrompt(String title, int pages, List<Integer> some, List<Integer> front) {
    return "Volume: " + title + " — " + pages + " pages in the file.\nThe pictures are pages of the volume in a larger size, each one after the text \"Page N\". Pages " + joined(some) + " were pointed out as beginnings of an issue in the small pictures.\n"
        + (front.isEmpty() ? "" : "Pages " + joined(front) + " are the opening of the volume: if there is a table of contents there, use it to know which issue begins in each place.\n")
        + "For each page pointed out as a beginning, say which issue begins there: series and number (for example \"Uncanny X-Men #141\"), or the title of the chapter. Decide it yourself, with what the page shows and what you know of this volume. If the page in fact does not begin an issue, say what it is: \"extra\" (material that is not a story), \"front\" (opening of the volume) or \"none\" (a story going on).\n"
        + "Answer only with: {\"pages\":[{\"page\":N,\"kind\":\"issue\",\"label\":\"Series #N\"}]}";
  }

  private static String joined(List<Integer> l) {
    StringBuilder s = new StringBuilder();
    for (int n : l) s.append(s.length() == 0 ? "" : ", ").append(n);
    return s.toString();
  }

  /** The first object written in an answer. */
  private static JSONObject in(String reply) {
    for (int from = reply.indexOf('{'); from >= 0; from = reply.indexOf('{', from + 1))
      for (int to = reply.lastIndexOf('}'); to > from; to = reply.lastIndexOf('}', to - 1))
        try {
          return new JSONObject(reply.substring(from, to + 1));
        } catch (JSONException shorter) {
          // Up to an earlier one.
        }
    return null;
  }

  /** Whether an answer has the list that was asked for. */
  static boolean has(String reply, String list) {
    JSONObject o = in(reply);
    return o != null && o.optJSONArray(list) != null;
  }

  private static String label(JSONObject x) {
    String s = Folk.clean(x.opt("label"), 80);
    return s.matches("(?i)null|none|\\?+") ? "" : s;
  }

  private static int whole(JSONObject x, String key) {
    double n = x.optDouble(key, 0);
    return n == Math.rint(n) && Math.abs(n) < 1e6 ? (int) n : 0;
  }

  static List<Piece> starts(String reply, int from, int to) {
    List<Piece> out = new ArrayList<>();
    JSONObject o = in(reply);
    JSONArray all = o == null ? null : o.optJSONArray("starts");
    Set<Integer> seen = new HashSet<>();
    for (int i = 0; all != null && i < all.length(); i++) {
      JSONObject x = all.optJSONObject(i);
      int page = x == null ? 0 : whole(x, "page");
      if (page < Math.max(1, from) || page > to || !seen.add(page)) continue;
      String kind = x.optString("kind");
      out.add(new Piece(page, kind.equals("extra") || kind.equals("front") ? kind : "issue", label(x)));
    }
    Collections.sort(out, (p, q) -> p.from - q.from);
    return out;
  }

  /** Seen from near: which issue each one is, or that it begins none. */
  static void nearer(String reply, List<Piece> starts) {
    JSONObject o = in(reply);
    JSONArray all = o == null ? null : o.optJSONArray("pages");
    Map<Integer, JSONObject> by = new HashMap<>();
    for (int i = 0; all != null && i < all.length(); i++) if (all.optJSONObject(i) != null) by.put(whole(all.optJSONObject(i), "page"), all.optJSONObject(i));
    for (Piece p : starts) {
      JSONObject x = by.get(p.from);
      if (x == null) continue;
      String kind = x.optString("kind"), label = label(x);
      if (Arrays.asList("issue", "extra", "front", "none").contains(kind)) p.kind = kind;
      if (!label.isEmpty()) p.label = label;
    }
  }

  /** As the assistant reads it. */
  String text(String title) {
    StringBuilder s = new StringBuilder(title).append(" — ").append(pages).append(" pages, ").append(told ? "the file itself marks where each chapter begins" : "read page by page").append(". Its parts, in order:");
    for (Piece p : pieces) {
      String kind = p.kind.equals("front") ? "opening of the volume" : p.kind.equals("extra") ? "extra material" : "issue";
      s.append("\n- pages ").append(p.from).append('–').append(p.to).append(": ").append(p.label.isEmpty() ? kind : p.label + " (" + kind + ")");
    }
    return s.toString();
  }

  // ---- The tip -------------------------------------------------------------------------------------------------------------

  static String tipPrompt(String code) {
    return "You write the detailed reading tip of ONE volume of a comics collection that is already made, in the CloudPanels app. The order and the items of the collection do not change: you only rewrite the tip of this volume.\n\n"
        + "- The request brings the collection in order, the volume (marked with ►), its present tip and the map of the volume: on which page each issue begins and ends, read from the file itself. The pages of the map are the right ones.\n"
        + "- Decide which issues of the volume belong to this collection, by the order of the collection, by the present tip and by what you know (search the web only if you need to). You are the one who decides; never make anything up.\n"
        + "- Call set_tip only once: in note, the exact pages and the issues, in one or two short sentences (for example \"Read pages 186 to 233: Uncanny X-Men #141 and #142.\"); in chapter, the issue where the part to read begins; in page, its first page; in endPage, the last page of the part.\n"
        + "- If the part to read is in separate stretches, tell all of them in note, with the pages of each, give all of them in parts (page, endPage and chapter of each stretch) and use in page, endPage and chapter the ones of the first. If the collection uses the whole volume, say to read all of it, with the pages of the issues (without the opening and the extra material).\n"
        + "- Write note in " + T.called(code) + ".";
  }

  static JSONObject tipForm() throws JSONException {
    JSONObject stretch = new JSONObject().put("page", new JSONObject().put("type", "integer").put("description", "The first page of the stretch.")).put("endPage", new JSONObject().put("type", "integer").put("description", "The last page of the stretch, included.")).put("chapter", new JSONObject().put("type", "string").put("description", "The issue where the stretch begins."));
    JSONObject f = new JSONObject()
        .put("note", new JSONObject().put("type", "string").put("description", "What to read of it for this collection, in one or two short sentences."))
        .put("chapter", new JSONObject().put("type", "string").put("description", "Where the part to read begins: the issue (such as \"Uncanny X-Men #141\") or the chapter."))
        .put("page", new JSONObject().put("type", "integer").put("description", "The first page of the part to read (1 = the first of the file), by the map. Never a guess."))
        .put("endPage", new JSONObject().put("type", "integer").put("description", "The last page of the part to read, included, by the same map (without the extra material at the end)."))
        .put("parts", new JSONObject().put("type", "array").put("description", "Only when the part to read is in separate stretches: all of them, in order, by the map.").put("items", new JSONObject().put("type", "object").put("properties", stretch).put("required", new JSONArray().put("page").put("endPage"))));
    return new JSONObject().put("name", "set_tip").put("description", "Writes down the reading tip of this volume. Call it only once.").put("input_schema", new JSONObject().put("type", "object").put("properties", f).put("required", new JSONArray().put("note").put("page").put("endPage")));
  }

  /** The tip, checked against how many pages there are. Null: there is none in it. */
  static JSONObject tip(JSONObject in, int pages) throws JSONException {
    String note = in == null ? "" : Folk.prose(in.opt("note"), 400), chapter = in == null ? "" : Folk.clean(in.opt("chapter"), 60);
    if (note.isEmpty()) return null;
    JSONObject o = new JSONObject().put("text", note);
    int page = whole(in, "page"), end = whole(in, "endPage");
    if (page >= 1 && page <= pages) {
      o.put("page", page);
      if (end >= page && end <= pages) o.put("endPage", end);
    }
    if (!chapter.isEmpty()) o.put("chapter", chapter);
    List<int[]> all = new ArrayList<>();
    List<String> names = new ArrayList<>();
    JSONArray parts = in.optJSONArray("parts");
    for (int i = 0; parts != null && i < Math.min(12, parts.length()); i++) {
      JSONObject x = parts.optJSONObject(i);
      int from = x == null ? 0 : whole(x, "page"), to = x == null ? 0 : whole(x, "endPage");
      boolean had = false;
      for (int[] a : all) had |= a[0] == from;
      if (from < 1 || to < from || to > pages || had) continue;
      int at = 0;
      while (at < all.size() && all.get(at)[0] < from) at++;
      all.add(at, new int[] {from, to});
      names.add(at, Folk.clean(x.opt("chapter"), 60));
    }
    if (all.isEmpty()) return o;
    o.put("page", all.get(0)[0]).put("endPage", all.get(0)[1]);
    if (!names.get(0).isEmpty()) o.put("chapter", names.get(0));
    if (all.size() < 2) return o;
    JSONArray out = new JSONArray();
    for (int i = 0; i < all.size(); i++) {
      JSONObject x = new JSONObject().put("page", all.get(i)[0]).put("endPage", all.get(i)[1]);
      if (!names.get(i).isEmpty()) x.put("chapter", names.get(i));
      out.put(x);
    }
    return o.put("parts", out);
  }
}
