package os.cloudpanels.brisa;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipFile;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Home;

/** All the drawings, side by side. */
public final class Gallery extends Activity {
  private static final int FILE = 71, PHOTO = 72;
  private Kit k;
  private SharedPreferences p;
  private File folder;
  private FrameLayout root;
  private GridView grid;
  private final Handler handler = new Handler();
  private final ExecutorService io = Executors.newSingleThreadExecutor(), looks = Executors.newSingleThreadExecutor();
  private final Map<String, Bitmap> pics = new LinkedHashMap<String, Bitmap>(32, .75f, true) {
    protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) {
      return size() > 26;
    }
  };
  private List<Art> all = new ArrayList<>();
  private Set<String> picked;
  private int columns, photoW, photoH;

  /** What is known of a drawing without opening it. */
  private static final class Art {
    File file;
    String name = "Desenho", about = "";
    int w = 3, h = 4;
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    Health.watch(this);
    Icons.ready();
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.WARM;
    folder = new File(getFilesDir(), "desenhos");
    folder.mkdirs();
    File[] left = folder.listFiles((d, n) -> n.endsWith(".tmp") || n.endsWith(".part"));
    if (left != null) for (File f : left) f.delete();
    root = new FrameLayout(this);
    root.setBackgroundColor(Ink.BG);
    setContentView(root);
    build();
    Health.wake(this);
    if (b == null) sent(getIntent());
  }

  protected void onNewIntent(Intent i) {
    super.onNewIntent(i);
    setIntent(i);
    sent(i);
  }

  /** A file that another app opens here, or sends. */
  private void sent(Intent i) {
    String what = i.getAction() == null ? "" : i.getAction();
    Uri u = what.equals(Intent.ACTION_VIEW) ? i.getData() : what.equals(Intent.ACTION_SEND) ? (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM) : null;
    if (u == null || !"file".equals(u.getScheme()) && !"content".equals(u.getScheme())) return;
    // Nothing that is ours already goes in by this door.
    if ("file".equals(u.getScheme()) && String.valueOf(u.getPath()).contains(getPackageName())) return;
    handler.post(() -> file(u));
  }

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    Light.warm(this);
    load();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    build();
    grid.setAdapter(cells);
  }

  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    k.closeAll();
    io.shutdown();
    looks.shutdownNow();
    super.onDestroy();
  }

  public void onBackPressed() {
    if (picked != null) {
      picked = null;
      build();
      grid.setAdapter(cells);
    } else super.onBackPressed();
  }

  // ---- The screen ------------------------------------------------------------------------------------

  private void build() {
    root.removeAllViews();
    LinearLayout v = k.col();
    root.addView(v, new FrameLayout.LayoutParams(-1, -1));
    boolean narrow = k.width() < 420;
    LinearLayout top = k.pad(k.row(), narrow ? 6 : 12, 8, narrow ? 10 : 18, 8);
    if (picked == null) {
      k.add(top, k.icon("back", "Início", this::finish), 46, 48);
      k.gap(top, 4);
      k.add(top, k.one(k.title("Desenhos", narrow ? 21 : 25)), 0, -2, 1);
      k.add(top, k.icon("check", "Selecionar vários", 22, Ink.MUTED, 0, () -> {
        if (all.isEmpty()) return;
        picked = new HashSet<>();
        build();
        grid.setAdapter(cells);
      }), 46, 48);
      k.add(top, k.icon("upload", "Trazer um arquivo", 22, Ink.MUTED, 0, this::bring), 46, 48);
      k.gap(top, 8);
      k.add(top, k.button("Novo", "plus", Kit.MAIN, this::fresh), -2, 46);
    } else {
      k.add(top, k.icon("close", "Parar de selecionar", this::onBackPressed), 46, 48);
      k.gap(top, 4);
      k.add(top, k.one(k.strong(picked.isEmpty() ? "Toque nos desenhos" : picked.size() + (picked.size() == 1 ? " escolhido" : " escolhidos"), 17, Ink.TEXT)), 0, -2, 1);
      k.add(top, k.button("Duplicar", Kit.SECOND, () -> {
        List<Art> some = chosen();
        if (some.isEmpty()) return;
        picked = null;
        build();
        twin(some);
      }), -2, 44);
      k.gap(top, 8);
      k.add(top, k.button("Virar HQ", Kit.SECOND, () -> {
        List<Art> some = chosen();
        if (some.isEmpty()) return;
        picked = null;
        build();
        grid.setAdapter(cells);
        comic(some);
      }), -2, 44);
      k.gap(top, 8);
      k.add(top, k.button("Apagar", Kit.DANGER, () -> {
        List<Art> some = chosen();
        if (!some.isEmpty()) remove(some);
      }), -2, 44);
    }
    k.put(v, top);
    grid = new GridView(this);
    columns = Math.max(2, (k.width() - 20) / 190);
    grid.setNumColumns(columns);
    int side = k.dp(narrow ? 12 : 18);
    grid.setPadding(side, k.dp(6), side, k.dp(22));
    grid.setClipToPadding(false);
    grid.setHorizontalSpacing(k.dp(14));
    grid.setVerticalSpacing(k.dp(16));
    grid.setSelector(new android.graphics.drawable.ColorDrawable(0));
    grid.setVerticalFadingEdgeEnabled(false);
    k.add(v, grid, -1, 0, 1);
    Light.warm(this);
  }

  private List<Art> chosen() {
    List<Art> some = new ArrayList<>();
    for (Art a : all) if (picked != null && picked.contains(a.file.getName())) some.add(a);
    return some;
  }

  private boolean sample() {
    return picked == null && !p.getBoolean("brisaFora", false);
  }

  /** The list, the newest first. */
  private void load() {
    io.execute(
        () -> {
          File[] f = folder.listFiles((d, n) -> n.endsWith(Work.EXT));
          List<Art> v = new ArrayList<>();
          if (f != null) {
            Map<File, Long> when = new HashMap<>();
            for (File x : f) when.put(x, x.lastModified());
            Arrays.sort(f, (x, y) -> Long.compare(when.get(y), when.get(x)));
            for (File x : f) {
              Art a = new Art();
              a.file = x;
              try (ZipFile z = new ZipFile(x)) {
                org.json.JSONObject o = Work.about(z);
                a.name = o.getString("name");
                a.w = o.getInt("w");
                a.h = o.getInt("h");
                a.about = a.w + " × " + a.h;
              } catch (Exception | OutOfMemoryError e) {
                a.about = "não abriu";
              }
              v.add(a);
            }
          }
          handler.post(
              () -> {
                if (isDestroyed()) return;
                all = v;
                if (grid.getAdapter() == null) grid.setAdapter(cells);
                else cells.notifyDataSetChanged();
              });
        });
  }

  private final BaseAdapter cells =
      new BaseAdapter() {
        public int getCount() {
          return all.size() + (sample() ? 1 : 0);
        }

        public Object getItem(int i) {
          return i < all.size() ? all.get(i) : null;
        }

        public long getItemId(int i) {
          return i;
        }

        public View getView(int i, View old, ViewGroup in) {
          return i < all.size() ? cell(all.get(i)) : fox();
        }
      };

  private int side() {
    return (k.width() - (k.width() < 420 ? 24 : 36) - 14 * (columns - 1)) / columns;
  }

  private View cell(Art a) {
    boolean on = picked != null && picked.contains(a.file.getName());
    LinearLayout c = k.col();
    ImageView v = new ImageView(this);
    v.setScaleType(ImageView.ScaleType.FIT_CENTER);
    v.setBackground(Ink.touch(k.density, 0xff131d2a, 14, on ? Ink.WARM : 0xff223044));
    int in = k.dp(8);
    v.setPadding(in, in, in, in);
    if (on) v.setBackground(Ink.box(k.density, 0xff33291f, 14, Ink.WARM));
    int side = side();
    k.add(c, v, side, Math.round(side * 1.08f));
    k.gap(c, 8);
    k.put(c, k.one(k.strong(a.name, 14.5f, Ink.TEXT)));
    k.gap(c, 2);
    k.put(c, k.one(k.text(a.about, 12, Ink.DIM)));
    picture(a, v);
    c.setContentDescription(a.name);
    k.act(c, () -> {
      if (picked == null) {
        open(a);
        return;
      }
      if (!picked.remove(a.file.getName())) picked.add(a.file.getName());
      int at = grid.getFirstVisiblePosition();
      build();
      grid.setAdapter(cells);
      grid.setSelection(at);
    });
    if (picked == null) k.hold(c, () -> options(a));
    return c;
  }

  private void picture(Art a, ImageView v) {
    String key = a.file.getName() + a.file.lastModified();
    v.setTag(key);
    Bitmap b = pics.get(key);
    if (b != null) {
      v.setImageBitmap(b);
      return;
    }
    looks.execute(
        () -> {
          Bitmap q;
          try {
            q = Work.look(a.file, k.dp(side()));
          } catch (Exception | OutOfMemoryError e) {
            return;
          }
          if (q == null) return;
          handler.post(
              () -> {
                pics.put(key, q);
                if (key.equals(v.getTag())) v.setImageBitmap(q);
              });
        });
  }

  /** The drawing that comes with the app, to play with. */
  private View fox() {
    LinearLayout c = k.col();
    ImageView v = new ImageView(this);
    v.setScaleType(ImageView.ScaleType.CENTER_CROP);
    v.setBackground(Ink.box(k.density, 0xff131d2a, 14, 0xff223044));
    int in = k.dp(8);
    v.setPadding(in, in, in, in);
    int side = side();
    k.add(c, v, side, Math.round(side * 1.08f));
    k.gap(c, 8);
    k.put(c, k.one(k.strong("Brisa, a raposa", 14.5f, Ink.TEXT)));
    k.gap(c, 2);
    k.put(c, k.one(k.text("Para experimentar", 12, Ink.WARM)));
    Bitmap b = pics.get("brisa");
    if (b != null) v.setImageBitmap(b);
    else looks.execute(() -> {
      try (InputStream s = getAssets().open("capa-desenhar.jpg")) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = 3;
        Bitmap q = BitmapFactory.decodeStream(s, null, o);
        handler.post(() -> {
          if (q == null) return;
          pics.put("brisa", q);
          v.setImageBitmap(q);
        });
      } catch (IOException | OutOfMemoryError e) {
        return; // Without the picture it opens just the same.
      }
    });
    c.setContentDescription("Brisa, a raposa. Exemplo com camadas");
    k.act(c, () -> startActivity(new Intent(this, Atelier.class).putExtra("brisa", true)));
    k.hold(c, () -> k.confirm("Tirar o exemplo daqui?", "Ele volta em Novo, no fim da lista.", "Tirar", () -> {
      p.edit().putBoolean("brisaFora", true).apply();
      cells.notifyDataSetChanged();
    }));
    return c;
  }

  private void open(Art a) {
    if (Health.stuck(this, a.file.getName())) {
      Kit.Sheet s = k.sheet("Este desenho fechou o app");
      s.say("Foi assim nas duas últimas vezes em que ele estava aberto. Talvez peça mais memória do que o tablet tem livre: feche outros apps, ou desligue e ligue o tablet, e tente de novo. Nada foi apagado.");
      s.go("Abrir mesmo assim", "brush", Kit.MAIN, () -> {
        Health.at(this, null);
        open(a);
      });
      s.go("Agora não", null, Kit.SECOND, () -> {});
      s.show();
      return;
    }
    startActivity(new Intent(this, Atelier.class).putExtra("arquivo", a.file.getName()));
  }

  // ---- What each one can do ----------------------------------------------------------------------------

  private void options(Art a) {
    Kit.Sheet s = k.sheet(a.name);
    s.go("Abrir", "brush", Kit.MAIN, () -> open(a));
    s.go("Mudar o nome", "edit", Kit.SECOND, () -> k.ask("Nome do desenho", "Nome", a.name, "Salvar", n -> rename(a, n)));
    s.go("Duplicar", "copy", Kit.SECOND, () -> twin(Collections.singletonList(a)));
    s.go("Guardar uma cópia do projeto", "file", Kit.SECOND, () -> Out.place(this, k, io, a.name, Out.PROJECT, (f, step) -> {
      try (FileInputStream in = new FileInputStream(a.file);
          FileOutputStream o = new FileOutputStream(f)) {
        Work.copy(in, o, Long.MAX_VALUE);
      }
      return true;
    }));
    s.go("Apagar", "trash", Kit.DANGER, () -> remove(Collections.singletonList(a)));
    s.say("Para enviar em PNG, PSD ou vídeo, abra o desenho e toque na ferramenta, no alto.");
    s.show();
  }

  /** Only the name in the file changes; the layers go as they are. */
  private void rename(Art a, String name) {
    String n = name.length() > 60 ? name.substring(0, 60) : name;
    io.execute(
        () -> {
          boolean ok;
          try {
            Work.rename(a.file, a.file, n);
            ok = true;
          } catch (Exception e) {
            ok = false;
          }
          boolean done = ok;
          handler.post(() -> {
            if (!done) k.toast("Não foi possível mudar o nome.");
            else if (a.file.getName().equals(p.getString("lastArt", ""))) p.edit().putString("lastArtName", n).apply();
            load();
          });
        });
  }

  private void twin(List<Art> some) {
    k.toast("Duplicando…");
    io.execute(
        () -> {
          boolean ok = true;
          for (Art a : some)
            try {
              String n = a.name.length() > 52 ? a.name.substring(0, 52) : a.name;
              Work.rename(a.file, Work.fresh(folder), n + " cópia");
            } catch (Exception e) {
              ok = false;
            }
          boolean done = ok;
          handler.post(() -> {
            if (!done) k.toast("Não foi possível duplicar. Veja se há espaço no tablet.");
            load();
          });
        });
  }

  private void remove(List<Art> some) {
    k.confirm(some.size() == 1 ? "Apagar “" + some.get(0).name + "”?" : "Apagar " + some.size() + " desenhos?", "Não dá para trazer de volta. Quem quiser guardar, faça antes uma cópia do projeto.", "Apagar", Kit.DANGER, () -> {
      for (Art a : some) {
        if (!a.file.delete()) continue;
        Reel.of(a.file).delete();
        if (a.file.getName().equals(p.getString("lastArt", ""))) p.edit().remove("lastArt").remove("lastArtName").remove("lookOf").apply();
      }
      picked = null;
      build();
      grid.setAdapter(cells);
      load();
    });
  }

  /** The drawings, one after the other, become a comic of the library. */
  private void comic(List<Art> some) {
    // In the order they were made, the way pages are drawn; the first one is the cover.
    List<Art> pages = new ArrayList<>(some);
    Collections.sort(pages, (a, b) -> a.name.compareToIgnoreCase(b.name));
    StringBuilder s = new StringBuilder("As páginas entram pela ordem do nome:\n");
    for (int i = 0; i < Math.min(8, pages.size()); i++) s.append("\n").append(i + 1).append(". ").append(pages.get(i).name);
    if (pages.size() > 8) s.append("\n… e mais ").append(pages.size() - 8);
    Kit.Sheet q = k.sheet("Virar uma HQ");
    q.say(s);
    q.go("Escolher o título", "book", Kit.MAIN, () -> k.ask("Título da HQ", "Título", "Minha HQ", "Criar", name -> {
      Kit.Sheet w = k.sheet("Montando a HQ…");
      w.dialog.setCancelable(false);
      TextView t = w.say("Página 1 de " + pages.size());
      w.show();
      io.execute(() -> {
        File to = Home.shelf(this, name);
        boolean ok = to != null;
        File part = new File(to + ".part");
        Engine.start();
        try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(new BufferedOutputStream(new FileOutputStream(part)))) {
          z.setLevel(0);
          for (int i = 0; i < pages.size(); i++) {
            int n = i + 1;
            handler.post(() -> t.setText("Página " + n + " de " + pages.size()));
            Work d = Work.read(this, pages.get(i).file, false);
            Bitmap b = null;
            try {
              d.refresh();
              b = Bitmap.createBitmap(d.w, d.h, Bitmap.Config.ARGB_8888);
              Engine.some(d.doc, 0, d.layers.size(), d.paper ? d.color | 0xff000000 : Color.WHITE, b);
              z.putNextEntry(new java.util.zip.ZipEntry(String.format(Locale.US, "%03d.jpg", n)));
              Work.ok(b.compress(Bitmap.CompressFormat.JPEG, 92, z));
              z.closeEntry();
            } finally {
              d.close();
              if (b != null) b.recycle();
            }
          }
        } catch (Exception | OutOfMemoryError e) {
          ok = false;
        }
        ok = ok && part.renameTo(to);
        if (!ok) part.delete();
        boolean done = ok;
        handler.post(() -> {
          w.close();
          if (isDestroyed()) return;
          if (!done) {
            k.toast("Não foi possível montar a HQ. Veja se há espaço no tablet.");
            return;
          }
          Kit.Sheet r = k.sheet("Sua HQ está na biblioteca");
          r.say("“" + name + "” aparece no CloudPanels, junto das que estão neste tablet.");
          r.go("Ler agora", "library", Kit.MAIN, () -> startActivity(new Intent(this, Home.class).putExtra("destino", "biblioteca")));
          r.go("Continuar aqui", null, Kit.SECOND, () -> {});
          r.show();
        });
      });
    }));
    q.show();
  }

  // ---- New ones -------------------------------------------------------------------------------------------

  private static final Object[][] SIZES = {
    {"Tablet em pé", 900, 1536, "Preenche a tela. Bom para começar."},
    {"Tablet deitado", 1536, 900, "Preenche a tela virada."},
    {"Página de HQ", 1100, 1692, "Com os quadros prontos, se quiser."},
    {"Quadrado", 1400, 1400, "Para o Instagram."},
    {"Retrato para o celular", 1080, 1920, "Stories e papel de parede."},
    {"Folha A5", 1240, 1754, "Para imprimir pequeno."},
    {"Folha A4", 1654, 2339, "Para imprimir. Poucas camadas."},
    {"Leve", 768, 1024, "Muitas camadas, traço rápido."}
  };

  private void fresh() {
    Kit.Sheet s = k.sheet("Folha nova");
    for (Object[] o : SIZES) {
      int w = (Integer) o[1], h = (Integer) o[2], most = Work.most(this, w, h);
      LinearLayout l = k.line(s.body, null, (String) o[0], w + " × " + h + "   ·   " + most + " camadas\n" + o[3], () -> {
        s.close();
        if (o[0].equals("Página de HQ")) panels(w, h);
        else start(w, h, 0);
      });
      l.setContentDescription((String) o[0]);
    }
    s.go("Outro tamanho", "edit", Kit.SECOND, this::other);
    s.go("A partir de uma foto", "image", Kit.SECOND, () -> {
      photoW = 1200;
      photoH = 1200;
      ask("image/*", PHOTO);
    });
    if (p.getBoolean("brisaFora", false)) s.go("O exemplo da raposa", "star", Kit.SECOND, () -> {
      p.edit().remove("brisaFora").apply();
      startActivity(new Intent(this, Atelier.class).putExtra("brisa", true));
    });
    s.show();
  }

  private void panels(int w, int h) {
    Kit.Sheet s = k.sheet("Quadros da página");
    LinearLayout r = null;
    for (int i = 0; i < Pages.NAMES.length; i++) {
      int n = i;
      if (i % 3 == 0) {
        if (r != null) k.gap(s.body, 12);
        k.put(s.body, r = k.row());
      } else k.gap(r, 12);
      LinearLayout c = k.pad(k.col(), 8, 9);
      c.setGravity(Gravity.CENTER_HORIZONTAL);
      c.setBackground(Ink.touch(k.density, Ink.RAISED, 12, 0xff38465a));
      ImageView v = new ImageView(this);
      Bitmap b = Bitmap.createBitmap(130, 200, Bitmap.Config.ARGB_8888);
      b.eraseColor(Color.WHITE);
      if (i > 0) new Canvas(b).drawBitmap(Pages.frames(130, 200, i), 0, 0, null);
      v.setImageBitmap(b);
      k.add(c, v, 78, 120);
      k.gap(c, 7);
      k.add(c, k.one(k.text(Pages.NAMES[i], 12.5f, Ink.TEXT)), -2, -2);
      c.setContentDescription(Pages.NAMES[i]);
      k.act(c, () -> {
        s.close();
        start(w, h, n);
      });
      k.add(r, c, 0, -2, 1);
    }
    s.show();
  }

  private void other() {
    Kit.Sheet s = k.sheet("Outro tamanho");
    int[] v = {p.getInt("folhaW", 1200), p.getInt("folhaH", 1600)};
    TextView t = k.strong("", 22, Ink.TEXT), n = k.text("", 13.5f, Ink.MUTED);
    TextView[] go = new TextView[1];
    k.gap(s.body, 4);
    k.put(s.body, t);
    k.gap(s.body, 3);
    k.put(s.body, n);
    Runnable tell = () -> {
      t.setText(v[0] + " × " + v[1]);
      boolean ok = Work.size(v[0], v[1]);
      int most = ok ? Work.most(this, v[0], v[1]) : 0;
      n.setText(!ok ? "Grande demais para este tablet." : "Até " + most + " camadas." + (most < 6 ? " Com folha menor cabem mais." : ""));
      n.setTextColor(ok ? Ink.MUTED : Ink.RED);
      if (go[0] != null) go[0].setEnabled(ok);
      if (go[0] != null) go[0].setAlpha(ok ? 1 : .4f);
    };
    k.gap(s.body, 8);
    k.put(s.body, k.text("Largura", 13, Ink.DIM));
    k.put(s.body, k.slider("Largura", 10, 200, v[0] / 20, (x, up) -> {
      v[0] = x * 20;
      tell.run();
    }));
    k.put(s.body, k.text("Altura", 13, Ink.DIM));
    k.put(s.body, k.slider("Altura", 10, 200, v[1] / 20, (x, up) -> {
      v[1] = x * 20;
      tell.run();
    }));
    go[0] = s.go("Criar", "check", Kit.MAIN, () -> {
      p.edit().putInt("folhaW", v[0]).putInt("folhaH", v[1]).apply();
      start(v[0], v[1], 0);
    });
    tell.run();
    s.show();
  }

  private void start(int w, int h, int panels) {
    startActivity(new Intent(this, Atelier.class).putExtra("w", w).putExtra("h", h).putExtra("quadros", panels).putExtra("nome", next()));
  }

  private String next() {
    int n = 0;
    for (Art a : all) if (a.name.matches("Desenho [0-9]{1,6}")) n = Math.max(n, Integer.parseInt(a.name.substring(8)));
    return "Desenho " + (n + 1);
  }

  // ---- From elsewhere ----------------------------------------------------------------------------------------

  private void bring() {
    Kit.Sheet s = k.sheet("Trazer");
    s.say("Projetos da Brisa (.cpstudio), arquivos PSD do Procreate ou do Photoshop, com as camadas, e imagens.");
    s.go("Escolher o arquivo", "file", Kit.MAIN, () -> ask("*/*", FILE));
    s.show();
  }

  private void ask(String type, int code) {
    for (String act : new String[] {Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT})
      try {
        startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType(type), code);
        return;
      } catch (ActivityNotFoundException next) {
        continue;
      }
    k.toast("Este tablet não tem de onde escolher arquivos.");
  }

  protected void onActivityResult(int what, int result, Intent i) {
    super.onActivityResult(what, result, i);
    if (result != RESULT_OK || i == null || i.getData() == null) return;
    Uri u = i.getData();
    if (what == Atelier.EXPORT) Out.finish(this, k, io, u);
    else if (what == PHOTO) photo(u);
    else if (what == FILE) file(u);
  }

  /** A sheet in the shape of the picture. */
  private void photo(Uri u) {
    k.toast("Abrindo a imagem…");
    io.execute(
        () -> {
          int w = 0, h = 0;
          try (InputStream in = getContentResolver().openInputStream(u)) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(in, null, o);
            boolean side = Turned.of(getContentResolver(), u) % 180 != 0;
            w = side ? o.outHeight : o.outWidth;
            h = side ? o.outWidth : o.outHeight;
          } catch (Exception | OutOfMemoryError e) {
            w = 0;
          }
          float s = w <= 0 || h <= 0 ? 0 : Math.min(1, (float) Math.sqrt(1.7 * Work.M / ((double) w * h)));
          int nw = Math.max(64, Math.round(w * s)), nh = Math.max(64, Math.round(h * s));
          handler.post(
              () -> {
                if (s == 0 || !Work.size(nw, nh)) k.toast("Esta imagem não abriu. Tente PNG ou JPG.");
                else startActivity(new Intent(this, Atelier.class).putExtra("w", nw).putExtra("h", nh).putExtra("nome", next()).putExtra("foto", u.toString()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).setData(u));
              });
        });
  }

  /** A project, with its layers, or a picture. */
  private void file(Uri u) {
    Kit.Sheet s = k.sheet("Trazendo…");
    s.dialog.setCancelable(false);
    s.say("Lendo o arquivo. Os grandes levam um pouco.");
    s.show();
    io.execute(
        () -> {
          String bad = null, name = "file".equals(u.getScheme()) && u.getLastPathSegment() != null ? u.getLastPathSegment().replaceAll("[.][A-Za-z0-9]{2,9}$", "") : "Importado";
          File got = null, t = null;
          boolean picture = false;
          try {
            android.database.Cursor q = getContentResolver().query(u, new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (q != null) {
              if (q.moveToFirst() && q.getString(0) != null) name = q.getString(0).replaceAll("[.][A-Za-z0-9]{2,9}$", "");
              q.close();
            }
          } catch (RuntimeException unnamed) {
            // The name it had serves.
          }
          if (name.trim().isEmpty()) name = "Importado";
          if (name.length() > 60) name = name.substring(0, 60);
          try {
            t = File.createTempFile("trazer", ".tmp", getCacheDir());
            try (InputStream in = getContentResolver().openInputStream(u);
                OutputStream o = new FileOutputStream(t)) {
              Work.ok(in != null);
              Work.copy(in, o, 400L * Work.M);
            }
            byte[] head = new byte[4];
            try (FileInputStream in = new FileInputStream(t)) {
              Work.ok(in.read(head) == 4);
            }
            if (Psd.is(t)) {
              Engine.start();
              Work w = Psd.read(this, t, name);
              try {
                File to = Work.fresh(folder);
                w.write(to);
                got = to;
              } finally {
                w.close();
              }
            } else if (head[0] == 'P' && head[1] == 'K') {
              // Read from end to end before it is kept.
              Engine.start();
              Work w = Work.read(this, t, true);
              try {
                File to = Work.fresh(folder);
                w.write(to);
                got = to;
              } finally {
                w.close();
              }
            } else picture = true;
          } catch (OutOfMemoryError e) {
            bad = "Este desenho é grande demais para a memória do tablet.";
          } catch (Exception e) {
            bad = "cores".equals(e.getMessage()) ? "Este PSD usa outro tipo de cor. Salve em RGB de 8 bits e tente de novo." : "Não reconheci este arquivo, ou ele é grande demais para o tablet.";
          } finally {
            if (t != null) t.delete();
          }
          File done = got;
          String why = bad;
          boolean pic = picture;
          handler.post(
              () -> {
                s.close();
                if (pic) photo(u);
                else if (done == null) k.toast(why);
                else startActivity(new Intent(this, Atelier.class).putExtra("arquivo", done.getName()));
              });
        });
  }
}
