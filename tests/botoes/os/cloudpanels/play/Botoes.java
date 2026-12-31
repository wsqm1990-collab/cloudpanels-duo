package os.cloudpanels.play;

import android.graphics.*;
import android.view.MotionEvent;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.Kit;

/**
 * Os botões que flutuam, com dedos de mentira: o direcional e o analógico parados no lugar, o que vem até o dedo, correr empurrando tudo,
 * os que ficam ligados, os golpes para os dois lados. E os videogames como eram: cada botão do controle de verdade, onde ele está na foto.
 */
final class Botoes {
  static int right, wrong;
  private static int controles;

  static void ok(boolean yes, String what) {
    if (yes) right++;
    else {
      wrong++;
      System.out.println("ERRADO: " + what);
    }
  }

  /** O tablet: a tela, os botões e quem ouve. */
  static final class Mesa implements Pad.Ear {
    final Pad pad;
    final Feel feel = new Feel();
    Layout l;
    int bits, made, tells;
    final List<String> acts = new ArrayList<>();
    final Map<Integer, Integer> open = new HashMap<>();
    final TreeMap<Integer, float[]> fingers = new TreeMap<>();
    long now = 1000;
    /** Com que ele anda. */
    final int walk;
    /** Onde está a imagem do jogo, e quantas vezes a tela é maior do que a do Tab 3. */
    RectF vidro;
    float escala = 1;
    /** Quem quer saber de cada mudança. */
    Ouve ouve;

    /** Com o analógico que vem até o dedo. */
    Mesa(Plan p, Machine m, boolean land) {
      this(p, m, land, Walk.STICK);
      pad.still = false;
    }

    Mesa(Plan p, Machine m, boolean land, int walk) {
      this.walk = walk;
      pad = new Pad(new Kit(), this);
      pad.feel = feel;
      turn(p, m, land);
    }

    /** O videogame como era. botoes: quantos tem o jogo, no fliperama. */
    Mesa(Machine m, Scene s, boolean six, int botoes, List<Combo> dele, float vezes) {
      walk = m == Machine.MAME ? Walk.STICK : Walk.CROSS;
      pad = new Pad(new Kit(), this);
      pad.feel = feel;
      pad.wide = Math.round(s.wide * vezes);
      pad.tall = Math.round(s.high * vezes) + (vezes == 1 ? 0 : 60);
      l = new Layout(m, s, six, pad.wide, pad.tall, dele, botoes);
      pad.art = new Scenery();
      float d = pad.tall - s.high * vezes;
      escala = vezes;
      vidro = new RectF(s.picture.left * vezes, s.picture.top * vezes + d / 2, s.picture.right * vezes, s.picture.bottom * vezes + d / 2);
      pad.set(l, new Skin(), vidro, 1);
      draw();
    }

    /** Sem o videogame em volta: os botões do aplicativo, no corpo dele ou por cima da imagem. */
    Mesa(Machine m, boolean land, boolean six, int botoes, boolean livre) {
      walk = m == Machine.MAME ? Walk.STICK : Walk.CROSS;
      pad = new Pad(new Kit(), this);
      pad.feel = feel;
      pad.wide = land ? 1024 : 600;
      pad.tall = land ? 600 : 1024;
      l = new Layout(m, land, six, pad.wide, pad.tall, land ? 600 : 510, new ArrayList<>(), livre, null, "x", null, walk, null, botoes);
      vidro = land ? new RectF(112, 0, 912, 600) : new RectF(16, 34, 584, 460);
      pad.set(l, new Skin(), vidro, .62f);
      draw();
    }

    /** Outros botões no lugar destes, com os dedos onde estiverem. */
    void novo(Layout l) {
      this.l = l;
    }

    void turn(Plan p, Machine m, boolean land) {
      pad.wide = land ? 1024 : 600;
      pad.tall = land ? 600 : 1024;
      l = new Layout(m, land, p != null && p.six, pad.wide, pad.tall, land ? 0 : 494, new ArrayList<>(), true, p, "x", null, walk);
      pad.set(l, new Skin(), land ? new RectF(112, 0, 912, 600) : new RectF(16, 34, 584, 460), .62f);
      draw();
    }

    public void held(int b, int m) {
      if (ouve != null) ouve.muda(bits, b);
      tells++;
      bits = b;
      made = m;
    }

    public void act(int what, boolean down) {
      acts.add((down ? "+" : "-") + what);
      open.merge(what, down ? 1 : -1, Integer::sum);
    }

    void draw() {
      pad.onDraw(new Canvas());
    }

