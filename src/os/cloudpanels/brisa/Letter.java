package os.cloudpanels.brisa;

import android.content.Context;
import android.graphics.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;
import os.cloudpanels.cloude.*;

/** Words on the sheet, by themselves or in the balloons of the comics. They may be changed later on. */
final class Letter implements Slate.Mode {
  private static final String[][] FONTS = {{T.s("Comics"), "balao.ttf"}, {T.s("Bold comics"), "balaoforte.ttf"}, {T.s("Impact"), "impacto.ttf"}, {T.s("Modern"), "forte.otf"}, {T.s("Book"), "livro.ttf"}, {T.s("Typewriter"), "maquina.ttf"}};
  private static final String[] BALLOONS = {T.s("No balloon"), T.s("Speech"), T.s("Square"), T.s("Thought"), T.s("Shout"), T.s("Narration"), T.s("Whisper")};
  private static final int NONE = 0, SPEECH = 1, ROUND = 2, THOUGHT = 3, SHOUT = 4, CAPTION = 5, WHISPER = 6;
  private static final int KNOB = 26;
  private static final Map<String, Typeface> faces = new HashMap<>();

  private final Atelier a;
  private final Kit k;
  private final Slate s;
  private final Work d;
  /** The layer that is being written again. */
  private Work.Layer old;
  private boolean was, done;
  private LinearLayout bar;
  private int page;

  // What it is, in points of the drawing.
  private String words = "";
  private String font = "balao.ttf";
  private float x, y, wide, size, turn, lines = 1, tipX, tipY, edge, thick;
  private int align = 1, ink, paper = Color.WHITE, border = 0xff14181f, balloon, edgeInk = Color.WHITE;
  private boolean capitals, tail = true;

  // How it lies now.
  private StaticLayout text;
  private final TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
  private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
  private Path shape;
  private float tw, th, halfW, halfH;

  Letter(Atelier a) {
    this.a = a;
    k = a.k;
    s = a.slate;
    d = a.d;
    ink = a.color;
  }

  /** New words: first they are written, then they are put in place. */
  void fresh(boolean inBalloon) {
    balloon = inBalloon ? SPEECH : NONE;
    capitals = inBalloon;
    if (inBalloon) ink = 0xff14181f;
    size = Math.max(14, Math.min(d.w, d.h) * (inBalloon ? .042f : .075f));
    wide = Math.min(d.w, d.h) * (inBalloon ? .42f : .7f);
    thick = Math.max(2, Math.min(d.w, d.h) * .0042f);
    float[] mid = s.at(s.getWidth() / 2f, s.getHeight() * .4f);
    x = Math.max(d.w * .2f, Math.min(d.w * .8f, mid[0]));
    y = Math.max(d.h * .15f, Math.min(d.h * .8f, mid[1]));
    tipX = -wide * .2f;
    tipY = wide * .55f;
    say(true);
  }

  /** What was written in this layer, to change it. */
  void again(Work.Layer l) {
    old = l;
    JSONObject o = l.text;
    words = o.optString("s");
    font = o.optString("font", font);
    x = (float) o.optDouble("x", d.w / 2f);
    y = (float) o.optDouble("y", d.h / 2f);
    wide = (float) o.optDouble("w", d.w / 2f);
    size = (float) o.optDouble("size", 40);
    turn = (float) o.optDouble("turn", 0);
    lines = (float) o.optDouble("lines", 1);
    tipX = (float) o.optDouble("tx", 0);
    tipY = (float) o.optDouble("ty", 0);
    edge = (float) o.optDouble("edge", 0);
    thick = (float) o.optDouble("thick", 3);
    align = o.optInt("align", 1);
    ink = o.optInt("ink", ink);
    paper = o.optInt("paper", paper);
    border = o.optInt("border", border);
    edgeInk = o.optInt("edgeInk", edgeInk);
    balloon = Math.max(0, Math.min(BALLOONS.length - 1, o.optInt("balloon")));
    capitals = o.optBoolean("capitals");
    tail = o.optBoolean("tail", true);
    was = l.on;
    l.on = false;
    s.all();
    begin();
  }

