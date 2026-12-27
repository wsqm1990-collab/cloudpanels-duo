package os.cloudpanels.reader;

import static os.cloudpanels.reader.Home.*;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** The folders opened from MEGA: getting to one, and walking through it. */
final class MegaDesk {
  final Home a;
  final SharedPreferences prefs;
  static final int ORANGE = 0xffffb286;
  ArrayList<Book> books = new ArrayList<>();
  String path = "MEGA", root = "MEGA", search = "", current = "", label = "Minhas HQs", state = "";
  volatile int token = 0;
  boolean listing, loading;
  /** The list on the screen is the one kept from another day: MEGA was not asked yet. */
  private boolean old;
  LinearLayout body;
  volatile boolean killed;
  ListView listView;
  TextView stateView;
  /** Where the list was in each folder, to come back to. */
  private final Map<String, int[]> spots = new HashMap<>();
  private final ExecutorService line = Executors.newSingleThreadExecutor();

  MegaDesk(Home home) {
    a = home;
    prefs = a.getSharedPreferences("shelves", Context.MODE_PRIVATE);
  }

  void enter() {
    a.dismiss();
    String recent = prefs.getString("recent", "");
    if (a.shelves.saved(recent)) open(recent, null);
    else landing("");
  }

  void close() {
    killed = true;
    token++;
    line.shutdown();
    books = new ArrayList<>();
    a.together.session = new ArrayList<>();
    a.link = null;
  }

  void local() {
    local(0);
  }

  void local(int filter) {
    a.dismiss();
    close();
    a.desk = null;
    a.tab = 0;
    a.filter = filter;
    a.query = a.where = a.list = "";
    a.refresh();
  }

  void back() {
    if (loading) {
      token++;
      loading = false;
      if (books.isEmpty()) landing("");
      else show();
      return;
    }
    if (listing) {
      if (!search.isEmpty()) {
        search = "";
        show();
        return;
      }
      if (!path.equals(root)) {
        up();
        return;
      }
    }
    // One step back from the first list, or from the list of accesses: the big buttons.
    close();
    a.desk = null;
    a.finish();
  }

  void up() {
    keepSpot();
    search = "";
    int ix = path.lastIndexOf(" / ");
    if (ix >= 0 && !path.equals(root)) {
      path = path.substring(0, ix);
      show();
    } else landing("");
  }

  private void keepSpot() {
    if (listView == null || !search.isEmpty() || listView.getChildCount() == 0) return;
    spots.put(path, new int[] {listView.getFirstVisiblePosition(), listView.getChildAt(0).getTop()});
  }

  void shell(boolean scroll) {
    a.dismiss();
    LinearLayout all = a.stack();
    all.setBackgroundColor(BG);
    LinearLayout bar = a.row();
    a.pad(bar, 14, 10);
    TextView back = a.button("‹", false, this::back);
    back.setTextSize(26);
    back.setContentDescription("Voltar");
    a.pad(back, 4, 0);
    a.add(bar, back, 44, 44, 0);
    a.space(bar, 12);
    a.add(bar, a.brand(a.width() < 475), 0, -2, 1);
    if (!loading && a.width() > 420)
      a.add(bar, a.button("No tablet", false, this::local), -2, 46, 0);
    a.put(all, bar);
    body = a.stack();
    a.pad(body, a.width() < 420 ? 15 : 24, 6);
    if (scroll) {
      ScrollView sv = new ScrollView(a);
      sv.addView(body);
      a.add(all, sv, -1, 0, 1);
    } else a.add(all, body, -1, 0, 1);
    a.setContentView(all);
  }

  void label(String text) {
    a.space(body, 12);
    a.put(body, a.tx(text, a.width() < 400 ? 24 : 29, INK, true));
  }

