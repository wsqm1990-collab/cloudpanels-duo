package os.cloudpanels.play;

import android.content.SharedPreferences;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.reader.Oracle;

/**
 * O controle de cada jogo: o que se pede à IA, o que se aproveita do que ela responde, e onde cada botão fica, com as medidas do
 * Tab 3. Uso: Planos pasta-de-saída controles.json
 */
public final class Planos {
  private static int certos, falhas;

  private static void ve(String nome, Object veio, Object devia) {
    boolean ok = String.valueOf(veio).equals(String.valueOf(devia));
    if (ok) certos++;
    else {
      falhas++;
      System.out.println("FALHA " + nome + "\n   veio  " + veio + "\n   devia " + devia);
    }
  }

  private static void certo(String nome, boolean ok, Object como) {
    if (ok) certos++;
    else {
      falhas++;
      if (falhas < 40) System.out.println("FALHA " + nome + ": " + como);
    }
  }

  private static String botao(String rotulo, String sinal, String aperta, String resto) {
    return "{\"label\":\"" + rotulo + "\",\"does\":\"faz\",\"sign\":\"" + sinal + "\",\"press\":\"" + aperta + "\"" + (resto.isEmpty() ? "" : "," + resto) + "}";
  }

  private static Plan le(Machine m, boolean six, String topo, String... botoes) throws JSONException {
    return Plan.read(new JSONObject("{" + (topo.isEmpty() ? "" : topo + ",") + "\"buttons\":[" + String.join(",", botoes) + "]}"), m, six);
  }

  private static String diz(Plan p, Machine m) {
    if (p == null) return "nada";
    StringBuilder s = new StringBuilder();
    for (Plan.Deed d : p.deeds) s.append(s.length() > 0 ? " | " : "").append(d.label).append('/').append(d.sign).append('/').append(Plan.told(m, p.six, d)).append(d.stays ? "/fica" : "").append(d.left ? "/esq" : "").append(d.strength > 0 ? "/força" + d.strength : "").append(d.reach);
    return s.toString();
  }

  public static void main(String[] a) throws Exception {
    respostas();
    pedido(a[0]);
    lugares();
    prontos(a[1]);
    roupa();
    System.out.println(certos + " certos, " + falhas + " falhas");
    if (falhas > 0) System.exit(1);
  }

  // ---- O que ela responde ----------------------------------------------------------------------------------------

