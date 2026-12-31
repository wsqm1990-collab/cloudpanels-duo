package org.json;
import java.util.*;
public class JSONArray { final List<Object> l=new ArrayList<>(); public JSONArray(){} public JSONArray(String s) throws JSONException { Object o=new JSONObject.P(s).top(); if(!(o instanceof JSONArray)) throw new JSONException("not an array"); l.addAll(((JSONArray)o).l); }
  public JSONArray(Collection<?> c){ l.addAll(c); }
  public JSONObject getJSONObject(int i) throws JSONException { JSONObject o=optJSONObject(i); if(o==null) throw new JSONException("no "+i); return o; }
  public int getInt(int i) throws JSONException { Object o=opt(i); if(o instanceof Number) return ((Number)o).intValue(); throw new JSONException("no "+i); }
  public int optInt(int i){ return optInt(i,0); }
  public JSONArray optJSONArray(int i){ Object o=opt(i); return o instanceof JSONArray?(JSONArray)o:null; }
  public String optString(int i){ Object o=opt(i); return o==null?"":String.valueOf(o); }
  public int optInt(int i,int d){ Object o=opt(i); return o instanceof Number?((Number)o).intValue():d; }
  public double optDouble(int i,double d){ Object o=opt(i); return o instanceof Number?((Number)o).doubleValue():d; }
  public JSONArray put(Object o){ l.add(o); return this; } public Object opt(int i){ return i<l.size()?l.get(i):null; }
  public String getString(int i) throws JSONException { if(i>=l.size()) throw new JSONException("no "+i); return String.valueOf(l.get(i)); }
  public int length(){ return l.size(); } public JSONObject optJSONObject(int i){ return i<l.size()&&l.get(i) instanceof JSONObject?(JSONObject)l.get(i):null; } public String toString(){ StringBuilder b=new StringBuilder(); JSONObject.w(b,this); return b.toString(); } }
