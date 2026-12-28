package os.cloudpanels.cloude;

import android.content.Intent;
import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import os.cloudpanels.play.Film;
import os.cloudpanels.reader.Together;

/** The first minutes with the tablet, in moving pictures. It can be seen again from the settings. */
final class Tour {
  private static final String[][] PAGES = {
    {
      T.s("This is CLOUDE OS"),
      T.s("The tablet now only does what you like: read your comics, draw, write and play. No stores, no notifications, no distractions.")
    },
    {
      T.s("Pick up where you left off"),
      T.s("Tap the comic or the drawing on the home screen and go on from the same page, the same stroke. The small buttons open all the rest.")
    },
    {
      T.s("Your comics come from MEGA"),
      T.s("Sign in with your MEGA email and password and choose the folder, or show the QR code of a link to the camera. The pages come little by little; to read without internet, save to the card.")
    },
    {
      T.s("Turn pages with a tap"),
      T.s("Tap the sides, or swipe. The controls appear in the middle. With two fingers you zoom in, and the small letters become sharp.")
    },
    {
      T.s("Tablet and iPad on the same page"),
      T.s("Sign in with your CloudPanels sync account. Stop reading on one device and continue on the other, without looking for anything.")
    },
    {
      T.s("Rest your hand and draw"),
      T.s("One finger or the pen draws. Two fingers move and zoom the canvas. A quick tap with both undoes the last stroke.")
    },
    {
      T.s("Write and plan your days"),
      T.s("A planner by day, week and month, with reminders. Notebooks to write by hand, as on paper. And lists to cross off what is done.")
    },
    {
      T.s("Play the consoles of before"),
      T.s("NES, Super Nintendo, Mega Drive, Game Boy and others. Upright, the tablet has buttons; lying down, the game takes the whole screen. And it always waits where you stopped.")
    },
    {
      T.s("Wi-Fi, light and sound at hand"),
      T.s("The buttons at the bottom take care of the network, the brightness, the warm light for reading at night and the sound. The Menu key opens the same panel, where you also save battery.")
    },
    {
      T.s("Only those you choose get in"),
      T.s("Choose the lock screen picture and how to open it: sliding, with a number code or with a drawn pattern.")
    },
    {
      T.s("The tablet starts right here"),
      T.s("Choose CLOUDE OS as the tablet's system. It starts straight into this screen, and the home button comes back here. You can undo it in Settings.")
    }
  };

  /** Which film goes with each page. The one of the games is painted by who takes care of them. */
  private static final int PLAY = 100;

  private static final int[] FILMS = {0, 1, 2, 3, 4, 5, 8, PLAY, 6, 9, 7};

  private final Kit k;
  private final Runnable end;
  private int page;
  private TextView title, text, next, back, extra;
  private Scene scene;
  private Film film;
  private Dots dots;
  private LinearLayout all;

  Tour(Kit k, Runnable end) {
    this.k = k;
    this.end = end;
  }

