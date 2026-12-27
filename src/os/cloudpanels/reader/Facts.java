package os.cloudpanels.reader;

import android.content.Context;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

/**
 * What is known of each comic: series, number, publisher, year, characters. It comes from the name of
 * the file and of its folders, as in CloudPanels, and from what he writes over it.
 */
final class Facts {
  static final String[] KEYS = {"title", "series", "volume", "issue", "publisher", "year", "characters", "tags"};

  static final class Fact {
    String title = "", series = "", volume = "", issue = "", publisher = "", year = "";
    List<String> characters = new ArrayList<>(), tags = new ArrayList<>();
    boolean mine;
  }

  private static final String[] HOUSES = {
    "Marvel", "DC", "Vertigo", "Image", "Dark Horse", "IDW", "Boom", "Dynamite", "Valiant", "Panini", "Abril", "Devir", "Mythos", "JBC",
    "Conrad", "Pipoca & Nanquim", "Opera Graphica", "Bonelli", "Disney", "Wildstorm", "Titan", "Archie", "Oni", "Fantagraphics", "Darkside", "Ebal", "RGE", "Globo",
    "Shueisha", "Kodansha", "Shogakukan", "Humanoids", "Avatar", "Top Cow", "Aftershock", "2000 AD", "Icon", "Max", "NewPOP", "Comix Zone", "Trem Fantasma", "Turma da Mônica"
  };
  private static final Pattern VOLUME = Pattern.compile("\\b(?:vol(?:ume)?\\.?|v)\\s*0*(\\d+)\\b", Pattern.CASE_INSENSITIVE),
      ISSUE = Pattern.compile("#\\s*(-?\\d+(?:\\.\\d+)?[a-z]?)", Pattern.CASE_INSENSITIVE),
      YEAR = Pattern.compile("\\b((?:19|20)\\d{2})\\b"),
      LAST = Pattern.compile("(?:\\s|\\s[-–]\\s)(0*\\d{1,3}(?:\\.\\d+)?[a-z]?)\\s*$", Pattern.CASE_INSENSITIVE);

  private static Facts instance;
  private final File file;
  private final Map<String, JSONObject> written = new HashMap<>();
  private final Map<String, Fact> made = new HashMap<>();
  private final Map<String, String> houses = new HashMap<>();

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

  Fact get(Book b) {
    Fact f = made.get(b.id);
    if (f == null) made.put(b.id, f = make(b));
    return f;
  }

  private Fact make(Book b) {
    Fact f = guess(b.title);
    f.publisher = house(b.where != null ? b.where : b.folder);
    JSONObject o = written.get(b.id);
    if (o == null) return f;
    f.mine = true;
    f.title = o.optString("title", f.title);
    f.series = o.optString("series", f.series);
    f.volume = o.optString("volume", f.volume);
    f.issue = o.optString("issue", f.issue);
    f.publisher = o.optString("publisher", f.publisher);
    f.year = o.optString("year", f.year);
    if (o.has("characters")) f.characters = list(o.optString("characters"));
    if (o.has("tags")) f.tags = list(o.optString("tags"));
    return f;
  }

  static List<String> list(String s) {
    List<String> out = new ArrayList<>();
    for (String x : s.split(",")) if (!x.trim().isEmpty() && !out.contains(x.trim())) out.add(x.trim());
    return out;
  }

  static Fact guess(String name) {
    Fact f = new Fact();
    String stem = name.replace('_', ' ');
    f.title = stem.trim();
    Matcher m = VOLUME.matcher(stem);
    if (m.find()) f.volume = m.group(1);
    m = YEAR.matcher(stem);
    if (m.find()) f.year = m.group(1);
    String s = VOLUME.matcher(stem.replaceAll("\\[[^\\]]*\\]", "").replaceAll("\\((?:19|20)\\d{2}[^)]*\\)", "")).replaceAll("").trim();
    m = ISSUE.matcher(stem);
    if (m.find()) {
      f.issue = m.group(1);
      s = ISSUE.matcher(s).replaceFirst("");
    } else {
      m = LAST.matcher(s);
      if (m.find()) {
        f.issue = m.group(1);
        s = s.substring(0, m.start());
      }
    }
    f.issue = f.issue.replaceFirst("^0+(?=\\d)", "");
    s = s.replaceAll("\\s*[-–:]\\s*$", "").replaceAll("\\s+", " ").trim();
    f.series = s.isEmpty() ? f.title : s;
    return f;
  }

  private String house(String where) {
    String hit = houses.get(where);
    if (hit != null) return hit;
    hit = "";
    String[] parts = where.split(" / ");
    look:
    for (String p : parts) {
      String n = ArchiveIndex.norm(p).trim();
      for (String h : HOUSES) {
        String w = ArchiveIndex.norm(h);
        if (n.equals(w) || n.equals(w + " comics") || n.equals(w + " comic") || n.equals("editora " + w) || n.startsWith(w + " - ") || n.startsWith(w + " (")) {
          hit = h;
          break look;
        }
      }
    }
    houses.put(where, hit);
    return hit;
  }

  /** What he wrote. An empty map: back to what the name says. */
  void write(Book b, Map<String, String> what) {
    made.remove(b.id);
    if (what.isEmpty()) written.remove(b.id);
    else
      try {
        JSONObject o = new JSONObject();
        for (Map.Entry<String, String> e : what.entrySet()) o.put(e.getKey(), e.getValue().trim());
        written.put(b.id, o);
      } catch (JSONException never) {
        return;
      }
    try {
      Stash.write(file, new JSONObject(new HashMap<Object, Object>(written)).toString().getBytes("UTF-8"));
    } catch (UnsupportedEncodingException never) {
    }
  }

  void moved() {
    made.clear();
  }

  /** What a search looks at. */
  boolean holds(Book b, String wanted) {
    if (b.tag().contains(wanted)) return true;
    Fact f = get(b);
    return ArchiveIndex.norm(f.title + " " + f.series + " " + f.publisher + " " + f.year + " " + f.characters + " " + f.tags).contains(wanted);
  }
}
