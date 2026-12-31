package os.cloudpanels.reader;

import android.content.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** Bringing comics into the library: folders of MEGA, folders of the tablet, files, copies to keep. */
final class Links {
  static final String SOLVING = T.s("MEGA asked for a check. The tablet is answering: it can take a minute.");
  private final Home a;
  private final Kit k;
  final Mine mine;

  Links(Home a) {
    this.a = a;
    k = a.k;
    mine = new Mine(a);
  }

  static String size(long n) {
    return n >= 1000L * ArchiveIndex.MB
        ? String.format(T.locale, "%.1f GB", n / 1073741824.0)
        : n < ArchiveIndex.MB && n > 0 ? Math.max(1, n / 1024) + " KB" : Math.max(1, Math.round(n / (double) ArchiveIndex.MB)) + " MB";
  }

  // ---- Adding ---------------------------------------------------------------------------------

  void add() {
    Kit.Sheet s = k.sheet(T.s("Add comics"));
    s.say(T.s("From MEGA, the comic is read straight from the cloud. Sign in to your account and choose the folder, or open just one folder by its link."));
    if (Mine.open()) s.go(T.s("Choose a folder from my MEGA"), "cloud", Kit.MAIN, mine::choose);
    else s.go(T.s("Sign in to MEGA"), "cloud", Kit.MAIN, mine::enter);
    s.go(T.s("Read a QR code from the phone"), "camera", Kit.SECOND, this::camera);
    s.go(T.s("Paste a MEGA link"), "link", Kit.SECOND, () -> paste("", ""));
    s.go(T.s("MEGA link in a TXT file"), "file", Kit.SECOND, this::text);
    if (Build.VERSION.SDK_INT < 30) s.go(T.s("Folder on the tablet or card"), "folder", Kit.SECOND, this::browse);
    s.go(T.s("Choose a file"), "upload", Kit.SECOND, () -> a.fileIntent(false));
    s.say(T.s("Formats: CBZ, CBR, CB7, CBT, PDF, ZIP, RAR, TAR and images."));
    s.show();
  }

  void camera() {
    try {
      a.startActivityForResult(new Intent(a, QRScan.class), 92);
    } catch (RuntimeException e) {
      k.toast(T.s("The camera did not open. Use a link or a TXT."));
    }
  }

  void scanned(Intent i) {
    if (i == null) return;
    String link = i.getStringExtra("link"), bad = i.getStringExtra("erro");
    if (link == null) {
      if (bad != null) trouble(bad);
      return;
    }
    try {
      fetch(Cloud.normalize(link));
    } catch (Exception e) {
      trouble(T.s("The QR code does not hold the full link. Include the key of the folder or of the comic."));
    }
  }

  private void trouble(String what) {
    Kit.Sheet s = k.sheet(T.s("Could not open it"));
    s.say(what);
    s.go(T.s("Try another way"), null, Kit.MAIN, this::add);
    s.go(T.s("Test the connection to MEGA"), "wifi", Kit.SECOND, this::probe);
    s.show();
  }

  /** hint: something to say about what is already in the field. */
  void paste(String link, String hint) {
    Kit.Sheet s = k.sheet(T.s("Open a MEGA link")).guarded();
    s.say(T.s("Paste the full link. The key comes after the # and opens the folder or the file. Do not type your password here."));
    EditText field = k.field("https://mega.nz/folder/…", link, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 400);
    field.setTypeface(k.regular);
    field.setSaveEnabled(false);
    k.put(s.body, field);
    TextView say = s.say(hint);
    say.setTextColor(Ink.WARM);
    say.setVisibility(hint.isEmpty() ? View.GONE : View.VISIBLE);
    Runnable ok =
        () -> {
          String uri;
          try {
            uri = Cloud.normalize(field.getText().toString());
          } catch (Exception e) {
            say.setText(T.s("Check the MEGA link with its key. Use the link of the original folder or file."));
            say.setVisibility(View.VISIBLE);
            s.fit();
            return;
          }
          field.setText("");
          s.close();
          fetch(uri);
        };
    k.enter(field, ok);
    s.stay(T.s("Open on the tablet"), null, Kit.MAIN, ok);
    s.show();
  }

