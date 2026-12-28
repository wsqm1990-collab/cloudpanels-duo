package os.cloudpanels.cloude;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.brisa.Turned;

/** Where one chooses how the tablet shuts, what opens it and what it looks like. */
public final class Smith {
  private Smith() {}

  /** What was asked of Android: a picture. */
  public static final int PICTURE = 97;

  static String state(Context c) {
    int n = new Keep(c).kind();
    return n == Keep.OFF ? T.s("Off. Choose a picture and how to open.") : n == Keep.SLIDE ? T.s("Slide to open~2") : n == Keep.CODE ? T.s("With a number code") : T.s("With a drawn pattern");
  }

  /** What there is to know before changing anything: the code there is now. */
  static void open(Kit k, Runnable changed) {
    Keep keep = new Keep(k.a);
    if (!keep.secret()) page(k, keep, changed);
    else prove(k, keep, () -> page(k, keep, changed));
  }

  private static float cell(Kit k, int kind) {
    float most = Math.min(k.width() - 28, 520) - 44;
    return kind == Keep.DRAW ? Math.min(k.land() ? 128 : 148, most / 3) : Math.min(k.land() ? 80 : 98, most / 3.3f);
  }

  private static boolean comic(Kit k, Keep keep) {
    return Sky.which(k.a, keep.look()) == Sky.GUARD;
  }

  private static void prove(Kit k, Keep keep, Runnable then) {
    boolean code = keep.kind() == Keep.CODE;
    Kit.Sheet s = k.sheet(T.s("Lock screen"));
    TextView say = s.say(code ? T.s("Enter the current code.") : T.s("Draw the current pattern."));
    Board[] b = new Board[1];
    b[0] = new Board(k, keep.kind(), code ? keep.size() : 0, comic(k, keep), keep.trace(), cell(k, keep.kind()), (t, done) -> {
      if (!done) return;
      long wait = keep.pause();
      if (wait > 0) {
        b[0].wrong();
        say.setText(T.s("Too many tries. Wait {0} s.", (wait + 999) / 1000));
        say.setTextColor(Ink.WARM);
        return;
      }
      b[0].busy(true);
      apart(() -> {
        boolean yes = keep.fits(t, false);
        if (yes) keep.right();
        else keep.wrong();
        return yes;
      }, yes -> {
        if (!s.on()) return;
        if (yes) {
          s.close();
          then.run();
          return;
        }
        b[0].wrong();
        say.setText(code ? T.s("Wrong code. Try again.") : T.s("That is not the pattern. Try again."));
        say.setTextColor(Ink.WARM);
      });
    });
    k.gap(s.body, 8);
    center(k, s, b[0]);
    s.show();
  }

