package os.cloudpanels.play;

import android.content.Intent;
import android.graphics.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;
import os.cloudpanels.reader.Oracle;

/** The controller of one game, made by the AI: what it is, the wait, what came, and what he wants different. */
final class Maker {
  private final Stage s;
  private final Kit k;
  /** The page of the menu, again; out of it, to the game; and to where he says where his thumbs are, and then to the game. */
  private final Runnable page, play, hands;
  /** What it is called, as he wrote it now. */
  private String name;

  Maker(Stage s, Runnable page, Runnable play, Runnable hands) {
    this.s = s;
    this.page = page;
    this.play = play;
    this.hands = hands;
    k = s.k;
    name = s.title;
  }

  // ---- Before ------------------------------------------------------------------------------------------------------

  /** What it does and what it costs, and only then the button. */
  void open() {
    if (s.made != null) {
      // It came while he was doing something else.
      came(s.made, false);
      return;
    }
    Kit.Sheet a = k.sheet(T.s("A controller for this game")).wide(600);
    k.add(a.body, new Film(s, Film.AIR, k.dp(16)), Kit.FILL, k.land() ? 170 : 270);
    k.gap(a.body, 12);
    a.say(T.s("The AI finds out which game this is and makes buttons that show what each one does: to jump, to hit, to talk. The one you use the most is large, right under your thumb, and the others are around it."));
    if (!Oracle.on(s)) {
      a.say(T.s("It needs internet and your AI key, with credit."));
      a.go(T.s("Connect the AI"), "assistant", Kit.MAIN, () -> s.startActivity(new Intent().setClassName(s, "os.cloudpanels.reader.Home").putExtra("destino", "ia")));
      a.go(T.s("Not now"), null, Kit.SECOND, () -> {});
      a.show();
      return;
    }
    k.gap(a.body, 4);
    k.put(a.body, k.text(T.s("Name of the game"), 13.5f, Ink.MUTED));
    k.gap(a.body, 5);
    EditText n = k.field(T.s("Name of the game"), name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, 80);
    n.setContentDescription(T.s("Name of the game"));
    k.put(a.body, n);
    k.gap(a.body, 12);
    EditText w = wish(a, T.s("Do you want something in it? You can leave it empty."));
    a.stay(T.s("Create the controller"), "assistant", Kit.MAIN, () -> {
      String t = n.getText().toString().trim();
      if (!t.isEmpty()) name = t;
      a.close();
      ask(null, w.getText().toString().trim());
    });
    a.say(T.s("Only this name and one picture of the game go to the AI. It takes about half a minute and costs a few US cents of your key."));
    a.show();
  }