  private JSONObject write() throws JSONException {
    return new JSONObject().put("s", words).put("font", font).put("x", (double) x).put("y", (double) y).put("w", (double) wide).put("size", (double) size).put("turn", (double) turn).put("lines", (double) lines).put("tx", (double) tipX).put("ty", (double) tipY).put("edge", (double) edge).put("thick", (double) thick).put("align", align).put("ink", ink).put("paper", paper).put("border", border).put("edgeInk", edgeInk).put("balloon", balloon).put("capitals", capitals).put("tail", tail);
  }

  private void say(boolean first) {
    Kit.Sheet q = k.sheet(balloon == NONE ? T.s("Text") : T.s("Balloon"));
    EditText e = k.field(T.s("Write here"), words, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 600);
    e.setSingleLine(false);
    e.setMinLines(3);
    e.setMaxLines(6);
    e.setGravity(Gravity.TOP);
    k.put(q.body, e);
    boolean[] ok = {false};
    q.go(T.s("Done"), "check", Kit.MAIN, () -> {
      ok[0] = true;
      String t = e.getText().toString().trim();
      if (t.isEmpty()) {
        if (!first) k.toast(T.s("Without words there is no text."));
        return;
      }
      words = t;
      if (first) begin();
      else fresh();
    });
    q.show();
    k.keyboard(e);
  }

  private void begin() {
    a.mode(this);
    build();
    fresh();
  }

  private static Typeface face(Context c, String name) {
    Typeface t = faces.get(name);
    if (t != null) return t;
    try {
      File f = new File(new File(c.getFilesDir(), "letras"), name);
      t = name.indexOf('/') < 0 && f.isFile() ? Typeface.createFromFile(f) : Typeface.createFromAsset(c.getAssets(), name);
    } catch (RuntimeException gone) {
      t = Typeface.DEFAULT_BOLD;
    }
    faces.put(name, t);
    return t;
  }

  static List<String[]> fonts(Context c) {
    List<String[]> all = new ArrayList<>(Arrays.asList(FONTS));
    File[] mine = new File(c.getFilesDir(), "letras").listFiles();
    if (mine != null) {
      Arrays.sort(mine);
      for (File f : mine) all.add(new String[] {f.getName().replaceAll("[.][a-zA-Z]+$", ""), f.getName()});
    }
    return all;
  }

  // ---- How it looks -----------------------------------------------------------------------------------

  /** Measures it again: something about it changed. */
  private void fresh() {
    p.setTypeface(face(a, font));
    p.setTextSize(size);
    p.setColor(ink);
    String t = capitals ? words.toUpperCase(T.locale) : words;
    Layout.Alignment[] how = {Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_CENTER, Layout.Alignment.ALIGN_OPPOSITE};
    text = new StaticLayout(t, p, Math.max(8, Math.round(wide)), how[align], lines, 0, false);
    float least = Float.MAX_VALUE, most = 0;
    for (int i = 0; i < text.getLineCount(); i++) {
      least = Math.min(least, text.getLineLeft(i));
      most = Math.max(most, text.getLineRight(i));
    }
    tw = Math.max(size * .5f, most - least);
    th = text.getHeight();
    float pad = size * .62f;
    if (balloon == NONE) {
      halfW = wide / 2;
      halfH = th / 2;
    } else if (balloon == ROUND || balloon == CAPTION) {
      halfW = tw / 2 + pad;
      halfH = th / 2 + pad * .8f;
    } else {
      halfW = tw / 2 * 1.22f + pad * .8f;
      halfH = th / 2 * 1.34f + pad * .7f;
      if (balloon == SHOUT) {
        halfW *= 1.12f;
        halfH *= 1.16f;
      }
    }
    shape = balloon == NONE ? null : outline();
    s.invalidate();
  }

