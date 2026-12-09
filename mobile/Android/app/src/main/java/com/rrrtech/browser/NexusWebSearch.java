package com.rrrtech.browser;

import android.text.Html;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Optional SearXNG JSON integration. No built-in instance or credentials. */
final class NexusWebSearch {
    private NexusWebSearch() {}
    static URI endpoint(String value) {
        URI uri=https(value);
        if(uri==null||uri.getRawQuery()!=null||uri.getRawFragment()!=null
                ||uri.getRawPath()==null||!uri.getRawPath().endsWith("/search"))return null;
        return uri;
    }
    private static URI https(String value) {
        if(value==null||value.length()>2048)return null;
        try {
            URI uri=URI.create(value);
            if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getRawUserInfo()!=null
                    ||uri.getPort()==0||uri.getPort()>65535)return null;
            return uri;
        } catch(IllegalArgumentException invalid){return null;}
    }
    static String origin(URI endpoint) {
        return endpoint.getHost()+(endpoint.getPort()>0?":"+endpoint.getPort():"");
    }
    static List<NexusSearch.Result> query(URI endpoint,String query) throws Exception {
        return query(endpoint,query,"general");
    }
    static List<NexusSearch.Result> query(URI endpoint,String query,String topic) throws Exception {
        if(!("general".equals(topic)||"news".equals(topic)||"media".equals(topic)))throw new IOException("Invalid search category");
        if(endpoint==null||query.isEmpty()||query.length()>NexusSearch.MAX_QUERY)throw new IOException("Invalid search");
        byte[] form=("format=json&categories="+(topic.equals("media")?"general":topic)+(topic.equals("media")?"&nexus_view=media":"")+"&safesearch=1&q="+URLEncoder.encode(query,"UTF-8"))
                .getBytes(StandardCharsets.UTF_8);
        HttpURLConnection c=(HttpURLConnection)endpoint.toURL().openConnection();
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setConnectTimeout(5000);
        c.setReadTimeout(5000);
        c.setRequestMethod("POST");
        c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("Content-Type","application/x-www-form-urlencoded; charset=UTF-8");
        c.setRequestProperty("User-Agent","NexusGXPro/0.1 (https://github.com/nomirajput280/LiteX-Pro-Browser)");
        c.setDoOutput(true);
        c.setFixedLengthStreamingMode(form.length);
        long deadline=System.nanoTime()+8_000_000_000L;
        try {
            try(OutputStream out=c.getOutputStream()){out.write(form);}
            if(c.getResponseCode()!=200)throw new IOException("Web search unavailable");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] bytes=new byte[4096];
                for(int len;(len=in.read(bytes))!=-1;){
                    if(System.nanoTime()>deadline||out.size()+len>160*1024||Thread.currentThread().isInterrupted())
                        throw new IOException("Search response limit");
                    out.write(bytes,0,len);
                }
                return results(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        } finally {c.disconnect();}
    }
    static List<NexusSearch.Result> results(String json) throws Exception {
        JSONArray rows=new JSONObject(json).optJSONArray("results");
        if(rows==null)throw new IOException("Missing result list");
        List<NexusSearch.Result> result=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        for(int i=0;i<Math.min(80,rows.length())&&result.size()<10;i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null)continue;
            URI url=https(row.optString("url",""));
            if(url==null||!seen.add(url.toASCIIString()))continue;
            String title=plain(row.optString("title",""),150);
            if(title.isEmpty())title=url.getHost();
            String snippet=plain(row.optString("content",""),250);
            result.add(new NexusSearch.Result(title,url.getHost()+(snippet.isEmpty()?"":" · "+snippet),url.toASCIIString()));
        }
        return result;
    }
    private static String plain(String value,int max) {
        String s=Html.fromHtml(value.substring(0,Math.min(1600,value.length())),Html.FROM_HTML_MODE_COMPACT)
                .toString().replaceAll("[\\p{Cc}\\p{Cf}]"," ").trim();
        return s.substring(0,Math.min(max,s.length()));
    }
}