    private void send(int act, int id) {
      MotionEvent e = new MotionEvent();
      e.act = act;
      e.time = now += 16;
      int n = fingers.size(), i = 0;
      e.ids = new int[n];
      e.x = new float[n];
      e.y = new float[n];
      for (Map.Entry<Integer, float[]> f : fingers.entrySet()) {
        if (f.getKey() == id) e.index = i;
        e.ids[i] = f.getKey();
        e.x[i] = f.getValue()[0];
        e.y[i++] = f.getValue()[1];
      }
      pad.onTouchEvent(e);
      draw();
    }

    void down(int id, float x, float y) {
      fingers.put(id, new float[] {x, y});
      send(fingers.size() == 1 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN, id);
    }

    void move(int id, float x, float y) {
      fingers.put(id, new float[] {x, y});
      send(MotionEvent.ACTION_MOVE, id);
    }

    void up(int id) {
      send(fingers.size() == 1 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP, id);
      fingers.remove(id);
    }

    void cancel() {
      send(MotionEvent.ACTION_CANCEL, fingers.firstKey());
      fingers.clear();
    }

    Layout.Key key(String label) {
      for (Layout.Key k : l.keys) if (k.name.equals(label)) return k;
      throw new IllegalStateException("não há " + label);
    }

    float[] at(String label) {
      Layout.Key k = key(label);
      return new float[] {k.x * pad.wide, k.y * pad.tall};
    }

    void tap(int id, String label) {
      float[] p = at(label);
      down(id, p[0], p[1]);
      up(id);
    }

    boolean has(int bit) {
      return (bits & 1 << bit) != 0;
    }

    String way() {
      return (has(Machine.UP) ? "c" : "") + (has(Machine.DOWN) ? "b" : "") + (has(Machine.LEFT) ? "e" : "") + (has(Machine.RIGHT) ? "d" : "");
    }
  }

  interface Ouve {
    void muda(int de, int para);
  }

  /** Onde o dedo toca para andar, e para onde ele vai a seguir: 4, para a esquerda; 8, para a direita. */
  static float[] lado(Mesa t, int qual) {
    for (Layout.Key k : t.l.keys)
      if (k.walks() && k.on) {
        float x = k.x * t.pad.wide, y = k.y * t.pad.tall, d = k.size * .33f * (qual == 8 ? 1 : -1);
        return new float[] {x + d * .3f, y, x + d, y};
      }
    throw new IllegalStateException("não há com que andar");
  }

  private static JSONObject b(String label, String press, String mode, String reach, String hand) throws JSONException {
    return new JSONObject().put("label", label).put("does", label).put("sign", "").put("press", press).put("mode", mode).put("reach", reach).put("hand", hand);
  }

  private static Plan plan(String stick, String full) throws JSONException {
    JSONArray a = new JSONArray().put(b("Pular", "B", "hold", "main", "right")).put(b("Bater", "Y", "hold", "near", "right")).put(b("Olhar", "X", "toggle", "near", "right")).put(b("Fogo", "DOWN, DOWN+FORWARD, FORWARD+Y", "sequence", "near", "right"))
        .put(b("Metralha", "A", "turbo", "near", "right")).put(b("Mapa", "L", "hold", "near", "left")).put(b("Pausa", "START", "hold", "near", "right"));
    return Plan.read(new JSONObject().put("game", "x").put("known", "yes").put("color", "#ff9f5a").put("stick", stick).put("full_push", full).put("full_push_label", "Correr").put("buttons", a), Machine.of("snes"), false);
  }

  public static void main(String[] a) throws Exception {
    Machine m = Machine.of("snes");
    for (boolean land : new boolean[] {true, false}) {
      stick(new Mesa(plan("8", "R"), m, land), land);
      four(new Mesa(plan("4", ""), m, land));
      buttons(new Mesa(plan("8", "R"), m, land), m);
      sides(new Mesa(plan("8", ""), m, land));
      names(new Mesa(plan("8", ""), m, land));
      letters(new Mesa(null, m, land));
    }
    for (boolean land : new boolean[] {true, false}) {
      cross(new Mesa(plan("8", "R"), m, land, Walk.CROSS));
      four(new Mesa(plan("4", ""), m, land, Walk.CROSS), "cruz");
      four(new Mesa(plan("4", ""), m, land, Walk.STICK), "alavanca");
      fixed(new Mesa(plan("8", "R"), m, land, Walk.STICK), "alavanca");
      both(new Mesa(plan("8", "R"), m, land, Walk.BOTH), "cruz", "segundo-alavanca");
      both(new Mesa(plan("8", "R"), m, land, Walk.BOTH | Walk.STICK_FIRST), "segundo-cruz", "alavanca");
      both(new Mesa(null, m, land, Walk.BOTH), "cruz", "segundo-alavanca");
    }
    luck(m);
    antigos();
    System.out.println("Os que flutuam, e " + controles + " controles como eram: " + right + " certos, " + wrong + " errados");
    if (wrong > 0) System.exit(1);
  }

