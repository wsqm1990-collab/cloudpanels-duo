package os.cloudpanels.play;

import android.content.Context;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** One game of the shelf. */
final class Game {
  /** The same for the same file, wherever it is: what was saved goes with it. */
  final String id;
  final Machine machine;
  /** The file. For one that came with the app, its name among them. */
  String path;
  /** Its name inside the ZIP, when it is in one. */
  final String inner;
  final long size;
  /** When it has more than one disc: the file of each. */
  String[] discs;
  String title;
  boolean free, loved;
  long added, played;
  int seconds;
  /** The picture on its cartridge was chosen by him: no other takes its place. */
  boolean chosen;
  /** It closed by itself this many times in a row. */
  int falls;
  /** The card is not in place. Only for now. */
  volatile boolean gone;

  Game(Machine machine, String path, String inner, long size) {
    this.machine = machine;
    this.path = path;
    this.inner = inner;
    this.size = size;
    String name = inner != null ? inner : path;
    name = name.substring(name.lastIndexOf('/') + 1);
    id = hash(machine.id + "/" + name.toLowerCase(Locale.US) + "/" + size);
    title = pretty(name);
  }

  private Game(JSONObject o) throws JSONException {
    machine = Machine.of(o.getString("m"));
    if (machine == null) throw new JSONException("m");
    id = o.getString("id");
    path = o.getString("p");
    inner = o.has("z") ? o.getString("z") : null;
    size = o.getLong("s");
    title = o.getString("t");
    free = o.optBoolean("livre");
    loved = o.optBoolean("fav");
    chosen = o.optBoolean("capa");
    added = o.optLong("a");
    played = o.optLong("j");
    falls = o.optInt("q");
    JSONArray d = o.optJSONArray("d");
    if (d == null) return;
    discs = new String[d.length()];
    for (int i = 0; i < discs.length; i++) discs[i] = d.getString(i);
  }

  static Game from(JSONObject o) {
    try {
      return new Game(o);
    } catch (JSONException e) {
      return null;
    }
  }

  JSONObject json() throws JSONException {
    JSONObject o = new JSONObject().put("id", id).put("m", machine.id).put("p", path).put("s", size).put("t", title).put("a", added);
    if (inner != null) o.put("z", inner);
    if (free) o.put("livre", true);
    if (loved) o.put("fav", true);
    if (chosen) o.put("capa", true);
    if (played > 0) o.put("j", played);
    if (falls > 0) o.put("q", falls);
    if (discs != null) {
      JSONArray d = new JSONArray();
      for (String s : discs) d.put(s);
      o.put("d", d);
    }
    return o;
  }

  static String hash(String s) {
    try {
      byte[] b = MessageDigest.getInstance("SHA-1").digest(s.getBytes("UTF-8"));
      StringBuilder o = new StringBuilder();
      for (int i = 0; i < 8; i++) o.append(String.format(Locale.US, "%02x", b[i]));
      return o.toString();
    } catch (Exception never) {
      throw new IllegalStateException(never);
    }
  }

  /**
   * The name of a file as one would say it: without the ending, without what is in brackets, with the article back in its
   * place ("Tower, The" is "The Tower") and with spaces.
   */
  static String pretty(String file) {
    int dot = file.lastIndexOf('.');
    String s = dot > 0 ? file.substring(0, dot) : file;
    String bare = s.replaceAll("\\s*[(\\[][^)\\]]*[)\\]]", "").trim();
    if (!bare.isEmpty()) s = bare;
    if (s.indexOf(' ') < 0) s = s.replaceAll("[_.]+", " ").replaceAll("(?<=\\p{L})-(?=\\p{L}|\\d)", " ").trim();
    s = s.replaceFirst("^(.+?), (The|A|An|O|Os|As|El|La|Los|Las|Le|Les|Der|Die|Das|Il)( - .+|)$", "$2 $1$3");
    s = s.replaceAll("\\s+", " ").trim();
    if (s.isEmpty()) return file;
    boolean low = s.equals(s.toLowerCase(Locale.US)), high = s.length() > 4 && s.equals(s.toUpperCase(Locale.US));
    if (!low && !high) return s;
    StringBuilder o = new StringBuilder();
    boolean first = true;
    for (char c : s.toLowerCase(Locale.US).toCharArray()) {
      o.append(first ? Character.toUpperCase(c) : c);
      first = c == ' ' || c == '-';
    }
    return o.toString();
  }

  // ---- Its files ------------------------------------------------------------------------------------------

  static File root(Context c) {
    return new File(c.getFilesDir(), "jogos");
  }

  /** What was saved of this game. */
  File folder(Context c) {
    return new File(root(c), "guardado/" + id);
  }

  File cover(Context c) {
    return new File(root(c), "capas/" + id + ".jpg");
  }

  /** Taking a disc out of a ZIP may take minutes: how many bytes are out. False: he gave up. */
  interface Going {
    boolean out(long done, long all);
  }

  File file(Context c) throws IOException {
    return file(c, null);
  }

  /** The game as a file of its own, which is what the engines open. Not on the main thread. */
  File file(Context c, Going going) throws IOException {
    if (machine.disc()) return disc(c, going);
    if (!free && inner == null) {
      File f = new File(path);
      if (!f.isFile()) throw new FileNotFoundException();
      return f;
    }
    File box = new File(free ? root(c) : c.getCacheDir(), free ? "livres" : "jogos");
    String name = inner != null ? inner : path;
    File f = new File(box, free ? path : id + "." + Machine.ending(name));
    if (f.length() == size) {
      f.setLastModified(System.currentTimeMillis());
      return f;
    }
    box.mkdirs();
    if (!free) room(box, size);
    File part = new File(box, f.getName() + ".part");
    if (free)
      try (InputStream in = c.getAssets().open("jogos/" + path)) {
        copy(in, part);
      }
    else
      try (ZipFile z = new ZipFile(path)) {
        ZipEntry e = z.getEntry(inner);
        if (e == null) throw new FileNotFoundException();
        try (InputStream in = z.getInputStream(e)) {
          copy(in, part);
        }
      }
    if (part.length() != size || !part.renameTo(f)) {
      part.delete();
      throw new IOException("size");
    }
    return f;
  }

  /** Discs are too large to be copied: they are opened where they are. With more than one, a list says to the engine which they are. */
  private File disc(Context c, Going going) throws IOException {
    if (inner != null) return Zips.open(c, this, going);
    if (discs == null) {
      File f = new File(path);
      if (!f.isFile()) throw new FileNotFoundException();
      return f;
    }
    StringBuilder s = new StringBuilder();
    for (String d : discs) if (new File(d).isFile()) s.append(d).append('\n');
    if (s.length() == 0) throw new FileNotFoundException();
    File f = new File(root(c), "discos/" + id + ".m3u");
    Moment.bytes(f, s.toString().getBytes("UTF-8"));
    return f;
  }

  /** The last ones taken out of a ZIP stay for the next time, up to a point. */
  private static void room(File box, long need) {
    File[] all = box.listFiles();
    if (all == null) return;
    Arrays.sort(all, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
    long sum = need;
    for (File f : all) if ((sum += f.length()) > 96L << 20) f.delete();
  }

  static void copy(InputStream in, File to) throws IOException {
    try (OutputStream out = new FileOutputStream(to)) {
      byte[] b = new byte[1 << 16];
      for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
    }
  }
}
