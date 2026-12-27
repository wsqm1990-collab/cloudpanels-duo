package os.cloudpanels.cloude;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.os.*;
import java.io.File;
import java.util.concurrent.*;

/** A picture with round corners that fills its place, with room for words at the bottom. */
public final class Pic extends View {
  private static final ExecutorService loads = Executors.newSingleThreadExecutor();
  /** Not View.post: until Android 7, what another thread posts to a view that is not on the screen yet is lost. */
  private static final Handler main = new Handler(Looper.getMainLooper());
  private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
  private final RectF r = new RectF();
  private final Matrix m = new Matrix();
  private final float round;
  private Bitmap b;
  private BitmapShader s;
  private LinearGradient dark;
  /** Which part shows when it does not all fit: 0 the top or left, 1 the other end. */
  public float fx = .5f, fy = .3f;
  /** How much of the bottom goes dark, for words over it. */
  public float shade;
  public int plain = Ink.RAISED, night = 0xff120c18;
  private String from = "";

  public Pic(Context c, float round) {
    super(c);
    this.round = round;
  }

  public void show(Bitmap b) {
    this.b = b;
    s = null;
    invalidate();
  }

  /** Loads it apart. file: null for one of the app's own, named by asset. */
  public void load(File file, String asset, int side) {
    String name = file != null ? file.getPath() + file.lastModified() : asset;
    if (name == null || name.equals(from) && b != null) return;
    from = name;
    loads.execute(
        () -> {
          Bitmap got = null;
          try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            o.inJustDecodeBounds = true;
            read(file, asset, o);
            int n = 1;
            while (Math.min(o.outWidth, o.outHeight) / (n * 2) >= side) n *= 2;
            o.inSampleSize = n;
            o.inJustDecodeBounds = false;
            got = read(file, asset, o);
          } catch (Exception | OutOfMemoryError e) {
            // The plain colour stays.
          }
          Bitmap f = got;
          main.post(
              () -> {
                if (name.equals(from)) show(f);
              });
        });
  }

  private Bitmap read(File file, String asset, BitmapFactory.Options o) throws Exception {
    if (file != null) return BitmapFactory.decodeFile(file.getPath(), o);
    try (java.io.InputStream in = getContext().getAssets().open(asset)) {
      return BitmapFactory.decodeStream(in, null, o);
    }
  }

  public void drop() {
    from = "";
    show(null);
  }

  protected void onSizeChanged(int w, int h, int ow, int oh) {
    s = null;
    dark = null;
  }

  protected void onDraw(Canvas c) {
    int w = getWidth(), h = getHeight();
    r.set(0, 0, w, h);
    p.setColor(plain);
    p.setShader(null);
    if (b != null) {
      if (s == null) {
        s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        float k = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
        m.setScale(k, k);
        m.postTranslate((w - b.getWidth() * k) * fx, (h - b.getHeight() * k) * fy);
        s.setLocalMatrix(m);
      }
      p.setColor(0xffffffff);
      p.setShader(s);
    }
    c.drawRoundRect(r, round, round, p);
    if (shade > 0) {
      if (dark == null) dark = new LinearGradient(0, h * (1 - shade), 0, h * .96f, night & 0xffffff, night & 0xffffff | 0xe6000000, Shader.TileMode.CLAMP);
      p.setColor(0xffffffff);
      p.setShader(dark);
      c.drawRoundRect(r, round, round, p);
    }
    p.setShader(null);
  }
}
