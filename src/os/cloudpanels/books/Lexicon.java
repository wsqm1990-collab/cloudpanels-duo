package os.cloudpanels.books;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/**
 * The Portuguese dictionary that comes with the app: a hundred and ten thousand words in order, in packets that are opened one at a time.
 * It needs no internet, and costs nothing.
 */
final class Lexicon implements Closeable {
  /** Where the bytes come from: the app itself, or a file. */
  interface Source extends Closeable {
    byte[] read(int at, int n) throws IOException;
  }

  static final class Sense {
    /** The kind of word, and where or how it is used. Either may be empty. */
    final String kind, use;
    final String[] says;

    Sense(String kind, String use, String[] says) {
      this.kind = kind;
      this.use = use;
      this.says = says;
    }

    boolean verb() {
      return kind.startsWith("verbo");
    }
  }

  static final class Entry {
    /** The word, and where it came from. */
    final String word, from;
    final List<Sense> senses = new ArrayList<>();

    Entry(String word, String from) {
      this.word = word;
      this.from = from;
    }

    boolean verb() {
      boolean said = false;
      for (Sense s : senses) {
        if (s.verb()) return true;
        said |= !s.kind.isEmpty();
      }
      return !said && word.length() > 3 && word.matches(".*[aei]r");
    }

    /** When all that it says is to look for another word: which one. */
    String leads() {
      if (senses.size() != 1 || senses.get(0).says.length != 1) return null;
      java.util.regex.Matcher m = ONLY.matcher(senses.get(0).says[0]);
      return m.matches() ? m.group(1) : null;
    }

    /** Something that is said of others: "certo", "todo". */
    boolean said() {
      for (Sense s : senses) if (s.kind.contains("adjetivo") || s.kind.startsWith("pronome")) return true;
      return false;
    }

    /** How many things it means: the ones that are used the most mean the most. */
    int much() {
      int n = 0;
      for (Sense s : senses) n += s.says.length;
      return n;
    }

    /** Something other than a verb, or that does not say what it is. */
    boolean name() {
      for (Sense s : senses) if (!s.verb() && !s.kind.isEmpty() || s.kind.isEmpty() && !verb()) return true;
      return false;
    }
  }

  private static final java.util.regex.Pattern ONLY = java.util.regex.Pattern.compile("(?:O mesmo que|Ver|O mesmo ou melhor que|Forma antiga de) _([^_ ]+)_\\.?");

  private final Source from;
  private final String[] first;
  private final int[] at, packed, open;
  private final int data;
  /** The packets that were opened last. */
  private final Map<Integer, String> near = new LinkedHashMap<Integer, String>(8, .75f, true) {
    protected boolean removeEldestEntry(Map.Entry<Integer, String> e) {
      return size() > 6;
    }
  };

  Lexicon(Source s) throws IOException {
    from = s;
    byte[] h = s.read(0, 12);
    if (h[0] != 'D' || h[1] != 'I' || h[2] != 'C' || h[3] != '1') throw new IOException("dicionario");
    int n = number(h, 4), size = number(h, 8);
    if (n < 1 || n > 1 << 16 || size < n * 14 || size > 1 << 20) throw new IOException("dicionario");
    byte[] b = s.read(12, size);
    first = new String[n];
    at = new int[n];
    packed = new int[n];
    open = new int[n];
    int i = 0;
    for (int k = 0; k < n; k++) {
      int l = i + 14 > size ? size : (b[i] & 255) << 8 | b[i + 1] & 255;
      if (i + 14 + l > size) throw new IOException("dicionario");
      first[k] = new String(b, i + 2, l, "UTF-8");
      i += 2 + l;
      at[k] = number(b, i);
      packed[k] = number(b, i + 4);
      open[k] = number(b, i + 8);
      if (at[k] < 0 || packed[k] < 1 || packed[k] > 1 << 20 || open[k] < 1 || open[k] > 1 << 20) throw new IOException("dicionario");
      i += 12;
    }
    data = 12 + size;
  }

  private static int number(byte[] b, int i) {
    return (b[i] & 255) << 24 | (b[i + 1] & 255) << 16 | (b[i + 2] & 255) << 8 | b[i + 3] & 255;
  }