  /** Onde o dedo toca, dali para os oito lados; empurrada até o fim, corre. */
  private static void stick(Mesa t, boolean land) {
    float s = Layout.STICK_WIDE / 2, y0 = land ? 380 : 800, x0 = land ? 300 : 180;
    t.down(0, x0, y0);
    ok(t.bits == 0, "só encostar não anda");
    String[] names = {"d", "bd", "b", "be", "e", "ce", "c", "cd"};
    for (int i = 0; i < 8; i++) {
      double g = Math.toRadians(i * 45);
      t.move(0, x0 + (float) Math.cos(g) * s * .6f, y0 + (float) Math.sin(g) * s * .6f);
      ok(t.way().equals(names[i]), "para " + names[i] + ", e foi " + t.way());
      ok(!t.has(Machine.R), "a meio caminho não corre");
      t.move(0, x0, y0);
      ok(t.bits == 0, "de volta ao meio, para");
    }
    t.move(0, x0 + s * .95f, y0);
    ok(t.way().equals("d") && t.has(Machine.R), "até o fim, corre");
    int rims = t.feel.rims;
    ok(rims > 0, "e sente que começou a correr");
    t.move(0, x0 + s * .8f, y0);
    ok(t.has(Machine.R), "um pouco menos ainda corre");
    t.move(0, x0 + s * .7f, y0);
    ok(!t.has(Machine.R) && t.way().equals("d"), "menos ainda, anda");
    // Longe demais: a alavanca vem junto, e a volta é curta.
    t.move(0, x0 + s * 1.3f + 40, y0);
    ok(t.has(Machine.R), "mais longe, continua correndo");
    t.move(0, x0 + 40, y0);
    ok(t.way().equals(""), "a volta é curta: " + t.way());
    t.move(0, x0 + 40 - s * .5f, y0);
    ok(t.way().equals("e"), "e já vai para o outro lado");
    t.up(0);
    ok(t.bits == 0, "sem o dedo, tudo para");
    // Do lado de lá não há alavanca, nem no alto.
    t.down(0, land ? 560 : 330, y0);
    t.move(0, (land ? 560 : 330) + 60, y0);
    ok(t.way().isEmpty(), "do lado direito não nasce alavanca");
    t.up(0);
    t.down(0, x0, land ? 60 : 510);
    t.move(0, x0 + 60, land ? 60 : 510);
    ok(t.way().isEmpty(), "no alto também não");
    t.up(0);
    // Só uma por vez: o segundo dedo deste lado não a leva.
    t.down(0, x0, y0);
    t.move(0, x0 + 50, y0);
    t.down(1, x0 - 90, y0 + 40);
    t.move(1, x0 - 150, y0 + 40);
    ok(t.way().equals("d"), "o segundo dedo não muda nada");
    t.up(1);
    t.up(0);
    // Parada onde está desenhada, para quem quer.
    t.pad.still = true;
    Layout.Key k = t.l.get("alavanca");
    float kx = k.x * t.pad.wide, ky = k.y * t.pad.tall;
    t.down(0, kx + 40, ky);
    ok(t.way().equals("d"), "parada, o lugar do dedo já é um lado");
    t.move(0, kx + 400, ky);
    t.move(0, kx - 30, ky);
    ok(t.way().equals("e"), "e ela não anda atrás do dedo");
    t.up(0);
    float far = kx > t.pad.wide * .24f ? kx - s * 1.7f : kx + s * 1.7f;
    t.down(0, far, ky);
    ok(t.bits == 0, "longe dela, nada");
    t.up(0);
  }

  private static final String[] LADOS = {"d", "bd", "b", "be", "e", "ce", "c", "cd"};

