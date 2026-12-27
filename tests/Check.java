package os.cloudpanels.reader;

import android.graphics.*;
import java.io.*;
import java.util.*;

/** Only for the emulator. No personal files, accounts or network calls. */
public class Check {
  static int n = 0;

  static void test(boolean condition, String why) throws Exception {
    if (!condition) throw new Exception("FAIL " + why);
    System.out.println("PASS " + (++n) + " " + why);
  }

  static byte[] contents(String file) throws Exception {
    return ArchiveIndex.read(new FileInputStream(new File("/data/local/tmp", file)), 4000000);
  }

  static class Fixture extends CloudBase {
    final Cloud mega;
    final byte[] data;

    Fixture() throws Exception {
      data = contents("localfixture.dat");
      mega =
          new Cloud(
              null, "TESTONLY", "Sample.cbz", "Test", data.length, contents("testfile.local"));
    }

    public long size() {
      return data.length;
    }

    public byte[] part(long start, int len) throws Exception {
      int s = (int) start;
      return mega.decodeRange(Arrays.copyOfRange(data, s - s % 16, s + len), start, len);
    }
  }

  abstract static class CloudBase implements ArchiveIndex.Source {}

  public static void main(String[] args) throws Exception {
    String path = "/data/local/tmp/";
    File local = new File(path, "Lumen.cbz");
    ArchiveIndex ref = new ArchiveIndex(new ArchiveIndex.Local(local), false);
    test(ref.count() == 3, "CBZ index");
    test(ArchiveIndex.order("Page 2", "Page 10") < 0, "natural sort");
    test(ArchiveIndex.norm("Edição #1").equals("edicao #1"), "accent folding");
    test(
        ArchiveIndex.image("02/pg.JPG") && !ArchiveIndex.image("__MACOSX/._pg.png"),
        "archive filtering");
    test(
        Cloud.valid("test.pdf") && Cloud.valid("test.cbr") && Cloud.valid("test.cbz"),
        "cloud format allowlist");
    test(!ArchiveIndex.supported("app.apk"), "library format allowlist");
    try {
      Cloud.list("https://example.org/");
      throw new AssertionError("unexpected URL");
    } catch (IOException ok) {
      test(true, "invalid domain refused");
    }
    for (String name : new String[] {"compressed.cbz", "test.cbt"}) {
      ArchiveIndex item =
          new ArchiveIndex(new ArchiveIndex.Local(new File(path, name)), name.endsWith("cbt"));
      for (int i = 0; i < 3; i++)
        test(Arrays.equals(ref.bytes(i), item.bytes(i)), name + " page " + (i + 1));
    }
    byte[] art = ref.bytes(1);
    Bitmap bm = BitmapFactory.decodeByteArray(art, 0, art.length);
    ArrayList<RectF> l = Panels.detect(bm, false), r = Panels.detect(bm, true);
    test(l.size() == 4 && r.size() == 4, "four panels");
    test(
        l.get(1).centerX() < l.get(2).centerX() && r.get(1).centerX() > r.get(2).centerX(),
        "manga order");
    byte[] src = contents("Lumen.cbz");
    Fixture loader = new Fixture();
    test(
        Arrays.equals(loader.part(59, 29), Arrays.copyOfRange(src, 59, 88)),
        "MEGAjs partial range at a non-block offset");
    ArchiveIndex archive = new ArchiveIndex(loader, false);
    for (int i = 0; i < 3; i++)
      test(Arrays.equals(ref.bytes(i), archive.bytes(i)), "MEGAjs page " + (i + 1));
    try {
      new ArchiveIndex(new ArchiveIndex.Local(new File(path, "localfixture.dat")), false);
      throw new AssertionError("bad input");
    } catch (IOException expected) {
      test(true, "invalid ZIP rejected");
    }
    String folder = "https://mega.nz/folder/TestHQ01#AAAAAAAAAAAAAAAAAAAAAA";
    test(Cloud.normalize("\ufeff" + folder + "\r\n").equals(folder), "TXT with BOM");
    test(
        Cloud.normalize(folder.replace("/folder/TestHQ01#", "/#F!TestHQ01!")).equals(folder),
        "classic folder");
    test(
        Cloud.normalize("https://mega.nz/file/TestHQ01#AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA")
            .contains("/file/"),
        "file link");
    try {
      Cloud.normalize(folder + "A");
      throw new AssertionError("short key");
    } catch (IOException e) {
      test(true, "invalid folder key length");
    }
    Bitmap code = BitmapFactory.decodeFile(path + "testqr.png");
    int w = code.getWidth(), h = code.getHeight();
    int[] pixels = new int[w * h];
    code.getPixels(pixels, 0, w, 0, 0, w, h);
    byte[] yuv = new byte[w * h * 3 / 2];
    for (int i = 0; i < pixels.length; i++) yuv[i] = (byte) (pixels[i] & 255);
    test(folder.equals(QRScan.decode(yuv, w, h)), "QR from HTML phone generator");
    RarStoreCheck.main(new String[0]);
    System.out.println("OK " + n);
  }
}
