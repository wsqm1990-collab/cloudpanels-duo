package os.cloudpanels.play;

import android.graphics.*;
import android.view.MotionEvent;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.Kit;

/**
 * Os botões que flutuam, com dedos de mentira: o direcional e o analógico parados no lugar, o que vem até o dedo, correr empurrando tudo,
 * os que ficam ligados, os golpes para os dois lados.
 */
final class Botoes {
  private static int right, wrong;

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
    int lx, ly;
    /** Com que ele anda. */
    final int walk;

    /** Com o analógico que vem até o dedo. */
    Mesa(Plan p, Machine m, boolean land) {
      this(p, m, land, Walk.STICK);
      pad.still = false;
    }

    Mesa(Plan p, Machine m, boolean land, int walk) {
      this.walk = walk;
      pad = new Pad(new Kit(), this);
      pad.feel = feel;
      pad.leans = (x, y) -> {
        lx = x;
        ly = y;
      };
      turn(p, m, land);
    }

    void turn(Plan p, Machine m, boolean land) {
      pad.wide = land ? 1024 : 600;
      pad.tall = land ? 600 : 1024;
      l = new Layout(m, land, p != null && p.six, pad.wide, pad.tall, land ? 0 : 494, new ArrayList<>(), true, p, "x", null, walk);
      pad.set(l, new Skin(), land ? new RectF(112, 0, 912, 600) : new RectF(16, 34, 584, 460), .62f);
      draw();
    }

    public void held(int b, int m) {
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
    gentle(m);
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
    System.out.println("Botões que flutuam: " + right + " certos, " + wrong + " errados");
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
    ok(t.lx > 90 && t.ly == 0, "a alavanca de verdade também sabe: " + t.lx);
    // Longe demais: a alavanca vem junto, e a volta é curta.
    t.move(0, x0 + s * 1.3f + 40, y0);
    ok(t.has(Machine.R) && t.lx == 127, "mais longe, continua correndo");
    t.move(0, x0 + 40, y0);
    ok(t.way().equals(""), "a volta é curta: " + t.way());
    t.move(0, x0 + 40 - s * .5f, y0);
    ok(t.way().equals("e"), "e já vai para o outro lado");
    t.up(0);
    ok(t.bits == 0 && t.lx == 0 && t.ly == 0, "sem o dedo, tudo para");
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
    ok(t.lx == 0, "sem mexer no analógico");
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
      double d = Math.hypot(t.lx, t.ly);
      ok(d > 55 && d < 95, "a meio caminho, meia força: " + d);
    }
    t.move(0, x + s * .96f, y);
    ok(t.has(Machine.R) && t.lx == 127, "até o fim, corre");
    t.move(0, x + s * 4, y);
    t.move(0, x - s * .5f, y);
    ok(t.way().equals("e") && t.lx < -55, "foi longe, voltou, e ele ficou no lugar");
    t.up(0);
    ok(t.bits == 0 && t.lx == 0, "soltou");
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
    ok(t.way().equals("d") && t.lx == 0 && Glass.crossed == 8, "o direcional, com o lado aceso");
    t.up(0);
    t.down(0, bx, by);
    t.move(0, bx - b.size * .3f, by);
    ok(t.way().equals("e") && t.lx < -60 && Glass.ringed == 4 && t.pad.gentle == false, "o analógico: " + t.way() + " " + t.lx);
    // Um dedo em cada um: vale o direcional.
    t.down(1, ax + a.size * .3f, ay);
    ok(t.way().equals("d"), "um dedo em cada um: " + t.way());
    t.up(1);
    ok(t.way().equals("e"), "e volta a valer o outro");
    t.up(0);
    ok(t.bits == 0 && t.lx == 0 && t.ly == 0, "soltou os dois");
    // Num jogo que ouve o analógico, ele não aperta o direcional nem quando vai até o fim: para isso há o outro.
    t.pad.gentle = true;
    t.down(0, bx, by);
    t.move(0, bx + b.size * .5f, by);
    ok(t.way().isEmpty() && t.lx == 127, "até o fim, só o analógico: " + t.way() + " " + t.lx);
    t.up(0);
    t.down(0, ax, ay - a.size * .3f);
    ok(t.way().equals("c") && t.lx == 0 && t.ly == 0, "e o direcional continua sendo ele mesmo");
    t.up(0);
    t.pad.gentle = false;
  }

  /** Num jogo que ouve a alavanca de verdade, o direcional só entra quando ela vai até o fim. */
  private static void gentle(Machine m) throws JSONException {
    Mesa t = new Mesa(plan("8", ""), m, true);
    t.pad.gentle = true;
    float s = Layout.STICK_WIDE / 2;
    t.down(0, 300, 380);
    t.move(0, 300 + s * .5f, 380);
    ok(t.bits == 0 && t.lx > 60 && t.lx < 90 && t.ly == 0, "pouco: só a alavanca: " + t.lx);
    t.move(0, 300 + s * .95f, 380);
    ok(t.way().equals("d") && t.lx == 127, "até o fim: os dois");
    t.move(0, 300 + s * .5f, 380);
    ok(t.bits == 0, "e de volta, só ela");
    t.down(1, t.at("Pular")[0], t.at("Pular")[1]);
    ok(t.bits == 1 << Machine.B, "os botões continuam");
    t.up(1);
    t.up(0);
    ok(t.bits == 0 && t.lx == 0, "e tudo para");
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
      t.pad.gentle = r.nextInt(3) == 0;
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
      ok(t.lx == 0 && t.ly == 0, "a alavanca ficou " + t.lx + ", " + t.ly);
      for (Map.Entry<Integer, Integer> e : t.open.entrySet()) ok(e.getValue() == 0, "o botão do aplicativo " + e.getKey() + " ficou apertado: " + t.acts);
    }
  }
}
