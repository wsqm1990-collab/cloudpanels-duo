package os.cloudpanels.cloude;

import android.content.Context;
import android.provider.Settings;
import java.util.*;

/**
 * The hour of the tablet. Brazil has had no summer time since 2019, but an old Android does not know it and still puts
 * its clock one hour forward from October to February: everything here would be late by that hour.
 */
public final class Clock {
  /** Where there still was summer time when these Androids were made. */
  private static final Set<String> BRAZIL =
      new HashSet<>(Arrays.asList("America/Sao_Paulo", "America/Campo_Grande", "America/Cuiaba", "America/Araguaina", "America/Bahia", "Brazil/East"));

  private static final long OVER = 1556668800000L; // The first of May of 2019.

  private Clock() {}

  /** Before anything here asks for the hour, and each time that Android says that the place has changed. */
  public static void mend(Context c) {
    try {
      TimeZone z = TimeZone.getDefault();
      long now = System.currentTimeMillis();
      if (now < OVER || !BRAZIL.contains(z.getID()) || !old(z, now)) return;
      // With a clock that was put right by hand, the hour that it shows is the good one.
      if (Settings.Global.getInt(c.getContentResolver(), Settings.Global.AUTO_TIME, 0) != 1) return;
      TimeZone.setDefault(new SimpleTimeZone(z.getRawOffset(), z.getID()));
    } catch (RuntimeException unknown) {
      // The hour stays as Android says.
    }
  }

  /** Whether the clock still goes forward there, at some time of the year that comes. */
  static boolean old(TimeZone z, long now) {
    for (int month = 0; month < 12; month++) if (z.getOffset(now + month * 30L * 86400000L) != z.getRawOffset()) return true;
    return false;
  }
}
