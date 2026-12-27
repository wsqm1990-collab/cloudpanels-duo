package os.cloudpanels.reader;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/**
 * Every comic there is, in one library: of the folders kept from MEGA, of the one opened just now, and
 * of the tablet and its card. The lists as last seen come at once; what changed since comes after.
 */
final class Library {
  static final String TABLET = "Neste tablet";

  /** Where comics come from. */
  static final class Root {
    /** Of the link in MEGA. Empty: the tablet. */
    final String key;
    String name, link, state = "";
    /** Only until the app closes. */
    boolean passing;
    /** Not asked to MEGA yet: it is the list kept from another day. */
    boolean old;
    List<Book> books = new ArrayList<>();

    Root(String key, String name) {
      this.key = key;
      this.name = name;
    }

    boolean mega() {
      return !key.isEmpty();
    }

    /** From his own account, and not from a link. */
    boolean mine() {
      return link != null ? Account.mine(link) : !books.isEmpty() && books.get(0).remote != null && Account.MINE.equals(books.get(0).remote.share);
    }
  }

  interface Heard {
    /** What is on the screen may have changed. whole: the comics themselves, not just a word about them. */
    void changed(boolean whole);
  }

  final Home a;
  final List<Root> roots = new ArrayList<>();
  final Root tablet = new Root("", TABLET);
  Heard heard;
  boolean loaded;
  private final ExecutorService line = Executors.newSingleThreadExecutor(), now = Executors.newSingleThreadExecutor();
  private List<Book> all;
  private Map<String, Book> known;
  private int scan;
  private volatile boolean closed;

  Library(Home a) {
    this.a = a;
  }

  void close() {
    closed = true;
    line.shutdownNow();
    now.shutdownNow();
  }

  private void tell(boolean whole) {
    if (whole) {
      all = null;
      known = null;
    }
    if (heard != null) heard.changed(whole);
  }

  // ---- What there is -------------------------------------------------------------------------

  /** Everything, in order of name. A comic of MEGA that was saved here shows once. */
  List<Book> all() {
    if (all != null) return all;
    List<Book> list = new ArrayList<>();
    Set<String> ids = new HashSet<>();
    for (Root r : roots) for (Book b : r.books) if (ids.add(b.id)) list.add(b);
    for (Book b : tablet.books) if (ids.add(b.id)) list.add(b);
    if (roots.size() + (tablet.books.isEmpty() ? 0 : 1) > 1) Book.sort(list);
    return all = list;
  }

  boolean empty() {
    for (Book b : all()) if (!b.sample) return false;
    return true;
  }

  /** By what each comic is known by, here and in the lists of the iPad. */
  Map<String, Book> known() {
    if (known != null) return known;
    Map<String, Book> m = new HashMap<>();
    for (Book b : all()) {
      m.put(b.id, b);
      String node = b.node();
      if (node == null) continue;
      m.put("mega:" + node, b);
      if (b.remote != null) m.put(b.remote.name + "/" + b.remote.size(), b);
    }
    return known = m;
  }

  /** The places comics come from that have any. */
  List<Root> used() {
    List<Root> u = new ArrayList<>(roots);
    if (!tablet.books.isEmpty()) u.add(tablet);
    return u;
  }

  /** Where a comic is, from the top of the library: folders apart by " / ". */
  static String where(Root r, Book b, String cut) {
    if (r.mega()) return b.folder.equals(cut) ? r.name : b.folder.startsWith(cut + " / ") ? r.name + b.folder.substring(cut.length()) : r.name;
    if (b.sample) return TABLET;
    if (b.node != null) return TABLET + " / Salvas do MEGA";
    return b.where != null ? b.where : TABLET;
  }

  /** The part of the path that all the comics of a folder of MEGA share. */
  private static String shared(Root r) {
    if (r.books.isEmpty()) return "MEGA";
    String[] parts = r.books.get(0).folder.split(" / ", 3);
    if (parts.length < 2) return "MEGA";
    String s = "MEGA / " + parts[1];
    for (Book b : r.books) if (!b.folder.equals(s) && !b.folder.startsWith(s + " / ")) return "MEGA";
    return s;
  }

  private static void place(Root r) {
    String cut = r.mega() ? shared(r) : "";
    Map<String, String> same = new HashMap<>();
    for (Book b : r.books) {
      String w = where(r, b, cut), one = same.get(w);
      if (one == null) same.put(w, one = w);
      b.where = one;
    }
  }

  // ---- Bringing it --------------------------------------------------------------------------

