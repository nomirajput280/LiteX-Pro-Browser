package com.rrrtech.browser;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class PrivacyLinks {
    private static final Set<String> TAGS=new HashSet<>(Arrays.asList(
        "utm_source","utm_medium","utm_campaign","utm_content","utm_term","utm_id",
        "utm_source_platform","utm_creative_format","utm_marketing_tactic","fbclid","gclid","dclid","msclkid","ttclid"));
    private static final Set<String> SIGNED=new HashSet<>(Arrays.asList(
        "signature","sig","token","access_token","expires","x-amz-signature","x-goog-signature","policy","key-pair-id"));

    static String clean(String text){
        if(text==null||text.length()>8192)return text;
        try{
            URI uri=new URI(text);
            String query=uri.getRawQuery();
            if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getRawUserInfo()!=null||query==null)return text;
            List<String> keep=new ArrayList<>();boolean removed=false;
            for(String part:query.split("&",-1)){
                int split=part.indexOf('=');
                String key=URLDecoder.decode(split<0?part:part.substring(0,split),StandardCharsets.UTF_8.name()).toLowerCase(Locale.ROOT);
                if(SIGNED.contains(key)||key.startsWith("x-amz-")||key.startsWith("x-goog-"))return text;
                if(TAGS.contains(key))removed=true;
                else keep.add(part);
            }
            if(!removed)return text;
            int question=text.indexOf('?');String fragment=uri.getRawFragment();
            return text.substring(0,question)+(keep.isEmpty()?"":"?"+String.join("&",keep))+(fragment==null?"":"#"+fragment);
        }catch(Exception invalid){return text;}
    }
    private PrivacyLinks(){}
}