  /** O direcional parado no lugar: os oito lados, o toque de um botão de verdade, e correr num botão só dele. */
  private static void cross(Mesa t) {
    Layout.Key k = t.l.get("cruz");
    ok(k != null && k.kind == Layout.CROSS && t.l.get("alavanca") == null, "só o direcional");
    float x = k.x * t.pad.wide, y = k.y * t.pad.tall, s = k.size / 2;
    int downs = t.feel.downs, ups = t.feel.ups;
    t.down(0, x + s * .6f, y);
    ok(t.way().equals("d"), "encostou num lado, já vai: " + t.way());
    ok(t.feel.downs == downs + 1, "e o dedo sente o clique");
    t.move(0, x, y);
    ok(t.bits == 0 && t.feel.ups == ups + 1, "no meio, solta");
    for (int i = 0; i < 8; i++) {
      double g = Math.toRadians(i * 45);
      t.move(0, x + (float) Math.cos(g) * s * .7f, y + (float) Math.sin(g) * s * .7f);
      ok(t.way().equals(LADOS[i]), "direcional para " + LADOS[i] + ", e foi " + t.way());
    }
    // Longe, ainda é dele; e ele não sai do lugar.
    t.move(0, x + s * 3, y);
    ok(t.way().equals("d") && !t.has(Machine.R), "o dedo escapou para longe, e continua indo, sem correr");
    t.move(0, x - s * .5f, y);
    ok(t.way().equals("e"), "e ele não anda atrás do dedo");
    // Dois dedos nele: vale o que chegou por último, e nunca dois lados opostos.
    t.down(1, x + s * .7f, y);
    ok(t.way().equals("d"), "dois dedos no direcional: " + t.way());
    t.up(1);
    ok(t.way().equals("e"), "e volta a valer o primeiro: " + t.way());
    t.up(0);
    ok(t.bits == 0, "soltou");
    t.down(0, x + s * 1.6f, y);
    ok(t.bits == 0, "longe dele, nada nasce");
    t.up(0);
    t.down(0, t.at("Correr")[0], t.at("Correr")[1]);
    ok(t.bits == 1 << Machine.R, "correr tem o seu botão");
    t.up(0);
  }

  /** O analógico parado no lugar. */
  private static void fixed(Mesa t, String id) {
    Layout.Key k = t.l.get(id);
    float x = k.x * t.pad.wide, y = k.y * t.pad.tall, s = k.size / 2;
    for (Layout.Key b : t.l.keys) ok(!b.name.equals("Correr"), "com o analógico, correr não precisa de botão");
    t.down(0, x, y);
    for (int i = 0; i < 8; i++) {
      double g = Math.toRadians(i * 45);
      t.move(0, x + (float) Math.cos(g) * s * .5f, y + (float) Math.sin(g) * s * .5f);
      ok(t.way().equals(LADOS[i]) && !t.has(Machine.R), "analógico para " + LADOS[i] + ", e foi " + t.way());
    }
    t.move(0, x + s * .96f, y);
    ok(t.has(Machine.R), "até o fim, corre");
    t.move(0, x + s * 4, y);
    t.move(0, x - s * .5f, y);
    ok(t.way().equals("e"), "foi longe, voltou, e ele ficou no lugar");
    t.up(0);
    ok(t.bits == 0, "soltou");
    t.down(0, x, y - s * 1.7f);
    t.move(0, x + 60, y - s * 1.7f);
    ok(t.way().isEmpty(), "longe dele, nada nasce");
    t.up(0);
  }

  /** Os dois juntos: cada um no seu lugar, com o seu desenho, e nunca dois lados opostos. */
  private static void both(Mesa t, String cross, String stick) {
    Layout.Key a = t.l.get(cross), b = t.l.get(stick);
    ok(a != null && a.kind == Layout.CROSS && b != null && b.kind == Layout.STICK, "os dois: " + cross + ", " + stick);
    ok((a.size > b.size) == cross.equals("cruz"), "o grande e o pequeno");
    float ax = a.x * t.pad.wide, ay = a.y * t.pad.tall, bx = b.x * t.pad.wide, by = b.y * t.pad.tall;
    ok(bx > 0 && Math.hypot(ax - bx, ay - by) > (a.size + b.size) / 2, "um não está em cima do outro");
    t.down(0, ax + a.size * .3f, ay);
    ok(t.way().equals("d") && Glass.crossed == 8, "o direcional, com o lado aceso");
    t.up(0);
    t.down(0, bx, by);
    t.move(0, bx - b.size * .3f, by);
    ok(t.way().equals("e") && Glass.ringed == 4, "o analógico: " + t.way());
    // Um dedo em cada um: vale o direcional.
    t.down(1, ax + a.size * .3f, ay);
    ok(t.way().equals("d"), "um dedo em cada um: " + t.way());
    t.up(1);
    ok(t.way().equals("e"), "e volta a valer o outro");
    t.up(0);
    ok(t.bits == 0, "soltou os dois");
  }

  private static void four(Mesa t) {
    four(t, null);
  }

