package os.cloudpanels.play;

import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Environment;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.Pic;
import os.cloudpanels.cloude.T;

/**
 * What opens when the game stops. Upright, it takes the place of the buttons, and the picture stays in sight; lying down, it comes
 * from the right. The arrows and the first button of a controller work here too.
 */
final class Menu {
  static final int SLOTS = 8;
  private final Stage s;
  private final Kit k;
  private FrameLayout shade;
  private LinearLayout page, side, foot;
  private ScrollView scroll;
  private Runnable now;
  /** To where the way back leads from this page. Null: to the first one. */
  private Runnable before;
  private boolean top, saving = true;

  Menu(Stage s) {
    this.s = s;
    k = s.k;
  }

  boolean on() {
    return shade != null;
  }

  void open() {
    if (on()) return;
    shade = new FrameLayout(s);
    shade.setClickable(true);
    s.all.addView(shade, new FrameLayout.LayoutParams(-1, -1));
    build();
    first();
    shade.setAlpha(0);
    shade.animate().alpha(1).setDuration(140);
  }

  private void build() {
    shade.removeAllViews();
    boolean land = s.all.getWidth() > s.all.getHeight();
    float d = k.density;
    scroll = new ScrollView(s);
    scroll.setVerticalFadingEdgeEnabled(false);
    page = k.pad(k.col(), land ? 20 : 24, 14, land ? 20 : 24, 22);
    scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
    side = k.col();
    side.setBackgroundColor(0xff0c131d);
    side.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    foot = k.pad(k.row(), land ? 20 : 24, 9, land ? 20 : 24, 10);
    foot.setBackgroundColor(0xff131d2a);
    foot.setVisibility(View.GONE);
    side.addView(foot, new LinearLayout.LayoutParams(-1, -2));
    FrameLayout.LayoutParams at;
    if (land) {
      int w = Math.min(k.dp(500), s.all.getWidth() * 58 / 100);
      at = new FrameLayout.LayoutParams(w, -1, Gravity.RIGHT);
      View rest = new View(s);
      rest.setBackgroundColor(0x7a000000);
      k.act(rest, this::play);
      rest.setContentDescription(T.s("Continue"));
      shade.addView(rest, new FrameLayout.LayoutParams(s.all.getWidth() - w, -1, Gravity.LEFT));
    } else {
      at = new FrameLayout.LayoutParams(-1, -1);
      // The game stays in sight, and there is room for the menu.
      above = at.topMargin = (int) Math.min(s.shown.bottom + 50 * d, s.all.getHeight() * .55f);
    }
    shade.addView(side, at);
  }

  /** How much of the game stays in sight above the pages, with the tablet upright. */
  private int above;

  /** This page takes the whole height, and has these at the foot of it, always in sight. */
  private void whole(View... all) {
    FrameLayout.LayoutParams at = (FrameLayout.LayoutParams) side.getLayoutParams();
    at.topMargin = all.length > 0 || at.width > 0 ? 0 : above;
    side.setLayoutParams(at);
    foot.removeAllViews();
    foot.setVisibility(all.length > 0 ? View.VISIBLE : View.GONE);
    for (int i = 0; i < all.length; i++) {
      if (i > 0) k.gap(foot, 10);
      k.add(foot, all[i], 0, 52, i == all.length - 1 && i > 0 ? 1.8f : 1);
    }
  }

  void turned() {
    if (!on()) return;
    build();
    if (now != null) now.run();
  }

  private void close() {
    if (!on()) return;
    s.all.removeView(shade);
    shade = null;
    now = null;
    draft = null;
  }

  private void play() {
    close();
    Kit.whole(s);
    s.play();
  }

  /** Back from where one is: to the first page, and from there to the game. */
  void back() {
    if (top) play();
    else if (before != null) before.run();
    else first();
  }

  /** The page of the controller is the one that is open. */
  private boolean controlling;

  private void show(Runnable r, boolean first) {
    controlling = false;
    before = null;
    now = r;
    top = first;
    page.removeAllViews();
    whole();
    scroll.scrollTo(0, 0);
  }

  // ---- The controller in the hands ----------------------------------------------------------------------------

  boolean key(KeyEvent e) {
    int c = e.getKeyCode();
    boolean down = e.getAction() == KeyEvent.ACTION_DOWN;
    if (c == KeyEvent.KEYCODE_BUTTON_A || c == KeyEvent.KEYCODE_BUTTON_1) {
      View f = s.getCurrentFocus();
      if (!down && f != null && f.isClickable()) f.performClick();
      else if (!down && f == null && top) play(); // Before any arrow, nothing is chosen: it is the first one, to go on.
      return true;
    }
    if (c == KeyEvent.KEYCODE_BUTTON_B || c == KeyEvent.KEYCODE_BUTTON_2 || c == KeyEvent.KEYCODE_ESCAPE) {
      if (down && e.getRepeatCount() == 0) back();
      return true;
    }
    if (c == KeyEvent.KEYCODE_BUTTON_START || c == KeyEvent.KEYCODE_BUTTON_MODE || c == KeyEvent.KEYCODE_BUTTON_10 || c == KeyEvent.KEYCODE_MENU) {
      if (down && e.getRepeatCount() == 0) play();
      return true;
    }
    return false;
  }