  private EditText wish(Kit.Sheet a, String about) {
    k.put(a.body, k.text(about, 13.5f, Ink.MUTED));
    k.gap(a.body, 5);
    EditText w = k.field(T.s("For example: a button to run away"), "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, 400);
    w.setSingleLine(false);
    w.setMaxLines(4);
    w.setContentDescription(about);
    k.put(a.body, w);
    k.gap(a.body, 14);
    return w;
  }

  /** Something in it is not as he wants. */
  void change(Plan now) {
    if (!Oracle.on(s)) {
      open();
      return;
    }
    Kit.Sheet a = k.sheet(T.s("What do you want different?")).wide(560);
    EditText w = wish(a, T.s("Say it in your own words. If you leave it empty, the AI looks at everything again."));
    a.stay(T.s("Ask the AI"), "assistant", Kit.MAIN, () -> {
      a.close();
      ask(now, w.getText().toString().trim());
    });
    a.go(T.s("Cancel"), null, Kit.SECOND, () -> {});
    a.show();
  }

  // ---- The wait -------------------------------------------------------------------------------------------------------

  private void ask(Plan now, String wish) {
    Kit.Sheet a = k.sheet(T.s("Making the controller…")).wide(520);
    LinearLayout r = k.pad(k.row(), 0, 8);
    ProgressBar turn = new ProgressBar(s);
    k.add(r, turn, 40, 40);
    k.gap(r, 16);
    TextView t = k.text(T.s("Looking at the game…"), 16, Ink.TEXT);
    k.add(r, t, 0, -2, 1);
    k.put(a.body, r);
    k.gap(a.body, 8);
    a.say(T.s("You may close this and go on playing: it will be here when it is ready."));
    boolean[] shut = {false};
    a.onClose = () -> shut[0] = true;
    a.show();
    t.postDelayed(() -> t.setText(T.s("Thinking of what there is to do in it…")), 5000);
    t.postDelayed(() -> t.setText(T.s("Choosing the drawing of each button…")), 17000);
    s.asking = true;
    String called = name;
    float[] side = millimetres();
    s.loop.post(() -> {
      Bitmap b = s.shot();
      new Thread("ia") {
        public void run() {
          Plan p = null;
          Throwable bad = null;
          try {
            p = Sage.ask(s.getApplicationContext(), new Sage.Game(s.m, s.six, called, s.known(), b, side[0], side[1], s.walk), now, wish);
          } catch (Throwable e) {
            bad = e;
          }
          Plan got = p;
          String why = bad == null ? null : Sage.trouble(bad);
          s.runOnUiThread(() -> {
            s.asking = false;
            if (s.isFinishing()) return;
            s.made = got;
            if (shut[0]) {
              s.tell(got != null ? T.s("The controller of this game is ready: it is in the menu, in Controller.") : why);
              page.run();
              return;
            }
            a.close();
            if (got != null) came(got, false);
            else failed(why, now, wish);
          });
        }
      }.start();
    });
  }

  /**
   * How large the screen is, the long side first. Not all of them say it right: the Tab 3, and whatever says that it is almost as large
   * and has as many dots, is one of seven inches, and so is one that says something that cannot be.
   */
  private float[] millimetres() {
    android.util.DisplayMetrics d = new android.util.DisplayMetrics();
    s.getWindowManager().getDefaultDisplay().getRealMetrics(d);
    float a = d.widthPixels / d.xdpi * 25.4f, b = d.heightPixels / d.ydpi * 25.4f, wide = Math.max(a, b), high = Math.min(a, b);
    if (android.os.Build.MODEL.startsWith("SM-T21") || Math.max(d.widthPixels, d.heightPixels) == 1024 && Math.min(d.widthPixels, d.heightPixels) == 600 && wide > 145 && wide < 170) return new float[] {154, 90};
    return wide > 90 && wide < 340 && high > 45 && high < 260 && wide / high < 2.6f ? new float[] {wide, high} : new float[] {154, 90};
  }

  private void failed(String why, Plan now, String wish) {
    Kit.Sheet a = k.sheet(T.s("The controller did not come")).wide(520);
    a.say(why);
    a.go(T.s("Try again"), "again", Kit.MAIN, () -> ask(now, wish));
    a.go(T.s("Close"), null, Kit.SECOND, () -> {});
    a.show();
  }

  // ---- What came --------------------------------------------------------------------------------------------------------

  /** How it looks over the game, and what each one does. mine: it is the one in use. */
  void came(Plan p, boolean mine) {
    Kit.Sheet a = k.sheet(p.game.isEmpty() ? s.title : p.game).wide(660);
    Sight v = new Sight(p);
    k.add(a.body, v, Kit.FILL, Kit.WRAP);
    k.gap(a.body, 12);
    // The cross or the stick is a matter of taste, and he sees it there right away.
    k.put(a.body, k.text(T.s("To walk"), 14, Ink.TEXT));
    k.gap(a.body, 7);
    LinearLayout ways = k.put(a.body, k.row());
    TextView[] run = {null};
    walking(ways, p, () -> {
      v.again();
      if (run[0] != null) run[0].setText(pushes(p));
    });
    k.gap(a.body, 12);
    String sure = Plan.sure(p.known);
    if (!sure.isEmpty() && !mine) {
      TextView t = k.text(sure, 14, 0xffffcf7a);
      k.put(a.body, t);
      k.gap(a.body, 10);
    }
    if (!mine) {
      a.go(T.s("Use this controller"), "check", Kit.MAIN, () -> use(p));
      a.go(T.s("Ask for a change"), "edit", Kit.SECOND, () -> change(p));
      a.go(T.s("Leave it"), null, Kit.GHOST, () -> s.made = null);
      k.gap(a.body, 6);
    }
    for (Plan.Deed d : p.deeds) k.put(a.body, line(p, d, d.sign, d.label, d.about, Plan.told(s.m, p.six, d) + (d.stays ? "  ·  " + T.s("stays") : "")));
    if (p.far != 0) {
      Plan.Deed d = new Plan.Deed();
      d.steps.add(p.far);
      View r = line(p, d, "run", p.farther.isEmpty() ? T.s("Run") : p.farther, pushes(p), Plan.told(s.m, p.six, d));
      run[0] = (TextView) r.findViewById(ABOUT);
      k.put(a.body, r);
    }
    if (!p.tip.isEmpty()) {
      k.gap(a.body, 8);
      a.say(p.tip);
    }
    if (mine) a.go(T.s("Ask for a change"), "edit", Kit.MAIN, () -> change(p));
    if (mine && !p.ours) {
      a.go(T.s("Delete this controller"), "trash", Kit.DANGER, () -> k.confirm(T.s("Delete this controller?"), T.s("This game goes back to the buttons with the letters of the console."), T.s("Delete"), () -> {
        s.planned(null);
        page.run();
      }));
    }
    a.show();
  }

  private static final int ABOUT = 71;

  private int walk(Plan p) {
    return Walk.of(s.p, s.id, s.m);
  }

  /** How one runs in it: with the stick, or with one more button. */
  private String pushes(Plan p) {
    return Walk.stick(walk(p)) ? T.s("Push the stick all the way.") : T.s("With the cross, it has a button of its own.");
  }

  /** The three ways, with the one of now lit. then: he chose another. */
  private void walking(LinearLayout l, Plan p, Runnable then) {
    l.removeAllViews();
    int now = walk(p);
    for (int w : new int[] {Walk.CROSS, Walk.STICK, Walk.BOTH}) {
      if (w != Walk.CROSS) k.gap(l, 10);
      boolean both = Walk.both(w), on = both ? Walk.both(now) : now == w;
      int v = both && (on ? Walk.leads(now) : p.analog) ? w | Walk.STICK_FIRST : w;
      k.add(l, new Ways.Tile(s, v, on, p, () -> {
        if (now == v) return;
        Walk.choose(s.p, s.id, v);
        if (s.plan == p) s.arrange();
        walking(l, p, then);
        then.run();
      }), 0, 104, 1);
    }
  }

  private void use(Plan p) {
    s.made = null;
    s.planned(p);
    if (s.p.getBoolean("maos-oferta", false) || Grip.read(s.p, true) != null || Grip.read(s.p, false) != null) {
      play.run();
      return;
    }
    // Only the first time: the hands are his, and nobody else knows where the thumbs fall.
    s.p.edit().putBoolean("maos-oferta", true).commit();
    Kit.Sheet a = k.sheet(T.s("Where do your thumbs rest?")).wide(520);
    a.say(T.s("Hold the tablet the way you play, upright or lying down, and touch where each thumb falls. The buttons go around them. You only do this once."));
    boolean[] goes = {false};
    a.go(T.s("Adjust to my hands"), "touch", Kit.MAIN, () -> {
      goes[0] = true;
      hands.run();
    });
    a.go(T.s("Not now"), null, Kit.SECOND, () -> {});
    a.onClose = () -> {
      if (!goes[0]) play.run();
    };
    a.show();
  }

  private View line(Plan p, Plan.Deed d, String sign, String label, String about, String told) {
    LinearLayout r = k.pad(k.row(), 0, 6);
    k.add(r, new Mark(p, sign, label, d.strength), 46, 46);
    k.gap(r, 13);
    LinearLayout c = k.col();
    k.put(c, k.strong(label.isEmpty() ? told : label, 15.5f, Ink.TEXT));
    if (!about.isEmpty()) {
      k.gap(c, 1);
      k.put(c, k.text(about, 13, Ink.MUTED)).setId(ABOUT);
    }
    k.add(r, c, 0, -2, 1);
    k.gap(r, 10);
    TextView t = k.text(told, 13, 0xffb9c6d4);
    t.setGravity(Gravity.RIGHT);
    t.setMaxWidth(k.dp(150));
    k.add(r, t, -2, -2);
    return r;
  }

  /** One button, only to be looked at. */
  private final class Mark extends View {
    private final Glass g;
    private final String sign, letters;
    private final int strength;

    Mark(Plan p, String sign, String letters, int strength) {
      super(s);
      this.strength = strength;
      g = new Glass(p.color);
      this.sign = sign;
      this.letters = letters.isEmpty() ? "" : letters.substring(0, 1);
      setLayerType(LAYER_TYPE_SOFTWARE, null); // The shadow of a drawing is only made this way.
    }

    protected void onDraw(Canvas c) {
      float w = Math.min(getWidth(), getHeight());
      g.round(c, getWidth() / 2f, getHeight() / 2f, w, sign, letters, "", false, false, k.semi, strength);
    }
  }

  /** The game with the buttons over it, as it will be with the tablet lying down. */
  private final class Sight extends View {
    private final Plan plan;
    private Bitmap game, all;

    /** How high the screen is for how wide it is, lying down. */
    private final float shape = Math.min(s.all.getWidth(), s.all.getHeight()) / (float) Math.max(1, Math.max(s.all.getWidth(), s.all.getHeight()));

    Sight(Plan p) {
      super(s);
      plan = p;
      setContentDescription(T.s("How the buttons look over the game"));
      s.loop.post(() -> {
        Bitmap b = s.shot();
        s.runOnUiThread(() -> {
          game = b;
          all = null;
          invalidate();
        });
      });
    }

    void again() {
      all = null;
      invalidate();
    }

    protected void onMeasure(int w, int h) {
      int x = MeasureSpec.getSize(w);
      setMeasuredDimension(x, Math.round(x * shape));
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      if (w == 0) return;
      if (all == null) {
        try {
          all = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError full) {
          return;
        }
        paint(new Canvas(all), w, h);
      }
      c.drawBitmap(all, 0, 0, null);
    }

    private void paint(Canvas c, int w, int h) {
      Path in = new Path();
      in.addRoundRect(new RectF(0, 0, w, h), k.dp(14), k.dp(14), Path.Direction.CW);
      c.clipPath(in);
      c.drawColor(0xff06090e);
      float aspect = s.facts[2] > .3 ? (float) s.facts[2] : 4 / 3f, gw = Math.min(w, h * aspect), gh = gw / aspect;
      if (game != null) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        c.drawBitmap(game, null, new RectF((w - gw) / 2, (h - gh) / 2, (w + gw) / 2, (h + gh) / 2), p);
      }
      // The screen of the tablet lying down, in points, made as small as this.
      float d = k.density, one = Math.max(s.all.getWidth(), s.all.getHeight()) / d, other = one * shape, u = w / one;
      Layout l = new Layout(s.m, true, plan.six, one, other, 0, new ArrayList<>(), true, plan, s.id, Grip.read(s.p, true), walk(plan));
      new Glass(plan.color).all(c, l, w, h, u, true, k.semi, k.medium);
    }
  }

