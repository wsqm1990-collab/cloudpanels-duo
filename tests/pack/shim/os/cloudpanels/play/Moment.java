package os.cloudpanels.play;

import java.io.*;

final class Moment {
  static void bytes(File f, byte[] b) throws IOException {
    f.getParentFile().mkdirs();
    java.nio.file.Files.write(f.toPath(), b);
  }
}
