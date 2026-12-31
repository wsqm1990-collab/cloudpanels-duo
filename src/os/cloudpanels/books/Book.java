package os.cloudpanels.books;

import java.io.File;
import java.util.*;
import java.util.regex.Pattern;
import org.json.*;
import os.cloudpanels.reader.ArchiveIndex;
import os.cloudpanels.reader.Lender;

/** One book of the shelf: what it is, where its file is, and where he stopped in it. */
final class Book {
  final String id;
  /** What its file is called, and the folders where it is. */
  String file = "", place = "";
  String title = "", author = "", series = "";
  float number;
  int kind;
  long size;
  /** Where it is on the tablet. Null: only in MEGA. ours: the app brought it, and can take it away. */
  String path;
  boolean ours;
  /** In MEGA now. */
  Lender.Loan loan;

  /** A PDF may be read in two ways: only its words, as large as he wants; or its pages, as they are. */
  static final int WORDS = 0, PAGES = 1;
  int view;
  /** Where he is: the piece, the letter in it, and how much of the book is behind, in ten thousand. */
  int part, at, done;
  /** When it was read the last time, and when it came to the shelf. */
  long read, added;
  boolean loved, ended;
  /** He took it off the shelf; or he put it there, being of a kind that serves for everything. */
  boolean hidden, chosen;
  /** 1: what is inside it was looked at. Below zero: how many times that did not work. */
  int looked;
  /** Its cover is kept on the tablet. */
  boolean cover;
  /** Why it does not open, when it was already tried: see Opening. */
  String shut = "";

  Book(String id) {
    this.id = id;
  }

  static String hash(String s) {
    long h = 0xcbf29ce484222325L;
    for (int i = 0; i < s.length(); i++) h = (h ^ s.charAt(i)) * 0x100000001b3L;
    return Long.toHexString(h);
  }

  /** The same for a file with the same name and size, wherever it is. */
  static String twin(String name, long size) {
    return name.toLowerCase(Locale.US) + "/" + size;
  }

  // What is asked of every book each time that the shelf is put in order: with thousands of them, it is worth to keep it.
  private String folded, order, surname, writer, who, folder, twin;

  /** All of that, already made. Where nobody is waiting: with thousands of books it takes seconds. */
  Book prepare() {
    words();
    order();
    writer();
    who();
    folder();
    twin();
    return this;
  }

  private void forget() {
    folded = order = surname = writer = who = folder = twin = null;
  }

  String twin() {
    if (twin == null) twin = twin(file, size);
    return twin;
  }

  static Book of(File f) {
    Book b = new Book("f" + hash(twin(f.getName(), f.length())));
    b.path = f.getPath();
    b.named(f.getName(), f.getParent() == null ? "" : f.getParent(), f.length());
    return b;
  }

  static Book of(Lender.Loan l) {
    Book b = new Book("m" + l.id);
    b.loan = l;
    b.named(l.name, l.place, l.size);
    return b;
  }

  /** What is known only by the name of the file: until somebody looks inside. */
  void named(String name, String where, long size) {
    file = name;
    place = where;
    this.size = size;
    kind = Kind.of(name);
    forget();
    if (looked == 1) return;
    String[] who = {""};
    title = Kind.title(name, who);
    author = who[0];
  }

  /** Whether its file is on the tablet, and in its place. */
  boolean here() {
    return path != null;
  }

  /** Everything that it can be looked for by. */
  String words() {
    if (folded == null) folded = ArchiveIndex.norm(title + " " + author + " " + series + " " + file);
    return folded;
  }

  void known(Volume v) {
    if (v.title.length() > 1 && !v.title.equalsIgnoreCase("unknown") && !v.title.equalsIgnoreCase("untitled")) title = v.title;
    if (v.author.length() > 1 && !v.author.equalsIgnoreCase("unknown")) author = v.author;
    series = v.series;
    number = v.number;
    looked = 1;
    forget();
  }