  private Path outline() {
    Path o = new Path();
    RectF r = new RectF(-halfW, -halfH, halfW, halfH);
    float near = Math.min(halfW, halfH);
    if (balloon == SPEECH || balloon == WHISPER) o.addOval(r, Path.Direction.CW);
    else if (balloon == ROUND) o.addRoundRect(r, near * .55f, near * .55f, Path.Direction.CW);
    else if (balloon == CAPTION) o.addRect(r, Path.Direction.CW);
    else if (balloon == SHOUT) {
      int n = 22;
      long seed = 41;
      for (int i = 0; i < n * 2; i++) {
        seed = seed * 1103515245 + 12345 & 0x7fffffff;
        double t = Math.PI * i / n - Math.PI / 2;
        float far = i % 2 == 0 ? 1.16f + (seed >> 8) % 100 / 420f : .98f, px = (float) Math.cos(t) * halfW * far, py = (float) Math.sin(t) * halfH * far;
        if (i == 0) o.moveTo(px, py);
        else o.lineTo(px, py);
      }
      o.close();
    } else {
      // A cloud: puffs all around, joined.
      o.addOval(r, Path.Direction.CW);
      int n = Math.max(9, Math.round((float) (Math.PI * (halfW + halfH)) / (near * .62f)));
      for (int i = 0; i < n; i++) {
        double t = 2 * Math.PI * i / n;
        float px = (float) Math.cos(t) * halfW * .96f, py = (float) Math.sin(t) * halfH * .96f, u = near * (.30f + .05f * (i % 3));
        Path puff = new Path();
        puff.addCircle(px, py, u, Path.Direction.CW);
        o.op(puff, Path.Op.UNION);
      }
    }
    if (!tail || balloon == CAPTION) return o;
    float far = (float) Math.hypot(tipX, tipY);
    if (far < near * .5f) return o;
    float ux = tipX / far, uy = tipY / far;
    if (balloon == THOUGHT) {
      // Smaller and smaller, until the head of who thinks.
      float edge = (float) (1 / Math.sqrt(ux * ux / (halfW * halfW) + uy * uy / (halfH * halfH))) * 1.2f;
      for (int i = 0; i < 3; i++) {
        float t = edge + (far - edge) * (i + .6f) / 3, u = near * (.19f - .05f * i);
        if (far <= edge) break;
        Path c = new Path();
        c.addOval(new RectF(ux * t - u * 1.15f, uy * t - u, ux * t + u * 1.15f, uy * t + u), Path.Direction.CW);
        o.addPath(c);
      }
      return o;
    }
    float w = near * (balloon == SHOUT ? .34f : .26f), bend = near * .22f;
    Path t = new Path();
    t.moveTo(-uy * w, ux * w);
    t.quadTo(ux * far * .55f - uy * (w * .55f + bend), uy * far * .55f + ux * (w * .55f + bend), tipX, tipY);
    t.quadTo(ux * far * .55f + uy * (w * .35f - bend), uy * far * .55f - ux * (w * .35f - bend), uy * w, -ux * w);
    t.close();
    o.op(t, Path.Op.UNION);
    return o;
  }

  /** On a canvas where one point is one of the drawing. */
  private void paint(Canvas c) {
    if (text == null) return;
    c.save();
    c.translate(x, y);
    c.rotate(turn);
    if (shape != null) {
      q.setStyle(Paint.Style.FILL);
      q.setColor(paper);
      c.drawPath(shape, q);
      if (thick > 0) {
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeJoin(balloon == SHOUT ? Paint.Join.MITER : Paint.Join.ROUND);
        q.setStrokeWidth(thick);
        q.setColor(border);
        q.setPathEffect(balloon == WHISPER ? new DashPathEffect(new float[] {thick * 3.4f, thick * 2.6f}, 0) : null);
        c.drawPath(shape, q);
        q.setPathEffect(null);
      }
    }
    c.translate(-text.getWidth() / 2f, -th / 2);
    if (edge > 0) {
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeJoin(Paint.Join.ROUND);
      p.setStrokeWidth(edge * size * .01f);
      p.setColor(edgeInk);
      text.draw(c);
      p.setStyle(Paint.Style.FILL);
    }
    p.setColor(ink);
    text.draw(c);
    c.restore();
  }

  // ---- The finger ------------------------------------------------------------------------------------------

  /** Larger, wider, turned, and the tip of the tail; around the middle, before it is turned. */
  private float[] knobs() {
    float up = s.dp(34) / s.zoom;
    return new float[] {halfW, halfH, halfW, 0, 0, -halfH - up, tipX, tipY};
  }

  private boolean pointed() {
    return balloon != NONE && balloon != CAPTION && tail;
  }

  private int held = -1;
  private float x0, y0, sizeWas, wideWas, turnWas, xWas, yWas;

  private float[] inside(float px, float py) {
    float[] v = {px - x, py - y};
    Matrix m = new Matrix();
    m.setRotate(-turn);
    m.mapPoints(v);
    return v;
  }