  /** Um lado de cada vez. id: do que fica parado no lugar. */
  private static void four(Mesa t, String id) {
    Layout.Key k = id == null ? null : t.l.get(id);
    float x = k == null ? t.pad.wide * .28f : k.x * t.pad.wide, y = k == null ? t.pad.tall * .72f : k.y * t.pad.tall, s = Layout.STICK_WIDE / 2;
    t.down(0, x, y);
    String before = "";
    int changes = 0;
    for (int g = 0; g <= 360; g += 3) {
      double r = Math.toRadians(g);
      t.move(0, x + (float) Math.cos(r) * s * .7f, y + (float) Math.sin(r) * s * .7f);
      ok(t.way().length() == 1, "um lado só, a " + g + " graus: " + t.way());
      if (!t.way().equals(before)) changes++;
      before = t.way();
    }
    ok(changes == 5, "quatro lados numa volta, e o primeiro de novo: " + changes);
    // Bem na diagonal, tremendo um pouco: fica no lado em que está.
    t.move(0, x + s * .7f, y);
    changes = 0;
    for (int i = 0; i < 60; i++) {
      double r = Math.toRadians(45 + (i % 2 == 0 ? 4 : -4));
      t.move(0, x + (float) Math.cos(r) * s * .7f, y + (float) Math.sin(r) * s * .7f);
      if (!t.way().equals("d")) changes++;
    }
    ok(changes == 0, "na diagonal não fica trocando: " + changes);
    t.up(0);
    ok(t.bits == 0, "solta");
  }

  private static void buttons(Mesa t, Machine m) throws JSONException {
    float[] jump = t.at("Pular"), hit = t.at("Bater");
    t.down(0, jump[0], jump[1]);
    ok(t.has(Machine.B) && t.made == 0, "o grande pula");
    // Escorregar de um para o outro, sem levantar.
    t.move(0, hit[0], hit[1]);
    ok(t.has(Machine.Y) && !t.has(Machine.B), "escorregou para o outro");
    // Entre os dois, os dois.
    float mx = 0, my = 0;
    for (float f = .3f; f < .7f; f += .02f) {
      t.move(0, jump[0] + (hit[0] - jump[0]) * f, jump[1] + (hit[1] - jump[1]) * f);
      if (t.has(Machine.B) && t.has(Machine.Y)) mx++;
    }
    ok(mx > 2, "entre os dois, aperta os dois: " + mx);
    t.up(0);
    ok(t.bits == 0, "e solta os dois");
    // O que fica ligado.
    t.tap(0, "Olhar");
    ok(t.has(Machine.X), "ficou ligado");
    t.down(1, jump[0], jump[1]);
    ok(t.has(Machine.X) && t.has(Machine.B), "e o outro também aperta");
    t.up(1);
    ok(t.has(Machine.X) && !t.has(Machine.B), "e solta só o outro");
    // O menu abre: tudo solta. De volta ao jogo, o que estava ligado continua.
    t.pad.release();
    ok(t.bits == 0, "no menu nada fica apertado");
    t.pad.again();
    ok(t.has(Machine.X), "de volta ao jogo, continua ligado");
    // O aparelho tira o toque dele no meio.
    t.down(1, jump[0], jump[1]);
    t.cancel();
    ok(t.bits == 1 << Machine.X, "o toque foi tirado: só o que fica ligado, e estava " + Integer.toHexString(t.bits));
    // O tablet virou, com o mesmo controle.
    t.turn(plan("8", "R"), m, t.pad.wide < t.pad.tall);
    ok(t.has(Machine.X), "o tablet virou, e continua ligado");
    t.tap(0, "Olhar");
    ok(!t.has(Machine.X), "de novo, desliga");
    t.turn(plan("8", "R"), m, t.pad.wide < t.pad.tall);
    ok(t.bits == 0, "e não volta sozinho");
    // Passar o dedo por cima dele não liga.
    float[] look = t.at("Olhar");
    jump = t.at("Pular");
    t.down(0, jump[0], jump[1]);
    t.move(0, look[0], look[1]);
    ok(!t.has(Machine.X), "passar por cima não liga");
    t.up(0);
    ok(!t.has(Machine.X), "nem depois de soltar");
    // Os do aplicativo.
    Layout.Key menu = t.l.get("menu");
    t.down(0, menu.x * t.pad.wide, menu.y * t.pad.tall);
    ok(t.acts.get(t.acts.size() - 1).equals("+" + Layout.MENU), "o menu");
    t.up(0);
    ok(t.acts.get(t.acts.size() - 1).equals("-" + Layout.MENU), "e solta");
    // Os dois polegares juntos.
    float x = t.pad.wide * .25f, y = t.pad.tall * .74f;
    t.down(0, x, y);
    t.move(0, x, y - 78);
    t.down(1, jump[0], jump[1]);
    ok(t.way().equals("c") && t.has(Machine.B) && t.has(Machine.R), "corre para cima e pula: " + t.way());
    t.up(0);
    ok(t.way().isEmpty() && t.has(Machine.B) && !t.has(Machine.R), "um polegar solta, o outro fica");
    t.up(1);
    ok(t.bits == 0, "e acabou");
    // Escondidos porque há um controle de verdade: o primeiro toque só os traz de volta.
    t.pad.hide(true);
    t.tap(0, "Pular");
    ok(t.bits == 0 && !t.pad.hidden(), "o primeiro toque só os traz de volta");
    int before = t.tells;
    t.down(0, jump[0], jump[1]);
    ok(t.has(Machine.B) && t.tells == before + 1, "e o segundo aperta");
    t.up(0);
  }

