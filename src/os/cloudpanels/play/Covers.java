package os.cloudpanels.play;

import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/**
 * Which picture was on the box of a game, among the ones of the public collection of libretro. It is found by the number of
 * the file, which is the same in every good copy of the same game; or by its name, however it was written. Only the names of the
 * pictures are in the app (capas/monta.py): each one is brought when a game that has it comes to the shelf.
 */
final class Covers {
  /** The ones that came with the app and had a cover of their own: which list, and what the collection calls it. The others have none. */
  static final String[][] OURS = {
    {"super-tilt-bro.nes", "nes", "Super Tilt Bro. (World) (v2.2) (UxROM)"},
    {"miniplanets.md", "md", "Miniplanets Remix (World) (Aftermarket) (Unl)"},
    {"old-towers.md", "md", "Old Towers (World)"},
    {"shock-lobster.gb", "gb", "Shock Lobster (World)"},
    {"tobu-tobu-girl-deluxe.gbc", "gb", "Tobu Tobu Girl (World)"},
  };

  /** What was found for one file. */
  static final class Found {
    /** As the collection calls them, the likely ones first. */
    final List<String> names = new ArrayList<>();
    /** The first of them is the one, as far as one can tell. */
    boolean sure;
  }

  /** A title, and after each tab what tells one of its pictures from the others: where it was sold, and which version. */
  private final String[] lines;
  /** In order, seven bytes for each file that is known: its number, the line, and which picture of the line. */
  private final byte[] codes;
  /** How many titles have each word: the rare ones say more. */
  private Map<String, int[]> many;
  /** Of each title: its words, and how well known here is the place where it was sold. */
  private String[][] words;
  private byte[] rank;
  /** Which titles have this name, and which ones begin with it. */
  private Map<String, List<Integer>> whole, main;

  Covers(InputStream names, InputStream codes) throws IOException {
    String s = new String(all(names), "UTF-8");
    int n = 0;
    for (int i = s.indexOf('\n'); i >= 0; i = s.indexOf('\n', i + 1)) n++;
    lines = new String[n];
    for (int i = 0, from = 0; i < n; i++) {
      int to = s.indexOf('\n', from);
      lines[i] = s.substring(from, to);
      from = to + 1;
    }
    this.codes = all(codes);
  }

