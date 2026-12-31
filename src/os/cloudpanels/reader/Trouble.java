package os.cloudpanels.reader;

import java.io.*;
import java.net.*;
import java.security.GeneralSecurityException;
import javax.net.ssl.SSLException;
import os.cloudpanels.cloude.T;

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
        return T.s("The email or the password is not right. Watch out for capital letters and spaces, and try again.");
      case "mega-26":
        return T.s("Your account uses two-factor authentication. Wait for the code in your authenticator app to change and type the new one right away: that way it lasts longer.");
      case "mega-5":
        return T.s("The code is not right, or it expired while the tablet was answering MEGA. Wait for the next one in your app and type it right away.");
      case "mega-6":
        return T.s("There were too many tries, and MEGA asks for a break. Wait about an hour and try again.");
      case "mega-13":
        return T.s("This account has not been confirmed yet. Open the email MEGA sent when it was created.");
      case "mega-16":
        return T.s("MEGA blocked this account for now. See the reason in the MEGA app or at mega.nz.");
      case "mega-versao":
      case "mega-incompleta":
        return T.s("This account signs in to MEGA in a way the tablet does not know. Use the QR code or the folder link.");
      case "mega":
      case "format":
        return T.s("MEGA answered in a way the app did not expect. Try again or, if it goes on, use the QR code of the folder.");
    }
    return e instanceof org.json.JSONException ? entering(new IOException("mega")) : of(e);
  }

  static String of(Throwable e) {
    String m = String.valueOf(e.getMessage());
    if (e instanceof OutOfMemoryError)
      return T.s("There was not enough memory for this page. Turn on “Light pages” in the reading settings.");
    switch (m) {
      case "rar-solid":
        return T.s("This CBR was packed in a way (solid) that does not allow opening one page at a time. As a CBZ it opens.");
      case "rar-password":
        return T.s("This CBR has a password, and CloudPanels does not open files with a password.");
      case "rar-parts":
        return T.s("This CBR is only one part of a file split into several.");
      case "rar-version":
        return T.s("This CBR was made with a RAR newer than the tablet knows. As a CBZ it opens.");
      case "pack-password":
        return T.s("This comic has a password, and CloudPanels does not open files with a password.");
      case "pack-strange":
        return T.s("This comic was packed in a way that the tablet does not know. As a CBZ it opens.");
      case "pack-memory":
        return T.s("The tablet has too little memory for the way this comic was packed. As a CBZ it opens.");
      case "pack-room":
        return T.s("There is not enough room on the tablet to open this comic. Free some space and try again.");
      case "pack-parts":
        return T.s("This comic is only one part of a file split into several.");
      case "bigpage":
        return T.s("This page is too large for the memory of the tablet.");
      case "space":
        return T.s("There is not enough room on the tablet to open this PDF. Free some space and try again.");
      case "gone":
        return T.s("The file is no longer in its place. Check that the memory card is in.");
      case "link":
        return T.s("Use the full link of the folder or of the comic in MEGA, with the key that comes after the #.");
      case "empty":
        return T.s("No comics in this folder. Check what is inside it in MEGA.");
      case "big":
        return T.s("This folder has too many files for the tablet. Use the link of a smaller folder.");
      case "vault":
        return T.s("Android deleted the key of this folder. It does that when the screen lock changes. Open the folder again with the MEGA account, the QR code or the link: the pages are still marked.");
      case "conta":
        return T.s("Sign in to your MEGA account again to open its comics.");
      case "mega-15":
        return T.s("MEGA ended this tablet's sign-in. Sign in to your MEGA account again.");
      case "mega-9":
      case "mega-11":
      case "mega-16":
        return T.s("MEGA did not find it. The folder or the file may have left, or the link was turned off.");
      case "http509":
      case "mega-17":
        return T.s("MEGA has reached the transfer limit for now. Try later.");
      case "mega-3":
      case "mega-4":
      case "http429":
        return T.s("MEGA is busy at the moment. Wait a little and try again.");
      case "http402":
        return T.s("MEGA asked for a check, and it did not finish. Try again.");
    }
    if (e instanceof SSLException || e instanceof GeneralSecurityException)
      return T.s("The secure connection failed. Check the tablet's date and time and the Wi-Fi.");
    if (Net.offline(e)) return T.s("No answer from the internet. Check the tablet's Wi-Fi.");
    if (m.startsWith("http") || m.startsWith("mega")) return T.s("MEGA did not answer as it should ({0}). Try again.", m);
    if (m.equals("format")) return T.s("The file seems damaged, or it is not a comic.");
    return T.s("Could not open it. Check the file and the connection.");
  }
}
