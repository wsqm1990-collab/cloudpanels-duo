import android.view.MotionEvent;
import java.util.*;
import os.cloudpanels.cloude.Hand;

/**
 * Milhares de toques sorteados, com o tamanho, o atraso e o tremor de uma tela de verdade: caneta comum, um a quatro dedos e
 * a mão que descansa. Cada gesto tem de dar no que ele é, e nenhum traço pode sumir.
 */
public class Toque {
  static final Random R = new Random(7);
  static double u(double a, double b) { return a + (b - a) * R.nextDouble(); }
  static double n(double m, double s) { return m + s * R.nextGaussian(); }

  /** Como a tela diz a largura: em pontos, em números pequenos, sempre a mesma, ou nada. */
  static int screen;
  static float says(double w) {
    return screen == 0 ? (float) Math.max(4, w) : screen == 1 ? Math.max(1, Math.round(w * .22)) : screen == 2 ? 10 : 0;
  }

  static final int PEN = 0, FINGER = 1, THUMB = 2, PALM = 3;

  static class Contact {
    double t0, t1, x, y, vx, vy, w, w0, grow, curve, shiftX, shiftY;
    int kind;
    double from = 0;
    /** Para girar em volta de um ponto. */
    double cx, cy, spin;
    boolean spins;
    Contact(int kind, double t0, double t1, double x, double y) {
      this.kind = kind; this.t0 = t0; this.t1 = t1; this.x = x; this.y = y;
      if (kind == PEN) { w = Math.max(12, n(penWide, 2.5)); w0 = w * u(.5, .9); grow = 12; }
      else if (kind == FINGER) { w = Math.max(34, n(52, 7)); w0 = w * u(.25, .7); grow = u(15, 35); }
      else if (kind == THUMB) { w = Math.max(42, n(64, 9)); w0 = w * u(.25, .7); grow = u(15, 35); }
      else { w = u(95, 210); w0 = w * u(.18, .45); grow = u(35, 90); shiftX = n(0, 5); shiftY = n(0, 5); }
    }
    Contact go(double vx, double vy) { this.vx = vx; this.vy = vy; return this; }
    Contact after(double ms) { from = ms; return this; }
    Contact turn(double cx, double cy, double spin) { spins = true; this.cx = cx; this.cy = cy; this.spin = spin; return this; }
    double wide(double t) { return w0 + (w - w0) * (1 - Math.exp(-(t - t0) / grow)) + n(0, kind == PALM ? 3 : 1.2); }
    double[] at(double t) {
      double s = Math.max(0, t - t0 - from) / 1000, settle = 1 - Math.exp(-(t - t0) / 90);
      double px = x + vx * s + shiftX * settle, py = y + vy * s + curve * s * s + shiftY * settle;
      if (spins) { double a = spin * s, dx = x - cx, dy = y - cy; px = cx + dx * Math.cos(a) - dy * Math.sin(a); py = cy + dx * Math.sin(a) + dy * Math.cos(a); }
      return new double[] {px + n(0, .5), py + n(0, .5)};
    }
  }

  static double penWide = 22;