  /** O golpe começa para o lado para onde ele olha, e a metralha não depende de lado. */
  private static void sides(Mesa t) {
    float[] fire = t.at("Fogo"), fast = t.at("Metralha");
    int one = t.key("Fogo").made, two = t.key("Metralha").made;
    ok(one == 0 && two == 2, "cada golpe no seu número: " + one + ", " + two);
    t.down(0, fire[0], fire[1]);
    ok(t.made == 1 && t.bits == 0, "no começo, para a direita: " + t.made);
    t.up(0);
    ok(t.made == 0, "e solta");
    float x = t.pad.wide * .25f, y = t.pad.tall * .74f;
    t.down(1, x, y);
    t.move(1, x - 50, y);
    t.down(0, fire[0], fire[1]);
    ok(t.made == 2 && t.way().equals("e"), "olhando para a esquerda: " + t.made);
    // Ele vira no meio do golpe: o golpe acaba para onde começou.
    t.move(1, x + 60, y);
    ok(t.made == 2 && t.way().equals("d"), "virou no meio, e o golpe é o mesmo: " + t.made);
    t.up(0);
    t.down(0, fire[0], fire[1]);
    ok(t.made == 1, "o seguinte já é para a direita: " + t.made);
    t.up(0);
    t.move(1, x, y - 50);
    t.move(1, x, y + 50);
    t.up(1);
    t.down(0, fire[0], fire[1]);
    ok(t.made == 1, "para cima e para baixo não mudam o lado");
    t.up(0);
    t.down(0, fast[0], fast[1]);
    ok(t.made == 4, "a metralha: " + t.made);
    t.up(0);
  }

  private static void names(Mesa t) {
    String jump = t.key("Pular").id, hit = t.key("Bater").id;
    ok(Glass.named.contains(jump) && Glass.named.contains(hit), "no começo, todos com o nome");
    for (int i = 0; i < Pad.LEARNED; i++) {
      ok(Glass.named.contains(jump), "ainda com o nome, na vez " + (i + 1));
      t.tap(0, "Pular");
    }
    ok(Glass.bare.contains(jump) && Glass.named.contains(hit), "depois de seis vezes, só o desenho; o outro continua com o nome");
    ok(t.pad.used.get(jump) == Pad.LEARNED, "e não conta mais: " + t.pad.used);
    t.pad.names = 1;
    t.pad.drop();
    t.draw();
    ok(Glass.named.contains(jump), "sempre com o nome, para quem quer");
    t.pad.names = 2;
    t.pad.drop();
    t.draw();
    ok(Glass.bare.contains(hit), "nunca, para quem quer");
  }

  /** Sem plano nenhum: as letras do videogame, flutuando. */
  private static void letters(Mesa t) {
    float x = t.pad.wide * .22f, y = t.pad.tall * .74f;
    t.down(0, x, y);
    t.move(0, x + 78, y);
    ok(t.way().equals("d") && t.bits == 1 << Machine.RIGHT, "sem plano, empurrar tudo é só andar");
    t.up(0);
    for (Machine.Knob k : t.l.machine.face(false)) {
      t.down(0, t.at(k.name)[0], t.at(k.name)[1]);
      ok(t.bits == 1 << k.bit, "a letra " + k.name);
      t.up(0);
    }
  }