  void landing(String note) {
    keepSpot();
    loading = false;
    listing = false;
    listView = null;
    stateView = null;
    shell(true);
    label("Biblioteca MEGA");
    a.desc(body, "Leia suas HQs direto no tablet. Os originais ficam no MEGA.");
    if (note.length() > 0) {
      a.space(body, 6);
      TextView alert = a.tx(note, 15, ORANGE, true);
      a.pad(alert, 12, 12);
      alert.setBackground(a.shape(PANEL, 12, LINE));
      a.put(body, alert);
    }
    if (!books.isEmpty()) a.btn(body, "Voltar a " + label, true, this::show);
    ArrayList<String> keys = a.shelves.keys();
    if (!keys.isEmpty()) {
      a.heading(body, "Suas pastas");
      for (String k : keys) {
        LinearLayout r = a.row();
        a.add(
            r,
            a.button(prefs.getString("title-" + k, "Biblioteca"), false, () -> open(k, null)),
            0,
            54,
            1);
        a.space(r, 7);
        TextView more = a.button("•••", false, () -> manage(k));
        more.setContentDescription("Opções da pasta");
        a.add(r, more, 59, 54, 0);
        a.put(body, r);
        a.space(body, 6);
      }
    }
    int saved = Saver.copies(a).size();
    a.heading(body, "Neste tablet");
    a.btn(body, "HQs salvas no tablet" + (saved > 0 ? "   ·   " + saved : ""), false, () -> local(saved > 0 ? 6 : 0));
    a.btn(body, "Ler junto com o iPad   ·   " + (a.together.on() ? "Ligado" : "Ligar"), false, a::account);
    a.heading(body, keys.isEmpty() ? "Abra sua primeira pasta" : "Adicionar outra pasta ou HQ");
    LinearLayout panel = a.stack();
    panel.setBackground(a.shape(PANEL, 18, LINE));
    a.pad(panel, 17, 13);
    a.put(body, panel);
    a.desc(
        panel,
        "No celular, copie o link da pasta no MEGA e abra o arquivo CloudPanels_QR. Ele faz um QR Code"
            + " para você mostrar à câmera do tablet. Não precisa de senha.");
    a.btn(
        panel,
        "Ler QR Code do celular",
        true,
        () -> {
          try {
            a.startActivityForResult(new Intent(a, QRScan.class), 92);
          } catch (Exception e) {
            landing("A câmera não abriu. Use um link ou um TXT recebido por Bluetooth.");
          }
        });
    a.btn(panel, "Colar link do MEGA", false, () -> input(""));
    a.btn(panel, "Importar link de um TXT", false, this::importOptions);
    a.space(body, 14);
    a.btn(body, "Testar conexão com o MEGA", false, this::diagnostic);
    a.desc(
        body,
        "Guarde o link em particular: quem tem o link completo pode abrir a pasta. O tablet guarda o"
            + " seu trancado.");
    a.space(body, 16);
  }

