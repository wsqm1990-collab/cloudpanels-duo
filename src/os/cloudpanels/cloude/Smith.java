package os.cloudpanels.cloude;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.brisa.Turned;

/** Where one chooses how the tablet shuts, what opens it and what it looks like. */
public final class Smith {
  private Smith() {}

  /** What was asked of Android: a picture. */
  public static final int PICTURE = 97;

  static String state(Context c) {
    int n = new Keep(c).kind();
    return n == Keep.OFF ? "Desligada. Escolha uma imagem e como abrir." : n == Keep.SLIDE ? "Deslizar para abrir" : n == Keep.CODE ? "Com código de números" : "Com padrão de desenho";
  }

  /** What there is to know before changing anything: the code there is now. */
  static void open(Kit k, Runnable changed) {
    Keep keep = new Keep(k.a);
    if (!keep.secret()) page(k, keep, changed);
    else prove(k, keep, () -> page(k, keep, changed));
  }

  private static float cell(Kit k, int kind) {
    float most = Math.min(k.width() - 28, 520) - 44;
    return kind == Keep.DRAW ? Math.min(k.land() ? 128 : 148, most / 3) : Math.min(k.land() ? 80 : 98, most / 3.3f);
  }

  private static boolean comic(Kit k, Keep keep) {
    return Sky.which(k.a, keep.look()) == Sky.GUARD;
  }

  private static void prove(Kit k, Keep keep, Runnable then) {
    boolean code = keep.kind() == Keep.CODE;
    Kit.Sheet s = k.sheet("Tela de bloqueio");
    TextView say = s.say(code ? "Digite o código de agora." : "Desenhe o padrão de agora.");
    Board[] b = new Board[1];
    b[0] = new Board(k, keep.kind(), code ? keep.size() : 0, comic(k, keep), keep.trace(), cell(k, keep.kind()), (t, done) -> {
      if (!done) return;
      long wait = keep.wait_();
      if (wait > 0) {
        b[0].wrong();
        say.setText("Muitas tentativas. Espere " + (wait + 999) / 1000 + " s.");
        say.setTextColor(Ink.WARM);
        return;
      }
      b[0].busy(true);
      apart(() -> {
        boolean yes = keep.fits(t, false);
        if (yes) keep.right();
        else keep.wrong();
        return yes;
      }, yes -> {
        if (!s.on()) return;
        if (yes) {
          s.close();
          then.run();
          return;
        }
        b[0].wrong();
        say.setText(code ? "Código errado. Tente de novo." : "Não é esse padrão. Tente de novo.");
        say.setTextColor(Ink.WARM);
      });
    });
    k.gap(s.body, 8);
    center(k, s, b[0]);
    s.show();
  }