  public void down(float px, float py) {
    float[] v = inside(px, py), n = knobs();
    held = -1;
    float best = s.dp(KNOB) / s.zoom;
    for (int i = 0; i < 4; i++) {
      if (i == 3 && !pointed()) continue;
      float f = (float) Math.hypot(v[0] - n[2 * i], v[1] - n[2 * i + 1]);
      if (f < best) {
        best = f;
        held = i;
      }
    }
    x0 = px;
    y0 = py;
    sizeWas = size;
    wideWas = wide;
    turnWas = turn;
    xWas = x;
    yWas = y;
  }

  public void move(float px, float py) {
    float[] v = inside(px, py);
    if (held == 0) {
      float f = (float) (Math.hypot(px - x, py - y) / Math.max(1, Math.hypot(x0 - x, y0 - y)));
      f = Math.max(6 / sizeWas, Math.min(d.h * .8f / sizeWas, f));
      size = sizeWas * f;
      wide = wideWas * f;
    } else if (held == 1) wide = Math.max(size, Math.min(d.w * 2, wideWas + (v[0] - inside(x0, y0)[0]) * 2));
    else if (held == 2) {
      float t = (float) Math.toDegrees(Math.atan2(py - y, px - x)) + 90, near = Math.round(t / 15) * 15;
      turn = Math.abs(t - near) < 3 ? near : t;
    } else if (held == 3) {
      tipX = v[0];
      tipY = v[1];
    } else {
      x = xWas + px - x0;
      y = yWas + py - y0;
      s.invalidate();
      return;
    }
    fresh();
  }

  public void up(float px, float py) {
    // A tap on the words opens them.
    if (held < 0 && Math.hypot(px - x0, py - y0) * s.zoom < s.dp(6)) {
      float[] v = inside(px, py);
      if (Math.abs(v[0]) < halfW && Math.abs(v[1]) < halfH) say(false);
    }
    held = -1;
  }

  public void cancel() {
    if (held < 0) {
      x = xWas;
      y = yWas;
    }
    held = -1;
    s.invalidate();
  }

  public void draw(Canvas c) {
    if (done || text == null) return;
    c.save();
    c.concat(s.to);
    paint(c);
    c.restore();
    float[] n = knobs();
    Matrix m = new Matrix();
    m.setRotate(turn);
    m.postTranslate(x, y);
    m.postConcat(s.to);
    float[] b = {-halfW, -halfH, halfW, -halfH, halfW, halfH, -halfW, halfH, 0, -halfH};
    m.mapPoints(b);
    m.mapPoints(n);
    q.setStyle(Paint.Style.STROKE);
    q.setStrokeWidth(s.dp(1.4f));
    q.setColor(0xccffa06a);
    for (int i = 0; i < 4; i++) c.drawLine(b[2 * i], b[2 * i + 1], b[(2 * i + 2) % 8], b[(2 * i + 3) % 8], q);
    c.drawLine(b[8], b[9], n[4], n[5], q);
    q.setStyle(Paint.Style.FILL);
    for (int i = 0; i < 4; i++) {
      if (i == 3 && !pointed()) continue;
      float r = s.dp(i == 1 ? 7 : 9);
      q.setColor(0x55000000);
      c.drawCircle(n[2 * i], n[2 * i + 1] + s.dp(1), r + s.dp(1), q);
      q.setColor(0xffffffff);
      c.drawCircle(n[2 * i], n[2 * i + 1], r, q);
      q.setColor(i == 2 ? 0xff58c98a : i == 3 ? 0xff58a6ff : 0xffff8a4c);
      c.drawCircle(n[2 * i], n[2 * i + 1], r - s.dp(2.4f), q);
    }
  }

  // ---- The card -------------------------------------------------------------------------------------------------

  private void build() {
    if (bar != null) a.over.removeView(bar);
    bar = k.pad(k.col(), 12, 9, 12, 10);
    bar.setBackground(Ink.box(k.density, 0xfd151e2a, 18, 0xff2c3a4d));
    bar.setClickable(true);
    LinearLayout r = k.row();
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    h.addView(k.tabs(new String[] {T.s("Font"), T.s("Balloon"), T.s("Colors"), T.s("Settings")}, null, page, n -> {
      page = n;
      build();
    }));
    k.add(r, h, 0, -2, 1);
    k.gap(r, 6);
    k.add(r, k.button(T.s("Write"), "edit", Kit.GHOST, () -> say(false)), -2, 42);
    k.put(bar, r);
    k.gap(bar, 8);
    if (page == 0) letters();
    else if (page == 1) balloons();
    else if (page == 2) colors();
    else more();
    k.gap(bar, 9);
    LinearLayout b = k.row();
    k.add(b, k.button(T.s("Cancel"), Kit.SECOND, () -> end(false)), 0, 46, 1);
    k.gap(b, 10);
    k.add(b, k.button(T.s("Done"), Kit.MAIN, () -> end(true)), 0, 46, 1.6f);
    k.put(bar, b);
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.min(k.dp(560), a.over.getWidth() - k.dp(16)), -2, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    lp.bottomMargin = k.dp(10);
    a.over.addView(bar, lp);
  }

