package os.cloudpanels.play;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import os.cloudpanels.cloude.Ink;

/**
 * The drawings of the buttons that say what they do: a jump, a sword, a door. All of them were made for CLOUDE OS, by the same rules:
 * a square of 48, white, with nothing thinner than the thumb can tell apart. Each one has a part that is full and a part that is a line.
 */
final class Signs {
  private static final float LINE = 4.6f;
  private static final Map<String, String[]> ALL = new LinkedHashMap<>();
  private static final Map<String, Path[]> made = new HashMap<>();

  /** Where the painted ones are, and the ones that were already asked for. */
  private static AssetManager from;
  private static final Map<String, Bitmap> painted = new HashMap<>();

  private Signs() {}

  /** Where the ones that he made are. */
  private static java.io.File his;

  static void from(AssetManager a) {
    from = a;
  }

  static void his(java.io.File folder) {
    his = folder;
  }

  /** Where one of his is. */
  static java.io.File file(java.io.File folder, String sign) {
    return new java.io.File(folder, sign.substring(Dress.OWN.length()) + ".png");
  }

  /** The painted one: a square, with nothing behind it. Null: there is only the plain one, that is drawn here. */
  static synchronized Bitmap picture(String name) {
    if (name.startsWith(Dress.OWN)) {
      if (!painted.containsKey(name)) painted.put(name, his == null ? null : BitmapFactory.decodeFile(file(his, name).getPath()));
      return painted.get(name);
    }
    if (from == null || !ALL.containsKey(name)) return null;
    if (painted.containsKey(name)) return painted.get(name);
    Bitmap b = null;
    try (InputStream in = from.open("sinais/" + name + ".webp")) {
      b = BitmapFactory.decodeStream(in);
    } catch (IOException none) {
      // Not every one of them was painted.
    }
    painted.put(name, b);
    return b;
  }

  private static void s(String name, String full, String line) {
    ALL.put(name, new String[] {full, line});
  }

