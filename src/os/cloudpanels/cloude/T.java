package os.cloudpanels.cloude;

import android.content.*;
import java.io.*;
import java.nio.*;
import java.util.*;

/**
 * The words of the app. They are written here in English, and the other languages come from a file of their own, made by
 * ci/lingua.py out of the lingua folder. The language is chosen before anything else opens and stays until the app opens again,
 * so a word asked for once can be kept.
 */
public final class T {
  /** English is the language of the app; the others are chosen by who uses it. */
  public static final String[] CODES = {"en", "pt", "es", "fr", "it", "de"};
  /** Each one in its own words. */
  public static final String[] NAMES = {"English", "Português", "Español", "Français", "Italiano", "Deutsch"};
  private static final String[] PLACES = {"US", "BR", "ES", "FR", "IT", "DE"};
  /** For the AI, that is asked in English. */
  private static final String[] CALLED = {"English", "Brazilian Portuguese", "Spanish", "French", "Italian", "German"};

  private static volatile int now;
  /** How this language writes numbers and capital letters. */
  public static volatile Locale locale = Locale.US;

  // The file: how many, the key of each one (the hash of the English words, in order) and where its words start.
  private static int[] keys = {}, starts = {};
  private static byte[] words = {};
  private static String[] said = {};

  private T() {}

  /** Before anything of the app is looked at. */
  public static void start(Context c) {
    use(c, c.getSharedPreferences("lingua", 0).getString("qual", CODES[0]));
  }

  static void use(Context c, String code) {
    int at = Math.max(0, Arrays.asList(CODES).indexOf(code));
    try (InputStream in = c.getAssets().open("lingua/" + CODES[at] + ".bin")) {
      ByteArrayOutputStream o = new ByteArrayOutputStream(1 << 18);
      byte[] b = new byte[1 << 15];
      for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
      read(o.toByteArray());
      now = at;
    } catch (IOException | RuntimeException e) {
      now = 0; // The words of the code are English, and need no file.
    }
    locale = new Locale(CODES[now], PLACES[now]);
  }

  static void read(byte[] all) {
    IntBuffer b = ByteBuffer.wrap(all).asIntBuffer();
    int n = b.get();
    int[] k = new int[n], s = new int[n + 1];
    b.get(k);
    b.get(s);
    if (4 * (2 * n + 2) + s[n] != all.length) throw new IllegalStateException();
    words = all;
    said = new String[n];
    starts = s;
    keys = k;
  }

  /** "en", "pt"… */
  public static String code() {
    return CODES[now];
  }

  /** The language of now, in its own words. */
  static String named() {
    return NAMES[now];
  }

  /** Whether he has already chosen one. */
  public static boolean chosen(Context c) {
    return c.getSharedPreferences("lingua", 0).contains("qual");
  }

  /** It is only used when the app opens again. */
  static void choose(Context c, String code) {
    c.getSharedPreferences("lingua", 0).edit().putString("qual", code).commit();
  }

  /** The tag of a language, as the voices of Android and the AI know it: "pt-BR". */
  public static String tag(String code) {
    int at = Math.max(0, Arrays.asList(CODES).indexOf(code));
    return CODES[at] + "-" + PLACES[at];
  }

  /** The name of a language, in English. */
  public static String called(String code) {
    return CALLED[Math.max(0, Arrays.asList(CODES).indexOf(code))];
  }

  /** A moment in few letters: "Dec 28, 22:10". */
  public static String when(long at, boolean year) {
    String as = now == 0 ? year ? "MMM d, yyyy HH:mm" : "MMM d, HH:mm" : now == 5 ? year ? "dd.MM.yyyy HH:mm" : "dd.MM. HH:mm" : year ? "dd/MM/yyyy HH:mm" : "dd/MM HH:mm";
    return new java.text.SimpleDateFormat(as, locale).format(new Date(at));
  }

  /**
   * These words, in his language. When the same English says two things that are said in different ways elsewhere, the second
   * has a mark at the end ("Read~2"), which nobody sees.
   */
  public static String s(String en) {
    String it = find(en);
    if (it != null) return it;
    int n = en.length();
    return n > 2 && en.charAt(n - 2) == '~' && Character.isDigit(en.charAt(n - 1)) ? en.substring(0, n - 2) : en;
  }

  /** The same, of words that are not in the code but in a file of the app, where ci/lingua.py looks for them too. */
  public static String of(String en) {
    return en.isEmpty() ? en : s(en);
  }

  /** With {0}, {1}… in the place of what changes; {{ is a {. */
  public static String s(String en, Object... with) {
    String t = s(en);
    StringBuilder o = new StringBuilder(t.length() + 24);
    for (int i = 0, n = t.length(); i < n; i++) {
      char c = t.charAt(i);
      if (c != '{') o.append(c);
      else if (t.charAt(i + 1) == '{') {
        o.append('{');
        i++;
      } else {
        int e = t.indexOf('}', i);
        o.append(with[Integer.parseInt(t.substring(i + 1, e))]);
        i = e;
      }
    }
    return o.toString();
  }

  /** A name that is kept in a file of the app in Portuguese, such as the ones of the brushes. */
  public static String name(String pt) {
    String it = now == 1 ? null : find("=" + pt);
    return it == null ? pt : it;
  }

  private static String find(String key) {
    int at = Arrays.binarySearch(keys, key.hashCode());
    if (at < 0) return null;
    String it = said[at];
    if (it == null) {
      int from = 4 * (2 * keys.length + 2);
      it = said[at] = new String(words, from + starts[at], starts[at + 1] - starts[at], UTF);
    }
    return it;
  }

  private static final java.nio.charset.Charset UTF = java.nio.charset.Charset.forName("UTF-8");
}
