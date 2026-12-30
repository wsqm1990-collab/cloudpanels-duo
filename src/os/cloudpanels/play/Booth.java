package os.cloudpanels.play;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.View;
import java.io.File;
import java.util.concurrent.*;
import os.cloudpanels.cloude.Ink;

/** What the first screen shows of the games: the console of the last one, as it was, with the game where it stopped. */
public final class Booth extends View {
  private static final ExecutorService work = Executors.newSingleThreadExecutor(r -> new Thread(r, "fachada"));
  private static final Handler main = new Handler(Looper.getMainLooper());
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF r = new RectF();
  private final float round;
  private File shot;
  private Machine machine = Machine.SNES;
  private String title = "";
  private String from = "", done = "";
  private Bitmap b;

  public Booth(Context c, float round) {
    super(c);
    this.round = round;
  }

  /** Null: none was played yet. */
  public void show(Games.Last l) {
    shot = l == null ? null : l.picture;
    machine = l == null ? Machine.SNES : l.of;
    title = l == null ? "" : l.title;
    ask();
  }

  private void ask() {
    int w = getWidth(), h = getHeight();
    if (w == 0 || h == 0) return;
    File f = shot;
    Machine m = machine;
    String t = title, name = w + "/" + h + "/" + m.id + "/" + t + "/" + (f == null ? "" : f.getPath() + f.lastModified());
    if (name.equals(from)) return;
    from = name;
    Context c = getContext();
    float u = c.getResources().getDisplayMetrics().density;
    work.execute(() -> {
      Bitmap o;
      try {
        Bitmap game = f == null ? null : BitmapFactory.decodeFile(f.getPath());
        o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        if (game == null) game = new Toy().draw(118, 84, 0, false, 12);
        Scene s = Scene.of(c.getAssets(), Scene.which(m, false, false, game.getHeight() > game.getWidth()));
        paint(new Canvas(o), w, h, u, Scenery.round(Scenery.half(c.getAssets(), s, game, t, Ink.impact(c)), 512, 22));
      } catch (OutOfMemoryError full) {
        return;
      }
      main.post(() -> {
        if (!name.equals(from)) return;
        b = o;
        done = name;
        invalidate();
      });
    });
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    from = done = "";
    b = null;
    ask();
  }

  protected void onDraw(Canvas c) {
    r.set(0, 0, getWidth(), getHeight());
    p.setShader(null);
    p.setColor(0xff221436);
    if (b != null) {
      p.setColor(0xff000000);
      p.setShader(new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
    }
    c.drawRoundRect(r, round, round, p);
  }

  /** it: the console, with the game in it. Null: there was no memory for it. */
  static void paint(Canvas c, int w, int h, float u, Bitmap it) {
    Paint p = new Paint(7);
    p.setShader(new LinearGradient(0, 0, w * .4f, h, 0xff7a3d9c, 0xff190f2c, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
    p.setShader(null);
    // Dots of the printed page, that grow to one side.
    p.setColor(0x1cffffff);
    float step = 9 * u;
    for (int j = 0; j * step < h; j++)
      for (int i = 0; i * step < w + step; i++) {
        float d = (float) i * step / w * .75f - (float) j * step / h * .8f;
        if (d > .02f) c.drawCircle(i * step + j % 2 * step / 2, j * step, Math.min(.44f, d * .55f) * step, p);
      }
    if (it != null) {
      float high = Math.min(h * .84f, w * 1.36f), s = high / it.getHeight(), x = it.getWidth() / 2f, y = it.getHeight() / 2f;
      c.save();
      c.translate(w * .5f, h * .055f + high * .5f);
      c.rotate(-6);
      c.scale(s, s);
      p.setColor(0x60000000);
      c.drawRoundRect(new RectF(-x + 10, -y + 18, x + 14, y + 18), 24, 24, p);
      p.setColor(0xffffffff);
      c.drawBitmap(it, -x, -y, p);
      c.restore();
    }
    p.setShader(new LinearGradient(0, h * .46f, 0, h * .97f, 0x00140c22, 0xee120b1e, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
  }
}