  static {
    // Fighting.
    s("punch", "M8.5 14.5a3.5 3.5 0 0 1 7 0V22h-7ZM16.7 12a3.5 3.5 0 0 1 7 0V22h-7ZM24.9 12.5a3.5 3.5 0 0 1 7 0V22h-7ZM33.1 15a3.5 3.5 0 0 1 7 0V22h-7ZM8.5 23.6H26.2a4 4 0 0 1 0 8H8.5ZM8.5 33.2H27.2a4.8 4.8 0 0 0 4.8-4.8V23.6h8.1V30c0 7-5 12-12 12h-7.6c-6.5 0-11.5-3.8-12-8.8Z", "");
    s("kick", "M9.9 9a4.6 4.6 0 1 0 9.2 0a4.6 4.6 0 1 0 -9.2 0Z", "M17.5 18.5 20 29.5M20 29.5 40 19.5M20 29.5 17 42.5M17.5 19.5 8.5 26M17.5 19.5 28 14.5");
    s("uppercut", "M7 21a3 3 0 0 1 6 0v6H7ZM14.2 19a3 3 0 0 1 6 0v8h-6ZM21.4 19.5a3 3 0 0 1 6 0V27h-6ZM28.6 22a3 3 0 0 1 6 0v5h-6ZM7 28.5h15a3.3 3.3 0 0 1 0 6.6H7ZM7 36.6h16.2a3.9 3.9 0 0 0 3.9-3.9v-4.2h7.5V33c0 6-4 10-10 10h-7c-6 0-10.2-2.4-10.6-6.4Z", "M40.5 25V7M34.5 12.5 40.5 6.5 46 12.5");
    s("back-attack", "M22.5 21.5a2.9 2.9 0 0 1 5.8 0V28H22.5ZM29.5 19.5a2.9 2.9 0 0 1 5.8 0V28H29.5ZM36.5 21a2.9 2.9 0 0 1 5.8 0V28H36.5ZM22.5 29.5H35a3.3 3.3 0 0 1 0 6.6H22.5ZM22.5 37.6H36a4.3 4.3 0 0 0 4.3-4.3V29.5H42.3V34C42.3 40 38.5 43.5 33 43.5H30.5C26 43.5 22.9 41.2 22.5 37.6Z", "M31 11.5C22 5.5 9.5 9 7.5 24M1.5 18.5 7.5 25 14.5 19.5");
    s("grab", "", "M15 25V13.5a3 3 0 0 1 6 0V22M21 21V10a3 3 0 0 1 6 0V21M27 21.5V12a3 3 0 0 1 6 0V24M33 23V17a3 3 0 0 1 6 0V29c0 8-5 13.5-12 13.5-6 0-9-2.5-12-7.5L9 26.5c-1-3 2.5-5 4.5-2.5L17 29");
    s("throw", "M28.5 13a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0 -13 0Z", "M8 41C9 28 14 20 23 16.5M8 28.5l0 0M14 41c.500-6 2.5-11 6-14.5M20 41c.500-3 1.5-6 3.5-8.5");
    s("special", "M24 4 28.02 14.3 38.14 9.86 33.7 19.98 44 24 33.7 28.02 38.14 38.14 28.02 33.7 24 44 19.98 33.7 9.86 38.14 14.3 28.02 4 24 14.3 19.98 9.86 9.86 19.98 14.3ZM19.4 24a4.6 4.6 0 1 0 9.2 0a4.6 4.6 0 1 0 -9.2 0Z", "");
    s("block", "M24 5 40 10.5V23c0 10-6.5 16.5-16 20.5C14.5 39.5 8 33 8 23V10.5ZM24 10.2V38c6.8-3.3 11-8.2 11-15V14Z", "");
    s("counter", "M24 5 40 10.5V23c0 10-6.5 16.5-16 20.5C14.5 39.5 8 33 8 23V10.5ZM26.5 12 15.5 26h7L20.5 36.5 32.5 21.5h-7.5Z", "");
    // Weapons.
    s("sword", "M42.5 5.5 41 15.5 21.5 35 13 26.5 32.5 7Z", "M8.5 25.5 22.5 39.5M14.5 33.5 6.5 41.5");
    s("knife", "M41 7C31 8.5 22 14.5 15.5 25.5L22.5 32.5C33.5 26 39.5 17 41 7Z", "M12.5 28.5 19.5 35.5M14 34 7.5 40.5");
    s("axe", "M25 6C31 3 40 8 43.5 16.5 45 21.5 43.5 25.5 41 28 38.5 24 35.5 22 32 22L26 16C26 12.5 27 9 25 6Z", "M31 17 7 41M27.5 13.5 24.5 10.5");
    s("hammer", "M26 4 44 22 36 30 18 12ZM17 6 23 9.5 15.5 17 12 11Z", "M25 23 6 42");
    s("spear", "M43 5 40.5 18 30 7.5Z", "M34.5 13.5 6 42");
    s("whip", "", "M5 42 16 31M16 31C24 23 12 15 20 9 30 2 43 10 40.5 20.5 38 30 26 28 28 20.5 29.8 15 36 17 34.5 21");
    s("bow", "", "M11 5C31 7 41 17 43 37M11 5 43 37M37 11 7 41M27.5 10.5 37.5 10.5 37.5 20.5M7 33V41H15");
    s("shuriken", "M24 4 29 19 44 24 29 29 24 44 19 29 4 24 19 19ZM24 20.2A3.8 3.8 0 1 0 24 27.8 3.8 3.8 0 0 0 24 20.2Z", "");
    s("gun", "M5 13.5H43V22.5H28.5L27 28.5A3.5 3.5 0 0 1 23.6 31H20.5L18 40.5H7.5L12 23.5 5 22Z", "");
    s("shoot", "M31 5.5C37 6.5 41.5 11 42.5 17L36.8 22.7 25.3 11.2ZM23.6 12.9 35.1 24.4 21.5 38 10 26.5ZM8.3 28.2 19.8 39.7 17.5 42 6 30.5Z", "");
    s("aim", "M20.8 24a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0 -6.4 0Z", "M11 24a13 13 0 1 0 26 0a13 13 0 1 0 -26 0ZM24 4.5V15M24 33V43.5M4.5 24H15M33 24H43.5");
    s("reload", "M24 14.5c2.5 1.5 4 4 4 7V33H20V21.5c0-3 1.5-5.5 4-7Z", "M39 15.5A17 17 0 1 0 41 24M40.5 5.5V16H30");
    s("bomb", "M20.5 14.5A14.5 14.5 0 1 0 20.5 43.5 14.5 14.5 0 0 0 20.5 14.5ZM11 29C11 23.5 15 19.5 20 19.5V22.5C17 22.5 14 25.5 14 29ZM28.5 13 35 19.5 32 22.5 25.5 16Z", "M34 14C34.5 9.5 38 7.5 41.5 9.5M43 4.5l.01 0M45 14l.01 0");
    s("missile", "M43 5C44 16 39 24 30.5 31L17 17.5C24 9 32 4 43 5ZM15.5 19 10 20.5 5.5 27 14.5 26ZM29 32.5 27.5 38 21 42.5 22 33.5Z", "M13 35 7 41");
    s("beam", "M23.5 24a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0 -19 0Z", "M5 24H15M8 14.5 17 18M8 33.5 17 30");
    s("charge", "M16.5 24a7.5 7.5 0 1 0 15 0a7.5 7.5 0 1 0 -15 0Z", "M24 5V10M24 38V43M5 24H10M38 24H43M10.5 10.5 14 14M34 34 37.5 37.5M37.5 10.5 34 14M14 34 10.5 37.5");
    // The body.
    s("jump", "M21.3 8a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0Z", "M24.5 16.5 21.5 28M24.5 17.5 34 17 39 10M24.5 17.5 15 19 10 12.5M21.5 28 31 28.5 32 37.5M21.5 28 15.5 35 7 35.5M15 44H36");
    s("high-jump", "", "M10 24 24 10 38 24M10 38 24 24 38 38");
    s("run", "M25.8 8.5a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0Z", "M27.5 16.5 22.5 28.5M26.5 18 35 24 40.5 19.5M26.5 18 16.5 17.5 12 25M22.5 28.5 31.5 33 29 43M22.5 28.5 18.5 37 8 37.5");
    s("dash", "M27 9 44 24 27 39Z", "M5 15H18M9 24H20M5 33H18");
    s("roll", "M19 24a5 5 0 1 0 10 0a5 5 0 1 0 -10 0Z", "M9 15A17.5 17.5 0 1 1 7 27.5M8 5V15.5H18.5");
    s("crouch", "M24.3 12a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0Z", "M26.5 20 19 31.5M19 31.5 32 31.5 32 42M19 31.5 14.5 41.5 6.5 41.5M27 21.5 33 27 40.5 24.5");
    s("slide", "M8.3 14a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0Z", "M16.5 22 24 32M24 32 42 39M24 32 32 27 38 32M16.5 23 9 32M17 22.5 28 20");
    s("climb", "", "M14 5V43M34 5V43M14 13H34M14 24H34M14 35H34");
    s("swim", "M30.3 15a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0Z", "M8 27C15 24.5 20 19 24 12.5M24 14 32 26M5 33c4-3.5 8-3.5 12 0s8 3.5 12 0 8-3.5 14 0M5 42c4-3.5 8-3.5 12 0s8 3.5 12 0 8-3.5 14 0");
    s("fly", "M22.5 19C19 12.5 11 9 3 10 4 14 6 16.5 9 18 7.5 18.2 6.5 18.2 5.5 18 7 21.5 9.5 23.5 13 24.5 12 25 11 25.2 10 25.2 12 28.5 15.5 30 19 30 20 30 21.5 29.7 22.5 29ZM25.5 19C29 12.5 37 9 45 10 44 14 42 16.5 39 18 40.5 18.2 41.5 18.2 42.5 18 41 21.5 38.5 23.5 35 24.5 36 25 37 25.2 38 25.2 36 28.5 32.5 30 29 30 28 30 26.5 29.7 25.5 29ZM24 32 30 38H18Z", "");
    s("teleport", "", "M18 24a6 6 0 1 0 12 0a6 6 0 1 0 -12 0ZM24 5A19 19 0 0 1 43 24M24 43A19 19 0 0 1 5 24M12 9.5A19 19 0 0 0 7 16M36 38.5A19 19 0 0 0 41 32");
    s("push", "M7.3 11a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0ZM32 14H43V42H32Z", "M14.5 19 15.5 30M15 20 28 22M15.5 30 21 35 19 43M15.5 30 9 43");
    // Talking and using.
    s("talk", "M8 7H40a4 4 0 0 1 4 4V29a4 4 0 0 1-4 4H24L13 42V33H8a4 4 0 0 1-4-4V11A4 4 0 0 1 8 7ZM14.5 17.2a2.8 2.8 0 1 0 0 5.6 2.8 2.8 0 0 0 0-5.6ZM24 17.2a2.8 2.8 0 1 0 0 5.6 2.8 2.8 0 0 0 0-5.6ZM33.5 17.2a2.8 2.8 0 1 0 0 5.6 2.8 2.8 0 0 0 0-5.6Z", "");
    s("hand", "M18.8 25V8.2a3.2 3.2 0 0 1 6.4 0V20.5l11.5 2.7c3 .800 4.7 3.3 4.2 6.3L39 43H21L9.5 31.5c-2.5-3 1-7 4.3-4.8Z", "");
    s("search", "M19.9 20a0.1 0.1 0 1 0 0.2 0a0.1 0.1 0 1 0 -0.2 0Z", "M7.5 20.5a13 13 0 1 0 26 0a13 13 0 1 0 -26 0ZM30.5 30.5 42 42");
    s("enter", "M26 6H42V42H26V37H37V11H26Z", "M5 24H26M18 15.5 26.5 24 18 32.5");
    s("exit", "M6 6H22V11H11V37H22V42H6Z", "M18 24H41M33 15.5 41.5 24 33 32.5");
    s("key", "M14.9 33a0.1 0.1 0 1 0 0.2 0a0.1 0.1 0 1 0 -0.2 0Z", "M6.5 33.5a8 8 0 1 0 16 0a8 8 0 1 0 -16 0ZM20.5 27.5 41 7M33 15 39 21M26.5 21.5 31 26");
    s("confirm", "", "M8 25.5 19 36.5 41 12.5");
    s("cancel", "", "M11 11 37 37M37 11 11 37");
    s("back", "", "M20 9 7 22 20 35M8 22H29C38 22 42 27 41 38");
    s("menu", "M6.4 12a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0ZM6.4 24a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0ZM6.4 36a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0Z", "M18 12H42M18 24H42M18 36H42");
    s("map", "M5 10.5 17 6V37.5L5 42ZM19 6 29 10.5V42L19 37.5ZM31 10.5 43 6V37.5L31 42Z", "");
    s("bag", "M16 12V10a8 8 0 0 1 16 0V12C38 13.5 41 18 41 24V39a4 4 0 0 1-4 4H11a4 4 0 0 1-4-4V24C7 18 10 13.5 16 12ZM20 11.3A24 24 0 0 1 28 11.3V10a4 4 0 0 0-8 0ZM14 27V36H34V27H28V31H20V27ZM14 23H34C34 19 32 17 29 17H19C16 17 14 19 14 23Z", "");
    s("swap", "", "M6 16H40M31 6.5 40.5 16 31 25.5M42 33H8M17 23.5 7.5 33 17 42.5");
    s("party", "M10 14a7 7 0 1 0 14 0a7 7 0 1 0 -14 0ZM28.5 17a5.5 5.5 0 1 0 11 0a5.5 5.5 0 1 0 -11 0ZM3 41C3 31 9 25 17 25S31 31 31 41ZM34.5 41C34.5 34.5 32.5 29.5 29.5 26.2 31 25.7 32.5 25.5 34 25.5 41 25.5 45 31 45 41Z", "");
    s("eye", "M3 24S11 10 24 10 45 24 45 24 37 38 24 38 3 24 3 24ZM24 15.5A8.5 8.5 0 1 0 24 32.5 8.5 8.5 0 0 0 24 15.5ZM20 24a4 4 0 1 0 8 0a4 4 0 1 0 -8 0Z", "");
    s("look-up", "M24 4 35 17H13ZM3 32S11 21 24 21 45 32 45 32 37 43 24 43 3 32 3 32ZM24 25.5A6.5 6.5 0 1 0 24 38.5 6.5 6.5 0 0 0 24 25.5ZM21 32a3 3 0 1 0 6 0a3 3 0 1 0 -6 0Z", "");
    s("camera", "M5 14H14L17 8H31L34 14H43V40H5ZM24 18A8.5 8.5 0 1 0 24 35 8.5 8.5 0 0 0 24 18ZM20 26.5a4 4 0 1 0 8 0a4 4 0 1 0 -8 0Z", "");
    s("book", "M5 8C12 7 18 8 22.5 11V41C18 38 12 37 5 38ZM43 8C36 7 30 8 25.5 11V41C30 38 36 37 43 38Z", "");
    s("music", "M18 8 40 4V32.5A6.5 5.5 0 1 1 35.5 27.5V14L22.5 16.5V37A6.5 5.5 0 1 1 18 32Z", "");
    s("dig", "M31 5 43 17 38 22 34.5 18.5 26 27 21 22 29.5 13.5 26 10Z M19.5 23.5 24.5 28.5C24 37 16 43 5 43 5 32 11 24 19.5 23.5Z", "");
    s("build", "M4 8H21V17H4ZM23.5 8H44V17H23.5ZM4 19.5H12V28.5H4ZM14.5 19.5H32V28.5H14.5ZM34.5 19.5H44V28.5H34.5ZM4 31H21V40H4ZM23.5 31H44V40H23.5Z", "");
    s("sleep", "M8 24H20L10.5 38H21V42.5H4V38L13.5 28.5H8ZM26 7H43V12L33.5 23.5H43V28H26V23L35.5 11.5H26Z", "");
    s("pet", "M7.3 20a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0ZM15 11.5a5 5 0 1 0 10 0a5 5 0 1 0 -10 0ZM25 11.5a5 5 0 1 0 10 0a5 5 0 1 0 -10 0ZM33.3 20a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0ZM25 21C32 21 38 29 38 35 38 39.5 35 42 31 41 27 40 23 40 19 41 15 42 12 39.5 12 35 12 29 18 21 25 21Z", "");
    // Magic and items.
    s("magic", "M33 2 35.83 11.17 45 14 35.83 16.83 33 26 30.17 16.83 21 14 30.17 11.17ZM40 26.5 41.56 31.44 46.5 33 41.56 34.56 40 39.5 38.44 34.56 33.5 33 38.44 31.44ZM16 3.5 17.34 7.66 21.5 9 17.34 10.34 16 14.5 14.66 10.34 10.5 9 14.66 7.66Z", "M27 21 7 41");
    s("fire", "M25 3.5C27 12 38 17.5 38 30 38 38 32 44 24 44S10 38 10 30C10 24 13 20.5 16 16.5 17 21 18.5 22.5 21 23.5 19.5 16 21 9 25 3.5ZM24 27C21 31 18.5 32.5 18.5 36 18.5 39 21 41 24 41S29.5 39 29.5 36C29.5 32.5 26 31.5 24 27Z", "");
    s("ice", "", "M24 5V43M7.5 14.5 40.5 33.5M40.5 14.5 7.5 33.5M18.5 8 24 13 29.5 8M18.5 40 24 35 29.5 40M8 22 14.5 18.7 14 11.5M40 26 33.5 29.3 34 36.5M34 11.5 33.5 18.7 40 22M14 36.5 14.5 29.3 8 26");
    s("bolt", "M28 3 9 27H21L17.5 45 39 19H26.5Z", "");
    s("water", "M24 4C32 15 39 22 39 30A15 15 0 0 1 9 30C9 22 16 15 24 4ZM15.5 29C15.5 34.5 19 38 24 38.5V34.5C21.5 34 19.5 32 19.5 29Z", "");
    s("heal", "M24 43C10 33 4 26 4 17.5 4 11 9 6.5 14.5 6.5 18.5 6.5 22 8.5 24 12 26 8.5 29.5 6.5 33.5 6.5 39 6.5 44 11 44 17.5 44 26 38 33 24 43ZM21 15V21H15V27H21V33H27V27H33V21H27V15Z", "");
    s("heart", "M24 43C10 33 4 26 4 17.5 4 11 9 6.5 14.5 6.5 18.5 6.5 22 8.5 24 12 26 8.5 29.5 6.5 33.5 6.5 39 6.5 44 11 44 17.5 44 26 38 33 24 43Z", "");
    s("potion", "M17 4H31V9H29V17L40.5 36C42.5 40 40 44 36 44H12C8 44 5.5 40 7.5 36L19 17V9H17ZM22.5 9V18L17 27H31L25.5 18V9Z", "");
    s("coin", "M5 24a19 19 0 1 0 38 0a19 19 0 1 0 -38 0ZM9.5 24a14.5 14.5 0 1 0 29 0a14.5 14.5 0 1 0 -29 0ZM21.5 15H26.5V33H21.5Z", "");
    s("star", "M24 4 29.29 17.72 43.97 18.51 32.56 27.78 36.34 41.99 24 34 11.66 41.99 15.44 27.78 4.03 18.51 18.71 17.72Z", "");
    // Machines.
    s("accelerate", "M17 5H33a4 4 0 0 1 4 4L34 39a4 4 0 0 1-4 4H18a4 4 0 0 1-4-4L13 9A4 4 0 0 1 17 5ZM18.5 11.5 18.7 15H31.6L31.9 11.5ZM18.9 19 19.1 22.5H31L31.3 19ZM19.3 26.5 19.5 30H30.3L30.7 26.5ZM19.7 34 19.8 37H29.7L30 34Z", "");
    s("brake", "M8 16H40a4 4 0 0 1 4 4V31a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4V20A4 4 0 0 1 8 16ZM11 20V31H15V20ZM18.5 20V31H22.5V20ZM26 20V31H30V20ZM33.5 20V31H37.5V20Z", "M24 5V14");
    s("nitro", "M24 3C32 9 34.5 17 33.5 28H14.5C13.5 17 16 9 24 3ZM24 13A4.2 4.2 0 1 0 24 21.4 4.2 4.2 0 0 0 24 13ZM12.5 21 6 28.5V36L13 31.5ZM35.5 21 42 28.5V36L35 31.5Z", "M18.5 35V39.5M24 35V44M29.5 35V39.5");
    s("gear-up", "", "M12 41V7M4.5 14.5 12 7 19.5 14.5M29 8V40M41 8V40M29 24H41");
    s("gear-down", "", "M12 7V41M4.5 33.5 12 41 19.5 33.5M29 8V40M41 8V40M29 24H41");
    s("horn", "M4 18H13L31 8V40L13 30H4ZM8.5 32H15L18 42H11Z", "M37 17C40.5 21 40.5 27 37 31");
    s("car", "M12 12a4 4 0 0 1 3.8-3H32.2A4 4 0 0 1 36 12L39 21C42 22 44 24 44 27.5V37H39V41H33V37H15V41H9V37H4V27.5C4 24 6 22 9 21ZM16.5 13.5 14 21H34L31.5 13.5ZM11.5 25.5A3.2 3.2 0 1 0 11.5 32 3.2 3.2 0 0 0 11.5 25.5ZM36.5 25.5A3.2 3.2 0 1 0 36.5 32 3.2 3.2 0 0 0 36.5 25.5Z", "");
    s("wheel", "M4 24a20 20 0 1 0 40 0a20 20 0 1 0 -40 0ZM9.5 24a14.5 14.5 0 1 0 29 0a14.5 14.5 0 1 0 -29 0ZM19 24a5 5 0 1 0 10 0a5 5 0 1 0 -10 0Z", "M10.5 22H20M28 22H37.5M24 28V37");
    s("plane", "M24 3C27 3 28 7 28 11V18L44 28V32.5L28 27.5V36L33 40V43.5L24 41.5 15 43.5V40L20 36V27.5L4 32.5V28L20 18V11C20 7 21 3 24 3Z", "");
    // Ball.
    s("ball", "M4 24a20 20 0 1 0 40 0a20 20 0 1 0 -40 0ZM7.7 24a16.3 16.3 0 1 0 32.6 0a16.3 16.3 0 1 0 -32.6 0ZM24 15 32.5 21.2 29.3 31.2H18.7L15.5 21.2ZM22.6 7H25.4V15H22.6ZM31.8 19.9 39.6 17.4 40.5 20 32.7 22.6ZM28.2 32.3 30.5 30.7 35.3 37.3 33 39ZM17.5 30.7 19.8 32.3 15 39 12.7 37.3ZM7.5 20 8.4 17.4 16.2 19.9 15.3 22.6Z", "");
    s("pass", "M4 34a8 8 0 1 0 16 0a8 8 0 1 0 -16 0Z", "M22 27 40 10M27 9H41V23");
    s("shot", "M23.5 15a9.5 9.5 0 1 0 19 0a9.5 9.5 0 1 0 -19 0Z", "M6 42 20 28M5 31 14.5 21.5M17 43 26.5 33.5");
    s("tackle", "M7.3 13a4.7 4.7 0 1 0 9.4 0a4.7 4.7 0 1 0 -9.4 0ZM35 38a5 5 0 1 0 10 0a5 5 0 1 0 -10 0Z", "M15 21 22 31M22 31 32 37M22 31 30 26 36 29M15 22 8 31");
    s("racket", "M31 4A13 13 0 0 1 40 26C35 31 27 31 22 28L10 41 7 38 20 26C17 21 17 13 22 8A13 13 0 0 1 31 4ZM31 8.5A8.5 8.5 0 1 0 31 25.5 8.5 8.5 0 0 0 31 8.5Z", "");
    // Pieces and directions.
    s("turn-left", "", "M10.5 15.5A17 17 0 1 1 7 25M9 5V16H20");
    s("turn-right", "", "M37.5 15.5A17 17 0 1 0 41 25M39 5V16H28");
    s("drop", "", "M24 5V30M13.5 20 24 30.5 34.5 20M8 42H40");
    s("up", "M24 6 42 27H31V42H17V27H6Z", "");
    s("down", "M24 42 42 21H31V6H17V21H6Z", "");
    s("left", "M6 24 27 6V17H42V31H27V42Z", "");
    s("right", "M42 24 21 6V17H6V31H21V42Z", "");
    s("play", "M13 6 41 24 13 42Z", "");
    s("pause", "M11 7H20V41H11ZM28 7H37V41H28Z", "");
    s("select", "M5.5 24a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0ZM19.5 24a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0ZM33.5 24a4.5 4.5 0 1 0 9 0a4.5 4.5 0 1 0 -9 0Z", "");
    // These were made only in colour: without the picture, one that is like them.
    like("flying-kick", "kick");
    like("sweep", "slide");
    like("knee", "kick");
    like("headbutt", "punch");
    like("spin", "turn-right");
    like("ram", "dash");
    like("combo", "punch");
    like("ride", "pet");
    like("use", "hand");
    like("summon", "magic");
    like("toss", "throw");
  }

