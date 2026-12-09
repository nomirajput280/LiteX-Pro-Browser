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
        Uri uri=new Uri.Builder().scheme("https").authority(host).path("/w/rest.php/v1/search/page")
                .appendQueryParameter("q",query).appendQueryParameter("limit","8").build();
        HttpURLConnection conn=(HttpURLConnection)new URL(uri.toString()).openConnection();
        conn.setConnectTimeout(6500);
        conn.setReadTimeout(6500);
        conn.setInstanceFollowRedirects(false);
        conn.setRequestProperty("Accept","application/json");
        conn.setRequestProperty("User-Agent","NexusGXPro/0.1 (https://github.com/nomirajput280/LiteX-Pro-Browser)");
        try {
            if(conn.getResponseCode()!=200)throw new IOException("Reference service unavailable");
            try(InputStream in=conn.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];
                for(int n;(n=in.read(buffer))!=-1;){
                    if(out.size()+n>96*1024)throw new IOException("Reference response too large");
                    out.write(buffer,0,n);
                }
                JSONArray matches=new JSONObject(new String(out.toByteArray(),StandardCharsets.UTF_8)).optJSONArray("pages");
                List<Result> result=new ArrayList<>();
                if(matches==null)return result;
                for(int i=0;i<Math.min(8,matches.length());i++){
                    JSONObject page=matches.optJSONObject(i);
                    if(page==null)continue;
                    String key=page.optString("key","");
                    String title=page.optString("title","").trim();
                    String detail=page.isNull("description")?"":page.optString("description","").trim();
                    if(key.isEmpty()||title.isEmpty()||key.length()>600)continue;
                    String url=new Uri.Builder().scheme("https").authority(host).appendPath("wiki").appendPath(key).build().toString();
                    result.add(new Result(title.substring(0,Math.min(180,title.length())),
                            detail.substring(0,Math.min(260,detail.length())),url));
                }
                return result;
            }
        } finally {conn.disconnect();}
    }
}