  boolean motion(MotionEvent e) {
    return false; // Android turns the sticks into arrows by itself.
  }

  // ---- The first page ---------------------------------------------------------------------------------------------

  private void head(String name) {
    LinearLayout r = k.row();
    k.add(r, k.icon("back", T.s("Back"), this::back), 46, 46);
    k.gap(r, 4);
    k.add(r, k.one(k.title(name, 23)), 0, -2, 1);
    k.put(page, r);
    k.gap(page, 8);
  }

  private void first() {
    show(this::first, true);
    LinearLayout r = k.row();
    LinearLayout copy = k.col();
    k.put(copy, k.one(k.title(s.title, 22)));
    k.gap(copy, 2);
    k.put(copy, k.text(s.m.title(), 13, Ink.MUTED));
    k.add(r, copy, 0, -2, 1);
    k.put(page, r);
    k.gap(page, 14);
    r = k.row();
    TextView go = k.middle(T.s("Continue"), "play", Kit.MAIN, this::play);
    k.add(r, go, 0, 56, 1.5f);
    k.gap(r, 12);
    k.add(r, k.button(T.s("Leave the game"), Kit.SECOND, s::off), 0, 56, 1);
    k.put(page, r);
    k.gap(page, 14);
    String[] icons = {"save", "load", "screen", "pad", "fast", "camera", "again", "info"};
    String[] names = {T.s("Save"), T.s("Load~2"), T.s("Picture"), T.s("Controller"), T.s("Speed"), T.s("Photo"), T.s("Start over"), T.s("Help")};
    Runnable[] what = {() -> slots(true), () -> slots(false), this::picture, this::controller, this::speed, this::photo, this::over, this::help};
    for (int row = 0; row < 2; row++) {
      LinearLayout l = k.row();
      for (int i = 0; i < 4; i++) {
        int n = row * 4 + i;
        if (i > 0) k.gap(l, 10);
        View t = tile(icons[n], names[n], what[n]);
        if (n == 3 && !s.p.getBoolean("deslize-visto", false)) t = fresh(t);
        k.add(l, t, 0, 92, 1);
      }
      k.put(page, l);
      k.gap(page, 10);
    }
    go.requestFocus();
  }

  /** Something in there is new, and he did not go there yet. */
  private View fresh(View v) {
    FrameLayout f = new FrameLayout(s);
    f.addView(v, new FrameLayout.LayoutParams(-1, -1));
    TextView t = k.strong(T.s("NEW"), 10.5f, Ink.ONLIME);
    k.pad(t, 6, 1);
    t.setBackground(Ink.box(k.density, Ink.LIME, 7, 0));
    FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
    at.topMargin = at.rightMargin = k.dp(7);
    f.addView(t, at);
    return f;
  }

  private View tile(String icon, String name, Runnable r) {
    LinearLayout l = k.col();
    l.setGravity(Gravity.CENTER);
    l.setBackground(Ink.touch(k.density, Ink.RAISED, 14, 0));
    ImageView i = new ImageView(s);
    i.setImageDrawable(k.glyph(icon, 26, 0xffd5dfea));
    k.add(l, i, 28, 28);
    k.gap(l, 8);
    TextView t = k.fit(k.text(name, 13, 0xffd5dfea));
    t.setGravity(Gravity.CENTER);
    k.pad(t, 4, 0);
    k.add(l, t, -1, -2);
    l.setContentDescription(name);
    k.act(l, r);
    return l;
  }

  // ---- The moments --------------------------------------------------------------------------------------------------

  private File slot(int n) {
    return new File(s.folder, n == 0 ? "auto.mom" : n + ".mom");
  }

  private void slots(boolean save) {
    saving = save;
    show(() -> slots(saving), false);
    head(save ? T.s("Save here") : T.s("Go back to"));
    int across = 3, from = save ? 1 : 0;
    LinearLayout l = null;
    int n = 0;
    for (int i = from; i <= SLOTS; i++) {
      if (!save && !slot(i).isFile()) continue;
      if (n % across == 0) {
        if (l != null) k.gap(page, 12);
        k.put(page, l = k.row());
      } else k.gap(l, 12);
      k.add(l, moment(i), 0, -2, 1);
      n++;
    }
    for (; n % across != 0; n++) {
      k.gap(l, 12);
      k.add(l, new Space(s), 0, 1, 1);
    }
    if (n == 0) k.put(page, k.text(T.s("Nothing saved yet. The game also saves itself when you leave."), 14.5f, Ink.MUTED));
  }

