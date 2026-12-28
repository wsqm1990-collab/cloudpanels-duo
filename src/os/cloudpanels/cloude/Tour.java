package os.cloudpanels.cloude;

import android.content.Intent;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import os.cloudpanels.reader.Together;

/** The first minutes with the tablet, in moving pictures. It can be seen again from the settings. */
final class Tour {
  private static final String[][] PAGES = {
    {
      "Este é o CLOUDE OS",
      "O tablet agora só faz o que você gosta: ler seus quadrinhos, desenhar e escrever. Sem lojas, sem avisos, sem distração."
    },
    {
      "Volte de onde parou",
      "Toque na HQ ou no desenho da tela inicial e continue na mesma página, no mesmo traço. Os botões pequenos abrem todo o resto."
    },
    {
      "Suas HQs vêm do MEGA",
      "Entre com o e-mail e a senha do seu MEGA e escolha a pasta, ou mostre o QR Code de um link para a câmera. As páginas vêm aos poucos; para ler sem internet, salve no cartão."
    },
    {
      "Virar é só tocar",
      "Toque nos lados, ou deslize. No meio aparecem os controles. Com dois dedos você aproxima, e as letras pequenas ficam nítidas."
    },
    {
      "Tablet e iPad na mesma página",
      "Entre com a conta de sincronização do CloudPanels. Pare de ler em um aparelho e continue no outro, sem procurar nada."
    },
    {
      "Desenhe com a mão apoiada",
      "Um dedo ou a caneta desenha. Dois dedos movem e aproximam a folha. Um toque rápido com os dois desfaz o último traço."
    },
    {
      "Escreva e marque seus dias",
      "Agenda por dia, semana e mês, com lembretes. Cadernos para escrever à mão, como no papel. E listas para riscar o que já foi."
    },
    {
      "Wi-Fi, luz e som à mão",
      "Os botões de baixo cuidam da rede, do brilho, da luz quente para ler à noite e do som. A tecla Menu abre o mesmo painel."
    },
    {
      "Só entra quem você quer",
      "Escolha a imagem da tela de bloqueio e como abrir: deslizando, com um código de números ou com um padrão de desenho."
    },
    {
      "O tablet já liga aqui",
      "Escolha o CLOUDE OS como sistema do tablet. Ele liga direto nesta tela, e o botão de início volta para cá. Dá para desfazer nos Ajustes."
    }
  };

  /** Which film goes with each page. */
  private static final int[] FILMS = {0, 1, 2, 3, 4, 5, 8, 6, 9, 7};

  private final Kit k;
  private final Runnable end;
  private int page;
  private TextView title, text, next, back, extra;
  private Scene scene;
  private Dots dots;
  private LinearLayout all;

  Tour(Kit k, Runnable end) {
    this.k = k;
    this.end = end;
  }

  View view() {
    boolean land = k.land(), narrow = k.width() < 420;
    all = land ? k.row() : k.col();
    k.pad(all, narrow ? 18 : 30, narrow ? 14 : 24);
    scene = new Scene();
    LinearLayout copy = k.col();
    if (land) {
      k.add(all, scene, 0, Kit.FILL, 1);
      k.gap(all, 28);
      k.add(all, copy, 0, Kit.FILL, 1);
    } else {
      k.add(all, scene, Kit.FILL, 0, 1.7f);
      k.add(all, copy, Kit.FILL, 0, 1);
    }
    if (land) k.push(copy);
    dots = k.add(copy, new Dots(), Kit.FILL, 34);
    title = k.put(copy, k.title("", narrow ? 24 : 32));
    k.gap(copy, 11);
    text = k.put(copy, k.text("", narrow ? 15 : 17.5f, 0xffc3cfdc));
    text.setLineSpacing(0, 1.32f);
    k.gap(copy, 16);
    extra = k.put(copy, k.button("", Kit.SECOND, () -> {}));
    k.push(copy);
    LinearLayout bar = k.row();
    back = k.add(bar, k.button("Pular", Kit.GHOST, () -> {}), 0, 52, 1);
    k.gap(bar, 10);
    next = k.add(bar, k.button("Avançar", Kit.MAIN, () -> {}), 0, 52, 1.7f);
    k.put(copy, bar);
    GestureDetector swipe =
        new GestureDetector(
            k.a,
            new GestureDetector.SimpleOnGestureListener() {
              public boolean onDown(MotionEvent e) {
                return true;
              }

              public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) < Math.abs(vy) || Math.abs(vx) < k.dp(120)) return false;
                go(page + (vx < 0 ? 1 : -1));
                return true;
              }
            });
    all.setOnTouchListener(
        (v, e) -> {
          swipe.onTouchEvent(e);
          return true;
        });
    go(page);
    return all;
  }

  /** The tablet was turned. */
  void turned() {
    k.a.setContentView(view());
    all.setBackgroundColor(0xff0a1018);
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
    if (n == 2)
      show(
          "Entrar no MEGA agora",
          () -> k.a.startActivity(new Intent().setClassName(k.a, "os.cloudpanels.reader.Home").putExtra("destino", "mega")));
    if (n == 4 && !Together.of(k.a).on()) show("Entrar na conta agora", () -> Care.account(k, () -> go(4)));
    if (n == 7 && Radio.level(k.a) < 0) show("Conectar ao Wi-Fi agora", () -> Quick.networks(k));
    if (n == 8 && !Gate.on()) show("Escolher como abrir agora", () -> Smith.open(k, () -> go(8)));
    if (last && !Care.home(k.a))
      show(
          "Usar como sistema do tablet",
          () -> {
            end.run();
            Care.settle(k);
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
      super(k.a);
    }

    protected void onDraw(Canvas c) {
      float x = 0, y = getHeight() / 2f, h = k.dp(3.5f);
      for (int i = 0; i < PAGES.length; i++) {
        float w = k.dp(i == page ? 26 : 7);
        p.setColor(i == page ? Ink.LIME : 0xff35445a);
        r.set(x, y - h, x + w, y + h);
        c.drawRoundRect(r, h, h, p);
        x += w + k.dp(7);
      }
      setContentDescription("Página " + (page + 1) + " de " + PAGES.length);
    }
  }

  /** The film of the page, about three seconds long, over and over. */
  private final class Scene extends View {
    private static final int LOOP = 3400;
    private final Films films = new Films(k.title);
    private int kind;
    private long since;

    Scene() {
      super(k.a);
    }

    void show(int n) {
      kind = FILMS[n];
      since = SystemClock.uptimeMillis();
      setContentDescription(PAGES[n][0]);
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float t = (SystemClock.uptimeMillis() - since) % LOOP / (float) LOOP;
      films.draw(c, kind, t, getWidth(), getHeight(), k.dp(24));
      if (getWindowToken() != null && isShown()) postInvalidateDelayed(45);
    }
  }
}