  /** Dedos ao acaso: nunca dois lados opostos, nunca um botão que não existe, e sem dedos só fica o que fica ligado. */
  private static void luck(Machine m) throws JSONException {
    Random r = new Random(11);
    for (int round = 0; round < 300; round++) {
      boolean land = r.nextBoolean();
      Plan p = r.nextInt(5) == 0 ? null : plan(r.nextBoolean() ? "4" : "8", r.nextBoolean() ? "R" : "");
      Mesa t = new Mesa(p, m, land, new int[] {Walk.CROSS, Walk.STICK, Walk.BOTH, Walk.BOTH | Walk.STICK_FIRST}[r.nextInt(4)]);
      t.pad.still = t.walk != Walk.STICK || r.nextInt(3) == 0;
      for (int i = 0; i < 160; i++) {
        int id = r.nextInt(4);
        float x = r.nextFloat() * t.pad.wide, y = r.nextFloat() * t.pad.tall;
        if (!t.fingers.containsKey(id)) t.down(id, x, y);
        else if (r.nextInt(5) == 0) t.up(id);
        else if (r.nextInt(80) == 0) t.cancel();
        else {
          float[] f = t.fingers.get(id);
          boolean near = r.nextInt(4) != 0;
          t.move(id, near ? Layout.bound(f[0] + r.nextFloat() * 80 - 40, 0, t.pad.wide) : x, near ? Layout.bound(f[1] + r.nextFloat() * 80 - 40, 0, t.pad.tall) : y);
        }
        if (r.nextInt(60) == 0) {
          t.pad.release();
          t.pad.again();
        }
        String w = t.way();
        ok(!w.contains("cb") && !w.contains("ed"), "dois lados opostos: " + w);
        if (p != null && p.four) ok(w.length() < 2, "um lado só: " + w);
        if (t.fingers.isEmpty()) {
          ok((t.bits & ~(1 << Machine.X)) == 0 || p == null && t.bits == 0, "sem dedos, ficou " + Integer.toHexString(t.bits));
          ok(t.made == 0, "sem dedos, um golpe ficou");
        }
      }
      while (!t.fingers.isEmpty()) t.up(t.fingers.firstKey());
      ok((t.bits & ~(1 << Machine.X)) == 0, "no fim ficou " + Integer.toHexString(t.bits));
      for (Map.Entry<Integer, Integer> e : t.open.entrySet()) ok(e.getValue() == 0, "o botão do aplicativo " + e.getKey() + " ficou apertado: " + t.acts);
    }
  }

  // ---- Os videogames como eram ----------------------------------------------------------------------------------------

  /** Cada cenário, no Tab 3 e numa tela maior de outra forma: o meio de cada botão aperta esse botão e mais nenhum, e também um pouco para os lados. */
  private static void antigos() {
    android.content.res.AssetManager a = new android.content.res.AssetManager();
    for (float vezes : new float[] {1, 1.3f})
      for (Machine m : Machine.values())
        for (int land = 0; land < 2; land++)
          for (int mais = 0; mais < (m == Machine.MD || m == Machine.MAME ? 2 : 1); mais++) {
            // No Mega Drive, o de seis botões; no fliperama, a tela em pé.
            boolean six = m == Machine.MD ? mais == 1 : m == Machine.MAME;
            String nome = Scene.which(m, land == 1, six, m == Machine.MAME && mais == 1);
            Scene s = Scene.of(a, nome);
            ok(s != null, "há o cenário " + nome);
            for (int b = m == Machine.MAME ? 1 : 6; b <= (m == Machine.MAME && mais == 1 ? 3 : 6); b++) antigo(m, s, m == Machine.MAME ? b > 4 : six, b, vezes);
          }
  }

  /** O que cada botão do fliperama é para o motor, na ordem dele. */
  private static final int[] ORDEM = {Machine.B, Machine.A, Machine.Y, Machine.X, Machine.L, Machine.R};

