package os.cloudpanels.reader;
import java.io.*; import java.util.*; import javax.net.SocketFactory;
/** O "tablet" do ensaio: obedece comandos do roteiro e usa a classe Sync de verdade. */
public class Tab3 {
  public static void main(String[] a) throws Exception {
    BufferedReader in=new BufferedReader(new InputStreamReader(System.in,"UTF-8")); PrintStream out=new PrintStream(System.out,true,"UTF-8");
    final String[] session={""}, first={null}, shelf0={"-"}; final Map<String,Sync.Place> places=new HashMap<>(); final Map<String,Sync.Item> items=new LinkedHashMap<>(); final long[] skew={0};
    Sync sync=new Sync("127.0.0.1",Integer.parseInt(a[0]),a[1],SocketFactory.getDefault(),new Sync.Keep(){ public String load(){return session[0];} public void save(String s){session[0]=s;} public void before(String s){ if(first[0]==null) first[0]=s; } public void collections(org.json.JSONObject c){ shelf0[0]=c==null?"-":c.toString(); } });
    Sync.Shelf shelf=new Sync.Shelf(){ public Sync.Place get(Sync.Item i){return places.get(i.key);} public void put(Sync.Item i,Sync.Place p){places.put(i.key,p);} };
    for(String l;(l=in.readLine())!=null;){ String[] c=l.split("\t"); String r="ok";
      try{ switch(c[0]){
        case "login": sync.signIn(c[1],c[2]); break;
        case "add": items.put(c[1],new Sync.Item(c[1],c[2],Long.parseLong(c[3]))); break;
        case "clock": skew[0]=Long.parseLong(c[1]); break; // relógio do tablet errado, em ms
        case "read": { Sync.Place p=new Sync.Place(); p.page=Integer.parseInt(c[2]); p.count=Integer.parseInt(c[3]); p.status=c[4]; p.at=System.currentTimeMillis()+skew[0]; places.put(c[1],p); break; }
        case "sync": { long t=System.nanoTime(); Sync.Result x=sync.run(()->new ArrayList<>(items.values()),shelf,c.length>2&&!c[2].equals("-")?c[2]:null,c[1].equals("1"),c.length<4); r=x.taken+"\t"+x.sent+"\t"+(System.nanoTime()-t)/1000000+"\t"+(x.ahead==null?"-":""+x.ahead.page); break; }
        case "show": { Sync.Place p=places.get(c[1]); r=p==null?"-":p.page+"\t"+p.count+"\t"+p.status+"\t"+Sync.iso(p.at); break; }
        case "collections": r=shelf0[0]; break;
        case "first": r=first[0]==null?"-":first[0]; break;
        case "session": r=session[0].isEmpty()?"-":session[0]; break;
        case "quit": return; default: r="?"; } }
      catch(Sync.Fail e){ r="FAIL\t"+e.code; } catch(Throwable e){ r="ERR\t"+e; }
      out.println(r); }
  }
}
