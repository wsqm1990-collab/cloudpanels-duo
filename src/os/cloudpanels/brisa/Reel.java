package os.cloudpanels.brisa;

import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import os.cloudpanels.cloude.*;

/**
 * The drawing being made: after each stroke, a small picture goes to a file of its own beside the
 * drawing. Played back, or turned into a video, they show it growing.
 */
final class Reel {
  static final String EXT = ".filme";
  private static final int SIDE = 640, MOST = 900, KEEP = 28 * Work.M, PACE = 900;
  private final Atelier a;
  private final File file;
  private final HandlerThread thread = new HandlerThread("filme", android.os.Process.THREAD_PRIORITY_BACKGROUND);
  private final Handler hand;
  private Bitmap shot;
  private boolean busy, on = true, late;
  private long last;

  Reel(Atelier a) {
    this.a = a;
    file = of(a.d.file);
    thread.start();
    hand = new Handler(thread.getLooper());
  }

  static File of(File drawing) {
    return new File(drawing.getPath().replace(Work.EXT, EXT));
  }

  private final Runnable again = this::tick;

  /** Something changed on the sheet. */
  void tick() {
    if (!on || a.d == null || !a.p.getBoolean("filmar", true)) return;
    long now = SystemClock.uptimeMillis();
    if (busy || now - last < PACE) {
      // Never more than one a second; but the last stroke is never lost.
      if (!late) {
        late = true;
        a.handler.postDelayed(again, Math.max(60, PACE - (now - last)));
      }
      return;
    }
    late = false;
    last = now;
    Work d = a.d;
    float k = Math.min(1, SIDE / (float) Math.max(d.w, d.h));
    int w = Math.max(16, Math.round(d.w * k)) & ~1, h = Math.max(16, Math.round(d.h * k)) & ~1;
    try {
      if (shot == null || shot.getWidth() != w || shot.getHeight() != h) shot = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Engine.shrink(d.doc, 0, shot);
    } catch (OutOfMemoryError e) {
      return; // This one does not go.
    }
    busy = true;
    boolean paper = d.paper;
    hand.post(
        () -> {
          try {
            ByteArrayOutputStream b = new ByteArrayOutputStream(60000);
            if (!paper) {
              // Films have no holes.
              Bitmap flat = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
              flat.eraseColor(Color.WHITE);
              new Canvas(flat).drawBitmap(shot, 0, 0, null);
              flat.compress(Bitmap.CompressFormat.JPEG, 84, b);
              flat.recycle();
            } else shot.compress(Bitmap.CompressFormat.JPEG, 84, b);
            if (file.length() + b.size() > KEEP) thin(file);
            try (RandomAccessFile f = new RandomAccessFile(file, "rw")) {
              long end = f.length();
              f.seek(end);
              f.writeInt(b.size());
              f.write(b.toByteArray());
            }
          } catch (IOException | OutOfMemoryError e) {
            on = false; // No room: the drawing matters more than its film.
          }
          busy = false;
        });
  }

  void close() {
    on = false;
    a.handler.removeCallbacks(again);
    hand.post(thread::quit);
  }

  /** Where each picture starts, and how long it is. What was cut in the middle does not count. */
  static List<long[]> index(File f) {
    List<long[]> all = new ArrayList<>();
    try (RandomAccessFile r = new RandomAccessFile(f, "r")) {
      long at = 0, end = r.length();
      while (at + 4 < end) {
        r.seek(at);
        int n = r.readInt();
        if (n < 100 || n > 4 * Work.M || at + 4 + n > end) break;
        all.add(new long[] {at + 4, n});
        at += 4 + n;
      }
    } catch (IOException e) {
      return all;
    }
    return all;
  }

