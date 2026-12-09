package com.rrrtech.browser;

import java.util.Locale;

final class TransferProgress {
    private TransferProgress() {}
    static int percent(long received, long total) {
        if (total <= 0 || received < 0) return -1;
        return (int) Math.min(100, Math.floor(100.0 * received / total));
    }
    static String bytes(long count) {
        if(count<0)return "Unknown size";
        if(count<1024)return count+" B";
        if(count<1024L*1024)return String.format(Locale.getDefault(),"%.1f KB",count/1024.0);
        if(count<1024L*1024*1024)return String.format(Locale.getDefault(),"%.1f MB",count/(1024.0*1024));
        return String.format(Locale.getDefault(),"%.1f GB",count/(1024.0*1024*1024));
    }
    static String desktopUserAgent(String mobile){
        if(mobile==null)return "";
        java.util.regex.Matcher chrome=java.util.regex.Pattern.compile("Chrome/([0-9]{1,4})(?:[.]|\\s)").matcher(mobile);
        if(!chrome.find())return "";
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/"
                +chrome.group(1)+".0.0.0 Safari/537.36";
    }
}