  private static void antigo(Machine m, Scene s, boolean six, int botoes, float vezes) {
    String onde = s.name + " " + botoes + " ";
    controles++;
    List<Combo> dele = new ArrayList<>();
    for (int i = 0; i < 6; i++) {
      Combo c = new Combo("c" + i);
      c.steps.add(1 << Machine.B | 1 << Machine.A);
      dele.add(c);
    }
    Mesa t = new Mesa(m, s, six, botoes, dele, vezes);
    float w = t.pad.wide, h = t.pad.tall, mm = vezes * 170 / 25.4f;
    int todos = 0, faces = 0, combos = 0;
    for (Layout.Key k : t.l.keys) {
      ok(k.on, onde + "tudo está à mostra: " + k.id);
      float x = k.x * w, y = k.y * h;
      if (k.combo != null) {
        combos++;
        t.down(0, x, y);
        ok(t.made == 1 << k.made && t.bits == 0, onde + "o combo " + k.made + ", e foi " + t.made + " " + Integer.toHexString(t.bits));
        t.up(0);
        ok(t.made == 0, onde + "o combo solta");
        ok(k.size / mm >= 6.8f, onde + "o combo tem o tamanho de um dedo: " + k.size / mm);
      } else if (k.act != 0) {
        t.down(0, x, y);
        ok(t.acts.get(t.acts.size() - 1).equals("+" + k.act) && t.bits == 0, onde + "o do app " + k.id);
        t.up(0);
      } else if (k.walks()) {
        for (int i = 0; i < 8; i++) {
          double g = Math.toRadians(i * 45);
          t.down(0, x + (float) Math.cos(g) * k.size * .32f, y + (float) Math.sin(g) * k.size * .32f);
          ok(t.way().equals(LADOS[i]), onde + "anda para " + LADOS[i] + ", e foi " + t.way());
          t.up(0);
        }
        ok(k.size / mm >= 19, onde + "o de andar é grande: " + k.size / mm);
        ok(x - k.size / 2 > -14 * vezes && x < w * .3f, onde + "e fica à esquerda, perto da mão: " + x);
      } else {
        if (k.arc != null) {
          // O de cima, que acompanha a curva: em toda ela.
          for (float g = k.arc[4] + 4; g < k.arc[5] - 3; g += 6)
            for (float q = .2f; q < .9f; q += .2f) {
              double e = Math.toRadians(g), r = k.arc[2] + (k.arc[3] - k.arc[2]) * q;
              float px = k.arc[0] + k.arc[6] * (float) (Math.cos(e) * r), py = k.arc[1] - (float) (Math.sin(e) * r);
              if (px < 0 || px >= w || py < 0) continue;
              t.down(0, px, py);
              ok(t.bits == k.bits, onde + "na curva do " + k.name + " a " + g + ": " + Integer.toHexString(t.bits));
              t.up(0);
            }
        } else
          for (int i = 0; i < 9; i++) {
            // No meio, e a um terço da borda, para os oito lados: só ele.
            double g = Math.toRadians(i * 45), q = i == 0 ? 0 : .3;
            t.down(0, x + (float) (Math.cos(g) * q * k.size / 2), y + (float) (Math.sin(g) * q * (k.kind == Layout.ROUND ? k.size : k.tall) / 2));
            ok(t.bits == k.bits, onde + k.name + " " + i + ": " + Integer.toHexString(t.bits) + " e era " + Integer.toHexString(k.bits));
            t.up(0);
          }
        ok(t.bits == 0, onde + "e solta");
        ok(Integer.bitCount(k.bits) == 1 && (todos & k.bits) == 0, onde + "um botão de cada: " + k.name);
        todos |= k.bits;
        if (k.kind == Layout.ROUND && k.id.startsWith("k")) {
          faces++;
          ok(k.size / mm >= 8.4f, onde + "do tamanho do dedo: " + k.name + " " + k.size / mm);
          ok(x > w * .5f, onde + "à direita: " + k.name);
        }
      }
      // Nenhum em cima do outro: o dedo no meio de um está fora de todos os outros.
      for (Layout.Key o : t.l.keys) {
        if (o == k || o.arc != null || k.arc != null) continue;
        double vao = Math.hypot(x - o.x * w, (y - o.y * h) * (o.tall > 0 && o.kind != Layout.ROUND ? o.size / o.tall : 1)) - o.size / 2;
        ok(vao > (k.combo != null ? 12 : 3) * vezes, onde + k.id + " em cima de " + o.id + ": " + vao);
      }
    }
    ok(combos == s.rooms.size() && combos >= 3, onde + "um lugar para cada combo que cabe: " + combos);
    if (m != Machine.MAME) {
      int devia = 0;
      for (Machine.Knob[] some : new Machine.Knob[][] {m.face(six), m.shoulders()}) for (Machine.Knob b : some) devia |= 1 << b.bit;
      ok((todos & devia) == devia && (todos & 1 << Machine.START) != 0, onde + "nenhum ficou de fora: " + Integer.toHexString(todos) + " de " + Integer.toHexString(devia));
      return;
    }
    int devia = 1 << Machine.START | 1 << Machine.SELECT;
    for (int i = 0; i < botoes; i++) devia |= 1 << ORDEM[i];
    ok(todos == devia, onde + "os do jogo, e só eles: " + Integer.toHexString(todos) + " e era " + Integer.toHexString(devia));
    // De baixo para cima ou de cima para baixo, o primeiro é sempre o da esquerda, na fileira em que os jogos os numeram.
    Layout.Key um = null;
    for (Layout.Key k : t.l.keys) if (k.bits == 1 << Machine.B) um = k;
    for (Layout.Key k : t.l.keys) if (k.id.startsWith("k") && k != um && Math.abs(k.order % 3 - um.order % 3) > 0 && k.order / 3 == um.order / 3) ok(k.x > um.x, onde + "o primeiro é o da esquerda");
    ok(faces == botoes, onde + "tantos quantos o jogo tem");
  }
}