  private static void respostas() throws Exception {
    Machine s = Machine.SNES, md = Machine.MD;
    ve("um jogo de conversar", diz(le(s, false, "\"full_push\":\"B\",\"stick\":\"8\"", botao("Falar", "talk", "A", "\"reach\":\"main\""), botao("Fugir", "exit", "L+R", "\"reach\":\"far\""), botao("Menu", "menu", "X", "\"reach\":\"near\""), botao("Mapa", "map", "SELECT", ""), botao("Pausar", "pause", "START", "")), s),
        "Falar/talk/A0 | Menu/menu/X1 | Fugir/exit/L + R1 | Mapa/map/SELECT1 | Pausar/pause/START1");
    ve("quem anda até o fim corre", le(s, false, "\"full_push\":\"B\"", botao("Falar", "talk", "A", "")).far, 1 << Machine.B);
    ve("para o lado não é correr", le(s, false, "\"full_push\":\"RIGHT\"", botao("Falar", "talk", "A", "")).far, 0);
    ve("dois botões para correr", le(s, false, "\"full_push\":\"Y+B\"", botao("Falar", "talk", "A", "")).far, 1 << Machine.B | 1 << Machine.Y);
    ve("um botão que não existe", diz(le(s, false, "", botao("Voar", "fly", "Z", ""), botao("Pular", "jump", "B", "")), s), "Pular/jump/B0");
    ve("nenhum botão que exista", le(s, false, "", botao("Voar", "fly", "L3", "")), null);
    ve("só o de começar", diz(le(s, false, "", botao("Começar", "play", "START", "")), s), "Começar/play/START0");
    ve("só os do meio", diz(le(s, false, "", botao("Trocar", "swap", "SELECT", ""), botao("Começar", "play", "START", "")), s), "Começar/play/START0 | Trocar/swap/SELECT1");
    ve("sem botões", le(s, false, ""), null);
    ve("o mesmo duas vezes", diz(le(s, false, "", botao("Pular", "jump", "B", ""), botao("Saltar", "jump", "b", "")), s), "Pular/jump/B0");
    ve("um desenho que não existe", diz(le(s, false, "", botao("Pular", "salto", "B", "")), s), "Pular//B0");
    ve("sem nome e sem desenho", diz(le(s, false, "", botao("", "", "L+A", "")), s), "L + A//L + A0");
    ve("um nome comprido demais", le(s, false, "", botao("Golpe especial giratório", "special", "B", "")).deeds.get(0).label, "Golpe especial");
    ve("um nome de uma palavra só", le(s, false, "", botao("Superhipermegagolpe", "special", "B", "")).deeds.get(0).label, "Superhipermega");
    ve("letras de outra linha", le(s, false, "", "{\"label\":\"A\\nB\\u0007\\tC\",\"press\":\"B\"}").deeds.get(0).label, "A B C");
    ve("nulos", diz(le(s, false, "\"game\":null,\"tip\":null,\"color\":null", "{\"label\":null,\"does\":null,\"sign\":null,\"press\":\"B\",\"mode\":null}"), s), "B//B0");
    ve("o que não é botão", diz(le(s, false, "", "3", "\"x\"", "null", botao("Pular", "jump", "B", "")), s), "Pular/jump/B0");
    ve("ligar e desligar, e a mão esquerda", diz(le(s, false, "", botao("Atirar", "shoot", "B", "\"reach\":\"main\""), botao("Mirar", "aim", "R", "\"mode\":\"toggle\",\"hand\":\"left\"")), s), "Atirar/shoot/B0 | Mirar/aim/R/fica/esq1");
    Plan golpe = le(s, false, "", botao("Soco", "punch", "Y", ""), botao("Bola", "fire", "DOWN, DOWN+FORWARD, FORWARD+Y", "\"mode\":\"sequence\""), botao("Rajada", "shoot", "B", "\"mode\":\"turbo\""));
    ve("um golpe em sequência e um turbo", diz(golpe, s), "Soco/punch/Y0 | Bola/fire/↓  ↘  → + Y1 | Rajada/shoot/B »1");
    ve("o golpe para os dois lados, e o turbo", golpe.chains().size(), 3);
    ve("para a esquerda", golpe.chains().get(1).told(s, false), "↓   ↙   ← + Y");
    ve("quem vem depois dos dele", golpe.at(golpe.deeds.get(1), 5) + " " + golpe.at(golpe.deeds.get(2), 5), "5 7");
    ve("o turbo é rápido", golpe.chains().get(2).way + " " + golpe.chains().get(2).pace, Combo.AGAIN + " 0");
    ve("seis botões do Mega", diz(le(md, true, "", botao("Chute", "kick", "C", ""), botao("Soco", "punch", "X", "")), md), "Chute/kick/C0 | Soco/punch/X1");
    ve("três botões do Mega", diz(le(md, false, "", botao("Chute", "kick", "C", ""), botao("Soco", "punch", "X", "")), md), "Chute/kick/C0");
    ve("a cor", Integer.toHexString(le(s, false, "\"color\":\"#203040\"", botao("a", "", "B", "")).color), "ff78b4f0");
    ve("uma cor sem cor", Integer.toHexString(le(s, false, "\"color\":\"#808080\"", botao("a", "", "B", "")).color), "fff2f5f9");
    ve("uma cor que não é", le(s, false, "\"color\":\"azul\"", botao("a", "", "B", "")).color, Plan.PLAIN);
    ve("só quatro lados", le(s, false, "\"stick\":\"4\"", botao("a", "", "B", "")).four, true);
    // Um jogo de luta: duas fileiras iguais, na ordem em que vieram.
    String[] luta = {botao("Leve", "punch", "Y", "\"strength\":1"), botao("Médio", "punch", "X", "\"strength\":2,\"reach\":\"main\""), botao("Forte", "punch", "L", "\"strength\":3"), botao("Chute leve", "kick", "B", "\"strength\":1,\"reach\":\"far\""), botao("Chute médio", "kick", "A", "\"strength\":2"), botao("Chute forte", "kick", "R", "\"strength\":3"), botao("Agarrar", "grab", "Y+B", ""), botao("Pausar", "pause", "START", "\"strength\":9")};
    Plan briga = le(s, false, "\"arrangement\":\"rows\"", luta);
    ve("as duas fileiras", briga.rows + " " + diz(briga, s), "true Leve/punch/Y/força11 | Médio/punch/X/força21 | Forte/punch/L/força31 | Chute médio/kick/A/força21 | Chute forte/kick/R/força31 | Agarrar/grab/B + Y1 | Chute leve/kick/B/força12 | Pausar/pause/START/força31");
    Plan quatro = le(s, false, "\"arrangement\":\"rows\"", luta[0], luta[1], luta[4], luta[5], botao("Agarrar", "grab", "Y+B", "\"reach\":\"far\""));
    ve("duas de dois, e um fora delas", quatro.rows + " " + diz(quatro, s), "true Leve/punch/Y/força11 | Médio/punch/X/força21 | Chute médio/kick/A/força21 | Chute forte/kick/R/força31 | Agarrar/grab/B + Y2");
    ve("sem fileiras, um só é o principal", diz(le(s, false, "\"arrangement\":\"thumb\"", luta), s).substring(0, 26), "Médio/punch/X/força20 | Le");
    ve("três não fazem duas fileiras", le(s, false, "\"arrangement\":\"rows\"", luta[0], luta[1], luta[2], luta[7]).rows, false);
    ve("a mão esquerda fica fora delas", diz(le(s, false, "\"arrangement\":\"rows\"", botao("a", "", "L", "\"hand\":\"left\""), luta[0], luta[1], luta[4], luta[5]), s), "Leve/punch/Y/força11 | Médio/punch/X/força21 | Chute médio/kick/A/força21 | Chute forte/kick/R/força31 | a//L/esq1");
    // Perto e longe: um só debaixo do polegar, cinco em volta, e os outros depois.
    String[] muitos = new String[16];
    String[] nomes = {"Y", "B", "A", "X", "L", "R", "L+A", "L+B", "L+X", "L+Y", "R+A", "R+B", "R+X", "R+Y", "Y+B", "A+X"};
    for (int i = 0; i < 16; i++) muitos[i] = botao("n" + i, "", nomes[i], "\"reach\":\"" + (i == 7 ? "main" : i < 5 ? "far" : "near") + "\"");
    Plan p = le(s, false, "", muitos);
    StringBuilder o = new StringBuilder();
    for (Plan.Deed d : p.deeds) o.append(d.label).append(':').append(d.reach).append(' ');
    ve("quem fica perto", o.toString().trim(), "n7:0 n5:1 n6:1 n8:1 n9:1 n10:1 n11:2 n12:2 n13:2 n14:2 n15:2 n0:2");
    p = le(s, false, "", botao("a", "", "Y", "\"hand\":\"left\""), botao("b", "", "B", "\"hand\":\"left\""), botao("c", "", "A", "\"hand\":\"left\""), botao("d", "", "X", "\"hand\":\"left\""), botao("e", "", "L", "\"hand\":\"left\""));
    ve("tudo na mão esquerda", diz(p, s), "a//Y0 | e//L1 | b//B/esq1 | c//A/esq1 | d//X/esq1");
    // O que se guarda volta igual.
    for (Plan x : new Plan[] {golpe, briga, p, le(md, true, "\"known\":\"partly\",\"full_push\":\"A\",\"full_push_label\":\"Correr\",\"tip\":\"Dica \\\"boa\\\"\",\"color\":\"#ffb03a\",\"game\":\"Jogo\",\"stick\":\"4\"", botao("Mirar", "aim", "Y+Z", "\"mode\":\"toggle\",\"hand\":\"left\""), botao("Atirar", "shoot", "B", ""))}) {
      Machine m = x == golpe || x == briga || x == p ? s : md;
      JSONObject w = new JSONObject(x.write(m).toString());
      Plan y = Plan.read(w, m, m == md);
      ve("guardar e voltar", y.write(m).toString(), x.write(m).toString());
      ve("guardar e voltar, os botões", diz(y, m), diz(x, m));
    }
    SharedPreferences pr = new SharedPreferences();
    Plan.save(pr, "jogo", s, golpe);
    ve("nas preferências", diz(Plan.load(pr, "jogo", s), s), diz(golpe, s));
    ve("noutro jogo não há", Plan.load(pr, "outro", s), null);
    Plan.save(pr, "jogo", s, null);
    ve("apagado", Plan.load(pr, "jogo", s), null);
    pr.edit().putString("plano-ruim", "{isto não é nada");
    ve("estragado", Plan.load(pr, "ruim", s), null);
    // Cada ação tem o seu desenho pintado, e nenhum pesa demais.
    for (String n : Signs.names()) {
      long peso = Files.exists(Paths.get("assets/sinais/" + n + ".webp")) ? Files.size(Paths.get("assets/sinais/" + n + ".webp")) : 0;
      certo("os desenhos pintados", peso > 1100 && peso < 30000, n + " " + peso);
    }
    // Milhares de respostas sorteadas: nenhuma derruba, e nenhuma passa do que cabe.
    Random z = new Random(7);
    String[] pecas = {"A", "B", "X", "Y", "L", "R", "L1", "3", "UP", "DOWN", "FORWARD", "BACK", "START", "SELECT", "Z", "4", "+", ",", " ", "++", "Q", "", "1", "2", "C", "MODE", "●", "null", "\\u0000"};
    List<String> sinais = new ArrayList<>(Signs.names());
    for (int i = 0; i < 30000; i++) {
      Machine m = Machine.values()[z.nextInt(Machine.values().length)];
      String[] b = new String[z.nextInt(24)];
      for (int k = 0; k < b.length; k++) {
        StringBuilder t = new StringBuilder();
        for (int n = z.nextInt(9); n > 0; n--) t.append(pecas[z.nextInt(pecas.length)]).append(z.nextInt(3) == 0 ? "+" : z.nextInt(5) == 0 ? "," : "");
        b[k] = botao("r" + k, z.nextBoolean() ? sinais.get(z.nextInt(sinais.size())) : "?", t.toString(), "\"reach\":\"" + new String[] {"main", "near", "far", "x"}[z.nextInt(4)] + "\",\"hand\":\"" + (z.nextInt(4) == 0 ? "left" : "right") + "\",\"mode\":\"" + new String[] {"hold", "toggle", "turbo", "sequence", ""}[z.nextInt(5)] + "\"");
      }
      Plan q = le(m, z.nextBoolean() && m == Machine.MD, "\"full_push\":\"" + pecas[z.nextInt(pecas.length)] + "\",\"arrangement\":\"" + (z.nextInt(3) == 0 ? "rows" : "thumb") + "\"", b);
      if (q == null) continue;
      int redondos = 0, primeiros = 0, perto = 0, esquerda = 0;
      for (Plan.Deed d : q.deeds) {
        if (Plan.middle(m, q.six, d) && d.reach != 0 && q.deeds.size() > 1) continue;
        redondos++;
        if (d.reach == 0) primeiros++;
        else if (d.left) esquerda++;
        else if (d.reach == 1 && !d.left) perto++;
      }
      certo("sorteio", redondos >= 1 && redondos <= Plan.MOST && primeiros == (q.rows ? 0 : 1) && perto <= (q.rows ? Plan.ROWS : Plan.NEAR) && (!q.rows || perto > 3) && esquerda <= 3 && q.chains().size() <= 8, redondos + " " + primeiros + " " + perto + " " + esquerda + " " + q.chains().size());
    }
  }

