package org.json;
import java.util.*;
public class JSONArray { final List<Object> l=new ArrayList<>(); public JSONArray(){} public JSONArray(String s) throws JSONException { Object o=new JSONObject.P(s).top(); if(!(o instanceof JSONArray)) throw new JSONException("not an array"); l.addAll(((JSONArray)o).l); }
  public JSONArray put(Object o){ l.add(o); return this; } public Object opt(int i){ return i<l.size()?l.get(i):null; }
  public String getString(int i) throws JSONException { if(i>=l.size()) throw new JSONException("no "+i); return String.valueOf(l.get(i)); }
  public int length(){ return l.size(); } public JSONObject optJSONObject(int i){ return i<l.size()&&l.get(i) instanceof JSONObject?(JSONObject)l.get(i):null; } public String toString(){ StringBuilder b=new StringBuilder(); JSONObject.w(b,this); return b.toString(); } }