  static class Sheet implements Hand.Sheet {
    List<List<double[]>> strokes = new ArrayList<>();
    List<double[]> now;
    List<Integer> taps = new ArrayList<>();
    int grips, swipes; double moved, gx, gy, gd, zoom = 1, turned, ga;
    long wake = -1, clock;
    Hand h;
    public boolean start(MotionEvent e, int i) { now = new ArrayList<>(); draw(e, i); return true; }
    public boolean from(MotionEvent e, int i, float[] x, float[] y, long[] t, int n) { now = new ArrayList<>(); more(e, i, x, y, t, 0, n); return true; }
    public void more(MotionEvent e, int i, float[] x, float[] y, long[] t, int k, int n) { for (; k < n; k++) now.add(new double[] {x[k], y[k], t[k]}); }
    public void draw(MotionEvent e, int i) { now.add(new double[] {e.getX(i), e.getY(i), e.getEventTime()}); }
    public void lift(MotionEvent e, int i) { draw(e, i); strokes.add(now); now = null; }
    public void drop() { now = null; }
    public void dot(float x, float y) { now = new ArrayList<>(); now.add(new double[] {x, y, 0}); strokes.add(now); now = null; }
    public boolean second(MotionEvent e, int i) { return false; }
    public boolean open() { return false; }
    /** Quanto a folha andou com os dedos e depois voltou, porque eles só encostaram; e quando ela começou a andar. */
    double lost, late = -1;
    public void grip(float ax, float ay, float bx, float by) { grips++; gx = (ax + bx) / 2; gy = (ay + by) / 2; gd = Math.hypot(ax - bx, ay - by); ga = Math.atan2(by - ay, bx - ax); moved = 0; if (late < 0) late = clock; }
    public void back() { grips--; lost = Math.max(lost, moved + 100 * Math.abs(zoom - 1)); moved = 0; zoom = 1; turned = 0; late = -1; }
    public void pinch(MotionEvent e, int i, int j) { moved = Math.max(moved, Math.hypot((e.getX(i) + e.getX(j)) / 2 - gx, (e.getY(i) + e.getY(j)) / 2 - gy)); zoom = Math.hypot(e.getX(i) - e.getX(j), e.getY(i) - e.getY(j)) / gd; turned = Math.atan2(e.getY(j) - e.getY(i), e.getX(j) - e.getX(i)) - ga; }
    public void loose(MotionEvent e, int i, int j, long ms) {}
    public void tap(int n) { taps.add(n); }
    public void swipe(int n, float dx, float dy) { swipes++; }
    public void wake(long ms) { wake = clock + ms; }
    void clear() { strokes.clear(); taps.clear(); grips = swipes = 0; moved = lost = 0; late = -1; now = null; zoom = 1; turned = 0; }
  }

  /** Toca tudo isto na folha, na ordem e com o ritmo de uma tela. */
  static void play(Hand h, Sheet s, List<Contact> all) {
    double t = Double.MAX_VALUE, end = 0, step = u(11, 17);
    for (Contact c : all) { t = Math.min(t, c.t0); end = Math.max(end, c.t1); }
    Map<Contact, Integer> on = new LinkedHashMap<>();
    Set<Contact> gone = new HashSet<>();
    float[][] last = new float[32][];
    for (; t <= end + 2 * step; t += step) {
      s.clock = (long) t;
      for (Contact c : all) if (!on.containsKey(c) && !gone.contains(c) && c.t0 <= t && c.t1 > t) {
        int id = 0; while (on.containsValue(id)) id++;
        on.put(c, id);
        send(h, on, c, on.size() == 1 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN, t, last, true);
      }
      List<Contact> out = new ArrayList<>();
      for (Contact c : on.keySet()) if (c.t1 <= t) out.add(c);
      if (out.size() < on.size() && !on.isEmpty()) send(h, on, null, MotionEvent.ACTION_MOVE, t, last, true);
      for (Contact c : out) { send(h, on, c, on.size() == 1 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP, t, last, false); on.remove(c); gone.add(c); }
      if (s.wake > 0 && t >= s.wake) { s.wake = -1; h.tick((long) t); }
    }
    if (s.wake > 0) { h.tick(s.wake + 1); s.wake = -1; }
  }

  static void send(Hand h, Map<Contact, Integer> on, Contact who, int act, double t, float[][] last, boolean fresh) {
    MotionEvent e = new MotionEvent();
    int n = on.size(), k = 0;
    e.act = act; e.time = (long) t; e.ids = new int[n]; e.x = new float[n]; e.y = new float[n]; e.wide = new float[n];
    List<Map.Entry<Contact, Integer>> l = new ArrayList<>(on.entrySet());
    l.sort(Comparator.comparing(Map.Entry::getValue));
    for (Map.Entry<Contact, Integer> c : l) {
      int id = c.getValue();
      if (fresh && (act == MotionEvent.ACTION_MOVE || c.getKey() == who) || last[id] == null) { double[] p = c.getKey().at(t); last[id] = new float[] {(float) p[0], (float) p[1], says(c.getKey().wide(t))}; }
      e.ids[k] = id; e.x[k] = last[id][0]; e.y[k] = last[id][1]; e.wide[k] = last[id][2];
      if (c.getKey() == who) e.index = k;
      k++;
    }
    h.touch(e);
  }

