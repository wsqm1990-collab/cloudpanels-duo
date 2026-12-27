package os.cloudpanels.reader;
import java.io.*; import java.util.*;
/** Obedece ao roteiro mega.mjs, usando as classes de verdade do leitor. */
public class Ensaio { static String hex(byte[] b){ StringBuilder s=new StringBuilder(); for(byte x:b) s.append(String.format("%02x",x)); return s.toString(); }
  static String sha(byte[] b) throws Exception { StringBuilder s=new StringBuilder(); for(byte x:java.security.MessageDigest.getInstance("SHA-256").digest(b)) s.append(String.format("%02x",x)); return s.toString(); }
  public static void main(String[] a) throws Exception { BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8")); PrintStream out=new PrintStream(System.out,true,"UTF-8"); List<Cloud> list=new ArrayList<>(); Rar rar=null; Cloud c=null; byte[] kept=null;
    for(String l;(l=in.readLine())!=null;){ String[] q=l.split("\t"); String r; long t=System.nanoTime(); try{ switch(q[0]){
      case "list": list=Cloud.list(q[1]); StringBuilder b=new StringBuilder(); for(Cloud x:list) b.append(x.dir+"|"+x.name+"|"+x.size()+";"); r=b.toString(); break;
      case "open": c=null; for(Cloud x:list) if(x.name.equals(q[1])) c=x.twin(); if(ArchiveIndex.zipped(c.name)){ ArchiveIndex i=new ArchiveIndex(c,false); r=i.count()+"\t"+sha(i.bytes(Integer.parseInt(q[2]))); break; }
        rar=kept!=null&&q.length>3?Rar.kept(c,new DataInputStream(new ByteArrayInputStream(kept))):new Rar(c); int page=Integer.parseInt(q[2]); while(rar.count()<=page&&rar.step()); r=rar.count()+"\t"+rar.complete()+"\t"+rar.kind()+"\t"+rar.name(page)+"\t"+sha(rar.bytes(page)); break;
      case "all": while(rar.step()); ByteArrayOutputStream o=new ByteArrayOutputStream(); rar.save(new DataOutputStream(o)); kept=o.toByteArray(); r=rar.count()+"\t"+kept.length; break;
      case "copy": { final java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256"); final long[] n={0}; Cloud x=c.twin(); long from=Long.parseLong(q[1]); x.copy(from,(buf,k)->{ d.update(buf,0,k); n[0]+=k; }); StringBuilder s=new StringBuilder(); for(byte y:d.digest()) s.append(String.format("%02x",y)); r=n[0]+"\t"+s; break; }
      case "drop": { Cloud x=c.twin(); Thread w=new Thread(()->{ try{ Thread.sleep(300);}catch(InterruptedException e){} x.drop(); }); w.start(); try{ x.copy(0,(buf,k)->{}); r="terminou"; }catch(InterruptedIOException e){ r="parou"; } break; }
      case "link": r=Cloud.normalize(q[1]); break;
      case "solve": { final int[] n={0}; String how=q.length>2?q[2]:""; Hashcash.fast=how.isEmpty()?null:(token,k)->{ synchronized(n){ n[0]++; } if(how.equals("falta")) throw new UnsatisfiedLinkError(); if(how.equals("zero")) return 0; if(how.equals("nunca")) return -1; try{ java.security.MessageDigest d=java.security.MessageDigest.getInstance("SHA-256"); d.update(new byte[]{(byte)k,(byte)(k>>8),(byte)(k>>16),(byte)(k>>24)}); for(int i=0;i<262144;i++) d.update(token); return java.nio.ByteBuffer.wrap(d.digest()).getInt(); }catch(Exception e){ throw new Error(e); } }; r=Hashcash.solve(q[1],null)+"\t"+n[0]; Hashcash.fast=null; break; }
      case "start": { final File dir=new File(q[1]); Account.start(new Account.Safe(){ public byte[] read(String w) throws Exception { File f=new File(dir,w); return f.isFile()?java.nio.file.Files.readAllBytes(f.toPath()):null; } public void write(String w,byte[] d) throws Exception { java.nio.file.Files.write(new File(dir,w).toPath(),d); } public void drop(String w){ new File(dir,w).delete(); } },null); r=String.valueOf(Account.email()); break; }
      case "enter": r=String.valueOf(Account.enter(q[1],q[2],q.length>3?q[3]:"")); break;
      case "folder": { Account.Folder f=Account.open(q[1].equals("-")?null:q[1],q.length>2); StringBuilder s=new StringBuilder(f.id+"|"+f.name+"|"+f.comics+"\t"); for(Account.Folder x:f.inside) s.append(x.id+"|"+x.name+"|"+x.comics+";"); r=s.toString(); break; }
      case "mine": { list=Cloud.list(Account.HERE+q[1]); List<String> all=new ArrayList<>(); for(Cloud x:list) all.add(x.dir+"|"+x.name+"|"+x.size()+"|"+x.node); Collections.sort(all); r=String.join(";",all)+"\t"+Account.passed; break; }
      case "account": r=Account.email()+"\t"+Account.over; break;
      case "leave": Account.leave(); r=String.valueOf(Account.email()); break;
      case "rest": Account.rest(); r="ok"; break;
      case "old": { byte[] k=Account.old(java.util.Base64.getDecoder().decode(q[1])); r=hex(k)+"\t"+hex(Account.seal(java.util.Base64.getDecoder().decode(q[2]),k)); break; }
      case "stretch": r=hex(Account.stretch(java.util.Base64.getDecoder().decode(q[1]),java.util.Base64.getDecoder().decode(q[2]))); break;
      case "quit": return; default: r="?"; } }catch(Throwable e){ r="ERRO\t"+e.getClass().getSimpleName()+" "+e.getMessage(); } out.println(r+"\t@"+(System.nanoTime()-t)/1000000); } } }
