package os.cloudpanels.reader;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import os.cloudpanels.cloude.Awake;
import os.cloudpanels.cloude.T;

/**
 * One-shot QR import. Frames and links are used only in memory. The camera of the Tab 3 has no focus
 * and is easily dazzled by a screen, so the light and the settings change until the code is read.
 */
@SuppressWarnings("deprecation")
public final class QRScan extends Activity implements SurfaceHolder.Callback {
  private static final int PERMISSION = 72;
  /** Points in a frame and how much closer, in hundredths. When one does not read, the next. */
  private static final int[][] WAYS = {{1280 * 720, 175}, {800 * 600, 150}};
  private static final long INSIST = 9000, LIGHT = 1500;
  private final HandlerThread thread = new HandlerThread("QR");
  private Handler worker;
  private SurfaceView preview;
  private Target target;
  private FrameLayout stage;
  private TextView hint;
  private boolean resumed, requesting, available, done;
  private Awake awake;
  private volatile int generation;
  private int rotation = -1;
  private int aspectW, aspectH;
  // Camera, focus and decoding are confined to the camera callback thread.
  private Camera camera;
  private boolean focus;
  private long nextFocus, nextWay, nextLight, first;
  private int way, light, looks, said, angle, turn;
  private boolean alone;
  private SurfaceHolder holder;

  /** The key of the assistant, instead of a link. */
  private boolean secret() {
    return getIntent().getBooleanExtra("chave", false);
  }

  private int dp(int n) {
    return Math.round(getResources().getDisplayMetrics().density * n);
  }