  private View moment(int n) {
    File f = slot(n), shot = Moment.picture(f);
    boolean any = f.isFile();
    LinearLayout l = k.pad(k.col(), 6, 6, 6, 9);
    l.setBackground(Ink.touch(k.density, Ink.RAISED, 13, 0xff2c3a4b));
    FrameLayout box = new FrameLayout(s);
    Pic pic = new Pic(s, k.dp(8));
    pic.fy = .5f;
    if (any && shot.isFile()) pic.load(shot, null, 1000);
    box.addView(pic, new FrameLayout.LayoutParams(-1, -1));
    if (!any) {
      ImageView plus = new ImageView(s);
      plus.setImageDrawable(k.glyph("plus", 26, Ink.DIM));
      box.addView(plus, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER));
    }
    k.add(l, box, -1, 104);
    k.gap(l, 7);
    String name = n == 0 ? T.s("When you left") : T.s("Place {0}", n), when = any ? T.when(f.lastModified(), false) : T.s("empty");
    TextView a = k.fit(k.strong(name, 13, Ink.TEXT)), b = k.fit(k.text(when, 12, Ink.MUTED));
    k.pad(a, 4, 0);
    k.pad(b, 4, 0);
    k.put(l, a);
    k.gap(l, 2);
    k.put(l, b);
    l.setContentDescription(name + ", " + when);
    k.act(l, () -> {
      if (!saving) load(f);
      else if (any) k.confirm(T.s("Save over this one?"), T.s("The moment that is in this place goes away."), T.s("Save"), () -> save(f));
      else save(f);
    });
    return l;
  }

  private void save(File f) {
    s.loop.post(() -> {
      byte[] state = s.state();
      Bitmap b = s.shot();
      s.disk.execute(() -> {
        boolean ok = state != null;
        try {
          if (ok) Moment.write(f, s.engine, state, b);
        } catch (IOException full) {
          ok = false;
        }
        boolean good = ok;
        s.runOnUiThread(() -> {
          s.say(good ? T.s("Saved") : T.s("There is no room on the tablet to save the game."));
          if (on() && !top) slots(true);
        });
      });
    });
  }

  private void load(File f) {
    s.disk.execute(() -> {
      byte[] state = Moment.read(f, s.engine);
      if (state == null) {
        s.runOnUiThread(() -> s.say(T.s("This moment could not be opened.")));
        return;
      }
      s.loop.post(() -> {
        boolean ok = Engine.back(state);
        if (ok) {
          Engine.run(1, true);
          Engine.draw();
        }
        s.runOnUiThread(() -> {
          if (!on()) return;
          if (ok) play();
          else s.say(T.s("This moment could not be opened."));
        });
      });
    });
  }

  // ---- The picture -----------------------------------------------------------------------------------------------------

  private LinearLayout part(String name) {
    return part(k, page, name);
  }

  static LinearLayout part(Kit k, LinearLayout page, String name) {
    k.gap(page, 8);
    k.put(page, k.strong(name, 13.5f, Ink.LIME));
    k.gap(page, 8);
    LinearLayout c = k.card();
    k.pad(c, 14, 13);
    return k.put(page, c);
  }

  View choices(String[] names, int on, Kit.Pick pick) {
    return choices(k, names, on, pick);
  }

  /** A few names side by side, all of the same width. */
  static View choices(Kit k, String[] names, int on, Kit.Pick pick) {
    LinearLayout l = k.row();
    k.pad(l, 4, 4);
    l.setBackground(Ink.box(k.density, 0xff0a111b, 11, 0xff2c394b));
    for (int i = 0; i < names.length; i++) {
      int n = i;
      boolean yes = i == on;
      TextView v = k.fit(yes ? k.strong(names[i], 13, Ink.LIME) : k.text(names[i], 13, Ink.MUTED));
      v.setGravity(Gravity.CENTER);
      k.pad(v, 5, 0);
      v.setBackground(Ink.touch(k.density, yes ? Ink.alpha(Ink.LIME, .13f) : 0x00101010, 8, yes ? Ink.alpha(Ink.LIME, .32f) : 0));
      k.act(v, () -> pick.at(n));
      v.setSelected(yes);
      k.add(l, v, 0, 42, 1);
    }
    return l;
  }

  private void picture() {
    show(this::picture, false);
    head(T.s("Picture"));
    LinearLayout c = part(T.s("How it looks"));
    k.put(c, choices(Look.filters(), Look.filter(s.p, s.m, s.scene != null), n -> {
      Look.filter(s.p, s.m, n);
      again();
    }));
    if (s.scene == null) {
      k.gap(c, 12);
      k.put(c, choices(Look.shapes(), s.p.getInt("proporcao", 0), n -> {
        s.p.edit().putInt("proporcao", n).commit();
        again();
      }));
    }
    c = part(T.s("Around the picture"));
    k.setting(c, null, T.s("The console around the game"), T.s("The television or the console, as they were. Turned off, the game takes the whole screen. The button with the four corners does the same."), k.flip(T.s("The console around the game"), s.look != Plan.AIR, yes -> {
      s.whole();
      again();
    }));
    if (s.scene == null) k.setting(c, null, T.s("Light around the picture"), T.s("With the tablet lying down, the sides take the colors of the game."), k.flip(T.s("Light around the picture"), s.p.getBoolean("luz", true), yes -> {
      s.p.edit().putBoolean("luz", yes).commit();
      s.arrange();
    }));
    k.setting(c, null, T.s("Show the speed"), T.s("How fast the game is running on this tablet."), k.flip(T.s("Show the speed"), s.p.getBoolean("medidor", false), yes -> s.p.edit().putBoolean("medidor", yes).commit()));
    c = part(T.s("Position of the tablet"));
    k.put(c, choices(new String[] {T.s("Any"), T.s("Upright"), T.s("Lying down")}, s.p.getInt("girar", 0), n -> {
      s.p.edit().putInt("girar", n).commit();
      s.turned(n);
      picture();
    }));
  }

  /** The page and the game, with what was chosen now. */
  private void again() {
    int at = scroll.getScrollY();
    s.arrange();
    if (now != null) now.run();
    scroll.post(() -> scroll.scrollTo(0, at));
  }

  // ---- The speed -----------------------------------------------------------------------------------------------------------

  private void speed() {
    show(this::speed, false);
    head(T.s("Speed"));
    LinearLayout c = part(T.s("While holding ⏩, or the right trigger"));
    int v = s.p.getInt("pressa", 3);
    k.put(c, choices(new String[] {"2×", "3×", "4×", "6×"}, v == 6 ? 3 : v - 2, n -> {
      s.p.edit().putInt("pressa", n == 3 ? 6 : n + 2).commit();
      speed();
    }));
    c = part(T.s("While holding ⏪, or the left trigger"));
    k.setting(c, null, T.s("Go back in time"), T.s("The last moments of the game are remembered, to undo a mistake. If the game is slow, turn it off. It counts from the next time that the game opens."), k.flip(T.s("Go back in time"), s.p.getBoolean("voltar", true), yes -> s.p.edit().putBoolean("voltar", yes).commit()));
    if (s.m == Machine.SNES) {
      c = part(T.s("If it is slow"));
      k.setting(c, null, T.s("Lighter sound"), T.s("Only for this game, from the next time that it opens. What was saved with one sound does not open with the other."), k.flip(T.s("Lighter sound"), s.engine.equals("snes9xleve"), yes -> s.p.edit().putBoolean("leve-" + s.id, yes).commit()));
    }
    going();
  }

  /** How it went since it opened: what was slow, and why. */
  private void going() {
    if (s.counted < 5) return;
    LinearLayout c = part(T.s("How it is going"));
    k.put(c, k.text(T.s("{0}% of the speed of the console, {1} pictures a second.", (int) Math.min(100, Math.round(100 * s.fast / s.counted)), (int) Math.round(s.seen / s.counted)) + "\n" + Pace.words(s.stuck), 14, Ink.MUTED));
  }

  // ---- The controller ------------------------------------------------------------------------------------------------------

  private void controller() {
    show(this::controller, false);
    controlling = true;
    head(T.s("Controller"));
    if (!s.p.getBoolean("deslize-visto", false)) s.p.edit().putBoolean("deslize-visto", true).apply();
    sliding();
    k.gap(page, 14);
    boolean own = s.plan != null && !s.plan.ours;
    k.put(page, k.button(s.dress != null && !s.dress.empty() ? T.s("Change my controller") : T.s("Make my own controller"), "pad", s.asking || s.made != null ? Kit.SECOND : Kit.MAIN, this::craft));
    k.gap(page, 5);
    k.put(page, k.text(T.s("You choose the drawing, the place and the size of each button."), 13, Ink.MUTED));
    k.gap(page, 11);
    k.put(page, k.button(s.asking ? T.s("Making the controller…") : s.made != null ? T.s("See the new controller") : own ? T.s("Controller of this game") : T.s("Create a controller with AI"), "assistant", s.asking || s.made != null ? Kit.MAIN : Kit.SECOND, () -> {
      if (s.asking) k.toast(T.s("The AI is still thinking. It takes about half a minute."));
      else if (own && s.made == null) maker().came(s.plan, true);
      else maker().open();
    }));
    k.gap(page, 9);
    if (s.scene == null) {
      k.put(page, k.button(T.s("Move and resize the buttons"), "edit", Kit.SECOND, () -> bench(false)));
      k.gap(page, 9);
    }
    k.put(page, k.button(T.s("New combo button"), "plus", Kit.SECOND, () -> {
      if (s.scene == null) bench(true);
      else combo(null);
    }));
    k.gap(page, 9);
    k.put(page, k.button(T.s("Feel of the buttons"), "touch", Kit.SECOND, this::touch));
    LinearLayout c = part(T.s("Style of the controller")), l = k.row();
    for (int how : new int[] {Plan.ERA, Plan.BODY, Plan.AIR}) {
      if (how != Plan.ERA) k.gap(l, 10);
      k.add(l, new Maker.Style(s, how, s.look == how, () -> style(how)), 0, 116, 1);
    }
    k.put(c, l);
    if (s.look == Plan.ERA) {
      k.gap(c, 9);
      k.put(c, k.text(T.s("The buttons are where they were on the real one. To choose the place of each one, make your own controller."), 13.5f, Ink.MUTED));
    }
    if (s.free) floating(c);
    if (s.scene == null) walking();
    else if (!s.combos.isEmpty()) {
      c = part(T.s("Your combo buttons"));
      for (Combo x : s.combos) k.line(c, "edit", x.label(s.m, s.six), T.s("Change or delete"), () -> combo(x));
    }
    if (s.look == Plan.BODY) {
      c = part(T.s("What it is made of"));
      l = null;
      String on = s.p.getString("material", "noite");
      for (int i = 0; i < Skin.ALL.length; i++) {
        if (i % 3 == 0) {
          if (l != null) k.gap(c, 10);
          k.put(c, l = k.row());
        } else k.gap(l, 10);
        Skin skin = Skin.ALL[i];
        k.add(l, new Swatch(skin, skin.id.equals(on)), 0, 84, 1);
      }
    }
    if (s.scene == null || s.m == Machine.MD) c = part(T.s("On the screen"));
    if (s.scene == null) {
      LinearLayout r = k.row();
      k.add(r, k.text(T.s("Strength over the picture"), 14, Ink.TEXT), 0, -2, 1);
      k.add(r, k.slider(T.s("Strength over the picture"), 15, 100, s.strength(), (v, done) -> {
        s.pad.strength(v / 100f);
        if (done) s.p.edit().putInt(s.free ? "forca-livre" : "forca", v).commit();
      }), 0, 46, 1.2f);
      k.put(c, r);
    }
    if (s.m == Machine.MD && !(s.free && s.plan != null)) // The one of this game already says how many it has.
      k.setting(c, null, T.s("Six buttons"), T.s("For the games that use X, Y and Z, such as the fighting ones. A game that knows them says so, and the controller comes with them."), k.flip(T.s("Six buttons"), s.six, yes -> {
        s.six = yes;
        s.p.edit().putBoolean("seis-" + s.id, yes).commit();
        Look.tell(s, s.wishes);
        s.loop.post(() -> Engine.option("picodrive_input1", s.wishes.get("picodrive_input1")));
        s.arrange();
      }));
    c = part(T.s("Bluetooth controller"));
    List<InputDevice> all = Keys.all();
    String who = all.isEmpty() ? T.s("None connected. Pair it in the Bluetooth settings of Android, and press any button of it here.") : all.get(0).getName();
    k.line(c, null, T.s("Teach the buttons"), who, this::teach);
  }

  /** The buttons of always, or one that is held while the thumb slides to the others: only in this game. */
  private void sliding() {
    LinearLayout c = part(T.s("Touch mode"));
    Slide.Kind q = s.kind();
    int many = q.knobs().size();
    if (many < 2) {
      k.put(c, k.text(many == 0 ? T.s("Classic. This game only uses the stick: there is no button to hold.") : T.s("Classic. This game has only one button: there is no other to go with it."), 13.5f, Ink.MUTED));
      return;
    }
    Slide.Kept kept = Slide.load(s.p, s.id, q);
    k.put(c, choices(new String[] {T.s("Classic"), T.s("Slide control")}, s.slide != null ? 1 : 0, n -> {
      if (n == 1 == (s.slide != null)) return;
      if (n == 1 && kept.slide == null) {
        tune();
        return;
      }
      kept.slide.on = n == 1;
      s.slides(kept.slide);
      again();
    }));
    k.gap(c, 9);
    String say = !s.amiss.isEmpty() ? s.amiss : s.slide != null ? s.slide.words(q) : T.s("Each button is one touch, as always. With the slide control, the same thumb holds one button and presses another.");
    k.put(c, k.text(say, 13.5f, s.amiss.isEmpty() ? Ink.MUTED : Ink.WARM));
    if (kept.slide == null) return;
    k.gap(c, 10);
    k.put(c, k.button(T.s("Adjust the slide control"), "edit", Kit.SECOND, this::tune));
  }

  /** What he is choosing for it, until he keeps it. */
  private Slide draft;

  private void tune() {
    show(this::tune, false);
    before = () -> {
      draft = null;
      controller();
    };
    Slide.Kind q = s.kind();
    Slide.Kept kept = Slide.load(s.p, s.id, q);
    if (draft == null) draft = kept.slide != null ? kept.slide.copy() : Slide.first(q, s.title);
    draft.on = true;
    head(T.s("Slide control"));
    if (kept.broken) {
      k.put(page, k.text(kept.why, 13.5f, Ink.WARM));
      k.gap(page, 8);
    }
    new Tuner(s, q, page, draft, kept.slide == null && !kept.broken ? null : () -> k.confirm(T.s("Restore the default of this game?"), T.s("What you chose for the slide control of this game is erased, and it goes back to the classic one. The other games stay as they are."), T.s("Restore"), () -> {
      Slide.forget(s.p, s.id);
      s.arrange();
      before.run();
    }));
    whole(k.fit(k.button(T.s("Cancel"), Kit.SECOND, before)), k.fit(k.button(T.s("Save in this game"), "check", Kit.MAIN, () -> {
      Slide d = draft;
      s.slides(d);
      play();
      if (s.amiss.isEmpty()) s.say(T.s("Slide control on.") + " " + d.words(q));
    })));
  }

  /** Where the console is as it was, a button of his has a place of its own on it: there is nothing to drag. was: the one to change. Null: a new one. */
  private void combo(Combo was) {
    if (was == null && s.combos.size() >= s.scene.rooms.size()) {
      k.toast(T.s("There is no room for another one. Delete one that you do not use."));
      return;
    }
    if (was == null)
      new Mixer(s).choose(c -> {
        if (c == null) return;
        s.combos.add(c);
        kept();
        k.toast(T.s("It is on the controller now."));
      });
    else
      new Mixer(s).edit(was, c -> {
        int at = s.combos.indexOf(was);
        if (at < 0) return;
        if (c == null) s.combos.remove(at);
        else s.combos.set(at, c);
        if (c == null) Layout.forget(s.p, was.id);
        kept();
      });
  }

  private void kept() {
    s.combined();
    again();
  }

  /** The cross, the stick or both: in this game, or in all of them. */
  private void walking() {
    LinearLayout c = part(T.s("To walk")), l = k.row();
    for (int w : new int[] {Walk.CROSS, Walk.STICK, Walk.BOTH}) {
      if (w != Walk.CROSS) k.gap(l, 10);
      boolean both = Walk.both(w), on = both ? Walk.both(s.walk) : s.walk == w;
      int v = both && on && Walk.leads(s.walk) ? w | Walk.STICK_FIRST : w;
      k.add(l, new Ways.Tile(s, v, on, null, () -> walk(v)), 0, 128, 1);
    }
    k.put(c, l);
    if (Walk.both(s.walk)) {
      k.gap(c, 11);
      k.put(c, k.button(T.s("Swap the large one and the small one"), "swap", Kit.SECOND, () -> walk(s.walk ^ Walk.STICK_FIRST)));
    }
    k.gap(c, 4);
    if (s.free && s.walk == Walk.STICK)
      k.setting(c, null, T.s("The stick comes to the finger"), T.s("It appears where the left thumb touches. Turned off, it stays still in its place."), k.flip(T.s("The stick comes to the finger"), s.p.getBoolean("alavanca-vem", false), yes -> {
        s.p.edit().putBoolean("alavanca-vem", yes).commit();
        s.arrange();
      }));
    k.setting(c, null, T.s("Walk like this in all the games"), T.s("Also in the ones that you open from now on."), k.flip(T.s("Walk like this in all the games"), Walk.everywhere(s.p, s.walk), yes -> Walk.everywhere(s.p, yes, s.walk)));
  }

  private void walk(int w) {
    if (s.walk == w) return;
    Walk.choose(s.p, s.id, w);
    again();
  }

  /** How they are felt, with some of them to press right there. */
  private void touch() {
    show(this::touch, false);
    head(T.s("Feel of the buttons"));
    new Touch(k, page, s.m, s.feel, null);
  }

  /** Of the ones that float: where the thumbs are, and their names. */
  private void floating(LinearLayout c) {
    if (s.plan != null && s.plan.ours) {
      k.gap(c, 11);
      k.put(c, k.button(T.s("What each button does"), "info", Kit.SECOND, () -> maker().came(s.plan, true)));
    }
    k.gap(c, 11);
    k.put(c, k.button(T.s("Adjust to my hands"), "touch", Kit.SECOND, () -> hands(() -> {
      open();
      controller();
    })));
    k.gap(c, 5);
    k.put(c, k.text(T.s("You touch where your thumbs rest, and the buttons go around them."), 13, Ink.MUTED));
    if (s.plan != null || s.dress != null && !s.dress.empty()) {
      k.gap(c, 13);
      k.put(c, k.text(T.s("Names on the buttons"), 14, Ink.TEXT));
      k.gap(c, 7);
      k.put(c, choices(new String[] {T.s("Until I learn"), T.s("Always"), T.s("Never")}, s.p.getInt("nomes", 0), n -> {
        s.p.edit().putInt("nomes", n).commit();
        again();
      }));
      k.gap(c, 6);
    }
    k.setting(c, null, T.s("Floating in all the games"), T.s("Also in the ones that you open from now on."), k.flip(T.s("Floating in all the games"), "livre".equals(s.p.getString("estilo", "")), yes -> s.p.edit().putString("estilo", yes ? "livre" : "").commit()));
  }

  private void style(int how) {
    if (s.look == how) return;
    s.looks(how);
    again();
  }

  private Maker maker() {
    return new Maker(s, () -> {
      if (on() && controlling) controller();
    }, this::play, () -> hands(this::play));
  }

  private void hands(Runnable end) {
    close();
    new Grip(s, end).open();
  }

  /** A material, as it is: a corner of the body with two buttons. */
  private final class Swatch extends View {
    private final Skin skin;
    private final boolean on;
    private Bitmap b;

    Swatch(Skin skin, boolean on) {
      super(s);
      this.skin = skin;
      this.on = on;
      setContentDescription(skin.title());
      k.act(this, () -> {
        s.p.edit().putString("material", skin.id).commit();
        again();
      });
    }

    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      if (w == 0) return;
      float u = k.density;
      if (b == null || b.getWidth() != w) {
        b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas o = new Canvas(b);
        Path in = new Path();
        in.addRoundRect(new RectF(0, 0, w, h), 13 * u, 13 * u, Path.Direction.CW);
        o.clipPath(in);
        o.save();
        o.scale(.62f, .62f);
        o.translate(-20 * u, -70 * u);
        skin.body(o, w / .62f + 40 * u, h / .62f + 70 * u, new RectF(0, -400 * u, w / .62f + 40 * u, -100 * u), u, "", k.medium);
        o.restore();
        skin.round(o, w * .3f, h * .4f, 38 * u, skin.key(Machine.MAME, 1, 4), "B", k.semi, false);
        skin.round(o, w * .62f, h * .32f, 38 * u, skin.key(Machine.MAME, 1, 4), "A", k.semi, false);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x8c000000);
        o.drawRect(0, h - 24 * u, w, h, p);
        p.setColor(0xffffffff);
        p.setTypeface(k.medium);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(12 * u);
        o.drawText(skin.title(), w / 2f, h - 8 * u, p);
      }
      c.drawBitmap(b, 0, 0, null);
      if (!on && !isPressed() && !isFocused()) return;
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(3 * u);
      p.setColor(Ink.LIME);
      c.drawRoundRect(new RectF(1.5f * u, 1.5f * u, w - 1.5f * u, h - 1.5f * u), 12 * u, 12 * u, p);
    }

    protected void drawableStateChanged() {
      super.drawableStateChanged();
      invalidate();
    }
  }

  /** Each button of the game gets the drawing that he wants, where he wants it and as large as he wants. */
  private void craft() {
    if (!s.p.getBoolean("montar-visto", false)) {
      // How it is done, before the first one.
      Kit.Sheet a = k.sheet(T.s("Make my own controller"));
      k.add(a.body, new Film(s, Film.CRAFT, k.dp(16)), Kit.FILL, k.land() ? 170 : 290);
      k.gap(a.body, 12);
      a.say(T.s("1.  Tap a button of the game and choose what it does there: a punch, a jump, a sword."));
      a.say(T.s("2.  Drag it to where your thumb wants it. With two fingers, it grows or shrinks."));
      a.say(T.s("3.  It is only for this game, and you can come back here and change it."));
      a.go(T.s("Start"), "check", Kit.MAIN, () -> {
        s.p.edit().putBoolean("montar-visto", true).apply();
        craft();
      });
      a.show();
      return;
    }
    close();
    s.own();
    new Workbench(s, true, () -> {
      open();
      controller();
    }).open();
  }

  /** fresh: to make a new button, straight away. */
  private void bench(boolean fresh) {
    close();
    Workbench b = new Workbench(s, () -> {
      open();
      controller();
    });
    b.open();
    if (fresh) b.make();
  }

  private void teach() {
    new Teacher(s).open();
  }

  // ---- The rest --------------------------------------------------------------------------------------------------------------

  private void photo() {
    s.loop.post(() -> {
      Bitmap b = s.shot();
      if (b == null) return;
      // Each point becomes a square: it would be blurred by whoever shows it larger.
      int n = Math.max(2, Math.min(4, 960 / b.getWidth()));
      float wide = (float) (s.facts[2] * b.getHeight() / b.getWidth());
      Bitmap big = Bitmap.createScaledBitmap(b, Math.round(b.getWidth() * n * (wide > .5f && wide < 2 ? wide : 1)), b.getHeight() * n, false);
      s.disk.execute(() -> {
        File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "CLOUDE OS"), f = new File(dir, T.s("Game") + " " + new java.text.SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(new Date()) + ".png");
        boolean ok = false;
        dir.mkdirs();
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(f))) {
          ok = big.compress(Bitmap.CompressFormat.PNG, 100, out);
        } catch (IOException refused) {
          ok = false;
        }
        boolean good = ok;
        if (good) s.sendBroadcast(new Intent(Intent.ACTION_MEDIA_SCANNER_SCAN_FILE, Uri.fromFile(f)));
        s.runOnUiThread(() -> shown(good, b, f));
      });
    });
  }

  private void shown(boolean good, Bitmap b, File f) {
    if (!on()) return;
    Kit.Sheet t = k.sheet(good ? T.s("Photo kept") : T.s("Photo"));
    Pic pic = new Pic(s, k.dp(10));
    pic.show(b);
    k.add(t.body, pic, -1, 230);
    k.gap(t.body, 6);
    t.say(good ? T.s("It is in the pictures of the tablet, in the CLOUDE OS folder.") : T.s("Android did not let it be kept in the pictures of the tablet."));
    t.go(T.s("Use on the cartridge"), "cart", Kit.MAIN, () -> s.disk.execute(() -> {
      try {
        Moment.picture(new File(Game.root(s), "capas/" + s.id + ".jpg"), b);
        s.runOnUiThread(() -> s.say(T.s("It is on the cartridge now")));
        s.chosen = true;
      } catch (IOException full) {
        s.runOnUiThread(() -> s.say(T.s("There is no room on the tablet to save the game.")));
      }
    }));
    if (good) t.go(T.s("Draw on it"), "edit", Kit.SECOND, () -> {
      try {
        s.startActivity(new Intent(Intent.ACTION_SEND).setClassName(s, "os.cloudpanels.brisa.Gallery").setType("image/png").putExtra(Intent.EXTRA_STREAM, Uri.fromFile(f)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
      } catch (RuntimeException refused) {
        k.toast(T.s("This part is not in the app."));
      }
    });
    t.go(T.s("Close"), null, Kit.SECOND, () -> {});
    t.show();
  }

  private void over() {
    k.confirm(T.s("Start over?"), T.s("The console is turned off and on again. What the cartridge keeps by itself stays, and so do the moments you saved."), T.s("Start over"), () -> {
      s.loop.post(Engine::reset);
      play();
    });
  }

  private void help() {
    show(this::help, false);
    head(T.s("Help"));
    String[][] lines = {
      {"save", T.s("It saves itself"), T.s("When you leave, or when the screen goes dark, the game stays at the same point. Save is for keeping other moments.")},
      {"rewind", T.s("Made a mistake?"), T.s("Hold ⏪ and time goes back. Let go and go on from there.")},
      {"fast", T.s("In a hurry?"), T.s("Hold ⏩ to get through what is slow.")},
      {"rotate", T.s("Turn the tablet"), T.s("Upright, the controller is below the television. Lying down, there is one end of it in each hand.")},
      {"screen", T.s("Only the game"), T.s("The button with the four corners takes away what is around the picture, and the game fills the screen. Another touch, and it all comes back.")},
      {"assistant", T.s("Buttons made for this game"), T.s("In Controller, the AI makes round buttons that show what each one does: to jump, to hit, to talk. They float over the picture, around your thumbs.")},
      {"swap", T.s("Two buttons with one thumb"), T.s("In Controller, Touch mode: with the slide control, hold a button and slide up or to the left, and another one goes down with it. It is on only in the games where you want it.")},
      {"plus", T.s("Several buttons in one"), T.s("In Controller, New combo button makes one that presses others: together, such as L + A, or in sequence.")},
      {"touch", T.s("Buttons you can feel"), T.s("In Controller, Feel of the buttons: how strong the vibration is, the click, and whether the game shakes too.")},
      {"pad", T.s("Your own controller"), T.s("Move, resize and hide the buttons, or use a Bluetooth controller: L2 goes back, R2 goes faster, and Select with Start opens this menu.")}
    };
    LinearLayout c = k.card();
    for (String[] l : lines) k.setting(c, l[0], l[1], l[2], null);
    k.put(page, c);
  }
}
