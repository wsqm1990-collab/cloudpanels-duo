package os.cloudpanels.play;

import android.app.Dialog;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.util.*;
import os.cloudpanels.cloude.Ink;
import os.cloudpanels.cloude.Kit;
import os.cloudpanels.cloude.T;

/** A controller that Android does not know well is taught here: the screen asks for each button, and he presses it. */
final class Teacher {
  private final Stage s;
  private final Kit k;
  private final List<Machine.Knob> ask = new ArrayList<>();
  private final Map<Integer, Integer> got = new HashMap<>();
  private String device;
  private int at;
  private Kit.Sheet sheet;
  private TextView what, step;

  Teacher(Stage s) {
    this.s = s;
    k = s.k;
    Collections.addAll(ask, new Machine.Knob(T.s("Up"), Machine.UP), new Machine.Knob(T.s("Down"), Machine.DOWN), new Machine.Knob(T.s("Left"), Machine.LEFT), new Machine.Knob(T.s("Right"), Machine.RIGHT));
    Collections.addAll(ask, s.m.face(s.six));
    Collections.addAll(ask, s.m.shoulders());
    Collections.addAll(ask, s.m.middle(s.six));
    ask.add(new Machine.Knob(T.s("Go back in time"), Machine.L2));
    ask.add(new Machine.Knob(T.s("Faster"), Machine.R2));
  }

  void open() {
    sheet = k.sheet(T.s("Teach the buttons"));
    sheet.say(T.s("On your controller, press the button for:"));
    what = k.title("", 40);
    what.setGravity(Gravity.CENTER);
    what.setTextColor(Ink.LIME);
    k.add(sheet.body, what, -1, 96);
    step = k.text("", 13, Ink.MUTED);
    step.setGravity(Gravity.CENTER);
    k.put(sheet.body, step);
    k.gap(sheet.body, 6);
    sheet.stay(T.s("Skip this one"), null, Kit.SECOND, this::next);
    if (s.keys.taught(s.keys.last)) sheet.go(T.s("Forget what was taught"), null, Kit.GHOST, () -> {
      s.keys.teach(s.keys.last, null);
      k.toast(T.s("The controller is as it came"));
    });
    sheet.dialog.setOnKeyListener((d, code, e) -> heard(e));
    say();
    sheet.show();
  }

  private boolean heard(KeyEvent e) {
    if (!Keys.outside(e.getDevice(), e.getKeyCode())) return false;
    int c = e.getKeyCode();
    // The arrows of the stick come from Android itself, with no device that has a name.
    if (e.getAction() != KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0 || at >= ask.size()) return true;
    String n = e.getDevice().getDescriptor();
    if (device == null) device = n;
    if (!n.equals(device) || got.containsKey(c)) return true;
    got.put(c, ask.get(at).bit);
    next();
    return true;
  }

  private void next() {
    at++;
    if (at < ask.size()) {
      say();
      return;
    }
    sheet.close();
    if (device == null || got.isEmpty()) {
      k.toast(T.s("No button was pressed."));
      return;
    }
    s.keys.teach(device, got);
    k.toast(T.s("Learned. It is good for all the games of the shelf."));
  }

  private void say() {
    what.setText(ask.get(at).name);
    step.setText(T.s("{0} of {1}", at + 1, ask.size()));
  }
}
