package android.content.res;

import java.io.*;

/** Os arquivos que vão dentro do app, tirados da pasta deles. */
public class AssetManager {
  public InputStream open(String n) throws IOException {
    return new FileInputStream(new File("assets", n));
  }
}