  // ---- The two styles ------------------------------------------------------------------------------------------------------

  /** One of the two, as it is: with its buttons. */
  static final class Style extends View {
    private final Stage s;
    private final int how;
    private final boolean on;
    private Bitmap b;

    /** how: as in Plan. */
    Style(Stage s, int how, boolean on, Runnable r) {
      super(s);
      this.s = s;
      this.how = how;
      this.on = on;
      setContentDescription(name());
      s.k.act(this, r);
    }

    private String name() {
      return how == Plan.AIR ? T.s("Only the game") : how == Plan.BODY ? T.s("Of CLOUDE OS") : T.s("As it was");
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      if (w == 0) return;
      float u = s.k.density;
      if (b == null || b.getWidth() != w) {
        b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        paint(new Canvas(b), w, h, u);
      }
      c.drawBitmap(b, 0, 0, null);
      if (!on && !isPressed() && !isFocused()) return;
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3 * u);
      p.setColor(Ink.LIME);
      c.drawRoundRect(new RectF(1.5f * u, 1.5f * u, w - 1.5f * u, h - 1.5f * u), 12 * u, 12 * u, p);
    }

    private void paint(Canvas c, int w, int h, float u) {
      Path in = new Path();
      in.addRoundRect(new RectF(0, 0, w, h), 13 * u, 13 * u, Path.Direction.CW);
      c.clipPath(in);
      float y = h * .42f;
      if (how == Plan.ERA) {
        c.drawColor(0xff14100e);
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(w * .5f, h * .4f, w * .62f, Skin.fade(s.m.color, .55f), 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        Bitmap g = Scene.photo(s.getAssets(), s.m);
        if (g != null) {
          float z = Math.min(w * .9f / g.getWidth(), h * .72f / g.getHeight()), gw = g.getWidth() * z, gh = g.getHeight() * z, at = (h - 26 * u) / 2;
          c.drawBitmap(g, null, new RectF((w - gw) / 2, at - gh / 2, (w + gw) / 2, at + gh / 2), p);
        }
      } else if (how == Plan.AIR) {
        File f = Moment.picture(new File(s.folder, "auto.mom"));
        Bitmap g = f.isFile() ? BitmapFactory.decodeFile(f.getPath()) : null;
        c.drawColor(0xff16324a);
        if (g != null) {
          float z = Math.max((float) w / g.getWidth(), (float) h / g.getHeight()), x = (w - g.getWidth() * z) / 2, t = (h - g.getHeight() * z) / 2;
          c.drawBitmap(g, null, new RectF(x, t, w - x, h - t), new Paint(Paint.FILTER_BITMAP_FLAG));
        }
        Glass a = new Glass(s.plan == null ? Plan.PLAIN : s.plan.color);
        float z = h * .56f;
        Ways.paint(c, a, null, s.walk, w * .23f, y, z, 0);
        a.round(c, w * .8f, y + h * .06f, h * .4f, "sword", "", "", true, false, s.k.semi);
        a.round(c, w * .8f - h * .4f, y + h * .13f, h * .28f, "jump", "", "", false, false, s.k.semi);
        a.round(c, w * .8f - h * .27f, y - h * .2f, h * .28f, "magic", "", "", false, false, s.k.semi);
      } else {
        Skin k = Skin.of(s.p.getString("material", "noite"));
        c.save();
        c.translate(-20 * u, -70 * u);
        k.body(c, w + 40 * u, h + 70 * u, new RectF(0, -400 * u, w + 40 * u, -100 * u), u, "", s.k.medium);
        c.restore();
        Ways.paint(c, null, k, s.walk, w * .24f, y, h * .58f, 0);
        k.round(c, w * .7f, y + h * .1f, h * .34f, k.key(Machine.MAME, 1, 4), "B", s.k.semi, false);
        k.round(c, w * .87f, y - h * .04f, h * .34f, k.key(Machine.MAME, 1, 4), "A", s.k.semi, false);
      }
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(0xd8080b10);
      c.drawRect(0, h - 26 * u, w, h, p);
      p.setColor(0xffffffff);
      p.setTypeface(s.k.medium);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTextSize(12.5f * u);
      c.drawText(name(), w / 2f, h - 8.5f * u, p);
    }

    protected void drawableStateChanged() {
      super.drawableStateChanged();
      invalidate();
    }
  }
}