  void input(String initial) {
    LinearLayout box = a.stack();
    a.desc(
        box,
        "Cole o link completo. A chave aparece depois de # e serve para abrir a pasta ou o"
            + " arquivo.");
    EditText field = a.field("https://mega.nz/folder/…", initial);
    field.setInputType(
        InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_VARIATION_PASSWORD
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
    field.setSaveEnabled(false);
    a.put(box, field);
    TextView hint = a.tx("", 14, ORANGE, false);
    a.put(box, hint);
    Runnable ok =
        () -> {
          String uri;
          try {
            uri = Cloud.normalize(field.getText().toString());
          } catch (Exception ex) {
            hint.setText(
                "Confira o link do MEGA com a chave. Use o link da pasta original ou do arquivo.");
            return;
          }
          field.setText("");
          a.dismiss();
          fetch(uri);
        };
    field.setOnEditorActionListener(
        (v, i, e) -> {
          ok.run();
          return true;
        });
    a.btn(box, "Abrir no tablet", true, ok);
    a.desc(box, "Você pode salvar o acesso depois de conferir as HQs. Não digite sua senha aqui.");
    a.dialog("Abrir link do MEGA", box);
    a.sheet.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  }

  void importOptions() {
    LinearLayout v = a.stack();
    a.desc(
        v,
        "Envie MEGA.txt por Bluetooth. O arquivo deve ter só o link completo em uma linha. Também é"
            + " possível escolher um TXT no cartão.");
    a.btn(
        v,
        "Procurar MEGA.txt",
        true,
        () -> {
          a.dismiss();
          for (String root :
              new String[] {
                Environment.getExternalStorageDirectory().getAbsolutePath(),
                "/storage/extSdCard",
                "/storage/sdcard1",
                "/mnt/extSdCard"
              })
            for (String file :
                new String[] {
                  "Bluetooth/MEGA.txt",
                  "bluetooth/MEGA.txt",
                  "Download/Bluetooth/MEGA.txt",
                  "Download/bluetooth/MEGA.txt",
                  "MEGA.txt",
                  "Download/MEGA.txt",
                  "CLOUDPANELS OS/MEGA.txt"
                }) {
              File f = new File(root, file);
              if (f.isFile() && f.canRead()) {
                importLink(Uri.fromFile(f));
                return;
              }
            }
          landing("MEGA.txt não foi encontrado. Confira o nome ou use Escolher arquivo.");
        });
    a.btn(
        v,
        "Escolher arquivo",
        false,
        () -> {
          a.dismiss();
          try {
            a.startActivityForResult(
                new Intent(Intent.ACTION_GET_CONTENT)
                    .setType("*/*")
                    .addCategory(Intent.CATEGORY_OPENABLE),
                90);
          } catch (Exception e) {
            landing("O Android não abriu o seletor. Use a opção de procurar MEGA.txt.");
          }
        });
    a.desc(
        v,
        "Depois de salvar o acesso e testar a reabertura, apague as cópias do TXT para não deixar a"
            + " chave exposta.");
    a.dialog("Importar link", v);
  }

  void importLink(Uri uri) {
    a.work.execute(
        () -> {
          try {
            byte[] bytes = ArchiveIndex.read(a.getContentResolver().openInputStream(uri), 4096);
            String link = Cloud.normalize(new String(bytes, "UTF-8"));
            a.main(
                () -> {
                  if (!killed) input(link);
                });
          } catch (Exception e) {
            a.main(
                () -> {
                  if (!killed)
                    landing("Escolha um TXT de até 4 KB com um único link completo do MEGA.");
                });
          }
        });
  }

  void manage(String key) {
    LinearLayout panel = a.stack();
    a.desc(panel, "Este atalho fica neste tablet. Suas HQs originais permanecem no MEGA.");
    a.btn(panel, "Abrir agora", true, () -> open(key, null));
    a.btn(
        panel,
        "Renomear",
        false,
        () ->
            a.ask(
                "Nome da pasta",
                "Biblioteca",
                prefs.getString("title-" + key, ""),
                false,
                v -> {
                  if (!v.isEmpty()) prefs.edit().putString("title-" + key, shorten(v)).apply();
                  landing("");
                }));
    boolean auto = key.equals(prefs.getString("recent", ""));
    a.btn(
        panel,
        auto ? "Desativar abertura automática" : "Abrir ao tocar em Ler",
        false,
        () -> {
          prefs.edit().putString("recent", auto ? "" : key).apply();
          landing("");
        });
    a.btn(
        panel,
        "Esquecer este acesso",
        false,
        () ->
            a.confirm(
                "Esquecer acesso?",
                "Remove o link, a lista e as capas guardadas neste tablet. As HQs salvas no cartão e a pasta no MEGA continuam como estão.",
                "Esquecer",
                () -> {
                  a.shelves.forget(key);
                  SharedPreferences.Editor e =
                      prefs.edit().remove("box-" + key).remove("title-" + key);
                  if (auto) e.remove("recent");
                  e.commit();
                  if (current.equals(key)) {
                    books = new ArrayList<>();
                    current = "";
                    a.link = null;
                  }
                  a.covers.clear();
                  a.work.execute(a.stash::clear);
                  landing("Acesso removido do tablet.");
                }));
    a.dialog(prefs.getString("title-" + key, "Pasta"), panel);
  }

  String shorten(String value) {
    return value.substring(0, Math.min(56, value.length()));
  }

  void save() {
    final String uri = a.link;
    final String key = current;
    if (uri == null) return;
    if (!prefs.contains("box-" + key) && a.shelves.keys().size() >= 18) {
      a.toast("Remova um acesso antes de guardar outro.");
      return;
    }
    a.ask(
        "Guardar no tablet",
        "Nome da pasta",
        label,
        false,
        v -> {
          String name = v.isEmpty() ? "Minhas HQs" : shorten(v);
          a.toast("Guardando com segurança…");
          a.work.execute(
              () -> {
                try {
                  String blob = Vault.seal(a, uri);
                  boolean ok =
                      prefs
                          .edit()
                          .putString("box-" + key, blob)
                          .putString("title-" + key, name)
                          .putString("recent", key)
                          .commit();
                  if (!ok) throw new IOException();
                  List<Cloud> files = new ArrayList<>();
                  for (Book b : books) {
                    b.shelf = key;
                    files.add(b.remote);
                  }
                  a.shelves.keep(key, files);
                  a.main(
                      () -> {
                        if (killed) return;
                        if (current.equals(key)) label = name;
                        a.toast("Pasta salva. Agora é só tocar em Ler.");
                        if (a.reader == null && listing) show();
                      });
                } catch (Throwable ex) {
                  a.main(
                      () ->
                          a.toast(
                              "O Android não conseguiu proteger o link. Use o acesso só nesta"
                                  + " sessão."));
                }
              });
        });
  }

  void waitView(String title, String note) {
    loading = true;
    listing = false;
    shell(true);
    a.space(body, 42);
    LinearLayout spin = a.row();
    a.add(spin, new ProgressBar(a), 44, 44, 0);
    a.space(spin, 16);
    a.add(spin, a.tx(title, 21, INK, true), 0, -2, 1);
    a.put(body, spin);
    a.space(body, 18);
    hint = a.tx(note, 15, SOFT, false);
    a.put(body, hint);
    a.btn(body, "Cancelar", false, this::back);
  }

  private List<Book> wrap(List<Cloud> files, String key, boolean sort) {
    ArrayList<Book> items = new ArrayList<>(files.size());
    String shelf = a.shelves.saved(key) ? key : "";
    for (Cloud f : files) {
      Book b = new Book(null, f, false);
      b.shelf = shelf;
      items.add(b);
    }
    if (sort) Book.sort(items);
    return items;
  }

  /**
   * A saved folder. Its list as last seen comes at once, and then whatever changed in MEGA since.
   * from: the comic already open, which came straight from the big button.
   */
  void open(String key, Book from) {
    final int ticket = ++token;
    if (from == null) waitView("Abrindo a pasta…", "Só na primeira vez demora: a lista fica guardada no tablet.");
    else loading = true;
    a.work.execute(
        () -> {
          List<Cloud> kept = a.shelves.kept(key);
          List<Book> items = kept == null ? null : wrap(kept, key, false);
          a.main(
              () -> {
                if (killed || ticket != token) return;
                if (items == null) {
                  look(key, ticket, from);
                  return;
                }
                take(key, items, from);
                old = true;
                if (a.reader == null) show();
              });
        });
  }

  /** Asks MEGA for the folder as it is now. */
  private void look(String key, int ticket, Book from) {
    final boolean first = loading;
    state = "Atualizando…";
    status();
    line.execute(
        () -> {
          String link = null;
          try {
            try {
              link = Cloud.normalize(Vault.open(prefs.getString("box-" + key, "")));
            } catch (Exception e) {
              throw new IOException("vault");
            }
            Meter.begin(Meter.LIST);
            List<Cloud> files = Cloud.list(link);
            Meter.end(Meter.LIST);
            if (files.isEmpty()) throw new IOException("empty");
            List<Book> items = wrap(files, key, true);
            List<Cloud> sorted = new ArrayList<>(items.size());
            for (Book b : items) sorted.add(b.remote);
            a.shelves.keep(key, sorted);
            final String uri = link;
            a.main(
                () -> {
                  if (killed || ticket != token) return;
                  a.link = uri;
                  state = "";
                  boolean same = !first && same(books, items);
                  if (first) take(key, items, from);
                  else if (!same) books = new ArrayList<>(items);
                  if (a.reader != null) return;
                  if (first || !same && listing) {
                    keepSpot();
                    show();
                  } else status();
                });
          } catch (Throwable e) {
            Meter.drop(Meter.LIST);
            a.main(
                () -> {
                  if (killed || ticket != token) return;
                  loading = false;
                  if (first) {
                    if (a.reader == null) landing(Trouble.of(e));
                    return;
                  }
                  state =
                      Trouble.passes(e)
                          ? "Sem internet · lista de "
                              + new java.text.SimpleDateFormat("dd/MM HH:mm", Locale.US)
                                  .format(new Date(a.shelves.when(key)))
                          : Trouble.of(e);
                  status();
                });
          }
        });
  }

  private static boolean same(List<Book> a, List<Book> b) {
    if (a.size() != b.size()) return false;
    for (int i = 0; i < a.size(); i++) {
      Cloud x = a.get(i).remote, y = b.get(i).remote;
      if (!x.node.equals(y.node) || !x.name.equals(y.name) || !x.dir.equals(y.dir)) return false;
    }
    return true;
  }

  private void status() {
    if (stateView == null) return;
    stateView.setText(state);
    stateView.setVisibility(state.isEmpty() ? View.GONE : View.VISIBLE);
  }

  /** A link just read, pasted or received. Nothing is kept unless he asks for it. */
  void fetch(String link) {
    final int ticket = ++token;
    waitView("Abrindo o MEGA…", "Buscando nomes e pastas. As páginas vêm quando você escolher uma HQ.");
    Cloud.onChallenge = () -> a.main(() -> hint("O MEGA pediu uma verificação. O tablet está respondendo: leva cerca de um minuto."));
    line.execute(
        () -> {
          try {
            final String uri = Cloud.normalize(link), key = Book.hash(uri);
            List<Cloud> files = Cloud.list(uri);
            if (files.isEmpty()) throw new IOException("empty");
            List<Book> items = wrap(files, key, true);
            a.main(
                () -> {
                  if (killed || ticket != token) return;
                  a.link = uri;
                  state = "";
                  take(key, items, null);
                  show();
                });
          } catch (Throwable e) {
            a.main(
                () -> {
                  if (!killed && ticket == token) landing(Trouble.of(e));
                });
          }
        });
  }

  private TextView hint;

  private void hint(String text) {
    if (loading && hint != null) hint.setText(text);
  }

  private void take(String key, List<Book> items, Book from) {
    String name = items.get(0).folder;
    String[] parts = name.split(" / ", 3);
    label = prefs.getString("title-" + key, shorten(parts.length > 1 ? parts[1] : items.get(0).title));
    current = key;
    loading = false;
    books = new ArrayList<>(items);
    a.together.session = a.shelves.saved(key) ? new ArrayList<Book>() : books;
    search = "";
    path = "MEGA";
    spots.clear();
    if (parts.length > 1) {
      String shared = "MEGA / " + parts[1];
      boolean common = true;
      for (Book b : books)
        if (!b.folder.equals(shared) && !b.folder.startsWith(shared + " / ")) {
          common = false;
          break;
        }
      if (common) path = shared;
    }
    root = path;
    if (from != null) path = from.folder;
    if (!path.startsWith(root)) path = root;
  }

  void diagnostic() {
    int ticket = ++token;
    waitView(
        "Testando conexão…",
        "O teste verifica o acesso HTTPS ao MEGA sem enviar um link ou uma senha.");
    line.execute(
        () -> {
          try {
            Cloud.probe();
            a.main(
                () -> {
                  if (!killed && ticket == token)
                    landing("Conexão HTTPS com o MEGA confirmada. Agora abra a sua pasta.");
                });
          } catch (Throwable e) {
            a.main(
                () -> {
                  if (!killed && ticket == token) landing(Trouble.of(e));
                });
          }
        });
  }

  void show() {
    if (killed || a.reader != null) return;
    if (books.isEmpty()) {
      if (loading) waitView("Abrindo a pasta…", "Buscando a lista de HQs.");
      else landing("");
      return;
    }
    listing = true;
    loading = false;
    if (old) {
      old = false;
      a.handler.post(
          () -> {
            if (!killed && a.reader == null) look(current, token, null);
          });
    }
    shell(false);
    LinearLayout top = a.row();
    a.add(
        top,
        a.line(
            path.equals(root) ? label : path.substring(path.lastIndexOf(" / ") + 3),
            a.width() < 435 ? 20 : 26,
            INK,
            true),
        0,
        45,
        1);
    a.space(top, 8);
    a.add(top, a.button(search.isEmpty() ? "Buscar" : "Limpar", false, this::find), -2, 45, 0);
    a.space(top, 8);
    TextView more = a.button("•••", false, this::more);
    more.setContentDescription("Opções da biblioteca");
    a.add(top, more, 55, 45, 0);
    a.put(body, top);
    a.space(body, 6);
    if (!prefs.contains("box-" + current)) {
      a.put(body, a.button("Salvar esta pasta no tablet", true, this::save));
      a.space(body, 9);
    }
    TreeMap<String, int[]> dirs =
        new TreeMap<>(
            (s, t) -> {
              int r = ArchiveIndex.order(s, t);
              return r != 0 ? r : s.compareTo(t);
            });
    List<Book> files = new ArrayList<>();
    String match = ArchiveIndex.norm(search);
    Book last = null;
    for (Book b : books) {
      if (!match.isEmpty()) {
        if (b.tag().contains(match)) files.add(b);
        continue;
      }
      Places.Place at = a.places.get(b.id);
      if (at.started() && (last == null || at.time > a.at(last))) last = b;
      if (b.folder.equals(path)) {
        files.add(b);
        continue;
      }
      if (!b.folder.startsWith(path + " / ")) continue;
      int end = b.folder.indexOf(" / ", path.length() + 3);
      String group = end < 0 ? b.folder : b.folder.substring(0, end);
      int[] n = dirs.get(group);
      if (n == null) dirs.put(group, n = new int[2]);
      n[0]++;
      if (at.done) n[1]++;
    }
    List<Grid.Folder> folders = new ArrayList<>();
    for (Map.Entry<String, int[]> d : dirs.entrySet()) {
      int all = d.getValue()[0], done = d.getValue()[1];
      folders.add(
          new Grid.Folder(
              d.getKey().substring(path.length() + 3),
              d.getKey(),
              all + (all == 1 ? " HQ" : " HQs") + (done == 0 ? "" : done == all ? "   ·   todas lidas" : "   ·   " + done + (done == 1 ? " lida" : " lidas"))));
    }
    LinearLayout control = a.row();
    String count =
        search.isEmpty()
            ? (folders.isEmpty() ? "" : folders.size() + (folders.size() == 1 ? " pasta" : " pastas"))
                + (folders.isEmpty() || files.isEmpty() ? "" : "  ·  ")
                + (files.isEmpty() ? "" : files.size() + (files.size() == 1 ? " HQ" : " HQs"))
            : files.size() + " para “" + search + "”";
    a.add(control, a.line((path.equals(root) || !search.isEmpty() ? "" : "‹  Voltar   ·   ") + count, 14, LIME, true), 0, 38, 1);
    if (!path.equals(root) && search.isEmpty()) a.action(control, this::up);
    stateView = a.line("", 13, SOFT, false);
    a.add(control, stateView, -2, 38, 0);
    a.put(body, control);
    status();
    LinearLayout head = a.stack();
    if (search.isEmpty() && path.equals(root) && last != null) {
      Book resume = last;
      a.put(head, a.resume(resume, () -> a.start(resume)));
      a.space(head, 14);
    }
    a.space(head, 4);
    if (folders.isEmpty() && files.isEmpty()) a.desc(head, "Nenhuma HQ encontrada.");
    listView =
        new Grid(
                a,
                folders,
                files,
                new Grid.Taps() {
                  public void open(Book b) {
                    keepSpot();
                    a.start(b);
                  }

                  public void more(Book b) {
                    keepSpot();
                    options(b);
                  }

                  public void open(Grid.Folder f) {
                    keepSpot();
                    path = f.path;
                    show();
                  }

                  public void more(Grid.Folder f) {
                    saveFolder(f.name, f.path);
                  }

                  public String note(Book b) {
                    Places.Place at = a.places.get(b.id);
                    return at.done || at.started() ? a.pageText(b) : size(b.remote.size());
                  }
                })
            .view(head);
    a.add(body, listView, -1, 0, 1);
    int[] spot = search.isEmpty() ? spots.get(path) : null;
    if (spot != null) listView.setSelectionFromTop(spot[0], spot[1]);
  }

  static String size(long n) {
    return n >= 1000L * ArchiveIndex.MB
        ? String.format(new Locale("pt", "BR"), "%.1f GB", n / 1073741824.0)
        : Math.max(1, n / ArchiveIndex.MB) + " MB";
  }

  private void find() {
    if (!search.isEmpty()) {
      search = "";
      show();
      return;
    }
    keepSpot();
    a.ask(
        "Buscar em todas as pastas",
        "Título ou pasta",
        "",
        false,
        v -> {
          search = v;
          show();
        });
  }

  void options(Book b) {
    LinearLayout l = a.stack();
    a.desc(l, b.folder + "  ·  " + size(b.remote.size()) + "  ·  " + a.pageText(b));
    a.btn(l, a.active(b) ? "Continuar" : "Ler agora", true, () -> a.start(b));
    a.marks(l, b, this::again);
    String node = b.remote.node;
    if (Saver.has(a, node))
      a.btn(
          l,
          "Apagar a cópia do tablet",
          false,
          () -> {
            a.dismiss();
            Saver.remove(a, node);
            a.toast("Cópia apagada. A HQ continua no MEGA.");
            again();
          });
    else if (Saver.percent(node) >= 0)
      a.btn(
          l,
          "Parar de salvar",
          false,
          () -> {
            a.dismiss();
            Saver.cancel(a, node);
            again();
          });
    else a.btn(l, "Salvar no tablet para ler sem internet", false, () -> a.save(Collections.singletonList(b)));
    a.dialog(b.title, l);
  }

  private void again() {
    if (listView != null) Grid.refresh(listView);
  }

  /** A whole folder for a trip. */
  private void saveFolder(String name, String path) {
    List<Book> all = new ArrayList<>();
    for (Book b : books) if (b.folder.equals(path) || b.folder.startsWith(path + " / ")) all.add(b);
    LinearLayout l = a.stack();
    a.btn(
        l,
        "Abrir a pasta",
        true,
        () -> {
          a.dismiss();
          keepSpot();
          this.path = path;
          show();
        });
    a.btn(l, "Salvar a pasta toda no tablet", false, () -> a.save(all));
    a.btn(
        l,
        "Marcar todas como lidas",
        false,
        () ->
            a.confirm(
                name,
                "Marcar " + all.size() + (all.size() == 1 ? " HQ como lida?" : " HQs como lidas?"),
                "Marcar",
                () -> {
                  for (Book b : all) if (!a.has(b, "done")) a.mark(b, "done", true);
                  show();
                }));
    a.dialog(name, l);
  }

  void more() {
    LinearLayout panel = a.stack();
    a.desc(panel, books.size() + (books.size() == 1 ? " HQ nesta biblioteca." : " HQs nesta biblioteca.") + (state.isEmpty() ? "" : "  " + state));
    a.btn(
        panel,
        "Atualizar a lista",
        true,
        () -> {
          a.dismiss();
          if (a.shelves.saved(current)) look(current, ++token, null);
          else if (a.link != null) fetch(a.link);
        });
    a.btn(panel, "Ler junto com o iPad   ·   " + (a.together.on() ? a.together.state() : "Ligar"), false, a::account);
    if (!path.equals(root) && search.isEmpty()) {
      String name = path.substring(path.lastIndexOf(" / ") + 3), here = path;
      a.btn(panel, "Salvar esta pasta toda no tablet", false, () -> saveFolder(name, here));
    }
    a.btn(panel, "HQs salvas no tablet", false, () -> local(6));
    a.option(
        panel,
        "covers",
        "Capas das HQs do MEGA",
        true,
        () -> {
          a.covers.fetch = a.p.getBoolean("covers", true);
          a.dismiss();
          show();
        });
    a.btn(panel, "Pastas e links salvos", false, () -> landing(""));
    if (!a.shelves.saved(current))
      a.btn(
          panel,
          "Fechar esta pasta",
          false,
          () -> {
            a.link = null;
            books = new ArrayList<>();
            current = "";
            landing("Pasta fechada. Ela não ficou guardada no tablet.");
          });
    a.dialog("Biblioteca MEGA", panel);
  }

  Book following(Book book) {
    int index = -1;
    for (int i = 0; i < books.size(); i++) if (books.get(i).id.equals(book.id)) index = i;
    if (index < 0) return null;
    for (int i = index + 1; i < books.size(); i++)
      if (books.get(i).folder.equals(book.folder)) return books.get(i);
    return null;
  }
}
