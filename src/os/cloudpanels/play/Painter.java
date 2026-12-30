package os.cloudpanels.play;

import android.app.Service;
import android.content.*;
import android.graphics.Bitmap;
import android.os.*;
import android.os.Process;
import java.io.File;
import java.util.*;

/**
 * Finds out the face of a game: turns it on where nobody sees, lets it run as fast as it goes, and keeps the best of its first
 * screens, which is almost always the one with its name. It has a process of its own, for one game only: whatever happens in
 * there, the shelf does not feel it.
 */
public final class Painter extends Service {
  static final String DONE = "os.cloudpanels.play.CAPA", GOOD = "boa";
  /** Up to where it looks, and how often, in pictures of the game: about twenty seconds of it. */
  private static final int LAST = 1260, STEP = 42;

  /** A game begins: the tablet is all for it. Whatever was being painted is painted another day. */
  static void stop(Context c) {
    c.stopService(new Intent(c, Painter.class));
    List<android.app.ActivityManager.RunningAppProcessInfo> l = ((android.app.ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getRunningAppProcesses();
    if (l != null) for (android.app.ActivityManager.RunningAppProcessInfo i : l) if (i.processName.endsWith(":capas")) Process.killProcess(i.pid);
  }

  public IBinder onBind(Intent i) {
    return null;
  }

  public int onStartCommand(Intent i, int flags, int start) {
    if (i == null) {
      stopSelf();
      return START_NOT_STICKY;
    }
    new Thread("capa") {
      public void run() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND);
        String id = i.getStringExtra(Stage.ID);
        boolean good = false;
        try {
          good = paint(id, Machine.of(i.getStringExtra(Stage.MACHINE)), new File(i.getStringExtra(Stage.FILE)));
        } catch (Throwable e) {
          android.util.Log.w("duo", "capa", e);
        }
        sendBroadcast(new Intent(DONE).setPackage(getPackageName()).putExtra(Stage.ID, id).putExtra(GOOD, good));
        // The next one finds everything clean.
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
          stopSelf();
          Process.killProcess(Process.myPid());
        }, 120);
      }
    }.start();
    return START_NOT_STICKY;
  }

  private boolean paint(String id, Machine m, File game) throws Exception {
    String engine = m.engine(game, true);
    Games.watch(this, m, engine);
    Map<String, String> o = new HashMap<>();
    m.prepare(o);
    // All of it in this thread, that comes after everybody else.
    for (String part : new String[] {"gpu_thread_rendering", "drc_thread", "spu_thread"}) if (m.disc()) o.put("pcsx_rearmed_" + part, "disabled");
    if (m.disc()) o.put("pcsx_rearmed_cd_readahead", "0");
    for (Map.Entry<String, String> e : o.entrySet()) Engine.option(e.getKey(), e.getValue());
    File box = new File(getCacheDir(), "capa"), sys = new File(Game.root(this), "sistema");
    box.mkdirs();
    sys.mkdirs();
    if (Engine.open(getApplicationInfo().nativeLibraryDir + "/lib" + engine + ".so", game.getPath(), sys.getPath(), box.getPath()) != 0) return false;
    double[] f = new double[6];
    List<Bitmap> all = new ArrayList<>();
    List<Float> worth = new ArrayList<>();
    float most = 0;
    // A disc takes longer to say its name.
    int last = m.disc() ? LAST * 3 : LAST, step = m.disc() ? STEP * 2 : STEP;
    Engine.run(78, false);
    for (int n = 78; n < last; n += step) {
      Engine.run(step, false);
      Engine.facts(f);
      int w = (int) f[3], h = (int) f[4];
      if (w <= 0 || h <= 0) continue;
      Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
      if (!Engine.shot(b)) continue;
      float v = worth(b);
      if (v <= most * .8f) continue;
      most = Math.max(most, v);
      all.add(b);
      worth.add(v);
    }
    // The first one that is nearly as good as the best: further on come the scenes of the game itself.
    for (int i = 0; i < all.size(); i++)
      if (most > .08f && worth.get(i) >= most * .9f) {
        Moment.picture(new File(Game.root(this), "capas/" + id + ".jpg"), all.get(i));
        return true;
      }
    return false;
  }

  /** How much there is to see: many colours, and many places where one changes into another. */
  private static float worth(Bitmap b) {
    int w = b.getWidth(), h = b.getHeight(), edges = 0, seen = 0;
    int[] row = new int[w], before = new int[w];
    BitSet colors = new BitSet(4096);
    Map<Integer, int[]> many = new HashMap<>();
    for (int y = 0; y < h; y += 2) {
      b.getPixels(row, 0, w, 0, y, w, 1);
      for (int x = 1; x < w; x += 2) {
        int c = (row[x] >> 12 & 0xf00) | (row[x] >> 8 & 0xf0) | (row[x] >> 4 & 0xf);
        colors.set(c);
        int[] n = many.get(c);
        if (n == null) many.put(c, n = new int[1]);
        n[0]++;
        seen++;
        if (row[x] != row[x - 1] || y > 0 && row[x] != before[x]) edges++;
      }
      int[] t = before;
      before = row;
      row = t;
    }
    int top = 0;
    for (int[] n : many.values()) top = Math.max(top, n[0]);
    float plain = top / (float) seen; // One colour everywhere is an empty screen, whatever is written on it.
    // In only two or three colours, what has many edges is a page of words.
    int n = colors.cardinality();
    return (Math.min(24, n) / 24f * .45f + Math.min(.4f, edges / (float) seen) / .4f * .55f * Math.min(1, (n - 1) / 3f)) * (1 - Math.max(0, plain - .55f) * 1.7f);
  }
}