  // ---- O que se pede a ela ------------------------------------------------------------------------------------------

  private static void pedido(String pasta) throws Exception {
    Files.createDirectories(Paths.get(pasta));
    // Um pedido para cada videogame; e mais um, em que a primeira resposta é que esse jeito de pedir não serve.
    for (int vez = 0; vez < 4; vez++) {
      Machine m = Machine.values()[vez % 3];
      boolean recusa = vez == 3;
      Sage.Game g = new Sage.Game(m, false, "O \"Jogo\"", "The Game (USA)", new android.graphics.Bitmap(), 154, 90, recusa ? Walk.STICK : m == Machine.GBA ? Walk.BOTH : Walk.CROSS);
      Oracle.answer = "Aqui está: {\"game\":\"\",\"known\":\"no\",\"buttons\":[{\"label\":\"Pular\",\"press\":\"" + m.face(false)[0].name + "\",\"sign\":\"jump\"}]} pronto";
      Oracle.refuses = recusa ? 1 : 0;
      Plan p = Sage.ask(null, g, null, m == Machine.SNES ? "um botão para \"fugir\"" : "");
      ve("a resposta com palavras em volta", p.deeds.get(0).label + " " + p.known + " " + p.game, "Pular 0 O \"Jogo\"");
      JSONObject b = Oracle.asked;
      JSONArray c = b.getJSONArray("messages").getJSONObject(0).getJSONArray("content");
      ve("a foto e as palavras", c.length() + " " + c.getJSONObject(0).getString("type") + " " + c.getJSONObject(1).getString("type"), "2 image text");
      String t = c.getJSONObject(1).getString("text");
      Files.write(Paths.get(pasta, m.id + (recusa ? "-recusa" : "") + ".txt"), t.getBytes("UTF-8"));
      Files.write(Paths.get(pasta, m.id + (recusa ? "-recusa" : "") + ".json"), b.toString().getBytes("UTF-8"));
      ve("a forma da resposta", b.optJSONObject("output_config") != null, !recusa);
      for (Machine.Knob k : Plan.knobs(m, m == Machine.MD)) certo("os botões do console", t.contains(k.name), m + " " + k.name);
      for (String n : Signs.names()) certo("os desenhos", t.contains(n), n);
      certo("as medidas do Tab 3", t.contains("Samsung Galaxy Tab 3 7.0") && t.contains("154 x 90 mm") && t.contains("17 mm") && t.contains("17 mm away") && t.contains("29 mm away"), t);
      certo("com o que ele anda", t.contains("never leaves the cross (d-pad), which") == (!recusa && m != Machine.GBA) && t.contains("never leaves the stick, which") == recusa && t.contains("never leaves the cross (d-pad) or the stick, which") == (m == Machine.GBA), t);
      certo("o que ele pediu", t.contains("um botão para 'fugir'") == (m == Machine.SNES), t);
      certo("nada de fliperama", !t.contains("MAME") && !t.contains("COIN"), t);
      if (recusa) continue;
      JSONObject f = b.getJSONObject("output_config").getJSONObject("format").getJSONObject("schema");
      fechada(f, "raiz");
    }
    Oracle.answer = "não sei";
    try {
      Sage.ask(null, new Sage.Game(Machine.MD, false, "x", "", null, 200, 120, Walk.CROSS), null, "");
      ve("uma resposta que não serve", "passou", "ia-vazia");
    } catch (java.io.IOException e) {
      ve("uma resposta que não serve", e.getMessage(), "ia-vazia");
    }
    certo("sem foto, só palavras", Oracle.asked.getJSONArray("messages").getJSONObject(0).getJSONArray("content").length() == 1, "");
    certo("noutro aparelho, não se fala do Tab 3", !Oracle.asked.toString().contains("Tab 3"), "");
  }

