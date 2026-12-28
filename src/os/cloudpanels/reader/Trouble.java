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

  /** The same, when he was entering in his account. */
  static String entering(Throwable e) {
    switch (String.valueOf(e.getMessage())) {
      case "mega-2":
      case "mega-9":
        return "O e-mail ou a senha não conferem. Cuidado com letras maiúsculas e espaços, e tente de novo.";
      case "mega-26":
        return "Sua conta usa verificação em duas etapas. Espere o código mudar no seu aplicativo de verificação e digite o novo na hora: assim ele vale por mais tempo.";
      case "mega-5":
        return "O código não confere, ou venceu enquanto o tablet respondia ao MEGA. Espere aparecer o próximo no seu aplicativo e digite na hora.";
      case "mega-6":
        return "Foram muitas tentativas, e o MEGA pede uma pausa. Espere cerca de uma hora e tente de novo.";
      case "mega-13":
        return "Esta conta ainda não foi confirmada. Abra o e-mail que o MEGA mandou quando ela foi criada.";
      case "mega-16":
        return "O MEGA bloqueou esta conta por enquanto. Veja o motivo no aplicativo do MEGA ou em mega.nz.";
      case "mega-versao":
      case "mega-incompleta":
        return "Esta conta entra no MEGA de um jeito que o tablet não conhece. Use o QR Code ou o link da pasta.";
      case "mega":
      case "format":
        return "O MEGA respondeu de um jeito que o app não esperava. Tente de novo ou, se continuar, use o QR Code da pasta.";
    }
    return e instanceof org.json.JSONException ? entering(new IOException("mega")) : of(e);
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
        return "Nenhuma HQ nesta pasta. Confira o que tem dentro dela no MEGA.";
      case "big":
        return "Esta pasta tem arquivos demais para o tablet. Use o link de uma pasta menor.";
      case "vault":
        return "O Android apagou a chave desta pasta. Ele faz isso quando o bloqueio de tela muda. Abra a pasta"
            + " de novo pela conta do MEGA, pelo QR Code ou pelo link: as páginas continuam marcadas.";
      case "conta":
        return "Entre de novo na sua conta do MEGA para abrir as HQs dela.";
      case "mega-15":
        return "O MEGA encerrou a entrada deste tablet. Entre de novo na sua conta do MEGA.";
      case "mega-9":
      case "mega-11":
      case "mega-16":
        return "O MEGA não encontrou. A pasta ou o arquivo pode ter saído de lá, ou o link foi desativado.";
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