  View view() {
    boolean land = k.land(), narrow = k.width() < 420;
    all = land ? k.row() : k.col();
    k.pad(all, narrow ? 18 : 30, narrow ? 14 : 24);
    scene = new Scene();
    film = new Film(k.a, Film.HANDS, k.dp(24));
    FrameLayout show = new FrameLayout(k.a);
    show.addView(scene, new FrameLayout.LayoutParams(-1, -1));
    show.addView(film, new FrameLayout.LayoutParams(-1, -1));
    LinearLayout copy = k.col();
    if (land) {
      k.add(all, show, 0, Kit.FILL, 1);
      k.gap(all, 28);
      k.add(all, copy, 0, Kit.FILL, 1);
    } else {
      k.add(all, show, Kit.FILL, 0, 1.7f);
      k.add(all, copy, Kit.FILL, 0, 1);
    }
    if (land) k.push(copy);
    dots = k.add(copy, new Dots(), Kit.FILL, 34);
    title = k.put(copy, k.title("", narrow ? 24 : 32));
    k.gap(copy, 11);
    text = k.put(copy, k.text("", narrow ? 15 : 17.5f, 0xffc3cfdc));
    text.setLineSpacing(0, 1.32f);
    k.gap(copy, 16);
    extra = k.put(copy, k.button("", Kit.SECOND, () -> {}));
    k.push(copy);
    LinearLayout bar = k.row();
    back = k.add(bar, k.button(T.s("Skip"), Kit.GHOST, () -> {}), 0, 52, 1);
    k.gap(bar, 10);
    next = k.add(bar, k.button(T.s("Next~2"), Kit.MAIN, () -> {}), 0, 52, 1.7f);
    k.put(copy, bar);
    GestureDetector swipe =
        new GestureDetector(
            k.a,
            new GestureDetector.SimpleOnGestureListener() {
              public boolean onDown(MotionEvent e) {
                return true;
              }

              public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (Math.abs(vx) < Math.abs(vy) || Math.abs(vx) < k.dp(120)) return false;
                go(page + (vx < 0 ? 1 : -1));
                return true;
              }
            });
    all.setOnTouchListener(
        (v, e) -> {
          swipe.onTouchEvent(e);
          return true;
        });
    go(page);
    return all;
  }

  /** The tablet was turned. */
  void turned() {
    k.a.setContentView(view());
    all.setBackgroundColor(0xff0a1018);
  }

  void go(int n) {
    if (n < 0) return;
    if (n >= PAGES.length) {
      end.run();
      return;
    }
    page = n;
    title.setText(PAGES[n][0]);
    text.setText(PAGES[n][1]);
    boolean last = n == PAGES.length - 1;
    set(back, n == 0 ? T.s("Skip") : T.s("Back"), n == 0 ? end : () -> go(page - 1));
    set(next, last ? T.s("Start") : T.s("Next~2"), () -> go(page + 1));
    extra.setVisibility(View.GONE);
    if (n == 2)
      show(
          T.s("Sign in to MEGA now"),
          () -> k.a.startActivity(new Intent().setClassName(k.a, "os.cloudpanels.reader.Home").putExtra("destino", "mega")));
    if (n == 4 && !Together.of(k.a).on()) show(T.s("Sign in now"), () -> Care.account(k, () -> go(4)));
    if (n == 8 && Radio.level(k.a) < 0) show(T.s("Connect to Wi-Fi now"), () -> Quick.networks(k));
    if (n == 9 && !Gate.on()) show(T.s("Choose how to open now"), () -> Smith.open(k, () -> go(9)));
    if (last && !Care.home(k.a))
      show(
          T.s("Use as the tablet's system"),
          () -> {
            end.run();
            Care.settle(k);
          });
    boolean game = FILMS[n] == PLAY;
    film.setVisibility(game ? View.VISIBLE : View.GONE);
    scene.setVisibility(game ? View.GONE : View.VISIBLE);
    if (game) film.show(Film.HANDS);
    else scene.show(n);
    film.setContentDescription(PAGES[n][0]);
    dots.invalidate();
  }

  boolean back() {
    if (page == 0) return false;
    go(page - 1);
    return true;
  }

  private void show(String label, Runnable r) {
    extra.setVisibility(View.VISIBLE);
    set(extra, label, r);
  }

  private static void set(TextView v, String label, Runnable r) {
    v.setText(label);
    v.setOnClickListener(x -> r.run());
  }

  private final class Dots extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    Dots() {
      super(k.a);
    }

    protected void onDraw(Canvas c) {
      float x = 0, y = getHeight() / 2f, h = k.dp(3.5f);
      for (int i = 0; i < PAGES.length; i++) {
        float w = k.dp(i == page ? 26 : 7);
        p.setColor(i == page ? Ink.LIME : 0xff35445a);
        r.set(x, y - h, x + w, y + h);
        c.drawRoundRect(r, h, h, p);
        x += w + k.dp(7);
      }
      setContentDescription(T.s("Page {0} of {1}", page + 1, PAGES.length));
    }
  }

  /** The film of the page, about three seconds long, over and over. */
  private final class Scene extends View {
    private static final int LOOP = 3400;
    private final Films films = new Films(k.title);
    private int kind;
    private long since;

    Scene() {
      super(k.a);
    }

    void show(int n) {
      kind = FILMS[n];
      since = SystemClock.uptimeMillis();
      setContentDescription(PAGES[n][0]);
      invalidate();
    }

    protected void onDraw(Canvas c) {
      float t = (SystemClock.uptimeMillis() - since) % LOOP / (float) LOOP;
      films.draw(c, kind, t, getWidth(), getHeight(), k.dp(24));
      if (getWindowToken() != null && isShown()) postInvalidateDelayed(45);
    }
  }
}