  private static byte[] all(InputStream in) throws IOException {
    try (InputStream it = in) {
      ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 16);
      byte[] b = new byte[1 << 14];
      for (int n; (n = it.read(b)) > 0; ) o.write(b, 0, n);
      return o.toByteArray();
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

  private static final Pattern EMPTY_NAME = Pattern.compile("(?:eboot|games?|jogos?|dis[ck]o?s?|cds?|rom|roms|isos?|images?|imagem|imagens|data|track|faixa|untitled|sem titulo|psx|ps1|psone|playstation|play station|mega|downloads?|novo|nova pasta|new|new folder|arquivos?|files?|emulador(es)?|emulators?|videogames?)[ _.-]*\\d*", Pattern.CASE_INSENSITIVE);

  /** Whether a name, without its ending, says nothing of which game it is: "EBOOT", "game", "CD 1", or only the code of the disc. */
  static boolean poor(String bare) {
    String s = java.text.Normalizer.normalize(bare, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").trim();
    return EMPTY_NAME.matcher(s).matches() || serial(s.toUpperCase(Locale.US)) != 0 && s.length() < 14 || s.length() < 3 && !s.matches("(?s).*\\p{L}.*");
  }

  // ---- By the number ---------------------------------------------------------------------------------------

  /** The code of a disc in one number, as in capas/monta.py. letters: four; digits: five. */
  static int serial(String letters, String digits) {
    long n = 0;
    for (int i = 0; i < 4; i++) n = n * 26 + letters.charAt(i) - 'A';
    return (int) (n * 100003 + Integer.parseInt(digits));
  }

  private static final Pattern SERIAL = Pattern.compile("(?<![A-Z])(S[CLI][ACEKPTU][ADFHJKLMNOPSTUXZ]|PAPX|PBPX|PCPX|PEPX|ESPM|LSP[MS]|CPCS|PTPX|HPS[SX])[ _-]?(\\d{3})[._]?(\\d{2})(?!\\d)");

  /** The code of a disc that is written somewhere in a text. 0: there is none. */
  static int serial(String s) {
    Matcher m = SERIAL.matcher(s.toUpperCase(Locale.US));
    return m.find() ? serial(m.group(1), m.group(2) + m.group(3)) : 0;
  }

  /** The picture of the file that has this number. Null: it is not known. */
  String known(int code) {
    int a = 0, b = codes.length / 7 - 1;
    while (a <= b) {
      int i = (a + b) >>> 1, at = i * 7, x = int_(at);
      if (x == code) {
        String[] l = lines[(codes[at + 4] & 255) << 8 | codes[at + 5] & 255].split("\t");
        return name(l, 1 + (codes[at + 6] & 255));
      }
      if (x + Integer.MIN_VALUE < code + Integer.MIN_VALUE) a = i + 1;
      else b = i - 1;
    }
    return null;
  }

  private int int_(int at) {
    return codes[at] << 24 | (codes[at + 1] & 255) << 16 | (codes[at + 2] & 255) << 8 | codes[at + 3] & 255;
  }

  private static String name(String[] line, int i) {
    return i >= line.length || line[i].isEmpty() ? line[0] : line[0] + " " + line[i];
  }

  // ---- By the name -------------------------------------------------------------------------------------------

  private static final Map<String, String> ROMAN = new HashMap<>();
  private static final Set<String> EMPTY = new HashSet<>(Arrays.asList("the", "a", "an", "and", "n", "version"));

  static {
    String[] r = {"ii", "2", "iii", "3", "iv", "4", "vi", "6", "vii", "7", "viii", "8", "ix", "9", "xi", "11", "xii", "12", "xiii", "13", "xiv", "14", "xv", "15"};
    for (int i = 0; i < r.length; i += 2) ROMAN.put(r[i], r[i + 1]);
  }

  /** The words that matter: without accents, with ordinary numbers, and without the ones that some write and others do not. The same as in capas/monta.py. */
  static List<String> words(String s) {
    s = s.toLowerCase(Locale.US);
    for (int i = 0; i < s.length(); i++)
      if (s.charAt(i) > 127) {
        s = Normalizer.normalize(s, Normalizer.Form.NFD);
        break;
      }
    List<String> out = new ArrayList<>();
    StringBuilder w = new StringBuilder();
    int n = 0;
    for (int i = 0; i <= s.length(); i++) {
      char c = i < s.length() ? s.charAt(i) : ' ';
      if (c == '\'' || c == '\u2019' || c == '`' || Character.getType(c) == Character.NON_SPACING_MARK) continue;
      boolean letter = Character.isLetter(c), digit = Character.isDigit(c);
      if (w.length() > 0 && (!letter && !digit || digit != Character.isDigit(w.charAt(0)))) {
        String x = w.toString(), roman = ROMAN.get(x);
        if (roman != null) x = roman;
        else if (x.equals("v") && n > 0) x = "5";
        if (!EMPTY.contains(x)) out.add(x);
        w.setLength(0);
        n++;
      }
      if (letter || digit) w.append(c);
    }
    return out;
  }

  static String key(String s) {
    return join(words(s));
  }

  /** Two pictures of the same title. */
  static boolean same(String a, String b) {
    return a.split(" \\(", 2)[0].equals(b.split(" \\(", 2)[0]);
  }

  private static String join(List<String> l) {
    StringBuilder o = new StringBuilder();
    for (String w : l) o.append(w);
    return o.toString();
  }

  private static String title(String line) {
    int i = line.indexOf('\t');
    return i < 0 ? line : line.substring(0, i);
  }

  /** What comes before the second name: "Street Fighter II - The World Warrior" is only Street Fighter II for almost everybody. Null: it has only one. */
  private static String first(String title) {
    int i = title.indexOf(" - ");
    return i > 0 ? title.substring(0, i) : null;
  }

  private void learn() {
    if (many != null) return;
    many = new HashMap<>();
    whole = new HashMap<>();
    main = new HashMap<>();
    words = new String[lines.length][];
    rank = new byte[lines.length];
    for (int i = 0; i < lines.length; i++) {
      String t = title(lines[i]), f = first(t);
      List<String> l = words(t);
      words[i] = l.toArray(new String[l.size()]);
      for (String w : l) {
        int[] n = many.get(w);
        if (n == null) many.put(w, n = new int[1]);
        n[0]++;
      }
      rank[i] = (byte) rank(lines[i]);
      put(whole, join(l), i);
      if (f != null) put(main, key(f), i);
    }
  }

  private static void put(Map<String, List<Integer>> m, String k, int i) {
    List<Integer> l = m.get(k);
    if (l == null) m.put(k, l = new ArrayList<>(1));
    l.add(i);
  }

  private static int rank(String line) {
    int a = line.indexOf("\t("), b = line.indexOf(')', a + 1), r = 5;
    if (a < 0 || b < 0) return 6;
    for (String x : line.substring(a + 2, b).split(", "))
      r = Math.min(r, x.equals("USA") ? 0 : x.equals("World") || x.equals("Brazil") ? 1 : x.equals("Europe") ? 2 : x.equals("Japan") ? 4 : 3);
    return r;
  }

  /** What people write after the name, and is not of the game. */
  private static final Set<String> NOISE = new HashSet<>(Arrays.asList("pt", "br", "ptbr", "portugues", "portuguese", "traduzido", "traducao", "dublado", "legendado", "rom", "iso", "psx", "ps1", "usa", "eua", "eur", "jap", "ntsc", "pal", "completo", "patched"));

  /** file: its name, with everything that is in brackets. most: how many to give back. */
  Found named(String file, int most) {
    learn();
    int dot = file.lastIndexOf('.');
    String bare = dot > 0 && file.length() - dot < 6 ? file.substring(0, dot) : file, region = region(bare);
    Found f = named(pretty(file), region, most);
    if (f.sure) return f;
    // "1986 - Name of the game": the number is of the one who made the copy.
    String less = file.replaceFirst("^\\d{4} - (?=.)", "");
    if (less.equals(file)) return f;
    Found g = named(pretty(less), region, most);
    return g.sure || f.names.isEmpty() ? g : f;
  }

  private Found named(String title, String region, int most) {
    Found f = new Found();
    List<String> q = words(title);
    if (q.isEmpty()) return f;
    int is = pick(whole.get(join(q)), region, false);
    if (is >= 0 && region == null && rank[is] > 3) {
      // Only in Japan it had this name alone: "1943" is, for everybody else, "1943 - The Battle of Midway".
      int here = pick(main.get(join(q)), null, true);
      if (here >= 0 && rank[here] <= 3) is = here;
    }
    if (is < 0) {
      List<String> l = new ArrayList<>();
      for (String w : q) if (!NOISE.contains(w)) l.add(w);
      if (!l.isEmpty() && l.size() < q.size()) {
        q = l;
        is = pick(whole.get(join(q)), region, false);
      }
    }
    if (is < 0) is = pick(main.get(join(q)), region, true);
    String first = first(title), part = first == null ? "" : key(first);
    if (is < 0 && part.length() > 8 && words(first).size() > 1) is = pick(whole.get(part), region, false);
    float[] v = new float[lines.length];
    for (int i = 0; i < v.length; i++) v[i] = like(q, words[i]);
    if (is < 0) is = holding(q, v);
    if (is < 0) is = short_(join(q));
    f.sure = is >= 0;
    if (is >= 0) v[is] = 3;
    else {
      int a = -1, b = -1;
      for (int n = 0; n < v.length; n++)
        if (a < 0 || v[n] > v[a]) {
          b = a;
          a = n;
        } else if (b < 0 || v[n] > v[b]) b = n;
      f.sure = a >= 0 && v[a] >= .86f && (b < 0 || v[a] - v[b] > .04f);
    }
    // The pictures of the first title, and then the ones of the others, one of each.
    for (boolean top = true; f.names.size() < most; top = false) {
      int best = -1;
      for (int n = 0; n < v.length; n++) if (v[n] > .34f && (best < 0 || v[n] > v[best] || v[n] == v[best] && rank[n] < rank[best])) best = n;
      if (best < 0) break;
      v[best] = 0;
      String[] l = lines[best].split("\t");
      int mine = where(l, region);
      f.names.add(name(l, mine));
      for (int n = 1; top && n < l.length && f.names.size() < most; n++) if (n != mine) f.names.add(name(l, n));
    }
    return f;
  }

  /** Of the titles with the same name, the one that was sold in this place or, without one, in the place that is best known here. alone: only if there is no doubt. -1: none. */
  private int pick(List<Integer> l, String region, boolean alone) {
    int best = -1, n = 0, high = 99;
    if (l != null) for (int i : l) {
      String[] x = lines[i].split("\t");
      int r = region != null && has(x, region) ? -1 : alone ? near(rank[i]) : rank[i];
      if (r < high) {
        high = r;
        best = i;
        n = 1;
      } else if (r == high) n++;
    }
    if (!alone || n < 2) return best;
    // More than one: the one that all the others begin from, if there is one.
    int least = -1;
    for (int i : l) if (near(rank[i]) == high && (least < 0 || words[i].length < words[least].length)) least = i;
    boolean all = true;
    for (int i : l) all &= least < 0 || near(rank[i]) != high || within(Arrays.asList(words[least]), Arrays.asList(words[i]));
    if (all) return least;
    // The second of a series is one game, whatever it was called in each place: "Crash Bandicoot 2" was Cortex Strikes Back here.
    List<String> w = words(first(title(lines[l.get(0)])));
    if (w.isEmpty() || !Character.isDigit(w.get(w.size() - 1).charAt(0))) return -1;
    int top = -1, ties = 0;
    for (int i : l)
      if (top < 0 || rank[i] < rank[top]) {
        top = i;
        ties = 1;
      } else if (rank[i] == rank[top]) ties++;
    return ties == 1 ? top : -1;
  }

  /** The only title that has all of these words, or the one that all the others that have them begin from: "Sonic 2" is Sonic The Hedgehog 2. -1: none. */
  private int holding(List<String> q, float[] v) {
    if (q.size() < 2) return -1; // "Racer" is many.
    float mine = 0;
    int digits = 0, high = 99;
    for (String w : q) {
      mine += weight(w);
      if (Character.isDigit(w.charAt(0))) digits++;
    }
    List<Integer> all = new ArrayList<>();
    for (int i = 0; i < words.length; i++) {
      if (v[i] <= 0 || !within(q, Arrays.asList(words[i]))) continue;
      int n = 0;
      for (String w : words[i]) if (Character.isDigit(w.charAt(0))) n++;
      // A number less, and it is another of the series. "Super Mario Land 2 - 6 Golden Coins" has one more after its name.
      if (digits == 0 && n > 0) continue;
      if (near(rank[i]) < high) all.clear();
      high = Math.min(high, near(rank[i]));
      if (near(rank[i]) == high) all.add(i);
    }
    int best = -1;
    for (int i : all) if (best < 0 || words[i].length < words[best].length) best = i;
    if (best < 0) return -1;
    for (int i : all) if (!within(Arrays.asList(words[best]), Arrays.asList(words[i]))) return -1;
    float sum = 0;
    for (String w : words[best]) sum += weight(w);
    return mine / sum > .42f ? best : -1;
  }

  /** The ones that were sold on this side of the world, the ones of Japan, and the ones that never were. */
  private static int near(int rank) {
    return rank <= 3 ? 0 : rank - 3;
  }

  private static boolean within(List<String> a, List<String> b) {
    List<String> left = new ArrayList<>(b);
    for (String x : a) if (!left.remove(x)) return false;
    return true;
  }

  /** "gta2" is Grand Theft Auto 2. Only when it can be no other. -1: none. */
  private int short_(String q) {
    if (q.length() < 3 || q.length() > 6) return -1;
    int best = -1, n = 0;
    for (int i = 0; i < words.length; i++) {
      String f = first(title(lines[i]));
      List<String> l = f == null ? Arrays.asList(words[i]) : words(f);
      if (l.size() < 2 || l.size() > q.length()) continue;
      StringBuilder o = new StringBuilder();
      for (String w : l) if (Character.isDigit(w.charAt(0))) o.append(w); else o.append(w.charAt(0));
      if (!q.contentEquals(o) || rank[i] > 2) continue;
      if (best >= 0 && rank[i] > rank[best]) continue;
      n = best >= 0 && rank[i] == rank[best] ? n + 1 : 1;
      best = i;
    }
    return n == 1 ? best : -1;
  }

  /** From 0 to 1, how much two names are the same. */
  private float like(List<String> a, String[] b) {
    float same = 0, all = 0;
    int numbers = 0;
    boolean[] used = new boolean[b.length];
    boolean named = false, only = true;
    for (String x : a) {
      float w = weight(x);
      all += w;
      boolean digit = Character.isDigit(x.charAt(0));
      only &= digit;
      int at = -1;
      for (int i = 0; i < used.length && at < 0; i++) if (!used[i] && x.equals(b[i])) at = i;
      for (int i = 0; i < used.length && at < 0 && !digit; i++) if (!used[i] && near(x, b[i])) at = i;
      if (at < 0) {
        if (digit) numbers++;
        continue;
      }
      used[at] = true;
      named |= !digit;
      same += 2 * w;
    }
    // "Ralph 4" and "Pachio Kun 4" have only the number in common.
    if (!named && !only) return 0;
    for (int i = 0; i < used.length; i++) {
      all += weight(b[i]);
      if (!used[i] && Character.isDigit(b[i].charAt(0))) numbers++;
    }
    // The second and the third of a series are not the same game.
    return all == 0 ? 0 : same / all * (numbers > 0 ? .5f : 1);
  }

  private float weight(String w) {
    int[] n = many.get(w);
    return (float) Math.log(2 + lines.length / (n == null ? 1f : n[0]));
  }

  /** One letter more, less or changed, in a long word. */
  private static boolean near(String a, String b) {
    int n = a.length(), m = b.length();
    if (Math.min(n, m) < 5 || Math.abs(n - m) > 1 || a.charAt(0) != b.charAt(0)) return false;
    int i = 0, x = n, y = m;
    while (i < Math.min(n, m) && a.charAt(i) == b.charAt(i)) i++;
    while (x > i && y > i && a.charAt(x - 1) == b.charAt(y - 1)) {
      x--;
      y--;
    }
    return x - i <= 1 && y - i <= 1;
  }

  // ---- Where it was sold --------------------------------------------------------------------------------------

  /** What the name says of it: "(USA)", "(U)", "[PAL]". Null: nothing. */
  static String region(String s) {
    Matcher m = Pattern.compile("[(\\[]([^)\\]]*)[)\\]]").matcher(s);
    while (m.find())
      for (String x : m.group(1).split("[,/ ]+"))
        switch (x.toUpperCase(Locale.US)) {
          case "USA": case "US": case "U": case "UE": case "JU": case "JUE": case "UJ": case "NTSC-U": case "NTSC-U/C": case "UC": case "USA-EUROPE": return "USA";
          case "WORLD": case "W": return "World";
          case "EUROPE": case "E": case "EU": case "EUR": case "PAL": case "PAL-E": return "Europe";
          case "JAPAN": case "J": case "JP": case "JPN": case "JAP": case "NTSC-J": return "Japan";
          case "BRAZIL": case "BRASIL": return "Brazil";
        }
    int code = serial(s) == 0 ? 0 : 1;
    if (code == 0) return null;
    m = SERIAL.matcher(s.toUpperCase(Locale.US));
    m.find();
    char c = m.group(1).charAt(2);
    return c == 'U' ? "USA" : c == 'E' ? "Europe" : c == 'P' ? "Japan" : null;
  }

  /** The picture of the place where it was sold. The first one: the one that is best known here. */
  private static int where(String[] line, String region) {
    if (region != null) for (int i = 1; i < line.length; i++) if (sold(line[i], region)) return i;
    return 1;
  }

  private static boolean sold(String mark, String region) {
    int end = mark.indexOf(')');
    if (end > 0) for (String x : mark.substring(1, end).split(", ")) if (x.equals(region)) return true;
    return false;
  }

  private static boolean has(String[] line, String region) {
    for (int i = 1; i < line.length; i++) if (sold(line[i], region)) return true;
    return false;
  }
}
