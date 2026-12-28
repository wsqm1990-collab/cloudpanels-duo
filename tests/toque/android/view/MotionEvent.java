package android.view;

/** O bastante de um toque para ensaiar, no computador, quem está na folha. */
public class MotionEvent {
  public static final int ACTION_DOWN = 0, ACTION_UP = 1, ACTION_MOVE = 2, ACTION_CANCEL = 3, ACTION_POINTER_DOWN = 5, ACTION_POINTER_UP = 6, TOOL_TYPE_FINGER = 1, TOOL_TYPE_STYLUS = 2;
  public int act, index;
  public long time;
  public int[] ids;
  public float[] x, y, wide;

  public int getActionMasked() {
    return act;
  }

  public int getActionIndex() {
    return index;
  }

  public long getEventTime() {
    return time;
  }

  public int getPointerCount() {
    return ids.length;
  }

  public int getPointerId(int i) {
    return ids[i];
  }

  public int findPointerIndex(int id) {
    for (int i = 0; i < ids.length; i++) if (ids[i] == id) return i;
    return -1;
  }

  public float getX(int i) {
    return x[i];
  }

  public float getY(int i) {
    return y[i];
  }

  public float getTouchMajor(int i) {
    return wide[i];
  }

  public int getToolType(int i) {
    return TOOL_TYPE_FINGER;
  }

  public int getHistorySize() {
    return 0;
  }

  public float getHistoricalX(int i, int h) {
    return x[i];
  }

  public float getHistoricalY(int i, int h) {
    return y[i];
  }

  public long getHistoricalEventTime(int h) {
    return time;
  }
}
