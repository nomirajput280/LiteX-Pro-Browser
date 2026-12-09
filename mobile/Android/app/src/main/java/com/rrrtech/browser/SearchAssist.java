package com.rrrtech.browser;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Optional query-rewrite suggestions only. No bearer keys in the Android app. */
final class SearchAssist {
    static URI endpoint(String raw){
        if(raw==null||raw.isEmpty()||raw.length()>320)return null;
        try{
            URI u=URI.create(raw);
            String host=u.getHost()==null?"":u.getHost().toLowerCase(Locale.ROOT);
            return "https".equalsIgnoreCase(u.getScheme())&&(host.equals("aimarkaz.xyz")||host.endsWith(".aimarkaz.xyz"))
                &&u.getPort()==-1&&u.getRawUserInfo()==null&&u.getRawQuery()==null&&u.getRawFragment()==null
                &&"/assist".equals(u.getRawPath())?u:null;
        }catch(IllegalArgumentException invalid){return null;}
    }
    static List<String> related(URI target,String query) throws Exception{
        if(target==null||endpoint(target.toString())==null||query==null||query.trim().isEmpty()||query.length()>240)
            throw new IOException("Invalid request");
        byte[] body=new JSONObject().put("query",query).toString().getBytes(StandardCharsets.UTF_8);
        HttpURLConnection link=(HttpURLConnection)target.toURL().openConnection();
        link.setRequestMethod("POST");link.setInstanceFollowRedirects(false);link.setUseCaches(false);
        link.setConnectTimeout(4000);link.setReadTimeout(6500);link.setDoOutput(true);
        link.setRequestProperty("Accept","application/json");link.setRequestProperty("Content-Type","application/json; charset=utf-8");
        link.setFixedLengthStreamingMode(body.length);
        try{
            try(OutputStream out=link.getOutputStream()){out.write(body);}
            if(link.getResponseCode()!=200)throw new IOException("Assistance unavailable");
            try(InputStream in=link.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[1024];int n;
                while((n=in.read(buffer))!=-1){
                    if(out.size()+n>16384||Thread.currentThread().isInterrupted())throw new IOException("Response limit");
                    out.write(buffer,0,n);
                }
                return parse(new String(out.toByteArray(),StandardCharsets.UTF_8),query);
            }
        }finally{link.disconnect();}
    }
    static List<String> parse(String json,String query) throws Exception{
        JSONArray rows=new JSONObject(json).optJSONArray("suggestions");
        if(rows==null)throw new IOException("Missing suggestions");
        List<String> result=new ArrayList<>();Set<String> seen=new HashSet<>();
        if(query!=null)seen.add(query.trim().toLowerCase(Locale.ROOT));
        for(int i=0;i<Math.min(rows.length(),16)&&result.size()<3;i++){
            Object row=rows.opt(i);
            if(!(row instanceof String))continue;
            String s=((String)row).replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
            if(s.isEmpty()||s.length()>100||s.contains("://")||s.contains("<")||s.contains(">"))continue;
            if(seen.add(s.toLowerCase(Locale.ROOT)))result.add(s);
        }
        return result;
    }
    private SearchAssist(){}
}
