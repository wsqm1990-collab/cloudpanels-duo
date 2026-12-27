package os.cloudpanels.reader;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.*;
import android.view.*;
import android.widget.*;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.ReaderException;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;
import java.io.IOException;
import java.util.List;

/** One-shot QR import. Frames and links are used only in memory. */
@SuppressWarnings("deprecation")
public final class QRScan extends Activity implements SurfaceHolder.Callback {
  private static final int PERMISSION = 72;
  private final HandlerThread thread = new HandlerThread("QR");
  private Handler worker;
  private SurfaceView preview;
  private FrameLayout stage;
  private TextView hint;
  private boolean resumed, requesting, available, done;
  private volatile int generation;
  private int rotation = -1;
  private int aspectW, aspectH;
  // Camera, focus and decoding are confined to the camera callback thread.
  private Camera camera;
  private boolean focus;
  private long nextFocus;

  static String decode(byte[] yuv, int w, int h) {
    try {
      return readFrame(yuv, w, h);
    } catch (IOException badLink) {
      return null;
    }
  }

  private static String readFrame(byte[] yuv, int w, int h) throws IOException {
    if (w < 21 || h < 21 || yuv == null || (long) w * h > yuv.length) return null;
    PlanarYUVLuminanceSource plane = new PlanarYUVLuminanceSource(yuv, w, h, 0, 0, w, h, false);
    String value;
    try {
      value = new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(plane))).getText();
    } catch (ReaderException | RuntimeException unreadable) {
      return null;
    }
    if (value == null) return null;
    return Cloud.normalize(value);
  }

  private int dp(int n) {
    return Math.round(getResources().getDisplayMetrics().density * n);
  }

  private TextView text(String value, int sp, int color, boolean strong) {
    TextView t = new TextView(this);
    t.setText(value);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setTypeface(Typeface.createFromAsset(getAssets(), strong ? "bold.ttf" : "regular.ttf"));
    t.setGravity(Gravity.CENTER);
    return t;
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow()
        .addFlags(
            WindowManager.LayoutParams.FLAG_SECURE
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    thread.start();
    worker = new Handler(thread.getLooper());
    LinearLayout screen = new LinearLayout(this);
    screen.setOrientation(LinearLayout.VERTICAL);
    screen.setBackgroundColor(0xff091422);
    LinearLayout top = new LinearLayout(this);
    top.setPadding(dp(14), dp(8), dp(14), dp(8));
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = text("‹  Voltar", 16, 0xfff7f8f4, true);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xff1a3047);
    bg.setCornerRadius(dp(13));
    back.setBackground(bg);
    back.setOnClickListener(v -> onBackPressed());
    top.addView(back, dp(91), dp(46));
    TextView title = text("Ler QR do MEGA", 19, 0xffc6f65a, true);
    top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    screen.addView(top, -1, -2);
    stage = new FrameLayout(this);
    stage.setBackgroundColor(Color.BLACK);
    preview = new SurfaceView(this);
    stage.addView(preview, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    screen.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
    hint =
        text(
            "Mostre o código inteiro na tela do celular. Comece a uns 25 cm e ajuste a distância.",
            16,
            0xffe4efff,
            false);
    hint.setPadding(dp(20), dp(12), dp(20), dp(12));
    screen.addView(hint, -1, -2);
    stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fit());
    preview.getHolder().addCallback(this);
    setContentView(screen);
  }

  private void fit() {
    if (aspectW < 1 || stage.getWidth() < 1 || stage.getHeight() < 1) return;
    float s = Math.min(stage.getWidth() / (float) aspectW, stage.getHeight() / (float) aspectH);
    int w = Math.round(aspectW * s), h = Math.round(aspectH * s);
    if (preview.getLayoutParams().width != w || preview.getLayoutParams().height != h)
      preview.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    begin();
  }

  @Override
  protected void onPause() {
    resumed = false;
    stop();
    super.onPause();
  }

  @Override
  protected void onDestroy() {
    done = true;
    stop();
    thread.quitSafely();
    super.onDestroy();
  }

  @Override
  public void onConfigurationChanged(Configuration cfg) {
    super.onConfigurationChanged(cfg);
    begin();
  }

  @Override
  public void surfaceCreated(SurfaceHolder h) {
    available = true;
    begin();
  }

  @Override
  public void surfaceChanged(SurfaceHolder h, int format, int w, int height) {
    begin();
  }

  @Override
  public void surfaceDestroyed(SurfaceHolder h) {
    available = false;
    stop();
  }

  @Override
  public void onRequestPermissionsResult(int id, String[] names, int[] result) {
    if (id != PERMISSION) return;
    requesting = false;
    if (result.length > 0 && result[0] == PackageManager.PERMISSION_GRANTED) begin();
    else finishScan(null, "Permita o acesso à câmera ou use o link em TXT.");
  }

  @Override
  public void onBackPressed() {
    finishScan(null, null);
  }

  private void finishScan(String link, String error) {
    if (done) return;
    done = true;
    stop();
    if (link != null) setResult(RESULT_OK, new Intent().putExtra("link", link));
    else if (error != null) setResult(RESULT_CANCELED, new Intent().putExtra("erro", error));
    else setResult(RESULT_CANCELED);
    finish();
  }

  private void result(int g, String link, String error) {
    runOnUiThread(
        () -> {
          if (generation == g) finishScan(link, error);
        });
  }

  private void begin() {
    if (done || !resumed || !available || requesting) return;
    if (Build.VERSION.SDK_INT >= 23
        && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
      requesting = true;
      requestPermissions(new String[] {Manifest.permission.CAMERA}, PERMISSION);
      return;
    }
    int angle = getWindowManager().getDefaultDisplay().getRotation() * 90;
    if (rotation == angle) return;
    stop();
    rotation = angle;
    final int g = generation;
    SurfaceHolder holder = preview.getHolder();
    worker.post(() -> startCamera(holder, g, angle));
  }

  private void stop() {
    generation++;
    rotation = -1;
    if (worker == null) return;
    worker.removeCallbacksAndMessages(null);
    worker.post(this::release);
  }

  private void release() {
    Camera old = camera;
    camera = null;
    if (old == null) return;
    try {
      old.setPreviewCallback(null);
    } catch (RuntimeException ignored) {
    }
    try {
      old.stopPreview();
    } catch (RuntimeException ignored) {
    }
    try {
      old.release();
    } catch (RuntimeException ignored) {
    }
  }

  private void startCamera(SurfaceHolder holder, int g, int angle) {
    if (g != generation) return;
    try {
      Camera.CameraInfo info = new Camera.CameraInfo();
      int id = 0, n = Camera.getNumberOfCameras();
      for (; id < n; id++) {
        Camera.getCameraInfo(id, info);
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) break;
      }
      if (id == n) {
        result(g, null, "Não encontrei a câmera traseira. Use a opção de importar o link.");
        return;
      }
      camera = Camera.open(id);
      if (g != generation) {
        release();
        return;
      }
      final int turn = (info.orientation - angle + 360) % 360;
      camera.setDisplayOrientation(turn);
      Camera.Parameters p = camera.getParameters();
      Camera.Size size = null;
      long best = Long.MAX_VALUE;
      for (Camera.Size s : p.getSupportedPreviewSizes()) {
        long score = Math.abs((long) s.width * s.height - 800L * 600);
        if (score < best) {
          best = score;
          size = s;
        }
      }
      if (size != null) p.setPreviewSize(size.width, size.height);
      p.setPreviewFormat(ImageFormat.NV21);
      List<String> modes = p.getSupportedFocusModes();
      String mode = null;
      if (modes != null)
        for (String name :
            new String[] {
              Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE,
              Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO,
              Camera.Parameters.FOCUS_MODE_AUTO
            }) {
          if (modes.contains(name)) {
            mode = name;
            break;
          }
        }
      if (mode != null) p.setFocusMode(mode);
      try {
        camera.setParameters(p);
      } catch (RuntimeException unsupported) {
        // Some legacy cameras reject a reported preferred size. Keep their defaults.
      }
      p = camera.getParameters();
      focus = Camera.Parameters.FOCUS_MODE_AUTO.equals(p.getFocusMode());
      nextFocus = 0;
      Camera.Size actual = p.getPreviewSize();
      int width = actual.width, height = actual.height;
      if (p.getPreviewFormat() != ImageFormat.NV21 || (long) width * height > 4 * 1024 * 1024)
        throw new IOException();
      runOnUiThread(
          () -> {
            if (generation != g) return;
            aspectW = turn % 180 == 0 ? width : height;
            aspectH = turn % 180 == 0 ? height : width;
            fit();
          });
      camera.setErrorCallback(
          (code, c) -> result(g, null, "A câmera parou. Tente abrir o leitor de QR novamente."));
      camera.setPreviewDisplay(holder);
      camera.startPreview();
      next(g, width, height);
    } catch (Exception | OutOfMemoryError e) {
      release();
      result(
          g,
          null,
          "Não consegui abrir a câmera. Feche outros apps que a usam ou importe o link em TXT.");
    }
  }

  private void next(int g, int width, int height) {
    if (generation != g || camera == null) return;
    if (focus && SystemClock.uptimeMillis() >= nextFocus) {
      nextFocus = SystemClock.uptimeMillis() + 2200;
      try {
        camera.autoFocus((ok, c) -> {});
      } catch (RuntimeException ignored) {
      }
    }
    try {
      camera.setOneShotPreviewCallback(
          (data, c) -> {
            if (g != generation || c != camera) return;
            try {
              String link = readFrame(data, width, height);
              if (link != null) {
                result(g, link, null);
                return;
              }
              worker.postDelayed(() -> next(g, width, height), 180);
            } catch (IOException invalid) {
              result(
                  g,
                  null,
                  "O QR precisa conter um link completo do MEGA com a chave da pasta ou do"
                      + " arquivo.");
            } catch (OutOfMemoryError low) {
              result(g, null, "Memória insuficiente para ler o QR. Use o link em TXT.");
            }
          });
    } catch (RuntimeException failure) {
      result(g, null, "Falha ao ler a câmera. Tente novamente ou use o link em TXT.");
    }
  }
}