  public void close() throws IOException {
    from.close();
  }

  /** What is under this word, which is in small letters and without accents. */
  synchronized List<Entry> of(String key) throws IOException {
    List<Entry> l = new ArrayList<>();
    int k = Arrays.binarySearch(first, key);
    if (k < 0) k = -k - 2;
    if (k < 0 || key.isEmpty()) return l;
    String t = packet(k), look = key + '\t';
    // The first one of the packet has nothing before it; all of the others, the end of a line.
    int i = t.startsWith(look) ? 0 : t.indexOf('\n' + look);
    if (i > 0) i++;
    while (i >= 0 && i < t.length() && t.startsWith(look, i)) {
      int end = t.indexOf('\n', i);
      if (end < 0) end = t.length();
      String[] p = t.substring(i + look.length(), end).split("\u0001", -1);
      Entry e = new Entry(p[0], p.length > 1 ? p[1] : "");
      for (int j = 2; j < p.length; j++) {
        String[] s = p[j].split("\u0002", -1);
        if (s.length == 3) e.senses.add(new Sense(s[0], s[1], s[2].split("\u0003")));
      }
      l.add(e);
      i = end + 1;
    }
    return l;
  }

  /** All of the words, in order, as they are looked for. */
  List<String> keys() throws IOException {
    List<String> l = new ArrayList<>();
    String last = "";
    for (int k = 0; k < first.length; k++)
      for (String s : packet(k).split("\n")) {
        String w = s.substring(0, Math.max(0, s.indexOf('\t')));
        if (!w.equals(last)) l.add(last = w);
      }
    return l;
  }

  private String packet(int k) throws IOException {
    String t = near.get(k);
    if (t != null) return t;
    byte[] b = new byte[open[k]];
    Inflater z = new Inflater(true);
    try {
      // The last byte is one that this kind of packet asks for, and that says nothing.
      z.setInput(Arrays.copyOf(from.read(data + at[k], packed[k]), packed[k] + 1));
      int n = 0;
      while (n < b.length) {
        int r = z.inflate(b, n, b.length - n);
        if (r <= 0) throw new IOException("dicionario");
        n += r;
      }
    } catch (DataFormatException e) {
      throw new IOException("dicionario");
    } finally {
      z.end();
    }
    near.put(k, t = new String(b, "UTF-8"));
    return t;
  }

  /** After these comes something that is done; and after the others, somebody or something. */
  private static final Set<String> DOES = new HashSet<>(Arrays.asList("se me te nos vos lhe lhes nao que eu tu ele ela voce eles elas voces quem ja nunca jamais tambem sempre ainda so onde quando".split(" ")));
  private static final Set<String> IS = new HashSet<>(Arrays.asList(("o a os as um uma uns umas do da dos das no na nas ao aos pelo pela pelos pelas num numa dum duma este esta estes estas esse essa esses essas aquele aquela aqueles aquelas "
      + "deste desta destes destas desse dessa desses dessas daquele daquela neste nesta nesse nessa naquele naquela meu minha meus minhas teu tua teus tuas seu sua seus suas nosso nossa nossos nossas "
      + "cada todo toda outro outra outros outras algum alguma nenhum nenhuma muito muita pouco pouca de em com sem grande grandes bom boa dois duas tres quatro primeiro primeira ultimo ultima").split(" ")));

  /** before: the word that comes right before it, or nothing. "Se casa" is of "casar", and "a casa", of "casa". */
  List<Entry> find(String word, String before) throws IOException {
    List<Entry> l = find(word);
    String b = Find.fold(before), w = trim(word).toLowerCase(Locale.ROOT);
    boolean does = DOES.contains(b);
    if (l.size() < 2 || !does && !IS.contains(b)) return l;
    List<Entry> one = new ArrayList<>(), other = new ArrayList<>();
    for (int i = 0; i < l.size(); i++) {
      Entry e = l.get(i);
      boolean good = does ? e.verb() : e.name() && (!e.verb() || e.word.equals(w));
      // What another one led to stays below it.
      if (i > 0 && l.get(i - 1).leads() != null && e.word.equals(l.get(i - 1).leads())) good = one.contains(l.get(i - 1));
      (good ? one : other).add(e);
    }
    one.addAll(other);
    return one;
  }

