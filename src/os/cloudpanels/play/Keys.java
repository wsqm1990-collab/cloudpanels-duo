package os.cloudpanels.play;

import android.content.SharedPreferences;
import android.view.*;
import java.util.*;
import org.json.*;

/** The controllers that are not on the screen: by Bluetooth or by cable, and even a keyboard. Each one presses what he says. */
final class Keys {
  private static final int PLAYERS = 2;
  private final SharedPreferences p;
  /** By the name each device has in Android, in the order they were touched: the first is player one. */
  private final List<String> order = new ArrayList<>();
  private final Map<String, Map<Integer, Integer>> maps = new HashMap<>();
  /** What each one holds: with its keys, and with its sticks. */
  private final int[] keyed = new int[PLAYERS], leaned = new int[PLAYERS], made = new int[PLAYERS];
  /** The game listens to the sticks themselves, and the left one is not one more cross. And how far they lean, of player one: from -127 to 127. */
  boolean analog;
  final int[] sticks = new int[4];
  /** The buttons that he made: some of them are also on a button of the controller. */
  List<Combo> combos = new ArrayList<>();
  /** The last one heard, and its name for whoever reads. */
  String last, lastName = "";

  Keys(SharedPreferences p) {
    this.p = p;
  }

  int held(int port) {
    return keyed[port] | leaned[port];
  }

  /** The ones he made that are down now, one bit each. */
  int made(int port) {
    return made[port];
  }

  void release() {
    Arrays.fill(made, 0);
    Arrays.fill(keyed, 0);
    Arrays.fill(leaned, 0);
    Arrays.fill(sticks, 0);
  }