  /** O que a API exige: todos os campos pedidos, e nenhum outro. */
  private static void fechada(JSONObject o, String onde) throws JSONException {
    if ("array".equals(o.optString("type"))) {
      fechada(o.getJSONObject("items"), onde + "[]");
      return;
    }
    if (!"object".equals(o.optString("type"))) {
      certo("um campo simples", o.optString("type").matches("string|boolean|integer"), onde + " " + o);
      return;
    }
    JSONObject p = o.getJSONObject("properties");
    Set<String> pedidos = new TreeSet<>(), ha = new TreeSet<>();
    JSONArray r = o.getJSONArray("required");
    for (int i = 0; i < r.length(); i++) pedidos.add(r.getString(i));
    for (Iterator<String> i = p.keys(); i.hasNext(); ) ha.add(i.next());
    ve("todos os campos em " + onde, pedidos, ha);
    ve("fechado em " + onde, String.valueOf(o.toString().contains("\"additionalProperties\":false")), "true");
    for (String k : ha) fechada(p.getJSONObject(k), onde + "." + k);
  }

  // ---- Onde cada um fica ---------------------------------------------------------------------------------------------------

  /** Quantos milímetros tem um ponto da tela do Tab 3. */
  private static final double MM = 25.4 / 170;

  /** fora: em fileiras, depois de quantos os outros ficam em volta delas. */
  private static int fora = 5;

  private static Plan tantos(Machine m, boolean six, int direita, int esquerda, boolean meio, boolean fileiras) {
    Plan p = new Plan();
    p.six = six;
    p.rows = fileiras;
    int n = 0;
    for (int bits = 1; n < direita + esquerda; bits++) {
      if (Integer.bitCount(bits) > 3 || (bits & (15 << Machine.UP | 1 << Machine.START | 1 << Machine.SELECT)) != 0) continue;
      Plan.Deed d = new Plan.Deed();
      d.label = "b" + n;
      d.steps.add(bits);
      d.left = n >= direita;
      d.reach = n == 0 ? 0 : n > (fileiras ? fora : 5) ? 2 : 1;
      p.deeds.add(d);
      n++;
    }
    p.settle();
    if (meio)
      for (Machine.Knob k : m.middle(six)) {
        Plan.Deed d = new Plan.Deed();
        d.label = k.name;
        d.steps.add(1 << k.bit);
        p.deeds.add(d);
      }
    return p;
  }

  /** O direcional, o analógico, os dois com o direcional maior, e os dois com o analógico maior. */
  private static final int[] ANDA = {Walk.CROSS, Walk.STICK, Walk.BOTH, Walk.BOTH | Walk.STICK_FIRST};