  /** What a word of a book means, as it is there: the best first, and no more than a few. */
  List<Entry> find(String word) throws IOException {
    String w = trim(word).toLowerCase(Locale.ROOT).replace('\u00fc', 'u').replace('\u00ef', '\u00ed');
    List<Entry> l = new ArrayList<>();
    if (w.isEmpty() || w.indexOf(' ') >= 0) return l;
    Roots r = new Roots(w);
    String key = Find.fold(w);
    if (r.first) for (String x : r.sure) add(l, of(x), VERB, w);
    // The one with the same accents. Another one, only when there is nothing better.
    List<Entry> same = of(key), other = new ArrayList<>();
    boolean had = false, name = false;
    for (Entry e : same) {
      if (!e.word.equals(w)) {
        other.add(e);
        continue;
      }
      l.add(e);
      had = true;
      name |= e.name();
    }
    if (!r.first) for (String x : r.sure) if (!add(l, of(x), VERB, w)) add(l, of(x), ANY, w);
    int n = 0;
    if (had && w.endsWith("s") && !WHOLE.contains(key)) {
      // Of many: "morais" is a month of somewhere, and much more often it is of "moral". The one that means more goes first.
      List<Entry> one = new ArrayList<>();
      for (String x : r.names) if (!x.equals(key) && !x.equals(key + "o") && add(one, of(x), NAME, w)) break;
      if (!one.isEmpty()) {
        boolean more = one.get(0).much() > l.get(0).much() && !l.get(0).verb();
        for (Entry e : one) if (has(l, e)) more = false;
        if (more) l.addAll(0, one);
        else for (Entry e : one) if (!has(l, e)) l.add(e);
        name = true;
        n++;
      }
    }
    for (String x : r.names) {
      // Of one that is there already, only the plain one of it, and the one that it is said of: "certas" is of "certo".
      boolean plain = key.equals(x + "s"), said = key.endsWith("a") || key.endsWith("as");
      if (had || n > 0 || !r.sure.isEmpty() ? plain ? add(l, of(x), NAME, w) : said && x.endsWith("o") && add(l, of(x), SAID, w) : add(l, of(x), said && x.endsWith("o") ? SAID : NAME, w)) {
        name = true;
        if (++n > 1 || !said) break;
      }
    }
    if (r.sure.isEmpty() && acts(w)) {
      n = l.isEmpty() ? 0 : 1;
      for (String x : r.verbs) if (add(l, of(x), name ? KNOWN : VERB, w) && ++n >= 2) break;
    }
    if (l.isEmpty()) l = other;
    // Books from before 2009 have accents that left: "id\u00e9ias", "p\u00f3los".
    if (l.isEmpty()) for (String x : r.names) if (add(l, of(x), LOOSE, w)) break;
    if (l.size() > 6) l = new ArrayList<>(l.subList(0, 6));
    // "O mesmo que tal": and what that one is, right below.
    for (Entry e : new ArrayList<>(l)) {
      String to = e.leads();
      if (to == null) continue;
      List<Entry> there = of(Find.fold(to));
      for (int i = there.size() - 1; i >= 0; i--) {
        Entry t = there.get(i);
        if (t.word.equals(to.toLowerCase(Locale.ROOT)) && !has(l, t)) l.add(l.indexOf(e) + 1, t);
      }
    }
    return l;
  }

  /** They end as if they were many, and are not. */
  private static final Set<String> WHOLE = new HashSet<>(Arrays.asList("mais jamais demais ademais pois depois dois tres seis mas nos vos nas das dos aos menos simples onibus virus lapis pires deus adeus apos atras atraves cais gas mes vez reves ingles paris so".split(" ")));

  private static final int ANY = 0, VERB = 1, KNOWN = 2, NAME = 3, SAID = 4, LOOSE = 5;

