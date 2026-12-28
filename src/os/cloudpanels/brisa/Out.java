package os.cloudpanels.brisa;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import os.cloudpanels.cloude.*;

/** Drawings that leave the studio: as pictures, with their layers, as films. */
public final class Out {
  public static final int PNG = 0, JPG = 1, PSD = 2, PROJECT = 3, PDF = 4, LAYERS = 5, GIF = 6, FILM = 7, BRIEF = 8, REELGIF = 9, MP4 = 10;
  public static final int ASKED = Atelier.EXPORT;
  private static final String[] ENDS = {".png", ".jpg", ".psd", Work.EXT, ".pdf", "", ".gif", ".mp4", ".mp4", ".gif", ".mp4"};
  private static final String[] TYPES = {"image/png", "image/jpeg", "image/vnd.adobe.photoshop", "application/octet-stream", "application/pdf", "", "image/gif", "video/mp4", "video/mp4", "image/gif", "video/mp4"};
  static final String FOLDER = "CLOUDE OS";

  /** How far it went. False: he does not want it any more. */
  public interface Step {
    boolean at(int part, int of);
  }

  public interface Maker {
    /** Writes the file. False: he gave up. Not on the main thread. */
    boolean to(File f, Step step) throws Exception;
  }

  /** What waits for him to say where it goes, on the newer tablets. */
  private static File waiting;

  private Out() {}

  /** The drawing that is open. */
  static void make(Atelier a, int kind) {
    a.quiet();
    a.save(
        () -> {
          if (a.ended || a.d == null) return;
          if (kind == LAYERS) layers(a);
          else place(a, a.k, a.io, a.d.title, kind, (f, step) -> write(a, kind, f, step));
        });
  }

