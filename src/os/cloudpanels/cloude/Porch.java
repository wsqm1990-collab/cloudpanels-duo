package os.cloudpanels.cloude;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.Calendar;
import java.util.concurrent.*;
import os.cloudpanels.notes.Store;
import os.cloudpanels.reader.Health;
import os.cloudpanels.reader.Listen;

/** What there is to see while the tablet is shut: the picture, the hour, and the way in. */
final class Porch extends FrameLayout {
  /** The picture; the code or the pattern; who forgot it; the spare one; and who has nothing left but to wait. */
  private static final int REST = 0, ASK = 1, LOST = 2, SPARE = 3, DAY = 4;

  private static final Executor sums = Executors.newSingleThreadExecutor();

  private final Activity a;
  private final Keep keep;
  private final Runnable in;
  private final Kit k;
  private final Sky sky;
  private final boolean comic;
  private final FrameLayout over;
  private final Handler main = new Handler(Looper.getMainLooper());
  private int page = REST;
  private Hour hour;
  private TextView chip, say;
  private Board board;
  private boolean leaving, sliding, listening;
  /** A comic that is being read aloud: its buttons, that whoever is here may touch without going in. */
  private LinearLayout aloud;
  private final Runnable read = this::aloud;
  private float x0, y0;
  private final BroadcastReceiver ear =
      new BroadcastReceiver() {
        public void onReceive(Context c, Intent i) {
          tick();
        }
      };

  /** in: whoever is here may go in. */
  Porch(Activity a, Keep keep, Runnable in) {
    super(a);
    this.a = a;
    this.keep = keep;
    this.in = in;
    k = new Kit(a);
    int look = Sky.which(a, keep.look());
    comic = look == Sky.GUARD;
    k.accent = comic ? Board.INKED : Ink.LIME;
    sky = new Sky(a, look, Health.calm());
    addView(sky, new LayoutParams(-1, -1));
    over = new FrameLayout(a);
    addView(over, new LayoutParams(-1, -1));
    setFocusable(true);
    setFocusableInTouchMode(true);
    setClickable(true);
    rest();
  }

  protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
    f.addAction(Intent.ACTION_TIME_CHANGED);
    f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    getContext().registerReceiver(ear, f);
    listening = true;
    Listen.hear(read);
    aloud();
  }

  protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    if (listening) getContext().unregisterReceiver(ear);
    listening = false;
    Listen.deaf(read);
    main.removeCallbacksAndMessages(null);
  }

  protected void onConfigurationChanged(Configuration c) {
    super.onConfigurationChanged(c);
    if (!leaving) show(page);
  }

  private void tick() {
    if (hour != null) hour.tick();
    sky.fresh();
    if (page == REST) told();
  }

  /** The screen lit up, or somebody touched it. */
  void woke() {
    if (leaving) return;
    tick();
    sky.woke();
  }

  // ---- The picture and the hour ------------------------------------------------------------------------

  private float unit() {
    return Math.min(k.width() / (k.land() ? 1024f : 600f), k.height() / (k.land() ? 600f : 1024f));
  }

  private void show(int what) {
    if (what == REST) rest();
    else if (what == ASK) ask();
    else if (what == LOST) lost();
    else if (what == SPARE) spare();
    else day();
  }

  private void clean(int what) {
    page = what;
    main.removeCallbacksAndMessages(null);
    over.removeAllViews();
    over.animate().cancel();
    over.setTranslationY(0);
    over.setAlpha(1);
    board = null;
    say = null;
    chip = null;
    aloud = null;
    Bits b = new Bits(k, false);
    b.bright = true;
    LayoutParams at = new LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
    at.setMargins(0, k.dp(4), k.dp(14), 0);
    over.addView(b, at);
  }

  /** Back to the picture. */
  void rest() {
    if (leaving) return;
    clean(REST);
    boolean land = k.land();
    float u = unit();
    LinearLayout c = k.col();
    hour = new Hour(k, (comic ? 122 : 124) * u, comic, true, !land);
    k.add(c, hour, Kit.FILL, Kit.WRAP);
    chip = k.one(k.text("", 14.5f, 0xffffffff));
    chip.setTypeface(k.medium);
    k.pad(chip, 15, 9, 17, 9);
    chip.setBackground(Ink.box(k.density, comic ? 0xd8070b18 : 0x960a122a, comic ? 5 : 20, comic ? 0xffe4263f : 0x38ffffff));
    chip.setCompoundDrawablePadding(k.dp(9));
    if (!comic || land) {
      k.gap(c, Math.round(16 * u));
      LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-2, -2);
      at.gravity = land ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL;
      at.leftMargin = land ? k.dp(6) : 0;
      c.addView(chip, at);
    }
    LayoutParams up = new LayoutParams(land ? k.dp(470 * u) : -1, -2, Gravity.TOP | Gravity.LEFT);
    up.setMargins(land ? k.dp(44 * u) : 0, k.dp((comic ? land ? 34 : 16 : land ? 52 : 74) * u), 0, 0);
    over.addView(c, up);

    LinearLayout foot = k.col();
    foot.setGravity(Gravity.CENTER_HORIZONTAL);
    aloud = k.pad(k.row(), 16, 7, 6, 7);
    aloud.setBackground(Ink.box(k.density, comic ? 0xe6070b18 : 0xb80a122a, comic ? 6 : 22, comic ? 0xffe4263f : 0x38ffffff));
    k.add(foot, aloud, Math.min(k.width() - 48, 430), Kit.WRAP);
    k.gap(foot, 18);
    aloud();
    if (comic && !land) {
      foot.addView(chip, new LinearLayout.LayoutParams(-2, -2));
      k.gap(foot, 16);
    }
    k.add(foot, new Arrows(), 60, 34);
    k.gap(foot, 7);
    TextView hint = k.text(T.s("Slide to open"), 16, 0xffffffff);
    hint.setTypeface(k.medium);
    hint.setShadowLayer(k.dp(4), 0, k.dp(1), 0xaa000000);
    k.add(foot, hint, Kit.WRAP, Kit.WRAP);
    LayoutParams down = new LayoutParams(-1, -2, Gravity.BOTTOM);
    down.bottomMargin = k.dp(land ? 18 : 24);
    over.addView(foot, down);
    sky.dim(false, false);
    told();
  }

  /** What is being read aloud now, and what one can do with it from here. */
  private void aloud() {
    if (aloud == null) return;
    aloud.removeAllViews();
    aloud.setVisibility(Listen.on() ? VISIBLE : GONE);
    if (!Listen.on()) return;
    LinearLayout c = k.col();
    // The name of the comic is for everybody only when the owner lets what is written be.
    k.put(c, k.one(k.strong(keep.tells() == 2 ? Listen.title() : T.s("Reading aloud"), 14.5f, 0xffffffff)));
    k.gap(c, 3);
    k.put(c, k.one(k.text(Listen.where(), 12.5f, 0xffc6d0e2)));
    k.add(aloud, c, 0, Kit.WRAP, 1);
    boolean on = Listen.playing();
    button("back", T.s("Previous page"), Listen.BACK);
    if (on) Ink.icon("pause", "M8 5v14M16 5v14");
    button(on ? "pause" : "play", on ? T.s("Pause") : T.s("Listen"), Listen.PLAY);
    button("next", T.s("Next page"), Listen.NEXT);
  }

  private void button(String icon, String name, int what) {
    boolean main = what == Listen.PLAY;
    k.add(aloud, k.icon(icon, name, main ? 28 : 24, main ? k.accent : 0xffffffff, 0, () -> Listen.press(what)), 52, 50);
  }

  /** What is marked for today, as much of it as the owner wants everybody to read. */
  private void told() {
    if (chip == null) return;
    String s = "", icon = "calendar";
    long due = keep.due();
    if (due > 0) {
      icon = "lock";
      s = keep.ripe() ? T.s("Slide: it can open without the code now") : T.s("Opens by itself {0}", when(due));
    } else if (keep.tells() > 0) {
      String[] n = Store.of(a).next();
      if (n != null) s = n[1].isEmpty() ? n[0] : keep.tells() == 2 ? n[1] + ": " + n[0] : n[1].equals(T.s("Today")) ? T.s("1 thing for today") : n[1];
    }
    chip.setText(s);
    chip.setCompoundDrawables(k.glyph(icon, 17, k.accent), null, null, null);
    chip.setVisibility(s.isEmpty() ? GONE : VISIBLE);
    setContentDescription(null);
  }

  private static String when(long at) {
    Calendar t = Calendar.getInstance(), now = Calendar.getInstance();
    t.setTimeInMillis(at);
    boolean today = t.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR);
    return T.s("{0}, at {1}", today ? T.s("today") : T.s("tomorrow"), String.format(java.util.Locale.US, "%02d:%02d", t.get(Calendar.HOUR_OF_DAY), t.get(Calendar.MINUTE)));
  }

  /** Which way to slide. */
  private final class Arrows extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path up = Ink.svg("M9 14L20 5L31 14");
    private final long born = SystemClock.uptimeMillis();

    Arrows() {
      super(a);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
    }

    protected void onDraw(Canvas c) {
      long t = SystemClock.uptimeMillis() - born;
      c.translate(getWidth() / 2f, 0);
      c.scale(k.density, k.density);
      c.translate(-20, 0);
      for (int i = 1; i >= 0; i--) {
        float f = t > 9000 ? i == 0 ? 1 : .45f : .35f + .65f * Math.max(0, (float) Math.sin(t / 420f + i * .9f));
        p.setStrokeWidth(6.4f);
        p.setColor(Ink.alpha(0xff05070d, .5f * f));
        c.save();
        c.translate(0, i * 12);
        c.drawPath(up, p);
        p.setStrokeWidth(3.4f);
        p.setColor(Ink.alpha(comic ? Board.INKED : 0xffffffff, f));
        c.drawPath(up, p);
        c.restore();
      }
      if (t < 9400) postInvalidateDelayed(60);
    }
  }

  // ---- The finger over the picture -----------------------------------------------------------------------

  public boolean onInterceptTouchEvent(MotionEvent e) {
    return leaving || page == REST && !over(aloud, e);
  }

  /** Whether the finger came down on it. */
  private boolean over(View v, MotionEvent e) {
    if (v == null || v.getVisibility() != VISIBLE) return false;
    int[] me = new int[2], at = new int[2];
    getLocationOnScreen(me);
    v.getLocationOnScreen(at);
    float x = e.getX() + me[0] - at[0], y = e.getY() + me[1] - at[1];
    return x >= 0 && y >= 0 && x < v.getWidth() && y < v.getHeight();
  }

  public boolean onTouchEvent(MotionEvent e) {
    if (leaving) return true;
    sky.woke();
    if (page != REST) return true;
    float dx = e.getX() - x0, dy = e.getY() - y0, d = (float) Math.hypot(dx, dy);
    switch (e.getActionMasked()) {
      case MotionEvent.ACTION_DOWN:
        x0 = e.getX();
        y0 = e.getY();
        sliding = true;
        break;
      case MotionEvent.ACTION_MOVE:
        if (!sliding) break;
        over.setTranslationY(Math.min(0, dy) * .45f);
        over.setAlpha(1 - .75f * Math.min(1, d / k.dp(230)));
        if (d > k.dp(keep.secret() ? 105 : 150)) {
          sliding = false;
          enter();
        }
        break;
      case MotionEvent.ACTION_UP:
        if (!sliding) break;
        sliding = false;
        // With a code, a touch is enough to ask for it. Without one, a touch is not enough to go in.
        if (keep.secret() && d < k.dp(14)) enter();
        else over.animate().translationY(0).alpha(1).setDuration(160).start();
        break;
      case MotionEvent.ACTION_CANCEL:
        sliding = false;
        over.animate().translationY(0).alpha(1).setDuration(160).start();
        break;
    }
    return true;
  }

  /** The keys of the tablet, and the ones of a keyboard. */
  void key(int key) {
    if (leaving) return;
    sky.woke();
    int n = key >= KeyEvent.KEYCODE_0 && key <= KeyEvent.KEYCODE_9 ? key - KeyEvent.KEYCODE_0 : key >= KeyEvent.KEYCODE_NUMPAD_0 && key <= KeyEvent.KEYCODE_NUMPAD_9 ? key - KeyEvent.KEYCODE_NUMPAD_0 : -1;
    if (key == KeyEvent.KEYCODE_BACK) {
      if (page != REST) show(page == ASK ? REST : page == LOST ? ASK : LOST);
    } else if (n >= 0) {
      if (page == REST && keep.kind() == Keep.CODE) enter();
      if (board != null) board.type("" + n);
    } else if (key == KeyEvent.KEYCODE_DEL && board != null) board.erase();
    else if (page == REST && (key == KeyEvent.KEYCODE_ENTER || key == KeyEvent.KEYCODE_SPACE || key == KeyEvent.KEYCODE_DPAD_CENTER)) enter();
  }

  private void enter() {
    if (keep.ripe()) {
      keep.plain(Keep.SLIDE);
      pass(T.s("The tablet opened by itself, as it was asked to a day ago. The old code no longer works, and now you just slide."));
    } else if (keep.secret()) ask();
    else pass(null);
  }

  /** said: what whoever goes in should know. */
  private void pass(String said) {
    if (leaving) return;
    in.run();
    if (said == null || a instanceof Lobby) return;
    new Handler(Looper.getMainLooper()).postDelayed(() -> {
      if (!a.isFinishing() && !Gate.isShut()) Smith.again(new Kit(a), said);
    }, 800);
  }

  /** The lock is open: the picture goes away, and then this does too. */
  void leave(Runnable end) {
    leaving = true;
    main.removeCallbacksAndMessages(null);
    over.animate().alpha(0).setDuration(120).start();
    sky.part(end);
    // If the screen goes dark in the middle, nothing is drawn, and nobody would say that it is over.
    postDelayed(end, 1500);
  }

  // ---- The code or the pattern ------------------------------------------------------------------------

  /** With something to answer: title, words, and what goes in the middle. */
  private LinearLayout page(int what, String title, String words, View middle, View foot) {
    clean(what);
    boolean land = k.land();
    float u = unit();
    LinearLayout all = land ? k.row() : k.col();
    LinearLayout c = land ? k.col() : all;
    k.pad(all, land ? 40 : 0, (land ? 30 : 34) * u, land ? 34 : 0, 14);
    all.setGravity(Gravity.CENTER_HORIZONTAL);
    if (land) k.add(all, c, 0, Kit.FILL, 1);
    c.setGravity(land ? Gravity.LEFT : Gravity.CENTER_HORIZONTAL);
    hour = new Hour(k, 72 * u, comic, false, !land);
    k.add(c, hour, Kit.FILL, Kit.WRAP);
    k.gap(c, Math.round((land ? 34 : 22) * u));
    TextView t = k.title(title, 27);
    t.setGravity(land ? Gravity.LEFT : Gravity.CENTER);
    k.add(c, k.pad(t, land ? 0 : 24, 0), Kit.FILL, Kit.WRAP);
    k.gap(c, 9);
    say = k.text(words, 16, 0xffcbd5e8);
    say.setGravity(land ? Gravity.LEFT : Gravity.CENTER);
    say.setMinHeight(k.dp(24));
    k.add(c, k.pad(say, land ? 0 : 44, 0), Kit.FILL, Kit.WRAP);
    k.push(c);
    if (land) {
      if (foot != null) k.put(c, foot);
      LinearLayout side = k.col();
      side.setGravity(Gravity.CENTER);
      side.addView(middle, new LinearLayout.LayoutParams(-2, -2));
      k.gap(all, 20);
      k.add(all, side, 0, Kit.FILL, 1.25f);
    } else {
      LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-2, -2);
      at.gravity = Gravity.CENTER_HORIZONTAL;
      c.addView(middle, at);
      k.push(c);
      if (foot != null) k.put(c, k.pad(foot, 30, 0));
    }
    over.addView(all, new LayoutParams(-1, -1));
    sky.dim(true, false);
    return all;
  }

  private LinearLayout foot(String other, Runnable r, Runnable back) {
    LinearLayout f = k.row();
    TextView v = k.add(f, k.button(T.s("Back"), Kit.GHOST, back), Kit.WRAP, 52);
    v.setTextColor(0xffe3eaf6);
    if (other == null) return f;
    if (k.land()) k.gap(f, 14);
    else k.push(f);
    v = k.add(f, k.button(other, Kit.GHOST, r), Kit.WRAP, 52);
    v.setTextColor(0xffe3eaf6);
    return f;
  }

  private float cell(int kind) {
    float u = unit();
    if (kind == Keep.DRAW) return Math.min(k.land() ? 172 * u : 164 * u, 190);
    return Math.min((k.land() ? 122 : 118) * u, 132);
  }

  private void ask() {
    int kind = keep.kind();
    Board b = new Board(k, kind, kind == Keep.CODE ? keep.size() : 0, comic, keep.trace(), cell(kind), (s, done) -> {
      sky.woke();
      if (done) look(s, false);
    });
    page(ASK, kind == Keep.CODE ? T.s("Enter your code") : comic ? T.s("Draw your pattern") : T.s("Connect the stars"), "", b, foot(T.s("I forgot"), this::lost, this::rest));
    board = b;
    waited();
  }

  /** Is this the one? Apart, because the sum is long on purpose. */
  private void look(String s, boolean spare) {
    Board b = board;
    if (!spare && keep.kind() == Keep.DRAW && s.length() < Keep.SHORT) {
      b.wrong();
      tell(T.s("Connect at least 4 dots."), true);
      return;
    }
    b.busy(true);
    sums.execute(() -> {
      boolean yes = keep.fits(s, spare);
      if (yes) keep.right();
      else keep.wrong();
      new Handler(Looper.getMainLooper()).post(() -> {
        if (b != board || leaving) return;
        if (yes) {
          b.right();
          tell("", false);
          postDelayed(() -> pass(spare ? T.s("You used the spare code. If you forgot your usual one, make a new one now.") : null), 130);
          return;
        }
        b.wrong();
        int n = keep.tries();
        boolean one = spare || keep.kind() == Keep.CODE;
        tell((one ? T.s("Wrong code.") : T.s("That is not the pattern.")) + (n <= 3 && keep.pause() == 0 ? n == 1 ? T.s(" 1 more try.") : T.s(" {0} more tries.", n) : ""), true);
        if (keep.pause() > 0) postDelayed(this::waited, 950);
      });
    });
  }

  private void tell(String s, boolean bad) {
    if (say == null) return;
    say.setText(s);
    say.setTextColor(bad ? 0xffffa39c : 0xffcbd5e8);
  }

  /** After too many wrong ones, for a while nothing is heard. */
  private void waited() {
    if (board == null || leaving) return;
    long ms = keep.pause();
    boolean free = ms <= 0;
    if (board.isEnabled() != free) {
      board.setEnabled(free);
      if (free) tell("", false);
    }
    if (free) return;
    long s = (ms + 999) / 1000;
    tell(T.s("Too many tries. Wait {0}.", (s >= 60 ? s / 60 + " min " + (s % 60 > 0 ? s % 60 + " s" : "") : s + " s").trim()), true);
    main.postDelayed(this::waited, 500);
  }

  // ---- Who forgot ------------------------------------------------------------------------------------

  private LinearLayout choices() {
    LinearLayout c = k.col();
    c.setMinimumWidth(k.dp(Math.min(430, k.width() * (k.land() ? .5f : .82f))));
    return c;
  }

  private void lost() {
    boolean code = keep.kind() == Keep.CODE;
    LinearLayout c = choices();
    k.put(c, k.button(T.s("Use the spare code"), "lock", Kit.MAIN, this::spare)).setGravity(Gravity.CENTER_VERTICAL);
    k.gap(c, 12);
    k.put(c, k.button(T.s("I no longer have that code"), "clock", Kit.SECOND, this::day)).setGravity(Gravity.CENTER_VERTICAL);
    page(LOST, code ? T.s("Forgot the code?") : T.s("Forgot the pattern?"), T.s("When you made {0}, the tablet showed a spare code, with 8 numbers, for you to photograph with your phone. It opens the tablet too.", code ? T.s("the code") : T.s("the pattern")), c, foot(null, null, this::ask));
  }

  private void spare() {
    Board b = new Board(k, Keep.CODE, 8, comic, true, cell(Keep.CODE), (s, done) -> {
      sky.woke();
      if (done) look(s, true);
    });
    page(SPARE, T.s("Spare code"), T.s("The 8 numbers in the photo on your phone."), b, foot(null, null, this::lost));
    board = b;
    waited();
  }

  private void day() {
    long due = keep.due();
    LinearLayout c = choices();
    if (due == 0) k.put(c, k.button(T.s("Ask to open"), "clock", Kit.MAIN, () -> {
      keep.ask();
      rest();
    })).setGravity(Gravity.CENTER_VERTICAL);
    else k.put(c, k.button(T.s("Got it"), "check", Kit.MAIN, this::rest)).setGravity(Gravity.CENTER_VERTICAL);
    page(DAY, T.s("Open without the code"), due == 0
        ? T.s("To protect what is yours, the tablet waits 24 hours and then opens by itself. Nothing is deleted. If you remember it before that, just open it, and the request is canceled.")
        : T.s("The request has been made. The tablet opens by itself {0}. Nothing is deleted. If you remember it before that, just open it.", when(due)), c, foot(null, null, this::lost));
  }
}
