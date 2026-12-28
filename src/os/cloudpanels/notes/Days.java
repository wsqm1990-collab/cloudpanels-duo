package os.cloudpanels.notes;

import java.util.*;
import os.cloudpanels.cloude.T;

/** Days as plain numbers, counted from the first of 1970, with no clocks and no time zones in the way. */
public final class Days {
  static final String[] MONTHS = {T.s("January"), T.s("February"), T.s("March"), T.s("April"), T.s("May"), T.s("June"), T.s("July"), T.s("August"), T.s("September"), T.s("October"), T.s("November"), T.s("December")};
  static final String[] WEEK = {T.s("Sunday"), T.s("Monday"), T.s("Tuesday"), T.s("Wednesday"), T.s("Thursday"), T.s("Friday"), T.s("Saturday")};
  static final String[] SHORT = {T.s("Sun"), T.s("Mon"), T.s("Tue"), T.s("Wed"), T.s("Thu"), T.s("Fri"), T.s("Sat")};
  /** The months in three or four letters. */
  static final String[] MON = {T.s("Jan"), T.s("Feb"), T.s("Mar"), T.s("Apr"), T.s("May~2"), T.s("Jun"), T.s("Jul"), T.s("Aug"), T.s("Sep"), T.s("Oct"), T.s("Nov"), T.s("Dec")};

  private Days() {}

  static int of(int y, int m, int d) {
    y -= m <= 2 ? 1 : 0;
    int era = (y >= 0 ? y : y - 399) / 400, yoe = y - era * 400, doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1, doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    return era * 146097 + doe - 719468;
  }

  /** Year, month from 1, day. */
  static int[] date(int day) {
    int z = day + 719468, era = (z >= 0 ? z : z - 146096) / 146097, doe = z - era * 146097;
    int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365, doy = doe - (365 * yoe + yoe / 4 - yoe / 100), mp = (5 * doy + 2) / 153;
    int d = doy - (153 * mp + 2) / 5 + 1, m = mp + (mp < 10 ? 3 : -9);
    return new int[] {yoe + era * 400 + (m <= 2 ? 1 : 0), m, d};
  }

  /** 0 for Sunday. */
  static int week(int day) {
    return ((day + 4) % 7 + 7) % 7;
  }

  public static int today() {
    Calendar c = Calendar.getInstance();
    return of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
  }

  /** Minutes since midnight. */
  static int now() {
    Calendar c = Calendar.getInstance();
    return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
  }

  /** The moment, for the clock of the tablet. */
  static long at(int day, int minutes) {
    int[] d = date(day);
    Calendar c = Calendar.getInstance();
    c.clear();
    c.set(d[0], d[1] - 1, d[2], minutes / 60, minutes % 60, 0);
    return c.getTimeInMillis();
  }

  static int month(int y, int m) {
    return m == 2 ? (y % 4 == 0 && (y % 100 != 0 || y % 400 == 0) ? 29 : 28) : m == 4 || m == 6 || m == 9 || m == 11 ? 30 : 31;
  }

  static String hour(int minutes) {
    return String.format(Locale.US, "%02d:%02d", minutes / 60 % 24, minutes % 60);
  }

  static String day(int d) {
    return d == 1 ? T.s("1") : "" + d;
  }

  /** "December 28". */
  private static String written(int[] d) {
    return T.s("{1} {0}", day(d[2]), MONTHS[d[1] - 1]);
  }

  /** With the year, when it is another one. */
  static String yearly(String s, int year) {
    return year == date(today())[0] ? s : T.s("{0}, {1}~2", s, year);
  }

  /** "December 2026". */
  static String monthly(int y, int m) {
    return T.s("{0} {1}", MONTHS[m - 1], y);
  }

  /** "hoje", "amanhã", or the date. */
  static String near(int day) {
    int t = today(), far = day - t;
    if (far == 0) return T.s("today");
    if (far == 1) return T.s("tomorrow");
    if (far == -1) return T.s("yesterday");
    int[] d = date(day);
    if (far > 1 && far < 7) return WEEK[week(day)];
    return yearly(written(d), d[0]);
  }

  /** "Monday, December 28". */
  public static String whole(int day) {
    return T.s("{0}, {1}", WEEK[week(day)], written(date(day)));
  }

  /** "Mon, December 28". */
  static String brief(int day) {
    return T.s("{0}, {1}", SHORT[week(day)], written(date(day)));
  }

  /** The first day of a week: Sunday in Brazil and in English, Monday in most of Europe. */
  static final int FIRST = T.code().equals("en") || T.code().equals("pt") ? 0 : 1;

  /** The day that the week of this one begins. */
  static int begin(int day) {
    return day - (week(day) - FIRST + 7) % 7;
  }

  /** The month and the day of the week, by themselves. */
  public static String[] tile(int day) {
    return new String[] {MONTHS[date(day)[1] - 1], WEEK[week(day)]};
  }

  // ---- The holidays of Brazil ---------------------------------------------------------------------

  private static final Map<Integer, Map<Integer, String>> years = new HashMap<>();

  static synchronized String holiday(int day) {
    int y = date(day)[0];
    Map<Integer, String> all = years.get(y);
    if (all == null) {
      all = new HashMap<>();
      Object[][] fixed = {
        {1, 1, T.s("New Year's Day")}, {4, 21, T.s("Tiradentes")}, {5, 1, T.s("Labor Day")}, {9, 7, T.s("Independence Day")}, {10, 12, T.s("Our Lady of Aparecida")}, {11, 2, T.s("All Souls' Day")}, {11, 15, T.s("Republic Day")}, {11, 20, T.s("Black Awareness Day")}, {12, 25, T.s("Christmas")}
      };
      for (Object[] f : fixed) all.put(of(y, (Integer) f[0], (Integer) f[1]), (String) f[2]);
      int e = easter(y);
      all.put(e - 48, T.s("Carnival"));
      all.put(e - 47, T.s("Carnival"));
      all.put(e - 46, T.s("Ash Wednesday"));
      all.put(e - 2, T.s("Good Friday"));
      all.put(e, T.s("Easter"));
      all.put(e + 60, T.s("Corpus Christi"));
      years.put(y, all);
    }
    return all.get(day);
  }

  static int easter(int y) {
    int a = y % 19, b = y / 100, c = y % 100, d = b / 4, e = b % 4, f = (b + 8) / 25, g = (b - f + 1) / 3, h = (19 * a + b - d - g + 15) % 30, i = c / 4, k = c % 4, l = (32 + 2 * e + 2 * i - h - k) % 7, m = (a + 11 * h + 22 * l) / 451;
    int month = (h + l - 7 * m + 114) / 31, day = (h + l - 7 * m + 114) % 31 + 1;
    return of(y, month, day);
  }
}
