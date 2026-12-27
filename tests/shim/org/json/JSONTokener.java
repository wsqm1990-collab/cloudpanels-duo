package org.json;
public class JSONTokener { final String s; public JSONTokener(String s){ this.s=s; } public Object nextValue() throws JSONException { return new JSONObject.P(s).top(); } }