  /** Every other one goes, so that there is room for the rest of the story. */
  private static void thin(File f) throws IOException {
    List<long[]> all = index(f);
    File t = new File(f + ".part");
    byte[] b = new byte[0];
    try (RandomAccessFile in = new RandomAccessFile(f, "r");
        DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(t)))) {
      for (int i = 0; i < all.size(); i += 2) {
        int n = (int) all.get(i)[1];
        if (b.length < n) b = new byte[n];
        in.seek(all.get(i)[0]);
        in.readFully(b, 0, n);
        out.writeInt(n);
        out.write(b, 0, n);
      }
    }
    if (!t.renameTo(f)) t.delete();
  }

  private static Bitmap at(RandomAccessFile r, long[] x, Bitmap room) throws IOException {
    byte[] b = new byte[(int) x[1]];
    r.seek(x[0]);
    r.readFully(b);
    BitmapFactory.Options o = new BitmapFactory.Options();
    o.inPreferredConfig = Bitmap.Config.ARGB_8888;
    o.inMutable = true;
    o.inBitmap = room;
    o.inSampleSize = 1;
    try {
      return BitmapFactory.decodeByteArray(b, 0, b.length, o);
    } catch (IllegalArgumentException other) {
      o.inBitmap = null; // Of another size: the sheet was cut since then.
      return BitmapFactory.decodeByteArray(b, 0, b.length, o);
    }
  }

  /** Writes the film: all of it, or in half a minute. Not on the main thread. */
  static boolean film(File reel, File to, boolean gif, boolean brief, Out.Step step) throws IOException {
    List<long[]> all = index(reel);
    if (all.isEmpty()) return false;
    int fps = gif ? 10 : 24, most = brief ? (gif ? 90 : 24 * 28) : gif ? 200 : MOST * 2;
    float jump = Math.max(1, all.size() / (float) most);
    int n = Math.max(1, (int) Math.ceil(all.size() / jump)), w = 0, h = 0;
    long film = 0;
    boolean ok = false;
    Bitmap room = null, sheet = null;
    try (RandomAccessFile r = new RandomAccessFile(reel, "r")) {
      // In the shape of the last one, which is how the drawing is.
      Bitmap end = at(r, all.get(all.size() - 1), null);
      if (end == null) return false;
      float k = gif ? Math.min(1, 420f / Math.max(end.getWidth(), end.getHeight())) : 1;
      w = Math.max(16, Math.round(end.getWidth() * k)) & ~1;
      h = Math.max(16, Math.round(end.getHeight() * k)) & ~1;
      sheet = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
      Canvas c = new Canvas(sheet);
      Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
      film = Engine.filmOpen(to.getPath(), w, h, fps, gif);
      if (film == 0) throw new IOException();
      // Slow ones last longer: a short story is not over in a blink.
      int each = gif ? 1 : all.size() < 60 ? 3 : all.size() < 150 ? 2 : 1;
      for (int i = 0; i < n; i++) {
        int j = i == n - 1 ? all.size() - 1 : Math.min(all.size() - 1, (int) (i * jump));
        Bitmap b = at(r, all.get(j), room);
        if (b == null) continue;
        room = b;
        sheet.eraseColor(Color.WHITE);
        float s = Math.min(w / (float) b.getWidth(), h / (float) b.getHeight());
        c.save();
        c.translate((w - b.getWidth() * s) / 2, (h - b.getHeight() * s) / 2);
        c.scale(s, s);
        c.drawBitmap(b, 0, 0, s == 1 ? null : p);
        c.restore();
        if (!Engine.filmShot(film, sheet, i == n - 1 ? fps * 2 : each)) throw new IOException();
        if (!step.at(i + 1, n)) return false;
      }
      ok = true;
    } finally {
      if (film != 0 && !Engine.filmClose(film, ok)) ok = false;
      if (!ok) to.delete();
    }
    return ok;
  }

  // ---- Playing it ----------------------------------------------------------------------------------

  /** Over the whole studio: it plays by itself, and the finger goes back and forth in it. */
  void play() {
    hand.post(() -> {
      List<long[]> all = index(file);
      a.handler.post(() -> {
        if (a.ended) return;
        if (all.size() < 2) a.k.toast(T.s("The film starts when you draw. Make a few strokes and come back here."));
        else new Player(all).show();
      });
    });
  }

  private final class Player extends FrameLayout {
    private final List<long[]> all;
    private final ImageView view;
    private final Kit.Slider bar;
    private final ImageView go;
    private volatile int now;
    private volatile boolean run = true, gone;
    private volatile int wanted = -1;
    private Bitmap shown, spare;

    Player(List<long[]> all) {
      super(a);
      this.all = all;
      Kit k = a.k;
      setBackgroundColor(0xff0b1118);
      setClickable(true);
      view = new ImageView(a);
      view.setScaleType(ImageView.ScaleType.FIT_CENTER);
      // Between the two bars, so that nothing is written over a white sheet.
      LayoutParams between = new LayoutParams(-1, -1);
      between.setMargins(0, k.dp(60), 0, k.dp(66));
      addView(view, between);
      LinearLayout top = k.pad(k.row(), 8, 6);
      k.add(top, k.icon("close", T.s("Close the film"), this::end), 48, 48);
      k.gap(top, 6);
      k.add(top, k.strong(T.s("The drawing being made"), 16, Ink.TEXT), 0, -2, 1);
      addView(top, new LayoutParams(-1, -2, Gravity.TOP));
      LinearLayout low = k.pad(k.row(), 10, 8, 16, 14);
      go = k.icon("pause", T.s("Play or stop"), 26, Ink.TEXT, 0, () -> {
        if (!run && now >= all.size() - 1) now = 0;
        run = !run;
        sign();
      });
      k.add(low, go, 52, 48);
      bar = k.slider(T.s("Film"), 0, all.size() - 1, 0, (n, up) -> {
        run = false;
        wanted = n;
        sign();
      });
      k.add(low, bar, 0, 44, 1);
      addView(low, new LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    private void sign() {
      go.setImageDrawable(a.k.glyph(run ? "pause" : "play", 26, Ink.TEXT));
    }

    void show() {
      a.quiet();
      a.over.addView(this, new LayoutParams(-1, -1));
      a.player = this::end;
      new Thread(this::roll, "filme-tela").start();
    }

    private void roll() {
      // A long story goes faster, so that it does not take more than some forty seconds.
      long gap = Math.max(33, Math.min(120, 40000 / all.size()));
      int jump = Math.max(1, Math.round(33f * all.size() / 40000));
      try (RandomAccessFile r = new RandomAccessFile(file, "r")) {
        while (!gone) {
          long t = SystemClock.uptimeMillis();
          int n = wanted;
          if (n >= 0) wanted = -1;
          else if (run) {
            n = now + jump;
            if (n >= all.size()) {
              n = all.size() - 1;
              if (now == n) {
                run = false;
                post(this::sign);
              }
            }
          } else {
            SystemClock.sleep(25);
            continue;
          }
          now = n;
          Bitmap b = at(r, all.get(n), spare);
          spare = null;
          if (b == null) continue;
          int at = n;
          post(() -> {
            if (gone) return;
            view.setImageBitmap(b);
            view.invalidate();
            spare = shown == b ? null : shown;
            shown = b;
            if (run) bar.set(at);
          });
          SystemClock.sleep(Math.max(4, gap - (SystemClock.uptimeMillis() - t)));
        }
      } catch (IOException | OutOfMemoryError e) {
        gone = true;
      }
    }

    void end() {
      if (gone && getParent() == null) return;
      gone = true;
      a.over.removeView(this);
      a.player = null;
    }
  }
}
