package com.rrrtech.browser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.net.URI;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Small first-party directory of reviewed HTTPS links; no tracking or remote calls. */
final class SourceIndex {
    static final class Page {
        final String topic,title,url,detail,aliases;
        Page(String topic,String title,String url,String detail,String aliases){
            this.topic=topic;this.title=title;this.url=url;this.detail=detail;this.aliases=aliases;
        }
    }
    private static final Set<String> SKIP=new HashSet<>(Arrays.asList("a","an","the","of","in","at","and","with","to","download","downloads","watch"));
    private static final Pattern EPISODE=Pattern.compile("(?:^| )(?:episode|ep|bolum|قسط) ?([0-9]{1,4})(?: |$)");
    private static final Pattern SEASON=Pattern.compile("(?:^| )(?:season|sezon|سیزن) ?([0-9]{1,3})(?: |$)");
    private final List<Page> pages;
    private SourceIndex(List<Page> pages){this.pages=Collections.unmodifiableList(pages);}
    static SourceIndex empty(){return new SourceIndex(new ArrayList<>());}
    static SourceIndex parse(Reader input) throws IOException {
        List<Page> found=new ArrayList<>();
        Set<String> urls=new HashSet<>();
        try(BufferedReader in=new BufferedReader(input)){
            String line;int lines=0;
            while((line=in.readLine())!=null&&++lines<=250){
                if(line.startsWith("#")||line.length()>2400)continue;
                String[] cells=line.split("\t",-1);
                if(cells.length!=5||cells[1].isEmpty()||!valid(cells[2])||!urls.add(cells[2]))continue;
                found.add(new Page(cells[0],cells[1],cells[2],cells[3],cells[4]));
            }
        }
        return new SourceIndex(found);
    }
    private static boolean valid(String value){
        try{
            URI u=URI.create(value);
            return "https".equals(u.getScheme())&&u.getHost()!=null&&u.getRawUserInfo()==null
                    &&(u.getPort()==-1||u.getPort()==443);
        }catch(IllegalArgumentException e){return false;}
    }
    private static String norm(String s){
        String n=Normalizer.normalize(s,Normalizer.Form.NFKD).toLowerCase(Locale.ROOT).replace('ı','i');
        StringBuilder digits=new StringBuilder(n.length());
        n.codePoints().forEach(c->{
            int digit=Character.digit(c,10);
            if(digit>=0&&Character.getType(c)==Character.DECIMAL_DIGIT_NUMBER)digits.append((char)('0'+digit));
            else digits.appendCodePoint(c);
        });
        return digits.toString().replaceAll("\\p{M}","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    private static String episode(String normalized){
        Matcher m=EPISODE.matcher(normalized);
        return m.find()?m.group(1):"";
    }
    private static String season(String normalized){
        Matcher m=SEASON.matcher(normalized);
        return m.find()?m.group(1):"";
    }
    private static Set<String> words(String input){
        Set<String> s=new LinkedHashSet<>();
        for(String word:input.split(" "))if(word.length()>=2&&!word.matches("[0-9]+")&&!SKIP.contains(word))s.add(word);
        return s;
    }
    List<Page> search(String phrase){return search(phrase,"");}
    List<Page> search(String phrase,String topic){
        return search(phrase,topic,Collections.emptySet());
    }
    List<Page> search(String phrase,String topic,Set<String> excludedUrls){
        List<Page> result=new ArrayList<>();
        if(phrase==null||phrase.isEmpty()||phrase.length()>240)return result;
        String q=norm(phrase),requested=episode(q);
        Set<String> terms=words(q);
        if(terms.isEmpty())return result;
        Map<Page,Integer> scores=new LinkedHashMap<>();
        for(Page p:pages){
            if((!topic.isEmpty()&&!p.topic.equalsIgnoreCase(topic))||excludedUrls.contains(p.url))continue;
            String name=norm(p.title),metadata=norm(p.aliases+" "+p.topic),specific=episode(name);
            if(!specific.isEmpty()&&!requested.isEmpty()&&!specific.equals(requested))continue;
            if(!specific.isEmpty()&&!requested.isEmpty()){
                String wantSeason=season(q), hasSeason=season(name);
                if(!wantSeason.isEmpty()&&!hasSeason.isEmpty()&&!wantSeason.equals(hasSeason))continue;
            }
            Set<String> names=words(name),tags=words(metadata);
            int match=0,score=0;
            for(String token:terms){
                if(names.contains(token)){score+=4;match++;}
                else if(tags.contains(token)){score+=2;match++;}
            }
            if(match<Math.max(1,(terms.size()+1)/2)||(terms.size()==1&&q.length()<3))continue;
            if(!requested.isEmpty()&&requested.equals(specific))score+=18;
            if(name.equals(q)||metadata.equals(q))score+=16;
            else if((" "+name+" ").contains(" "+q+" "))score+=8;
            scores.put(p,score);
        }
        result.addAll(scores.keySet());
        result.sort((x,y)->Integer.compare(scores.get(y),scores.get(x)));
        return new ArrayList<>(result.subList(0,Math.min(6,result.size())));
    }
}
