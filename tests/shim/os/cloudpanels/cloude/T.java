package os.cloudpanels.cloude;

import java.util.Locale;

/** No computador, sem os arquivos dos idiomas: as frases como estão no código. */
public final class T {
  public static final Locale locale = Locale.US;

  public static String code() {
    return System.getProperty("idioma", "en");
  }

  public static String called(String code) {
    return code.equals("pt") ? "Brazilian Portuguese" : "English";
  }

  public static String of(String en) {
    return s(en);
  }

  public static String s(String en) {
    return en.replaceAll("~\\d$", "");
  }

  public static String s(String en, Object... with) {
    String t = s(en);
    for (int i = 0; i < with.length; i++) t = t.replace("{" + i + "}", String.valueOf(with[i]));
    return t.replace("{{", "{");
  }
}
