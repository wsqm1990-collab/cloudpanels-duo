package os.cloudpanels.play;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import os.cloudpanels.cloude.*;

/** The first minutes with the games, in moving pictures. It is shown by itself the first time, and again whenever it is asked for. */
final class Lesson {
  private static String[][] pages() {
    return new String[][] {
      {T.s("The consoles as they were"), T.s("Super Nintendo, Mega Drive, Game Boy Advance and the arcade, each one with its real controller, and the game on an old television. Tap a game and play.")},
      {T.s("In your hands"), T.s("Upright, the controller is below the television, and its buttons sink and vibrate under the thumb. Turn the tablet, and there is one end of the controller in each hand. The button with the four corners leaves only the game on the screen.")},
      {T.s("Buttons made for each game"), T.s("Instead of A and B, a jump, a sword, a door. Ask the AI for a controller and it puts what you do in each game around your thumbs, over the picture. In the menu of the game, tap Controller.")},
      {T.s("Missed the jump? Go back"), T.s("Hold ⏪ and time runs backwards. Let go and try again. And when you leave, the game waits for you at the same point.")},
      {T.s("Bring the games you own"), T.s("Copy the files to the memory card, bring them from MEGA or send them from the phone. Some free games are already here for you to try.")}
    };
  }

  /** The picture of each page. */
  private static final int[] SCENES = {Film.ERA, Film.HANDS, Film.AIR, Film.REWIND, Film.BRING};
  /** The pages of this time: all of them, or only the one of what changed. */
  private final int[] which;
  private final Kit k;
  private final Runnable end;
  private final String[][] pages = pages();
  private int page;
  private TextView title, text, next, back;
  private Film scene;
  private View dots;
  private FrameLayout box;

  Lesson(Kit k, boolean short_, Runnable end) {
    which = short_ ? new int[] {1} : new int[] {0, 1, 2, 3, 4};
    this.k = k;
    this.end = end;
    box = new FrameLayout(k.a);
    build();
  }

  View view() {
    return box;
  }

  void turned() {
    build();
  }

  private void build() {
    box.removeAllViews();
    boolean land = k.land(), narrow = k.width() < 420;
    LinearLayout all = land ? k.row() : k.col();
    k.pad(all, narrow ? 18 : 30, narrow ? 14 : 24);
    scene = new Film(k.a, 0, k.dp(24));
    LinearLayout copy = k.col();
    if (land) {
      k.add(all, scene, 0, Kit.FILL, 1.1f);
      k.gap(all, 28);
      k.add(all, copy, 0, Kit.FILL, 1);
      k.push(copy);
    } else {
      k.add(all, scene, Kit.FILL, 0, 1.7f);
      k.add(all, copy, Kit.FILL, 0, 1);
    }
    dots = k.add(copy, new Dots(), Kit.FILL, 34);
    title = k.put(copy, k.title("", narrow ? 24 : 32));
    k.gap(copy, 11);
    text = k.put(copy, k.text("", narrow ? 15 : 17.5f, 0xffc3cfdc));
    text.setLineSpacing(0, 1.32f);
    k.push(copy);
    LinearLayout bar = k.row();
    back = k.add(bar, k.button(T.s("Skip"), Kit.GHOST, () -> {}), 0, 52, 1);
    k.gap(bar, 10);
    next = k.add(bar, k.button(T.s("Next~2"), Kit.MAIN, () -> {}), 0, 52, 1.7f);
    k.put(copy, bar);
    float[] from = new float[1];
    all.setOnTouchListener((v, e) -> {
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) from[0] = e.getX();
      if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(e.getX() - from[0]) > k.dp(70)) go(page + (e.getX() < from[0] ? 1 : -1));
      return true;
    });
    box.addView(all, new FrameLayout.LayoutParams(-1, -1));
    go(page);
  }

  private void go(int n) {
    if (n < 0) return;
    if (n >= which.length) {
      end.run();
      return;
    }
    page = n;
    title.setText(pages[which[n]][0]);
    text.setText(pages[which[n]][1]);
    set(back, n == 0 ? T.s("Skip") : T.s("Back"), n == 0 ? end : () -> go(page - 1));
    set(next, n == which.length - 1 ? T.s("Play") : T.s("Next~2"), () -> go(page + 1));
    scene.show(SCENES[which[n]]);
    scene.setContentDescription(pages[which[n]][0]);
    back.setVisibility(which.length > 1 ? View.VISIBLE : View.GONE);
    dots.setVisibility(which.length > 1 ? View.VISIBLE : View.INVISIBLE);
    dots.invalidate();
  }

  boolean back() {
    if (page == 0) return false;
    go(page - 1);
    return true;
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
      for (int i = 0; i < which.length; i++) {
        float w = k.dp(i == page ? 26 : 7);
        p.setColor(i == page ? Ink.LIME : 0xff35445a);
        r.set(x, y - h, x + w, y + h);
        c.drawRoundRect(r, h, h, p);
        x += w + k.dp(7);
      }
      setContentDescription(T.s("Page {0} of {1}", page + 1, which.length));
    }
  }
}