  /** Everything as it was last seen. first: the folder to ask MEGA about before the others. */
  void load(final Runnable then) {
    line.execute(
        () -> {
          Account.email(); // Opens the vault here, and not on the main thread.
          List<Root> kept = new ArrayList<>();
          for (String key : a.shelves.keys()) {
            Root r = new Root(key, a.shelves.access.getString("title-" + key, "MEGA"));
            List<Cloud> files = a.shelves.kept(key);
            if (files != null) r.books = wrap(files, key, false);
            r.old = true;
            place(r);
            kept.add(r);
          }
          List<Book> here = new ArrayList<>();
          Set<String> sources = sources();
          for (String path : a.shelves.keptLocal().keySet()) here.add(local(new File(path), sources));
          here.addAll(Saver.books(a));
          Book.sort(here);
          a.main(
              () -> {
                if (closed) return;
                for (Root r : roots) if (r.passing) kept.add(r);
                roots.clear();
                roots.addAll(kept);
                own(here);
                loaded = true;
                tell(true);
                if (then != null) then.run();
                scan();
                fresh();
              });
        });
  }

  private void own(List<Book> here) {
    tablet.books = here;
    if (!a.p.getBoolean("hide", false) || here.isEmpty() && roots.isEmpty()) here.add(0, a.sample);
    place(tablet);
  }

  private static List<Book> wrap(List<Cloud> files, String key, boolean sort) {
    List<Book> items = new ArrayList<>(files.size());
    for (Cloud f : files) {
      Book b = new Book(null, f, false);
      b.shelf = key;
      items.add(b);
    }
    if (sort) Book.sort(items);
    return items;
  }

  /** Asks MEGA for the folders as they are now, one after the other. */
  void fresh() {
    for (Root r : roots) if (r.old) look(r, null);
  }

  interface Told {
    /** trouble: null when it came. */
    void told(Root r, String trouble);
  }