  private LinearLayout strip() {
    HorizontalScrollView h = new HorizontalScrollView(a);
    h.setHorizontalScrollBarEnabled(false);
    LinearLayout r = k.row();
    h.addView(r);
    k.put(bar, h);
    return r;
  }

  private void letters() {
    LinearLayout r = strip();
    for (String[] f : fonts(a)) {
      boolean on = f[1].equals(font);
      TextView t = k.text(f[0], 17, on ? Ink.WARM : Ink.TEXT);
      t.setTypeface(face(a, f[1]));
      t.setGravity(Gravity.CENTER);
      k.pad(t, 14, 6);
      t.setBackground(Ink.touch(k.density, on ? 0x22ffa06a : 0xff1b2736, 11, on ? 0x99ffa06a : 0));
      k.act(t, () -> {
        font = f[1];
        build();
        fresh();
      });
      k.add(r, t, -2, 46);
      k.gap(r, 7);
    }
    k.add(r, k.button(T.s("Import another"), "plus", Kit.SECOND, () -> {
      a.back = u -> bring(u);
      a.ask("*/*", Atelier.FONT);
    }), -2, 46);
    k.gap(bar, 8);
    LinearLayout l = k.row();
    k.add(l, k.tabs(new String[] {T.s("Left"), T.s("Center"), T.s("Right")}, null, align, n -> {
      align = n;
      build();
      fresh();
    }), -2, -2);
    k.push(l);
    k.add(l, k.chip(T.s("CAPITALS"), capitals, () -> {
      capitals = !capitals;
      build();
      fresh();
    }), -2, 40);
    k.put(bar, l);
  }

