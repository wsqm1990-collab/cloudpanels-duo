package os.cloudpanels.notes;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;
import os.cloudpanels.reader.*;

/**
 * A sheet to write on with the pen, that gives back typed words. For the agenda, it also gives what each thing is, the day
 * and the hour. What was written waits here until it is read: without internet, or if he leaves, it is not lost.
 */
public final class Quill extends Activity {
  static final int ASKED = 95;
  private Kit k;
  private SharedPreferences p;
  private Sheet sheet;
  private LinearLayout card;
  private TextView go, say, again;
  private View undo, redo, clean;
  private int day;
  private String what;
  private boolean reading, ended;
  private int turn;
  private final Handler handler = new Handler();
  private final ExecutorService io = Executors.newSingleThreadExecutor();

  /** day: the page of the agenda that is open. Below zero: only words, for the field called what. */
  static Intent ask(Context c, int day, String what) {
    return new Intent(c, Quill.class).putExtra("dia", day).putExtra("oque", what);
  }

  private File kept() {
    return new File(getFilesDir(), "a-caneta.folha");
  }

  protected void onCreate(Bundle b) {
    super.onCreate(b);
    os.cloudpanels.reader.Health.watch(this);
    Pictures.ready();
    p = getSharedPreferences("prefs", MODE_PRIVATE);
    k = new Kit(this);
    k.accent = Ink.SKY;
    Kit.whole(this);
    day = getIntent().getIntExtra("dia", -1);
    what = getIntent().getStringExtra("oque");
    sheet = new Sheet();
    build();
    io.execute(() -> {
      try {
        Page g = Page.read(kept());
        handler.post(() -> {
          if (!ended && sheet.marks.isEmpty()) sheet.put(g.marks);
        });
      } catch (IOException | RuntimeException e) {
        kept().delete();
      }
    });
  }

  protected void onResume() {
    super.onResume();
    Kit.whole(this);
    Light.warm(this);
    Health.at(this, "caneta");
  }

  protected void onPause() {
    super.onPause();
    Health.at(this, null);
    if (sheet.hand.known > 0) p.edit().putFloat("touch", sheet.hand.usual).putInt("touches", sheet.hand.known).apply();
    keep();
  }

  protected void onDestroy() {
    ended = true;
    handler.removeCallbacksAndMessages(null);
    k.closeAll();
    io.shutdown();
    super.onDestroy();
  }

