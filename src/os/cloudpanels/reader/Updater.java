package os.cloudpanels.reader;

import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;
import os.cloudpanels.cloude.T;
import os.cloudpanels.cloude.Thrift;

/**
 * Looks for a newer CLOUDE OS in the page where it is published, brings it and hands it to Android,
 * which asks before installing and only accepts the same signature. No more passing it by Bluetooth.
 */
public final class Updater {
  private static final String LATEST = "https://api.github.com/repos/wsqm1990-collab/cloudpanels-duo/releases/latest";
  private static final String PAGE = "https://github.com/wsqm1990-collab/cloudpanels-duo/releases/", FILE = "CloudPanels_Duo_Lite.apk";

  public static final class Found {
    public String name = "";
    public int build;
    public long size;
    String url;
  }

  public interface Said {
    /** found: null when there is nothing newer. trouble: null when it worked. On the main thread. */
    void said(Found found, String trouble);
  }

  public interface Coming {
    void percent(int n);

    void ready(File apk, String trouble);
  }

  private Updater() {}

  /** Newer than this Android can install a file this way: only for tablets like this one. */
  public static boolean possible() {
    return Build.VERSION.SDK_INT < 24;
  }

  public static boolean online(Context c) {
    return Net.online(c);
  }

  public static void check(final Context c, final Said then) {
    SecureNet.init(c);
    final Handler main = new Handler(Looper.getMainLooper());
    new Thread("update") {
      public void run() {
        Found found = null;
        String bad = null;
        try {
          HttpsURLConnection h = open(LATEST);
          try {
            if (h.getResponseCode() != 404) {
              ArchiveIndex.check(h.getResponseCode() == 200);
              JSONObject o = new JSONObject(new String(ArchiveIndex.read(h.getInputStream(), 512 * 1024), "UTF-8"));
              found = newer(c, o);
            }
          } finally {
            h.disconnect();
          }
        } catch (Exception e) {
          try {
            // The other way goes to another address: when the first one is out of reach, this one may not be.
            if (Net.offline(e) && !Net.online(c)) bad = T.s("No internet at the moment.");
            else {
              if (Net.offline(e)) Thread.sleep(1500);
              found = page(c);
            }
          } catch (Exception again) {
            android.util.Log.w("duo", "atualização", again);
            bad = Net.offline(again) ? T.s("No internet at the moment.") : T.s("Could not check now. Try again in a few minutes.");
          }
        }
        final Found f = found;
        final String said = bad;
        main.post(() -> then.said(f, said));
      }
    }.start();
  }

  /**
   * The other way to the same answer: where the page of the last version leads. The first one only answers so many times in
   * an hour to each address of the internet, and some companies give the same address to many homes.
   */
  private static Found page(Context c) throws Exception {
    HttpsURLConnection h = one(PAGE + "latest", null);
    String tag;
    try {
      String to = h.getHeaderField("Location");
      ArchiveIndex.check(h.getResponseCode() / 100 == 3 && to != null && to.contains("/releases/tag/"));
      tag = to.substring(to.lastIndexOf('/') + 1);
    } finally {
      h.disconnect();
    }
    Found f = named(c, tag);
    if (f == null) return null;
    f.url = PAGE + "download/" + tag + "/" + FILE;
    // Its first byte comes with the size of all of it.
    h = open(f.url, "bytes=0-0");
    try {
      String all = h.getHeaderField("Content-Range");
      ArchiveIndex.check(h.getResponseCode() == 206 && all != null);
      f.size = Long.parseLong(all.substring(all.lastIndexOf('/') + 1));
    } finally {
      h.disconnect();
    }
    return f;
  }

  /** tag: v0.4.1-57, the version and the number of the build. Null: it is not newer than this one. */
  private static Found named(Context c, String tag) throws Exception {
    int dash = tag.lastIndexOf('-');
    Found f = new Found();
    f.name = tag.substring(tag.startsWith("v") ? 1 : 0, dash);
    f.build = 100 + Integer.parseInt(tag.substring(dash + 1));
    return f.build <= c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode ? null : f;
  }

  private static Found newer(Context c, JSONObject o) throws Exception {
    Found f = named(c, o.getString("tag_name"));
    if (f == null) return null;
    JSONArray files = o.getJSONArray("assets");
    for (int i = 0; i < files.length(); i++)
      if (files.getJSONObject(i).getString("name").equals(FILE)) {
        f.url = files.getJSONObject(i).getString("browser_download_url");
        f.size = files.getJSONObject(i).getLong("size");
        return f;
      }
    return null;
  }