  private static void like(String name, String other) {
    ALL.put(name, ALL.get(other));
  }

  /** The painted one, in the middle of x, y and as large as side. False: it was not painted. */
  static boolean paint(Canvas c, String name, float x, float y, float side, Paint p) {
    Bitmap b = sized(name, side);
    if (b == null) return false;
    c.drawBitmap(b, null, new RectF(x - side / 2, y - side / 2, x + side / 2, y + side / 2), p);
    return true;
  }

  private static synchronized Bitmap sized(String name, float side) {
    Bitmap b = picture(name);
    // Made smaller by halves: in one go, the thin lines would be lost between one dot and the next.
    if (b == null || side >= b.getWidth() * .56f) return b;
    Bitmap h = halves.get(name);
    if (h == null) halves.put(name, h = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true));
    return h;
  }

  private static final Map<String, Bitmap> halves = new HashMap<>();

  static boolean has(String name) {
    return ALL.containsKey(name);
  }

  /** One of his that is not there any more. */
  static synchronized void forget(String name) {
    painted.remove(name);
    halves.remove(name);
  }

  /** Every name, in the order above. */
  static Set<String> names() {
    return Collections.unmodifiableSet(ALL.keySet());
  }

  /** Null: there is none with this name. */
  private static synchronized Path[] shapes(String name) {
    Path[] two = made.get(name);
    if (two != null) return two;
    String[] d = ALL.get(name);
    if (d == null) return null;
    made.put(name, two = new Path[] {Ink.svg(d[0]), Ink.svg(d[1])});
    two[0].setFillType(Path.FillType.EVEN_ODD);
    return two;
  }

  /** In the middle of x, y, as large as side. p: with the colour, and with the shadow if there is one. */
  static void draw(Canvas c, String name, float x, float y, float side, Paint p) {
    Path[] two = shapes(name);
    if (two == null) return;
    float k = side / 48;
    c.save();
    c.translate(x - side / 2, y - side / 2);
    c.scale(k, k);
    p.setStyle(Paint.Style.FILL);
    if (!ALL.get(name)[0].isEmpty()) c.drawPath(two[0], p);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(LINE);
    p.setStrokeCap(Paint.Cap.ROUND);
    p.setStrokeJoin(Paint.Join.ROUND);
    if (!ALL.get(name)[1].isEmpty()) c.drawPath(two[1], p);
    p.setStyle(Paint.Style.FILL);
    c.restore();
  }
}