  public void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    k.turned();
    Kit.whole(this);
    build();
  }

  public void onWindowFocusChanged(boolean on) {
    if (on) Kit.whole(this);
  }

  public void onBackPressed() {
    if (reading) {
      calm(null);
      return;
    }
    super.onBackPressed();
  }

  /** What is on the sheet stays for the next time; an empty one leaves nothing behind. */
  private void keep() {
    Page g = new Page();
    g.marks.addAll(sheet.marks);
    if (g.marks.isEmpty()) {
      kept().delete();
      return;
    }
    try {
      Page.write(kept(), g.bytes());
    } catch (IOException e) {
      k.toast("Não foi possível guardar o que você escreveu. Veja se há espaço no tablet.");
    }
  }

  // ---- The screen ---------------------------------------------------------------------------------------

  private void build() {
    if (sheet.getParent() != null) ((ViewGroup) sheet.getParent()).removeView(sheet);
    LinearLayout all = k.col();
    all.setBackgroundColor(0xff0b1118);
    LinearLayout top = k.pad(k.row(), 6, 5, 10, 5);
    top.setBackgroundColor(0xff0f1722);
    k.add(top, k.icon("back", "Voltar", this::finish), 44, 46);
    k.add(top, k.one(k.title(k.width() < 460 ? "Com a caneta" : "Escreva com a caneta", 17.5f)), 0, -2, 1);
    undo = k.add(top, k.icon("undo", "Desfazer", () -> sheet.step(true)), 44, 46);
    redo = k.add(top, k.icon("redo", "Refazer", () -> sheet.step(false)), 44, 46);
    clean = k.add(top, k.icon("trash", "Limpar", () -> sheet.wipe()), 44, 46);
    k.gap(top, 6);
    k.put(all, top);
    LinearLayout bar = k.pad(k.row(), 18, 0, 10, 9);
    bar.setBackgroundColor(0xff0f1722);
    TextView hint = k.text(day < 0 ? "Uma linha ou várias, do seu jeito. Depois toque em Virar texto." : "O que é, o dia e a hora, do seu jeito. O dia e a hora vão sozinhos para o lugar.", 14, Ink.MUTED);
    k.add(bar, hint, 0, -2, 1);
    k.gap(bar, 12);
    go = k.button("Virar texto", "text", Kit.MAIN, this::read);
    k.add(bar, go, -2, 48);
    k.put(all, bar);
    FrameLayout room = new FrameLayout(this);
    room.addView(sheet, new FrameLayout.LayoutParams(-1, -1));
    card = k.pad(k.row(), 16, 12, 12, 12);
    card.setBackground(Ink.box(k.density, 0xfa151e2a, 16, 0xff38465a));
    card.setClickable(true);
    say = k.text("", 15, Ink.TEXT);
    k.add(card, say, 0, -2, 1);
    k.gap(card, 10);
    again = k.button("Tentar de novo", Kit.SECOND, this::read);
    k.add(card, again, -2, 46);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
    lp.setMargins(k.dp(14), k.dp(12), k.dp(14), 0);
    room.addView(card, lp);
    card.setVisibility(View.GONE);
    k.add(all, room, -1, 0, 1);
    setContentView(all);
    Light.warm(this);
    update();
  }

  private void update() {
    boolean any = !sheet.marks.isEmpty();
    go.setAlpha(any && !reading ? 1 : .45f);
    undo.setAlpha(sheet.undoes() ? 1 : .35f);
    redo.setAlpha(sheet.redoes() ? 1 : .35f);
    clean.setAlpha(any ? 1 : .35f);
  }

  /** No longer reading. why: what to tell him, if it did not work. */
  private void calm(String why) {
    reading = false;
    turn++;
    go.setText("Virar texto");
    say.setText(why == null ? "" : why);
    again.setVisibility(why == null ? View.GONE : View.VISIBLE);
    card.setVisibility(why == null ? View.GONE : View.VISIBLE);
    sheet.invalidate();
    update();
  }

  private void read() {
    if (reading) return;
    if (sheet.marks.isEmpty()) {
      k.toast("Escreva alguma coisa na folha");
      return;
    }
    sheet.hand.stop();
    Bitmap b = Scribe.picture(sheet.marks);
    if (b == null) return;
    reading = true;
    int mine = ++turn;
    go.setText("Lendo…");
    say.setText("Lendo a sua letra. Leva alguns segundos.");
    again.setVisibility(View.GONE);
    card.setVisibility(View.VISIBLE);
    update();
    sheet.invalidate();
    keep();
    io.execute(() -> {
      Scribe.Read got = null;
      String why = null;
      try {
        got = Scribe.read(this, b, day, false);
        if (got.text.isEmpty() && got.items.isEmpty()) why = "Não achei letras nesta folha. Escreva um pouco maior e tente de novo.";
      } catch (Throwable e) {
        why = Oracle.trouble(e) + " O que você escreveu continua aqui.";
      }
      Scribe.Read r = got;
      String bad = why;
      handler.post(() -> {
        if (ended || mine != turn) return;
        calm(bad);
        if (bad != null) return;
        sheet.marks.clear();
        kept().delete();
        setResult(RESULT_OK, Scribe.put(new Intent(), r));
        finish();
      });
    });
  }

  // ---- The sheet ----------------------------------------------------------------------------------------------

  /** Paper with lines. The strokes go to a picture as they are made, so that a full sheet is as quick as an empty one. */
  private final class Sheet extends View implements Hand.Sheet {
    final List<Page.Mark> marks = new ArrayList<>();
    private final LinkedList<List<Page.Mark>> back = new LinkedList<>(), forward = new LinkedList<>();
    final Hand hand = new Hand(this, k.density);
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap ink;
    private Canvas on;
    private float[] pts = new float[1024];
    private int count;
    private long t0;
    private final Path bit = new Path();
    private boolean live;

    Sheet() {
      super(Quill.this);
      setContentDescription("Folha para escrever");
      hand.guard = p.getBoolean("guard", true);
      hand.usual = p.getFloat("touch", 0);
      hand.known = p.getInt("touches", 0);
      pen.setStyle(Paint.Style.STROKE);
      pen.setStrokeCap(Paint.Cap.ROUND);
      pen.setStrokeJoin(Paint.Join.ROUND);
      pen.setColor(0xff1c2a44);
      pen.setStrokeWidth(k.dp(3.4f));
    }

    void put(List<Page.Mark> all) {
      marks.addAll(all);
      paint();
      update();
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      if (w <= 0 || h <= 0) return;
      try {
        ink = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        on = new Canvas(ink);
      } catch (OutOfMemoryError e) {
        ink = null;
        on = null;
      }
      paint();
    }

    private void paint() {
      if (ink != null) {
        ink.eraseColor(0);
        for (Page.Mark m : marks) on.drawPath(Scribe.way(m.p), pen);
      }
      invalidate();
    }

    protected void onDraw(Canvas c) {
      c.drawColor(Ink.PAPER);
      float gap = k.dp(62), w = getWidth(), h = getHeight();
      q.setStyle(Paint.Style.FILL);
      q.setColor(0xffd9cdb2);
      for (float y = k.dp(84); y < h - k.dp(8); y += gap) c.drawRect(k.dp(18), y, w - k.dp(18), y + Math.max(1, k.density), q);
      if (marks.isEmpty() && !live) {
        q.setTypeface(Ink.title(getContext()));
        q.setColor(0x339c8a62);
        q.setTextSize(k.dp(33));
        c.drawText(day < 0 ? "Escreva aqui" : "Dentista, quinta às 15 h", k.dp(30), k.dp(84) - k.dp(9), q);
      }
      if (ink != null) c.drawBitmap(ink, 0, 0, null);
      else for (Page.Mark m : marks) c.drawPath(Scribe.way(m.p), pen);
      if (reading) {
        // A light goes over the writing while it is being read.
        float t = SystemClock.uptimeMillis() % 1500 / 1500f, y = t * (h + k.dp(160)) - k.dp(80);
        q.setShader(new LinearGradient(0, y - k.dp(70), 0, y + k.dp(70), new int[] {0x008fd3ff, 0x558fd3ff, 0x008fd3ff}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, y - k.dp(70), w, y + k.dp(70), q);
        q.setShader(null);
        postInvalidateDelayed(40);
      }
    }

    boolean undoes() {
      return !back.isEmpty();
    }

    boolean redoes() {
      return !forward.isEmpty();
    }

    private void remember() {
      back.addLast(new ArrayList<>(marks));
      if (back.size() > 200) back.removeFirst();
      forward.clear();
    }

    void step(boolean undo) {
      LinkedList<List<Page.Mark>> from = undo ? back : forward, to = undo ? forward : back;
      if (from.isEmpty() || reading) return;
      to.addLast(new ArrayList<>(marks));
      marks.clear();
      marks.addAll(from.removeLast());
      paint();
      update();
    }

    void wipe() {
      if (marks.isEmpty() || reading) return;
      remember();
      marks.clear();
      paint();
      update();
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (reading) return true;
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN && card.getVisibility() == View.VISIBLE) calm(null);
      hand.touch(e);
      return true;
    }

    // What the hand means here.

    private void add(float x, float y, long t) {
      if ((count + 1) * 4 > pts.length) pts = Arrays.copyOf(pts, pts.length * 2);
      int i = count * 4;
      pts[i] = x;
      pts[i + 1] = y;
      pts[i + 2] = 1;
      pts[i + 3] = t - t0;
      count++;
      if (on == null || count < 2) return;
      // Only the new bit of the line, and only its place on the screen.
      float ax = pts[i - 4], ay = pts[i - 3], sx = count > 2 ? (pts[i - 8] + ax) / 2 : ax, sy = count > 2 ? (pts[i - 7] + ay) / 2 : ay, ex = (ax + x) / 2, ey = (ay + y) / 2;
      bit.rewind();
      bit.moveTo(sx, sy);
      bit.quadTo(ax, ay, ex, ey);
      on.drawPath(bit, pen);
      int m = k.dp(4);
      invalidate((int) Math.min(sx, Math.min(ax, ex)) - m, (int) Math.min(sy, Math.min(ay, ey)) - m, (int) Math.max(sx, Math.max(ax, ex)) + m, (int) Math.max(sy, Math.max(ay, ey)) + m);
    }

    private void begin(float x, float y, long t) {
      if (marks.isEmpty()) invalidate(); // The example goes away.
      live = true;
      count = 0;
      t0 = t;
      add(x, y, t);
    }

    public boolean start(MotionEvent e, int i) {
      begin(e.getX(i), e.getY(i), e.getEventTime());
      return true;
    }

    public boolean from(MotionEvent e, int i, float[] x, float[] y, long[] t, int n) {
      begin(x[0], y[0], t[0]);
      more(e, i, x, y, t, 1, n);
      return true;
    }

    public void more(MotionEvent e, int i, float[] x, float[] y, long[] t, int j, int n) {
      if (live) for (; j < n; j++) add(x[j], y[j], t[j]);
    }

    public void draw(MotionEvent e, int i) {
      if (!live) return;
      for (int h = 0; h < e.getHistorySize(); h++) add(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h));
      add(e.getX(i), e.getY(i), e.getEventTime());
    }

    public void lift(MotionEvent e, int i) {
      if (!live) return;
      draw(e, i);
      done();
    }

    private void done() {
      live = false;
      Page.Mark m = new Page.Mark();
      m.kind = Page.PEN;
      m.color = pen.getColor();
      m.size = pen.getStrokeWidth();
      m.zoom = 1;
      m.p = Arrays.copyOf(pts, count * 4);
      m.measure();
      remember();
      marks.add(m);
      if (on != null) on.drawPath(Scribe.way(m.p), pen);
      RectF r = m.box;
      invalidate((int) r.left - 4, (int) r.top - 4, (int) r.right + 4, (int) r.bottom + 4);
      update();
    }

    public void drop() {
      if (!live) return;
      live = false;
      paint();
    }

    public void dot(float x, float y) {
      begin(x, y, SystemClock.uptimeMillis());
      done();
    }

    public boolean second(MotionEvent e, int i) {
      return false;
    }

    public boolean open() {
      return !hand.guard;
    }

    public void grip(MotionEvent e, int i, int j) {}

    public void pinch(MotionEvent e, int i, int j) {}

    public void loose(MotionEvent e, int i, int j, long ms) {}

    public void tap(int n) {
      if (n == 2) step(true);
      else if (n == 3) step(false);
    }

    public void swipe(int n, float dx, float dy) {}

    public void wake(long ms) {
      handler.postDelayed(() -> hand.tick(SystemClock.uptimeMillis()), ms);
    }
  }
}