  private static HttpsURLConnection open(String address) throws Exception {
    return open(address, null);
  }

  /** range: which part of the file. Null: all of it. */
  private static HttpsURLConnection open(String address, String range) throws Exception {
    for (int i = 0; i < 6; i++) {
      HttpsURLConnection h = one(address, range);
      if (h.getResponseCode() / 100 != 3) return h;
      address = new URL(h.getURL(), h.getHeaderField("Location")).toString();
      h.disconnect();
    }
    throw new IOException("http302");
  }

  /** One answer, wherever it leads. */
  private static HttpsURLConnection one(String address, String range) throws Exception {
    URL url = new URL(address);
    String host = url.getHost().toLowerCase(Locale.US);
    ArchiveIndex.check(
        url.getProtocol().equals("https")
            && (host.equals("github.com") || host.equals("api.github.com") || host.endsWith(".githubusercontent.com")));
    Thrift.reach();
    HttpsURLConnection h = (HttpsURLConnection) url.openConnection();
    h.setSSLSocketFactory(SecureNet.get());
    h.setConnectTimeout(12000);
    h.setReadTimeout(30000);
    h.setInstanceFollowRedirects(false);
    h.setUseCaches(false);
    h.setRequestProperty("User-Agent", "duo-lite");
    h.setRequestProperty("Accept-Encoding", "identity");
    if (range != null) h.setRequestProperty("Range", range);
    h.getResponseCode();
    return h;
  }

  /** Where the file waits for Android to install it: with the downloads or, when there is no way in there, in the app. */
  private static File place(Context c) {
    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "CloudPanels");
    if ((dir.isDirectory() || dir.mkdirs()) && dir.canWrite()) return dir;
    dir = new File(c.getFilesDir(), "versao");
    dir.mkdirs();
    dir.setExecutable(true, false);
    return dir;
  }

  /** A new version is on its way. */
  public static volatile boolean coming;

  public static void bring(final Context c, final Found f, final Coming then) {
    final Handler main = new Handler(Looper.getMainLooper());
    coming = true;
    new Thread("update") {
      public void run() {
        File dir = place(c);
        final File apk = new File(dir, "CloudPanels_Duo_Lite.apk"), part = new File(dir, "CloudPanels_Duo_Lite.apk.part");
        String bad = null;
        try {
          // The file, the copy that Android makes of it, and what it unpacks from there.
          if (Math.min(dir.getUsableSpace(), Environment.getDataDirectory().getUsableSpace()) < 4 * f.size) throw new IOException("space");
          HttpsURLConnection h = open(f.url);
          try (InputStream in = h.getInputStream();
              FileOutputStream out = new FileOutputStream(part)) {
            ArchiveIndex.check(h.getResponseCode() == 200);
            byte[] b = new byte[32768];
            long done = 0;
            int last = -1;
            for (int n; (n = in.read(b)) > 0; ) {
              out.write(b, 0, n);
              done += n;
              final int now = (int) (done * 100 / Math.max(1, f.size));
              if (now != last) main.post(() -> then.percent(Math.min(99, now)));
              last = now;
            }
            out.getFD().sync();
          } finally {
            h.disconnect();
          }
          ArchiveIndex.check(part.length() == f.size);
          boolean ours = ours(c, part);
          if (!ours) part.delete();
          else {
            apk.delete();
            ArchiveIndex.check(part.renameTo(apk));
            apk.setReadable(true, false);
          }
          if (!ours) bad = T.s("The file arrived, but it does not have this app's signature. Nothing was installed.");
        } catch (Exception e) {
          part.delete();
          bad =
              "space".equals(e.getMessage())
                  ? T.s("The tablet is almost out of room. The new version needs {0} MB free: delete something you no longer use and try again.", Math.round(4 * f.size / 1e6))
                  : Net.offline(e) ? T.s("The internet dropped halfway. Try again.") : T.s("The file did not arrive whole. Try again.");
        }
        final String said = bad;
        coming = false;
        main.post(() -> then.ready(said == null ? apk : null, said));
      }
    }.start();
  }

  /** The same app, by the same hand. */
  private static boolean ours(Context c, File apk) throws Exception {
    PackageManager pm = c.getPackageManager();
    PackageInfo that = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNATURES);
    PackageInfo me = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES);
    return that != null
        && that.packageName.equals(me.packageName)
        && that.versionCode > me.versionCode
        && that.signatures != null
        && Arrays.equals(that.signatures, me.signatures);
  }

  public static void install(Context c, File apk) {
    c.startActivity(
        new Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.fromFile(apk), "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  }
}
