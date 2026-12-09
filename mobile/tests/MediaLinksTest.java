package com.rrrtech.browser;

public final class MediaLinksTest {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    static void reject(String input,boolean mode){
        try {MediaLinks.parse(input,mode);}catch(IllegalArgumentException expected){return;}
        throw new AssertionError("Invalid input accepted");
    }
    public static void main(String[] args){
        require(MediaLinks.parse("https://example.com/a.mp4\nhttps://example.com/b.mp3\nhttps://example.com/a.mp4",false).size()==2);
        require(MediaLinks.parse("720p MP4 | https://example.com/a.mp4",true).get(0).label.equals("720p MP4"));
        require(MediaLinks.parse("https://example.com/file.mp4?grant=demo",false).size()==1);
        for(String bad:new String[]{"http://example.com/x","file:///local.mp4","https://user:pass@example.com/x","https:///x","https://example.com/x#f","https://example.com/has space",""})reject(bad,false);
        reject("https://example.com/missing-label",true);
        reject("| https://example.com/x",true);
        String many="";for(int i=0;i<11;i++)many+="https://example.com/"+i+"\n";
        reject(many,false);
        System.out.println("13 batch and quality input assertions passed");
    }
}