  static List<Contact> l(Contact... c) { return new ArrayList<>(Arrays.asList(c)); }

  static Contact pen(double t0, double ms) { double a = u(0, 6.28), v = u(60, 900); Contact c = new Contact(PEN, t0, t0 + ms, u(150, 450), u(200, 800)).go(v * Math.cos(a), v * Math.sin(a)); c.curve = u(-400, 400); return c; }

  /** A mão perto da caneta: uma a três partes dela. */
  static List<Contact> palm(double t0, double t1, double x, double y) {
    List<Contact> p = new ArrayList<>();
    int parts = 1 + R.nextInt(3);
    for (int i = 0; i < parts; i++) { Contact c = new Contact(PALM, t0 + (i == 0 ? 0 : u(0, 180)), t1 + u(-40, 40), x + 90 + u(0, 60), y + 70 + i * 90 + u(0, 30)); if (i > 0) { c.w *= u(.45, .9); c.w0 = c.w * u(.2, .5); } p.add(c); }
    return p;
  }

  interface Test { String run(Hand h, Sheet s); }

  static String pretty(Sheet s) { return "traços " + s.strokes.size() + " toques " + s.taps + " segura " + s.grips + " arrasta " + s.swipes + String.format(" moveu %.0f", s.moved); }

  /** Quanto tempo, em média, a folha demora para ir com os dedos, contado de quando os dois estão nela e um deles começa a andar. */
  static double waited; static int gone;
  static List<Contact> two(Contact a, Contact b) {
    begins = Math.max(Math.max(a.t0, b.t0), Math.min(a.vx == 0 && a.vy == 0 && !a.spins ? 1e9 : a.t0 + a.from, b.vx == 0 && b.vy == 0 && !b.spins ? 1e9 : b.t0 + b.from));
    return l(a, b);
  }
  static double begins;
  static void counted(Sheet s) { if (s.late >= 0) { waited += Math.max(0, s.late - begins); gone++; } }

  static String whole(Sheet s, List<Contact> pens) {
    if (s.strokes.size() != pens.size()) return pretty(s) + ", eram " + pens.size() + " traços";
    if (!s.taps.isEmpty() || s.grips > 0 && s.moved > 14 || s.swipes > 0) return pretty(s);
    for (int i = 0; i < pens.size(); i++) {
      Contact c = pens.get(i); List<double[]> q = s.strokes.get(i);
      if (Math.hypot(q.get(0)[0] - c.x, q.get(0)[1] - c.y) > 14) return "traço " + i + " não começa onde devia";
      if (q.size() < (c.t1 - c.t0) / 17 * .8 - 1 && q.size() > 1) return "traço " + i + " com só " + q.size() + " pontos de " + Math.round((c.t1 - c.t0) / 14);
    }
    return null;
  }