  /** A font of his own, from the tablet. */
  private void bring(android.net.Uri u) {
    try {
      File folder = new File(a.getFilesDir(), "letras");
      folder.mkdirs();
      String name = u.getLastPathSegment() == null ? T.s("Font") : u.getLastPathSegment();
      name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf(':')) + 1).replaceAll("[^a-zA-Z0-9 À-ÿ._-]", "");
      android.database.Cursor q = null;
      try {
        q = a.getContentResolver().query(u, new String[] {android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null);
        if (q != null && q.moveToFirst() && q.getString(0) != null) name = q.getString(0).replaceAll("[^a-zA-Z0-9 À-ÿ._-]", "");
      } catch (RuntimeException unnamed) {
        // The name of the address will do.
      } finally {
        if (q != null) q.close();
      }
      if (!name.toLowerCase(Locale.US).matches(".*[.](ttf|otf)")) name += ".ttf";
      File to = new File(folder, name), t = new File(folder, "nova.tmp");
      byte[] head = new byte[4];
      try (InputStream in = a.getContentResolver().openInputStream(u);
          FileOutputStream o = new FileOutputStream(t)) {
        Work.copy(in, o, 12L * Work.M);
      }
      try (FileInputStream in = new FileInputStream(t)) {
        Work.ok(in.read(head) == 4);
      }
      String sign = new String(head, "ISO-8859-1");
      boolean ok = sign.equals("OTTO") || sign.equals("true") || head[0] == 0 && head[1] == 1 && head[2] == 0 && head[3] == 0;
      if (!ok || !t.renameTo(to)) {
        t.delete();
        k.toast(T.s("This file is not a .ttf or .otf font."));
        return;
      }
      font = name;
      build();
      fresh();
    } catch (IOException | RuntimeException e) {
      k.toast(T.s("Could not import this font."));
    }
  }

  private void balloons() {
    LinearLayout r = strip();
    for (int i = 0; i < BALLOONS.length; i++) {
      int n = i;
      k.add(r, k.chip(BALLOONS[i], balloon == i, () -> {
        balloon = n;
        build();
        fresh();
      }), -2, 42);
      k.gap(r, 7);
    }
    if (balloon != NONE && balloon != CAPTION) k.setting(bar, null, T.s("With a tail"), T.s("Pull the blue dot to whoever is speaking."), k.flip(T.s("With a tail"), tail, yes -> {
      tail = yes;
      fresh();
    }));
    if (balloon != NONE) dial(T.s("Outline"), 0, 30, Math.round(thick / Math.max(.3f, d.scale())), n -> thick = n * Math.max(.3f, d.scale()));
  }

  private interface Num {
    void is(int n);
  }

  private void dial(String name, int least, int most, int now, Num x) {
    LinearLayout r = k.row();
    k.add(r, k.one(k.text(name, 13, Ink.TEXT)), 112, -2);
    TextView v = k.text("" + now, 13, Ink.MUTED);
    v.setGravity(Gravity.RIGHT);
    k.add(r, k.slider(name, least, most, now, (n, up) -> {
      v.setText("" + n);
      x.is(n);
      fresh();
    }), 0, 40, 1);
    k.add(r, v, 40, -2);
    k.put(bar, r);
  }

  private void colors() {
    LinearLayout r = k.row();
    swatch(r, T.s("Text~2"), ink, c -> ink = c);
    if (edge > 0) swatch(r, T.s("Border"), edgeInk, c -> edgeInk = c);
    if (balloon != NONE) {
      swatch(r, T.s("Balloon"), paper, c -> paper = c);
      swatch(r, T.s("Outline"), border, c -> border = c);
    }
    k.put(bar, r);
    k.gap(bar, 6);
    k.put(bar, k.text(T.s("Touch one of them to give it the color in your hand. Choose the color in the circle up there."), 12, Ink.DIM));
  }

  private void swatch(LinearLayout r, String name, int now, Num x) {
    LinearLayout l = k.pad(k.col(), 4, 6);
    l.setGravity(Gravity.CENTER);
    l.setBackground(Ink.touch(k.density, 0x00101010, 11, 0));
    View v = new View(a);
    v.setBackground(Ink.box(k.density, now, 19, 0x88ffffff));
    k.add(l, v, 38, 38);
    k.gap(l, 5);
    k.add(l, k.text(name, 12, Ink.MUTED), -2, -2);
    l.setContentDescription(T.s("Color: {0}", name));
    k.act(l, () -> {
      x.is(a.color);
      build();
      fresh();
    });
    k.add(r, l, 0, -2, 1);
  }

  private void more() {
    dial(T.s("Size"), 6, Math.max(60, d.h / 3), Math.round(size), n -> size = n);
    dial(T.s("Line spacing"), 60, 220, Math.round(lines * 100), n -> lines = n / 100f);
    dial(T.s("Letter border"), 0, 40, Math.round(edge), n -> edge = n);
  }

  // ---- The end --------------------------------------------------------------------------------------------------------

  private void end(boolean commit) {
    if (done) return;
    done = true;
    if (bar != null) a.over.removeView(bar);
    if (s.mode == this) a.mode(null);
    if (old != null) old.on = was;
    if (!commit || words.isEmpty()) {
      s.all();
      return;
    }
    if (old == null && d.full()) {
      k.toast(T.s("This canvas has reached its limit of {0} layers. Merge some.", d.most()));
      return;
    }
    d.begin();
    Bitmap b = null;
    try {
      b = Bitmap.createBitmap(d.w, d.h, Bitmap.Config.ARGB_8888);
      paint(new Canvas(b));
      String first = words.replace('\n', ' ').trim();
      if (old != null) d.at = d.layers.indexOf(old);
      Work.Layer l = d.add(first.length() > 24 ? first.substring(0, 23).trim() + "…" : first);
      Engine.put(d.doc, l.id, b, 0, 0);
      l.mark();
      l.text = write();
      if (old != null) {
        l.mode = old.mode;
        l.opacity = old.opacity;
        l.group = old.group;
        l.clip = old.clip;
        l.on = was;
        l.stay = old.stay;
        d.remove(old);
        d.at = d.layers.indexOf(l);
      }
    } catch (JSONException never) {
      // Plain numbers.
    } catch (OutOfMemoryError e) {
      k.toast(T.s("Not enough memory for another layer."));
    } finally {
      if (b != null) b.recycle();
    }
    d.end();
    s.all();
    a.did();
  }

  public void close() {
    end(true);
  }
}