  /** Whether it may be of a verb by its accents: "cap\u00edtulo" is not of "capitular", and "cant\u00e1vamos" is of "cantar". */
  private static boolean acts(String w) {
    int at = -1;
    for (int i = 0; i < w.length(); i++) if ("\u00e1\u00e9\u00ed\u00f3\u00fa\u00e2\u00ea\u00f4".indexOf(w.charAt(i)) >= 0) at = i;
    if (at < 0 || w.indexOf('-') > 0) return true;
    char c = w.charAt(at);
    if (at > 0 && (c == '\u00ed' || c == '\u00fa') && "aeou".indexOf(w.charAt(at - 1)) >= 0 || w.endsWith("\u00f3i") || w.endsWith("\u00f3is")) return true;
    return w.substring(at + 1).matches("|s|m|mos|r|(v|r|ss)?[ae]mos|(v|r|ss)?eis|r[ae]is|(a|as|am|eis|eres|erem|em|es)|[rv]amos");
  }

  /** Whether an entry has its accents where the word has them. What is said in another way ("-mente", "-inho") loses them. */
  /** "Tro\u00e7a" is not of "trocar", and "conhe\u00e7o" is of "conhecer". */
  private static boolean soft(String word, String w) {
    for (int i = 0; i + 1 < Math.min(word.length(), w.length()); i++) {
      char a = word.charAt(i), b = w.charAt(i);
      if (a == '\u00e7' && b == 'c' && "ei\u00e9\u00ed\u00ea".indexOf(w.charAt(i + 1)) < 0 || a == 'c' && b == '\u00e7' && "ei".indexOf(word.charAt(i + 1)) < 0) return false;
      if (Find.plain(a) != Find.plain(b)) break;
    }
    return true;
  }

  private static boolean fits(String word, String w) {
    if (w.contains("mente") || w.contains("inh") || w.contains("\u00edssim") || w.contains("zit")) return true;
    int n = word.length();
    for (int i = 0; i < n; i++) {
      char c = word.charAt(i), d = i < w.length() ? w.charAt(i) : 0;
      if (c == d) continue;
      // "ingleses" is of "ingl\u00eas", and "li\u00e7\u00f5es" of "li\u00e7\u00e3o".
      if (c != Find.plain(c) && !(i == n - 2 && word.endsWith("s") && w.length() > n) && (Find.plain(c) == Find.plain(d) || i < n - 3)) return false;
      if (d != 0 && d != Find.plain(d) && Find.plain(c) == Find.plain(d) && !w.substring(i).matches("[\u00e9\u00f3\u00e1\u00fa]is")) return false;
    }
    return true;
  }

  /** Whether there was any. w: the word as it is in the book. */
  private static boolean add(List<Entry> to, List<Entry> l, int kind, String w) {
    boolean any = false, same = false;
    for (Entry e : l) same |= kind == NAME && w.equals(e.word + "s");
    for (Entry e : l) {
      if ((kind == VERB || kind == KNOWN) && (!e.verb() || !soft(e.word, w)) || kind == LOOSE && !e.name() || kind == NAME && (!e.name() || !fits(e.word, w)) || kind == SAID && (!e.said() || !fits(e.word, w))) continue;
      if (same && !w.equals(e.word + "s")) continue;
      // One that is hardly used would only be in the way of what the word is.
      if (kind == KNOWN && e.much() < 3) continue;
      any = true;
      if (!has(to, e)) to.add(e);
    }
    return any;
  }

  private static boolean has(List<Entry> l, Entry e) {
    for (Entry o : l) if (o.word.equals(e.word) && o.senses.get(0).says[0].equals(e.senses.get(0).says[0])) return true;
    return false;
  }

  /** Without what is around it: quotes, commas, dashes. */
  static String trim(String s) {
    int i = 0, j = s.length();
    while (i < j && !Character.isLetterOrDigit(s.charAt(i))) i++;
    while (j > i && !Character.isLetterOrDigit(s.charAt(j - 1))) j--;
    StringBuilder b = new StringBuilder();
    for (; i < j; i++) {
      char c = s.charAt(i);
      if (c != '\u00ad' && c != '\u200b') b.append(c == '\u2010' || c == '\u2011' ? '-' : c);
    }
    return b.toString();
  }
}