  private static final Set<String> ARTICLES = new HashSet<>(Arrays.asList("o a os as um uma the an el la los las le les il lo gli der die das".split(" ")));
  private static final Pattern WITH = Pattern.compile("[,&]| and | e | y "), MORE = Pattern.compile("\\s*[;&]\\s*|,\\s+(?=\\p{Lu}\\p{L}+ \\p{Lu})");

  /** What puts it in its place among the others by the title: without the article. */
  String order() {
    if (order != null) return order;
    String s = ArchiveIndex.norm(title);
    int at = s.indexOf(' '), n = s.length();
    int i = at > 0 && at < n - 1 && ARTICLES.contains(s.substring(0, at)) ? at + 1 : 0;
    while (i < n && !Character.isLetterOrDigit(s.charAt(i))) i++;
    return order = s.substring(i);
  }

  /** By the last name of who wrote it. */
  String surname() {
    if (surname != null) return surname;
    String s = first(WITH, ArchiveIndex.norm(author));
    int at = s.lastIndexOf(' ');
    return surname = at < 0 ? s : s.substring(at + 1) + " " + s;
  }

  /** By who wrote it, and then by the title. */
  String writer() {
    if (writer == null) writer = surname() + " " + order();
    return writer;
  }

  /** The one that wrote it, or the first of them. */
  String who() {
    if (who == null) who = first(MORE, author);
    return who;
  }

  private static String first(Pattern p, String s) {
    String[] l = p.split(s);
    return l.length == 0 ? "" : l[0].trim();
  }

  /** The folder where it is: only the last one of them. */
  String folder() {
    if (folder != null) return folder;
    String s = place.equals("MEGA") ? "" : place.startsWith("MEGA / ") ? place.substring(7) : place;
    int n = s.length();
    while (n > 0 && (s.charAt(n - 1) == '/' || s.charAt(n - 1) == '\\')) n--;
    s = s.substring(0, n);
    int at = Math.max(s.lastIndexOf(" / "), place.startsWith("/") ? s.lastIndexOf('/') : -1);
    return folder = at < 0 ? s : s.substring(at + (s.startsWith(" / ", at) ? 3 : 1));
  }

  JSONObject json() throws JSONException {
    JSONObject o = new JSONObject().put("id", id).put("f", file).put("d", place).put("t", title).put("k", kind).put("s", size).put("a", added);
    if (!author.isEmpty()) o.put("w", author);
    if (!series.isEmpty()) o.put("se", series).put("n", (double) number);
    if (path != null) o.put("p", path);
    if (ours) o.put("o", true);
    if (part != 0 || at != 0) o.put("pa", part).put("at", at);
    if (done != 0) o.put("do", done);
    if (view != 0) o.put("v", view);
    if (read != 0) o.put("r", read);
    if (loved) o.put("l", true);
    if (ended) o.put("e", true);
    if (hidden) o.put("h", true);
    if (chosen) o.put("c", true);
    if (looked != 0) o.put("lo", looked);
    if (cover) o.put("co", true);
    if (!shut.isEmpty()) o.put("x", shut);
    return o;
  }

  static Book from(JSONObject o) {
    Book b = new Book(o.optString("id"));
    b.file = o.optString("f");
    b.place = o.optString("d");
    b.title = o.optString("t");
    b.author = o.optString("w");
    b.series = o.optString("se");
    b.number = (float) o.optDouble("n", 0);
    b.kind = o.optInt("k");
    b.size = o.optLong("s");
    b.path = o.isNull("p") ? null : o.optString("p");
    b.ours = o.optBoolean("o");
    b.part = o.optInt("pa");
    b.at = o.optInt("at");
    b.done = o.optInt("do");
    b.view = o.optInt("v");
    b.read = o.optLong("r");
    b.added = o.optLong("a");
    b.loved = o.optBoolean("l");
    b.ended = o.optBoolean("e");
    b.hidden = o.optBoolean("h");
    b.chosen = o.optBoolean("c");
    b.looked = o.optInt("lo");
    b.cover = o.optBoolean("co");
    b.shut = o.optString("x");
    return b;
  }
}