  void look(final Root r, final Told told) {
    r.old = false;
    r.state = r.books.isEmpty() ? "Abrindo a pasta…" : "Atualizando…";
    tell(false);
    line.execute(
        () -> {
          try {
            String uri = r.link != null ? r.link : a.shelves.link(r.key);
            Meter.begin(Meter.LIST);
            List<Cloud> files = Cloud.list(uri);
            Meter.end(Meter.LIST);
            if (files.isEmpty()) throw new IOException("empty");
            List<Book> items = wrap(files, r.passing ? "" : r.key, true);
            if (!r.passing) {
              List<Cloud> sorted = new ArrayList<>(items.size());
              for (Book b : items) sorted.add(b.remote);
              a.shelves.keep(r.key, sorted);
            }
            a.main(
                () -> {
                  if (closed) return;
                  boolean same = same(r.books, items);
                  r.state = "";
                  r.link = uri;
                  if (!same) {
                    r.books = items;
                    place(r);
                  }
                  tell(!same);
                  if (told != null) told.told(r, null);
                });
          } catch (Throwable e) {
            Meter.drop(Meter.LIST);
            a.main(
                () -> {
                  if (closed) return;
                  r.old = Trouble.passes(e);
                  r.state =
                      Trouble.passes(e) && !r.books.isEmpty()
                          ? "Sem internet · lista de " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(a.shelves.when(r.key)))
                          : Trouble.of(e);
                  tell(false);
                  if (told != null) told.told(r, Trouble.of(e));
                });
          }
        });
  }

  /** The internet is back. */
  void online() {
    fresh();
  }

  private static boolean same(List<Book> a, List<Book> b) {
    if (a.size() != b.size()) return false;
    for (int i = 0; i < a.size(); i++) {
      Cloud x = a.get(i).remote, y = b.get(i).remote;
      if (!x.node.equals(y.node) || !x.name.equals(y.name) || !x.dir.equals(y.dir)) return false;
    }
    return true;
  }

  // ---- A link just brought ---------------------------------------------------------------------

  interface Opened {
    void opened(Root r, String trouble);
  }

  /** Opens a link read, pasted or received. Nothing is kept unless he asks for it. */
  void open(final String link, final Opened then) {
    now.execute(
        () -> {
          try {
            final String uri = Cloud.known(link), key = Book.hash(uri);
            List<Cloud> files = Cloud.list(uri);
            if (files.isEmpty()) throw new IOException("empty");
            boolean saved = a.shelves.saved(key);
            List<Book> items = wrap(files, saved ? key : "", true);
            if (saved) restore(key, uri, items);
            String[] parts = items.get(0).folder.split(" / ", 3);
            String name = saved ? a.shelves.access.getString("title-" + key, "MEGA") : cut(parts.length > 1 ? parts[1] : items.get(0).title);
            a.main(
                () -> {
                  if (closed) return;
                  Root r = root(key);
                  if (r == null) roots.add(r = new Root(key, name));
                  r.passing = !saved;
                  r.link = uri;
                  r.books = items;
                  r.state = "";
                  r.old = false;
                  place(r);
                  session();
                  tell(true);
                  then.opened(r, null);
                });
          } catch (Throwable e) {
            a.main(
                () -> {
                  if (!closed) then.opened(null, Trouble.of(e));
                });
          }
        });
  }

  static String cut(String s) {
    return s.substring(0, Math.min(56, s.length()));
  }

  Root root(String key) {
    for (Root r : roots) if (r.key.equals(key)) return r;
    return null;
  }

  private void session() {
    List<Book> now = new ArrayList<>();
    for (Root r : roots) if (r.passing) now.addAll(r.books);
    a.together.session = now;
  }

  /** The link of a folder already kept was brought again: it takes the place of one that got lost. */
  private void restore(String key, String uri, List<Book> items) {
    try {
      a.shelves.link(key);
    } catch (IOException lost) {
      try {
        a.shelves.hold(key, a.shelves.access.getString("title-" + key, "Minhas HQs"), uri);
        write(key, items);
      } catch (Exception withoutVault) {
        // It opens now all the same.
      }
    }
  }

  private void write(String key, List<Book> items) {
    List<Cloud> files = new ArrayList<>();
    for (Book b : items) files.add(b.remote);
    a.shelves.keep(key, files);
  }

  /** Keeps a folder on the tablet, locked. */
  void keep(final Root r, final String name, final Told then) {
    now.execute(
        () -> {
          try {
            a.shelves.hold(r.key, name, r.link);
            write(r.key, r.books);
            a.main(
                () -> {
                  r.name = name;
                  r.passing = false;
                  for (Book b : r.books) b.shelf = r.key;
                  place(r);
                  session();
                  tell(true);
                  then.told(r, null);
                });
          } catch (Throwable e) {
            a.main(() -> then.told(r, "O Android não conseguiu proteger o link. A pasta fica aberta só até você sair."));
          }
        });
  }

  void rename(Root r, String name) {
    a.shelves.access.edit().putString("title-" + r.key, name).apply();
    r.name = name;
    place(r);
    tell(true);
  }

  void forget(Root r) {
    roots.remove(r);
    a.shelves.forget(r.key);
    a.shelves.access.edit().remove("box-" + r.key).remove("title-" + r.key).commit();
    session();
    tell(true);
  }

  // ---- The tablet's own files --------------------------------------------------------------------

  Set<String> sources() {
    TreeSet<String> paths = new TreeSet<>(a.p.getStringSet("roots", new HashSet<String>()));
    paths.add(a.own().getPath());
    return paths;
  }

  /** A file and where it goes: under the name of the folder that was chosen. */
  private Book local(File f, Set<String> sources) {
    Book b = new Book(f, null, false);
    String dir = f.getParent();
    if (dir == null) dir = "";
    if (dir.equals(a.own().getPath()) || dir.startsWith(a.own().getPath() + "/")) {
      b.where = TABLET;
      return b;
    }
    for (String s : sources)
      if (dir.equals(s) || dir.startsWith(s + "/")) {
        b.where = TABLET + " / " + new File(s).getName() + dir.substring(s.length()).replace("/", " / ");
        return b;
      }
    b.where = TABLET;
    return b;
  }

  /** Looks through the tablet's folders. What was found the last time shows meanwhile. */
  void scan() {
    final int mine = ++scan;
    a.work.execute(
        () -> {
          Set<String> seen = new HashSet<>(), sources = sources();
          Map<String, Book> found = new LinkedHashMap<>();
          boolean bad = false;
          for (String path : sources)
            try {
              File f = new File(path);
              if (!f.canRead()) bad = true;
              else walk(f, seen, found, 0, sources);
            } catch (IOException e) {
              bad = true;
            }
          final boolean missed = bad;
          a.shelves.keepLocal(found.values());
          a.together.changedLocal();
          final List<Book> here = new ArrayList<>(found.values());
          here.addAll(Saver.books(a));
          Book.sort(here);
          a.main(
              () -> {
                if (closed || mine != scan) return;
                String state = missed ? "Uma pasta está fora do alcance. Confira o cartão." : here.size() >= 6000 ? "Mostrando 6 mil HQs do tablet." : "";
                int before = tablet.books.size();
                Set<String> ids = new HashSet<>();
                for (Book b : tablet.books) ids.add(b.id);
                own(here);
                boolean same = before == here.size();
                for (Book b : here) same &= ids.contains(b.id);
                boolean word = !state.equals(tablet.state);
                tablet.state = state;
                all = null;
                known = null;
                if (!same || word) tell(!same);
              });
        });
  }

  private void walk(File dir, Set<String> seen, Map<String, Book> out, int depth, Set<String> sources) throws IOException {
    if (depth > 14 || seen.size() > 3000 || out.size() >= 6000 || closed) return;
    if (!seen.add(dir.getCanonicalPath())) return;
    File[] in = dir.listFiles();
    if (in == null) return;
    for (File f : in) {
      if (f.getName().startsWith(".") || f.getName().equals("Android") || !f.canRead()) continue;
      if (out.size() >= 6000) return;
      if (f.isDirectory()) {
        if (f.getCanonicalFile().equals(new File(dir.getCanonicalFile(), f.getName()))) walk(f, seen, out, depth + 1, sources);
      } else if (f.isFile() && ArchiveIndex.supported(f.getName())) {
        Book b = local(f, sources);
        out.put(b.id, b);
      }
    }
  }
}
