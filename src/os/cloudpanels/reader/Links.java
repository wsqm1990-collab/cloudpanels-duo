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

/** Bringing comics into the library: folders of MEGA, folders of the tablet, files, copies to keep. */
final class Links {
  static final String SOLVING = "O MEGA pediu uma verificação. O tablet está respondendo: pode levar um minuto.";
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
        ? String.format(new Locale("pt", "BR"), "%.1f GB", n / 1073741824.0)
        : n < ArchiveIndex.MB && n > 0 ? Math.max(1, n / 1024) + " KB" : Math.max(1, Math.round(n / (double) ArchiveIndex.MB)) + " MB";
  }

  // ---- Adding ---------------------------------------------------------------------------------

  void add() {
    Kit.Sheet s = k.sheet("Adicionar quadrinhos");
    s.say("Do MEGA, a HQ é lida direto da nuvem. Entre na sua conta e escolha a pasta, ou abra só uma pasta pelo link dela.");
    if (Mine.open()) s.go("Escolher uma pasta do meu MEGA", "cloud", Kit.MAIN, mine::choose);
    else s.go("Entrar no MEGA", "cloud", Kit.MAIN, mine::enter);
    s.go("Ler QR Code do celular", "camera", Kit.SECOND, this::camera);
    s.go("Colar link do MEGA", "link", Kit.SECOND, () -> paste("", ""));
    s.go("Link do MEGA em um arquivo TXT", "file", Kit.SECOND, this::text);
    if (Build.VERSION.SDK_INT < 30) s.go("Pasta do tablet ou do cartão", "folder", Kit.SECOND, this::browse);
    s.go("Escolher um arquivo", "upload", Kit.SECOND, () -> a.fileIntent(false));
    s.say("Formatos: CBZ, CBR, CBT, PDF, ZIP, RAR, TAR e imagens.");
    s.show();
  }

  void camera() {
    try {
      a.startActivityForResult(new Intent(a, QRScan.class), 92);
    } catch (RuntimeException e) {
      k.toast("A câmera não abriu. Use um link ou um TXT.");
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
      trouble("O QR não contém o link completo. Inclua a chave da pasta ou da revista.");
    }
  }

  private void trouble(String what) {
    Kit.Sheet s = k.sheet("Não deu para abrir");
    s.say(what);
    s.go("Tentar de outro jeito", null, Kit.MAIN, this::add);
    s.go("Testar a conexão com o MEGA", "wifi", Kit.SECOND, this::probe);
    s.show();
  }

  /** hint: something to say about what is already in the field. */
  void paste(String link, String hint) {
    Kit.Sheet s = k.sheet("Abrir link do MEGA").guarded();
    s.say("Cole o link completo. A chave aparece depois de # e serve para abrir a pasta ou o arquivo. Não digite sua senha aqui.");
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
            say.setText("Confira o link do MEGA com a chave. Use o link da pasta original ou do arquivo.");
            say.setVisibility(View.VISIBLE);
            s.fit();
            return;
          }
          field.setText("");
          s.close();
          fetch(uri);
        };
    k.enter(field, ok);
    s.stay("Abrir no tablet", null, Kit.MAIN, ok);
    s.show();
  }

  private void text() {
    Kit.Sheet s = k.sheet("Link em um TXT");
    s.say("Envie MEGA.txt por Bluetooth, ou deixe no cartão. O arquivo deve ter só o link completo em uma linha. Depois de guardar a pasta, apague o TXT para não deixar a chave exposta.");
    s.go(
        "Procurar MEGA.txt",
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
          trouble("MEGA.txt não foi encontrado. Confira o nome, ou use Escolher arquivo.");
        });
    s.go(
        "Escolher arquivo",
        "file",
        Kit.SECOND,
        () -> {
          try {
            a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), 90);
          } catch (RuntimeException e) {
            k.toast("O Android não abriu o seletor. Use Procurar MEGA.txt.");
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
            a.main(() -> paste(link, "Link encontrado no arquivo."));
          } catch (Exception e) {
            a.main(() -> trouble("Escolha um TXT de até 4 KB com um único link completo do MEGA."));
          }
        });
  }

  /** Opens the folder of a link, and then asks whether to keep it. */
  void fetch(String link) {
    final boolean[] left = {false};
    Kit.Sheet s = k.sheet("Abrindo o MEGA…");
    LinearLayout r = k.row();
    k.add(r, new ProgressBar(a), 42, 42);
    k.gap(r, 16);
    TextView say = k.text("Buscando nomes e pastas. As páginas vêm quando você escolher uma HQ.", 14.5f, Ink.MUTED);
    k.add(r, say, 0, -2, 1);
    k.gap(s.body, 8);
    k.put(s.body, r);
    k.gap(s.body, 8);
    s.go("Cancelar", null, Kit.SECOND, () -> {});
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
          else k.toast("Esta pasta já está guardada.");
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
    Kit.Sheet s = k.sheet("Guardar esta pasta?");
    s.say(n + (n == 1 ? " HQ encontrada." : " HQs encontradas.") + " Guardada, a pasta abre sozinha todo dia, e a lista aparece mesmo sem internet. O link fica trancado neste tablet.");
    EditText name = k.field("Nome da pasta", r.name);
    name.setSingleLine();
    k.put(s.body, name);
    Runnable ok =
        () -> {
          String t = name.getText().toString().trim();
          s.close();
          hold(r, t.isEmpty() ? "Minhas HQs" : Library.cut(t));
        };
    k.enter(name, ok);
    s.stay("Guardar no tablet", "lock", Kit.MAIN, ok);
    s.go("Só abrir agora", null, Kit.SECOND, () -> {});
    s.show();
  }

  private void hold(Library.Root r, String name) {
    if (a.lib.roots.size() > 18) {
      k.toast("Remova uma pasta antes de guardar outra.");
      return;
    }
    k.toast("Guardando com segurança…");
    a.lib.keep(r, name, (x, bad) -> k.toast(bad != null ? bad : "Pasta guardada."));
  }

  void probe() {
    k.toast("Testando…");
    new Thread("mega") {
      public void run() {
        String said = "A conexão com o MEGA está funcionando.";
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
    Kit.Sheet s = k.sheet("Pastas da biblioteca");
    LinearLayout c = s.body;
    String who = Account.email();
    way(s, c, "lock", "Conta do MEGA", who == null ? "Entrar com o e-mail e a senha, como no iPad" : who + (Account.over ? "   ·   entre de novo" : ""), mine::manage);
    for (Library.Root r : a.lib.roots) {
      int n = r.books.size();
      way(s, c, "cloud", r.name, (r.passing ? "Aberta só agora   ·   " : "") + n + (n == 1 ? " HQ" : " HQs") + (r.state.isEmpty() ? "" : "   ·   " + r.state), () -> manage(r));
    }
    Set<String> dirs = new TreeSet<>(a.p.getStringSet("roots", new HashSet<String>()));
    for (String d : dirs) way(s, c, "card", new File(d).getName(), d, () -> source(d));
    if (a.lib.roots.isEmpty() && dirs.isEmpty()) s.say("Nenhuma pasta ainda. Comece pelo MEGA ou pelo cartão.");
    k.gap(c, 6);
    s.go("Adicionar pasta ou HQ", "plus", Kit.MAIN, this::add);
    if (!a.lib.roots.isEmpty()) s.go("Testar a conexão com o MEGA", "wifi", Kit.SECOND, this::probe);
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
    s.say(r.mine() ? "As HQs originais ficam no seu MEGA. Aqui fica só a lista." : "As HQs originais ficam no MEGA. Aqui fica só a lista, e o link trancado.");
    if (r.mine() && !Mine.open()) s.go("Entrar de novo no MEGA", "lock", Kit.MAIN, mine::enter);
    s.go("Abrir", "folder", Kit.MAIN, () -> a.hall.into(r));
    s.go("Atualizar a lista", "sync", Kit.SECOND, () -> a.lib.look(r, (x, bad) -> k.toast(bad != null ? bad : "Lista atualizada: " + x.books.size() + " HQs.")));
    if (r.passing) s.go("Guardar no tablet", "lock", Kit.SECOND, () -> keep(r));
    else s.go("Renomear", "edit", Kit.SECOND, () -> k.ask("Nome da pasta", "Minhas HQs", r.name, "Salvar", v -> a.lib.rename(r, Library.cut(v))));
    s.go(
        r.passing ? "Fechar esta pasta" : "Esquecer esta pasta",
        "trash",
        Kit.DANGER,
        () -> {
          if (r.passing) {
            a.lib.drop(r);
            return;
          }
          k.confirm(
              "Esquecer a pasta?",
              "Remove a pasta, a lista e as capas guardadas neste tablet. As HQs salvas no cartão e a pasta no MEGA continuam como estão.",
              "Esquecer",
              Kit.DANGER,
              () -> {
                a.lib.forget(r);
                a.covers.clear();
                a.work.execute(a.stash::clear);
                k.toast("Pasta removida do tablet.");
              });
        });
    s.show();
  }

  private void source(String dir) {
    k.confirm(
        new File(dir).getName(),
        dir + "\n\nTirar esta pasta da biblioteca? Os arquivos e as páginas em que você parou continuam como estão.",
        "Tirar",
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
    Kit.Sheet s = k.sheet("Onde estão as HQs?");
    int n = 0;
    for (String path : roots) {
      boolean first = n++ == 0;
      way(s, s.body, first ? "tablet" : "card", first ? "Memória do tablet" : "Cartão ou USB", path, () -> pick(new File(path), new File(path)));
    }
    s.show();
  }

  /** A folder of the tablet. The card may be slow: it is looked through in the background. */
  private void pick(File folder, File base) {
    Kit.Sheet s = k.sheet(folder.equals(base) ? "Escolha a pasta" : folder.getName());
    s.go(
        "Usar esta pasta",
        "check",
        Kit.MAIN,
        () -> {
          Set<String> roots = new TreeSet<>(a.p.getStringSet("roots", new HashSet<String>()));
          roots.add(folder.getPath());
          a.p.edit().putStringSet("roots", roots).apply();
          a.lib.scan();
          a.hall.into(a.lib.tablet);
          k.toast("Buscando HQs…");
        });
    s.go("Voltar", "back", Kit.GHOST, () -> {
      if (folder.equals(base)) browse();
      else pick(folder.getParentFile(), base);
    });
    k.gap(s.body, 8);
    TextView say = s.say("Olhando a pasta…");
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
              say.setText(count + (count == 1 ? " HQ aqui." : " HQs aqui.") + " As pastas de dentro também entram.");
              if (dirs.size() <= 24) for (File f : dirs) way(s, s.body, "folder", f.getName(), null, () -> pick(f, base));
              else
                s.rows(dirs.size(), (i, old) -> {
                  LinearLayout l = k.pad(k.col(), 0, 6);
                  way(s, l, "folder", dirs.get(i).getName(), null, () -> pick(dirs.get(i), base));
                  return l;
                });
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
      k.toast("Já está tudo salvo no tablet.");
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
        "Salvar no tablet",
        (files.size() == 1 ? files.get(0).name : files.size() + " HQs")
            + "   ·   " + size(size) + "\n"
            + (room != null && room.card ? "Livres no cartão: " : "Livres no tablet: ") + size(free)
            + (fits ? "\n\nVocê pode continuar lendo, ou desligar a tela: o tablet segue salvando." : "\n\nNão cabe tudo. O que couber será salvo."),
        "Salvar",
        () -> {
          Saver.add(a, files);
          k.toast(files.size() == 1 ? "Salvando no tablet…" : "Salvando " + files.size() + " HQs no tablet…");
        });
  }

  /** What is being saved now. */
  void jobs() {
    Kit.Sheet s = k.sheet("Salvando no tablet");
    final TextView say = s.say("Olhando quanto cabe…");
    room(room -> say.setText(room == null ? "Sem lugar para salvar agora." : (room.card ? "Livres no cartão: " : "Livres no tablet: ") + size(room.free)));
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
              j.failed || !j.why.isEmpty() ? j.why : j.done == 0 ? "Na fila   ·   " + size(j.file.size()) : j.percent() + "% de " + size(j.file.size()),
              12.5f,
              j.failed ? Ink.WARM : Ink.MUTED));
      k.add(r, copy, 0, -2, 1);
      k.add(
          r,
          k.icon(
              "close",
              "Parar de salvar " + j.file.name,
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
    if (shown > 40) s.say("E mais " + (shown - 40) + " na fila.");
    k.gap(s.body, 6);
    k.setting(s.body, null, "Salvar só pelo Wi-Fi", null, k.flip("Salvar só pelo Wi-Fi", a.p.getBoolean("wifi", true), yes -> a.p.edit().putBoolean("wifi", yes).apply()));
    if (failed) s.go("Tentar de novo", "sync", Kit.MAIN, () -> Saver.again(a));
    s.show();
  }
}