  private static void center(Kit k, Kit.Sheet s, View v) {
    LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-2, -2);
    at.gravity = Gravity.CENTER_HORIZONTAL;
    s.body.addView(v, at);
  }

  // ---- All of it ---------------------------------------------------------------------------------------

  private static void page(Kit k, Keep keep, Runnable changed) {
    Kit.Sheet s = k.sheet("Tela de bloqueio").wide(560);
    s.onClose = () -> {
      if (changed != null) changed.run();
    };
    fill(k, keep, s);
    s.show();
  }

  private static final String[] WAYS = {"Desligada", "Deslizar", "Código", "Padrão"};
  private static final int[] DELAYS = {0, 60, 300, 1800};
  private static final String[] SAID = {"Assim que a tela apaga", "1 minuto depois", "5 minutos depois", "30 minutos depois"};
  private static final String[] TELLS = {"Nada", "Só a hora", "A hora e o que é"};

  private static void fill(Kit k, Keep keep, Kit.Sheet s) {
    Runnable again = () -> {
      if (!s.on()) return;
      fill(k, keep, s);
      s.fit();
    };
    LinearLayout in = s.body;
    in.removeAllViews();
    int kind = keep.kind(), look = keep.look();
    k.put(in, k.strong("A imagem", 13.5f, Ink.LIME));
    k.gap(in, 10);
    LinearLayout r = k.row();
    for (int i = 0; i < Sky.NAMES.length; i++) {
      int n = i;
      if (i > 0) k.gap(r, 11);
      k.add(r, picture(k, i, i == look, () -> {
        if (n == Sky.MINE) mine(k, keep, again);
        else {
          keep.look(n);
          again.run();
        }
      }), 0, Kit.WRAP, 1);
    }
    k.put(in, r);
    k.gap(in, 20);
    k.put(in, k.strong("Como abrir", 13.5f, Ink.LIME));
    k.gap(in, 10);
    HorizontalScrollView side = new HorizontalScrollView(k.a);
    side.setHorizontalScrollBarEnabled(false);
    side.addView(k.tabs(WAYS, null, kind, n -> {
      if (n <= Keep.SLIDE) {
        keep.plain(n);
        again.run();
      } else make(k, keep, n, again);
    }));
    k.put(in, side);
    k.gap(in, 11);
    k.put(in, k.text(
        kind == Keep.OFF ? "O tablet não tranca. Quem o liga já entra."
            : kind == Keep.SLIDE ? "A tela aparece, e quem desliza entra. Para proteger o que é seu, escolha um código ou um padrão."
            : kind == Keep.CODE ? "Só entra quem sabe o código de " + keep.size() + " números."
            : "Só entra quem sabe o desenho que liga os pontos.", 14, Ink.MUTED));
    if (kind != Keep.OFF) {
      k.gap(in, 18);
      LinearLayout c = k.col();
      k.put(in, c);
      int at = 0;
      for (int i = 0; i < DELAYS.length; i++) if (DELAYS[i] == keep.delay()) at = i;
      int on = at;
      k.setting(c, "clock", "Trancar", null, k.select(SAID[at], () -> k.choose("Trancar", Arrays.asList(SAID), on, n -> {
        keep.delay(DELAYS[n]);
        again.run();
      })));
      k.setting(c, "calendar", "Da agenda, mostrar", "Para quem olha a tela trancada.", k.select(TELLS[keep.tells()], () -> k.choose("Da agenda, mostrar", Arrays.asList(TELLS), keep.tells(), n -> {
        keep.tells(n);
        again.run();
      })));
      if (kind == Keep.DRAW) k.setting(c, "eye", "Mostrar o traço", "Desligado, ninguém vê o que você desenha.", k.flip("Mostrar o traço", keep.trace(), keep::trace));
      k.gap(in, 10);
      s.go("Trancar agora, para ver", "lock", Kit.MAIN, () -> new Handler(Looper.getMainLooper()).postDelayed(Gate::now, 120));
      if (kind >= Keep.CODE) {
        s.stay(kind == Keep.CODE ? "Trocar o código" : "Trocar o padrão", "edit", Kit.SECOND, () -> make(k, keep, kind, again));
        s.stay("Ver um novo código de reserva", "camera", Kit.SECOND, () -> {
          String f = Keep.figures();
          apart(() -> {
            keep.spare(f);
            return true;
          }, yes -> spare(k, f, () -> k.toast("O código de reserva de antes não vale mais")));
        });
      }
      if (!Care.home(k.a)) {
        s.say("Assim, a tela protege o CLOUDE OS. Para ela trancar o tablet inteiro, use o CLOUDE OS como sistema.");
        s.go("Usar como sistema do tablet", "home", Kit.SECOND, () -> Care.settle(k));
      }
      if (secure(k.a)) {
        s.say("O Android também está pedindo uma senha. Para digitar uma vez só, escolha Nenhum no bloqueio dele.");
        s.go("Abrir o bloqueio do Android", "tablet", Kit.SECOND, () -> Quick.system(k, "android.app.action.SET_NEW_PASSWORD"));
      }
    }
  }

  private static boolean secure(Context c) {
    KeyguardManager m = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
    return m != null && m.isKeyguardSecure();
  }

  private static View picture(Kit k, int look, boolean on, Runnable r) {
    LinearLayout c = k.col();
    FrameLayout f = new FrameLayout(k.a);
    f.setPadding(k.dp(3), k.dp(3), k.dp(3), k.dp(3));
    f.setBackground(Ink.box(k.density, on ? 0x2ac5ef62 : 0, 15, on ? Ink.LIME : 0xff33415a));
    Pic p = new Pic(k.a, k.dp(12));
    p.fy = look == Sky.GUARD ? .28f : .72f;
    boolean mine = look == Sky.MINE;
    if (!mine || Sky.mine(k.a).isFile()) p.load(mine ? Sky.mine(k.a) : null, mine ? null : Sky.file(look, false), 200);
    f.addView(p, new FrameLayout.LayoutParams(-1, k.dp(k.land() ? 150 : 196)));
    if (mine && !Sky.mine(k.a).isFile()) {
      ImageView v = new ImageView(k.a);
      v.setScaleType(ImageView.ScaleType.CENTER);
      v.setImageDrawable(k.glyph("image", 34, Ink.MUTED));
      f.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }
    k.put(c, f);
    k.gap(c, 8);
    TextView t = k.most(on ? k.strong(Sky.NAMES[look], 13, Ink.LIME) : k.text(Sky.NAMES[look], 13, Ink.TEXT), 2);
    t.setGravity(Gravity.CENTER_HORIZONTAL);
    k.put(c, t);
    c.setContentDescription(Sky.NAMES[look] + (on ? ", escolhida" : ""));
    k.act(c, r);
    return c;
  }

  // ---- A picture of the owner ------------------------------------------------------------------------------

  /** Who waits for the picture that Android was asked for. */
  private static Runnable waiting;

  private static void mine(Kit k, Keep keep, Runnable again) {
    Kit.Sheet s = k.sheet("Uma imagem minha");
    boolean any = Sky.mine(k.a).isFile();
    if (any && keep.look() != Sky.MINE)
      s.go("Usar a que já está aqui", "check", Kit.MAIN, () -> {
        keep.look(Sky.MINE);
        again.run();
      });
    s.go("Escolher no tablet", "image", any ? Kit.SECOND : Kit.MAIN, () -> {
      waiting = again;
      for (String act : new String[] {Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT})
        try {
          k.a.startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICTURE);
          return;
        } catch (ActivityNotFoundException next) {
          continue;
        }
      k.toast("Este tablet não tem de onde escolher imagens.");
    });
    s.say("Um desenho seu também serve: em Desenhar, abra a galeria, segure o desenho e toque em Usar na tela de bloqueio.");
    s.show();
  }

  /** The picture came. */
  static void came(Kit k, Uri u) {
    Runnable then = waiting;
    waiting = null;
    Context c = k.a.getApplicationContext();
    k.toast("Abrindo a imagem…");
    apart(() -> {
      try {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
          BitmapFactory.decodeStream(in, null, o);
        }
        if (o.outWidth <= 0) return false;
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 1280) o.inSampleSize *= 2;
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
          return keep(c, BitmapFactory.decodeStream(in, null, o), Turned.of(c.getContentResolver(), u));
        }
      } catch (Exception | OutOfMemoryError e) {
        return false;
      }
    }, yes -> {
      if (!yes) k.toast("Esta imagem não abriu. Tente PNG ou JPG.");
      else if (then != null) then.run();
    });
  }

  /** From now this is the one of the lock. Not on the main thread. */
  public static boolean keep(Context c, Bitmap b, int turned) {
    if (b == null) return false;
    try {
      float s = Math.min(1, 1280f / Math.max(b.getWidth(), b.getHeight()));
      if (s < 1 || turned != 0 || b.hasAlpha()) {
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postRotate(turned);
        RectF r = new RectF(0, 0, b.getWidth(), b.getHeight());
        m.mapRect(r);
        m.postTranslate(-r.left, -r.top);
        Bitmap flat = Bitmap.createBitmap(Math.max(1, Math.round(r.width())), Math.max(1, Math.round(r.height())), Bitmap.Config.ARGB_8888);
        flat.eraseColor(Color.WHITE);
        new Canvas(flat).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        b = flat;
      }
      File f = Sky.mine(c), t = new File(f + ".part");
      try (FileOutputStream out = new FileOutputStream(t)) {
        if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) return false;
      }
      if (!t.renameTo(f)) return false;
      new Keep(c).look(Sky.MINE);
      return true;
    } catch (IOException | OutOfMemoryError e) {
      return false;
    }
  }

  /** A drawing of the owner is the picture now. */
  public static void chosen(Kit k) {
    if (Gate.on()) {
      k.toast("Pronto. É a imagem da tela de bloqueio");
      return;
    }
    k.confirm("A imagem está guardada", "A tela de bloqueio está desligada. Quer escolher agora como ela abre?", "Escolher", () -> open(k, null));
  }

  // ---- A new code or pattern -----------------------------------------------------------------------------------

  private static void make(Kit k, Keep keep, int kind, Runnable done) {
    boolean code = kind == Keep.CODE, comic = comic(k, keep);
    Kit.Sheet s = k.sheet(code ? "Crie um código" : "Crie um padrão");
    TextView say = s.say("");
    k.gap(s.body, 6);
    FrameLayout place = new FrameLayout(k.a);
    k.put(s.body, place);
    TextView[] go = new TextView[1];
    String[] now = {"", null}; // What is being made, and the first time.
    Board[] b = new Board[1];
    Runnable[] first = new Runnable[1], second = new Runnable[1];
    FrameLayout.LayoutParams mid = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    first[0] = () -> {
      now[0] = "";
      now[1] = null;
      say.setText(code ? "De 4 a 8 números." : "Ligue pelo menos 4 pontos, sem tirar o dedo ou a caneta da tela.");
      say.setTextColor(Ink.MUTED);
      go[0].setVisibility(code ? View.VISIBLE : View.GONE);
      go[0].setEnabled(false);
      place.removeAllViews();
      place.addView(b[0] = new Board(k, kind, 0, comic, true, cell(k, kind), (t, end) -> {
        now[0] = t;
        if (code) go[0].setEnabled(t.length() >= Keep.SHORT);
        else if (end && t.length() < Keep.SHORT) {
          b[0].wrong();
          say.setText("Ficou curto. Ligue pelo menos 4 pontos.");
          say.setTextColor(Ink.WARM);
        } else if (end) {
          b[0].right();
          b[0].postDelayed(second[0], 420);
        }
      }), mid);
    };
    second[0] = () -> {
      if (!s.on()) return;
      now[1] = now[0];
      say.setText(code ? "Digite de novo, para confirmar." : "Desenhe de novo, para confirmar.");
      say.setTextColor(Ink.LIME);
      go[0].setVisibility(View.GONE);
      place.removeAllViews();
      place.addView(b[0] = new Board(k, kind, code ? now[1].length() : 0, comic, true, cell(k, kind), (t, end) -> {
        if (!end) return;
        if (!t.equals(now[1])) {
          b[0].wrong();
          b[0].postDelayed(() -> {
            first[0].run();
            say.setText("Não ficou igual. Comece de novo.");
            say.setTextColor(Ink.WARM);
          }, 700);
          return;
        }
        b[0].right();
        String f = Keep.figures();
        b[0].postDelayed(() -> {
          s.close();
          spare(k, f, () -> apart(() -> {
            keep.set(kind, t, f);
            return true;
          }, yes -> {
            k.toast(code ? "Pronto. O tablet agora pede o código" : "Pronto. O tablet agora pede o padrão");
            done.run();
          }));
        }, 320);
      }), mid);
    };
    go[0] = s.stay("Continuar", null, Kit.MAIN, second[0]);
    go[0].setGravity(Gravity.CENTER);
    first[0].run();
    s.show();
  }

  /** The figures for who forgets, to be photographed. done: they were. */
  private static void spare(Kit k, String f, Runnable done) {
    Kit.Sheet s = k.sheet("Fotografe este código");
    s.say("É o seu código de reserva. Se um dia você esquecer, ele abre o tablet. Tire uma foto com o celular agora: ele não aparece de novo.");
    TextView t = k.title(f.substring(0, 4) + "  " + f.substring(4), k.width() < 420 ? 38 : 50);
    t.setGravity(Gravity.CENTER);
    t.setTextColor(Ink.LIME);
    k.pad(t, 8, 20);
    t.setBackground(Ink.box(k.density, 0xff0a111b, 14, 0xff33415a));
    t.setContentDescription("Código de reserva " + f);
    k.gap(s.body, 8);
    k.put(s.body, t);
    k.gap(s.body, 8);
    s.go("Já tirei a foto", "camera", Kit.MAIN, done);
    s.dialog.setCanceledOnTouchOutside(false);
    s.show();
  }

  /** Whoever went in another way makes a new one. */
  static void again(Kit k, String said) {
    Keep keep = new Keep(k.a);
    Kit.Sheet s = k.sheet("Você entrou");
    s.say(said);
    s.go("Criar um código", "lock", Kit.MAIN, () -> make(k, keep, Keep.CODE, () -> {}));
    s.go("Criar um padrão", "panels", Kit.SECOND, () -> make(k, keep, Keep.DRAW, () -> {}));
    s.go("Agora não", null, Kit.GHOST, () -> {});
    s.show();
  }

  // ---- Apart ------------------------------------------------------------------------------------------------

  private interface Work {
    boolean run();
  }

  private interface Then {
    void done(boolean yes);
  }

  private static void apart(Work w, Then t) {
    Handler main = new Handler(Looper.getMainLooper());
    new Thread("tranca") {
      public void run() {
        boolean yes = w.run();
        main.post(() -> t.done(yes));
      }
    }.start();
  }
}