  private void text() {
    Kit.Sheet s = k.sheet(T.s("Link in a TXT"));
    s.say(T.s("Send MEGA.txt by Bluetooth, or leave it on the card. The file must have only the full link on one line. After saving the folder, delete the TXT so the key is not left exposed."));
    s.go(
        T.s("Look for MEGA.txt"),
        "search",
        Kit.MAIN,
        () -> {
          for (String root : new String[] {Environment.getExternalStorageDirectory().getAbsolutePath(), "/storage/extSdCard", "/storage/sdcard1", "/mnt/extSdCard"})
            for (String dir : new String[] {"Bluetooth/", "bluetooth/", "Download/Bluetooth/", "Download/bluetooth/", "", "Download/", "CLOUDPANELS OS/"}) {
              File f = new File(root, dir + "MEGA.txt");
              if (f.isFile() && f.canRead()) {
                read(Uri.fromFile(f));
                return;
              }
            }
          trouble(T.s("MEGA.txt was not found. Check the name, or use Choose file."));
        });
    s.go(
        T.s("Choose file"),
        "file",
        Kit.SECOND,
        () -> {
          try {
            a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 90);
          } catch (RuntimeException e) {
            k.toast(T.s("Android did not open the chooser. Use Look for MEGA.txt."));
          }
        });
    s.show();
  }

  void read(final Uri uri) {
    a.work.execute(
        () -> {
          try {
            byte[] bytes = ArchiveIndex.read(a.getContentResolver().openInputStream(uri), 4096);
            String link = Cloud.normalize(new String(bytes, "UTF-8"));
            a.main(() -> paste(link, T.s("Link found in the file.")));
          } catch (Exception e) {
            a.main(() -> trouble(T.s("Choose a TXT of up to 4 KB with a single full MEGA link.")));
          }
        });
  }

  /** Opens the folder of a link, and then asks whether to keep it. */
  void fetch(String link) {
    final boolean[] left = {false};
    Kit.Sheet s = k.sheet(T.s("Opening MEGA…"));
    LinearLayout r = k.row();
    k.add(r, new ProgressBar(a), 42, 42);
    k.gap(r, 16);
    TextView say = k.text(T.s("Fetching names and folders. The pages come when you choose a comic."), 14.5f, Ink.MUTED);
    k.add(r, say, 0, -2, 1);
    k.gap(s.body, 8);
    k.put(s.body, r);
    k.gap(s.body, 8);
    s.go(T.s("Cancel"), null, Kit.SECOND, () -> {});
    s.onClose = () -> left[0] = true;
    s.show();
    watch(s, say);
    a.lib.open(
        link,
        (root, bad) -> {
          if (left[0]) {
            if (root != null && root.passing) {
              a.lib.drop(root);
            }
            return;
          }
          s.onClose = null;
          s.close();
          if (bad != null) {
            trouble(bad);
            return;
          }
          a.hall.into(root);
          if (root.passing && root.mine()) hold(root, root.name);
          else if (root.passing) keep(root);
          else k.toast(T.s("This folder is already saved."));
        });
  }

  /** While waiting, whether it is for the sum that MEGA asks for now and then. */
  private void watch(Kit.Sheet s, TextView say) {
    if (!s.on()) return;
    if (Cloud.solving) say.setText(SOLVING);
    say.postDelayed(() -> watch(s, say), 700);
  }

  void keep(Library.Root r) {
    int n = r.books.size();
    Kit.Sheet s = k.sheet(T.s("Save this folder?"));
    s.say(T.s("{0} Once saved, the folder opens by itself every day, and the list shows up even without internet. The link stays locked on this tablet.", n + (n == 1 ? T.s(" comic found.") : T.s(" comics found."))));
    EditText name = k.field(T.s("Folder name"), r.name);
    name.setSingleLine();
    k.put(s.body, name);
    Runnable ok =
        () -> {
          String t = name.getText().toString().trim();
          s.close();
          hold(r, t.isEmpty() ? T.s("My comics") : Library.cut(t));
        };
    k.enter(name, ok);
    s.stay(T.s("Save on the tablet~2"), "lock", Kit.MAIN, ok);
    s.go(T.s("Open just this once"), null, Kit.SECOND, () -> {});
    s.show();
  }

  private void hold(Library.Root r, String name) {
    if (a.lib.roots.size() > 18) {
      k.toast(T.s("Remove a folder before saving another."));
      return;
    }
    k.toast(T.s("Saving safely…"));
    a.lib.keep(r, name, (x, bad) -> k.toast(bad != null ? bad : T.s("Folder saved.")));
  }

  void probe() {
    k.toast(T.s("Testing…"));
    new Thread("mega") {
      public void run() {
        String said = T.s("The connection to MEGA is working.");
        try {
          Cloud.probe();
        } catch (Throwable e) {
          said = Trouble.of(e);
        }
        final String s = said;
        a.main(() -> k.toast(s));
      }
    }.start();
  }

  // ---- The folders kept ------------------------------------------------------------------------

  void folders() {
    Kit.Sheet s = k.sheet(T.s("Library folders"));
    LinearLayout c = s.body;
    String who = Account.email();
    way(s, c, "lock", T.s("MEGA account"), who == null ? T.s("Sign in with your email and password, as on the iPad") : who + (Account.over ? T.s("   ·   sign in again") : ""), mine::manage);
    for (Library.Root r : a.lib.roots) {
      int n = r.books.size();
      way(s, c, "cloud", r.name, (r.passing ? T.s("Open just this once   ·   ") : "") + n + (n == 1 ? T.s(" comic~2") : T.s(" comics~2")) + (r.state.isEmpty() ? "" : "   ·   " + r.state), () -> manage(r));
    }
    Set<String> dirs = new TreeSet<>(a.p.getStringSet("roots", new HashSet<String>()));
    for (String d : dirs) way(s, c, "card", new File(d).getName(), d, () -> source(d));
    if (a.lib.roots.isEmpty() && dirs.isEmpty()) s.say(T.s("No folders yet. Start with MEGA or with the card."));
    k.gap(c, 6);
    s.go(T.s("Add a folder or a comic"), "plus", Kit.MAIN, this::add);
    if (!a.lib.roots.isEmpty()) s.go(T.s("Test the connection to MEGA"), "wifi", Kit.SECOND, this::probe);
    s.show();
  }

  private void way(Kit.Sheet s, LinearLayout c, String icon, String name, String about, Runnable r) {
    k.line(
        c,
        icon,
        name,
        about,
        () -> {
          s.close();
          r.run();
        });
  }

  private void manage(Library.Root r) {
    Kit.Sheet s = k.sheet(r.name);
    s.say(r.mine() ? T.s("The original comics stay in your MEGA. Only the list is kept here.") : T.s("The original comics stay in MEGA. Only the list is kept here, and the link, locked."));
    if (r.mine() && !Mine.open()) s.go(T.s("Sign in to MEGA again"), "lock", Kit.MAIN, mine::enter);
    s.go(T.s("Open"), "folder", Kit.MAIN, () -> a.hall.into(r));
    s.go(T.s("Update the list"), "sync", Kit.SECOND, () -> a.lib.look(r, (x, bad) -> k.toast(bad != null ? bad : T.s("List updated: {0} comics.", x.books.size()))));
    if (r.passing) s.go(T.s("Save on the tablet~2"), "lock", Kit.SECOND, () -> keep(r));
    else s.go(T.s("Rename~2"), "edit", Kit.SECOND, () -> k.ask(T.s("Folder name"), T.s("My comics"), r.name, T.s("Save"), v -> a.lib.rename(r, Library.cut(v))));
    s.go(
        r.passing ? T.s("Close this folder") : T.s("Forget this folder"),
        "trash",
        Kit.DANGER,
        () -> {
          if (r.passing) {
            a.lib.drop(r);
            return;
          }
          k.confirm(
              T.s("Forget the folder?"),
              T.s("It removes the folder, the list and the covers kept on this tablet. The comics saved on the card and the folder in MEGA stay as they are."),
              T.s("Forget"),
              Kit.DANGER,
              () -> {
                a.lib.forget(r);
                a.covers.clear();
                a.work.execute(a.stash::clear);
                k.toast(T.s("Folder removed from the tablet."));
              });
        });
    s.show();
  }

  private void source(String dir) {
    k.confirm(
        new File(dir).getName(),
        T.s("{0}\n\nRemove this folder from the library? The files and the pages where you stopped stay as they are.", dir),
        T.s("Remove"),
        () -> {
          Set<String> roots = new TreeSet<>(a.p.getStringSet("roots", new HashSet<String>()));
          roots.remove(dir);
          a.p.edit().putStringSet("roots", roots).apply();
          a.lib.scan();
        });
  }

  // ---- The tablet's folders ---------------------------------------------------------------------

  void browse() {
    if (Build.VERSION.SDK_INT >= 30) {
      a.fileIntent(false);
      return;
    }
    if (Build.VERSION.SDK_INT >= 23 && Home.Permissions.ask(a)) return;
    LinkedHashSet<String> roots = new LinkedHashSet<>();
    roots.add(Environment.getExternalStorageDirectory().getAbsolutePath());
    for (String path : new String[] {"/storage/extSdCard", "/mnt/extSdCard", "/storage/sdcard1", "/mnt/sdcard/external_sd", "/storage/usbcard1", "/mnt/usbhost1"}) {
      File d = new File(path);
      if (d.isDirectory() && d.canRead()) roots.add(path);
    }
    File[] mount = new File("/storage").listFiles();
    if (mount != null) for (File f : mount) if (f.isDirectory() && f.canRead() && f.getName().matches("[a-fA-F0-9]{4}-[a-fA-F0-9]{4}")) roots.add(f.getPath());
    Kit.Sheet s = k.sheet(T.s("Where are the comics?"));
    int n = 0;
    for (String path : roots) {
      boolean first = n++ == 0;
      way(s, s.body, first ? "tablet" : "card", first ? T.s("Tablet memory") : T.s("Card or USB"), path, () -> pick(new File(path), new File(path)));
    }
    s.show();
  }

  /** A folder of the tablet. The card may be slow: it is looked through in the background. */
  private void pick(File folder, File base) {
    Kit.Sheet s = k.sheet(folder.equals(base) ? T.s("Choose the folder") : folder.getName());
    s.go(
        T.s("Use this folder"),
        "check",
        Kit.MAIN,
        () -> {
          Set<String> roots = new TreeSet<>(a.p.getStringSet("roots", new HashSet<String>()));
          roots.add(folder.getPath());
          a.p.edit().putStringSet("roots", roots).apply();
          a.lib.scan();
          a.hall.into(a.lib.tablet);
          k.toast(T.s("Looking for comics…"));
        });
    s.go(T.s("Back"), "back", Kit.GHOST, () -> {
      if (folder.equals(base)) browse();
      else pick(folder.getParentFile(), base);
    });
    k.gap(s.body, 8);
    TextView say = s.say(T.s("Looking at the folder…"));
    s.show();
    new Thread("pasta") {
      public void run() {
        final List<File> dirs = new ArrayList<>();
        int n = 0;
        File[] in = folder.listFiles();
        if (in != null)
          for (File f : in) {
            if (f.getName().startsWith(".")) continue;
            // A comic says it is one by its name: the card is only asked about the others.
            if (ArchiveIndex.supported(f.getName())) n++;
            else if (f.isDirectory() && f.canRead()) dirs.add(f);
          }
        Collections.sort(dirs, (x, y) -> ArchiveIndex.order(x.getName(), y.getName()));
        final int count = n;
        a.main(
            () -> {
              if (!s.on()) return;
              say.setText(T.s("{0} The folders inside go in too.", count + (count == 1 ? T.s(" comic here.") : T.s(" comics here."))));
              if (dirs.size() <= 24) for (File f : dirs) way(s, s.body, "folder", f.getName(), null, () -> pick(f, base));
              else
                s.rows(dirs.size(), (i, old) -> k.line(old, "folder", dirs.get(i).getName(), null, () -> {
                  s.close();
                  pick(dirs.get(i), base);
                }));
              s.fit();
            });
      }
    }.start();
  }

  // ---- Copies to read without internet ------------------------------------------------------------

  void save(List<Book> all) {
    ArrayList<Cloud> files = new ArrayList<>();
    long size = 0;
    for (Book b : all)
      if (b.remote != null && Saver.saved(a, b.remote.node) == null) {
        files.add(b.remote);
        size += b.remote.size();
      }
    if (files.isEmpty()) {
      k.toast(T.s("Everything is already saved on the tablet."));
      return;
    }
    final long sum = size;
    room(room -> save(files, sum, room));
  }

  private interface Told {
    void told(Saver.Room room);
  }

  /** The first time that a large card is asked how much is free, it may take some seconds to say. */
  private void room(Told then) {
    new Thread("cartão") {
      public void run() {
        final Saver.Room room = Saver.room(a, 0);
        a.main(() -> then.told(room));
      }
    }.start();
  }

  private void save(ArrayList<Cloud> files, long size, Saver.Room room) {
    long free = room == null ? 0 : room.free;
    boolean fits = free > size + 60L * ArchiveIndex.MB;
    k.confirm(
        T.s("Save on the tablet"),
        (files.size() == 1 ? files.get(0).name : T.s("{0} comics", files.size()))
            + "   ·   " + size(size) + "\n"
            + (room != null && room.card ? T.s("Free on the card: ") : T.s("Free on the tablet: ")) + size(free)
            + (fits ? T.s("\n\nYou can keep reading, or turn the screen off: the tablet goes on saving.") : T.s("\n\nNot everything fits. What fits will be saved.")),
        T.s("Save"),
        () -> {
          Saver.add(a, files);
          k.toast(files.size() == 1 ? T.s("Saving on the tablet…") : T.s("Saving {0} comics on the tablet…", files.size()));
        });
  }

  /** What is being saved now. */
  void jobs() {
    Kit.Sheet s = k.sheet(T.s("Saving on the tablet"));
    final TextView say = s.say(T.s("Checking how much fits…"));
    room(room -> say.setText(room == null ? T.s("No room to save now.") : (room.card ? T.s("Free on the card: ") : T.s("Free on the tablet: ")) + size(room.free)));
    boolean failed = false;
    int shown = 0;
    for (Saver.Job j : Saver.jobs(a)) {
      failed |= j.failed;
      if (++shown > 40) continue;
      LinearLayout r = k.row(), copy = k.col();
      k.put(copy, k.one(k.strong(j.file.name, 14.5f, Ink.TEXT)));
      k.gap(copy, 3);
      k.put(
          copy,
          k.text(
              j.failed || !j.why.isEmpty() ? j.why : j.done == 0 ? T.s("In the queue   ·   {0}", size(j.file.size())) : T.s("{0}% of {1}", j.percent(), size(j.file.size())),
              12.5f,
              j.failed ? Ink.WARM : Ink.MUTED));
      k.add(r, copy, 0, -2, 1);
      k.add(
          r,
          k.icon(
              "close",
              T.s("Stop saving {0}", j.file.name),
              20,
              Ink.MUTED,
              0,
              () -> {
                Saver.cancel(a, j.file.node);
                s.close();
                jobs();
              }),
          46,
          46);
      k.put(s.body, r);
      k.gap(s.body, 5);
    }
    if (shown > 40) s.say(T.s("And {0} more in the queue.", shown - 40));
    k.gap(s.body, 6);
    k.setting(s.body, null, T.s("Save only over Wi-Fi"), null, k.flip(T.s("Save only over Wi-Fi"), a.p.getBoolean("wifi", true), yes -> a.p.edit().putBoolean("wifi", yes).apply()));
    if (failed) s.go(T.s("Try again"), "sync", Kit.MAIN, () -> Saver.again(a));
    s.show();
  }
}
