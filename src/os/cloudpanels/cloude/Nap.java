package os.cloudpanels.cloude;

import android.content.*;
import os.cloudpanels.reader.Health;

/** Some minutes after the screen went dark: what nobody is using goes to sleep too. */
public final class Nap extends BroadcastReceiver {
  public void onReceive(Context c, Intent i) {
    Health.watch(c);
    Thrift.napped();
  }
}
