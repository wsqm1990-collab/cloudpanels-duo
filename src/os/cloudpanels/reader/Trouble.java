package os.cloudpanels.reader;

import java.io.*;
import java.net.*;
import java.security.GeneralSecurityException;
import javax.net.ssl.SSLException;

/** What went wrong, in words that say what can be done about it. */
final class Trouble {
  private Trouble() {}

  /** Whether it may well work a little later, with nothing done about it. */
  static boolean passes(Throwable e) {
    String m = String.valueOf(e.getMessage());
    return Net.offline(e) || m.startsWith("http5") && !m.equals("http509") || m.equals("mega-3") || m.equals("mega-18");
  }

  static String of(Throwable e) {
    String m = String.valueOf(e.getMessage());
    if (e instanceof OutOfMemoryError)
      return "Faltou memória para esta página. Ligue “Páginas leves” nos ajustes de leitura.";
    switch (m) {
      case "rar-solid":
        return "Este CBR foi fechado de um jeito (sólido) que não deixa abrir uma página por vez. Em CBZ ele abre.";
      case "rar-password":
        return "Este CBR tem senha, e o CloudPanels não abre arquivos com senha.";
      case "rar-parts":
        return "Este CBR é só uma parte de um arquivo dividido em vários.";
      case "rar-version":
        return "Este CBR foi feito com um RAR mais novo do que o tablet conhece. Em CBZ ele abre.";
      case "7z":
        return "Este arquivo é um CB7 (7-Zip), que o tablet não abre. Use CBZ ou CBR.";
      case "bigpage":
        return "Esta página é grande demais para a memória do tablet.";
      case "space":
        return "Falta espaço no tablet para abrir este PDF. Libere espaço e tente de novo.";
      case "gone":
        return "O arquivo não está mais no lugar. Confira se o cartão de memória está encaixado.";
      case "link":
        return "Use o link completo da pasta ou da HQ no MEGA, com a chave que vem depois do #.";
      case "empty":
        return "Nenhuma HQ nesta pasta. Confira o link e o que tem dentro dela no MEGA.";
      case "big":
        return "Esta pasta tem arquivos demais para o tablet. Use o link de uma pasta menor.";
      case "vault":
        return "O Android apagou a chave desta pasta. Ele faz isso quando o bloqueio de tela muda. Abra a pasta"
            + " de novo com o QR Code ou o link: as páginas continuam marcadas.";
      case "mega-9":
      case "mega-11":
      case "mega-16":
        return "O MEGA não encontrou. O link pode ter sido desativado, ou o arquivo saiu da pasta.";
      case "http509":
      case "mega-17":
        return "O MEGA chegou ao limite de transferência por agora. Tente mais tarde.";
      case "mega-3":
      case "mega-4":
      case "http429":
        return "O MEGA está ocupado neste momento. Espere um pouco e tente de novo.";
      case "http402":
        return "O MEGA pediu uma verificação, e ela não terminou. Tente de novo.";
    }
    if (e instanceof SSLException || e instanceof GeneralSecurityException)
      return "A conexão segura falhou. Confira a data e a hora do tablet e o Wi-Fi.";
    if (Net.offline(e)) return "Sem resposta da internet. Confira o Wi-Fi do tablet.";
    if (m.startsWith("http") || m.startsWith("mega")) return "O MEGA não respondeu como devia (" + m + "). Tente de novo.";
    if (m.equals("format")) return "O arquivo parece danificado, ou não é uma HQ.";
    return "Não foi possível abrir. Confira o arquivo e a conexão.";
  }
}