  public static void main(String[] args) {
    int N = args.length > 0 ? Integer.parseInt(args[0]) : 2000;
    Map<String, Test> tests = new LinkedHashMap<>();
    for (int f = 2; f <= 4; f++) {
      final int k = f;
      tests.put("toque de " + k + " dedos", (h, s) -> {
        List<Contact> c = new ArrayList<>(); double t = 0, up = u(70, 260);
        for (int i = 0; i < k; i++) c.add(new Contact(FINGER, i == 0 ? 0 : u(0, 110), up + u(0, 110), 150 + i * u(70, 100), 400 + u(-60, 60)));
        for (Contact x : c) x.t1 = Math.max(x.t1, x.t0 + 50);
        play(h, s, c);
        return s.taps.equals(Collections.singletonList(k)) && s.strokes.isEmpty() && s.grips == 0 ? null : pretty(s);
      });
    }
    tests.put("pinça, os dois dedos andam", (h, s) -> {
      double v = u(120, 900) * (R.nextBoolean() ? 1 : -1), a = u(0, 6.28), d = v > 0 ? u(60, 110) : u(170, 260), ms = Math.min(700, (v > 0 ? 180 : d - 60) / Math.abs(v) * 1000 + 60);
      play(h, s, two(new Contact(THUMB, 0, ms + 60, 300 - d * Math.cos(a), 500 - d * Math.sin(a)).go(-v * Math.cos(a), -v * Math.sin(a)).after(u(0, 90)), new Contact(FINGER, u(0, 140), ms + 60 + u(0, 60), 300 + d * Math.cos(a), 500 + d * Math.sin(a)).go(v * Math.cos(a), v * Math.sin(a)).after(u(0, 60))));
      counted(s);
      return s.grips == 1 && s.strokes.isEmpty() && s.taps.isEmpty() && (v > 0 ? s.zoom > 1.08 : s.zoom < .92) ? null : pretty(s) + String.format(" zoom %.2f", s.zoom);
    });
    tests.put("pinça com o polegar parado", (h, s) -> {
      double v = u(120, 700), a = u(0, 6.28), d = u(110, 160), ms = Math.min(900, 200 / v * 1000 + 100);
      play(h, s, two(new Contact(THUMB, 0, ms + 80, 300, 500), new Contact(FINGER, u(0, 200), ms + 80 + u(0, 60), 300 + d * Math.cos(a), 500 + d * Math.sin(a)).go(v * Math.cos(a), v * Math.sin(a)).after(u(30, 120))));
      counted(s);
      return s.grips == 1 && s.strokes.isEmpty() && s.taps.isEmpty() && s.zoom > 1.1 ? null : pretty(s) + String.format(" zoom %.2f", s.zoom);
    });
    tests.put("girar a folha", (h, s) -> {
      double w = u(1.2, 4) * (R.nextBoolean() ? 1 : -1), a = u(0, 6.28), d = u(80, 150), ms = u(250, 700);
      play(h, s, two(new Contact(THUMB, 0, ms + 60, 300 - d * Math.cos(a), 500 - d * Math.sin(a)).turn(300, 500, w).after(u(0, 80)), new Contact(FINGER, u(0, 140), ms + 60 + u(0, 60), 300 + d * Math.cos(a), 500 + d * Math.sin(a)).turn(300, 500, w)));
      counted(s);
      return s.grips == 1 && s.strokes.isEmpty() && s.taps.isEmpty() && Math.abs(s.turned) > .1 ? null : pretty(s) + String.format(" girou %.2f", s.turned);
    });
    tests.put("mover com dois dedos", (h, s) -> {
      double a = u(0, 6.28), v = u(150, 900), ms = u(200, 600);
      play(h, s, two(new Contact(FINGER, 0, ms, 250, 500).go(v * Math.cos(a), v * Math.sin(a)).after(u(0, 80)), new Contact(FINGER, u(0, 120), ms + u(0, 50), 340, 470).go(v * Math.cos(a), v * Math.sin(a)).after(u(0, 40))));
      counted(s);
      return s.grips == 1 && s.strokes.isEmpty() && s.taps.isEmpty() ? null : pretty(s);
    });
    tests.put("três dedos para baixo", (h, s) -> {
      double v = u(300, 900), ms = u(250, 500); List<Contact> c = new ArrayList<>();
      for (int i = 0; i < 3; i++) c.add(new Contact(FINGER, i == 0 ? 0 : u(0, 90), ms + u(0, 60), 180 + 85 * i, 300 + u(-30, 30)).go(n(0, 20), v).after(u(60, 110)));
      play(h, s, c);
      return s.swipes > 0 && s.strokes.isEmpty() && s.taps.isEmpty() ? null : pretty(s);
    });
    tests.put("só a caneta", (h, s) -> { Contact c = pen(0, u(60, 900)); play(h, s, l(c)); return whole(s, l(c)); });
    tests.put("um dedo desenha", (h, s) -> { double a = u(0, 6.28); Contact c = new Contact(FINGER, 0, u(200, 800), 300, 500).go(400 * Math.cos(a), 400 * Math.sin(a)); play(h, s, l(c)); return whole(s, l(c)); });
    tests.put("a mão descansa, e a caneta faz muitos traços", (h, s) -> {
      List<Contact> pens = new ArrayList<>(); double t = u(90, 1200);
      for (int i = 0; i < 6; i++) { Contact c = pen(t, u(50, 500)); pens.add(c); t = c.t1 + u(60, 500); }
      List<Contact> all = palm(0, t + 100, 450, 800); all.addAll(pens); play(h, s, all);
      return whole(s, pens);
    });
    tests.put("a caneta começa, e a mão pousa depois", (h, s) -> {
      Contact c = pen(0, u(500, 1200)); double at = u(20, 450); List<Contact> all = palm(at, c.t1 + u(-50, 300), 450, 800); all.add(0, c); play(h, s, all);
      return whole(s, l(c));
    });
    tests.put("pontos da caneta com a mão ao lado", (h, s) -> {
      List<Contact> pens = new ArrayList<>(); double t = u(200, 900);
      for (int i = 0; i < 5; i++) { Contact c = new Contact(PEN, t, t + u(45, 130), u(150, 350), u(300, 700)); pens.add(c); t = c.t1 + u(120, 400); }
      List<Contact> all = palm(0, t + 100, 380, 760); all.addAll(pens); play(h, s, all);
      return whole(s, pens);
    });
    tests.put("a mão encosta e sai", (h, s) -> { play(h, s, palm(0, u(80, 900), 200, 500)); return s.strokes.isEmpty() && s.taps.isEmpty() && s.moved < 20 ? null : pretty(s); });
    String[] screens = {"largura de verdade", "largura em números pequenos", "sempre a mesma largura", "sem largura"};
    boolean good = true;
    for (screen = 0; screen < 4; screen++)
      for (double p : screen == 0 ? new double[] {16, 22, 32} : new double[] {22}) {
        penWide = p;
        System.out.println("Tela: " + screens[screen] + (screen == 0 ? ", caneta de " + Math.round(p) + " pontos" : ""));
        for (Map.Entry<String, Test> t : tests.entrySet()) {
          int bad = 0; Map<String, Integer> why = new TreeMap<>(); waited = gone = 0;
          for (int i = 0; i < N; i++) {
            Sheet s = new Sheet(); Hand h = new Hand(s, 1); s.h = h;
            for (int k = 0; k < 6; k++) play(h, s, l(pen(0, u(200, 700)))); // Ele já desenhou um pouco com a caneta.
            s.clear();
            String r = t.getValue().run(h, s);
            if (r != null) { bad++; why.merge(r.replaceAll("[0-9.]+ pontos.*", "poucos pontos").replaceAll("moveu .*", ""), 1, Integer::sum); }
          }
          double pc = 100.0 * bad / N;
          String top = why.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(3).map(e -> e.getValue() + "× " + e.getKey()).reduce((a, b) -> a + "; " + b).orElse("");
          boolean hand = t.getKey().contains("mão");
          // Uma caneta tão grossa quanto um dedo, ou uma tela que não diz a largura: a mão ainda pode deixar um ponto.
          double most = screen == 0 ? hand ? p > 30 ? 10 : 5 : p > 30 ? 5 : 2.5 : hand ? 100 : 4;
          double late = gone == 0 ? 0 : waited / gone;
          boolean slow = late > (screen < 2 && p < 30 ? 50 : 80);
          if (pc > most || slow) good = false;
          System.out.printf("  %s %-46s %5.1f%% errados  %s%s%n", pc > most || slow ? "RUIM" : "ok  ", t.getKey(), pc, gone == 0 ? "" : String.format("[a folha anda %.0f ms depois dos dedos]  ", late), bad == 0 ? "" : top);
        }
      }
    if (!good) System.exit(1);
  }
}