  /** Whether it comes from a controller or a keyboard, and not from the tablet itself. */
  static boolean outside(InputDevice d, int key) {
    if (d == null) return false;
    switch (key) {
      case KeyEvent.KEYCODE_HOME:
      case KeyEvent.KEYCODE_POWER:
      case KeyEvent.KEYCODE_VOLUME_UP:
      case KeyEvent.KEYCODE_VOLUME_DOWN:
      case KeyEvent.KEYCODE_VOLUME_MUTE:
        return false;
      case KeyEvent.KEYCODE_BACK:
      case KeyEvent.KEYCODE_MENU:
        return (d.getSources() & (InputDevice.SOURCE_GAMEPAD & ~InputDevice.SOURCE_KEYBOARD | InputDevice.SOURCE_JOYSTICK & ~InputDevice.SOURCE_CLASS_JOYSTICK)) != 0
            && (d.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD;
      default:
        return true;
    }
  }

  private int port(InputDevice d) {
    String n = d.getDescriptor();
    last = n;
    lastName = d.getName();
    int at = order.indexOf(n);
    if (at < 0) {
      order.add(n);
      at = order.size() - 1;
    }
    return Math.min(at, PLAYERS - 1);
  }

  /** Which button of the console it is. -1: none. */
  int bit(InputDevice d, int key) {
    Map<Integer, Integer> m = map(d.getDescriptor());
    if (m != null && m.containsKey(key)) return m.get(key);
    return m != null && !direction(key) && key != KeyEvent.KEYCODE_BUTTON_THUMBL && key != KeyEvent.KEYCODE_BUTTON_THUMBR ? -1 : usual(key);
  }

  /** The place of the button is what counts, not its letter: the lower one of the four is the lower one of the console. */
  private static int usual(int key) {
    switch (key) {
      case KeyEvent.KEYCODE_DPAD_UP: return Machine.UP;
      case KeyEvent.KEYCODE_DPAD_DOWN: return Machine.DOWN;
      case KeyEvent.KEYCODE_DPAD_LEFT: return Machine.LEFT;
      case KeyEvent.KEYCODE_DPAD_RIGHT: return Machine.RIGHT;
      case KeyEvent.KEYCODE_BUTTON_A:
      case KeyEvent.KEYCODE_BUTTON_1:
      case KeyEvent.KEYCODE_DPAD_CENTER:
      case KeyEvent.KEYCODE_Z: return Machine.B;
      case KeyEvent.KEYCODE_BUTTON_B:
      case KeyEvent.KEYCODE_BUTTON_2:
      case KeyEvent.KEYCODE_X: return Machine.A;
      case KeyEvent.KEYCODE_BUTTON_X:
      case KeyEvent.KEYCODE_BUTTON_3:
      case KeyEvent.KEYCODE_A: return Machine.Y;
      case KeyEvent.KEYCODE_BUTTON_Y:
      case KeyEvent.KEYCODE_BUTTON_4:
      case KeyEvent.KEYCODE_S: return Machine.X;
      case KeyEvent.KEYCODE_BUTTON_L1:
      case KeyEvent.KEYCODE_BUTTON_5:
      case KeyEvent.KEYCODE_Q: return Machine.L;
      case KeyEvent.KEYCODE_BUTTON_R1:
      case KeyEvent.KEYCODE_BUTTON_6:
      case KeyEvent.KEYCODE_W: return Machine.R;
      case KeyEvent.KEYCODE_BUTTON_L2:
      case KeyEvent.KEYCODE_BUTTON_7: return Machine.L2;
      case KeyEvent.KEYCODE_BUTTON_R2:
      case KeyEvent.KEYCODE_BUTTON_8: return Machine.R2;
      case KeyEvent.KEYCODE_BUTTON_THUMBL: return Machine.L3;
      case KeyEvent.KEYCODE_BUTTON_THUMBR: return Machine.R3;
      case KeyEvent.KEYCODE_BUTTON_SELECT:
      case KeyEvent.KEYCODE_BUTTON_9:
      case KeyEvent.KEYCODE_SPACE: return Machine.SELECT;
      case KeyEvent.KEYCODE_BUTTON_START:
      case KeyEvent.KEYCODE_BUTTON_10:
      case KeyEvent.KEYCODE_ENTER: return Machine.START;
      default: return -1;
    }
  }

  private static boolean direction(int key) {
    return key >= KeyEvent.KEYCODE_DPAD_UP && key <= KeyEvent.KEYCODE_DPAD_RIGHT;
  }

  /** The combo that is on this button of the controller. -1: none. */
  private int combo(int key) {
    for (int i = 0; i < combos.size(); i++) if (combos.get(i).button == key) return i;
    return -1;
  }

  private void made(int port, int which, boolean down) {
    if (down) made[port] |= 1 << which;
    else made[port] &= ~(1 << which);
  }

  /** True: it was for the game. */
  boolean key(KeyEvent e) {
    InputDevice d = e.getDevice();
    if (!outside(d, e.getKeyCode())) return false;
    int c = combo(e.getKeyCode());
    if (c >= 0) {
      made(port(d), c, e.getAction() != KeyEvent.ACTION_UP);
      return true;
    }
    int b = bit(d, e.getKeyCode());
    if (b < 0) return false;
    int n = port(d);
    if (e.getAction() == KeyEvent.ACTION_DOWN) keyed[n] |= 1 << b;
    else if (e.getAction() == KeyEvent.ACTION_UP) keyed[n] &= ~(1 << b);
    return true;
  }

  /** The sticks and the crosses that are sticks inside. */
  boolean motion(MotionEvent e) {
    if ((e.getSource() & InputDevice.SOURCE_CLASS_JOYSTICK) == 0 || e.getAction() != MotionEvent.ACTION_MOVE || e.getDevice() == null) return false;
    int n = port(e.getDevice()), m = 0;
    m |= two(e.getAxisValue(MotionEvent.AXIS_HAT_X), .5f, Machine.LEFT, Machine.RIGHT) | two(e.getAxisValue(MotionEvent.AXIS_HAT_Y), .5f, Machine.UP, Machine.DOWN);
    float x = e.getAxisValue(MotionEvent.AXIS_X), y = e.getAxisValue(MotionEvent.AXIS_Y);
    if (n == 0) {
      far(0, x, y);
      boolean other = other(e.getDevice());
      far(2, e.getAxisValue(other ? MotionEvent.AXIS_RX : MotionEvent.AXIS_Z), e.getAxisValue(other ? MotionEvent.AXIS_RY : MotionEvent.AXIS_RZ));
    }
    if ((n > 0 || !analog) && Math.hypot(x, y) > .38) m |= two(x, .34f, Machine.LEFT, Machine.RIGHT) | two(y, .34f, Machine.UP, Machine.DOWN);
    // The triggers, where they are not buttons.
    m |= trigger(n, left(e), KeyEvent.KEYCODE_BUTTON_L2, Machine.L2) | trigger(n, right(e), KeyEvent.KEYCODE_BUTTON_R2, Machine.R2);
    leaned[n] = m;
    return true;
  }

  /** At rest no stick is quite in the middle: what is little is nothing, and from there on it counts from the beginning. */
  private void far(int at, float x, float y) {
    float d = (float) Math.hypot(x, y), k = d < .14f ? 0 : Math.min(1, (d - .14f) / .8f) / d * 127;
    sticks[at] = Math.round(x * k);
    sticks[at + 1] = Math.round(y * k);
  }

  /** Whether the right stick is on the other two axes: then, on the usual ones, it has the triggers. */
  private static boolean other(InputDevice d) {
    int s = InputDevice.SOURCE_JOYSTICK;
    return d.getMotionRange(MotionEvent.AXIS_RX, s) != null && d.getMotionRange(MotionEvent.AXIS_RY, s) != null
        && d.getMotionRange(MotionEvent.AXIS_LTRIGGER, s) == null && d.getMotionRange(MotionEvent.AXIS_BRAKE, s) == null;
  }

  private static boolean left(MotionEvent e) {
    return Math.max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE)) > .5f;
  }

  private static boolean right(MotionEvent e) {
    return Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)) > .5f;
  }

  private int trigger(int port, boolean down, int key, int bit) {
    int c = combo(key);
    if (c < 0) return down ? 1 << bit : 0;
    made(port, c, down);
    return 0;
  }

  /** The trigger that this movement presses, as the button it would be. 0: none. */
  static int trigger(MotionEvent e) {
    if ((e.getSource() & InputDevice.SOURCE_CLASS_JOYSTICK) == 0) return 0;
    return left(e) ? KeyEvent.KEYCODE_BUTTON_L2 : right(e) ? KeyEvent.KEYCODE_BUTTON_R2 : 0;
  }

  private static int two(float v, float from, int less, int more) {
    return v < -from ? 1 << less : v > from ? 1 << more : 0;
  }

  // ---- As he likes ------------------------------------------------------------------------------------------

  private static String name(String device) {
    return "mapa-" + Game.hash(device);
  }

  private Map<Integer, Integer> map(String device) {
    if (maps.containsKey(device)) return maps.get(device);
    Map<Integer, Integer> m = null;
    String s = p.getString(name(device), null);
    if (s != null)
      try {
        JSONObject o = new JSONObject(s);
        m = new HashMap<>();
        for (Iterator<String> i = o.keys(); i.hasNext(); ) {
          String k = i.next();
          m.put(Integer.parseInt(k), o.getInt(k));
        }
      } catch (JSONException | NumberFormatException broken) {
        m = null;
      }
    maps.put(device, m);
    return m;
  }

  void teach(String device, Map<Integer, Integer> m) {
    maps.remove(device);
    if (m == null) {
      p.edit().remove(name(device)).commit();
      return;
    }
    JSONObject o = new JSONObject();
    try {
      for (Map.Entry<Integer, Integer> e : m.entrySet()) o.put("" + e.getKey(), e.getValue());
    } catch (JSONException never) {
      throw new IllegalStateException(never);
    }
    p.edit().putString(name(device), o.toString()).commit();
  }

  boolean taught(String device) {
    return device != null && map(device) != null;
  }

  /** The controllers there are now. */
  static List<InputDevice> all() {
    List<InputDevice> l = new ArrayList<>();
    for (int id : InputDevice.getDeviceIds()) {
      InputDevice d = InputDevice.getDevice(id);
      if (d != null && !d.isVirtual() && ((d.getSources() & InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD || (d.getSources() & InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK)) l.add(d);
    }
    return l;
  }
}
