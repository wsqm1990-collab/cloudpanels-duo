package os.cloudpanels.studio;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** The first minutes with the app, in moving pictures. It can be seen again from the settings. */
final class Tour {
  private static final String[][] PAGES = {
    {
      "Seu tablet, duas portas",
      "Uma para ler, outra para desenhar. Toque em uma delas e continue exatamente de onde parou."
    },
    {
      "Segure para escolher",
      "Um toque longo em Ler abre a biblioteca. Um toque longo em Desenhar abre a galeria."
    },
    {
      "Suas HQs vêm do MEGA",
      "No celular, o arquivo CloudPanels_QR transforma o link da pasta em um QR Code. Mostre para a"
          + " câmera do tablet. As páginas vêm aos poucos; para ler sem internet, salve no cartão."
    },
    {
      "Virar é só tocar",
      "Toque nos lados, ou deslize. No meio aparecem os controles. Com dois dedos você aproxima, e as"
          + " letras pequenas ficam nítidas."
    },
    {
      "Tablet e iPad na mesma página",
      "Entre com a conta de sincronização do CloudPanels. Pare de ler em um aparelho e continue no"
          + " outro, sem procurar nada."
    },
    {
      "Desenhe com a mão apoiada",
      "Um dedo ou a caneta desenha. Dois dedos movem e aproximam a folha. Um toque rápido com os dois"
          + " desfaz o último traço."
    },
    {
      "Ligar já no Duo",
      "Se quiser, o Duo vira a tela inicial do tablet. Para voltar à da Samsung, segure o logotipo no"
          + " alto da tela e toque em Restaurar."
    }
  };

  private final Studio s;
  private final Runnable end;
  private int page;
  private TextView title, text, next, back, extra;
  private Scene scene;
  private Dots dots;

  Tour(Studio s, Runnable end) {
    this.s = s;
    this.end = end;
  }

  View view() {
    LinearLayout all = s.pad(s.box(s.land), s.width < 420 ? 18 : 30, 14);
    all.setBackgroundColor(Skin.BG);
    scene = new Scene();
    LinearLayout copy = s.col();
    if (s.land) {
      s.put(all, scene, 0, Skin.W, 1);
      s.gap(all, 24);
      s.put(all, copy, 0, Skin.W, 1);
      copy.setGravity(Gravity.CENTER_VERTICAL);
    } else {
      s.put(all, scene, Skin.W, 0, 1.75f);
      s.put(all, copy, Skin.W, 0, 1);
    }
    dots = s.add(copy, new Dots(), Skin.W, 26);
    s.gap(copy, s.land ? 8 : 14);
    title = s.add(copy, s.label("", s.width < 420 ? 23 : 30, Skin.TXT, true), Skin.W, Skin.H);
    s.gap(copy, 10);
    text = s.label("", s.width < 420 ? 15 : 18, 0xffc3d3e2, false);
    text.setLineSpacing(s.dp(5), 1);
    s.add(copy, text, Skin.W, Skin.H);
    s.gap(copy, 14);
    extra = s.add(copy, s.btn("", Skin.BLOCK, () -> {}), Skin.W, 48);
    if (!s.land) s.flex(copy);
    else s.gap(copy, 20);
    LinearLayout bar = s.add(copy, s.row(), Skin.W, 52);
    back = s.put(bar, s.btn("Pular", 0, () -> {}), 0, Skin.W, 1);
    s.gap(bar, 10);
    next = s.put(bar, s.btn("Avançar", Skin.LIME, () -> {}), 0, Skin.W, 1.6f);
    final GestureDetector swipe =
        new GestureDetector(
            s,
            new GestureDetector.SimpleOnGestureListener() {
              public boolean onDown(MotionEvent e) {
                return true;
              }

              public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) < Math.abs(vy) || Math.abs(vx) < s.dp(120)) return false;
                go(page + (vx < 0 ? 1 : -1));
                return true;
              }
            });
    all.setOnTouchListener(
        (v, e) -> {
          swipe.onTouchEvent(e);
          return true;
        });
    go(0);
    return all;
  }

  void go(int n) {
    if (n < 0) return;
    if (n >= PAGES.length) {
      end.run();
      return;
    }
    page = n;
    title.setText(PAGES[n][0]);
    text.setText(PAGES[n][1]);
    boolean last = n == PAGES.length - 1;
    set(back, n == 0 ? "Pular" : "Voltar", n == 0 ? end : () -> go(page - 1));
    set(next, last ? "Começar" : "Avançar", () -> go(page + 1));
    extra.setVisibility(View.GONE);
    if (n == 4 && !s.together.on()) show("Entrar na conta agora", s::account);
    if (last && !s.isDefaultHome())
      show(
          "Usar como tela inicial",
          () -> {
            end.run();
            s.setHome(true);
          });
    scene.show(n);
    dots.invalidate();
  }

  boolean back() {
    if (page == 0) return false;
    go(page - 1);
    return true;
  }

  private void show(String label, Runnable r) {
    extra.setVisibility(View.VISIBLE);
    set(extra, label, r);
  }

  private static void set(TextView v, String label, Runnable r) {
    v.setText(label);
    v.setOnClickListener(x -> r.run());
  }

  private final class Dots extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Dots() {
      super(s);
    }

    protected void onDraw(Canvas c) {
      float x = 0, y = getHeight() / 2f, h = s.dp(4);
      for (int i = 0; i < PAGES.length; i++) {
        float w = s.dp(i == page ? 26 : 8);
        p.setColor(i == page ? Skin.LIME : 0xff35506a);
        r.set(x, y - h, x + w, y + h);
        c.drawRoundRect(r, h, h, p);
        x += w + s.dp(7);
      }
      setContentDescription("Página " + (page + 1) + " de " + PAGES.length);
    }
  }

  /** The film of the page, about three seconds long, over and over. */
  private final class Scene extends View {
    private static final int LOOP = 3400;
    private final Films films = new Films(s.bold);
    private int kind;
    private long since;

    Scene() {
      super(s);
    }

    void show(int n) {
      kind = n;
      since = SystemClock.uptimeMillis();
      setContentDescription(PAGES[n][0]);
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float t = (SystemClock.uptimeMillis() - since) % LOOP / (float) LOOP;
      films.draw(c, kind, t, getWidth(), getHeight(), s.dp(24));
      if (getWindowToken() != null && isShown()) postInvalidateDelayed(45);
    }
  }
}
