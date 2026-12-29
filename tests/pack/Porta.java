package os.cloudpanels.reader;

import java.io.*;
import java.nio.file.Files;

/** A entrada na conta, para os ensaios dos jogos. */
public final class Porta {
  public static void abre(File dir, String email, String senha) throws Exception {
    Account.start(
        new Account.Safe() {
          public byte[] read(String w) throws Exception {
            File f = new File(dir, w);
            return f.isFile() ? Files.readAllBytes(f.toPath()) : null;
          }

          public void write(String w, byte[] d) throws Exception {
            Files.write(new File(dir, w).toPath(), d);
          }

          public void drop(String w) {
            new File(dir, w).delete();
          }
        },
        null);
    Account.enter(email, senha, "");
  }
}
