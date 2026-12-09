package com.rrrtech.browser;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class MediaLinks {
    static final class Item {
        final String label,url;
        Item(String label,String url){this.label=label;this.url=url;}
    }
    static List<Item> parse(String raw,boolean versions){
        if(raw==null||raw.length()>24576)throw new IllegalArgumentException("The link list is too long.");
        List<Item> out=new ArrayList<>();
        Set<String> urls=new HashSet<>();
        int number=0;
        for(String line:raw.split("\\R")){
            number++;line=line.trim();
            if(line.isEmpty())continue;
            int split=versions?line.indexOf('|'):-1;
            String label=split<0?"":line.substring(0,split).trim();
            String url=split<0?line:line.substring(split+1).trim();
            if(versions&&(label.isEmpty()||label.length()>50||label.chars().anyMatch(Character::isISOControl)))
                throw new IllegalArgumentException("Use label | HTTPS link on line "+number+".");
            boolean valid=false;
            if(url.length()<=8192)try{
                URI u=new URI(url);
                valid="https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getRawUserInfo()==null&&u.getRawFragment()==null;
            }catch(java.net.URISyntaxException ignored){}
            if(!valid)throw new IllegalArgumentException("Use a direct HTTPS link without credentials on line "+number+".");
            if(!urls.add(url))continue;
            if(out.size()==10)throw new IllegalArgumentException("Add at most 10 links at a time.");
            out.add(new Item(label,url));
        }
        if(out.isEmpty())throw new IllegalArgumentException("Add at least one file link.");
        return out;
    }
}
