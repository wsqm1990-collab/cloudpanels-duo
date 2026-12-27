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
import java.net.*;
import java.security.GeneralSecurityException;
import java.util.*;
import javax.net.ssl.*;
import org.json.*;

final class MegaDesk {
  final Home a;
  final SharedPreferences prefs;
  static final int ORANGE = 0xffffb286, BLUE = 0xff99d6fd;
  ArrayList<Book> books = new ArrayList<>();
  String path = "MEGA", search = "", message = "", current = "", label = "Minhas HQs";
  int token = 0, pos = 0;
  boolean listing, loading;
  LinearLayout body;
  volatile boolean killed;
  ListView listView;
  TextView notice;

  MegaDesk(Home home) {
    a = home;
    prefs = a.getSharedPreferences("shelves", Context.MODE_PRIVATE);
  }

  void enter() {
    a.dismiss();
    String recent = prefs.getString("recent", "");
    if (recent.length() > 0 && prefs.contains("box-" + recent)) {
      load("", recent);
      return;
    }
    landing("");
  }

  void close() {
    killed = true;
    token++;
    books.clear();
    a.link = null;
  }

  void local() {
    a.dismiss();
    close();
    a.desk = null;
    a.tab = 0;
    a.filter = 0;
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
        pos = 0;
        show();
        return;
      }
      if (!path.equals(root)) {
        up();
        return;
      }
      landing("");
      return;
    }
    close();
    a.desk = null;
    a.finish();
  }

  void up() {
    pos = 0;
    search = "";
    int ix = path.lastIndexOf(" / ");
    if (ix >= 0) {
      path = path.substring(0, ix);
      show();
    } else landing("");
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
    loading = false;
    listing = false;
    listView = null;
    shell(true);
    label("Biblioteca MEGA");
    a.desc(body, "Leia suas HQs direto no tablet. Os originais ficam no MEGA.");
    if (note.length() > 0) {
      a.space(body, 6);
      TextView alert = a.tx(note, 15, ORANGE, true);
      a.pad(alert, 12, 12);
      alert.setBackground(a.shape(PANEL, 12, LINE));
      a.put(body, alert);
      a.btn(body, "Ler na biblioteca local", false, this::local);
    }
    if (!books.isEmpty()) a.btn(body, "Voltar a " + label, true, this::show);
    ArrayList<String> keys = keys();
    if (!keys.isEmpty()) {
      a.heading(body, "Acessos salvos");
      for (String k : keys) {
        LinearLayout r = a.row();
        a.add(
            r,
            a.button(prefs.getString("title-" + k, "Biblioteca"), false, () -> load("", k)),
            0,
            54,
            1);
        a.space(r, 7);
        a.add(r, a.button("•••", false, () -> manage(k)), 59, 54, 0);
        a.put(body, r);
        a.space(body, 6);
      }
    }
    a.heading(body, "Adicionar uma pasta ou revista");
    LinearLayout panel = a.stack();
    panel.setBackground(a.shape(PANEL, 18, LINE));
    a.pad(panel, 17, 13);
    a.put(body, panel);
    a.desc(
        panel,
        "O Duo acessa o MEGA por Wi-Fi. Só precisa do link completo da pasta com a chave. Não exige"
            + " o app do MEGA nem login no tablet.");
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
    a.desc(panel, "CBZ e ZIP por página. CBR e PDF usam uma cópia temporária.");
    a.space(body, 14);
    a.btn(body, "Testar conexão com o MEGA", false, this::diagnostic);
    if (note.isEmpty()) a.btn(body, "Biblioteca local e exemplo Lumen", false, this::local);
    a.desc(
        body,
        "Guarde o link em privado. Qualquer pessoa com o link completo pode acessar o conteúdo"
            + " compartilhado.");
    a.space(body, 16);
  }

  ArrayList<String> keys() {
    ArrayList<String> list = new ArrayList<>();
    for (String k : prefs.getAll().keySet()) if (k.startsWith("box-")) list.add(k.substring(4));
    Collections.sort(
        list,
        (i, j) ->
            prefs
                .getString("title-" + i, "")
                .compareToIgnoreCase(prefs.getString("title-" + j, "")));
    return list;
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
          load(uri, "");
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
    a.btn(panel, "Abrir agora", true, () -> load("", key));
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
                "Remove o link salvo neste tablet. O link original continua ativo no MEGA.",
                "Esquecer",
                () -> {
                  SharedPreferences.Editor e =
                      prefs.edit().remove("box-" + key).remove("title-" + key);
                  if (auto) e.remove("recent");
                  if (key.equals(prefs.getString("ultimaPasta", "")))
                    a.clearLast(a.p.getString("ultimaId", ""));
                  e.apply();
                  if (current.equals(key)) {
                    books.clear();
                    current = "";
                    a.link = null;
                  }
                  if (keys().isEmpty()) a.work.execute(Vault::clear);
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
    if (!prefs.contains("box-" + key) && keys().size() >= 18) {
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
                  a.main(
                      () -> {
                        if (killed) return;
                        if (current.equals(key)) label = name;
                        a.toast("Acesso salvo. Toque em Ler para reabrir.");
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
    a.desc(body, note);
    a.btn(body, "Cancelar", false, this::back);
  }

  void load(String supplied, String saved) {
    load(supplied, saved, "");
  }

  void load(String supplied, String saved, String resumeId) {
    int ticket = ++token;
    waitView(
        "Abrindo o MEGA…",
        resumeId.isEmpty()
            ? "Buscando nomes e pastas. As páginas serão abertas quando você escolher uma HQ."
            : "Procurando a última HQ para abrir na página salva.");
    if (!resumeId.isEmpty()) a.btn(body, "Ler na biblioteca local", false, this::local);
    a.work.execute(
        () -> {
          try {
            String uri = supplied;
            if (!saved.isEmpty())
              try {
                uri = Vault.open(prefs.getString("box-" + saved, ""));
              } catch (Exception e) {
                throw new IOException("vault");
              }
            final String link = uri;
            final String key = Book.hash(link);
            ArrayList<Cloud> results = Cloud.list(link);
            if (results.isEmpty()) throw new IOException("empty");
            ArrayList<Book> items = new ArrayList<>();
            for (Cloud cloud : results) items.add(new Book(null, cloud, false));
            Collections.sort(items, (one, two) -> ArchiveIndex.order(one.title, two.title));
            String name = items.get(0).folder;
            String[] parts = name.split(" / ", 3);
            final String fallback = parts.length > 1 ? parts[1] : items.get(0).title;
            a.main(
                () -> {
                  if (killed || ticket != token) return;
                  label = prefs.getString("title-" + key, shorten(fallback));
                  current = key;
                  a.link = link;
                  loading = false;
                  books = items;
                  search = "";
                  path = "MEGA";
                  pos = 0;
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
                  if (!resumeId.isEmpty()) {
                    for (Book b : books)
                      if (resumeId.equals(b.id) && !a.has(b, "done")) {
                        path = b.folder;
                        a.start(b, true);
                        return;
                      }
                    a.toast("A última HQ não está disponível nesta pasta.");
                  }
                  show();
                });
          } catch (Throwable ex) {
            a.main(
                () -> {
                  if (!killed && ticket == token) landing(error(ex));
                });
          }
        });
  }

  static String error(Throwable ex) {
    String message = String.valueOf(ex.getMessage());
    if (message.equals("link"))
      return "Use o link do MEGA da pasta original ou da HQ, com a chave incluída.";
    if (message.equals("empty"))
      return "Nenhuma HQ compatível. Confira a chave do link e o conteúdo da pasta.";
    if (message.equals("big") || ex instanceof OutOfMemoryError)
      return "Essa pasta é grande para o tablet. Use o link de uma subpasta menor.";
    if (message.equals("vault"))
      return "Não foi possível recuperar a chave salva. Cole de novo o link completo.";
    if (message.equals("mega-9") || message.equals("mega-11"))
      return "Este acesso não está disponível. Verifique se o link foi revogado ou expirou.";
    if (message.equals("http509") || message.equals("mega-17"))
      return "O MEGA informou um limite de transferência. Tente mais tarde.";
    if (ex instanceof SSLException || ex instanceof GeneralSecurityException)
      return "Falha de conexão segura. Confira a data e a hora do tablet e o Wi-Fi.";
    if (ex instanceof UnknownHostException
        || ex instanceof SocketTimeoutException
        || ex instanceof ConnectException)
      return "O tablet não alcançou o MEGA. Confira o Wi-Fi e tente novamente.";
    if (message.equals("http402") || message.equals("http429") || message.equals("mega-3"))
      return "O MEGA pediu uma nova tentativa mais tarde. Aguarde antes de reconectar.";
    return "O MEGA não pôde abrir a seleção. Confira o link completo, a chave e a conexão.";
  }

  void diagnostic() {
    int ticket = ++token;
    waitView(
        "Testando conexão…",
        "O teste verifica o acesso HTTPS ao MEGA sem enviar um link ou uma senha.");
    a.work.execute(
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
                  if (!killed && ticket == token) landing(error(e));
                });
          }
        });
  }

  String root = "MEGA";

  static final class Row {
    final String name, folder;
    final Book book;
    final int count;

    Row(String n, String f, Book b, int qty) {
      name = n;
      folder = f;
      book = b;
      count = qty;
    }
  }

  void show() {
    if (killed || a.reader != null) return;
    loading = false;
    listing = true;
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
    a.add(top, a.button("•••", false, this::more), 55, 45, 0);
    a.put(body, top);
    a.space(body, 10);
    if (!prefs.contains("box-" + current)) {
      a.put(body, a.button("Salvar acesso neste tablet", true, this::save));
      a.space(body, 9);
    }
    final ArrayList<Row> rows = new ArrayList<>();
    TreeMap<String, Integer> dirs =
        new TreeMap<>(
            (s, t) -> {
              int r = ArchiveIndex.order(s, t);
              return r != 0 ? r : s.compareTo(t);
            });
    List<Book> files = new ArrayList<>();
    String match = ArchiveIndex.norm(search);
    for (Book b : books) {
      if (!match.isEmpty()) {
        if (b.searchTag.contains(match)) files.add(b);
        continue;
      }
      if (b.folder.equals(path)) {
        files.add(b);
        continue;
      }
      if (!b.folder.startsWith(path + " / ")) continue;
      int end = b.folder.indexOf(" / ", path.length() + 3);
      String group = end < 0 ? b.folder : b.folder.substring(0, end);
      dirs.put(group, dirs.containsKey(group) ? dirs.get(group) + 1 : 1);
    }
    for (String dir : dirs.keySet())
      rows.add(new Row(dir.substring(path.length() + 3), dir, null, dirs.get(dir)));
    for (Book b : files) rows.add(new Row(b.title, b.folder, b, 0));
    LinearLayout control = a.row();
    a.space(body, 3);
    a.add(
        control,
        a.line(
            (path.equals(root) ? "MEGA" : "‹  Pasta anterior")
                + "  ·  "
                + (search.isEmpty()
                    ? dirs.size() + (dirs.size() == 1 ? " pasta  ·  " : " pastas  ·  ")
                    : "")
                + files.size()
                + (files.size() == 1 ? " HQ" : " HQs"),
            14,
            LIME,
            true),
        0,
        48,
        1);
    if (!path.equals(root)) a.action(control, this::up);
    a.add(
        control,
        a.button(
            search.isEmpty() ? "Buscar" : "Limpar",
            false,
            () -> {
              if (search.isEmpty())
                a.ask(
                    "Buscar em todas as pastas",
                    "Título ou pasta",
                    "",
                    false,
                    v -> {
                      search = v;
                      pos = 0;
                      show();
                    });
              else {
                search = "";
                pos = 0;
                show();
              }
            }),
        -2,
        44,
        0);
    a.put(body, control);
    if (!search.isEmpty()) a.desc(body, "Resultados para “" + search + "”");
    else if (path.equals(root)) {
      Book last = null;
      for (Book b : books) if (a.active(b) && (last == null || a.at(b) > a.at(last))) last = b;
      if (last != null) {
        Book resume = last;
        TextView b =
            a.button("Continuar   ·   " + last.title + "   ›", true, () -> a.start(resume));
        b.setMaxLines(1);
        b.setEllipsize(TextUtils.TruncateAt.END);
        a.space(body, 6);
        a.put(body, b);
      }
    }
    a.space(body, 9);
    ListView list = new ListView(a);
    listView = list;
    list.setCacheColorHint(Color.TRANSPARENT);
    list.setDivider(null);
    list.setDividerHeight(a.dp(8));
    list.setAdapter(
        new BaseAdapter() {
          public int getCount() {
            return rows.size();
          }

          public Row getItem(int n) {
            return rows.get(n);
          }

          public long getItemId(int n) {
            return n;
          }

          public View getView(int n, View old, ViewGroup parent) {
            LinearLayout line = (LinearLayout) old;
            if (line == null) {
              line = a.row();
              a.pad(line, 12, 10);
              line.setBackground(a.shape(PANEL, 13, LINE));
              line.setMinimumHeight(a.dp(72));
              TextView tag = a.tx("", 12, LIME, true);
              tag.setGravity(Gravity.CENTER);
              a.add(line, tag, a.width() < 380 ? 45 : 56, 46, 0);
              a.space(line, 12);
              LinearLayout copy = a.stack();
              TextView title = a.tx("", 16, INK, true);
              title.setMaxLines(2);
              title.setEllipsize(TextUtils.TruncateAt.END);
              a.put(copy, title);
              a.space(copy, 3);
              a.put(copy, a.line("", 13, SOFT, false));
              a.add(line, copy, 0, -2, 1);
              TextView next = a.tx("›", 24, LIME, true);
              next.setGravity(Gravity.CENTER);
              a.add(line, next, 25, 47, 0);
              line.setTag(new TextView[] {tag, title, (TextView) copy.getChildAt(2)});
            }
            Row row = getItem(n);
            TextView[] t = (TextView[]) line.getTag();
            Book b = row.book;
            t[0].setText(b == null ? "PASTA" : b.ext.toUpperCase(Locale.US));
            t[0].setTextColor(b == null ? LIME : BLUE);
            t[0].setBackground(a.shape(b == null ? 0xff213c3a : RAISED, 10, 0));
            t[1].setText((b != null && a.has(b, "fav") ? "★  " : "") + row.name);
            t[2].setText(
                b == null
                    ? row.count + (row.count == 1 ? " edição" : " edições")
                    : String.format(Locale.getDefault(), "%.1f MB", b.remote.size() / 1048576.0)
                        + "   ·   "
                        + (a.active(b) || a.has(b, "done")
                            ? a.pageText(b)
                            : search.isEmpty() ? "MEGA" : b.folder));
            return line;
          }
        });
    list.setOnItemClickListener(
        (v, view, n, id) -> {
          Row entry = rows.get(n);
          pos = list.getFirstVisiblePosition();
          if (entry.book == null) {
            path = entry.folder;
            pos = 0;
            show();
          } else a.start(entry.book);
        });
    list.setOnItemLongClickListener(
        (v, view, n, id) -> {
          Row r = rows.get(n);
          pos = list.getFirstVisiblePosition();
          if (r.book != null) options(r.book);
          else return false;
          return true;
        });
    if (rows.isEmpty()) a.desc(body, "Nenhuma edição encontrada.");
    a.add(body, list, -1, 0, 1);
    if (pos > 0 && pos < rows.size()) list.setSelection(pos);
    a.space(body, 5);
    TextView tip = a.line("Segure uma HQ para favoritar ou salvar offline.", 13, SOFT, false);
    tip.setGravity(Gravity.CENTER);
    a.add(body, tip, -1, 32, 0);
  }

  void options(Book b) {
    LinearLayout l = a.stack();
    a.desc(l, b.folder + "  ·  " + a.pageText(b));
    a.btn(l, "Ler agora", true, () -> a.start(b));
    a.btn(
        l,
        a.has(b, "fav") ? "Retirar dos favoritos" : "Adicionar aos favoritos",
        false,
        () -> {
          a.p.edit().putBoolean(b.key("fav"), !a.has(b, "fav")).apply();
          a.dismiss();
          show();
        });
    a.btn(l, "Salvar na biblioteca local", false, () -> a.saveRemote(b));
    a.dialog(b.title, l);
  }

  void more() {
    LinearLayout panel = a.stack();
    a.desc(
        panel,
        books.size()
            + (books.size() == 1 ? " HQ disponível no MEGA." : " HQs disponíveis no MEGA."));
    a.btn(panel, "Atualizar a pasta", true, () -> load(a.link, ""));
    a.btn(panel, "Pastas e links salvos", false, () -> landing(""));
    a.btn(panel, "Abrir biblioteca local", false, this::local);
    a.btn(
        panel,
        "Fechar esta sessão",
        false,
        () -> {
          a.link = null;
          books.clear();
          current = "";
          a.cloudGen++;
          landing("Sessão encerrada. Use ••• ao lado da pasta para esquecer o acesso salvo.");
        });
    a.dialog("Biblioteca MEGA", panel);
  }

  Book following(Book book) {
    int index = books.indexOf(book);
    if (index < 0) return null;
    for (int i = index + 1; i < books.size(); i++)
      if (books.get(i).folder.equals(book.folder)) return books.get(i);
    return null;
  }
}