  private static void lugares() {
    Random z = new Random(3);
    double pior = 99, longe = 0, borda = 0;
    int vezes = 0;
    for (Machine m : Machine.values())
      for (int six = 0; six < (m == Machine.MD ? 2 : 1); six++)
        for (int land = 0; land < 2; land++)
          for (int direita = 1; direita <= Plan.MOST; direita++)
            for (int esquerda = 0; esquerda <= Math.min(3, Plan.MOST - direita); esquerda++)
              for (int vez = 0; vez < (direita > 3 ? 72 : 36); vez++) {
                int mao = vez / 4, anda = ANDA[vez % 4];
                float w = land == 1 ? 1024 : 600, h = land == 1 ? 600 : 1024, aspecto = new float[] {4 / 3f, 1.5f, 10 / 9f}[z.nextInt(3)], top = land == 1 ? 0 : 34 + Math.min(568 / aspecto, 471) + 50;
                float[] maos = mao % 9 == 0 ? null : new float[] {40 + z.nextInt(360), 40 + z.nextInt(500), 40 + z.nextInt(360), 40 + z.nextInt(500)};
                boolean fileiras = mao >= 9;
                fora = 3 + z.nextInt(3);
                int nelas = Math.min(direita, fora + 1);
                Plan p = tantos(m, six == 1, direita, esquerda, z.nextBoolean(), fileiras);
                Layout l = new Layout(m, land == 1, six == 1, w, h, top, new ArrayList<>(), true, p, "j", maos, anda);
                String onde = m + (land == 1 ? " deitado " : " em pé ") + direita + "+" + esquerda + " andar " + anda + " mãos " + Arrays.toString(maos);
                // Onde o polegar descansa: no principal, ou no meio das duas fileiras.
                double cx = 0, cy = 0;
                int principais = 0;
                for (Layout.Key k : l.keys)
                  if (k.first && principais++ == 0) {
                    cx = k.x * w;
                    cy = k.y * h;
                  }
                certo("há um principal", principais == (fileiras ? (nelas + 1) / 2 : 1) && p.rows == fileiras, onde + " " + principais);
                if (fileiras) {
                  onde += " em fileiras";
                  double x0 = -((nelas + 1) / 2 - 1) / 2.0 * (nelas < 5 ? 100 : 88);
                  cx -= x0;
                  cy -= -50 - x0 * .32;
                }
                vezes++;
                for (Layout.Key k : l.keys) {
                  if (!k.on) continue;
                  float x = k.x * w, y = k.y * h, r = k.size / 2;
                  if (k.walks()) certo("anda com a mão esquerda", x < w * .62 && k.size * MM >= 13.5, onde + " " + k.id + " " + x + " de " + k.size * MM);
                  if (!k.walks() || k.id.startsWith("segundo-")) certo("inteiro na tela", x - r >= -.5 && x + r <= w + .5 && y - r >= (land == 1 ? -.5 : top - 1) && y + r <= h + .5, onde + " " + k.name + " " + x + "," + y + " r" + r);
                  if (k.kind == Layout.ROUND) {
                    certo("do tamanho de um dedo", k.size * MM >= 10.5, onde + " " + k.size * MM);
                    double d = Math.hypot(x - cx, y - cy) * MM;
                    if (!k.deed.left) {
                      certo("ao alcance do polegar", d <= (k.deed.reach < 2 ? fileiras ? 18.3 : 16.9 : 29.2), onde + " " + k.name + " " + d);
                      longe = Math.max(longe, d);
                      if (mao % 9 == 0) borda = Math.max(borda, (w - x) * MM);
                    } else certo("ao alcance da outra mão", x < w * .56, onde + " " + x);
                    if (land == 1 && mao % 9 == 0 && k.deed.reach < 2) certo("nem no alto nem no canto de baixo", y > h * .25 && y < h * .86, onde + " " + k.name + " " + y);
                  }
                  for (Layout.Key o : l.keys) {
                    if (o == k || !o.on) continue;
                    double vao = Math.hypot(x - o.x * w, y - o.y * h) - r - o.size / 2;
                    pior = Math.min(pior, vao);
                    certo("nenhum sobre o outro", vao >= 2, onde + ": " + k.id + " e " + o.id + " " + vao);
                  }
                }
              }
    System.out.printf(Locale.US, "  %d arrumações; o menor vão entre dois botões: %.1f mm; o mais longe do polegar: %.1f mm; o mais longe da borda: %.1f mm%n", vezes, pior * MM, longe, borda);
    // As letras que flutuam, onde ele disse que estão as mãos.
    for (Machine m : Machine.values())
      for (int land = 0; land < 2; land++)
        for (int mao = 0; mao < 240; mao++) {
          float w = land == 1 ? 1024 : 600, h = land == 1 ? 600 : 1024, top = land == 1 ? 0 : 510;
          float[] maos = mao < 4 ? null : new float[] {40 + z.nextInt(360), 40 + z.nextInt(500), 40 + z.nextInt(360), 40 + z.nextInt(500)};
          Layout l = new Layout(m, land == 1, false, w, h, top, new ArrayList<>(), true, null, "j", maos, ANDA[mao % 4]);
          for (Layout.Key k : l.keys) if (k.walks()) longeDosOutros(l, k, w, h, 0, m + " " + land + " andar " + ANDA[mao % 4] + " " + Arrays.toString(maos));
          for (Layout.Key k : l.keys) if (k.on && k.kind == Layout.ROUND) certo("as letras inteiras na tela", k.x * w - k.size / 2 >= -1 && k.x * w + k.size / 2 <= w + 1 && k.y * h + k.size / 2 <= h + 1 && k.y * h - k.size / 2 >= top - 1, m + " " + land + " " + Arrays.toString(maos) + " " + k.name + " " + k.x * w + "," + k.y * h);
        }
    // Cada controle tem só os botões dele, e os seus lugares guardados à parte: também o Mega Drive de três e o de seis botões.
    String[] letras = {"ABXY", "ABC", "ABCXYZ", "AB"};
    for (int land = 0; land < 2; land++)
      for (int flutua = 0; flutua < 2; flutua++) {
        SharedPreferences pr = new SharedPreferences();
        for (int vez = 0; vez < 8; vez++) {
          int n = vez % 4;
          Machine m = n == 0 ? Machine.SNES : n == 3 ? Machine.GBA : Machine.MD;
          float w = land == 1 ? 1024 : 600, h = land == 1 ? 600 : 1024, top = land == 1 ? 0 : 510;
          Layout l = new Layout(m, land == 1, n == 2, w, h, top, new ArrayList<>(), flutua == 1, null, "j", null, Walk.STICK, null);
          if (vez < 4) for (Layout.Key k : l.keys) if (k.on && k.kind == Layout.ROUND) longeDosOutros(l, k, w, h, -.1, m + " " + letras[n] + ", " + land + " " + flutua);
          l.load(pr);
          TreeSet<String> nomes = new TreeSet<>();
          for (Layout.Key k : l.keys) if (k.kind == Layout.ROUND && k.act == 0) {
            certo("cada um uma vez só", nomes.add(k.name), letras[n] + " " + k.name);
            boolean la = Math.abs(k.x * w - 300 - n) < .2 && Math.abs(k.y * h - 300) < .2;
            certo("onde nasceu, e não onde está o de outro controle; e da segunda vez, onde ele deixou", la == (vez > 3 && k.name.equals("A")), letras[n] + " " + k.name + " " + vez + " " + k.x * w);
          }
          ve("os botões de " + m + " " + letras[n], String.join("", nomes), letras[n]);
          // Ele muda um de lugar: só vale para os jogos com este controle.
          for (Layout.Key k : l.keys) if (k.kind == Layout.ROUND && k.name.equals("A")) {
            k.x = (300 + n) / w;
            k.y = 300 / h;
          }
          l.save(pr);
        }
      }
    // Os que ele criou entram sem subir em cima dos outros; e um botão a mais não desmancha o que ele arrumou.
    for (int land = 0; land < 2; land++) {
      float w = land == 1 ? 1024 : 600, h = land == 1 ? 600 : 1024, top = land == 1 ? 0 : 510;
      List<Combo> dele = new ArrayList<>();
      for (int i = 0; i < 3; i++) {
        Combo c = new Combo("c" + i);
        c.steps.add(3 << i);
        c.only = i < 2;
        dele.add(c);
      }
      SharedPreferences pr = new SharedPreferences();
      Layout l = new Layout(Machine.SNES, land == 1, false, w, h, top, dele, true, tantos(Machine.SNES, false, 5, 0, true, false), "j", null, Walk.STICK);
      ve("o combo de todos os jogos espera ser chamado", l.get("c0").on + " " + l.get("c2").on, "true false");
      livre(l, w, h, "com combos dele");
      Layout.Key k = l.get(l.plan.deeds.get(1).id());
      k.x = .47f;
      k.y = land == 1 ? .3f : .93f;
      l.save(pr);
      Layout n = new Layout(Machine.SNES, land == 1, false, w, h, top, dele, true, tantos(Machine.SNES, false, 9, 0, true, false), "j", null, Walk.STICK);
      n.load(pr);
      ve("o que ele mudou de lugar fica", Math.round(n.get(k.id).x * 100) + " " + Math.round(n.get(k.id).y * 100), land == 1 ? "47 30" : "47 93");
      livre(n, w, h, "com mais quatro da IA");
      // O que ele levou para outro lugar com um jeito de andar fica lá com o outro; e pôr tudo de volta é pôr tudo mesmo.
      Layout.Key a = n.get("alavanca");
      a.x = .5f;
      a.y = .5f;
      n.save(pr);
      Layout x = new Layout(Machine.SNES, land == 1, false, w, h, top, dele, true, tantos(Machine.SNES, false, 9, 0, true, false), "j", null, Walk.CROSS), novo = new Layout(Machine.SNES, land == 1, false, w, h, top, dele, true, tantos(Machine.SNES, false, 9, 0, true, false), "j", null, Walk.CROSS);
      x.load(pr);
      ve("o direcional vai para onde estava o analógico", Math.round(x.get("cruz").x * 100) + " " + Math.round(x.get("cruz").y * 100) + " " + Math.round(x.get("cruz").size), "50 50 170");
      x.reset(pr);
      x.load(pr);
      ve("pôr de volta", Math.round(x.get("cruz").x * w) + " " + Math.round(x.get("cruz").y * h), Math.round(novo.get("cruz").x * w) + " " + Math.round(novo.get("cruz").y * h));
      Layout.forgetAll(pr, "j");
      ve("esquecer os lugares", pr.getAll().size(), 0);
    }
  }

