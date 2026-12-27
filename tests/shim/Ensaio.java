package os.cloudpanels.reader;
import java.io.*; import java.util.*;
/** Obedece ao roteiro mega.mjs, usando as classes de verdade do leitor. */
public class Ensaio { static String sha(byte[] b) throws Exception { StringBuilder s=new StringBuilder(); for(byte x:java.security.MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x",x)); return s.toString(); }
  public static void main(String[] a) throws Exception { BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8")); PrintStream out=new PrintStream(System.out,true,"UTF-8"); List<Cloud> list=new ArrayList<>(); Rar rar=null; Cloud c=null; byte[] kept=null;
    for(String l;(l=in.readLine())!=null;){ String[] q=l.split("\t"); String r; long t=System.nanoTime(); try{ switch(q[0]){
      case "list": list=Cloud.list(q[1]); StringBuilder b=new StringBuilder(); for(Cloud x:list) b.append(x.dir+"|"+x.name+"|"+x.size()+";"); r=b.toString(); break;
      case "open": c=null; for(Cloud x:list) if(x.name.equals(q[1])) c=x.twin(); if(ArchiveIndex.zipped(c.name)){ ArchiveIndex i=new ArchiveIndex(c,false); r=i.count()+"\t"+sha(i.bytes(Integer.parseInt(q[2]))); break; }
        rar=kept!=null&&q.length>3?Rar.kept(c,new DataInputStream(new ByteArrayInputStream(kept))):new Rar(c); int page=Integer.parseInt(q[2]); while(rar.count()<=page&&rar.step()); r=rar.count()+"\t"+rar.complete()+"\t"+rar.kind()+"\t"+rar.name(page)+"\t"+sha(rar.bytes(page)); break;
      case "all": while(rar.step()); ByteArrayOutputStream o=new ByteArrayOutputStream(); rar.save(new DataOutputStream(o)); kept=o.toByteArray(); r=rar.count()+"\t"+kept.length; break;
      case "copy": { final java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256"); final long[] n={0}; Cloud x=c.twin(); long from=Long.parseLong(q[1]); x.copy(from,(buf,k)->{ d.update(buf,0,k); n[0]+=k; }); StringBuilder s=new StringBuilder(); for(byte y:d.digest()) s.append(String.format("%02x",y)); r=n[0]+"\t"+s; break; }
      case "drop": { Cloud x=c.twin(); Thread w=new Thread(()->{ try{ Thread.sleep(300);}catch(InterruptedException e){} x.drop(); }); w.start(); try{ x.copy(0,(buf,k)->{}); r="terminou"; }catch(InterruptedIOException e){ r="parou"; } break; }
      case "link": r=Cloud.normalize(q[1]); break;
      case "solve": r=Hashcash.solve(q[1],null); break;
      case "quit": return; default: r="?"; } }catch(Throwable e){ r="ERRO\t"+e.getClass().getSimpleName()+" "+e.getMessage(); } out.println(r+"\t@"+(System.nanoTime()-t)/1000000); } } }
