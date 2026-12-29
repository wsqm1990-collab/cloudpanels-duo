package os.cloudpanels.play;

import android.content.SharedPreferences;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** Where the buttons are felt without any game: one of each kind, of any console, and how much of it he wants. */
public final class Touch {
  private final Kit k;
  private final Skin skin;
  /** Something changed here, for who needs to know of it. */
  private final Runnable told;
  /** Of any console, and with a motor of its own; or of the game that is open. */
  private final boolean own;
  private final Strip strip;
  private final LinearLayout below;
  private Machine m;
  private Feel feel;

  /** feel: of the game that is open. Null: there is none. */
  Touch(Kit k, LinearLayout to, Machine m, Feel feel, Runnable told) {
    this.k = k;
    this.m = m;
    this.told = told;
    own = feel == null;
    this.feel = own ? new Feel(k.a, m) : feel;
    skin = Skin.of(k.a.getSharedPreferences("controles", android.content.Context.MODE_MULTI_PROCESS).getString("material", "noite"));
    strip = k.put(to, new Strip());
    below = k.put(to, k.col());
    fill();
  }

  void close() {
    if (own) feel.close();
  }

  /** On its own, from outside of any game. */
  static void open(Kit k, Machine m) {
    Kit.Sheet s = k.sheet(T.s("Feel of the buttons")).wide(592);
    Touch t = new Touch(k, s.body, m, null, s::fit);
    s.onClose = t::close;
    s.show();
  }

  /** What came with this version, with buttons to press right there. */
  public static void news(Kit k) {
    Kit.Sheet s = k.sheet(T.s("New: buttons you can feel")).wide(592);
    Feel f = new Feel(k.a, Machine.SNES);
    Touch t = new Touch(k, Machine.SNES, f);
    k.put(s.body, t.strip);
    k.gap(s.body, 12);
    s.say(T.s("Try them here. Each one has its own touch: a push when it goes in, another when it comes back, and a small one when the finger is slipping off the edge."));
    s.go(T.s("Choose how it feels"), "touch", Kit.MAIN, () -> open(k, Machine.SNES));
    s.go(T.s("Later"), null, Kit.SECOND, () -> {});
    s.say(T.s("It is in Play, in the three dots, and in the menu of each game, in Controller."));
    s.onClose = f::close;
    s.show();
  }

  /** Only the buttons. */
  private Touch(Kit k, Machine m, Feel feel) {
    this.k = k;
    this.m = m;
    this.feel = feel;
    own = false;
    told = null;
    below = null;
    skin = Skin.of(k.a.getSharedPreferences("controles", android.content.Context.MODE_MULTI_PROCESS).getString("material", "noite"));
    strip = new Strip();
  }

  private static String[] forces() {
    return new String[] {T.s("Off"), T.s("Light~3"), T.s("Medium~2"), T.s("Strong~2")};
  }

  private static String[] clicks() {
    return new String[] {T.s("Off~2"), T.s("Low~2"), T.s("High~2")};
  }

  // ---- What there is to choose ------------------------------------------------------------------------------