  // ---- O controle que ele monta ------------------------------------------------------------------------------------

  private static Layout.Key de(Layout l, int bit) {
    for (Layout.Key k : l.keys) if (k.combo == null && Dress.fits(k) && k.bits == 1 << bit) return k;
    return null;
  }

  private static String lugar(Layout.Key k) {
    return Math.round(k.x * 1000) + " " + Math.round(k.y * 1000);
  }

  private static void roupa() throws Exception {
    ve("todo desenho tem um nome e um grupo", new TreeSet<>(Meaning.all()), new TreeSet<>(Signs.names()));
    int n = 0;
    for (List<String> g : Meaning.GROUPS.values()) n += g.size();
    ve("e está num grupo só", n, Signs.names().size());
    for (String x : Signs.names()) certo("o nome cabe no botão", Meaning.of(x).length() > 1 && Meaning.of(x).length() <= Dress.LONG, x + " " + Meaning.of(x));
    float w = 600, h = 1024, top = 510;
    Machine s = Machine.SNES;
    SharedPreferences pr = new SharedPreferences();
    ve("num jogo novo não há", Dress.load(pr, "j"), null);
    Layout a = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, null, "j", null, Walk.STICK);
    Dress d = new Dress();
    d.put(Dress.id(de(a, Machine.A)), "punch", null, null);
    d.put(Dress.id(de(a, Machine.B)), null, "Atacar com muita força", 0xffd8433c);
    d.put(Dress.id(de(a, Machine.R)), "run", null, null);
    d.put(Dress.id(de(a, Machine.X)), Dress.OWN + "abc", null, null);
    d.save(pr, "j");
    d = Dress.load(pr, "j");
    Layout b = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, null, "j", null, Walk.STICK, d);
    b.load(pr);
    ve("o soco no A", de(b, Machine.A).sign() + " " + de(b, Machine.A).label() + " " + lugar(de(b, Machine.A)), "punch Punch " + lugar(de(a, Machine.A)));
    ve("as letras dele no B", de(b, Machine.B).sign() + "/" + de(b, Machine.B).label() + "/" + Integer.toHexString(de(b, Machine.B).look.color), "/Atacar com mui/ffd8433c");
    ve("o comprido com desenho fica redondo", de(b, Machine.R).kind + " " + Math.round(de(b, Machine.R).size) + " " + de(a, Machine.R).kind, Layout.ROUND + " 84 " + Layout.PILL);
    ve("um desenho dele, sem nome, tem a letra", de(b, Machine.X).sign() + " " + de(b, Machine.X).label(), "meu:abc X");
    ve("os outros como vieram", de(b, Machine.Y).look + " " + de(b, Machine.L).kind, "null " + Layout.PILL);
    for (Layout.Key k : b.keys) if (!Dress.fits(k)) ve("o menu e o direcional não se vestem", d.of(k), null);
    // O lugar e o tamanho são só deste jogo, e ficam.
    Layout.Key r = de(b, Machine.R);
    r.x = .5f;
    r.y = .7f;
    r.size = 130;
    b.save(pr);
    b = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, null, "j", null, Walk.STICK, d);
    b.load(pr);
    ve("o lugar e o tamanho ficam", lugar(de(b, Machine.R)) + " " + Math.round(de(b, Machine.R).size), "500 700 130");
    Layout o = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, null, "outro", null, Walk.STICK);
    o.load(pr);
    ve("noutro jogo do mesmo videogame, nada mudou", lugar(de(o, Machine.R)) + " " + de(o, Machine.R).kind, lugar(de(a, Machine.R)) + " " + Layout.PILL);
    // Sem o desenho, ele volta a ser comprido, no lugar em que estava.
    d.put(Dress.id(de(b, Machine.R)), "", null, null);
    b = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, null, "j", null, Walk.STICK, d);
    b.load(pr);
    r = de(b, Machine.R);
    ve("sem o desenho", r.kind + " " + Math.round(r.size) + " " + (Math.hypot(r.x * w - 300, r.y * h - 716.8) < 40), Layout.PILL + " 150 true");
    // Outro desenho leva o nome do de antes; o nome que ele escreve depois fica.
    d.put("b1", "sword", null, null);
    d.put("b1", null, "Corte", null);
    ve("o nome dele", d.of(chave(1)).name, "Corte");
    d.put("b1", null, null, 0xff2f86d6);
    ve("só a cor muda", d.of(chave(1)).name + " " + d.of(chave(1)).sign, "Corte sword");
    d.put("b1", "axe", null, null);
    ve("outro desenho, outro nome", d.of(chave(1)).name + "/" + d.of(chave(1)).sign, "/axe");
    d.put("b1", "", "", 0);
    ve("como veio", d.of(chave(1)), null);
    // Os lugares de todos os jogos deste videogame são o começo dos deste.
    pr = new SharedPreferences();
    Layout.Key y = de(o, Machine.Y);
    y.x = .42f;
    y.y = .9f;
    o.save(pr);
    Layout.own(pr, s, false, "j");
    b = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, null, "j", null, Walk.STICK, new Dress());
    b.load(pr);
    ve("começa de onde ele tinha posto", lugar(de(b, Machine.Y)), "420 900");
    // Por cima do que a IA fez: o desenho dele vale, e a letra também.
    Plan p = le(s, false, "", botao("Pular", "jump", "B", "\"reach\":\"main\""), botao("Soco", "punch", "Y", "\"strength\":2"), botao("Magia", "magic", "L+R", ""));
    d = new Dress();
    d.put("b" + Integer.toHexString(1 << Machine.B), "fly", null, null);
    d.put("b" + Integer.toHexString(1 << Machine.Y), Dress.LETTERS, null, null);
    b = new Layout(s, false, false, w, h, top, new ArrayList<>(), true, p, "j", null, Walk.STICK, d);
    ve("sobre o da IA", de(b, Machine.B).sign() + " " + de(b, Machine.B).label() + "; " + de(b, Machine.Y).sign() + "/" + de(b, Machine.Y).label() + "/" + de(b, Machine.Y).strength() + "; " + b.get(p.deeds.get(2).id()).sign(), "fly Fly; /Soco/0; magic");
    // O que se guardou estragado não derruba.
    pr.edit().putString("roupa-x", "{\"b1\":[\"nada\",\"\",0],\"b2\":[\"meu:1\",\"\",0],\"b4\":7,\"b8\":[\"-\"]}").commit();
    d = Dress.load(pr, "x");
    ve("estragado", d.of(chave(1)) + " " + d.of(chave(2)).sign + " " + d.of(chave(4)) + " " + d.of(chave(8)).sign, "null meu:1 null -");
    pr.edit().putString("roupa-y", "não é nada").commit();
    ve("nem isto", Dress.load(pr, "y").empty(), true);
    // Em todos os videogames, com um desenho em cada botão, posto um de cada vez como ele faz: nenhum fica por cima de outro, nem fora da tela.
    int vezes = 0;
    for (Machine m : Machine.values())
      for (int land = 0; land < 2; land++)
        for (int seis = 0; seis < (m == Machine.MD ? 2 : 1); seis++)
          for (int anda : ANDA) {
            float ww = land == 1 ? 1024 : 600, hh = land == 1 ? 600 : 1024, tt = land == 1 ? 0 : 510;
            pr = new SharedPreferences();
            d = new Dress();
            Layout l = new Layout(m, land == 1, seis == 1, ww, hh, tt, new ArrayList<>(), true, null, "j", null, anda, d);
            l.load(pr);
            List<String> todos = new ArrayList<>();
            for (Layout.Key k : l.keys) if (Dress.fits(k)) todos.add(Dress.id(k));
            for (String id : todos) {
              l.save(pr);
              d.put(id, "punch", null, null);
              l = new Layout(m, land == 1, seis == 1, ww, hh, tt, new ArrayList<>(), true, null, "j", null, anda, d);
              l.load(pr);
              vezes++;
              String onde = m + " " + land + " " + seis + " andar " + anda + " " + id;
              for (Layout.Key k : l.keys) {
                if (!k.on) continue;
                if (Dress.fits(k)) certo("inteiro na tela", k.x * ww - k.size / 2 >= -1 && k.x * ww + k.size / 2 <= ww + 1 && k.y * hh + k.high() / 2 <= hh + 1 && k.y * hh - k.high() / 2 >= -1, onde + " " + k.id);
              }
              // O que acabou de ganhar um desenho não sobe em cima de nenhum outro.
              for (Layout.Key k : l.keys) if (k.on && Dress.fits(k) && Dress.id(k).equals(id)) longeDosOutros(l, k, ww, hh, -2, onde);
            }
          }
    System.out.println("  " + vezes + " botões vestidos um a um, em todos os videogames");
  }

  /** Um botão qualquer, que aperta isto. */
  private static Layout.Key chave(int bits) {
    return new Layout.Key("k", Layout.ROUND, "A", null, bits, 0);
  }

  /** Com que ele anda não fica por cima de nada, nem do que é comprido. */
  private static void longeDosOutros(Layout l, Layout.Key k, float w, float h, double vao, String onde) {
    for (Layout.Key o : l.keys) {
      if (o == k || !o.on) continue;
      double alto = o.high() / 2, lado = o.size / 2 - alto, dx = Math.max(0, Math.abs(k.x - o.x) * w - lado), dy = (k.y - o.y) * h, d = Math.hypot(dx, dy) - k.size / 2 - alto;
      certo("o de andar longe dos outros", d >= vao, onde + ": " + k.id + " e " + o.id + " " + d);
    }
  }

  private static void livre(Layout l, float w, float h, String onde) {
    for (Layout.Key k : l.keys)
      for (Layout.Key o : l.keys) {
        if (o == k || !o.on || !k.on || k.kind == Layout.PILL || o.kind == Layout.PILL) continue;
        double vao = Math.hypot((k.x - o.x) * w, (k.y - o.y) * h) - k.size / 2 - o.size / 2;
        certo("nenhum sobre o outro, " + onde, vao >= 1, k.id + " e " + o.id + " " + vao);
      }
  }

  // ---- Os que vêm com o app ---------------------------------------------------------------------------------------------------

  private static void prontos(String arquivo) throws Exception {
    if (!Files.exists(Paths.get(arquivo))) return;
    JSONObject o = new JSONObject(new String(Files.readAllBytes(Paths.get(arquivo)), "UTF-8"));
    int n = 0;
    for (Iterator<String> i = o.keys(); i.hasNext(); ) {
      String k = i.next();
      Machine m = Machine.named(k);
      JSONObject q = o.getJSONObject(k);
      Plan p = Plan.read(q, m, q.optBoolean("six_buttons"));
      certo("pronto: " + k, p != null && p.deeds.size() == q.getJSONArray("buttons").length() && p.known == Plan.WELL, diz(p, m));
      Set<String> desenhos = new HashSet<>();
      int usados = 0;
      for (Plan.Deed d : p.deeds) {
        certo("com desenho: " + k, !d.sign.isEmpty() && desenhos.add(d.sign), d.label);
        certo("com nome curto: " + k, !d.label.isEmpty() && d.label.replaceAll("~\\d$", "").length() <= 10, d.label);
        for (int b : d.steps) usados |= b;
      }
      System.out.println("  " + k + ": " + diz(p, m));
      n++;
    }
    System.out.println("  " + n + " jogos com o seu controle pronto");
  }
}
