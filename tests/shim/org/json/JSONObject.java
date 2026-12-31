package org.json;
import java.util.*;
/** Só para testar fora do Android: o mesmo comportamento do org.json do Android 4.4 (ordem das chaves embaralhada, inclusive). */
public class JSONObject {
  final Map<String,Object> m = new HashMap<>();
  public JSONObject(){}
  public JSONObject(Map<?,?> x){ for(Map.Entry<?,?> e:x.entrySet()) m.put(String.valueOf(e.getKey()),e.getValue()); }
  public JSONObject(String s) throws JSONException { this(new P(s)); }
  private JSONObject(P p) throws JSONException { Object o=p.top(); if(!(o instanceof JSONObject)) throw new JSONException("not an object"); m.putAll(((JSONObject)o).m); }
  public JSONObject put(String k,Object v) throws JSONException { if(v==null) m.remove(k); else m.put(k,v); return this; }
  public JSONObject put(String k,int v) throws JSONException { m.put(k,v); return this; }
  public JSONObject put(String k,long v) throws JSONException { m.put(k,v); return this; }
  public JSONObject put(String k,boolean v) throws JSONException { m.put(k,v); return this; }
  public Object remove(String k){ return m.remove(k); }
  public int length(){ return m.size(); }
  public boolean has(String k){ return m.containsKey(k); }
  public JSONObject getJSONObject(String k) throws JSONException { Object o=need(k); if(o instanceof JSONObject) return (JSONObject)o; throw new JSONException(k); }
  public Iterator<String> keys(){ return m.keySet().iterator(); }
  public JSONObject optJSONObject(String k){ Object o=m.get(k); return o instanceof JSONObject?(JSONObject)o:null; }
  public JSONArray optJSONArray(String k){ Object o=m.get(k); return o instanceof JSONArray?(JSONArray)o:null; }
  public String optString(String k){ return optString(k,""); }
  public String optString(String k,String d){ Object o=m.get(k); return o==null?d:String.valueOf(o); }
  public int optInt(String k){ return optInt(k,0); }
  public int optInt(String k,int d){ Object o=m.get(k); return o instanceof Number?((Number)o).intValue():d; }
  private Object need(String k) throws JSONException { Object o=m.get(k); if(o==null) throw new JSONException("No value for "+k); return o; }
  public String getString(String k) throws JSONException { return String.valueOf(need(k)); }
  public long getLong(String k) throws JSONException { Object o=need(k); if(o instanceof Number) return ((Number)o).longValue(); throw new JSONException(k); }
  public JSONArray getJSONArray(String k) throws JSONException { Object o=need(k); if(o instanceof JSONArray) return (JSONArray)o; throw new JSONException(k); }
  public long optLong(String k){ return optLong(k,0L); }
  public long optLong(String k,long d){ Object o=m.get(k); return o instanceof Number?((Number)o).longValue():d; }
  public boolean optBoolean(String k){ return Boolean.TRUE.equals(m.get(k)); }
  public boolean isNull(String k){ Object o=m.get(k); return o==null||o==NULL; }
  public int getInt(String k) throws JSONException { Object o=need(k); if(o instanceof Number) return ((Number)o).intValue(); throw new JSONException(k); }
  public boolean getBoolean(String k) throws JSONException { Object o=need(k); if(o instanceof Boolean) return (Boolean)o; throw new JSONException(k); }
  public String toString(){ StringBuilder b=new StringBuilder(); w(b,this); return b.toString(); }
  public Object opt(String k){ return m.get(k); }
  public Object get(String k) throws JSONException { return need(k); }
  public boolean optBoolean(String k,boolean d){ Object o=m.get(k); return o instanceof Boolean?(Boolean)o:d; }
  public double optDouble(String k,double d){ Object o=m.get(k); return o instanceof Number?((Number)o).doubleValue():d; }
  public static final Object NULL=new Object(){ public String toString(){ return "null"; } };
  static void w(StringBuilder b,Object o){
    if(o instanceof JSONObject){ b.append('{'); boolean f=true; for(Map.Entry<String,Object> e:((JSONObject)o).m.entrySet()){ if(!f)b.append(','); f=false; q(b,e.getKey()); b.append(':'); w(b,e.getValue()); } b.append('}'); }
    else if(o instanceof JSONArray){ b.append('['); boolean f=true; for(Object x:((JSONArray)o).l){ if(!f)b.append(','); f=false; w(b,x);} b.append(']'); }
    else if(o instanceof String) q(b,(String)o); else b.append(o);
  }
  static void q(StringBuilder b,String s){ b.append('"'); for(char c:s.toCharArray()){ switch(c){ case '"': case '\\': case '/': b.append('\\').append(c); break; case '\n': b.append("\\n"); break; case '\r': b.append("\\r"); break; case '\t': b.append("\\t"); break; default: if(c<=0x1f) b.append(String.format("\\u%04x",(int)c)); else b.append(c);} } b.append('"'); }
  static final class P { final String s; int i; P(String s){ this.s=s; }
    JSONException bad(){ return new JSONException("at "+i); }
    void sp(){ while(i<s.length()&&s.charAt(i)<=' ') i++; }
    Object top() throws JSONException { Object o=v(); sp(); return o; }
    Object v() throws JSONException { sp(); if(i>=s.length()) throw bad(); char c=s.charAt(i);
      if(c=='{'){ i++; JSONObject o=new JSONObject(); sp(); if(s.charAt(i)=='}'){i++;return o;} while(true){ sp(); String k=str(); sp(); if(s.charAt(i++)!=':') throw bad(); o.m.put(k,v()); sp(); char d=s.charAt(i++); if(d=='}') return o; if(d!=',') throw bad(); } }
      if(c=='['){ i++; JSONArray a=new JSONArray(); sp(); if(s.charAt(i)==']'){i++;return a;} while(true){ a.l.add(v()); sp(); char d=s.charAt(i++); if(d==']') return a; if(d!=',') throw bad(); } }
      if(c=='"') return str();
      int j=i; while(i<s.length()&&",]} \n\r\t".indexOf(s.charAt(i))<0) i++; String t=s.substring(j,i);
      if(t.equals("true")) return true; if(t.equals("false")) return false; if(t.equals("null")) return NULL;
      try{ if(t.matches("-?\\d+")){ long n=Long.parseLong(t); return n==(int)n?(Object)(int)n:(Object)n; } return Double.valueOf(t);}catch(NumberFormatException e){ throw bad(); } }
    String str() throws JSONException { if(s.charAt(i++)!='"') throw bad(); StringBuilder b=new StringBuilder(); while(true){ char c=s.charAt(i++); if(c=='"') return b.toString(); if(c=='\\'){ char d=s.charAt(i++); switch(d){ case 'n': b.append('\n'); break; case 'r': b.append('\r'); break; case 't': b.append('\t'); break; case 'b': b.append('\b'); break; case 'f': b.append('\f'); break; case 'u': b.append((char)Integer.parseInt(s.substring(i,i+4),16)); i+=4; break; default: b.append(d);} } else b.append(c);} }
  }
}
