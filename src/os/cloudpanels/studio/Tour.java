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
      s.put(all, scene, Skin.W, 0, 1.25f);
      s.put(all, copy, Skin.W, 0, 1);
    }
    dots = s.add(copy, new Dots(), Skin.W, 26);
    s.gap(copy, s.land ? 8 : 14);
    title = s.add(copy, s.label("", s.width < 420 ? 23 : 28, Skin.TXT, true), Skin.W, Skin.H);
    s.gap(copy, 10);
    text = s.label("", s.width < 420 ? 15 : 17, 0xffc3d3e2, false);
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

  /** One small film for each page, about three seconds long, over and over. */
  private final class Scene extends View {
    private static final int LOOP = 3200;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Path path = new Path();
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
      float w = getWidth(), h = getHeight(), u = Math.min(w / 100, h / 92); // The drawing is 100 by 92.
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xff0e2034);
      r.set(0, 0, w, h);
      c.drawRoundRect(r, s.dp(24), s.dp(24), p);
      c.save();
      c.translate((w - 100 * u) / 2, (h - 92 * u) / 2);
      c.scale(u, u);
      stars(c);
      if (kind == 0) doors(c, t);
      if (kind == 1) hold(c, t);
      if (kind == 2) cloud(c, t);
      if (kind == 3) turn(c, t);
      if (kind == 4) both(c, t);
      if (kind == 5) draw(c, t);
      if (kind == 6) start(c, t);
      c.restore();
      if (getWindowToken() != null && isShown()) postInvalidateDelayed(40);
    }

    // ---- Pieces ---------------------------------------------------------------------

    private void box(Canvas c, float x, float y, float w, float h, float round, int color) {
      p.setStyle(Paint.Style.FILL);
      p.setColor(color);
      r.set(x, y, x + w, y + h);
      c.drawRoundRect(r, round, round, p);
    }

    private void line(Canvas c, int color, float width) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeWidth(width);
      p.setColor(color);
      c.drawPath(path, p);
      p.setStyle(Paint.Style.FILL);
    }

    private void word(Canvas c, String t, float x, float y, float size, int color, boolean middle) {
      p.setStyle(Paint.Style.FILL);
      p.setTypeface(s.bold);
      p.setTextSize(size);
      p.setColor(color);
      p.setTextAlign(middle ? Paint.Align.CENTER : Paint.Align.LEFT);
      c.drawText(t, x, y, p);
      p.setTextAlign(Paint.Align.LEFT);
    }

    private void stars(Canvas c) {
      p.setStyle(Paint.Style.FILL);
      float[] at = {6, 9, 92, 14, 14, 80, 88, 72, 50, 5, 96, 46, 4, 44};
      for (int i = 0; i < at.length; i += 2) {
        p.setColor(i % 4 == 0 ? 0x66c6f65a : 0x55ffffff);
        c.drawCircle(at[i], at[i + 1], .55f, p);
      }
    }

    private void tablet(Canvas c, float x, float y, float w, float h) {
      box(c, x - 2.6f, y - 4.4f, w + 5.2f, h + 10.5f, 4, 0xfff1f3ee);
      box(c, x, y, w, h, 1.2f, 0xff091422);
      box(c, x + w / 2 - 3.4f, y + h + 1.8f, 6.8f, 2.4f, 1.2f, 0xffc9d0cc);
    }

    /** The two big buttons of the first screen. */
    private void home(Canvas c, float x, float y, float w, float h, int lit) {
      float g = 2, b = (h - 3 * g) / 2;
      box(c, x + g, y + g, w - 2 * g, b, 2.4f, lit == 0 ? 0xff35608c : 0xff24425f);
      box(c, x + g, y + 2 * g + b, w - 2 * g, b, 2.4f, lit == 1 ? 0xffd5764b : 0xffa85a3b);
      book(c, x + w - 17, y + g + b / 2 - 5);
      brush(c, x + w - 13, y + 2 * g + b * 1.5f + 1);
      word(c, "Ler", x + g + 3.5f, y + g + b - 4, 7, 0xffffffff, false);
      word(c, "Desenhar", x + g + 3.5f, y + 2 * g + 2 * b - 4, 5.4f, 0xffffffff, false);
    }

    private void book(Canvas c, float x, float y) {
      box(c, x, y, 6, 9, .7f, 0xffc6f65a);
      box(c, x + 6.4f, y, 6, 9, .7f, 0xffe7f7c0);
      box(c, x + 1, y + 1.2f, 4, 3, .4f, 0xff5c8d1f);
      box(c, x + 7.4f, y + 1.2f, 4, 1.4f, .4f, 0xff86a552);
      box(c, x + 7.4f, y + 3.4f, 4, 4.2f, .4f, 0xff86a552);
      box(c, x + 1, y + 5, 4, 2.6f, .4f, 0xff5c8d1f);
    }

    private void brush(Canvas c, float x, float y) {
      c.save();
      c.rotate(38, x, y);
      box(c, x - 1.1f, y - 9, 2.2f, 9, .8f, 0xffffe1bf);
      box(c, x - 1.4f, y - .6f, 2.8f, 2, .3f, 0xffdfe6ea);
      path.rewind();
      path.moveTo(x - 1.4f, y + 1.4f);
      path.lineTo(x + 1.4f, y + 1.4f);
      path.quadTo(x + 1.2f, y + 4, x, y + 5.6f);
      path.quadTo(x - 1.2f, y + 4, x - 1.4f, y + 1.4f);
      p.setColor(0xff102036);
      c.drawPath(path, p);
      c.restore();
    }

    /** A finger, its tip at x, y. down: 0 up in the air, 1 touching. */
    private void finger(Canvas c, float x, float y, float down) {
      float up = (1 - down) * 3.4f;
      if (down > .5f) {
        p.setColor(0x55ffffff);
        c.drawCircle(x, y, 3.6f + (1 - down) * 4, p);
      }
      c.save();
      c.translate(up * .6f, up);
      c.rotate(-24, x, y);
      box(c, x - 3, y - 1.4f, 6, 24, 3, 0xffe9b592);
      box(c, x - 1.9f, y - .5f, 3.8f, 4.2f, 1.7f, 0xfffbe3d3);
      box(c, x - 3.6f, y + 16, 7.2f, 12, 1.2f, 0xff37b8a0);
      c.restore();
    }

    private void ripple(Canvas c, float x, float y, float t) {
      if (t <= 0 || t >= 1) return;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(.9f);
      p.setColor((int) (200 * (1 - t)) << 24 | 0xffffff);
      c.drawCircle(x, y, 2 + 9 * t, p);
      p.setStyle(Paint.Style.FILL);
    }

    private void comic(Canvas c, float x, float y, float w, float h, int tone) {
      box(c, x, y, w, h, .6f, 0xfffaf6ea);
      float g = w * .06f, a = w - 2 * g;
      int[] ink = tone == 0 ? new int[] {0xff3f79b8, 0xffe9a13b, 0xffd2574a, 0xff57a773} : new int[] {0xff7a4fa3, 0xff2f9c95, 0xfff0c04a, 0xffc24d6e};
      box(c, x + g, y + g, a, h * .32f, .3f, ink[0]);
      box(c, x + g, y + g * 2 + h * .32f, a * .47f, h * .28f, .3f, ink[1]);
      box(c, x + g * 2 + a * .44f, y + g * 2 + h * .32f, a * .56f - g, h * .28f, .3f, ink[2]);
      box(c, x + g, y + g * 3 + h * .6f, a, h - 4 * g - h * .6f, .3f, ink[3]);
      p.setColor(0xfffaf6ea);
      c.drawCircle(x + w * .3f, y + h * .16f, w * .09f, p);
      r.set(x + w * .52f, y + h * .08f, x + w * .86f, y + h * .2f);
      c.drawOval(r, p);
      c.drawCircle(x + w * .7f, y + h * .82f, w * .08f, p);
    }

    /** From 0 to 1 between a and b of the film, softly. */
    private float part(float t, float a, float b) {
      float v = Math.max(0, Math.min(1, (t - a) / (b - a)));
      return v * v * (3 - 2 * v);
    }

    // ---- Films ------------------------------------------------------------------------

    private void doors(Canvas c, float t) {
      tablet(c, 26, 10, 48, 70);
      int lit = t > .22f && t < .45f ? 0 : t > .72f && t < .95f ? 1 : -1;
      home(c, 26, 10, 48, 70, lit);
      float y = 30 + 34 * part(t, .45f, .64f) - 34 * part(t, .95f, 1);
      float down = t < .5f ? part(t, .1f, .2f) - part(t, .36f, .46f) : part(t, .62f, .7f) - part(t, .86f, .95f);
      ripple(c, 56, 30, part(t, .2f, .46f));
      ripple(c, 56, 64, part(t, .7f, .95f));
      finger(c, 56, y, down);
    }

    private void hold(Canvas c, float t) {
      tablet(c, 26, 10, 48, 70);
      home(c, 26, 10, 48, 70, t > .15f && t < .6f ? 0 : -1);
      float open = part(t, .55f, .68f) - part(t, .94f, 1);
      if (open > 0) {
        c.save();
        c.clipRect(26, 10, 74, 80);
        float y = 80 - 70 * open;
        box(c, 26, y, 48, 72, 0, 0xff0b1a2b);
        for (int i = 0; i < 6; i++) comic(c, 29 + i % 3 * 15, y + 5 + i / 3 * 23, 12.4f, 19, i % 2);
        box(c, 29, y + 53, 28, 2.2f, 1, 0xff35506a);
        box(c, 29, y + 58, 18, 2.2f, 1, 0xff28405a);
        c.restore();
      }
      float down = part(t, .08f, .16f) - part(t, .56f, .64f);
      if (t > .16f && t < .58f) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.7f);
        p.setColor(0x55ffffff);
        c.drawCircle(52, 34, 8.5f, p);
        p.setColor(Skin.LIME);
        r.set(43.5f, 25.5f, 60.5f, 42.5f);
        c.drawArc(r, -90, 360 * part(t, .17f, .54f), false, p);
        p.setStyle(Paint.Style.FILL);
      }
      if (t < .7f) finger(c, 52, 34, down);
    }

    private void cloud(Canvas c, float t) {
      // The phone, with its code.
      box(c, 8, 30, 27, 50, 4, 0xfff1f3ee);
      box(c, 10, 34, 23, 41, 1.5f, 0xff16304a);
      box(c, 12.5f, 40, 18, 18, 1, 0xffffffff);
      java.util.Random random = new java.util.Random(5);
      p.setColor(0xff102036);
      for (int i = 0; i < 64; i++)
        if (random.nextInt(100) < 52) c.drawRect(13.5f + i % 8 * 2, 41 + i / 8 * 2, 15.6f + i % 8 * 2, 43.1f + i / 8 * 2, p);
      for (int i = 0; i < 3; i++) {
        float x = i == 1 ? 24.5f : 13.5f, y = i == 2 ? 52 : 41;
        box(c, x, y, 5, 5, .4f, 0xff102036);
        box(c, x + 1, y + 1, 3, 3, .2f, 0xffffffff);
        box(c, x + 1.7f, y + 1.7f, 1.6f, 1.6f, .1f, 0xff102036);
      }
      word(c, "MEGA", 21.5f, 67, 5, 0xffff6b5e, true);
      // The tablet looks at it, and then the covers come.
      tablet(c, 50, 26, 40, 56);
      float seen = part(t, .3f, .42f), come = part(t, .45f, .85f);
      if (come <= 0) {
        float k = 1 + .06f * (float) Math.sin(t * 40);
        path.rewind();
        float a = 11 * k, b = 5;
        for (int i = 0; i < 4; i++) {
          float sx = i % 2 == 0 ? -1 : 1, sy = i < 2 ? -1 : 1;
          path.moveTo(70 + sx * a, 54 + sy * (a - b));
          path.lineTo(70 + sx * a, 54 + sy * a);
          path.lineTo(70 + sx * (a - b), 54 + sy * a);
        }
        line(c, seen > .5f ? Skin.LIME : 0xffffffff, 1.4f);
      } else
        for (int i = 0; i < 6; i++) {
          float k = Math.max(0, Math.min(1, come * 7 - i));
          if (k <= 0) continue;
          comic(c, 53 + i % 3 * 12, 31 + i / 3 * 19 + 5 * (1 - k), 10, 15.4f, i % 2);
        }
      if (come > 0) box(c, 53, 72, 34 * come, 2, 1, Skin.LIME);
      // The cloud.
      p.setColor(0xffdfeaf3);
      c.drawCircle(38, 17, 6, p);
      c.drawCircle(46, 13, 8, p);
      c.drawCircle(55, 17, 6, p);
      box(c, 32, 16.5f, 29, 6.8f, 3.4f, 0xffdfeaf3);
      p.setColor(Skin.LIME);
      for (int i = 0; i < 4; i++) {
        float k = (t * 3 + i / 4f) % 1;
        if (come > 0 && come < 1) c.drawCircle(56 + 12 * k, 24 + 6 * k * k, .9f, p);
      }
    }

    private void turn(Canvas c, float t) {
      tablet(c, 24, 8, 52, 72);
      c.save();
      c.clipRect(24, 8, 76, 80);
      float k = part(t, .22f, .42f), z = part(t, .62f, .76f) - part(t, .92f, 1);
      c.save();
      c.scale(1 + 1.1f * z, 1 + 1.1f * z, 38, 24);
      comic(c, 26 - 52 * k, 10, 48, 68, 0);
      comic(c, 78 - 52 * k, 10, 48, 68, 1);
      c.restore();
      c.restore();
      float touch = part(t, .1f, .18f) - part(t, .4f, .5f);
      if (t < .55f) finger(c, 68 - 24 * k, 52, touch);
      else {
        float gap = 5 + 13 * z;
        finger(c, 44 - gap * .5f, 40 + gap * .3f, part(t, .55f, .62f));
        finger(c, 46 + gap, 38 - gap * .5f, part(t, .55f, .62f));
      }
    }

    private void both(Canvas c, float t) {
      // The iPad, larger, and the tablet.
      box(c, 5, 14, 46, 62, 4, 0xffd7dde0);
      box(c, 8, 18, 40, 54, 1.2f, 0xff091422);
      tablet(c, 63, 30, 31, 45);
      boolean here = t < .5f;
      float k = part(t, .12f, .3f), back = part(t, .62f, .8f);
      c.save();
      c.clipRect(8, 18, 48, 72);
      comic(c, 9.5f, 19.5f, 37, 51, t < .8f ? 0 : 1);
      c.restore();
      c.save();
      c.clipRect(63, 30, 94, 75);
      comic(c, 64, 31, 29, 43, t < .3f || t >= .62f ? 1 : 0);
      c.restore();
      String a = t < .8f ? "12" : "13", b = t < .3f ? "9" : t < .62f ? "12" : "13";
      box(c, 21, 62, 14, 7.6f, 3.8f, 0xf0091422);
      word(c, a, 28, 67.8f, 5.6f, Skin.LIME, true);
      box(c, 71.5f, 65, 14, 7.6f, 3.8f, 0xf0091422);
      word(c, b, 78.5f, 70.8f, 5.6f, Skin.LIME, true);
      // The page number goes from one to the other.
      path.rewind();
      path.moveTo(40, 12);
      path.quadTo(60, 0, 78, 20);
      line(c, 0x44ffffff, .8f);
      float m = here ? k : 1 - back;
      if (here ? k > 0 && k < 1 : back > 0 && back < 1) {
        float q = 1 - m, x = q * q * 40 + 2 * q * m * 60 + m * m * 78, y = q * q * 12 + m * m * 20;
        box(c, x - 5, y - 4, 10, 8, 4, Skin.LIME);
        word(c, here ? "12" : "13", x, y + 2, 5.4f, 0xff102036, true);
      }
    }

    private void draw(Canvas c, float t) {
      box(c, 14, 12, 72, 66, 3, 0xfffbf9f2);
      // Half a fox, being finished.
      path.rewind();
      path.moveTo(34, 60);
      path.quadTo(24, 44, 31, 22);
      path.lineTo(42, 32);
      path.quadTo(50, 29, 58, 32);
      path.lineTo(69, 22);
      path.quadTo(76, 44, 66, 60);
      path.quadTo(50, 74, 34, 60);
      float long_ = part(t, .04f, .7f), undo = part(t, .84f, .9f);
      PathMeasure m = new PathMeasure(path, false);
      Path done = new Path();
      float upTo = m.getLength() * (undo > 0 ? .0f : long_);
      m.getSegment(0, upTo, done, true);
      float[] at = new float[2];
      m.getPosTan(m.getLength() * long_, at, null);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeWidth(2);
      p.setColor(0xff17263a);
      c.drawPath(done, p);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xff17263a);
      c.drawCircle(42, 46, 1.8f, p);
      c.drawCircle(58, 46, 1.8f, p);
      r.set(48, 53, 52, 56);
      c.drawOval(r, p);
      if (t < .74f) {
        // The pen, and the hand resting on the sheet.
        p.setColor(0x26e9b592);
        c.drawCircle(at[0] + 17, at[1] + 19, 9.5f, p);
        c.save();
        c.rotate(-38, at[0], at[1]);
        path.rewind();
        path.moveTo(at[0], at[1]);
        path.lineTo(at[0] - 1.7f, at[1] + 5);
        path.lineTo(at[0] + 1.7f, at[1] + 5);
        path.close();
        p.setColor(0xff17263a);
        c.drawPath(path, p);
        box(c, at[0] - 1.9f, at[1] + 5, 3.8f, 30, 1, 0xffffa577);
        c.restore();
      } else {
        float down = part(t, .78f, .84f) - part(t, .9f, .96f);
        ripple(c, 44, 44, part(t, .84f, .98f));
        ripple(c, 58, 40, part(t, .84f, .98f));
        finger(c, 44, 44, down);
        finger(c, 58, 40, down);
      }
    }

    private void start(Canvas c, float t) {
      tablet(c, 26, 8, 48, 68);
      float k = part(t, .3f, .44f);
      if (k < 1) {
        box(c, 26, 8, 48, 68, 0, 0xff2b4c78);
        for (int i = 0; i < 12; i++) box(c, 31 + i % 4 * 10.4f, 18 + i / 4 * 13, 7, 7, 2, 0x99ffffff);
      }
      if (k > 0) {
        c.save();
        c.clipRect(26, 76 - 68 * k, 74, 76);
        box(c, 26, 8, 48, 68, 0, 0xff091422);
        home(c, 26, 8, 48, 68, -1);
        c.restore();
      }
      float down = part(t, .12f, .22f) - part(t, .34f, .46f);
      ripple(c, 50, 79, part(t, .22f, .5f));
      if (t < .56f) finger(c, 50, 79, down);
    }
  }
}
