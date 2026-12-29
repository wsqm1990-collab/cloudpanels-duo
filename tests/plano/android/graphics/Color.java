package android.graphics;

public class Color {
  public static void colorToHSV(int c, float[] h) {
    float[] t = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
    h[0] = t[0] * 360;
    h[1] = t[1];
    h[2] = t[2];
  }

  public static int HSVToColor(float[] h) {
    return 0xff000000 | java.awt.Color.HSBtoRGB(h[0] / 360, h[1], h[2]);
  }
}