  private void fill() {
    below.removeAllViews();
    k.gap(below, 10);
    if (own) {
      LinearLayout r = k.row();
      ImageView before = k.icon("back", T.s("Previous console"), () -> turn(-1)), after = k.icon("next", T.s("Next console"), () -> turn(1));
      k.add(r, before, 46, 46);
      TextView name = k.fit(k.strong(m.title(), 16, Ink.TEXT));
      name.setGravity(Gravity.CENTER);
      k.add(r, name, 0, -2, 1);
      k.add(r, after, 46, 46);
      k.put(below, r);
      k.gap(below, 4);
    }
    k.put(below, k.text(feel.there() ? T.s("Press, hold, let go, and slide off the edge: each one has its own touch.") : T.s("This device has no motor to vibrate with. The light around the button and the click still say that it went down."), 14, Ink.MUTED));
    SharedPreferences p = Feel.prefs(k.a);
    int force = Feel.force(k.a);
    LinearLayout c;
    if (feel.there()) {
      c = Menu.part(k, below, T.s("Vibration"));
      k.put(c, Menu.choices(k, forces(), force, n -> {
        p.edit().putInt("forca", n).commit();
        changed(true);
      }));
      if (force > 0) {
        k.setting(c, null, T.s("When letting go too"), T.s("The button that comes back up is also felt."), k.flip(T.s("When letting go too"), p.getBoolean("soltar", true), yes -> {
          p.edit().putBoolean("soltar", yes).commit();
          changed(false);
        }));
        k.setting(c, null, T.s("The edge of the button"), T.s("A small tap when the finger is slipping off it."), k.flip(T.s("The edge of the button"), p.getBoolean("borda", true), yes -> {
          p.edit().putBoolean("borda", yes).commit();
          changed(false);
        }));
      }
    }
    c = Menu.part(k, below, T.s("Click sound"));
    k.put(c, Menu.choices(k, clicks(), p.getInt("clique", 0), n -> {
      p.edit().putInt("clique", n).commit();
      changed(n > 0);
    }));
    k.gap(c, 10);
    k.put(c, k.text(T.s("On some devices the sound comes a little after the finger."), 13, Ink.MUTED));
    if (!feel.there() || !own && !m.shakes()) return;
    c = Menu.part(k, below, T.s("The game"));
    k.setting(c, null, T.s("The game shakes too"), T.s("In the games that shook the controller: of PlayStation, and some of Game Boy, Game Boy Color and Game Boy Advance."), k.flip(T.s("The game shakes too"), p.getBoolean("jogo", true), yes -> {
      p.edit().putBoolean("jogo", yes).commit();
      changed(false);
      if (!yes) return;
      feel.game(255);
      below.postDelayed(() -> feel.game(0), 550);
    }));
  }

  /** try_: he feels at once what he chose. */
  private void changed(boolean try_) {
    feel.tell();
    fill();
    if (told != null) told.run();
    if (!try_) return;
    // The sound takes a moment to be ready, the first time.
    below.postDelayed(() -> feel.down(Feel.FACE), 220);
    below.postDelayed(() -> feel.up(Feel.FACE, 1000), 420);
  }

  private void turn(int by) {
    Machine[] all = Machine.values();
    m = all[(m.ordinal() + by + all.length) % all.length];
    feel.close();
    feel = new Feel(k.a, m);
    strip.place();
    fill();
  }

  // ---- The buttons --------------------------------------------------------------------------------------------

  /** A piece of the console, with some of its buttons. */
  private final class Strip extends FrameLayout {
    private final Pad pad = new Pad(k, new Pad.Ear() {
      public void held(int bits, int made) {}

      public void act(int what, boolean down) {}
    });
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Bitmap body;

    Strip() {
      super(k.a);
      setWillNotDraw(false);
      pad.trial = true;
      pad.setContentDescription(T.s("Buttons to try"));
      addView(pad, new LayoutParams(-1, -1));
    }

    void place() {
      int w = getWidth(), h = getHeight();
      if (w == 0 || h == 0) return;
      pad.feel = feel;
      pad.set(Layout.trial(m, w / k.density, h / k.density), skin, new RectF(), 1);
    }

    protected void onMeasure(int w, int h) {
      int wide = MeasureSpec.getSize(w);
      super.onMeasure(MeasureSpec.makeMeasureSpec(wide, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.min(k.dp(Layout.TRIAL_HIGH), wide * Layout.TRIAL_HIGH / Layout.TRIAL_WIDE), MeasureSpec.EXACTLY));
    }

    protected void onSizeChanged(int w, int h, int ow, int oh) {
      super.onSizeChanged(w, h, ow, oh);
      if (w == 0 || h == 0) return;
      float u = k.density;
      body = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
      // The feet of the console, with its screws, stay out of it.
      skin.body(new Canvas(body), w, h + 110 * u, new RectF(0, -400 * u, w, -100 * u), u, "", k.medium);
      place();
    }

    protected void onDraw(Canvas c) {
      if (body == null) return;
      r.set(0, 0, getWidth(), getHeight());
      p.setColor(0xff000000);
      p.setShader(new BitmapShader(body, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
      c.drawRoundRect(r, k.dp(16), k.dp(16), p);
    }
  }
}
