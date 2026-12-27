package os.cloudpanels.reader;
import java.io.*;
/** Lê pares de nomes e diz qual vem primeiro, pela regra do app. */
public class Ordem { public static void main(String[] a) throws Exception { BufferedReader r=new BufferedReader(new InputStreamReader(System.in,"UTF-8")); StringBuilder o=new StringBuilder(); for(String l;(l=r.readLine())!=null;){ int t=l.indexOf('\t'); o.append(Integer.signum(ArchiveIndex.order(l.substring(0,t),l.substring(t+1)))).append('\n'); } System.out.print(o); } }
