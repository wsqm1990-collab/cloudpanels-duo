package os.cloudpanels.reader;

import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import java.util.*;

/**
 * O leitor de QR com quadros como os da câmera do Tab 3: 3 MP, sem foco. Uma lente simples, focada a
 * 70 cm, olha o celular de várias distâncias; a tela pode estar estourada, torta e granulada.
 */
public final class QRCheck {
  static final String LINK = "https://mega.nz/folder/Ensaio01#kWCVC6DQZyrRHE6CCbQYhg";
  static final double HFOV = Math.toRadians(55), HOLE = 2.7e-3 / 2.6, FOCUS = .70;
  static final int SENSOR = 2048;

  /** cm de distância, quadro w x h com o sensor aproximado, vezes de luz além do certo, graus. */
  static byte[] frame(ByteMatrix code, double cm, int w, int h, double zoom, double light, double turn, double grain, Random r) {
    int n = code.getWidth(), margin = 4;
    double card = 6.6, view = 2 * cm * Math.tan(HFOV / 2) / zoom, perCm = w / view, cell = card / (n + 2 * margin);
    int side = Math.min(w, h), left = (w - side) / 2;
    float[] scene = new float[side * side];
    double c = Math.cos(Math.toRadians(turn)), s = Math.sin(Math.toRadians(turn));
    int fine = 2;
    double mean = 0;
    for (int y = 0; y < side; y++)
      for (int x = 0; x < side; x++) {
        double sum = 0;
        for (int j = 0; j < fine; j++)
          for (int i = 0; i < fine; i++) {
            double u = (x + (i + .5) / fine - side / 2.0) / perCm, v = (y + (j + .5) / fine - side / 2.0) / perCm;
            double a = u * c - v * s, b = u * s + v * c;
            int p = (int) Math.floor((a + card / 2) / cell) - margin, q = (int) Math.floor((b + card / 2) / cell) - margin;
            boolean in = Math.abs(a) < card / 2 && Math.abs(b) < card / 2;
            sum += in ? (p >= 0 && q >= 0 && p < n && q < n && code.get(p, q) == 1 ? .01 : 1) : Math.abs(a) < 3.6 && Math.abs(b) < 7.6 ? .012 : .03;
          }
        scene[y * side + x] = (float) (sum / fine / fine);
        mean += sum / fine / fine;
      }
    mean /= side * side;
    // O disco de desfoque da lente, em pontos do quadro, mais a nitidez de uma câmera barata.
    double blur = HOLE * Math.abs(1 / (cm / 100) - 1 / FOCUS) / HFOV * w * zoom / 2;
    blur = Math.hypot(blur, .9 * w * zoom / SENSOR);
    int k = (int) Math.ceil(blur) + 1;
    float[] kernel = new float[(2 * k + 1) * (2 * k + 1)];
    float total = 0;
    for (int j = -k, i0 = 0; j <= k; j++)
      for (int i = -k; i <= k; i++, i0++) total += kernel[i0] = (float) Math.max(0, Math.min(1, blur + .5 - Math.hypot(i, j)));
    byte[] out = new byte[w * h * 3 / 2];
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out[y * w + x] = (byte) 48;
    for (int y = 0; y < side; y++)
      for (int x = 0; x < side; x++) {
        float sum = 0;
        for (int j = -k, i0 = 0; j <= k; j++) {
          int b = Math.max(0, Math.min(side - 1, y + j)) * side;
          for (int i = -k; i <= k; i++, i0++) if (kernel[i0] > 0) sum += kernel[i0] * scene[b + Math.max(0, Math.min(side - 1, x + i))];
        }
        double v = (sum / total + mean * .04) * light;
        v = 255 * Math.pow(Math.min(1, v), 1 / 2.2) + r.nextGaussian() * grain;
        out[y * w + left + x] = (byte) Math.max(0, Math.min(255, Math.round(v)));
      }
    return out;
  }

  public static void main(String[] args) throws Exception {
    Random r = new Random(4);
    ByteMatrix code = Encoder.encode(LINK, ErrorCorrectionLevel.M).getMatrix();
    // As mesmas maneiras de QRScan.WAYS, e a luz que ele pede a cada volta: normal, menos 1 e menos 2 EV.
    int[][] ways = {{1280, 720, 175}, {800, 600, 150}};
    double[] cm = {15, 20, 25, 30, 35, 40, 50};
    double[][] rooms = {{1, 3, 3}, {1, -12, 7}, {2, 5, 4}, {4, 3, 4}, {8, -4, 4}};
    String[] names = {"boa luz", "granulada e torta", "clara demais", "estourada", "muito estourada"};
    int read = 0, all = 0;
    for (int m = 0; m < rooms.length; m++) {
      StringBuilder line = new StringBuilder();
      for (double d : cm) {
        String got = null;
        int look = 0;
        search:
        for (int[] way : ways)
          for (int ev = 0; ev < 3; ev++)
            for (int again = 0; again < 3; again++, look++) {
              byte[] f = frame(code, d, way[0], way[1], way[2] / 100.0, rooms[m][0] / (1 << ev), rooms[m][1], rooms[m][2], r);
              got = QREye.find(f, way[0], way[1], look);
              if (got != null) break search;
            }
        if (got != null && !got.equals(LINK)) throw new AssertionError("leu outra coisa: " + got);
        all++;
        if (got != null) read++;
        line.append(String.format("  %.0f cm: %s", d, got == null ? "não" : (look + 1) + "º quadro"));
      }
      System.out.println("   " + names[m] + line);
    }
    byte[] nothing = new byte[1280 * 720 * 3 / 2];
    r.nextBytes(nothing);
    for (int i = 0; i < 3; i++) if (QREye.find(nothing, 1280, 720, i) != null) throw new AssertionError("achou QR em chuvisco");
    if (QREye.find(new byte[10], 1280, 720, 0) != null || QREye.find(null, 1280, 720, 0) != null) throw new AssertionError("quadro incompleto");
    if (read < all * .9) throw new AssertionError("leu só " + read + " de " + all);
    System.out.println("QR ok: lido em " + read + " de " + all + " situações de uma câmera sem foco");
  }
}
