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

  /**
   * Everything there is as one list, put together away from the main thread and never changed after: with thousands of
   * comics, each time that all of them are gone through there costs the screen a while without answering.
   */
  static final class Stock {
    /** In order of name. A comic of MEGA that was saved here shows once. */
    final List<Book> all = new ArrayList<>();
    /** Nothing but the sample. */
    final boolean empty;
    private final Map<String, Book> ids = new HashMap<>(), nodes = new HashMap<>();
    private Map<Long, Book> names;

    /** from: the comics of each place, and then the ones of the tablet. Each of them is in order already. */
    Stock(List<List<Book>> from) {
      boolean none = true;
      for (List<Book> l : from)
        for (Book b : l)
          if (!ids.containsKey(b.id)) {
            ids.put(b.id, b);
            all.add(b);
            none &= b.sample;
          }
      empty = none;
      if (from.size() > 2 || from.size() == 2 && !from.get(1).isEmpty()) Book.sort(all);
      for (int i = 0; i < all.size(); i++) {
        Book b = all.get(i);
        b.order = i;
        if (b.node() != null) nodes.put(b.node(), b);
      }
    }

    Book get(String id) {
      return ids.get(id);
    }

    /** Where it is in the list, or below zero. */
    int place(String id) {
      Book b = ids.get(id);
      if (b == null) return -1;
      int i = b.order; // Of the last list that was made, which may be a newer one.
      return i < all.size() && all.get(i) == b ? i : all.indexOf(b);
    }

    private static long name(String name, long size) {
      return (long) name.hashCode() << 32 ^ size;
    }

    /** By how the lists of the iPad know it: the file in MEGA, or its name and size. */
    synchronized Book find(Orders.Part x) {
      if (!x.missing.isEmpty()) return null;
      Book b = x.key.startsWith("mega:") ? nodes.get(x.key.substring(5)) : ids.get(x.key);
      if (b != null) return b;
      if (names == null) {
        names = new HashMap<>();
        for (Book y : all) if (y.remote != null) names.put(name(y.remote.name, y.remote.size()), y);
      }
      b = names.get(name(x.name, x.size));
      return b != null && b.remote.name.equals(x.name) && b.remote.size() == x.size ? b : null;
    }

    /** The one that comes after it in its folder. */
    Book after(String id) {
      int i = place(id);
      if (i < 0) return null;
      String w = all.get(i).where;
      while (w != null && ++i < all.size()) {
        String x = all.get(i).where;
        if (x != null && (x == w || x.equals(w))) return all.get(i);
      }
      return null;
    }
  }

  final Home a;
  final List<Root> roots = new ArrayList<>();
  final Root tablet = new Root("", TABLET);
  Heard heard;
  /** What was kept from the last time is in place. */
  boolean loaded;
  private boolean brought;
  private final ExecutorService line = Executors.newSingleThreadExecutor(), now = Executors.newSingleThreadExecutor(), sums = Executors.newSingleThreadExecutor();
  private final List<Runnable> waiting = new ArrayList<>();
  private volatile Stock stock = new Stock(new ArrayList<List<Book>>());
  private int scan;
  private volatile int turn;
  private volatile boolean closed;

  Library(Home a) {
    this.a = a;
  }

  void close() {
    closed = true;
    line.shutdownNow();
    now.shutdownNow();
    sums.shutdownNow();
  }

  /** Only what is said about them. */
  private void tell() {
    if (heard != null) heard.changed(false);
  }

  /** The comics changed: the list is put together in the background, and shows when it is ready. then: after that. */
  private void restock(Runnable then) {
    final int mine = ++turn;
    if (then != null) waiting.add(then);
    final List<List<Book>> from = new ArrayList<>();
    for (Root r : roots) from.add(r.books);
    from.add(tablet.books);
    sums.execute(
        () -> {
          if (mine != turn) return;
          polite();
          final Stock s = new Stock(from);
          a.main(
              () -> {
                if (closed || mine != turn) return;
                stock = s;
                loaded |= brought;
                List<Runnable> now = new ArrayList<>(waiting);
                waiting.clear();
                if (heard != null) heard.changed(true);
                for (Runnable r : now) r.run();
              });
        });
  }

  /** A long job in the background, which gives way to whoever is touching the screen. */
  static void polite() {
    android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT + 5);
  }

  // ---- What there is -------------------------------------------------------------------------

  Stock stock() {
    return stock;
  }

  /** Everything, in order of name. */
  List<Book> all() {
    return stock.all;
  }

  boolean empty() {
    return stock.empty;
  }

  Book get(String id) {
    return stock.get(id);
  }

  /** The places comics come from that have any. */
  List<Root> used() {
    List<Root> u = new ArrayList<>(roots);
    if (!tablet.books.isEmpty()) u.add(tablet);
    return u;
  }

  /** The part of the path that all the comics of a folder of MEGA share. */
  private static String shared(List<Book> books) {
    if (books.isEmpty()) return "MEGA";
    String[] parts = books.get(0).folder.split(" / ", 3);
    if (parts.length < 2) return "MEGA";
    String s = "MEGA / " + parts[1], deep = s + " / ";
    for (Book b : books) if (!b.folder.equals(s) && !b.folder.startsWith(deep)) return "MEGA";
    return s;
  }

  /** Not on the main thread. */
  private static void place(List<Book> books, String name, boolean mega) {
    String cut = mega ? shared(books) : "", deep = cut + " / ";
    Map<String, String> same = new HashMap<>();
    for (Book b : books) {
      String key = mega ? b.folder : b.sample ? TABLET : b.node != null ? TABLET + " / Salvas do MEGA" : b.where != null ? b.where : TABLET, w = same.get(key);
      if (w == null) same.put(key, w = !mega ? key : key.startsWith(deep) ? name + key.substring(cut.length()) : name);
      b.where = w;
    }
  }

  // ---- Bringing it --------------------------------------------------------------------------

  /** Everything as it was last seen. first: the folder to ask MEGA about before the others. */
  void load(final Runnable then) {
    line.execute(
        () -> {
          polite();
          Account.email(); // Opens the vault here, and not on the main thread.
          List<Root> kept = new ArrayList<>();
          for (String key : a.shelves.keys()) {
            Root r = new Root(key, a.shelves.access.getString("title-" + key, "MEGA"));
            List<Cloud> files = a.shelves.kept(key);
            if (files != null) r.books = wrap(files, key, false);
            r.old = true;
            place(r.books, r.name, true);
            kept.add(r);
          }
          List<Book> here = new ArrayList<>();
          Set<String> sources = sources();
          for (Map.Entry<String, Long> f : a.shelves.keptLocal().entrySet()) here.add(local(new File(f.getKey()), sources).sized(f.getValue()));
          here.addAll(Saver.books(a));
          Book.sort(here);
          place(here, TABLET, false);
          a.main(
              () -> {
                if (closed) return;
                for (Root r : roots) if (r.passing) kept.add(r);
                roots.clear();
                roots.addAll(kept);
                own(here);
                brought = true;
                restock(
                    () -> {
                      if (then != null) then.run();
                      scan();
                      fresh();
                    });
              });
        });
  }

  private void own(List<Book> here) {
    if (!a.p.getBoolean("hide", false) || here.isEmpty() && roots.isEmpty()) here.add(0, a.sample);
    a.sample.where = TABLET;
    tablet.books = here;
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
    tell();
    final List<Book> before = r.books;
    final String name = r.name, shelf = r.passing ? "" : r.key;
    line.execute(
        () -> {
          try {
            polite();
            String uri = r.link != null ? r.link : a.shelves.link(r.key);
            Meter.begin(Meter.LIST);
            List<Cloud> files = Cloud.list(uri);
            Meter.end(Meter.LIST);
            if (files.isEmpty()) throw new IOException("empty");
            final List<Book> items = wrap(files, shelf, true);
            final boolean same = same(before, items);
            if (!same) place(items, name, true);
            if (same) a.shelves.seen(shelf);
            else if (!shelf.isEmpty()) write(shelf, items);
            a.main(
                () -> {
                  if (closed) return;
                  r.state = "";
                  r.link = uri;
                  if (same || !roots.contains(r)) {
                    tell();
                    if (told != null) told.told(r, null);
                    return;
                  }
                  r.books = items;
                  if (!name.equals(r.name)) sums.execute(() -> place(items, r.name, true));
                  restock(told == null ? null : () -> told.told(r, null));
                });
          } catch (Throwable e) {
            Meter.drop(Meter.LIST);
            a.main(
                () -> {
                  if (closed) return;
                  r.old = Trouble.passes(e);
                  r.state =
                      Trouble.passes(e) && !r.books.isEmpty()
                          ? "Sem internet · lista de " + new SimpleDateFormat("dd/MM HH:mm", Locale.US).format(new Date(a.shelves.fresh(r.key)))
                          : Trouble.of(e);
                  tell();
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
            polite();
            final String uri = Cloud.known(link), key = Book.hash(uri);
            List<Cloud> files = Cloud.list(uri);
            if (files.isEmpty()) throw new IOException("empty");
            boolean saved = a.shelves.saved(key);
            List<Book> items = wrap(files, saved ? key : "", true);
            if (saved) restore(key, uri, items);
            String[] parts = items.get(0).folder.split(" / ", 3);
            String name = saved ? a.shelves.access.getString("title-" + key, "MEGA") : cut(parts.length > 1 ? parts[1] : items.get(0).title);
            place(items, name, true);
            a.main(
                () -> {
                  if (closed) return;
                  Root r = root(key);
                  if (r == null) roots.add(r = new Root(key, name));
                  final Root here = r;
                  r.name = name;
                  r.passing = !saved;
                  r.link = uri;
                  r.books = items;
                  r.state = "";
                  r.old = false;
                  session();
                  restock(() -> then.opened(here, null));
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
            final List<Book> books = r.books;
            a.shelves.hold(r.key, name, r.link);
            write(r.key, books);
            for (Book b : books) b.shelf = r.key;
            place(books, name, true);
            a.facts.moved();
            a.main(
                () -> {
                  r.name = name;
                  r.passing = false;
                  session();
                  restock(() -> then.told(r, null));
                });
          } catch (Throwable e) {
            a.main(() -> then.told(r, "O Android não conseguiu proteger o link. A pasta fica aberta só até você sair."));
          }
        });
  }

  void rename(Root r, String name) {
    a.shelves.access.edit().putString("title-" + r.key, name).apply();
    r.name = name;
    final List<Book> books = r.books;
    sums.execute(
        () -> {
          place(books, name, true);
          a.facts.moved();
        });
    restock(null);
  }

  /** One opened only for now is closed. */
  void drop(Root r) {
    roots.remove(r);
    session();
    restock(null);
  }

  void forget(Root r) {
    roots.remove(r);
    a.shelves.forget(r.key);
    sums.execute(() -> a.shelves.access.edit().remove("box-" + r.key).remove("title-" + r.key).remove("visto-" + r.key).commit());
    session();
    restock(null);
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
    final List<Book> before = tablet.books;
    a.work.execute(
        () -> {
          polite();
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
          place(here, TABLET, false);
          Map<String, File> old = new HashMap<>();
          for (Book b : before) if (!b.sample) old.put(b.id, b.local);
          boolean each = old.size() == here.size();
          for (Book b : here) each = each && b.local.equals(old.get(b.id));
          final boolean same = each;
          a.main(
              () -> {
                if (closed || mine != scan) return;
                String state = missed ? "Uma pasta está fora do alcance. Confira o cartão." : here.size() >= 6000 ? "Mostrando 6 mil HQs do tablet." : "";
                boolean word = !state.equals(tablet.state);
                tablet.state = state;
                boolean has = !tablet.books.isEmpty() && tablet.books.get(0).sample, wants = !a.p.getBoolean("hide", false) || here.isEmpty() && roots.isEmpty();
                if (same && has == wants && tablet.books == before) {
                  if (word) tell();
                  return;
                }
                own(here);
                restock(null);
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