  private static void center(Kit k, Kit.Sheet s, View v) {
    LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-2, -2);
    at.gravity = Gravity.CENTER_HORIZONTAL;
    s.body.addView(v, at);
  }

  // ---- All of it ---------------------------------------------------------------------------------------

  private static void page(Kit k, Keep keep, Runnable changed) {
    Kit.Sheet s = k.sheet(T.s("Lock screen")).wide(560);
    s.onClose = () -> {
      if (changed != null) changed.run();
    };
    fill(k, keep, s);
    s.show();
  }

  private static final String[] WAYS = {T.s("Off"), T.s("Slide"), T.s("Code"), T.s("Pattern")};
  private static final int[] DELAYS = {0, 60, 300, 1800};
  private static final String[] SAID = {T.s("As soon as the screen turns off"), T.s("1 minute later"), T.s("5 minutes later"), T.s("30 minutes later")};
  private static final String[] TELLS = {T.s("Nothing"), T.s("Only the time"), T.s("The time and what it is")};

  private static void fill(Kit k, Keep keep, Kit.Sheet s) {
    Runnable again = () -> {
      if (!s.on()) return;
      fill(k, keep, s);
      s.fit();
    };
    LinearLayout in = s.body;
    in.removeAllViews();
    int kind = keep.kind(), look = keep.look();
    k.put(in, k.strong(T.s("The picture"), 13.5f, Ink.LIME));
    k.gap(in, 10);
    LinearLayout r = k.row();
    for (int i = 0; i < Sky.NAMES.length; i++) {
      int n = i;
      if (i > 0) k.gap(r, 11);
      k.add(r, picture(k, i, i == look, () -> {
        if (n == Sky.MINE) mine(k, keep, again);
        else {
          keep.look(n);
          again.run();
        }
      }), 0, Kit.WRAP, 1);
    }
    k.put(in, r);
    k.gap(in, 20);
    k.put(in, k.strong(T.s("How to open"), 13.5f, Ink.LIME));
    k.gap(in, 10);
    HorizontalScrollView side = new HorizontalScrollView(k.a);
    side.setHorizontalScrollBarEnabled(false);
    side.addView(k.tabs(WAYS, null, kind, n -> {
      if (n <= Keep.SLIDE) {
        keep.plain(n);
        again.run();
      } else make(k, keep, n, again);
    }));
    k.put(in, side);
    k.gap(in, 11);
    k.put(in, k.text(
        kind == Keep.OFF ? T.s("The tablet does not lock. Whoever turns it on is in.")
            : kind == Keep.SLIDE ? T.s("The screen appears, and whoever slides is in. To protect what is yours, choose a code or a pattern.")
            : kind == Keep.CODE ? T.s("Only those who know the {0}-number code get in.", keep.size())
            : T.s("Only those who know the drawing that connects the dots get in."), 14, Ink.MUTED));
    if (kind != Keep.OFF) {
      k.gap(in, 18);
      LinearLayout c = k.col();
      k.put(in, c);
      int at = 0;
      for (int i = 0; i < DELAYS.length; i++) if (DELAYS[i] == keep.delay()) at = i;
      int on = at;
      TextView wait = k.select(SAID[at], () -> k.choose(T.s("Lock~2"), Arrays.asList(SAID), on, n -> {
        keep.delay(DELAYS[n]);
        again.run();
      }));
      wait.setMaxWidth(k.dp(264)); // The word on its left is short.
      k.setting(c, "clock", T.s("Lock~2"), null, wait);
      k.setting(c, "calendar", T.s("From the planner, show"), T.s("For anyone who looks at the locked screen."), k.select(TELLS[keep.tells()], () -> k.choose(T.s("From the planner, show"), Arrays.asList(TELLS), keep.tells(), n -> {
        keep.tells(n);
        again.run();
      })));
      if (kind == Keep.DRAW) k.setting(c, "eye", T.s("Show the line"), T.s("When off, nobody sees what you draw."), k.flip(T.s("Show the line"), keep.trace(), keep::trace));
      k.gap(in, 10);
      s.go(T.s("Lock now to see it"), "lock", Kit.MAIN, () -> new Handler(Looper.getMainLooper()).postDelayed(Gate::now, 120));
      if (kind >= Keep.CODE) {
        s.stay(kind == Keep.CODE ? T.s("Change the code") : T.s("Change the pattern"), "edit", Kit.SECOND, () -> make(k, keep, kind, again));
        s.stay(T.s("Get a new spare code"), "camera", Kit.SECOND, () -> {
          String f = Keep.figures();
          apart(() -> {
            keep.spare(f);
            return true;
          }, yes -> spare(k, f, () -> k.toast(T.s("The previous spare code no longer works"))));
        });
      }
      if (!Care.home(k.a)) {
        s.say(T.s("This way, the screen protects CLOUDE OS. For it to lock the whole tablet, use CLOUDE OS as the system."));
        s.go(T.s("Use as the tablet's system"), "home", Kit.SECOND, () -> Care.settle(k));
      }
      if (secure(k.a)) {
        s.say(T.s("Android is also asking for a password. To type only once, choose “{0}” in its screen lock.", Quick.word(k.a, "com.android.settings", "unlock_set_unlock_off_title", T.s("None"))));
        s.go(T.s("Open Android's screen lock"), "tablet", Kit.SECOND, () -> Quick.system(k, "android.app.action.SET_NEW_PASSWORD"));
      }
    }
  }

  private static boolean secure(Context c) {
    KeyguardManager m = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
    return m != null && m.isKeyguardSecure();
  }

  private static View picture(Kit k, int look, boolean on, Runnable r) {
    LinearLayout c = k.col();
    FrameLayout f = new FrameLayout(k.a);
    f.setPadding(k.dp(3), k.dp(3), k.dp(3), k.dp(3));
    f.setBackground(Ink.box(k.density, on ? 0x2ac5ef62 : 0, 15, on ? Ink.LIME : 0xff33415a));
    Pic p = new Pic(k.a, k.dp(12));
    p.fy = look == Sky.GUARD ? .28f : .72f;
    boolean mine = look == Sky.MINE;
    if (!mine || Sky.mine(k.a).isFile()) p.load(mine ? Sky.mine(k.a) : null, mine ? null : Sky.file(look, false), 200);
    f.addView(p, new FrameLayout.LayoutParams(-1, k.dp(k.land() ? 150 : 196)));
    if (mine && !Sky.mine(k.a).isFile()) {
      ImageView v = new ImageView(k.a);
      v.setScaleType(ImageView.ScaleType.CENTER);
      v.setImageDrawable(k.glyph("image", 34, Ink.MUTED));
      f.addView(v, new FrameLayout.LayoutParams(-1, -1));
    }
    k.put(c, f);
    k.gap(c, 8);
    TextView t = k.most(on ? k.strong(Sky.NAMES[look], 13, Ink.LIME) : k.text(Sky.NAMES[look], 13, Ink.TEXT), 2);
    t.setGravity(Gravity.CENTER_HORIZONTAL);
    k.put(c, t);
    c.setContentDescription(Sky.NAMES[look] + (on ? T.s(", selected") : ""));
    k.act(c, r);
    return c;
  }

  // ---- A picture of the owner ------------------------------------------------------------------------------

  /** Who waits for the picture that Android was asked for. */
  private static Runnable waiting;

  private static void mine(Kit k, Keep keep, Runnable again) {
    Kit.Sheet s = k.sheet(T.s("A picture of mine"));
    boolean any = Sky.mine(k.a).isFile();
    if (any && keep.look() != Sky.MINE)
      s.go(T.s("Use the one that is already here"), "check", Kit.MAIN, () -> {
        keep.look(Sky.MINE);
        again.run();
      });
    s.go(T.s("Choose on the tablet"), "image", any ? Kit.SECOND : Kit.MAIN, () -> {
      waiting = again;
      for (String act : new String[] {Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT})
        try {
          k.a.startActivityForResult(new Intent(act).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), PICTURE);
          return;
        } catch (ActivityNotFoundException next) {
          continue;
        }
      k.toast(T.s("This tablet has nowhere to choose pictures from."));
    });
    s.say(T.s("A drawing of yours works too: in Draw, open the gallery, hold the drawing and tap Use on the lock screen."));
    s.show();
  }

  /** The picture came. */
  static void came(Kit k, Uri u) {
    Runnable then = waiting;
    waiting = null;
    Context c = k.a.getApplicationContext();
    k.toast(T.s("Opening the image…"));
    apart(() -> {
      try {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
          BitmapFactory.decodeStream(in, null, o);
        }
        if (o.outWidth <= 0) return false;
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / (o.inSampleSize * 2) >= 1280) o.inSampleSize *= 2;
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
          return keep(c, BitmapFactory.decodeStream(in, null, o), Turned.of(c.getContentResolver(), u));
        }
      } catch (Exception | OutOfMemoryError e) {
        return false;
      }
    }, yes -> {
      if (!yes) k.toast(T.s("This image did not open. Try PNG or JPG."));
      else if (then != null) then.run();
    });
  }

  /** From now this is the one of the lock. Not on the main thread. */
  public static boolean keep(Context c, Bitmap b, int turned) {
    if (b == null) return false;
    try {
      float s = Math.min(1, 1280f / Math.max(b.getWidth(), b.getHeight()));
      if (s < 1 || turned != 0 || b.hasAlpha()) {
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postRotate(turned);
        RectF r = new RectF(0, 0, b.getWidth(), b.getHeight());
        m.mapRect(r);
        m.postTranslate(-r.left, -r.top);
        Bitmap flat = Bitmap.createBitmap(Math.max(1, Math.round(r.width())), Math.max(1, Math.round(r.height())), Bitmap.Config.ARGB_8888);
        flat.eraseColor(Color.WHITE);
        new Canvas(flat).drawBitmap(b, m, new Paint(Paint.FILTER_BITMAP_FLAG));
        b = flat;
      }
      File f = Sky.mine(c), t = new File(f + ".part");
      try (FileOutputStream out = new FileOutputStream(t)) {
        if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) return false;
      }
      if (!t.renameTo(f)) return false;
      new Keep(c).look(Sky.MINE);
      return true;
    } catch (IOException | OutOfMemoryError e) {
      return false;
    }
  }

  /** A drawing of the owner is the picture now. */
  public static void chosen(Kit k) {
    if (Gate.on()) {
      k.toast(T.s("Done. It is the lock screen picture now"));
      return;
    }
    k.confirm(T.s("The picture is saved"), T.s("The lock screen is off. Do you want to choose how it opens now?"), T.s("Choose"), () -> open(k, null));
  }

  // ---- A new code or pattern -----------------------------------------------------------------------------------

  private static void make(Kit k, Keep keep, int kind, Runnable done) {
    boolean code = kind == Keep.CODE, comic = comic(k, keep);
    Kit.Sheet s = k.sheet(code ? T.s("Make a code") : T.s("Make a pattern"));
    TextView say = s.say("");
    k.gap(s.body, 6);
    FrameLayout place = new FrameLayout(k.a);
    k.put(s.body, place);
    TextView[] go = new TextView[1];
    String[] now = {"", null}; // What is being made, and the first time.
    Board[] b = new Board[1];
    Runnable[] first = new Runnable[1], second = new Runnable[1];
    FrameLayout.LayoutParams mid = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER);
    first[0] = () -> {
      now[0] = "";
      now[1] = null;
      say.setText(code ? T.s("From 4 to 8 numbers.") : T.s("Connect at least 4 dots, without lifting your finger or the pen."));
      say.setTextColor(Ink.MUTED);
      go[0].setVisibility(code ? View.VISIBLE : View.GONE);
      go[0].setEnabled(false);
      place.removeAllViews();
      place.addView(b[0] = new Board(k, kind, 0, comic, true, cell(k, kind), (t, end) -> {
        now[0] = t;
        if (code) go[0].setEnabled(t.length() >= Keep.SHORT);
        else if (end && t.length() < Keep.SHORT) {
          b[0].wrong();
          say.setText(T.s("Too short. Connect at least 4 dots."));
          say.setTextColor(Ink.WARM);
        } else if (end) {
          b[0].right();
          b[0].postDelayed(second[0], 420);
        }
      }), mid);
    };
    second[0] = () -> {
      if (!s.on()) return;
      now[1] = now[0];
      say.setText(code ? T.s("Enter it again, to confirm.") : T.s("Draw it again, to confirm."));
      say.setTextColor(Ink.LIME);
      go[0].setVisibility(View.GONE);
      place.removeAllViews();
      place.addView(b[0] = new Board(k, kind, code ? now[1].length() : 0, comic, true, cell(k, kind), (t, end) -> {
        if (!end) return;
        if (!t.equals(now[1])) {
          b[0].wrong();
          b[0].postDelayed(() -> {
            first[0].run();
            say.setText(T.s("It was not the same. Start again."));
            say.setTextColor(Ink.WARM);
          }, 700);
          return;
        }
        b[0].right();
        String f = Keep.figures();
        b[0].postDelayed(() -> {
          s.close();
          spare(k, f, () -> apart(() -> {
            keep.set(kind, t, f);
            return true;
          }, yes -> {
            k.toast(code ? T.s("Done. The tablet now asks for the code") : T.s("Done. The tablet now asks for the pattern"));
            done.run();
          }));
        }, 320);
      }), mid);
    };
    go[0] = s.stay(T.s("Continue"), null, Kit.MAIN, second[0]);
    go[0].setGravity(Gravity.CENTER);
    first[0].run();
    s.show();
  }

  /** The figures for who forgets, to be photographed. done: they were. */
  private static void spare(Kit k, String f, Runnable done) {
    Kit.Sheet s = k.sheet(T.s("Take a photo of this code"));
    s.say(T.s("It is your spare code. If you ever forget, it opens the tablet. Take a photo with your phone now: it does not appear again."));
    TextView t = k.title(f.substring(0, 4) + "  " + f.substring(4), k.width() < 420 ? 38 : 50);
    t.setGravity(Gravity.CENTER);
    t.setTextColor(Ink.LIME);
    k.pad(t, 8, 20);
    t.setBackground(Ink.box(k.density, 0xff0a111b, 14, 0xff33415a));
    t.setContentDescription(T.s("Spare code {0}", f));
    k.gap(s.body, 8);
    k.put(s.body, t);
    k.gap(s.body, 8);
    s.go(T.s("I took the photo"), "camera", Kit.MAIN, done);
    s.dialog.setCanceledOnTouchOutside(false);
    s.show();
  }

  /** Whoever went in another way makes a new one. */
  static void again(Kit k, String said) {
    Keep keep = new Keep(k.a);
    Kit.Sheet s = k.sheet(T.s("You are in"));
    s.say(said);
    s.go(T.s("Make a code~2"), "lock", Kit.MAIN, () -> make(k, keep, Keep.CODE, () -> {}));
    s.go(T.s("Make a pattern~2"), "panels", Kit.SECOND, () -> make(k, keep, Keep.DRAW, () -> {}));
    s.go(T.s("Not now"), null, Kit.GHOST, () -> {});
    s.show();
  }

  // ---- Apart ------------------------------------------------------------------------------------------------

  private interface Work {
    boolean run();
  }

  private interface Then {
    void done(boolean yes);
  }

  private static void apart(Work w, Then t) {
    Handler main = new Handler(Looper.getMainLooper());
    new Thread("tranca") {
      public void run() {
        boolean yes = w.run();
        main.post(() -> t.done(yes));
      }
    }.start();
  }
}
