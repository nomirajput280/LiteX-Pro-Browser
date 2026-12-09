package com.rrrtech.browser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
public final class SourceIndexTest {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args) throws Exception{
        SourceIndex i=SourceIndex.parse(Files.newBufferedReader(Paths.get(args[0]),StandardCharsets.UTF_8));
        String q="Sultan Muhammad fateh season 4 episode 92 Urdu subtitles download";
        require(i.search(q).get(0).url.endsWith("/92-bolum"));
        require(i.search("سلطان محمد فاتح قسط 92").get(0).url.endsWith("/92-bolum"));
        require(i.search("Sultan Muhammad Fateh episode 123").stream().noneMatch(p->p.url.endsWith("/92-bolum")));
        require(i.search("سلطان محمد فاتح قسط ۹۲").get(0).url.endsWith("/92-bolum"));
        require(i.search("Sultan Muhammad Fateh season 5 episode 92").stream().noneMatch(p->p.url.endsWith("/92-bolum")));
        require(i.search("Gutenberg free books").get(0).url.equals("https://www.gutenberg.org/"));
        require(i.search("Quran Urdu translation").get(0).url.equals("https://noor360.pro/"));
        require(i.search("VOA Urdu news").get(0).url.equals("https://www.urduvoa.com/"));
        require(i.search("copyright free music").get(0).url.startsWith("https://commons.wikimedia.org/"));
        require(i.search("92").isEmpty());
        require(i.search(q,"Media").get(0).url.endsWith("/92-bolum"));
        require(i.search(q,"Audio").isEmpty());
        require(i.search("Quran Urdu translation","Reference",java.util.Collections.singleton("https://noor360.pro/")).isEmpty());
        require(i.search("copyright free music","Audio").get(0).url.startsWith("https://commons.wikimedia.org/"));
        require(i.search("Radio Pakistan audio").get(0).title.equals("Radio Pakistan"));
        require(i.search("uniqueunknownqgx390").isEmpty());
        require(i.search("the a and download").isEmpty());
        SourceIndex empty=SourceIndex.parse(new StringReader("News\tUnsafe\tjavascript:alert(1)\tBad\tunsafe\n"));
        require(empty.search("Unsafe").isEmpty());
        System.out.println("Nexus offline index exact episode, Urdu, false-match and unsafe URL checks passed.");
    }
}