  private static boolean write(Atelier a, int kind, File f, Out.Step step) throws Exception {
    Work d = a.d;
    switch (kind) {
      case PNG: {
        long copy = Engine.copy(d.doc, 0);
        if (copy == 0) throw new OutOfMemoryError();
        try {
          return Engine.png(copy, d.w, d.h, f.getPath());
        } finally {
          Engine.pieceFree(copy);
        }
      }
      case JPG: {
        Bitmap b = flat(d);
        try (FileOutputStream o = new FileOutputStream(f)) {
          return b.compress(Bitmap.CompressFormat.JPEG, 94, o);
        } finally {
          b.recycle();
        }
      }
      case PSD:
        Psd.write(d, f, step);
        return true;
      case PROJECT:
        try (FileInputStream in = new FileInputStream(d.file);
            FileOutputStream o = new FileOutputStream(f)) {
          Work.copy(in, o, Long.MAX_VALUE);
        }
        return true;
      case PDF: {
        Bitmap b = flat(d);
        PdfDocument p = new PdfDocument();
        try (FileOutputStream o = new FileOutputStream(f)) {
          // As large as an A4 leaves, in the shape of the sheet.
          float k = Math.min(595f / d.w, 842f / d.h);
          int w = Math.max(1, Math.round(d.w * k)), h = Math.max(1, Math.round(d.h * k));
          PdfDocument.Page page = p.startPage(new PdfDocument.PageInfo.Builder(w, h, 1).create());
          page.getCanvas().drawBitmap(b, null, new RectF(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
          p.finishPage(page);
          p.writeTo(o);
        } finally {
          p.close();
          b.recycle();
        }
        return true;
      }
      case GIF:
      case MP4: return Frames.film(d, f, kind == GIF, step);
      case FILM: return Reel.film(Reel.of(d.file), f, false, false, step);
      case BRIEF: return Reel.film(Reel.of(d.file), f, false, true, step);
      case REELGIF: return Reel.film(Reel.of(d.file), f, true, true, step);
    }
    return false;
  }

  /** All the layers, over the paper or over white. */
  private static Bitmap flat(Work d) {
    Bitmap b = Bitmap.createBitmap(d.w, d.h, Bitmap.Config.ARGB_8888);
    if (d.paper) Engine.get(d.doc, 0, b);
    else Engine.some(d.doc, 0, d.layers.size(), Color.WHITE, b);
    return b;
  }

  private static String clean(String s) {
    String t = s.replaceAll("[^a-zA-Z0-9 À-ÿ_-]", " ").replaceAll(" +", " ").trim();
    return t.isEmpty() ? T.s("Drawing") : t.length() > 60 ? t.substring(0, 60).trim() : t;
  }

  static File folder(int kind) {
    String where = kind == PSD || kind == PROJECT || kind == PDF ? Environment.DIRECTORY_DOWNLOADS : kind == FILM || kind == BRIEF || kind == MP4 ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES;
    return new File(Environment.getExternalStoragePublicDirectory(where), FOLDER);
  }

  static String named(int kind) {
    return (kind == PSD || kind == PROJECT || kind == PDF ? "Download" : kind == FILM || kind == BRIEF || kind == MP4 ? "Movies" : "Pictures") + "/" + FOLDER;
  }

  private static File free(File folder, String base, String end) {
    File f = new File(folder, base + end);
    for (int n = 2; f.exists(); n++) f = new File(folder, base + " " + n + end);
    return f;
  }

  /** Makes the file and puts it where he finds it. */
  public static void place(Activity a, Kit k, Executor io, String title, int kind, Maker m) {
    boolean old = Build.VERSION.SDK_INT <= 22;
    String base = clean(title) + " " + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    boolean[] stop = {false};
    Handler h = new Handler();
    Kit.Sheet q = k.sheet(T.s("Exporting…"));
    TextView t = q.say(T.s("Preparing"));
    boolean[] over = {false};
    q.go(T.s("Cancel"), null, Kit.SECOND, () -> {});
    q.dialog.setCanceledOnTouchOutside(false);
    q.onClose = () -> stop[0] |= !over[0];
    q.show();
    Out.Step step = (n, of) -> {
      int part = of <= 0 ? 0 : Math.min(100, n * 100 / of);
      h.post(() -> t.setText(part + "%"));
      return !stop[0];
    };
    io.execute(
        () -> {
          File f = null, part = null;
          boolean ok = false;
          Throwable why = null;
          try {
            File folder = old ? folder(kind) : new File(a.getCacheDir(), "saida");
            Work.ok(folder.isDirectory() || folder.mkdirs());
            f = free(folder, base, ENDS[kind]);
            part = new File(f + ".part");
            ok = m.to(part, step) && !stop[0] && part.length() > 0 && part.renameTo(f);
          } catch (Throwable e) {
            why = e;
          }
          if (!ok && part != null) part.delete();
          File done = ok ? f : null;
          Throwable bad = why;
          h.post(
              () -> {
                over[0] = true;
                q.close();
                if (a.isDestroyed() || stop[0]) return;
                if (done == null) k.toast(bad instanceof OutOfMemoryError ? T.s("Not enough memory to export this. Close and open the drawing, then try again.") : T.s("Could not export. Check whether there is room on the tablet."));
                else if (old) told(a, k, done, kind);
                else ask(a, k, done, kind);
              });
        });
  }

  /** It is there, and may go on to another device. */
  private static void told(Activity a, Kit k, File f, int kind) {
    MediaScannerConnection.scanFile(a, new String[] {f.getPath()}, new String[] {TYPES[kind]}, null);
    Kit.Sheet q = k.sheet(T.s("Done"));
    q.say(T.s("{0}\n\nIt is in {1}, in the memory of the tablet.", f.getName(), named(kind)));
    q.go(T.s("Send to another device"), "share", Kit.MAIN, () -> send(a, k, Collections.singletonList(f), TYPES[kind]));
    q.go(T.s("Close"), null, Kit.SECOND, () -> {});
    q.show();
  }

  /** By Bluetooth, by e-mail, or by what else there is. */
  static void send(Activity a, Kit k, List<File> all, String type) {
    try {
      Intent i = new Intent(all.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE).setType(type.isEmpty() ? "image/png" : type.startsWith("application/octet") ? "*/*" : type);
      if (all.size() == 1) i.putExtra(Intent.EXTRA_STREAM, Uri.fromFile(all.get(0)));
      else {
        ArrayList<Uri> u = new ArrayList<>();
        for (File f : all) u.add(Uri.fromFile(f));
        i.putParcelableArrayListExtra(Intent.EXTRA_STREAM, u);
      }
      a.startActivity(Intent.createChooser(i, T.s("Send with")));
    } catch (RuntimeException none) {
      k.toast(T.s("The tablet has no way to send it. The file is still in the folder."));
    }
  }

  private static void ask(Activity a, Kit k, File f, int kind) {
    waiting = f;
    try {
      a.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(TYPES[kind]).putExtra(Intent.EXTRA_TITLE, f.getName()), Atelier.EXPORT);
    } catch (ActivityNotFoundException e) {
      k.toast(T.s("The device did not open the folder chooser."));
    }
  }

  static void finish(Atelier a, Uri to) {
    finish(a, a.k, a.io, to);
  }

  public static void finish(Activity a, Kit k, Executor io, Uri to) {
    File f = waiting;
    waiting = null;
    if (f == null) return;
    Handler h = new Handler();
    io.execute(
        () -> {
          boolean ok;
          try (InputStream in = new FileInputStream(f);
              OutputStream o = a.getContentResolver().openOutputStream(to, "w")) {
            Work.copy(in, o, Long.MAX_VALUE);
            ok = true;
          } catch (Exception e) {
            ok = false;
          }
          f.delete();
          boolean done = ok;
          h.post(() -> k.toast(done ? T.s("Exported") : T.s("Could not save it there.")));
        });
  }

  /** Each layer as a picture of its own, in a folder. */
  private static void layers(Atelier a) {
    if (Build.VERSION.SDK_INT > 22) {
      a.k.toast(T.s("On this Android, export as PSD to take the layers."));
      return;
    }
    Work d = a.d;
    Handler h = a.handler;
    a.busy(T.s("Exporting the layers…"));
    a.io.execute(
        () -> {
          List<File> all = new ArrayList<>();
          File in = free(folder(LAYERS), clean(d.title), "");
          boolean ok = in.mkdirs();
          for (int i = 0; ok && i < d.layers.size(); i++) {
            Work.Layer l = d.layers.get(i);
            File f = new File(in, String.format(Locale.US, "%02d ", i + 1) + clean(l.name) + ".png");
            long copy = Engine.copy(d.doc, l.id);
            ok = copy != 0 && Engine.png(copy, d.w, d.h, f.getPath());
            if (copy != 0) Engine.pieceFree(copy);
            all.add(f);
          }
          boolean done = ok;
          h.post(
              () -> {
                if (a.ended) return;
                a.idle();
                if (!done) {
                  a.k.toast(T.s("Could not export. Check whether there is room on the tablet."));
                  return;
                }
                String[] paths = new String[all.size()];
                for (int i = 0; i < paths.length; i++) paths[i] = all.get(i).getPath();
                MediaScannerConnection.scanFile(a, paths, null, null);
                Kit.Sheet q = a.k.sheet(T.s("Done"));
                q.say(T.s("{0} in {1}/{2}.", all.size() + (all.size() == 1 ? T.s(" layer") : T.s(" layers")), named(LAYERS), in.getName()));
                q.go(T.s("Send to another device"), "share", Kit.MAIN, () -> send(a, a.k, all, "image/png"));
                q.go(T.s("Close"), null, Kit.SECOND, () -> {});
                q.show();
              });
        });
  }
}
