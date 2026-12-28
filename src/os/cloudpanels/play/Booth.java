package os.cloudpanels.play;

import android.content.Context;
import android.graphics.*;
import android.os.*;
import android.view.View;
import java.io.File;
import java.util.concurrent.*;
import os.cloudpanels.cloude.Ink;

/** What the first screen shows of the games: the console he plays on, in his colours, with the last game on it. */
public final class Booth extends View {
  private static final ExecutorService work = Executors.newSingleThreadExecutor(r -> new Thread(r, "fachada"));
  private static final Handler main = new Handler(Looper.getMainLooper());
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF r = new RectF();
  private final float round;
  private File shot;
  private String from = "", done = "";
  private Bitmap b;

  public Booth(Context c, float round) {
    super(c);
    this.round = round;
  }

  /** picture: where the last game stopped. Null: none was played yet. */
  public void show(File picture) {
    shot = picture;
    ask();
  }

  private void ask() {
    int w = getWidth(), h = getHeight();
    if (w == 0 || h == 0) return;
    // The other process writes it: this one looks at the file again.
    String skin = getContext().getSharedPreferences("controles", Context.MODE_MULTI_PROCESS).getString("material", "noite");
    File f = shot;
    String name = w + "/" + h + "/" + skin + "/" + (f == null ? "" : f.getPath() + f.lastModified());
    if (name.equals(from)) return;
    from = name;
    Context c = getContext();
    float u = c.getResources().getDisplayMetrics().density;
    work.execute(() -> {
      Bitmap o;
      try {
        Bitmap game = f == null ? null : BitmapFactory.decodeFile(f.getPath());
        o = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        paint(new Canvas(o), w, h, u, game, Skin.of(skin), Ink.semi(c), Ink.medium(c));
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

  static void paint(Canvas c, int w, int h, float u, Bitmap game, Skin skin, Typeface strong, Typeface medium) {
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
    if (game == null) {
      Toy t = new Toy();
      game = t.draw(118, 84, 0, false, 12);
    }
    float high = Math.min(h * .8f, w * 1.32f), s = high / Reel.HIGH;
    c.save();
    c.translate(w * .5f, h * .055f + high * .5f);
    c.rotate(-6);
    c.scale(s, s);
    p.setColor(0x60000000);
    c.drawRoundRect(new RectF(-Reel.WIDE / 2f + 10, -Reel.HIGH / 2f + 18, Reel.WIDE / 2f + 14, Reel.HIGH / 2f + 18), 28, 28, p);
    c.drawBitmap(Reel.console(skin, strong, medium), -Reel.WIDE / 2f, -Reel.HIGH / 2f, p(p));
    RectF g = new RectF(Reel.GLASS);
    g.offset(-Reel.WIDE / 2f, -Reel.HIGH / 2f);
    float k = Math.max(g.width() / game.getWidth(), g.height() / game.getHeight());
    Matrix m = new Matrix();
    m.setScale(k, k);
    m.postTranslate(g.centerX() - game.getWidth() * k / 2, g.centerY() - game.getHeight() * k / 2);
    BitmapShader b = new BitmapShader(game, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
    b.setLocalMatrix(m);
    p.setColor(0xff000000);
    p.setShader(b);
    c.drawRoundRect(g, 7, 7, p);
    // The light that falls across the glass.
    p.setShader(new LinearGradient(g.left, g.top, g.left + g.width() * .7f, g.bottom, 0x40ffffff, 0x00ffffff, Shader.TileMode.CLAMP));
    Path a = new Path();
    a.moveTo(g.left, g.top);
    a.lineTo(g.left + g.width() * .62f, g.top);
    a.lineTo(g.left + g.width() * .2f, g.bottom);
    a.lineTo(g.left, g.bottom);
    a.close();
    c.drawPath(a, p);
    c.restore();
    p.setShader(new LinearGradient(0, h * .46f, 0, h * .97f, 0x00140c22, 0xee120b1e, Shader.TileMode.CLAMP));
    c.drawRect(0, 0, w, h, p);
  }

  private static Paint p(Paint p) {
    p.setColor(0xffffffff);
    return p;
  }
}
