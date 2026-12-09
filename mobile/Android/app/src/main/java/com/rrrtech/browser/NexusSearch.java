package com.rrrtech.browser;

import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

final class NexusSearch {
    static final int MAX_QUERY = 240;
    static final class Result {
        final String title, detail, url;
        Result(String title,String detail,String url){this.title=title;this.detail=detail;this.url=url;}
    }
    private NexusSearch() {}
    static String language(String query) {
        return query.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.ARABIC)
                ? "ur" : "en";
    }
    static List<Result> reference(String query) throws Exception {
        if(query.isEmpty()||query.length()>MAX_QUERY)throw new IOException("Query length");
        final String host=language(query)+".wikipedia.org";
        Uri rest=new Uri.Builder().scheme("https").authority(host).path("/w/rest.php/v1/search/page")
                .appendQueryParameter("q",query).appendQueryParameter("limit","8").build();
        List<Result> primary=null;
        try {
            primary=decode(host,read(rest).optJSONArray("pages"),true);
            if(!primary.isEmpty())return primary;
        }catch(IOException|org.json.JSONException unavailable){
            if(Thread.currentThread().isInterrupted())throw unavailable;
        }
        if(Thread.currentThread().isInterrupted())throw new IOException("Search cancelled");
        Uri action=new Uri.Builder().scheme("https").authority(host).path("/w/api.php")
                .appendQueryParameter("action","query").appendQueryParameter("list","search")
                .appendQueryParameter("srsearch",query).appendQueryParameter("srlimit","8")
                .appendQueryParameter("srprop","").appendQueryParameter("format","json")
                .appendQueryParameter("formatversion","2").build();
        try {
            JSONObject response=read(action).optJSONObject("query");
            if(response==null)throw new IOException("Search response incomplete");
            return decode(host,response.optJSONArray("search"),false);
        }catch(IOException|org.json.JSONException unavailable){
            if(primary!=null)return primary;
            throw unavailable;
        }
    }
    private static JSONObject read(Uri uri) throws IOException,org.json.JSONException {
        HttpURLConnection conn=(HttpURLConnection)new URL(uri.toString()).openConnection();
        conn.setConnectTimeout(3800);
        conn.setReadTimeout(3800);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept","application/json");
        conn.setRequestProperty("User-Agent","NexusGXPro/0.1 (https://github.com/nomirajput280/LiteX-Pro-Browser)");
        try {
            if(conn.getResponseCode()!=200)throw new IOException("Reference service unavailable");
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];
                for(int n;(n=in.read(buffer))!=-1;){
                    if(Thread.currentThread().isInterrupted()||out.size()+n>96*1024)throw new IOException("Reference interrupted or oversized");
                    out.write(buffer,0,n);
                }
                return new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8));
            }
        } finally {conn.disconnect();}
    }
    private static List<Result> decode(String host,JSONArray matches,boolean rest) throws IOException {
        if(matches==null)throw new IOException("Missing search results");
        List<Result> result=new ArrayList<>();
        for(int i=0;i<Math.min(8,matches.length());i++){
            JSONObject page=matches.optJSONObject(i);
            if(page==null)continue;
            String title=page.optString("title","").trim();
            String key=rest?page.optString("key",""):title.replace(' ','_');
            String detail=page.isNull("description")?"":page.optString("description","").trim();
            if(key.isEmpty()||title.isEmpty()||key.length()>600)continue;
            String url=new Uri.Builder().scheme("https").authority(host).appendPath("wiki").appendPath(key).build().toString();
            result.add(new Result(title.substring(0,Math.min(180,title.length())),
                    detail.substring(0,Math.min(260,detail.length())),url));
        }
        return result;
    }
}