  private TextView text(String value, int sp, int color, boolean strong) {
    TextView t = new TextView(this);
    t.setText(value);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setTypeface(strong ? os.cloudpanels.cloude.Ink.semi(this) : os.cloudpanels.cloude.Ink.text(this));
    t.setGravity(Gravity.CENTER);
    return t;
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    Health.watch(this);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    awake = new Awake(this);
    thread.start();
    worker = new Handler(thread.getLooper());
    LinearLayout screen = new LinearLayout(this);
    screen.setOrientation(LinearLayout.VERTICAL);
    screen.setBackgroundColor(0xff0e151f);
    LinearLayout top = new LinearLayout(this);
    top.setPadding(dp(14), dp(8), dp(14), dp(8));
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView back = text(T.s("‹  Back"), 16, 0xfff3f5f8, true);
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xff243346);
    bg.setCornerRadius(dp(13));
    back.setBackground(bg);
    back.setOnClickListener(v -> onBackPressed());
    top.addView(back, dp(91), dp(46));
    TextView title = text(secret() ? T.s("Read the key's QR") : T.s("Read the MEGA QR"), 19, 0xffc5ef62, true);
    top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
    screen.addView(top, -1, -2);
    stage = new FrameLayout(this);
    stage.setBackgroundColor(Color.BLACK);
    preview = new SurfaceView(this);
    stage.addView(preview, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    target = new Target(this);
    stage.addView(target, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));
    screen.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
    hint =
        text(
            T.s("Fit the QR code on the phone into the frame. About 30 cm (12 inches) away, the camera sees it better."),
            16,
            0xffe4efff,
            false);
    hint.setPadding(dp(20), dp(12), dp(20), dp(12));
    hint.setMinLines(3);
    screen.addView(hint, -1, -2);
    stage.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> fit());
    preview.getHolder().addCallback(this);
    setContentView(screen);
  }

  private void fit() {
    if (aspectW < 1 || stage.getWidth() < 1 || stage.getHeight() < 1) return;
    float s = Math.min(stage.getWidth() / (float) aspectW, stage.getHeight() / (float) aspectH);
    int w = Math.round(aspectW * s), h = Math.round(aspectH * s);
    if (preview.getLayoutParams().width != w || preview.getLayoutParams().height != h) {
      preview.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
      target.setLayoutParams(new FrameLayout.LayoutParams(w, h, Gravity.CENTER));
    }
  }

  /** The square that is read, with the rest darker. */
  private static final class Target extends View {
    private final Paint shade = new Paint(), line = new Paint(Paint.ANTI_ALIAS_FLAG);

    Target(Activity a) {
      super(a);
      shade.setColor(0x99050c16);
      line.setColor(0xffc5ef62);
      line.setStyle(Paint.Style.STROKE);
      line.setStrokeCap(Paint.Cap.ROUND);
      line.setStrokeWidth(5 * a.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), side = Math.min(w, h) * .88f, x = (w - side) / 2, y = (h - side) / 2;
      float r = x + side, b = y + side, arm = side * .13f;
      c.drawRect(0, 0, w, y, shade);
      c.drawRect(0, b, w, h, shade);
      c.drawRect(0, y, x, b, shade);
      c.drawRect(r, y, w, b, shade);
      c.drawLines(
          new float[] {
            x, y, x + arm, y, x, y, x, y + arm, r, y, r - arm, y, r, y, r, y + arm,
            x, b, x + arm, b, x, b, x, b - arm, r, b, r - arm, b, r, b, r, b - arm
          },
          line);
    }
  }

  @Override
  protected void onResume() {
    super.onResume();
    resumed = true;
    awake.come();
    begin();
  }

  @Override
  public void onUserInteraction() {
    super.onUserInteraction();
    awake.touched();
  }

  @Override
  protected void onPause() {
    resumed = false;
    awake.leave();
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
    else finishScan(null, T.s("Allow access to the camera or use the link in a TXT."));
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
    int turned = getWindowManager().getDefaultDisplay().getRotation() * 90;
    if (rotation == turned) return;
    stop();
    rotation = turned;
    final int g = generation;
    SurfaceHolder on = preview.getHolder();
    worker.post(
        () -> {
          holder = on;
          angle = turned;
          startCamera(g);
        });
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

  private void startCamera(int g) {
    if (g != generation) return;
    try {
      Camera.CameraInfo info = new Camera.CameraInfo();
      int id = 0, n = Camera.getNumberOfCameras();
      for (; id < n; id++) {
        Camera.getCameraInfo(id, info);
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) break;
      }
      if (id == n) {
        result(g, null, T.s("I did not find the back camera. Use the option to import the link."));
        return;
      }
      camera = Camera.open(id);
      if (g != generation) {
        release();
        return;
      }
      turn = (info.orientation - angle + 360) % 360;
      camera.setDisplayOrientation(turn);
      camera.setErrorCallback(
          (code, c) -> result(g, null, T.s("The camera stopped. Try to open the QR reader again.")));
      camera.setPreviewDisplay(holder);
      first = SystemClock.uptimeMillis();
      roll(g);
    } catch (Exception | OutOfMemoryError e) {
      release();
      result(
          g,
          null,
          T.s("I could not open the camera. Close other apps that use it or import the link in a TXT."));
    }
  }

  /** Sets the camera in the way of the moment, and starts looking. */
  private void roll(int g) throws IOException {
    Camera.Parameters p = camera.getParameters();
    Camera.Size size = null;
    long best = Long.MAX_VALUE;
    for (Camera.Size s : p.getSupportedPreviewSizes()) {
      long score = Math.abs((long) s.width * s.height - WAYS[way][0]);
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
    closer(WAYS[way][1]);
    long now = SystemClock.uptimeMillis();
    light = 0;
    nextLight = now + LIGHT;
    nextWay = now + INSIST;
    p = camera.getParameters();
    focus = Camera.Parameters.FOCUS_MODE_AUTO.equals(p.getFocusMode());
    nextFocus = 0;
    Camera.Size actual = p.getPreviewSize();
    int width = actual.width, height = actual.height;
    if (p.getPreviewFormat() != ImageFormat.NV21 || (long) width * height > 4 * 1024 * 1024)
      throw new IOException();
    boolean upright = turn % 180 == 0;
    runOnUiThread(
        () -> {
          if (generation != g) return;
          aspectW = upright ? width : height;
          aspectH = upright ? height : width;
          fit();
        });
    camera.startPreview();
    next(g, width, height);
  }

  /** The other way, on the same open camera. If it does not take it, the first way, for good. */
  private void another(int g) {
    try {
      camera.stopPreview();
      way = (way + 1) % WAYS.length;
      roll(g);
    } catch (Exception | OutOfMemoryError refused) {
      way = 0;
      alone = true;
      release();
      startCamera(g);
    }
  }

  /** Bigger on the frame without coming nearer, where this camera is blind; light by the middle. */
  private void closer(int hundredths) {
    try {
      Camera.Parameters p = camera.getParameters();
      List<Integer> ratios = p.isZoomSupported() ? p.getZoomRatios() : null;
      if (ratios != null) {
        int at = 0;
        for (int i = 0; i < ratios.size(); i++) if (ratios.get(i) <= hundredths) at = i;
        p.setZoom(Math.min(at, p.getMaxZoom()));
      }
      if (p.getMinExposureCompensation() < 0) p.setExposureCompensation(0);
      if (p.getMaxNumMeteringAreas() > 0)
        p.setMeteringAreas(Collections.singletonList(new Camera.Area(new Rect(-300, -300, 300, 300), 1000)));
      camera.setParameters(p);
    } catch (RuntimeException without) {
      // Only an extra: the frame still comes.
    }
  }

  /** A bright phone turns white all over: ask for less light, then for less still, then as before. */
  private void dim() {
    light = (light + 1) % 3;
    try {
      Camera.Parameters p = camera.getParameters();
      int least = p.getMinExposureCompensation();
      float step = p.getExposureCompensationStep();
      if (least >= 0 || step <= 0) return;
      p.setExposureCompensation(Math.max(least, -Math.round(light / step)));
      camera.setParameters(p);
    } catch (RuntimeException without) {
      // Only an extra: the frame still comes.
    }
  }

  private void say(int g, String text) {
    runOnUiThread(
        () -> {
          if (generation == g) hint.setText(text);
        });
  }

  private void next(int g, int width, int height) {
    if (generation != g || camera == null) return;
    long now = SystemClock.uptimeMillis();
    if (said == 0 && now - first > 8000) {
      said = 1;
      say(g, T.s("I have not read it yet. Turn up the phone's brightness, hold it steady and change the distance a little."));
    } else if (said == 1 && now - first > 26000) {
      said = 2;
      say(g, T.s("If the camera does not help, CloudPanels_QR on your phone also makes MEGA.txt: send it by Bluetooth and use MEGA link in a TXT file.~2"));
    }
    if (now >= nextWay && !alone) {
      another(g);
      return;
    }
    if (now >= nextLight) {
      nextLight = now + LIGHT;
      dim();
    }
    if (focus && now >= nextFocus) {
      nextFocus = now + 2200;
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
              String value = QREye.find(data, width, height, looks++);
              if (value != null) {
                if (secret() && !Oracle.good(value.trim())) result(g, null, T.s("This QR code is not an AI key. The key starts with sk-ant-."));
                else result(g, secret() ? value.trim() : Cloud.normalize(value), null);
                return;
              }
              worker.postDelayed(() -> next(g, width, height), 40);
            } catch (IOException invalid) {
              result(
                  g,
                  null,
                  T.s("The QR code must hold a full MEGA link with the key of the folder or of the file."));
            } catch (OutOfMemoryError low) {
              result(g, null, T.s("Not enough memory to read the QR code. Use the link in a TXT."));
            }
          });
    } catch (RuntimeException failure) {
      result(g, null, T.s("The camera could not be read. Try again or use the link in a TXT."));
    }
  }
}
